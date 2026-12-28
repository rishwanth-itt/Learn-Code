package com.teaworks.service.wage;

import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.RateCard;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class BaseWageRule extends WageRule {

    public static final String CODE = "BASE";

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        List<RateSegment> segments = groupRateSegments(context);
        if (segments.isEmpty()) {
            context.addLine(CODE, "0 days worked", BigDecimal.ZERO);
            return;
        }
        for (RateSegment seg : segments) {
            BigDecimal amount = scaleMoney(seg.days.multiply(seg.rate));
            context.addToPay(amount);
            context.addLine(CODE, formatDescription(seg, segments.size() > 1), amount);
        }
    }

    private List<RateSegment> groupRateSegments(WageCalculationContext context) {
        List<RateSegment> segments = new ArrayList<>();
        for (DailyPluckSummary day : context.dailySummaries()) {
            if (day.dayFraction().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            RateCard rate = requireRate(day, context.plucker().pluckerCode());
            appendDayToSegment(segments, day, rate.baseRatePerDay());
        }
        return segments;
    }

    private void appendDayToSegment(List<RateSegment> segments, DailyPluckSummary day, BigDecimal rate) {
        BigDecimal fraction = day.dayFraction();
        LocalDate date = day.workDate();
        if (!segments.isEmpty() && segments.getLast().rate.compareTo(rate) == 0) {
            RateSegment last = segments.getLast();
            last.days = last.days.add(fraction);
            last.endDate = date;
            return;
        }
        segments.add(new RateSegment(date, date, fraction, rate));
    }

    private String formatDescription(RateSegment seg, boolean multipleSegments) {
        String base = seg.days.stripTrailingZeros().toPlainString() + " days x Rs " + scaleMoney(seg.rate);
        if (!multipleSegments) {
            return base;
        }
        return base + " (" + formatDate(seg.startDate) + " to " + formatDate(seg.endDate) + ")";
    }

    private static final class RateSegment {
        private final LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal days;
        private final BigDecimal rate;

        private RateSegment(LocalDate startDate, LocalDate endDate, BigDecimal days, BigDecimal rate) {
            this.startDate = startDate;
            this.endDate = endDate;
            this.days = days;
            this.rate = rate;
        }
    }
}
