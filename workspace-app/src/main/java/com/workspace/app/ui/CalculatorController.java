package com.workspace.app.ui;

import com.workspace.core.calculator.dto.CalculationRequest;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.common.event.EventBus;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class CalculatorController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final DecimalFormat DISPLAY_FORMATTER;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.of("tr", "TR"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DISPLAY_FORMATTER = new DecimalFormat("#,##0.##########", symbols);
    }

    private final CalculatorService calculatorService;
    private final EventBus eventBus;

    @FXML
    private Label expressionLabel;

    @FXML
    private Label displayLabel;

    @FXML
    private VBox historyOverlay;

    @FXML
    private ListView<String> historyListView;

    private StringBuilder rawInput = new StringBuilder("0");
    private BigDecimal firstOperand = null;
    private String pendingOperator = null;
    private String lastOperator = null;
    private BigDecimal lastRightOperand = null;
    private boolean startNewInput = true;

    public CalculatorController(CalculatorService calculatorService, EventBus eventBus) {
        this.calculatorService = Objects.requireNonNull(calculatorService, "CalculatorService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
    }

    @FXML
    public void initialize() {
        expressionLabel.setText("");
        displayLabel.setText("0");
        setHistoryVisible(false);

        List<CalculationResult> pastCalculations = calculatorService.getRecentHistory(50);
        for (CalculationResult item : pastCalculations) {
            historyListView.getItems().add(formatHistoryRow(item));
        }

        eventBus.subscribe(CalculationPerformedEvent.class, event ->
                historyListView.getItems().add(0, formatHistoryRow(event.result()))
        );

        historyListView.setOnMouseClicked(event -> {
            String selected = historyListView.getSelectionModel().getSelectedItem();
            if (selected != null && selected.contains(" = ")) {
                String resultPart = selected.substring(selected.lastIndexOf(" = ") + 3).trim();
                BigDecimal parsed = parseFormattedText(resultPart);
                setRawFromBigDecimal(parsed);
                updateDisplayFromRaw();
                startNewInput = true;
                setHistoryVisible(false);
            }
        });
    }

    public void handleKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            if (historyOverlay.isVisible()) {
                setHistoryVisible(false);
            } else {
                onAllClearClick();
            }
            event.consume();
            return;
        }

        if (historyOverlay.isVisible()) {
            return;
        }

        if (event.isControlDown() && event.getCode() == KeyCode.C) {
            copyDisplayToClipboard();
            event.consume();
            return;
        }

        if (event.isControlDown() && event.getCode() == KeyCode.V) {
            pasteFromClipboard();
            event.consume();
            return;
        }

        KeyCode code = event.getCode();
        String text = event.getText();

        if (code == KeyCode.ENTER || "=".equals(text)) {
            onEqualsClick();
            event.consume();
        } else if (code == KeyCode.BACK_SPACE) {
            onClearClick();
            event.consume();
        } else if (code == KeyCode.F9) {
            onNegateClick();
            event.consume();
        } else if ("+".equals(text) || code == KeyCode.ADD) {
            processOperator("+");
            event.consume();
        } else if ("-".equals(text) || code == KeyCode.SUBTRACT) {
            processOperator("-");
            event.consume();
        } else if ("*".equals(text) || "x".equalsIgnoreCase(text) || code == KeyCode.MULTIPLY) {
            processOperator("X");
            event.consume();
        } else if ("/".equals(text) || code == KeyCode.DIVIDE) {
            processOperator("/");
            event.consume();
        } else if ("%".equals(text)) {
            onPercentClick();
            event.consume();
        } else if (",".equals(text) || ".".equals(text) || code == KeyCode.DECIMAL) {
            processDigit(",");
            event.consume();
        } else if (text != null && text.length() == 1 && Character.isDigit(text.charAt(0))) {
            processDigit(text);
            event.consume();
        }
    }

    @FXML
    private void onOpenHistoryClick() {
        setHistoryVisible(true);
    }

    @FXML
    private void onCloseHistoryClick() {
        setHistoryVisible(false);
    }

    @FXML
    private void onClearHistoryClick() {
        calculatorService.clearHistory();
        historyListView.getItems().clear();
    }

    private void setHistoryVisible(boolean visible) {
        historyOverlay.setVisible(visible);
        historyOverlay.setManaged(visible);
    }

    @FXML
    private void onDigitClick(ActionEvent event) {
        String digit = ((Button) event.getSource()).getText();
        processDigit(digit);
    }

    private void processDigit(String digit) {
        if (startNewInput) {
            rawInput.setLength(0);
            if (",".equals(digit)) {
                rawInput.append("0.");
            } else {
                rawInput.append(digit);
            }
            startNewInput = false;
        } else {
            if (",".equals(digit)) {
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
        updateDisplayFromRaw();
    }

    @FXML
    private void onOperatorClick(ActionEvent event) {
        String selectedOperator = ((Button) event.getSource()).getText();
        processOperator(selectedOperator);
    }

    private void processOperator(String selectedOperator) {
        BigDecimal currentValue = parseRawInput();

        if (firstOperand != null && pendingOperator != null && !startNewInput) {
            try {
                CalculationResult intermediate = executeCoreCalculation(firstOperand, pendingOperator, currentValue);
                firstOperand = intermediate.result();
                setRawFromBigDecimal(firstOperand);
                updateDisplayFromRaw();
            } catch (ArithmeticException e) {
                showError(e.getMessage());
                return;
            }
        } else {
            firstOperand = currentValue;
        }

        pendingOperator = selectedOperator;
        expressionLabel.setText(formatForDisplay(firstOperand) + " " + pendingOperator);
        startNewInput = true;
    }

    @FXML
    private void onEqualsClick() {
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
            return;
        }

        try {
            CalculationResult response = executeCoreCalculation(left, operator, right);

            expressionLabel.setText(
                    formatForDisplay(left) + " " + operator + " " + formatForDisplay(right) + " ="
            );
            setRawFromBigDecimal(response.result());
            updateDisplayFromRaw();

            firstOperand = null;
            pendingOperator = null;
            startNewInput = true;
        } catch (ArithmeticException e) {
            showError(e.getMessage());
        }
    }

    @FXML
    private void onPercentClick() {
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
            updateDisplayFromRaw();
            expressionLabel.setText(formatForDisplay(firstOperand) + " " + pendingOperator + " " + formatForDisplay(percentValue));
            startNewInput = false;
        } else {
            CalculationResult response = calculatorService.calculate(
                    new CalculationRequest(currentValue, "/", BigDecimal.valueOf(100))
            );
            expressionLabel.setText(formatForDisplay(currentValue) + " % =");
            setRawFromBigDecimal(response.result());
            updateDisplayFromRaw();
            startNewInput = true;
        }
    }

    @FXML
    private void onNegateClick() {
        BigDecimal current = parseRawInput();
        if (current.compareTo(BigDecimal.ZERO) == 0) {
            return;
        }
        setRawFromBigDecimal(current.negate());
        updateDisplayFromRaw();
    }

    @FXML
    private void onClearClick() {
        if (startNewInput) {
            rawInput = new StringBuilder("0");
            displayLabel.setText("0");
            return;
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
        updateDisplayFromRaw();
    }

    @FXML
    private void onAllClearClick() {
        rawInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        lastOperator = null;
        lastRightOperand = null;
        startNewInput = true;
        displayLabel.setText("0");
        expressionLabel.setText("");
    }

    private void copyDisplayToClipboard() {
        ClipboardContent content = new ClipboardContent();
        content.putString(displayLabel.getText());
        Clipboard.getSystemClipboard().setContent(content);
        expressionLabel.setText("Panoya kopyalandı");
    }

    private void pasteFromClipboard() {
        String clipText = Clipboard.getSystemClipboard().getString();
        if (clipText == null || clipText.isBlank()) {
            return;
        }
        try {
            BigDecimal pasted = parseFormattedText(clipText.trim());
            setRawFromBigDecimal(pasted);
            updateDisplayFromRaw();
            startNewInput = false;
        } catch (NumberFormatException ignored) {
            // Sayısal olmayan pano içeriğini yoksay
        }
    }

    private CalculationResult executeCoreCalculation(BigDecimal left, String uiOperator, BigDecimal right) {
        String coreOperator = "X".equals(uiOperator) ? "*" : uiOperator;
        return calculatorService.calculate(new CalculationRequest(left, coreOperator, right));
    }

    private String formatHistoryRow(CalculationResult item) {
        String dateTime = item.timestamp().format(DATE_TIME_FORMATTER);
        String[] parts = item.formattedExpression().split(" ");
        String formattedExpr = item.formattedExpression();
        if (parts.length == 3) {
            String leftFormatted = formatForDisplay(new BigDecimal(parts[0]));
            String opFormatted = "*".equals(parts[1]) ? "X" : parts[1];
            String rightFormatted = formatForDisplay(new BigDecimal(parts[2]));
            formattedExpr = leftFormatted + " " + opFormatted + " " + rightFormatted;
        }
        return dateTime + "  |  " + formattedExpr + " = " + formatForDisplay(item.result());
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

    private BigDecimal parseFormattedText(String text) {
        String cleaned = text.replace(".", "").replace(',', '.');
        return new BigDecimal(cleaned);
    }

    private void setRawFromBigDecimal(BigDecimal number) {
        rawInput = new StringBuilder(number.stripTrailingZeros().toPlainString());
    }

    private void updateDisplayFromRaw() {
        String raw = rawInput.toString();
        boolean endsWithDecimal = raw.endsWith(".");
        BigDecimal value = parseRawInput();
        String formatted = formatForDisplay(value);
        displayLabel.setText(endsWithDecimal ? formatted + "," : formatted);
    }

    private String formatForDisplay(BigDecimal number) {
        BigDecimal clean = number.stripTrailingZeros();
        if (clean.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return DISPLAY_FORMATTER.format(clean);
    }

    private void showError(String message) {
        displayLabel.setText("Hata");
        expressionLabel.setText(message);
        rawInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        lastOperator = null;
        lastRightOperand = null;
        startNewInput = true;
    }
}