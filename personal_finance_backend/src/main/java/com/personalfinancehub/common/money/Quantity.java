package com.personalfinancehub.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Quantity(BigDecimal value) {

    public static final int SCALE = 8;

    public Quantity {
        Objects.requireNonNull(value, "quantity");
        value = value.setScale(SCALE, RoundingMode.HALF_EVEN);
    }

    public static Quantity of(String raw) {
        return new Quantity(new BigDecimal(raw));
    }

    public Quantity add(Quantity other) {
        return new Quantity(value.add(other.value));
    }
}
