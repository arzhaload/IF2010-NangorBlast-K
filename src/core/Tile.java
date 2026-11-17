package core;

/**
 * Kelas abstrak dasar untuk tile lantai/lingkungan pada grid Map (F07 - Map).
 * Catatan: Entitas penghalang (`Block`: `IndestructibleBlock`,
 * `DestructibleBlock`, `ReinforcedBlock`)
 * sudah diimplementasikan terpisah di `package block` (`extends Entity`) sesuai
 * F00.1 & F04.
 */
public abstract class Tile {
    protected Position position;

    public Tile(Position position) {
        this.position = position;
    }

    public Position getPosition() {
        return position;
    }

    public boolean isWalkable() {
        return true;
        // defaultnya true
    }

    // apakah tile menghentikan penyebaran ledakan
    public boolean blocksExplosion() {
        return false;
    }

    public abstract char getSymbol();

    // TODO [Milestone 2 - F07.2 & F07.3.3 Mekanisme Lingkungan Red Mountain]:
    // Buat kelas-kelas turunan dari `Tile` (di package `map` atau `core`) untuk
    // tile lingkungan:
    // 1. WalkableTile ('.') : ruang lantai biasa yang dapat dilalui Player dan
    // Enemy (`isWalkable() = true`).
    // 2. ExitTile ('X') : pintu keluar; memicu kondisi WIN jika dimasuki Player
    // setelah seluruh
    // NormalEnemy & Boss Hades dikalahkan (F09.4.1).
    // 3. LavaTile ('H') : khusus Red Mountain (F07.3.3) — dapat dilalui
    // (`isWalkable() = true`),
    // menjalankan siklus berulang secara real-time (implementasikan `Tickable`):
    // - DORMANT (3.0 detik, simbol 'H')
    // - WARNING (1.0 detik sebelum erupsi, tampilkan simbol peringatan '!')
    // - ERUPTING (memberikan maksimal 1 damage nyawa ke Player yang berada di
    // atasnya)
    // - Kembali ke DORMANT setelah erupsi selesai.
}
