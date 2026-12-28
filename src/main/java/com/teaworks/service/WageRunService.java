package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.PendingAdjustment;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.PluckerWeekData;
import com.teaworks.model.RateCard;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class WageRunService {

    private static final String DEFAULT_MIN_WAGE = "232.00";

    private final WageWeekPolicy weekPolicy;
    private final MasterDataRepository masterDataRepository;
    private final MasterDataService masterDataService;
    private final RateCardRepository rateCardRepository;
    private final AdvanceRepository advanceRepository;
    private final SettingsRepository settingsRepository;
    private final WageSlipRepository wageSlipRepository;
    private final WageCalculator wageCalculator;

    public WageRunService(
            WageWeekPolicy weekPolicy,
            MasterDataRepository masterDataRepository,
            MasterDataService masterDataService,
            RateCardRepository rateCardRepository,
            AdvanceRepository advanceRepository,
            SettingsRepository settingsRepository,
            WageSlipRepository wageSlipRepository,
            WageCalculator wageCalculator
    ) {
        this.weekPolicy = weekPolicy;
        this.masterDataRepository = masterDataRepository;
        this.masterDataService = masterDataService;
        this.rateCardRepository = rateCardRepository;
        this.advanceRepository = advanceRepository;
        this.settingsRepository = settingsRepository;
        this.wageSlipRepository = wageSlipRepository;
        this.wageCalculator = wageCalculator;
    }

    @Transactional
    public List<WageSlip> runWeeklyWages(LocalDate weekStart, long clerkId) {
        LocalDate weekEnd = weekPolicy.resolveWeekEnd(weekStart);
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
        LocalDate weekEnd = weekPolicy.resolveWeekEnd(weekStart);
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

    public List<WageSlip> listWeekSlips(LocalDate weekStart) {
        return wageSlipRepository.findSlipsByWeek(weekStart);
    }

    private void ensureWeekReadyForRun(LocalDate weekStart, LocalDate weekEnd) {
        int expectedDays = weekPolicy.workWeekDays();
        if (wageSlipRepository.hasFinalisedSlipsForWeek(weekStart)) {
            throw new ValidationException("Week " + weekStart + " is already finalised and cannot be re-run.");
        }
        if (wageSlipRepository.countOpenWorkDays(weekStart, weekEnd) > 0) {
            throw new ValidationException("All work days in " + weekStart + " to " + weekEnd + " must be closed first.");
        }
        if (wageSlipRepository.countClosedDays(weekStart, weekEnd) < expectedDays) {
            throw new ValidationException(
                    "All " + expectedDays + " days (" + weekStart + " to " + weekEnd
                            + ") must be closed before running wages.");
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
        PluckerWeekData weekData = loadPluckerWeekData(plucker, groupCode, input);
        WageCalculationContext context = new WageCalculationContext(weekData, input);
        wageCalculator.calculate(context, input.orderedRules());
        persistSlip(weekData, context, input);
    }

    private PluckerWeekData loadPluckerWeekData(Plucker plucker, String groupCode, WageRunInput input) {
        List<DailyPluckSummary> dailySummaries = loadDailySummaries(plucker.id(), input.weekStart(), input.weekEnd());
        List<PendingAdjustment> adjustments = wageSlipRepository.findUnappliedAdjustments(plucker.id());
        Optional<Advance> advance = advanceRepository.findActiveByPlucker(plucker.id()).stream().findFirst();
        return new PluckerWeekData(plucker, groupCode, dailySummaries, adjustments, advance);
    }

    private void persistSlip(PluckerWeekData weekData, WageCalculationContext context, WageRunInput input) {
        Plucker plucker = weekData.plucker();
        WageSlip slip = new WageSlip(
                0L, plucker.id(), plucker.pluckerCode(), plucker.fullName(), weekData.groupCode(),
                input.weekStart(), input.weekEnd(), context.daysPresent(), context.totalNetKg(),
                context.runningPay(), context.advanceInstalmentDue(), context.advanceRecovered(),
                context.advanceBalanceAfter(), WageSlipStatus.DRAFT, context.lines());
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
        Optional<RateCard> rate = rateCardRepository.findSeasonTypeOnDate(row.workDate())
                .flatMap(season -> rateCardRepository.findValidRateOnDate(season, row.workDate()));
        return new DailyPluckSummary(row.workDate(), row.status(), row.netKg(), rate);
    }
}
