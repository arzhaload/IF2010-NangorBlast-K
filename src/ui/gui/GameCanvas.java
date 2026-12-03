package ui.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import engine.MapMakerController;
import ui.SwingInput;

/**
 * Kanvas utama bonus GUI. Menggambar 60 kali per detik dengan javax.swing.Timer
 * (berjalan di EDT), menyimpan layar yang sedang aktif (State pattern), dan
 * memberi transisi fade saat berganti layar.
 *
 * Semua digambar pada ukuran logis WIDTH x HEIGHT lalu diskalakan ke ukuran
 * jendela, jadi jendela bisa diperbesar atau dibuat layar penuh (F11) tanpa
 * merusak tata letak.
 */
public class GameCanvas extends JPanel {
    public static final int WIDTH = 960;
    public static final int HEIGHT = 672;
    public static final String REPLAY_TOKEN = "__REPLAY__";
    private static final double FADE_TIME = 0.22;

    private final SwingInput input;
    private final TitleScreen title;
    private final HowToScreen howTo;
    private final PlayScreen play;
    private final MapMakerScreen mapMaker;
    private final AtomicReference<WorldSnapshot> latest = new AtomicReference<>();

    private Screen current;
    private Screen next;
    private double fade;      // 0 = terang, 1 = gelap penuh
    private boolean fadingOut;
    private final java.util.concurrent.atomic.AtomicBoolean playAgainPending = new java.util.concurrent.atomic.AtomicBoolean();
    private long lastFrame;
    private double time;
    private double muteToast;
    private final AffineTransform view = new AffineTransform();

    public GameCanvas(SwingInput input) {
        this.input = input;
        this.title = new TitleScreen(this);
        this.howTo = new HowToScreen(this);
        this.play = new PlayScreen(this);
        this.mapMaker = new MapMakerScreen();
        this.current = title;
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        setDoubleBuffered(true);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleGlobalKey(e);
                if (!e.isConsumed() && next == null) {
                    current.keyPressed(e);
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                current.keyReleased(e);
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Point2D p = toLogical(e.getX(), e.getY());
                if (next == null) {
                    current.mouseMoved(p.getX(), p.getY());
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                Point2D p = toLogical(e.getX(), e.getY());
                boolean left = SwingUtilities.isLeftMouseButton(e);
                boolean right = SwingUtilities.isRightMouseButton(e);
                if (next == null && (left || right)) {
                    current.mousePressed(p.getX(), p.getY(), right);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point2D p = toLogical(e.getX(), e.getY());
                boolean left = SwingUtilities.isLeftMouseButton(e);
                boolean right = SwingUtilities.isRightMouseButton(e);
                if (next == null && (left || right)) {
                    current.mouseDragged(p.getX(), p.getY(), right);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                Point2D p = toLogical(e.getX(), e.getY());
                if (next == null) {
                    current.mouseReleased(p.getX(), p.getY());
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(e -> {
            if (next == null) {
                current.mouseWheelMoved(e.getWheelRotation());
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.releaseAll(); // jangan sampai Player terus berjalan saat jendela tidak aktif
            }
        });

        Timer timer = new Timer(15, e -> frame());
        timer.setCoalesce(true);
        timer.start();
        Sound.init();
        Sound.music(Sound.Music.TITLE);
    }

    // ------------------------------------------------------------------
    // Dipanggil SwingRenderer (sudah lewat invokeLater, jadi di EDT)
    // ------------------------------------------------------------------

    public void showTitle(String message) {
        if (playAgainPending.getAndSet(false)) { // "Main Lagi": lewati layar judul, game baru segera dimulai
            return;
        }
        input.clear(); // buang sisa tombol dari permainan supaya tidak terbaca sebagai pilihan menu
        title.setMessage(message);
        switchTo(title);
    }

    public void showHowTo() {
        switchTo(howTo);
    }

    public void showMapMaker(MapMakerController controller,
            CompletableFuture<MapMakerController.Outcome> future) {
        input.clear();
        mapMaker.openSession(controller, future);
        switchTo(mapMaker);
    }

    public void enterGame() {
        playAgainPending.set(false);
        play.newGame();
        switchTo(play);
    }

    public void showResult(WorldSnapshot finalState) {
        latest.set(finalState);
        play.showResult(finalState);
        if (current != play && next != play) {
            switchTo(play);
        }
    }

    /** True bila tombol "Main Lagi" baru saja dipilih (boleh dibaca dari thread mana pun). */
    public boolean isPlayAgainPending() {
        return playAgainPending.get();
    }

    /** Boleh dipanggil dari thread mana pun: hanya menyimpan snapshot terbaru. */
    public void offerSnapshot(WorldSnapshot snapshot) {
        latest.set(snapshot);
    }

    WorldSnapshot latestSnapshot() {
        return latest.get();
    }

    SwingInput input() {
        return input;
    }

    /** Kirim "tombol" ke game seperti pemain menekannya (dipakai tombol menu). */
    void press(String key) {
        input.press(key);
    }

    /** Untuk tombol "Main Lagi": ulangi map yang sama (default maupun map kustom B03). */
    void playAgain() {
        input.press(REPLAY_TOKEN);
    }

    double time() {
        return time;
    }

    // ------------------------------------------------------------------

    private void switchTo(Screen screen) {
        if (screen == current && next == null) {
            return;
        }
        next = screen;
        fadingOut = true;
    }

    private void frame() {
        long now = System.nanoTime();
        double dt = lastFrame == 0 ? 0.016 : Math.min(0.05, (now - lastFrame) / 1e9);
        lastFrame = now;
        time += dt;
        muteToast = Math.max(0, muteToast - dt);

        if (next != null) {
            if (fadingOut) {
                fade = Math.min(1, fade + dt / FADE_TIME);
                if (fade >= 1) {
                    current = next;
                    current.onEnter();
                    fadingOut = false;
                }
            } else {
                fade = Math.max(0, fade - dt / FADE_TIME);
                if (fade <= 0) {
                    next = null;
                }
            }
        }
        current.update(dt);
        repaint();
    }

    private void handleGlobalKey(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_F11) {
            JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(this);
            if (frame != null) {
                boolean max = (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) != 0;
                frame.setExtendedState(max ? JFrame.NORMAL : JFrame.MAXIMIZED_BOTH);
            }
            e.consume();
        } else if (e.getKeyCode() == KeyEvent.VK_M && !current.capturesTextInput()) {
            Sound.toggleMute();
            muteToast = 1.4;
            e.consume();
        }
    }

    private Point2D toLogical(int x, int y) {
        try {
            return view.createInverse().transform(new Point2D.Double(x, y), null);
        } catch (java.awt.geom.NoninvertibleTransformException ex) {
            return new Point2D.Double(x, y);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        double scale = Math.min(getWidth() / (double) WIDTH, getHeight() / (double) HEIGHT);
        double ox = (getWidth() - WIDTH * scale) / 2;
        double oy = (getHeight() - HEIGHT * scale) / 2;
        view.setToTranslation(ox, oy);
        view.scale(scale, scale);
        g.transform(view);
        g.clipRect(0, 0, WIDTH, HEIGHT);

        current.render(g);

        if (muteToast > 0) {
            String text = Sound.isMuted() ? "SUARA MATI  (M)" : "SUARA NYALA  (M)";
            Font f = Art.font(16);
            float w = Art.textWidth(g, text, f) + 32;
            double a = Math.min(1, muteToast * 3);
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float) a));
            Art.panel(g, WIDTH - w - 16, 16, w, 40, 16, 235);
            Art.outlinedText(g, text, f, WIDTH - 16 - w / 2, 42, 0, Art.CREAM, Art.OUTLINE, 3f);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
        }
        if (fade > 0) {
            g.setColor(Theme.c(0, 0, 0, (int) (fade * 255)));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
        g.dispose();
        Toolkit.getDefaultToolkit().sync(); // mengurangi patah-patah di Linux
    }
}
