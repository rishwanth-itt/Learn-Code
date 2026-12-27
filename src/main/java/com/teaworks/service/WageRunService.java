package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceStatus;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.PendingAdjustment;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.PluckerWeekData;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.WageRunInput;
import com.teaworks.model.WageSlip;
import com.teaworks.model.WageSlipStatus;
import com.teaworks.repository.AdvanceRepository;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WageSlipRepository;
import com.teaworks.repository.WageSlipRepository.DailyAttendanceNetRow;
import com.teaworks.service.wage.WageCalculationContext;
import com.teaworks.service.wage.WageCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class WageRunService {

    private static final int WORK_WEEK_DAYS = 6;
    private static final String DEFAULT_MIN_WAGE = "232.00";
    private static final String DEFAULT_WEEK_START = "MONDAY";

    private final MasterDataRepository masterDataRepository;
    private final MasterDataService masterDataService;
    private final RateCardRepository rateCardRepository;
    private final AdvanceRepository advanceRepository;
    private final SettingsRepository settingsRepository;
    private final WageSlipRepository wageSlipRepository;
    private final WageCalculator wageCalculator;
    private final AuditService auditService;

    public WageRunService(
            MasterDataRepository masterDataRepository,
            MasterDataService masterDataService,
            RateCardRepository rateCardRepository,
            AdvanceRepository advanceRepository,
            SettingsRepository settingsRepository,
            WageSlipRepository wageSlipRepository,
            WageCalculator wageCalculator,
            AuditService auditService
    ) {
        this.masterDataRepository = masterDataRepository;
        this.masterDataService = masterDataService;
        this.rateCardRepository = rateCardRepository;
        this.advanceRepository = advanceRepository;
        this.settingsRepository = settingsRepository;
        this.wageSlipRepository = wageSlipRepository;
        this.wageCalculator = wageCalculator;
        this.auditService = auditService;
    }

    @Transactional
    public List<WageSlip> runWeeklyWages(LocalDate weekStart, long clerkId) {
        LocalDate weekEnd = validateAndResolveWeekEnd(weekStart);
        ensureWeekReadyForRun(weekStart, weekEnd);
        wageSlipRepository.deleteDraftSlipsForWeek(weekStart);

        WageRunInput input = buildRunInput(weekStart, weekEnd, clerkId);
        Map<Long, String> groupCodes = loadGroupCodesById();
        for (Plucker plucker : masterDataRepository.findAllActivePluckers()) {
            calculateAndSaveSlip(plucker, groupCodes.getOrDefault(plucker.groupId(), ""), input);
        }
        return wageSlipRepository.findSlipsByWeek(weekStart);
    }

    @Transactional
    public WageSlip recalculateDraftSlip(LocalDate weekStart, String pluckerCode, long clerkId) {
        LocalDate weekEnd = validateAndResolveWeekEnd(weekStart);
        if (wageSlipRepository.hasFinalisedSlipsForWeek(weekStart)) {
            throw new ValidationException("Week " + weekStart + " is already finalised and locked.");
        }
        Plucker plucker = masterDataService.requirePlucker(pluckerCode);
        wageSlipRepository.deleteDraftSlipForPlucker(plucker.id(), weekStart);

        WageRunInput input = buildRunInput(weekStart, weekEnd, clerkId);
        String groupCode = masterDataService.requireGroupById(plucker.groupId()).groupCode();
        calculateAndSaveSlip(plucker, groupCode, input);
        return wageSlipRepository.findSlipByPluckerAndWeek(plucker.id(), weekStart)
                .orElseThrow(() -> new IllegalStateException("Recalculated slip missing for " + pluckerCode));
    }

    @Transactional
    public int finaliseWeek(LocalDate weekStart, long clerkId) {
        LocalDate weekEnd = validateAndResolveWeekEnd(weekStart);
        List<WageSlip> slips = wageSlipRepository.findSlipsByWeek(weekStart);
        ensureSlipsReadyToFinalise(slips, weekStart, weekEnd);

        for (WageSlip slip : slips) {
            applyAdvanceRecoveryIfAny(slip);
        }
        wageSlipRepository.finaliseWeek(weekStart, clerkId);
        auditService.record(
                AuditEntry.forFinaliseWeek(weekStart + " to " + weekEnd, slips.size(), clerkId)
        );
        return slips.size();
    }

    public List<WageSlip> listWeekSlips(LocalDate weekStart) {
        return wageSlipRepository.findSlipsByWeek(weekStart);
    }

    private LocalDate validateAndResolveWeekEnd(LocalDate weekStart) {
        DayOfWeek configuredStart = DayOfWeek.valueOf(
                settingsRepository.getSetting("week_start_day", DEFAULT_WEEK_START).toUpperCase()
        );
        if (weekStart.getDayOfWeek() != configuredStart) {
            throw new ValidationException(
                    "Week start must be a " + configuredStart + " (got " + weekStart.getDayOfWeek() + ")."
            );
        }
        return weekStart.plusDays(WORK_WEEK_DAYS - 1);
    }

    private void ensureWeekReadyForRun(LocalDate weekStart, LocalDate weekEnd) {
        if (wageSlipRepository.hasFinalisedSlipsForWeek(weekStart)) {
            throw new ValidationException("Week " + weekStart + " is already finalised and cannot be re-run.");
        }
        if (wageSlipRepository.countOpenWorkDays(weekStart, weekEnd) > 0) {
            throw new ValidationException("All work days in " + weekStart + " to " + weekEnd + " must be closed first.");
        }
        if (wageSlipRepository.countClosedDays(weekStart, weekEnd) < WORK_WEEK_DAYS) {
            throw new ValidationException(
                    "All " + WORK_WEEK_DAYS + " days (" + weekStart + " to " + weekEnd + ") must be closed before running wages."
            );
        }
        if (wageSlipRepository.countPendingRechecksForWeek(weekStart, weekEnd) > 0) {
            throw new ValidationException("Resolve all pending re-check requests for this week before running wages.");
        }
    }

    private WageRunInput buildRunInput(LocalDate weekStart, LocalDate weekEnd, long clerkId) {
        BigDecimal minWage = new BigDecimal(settingsRepository.getSetting("min_wage_per_day", DEFAULT_MIN_WAGE));
        List<String> orderedRules = settingsRepository.getEnabledRuleOrder();
        return new WageRunInput(weekStart, weekEnd, minWage, orderedRules, clerkId);
    }

    private Map<Long, String> loadGroupCodesById() {
        return masterDataRepository.findAllGroups().stream()
                .collect(Collectors.toMap(PluckerGroup::id, PluckerGroup::groupCode));
    }

    private void calculateAndSaveSlip(Plucker plucker, String groupCode, WageRunInput input) {
        List<DailyPluckSummary> dailySummaries = loadDailySummaries(plucker.id(), input.weekStart(), input.weekEnd());
        List<PendingAdjustment> adjustments = wageSlipRepository.findUnappliedAdjustments(plucker.id());
        Optional<Advance> advance = advanceRepository.findActiveByPlucker(plucker.id()).stream().findFirst();

        PluckerWeekData weekData = new PluckerWeekData(
                plucker, groupCode, dailySummaries, adjustments, advance
        );
        WageCalculationContext context = new WageCalculationContext(weekData, input);
        wageCalculator.calculate(context, input.orderedRules());

        WageSlip slip = new WageSlip(
                0L, plucker.id(), plucker.pluckerCode(), plucker.fullName(), groupCode,
                input.weekStart(), input.weekEnd(), context.daysPresent(), context.totalNetKg(),
                context.runningPay(), context.advanceInstalmentDue(), context.advanceRecovered(),
                context.advanceBalanceAfter(), WageSlipStatus.DRAFT, context.lines()
        );
        long slipId = wageSlipRepository.insertSlip(slip, input.clerkId());
        wageSlipRepository.insertSlipLines(slipId, context.lines());
        wageSlipRepository.markAdjustmentsApplied(slipId, context.appliedAdjustmentIds());
    }

    private List<DailyPluckSummary> loadDailySummaries(long pluckerId, LocalDate weekStart, LocalDate weekEnd) {
        return wageSlipRepository.findDailyNetForPlucker(pluckerId, weekStart, weekEnd).stream()
                .map(this::toDailySummary)
                .toList();
    }

    private DailyPluckSummary toDailySummary(DailyAttendanceNetRow row) {
        RateCard rate = rateCardRepository.findSeasonTypeOnDate(row.workDate())
                .flatMap(season -> rateCardRepository.findValidRateOnDate(season, row.workDate()))
                .orElse(null);
        return new DailyPluckSummary(row.workDate(), row.status(), row.netKg(), rate);
    }

    private void ensureSlipsReadyToFinalise(List<WageSlip> slips, LocalDate weekStart, LocalDate weekEnd) {
        if (slips.isEmpty()) {
            throw new ValidationException("No draft wage slips found for week starting " + weekStart);
        }
        boolean hasDrafts = slips.stream().anyMatch(s -> s.status() == WageSlipStatus.DRAFT);
        if (!hasDrafts) {
            throw new ValidationException("Week " + weekStart + " is already finalised.");
        }
        if (wageSlipRepository.countPendingRechecksForWeek(weekStart, weekEnd) > 0) {
            throw new ValidationException("Cannot finalise while re-check requests for this week are pending.");
        }
    }

    private void applyAdvanceRecoveryIfAny(WageSlip slip) {
        if (slip.advanceRecovered().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Advance advance = advanceRepository.findActiveByPlucker(slip.pluckerId()).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Active advance missing for " + slip.pluckerCode()));
        BigDecimal newBalance = advance.balance().subtract(slip.advanceRecovered());
        if (newBalance.compareTo(BigDecimal.ZERO) <= 0) {
            advanceRepository.updateBalance(advance.id(), BigDecimal.ZERO, AdvanceStatus.CLOSED);
        } else {
            advanceRepository.updateBalance(advance.id(), newBalance, AdvanceStatus.ACTIVE);
        }
    }
}
