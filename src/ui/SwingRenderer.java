package ui;

import java.awt.Dimension;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import engine.GameWorld;
import engine.MapMakerController;
import ui.gui.Art;
import ui.gui.GameCanvas;
import ui.gui.WorldSnapshot;

/**
 * Renderer bonus GUI (Strategy pattern: pengganti ConsoleRenderer tanpa mengubah
 * GameEngine maupun Main).
 *
 * Alur thread:
 * - Thread game loop (GameEngine) memanggil method di kelas ini sambil memegang
 *   kunci GameEngine. Method di sini hanya menyimpan data lalu menyerahkan sisanya
 *   ke EDT dengan invokeLater, jadi game loop tidak pernah menunggu Swing.
 * - Thread "gui-snapshot" menyalin dunia sekitar 60 kali per detik (lebih sering dari
 *   render engine yang 4 kali per detik) supaya gerakan di layar halus. Penyalinan
 *   dilakukan di dalam synchronized (world), kunci yang sama dengan method
 *   synchronized di GameEngine, sehingga datanya selalu konsisten.
 * - EDT menggambar 60 kali per detik dari snapshot terbaru (GameCanvas).
 * EDT tidak pernah memegang kunci GameEngine, jadi tidak ada deadlock.
 */
public class SwingRenderer implements Renderer {
    private static final long SNAPSHOT_MS = 15;

    private final GameCanvas canvas;
    private final SwingInput input;
    private volatile GameWorld liveWorld; // dunia yang sedang dimainkan, null di menu
    private volatile boolean inGame;

    public SwingRenderer(SwingInput input) {
        this.input = input;
        canvas = createOnEdt(input);
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Nangor Blast - Red Mountain");
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.add(canvas);
            frame.pack();
            frame.setMinimumSize(new Dimension(GameCanvas.WIDTH / 2, GameCanvas.HEIGHT / 2));
            frame.setLocationRelativeTo(null);
            if (Art.get("deeper") != null) {
                frame.setIconImage(Art.get("deeper"));
            }
            frame.setVisible(true);
            canvas.requestFocusInWindow();
        });

        ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "gui-snapshot");
            t.setDaemon(true);
            return t;
        });
        sampler.scheduleAtFixedRate(this::sample, 0, SNAPSHOT_MS, TimeUnit.MILLISECONDS);
    }

    // Komponen Swing sebaiknya dibuat di EDT; tunggu sampai selesai supaya canvas siap dipakai
    private static GameCanvas createOnEdt(SwingInput input) {
        GameCanvas[] holder = new GameCanvas[1];
        try {
            SwingUtilities.invokeAndWait(() -> holder[0] = new GameCanvas(input));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("GUI gagal dibuat", e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException("GUI gagal dibuat", e.getCause());
        }
        return holder[0];
    }

    private void sample() {
        GameWorld world = liveWorld;
        if (world == null) {
            return;
        }
        try {
            WorldSnapshot snap;
            synchronized (world) {
                snap = WorldSnapshot.of(world);
            }
            if (liveWorld == world) {
                canvas.offerSnapshot(snap);
            }
        } catch (RuntimeException e) {
            // satu snapshot gagal (misalnya dunia sedang di-restart): coba lagi di putaran berikutnya
        }
    }

    @Override
    public void renderMenu() {
        liveWorld = null;
        inGame = false;
        if (!canvas.isPlayAgainPending()) {
            input.clear(); // sisa tombol dari permainan jangan sampai terbaca sebagai pilihan menu
        }
        SwingUtilities.invokeLater(() -> canvas.showTitle(null));
    }

    @Override
    public void renderInvalidMenuChoice() {
        liveWorld = null;
        inGame = false;
        SwingUtilities.invokeLater(() -> canvas.showTitle("Pilihan tidak valid. Pilih 1, 2, 3, atau 4."));
    }

    @Override
    public void renderHowToPlay() {
        SwingUtilities.invokeLater(canvas::showHowTo);
    }

    @Override
    public MapMakerController.Outcome openMapMaker(MapMakerController controller, InputSource input)
            throws InterruptedException {
        liveWorld = null;
        inGame = false;
        input.clear();
        CompletableFuture<MapMakerController.Outcome> future = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> canvas.showMapMaker(controller, future));
        try {
            return future.get();
        } catch (ExecutionException e) {
            return MapMakerController.Outcome.backToMenu();
        }
    }

    @Override
    public void render(GameWorld world) {
        // Dipanggil GameEngine (sudah memegang kuncinya) 4 kali per detik
        canvas.offerSnapshot(WorldSnapshot.of(world));
        liveWorld = world;
        if (!inGame) {
            inGame = true;
            SwingUtilities.invokeLater(canvas::enterGame);
        }
    }

    @Override
    public void renderGameOver(GameWorld world) {
        // Dipanggil sebelum Main menunggu tombol "kembali ke menu": buang dulu sisa tombol
        // permainan supaya layar hasil tidak langsung terlewati
        input.clear();
        WorldSnapshot last = WorldSnapshot.of(world);
        liveWorld = null;
        inGame = false;
        SwingUtilities.invokeLater(() -> canvas.showResult(last));
    }
}
