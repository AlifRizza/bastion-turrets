# Upgrade Longshot: Longshot Mk2 dan Reaper Marksman (Mk3)

Status: **disetujui user** 2026-12-24 14:46 ("setuju, commit"). Brainstorm: user 2026-12-24 14:39–14:43 (idenya sendiri, lalu dua jawaban "A"). Yang bertanda *(usulan)*
adalah keputusan saya yang belum dibahas dengan user. Sistem upgrade, resep, riset, dan Codex: sama dengan jalur lain
(`2026-12-24-repulsor-upgrades-design.md`).

```
Longshot Mk1 [1x1] ─(+Augment Core Mk2)→ Longshot Mk2 [1x1] ─(+Augment Core Mk3 + 2 part)→ Reaper Marksman [Large 2x2]
```

## 1. Intent

Longshot sekarang hanya satu peluru berat yang menembus dua target. Jalurnya jadi **pemburu**: Mk2 menandai target supaya turret lain lebih
sakit, Mk3 menembakkan satu peluru pintar yang berbelok dari target ke target di tengah kerumunan. Belum ada turret yang melakukan keduanya.

## 2. Goals dan non-goals

- Item baru: `sniper_turret_mk2` ("Longshot Mk2") dan `reaper_turret` ("Reaper Marksman"). "Longshot" jadi "Longshot Mk1", angkanya tidak berubah.
- Bukan pembunuh boss: itu tetap Railgun. Ke target tunggal Reaper kena sekali saja (user: pilihan A).
- Bukan petir berantai atau ledakan: tetap satu peluru kinetik yang mengenai satu target setiap kali.

## 3. Mekanik

### 3.1 Hunter's Mark (Mk2 dan Reaper)

1. Target yang **selamat** dari tembakan ditandai 5 detik. Kena lagi memulai ulang waktunya; tidak menumpuk. Boss juga bisa ditandai.
2. Target bertanda menerima **+25% damage dari semua turret Bastion lain**, termasuk ledakan, api, dan unitnya. Turret yang menandai tidak
   mendapat bonus dari tandanya sendiri; bila dua turret menandai target yang sama, penanda terakhir yang dihitung *(usulan)*.
   Pukulan pemain, panah, dan mod lain tidak berubah.
3. Bonusnya **dijumlahkan** dengan Superheated: +25% dan +40% jadi +65%, bukan +75%.
4. Tembakan yang menandai tidak mendapat bonus itu; tanda berlaku mulai hit berikutnya.

### 3.2 Penembus armor (Mk2 dan Reaper)

Hit mengabaikan **50% armor yang tersisa** pada target, jadi sesudah pengurangan dari Superheated. Armor toughness, enchantment Protection, dan
Resistance tetap berlaku *(usulan)*.

### 3.3 Longshot Mk2

Seperti Mk1, dengan angka lebih besar. Pelurunya menembus 2 target tambahan dalam garis lurus (total 3; Mk1 total 2). Tiap target yang kena
dan selamat ditandai.

### 3.4 Reaper Marksman

1. Tembakan pertama seperti Longshot: charge, laser bidik, peluru lurus ke target pilihan filter GUI *(usulan: pemain tetap yang memilih prioritas)*.
2. Dari badan target yang kena, peluru berbelok ke target sah dengan **darah tersisa terbanyak** dalam 12 blok yang belum kena peluru itu dan
   jalurnya tidak terhalang blok. Total 3 target.
3. Damage naik tiap kena: **40 / 55 / 70** (×1, ×1,375, ×1,75 dari damage dasar, jadi modul damage ikut menguatkan semuanya). Ini berlaku
   walaupun target sebelumnya mati.
4. Peluru mengejar target yang bergerak. Bila target itu mati atau tertutup blok sebelum peluru sampai, peluru memilih lagi sekali dari
   tempatnya; bila tidak ada, ia habis *(usulan)*.
5. Tanpa target lain di sekitarnya, peluru kena sekali lalu terbang lurus. Target yang sama tidak pernah kena dua kali.
6. Pantulan boleh melewati jangkauan 80 blok, tapi hanya mengenai target sah turret itu (filter, trusted, PvP). Villager, hewan peliharaan, dan
   pemain trusted tidak pernah dipilih dan tidak menghalangi.
7. **Penetrator Module** menambah 1 target per tingkat tembus, masing-masing 70 *(usulan)*. Hanya satu modul per jenis yang bisa dipasang, jadi
   paling banyak 6 target per peluru (Penetrator Mk3).
8. Overwatch: pemain membidik tembakan pertama, belokannya otomatis. Kena blok lebih dulu berarti tidak ada belokan.

### 3.5 Angka

| | Mk1 | Mk2 | Reaper Marksman |
|---|---|---|---|
| Damage | 24 | 36 | 40 / 55 / 70 |
| Target per peluru | 2 (garis lurus) | 3 (garis lurus) | 3 (berbelok, radius 12) |
| Charge + jeda | 1,5 + 1,5 = 3,0 dtk | 1,3 + 1,5 = 2,8 dtk | 1,3 + 1,7 = 3,0 dtk |
| DPS satu target / semua target | 8 / 16 | 13 / 39 | 13 / 55 |
| Jangkauan | 64 blok | 72 blok | 80 blok |
| Tembus armor | – | 50% | 50% |
| Hunter's Mark | – | +25%, 5 dtk | +25%, 5 dtk |
| Ammo per tembakan | 1 Sniper Round | 1 | 1 *(usulan)* |

DPS dihitung sebelum armor dan bonus tanda. Sebagai pembanding, Railgun ke boss 24 DPS dan mengabaikan seluruh armor. Semua angka ada di
`turret_weapons/*.json` dan bisa diubah server; bonus dan lama tanda di config server.

### 3.6 Survival

- Mk2: Longshot Mk1 + Augment Core Mk2 di Module Workstation.
- Reaper: Longshot Mk2 + Augment Core Mk3 + part baru **Reaper Barrel** dan **Reaper Seeker Core** di Part Assembler *(usulan nama part)*.
- Riset: lewat Augment Core Mk2 dan Mk3, seperti jalur lain. Di Codex tampil di bagian Upgrades halaman Longshot.

## 4. Tampilan dan suara

- **Hunter's Mark:** empat siku bidik tipis mengapit badan target dan satu wajik kecil di atas kepala, merah *(usulan: hijau Longshot terlalu
  dekat dengan retakan plasma)*. Siku mengatup cepat saat menandai, berdenyut pelan, dan memudar di detik terakhir. **Terlihat menembus
  tembok**, lebih redup di balik blok, oleh semua pemain di sekitarnya. Digambar sendiri: bukan efek Glowing, tanpa ikon atau partikel ramuan.
- **Peluru Reaper:** batang pijar putih-amber dengan sirip cahaya dan pita jejak tipis yang bertahan ±0,6 dtk, jadi seluruh jalurnya
  terbaca. Di tiap target ia menikung dengan lengkung halus, bukan patah. Tiap ruas makan 3–4 tick supaya mata bisa mengikuti, dan tiap kena
  jejaknya makin panas: amber, putih-amber, putih.
- **Kena:** kilat garis tajam searah peluru dan serpihan pijar, tanpa bola api atau cincin; makin besar di tiap belokan.
- **Laser bidik** Longshot dipakai ketiganya.
- **Model:** Mk2 = model Mk1 + bone `mk2_*` (peredam laras, pemandu di teropong, strip pangkat). Reaper = model Large baru: laras panjang
  bersirip dengan sirip pengarah yang membuka saat charge, dan kepala sensor ganda. Bentuknya dirender dulu untuk disetujui user.
- **Suara baru:** tembakan Reaper, desing belok yang nadanya naik tiap ruas, dan klik kunci saat target ditandai (dibatasi per tick). Bahan dari
  `sfx/sniper_*`, mengikuti alur SFX di `CLAUDE.md`.

## 5. Performa

Tanda disimpan per mob yang ditandai saja; tanpa tanda, tidak ada kerja per tick. Pencarian target belokan hanya terjadi saat peluru kena:
paling banyak 6 per tembakan. Uji beban: 10 Reaper melawan 300 zombie, target tambahan < 1 ms per tick. Tampilan tanda dibatasi 64 yang terdekat.

## 6. Acceptance

1. Mk2: tiga husk berjajar kena 36, yang keempat tidak. Husk yang selamat bertanda 5 detik; yang mati tidak.
2. Turret lain ke target bertanda memberi 1,25×; Longshot penandanya dan pukulan pemain 1×. Dengan 8 stack Superheated: 1,65×.
3. Target ber-armor menerima damage sebesar armornya dibelah dua; tanpa armor tidak berubah.
4. Reaper: tiga husk terpisah kena 40, 55, 70, urut dari darah terbanyak sesudah yang pertama. Satu husk sendirian kena sekali, 40.
5. Husk di balik tembok, villager, dan hewan peliharaan dalam 12 blok tidak dipilih. Target yang mati di tengah jalan diganti.
6. Penetrator Mk1 memberi 4 target, Penetrator Mk3 memberi 6.
7. World lama dengan Longshot termuat tanpa error. Resep, riset, sync, `geo_check` 0, suite hijau, tampilan sama dengan Oculus + ImmediatelyFast.

## 7. Approaches

- **Kena sekali ke target tunggal** (dipilih user) vs berputar balik 165 damage (mengalahkan Railgun) vs berputar balik 120 (setara Railgun).
- **Siklus 3 detik** (dipilih user) vs 4 detik (kalah dari Mk2 ke satu target) vs 5 detik (tanda bisa putus di antara tembakan).
- **Peluru berbelok yang dihitung server** (dipilih; ringan, damage dan gambar selalu cocok) vs entity peluru sungguhan (lebih mahal, dan pada
  12 blok per tick bisa melompati target) vs semua target kena seketika (jalurnya tidak terbaca, jadi mirip petir berantai).
- **Tanda buatan sendiri** (dipilih) vs efek Glowing vanilla (melanggar aturan tanpa efek vanilla, dan tidak bisa membawa bonus damage).

## 8. Rilis

0.6.5 *(usulan)*, sesudah jalur Repulsor (0.6.4) di-commit. Ada paket baru, jadi server dan pemain update bersamaan.
