package com.workspace.core.calculator.domain;

import java.math.BigDecimal;

public class AdditionOperator implements MathOperator {
    @Override
    public String symbol() {
        return "+";
    }

    @Override
    public BigDecimal apply(BigDecimal left, BigDecimal right) {
        return left.add(right);
    }
}
