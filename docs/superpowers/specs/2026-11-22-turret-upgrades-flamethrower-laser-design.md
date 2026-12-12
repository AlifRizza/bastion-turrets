# Upgrade turret Mk2/Mk3: jalur Flamethrower dan Laser Rifle

Status: **disetujui user 2026-11-22 00:47** (angka usulan diterima; nama Mk3 "Blue Inferno" dan "Laser Scythe" untuk
sementara: semua nama turret akan di-overhaul nanti, daftar lengkap di `docs/TURRET_ROSTER.md`. Overhaul mengganti
nama tampilan (lang); ID item tetap, karena mengganti ID merusak item di dunia pemain). Batch kedua sistem upgrade; sistemnya sendiri (Augment Core, Mk2 =
geo bersama dengan bone `mk2_*`, Mk3 dirakit di Part Assembler, riset lewat node Augment Core, baris Upgrades di Codex)
sudah dibangun di batch pertama: `2026-11-21-turret-upgrades-mg-shotgun-design.md`. Spec ini hanya menulis yang beda.

## 1. Intent

Melanjutkan upgrade ke dua turret 1x1 berikutnya (user 00:35 "gas lanjut flamethrower + laser dulu").

- **Flamethrower**: dibuat sederhana (user 00:39 "engga usah ribet"): Mk2 dan Mk3 adalah api yang sama, makin jauh dan
  makin lebar; Mk3 apinya biru dan lebih sakit. Untuk jalur ini user melepas aturan "Mk3 harus punya peran baru"; ide
  lama (gel napalm, genangan) dibatalkan karena genangan api sudah milik Mortar (`FirePatches`).
- **Laser Rifle**: Mk2 lebih kuat; Mk3 **sinar sapu** (user 00:35 memilih A): setelah charge, sinar menyala sebentar
  sambil menyapu busur ke kiri-kanan, tetap menembus semua target di garisnya. Peran baru: membersihkan satu front lebar,
  bukan satu garis. Ide lama "sinar mengunci satu target" dibatalkan karena membuang piercing tanpa batasnya (user 00:34).

```
Flamethrower ─(+Augment Core Mk2)→ Flamethrower Mk2 ─(+Augment Core Mk3 + 2 part)→ Blue Inferno        [Large Base 2x2]
Laser Rifle  ─(+Augment Core Mk2)→ Laser Rifle Mk2  ─(+Augment Core Mk3 + 2 part)→ Laser Scythe   [Large Base 2x2]
```

## 2. Goals

1. Empat weapon module baru: `flamethrower_turret_mk2`, `laser_rifle_turret_mk2` (`BaseKind.STANDARD`), `blue_inferno_turret`,
   `laser_scythe_turret` (`BaseKind.LARGE`, floor only). Nama Mk3 sementara (user 00:47).
2. Semua jalan seperti turret lain: Overwatch, Control Hub, Feed Hub, modul, filter target, otomasi station, JEI, Codex,
   riset, config stat, part entity.

## 3. Non-goals

- Mk3 turret 2x2 ke base 3x3 (Mortar, Railgun, Tesla, Plasma Cannon): batch berikutnya, butuh jalur rakit ke Fortress.
  Catatan: ide lama Railgun Mk3 "tembus satu garis penuh" harus diganti nanti (itu ciri Laser Rifle).
- Mk2 turret lain (Gun dan seterusnya).
- Genangan api, gel, api menular: tidak ada (user 00:39).

## 4. Anti-goals

- Api Mk2/Mk3 membakar blok, pemain, pet, atau mob pasif: tidak boleh (sama dengan Flamethrower sekarang: hanya target
  sah, api Bastion sendiri, tidak ada api vanilla).
- Sinar sapu menembus blok atau melukai pemain/pet/mob pasif: tidak boleh (sama dengan Laser Rifle: berhenti di blok
  pertama, hanya target sah).
- Mk2 yang tampak sama persis dengan Mk1: tidak boleh (tetap ada bone `mk2_*`).

## 5. Constraints

PLAN §1 (NO-VANILLA) dan §9: kode client hanya di package client, semua angka di JSON (dan config stat), budget
performa. Model lewat generator blockout satu per satu (`gen_some.py`), bukan seluruh `design_weapons.py`. Suara lewat
alur Hybrid SFX di CLAUDE.md. Commit hanya bila user minta.

## 6. Approaches

- Flamethrower: (a) **api yang sama dengan angka lebih besar** (dipilih user 00:39); (b) napalm menular; (c) cincin api;
  (d) genangan gel. (b)–(d) dibatalkan: lebih ribet, (d) kembar dengan petak api Mortar.
- Laser Mk3: (A) **sinar sapu** (dipilih user 00:35); (B) prisma yang terpecah di blok; (C) sinar menempel dengan damage
  naik (bentrok peran dengan Railgun).

## 7. Desain

### 7.1 Flamethrower Mk2

- `flamethrower_mk2.json`, tipe sama `bastion:flamethrower`, geo bersama dengan Mk1 + bone `mk2_*`.
- Dari user: jangkauan lebih jauh, kerucut lebih besar, damage sama. *(usulan angka)* range 8 → **11**, `cone_angle`
  16 → **22**; damage 1,2 per pulse dan burn (3/detik, 80 tick) tetap. `ammo_per_shot` tetap 0,025.
- Semburan api di klien ikut lebih panjang dan lebar (mengikuti range dan `cone_angle`, bukan angka tetap).
- Suara dan efek: sama dengan Mk1.

### 7.2 Blue Inferno (Mk3 Flamethrower)

- `BaseKind.LARGE`, floor only, ammo `fuel` seperti Flamethrower.
- Dari user: api **biru**; jangkauan dan kerucut lebih besar lagi; damage kena api lebih besar; damage terbakar (DoT)
  lebih besar. *(usulan angka)* range **14**, `cone_angle` **28**, damage **2,0** per pulse (Mk1/Mk2 1,2),
  `burn_damage` **5**/detik (3), `burn_ticks` 80 tetap, `ammo_per_shot` **0,035** (semburan lebih besar makan lebih banyak).
- Tipe *(usulan)*: `bastion:blue_inferno` turunan `FlamethrowerWeapon`, supaya efek, suara, dan warna bakarnya sendiri.
- Biru *(usulan)*: semburan, kilat di nozzle, dan api di tubuh mob yang terbakar olehnya biru (`#4FA8FF`-an). Api di tubuh
  mob sekarang selalu oranye (`BurnEffects`), jadi burn perlu membawa warna ke klien (paket sync burn; PROTOCOL tetap 15,
  karena 15 sendiri baru di 0.6.0 yang belum dirilis).
- Mob yang terkena Flamethrower biasa dan Blue Inferno bersamaan *(keputusan saya, builder check)*: **burn terkuat menang**,
  aturan `TurretBurn.ignite` sekarang (durasi terpanjang, damage/detik tertinggi). Warnanya ikut burn dengan damage/detik
  tertinggi, jadi mob tetap biru selama burn Blue Inferno berjalan. Sync hanya saat burn bertambah (aturan sekarang) atau
  warnanya berganti, bukan tiap pulse (kalau "burn terakhir menang", mob berganti warna dan mengirim paket ±10 kali per
  detik).
- Model *(desain saya)*: dua tangki bahan bakar besar di belakang, nozzle lebar bermulut ganda dengan pemandu biru,
  pelindung panas, di atas turntable Large Base. Animasi seperti Flamethrower (deploy, idle, fire, no_ammo).
- Suara *(usulan)*: semburan Flamethrower diturunkan dan dipertebal (raungan lebih dalam), alur Hybrid SFX.

### 7.3 Laser Rifle Mk2

- `laser_rifle_mk2.json`, tipe sama `bastion:laser_rifle`, geo bersama + bone `mk2_*`.
- *(usulan)* damage × 1,4 seperti batch pertama: 28 → **39**; charge, range, piercing tetap.

### 7.4 Laser Scythe (Mk3 Laser Rifle): sinar sapu

- `BaseKind.LARGE`, floor only, ammo Laser Cell, satu per sapuan.
- Siklus: charge seperti Laser Rifle (cahaya berkumpul di emitter), lalu sinar menyala `sweep_ticks` sambil laras
  berputar menyapu `sweep_arc` derajat, berpusat di arah target saat charge selesai: mulai di target, ke satu sisi, lalu menyapu ke sisi lain
  (laju tetap; arah bergantian tiap sapuan; elevasi tetap). *(Ruling plan: mulai di sisi akan membuat laras melompat 40°.)* Setiap tick sapuan: satu sinar dari moncong sampai blok pertama (maks
  range), setiap target sah yang dilewati kena damage, **sekali per sapuan per target**. *(Diubah user 2026-11-22 14:18,
  opsi B: kena **tiap tick sinar menyentuhnya**, maks `sweep_max_hits` 6 per sapuan per target, damage 20 per sentuhan;
  mob lebar atau dekat, lebih lama di bawah sinar, kena lebih sering.)*
- *(usulan angka)* range 40, `charge_ticks` 40, `sweep_ticks` 20 (1 detik), `sweep_arc` 80 (±40°), damage **45** per
  target, `fire_interval` 60 (charge 40 + jeda 60 = satu sapuan tiap 5 detik, sama dengan satu tembakan Laser Rifle;
  sapuan 1 detik berjalan di awal jeda).
- Tipe *(usulan)*: `bastion:laser_scythe`. Laras di model mengikuti sapuan (yaw turret ikut berputar), jadi sinar selalu
  keluar dari moncong.
- Overwatch *(usulan)*: sapuan berpusat di arah bidikan pengendali saat charge selesai.
- Budget: 20 raycast per sapuan (1 per tick), ditambah ke tabel PLAN §9.
- Visual *(usulan)*: sinar merah tebal seperti Laser Rifle yang bertahan selama sapuan, percik di titik sinar menyentuh
  blok, bekas sapuan memudar.
- Model *(desain saya)*: emitter panjang dengan lensa besar dan sirip pendingin, di gimbal lebar yang bisa berputar cepat.
- Suara *(usulan)*: charge sama dengan Laser Rifle; dengung sinar panjang yang menyapu, alur Hybrid SFX.

### 7.5 Resep, part, riset, Codex

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `flamethrower_turret` + `augment_core_mk2` | `flamethrower_turret_mk2` |
| Module Workstation | `laser_rifle_turret` + `augment_core_mk2` | `laser_rifle_turret_mk2` |
| Part Workstation | bahan mentah | *(usulan)* `blue_inferno_tanks`, `blue_inferno_nozzle`; `laser_scythe_emitter`, `laser_scythe_gimbal` |
| Part Assembler | Mk2 + `augment_core_mk3` + 2 part | `blue_inferno_turret`, `laser_scythe_turret` |

- Riset: node `augment_core_mk2` dan `augment_core_mk3` yang sudah ada juga membuka item dan part baru ini
  (`treeIsWhole`). Tidak ada node baru.
- Codex: halaman Flamethrower dan Laser Rifle dapat baris Upgrades (Mk2, Mk3). JEI: resep station dan halaman weapon.
- Config stat: bagian sendiri untuk empat module (`WEAPONS`/`NAMES`).
- Bahasa en_us + id_id, tab creative (setelah Mk1-nya), showcase `-Pshowcase=upgrades` (tambah empat slot).

### 7.6 Rilis

- Masuk **0.6.0** (user 00:42 "tetap 0.6.0"; 0.6.0 belum dirilis), satu upload bersama batch pertama.
- Changelog, teks store, TESTING, HANDOFF diperbarui.

## 8. Acceptance (GameTest)

1. Flamethrower Mk2 mengenai husk di 10 blok dan di 20° dari laras (Mk1 tidak), 1,2 per pulse.
2. Blue Inferno mengenai husk di 13 blok, 2,0 per pulse, burn 5/detik; villager di kerucut tidak tersentuh.
3. Laser Rifle Mk2: 39 ke setiap husk di garis.
4. Laser Scythe: tiga husk menyebar ±30° di 15 blok semuanya kena (opsi B: 20 per sentuhan, maks 6; ravager dekat tepat 6); husk di balik tembok tidak;
   villager di jalur sapuan tidak; satu Laser Cell per sapuan.
5. Resep station membuat keempatnya; riset membuka semuanya; `treeIsWhole` lolos; `geo_check` total 0.

## 9. Diserahkan ke builder

Bentuk detail model dan tekstur, nama bone, efek VFX, pemotongan suara, susunan test dalam satu file atau dua, dan cara
sinar sapu dikirim ke klien (satu event awal sapuan yang dimainkan klien vs event per tick), selama budget §9 terjaga.
