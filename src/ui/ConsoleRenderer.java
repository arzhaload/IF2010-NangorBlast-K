package ui;

import java.util.Optional;
import block.Block;
import bomb.Bomb;
import core.Position;
import core.Tile;
import engine.GameWorld;
import enemy.Boss;
import enemy.NormalEnemy;
import explosion.Explosion;
import map.GameMap;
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
        printMenu("Pilihan tidak valid. Masukkan 1, 2, atau 3.");
    }

    private void printMenu(String message) {
        clearScreen();
        System.out.println("==========================================");
        System.out.println("   NANGOR BLAST - Red Mountain, Boss Hades");
        System.out.println("==========================================");
        System.out.println("  1. Start Game");
        System.out.println("  2. How to Play");
        System.out.println("  3. Exit");
        System.out.println();
        if (message != null) {
            System.out.println(message);
        }
        System.out.print(realTimeInput ? "Tekan 1, 2, atau 3: " : "Pilih menu (1/2/3) lalu tekan Enter: ");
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
