package ru.itis.memory;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.bootstrapfx.BootstrapFX;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class MemoryClientApp {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 5002;

    private static final int ROWS = 3;
    private static final int COLS = 4;
    private static final double CARD_W = 110;
    private static final double CARD_H = 130;
    private static final double GAP = 15;

    private final Card[] cards = new Card[12];
    private Canvas canvas;
    private Label statusLabel;
    private Label scoreLabel;
    private Label playerLabel;
    private javafx.scene.control.Button restartButton;

    private PrintWriter writer;
    private int myPlayerId;
    private boolean isMyTurn = false;

    public void start(Stage stage) {
        for (int i = 0; i < 12; i++) {
            cards[i] = new Card(i);
        }

        double canvasWidth = COLS * CARD_W + (COLS + 1) * GAP;
        double canvasHeight = ROWS * CARD_H + (ROWS + 1) * GAP;
        canvas = new Canvas(canvasWidth, canvasHeight);

        canvas.setOnMouseClicked(e -> {
            if (!isMyTurn) return;
            int col = (int) ((e.getX() - GAP) / (CARD_W + GAP));
            int row = (int) ((e.getY() - GAP) / (CARD_H + GAP));

            if (col >= 0 && col < COLS && row >= 0 && row < ROWS) {
                double cardX = GAP + col * (CARD_W + GAP);
                double cardY = GAP + row * (CARD_H + GAP);
                if (e.getX() >= cardX && e.getX() <= cardX + CARD_W &&
                        e.getY() >= cardY && e.getY() <= cardY + CARD_H) {
                    int index = row * COLS + col;
                    if (!cards[index].isFaceUp() && !cards[index].isMatched()) {
                        send("FLIP:" + index);
                    }
                }
            }
        });

        playerLabel = new Label("Подключение...");
        playerLabel.getStyleClass().add("h4");

        scoreLabel = new Label("Счет: 0 — 0");
        scoreLabel.getStyleClass().add("h3");

        statusLabel = new Label("Ожидание второго игрока...");
        statusLabel.getStyleClass().addAll("alert", "alert-info");

        restartButton = new javafx.scene.control.Button("Сыграть еще раз");
        restartButton.getStyleClass().addAll("btn", "btn-primary");
        restartButton.setVisible(false);
        restartButton.setManaged(false);
        restartButton.setOnAction(e -> send("START"));

        HBox topBar = new HBox(30, playerLabel, scoreLabel);
        topBar.setAlignment(Pos.CENTER);

        VBox header = new VBox(10, topBar, statusLabel, restartButton);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(15, 15, 5, 15));

        BorderPane root = new BorderPane();
        root.setTop(header);
        root.setCenter(canvas);
        root.getStyleClass().add("bg-light");

        Scene scene = new Scene(root, canvasWidth + 40, canvasHeight + 175);
        scene.getStylesheets().add(BootstrapFX.bootstrapFXStylesheet());

        stage.setScene(scene);
        stage.setTitle("Мемори (3x4)");
        stage.setResizable(false);
        stage.show();

        stage.setOnCloseRequest(e -> {
            try {
                if (writer != null) writer.close();
            } catch (Exception ignored) {}
        });

        drawBoard();
        connectToServer();
    }

    private void connectToServer() {
        new Thread(() -> {
            try {
                Socket socket = new Socket(SERVER_IP, SERVER_PORT);
                writer = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                String msg;
                while ((msg = reader.readLine()) != null) {
                    String finalMsg = msg;
                    Platform.runLater(() -> processServerMessage(finalMsg));
                }
            } catch (IOException e) {
                Platform.runLater(() -> statusLabel.setText("Ошибка подключения к серверу"));
            }
        }).start();
    }

    private void processServerMessage(String msg) {
        String[] parts = msg.split(":");
        switch (parts[0]) {
            case "START":
                myPlayerId = Integer.parseInt(parts[1]);
                isMyTurn = Boolean.parseBoolean(parts[2]);
                playerLabel.setText("Вы: Игрок " + myPlayerId);
                scoreLabel.setText("Счет: 0 — 0");

                restartButton.setVisible(false);
                restartButton.setManaged(false);
                for (int i = 0; i < 12; i++) {
                    cards[i] = new Card(i);
                }
                drawBoard();
                updateTurnStatus();
                break;

            case "FLIP":
                int idx = Integer.parseInt(parts[1]);
                int imageId = Integer.parseInt(parts[2]);
                cards[idx].setImageId(imageId);
                animateFlip(cards[idx], true);
                break;

            case "RESULT":
                boolean isMatch = Boolean.parseBoolean(parts[1]);
                int idx1 = Integer.parseInt(parts[2]);
                int idx2 = Integer.parseInt(parts[3]);
                int s1 = Integer.parseInt(parts[4]);
                int s2 = Integer.parseInt(parts[5]);
                int nextTurn = Integer.parseInt(parts[6]);

                scoreLabel.setText("Счет: " + s1 + " — " + s2);
                isMyTurn = (nextTurn == myPlayerId);
                updateTurnStatus();

                if (isMatch) {
                    cards[idx1].setMatched(true);
                    cards[idx2].setMatched(true);
                    drawBoard();
                } else {
                    animateFlip(cards[idx1], false);
                    animateFlip(cards[idx2], false);
                }
                break;

            case "GAME_OVER":
                int winner = Integer.parseInt(parts[1]);
                int finalS1 = Integer.parseInt(parts[2]);
                int finalS2 = Integer.parseInt(parts[3]);
                isMyTurn = false;

                boolean isNormalEnd = (finalS1 + finalS2 == 6);
                String resultText = (winner == 0) ? "Ничья!"
                        : (winner == myPlayerId ? "Вы победили!" : "Вы проиграли!");

                statusLabel.getStyleClass().removeAll("alert-info", "alert-success", "alert-warning", "alert-danger");
                statusLabel.getStyleClass().add(winner == myPlayerId ? "alert-success" : "alert-danger");

                if (isNormalEnd) {
                    statusLabel.setText("Игра окончена: " + resultText + " (" + finalS1 + " : " + finalS2 + ")");
                    restartButton.setVisible(true);
                    restartButton.setManaged(true);
                } else {
                    statusLabel.setText("Соперник вышел! " + resultText);
                    restartButton.setVisible(false);
                    restartButton.setManaged(false);
                }
                break;
        }
    }

    private void updateTurnStatus() {
        statusLabel.getStyleClass().removeAll("alert-info", "alert-success", "alert-warning");
        if (isMyTurn) {
            statusLabel.setText("Ваш ход! Откройте две карточки");
            statusLabel.getStyleClass().add("alert-success");
        } else {
            statusLabel.setText("Ход соперника...");
            statusLabel.getStyleClass().add("alert-warning");
        }
    }

    private void animateFlip(Card card, boolean toFaceUp) {
        Timeline timeline = new Timeline();
        final boolean[] shrinking = {true};

        KeyFrame frame = new KeyFrame(Duration.millis(16), e -> {
            if (shrinking[0]) {
                card.setScaleX(card.getScaleX() - 0.12);
                if (card.getScaleX() <= 0) {
                    card.setScaleX(0);
                    card.setFaceUp(toFaceUp);
                    shrinking[0] = false;
                }
            } else {
                card.setScaleX(card.getScaleX() + 0.12);
                if (card.getScaleX() >= 1.0) {
                    card.setScaleX(1.0);
                    timeline.stop();
                }
            }
            drawBoard();
        });

        timeline.getKeyFrames().add(frame);
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    private void drawBoard() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        for (int i = 0; i < 12; i++) {
            int row = i / COLS;
            int col = i % COLS;
            double x = GAP + col * (CARD_W + GAP);
            double y = GAP + row * (CARD_H + GAP);

            Card card = cards[i];
            double currentW = CARD_W * card.getScaleX();
            double offsetX = x + (CARD_W - currentW) / 2.0;

            if (card.isFaceUp() || card.isMatched()) {
                gc.setFill(card.isMatched() ? Color.web("#d4edda") : Color.WHITE);
                gc.fillRoundRect(offsetX, y, currentW, CARD_H, 15, 15);
                gc.setStroke(card.isMatched() ? Color.web("#28a745") : Color.web("#007bff"));
                gc.setLineWidth(3);
                gc.strokeRoundRect(offsetX, y, currentW, CARD_H, 15, 15);

                if (card.getScaleX() > 0.35) {
                    drawSymbol(gc, card.getImageId(), x + CARD_W / 2, y + CARD_H / 2, card.getScaleX());
                }
            } else {
                gc.setFill(Color.web("#343a40"));
                gc.fillRoundRect(offsetX, y, currentW, CARD_H, 15, 15);
                gc.setStroke(Color.web("#6c757d"));
                gc.setLineWidth(2);
                gc.strokeRoundRect(offsetX, y, currentW, CARD_H, 15, 15);
                if (card.getScaleX() > 0.4) {
                    gc.setFill(Color.web("#adb5bd"));
                    gc.fillOval(x + CARD_W / 2 - 12 * card.getScaleX(), y + CARD_H / 2 - 12, 24 * card.getScaleX(), 24);
                }
            }
        }
    }

    private void drawSymbol(GraphicsContext gc, int id, double cx, double cy, double scaleX) {
        double r = 28;
        switch (id) {
            case 0:
                gc.setFill(Color.CRIMSON);
                gc.fillOval(cx - r * scaleX, cy - r, r * 2 * scaleX, r * 2);
                break;
            case 1:
                gc.setFill(Color.DODGERBLUE);
                gc.fillRect(cx - r * scaleX, cy - r, r * 2 * scaleX, r * 2);
                break;
            case 2:
                gc.setFill(Color.MEDIUMSEAGREEN);
                gc.fillPolygon(
                        new double[]{cx, cx - r * scaleX, cx + r * scaleX},
                        new double[]{cy - r, cy + r, cy + r}, 3);
                break;
            case 3:
                gc.setFill(Color.DARKORANGE);
                gc.fillPolygon(
                        new double[]{cx, cx - r * scaleX, cx, cx + r * scaleX},
                        new double[]{cy - r, cy, cy + r, cy}, 4);
                break;
            case 4:
                gc.setStroke(Color.MEDIUMORCHID);
                gc.setLineWidth(8);
                gc.strokeOval(cx - r * scaleX, cy - r, r * 2 * scaleX, r * 2);
                break;
            case 5:
                gc.setFill(Color.DARKTURQUOISE);
                gc.fillRect(cx - 8 * scaleX, cy - r, 16 * scaleX, r * 2);
                gc.fillRect(cx - r * scaleX, cy - 8, r * 2 * scaleX, 16);
                break;
        }
    }
    private void send(String msg) {
        if (writer != null) {
            writer.println(msg);
        }
    }
}