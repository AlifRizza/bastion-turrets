# Overhaul plasma, bagian 1: jalur Plasma Repeater (Superheated, Mk2, Hyperion Plasma Array)

Status: **dibangun 2026-12-24, belum di-commit** (keputusan saat membangun: ledger `.superpowers/sdd/2026-12-23-plasma-repeater-overhaul/progress.md`). Disetujui user 2026-12-23 23:48 ("setuju", termasuk dua perubahan Meltdown di §6.3 dan §7). Brainstorm: user 23:37–23:40. Batch ketujuh sistem upgrade; sistemnya (Augment
Core, Mk2 = geo bersama dengan bone `mk2_*`, Mk3 dirakit di Part Assembler, riset lewat node Augment Core, baris Upgrades
di Codex) sudah ada sejak `2026-11-21-turret-upgrades-mg-shotgun-design.md`; contoh terbaru:
`2026-12-22-turret-upgrades-salvo-pod-design.md`. Spec ini hanya menulis yang beda. *(usulan)* = keputusan saya, bukan kata
user. Jalur Plasma Cannon mendapat spec sendiri sesudah ini (§3).

```
Plasma Repeater Mk1 [1x1] ─(+Augment Core Mk2)→ Plasma Repeater Mk2 [1x1] ─(+Augment Core Mk3 + 2 part)→ Hyperion Plasma Array [Large 2x2]
```

## 1. Intent

User: turret plasma sekarang "kurang ada pembeda", hanya punya AoE, dan harus terasa sci-fi. Jalur Repeater jadi **pelunak**:
tembakan cepat menumpuk debuff **Superheated** yang melelehkan armor dan membuat target lebih sakit oleh serangan apa pun,
jadi turret lain ikut lebih kuat. Mk3 meledakkan tumpukan itu secara berantai (**Plasma Meltdown**).

## 2. Goals

1. Debuff bersama Superheated, dipasang oleh ketiga turret jalur ini, juga Mk1 yang sudah rilis.
2. Dua weapon module baru: `plasma_repeater_turret_mk2` (1x1) dan `hyperion_array_turret` (`BaseKind.LARGE`). Nama:
   "Plasma Repeater Mk2", "Hyperion Plasma Array"; Mk1 jadi "Plasma Repeater Mk1".
3. Jumlah stack dan keadaan meleleh **terbaca di layar** pada mob mana pun.
4. Jalan seperti turret lain: Overwatch, Control Hub, Feed Hub, modul, filter, otomasi station, JEI, Codex, riset, config stat,
   Target Dummy.

## 3. Non-goals

- Area di tanah. Genangan plasma Hyperion dibuang (user 23:39 "A": area di tanah hanya di Plasma Cannon Mk3; alasannya
  tumpang tindih dengan Mortar, seperti napalm yang ditolak 2026-12-22).
- Plasma Cannon Mk1–Mk3 (tarikan, Ionized Searing, supernova): spec berikutnya. Keputusan yang sudah ada untuknya: DOT hijau,
  boss tidak ditarik, tanah terbakar hanya di Mk3.
- Perubahan damage, laju, jangkauan, atau panas Mk1.

## 4. Anti-goals

- Stack, Meltdown, atau tularannya mengenai yang bukan target sah turret penembaknya.
- Rantai Meltdown yang tidak pernah berhenti, atau yang menghabisi kerumunan 100 HP dalam sekejap (§7).
- Superheated yang tampak seperti terbakar (Incinerator) atau stun (Tesla), dan Meltdown yang tampak seperti ledakan Plasma
  Cannon atau Repulsor.
- Efek atau suara vanilla, termasuk ikon atau partikel MobEffect di atas kepala mob.

## 5. Constraints

PLAN §1 dan §9: kode client hanya di package client, semua angka di JSON dan config stat, budget performa. CLAUDE.md: visual
sudah dipoles sejak versi pertama dan jelas beda dari turret lain; suara lewat alur Hybrid SFX. Bentuk Mk3 lewat **render
blockout yang disetujui user dulu**. Commit hanya bila user minta.

## 6. Desain

### 6.1 Superheated

Milik Bastion, bukan MobEffect (pola `TurretStun`/`TurretBurn`: map di server, paket sync ke client; susu tidak menghapusnya;
hilang saat dunia dimuat ulang).

- **Tambah stack:** tiap bola menambah **1** ke target yang kena langsung dan **1** ke tiap target yang kena splash. Damage
  sebuah hit dihitung dari stack **sebelum** hit itu, tetapi stack-nya sendiri tetap tercatat walaupun hit itu membunuh (untuk
  pemicu kedua Meltdown, §6.3).
- **Batas:** Mk1 menaikkan sampai **5**, Mk2 dan Hyperion sampai **8**. Hit Mk1 pada mob dengan 6–8 stack tidak menurunkannya.
  Stack dari beberapa turret digabung di mob yang sama.
- **Umur:** **100 tick** sejak tambahan terakhir (juga bila sudah di batas), lalu semua stack hilang sekaligus. Lebih lama dari
  pendinginan Repeater (60 tick) dan Hyperion (80 tick).
- **Armor:** −**8%** per stack, paling banyak −**60%** (5 stack = 40%), lewat modifier sementara pada atribut armor. Armor
  toughness tidak berubah.
- **Damage:** semua damage yang diterima mob itu, dari turret, pemain, atau apa pun, +**5%** per stack (5 = +25%, 8 = +40%),
  kecuali damage yang menembus invulnerability (`/kill`, void). Persen, bukan +1 per stack seperti usul awal: +1 membuat
  Incinerator 5 kali lebih kuat dan hampir tidak mengubah Cluster Battery (user menerima koreksi ini 23:39).
- **Slowness** hanya dari hit **Mk2 dan Hyperion**: mulai **3** stack level I, mulai **6** level II, selama stack hidup. Tanpa
  ikon dan partikel vanilla.
- **Jeda kebal vanilla** *(keputusan saya)*: tiap hit Bastion memulai jeda kebal vanilla, jadi pada mob yang terus ditembaki
  Repeater, pukulan 7 damage dari pemain tidak berpengaruh. Hit plasma jalur ini karena itu **tidak mengubah** jeda kebal
  target: setelah hit, jeda dan damage terakhir dikembalikan ke nilai sebelumnya, supaya serangan pemain dan mod lain masuk penuh. Turret
  lain tidak berubah.
- **Boss** kena semuanya. Wither mungkin hampir tidak melambat (gerakannya sendiri); itu diterima. Ender Dragon tetap tidak bisa
  ditembak turret biasa, seperti sekarang.
- **Pemain** yang jadi target sah (filter pemain, Overwatch dengan PvP) kena aturan yang sama. Bar armor vanilla ikut turun sendiri; tidak
  ada HUD baru *(keputusan saya)*.
- **Letak angka** *(keputusan saya)*: angka debuff bersama (8%, 60%, 5%, 100 tick, ambang Slowness) ada di config server Bastion seperti
  `stunImmunityTicks`, jadi satu nilai untuk semua. Batas stack, ada tidaknya Slowness, dan angka Meltdown milik tiap turret
  (JSON dan config stat).

### 6.2 Angka turret (user 23:40: "angka ikut dulu, adjustment setelah gw test langsung")

| | Mk1 | Mk2 | Hyperion |
|---|---|---|---|
| Damage / splash | 5 / 3 | 7 / 4 | 7 / 4 |
| Radius splash | 1,2 | 1,2 | 1,2 |
| fire_interval | 5 (4 per dtk) | 5 | 2 (10 per dtk) |
| Jangkauan | 24 | 24 | 32 |
| Kecepatan bola | 1,5 | 1,5 | 2,0 *(usulan)* |
| Panas *(usulan untuk Hyperion)* | seperti sekarang | seperti Mk1 | 2 per tembakan, −8 per dtk, vent 80 tick: ±8 dtk menembak |
| Ammo per tembakan | 0,1 Plasma Cell | 0,1 | 0,05 *(usulan)*: satu cell per 2 dtk |

### 6.3 Plasma Meltdown (hanya Hyperion)

1. **Pemicu:** hit Hyperion atau tularan Meltdown pada mob yang mencapai (atau sudah punya) **8 stack**. Hit Mk1/Mk2 tidak
   pernah memicunya, tetapi stack mereka ikut dihitung.
2. **Pemicu kedua** *(usulan, §7)*: mob yang **mati** dengan **3 stack atau lebih**, termasuk stack dari hit yang
   membunuhnya, bila hit itu dari Hyperion atau Meltdown.
3. Meledak **4 tick** setelah pemicu *(usulan)*, supaya rantainya terlihat merambat.
4. **8** damage plasma ke mob itu sendiri dan **semua** target sah dalam **2,5** blok (user). Modul damage menaikkannya. Tanpa
   knockback, tanpa merusak blok, tanpa cek garis pandang (aturan `Splash`).
5. **Menulari** **3 stack** (user) ke **2 target terdekat** *(usulan, §7)* di dalam radius itu yang tidak sedang meleleh.
6. **Meleleh:** stack mob itu habis, dan selama **40 tick** efek penuh 8 stack tetap berlaku (armor −60%, damage +40%, Slowness
   II), tetapi ia tidak menerima stack dan tidak bisa Meltdown lagi (user 23:40 "A"). Setelah itu mulai dari nol.
7. **Pindah target:** begitu targetnya meleleh, Hyperion memilih target sah lain yang tidak meleleh menurut prioritas filter.
   Bila tidak ada, ia terus menembak yang sama. Di Overwatch pengendali yang memilih.
8. Target sah memakai aturan peluru yang sudah ada (`Bullets.filtered`: pengendali dibekukan saat bolanya ditembakkan) dan ikut terbawa sepanjang rantai (tetap jalan bila turretnya
   hilang; Overwatch memakai aturan pengendalinya).

### 6.4 Tampilan dan suara

- **Superheated:** badan mob berpijar dari dalam dengan retakan plasma hijau yang makin rapat dan terang per stack, putih-hijau di
  8, dengan uap panas tipis. Bukan lidah api dan bukan percikan listrik. Harus terbaca siang dan malam, pada mob vanilla dan mod.
- **Meleleh:** putih-panas dengan tetesan plasma, meredup selama 2 detik.
- **Meltdown:** denyut ke dalam sesaat, lalu semburan plasma kecil sampai batas 2,5 blok, dan busur plasma ke 2 mob yang tertular,
  supaya arah rantainya terbaca. Jelas lebih kecil dan lebih cepat dari ledakan Plasma Cannon.
- **Hyperion:** gatling plasma multi-laras di Large Base, jelas lebih besar dari Repeater; laras dan coil makin terang sesuai panas.
- **Mk2:** bone `mk2_*` yang terlihat dari jarak main. **Suara:** tembakan Hyperion, Meltdown, dan vent berat; paling banyak 4
  bunyi Meltdown per 10 tick.

### 6.5 Resep, part, riset, dokumen

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `plasma_repeater_turret` + `augment_core_mk2` | `plasma_repeater_turret_mk2` |
| Part Workstation | bahan sepola part Mk3 Large lain | 2 part baru *(usulan: `hyperion_barrels` "Hyperion Barrel Array", `hyperion_core` "Cascade Core")* |
| Part Assembler | `plasma_repeater_turret_mk2` + `augment_core_mk3` + 2 part | `hyperion_array_turret` |

Riset, Codex, JEI, config stat, en_us + id_id, tab creative, showcase upgrades, `TURRET_ROSTER.md`, changelog, teks store, TESTING,
HANDOFF: seperti batch Salvo Pod. Tooltip menyebut Superheated dan Meltdown dengan angka dari data.

### 6.6 Performa

- Paling banyak **8 Meltdown per tick** per dunia; sisanya menunggu tick berikutnya. Tidak ada kerja per mob saat tidak ada yang
  Superheated (pola `STUNS.isEmpty()`).
- Sync hanya saat jumlah stack atau keadaannya berubah, bukan tiap hit.
- Batas partikel 1.500 dan dynamic light 24 tetap. Uji beban: 5 Hyperion melawan 300 zombie, MSPT dan FPS dicatat, tanpa "Can't keep
  up!".

### 6.7 Rilis

*(usulan)* Versi setelah 0.6.2. Kode mulai ditulis setelah 0.6.2 di-commit, supaya dua versi tidak tercampur.

## 7. Simulasi Meltdown

Satu Hyperion, zombie diam (armor 2) acak dalam radius 6. Detik sampai semuanya mati:

| Kerumunan | Ide awal | Usulan (menular ke 2, mati juga meledak) |
|---|---|---|
| 20 zombie 20 HP | 4,6 (**0** Meltdown) | 2,7 |
| 60 zombie 20 HP | 13,6 (**0** Meltdown) | 2,3 |
| 150 zombie 20 HP | 18,2 (**0** Meltdown) | 1,8 |
| 60 zombie 50 HP | 3,8 | 6,3 |
| 20 zombie 100 HP | 15,4 | 15,2 |
| 60 zombie 100 HP | 6,9 | 16,6 |
| 150 zombie 100 HP | 2,2 | 7,9 |

Ide awal (menulari semua, hanya di 8 stack) punya dua masalah: zombie 20 HP mati oleh 3 bola sebelum mencapai 8 stack, jadi ciri
khas Mk3 tidak pernah terlihat; dan kerumunan padat 100 HP habis dalam 2 detik. Mob asli bergerak, jadi angka di game akan berbeda.

## 8. Acceptance (GameTest)

1. Mk1: 5 hit = 5 stack, tidak pernah 6; armor −40%; damage 10 dari sumber lain jadi 12,5 sebelum armor; hilang 100 tick setelah hit
   terakhir; tanpa Slowness.
2. Mk2: 7 damage; 8 stack = armor −60% dan +40%; Slowness I di 3, II di 6; tidak pernah Meltdown.
3. Splash memberi 1 stack ke tetangga; villager di sebelah target tidak dapat stack dan tidak terluka.
4. Hyperion: mob di 8 stack meledak sekali, 8 damage ke semua target dalam 2,5 blok, 3 stack ke tepat 2 terdekat; lalu 40 tick
   meleleh dengan efek penuh, tanpa stack baru; sesudahnya menumpuk dari 0.
5. Zombie 20 HP yang mati oleh bola Hyperion ketiga (3 stack, termasuk bola itu) meledak; mati oleh bola kedua, atau dibunuh Mk2 dengan
   3 stack, tidak. Pukulan pemain 7 damage pada mob yang terus ditembaki Hyperion masuk penuh, dengan bonus stack.
6. Rantai: baris mob dengan 5 stack berjarak 2 blok meledak berurutan, masing-masing paling banyak sekali, lalu berhenti.
7. Hyperion pindah ke target lain saat targetnya meleleh; dengan satu target ia tetap menembak.
8. Boss dapat armor shred, damage, dan Slowness. Paket sync bolak-balik benar. Resep, riset, `treeIsWhole`, `geo_check` 0, suite hijau.

## 9. Diserahkan ke builder

Bentuk akhir model dan tekstur (setelah blockout disetujui), cara menggambar pijar pada mob mod, nama param dan kelas, isi paket, bahan
part, jumlah laras, susunan test.

## 10. Approaches

**Setelah Meltdown** (user 23:40): **armor tetap meleleh 2 detik** (dipilih) vs bersih total (Mk3 jadi pelunak yang lebih lemah dari Mk2
melawan boss).

**Area di tanah** (user 23:39): **hanya di Cannon Mk3** (dipilih) vs semua tetap vs tidak ada.

**Rem rantai** *(keputusan saya, §7)*: **menular ke 2 terdekat** (dipilih: tetap 8 damage ke semua target di area, sesuai user) vs damage
dan tularan hanya ke 3 terdekat (simulasi: 150 zombie 100 HP butuh ±40 dtk) vs tanpa rem (150 zombie 100 HP habis dalam 2 dtk).

**Teknis debuff** *(keputusan saya)*: **kelas sendiri seperti `TurretStun`** (dipilih: pola yang sudah teruji, tanpa ikon, susu tidak
menghapusnya) vs MobEffect terdaftar (muncul sebagai ikon, dan 8 tingkat plus keadaan meleleh tidak muat) vs memakai `TurretBurn` (aturannya
"tidak menumpuk" dan kebal api).
