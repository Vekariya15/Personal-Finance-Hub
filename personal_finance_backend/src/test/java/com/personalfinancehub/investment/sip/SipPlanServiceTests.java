package com.personalfinancehub.investment.sip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.personalfinancehub.investment.sip.domain.SipFrequency;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import com.personalfinancehub.investment.sip.dto.SipPlanRequest;
import com.personalfinancehub.investment.sip.dto.SipPlanResponse;
import com.personalfinancehub.investment.sip.entity.SipPlan;
import com.personalfinancehub.investment.sip.repository.SipPlanRepository;
import com.personalfinancehub.investment.sip.service.impl.SipPlanServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

/** Verifies SIP monthly-equivalent and next-instalment calculations. */
class SipPlanServiceTests {

    private final SipPlanRepository repository = mock(SipPlanRepository.class);
    private final SipPlanServiceImpl service = new SipPlanServiceImpl(repository);

    private SipPlanResponse create(String amount, SipFrequency frequency, LocalDate start,
            LocalDate end, SipPlanStatus status) {
        when(repository.save(any(SipPlan.class))).thenAnswer(invocation -> invocation.getArgument(0));
        return service.createPlan(new SipPlanRequest(
                "Test fund", new BigDecimal(amount), "INR", frequency, start, end, status));
    }

    @Test
    void monthlyEquivalentConvertsEachFrequency() {
        LocalDate future = LocalDate.now().plusDays(3);
        // Weekly: 1,000 × 52 ÷ 12 = 4,333.33.
        assertThat(create("1000", SipFrequency.WEEKLY, future, null, SipPlanStatus.ACTIVE)
                .monthlyEquivalentAmount()).isEqualByComparingTo("4333.33");
        assertThat(create("2500", SipFrequency.MONTHLY, future, null, SipPlanStatus.ACTIVE)
                .monthlyEquivalentAmount()).isEqualByComparingTo("2500.00");
        // Quarterly: 10,000 ÷ 3 = 3,333.33.
        assertThat(create("10000", SipFrequency.QUARTERLY, future, null, SipPlanStatus.ACTIVE)
                .monthlyEquivalentAmount()).isEqualByComparingTo("3333.33");
    }

    @Test
    void futureStartIsTheNextInstalmentAndPausedPlansHaveNone() {
        LocalDate future = LocalDate.now().plusDays(10);
        assertThat(create("500", SipFrequency.MONTHLY, future, null, SipPlanStatus.ACTIVE)
                .nextInstallmentDate()).isEqualTo(future);
        assertThat(create("500", SipFrequency.MONTHLY, future, null, SipPlanStatus.PAUSED)
                .nextInstallmentDate()).isNull();
    }

    @Test
    void monthlyInstalmentIsNeverInThePastAndClampsToShortMonths() {
        LocalDate start = YearMonth.now().minusMonths(4).atDay(1);
        LocalDate next = create("500", SipFrequency.MONTHLY, start, null, SipPlanStatus.ACTIVE)
                .nextInstallmentDate();
        assertThat(next).isAfterOrEqualTo(LocalDate.now());
        assertThat(next.getDayOfMonth()).isEqualTo(1);
        assertThat(next).isBefore(LocalDate.now().plusMonths(1).plusDays(1));

        // Started on the 31st: every next date is the 31st or the month's last day.
        LocalDate thirtyFirst = LocalDate.of(2025, 1, 31);
        LocalDate clamped = create("500", SipFrequency.MONTHLY, thirtyFirst, null, SipPlanStatus.ACTIVE)
                .nextInstallmentDate();
        assertThat(clamped.getDayOfMonth())
                .isEqualTo(Math.min(31, YearMonth.from(clamped).lengthOfMonth()));
    }

    @Test
    void weeklyInstalmentFallsOnTheStartWeekday() {
        LocalDate start = LocalDate.now().minusDays(17);
        LocalDate next = create("100", SipFrequency.WEEKLY, start, null, SipPlanStatus.ACTIVE)
                .nextInstallmentDate();
        assertThat(next.getDayOfWeek()).isEqualTo(start.getDayOfWeek());
        assertThat(next).isBetween(LocalDate.now(), LocalDate.now().plusDays(6));
    }

    @Test
    void endedPlansAreCompletedAndInvalidDatesAreRejected() {
        SipPlanResponse ended = create("500", SipFrequency.MONTHLY, LocalDate.now().minusYears(2),
                LocalDate.now().minusDays(1), SipPlanStatus.ACTIVE);
        assertThat(ended.status()).isEqualTo(SipPlanStatus.COMPLETED);
        assertThat(ended.nextInstallmentDate()).isNull();

        assertThatThrownBy(() -> create("500", SipFrequency.MONTHLY, LocalDate.now(),
                LocalDate.now().minusDays(1), SipPlanStatus.ACTIVE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> create("500", SipFrequency.MONTHLY, LocalDate.now(), null,
                SipPlanStatus.COMPLETED))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
