# Overhaul Repulsor: Repulsor Mk2 dan Repulsor Dome sebagai Mk3 (Deflector)

Status: **disetujui user** 2026-12-24 12:02 ("setuju, commit"). Brainstorm: 11:55–11:58. Yang bertanda *(usulan)* adalah keputusan saya yang belum
dibahas dengan user. Sistem upgrade, resep, riset, dan Codex: sama dengan jalur lain (`2026-12-23-plasma-repeater-overhaul-design.md`).

```
Repulsor Mk1 [1x1] ─(+Augment Core Mk2)→ Repulsor Mk2 [1x1] ─(+Augment Core Mk3 + part Dome)→ Repulsor Dome [Large 2x2]
```

Keputusan user yang sama hari: Makeshift tidak pernah punya upgrade; Fortress mungkin tidak, paling jauh Mk2.

## 1. Intent

Repulsor sekarang hanya mendorong. Jalurnya jadi **pelindung base**: mulai Mk2 ia juga memantulkan proyektil musuh kembali ke penembaknya.
Tetap tanpa damage sendiri; yang melukai musuh adalah tembakannya sendiri.

## 2. Goals dan non-goals

- Item baru: `repulsor_turret_mk2`. "Repulsor" jadi "Repulsor Mk1"; "Repulsor Dome" tetap namanya *(usulan)*.
- Repulsor Dome mendapat pemantul dan menjadi Mk3. Angka dorongannya yang sudah rilis tidak berubah *(usulan)*.
- Mk1: nama baru, dan dorongannya makin kuat makin dekat seperti Dome (user 2026-12-24 14:03), begitu juga Mk2. Selain itu tidak berubah.
- Bukan kebal total: serangan besar tetap bisa tembus (user: pilihan A, bertingkat).
- Bukan proyektil, jadi tidak dipantulkan: sinar Guardian, sonic boom Warden, gigi Evoker, ledakan creeper.

## 3. Mekanik

### 3.1 Dorongan Mk2

Seperti Mk1 dengan jangkauan, dorongan, dan kerucut lebih besar. **Mob berat** (`repulsorHeavyMobs`) yang diabaikan Mk1 ikut terdorong, separuh
dari yang diberikan Dome: 20% (Dome 40%, config `repulsorHeavyMobPush`) *(usulan)*.

### 3.2 Pemantul (Mk2 dan Dome)

Gelombang dorong hanya menyala tiap 1,5 atau 4 detik dan hanya bila ada mob di dekatnya, jadi pantulan adalah **reaksi terpisah**:

1. Tiap tick, turret yang menyala dan punya FE memeriksa proyektil musuh yang akan masuk radiusnya pada tick berikutnya. Yang dipakai adalah
   **lintasannya**, bukan posisinya, supaya peluru cepat tidak melompati radius.
2. Berlaku dari **segala arah**, tanpa menunggu turret berputar, dan tetap jalan saat turret sedang mengisi daya atau dikendalikan lewat Overwatch.
3. **Musuh** = penembaknya target sah turret itu (filter GUI, trusted, PvP). Proyektil tanpa penembak (dispenser), milik pemilik, pemain
   trusted, atau turret Bastion tidak disentuh. Tali pancing juga tidak.
4. Proyektil diarahkan ke badan penembaknya dengan kecepatan yang sama, dikoreksi untuk gravitasinya. Bila penembaknya sudah mati atau lebih
   dari 64 blok jauhnya: berbalik ke arah datangnya *(usulan)*.
5. Penembak lama dilepas, jadi proyektil bisa melukai penembaknya, dan musuh tidak menyalahkan pemain *(usulan)*. Proyektil pantulan **hanya mengenai target sah**:
   pemain, hewan peliharaan, dan villager di jalurnya dilewati.
   Trisula tetap milik pelemparnya *(review)*: Loyalty membawanya pulang, dan orang lain tidak bisa mengambilnya.
6. Peluru Shulker mengejar target dan akan berbelok lagi, jadi dihancurkan, bukan dipantulkan *(usulan)*. Begitu juga lingering potion dan bola
   api Ender Dragon, karena awan yang ditinggalkannya melukai siapa pun *(review)*. Ender pearl dan roket pendorong elytra dibiarkan lewat.
7. Tidak pernah dua kali: proyektil yang sudah dipantulkan diabaikan semua Repulsor. Dua turret yang berdekatan tidak membayar proyektil yang sama.
8. **Bola api pantulan tetap meledak** di tempat mendaratnya, dan merusak blok mengikuti gamerule `mobGriefing` seperti bola api biasa. Ghast mati oleh bola apinya sendiri; Blaze kebal terhadap miliknya.

### 3.3 Batas

Pemantul punya **muatan**: tiap pantulan memakai satu, lalu terisi lagi. Bila proyektil lebih banyak dari muatan, yang paling dekat didahulukan.
Range Module ikut memperbesar radiusnya; modul fire rate tidak mempercepat muatannya *(usulan)*. Creative Ammo membayar FE-nya.

### 3.4 Angka

| | Mk1 | Mk2 | Repulsor Dome (Mk3) |
|---|---|---|---|
| Jangkauan dorong | 5 blok, kerucut ±35° | 7 blok, ±45° | 9 blok, segala arah |
| Dorongan | 4 di tepi, sampai 9 | 6 di tepi, sampai 13 | 6 di tepi, sampai 15 di tengah |
| Mob berat | diabaikan | 20% | 40% |
| Jeda dorong / FE | 1,5 dtk / 500 | 1,5 dtk / 500 | 4 dtk / 2.000 |
| Radius pantul | – | 5 blok | 9 blok |
| Muatan pantul | – | 1, terisi tiap 0,5 dtk | 8, terisi 8 per detik |
| FE per pantulan | – | 200 | 200 |
| Penyimpanan FE | 10.000 | 15.000 *(usulan)* | 40.000 |

Semuanya di `turret_weapons/*.json` dan bisa diubah server.

### 3.5 Survival

- Mk2: Repulsor Mk1 + Augment Core Mk2 di Module Workstation, seperti Mk2 lain.
- Dome: Repulsor Mk2 + Augment Core Mk3 + **ketiga part lamanya** (Dome Core, Dome Pylons, Dome Mount) di Part Assembler *(usulan: supaya
  part yang sudah dimiliki pemain tidak jadi sampah; jalur lain memakai dua part)*.
- Riset: kartu Repulsor Dome dihapus dari tree; Dome dan part-nya terbuka lewat Augment Core Mk3, seperti Mk3 lain. Di Codex ia tampil di
  bagian Upgrades halaman Repulsor.
- **World lama:** Dome yang terpasang atau di peti tetap berfungsi dan langsung bisa memantulkan. Pemain yang sudah meriset Dome tetapi belum
  Augment Core Mk3 harus meriset Core itu untuk merakit Dome berikutnya; biaya riset lamanya tidak kembali. Ini ditulis di changelog.

## 4. Tampilan dan suara

- **Titik pantul:** sepotong perisai melengkung muncul tepat di permukaan radius, menghadap proyektil: riak putih-biru dari titik kena, pola sel halus,
  tepi memudar, hilang dalam ±0,4 dtk. Bukan kubah penuh, supaya beda dari semburan Dome, medan Ion, dan ledakan.
- **Jejak:** proyektil yang berbalik menyeret garis cahaya putih-biru sampai mendarat, jadi terlihat siapa yang kena balasannya.
- **Turret:** kilat singkat di emitter dan garis energi tipis ke titik pantul. Saat muatan habis, cahaya emitter meredup sampai terisi.
- Banyak pantulan sekaligus: paling banyak 32 riak, yang terlama dibuang dulu.
- **Model:** Mk2 = model Mk1 + bone `mk2_*` (cincin deflektor di sekitar corong dan strip pangkat). Model Dome tidak berubah *(usulan)*.
- **Suara baru:** dentang energi pendek dengan ekor whoosh, 3 variasi dan versi jauh, paling banyak 4 per tick; mengikuti alur SFX di `CLAUDE.md`.

## 5. Performa

Proyektil yang hidup dicatat saat masuk dan keluar world. Tanpa proyektil, pemantul tidak bekerja sama sekali, dan tidak ada pencarian entity per tick.
Uji beban: 10 Dome dan 200 skeleton yang menembak; target tambahan < 1 ms per tick.

## 6. Mod lain

Proyektil TaCZ dan Spore yang kucek adalah turunan `Projectile` vanilla, dengan penembak dan kecepatan yang bisa dibaca, jadi aturan yang sama
berlaku tanpa kode khusus. TaCZ mencari korbannya sendiri tanpa event vanilla, jadi pelurunya tidak bisa *melewati* villager di jalurnya, hanya
dicegah melukainya. **Belum terbukti** bahwa peluru TaCZ melukai penembaknya setelah berbalik; itu diuji di tugas pertama. Bila gagal, peluru itu
dihancurkan saja. Config server `repulsorIgnoredProjectiles` (daftar id, bawaan kosong) untuk proyektil mod yang bermasalah.

## 7. Acceptance

1. Mk2 melempar husk 5 blok jauhnya sekitar 8 blok; ravager bergeser sedikit dan tanpa damage. Mk1: husk 2 blok jauhnya terlempar ±7 blok, 4,5 blok ±4,5.
2. Panah skeleton dari 15 blok berbalik dan melukai skeleton itu; turret dan pemain di belakangnya utuh. Juga dari belakang turret.
3. Panah pemilik, pemain trusted, dispenser, dan roket turret lewat tanpa disentuh.
4. Villager di jalur pantulan tidak terluka.
5. Mk2: dari 5 panah serentak hanya 1 terpantul; Dome memantulkan 8 dari 10. Tanpa FE: tidak ada.
6. Proyektil 10 blok per tick tetap tertangkap. Bola api Ghast kembali. Peluru Shulker hancur.
7. Dua Dome berdekatan: satu proyektil hanya dibayar sekali.
8. World lama dengan riset Dome termuat tanpa error. Resep, riset, sync, `geo_check` 0, suite hijau, tampilan sama dengan Oculus + ImmediatelyFast.

## 8. Approaches

- **Reaksi per tick dengan muatan** (dipilih) vs pantulan ikut gelombang dorong (hampir semua panah lolos di antara dua gelombang) vs perisai permanen
  yang memantulkan semuanya (kebal total; ditolak user).
- **Memantulkan** (dipilih user) vs menghancurkan (lebih sederhana, tetapi itu ide turret 0.8.0).
- **Daftar proyektil hidup** (dipilih) vs mencari entity di sekitar tiap turret tiap tick (biaya tetap walaupun tidak ada yang menembak).

## 9. Rilis

0.6.4 *(usulan)*, setelah jalur plasma (0.6.3) di-commit. Ada paket baru, jadi server dan pemain update bersamaan.
