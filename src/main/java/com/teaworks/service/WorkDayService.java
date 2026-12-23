package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.OpenWorkDayRequest;
import com.teaworks.model.WorkDay;
import com.teaworks.repository.FieldAssignmentRepository;
import com.teaworks.repository.SettingsRepository;
import com.teaworks.repository.WorkDayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class WorkDayService {

    private static final BigDecimal MAX_WET_LEAF_PCT = new BigDecimal("100");
    private static final String DEFAULT_WET_LEAF = "5.00";
    private static final String DEFAULT_ROUNDS = "3";

    private final WorkDayRepository workDayRepository;
    private final FieldAssignmentRepository fieldAssignmentRepository;
    private final SettingsRepository settingsRepository;

    public WorkDayService(
            WorkDayRepository workDayRepository,
            FieldAssignmentRepository fieldAssignmentRepository,
            SettingsRepository settingsRepository
    ) {
        this.workDayRepository = workDayRepository;
        this.fieldAssignmentRepository = fieldAssignmentRepository;
        this.settingsRepository = settingsRepository;
    }

    public BigDecimal getDefaultWetLeafPct() {
        return new BigDecimal(settingsRepository.getSetting("wet_leaf_pct", DEFAULT_WET_LEAF));
    }

    public int getDefaultTotalRounds() {
        return Integer.parseInt(settingsRepository.getSetting("default_rounds", DEFAULT_ROUNDS));
    }

    public WorkDay openWorkDay(OpenWorkDayRequest request) {
        validateOpenWorkDay(request);
        String division = request.division().trim();
        if (workDayRepository.findByDateAndDivision(request.workDate(), division).isPresent()) {
            throw new ValidationException("Work day already exists for " + division + " on " + request.workDate());
        }
        OpenWorkDayRequest normalized = new OpenWorkDayRequest(
                request.workDate(), division, request.wetLeafPct(), request.totalRounds(), request.supervisorId()
        );
        workDayRepository.create(normalized);
        return requireWorkDay(request.workDate(), division);
    }

    public WorkDay requireOpenWorkDay(LocalDate workDate, String division) {
        WorkDay day = requireWorkDay(workDate, division);
        if (day.closed()) {
            throw new ValidationException("Work day is already closed for " + division + " on " + workDate);
        }
        return day;
    }

    @Transactional
    public void closeWorkDay(LocalDate workDate, String division, long supervisorId) {
        WorkDay day = requireOpenWorkDay(workDate, division.trim());
        workDayRepository.close(day.id(), supervisorId);
        fieldAssignmentRepository.updateLastPluckedDates(day.workDate(), day.division());
    }

    private WorkDay requireWorkDay(LocalDate workDate, String division) {
        return workDayRepository.findByDateAndDivision(workDate, division)
                .orElseThrow(() -> new ValidationException(
                        "Work day has not been opened for " + division + " on " + workDate));
    }

    private void validateOpenWorkDay(OpenWorkDayRequest request) {
        if (request.workDate().isAfter(LocalDate.now())) {
            throw new ValidationException("Cannot open a work day for a future date: " + request.workDate());
        }
        if (request.division() == null || request.division().isBlank()) {
            throw new ValidationException("Division is required.");
        }
        if (request.wetLeafPct().compareTo(BigDecimal.ZERO) < 0
                || request.wetLeafPct().compareTo(MAX_WET_LEAF_PCT) > 0) {
            throw new ValidationException("Wet-leaf % must be between 0 and 100.");
        }
        if (request.totalRounds() <= 0) {
            throw new ValidationException("Total rounds must be positive.");
        }
    }
}
