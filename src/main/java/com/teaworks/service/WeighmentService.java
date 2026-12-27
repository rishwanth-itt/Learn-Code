package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.Basket;
import com.teaworks.model.Field;
import com.teaworks.model.LeafRejectionInput;
import com.teaworks.model.NetWeightBreakdown;
import com.teaworks.model.NetWeightInput;
import com.teaworks.model.Plucker;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentRequest;
import com.teaworks.model.WeighmentSummary;
import com.teaworks.model.WorkDay;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.FieldAssignmentRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.WeighmentRepository;
import com.teaworks.util.NetWeightCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class WeighmentService {

    private static final BigDecimal HALF_DIVISOR = new BigDecimal("2");
    private static final int SCALE = 2;

    private final MasterDataService masterDataService;
    private final MasterDataRepository masterDataRepository;
    private final WorkDayService workDayService;
    private final AttendanceRepository attendanceRepository;
    private final FieldAssignmentRepository fieldAssignmentRepository;
    private final RateCardRepository rateCardRepository;
    private final WeighmentRepository weighmentRepository;
    private final WeighmentValidator weighmentValidator;
    private final AuditService auditService;

    public WeighmentService(
            MasterDataService masterDataService,
            MasterDataRepository masterDataRepository,
            WorkDayService workDayService,
            AttendanceRepository attendanceRepository,
            FieldAssignmentRepository fieldAssignmentRepository,
            RateCardRepository rateCardRepository,
            WeighmentRepository weighmentRepository,
            WeighmentValidator weighmentValidator,
            AuditService auditService
    ) {
        this.masterDataService = masterDataService;
        this.masterDataRepository = masterDataRepository;
        this.workDayService = workDayService;
        this.attendanceRepository = attendanceRepository;
        this.fieldAssignmentRepository = fieldAssignmentRepository;
        this.rateCardRepository = rateCardRepository;
        this.weighmentRepository = weighmentRepository;
        this.weighmentValidator = weighmentValidator;
        this.auditService = auditService;
    }

    @Transactional
    public WeighmentSummary recordWeighment(WeighmentRequest request) {
        validateDateNotFuture(request.workDate());
        Plucker plucker = masterDataService.requirePlucker(request.pluckerCode());
        Field field = masterDataService.requireActiveField(request.fieldCode());
        WorkDay day = workDayService.requireOpenWorkDay(request.workDate(), field.division());
        validateRound(request.roundNo(), day.totalRounds());
        AttendanceStatus attendance = requirePresentAttendance(request.workDate(), plucker);
        ensureAssignedToField(request.workDate(), plucker, field);

        Basket basket = requireBasket(plucker.defaultBasketId());
        weighmentValidator.validateGrossWithinMax(request.grossKg());
        weighmentValidator.validateRejectionReason(request.rejectedKg(), request.rejectionReason());

        NetWeightBreakdown breakdown = NetWeightCalculator.calculate(new NetWeightInput(
                request.grossKg(), basket.tareWeightKg(), day.wetLeafPct(), request.rejectedKg()
        ));
        Weighment saved = persistWeighment(new Weighment(
                0L, request.workDate(), request.roundNo(), plucker.id(), field.id(), basket.id(),
                breakdown.grossKg(), breakdown.tareKg(), breakdown.wetLeafPct(), breakdown.wetLeafKg(),
                breakdown.rejectedKg(),
                weighmentValidator.normalizeRejectionReason(breakdown.rejectedKg(), request.rejectionReason()),
                breakdown.netKg(), request.supervisorId()
        ));
        logRejectionIfPresent(saved, request.rejectionReason());
        return buildSummary(saved, plucker, attendance);
    }

    public List<Weighment> listPluckerWeighments(String pluckerCode, LocalDate workDate) {
        Plucker plucker = masterDataService.requirePlucker(pluckerCode);
        return weighmentRepository.findByPluckerAndDate(plucker.id(), workDate);
    }

    private void validateDateNotFuture(LocalDate workDate) {
        if (workDate.isAfter(LocalDate.now())) {
            throw new ValidationException("Cannot record weighment for a future date: " + workDate);
        }
    }

    private void validateRound(int roundNo, int totalRounds) {
        if (roundNo < 1 || roundNo > totalRounds) {
            throw new ValidationException("Round must be between 1 and " + totalRounds + ".");
        }
    }

    private AttendanceStatus requirePresentAttendance(LocalDate workDate, Plucker plucker) {
        AttendanceStatus status = attendanceRepository.findStatusByPluckerAndDate(workDate, plucker.id())
                .orElseThrow(() -> new ValidationException(
                        "No roll call entry for plucker " + plucker.pluckerCode() + " on " + workDate));
        if (!status.canBeAssigned()) {
            throw new ValidationException(
                    "Plucker " + plucker.pluckerCode() + " is marked " + status + " and cannot be weighed.");
        }
        return status;
    }

    private void ensureAssignedToField(LocalDate workDate, Plucker plucker, Field field) {
        if (!fieldAssignmentRepository.isPluckerAssignedToFieldOnDate(workDate, plucker.id(), field.id())) {
            throw new ValidationException(
                    "Plucker " + plucker.pluckerCode() + " is not assigned to field " + field.fieldCode() + " on " + workDate
            );
        }
    }

    private Basket requireBasket(long basketId) {
        return masterDataRepository.findBasketById(basketId)
                .orElseThrow(() -> new ValidationException("Basket not found for id: " + basketId));
    }

    private Weighment persistWeighment(Weighment row) {
        long id = weighmentRepository.insert(row);
        return new Weighment(
                id, row.workDate(), row.roundNo(), row.pluckerId(), row.fieldId(), row.basketId(),
                row.grossKg(), row.tareKg(), row.wetLeafPct(), row.wetLeafKg(),
                row.rejectedKg(), row.rejectionReason(), row.netKg(), row.enteredBy()
        );
    }

    private void logRejectionIfPresent(Weighment saved, String reason) {
        if (saved.rejectedKg().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        String details = "rejected_kg=" + saved.rejectedKg() + ", net_kg=" + saved.netKg();
        auditService.recordLeafRejection(AuditEntry.forLeafRejection(new LeafRejectionInput(
                saved.id(), saved.pluckerId(), details, saved.enteredBy(), reason.trim()
        )));
    }

    private WeighmentSummary buildSummary(
            Weighment saved,
            Plucker plucker,
            AttendanceStatus attendance
    ) {
        BigDecimal leafKg = saved.grossKg().subtract(saved.tareKg());
        BigDecimal dailyTotal = weighmentRepository.sumNetKgForPluckerOnDate(plucker.id(), saved.workDate());
        BigDecimal dailyTarget = resolveDailyTarget(saved.workDate(), attendance);
        return new WeighmentSummary(
                saved.id(), plucker.pluckerCode(), saved.grossKg(), saved.tareKg(),
                leafKg, saved.wetLeafPct(), saved.wetLeafKg(),
                saved.rejectedKg(), saved.netKg(), dailyTotal, dailyTarget
        );
    }

    private BigDecimal resolveDailyTarget(LocalDate workDate, AttendanceStatus attendance) {
        SeasonType season = rateCardRepository.findSeasonTypeOnDate(workDate).orElse(SeasonType.NORMAL);
        BigDecimal fullTarget = rateCardRepository.findValidRateOnDate(season, workDate)
                .map(RateCard::dailyTargetKg)
                .orElse(BigDecimal.ZERO);
        if (attendance == AttendanceStatus.HALF_DAY) {
            return fullTarget.divide(HALF_DIVISOR, SCALE, RoundingMode.HALF_UP);
        }
        return fullTarget;
    }
}
