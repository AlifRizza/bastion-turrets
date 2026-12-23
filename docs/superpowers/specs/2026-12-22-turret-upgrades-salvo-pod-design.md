# Upgrade turret Mk2/Mk3: jalur Salvo Pod

Status: **dibangun 2026-12-22, belum di-commit** (keputusan saat membangun: ledger `.superpowers/sdd/2026-12-22-turret-upgrades-salvo-pod/progress.md`). **Disetujui user 2026-12-22 14:00** ("setuju tapi tidak ada batas damage per mob"). Brainstorm: user 13:48–13:54. Ini batch keenam sistem upgrade; sistemnya
(Augment Core, Mk2 = geo bersama dengan bone `mk2_*`, Mk3 dirakit di Part Assembler, riset lewat node Augment Core, baris
Upgrades di Codex) sudah ada sejak `2026-11-21-turret-upgrades-mg-shotgun-design.md`. Spec ini hanya menulis yang beda.
Yang ditandai *(usulan)* adalah keputusan saya, bukan kata-kata user.

```
Salvo Pod Mk1 [1x1] ─(+Augment Core Mk2)→ Salvo Pod Mk2 [1x1] ─(+Augment Core Mk3 + 2 part)→ Devastator Cluster Battery [Large 2x2]
```

## 1. Intent

- **Mk2** (user): roket yang sama tetapi lebih keras (12 langsung + 16 ledakan, radius 4,5), salvo 4 roket lebih cepat, dan
  tiap ledakan meninggalkan **shrapnel** yang melukai mob di sekitarnya selama 1,5 detik. Shrapnel, bukan napalm: napalm
  tumpang tindih dengan petak api Mortar (user 13:52).
- **Devastator Cluster Battery** (Mk3, nama dari user): 4 roket induk raksasa sekaligus; di udara, ±12 blok di atas area
  target, masing-masing pecah jadi 6 bom mini. Total 24 ledakan yang menutup area luas secara merata, jangkauan 56 blok.
- Alasannya (user): membersihkan ratusan mob sekaligus, taktis dan penghancur kerumunan.

## 2. Goals

1. Dua weapon module baru: `rocket_launcher_turret_mk2` (1x1) dan `cluster_battery_turret` (`BaseKind.LARGE`). Nama
   tampilan: "Salvo Pod Mk2", "Devastator Cluster Battery"; Mk1 jadi "Salvo Pod Mk1" seperti Mk1 lain yang punya Mk2
   (baris "Formerly" tetap menyebut nama 0.5).
2. Area **shrapnel** di tanah, memakai ulang mekanisme Static Field.
3. Jalan seperti turret lain: Overwatch, Control Hub, Feed Hub, modul, filter target, otomasi station, JEI, Codex, riset,
   config stat, Target Dummy.

## 3. Non-goals

- Napalm atau api apa pun. Shrapnel di Mk3 *(usulan: tetap ciri khas Mk2)*.
- Mk2/Mk3 untuk Hydra Missile Pod atau turret lain. Kerusakan blok.
- Perubahan angka Salvo Pod Mk1.

## 4. Anti-goals

- Damage ke yang bukan target sah turret (villager, hewan peliharaan, pemain yang tidak ditarget): tidak boleh, juga dari
  shrapnel dan bom mini. Pengecualian yang sudah ada: tembakan Overwatch memakai aturan pengendalinya, seperti semua turret.
- Bom mini yang menumpuk di satu titik atau meninggalkan lubang besar di area: tidak boleh ("sebaran yang rata", user).
- Roket induk yang menabrak atap atau tembok karena jalurnya tidak dicek: tidak boleh.
- Lag server atau efek lain hilang saat 24 ledakan terjadi: tidak boleh (§6.5).
- Mk2 yang tampak sama persis dengan Mk1. Efek atau suara vanilla (PLAN §1).

## 5. Constraints

PLAN §1 dan §9: kode client hanya di package client, semua angka di JSON dan config stat, budget performa. Model lewat
generator blockout (awas drift geo missile, lihat memory). Suara lewat alur Hybrid SFX di CLAUDE.md: ledakan = organik,
wajib berangkat dari sampel (take roket yang sudah ada di `sfx/` jadi bahan awal). Commit hanya bila user minta.

## 6. Desain

### 6.1 Salvo Pod Mk2

- `rocket_launcher_mk2.json`, tipe `bastion:rocket_launcher` yang sama, geo bersama Mk1 + bone `mk2_*`.
- Dari user: damage **12**, `splash_damage` **16**, `splash_radius` **4,5**.
- *(usulan)* **Salvo lebih cepat**: satu putaran salvo **108 tick** (5,4 dtk; Mk1 144 tick = 7,2 dtk). Mode tunggal tetap
  **36 tick**. Param baru untuk jeda isi ulang per tabung di mode salvo (Mk2 **27**, Mk1 **36** = perilaku sekarang). Akibat
  yang disengaja: di Mk2 salvo ber-DPS lebih tinggi dari mode tunggal; di Mk1 tetap sama (user 10-14).
- Modul fire-rate mempercepat keduanya seperti sekarang. Range 40, kecepatan roket, knockback, `min_range` 4 = Mk1.

### 6.2 Shrapnel

- Saat roket Mk2 meledak, area shrapnel muncul di tanah di bawah titik ledakan (paling jauh 4 blok di bawahnya; ledakan
  lebih tinggi di udara tidak meninggalkan apa-apa, sama dengan Static Field).
- Durasi **30 tick** (1,5 dtk, user). *(usulan)* radius **4,5** (= ledakannya), **2** damage tiap **10 tick**: 3 pulse,
  yang pertama bersamaan dengan ledakan. Tanpa stun, tanpa slowness, tanpa api.
- Area yang bertumpuk menjumlahkan damage penuh, seperti Static Field (user 2026-12-13 19:45). Salvo 4 roket ke satu titik
  = sampai 24 tambahan per mob.
- Hanya target sah; aturan target diambil saat ledakan (tetap jalan bila turretnya hilang; tembakan Overwatch memakai aturan
  pengendalinya, seperti ledakan roketnya).
- Modul damage ikut menaikkan damage shrapnel *(usulan)*.
- **Visual:** serpihan logam berpijar oranye terlempar dari ledakan lalu menancap di tanah, meredup selama 1,5 dtk, dengan
  pinggiran area yang jelas terlihat (user selalu meminta AoE yang terbaca).

### 6.3 Devastator Cluster Battery (Mk3)

**Tampilan:** baterai 4 tabung raksasa di atas Large Base 2x2, jelas lebih besar dari Salvo Pod, dengan 4 hulu ledak yang
terlihat di mulut tabung. Bentuk final lewat **render blockout yang disetujui user dulu**.

**Perilaku** (tipe baru `bastion:cluster_battery`):

1. **Sasaran** *(usulan)*: target **darat** sah (`MortarWeapon.grounded`) dalam **56 blok** (user) dan di luar
   `min_range` **8**. Pusat area = target dengan target sah terbanyak dalam radius sebaran; kerumunan yang
   sedang dituju salvo lain jadi pilihan terakhir (keduanya aturan Javelin). Pencarian ini
   harus tetap murah untuk ratusan mob: hitung lewat grid, bukan membandingkan semua pasangan.
2. **Tinggi pecah** (user 13:53 memilih "A, menyesuaikan tinggi"): **12 blok** di atas pusat area. Bila ada atap, pecah tepat
   di bawahnya (1 blok di bawah balok pertama). Ruang kurang dari **4 blok** → pusat itu tidak bisa ditembak.
3. **Jalur**: roket induk terbang melengkung dari tabung ke titik pecahnya. Jalur dicek sebelum menembak: coba lengkungan
   tinggi dulu, lalu yang lebih datar (untuk gua dan ruangan). Tidak ada jalur yang bebas → pilih pusat lain, atau tidak
   menembak. Garis pandang ke target sendiri tidak diperlukan (bisa menembak lewat atas tembok).
4. **Tembakan**: 4 roket induk keluar bersamaan ke **4 titik pecah** yang berjarak ±setengah radius sebaran dari pusat, semua
   setinggi titik pecah pusat. Ruang dan jalur dicek per titik; titik yang terhalang diganti titik pusat, dan bila pusat
   sendiri terhalang turret tidak menembak pusat itu. Bila satu roket induk tetap menabrak sesuatu di jalan (blok baru, misalnya),
   ia pecah di tempat itu.
5. **Sebaran**: 24 titik jatuh dibagi merata di lingkaran radius **10** *(usulan)* pada tinggi pecah 12; radius mengecil
   sebanding dengan tinggi pecah (4 blok tinggi → ±3,3 blok). Pola merata dengan sedikit acak, 6 titik terdekat untuk tiap
   roket induk. Bom jatuh dari titik pecah ke titiknya dan meledak di blok atau target sah pertama yang ditemui,
   termasuk mob terbang dan mob di dalam `min_range` (aturan roket Salvo Pod: filter turret, bukan aturan membidik).
6. **Damage** (user 13:54 memilih "A, seimbang: kebanyakan zombie biasa mati dalam satu salvo", saat itu ditulis 24 dmg):
   tiap bom **80** di pusat (user 15:31 "naikkan lagi damagenya", setelah tes dengan zombie 50 HP; simulasi: 82% zombie 50 HP
   mati dalam satu salvo). Semula **32** (disetujui 14:00; koreksi: simulasi menunjukkan 24 hanya membunuh ±29% zombie, 32 ±80%), radius **3,5**,
   melemah linear sampai nol di tepi (`BastionExplosion`, seperti roket sekarang), *(usulan)* knockback kecil 0,3. Tidak
   merusak blok.
   **Tidak ada batas damage per mob** (user 14:00): semua bom yang bertumpuk dihitung penuh, juga di bawah atap rendah, di mana
   24 bom yang berdesakan bisa memberi ±230 (dengan 80 dmg: ±575) ke mob di tengah. Disengaja.
7. **Jeda**: **160 tick** (8 dtk). **Ammo** *(usulan)*: 4 Rockets per tembakan (item Salvo Pod); kurang dari 4 → NO_AMMO,
   tidak menembak sebagian. Tanpa FE. Hanya satu mode (tidak ada tombol Single/Salvo).
8. **Ledakan beruntun rapat**: 24 ledakan terjadi dalam ±8 tick, bukan satu tick *(usulan)*: terasa serentak, tetapi beban
   server dan suaranya terbagi.
9. *(usulan)* **Overwatch**: satu tekan = satu tembakan ke titik crosshair, dengan syarat ruang 4 blok dan jalur
   yang sama; jangkauan ikut pengali Overwatch (×1,5 = 84 blok), jadi kecepatan dan busur roket induk harus sampai ke sana; HUD menggambar busurnya seperti Mortar bila bisa.

**Simulasi** (tempat terbuka, 24 bom merata di radius 10, zombie 20 HP dengan armor 2 tersebar acak dalam radius 9, semua bom
meledak di tanah): 24 dmg → rata-rata 18 per zombie, 29% mati; 28 → 59%; **32 → rata-rata 24, 80% mati**; 36 → 89%. Tidak ada
zombie yang lolos tanpa luka. Bom yang mengenai badan mob langsung membuat hasil di kerumunan padat sedikit lebih tinggi.
Angka akhir diuji di game.

**Klien:** roket induk besar dengan jejak asap tebal; saat pecah: kilat + 6 bom kecil bercahaya yang memencar; ledakan bom
versi kecil dari ledakan roket. Suara: peluncuran berat, letupan pecah, rentetan ledakan (paling banyak 4 bunyi ledakan per
tembakan) + gema. Guncangan kamera sekali per tembakan, tidak dijumlahkan.

### 6.4 Resep, part, riset, Codex

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `rocket_launcher_turret` + `augment_core_mk2` | `rocket_launcher_turret_mk2` |
| Part Workstation | bahan mentah sepola part Mk3 Large lain | 2 part baru *(usulan: `cluster_tubes` "Cluster Tubes", `cluster_warheads` "MIRV Warheads")* |
| Part Assembler | `rocket_launcher_turret_mk2` + `augment_core_mk3` + 2 part | `cluster_battery_turret` |

Riset: node `augment_core_mk2`/`mk3` yang sudah ada membuka item dan part baru (`treeIsWhole`). Codex, JEI, config stat,
en_us + id_id (nama Inggris di keduanya), tab creative, showcase `-Pshowcase=upgrades` (+2 slot, Mk3 dengan kerumunan
zombie), `docs/TURRET_ROSTER.md`, changelog, teks store, TESTING, HANDOFF.

### 6.5 Performa

- Batas PLAN §9 tetap: partikel global 1.500, dynamic light 24. Satu tembakan Mk3 paling banyak memakai sepertiga plafon
  partikel; bom mini tidak masing-masing menyalakan dynamic light (cukup satu per roket induk).
- Uji beban: 1 lalu 5 Cluster Battery melawan 300 zombie, MSPT sebelum dan sesudah dicatat; tidak ada "Can't keep up!".

### 6.6 Rilis

*(usulan)* 0.6.2, sebelum 0.7.0 hybrid. Versi diputuskan saat user minta commit.

## 7. Acceptance (GameTest)

1. Mk2: kena langsung 12, ledakan 16 di pusat, mob 4 blok dari ledakan terluka (Mk1 tidak); salvo berjarak 108 tick, tunggal
   36; salvo Mk1 tetap 144.
2. Shrapnel: zombie yang masuk area setelah ledakan terluka 2 per pulse, berhenti setelah 30 tick; dua area bertumpuk =
   dua kali damage; villager di dalamnya tidak terluka; tidak ada api; Blaze ikut terluka; roket Mk1 tidak meninggalkan area.
3. Mk3 di tempat terbuka: 4 roket induk dalam satu tick, pecah 12 blok di atas pusat, tepat 24 ledakan; tidak ada titik dalam
   radius 9 yang lebih jauh dari 3,5 blok dari ledakan terdekat (sebaran merata).4. Mk3 di bawah atap 8 blok: pecah di bawah atap, sebaran lebih sempit, atap tidak kena; ruang 3 blok: tidak menembak;
   jalur tertutup total: tidak menembak; tembok di antara turret dan target: tetap menembak lewat atasnya.
5. Mk3 memilih kerumunan terpadat, tidak pernah memilih mob terbang, memakai 4 Rockets, diam dengan 3 Rockets, jeda 160 tick;
   villager di tengah area tidak terluka; blok tidak rusak.
6. Resep station membuat keduanya; riset membuka semuanya; `treeIsWhole` lolos; `geo_check` total 0; suite penuh hijau.

## 8. Diserahkan ke builder

Bentuk akhir model dan tekstur (blockout disetujui user dulu), nama bone dan param, rumus lengkungan jalur, lead untuk
kerumunan yang bergerak, isi paket klien, bahan resep part, VFX dan potongan suara, susunan test.

## 9. Approaches

**Sisa ledakan Mk2** (user 13:52): napalm (ditolak user, tumpang tindih dengan Mortar) vs **shrapnel** (dipilih).

**Atap** (user 13:53): **menyesuaikan tinggi** (dipilih) vs wajib langit terbuka seperti Javelin (ditolak: mati di Nether).

**Kekuatan** (user 13:54): **seimbang, 8 dtk** (dipilih) vs ringan 5 dtk vs berat 12 dtk. Angka damage-nya dikoreksi
dari 24 ke 32 supaya cocok dengan hasil yang dipilih (§6.3 poin 6).

**Shrapnel teknis** *(keputusan saya)*: **perluas `StaticFields`** dengan jenis area (jenis damage, stun 0, event klien
sendiri) (dipilih: penumpukan, target sah, dan umur sudah benar dan teruji) vs kelas saudara (menyalin logika yang sama) vs
serpihan sebagai entity (puluhan entity per salvo).

**Bom mini teknis** *(keputusan saya)*: roket induk = entity sungguhan (4 buah), **bom mini = data `Bullets`** yang
diluncurkan dari titik pecah, lewat `Bullets.create` (dipilih: tanpa entity, sudah punya target sah dan blok; jejak di klien
harus dibuat karena `create` tidak mengirim apa pun ke klien, jadi ada paket baru dan PROTOCOL naik) vs 24 entity roket kecil (paling mudah dilihat, tetapi 28 entity per tembakan per turret) vs 24 ledakan terjadwal tanpa
proyektil (paling murah, tetapi bom tidak bisa tertahan atap atau mob).
