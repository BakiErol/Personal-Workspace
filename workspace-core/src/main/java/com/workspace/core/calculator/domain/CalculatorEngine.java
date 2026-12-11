package com.workspace.core.calculator.domain;

import com.workspace.core.calculator.exception.CalculationException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class CalculatorEngine {

    private final Map<String, MathOperator> operators = new HashMap<>();

    public CalculatorEngine(List<MathOperator> operatorList) {
        Objects.requireNonNull(operatorList, "Operatör listesi null olamaz.");
        for (MathOperator operator : operatorList) {
            operators.put(operator.symbol(), operator);
        }
    }

    public static CalculatorEngine withDefaultOperators() {
        return new CalculatorEngine(List.of(
                new AdditionOperator(),
                new SubtractionOperator(),
                new MultiplicationOperator(),
                new DivisionOperator()
        ));
    }

    public BigDecimal evaluate(BigDecimal left, String symbol, BigDecimal right) {
        MathOperator operator = operators.get(symbol);
        if (operator == null) {
            throw new CalculationException("Desteklenmeyen işlem operatörü: " + symbol);
        }
        return operator.apply(left, right);
    }
}
