package com.workspace.app.ui;

import com.workspace.app.layout.WidgetDefinition;
import com.workspace.app.layout.WidgetSpan;
import com.workspace.app.layout.WorkspaceLayoutStore;
import com.workspace.core.calculator.dto.CalculationResult;
import com.workspace.core.calculator.event.CalculationHistoryClearedEvent;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.service.NoteService;
import com.workspace.core.tasks.dto.TaskItemView;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.service.TaskService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public class DashboardController {

    private static final int GRID_COLUMNS = 3;

    private final WorkspaceLayoutStore layoutStore;
    private final NoteService noteService;
    private final TaskService taskService;
    private final CalculatorService calculatorService;
    private final EventBus eventBus;
    private final Consumer<String> onNavigateModule;
    private final Consumer<UUID> onOpenNote;
    private final Consumer<String> onToast;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private boolean updatingProfileCombo = false;

    @FXML private ComboBox<String> profileComboBox;
    @FXML private ToggleButton customizeToggleBtn;
    @FXML private FlowPane widgetTogglesBar;
    @FXML private GridPane bentoGrid;

    public DashboardController(
            WorkspaceLayoutStore layoutStore,
            NoteService noteService,
            TaskService taskService,
            CalculatorService calculatorService,
            EventBus eventBus,
            Consumer<String> onNavigateModule,
            Consumer<UUID> onOpenNote,
            Consumer<String> onToast
    ) {
        this.layoutStore = Objects.requireNonNull(layoutStore, "WorkspaceLayoutStore null olamaz.");
        this.noteService = Objects.requireNonNull(noteService, "NoteService null olamaz.");
        this.taskService = Objects.requireNonNull(taskService, "TaskService null olamaz.");
        this.calculatorService = Objects.requireNonNull(calculatorService, "CalculatorService null olamaz.");
        this.eventBus = Objects.requireNonNull(eventBus, "EventBus null olamaz.");
        this.onNavigateModule = Objects.requireNonNull(onNavigateModule, "onNavigateModule null olamaz.");
        this.onOpenNote = Objects.requireNonNull(onOpenNote, "onOpenNote null olamaz.");
        this.onToast = onToast != null ? onToast : msg -> {
        };
    }

    @FXML
    public void initialize() {
        setupGridColumns();
        setupProfileSelector();
        subscribeEvents();
        rebuildCustomizeBar();
        rebuildBentoGrid();
    }

    public void dispose() {
        for (Subscription subscription : subscriptions) {
            subscription.cancel();
        }
        subscriptions.clear();
    }

    public void refresh() {
        rebuildBentoGrid();
    }

    @FXML
    private void onToggleCustomize() {
        boolean visible = customizeToggleBtn.isSelected();
        widgetTogglesBar.setVisible(visible);
        widgetTogglesBar.setManaged(visible);
    }

    private void setupGridColumns() {
        bentoGrid.getColumnConstraints().clear();
        for (int i = 0; i < GRID_COLUMNS; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(100.0 / GRID_COLUMNS);
            col.setHgrow(Priority.ALWAYS);
            bentoGrid.getColumnConstraints().add(col);
        }
    }

    private void setupProfileSelector() {
        updatingProfileCombo = true;
        try {
            profileComboBox.getItems().setAll(layoutStore.workspaceNames());
            profileComboBox.getSelectionModel().select(layoutStore.activeWorkspace());
        } finally {
            updatingProfileCombo = false;
        }

        profileComboBox.setOnAction(e -> {
            if (updatingProfileCombo) {
                return;
            }
            String selected = profileComboBox.getValue();
            if (selected != null) {
                layoutStore.selectWorkspace(selected);
                rebuildCustomizeBar();
                rebuildBentoGrid();
                onToast.accept("Profil değiştirildi: " + selected);
            }
        });
    }

    private void subscribeEvents() {
        Runnable refreshUi = () -> Platform.runLater(this::rebuildBentoGrid);
        subscriptions.add(eventBus.subscribe(NoteCreatedEvent.class, e -> refreshUi.run()));
        subscriptions.add(eventBus.subscribe(NoteUpdatedEvent.class, e -> refreshUi.run()));
        subscriptions.add(eventBus.subscribe(NoteDeletedEvent.class, e -> refreshUi.run()));
        subscriptions.add(eventBus.subscribe(TasksChangedEvent.class, e -> refreshUi.run()));
        subscriptions.add(eventBus.subscribe(CalculationPerformedEvent.class, e -> refreshUi.run()));
        subscriptions.add(eventBus.subscribe(CalculationHistoryClearedEvent.class, e -> refreshUi.run()));
    }

    private void rebuildCustomizeBar() {
        widgetTogglesBar.getChildren().clear();
        String activeProfile = layoutStore.activeWorkspace();
        Set<String> enabled = new LinkedHashSet<>(layoutStore.widgetsFor(activeProfile));

        for (WidgetDefinition def : WidgetDefinition.all().values()) {
            CheckBox check = new CheckBox(def.title());
            check.getStyleClass().add("bento-widget-toggle");
            check.setSelected(enabled.contains(def.id()));
            check.setOnAction(e -> {
                List<String> next = new ArrayList<>(layoutStore.widgetsFor(activeProfile));
                if (check.isSelected()) {
                    if (!next.contains(def.id())) {
                        next.add(def.id());
                    }
                } else {
                    next.remove(def.id());
                }
                layoutStore.setWidgets(activeProfile, next);
                rebuildBentoGrid();
                onToast.accept("Panel düzeni kaydedildi");
            });
            widgetTogglesBar.getChildren().add(check);
        }
    }

    private void rebuildBentoGrid() {
        bentoGrid.getChildren().clear();
        String activeProfile = layoutStore.activeWorkspace();
        List<String> widgetIds = layoutStore.widgetsFor(activeProfile);

        List<WidgetDefinition> defs = new ArrayList<>();
        for (String id : widgetIds) {
            WidgetDefinition.findById(id).ifPresent(defs::add);
        }

        int col = 0;
        int row = 0;
        for (int i = 0; i < defs.size(); i++) {
            WidgetDefinition def = defs.get(i);
            WidgetSpan span = def.defaultSpan();
            int colSpan = Math.min(span.columnSpan(), GRID_COLUMNS);
            int rowSpan = Math.max(1, span.rowSpan());

            if (col + colSpan > GRID_COLUMNS) {
                col = 0;
                row++;
            }

            // Satırdaki son kartın sağında boş sütun kalıyorsa (sonraki kart sığmıyorsa veya son elemansa) genişlet
            boolean isLast = (i == defs.size() - 1);
            int nextSpan = isLast ? GRID_COLUMNS + 1 : Math.min(defs.get(i + 1).defaultSpan().columnSpan(), GRID_COLUMNS);
            if (col + colSpan < GRID_COLUMNS && col + colSpan + nextSpan > GRID_COLUMNS) {
                colSpan = GRID_COLUMNS - col;
            }

            VBox card = buildWidgetCard(def);
            GridPane.setColumnSpan(card, colSpan);
            GridPane.setRowSpan(card, rowSpan);
            GridPane.setHgrow(card, Priority.ALWAYS);
            bentoGrid.add(card, col, row);

            col += colSpan;
            if (col >= GRID_COLUMNS) {
                col = 0;
                row += rowSpan;
            }
        }
    }

    private VBox buildWidgetCard(WidgetDefinition def) {
        if (def.isPlaceholder()) {
            return buildPlaceholderWidget(def);
        }
        return switch (def.id()) {
            case "OVERVIEW" -> buildOverviewWidget();
            case "QUICK_NOTES" -> buildQuickNotesWidget();
            case "TASKS" -> buildTasksWidget();
            case "CALCULATOR" -> buildCalculatorWidget();
            default -> buildPlaceholderWidget(def);
        };
    }

    private VBox buildOverviewWidget() {
        VBox card = createWidgetShell("Genel Bakış", "Canlı Özet", null);

        List<NoteView> activeNotes = noteService.listActive();
        long pinnedNotes = activeNotes.stream().filter(NoteView::pinned).count();
        long pendingTasks = taskService.countPending();
        int calcCount = calculatorService.getRecentHistory(500).size();

        HBox metricsRow = new HBox(10,
                createKpiTile("Aktif Not", String.valueOf(activeNotes.size()), pinnedNotes + " sabit"),
                createKpiTile("Bekleyen Görev", String.valueOf(pendingTasks), "Görevler modülü"),
                createKpiTile("Hesap Kaydı", String.valueOf(calcCount), "Kalıcı geçmiş")
        );

        Button goNotes = new Button("Notlara Git");
        goNotes.getStyleClass().add("btn-primary-pill");
        goNotes.setOnAction(e -> onNavigateModule.accept("notes"));

        Button goTasks = new Button("Görevlere Git");
        goTasks.getStyleClass().add("btn-history");
        goTasks.setOnAction(e -> onNavigateModule.accept("tasks"));

        Button goCalc = new Button("Hesap Makinesi");
        goCalc.getStyleClass().add("btn-history");
        goCalc.setOnAction(e -> onNavigateModule.accept("calculator"));

        HBox actions = new HBox(8, goNotes, goTasks, goCalc);
        card.getChildren().addAll(metricsRow, actions);
        return card;
    }

    private VBox buildQuickNotesWidget() {
        VBox card = createWidgetShell("Hızlı Notlar", "Son Notlar", () -> onNavigateModule.accept("notes"));
        List<NoteView> notes = noteService.listActive().stream().limit(4).toList();
        if (notes.isEmpty()) {
            Label empty = new Label("Henüz aktif not yok.");
            empty.getStyleClass().add("empty-state-label");
            card.getChildren().add(empty);
            return card;
        }
        for (NoteView note : notes) {
            String title = note.title().isBlank() ? "Başlıksız Not" : note.title();
            String prefix = note.secret() ? "🔒 " : (note.pinned() ? "★ " : "• ");
            Button itemBtn = new Button(prefix + title);
            itemBtn.getStyleClass().add("bento-list-item-btn");
            itemBtn.setMaxWidth(Double.MAX_VALUE);
            itemBtn.setAlignment(Pos.CENTER_LEFT);
            itemBtn.setTextOverrun(OverrunStyle.ELLIPSIS);
            itemBtn.setOnAction(e -> onOpenNote.accept(note.id()));
            card.getChildren().add(itemBtn);
        }
        return card;
    }

    private VBox buildTasksWidget() {
        VBox card = createWidgetShell("Görevler", "Yapılacaklar", () -> onNavigateModule.accept("tasks"));

        TextField quickAdd = new TextField();
        quickAdd.setPromptText("Hızlı görev ekle + Enter...");
        quickAdd.getStyleClass().add("notes-search-field");
        quickAdd.setOnAction(e -> {
            String text = quickAdd.getText();
            if (text != null && !text.isBlank()) {
                taskService.addTask(text);
                quickAdd.clear();
            }
        });
        card.getChildren().add(quickAdd);

        List<TaskItemView> pending = taskService.listTasks().stream()
                .filter(t -> !t.completed())
                .limit(4)
                .toList();
        if (pending.isEmpty()) {
            Label empty = new Label("Tüm görevler tamamlandı.");
            empty.getStyleClass().add("empty-state-label");
            card.getChildren().add(empty);
        } else {
            for (TaskItemView task : pending) {
                CheckBox cb = new CheckBox(task.text());
                cb.getStyleClass().add("bento-task-check");
                cb.setOnAction(e -> taskService.toggleTask(task.id()));
                card.getChildren().add(cb);
            }
        }
        return card;
    }

    private VBox buildCalculatorWidget() {
        VBox card = createWidgetShell("Hesap Makinesi", "Son İşlemler", () -> onNavigateModule.accept("calculator"));
        List<CalculationResult> recent = calculatorService.getRecentHistory(4);
        if (recent.isEmpty()) {
            Label empty = new Label("Henüz hesap geçmişi yok.");
            empty.getStyleClass().add("empty-state-label");
            card.getChildren().add(empty);
            return card;
        }
        for (CalculationResult item : recent) {
            String line = item.formattedExpression().replace(" / ", " ÷ ").replace(" * ", " × ")
                    + " = " + item.result().stripTrailingZeros().toPlainString();
            Label lbl = new Label(line);
            lbl.getStyleClass().add("bento-calc-row");
            lbl.setTextOverrun(OverrunStyle.ELLIPSIS);
            card.getChildren().add(lbl);
        }
        return card;
    }

    private VBox buildPlaceholderWidget(WidgetDefinition def) {
        VBox card = createWidgetShell(def.title(), def.placeholderMessage(), null);
        Label note = new Label("Bu modül Bento yerleşiminde hazır bekliyor.");
        note.getStyleClass().add("empty-state-label");
        note.setWrapText(true);
        card.getChildren().add(note);
        return card;
    }

    private VBox createWidgetShell(String title, String badgeText, Runnable onOpenAction) {
        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("bento-card-title");
        titleLbl.setMinWidth(Region.USE_PREF_SIZE);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(8, titleLbl, spacer);
        header.setAlignment(Pos.CENTER_LEFT);

        if (onOpenAction == null && badgeText != null && !badgeText.isBlank()) {
            Label badge = new Label(badgeText);
            badge.getStyleClass().add("bento-card-badge");
            badge.setMinWidth(Region.USE_PREF_SIZE);
            header.getChildren().add(badge);
        }

        if (onOpenAction != null) {
            Button openBtn = new Button("Aç →");
            openBtn.getStyleClass().add("bento-open-btn");
            openBtn.setMinWidth(Region.USE_PREF_SIZE);
            openBtn.setOnAction(e -> onOpenAction.run());
            header.getChildren().add(openBtn);
        }

        VBox card = new VBox(10, header);
        card.getStyleClass().add("bento-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private VBox createKpiTile(String label, String value, String sub) {
        Label valueLbl = new Label(value);
        valueLbl.getStyleClass().add("bento-kpi-value");

        Label titleLbl = new Label(label);
        titleLbl.getStyleClass().add("bento-kpi-label");

        Label subLbl = new Label(sub);
        subLbl.getStyleClass().add("bento-kpi-sub");

        VBox tile = new VBox(2, valueLbl, titleLbl, subLbl);
        tile.getStyleClass().add("bento-kpi-tile");
        HBox.setHgrow(tile, Priority.ALWAYS);
        return tile;
    }
}
