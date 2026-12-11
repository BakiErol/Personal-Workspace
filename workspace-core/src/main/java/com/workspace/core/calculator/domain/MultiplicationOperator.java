package com.workspace.core.calculator.domain;

import java.math.BigDecimal;

public class MultiplicationOperator implements MathOperator {
    @Override
    public String symbol() {
        return "*";
    }

    @Override
    public BigDecimal apply(BigDecimal left, BigDecimal right) {
        return left.multiply(right);
    }
}
