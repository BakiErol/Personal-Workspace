package com.workspace.core.calculator.service;

import com.workspace.core.calculator.dto.CalculationRequest;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.dto.CalculatorDisplayState;
import com.workspace.core.calculator.exception.CalculationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

public class CalculatorSession {

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");

    private final CalculatorService calculatorService;
    private final DecimalFormat displayFormatter;
    private final char decimalSeparator;

    private StringBuilder rawInput = new StringBuilder("0");
    private BigDecimal firstOperand = null;
    private String pendingOperator = null;
    private String lastOperator = null;
    private BigDecimal lastRightOperand = null;
    private boolean startNewInput = true;
    private String expressionText = "";
    private boolean error = false;

    public CalculatorSession(CalculatorService calculatorService) {
        this(calculatorService, TR_LOCALE);
    }

    public CalculatorSession(CalculatorService calculatorService, Locale locale) {
        this.calculatorService = Objects.requireNonNull(calculatorService, "CalculatorService null olamaz.");
        Objects.requireNonNull(locale, "Locale null olamaz.");

        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(locale);
        if (TR_LOCALE.equals(locale)) {
            symbols.setGroupingSeparator('.');
            symbols.setDecimalSeparator(',');
        }
        this.decimalSeparator = symbols.getDecimalSeparator();
        this.displayFormatter = new DecimalFormat("#,##0.##########", symbols);
    }

    public CalculatorDisplayState currentState() {
        if (error) {
            return new CalculatorDisplayState("Hata", expressionText, BigDecimal.ZERO, true);
        }
        String raw = rawInput.toString();
        BigDecimal value = parseRawInput();
        String display = formatCurrentRaw(raw, value);
        return new CalculatorDisplayState(display, expressionText, value, false);
    }

    public CalculatorDisplayState pressDigit(String digit) {
        Objects.requireNonNull(digit, "Rakam boş olamaz.");

        if (error) {
            expressionText = "";
            error = false;
        }

        boolean isDecimal = ",".equals(digit) || ".".equals(digit);
        if (!isDecimal && (digit.length() != 1 || !Character.isDigit(digit.charAt(0)))) {
            throw new IllegalArgumentException("Geçersiz giriş karakteri: " + digit);
        }

        if (startNewInput) {
            rawInput.setLength(0);
            rawInput.append(isDecimal ? "0." : digit);
            startNewInput = false;
        } else {
            if (isDecimal) {
                if (rawInput.indexOf(".") == -1) {
                    rawInput.append(".");
                }
            } else {
                if ("0".equals(rawInput.toString())) {
                    rawInput.setLength(0);
                } else if ("-0".equals(rawInput.toString())) {
                    rawInput.setLength(1);
                }
                if (rawInput.length() < 16) {
                    rawInput.append(digit);
                }
            }
        }
        return currentState();
    }

    public CalculatorDisplayState pressOperator(String operatorSymbol) {
        Objects.requireNonNull(operatorSymbol, "Operatör null olamaz.");
        String displayOp = "*".equals(operatorSymbol) ? "X" : operatorSymbol;

        if (error) {
            error = false;
        }

        BigDecimal currentValue = parseRawInput();

        if (firstOperand != null && pendingOperator != null && !startNewInput) {
            try {
                CalculationResult intermediate = calculatorService.calculate(
                        new CalculationRequest(firstOperand, toCoreOperator(pendingOperator), currentValue)
                );
                firstOperand = intermediate.result();
                setRawFromBigDecimal(firstOperand);
            } catch (CalculationException e) {
                return enterErrorState(e.getMessage());
            }
        } else {
            firstOperand = currentValue;
        }

        pendingOperator = displayOp;
        expressionText = formatNumber(firstOperand) + " " + pendingOperator;
        startNewInput = true;
        return currentState();
    }

    public CalculatorDisplayState pressEquals() {
        BigDecimal left;
        String operator;
        BigDecimal right;

        if (firstOperand != null && pendingOperator != null) {
            left = firstOperand;
            operator = pendingOperator;
            right = parseRawInput();
            lastOperator = operator;
            lastRightOperand = right;
        } else if (lastOperator != null && lastRightOperand != null) {
            left = parseRawInput();
            operator = lastOperator;
            right = lastRightOperand;
        } else {
            return currentState();
        }

        try {
            CalculationResult response = calculatorService.calculate(
                    new CalculationRequest(left, toCoreOperator(operator), right)
            );
            expressionText = formatNumber(left) + " " + operator + " " + formatNumber(right) + " =";
            setRawFromBigDecimal(response.result());
            firstOperand = null;
            pendingOperator = null;
            startNewInput = true;
            error = false;
            return currentState();
        } catch (CalculationException e) {
            return enterErrorState(e.getMessage());
        }
    }

    public CalculatorDisplayState pressPercent() {
        if (error) {
            return clearAll();
        }

        BigDecimal currentValue = parseRawInput();

        if (firstOperand != null && pendingOperator != null) {
            BigDecimal percentValue;
            if ("+".equals(pendingOperator) || "-".equals(pendingOperator)) {
                percentValue = firstOperand
                        .multiply(currentValue)
                        .divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP)
                        .stripTrailingZeros();
            } else {
                percentValue = currentValue
                        .divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP)
                        .stripTrailingZeros();
            }
            setRawFromBigDecimal(percentValue);
            expressionText = formatNumber(firstOperand) + " " + pendingOperator + " " + formatNumber(percentValue);
            startNewInput = false;
            return currentState();
        }

        CalculationResult response = calculatorService.calculate(
                new CalculationRequest(currentValue, "/", BigDecimal.valueOf(100))
        );
        expressionText = formatNumber(currentValue) + " % =";
        setRawFromBigDecimal(response.result());
        startNewInput = true;
        return currentState();
    }

    public CalculatorDisplayState negate() {
        if (error) {
            return currentState();
        }
        BigDecimal current = parseRawInput();
        if (current.compareTo(BigDecimal.ZERO) == 0) {
            return currentState();
        }
        setRawFromBigDecimal(current.negate());
        return currentState();
    }

    public CalculatorDisplayState backspace() {
        if (error) {
            return clearAll();
        }
        if (startNewInput) {
            rawInput = new StringBuilder("0");
            return currentState();
        }

        if (rawInput.length() > 1) {
            rawInput.deleteCharAt(rawInput.length() - 1);
            if ("-".equals(rawInput.toString())) {
                rawInput = new StringBuilder("0");
                startNewInput = true;
            }
        } else {
            rawInput = new StringBuilder("0");
            startNewInput = true;
        }
        return currentState();
    }

    public CalculatorDisplayState clearAll() {
        rawInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        lastOperator = null;
        lastRightOperand = null;
        startNewInput = true;
        expressionText = "";
        error = false;
        return currentState();
    }

    public CalculatorDisplayState setValue(BigDecimal value, boolean startNewAfterSet) {
        Objects.requireNonNull(value, "Değer null olamaz.");
        setRawFromBigDecimal(value);
        startNewInput = startNewAfterSet;
        error = false;
        return currentState();
    }

    public String formatNumber(BigDecimal number) {
        BigDecimal clean = number.stripTrailingZeros();
        if (clean.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return displayFormatter.format(clean);
    }

    private String formatCurrentRaw(String raw, BigDecimal value) {
        int dotIndex = raw.indexOf('.');
        if (!startNewInput && dotIndex >= 0) {
            String intPartRaw = raw.substring(0, dotIndex);
            String fracPartRaw = raw.substring(dotIndex + 1);
            boolean negativeZero = intPartRaw.startsWith("-") && new BigDecimal(intPartRaw).compareTo(BigDecimal.ZERO) == 0;
            String formattedInt = negativeZero
                    ? "-0"
                    : formatNumber(new BigDecimal(intPartRaw.isEmpty() ? "0" : intPartRaw));
            return formattedInt + decimalSeparator + fracPartRaw;
        }
        return formatNumber(value);
    }

    private String toCoreOperator(String uiOperator) {
        return switch (uiOperator) {
            case "X", "x", "×" -> "*";
            case "÷" -> "/";
            default -> uiOperator;
        };
    }

    private BigDecimal parseRawInput() {
        String normalized = rawInput.toString();
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.isEmpty() || "-".equals(normalized)) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(normalized);
    }

    private void setRawFromBigDecimal(BigDecimal number) {
        rawInput = new StringBuilder(number.stripTrailingZeros().toPlainString());
    }

    private CalculatorDisplayState enterErrorState(String message) {
        rawInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        lastOperator = null;
        lastRightOperand = null;
        startNewInput = true;
        expressionText = message;
        error = true;
        return currentState();
    }
}
