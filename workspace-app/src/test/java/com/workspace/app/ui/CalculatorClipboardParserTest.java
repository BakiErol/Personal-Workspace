package com.workspace.app.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorClipboardParserTest {

    @ParameterizedTest
    @CsvSource({
            "'1.250,50', 1250.50",
            "'1.250', 1250",
            "'1.250.000', 1250000",
            "'12,5', 12.5",
            "'12.50', 12.50",
            "'1,250.50', 1250.50",
            "'0.125', 0.125",
            "'3.14159', 3.14159",
            "'-42,75', -42.75"
    })
    void shouldParseTurkishAndEnglishNumbersAccurately(String input, String expected) {
        assertEquals(0, new BigDecimal(expected).compareTo(CalculatorController.parseFormattedText(input)));
    }
}
