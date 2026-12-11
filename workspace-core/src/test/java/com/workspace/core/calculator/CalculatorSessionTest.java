package com.workspace.core.calculator;

import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.dto.CalculatorDisplayState;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorSessionTest {

    private CalculatorService service;
    private CalculatorSession session;

    @BeforeEach
    void setUp() {
        CalculationHistoryRepository repo = new CalculationHistoryRepository() {
            private final List<CalculationResult> items = new ArrayList<>();

            @Override
            public void save(CalculationResult result) {
                items.add(result);
            }

            @Override
            public List<CalculationResult> findRecent(int limit) {
                int from = Math.max(0, items.size() - limit);
                List<CalculationResult> copy = new ArrayList<>(items.subList(from, items.size()));
                Collections.reverse(copy);
                return copy;
            }

            @Override
            public void clear() {
                items.clear();
            }
        };

        service = new CalculatorService(CalculatorEngine.withDefaultOperators(), repo, new EventBus());
        session = new CalculatorSession(service);
    }

    @Test
    void shouldFormatGroupingAndDecimalsProperly() {
        session.pressDigit("1");
        session.pressDigit("2");
        session.pressDigit("5");
        session.pressDigit("0");
        session.pressDigit(",");
        CalculatorDisplayState trailingComma = session.pressDigit("5");

        assertEquals("1.250,5", trailingComma.displayText());
        assertEquals(new BigDecimal("1250.5"), trailingComma.currentValue());
    }

    @Test
    void shouldPreserveTrailingZerosWhileTypingDecimals() {
        session.pressDigit("1");
        assertEquals("1,", session.pressDigit(",").displayText());
        assertEquals("1,0", session.pressDigit("0").displayText());
        assertEquals("1,00", session.pressDigit("0").displayText());
        assertEquals("1,005", session.pressDigit("5").displayText());

        session.clearAll();
        session.pressDigit("0");
        assertEquals("0,", session.pressDigit(",").displayText());
        assertEquals("0,0", session.pressDigit("0").displayText());
    }

    @Test
    void shouldRespectCustomLocaleSeparators() {
        CalculatorSession usSession = new CalculatorSession(service, Locale.US);
        usSession.pressDigit("1");
        usSession.pressDigit("2");
        usSession.pressDigit("5");
        usSession.pressDigit("0");
        usSession.pressDigit(".");
        CalculatorDisplayState state = usSession.pressDigit("5");

        assertEquals("1,250.5", state.displayText());
    }

    @Test
    void shouldSupportChainedOperationsAndRepeatedEquals() {
        session.pressDigit("5");
        session.pressOperator("+");
        session.pressDigit("3");
        CalculatorDisplayState chained = session.pressOperator("X");
        assertEquals("8", chained.displayText());

        session.pressDigit("2");
        CalculatorDisplayState firstEquals = session.pressEquals();
        assertEquals("16", firstEquals.displayText());
        assertEquals("8 X 2 =", firstEquals.expressionText());

        CalculatorDisplayState repeatedEquals = session.pressEquals();
        assertEquals("32", repeatedEquals.displayText());
        assertEquals("16 X 2 =", repeatedEquals.expressionText());
    }

    @Test
    void shouldComputeContextSensitivePercentageInAddition() {
        session.pressDigit("2");
        session.pressDigit("0");
        session.pressDigit("0");
        session.pressOperator("+");
        session.pressDigit("1");
        session.pressDigit("0");

        CalculatorDisplayState percentState = session.pressPercent();
        assertEquals("20", percentState.displayText());
        assertEquals("200 + 20", percentState.expressionText());
        assertTrue(service.getRecentHistory(10).isEmpty());

        CalculatorDisplayState finalState = session.pressEquals();
        assertEquals("220", finalState.displayText());
        assertEquals(1, service.getRecentHistory(10).size());
    }

    @Test
    void shouldHandleNegateBackspaceAndErrorRecovery() {
        session.pressDigit("4");
        session.pressDigit("2");
        assertEquals("-42", session.negate().displayText());
        assertEquals("-4", session.backspace().displayText());

        session.pressOperator("/");
        session.pressDigit("0");
        CalculatorDisplayState errorState = session.pressEquals();

        assertTrue(errorState.error());
        assertEquals("Hata", errorState.displayText());
        assertEquals("Sıfıra bölme yapılamaz.", errorState.expressionText());

        CalculatorDisplayState recovered = session.pressDigit("7");
        assertFalse(recovered.error());
        assertEquals("7", recovered.displayText());
    }

    @ParameterizedTest
    @CsvSource({
            "5, +, *, 2, 10",
            "9, -, /, 3, 3",
            "4, X, -, 1, 3"
    })
    void shouldReplacePendingOperatorWhenPressedConsecutively(
            String first, String op1, String op2, String second, String expected
    ) {
        session.pressDigit(first);
        session.pressOperator(op1);
        CalculatorDisplayState replaced = session.pressOperator(op2);

        assertEquals(first + " " + ("*".equals(op2) ? "X" : op2), replaced.expressionText());

        session.pressDigit(second);
        assertEquals(expected, session.pressEquals().displayText());
    }

    @Test
    void shouldEnterErrorStateOnMidChainDivisionByZero() {
        session.pressDigit("1");
        session.pressDigit("0");
        session.pressOperator("/");
        session.pressDigit("0");

        CalculatorDisplayState midChainError = session.pressOperator("+");
        assertTrue(midChainError.error());
        assertEquals("Hata", midChainError.displayText());
        assertEquals("Sıfıra bölme yapılamaz.", midChainError.expressionText());
    }

    @Test
    void shouldEnforceSixteenDigitLimitAndLeadingComma() {
        CalculatorDisplayState commaStart = session.pressDigit(",");
        assertEquals("0,", commaStart.displayText());

        session.clearAll();
        for (int i = 0; i < 20; i++) {
            session.pressDigit("9");
        }
        assertEquals(new BigDecimal("9999999999999999"), session.currentState().currentValue());
    }

    @Test
    void shouldHandleEqualsAndPercentWithoutPendingOperator() {
        assertEquals("0", session.pressEquals().displayText());

        session.pressDigit("5");
        session.pressDigit("0");
        CalculatorDisplayState percentOnly = session.pressPercent();

        assertEquals("0,5", percentOnly.displayText());
        assertEquals("50 % =", percentOnly.expressionText());
    }
}
