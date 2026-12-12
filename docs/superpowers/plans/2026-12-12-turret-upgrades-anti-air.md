# Upgrade turret Mk2/Mk3 (Anti-Air) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Anti-Air → Anti-Air Mk2 (Large) → Skyguard (Mk3, Fortress 3x3: tiga pod yang membidik dan menembak sendiri-sendiri, sampai 3 target terbang), plus aturan Target Dummy "jauh di atas" untuk semua Anti-Air.

**Architecture:** Mk2 = JSON baru bertipe `bastion:anti_air`, geo Mk1 + bone `mk2_*`. Skyguard = tipe `bastion:skyguard`, `SkyguardWeapon extends AntiAirWeapon`: bidikan, target dan jeda tiap pod di `WeaponState`, diputar dan ditembakkan dari `tick()`; `busy()` true selama pod bekerja, jadi loop bidik/tembak turret tidak jalan dan senjata memutar radar sendiri (`holdAim`, pola Laser Scythe). Satu hook publik baru di turret untuk membayar amunisi + heat per tembakan pod. Klien: paket baru `PodSync` (arah pod) → `WeaponModel` memutar `pod_yaw_i`/`pod_pitch_i`; tembakan memakai `TurretFireEvent` yang ada (muzzle 0..5).

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (`~/miniforge3/bin/python3`, `tools/`), earshot (suara).

**Spec:** `docs/superpowers/specs/2026-12-12-turret-upgrades-anti-air-design.md` (disetujui user 2026-12-12 15:44). Sistem dasar: `2026-11-21-turret-upgrades-mg-shotgun-design.md`; pola plan: `docs/superpowers/plans/2026-11-28-turret-upgrades-gun.md`. Acuan geometri: `build/design-refs/aa_mk3_blockout.py` (render disetujui).

## Global Constraints

- Masuk 0.6.0; `mod_version` tetap `0.5.2`; `PROTOCOL` tetap `"15"` (0.6.0 belum dirilis; perbarui komentarnya: "+ PodSync").
- Id item: `anti_air_turret_mk2`, `skyguard_turret`; part `skyguard_pods`, `skyguard_radar`. Id weapon (JSON): `anti_air_mk2`, `skyguard`. Tipe baru `bastion:skyguard`.
- Nama en_us / id_id (sementara): "Anti-Air Turret Mk2" / "Turret Anti-Udara Mk2", "Skyguard" / "Skyguard"; part "Skyguard Pods" / "Pod Skyguard", "Skyguard Radar" / "Radar Skyguard". Cek nama id_id Mk1 di lang dan ikuti polanya.
- Angka (spec 7.1/7.2): Mk2 damage **16**, sisanya = `anti_air.json`. Skyguard per pod: damage **16**, `fire_interval` **8**, range **48**, `bullet_speed` **7**, `spread` 0,4, `turn_speed` 12, `aim_tolerance` 3, `min_pitch` -10, `max_pitch` 90, `rest_pitch` 35, `lead_accuracy` 1, `pod_arc` **130**. Tiga Anti-Air: `dummy_min_height` **10**.
- Pod: 3, tetap (bukan param). Pod i menembak dari muzzle `2i` dan `2i+1` bergantian. Arah diam pod = dari pusat ke pod (ke luar), pitch 35 ke atas.
- Target: hanya `AntiAirWeapon.flying` + filter turret; pengecualian dummy (`TargetFilter.ALWAYS_TARGETED`) hanya bila kaki dummy ≥ `dummy_min_height` di atas pivot turret.
- Anti-Air Mk1 tidak berubah selain aturan dummy: `anti_air.json` (kecuali param `dummy_min_height`), bone dan region UV geo Mk1, damage 12.
- NO-VANILLA (PLAN §1); kode client hanya di package `client`; semua angka di JSON + `TurretStatsConfig`.
- `python3 tools/geo_check.py` → `total: 0`; model satu per satu (`cd tools/blockout && ~/miniforge3/bin/python3 gen_some.py <fn>:<geo>`); setelah `fit_item_display.py`, pulihkan item model lain dari `build/resources/main/`.
- GameTest: jangan `.set()` config; ambang, bukan hitungan pas; `disarm` di akhir; tunggu entity terdaftar sebelum menembak (pola `fastBulletIntoTheVoidStillHits`).
- Suara: alur Hybrid SFX (CLAUDE.md), dari `sfx/anti_air_turret_video.wav` dan potongan Anti-Air yang ada; QC earshot.
- Jangan jalankan dua run Gradle bersamaan. **Commit hanya kalau user minta.** Checkpoint = build/test lolos + baris ledger `.superpowers/sdd/2026-12-12-turret-upgrades-anti-air/progress.md`.

## Review Focus

1. **Target mati atau keluar jangkauan di tengah bidikan** — pod pindah ke target lain, tidak macet di target lama. Dipaku: `skyguardRetargetsWhenATargetDies` (Task 2).
2. **Dimatikan / amunisi habis di tengah pertempuran** — pod berhenti menembak dan kembali ke pose diam; `busy()` false, jadi status turret DISABLED/NO_AMMO seperti biasa. Dipaku: `skyguardRestsWhenOffOrDry` (Task 2).
3. **Overwatch dengan crosshair di luar busur semua pod** (mis. tepat di bawah) — tidak ada yang menembak, tidak crash; di dalam busur hanya pod yang bisa menjangkau yang menembak. Dipaku: `skyguardFollowsTheController` (Task 2).
4. **Dummy tepat di ambang** — kaki tepat `dummy_min_height` di atas pivot = ditembak (≥), 0,5 di bawahnya tidak. Dipaku: `antiAirShootsADummyOnlyHighUp` (Task 1).
5. **Amunisi pecahan / Ammo Recycler** — tiap tembakan pod membayar lewat jalur amunisi turret yang sama (`ammo_per_shot`, `ammoSaveChance`, Creative Ammo), jadi tiga pod tidak menembak gratis. Dipaku: `skyguardPaysForEveryPodShot` (Task 2).

---

### Task 1: Anti-Air Mk2 + aturan dummy

**Files:**
- Create: `src/main/resources/data/bastion/turret_weapons/anti_air_mk2.json`, test `src/main/java/dev/bastion/gametest/AntiAirUpgradeTests.java` (pola `GunUpgradeTests`)
- Modify: `weapon/types/AntiAirWeapon.java` (`canTarget`), `anti_air.json` (+ `dummy_min_height`), `registry/BastionItems.java` (item setelah `ANTI_AIR_TURRET`, `upgrades`), `config/TurretStatsConfig.java` (`WEAPONS` setelah `"anti_air"`, `NAMES`, `PARAMS` `dummy_min_height`), `research/ResearchTree.java` (node `augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang en_us/id_id, test Penetrator di `TurretSystemsTests` bila ia mendaftar semua weapon proyektil
- Modify: `tools/blockout/design_weapons.py` (`anti_air`: bone `mk2_*` di akhir), `tools/gen_textures.py` (`MODEL_MATERIALS`), `tools/fit_item_display.py` (`"anti_air_turret_mk2": "anti_air_turret"`; `HELD_PITCH` ikut Mk1)

**Interfaces:**
- Produces: `BastionItems.ANTI_AIR_TURRET_MK2` (`WeaponModuleItem(…, Bastion.id("anti_air_mk2"), BaseKind.LARGE, "anti_air_turret")`); `upgrades(ANTI_AIR_TURRET) = [ANTI_AIR_TURRET_MK2]` (Task 2 menambah Mk3); `public static boolean AntiAirWeapon.highEnough(double feetY, double pivotY, WeaponData data)` (`feetY - pivotY >= dummy_min_height`) dan `dummyHighUp(Entity, TurretBaseBlockEntity, WeaponData)` = tag `ALWAYS_TARGETED` && `highEnough`.

- [ ] **Step 1: Test gagal** (`AntiAirUpgradeTests`; helper `large`, `phantom(helper, pos, health)` = phantom no-AI, fire resistance, max health 1000, pola `UpgradeTests.antiAirShootsFlyers`)

```java
@GameTest(template = RANGE, timeoutTicks = 200) antiAirMk2HitsHarder:
  // large + anti_air_turret_mk2 + creative ammo, phantom di LARGE.offset(10, 6, 1): ≥ 2 hit, setiap hit == 16f (±1e-4).
@GameTest(template = RANGE, timeoutTicks = 160) antiAirMk2IgnoresGroundMobs: // husk di tanah: darahnya tetap penuh di tick 120.
@GameTest(timeoutTicks = 300) moduleWorkstationMakesAntiAirMk2: // anti_air_turret + augment_core_mk2 → anti_air_turret_mk2 (UpgradeTests.stationMakes).
@GameTest antiAirMk2NeedsTheCoreResearchAndSharesTheMk1Model:
  // ResearchTree.unlocking(MK2) memuat "augment_core_mk2"; modelName() == "anti_air_turret"; mk2() true; kind LARGE, floorOnly;
  // upgrades(ANTI_AIR_TURRET).get(0) == MK2.
@GameTest antiAirShootsADummyOnlyHighUp:
  // aturan murni (tag bawaan always_targeted hanya berisi dummmmmmy:target_dummy, yang tidak dimuat di GameTest biasa):
  // AntiAirWeapon.highEnough(feetY, pivotY, data): pivot + 10 → true; pivot + 9.5 → false; data anti_air, anti_air_mk2
  // (dan skyguard, ditambahkan di Task 2). Zombie no-gravity 12 blok di atas pivot → canTarget false.
// src/dev CompatModTests (jalan dengan -PwithDummy, pola test DPS dummy yang ada) antiAirShootsTheDummyOnlyHighUp:
  // Target Dummy 12 blok di atas pivot Anti-Air → kena ≥ 1 hit; dummy di tanah 6 blok di depan → tidak pernah kena.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi (`ANTI_AIR_TURRET_MK2` belum ada).
- [ ] **Step 3: Aturan dummy** — `canTarget = flying(entity) || dummyHighUp(entity, turret, data)` (`data` = `turret.inventory().weaponData()`, null → false); `pivotY` = `turret.pivot(data).y`. `dummy_min_height` 10 di `anti_air.json`.
- [ ] **Step 4: Data dan item Mk2** — JSON salin `anti_air.json`, `damage` 16. Item, config (`WEAPONS`/`NAMES` "Anti-Air Turret Mk2"; `PARAMS` `dummy_min_height`: "Blocks above the turret a target dummy must be before it shoots it.", 0..256), `gen_recipes.py` `MK2` + jalankan, node `augment_core_mk2` membuka `anti_air_turret_mk2`, lang (nama; ability = teks Mk1 + "; heavier rounds" / "; peluru lebih berat").
- [ ] **Step 5: Tampilan Mk2** — di akhir `anti_air()`: `mk2_armor` (pelat tambahan di sisi luar kedua pod, ikut `pod_l`/`pod_r` supaya ikut naik-turun), `mk2_stripe` (pita hazard di hull). Run `gen_some.py anti_air:anti_air_turret`, `gen_textures.py`, `sync_bbmodel.py`, `fit_item_display.py` (lalu pulihkan item model lain).
- [ ] **Step 6: Mk1 tidak berubah** — skrip scratch (pola Gun batch, salin ke path tanpa spasi): bone non-`mk2_*` sama dengan `git show HEAD:…/anti_air_turret.geo.json`, region UV lama di `item/anti_air_turret.png` sama; `geo_check` → `total: 0`; `geo_render.py anti_air_turret` → bone Mk2 terlihat, laras tidak tertutup.
- [ ] **Step 7: Jalankan** — `./gradlew build --offline -q && ./gradlew runGameTestServer --offline` → semua lolos (termasuk `antiAirShootsFlyers`, `antiAirIgnoresGroundMobs`); `./gradlew compileDevJava --offline` lolos; test dummy di src/dev dijalankan sekali dengan `-PwithDummy` (perintah test compat yang dipakai batch Target Dummy, lihat HANDOFF 2026-11-22 12:50). **Checkpoint.**

---

### Task 2: Skyguard (server, model, data, resep)

**Files:**
- Create: `weapon/types/SkyguardWeapon.java`, `network/PodSync.java`, `data/bastion/turret_weapons/skyguard.json`, `assets/bastion/animations/skyguard_turret.animation.json` (`deploy`, `idle`, `held_idle`, `fire_0..2` recoil per pod, `no_ammo`; pola Anti-Air)
- Modify: `weapon/WeaponState.java` (field pod), `turret/TurretBaseBlockEntity.java` (`payShot`), `registry/BastionWeaponTypes.java` (`SKYGUARD`), `BastionItems.java` (item setelah `ANTI_AIR_TURRET_MK2`, `PARTS`, `upgrades`), `TurretStatsConfig.java` (`WEAPONS`, `NAMES`, `PARAMS` `pod_arc`), `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang, `network/BastionNetwork.java` (daftarkan `PodSync`, komentar PROTOCOL)
- Modify: `tools/blockout/design_weapons.py` (`def skyguard(path)` dari `build/design-refs/aa_mk3_blockout.py`, plus baris di blok bawah), `gen_textures.py`, `fit_item_display.py`
- Test: `AntiAirUpgradeTests.java` (helper `fortress(helper, weapon, ammo, count)` pola `FortressBaseTests.fortress`)

**Interfaces:**
- Consumes: `AntiAirWeapon.flying`, `dummyHighUp` (Task 1), `TargetSelector.findAll(turret, stats, type, 3)`, `LeadSolver.intercept(from, point, velocity, speed, accuracy)`, `Bullets.fire(...)`, `TurretBaseBlockEntity.holdAim`, `modelToWorld`, `steering()`, `manual().point()`.
- Produces:
  - `WeaponState`: `final float[] podYaw = new float[3], podPitch = new float[3], podCooldown = new float[3]`; `final int[] podTarget = {-1,-1,-1}, podBarrel = new int[3]`; `final long[] podFiredAt = new long[3]`; `boolean podsEngaged`; `int podsSyncTimer` (yaw MC: dunia; pitch MC: negatif = naik).
  - `public boolean TurretBaseBlockEntity.payShot(StatSheet stats)`: false bila tanpa amunisi; selain itu `consumeAmmo` + heat + overheat seperti `fire()`, `sinceShot = 0`, `setChanged()`.
  - `SkyguardWeapon`: `public static final int PODS = 3`; `public static Vec3 podPivot(TurretBaseBlockEntity t, WeaponData d, int pod)` (dunia; dari posisi pod di geo, X dicerminkan seperti `WeaponType.modelPoint`); `public static float restYaw(int pod)` (yaw MC dunia ke luar); `public static boolean inArc(int pod, float yaw, WeaponData d)`; `busy(state) = state.podsEngaged`.
  - `PodSync(BlockPos pos, float[] yaw, float[] pitch)` S→C, dikirim saat ada pod bergeser > 0,5° dan paling cepat tiap 2 tick (pola `SpinSync`), lewat `BastionNetwork.sendNear`. Handler klien = Task 3 (Task 2 cukup mendaftar dengan handler kosong yang memanggil `ClientPacketHandler.pods`).
  - `BastionItems.SKYGUARD_TURRET` (`Bastion.id("skyguard")`, `BaseKind.FORTRESS`), `BastionWeaponTypes.SKYGUARD`.

- [ ] **Step 1: Test gagal**

```java
@GameTest skyguardNeedsTheFortress:
  // fortress menerima skyguard_turret; large base dan base kecil menolak; fortress menolak anti_air_turret_mk2; kind FORTRESS.
@GameTest(template = RANGE, timeoutTicks = 300) skyguardSplitsThreeFlyers:
  // fortress + skyguard + creative ammo; 3 phantom (1000 HP), masing-masing di sektor ke-luar satu pod, 12 blok, +6 tinggi.
  // succeedWhen: ketiga phantom kena ≥ 1 hit, setiap hit == 16f; dan pernah ada satu tick dengan podTarget berisi 3 id berbeda.
@GameTest(template = RANGE, timeoutTicks = 300) skyguardGangsUpOnALoneFlyer:
  // 1 phantom tepat di depan (antara sektor dua pod depan), 12 blok, +6: ≥ 2 pod dengan podTarget == phantom
  // dan podFiredAt > 0; tidak mengubah config.
@GameTest(template = RANGE, timeoutTicks = 300) skyguardNeverAimsOutsideItsArc:
  // phantom berpindah ke 8 arah (tiap 30 tick, teleport): setiap tick untuk tiap pod
  // |wrapDegrees(podYaw[i] - restYaw(i))| <= pod_arc + 1e-3; pitch dalam [min_pitch, max_pitch].
@GameTest(template = RANGE, timeoutTicks = 300) skyguardRetargetsWhenATargetDies:
  // 1 phantom kena dulu, lalu di-kill() di tick 80 dan phantom kedua muncul di arah lain: phantom kedua kena ≥ 1 hit sebelum timeout.
@GameTest(template = RANGE, timeoutTicks = 200) skyguardRestsWhenOffOrDry:
  // tanpa target / setEnabled(false) / amunisi 0: busy false, tiap pod di restYaw(i) dan pitch -35 (±1e-3); state DISABLED / NO_AMMO.
@GameTest(template = RANGE, timeoutTicks = 300) skyguardPaysForEveryPodShot:
  // 6 kinetic rounds (bukan creative), 3 phantom: total hit ≤ 6 dan slot amunisi kosong setelahnya; tanpa amunisi tidak ada hit lagi.
@GameTest(template = RANGE, timeoutTicks = 200) skyguardIgnoresGroundMobs: // husk di tanah dalam jangkauan: darah penuh di tick 150.
@GameTest(template = RANGE, timeoutTicks = 200) skyguardFollowsTheController:
  // pola OverwatchTests: kendali pemain palsu, trigger ditahan, titik bidik di udara di depan → ≥ 2 pod membidik ke titik itu
  // (galat ≤ aim_tolerance) dan menembak; titik tepat di bawah fortress (di luar pitch semua pod) → tidak ada tembakan, tidak crash.
@GameTest(timeoutTicks = 400) assemblerMakesTheSkyguard:
  // anti_air_turret_mk2 + augment_core_mk3 + skyguard_pods + skyguard_radar → skyguard_turret.
@GameTest skyguardAbilityNamesItsNumbers: // abilityArgs(data) == ["3", "120"] (jumlah pod; damage × pod × 20 / fire_interval = 16×3×20/8)
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.
- [ ] **Step 3: `payShot`** — pindahkan bagian ammo + heat dari `fire(...)` ke `payShot` dan panggil dari `fire`; suite lama harus tetap hijau (perilaku sama).
- [ ] **Step 4: `SkyguardWeapon`** — `ready()` false (turret tidak pernah memanggil `onFire`; `onFire` kosong). `tick(turret, state, stats, engaged)`:
  1. Tidak `engaged` (tanpa target, mati, tanpa amunisi): `podsEngaged = false`, tiap pod kembali ke `restYaw(i)`, pitch `-rest` (servo, bukan lompat), `podTarget = -1`.
  2. Tiap 10 tick, atau saat target sebuah pod tidak sah/keluar jangkauan/keluar busur: bagi ulang. `findAll(..., 3)` (urutan filter); untuk tiap target berurutan, pod bebas yang `inArc` dengan putaran terkecil memegangnya; pod sisa memegang target dari daftar yang `inArc` dengan putaran terkecil; tanpa itu: diam.
  3. Overwatch (`turret.steering()`): titik bidik = `manual().point()` untuk semua pod yang bisa menjangkaunya (busur + pitch); target = null (`Bullets.validTargets` memakai aturan pengendali).
  4. Tiap pod: arah dari `podPivot` ke `LeadSolver.intercept(podPivot, sight point, velocity, bullet_speed, lead_accuracy)`; yaw dijepit ke busur, pitch ke [min, max]; putar paling banyak `turn_speed` derajat per tick per sumbu. `podCooldown -= 1`. Bila galat ≤ `aim_tolerance`, `podCooldown <= 0` dan `turret.payShot(stats)`: tembak satu peluru (`Bullets.fire` dengan `FireContext` ber-muzzle = `podPivot + dir × POD_MUZZLE`, muzzle index `2i + podBarrel[i]`), `podBarrel[i] ^= 1`, `podCooldown += fireInterval(stats, state)`, `podFiredAt[i] = gameTime`. Damage dan hit seperti `AntiAirWeapon.onFire`.
  5. `podsEngaged = true`; radar: `turret.holdAim` ke arah target pod pertama yang punya target (yaw/pitch dari pivot turret).
  6. `PodSync` sesuai aturan di Interfaces.
  `switchedOff` = langkah 1. `abilityArgs` = `[PODS, fmt(damage × PODS × 20 / fire_interval)]` → `["3", "120"]`.
- [ ] **Step 5: Data, item, resep, riset** — `skyguard.json`: angka di Global Constraints + `type` `bastion:skyguard`, ammo kinetic, `energy_color` #FFD34F, `bullet_color` #FFB02E, `ammo_per_shot` 1, `pivot_height`/`muzzle_length` = pusat radar (dari geo), params `bullet_speed`, `lead_accuracy`, `pod_arc`, `dummy_min_height`. Config (`WEAPONS` setelah `"anti_air_mk2"`, `NAMES` "Skyguard", `PARAMS` `pod_arc`: "Degrees each pod turns either way from facing outward.", 0..150). `MK3` di `gen_recipes.py`: `skyguard_pods` (iron_block 2, iron_ingot 4, copper_ingot 4; `LARGE_PART`), `skyguard_radar` (iron_block 1, redstone 6, gold_ingot 2; `LARGE_PART`); jalankan. `augment_core_mk3` membuka item + kedua part. Lang: nama, part, ability ("3 pods, up to 3 flying targets at once; one target: up to %2$s damage a second" / id_id), creative tab ikut urutan item.
- [ ] **Step 6: Model** — `def skyguard(path)` dari blockout: dek, `core`, radar sebagai bone `yaw_pivot` (diputar `WeaponModel` dari yaw turret = `holdAim`) dengan `pitch_pivot` di bawahnya untuk panel array, pod `pod_yaw_i` (rotasi awal `REST_YAW`), `pod_pitch_i` (rotasi awal 35 naik), `muzzle_0..5` di ujung brake, `eject_0..2`, `glow_*`, material dan hazard; `bounds` untuk 3x3 (pola Javelin: `(5, 4)`). Jalankan `gen_some.py skyguard:skyguard_turret`, tekstur, sync, fit item. Verifikasi: `geo_check` 0 juga dengan pose uji (scratch: tiap pod diputar ±`pod_arc` dan pitch -10/90 → tidak ada cube laras yang menembus bone lain; pakai `geo_check.world_matrices` + AABB per cube), `geo_render` 4 arah terbaca bentuk Y.
- [ ] **Step 7: Posisi pod server = geo** — skrip scratch: `podPivot` dan `restYaw` di Java cocok dengan pivot bone `pod_pitch_i` dan arah ke luar dari geo (dengan X dicerminkan), selisih < 0,05 blok / 0,5°; muzzle `2i`/`2i+1` berjarak `POD_MUZZLE` ± 0,1 dari pivot pod.
- [ ] **Step 8: Jalankan** — build + seluruh GameTest → semua lolos. **Checkpoint.**

---

### Task 3: Klien (pod bergerak, efek, suara, angka)

**Files:**
- Modify: `client/ClientPacketHandler.java` (`pods(PodSync)`), `client/ClientTurret.java` / `client/anim/WeaponAnimatable.java` (`float[] podYaw, prevPodYaw, podPitch, prevPodPitch`, null sampai sinkron pertama), `client/render/WeaponModel.java` (putar `pod_yaw_i`/`pod_pitch_i`), `client/vfx/WeaponFx.java` (`SKYGUARD`: bolt amber tebal seperti Anti-Air), `client/TurretFireEffects.java` (paling banyak satu bunyi tembakan per tick per Skyguard), `registry/BastionSounds.java`, `assets/bastion/sounds.json`, `sounds/skyguard/*.ogg`, `tools/cut_sfx.py` (`skyguard_sfx()`), `docs/SOUND_SHEET.md`, `weapon/WeaponStatRows.java` bila perlu baris "3 pod"
- Test: `AntiAirUpgradeTests.java`

**Interfaces:**
- Consumes: `PodSync`, `SkyguardWeapon.restYaw`, muzzle index 0..5 dari `TurretFireEvent`.
- Produces: `WeaponAnimatable.podYaw/podPitch` (derajat MC, dilerp per partial tick); bunyi `skyguard.fire` (attenuation 48) dan `skyguard.fire_tail` (64).

- [ ] **Step 1: Test gagal**

```java
@GameTest podSyncSurvivesTheWire: // encode/decode PodSync: pos dan 3 yaw/pitch sama (±1e-4).
@GameTest skyguardSoundsAreRegistered: // BastionSounds.SKYGUARD_FIRE dan _TAIL ada; sounds.json memuat keduanya dengan attenuation 48/64.
```

- [ ] **Step 2: Jalankan, pastikan gagal.**
- [ ] **Step 3: Pod di klien** — handler menyimpan arah ke `WeaponAnimatable` turret itu; `WeaponModel`: bila `podYaw != null`, `pod_yaw_i.setRotY((180 - yaw) × DEG)` dan `pod_pitch_i.setRotX(-pitch × DEG)` (rumus yang sama dengan `yaw_pivot`/`pitch_pivot`), lerp dengan partial tick; sebelum sinkron pertama dan di tangan/Codex/JEI: rotasi geo (pose diam). Recoil: `fire_i` clip menurut muzzle `2i`/`2i+1`.
- [ ] **Step 4: Efek dan suara** — `WeaponFx.SKYGUARD` (tracer `spawnBolt` seperti Anti-Air). `skyguard_sfx()` di `cut_sfx.py`: tembakan Anti-Air yang sudah dipotong, pitch −2 st + sub punch + ekor `outdoor()`; satu gain per take; `earshot sfx check` (semua clean), `measure`, `describe`/`realness`, `ab` melawan `anti_air.fire`; angka di SOUND_SHEET; listen file `build/sfx-sheets/060_skyguard_schedule.wav` (tiga pod bersamaan, lalu bergantian). Gate klien: satu `skyguard.fire` per tick per posisi turret.
- [ ] **Step 5: Angka di UI** — tooltip/Codex/JEI per pod (damage 16, 2,5/dtk) + ability dari `abilityArgs` (Task 2). Cek tampilan di tangan: pod ke luar, 35° naik (`fit_item_display` + Codex).
- [ ] **Step 6: Jalankan** — build + GameTest lolos. **Checkpoint.**

---

### Task 4: Showcase, dokumen, verifikasi akhir

**Files:**
- Modify: `src/dev/java/dev/bastion/dev/UpgradesShowcase.java` (+ Anti-Air Mk2 di Large, Skyguard di Fortress dengan 3 phantom dari tiga arah, +2 slot), `docs/TESTING.md`, `docs/HANDOFF.md` §0, `docs/release/UPLOAD.md`, `docs/release/DESCRIPTION_UPDATE_0.6.0.md`, `docs/TURRET_ROSTER.md`, ledger, spec (status dibangun)

- [ ] **Step 1: Showcase** (layar tidak terkunci: `ioreg -n Root -d1 -a | grep -c CGSSessionScreenIsLocked` = 0) — `caffeinate -dimsu ./gradlew devClasses runClient --offline -Pshowcase=upgrades -PshowcaseWorld=showcase_fx`. Expected: bone Mk2 terlihat; Skyguard di Fortress, tiga pod membidik tiga phantom berbeda, tracer dari laras yang benar, radar ikut berputar.
- [ ] **Step 2: Dokumen** — TESTING bagian baru (resep, tampilan Mk2, angka 16, Skyguard hanya Fortress, 3 target / keroyok satu target, busur pod, dummy ≥ 10 blok untuk ketiga Anti-Air, Overwatch, Codex/JEI, config, suara), changelog + teks store 0.6.0, HANDOFF §0 NOW, TURRET_ROSTER, SOUND_SHEET.
- [ ] **Step 3: Verifikasi akhir** — `./gradlew build --offline && ./gradlew runGameTestServer --offline && ~/miniforge3/bin/python3 tools/geo_check.py && ~/miniforge3/bin/python3 tools/sync_bbmodel.py --check` → build sukses, semua GameTest lolos, `total: 0`, in sync. Lalu review akhir Opus xhigh (agent read-only, daftar file batch ini + ledger + spec), perbaiki semua temuan termasuk minor, full suite lagi, checklist tes manual untuk user. Commit menunggu user.
