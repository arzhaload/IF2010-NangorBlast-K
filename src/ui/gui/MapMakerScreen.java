package ui.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;

import core.Position;
import engine.MapMakerController;
import map.GameMap;
import map.MapDraft;
import map.MapStorage;

/**
 * View GUI untuk Bonus B03 (Map Maker) bertema Red Mountain (14x10).
 *
 * Pemisahan MVC & concurrency:
 * - Seluruh operasi render dan event mouse/keyboard berjalan di EDT.
 * - Perubahan grid dan validasi didelegasikan ke {@link MapMakerController}.
 * - Operasi I/O disk (simpan, muat, daftar file, hapus) dijalankan di thread
 *   daemon terpisah ({@code ioExecutor}) supaya EDT tidak pernah terblokir.
 */
public class MapMakerScreen implements Screen {
    // Tata letak grid 14x10 pada kanvas logis 960x672
    private static final int GRID_X = 48;
    private static final int GRID_Y = 104;
    private static final int CELL = 42;
    private static final int GRID_W = MapDraft.COLS * CELL; // 588
    private static final int GRID_H = MapDraft.ROWS * CELL; // 420

    // Palet alat (kanan)
    private static final int PAL_X = 680;
    private static final int PAL_Y = 112;
    private static final int PAL_W = 122;
    private static final int PAL_H = 44;
    private static final int PAL_GAP_X = 8;
    private static final int PAL_GAP_Y = 6;

    private enum Modal {
        NONE,
        SAVE,
        LOAD,
        VALIDATION
    }

    private static final class Button {
        final String id;
        final String label;
        final Rectangle2D bounds;
        final Color baseTop;
        final Color baseBottom;

        Button(String id, String label, double x, double y, double w, double h, Color top, Color bottom) {
            this.id = id;
            this.label = label;
            this.bounds = new Rectangle2D.Double(x, y, w, h);
            this.baseTop = top;
            this.baseBottom = bottom;
        }
    }

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "map-maker-io");
        t.setDaemon(true);
        return t;
    });

    private final List<Button> topButtons = new ArrayList<>();
    private final Rectangle2D[] paletteBounds;
    private final MapDraft.Tool[] tools = MapDraft.Tool.values();

    private MapMakerController controller;
    private CompletableFuture<MapMakerController.Outcome> outcomeFuture;
    private MapDraft.Snapshot snap;

    private MapDraft.Tool selectedTool = MapDraft.Tool.DESTRUCTIBLE;
    private int cursorRow = 1;
    private int cursorCol = 1;
    private int hoverRow = -1;
    private int hoverCol = -1;
    private int hoverTool = -1;
    private String hoverButton;

    private Modal modal = Modal.NONE;
    private boolean ioBusy = false;
    private String statusMessage;
    private boolean statusIsError;
    private double statusTimer;
    private double time;
    private double enterTime;

    // State modal Simpan
    private final StringBuilder saveNameInput = new StringBuilder();
    private final Rectangle2D saveConfirmBtn = new Rectangle2D.Double(320, 396, 150, 42);
    private final Rectangle2D saveCancelBtn = new Rectangle2D.Double(490, 396, 150, 42);

    // State modal Muat
    private List<MapStorage.MapEntry> mapList = Collections.emptyList();
    private int selectedMapIdx = 0;
    private int listScroll = 0;
    private static final int VISIBLE_MAPS = 6;
    private final Rectangle2D loadListArea = new Rectangle2D.Double(232, 206, 496, VISIBLE_MAPS * 38);
    private final Rectangle2D loadConfirmBtn = new Rectangle2D.Double(232, 458, 152, 42);
    private final Rectangle2D loadDeleteBtn = new Rectangle2D.Double(404, 458, 152, 42);
    private final Rectangle2D loadCloseBtn = new Rectangle2D.Double(576, 458, 152, 42);

    // State modal Validasi
    private List<String> validationDialogErrors = Collections.emptyList();
    private final Rectangle2D valCloseBtn = new Rectangle2D.Double(405, 456, 150, 42);

    public MapMakerScreen() {
        paletteBounds = new Rectangle2D[tools.length];
        for (int i = 0; i < tools.length; i++) {
            int col = i % 2;
            int row = i / 2;
            double x = PAL_X + col * (PAL_W + PAL_GAP_X);
            double y = PAL_Y + row * (PAL_H + PAL_GAP_Y);
            paletteBounds[i] = new Rectangle2D.Double(x, y, PAL_W, PAL_H);
        }

        Color redTop = Theme.c(185, 58, 28);
        Color redBot = Theme.c(118, 26, 14);
        Color goldTop = Theme.c(215, 130, 32);
        Color goldBot = Theme.c(145, 72, 14);
        Color greenTop = Theme.c(52, 165, 82);
        Color greenBot = Theme.c(26, 102, 48);
        Color slateTop = Theme.c(110, 62, 48);
        Color slateBot = Theme.c(64, 30, 22);

        double bx = 374;
        double by = 19;
        double bh = 36;
        double gap = 7;
        bx = addBtn("default", "DEFAULT", bx, by, 78, bh, slateTop, slateBot) + gap;
        bx = addBtn("blank", "KOSONG", bx, by, 74, bh, slateTop, slateBot) + gap;
        bx = addBtn("validate", "VALIDASI", bx, by, 82, bh, goldTop, goldBot) + gap;
        bx = addBtn("save", "SIMPAN", bx, by, 74, bh, redTop, redBot) + gap;
        bx = addBtn("load", "MUAT", bx, by, 64, bh, redTop, redBot) + gap;
        bx = addBtn("play", "MAIN!", bx, by, 76, bh, greenTop, greenBot) + gap;
        addBtn("menu", "MENU", bx, by, 68, bh, slateTop, slateBot);
    }

    private double addBtn(String id, String label, double x, double y, double w, double h, Color top, Color bot) {
        topButtons.add(new Button(id, label, x, y, w, h, top, bot));
        return x + w;
    }

    /** Dipanggil di EDT sebelum transisi ke layar Map Maker. */
    public void openSession(MapMakerController controller, CompletableFuture<MapMakerController.Outcome> future) {
        this.controller = controller;
        this.outcomeFuture = future;
        this.modal = Modal.NONE;
        this.ioBusy = false;
        this.statusMessage = null;
        this.statusTimer = 0;
        refreshSnapshot();
    }

    private void refreshSnapshot() {
        if (controller != null) {
            this.snap = controller.getSnapshot();
        }
    }

    private void showStatus(String msg, boolean isError) {
        this.statusMessage = msg;
        this.statusIsError = isError;
        this.statusTimer = isError ? 5.0 : 3.5;
    }

    @Override
    public void onEnter() {
        enterTime = 0;
        Sound.music(Sound.Music.TITLE);
    }

    @Override
    public boolean capturesTextInput() {
        return modal == Modal.SAVE;
    }

    @Override
    public void update(double dt) {
        time += dt;
        enterTime += dt;
        if (statusTimer > 0) {
            statusTimer = Math.max(0, statusTimer - dt);
        }
    }

    // ------------------------------------------------------------------
    // Input Keyboard
    // ------------------------------------------------------------------

    @Override
    public void keyPressed(KeyEvent e) {
        if (enterTime < 0.2 || controller == null) {
            return;
        }
        if (modal == Modal.SAVE) {
            handleSaveModalKey(e);
            return;
        }
        if (modal == Modal.LOAD) {
            handleLoadModalKey(e);
            return;
        }
        if (modal == Modal.VALIDATION) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE || e.getKeyCode() == KeyEvent.VK_ENTER
                    || e.getKeyCode() == KeyEvent.VK_SPACE) {
                modal = Modal.NONE;
                Sound.play(Sound.Sfx.SELECT);
            }
            return;
        }

        int code = e.getKeyCode();
        switch (code) {
            case KeyEvent.VK_ESCAPE:
                finishWithOutcome(MapMakerController.Outcome.backToMenu());
                return;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                cursorRow = (cursorRow + MapDraft.ROWS - 1) % MapDraft.ROWS;
                return;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                cursorRow = (cursorRow + 1) % MapDraft.ROWS;
                return;
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:
                cursorCol = (cursorCol + MapDraft.COLS - 1) % MapDraft.COLS;
                return;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:
                cursorCol = (cursorCol + 1) % MapDraft.COLS;
                return;
            case KeyEvent.VK_SPACE:
            case KeyEvent.VK_ENTER:
                applyToolAt(cursorRow, cursorCol, false);
                return;
            case KeyEvent.VK_BACK_SPACE:
            case KeyEvent.VK_DELETE:
                applyToolAt(cursorRow, cursorCol, true);
                return;
            default:
                break;
        }

        char ch = e.getKeyChar();
        if (ch >= '1' && ch <= '9') {
            int idx = ch - '1';
            if (idx < tools.length) {
                selectedTool = tools[idx];
                Sound.play(Sound.Sfx.SELECT);
            }
            return;
        }
        if (ch == '0') {
            selectedTool = MapDraft.Tool.EMPTY;
            Sound.play(Sound.Sfx.SELECT);
            return;
        }
        MapDraft.Tool bySym = MapDraft.Tool.fromSymbol(ch);
        if (bySym != null && ch != 's' && ch != 'd' && ch != 'a' && ch != 'w') {
            selectedTool = bySym;
            Sound.play(Sound.Sfx.SELECT);
        }
    }

    private void handleSaveModalKey(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE) {
            modal = Modal.NONE;
            Sound.play(Sound.Sfx.SELECT);
            return;
        }
        if (code == KeyEvent.VK_ENTER) {
            triggerSaveAsync();
            return;
        }
        if (code == KeyEvent.VK_BACK_SPACE) {
            if (saveNameInput.length() > 0) {
                saveNameInput.deleteCharAt(saveNameInput.length() - 1);
            }
            return;
        }
        char ch = e.getKeyChar();
        if (saveNameInput.length() < 28 && (Character.isLetterOrDigit(ch) || ch == '_' || ch == '-' || ch == ' ')) {
            saveNameInput.append(ch == ' ' ? '_' : ch);
        }
    }

    private void handleLoadModalKey(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE) {
            modal = Modal.NONE;
            Sound.play(Sound.Sfx.SELECT);
            return;
        }
        if (mapList.isEmpty()) {
            return;
        }
        if (code == KeyEvent.VK_UP || code == KeyEvent.VK_W) {
            selectedMapIdx = Math.max(0, selectedMapIdx - 1);
            ensureSelectionVisible();
            Sound.play(Sound.Sfx.SELECT);
        } else if (code == KeyEvent.VK_DOWN || code == KeyEvent.VK_S) {
            selectedMapIdx = Math.min(mapList.size() - 1, selectedMapIdx + 1);
            ensureSelectionVisible();
            Sound.play(Sound.Sfx.SELECT);
        } else if (code == KeyEvent.VK_ENTER) {
            triggerLoadSelectedAsync();
        } else if (code == KeyEvent.VK_DELETE) {
            triggerDeleteSelectedAsync();
        }
    }

    private void ensureSelectionVisible() {
        if (selectedMapIdx < listScroll) {
            listScroll = selectedMapIdx;
        } else if (selectedMapIdx >= listScroll + VISIBLE_MAPS) {
            listScroll = selectedMapIdx - VISIBLE_MAPS + 1;
        }
    }

    // ------------------------------------------------------------------
    // Input Mouse
    // ------------------------------------------------------------------

    @Override
    public void mouseMoved(double x, double y) {
        hoverRow = -1;
        hoverCol = -1;
        hoverTool = -1;
        hoverButton = null;

        if (modal != Modal.NONE) {
            return;
        }
        for (Button btn : topButtons) {
            if (btn.bounds.contains(x, y)) {
                hoverButton = btn.id;
                return;
            }
        }
        for (int i = 0; i < paletteBounds.length; i++) {
            if (paletteBounds[i].contains(x, y)) {
                hoverTool = i;
                return;
            }
        }
        int col = gridColAt(x);
        int row = gridRowAt(y);
        if (row >= 0 && col >= 0) {
            hoverRow = row;
            hoverCol = col;
        }
    }

    @Override
    public void mousePressed(double x, double y, boolean rightButton) {
        if (controller == null) {
            return;
        }
        if (modal == Modal.SAVE) {
            if (!rightButton) {
                if (saveConfirmBtn.contains(x, y)) {
                    triggerSaveAsync();
                } else if (saveCancelBtn.contains(x, y)) {
                    modal = Modal.NONE;
                    Sound.play(Sound.Sfx.SELECT);
                }
            }
            return;
        }
        if (modal == Modal.LOAD) {
            if (!rightButton) {
                if (loadConfirmBtn.contains(x, y)) {
                    triggerLoadSelectedAsync();
                } else if (loadDeleteBtn.contains(x, y)) {
                    triggerDeleteSelectedAsync();
                } else if (loadCloseBtn.contains(x, y)) {
                    modal = Modal.NONE;
                    Sound.play(Sound.Sfx.SELECT);
                } else if (loadListArea.contains(x, y)) {
                    int idx = listScroll + (int) ((y - loadListArea.getY()) / 38);
                    if (idx >= 0 && idx < mapList.size()) {
                        selectedMapIdx = idx;
                        Sound.play(Sound.Sfx.SELECT);
                    }
                }
            }
            return;
        }
        if (modal == Modal.VALIDATION) {
            if (!rightButton && valCloseBtn.contains(x, y)) {
                modal = Modal.NONE;
                Sound.play(Sound.Sfx.SELECT);
            }
            return;
        }

        if (!rightButton) {
            for (Button btn : topButtons) {
                if (btn.bounds.contains(x, y)) {
                    onTopButton(btn.id);
                    return;
                }
            }
            for (int i = 0; i < paletteBounds.length; i++) {
                if (paletteBounds[i].contains(x, y)) {
                    selectedTool = tools[i];
                    Sound.play(Sound.Sfx.SELECT);
                    return;
                }
            }
        }

        int col = gridColAt(x);
        int row = gridRowAt(y);
        if (row >= 0 && col >= 0) {
            cursorRow = row;
            cursorCol = col;
            applyToolAt(row, col, rightButton);
        }
    }

    @Override
    public void mouseDragged(double x, double y, boolean rightButton) {
        if (controller == null || modal != Modal.NONE) {
            return;
        }
        int col = gridColAt(x);
        int row = gridRowAt(y);
        if (row >= 0 && col >= 0) {
            hoverRow = row;
            hoverCol = col;
            cursorRow = row;
            cursorCol = col;
            applyToolAt(row, col, rightButton);
        }
    }

    @Override
    public void mouseWheelMoved(int wheelRotation) {
        if (modal == Modal.LOAD && mapList.size() > VISIBLE_MAPS) {
            listScroll = Math.max(0, Math.min(mapList.size() - VISIBLE_MAPS, listScroll + wheelRotation));
        }
    }

    private int gridColAt(double x) {
        if (x < GRID_X || x >= GRID_X + GRID_W) {
            return -1;
        }
        return (int) ((x - GRID_X) / CELL);
    }

    private int gridRowAt(double y) {
        if (y < GRID_Y || y >= GRID_Y + GRID_H) {
            return -1;
        }
        return (int) ((y - GRID_Y) / CELL);
    }

    private void applyToolAt(int row, int col, boolean erase) {
        boolean changed = erase
                ? controller.eraseCell(row, col)
                : controller.placeTool(row, col, selectedTool);
        if (changed) {
            refreshSnapshot();
            Sound.play(erase ? Sound.Sfx.SELECT : Sound.Sfx.PLACE);
        }
    }

    // ------------------------------------------------------------------
    // Aksi Tombol & I/O Asinkron (Tidak Pernah Memblokir EDT)
    // ------------------------------------------------------------------

    private void onTopButton(String id) {
        if (ioBusy) {
            return;
        }
        switch (id) {
            case "default": {
                MapMakerController.ActionResult res = controller.loadDefaultTemplate();
                refreshSnapshot();
                showStatus(res.message, !res.success);
                Sound.play(Sound.Sfx.CONFIRM);
                break;
            }
            case "blank": {
                MapMakerController.ActionResult res = controller.resetToBlankTemplate();
                refreshSnapshot();
                showStatus(res.message, !res.success);
                Sound.play(Sound.Sfx.CONFIRM);
                break;
            }
            case "validate": {
                MapMakerController.ActionResult res = controller.validateCurrentMap();
                refreshSnapshot();
                if (res.success) {
                    showStatus(res.message, false);
                    Sound.play(Sound.Sfx.PICKUP);
                } else {
                    validationDialogErrors = res.errors;
                    modal = Modal.VALIDATION;
                    showStatus("Map belum valid: " + res.errors.size() + " masalah ditemukan.", true);
                    Sound.play(Sound.Sfx.HURT);
                }
                break;
            }
            case "save": {
                MapMakerController.ActionResult check = controller.validateCurrentMap();
                refreshSnapshot();
                if (!check.success) {
                    validationDialogErrors = check.errors;
                    modal = Modal.VALIDATION;
                    showStatus("Perbaiki kesalahan validasi sebelum menyimpan.", true);
                    Sound.play(Sound.Sfx.HURT);
                    return;
                }
                saveNameInput.setLength(0);
                saveNameInput.append(controller.getMapName());
                modal = Modal.SAVE;
                Sound.play(Sound.Sfx.SELECT);
                break;
            }
            case "load": {
                openLoadModalAsync();
                break;
            }
            case "play": {
                MapMakerController.Outcome outcome = controller.preparePlayIfValid();
                refreshSnapshot();
                if (outcome == null) {
                    MapMakerController.ActionResult check = controller.validateCurrentMap();
                    validationDialogErrors = check.errors;
                    modal = Modal.VALIDATION;
                    showStatus("Map belum valid dan tidak dapat dimainkan.", true);
                    Sound.play(Sound.Sfx.HURT);
                    return;
                }
                Sound.play(Sound.Sfx.CONFIRM);
                finishWithOutcome(outcome);
                break;
            }
            case "menu": {
                Sound.play(Sound.Sfx.CONFIRM);
                finishWithOutcome(MapMakerController.Outcome.backToMenu());
                break;
            }
            default:
                break;
        }
    }

    private void triggerSaveAsync() {
        if (ioBusy) {
            return;
        }
        String name = saveNameInput.toString().trim();
        ioBusy = true;
        showStatus("Menyimpan map...", false);
        ioExecutor.submit(() -> {
            MapMakerController.ActionResult result = controller.saveMap(name);
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                refreshSnapshot();
                if (result.success) {
                    modal = Modal.NONE;
                    showStatus(result.message, false);
                    Sound.play(Sound.Sfx.PICKUP);
                } else {
                    showStatus(result.message, true);
                    Sound.play(Sound.Sfx.HURT);
                }
            });
        });
    }

    private void openLoadModalAsync() {
        ioBusy = true;
        showStatus("Membaca daftar map...", false);
        ioExecutor.submit(() -> {
            List<MapStorage.MapEntry> entries = controller.listMaps();
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                mapList = entries;
                selectedMapIdx = 0;
                listScroll = 0;
                modal = Modal.LOAD;
                statusTimer = 0;
                Sound.play(Sound.Sfx.SELECT);
            });
        });
    }

    private void triggerLoadSelectedAsync() {
        if (ioBusy || mapList.isEmpty() || selectedMapIdx < 0 || selectedMapIdx >= mapList.size()) {
            return;
        }
        MapStorage.MapEntry chosen = mapList.get(selectedMapIdx);
        ioBusy = true;
        showStatus("Memuat map " + chosen.displayName + "...", false);
        ioExecutor.submit(() -> {
            MapMakerController.ActionResult result = controller.loadMapFromPath(chosen.path);
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                refreshSnapshot();
                modal = Modal.NONE;
                showStatus(result.message, !result.success);
                Sound.play(result.success ? Sound.Sfx.PICKUP : Sound.Sfx.HURT);
            });
        });
    }

    private void triggerDeleteSelectedAsync() {
        if (ioBusy || mapList.isEmpty() || selectedMapIdx < 0 || selectedMapIdx >= mapList.size()) {
            return;
        }
        MapStorage.MapEntry chosen = mapList.get(selectedMapIdx);
        if (chosen.builtIn) {
            showStatus("Map bawaan Red Mountain tidak bisa dihapus.", true);
            Sound.play(Sound.Sfx.HURT);
            return;
        }
        ioBusy = true;
        ioExecutor.submit(() -> {
            MapMakerController.ActionResult res = controller.deleteCustomMap(chosen.path);
            List<MapStorage.MapEntry> updated = controller.listMaps();
            SwingUtilities.invokeLater(() -> {
                ioBusy = false;
                mapList = updated;
                selectedMapIdx = Math.min(selectedMapIdx, Math.max(0, mapList.size() - 1));
                ensureSelectionVisible();
                showStatus(res.message, !res.success);
                Sound.play(res.success ? Sound.Sfx.CONFIRM : Sound.Sfx.HURT);
            });
        });
    }

    private void finishWithOutcome(MapMakerController.Outcome outcome) {
        CompletableFuture<MapMakerController.Outcome> f = outcomeFuture;
        outcomeFuture = null;
        if (f != null && !f.isDone()) {
            f.complete(outcome);
        }
    }

    // ------------------------------------------------------------------
    // Render
    // ------------------------------------------------------------------

    @Override
    public void render(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, Theme.c(24, 9, 8), 0, GameCanvas.HEIGHT, Theme.c(58, 16, 10)));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);

        if (snap == null) {
            return;
        }

        drawTopBar(g);
        drawGridPanel(g);
        drawPalettePanel(g);
        drawStatusBar(g);

        if (modal == Modal.SAVE) {
            drawSaveModal(g);
        } else if (modal == Modal.LOAD) {
            drawLoadModal(g);
        } else if (modal == Modal.VALIDATION) {
            drawValidationModal(g);
        }
    }

    private void drawTopBar(Graphics2D g) {
        Art.panel(g, 16, 10, 928, 54, 18, 245);
        Art.outlinedText(g, "MAP MAKER", Art.font(24), 32, 44, -1,
                new GradientPaint(0, 20, Theme.c(255, 240, 120), 0, 44, Theme.c(255, 130, 30)), Art.OUTLINE, 5f);

        String nameText = snap.mapName + (snap.modified ? "*" : "");
        if (nameText.length() > 18) {
            nameText = nameText.substring(0, 17) + "...";
        }
        Art.outlinedText(g, nameText, Art.font(13), 186, 42, -1, Art.CREAM, Art.OUTLINE, 3f);

        for (Button btn : topButtons) {
            boolean hover = btn.id.equals(hoverButton) && modal == Modal.NONE;
            boolean isPlay = "play".equals(btn.id);
            Color top = isPlay && !snap.isValid() ? Theme.c(110, 62, 52) : btn.baseTop;
            Color bot = isPlay && !snap.isValid() ? Theme.c(70, 34, 28) : btn.baseBottom;
            drawSmallButton(g, btn.bounds, btn.label, top, bot, hover);
        }
    }

    private void drawSmallButton(Graphics2D g, Rectangle2D b, String label, Color top, Color bot, boolean hover) {
        Color t = hover ? Art.mix(top, Color.WHITE, 0.2) : top;
        Color bt = hover ? Art.mix(bot, Color.WHITE, 0.15) : bot;
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(b.getX(), b.getY() + 2, b.getWidth(), b.getHeight(), 12, 12));
        g.setColor(hover ? Theme.c(255, 230, 110) : Art.GOLD);
        g.fill(new RoundRectangle2D.Double(b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, 11, 11));
        g.setPaint(new GradientPaint(0, (float) b.getY(), t, 0, (float) (b.getY() + b.getHeight()), bt));
        g.fill(new RoundRectangle2D.Double(b.getX() + 3, b.getY() + 3, b.getWidth() - 6, b.getHeight() - 6, 9, 9));
        Art.outlinedText(g, label, Art.font(12), (float) b.getCenterX(), (float) (b.getCenterY() + 4), 0,
                Color.WHITE, Art.OUTLINE, 3f);
    }

    private void drawGridPanel(Graphics2D g) {
        Art.panel(g, 16, 74, 640, 468, 20, 245);

        // Nomor kolom (1..14) dan baris (1..10)
        Font coordFont = Art.font(11);
        for (int c = 0; c < MapDraft.COLS; c++) {
            Art.outlinedText(g, String.valueOf(c + 1), coordFont,
                    GRID_X + c * CELL + CELL / 2f, GRID_Y - 8, 0, Theme.c(255, 225, 175), Art.OUTLINE, 2f);
        }
        for (int r = 0; r < MapDraft.ROWS; r++) {
            Art.outlinedText(g, String.valueOf(r + 1), coordFont,
                    GRID_X - 14, GRID_Y + r * CELL + CELL / 2f + 4, 0, Theme.c(255, 225, 175), Art.OUTLINE, 2f);
        }

        BufferedImage floorImg = Art.scaled("stone", CELL, CELL);
        for (int r = 0; r < MapDraft.ROWS; r++) {
            for (int c = 0; c < MapDraft.COLS; c++) {
                int x = GRID_X + c * CELL;
                int y = GRID_Y + r * CELL;
                if (floorImg != null) {
                    g.drawImage(floorImg, x, y, null);
                } else {
                    g.setColor(Theme.c(78, 52, 46));
                    g.fillRect(x, y, CELL, CELL);
                }

                char sym = snap.grid[r][c];
                drawCellSymbol(g, sym, x, y, CELL);

                // Garis grid halus
                g.setColor(Theme.c(255, 220, 180, 42));
                g.drawRect(x, y, CELL, CELL);

                // Sorotan merah berkedip bila target (E/B/X) tidak terjangkau dari Player
                if (snap.unreachableTargets.contains(new Position(c, r))) {
                    int alpha = (int) (130 + 90 * Math.sin(time * 7));
                    g.setColor(new Color(255, 50, 50, Math.max(0, Math.min(255, alpha))));
                    g.setStroke(new BasicStroke(3f));
                    g.drawRect(x + 2, y + 2, CELL - 4, CELL - 4);
                    g.setStroke(new BasicStroke(1f));
                }
            }
        }

        // Bingkai kursor keyboard & hover mouse
        if (modal == Modal.NONE) {
            int cx = GRID_X + cursorCol * CELL;
            int cy = GRID_Y + cursorRow * CELL;
            g.setColor(Theme.c(255, 235, 90, 220));
            g.setStroke(new BasicStroke(2.5f));
            g.drawRect(cx + 1, cy + 1, CELL - 2, CELL - 2);
            g.setStroke(new BasicStroke(1f));

            if (hoverRow >= 0 && hoverCol >= 0) {
                int hx = GRID_X + hoverCol * CELL;
                int hy = GRID_Y + hoverRow * CELL;
                g.setColor(Theme.c(255, 255, 255, 60));
                g.fillRect(hx + 1, hy + 1, CELL - 2, CELL - 2);
                g.setColor(Color.WHITE);
                g.drawRect(hx + 1, hy + 1, CELL - 2, CELL - 2);
            }
        }
    }

    private void drawCellSymbol(Graphics2D g, char sym, int x, int y, int size) {
        if (sym == '.') {
            return;
        }
        String sprite = spriteFor(sym);
        if (sym == 'H' || sym == '#' || sym == 'D' || sym == 'R' || sym == 'X') {
            BufferedImage img = sprite == null ? null : Art.scaled(sprite, size, size);
            if (img != null) {
                g.drawImage(img, x, y, null);
            } else {
                drawFallbackTile(g, sym, x, y, size);
            }
        } else {
            // Entitas / Power-Up digambar sedikit lebih kecil di tengah tile lantai
            int pad = Math.max(2, size / 10);
            int s = size - pad * 2;
            BufferedImage img = sprite == null ? null : Art.scaled(sprite, s, s);
            if (img != null) {
                g.drawImage(img, x + pad, y + pad, null);
            } else {
                drawFallbackTile(g, sym, x, y, size);
            }
        }

        // Lencana simbol kecil di sudut kanan bawah agar legenda tetap sangat jelas
        if (sym != '#' && sym != 'D' && sym != 'R') {
            Art.outlinedText(g, String.valueOf(sym), Art.font(11), x + size - 4, y + size - 4, 1,
                    Color.WHITE, Art.OUTLINE, 2.5f);
        }
    }

    private void drawFallbackTile(Graphics2D g, char sym, int x, int y, int size) {
        Color c;
        switch (sym) {
            case '#':
                c = Theme.c(95, 78, 74);
                break;
            case 'D':
                c = Theme.c(175, 92, 54);
                break;
            case 'R':
                c = Theme.c(130, 140, 165);
                break;
            case 'H':
                c = Theme.c(225, 78, 22);
                break;
            case 'P':
                c = Theme.c(70, 180, 255);
                break;
            case 'E':
                c = Theme.c(240, 110, 60);
                break;
            case 'B':
                c = Theme.c(210, 40, 60);
                break;
            case 'X':
                c = Theme.c(60, 210, 130);
                break;
            default:
                c = Theme.c(240, 195, 50);
                break;
        }
        g.setColor(c);
        g.fillRect(x + 2, y + 2, size - 4, size - 4);
        Art.outlinedText(g, String.valueOf(sym), Art.font(16), x + size / 2f, y + size / 2f + 6, 0,
                Color.WHITE, Art.OUTLINE, 3f);
    }

    private static String spriteFor(char sym) {
        switch (sym) {
            case '#':
                return "rock";
            case 'D':
                return "brick";
            case 'R':
                return "reinforced";
            case 'H':
                return "lava_dormant";
            case 'P':
                return "deeper";
            case 'E':
                return "slime";
            case 'B':
                return "hades";
            case 'X':
                return "exit";
            case '+':
                return "pu_bomb";
            case 'f':
                return "fire";
            case 's':
                return "skate";
            case 'r':
                return "pu_remote";
            case 'h':
                return "pu_heart";
            default:
                return null;
        }
    }

    private void drawPalettePanel(Graphics2D g) {
        Art.panel(g, 666, 74, 278, 468, 20, 245);
        Art.outlinedText(g, "PALET RED MOUNTAIN", Art.font(16), 805, 100, 0, Art.GOLD, Art.OUTLINE, 4f);

        for (int i = 0; i < tools.length; i++) {
            MapDraft.Tool tool = tools[i];
            Rectangle2D b = paletteBounds[i];
            boolean selected = tool == selectedTool;
            boolean hover = i == hoverTool && modal == Modal.NONE;

            g.setColor(Art.OUTLINE);
            g.fill(new RoundRectangle2D.Double(b.getX(), b.getY() + 2, b.getWidth(), b.getHeight(), 12, 12));
            g.setColor(selected ? Theme.c(255, 225, 85) : hover ? Theme.c(210, 150, 70) : Theme.c(125, 76, 48));
            g.fill(new RoundRectangle2D.Double(b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, 11, 11));
            g.setPaint(new GradientPaint(0, (float) b.getY(),
                    selected ? Theme.c(165, 62, 28) : Theme.c(78, 36, 26),
                    0, (float) (b.getY() + b.getHeight()),
                    selected ? Theme.c(110, 32, 16) : Theme.c(46, 20, 16)));
            g.fill(new RoundRectangle2D.Double(b.getX() + 3, b.getY() + 3, b.getWidth() - 6, b.getHeight() - 6, 9, 9));

            int iconX = (int) b.getX() + 8;
            int iconY = (int) b.getY() + 7;
            if (tool == MapDraft.Tool.EMPTY) {
                BufferedImage stone = Art.scaled("stone", 30, 30);
                if (stone != null) {
                    g.drawImage(stone, iconX, iconY, null);
                }
            } else {
                drawCellSymbol(g, tool.getSymbol(), iconX, iconY, 30);
            }

            Art.outlinedText(g, tool.getShortLabel(), Art.font(13), (float) b.getX() + 44, (float) b.getY() + 21, -1,
                    selected ? Theme.c(255, 245, 160) : Art.CREAM, Art.OUTLINE, 3f);
            Art.outlinedText(g, "[" + tool.getSymbol() + "]", Art.font(11), (float) b.getX() + 44, (float) b.getY() + 36, -1,
                    Theme.c(255, 210, 155), Art.OUTLINE, 2f);
        }

        // Info alat aktif dan tips kontrol
        Art.panel(g, 678, 464, 254, 66, 12, 220);
        Art.outlinedText(g, selectedTool.getDescription(), Art.font(12), 805, 486, 0, Art.GOLD, Art.OUTLINE, 2.5f);
        Art.outlinedText(g, "Kiri/Drag: pasang   Kanan/Drag: hapus", Art.font(11), 805, 505, 0,
                Art.CREAM, Art.OUTLINE, 2f);
        Art.outlinedText(g, "WASD/Panah + Spasi: edit lewat keyboard", Art.font(10), 805, 521, 0,
                Theme.c(255, 220, 185, 210), Art.OUTLINE, 2f);
    }

    private void drawStatusBar(Graphics2D g) {
        Art.panel(g, 16, 550, 928, 110, 18, 245);

        // Baris lencana syarat Red Mountain
        double px = 30;
        double py = 562;
        px = drawBadge(g, px, py, "14x10", true) + 8;
        px = drawBadge(g, px, py, "P " + snap.playerCount + "/1", snap.playerCount == 1) + 8;
        px = drawBadge(g, px, py, "E " + snap.enemyCount + "/" + GameMap.EXPECTED_ENEMY_SPAWNS,
                snap.enemyCount == GameMap.EXPECTED_ENEMY_SPAWNS) + 8;
        px = drawBadge(g, px, py, "B " + snap.bossCount + "/1", snap.bossCount == 1) + 8;
        px = drawBadge(g, px, py, "X " + snap.exitCount + "/1", snap.exitCount == 1) + 8;
        px = drawBadge(g, px, py, "# " + snap.indestructibleCount, snap.indestructibleCount >= 1) + 8;
        px = drawBadge(g, px, py, "D " + snap.destructibleCount, snap.destructibleCount >= 1) + 8;
        px = drawBadge(g, px, py, "H " + snap.lavaCount, snap.lavaCount >= 1) + 8;
        px = drawBadge(g, px, py, "Jalur", snap.unreachableTargets.isEmpty() && snap.playerCount == 1) + 8;
        drawBadge(g, px, py, "PU " + snap.powerUpCount, true);

        // Baris pesan status / error validasi
        if (statusTimer > 0 && statusMessage != null) {
            Color c = statusIsError ? Theme.c(255, 130, 110) : Theme.c(135, 245, 165);
            Art.outlinedText(g, statusMessage, Art.font(15), 32, 622, -1, c, Art.OUTLINE, 3f);
            if (!snap.isValid()) {
                Art.outlinedText(g, "Validasi: " + snap.errors.get(0), Art.font(12), 32, 645, -1,
                        Theme.c(255, 200, 140), Art.OUTLINE, 2.5f);
            }
        } else if (snap.isValid()) {
            Art.outlinedText(g, "MAP VALID (F00.3, F07.1, F07.3.3) - Klik SIMPAN untuk menyimpan atau MAIN! untuk bermain.",
                    Art.font(14), 32, 626, -1, Theme.c(135, 245, 165), Art.OUTLINE, 3f);
            Art.outlinedText(g, "Semua musuh (5 E), Boss Hades (B), dan Exit (X) terjangkau dari Player (P), serta Lava Tile aktif.",
                    Art.font(12), 32, 647, -1, Art.CREAM, Art.OUTLINE, 2f);
        } else {
            String first = snap.errors.get(0);
            String extra = snap.errors.size() > 1 ? "  (+" + (snap.errors.size() - 1) + " masalah lain, klik VALIDASI)" : "";
            Art.outlinedText(g, "BELUM VALID: " + first + extra, Art.font(14), 32, 626, -1,
                    Theme.c(255, 140, 115), Art.OUTLINE, 3f);
            String second = snap.errors.size() > 1 ? snap.errors.get(1)
                    : "Perbaiki susunan grid atau klik DEFAULT untuk memuat template Red Mountain.";
            Art.outlinedText(g, second, Art.font(12), 32, 647, -1, Theme.c(255, 220, 180), Art.OUTLINE, 2f);
        }
    }

    private double drawBadge(Graphics2D g, double x, double y, String text, boolean ok) {
        Font f = Art.font(12);
        double w = Art.textWidth(g, text, f) + 22;
        double h = 26;
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 10, 10));
        g.setColor(ok ? Theme.c(38, 128, 66) : Theme.c(165, 42, 34));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 2, w - 4, h - 4, 8, 8));
        Art.outlinedText(g, text, f, (float) (x + w / 2), (float) (y + 18), 0, Color.WHITE, Art.OUTLINE, 2.5f);
        return x + w;
    }

    private void drawDimBackdrop(Graphics2D g) {
        g.setColor(Theme.c(0, 0, 0, 175));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
    }

    private void drawSaveModal(Graphics2D g) {
        drawDimBackdrop(g);
        Art.panel(g, 240, 215, 480, 248, 22, 250);
        Art.outlinedText(g, "SIMPAN MAP KUSTOM", Art.font(24), GameCanvas.WIDTH / 2f, 258, 0, Art.GOLD, Art.OUTLINE, 5f);
        Art.outlinedText(g, "Masukkan nama file (disimpan di config/custom/):", Art.font(13),
                GameCanvas.WIDTH / 2f, 286, 0, Art.CREAM, Art.OUTLINE, 3f);

        // Kotak input teks
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(284, 304, 392, 44, 12, 12));
        g.setColor(Theme.c(36, 18, 14));
        g.fill(new RoundRectangle2D.Double(287, 307, 386, 38, 10, 10));
        String typed = saveNameInput.toString();
        boolean blink = ((int) (time * 2.5)) % 2 == 0;
        Art.outlinedText(g, typed + (blink ? "_" : ""), Art.font(18), 300, 333, -1, Color.WHITE, Art.OUTLINE, 3f);

        String preview = typed.isEmpty() ? "(nama kosong)" : "config/custom/" + typed + ".txt";
        Art.outlinedText(g, preview, Art.font(12), GameCanvas.WIDTH / 2f, 372, 0,
                Theme.c(255, 225, 160), Art.OUTLINE, 2.5f);

        drawSmallButton(g, saveConfirmBtn, ioBusy ? "MENYIMPAN..." : "SIMPAN", Theme.c(52, 165, 82), Theme.c(26, 102, 48), false);
        drawSmallButton(g, saveCancelBtn, "BATAL", Theme.c(135, 58, 42), Theme.c(82, 30, 22), false);
    }

    private void drawLoadModal(Graphics2D g) {
        drawDimBackdrop(g);
        Art.panel(g, 206, 146, 548, 378, 22, 250);
        Art.outlinedText(g, "MUAT MAP", Art.font(24), GameCanvas.WIDTH / 2f, 186, 0, Art.GOLD, Art.OUTLINE, 5f);

        g.setColor(Theme.c(30, 14, 12));
        g.fill(new RoundRectangle2D.Double(loadListArea.getX() - 4, loadListArea.getY() - 4,
                loadListArea.getWidth() + 8, loadListArea.getHeight() + 8, 12, 12));

        if (mapList.isEmpty()) {
            Art.outlinedText(g, "Belum ada file map yang ditemukan.", Art.font(15),
                    GameCanvas.WIDTH / 2f, 320, 0, Art.CREAM, Art.OUTLINE, 3f);
        } else {
            int end = Math.min(mapList.size(), listScroll + VISIBLE_MAPS);
            for (int i = listScroll; i < end; i++) {
                MapStorage.MapEntry entry = mapList.get(i);
                int rowIdx = i - listScroll;
                double ry = loadListArea.getY() + rowIdx * 38;
                boolean sel = i == selectedMapIdx;
                g.setColor(sel ? Theme.c(165, 62, 28) : (rowIdx % 2 == 0 ? Theme.c(58, 26, 20) : Theme.c(46, 20, 16)));
                g.fill(new RoundRectangle2D.Double(loadListArea.getX(), ry + 2, loadListArea.getWidth(), 34, 8, 8));
                if (sel) {
                    g.setColor(Art.GOLD);
                    g.draw(new RoundRectangle2D.Double(loadListArea.getX(), ry + 2, loadListArea.getWidth(), 34, 8, 8));
                }
                Art.outlinedText(g, entry.displayName, Art.font(14), (float) loadListArea.getX() + 14,
                        (float) ry + 24, -1, sel ? Theme.c(255, 245, 165) : Art.CREAM, Art.OUTLINE, 3f);
                String tag = entry.builtIn ? "BAWAAN" : "KUSTOM";
                Art.outlinedText(g, tag, Art.font(11), (float) (loadListArea.getMaxX() - 14), (float) ry + 23, 1,
                        entry.builtIn ? Theme.c(160, 220, 255) : Theme.c(150, 245, 175), Art.OUTLINE, 2f);
            }
        }

        drawSmallButton(g, loadConfirmBtn, "MUAT", Theme.c(52, 165, 82), Theme.c(26, 102, 48), false);
        drawSmallButton(g, loadDeleteBtn, "HAPUS", Theme.c(185, 52, 36), Theme.c(118, 22, 18), false);
        drawSmallButton(g, loadCloseBtn, "TUTUP", Theme.c(110, 62, 48), Theme.c(64, 30, 22), false);
    }

    private void drawValidationModal(Graphics2D g) {
        drawDimBackdrop(g);
        Art.panel(g, 190, 156, 580, 362, 22, 250);
        Art.outlinedText(g, "HASIL VALIDASI MAP", Art.font(24), GameCanvas.WIDTH / 2f, 196, 0,
                Theme.c(255, 145, 115), Art.OUTLINE, 5f);
        Art.outlinedText(g, "Perbaiki pelanggaran aturan berikut sebelum menyimpan / bermain:", Art.font(13),
                GameCanvas.WIDTH / 2f, 222, 0, Art.CREAM, Art.OUTLINE, 3f);

        int maxShown = Math.min(7, validationDialogErrors.size());
        for (int i = 0; i < maxShown; i++) {
            String line = (i + 1) + ". " + validationDialogErrors.get(i);
            if (line.length() > 74) {
                line = line.substring(0, 71) + "...";
            }
            Art.outlinedText(g, line, Art.font(13), 216, 258 + i * 26, -1,
                    Theme.c(255, 225, 195), Art.OUTLINE, 2.5f);
        }
        if (validationDialogErrors.size() > maxShown) {
            Art.outlinedText(g, "... dan " + (validationDialogErrors.size() - maxShown) + " masalah lainnya.",
                    Art.font(12), 216, 258 + maxShown * 26, -1, Art.GOLD, Art.OUTLINE, 2f);
        }

        drawSmallButton(g, valCloseBtn, "MENGERTI", Theme.c(185, 58, 28), Theme.c(118, 26, 14), false);
    }
}
