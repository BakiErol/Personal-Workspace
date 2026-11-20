package com.workspace.app.ui;

import com.workspace.app.adapter.InMemoryCalculationRepository;
import com.workspace.app.adapter.InMemoryNoteRepository;
import com.workspace.app.adapter.JsonNoteRepository;
import com.workspace.core.calculator.domain.AdditionOperator;
import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.domain.DivisionOperator;
import com.workspace.core.calculator.domain.MultiplicationOperator;
import com.workspace.core.calculator.domain.SubtractionOperator;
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
            InMemoryNoteRepository.populateDemoSeed(noteRepository, clock);
        }
        NoteService noteService = new NoteService(noteRepository, eventBus, clock);
        noteService.purgeExpired();

        // Hesap Makinesi Modülü Bağımlılıkları
        CalculatorEngine calculatorEngine = new CalculatorEngine(List.of(
                new AdditionOperator(),
                new MultiplicationOperator(),
                new SubtractionOperator(),
                new DivisionOperator()
        ));
        CalculationHistoryRepository calculationRepository = new InMemoryCalculationRepository();
        CalculatorService calculatorService = new CalculatorService(
                calculatorEngine,
                calculationRepository,
                eventBus,
                clock
        );
        CalculatorSession calculatorSession = new CalculatorSession(calculatorService);

        // Notes FXML Yükleme
        FXMLLoader notesLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/notes-view.fxml"));
        notesLoader.setControllerFactory(type -> new NotesController(noteService, eventBus));
        Parent notesRoot = notesLoader.load();
        NotesController notesController = notesLoader.getController();

        // Calculator FXML Yükleme (Nota Aktar geri çağrısı bağlı)
        FXMLLoader calcLoader = new FXMLLoader(getClass().getResource("/com/workspace/app/ui/calculator-view.fxml"));
        calcLoader.setControllerFactory(type -> new CalculatorController(
                calculatorService,
                calculatorSession,
                eventBus,
                notesController::appendCalculation
        ));
        Parent calcRoot = calcLoader.load();
        calcRoot.getStyleClass().add("calculator-drawer");
        CalculatorController calcController = calcLoader.getController();

        // Tıklama ile Odak Yönetimi (Not editörü <-> Hesap Makinesi geçişi)
        calcRoot.setFocusTraversable(true);
        calcRoot.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> calcRoot.requestFocus());

        notesRoot.setFocusTraversable(true);
        notesRoot.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getTarget() instanceof Node target && !hasInteractiveControlAncestor(target, notesRoot)) {
                notesRoot.requestFocus();
            }
        });

        // Üst Kabuk Çubuğu
        Label brandLabel = new Label("PERSONAL WORKSPACE");
        brandLabel.getStyleClass().add("workspace-brand");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ToggleButton toggleCalcBtn = new ToggleButton("Hesap Makinesi (Ctrl+K)");
        toggleCalcBtn.getStyleClass().add("filter-pill");
        toggleCalcBtn.setSelected(true);
        toggleCalcBtn.setOnAction(e -> {
            boolean show = toggleCalcBtn.isSelected();
            calcRoot.setVisible(show);
            calcRoot.setManaged(show);
            if (show) {
                calcRoot.requestFocus();
            }
        });

        HBox topBar = new HBox(10, brandLabel, spacer, toggleCalcBtn);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("workspace-topbar");

        BorderPane shell = new BorderPane();
        shell.setTop(topBar);
        shell.setCenter(notesRoot);
        shell.setRight(calcRoot);

        Scene scene = new Scene(shell, 1240, 680);

        // Akıllı Klavye Yönlendirmesi
        scene.setOnKeyPressed(event -> {
            if (event.isControlDown() && event.getCode() == KeyCode.K) {
                toggleCalcBtn.fire();
                event.consume();
                return;
            }
            if (event.isControlDown() && event.getCode() == KeyCode.N) {
                notesController.handleKeyPressed(event);
                return;
            }

            Node focusOwner = scene.getFocusOwner();
            if (calcRoot.isVisible() && isDescendantOf(focusOwner, calcRoot)) {
                calcController.handleKeyPressed(event);
            } else {
                notesController.handleKeyPressed(event);
            }
        });

        URL cssLocation = getClass().getResource("/com/workspace/app/ui/atelier-noir.css");
        if (cssLocation != null) {
            scene.getStylesheets().add(cssLocation.toExternalForm());
        }

        primaryStage.setTitle("Personal Workspace - Atelier Noir & Brass");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private boolean isDescendantOf(Node node, Node container) {
        Node current = node;
        while (current != null) {
            if (current == container) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private boolean hasInteractiveControlAncestor(Node node, Node stopAt) {
        Node current = node;
        while (current != null && current != stopAt) {
            if (current instanceof TextInputControl
                    || current instanceof ButtonBase
                    || current instanceof ComboBoxBase<?>) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }
}