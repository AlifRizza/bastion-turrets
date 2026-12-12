# Upgrade turret Mk2/Mk3: jalur Machine Gun dan Shotgun

Status: disetujui user 2026-11-21 18:45 ("setuju"), builder check selesai. **Revisi 2026-11-21 21:31–21:41 (user): Flak
Cannon jadi explosive buckshot, turret baru Anti-Air** (bagian 7.3 dan 7.8; revisi disetujui user 21:49 "setuju", builder check selesai). Versi: **0.6.0** (roadmap PLAN §8: "Upgrade turret saja (Mk2/Mk3,
Augment Core)"). Brainstorm 2026-11-21 18:12–18:29. Yang ditandai *(usulan)* adalah keputusan saya, belum dikonfirmasi user.

## 1. Intent

Pemain bisa menaikkan turret yang sudah dipakainya, bukan cuma membuat turret lain. Dua langkah:

- **Mk2**: turret yang sama, lebih kuat. Base tetap 1x1, damage naik, model hampir sama dengan Mk1 tetapi tetap ada
  pembeda yang terlihat (user).
- **Mk3**: turret baru dengan **peran baru**, bukan sekadar versi lebih besar (user 18:24 "setuju, itu menarik"). Pindah
  ke Large Turret Base 2x2, model baru yang lebih gagah (user).

Batch ini hanya jalur **Machine Gun** dan **Shotgun** (user 18:25 "coba bikin machine gun dan shotgun dulu aja"). Sistemnya
dibuat umum supaya turret lain menyusul di 0.6.x tanpa membangun ulang.

Revisi 21:31 (user): turret baru **Anti-Air** (Large Base, hanya mob terbang, referensi gambar user: badan kotak berarmor,
mantlet bundar, empat laras) memegang urusan udara; karena itu desain Flak diubah supaya tidak kembar dengannya, dan
perannya jadi **explosive buckshot** (user 21:39): banyak pelet menyebar, tiap pelet meledak kecil, damage besar.

```
Machine Gun ─(+Augment Core Mk2)→ Machine Gun Mk2 ─(+Augment Core Mk3 + part Mk3)→ Autocannon   [Large Base 2x2]
Shotgun     ─(+Augment Core Mk2)→ Shotgun Mk2     ─(+Augment Core Mk3 + part Mk3)→ Flak Cannon  [Large Base 2x2]
```

## 2. Goals

1. Empat weapon module baru: `machine_gun_turret_mk2`, `shotgun_turret_mk2` (base 1x1, `BaseKind.STANDARD`),
   `autocannon_turret`, `flak_cannon_turret` (`BaseKind.LARGE`, floor only).
2. Dua item baru: `augment_core_mk2`, `augment_core_mk3`, umum untuk semua turret (keputusan 2026-10-23).
3. Mk2 dibuat di **Module Workstation**: weapon module Mk1 + Augment Core Mk2 *(usulan: station ini karena modul Mk1 → Mk2
   sudah naik di sini)*.
4. Mk3 dirakit di **Part Assembler**: weapon module Mk2 + Augment Core Mk3 + **part khusus Mk3** (user 18:29: yang berubah
   tier butuh part lain selain core). Part Mk3 dibuat di Part Workstation seperti part lain dan tampil 3D sebagai potongan
   model Mk3 (`parts.json`).
5. Autocannon: berat, damage per tembakan sangat besar, fire rate turun (user).
6. Flak Cannon: explosive buckshot, 12 pelet menyebar yang masing-masing meledak kecil di titik kena; damage besar,
   lawan kerumunan darat (user 21:39, 21:40 "pelletnya 12 aja").
6b. Anti-Air Turret (baru, bukan upgrade): Large Base, hanya menyerang mob terbang, 12 damage per tembakan, 3,5 tembakan
   per detik bergantian dari empat laras (user 21:31, 21:34 "large base").
7. Semua jalan seperti turret lain: Overwatch (kendali manual), Control Hub, Feed Hub, modul (Range, Damage, Penetrator,
   dll.), filter target, otomasi station, JEI, Codex, riset, part entity (0.5.2).

## 3. Non-goals

- Mk2/Mk3 turret lain (Gun, Flamethrower/Inferno, Laser Rifle, Mortar, Railgun, Tesla, Plasma Cannon, dan Mk2 turret
  lain): 0.6.x berikutnya, satu per satu.
- Hybrid (Fusion Core, Jackhammer = Shotgun + Machine Gun): 0.7.0. Nama Jackhammer tetap milik hybrid itu (user 18:25).
- Upgrade untuk turret makeshift: tidak ada (base makeshift memang tanpa tier/modul).
- Turun level (Mk3 → Mk2) atau mengembalikan bahan: tidak ada.
- Upgrade di tempat (klik kanan ke turret yang terpasang): tidak ada (user 18:37 "hanya station"); modul dicabut,
  di-upgrade di station, dipasang lagi, seperti modul biasa.

## 4. Anti-goals (gagal walau "jalan")

- Mk3 yang terasa seperti Mk2 yang dibesarkan. Autocannon harus terasa berat (dentuman, recoil besar, peluru tebal, impact
  besar); Flak harus terlihat menyemburkan pelet yang meledak-ledak kecil di sasaran.
- Flak dan Anti-Air yang mirip satu sama lain (bentuk atau peran).
- Anti-Air yang menembak mob darat, termasuk mob yang sekadar melompat atau terlempar.
- Mk2 yang tidak bisa dibedakan dari Mk1 di dunia atau di inventory.
- Flak (pelet atau ledakannya) atau Anti-Air yang melukai pemain, hewan peliharaan, atau mob yang bukan target sah, atau
  merusak block.
- Model baru yang berkedip: `python3 tools/geo_check.py` harus tetap `total: 0`.
- Turret Mk1 dan dunia lama berubah perilakunya.

## 5. Constraints

- PLAN §1 NO-VANILLA: partikel, proyektil, suara, ledakan milik `bastion`. §9: angka di JSON/config, client/server
  terpisah, jalan di dedicated server, budget performa (raycast per tembakan: 1, Shotgun 8; **Flak Cannon 12**, user 21:40:
  tabel budget PLAN §9 ditambah pengecualian ini; per detik ±8 raycast karena Flak menembak tiap 1,5 detik).
- Satu tembakan memakai paling banyak satu item ammo (`TurretStatsConfig`: `ammo_per_shot` 0–1, disetujui user di spec
  config). Biaya Mk3 diimbangi lewat fire rate, bukan ammo per tembakan.
- Weapon data-driven: `data/bastion/turret_weapons/<id>.json` + `type` yang terdaftar di `BastionWeaponTypes`.
  `WeaponModuleItem.modelName()` = path item id → geo, tekstur, animasi.
- Model lewat generator blockout (`tools/blockout/design_*.py` → `kit.write` menjalankan `geo_check.optimize`); bbmodel
  disinkron dengan `tools/sync_bbmodel.py`; ukuran item lewat `tools/fit_item_display.py`; tekstur `tools/gen_textures.py`;
  resep `tools/gen_recipes.py`.
- Suara: suara asli sejak 0.5.0. User memberi take mentah di `sfx/`, saya potong/layer (memory SFX workflow).
- Dua paket sebelumnya (0.5.2 part entity, model tanpa kedip) di-commit dulu sebagai dua commit terpisah sebelum 0.6.0
  dimulai (user 18:37); 0.5.2 tetap bisa dibangun bersih dari commit-nya sendiri. Cek kedip in-game menyusul.

## 6. Approaches (dipilih user 18:27–18:29)

| Cara | Isi | Untung | Rugi |
|---|---|---|---|
| **A. Item per level (dipilih)** | Mk2 dan Mk3 masing-masing item sendiri; resep station biasa. | JEI, riset, Codex, tab creative, filter otomasi, resep langsung jalan; polanya sama dengan modul `*_mk2`. | Item bertambah (4 turret + 2 core + 4 part). |
| B. Satu item, level di NBT | `machine_gun_turret` + tag `mk`. | Item lebih sedikit. | Semua sistem harus paham varian; Mk3 tetap item lain (base dan model beda), jadi hampir tidak menghemat. |

Tambahan user 18:29 pada A: Mk3 butuh part Mk3 selain Augment Core.

Revisi 21:40 (user "setuju"), satu cara yang masuk akal untuk masing-masing:
- Flak: tiap pelet = `Bullets` (seperti pelet Shotgun: waktu terbang, tracer, lead); kena mob → damage langsung + ledakan
  kecil lewat `Splash` (seperti `PlasmaCannonWeapon.explode`); kena block → ledakan kecil di situ; habis jarak → padam.
  Pelet hitscan instan ditolak (tidak ada tracer, sistem pelet Shotgun memang `Bullets`).
- Anti-Air: tipe baru `AntiAirWeapon` (`Bullets` dengan lead seperti Gun, `canTarget` hanya mob terbang, empat muzzle
  bergantian). Tipe Gun + JSON ditolak: syarat "hanya mob terbang" harus kode.

## 7. Desain

### 7.1 Mk2 (Machine Gun Mk2, Shotgun Mk2)

- Data: `machine_gun_mk2.json` dan `shotgun_mk2.json`, **tipe sama** dengan Mk1 (`bastion:machine_gun`,
  `bastion:shotgun`), angka sama kecuali damage. *(usulan)* Damage × 1,4: Machine Gun 2,5 → 3,5; Shotgun 5 → 7 per pelet.
- Model *(usulan)*: **satu geo bersama** dengan Mk1. Bone baru `mk2_*` (mis. pelat armor di body, kotak amunisi di sisi,
  satu garis warna sebagai tanda pangkat) disembunyikan kode di Mk1 dan ditampilkan di Mk2, seperti `armor_t2` di base.
  Tekstur dan animasi juga bersama. Konsekuensi: `modelName()` item Mk2 mengembalikan nama Mk1, dan model perlu tahu
  item-nya Mk2 (untuk bone `mk2_*`, di dunia, item, dan Codex). Part item Mk1 (`parts.json`) tidak menampilkan bone
  `mk2_*`. `geo_check` harus tahu bone `mk2_*` disembunyikan kode di Mk1 (regex `HIDDEN_BY_CODE`).
- Suara dan efek: sama dengan Mk1.
- Config: Mk2 dapat bagian sendiri di config stat turret (tidak ikut override Machine Gun/Shotgun Mk1). Tooltip
  ability memakai id item Mk2, bukan nama model bersama. Choke Module (Mk1–Mk3) menambah `shotgun_mk2` di daftar
  `weapons`-nya (modul cocok lewat id weapon); Flak juga, sejak revisi buckshot (lihat 7.3).
- Nama: "Machine Gun Turret Mk2" / "Turret Senapan Mesin Mk2", "Shotgun Turret Mk2" / "Turret Shotgun Mk2" *(usulan:
  "Mk" seperti roadmap; base tetap "T1–T3")*.

### 7.2 Autocannon (Mk3 Machine Gun)

- `BaseKind.LARGE`, floor only, ammo `kinetic_rounds`.
- Peran: senapan putar berat, akurat, jarak lebih jauh. Damage besar per tembakan menembus armor lebih baik daripada
  banyak tembakan kecil (rumus armor Minecraft), jadi ini jawaban untuk mob berarmor.
- Angka awal *(usulan, semua di JSON)*: damage 8 (user 21:12; semula 18, ≈ 68 DPS pada laju baru), `fire_interval` 2,35 (≈ 8,5 tembakan/detik, user 2026-11-21 21:06:
  "sekitar 8/9 per detik"; semula 7; MG Mk1: 2,5 × 12/detik),
  range 32 (MG 24), spread 0,6 (MG 1,5), `ammo_per_shot` 1, tetap ada spin-up (lebih lama, ±30 tick) dan panas
  (overheat setelah ±8 detik tembak terus: `heat_per_shot` 2,4, semula 7).
- Tipe *(usulan)*: tipe baru `bastion:autocannon` turunan `MachineGunWeapon` (spin-up, panas, slowness tetap) supaya
  suara, tracer tebal, recoil, dan impact-nya sendiri.
- Model *(usulan, desain saya)*: laras putar tiga yang tebal, drum amunisi besar di samping dengan sabuk ke breech, pelat
  perisai di depan, di atas turntable Large Base. Animasi: `deploy`, `idle`, `held_idle`, `fire` (recoil berat + laras
  berputar), `overheat`, `cooldown_vent`, `no_ammo`, seperti Machine Gun.

### 7.3 Flak Cannon (Mk3 Shotgun): explosive buckshot (revisi 21:39–21:41)

- `BaseKind.LARGE`, floor only, ammo `scatter_shells`, satu per tembakan.
- Peran: menghancurkan kerumunan darat dari jarak dekat-menengah. Mob terbang bukan lagi keahliannya (Anti-Air, 7.8), tapi
  Flak tidak menolaknya: targetnya seperti Shotgun, filter turret biasa *(usulan, builder check)*. `max_pitch` 60 (semula
  90, untuk ledakan udara) *(usulan)*.
- Perilaku: sekali tembak `pellets` pelet (`Bullets`, `bullet_speed`, lead) menyebar `spread` derajat. Pelet yang mengenai
  mob memberi damage langsung (`damage`), lalu meledak kecil di titik kena: setiap target sah dalam `blast_radius` kena
  `blast_damage` di pusat, turun ke separuh di tepi (seperti `PlasmaCannonWeapon.explode`; modul Damage menskalakan
  keduanya). Pelet yang menabrak block meledak di situ. Pelet yang mencapai range tanpa kena apa pun padam tanpa ledakan
  *(usulan)*. Ledakan: hanya target sah (filter turret tanpa batas range, `Bullets.filtered`), tanpa knockback, tanpa
  merusak block. Mob yang kena pelet langsung tetap kena ledakan peletnya sendiri.
- Angka *(usulan kecuali pelet)*: `pellets` 12 (user), `spread` 8, `damage` 5 per pelet, `blast_radius` 1,5,
  `blast_damage` 6, `fire_interval` 30 (1,5 detik), range 20, `bullet_speed` 4. Satu mob yang kena 12 pelet: ±132 damage
  per tembakan.
- Modul: Choke Module ikut cocok (pelet punya spread sungguhan sekarang) *(usulan)*; Penetrator bekerja lewat
  `bullet_speed` (pelet menembus lalu meledak di tiap mob yang dikenai).
- Model *(usulan, desain saya)*: meriam pendek gemuk satu laras lebar dengan peredam besar berlubang di ujung, magazen drum
  berisi selongsong merah di samping/atas, perisai rendah; sengaja tidak mirip Anti-Air yang berlaras empat. Animasi:
  `deploy`, `idle`, `held_idle`, `fire` (laras mundur keras, drum berputar sedikit), `no_ammo`.
- Klien: tiap pelet yang berhenti di mob atau block memutar efek ledakan kecil sendiri (preset impact `WeaponFx`, lewat
  `BulletImpact` yang sudah ada); suara ledakan kecil paling banyak satu per tembakan supaya 12 ledakan tidak memekakkan.
- Yang dihapus dari versi ledakan udara: `FlakCannonWeapon.fuse/burst/shell`, kind `TurretImpactEvent.FLAK_BURST` dan
  cabangnya di `ClientPacketHandler`, key config `burst_distance`, `burst_cone`, `burst_reach`, test Flak lama. Tetap:
  hook `Bullets.Hit.expired` (umum, tidak merugikan), normal float di `TurretImpactEvent` dan protocol 15.

### 7.4 Augment Core

- `augment_core_mk2`, `augment_core_mk3`: dibuat di Module Workstation (instan untuk pemain, berwaktu untuk otomasi).
  Bahan *(usulan, meniru biaya modul)*: Mk2 = 2 diamond + 4 redstone + 2 gold ingot; Mk3 = 1 netherite scrap + 2 diamond +
  2 amethyst shard.
- Ikon: sprite 2D dari `tools/gen_textures.py`, seperti Tier Upgrade Kit (inti bercahaya dalam rangka; Mk3 lebih rumit)
  *(usulan; diubah saat menulis rencana dari "item 3D kecil": tidak ada item kit lain yang 3D)*.

### 7.5 Resep (semua lewat `tools/gen_recipes.py`)

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `machine_gun_turret` + `augment_core_mk2` | `machine_gun_turret_mk2` |
| Module Workstation | `shotgun_turret` + `augment_core_mk2` | `shotgun_turret_mk2` |
| Part Workstation | bahan mentah *(usulan: iron block, iron ingot, copper, gold)* | 2 part Mk3 per turret *(usulan)*: `autocannon_barrels`, `autocannon_drum`; `flak_barrels`, `flak_magazine` |
| Part Assembler | `machine_gun_turret_mk2` + `augment_core_mk3` + 2 part Autocannon | `autocannon_turret` |
| Part Assembler | `shotgun_turret_mk2` + `augment_core_mk3` + 2 part Flak | `flak_cannon_turret` |
| Part Workstation | bahan mentah *(usulan)* | 3 part Anti-Air: `anti_air_barrels`, `anti_air_housing`, `anti_air_mount` |
| Part Assembler | 3 part Anti-Air (seperti turret 2x2 lain, tanpa core) | `anti_air_turret` |

### 7.6 Riset dan Codex

- *(usulan)* Dua node baru di tab Workshop: `augment_core_mk2` (R2, induk `workstations`) dan `augment_core_mk3` (R3,
  induk `augment_core_mk2`). Tidak ada kartu baru per turret Mk2/Mk3. Node Augment Core juga membuka item Mk2/Mk3 dan part
  Mk3 (test `treeIsWhole`: setiap hasil resep bastion harus dibuka satu node); turret Mk2/Mk3 tampil di samping kartunya.
  Bahannya (turret sebelumnya) tetap terkunci node turret itu, jadi upgrade butuh keduanya.
- Codex: halaman turret Mk1 dapat baris **Upgrades** (ikon Mk2 dan Mk3; hover = tooltip item dengan damage, fire rate,
  range; klik = resep JEI bila JEI ada). Ini bagian yang memang disiapkan spec riset ("Bagian Upgrades dikosongkan").
- JEI: resep station muncul otomatis; halaman weapon (`WeaponCategory`) untuk empat module baru.
- Anti-Air *(usulan)*: kartu `anti_air` di tab Turret, kolom 4 baris 4 (di atas Shotgun, kolom itu kosong), induk
  `shotgun`, butuh `large_turret_base`, R3; membuka `anti_air_turret` dan tiga part-nya. `ResearchTests`: 67 node, 20 turret
  yang bisa diriset.

### 7.7 Lain-lain

- Tab creative: Mk2 dan Mk3 tepat setelah Mk1-nya; Augment Core di tab modul/workshop.
- Bahasa: en_us + id_id untuk item, tooltip ability (`tooltip.bastion.weapon.<model>.ability`), subtitle suara.
- Showcase dev: `-Pshowcase=upgrades` (Mk1, Mk2, Mk3 kedua jalur berdampingan, menembak target) untuk cek visual.
- Changelog 0.6.0 dan teks store (`docs/release/`), `docs/TESTING.md` checklist, `docs/HANDOFF.md`.

### 7.8 Anti-Air Turret (baru, revisi 21:31–21:41)

- Item `anti_air_turret`, weapon `anti_air`, tipe `bastion:anti_air` (`AntiAirWeapon`), `BaseKind.LARGE`, floor only.
  Bukan upgrade: dirakit dari part sendiri (7.5), punya kartu riset sendiri (7.6). Nama "Anti-Air Turret" / "Turret
  Anti-Udara" *(usulan)*.
- Target: **hanya mob terbang** (user). Definisi *(usulan, dipertegas setelah builder check)*: sedang **tidak di tanah**
  (`!onGround()`, juga tidak di air) **dan** salah satu: `FlyingMob` (Phantom, Ghast), `FlyingAnimal` (lebah, nuri, Allay),
  `Blaze`, `Vex`, tanpa gravitasi (`isNoGravity`, mob terbang dari mod lain), atau pemain yang ber-elytra (`isFallFlying`)
  atau terbang creative. Jadi Blaze yang berdiri di lantai, mob yang melompat atau terlempar: tidak (lebah yang melayang
  di atas bunga ada di udara: kena, kalau filter mengizinkan lebah). Daftar jenis terbang satu untuk semua senjata:
  `TargetSelector.flyingKind` (daftar Mortar, termasuk Wither dan Ender Dragon; review 2026-11-21: Wither yang melayang
  menyerang mematikan flag gravitasinya bergantian).
  Pemain hanya bila filter turret memang menargetkan pemain. Filter turret (kategori, aturan, Boss) tetap berlaku di
  atasnya; `Bullets.filtered`/Overwatch memakai `canTarget` yang sama, jadi peluru dan kunci manual juga hanya ke mob
  terbang.
- Tembakan: 12 damage (user) per peluru, `fire_interval` 5,7 (≈ 3,5 per detik, user), empat laras bergantian
  (`muzzle_0..3`, user), peluru `Bullets` dengan lead *(usulan)*: `bullet_speed` 6, `lead_accuracy` 1, spread 0,4, range
  40, `ammo_per_shot` 1 kinetic rounds, `min_pitch` -10, `max_pitch` 90, turn cepat (±10). Penetrator bekerja (bullet_speed).
- Model *(usulan, mengikuti referensi user)*: turntable bundar bertingkat, badan kotak berarmor dengan sisi miring dan
  panel atas, mantlet bundar besar di depan-kiri, dua pod laras di kiri dan kanan masing-masing berisi dua laras (atas lebih
  panjang) dengan muzzle brake berlubang, periskop/sensor dan antena di atas, kotak amunisi di sisi kanan belakang. Saat dibangun
  (ruling 2026-11-21): hanya kedua pod yang naik-turun (`pitch_pivot`), badan cuma berputar, seperti meriam anti-udara
  sungguhan; badan jadi tidak pernah menabrak pedestal sampai 90°.
  Animasi: `deploy`, `idle` (sensor menyapu langit), `held_idle`, `fire` (laras yang menembak mundur; satu klip per laras
  atau satu klip pendek), `no_ammo`.
- Efek dan suara: muzzle flash per laras, tracer tebal kekuningan, impact percikan; suara sementara (Gun/Autocannon
  di-pitch) sampai take user masuk.
- Config: bagian `anti_air` di `bastion-turrets.toml`.
- Versi: 0.6.0 *(usulan di chat 21:34, tidak dibantah; roadmap 0.6.0 "upgrade saja", tapi turret baru boleh di versi mana
  pun, user 2026-10-27)*. Changelog dan `DESCRIPTION_UPDATE_0.6.0.md` ditulis ulang untuk Flak buckshot + Anti-Air.
- Cadangan versi Flak ledakan udara (belum di-commit): `.superpowers/sdd/2026-11-21-turret-upgrades-mg-shotgun/airburst-flak-backup/`.

## 8. Acceptance

- GameTest (gagal dulu, lalu lolos):
  1. Machine Gun Mk2 dan Shotgun Mk2: damage per hit = nilai JSON Mk2; turret Mk1 tidak berubah.
  2. Autocannon dan Flak menolak base 1x1 dan base dinding; terpasang di Large Base.
  3. Resep: Module Workstation mengubah MG + Augment Core Mk2 menjadi MG Mk2; Part Assembler merakit Autocannon dari MG Mk2
     + Augment Core Mk3 + part.
  4. Flak: satu tembakan = 12 pelet; pelet yang kena mob memberi damage langsung + ledakan kecil yang melukai target sah
     di sekitarnya; villager/serigala jinak di dalam radius ledakan tidak terluka; block tidak rusak; pelet yang habis jarak
     tidak meledak.
  4b. Anti-Air: menembak Phantom (atau mob terbang lain) dengan 12 damage per peluru; tidak pernah menembak husk di tanah
     walau dalam jangkauan; menolak base 1x1; dirakit dari tiga part; kartu risetnya butuh Large Base.
  5. Autocannon membunuh target dengan damage per tembakan sesuai JSON; spin-up/overheat jalan.
  6. Riset: Augment Core terkunci sampai node-nya diriset; pohon riset tetap valid.
  7. Semua GameTest lama lolos; `./gradlew build` lolos.
- `python3 tools/geo_check.py` → `total: 0`; `python3 tools/sync_bbmodel.py --check` bersih.
- Manual (checklist di `docs/TESTING.md`): showcase upgrade dekat/jauh, Overwatch manual untuk Autocannon dan Flak,
  dedicated server, suara asli setelah take user masuk.

## 9. Diserahkan ke builder

- Posisi tepat node Augment Core di tab Workshop.
- Bentuk persis bone `mk2_*`, model Mk3, tekstur, dan animasi (mengikuti arahan 7.1–7.3).
- Cara model tahu item Mk2 (field di `WeaponModuleItem`, mis. `modelOf` + flag `mk2`) dan cara `WeaponAnimatable` di
  turret mengetahuinya.
- Detail VFX (tracer Autocannon, ledakan kecil pelet Flak, muzzle dan tracer Anti-Air) memakai framework VFX yang ada.
- Jumlah dan nama event suara baru (Autocannon, Flak, Anti-Air) dan suara sementara sampai take user masuk.
- Bahan resep part Anti-Air dan Flak baru.
