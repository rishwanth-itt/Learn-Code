package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceStatus;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.WageSlip;
import com.teaworks.model.WageSlipStatus;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.WageSlipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class WageFinalisationService {

    private final WageWeekPolicy weekPolicy;
    private final WageSlipRepository wageSlipRepository;
    private final AdvanceRepository advanceRepository;
    private final AuditService auditService;

    public WageFinalisationService(
            WageWeekPolicy weekPolicy,
            WageSlipRepository wageSlipRepository,
            AdvanceRepository advanceRepository,
            AuditService auditService
    ) {
        this.weekPolicy = weekPolicy;
        this.wageSlipRepository = wageSlipRepository;
        this.advanceRepository = advanceRepository;
        this.auditService = auditService;
    }

    @Transactional
    public int finaliseWeek(LocalDate weekStart, long clerkId) {
        LocalDate weekEnd = weekPolicy.resolveWeekEnd(weekStart);
        List<WageSlip> slips = wageSlipRepository.findSlipsByWeek(weekStart);
        ensureSlipsReadyToFinalise(slips, weekStart, weekEnd);

        for (WageSlip slip : slips) {
            applyAdvanceRecoveryIfAny(slip);
        }
        wageSlipRepository.finaliseWeek(weekStart, clerkId);
        auditService.record(
                AuditEntry.forFinaliseWeek(weekStart + " to " + weekEnd, slips.size(), clerkId)
        );
        return slips.size();
    }

    private void ensureSlipsReadyToFinalise(List<WageSlip> slips, LocalDate weekStart, LocalDate weekEnd) {
        if (slips.isEmpty()) {
            throw new ValidationException("No draft wage slips found for week starting " + weekStart);
        }
        boolean hasDrafts = slips.stream().anyMatch(s -> s.status() == WageSlipStatus.DRAFT);
        if (!hasDrafts) {
            throw new ValidationException("Week " + weekStart + " is already finalised.");
        }
        if (wageSlipRepository.countPendingRechecksForWeek(weekStart, weekEnd) > 0) {
            throw new ValidationException("Cannot finalise while re-check requests for this week are pending.");
        }
    }

    private void applyAdvanceRecoveryIfAny(WageSlip slip) {
        if (slip.advanceRecovered().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Advance advance = advanceRepository.findActiveByPlucker(slip.pluckerId()).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Active advance missing for " + slip.pluckerCode()));
        BigDecimal newBalance = advance.balance().subtract(slip.advanceRecovered());
        if (newBalance.compareTo(BigDecimal.ZERO) <= 0) {
            advanceRepository.updateBalance(advance.id(), BigDecimal.ZERO, AdvanceStatus.CLOSED);
        } else {
            advanceRepository.updateBalance(advance.id(), newBalance, AdvanceStatus.ACTIVE);
        }
    }
}
