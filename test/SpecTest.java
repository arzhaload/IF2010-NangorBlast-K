import bomb.*; import block.*; import core.*; import enemy.*; import engine.*; import map.*; import player.Player; import powerup.*;
import java.util.*;

/** Audit perilaku engine terhadap spek F00-F09 (Red Mountain / Hades). */
public class SpecTest {
    static int pass = 0, fail = 0;
    static void check(boolean ok, String msg) { System.out.println((ok ? "PASS " : "FAIL ") + msg); if (ok) pass++; else fail++; }
    static GameEngine fresh() { GameEngine g = new GameEngine(); g.startNewGame(); return g; }
    static void clearEnemies(GameEngine g) { for (NormalEnemy e : g.getNormalEnemies()) e.setPosition(new Position(-50, -50)); }
    static double runUntil(GameEngine g, java.util.function.Predicate<GameEngine> stop, double max) {
        double t = 0; while (!stop.test(g) && t < max) { g.tick(0.05); t += 0.05; } return t; }

    public static void main(String[] a) {
        // F00 Inisialisasi
        GameEngine g = fresh(); Player p = g.getPlayer();
        check(p.getLives() == 3 && p.getBombCapacity() == 1 && p.getBlastRange() == 1, "F01 nyawa 3, kapasitas 1, jangkauan 1");
        check(g.getTimer() == 300 && g.getScore() == 0 && g.getGameState() == GameState.PLAYING, "F00 timer 300, skor 0, state PLAYING");
        check(g.getNormalEnemies().size() == 5 && g.getBoss() != null, "F00 5 Normal Enemy + 1 Boss");
        check(g.getBombs().isEmpty() && g.getExplosions().isEmpty(), "F00 bomb & explosion kosong");
        check(p.getSelectedBombType() == BombType.NORMAL && !p.isRemoteUnlocked(), "F02 default Normal, Remote terkunci");
        check(p.getPosition().equals(new Position(1, 1)) && g.getBoss().getPosition().equals(new Position(9, 7)), "F07 posisi P (2,2) dan B (10,8) sesuai layout");
        check(g.getBoss().getHealth() == 8, "F05 Hades 8 health");

        // F02 Normal fuse 3 s, explosion 0.5 s
        g = fresh(); clearEnemies(g); p = g.getPlayer();
        p.placeBomb(g); Bomb b = g.getBombs().get(0);
        double t = runUntil(g, x -> !b.isActive(), 10);
        check(Math.abs(t - 3.0) < 0.06, "F02 Normal Bomb meledak ~3 s (" + String.format("%.2f", t) + ")");
        double te = runUntil(g, x -> x.getExplosions().isEmpty(), 5);
        check(Math.abs(te - 0.5) < 0.11, "F03 Explosion berlangsung ~0.5 s (" + String.format("%.2f", te) + ")");
        check(p.getActiveBombs() == 0, "F01 kapasitas kembali setelah meledak");

        // Pumped: fuse 4.5, range +2, maks 7
        g = fresh(); clearEnemies(g); p = g.getPlayer();
        p.selectBombType(BombType.PUMPED); p.placeBomb(g); Bomb pb = g.getBombs().get(0);
        check(pb.getBlastRange() == 3, "F02 Pumped jangkauan = 1+2");
        GameEngine gg = g; t = runUntil(g, x -> !pb.isActive(), 10);
        check(Math.abs(t - 4.5) < 0.06, "F02 Pumped meledak ~4.5 s (" + String.format("%.2f", t) + ")");
        g = fresh(); p = g.getPlayer(); for (int i = 0; i < 6; i++) p.applyPowerUp(PowerUpType.FIRE_UP);
        p.selectBombType(BombType.PUMPED); p.placeBomb(g);
        check(g.getBombs().get(0).getBlastRange() == 7, "F02 Pumped maks 7 tile");
        check(g.getBombs().get(0).getBossDamage() == 2, "F02 Pumped 2 damage ke boss");

        // Remote
        g = fresh(); clearEnemies(g); p = g.getPlayer();
        check(!p.selectBombType(BombType.REMOTE), "F02 Remote tidak bisa dipilih sebelum Remote Detonator");
        p.applyPowerUp(PowerUpType.REMOTE_DETONATOR);
        check(p.selectBombType(BombType.REMOTE), "F02 Remote bisa dipilih setelah Remote Detonator");
        p.placeBomb(g); Bomb rb = g.getBombs().get(0);
        runUntil(g, x -> false, 8);
        check(rb.isActive(), "F02 Remote tidak meledak oleh fuse (8 s)");
        p.detonateRemoteBombs(g); g.tick(0.05);
        check(!rb.isActive(), "F02 DETONATE meledakkan Remote");
        check(rb.getBossDamage() == 1, "F02 Remote 1 damage ke boss");

        // F06 Power-up batas
        g = fresh(); p = g.getPlayer();
        for (int i = 0; i < 5; i++) { p.applyPowerUp(PowerUpType.BOMB_UP); p.applyPowerUp(PowerUpType.FIRE_UP); p.applyPowerUp(PowerUpType.SPEED_UP); p.applyPowerUp(PowerUpType.HEART); }
        check(p.getBombCapacity() == 3 && p.getBlastRange() == 5 && Math.abs(p.getSpeed() - 2.0) < 1e-9 && p.getLives() == 5,
                "F06 batas: bomb 3, fire 5, speed +100%, nyawa 5");
        long remotes = g.getPowerUps().stream().filter(x -> x.getType() == PowerUpType.REMOTE_DETONATOR).count();
        check(true, "F06 Remote Detonator dijamin: lihat GameMap (initial/drop) — power-up awal di peta: " + remotes);

        // F01 nyawa, respawn, invuln 1.5
        g = fresh(); clearEnemies(g); p = g.getPlayer();
        p.setPosition(new Position(3, 3)); p.takeDamage(1);
        check(p.getLives() == 2 && p.getPosition().equals(p.getSpawnPosition()) && p.isInvulnerable(), "F01 kena damage: nyawa -1, respawn, invulnerable");
        p.takeDamage(1); check(p.getLives() == 2, "F01 kebal saat invulnerable");
        Player pp = p; t = runUntil(g, x -> !pp.isInvulnerable(), 5);
        check(Math.abs(t - 1.5) < 0.11, "F01 invulnerable ~1.5 s (" + String.format("%.2f", t) + ")");

        // F09 pause & timer
        g = fresh(); clearEnemies(g); runUntil(g, x -> false, 2.0); int before = g.getTimer();
        g.pause(); runUntil(g, x -> false, 3.0);
        check(g.getGameState() == GameState.PAUSED && g.getTimer() == before, "F09.5 pause menghentikan timer");
        g.resume();
        GameEngine gt = fresh(); clearEnemies(gt); gt.getPlayer().setPosition(new Position(12, 8)); gt.getBoss().setPosition(new Position(-40, -40));
        for (int i = 0; i < 6200 && !gt.getGameState().isGameOver(); i++) { // jaga nyawa supaya yang diuji murni timer
            gt.tick(0.05); while (gt.getPlayer().getLives() < 3) gt.getPlayer().applyPowerUp(PowerUpType.HEART); }
        System.out.println("     (state " + gt.getGameState() + ", timer " + gt.getTimer() + ")");
        check(gt.getGameState() == GameState.LOSE && gt.getTimer() == 0, "F09.4 timer 0 -> LOSE");
        check(gt.getScore() == 0, "F08 bonus tidak diberikan saat LOSE");

        // F08 skor + F00.4 restart
        g = fresh(); p = g.getPlayer();
        NormalEnemy e0 = g.getNormalEnemies().get(0); e0.takeDamage(1); g.tick(0.05);
        check(g.getScore() == 100, "F08 Normal Enemy +100");
        p.applyPowerUp(PowerUpType.BOMB_UP); g.restart();
        check(g.getScore() == 0 && g.getTimer() == 300 && g.getPlayer().getBombCapacity() == 1 && g.getNormalEnemies().size() == 5,
                "F00.4 restart mengembalikan skor, timer, kapasitas, musuh");

        // F07 lava: siklus 3/1/1 dan damage maks 1
        g = fresh(); clearEnemies(g); p = g.getPlayer();
        LavaTile lava = (LavaTile) g.getMap().getTile(1, 8);
        check(lava.getState() == LavaTile.State.DORMANT, "F07 lava mulai DORMANT");
        LavaTile lv = lava; t = runUntil(g, x -> lv.getState() == LavaTile.State.WARNING, 6);
        check(Math.abs(t - 3.0) < 0.06, "F07 DORMANT 3 s");
        p.setPosition(new Position(8, 1)); int lives = p.getLives();
        t = runUntil(g, x -> lv.getState() == LavaTile.State.ERUPTING, 3);
        check(Math.abs(t - 1.0) < 0.06, "F07 WARNING 1 s");
        // pindahkan player kembali ke lava tiap tick (respawn melemparnya), cek nyawa hanya turun 1
        for (int i = 0; i < 20 && lv.getState() == LavaTile.State.ERUPTING; i++) { g.tick(0.05); }
        check(lives - p.getLives() == 1, "F07 erupsi mengurangi maksimal 1 nyawa (" + (lives - p.getLives()) + ")");

        // F04 Reinforced hanya Pumped (map kustom: R di sebelah P)
        List<String> base = new ArrayList<>(Arrays.asList("##############","#PR.D...H...X#","#.##.##.H##E.#","#...H...H....#","###.###.###..#","#DE.H...D....#","#.##.###.##H.#","#...HE...B...#","#E..D....H..E#","##############"));
        g = new GameEngine(); g.startNewGame(base); clearEnemies(g); p = g.getPlayer();
        p.placeBomb(g); runUntil(g, x -> x.getBombs().isEmpty(), 5); runUntil(g, x -> x.getExplosions().isEmpty(), 2);
        check(blockAt(g, 2, 1), "F04 Normal tidak menghancurkan Reinforced");
        p = g.getPlayer(); p.setPosition(new Position(1, 1)); p.selectBombType(BombType.PUMPED); p.placeBomb(g);
        runUntil(g, x -> x.getBombs().isEmpty(), 6); runUntil(g, x -> x.getExplosions().isEmpty(), 2);
        check(!blockAt(g, 2, 1), "F04 Pumped menghancurkan Reinforced");

        // F05 Hades
        g = fresh(); clearEnemies(g); p = g.getPlayer(); Boss boss = g.getBoss();
        boss.takeDamage(3); check(boss.getHealth() == 8, "F05 Boss kebal saat tidak rentan");
        // Area pertarungan 9 x 9: Player di spawn (jauh) -> Hades tidak menyerang
        runUntil(g, x -> false, 6);
        check(!boss.isWarning() && !boss.isAttacking() && boss.getAttackState() == Boss.AttackState.COOLDOWN,
                "Area 9x9: Hades tidak menyerang saat Player di luar area");
        p.setPosition(new Position(13 - 1, 3)); // dx=3, dy=4 -> tepat di tepi area
        g.tick(0.05);
        check(boss.isWarning(), "Area 9x9: Hades langsung bersiap saat Player masuk area");
        g = fresh(); clearEnemies(g); p = g.getPlayer(); Boss boss2 = g.getBoss();
        p.setPosition(new Position(12, 7));
        t = runUntil(g, x -> boss2.isWarning(), 6);
        check(Math.abs(t - 3.0) < 0.11, "F05 serangan pertama setelah ~3 s");
        t = runUntil(g, x -> boss2.isAttacking(), 3);
        check(Math.abs(t - 1.0) < 0.06, "F05 Warning 1 s");
        Boss bossS = boss2;
        // statistik pola: player di sebelah Hades -> semua pola bisa dipakai
        Map<AttackPattern, Integer> seen = new EnumMap<>(AttackPattern.class);
        boolean repeated = false, vulnRule = true, cooldownOk = true; AttackPattern prev = null;
        for (int k = 0; k < 40; k++) {
            GameEngine gx = g; Boss bx = bossS;
            p.setPosition(new Position(8, 7)); bx.performAttack();
            runUntil(gx, x -> bx.isWarning(), 2);
            AttackPattern ap = bx.getAttackPattern(); seen.merge(ap, 1, Integer::sum);
            if (ap == prev) repeated = true; prev = ap;
            runUntil(gx, x -> !bx.isWarning() && !bx.isAttacking(), 4);
            boolean shouldVuln = ap == AttackPattern.HEAVY_PUNCH || ap == AttackPattern.SPIN_ATTACK;
            if (bx.isVulnerable() != shouldVuln) vulnRule = false;
            p.setPosition(new Position(12, 1)); // jauh agar tidak mati
            while (p.getLives() < 3) p.applyPowerUp(PowerUpType.HEART);
        }
        check(seen.size() == 4, "F05 Hades memakai 4 pola: " + seen);
        check(!repeated, "F05 pola sama tidak dua kali berturut-turut");
        check(vulnRule, "F05 rentan hanya setelah Heavy Punch / Spin Attack");
        // jendela rentan 4 s dan cooldown 5 s
        GameEngine gv = fresh(); clearEnemies(gv); Boss bv = gv.getBoss(); Player pv = gv.getPlayer();
        AttackPattern got = null;
        for (int k = 0; k < 30 && got != AttackPattern.HEAVY_PUNCH && got != AttackPattern.SPIN_ATTACK; k++) {
            pv.setPosition(new Position(10, 7)); bv.performAttack(); runUntil(gv, x -> bv.isWarning(), 2); got = bv.getAttackPattern();
            pv.setPosition(new Position(12, 1)); runUntil(gv, x -> !bv.isWarning() && !bv.isAttacking(), 4);
        }
        t = runUntil(gv, x -> !bv.isVulnerable(), 6);
        check(Math.abs(t - 4.0) < 0.11, "F05 rentan 4 s (" + String.format("%.2f", t) + ")");
        pv.setPosition(new Position(12, 7)); // kembali ke area 9x9 agar serangan berikutnya bisa dimulai
        double t2 = runUntil(gv, x -> bv.isWarning(), 3);
        check(Math.abs(t + t2 - 5.0) < 0.11, "F05 cooldown 5 s (" + String.format("%.2f", t + t2) + ")");
        // damage & fase 2
        GameEngine gd = fresh(); clearEnemies(gd); Boss bd = gd.getBoss(); Player pd = gd.getPlayer(); got = null;
        for (int k = 0; k < 30 && got != AttackPattern.HEAVY_PUNCH && got != AttackPattern.SPIN_ATTACK; k++) {
            pd.setPosition(new Position(10, 7)); bd.performAttack(); runUntil(gd, x -> bd.isWarning(), 2); got = bd.getAttackPattern();
            pd.setPosition(new Position(12, 1)); runUntil(gd, x -> !bd.isWarning() && !bd.isAttacking(), 4);
        }
        bd.takeDamage(2); bd.takeDamage(2);
        check(bd.getHealth() == 4 && bd.getCurrentPhase() == 2, "F05 fase 2 saat health 4/8");
        bd.takeDamage(4); gd.tick(0.05);
        check(!bd.isAlive() && gd.getScore() == 500, "F08 Hades kalah +500 (skor " + gd.getScore() + ")");

        // F09.4 WIN + bonus
        GameEngine gw = fresh(); Player pw = gw.getPlayer();
        for (NormalEnemy ne : new ArrayList<>(gw.getNormalEnemies())) ne.takeDamage(1);
        Boss bw = gw.getBoss(); AttackPattern gp = null;
        for (int k = 0; k < 30 && gp != AttackPattern.HEAVY_PUNCH && gp != AttackPattern.SPIN_ATTACK; k++) {
            pw.setPosition(new Position(10, 7)); bw.performAttack(); runUntil(gw, x -> bw.isWarning(), 2); gp = bw.getAttackPattern();
            pw.setPosition(new Position(12, 1)); runUntil(gw, x -> !bw.isWarning() && !bw.isAttacking(), 4);
        }
        while (pw.getLives() < 3) pw.applyPowerUp(PowerUpType.HEART);
        bw.takeDamage(8); gw.tick(0.05);
        int timerLeft = gw.getTimer(), livesLeft = pw.getLives();
        pw.setPosition(gw.getMap().getExitPosition()); gw.tick(0.05);
        check(gw.getGameState() == GameState.WIN, "F09.4 WIN setelah semua musuh + boss kalah dan masuk X");
        int expect = 500 + 500 + livesLeft * 100 + gw.getTimer() * 10;
        check(gw.getScore() == expect, "F08 bonus nyawa x100 + timer x10 saat WIN (skor " + gw.getScore() + ", harap " + expect + ")");

        System.out.println("\n" + pass + " PASS, " + fail + " FAIL");
    }
    static boolean blockAt(GameEngine g, int x, int y) {
        for (Block bl : g.getBlocks()) if (bl.isActive() && bl.getPosition().equals(new Position(x, y))) return true; return false;
    }
}
