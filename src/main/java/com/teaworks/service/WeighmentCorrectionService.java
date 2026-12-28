package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.CorrectionAuditInput;
import com.teaworks.model.Field;
import com.teaworks.model.NetWeightBreakdown;
import com.teaworks.model.NetWeightInput;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.model.WorkDay;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.WeighmentRepository;
import com.teaworks.repository.WorkDayRepository;
import com.teaworks.util.NetWeightCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class WeighmentCorrectionService {

    private final WeighmentRepository weighmentRepository;
    private final MasterDataRepository masterDataRepository;
    private final WorkDayRepository workDayRepository;
    private final RateCardRepository rateCardRepository;
    private final WeighmentValidator weighmentValidator;
    private final AuditService auditService;

    public WeighmentCorrectionService(
            WeighmentRepository weighmentRepository,
            MasterDataRepository masterDataRepository,
            WorkDayRepository workDayRepository,
            RateCardRepository rateCardRepository,
            WeighmentValidator weighmentValidator,
            AuditService auditService
    ) {
        this.weighmentRepository = weighmentRepository;
        this.masterDataRepository = masterDataRepository;
        this.workDayRepository = workDayRepository;
        this.rateCardRepository = rateCardRepository;
        this.weighmentValidator = weighmentValidator;
        this.auditService = auditService;
    }

    @Transactional
    public Weighment correctSameDayBySupervisor(WeighmentCorrectionRequest request) {
        Weighment existing = requireWeighment(request.weighmentId());
        WorkDay day = requireWorkDayForField(existing.workDate(), existing.fieldId());
        if (day.closed()) {
            throw new ValidationException("Day is closed. Only the Clerk can correct closed-day weighments.");
        }
        if (existing.enteredBy() != request.correctedBy()) {
            throw new ValidationException("Supervisors can only correct their own weighments on the same day.");
        }
        return applyCorrection(existing, request);
    }

    @Transactional
    public Weighment correctClosedDayByClerk(WeighmentCorrectionRequest request) {
        Weighment existing = requireWeighment(request.weighmentId());
        WorkDay day = requireWorkDayForField(existing.workDate(), existing.fieldId());
        if (!day.closed()) {
            throw new ValidationException("Work day is still open. Supervisor must correct or close the day first.");
        }
        if (rateCardRepository.isPluckerDateInsideFinalisedWeek(existing.pluckerId(), existing.workDate())) {
            throw new ValidationException(
                    "Week is already finalised. Use an approved re-check request to issue an adjustment.");
        }
        return applyCorrection(existing, request);
    }

    public Weighment applyVerifiedCorrection(Weighment existing, WeighmentCorrectionRequest request) {
        return applyCorrection(existing, request);
    }

    private Weighment applyCorrection(Weighment existing, WeighmentCorrectionRequest request) {
        validateCorrectionReason(request.correctionReason());
        weighmentValidator.validateGrossWithinMax(request.newGrossKg());
        weighmentValidator.validateRejectionReason(request.newRejectedKg(), request.newRejectionReason());

        NetWeightBreakdown breakdown = NetWeightCalculator.calculate(new NetWeightInput(
                request.newGrossKg(), existing.tareKg(), existing.wetLeafPct(), request.newRejectedKg()
        ));
        Weighment updated = new Weighment(
                existing.id(), existing.workDate(), existing.roundNo(), existing.pluckerId(),
                existing.fieldId(), existing.basketId(), breakdown.grossKg(), existing.tareKg(),
                existing.wetLeafPct(), breakdown.wetLeafKg(), breakdown.rejectedKg(),
                weighmentValidator.normalizeRejectionReason(request.newRejectedKg(), request.newRejectionReason()),
                breakdown.netKg(), existing.enteredBy()
        );
        weighmentRepository.updateWeights(updated);
        auditService.recordWeighmentCorrection(AuditEntry.forWeighmentCorrection(new CorrectionAuditInput(
                existing.id(), existing.pluckerId(), formatSnapshot(existing), formatSnapshot(updated),
                request.correctedBy(), request.correctionReason().trim()
        )));
        return updated;
    }

    private Weighment requireWeighment(long weighmentId) {
        return weighmentRepository.findById(weighmentId)
                .orElseThrow(() -> new ValidationException("Weighment not found: " + weighmentId));
    }

    private WorkDay requireWorkDayForField(LocalDate workDate, long fieldId) {
        Field field = masterDataRepository.findAllFields().stream()
                .filter(f -> f.id() == fieldId)
                .findFirst()
                .orElseThrow(() -> new ValidationException("Field not found for id: " + fieldId));
        return workDayRepository.findByDateAndDivision(workDate, field.division())
                .orElseThrow(() -> new ValidationException(
                        "Work day not found for " + field.division() + " on " + workDate));
    }

    private void validateCorrectionReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("A reason is required for every weighment correction.");
        }
    }

    private String formatSnapshot(Weighment w) {
        return "gross=" + w.grossKg() + ", rejected=" + w.rejectedKg() + ", net=" + w.netKg();
    }
}
