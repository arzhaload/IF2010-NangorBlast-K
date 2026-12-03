package engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import map.InvalidMapException;
import map.MapDraft;
import map.MapStorage;

/**
 * Controller untuk fitur Bonus B03 (Map Maker) dalam arsitektur MVC.
 *
 * Mengoordinasikan Model ({@link MapDraft}, {@link MapStorage}, {@link map.GameMap})
 * dan dipakai oleh View (GUI {@code MapMakerScreen} maupun CLI {@code ConsoleRenderer})
 * tanpa ketergantungan pada Swing/AWT. Seluruh akses state disinkronkan sehingga
 * aman dipanggil dari thread UI (EDT) maupun thread I/O latar belakang.
 */
public class MapMakerController {

    /** Hasil aksi validasi / simpan / muat / hapus yang dilaporkan ke View. */
    public static final class ActionResult {
        public final boolean success;
        public final String message;
        public final List<String> errors;
        public final Path savedPath;

        private ActionResult(boolean success, String message, List<String> errors, Path savedPath) {
            this.success = success;
            this.message = message;
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
            this.savedPath = savedPath;
        }

        public static ActionResult ok(String message) {
            return new ActionResult(true, message, Collections.emptyList(), null);
        }

        public static ActionResult ok(String message, Path path) {
            return new ActionResult(true, message, Collections.emptyList(), path);
        }

        public static ActionResult fail(String message) {
            return new ActionResult(false, message, Collections.singletonList(message), null);
        }

        public static ActionResult fail(String message, List<String> errors) {
            return new ActionResult(false, message, errors, null);
        }
    }

    /** Keputusan akhir pemain saat keluar dari layar Map Maker. */
    public static final class Outcome {
        public final boolean playRequested;
        public final List<String> mapLines;
        public final String mapName;

        private Outcome(boolean playRequested, List<String> mapLines, String mapName) {
            this.playRequested = playRequested;
            this.mapLines = mapLines == null ? null : Collections.unmodifiableList(new ArrayList<>(mapLines));
            this.mapName = mapName;
        }

        public static Outcome backToMenu() {
            return new Outcome(false, null, null);
        }

        public static Outcome playCustomMap(List<String> lines, String mapName) {
            return new Outcome(true, lines, mapName);
        }
    }

    private final MapDraft draft;
    private final MapStorage storage;

    public MapMakerController() {
        this(new MapStorage());
    }

    public MapMakerController(MapStorage storage) {
        this.storage = storage;
        this.draft = new MapDraft();
        loadDefaultTemplate();
    }

    public synchronized MapDraft.Snapshot getSnapshot() {
        return draft.snapshot();
    }

    public synchronized boolean placeTool(int row, int col, MapDraft.Tool tool) {
        return draft.placeTool(row, col, tool);
    }

    public synchronized boolean setCellRaw(int row, int col, char symbol) {
        return draft.setCell(row, col, symbol);
    }

    public synchronized boolean eraseCell(int row, int col) {
        return draft.eraseCell(row, col);
    }

    public synchronized void setMapName(String name) {
        draft.setMapName(name);
    }

    public synchronized String getMapName() {
        return draft.getMapName();
    }

    public synchronized List<String> getCurrentLines() {
        return draft.toLines();
    }

    public synchronized ActionResult loadDefaultTemplate() {
        List<String> lines = storage.loadDefaultLines();
        try {
            draft.resetToLines(lines, "custom_red_mountain", false);
            return ActionResult.ok("Template default Red Mountain dimuat.");
        } catch (InvalidMapException e) {
            draft.resetToLines(MapDraft.defaultFallbackLines(), "custom_red_mountain", false);
            return ActionResult.ok("Template bawaan Red Mountain dimuat.");
        }
    }

    public synchronized ActionResult resetToBlankTemplate() {
        draft.resetToBlank();
        return ActionResult.ok("Grid dikosongkan (dinding batu di tepi + Player).");
    }

    public synchronized ActionResult validateCurrentMap() {
        List<String> errors = draft.validate();
        if (errors.isEmpty()) {
            return ActionResult.ok("Map valid! Siap disimpan atau dimainkan.");
        }
        return ActionResult.fail(errors.get(0), errors);
    }

    /**
     * Siapkan Outcome untuk memainkan map saat ini; mengembalikan null jika map
     * tidak valid (pemanggil dapat memeriksa {@link #validateCurrentMap()}).
     */
    public synchronized Outcome preparePlayIfValid() {
        if (!draft.validate().isEmpty()) {
            return null;
        }
        return Outcome.playCustomMap(draft.toLines(), draft.getMapName());
    }

    /**
     * Validasi lalu simpan map ke config/custom/<nama>.txt.
     * Operasi penulisan disk dilakukan di luar lock agar tidak menahan thread lain.
     */
    public ActionResult saveMap(String rawName) {
        List<String> lines;
        String safeName;
        synchronized (this) {
            List<String> errors = draft.validate();
            if (!errors.isEmpty()) {
                return ActionResult.fail("Gagal menyimpan: map belum valid (" + errors.get(0) + ")", errors);
            }
            try {
                safeName = MapStorage.sanitizeName(rawName);
            } catch (IllegalArgumentException e) {
                return ActionResult.fail(e.getMessage());
            }
            lines = draft.toLines();
        }

        try {
            Path saved = storage.saveCustomMap(safeName, lines);
            synchronized (this) {
                draft.setMapName(safeName);
                draft.setModified(false);
            }
            return ActionResult.ok("Map tersimpan: " + saved.toString(), saved);
        } catch (IOException e) {
            return ActionResult.fail("Gagal menulis file map: " + e.getMessage());
        }
    }

    /** Muat daftar seluruh map yang tersedia (bawaan + config/custom/). */
    public List<MapStorage.MapEntry> listMaps() {
        return storage.listAvailableMaps();
    }

    /** Muat map dari path file yang dipilih. */
    public ActionResult loadMapFromPath(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return ActionResult.fail("File map tidak ditemukan" + (path == null ? "." : ": " + path));
        }
        List<String> lines;
        try {
            lines = storage.loadLines(path);
        } catch (IOException e) {
            return ActionResult.fail("File map tidak bisa dibaca: " + e.getMessage());
        }

        String fileName = path.getFileName().toString();
        String baseName = fileName.toLowerCase().endsWith(".txt")
                ? fileName.substring(0, fileName.length() - 4)
                : fileName;
        if ("red_mountain".equalsIgnoreCase(baseName)) {
            baseName = "custom_red_mountain";
        }

        synchronized (this) {
            try {
                draft.resetToLines(lines, baseName, false);
            } catch (InvalidMapException e) {
                return ActionResult.fail("Format file map tidak sesuai: " + e.getMessage());
            }
            List<String> errors = draft.validate();
            if (!errors.isEmpty()) {
                return ActionResult.fail("Map dimuat tetapi belum valid: " + errors.get(0), errors);
            }
            return ActionResult.ok("Map '" + fileName + "' berhasil dimuat.");
        }
    }

    /** Muat map berdasarkan nama pendek di config/custom/ atau path penuh. */
    public ActionResult loadMapByInput(String nameOrPath) {
        try {
            Path resolved = storage.resolveMapInput(nameOrPath);
            return loadMapFromPath(resolved);
        } catch (IllegalArgumentException e) {
            return ActionResult.fail(e.getMessage());
        }
    }

    /** Hapus map kustom (map bawaan tidak dapat dihapus). */
    public ActionResult deleteCustomMap(Path path) {
        try {
            boolean deleted = storage.deleteCustomMap(path);
            if (!deleted) {
                return ActionResult.fail("Map bawaan tidak bisa dihapus atau file tidak ditemukan.");
            }
            return ActionResult.ok("Map kustom dihapus: " + path.getFileName());
        } catch (IOException e) {
            return ActionResult.fail("Gagal menghapus map: " + e.getMessage());
        }
    }
}
