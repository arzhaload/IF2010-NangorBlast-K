package ui;

import engine.GameEngine;
import event.GameEvent;

import engine.GameWorld;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Satu putaran permainan: GameEngine, input Swing, dan thread game loop.
 * Game loop (GameEngine.start) berjalan di thread sendiri; GUI hanya membaca
 * state-nya di dalam synchronized(engine) dan mengirim perintah lewat GameInput.
 */
public class GameSession {
    private final GameEngine engine = new GameEngine();
    private final GameInput input = new GameInput();
    private final ConcurrentLinkedQueue<GameEvent> events = new ConcurrentLinkedQueue<>();
    private Thread thread;

    /** @throws RuntimeException bila map gagal dimuat (F00.3) */
    public GameSession() {
        this(null);
    }

    /** @param mapLines grid 14x10 dari Map Maker (B03), atau null untuk map bawaan */
    public GameSession(java.util.List<String> mapLines) {
        engine.addSubscriber(events::add);
        if (mapLines != null) {
            engine.startNewGame(mapLines);
        } else {
            engine.startNewGame();
        }
    }

    public GameEngine engine() {
        return engine;
    }

    public GameInput input() {
        return input;
    }

    /** Event permainan yang belum diambil GUI (efek suara dan visual). */
    public ConcurrentLinkedQueue<GameEvent> events() {
        return events;
    }

    public boolean isRunning() {
        return thread != null && thread.isAlive();
    }

    /** Mulai game loop. Timer, musuh, dan lava baru bergerak sejak saat ini. */
    public void run() {
        if (thread != null) return;
        input.clear();
        thread = new Thread(() -> engine.start(input, new NoopRenderer()), "game-loop");
        thread.setDaemon(true);
        thread.start();
    }

    /** Hentikan game loop dan tunggu threadnya selesai. */
    public void stop() {
        if (thread == null) return;
        engine.applyCommand(Command.QUIT);
        try {
            thread.join(800);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // GUI menggambar sendiri dengan frame rate tinggi, jadi renderer engine tidak melakukan apa-apa
    private static class NoopRenderer implements Renderer {
        @Override
        public void renderMenu() {
        }

        @Override
        public void renderInvalidMenuChoice() {
        }

        @Override
        public void renderHowToPlay() {
        }

        @Override
        public void render(GameWorld world) {
        }

        @Override
        public void renderGameOver(GameWorld world) {
        }
    }
}
