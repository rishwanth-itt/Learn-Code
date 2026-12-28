package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.repository.SettingsRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class WeighmentValidator {

    private static final String DEFAULT_MAX_GROSS = "30.00";

    private final SettingsRepository settingsRepository;

    public WeighmentValidator(SettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public void validateGrossWithinMax(BigDecimal grossKg) {
        BigDecimal maxGross = new BigDecimal(settingsRepository.getSetting("max_gross_kg", DEFAULT_MAX_GROSS));
        if (grossKg.compareTo(maxGross) > 0) {
            throw new ValidationException("Gross weight (" + grossKg + " kg) exceeds maximum " + maxGross + " kg.");
        }
    }

    public void validateRejectionReason(BigDecimal rejectedKg, String reason) {
        if (rejectedKg.compareTo(BigDecimal.ZERO) > 0 && (reason == null || reason.isBlank())) {
            throw new ValidationException("A reason is required when rejected leaf is more than 0.");
        }
    }

    public String normalizeRejectionReason(BigDecimal rejectedKg, String reason) {
        if (rejectedKg.compareTo(BigDecimal.ZERO) <= 0 || reason == null) {
            return null;
        }
        return reason.trim();
    }
}
