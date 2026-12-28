package com.teaworks.model;

import java.math.BigDecimal;

public record PendingAdjustment(long id, long pluckerId, BigDecimal amount, String description) {
}
