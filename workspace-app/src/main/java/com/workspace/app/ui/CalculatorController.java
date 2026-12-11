package com.workspace.app.ui;

import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.dto.CalculatorDisplayState;
import com.workspace.core.calculator.event.CalculationHistoryClearedEvent;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class CalculatorController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final String ERROR_EXPRESSION_CLASS = "display-expression-error";
    private static final int MAX_VISIBLE_HISTORY = 200;

    private final CalculatorService calculatorService;
    private final CalculatorSession session;
    private final EventBus eventBus;
    private final Consumer<String> onSendToNote;
    private final List<Subscription> subscriptions = new ArrayList<>();

    @FXML private Label expressionLabel;
    @FXML private Label displayLabel;
    @FXML private VBox historyOverlay;
    @FXML private ListView<String> historyListView;

    public CalculatorController(
            CalculatorService calculatorService,
            CalculatorSession session,
            EventBus eventBus,
            Consumer<String> onSendToNote
    ) {
        this.calculatorService = Objects.requireNonNull(calculatorService, "CalculatorService null olamaz.");
        this.session = Objects.requireNonNull(session, "CalculatorSession null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.onSendToNote = Objects.requireNonNull(onSendToNote, "onSendToNote callback null olamaz.");
    }

    @FXML
    public void initialize() {
        render(session.currentState());
        setHistoryVisible(false);

        List<CalculationResult> pastCalculations = calculatorService.getRecentHistory(MAX_VISIBLE_HISTORY);
        for (CalculationResult item : pastCalculations) {
            historyListView.getItems().add(formatHistoryRow(item));
        }

        subscriptions.add(eventBus.subscribe(CalculationPerformedEvent.class, event ->
                Platform.runLater(() -> {
                    historyListView.getItems().add(0, formatHistoryRow(event.result()));
                    if (historyListView.getItems().size() > MAX_VISIBLE_HISTORY) {
                        historyListView.getItems().remove(MAX_VISIBLE_HISTORY, historyListView.getItems().size());
                    }
                })
        ));

        subscriptions.add(eventBus.subscribe(CalculationHistoryClearedEvent.class, event ->
                Platform.runLater(() -> historyListView.getItems().clear())
        ));

        historyListView.setOnMouseClicked(event -> {
            String selected = historyListView.getSelectionModel().getSelectedItem();
            if (selected != null && selected.contains(" = ")) {
                String resultPart = selected.substring(selected.lastIndexOf(" = ") + 3).trim();
                BigDecimal parsed = parseFormattedText(resultPart);
                render(session.setValue(parsed, true));
                setHistoryVisible(false);
            }
        });
    }

    public void dispose() {
        for (Subscription subscription : subscriptions) {
            subscription.cancel();
        }
        subscriptions.clear();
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

        if (event.isControlDown() && !event.isAltDown() && event.getCode() == KeyCode.C) {
            copyDisplayToClipboard();
            event.consume();
            return;
        }

        if (event.isControlDown() && !event.isAltDown() && event.getCode() == KeyCode.V) {
            pasteFromClipboard();
            event.consume();
            return;
        }

        KeyCode code = event.getCode();
        if (code == KeyCode.ENTER) {
            onEqualsClick();
            event.consume();
        } else if (code == KeyCode.BACK_SPACE) {
            onClearClick();
            event.consume();
        } else if (code == KeyCode.F9) {
            onNegateClick();
            event.consume();
        }
    }

    /**
     * Klavye düzeninden (Türkçe Q Shift+7 -> '/', Shift+5 -> '%', Numpad vb.) bağımsız
     * karakter girişlerini KEY_TYPED üzerinden yakalar.
     */
    public void handleKeyTyped(KeyEvent event) {
        if (historyOverlay.isVisible() || event.isControlDown() && !event.isAltDown()) {
            return;
        }
        String ch = event.getCharacter();
        if (ch == null || ch.isEmpty()) {
            return;
        }
        if ("=".equals(ch)) {
            onEqualsClick();
            event.consume();
        } else if ("+".equals(ch)) {
            render(session.pressOperator("+"));
            event.consume();
        } else if ("-".equals(ch)) {
            render(session.pressOperator("-"));
            event.consume();
        } else if ("*".equals(ch) || "x".equalsIgnoreCase(ch) || "×".equals(ch)) {
            render(session.pressOperator("X"));
            event.consume();
        } else if ("/".equals(ch) || "÷".equals(ch)) {
            render(session.pressOperator("/"));
            event.consume();
        } else if ("%".equals(ch)) {
            onPercentClick();
            event.consume();
        } else if (",".equals(ch) || ".".equals(ch)) {
            render(session.pressDigit(","));
            event.consume();
        } else if (ch.length() == 1 && Character.isDigit(ch.charAt(0))) {
            render(session.pressDigit(ch));
            event.consume();
        }
    }

    @FXML
    private void onSendToNoteClick() {
        String result = displayLabel.getText();
        if (result == null || result.isBlank() || "Hata".equalsIgnoreCase(result)) {
            return;
        }

        String expr = expressionLabel.getText();
        boolean hasValidExpr = expr != null
                && !expr.isBlank()
                && !"Panoya kopyalandı".equals(expr)
                && !"Nota aktarıldı".equals(expr);

        String payload = hasValidExpr ? expr + " " + result : result;
        onSendToNote.accept(payload);
        setExpressionMessage("Nota aktarıldı", false);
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

    @FXML
    private void onDigitClick(ActionEvent event) {
        String digit = ((Button) event.getSource()).getText();
        render(session.pressDigit(digit));
    }

    @FXML
    private void onOperatorClick(ActionEvent event) {
        String selectedOperator = ((Button) event.getSource()).getText();
        String normalizedOperator = "÷".equals(selectedOperator) ? "/" : selectedOperator;
        render(session.pressOperator(normalizedOperator));
    }

    @FXML
    private void onEqualsClick() {
        render(session.pressEquals());
    }

    @FXML
    private void onPercentClick() {
        render(session.pressPercent());
    }

    @FXML
    private void onNegateClick() {
        render(session.negate());
    }

    @FXML
    private void onClearClick() {
        render(session.backspace());
    }

    @FXML
    private void onAllClearClick() {
        render(session.clearAll());
    }

    private void render(CalculatorDisplayState state) {
        displayLabel.setText(state.displayText());
        setExpressionMessage(state.expressionText(), state.error());
    }

    private void setExpressionMessage(String message, boolean isError) {
        String displayMessage = (!isError && message != null) ? message.replace(" / ", " ÷ ") : message;
        expressionLabel.setText(displayMessage);
        expressionLabel.getStyleClass().remove(ERROR_EXPRESSION_CLASS);
        if (isError) {
            expressionLabel.getStyleClass().add(ERROR_EXPRESSION_CLASS);
        }
        expressionLabel.setTooltip((displayMessage == null || displayMessage.isBlank()) ? null : new Tooltip(displayMessage));
    }

    private void setHistoryVisible(boolean visible) {
        historyOverlay.setVisible(visible);
        historyOverlay.setManaged(visible);
    }

    private void copyDisplayToClipboard() {
        ClipboardContent content = new ClipboardContent();
        content.putString(displayLabel.getText());
        Clipboard.getSystemClipboard().setContent(content);
        setExpressionMessage("Panoya kopyalandı", false);
    }

    private void pasteFromClipboard() {
        String clipText = Clipboard.getSystemClipboard().getString();
        if (clipText == null || clipText.isBlank()) {
            return;
        }
        try {
            BigDecimal pasted = parseFormattedText(clipText.trim());
            render(session.setValue(pasted, false));
        } catch (NumberFormatException ignored) {
            // Sayısal olmayan pano içeriğini yoksay
        }
    }

    private String formatHistoryRow(CalculationResult item) {
        String dateTime = item.timestamp().format(DATE_TIME_FORMATTER);
        String[] parts = item.formattedExpression().split(" ");
        String formattedExpr = item.formattedExpression();
        if (parts.length == 3) {
            String leftFormatted = session.formatNumber(new BigDecimal(parts[0]));
            String opFormatted = switch (parts[1]) {
                case "*" -> "X";
                case "/" -> "÷";
                default -> parts[1];
            };
            String rightFormatted = session.formatNumber(new BigDecimal(parts[2]));
            formattedExpr = leftFormatted + " " + opFormatted + " " + rightFormatted;
        }
        return dateTime + "  |  " + formattedExpr + " = " + session.formatNumber(item.result());
    }

    /**
     * Hem Türkçe (1.250,50 / 12,5 / 1.250) hem İngilizce (1,250.50 / 12.50 / 0.125)
     * sayı biçimlerini kayıpsız ayrıştırır.
     */
    static BigDecimal parseFormattedText(String rawText) {
        String text = rawText == null ? "" : rawText.trim().replace(" ", "");
        if (text.isEmpty()) {
            throw new NumberFormatException("Boş sayı metni");
        }

        int lastDot = text.lastIndexOf('.');
        int lastComma = text.lastIndexOf(',');
        String normalized;

        if (lastDot >= 0 && lastComma >= 0) {
            if (lastComma > lastDot) {
                // Türkçe: 1.250,50
                normalized = text.replace(".", "").replace(',', '.');
            } else {
                // İngilizce: 1,250.50
                normalized = text.replace(",", "");
            }
        } else if (lastComma >= 0) {
            long commaCount = text.chars().filter(c -> c == ',').count();
            if (commaCount > 1) {
                normalized = text.replace(",", "");
            } else {
                normalized = text.replace(',', '.');
            }
        } else if (lastDot >= 0) {
            long dotCount = text.chars().filter(c -> c == '.').count();
            if (dotCount > 1) {
                normalized = text.replace(".", "");
            } else {
                String intPart = text.substring(0, lastDot);
                String fracPart = text.substring(lastDot + 1);
                String unsignedInt = intPart.startsWith("-") || intPart.startsWith("+")
                        ? intPart.substring(1)
                        : intPart;
                boolean looksLikeTurkishThousands = !unsignedInt.isEmpty()
                        && !"0".equals(unsignedInt)
                        && unsignedInt.length() <= 3
                        && fracPart.length() == 3;
                normalized = looksLikeTurkishThousands ? text.replace(".", "") : text;
            }
        } else {
            normalized = text;
        }

        return new BigDecimal(normalized);
    }
}
