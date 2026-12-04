package ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Efek suara sederhana yang dibangkitkan lewat kode (tidak butuh file audio).
 * Bila perangkat audio tidak tersedia, semua panggilan diam saja. Tombol M
 * menyalakan/mematikan suara.
 */
public final class Sound {
    private Sound() {
    }

    public enum Fx {
        TICK, CLICK, ERROR, READY, GO, BOMB_PLACE, EXPLODE, POWERUP, HURT, ENEMY_DEFEAT, BOSS_HIT, WIN, LOSE,
        LAVA_WARN, LAVA_ERUPT, BOSS_WARN
    }

    private static final float RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static final Map<Fx, byte[]> DATA = new EnumMap<>(Fx.class);
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sound");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger OPEN = new AtomicInteger();

    private static volatile boolean muted = false;
    private static volatile boolean available = true;

    public static boolean isMuted() {
        return muted;
    }

    public static void toggleMute() {
        muted = !muted;
    }

    public static void play(Fx fx) {
        if (muted || !available) return;
        POOL.execute(() -> {
            try {
                byte[] d = data(fx);
                if (OPEN.get() > 10) return;
                Clip clip = AudioSystem.getClip();
                clip.open(FORMAT, d, 0, d.length);
                OPEN.incrementAndGet();
                clip.addLineListener(e -> {
                    if (e.getType() == LineEvent.Type.STOP) {
                        clip.close();
                        OPEN.decrementAndGet();
                    }
                });
                clip.start();
            } catch (Throwable t) {
                // Tidak ada perangkat audio: matikan suara tanpa mengganggu permainan
                available = false;
            }
        });
    }

    private static synchronized byte[] data(Fx fx) {
        return DATA.computeIfAbsent(fx, Sound::build);
    }

    // ------------------------------------------------------------------
    // Sintesis
    // ------------------------------------------------------------------

    private static byte[] build(Fx fx) {
        switch (fx) {
            case TICK:
                return pcm(tone(900, 900, 0.04, 0, 0.22));
            case CLICK:
                return pcm(tone(520, 900, 0.09, 1, 0.25));
            case ERROR:
                return pcm(tone(160, 130, 0.14, 1, 0.3));
            case READY:
                return pcm(tone(440, 440, 0.18, 0, 0.35));
            case GO:
                return pcm(concat(tone(660, 660, 0.08, 0, 0.35), tone(990, 990, 0.3, 0, 0.35)));
            case BOMB_PLACE:
                return pcm(tone(190, 70, 0.2, 0, 0.5));
            case EXPLODE:
                return pcm(mix(noise(0.65, 0.55, 0.12), tone(110, 38, 0.65, 0, 0.55)));
            case POWERUP:
                return pcm(concat(tone(523, 523, 0.07, 1, 0.3), tone(659, 659, 0.07, 1, 0.3),
                        tone(784, 784, 0.07, 1, 0.3), tone(1047, 1047, 0.16, 1, 0.3)));
            case HURT:
                return pcm(tone(420, 110, 0.38, 2, 0.4));
            case ENEMY_DEFEAT:
                return pcm(concat(tone(420, 880, 0.12, 0, 0.4), tone(880, 880, 0.08, 0, 0.25)));
            case BOSS_HIT:
                return pcm(mix(noise(0.3, 0.4, 0.2), tone(240, 90, 0.3, 2, 0.4)));
            case WIN:
                return pcm(concat(tone(523, 523, 0.14, 1, 0.3), tone(659, 659, 0.14, 1, 0.3),
                        tone(784, 784, 0.14, 1, 0.3), tone(1047, 1047, 0.5, 1, 0.3)));
            case LOSE:
                return pcm(concat(tone(392, 392, 0.22, 3, 0.35), tone(330, 330, 0.22, 3, 0.35),
                        tone(262, 262, 0.22, 3, 0.35), tone(196, 150, 0.6, 3, 0.35)));
            case LAVA_WARN: // tiga bip makin tinggi: "awas, lava mau meletus"
                return pcm(concat(tone(700, 700, 0.12, 1, 0.3), silence(0.1), tone(820, 820, 0.12, 1, 0.3),
                        silence(0.1), tone(940, 940, 0.16, 1, 0.34)));
            case LAVA_ERUPT:
                return pcm(mix(noise(0.45, 0.5, 0.25), tone(150, 60, 0.45, 2, 0.3)));
            case BOSS_WARN: // sirene turun-naik
                return pcm(concat(tone(800, 420, 0.3, 2, 0.28), tone(420, 800, 0.3, 2, 0.28), tone(800, 420, 0.3, 2, 0.28)));
            default:
                return new byte[2];
        }
    }

    /** wave: 0 sinus, 1 persegi lembut, 2 gigi gergaji, 3 segitiga. */
    private static float[] tone(double f0, double f1, double dur, int wave, double vol) {
        int n = (int) (dur * RATE);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double p = (double) i / n;
            double f = f0 + (f1 - f0) * p;
            phase += 2 * Math.PI * f / RATE;
            double v;
            switch (wave) {
                case 1:
                    v = Math.tanh(3 * Math.sin(phase));
                    break;
                case 2:
                    v = 2 * ((phase / (2 * Math.PI)) % 1.0) - 1;
                    break;
                case 3:
                    v = 2 * Math.abs(2 * ((phase / (2 * Math.PI)) % 1.0) - 1) - 1;
                    break;
                default:
                    v = Math.sin(phase);
            }
            double attack = Math.min(1, i / (RATE * 0.004));
            double decay = Math.pow(1 - p, 1.4);
            out[i] = (float) (v * vol * attack * decay);
        }
        return out;
    }

    private static float[] silence(double dur) {
        return new float[(int) (dur * RATE)];
    }

    private static float[] noise(double dur, double vol, double smooth) {
        int n = (int) (dur * RATE);
        float[] out = new float[n];
        Random r = new Random(7);
        double lp = 0;
        for (int i = 0; i < n; i++) {
            double p = (double) i / n;
            lp += ((r.nextDouble() * 2 - 1) - lp) * smooth; // low-pass satu kutub
            out[i] = (float) (lp * 3.2 * vol * Math.pow(1 - p, 2.0));
        }
        return out;
    }

    private static float[] concat(float[]... parts) {
        int n = 0;
        for (float[] p : parts) n += p.length;
        float[] out = new float[n];
        int at = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, out, at, p.length);
            at += p.length;
        }
        return out;
    }

    private static float[] mix(float[] a, float[] b) {
        float[] out = new float[Math.max(a.length, b.length)];
        for (int i = 0; i < out.length; i++) {
            out[i] = (i < a.length ? a[i] : 0) + (i < b.length ? b[i] : 0);
        }
        return out;
    }

    private static byte[] pcm(float[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = (int) (Math.max(-1, Math.min(1, s[i])) * 32000);
            out[2 * i] = (byte) (v & 0xFF);
            out[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return out;
    }
}
