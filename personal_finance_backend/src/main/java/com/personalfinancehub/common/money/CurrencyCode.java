package com.personalfinancehub.common.money;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * ISO-4217 style currency code (or documented crypto ticker of length 3–8).
 * Value object — never a floating-point amount.
 */
public record CurrencyCode(String value) {

    private static final Pattern CODE = Pattern.compile("[A-Z]{3,8}");

    public CurrencyCode {
        Objects.requireNonNull(value, "currency");
        String normalized = value.trim().toUpperCase();
        if (!CODE.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid currency code: " + value);
        }
        value = normalized;
    }

    public static CurrencyCode inr() {
        return new CurrencyCode("INR");
    }

    @Override
    public String toString() {
        return value;
    }
}
