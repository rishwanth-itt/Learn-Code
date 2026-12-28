package com.teaworks.model;

import java.math.BigDecimal;

public record Basket(long id, String basketType, BigDecimal tareWeightKg, boolean active) {
}
