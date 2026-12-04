package ui;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pemuat dan cache gambar dari folder assets. Nama sprite = path relatif tanpa
 * ".png", misalnya "06_boss" atau "player/walk_1".
 *
 * File yang tidak ada dibiarkan null supaya tampilan memakai warna cadangan.
 * Semua method aman dipanggil dari beberapa thread (EDT dan thread preload).
 */
public class Sprites {
    // Asset sumber 1024 px terlalu besar untuk disimpan semua; cukup 640 px
    private static final int MAX_ORIGINAL = 640;
    private static final String[] BASES = { "assets/", "../assets/" };

    private static final Map<String, BufferedImage> originals = new HashMap<>();
    private static final Map<String, BufferedImage> scaled = new HashMap<>();

    private static BufferedImage load(String name) {
        for (String base : BASES) {
            File f = new File(base + name + ".png");
            if (f.exists()) {
                try {
                    return shrink(ImageIO.read(f));
                } catch (Exception e) {
                    // file rusak: dianggap tidak ada
                }
            }
        }
        return null;
    }

    private static BufferedImage shrink(BufferedImage img) {
        if (img == null) return null;
        int longest = Math.max(img.getWidth(), img.getHeight());
        if (longest <= MAX_ORIGINAL) return img;
        double k = (double) MAX_ORIGINAL / longest;
        return scale(img, Math.max(1, (int) Math.round(img.getWidth() * k)),
                Math.max(1, (int) Math.round(img.getHeight() * k)));
    }

    private static synchronized BufferedImage original(String name) {
        if (!originals.containsKey(name)) {
            originals.put(name, load(name));
        }
        return originals.get(name);
    }

    /** Muat banyak sprite sekaligus secara paralel (dipanggil sekali saat start). */
    public static void preload(List<String> names) {
        names.parallelStream().forEach(n -> {
            boolean known;
            synchronized (Sprites.class) {
                known = originals.containsKey(n);
            }
            if (!known) {
                BufferedImage img = load(n);
                synchronized (Sprites.class) {
                    originals.putIfAbsent(n, img);
                }
            }
        });
    }

    public static boolean has(String name) {
        return original(name) != null;
    }

    /** Rasio lebar/tinggi asli sprite, atau 1.0 bila sprite tidak ada. */
    public static double aspect(String name) {
        BufferedImage src = original(name);
        return src == null ? 1.0 : (double) src.getWidth() / src.getHeight();
    }

    // Tile: ditarik persis ke w x h (untuk lantai dan block)
    public static BufferedImage stretch(String name, int w, int h) {
        return cached(name + "#S" + w + "x" + h, name, w, h, false);
    }

    // Sama seperti stretch, tetapi dicerminkan kiri-kanan
    public static BufferedImage stretchFlipped(String name, int w, int h) {
        return cached(name + "#X" + w + "x" + h, name, w, h, true);
    }

    // Karakter/item: dimuat ulang ke dalam kotak size x size tanpa mengubah rasio
    public static BufferedImage fit(String name, int size) {
        BufferedImage src = original(name);
        if (src == null) return null;
        double k = Math.min((double) size / src.getWidth(), (double) size / src.getHeight());
        int w = Math.max(1, (int) Math.round(src.getWidth() * k));
        int h = Math.max(1, (int) Math.round(src.getHeight() * k));
        return cached(name + "#F" + size, name, w, h, false);
    }

    /** Buang semua gambar hasil skala (dipanggil saat skala layar berubah). */
    static synchronized void clearScaled() {
        scaled.clear();
    }

    private static synchronized BufferedImage cached(String key, String name, int w, int h, boolean flip) {
        if (!scaled.containsKey(key)) {
            BufferedImage src = original(name);
            BufferedImage out = null;
            if (src != null) {
                out = scale(src, w, h);
                if (flip) out = mirror(out);
            }
            scaled.put(key, out);
        }
        return scaled.get(key);
    }

    private static BufferedImage mirror(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.drawImage(src, src.getWidth(), 0, -src.getWidth(), src.getHeight(), null);
        g2.dispose();
        return out;
    }

    // Dikecilkan bertahap (dibagi dua berulang) supaya hasilnya halus, bukan sekali lompat
    private static BufferedImage scale(BufferedImage src, int w, int h) {
        BufferedImage cur = src;
        while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= h) {
            cur = draw(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        }
        return draw(cur, w, h);
    }

    private static BufferedImage draw(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(src, 0, 0, w, h, null);
        g2.dispose();
        return out;
    }
}
