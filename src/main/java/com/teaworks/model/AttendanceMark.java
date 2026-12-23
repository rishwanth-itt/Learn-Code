package com.teaworks.model;

import java.time.LocalDate;

public record AttendanceMark(
        LocalDate workDate,
        long pluckerId,
        AttendanceStatus status,
        long supervisorId
) {
}
