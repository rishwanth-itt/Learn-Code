package com.teaworks.service;

import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.ClerkDashboard;
import com.teaworks.model.ManagerDashboard;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerDashboard;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.SupervisorDashboard;
import com.teaworks.model.WageSlip;
import com.teaworks.repository.AttendanceRepository;
import com.teaworks.repository.DashboardRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.WageSlipRepository;
import com.teaworks.repository.WeighmentRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Service
public class DashboardService {

    private final DashboardRepository dashboardRepository;
    private final FieldAssignmentService fieldAssignmentService;
    private final PluckerSelfService pluckerSelfService;
    private final WeighmentRepository weighmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final RateCardRepository rateCardRepository;
    private final WageSlipRepository wageSlipRepository;

    public DashboardService(
            DashboardRepository dashboardRepository,
            FieldAssignmentService fieldAssignmentService,
            PluckerSelfService pluckerSelfService,
            WeighmentRepository weighmentRepository,
            AttendanceRepository attendanceRepository,
            RateCardRepository rateCardRepository,
            WageSlipRepository wageSlipRepository
    ) {
        this.dashboardRepository = dashboardRepository;
        this.fieldAssignmentService = fieldAssignmentService;
        this.pluckerSelfService = pluckerSelfService;
        this.weighmentRepository = weighmentRepository;
        this.attendanceRepository = attendanceRepository;
        this.rateCardRepository = rateCardRepository;
        this.wageSlipRepository = wageSlipRepository;
    }

    public ManagerDashboard getManagerDashboard(LocalDate today) {
        int pendingRechecks = dashboardRepository.countPendingRechecks();
        int overdueFields = (int) fieldAssignmentService.listDueFields(today).stream()
                .filter(d -> d.isOverdue())
                .count();
        BigDecimal lastTotal = dashboardRepository.findLastFinalisedWeekTotal();
        return new ManagerDashboard(pendingRechecks, overdueFields, lastTotal);
    }

    public SupervisorDashboard getSupervisorDashboard(LocalDate today) {
        int present = dashboardRepository.countPresentPluckersOnDate(today);
        BigDecimal kgSoFar = dashboardRepository.sumNetKgOnDate(today);
        int fieldsDue = fieldAssignmentService.listDueFields(today).size();
        return new SupervisorDashboard(today, present, kgSoFar, fieldsDue);
    }

    public ClerkDashboard getClerkDashboard() {
        int closedPending = dashboardRepository.countClosedDaysWithoutWageRun();
        int drafts = dashboardRepository.countDraftSlips();
        return new ClerkDashboard(closedPending, drafts);
    }

    public Optional<PluckerDashboard> findPluckerDashboard(long userId, LocalDate today) {
        return pluckerSelfService.findPluckerForUser(userId)
                .map(plucker -> buildPluckerDashboard(plucker, today));
    }

    private PluckerDashboard buildPluckerDashboard(Plucker plucker, LocalDate today) {
        BigDecimal todayKg = weighmentRepository.sumNetKgForPluckerOnDate(plucker.id(), today);
        BigDecimal targetKg = resolveTodayTarget(plucker.id(), today);
        Optional<BigDecimal> lastSlip = wageSlipRepository.findSlipsByPlucker(plucker.id()).stream()
                .findFirst()
                .map(WageSlip::netPayable);
        return new PluckerDashboard(todayKg, targetKg, lastSlip);
    }

    private BigDecimal resolveTodayTarget(long pluckerId, LocalDate today) {
        AttendanceStatus status = attendanceRepository.findStatusByPluckerAndDate(today, pluckerId)
                .orElse(AttendanceStatus.PRESENT);
        SeasonType season = rateCardRepository.findSeasonTypeOnDate(today).orElse(SeasonType.NORMAL);
        return rateCardRepository.findValidRateOnDate(season, today)
                .map(rate -> rate.effectiveTarget(status))
                .orElse(BigDecimal.ZERO);
    }
}
