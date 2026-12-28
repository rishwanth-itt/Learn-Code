package com.teaworks.model;

import java.time.LocalDate;

public record Season(long id, String name, SeasonType seasonType, LocalDate startDate, LocalDate endDate) {
}
