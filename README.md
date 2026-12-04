# Nangor Blast — Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026

**Nangor Blast** adalah permainan aksi-strategi berbasis *Bomberman* yang dikembangkan dalam bahasa Java untuk memenuhi Tugas Besar **IF2010 Pemrograman Berorientasi Objek (2026/2027)**. Pemain mengendalikan **Deeper** untuk menjelajahi kawasan **Red Mountain (Map Type C)**, menghancurkan penghalang, menghindari erupsi **Lava Tile**, mengalahkan 5 **Normal Enemy** serta **Boss Hades**, dan mencapai pintu keluar (**Exit**) sebelum batas waktu 300 detik habis.

Permainan dapat dimainkan melalui **GUI Java Swing** (bawaan) maupun **terminal (CLI)**.

---

## Struktur Direktori Repository

```text
.
├── assets/                    # Gambar sprite (block, tile, power-up, boss, player/, monster/)
├── config/
│   ├── red_mountain.txt       # Layout Map Type C: Red Mountain (14x10 tile)
│   └── custom/                # Map buatan Map Maker (dibuat otomatis saat menyimpan)
├── doc/                       # Pembagian tugas, buklet & log activity (PDF), catatan perilaku Boss
├── lib/
│   └── jline-3.27.1-jdk8.jar  # Input keyboard real-time untuk mode terminal
├── src/
│   ├── Main.java              # Entry point (GUI bawaan, --cli untuk terminal)
│   ├── core/                  # Entity, Tile, Position, Direction, GameState
│   ├── map/                   # GameMap, LavaTile, ExitTile, WalkableTile, MapDraft, MapStorage, InvalidMapException
│   ├── block/                 # Block, IndestructibleBlock, DestructibleBlock, ReinforcedBlock
│   ├── damageable/            # Damageable
│   ├── player/                # Player (Deeper)
│   ├── bomb/                  # Bomb, BombType, NormalBomb, PumpedBomb, RemoteBomb
│   ├── explosion/             # Explosion
│   ├── powerup/               # PowerUp, PowerUpType, PowerUpFactory
│   ├── enemy/                 # NormalEnemy, Boss (Hades), AttackPattern
│   ├── engine/                # GameWorld, GameEngine, Tickable, MapMakerController
│   ├── action/                # PlayerAction dan turunannya (Move, PlaceBomb, Detonate, SelectBomb)
│   ├── event/                 # EventPublisher, Subscriber, GameEvent, ScoreKeeper, GameLogger
│   ├── util/                  # Entities
│   └── ui/                    # GUI Swing (GameFrame, MenuPanel, GamePanel, MapMakerPanel, ...) dan CLI (ConsoleRenderer, ...)
├── test/                      # SpecTest, KickTest, MapMakerTest (di luar src/, tidak ikut Makefile)
├── Makefile                   # build, run, clean
└── README.md
```

---

## Kebutuhan Sistem (Prerequisites)
- **Java Development Kit (JDK) 21** atau lebih baru.
- **GNU Make** (opsional; bisa memakai perintah `javac` manual).

---

## Kompilasi dan Menjalankan Program

Semua perintah dijalankan dari **root repository** (supaya folder `assets/` dan `config/` terbaca).

### 1. Menggunakan `Makefile` (direkomendasikan)
```bash
make build     # kompilasi ke folder bin/
make run       # kompilasi lalu jalankan GUI
make clean     # hapus bin/ dan file .class
```

### 2. Manual
```bash
mkdir -p bin
javac -cp "lib/*" -d bin $(find src -name "*.java")

java -cp "bin:lib/*" Main          # GUI (bawaan)
java -cp "bin:lib/*" Main --cli    # versi terminal
```
Di Windows, ganti `:` dengan `;` pada classpath, misalnya `java -cp "bin;lib/*" Main`.

Opsi tambahan:
- `-Dnb.maxScale=1.0` — GUI paling ringan di layar besar/HiDPI (bawaan `1.3`; `2.0` lebih tajam tapi lebih berat).
- `-Dansi=false` — matikan warna di mode terminal bila muncul karakter aneh.

### 3. Menjalankan pengujian
```bash
make build
mkdir -p /tmp/t
javac -cp bin -d /tmp/t test/SpecTest.java test/KickTest.java test/MapMakerTest.java
java -cp "bin:lib/*:/tmp/t" SpecTest       # uji spesifikasi engine
java -cp "bin:lib/*:/tmp/t" KickTest       # uji Bomb Kick (B02)
java -cp "bin:lib/*:/tmp/t" MapMakerTest   # uji Map Maker (B03)
```

---

## Cara Bermain

### Menu utama (GUI)
**START GAME** · **MAP MAKER** · **HOW TO PLAY** · **EXIT** — pilih dengan panah/W S lalu Enter, klik mouse, atau tombol `1`–`4`.

### Kontrol permainan
| Aksi | Tombol |
| :--- | :--- |
| Gerak (berjalan ke arah bom = menendang bom) | `W` `A` `S` `D` |
| Pasang bom | `B` / `Spasi` |
| Pilih jenis bom (Normal / Pumped / Remote) | `1` `2` `3` |
| Ledakkan Remote Bomb | `Q` |
| Pause / lanjut | `Esc` / `P` |
| Ulang permainan (saat pause) | `R` |
| Suara / layar penuh | `M` / `F11` |

### Misi
Kalahkan 5 Normal Enemy dan Boss Hades, lalu masuk ke pintu keluar sebelum waktu 5:00 habis. Nyawa habis berarti kalah.

### Tips Boss Hades
- Hades hanya memulai serangan bila pemain berada di **area 9×9** di sekitarnya (garis putus-putus di papan).
- Setiap serangan didahului **Warning 1 detik** (kotak merah). Menjauhlah dari area itu.
- Hades **rentan selama 4 detik** setelah *Heavy Punch* atau *Spin Attack* — saat itulah ledakan bom memberi damage.
- Pumped Bomb memberi 2× damage ke Boss.

---

## Anggota Kelompok dan Pembagian Tugas

| No | Nama Anggota | NIM | Peran & Modul Tanggung Jawab |
| :-: | :--- | :---: | :--- |
| 1 | **Cecilia Maura Ciptami Paskadina** | *18225049* | **Core, Map & Block (`core`, `map`, `block`)**: `Entity`, `Tile`, `Position`, `Direction`, `GameState`, `GameMap`, `Block` (`IndestructibleBlock`, `DestructibleBlock`, `ReinforcedBlock`), Mekanisme Lingkungan Red Mountain (`LavaTile`), dan **Bonus B01 GUI Swing** (desain UI, aset, dan tampilan GUI). |
| 2 | **Kezia Josephine Manik** | *18225001* | **Player, Bomb, Explosion, Power-Up & Bonus B05 (`player`, `bomb`, `explosion`, `powerup`, `damageable`, `action`, `event`, `util`)**: `Player`, `Damageable`, `Bomb` (`NormalBomb`, `PumpedBomb`, `RemoteBomb`), `Explosion`, `PowerUp`, serta **Bonus B05 Design Pattern** (pola Observer dan Command, memakai Generics) berupa `PlayerAction` beserta turunannya, `EventPublisher<E>`, `Subscriber<E>`, `GameEvent`, `ScoreKeeper`, `GameLogger`, dan `Entities`. Kezia juga menyusun class diagram dan buklet. |
| 3 | **Ammar Zharif Fakhrudin** | *18225007* | **Enemy & Boss (`enemy`)**: `NormalEnemy` (*Patrol* & *Chase* jarak 3 tile) dan `Boss` (**Hades**: 2 fase, 4 pola serangan), serta **Bonus B03 Map Maker**. Ammar juga menyiapkan repositori dan alur Git. |
| 4 | **Muhammad Rafi Fadillah** | *18225115* | **Engine, Concurrency & UI (`engine`, `ui`, `Main`)**: `GameWorld`, `GameEngine`, `Tickable`, Game Loop & Concurrency, Skor & Timer, Menu, CLI, GUI Swing awal (**B01**), **Bonus B02 Bomb Kick**, integrasi GUI buatan Cecilia dengan Map Maker dan Bomb Kick, area pertarungan 9×9 Hades, optimasi performa render, dan `SpecTest`. |

---

## Daftar Fitur dan Status Pengerjaan (Milestone 2)

| Kode | Nama Fitur | Status | Keterangan |
| :---: | :--- | :---: | :--- |
| **F00** | Inisialisasi Permainan, Validasi Map (14×10) & Restart | ✅ Selesai | Muat & validasi map (ukuran, jumlah spawn, jalur BFS), `restart()` |
| **F01** | Player | ✅ Selesai | Gerak real-time, kolisi, nyawa, respawn 1.5 s invulnerable |
| **F02** | Bomb (Normal, Pumped, Remote) | ✅ Selesai | Fuse real-time, chain reaction, detonasi Remote |
| **F03** | Explosion | ✅ Selesai | Penyebaran 4 arah, durasi 0.5 s, penghancuran block |
| **F04** | Block | ✅ Selesai | Destructible / Reinforced / Indestructible, drop Power-Up 30% |
| **F05** | Enemy & Boss Hades | ✅ Selesai | Patrol/Chase, 4 pola serangan + Warning, 2 fase, area 9×9 |
| **F06** | Power-Up | ✅ Selesai | Bomb Up, Fire Up, Speed Up, Remote Detonator (dijamin ≥1), Heart |
| **F07** | Lava Tile Red Mountain | ✅ Selesai | Siklus `DORMANT` 3 s → `WARNING` 1 s → `ERUPTING` |
| **F08** | Score | ✅ Selesai | Enemy 100, Boss 500, bonus nyawa 100/nyawa, sisa waktu 10/detik |
| **F09** | Game Flow & Concurrency | ✅ Selesai | Menu, state, game loop di thread terpisah, pause/resume, game over |
| **B01** | Bonus GUI (Java Swing) | ✅ Selesai | GUI Swing berisi `GameFrame`, `MenuPanel`, `GamePanel`, `MapMakerPanel`, `CanvasPanel`, dan `GameSession`. GUI awal oleh Rafi, desain UI dan aset oleh Cecilia |
| **B02** | Bonus Bomb Kick | ✅ Selesai | Bomb yang diam bisa ditendang lewat `Bomb.kick()` dan meluncur 1 tile tiap 0,08 detik sampai terhalang |
| **B03** | Bonus Map Maker | ✅ Selesai | GUI & CLI dengan `MapDraft`, `MapStorage`, `MapMakerController`, dan `MapMakerPanel`. Map kustom disimpan di `config/custom/` |
| **B05** | Bonus Design Pattern | ✅ Selesai | Observer (`EventPublisher<E>`, `Subscriber<E>`, `ScoreKeeper`, `GameLogger`), Command (`PlayerAction`), Strategy (`Renderer`, `InputSource`), State (`Screen`), Template Method (`CanvasPanel`), Facade (`MapMakerController`). Penjelasan lengkap ada di buklet |

Catatan perilaku Boss: [`doc/Hades_Area9x9.md`](doc/Hades_Area9x9.md).

---

## Dokumen Milestone 2
- Buklet: `doc/K1_K_Buklet.pdf`
- Log Activity: `doc/K1_K_LogAct.pdf`
