package ui.gui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Efek suara dan musik untuk bonus GUI. Semua bunyi dibuat (disintesis) oleh kode
 * saat program mulai, jadi tidak ada file audio yang perlu dicek lisensinya.
 *
 * Satu thread "audio" mencampur musik dan efek lalu menulis ke speaker. Thread
 * lain cukup memanggil play() yang hanya memasukkan bunyi ke antrean, jadi EDT
 * tidak pernah tertahan. Kalau komputer tidak punya perangkat audio, Sound diam
 * saja dan game tetap jalan.
 */
public final class Sound {
    public enum Sfx {
        SELECT, CONFIRM, PLACE, EXPLODE, PICKUP, HURT, ENEMY_DOWN, BOSS_HIT, BOSS_DOWN, DOOR, WIN, LOSE, WARNING
    }

    public enum Music {
        NONE, TITLE, GAME
    }

    private static final int RATE = 22050;
    private static final int CHUNK = 256;
    private static final float MUSIC_VOLUME = 0.32f;
    private static final float SFX_VOLUME = 0.75f;

    private static final ConcurrentLinkedQueue<float[]> QUEUE = new ConcurrentLinkedQueue<>();
    private static float[][] sfx;
    private static float[] titleLoop;
    private static float[] gameLoop;
    private static volatile boolean started;
    private static volatile boolean available;
    private static volatile boolean muted;
    private static volatile Music music = Music.NONE;

    private Sound() {
    }

    /** Siapkan audio di thread terpisah supaya jendela tidak tertahan saat bunyi dibuat. */
    public static synchronized void init() {
        if (started) {
            return;
        }
        started = true;
        Thread t = new Thread(Sound::run, "audio");
        t.setDaemon(true);
        t.start();
    }

    public static void play(Sfx s) {
        if (available && !muted && sfx != null) {
            QUEUE.add(sfx[s.ordinal()]);
        }
    }

    public static void music(Music m) {
        music = m;
    }

    /** @return true bila sekarang dibisukan */
    public static boolean toggleMute() {
        muted = !muted;
        QUEUE.clear();
        return muted;
    }

    public static boolean isMuted() {
        return muted;
    }

    // ------------------------------------------------------------------
    // Thread audio: mencampur musik + efek, lalu menulis ke speaker
    // ------------------------------------------------------------------

    private static void run() {
        try {
            buildSounds();
            AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            line.open(format, CHUNK * 2 * 8);
            line.start();
            available = true;
            mixLoop(line);
        } catch (Throwable e) {
            available = false; // tidak ada perangkat audio: game tetap jalan tanpa suara
        }
    }

    private static void mixLoop(SourceDataLine line) {
        List<int[]> voicePos = new ArrayList<>();
        List<float[]> voices = new ArrayList<>();
        float[] mix = new float[CHUNK];
        byte[] out = new byte[CHUNK * 2];
        Music playing = Music.NONE;
        int musicPos = 0;
        float musicFade = 0;

        while (true) {
            float[] s;
            while ((s = QUEUE.poll()) != null) {
                if (voices.size() < 12) {
                    voices.add(s);
                    voicePos.add(new int[] { 0 });
                }
            }
            Music want = music;
            if (want != playing) {
                musicFade -= 0.08f; // pelankan musik lama dulu sebelum berganti
                if (musicFade <= 0) {
                    playing = want;
                    musicPos = 0;
                    musicFade = 0;
                }
            } else if (musicFade < 1) {
                musicFade = Math.min(1, musicFade + 0.02f);
            }
            float[] loop = playing == Music.TITLE ? titleLoop : playing == Music.GAME ? gameLoop : null;

            for (int i = 0; i < CHUNK; i++) {
                float v = 0;
                if (loop != null && !muted) {
                    v += loop[musicPos] * MUSIC_VOLUME * musicFade;
                    musicPos = (musicPos + 1) % loop.length;
                }
                mix[i] = v;
            }
            Iterator<float[]> vi = voices.iterator();
            Iterator<int[]> pi = voicePos.iterator();
            while (vi.hasNext()) {
                float[] data = vi.next();
                int[] pos = pi.next();
                for (int i = 0; i < CHUNK && pos[0] < data.length; i++) {
                    mix[i] += data[pos[0]++] * SFX_VOLUME;
                }
                if (pos[0] >= data.length) {
                    vi.remove();
                    pi.remove();
                }
            }
            for (int i = 0; i < CHUNK; i++) {
                float v = mix[i];
                v = v / (1 + Math.abs(v)) * 1.6f; // soft clip supaya tidak pecah saat banyak bunyi
                int sample = (int) (Math.max(-1, Math.min(1, v)) * 32000);
                out[i * 2] = (byte) sample;
                out[i * 2 + 1] = (byte) (sample >> 8);
            }
            line.write(out, 0, out.length);
        }
    }

    // ------------------------------------------------------------------
    // Sintesis bunyi
    // ------------------------------------------------------------------

    private static final Random RNG = new Random(7);
    private static final int SQUARE = 0;
    private static final int TRIANGLE = 1;
    private static final int SINE = 2;
    private static final int NOISE = 3;
    private static final int PULSE = 4;

    private static double freq(int midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    private static double wave(int type, double phase) {
        double p = phase - Math.floor(phase);
        switch (type) {
            case SQUARE:
                return p < 0.5 ? 0.6 : -0.6;
            case PULSE:
                return p < 0.25 ? 0.6 : -0.6;
            case TRIANGLE:
                return 4 * Math.abs(p - 0.5) - 1;
            case NOISE:
                return RNG.nextDouble() * 2 - 1;
            default:
                return Math.sin(p * Math.PI * 2);
        }
    }

    /** Nada dengan frekuensi meluncur f0 -> f1, attack singkat, lalu meluruh. */
    private static float[] tone(int type, double f0, double f1, double dur, double vol) {
        int n = (int) (dur * RATE);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double f = f0 + (f1 - f0) * t;
            phase += f / RATE;
            double env = Math.min(1, i / (RATE * 0.004)) * Math.pow(1 - t, 1.6);
            out[i] = (float) (wave(type, phase) * env * vol);
        }
        return out;
    }

    /** Derau dengan filter low-pass yang makin tertutup, cocok untuk ledakan. */
    private static float[] boom(double dur, double vol) {
        int n = (int) (dur * RATE);
        float[] out = new float[n];
        double lp = 0;
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double cutoff = 0.5 * Math.pow(1 - t, 2) + 0.02;
            lp += (RNG.nextDouble() * 2 - 1 - lp) * cutoff;
            phase += (90 - 50 * t) / RATE;
            double thump = Math.sin(phase * Math.PI * 2) * Math.pow(1 - t, 3);
            double env = Math.min(1, i / (RATE * 0.002)) * Math.pow(1 - t, 1.3);
            out[i] = (float) ((lp * 1.8 * env + thump * 0.9) * vol);
        }
        return out;
    }

    private static float[] concat(float[]... parts) {
        int n = 0;
        for (float[] p : parts) {
            n += p.length;
        }
        float[] out = new float[n];
        int at = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, out, at, p.length);
            at += p.length;
        }
        return out;
    }

    private static float[] layer(float[]... parts) {
        int n = 0;
        for (float[] p : parts) {
            n = Math.max(n, p.length);
        }
        float[] out = new float[n];
        for (float[] p : parts) {
            for (int i = 0; i < p.length; i++) {
                out[i] += p[i];
            }
        }
        return out;
    }

    private static float[] notes(int type, double noteDur, double vol, int... midi) {
        float[][] parts = new float[midi.length][];
        for (int i = 0; i < midi.length; i++) {
            double f = freq(midi[i]);
            parts[i] = tone(type, f, f, noteDur, vol);
        }
        return concat(parts);
    }

    private static void buildSounds() {
        sfx = new float[Sfx.values().length][];
        sfx[Sfx.SELECT.ordinal()] = norm(tone(SQUARE, 880, 990, 0.045, 1), 0.30);
        sfx[Sfx.CONFIRM.ordinal()] = norm(concat(tone(SQUARE, 660, 660, 0.05, 1), tone(SQUARE, 990, 990, 0.09, 1)), 0.38);
        sfx[Sfx.PLACE.ordinal()] = norm(layer(tone(SINE, 180, 70, 0.14, 0.8), tone(NOISE, 0, 0, 0.03, 0.25)), 0.6);
        sfx[Sfx.EXPLODE.ordinal()] = norm(boom(0.6, 1), 0.95);
        sfx[Sfx.PICKUP.ordinal()] = norm(notes(SQUARE, 0.05, 1, 72, 76, 79, 84, 88), 0.42);
        sfx[Sfx.HURT.ordinal()] = norm(layer(tone(SQUARE, 520, 140, 0.32, 0.3), tone(NOISE, 0, 0, 0.08, 0.2)), 0.6);
        sfx[Sfx.ENEMY_DOWN.ordinal()] = norm(layer(tone(TRIANGLE, 900, 180, 0.2, 0.5), tone(NOISE, 0, 0, 0.06, 0.25)),
                0.55);
        sfx[Sfx.BOSS_HIT.ordinal()] = norm(layer(tone(SQUARE, 220, 180, 0.18, 0.3), tone(SQUARE, 233, 190, 0.18, 0.25),
                tone(NOISE, 0, 0, 0.05, 0.3)), 0.7);
        sfx[Sfx.BOSS_DOWN.ordinal()] = norm(layer(boom(1.4, 0.9), tone(SQUARE, 400, 60, 1.2, 0.2)), 1.0);
        sfx[Sfx.DOOR.ordinal()] = norm(notes(TRIANGLE, 0.11, 1, 79, 84, 88, 91), 0.5);
        sfx[Sfx.WIN.ordinal()] = norm(layer(notes(SQUARE, 0.13, 0.25, 72, 76, 79, 84, 79, 84, 88, 88, 88),
                notes(TRIANGLE, 0.39, 0.45, 48, 55, 60)), 0.55);
        sfx[Sfx.LOSE.ordinal()] = norm(notes(SQUARE, 0.28, 1, 67, 66, 65, 64, 52), 0.45);
        sfx[Sfx.WARNING.ordinal()] = norm(concat(tone(PULSE, 1200, 1200, 0.06, 1), tone(PULSE, 900, 900, 0.06, 1)), 0.32);
        gameLoop = norm(buildGameMusic(), 0.8);
        titleLoop = norm(buildTitleMusic(), 0.8);
    }

    /** Samakan kerasnya bunyi: puncak gelombang diatur ke nilai peak. */
    private static float[] norm(float[] s, double peak) {
        float max = 0;
        for (float v : s) {
            max = Math.max(max, Math.abs(v));
        }
        if (max > 0) {
            float k = (float) (peak / max);
            for (int i = 0; i < s.length; i++) {
                s[i] *= k;
            }
        }
        return s;
    }

    /** Musik permainan: A minor, 150 BPM, bass + arpeggio + drum sederhana. */
    private static float[] buildGameMusic() {
        double eighth = 60.0 / 150 / 2;
        int[][] chords = { { 45, 57, 60, 64 }, { 41, 53, 57, 60 }, { 43, 55, 59, 62 }, { 40, 52, 56, 59 } };
        int steps = 8 * chords.length * 2;
        int stepLen = (int) (eighth * RATE);
        float[] out = new float[steps * stepLen];
        for (int s = 0; s < steps; s++) {
            int[] ch = chords[(s / 8) % chords.length];
            int at = s * stepLen;
            boolean second = s >= steps / 2;
            int bassNote = (s % 8 == 2 || s % 8 == 6) ? ch[0] + 12 : ch[0];
            add(out, at, tone(SQUARE, freq(bassNote), freq(bassNote), eighth * 0.9, 0.16));
            int[] arp = { ch[1], ch[2], ch[3], ch[2] };
            int lead = arp[s % 4] + 12 + (second && s % 8 >= 4 ? 12 : 0);
            add(out, at, tone(PULSE, freq(lead), freq(lead), eighth * 0.7, 0.07));
            if (s % 2 == 0) {
                add(out, at, tone(SINE, 110, 45, 0.09, s % 4 == 0 ? 0.55 : 0.3)); // kick
            } else {
                add(out, at, tone(NOISE, 0, 0, 0.025, 0.08)); // hi-hat
            }
        }
        return out;
    }

    /** Musik layar judul: lebih pelan dan misterius. */
    private static float[] buildTitleMusic() {
        double beat = 60.0 / 96;
        int[][] chords = { { 57, 60, 64 }, { 53, 57, 60 }, { 48, 52, 55 }, { 55, 59, 62 } };
        int barLen = (int) (beat * 4 * RATE);
        float[] out = new float[barLen * chords.length * 2];
        int[] melody = { 76, 74, 72, 71, 72, 69, 67, 71 };
        for (int bar = 0; bar < chords.length * 2; bar++) {
            int[] ch = chords[bar % chords.length];
            int at = bar * barLen;
            for (int note : ch) {
                add(out, at, tone(TRIANGLE, freq(note), freq(note), beat * 4, 0.09));
            }
            add(out, at, tone(SQUARE, freq(ch[0] - 24), freq(ch[0] - 24), beat * 3.5, 0.08));
            int m = melody[bar];
            add(out, at + (int) (beat * RATE), tone(PULSE, freq(m), freq(m), beat * 1.5, 0.06));
            add(out, at + (int) (beat * 2.5 * RATE), tone(PULSE, freq(m - 5), freq(m - 5), beat, 0.04));
        }
        return out;
    }

    private static void add(float[] dst, int at, float[] src) {
        for (int i = 0; i < src.length && at + i < dst.length; i++) {
            dst[at + i] += src[i];
        }
    }
}
