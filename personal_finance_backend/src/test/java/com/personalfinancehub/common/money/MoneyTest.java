package com.personalfinancehub.common.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void addsSameCurrencyWithoutDouble() {
        Money a = Money.of("10.10", "INR");
        Money b = Money.of("0.15", "INR");
        assertThat(a.add(b).amount().toPlainString()).isEqualTo("10.25");
    }

    @Test
    void rejectsCurrencyMismatch() {
        assertThatThrownBy(() -> Money.of("1", "INR").add(Money.of("1", "USD")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
