package com.workspace.core.calculator.domain;

import java.math.BigDecimal;

public interface MathOperator {
    String symbol();
    BigDecimal apply(BigDecimal left, BigDecimal right);
}
