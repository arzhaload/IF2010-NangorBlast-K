package ui;

import core.Position;
import engine.MapMakerController;
import map.MapDraft;
import map.MapStorage;

import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bonus B03 - Map Maker versi GUI (tampilan menu utama). Hanya bagian View:
 * isi grid, validasi, simpan, dan muat ditangani {@link MapMakerController},
 * {@link MapDraft}, dan {@link MapStorage}, sehingga aturannya sama persis dengan
 * versi terminal dan dengan GameMap.
 *
 * Concurrency: semua gambar dan input berjalan di EDT, sedangkan baca/tulis file
 * (simpan, daftar map, muat, hapus) dijalankan di thread terpisah ({@code io})
 * lalu hasilnya dikembalikan ke EDT lewat SwingUtilities.invokeLater.
 */
public class MapMakerPanel extends CanvasPanel implements Screen {
    private static final int ROWS = MapDraft.ROWS, COLS = MapDraft.COLS;
    private static final int CELL = 56;
    private static final int GX = 44, GY = 128;
    private static final MapDraft.Tool[] TOOLS = MapDraft.Tool.values();

    private enum Modal { NONE, SAVE, LOAD, VALIDATION }

    /** Tombol persegi dengan label (bar bawah dan tombol di dalam modal). */
    private static final class Button {
        final String label;
        final Runnable run;
        final Color top, bottom;
        final Rectangle2D.Double bounds = new Rectangle2D.Double();

        Button(String label, Runnable run, Color top, Color bottom) {
            this.label = label;
            this.run = run;
            this.top = top;
            this.bottom = bottom;
        }
    }

    private final GameFrame frame;
    private final MapMakerController controller = new MapMakerController();
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mapmaker-io");
        t.setDaemon(true);
        return t;
    });
    private final Embers embers = new Embers(LW, LH, 30);
    private final List<Button> bar = new ArrayList<>();
    private final Rectangle2D.Double[] toolBounds = new Rectangle2D.Double[TOOLS.length];

    private MapDraft.Snapshot snap;
    private int tool = 1;
    private int curR = 1, curC = 1, hoverR = -1, hoverC = -1;
    private boolean painting, erasing;
    private Point2D mouse = new Point2D.Double(-1, -1);
    private String status = "Klik kiri menaruh, klik kanan menghapus, roda mouse ganti palet.";
    private boolean statusOk = true;
    private double statusT, time;
    private long last = System.nanoTime();
    private boolean ioBusy;

    // Modal
    private Modal modal = Modal.NONE;
    private final StringBuilder nameInput = new StringBuilder();
    private boolean nameFresh; // ketikan pertama mengganti nama bawaan (seperti teks terseleksi)
    private List<MapStorage.MapEntry> maps = Collections.emptyList();
    private int mapSel;
    private List<String> errors = Collections.emptyList();
    private final List<Button> modalButtons = new ArrayList<>();
    private final List<Rectangle2D.Double> mapRows = new ArrayList<>();

    public MapMakerPanel(GameFrame frame) {
        this.frame = frame;
        for (int i = 0; i < toolBounds.length; i++) toolBounds[i] = new Rectangle2D.Double();
        Color slateTop = new Color(0x8A5A44), slateBot = new Color(0x4E2A1C);
        bar.add(new Button("DEFAULT", () -> act(controller.loadDefaultTemplate()), slateTop, slateBot));
        bar.add(new Button("KOSONG", () -> act(controller.resetToBlankTemplate()), slateTop, slateBot));
        bar.add(new Button("VALIDASI", this::validateMap, new Color(0xF2B630), new Color(0xB4700E)));
        bar.add(new Button("SIMPAN", this::openSave, ButtonList.RED_TOP, ButtonList.RED_BOTTOM));
        bar.add(new Button("MUAT", this::openLoad, ButtonList.RED_TOP, ButtonList.RED_BOTTOM));
        bar.add(new Button("MAINKAN", this::play, ButtonList.GREEN_TOP, ButtonList.GREEN_BOTTOM));
        bar.add(new Button("MENU", frame::showMenu, ButtonList.DARK_TOP, ButtonList.DARK_BOTTOM));
        refresh();

        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Point2D p = toLogical(e);
                mouse = p;
                if (modal != Modal.NONE) {
                    modalClick(p);
                    return;
                }
                int[] cell = cellAt(p);
                if (cell != null) {
                    erasing = SwingUtilities.isRightMouseButton(e);
                    painting = !erasing;
                    curR = cell[0];
                    curC = cell[1];
                    paintAt(cell[0], cell[1], erasing, true);
                    return;
                }
                for (int i = 0; i < toolBounds.length; i++) {
                    if (toolBounds[i].contains(p)) {
                        selectTool(i);
                        return;
                    }
                }
                for (Button b : bar) {
                    if (b.bounds.contains(p)) {
                        press(b);
                        return;
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                painting = erasing = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point2D p = toLogical(e);
                mouse = p;
                int[] cell = cellAt(p);
                hover(cell);
                if (modal == Modal.NONE && cell != null && (painting || erasing)) {
                    // Spawn unik (P, B, X) cukup sekali klik, tidak ikut "dicat" saat diseret
                    if (erasing || !TOOLS[tool].isUnique()) paintAt(cell[0], cell[1], erasing, false);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                Point2D p = toLogical(e);
                mouse = p;
                hover(modal == Modal.NONE ? cellAt(p) : null);
                boolean hand = false;
                for (Button b : modal == Modal.NONE ? bar : modalButtons) hand |= b.bounds.contains(p);
                if (modal == Modal.NONE) for (Rectangle2D.Double r : toolBounds) hand |= r.contains(p);
                if (modal == Modal.LOAD) for (Rectangle2D.Double r : mapRows) hand |= r.contains(p);
                setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR
                        : hoverR >= 0 ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (modal == Modal.LOAD) {
                    moveMapSel(e.getWheelRotation());
                } else if (modal == Modal.NONE) {
                    selectTool(Math.floorMod(tool + e.getWheelRotation(), TOOLS.length));
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover(null);
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
        addMouseWheelListener(m);

        new javax.swing.Timer(16, e -> {
            if (!isShowing()) {
                last = System.nanoTime();
                return;
            }
            long now = System.nanoTime();
            double dt = Math.min((now - last) / 1e9, 0.1);
            last = now;
            time += dt;
            statusT += dt;
            embers.update(dt);
            repaint();
        }).start();
    }

    /** Dipanggil GameFrame setiap kali layar ini dibuka dari menu utama. */
    public void reset() {
        modal = Modal.NONE;
        painting = erasing = false;
        hover(null);
        refresh();
    }

    @Override
    public boolean capturesTextInput() {
        return modal == Modal.SAVE;
    }

    // ------------------------------------------------------------------
    // Aksi
    // ------------------------------------------------------------------

    private void refresh() {
        snap = controller.getSnapshot();
    }

    private void say(String msg, boolean ok) {
        status = msg;
        statusOk = ok;
        statusT = 0;
    }

    private void act(MapMakerController.ActionResult r) {
        refresh();
        say(r.message, r.success);
        Sound.play(r.success ? Sound.Fx.CLICK : Sound.Fx.ERROR);
    }

    private void press(Button b) {
        Sound.play(Sound.Fx.CLICK);
        b.run.run();
    }

    private void selectTool(int i) {
        tool = i;
        Sound.play(Sound.Fx.TICK);
    }

    private void paintAt(int r, int c, boolean erase, boolean feedback) {
        boolean changed = erase ? controller.eraseCell(r, c) : controller.placeTool(r, c, TOOLS[tool]);
        refresh();
        if (!changed && !erase && feedback && TOOLS[tool] == MapDraft.Tool.ENEMY && snap.enemyCount >= 5) {
            say("Spawn musuh sudah 5. Hapus satu dulu (klik kanan).", false);
            Sound.play(Sound.Fx.ERROR);
        } else if (changed && feedback) {
            Sound.play(Sound.Fx.TICK);
        }
    }

    private void validateMap() {
        MapMakerController.ActionResult r = controller.validateCurrentMap();
        refresh();
        if (r.success) {
            say(r.message, true);
            Sound.play(Sound.Fx.POWERUP);
        } else {
            showErrors(r.errors);
        }
    }

    private void showErrors(List<String> list) {
        errors = list == null ? Collections.emptyList() : new ArrayList<>(list);
        modal = Modal.VALIDATION;
        say("Map belum valid: " + (errors.isEmpty() ? "" : errors.get(0)), false);
        Sound.play(Sound.Fx.ERROR);
    }

    private void play() {
        MapMakerController.Outcome out = controller.preparePlayIfValid();
        if (out == null) {
            showErrors(controller.validateCurrentMap().errors);
            return;
        }
        frame.startGame(out.mapLines);
    }

    private void openSave() {
        if (!snap.isValid()) {
            showErrors(snap.errors);
            return;
        }
        nameInput.setLength(0);
        nameInput.append(snap.mapName == null ? "" : snap.mapName);
        nameFresh = true;
        modal = Modal.SAVE;
    }

    private void confirmSave() {
        if (ioBusy) return;
        String name = nameInput.toString().trim();
        if (name.isEmpty()) {
            say("Nama map tidak boleh kosong.", false);
            Sound.play(Sound.Fx.ERROR);
            return;
        }
        ioBusy = true;
        io.submit(() -> {
            MapMakerController.ActionResult r = controller.saveMap(name);
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                if (r.success) modal = Modal.NONE;
                act(r);
            });
        });
    }

    private void openLoad() {
        if (ioBusy) return;
        ioBusy = true;
        io.submit(() -> {
            List<MapStorage.MapEntry> list = controller.listMaps();
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                maps = list;
                mapSel = 0;
                modal = Modal.LOAD;
            });
        });
    }

    private void moveMapSel(int d) {
        if (maps.isEmpty()) return;
        mapSel = Math.floorMod(mapSel + d, maps.size());
        Sound.play(Sound.Fx.TICK);
    }

    private void loadSelected() {
        if (ioBusy || maps.isEmpty()) return;
        MapStorage.MapEntry entry = maps.get(mapSel);
        ioBusy = true;
        io.submit(() -> {
            MapMakerController.ActionResult r = controller.loadMapFromPath(entry.path);
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                modal = Modal.NONE;
                act(r);
            });
        });
    }

    private void deleteSelected() {
        if (ioBusy || maps.isEmpty()) return;
        MapStorage.MapEntry entry = maps.get(mapSel);
        if (entry.builtIn) {
            say("Map bawaan tidak bisa dihapus.", false);
            Sound.play(Sound.Fx.ERROR);
            return;
        }
        ioBusy = true;
        io.submit(() -> {
            MapMakerController.ActionResult r = controller.deleteCustomMap(entry.path);
            List<MapStorage.MapEntry> list = controller.listMaps();
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                maps = list;
                mapSel = Math.min(mapSel, Math.max(0, maps.size() - 1));
                act(r);
            });
        });
    }

    private void closeModal() {
        modal = Modal.NONE;
        Sound.play(Sound.Fx.CLICK);
    }

    private void modalClick(Point2D p) {
        for (Button b : new ArrayList<>(modalButtons)) {
            if (b.bounds.contains(p)) {
                press(b);
                return;
            }
        }
        if (modal == Modal.LOAD) {
            for (int i = 0; i < mapRows.size(); i++) {
                if (mapRows.get(i).contains(p)) {
                    if (i == mapSel) loadSelected();
                    else {
                        mapSel = i;
                        Sound.play(Sound.Fx.TICK);
                    }
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Keyboard
    // ------------------------------------------------------------------

    @Override
    public void key(int code, boolean pressed, boolean repeat) {
        if (!pressed) return;
        switch (modal) {
            case SAVE:
                keySave(code);
                return;
            case LOAD:
                keyLoad(code);
                return;
            case VALIDATION:
                if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE) closeModal();
                return;
            default:
                break;
        }
        if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_9) {
            selectTool(code - KeyEvent.VK_1);
            return;
        }
        switch (code) {
            case KeyEvent.VK_0:
                selectTool(9);
                break;
            case KeyEvent.VK_OPEN_BRACKET:
            case KeyEvent.VK_PAGE_UP:
                selectTool(Math.floorMod(tool - 1, TOOLS.length));
                break;
            case KeyEvent.VK_CLOSE_BRACKET:
            case KeyEvent.VK_PAGE_DOWN:
                selectTool(Math.floorMod(tool + 1, TOOLS.length));
                break;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                curR = Math.max(0, curR - 1);
                break;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                curR = Math.min(ROWS - 1, curR + 1);
                break;
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:
                curC = Math.max(0, curC - 1);
                break;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:
                curC = Math.min(COLS - 1, curC + 1);
                break;
            case KeyEvent.VK_SPACE:
            case KeyEvent.VK_ENTER:
                paintAt(curR, curC, false, true);
                break;
            case KeyEvent.VK_DELETE:
            case KeyEvent.VK_BACK_SPACE:
                paintAt(curR, curC, true, true);
                break;
            case KeyEvent.VK_V:
                if (!repeat) validateMap();
                break;
            case KeyEvent.VK_K:
                if (!repeat) openSave();
                break;
            case KeyEvent.VK_L:
                if (!repeat) openLoad();
                break;
            case KeyEvent.VK_G:
                if (!repeat) play();
                break;
            case KeyEvent.VK_ESCAPE:
                Sound.play(Sound.Fx.CLICK);
                frame.showMenu();
                break;
            default:
                break;
        }
    }

    private void keySave(int code) {
        if (code == KeyEvent.VK_ESCAPE) {
            closeModal();
        } else if (code == KeyEvent.VK_ENTER) {
            confirmSave();
        } else if (code == KeyEvent.VK_BACK_SPACE) {
            if (nameFresh) nameInput.setLength(0);
            else if (nameInput.length() > 0) nameInput.setLength(nameInput.length() - 1);
            nameFresh = false;
        } else if (nameInput.length() < 32 || nameFresh) {
            char ch = 0;
            if (code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) ch = (char) ('a' + code - KeyEvent.VK_A);
            else if (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9) ch = (char) ('0' + code - KeyEvent.VK_0);
            else if (code == KeyEvent.VK_MINUS) ch = '-';
            else if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_UNDERSCORE) ch = '_';
            if (ch != 0) {
                if (nameFresh) nameInput.setLength(0);
                nameFresh = false;
                nameInput.append(ch);
            }
        }
    }

    private void keyLoad(int code) {
        switch (code) {
            case KeyEvent.VK_ESCAPE:
                closeModal();
                break;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                moveMapSel(-1);
                break;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                moveMapSel(1);
                break;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE:
                loadSelected();
                break;
            case KeyEvent.VK_DELETE:
                deleteSelected();
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // Gambar
    // ------------------------------------------------------------------

    private int[] cellAt(Point2D p) {
        if (p.getX() < GX || p.getY() < GY) return null;
        int c = (int) ((p.getX() - GX) / CELL), r = (int) ((p.getY() - GY) / CELL);
        return r < ROWS && c < COLS ? new int[]{r, c} : null;
    }

    private void hover(int[] cell) {
        hoverR = cell == null ? -1 : cell[0];
        hoverC = cell == null ? -1 : cell[1];
    }

    @Override
    protected void paintCanvas(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x3A1610), 0, LH, new Color(0x160606)));
        g.fillRect(0, 0, LW, LH);
        embers.paint(g);
        Art.titleText(g, "MAP MAKER", Art.title(54), LW / 2.0, 76, new Color(0xFFD84A), new Color(0xF08A1C),
                new Color(0x2B0E08), 10f);
        Art.plain(g, "Bonus B03  -  peta 14 x 10 Red Mountain: susun, validasi, simpan, muat, lalu mainkan",
                Art.bodyPlain(17), LW / 2.0, 106, new Color(0xE6B98A), Art.CENTER);

        drawGrid(g);
        drawPalette(g);
        drawStatus(g);
        drawBar(g);
        modalButtons.clear();
        mapRows.clear();
        if (modal != Modal.NONE) {
            g.setColor(new Color(0, 0, 0, 160));
            g.fillRect(0, 0, LW, LH);
            if (modal == Modal.SAVE) drawSaveModal(g);
            else if (modal == Modal.LOAD) drawLoadModal(g);
            else drawValidationModal(g);
        }
    }

    private void drawGrid(Graphics2D g) {
        double bw = COLS * CELL, bh = ROWS * CELL;
        RoundRectangle2D fr = new RoundRectangle2D.Double(GX - 12, GY - 12, bw + 24, bh + 24, 26, 26);
        g.setPaint(new GradientPaint(0, GY, new Color(0x5A2A1C), 0, (float) (GY + bh), new Color(0x2E120C)));
        g.fill(fr);
        g.setColor(Art.GOLD_DARK);
        g.setStroke(new BasicStroke(3f));
        g.draw(fr);
        g.setStroke(new BasicStroke(1f));

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                drawCell(g, snap.grid[r][c], GX + c * CELL, GY + r * CELL, CELL, r, c);
            }
        }
        g.setColor(new Color(0, 0, 0, 45));
        for (int c = 1; c < COLS; c++) g.drawLine(GX + c * CELL, GY, GX + c * CELL, GY + (int) bh);
        for (int r = 1; r < ROWS; r++) g.drawLine(GX, GY + r * CELL, GX + (int) bw, GY + r * CELL);

        // Target (Boss / pintu keluar) yang tidak bisa dicapai player: kotak merah berkedip
        double blink = 0.5 + 0.5 * Math.sin(time * 7);
        g.setStroke(new BasicStroke(4f));
        for (Position p : snap.unreachableTargets) {
            g.setColor(new Color(255, 60, 40, (int) (120 + 120 * blink)));
            g.draw(new RoundRectangle2D.Double(GX + p.getX() * CELL + 3, GY + p.getY() * CELL + 3, CELL - 6, CELL - 6, 10, 10));
        }

        if (hoverR >= 0 && modal == Modal.NONE) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive(0.55f));
            drawCell(g, TOOLS[tool].getSymbol(), GX + hoverC * CELL, GY + hoverR * CELL, CELL, hoverR, hoverC);
            g.setComposite(old);
        }
        g.setColor(new Color(255, 201, 40, (int) (150 + 100 * blink)));
        g.setStroke(new BasicStroke(3.5f));
        g.draw(new RoundRectangle2D.Double(GX + curC * CELL + 2, GY + curR * CELL + 2, CELL - 4, CELL - 4, 10, 10));
        g.setStroke(new BasicStroke(1f));
    }

    private static String spriteFor(char s, boolean ring) {
        switch (s) {
            case '#': return "05_stone_wall";
            case 'D': return ring ? "05_stone_wall" : "stone";
            case 'R': return "05_stone_wall";
            case 'H': return "08_lava_tile";
            case 'X': return "07_exit";
            case 'P': return "player/idle";
            case 'E': return "monster/idle";
            case 'B': return "06_boss";
            case '+': return "13_power_up_bomb_up";
            case 'f': return "14_power_up_fire_up";
            case 's': return "15_power_up_speed_up";
            case 'r': return "16_power_up_remote_detonator";
            case 'h': return "17_power_up_heart";
            default: return null;
        }
    }

    /** Gambar satu tile memakai sprite yang sama dengan layar permainan. */
    private void drawCell(Graphics2D g, char s, double x, double y, double size, int r, int c) {
        if (!Art.sprite(g, "03_walkable_space", x, y, size, size)) {
            g.setColor(new Color(225, 215, 195));
            g.fill(new Rectangle2D.Double(x, y, size, size));
        }
        boolean ring = r == 0 || c == 0 || r == ROWS - 1 || c == COLS - 1;
        String sprite = spriteFor(s, ring);
        if (sprite == null) return;
        boolean drawn;
        if ("PEB+fsrh".indexOf(s) >= 0) {
            double k = "+fsrh".indexOf(s) >= 0 ? 0.72 : 0.9;
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(x + size * 0.2, y + size * 0.78, size * 0.6, size * 0.15));
            drawn = Art.spriteFit(g, sprite, x + size / 2, y + size * (k < 0.8 ? 0.86 : 0.92), size * k, size * k);
        } else {
            drawn = Art.sprite(g, sprite, x, y, size, size);
        }
        if (s == 'R') {
            g.setColor(new Color(90, 150, 255, 90));
            g.fill(new RoundRectangle2D.Double(x + 3, y + 3, size - 6, size - 6, 12, 12));
            g.setColor(Art.GOLD);
            double d = size * 0.11;
            for (int i = 0; i < 4; i++) {
                g.fill(new Ellipse2D.Double(x + (i % 2 == 0 ? size * 0.12 : size * 0.88 - d),
                        y + (i < 2 ? size * 0.12 : size * 0.88 - d), d, d));
            }
        }
        if (!drawn) {
            g.setColor(new Color(60, 30, 20, 200));
            g.fill(new Rectangle2D.Double(x + 4, y + 4, size - 8, size - 8));
            Art.plain(g, String.valueOf(s), Art.body((float) (size * 0.45)), x + size / 2, y + size * 0.66,
                    Art.CREAM, Art.CENTER);
        }
    }

    private void drawPalette(Graphics2D g) {
        double x = GX + COLS * CELL + 34, w = LW - x - 30, top = GY - 12, h = ROWS * CELL + 24;
        Art.panel(g, x, top, w, h, 26);
        Art.text(g, "PALET", Art.title(24), x + 20, top + 36, Art.GOLD, new Color(0x2B0E08), 5f, Art.LEFT);
        Art.plain(g, "roda / [ ]", Art.bodyPlain(14), x + w - 20, top + 34, new Color(0xE6B98A), Art.RIGHT);
        double rowH = 37, y0 = top + 50;
        for (int i = 0; i < TOOLS.length; i++) {
            MapDraft.Tool t = TOOLS[i];
            double y = y0 + i * rowH;
            toolBounds[i].setRect(x + 10, y, w - 20, rowH - 3);
            if (i == tool) {
                RoundRectangle2D sel = new RoundRectangle2D.Double(x + 10, y, w - 20, rowH - 3, 12, 12);
                g.setColor(new Color(255, 201, 40, 70));
                g.fill(sel);
                g.setColor(Art.GOLD);
                g.setStroke(new BasicStroke(2f));
                g.draw(sel);
                g.setStroke(new BasicStroke(1f));
            }
            drawCell(g, t.getSymbol(), x + 16, y + 2, rowH - 7, 5, 5);
            String key = i < 9 ? String.valueOf(i + 1) : i == 9 ? "0" : "";
            Art.plain(g, key, Art.body(14), x + 60, y + 23, Art.GOLD, Art.LEFT);
            Art.plain(g, t.getDescription(), Art.bodyPlain(15), x + 78, y + 23, Art.CREAM, Art.LEFT);
            String req = requirement(t.getSymbol());
            if (req != null) {
                Art.plain(g, req, Art.body(14), x + w - 18, y + 23,
                        requirementOk(t.getSymbol()) ? new Color(0x7EE07A) : new Color(0xFF8A70), Art.RIGHT);
            }
        }
    }

    private String requirement(char s) {
        switch (s) {
            case 'P': return snap.playerCount + "/1";
            case 'B': return snap.bossCount + "/1";
            case 'X': return snap.exitCount + "/1";
            case 'E': return snap.enemyCount + "/5";
            case '#': return snap.indestructibleCount > 0 ? "ada" : "wajib";
            case 'D': return snap.destructibleCount > 0 ? "ada" : "wajib";
            default: return null;
        }
    }

    private boolean requirementOk(char s) {
        switch (s) {
            case 'P': return snap.playerCount == 1;
            case 'B': return snap.bossCount == 1;
            case 'X': return snap.exitCount == 1;
            case 'E': return snap.enemyCount == 5;
            case '#': return snap.indestructibleCount > 0;
            default: return snap.destructibleCount > 0;
        }
    }

    private void drawStatus(Graphics2D g) {
        double y = GY + ROWS * CELL + 46;
        Art.chip(g, GX - 12, y - 27, COLS * CELL + 24, 38);
        String label = (snap.mapName == null ? "tanpa nama" : snap.mapName) + (snap.modified ? " *" : "")
                + (snap.isValid() ? "   VALID" : "   BELUM VALID");
        int labelW = Art.textWidth(g, label, Art.body(15));
        Art.plain(g, label, Art.body(15), GX + COLS * CELL + 4, y - 3,
                snap.isValid() ? new Color(0x7EE07A) : new Color(0xFF8A70), Art.RIGHT);
        float a = (float) Math.min(1, 0.4 + statusT * 3);
        Color c = statusOk ? new Color(0x9BEA8E) : new Color(0xFF9A80);
        Font f = Art.bodyPlain(17);
        String text = ioBusy ? "Memproses file..." : status;
        while (Art.textWidth(g, text, f) > COLS * CELL - labelW - 30 && text.length() > 10) {
            text = text.substring(0, text.length() - 4) + "...";
        }
        Art.plain(g, text, f, GX + 4, y - 3, new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * a)), Art.LEFT);
        Art.plain(g, "1-9 0 palet  -  panah/WASD + Spasi taruh  -  Del hapus  -  V validasi  -  K simpan  -  L muat"
                + "  -  G main  -  Esc menu", Art.bodyPlain(15), LW / 2.0, LH - 16, new Color(0xE6B98A), Art.CENTER);
    }

    private void drawBar(Graphics2D g) {
        double y = GY + ROWS * CELL + 74, h = 52, gap = 14;
        double w = (LW - 2 * 34 - gap * (bar.size() - 1)) / bar.size();
        for (int i = 0; i < bar.size(); i++) {
            drawButton(g, bar.get(i), 34 + i * (w + gap), y, w, h, modal == Modal.NONE);
        }
    }

    private void drawButton(Graphics2D g, Button b, double x, double y, double w, double h, boolean active) {
        b.bounds.setRect(x, y, w, h);
        boolean hot = active && b.bounds.contains(mouse);
        Art.glossButton(g, x, y - (hot ? 3 : 0), w, h, hot, b.top, b.bottom);
        float fs = b.label.length() > 9 ? 16f : 19f;
        Art.text(g, b.label, Art.title(fs), x + w / 2, y - (hot ? 3 : 0) + h / 2 + fs * 0.36, Color.WHITE,
                new Color(0x3A0E06), 5f, Art.CENTER);
    }

    private Button modalButton(String label, Runnable run, Color top, Color bottom, double x, double y, double w) {
        Button b = new Button(label, run, top, bottom);
        modalButtons.add(b);
        drawButton(oneShot, b, x, y, w, 50, true);
        return b;
    }

    // Graphics untuk modalButton, di-set di awal setiap draw*Modal
    private Graphics2D oneShot;

    private void drawSaveModal(Graphics2D g) {
        oneShot = g;
        double w = 620, h = 300, x = (LW - w) / 2, y = 250;
        Art.panel(g, x, y, w, h, 30);
        Art.titleText(g, "SIMPAN MAP", Art.title(36), LW / 2.0, y + 60, Art.GOLD, new Color(0xF08A1C),
                new Color(0x2B0E08), 7f);
        Art.plain(g, "Nama file (huruf, angka, - dan _). Disimpan di config/custom/", Art.bodyPlain(16), LW / 2.0,
                y + 96, Art.CREAM, Art.CENTER);
        Art.chip(g, x + 50, y + 116, w - 100, 54);
        boolean caret = ((int) (time * 2)) % 2 == 0;
        if (nameFresh && nameInput.length() > 0) { // tandai sebagai "terseleksi"
            g.setColor(new Color(255, 201, 40, 90));
            g.fillRect((int) x + 66, (int) y + 128, Art.textWidth(g, nameInput.toString(), Art.body(24)) + 8, 32);
        }
        Art.plain(g, nameInput + (caret ? "|" : " "), Art.body(24), x + 70, y + 152, Color.WHITE, Art.LEFT);
        modalButton(ioBusy ? "MENYIMPAN..." : "SIMPAN", this::confirmSave, ButtonList.GREEN_TOP,
                ButtonList.GREEN_BOTTOM, x + 90, y + 210, 200);
        modalButton("BATAL", this::closeModal, ButtonList.DARK_TOP, ButtonList.DARK_BOTTOM, x + w - 290, y + 210, 200);
    }

    private void drawLoadModal(Graphics2D g) {
        oneShot = g;
        double w = 700, h = 560, x = (LW - w) / 2, y = 150;
        Art.panel(g, x, y, w, h, 30);
        Art.titleText(g, "MUAT MAP", Art.title(36), LW / 2.0, y + 58, Art.GOLD, new Color(0xF08A1C),
                new Color(0x2B0E08), 7f);
        int visible = 8, first = Math.max(0, Math.min(mapSel - visible / 2, maps.size() - visible));
        if (maps.isEmpty()) {
            Art.plain(g, "Belum ada map.", Art.bodyPlain(18), LW / 2.0, y + 200, Art.CREAM, Art.CENTER);
        }
        for (int i = first; i < Math.min(maps.size(), first + visible); i++) {
            MapStorage.MapEntry e = maps.get(i);
            double ry = y + 86 + (i - first) * 46;
            Rectangle2D.Double row = new Rectangle2D.Double(x + 40, ry, w - 80, 40);
            while (mapRows.size() < i) mapRows.add(new Rectangle2D.Double());
            mapRows.add(row);
            if (i == mapSel) {
                g.setColor(new Color(255, 201, 40, 80));
                g.fill(new RoundRectangle2D.Double(row.x, row.y, row.width, row.height, 12, 12));
            }
            Art.plain(g, e.displayName, Art.body(19), row.x + 16, ry + 27, Art.CREAM, Art.LEFT);
            Art.plain(g, e.builtIn ? "BAWAAN" : "KUSTOM", Art.body(14), row.x + row.width - 16, ry + 26,
                    e.builtIn ? new Color(0xE6B98A) : new Color(0x7EE07A), Art.RIGHT);
        }
        double by = y + h - 76;
        modalButton("MUAT", this::loadSelected, ButtonList.GREEN_TOP, ButtonList.GREEN_BOTTOM, x + 50, by, 180);
        modalButton("HAPUS", this::deleteSelected, ButtonList.RED_TOP, ButtonList.RED_BOTTOM, x + 260, by, 180);
        modalButton("TUTUP", this::closeModal, ButtonList.DARK_TOP, ButtonList.DARK_BOTTOM, x + 470, by, 180);
    }

    private void drawValidationModal(Graphics2D g) {
        oneShot = g;
        double w = 760, h = 470, x = (LW - w) / 2, y = 200;
        Art.panel(g, x, y, w, h, 30);
        Art.titleText(g, "MAP BELUM VALID", Art.title(36), LW / 2.0, y + 58, new Color(0xFF9A80), new Color(0xE8460F),
                new Color(0x2B0E08), 7f);
        Font f = Art.bodyPlain(18);
        for (int i = 0; i < Math.min(errors.size(), 8); i++) {
            String t = "- " + errors.get(i);
            while (Art.textWidth(g, t, f) > w - 90 && t.length() > 10) t = t.substring(0, t.length() - 4) + "...";
            Art.plain(g, t, f, x + 44, y + 108 + i * 32, Art.CREAM, Art.LEFT);
        }
        if (errors.size() > 8) {
            Art.plain(g, "... dan " + (errors.size() - 8) + " lagi", f, x + 44, y + 108 + 8 * 32, Art.CREAM, Art.LEFT);
        }
        modalButton("MENGERTI", this::closeModal, ButtonList.RED_TOP, ButtonList.RED_BOTTOM, LW / 2.0 - 110,
                y + h - 76, 220);
    }
}
