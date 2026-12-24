# Overhaul plasma, bagian 2: jalur Plasma Cannon (Implosion, Ionized Searing, Supernova Cannon)

Status: **ditulis dan dibangun atas kuasa user** (2026-12-24 01:49: "lanjut plasma cannon lgsg, saya mau tinggal tidur"). Ide: user
2026-12-23 23:38 dan jawabannya 23:39 ("A": area di tanah hanya di Mk3; DOT hijau; boss tidak ditarik). Semua yang bertanda *(usulan)*
adalah keputusan saya yang belum dilihat user. Sistem upgrade, resep, riset, Codex: sama dengan bagian 1
(`2026-12-23-plasma-repeater-overhaul-design.md`); di sini hanya yang beda.

```
Plasma Cannon Mk1 [2x2] ─(+Augment Core Mk2)→ Plasma Cannon Mk2 [2x2] ─(+Augment Core Mk3 + 2 part)→ Supernova Cannon [Fortress 3x3]
```

## 1. Intent

Repeater adalah **pelunak**, Cannon jadi **pengumpul**: medan magnet bola plasma runtuh, menyedot kerumunan ke satu titik, baru meledak, dan
yang selamat terbakar plasma dari dalam. Kerumunan yang menumpuk jadi sasaran empuk turret area lain (Cluster Battery, Mortar, Thunderhead).

## 2. Goals dan non-goals

- Ketiga turret memakai satu mekanik: **Implosion → ledakan → Ionized Searing**. Mk1 yang sudah rilis ikut berubah; damage, laju, dan
  jangkauannya tetap.
- Item baru: `plasma_cannon_turret_mk2` (Large) dan `supernova_cannon_turret` (Fortress). Nama: "Plasma Cannon Mk2", "Supernova Cannon"
  *(usulan: dari dua nama user, ini yang lebih pendek)*; Mk1 jadi "Plasma Cannon Mk1".
- Tidak ada area di tanah di Mk1 dan Mk2. "Radiasi termal 4 detik" ide awal Mk2 menjadi Searing 4 detik pada musuhnya *(usulan)*.
- Yang bukan target sah tidak pernah ditarik, terluka, atau terbakar. Tidak ada blok yang rusak.

## 3. Mekanik

### 3.1 Implosion

1. Bola berhenti di target sah atau blok pertama. Target itu kena damage langsung. Di titik itu terbuka **sumur** selama `pull_ticks`.
2. Tiap tick, semua target sah dalam `pull_radius` ditarik ke tengah. Kecepatannya dihitung supaya semua tiba saat sumur habis.
3. Mereka menumpuk jadi **cakram rapat**, bukan satu titik *(usulan)*: paling banyak ±4 mob per blok persegi, yang terdekat di tengah.
   Alasannya dua: aturan vanilla `maxEntityCramming` melukai mob bila lebih dari 24 bertumpuk, dan saling dorong ratusan mob di satu titik
   membuat server tersendat. Damage cramming juga dibatalkan untuk mob yang sedang atau baru saja ditarik.
4. Knockback resistance mengurangi tarikan; mob di `repulsorHeavyMobs` memakai angka Repulsor. **Boss tidak ditarik**, tetapi kena yang lain.
5. Penunggang ditarik bersama tunggangannya. Terbang: ditarik tiga dimensi. Di tanah: melompati undakan 1 blok.
6. Bila dua sumur berebut satu mob, sumur Mk3 menang, lalu yang lebih dulu ada *(usulan)*.
7. Sumur habis → **ledakan** di tengahnya: `blast_damage` di pusat, separuhnya di tepi (aturan lama). Tetap jalan bila turretnya hilang.

### 3.2 Ionized Searing

Debuff milik Bastion (pola `TurretBurn`), pada semua target yang kena ledakan: `sear_damage` per detik selama `sear_ticks`, **menembus
armor**, dan gerak −30%. Air tidak memadamkannya dan mob kebal api tetap kena. Tidak menumpuk: waktu terlama dan damage tertinggi yang
berlaku. Jeda kebal vanilla tidak disentuh (`Hitscan.aside`). Bonus Superheated berlaku. Dari Mk3, selama itu armor **hilang seluruhnya**.
Searing dipasang sebelum damage ledakan, jadi supernova sudah mengabaikan armor.

### 3.3 Mk2: tubrukan

Saat sumur habis, tiap mob yang ditarik dan bersentuhan dengan mob lain yang juga ditarik kena `slam_damage` sekali (tipe peluru, armor
berlaku). Mob yang sendirian tidak.

### 3.4 Mk3: Supernova Cannon

1. Memilih **kerumunan terpadat** (aturan Cluster Battery) *(usulan)*: senjata pengumpul tidak berguna pada satu mob. Bolanya
   **menembus** yang dilewati (masing-masing kena 40) dan runtuh di tengah kerumunan itu *(usulan, setelah melihatnya di game: tadinya
   berhenti di mob terdepan, jadi separuh kerumunan lolos)*.
2. Sumur 9 blok (user: 8–10) selama 1,5 detik. Mob **terperangkap**: terangkat, berputar mengelilingi inti, tidak bisa kabur, dan Enderman
   tidak bisa teleport. Tidak ada damage jatuh setelahnya.
3. Supernova: 80 di pusat (user: "45+"; dinaikkan karena Cluster Battery sudah rata-rata 60 per mob tiap 8 detik) *(usulan)*.
4. **8 anak plasma** terlempar merata, mendarat ±4,5 blok dari pusat, meledak kecil, dan meninggalkan **tanah plasma** 5 detik yang melukai
   target sah tiap 0,5 detik. Kedelapannya membentuk cincin, jadi yang keluar dari pusat harus melewatinya.

### 3.5 Angka

| | Mk1 | Mk2 | Supernova Cannon |
|---|---|---|---|
| Damage langsung / ledakan | 18 / 14 | 25 / 20 | 40 / 80 |
| Radius ledakan | 4 | 5 | 8 |
| Radius / lama tarikan | 4 / 8 tick | 5,5 / 6 tick | 9 / 30 tick |
| Tubrukan | – | 8 | 12 |
| Searing | 3 per dtk, 3 dtk | 4 per dtk, 4 dtk | 5 per dtk, 5 dtk, armor hilang |
| Jeda | 2,5 dtk | 2,5 dtk | 10 dtk (isi daya 2 dtk) |
| Jangkauan / jarak minimum | 40 / 4 | 40 / 4 | 48 / 8 |
| Kecepatan bola | 0,8 | 0,9 | 0,7 |
| Plasma Cell | 1 | 1 | 4 |
| Anak plasma | – | – | 8 × 10 dmg radius 2; tanah radius 2,5: 3 per 0,5 dtk, 5 dtk |

## 4. Tampilan dan suara

- **Implosion:** kebalikan dari ledakan: serpihan cahaya dan debu tersedot ke dalam dengan jalur melengkung, cakram pusaran tipis di tanah
  sampai batas tarikan, inti mengecil dan makin terang. Bukan kubah (Repulsor) dan bukan cincin yang melebar (ledakan lain).
- **Ledakan Mk1/Mk2:** ledakan plasma yang sudah disetujui user (12-22), sekarang di akhir tarikan.
- **Supernova:** inti gelap dengan cakram akresi hijau, mob mengorbit, semburan kutub; lalu kilat putih, cangkang plasma yang robek, dan 8 komet.
- **Searing:** ion hijau kecil mengorbit badan mob pada dua lintasan miring. Bukan retakan (Superheated), api, atau percikan (stun).
- **Tanah plasma:** kolam berpijar dengan serat energi yang bergerak dan tepi terang.
- **Model:** Mk2 memakai bone `mk2_*`. Mk3 model Fortress baru dari kode; **belum disetujui user**, karena user tidur: empat cakar mengelilingi matahari plasma, tiga cincin berputar.
- **Suara baru:** sedotan, tembakan dan isi daya Mk3, supernova.

## 5. Performa

Sumur: satu pencarian entity per tick per sumur aktif, tanpa kerja bila tidak ada sumur. Tubrukan dihitung sekali per ledakan. Efek digambar
dari daftar di client (tidak memakai anggaran partikel). Uji beban: 5 Supernova dan 20 Mk2 melawan 300 zombie.

## 6. Acceptance

1. Mk1: husk 3,5 blok dari titik impak berada ≤1,5 blok saat meledak; damage langsung 18, ledakan setelah 8 tick.
2. 40 husk ditarik: tidak ada damage cramming. Villager, pemain sendiri, dan boss tidak bergeser.
3. Searing 3 per detik menembus armor 20, tiga kali, gerak × 0,7, lalu hilang tanpa sisa; mob kebal api tetap kena.
4. Mk2: dua husk bertubrukan masing-masing kena 8; husk sendirian 0.
5. Mk3: mob dalam 9 blok tertahan 30 tick, supernova melukainya, armor 0 selama Searing; 8 anak mendarat dan membakar tanah; Enderman tidak
   teleport saat ditahan; tidak ada damage jatuh.
6. Ledakan tetap terjadi bila turret dibongkar saat sumur terbuka. Memilih kerumunan terpadat. Resep, riset, sync, `geo_check` 0, suite hijau.

## 7. Approaches

- **Tarik dulu, baru meledak** (dipilih: ledakan mengenai semua yang terkumpul, dan ada jeda tegang yang terlihat) vs meledak lalu menarik
  (mob terluka di tepi, lalu menumpuk tanpa akibat).
- **Kecepatan langsung per tick** (dipilih: pasti tiba, berhenti bersih) vs satu dorongan seperti Repulsor (gesekan dan undakan membuatnya meleset).
- **Searing sebagai kelas sendiri** (dipilih) vs memakai `TurretBurn` (padam oleh air, kebal api, tipe damage api).
