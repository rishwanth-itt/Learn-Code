package com.teaworks.model;

import java.time.LocalDate;

public record AssignFieldRequest(
        LocalDate workDate,
        String groupCode,
        String fieldCode,
        long supervisorId
) {
}
