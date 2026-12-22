package com.teaworks.model;

import java.time.LocalDate;

public record NewPluckerRequest(
        String pluckerCode,
        Long userId,
        String fullName,
        long groupId,
        long defaultBasketId,
        LocalDate joinDate
) {
}
