# Upgrade turret Mk2/Mk3: jalur Anti-Air Turret

Status: **dibangun 2026-12-12** (plan `docs/superpowers/plans/2026-12-12-turret-upgrades-anti-air.md`; model diubah user 2026-12-12 19:19 "3 ubah model": pod berputar penuh, `pod_arc` dihapus, lihat ledger), **disetujui user 2026-12-12 15:44** ("setuju"; dummy hanya bila jauh di atas, user 15:02). Brainstorm: user 2026-11-29 15:46 (sesi Hermes: "Mk2 masih sama
seperti Mk1 cuma higher damage atau higher attack speed, Mk3 pake 3x3 base, bisa nyerang 3 musuh berbeda sekaligus"),
lalu 2026-12-12 14:42–14:57 (pilih desain A, render blockout disetujui "okee sih", pod sisa ikut menembak, usulan angka
"oke"). Batch keempat sistem upgrade; sistemnya (Augment Core, Mk2 = geo bersama dengan bone `mk2_*`, Mk3 dirakit di Part
Assembler, riset lewat node Augment Core, baris Upgrades di Codex) sudah ada sejak batch pertama
(`2026-11-21-turret-upgrades-mg-shotgun-design.md`). Spec ini hanya menulis yang beda. Yang ditandai *(usulan)* adalah
keputusan saya yang user setujui sebagai paket ("oke" 14:57), bukan kata-kata user sendiri.

## 1. Intent

Anti-Air Turret (penembak mob terbang, Large 2x2) dapat Mk2 dan Mk3. Mk2: Mk1 yang lebih kuat. Mk3: **menyerang 3 musuh
terbang berbeda sekaligus**, dan yang penting bagi user: **harus kelihatan** menyerang banyak musuh (user 15:46: "gw agak
bingung desainnya gimana biar keliatan bisa nyerang multiple enemy"). Jawabannya: tiga pod meriam yang masing-masing
berputar dan membidik sendiri. Peran barunya: pertahanan udara area, melawan kawanan (phantom, blaze, bee, mob terbang
mod lain) yang datang dari beberapa arah.

```
Anti-Air ─(+Augment Core Mk2)→ Anti-Air Mk2 [Large 2x2] ─(+Augment Core Mk3 + 2 part)→ Skyguard (sementara) [Fortress 3x3]
```

Mk3 ini yang **pertama naik ke Fortress 3x3** (Mk3 lain berhenti di Large 2x2).

## 2. Goals

1. Dua weapon module baru: `anti_air_turret_mk2` (`BaseKind.LARGE`) dan `skyguard_turret` (`BaseKind.FORTRESS`, floor
   only). Nama Mk3 sementara; semua nama turret akan di-overhaul (`docs/TURRET_ROSTER.md`), ID item tetap selamanya.
2. Dari jauh, tiga laras yang membidik tiga arah berbeda langsung terbaca, juga saat diam (pod menghadap ke luar: bentuk Y).
3. Jalan seperti turret lain: Overwatch, Control Hub, Feed Hub, modul, filter target, otomasi station, JEI, Codex, riset,
   config stat, part entity, Target Dummy (dengan syarat di §7.4).

## 3. Non-goals

- Mk2/Mk3 turret lain. Target darat untuk Mk2/Mk3: tidak, tetap hanya mob terbang seperti Mk1 (`AntiAirWeapon.flying`).
- Inti turret yang umum multi-bidik (`TurretBaseBlockEntity` dengan N arah bidik): tidak; ditolak di §6.
- Garis lock atau efek penanda per target: tidak (yang dipakai hanya pod dan laras yang menunjuk).

## 4. Anti-goals

- Pod yang terlihat menembak ke arah lain dari pelurunya, atau peluru yang berbelok: tidak boleh (alasan desain C ditolak).
- Laras yang menembus radar, dek, atau pod tetangga dalam pose apa pun yang bisa dicapai: tidak boleh.
- Mk2 yang tampak sama persis dengan Mk1: tidak boleh (bone `mk2_*`).
- Efek atau suara vanilla: tidak boleh (NO-VANILLA, PLAN §1).

## 5. Constraints

PLAN §1 dan §9: kode client hanya di package client, semua angka di JSON dan config stat, budget performa (partikel dan
suara per turret). Model lewat generator blockout (`tools/blockout/design_weapons.py`, `gen_some.py`). Suara lewat alur
Hybrid SFX di CLAUDE.md. Commit hanya bila user minta. Lingkungan: tool Python pakai `~/miniforge3/bin/python3`;
`fit_item_display.py` menulis ulang ±67 model item karena drift lama, pulihkan yang lain dari `build/resources/main/`.

## 6. Approaches

**Tampilan** (dipilih user 14:42 dari tiga sketsa, render blockout `build/design-refs/anti_air_mk3_A_blockout.png`):

- **A. Tiga pod meriam di satu dek + menara radar** (dipilih). Tiap pod berputar dan naik-turun sendiri. Paling jelas
  terbaca; paling berat dikerjakan (tiga arah bidik).
- B. Satu kepala besar dengan tiga laras ball-mount: lebih ringan, tapi laras tidak menjangkau target di belakang.
- C. Satu kepala + radar + tiga garis lock, peluru berbelok: paling murah, tapi laras tidak menunjuk target (terasa curang).

**Cara membangun tiga bidikan** (keputusan saya, user menyerahkan soal teknis, "oke" 14:57):

- **1. State per senjata** (dipilih): tipe baru `bastion:skyguard` memegang bidikan, target dan jeda tembak tiap pod di
  `WeaponState`, memutar dan menembakkan pod sendiri di `WeaponType.tick`, dan memakai `busy()` (pola Laser Scythe)
  supaya loop bidik/tembak turret yang tunggal tidak ikut. Inti turret tidak berubah kecuali hook kecil yang dibutuhkan
  (mis. bayar amunisi dan heat dari luar `fire()`). Klien dapat paket sinkron kecil untuk arah pod.
- 2. Inti turret multi-bidik: bisa dipakai ulang (hybrid 0.7.0), tapi menyentuh semua senjata; risiko regresi besar untuk
  satu turret.
- 3. Klien meniru dari arah peluru di `TurretFireEvent`: paling murah, tapi pod melompat di antara tembakan.

## 7. Desain

### 7.1 Anti-Air Mk2

- `anti_air_mk2.json`, tipe `bastion:anti_air`, geo bersama Mk1 + bone `mk2_*` (pelat armor dan hazard band, sepola
  Mk2 lain).
- Dari user: damage atau kecepatan tembak naik. *(usulan)* damage 12 → **16**; laju 3,5/dtk (`fire_interval` 5,7),
  range 40, `bullet_speed` 6, `rest_pitch` 35 tetap.

### 7.2 Skyguard (Mk3 Anti-Air)

**Tampilan** (render blockout disetujui, `build/design-refs/aa_mk3_blockout.py` = acuan geometri, bukan final):

- Dek oktagon di atas Fortress 3x3; di tengah inti bersudut dengan **menara radar** (panel phased-array miring, lensa
  cyan) yang berputar ke target utama.
- **Tiga pod** di segitiga sekitar menara: depan-kiri, depan-kanan, belakang (±0,875 blok dari pusat). Tiap pod: pedestal,
  turntable dan yoke (`pod_yaw_i`), kotak pod dengan **dua laras** ber-brake, drum amunisi, hazard band (`pod_pitch_i`).
  Bahasa desain Mk1 (pod berlaras dua).
- **Diam**: tiap pod menghadap **ke luar** (arah dari pusat ke pod) pada `rest_pitch` 35 → bentuk Y dari atas.
- Muzzle `muzzle_0..5` (pod i = laras 2i dan 2i+1, bergantian), `eject_i` per pod.

**Perilaku:**

- Hanya mob terbang (`AntiAirWeapon.flying`, filter turret di atasnya), peluru ber-lead seperti Mk1, dari pivot pod-nya
  sendiri.
- **Pembagian target:** cari sampai 3 target sah yang berbeda (`TargetSelector.findAll(..., 3)`, urutan filter). Tiap
  target dipegang pod yang bisa menjangkaunya dengan putaran paling sedikit. Pod yang tidak kebagian target **ikut
  menembak** target lain (user 14:48: "ikut menembak target yang sama"): yang paling dekat dengan arah hadapnya.
- **Busur putar pod:** ±130° dari arah hadapnya ke luar *(usulan)*. Pod tidak pernah membidik ke luar busurnya, jadi
  laras tidak menembus radar atau pod tetangga; satu musuh sendirian ditembak 2 atau 3 pod tergantung arahnya.
- Tiap pod membidik dengan servo sendiri (`turn_speed`, `aim_tolerance`, `aim_lock_ticks`) dan menembak dengan
  jeda sendiri (`fire_interval`, modul fire rate berlaku). Tiap tembakan: 1 amunisi (Feed Hub, Ammo Recycler, Creative
  Ammo seperti biasa), heat sesuai JSON.
- **Radar** (bidikan utama turret, `yaw`/`pitch`, `TurretStateSync`) mengikuti target pertama; itu juga yang dibaca
  Control Hub, Jade dan Overwatch view.
- **Overwatch** *(usulan, builder check)*: seperti Anti-Air Mk1, **tahan tombol = tembak terus** (bukan per tekan,
  bukan `firesPerClick`). Ketiga pod membidik ke titik crosshair (dalam busurnya; pod yang tidak bisa menjangkau diam) dan
  tiap pod menembak dengan jedanya sendiri, jadi DPS saat dikendalikan sama dengan saat otomatis (maks 120 ke satu titik),
  ditambah jangkauan Overwatch ×1,5 yang sudah ada. Pod tetap memegang bidikannya sendiri (`busy()`); jalur manual turret
  hanya memberi titik bidik.
- Tanpa target atau dimatikan: pod kembali ke pose diam.
- *(usulan angka)* tiap pod: damage **16**, `fire_interval` **8** (2,5/dtk), range **48**, `bullet_speed` **7**,
  `spread` 0,4, `turn_speed` 12, `min_pitch` -10, `max_pitch` 90, `rest_pitch` 35; param `pod_arc` 130 (JSON dan
  config, dibatasi supaya laras tidak bisa menembus apa pun). Jumlah pod tetap 3 (ikut model), bukan param. DPS ke satu musuh: 2 pod 80, 3 pod 120 (Mk2 56). Amunisi kinetic, boros 3×.

**Klien:**

- Paket sinkron baru untuk arah pod (yaw/pitch per pod, atau target per pod; builder memilih), dikirim hanya saat berubah
  seperti `SpinSync`/`RackSync`; `WeaponModel` memutar `pod_yaw_i`/`pod_pitch_i` (selain `yaw_pivot` radar).
- Tracer bolt amber tebal seperti Mk1 (`TracerRenderer.spawnBolt`), recoil per pod, kilat muzzle per laras.
- Suara: hybrid dari take Anti-Air (`sfx/anti_air_turret_video.wav`) yang lebih berat; **paling banyak satu bunyi
  tembakan per tick per turret** walau tiga pod menembak bersamaan (budget suara).
- Tampilan di tangan, Codex, JEI: pose diam (pod ke luar, 35°).
- Angka di tooltip, baris Upgrades Codex, JEI dan config *(usulan, builder check)*: **per pod** (damage 16, 2,5/dtk),
  ditambah baris ability "3 pod, sampai 3 target terbang sekaligus; satu target: sampai 120 damage/dtk" dari datanya
  (`abilityArgs`), supaya 2,5/dtk tidak terbaca sebagai turun dari Mk2. `fire_interval` di config = jeda per pod.

### 7.3 Resep, part, riset, Codex

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `anti_air_turret` + `augment_core_mk2` | `anti_air_turret_mk2` |
| Part Workstation | bahan mentah *(usulan, builder memilih sepola part Mk3 lain)* | `skyguard_pods`, `skyguard_radar` |
| Part Assembler | `anti_air_turret_mk2` + `augment_core_mk3` + 2 part | `skyguard_turret` |

- Riset: node `augment_core_mk2` dan `augment_core_mk3` yang sudah ada membuka item dan part baru (`treeIsWhole`).
  Memasang Skyguard butuh Fortress Turret Base (risetnya sudah ada).
- Codex: halaman Anti-Air dapat baris Upgrades. JEI, config stat (`WEAPONS`/`NAMES`), en_us + id_id (teks ability:
  "menyerang sampai 3 target terbang sekaligus"), tab creative, showcase `-Pshowcase=upgrades` (+2 slot; Skyguard di
  Fortress dengan beberapa phantom dari arah berbeda), `docs/TURRET_ROSTER.md`.

### 7.4 Target Dummy (semua Anti-Air, Mk1 ikut)

- Dummy (`bastion:always_targeted`, juga `bastion:grounded`) biasanya ditolak Anti-Air karena bukan mob terbang. User
  (15:02): **boleh ditembak hanya jika posisinya jauh di atas**, supaya DPS Anti-Air bisa diukur seperti turret lain.
- *(usulan)* "Jauh di atas" = kaki dummy minimal **10 blok di atas pivot turret** (param `dummy_min_height` 10 di JSON
  ketiga Anti-Air, ikut config). Di bawah itu dummy tetap diabaikan. Pengecualian ini hanya untuk tag
  `bastion:always_targeted`; mob darat lain tetap ditolak walau tinggi (mis. zombie di atas menara).

### 7.5 Rilis

Masuk **0.6.0** bersama batch 1–3 (belum dirilis). Changelog, teks store, TESTING, HANDOFF diperbarui.

## 8. Acceptance (GameTest)

1. Anti-Air Mk2: 16 per hit; tetap menolak mob darat.
2. Skyguard dengan 3 mob terbang di 3 arah: ketiganya kena dalam waktu yang wajar, dan tiap pod membidik target yang berbeda.
3. Satu mob terbang sendirian: kena dari ≥ 2 pod yang berbeda (dibedakan lewat muzzle/pod yang menembak), tanpa mengubah
   config di test.
4. Pod tidak pernah menembus pod lain atau radar: menghadap radar, larasnya tidak di bawah horizon (setelah model diubah, pod berputar penuh).
5. Target Dummy: diabaikan bila < `dummy_min_height` di atas pivot, ditembak bila di atasnya (Mk1, Mk2, Skyguard);
   zombie di ketinggian yang sama tetap diabaikan.
6. Mob darat tidak ditembak; tanpa amunisi berhenti; tiap tembakan pod memakai amunisi.
7. Resep station membuat keduanya; riset membuka semuanya; `treeIsWhole` lolos; `geo_check` total 0 (juga dalam pose
   bidik pod, bukan hanya diam).

## 9. Diserahkan ke builder

Bentuk akhir model dan tekstur (blockout = acuan), nama bone selain yang disebut, isi paket sinkron pod, cara bayar
amunisi/heat dari tick senjata, aturan tie-break pembagian target, perilaku Overwatch per detail, VFX dan potongan suara,
bahan resep part, susunan test.