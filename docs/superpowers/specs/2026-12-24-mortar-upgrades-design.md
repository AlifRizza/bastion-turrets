# Upgrade Hellfire Mortar: Mk2, Cataclysm Firestorm (Mk3), dan area api baru

Status: **disetujui user** 2026-12-24 17:41 ("okee setuju"; Mk2: "nambah area aoe sama dpsnya"). Brainstorm: user 2026-12-24 17:32–17:37. Yang bertanda *(usulan)* adalah keputusan saya yang belum
dibahas dengan user. Sistem upgrade, resep, riset, dan Codex: sama dengan jalur lain (`2026-12-24-longshot-upgrades-design.md`).

```
Hellfire Mortar Mk1 [Large 2x2] ─(+Augment Core Mk2)→ Hellfire Mortar Mk2 [Large 2x2] ─(+Augment Core Mk3 + 2 part)→ Cataclysm Firestorm [Fortress 3x3]
```

## 1. Intent

Ciri khas Mortar adalah **api di tanah**. Mk2 memperluasnya, Mk3 membuatnya **bergerak**: tornado api yang mengejar musuh. Belum ada turret yang
areanya berjalan. Tampilan area api semua Mortar dibuat ulang supaya setara roket, Thunderhead, dan plasma (permintaan user).

## 2. Goals dan non-goals

- Item baru: `mortar_turret_mk2` ("Hellfire Mortar Mk2") dan `firestorm_turret` ("Cataclysm Firestorm", nama pilihan user).
  "Hellfire Mortar" jadi "Hellfire Mortar Mk1".
- Bukan penarik kerumunan: itu Plasma Cannon dan Supernova. Tornado melempar mob keluar.
- Tetap tidak menembak mob terbang, tetap tanpa membidik ke depan target (keputusan user 2026-10-07).

## 3. Mekanik

### 3.1 Area api (Mk1 dan Mk2)

1. Area jadi **bundar**: radius 2 blok di Mk1 (dulu kotak 3x3; luasnya naik dari 9 ke 12,6 blok). Yang terlihat menyala = yang membakar.
2. Aturan lama tetap: membakar siapa saja di dalamnya (juga pemain), 5 detik, 3 damage per detik, dan masih terbakar 3 detik sesudah keluar.
   Api yang bertumpuk tidak menambah damage. Blok yang bisa terbakar ikut menyala bila config `mortarBlockFire` nyala.

### 3.2 Hellfire Mortar Mk2

3 peluru per salvo, berselang 0,25 detik, tiap peluru ke mob lain di kerumunan yang sama; bila mobnya kurang, sisanya jatuh 2–3 blok di sekitar
target *(usulan)*. Tiap peluru meninggalkan api radius 3 selama 7 detik.

Mk2 menambah area **dan** DPS (user). Jedanya 3 detik, bukan 4: dengan 4 detik, DPS ke satu mob hampir tidak naik (11 vs 9,7).
Dengan 3 detik, satu mob yang diam di api menerima ±13 DPS (Mk1 ±10), dan area api satu salvo sampai 85 blok (Mk1 12,6).

### 3.3 Cataclysm Firestorm

1. Satu peluru besar ke kerumunan terpadat. Ledakannya hanya melukai target sah, lalu tornado lahir di titik itu.
2. **Tornado** hidup 6 detik dan berjalan 3 blok per detik ke kerumunan terdekat dalam 12 blok. Tanpa target ia diam di tempat *(usulan)*.
   Ia naik dan turun satu blok, tidak menembus tembok, dan melewati permukaan air.
3. Target sah dalam radius 2,5 blok kena **8 damage tiap 0,5 detik**. Mob kebal api juga kena, karena ini angin dan serpihan.
4. **Jejak api** radius 1,5 di jalurnya membakar 5 detik, 4 damage per detik. Tornado dan jejaknya hanya mengenai **target sah** turret itu:
   villager, peliharaan, dan pemain trusted aman. Blok tidak ikut terbakar.
5. **Angkat dan lempar tergantung ukuran dan berat (user).** Daya angkat = 1,8 ÷ volume badan mob (lebar × lebar × tinggi), paling besar 100%, lalu
   dikurangi knockback resistance mob itu. Berlaku otomatis untuk mob dari mod lain.

   | Daya angkat | Yang terjadi | Contoh |
   |---|---|---|
   | 50–100% | Terangkat, berputar ±0,75 detik, lalu terlempar ke samping. Tinggi sampai 7 blok × daya angkat, jadi kena damage jatuh ±4 | Zombie, Creeper, Spider, Enderman 100%; Horse 58% |
   | 15–50% | Hanya terhuyung: lompatan pendek dan tergeser 1–2 blok | Hoglin 26%, Slime besar 21% |
   | Di bawah 15% | Tidak bergerak, tapi menerima damage penuh selama tornado di atasnya | Ravager, Iron Golem, Warden |

   Boss dan daftar `repulsorHeavyMobs` di config selalu masuk baris terakhir. Penunggang dan tunggangannya dihitung satu badan.
6. Mob yang sudah dilempar tidak diangkat lagi selama 2 detik *(usulan)*, supaya tidak terpantul terus di udara.
7. Overwatch: pemain memilih titik jatuh peluru, tornadonya mencari target sendiri.

### 3.4 Angka

| | Mk1 | Mk2 | Cataclysm Firestorm |
|---|---|---|---|
| Damage peluru, radius ledakan | 20, 1,5 blok | 28, 2 blok | 50, 5 blok |
| Peluru, jeda | 1 tiap 3 dtk | 3 tiap 3 dtk | 1 tiap 10 dtk |
| Api | radius 2, 5 dtk, 3/dtk | radius 3, 7 dtk, 4/dtk | jejak radius 1,5, 5 dtk, 4/dtk |
| Tornado | – | – | 6 dtk, radius 2,5, 8 tiap 0,5 dtk |
| Jangkauan (minimum) | 40 (8) | 40 (8) | 56 (8) |
| Ammo | 1 Mortar Shell | 3 per salvo | 4 per tembakan *(usulan)* |

Simulasi satu tembakan Firestorm ke 60 zombie dalam radius 6 (armor 2):

| | Zombie 20 HP mati | 50 HP mati | 100 HP mati |
|---|---|---|---|
| Kerumunan diam | 82% | 48% | 9% |
| Kerumunan berjalan 1,5 blok/dtk | 54% | 33% | – |

Satu mob berat yang sendirian menerima ±146 damage per tembakan (15 DPS; Railgun ke boss 24). Simulasi ini menyederhanakan gerak mob, jadi
angka akhirnya disetel sesudah user mencoba. Semua angka ada di `turret_weapons/*.json` dan bisa diubah server.

### 3.5 Survival

- Mk2: Mk1 + Augment Core Mk2 di Module Workstation.
- Firestorm: Mk2 + Augment Core Mk3 + part baru **Firestorm Barrel** dan **Firestorm Furnace** di Part Assembler *(usulan nama part)*.
- Riset lewat Augment Core Mk2 dan Mk3. Brood Cannon tetap bercabang dari Mortar Mk1 di pohon riset.

## 4. Tampilan dan suara

- **Area api:** bundar, menjalar dari titik ledakan. Tanah retak membara, api bergulung dari lembar animasi beresolusi tinggi (cara yang sama
  dengan ledakan roket, menggantikan lembaran datar 64×64), asap tipis, dan bara yang naik. Padamnya dari tepi ke tengah, menyisakan arang.
- **Tornado:** corong api setinggi ±8 blok, sempit di bawah dan melebar di atas: pita api yang memilin naik, inti kuning-putih, mahkota asap
  hitam, dan rok debu sewarna tanah di kakinya. Badannya meliuk mengikuti arah jalan. Lahir dari bola api ledakan, mati dengan menipis dari bawah.
  Bedanya dari Supernova: oranye, berjalan, dan terbuka ke atas, bukan bola gelap yang diam.
- **Model:** Mk2 = model Mk1 + bone `mk2_*`. Firestorm = model Fortress baru: howitzer laras lebar dengan tungku menyala di pangkalnya.
  Bentuknya dirender dulu untuk disetujui user.
- **Suara baru:** tembakan howitzer, deru tornado yang ikut bergerak, dan lemparan mob. Bahan dari `sfx/mortar_generated.wav`,
  `sfx/flamethrower_generated.wav`, dan katalog earshot, mengikuti alur SFX di `CLAUDE.md`.

## 5. Performa

Satu tornado per turret pada satu waktu (6 detik hidup, 10 detik jeda). Pencarian mob per tornado: sekali per tick dalam radius 2,5 dan sekali per
0,5 detik dalam radius 12. Uji beban: 5 Firestorm melawan 300 zombie, target tambahan < 1 ms per tick; 10 Mortar Mk2 untuk FPS area api.

## 6. Acceptance

1. Husk di dalam radius 2 terbakar; husk di pojok luar lingkaran tidak. Kotak 3x3 lama tidak tersisa di kode.
2. Mk2 memakai 3 peluru dan meninggalkan 3 area api di dekat 3 husk yang terpisah.
3. Tornado bergerak ke husk terdekat, tidak menembus tembok, naik satu blok, dan hilang sesudah 6 detik.
4. Zombie terangkat dan terlempar; Hoglin tergeser saja; Iron Golem dan boss tidak bergerak tapi menerima 8 damage tiap 0,5 detik.
5. Villager, peliharaan, dan pemain trusted tidak terluka dan tidak terangkat. Blaze terluka. Blok kayu di jalur tornado tidak menyala.
6. World lama dengan Mortar termuat. Resep, riset, sync, `geo_check` 0, suite hijau, tampilan sama dengan Oculus + ImmediatelyFast.

## 7. Approaches

- **Tornado berjalan** (dipilih user) vs tembok api (mob ber-HP besar menerobosnya) vs lautan api radius 8 (Mk2 yang dibesarkan).
- **Terlempar** (dipilih user) vs terbakar saja (terasa seperti api biasa) vs terbawa di dalamnya (mirip Supernova).
- **Berat dari ukuran badan + knockback resistance** (dipilih; berlaku untuk semua mob mod) vs daftar mob manual (harus diisi untuk tiap mod) vs
  HP maksimum (zombie 100 HP jadi tidak terangkat padahal badannya sama).

## 8. Rilis

0.6.6 *(usulan)*, sesudah jalur Longshot (0.6.5) di-commit. Ada paket baru, jadi server dan pemain update bersamaan.
