package com.teaworks.model;

import java.math.BigDecimal;

public record ManagerDashboard(int pendingRechecks, int overdueFields, BigDecimal lastWeekWageTotal) {
}
