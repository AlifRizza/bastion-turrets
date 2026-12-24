# Upgrade Railgun dan Hydra Missile Pod: Mk2, Oblivion Rail-Cannon, Harbinger Swarm Array

Status: **disetujui user** 2026-12-24 20:36 ("okee", dengan charge Mk3 6 detik dan nerf Mk2). Brainstorm: user 2026-12-24 20:11–20:36. Yang bertanda *(usulan)* adalah keputusan saya yang belum
dibahas dengan user. Sistem upgrade, resep, riset, dan Codex: sama dengan jalur lain (`2026-12-24-mortar-upgrades-design.md`).

```
Railgun Mk1 [Large 2x2] ─(+Augment Core Mk2)→ Railgun Mk2 [Large] ─(+Augment Core Mk3 + 2 part)→ Oblivion Rail-Cannon [Fortress 3x3]
Hydra Missile Pod Mk1 [Large] ─(+Augment Core Mk2)→ Hydra Missile Pod Mk2 [Large] ─(+Augment Core Mk3 + 2 part)→ Harbinger Swarm Array [Fortress]
```

## 1. Intent

- **Railgun = pembunuh boss.** Mk2 melubangi target sehingga semua serangan lebih sakit. Mk3 menghancurkan boss, juga yang bersembunyi di balik tembok.
- **Hydra = hujan misil pelacak.** Mk2 menambah jumlah dan pelacakan. Mk3 memenuhi langit dengan 48 misil yang memburu targetnya satu per satu.

## 2. Goals dan non-goals

- Item baru: `railgun_turret_mk2` ("Railgun Mk2"), `oblivion_turret` ("Oblivion Rail-Cannon"), `missile_launcher_turret_mk2`
  ("Hydra Missile Pod Mk2"), `harbinger_turret` ("Harbinger Swarm Array"). Kedua turret lama mendapat akhiran "Mk1".
- Angka Mk1 tidak berubah.
- Harbinger bukan senjata area: tiap misil mengejar satu target (area = Cluster Battery dan Javelin).
- Rail-Cannon tidak merusak blok. Turret tetap tidak menyerang Ender Dragon (keputusan user 2026-11-10).

## 3. Mekanik

**"Giant"** di dokumen ini = mob bertag boss, atau max HP di atas 150. Berlaku untuk Railgun Mk2 dan kedua Mk3 *(usulan untuk Mk2; Mk1 hanya melihat tag)*.

### 3.1 Railgun Mk2

1. 85 damage, **×2,2 ke giant (187)**: ide awal user ×2,5, diturunkan supaya Mk3 lebih cepat membunuh boss (user 20:36). Charge 2,4 detik, satu siklus 4,4 detik, jangkauan 100 blok. Tetap mengabaikan armor.
2. **Fractured:** target yang selamat menerima **+20% damage dari semua serangan** (turret, pemain, mob) selama 6 detik. Tembakan ulang
   memperbarui waktunya, tidak menumpuk. Bukan efek vanilla, jadi susu, regenerasi, atau pembersih efek tidak menghapusnya.
3. Fractured **dijumlahkan** dengan Hunter's Mark dan Superheated. Railgun ikut menikmati bonusnya sendiri: 224 ke giant mulai tembakan kedua.

### 3.2 Oblivion Rail-Cannon

1. Charge **6 detik** (user 20:36, dulu 8), lalu tembakan **instan** yang menembus **semua** target sah di garisnya, 120 blok. Mengabaikan armor.
2. **120 damage. Ke giant: ×2,5 di 150 HP, +0,1 tiap tambahan 400 max HP, paling tinggi ×10** (angka user 20:34, karena armor diabaikan 100%).
3. Jeda sesudah tembakan 0,5 detik, jadi satu siklus 6,5 detik. DPS Mk3 ke giant di atas Mk2 di semua ukuran (46 vs 42,5 di 150 HP).

   | Max HP | Damage | Tembakan sampai mati | Mk2 |
   |---|---|---|---|
   | 300 (Wither) | 305 | 1 (7 dtk) | 2 (9 dtk) |
   | 500 (Warden) | 311 | 2 (13,0 dtk) | 3 (13,2 dtk) |
   | 1.000 | 326 | 3 (20 dtk) | 5 (22 dtk) |
   | 2.000 | 356 | 5 (33 dtk) | 10 (44 dtk) |
   | 5.000 | 446 | 9 (59 dtk) | 23 (101 dtk) |

   (Satu turret, sudah termasuk Fractured dan Execute, tanpa regenerasi boss.) Karena tembakannya lebih jarang, Mk2 masih 2–4 detik lebih cepat di
   151–187, 305–411, dan 697–860 max HP: di situ Mk3 butuh satu tembakan lagi untuk sisa darah yang kecil.
4. **Tembus tembok:** total 8 blok padat di garis tembak, tanpa merusaknya. Hanya **giant** yang dibidik dari balik tembok; mob lain butuh garis pandang
   biasa, tapi tetap kena kalau berada di garis itu.
5. **Execute:** target dengan darah di bawah 25% sebelum tembakan menerima damage ×2. Pasti, bukan peluang.
6. **Disruption:** menghapus efek baik (Strength, Speed, Regeneration, Resistance, dan lainnya) dan absorption sebelum damage dihitung.
   Perisai khusus boss dari mod lain tidak dijamin.
7. **Stagger:** giant yang selamat berhenti 2,5 detik, lalu kebal stagger 8 detik dari turret mana pun. Satu turret sendirian jadi men-stagger tiap
   tembakan kedua (tiap 13 detik). Ini pengecualian dari aturan "boss kebal stun", yang tetap berlaku untuk Tesla. Boss mod yang digerakkan kode sendiri bisa saja tidak berhenti.
8. **Fractured** seperti Mk2, tapi 12 detik, supaya tidak putus di antara tembakan.
9. **Gelombang kejut** di tiap target yang kena melempar target sah lain dalam 6 blok. Boss tidak terlempar.

### 3.3 Hydra Missile Pod Mk2

1. 16 misil (8 per pod), 10 + 8 damage radius 2,8, jangkauan 56 blok. Mode tunggal dan salvo tetap ada.
2. Isi ulang 1,1 detik per misil (Mk1 1,5), jadi salvo penuh tetap siap tiap ±18 detik.
3. Misil yang targetnya mati mencari target baru dalam 16 blok (Mk1: 10).

### 3.4 Harbinger Swarm Array

1. Salvo **48 misil** (user) dalam ±1,2 detik, tiap 12 detik. 8 + 6 damage radius 2,2, jangkauan 64 blok, darat dan udara.
2. **Omni-Lock:** sampai 24 target, masing-masing 2 misil (±24 damage, cukup untuk zombie 20 HP). Target lebih sedikit berarti misilnya dibagi rata.
3. **Ada giant:** paling sedikit 24 misil ke giant terbesar, sisanya ke yang lain *(usulan)*. Kalau giant itu sendirian, 48 misil ke dia: sampai 672 damage.
4. **Retargeting:** target mati di tengah jalan, misil berbalik ke target sah terdekat dalam 24 blok. Tanpa target ia terbang terus sampai bahan bakarnya habis.
5. Misil naik tegak, meliuk spiral, lalu menukik. Di bawah atap puncaknya menyesuaikan; ruang kosong di atas turret minimal 5 blok *(usulan)*.
6. **Overwatch:** 16 kunci, 3 misil per kunci *(usulan)*. Hydra Mk2 juga 16 kunci, satu per tabung.

### 3.5 Angka

| | Railgun Mk1 | Railgun Mk2 | Rail-Cannon | Hydra Mk1 | Hydra Mk2 | Harbinger |
|---|---|---|---|---|---|---|
| Damage | 60 | 85 | 120 | 7 + 6 | 10 + 8 | 8 + 6 |
| Ke giant | ×2 (tag boss) | ×2,2 | ×2,5–×10 | – | – | – |
| Siklus | 5 dtk | 4,4 dtk | 6,5 dtk | ±18 dtk per 12 | ±18 dtk per 16 | 12 dtk per 48 |
| Jangkauan | 80 | 100 | 120 | 48 | 56 | 64 |
| Ammo per tembakan | 1 Rail Slug | 1 | 4 *(usulan)* | 1 per misil | 1 per misil | 16 per salvo |
| FE per tembakan | 8.000 | 10.000 *(usulan)* | 30.000 *(usulan)* | – | – | – |

Semua angka ada di `turret_weapons/*.json` dan bisa diubah server.

### 3.6 Survival

- Mk2: Mk1 + Augment Core Mk2 di Module Workstation.
- Rail-Cannon: Mk2 + Augment Core Mk3 + part **Oblivion Rails** dan **Flux Capacitor**. Harbinger: Mk2 + Augment Core Mk3 + part **Swarm Silo** dan
  **Swarm Guidance Core** *(usulan nama part)*.
- Riset lewat Augment Core Mk2 dan Mk3. World lama dengan Railgun dan Hydra tetap termuat.

## 4. Tampilan dan suara

- **Fractured:** retakan putih-biru tajam yang memancar dari titik kena di badan target. Harus jelas beda dari retakan hijau Superheated dan siku merah Hunter's Mark.
- **Rail-Cannon, charge:** kapasitor berputar makin cepat, udara dan debu tersedot sepanjang laras, kilat putih-biru. Giant di balik tembok menyala sebagai siluet.
- **Rail-Cannon, tembakan:** garis tebal putih-biru dengan inti putih, beberapa cincin kejut di sepanjang garis, debu terlempar, lalu sisa plasma berdesis ±1 detik.
  Di tiap sisi tembok yang ditembus muncul lubang cahaya yang memudar. Kilat layar mengikuti batas yang sudah ada, supaya tidak menyilaukan pemain.
- **Harbinger:** semua katup pod membuka berurutan, 48 misil mikro naik dan meliuk dengan jejak asap putih tipis, lalu ledakan kecil beruntun.
  Mob tetap terlihat di antara ledakannya.
- **Model:** Mk2 = model Mk1 + bone `mk2_*` (pod Hydra Mk2 punya 8 tabung). Rail-Cannon = laras ganda panjang berlapis induktor dengan kapasitor besar yang berputar.
  Harbinger = pod vertikal bertingkat dengan katup. Glow model cyan seperti turret lain. **Bentuk kedua Mk3 dirender dulu untuk disetujui user.**
- **Suara baru:** gasing elektromagnetik 6 detik, tembakan Rail-Cannon, retak Fractured, rentetan peluncuran Harbinger. Bahan dari `sfx/railgun_*`,
  `sfx/missile_launcher_generated.wav`, dan katalog earshot, mengikuti alur SFX di `CLAUDE.md`.

## 5. Performa

- Harbinger: 48 misil per salvo, jadi 240 untuk 5 turret. Pencarian target ulang hanya saat targetnya mati. Jejak asap sekarang dibatasi 96 di seluruh layar, jadi
  misil mikro memakai jejak ringan dengan plafon sendiri.
- Rail-Cannon: garis pandang tembus tembok hanya dihitung untuk giant.
- Uji beban: 5 Harbinger dan 5 Rail-Cannon melawan 300 zombie, target tambahan < 1 ms per tick; FPS dicatat sebelum dan sesudah.

## 6. Acceptance

1. Railgun Mk2 memberi 85 ke husk dan 187 ke Wither. Target Fractured menerima 20% lebih dari turret **dan** pemain; hilang sesudah 6 detik; dijumlahkan dengan Hunter's Mark.
2. Damage Rail-Cannon di 150, 500, 1.000, dan 20.000 max HP sesuai rumus (plafon ×10). Execute ×2 hanya di bawah 25%.
3. Giant di balik 8 blok kena, di balik 9 blok tidak dibidik. Zombie di balik tembok tidak dibidik, tapi kena bila di garisnya. Tidak ada blok yang berubah.
4. Efek baik dan absorption hilang. Giant berhenti 2,5 detik dan tidak bisa di-stagger lagi selama 8 detik, juga oleh turret kedua. Tesla tetap tidak men-stun boss.
5. Hydra Mk2: 16 tabung terisi, terkirim ke client, dan ditembakkan; 16 kunci Overwatch bekerja; Mk1 tetap 12.
6. Harbinger: 24 husk masing-masing mendapat 2 misil; satu giant sendirian mendapat 48; misil yang targetnya mati berbalik ke target lain.
7. Villager, peliharaan, dan pemain trusted di garis Rail-Cannon dan di jalur misil tidak terluka.
8. Resep, riset, sync, `geo_check` 0, suite hijau, tampilan sama dengan Oculus + ImmediatelyFast.

## 7. Approaches

- **Multiplier naik halus** (dipilih user) vs bertingkat (melompat di batasnya) vs tetap. ×3,5 dengan +1 atau +0,3 per 500 HP ditolak user karena terlalu kuat.
- **Rail-Cannon gabungan** ide user dan tembus tembok (dipilih user) vs salah satunya saja.
- **Harbinger** (ide user) vs Lernaean Swarm (kill melahirkan 2 misil) vs misil yang mengorbit (mirip Hive Carrier).
- **Fractured terpisah dari Hunter's Mark** vs memakai ulang Hunter's Mark: dipisah, karena Fractured juga berlaku untuk pukulan pemain dan turret penembaknya sendiri.

## 8. Rilis

0.6.7 *(usulan)*. Ada paket baru, jadi server dan pemain update bersamaan.

## Penyesuaian setelah tes user (2026-12-24 22:53)

1. **Harbinger diam:** menara tidak berputar ke arah musuh, juga di bawah Overwatch.
2. **Gelombang kejut Rail-Cannon** memberi 50% base damage (60) ke musuh lain dalam 6 blok dari tiap target, sekali per tembakan. Damage penuh hanya untuk yang ada di garis tembak.
3. **HP minimal** di GUI ketiga Railgun: turret hanya membidik target dengan max HP minimal sebesar itu; 0 = semua.
4. **Garis tembakan** semua turret digambar ulang tanpa tepi dan tanpa ujung terpotong (`SoftBeam`).
