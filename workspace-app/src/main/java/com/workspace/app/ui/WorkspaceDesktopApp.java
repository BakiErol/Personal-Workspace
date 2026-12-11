package com.workspace.app.ui;

import com.workspace.app.adapter.DemoNotes;
import com.workspace.app.adapter.JsonCalculationHistoryRepository;
import com.workspace.app.adapter.JsonNoteRepository;
import com.workspace.app.adapter.JsonTaskRepository;
import com.workspace.app.adapter.NoteSecretManager;
import com.workspace.app.adapter.WindowStateRepository;
import com.workspace.app.adapter.WorkspaceLayoutRepository;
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
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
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
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class WorkspaceDesktopApp extends Application {

    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<WorkspaceModule> modules = new ArrayList<>();
    private final Map<String, ToggleButton> navButtonsByModuleId = new LinkedHashMap<>();
    private final Map<String, Label> badgesByModuleId = new LinkedHashMap<>();

    private Stage stage;
    private WindowStateRepository windowStateRepository;
    private NoteSecretManager secretManager;
    private WorkspaceModule activeModule;
    private Label workspaceTitle;
    private Label workspaceSubtitle;
    private StackPane workspaceContentCard;
    private Label toastLabel;
    private final PauseTransition toastTimer = new PauseTransition(Duration.seconds(2.4));
    private boolean disposed = false;

    @Override
    public void start(Stage primaryStage) throws IOException {
        this.stage = primaryStage;
        Clock clock = Clock.systemDefaultZone();
        EventBus eventBus = new EventBus();

        // Depolama & Durum Adaptörleri
        windowStateRepository = new WindowStateRepository(WindowStateRepository.defaultStoragePath(), clock);
        WorkspaceLayoutRepository layoutRepository = new WorkspaceLayoutRepository(
                WorkspaceLayoutRepository.defaultStoragePath(),
                clock
        );
        layoutRepository.load();

        // Gizli Not Kasası + Notlar Modülü
        secretManager = new NoteSecretManager(NoteSecretManager.defaultStoragePath(), clock);
        Path notesStoragePath = JsonNoteRepository.defaultStoragePath();
        boolean isFirstRun = Files.notExists(notesStoragePath);
        JsonNoteRepository noteRepository = new JsonNoteRepository(notesStoragePath, clock, secretManager);
        if (isFirstRun) {
            DemoNotes.populateDemoSeed(noteRepository, clock);
        }
        NoteService noteService = new NoteService(noteRepository, eventBus, clock);
        noteService.purgeExpired();

        // Görevler Modülü
        TaskRepository taskRepository = new JsonTaskRepository(JsonTaskRepository.defaultStoragePath(), clock);
        TaskService taskService = new TaskService(taskRepository, eventBus, clock);

        // Hesap Makinesi Modülü (Kalıcı JSON geçmiş)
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
        notesLoader.setControllerFactory(type -> type == NotesController.class
                ? new NotesController(noteService, eventBus, secretManager, noteRepository::syncSecrets, this::showToast)
                : instantiateDefault(type));
        Parent notesView = notesLoader.load();
        NotesController notesController = notesLoader.getController();

        FXMLLoader tasksLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/tasks-view.fxml"));
        tasksLoader.setControllerFactory(type -> type == TasksController.class
                ? new TasksController(taskService, eventBus, clock)
                : instantiateDefault(type));
        Parent tasksView = tasksLoader.load();
        TasksController tasksController = tasksLoader.getController();

        FXMLLoader calculatorLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/calculator-view.fxml"));
        calculatorLoader.setControllerFactory(type -> type == CalculatorController.class
                ? new CalculatorController(calculatorService, calculatorSession, eventBus, notesController::appendCalculation)
                : instantiateDefault(type));
        Parent calculatorView = calculatorLoader.load();
        CalculatorController calculatorController = calculatorLoader.getController();

        FXMLLoader dashboardLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/dashboard-view.fxml"));
        dashboardLoader.setControllerFactory(type -> type == DashboardController.class
                ? new DashboardController(
                layoutRepository,
                noteService,
                taskService,
                calculatorService,
                eventBus,
                this::activateModuleById,
                noteId -> {
                    activateModuleById("notes");
                    notesController.selectNoteById(noteId);
                },
                this::showToast
        )
                : instantiateDefault(type));
        Parent dashboardView = dashboardLoader.load();
        DashboardController dashboardController = dashboardLoader.getController();

        // ===== MODÜL KAYDI (WorkspaceModule — ADR 003) =====
        modules.add(new SimpleWorkspaceModule(
                "dashboard",
                "Genel Bakış",
                "Bento çalışma alanı, canlı özet ve hızlı erişim",
                dashboardView,
                KeyCode.DIGIT1,
                false,
                () -> 0,
                dashboardController::refresh,
                () -> {
                },
                event -> {
                },
                event -> {
                },
                dashboardController::dispose
        ));
        modules.add(new SimpleWorkspaceModule(
                "notes",
                "Notlar",
                "Günlük düşünceler, etiketli notlar ve şifreli kasa",
                notesView,
                KeyCode.DIGIT2,
                true,
                () -> noteService.listActive().size(),
                notesView::requestFocus,
                notesController::flushPendingAutosave,
                notesController::handleKeyPressed,
                event -> {
                },
                notesController::dispose
        ));
        modules.add(new SimpleWorkspaceModule(
                "tasks",
                "Görevler",
                "Öncelikli yapılacaklar, son tarihler ve hızlı takip",
                tasksView,
                KeyCode.DIGIT3,
                true,
                () -> (int) taskService.countPending(),
                tasksController::focusNewTaskInput,
                () -> {
                },
                tasksController::handleKeyPressed,
                event -> {
                },
                tasksController::dispose
        ));
        modules.add(new SimpleWorkspaceModule(
                "calculator",
                "Hesap Makinesi",
                "Hassas hesaplamalar ve tek tıkla nota aktarım",
                calculatorView,
                KeyCode.DIGIT4,
                true,
                () -> calculatorService.getRecentHistory(500).size(),
                calculatorView::requestFocus,
                () -> {
                },
                calculatorController::handleKeyPressed,
                calculatorController::handleKeyTyped,
                calculatorController::dispose
        ));

        // ===== SOL KENAR ÇUBUĞU (Koyu Cam Panel) =====
        Label brandTitle = new Label("Personal Workspace");
        brandTitle.getStyleClass().add("sidebar-brand-title");
        VBox brandBox = new VBox(brandTitle);

        Label sectionLabel = new Label("ÇALIŞMA ALANI");
        sectionLabel.getStyleClass().add("sidebar-section-label");

        VBox sidebar = new VBox(brandBox, sectionLabel);
        sidebar.setPrefWidth(238);
        sidebar.setMinWidth(220);
        sidebar.getStyleClass().add("glass-sidebar");

        ToggleGroup navGroup = new ToggleGroup();
        for (WorkspaceModule module : modules) {
            Label badge = new Label("0");
            badge.getStyleClass().add("sidebar-badge");
            badge.setVisible(module.showBadge());
            badge.setManaged(module.showBadge());
            badgesByModuleId.put(module.id(), badge);

            ToggleButton navBtn = createSidebarNavButton(module.title(), badge, navGroup);
            navBtn.setOnAction(e -> activateModule(module));
            navButtonsByModuleId.put(module.id(), navBtn);
            sidebar.getChildren().add(navBtn);
        }

        // ===== SAYFA BAŞLIĞI =====
        workspaceTitle = new Label();
        workspaceTitle.getStyleClass().add("workspace-title");

        workspaceSubtitle = new Label();
        workspaceSubtitle.getStyleClass().add("workspace-subtitle");

        VBox titleGroup = new VBox(2, workspaceTitle, workspaceSubtitle);
        HBox pageHeaderBar = new HBox(12, titleGroup);
        pageHeaderBar.setAlignment(Pos.CENTER_LEFT);
        pageHeaderBar.getStyleClass().add("page-header-bar");

        // ===== ANA ÇALIŞMA KARTI =====
        workspaceContentCard = new StackPane();
        workspaceContentCard.getStyleClass().add("content-glass-surface");
        VBox.setVgrow(workspaceContentCard, Priority.ALWAYS);

        VBox mainColumn = new VBox(8, pageHeaderBar, workspaceContentCard);
        HBox.setHgrow(mainColumn, Priority.ALWAYS);

        HBox appShell = new HBox(14, sidebar, mainColumn);
        appShell.getStyleClass().add("app-shell-container");

        // ===== HAFİF TOAST BİLDİRİM KATMANI =====
        toastLabel = new Label();
        toastLabel.getStyleClass().add("toast-pill");
        toastLabel.setVisible(false);
        toastLabel.setManaged(false);
        toastLabel.setMouseTransparent(true);
        StackPane.setAlignment(toastLabel, Pos.BOTTOM_RIGHT);
        toastTimer.setOnFinished(e -> hideToast());

        // ===== BUZLU CAM DERİNLİĞİ İÇİN ARKA PLAN BLUR KATMANI =====
        Pane ambientBackdrop = createAmbientBackdrop();
        StackPane root = new StackPane(ambientBackdrop, appShell, toastLabel);
        root.getStyleClass().add("root-pane");

        // Canlı metrik güncelleme
        Runnable refreshMetrics = this::refreshModuleBadges;
        refreshMetrics.run();

        subscriptions.add(eventBus.subscribe(NoteCreatedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(NoteUpdatedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(NoteDeletedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(TasksChangedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(CalculationPerformedEvent.class, e -> Platform.runLater(refreshMetrics)));
        subscriptions.add(eventBus.subscribe(CalculationHistoryClearedEvent.class, e -> Platform.runLater(refreshMetrics)));

        // Önceki pencere durumunu ve son aktif sekmeyi geri yükle
        Optional<WindowStateRepository.WindowState> savedWindow = windowStateRepository.load();
        double initialWidth = savedWindow.map(WindowStateRepository.WindowState::width).orElse(1180.0);
        double initialHeight = savedWindow.map(WindowStateRepository.WindowState::height).orElse(780.0);
        String initialModuleId = savedWindow.map(WindowStateRepository.WindowState::activeModuleId).orElse("notes");
        activateModuleById(initialModuleId);

        Scene scene = new Scene(root, initialWidth, initialHeight);
        URL cssResource = getClass().getResource("/com/workspace/app/ui/frost-slate.css");
        if (cssResource != null) {
            scene.getStylesheets().add(cssResource.toExternalForm());
        }

        // Global Kısayollar & Aktif Modüle Delegasyon (AltGr = Ctrl+Alt çakışmasını engelle)
        scene.setOnKeyPressed(event -> {
            if (event.isControlDown() && !event.isAltDown() && !event.isMetaDown()) {
                for (WorkspaceModule module : modules) {
                    if (event.getCode() == module.shortcutKey()) {
                        activateModule(module);
                        event.consume();
                        return;
                    }
                }
                if (event.getCode() == KeyCode.K) {
                    activateModuleById("notes");
                    notesController.focusSearchFromShell();
                    event.consume();
                    return;
                }
            }

            if (!event.isConsumed() && activeModule != null) {
                activeModule.onKeyPressed(event);
            }
        });

        scene.setOnKeyTyped(event -> {
            if (!event.isConsumed() && activeModule != null) {
                activeModule.onKeyTyped(event);
            }
        });

        // Boşluğa tıklayınca odağı aktif görünüme yönlendir
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            Node target = event.getTarget() instanceof Node ? (Node) event.getTarget() : null;
            if (target != null && !isFocusableControl(target)) {
                if (activeModule != null) {
                    activeModule.view().requestFocus();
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
        applySavedWindowBounds(primaryStage, savedWindow.orElse(null));
        primaryStage.show();
    }

    @Override
    public void stop() {
        shutdownResources();
    }

    private void activateModuleById(String id) {
        for (WorkspaceModule module : modules) {
            if (module.id().equals(id)) {
                activateModule(module);
                return;
            }
        }
        if (!modules.isEmpty()) {
            activateModule(modules.get(0));
        }
    }

    private void activateModule(WorkspaceModule target) {
        if (activeModule != null && activeModule != target) {
            activeModule.onDeactivated();
        }
        activeModule = target;

        for (Map.Entry<String, ToggleButton> entry : navButtonsByModuleId.entrySet()) {
            boolean isTarget = entry.getKey().equals(target.id());
            ToggleButton btn = entry.getValue();
            btn.setSelected(isTarget);
            if (isTarget) {
                if (!btn.getStyleClass().contains("active-tab")) {
                    btn.getStyleClass().add("active-tab");
                }
            } else {
                btn.getStyleClass().remove("active-tab");
            }
        }

        workspaceTitle.setText(target.title());
        workspaceSubtitle.setText(target.subtitle());
        workspaceContentCard.getChildren().setAll(target.view());
        target.onActivated();
    }

    private void refreshModuleBadges() {
        for (WorkspaceModule module : modules) {
            if (module.showBadge()) {
                Label badge = badgesByModuleId.get(module.id());
                if (badge != null) {
                    badge.setText(String.valueOf(module.badgeCount()));
                }
            }
        }
    }

    private void showToast(String message) {
        if (toastLabel == null || message == null || message.isBlank()) {
            return;
        }
        Platform.runLater(() -> {
            toastTimer.stop();
            toastLabel.setText(message);
            toastLabel.setOpacity(1.0);
            toastLabel.setVisible(true);
            toastLabel.setManaged(true);
            toastTimer.playFromStart();
        });
    }

    private void hideToast() {
        FadeTransition fade = new FadeTransition(Duration.millis(250), toastLabel);
        fade.setFromValue(toastLabel.getOpacity());
        fade.setToValue(0.0);
        fade.setOnFinished(e -> {
            toastLabel.setVisible(false);
            toastLabel.setManaged(false);
        });
        fade.play();
    }

    private void applySavedWindowBounds(Stage targetStage, WindowStateRepository.WindowState saved) {
        if (saved == null) {
            return;
        }
        if (saved.maximized()) {
            targetStage.setMaximized(true);
            return;
        }
        if (saved.x() != null && saved.y() != null) {
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            boolean insideScreen = saved.x() >= screen.getMinX() - 100
                    && saved.x() <= screen.getMaxX() - 200
                    && saved.y() >= screen.getMinY()
                    && saved.y() <= screen.getMaxY() - 150;
            if (insideScreen) {
                targetStage.setX(saved.x());
                targetStage.setY(saved.y());
            }
        }
    }

    private void saveWindowState() {
        if (windowStateRepository == null || stage == null || stage.getScene() == null) {
            return;
        }
        try {
            double width = stage.isMaximized() ? 1180.0 : stage.getScene().getWidth();
            double height = stage.isMaximized() ? 780.0 : stage.getScene().getHeight();
            WindowStateRepository.WindowState state = new WindowStateRepository.WindowState(
                    Math.max(960.0, width),
                    Math.max(640.0, height),
                    stage.isMaximized() ? null : Math.max(0.0, stage.getX()),
                    stage.isMaximized() ? null : Math.max(0.0, stage.getY()),
                    stage.isMaximized(),
                    activeModule != null ? activeModule.id() : "notes"
            );
            windowStateRepository.save(state);
        } catch (RuntimeException ignored) {
            // Pencere durumu yazım hatası kapanışı engellememeli
        }
    }

    private void shutdownResources() {
        if (disposed) {
            return;
        }
        disposed = true;
        toastTimer.stop();
        saveWindowState();
        for (WorkspaceModule module : modules) {
            module.dispose();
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

    private ToggleButton createSidebarNavButton(String title, Label badge, ToggleGroup group) {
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
        btn.getStyleClass().add("sidebar-nav-btn");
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

    private record SimpleWorkspaceModule(
            String id,
            String title,
            String subtitle,
            Parent view,
            KeyCode shortcutKey,
            boolean showBadge,
            java.util.function.IntSupplier badgeSupplier,
            Runnable activateAction,
            Runnable deactivateAction,
            java.util.function.Consumer<KeyEvent> keyHandler,
            java.util.function.Consumer<KeyEvent> keyTypedHandler,
            Runnable disposeAction
    ) implements WorkspaceModule {
        @Override
        public int badgeCount() {
            return badgeSupplier.getAsInt();
        }

        @Override
        public void onActivated() {
            activateAction.run();
        }

        @Override
        public void onDeactivated() {
            deactivateAction.run();
        }

        @Override
        public void onKeyPressed(KeyEvent event) {
            keyHandler.accept(event);
        }

        @Override
        public void onKeyTyped(KeyEvent event) {
            keyTypedHandler.accept(event);
        }

        @Override
        public void dispose() {
            disposeAction.run();
        }
    }
}
