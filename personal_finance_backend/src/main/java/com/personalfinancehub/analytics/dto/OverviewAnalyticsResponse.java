package com.personalfinancehub.analytics.dto;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Derived KPIs for the overview page. Every amount is exact (two decimals) and every
 * percentage is rounded half-up to two decimals; a ratio is {@code null} whenever its
 * denominator is zero or missing, never zero.
 *
 * @param fromDate inclusive start of the analysed period
 * @param toDate inclusive end of the analysed period
 * @param comparison change against the previous period of the same length
 * @param spending composition of expenses in the period
 * @param monthlySavingsRates savings rate for each month of the period, oldest first
 * @param netWorth current balances and portfolio value
 * @param investing SIP commitments and upcoming instalments
 * @param movers best and worst holdings by return
 */
public record OverviewAnalyticsResponse(
        LocalDate fromDate,
        LocalDate toDate,
        PeriodComparison comparison,
        Spending spending,
        List<MonthlySavingsRate> monthlySavingsRates,
        NetWorth netWorth,
        Investing investing,
        Movers movers
) {

    /**
     * The previous period ends the same number of months before {@code toDate} as the
     * period has months, so a month-to-date period is compared with the same days of
     * earlier months.
     *
     * @param previousFromDate inclusive start of the previous period
     * @param previousToDate inclusive end of the previous period
     * @param previousIncome previous income
     * @param previousExpense previous expenses
     * @param previousNetCashFlow previous income minus expenses
     * @param previousSavingsRate previous savings rate, or {@code null} without income
     * @param incomeChangePercent {@code (current − previous) ÷ previous × 100}
     * @param expenseChangePercent same formula for expenses
     * @param netCashFlowChangePercent same formula, divided by the previous value's magnitude
     * @param savingsRateChangePoints current minus previous savings rate, in percentage points
     */
    public record PeriodComparison(
            LocalDate previousFromDate,
            LocalDate previousToDate,
            BigDecimal previousIncome,
            BigDecimal previousExpense,
            BigDecimal previousNetCashFlow,
            BigDecimal previousSavingsRate,
            BigDecimal incomeChangePercent,
            BigDecimal expenseChangePercent,
            BigDecimal netCashFlowChangePercent,
            BigDecimal savingsRateChangePoints) {
    }

    /**
     * @param essentialExpense expenses in essential categories (needs)
     * @param discretionaryExpense all other expenses (wants)
     * @param essentialSharePercent essential share of all expenses
     * @param days days in the period, inclusive
     * @param averageDailyExpense expenses divided by {@code days}
     * @param largestExpense the single largest expense, or {@code null}
     * @param paymentMethods expenses by payment method, largest first
     */
    public record Spending(
            BigDecimal essentialExpense,
            BigDecimal discretionaryExpense,
            BigDecimal essentialSharePercent,
            long days,
            BigDecimal averageDailyExpense,
            LargestExpense largestExpense,
            List<PaymentMethodShare> paymentMethods) {
    }

    /**
     * @param description expense description
     * @param category expense category
     * @param amount expense amount
     * @param transactionDate date of the expense
     */
    public record LargestExpense(
            String description, FinancialCategory category, BigDecimal amount, LocalDate transactionDate) {
    }

    /**
     * @param method payment method, or {@code UNSPECIFIED} when none was recorded
     * @param amount expenses paid this way
     * @param count number of expenses
     * @param sharePercent share of all expenses
     */
    public record PaymentMethodShare(String method, BigDecimal amount, long count, BigDecimal sharePercent) {
    }

    /**
     * @param month month in {@code YYYY-MM} form
     * @param savingsRate the month's savings rate, or {@code null} without income
     * @param partial whether the period covers only part of the month
     */
    public record MonthlySavingsRate(String month, BigDecimal savingsRate, boolean partial) {
    }

    /**
     * Balances as they stand today, regardless of the selected period. Bank accounts
     * and fixed deposits are recorded in INR.
     *
     * @param bankBalance sum of bank-account balances
     * @param cashBalance sum of cash-wallet balances
     * @param fixedDeposits sum of fixed-deposit balances
     * @param investmentsInr INR portfolio market value, or {@code null} when any INR
     *        position lacks a market value
     * @param totalInr bank + cash + fixed deposits + INR investments
     * @param otherCurrencyInvestments market value of holdings in other currencies,
     *        which are not converted into the INR total
     * @param liquidAssets bank + cash
     * @param emergencyFundMonths liquid assets divided by the period's average monthly
     *        expense, or {@code null} without a complete month of expenses
     */
    public record NetWorth(
            BigDecimal bankBalance,
            BigDecimal cashBalance,
            BigDecimal fixedDeposits,
            BigDecimal investmentsInr,
            BigDecimal totalInr,
            List<CurrencyAmount> otherCurrencyInvestments,
            BigDecimal liquidAssets,
            BigDecimal emergencyFundMonths) {
    }

    /**
     * @param currencyCode ISO currency code
     * @param amount amount in that currency
     */
    public record CurrencyAmount(String currencyCode, BigDecimal amount) {
    }

    /**
     * @param activePlans running SIP plans
     * @param monthlyCommitments monthly-equivalent SIP amounts per currency
     * @param investmentRatePercent INR monthly SIP commitment divided by the period's
     *        average monthly income
     * @param upcomingInstalments instalments due within 30 days of today, soonest first
     */
    public record Investing(
            int activePlans,
            List<CurrencyAmount> monthlyCommitments,
            BigDecimal investmentRatePercent,
            List<UpcomingInstalment> upcomingInstalments) {
    }

    /**
     * @param schemeName SIP scheme
     * @param amount instalment amount
     * @param currencyCode instalment currency
     * @param dueDate next instalment date
     */
    public record UpcomingInstalment(String schemeName, BigDecimal amount, String currencyCode, LocalDate dueDate) {
    }

    /**
     * @param gainers up to three holdings with the highest return, best first
     * @param losers up to three holdings with the lowest return, worst first; a holding
     *        appears in only one list
     * @param largestPosition the position with the largest share of its currency's
     *        market value, or {@code null}
     */
    public record Movers(List<HoldingReturn> gainers, List<HoldingReturn> losers, HoldingReturn largestPosition) {
    }

    /**
     * @param symbol instrument symbol
     * @param assetName instrument name
     * @param assetType asset class
     * @param currencyCode holding currency
     * @param investedAmount cost basis
     * @param marketValue market value
     * @param gain market value minus cost basis
     * @param returnPercent {@code gain ÷ investedAmount × 100}
     * @param portfolioSharePercent share of the currency's total market value
     */
    public record HoldingReturn(
            String symbol,
            String assetName,
            InvestmentAssetType assetType,
            String currencyCode,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            BigDecimal gain,
            BigDecimal returnPercent,
            BigDecimal portfolioSharePercent) {
    }
}
