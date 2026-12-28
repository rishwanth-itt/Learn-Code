package com.teaworks.model;

import java.time.LocalDate;

public record PluckerAttendanceView(
        LocalDate workDate,
        AttendanceStatus status,
        String assignedFieldCode
) {
}
