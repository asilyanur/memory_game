package ru.itis.memory;

import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.kordamp.bootstrapfx.BootstrapFX;

public class WelcomeWindow extends Application {
    private boolean serverStarted = false;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        VBox layout = new VBox(15);
        layout.setAlignment(Pos.CENTER);
        layout.getStyleClass().addAll("p-4", "bg-light");

        Label title = new Label("Сетевое Мемори (3×4)");
        title.getStyleClass().add("h2");

        Button hostButton = new Button("Создать игру (Сервер + Игрок 1)");
        hostButton.getStyleClass().addAll("btn", "btn-success");
        hostButton.setOnAction(e -> {
            if (!serverStarted) {
                serverStarted = true;
                new Thread(() -> new MemoryServer().start()).start();
                hostButton.setDisable(true);
            }
            // Небольшая пауза, чтобы ServerSocket успел открыться
            try {
                Thread.sleep(150);
            } catch (InterruptedException ignored) {
            }
            new MemoryClientApp().start(new Stage());
        });

        Button joinButton = new Button("Присоединиться (Игрок 2)");
        joinButton.getStyleClass().addAll("btn", "btn-primary");
        joinButton.setOnAction(e -> new MemoryClientApp().start(new Stage()));

        layout.getChildren().addAll(title, hostButton, joinButton);

        Scene scene = new Scene(layout, 380, 250);
        scene.getStylesheets().add(BootstrapFX.bootstrapFXStylesheet());
        primaryStage.setScene(scene);
        primaryStage.setTitle("Мемори — Меню");
        primaryStage.show();
    }
}