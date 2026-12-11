package com.workspace.app.ui;

import com.workspace.app.adapter.DemoNotes;
import com.workspace.app.adapter.JsonCalculationHistoryRepository;
import com.workspace.app.adapter.JsonNoteRepository;
import com.workspace.app.adapter.JsonTaskRepository;
import com.workspace.app.adapter.NoteSecretManager;
import com.workspace.core.calculator.event.CalculationHistoryClearedEvent;
import com.workspace.core.calculator.event.CalculationPerformedEvent;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.common.event.Subscription;
import com.workspace.core.notes.event.NoteCreatedEvent;
import com.workspace.core.notes.event.NoteDeletedEvent;
import com.workspace.core.notes.event.NoteUpdatedEvent;
import com.workspace.core.notes.service.NoteService;
import com.workspace.core.tasks.event.TasksChangedEvent;
import com.workspace.core.tasks.port.TaskRepository;
import com.workspace.core.tasks.service.TaskService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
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
import java.util.ArrayList;
import java.util.List;

public class WorkspaceDesktopApp extends Application {

    private final List<Subscription> subscriptions = new ArrayList<>();
    private NotesController notesController;
    private TasksController tasksController;
    private CalculatorController calculatorController;
    private NoteSecretManager secretManager;
    private boolean disposed = false;

    @Override
    public void start(Stage primaryStage) throws IOException {
        Clock clock = Clock.systemDefaultZone();
        EventBus eventBus = new EventBus();

        // Gizli Not Kasası + Notlar Modülü Bağımlılıkları
        secretManager = new NoteSecretManager(NoteSecretManager.defaultStoragePath(), clock);
        Path notesStoragePath = JsonNoteRepository.defaultStoragePath();
        boolean isFirstRun = Files.notExists(notesStoragePath);
        JsonNoteRepository noteRepository = new JsonNoteRepository(notesStoragePath, clock, secretManager);
        if (isFirstRun) {
            DemoNotes.populateDemoSeed(noteRepository, clock);
        }
        NoteService noteService = new NoteService(noteRepository, eventBus, clock);
        noteService.purgeExpired();

        // Görevler Modülü Bağımlılıkları
        TaskRepository taskRepository = new JsonTaskRepository(JsonTaskRepository.defaultStoragePath(), clock);
        TaskService taskService = new TaskService(taskRepository, eventBus, clock);

        // Hesap Makinesi Modülü Bağımlılıkları (Kalıcı JSON geçmiş)
        CalculationHistoryRepository calculationRepository = new JsonCalculationHistoryRepository(
                JsonCalculationHistoryRepository.defaultStoragePath(),
                clock,
                JsonCalculationHistoryRepository.DEFAULT_MAX_ENTRIES
        );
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
                return new NotesController(noteService, eventBus, secretManager, noteRepository::syncSecrets);
            }
            return instantiateDefault(type);
        });
        Parent notesView = notesLoader.load();
        notesController = notesLoader.getController();

        FXMLLoader tasksLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/tasks-view.fxml"));
        tasksLoader.setControllerFactory(type -> {
            if (type == TasksController.class) {
                return new TasksController(taskService, eventBus, clock);
            }
            return instantiateDefault(type);
        });
        Parent tasksView = tasksLoader.load();
        tasksController = tasksLoader.getController();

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
            return instantiateDefault(type);
        });
        Parent calculatorView = calculatorLoader.load();
        calculatorController = calculatorLoader.getController();

        // ===== SOL KENAR ÇUBUĞU (Koyu Cam Panel) =====
        Label brandTitle = new Label("Personal Workspace");
        brandTitle.getStyleClass().add("sidebar-brand-title");

        VBox brandBox = new VBox(brandTitle);

        Label sectionLabel = new Label("ÇALIŞMA ALANI");
        sectionLabel.getStyleClass().add("sidebar-section-label");

        ToggleGroup navGroup = new ToggleGroup();

        Label notesNavBadge = new Label("0");
        notesNavBadge.getStyleClass().add("sidebar-badge");
        ToggleButton notesTabButton = createSidebarNavButton("Notlar", notesNavBadge, navGroup, true);

        Label tasksNavBadge = new Label("0");
        tasksNavBadge.getStyleClass().add("sidebar-badge");
        ToggleButton tasksTabButton = createSidebarNavButton("Görevler", tasksNavBadge, navGroup, false);

        Label calcNavBadge = new Label("0");
        calcNavBadge.getStyleClass().add("sidebar-badge");
        ToggleButton calculatorTabButton = createSidebarNavButton("Hesap Makinesi", calcNavBadge, navGroup, false);

        VBox sidebar = new VBox(brandBox, sectionLabel, notesTabButton, tasksTabButton, calculatorTabButton);
        sidebar.setPrefWidth(238);
        sidebar.setMinWidth(220);
        sidebar.getStyleClass().add("glass-sidebar");

        // ===== SAYFA BAŞLIĞI =====
        Label workspaceTitle = new Label("Notlar");
        workspaceTitle.getStyleClass().add("workspace-title");

        Label workspaceSubtitle = new Label("Günlük düşünceler, etiketli notlar ve hızlı fikirler");
        workspaceSubtitle.getStyleClass().add("workspace-subtitle");

        VBox titleGroup = new VBox(2, workspaceTitle, workspaceSubtitle);

        HBox pageHeaderBar = new HBox(12, titleGroup);
        pageHeaderBar.setAlignment(Pos.CENTER_LEFT);
        pageHeaderBar.getStyleClass().add("page-header-bar");

        // ===== ANA ÇALIŞMA KARTI =====
        StackPane workspaceContentCard = new StackPane(notesView);
        workspaceContentCard.getStyleClass().add("content-glass-surface");
        VBox.setVgrow(workspaceContentCard, Priority.ALWAYS);

        VBox mainColumn = new VBox(8, pageHeaderBar, workspaceContentCard);
        HBox.setHgrow(mainColumn, Priority.ALWAYS);

        HBox appShell = new HBox(14, sidebar, mainColumn);
        appShell.getStyleClass().add("app-shell-container");

        // ===== BUZLU CAM DERİNLİĞİ İÇİN ARKA PLAN BLUR KATMANI =====
        Pane ambientBackdrop = createAmbientBackdrop();
        StackPane root = new StackPane(ambientBackdrop, appShell);
        root.getStyleClass().add("root-pane");

        // Canlı metrik güncelleme yardımcısı
        Runnable refreshMetrics = () -> {
            notesNavBadge.setText(String.valueOf(noteService.listActive().size()));
            tasksNavBadge.setText(String.valueOf(taskService.countPending()));
            calcNavBadge.setText(String.valueOf(calculatorService.getRecentHistory(500).size()));
        };
        refreshMetrics.run();

        subscriptions.add(eventBus.subscribe(NoteCreatedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(NoteUpdatedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(NoteDeletedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(TasksChangedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(CalculationPerformedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(CalculationHistoryClearedEvent.class, e -> Platform.runLater(refreshMetrics)));

        // ===== SEKME VE AKSİYON BAĞLANTILARI =====
        notesTabButton.setOnAction(event -> {
            notesTabButton.setSelected(true);
            setActiveTabStyle(notesTabButton, tasksTabButton, calculatorTabButton);
            workspaceTitle.setText("Notlar");
            workspaceSubtitle.setText("Günlük düşünceler, etiketli notlar ve hızlı fikirler");
            workspaceContentCard.getChildren().setAll(notesView);
            notesView.requestFocus();
        });

        tasksTabButton.setOnAction(event -> {
            notesController.flushPendingAutosave();
            tasksTabButton.setSelected(true);
            setActiveTabStyle(tasksTabButton, notesTabButton, calculatorTabButton);
            workspaceTitle.setText("Görevler");
            workspaceSubtitle.setText("Öncelikli yapılacaklar, son tarihler ve hızlı takip");
            workspaceContentCard.getChildren().setAll(tasksView);
            tasksController.focusNewTaskInput();
        });

        calculatorTabButton.setOnAction(event -> {
            notesController.flushPendingAutosave();
            calculatorTabButton.setSelected(true);
            setActiveTabStyle(calculatorTabButton, notesTabButton, tasksTabButton);
            workspaceTitle.setText("Hesap Makinesi");
            workspaceSubtitle.setText("Hassas hesaplamalar ve tek tıkla nota aktarım");
            workspaceContentCard.getChildren().setAll(calculatorView);
            calculatorView.requestFocus();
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
                tasksTabButton.fire();
                event.consume();
                return;
            } else if (event.isControlDown() && event.getCode() == KeyCode.DIGIT3) {
                calculatorTabButton.fire();
                event.consume();
                return;
            } else if (event.isControlDown() && event.getCode() == KeyCode.K) {
                if (!notesTabButton.isSelected()) {
                    notesTabButton.fire();
                }
                notesController.focusSearchFromShell();
                event.consume();
                return;
            }

            if (!event.isConsumed()) {
                if (notesTabButton.isSelected()) {
                    notesController.handleKeyPressed(event);
                } else if (tasksTabButton.isSelected()) {
                    tasksController.handleKeyPressed(event);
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
                } else if (tasksTabButton.isSelected()) {
                    tasksView.requestFocus();
                } else if (calculatorTabButton.isSelected()) {
                    calculatorView.requestFocus();
                } else {
                    root.requestFocus();
                }
            }
        });

        primaryStage.setOnCloseRequest(event -> shutdownResources());
        primaryStage.setTitle("Personal Workspace — Frost Slate");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(960);
        primaryStage.setMinHeight(640);
        primaryStage.show();
    }

    @Override
    public void stop() {
        shutdownResources();
    }

    private void shutdownResources() {
        if (disposed) {
            return;
        }
        disposed = true;
        if (notesController != null) {
            notesController.dispose();
        }
        if (tasksController != null) {
            tasksController.dispose();
        }
        if (calculatorController != null) {
            calculatorController.dispose();
        }
        if (secretManager != null) {
            secretManager.lockAll();
        }
        for (Subscription subscription : subscriptions) {
            subscription.cancel();
        }
        subscriptions.clear();
    }

    private Object instantiateDefault(Class<?> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Controller oluşturulamadı: " + type.getName(), e);
        }
    }

    private void setActiveTabStyle(ToggleButton active, ToggleButton... inactive) {
        if (!active.getStyleClass().contains("active-tab")) {
            active.getStyleClass().add("active-tab");
        }
        for (ToggleButton button : inactive) {
            button.getStyleClass().remove("active-tab");
        }
    }

    private ToggleButton createSidebarNavButton(String title, Label badge, ToggleGroup group, boolean active) {
        Label textLabel = new Label(title);
        textLabel.getStyleClass().add("sidebar-nav-text");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox content = new HBox(8, textLabel, spacer, badge);
        content.setAlignment(Pos.CENTER_LEFT);

        ToggleButton btn = new ToggleButton();
        btn.setToggleGroup(group);
        btn.setGraphic(content);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setSelected(active);
        btn.getStyleClass().add("sidebar-nav-btn");
        if (active) {
            btn.getStyleClass().add("active-tab");
        }
        return btn;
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
