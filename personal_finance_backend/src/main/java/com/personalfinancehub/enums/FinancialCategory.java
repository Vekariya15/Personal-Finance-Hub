package com.personalfinancehub.enums;

public enum FinancialCategory {

    // Income categories
    SALARY(TransactionType.INCOME),
    BUSINESS_INCOME(TransactionType.INCOME),
    FREELANCE(TransactionType.INCOME),
    RENTAL_INCOME(TransactionType.INCOME),
    INTEREST_INCOME(TransactionType.INCOME),
    DIVIDEND_INCOME(TransactionType.INCOME),
    OTHER_INCOME(TransactionType.INCOME),

    // Expense categories
    HOUSING(TransactionType.EXPENSE),
    UTILITIES(TransactionType.EXPENSE),
    GROCERIES(TransactionType.EXPENSE),
    FOOD_DINING(TransactionType.EXPENSE),
    TRANSPORT(TransactionType.EXPENSE),
    HEALTHCARE(TransactionType.EXPENSE),
    SHOPPING(TransactionType.EXPENSE),
    EDUCATION(TransactionType.EXPENSE),
    ENTERTAINMENT(TransactionType.EXPENSE),
    TRAVEL(TransactionType.EXPENSE),
    INSURANCE(TransactionType.EXPENSE),
    SUBSCRIPTIONS(TransactionType.EXPENSE),
    OTHER_EXPENSE(TransactionType.EXPENSE);

    private final TransactionType transactionType;

    FinancialCategory(TransactionType transactionType) {
        this.transactionType = transactionType;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    /**
     * Reports whether an expense category is an essential need (housing, bills, food at
     * home, health, insurance, education, commuting) rather than a discretionary want.
     *
     * @return {@code true} for essential expense categories; {@code false} otherwise,
     *         including every income category
     */
    public boolean isEssential() {
        return switch (this) {
            case HOUSING, UTILITIES, GROCERIES, HEALTHCARE, INSURANCE, EDUCATION, TRANSPORT -> true;
            default -> false;
        };
    }
}
