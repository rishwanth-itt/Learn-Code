package com.teaworks.service;

import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.ClerkDashboard;
import com.teaworks.model.DueField;
import com.teaworks.model.Field;
import com.teaworks.model.ManagerDashboard;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerDashboard;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.SupervisorDashboard;
import com.teaworks.model.YieldCategory;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.DashboardRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.RecheckRepository;
import com.teaworks.repository.WageSlipRepository;
import com.teaworks.repository.WeighmentRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final LocalDate DEC_10 = LocalDate.of(2026, 12, 10);

    @Mock
    private DashboardRepository dashboardRepository;

    @Mock
    private FieldAssignmentService fieldAssignmentService;

    @Mock
    private MasterDataRepository masterDataRepository;

    @Mock
    private RecheckRepository recheckRepository;

    @Mock
    private WeighmentRepository weighmentRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private RateCardRepository rateCardRepository;

    @Mock
    private WageSlipRepository wageSlipRepository;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        PluckerSelfService selfService = new PluckerSelfService(
                masterDataRepository, recheckRepository, wageSlipRepository
        );
        dashboardService = new DashboardService(
                dashboardRepository, fieldAssignmentService, selfService,
                weighmentRepository, attendanceRepository, rateCardRepository, wageSlipRepository
        );
    }

    @Test
    void countsOnlyOverdueFieldsOnManagerDashboard() {
        Field f07 = new Field(1L, "F07", "North", new BigDecimal("3.50"), YieldCategory.MEDIUM, 7, DEC_10, true);
        Field f12 = new Field(2L, "F12", "North", new BigDecimal("4.00"), YieldCategory.HIGH, 7, DEC_10, true);
        when(dashboardRepository.countPendingRechecks()).thenReturn(2);
        when(fieldAssignmentService.listDueFields(DEC_10))
                .thenReturn(List.of(new DueField(f07, 2L), new DueField(f12, 0L)));
        when(dashboardRepository.findLastFinalisedWeekTotal()).thenReturn(new BigDecimal("4500.00"));

        ManagerDashboard dashboard = dashboardService.getManagerDashboard(DEC_10);

        assertEquals(1, dashboard.overdueFields());
    }

    @Test
    void buildsSupervisorDashboardForToday() {
        when(dashboardRepository.countPresentPluckersOnDate(DEC_10)).thenReturn(18);
        when(dashboardRepository.sumNetKgOnDate(DEC_10)).thenReturn(new BigDecimal("214.50"));
        when(fieldAssignmentService.listDueFields(DEC_10)).thenReturn(List.of());

        SupervisorDashboard dashboard = dashboardService.getSupervisorDashboard(DEC_10);

        assertEquals(new BigDecimal("214.50"), dashboard.kgSoFar());
    }

    @Test
    void buildsClerkDashboardCounts() {
        when(dashboardRepository.countClosedDaysWithoutWageRun()).thenReturn(6);
        when(dashboardRepository.countDraftSlips()).thenReturn(3);

        ClerkDashboard dashboard = dashboardService.getClerkDashboard();

        assertEquals(6, dashboard.closedDaysPendingRun());
    }

    @Test
    void calculatesPluckerTodayVsTarget() {
        Plucker p1004 = new Plucker(1L, "P1004", 4L, "Lakshmi M", 1L, 1L, DEC_10.minusYears(1), true);
        RateCard peak = new RateCard(1L, SeasonType.PEAK, new BigDecimal("25.00"),
                new BigDecimal("250.00"), new BigDecimal("6.00"), new BigDecimal("10.00"),
                LocalDate.of(2026, 4, 1), null);
        when(masterDataRepository.findPluckerByUserId(4L)).thenReturn(Optional.of(p1004));
        when(weighmentRepository.sumNetKgForPluckerOnDate(1L, DEC_10)).thenReturn(new BigDecimal("21.30"));
        when(attendanceRepository.findStatusByPluckerAndDate(DEC_10, 1L))
                .thenReturn(Optional.of(AttendanceStatus.PRESENT));
        when(rateCardRepository.findSeasonTypeOnDate(DEC_10)).thenReturn(Optional.of(SeasonType.PEAK));
        when(rateCardRepository.findValidRateOnDate(SeasonType.PEAK, DEC_10)).thenReturn(Optional.of(peak));
        when(wageSlipRepository.findSlipsByPlucker(1L)).thenReturn(List.of());

        PluckerDashboard dashboard = dashboardService.findPluckerDashboard(4L, DEC_10).orElseThrow();

        assertEquals(new BigDecimal("25.00"), dashboard.todayTargetKg());
    }

    @Test
    void returnsEmptyDashboardWhenUserHasNoLinkedPlucker() {
        when(masterDataRepository.findPluckerByUserId(99L)).thenReturn(Optional.empty());

        Optional<PluckerDashboard> dashboard = dashboardService.findPluckerDashboard(99L, DEC_10);

        assertTrue(dashboard.isEmpty());
    }
}
