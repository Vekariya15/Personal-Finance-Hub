package com.personalfinancehub.dto;

import com.personalfinancehub.enums.FinancialCategory;
import java.time.LocalDate;
import java.util.List;

/**
 * Cash-flow KPIs for an inclusive date range, calculated with decimal arithmetic.
 *
 * <p>Amounts are plain strings with two decimals. {@code savingsRate} is
 * {@code (income - expense) / income * 100}, or {@code null} when there is no income.
 * Monthly averages divide by the calendar months the range covers completely
 * (including months with no transactions), so a partly elapsed month never skews them;
 * they are {@code null} when no month is complete.</p>
 *
 * @param fromDate effective inclusive start, or {@code null} when there is no data
 * @param toDate effective inclusive end, or {@code null} when there is no data
 * @param income total income
 * @param expense total expenses
 * @param netCashFlow income minus expenses
 * @param savingsRate net cash flow as a percentage of income, two decimals
 * @param incomeCount number of income transactions
 * @param expenseCount number of expense transactions
 * @param monthCount calendar months the range touches
 * @param fullMonthCount calendar months the range covers completely
 * @param averageMonthlyIncome income in complete months divided by {@code fullMonthCount}
 * @param averageMonthlyExpense expenses in complete months divided by {@code fullMonthCount}
 * @param months one entry per calendar month, oldest first
 * @param incomeCategories income totals per category, largest first
 * @param expenseCategories expense totals per category, largest first
 */
public record PeriodFinancialSummaryResponse(
        LocalDate fromDate,
        LocalDate toDate,
        String income,
        String expense,
        String netCashFlow,
        String savingsRate,
        long incomeCount,
        long expenseCount,
        int monthCount,
        int fullMonthCount,
        String averageMonthlyIncome,
        String averageMonthlyExpense,
        List<MonthlyCashFlow> months,
        List<CategoryTotal> incomeCategories,
        List<CategoryTotal> expenseCategories
) {

    /**
     * Totals for one calendar month.
     *
     * @param month month in {@code YYYY-MM} form
     * @param income income in the month
     * @param expense expenses in the month
     * @param netCashFlow income minus expenses
     */
    public record MonthlyCashFlow(String month, String income, String expense, String netCashFlow) {
    }

    /**
     * Total for one category.
     *
     * @param category transaction category
     * @param amount category total
     * @param count number of transactions
     * @param sharePercent share of the type's total, two decimals
     */
    public record CategoryTotal(
            FinancialCategory category, String amount, long count, String sharePercent) {
    }
}
