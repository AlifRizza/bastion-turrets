# Upgrade turret Mk2/Mk3 (Salvo Pod) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Salvo Pod Mk1 → Salvo Pod Mk2 (1x1: 12 + 16 dmg, radius 4,5, salvo 5,4 dtk, shrapnel 1,5 dtk) → Devastator Cluster Battery (Mk3, Large 2x2: 4 roket induk yang pecah jadi 24 bom merata di atas kerumunan, 56 blok).

**Architecture:** Mk2 = JSON baru bertipe `bastion:rocket_launcher` + tiga param baru, geo Mk1 + bone `mk2_*`. Shrapnel = `StaticFields` yang diperluas dengan jenis area. Mk3 = tipe `bastion:cluster_battery`: `plan()` menghitung titik pecah dan jalur bebas (dipakai `sight`, `aimPoint`, `onFire`), `ClusterRocketEntity` terbang ke titik pecah lalu melepas 6 bom sebagai data `Bullets`, tiap bom meledak lewat `BastionExplosion`. Klien: pesan baru `ClusterSplit` + dua jenis `TurretImpactEvent`.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (`~/miniforge3/bin/python3`, `tools/`), earshot (suara).

**Spec:** `docs/superpowers/specs/2026-12-22-turret-upgrades-salvo-pod-design.md` (disetujui user 2026-12-22 14:00). Pola plan: `2026-12-13-turret-upgrades-tesla.md` (batch terakhir), `2026-11-21-flak-buckshot-anti-air.md` (Mk3 Large).

## Global Constraints

- Rilis 0.6.2 (usulan; `mod_version` di-bump saat user minta commit). `PROTOCOL` "16" → **"17"** ("17 (0.6.2): ClusterSplit, shrapnel/bomblet impact kinds").
- Id item: `rocket_launcher_turret_mk2`, `cluster_battery_turret`; part `cluster_tubes`, `cluster_warheads`. Id weapon: `rocket_launcher_mk2`, `cluster_battery`. Tipe baru `bastion:cluster_battery`.
- Nama (en_us dan id_id sama): "Salvo Pod Mk2", "Devastator Cluster Battery", part "Cluster Tubes", "MIRV Warheads"; Mk1 jadi **"Salvo Pod Mk1"** (lang + `TurretStatsConfig.NAMES` + `NamingTests`; baris "Formerly: Rocket Launcher Turret" tetap).
- Angka Mk2: damage **12**, `splash_damage` **16**, `splash_radius` **4.5**, `fire_interval` **36**, `salvo_reload_interval` **27**, `shrapnel_damage` **2**, `shrapnel_ticks` **30**, `shrapnel_pulse_ticks` **10**; radius shrapnel = `splash_radius`; sisanya = `rocket_launcher.json`. Mk1: + `salvo_reload_interval` 36, `shrapnel_ticks` 0, selain itu tidak berubah.
- Angka Mk3: range **56**, `min_range` **8**, `fire_interval` **160**, damage **32** (per bom; **80** sejak user 15:31, angka 32 di bawah ikut berubah), `blast_radius` **3.5**, `knockback` **0.3**, `rockets` **4**, `bomblets` **6** (per roket), `split_height` **12**, `min_split_height` **4**, `spread_radius` **10** (× tinggi pecah / 12), `ammo_per_shot` **4**, ammo `bastion:ammo/rocket`, tanpa FE, `energy_color` = `#FF7A2E`.
- **Tidak ada batas damage per mob** (user 14:00). Bom dan shrapnel yang bertumpuk dihitung penuh.
- Yang boleh terluka = `turret.hits(living, controller)` yang di-snapshot saat menembak (seperti `TurretRocketEntity.affects`), **bukan** `Bullets.filtered`/`canTarget`: bom juga mengenai mob terbang dan mob di dalam `min_range`. Bukan target tidak pernah luka.
- Tanpa api, tanpa merusak blok. NO-VANILLA (PLAN §1); kode client hanya di package `client`; semua angka di JSON + `TurretStatsConfig` (`WEAPONS`, `NAMES`, `PARAMS`).
- Budget: satu salvo Mk3 ≤ 500 partikel, ≤ 4 dynamic light (satu per roket induk), ≤ 4 bunyi ledakan, 1 guncangan kamera.
- `tools/geo_check.py` → `total: 0`; model satu per satu (`gen_some.py`); setelah `fit_item_display.py` pulihkan item model lain; awas drift geo missile (memory).
- GameTest: jangan `.set()` config; ambang, bukan hitungan pas; tunggu multiblock terbentuk; test butuh ruang tinggi di platform y 230 (pola `JavelinTests`); `disarm` di akhir.
- Suara: alur Hybrid SFX (CLAUDE.md), berangkat dari take roket di `sfx/`; QC earshot; user mendengar sekali.
- Jangan jalankan dua run Gradle bersamaan. Client tidak dibuka otomatis untuk user. **Commit hanya kalau user minta.** Checkpoint = build/test lolos + baris ledger `.superpowers/sdd/2026-12-22-turret-upgrades-salvo-pod/progress.md`.
- Model Mk3 final hanya setelah user menyetujui render blockout (Task 2 → gate di Task 4).

## Review Focus

1. **Atap atau tembok baru dipasang saat roket induk di udara** — roket pecah di tempat ia menabrak, tetap 6 bom, blok utuh, tidak crash. Dipaku: `aParentHittingABlockSplitsThere` (Task 3).
2. **Turret dihancurkan atau modulnya dicabut saat salvo di udara** — roket dan bom selesai normal dengan aturan target yang di-snapshot, villager tetap aman. Dipaku: `clusterFinishesAfterItsTurretIsGone` (Task 3).
3. **Ammo 3 Rockets, atau diisi satu per satu oleh hopper** — tidak menembak dan tidak memakan ammo sampai ada 4. Dipaku: `clusterWaitsForFourRockets` (Task 3).
4. **Roket Mk2 meledak tinggi di udara (kena phantom)** — tidak ada shrapnel melayang, tidak crash. Dipaku: `shrapnelNeedsGroundBelow` (Task 1).
5. **300 mob dalam jangkauan** — pemilihan kerumunan tidak membandingkan semua pasangan dan tidak membuat tick tersendat. Dipaku: `densestCrowdIsCheapForHundreds` (Task 3, rasio, bukan ms) + uji beban (Task 5).

---

### Task 1: Shrapnel + Salvo Pod Mk2

**Files:**
- Create: `data/bastion/turret_weapons/rocket_launcher_mk2.json`, test `gametest/SalvoPodUpgradeTests.java` (pola `TeslaUpgradeTests`)
- Modify: `weapon/StaticFields.java`, `weapon/types/RocketLauncherWeapon.java`, `weapon/types/ThunderheadWeapon.java` (pemanggil `Field`), `projectile/TurretRocketEntity.java`, `rocket_launcher.json`, `network/TurretImpactEvent.java` (`SHRAPNEL` = 15), `network/BastionNetwork.java` (PROTOCOL "17"), `client/ClientPacketHandler.java`, `registry/BastionItems.java`, `TurretStatsConfig.java`, `ResearchTree.java` (`augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang, `NamingTests`
- Create: `client/ShrapnelEffects.java`
- Modify: `tools/blockout/design_weapons.py` (roket launcher: bone `mk2_*` di akhir), `tools/gen_textures.py`, `tools/fit_item_display.py`

**Interfaces:**
- Produces: `StaticFields.Field(double radius, int ticks, int pulseTicks, float damage, int stunTicks, int color, Kind kind)` dengan `enum Kind { STATIC, SHRAPNEL }` (menentukan jenis damage dan `TurretImpactEvent`; `SHRAPNEL` tidak men-stun). `TurretRocketEntity.shrapnel(StaticFields.Field field)` → `TurretRocketEntity`. `BastionItems.ROCKET_LAUNCHER_TURRET_MK2`; `upgrades(ROCKET_LAUNCHER_TURRET) = [ROCKET_LAUNCHER_TURRET_MK2]` (Task 3 menambah Mk3).

- [ ] **Step 1: Test gagal** (`SalvoPodUpgradeTests`)

```java
mk2RocketHitsHarderAndWider;        // husk 1000 HP: 12 langsung + 16 di pusat; husk 4 blok dari ledakan terluka (Mk1 di posisi sama: tidak)
mk2SalvoCyclesFasterThanMk1;        // jarak antar salvo Mk2 108 (±2), Mk1 144 (±2); mode tunggal keduanya 36 (±1)
shrapnelHurtsForAMomentThenStops;   // husk yang dimasukkan ke area 5 tick setelah ledakan: 2 per pulse, total ≤ 2 pulse, tidak ada damage setelah tick 30
shrapnelStacksInFull;               // dua area di titik sama: 4 per pulse
shrapnelSparesNonTargets;           // villager dan sapi di area: darah penuh
shrapnelHurtsFireImmuneMobs;        // blaze di area: terluka; tidak ada blok api; tidak ada mob yang terbakar
shrapnelNeedsGroundBelow;           // roket meledak 8 blok di atas tanah: StaticFields.near == 0
mk1LeavesNoShrapnel;                // roket Mk1: StaticFields.near == 0
staticFieldsStillStun;              // Field jenis STATIC: damage + stun seperti sebelumnya
moduleWorkstationMakesSalvoPodMk2; salvoPodMk2NeedsTheCoreResearchAndSharesTheMk1Model; shrapnelKindSurvivesTheWire;
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi.
- [ ] **Step 3: `StaticFields.Kind`** — STATIC: `TURRET_SHOCK` + stun + event `STATIC_FIELD` (tidak berubah). SHRAPNEL: `BastionDamageTypes.turretShot`, tanpa `TurretStun`, event `SHRAPNEL` (scale = detik, normal.x = radius, source = warna).
- [ ] **Step 4: Mk2 server** — `RocketLauncherWeapon.tick`: di mode salvo pakai `salvo_reload_interval` × faktor fire-rate yang sama dengan `fireInterval()`, di mode tunggal tetap `fireInterval()`; isi ulang pertama tetap `interval - SLIDE_TICKS - SALVO_HOLD`. `launch`: bila `shrapnel_ticks` > 0 → `rocket.shrapnel(...)` dengan damage × `damageScale`. `explode`: `StaticFields.start(server, at, field, this::affects)` memakai aturan yang tidak bergantung pada entity roket yang sudah dibuang (snapshot turret + controller).
- [ ] **Step 5: Data, item, resep, riset, lang** — angka di Global Constraints; ability Mk2 = teks Mk1 + shrapnel (angka dari `abilityArgs`); rename Mk1.
- [ ] **Step 6: Tampilan** — bone `mk2_*` sepola Mk2 lain; bone dan region UV lama sama dengan `git show HEAD:…`; `geo_check` 0. `ShrapnelEffects`: serpihan berpijar terlempar dari pusat, menancap, meredup dalam `ticks`, cincin tepi oranye yang jelas (pola cincin `ThunderEffects`), ≤ 40 partikel per area.
- [ ] **Step 7: Jalankan** — `./gradlew build --offline -q && ./gradlew runGameTestServer --offline` → semua lolos (termasuk `rocketSalvoFiresFourTogetherThenReloadsAll` dan `ThunderheadTests`). **Checkpoint.**

---

### Task 2: Render blockout Mk3 (untuk persetujuan user)

**Files:** Create `build/design-refs/cluster_battery_blockout.py` (pola `thunderhead_blockout.py`), render `build/design-refs/cluster_battery_blockout.png` (4 arah + skala pemain).

- [ ] **Step 1:** Baterai di atas Large Base 2x2: dua pasang tabung raksasa bertumpuk pada rangka yang bisa mendongak, hulu ledak besar terlihat di mulut tabung, bahasa desain Salvo Pod (gunmetal + glow oranye), jelas berbeda dari Hydra Missile Pod (12 tabung kecil).
- [ ] **Step 2:** Kirim render ke user dengan 1–2 kalimat; **jangan menunggu**, lanjut Task 3. Ledger: `Task 2: blockout dikirim`.

---

### Task 3: Cluster Battery server

**Files:**
- Create: `weapon/types/ClusterBatteryWeapon.java`, `projectile/ClusterRocketEntity.java`, `network/ClusterSplit.java`, `data/bastion/turret_weapons/cluster_battery.json`, test `gametest/ClusterBatteryTests.java`
- Modify: `network/TurretImpactEvent.java` (`BOMBLET_BLAST` = 16), `network/TurretEvents.java` (jenis `ClusterSplit`), `registry/BastionEntities.java` (`TURRET_CLUSTER_ROCKET`), `registry/BastionWeaponTypes.java`, `BastionItems.java` (item, `PARTS`, `upgrades`), `TurretStatsConfig.java`, `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang, `client/BastionClient.java` (renderer sementara: `RocketRenderer`)

**Interfaces:**
- Consumes: `MortarWeapon.grounded`, `LineOfSight.clear`, `Bullets.create/launch`, `BastionExplosion.detonate`, `turret.hits(LivingEntity, UUID)`, `turret.shooter()`.
- Produces: `record ClusterBatteryWeapon.Volley(Vec3 centre, double height, double spread, List<Vec3> splits, List<Vec3> velocities, int ticks)`; `static Volley plan(TurretBaseBlockEntity turret, WeaponData data, Vec3 centre, double range)` (null = tidak bisa ditembak); `static List<Vec3> pattern(Vec3 centre, double spread, int count, RandomSource random)`; `static List<LivingEntity> densest(List<LivingEntity> candidates, double radius)`. `ClusterSplit(Vec3 at, float[] speeds, int[] bullets, Vec3[] ends)` S→C.

- [ ] **Step 1: Test gagal** (`ClusterBatteryTests`)

```java
clusterNeedsTheLargeBase;                 // large menerima, kecil dan fortress menolak
clusterFiresFourRocketsThatSplitTwelveUp; // langit terbuka: 4 ClusterRocketEntity di tick yang sama; pecah 12 (±0.5) di atas pusat; tepat 24 BOMBLET_BLAST
clusterCoversItsAreaEvenly;               // pattern(…, 10, 24), 50 seed: tidak ada titik dalam radius 9 yang > 3.5 dari titik jatuh terdekat
clusterBombDealsItsDamage;                // satu bom di kaki husk: ≤ 32 dan > 20; 4 blok jauhnya: 0
clusterStacksWithoutACap;                 // atap 5 blok, husk 1000 HP di pusat: total damage satu salvo > 64
clusterSplitsLowerUnderARoof;             // atap 8 blok: pecah di 7 (±0.5), semua titik jatuh dalam 10*7/12+1, atap utuh
clusterRefusesTooLittleRoom;              // ruang 3 blok: tidak menembak dalam 200 tick, ammo utuh
clusterFiresOverAWall;                    // tembok 6 blok antara turret dan target: tetap menembak, tembok utuh
clusterRefusesABlockedPath;               // target di ruang tertutup beratap 8 blok: tidak menembak
clusterPicksTheDensestCrowd;              // 2 husk di 15 blok, 6 husk di 30 blok: pusat di kerumunan 6
secondBatteryTakesAnotherCrowd;           // dua battery, dua kerumunan (6 dan 4): salvo kedua ke kerumunan 4 selama yang pertama di udara
clusterNeverAimsAtFlyers;                 // phantom sendirian: tidak menembak
clusterBombsHitWhatTheyPass;              // phantom 6 blok di atas kerumunan: ikut terluka
clusterSparesNonTargets;                  // villager di tengah kerumunan: darah penuh; semua blok utuh, tidak ada api
clusterWaitsForFourRockets; clusterCyclesEvery160Ticks;
aParentHittingABlockSplitsThere; clusterFinishesAfterItsTurretIsGone;
densestCrowdIsCheapForHundreds;           // densest(400 mob) < 8 × densest(100 mob), interleaved, best of N
manualClusterStrikesTheCrosshair;         // Overwatch: pusat = titik crosshair; titik dengan ruang < 4 blok ditolak, ammo utuh
assemblerMakesTheClusterBattery; clusterAbilityNamesItsNumbers; clusterSplitSurvivesTheWire;
```

- [ ] **Step 2: Jalankan, pastikan gagal.**
- [ ] **Step 3: `plan()`** — tinggi = `min(split_height, jarak bebas ke atas dari pusat − 1)`; < `min_split_height` → null. `spread = spread_radius × tinggi / split_height`. 4 titik pecah pada ±spread/2 (x, z), setinggi itu; titik yang di dalam blok atau tidak terlihat dari titik pusat → titik pusat. Jalur: lengkungan dengan waktu terbang `T`, `v = (d + ½·g·T²·ŷ) / T`; coba `T` dari panjang ke pendek, cek ruas per 2 tick dengan `LineOfSight.clear`; semua roket memakai `T` yang sama; tidak ada yang bebas → null. Hasil per target di-cache seperti `MortarWeapon.sight` (`ARC_RECHECK`).
- [ ] **Step 4: `ClusterBatteryWeapon`** — `canTarget` = grounded + `min_range`; `rank` = `densest` (hitung lewat grid sel = radius, periksa 3×3 sel; seri → total darah), pusat dalam `spread` dari titik pecah `ClusterRocketEntity` yang masih terbang ditaruh terakhir; `sight` = kaki target bila `plan` ada; `aimPoint`/`manualAim` = arah `velocities` rata-rata; `outOfAmmo` = kurang dari `ammo_per_shot`. `onFire`: 4 `ClusterRocketEntity` dari 4 mulut tabung, `ShotReport.send` sekali.
- [ ] **Step 5: `ClusterRocketEntity`** — terbang menurut `velocity` + `g` selama `T` tick; di akhir atau saat kena blok → pecah: 6 titik `pattern` terdekat ke titik pecahnya (dibagi sekali saat menembak, jadi 24 titik terpakai tepat sekali), `Bullets.create` ke tiap titik dengan kecepatan 1,0–1,6 blok/tick (menyebar ledakan ±8 tick), `pierce` 0, jangkauan = jarak + 6; kirim `ClusterSplit`. `Hit`: `hit`/`blocked`/`expired` → `BastionExplosion.detonate(…, 3.5, 32 × damageScale, 0.3, aturan snapshot)` + `BOMBLET_BLAST`. Tidak disimpan ke world.
- [ ] **Step 6: Data, item, resep, riset, lang** — sepola Mk3 Large lain; ability menyebut 24 bom, tinggi pecah yang menyesuaikan atap, 4 Rockets per salvo.
- [ ] **Step 7: Jalankan** — build + GameTest → semua lolos. **Checkpoint.**

---

### Task 4: Model, efek, suara Mk3

**Gate:** user sudah menyetujui render Task 2 (kalau belum, tanya sekali lalu tunggu).

**Files:**
- Modify: `tools/blockout/design_weapons.py` (`def cluster_battery(path)`), `gen_textures.py`, `fit_item_display.py`; `animations/cluster_battery_turret.animation.json` (`deploy`, `idle`, `fire`, `reload`, `held_idle`, `no_ammo`); geo/tekstur entity roket induk; `client/ClientPacketHandler.java`, `client/RocketEffects.java`, `client/vfx/WeaponFx.java`, `VfxPresets`, `registry/BastionSounds.java`, `sounds.json`, `tools/cut_sfx.py` (`cluster_sfx()`), `docs/SOUND_SHEET.md`
- Create: `client/ClusterEffects.java`

- [ ] **Step 1: Model** dari blockout; 4 mulut tabung di kode = bone `muzzle_0..3` di geo (skrip scratch, selisih < 0,05); `pivot_height`/`muzzle_length` disesuaikan; `geo_check` 0; `geo_render` 4 arah.
- [ ] **Step 2: Efek** — roket induk besar + jejak asap; pecah = kilat + 6 bom bercahaya (tracer dari `ClusterSplit`, dihentikan `BulletImpact`); `BOMBLET_BLAST` = ledakan roket versi kecil tanpa dynamic light; budget di Global Constraints. HUD Overwatch menggambar busur dari `plan()` bila cocok dengan jalur Mortar yang ada, kalau tidak: catat ruling.
- [ ] **Step 3: Suara** — `cluster.fire` (peluncuran berat), `cluster.split`, `cluster.bomblet` (2–3 variasi), `cluster.tail`. QC earshot (`sfx check`, `measure`, `describe`/`realness`, `ab` vs `rocket.explode`); angka di SOUND_SHEET; `build/sfx-sheets/062_cluster_schedule.wav`.
- [ ] **Step 4: Jalankan** — build + GameTest lolos (`clusterSoundsAreRegistered`). **Checkpoint.**

---

### Task 5: Uji beban, showcase, dokumen, verifikasi akhir

**Files:** `src/dev/java/dev/bastion/dev/UpgradesShowcase.java` (+ Salvo Pod Mk2, Cluster Battery dengan kerumunan zombie), `docs/TESTING.md`, `docs/HANDOFF.md` §0, `docs/release/UPLOAD.md` (changelog 0.6.2), `docs/release/DESCRIPTION.md` (+ `.curseforge.html`) bila perlu, `docs/TURRET_ROSTER.md`, `docs/PLAN.md` §8 (ringkasan), ledger, spec (status dibangun)

- [ ] **Step 1: Uji beban** (server, tanpa client) — 0, 1, lalu 5 Cluster Battery melawan 300 zombie: catat MSPT rata-rata dan terburuk. Expected: tidak ada "Can't keep up!"; angka masuk ledger dan HANDOFF.
- [ ] **Step 2: Showcase** disiapkan; user yang menjalankan `-Pshowcase=upgrades` (client tidak dibuka otomatis).
- [ ] **Step 3: Dokumen** — TESTING (Mk2, shrapnel, Mk3 di lapangan/bawah atap/lewat tembok/Nether, Overwatch, 3 vs 4 Rockets, Codex/JEI, config, suara), changelog, HANDOFF, ROSTER.
- [ ] **Step 4: Verifikasi akhir** — `./gradlew build --offline && ./gradlew runGameTestServer --offline && ~/miniforge3/bin/python3 tools/geo_check.py && ~/miniforge3/bin/python3 tools/sync_bbmodel.py --check` → sukses, semua lolos, `total: 0`, in sync. Review akhir **Opus 5.6 xhigh** (read-only, file batch ini + ledger + spec + Review Focus), perbaiki semua temuan termasuk minor, suite penuh lagi, checklist tes manual untuk user. Commit menunggu user.
