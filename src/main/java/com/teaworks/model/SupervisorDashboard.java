package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SupervisorDashboard(LocalDate today, int pluckersPresent, BigDecimal kgSoFar, int fieldsDue) {
}
