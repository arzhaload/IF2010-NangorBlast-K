package ui.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Efek visual kecil yang membuat aksi terasa "berbobot" (game feel / juice):
 * partikel (debu, serpihan, percikan, confetti) dan teks melayang seperti "+100".
 * Hanya dipakai di EDT.
 */
public class Fx {
    public static final int CIRCLE = 0;
    public static final int CHUNK = 1;
    public static final int SPARK = 2;

    private static final int MAX_PARTICLES = 600;

    private static final class Particle {
        double x, y, vx, vy, life, max, size, gravity, drag, spin, angle;
        Color color;
        int shape;
    }

    private static final class FloatText {
        String text;
        double x, y, life, max;
        Color color;
        int size;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<FloatText> texts = new ArrayList<>();
    private final Random random = new Random();

    /** Semburan n partikel dari titik (x, y) ke segala arah. */
    public void burst(double x, double y, int n, Color color, double speed, double size, double life,
            double gravity, int shape) {
        for (int i = 0; i < n && particles.size() < MAX_PARTICLES; i++) {
            Particle p = new Particle();
            double a = random.nextDouble() * Math.PI * 2;
            double v = speed * (0.35 + random.nextDouble() * 0.65);
            p.x = x;
            p.y = y;
            p.vx = Math.cos(a) * v;
            p.vy = Math.sin(a) * v - (gravity > 0 ? speed * 0.4 : 0);
            p.max = life * (0.6 + random.nextDouble() * 0.4);
            p.life = p.max;
            p.size = size * (0.6 + random.nextDouble() * 0.6);
            p.gravity = gravity;
            p.drag = 2.2;
            p.color = jitter(color);
            p.shape = shape;
            p.spin = (random.nextDouble() - 0.5) * 12;
            particles.add(p);
        }
    }

    /** Partikel yang naik pelan (bara api, kilau). */
    public void rise(double x, double y, Color color, double size, double life) {
        if (particles.size() >= MAX_PARTICLES) {
            return;
        }
        Particle p = new Particle();
        p.x = x + (random.nextDouble() - 0.5) * 20;
        p.y = y;
        p.vx = (random.nextDouble() - 0.5) * 20;
        p.vy = -30 - random.nextDouble() * 40;
        p.max = life;
        p.life = life;
        p.size = size;
        p.drag = 0.5;
        p.color = jitter(color);
        p.shape = CIRCLE;
        particles.add(p);
    }

    public void text(String text, double x, double y, Color color, int size) {
        FloatText t = new FloatText();
        t.text = text;
        t.x = x;
        t.y = y;
        t.max = 1.1;
        t.life = t.max;
        t.color = color;
        t.size = size;
        texts.add(t);
    }

    public void clear() {
        particles.clear();
        texts.clear();
    }

    public void update(double dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.life -= dt;
            if (p.life <= 0) {
                it.remove();
                continue;
            }
            p.vy += p.gravity * dt;
            double d = Math.max(0, 1 - p.drag * dt);
            p.vx *= d;
            p.vy *= d;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.angle += p.spin * dt;
        }
        Iterator<FloatText> ti = texts.iterator();
        while (ti.hasNext()) {
            FloatText t = ti.next();
            t.life -= dt;
            t.y -= 38 * dt;
            if (t.life <= 0) {
                ti.remove();
            }
        }
    }

    public void renderParticles(Graphics2D g) {
        for (Particle p : particles) {
            double k = p.life / p.max;
            g.setColor(Art.alpha(p.color, Math.min(1, k * 1.6)));
            double s = p.size * (p.shape == CHUNK ? 1 : (0.4 + 0.6 * k));
            switch (p.shape) {
                case CHUNK: {
                    java.awt.geom.AffineTransform old = g.getTransform();
                    g.translate(p.x, p.y);
                    g.rotate(p.angle);
                    g.fill(new Rectangle2D.Double(-s / 2, -s / 2, s, s));
                    g.setTransform(old);
                    break;
                }
                case SPARK:
                    g.setStroke(new BasicStroke((float) Math.max(1, s * 0.4), BasicStroke.CAP_ROUND,
                            BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Double(p.x, p.y, p.x - p.vx * 0.05, p.y - p.vy * 0.05));
                    g.setStroke(new BasicStroke(1f));
                    break;
                default:
                    g.fill(new Ellipse2D.Double(p.x - s / 2, p.y - s / 2, s, s));
                    break;
            }
        }
    }

    public void renderTexts(Graphics2D g) {
        for (FloatText t : texts) {
            double age = t.max - t.life;
            double pop = age < 0.15 ? Art.easeOutBack(age / 0.15) : 1;
            double a = Math.min(1, t.life / 0.35);
            Color fill = Art.alpha(t.color, a);
            Color outline = Art.alpha(Art.OUTLINE, a);
            Art.outlinedText(g, t.text, Art.font((int) Math.max(8, t.size * pop)), (float) t.x, (float) t.y, 0,
                    fill, outline, 4f);
        }
    }

    private Color jitter(Color c) {
        int d = 25;
        return new Color(clamp(c.getRed() + random.nextInt(d * 2) - d), clamp(c.getGreen() + random.nextInt(d * 2) - d),
                clamp(c.getBlue() + random.nextInt(d * 2) - d));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
