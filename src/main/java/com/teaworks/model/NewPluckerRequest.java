package com.teaworks.model;

import java.time.LocalDate;
import java.util.Optional;

public record NewPluckerRequest(
        String pluckerCode,
        Optional<Long> userId,
        String fullName,
        long groupId,
        long defaultBasketId,
        LocalDate joinDate
) {
}
