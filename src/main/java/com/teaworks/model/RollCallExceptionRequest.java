package com.teaworks.model;

import java.time.LocalDate;

public record RollCallExceptionRequest(
        LocalDate workDate,
        String pluckerCode,
        AttendanceStatus status,
        long supervisorId
) {
}
