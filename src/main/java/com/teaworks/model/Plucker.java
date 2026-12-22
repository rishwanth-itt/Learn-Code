package com.teaworks.model;

import java.time.LocalDate;

public record Plucker(
        long id,
        String pluckerCode,
        Long userId,
        String fullName,
        long groupId,
        long defaultBasketId,
        LocalDate joinDate,
        boolean active
) {
}
