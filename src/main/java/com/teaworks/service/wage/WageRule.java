package com.teaworks.service.wage;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.RateCard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public abstract class WageRule {

    protected static final int MONEY_SCALE = 2;
    private static final DateTimeFormatter ERROR_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);

    public abstract String ruleCode();

    public abstract void apply(WageCalculationContext context);

    protected RateCard requireRate(DailyPluckSummary day, String pluckerCode) {
        if (day.rateCard() == null) {
            throw new ValidationException(
                    "ERROR at " + pluckerCode + ": no base rate valid on " + formatDate(day.workDate())
            );
        }
        return day.rateCard();
    }

    protected BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    protected String formatDate(LocalDate date) {
        return date.format(ERROR_DATE_FORMAT);
    }
}
