package com.teaworks.service.wage;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceStatus;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.PendingAdjustment;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerWeekData;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import com.teaworks.model.WageRunInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WageCalculatorTest {

    private static final BigDecimal MIN_WAGE = new BigDecimal("232.00");
    private static final List<String> DEFAULT_ORDER = List.of(
            "BASE", "INCENTIVE", "SEASON", "ADJUSTMENT", "DEDUCTION", "MINIMUM_WAGE"
    );

    private WageCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new WageCalculator(List.of(
                new BaseWageRule(),
                new IncentiveRule(),
                new SeasonRule(),
                new AdjustmentRule(),
                new DeductionRule(),
                new MinimumWageRule()
        ));
    }

    @Test
    void calculatesPeakWeekWithIncentiveSeasonAndAdvanceMatchingExample3() {
        RateCard peak = peakRate(new BigDecimal("250.00"), LocalDate.of(2026, 4, 1), null);
        LocalDate start = LocalDate.of(2026, 12, 1);
        List<DailyPluckSummary> days = List.of(
                day(start, "28.00", peak),
                day(start.plusDays(1), "29.00", peak),
                day(start.plusDays(2), "28.00", peak),
                day(start.plusDays(3), "29.00", peak),
                day(start.plusDays(4), "29.00", peak),
                day(start.plusDays(5), "29.00", peak)
        );
        Advance adv = new Advance(1L, 1L, new BigDecimal("500.00"), start.minusDays(10),
                new BigDecimal("200.00"), new BigDecimal("500.00"), AdvanceStatus.ACTIVE);
        WageCalculationContext ctx = contextFor("P1004", start, days, List.of(), Optional.of(adv));

        calculator.calculate(ctx, DEFAULT_ORDER);

        assertEquals(new BigDecimal("1445.20"), ctx.runningPay());
    }

    @Test
    void splitsBaseLinesAcrossRateChangeMatchingExample4() {
        RateCard oldRate = peakRate(new BigDecimal("250.00"), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 12, 10));
        RateCard newRate = peakRate(new BigDecimal("275.00"), LocalDate.of(2026, 12, 11), null);
        LocalDate start = LocalDate.of(2026, 12, 8);
        List<DailyPluckSummary> days = IntStream.range(0, 6)
                .mapToObj(i -> {
                    LocalDate d = start.plusDays(i);
                    RateCard r = i < 3 ? oldRate : newRate;
                    return day(d, "25.00", r);
                })
                .toList();
        WageCalculationContext ctx = contextFor("P1004", start, days, List.of(), Optional.empty());

        calculator.calculate(ctx, List.of("BASE", "MINIMUM_WAGE"));

        assertEquals(new BigDecimal("1575.00"), ctx.runningPay());
    }

    @Test
    void capsAdvanceRecoveryAtMinimumWageFloorMatchingExample6() {
        RateCard normal = new RateCard(2L, SeasonType.NORMAL, new BigDecimal("22.00"),
                new BigDecimal("250.00"), new BigDecimal("5.00"), BigDecimal.ZERO,
                LocalDate.of(2026, 4, 1), null);
        LocalDate start = LocalDate.of(2026, 12, 1);
        List<DailyPluckSummary> days = List.of(
                day(start, "20.00", normal),
                day(start.plusDays(1), "20.00", normal),
                day(start.plusDays(2), "20.00", normal)
        );
        Advance adv = new Advance(1L, 3L, new BigDecimal("1000.00"), start.minusDays(15),
                new BigDecimal("200.00"), new BigDecimal("1000.00"), AdvanceStatus.ACTIVE);
        WageCalculationContext ctx = contextFor("P1019", start, days, List.of(), Optional.of(adv));

        calculator.calculate(ctx, DEFAULT_ORDER);

        assertEquals(new BigDecimal("696.00"), ctx.runningPay());
        assertEquals(new BigDecimal("54.00"), ctx.advanceRecovered());
        assertEquals(new BigDecimal("946.00"), ctx.advanceBalanceAfter());
    }

    @Test
    void throwsNamedPluckerErrorWhenBaseRateMissingMatchingExample7() {
        LocalDate dec12 = LocalDate.of(2026, 12, 12);
        List<DailyPluckSummary> days = List.of(
                new DailyPluckSummary(dec12, AttendanceStatus.PRESENT, new BigDecimal("20.00"), Optional.empty())
        );
        WageCalculationContext ctx = contextFor("P1205", dec12, days, List.of(), Optional.empty());

        ValidationException ex = assertThrows(ValidationException.class,
                () -> calculator.calculate(ctx, DEFAULT_ORDER));

        assertEquals("ERROR at P1205: no base rate valid on 12-Dec-2026", ex.getMessage());
    }

    @Test
    void topsUpPayWhenBelowMinimumWageFloor() {
        RateCard lowBase = new RateCard(3L, SeasonType.LEAN, new BigDecimal("18.00"),
                new BigDecimal("200.00"), new BigDecimal("4.00"), BigDecimal.ZERO,
                LocalDate.of(2026, 4, 1), null);
        LocalDate start = LocalDate.of(2026, 12, 1);
        List<DailyPluckSummary> days = List.of(day(start, "15.00", lowBase));
        WageCalculationContext ctx = contextFor("P1019", start, days, List.of(), Optional.empty());

        calculator.calculate(ctx, DEFAULT_ORDER);

        assertEquals(new BigDecimal("232.00"), ctx.runningPay());
    }

    @Test
    void rejectsRuleOrderWhenMinimumWageIsNotLast() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        WageCalculationContext ctx = contextFor("P1004", start, List.of(), List.of(), Optional.empty());

        assertThrows(ValidationException.class,
                () -> calculator.calculate(ctx, List.of("BASE", "MINIMUM_WAGE", "DEDUCTION")));
    }

    private RateCard peakRate(BigDecimal base, LocalDate from, LocalDate to) {
        return new RateCard(1L, SeasonType.PEAK, new BigDecimal("25.00"),
                base, new BigDecimal("6.00"), new BigDecimal("10.00"), from, to);
    }

    private DailyPluckSummary day(LocalDate date, String netKg, RateCard rate) {
        return new DailyPluckSummary(date, AttendanceStatus.PRESENT, new BigDecimal(netKg), Optional.of(rate));
    }

    private WageCalculationContext contextFor(
            String pluckerCode,
            LocalDate start,
            List<DailyPluckSummary> days,
            List<PendingAdjustment> adjustments,
            Optional<Advance> advance
    ) {
        Plucker plucker = new Plucker(1L, pluckerCode, 4L, "Test Plucker", 1L, 1L, start.minusYears(1), true);
        PluckerWeekData weekData = new PluckerWeekData(plucker, "G1", days, adjustments, advance);
        WageRunInput runInput = new WageRunInput(start, start.plusDays(5), MIN_WAGE, DEFAULT_ORDER, 3L);
        return new WageCalculationContext(weekData, runInput);
    }
}
