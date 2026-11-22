package com.workspace.app.ui;

import com.workspace.app.adapter.DemoNotes;
import com.workspace.app.adapter.InMemoryCalculationRepository;
import com.workspace.app.adapter.JsonNoteRepository;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.port.NoteRepository;
import com.workspace.core.notes.service.NoteService;
import javafx.application.Application;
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
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

public class WorkspaceDesktopApp extends Application {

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

        // Üst Araç Çubuğu (Görünüm Değiştirici)
        ToggleButton notesTabButton = new ToggleButton("Notlar");
        notesTabButton.getStyleClass().addAll("tab-button", "active-tab");

        ToggleButton calculatorTabButton = new ToggleButton("Hesap Makinesi");
        calculatorTabButton.getStyleClass().add("tab-button");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        Label workspaceTitle = new Label("Personal Workspace");
        workspaceTitle.getStyleClass().add("workspace-title");

        HBox topBar = new HBox(12, notesTabButton, calculatorTabButton, topSpacer, workspaceTitle);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("workspace-top-bar");

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");
        root.setTop(topBar);
        root.setCenter(notesView);

        notesTabButton.setOnAction(event -> {
            notesTabButton.setSelected(true);
            calculatorTabButton.setSelected(false);
            notesTabButton.getStyleClass().add("active-tab");
            calculatorTabButton.getStyleClass().remove("active-tab");
            root.setCenter(notesView);
            notesView.requestFocus();
        });

        calculatorTabButton.setOnAction(event -> {
            calculatorTabButton.setSelected(true);
            notesTabButton.setSelected(false);
            calculatorTabButton.getStyleClass().add("active-tab");
            notesTabButton.getStyleClass().remove("active-tab");
            root.setCenter(calculatorView);
            calculatorView.requestFocus();
        });

        Scene scene = new Scene(root, 1080, 720);
        URL cssResource = getClass().getResource("/com/workspace/app/ui/atelier-noir.css");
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

        primaryStage.setTitle("Personal Workspace");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(860);
        primaryStage.setMinHeight(560);
        primaryStage.show();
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
