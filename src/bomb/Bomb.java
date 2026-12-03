package bomb;

import core.Direction;
import core.Entity;
import core.Position;
import engine.GameWorld;
import engine.Tickable;
import explosion.Explosion;
import player.Player;
import util.Entities;

/**
 * Kelas abstrak dasar untuk seluruh jenis Bomb (F02 - Bomb).
 *
 * Bomb adalah `Tickable`: setiap tick game loop fuse-nya berkurang, dan saat
 * habis bomb berubah menjadi satu Explosion.
 */
public abstract class Bomb extends Entity implements Tickable {
    private final BombType type;
    private final Player owner;
    private double fuseTime;
    private final int blastRange;

    /** B02 - Bomb Kick: waktu yang dibutuhkan bomb untuk meluncur satu tile. */
    public static final double SLIDE_INTERVAL = 0.08;
    private Direction slideDirection; // null = bomb diam

    /** Nomor unik tiap bomb, supaya GUI tetap mengenali bomb yang sama walau posisinya pindah. */
    private static int nextId = 0;
    private final int id = ++nextId;
    private double slideTimer;

    public Bomb(Position position, BombType type, Player owner, double fuseTime, int blastRange) {
        super(position);
        this.type = type;
        this.owner = owner;
        this.fuseTime = fuseTime;
        this.blastRange = blastRange;
    }

    /**
     * Dipanggil game loop setiap tick. Bomb yang sudah meledak (active = false)
     * diabaikan sehingga tidak mungkin meledak dua kali (F02.3.8).
     */
    @Override
    public void update(double dt, GameWorld world) {
        if (!isActive()) {
            return;
        }
        fuseTime -= dt;
        if (isReadyToExplode()) {
            explode(world);
        } else if (isSliding()) {
            slide(dt, world);
        }
    }

    // ------------------------------------------------------------------
    // B02 - Bomb Kick
    // ------------------------------------------------------------------

    /**
     * Tendang bomb ke arah `dir`. Bomb mulai meluncur di tick yang sama dan terus
     * bergerak satu tile tiap SLIDE_INTERVAL sampai tile berikutnya terhalang.
     * Fuse tetap berjalan selama meluncur, jadi bomb bisa meledak di tengah jalan.
     *
     * @return true jika bomb benar-benar mulai meluncur
     */
    public boolean kick(Direction dir, GameWorld world) {
        if (!isActive() || isSliding() || dir == null || isReadyToExplode()) {
            return false;
        }
        if (isBlocked(world, getPosition().move(dir, 1))) {
            return false; // langsung menempel penghalang, tidak bisa ditendang ke sana
        }
        slideDirection = dir;
        slideTimer = 0; // langkah pertama terjadi pada update berikutnya
        return true;
    }

    private void slide(double dt, GameWorld world) {
        slideTimer -= dt;
        while (isSliding() && slideTimer <= 0) {
            Position next = getPosition().move(slideDirection, 1);
            if (isBlocked(world, next)) {
                stopSliding();
                return;
            }
            setPosition(next);
            slideTimer += SLIDE_INTERVAL;
        }
    }

    /**
     * Tile tujuan menghalangi bomb bila: di luar map / tidak walkable, ada Block,
     * ada Bomb aktif lain, Normal Enemy, Boss, atau Player. Power-Up dan lava tidak
     * menghalangi (bomb melintas di atasnya).
     */
    private boolean isBlocked(GameWorld world, Position pos) {
        if (world.getMap() == null) {
            return true;
        }
        core.Tile tile = world.getMap().getTile(pos.getY(), pos.getX());
        if (tile == null || !tile.isWalkable()) {
            return true;
        }
        if (Entities.existsAt(world.getBlocks(), pos, b -> b.isActive() && !b.isWalkable())) {
            return true;
        }
        if (Entities.existsAt(world.getBombs(), pos, b -> b != this && b.isActive())) {
            return true;
        }
        if (Entities.existsAt(world.getNormalEnemies(), pos, e -> e.isActive() && e.isAlive())) {
            return true;
        }
        if (world.getBoss() != null && world.getBoss().isActive() && world.getBoss().getPosition().equals(pos)) {
            return true;
        }
        Player p = world.getPlayer();
        return p != null && p.isAlive() && p.getPosition().equals(pos);
    }

    private void stopSliding() {
        slideDirection = null;
        slideTimer = 0;
    }

    public int getId() {
        return id;
    }

    public boolean isSliding() {
        return slideDirection != null;
    }

    public Direction getSlideDirection() {
        return slideDirection;
    }


    /**
     * Memicu bomb meledak pada tick berikutnya. Dipakai untuk chain reaction saat
     * terkena Explosion bomb lain (F02.3.7) dan untuk perintah DETONATE pada
     * RemoteBomb (F02.2.3.3). Sengaja tidak meledak langsung di sini supaya rantai
     * ledakan berjalan per tick dan tidak menumpuk rekursi.
     */
    public void triggerNow() {
        if (isActive()) {
            fuseTime = 0;
        }
    }

    // Ubah bomb menjadi satu Explosion di tile yang sama
    private void explode(GameWorld world) {
        setActive(false);
        world.addExplosion(new Explosion(getPosition(), blastRange, owner, type, getBossDamage()));
        // Kembalikan satu kapasitas bomb ke pemiliknya (F01.2.5.3)
        if (owner != null) {
            owner.onBombFinished();
        }
    }

    public boolean isReadyToExplode() {
        return fuseTime <= 0;
    }

    public abstract int getBossDamage();

    public abstract boolean canDestroyReinforcedBlock();

    public BombType getType() {
        return type;
    }

    public Player getOwner() {
        return owner;
    }

    public int getBlastRange() {
        return blastRange;
    }

    @Override
    public char getSymbol() {
        return type.getSymbol();
    }
}
