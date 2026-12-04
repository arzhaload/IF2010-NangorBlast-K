package ui;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.CardLayout;
import java.awt.GraphicsDevice;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Jendela utama permainan (F09). Berisi menu utama dan layar permainan, dan
 * meneruskan input keyboard ke layar yang sedang tampil.
 */
public class GameFrame extends JFrame {
    /** Semua sprite yang dipakai GUI; dimuat paralel sebelum jendela tampil. */
    public static final List<String> SPRITES = Arrays.asList(
            "01_indestructible_block", "02_destructible_block", "03_walkable_space", "05_stone_wall",
            "06_boss", "07_exit", "08_lava_tile", "09_explosion", "10_dormant", "11_warning", "12_erupting",
            "13_power_up_bomb_up", "14_power_up_fire_up", "15_power_up_speed_up", "16_power_up_remote_detonator",
            "17_power_up_heart",
            "player/idle", "player/walk_1", "player/walk_2", "player/walk_3", "player/hurt", "player/jump",
            "player/knockout", "player/face_idle", "player/face_happy", "player/face_angry", "player/face_surprised",
            "stone", "bomb", "bomb_pumped", "bomb_remote", "bomb_remote_on", "monster/idle", "monster/walk_1", "monster/walk_2", "monster/walk_3", "monster/dizzy_face");

    private static final long REPEAT_WINDOW_MS = 50;

    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final MenuPanel menu;
    private final GamePanel game;
    private final MapMakerPanel mapMaker;
    /** Map yang sedang dimainkan (null = Red Mountain bawaan), dipakai lagi oleh "main lagi". */
    private List<String> currentMap;
    private Screen active;

    private final Set<Integer> down = new HashSet<>();
    private final Map<Integer, Long> lastRelease = new HashMap<>();

    public GameFrame() {
        setTitle("Nangor Blast - Red Mountain");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new java.awt.Dimension(640, 460));

        menu = new MenuPanel(this);
        game = new GamePanel(this);
        mapMaker = new MapMakerPanel(this);
        root.add(menu, "menu");
        root.add(game, "game");
        root.add(mapMaker, "mapmaker");
        setContentPane(root);
        active = menu;

        pack();
        setLocationRelativeTo(null);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::dispatch);
        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                down.clear();
                active.focusLost();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                game.shutdown();
            }
        });
    }

    // ------------------------------------------------------------------
    // Navigasi layar
    // ------------------------------------------------------------------

    public void showMenu() {
        game.shutdown();
        menu.reset();
        active = menu;
        cards.show(root, "menu");
    }

    public void startGame() {
        startGame(null);
    }

    /** Mulai permainan dengan grid dari Map Maker (null = map bawaan). */
    public void startGame(List<String> mapLines) {
        if (game.begin(mapLines)) {
            currentMap = mapLines;
            active = game;
            cards.show(root, "game");
        }
    }

    public void restartGame() {
        startGame(currentMap);
    }

    /** Bonus B03: buka layar Map Maker. */
    public void showMapMaker() {
        game.shutdown();
        mapMaker.reset();
        active = mapMaker;
        cards.show(root, "mapmaker");
    }

    public void exit() {
        game.shutdown();
        dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------------
    // Layar penuh (F11)
    // ------------------------------------------------------------------

    public void toggleFullscreen() {
        GraphicsDevice device = getGraphicsConfiguration().getDevice();
        boolean toFull = device.getFullScreenWindow() != this;
        dispose();
        setUndecorated(toFull);
        if (toFull) {
            device.setFullScreenWindow(this);
        } else {
            device.setFullScreenWindow(null);
            setVisible(true);
            setLocationRelativeTo(null);
        }
        setVisible(true);
        toFront();
        requestFocus();
    }

    // ------------------------------------------------------------------
    // Keyboard
    // ------------------------------------------------------------------

    private boolean dispatch(KeyEvent e) {
        if (!isActive()) return false;
        int code = e.getKeyCode();
        long now = System.currentTimeMillis();

        if (e.getID() == KeyEvent.KEY_PRESSED) {
            boolean repeat = down.contains(code)
                    || now - lastRelease.getOrDefault(code, 0L) < REPEAT_WINDOW_MS;
            down.add(code);
            if (code == KeyEvent.VK_F11) {
                if (!repeat) SwingUtilities.invokeLater(this::toggleFullscreen);
                return true;
            }
            if (code == KeyEvent.VK_M && !active.capturesTextInput()) {
                if (!repeat) {
                    Sound.toggleMute();
                    if (!Sound.isMuted()) Sound.play(Sound.Fx.CLICK);
                }
                return true;
            }
            active.key(code, true, repeat);
            return true;
        }
        if (e.getID() == KeyEvent.KEY_RELEASED) {
            down.remove(code);
            lastRelease.put(code, now);
            active.key(code, false, false);
            return true;
        }
        return false;
    }
}
