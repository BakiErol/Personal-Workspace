package com.workspace.app.ui;

import com.workspace.app.adapter.DemoNotes;
import com.workspace.app.adapter.InMemoryCalculationRepository;
import com.workspace.app.adapter.JsonNoteRepository;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.dto.NoteView;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.port.NoteRepository;
import com.workspace.core.notes.service.NoteService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

public class WorkspaceDesktopApp extends Application {

    private static final int STORAGE_QUOTA_TARGET = 100;

    @Override
    public void start(Stage primaryStage) throws IOException {
        Clock clock = Clock.systemDefaultZone();
        EventBus eventBus = new EventBus();

        // Notlar Modülü Bağımlılıkları (JSON kalıcı depolama + ilk kurulum demo verisi + çöp temizliği)
        Path notesStoragePath = JsonNoteRepository.defaultStoragePath();
        boolean isFirstRun = Files.notExists(notesStoragePath);
        NoteRepository noteRepository = new JsonNoteRepository(notesStoragePath);
        if (isFirstRun) {
            DemoNotes.populateDemoSeed(noteRepository, clock);
        }
        NoteService noteService = new NoteService(noteRepository, eventBus, clock);
        noteService.purgeExpired();

        // Hesap Makinesi Modülü Bağımlılıkları
        CalculationHistoryRepository calculationRepository = new InMemoryCalculationRepository();
        CalculatorService calculatorService = CalculatorService.createDefault(
                calculationRepository,
                eventBus,
                clock
        );
        CalculatorSession calculatorSession = new CalculatorSession(calculatorService);

        // FXML Yükleyicileri
        FXMLLoader notesLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/notes-view.fxml"));
        notesLoader.setControllerFactory(type -> {
            if (type == NotesController.class) {
                return new NotesController(noteService, eventBus);
            }
            try {
                return type.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                throw new RuntimeException("Controller oluşturulamadı: " + type.getName(), e);
            }
        });
        Parent notesView = notesLoader.load();
        NotesController notesController = notesLoader.getController();

        FXMLLoader calculatorLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/calculator-view.fxml"));
        calculatorLoader.setControllerFactory(type -> {
            if (type == CalculatorController.class) {
                return new CalculatorController(
                        calculatorService,
                        calculatorSession,
                        eventBus,
                        notesController::appendCalculation
                );
            }
            try {
                return type.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                throw new RuntimeException("Controller oluşturulamadı: " + type.getName(), e);
            }
        });
        Parent calculatorView = calculatorLoader.load();
        CalculatorController calculatorController = calculatorLoader.getController();

        // ===== SOL KENAR ÇUBUĞU (Koyu Cam Panel) =====
        Label brandTitle = new Label("Personal Workspace");
        brandTitle.getStyleClass().add("sidebar-brand-title");

        Label brandSubtitle = new Label("Life OS • Frost Slate");
        brandSubtitle.getStyleClass().add("sidebar-brand-subtitle");

        VBox brandBox = new VBox(2, brandTitle, brandSubtitle);

        Label sectionLabel = new Label("ÇALIŞMA ALANI");
        sectionLabel.getStyleClass().add("sidebar-section-label");

        Label notesNavBadge = new Label("0");
        notesNavBadge.getStyleClass().add("sidebar-badge");
        ToggleButton notesTabButton = createSidebarNavButton("Notlar", notesNavBadge, true);

        Label calcNavBadge = new Label("0");
        calcNavBadge.getStyleClass().add("sidebar-badge");
        ToggleButton calculatorTabButton = createSidebarNavButton("Hesap Makinesi", calcNavBadge, false);

        Region sidebarSpacer = new Region();
        VBox.setVgrow(sidebarSpacer, Priority.ALWAYS);

        Label quotaTitle = new Label("Not Kapasitesi");
        quotaTitle.getStyleClass().add("sidebar-quota-title");
        ProgressBar quotaProgress = new ProgressBar(0.0);
        quotaProgress.setMaxWidth(Double.MAX_VALUE);
        quotaProgress.getStyleClass().add("sidebar-quota-progress");
        Label quotaMeta = new Label("0 aktif / 0 toplam");
        quotaMeta.getStyleClass().add("sidebar-quota-meta");

        VBox quotaBox = new VBox(quotaTitle, quotaProgress, quotaMeta);
        quotaBox.getStyleClass().add("sidebar-quota-box");

        VBox sidebar = new VBox(brandBox, sectionLabel, notesTabButton, calculatorTabButton, sidebarSpacer, quotaBox);
        sidebar.setPrefWidth(238);
        sidebar.setMinWidth(220);
        sidebar.getStyleClass().add("glass-sidebar");

        // ===== ÜST YÜZEN ARAÇ ÇUBUĞU =====
        Region searchIcon = new Region();
        searchIcon.getStyleClass().addAll("icon-shape", "icon-search");

        TextField globalSearchField = new TextField();
        globalSearchField.setPromptText("Notlarda ara veya #etiket yaz...");
        globalSearchField.getStyleClass().add("floating-search-input");
        HBox.setHgrow(globalSearchField, Priority.ALWAYS);

        Label shortcutBadge = new Label("Ctrl+K");
        shortcutBadge.getStyleClass().add("shortcut-badge");

        HBox searchCapsule = new HBox(10, searchIcon, globalSearchField, shortcutBadge);
        searchCapsule.setAlignment(Pos.CENTER_LEFT);
        searchCapsule.setPrefWidth(380);
        searchCapsule.setMaxWidth(460);
        searchCapsule.getStyleClass().add("floating-search-capsule");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        Button quickNewNoteIconBtn = new Button("+");
        quickNewNoteIconBtn.getStyleClass().add("top-icon-btn");

        Button quickCalcIconBtn = new Button("=");
        quickCalcIconBtn.getStyleClass().add("top-icon-btn");

        HBox topBar = new HBox(12, searchCapsule, topSpacer, quickNewNoteIconBtn, quickCalcIconBtn);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("workspace-top-bar");

        // ===== SAYFA BAŞLIĞI VE BİRİNCİL AKSİYON =====
        Label workspaceTitle = new Label("Notlar");
        workspaceTitle.getStyleClass().add("workspace-title");

        Label workspaceSubtitle = new Label("Günlük düşünceler, etiketli notlar ve hızlı fikirler");
        workspaceSubtitle.getStyleClass().add("workspace-subtitle");

        VBox titleGroup = new VBox(2, workspaceTitle, workspaceSubtitle);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Button primaryActionBtn = new Button("+ Yeni Not");
        primaryActionBtn.getStyleClass().add("btn-obsidian-pill");

        HBox pageHeaderBar = new HBox(12, titleGroup, headerSpacer, primaryActionBtn);
        pageHeaderBar.setAlignment(Pos.CENTER_LEFT);
        pageHeaderBar.getStyleClass().add("page-header-bar");

        // ===== ANA ÇALIŞMA KARTI =====
        StackPane workspaceContentCard = new StackPane(notesView);
        workspaceContentCard.getStyleClass().add("content-glass-surface");
        VBox.setVgrow(workspaceContentCard, Priority.ALWAYS);

        // ===== 4 SÜTUNLU KOMPAKT ÖZET / KPI KARTLARI =====
        Label activeKpiValue = new Label("0");
        Label pinnedKpiValue = new Label("0");
        Label archiveTrashKpiValue = new Label("0");
        Label calcKpiValue = new Label("0");

        GridPane kpiGrid = new GridPane();
        kpiGrid.setHgap(12);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(25.0);
            col.setHgrow(Priority.ALWAYS);
            kpiGrid.getColumnConstraints().add(col);
        }

        kpiGrid.add(createKpiCard("N", "kpi-badge-sky", "Aktif", activeKpiValue, "Aktif notlar"), 0, 0);
        kpiGrid.add(createKpiCard("S", "kpi-badge-amber", "Sabit", pinnedKpiValue, "Sabitlenen notlar"), 1, 0);
        kpiGrid.add(createKpiCard("A", "kpi-badge-coral", "Saklı", archiveTrashKpiValue, "Arşiv ve çöp kutusu"), 2, 0);
        kpiGrid.add(createKpiCard("=", "kpi-badge-emerald", "Geçmiş", calcKpiValue, "Kaydedilen hesaplamalar"), 3, 0);

        VBox mainColumn = new VBox(14, topBar, pageHeaderBar, workspaceContentCard, kpiGrid);
        HBox.setHgrow(mainColumn, Priority.ALWAYS);

        HBox appShell = new HBox(18, sidebar, mainColumn);
        appShell.getStyleClass().add("app-shell-container");

        // ===== BUZLU CAM DERİNLİĞİ İÇİN ARKA PLAN BLUR KATMANI =====
        Pane ambientBackdrop = createAmbientBackdrop();
        StackPane root = new StackPane(ambientBackdrop, appShell);
        root.getStyleClass().add("root-pane");

        // Canlı metrik güncelleme yardımcısı
        Runnable refreshMetrics = () -> {
            List<NoteView> activeNotes = noteService.listActive();
            int activeCount = activeNotes.size();
            long pinnedCount = activeNotes.stream().filter(NoteView::pinned).count();
            int archivedCount = noteService.listArchived().size();
            int trashedCount = noteService.listTrashed().size();
            int totalNotes = activeCount + archivedCount + trashedCount;
            int calcCount = calculatorService.getRecentHistory(500).size();

            notesNavBadge.setText(String.valueOf(activeCount));
            calcNavBadge.setText(String.valueOf(calcCount));

            activeKpiValue.setText(String.valueOf(activeCount));
            pinnedKpiValue.setText(String.valueOf(pinnedCount));
            archiveTrashKpiValue.setText(String.valueOf(archivedCount + trashedCount));
            calcKpiValue.setText(String.valueOf(calcCount));

            double ratio = Math.min(1.0, (double) totalNotes / STORAGE_QUOTA_TARGET);
            quotaProgress.setProgress(ratio);
            quotaMeta.setText(activeCount + " aktif / " + totalNotes + " toplam not");
        };
        refreshMetrics.run();

        eventBus.subscribe(NoteCreatedEvent.class, e -> Platform.runLater(refreshMetrics));
        eventBus.subscribe(NoteUpdatedEvent.class, e -> Platform.runLater(refreshMetrics));
        eventBus.subscribe(NoteDeletedEvent.class, e -> Platform.runLater(refreshMetrics));
        eventBus.subscribe(CalculationPerformedEvent.class, e -> Platform.runLater(refreshMetrics));

        // ===== SEKME VE AKSİYON BAĞLANTILARI =====
        notesTabButton.setOnAction(event -> {
            notesTabButton.setSelected(true);
            calculatorTabButton.setSelected(false);
            notesTabButton.getStyleClass().add("active-tab");
            calculatorTabButton.getStyleClass().remove("active-tab");
            workspaceTitle.setText("Notlar");
            workspaceSubtitle.setText("Günlük düşünceler, etiketli notlar ve hızlı fikirler");
            primaryActionBtn.setText("+ Yeni Not");
            workspaceContentCard.getChildren().setAll(notesView);
            notesView.requestFocus();
        });

        calculatorTabButton.setOnAction(event -> {
            calculatorTabButton.setSelected(true);
            notesTabButton.setSelected(false);
            calculatorTabButton.getStyleClass().add("active-tab");
            notesTabButton.getStyleClass().remove("active-tab");
            workspaceTitle.setText("Hesap Makinesi");
            workspaceSubtitle.setText("Hassas hesaplamalar ve tek tıkla nota aktarım");
            primaryActionBtn.setText("Sonucu Nota Aktar");
            workspaceContentCard.getChildren().setAll(calculatorView);
            calculatorView.requestFocus();
        });

        primaryActionBtn.setOnAction(event -> {
            if (notesTabButton.isSelected()) {
                notesController.createNewNoteFromShell();
            } else {
                calculatorController.sendResultToNoteFromShell();
            }
        });

        quickNewNoteIconBtn.setOnAction(event -> {
            if (!notesTabButton.isSelected()) {
                notesTabButton.fire();
            }
            notesController.createNewNoteFromShell();
        });

        quickCalcIconBtn.setOnAction(event -> calculatorTabButton.fire());

        globalSearchField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!notesTabButton.isSelected() && newVal != null && !newVal.isBlank()) {
                notesTabButton.fire();
            }
            notesController.applySearchFromShell(newVal);
        });

        Scene scene = new Scene(root, 1180, 780);
        URL cssResource = getClass().getResource("/com/workspace/app/ui/frost-slate.css");
        if (cssResource != null) {
            scene.getStylesheets().add(cssResource.toExternalForm());
        }

        // Global Kısayollar & Aktif Modüle Delegasyon
        scene.setOnKeyPressed(event -> {
            if (event.isControlDown() && event.getCode() == KeyCode.DIGIT1) {
                notesTabButton.fire();
                event.consume();
                return;
            } else if (event.isControlDown() && event.getCode() == KeyCode.DIGIT2) {
                calculatorTabButton.fire();
                event.consume();
                return;
            } else if (event.isControlDown() && event.getCode() == KeyCode.K) {
                globalSearchField.requestFocus();
                globalSearchField.selectAll();
                event.consume();
                return;
            }

            if (!event.isConsumed()) {
                if (notesTabButton.isSelected()) {
                    notesController.handleKeyPressed(event);
                } else if (calculatorTabButton.isSelected()) {
                    calculatorController.handleKeyPressed(event);
                }
            }
        });

        // Boşluğa tıklayınca odağı aktif görünüme yönlendir
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            Node target = event.getTarget() instanceof Node ? (Node) event.getTarget() : null;
            if (target != null && !isFocusableControl(target)) {
                if (notesTabButton.isSelected()) {
                    notesView.requestFocus();
                } else if (calculatorTabButton.isSelected()) {
                    calculatorView.requestFocus();
                } else {
                    root.requestFocus();
                }
            }
        });

        primaryStage.setTitle("Personal Workspace — Frost Slate");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(960);
        primaryStage.setMinHeight(640);
        primaryStage.show();
    }

    private ToggleButton createSidebarNavButton(String title, Label badge, boolean active) {
        Label textLabel = new Label(title);
        textLabel.getStyleClass().add("sidebar-nav-text");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox content = new HBox(8, textLabel, spacer, badge);
        content.setAlignment(Pos.CENTER_LEFT);

        ToggleButton btn = new ToggleButton();
        btn.setGraphic(content);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setSelected(active);
        btn.getStyleClass().add("sidebar-nav-btn");
        if (active) {
            btn.getStyleClass().add("active-tab");
        }
        return btn;
    }

    private VBox createKpiCard(
            String iconGlyph,
            String badgeStyleClass,
            String statusText,
            Label valueLabel,
            String descriptionText
    ) {
        Label iconBadge = new Label(iconGlyph);
        iconBadge.getStyleClass().addAll("kpi-icon-badge", badgeStyleClass);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label statusPill = new Label(statusText);
        statusPill.getStyleClass().add("kpi-status-pill");

        HBox topRow = new HBox(8, iconBadge, spacer, statusPill);
        topRow.setAlignment(Pos.CENTER_LEFT);

        valueLabel.getStyleClass().add("kpi-value");

        Label descLabel = new Label(descriptionText);
        descLabel.getStyleClass().add("kpi-label");

        VBox card = new VBox(topRow, valueLabel, descLabel);
        card.getStyleClass().add("kpi-card");
        return card;
    }

    private Pane createAmbientBackdrop() {
        Region orbPrimary = new Region();
        orbPrimary.setPrefSize(420, 420);
        orbPrimary.setLayoutX(120);
        orbPrimary.setLayoutY(60);
        orbPrimary.getStyleClass().add("ambient-orb-primary");
        orbPrimary.setEffect(new GaussianBlur(95));

        Region orbSecondary = new Region();
        orbSecondary.setPrefSize(360, 360);
        orbSecondary.setLayoutX(680);
        orbSecondary.setLayoutY(320);
        orbSecondary.getStyleClass().add("ambient-orb-secondary");
        orbSecondary.setEffect(new GaussianBlur(105));

        Pane backdrop = new Pane(orbPrimary, orbSecondary);
        backdrop.getStyleClass().add("ambient-backdrop");
        backdrop.setMouseTransparent(true);
        return backdrop;
    }

    private boolean isFocusableControl(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof TextInputControl
                    || current instanceof ButtonBase
                    || current instanceof ComboBoxBase) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }
}
