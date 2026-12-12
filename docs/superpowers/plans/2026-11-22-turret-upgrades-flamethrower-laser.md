# Upgrade turret Mk2/Mk3 (Flamethrower, Laser Rifle) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Flamethrower → Flamethrower Mk2 → Blue Inferno dan Laser Rifle → Laser Rifle Mk2 → Laser Scythe, dengan sistem upgrade yang sudah ada (Augment Core, station, riset, Codex, JEI).

**Architecture:** Mk2 = JSON baru dengan tipe dan geo Mk1 (`mk1Model`, bone `mk2_*`). Blue Inferno = tipe `blue_inferno` turunan `FlamethrowerWeapon`; burn membawa warna (`TurretBurn` + `BurnSync`). Laser Scythe = tipe `laser_scythe` turunan `LaserRifleWeapon`: `onFire` memulai sapuan, `tick()` menjalankannya 20 tick sambil memegang yaw turret (hook baru `WeaponType.busy`), satu sinar per tick.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (`tools/`), earshot (suara).

**Spec:** `docs/superpowers/specs/2026-11-22-turret-upgrades-flamethrower-laser-design.md` (sistem dasarnya: `2026-11-21-turret-upgrades-mg-shotgun-design.md`, pola plan: `docs/superpowers/plans/2026-11-21-turret-upgrades-mg-shotgun.md`).

## Global Constraints

- Masuk 0.6.0 (user 00:42); `mod_version` tetap `0.5.2` sampai user memutuskan rilis. `PROTOCOL` tetap `"15"` (belum dirilis).
- Id item: `flamethrower_turret_mk2`, `laser_rifle_turret_mk2`, `blue_inferno_turret`, `laser_scythe_turret`; part `blue_inferno_tanks`, `blue_inferno_nozzle`, `laser_scythe_emitter`, `laser_scythe_gimbal`. Id weapon (JSON): `flamethrower_mk2`, `laser_rifle_mk2`, `blue_inferno`, `laser_scythe`. Tipe baru: `bastion:blue_inferno`, `bastion:laser_scythe`.
- Nama en_us / id_id (sementara, user 00:47): "Flamethrower Turret Mk2" / "Turret Pelontar Api Mk2", "Laser Rifle Turret Mk2" / "Turret Senapan Laser Mk2", "Blue Inferno" / "Blue Inferno", "Laser Scythe" / "Laser Scythe" (samakan gaya id_id dengan nama Mk1 di `id_id.json`).
- Angka (user 00:47, semua di JSON): Flamethrower Mk2 range 11, `cone_angle` 22, sisanya = Mk1. Blue Inferno range 14, `cone_angle` 28, damage 2.0, `burn_damage` 5, `burn_ticks` 80, `ammo_per_shot` 0.035, `energy_color` `#4FA8FF`. Laser Mk2 damage 39, sisanya = Mk1. Laser Scythe range 40, damage 45, `fire_interval` 60, `charge_ticks` 40, `sweep_ticks` 20, `sweep_arc` 80, `ammo_per_shot` 1.
- Turret Mk1 tidak berubah: JSON, bone dan region UV geo Mk1, warna burn oranye (`#FF7A1E`), petak api Mortar oranye.
- Api dan sinar hanya melukai target sah (`TargetSelector.isCandidate`); tidak ada api vanilla, tidak ada blok rusak; sinar berhenti di blok pertama.
- `python3 tools/geo_check.py` → `total: 0`. Model dibuat satu per satu: `cd tools/blockout && python3 gen_some.py <fn>:<geo>` (jangan seluruh `design_weapons.py`).
- PLAN §1 NO-VANILLA, §9 (client/server terpisah, budget: dynamic light ≤ 24). GameTest: jangan `.set()` config; ambang, bukan hitungan pas; `disarm` di akhir.
- **Commit hanya kalau user minta.** "Checkpoint" = build/test lolos + baris ledger, tanpa commit.

## Review Focus

1. **Sapuan terputus** — target mati, turret dimatikan, atau amunisi habis di tengah sapuan: sapuan selesai atau berhenti bersih, yaw tidak macet, tidak ada error. Dipaku: `scytheFinishesItsSweepWithoutTarget`, `switchingOffEndsTheSweep` (Task 4).
2. **Laser Scythe di Overwatch** — bidikan pengendali tidak menyentak laras di tengah sapuan; sapuan berpusat di bidikan saat charge penuh. Dipaku: checklist manual TESTING (Task 5); jalur kode `tickManual` dicek reviewer.
3. **Api biasa dan biru di mob yang sama** — burn oranye yang lebih lemah tidak menurunkan damage atau membuat mob biru jadi oranye, dan tidak mengirim paket tiap pulse. Dipaku: `strongestBurnKeepsItsColour` (Task 2).
4. **Mk1 tetap** — Flamethrower/Laser Mk1 sama persis (bone, UV, angka, warna burn). Dipaku: cek bone vs `HEAD` (Task 1), `mk1FlameStillBurnsOrange` (Task 2).
5. **Dedicated server** — tidak ada class client yang termuat di server. Dipaku: `./gradlew runServer --offline` sampai "Done" (Task 5).

---

### Task 1: Flamethrower Mk2 dan Laser Rifle Mk2 (data, item, resep, riset, tampilan)

**Files:**
- Create: `src/main/resources/data/bastion/turret_weapons/flamethrower_mk2.json`, `laser_rifle_mk2.json`
- Modify: `registry/BastionItems.java` (item, `upgrades`), `config/TurretStatsConfig.java` (`WEAPONS`, `NAMES`), `research/ResearchTree.java` (node `augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang en_us/id_id
- Modify: `tools/blockout/design_weapons.py` (`flamethrower`, `laser_rifle`: bone `mk2_*`), `tools/gen_textures.py` (`MODEL_MATERIALS`), `tools/fit_item_display.py` (`MODELS`)
- Modify: `client/vfx/VfxParams.java` (`width`), `client/vfx/VfxPresets.java` (`FLAME_STREAM`), `client/FlameEffects.java` (`pulse`), `client/render/FlameJetRenderer.java`, `client/TurretFireEffects.java:122`
- Create test: `src/main/java/dev/bastion/gametest/FlameLaserUpgradeTests.java` (template `arena`/`range` seperti `UpgradeTests`)

**Interfaces:**
- Consumes: `WeaponModuleItem(Item.Properties, ResourceLocation, BaseKind, @Nullable String mk1Model)`, `BastionItems.upgrades(Item)`, `MK2` di `gen_recipes.py` (batch pertama).
- Produces: `BastionItems.FLAMETHROWER_TURRET_MK2`, `LASER_RIFLE_TURRET_MK2` (didaftarkan tepat setelah Mk1-nya); `VfxParams width(float)` (default 1) dan `float width()`; `FlameEffects.pulse(ClientLevel, TurretFireEvent, ClientTurret, Vec3 nozzle, Vec3 direction, float range, float cone, int color)`.

- [ ] **Step 1: Test gagal**

```java
@GameTest(template = RANGE, timeoutTicks = 120) flameMk2ReachesFarther:
  // Flamethrower Mk2 di base 1x1 + fuel, husk diam 10 blok lurus di depan: husk menerima LivingHurtEvent turret_flame
  // bernilai 1.2f (toleransi 1e-4). Varian Mk1 di test terpisah flameMk1StopsAt8: husk 10 blok tidak pernah kena.
@GameTest(template = RANGE, timeoutTicks = 120) flameMk2ConeIsWider:
  // husk 6 blok di depan, 20° di samping sumbu laras (turret dipaksa menghadap lurus: husk lain di sumbu sebagai target
  // pertama): Mk2 mengenai husk samping; Mk1 (test flameMk1ConeIsNarrower) tidak.
@GameTest(template = RANGE, timeoutTicks = 200) laserMk2HitsHarder:
  // Laser Mk2 + laser cell, dua husk sebaris di 10 dan 14 blok: keduanya menerima satu hit 39f.
@GameTest(timeoutTicks = 300) moduleWorkstationMakesFlameAndLaserMk2:
  // pola moduleWorkstationMakesMk2: flamethrower_turret + augment_core_mk2 → flamethrower_turret_mk2; sama untuk laser.
@GameTest mk2ModulesNeedTheCoreResearch:
  // ResearchTree.unlocking(FLAMETHROWER_TURRET_MK2/LASER_RIFLE_TURRET_MK2) memuat node "augment_core_mk2".
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi (`FLAMETHROWER_TURRET_MK2` belum ada).

- [ ] **Step 3: Data dan item** — JSON Mk2: salin Mk1, ubah hanya angka di Global Constraints. Item: `Bastion.id("flamethrower_mk2")`, `STANDARD`, `"flamethrower_turret"`; laser: `"laser_rifle_mk2"`, `"laser_rifle_turret"`. `upgrades(Flamethrower) = [Mk2]`, `upgrades(Laser) = [Mk2]` (Task 3/4 menambah Mk3). Config `WEAPONS` sesudah Mk1-nya, `NAMES`. `gen_recipes.py` `MK2` + dua entri; jalankan. Node `augment_core_mk2` membuka keduanya. Lang: nama, `tooltip.bastion.weapon.<id>.ability` (teks Mk1 + "Longer, wider flames." / "Api lebih jauh dan lebar."; laser + "Stronger beam." / "Sinar lebih kuat.").

- [ ] **Step 4: Semburan ikut cone** — `FLAME_STREAM` mengalikan sudut sebar ketiga lapisnya (16, 6, 18) dengan `params.width()`. `FlameEffects.pulse` meneruskan `width(cone / 16f)`; `TurretFireEffects` mengirim `data.param("cone_angle")`. `FlameJetRenderer.Jet` membawa `width = cone_angle / 16` yang mengalikan `w0`/`w1` tiap lapis.

- [ ] **Step 5: Tampilan Mk2** — di akhir fungsi generator (setelah bone lama, sebelum `k.write`): Flamethrower `mk2_armor` (tabung bahan bakar kedua di sisi lain + pelindung panas di atas nozzle) dan `mk2_stripe`; Laser `mk2_armor` (sirip pendingin di kedua sisi body + pelat di atas lensa) dan `mk2_stripe`. Setiap permukaan ≥ 0.1 px dari face Mk1 yang sejajar. `MODEL_MATERIALS`: `"armor"`/`"hex"`/`"steel"`, stripe `"status"`. Run: `cd tools/blockout && python3 gen_some.py flamethrower:flamethrower_turret laser_rifle:laser_rifle_turret && cd ../.. && python3 tools/gen_textures.py && python3 tools/sync_bbmodel.py && python3 tools/fit_item_display.py`, lalu kembalikan item model lain yang hanya bergeser ≤ 0.06 (drift lama; bukan anti_air / Mk2 baru).

- [ ] **Step 6: Mk1 tidak berubah** — skrip scratchpad: tiap bone non-`mk2_*` di dua geo sama dengan `git show HEAD:<path>` (cubes, origin, size, uv) dan piksel region UV lama sama. `python3 tools/geo_check.py` → `total: 0`; `python3 tools/sync_bbmodel.py --check` → in sync; `python3 tools/geo_render.py flamethrower_turret <scratch>/ft.png` dan `laser_rifle_turret` → bone Mk2 terlihat, tidak menutupi nozzle/lensa.

- [ ] **Step 7: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos.

- [ ] **Step 8: Checkpoint** — buat ledger lewat `sdd-workspace`, catat Task 1. Tidak commit.

---

### Task 2: Burn berwarna

**Files:**
- Modify: `turret/TurretBurn.java`, `network/BurnSync.java`, `client/ClientPacketHandler.java` (`burn`), `client/BurnEffects.java`, `client/vfx/VfxPresets.java` (`BURNING`), `weapon/types/FlamethrowerWeapon.java:56`, `weapon/FirePatches.java:97`
- Test: `FlameLaserUpgradeTests.java`

**Interfaces:**
- Produces: `TurretBurn.FIRE = 0xFF7A1E`; `TurretBurn.ignite(LivingEntity, int ticks, float damagePerSecond, int color)` (overload 3-argumen lama = `FIRE`); `static int TurretBurn.color(LivingEntity)` (−1 bila tidak terbakar); `record BurnSync(int entityId, int ticks, int color)`; `BurnEffects.set(int entityId, int ticks, int color)`.

- [ ] **Step 1: Test gagal**

```java
@GameTest strongestBurnKeepsItsColour:
  // husk; ignite(h, 80, 3, FIRE); ignite(h, 80, 5, 0x4FA8FF) → color(h) == 0x4FA8FF;
  // ignite(h, 80, 3, FIRE) → color(h) masih 0x4FA8FF; setelah 25 tick husk menerima turret_burn bernilai 5f.
@GameTest(template = RANGE, timeoutTicks = 120) mk1FlameStillBurnsOrange:
  // Flamethrower Mk1 + fuel membakar husk → TurretBurn.color(husk) == TurretBurn.FIRE.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.

- [ ] **Step 3: Implementasi** — `Burn` menyimpan `color`. Aturan `ignite`: ticks = max, dps = max; `color` diganti hanya bila dps baru > dps lama (dps sama: warna lama tetap). Sync bila burn bertambah lebih dari `RESYNC_MARGIN` (aturan sekarang) **atau** warnanya berganti; tidak tiap pulse. `BurnSync` menulis `color` (`writeInt`). `FlamethrowerWeapon` memanggil `ignite(target, burnTicks, burnDamage, stats.data().shotColor() & 0xFFFFFF)`; `FirePatches` memakai `FIRE`. `BurnEffects` menyimpan warna per entity; `BURNING` memakai `params.color()` untuk lapis pertama dan, untuk lapis kedua, `0xFFFFB050` bila warnanya `FIRE`, selain itu warna itu dicampur 50% putih.

- [ ] **Step 4: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos (termasuk `TurretTeslaFlameTests` yang memakai `ignite` 3-argumen).

- [ ] **Step 5: Checkpoint.**

---

### Task 3: Blue Inferno

**Files:**
- Create: `weapon/types/BlueInfernoWeapon.java`, `data/bastion/turret_weapons/blue_inferno.json`, `assets/bastion/animations/blue_inferno_turret.animation.json`
- Modify: `registry/BastionWeaponTypes.java` (`BLUE_INFERNO`, `static boolean flame(ResourceLocation)`), `BastionItems.java`, `BastionSounds.java`, `sounds.json`, `TurretStatsConfig.java`, `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang
- Modify: `client/vfx/WeaponFx.java` (`BLUE_INFERNO`, `BY_TYPE`), `client/TurretFireEffects.java:121`, `client/ClientTurret.java:310,330`, `client/render/FlameJetRenderer.java:44` (warna dari `shotColor`)
- Modify: `tools/blockout/design_weapons.py` (`blue_inferno`), `tools/gen_textures.py`, `tools/fit_item_display.py`, `tools/cut_sfx.py` (`hybrid_060`)
- Test: `FlameLaserUpgradeTests.java`

**Interfaces:**
- Consumes: `TurretBurn.ignite(..., color)` (Task 2), `VfxParams.width`, `FlameEffects.pulse(..., cone, color)` (Task 1).
- Produces: `BastionItems.BLUE_INFERNO_TURRET` (setelah `FLAMETHROWER_TURRET_MK2`, `Bastion.id("blue_inferno")`, `LARGE`); `BastionWeaponTypes.BLUE_INFERNO`; `BastionWeaponTypes.flame(type)` = Flamethrower atau Blue Inferno; `BastionSounds.BLUE_INFERNO_IGNITE` (`"blue_inferno.ignite"`), `BLUE_INFERNO_LOOP` (`"blue_inferno.loop"`).

- [ ] **Step 1: Test gagal**

```java
@GameTest blueInfernoNeedsTheLargeBase: // pola autocannonNeedsTheLargeBase.
@GameTest(template = RANGE, timeoutTicks = 160) blueInfernoReachesAndBurnsHarder:
  // large base + Blue Inferno + fuel, husk diam 13 blok di depan: hit turret_flame == 2.0f, lalu turret_burn == 5f,
  // TurretBurn.color(husk) == 0x4FA8FF.
@GameTest(template = RANGE, timeoutTicks = 160) blueInfernoSparesVillagers:
  // husk 8 blok di depan dan villager 1 blok di sampingnya (di dalam kerucut): husk kena, villager tidak pernah
  // menerima LivingHurtEvent dan tidak terbakar (TurretBurn.isBurning == false).
@GameTest(timeoutTicks = 400) assemblerMakesTheBlueInferno:
  // flamethrower_turret_mk2 + augment_core_mk3 + blue_inferno_tanks + blue_inferno_nozzle → blue_inferno_turret.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.

- [ ] **Step 3: Server** — `BlueInfernoWeapon extends FlamethrowerWeapon` (tanpa override). JSON: salin `flamethrower.json`, tipe `bastion:blue_inferno`, angka Global Constraints, `pivot_height`/`muzzle_length` dari model (Step 5). Item, `upgrades(Flamethrower) = [Mk2, Blue Inferno]`, `PARTS` dua part, node `augment_core_mk3` membuka item dan dua part. `gen_recipes.py` `MK3`: `"blue_inferno_turret": ("flamethrower_turret_mk2", {"blue_inferno_tanks": ({iron_block 2, blaze_rod 2, copper_ingot 2}, LARGE_PART), "blue_inferno_nozzle": ({iron_block 1, blaze_powder 4, soul_sand 2}, LARGE_PART)})`. Config `WEAPONS`/`NAMES`. Lang: nama, part, ability ("Blue flames: farther, wider and hotter; they burn harder." / padanan id_id), subtitle.

- [ ] **Step 4: Klien** — `WeaponFx.BLUE_INFERNO` = `FLAMETHROWER` dengan suara `BLUE_INFERNO_IGNITE`; `BY_TYPE` `Bastion.id("blue_inferno")`. `TurretFireEffects`: `fx == FLAMETHROWER || fx == BLUE_INFERNO` → `FlameEffects.pulse`. `ClientTurret` dan `FlameJetRenderer` memakai `BastionWeaponTypes.flame(type)`; loop: `BLUE_INFERNO_LOOP` untuk Blue Inferno. `FlameJetRenderer`: tiga warna lapis tetap untuk `shotColor` `#FF7A1E`, selain itu `shotColor`, campuran 45% putih, dan 80% putih.

- [ ] **Step 5: Model** — fungsi `blue_inferno(path)` untuk Large Base (acuan `autocannon`): turntable, yoke (`yaw_pivot`, `pitch_pivot`), dua tangki bahan bakar besar di belakang (`tanks`), body dengan pelindung panas, nozzle lebar bermulut ganda dengan pemandu menyala (`glow_*` biru lewat tekstur emissive), `muzzle_0` di ujung nozzle dan `muzzle_1` di belakangnya sepanjang sumbu (dibaca `FlameJetRenderer`), `sensor`. Animasi: salin `flamethrower_turret.animation.json`, prefix `animation.blue_inferno_turret.`. `parts.json`: `blue_inferno_tanks` → tangki; `blue_inferno_nozzle` → body + nozzle. Tekstur, `fit_item_display`, `gen_some.py blue_inferno:blue_inferno_turret`, `geo_check` → `total: 0`.

- [ ] **Step 6: Suara (alur Hybrid SFX, CLAUDE.md)** — di `hybrid_060()`: `blue_inferno/ignite_{0..2}` dan `blue_inferno/loop` dari take `flamethrower_generated.wav` yang sama dengan Flamethrower (satu gain per take), diturunkan ±2–3 semitone dan dipertebal (lapis bawah `sfx/earshot/sub_kick.wav` atau `muffle` take itu sendiri ±6 dB di bawah). QC: `earshot sfx check` clean, `measure`, match "a large blowtorch roaring" / "a flamethrower", `ab` melawan Flamethrower. `sounds.json`, SOUND_SHEET.

- [ ] **Step 7: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos.

- [ ] **Step 8: Checkpoint.**

---

### Task 4: Laser Scythe

**Files:**
- Create: `weapon/types/LaserScytheWeapon.java`, `data/bastion/turret_weapons/laser_scythe.json`, `animations/laser_scythe_turret.animation.json`
- Modify: `weapon/WeaponType.java` (`busy`), `weapon/WeaponState.java` (field sapuan), `turret/TurretBaseBlockEntity.java` (`muzzle`, `aimDirection`, `holdAim`, cek `busy` di `tickServer` dan `tickManual`)
- Modify: `registry/BastionWeaponTypes.java` (`LASER_SCYTHE`, `static boolean laser(ResourceLocation)`), `BastionItems.java`, `BastionSounds.java`, `sounds.json`, `TurretStatsConfig.java` (`WEAPONS`, `NAMES`, `PARAMS`), `ResearchTree.java`, `tools/gen_recipes.py`, `parts.json`, lang, `weapon/WeaponStatRows.java:28`, `docs/PLAN.md` §9 (budget)
- Modify: `client/LaserEffects.java` (`sweep`), `client/vfx/WeaponFx.java`, `client/TurretFireEffects.java:117`, `client/ClientTurret.java:227,250`, `client/render/LaserChargeRenderer.java:45`
- Modify: `tools/blockout/design_weapons.py` (`laser_scythe`), `gen_textures.py`, `fit_item_display.py`, `tools/cut_sfx.py`
- Test: `FlameLaserUpgradeTests.java`

**Interfaces:**
- Produces: `boolean WeaponType.busy(WeaponState state)` (default false: true = senjata sedang memegang bidikannya sendiri; turret tidak membidik, tidak menembak, state `FIRING`).
- Produces: `WeaponState`: `public int sweepTick = -1; public float sweepCentre, sweepPitch; public int sweepSign = 1; public final Set<Integer> sweepHit = new HashSet<>();`
- Produces: `TurretBaseBlockEntity`: `public Vec3 aimDirection()` (arah laras di dunia), `public Vec3 muzzle(WeaponData data)`, `public void holdAim(float yaw, float pitch)` (set yaw/pitch, nolkan kecepatan servo); `fire()` memakai dua yang pertama.
- Produces: `static float LaserScytheWeapon.offset(int tick, int ticks, float arc, int sign)`; `BastionItems.LASER_SCYTHE_TURRET` (setelah `LASER_RIFLE_TURRET_MK2`, `Bastion.id("laser_scythe")`, `LARGE`); `BastionSounds.LASER_SCYTHE_SWEEP` (`"laser_scythe.sweep"`); `LaserEffects.sweep(ClientLevel, TurretFireEvent, Vec3 emitter, int color)`.

- [ ] **Step 1: Test gagal**

```java
@GameTest sweepPathGoesCentreSideOtherSide:
  // offset(0,20,80,1) == 0; offset(19,20,80,1) == 40; min over ticks == -40 (±1e-3); offset(..., -1) == -offset(..., 1).
@GameTest scytheNeedsTheLargeBase: // pola autocannonNeedsTheLargeBase.
@GameTest(template = RANGE, timeoutTicks = 200) scytheSweepsAFront:
  // large base + Laser Scythe + 1 laser cell; tiga husk diam di 15 blok: lurus, +30°, -30° (MAX_HEALTH 1000):
  // ketiganya menerima tepat satu hit 45f dalam 60 tick setelah hit pertama; setelah sapuan, laser cell habis
  // (satu cell per sapuan) dan turret NO_AMMO.
@GameTest(template = RANGE, timeoutTicks = 200) scytheStopsAtWallsAndSparesVillagers:
  // husk lurus 10 blok; husk +30° 15 blok di balik dinding batu (3 tinggi) 12 blok; villager -20° 12 blok:
  // husk lurus kena, husk di balik dinding dan villager tidak pernah menerima LivingHurtEvent.
@GameTest(template = RANGE, timeoutTicks = 200) scytheFinishesItsSweepWithoutTarget:
  // husk lurus 10 blok dengan health 1 (mati di sinar pertama), husk lain +30° 15 blok: husk kedua tetap kena dalam
  // sapuan yang sama; setelah 30 tick turret.state() != FIRING dan weaponState sweepTick == -1.
@GameTest(template = RANGE, timeoutTicks = 200) switchingOffEndsTheSweep:
  // begitu hit pertama: setEnabled(false); 5 tick kemudian sweepTick == -1 dan yaw tidak berubah lagi tick berikutnya.
@GameTest(timeoutTicks = 400) assemblerMakesTheLaserScythe:
  // laser_rifle_turret_mk2 + augment_core_mk3 + laser_scythe_emitter + laser_scythe_gimbal → laser_scythe_turret.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.

- [ ] **Step 3: Hook di turret** — `tickServer`: tepat setelah `type.tick(this, weaponState, stats, target != null && armed); trackLock();` → `if (type.busy(weaponState)) { state = TurretState.FIRING; return; }`. `tickManual`: `yaw = aim.yaw(); pitch = aim.pitch();` hanya bila `!type.busy(weaponState)`; setelah `type.tick(...)` cek `busy` yang sama. Cabang dimatikan (`DISABLED`) sudah memanggil `switchedOff`.

- [ ] **Step 4: `LaserScytheWeapon extends LaserRifleWeapon`**

- `offset`: lintasan pusat → satu sisi → sisi lain dengan laju tetap (spec: sapuan mulai di target supaya laras tidak melompat; ruling dicatat di spec):
  ```java
  float half = arc / 2, s = 1.5f * arc * tick / Math.max(1, ticks - 1);
  return sign * (s <= half ? -s : -half + (s - half));
  ```
- `onFire(ctx)`: `sweepSign = -sweepSign`, `sweepTick = 0`, `sweepCentre = turret.yaw()`, `sweepPitch = turret.pitch()`, `sweepHit.clear()`, lalu `beam(...)` untuk tick 0.
- `tick(turret, state, stats, engaged)`: bila `sweepTick >= 0`: `sweepTick++`; bila `>= sweep_ticks` → `sweepTick = -1`; selain itu `turret.holdAim(sweepCentre + offset(...), sweepPitch)` lalu `beam(...)`.
- `beam`: `Hitscan.trace(level, turret.muzzle(data), turret.aimDirection(), stats.range(), canHit && !sweepHit.contains(id), PIERCE_ALL)`; tiap entity: damage seperti `LaserRifleWeapon.onFire`, tambah ke `sweepHit`; `ShotReport.send(new FireContext(level, turret, muzzle, dir, null, stats, state, level.random.nextLong(), false, null), this, 0, shots)`.
- `busy(state)` = `sweepTick >= 0`; `switchedOff` → `sweepTick = -1`.
- JSON (tipe `bastion:laser_scythe`, ammo `bastion:ammo/laser`, `energy_color` `#FF3046`, `turn_speed` 8, `aim_tolerance` 0.8, `aim_lock_ticks` 4, `min_pitch` -35, `max_pitch` 90; angka lain Global Constraints). `TurretStatsConfig.PARAMS`: `sweep_ticks` ("Ticks a Laser Scythe beam sweeps.", 1, 200), `sweep_arc` ("Full width of a Laser Scythe sweep, in degrees.", 0, 180).
- Item, `upgrades(Laser) = [Mk2, Laser Scythe]`, `PARTS`, node `augment_core_mk3`, `gen_recipes.py` `MK3`: `"laser_scythe_turret": ("laser_rifle_turret_mk2", {"laser_scythe_emitter": ({iron_block 1, diamond 2, amethyst_shard 4}, LARGE_PART), "laser_scythe_gimbal": ({iron_block 2, iron_ingot 4, redstone 4}, LARGE_PART)})`. Lang: nama, part, ability ("Charges, then sweeps its beam across a wide front, through every target in its path." / padanan id_id).
- `BastionWeaponTypes.laser(type)` = Laser Rifle atau Laser Scythe; `WeaponStatRows` pierce "∞" memakainya.
- PLAN §9 budget: "Raycast per turret per tembakan: … Laser Scythe: 20 per sapuan (1 per tick)".

- [ ] **Step 5: Klien** — `WeaponFx.LASER_SCYTHE` (preset laser, `recoilKick` 10, suara `LASER_SCYTHE_SWEEP`); `TurretFireEffects` → `LaserEffects.sweep`: `BeamRenderer.spawn(emitter, end, color, 0.28f, 6)` (beberapa sinar menumpuk jadi bekas sapuan yang memudar), `LASER_IMPACT` per target, `LASER_END` di blok, satu `DynamicLightManager.add` di tengah sinar tiap 2 tick (budget ≤ 24), suara sapuan hanya bila event laser sebelumnya dari turret ini ≥ 3 tick lalu (awal sapuan). `ClientTurret` (suara charge, cincin fokus) dan `LaserChargeRenderer` memakai `BastionWeaponTypes.laser(type)`.

- [ ] **Step 6: Model** — fungsi `laser_scythe(path)` untuk Large Base: gimbal lebar (`yaw_pivot`, `pitch_pivot`), emitter panjang dengan lensa besar dan sirip pendingin, `muzzle_0`, dan **semua bone yang dibaca kode Laser Rifle** (salin namanya dari `laser_rifle_turret.geo.json`, mis. cincin fokus dan lensa emissive) supaya charge tampil sama. Animasi dari `laser_rifle_turret.animation.json`, prefix `animation.laser_scythe_turret.`. `parts.json`: `laser_scythe_emitter` → emitter + lensa; `laser_scythe_gimbal` → gimbal + body. Tekstur, `fit_item_display`, `gen_some.py laser_scythe:laser_scythe_turret`, `geo_check` → `total: 0`.

- [ ] **Step 7: Suara (alur Hybrid SFX)** — `laser_scythe/sweep_{0..1}` (±1.3 s) di `hybrid_060()`: serangan dari `laser/fire_*` take yang sama, lalu dengung sinar yang ditahan selama 1 s (tekstur `texture()` dari bagian sinar take itu, diturunkan ±2 semitone) dengan swell dan fade; charge = `laser.charge`. QC earshot seperti Task 3; `sounds.json`, SOUND_SHEET.

- [ ] **Step 8: Jalankan** — `./gradlew build && ./gradlew runGameTestServer --offline` → semua lolos.

- [ ] **Step 9: Checkpoint.**

---

### Task 5: Showcase, dokumen, verifikasi akhir

**Files:**
- Modify: `src/dev/java/dev/bastion/dev/UpgradesShowcase.java` (`weapons()`: tambah Flamethrower, Mk2, Blue Inferno, Laser, Mk2, Laser Scythe = 13 slot; target husk untuk semua kecuali Anti-Air)
- Modify: `docs/TESTING.md`, `docs/HANDOFF.md`, `docs/release/UPLOAD.md`, `docs/release/DESCRIPTION_UPDATE_0.6.0.md`, `docs/SOUND_SHEET.md`, `docs/TURRET_ROSTER.md` (baris 29–32: hapus "*(rencana)*")

- [ ] **Step 1: Showcase** (cek layar tidak terkunci: `ioreg -n Root -d1 -a | grep -c CGSSessionScreenIsLocked` = 0) — `./gradlew devClasses runClient --offline -Pshowcase=upgrades -PshowcaseWorld=showcase_fx`. Expected: bone Mk2 terlihat, semburan Mk2 lebih panjang dan lebar, Blue Inferno biru (semburan dan api di tubuh husk), Laser Scythe menyapu dan meninggalkan bekas sinar, tidak ada yang berkedip.
- [ ] **Step 2: Dedicated server** — `./gradlew runServer --offline` sampai "Done", lalu stop.
- [ ] **Step 3: Dokumen** — TESTING bagian upgrade (Mk2 api lebih jauh/lebar; Blue Inferno biru, membakar 5/detik, mob tetap biru walau juga kena api biasa; Laser Mk2 39; Laser Scythe menyapu ±40°, satu cell per sapuan, tidak tembus dinding, Overwatch: sapuan berpusat di bidikan dan laras tidak tersentak); changelog 0.6.0 dan teks store 0.6.0 (bagian Turret upgrades: dua jalur baru); HANDOFF §0 NOW; SOUND_SHEET; TURRET_ROSTER.
- [ ] **Step 4: Verifikasi akhir** — `./gradlew build && ./gradlew runGameTestServer --offline && python3 tools/geo_check.py && python3 tools/sync_bbmodel.py --check` → build sukses, semua GameTest lolos (492 + baru), `total: 0`, in sync. Lalu review akhir Opus xhigh, perbaikan, checklist tes manual untuk user. Commit menunggu user.
