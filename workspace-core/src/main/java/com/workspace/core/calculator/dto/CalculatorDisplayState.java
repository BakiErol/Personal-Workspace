package com.workspace.core.calculator.dto;

import java.math.BigDecimal;
import java.util.Objects;

public record CalculatorDisplayState(
        String displayText,
        String expressionText,
        BigDecimal currentValue,
        boolean error
) {
    public CalculatorDisplayState {
        Objects.requireNonNull(displayText, "displayText null olamaz.");
        Objects.requireNonNull(expressionText, "expressionText null olamaz.");
        Objects.requireNonNull(currentValue, "currentValue null olamaz.");
    }
}
