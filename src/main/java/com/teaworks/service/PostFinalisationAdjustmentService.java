package com.teaworks.service;

import com.teaworks.model.AdjustmentDeltaInput;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.AuditAction;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.RateCard;
import com.teaworks.model.RecheckAuditInput;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.RecheckRepository;
import com.teaworks.repository.RecheckRepository.NewAdjustmentRow;
import com.teaworks.repository.WeighmentRepository;
import com.teaworks.util.AdjustmentCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class PostFinalisationAdjustmentService {

    private final WeighmentRepository weighmentRepository;
    private final WeighmentCorrectionService correctionService;
    private final AttendanceRepository attendanceRepository;
    private final RateCardRepository rateCardRepository;
    private final RecheckRepository recheckRepository;
    private final AuditService auditService;

    public PostFinalisationAdjustmentService(
            WeighmentRepository weighmentRepository,
            WeighmentCorrectionService correctionService,
            AttendanceRepository attendanceRepository,
            RateCardRepository rateCardRepository,
            RecheckRepository recheckRepository,
            AuditService auditService
    ) {
        this.weighmentRepository = weighmentRepository;
        this.correctionService = correctionService;
        this.attendanceRepository = attendanceRepository;
        this.rateCardRepository = rateCardRepository;
        this.recheckRepository = recheckRepository;
        this.auditService = auditService;
    }

    @Transactional
    public BigDecimal applyAdjustment(
            RecheckRequestView request,
            Weighment existing,
            WeighmentCorrectionRequest correction
    ) {
        BigDecimal dayTotalBefore = weighmentRepository.sumNetKgForPluckerOnDate(
                existing.pluckerId(), existing.workDate()
        );
        Weighment updated = correctionService.applyVerifiedCorrection(existing, correction);
        BigDecimal delta = calculateDelta(existing, updated, dayTotalBefore);
        String description = request.requestCode() + ": " + existing.workDate()
                + " net " + existing.netKg() + " -> " + updated.netKg() + " kg";
        recheckRepository.insertAdjustment(new NewAdjustmentRow(
                existing.pluckerId(), request.id(), delta, description
        ));
        auditService.record(AuditEntry.forRecheckEvent(new RecheckAuditInput(
                AuditAction.ADJUSTMENT, request.requestCode(), existing.pluckerId(),
                "adjustment=" + delta, correction.correctedBy(), description
        )));
        return delta;
    }

    private BigDecimal calculateDelta(Weighment existing, Weighment updated, BigDecimal dayTotalBefore) {
        AttendanceStatus status = attendanceRepository.findStatusByPluckerAndDate(
                existing.workDate(), existing.pluckerId()
        ).orElse(AttendanceStatus.PRESENT);
        Optional<RateCard> rateOpt = rateCardRepository.findSeasonTypeOnDate(existing.workDate())
                .flatMap(season -> rateCardRepository.findValidRateOnDate(season, existing.workDate()));
        return rateOpt
                .map(rate -> AdjustmentCalculator.calculateDelta(new AdjustmentDeltaInput(
                        dayTotalBefore, existing.netKg(), updated.netKg(), status, rate
                )))
                .orElse(BigDecimal.ZERO);
    }
}
