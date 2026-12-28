package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AuditAction;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.Plucker;
import com.teaworks.model.RaiseRecheckInput;
import com.teaworks.model.RecheckAuditInput;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.RecheckStatus;
import com.teaworks.model.ReviewRecheckInput;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.RecheckRepository;
import com.teaworks.repository.RecheckRepository.NewRecheckRow;
import com.teaworks.repository.RecheckRepository.ReviewUpdate;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WeighmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class RecheckService {

    private static final String DEFAULT_WINDOW_DAYS = "2";

    private final PluckerSelfService pluckerSelfService;
    private final WeighmentRepository weighmentRepository;
    private final RecheckRepository recheckRepository;
    private final RateCardRepository rateCardRepository;
    private final SettingsRepository settingsRepository;
    private final WeighmentCorrectionService correctionService;
    private final PostFinalisationAdjustmentService adjustmentService;
    private final AuditService auditService;

    public RecheckService(
            PluckerSelfService pluckerSelfService,
            WeighmentRepository weighmentRepository,
            RecheckRepository recheckRepository,
            RateCardRepository rateCardRepository,
            SettingsRepository settingsRepository,
            WeighmentCorrectionService correctionService,
            PostFinalisationAdjustmentService adjustmentService,
            AuditService auditService
    ) {
        this.pluckerSelfService = pluckerSelfService;
        this.weighmentRepository = weighmentRepository;
        this.recheckRepository = recheckRepository;
        this.rateCardRepository = rateCardRepository;
        this.settingsRepository = settingsRepository;
        this.correctionService = correctionService;
        this.adjustmentService = adjustmentService;
        this.auditService = auditService;
    }

    @Transactional
    public String raiseRecheck(RaiseRecheckInput input) {
        Plucker plucker = pluckerSelfService.requirePluckerForUser(input.userId());
        Weighment weighment = requireOwnedWeighment(input.weighmentId(), plucker.id());
        validateRaiseInputs(input, weighment);

        String requestCode = String.format("R%04d", recheckRepository.nextSequenceNumber());
        recheckRepository.insert(new NewRecheckRow(
                requestCode, weighment.id(), plucker.id(), input.reason().trim()
        ));
        auditService.record(AuditEntry.forRecheckEvent(new RecheckAuditInput(
                AuditAction.CREATE, requestCode, plucker.id(),
                "weighment_id=" + weighment.id(), input.userId(), input.reason().trim()
        )));
        return requestCode;
    }

    public List<RecheckRequestView> listPending() {
        return recheckRepository.findByStatus(RecheckStatus.PENDING);
    }

    public List<RecheckRequestView> listApproved() {
        return recheckRepository.findByStatus(RecheckStatus.APPROVED);
    }

    @Transactional
    public void reviewRecheck(ReviewRecheckInput input) {
        RecheckRequestView request = requireByCode(input.requestCode());
        if (request.status() != RecheckStatus.PENDING) {
            throw new ValidationException("Re-check " + request.requestCode() + " is already " + request.status());
        }
        RecheckStatus nextStatus = input.approved() ? RecheckStatus.APPROVED : RecheckStatus.REJECTED;
        String note = input.reviewNote() == null ? "" : input.reviewNote().trim();
        recheckRepository.updateReview(new ReviewUpdate(request.id(), nextStatus, input.managerId(), note));
        auditService.record(AuditEntry.forRecheckEvent(new RecheckAuditInput(
                AuditAction.UPDATE, request.requestCode(), request.pluckerId(),
                "status=" + nextStatus, input.managerId(), note
        )));
    }

    @Transactional
    public BigDecimal completeApprovedRecheck(String requestCode, WeighmentCorrectionRequest correction) {
        RecheckRequestView request = requireByCode(requestCode);
        ensureApprovedAndMatching(request, correction);
        Weighment existing = weighmentRepository.findById(request.weighmentId())
                .orElseThrow(() -> new ValidationException("Weighment not found: " + request.weighmentId()));
        boolean finalised = rateCardRepository.isPluckerDateInsideFinalisedWeek(
                existing.pluckerId(), existing.workDate()
        );

        BigDecimal adjustmentAmount = finalised
                ? adjustmentService.applyAdjustment(request, existing, correction)
                : applyPreFinalisationCorrection(correction);
        recheckRepository.markCompleted(request.id());
        return adjustmentAmount;
    }

    private BigDecimal applyPreFinalisationCorrection(WeighmentCorrectionRequest correction) {
        correctionService.correctClosedDayByClerk(correction);
        return BigDecimal.ZERO;
    }

    private void ensureApprovedAndMatching(RecheckRequestView request, WeighmentCorrectionRequest correction) {
        if (request.status() != RecheckStatus.APPROVED) {
            throw new ValidationException("Re-check " + request.requestCode() + " must be APPROVED before correction.");
        }
        if (correction.weighmentId() != request.weighmentId()) {
            throw new ValidationException("Correction weighment ID does not match re-check " + request.requestCode());
        }
    }

    private Weighment requireOwnedWeighment(long weighmentId, long pluckerId) {
        Weighment weighment = weighmentRepository.findById(weighmentId)
                .orElseThrow(() -> new ValidationException("Weighment not found: " + weighmentId));
        if (weighment.pluckerId() != pluckerId) {
            throw new ValidationException("You can only raise a re-check for your own weighments.");
        }
        return weighment;
    }

    private void validateRaiseInputs(RaiseRecheckInput input, Weighment weighment) {
        if (input.reason() == null || input.reason().isBlank()) {
            throw new ValidationException("Reason is required when raising a re-check.");
        }
        if (recheckRepository.existsForWeighment(weighment.id())) {
            throw new ValidationException("Only one re-check request is allowed per weighment.");
        }
        int windowDays = Integer.parseInt(settingsRepository.getSetting("recheck_window_days", DEFAULT_WINDOW_DAYS));
        LocalDate latestAllowed = weighment.workDate().plusDays(windowDays);
        if (input.requestDate().isBefore(weighment.workDate()) || input.requestDate().isAfter(latestAllowed)) {
            throw new ValidationException(
                    "Re-check can only be raised within " + windowDays + " days of weighment (" + weighment.workDate() + ")."
            );
        }
    }

    private RecheckRequestView requireByCode(String requestCode) {
        return recheckRepository.findByCode(requestCode.trim().toUpperCase())
                .orElseThrow(() -> new ValidationException("Re-check request not found: " + requestCode));
    }
}
