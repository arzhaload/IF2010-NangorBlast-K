import java.nio.file.Files;
import java.nio.file.Path;
import powerup.PowerUpType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import bomb.NormalBomb;
import core.Direction;
import core.GameState;
import core.Position;
import enemy.Boss;
import enemy.NormalEnemy;
import engine.GameEngine;
import engine.MapMakerController;
import map.GameMap;
import map.InvalidMapException;
import map.LavaTile;
import map.MapDraft;
import map.MapStorage;
import player.Player;

/**
 * Uji otomatis Bonus B03 (Map Maker), validasi F00.3/F07.1/F07.3.3,
 * simpan/muat, serta integrasi alur permainan (WIN/LOSE, Boss Hades, LavaTile, Power-Up).
 */
public class MapMakerTest {
    private static int fail = 0;

    private static void check(boolean ok, String msg) {
        System.out.println((ok ? "PASS " : "FAIL ") + msg);
        if (!ok) {
            fail++;
        }
    }

    private static List<String> validCustomMap() {
        return Arrays.asList(
                "##############",
                "#P+fsrh.H...X#",
                "#..D..R.H.E..#",
                "#..#..#......#",
                "#.....#..E...#",
                "#..E..D......#",
                "#.....#..B...#",
                "#..#..#......#",
                "#E....H.....E#",
                "##############");
    }

    public static void main(String[] args) throws Exception {
        testDefaultRedMountainValid();
        testValidationRules();
        testDraftEditingAndStorage();
        testGameplayIntegrationLavaBossPowerUpsWinLoseRestart();

        System.out.println();
        System.out.println(fail == 0 ? "SEMUA UJI MAP MAKER LULUS" : fail + " UJI GAGAL");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void testDefaultRedMountainValid() {
        GameMap map = new GameMap();
        map.loadMap("config/red_mountain.txt", new Random(42));
        check(map.getCols() == 14 && map.getRows() == 10, "Default red_mountain.txt berukuran 14x10");
        check(map.getEnemySpawns().size() == 5, "Default red_mountain.txt memiliki 5 Normal Enemy");
        check(!map.getLavaTiles().isEmpty(), "Default red_mountain.txt memiliki Lava Tile");
        check(map.getPlayerSpawn() != null && map.getBossSpawn() != null && map.getExitPosition() != null,
                "Default red_mountain.txt memiliki P, B, dan X");
    }

    private static void testValidationRules() {
        // 1. Valid custom map with R, H, and all 5 power-ups passes
        List<String> validErrors = GameMap.validateLines(validCustomMap());
        check(validErrors.isEmpty(), "Map kustom valid (dengan R, H, dan Power-Up) lulus validasi");

        // 2. Dimensi salah
        List<String> wrongSize = new ArrayList<>(validCustomMap());
        wrongSize.remove(wrongSize.size() - 1);
        check(!GameMap.validateLines(wrongSize).isEmpty(), "Validasi menolak ukuran bukan 14x10");

        // 3. Tanpa Player (0 P)
        List<String> noPlayer = replaceChar(validCustomMap(), 'P', '.');
        check(hasErrorContaining(GameMap.validateLines(noPlayer), "Spawn Player 'P'"),
                "Validasi menolak jumlah Player != 1");

        // 4. Enemy hanya 4 (bukan 5)
        List<String> fourEnemies = replaceFirst(validCustomMap(), 'E', '.');
        check(hasErrorContaining(GameMap.validateLines(fourEnemies), "Normal Enemy 'E'"),
                "Validasi menolak jumlah Normal Enemy != 5");

        // 5. Tanpa Boss (0 B)
        List<String> noBoss = replaceChar(validCustomMap(), 'B', '.');
        check(hasErrorContaining(GameMap.validateLines(noBoss), "Spawn Boss 'B'"),
                "Validasi menolak jumlah Boss != 1");

        // 6. Tanpa Exit (0 X)
        List<String> noExit = replaceChar(validCustomMap(), 'X', '.');
        check(hasErrorContaining(GameMap.validateLines(noExit), "Pintu keluar 'X'"),
                "Validasi menolak jumlah Exit != 1");

        // 7. Tanpa Destructible Block (D)
        List<String> noDestructible = replaceChar(validCustomMap(), 'D', '.');
        check(hasErrorContaining(GameMap.validateLines(noDestructible), "Destructible Block"),
                "Validasi menolak map tanpa Destructible Block ('D')");

        // 8. Tanpa Lava Tile (H) -> mekanisme wajib Red Mountain (F07.1.4 & F07.3.3)
        List<String> noLava = replaceChar(validCustomMap(), 'H', '.');
        check(hasErrorContaining(GameMap.validateLines(noLava), "Lava Tile"),
                "Validasi menolak map Red Mountain tanpa Lava Tile ('H')");

        // 9. Normal Enemy terkurung dinding '#' (Boss dan Exit tetap terjangkau, tapi 1 E tidak terjangkau)
        List<String> trappedEnemy = Arrays.asList(
                "##############",
                "#P..D...H...X#",
                "#.##.##.H##E.#",
                "#...H...H....#",
                "###.###.###..#",
                "#DE.H...D....#",
                "#.##.###.##H.#",
                "#...HE...B###",
                "#E..D....H#E##",
                "##############");
        // perbaiki panjang baris 8 menjadi 14 karakter: "#...HE...B.###"
        List<String> trappedEnemy14 = Arrays.asList(
                "##############",
                "#P..D...H...X#",
                "#.##.##.H##E.#",
                "#...H...H....#",
                "###.###.###..#",
                "#DE.H...D....#",
                "#.##.###.##H.#",
                "#...HE...B.###",
                "#E..D....H#E##",
                "##############");
        List<String> trappedErrors = GameMap.validateLines(trappedEnemy14);
        check(hasErrorContaining(trappedErrors, "Normal Enemy tidak terjangkau"),
                "Validasi menolak Normal Enemy yang terkurung batu '#'");
        check(!GameMap.findUnreachableTargets(trappedEnemy14).isEmpty(),
                "findUnreachableTargets mendeteksi posisi target yang terkurung");

        // 10. Boss terkurung '#'
        List<String> trappedBoss = Arrays.asList(
                "##############",
                "#P..D...H...X#",
                "#.##.##.H##E.#",
                "#...H...H....#",
                "###.###.###..#",
                "#DE.H...D....#",
                "#.##.###.###.#",
                "#...HE..#B#..#",
                "#E..D...###.E#",
                "##############");
        check(hasErrorContaining(GameMap.validateLines(trappedBoss), "Boss"),
                "Validasi menolak Boss yang tidak terjangkau dari Player");

        // 11. Exit terkurung '#'
        List<String> trappedExit = Arrays.asList(
                "##############",
                "#P..D...H..#X#",
                "#.##.##.H####.",
                "#...H...H..E.#",
                "###.###.###..#",
                "#DE.H...D....#",
                "#.##.###.##H.#",
                "#...HE...B...#",
                "#E..D....H..E#",
                "##############");
        check(hasErrorContaining(GameMap.validateLines(trappedExit), "pintu keluar"),
                "Validasi menolak Exit yang tidak terjangkau dari Player");

        // 12. Simbol tidak dikenal ditolak saat loadFromLines
        List<String> badSym = replaceFirst(validCustomMap(), '.', 'Z');
        boolean threw = false;
        try {
            new GameMap().loadFromLines(badSym);
        } catch (InvalidMapException e) {
            threw = true;
        }
        check(threw, "GameMap.loadFromLines melempar InvalidMapException untuk simbol tak dikenal");
    }

    private static void testDraftEditingAndStorage() throws Exception {
        Path tmpConfig = Files.createTempDirectory("nangor-mapmaker-test");
        try {
            Files.copy(Path.of("config/red_mountain.txt"), tmpConfig.resolve("red_mountain.txt"));
            MapStorage storage = new MapStorage(tmpConfig);
            MapMakerController controller = new MapMakerController(storage);

            check(controller.validateCurrentMap().success, "Controller memulai dengan template Red Mountain valid");

            // Pindahkan Player lewat placeTool (singleton P berpindah otomatis)
            controller.placeTool(1, 2, MapDraft.Tool.PLAYER);
            MapDraft.Snapshot s1 = controller.getSnapshot();
            check(s1.playerCount == 1 && s1.grid[1][2] == 'P' && s1.grid[1][1] == '.',
                    "placeTool(PLAYER) memindahkan spawn Player tanpa menggandakan P");

            // Hapus Boss -> gagal simpan dan gagal main
            controller.eraseCell(7, 9);
            check(!controller.validateCurrentMap().success, "Menghapus Boss membuat map tidak valid");
            check(!controller.saveMap("invalid_map").success, "Simpan ditolak bila map belum valid");
            check(controller.preparePlayIfValid() == null, "Main ditolak bila map belum valid");

            // Pasang kembali Boss + tambah Power-Up Heart & Remote
            controller.placeTool(7, 9, MapDraft.Tool.BOSS);
            controller.placeTool(1, 3, MapDraft.Tool.PU_HEART);
            controller.placeTool(2, 1, MapDraft.Tool.PU_REMOTE);
            check(controller.validateCurrentMap().success, "Map valid kembali setelah Boss dipasang");

            // Simpan & Muat kembali
            MapMakerController.ActionResult saveRes = controller.saveMap("arena uji 01");
            check(saveRes.success && saveRes.savedPath != null && Files.isRegularFile(saveRes.savedPath),
                    "Simpan map valid berhasil menulis file di config/custom/");

            List<MapStorage.MapEntry> entries = controller.listMaps();
            check(entries.size() == 2, "Daftar map menampilkan red_mountain bawaan + 1 map kustom");

            controller.resetToBlankTemplate();
            check(!controller.validateCurrentMap().success, "Template kosong belum valid sebelum dilengkapi");

            MapMakerController.ActionResult loadRes = controller.loadMapByInput("arena_uji_01");
            check(loadRes.success, "Muat kembali map kustom berhasil");
            MapDraft.Snapshot reloaded = controller.getSnapshot();
            check(reloaded.grid[1][3] == 'h' && reloaded.grid[2][1] == 'r',
                    "Power-Up yang disimpan ikut dimuat ulang dengan benar");

            // Hapus map kustom berhasil, map bawaan ditolak
            check(!controller.deleteCustomMap(tmpConfig.resolve("red_mountain.txt")).success,
                    "Map bawaan tidak boleh dihapus");
            check(controller.deleteCustomMap(saveRes.savedPath).success,
                    "Map kustom berhasil dihapus");
        } finally {
            // bersihkan folder sementara
            try (var walk = Files.walk(tmpConfig)) {
                walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (Exception ignored) {
                    }
                });
            }
        }
    }

    private static void testGameplayIntegrationLavaBossPowerUpsWinLoseRestart() {
        List<String> custom = validCustomMap();
        GameEngine engine = new GameEngine();
        engine.startNewGame(custom);

        check(engine.getGameState() == GameState.PLAYING, "Custom map langsung masuk GameState.PLAYING");
        check(engine.getNormalEnemies().size() == 5, "Custom map memunculkan 5 Normal Enemy");
        check(engine.getBoss() != null && engine.getBoss().isAlive(), "Custom map memunculkan Boss Hades hidup");
        check(engine.getPowerUps().size() == 5, "Custom map memuat 5 Power-Up awal (+, f, s, r, h)");

        // 1. Uji ambil Power-Up di custom map (baris 1: P+fsrh)
        Player p = engine.getPlayer();
        int initCap = p.getBombCapacity();
        int initRange = p.getBlastRange();
        double initSpeed = p.getSpeed();
        int initLives = p.getLives();
        for (int i = 0; i < 5; i++) {
            p.move(Direction.RIGHT, engine);
            engine.tick(0.3);
        }
        check(p.getBombCapacity() == initCap + 1, "Power-Up Bomb Up (+) berfungsi di custom map");
        check(p.getBlastRange() == initRange + 1, "Power-Up Fire Up (f) berfungsi di custom map");
        check(p.getSpeed() > initSpeed, "Power-Up Speed Up (s) berfungsi di custom map");
        check(p.isRemoteUnlocked(), "Power-Up Remote Detonator (r) membuka Remote Bomb di custom map");
        check(p.getLives() == initLives + 1, "Power-Up Heart (h) menambah nyawa di custom map");

        // 2. Uji siklus LavaTile (DORMANT 3s -> WARNING 1s -> ERUPTING 1s -> DORMANT) dan damage ke Player
        GameEngine lavaEngine = new GameEngine();
        lavaEngine.startNewGame(custom);
        lavaEngine.getNormalEnemies().clear();
        LavaTile lava = lavaEngine.getMap().getLavaTiles().get(0);
        check(lava.getState() == LavaTile.State.DORMANT, "LavaTile mulai dalam kondisi DORMANT");
        lavaEngine.getPlayer().setPosition(lava.getPosition());
        int livesBeforeLava = lavaEngine.getPlayer().getLives();
        // Majukan 3.1 detik -> WARNING
        for (int i = 0; i < 31; i++) {
            lavaEngine.tick(0.1);
        }
        check(lava.getState() == LavaTile.State.WARNING, "LavaTile masuk kondisi WARNING setelah 3 detik");
        check(lavaEngine.getPlayer().getLives() == livesBeforeLava, "Player tidak terkena damage saat WARNING");
        // Majukan 1.0 detik -> ERUPTING
        for (int i = 0; i < 10; i++) {
            lavaEngine.tick(0.1);
        }
        check(lava.getState() == LavaTile.State.ERUPTING, "LavaTile masuk kondisi ERUPTING setelah 1 detik WARNING");
        check(lavaEngine.getPlayer().getLives() == livesBeforeLava - 1,
                "Player kehilangan tepat 1 nyawa saat berdiri di LavaTile ERUPTING");
        // Majukan 1.1 detik -> kembali DORMANT
        for (int i = 0; i < 11; i++) {
            lavaEngine.tick(0.1);
        }
        check(lava.getState() == LavaTile.State.DORMANT, "LavaTile kembali DORMANT setelah erupsi selesai");

        // 3. Uji Boss Hades: kebal saat tidak rentan, menjadi rentan setelah Heavy Punch / Spin Attack, menerima damage saat rentan
        GameEngine bossEngine = new GameEngine();
        bossEngine.startNewGame(custom);
        bossEngine.getNormalEnemies().clear();
        Boss boss = bossEngine.getBoss();
        int initialBossHp = boss.getHealth();
        boss.takeDamage(2);
        check(boss.getHealth() == initialBossHp, "Boss Hades tidak menerima damage saat tidak rentan");

        // Tempatkan Player tepat di sebelah Boss agar Heavy Punch / Spin Attack terpilih
        Position nearBoss = boss.getPosition().move(Direction.LEFT, 1);
        bossEngine.getPlayer().setPosition(nearBoss);
        boolean sawVulnerable = false;
        for (int cycle = 0; cycle < 15 && !sawVulnerable; cycle++) {
            // Pastikan Player tetap hidup & di sebelah Boss saat pemilihan serangan
            if (!bossEngine.getPlayer().isAlive()) {
                break;
            }
            // Isi ulang nyawa supaya tes tidak gagal acak karena Player kehabisan nyawa
            while (bossEngine.getPlayer().getLives() < 3) {
                bossEngine.getPlayer().applyPowerUp(PowerUpType.HEART);
            }
            bossEngine.getPlayer().setPosition(nearBoss);
            boss.performAttack();
            for (int step = 0; step < 30; step++) {
                bossEngine.tick(0.1);
                if (boss.isVulnerable()) {
                    sawVulnerable = true;
                    break;
                }
            }
        }
        check(sawVulnerable, "Boss Hades memasuki fase vulnerable setelah Heavy Punch / Spin Attack");
        int hpBeforeHit = boss.getHealth();
        boss.takeDamage(2);
        check(boss.getHealth() == hpBeforeHit - 2, "Boss Hades menerima damage saat vulnerable");

        // 4. Uji WIN flow di custom map: kalahkan semua Normal Enemy + Boss, lalu masuk Exit 'X'
        GameEngine winEngine = new GameEngine();
        winEngine.startNewGame(custom);
        for (NormalEnemy e : new ArrayList<>(winEngine.getNormalEnemies())) {
            e.takeDamage(10);
        }
        // Buat Boss vulnerable lalu kalahkan
        Boss winBoss = winEngine.getBoss();
        Position besideBoss = winBoss.getPosition().move(Direction.LEFT, 1);
        for (int cycle = 0; cycle < 20 && winBoss.isAlive(); cycle++) {
            while (winEngine.getPlayer().getLives() < 3) {
                winEngine.getPlayer().applyPowerUp(PowerUpType.HEART);
            }
            winEngine.getPlayer().setPosition(besideBoss);
            winBoss.performAttack();
            for (int step = 0; step < 30; step++) {
                winEngine.tick(0.1);
                if (winBoss.isVulnerable()) {
                    // Pasang bom di sebelah Boss atau damage langsung saat vulnerable
                    winBoss.takeDamage(winBoss.getHealth());
                    break;
                }
            }
        }
        winEngine.tick(0.05);
        check(winEngine.getNormalEnemies().isEmpty() && !winBoss.isAlive(),
                "Seluruh Normal Enemy dan Boss Hades berhasil dikalahkan");
        check(winEngine.getGameState() == GameState.PLAYING,
                "Belum WIN sebelum Player mencapai pintu keluar 'X'");
        winEngine.getPlayer().setPosition(winEngine.getMap().getExitPosition());
        winEngine.tick(0.05);
        check(winEngine.getGameState() == GameState.WIN,
                "Mencapai Exit 'X' setelah semua musuh & Boss kalah menghasilkan GameState.WIN");

        // 5. Uji Restart (F00.4) mempertahankan custom map
        winEngine.restart();
        check(winEngine.getGameState() == GameState.PLAYING
                && winEngine.getNormalEnemies().size() == 5
                && winEngine.getBoss().isAlive()
                && winEngine.getPowerUps().size() == 5,
                "Restart mengulang custom map yang sama lengkap dengan musuh, Boss, dan Power-Up");

        // 6. Uji LOSE flow (timer habis & nyawa habis)
        GameEngine loseByTime = new GameEngine();
        loseByTime.startNewGame(custom);
        for (int i = 0; i < 3010 && loseByTime.getGameState() == GameState.PLAYING; i++) {
            loseByTime.tick(0.1);
        }
        check(loseByTime.getGameState() == GameState.LOSE,
                "Timer habis pada custom map menghasilkan GameState.LOSE");

        GameEngine loseByLives = new GameEngine();
        loseByLives.startNewGame(custom);
        Player lp = loseByLives.getPlayer();
        while (lp.isAlive()) {
            lp.takeDamage(1);
            // habiskan invulnerable 1.5 detik
            for (int i = 0; i < 16; i++) {
                loseByLives.tick(0.1);
            }
        }
        loseByLives.tick(0.05);
        check(loseByLives.getGameState() == GameState.LOSE,
                "Nyawa habis pada custom map menghasilkan GameState.LOSE");

        // 7. Pastikan ledakan bomb biasa menghancurkan Destructible Block pada custom map
        GameEngine bombEngine = new GameEngine();
        bombEngine.startNewGame(custom);
        bombEngine.getNormalEnemies().clear();
        Position besideD = new Position(2, 2); // D ada di (3, 2)
        bombEngine.getPlayer().setPosition(besideD);
        int blocksBefore = bombEngine.getBlocks().size();
        NormalBomb nb = new NormalBomb(besideD, bombEngine.getPlayer(), 1);
        bombEngine.addBomb(nb);
        bombEngine.getPlayer().setPosition(new Position(1, 1));
        for (int i = 0; i < 40; i++) {
            bombEngine.tick(0.1);
        }
        check(bombEngine.getBlocks().size() < blocksBefore,
                "Bomb meledak dan menghancurkan Destructible Block di custom map");
    }

    private static List<String> replaceChar(List<String> lines, char target, char replacement) {
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            out.add(line.replace(target, replacement));
        }
        return out;
    }

    private static List<String> replaceFirst(List<String> lines, char target, char replacement) {
        List<String> out = new ArrayList<>();
        boolean done = false;
        for (String line : lines) {
            int idx = done ? -1 : line.indexOf(target);
            if (idx >= 0) {
                out.add(line.substring(0, idx) + replacement + line.substring(idx + 1));
                done = true;
            } else {
                out.add(line);
            }
        }
        return out;
    }

    private static boolean hasErrorContaining(List<String> errors, String needle) {
        for (String err : errors) {
            if (err.toLowerCase().contains(needle.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
