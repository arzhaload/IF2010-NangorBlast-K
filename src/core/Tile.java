package core;

/**
 * Kelas abstrak dasar untuk seluruh tile pada grid Map (F04 - Block & F07 - Map).
 */
public abstract class Tile {
    protected Position position;

    public Tile(Position position){
        this.position = position;
    }

    public Position getPosition(){
        return position;
    }

    public boolean isWalkable(){
        return true;
        //defaultnya true
    }

    //apakah tile menghentikan penyebaran ledakan
    public boolean blocksExplosion(){
        return false;
    }

    public abstract char getSymbol();

    // TODO [Milestone 2 - F04 Block & F07.3.3 Mekanisme Lingkungan Red Mountain]:
    // Buat kelas-kelas turunan dari Tile (di package `map` atau `block`) sesuai spesifikasi:
    // 1. IndestructibleBlock ('#'): isWalkable() = false, blocksExplosion() = true, tidak bisa dihancurkan (F04.2.1).
    // 2. DestructibleBlock ('D')  : isWalkable() = false selama aktif, blocksExplosion() = true, hancur terkena Explosion
    //                               dan berpeluang 30% menghasilkan PowerUp acak (F04.2.2 & F06.3.7).
    // 3. ReinforcedBlock ('R')    : hanya dapat dihancurkan oleh PumpedBomb (F04.2.3).
    // 4. WalkableTile ('.')       : ruang kosong yang dapat dilalui Player dan Enemy.
    // 5. ExitTile ('X')           : pintu keluar; memicu kondisi WIN jika dimasuki Player setelah seluruh Enemy & Boss kalah (F09.4.1).
    // 6. LavaTile ('H')           : khusus Red Mountain (F07.3.3) — dapat dilalui (`isWalkable() = true`), memiliki siklus:
    //                               DORMANT (3.0 detik) -> WARNING (1.0 detik, simbol '!') -> ERUPTING (memberi maks 1 damage ke Player) -> DORMANT.
}
