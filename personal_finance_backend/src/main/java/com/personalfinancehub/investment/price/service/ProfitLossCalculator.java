package com.personalfinancehub.investment.price.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Profit/loss arithmetic for a position. All methods return null when an input is missing,
 * rather than treating unknown amounts as zero.
 */
public final class ProfitLossCalculator {

    private ProfitLossCalculator() {
    }

    /** Amount paid: the recorded invested amount, else quantity × average purchase price. */
    public static BigDecimal effectiveInvestment(
            BigDecimal investedAmount, BigDecimal quantity, BigDecimal averagePrice) {
        if (investedAmount != null) {
            return investedAmount;
        }
        if (quantity == null || averagePrice == null) {
            return null;
        }
        return quantity.multiply(averagePrice).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal currentValue(BigDecimal price, BigDecimal quantity) {
        if (price == null || quantity == null) {
            return null;
        }
        return price.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
    }

    /** Per-unit price implied by a stored market value. */
    public static BigDecimal impliedPrice(BigDecimal marketValue, BigDecimal quantity) {
        if (marketValue == null || quantity == null || quantity.signum() == 0) {
            return null;
        }
        return marketValue.divide(quantity, 4, RoundingMode.HALF_UP);
    }

    public static BigDecimal profitLoss(BigDecimal currentValue, BigDecimal investment) {
        if (currentValue == null || investment == null) {
            return null;
        }
        return currentValue.subtract(investment).setScale(2, RoundingMode.HALF_UP);
    }

    /** P&L as a percentage of the investment, two decimals; null when nothing was invested. */
    public static BigDecimal profitLossPercent(BigDecimal profitLoss, BigDecimal investment) {
        if (profitLoss == null || investment == null || investment.signum() <= 0) {
            return null;
        }
        return profitLoss.multiply(BigDecimal.valueOf(100))
                .divide(investment, 2, RoundingMode.HALF_UP);
    }
}
