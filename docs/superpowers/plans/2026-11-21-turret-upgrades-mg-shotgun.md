# Upgrade turret Mk2/Mk3 (Machine Gun, Shotgun) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Machine Gun → Machine Gun Mk2 → Autocannon dan Shotgun → Shotgun Mk2 → Flak Cannon, dibuat dengan Augment Core di station, tampil di riset, Codex dan JEI.

**Architecture:** Setiap level item sendiri (`WeaponModuleItem` + JSON di `turret_weapons/`). Mk2 memakai tipe dan geo Mk1 (`mk1Model`), bone `mk2_*` hanya tampil di Mk2. Autocannon = tipe `autocannon` turunan `MachineGunWeapon`. Flak = tipe `flak_cannon`: satu `Bullets.Bullet` dengan sumbu (range = jarak ledak), lalu pecahan hitscan dalam kerucut saat kena/terblok/habis jarak (hook baru `Bullets.Hit.expired`), VFX lewat `TurretImpactEvent.FLAK_BURST`.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (generator di `tools/`).

**Spec:** `docs/superpowers/specs/2026-11-21-turret-upgrades-mg-shotgun-design.md`

## Global Constraints

- `mod_version` tetap `0.5.2` di `gradle.properties`; naik ke 0.6.0 hanya saat user memutuskan rilis. Changelog ditulis sebagai draf 0.6.0.
- Id item: `machine_gun_turret_mk2`, `shotgun_turret_mk2`, `autocannon_turret`, `flak_cannon_turret`, `augment_core_mk2`, `augment_core_mk3`, part `autocannon_barrels`, `autocannon_drum`, `flak_barrels`, `flak_magazine`. Id weapon (JSON): `machine_gun_mk2`, `shotgun_mk2`, `autocannon`, `flak_cannon`. Tipe baru: `bastion:autocannon`, `bastion:flak_cannon`.
- Nama en_us / id_id: "Machine Gun Turret Mk2" / "Turret Senapan Mesin Mk2", "Shotgun Turret Mk2" / "Turret Shotgun Mk2", "Autocannon Turret" / "Turret Autocannon", "Flak Cannon Turret" / "Turret Meriam Flak", "Augment Core Mk2" / "Augment Core Mk2", "Augment Core Mk3" / "Augment Core Mk3".
- `ammo_per_shot` ≤ 1 (config 0–1). Semua angka di JSON (bisa ditimpa `bastion-turrets.toml` dan datapack).
- Upgrade hanya lewat station (user): Mk2 = Module Workstation, Mk3 = Part Assembler. Tidak ada klik kanan ke turret.
- Turret Mk1 dan dunia lama tidak berubah: geo bone Mk1, tekstur region Mk1, angka Mk1, kunci tooltip Mk1.
- `python3 tools/geo_check.py` → `total: 0`. Missile Launcher geo **jangan** dibuat ulang dari `design_weapons.py` (hand-edited); setiap kali generator dijalankan, pulihkan file itu (`git checkout -- src/main/resources/assets/bastion/geo/missile_launcher_turret.geo.json`).
- PLAN §1 NO-VANILLA, §9 (client/server terpisah, dedicated server). GameTest: jangan `.set()` config; ambang, bukan hitungan pas; turret dilucuti (`disarm`) di akhir test.
- **Commit hanya kalau user minta.** Langkah "Checkpoint" = build/test lolos, catat di ledger, tidak commit.
- Ledger: `.superpowers/sdd/2026-11-21-turret-upgrades/progress.md` (buat di Task 1).

## Review Focus

1. **Mk1 di dunia lama** — Machine Gun/Shotgun Mk1 tetap `modelName()` dan kunci tooltip yang sama, bone `mk2_*` tersembunyi. Dipaku: `mk1KeepsItsModelAndTooltip` (Task 1), cek bone Mk1 sama dengan HEAD (Task 2).
2. **Bone `mk2_*` di GeoModel bersama** — Mk1 dan Mk2 dirender bergantian di frame yang sama; hidden harus di-set dua arah setiap frame. Dipaku: showcase Mk1 dan Mk2 berdampingan, dekat dan jauh (Task 2 dan 5).
3. **Flak tanpa target** — target mati saat peluru terbang, atau tembakan manual ke langit: peluru meledak di sumbunya tanpa error, tanpa korban. Dipaku: `flakBurstsWhenItsFuseRunsOut` (Task 4).
4. **Pecahan Flak dan pihak sendiri** — pemain, hewan peliharaan, mob di belakang titik ledak tidak kena; block tidak rusak. Dipaku: `flakSparesWhatIsNotATarget`, `flakOnlyBurstsForward` (Task 4).
5. **Dedicated server** — kode server baru tidak memuat class client (`FlakEffects`, `WeaponModel`). Dipaku: `./gradlew runServer --offline` sampai "Done" (Task 5).

---

### Task 1: Augment Core dan modul Mk2 (data, item, resep, riset)

**Files:**
- Modify: `src/main/java/dev/bastion/weapon/WeaponModuleItem.java` (konstruktor, `modelName`, `mk2`, `abilityKey`)
- Modify: `src/main/java/dev/bastion/client/screen/TurretScreen.java:456`, `src/main/java/dev/bastion/client/screen/CodexPage.java:211` (pakai `abilityKey()`)
- Modify: `src/main/java/dev/bastion/registry/BastionItems.java` (item baru, `upgrades`)
- Create: `src/main/resources/data/bastion/turret_weapons/machine_gun_mk2.json`, `shotgun_mk2.json`
- Modify: `src/main/java/dev/bastion/config/TurretStatsConfig.java` (`WEAPONS`, `NAMES`)
- Modify: `src/main/resources/data/bastion/turret_modifiers/choke_module.json` lalu `python3 tools/gen_modifier_tiers.py`
- Modify: `tools/gen_recipes.py` lalu `python3 tools/gen_recipes.py`
- Modify: `src/main/java/dev/bastion/research/ResearchTree.java`
- Modify: `tools/gen_textures.py` (sprite Augment Core), `tools/fit_item_display.py` (`MODELS`), lalu jalankan keduanya
- Create: `src/main/resources/assets/bastion/models/item/augment_core_mk2.json`, `augment_core_mk3.json` (pola `tier_upgrade_kit_t2.json`)
- Modify: `src/main/resources/assets/bastion/lang/en_us.json`, `id_id.json`
- Test: `src/main/java/dev/bastion/gametest/UpgradeTests.java` (baru), `ResearchTests.java`, `TurretSystemsTests.java`

**Interfaces:**
- Produces: `WeaponModuleItem(Item.Properties, ResourceLocation weaponId, BaseKind kind, @Nullable String mk1Model)`; `boolean mk2()` (true bila `mk1Model != null`); `String modelName()` (= `mk1Model` bila ada, selain itu path id item); `String abilityKey()` (= `"tooltip.bastion.weapon." + <path id item> + ".ability"`).
- Produces: `BastionItems.MACHINE_GUN_TURRET_MK2`, `SHOTGUN_TURRET_MK2`, `AUGMENT_CORE_MK2`, `AUGMENT_CORE_MK3` (`RegistryObject`); `static List<Item> BastionItems.upgrades(Item module)` (urutan Mk2, Mk3; kosong untuk turret lain). Task 3/4 menambah Mk3 ke daftar ini.
- Produces: node riset `augment_core_mk2` (Workshop, kolom 2 baris 1, induk `workstations`, R2) dan `augment_core_mk3` (kolom 2 baris 2, induk `augment_core_mk2`, R3).

- [ ] **Step 1: Tulis test gagal di `UpgradeTests` (template `arena`, pola helper `TurretCombatTests.gunTurret`)**

```java
@GameTest(template = ARENA) mk2ShootsHarder:
  // MG Mk2 dan MG Mk1 di dua base, masing-masing satu husk di depan, kinetic rounds;
  // rekam LivingHurtEvent: semua hit Mk2 == 3.5f, semua hit Mk1 == 2.5f (toleransi 1e-4); keduanya ≥ 3 hit.
@GameTest mk1KeepsItsModelAndTooltip:
  assert MACHINE_GUN_TURRET.get().modelName().equals("machine_gun_turret") && !MACHINE_GUN_TURRET.get().mk2();
  assert MACHINE_GUN_TURRET_MK2.get().modelName().equals("machine_gun_turret") && MACHINE_GUN_TURRET_MK2.get().mk2();
  assert MACHINE_GUN_TURRET.get().abilityKey().equals("tooltip.bastion.weapon.machine_gun_turret.ability");
  assert MACHINE_GUN_TURRET_MK2.get().abilityKey().equals("tooltip.bastion.weapon.machine_gun_turret_mk2.ability");
  assert SHOTGUN_TURRET_MK2.get().kind() == BaseKind.STANDARD;
@GameTest(timeoutTicks = 300) moduleWorkstationMakesMk2:
  // pola TurretWorkstationTests.assemblerBuildsTheGun: Module Workstation bertenaga, select "machine_gun_turret_mk2",
  // masukkan machine_gun_turret + augment_core_mk2 lewat belt → output machine_gun_turret_mk2.
@GameTest augmentCoresNeedResearch:
  assert ResearchTree.unlocking(AUGMENT_CORE_MK2.get()).stream().anyMatch(n -> n.id().equals("augment_core_mk2"));
  assert ResearchTree.unlocking(AUGMENT_CORE_MK3.get()).stream().anyMatch(n -> n.id().equals("augment_core_mk3"));
  assert ResearchTree.get("augment_core_mk3").parents().equals(List.of("augment_core_mk2"));
```

Di `ResearchTests.treeIsWhole`: `ResearchTree.ALL.size() == 66`. Di `TurretSystemsTests.moduleListsTurretsItWorksOn`: Coolant Loop `[machine_gun, machine_gun_mk2, plasma_repeater]`, Penetrator `[gun, machine_gun, machine_gun_mk2, shotgun, shotgun_mk2, sniper, railgun]`, Choke `[shotgun, shotgun_mk2]` (Task 3 menambah `autocannon` ke Coolant Loop dan Penetrator).

- [ ] **Step 2: Jalankan, pastikan gagal**

Run: `./gradlew runGameTestServer --offline`
Expected: FAIL kompilasi (`MACHINE_GUN_TURRET_MK2`, `abilityKey` belum ada).

- [ ] **Step 3: Implementasi**

- `WeaponModuleItem`: konstruktor dan method di Interfaces; konstruktor lama memanggil yang baru dengan `null`. `appendHoverText` memakai `abilityKey()`; `registerControllers` tetap `modelName()`.
- `BastionItems`: daftarkan `MACHINE_GUN_TURRET_MK2` tepat setelah `MACHINE_GUN_TURRET` (`Bastion.id("machine_gun_mk2")`, `STANDARD`, `"machine_gun_turret"`), `SHOTGUN_TURRET_MK2` tepat setelah `SHOTGUN_TURRET` (urutan field = urutan tab creative). `AUGMENT_CORE_MK2/3` setelah `TIER_UPGRADE_KIT_T3`: `hinted(new Item.Properties().stacksTo(16), "augment_core", 2|3)`.
- JSON Mk2: salin `machine_gun.json`/`shotgun.json`, ganti hanya `damage`: 3.5 / 7.
- `TurretStatsConfig.WEAPONS`: sisipkan `machine_gun_mk2` setelah `machine_gun`, `shotgun_mk2` setelah `shotgun`; `NAMES`: "Machine Gun Turret Mk2", "Shotgun Turret Mk2".
- `choke_module.json` `weapons`: tambah `"bastion:shotgun_mk2"`; jalankan `gen_modifier_tiers.py`.
- `gen_recipes.py`: `TOOLS` tambah `augment_core_mk2`: `{diamond 2, redstone 4, gold_ingot 2}`, 100 tick, 4000 FE; `augment_core_mk3`: `{netherite_scrap 1, diamond 2, amethyst_shard 2}`, 140 tick, 8000 FE (tab `repair_kit` seperti kit). Resep upgrade Mk2 di Module Workstation, tab `bastion:augment_core_mk2`: `{machine_gun_turret 1, augment_core_mk2 1}` → `machine_gun_turret_mk2`, sama untuk shotgun; 100 tick, 4000 FE.
- `ResearchTree`: dua node `workshop(...)` di atas; `augment_core_mk2` membuka `augment_core_mk2, machine_gun_turret_mk2, shotgun_turret_mk2`; `augment_core_mk3` membuka `augment_core_mk3` (Task 3/4 menambah Mk3 dan part).
- `gen_textures.py`: sprite 16x16 `item/augment_core_mk2.png` dan `_mk3.png` dengan gaya `tier_upgrade_kit_*` (inti bercahaya dalam rangka; Mk3 lebih rumit). `fit_item_display.py` `MODELS`: `"machine_gun_turret_mk2": "machine_gun_turret"`, `"shotgun_turret_mk2": "shotgun_turret"`.
- Lang: nama item (Global Constraints), `tooltip.bastion.augment_core` ("Upgrades a turret module to Mk%s at a station" / "Menaikkan modul turret ke Mk%s di station"), `tooltip.bastion.weapon.<id>.ability` untuk dua Mk2 (teks Mk1 + "Heavier rounds." / "Peluru lebih berat."), `gui.bastion.codex.upgrades` ("Upgrades" / "Upgrade").
- `BastionItems.upgrades`: MG → `[MG Mk2]`, Shotgun → `[Shotgun Mk2]`.

- [ ] **Step 4: Jalankan, pastikan lolos**

Run: `./gradlew build && ./gradlew runGameTestServer --offline`
Expected: build sukses; semua GameTest lolos (termasuk `TurretStatsConfigTests` config == file JSON).

- [ ] **Step 5: Checkpoint** — buat ledger, catat Task 1 selesai dan jumlah GameTest. Tidak commit.

---

### Task 2: Tampilan Mk2 (bone `mk2_*`)

**Files:**
- Modify: `tools/geo_check.py:304` (`HIDDEN_BY_CODE`)
- Modify: `tools/blockout/design_weapons.py` (`machine_gun`, `shotgun`)
- Modify: `tools/gen_textures.py` (`MODEL_MATERIALS`)
- Modify: `src/main/java/dev/bastion/client/render/WeaponModel.java` (`setCustomAnimations`)
- Regenerate: `geo/machine_gun_turret.geo.json`, `geo/shotgun_turret.geo.json`, `textures/item/machine_gun_turret*.png`, `shotgun_turret*.png`, `blockbench/machine_gun_turret.bbmodel`, `shotgun_turret.bbmodel`

**Interfaces:**
- Consumes: `WeaponModuleItem.mk2()` (Task 1).
- Produces: konvensi "bone bernama `mk2_*` hanya tampil di Mk2" (dipakai lagi oleh turret lain di 0.6.x).

- [ ] **Step 1: `HIDDEN_BY_CODE` mengenali `mk2_[a-z0-9_]+`** (sebelum regenerasi: supaya `mk2_*` tidak pernah dipakai sebagai penutup face Mk1 saat cull).

- [ ] **Step 2: Tambah bone di generator, di akhir fungsi (setelah bone lama, sebelum `k.write`)**, supaya region UV Mk1 tidak bergeser:
- Machine Gun: `mk2_armor` (anak `body`): pelat armor tebal 0.6 px di kedua sisi body di luar `sideplate`, dan pelat di atas `ammobox`; `mk2_stripe` (anak `body`): satu garis melingkar 0.5 px di belakang `collar`. Geser setiap permukaan ≥ 0.1 px dari face Mk1 yang sejajar.
- Shotgun: `mk2_armor` (anak `body`): perisai panas di atas `barrel_0` (anak `barrel_0`, beri nama `mk2_heatshield`) dan tempat peluru di sisi kanan body (`mk2_shells`); `mk2_stripe` seperti di atas.
- `gen_textures.py` `MODEL_MATERIALS`: `mk2_armor`/`mk2_heatshield`/`mk2_shells`: `"armor"`/`"hex"`/`"steel"`; `mk2_stripe`: `"status"`.

- [ ] **Step 3: Regenerasi**

Run: `python3 tools/blockout/design_weapons.py && git checkout -- src/main/resources/assets/bastion/geo/missile_launcher_turret.geo.json && python3 tools/gen_textures.py && python3 tools/sync_bbmodel.py && python3 tools/fit_item_display.py`

- [ ] **Step 4: Verifikasi Mk1 tidak berubah**

Run: skrip satu kali di scratchpad: untuk tiap geo MG/Shotgun, bandingkan setiap bone yang bukan `mk2_*` dengan versi `git show HEAD:<path>` (cubes, origin, size, uv); dan piksel tekstur di region UV milik bone lama harus sama.
Expected: identik. Bila tidak (fixer menggeser face Mk1 karena bertemu `mk2_*`), pindahkan kubus `mk2_*` menjauh, ulangi Step 3.

Run: `python3 tools/geo_check.py` → `total: 0`; `python3 tools/sync_bbmodel.py --check` → semua "in sync"; `git status --short src/main/resources/assets/bastion/geo` → hanya MG dan Shotgun berubah.

- [ ] **Step 5: `WeaponModel.setCustomAnimations`**: ambil item (`WeaponAnimatable.item()` atau `WeaponModuleItem`), lalu untuk setiap bone terdaftar yang namanya mulai `mk2_`: `setHidden(!item.mk2())`, setiap frame, dua arah.

- [ ] **Step 6: Lihat hasilnya**

Run: `python3 tools/geo_render.py machine_gun_turret <scratchpad>/mg_mk2.png` dan `shotgun_turret` (render menampilkan semua bone = tampilan Mk2).
Expected: pelat dan garis terlihat jelas, tidak menutupi laras atau lensa.

- [ ] **Step 7: Checkpoint** — `./gradlew build` lolos. Tidak commit.

---

### Task 3: Autocannon

**Files:**
- Create: `src/main/java/dev/bastion/weapon/types/AutocannonWeapon.java`
- Modify: `src/main/java/dev/bastion/weapon/types/MachineGunWeapon.java` (`protected int muzzles()`)
- Modify: `src/main/java/dev/bastion/registry/BastionWeaponTypes.java`, `BastionItems.java`, `BastionSounds.java`
- Create: `data/bastion/turret_weapons/autocannon.json`
- Modify: `TurretStatsConfig.java` (`WEAPONS`, `NAMES`), `tools/gen_recipes.py`, `ResearchTree.java`, `client/vfx/WeaponFx.java`, `client/ClientTurret.java:335`
- Modify: `tools/blockout/design_weapons.py` (fungsi `autocannon`), `tools/gen_textures.py`, `tools/fit_item_display.py`, `assets/bastion/parts.json`
- Create: `assets/bastion/animations/autocannon_turret.animation.json`, `models/item/autocannon_turret.json` + 2 part (via `fit_item_display.py`/pola part lain), `sounds.json` entri
- Test: `UpgradeTests.java`, `TurretSystemsTests.java`

**Interfaces:**
- Consumes: `BastionItems.upgrades` (tambah Autocannon ke daftar MG), node `augment_core_mk3` (Task 1).
- Produces: `BastionItems.AUTOCANNON_TURRET` (didaftarkan tepat setelah `MACHINE_GUN_TURRET_MK2`, `Bastion.id("autocannon")`, `BaseKind.LARGE`); `BastionWeaponTypes.AUTOCANNON` (`"autocannon"`, `AutocannonWeapon::new`); `class AutocannonWeapon extends MachineGunWeapon`.

- [ ] **Step 1: Test gagal di `UpgradeTests`** (template `range`, base besar via `LargeTurretBaseBlock.placeAt`)

```java
@GameTest autocannonNeedsTheLargeBase:
  // pola TurretLargeTests.moduleSizes: large base menerima AUTOCANNON_TURRET; base 1x1 menolaknya; MG Mk2 ditolak large base.
@GameTest(timeoutTicks = 400) autocannonHitsHard:
  // large base + Autocannon + kinetic rounds, husk 10 blok di depan dengan MAX_HEALTH base 1000 dan setHealth(1000):
  // setiap LivingHurtEvent dari turret == 18f; tembakan pertama tidak sebelum spin-up (≥ 3 tick setelah husk ada,
  // ambang, bukan angka pas); dalam 400 tick tembak terus turret pernah overheat (turret.heat() ≥ max_heat).
@GameTest(timeoutTicks = 400) assemblerMakesTheAutocannon:
  // Part Assembler bertenaga, select "autocannon_turret", belt: machine_gun_turret_mk2 + augment_core_mk3
  // + autocannon_barrels + autocannon_drum → output autocannon_turret.
```

`TurretSystemsTests`: Coolant Loop `[machine_gun, machine_gun_mk2, autocannon, plasma_repeater]`, Penetrator `[gun, machine_gun, machine_gun_mk2, autocannon, shotgun, shotgun_mk2, sniper, railgun]`.

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi.

- [ ] **Step 3: Data, tipe, item**

- `autocannon.json` (tipe `bastion:autocannon`, ammo `bastion:ammo/kinetic`, `energy_color` `#FFB347`): `range` 32, `fire_interval` 7, `damage` 18, `spread` 0.6, `ammo_per_shot` 1, `turn_speed` 8, `aim_tolerance` 3, `aim_lock_ticks` 2, `sweep_tolerance` 30, `min_pitch` -20, `max_pitch` 75, `heat_per_shot` 7, `heat_dissipation_per_second` 8, `max_heat` 100, `overheat_ticks` 80, `pivot_height`/`muzzle_length` diukur dari model (Step 4); `params`: `spin_up_ticks` 30, `spin_down_ticks` 40, `min_spin_to_fire` 0.3, `hot_spread` 2, `hot_spread_threshold` 0.7, `slowness_ticks` 20, `slowness_amplifier` 1, `bullet_speed` 6, `lead_accuracy` 0.9.
- `MachineGunWeapon`: ganti angka 4 di `onFire` (`(muzzle + 1) % 4`) dengan `protected int muzzles()` yang mengembalikan 4. `AutocannonWeapon extends MachineGunWeapon` hanya override `muzzles()` → 3 (model punya `muzzle_0..2`, tiga laras).
- Config: `WEAPONS` sisipkan `autocannon` setelah `machine_gun_mk2`; `NAMES` "Autocannon Turret".
- `BastionItems.upgrades(MG)` → `[MG Mk2, Autocannon]`. `PARTS` tambah `autocannon_barrels`, `autocannon_drum` setelah part shotgun.
- `ResearchTree` `augment_core_mk3` membuka juga `autocannon_turret, autocannon_barrels, autocannon_drum`.
- `gen_recipes.py`: dict baru `MK3 = {target: (mk2_item, {part: (ingredients, LARGE_PART)})}` dan loopnya di `main()`: untuk tiap part satu resep Part Workstation (tab = target), lalu satu resep Part Assembler (tab `missile_launcher_turret`, 300 tick, 15000 FE) dengan bahan `{mk2_item 1, augment_core_mk3 1, part 1 per part}`. Jangan masukkan ke `PARTS` (loop itu membuat resep assembler dari part saja). Entri Autocannon: `"autocannon_turret": ("machine_gun_turret_mk2", {"autocannon_barrels": ({iron_block 2, iron_ingot 4, copper_ingot 2}, LARGE_PART), "autocannon_drum": ({iron_block 1, redstone_block 1, hopper 1}, LARGE_PART)})`.
- Lang: nama item dan dua part, `tooltip.bastion.weapon.autocannon_turret.ability` ("Heavy rotary cannon: big rounds that punch through armour; spins up slowly." / padanan id_id).

- [ ] **Step 4: Model, animasi, tekstur**

- `design_weapons.py` fungsi `autocannon(path)` untuk Large Base (acuan ukuran: `railgun`, `plasma_cannon`; `Kit(256)` bila face tidak muat): turntable + pedestal + dua lengan (`yaw_pivot`, `axle`, `pitch_pivot`), `body` dengan pelat perisai depan, `body_frame`, drum amunisi besar di kiri dengan sabuk ke breech, `barrel_cluster` tiga laras tebal berputar (pivot di sumbu bore, nama ini dipakai `WeaponModel` untuk spin), `glow_barrels`, `glow_strips`, `vent_l/r`, `sensor` + `glow_lens`, `muzzle_0..2` di ujung tiga laras, `eject_0`. Panggil di daftar bawah file: `autocannon(f"{out}/autocannon_turret.geo.json")`.
- `pivot_height` = tinggi axle / 16, `muzzle_length` = jarak axle → muzzle / 16 (blok), isi ke JSON.
- `parts.json`: `autocannon_barrels` → `barrel_cluster, glow_barrels`; `autocannon_drum` → `body, body_frame, glow_strips, vent_l, vent_r` (model `autocannon_turret`, tekstur `item/autocannon_turret`).
- Animasi: salin `machine_gun_turret.animation.json` ke `autocannon_turret.animation.json`, ganti prefix klip ke `animation.autocannon_turret.`, perbesar recoil `fire` (body mundur ±1.5 px, kembali dalam 0.25 s), sesuaikan nama bone yang tidak ada.
- `gen_textures.py`: `MODEL_MATERIALS["autocannon_turret"]` dan entri `item/autocannon_turret.png`/`_e.png`. `fit_item_display.py` `MODELS`: `"autocannon_turret": "autocannon_turret"`, dua part ikut pola part lain.
- Run: `python3 tools/blockout/design_weapons.py && git checkout -- src/main/resources/assets/bastion/geo/missile_launcher_turret.geo.json && python3 tools/gen_textures.py && python3 tools/fit_item_display.py && python3 tools/geo_check.py` → `total: 0`.

- [ ] **Step 5: Klien (efek dan suara)**

- `BastionSounds`: `AUTOCANNON_FIRE` (`"autocannon.fire"`), `AUTOCANNON_FIRE_TAIL` (`"autocannon.fire_tail"`). `sounds.json` sementara: file MG fire/fire_tail dengan `"pitch": 0.6`, `"volume": 1.0`, `attenuation_distance` 48; subtitle `subtitles.bastion.autocannon.fire`. Tandai di `docs/SOUND_SHEET.md` sebagai sementara (take user menyusul).
- `WeaponFx.AUTOCANNON`: muzzle/impact preset MG dengan skala lebih besar bila preset mendukung (bila tidak: preset Gun impact), `tracerWidth` 0.1, `tracerSpeed` 10, `recoilKick` 40, `casing` true; daftarkan di `BY_TYPE` `Bastion.id("autocannon")`.
- `ClientTurret:335`: `machineGun` juga true untuk tipe `autocannon`; loop putaran dengan pitch 0.7 untuk Autocannon.

- [ ] **Step 6: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos.

- [ ] **Step 7: Checkpoint.** Tidak commit.

---

### Task 4: Flak Cannon

**Files:**
- Modify: `src/main/java/dev/bastion/weapon/Bullets.java` (`Hit.expired`, panggil di `step`)
- Create: `src/main/java/dev/bastion/weapon/types/FlakCannonWeapon.java`
- Modify: `src/main/java/dev/bastion/network/TurretImpactEvent.java` (`FLAK_BURST`), `src/main/java/dev/bastion/client/ClientPacketHandler.java` (`turretImpact`)
- Create: `src/main/java/dev/bastion/client/FlakEffects.java`
- Modify: `BastionWeaponTypes`, `BastionItems`, `BastionSounds`, `sounds.json`, `TurretStatsConfig` (`WEAPONS`, `NAMES`, `PARAMS`), `WeaponFx`, `ResearchTree`, `gen_recipes.py`, `design_weapons.py`, `gen_textures.py`, `fit_item_display.py`, `parts.json`, lang
- Create: `data/bastion/turret_weapons/flak_cannon.json`, `animations/flak_cannon_turret.animation.json`
- Test: `UpgradeTests.java`, `TurretEnergyTests.java`-pola untuk `Bullets.create`

**Interfaces:**
- Produces: `Bullets.Hit.expired(Bullet bullet, Vec3 at)` (default kosong; dipanggil sekali saat peluru habis jarak, `at` = ujung langkah terakhir).
- Produces: `record FlakCannonWeapon.Burst(int pellets, float cone, double reach, float damage)`; `static int FlakCannonWeapon.burst(ServerLevel level, Vec3 at, Vec3 direction, Burst burst, Predicate<Entity> canHit, DamageSource source, @Nullable ResourceLocation weapon, RandomSource random)` → jumlah mob yang kena (publik untuk test); `static Bullets.Hit FlakCannonWeapon.shell(ServerLevel level, Burst burst, Predicate<Entity> canHit, DamageSource source, RandomSource random)` (meledak di `hit`, `blocked` dan `expired`).
- Produces: `BastionItems.FLAK_CANNON_TURRET` (setelah `SHOTGUN_TURRET_MK2`, `Bastion.id("flak_cannon")`, `LARGE`); `BastionWeaponTypes.FLAK_CANNON`; `TurretImpactEvent.FLAK_BURST` (pos = titik ledak, `normal` = arah terbang, `scale` = `reach`).

- [ ] **Step 1: Test gagal di `UpgradeTests`** (template `range`)

```java
@GameTest flakBurstsWhenItsFuseRunsOut:
  // Bullets.launch(Bullets.create(level, [start], [dir], 3, 6, 0, e -> true, hit)) dengan hit = Hit yang mencatat expired();
  // tidak ada mob/blok di jalur: setelah ≤ 4 tick expired dipanggil tepat sekali, titiknya ±0.01 dari start + dir*6.
@GameTest flakFragmentsHitAhead:
  // husk di at + dir*3; FlakCannonWeapon.burst(level, at, dir, new Burst(8, 25, 5, 6), canHit=e->e instanceof Monster, ...)
  // → husk menerima ≥ 1 LivingHurtEvent bernilai 6f, burst mengembalikan ≥ 1.
@GameTest flakOnlyBurstsForward:
  // burst(..., canHit = e -> e instanceof LivingEntity) dengan husk di at - dir*2 (di belakang titik ledak):
  // husk tidak menerima LivingHurtEvent; burst mengembalikan 0.
@GameTest(timeoutTicks = 400) flakSparesWhatIsNotATarget:
  // large base + Flak + scatter shells (filter default), husk 14 blok di depan, villager dan serigala jinak (owner =
  // pemain mock) 1.5 blok di samping husk: husk kena; villager dan serigala tidak menerima LivingHurtEvent.
@GameTest(timeoutTicks = 400) flakCannonShootsDownAMob:
  // large base + Flak + scatter shells, husk 14 blok di depan: husk kena (LivingHurtEvent dari turret) dalam waktu test.
@GameTest(timeoutTicks = 400) assemblerMakesTheFlakCannon:
  // shotgun_turret_mk2 + augment_core_mk3 + flak_barrels + flak_magazine → flak_cannon_turret.
@GameTest flakCannonNeedsTheLargeBase: // seperti autocannonNeedsTheLargeBase.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.

- [ ] **Step 3: `Bullets.Hit.expired`** — di `step`, sebelum `end(bullet, null)` pada cabang habis jarak: `bullet.onHit.expired(bullet, to)`.

- [ ] **Step 4: `FlakCannonWeapon`**

- `fireProfile()` = `PROJECTILE`; `aimPoint` = `LeadSolver.lead(..., param("shell_speed"))`.
- `onFire`: jarak sumbu = `muzzle → manualPoint` (Overwatch) atau `muzzle → target.getBoundingBox().getCenter()`, dikurangi `burst_distance`, dijepit ke `[1, stats.range()]`. Buat satu peluru dengan `Bullets.create(level, [muzzle], [direction], shell_speed, fuse, 0, Bullets.validTargets(context, this), shell(...))`, set `weapon` = `stats.data().type()`, kirim `ShotReport.send(context, this, 0, shell_speed, [new TurretFireEvent.Shot(muzzle + direction*fuse, direction.reverse(), TurretFireEvent.MISS, id)])`, lalu `Bullets.launch`.
- `burst`: `pellets` arah = `Hitscan.spread(direction, cone / 2, random)`; tiap arah `Hitscan.trace(level, at, dir, reach, canHit, 0)`; setiap entity: `Hitscan.damage(hit.getEntity(), source, burst.damage(), hit.getLocation(), dir, weapon, Hitscan.part(hit))`. `onFire` membuat `Burst` dengan `damage = stats.damage()` (sudah termasuk modul Damage) dan `pellets`, `burst_cone`, `burst_reach` dari params. Kirim `TurretImpactEvent(at, FLAK_BURST, (float) reach, direction, 0)` ke sekitar. Tanpa knockback, tanpa block rusak.
- `flak_cannon.json` (tipe `bastion:flak_cannon`, ammo `bastion:ammo/scatter`, `energy_color` `#FF4FD8`, `bullet_color` `#FFB347`): `range` 28, `fire_interval` 30, `damage` 6, `spread` 0.5, `ammo_per_shot` 1, `turn_speed` 9, `aim_tolerance` 3, `aim_lock_ticks` 2, `min_pitch` -10, `max_pitch` 90, `pivot_height`/`muzzle_length` dari model; `params`: `shell_speed` 3, `burst_distance` 1.5, `pellets` 8, `burst_cone` 25, `burst_reach` 5, `lead_accuracy` 0.9.
- `TurretStatsConfig.PARAMS`: `shell_speed` ("Flak shell speed in blocks per tick.", 0.01, 100), `burst_distance` ("How far before its target a flak shell bursts, in blocks.", 0, 16), `burst_cone` ("Full width of the flak fragment cone, in degrees.", 0, 180), `burst_reach` ("How far flak fragments fly from the burst, in blocks.", 0, 32). `WEAPONS` sisipkan `flak_cannon` setelah `shotgun_mk2`; `NAMES` "Flak Cannon Turret".
- Item, `upgrades(Shotgun)` → `[Shotgun Mk2, Flak]`, `PARTS` `flak_barrels`, `flak_magazine`, node `augment_core_mk3` membuka juga `flak_cannon_turret, flak_barrels, flak_magazine`.
- `gen_recipes.py` `MK3` (Task 3): `"flak_cannon_turret": ("shotgun_turret_mk2", {"flak_barrels": ({iron_block 2, iron_ingot 4, gunpowder 2}, LARGE_PART), "flak_magazine": ({iron_block 1, redstone_block 1, dispenser 1}, LARGE_PART)})`.
- Lang: nama item dan part, ability ("Air-burst shells: each bursts just short of its target into a cone of fragments." / padanan id_id), subtitle suara.

- [ ] **Step 5: Model, animasi, tekstur** — fungsi `flak_cannon(path)` di `design_weapons.py`: dua laras panjang dengan peredam kilat (`barrel_0`, `barrel_1`, masing-masing `muzzle_0`, `muzzle_1`), cradle tinggi, magazen di atas (`magazine`), `body`, `body_frame`, `glow_strips`, `sensor`/`glow_lens`, `eject_0`. `parts.json`: `flak_barrels` → laras + peredam; `flak_magazine` → `body, body_frame, magazine, glow_strips`. Animasi: klip `deploy`, `idle`, `held_idle`, `fire` (dua laras recoil bergantian per tembakan bisa memakai satu klip dengan keduanya), `no_ammo`; prefix `animation.flak_cannon_turret.`. Tekstur dan `fit_item_display.py` seperti Task 3. Run generator + `git checkout` Missile Launcher + `geo_check` → `total: 0`.

- [ ] **Step 6: Klien**

- `FlakEffects.burst(ClientLevel level, TurretImpactEvent event)`: kilat oranye singkat, bola asap gelap yang memudar, dan garis pecahan pendek dalam kerucut `normal` sejauh `scale`, memakai preset/partikel `bastion` yang ada (tidak ada vanilla); dipanggil dari `ClientPacketHandler.turretImpact` untuk `FLAK_BURST`.
- Suara: `FLAK_FIRE` (`"flak.fire"`, sementara file shotgun fire pitch 0.7), `FLAK_BURST` (`"flak.burst"`, sementara file `rocket/explode_*` pitch 1.3 volume 0.6); burst dimainkan oleh `FlakEffects`. `WeaponFx.FLAK_CANNON`: muzzle preset Shotgun, impact kosong (pecahan punya VFX sendiri), `tracerWidth` 0.12, `tracerSpeed` 3, `recoilKick` 60, `casing` true, `pump` false; `BY_TYPE` `Bastion.id("flak_cannon")`.

- [ ] **Step 7: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos.

- [ ] **Step 8: Checkpoint.** Tidak commit.

---

### Task 5: Codex Upgrades, showcase, dokumen, verifikasi akhir

**Files:**
- Modify: `src/main/java/dev/bastion/client/screen/CodexPage.java:135` (baris Upgrades)
- Create: `src/dev/java/dev/bastion/dev/UpgradesShowcase.java`; Modify: `src/dev/java/dev/bastion/dev/Showcase.java:76` (kecualikan `"upgrades"`)
- Modify: `docs/TESTING.md`, `docs/HANDOFF.md`, `docs/release/UPLOAD.md` (draf 0.6.0), `docs/SOUND_SHEET.md`, `docs/PLAN.md:236` (catatan: weapon module kini bisa Mk2/Mk3)

**Interfaces:**
- Consumes: `BastionItems.upgrades(Item)` (Task 1, 3, 4).

- [ ] **Step 1: Codex** — setelah baris "Unlocks": bila `node.icon()` punya `upgrades` tidak kosong, `icons(g, font, Component.translatable("gui.bastion.codex.upgrades"), upgrades, ...)`. Hover = tooltip item (damage, fire rate, range dari `WeaponModuleItem.appendHoverText`).

- [ ] **Step 2: Showcase `-Pshowcase=upgrades`** (pola `ModelsShowcase`): enam slot — MG, MG Mk2, Autocannon, Shotgun, Shotgun Mk2, Flak — dalam satu baris, T3, foto dekat dan jauh (`run/screenshots/showcase_upgrades_{near,far}_NN.png`), lalu fase tembak: setiap turret dinyalakan dengan amunisi dan dua husk 10–16 blok di depannya, foto saat menembak (`showcase_upgrades_fire_NN.png`).

- [ ] **Step 3: Jalankan showcase** (cek layar tidak terkunci dulu; bila terkunci, lewati dan catat untuk nanti)

Run: `./gradlew devClasses runClient --offline -Pshowcase=upgrades -PshowcaseWorld=showcase_fx`
Expected: Mk2 tampak beda dari Mk1 (pelat, garis), Mk1 tanpa bone `mk2_*`, Autocannon dan Flak gagah di Large Base, ledakan udara Flak terlihat, tidak ada yang berkedip.

- [ ] **Step 4: Dedicated server** — `./gradlew runServer --offline` sampai log "Done", lalu stop.

- [ ] **Step 5: Dokumen**
- `TESTING.md` bagian "Upgrade turret Mk2/Mk3 (0.6.0)": resep Mk2 di Module Workstation, Mk3 di Part Assembler, Mk3 menolak base 1x1, damage Mk2 di tooltip, Autocannon spin-up dan overheat, Flak meledak di udara dekat mob (juga phantom), tidak melukai pemain/peliharaan, Overwatch manual untuk keduanya, Choke di Shotgun Mk2, Codex baris Upgrades, JEI halaman weapon, dunia lama: MG Mk1 tetap.
- `HANDOFF.md` §0 NOW (2026-11-xx): ringkasan, file utama, suara sementara, cara menambah turret lain (`mk1Model`, `mk2_*`, `upgrades`, node Augment Core).
- `UPLOAD.md`: draf changelog 0.6.0 (Machine Gun Mk2, Autocannon, Shotgun Mk2, Flak Cannon, Augment Core).
- `SOUND_SHEET.md`: daftar suara Autocannon dan Flak yang menunggu take user.

- [ ] **Step 6: Verifikasi akhir**

Run: `./gradlew build && ./gradlew runGameTestServer --offline && python3 tools/geo_check.py && python3 tools/sync_bbmodel.py --check`
Expected: build sukses, semua GameTest lolos (jumlah lama + baru), `total: 0`, semua "in sync".

- [ ] **Step 7: Checkpoint akhir** — ledger lengkap; tulis checklist tes manual untuk user (CLAUDE.md). Commit menunggu user.
