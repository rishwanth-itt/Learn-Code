package com.teaworks.model;

import java.time.LocalDate;

public record RaiseRecheckInput(
        long userId,
        long weighmentId,
        String reason,
        LocalDate requestDate
) {
}
