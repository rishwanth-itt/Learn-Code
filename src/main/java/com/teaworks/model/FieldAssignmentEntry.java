package com.teaworks.model;

import java.time.LocalDate;

public record FieldAssignmentEntry(
        LocalDate workDate,
        long groupId,
        long pluckerId,
        long fieldId,
        long supervisorId
) {
}
