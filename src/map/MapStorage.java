package map;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Penyimpanan dan pemuatan file map untuk Bonus B03 (Map Maker).
 *
 * Map kustom disimpan sebagai file teks polos (.txt) di folder config/custom/
 * dengan format 10 baris x 14 kolom yang langsung kompatibel dengan
 * {@link GameMap#loadMap(String)}. Tidak bergantung pada kelas UI/Swing.
 */
public class MapStorage {
    public static final String DEFAULT_MAP_RELATIVE = "config/red_mountain.txt";
    public static final String CUSTOM_DIR_RELATIVE = "config/custom";

    /** Metadata satu file map yang tersedia untuk dimuat di Map Maker. */
    public static final class MapEntry {
        public final String displayName;
        public final Path path;
        public final boolean builtIn;

        public MapEntry(String displayName, Path path, boolean builtIn) {
            this.displayName = displayName;
            this.path = path;
            this.builtIn = builtIn;
        }
    }

    private final Path configRoot;

    public MapStorage() {
        this(resolveConfigRoot());
    }

    /** Constructor dengan folder config khusus (memudahkan unit test terisolasi). */
    public MapStorage(Path configRoot) {
        this.configRoot = configRoot;
    }

    private static Path resolveConfigRoot() {
        Path direct = Paths.get("config");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = Paths.get("..", "config");
        if (Files.isDirectory(parent)) {
            return parent;
        }
        return direct;
    }

    public Path getDefaultMapPath() {
        return configRoot.resolve("red_mountain.txt");
    }

    public Path getCustomDir() {
        return configRoot.resolve("custom");
    }

    /** Baca template default Red Mountain (jatuh kembali ke bawaan bila file belum ada). */
    public List<String> loadDefaultLines() {
        Path def = getDefaultMapPath();
        if (Files.isRegularFile(def)) {
            try {
                return Files.readAllLines(def, StandardCharsets.UTF_8);
            } catch (IOException e) {
                // fallback ke layout bawaan di memori
            }
        }
        return MapDraft.defaultFallbackLines();
    }

    /**
     * Bersihkan nama file agar aman di semua OS (huruf, angka, '_', '-').
     *
     * @throws IllegalArgumentException jika nama kosong atau tidak punya karakter valid
     */
    public static String sanitizeName(String rawName) {
        if (rawName == null) {
            throw new IllegalArgumentException("Nama map tidak boleh kosong.");
        }
        String trimmed = rawName.trim();
        if (trimmed.toLowerCase().endsWith(".txt")) {
            trimmed = trimmed.substring(0, trimmed.length() - 4);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '-') {
                sb.append(ch);
            } else if (Character.isWhitespace(ch)) {
                sb.append('_');
            }
        }
        String clean = sb.toString().replaceAll("_+", "_").replaceAll("^_+|_+$", "");
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Nama map harus mengandung huruf atau angka.");
        }
        if (clean.length() > 32) {
            clean = clean.substring(0, 32);
        }
        return clean;
    }

    /** Simpan daftar baris map ke config/custom/<name>.txt. */
    public Path saveCustomMap(String rawName, List<String> lines) throws IOException {
        String safeName = sanitizeName(rawName);
        Path dir = getCustomDir();
        Files.createDirectories(dir);
        Path target = dir.resolve(safeName + ".txt");
        Files.write(target, lines, StandardCharsets.UTF_8);
        return target;
    }

    /** Baca file map dari path (atau nama di config/custom/ bila diberi nama pendek). */
    public List<String> loadLines(Path path) throws IOException {
        return Files.readAllLines(path, StandardCharsets.UTF_8);
    }

    /** Resolusi input pengguna: bisa berupa path penuh, nama di config/custom/, atau "default". */
    public Path resolveMapInput(String nameOrPath) {
        if (nameOrPath == null || nameOrPath.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama atau path map tidak boleh kosong.");
        }
        String s = nameOrPath.trim();
        if ("default".equalsIgnoreCase(s) || "red_mountain".equalsIgnoreCase(s)) {
            return getDefaultMapPath();
        }
        Path direct = Paths.get(s);
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        String withExt = s.toLowerCase().endsWith(".txt") ? s : s + ".txt";
        Path inCustom = getCustomDir().resolve(withExt);
        if (Files.isRegularFile(inCustom)) {
            return inCustom;
        }
        Path inConfig = configRoot.resolve(withExt);
        if (Files.isRegularFile(inConfig)) {
            return inConfig;
        }
        return inCustom;
    }

    /** Daftar seluruh map yang bisa dimuat: Red Mountain bawaan diikuti semua map kustom. */
    public List<MapEntry> listAvailableMaps() {
        List<MapEntry> result = new ArrayList<>();
        Path def = getDefaultMapPath();
        if (Files.isRegularFile(def)) {
            result.add(new MapEntry("red_mountain (Bawaan)", def, true));
        }
        Path dir = getCustomDir();
        if (Files.isDirectory(dir)) {
            List<Path> files = new ArrayList<>();
            try (Stream<Path> stream = Files.list(dir)) {
                stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".txt"))
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase()))
                        .forEach(files::add);
            } catch (IOException e) {
                // abaikan bila folder tidak dapat dibaca
            }
            for (Path file : files) {
                String fname = file.getFileName().toString();
                String label = fname.substring(0, fname.length() - 4);
                result.add(new MapEntry(label, file, false));
            }
        }
        return result;
    }

    /** Hapus map kustom (menolak menghapus map bawaan). */
    public boolean deleteCustomMap(Path path) throws IOException {
        if (path == null) {
            return false;
        }
        Path normalized = path.toAbsolutePath().normalize();
        Path customDir = getCustomDir().toAbsolutePath().normalize();
        if (!normalized.startsWith(customDir)) {
            return false;
        }
        return Files.deleteIfExists(normalized);
    }
}
