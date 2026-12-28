package com.teaworks.model;

import java.math.BigDecimal;
import java.util.Optional;

public record PluckerDashboard(BigDecimal todayNetKg, BigDecimal todayTargetKg, Optional<BigDecimal> lastSlipAmount) {
}
