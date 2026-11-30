package map;

import core.Position;
import core.Tile;
import engine.GameWorld;
import engine.Tickable;
import player.Player;

/**
 * Lava khusus Red Mountain (simbol 'H', F07.3.3). Dapat dilalui, tetapi berulang
 * kali menjalankan siklus DORMANT, WARNING, ERUPTING, lalu kembali DORMANT.
 * Player yang berada di atasnya saat ERUPTING kehilangan satu nyawa.
 */
public class LavaTile extends Tile implements Tickable {
    public enum State {
        DORMANT, WARNING, ERUPTING
    }

    public static final double DORMANT_DURATION = 3.0;
    public static final double WARNING_DURATION = 1.0;
    // Lama erupsi tidak disebut di bahan yang kupegang, jadi ini asumsi. Sesuaikan dengan spesifikasi.
    public static final double ERUPTING_DURATION = 1.0;

    private State state;
    private double timer;
    // true jika erupsi saat ini sudah memberi damage, supaya maksimal satu kali per erupsi
    private boolean damagedThisEruption;

    public LavaTile(Position position) {
        super(position);
        reset();
    }

    // Kembali ke awal siklus (dipakai saat konstruksi)
    public final void reset() {
        this.state = State.DORMANT;
        this.timer = DORMANT_DURATION;
        this.damagedThisEruption = false;
    }

    @Override
    public void update(double dt, GameWorld world) {
        timer -= dt;
        // while, bukan if, supaya dt yang besar tetap melewati beberapa fase dengan benar
        while (timer <= 0) {
            advanceState();
        }

        if (state == State.ERUPTING && !damagedThisEruption) {
            Player player = world.getPlayer();
            if (player != null && player.isAlive() && player.getPosition().equals(position)) {
                player.takeDamage(1);
                damagedThisEruption = true;
            }
        }
    }

    // Pindah ke fase berikutnya dan bawa sisa waktu supaya siklus tidak melenceng
    private void advanceState() {
        switch (state) {
            case DORMANT:
                state = State.WARNING;
                timer += WARNING_DURATION;
                break;
            case WARNING:
                state = State.ERUPTING;
                timer += ERUPTING_DURATION;
                damagedThisEruption = false;
                break;
            case ERUPTING:
            default:
                state = State.DORMANT;
                timer += DORMANT_DURATION;
                break;
        }
    }

    public State getState() {
        return state;
    }

    // 'H' saat tenang, '!' saat peringatan, '^' saat meletus ('^' adalah pilihanku sendiri)
    @Override
    public char getSymbol() {
        switch (state) {
            case WARNING:
                return '!';
            case ERUPTING:
                return '^';
            case DORMANT:
            default:
                return 'H';
        }
    }
}
