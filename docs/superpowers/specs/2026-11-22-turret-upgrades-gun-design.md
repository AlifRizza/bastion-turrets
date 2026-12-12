# Upgrade turret Mk2/Mk3: jalur Gun Turret

Status: **disetujui user 2026-11-28 20:51** ("lanjut implementasi upgrade gun turret", termasuk angka usulan); dibangun 2026-11-28, plan `docs/superpowers/plans/2026-11-28-turret-upgrades-gun.md`. Batch ketiga sistem upgrade; sistemnya (Augment Core, Mk2 = geo
bersama dengan bone `mk2_*`, Mk3 dirakit di Part Assembler, riset lewat node Augment Core, baris Upgrades di Codex) sudah
ada sejak batch pertama (`2026-11-21-turret-upgrades-mg-shotgun-design.md`). Spec ini hanya menulis yang beda.

## 1. Intent

Gun Turret dapat Mk2 dan Mk3 (user 19:17-19:19). Mk2: damage lebih besar. Mk3: kemampuan baru semacam **execute**: target
yang darahnya di bawah 30% kena damage ×3. Peran barunya: penghabis, yang menyelesaikan mob yang sudah luka (oleh dirinya
sendiri atau turret lain), termasuk boss di fase akhir.

```
Gun Turret ─(+Augment Core Mk2)→ Gun Turret Mk2 ─(+Augment Core Mk3 + 2 part)→ Executioner (sementara)   [Large Base 2x2]
```

## 2. Goals

1. Dua weapon module baru: `gun_turret_mk2` (`BaseKind.STANDARD`) dan `executioner_turret` (`BaseKind.LARGE`, floor only).
   Nama Mk3 sementara; semua nama turret akan di-overhaul (`docs/TURRET_ROSTER.md`), ID item tetap.
2. Jalan seperti turret lain: Overwatch, Control Hub, Feed Hub, modul, filter target, otomasi station, JEI, Codex, riset,
   config stat, part entity, Target Dummy.

## 3. Non-goals

- Mk2/Mk3 turret lain. Prioritas target baru (mis. memilih mob yang paling luka): tidak; Mk3 memilih target seperti Gun.

## 4. Anti-goals

- Execute yang melukai selain target sah, atau memakai efek vanilla: tidak boleh (NO-VANILLA, PLAN §1).
- Mk2 yang tampak sama persis dengan Mk1: tidak boleh (bone `mk2_*`).

## 5. Constraints

PLAN §1 dan §9: kode client hanya di package client, semua angka di JSON dan config stat, budget performa. Model lewat
generator blockout satu per satu (`gen_some.py`). Suara lewat alur Hybrid SFX di CLAUDE.md. Commit hanya bila user minta.

## 6. Approaches

Satu cara yang masuk akal: pola batch sebelumnya (Mk2 = JSON baru bertipe sama `bastion:gun`; Mk3 = tipe baru
`bastion:executioner` turunan `GunWeapon` yang menambah pengali execute). Alternatif "execute = langsung membunuh di bawah
ambang" ditolak user (19:19: "ga exactly execute", ×3 saja).

## 7. Desain

### 7.1 Gun Turret Mk2

- `gun_mk2.json`, tipe `bastion:gun`, geo bersama Mk1 + bone `mk2_*`.
- Dari user: damage naik. *(usulan, sepola Mk2 lain)* damage 7 → **10**; Precision Lock, headshot, range 32, laju 0,6 dtk tetap.

### 7.2 Executioner (Mk3 Gun Turret)

- Large Turret Base, floor only, ammo kinetic seperti Gun.
- Semua kemampuan Gun tetap (peluru akurat dengan lead, bidik kepala dulu, Precision Lock ×1,5, headshot ×1,5).
- **Execute** (user 19:19): bila darah target **di bawah 30%** dari darah maksimalnya saat peluru mengenainya, damage
  peluru itu **×3**, headshot maupun bukan. **Ditumpuk** dengan Precision Lock dan headshot (user 19:20): 14 → 42; dengan
  lock 63; lock + headshot 94,5. **Berlaku juga untuk boss** (user 19:20). Per target yang dikenai (peluru tembus menilai
  tiap target sendiri; bonus lock tetap hanya untuk target pertama). Multipart: darah induknya.
- *(usulan angka)* damage **14**, range **40**, `fire_interval` 12, `bullet_speed` 6 → **8**; param baru
  `execute_threshold` 0.3 dan `execute_multiplier` 3 (JSON dan config).
- Tampilan dan suara: hit execute punya efek benturan sendiri (merah, lebih besar) dan bunyi lebih berat, supaya jelas
  kapan ×3 aktif; tembakan Mk3 lebih berat dari Gun (hybrid dari take Gun).
- Teks ability menyebut ambang dan pengali dari datanya (`WeaponType.abilityArgs`).

### 7.3 Resep, part, riset, Codex

| Station | Bahan | Hasil |
|---|---|---|
| Module Workstation | `gun_turret` + `augment_core_mk2` | `gun_turret_mk2` |
| Part Workstation | bahan mentah | *(usulan)* `executioner_barrel`, `executioner_scope` |
| Part Assembler | `gun_turret_mk2` + `augment_core_mk3` + 2 part | `executioner_turret` |

- Riset: node `augment_core_mk2` dan `augment_core_mk3` yang sudah ada membuka item dan part baru (`treeIsWhole`).
- Codex: halaman Gun Turret dapat baris Upgrades. JEI, config stat (`WEAPONS`/`NAMES`), en_us + id_id, tab creative,
  showcase `-Pshowcase=upgrades` (+2 slot), `docs/TURRET_ROSTER.md`.

### 7.4 Rilis

Masuk **0.6.0** bersama batch 1 dan 2 (belum dirilis). Changelog, teks store, TESTING, HANDOFF diperbarui.

## 8. Acceptance (GameTest)

1. Gun Mk2: 10 per hit tanpa lock.
2. Executioner: husk dengan darah di atas 30% kena 14; di bawah 30% kena 42; tembakan Precision Lock pada husk di bawah
   30% kena 63; ambang dan pengali dibaca dari data.
3. Execute juga untuk boss (mis. Wither di bawah 30%), dan tidak pernah untuk target yang bukan target sah.
4. Resep station membuat keduanya; riset membuka semuanya; `treeIsWhole` lolos; `geo_check` total 0.

## 9. Diserahkan ke builder

Bentuk model dan tekstur, nama bone, VFX dan potongan suara execute, letak cek execute (di `onFire` atau tipe sendiri),
susunan test.
