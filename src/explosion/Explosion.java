package explosion;

import block.Block;
import block.DestructibleBlock;
import block.IndestructibleBlock;
import bomb.Bomb;
import bomb.BombType;
import core.Direction;
import core.Entity;
import core.Position;
import core.Tile;
import enemy.Boss;
import enemy.NormalEnemy;
import engine.GameWorld;
import engine.Tickable;
import map.GameMap;
import player.Player;
import powerup.PowerUp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Representasi efek ledakan Bomb (F03 - Explosion).
 *
 * Satu Explosion dibuat oleh satu Bomb yang meledak. Pada tick pertamanya ia
 * menghitung area ledakan (tengah ditambah empat arah) dan menghancurkan block.
 * Selama 0,5 detik berikutnya setiap entitas di area itu terkena damage
 * maksimal satu kali per Explosion.
 */
public class Explosion extends Entity implements Tickable {
    public static final double DURATION = 0.5;
    // Damage ke Player dan Normal Enemy selalu 1. Boss mengikuti jenis bomb.
    private static final int DAMAGE = 1;

    private final int blastRange;
    private double duration;
    private final Player owner;
    // Jenis bomb asal ledakan, menentukan apakah Reinforced Block ikut hancur
    private final BombType sourceType;
    private final int bossDamage;

    // Tile yang terkena ledakan. Awalnya hanya tile tengah, dihitung penuh di tick pertama.
    private List<Position> affected;
    private boolean areaComputed;
    // Entitas yang sudah diproses, supaya tidak kena damage atau pemicu dua kali (F03.2.4)
    private final Set<Object> alreadyHit = Collections.newSetFromMap(new IdentityHashMap<>());

    // Constructor lama dipertahankan supaya kode lain tetap compile
    public Explosion(Position position, int blastRange, Player owner) {
        this(position, blastRange, owner, BombType.NORMAL, 1);
    }

    public Explosion(Position position, int blastRange, Player owner, BombType sourceType, int bossDamage) {
        super(position);
        this.blastRange = blastRange;
        this.duration = DURATION;
        this.owner = owner;
        this.sourceType = sourceType;
        this.bossDamage = bossDamage;
        this.affected = new ArrayList<>();
        this.affected.add(position);
        this.areaComputed = false;
    }

    @Override
    public void update(double dt, GameWorld world) {
        if (!isActive()) {
            return;
        }

        // Area dihitung sekali saja, di tick pertama
        if (!areaComputed) {
            affected = computeArea(world);
            areaComputed = true;
        }

        applyEffects(world);

        duration -= dt;
        if (isFinished()) {
            setActive(false);
        }
    }

    // ------------------------------------------------------------------
    // Penyebaran ledakan (F03.2.1 sampai F03.2.11)
    // ------------------------------------------------------------------

    /**
     * Sebarkan ledakan dari tile tengah ke empat arah sejauh blastRange. Setiap arah
     * berhenti saat keluar map, kena tile penghalang, atau kena Block.
     */
    private List<Position> computeArea(GameWorld world) {
        List<Position> area = new ArrayList<>();
        area.add(position); // tile tempat bomb berada selalu ikut

        GameMap map = world.getMap();
        for (Direction dir : Direction.values()) {
            for (int step = 1; step <= blastRange; step++) {
                Position p = position.move(dir, step);

                // Keluar dari map, arah ini selesai
                if (map != null && !p.isWithinBounds(map.getCols(), map.getRows())) {
                    break;
                }

                // Tile lingkungan yang menahan ledakan (bila ada)
                if (map != null) {
                    Tile tile = map.getTile(p.getY(), p.getX());
                    if (tile != null && tile.blocksExplosion()) {
                        break;
                    }
                }

                Block block = findActiveBlock(world, p);
                if (block == null) {
                    area.add(p); // tile kosong, ledakan terus menyebar
                    continue;
                }

                // Indestructible Block tidak masuk area dan menghentikan ledakan (F03.2.7)
                if (block instanceof IndestructibleBlock) {
                    break;
                }

                // Destructible atau Reinforced Block dihancurkan bila bisa, lalu ledakan berhenti di sini.
                // Tile block tidak menjadi bagian dari area Explosion (F03.2.9).
                if (block.canBeDestroyedBy(sourceType)) {
                    destroyBlock(world, block);
                }
                break;
            }
        }
        return area;
    }

    // Cari Block yang masih aktif di satu posisi
    private Block findActiveBlock(GameWorld world, Position p) {
        for (Block block : world.getBlocks()) {
            if (block.isActive() && block.getPosition().equals(p)) {
                return block;
            }
        }
        return null;
    }

    // Hancurkan block dan munculkan Power-Up yang tersimpan di dalamnya (F03.2.8, F06)
    private void destroyBlock(GameWorld world, Block block) {
        block.destroy();
        if (block instanceof DestructibleBlock) {
            PowerUp hidden = ((DestructibleBlock) block).getPowerUp();
            if (hidden != null) {
                hidden.setPosition(block.getPosition());
                hidden.setActive(true);
                world.getPowerUps().add(hidden);
            }
        }
    }

    // ------------------------------------------------------------------
    // Efek ke entitas di area ledakan (F03.2.4 sampai F03.2.6)
    // ------------------------------------------------------------------

    private void applyEffects(GameWorld world) {
        // Player, termasuk pemilik bomb sendiri. Invulnerable ditangani oleh Player.
        Player player = world.getPlayer();
        if (player != null && player.isActive() && isAffected(player) && alreadyHit.add(player)) {
            player.takeDamage(DAMAGE);
        }

        // Normal Enemy langsung terkena damage
        for (NormalEnemy enemy : world.getNormalEnemies()) {
            if (enemy.isActive() && isAffected(enemy) && alreadyHit.add(enemy)) {
                enemy.takeDamage(DAMAGE);
            }
        }

        // Boss terkena damage sesuai jenis bomb. Boss sendiri yang mengabaikannya saat tidak rentan.
        Boss boss = world.getBoss();
        if (boss != null && boss.isActive() && isAffected(boss) && alreadyHit.add(boss)) {
            boss.takeDamage(bossDamage);
        }

        // Bomb aktif lain ikut meledak berantai (F02.3.7). Tiap bomb hanya dipicu sekali,
        // dan bomb yang sudah meledak menjadi tidak aktif, jadi rantai pasti berhenti.
        for (Bomb bomb : world.getBombs()) {
            if (bomb.isActive() && isAffected(bomb) && alreadyHit.add(bomb)) {
                bomb.triggerNow();
            }
        }
        // Power-Up sengaja tidak disentuh karena tidak hancur oleh Explosion (F03.2.3)
    }

    private boolean isAffected(Entity entity) {
        return affected.contains(entity.getPosition());
    }

    // ------------------------------------------------------------------

    public boolean isFinished() {
        return duration <= 0;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public Player getOwner() {
        return owner;
    }

    // Daftar tile yang terkena ledakan, dipakai tampilan untuk menggambar '*'
    public List<Position> getAffectedPositions() {
        return Collections.unmodifiableList(new ArrayList<>(affected));
    }

    @Override
    public char getSymbol() {
        return '*';
    }
}
