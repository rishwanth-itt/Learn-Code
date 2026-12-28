package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.Plucker;
import com.teaworks.model.RaiseRecheckInput;
import com.teaworks.model.RateCard;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.RecheckStatus;
import com.teaworks.model.ReviewRecheckInput;
import com.teaworks.model.SeasonType;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.RecheckRepository;
import com.teaworks.repository.RecheckRepository.NewAdjustmentRow;
import com.teaworks.repository.RecheckRepository.NewRecheckRow;
import com.teaworks.repository.RecheckRepository.ReviewUpdate;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WageSlipRepository;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecheckServiceTest {

    private static final LocalDate DEC_06 = LocalDate.of(2026, 12, 6);

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private WageSlipRepository wageSlipRepository;

    @Mock
    private WeighmentRepository weighmentRepository;

    @Mock
    private WorkDayRepository workDayRepository;

    @Mock
    private RecheckRepository recheckRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private AuditService auditService;

    private RecheckService recheckService;

    @BeforeEach
    void setUp() {
        PluckerSelfService selfService = new PluckerSelfService(
                masterDataRepository, recheckRepository, wageSlipRepository
        );
        WeighmentValidator validator = new WeighmentValidator(settingsRepository);
        WeighmentCorrectionService correctionService = new WeighmentCorrectionService(
                weighmentRepository, masterDataRepository, workDayRepository,
                rateCardRepository, validator, auditService
        );
        PostFinalisationAdjustmentService adjustmentService = new PostFinalisationAdjustmentService(
                weighmentRepository, correctionService, attendanceRepository,
                rateCardRepository, recheckRepository, auditService
        );
        recheckService = new RecheckService(
                selfService, weighmentRepository, recheckRepository, rateCardRepository,
                settingsRepository, correctionService, adjustmentService, auditService
        );
    }

    @Test
    void raisesRecheckWithinTwoDayWindow() {
        when(masterDataRepository.findPluckerByUserId(4L)).thenReturn(Optional.of(pluckerP1004()));
        when(weighmentRepository.findById(10L)).thenReturn(Optional.of(weighmentWithRejection()));
        when(recheckRepository.existsForWeighment(10L)).thenReturn(false);
        when(settingsRepository.getSetting("recheck_window_days", "2")).thenReturn("2");
        when(recheckRepository.nextSequenceNumber()).thenReturn(31L);

        String code = recheckService.raiseRecheck(
                new RaiseRecheckInput(4L, 10L, "Too much leaf cut", DEC_06.plusDays(2))
        );

        assertEquals("R0031", code);
        verify(recheckRepository).insert(new NewRecheckRow("R0031", 10L, 1L, "Too much leaf cut"));
    }

    @Test
    void rejectsRecheckRaisedAfterTwoDayWindow() {
        when(masterDataRepository.findPluckerByUserId(4L)).thenReturn(Optional.of(pluckerP1004()));
        when(weighmentRepository.findById(10L)).thenReturn(Optional.of(weighmentWithRejection()));
        when(recheckRepository.existsForWeighment(10L)).thenReturn(false);
        when(settingsRepository.getSetting("recheck_window_days", "2")).thenReturn("2");

        assertThrows(ValidationException.class, () -> recheckService.raiseRecheck(
                new RaiseRecheckInput(4L, 10L, "Late request", DEC_06.plusDays(3))
        ));
    }

    @Test
    void rejectsDuplicateRecheckForSameWeighment() {
        when(masterDataRepository.findPluckerByUserId(4L)).thenReturn(Optional.of(pluckerP1004()));
        when(weighmentRepository.findById(10L)).thenReturn(Optional.of(weighmentWithRejection()));
        when(recheckRepository.existsForWeighment(10L)).thenReturn(true);

        assertThrows(ValidationException.class, () -> recheckService.raiseRecheck(
                new RaiseRecheckInput(4L, 10L, "Second request", DEC_06.plusDays(1))
        ));
    }

    @Test
    void rejectsRaisingRecheckOnAnotherPluckersWeighment() {
        when(masterDataRepository.findPluckerByUserId(4L)).thenReturn(Optional.of(pluckerP1004()));
        Weighment otherPluckerWeighment = new Weighment(
                10L, DEC_06, 1, 99L, 1L, 1L,
                new BigDecimal("12.00"), new BigDecimal("1.20"), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, null, new BigDecimal("10.80"), 2L
        );
        when(weighmentRepository.findById(10L)).thenReturn(Optional.of(otherPluckerWeighment));

        assertThrows(ValidationException.class, () -> recheckService.raiseRecheck(
                new RaiseRecheckInput(4L, 10L, "Wrong plucker", DEC_06)
        ));
    }

    @Test
    void managerApprovesPendingRecheck() {
        RecheckRequestView pending = viewWithStatus(RecheckStatus.PENDING);
        when(recheckRepository.findByCode("R0042")).thenReturn(Optional.of(pending));

        recheckService.reviewRecheck(new ReviewRecheckInput("R0042", true, "Verified bin", 1L));

        verify(recheckRepository).updateReview(new ReviewUpdate(1L, RecheckStatus.APPROVED, 1L, "Verified bin"));
    }

    @Test
    void completingApprovedRecheckAfterFinalisationQueuesAdjustmentMatchingExample5() {
        RecheckRequestView approved = viewWithStatus(RecheckStatus.APPROVED);
        Weighment existing = weighmentWithRejection();
        RateCard peakRate = new RateCard(
                1L, SeasonType.PEAK, new BigDecimal("25.00"), new BigDecimal("250.00"),
                new BigDecimal("6.00"), new BigDecimal("10.00"), LocalDate.of(2026, 4, 1), null
        );
        when(recheckRepository.findByCode("R0042")).thenReturn(Optional.of(approved));
        when(weighmentRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(rateCardRepository.isPluckerDateInsideFinalisedWeek(1L, DEC_06)).thenReturn(true);
        when(settingsRepository.getSetting("max_gross_kg", "30.00")).thenReturn("30.00");
        when(weighmentRepository.sumNetKgForPluckerOnDate(1L, DEC_06)).thenReturn(new BigDecimal("26.00"));
        when(attendanceRepository.findStatusByPluckerAndDate(DEC_06, 1L))
                .thenReturn(Optional.of(AttendanceStatus.PRESENT));
        when(rateCardRepository.findSeasonTypeOnDate(DEC_06)).thenReturn(Optional.of(SeasonType.PEAK));
        when(rateCardRepository.findValidRateOnDate(SeasonType.PEAK, DEC_06)).thenReturn(Optional.of(peakRate));

        BigDecimal adjustment = recheckService.completeApprovedRecheck("R0042", new WeighmentCorrectionRequest(
                10L, new BigDecimal("11.20"), BigDecimal.ZERO, "", "Approved re-check", 3L
        ));

        assertEquals(new BigDecimal("26.40"), adjustment);
        verify(recheckRepository).insertAdjustment(new NewAdjustmentRow(
                1L, 1L, new BigDecimal("26.40"), "R0042: 2026-12-06 net 6.00 -> 10.00 kg"
        ));
        verify(recheckRepository).markCompleted(1L);
        verify(auditService, times(1)).record(any(AuditEntry.class));
        verify(auditService, times(1)).recordWeighmentCorrection(any(AuditEntry.class));
    }

    private Plucker pluckerP1004() {
        return new Plucker(1L, "P1004", 4L, "Lakshmi M", 1L, 1L, LocalDate.of(2024, 3, 15), true);
    }

    private Weighment weighmentWithRejection() {
        return new Weighment(
                10L, DEC_06, 1, 1L, 1L, 1L,
                new BigDecimal("11.20"), new BigDecimal("1.20"), BigDecimal.ZERO,
                BigDecimal.ZERO, new BigDecimal("4.00"), "Coarse leaf",
                new BigDecimal("6.00"), 2L
        );
    }

    private RecheckRequestView viewWithStatus(RecheckStatus status) {
        return new RecheckRequestView(
                1L, "R0042", 10L, 1L, "P1004", DEC_06, 1, "F12",
                new BigDecimal("11.20"), new BigDecimal("1.20"), BigDecimal.ZERO,
                new BigDecimal("4.00"), new BigDecimal("6.00"), "Too much cut",
                status, null
        );
    }
}
