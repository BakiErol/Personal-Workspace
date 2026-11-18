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
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

public class CalculatorController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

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

    private StringBuilder currentInput = new StringBuilder("0");
    private BigDecimal firstOperand = null;
    private String pendingOperator = null;
    private boolean startNewInput = true;

    public CalculatorController(CalculatorService calculatorService, EventBus eventBus) {
        this.calculatorService = Objects.requireNonNull(calculatorService, "CalculatorService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
    }

    @FXML
    public void initialize() {
        expressionLabel.setText("");
        displayLabel.setText("0");

        // Açılışta geçmiş katmanını gizle ve altındaki butonların tıklanmasını engellemesini önle
        setHistoryVisible(false);

        historyListView.setStyle(
                "-fx-control-inner-background: #1a1a1a; " +
                        "-fx-background-color: #1a1a1a; " +
                        "-fx-border-color: #2e2e2e; " +
                        "-fx-font-size: 13px;"
        );

        // Varsa kayıtlı geçmişi yükle
        List<CalculationResult> pastCalculations = calculatorService.getRecentHistory(50);
        for (CalculationResult item : pastCalculations) {
            historyListView.getItems().add(formatHistoryRow(item));
        }

        // Yeni işlem yapıldıkça EventBus üzerinden listeye canlı ekle
        eventBus.subscribe(CalculationPerformedEvent.class, event ->
                historyListView.getItems().add(0, formatHistoryRow(event.result()))
        );

        // Geçmişten bir satır seçildiğinde sonucu ekrana aktar ve geçmiş sayfasını kapat
        historyListView.setOnMouseClicked(event -> {
            String selected = historyListView.getSelectionModel().getSelectedItem();
            if (selected != null && selected.contains(" = ")) {
                String resultPart = selected.substring(selected.lastIndexOf(" = ") + 3).trim();
                currentInput = new StringBuilder(resultPart);
                displayLabel.setText(resultPart);
                startNewInput = true;
                setHistoryVisible(false);
            }
        });
    }

    @FXML
    private void onOpenHistoryClick() {
        setHistoryVisible(true);
    }

    @FXML
    private void onCloseHistoryClick() {
        setHistoryVisible(false);
    }

    private void setHistoryVisible(boolean visible) {
        historyOverlay.setVisible(visible);
        historyOverlay.setManaged(visible);
    }

    @FXML
    private void onDigitClick(ActionEvent event) {
        String digit = ((Button) event.getSource()).getText();

        if (startNewInput) {
            currentInput.setLength(0);
            if (",".equals(digit)) {
                currentInput.append("0,");
            } else {
                currentInput.append(digit);
            }
            startNewInput = false;
        } else {
            if (",".equals(digit)) {
                if (currentInput.indexOf(",") == -1) {
                    currentInput.append(",");
                }
            } else {
                if ("0".equals(currentInput.toString())) {
                    currentInput.setLength(0);
                }
                currentInput.append(digit);
            }
        }

        displayLabel.setText(currentInput.toString());
    }

    @FXML
    private void onOperatorClick(ActionEvent event) {
        String selectedOperator = ((Button) event.getSource()).getText();
        BigDecimal currentValue = parseDisplay();

        if (firstOperand != null && pendingOperator != null && !startNewInput) {
            try {
                CalculationResult intermediate = executeCoreCalculation(firstOperand, pendingOperator, currentValue);
                firstOperand = intermediate.result();
                String formatted = formatForDisplay(firstOperand);
                currentInput = new StringBuilder(formatted);
                displayLabel.setText(formatted);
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
        if (firstOperand == null || pendingOperator == null) {
            return;
        }

        BigDecimal secondOperand = parseDisplay();
        try {
            CalculationResult response = executeCoreCalculation(firstOperand, pendingOperator, secondOperand);

            expressionLabel.setText(
                    formatForDisplay(firstOperand) + " " + pendingOperator + " " + formatForDisplay(secondOperand) + " ="
            );
            String formattedResult = formatForDisplay(response.result());
            displayLabel.setText(formattedResult);

            currentInput = new StringBuilder(formattedResult);
            firstOperand = null;
            pendingOperator = null;
            startNewInput = true;
        } catch (ArithmeticException e) {
            showError(e.getMessage());
        }
    }

    @FXML
    private void onPercentClick() {
        BigDecimal currentValue = parseDisplay();
        CalculationResult response = calculatorService.calculate(
                new CalculationRequest(currentValue, "/", BigDecimal.valueOf(100))
        );
        String formatted = formatForDisplay(response.result());
        currentInput = new StringBuilder(formatted);
        displayLabel.setText(formatted);
        startNewInput = true;
    }

    @FXML
    private void onClearClick() {
        if (startNewInput) {
            currentInput = new StringBuilder("0");
            displayLabel.setText("0");
            return;
        }

        if (currentInput.length() > 1) {
            currentInput.deleteCharAt(currentInput.length() - 1);
        } else {
            currentInput = new StringBuilder("0");
            startNewInput = true;
        }
        displayLabel.setText(currentInput.toString());
    }

    @FXML
    private void onAllClearClick() {
        currentInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        startNewInput = true;
        displayLabel.setText("0");
        expressionLabel.setText("");
    }

    private CalculationResult executeCoreCalculation(BigDecimal left, String uiOperator, BigDecimal right) {
        String coreOperator = "X".equals(uiOperator) ? "*" : uiOperator;
        return calculatorService.calculate(new CalculationRequest(left, coreOperator, right));
    }

    private String formatHistoryRow(CalculationResult item) {
        String dateTime = item.timestamp().format(DATE_TIME_FORMATTER);
        String expr = item.formattedExpression().replace('*', 'X').replace('.', ',');
        String cleanResult = formatForDisplay(item.result());
        return dateTime + "  |  " + expr + " = " + cleanResult;
    }

    private BigDecimal parseDisplay() {
        String normalized = currentInput.toString().replace(',', '.');
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return new BigDecimal(normalized);
    }

    private String formatForDisplay(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private void showError(String message) {
        displayLabel.setText("Hata");
        expressionLabel.setText(message);
        currentInput = new StringBuilder("0");
        firstOperand = null;
        pendingOperator = null;
        startNewInput = true;
    }
}