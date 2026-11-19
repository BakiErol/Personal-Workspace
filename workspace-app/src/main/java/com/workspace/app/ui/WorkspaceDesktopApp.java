package com.workspace.app.ui;

import com.workspace.app.adapter.InMemoryCalculationRepository;
import com.workspace.core.calculator.domain.CalculatorEngine;
import com.workspace.core.calculator.port.CalculationHistoryRepository;
import com.workspace.core.calculator.service.CalculatorService;
import com.workspace.core.calculator.service.CalculatorSession;
import com.workspace.core.common.event.EventBus;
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
        CalculationHistoryRepository repository = new InMemoryCalculationRepository();
        CalculatorEngine engine = CalculatorEngine.withDefaultOperators();
        CalculatorService calculatorService = new CalculatorService(engine, repository, eventBus);
        CalculatorSession calculatorSession = new CalculatorSession(calculatorService);

        URL fxmlLocation = getClass().getResource("/com/workspace/app/ui/calculator-view.fxml");
        FXMLLoader loader = new FXMLLoader(fxmlLocation);

        loader.setControllerFactory(controllerClass -> {
            if (controllerClass == CalculatorController.class) {
                return new CalculatorController(calculatorService, calculatorSession, eventBus);
            }
            throw new IllegalStateException("Tanımsız controller sınıfı: " + controllerClass.getName());
        });

        Parent root = loader.load();
        CalculatorController controller = loader.getController();

        Scene scene = new Scene(root);
        scene.setOnKeyPressed(controller::handleKeyPressed);

        URL cssLocation = getClass().getResource("/com/workspace/app/ui/atelier-noir.css");
        if (cssLocation != null) {
            scene.getStylesheets().add(cssLocation.toExternalForm());
        }

        primaryStage.setTitle("Personal Workspace");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}