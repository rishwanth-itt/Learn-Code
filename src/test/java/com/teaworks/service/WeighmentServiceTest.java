package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.Basket;
import com.teaworks.model.Field;
import com.teaworks.model.Plucker;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.WeighmentRequest;
import com.teaworks.model.WeighmentSummary;
import com.teaworks.model.WorkDay;
import com.teaworks.model.YieldCategory;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.FieldAssignmentRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WeighmentRepository;
import com.teaworks.repository.WorkDayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeighmentServiceTest {

    private static final LocalDate DEC_06 = LocalDate.of(2026, 12, 6);

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private AdvanceRepository advanceRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private WorkDayRepository workDayRepository;

    @Mock
    private FieldAssignmentRepository fieldAssignmentRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private WeighmentRepository weighmentRepository;

    @Mock
    private AuditService auditService;

    private WeighmentService weighmentService;

    @BeforeEach
    void setUp() {
        MasterDataService masterDataService = new MasterDataService(
                masterDataRepository, rateCardRepository, advanceRepository, settingsRepository
        );
        WorkDayService workDayService = new WorkDayService(
                workDayRepository, fieldAssignmentRepository, settingsRepository
        );
        WeighmentValidator weighmentValidator = new WeighmentValidator(settingsRepository);
        weighmentService = new WeighmentService(
                masterDataService, masterDataRepository, workDayService,
                attendanceRepository, fieldAssignmentRepository, rateCardRepository,
                weighmentRepository, weighmentValidator, auditService
        );
    }

    @Test
    void recordsWeighmentWithRejectionAndLogsAuditEntryMatchingExample2() {
        stubValidWeighmentContext(AttendanceStatus.PRESENT);
        stubPeakRate();
        when(weighmentRepository.insert(any())).thenReturn(101L);
        when(weighmentRepository.sumNetKgForPluckerOnDate(10L, DEC_06)).thenReturn(new BigDecimal("9.64"));
        WeighmentRequest request = new WeighmentRequest(
                DEC_06, 1, "F12", "P1011", new BigDecimal("12.40"),
                new BigDecimal("1.00"), "Coarse leaf", 2L
        );

        WeighmentSummary summary = weighmentService.recordWeighment(request);

        assertEquals(new BigDecimal("9.64"), summary.netKg());
        verify(auditService).recordLeafRejection(any(AuditEntry.class));
    }

    @Test
    void halvesDailyTargetWhenPluckerIsHalfDay() {
        stubValidWeighmentContext(AttendanceStatus.HALF_DAY);
        stubPeakRate();
        when(weighmentRepository.insert(any())).thenReturn(102L);
        when(weighmentRepository.sumNetKgForPluckerOnDate(10L, DEC_06)).thenReturn(new BigDecimal("10.64"));
        WeighmentRequest request = new WeighmentRequest(
                DEC_06, 1, "F12", "P1011", new BigDecimal("12.40"),
                BigDecimal.ZERO, "", 2L
        );

        WeighmentSummary summary = weighmentService.recordWeighment(request);

        assertEquals(new BigDecimal("12.50"), summary.dailyTargetKg());
    }

    @Test
    void rejectsWeighmentExceedingMaxGrossWeight() {
        stubValidWeighmentContext(AttendanceStatus.PRESENT);
        WeighmentRequest request = new WeighmentRequest(
                DEC_06, 1, "F12", "P1011", new BigDecimal("31.00"),
                BigDecimal.ZERO, "", 2L
        );

        assertThrows(ValidationException.class, () -> weighmentService.recordWeighment(request));
    }

    @Test
    void requiresReasonWhenRejectedLeafIsPositive() {
        stubValidWeighmentContext(AttendanceStatus.PRESENT);
        WeighmentRequest request = new WeighmentRequest(
                DEC_06, 1, "F12", "P1011", new BigDecimal("12.40"),
                new BigDecimal("1.00"), "  ", 2L
        );

        assertThrows(ValidationException.class, () -> weighmentService.recordWeighment(request));
    }

    private void stubValidWeighmentContext(AttendanceStatus status) {
        when(masterDataRepository.findPluckerByCode("P1011")).thenReturn(Optional.of(pluckerP1011()));
        when(masterDataRepository.findFieldByCode("F12")).thenReturn(Optional.of(fieldF12()));
        when(workDayRepository.findByDateAndDivision(DEC_06, "North")).thenReturn(Optional.of(northDay()));
        when(attendanceRepository.findStatusByPluckerAndDate(DEC_06, 10L)).thenReturn(Optional.of(status));
        when(fieldAssignmentRepository.isPluckerAssignedToFieldOnDate(DEC_06, 10L, 1L)).thenReturn(true);
        when(masterDataRepository.findBasketById(1L))
                .thenReturn(Optional.of(new Basket(1L, "STANDARD_CANE", new BigDecimal("1.20"), true)));
        when(settingsRepository.getSetting("max_gross_kg", "30.00")).thenReturn("30.00");
    }

    private void stubPeakRate() {
        RateCard peakRate = new RateCard(
                1L, SeasonType.PEAK, new BigDecimal("25.00"), new BigDecimal("250.00"),
                new BigDecimal("6.00"), new BigDecimal("10.00"), LocalDate.of(2026, 4, 1), null
        );
        when(rateCardRepository.findSeasonTypeOnDate(DEC_06)).thenReturn(Optional.of(SeasonType.PEAK));
        when(rateCardRepository.findValidRateOnDate(SeasonType.PEAK, DEC_06)).thenReturn(Optional.of(peakRate));
    }

    private Plucker pluckerP1011() {
        return new Plucker(10L, "P1011", 5L, "Kavitha R", 2L, 1L, LocalDate.of(2024, 6, 1), true);
    }

    private Field fieldF12() {
        return new Field(1L, "F12", "North", new BigDecimal("4.00"), YieldCategory.HIGH, 7, DEC_06, true);
    }

    private WorkDay northDay() {
        return new WorkDay(1L, DEC_06, "North", new BigDecimal("5.00"), 3, false);
    }
}
