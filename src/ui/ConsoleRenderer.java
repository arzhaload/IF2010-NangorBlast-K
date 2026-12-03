package ui;

import java.util.List;
import java.util.Optional;
import block.Block;
import bomb.Bomb;
import core.Position;
import core.Tile;
import engine.GameWorld;
import engine.MapMakerController;
import enemy.Boss;
import enemy.NormalEnemy;
import explosion.Explosion;
import map.GameMap;
import map.MapDraft;
import map.MapStorage;
import player.Player;
import powerup.PowerUp;
import util.Entities;

/**
 * Menampilkan menu, peta, dan HUD di terminal (F09.1, F09.3).
 * Urutan gambar dari paling atas: ledakan, Player, Boss, Normal Enemy, Bomb,
 * Power-Up, area serangan Boss, Block, lalu Tile.
 */
public class ConsoleRenderer implements Renderer {
    private static final String CLEAR = "\033[H\033[2J\033[3J";
    private static final String HOME = "\033[H";
    private static final String ERASE_LINE_END = "\033[K";
    private static final String ERASE_BELOW = "\033[J";

    private final boolean useAnsi;
    private final boolean realTimeInput;

    public ConsoleRenderer(boolean useAnsi) {
        this(useAnsi, false);
    }

    /**
     * @param realTimeInput true jika tombol terbaca langsung tanpa Enter (KeyboardInput),
     *                      false jika pemain harus mengetik perintah lalu menekan Enter
     */
    public ConsoleRenderer(boolean useAnsi, boolean realTimeInput) {
        this.useAnsi = useAnsi;
        this.realTimeInput = realTimeInput;
    }

    private void clearScreen() {
        if (useAnsi) {
            System.out.print(CLEAR);
        } else {
            System.out.println();
            System.out.println("------------------------------------------");
        }
    }

    @Override
    public void renderMenu() {
        printMenu(null);
    }

    @Override
    public void renderInvalidMenuChoice() {
        printMenu("Pilihan tidak valid. Masukkan 1, 2, 3, atau 4.");
    }

    private void printMenu(String message) {
        clearScreen();
        System.out.println("==========================================");
        System.out.println("   NANGOR BLAST - Red Mountain, Boss Hades");
        System.out.println("==========================================");
        System.out.println("  1. Start Game");
        System.out.println("  2. Map Maker");
        System.out.println("  3. How to Play");
        System.out.println("  4. Exit");
        System.out.println();
        if (message != null) {
            System.out.println(message);
        }
        System.out.print(realTimeInput ? "Tekan 1, 2, 3, atau 4: " : "Pilih menu (1/2/3/4) lalu tekan Enter: ");
        System.out.flush();
    }

    @Override
    public void renderHowToPlay() {
        clearScreen();
        System.out.println("=== HOW TO PLAY ===");
        System.out.println("Tujuan: kalahkan 5 Normal Enemy dan Boss Hades, lalu capai pintu keluar (X)");
        System.out.println("sebelum waktu 300 detik habis dan sebelum nyawa habis.");
        System.out.println();
        if (realTimeInput) {
            System.out.println("Tekan tombolnya langsung tanpa Enter. Tombol panah juga bisa dipakai untuk gerak.");
        } else {
            System.out.println("Ketik perintah lalu tekan Enter. Boleh beberapa huruf sekaligus, misalnya ddd.");
            System.out.println("(Mode terminal biasa. Jalankan lewat terminal sungguhan untuk kontrol real-time.)");
        }
        System.out.println("  w a s d  gerak atas, kiri, bawah, kanan");
        System.out.println("  b        pasang bomb (atau spasi)");
        System.out.println("  1 2 3    pilih bomb Normal, Pumped, Remote");
        System.out.println("  q        ledakkan Remote Bomb");
        System.out.println("  p        pause dan lanjut");
        System.out.println("  r        restart");
        System.out.println("  x        keluar ke menu");
        System.out.println();
        System.out.println("Hati-hati dengan Lava Tile. '!' artinya akan menyembur, '^' sedang menyembur.");
        System.out.println();
        System.out.print(realTimeInput ? "Tekan sembarang tombol untuk kembali ke menu..." : "Tekan Enter untuk kembali ke menu...");
        System.out.flush();
    }

    @Override
    public void render(GameWorld world) {
        String screen = buildScreen(world);
        if (useAnsi) {
            // Timpa frame lama dari pojok kiri atas, jangan hapus layar, supaya
            // tidak menumpuk di riwayat terminal dan tidak berkedip.
            System.out.print(HOME + screen.replace("\n", ERASE_LINE_END + "\n") + ERASE_BELOW);
        } else {
            clearScreen();
            System.out.print(screen);
        }
        System.out.flush();
    }

    @Override
    public void renderGameOver(GameWorld world) {
        clearScreen();
        StringBuilder sb = new StringBuilder();
        sb.append(buildScreen(world));
        sb.append('\n');
        switch (world.getGameState()) {
            case WIN:
                sb.append("*** KAMU MENANG! ***\n");
                break;
            case LOSE:
                sb.append("*** GAME OVER ***\n");
                break;
            default:
                break;
        }
        sb.append("Score akhir: ").append(world.getScore()).append('\n');
        sb.append(realTimeInput ? "Tekan sembarang tombol untuk kembali ke menu..." : "Tekan Enter untuk kembali ke menu...");
        System.out.print(sb);
        System.out.flush();
    }

    // ------------------------------------------------------------------
    // Bonus B03 - Map Maker (CLI)
    // ------------------------------------------------------------------

    @Override
    public MapMakerController.Outcome openMapMaker(MapMakerController controller, InputSource input)
            throws InterruptedException {
        return realTimeInput
                ? runRealTimeMapMaker(controller, input)
                : runLineMapMaker(controller, input);
    }

    private MapMakerController.Outcome runRealTimeMapMaker(MapMakerController controller, InputSource input)
            throws InterruptedException {
        int curR = 1;
        int curC = 1;
        MapDraft.Tool activeTool = MapDraft.Tool.DESTRUCTIBLE;
        String status = "Gunakan WASD/panah untuk geser kursor, Spasi untuk pasang, 0 hapus.";

        while (true) {
            printMapMakerScreen(controller.getSnapshot(), curR, curC, activeTool, status, true);
            String key = input.readLine();
            if (key == null) {
                return MapMakerController.Outcome.backToMenu();
            }
            if ("UP".equals(key) || "w".equalsIgnoreCase(key)) {
                curR = (curR + MapDraft.ROWS - 1) % MapDraft.ROWS;
                continue;
            }
            if ("DOWN".equals(key) || "s".equalsIgnoreCase(key)) {
                curR = (curR + 1) % MapDraft.ROWS;
                continue;
            }
            if ("LEFT".equals(key) || "a".equalsIgnoreCase(key)) {
                curC = (curC + MapDraft.COLS - 1) % MapDraft.COLS;
                continue;
            }
            if ("RIGHT".equals(key) || "d".equalsIgnoreCase(key)) {
                curC = (curC + 1) % MapDraft.COLS;
                continue;
            }
            if (" ".equals(key) || "\r".equals(key) || "\n".equals(key)) {
                controller.placeTool(curR, curC, activeTool);
                status = "Pasang '" + activeTool.getSymbol() + "' di (" + (curC + 1) + "," + (curR + 1) + ").";
                continue;
            }
            if ("0".equals(key) || "\b".equals(key) || "\u007f".equals(key)) {
                controller.eraseCell(curR, curC);
                status = "Hapus sel (" + (curC + 1) + "," + (curR + 1) + ").";
                continue;
            }
            if ("x".equalsIgnoreCase(key) || "ESC".equals(key)) {
                return MapMakerController.Outcome.backToMenu();
            }
            if ("v".equalsIgnoreCase(key)) {
                MapMakerController.ActionResult res = controller.validateCurrentMap();
                status = res.success ? res.message : "TIDAK VALID: " + String.join(" | ", res.errors);
                continue;
            }
            if ("t".equalsIgnoreCase(key)) {
                status = controller.loadDefaultTemplate().message;
                continue;
            }
            if ("c".equalsIgnoreCase(key)) {
                status = controller.resetToBlankTemplate().message;
                continue;
            }
            if ("g".equalsIgnoreCase(key)) {
                MapMakerController.Outcome outcome = controller.preparePlayIfValid();
                if (outcome != null) {
                    return outcome;
                }
                MapMakerController.ActionResult res = controller.validateCurrentMap();
                status = "TIDAK BISA MAIN: " + String.join(" | ", res.errors);
                continue;
            }
            if ("k".equalsIgnoreCase(key)) {
                String name = promptRawText(input, "Nama map untuk disimpan (Enter = " + controller.getMapName() + "): ",
                        controller.getMapName());
                if (name == null) {
                    status = "Simpan dibatalkan.";
                } else {
                    status = controller.saveMap(name).message;
                }
                continue;
            }
            if ("l".equalsIgnoreCase(key)) {
                status = promptRawLoad(controller, input);
                continue;
            }
            if (key.length() == 1) {
                char ch = key.charAt(0);
                MapDraft.Tool selected = toolFromCliHotkey(ch);
                if (selected != null) {
                    activeTool = selected;
                    status = "Alat aktif: " + selected.getDescription();
                }
            }
        }
    }

    private MapDraft.Tool toolFromCliHotkey(char ch) {
        switch (ch) {
            case '1':
                return MapDraft.Tool.INDESTRUCTIBLE;
            case '2':
                return MapDraft.Tool.DESTRUCTIBLE;
            case '3':
                return MapDraft.Tool.REINFORCED;
            case '4':
                return MapDraft.Tool.LAVA;
            case '5':
                return MapDraft.Tool.PLAYER;
            case '6':
                return MapDraft.Tool.ENEMY;
            case '7':
                return MapDraft.Tool.BOSS;
            case '8':
                return MapDraft.Tool.EXIT;
            case '9':
                return MapDraft.Tool.EMPTY;
            case '+':
            case 'f':
            case 'r':
            case 'h':
            case '.':
            case '#':
            case 'D':
            case 'R':
            case 'H':
            case 'P':
            case 'E':
            case 'B':
            case 'X':
                return MapDraft.Tool.fromSymbol(ch);
            case 'u':
                return MapDraft.Tool.PU_SPEED;
            default:
                return null;
        }
    }

    private String promptRawText(InputSource input, String prompt, String defaultValue) throws InterruptedException {
        StringBuilder sb = new StringBuilder();
        while (true) {
            System.out.print("\r\033[K" + prompt + sb);
            System.out.flush();
            String key = input.readLine();
            if (key == null || "ESC".equals(key)) {
                return null;
            }
            if ("\r".equals(key) || "\n".equals(key)) {
                return sb.length() == 0 ? defaultValue : sb.toString();
            }
            if ("\b".equals(key) || "\u007f".equals(key)) {
                if (sb.length() > 0) {
                    sb.deleteCharAt(sb.length() - 1);
                }
            } else if (key.length() == 1 && sb.length() < 28) {
                char c = key.charAt(0);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '-') {
                    sb.append(c);
                }
            }
        }
    }

    private String promptRawLoad(MapMakerController controller, InputSource input) throws InterruptedException {
        List<MapStorage.MapEntry> entries = controller.listMaps();
        clearScreen();
        System.out.println("=== MUAT MAP (Red Mountain) ===");
        if (entries.isEmpty()) {
            System.out.println("Belum ada map tersimpan. Tekan sembarang tombol...");
            input.readLine();
            return "Tidak ada file map.";
        }
        int limit = Math.min(9, entries.size());
        for (int i = 0; i < limit; i++) {
            System.out.println("  " + (i + 1) + ". " + entries.get(i).displayName);
        }
        System.out.print("Pilih nomor (1-" + limit + ") atau ESC untuk batal: ");
        System.out.flush();
        String key = input.readLine();
        if (key == null || "ESC".equals(key)) {
            return "Muat map dibatalkan.";
        }
        if (key.length() == 1 && key.charAt(0) >= '1' && key.charAt(0) <= ('0' + limit)) {
            return controller.loadMapFromPath(entries.get(key.charAt(0) - '1').path).message;
        }
        return "Pilihan map tidak valid.";
    }

    private MapMakerController.Outcome runLineMapMaker(MapMakerController controller, InputSource input)
            throws InterruptedException {
        String status = "Ketik perintah (mis: 'set 3 2 H', 'validate', 'save arena1', 'load arena1', 'play', 'back').";
        while (true) {
            printMapMakerScreen(controller.getSnapshot(), -1, -1, null, status, false);
            String line = input.readLine();
            if (line == null) {
                return MapMakerController.Outcome.backToMenu();
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            String cmd = parts[0].toLowerCase();
            switch (cmd) {
                case "back":
                case "exit":
                case "x":
                    return MapMakerController.Outcome.backToMenu();
                case "play":
                case "main": {
                    MapMakerController.Outcome outcome = controller.preparePlayIfValid();
                    if (outcome != null) {
                        return outcome;
                    }
                    MapMakerController.ActionResult res = controller.validateCurrentMap();
                    status = "TIDAK BISA MAIN: " + String.join(" | ", res.errors);
                    break;
                }
                case "validate":
                case "v": {
                    MapMakerController.ActionResult res = controller.validateCurrentMap();
                    status = res.success ? res.message : "TIDAK VALID: " + String.join(" | ", res.errors);
                    break;
                }
                case "default":
                    status = controller.loadDefaultTemplate().message;
                    break;
                case "blank":
                case "kosong":
                    status = controller.resetToBlankTemplate().message;
                    break;
                case "save":
                case "simpan": {
                    String name = parts.length >= 2 ? parts[1] : controller.getMapName();
                    status = controller.saveMap(name).message;
                    break;
                }
                case "load":
                case "muat": {
                    if (parts.length < 2) {
                        status = "Format: load <nama_map_atau_path>";
                    } else {
                        status = controller.loadMapByInput(parts[1]).message;
                    }
                    break;
                }
                case "list": {
                    List<MapStorage.MapEntry> entries = controller.listMaps();
                    StringBuilder sb = new StringBuilder("Map tersedia: ");
                    for (int i = 0; i < entries.size(); i++) {
                        if (i > 0) {
                            sb.append(", ");
                        }
                        sb.append(entries.get(i).displayName);
                    }
                    status = entries.isEmpty() ? "Belum ada file map." : sb.toString();
                    break;
                }
                case "set": {
                    if (parts.length < 4 || parts[3].length() != 1) {
                        status = "Format: set <kolom 1-14> <baris 1-10> <simbol>";
                        break;
                    }
                    try {
                        int col = Integer.parseInt(parts[1]) - 1;
                        int row = Integer.parseInt(parts[2]) - 1;
                        char sym = parts[3].charAt(0);
                        MapDraft.Tool tool = MapDraft.Tool.fromSymbol(sym);
                        if (tool == null) {
                            status = "Simbol '" + sym + "' tidak didukung (pakai . # D R H P E B X + f s r h).";
                        } else {
                            controller.placeTool(row, col, tool);
                            status = "Pasang '" + sym + "' di kolom " + (col + 1) + ", baris " + (row + 1) + ".";
                        }
                    } catch (NumberFormatException | IndexOutOfBoundsException e) {
                        status = "Koordinat harus kolom 1-14 dan baris 1-10.";
                    }
                    break;
                }
                default:
                    status = "Perintah tidak dikenal. Pakai: set, validate, default, blank, save, load, list, play, back.";
                    break;
            }
        }
    }

    private void printMapMakerScreen(MapDraft.Snapshot snap, int curR, int curC, MapDraft.Tool activeTool,
            String status, boolean rawMode) {
        clearScreen();
        StringBuilder sb = new StringBuilder();
        sb.append("=== MAP MAKER (B03) - Red Mountain 14x10 ===\n");
        sb.append("Map: ").append(snap.mapName).append(snap.modified ? "*" : "");
        sb.append("   Status: ").append(snap.isValid() ? "VALID" : "BELUM VALID (" + snap.errors.size() + " masalah)");
        if (activeTool != null) {
            sb.append("   Alat: ").append(activeTool.getShortLabel()).append(" [").append(activeTool.getSymbol()).append(']');
        }
        sb.append('\n');
        sb.append("Syarat: P=").append(snap.playerCount).append("/1  E=").append(snap.enemyCount).append("/5")
                .append("  B=").append(snap.bossCount).append("/1  X=").append(snap.exitCount).append("/1")
                .append("  #=").append(snap.indestructibleCount).append("  D=").append(snap.destructibleCount)
                .append("  H=").append(snap.lavaCount).append("  PU=").append(snap.powerUpCount).append("\n\n");

        sb.append("     1 2 3 4 5 6 7 8 9 0 1 2 3 4\n");
        for (int r = 0; r < MapDraft.ROWS; r++) {
            sb.append(String.format(" %2d ", r + 1));
            for (int c = 0; c < MapDraft.COLS; c++) {
                char sym = snap.grid[r][c];
                if (r == curR && c == curC) {
                    sb.append('[').append(sym).append(']');
                } else {
                    sb.append(' ').append(sym);
                }
            }
            sb.append('\n');
        }
        sb.append('\n');
        if (!snap.isValid()) {
            sb.append("Validasi: ").append(snap.errors.get(0)).append('\n');
        }
        if (status != null && !status.isEmpty()) {
            sb.append("Info: ").append(status).append('\n');
        }
        if (rawMode) {
            sb.append("Alat: 1=# 2=D 3=R 4=H 5=P 6=E 7=B 8=X 9=. | PowerUp: + f u(Speed) r h\n");
            sb.append("Aksi: WASD/Panah kursor, Spasi pasang, 0 hapus, V validasi, T default, C kosong, K simpan, L muat, G main, X menu\n");
        } else {
            sb.append("Simbol: . # D R H P E B X + f s r h\n");
            sb.append("Perintah: set <kol> <bar> <sim>, validate, default, blank, save <nama>, load <nama>, list, play, back\n> ");
        }
        System.out.print(sb);
        System.out.flush();
    }

    /** Dipisah dari render() supaya bisa dites tanpa membaca System.out. */
    String buildScreen(GameWorld world) {
        StringBuilder sb = new StringBuilder();
        Player p = world.getPlayer();

        sb.append("=== NANGOR BLAST - Red Mountain ===\n");
        sb.append("Nyawa: ").append(p.getLives()).append('/').append(Player.MAX_LIVES);
        sb.append("   Score: ").append(world.getScore());
        sb.append("   Waktu: ").append(world.getTimer()).append(" detik");
        sb.append("   Status: ").append(world.getGameState()).append('\n');
        sb.append("Bomb dipilih: ").append(p.getSelectedBombType())
                .append(" (").append(p.getSelectedBombType().getSymbol()).append(")");
        sb.append("   Bomb aktif: ").append(p.getActiveBombs()).append('/').append(p.getBombCapacity());
        sb.append("   Range: ").append(p.getBlastRange());
        sb.append("   Speed: ").append(p.getSpeed());
        sb.append("   Remote: ").append(p.isRemoteUnlocked() ? "terbuka" : "terkunci");
        if (p.isInvulnerable()) {
            sb.append("   [KEBAL]");
        }
        sb.append("\n\n");

        GameMap map = world.getMap();
        for (int r = 0; r < map.getRows(); r++) {
            sb.append("  ");
            for (int c = 0; c < map.getCols(); c++) {
                sb.append(symbolAt(world, new Position(c, r))).append(' ');
            }
            sb.append('\n');
        }

        sb.append('\n');
        sb.append("Musuh tersisa: ").append(world.getNormalEnemies().size());
        sb.append("   ").append(bossStatus(world.getBoss()));
        sb.append('\n');
        if (world.getGameState() == core.GameState.PAUSED) {
            sb.append("*** PAUSE ***  p lanjut, r restart, x kembali ke menu\n");
        }
        sb.append("P=Player E=Enemy B=Boss #=Block keras D=Block hancur R=Block reinforced X=Exit\n");
        sb.append("H=Lava ('!' warning, '^' menyembur) o/O/@=Bomb *=Ledakan ~=Serangan Boss +,f,s,r,h=Power-Up\n");
        sb.append("Perintah: w/a/s/d gerak, b bomb, 1/2/3 pilih bomb, q detonasi, p pause, r restart, x keluar\n");
        if (!realTimeInput) {
            sb.append("> ");
        }
        return sb.toString();
    }

    private String bossStatus(Boss boss) {
        if (boss == null || !boss.isAlive()) {
            return "Boss Hades: kalah";
        }
        StringBuilder sb = new StringBuilder("Boss Hades: HP ");
        sb.append(boss.getHealth()).append('/').append(boss.getMaxHealth());
        sb.append(" (fase ").append(boss.getCurrentPhase()).append(")");
        if (boss.isVulnerable()) {
            sb.append(" [RENTAN]");
        } else if (boss.isWarning()) {
            sb.append(" [siap ").append(boss.getAttackPattern()).append("]");
        } else if (boss.isAttacking()) {
            sb.append(" [menyerang ").append(boss.getAttackPattern()).append("]");
        }
        return sb.toString();
    }

    private char symbolAt(GameWorld world, Position pos) {
        for (Explosion e : world.getExplosions()) {
            if (e.isActive() && e.getAffectedPositions().contains(pos)) {
                return e.getSymbol();
            }
        }
        Player p = world.getPlayer();
        if (p != null && p.isActive() && p.getPosition().equals(pos)) {
            return p.getSymbol();
        }
        Boss boss = world.getBoss();
        if (boss != null && boss.isAlive() && boss.getPosition().equals(pos)) {
            return boss.getSymbol();
        }
        Optional<NormalEnemy> enemy = Entities.findAt(world.getNormalEnemies(), pos, NormalEnemy::isAlive);
        if (enemy.isPresent()) {
            return enemy.get().getSymbol();
        }
        Optional<Bomb> bomb = Entities.findActiveAt(world.getBombs(), pos);
        if (bomb.isPresent()) {
            return bomb.get().getSymbol();
        }
        Optional<PowerUp> powerUp = Entities.findActiveAt(world.getPowerUps(), pos);
        if (powerUp.isPresent()) {
            return powerUp.get().getSymbol();
        }
        if (boss != null && boss.isAlive() && boss.getTargetTiles().contains(pos)) {
            if (boss.isWarning()) {
                return '!';
            }
            if (boss.isAttacking()) {
                return '~';
            }
        }
        Optional<Block> block = Entities.findActiveAt(world.getBlocks(), pos);
        if (block.isPresent()) {
            return block.get().getSymbol();
        }
        Tile t = world.getMap().getTile(pos.getY(), pos.getX());
        return t == null ? ' ' : t.getSymbol();
    }
}
