package ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Percikan bara api yang melayang naik, dipakai sebagai hiasan latar dan efek ledakan. */
public class Embers {
    private static class P {
        double x, y, vx, vy, life, max, size;
        Color color;
    }

    private final List<P> list = new ArrayList<>();
    private final Random rnd = new Random();
    private final int w, h;
    private final int ambientTarget;

    public Embers(int w, int h, int ambientTarget) {
        this.w = w;
        this.h = h;
        this.ambientTarget = ambientTarget;
        for (int i = 0; i < ambientTarget; i++) {
            P p = ambient();
            p.life = rnd.nextDouble() * p.max;
            list.add(p);
        }
    }

    private P ambient() {
        P p = new P();
        p.x = rnd.nextDouble() * w;
        p.y = h + 10;
        p.vx = (rnd.nextDouble() - 0.5) * 20;
        p.vy = -(25 + rnd.nextDouble() * 45);
        p.max = 4 + rnd.nextDouble() * 5;
        p.life = 0;
        p.size = 1.5 + rnd.nextDouble() * 3;
        p.color = rnd.nextBoolean() ? new Color(0xFF9A2E) : new Color(0xFFD25A);
        return p;
    }

    /** Semburan percikan di titik tertentu (ledakan, musuh kalah). */
    public void burst(double x, double y, int count, Color c, double speed) {
        for (int i = 0; i < count; i++) {
            P p = new P();
            double a = rnd.nextDouble() * Math.PI * 2;
            double s = speed * (0.35 + rnd.nextDouble() * 0.65);
            p.x = x;
            p.y = y;
            p.vx = Math.cos(a) * s;
            p.vy = Math.sin(a) * s - speed * 0.2;
            p.max = 0.45 + rnd.nextDouble() * 0.5;
            p.size = 2.5 + rnd.nextDouble() * 4;
            p.color = c;
            list.add(p);
        }
    }

    public void update(double dt) {
        for (int i = list.size() - 1; i >= 0; i--) {
            P p = list.get(i);
            p.life += dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            if (p.max < 2) p.vy += 260 * dt; // percikan ledakan jatuh pelan
            else p.vx += Math.sin(p.life * 3 + p.x) * 12 * dt;
            if (p.life >= p.max) {
                list.remove(i);
            }
        }
        int ambient = 0;
        for (P p : list) if (p.max >= 2) ambient++;
        while (ambient < ambientTarget) {
            list.add(ambient());
            ambient++;
        }
    }

    public void paint(Graphics2D g) {
        for (P p : list) {
            double k = 1 - p.life / p.max;
            int a = (int) Math.max(0, Math.min(255, 255 * k));
            g.setColor(new Color(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), a));
            double s = p.size * (0.4 + 0.6 * k);
            g.fill(new Ellipse2D.Double(p.x - s / 2, p.y - s / 2, s, s));
        }
    }
}
