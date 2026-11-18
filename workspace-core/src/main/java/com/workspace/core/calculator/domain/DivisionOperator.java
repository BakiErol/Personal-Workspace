package com.workspace.core.calculator.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class DivisionOperator implements MathOperator {
    @Override
    public String symbol() {
        return "/";
    }

    @Override
    public BigDecimal apply(BigDecimal left, BigDecimal right) {
        if (right.compareTo(BigDecimal.ZERO) == 0) {
            throw new ArithmeticException("Sıfıra bölme yapılamaz.");
        }
        return left.divide(right, 10, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}