package com.workspace.core.calculator;

import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.domain.MathOperator;
import com.workspace.core.calculator.exception.CalculationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorEngineTest {

    private final CalculatorEngine engine = CalculatorEngine.withDefaultOperators();

    @Test
    void shouldPerformBasicArithmeticAccurately() {
        assertEquals(new BigDecimal("15.5"), engine.evaluate(new BigDecimal("10.2"), "+", new BigDecimal("5.3")));
        assertEquals(new BigDecimal("4.9"), engine.evaluate(new BigDecimal("10.2"), "-", new BigDecimal("5.3")));
        assertEquals(new BigDecimal("6.25"), engine.evaluate(new BigDecimal("2.5"), "*", new BigDecimal("2.5")));
        assertEquals(new BigDecimal("2.5"), engine.evaluate(new BigDecimal("5"), "/", new BigDecimal("2")));
    }

    @Test
    void shouldHandleRepeatingDecimalsWithoutRoundingError() {
        BigDecimal result = engine.evaluate(new BigDecimal("10"), "/", new BigDecimal("3"));
        assertEquals(new BigDecimal("3.3333333333"), result);
    }

    @Test
    void shouldThrowCalculationExceptionWhenDividingByZero() {
        CalculationException ex = assertThrows(
                CalculationException.class,
                () -> engine.evaluate(new BigDecimal("42"), "/", BigDecimal.ZERO)
        );
        assertEquals("Sıfıra bölme yapılamaz.", ex.getMessage());
    }

    @Test
    void shouldThrowCalculationExceptionForUnsupportedOperator() {
        assertThrows(
                CalculationException.class,
                () -> engine.evaluate(BigDecimal.ONE, "^", BigDecimal.TEN)
        );
    }

    @Test
    void shouldSupportCustomOperatorViaOpenClosedPrinciple() {
        MathOperator powerOperator = new MathOperator() {
            @Override
            public String symbol() {
                return "^";
            }

            @Override
            public BigDecimal apply(BigDecimal left, BigDecimal right) {
                return left.pow(right.intValueExact());
            }
        };

        CalculatorEngine customEngine = new CalculatorEngine(List.of(powerOperator));
        assertEquals(new BigDecimal("8"), customEngine.evaluate(new BigDecimal("2"), "^", new BigDecimal("3")));
    }
}
