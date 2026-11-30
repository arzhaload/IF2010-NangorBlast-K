package enemy;

/**
 * Pola serangan Boss Hades (F05.3.4). Durasi adalah lama serangan aktif setelah
 * Warning 1 detik. Heavy Punch dan Spin Attack membuat Hades rentan saat cooldown.
 */
public enum AttackPattern {
    HEAVY_PUNCH(1.0, true),
    SPIN_ATTACK(1.0, true),
    BEAM_ATTACK(1.0, false),
    GROUND_SLAM(1.5, false);

    private final double duration;
    private final boolean makesVulnerable;

    AttackPattern(double duration, boolean makesVulnerable) {
        this.duration = duration;
        this.makesVulnerable = makesVulnerable;
    }

    public double getDuration() {
        return duration;
    }

    public boolean makesVulnerable() {
        return makesVulnerable;
    }
}
