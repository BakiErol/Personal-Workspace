package com.workspace.core.calculator.dto;

import java.math.BigDecimal;
import java.util.Objects;

public record CalculationRequest(
        BigDecimal leftOperand,
        String operatorSymbol,
        BigDecimal rightOperand
) {
    public CalculationRequest {
        Objects.requireNonNull(leftOperand, "Birinci sayı null olamaz.");
        Objects.requireNonNull(operatorSymbol, "İşlem sembolü null olamaz.");
        Objects.requireNonNull(rightOperand, "İkinci sayı null olamaz.");

        if (operatorSymbol.isBlank()) {
            throw new IllegalArgumentException("İşlem sembolü boş bırakılamaz.");
        }
    }
}
