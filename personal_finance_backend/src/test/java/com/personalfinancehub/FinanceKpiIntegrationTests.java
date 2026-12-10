package com.personalfinancehub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.HoldingReturn;
import com.personalfinancehub.analytics.service.OverviewAnalyticsService;
import com.personalfinancehub.bank.domain.BankLedgerEntryType;
import com.personalfinancehub.bank.dto.BankAccountResponse;
import com.personalfinancehub.bank.dto.BankLedgerEntryRequest;
import com.personalfinancehub.bank.dto.BankLedgerEntryResponse;
import com.personalfinancehub.bank.service.BankAccountService;
import com.personalfinancehub.demo.DemoDataSeeder;
import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.investment.holding.dto.HoldingResponse;
import com.personalfinancehub.investment.holding.dto.InvestmentDashboardResponse;
import com.personalfinancehub.investment.holding.dto.PortfolioCurrencySummary;
import com.personalfinancehub.investment.holding.dto.PortfolioHistoryPoint;
import com.personalfinancehub.investment.holding.service.InvestmentHoldingService;
import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import com.personalfinancehub.investment.transaction.dto.StockTransactionRequest;
import com.personalfinancehub.investment.transaction.dto.StockTransactionsResponse;
import com.personalfinancehub.investment.transaction.service.InvestmentStockTransactionService;
import com.personalfinancehub.service.FinancialTransactionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks every KPI against values calculated independently of the application code
 * (by hand and with a separate Python implementation of the demo dataset rules).
 *
 * <p>The demo dataset is seeded for a fixed date, 9 December 2026, inside each test's
 * transaction and rolled back afterwards.</p>
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:financehub;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class FinanceKpiIntegrationTests {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    @Autowired
    private DemoDataSeeder seeder;
    @Autowired
    private FinancialTransactionService transactionService;
    @Autowired
    private BankAccountService bankAccountService;
    @Autowired
    private InvestmentHoldingService holdingService;
    @Autowired
    private InvestmentStockTransactionService stockTransactionService;
    @Autowired
    private OverviewAnalyticsService analyticsService;

    @BeforeEach
    void seed() {
        seeder.seed(TODAY);
    }

    // ---- Cash flow ------------------------------------------------------------------

    @Test
    void sixMonthSummaryMatchesIndependentCalculation() {
        PeriodFinancialSummaryResponse summary = transactionService.getPeriodSummary(
                LocalDate.of(2026, 7, 1), TODAY);

        assertThat(summary.income()).isEqualTo("1046618.20");
        assertThat(summary.expense()).isEqualTo("377130.05");
        assertThat(summary.netCashFlow()).isEqualTo("669488.15");
        // 669488.15 / 1046618.20 × 100 = 63.966… → 63.97
        assertThat(summary.savingsRate()).isEqualTo("63.97");
        assertThat(summary.incomeCount()).isEqualTo(17);
        assertThat(summary.expenseCount()).isEqualTo(69);
        assertThat(summary.monthCount()).isEqualTo(6);
        // Averages use only the five complete months, July–November.
        assertThat(summary.fullMonthCount()).isEqualTo(5);
        assertThat(summary.averageMonthlyIncome()).isEqualTo("176423.64");
        assertThat(summary.averageMonthlyExpense()).isEqualTo("66545.21");

        assertThat(summary.months()).extracting(PeriodFinancialSummaryResponse.MonthlyCashFlow::month)
                .containsExactly("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12");
        assertThat(summary.months()).extracting(
                        PeriodFinancialSummaryResponse.MonthlyCashFlow::income,
                        PeriodFinancialSummaryResponse.MonthlyCashFlow::expense)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("164500.00", "67736.60"),
                        org.assertj.core.groups.Tuple.tuple("192850.00", "56691.40"),
                        org.assertj.core.groups.Tuple.tuple("165888.20", "95031.00"),
                        org.assertj.core.groups.Tuple.tuple("167980.00", "53891.25"),
                        org.assertj.core.groups.Tuple.tuple("190900.00", "59375.80"),
                        org.assertj.core.groups.Tuple.tuple("164500.00", "44404.00"));

        assertThat(summary.expenseCategories()).extracting(
                        PeriodFinancialSummaryResponse.CategoryTotal::category,
                        PeriodFinancialSummaryResponse.CategoryTotal::amount,
                        PeriodFinancialSummaryResponse.CategoryTotal::sharePercent)
                .startsWith(
                        org.assertj.core.groups.Tuple.tuple(FinancialCategory.HOUSING, "198400.00", "52.61"),
                        org.assertj.core.groups.Tuple.tuple(FinancialCategory.GROCERIES, "47087.05", "12.49"),
                        org.assertj.core.groups.Tuple.tuple(FinancialCategory.TRAVEL, "42300.00", "11.22"),
                        org.assertj.core.groups.Tuple.tuple(FinancialCategory.UTILITIES, "20279.00", "5.38"),
                        org.assertj.core.groups.Tuple.tuple(FinancialCategory.TRANSPORT, "19845.00", "5.26"));
    }

    @Test
    void summaryPartsAddUpToTheirTotals() {
        PeriodFinancialSummaryResponse summary = transactionService.getPeriodSummary(
                LocalDate.of(2026, 1, 1), TODAY);

        BigDecimal monthlyIncome = summary.months().stream()
                .map(month -> new BigDecimal(month.income())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal monthlyExpense = summary.months().stream()
                .map(month -> new BigDecimal(month.expense())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal categoryExpense = summary.expenseCategories().stream()
                .map(category -> new BigDecimal(category.amount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        long categoryCount = summary.expenseCategories().stream()
                .mapToLong(PeriodFinancialSummaryResponse.CategoryTotal::count).sum();

        assertThat(summary.income()).isEqualTo("1997821.45");
        assertThat(summary.expense()).isEqualTo("745900.70");
        assertThat(summary.savingsRate()).isEqualTo("62.66");
        assertThat(monthlyIncome).isEqualByComparingTo(summary.income());
        assertThat(monthlyExpense).isEqualByComparingTo(summary.expense());
        assertThat(categoryExpense).isEqualByComparingTo(summary.expense());
        assertThat(categoryCount).isEqualTo(summary.expenseCount());
        // The transaction list and the summary agree.
        List<FinancialTransactionResponse> expenses = transactionService.getTransactions(
                TransactionType.EXPENSE, null, LocalDate.of(2026, 1, 1), TODAY);
        assertThat(expenses).hasSize((int) summary.expenseCount());
        assertThat(expenses.stream().map(t -> new BigDecimal(t.amount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(summary.expense());
    }

    @Test
    void monthlySummaryAndCurrentMonthMatchExpectedTotals() {
        MonthlyFinancialSummaryResponse november = transactionService.getMonthlySummary(2026, 11);
        assertThat(november.income()).isEqualTo("190900.00");
        assertThat(november.expense()).isEqualTo("59375.80");
        assertThat(november.savings()).isEqualTo("131524.20");
        assertThat(november.incomeCount()).isEqualTo(3);
        assertThat(november.expenseCount()).isEqualTo(13);

        PeriodFinancialSummaryResponse december = transactionService.getPeriodSummary(
                LocalDate.of(2026, 12, 1), TODAY);
        assertThat(december.income()).isEqualTo("164500.00");
        assertThat(december.expense()).isEqualTo("44404.00");
        assertThat(december.savingsRate()).isEqualTo("73.01");
        assertThat(december.monthCount()).isEqualTo(1);
    }

    @Test
    void seededDataIsNeverDatedInTheFutureAndExcludesSoftDeletedRows() {
        List<FinancialTransactionResponse> all = transactionService.getTransactions(null, null, null, null);
        assertThat(all).allMatch(t -> !t.transactionDate().isAfter(TODAY));
        assertThat(all).noneMatch(t -> t.description().contains("Duplicate entry"));
        assertThat(all).allMatch(t -> t.category().getTransactionType() == t.transactionType());
    }

    // ---- Bank ------------------------------------------------------------------------

    @Test
    void bankBalancesMatchOpeningBalancePlusActivity() {
        Map<String, BankAccountResponse> accounts = bankAccounts();

        // 85,000 opening + linked income − linked expenses.
        assertThat(accounts.get("Salary Account").currentBalance()).isEqualByComparingTo("1371209.45");
        assertThat(accounts.get("Household").currentBalance()).isEqualByComparingTo("92230.30");
        // 150,000 compounding quarterly at 7.10 % ÷ 4: +2,662.50, +2,709.76, +2,757.86.
        assertThat(accounts.get("Tax Saver FD").currentBalance()).isEqualByComparingTo("158130.12");
        // 100,000 at 6.60 % ÷ 4: +1,650.00, +1,677.23, +1,704.90.
        assertThat(accounts.get("Emergency FD").currentBalance()).isEqualByComparingTo("105032.13");
        // 3,500 + 10,000 − 1,850 − 2,400 + 5,000 − 1,200 − 2,400 − 3,100.
        assertThat(accounts.get("Wallet").currentBalance()).isEqualByComparingTo("7550.00");

        List<BankLedgerEntryResponse> ledger =
                bankAccountService.getLedgerEntries(accounts.get("Wallet").id());
        assertThat(ledger.get(0).balance()).isEqualByComparingTo("7550.00");
        assertThat(ledger).allMatch(entry -> entry.balance().signum() >= 0);
    }

    @Test
    void backdatedWithdrawalThatOverdrawsALaterDateIsRejected() {
        Long walletId = bankAccounts().get("Wallet").id();
        // On 5 Oct the wallet holds 13,500, but later withdrawals would push it negative.
        BankLedgerEntryRequest backdated = new BankLedgerEntryRequest(
                BankLedgerEntryType.WITHDRAWAL, LocalDate.of(2026, 10, 5), "Backdated", new BigDecimal("12000.00"));

        assertThatThrownBy(() -> bankAccountService.addLedgerEntry(walletId, backdated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("later balance");

        BankLedgerEntryResponse allowed = bankAccountService.addLedgerEntry(walletId,
                new BankLedgerEntryRequest(BankLedgerEntryType.WITHDRAWAL, TODAY, "Exact balance",
                        new BigDecimal("7550.00")));
        assertThat(allowed.balance()).isEqualByComparingTo("0.00");
    }

    // ---- Investments -----------------------------------------------------------------

    @Test
    void latestPortfolioTotalsGainAndReturnMatchExpectedValues() {
        InvestmentDashboardResponse dashboard = holdingService.getDashboard(null, null);
        Map<String, PortfolioCurrencySummary> totals = dashboard.totalsByCurrency().stream()
                .collect(Collectors.toMap(PortfolioCurrencySummary::currencyCode, Function.identity()));

        assertThat(dashboard.accountCount()).isEqualTo(3);
        assertThat(dashboard.positionCount()).isEqualTo(9);
        assertThat(totals.get("INR").investedAmount()).isEqualByComparingTo("349426.00");
        assertThat(totals.get("INR").marketValue()).isEqualByComparingTo("393636.17");
        assertThat(totals.get("USD").investedAmount()).isEqualByComparingTo("4443.93");
        assertThat(totals.get("USD").marketValue()).isEqualByComparingTo("4793.13");

        // Unrealised gain and return, as the overview calculates them.
        BigDecimal gain = totals.get("INR").marketValue().subtract(totals.get("INR").investedAmount());
        assertThat(gain).isEqualByComparingTo("44210.17");
        assertThat(gain.multiply(BigDecimal.valueOf(100))
                .divide(totals.get("INR").investedAmount(), 2, java.math.RoundingMode.HALF_UP))
                .isEqualByComparingTo("12.65");
    }

    @Test
    void stockHoldingsReconcileWithTradesUsingAverageCost() {
        Map<String, HoldingResponse> holdings = holdingService.getDashboard(null, null).holdings().stream()
                .collect(Collectors.toMap(HoldingResponse::symbol, Function.identity()));

        // INFY: buy 10 @ 1,480 and 15 @ 1,525 → average 1,507; sell 5 → 20 × 1,507.
        assertThat(holdings.get("INFY").quantity()).isEqualByComparingTo("20");
        assertThat(holdings.get("INFY").investedAmount()).isEqualByComparingTo("30140.00");
        assertThat(holdings.get("INFY").marketValue()).isEqualByComparingTo("32967.00");
        assertThat(holdings.get("ITC").investedAmount()).isEqualByComparingTo("63145.00");
        assertThat(holdings.get("VOO").investedAmount()).isEqualByComparingTo("1710.93");
        assertThat(holdings.get("PPFCF").quantity()).isEqualByComparingTo("2508.508");
        assertThat(holdings.get("PPFCF").investedAmount()).isEqualByComparingTo("180000.00");

        holdings.values().stream()
                .filter(holding -> holding.transactionCount() > 0)
                .forEach(holding -> assertThat(holding.transactionQuantityMatched())
                        .as(holding.symbol()).isTrue());
    }

    @Test
    void portfolioHistorySumsEveryAccountsLatestSnapshot() {
        List<PortfolioHistoryPoint> history = holdingService.getPortfolioHistory(
                LocalDate.of(2026, 7, 1), TODAY);
        Map<LocalDate, PortfolioHistoryPoint> inr = history.stream()
                .filter(point -> point.currencyCode().equals("INR"))
                .collect(Collectors.toMap(PortfolioHistoryPoint::date, Function.identity()));

        assertThat(history).hasSize(12);
        assertThat(inr.keySet()).containsExactlyInAnyOrder(
                LocalDate.of(2026, 7, 31), LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 30), TODAY);
        assertThat(inr.get(LocalDate.of(2026, 7, 31)).marketValue()).isEqualByComparingTo("282633.22");
        assertThat(inr.get(LocalDate.of(2026, 9, 30)).marketValue()).isEqualByComparingTo("320424.85");
        assertThat(inr.get(TODAY).marketValue()).isEqualByComparingTo("393636.17");
        assertThat(inr.get(TODAY).investedAmount()).isEqualByComparingTo("349426.00");
        // Dates before the first snapshot produce no points rather than zeros.
        assertThat(holdingService.getPortfolioHistory(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31)))
                .isEmpty();
    }

    @Test
    void sellingMoreSharesThanHeldIsRejected() {
        HoldingResponse infy = holdingService.getDashboard(null, null).holdings().stream()
                .filter(holding -> holding.symbol().equals("INFY")).findFirst().orElseThrow();

        // Before the first buy (May 2026) nothing is held.
        assertThatThrownBy(() -> stockTransactionService.addTransaction(infy.id(),
                new StockTransactionRequest(StockTransactionType.SELL, LocalDate.of(2026, 4, 1),
                        BigDecimal.ONE, new BigDecimal("1400"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds the shares held");
        assertThatThrownBy(() -> stockTransactionService.addTransaction(infy.id(),
                new StockTransactionRequest(StockTransactionType.SELL, TODAY,
                        new BigDecimal("21"), new BigDecimal("1650"))))
                .isInstanceOf(IllegalArgumentException.class);

        // Deleting the first buy would leave the later sell uncovered.
        StockTransactionsResponse trades = stockTransactionService.getTransactions(infy.id());
        Long firstBuy = trades.transactions().get(0).id();
        stockTransactionService.deleteTransaction(trades.transactions().get(1).id());
        assertThatThrownBy(() -> stockTransactionService.deleteTransaction(firstBuy))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Map<String, BankAccountResponse> bankAccounts() {
        return bankAccountService.getAccounts().stream()
                .collect(Collectors.toMap(BankAccountResponse::accountName, Function.identity()));
    }

    // ---- Overview analytics ------------------------------------------------------------

    private OverviewAnalyticsResponse sixMonthAnalytics() {
        return analyticsService.getOverview(LocalDate.of(2026, 7, 1), TODAY);
    }

    @Test
    void comparesWithTheSameDaysSixMonthsEarlier() {
        OverviewAnalyticsResponse.PeriodComparison comparison = sixMonthAnalytics().comparison();
        assertThat(comparison.previousFromDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(comparison.previousToDate()).isEqualTo(LocalDate.of(2026, 6, 9));
        assertThat(comparison.previousIncome()).isEqualByComparingTo("949890.50");
        assertThat(comparison.previousExpense()).isEqualByComparingTo("349738.65");
        assertThat(comparison.previousNetCashFlow()).isEqualByComparingTo("600151.85");
        assertThat(comparison.previousSavingsRate()).isEqualByComparingTo("63.18");
        // (1046618.20 − 949890.50) ÷ 949890.50 × 100 = 10.18
        assertThat(comparison.incomeChangePercent()).isEqualByComparingTo("10.18");
        assertThat(comparison.expenseChangePercent()).isEqualByComparingTo("7.83");
        assertThat(comparison.netCashFlowChangePercent()).isEqualByComparingTo("11.55");
        // 63.97 − 63.18 percentage points
        assertThat(comparison.savingsRateChangePoints()).isEqualByComparingTo("0.79");
    }

    @Test
    void splitsSpendingIntoNeedsWantsAndPaymentMethods() {
        OverviewAnalyticsResponse.Spending spending = sixMonthAnalytics().spending();
        assertThat(spending.essentialExpense()).isEqualByComparingTo("302126.05");
        assertThat(spending.discretionaryExpense()).isEqualByComparingTo("75004.00");
        assertThat(spending.essentialSharePercent()).isEqualByComparingTo("80.11");
        assertThat(spending.days()).isEqualTo(162);
        // 377130.05 ÷ 162 days
        assertThat(spending.averageDailyExpense()).isEqualByComparingTo("2327.96");
        // Rent of 33,600 recurs from September; the most recent instance is reported.
        assertThat(spending.largestExpense().amount()).isEqualByComparingTo("33600.00");
        assertThat(spending.largestExpense().category()).isEqualTo(FinancialCategory.HOUSING);
        assertThat(spending.largestExpense().transactionDate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(spending.paymentMethods())
                .extracting(OverviewAnalyticsResponse.PaymentMethodShare::method,
                        share -> share.amount().toPlainString(),
                        OverviewAnalyticsResponse.PaymentMethodShare::count,
                        share -> share.sharePercent().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("BANK_TRANSFER", "212680.00", 7L, "56.39"),
                        org.assertj.core.groups.Tuple.tuple("CREDIT_CARD", "68704.00", 25L, "18.22"),
                        org.assertj.core.groups.Tuple.tuple("UPI", "59720.20", 26L, "15.84"),
                        org.assertj.core.groups.Tuple.tuple("DEBIT_CARD", "36025.85", 11L, "9.55"));
    }

    @Test
    void reportsTheSavingsRateOfEveryMonth() {
        assertThat(sixMonthAnalytics().monthlySavingsRates())
                .extracting(OverviewAnalyticsResponse.MonthlySavingsRate::month,
                        rate -> rate.savingsRate().toPlainString(),
                        OverviewAnalyticsResponse.MonthlySavingsRate::partial)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("2026-07", "58.82", false),
                        org.assertj.core.groups.Tuple.tuple("2026-08", "70.60", false),
                        org.assertj.core.groups.Tuple.tuple("2026-09", "42.71", false),
                        org.assertj.core.groups.Tuple.tuple("2026-10", "67.92", false),
                        org.assertj.core.groups.Tuple.tuple("2026-11", "68.90", false),
                        org.assertj.core.groups.Tuple.tuple("2026-12", "73.01", true));
    }

    @Test
    void addsUpNetWorthAndEmergencyCover() {
        OverviewAnalyticsResponse.NetWorth netWorth = sixMonthAnalytics().netWorth();
        assertThat(netWorth.bankBalance()).isEqualByComparingTo("1463439.75");
        assertThat(netWorth.cashBalance()).isEqualByComparingTo("7550.00");
        assertThat(netWorth.fixedDeposits()).isEqualByComparingTo("263162.25");
        assertThat(netWorth.investmentsInr()).isEqualByComparingTo("393636.17");
        assertThat(netWorth.totalInr()).isEqualByComparingTo("2127788.17");
        assertThat(netWorth.otherCurrencyInvestments()).singleElement().satisfies(usd -> {
            assertThat(usd.currencyCode()).isEqualTo("USD");
            assertThat(usd.amount()).isEqualByComparingTo("4793.13");
        });
        assertThat(netWorth.liquidAssets()).isEqualByComparingTo("1470989.75");
        // 1470989.75 ÷ 66545.21 average monthly expense
        assertThat(netWorth.emergencyFundMonths()).isEqualByComparingTo("22.11");
    }

    @Test
    void measuresSipCommitmentAgainstIncome() {
        OverviewAnalyticsResponse.Investing investing = sixMonthAnalytics().investing();
        // Flexi cap, Nifty 50, gold (quarterly) and the weekly USD plan; ELSS is paused
        // and the bluechip plan has ended.
        assertThat(investing.activePlans()).isEqualTo(4);
        assertThat(investing.monthlyCommitments())
                .extracting(OverviewAnalyticsResponse.CurrencyAmount::currencyCode,
                        amount -> amount.amount().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("INR", "20000.00"),
                        org.assertj.core.groups.Tuple.tuple("USD", "108.33"));
        // 20000 ÷ 176423.64 × 100
        assertThat(investing.investmentRatePercent()).isEqualByComparingTo("11.34");
        assertThat(investing.upcomingInstalments()).isSortedAccordingTo(
                java.util.Comparator.comparing(OverviewAnalyticsResponse.UpcomingInstalment::dueDate));
    }

    @Test
    void ranksHoldingsByReturnWithoutOverlap() {
        OverviewAnalyticsResponse.Movers movers = sixMonthAnalytics().movers();
        assertThat(movers.gainers()).extracting(HoldingReturn::symbol, r -> r.returnPercent().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("PPFCF", "17.58"),
                        org.assertj.core.groups.Tuple.tuple("RELIANCE", "12.61"),
                        org.assertj.core.groups.Tuple.tuple("AAPL", "9.46"));
        assertThat(movers.losers()).extracting(HoldingReturn::symbol, r -> r.returnPercent().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("HDFCBANK", "5.63"),
                        org.assertj.core.groups.Tuple.tuple("TCS", "5.88"),
                        org.assertj.core.groups.Tuple.tuple("VOO", "6.34"));
        assertThat(movers.largestPosition().symbol()).isEqualTo("PPFCF");
        assertThat(movers.largestPosition().portfolioSharePercent()).isEqualByComparingTo("53.77");
        assertThat(movers.largestPosition().gain()).isEqualByComparingTo("31642.82");
    }
}
