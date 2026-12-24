# Overhaul plasma bagian 1 (jalur Plasma Repeater) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Plasma Repeater Mk1 menumpuk debuff Superheated; Plasma Repeater Mk2 (1x1) menumpuk lebih tinggi dan memperlambat; Hyperion Plasma Array (Mk3, Large 2x2) meledakkan tumpukan itu berantai (Plasma Meltdown).

**Architecture:** `turret/Superheat` = debuff di server (pola `TurretStun`): map, modifier armor dan speed, bonus damage di `LivingHurtEvent`, sync ke client. Ketiga turret memakai `PlasmaRepeaterWeapon`; Hyperion = subclass yang juga memicu `weapon/Meltdown`, antrean ledakan tertunda dengan batas per tick. Klien menggambar ulang mob yang panas dengan tekstur retakan plasma lewat jalur gambar `VfxManager`.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Mixin (sudah ada), Python 3 (`~/miniforge3/bin/python3`, `tools/`), earshot.

**Spec:** `docs/superpowers/specs/2026-12-23-plasma-repeater-overhaul-design.md` (disetujui user 2026-12-23 23:48). Pola plan dan daftar file per turret baru: `2026-12-22-turret-upgrades-salvo-pod.md`.

## Global Constraints

- **Task 2 dan seterusnya baru dimulai setelah 0.6.2 di-commit user** (dua versi tidak tercampur). Task 1 hanya menulis di `build/`, boleh lebih dulu.
- `PROTOCOL` "17" → **"18"** ("18 (0.6.3): SuperheatSync, MeltdownBurst"). Nomor versi diputuskan saat user minta commit.
- Id item: `plasma_repeater_turret_mk2`, `hyperion_array_turret`; part `hyperion_barrels`, `hyperion_core`. Id weapon: `plasma_repeater_mk2` (tipe `bastion:plasma_repeater`), `hyperion_array` (tipe baru `bastion:hyperion_array`).
- Nama (en_us dan id_id sama): "Plasma Repeater Mk2", "Hyperion Plasma Array", part "Hyperion Barrel Array", "Cascade Core"; Mk1 jadi **"Plasma Repeater Mk1"** (lang, `TurretStatsConfig.NAMES`, `NamingTests`; baris "Formerly" tetap).
- Config server (`BastionConfig`, di sebelah `stunImmunityTicks`): `superheatArmorPerStack` **0.08**, `superheatMaxArmorLoss` **0.6**, `superheatDamagePerStack` **0.05**, `superheatTicks` **100**, `superheatSlowStacks` **3**, `superheatHeavySlowStacks` **6**.
- Param Mk1 (tambahan saja, angka lama tetap): `superheat_cap` **5**, `superheat_slows` **0**.
- Mk2 = angka Mk1 kecuali damage **7**, `splash_damage` **4**, `superheat_cap` **8**, `superheat_slows` **1**.
- Hyperion: range **32**, damage **7**, `fire_interval` **2**, `splash_damage` **4**, `splash_radius` **1.2**, `bolt_speed` **2.0**, `ammo_per_shot` **0.05**, `heat_per_shot` **2**, `heat_dissipation_per_second` **8**, `max_heat` **100**, `overheat_ticks` **80**, `superheat_cap` **8**, `superheat_slows` **1**, `meltdown_damage` **8**, `meltdown_radius` **2.5**, `meltdown_delay` **4**, `meltdown_spread_stacks` **3**, `meltdown_spread_targets` **2**, `meltdown_death_stacks` **3**, `molten_ticks` **40**; `energy_color` `#3DFF6E`.
- Slowness I/II = −15% / −30% kecepatan lewat modifier sendiri, tanpa MobEffect.
- Paling banyak **8 Meltdown per tick** per dimensi, **4** bunyi Meltdown per 10 tick. Partikel global 1.500 dan dynamic light 24 tetap; Meltdown tidak menyalakan dynamic light.
- Tidak ada area di tanah, api, knockback, atau kerusakan blok. Bukan target sah tidak pernah terluka atau dapat stack.
- NO-VANILLA (PLAN §1); kode client hanya di package `client`; angka turret di JSON + `TurretStatsConfig` (`WEAPONS`, `NAMES`, `PARAMS`).
- Efek dan model dipoles sejak versi pertama, beda jelas dari turret lain (CLAUDE.md). Semua efek digambar lewat `VfxManager` (urutan tetap dengan Oculus/ImmediatelyFast).
- GameTest: jangan `.set()` config; ambang, bukan hitungan pas; `disarm` di akhir. Dua run Gradle tidak pernah bersamaan. Client tidak dibuka otomatis untuk user. **Commit hanya kalau user minta**; checkpoint = build/test lolos + baris ledger `.superpowers/sdd/2026-12-23-plasma-repeater-overhaul/progress.md`.
- Model Hyperion final hanya setelah user menyetujui render Task 1.

## Review Focus

1. **Mob mati, hilang, atau pindah dimensi saat Meltdown-nya menunggu 4 tick** — meledak di posisi terakhirnya atau batal bersih, tidak crash, tidak dua kali. Dipaku: `meltdownSurvivesItsMobVanishing` (Task 3).
2. **Mob dilepas dari dunia lalu dimuat lagi dengan modifier armor/speed** — tidak ada mob yang selamanya tanpa armor atau lambat. Dipaku: `superheatLeavesNothingBehind` (Task 2).
3. **Pemain memukul mob yang ditembaki plasma** — damage masuk penuh, dan damage yang datang dari turret lain tidak berubah. Dipaku: `plasmaLeavesTheHurtCooldownAlone` (Task 2).
4. **Semua target sedang meleleh** — Hyperion tetap menembak dan tidak mencari target ulang setiap tick. Dipaku: `hyperionKeepsFiringAtALoneTarget` (Task 3).
5. **Pemain datang atau login saat mob sudah panas** — ia melihat pijarnya. Dipaku: `superheatReachesLateWatchers` (Task 2).

---

### Task 1: Render blockout Hyperion (untuk persetujuan user)

**Files:** Create `build/design-refs/hyperion_blockout.py` (pola `cluster_battery_blockout.py`), `build/design-refs/hyperion_blockout.png` (4 arah + pose mendongak + skala pemain).

- [ ] **Step 1:** Gatling plasma di Large Base 2x2: cincin laras tebal yang berputar mengelilingi ruang inti plasma bulat yang terlihat, coil penahan medan, sirip vent besar di samping. Bahasa desain Plasma Repeater (ruang bulat, hijau `#3DFF6E`), jelas beda dari Vulcan Autocannon (3 laras peluru) dan Plasma Cannon (turret tank).
- [ ] **Step 2:** Kirim render ke user. Ledger: `Task 1: blockout dikirim`.

---

### Task 2: Superheated, Mk1, dan Mk2 (server)

**Files:**
- Create: `turret/Superheat.java`, `network/SuperheatSync.java`, `mixin/LivingEntityAccessor.java` (+ `bastion.mixins.json`, daftar `mixins`), `data/bastion/turret_weapons/plasma_repeater_mk2.json`, test `gametest/SuperheatTests.java`
- Modify: `weapon/Hitscan.java`, `weapon/types/PlasmaRepeaterWeapon.java`, `plasma_repeater.json`, `config/BastionConfig.java`, `config/TurretStatsConfig.java`, `network/BastionNetwork.java`, `client/ClientPacketHandler.java`, `registry/BastionItems.java` (`upgrades(PLASMA_REPEATER_TURRET)`), `research/ResearchTree.java` (`augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang, `NamingTests`, `TurretStatsConfigTests`, `TurretSystemsTests` (daftar turret Coolant Loop)

**Interfaces — Produces:**
- `Superheat.add(LivingEntity e, int stacks, int cap, boolean slows)`: tidak melakukan apa-apa pada mob yang meleleh; tidak menurunkan stack di atas `cap`, tetapi memperbarui umurnya. Mob yang baru mati oleh hit itu tetap dicatat stack-nya sampai `Meltdown.check` membacanya; entri mob mati dibuang di akhir tick.
- `Superheat.stacks(LivingEntity)` → int; `Superheat.molten(LivingEntity)` → boolean; `Superheat.melt(LivingEntity e, int ticks)`: stack habis, efek penuh 8 stack selama `ticks`.
- `Hitscan.aside(Entity target, Runnable hits)`: menjalankan `hits`, lalu mengembalikan `invulnerableTime` dan `lastHurt` target.
- `SuperheatSync(int entityId, int stacks, int ticks, boolean molten)` S→C.
- `protected void PlasmaRepeaterWeapon.heat(FireContext context, LivingEntity target, Predicate<Entity> canHit)`: dipanggil untuk tiap target yang kena (langsung atau splash) setelah damage-nya, juga bila target mati oleh hit itu.

- [ ] **Step 1: Test gagal** (`SuperheatTests`)

```java
repeaterStacksToFive;                 // Mk1, husk 1000 HP: stacks 5, tidak pernah 6
superheatMeltsArmor;                  // armor 20, 5 stack: nilai atribut 12 (±0.01); 8 stack: 8 (60%, bukan 64%)
superheatRaisesEveryDamage;           // generic 10 pada 5 stack: LivingHurtEvent 12.5; 8 stack: 14; /kill tidak diubah
superheatEndsTogether;                // 100 tick setelah hit terakhir: 0 stack, armor kembali 20; hit di tick 90 memperpanjang
mk1NeverSlows; mk2SlowsAtThreeAndSix; // kecepatan × 1; × 0.85 di 3 stack, × 0.70 di 6
mk2StacksToEightAndHitsHarder;        // 7 damage langsung, 4 splash, 8 stack
mk1LeavesHigherStacksAlone;           // mob 8 stack kena Mk1: tetap 8, umur diperbarui
splashHeatsNeighboursButNotVillagers; // tetangga 1 stack; villager 0 stack, darah penuh
plasmaLeavesTheHurtCooldownAlone;     // mob ditembaki tiap 5 tick: pukulan 7 dari pemain = 7 × bonus stack; setelah pukulan 10, pukulan 7 berikutnya di dalam jeda tetap tertahan
superheatLeavesNothingBehind;         // simpan dan muat mob panas lewat NBT: tanpa modifier Bastion
bossesHeatToo;                        // wither (NoAI): armor turun dan damage naik
superheatReachesLateWatchers;         // StartTracking mengirim SuperheatSync dengan stack sekarang
superheatSyncSurvivesTheWire; moduleWorkstationMakesPlasmaRepeaterMk2; plasmaRepeaterMk2NeedsTheCoreResearchAndSharesTheMk1Model;
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi.
- [ ] **Step 3: `Superheat`** — `WeakHashMap` seperti `TurretStun`, modifier transient `ARMOR` dan `MOVEMENT_SPEED` (`MULTIPLY_TOTAL`, UUID tetap) diganti hanya saat jumlah stack berubah; keluar langsung bila map kosong. Bonus di `LivingHurtEvent` (kecuali `DamageTypeTags.BYPASSES_INVULNERABILITY`). Sync saat stack atau keadaan berubah, atau umur di client akan habis >20 tick lebih cepat.
- [ ] **Step 4: `Hitscan.aside`** — `lastHurt` lewat `LivingEntityAccessor` (`@Accessor`). Dipakai `PlasmaRepeaterWeapon.bolt` untuk hit langsung dan splash; pemanggil lain tidak berubah.
- [ ] **Step 5: Repeater dan data Mk2** — `bolt` memanggil `heat` per target; `heat` = `Superheat.add(target, 1, superheat_cap, superheat_slows > 0)`. Item, resep, riset, lang; ability menyebut stack, armor, dan bonus dari data dan config.
- [ ] **Step 6: Jalankan** — `./gradlew build --offline -q && ./gradlew runGameTestServer --offline` → semua lolos. **Checkpoint.**

---

### Task 3: Hyperion dan Plasma Meltdown (server)

**Files:**
- Create: `weapon/types/HyperionArrayWeapon.java` (`extends PlasmaRepeaterWeapon`), `weapon/Meltdown.java`, `network/MeltdownBurst.java`, `data/bastion/turret_weapons/hyperion_array.json`, test `gametest/HyperionTests.java`
- Modify: `network/BastionNetwork.java`, `client/ClientPacketHandler.java`, `registry/BastionWeaponTypes.java`, `BastionItems.java` (item Large, `PARTS`, `upgrades`), `TurretStatsConfig.java`, `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang, `TurretSystemsTests`

**Interfaces:**
- Consumes: `Superheat.*`, `Hitscan.aside`, `Splash.around`, `Bullets.filtered`, `TurretBaseBlockEntity.retarget()`, `WeaponType.rank`.
- Produces: `record Meltdown.Rule(float damage, double radius, int delay, int spreadStacks, int spreadTargets, int deathStacks, int moltenTicks, int cap, int color)`; `Meltdown.check(LivingEntity mob, Rule rule, Predicate<Entity> canHit, DamageSource source)`: menjadwalkan ledakan bila mob hidup dengan `cap` stack atau mati dengan ≥ `deathStacks`, paling banyak sekali per mob. `MeltdownBurst(Vec3 at, float radius, int color, int[] infected)` S→C.

- [ ] **Step 1: Test gagal** (`HyperionTests`)

```java
hyperionNeedsTheLargeBase;
eightStacksMeltDownOnce;              // husk 1000 HP: satu MeltdownBurst 4 tick (±1) setelah stack ke-8; 0 stack sesudahnya
meltdownHurtsAllInReach;              // 5 husk dalam 2.5 blok: masing-masing 8 (sebelum bonus dan armor); husk 4 blok: 0
meltdownInfectsTheTwoNearest;         // tepat 2 terdekat +3 stack, yang ketiga 0
moltenKeepsTheFullDebuff;             // 40 tick: armor −60%, damage +40%, speed × 0.70, add() diabaikan; tick 45: semua hilang
dyingWithThreeStacksBursts;           // zombie 20 HP mati oleh bola ketiga: meledak; mati dengan 2 stack: tidak; dibunuh Mk2 dengan 3 stack: tidak
mk2StacksCountForHyperion;            // mob 8 stack dari Mk2: tidak meledak; satu bola Hyperion: meledak
chainRunsDownALineAndStops;           // 8 husk 1000 HP berjarak 2 blok, masing-masing 5 stack: urut, tiap mob paling banyak sekali, lalu antrean kosong
chainSparesNonTargets;                // villager di tengah barisan: darah penuh, 0 stack
atMostEightMeltdownsATick;            // 30 mob dipicu di tick yang sama: ≤ 8 per tick, semuanya meledak dalam 10 tick
meltdownSurvivesItsMobVanishing;      // discard() saat menunggu: tidak crash, antrean kosong
hyperionLeavesAMoltenTarget;          // dua husk: target pindah dalam 10 tick setelah yang pertama meleleh
hyperionKeepsFiringAtALoneTarget;     // satu husk meleleh: tembakan berlanjut, pencarian target ≤ 1 per 5 tick
hyperionVentsAfterEightSeconds;       // menembak terus: `TurretState.OVERHEAT` antara tick 140 dan 190, selama 80 tick
meltdownFinishesAfterItsTurretIsGone; meltdownBurstSurvivesTheWire; assemblerMakesTheHyperion; hyperionAbilityNamesItsNumbers;
```

- [ ] **Step 2: Jalankan, pastikan gagal.**
- [ ] **Step 3: `Meltdown`** — antrean per dimensi, diproses di `LevelTickEvent` END, 8 per tick, sisanya tetap di depan antrean. Saat meledak: `Splash.around` dari tengah badan (posisi terakhir bila mob hilang), damage lewat `Hitscan.aside` ke mob itu dan semua target, `Superheat.melt` untuk mob yang masih hidup, lalu 3 stack ke 2 terdekat yang tidak meleleh, lalu `check` untuk tiap target yang kena. Bersih saat server berhenti.
- [ ] **Step 4: `HyperionArrayWeapon`** — `heat` = `super.heat` + `Meltdown.check` (`meltdown_damage` × `damageScale`). `rank`: target meleleh di urutan terakhir, selain itu urutan filter. `tick`: target meleleh → `retarget()` saat ia mulai meleleh, lalu paling cepat tiap 5 tick; tidak saat dikendalikan Overwatch.
- [ ] **Step 5: Data, item, resep, riset, lang** — sepola Cluster Battery.
- [ ] **Step 6: Jalankan** — build + GameTest → semua lolos. **Checkpoint.**

---

### Task 4: Model, efek, suara

**Gate:** user sudah menyetujui render Task 1 (kalau belum, kerjakan Step 1–2 dulu).

**Files:**
- Create: `client/SuperheatEffects.java`, tekstur `textures/vfx/superheat_cracks.png`, `animations/hyperion_array_turret.animation.json` (`deploy`, `idle`, `fire`, `vent`, `held_idle`, `no_ammo`)
- Modify: `client/PlasmaEffects.java`, `client/vfx/VfxManager.java`, `client/render/BastionRenderTypes.java`, `client/vfx/WeaponFx.java`, `VfxPresets`, `client/ClientTurret.java` (vent dan pijar laras juga untuk `HYPERION_ARRAY`), `client/TurretFireEffects.java`, `registry/BastionSounds.java`, `sounds.json`, `tools/blockout/design_weapons.py` (bone `mk2_*` Repeater, `def hyperion_array(path)`), `gen_textures.py`, `fit_item_display.py`, `tools/cut_sfx.py`, `docs/SOUND_SHEET.md`

- [ ] **Step 1: Pijar Superheated** — setelah entity digambar, mob panas digambar sekali lagi lewat `EntityRenderDispatcher` dengan `MultiBufferSource` pembungkus yang mengganti tiap tipe gambar model dengan retakan plasma additive (UV dari posisi, seperti retakan blok vanilla), jadi mob GeckoLib dan mod lain ikut. Kerapatan dan terang naik per stack; putih-hijau di 8; putih-panas dengan tetesan saat meleleh, meredup 2 detik. Paling banyak **48** mob terdekat; sisanya hanya uap. Tekstur ≥ 128 px, tepi halus.
- [ ] **Step 2: Meltdown** — denyut ke dalam 2 tick, semburan plasma sampai batas radius dalam 6 tick, busur (`ArcRenderer`) ke tiap mob di `infected`. Tidak memakai bola plasma `BlastWaves.plasma` (milik Cannon) atau kubah Repulsor. Render offline dari kode asli (cara `plasma_mock.png`) → `build/design-refs/superheat_mock.png`: 1, 3, 5, 8 stack, meleleh, Meltdown, siang dan malam.
- [ ] **Step 3: Model** — Mk2: bone `mk2_*`, bone dan region UV lama tidak berubah. Hyperion dari blockout; `muzzle_0` cocok dengan `muzzle_length` (selisih < 0,05); `geo_check` `total: 0`; awas drift geo missile (memory); pulihkan item model lain setelah `fit_item_display.py`.
- [ ] **Step 4: Suara** — `hyperion.fire` (3 variasi), `hyperion.vent`, `meltdown.burst` (3 variasi), alur Hybrid SFX, QC earshot, angka di SOUND_SHEET, `build/sfx-sheets/063_hyperion_schedule.wav`.
- [ ] **Step 5: Jalankan** — build + GameTest lolos (`hyperionSoundsAreRegistered`). **Checkpoint.**

---

### Task 5: Uji beban, dokumen, review akhir

**Files:** `src/dev/java/dev/bastion/dev/UpgradesShowcase.java`, `StressShowcase.java` (adegan `hyperion`), `docs/TESTING.md`, `docs/HANDOFF.md`, `docs/release/UPLOAD.md`, `docs/release/DESCRIPTION.md` (+ `.curseforge.html`) bila perlu, `docs/TURRET_ROSTER.md`, `docs/PLAN.md` §8, spec (status dibangun), ledger

- [ ] **Step 1: Uji beban** — 0 lalu 5 Hyperion melawan 300 zombie: MSPT di server, FPS di client (`SPD/stress.sh`, dunia salinan). Expected: tanpa "Can't keep up!"; angka masuk ledger dan HANDOFF.
- [ ] **Step 2: Mod PC** — adegan yang sama dengan `-PwithRenderMods -PwithImmediatelyFast`: pijar dan Meltdown tampil sama seperti tanpa mod.
- [ ] **Step 3: Dokumen** — checklist tes di game di TESTING, changelog, ROSTER, HANDOFF.
- [ ] **Step 4: Review akhir** — agent Opus 5.6 xhigh (`model: "opus"`, `effort: "xhigh"`, tidak pernah Fable) atas seluruh perubahan; semua temuan diperbaiki, termasuk yang kecil.
- [ ] **Step 5: Verifikasi** — `./gradlew build --offline -q`, `./gradlew runGameTestServer --offline`, `tools/geo_check.py`, `tools/sync_bbmodel.py --check` → semua lolos, `total: 0`. Laporkan ke user; commit hanya bila diminta.
