package com.teaworks.model;

import java.time.LocalDate;

public record AttendanceRecord(
        long pluckerId,
        String pluckerCode,
        String fullName,
        LocalDate workDate,
        AttendanceStatus status
) {
}
