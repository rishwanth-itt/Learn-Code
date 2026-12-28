package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.repository.SettingsRepository;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Component
public class WageWeekPolicy {

    private static final int WORK_WEEK_DAYS = 6;
    private static final String DEFAULT_WEEK_START = "MONDAY";

    private final SettingsRepository settingsRepository;

    public WageWeekPolicy(SettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public int workWeekDays() {
        return WORK_WEEK_DAYS;
    }

    public LocalDate resolveWeekEnd(LocalDate weekStart) {
        DayOfWeek configuredStart = DayOfWeek.valueOf(
                settingsRepository.getSetting("week_start_day", DEFAULT_WEEK_START).toUpperCase());
        if (weekStart.getDayOfWeek() != configuredStart) {
            throw new ValidationException(
                    "Week start must be a " + configuredStart + " (got " + weekStart.getDayOfWeek() + ").");
        }
        return weekStart.plusDays(WORK_WEEK_DAYS - 1);
    }
}
