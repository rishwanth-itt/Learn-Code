package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.Field;
import com.teaworks.model.Weighment;
import com.teaworks.model.WeighmentCorrectionRequest;
import com.teaworks.model.WorkDay;
import com.teaworks.model.YieldCategory;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeighmentCorrectionServiceTest {

    private static final LocalDate DEC_06 = LocalDate.of(2026, 12, 6);

    @Mock
    private WeighmentRepository weighmentRepository;

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private WorkDayRepository workDayRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private AuditService auditService;

    private WeighmentCorrectionService correctionService;

    @BeforeEach
    void setUp() {
        WeighmentValidator weighmentValidator = new WeighmentValidator(settingsRepository);
        correctionService = new WeighmentCorrectionService(
                weighmentRepository, masterDataRepository, workDayRepository,
                rateCardRepository, weighmentValidator, auditService
        );
    }

    @Test
    void supervisorCanCorrectOwnEntryWhileDayIsOpen() {
        when(weighmentRepository.findById(55L)).thenReturn(Optional.of(existingWeighment(2L)));
        when(masterDataRepository.findAllFields()).thenReturn(List.of(fieldF12()));
        when(workDayRepository.findByDateAndDivision(DEC_06, "North")).thenReturn(Optional.of(northDay(false)));
        when(settingsRepository.getSetting("max_gross_kg", "30.00")).thenReturn("30.00");

        Weighment updated = correctionService.correctSameDayBySupervisor(new WeighmentCorrectionRequest(
                55L, new BigDecimal("12.40"), BigDecimal.ZERO, "", "Scale misread", 2L
        ));

        assertEquals(new BigDecimal("10.64"), updated.netKg());
        verify(auditService).recordWeighmentCorrection(any(AuditEntry.class));
    }

    @Test
    void supervisorCannotCorrectAfterDayIsClosed() {
        when(weighmentRepository.findById(55L)).thenReturn(Optional.of(existingWeighment(2L)));
        when(masterDataRepository.findAllFields()).thenReturn(List.of(fieldF12()));
        when(workDayRepository.findByDateAndDivision(DEC_06, "North")).thenReturn(Optional.of(northDay(true)));

        assertThrows(ValidationException.class, () -> correctionService.correctSameDayBySupervisor(
                new WeighmentCorrectionRequest(55L, new BigDecimal("12.40"), BigDecimal.ZERO, "", "Fix", 2L)
        ));
    }

    @Test
    void clerkCanCorrectClosedDayBeforeWeekIsFinalised() {
        when(weighmentRepository.findById(55L)).thenReturn(Optional.of(existingWeighment(2L)));
        when(masterDataRepository.findAllFields()).thenReturn(List.of(fieldF12()));
        when(workDayRepository.findByDateAndDivision(DEC_06, "North")).thenReturn(Optional.of(northDay(true)));
        when(rateCardRepository.isPluckerDateInsideFinalisedWeek(10L, DEC_06)).thenReturn(false);
        when(settingsRepository.getSetting("max_gross_kg", "30.00")).thenReturn("30.00");

        Weighment updated = correctionService.correctClosedDayByClerk(new WeighmentCorrectionRequest(
                55L, new BigDecimal("12.40"), BigDecimal.ZERO, "", "Verified register", 3L
        ));

        assertEquals(new BigDecimal("10.64"), updated.netKg());
    }

    @Test
    void clerkCannotCorrectInsideFinalisedWeek() {
        when(weighmentRepository.findById(55L)).thenReturn(Optional.of(existingWeighment(2L)));
        when(masterDataRepository.findAllFields()).thenReturn(List.of(fieldF12()));
        when(workDayRepository.findByDateAndDivision(DEC_06, "North")).thenReturn(Optional.of(northDay(true)));
        when(rateCardRepository.isPluckerDateInsideFinalisedWeek(10L, DEC_06)).thenReturn(true);

        assertThrows(ValidationException.class, () -> correctionService.correctClosedDayByClerk(
                new WeighmentCorrectionRequest(55L, new BigDecimal("12.40"), BigDecimal.ZERO, "", "Fix", 3L)
        ));
    }

    private Field fieldF12() {
        return new Field(1L, "F12", "North", new BigDecimal("4.00"), YieldCategory.HIGH, 7, DEC_06, true);
    }

    private WorkDay northDay(boolean closed) {
        return new WorkDay(1L, DEC_06, "North", new BigDecimal("5.00"), 3, closed);
    }

    private Weighment existingWeighment(long enteredBy) {
        return new Weighment(
                55L, DEC_06, 1, 10L, 1L, 1L,
                new BigDecimal("12.40"), new BigDecimal("1.20"), new BigDecimal("5.00"),
                new BigDecimal("0.56"), new BigDecimal("1.00"), "Old leaves",
                new BigDecimal("9.64"), enteredBy
        );
    }
}
