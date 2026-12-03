package ui.gui;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Palet warna terpusat untuk seluruh GUI.
 *
 * Semua kode GUI membuat warna lewat {@link #c(int, int, int)} (bukan {@code new Color(...)}),
 * dengan nilai warna versi KLASIK (merah-emas) sebagai "kunci". Theme lalu menerjemahkan warna itu
 * ke palet yang sedang aktif. Jadi untuk ganti tampilan cukup ubah {@link #ACTIVE}.
 *
 * - CLASSIC: warna asli (tanpa perubahan).
 * - NEON: "Neon Malam" — latar indigo gelap, aksen cyan / magenta / ungu / kuning.
 *
 * Warna penting dipetakan manual (OVERRIDE). Warna lain dipetakan otomatis menurut hue
 * (lihat {@link #auto(int, int, int)}), supaya efek kecil (partikel, kilau) ikut konsisten.
 */
public final class Theme {

    public enum Palette { CLASSIC, NEON }

    /** Ganti ke Palette.CLASSIC untuk kembali ke tampilan merah-emas. */
    public static final Palette ACTIVE = Palette.CLASSIC;

    private static final Map<Integer, Color> OVERRIDE = new ConcurrentHashMap<>();
    private static final Map<Integer, Color> CACHE = new ConcurrentHashMap<>();

    private Theme() {
    }

    private static int key(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    private static void map(int r, int g, int b, int nr, int ng, int nb) {
        OVERRIDE.put(key(r, g, b), new Color(nr, ng, nb));
    }

    private static void keep(int r, int g, int b) {
        map(r, g, b, r, g, b);
    }

    static {
        // --- inti UI ---
        map(42, 18, 12, 10, 6, 24);          // OUTLINE
        map(255, 200, 40, 60, 240, 255);     // GOLD -> cyan
        map(255, 240, 215, 225, 235, 255);   // CREAM
        map(180, 120, 40, 190, 70, 255);     // bingkai panel -> ungu
        map(70, 32, 22, 30, 16, 60);         // isi panel atas
        map(40, 16, 12, 12, 8, 28);          // isi panel bawah
        // --- latar layar ---
        map(30, 10, 8, 8, 6, 22);
        map(70, 18, 8, 36, 12, 70);
        map(15, 3, 2, 4, 3, 14);
        map(50, 8, 2, 26, 8, 52);
        map(10, 4, 4, 6, 4, 16);
        // --- judul ---
        map(255, 250, 225, 255, 255, 255);
        map(255, 205, 120, 120, 240, 255);
        map(255, 240, 110, 255, 140, 230);
        map(255, 90, 10, 150, 40, 255);
        map(255, 250, 160, 255, 255, 255);
        map(255, 160, 20, 60, 240, 255);
        map(255, 150, 130, 255, 90, 200);
        map(255, 245, 140, 200, 255, 255);
        map(255, 120, 20, 60, 160, 255);
        map(255, 150, 120, 255, 120, 220);
        // --- tombol menu ---
        map(190, 50, 25, 70, 24, 140);
        map(255, 110, 50, 200, 70, 255);
        map(120, 25, 12, 26, 10, 64);
        map(180, 40, 18, 100, 24, 180);
        map(255, 225, 90, 255, 245, 120);
        map(255, 170, 40, 255, 60, 172);
        // --- HUD ---
        map(255, 214, 90, 120, 250, 255);    // timer
        map(210, 130, 20, 40, 130, 255);
        map(200, 40, 30, 255, 40, 120);      // timer bahaya
        map(120, 10, 10, 120, 10, 70);
        map(110, 70, 50, 60, 44, 110);       // slot bom
        map(60, 30, 22, 18, 12, 40);
        map(255, 245, 200, 225, 250, 255);
        map(90, 40, 30, 40, 24, 80);
        map(90, 30, 20, 40, 18, 80);
        map(255, 110, 60, 255, 60, 172);     // bar boss
        map(180, 20, 20, 130, 20, 120);
        map(50, 20, 20, 30, 10, 44);
        map(255, 240, 220, 230, 235, 255);
        map(255, 150, 90, 255, 100, 210);
        map(255, 90, 100, 255, 70, 170);     // hati
        map(190, 20, 40, 160, 20, 110);
        map(70, 40, 40, 40, 30, 72);
        // --- peringatan (tetap kuning neon) ---
        keep(255, 240, 60);
        keep(255, 230, 60);
        keep(255, 240, 80);
        keep(255, 230, 80);
        keep(255, 230, 90);
        map(255, 220, 90, 255, 240, 60);
        map(255, 220, 80, 255, 240, 60);
        map(255, 200, 60, 255, 240, 60);
        keep(255, 255, 200);
        // --- ledakan & api ---
        map(255, 210, 60, 255, 177, 60);
        map(255, 255, 235, 255, 255, 255);
        map(230, 50, 10, 200, 30, 140);
        map(255, 150, 20, 255, 90, 200);
        map(255, 235, 120, 255, 220, 250);
        map(255, 200, 80, 255, 120, 220);
        map(255, 80, 0, 255, 40, 160);       // cahaya bawah layar
        map(255, 60, 0, 255, 40, 160);
        map(255, 40, 0, 255, 40, 160);
        map(255, 140, 40, 255, 60, 172);     // bara judul
        map(255, 210, 90, 60, 240, 255);
        map(255, 120, 40, 140, 90, 255);     // partikel ambient
        map(170, 50, 0, 180, 20, 90);        // tepi lava
        map(255, 170, 60, 255, 90, 190);
        map(255, 140, 30, 255, 80, 200);     // ledakan bom
        // --- serpihan / asap ---
        map(170, 165, 185, 220, 228, 255);   // block baja (putih-perak)
        map(95, 105, 140, 255, 177, 60);     // block hancur (bata amber neon)
        map(90, 100, 140, 200, 140, 50);
        map(150, 70, 50, 138, 76, 255);       // batu (ungu)
        map(90, 70, 80, 60, 40, 110);
        map(110, 90, 90, 70, 50, 120);
        map(150, 130, 120, 90, 80, 150);
        map(200, 190, 170, 150, 150, 220);
        map(55, 45, 50, 14, 10, 32);         // tanah di bawah peta
        map(220, 20, 20, 255, 30, 110);      // vignette kena damage
    }

    public static Color c(int r, int g, int b) {
        return c(r, g, b, 255);
    }

    public static Color c(int r, int g, int b, int a) {
        a = Math.max(0, Math.min(255, a));
        if (ACTIVE == Palette.CLASSIC) {
            return new Color(r, g, b, a);
        }
        int k = key(r, g, b);
        Color m = OVERRIDE.get(k);
        if (m == null) {
            m = CACHE.computeIfAbsent(k, x -> auto(r, g, b));
        }
        return a == 255 ? m : new Color(m.getRed(), m.getGreen(), m.getBlue(), a);
    }

    /** Pemetaan otomatis ke palet neon menurut hue/saturasi/kecerahan. */
    private static Color auto(int r, int g, int b) {
        float[] hsb = Color.RGBtoHSB(r, g, b, null);
        float h = hsb[0], s = hsb[1], v = hsb[2];
        if (s < 0.18f) {                        // abu-abu: gelap -> indigo, terang -> putih kebiruan
            if (v < 0.4f) {
                return Color.getHSBColor(0.70f, 0.55f, Math.max(0.06f, v * 0.9f));
            }
            return Color.getHSBColor(0.66f, 0.10f, v);
        }
        boolean warm = h < 0.18f || h > 0.94f;
        if (warm && v < 0.5f) {                 // coklat gelap -> ungu gelap
            return Color.getHSBColor(0.74f, 0.65f, v);
        }
        if (h < 0.03f || h > 0.94f) {           // merah -> merah-magenta
            return Color.getHSBColor(0.95f, Math.max(s, 0.75f), v);
        }
        if (h < 0.10f) {                        // oranye -> magenta
            return Color.getHSBColor(0.91f, Math.max(s, 0.70f), v);
        }
        if (h < 0.18f) {                        // emas -> cyan
            return Color.getHSBColor(0.52f, Math.max(s, 0.70f), v);
        }
        return Color.getHSBColor(h, Math.min(1f, s * 1.15f), v); // hijau/biru/ungu: dipertajam
    }
}
