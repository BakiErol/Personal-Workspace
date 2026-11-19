package com.workspace.app.ui;

import com.workspace.app.adapter.InMemoryNoteRepository;
import com.workspace.core.common.event.EventBus;
import com.workspace.core.notes.port.NoteRepository;
import com.workspace.core.notes.service.NoteService;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class WorkspaceDesktopApp extends Application {

    @Override
    public void start(Stage primaryStage) throws IOException {
        EventBus eventBus = new EventBus();
        NoteRepository noteRepository = InMemoryNoteRepository.withDemoSeed();
        NoteService noteService = new NoteService(noteRepository, eventBus);

        URL fxmlLocation = getClass().getResource("/com/workspace/app/ui/notes-view.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlLocation);

        loader.setControllerFactory(controllerClass -> {
            if (controllerClass == NotesController.class) {
                return new NotesController(noteService, eventBus);
            }
            throw new IllegalStateException("Tanımsız controller sınıfı: " + controllerClass.getName());
        });

        Parent root = loader.load();
        NotesController controller = loader.getController();

        Scene scene = new Scene(root);
        scene.setOnKeyPressed(controller::handleKeyPressed);

        URL cssLocation = getClass().getResource("/com/workspace/app/ui/atelier-noir.css");
        if (cssLocation != null) {
            scene.getStylesheets().add(cssLocation.toExternalForm());
        }

        primaryStage.setTitle("Personal Workspace — Notlar");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}