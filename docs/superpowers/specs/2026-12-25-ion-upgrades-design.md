# Upgrade Ion Projector: Mk2 dan Phased Ion Resonator (Mk3)

Status: **dikerjakan tanpa menunggu persetujuan spec** (user 2026-12-25 00:52: "lanjut ke ion habis itu, gw tinggal tidur ya"). Brainstorm: user 2026-12-24 23:55 – 2026-12-25 00:00.
Yang bertanda *(usulan)* adalah keputusan saya yang belum dibahas dengan user. Sistem upgrade, resep, riset, dan Codex: sama dengan jalur lain.

```
Ion Projector Mk1 [1x1] ─(+Augment Core Mk2)→ Ion Projector Mk2 [1x1] ─(+Augment Core Mk3 + 2 part)→ Phased Ion Resonator [Large 2x2]
```

## 1. Intent

- **Ion = energi yang menular lewat tembok.** Mk1 menyambar yang ada di sekitar titik kena. Mk2 menyambar lebih jauh dengan satu lompatan.
- **Mk3 mengikat kerumunan jadi satu.** Senjata satu target milik turret lain, dan pukulan pemain, ikut melukai semua yang terikat. Belum ada turret yang melakukan ini.

## 2. Goals dan non-goals

- Item baru: `ion_rifle_turret_mk2` ("Ion Projector Mk2"), `ion_resonator_turret` ("Phased Ion Resonator"). Turret lama jadi "Ion Projector Mk1", angkanya tidak berubah.
- Mk3 bukan pembunuh boss: melawan satu musuh ia lemah (disetujui user).
- Bukan efek vanilla (tanpa ikon, susu tidak menghapusnya). Tidak merusak blok.

## 3. Mekanik

### 3.1 Ion Projector Mk2

1. 11 damage; medan radius 4, 7 damage, menembus tembok (Mk1: 8; 3 blok, 5).
2. **Lompatan:** 4 tick *(usulan)* sesudah medan pertama, medan kedua yang sama muncul di salah satu musuh yang tersambar, yaitu yang paling banyak punya tetangga
   yang belum kena. Musuh yang sudah kena bolt atau medan pertama tidak kena lagi. Tanpa tetangga baru, tidak ada lompatan.

### 3.2 Phased Ion Resonator

1. **Tembakan:** sinar ion instan, 28 damage ke musuh pertama di garisnya (blok menahannya, jadi target utama harus terlihat). Sampai **7 musuh lain** dalam 8 blok *(usulan)*
   dari target itu tersambung dan kena 16, juga di balik tembok. Yang belum terikat didahulukan, lalu yang paling berjauhan satu sama lain (user 2026-12-25 12:00: jaringnya harus lebar, jangan ke musuh yang menempel).
2. **Ionic Resonance (terikat, 4 detik):**
   - **40% damage** yang masuk ke satu musuh terikat ikut diterima setiap musuh lain di jaring yang sama, dari sumber apa pun: turret, pemain, mob. Yang dihitung damage
     sesudah armor, dan yang diterima tidak dikurangi armor lagi.
   - Satu ledakan yang mengenai beberapa musuh terikat **tidak berlipat** *(usulan)*: yang sudah kena langsung tidak menerima bagian lagi, yang lain menerima 40% dari damage terbesarnya.
     Tanpa aturan ini, satu bom ke 8 musuh terikat memberi 3,8 kali damage.
   - Damage yang dibagi, Web Zone, dan ledakan resonansi tidak dibagi lagi. Api yang membakar sendiri (burn, sear, on fire) juga tidak *(usulan, sesudah review)*:
     delapan musuh yang terbakar bersama akan terbakar hampir 4 kali lebih cepat. Sapuan pedang dihitung satu serangan.
   - Musuh yang teleport (Enderman) lepas dari jaring tanpa meledak *(usulan, sesudah review)*.
   - Di bawah Overwatch pemain memilih target utama; siapa yang ikut terikat tetap ditentukan filter turret, juga untuk lompatan Mk2.
   - Gerak melambat 50%.
   - Satu musuh hanya bisa berada di satu jaring *(usulan)*. Tembakan ke musuh yang sudah terikat tetap melukai.
3. **Web Zone:** musuh lain di area di antara yang terikat (bidang yang dibatasi mereka, dan 0,75 blok di sekitar tiap benang) kena 4 damage tiap 0,5 detik dan melambat 50%.
4. **Ledakan resonansi:** 12 damage radius 2,5 ke semua musuh, stun 1 detik (boss kebal, jeda kebal stun yang ada tetap berlaku).
   - Musuh terikat yang **mati** meledak sendiri, sisanya tetap terikat (pilihan user A).
   - Sesudah 4 detik semua yang tersisa meledak beruntun, satu tiap 3 tick *(usulan)*, dari target utama ke luar. Yang meledak ikut kena ledakannya sendiri.
5. Turret mendahulukan target yang belum terikat, dan pindah kalau targetnya sudah diikat jaring lain *(usulan)*, supaya dua Resonator tidak membuang tembakan.
6. Menara tidak berputar *(usulan)*: bola ionnya menembak ke segala arah, seperti Harbinger dan Thunderhead yang diam.

### 3.3 Angka

| | Ion Mk1 | Ion Mk2 | Resonator |
|---|---|---|---|
| Damage | 8 | 11 | 28 utama, 16 tersambung |
| Area | 3 blok, 5 | 4 blok, 7, lompat 1 kali | sampai 8 musuh dalam 8 blok |
| Siklus | 0,8 dtk | 0,8 dtk | 5 dtk *(usulan)* |
| Jangkauan | 32 | 36 *(usulan)* | 40 *(usulan)* |
| FE per tembakan | 1.200 | 1.600 *(usulan)* | 12.000 *(usulan)* |

Semua angka ada di `turret_weapons/*.json` dan bisa diubah server.

### 3.4 Survival

- Mk2: Mk1 + Augment Core Mk2 di Module Workstation. Resonator: Mk2 + Augment Core Mk3 + part **Resonance Pillars** dan **Ion Sphere** *(usulan nama)*.
- Riset lewat Augment Core Mk2 dan Mk3. World lama dengan Ion Projector tetap termuat.

## 4. Tampilan dan suara

- **Bahasa bentuk: gelombang berdiri.** Benang ion adalah senar yang bergetar mulus dengan simpul terang yang diam, bukan petir bergerigi (Tesla) dan bukan retakan (Fractured, Superheated).
  Warna biru-ungu ion (#8099FF) dengan inti putih.
- **Web Zone:** selaput tipis transparan di antara benang dengan riak yang merambat dari target utama. Mob di dalamnya tetap terlihat jelas.
- **Sebelum meledak:** getaran benang makin rapat di detik terakhir, jadi pemain tahu kapan meledaknya.
- **Ledakan resonansi:** tiga cincin tipis pada sumbu berbeda (seperti orbit atom) mengembang ke radius 2,5, dengan kilat kecil di tengah. Bukan kubah Repulsor dan bukan bola api.
- **Model Mk3** (ide user): menara dengan 4 pilar induktor yang berputar mengelilingi bola ion yang bergetar. Glow model cyan seperti turret lain. Mk2 = Mk1 + bone `mk2_*`.
- **Suara baru:** isi daya dan tembakan Resonator, dengung jaring, ledakan resonansi, lompatan Mk2. Bahan dari `sfx/ion_generated.wav` dan katalog earshot, mengikuti `CLAUDE.md`.

## 5. Performa

- Web Zone diperiksa tiap 10 tick, satu query per jaring. Tanpa jaring, event damage langsung keluar.
- Uji beban: 10 Resonator melawan 300 zombie, target tambahan < 1 ms per tick; FPS dicatat.

## 6. Acceptance

1. Angka Mk1 tetap. Mk2: bolt 11, medan 7 dalam 4 blok, satu lompatan, tidak ada yang kena dua kali.
2. Resonator: 28 dan 16, paling banyak 8 musuh, tembus tembok untuk yang tersambung, tidak untuk target utama.
3. Pukulan pemain 10 ke satu musuh terikat memberi 4 ke yang lain, tidak berputar. Bom yang mengenai semuanya tidak menambah apa pun.
4. Yang mati meledak sendiri; sisanya meledak beruntun sesudah 4 detik. Boss tidak ter-stun.
5. Villager, peliharaan, dan pemain trusted tidak terikat, tidak terluka oleh Web Zone maupun ledakan, dan tidak menerima bagian damage.
6. Jeda kebal vanilla tidak menahan pukulan pemain ke musuh terikat. Tidak ada modifier kecepatan yang tertinggal sesudah jaring habis atau server ditutup.
7. Resep, riset, sync, `geo_check` 0, suite hijau, tampilan sama dengan Oculus + ImmediatelyFast.

## 7. Approaches

- **Entanglement + jaring resonansi** (dipilih user) vs sinar orbit vs pelumpuh ion.
- **Meledak satu per satu** (dipilih user) vs semua sekaligus: jaring sekaligus habis pada kematian pertama, jadi damage bersama tidak terpakai.
- **Bagian damage dihitung di akhir tick per sumber** vs langsung per hit: per hit membuat ledakan area berlipat dan bisa membunuh mob di tengah perhitungan damage mob lain.

## 8. Rilis

0.6.8 *(usulan)*. Ada paket baru, jadi server dan pemain update bersamaan.
