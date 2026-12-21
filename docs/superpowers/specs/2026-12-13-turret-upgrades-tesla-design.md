# Upgrade turret Mk2/Mk3: jalur Tesla Coil

Status: **disetujui user 2026-12-13 14:14** ("setuju"), **dibangun 2026-12-13** (plan `docs/superpowers/plans/2026-12-13-turret-upgrades-tesla.md`; parameter Static Field bernama `static_*`, Overwatch lewat `WeaponType.steerable`, lihat ledger). Brainstorm: user 2026-12-13 13:55–14:01. Ini batch kelima sistem upgrade;
sistemnya (Augment Core, Mk2 = geo bersama dengan bone `mk2_*`, Mk3 dirakit di Part Assembler, riset lewat node Augment
Core, baris Upgrades di Codex) sudah ada sejak `2026-11-21-turret-upgrades-mg-shotgun-design.md`; Mk3 di Fortress 3x3
mengikuti `2026-12-12-turret-upgrades-anti-air-design.md`. Spec ini hanya menulis yang beda. Yang ditandai *(usulan)*
adalah keputusan saya yang user setujui sebagai paket (13:56 "petir custom", 14:00 "yaa boss kebal stun", 14:01 "B saja"),
bukan kata-kata user sendiri.

```
Tesla Coil Mk1 [Large 2x2] ─(+Augment Core Mk2)→ Tesla Coil Mk2 [Large 2x2] ─(+Augment Core Mk3 + 2 part)→ Thunderhead Obelisk [Fortress 3x3]
```

## 1. Intent

- **Mk2** (user): damage tidak naik, tapi jangkauan 20 blok, 8 petir, dan efek baru **Static Shock** yang men-stun musuh
  0,3 detik.
- **Thunderhead Obelisk** (Mk3, nama dari user): menara 3x3 yang menembakkan sinyal ion ke langit dan memanggil petir
  vertikal dari langit ke kerumunan dalam radius 32 blok, tanpa waktu tempuh. 5 sambaran; menumpuk di satu titik bila
  musuhnya berkumpul, menyebar acak bila musuhnya menyebar. Tiap sambaran meninggalkan **Static Field** 5 detik (user 19:11, semula 3) di tanah
  yang menyetrum dan **men-stun** (user 14:00: "static field ngasih stun juga bukan slowness, jadi crowd control banget").
- Alasannya (user): skala yang terasa seperti superweapon 3x3, untuk menahan raid dan horde besar.

## 2. Goals

1. Dua weapon module baru: `tesla_turret_mk2` (`BaseKind.LARGE`) dan `thunderhead_turret` (`BaseKind.FORTRESS`,
   floor only). Nama tampilan: "Tesla Coil Mk2", "Thunderhead Obelisk"; Mk1 jadi "Tesla Coil Mk1" seperti Mk1 lain yang
   punya Mk2 (baris "Formerly" tetap menyebut nama 0.5).
2. Mekanik **stun** baru yang dipakai bersama oleh Mk2 dan Thunderhead.
3. Jalan seperti turret lain: Overwatch, Control Hub, Feed Hub (FE), modul, filter target, otomasi station, JEI, Codex,
   riset, config stat, Target Dummy.

## 3. Non-goals

- Petir vanilla (`LightningBolt`): tidak (user 13:56 "petir custom"). Tanpa api, tanpa konversi mob (creeper charged,
  babi jadi piglin, villager jadi witch).
- Mk2/Mk3 turret lain. Slowness di Static Field: tidak (diganti stun).

## 4. Anti-goals

- Boss yang bisa di-stun: tidak boleh (user 14:00). Boss tetap kena damage.
- Musuh yang bisa dikunci stun selamanya oleh beberapa Coil atau field yang bertumpuk: tidak boleh (aturan kebal, §6.1).
- Stun atau damage ke yang bukan target sah turret (villager saat raid, hewan peliharaan, pemain yang tidak ditarget):
  tidak boleh.
- Mk2 yang tampak sama persis dengan Mk1: tidak boleh (bone `mk2_*`). Efek atau suara vanilla: tidak boleh (PLAN §1).

## 5. Constraints

PLAN §1 dan §9: kode client hanya di package client, semua angka di JSON dan config stat, budget performa (partikel dan
suara per turret). Model lewat generator blockout (`tools/blockout/design_weapons.py`, `gen_some.py`; awas drift geo
missile, lihat memory). Suara lewat alur Hybrid SFX di CLAUDE.md (guntur = organik, wajib berangkat dari sampel; take
`sfx/tesla_coil_generated.wav` dan potongan Tesla yang sudah ada jadi bahan awal). Commit hanya bila user minta.

## 6. Desain

### 6.1 Stun (bersama)

- Mob yang ter-stun: tidak bergerak (gerak horizontal 0, navigasi berhenti), tidak menyerang (melee, panah, sihir), creeper
  berhenti menyala (fuse tidak naik). Gravitasi tetap (mob di udara jatuh). Efek visual: percikan listrik biru di badan.
- Implementasi *(keputusan saya)*: tracker sendiri seperti `TurretBurn` (bukan `MobEffect` vanilla, supaya tidak ada ikon
  efek vanilla dan tidak bisa diminum susu), misal `TurretStun.stun(entity, ticks)`, dengan sinkron ke klien untuk visual.
- **Boss** (`Tags.EntityTypes.BOSSES`): tidak pernah ter-stun, tetap kena damage.
- **Kebal**: setelah stun berakhir, mob kebal stun **20 tick** (1 dtk); stun baru selama itu diabaikan. Stun baru saat
  mob masih ter-stun tidak memperpanjang (tidak menumpuk). Angka di config.
- Pemain (bila filter men-target pemain): ikut ter-stun sebisanya; detailnya diserahkan ke builder (§8).

### 6.2 Tesla Coil Mk2

- `tesla_mk2.json`, tipe `bastion:tesla` yang sama, geo bersama Mk1 + bone `mk2_*` (pelat armor, hazard band, sepola
  Mk2 lain).
- Dari user: damage **10** (tetap), range **20**, `bolts` **8**, tiap petir yang kena men-stun **6 tick** (param
  `stun_ticks`; Mk1 = 0 = tanpa stun).
- *(usulan)* `bolts_per_target` **3** (Mk1 2), supaya satu target/boss kena 30 per tembakan, bukan 20.
  `energy_per_shot` **4800** (Mk1 3000). `charge_ticks`, `fire_interval`, kapasitas dan `max_input` sama dengan Mk1.

### 6.3 Thunderhead Obelisk (Mk3)

**Tampilan:** obelisk tinggi di atas Fortress 3x3 dengan mahkota/antena pemancar di puncak. Saat charge, sinyal ion
(berkas lurus biru-putih) naik dari puncak ke langit. Bentuk final lewat **render blockout yang disetujui user dulu**,
seperti Skyguard. Tidak berputar (`turn_speed` 0, seperti Mk1).

**Perilaku** (tipe baru `bastion:thunderhead`):

1. Hanya target **darat** (user 14:08; `MortarWeapon.grounded`, seperti Javelin) yang sah dalam **32 blok** dari obelisk dan berdiri **di bawah langit terbuka** (`JavelinWeapon.openSky`). Obelisk
   sendiri harus melihat langit (puncaknya, seperti `siloSeesSky`); tanpa itu state "langit tertutup" dan tidak menembak.
   Tidak perlu garis pandang dari obelisk ke target (petir datang dari langit).
2. *(usulan)* Charge **40 tick** (sinyal ion naik), lalu **5 sambaran** berjeda **4 tick** (total ±1 dtk). Siklus diulang
   tiap **120 tick** (6 dtk) bila masih ada target.
3. Tiap sambaran memilih **satu target sah acak** saat sambaran itu jatuh (bukan saat charge mulai), dari semua target sah
   yang memenuhi poin 1; target yang sama boleh terpilih lagi. Jadi musuh yang berkumpul = petir menumpuk, musuh menyebar =
   petir menyebar (user). Target mati atau keluar sebelum gilirannya: pilih lagi; tidak ada target sama sekali: sisa
   sambaran batal.
4. *(usulan)* Sambaran: **24** damage langsung ke target + ledakan radius **3** ke target sah lain (`blast_edge_damage`
   **12** di tepi, linear seperti Javelin), tanpa merusak blok, tanpa api. Target langsung ter-stun **6 tick** (aturan §6.1).
4b. **Petir bisa terhalang musuh terbang** (user 14:08): petir turun lurus dari langit ke target darat; musuh terbang
   pertama di kolom itu (hitbox-nya memotong garis petir) menerima sambaran: 24 damage langsung, stun 6 tick (boss kebal),
   dan ledakan radius 3 di titik itu. Petir berhenti di sana: target darat di bawahnya tidak kena dan **tidak ada Static
   Field**. *(keputusan saya)* Hanya **target sah** turret yang menghalangi; yang bukan target (kelelawar, burung beo
   peliharaan, allay) ditembus petir tanpa luka. Mob terbang tidak pernah dipilih sebagai sasaran.
5. **Static Field** di titik sambaran (di tanah di bawah target), **100 tick** (5 dtk), lingkaran radius **5** (user 2026-12-13 19:11; semula 60 tick, radius 2,5)
   blok. Tiap **10 tick** (0,5 dtk): **2** damage + stun **6 tick** ke target sah di dalamnya (user 14:01 memilih "B":
   berkedip, aturan kebal §6.1 tetap berlaku, jadi musuh beku 0,3 dtk lalu bisa jalan ±1 dtk dan masih bisa merayap
   keluar). Field yang bertumpuk: satu mob kena paling banyak satu pulse per 10 tick. Hanya target sah, bukan semua yang
   berdiri di situ (beda dengan petak api Mortar). Mekaniknya memakai ulang `FirePatches` (patch jenis baru atau kelas
   saudara).
6. *(usulan)* FE: `energy_per_shot` **15000** (dibayar saat charge mulai), `energy_capacity` **60000**, `max_input`
   **4000**. Tanpa FE cukup → NO_AMMO.
7. *(usulan)* **Overwatch**: satu tekan = satu siklus ke titik crosshair (dalam jangkauan, di bawah langit terbuka, seperti
   Javelin); kelima sambaran jatuh di titik itu dengan sebaran acak kecil (±1,5 blok), tiap sambaran tetap meninggalkan field.

**Hitungan kasar:** satu musuh sendirian: 5 × 24 = 120 per 6 dtk (+ field). Kerumunan rapat: tiap sambaran juga meledak dan
meninggalkan field.

**Klien:** petir vertikal custom (zig-zag tebal dari ±40 blok di atas target ke tanah, warna `energy_color` Tesla,
`ArcRenderer` atau turunannya), kilat di tanah, cincin kejut; field = cakram percikan listrik biru di tanah selama 3 dtk;
suara guntur custom (hybrid dari sampel) dan desis field yang pelan; paling banyak satu bunyi sambaran per tick per turret.

### 6.4 Resep, part, riset, Codex

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `tesla_turret` + `augment_core_mk2` | `tesla_turret_mk2` |
| Part Workstation | bahan mentah *(usulan, builder memilih sepola part Mk3 lain)* | 2 part baru *(usulan: `thunderhead_spire` "Storm Spire", `thunderhead_uplink` "Ion Uplink")* |
| Part Assembler | `tesla_turret_mk2` + `augment_core_mk3` + 2 part | `thunderhead_turret` |

- Riset: node `augment_core_mk2`/`augment_core_mk3` yang sudah ada membuka item dan part baru (`treeIsWhole`). Memasang
  Thunderhead butuh Fortress Turret Base.
- Codex: halaman Tesla dapat baris Upgrades. JEI, config stat, en_us + id_id (teks ability Mk2 menyebut stun 0,3 dtk dan
  boss kebal; Thunderhead menyebut langit terbuka, 5 sambaran, field yang men-stun), tab creative, showcase
  `-Pshowcase=upgrades` (+2 slot; Thunderhead dengan kerumunan zombie), `docs/TURRET_ROSTER.md`, changelog, teks store,
  TESTING, HANDOFF.

### 6.5 Rilis

*(usulan)* 0.6.1, versi diputuskan saat user minta commit.

## 7. Acceptance (GameTest)

1. Mk2: 10 per petir, range 20 (mob di 18 blok kena, Mk1 tidak), sampai 8 petir, maks 3 per target.
2. Stun: zombie yang kena petir Mk2 tidak bergerak horizontal dan tidak melukai villager di sebelahnya selama 6 tick;
   creeper ter-stun tidak meledak; Wither tidak ter-stun tetapi kena damage; kena lagi dalam 20 tick setelah stun habis
   tidak men-stun.
3. Thunderhead: 5 sambaran ke satu target sendirian (semua di target itu); mob terbang yang sendirian tidak pernah
   disambar; phantom tepat di atas zombie menerima sambaran, zombie tidak kena dan tidak ada field; kelelawar di atas zombie
   tidak menghalangi; target di bawah atap tidak pernah disambar;
   obelisk beratap tidak menembak; tidak ada api dan tidak ada konversi (creeper tidak jadi charged).
4. Static Field: muncul di titik sambaran, men-stun dan melukai zombie di dalamnya, tidak menyentuh villager/hewan yang
   bukan target, hilang setelah 60 tick; dua field bertumpuk tidak menggandakan pulse.
5. Resep station membuat keduanya; riset membuka semuanya; `treeIsWhole` lolos; `geo_check` total 0; suite penuh hijau.

## 8. Diserahkan ke builder

Bentuk akhir model dan tekstur (blockout disetujui user dulu), nama bone, struktur kelas stun/field, isi paket klien, stun
pada pemain, bahan resep part, VFX dan potongan suara (lewat alur Hybrid SFX), susunan test.

## 9. Approaches

**Petir** (user 13:56): petir custom (dipilih) vs petir vanilla `LightningBolt` (ditolak: api, konversi mob, aturan NO-VANILLA).

**Stun field** (user 14:01): A beku penuh 3 dtk (ditolak, terlalu kuat) vs **B berkedip** dengan aturan kebal (dipilih).

**Mob terbang** (user 14:08): hanya darat yang dipilih, tetapi musuh terbang di kolom petir menghalangi dan menerima
sambaran tanpa field (dipilih) vs ikut dipilih sebagai sasaran (ditolak).

**Stun teknis** *(keputusan saya)*: tracker sendiri seperti `TurretBurn` (dipilih) vs `MobEffect` custom (ikon efek,
susu menghapus, lebih banyak permukaan vanilla) vs `setNoAi` sementara (merusak state AI mob lain).
