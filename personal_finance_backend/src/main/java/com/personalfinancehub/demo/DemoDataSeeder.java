package com.personalfinancehub.demo;

import com.personalfinancehub.bank.domain.BankAccountType;
import com.personalfinancehub.bank.domain.BankLedgerEntryType;
import com.personalfinancehub.bank.entity.BankAccount;
import com.personalfinancehub.bank.entity.BankLedgerEntry;
import com.personalfinancehub.bank.repository.BankAccountRepository;
import com.personalfinancehub.bank.repository.BankLedgerEntryRepository;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.account.repository.InvestmentAccountRepository;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import com.personalfinancehub.investment.asset.repository.InvestmentAssetRepository;
import com.personalfinancehub.investment.holding.entity.InvestmentHolding;
import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingRepository;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingSnapshotRepository;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import com.personalfinancehub.investment.platform.repository.BrokerPlatformRepository;
import com.personalfinancehub.investment.platform.service.impl.BrokerPlatformInitializer;
import com.personalfinancehub.investment.sip.domain.SipFrequency;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import com.personalfinancehub.investment.sip.entity.SipPlan;
import com.personalfinancehub.investment.sip.repository.SipPlanRepository;
import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import com.personalfinancehub.investment.transaction.entity.InvestmentStockTransaction;
import com.personalfinancehub.investment.transaction.repository.InvestmentStockTransactionRepository;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds a realistic, internally consistent demo dataset relative to a reference date.
 *
 * <p>Every module is covered: twelve months of income and expenses, bank, fixed-deposit
 * and cash accounts with ledgers, three broker accounts with six monthly holdings
 * snapshots, stock trades that reconcile with the latest holding quantities, and SIP
 * plans. Nothing is dated after the reference date. The data is deterministic for a
 * given date, so tests can check KPIs against independently calculated values.</p>
 *
 * <p>This bean only writes when {@link #seed(LocalDate)} is called; the {@code demo}
 * profile calls it at startup through {@link DemoDataInitializer}.</p>
 */
@Component
public class DemoDataSeeder {

    public static final String SALARY_ACCOUNT = "HDFC Bank · Salary Account ····4821";
    public static final String HOUSEHOLD_ACCOUNT = "ICICI Bank · Household ····7302";
    public static final String CREDIT_CARD = "ICICI Bank · Credit Card ····9007";

    /** Number of monthly holdings snapshots per broker account. */
    public static final int SNAPSHOT_COUNT = 6;

    private final FinancialTransactionRepository transactionRepository;
    private final BankAccountRepository bankAccountRepository;
    private final BankLedgerEntryRepository ledgerRepository;
    private final BrokerPlatformRepository platformRepository;
    private final BrokerPlatformInitializer platformInitializer;
    private final InvestmentAccountRepository investmentAccountRepository;
    private final InvestmentAssetRepository assetRepository;
    private final InvestmentHoldingSnapshotRepository snapshotRepository;
    private final InvestmentHoldingRepository holdingRepository;
    private final InvestmentStockTransactionRepository stockTransactionRepository;
    private final SipPlanRepository sipPlanRepository;

    public DemoDataSeeder(
            FinancialTransactionRepository transactionRepository,
            BankAccountRepository bankAccountRepository,
            BankLedgerEntryRepository ledgerRepository,
            BrokerPlatformRepository platformRepository,
            BrokerPlatformInitializer platformInitializer,
            InvestmentAccountRepository investmentAccountRepository,
            InvestmentAssetRepository assetRepository,
            InvestmentHoldingSnapshotRepository snapshotRepository,
            InvestmentHoldingRepository holdingRepository,
            InvestmentStockTransactionRepository stockTransactionRepository,
            SipPlanRepository sipPlanRepository) {
        this.transactionRepository = transactionRepository;
        this.bankAccountRepository = bankAccountRepository;
        this.ledgerRepository = ledgerRepository;
        this.platformRepository = platformRepository;
        this.platformInitializer = platformInitializer;
        this.investmentAccountRepository = investmentAccountRepository;
        this.assetRepository = assetRepository;
        this.snapshotRepository = snapshotRepository;
        this.holdingRepository = holdingRepository;
        this.stockTransactionRepository = stockTransactionRepository;
        this.sipPlanRepository = sipPlanRepository;
    }

    /**
     * Reports whether the database holds no user data the seeder could collide with.
     *
     * @return {@code true} when transactions, bank and investment accounts are all empty
     */
    public boolean isDatabaseEmpty() {
        return transactionRepository.count() == 0
                && bankAccountRepository.count() == 0
                && investmentAccountRepository.count() == 0;
    }

    /**
     * Writes the full demo dataset.
     *
     * @param today reference date; the newest record is dated on or before it
     */
    @Transactional
    public void seed(LocalDate today) {
        Dates dates = new Dates(today);
        seedCashFlow(dates);
        seedBankAccounts(dates);
        seedInvestments(dates);
    }

    // ---------------------------------------------------------------------------------
    // Income and expenses: index i = 0 is eleven months ago, i = 11 is the current month.
    // ---------------------------------------------------------------------------------

    private static final double[] ELECTRICITY = {
        2140, 2380, 3120, 3650, 3410, 2870, 2260, 1980, 2050, 2310, 2690, 3240};
    private static final double[] GROCERIES_MAIN = {
        4820.50, 5110, 4675.25, 5340, 4980, 5215.75, 4890, 5460.40, 5025, 4760, 5590.80, 5180};
    private static final double[] GROCERIES_TOP_UP = {
        3150, 2870.75, 3320, 2990.40, 3410, 3085, 3260.60, 2945, 3380, 3120.25, 3475, 2990};
    private static final double[] DINING_OUT = {
        1240, 860, 1575, 920, 1380, 2140, 760, 1290, 1680, 940, 2350, 1120};
    private static final double[] FOOD_DELIVERY = {
        685, 1420, 540, 1760, 890, 1150, 1980, 620, 1340, 1575, 830, 1460};
    private static final double[] FUEL = {
        3200, 2980, 3450, 3100, 3360, 3020, 3540, 3180, 3290, 3410, 3075, 3350};

    private void seedCashFlow(Dates dates) {
        List<FinancialTransaction> rows = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            int offset = 11 - i;
            income(rows, dates, offset, 1, FinancialCategory.SALARY,
                    "Monthly salary – Northwind Labs", i < 6 ? 135000 : 148500,
                    PaymentMethod.BANK_TRANSFER, SALARY_ACCOUNT,
                    i == 6 ? "Includes annual appraisal increment" : null);
            income(rows, dates, offset, 6, FinancialCategory.RENTAL_INCOME,
                    "Rent received – studio flat", 16000, PaymentMethod.BANK_TRANSFER,
                    HOUSEHOLD_ACCOUNT, null);
            expense(rows, dates, offset, 5, FinancialCategory.HOUSING, "Apartment rent",
                    i < 8 ? 32000 : 33600, PaymentMethod.BANK_TRANSFER, SALARY_ACCOUNT,
                    i == 8 ? "Rent revised on lease renewal" : null);
            expense(rows, dates, offset, 12, FinancialCategory.UTILITIES, "Electricity bill",
                    ELECTRICITY[i], PaymentMethod.UPI, SALARY_ACCOUNT, null);
            expense(rows, dates, offset, 8, FinancialCategory.UTILITIES, "Broadband internet",
                    999, PaymentMethod.UPI, SALARY_ACCOUNT, null);
            expense(rows, dates, offset, 20, FinancialCategory.UTILITIES, "Mobile postpaid plan",
                    599, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
            expense(rows, dates, offset, 3, FinancialCategory.GROCERIES, "Monthly groceries",
                    GROCERIES_MAIN[i], PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
            expense(rows, dates, offset, 17, FinancialCategory.GROCERIES, "Fresh produce and dairy",
                    GROCERIES_TOP_UP[i], PaymentMethod.DEBIT_CARD, HOUSEHOLD_ACCOUNT, null);
            expense(rows, dates, offset, 10, FinancialCategory.FOOD_DINING, "Restaurant dinner",
                    DINING_OUT[i], PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
            expense(rows, dates, offset, 24, FinancialCategory.FOOD_DINING, "Food delivery orders",
                    FOOD_DELIVERY[i], PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
            expense(rows, dates, offset, 7, FinancialCategory.TRANSPORT, "Fuel",
                    FUEL[i], PaymentMethod.DEBIT_CARD, SALARY_ACCOUNT, null);
            expense(rows, dates, offset, 15, FinancialCategory.SUBSCRIPTIONS,
                    "Video streaming subscription", 649, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
            expense(rows, dates, offset, 22, FinancialCategory.SUBSCRIPTIONS,
                    "Music streaming subscription", 119, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        }

        // Irregular income.
        double[] freelance = {18500, 22000, 15750, 26400};
        double[] interest = {1240.50, 1312.75, 1388.20, 1451.60};
        for (int q = 0; q < 4; q++) {
            income(rows, dates, 11 - (1 + 3 * q), 18, FinancialCategory.FREELANCE,
                    "Freelance UI design project", freelance[q], PaymentMethod.UPI,
                    SALARY_ACCOUNT, "Invoice FL-" + (101 + q));
            income(rows, dates, 11 - (2 + 3 * q), 28, FinancialCategory.INTEREST_INCOME,
                    "Savings account interest", interest[q], PaymentMethod.BANK_TRANSFER,
                    SALARY_ACCOUNT, null);
        }
        income(rows, dates, 8, 14, FinancialCategory.DIVIDEND_INCOME, "Dividend – HDFC Bank shares",
                2150, PaymentMethod.BANK_TRANSFER, HOUSEHOLD_ACCOUNT, null);
        income(rows, dates, 2, 19, FinancialCategory.DIVIDEND_INCOME, "Dividend – ITC shares",
                3480, PaymentMethod.BANK_TRANSFER, HOUSEHOLD_ACCOUNT, null);
        income(rows, dates, 4, 16, FinancialCategory.OTHER_INCOME, "Income tax refund",
                12600, PaymentMethod.BANK_TRANSFER, SALARY_ACCOUNT, null);

        // Irregular expenses: {month index, day}.
        expense(rows, dates, 11 - 2, 14, FinancialCategory.INSURANCE,
                "Family health insurance premium", 24500, PaymentMethod.BANK_TRANSFER,
                SALARY_ACCOUNT, "Annual policy renewal");
        expense(rows, dates, 11 - 6, 9, FinancialCategory.INSURANCE, "Term life insurance premium",
                14280, PaymentMethod.BANK_TRANSFER, SALARY_ACCOUNT, null);
        expense(rows, dates, 11 - 1, 19, FinancialCategory.HEALTHCARE, "Dental check-up",
                1850, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11 - 5, 11, FinancialCategory.HEALTHCARE, "Diagnostic tests",
                3420, PaymentMethod.DEBIT_CARD, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11 - 9, 6, FinancialCategory.HEALTHCARE, "Pharmacy",
                960, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 0, 4, FinancialCategory.HEALTHCARE, "Pharmacy",
                1275, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11, 13, FinancialCategory.SHOPPING, "Running shoes",
                2499, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 4, 26, FinancialCategory.SHOPPING, "Festive season shopping",
                18999, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 7, 21, FinancialCategory.SHOPPING, "Kitchen appliances",
                6850, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 10, 16, FinancialCategory.SHOPPING, "Winter clothing",
                3299, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 3, 2, FinancialCategory.EDUCATION,
                "Online cloud certification course", 4999, PaymentMethod.DEBIT_CARD,
                SALARY_ACCOUNT, null);
        expense(rows, dates, 11 - 1, 27, FinancialCategory.ENTERTAINMENT, "Movie tickets",
                1100, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11 - 6, 13, FinancialCategory.ENTERTAINMENT, "Concert tickets",
                2400, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 9, 23, FinancialCategory.ENTERTAINMENT, "Bowling night",
                850, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11 - 8, 11, FinancialCategory.TRAVEL, "Return flights – Goa trip",
                18640, PaymentMethod.CREDIT_CARD, CREDIT_CARD, null);
        expense(rows, dates, 11 - 8, 12, FinancialCategory.TRAVEL, "Hotel stay – Goa trip",
                23660, PaymentMethod.CREDIT_CARD, CREDIT_CARD, "3 nights");
        expense(rows, dates, 11 - 5, 25, FinancialCategory.OTHER_EXPENSE, "Wedding gift",
                5000, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        expense(rows, dates, 11 - 10, 2, FinancialCategory.OTHER_EXPENSE, "Charity donation",
                2100, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, "80G receipt saved");

        // A soft-deleted duplicate: it must never appear in lists or totals.
        int before = rows.size();
        expense(rows, dates, 0, 1, FinancialCategory.OTHER_EXPENSE, "Duplicate entry (deleted)",
                9999, PaymentMethod.UPI, HOUSEHOLD_ACCOUNT, null);
        if (rows.size() > before) {
            rows.get(rows.size() - 1).setDeleted(true);
        }

        transactionRepository.saveAll(rows);
    }

    private static void income(List<FinancialTransaction> rows, Dates dates, int offset, int day,
            FinancialCategory category, String description, double amount,
            PaymentMethod method, String account, String notes) {
        add(rows, dates, offset, day, TransactionType.INCOME, category, description, amount,
                method, account, notes);
    }

    private static void expense(List<FinancialTransaction> rows, Dates dates, int offset, int day,
            FinancialCategory category, String description, double amount,
            PaymentMethod method, String account, String notes) {
        add(rows, dates, offset, day, TransactionType.EXPENSE, category, description, amount,
                method, account, notes);
    }

    private static void add(List<FinancialTransaction> rows, Dates dates, int offset, int day,
            TransactionType type, FinancialCategory category, String description, double amount,
            PaymentMethod method, String account, String notes) {
        LocalDate date = dates.on(offset, day);
        if (date == null) {
            return;
        }
        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionType(type);
        transaction.setCategory(category);
        transaction.setDescription(description);
        transaction.setAmount(money(amount));
        transaction.setCurrencyCode("INR");
        transaction.setTransactionDate(date);
        transaction.setPaymentMethod(method);
        transaction.setAccountName(account);
        transaction.setNotes(notes);
        rows.add(transaction);
    }

    // ---------------------------------------------------------------------------------
    // Bank, fixed-deposit and cash accounts.
    // ---------------------------------------------------------------------------------

    private void seedBankAccounts(Dates dates) {
        bankAccountRepository.save(new BankAccount("HDFC Bank", "Salary Account", "4821",
                BankAccountType.BANK, money(85000), null, null));
        bankAccountRepository.save(new BankAccount("ICICI Bank", "Household", "7302",
                BankAccountType.BANK, money(20000), null, null));

        BankAccount taxSaver = bankAccountRepository.save(new BankAccount("SBI", "Tax Saver FD",
                "1190", BankAccountType.FIXED_DEPOSIT, money(150000), new BigDecimal("7.10"),
                dates.today().plusYears(4).withDayOfMonth(15)));
        addQuarterlyInterest(taxSaver, dates, new int[] {9, 6, 3}, 28);

        BankAccount emergency = bankAccountRepository.save(new BankAccount("HDFC Bank",
                "Emergency FD", "5530", BankAccountType.FIXED_DEPOSIT, money(100000),
                new BigDecimal("6.60"), dates.today().plusMonths(8).withDayOfMonth(20)));
        addQuarterlyInterest(emergency, dates, new int[] {7, 4, 1}, 25);

        BankAccount wallet = bankAccountRepository.save(new BankAccount("Cash", "Wallet", null,
                BankAccountType.CASH, money(3500), null, null));
        ledger(wallet, dates, 2, 3, BankLedgerEntryType.DEPOSIT, "ATM withdrawal – HDFC", 10000);
        ledger(wallet, dates, 2, 6, BankLedgerEntryType.WITHDRAWAL, "Vegetable market", 1850);
        ledger(wallet, dates, 2, 28, BankLedgerEntryType.WITHDRAWAL, "Household help", 2400);
        ledger(wallet, dates, 1, 2, BankLedgerEntryType.DEPOSIT, "ATM withdrawal – ICICI", 5000);
        ledger(wallet, dates, 1, 15, BankLedgerEntryType.WITHDRAWAL, "Auto-rickshaw fares", 1200);
        ledger(wallet, dates, 1, 28, BankLedgerEntryType.WITHDRAWAL, "Household help", 2400);
        ledger(wallet, dates, 0, 4, BankLedgerEntryType.WITHDRAWAL, "Festival gifts", 3100);
    }

    /** Credits compounding quarterly interest: balance × rate ÷ 4, rounded half-up. */
    private void addQuarterlyInterest(BankAccount account, Dates dates, int[] offsets, int day) {
        BigDecimal balance = account.getOpeningBalance();
        BigDecimal quarterlyRate = account.getAnnualInterestRate()
                .divide(BigDecimal.valueOf(400), 10, RoundingMode.HALF_UP);
        for (int offset : offsets) {
            BigDecimal interest = balance.multiply(quarterlyRate).setScale(2, RoundingMode.HALF_UP);
            if (ledger(account, dates, offset, day, BankLedgerEntryType.INTEREST,
                    "Quarterly interest credit", interest.doubleValue())) {
                balance = balance.add(interest);
            }
        }
    }

    private boolean ledger(BankAccount account, Dates dates, int offset, int day,
            BankLedgerEntryType type, String description, double amount) {
        LocalDate date = dates.on(offset, day);
        if (date == null) {
            return false;
        }
        ledgerRepository.save(new BankLedgerEntry(account, type, date, description, money(amount)));
        return true;
    }

    // ---------------------------------------------------------------------------------
    // Investments. Snapshot j = 0 is five months ago (month end); j = 5 is today.
    // ---------------------------------------------------------------------------------

    private void seedInvestments(Dates dates) {
        platformInitializer.seedSupportedPlatforms();
        InvestmentAccount zerodha = investmentAccountRepository.save(new InvestmentAccount(
                platformRepository.findByCode(BrokerCode.ZERODHA).orElseThrow(),
                "Long-term equity", null));
        InvestmentAccount kotak = investmentAccountRepository.save(new InvestmentAccount(
                platformRepository.findByCode(BrokerCode.KOTAK_NEO).orElseThrow(),
                "Trading account", null));
        InvestmentAccount indmoney = investmentAccountRepository.save(new InvestmentAccount(
                platformRepository.findByCode(BrokerCode.INDMONEY).orElseThrow(),
                "US stocks", null));

        List<Position> zerodhaPositions = List.of(
                stock("INFY", "Infosys Ltd", "NSE", InvestmentMarket.INDIA,
                        InvestmentAssetType.INDIAN_STOCK, "INR",
                        new double[] {1502, 1538, 1561, 1596, 1622, 1648.35},
                        trade(StockTransactionType.BUY, 7, 10, "10", "1480"),
                        trade(StockTransactionType.BUY, 4, 12, "15", "1525"),
                        trade(StockTransactionType.SELL, 1, 20, "5", "1610")),
                stock("HDFCBANK", "HDFC Bank Ltd", "NSE", InvestmentMarket.INDIA,
                        InvestmentAssetType.INDIAN_STOCK, "INR",
                        new double[] {1655, 1672, 1690, 1718, 1745, 1762.80},
                        trade(StockTransactionType.BUY, 6, 8, "12", "1640"),
                        trade(StockTransactionType.BUY, 2, 15, "8", "1712")),
                stock("TCS", "Tata Consultancy Services Ltd", "NSE", InvestmentMarket.INDIA,
                        InvestmentAssetType.INDIAN_STOCK, "INR",
                        new double[] {3920, 3876, 3955, 4012, 4060, 4118.60},
                        trade(StockTransactionType.BUY, 5, 3, "6", "3890")),
                mutualFundSip());
        List<Position> kotakPositions = List.of(
                stock("RELIANCE", "Reliance Industries Ltd", "NSE", InvestmentMarket.INDIA,
                        InvestmentAssetType.INDIAN_STOCK, "INR",
                        new double[] {1350, 1392, 1418, 1405, 1436, 1458.25},
                        trade(StockTransactionType.BUY, 8, 14, "25", "1295"),
                        trade(StockTransactionType.SELL, 3, 9, "10", "1420")),
                stock("ITC", "ITC Ltd", "NSE", InvestmentMarket.INDIA,
                        InvestmentAssetType.INDIAN_STOCK, "INR",
                        new double[] {418, 425.5, 431, 436.75, 441.2, 447.90},
                        trade(StockTransactionType.BUY, 6, 21, "100", "412.40"),
                        trade(StockTransactionType.BUY, 1, 4, "50", "438.10")));
        List<Position> usPositions = List.of(
                stock("AAPL", "Apple Inc", "NASDAQ", InvestmentMarket.US,
                        InvestmentAssetType.US_STOCK, "USD",
                        new double[] {228.4, 232.1, 235.6, 239.9, 244.3, 248.75},
                        trade(StockTransactionType.BUY, 7, 2, "4", "221.30"),
                        trade(StockTransactionType.BUY, 2, 11, "2.5", "236.80")),
                stock("MSFT", "Microsoft Corp", "NASDAQ", InvestmentMarket.US,
                        InvestmentAssetType.US_STOCK, "USD",
                        new double[] {421.5, 428.8, 435.2, 441.6, 447.9, 452.30},
                        trade(StockTransactionType.BUY, 5, 19, "3", "418.60")),
                stock("VOO", "Vanguard S&P 500 ETF", "NYSE", InvestmentMarket.US,
                        InvestmentAssetType.US_STOCK, "USD",
                        new double[] {525, 531.4, 538.2, 545.6, 552.1, 559.80},
                        trade(StockTransactionType.BUY, 4, 7, "2", "512.40"),
                        trade(StockTransactionType.BUY, 1, 13, "1.25", "548.90")));

        seedAccountHistory(zerodha, zerodhaPositions, dates, "zerodha-holdings");
        seedAccountHistory(kotak, kotakPositions, dates, "kotak-neo-holdings");
        seedAccountHistory(indmoney, usPositions, dates, "indmoney-us-holdings");
        seedSipPlans(dates);
    }

    private void seedAccountHistory(
            InvestmentAccount account, List<Position> positions, Dates dates, String filePrefix) {
        List<InvestmentAsset> assets = new ArrayList<>();
        for (Position position : positions) {
            InvestmentAsset asset = assetRepository.save(new InvestmentAsset(position.symbol(),
                    position.name(), position.exchange(), position.market(),
                    position.currency(), position.assetType()));
            assets.add(asset);
            for (Trade trade : position.trades()) {
                LocalDate date = dates.on(trade.monthOffset(), trade.day());
                if (date != null) {
                    stockTransactionRepository.save(new InvestmentStockTransaction(account, asset,
                            trade.type(), date, new BigDecimal(trade.quantity()),
                            new BigDecimal(trade.price())));
                }
            }
        }
        for (int j = 0; j < SNAPSHOT_COUNT; j++) {
            LocalDate snapshotDate = dates.snapshotDate(j);
            InvestmentHoldingSnapshot snapshot = snapshotRepository.save(new InvestmentHoldingSnapshot(
                    account, snapshotDate, filePrefix + "-" + snapshotDate + ".xlsx",
                    (filePrefix + snapshotDate).hashCode() + "-" + j));
            int row = 2;
            for (int p = 0; p < positions.size(); p++) {
                PositionValue value = positions.get(p).valueOn(snapshotDate, j, dates);
                if (value == null) {
                    continue;
                }
                holdingRepository.save(new InvestmentHolding(snapshot, assets.get(p),
                        value.quantity(), value.averagePrice(), value.invested(),
                        value.marketValue(), positions.get(p).currency(), row++));
            }
        }
    }

    private void seedSipPlans(Dates dates) {
        LocalDate today = dates.today();
        sipPlanRepository.save(new SipPlan("Parag Parikh Flexi Cap Fund – Direct Growth",
                money(10000), "INR", SipFrequency.MONTHLY,
                YearMonth.from(today).minusMonths(17).atDay(5), null, SipPlanStatus.ACTIVE));
        sipPlanRepository.save(new SipPlan("UTI Nifty 50 Index Fund – Direct Growth",
                money(5000), "INR", SipFrequency.MONTHLY,
                YearMonth.from(today).minusMonths(9).atDay(12), null, SipPlanStatus.ACTIVE));
        sipPlanRepository.save(new SipPlan("SBI Gold Fund – Direct Growth",
                money(15000), "INR", SipFrequency.QUARTERLY,
                YearMonth.from(today).minusMonths(10).atDay(20), null, SipPlanStatus.ACTIVE));
        sipPlanRepository.save(new SipPlan("Axis ELSS Tax Saver Fund – Direct Growth",
                money(2000), "INR", SipFrequency.MONTHLY,
                YearMonth.from(today).minusMonths(20).atDay(7), null, SipPlanStatus.PAUSED));
        sipPlanRepository.save(new SipPlan("Vanguard Total Stock Market ETF (weekly buy)",
                money(25), "USD", SipFrequency.WEEKLY,
                today.minusWeeks(30), null, SipPlanStatus.ACTIVE));
        // Its end date has passed, so the API reports it as COMPLETED.
        sipPlanRepository.save(new SipPlan("ICICI Prudential Bluechip Fund – Direct Growth",
                money(3000), "INR", SipFrequency.MONTHLY,
                YearMonth.from(today).minusMonths(30).atDay(10),
                YearMonth.from(today).minusMonths(6).atDay(10), SipPlanStatus.ACTIVE));
    }

    // ---------------------------------------------------------------------------------
    // Position maths.
    // ---------------------------------------------------------------------------------

    /** NAVs at each snapshot for the SIP-funded mutual fund. */
    private static final double[] FUND_NAV = {78.42, 79.15, 80.61, 81.28, 82.94, 84.37};
    private static final BigDecimal SIP_INSTALMENT = money(10000);

    private static Position mutualFundSip() {
        return new Position("PPFCF", "Parag Parikh Flexi Cap Fund – Direct Growth", "MUTUAL_FUND",
                InvestmentMarket.INDIA, InvestmentAssetType.MUTUAL_FUND, "INR", FUND_NAV,
                List.of(), true);
    }

    /**
     * NAV at which an instalment made {@code monthOffset} months ago bought units: before
     * the snapshot window it rises 1.50 a month from 60.00; inside it, the snapshot NAV.
     */
    static BigDecimal fundNavForInstalment(int monthOffset) {
        if (monthOffset >= SNAPSHOT_COUNT) {
            return BigDecimal.valueOf(60 + (17 - monthOffset) * 1.5).setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(FUND_NAV[SNAPSHOT_COUNT - 1 - monthOffset]);
    }

    private static Position stock(String symbol, String name, String exchange,
            InvestmentMarket market, InvestmentAssetType type, String currency,
            double[] prices, Trade... trades) {
        return new Position(symbol, name, exchange, market, type, currency, prices,
                List.of(trades), false);
    }

    private static Trade trade(StockTransactionType type, int monthOffset, int day,
            String quantity, String price) {
        return new Trade(type, monthOffset, day, quantity, price);
    }

    private record Trade(StockTransactionType type, int monthOffset, int day,
            String quantity, String price) {
    }

    private record PositionValue(BigDecimal quantity, BigDecimal averagePrice,
            BigDecimal invested, BigDecimal marketValue) {
    }

    private record Position(String symbol, String name, String exchange, InvestmentMarket market,
            InvestmentAssetType assetType, String currency, double[] prices, List<Trade> trades,
            boolean sipFunded) {

        /**
         * Values the position on a snapshot date using the average-cost method: buys
         * raise the average price; sells reduce quantity at that average, leaving it
         * unchanged. Returns {@code null} when nothing is held.
         */
        PositionValue valueOn(LocalDate snapshotDate, int snapshotIndex, Dates dates) {
            BigDecimal quantity = BigDecimal.ZERO;
            BigDecimal cost = BigDecimal.ZERO;
            if (sipFunded) {
                for (int offset = 17; offset >= 0; offset--) {
                    LocalDate date = dates.on(offset, 5);
                    if (date == null || date.isAfter(snapshotDate)) {
                        continue;
                    }
                    quantity = quantity.add(SIP_INSTALMENT
                            .divide(fundNavForInstalment(offset), 3, RoundingMode.HALF_UP));
                    cost = cost.add(SIP_INSTALMENT);
                }
            } else {
                for (Trade trade : trades.stream()
                        .sorted(java.util.Comparator.comparingInt(Trade::monthOffset).reversed())
                        .toList()) {
                    LocalDate date = dates.on(trade.monthOffset(), trade.day());
                    if (date == null || date.isAfter(snapshotDate)) {
                        continue;
                    }
                    BigDecimal tradeQuantity = new BigDecimal(trade.quantity());
                    if (trade.type() == StockTransactionType.BUY) {
                        cost = cost.add(tradeQuantity.multiply(new BigDecimal(trade.price())));
                        quantity = quantity.add(tradeQuantity);
                    } else {
                        BigDecimal average = cost.divide(quantity, 10, RoundingMode.HALF_UP);
                        cost = cost.subtract(average.multiply(tradeQuantity));
                        quantity = quantity.subtract(tradeQuantity);
                    }
                }
            }
            if (quantity.signum() <= 0) {
                return null;
            }
            BigDecimal averagePrice = cost.divide(quantity, 4, RoundingMode.HALF_UP);
            BigDecimal invested = cost.setScale(2, RoundingMode.HALF_UP);
            BigDecimal marketValue = quantity.multiply(BigDecimal.valueOf(prices[snapshotIndex]))
                    .setScale(2, RoundingMode.HALF_UP);
            return new PositionValue(quantity, averagePrice, invested, marketValue);
        }
    }

    // ---------------------------------------------------------------------------------
    // Date helpers.
    // ---------------------------------------------------------------------------------

    /** Resolves "day d of the month N months ago" without producing future dates. */
    record Dates(LocalDate today) {

        /**
         * @return the date, clamped to the month's length, or {@code null} if it falls
         *         after {@code today}
         */
        LocalDate on(int monthOffset, int day) {
            YearMonth month = YearMonth.from(today).minusMonths(monthOffset);
            LocalDate date = month.atDay(Math.min(day, month.lengthOfMonth()));
            return date.isAfter(today) ? null : date;
        }

        /** Month end for older snapshots; {@code today} for the latest one. */
        LocalDate snapshotDate(int index) {
            int offset = SNAPSHOT_COUNT - 1 - index;
            return offset == 0 ? today : YearMonth.from(today).minusMonths(offset).atEndOfMonth();
        }
    }

    private static BigDecimal money(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }
}
