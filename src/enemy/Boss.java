package enemy;

import core.Entity;
import core.Position;
import damageable.Damageable;

/**
 * Representasi Boss Enemy untuk Map Type C: Red Mountain - Hades (F05.3.1 &
 * F05.3.4).
 */
public class Boss extends Entity implements Damageable {
    // TODO [Milestone 2 - PENTING! Revisi Sesuai Spesifikasi F05.3.1 Halaman 30]:
    // Menurut F05.3.1 Aturan Umum Boss poin 2 & 3:
    // - Setiap Boss memiliki 8 health (maxHealth = 8, health = 8), BUKAN 100!
    // - Boss memasuki Fase 2 (currentPhase = 2) ketika health mencapai setengah
    // dari maxHealth (health <= 4).
    // - Boss dimulai dalam kondisi TIDAK rentan (isVulnerable = false) dan hanya
    // rentan (true) selama
    // 4 detik pertama dari cooldown (total cooldown 5 detik) setelah menyelesaikan
    // Heavy Punch atau Spin Attack!
    private int health = 100;
    private int maxHealth = 100;
    private int currentPhase = 1;
    private boolean isVulnerable = true;

    // TODO [Milestone 2 - F05.3.1 Atribut Tambahan Boss]:
    // Tambahkan atribut sesuai tabel F05.3.1:
    // - private Direction direction; // Arah hadap boss untuk menentukan arah
    // serangan
    // - private AttackPattern attackPattern; // Pola serangan aktif saat ini
    // - private double attackCooldown; // Waktu tunggu 5.0 detik sebelum serangan
    // berikutnya

    public Boss(Position position) {
        super(position);
    }

    @Override
    public char getSymbol() {
        // TODO [Milestone 2 - PENTING! Cek Legenda F07.2 Halaman 38-39]:
        // Pada tabel Legenda F07.2, simbol Boss pada map adalah 'B', sedangkan 'H'
        // adalah simbol Lava Tile!
        // Pastikan selaras dengan parser map agar tidak bentrok dengan LavaTile ('H').
        return 'H';
    }

    @Override
    public void takeDamage(int amount) {
        // TODO [Milestone 2 - F05.3.1 & F08.1]:
        // - Hanya terima damage jika isVulnerable == true (Normal/Remote Bomb = 1 dmg,
        // Pumped Bomb = 2 dmg).
        // - Panggil checkPhase() setelah health berkurang.
        // - Jika !isAlive() (health <= 0), set active = false dan tambahkan skor +500
        // ke GameWorld (F08.1).
        if (isVulnerable)
            this.health -= amount;
    }

    @Override
    public boolean isAlive() {
        return health > 0;
    }

    public void checkPhase() {
        // TODO [Milestone 2 - F05.3.1 Poin 3]:
        // Jika health <= maxHealth / 2 (yaitu <= 4 dari 8 HP), ubah currentPhase = 2.
    }

    public void performAttack() {
        // TODO [Milestone 2 - F05.3.1 & F05.3.4 Pola Serangan Hades (Red Mountain)]:
        // Tahapan Mekanisme Serangan Boss:
        // 1. Pilih 1 pola serangan secara acak dari yang valid (tidak boleh sama 2x
        // berturut-turut jika ada opsi lain).
        // 2. Tampilkan Warning ('!') pada tile target selama 1.0 detik (arah & target
        // dikunci saat Warning dimulai).
        // 3. Aktifkan serangan sesuai durasi:
        // a. Heavy Punch : Garis lurus 3 tile di depan Hades (1.0s) | Fase 2: pola
        // huruf T (+2 tile samping ujung). [RENTAN 4s saat cooldown]
        // b. Spin Attack : 8 tile sekeliling Hades radius 1 (1.0s) | Fase 2: radius 2
        // tile (24 tile). [RENTAN 4s saat cooldown]
        // c. Beam Attack : 1 baris/kolom melewati posisi Player saat Warning (1.0s) |
        // Fase 2: 2 baris/kolom berdekatan.
        // d. Ground Slam : Area 3x3 tile di depan Hades (1.5s) | Fase 2: area 3x4 tile
        // di depan Hades.
        // (Catatan: Serangan berhenti jika mengenai Block & tidak merusak Block jenis
        // apa pun).
        // 4. Masuk kondisi cooldown selama 5.0 detik. Jika serangan tadi Heavy Punch
        // atau Spin Attack,
        // set isVulnerable = true selama 4.0 detik pertama cooldown.
    }
}
