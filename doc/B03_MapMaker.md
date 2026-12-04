# B03 – Map Maker

Logika Map Maker dibuat oleh Ammar (`MapDraft`, `MapStorage`, `MapMakerController`, perubahan `GameMap`/`GameEngine`, versi terminal, `test/MapMakerTest.java`).
Tampilan GUI-nya (`ui/MapMakerPanel`) dipasang di GUI Maura dan memakai logika yang sama.

## Cara membuka
- GUI: menu utama → **MAP MAKER** (atau tekan `2`).
- Terminal: `java -cp "bin:lib/*" Main --cli` → pilih `2`, lalu ketik perintah (`set <kol> <bar> <simbol>`, `validate`, `save <nama>`, `load <nama>`, `list`, `play`, `back`).

## Fitur (spek B03)
| Spek | Implementasi |
|---|---|
| Susunan block | `#` Indestructible, `D` Destructible, `R` Reinforced, `H` Lava, `.` lantai |
| Spawn, enemy, pintu keluar | `P` (tepat 1), `E` (tepat 5), `B` Hades (tepat 1), `X` (tepat 1). P/B/X otomatis pindah kalau ditaruh lagi |
| Power-Up | `+` Bomb Up, `f` Fire Up, `s` Speed Up, `r` Remote Detonator, `h` Heart, muncul di lantai saat game dimulai |
| Validasi | `GameMap.validateLines` / `MapDraft.validate`: ukuran 14×10, jumlah spawn, block wajib, spawn tidak menumpuk, jalur BFS player → Boss dan → pintu keluar. Target yang tak terjangkau diberi kotak merah berkedip di editor |
| Simpan & muat | `config/custom/<nama>.txt` (format sama dengan `config/red_mountain.txt`); daftar map bawaan + kustom, hapus map kustom |
| Dipakai kembali | **MAINKAN** memulai game dengan map itu; "main lagi" dan restart tetap memakai map yang sama |

## Kontrol GUI
Klik kiri taruh (bisa diseret), klik kanan hapus, roda mouse / `[` `]` ganti palet, `1`–`9`/`0` palet,
panah/WASD + `Spasi` taruh, `Del` hapus, `V` validasi, `K` simpan, `L` muat, `G` mainkan, `Esc` menu.

## Konsep OOP
- **MVC**: `MapDraft` (model), `MapMakerController` (controller), `MapMakerPanel` / `ConsoleRenderer` (view) — dua tampilan berbagi satu logika.
- **Single source of truth**: validasi editor = validasi `GameMap` saat game dimuat.
- **Concurrency**: I/O file di thread terpisah, hasil ke EDT dengan `invokeLater`; method controller `synchronized`.
- **Exceptions**: `InvalidMapException` untuk file map yang tidak valid.
