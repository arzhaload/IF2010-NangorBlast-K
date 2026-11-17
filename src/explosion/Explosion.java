package explosion;

import core.Entity;
import core.Position;
import player.Player;
import engine.Tickable;
import engine.GameWorld;

/**
 * Representasi efek ledakan Bomb (F03 - Explosion).
 */
public class Explosion extends Entity implements Tickable {
    private final int blastRange;
    private double duration;
    private final Player owner;

    public Explosion(Position position, int blastRange, Player owner) {
        super(position);
        this.blastRange = blastRange;
        this.duration = 0.5;
        this.owner = owner;
    }

    @Override
    public void update(double dt, GameWorld world) {
        duration -= dt;
        // TODO [Milestone 2 - F03.2 Perilaku dan Aturan Explosion]:
        // 1. Sebarkan area ledakan dari `position` ke 4 arah (UP, DOWN, LEFT, RIGHT)
        // sejauh `blastRange` serta tile tengah.
        // 2. Hentikan penyebaran pada arah tertentu jika mengenai:
        // - IndestructibleBlock ('#'): tile block TIDAK masuk area ledakan (F03.2.7).
        // - DestructibleBlock ('D'): hancurkan block (30% chance spawn PowerUp),
        // ledakan berhenti di tile tersebut (F03.2.8-9).
        // - ReinforcedBlock ('R'): hanya hancur jika berasal dari PumpedBomb; ledakan
        // tetap berhenti (F03.2.10-11).
        // 3. Berikan damage ke entitas yang berada di area ledakan (maksimal 1x per
        // aktivasi ledakan):
        // - Player (termasuk owner sendiri jika tidak invulnerable) -> kehilangan 1
        // nyawa (F03.2.4).
        // - NormalEnemy -> langsung terkena damage (F03.2.5).
        // - Boss -> terkena damage (1 untuk Normal/Remote, 2 untuk Pumped) jika sedang
        // rentan/vulnerable (F03.2.5).
        // - Bomb aktif lain -> langsung terpicu meledak / chain reaction (F02.3.7 &
        // F03.2.6).
        // - PowerUp TIDAK hancur terkena Explosion (F03.2.3).
        // 4. Jika isFinished() (duration <= 0), nonaktifkan Explosion
        // (setActive(false)).
    }

    public boolean isFinished() {
        return duration <= 0;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public Player getOwner() {
        return owner;
    }

    @Override
    public char getSymbol() {
        return '*';
    }
}
