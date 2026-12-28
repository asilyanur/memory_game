package ru.itis.memory;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;

public class MemoryServer {
    private static final int PORT = 5002;
    private final List<ClientHandler> players = new ArrayList<>();
    private final List<Integer> board = new ArrayList<>();
    private final boolean[] matched = new boolean[12];

    private int currentTurn = 1; // 1 или 2
    private int firstCardIndex = -1;
    private int score1 = 0;
    private int score2 = 0;
    private boolean isLocked = false; // Блокировка ввода на 0.9 сек при ошибке

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[SERVER] Сервер запущен на порту " + PORT + ". Ожидание 2 игроков...");

            while (players.size() < 2) {
                Socket socket = serverSocket.accept();
                int playerId = players.size() + 1;
                ClientHandler handler = new ClientHandler(socket, playerId);
                players.add(handler);
                new Thread(handler).start();
                System.out.println("[SERVER] Игрок " + playerId + " подключился.");
            }

            initNewGame();
        } catch (IOException e) {
            System.out.println("[SERVER] Сервер остановлен: " + e.getMessage());
        }
    }

    private synchronized void initNewGame() {
        board.clear();
        for (int i = 0; i < 6; i++) {
            board.add(i);
            board.add(i);
        }
        Collections.shuffle(board);
        Arrays.fill(matched, false);
        score1 = 0;
        score2 = 0;
        currentTurn = 1;
        firstCardIndex = -1;
        isLocked = false;

        // Подсказка в консоль сервера для быстрой демонстрации на сдаче
        System.out.println("[SERVER] Новая игра! Раскладка (3x4): " + board);

        // Сообщение 1: START:playerId:isYourTurn
        players.get(0).send("START:1:true");
        players.get(1).send("START:2:false");
    }

    private synchronized void handleFlip(int playerId, int cardIndex) {
        // Защита от некорректных ходов и читерства
        if (isLocked || playerId != currentTurn) return;
        if (cardIndex < 0 || cardIndex >= 12) return;
        if (matched[cardIndex] || cardIndex == firstCardIndex) return;

        int imageId = board.get(cardIndex);

        // Сообщение 2: FLIP:cardIndex:imageId (запускает анимацию переворота у обоих игроков)
        broadcast("FLIP:" + cardIndex + ":" + imageId);

        if (firstCardIndex == -1) {
            firstCardIndex = cardIndex;
        } else {
            int firstIdx = firstCardIndex;
            int secondIdx = cardIndex;
            firstCardIndex = -1;
            isLocked = true;

            boolean isMatch = board.get(firstIdx).equals(board.get(secondIdx));

            if (isMatch) {
                matched[firstIdx] = true;
                matched[secondIdx] = true;
                if (currentTurn == 1) score1++;
                else score2++;

                // Сообщение 3: RESULT:isMatch:idx1:idx2:score1:score2:nextTurn
                broadcast("RESULT:true:" + firstIdx + ":" + secondIdx + ":" + score1 + ":" + score2 + ":" + currentTurn);
                isLocked = false;

                // Проверка окончания игры (все 6 пар найдены)
                if (score1 + score2 == 6) {
                    int winner = (score1 > score2) ? 1 : (score2 > score1 ? 2 : 0);
                    // Сообщение 4: GAME_OVER:winnerId:score1:score2
                    broadcast("GAME_OVER:" + winner + ":" + score1 + ":" + score2);
                }
            } else {
                int nextTurn = (currentTurn == 1) ? 2 : 1;
                // Задержка 900 мс, чтобы игроки успели запомнить несовпавшие карточки
                new Thread(() -> {
                    try {
                        Thread.sleep(900);
                    } catch (InterruptedException ignored) {}
                    synchronized (MemoryServer.this) {
                        currentTurn = nextTurn;
                        broadcast("RESULT:false:" + firstIdx + ":" + secondIdx + ":" + score1 + ":" + score2 + ":" + currentTurn);
                        isLocked = false;
                    }
                }).start();
            }
        }
    }

    private void broadcast(String msg) {
        for (ClientHandler player : players) {
            player.send(msg);
        }
    }

    private synchronized void handleDisconnect(int disconnectedPlayerId) {
        if (players.isEmpty()) return;
        int winnerId = (disconnectedPlayerId == 1) ? 2 : 1;
        broadcast("GAME_OVER:" + winnerId + ":" + score1 + ":" + score2);
        players.clear();
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private final int playerId;
        private PrintWriter writer;
        private BufferedReader reader;

        public ClientHandler(Socket socket, int playerId) {
            this.socket = socket;
            this.playerId = playerId;
            try {
                writer = new PrintWriter(socket.getOutputStream(), true);
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        public void send(String msg) {
            if (writer != null) {
                writer.println(msg);
            }
        }

        @Override
        public void run() {
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("FLIP:")) {
                        int idx = Integer.parseInt(line.split(":")[1]);
                        handleFlip(playerId, idx);
                    } else if (line.equals("START")) {
                        if (players.size() == 2) {
                            initNewGame();
                        }
                    }
                }
            } catch (IOException e) {
                System.out.println("[SERVER] Игрок " + playerId + " отключился.");
            } finally {
                handleDisconnect(playerId);
            }
        }
    }
}
