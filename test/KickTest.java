import bomb.*; import core.*; import engine.*; import player.Player;

/** Uji engine B02 Bomb Kick tanpa GUI. */
public class KickTest {
    static int fail = 0;
    static void check(boolean ok, String msg) { System.out.println((ok ? "PASS " : "FAIL ") + msg); if (!ok) fail++; }
    static boolean free(GameEngine g, Position p) {
        Tile t = g.getMap().getTile(p.getY(), p.getX());
        if (t == null || !t.isWalkable()) return false;
        for (var b : g.getBlocks()) if (b.isActive() && !b.isWalkable() && b.getPosition().equals(p)) return false;
        for (var e : g.getNormalEnemies()) if (e.isActive() && e.getPosition().equals(p)) return false;
        return g.getBoss() == null || !g.getBoss().getPosition().equals(p);
    }
    public static void main(String[] a) {
        GameEngine g = new GameEngine();
        g.startNewGame();
        Player pl = g.getPlayer();
        // cari tile + arah dengan lorong kosong terpanjang (supaya uji meluncur jauh)
        Position s = pl.getPosition(); Direction dir = null; int run = 0;
        for (int y = 0; y < g.getMap().getRows(); y++) for (int x = 0; x < g.getMap().getCols(); x++) {
            Position c = new Position(x, y);
            if (!free(g, c)) continue;
            for (Direction d : Direction.values()) {
                int n = 0; while (n < 20 && free(g, c.move(d, n + 1))) n++;
                if (n > run) { run = n; dir = d; s = c; }
            }
        }
        pl.setPosition(s);
        g.getNormalEnemies().clear(); // isolasi: musuh berkeliaran bisa masuk lorong
        System.out.println("start " + s.getX()+","+s.getY() + " arah " + dir + " ruang " + run + " tile");
        check(run >= 2, "ada ruang untuk uji");

        // 1) bomb di sebelah player, player melangkah ke arahnya -> bomb meluncur
        Bomb b = new NormalBomb(s.move(dir, 1), pl, 2);
        g.addBomb(b);
        boolean moved = pl.move(dir, g);
        check(!moved && pl.getPosition().equals(s), "player tidak ikut pindah saat menendang");
        check(b.isSliding(), "bomb mulai meluncur");
        double t = 0; int maxX = 0;
        while (b.isSliding() && t < 2.5) { g.tick(0.05); t += 0.05; }
        Position stop = b.getPosition();
        int dist = Math.abs(stop.getX() - s.getX()) + Math.abs(stop.getY() - s.getY());
        check(dist == run, "bomb berhenti tepat sebelum penghalang (jarak " + dist + " = ruang " + run + ")");
        check(b.isActive() && !b.isSliding(), "bomb diam dan masih aktif setelah berhenti, t=" + String.format("%.2f", t));
        check(!free(g, stop.move(dir, 1)) || stop.move(dir,1).equals(stop), "tile setelah bomb memang penghalang");

        // 2) bomb yang menempel penghalang tidak bisa ditendang lagi ke arah yang sama
        check(!b.kick(dir, g), "bomb yang menempel tembok tidak bisa ditendang ke arah itu");

        // 3) fuse tetap jalan: bomb meledak 3 detik setelah dipasang walau sempat meluncur
        while (b.isActive() && t < 5) { g.tick(0.05); t += 0.05; }
        check(!b.isActive() && Math.abs(t - 3.0) < 0.11, "fuse tetap berjalan, meledak di t=" + String.format("%.2f", t));
        boolean blastAtStop = false;
        for (var e : g.getExplosions()) if (e.getPosition().equals(stop)) blastAtStop = true;
        check(blastAtStop, "ledakan muncul di posisi akhir bomb, bukan posisi awal");

        // 4) bomb meluncur tidak menembus bomb lain dan meledakkan berantai
        GameEngine g2 = new GameEngine(); g2.startNewGame();
        Player p2 = g2.getPlayer(); p2.setPosition(s); g2.getNormalEnemies().clear();
        Bomb a1 = new NormalBomb(s.move(dir, 1), p2, 1);
        Bomb a2 = new RemoteBomb(s.move(dir, run), p2, 1);
        g2.addBomb(a1); g2.addBomb(a2);
        p2.move(dir, g2);
        for (int i = 0; i < 40 && a1.isSliding(); i++) g2.tick(0.05);
        check(a1.getPosition().equals(s.move(dir, run - 1)), "bomb berhenti di depan bomb lain " + a1.getPosition());
        for (int i = 0; i < 80 && a1.isActive(); i++) g2.tick(0.05);
        g2.tick(0.05);
        check(!a2.isActive(), "ledakan bomb tertendang memicu Remote Bomb secara berantai");

        // 5) bomb berhenti di depan Normal Enemy
        GameEngine g3 = new GameEngine(); g3.startNewGame();
        Player p3 = g3.getPlayer(); p3.setPosition(s);
        var en = g3.getNormalEnemies().isEmpty() ? null : g3.getNormalEnemies().get(0);
        if (en != null && run >= 3) {
            for (var e : g3.getNormalEnemies()) e.setPosition(new Position(-50, -50)); // singkirkan semua
            en.setPosition(s.move(dir, 3));
            Bomb c1 = new NormalBomb(s.move(dir, 1), p3, 1); g3.addBomb(c1);
            p3.move(dir, g3);
            for (int i = 0; i < 3 && c1.isSliding(); i++) { // musuh dibekukan: cek langsung lewat update bomb
                c1.update(0.05, g3); }
            check(c1.getPosition().equals(s.move(dir, 2)) && !c1.isSliding(), "bomb berhenti di depan Normal Enemy");
        }
        System.out.println(fail == 0 ? "SEMUA LULUS" : fail + " GAGAL");
    }
}
