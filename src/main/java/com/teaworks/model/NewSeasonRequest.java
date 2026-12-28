package com.teaworks.model;

import java.time.LocalDate;

public record NewSeasonRequest(String name, SeasonType seasonType, LocalDate startDate, LocalDate endDate) {
}
