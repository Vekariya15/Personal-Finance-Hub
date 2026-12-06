package com.personalfinancehub.investment.sip.service.impl;

import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.investment.sip.domain.SipFrequency;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import com.personalfinancehub.investment.sip.dto.SipPlanRequest;
import com.personalfinancehub.investment.sip.dto.SipPlanResponse;
import com.personalfinancehub.investment.sip.entity.SipPlan;
import com.personalfinancehub.investment.sip.repository.SipPlanRepository;
import com.personalfinancehub.investment.sip.service.SipPlanService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SipPlanServiceImpl implements SipPlanService {

    private final SipPlanRepository repository;

    public SipPlanServiceImpl(SipPlanRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<SipPlanResponse> getPlans() {
        return repository.findAllByOrderByStatusAscSchemeNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SipPlanResponse createPlan(SipPlanRequest request) {
        validateDates(request);
        SipPlan plan = new SipPlan(
                request.schemeName().trim(),
                request.amount(),
                request.currencyCode().trim().toUpperCase(Locale.ROOT),
                request.frequency(),
                request.startDate(),
                request.endDate(),
                request.status());
        return toResponse(repository.save(plan));
    }

    @Override
    @Transactional
    public SipPlanResponse updatePlan(Long id, SipPlanRequest request) {
        validateDates(request);
        SipPlan plan = findPlan(id);
        plan.update(
                request.schemeName().trim(),
                request.amount(),
                request.currencyCode().trim().toUpperCase(Locale.ROOT),
                request.frequency(),
                request.startDate(),
                request.endDate(),
                request.status());
        return toResponse(repository.save(plan));
    }

    @Override
    @Transactional
    public void deletePlan(Long id) {
        repository.delete(findPlan(id));
    }

    private SipPlan findPlan(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SIP plan not found: " + id));
    }

    private void validateDates(SipPlanRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new IllegalArgumentException("SIP end date cannot be before its start date.");
        }
        if (request.status() == SipPlanStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "SIP status is completed automatically from its end date.");
        }
    }

    private SipPlanResponse toResponse(SipPlan plan) {
        LocalDate today = LocalDate.now();
        SipPlanStatus status = plan.getStatus();
        if (plan.getEndDate() != null && plan.getEndDate().isBefore(today)) {
            status = SipPlanStatus.COMPLETED;
        }
        LocalDate nextInstallment = status == SipPlanStatus.ACTIVE
                ? nextInstallmentDate(plan, today)
                : null;
        return new SipPlanResponse(
                plan.getId(),
                plan.getSchemeName(),
                plan.getAmount(),
                plan.getCurrencyCode(),
                plan.getFrequency(),
                plan.getStartDate(),
                plan.getEndDate(),
                status,
                monthlyEquivalent(plan.getAmount(), plan.getFrequency()),
                nextInstallment);
    }

    private BigDecimal monthlyEquivalent(BigDecimal amount, SipFrequency frequency) {
        return switch (frequency) {
            case WEEKLY -> amount.multiply(BigDecimal.valueOf(52))
                    .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            case MONTHLY -> amount.setScale(2, RoundingMode.HALF_UP);
            case QUARTERLY -> amount.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
        };
    }

    private LocalDate nextInstallmentDate(SipPlan plan, LocalDate today) {
        LocalDate start = plan.getStartDate();
        if (start.isAfter(today)) {
            return start;
        }
        LocalDate next;
        if (plan.getFrequency() == SipFrequency.WEEKLY) {
            long elapsedDays = ChronoUnit.DAYS.between(start, today);
            next = start.plusWeeks(elapsedDays / 7);
            if (next.isBefore(today)) {
                next = next.plusWeeks(1);
            }
        } else {
            int intervalMonths = plan.getFrequency() == SipFrequency.MONTHLY ? 1 : 3;
            long elapsedMonths = ChronoUnit.MONTHS.between(
                    YearMonth.from(start), YearMonth.from(today));
            long periods = elapsedMonths / intervalMonths;
            next = installmentInMonth(start, periods * intervalMonths);
            if (next.isBefore(today)) {
                next = installmentInMonth(start, (periods + 1) * intervalMonths);
            }
        }
        return plan.getEndDate() != null && next.isAfter(plan.getEndDate()) ? null : next;
    }

    private LocalDate installmentInMonth(LocalDate start, long monthsAfterStart) {
        YearMonth targetMonth = YearMonth.from(start).plusMonths(monthsAfterStart);
        return targetMonth.atDay(Math.min(start.getDayOfMonth(), targetMonth.lengthOfMonth()));
    }
}
