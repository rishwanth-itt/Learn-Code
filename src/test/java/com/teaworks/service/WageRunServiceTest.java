package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceStatus;
import com.teaworks.model.WageSlip;
import com.teaworks.model.WageSlipStatus;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WageSlipRepository;
import com.teaworks.service.wage.BaseWageRule;
import com.teaworks.service.wage.MinimumWageRule;
import com.teaworks.service.wage.WageCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WageRunServiceTest {

    private static final LocalDate MONDAY_DEC_07 = LocalDate.of(2026, 12, 7);

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private AdvanceRepository advanceRepository;

    @Mock
    private SettingsRepository settingsRepository;

    @Mock
    private WageSlipRepository wageSlipRepository;

    @Mock
    private AuditService auditService;

    private WageRunService wageRunService;
    private WageFinalisationService finalisationService;

    @BeforeEach
    void setUp() {
        WageWeekPolicy weekPolicy = new WageWeekPolicy(settingsRepository);
        MasterDataService masterDataService = new MasterDataService(
                masterDataRepository, rateCardRepository, advanceRepository, settingsRepository
        );
        WageCalculator calculator = new WageCalculator(List.of(new BaseWageRule(), new MinimumWageRule()));
        wageRunService = new WageRunService(
                weekPolicy, masterDataRepository, masterDataService, rateCardRepository,
                advanceRepository, settingsRepository, wageSlipRepository, calculator
        );
        finalisationService = new WageFinalisationService(
                weekPolicy, wageSlipRepository, advanceRepository, auditService
        );
    }

    @Test
    void rejectsWageRunWhenWorkDaysAreNotClosed() {
        LocalDate saturday = MONDAY_DEC_07.plusDays(5);
        when(settingsRepository.getSetting("week_start_day", "MONDAY")).thenReturn("MONDAY");
        when(wageSlipRepository.hasFinalisedSlipsForWeek(MONDAY_DEC_07)).thenReturn(false);
        when(wageSlipRepository.countOpenWorkDays(MONDAY_DEC_07, saturday)).thenReturn(1);

        assertThrows(ValidationException.class, () -> wageRunService.runWeeklyWages(MONDAY_DEC_07, 3L));
    }

    @Test
    void rejectsWageRunWhenRechecksArePending() {
        LocalDate saturday = MONDAY_DEC_07.plusDays(5);
        when(settingsRepository.getSetting("week_start_day", "MONDAY")).thenReturn("MONDAY");
        when(wageSlipRepository.hasFinalisedSlipsForWeek(MONDAY_DEC_07)).thenReturn(false);
        when(wageSlipRepository.countOpenWorkDays(MONDAY_DEC_07, saturday)).thenReturn(0);
        when(wageSlipRepository.countClosedDays(MONDAY_DEC_07, saturday)).thenReturn(6);
        when(wageSlipRepository.countPendingRechecksForWeek(MONDAY_DEC_07, saturday)).thenReturn(1);

        assertThrows(ValidationException.class, () -> wageRunService.runWeeklyWages(MONDAY_DEC_07, 3L));
    }

    @Test
    void finalisingWeekClosesAdvanceWhenBalanceReachesZero() {
        LocalDate saturday = MONDAY_DEC_07.plusDays(5);
        WageSlip draft = new WageSlip(
                10L, 3L, "P1019", "Selvi K", "G3", MONDAY_DEC_07, saturday,
                new BigDecimal("6.0"), new BigDecimal("120.00"), new BigDecimal("1300.00"),
                new BigDecimal("200.00"), new BigDecimal("200.00"), BigDecimal.ZERO,
                WageSlipStatus.DRAFT, List.of()
        );
        Advance adv = new Advance(
                1L, 3L, new BigDecimal("1000.00"), MONDAY_DEC_07.minusDays(30),
                new BigDecimal("200.00"), new BigDecimal("200.00"), AdvanceStatus.ACTIVE
        );
        when(settingsRepository.getSetting("week_start_day", "MONDAY")).thenReturn("MONDAY");
        when(wageSlipRepository.findSlipsByWeek(MONDAY_DEC_07)).thenReturn(List.of(draft));
        when(wageSlipRepository.countPendingRechecksForWeek(MONDAY_DEC_07, saturday)).thenReturn(0);
        when(advanceRepository.findActiveByPlucker(3L)).thenReturn(List.of(adv));

        finalisationService.finaliseWeek(MONDAY_DEC_07, 3L);

        verify(advanceRepository).updateBalance(1L, BigDecimal.ZERO, AdvanceStatus.CLOSED);
        verify(wageSlipRepository).finaliseWeek(MONDAY_DEC_07, 3L);
    }
}
