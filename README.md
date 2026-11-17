# Nangor Blast — Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026

**Nangor Blast** adalah permainan aksi-strategi berbasis *Bomberman* yang dikembangkan dalam bahasa Java untuk memenuhi Tugas Besar **IF2010 Pemrograman Berorientasi Objek (2026/2027)**. Pemain mengendalikan **Deeper** untuk menjelajahi kawasan **Red Mountain (Map Type C)**, menghancurkan penghalang, menghindari erupsi **Lava Tile**, mengalahkan 5 **Normal Enemy** serta **Boss Hades**, dan mencapai pintu keluar (**Exit**) sebelum batas waktu 300 detik habis.

---

## Struktur Direktori Repository

```text
.
├── config/
│   └── red_mountain.txt       # Konfigurasi layout Map Type C: Red Mountain (14x10 tile)
├── doc/                       # Dokumen spesifikasi objek (Class Diagram), pembagian tugas, buklet (PDF)
├── src/
│   ├── Main.java              # Entry point program
│   ├── core/                  # Kelas & tipe dasar (Entity, Tile, Position, Direction, GameState)
│   ├── map/                   # Pengelolaan & validasi peta permainan (GameMap)
│   ├── block/                 # Hirarki Block (Block, IndestructibleBlock, DestructibleBlock, ReinforcedBlock)
│   ├── damageable/            # Kontrak entitas yang dapat menerima damage (Damageable)
│   ├── player/                # Implementasi Player (Deeper)
│   ├── bomb/                  # Hirarki Bomb (Bomb, BombType, NormalBomb, PumpedBomb, RemoteBomb)
│   ├── explosion/             # Mekanisme ledakan (Explosion)
│   ├── powerup/               # Sistem item peningkatan kemampuan (PowerUp, PowerUpType)
│   ├── enemy/                 # Musuh (NormalEnemy & Boss Hades)
│   ├── engine/                # Game loop & world state (GameWorld, GameEngine, Tickable)
│   └── ui/                    # Tampilan antarmuka permainan (GameFrame)
├── Makefile                   # Otomatisasi build, run, dan clean
└── README.md                  # Dokumentasi utama proyek
```

---

## Kebutuhan Sistem (Prerequisites)
- **Java Development Kit (JDK)**: Versi 17 atau lebih baru (direkomendasikan JDK 21 / 25).
- **GNU Make**: Untuk menjalankan otomatisasi melalui `Makefile` (opsional, dapat menggunakan perintah `javac` manual).

---

## Tahapan Kompilasi dan Menjalankan Program

### 1. Menggunakan `Makefile` (Direkomendasikan)
Buka terminal pada direktori root proyek, lalu jalankan:

```bash
# Kompilasi seluruh kode sumber Java ke dalam folder bin/
make build

# Kompilasi dan langsung jalankan program
make run

# Membersihkan hasil kompilasi (folder bin/ dan file .class)
make clean
```

### 2. Menggunakan Perintah `javac` & `java` Manual
Jika tidak menggunakan `make`, jalankan perintah berikut dari direktori root proyek:

```bash
# 1. Buat direktori output bin/ dan kompilasi seluruh file .java
mkdir -p bin
javac -d bin $(find src -name "*.java")

# 2. Jalankan program utama
java -cp bin Main
```

---

## Anggota Kelompok dan Pembagian Tugas

| No | Nama Anggota | NIM | Peran & Modul Tanggung Jawab |
| :-: | :--- | :---: | :--- |
| 1 | **Cecilia Maura Ciptami Paskadina** | *18225049* | **Core, Map & Block (`core`, `map`, `block`)**: `Entity`, `Tile`, `Position`, `Direction`, `GameState`, `GameMap`, `Block` (`IndestructibleBlock`, `DestructibleBlock`, `ReinforcedBlock`), dan Mekanisme Lingkungan Red Mountain (`LavaTile`). |
| 2 | **Kezia Josephine Manik** | *18225001* | **Player, Bomb, Explosion & Power-Up (`player`, `bomb`, `explosion`, `powerup`, `damageable`)**: `Player`, `Damageable`, `Bomb` (`NormalBomb`, `PumpedBomb`, `RemoteBomb`), `Explosion`, dan `PowerUp`. |
| 3 | **Ammar Zharif Fakhrudin** | *18225007* | **Enemy & Boss (`enemy`)**: `NormalEnemy` (perilaku *Patrol* & *Chase* jarak 3 tile) dan `Boss` (**Hades**: 2 fase, 4 pola serangan *Heavy Punch*, *Spin Attack*, *Beam Attack*, *Ground Slam*). |
| 4 | **Muhammad Rafi Fadillah** | *18225115* | **Engine, Concurrency & UI (`engine`, `ui`, `Main`)**: `GameWorld`, `GameEngine`, `Tickable`, Game Loop & Concurrency, Sistem Skor & Timer, Menu Utama, dan `GameFrame`. |

---

## Daftar Fitur dan Status Pengerjaan

| Kode | Nama Fitur | Status Milestone 1 | Target Milestone 2 |
| :---: | :--- | :---: | :--- |
| **F00** | Inisialisasi Permainan, Validasi Map (14×10) & Restart | Skeleton (`GameWorld`, `GameEngine`, `GameMap`, `red_mountain.txt`) | Implementasi penuh pemuatan map, validasi jalur, dan `restart()` |
| **F01** | Player (Pergerakan, Nyawa, Respawn 1.5s Invulnerable, Interaksi Bomb) | Skeleton (`Player.java`) | Implementasi kontrol real-time, kolisi, dan respawn |
| **F02** | Bomb (`NormalBomb`, `PumpedBomb`, `RemoteBomb` & Detonasi) | Skeleton (`Bomb`, `NormalBomb`, `PumpedBomb`, `RemoteBomb`) | Implementasi fuse real-time, chain reaction, dan aksi pasang/detonate |
| **F03** | Explosion (Penyebaran 4 Arah, Durasi 0.5s, Penghancuran Block) | Skeleton (`Explosion.java`) | Implementasi raycasting ledakan terhadap block, player, dan enemy |
| **F04** | Block (`IndestructibleBlock`, `DestructibleBlock`, `ReinforcedBlock`) | Skeleton (`Block`, `IndestructibleBlock`, `DestructibleBlock`, `ReinforcedBlock`) | Integrasi penghancuran block dengan Explosion dan drop Power-Up 30% |
| **F05** | Enemy (`NormalEnemy` Patrol/Chase & `Boss` Hades Red Mountain) | Skeleton (`NormalEnemy.java`, `Boss.java`) | Implementasi AI Patrol/Chase dan 4 pola serangan Boss Hades + Warning |
| **F06** | Power-Up (`Bomb Up`, `Fire Up`, `Speed Up`, `Remote Detonator`, `Heart`) | Skeleton (`PowerUp.java`, `PowerUpType.java`) | Implementasi efek stat permanen dan jaminan minimal 1 Remote Detonator |
| **F07** | Map & Mekanisme Lingkungan Red Mountain (`LavaTile` Siklus Erupsi) | Layout `config/red_mountain.txt` & `GameMap.java` | Implementasi siklus Lava Tile (`DORMANT` 3s → `WARNING` 1s → `ERUPTING`) |
| **F08** | Score (Normal Enemy 100, Boss 500, Bonus Nyawa 100/nyawa, Timer 10/detik) | Skeleton (`GameWorld.getScore()`, `addScore()`, `GameEngine`) | Implementasi kalkulasi skor aktif dan bonus saat `WIN` |
| **F09** | Game Flow (Menu Utama, Game State, Concurrency Game Process, Pause) | Skeleton (`GameState`, `GameEngine`, `Tickable`, `GameFrame`) | Implementasi multithreading/concurrency loop, `pause()`, `resume()`, dan Game Over |
| **B01** | Bonus GUI (Java Swing) | Skeleton (`GameFrame.java`, `Main.java`) | Rendering grid, HUD (Nyawa, Skor, Timer, Jenis Bomb), dan layar Menu |
