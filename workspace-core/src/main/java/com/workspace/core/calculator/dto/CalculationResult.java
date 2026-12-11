package com.workspace.core.calculator.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

public record CalculationResult(
        String formattedExpression,
        BigDecimal result,
        LocalDateTime timestamp
) {
    public CalculationResult {
        Objects.requireNonNull(formattedExpression, "İfade metni null olamaz.");
        Objects.requireNonNull(result, "Sonuç null olamaz.");
        Objects.requireNonNull(timestamp, "Zaman damgası null olamaz.");
    }
}
