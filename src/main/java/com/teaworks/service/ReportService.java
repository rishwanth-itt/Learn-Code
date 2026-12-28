package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DateRange;
import com.teaworks.model.DueField;
import com.teaworks.model.FieldYieldInput;
import com.teaworks.model.FieldYieldReportRow;
import com.teaworks.model.PluckerPerformanceRow;
import com.teaworks.model.RateCard;
import com.teaworks.model.RotationFairnessRow;
import com.teaworks.repository.MasterDataRepository;
import com.teaworks.repository.RateCardRepository;
import com.teaworks.repository.ReportRepository;
import com.teaworks.repository.ReportRepository.PluckerDayWorkRow;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.util.FieldYieldCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ReportService {

    private static final String DEFAULT_MADE_TEA_PCT = "22.00";
    private static final int SCALE = 2;

    private final MasterDataRepository masterDataRepository;
    private final FieldAssignmentService fieldAssignmentService;
    private final RateCardRepository rateCardRepository;
    private final SettingsRepository settingsRepository;
    private final ReportRepository reportRepository;

    public ReportService(
            MasterDataRepository masterDataRepository,
            FieldAssignmentService fieldAssignmentService,
            RateCardRepository rateCardRepository,
            SettingsRepository settingsRepository,
            ReportRepository reportRepository
    ) {
        this.masterDataRepository = masterDataRepository;
        this.fieldAssignmentService = fieldAssignmentService;
        this.rateCardRepository = rateCardRepository;
        this.settingsRepository = settingsRepository;
        this.reportRepository = reportRepository;
    }

    public List<FieldYieldReportRow> getFieldYieldReport(YearMonth month) {
        DateRange current = new DateRange(month.atDay(1), month.atEndOfMonth());
        YearMonth previousMonth = month.minusMonths(1);
        DateRange previous = new DateRange(previousMonth.atDay(1), previousMonth.atEndOfMonth());

        Map<Long, BigDecimal> currentTotals = reportRepository.sumNetKgByField(current);
        Map<Long, BigDecimal> previousTotals = reportRepository.sumNetKgByField(previous);
        BigDecimal madeTeaPct = new BigDecimal(settingsRepository.getSetting("made_tea_pct", DEFAULT_MADE_TEA_PCT));

        return masterDataRepository.findAllFields().stream()
                .map(field -> FieldYieldCalculator.buildRow(new FieldYieldInput(
                        field,
                        currentTotals.getOrDefault(field.id(), BigDecimal.ZERO),
                        previousTotals.getOrDefault(field.id(), BigDecimal.ZERO),
                        madeTeaPct
                )))
                .toList();
    }

    public List<DueField> getOverdueFields(LocalDate asOfDate) {
        return fieldAssignmentService.listDueFields(asOfDate);
    }

    public List<PluckerPerformanceRow> getPluckerPerformanceReport(DateRange range) {
        validateDateRange(range);
        Map<String, PerformanceAccumulator> byPlucker = new LinkedHashMap<>();
        for (PluckerDayWorkRow row : reportRepository.findPluckerDailyWork(range)) {
            PerformanceAccumulator acc = byPlucker.computeIfAbsent(
                    row.pluckerCode(),
                    k -> new PerformanceAccumulator(row.pluckerCode(), row.fullName(), row.groupCode())
            );
            accumulateDay(acc, row);
        }
        return byPlucker.values().stream()
                .map(PerformanceAccumulator::toRow)
                .sorted(Comparator.comparing(PluckerPerformanceRow::totalNetKg).reversed())
                .toList();
    }

    public List<RotationFairnessRow> getRotationFairnessReport(DateRange range) {
        validateDateRange(range);
        return reportRepository.findRotationFairness(range);
    }

    private void validateDateRange(DateRange range) {
        if (range.toDate().isBefore(range.fromDate())) {
            throw new ValidationException("To date cannot be before from date.");
        }
    }

    private void accumulateDay(PerformanceAccumulator acc, PluckerDayWorkRow row) {
        if (row.workDate().isEmpty() || row.status().isEmpty()) {
            return;
        }
        LocalDate date = row.workDate().get();
        AttendanceStatus status = row.status().get();
        acc.totalNetKg = acc.totalNetKg.add(row.netKg());
        switch (status) {
            case PRESENT -> recordPresent(acc, date, status, row.netKg());
            case HALF_DAY -> recordHalfDay(acc, date, status, row.netKg());
            case ABSENT -> acc.absentDays++;
            case LEAVE -> acc.leaveDays++;
        }
    }

    private void recordPresent(PerformanceAccumulator acc, LocalDate date, AttendanceStatus status, BigDecimal netKg) {
        acc.presentDays++;
        countMissIfBelowTarget(acc, date, status, netKg);
    }

    private void recordHalfDay(PerformanceAccumulator acc, LocalDate date, AttendanceStatus status, BigDecimal netKg) {
        acc.halfDays++;
        countMissIfBelowTarget(acc, date, status, netKg);
    }

    private void countMissIfBelowTarget(
            PerformanceAccumulator acc,
            LocalDate date,
            AttendanceStatus status,
            BigDecimal netKg
    ) {
        resolveTarget(date, status).ifPresent(target -> {
            if (netKg.compareTo(target) < 0) {
                acc.targetMisses++;
            }
        });
    }

    private Optional<BigDecimal> resolveTarget(LocalDate date, AttendanceStatus status) {
        Optional<RateCard> rate = rateCardRepository.findSeasonTypeOnDate(date)
                .flatMap(season -> rateCardRepository.findValidRateOnDate(season, date));
        return rate.map(r -> r.effectiveTarget(status));
    }

    private static final class PerformanceAccumulator {
        private final String pluckerCode;
        private final String fullName;
        private final String groupCode;
        private BigDecimal totalNetKg = BigDecimal.ZERO;
        private int presentDays;
        private int halfDays;
        private int absentDays;
        private int leaveDays;
        private int targetMisses;

        private PerformanceAccumulator(String pluckerCode, String fullName, String groupCode) {
            this.pluckerCode = pluckerCode;
            this.fullName = fullName;
            this.groupCode = groupCode;
        }

        private PluckerPerformanceRow toRow() {
            return new PluckerPerformanceRow(
                    pluckerCode, fullName, groupCode,
                    totalNetKg.setScale(SCALE, RoundingMode.HALF_UP),
                    presentDays, halfDays, absentDays, leaveDays, targetMisses
            );
        }
    }
}
