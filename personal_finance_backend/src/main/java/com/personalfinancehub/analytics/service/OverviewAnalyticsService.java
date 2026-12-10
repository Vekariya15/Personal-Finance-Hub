package com.personalfinancehub.analytics.service;

import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.CurrencyAmount;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.HoldingReturn;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.Investing;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.LargestExpense;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.MonthlySavingsRate;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.Movers;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.NetWorth;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.PaymentMethodShare;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.PeriodComparison;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.Spending;
import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse.UpcomingInstalment;
import com.personalfinancehub.bank.dto.BankAccountResponse;
import com.personalfinancehub.bank.service.BankAccountService;
import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.investment.holding.dto.HoldingResponse;
import com.personalfinancehub.investment.holding.dto.InvestmentDashboardResponse;
import com.personalfinancehub.investment.holding.service.InvestmentHoldingService;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import com.personalfinancehub.investment.sip.dto.SipPlanResponse;
import com.personalfinancehub.investment.sip.service.SipPlanService;
import com.personalfinancehub.service.FinancialTransactionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Derives the overview page's analytics from the cash-flow, bank, holdings and SIP
 * services. All arithmetic uses {@link BigDecimal}; see {@link OverviewAnalyticsResponse}
 * for every formula.
 */
@Service
@Transactional(readOnly = true)
public class OverviewAnalyticsService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int UPCOMING_DAYS = 30;
    private static final int MOVER_COUNT = 3;

    private final FinancialTransactionService transactionService;
    private final BankAccountService bankAccountService;
    private final InvestmentHoldingService holdingService;
    private final SipPlanService sipPlanService;
    private final Clock clock;

    public OverviewAnalyticsService(
            FinancialTransactionService transactionService,
            BankAccountService bankAccountService,
            InvestmentHoldingService holdingService,
            SipPlanService sipPlanService,
            ObjectProvider<Clock> clock) {
        this.transactionService = transactionService;
        this.bankAccountService = bankAccountService;
        this.holdingService = holdingService;
        this.sipPlanService = sipPlanService;
        this.clock = clock.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * Calculates the overview analytics for an inclusive period.
     *
     * @param fromDate inclusive start date
     * @param toDate inclusive end date
     * @return comparison, spending, savings trend, net worth, investing and mover KPIs
     * @throws IllegalArgumentException if a date is missing or the range is reversed
     */
    public OverviewAnalyticsResponse getOverview(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null || toDate == null) {
            throw new IllegalArgumentException("Both fromDate and toDate are required.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From date cannot be after to date");
        }
        PeriodFinancialSummaryResponse current = transactionService.getPeriodSummary(fromDate, toDate);
        List<FinancialTransactionResponse> expenses =
                transactionService.getTransactions(TransactionType.EXPENSE, null, fromDate, toDate);
        BigDecimal averageMonthlyExpense = decimalOrNull(current.averageMonthlyExpense());
        BigDecimal averageMonthlyIncome = decimalOrNull(current.averageMonthlyIncome());
        InvestmentDashboardResponse dashboard = holdingService.getDashboard(null, null);

        return new OverviewAnalyticsResponse(
                fromDate,
                toDate,
                comparison(current, fromDate, toDate),
                spending(expenses, new BigDecimal(current.expense()), fromDate, toDate),
                monthlySavingsRates(current, fromDate, toDate),
                netWorth(averageMonthlyExpense, dashboard),
                investing(averageMonthlyIncome),
                movers(dashboard.holdings()));
    }

    private PeriodComparison comparison(
            PeriodFinancialSummaryResponse current, LocalDate fromDate, LocalDate toDate) {
        long months = ChronoUnit.MONTHS.between(YearMonth.from(fromDate), YearMonth.from(toDate)) + 1;
        LocalDate previousFrom = fromDate.minusMonths(months);
        LocalDate previousTo = toDate.minusMonths(months);
        PeriodFinancialSummaryResponse previous =
                transactionService.getPeriodSummary(previousFrom, previousTo);

        BigDecimal currentRate = decimalOrNull(current.savingsRate());
        BigDecimal previousRate = decimalOrNull(previous.savingsRate());
        return new PeriodComparison(
                previousFrom,
                previousTo,
                new BigDecimal(previous.income()),
                new BigDecimal(previous.expense()),
                new BigDecimal(previous.netCashFlow()),
                previousRate,
                change(new BigDecimal(current.income()), new BigDecimal(previous.income())),
                change(new BigDecimal(current.expense()), new BigDecimal(previous.expense())),
                change(new BigDecimal(current.netCashFlow()), new BigDecimal(previous.netCashFlow())),
                currentRate == null || previousRate == null ? null : currentRate.subtract(previousRate));
    }

    private Spending spending(
            List<FinancialTransactionResponse> expenses,
            BigDecimal totalExpense,
            LocalDate fromDate,
            LocalDate toDate) {
        BigDecimal essential = BigDecimal.ZERO;
        FinancialTransactionResponse largest = null;
        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        Map<String, Long> countByMethod = new LinkedHashMap<>();
        for (FinancialTransactionResponse expense : expenses) {
            BigDecimal amount = new BigDecimal(expense.amount());
            if (expense.category().isEssential()) {
                essential = essential.add(amount);
            }
            // The list is newest first, so on a tie the most recent expense wins.
            if (largest == null || amount.compareTo(new BigDecimal(largest.amount())) > 0) {
                largest = expense;
            }
            String method = expense.paymentMethod() == null ? "UNSPECIFIED" : expense.paymentMethod().name();
            byMethod.merge(method, amount, BigDecimal::add);
            countByMethod.merge(method, 1L, Long::sum);
        }
        long days = ChronoUnit.DAYS.between(fromDate, toDate) + 1;
        List<PaymentMethodShare> methods = byMethod.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new PaymentMethodShare(
                        entry.getKey(),
                        money(entry.getValue()),
                        countByMethod.get(entry.getKey()),
                        percent(entry.getValue(), totalExpense)))
                .toList();
        return new Spending(
                money(essential),
                money(totalExpense.subtract(essential)),
                percent(essential, totalExpense),
                days,
                totalExpense.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP),
                largest == null ? null : new LargestExpense(
                        largest.description(),
                        largest.category(),
                        new BigDecimal(largest.amount()),
                        largest.transactionDate()),
                methods);
    }

    private List<MonthlySavingsRate> monthlySavingsRates(
            PeriodFinancialSummaryResponse summary, LocalDate fromDate, LocalDate toDate) {
        return summary.months().stream()
                .map(month -> {
                    YearMonth yearMonth = YearMonth.parse(month.month());
                    BigDecimal income = new BigDecimal(month.income());
                    boolean partial = yearMonth.atDay(1).isBefore(fromDate)
                            || yearMonth.atEndOfMonth().isAfter(toDate);
                    return new MonthlySavingsRate(
                            month.month(),
                            percent(new BigDecimal(month.netCashFlow()), income),
                            partial);
                })
                .toList();
    }

    private NetWorth netWorth(BigDecimal averageMonthlyExpense, InvestmentDashboardResponse dashboard) {
        BigDecimal bank = BigDecimal.ZERO;
        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal fixedDeposits = BigDecimal.ZERO;
        for (BankAccountResponse account : bankAccountService.getAccounts()) {
            switch (account.accountType()) {
                case BANK -> bank = bank.add(account.currentBalance());
                case CASH -> cash = cash.add(account.currentBalance());
                case FIXED_DEPOSIT -> fixedDeposits = fixedDeposits.add(account.currentBalance());
            }
        }
        BigDecimal investmentsInr = null;
        List<CurrencyAmount> otherCurrencies = new ArrayList<>();
        for (var total : dashboard.totalsByCurrency()) {
            long positions = dashboard.holdings().stream()
                    .filter(holding -> total.currencyCode().equals(holding.currencyCode()))
                    .count();
            boolean complete = total.marketValue() != null
                    && total.positionsWithMarketValue() == positions;
            if ("INR".equals(total.currencyCode())) {
                investmentsInr = complete ? money(total.marketValue()) : null;
            } else if (total.marketValue() != null) {
                otherCurrencies.add(new CurrencyAmount(total.currencyCode(), money(total.marketValue())));
            }
        }
        BigDecimal liquid = bank.add(cash);
        BigDecimal total = liquid.add(fixedDeposits)
                .add(investmentsInr == null ? BigDecimal.ZERO : investmentsInr);
        BigDecimal emergencyMonths = averageMonthlyExpense == null || averageMonthlyExpense.signum() <= 0
                ? null
                : liquid.divide(averageMonthlyExpense, 2, RoundingMode.HALF_UP);
        return new NetWorth(money(bank), money(cash), money(fixedDeposits), investmentsInr,
                money(total), otherCurrencies, money(liquid), emergencyMonths);
    }

    private Investing investing(BigDecimal averageMonthlyIncome) {
        LocalDate today = LocalDate.now(clock);
        List<SipPlanResponse> active = sipPlanService.getPlans().stream()
                .filter(plan -> plan.status() == SipPlanStatus.ACTIVE)
                .toList();
        Map<String, BigDecimal> commitments = new TreeMap<>();
        active.forEach(plan -> commitments.merge(
                plan.currencyCode(), plan.monthlyEquivalentAmount(), BigDecimal::add));
        BigDecimal inrCommitment = commitments.get("INR");
        BigDecimal investmentRate = inrCommitment == null || averageMonthlyIncome == null
                ? null
                : percent(inrCommitment, averageMonthlyIncome);
        List<UpcomingInstalment> upcoming = active.stream()
                .filter(plan -> plan.nextInstallmentDate() != null
                        && !plan.nextInstallmentDate().isAfter(today.plusDays(UPCOMING_DAYS)))
                .sorted(Comparator.comparing(SipPlanResponse::nextInstallmentDate)
                        .thenComparing(SipPlanResponse::schemeName))
                .map(plan -> new UpcomingInstalment(plan.schemeName(), money(plan.amount()),
                        plan.currencyCode(), plan.nextInstallmentDate()))
                .toList();
        return new Investing(
                active.size(),
                commitments.entrySet().stream()
                        .map(entry -> new CurrencyAmount(entry.getKey(), money(entry.getValue())))
                        .toList(),
                investmentRate,
                upcoming);
    }

    private Movers movers(List<HoldingResponse> holdings) {
        Map<String, BigDecimal> marketByCurrency = new TreeMap<>();
        holdings.stream()
                .filter(holding -> holding.marketValue() != null)
                .forEach(holding -> marketByCurrency.merge(
                        holding.currencyCode(), holding.marketValue(), BigDecimal::add));
        List<HoldingReturn> returns = holdings.stream()
                .filter(holding -> holding.marketValue() != null
                        && holding.investedAmount() != null
                        && holding.investedAmount().signum() > 0)
                .map(holding -> {
                    BigDecimal gain = holding.marketValue().subtract(holding.investedAmount());
                    return new HoldingReturn(
                            holding.symbol(),
                            holding.assetName(),
                            holding.assetType(),
                            holding.currencyCode(),
                            money(holding.investedAmount()),
                            money(holding.marketValue()),
                            money(gain),
                            percent(gain, holding.investedAmount()),
                            percent(holding.marketValue(), marketByCurrency.get(holding.currencyCode())));
                })
                .sorted(Comparator.comparing(HoldingReturn::returnPercent).reversed()
                        .thenComparing(HoldingReturn::symbol))
                .toList();
        int gainerCount = Math.min(MOVER_COUNT, (returns.size() + 1) / 2);
        List<HoldingReturn> gainers = returns.subList(0, gainerCount);
        List<HoldingReturn> remaining = returns.subList(gainerCount, returns.size());
        List<HoldingReturn> losers = new ArrayList<>(remaining.subList(
                Math.max(0, remaining.size() - MOVER_COUNT), remaining.size()));
        java.util.Collections.reverse(losers);
        HoldingReturn largest = returns.stream()
                .max(Comparator.comparing(HoldingReturn::portfolioSharePercent))
                .orElse(null);
        return new Movers(List.copyOf(gainers), List.copyOf(losers), largest);
    }

    /** {@code (current − previous) ÷ |previous| × 100}, or {@code null} when previous is zero. */
    static BigDecimal change(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(HUNDRED)
                .divide(previous.abs(), 2, RoundingMode.HALF_UP);
    }

    /** {@code part ÷ whole × 100}, or {@code null} when whole is zero or missing. */
    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return null;
        }
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal decimalOrNull(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
