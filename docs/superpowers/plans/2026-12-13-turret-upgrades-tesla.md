# Upgrade turret Mk2/Mk3 (Tesla Coil) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Tesla Coil Mk1 → Tesla Coil Mk2 (Large, 8 petir, 20 blok, Static Shock stun 0,3 dtk) → Thunderhead Obelisk (Mk3, Fortress 3x3: 5 petir custom dari langit ke target darat, bisa terhalang musuh terbang, Static Field yang men-stun berkedip).

**Architecture:** Stun = tracker server baru `TurretStun` (pola `TurretBurn`) + `StunSync` ke klien. Mk2 = JSON baru bertipe `bastion:tesla` + param `stun_ticks`, geo Mk1 + bone `mk2_*`. Thunderhead = tipe `bastion:thunderhead`: loop turret biasa (charge → `onFire` membayar FE dan menjadwalkan 5 sambaran di `WeaponState`), sambaran dijalankan dari `tick()` tiap `strike_interval`, `busy()` true selama masih ada sambaran. Static Field = kelas saudara `StaticFields` (pola `FirePatches`, tetapi lingkaran, hanya target sah, pulse ber-cap per mob). Klien: jenis baru di `TurretImpactEvent` untuk sambaran dan field.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (`~/miniforge3/bin/python3`, `tools/`), earshot (suara).

**Spec:** `docs/superpowers/specs/2026-12-13-turret-upgrades-tesla-design.md` (disetujui user 2026-12-13 14:14). Pola plan: `docs/superpowers/plans/2026-12-12-turret-upgrades-anti-air.md` (Mk3 di Fortress), `2026-10-23-javelin-missile.md` (langit terbuka, Overwatch titik).

## Global Constraints

- Rilis 0.6.1 (usulan; `mod_version` di-bump saat user minta commit). 0.6.0 sudah rilis dengan `PROTOCOL` "15" → **"16"** ("16 (0.6.1): StunSync, thunder/field impact kinds").
- Id item: `tesla_turret_mk2`, `thunderhead_turret`; part `thunderhead_spire`, `thunderhead_uplink`. Id weapon: `tesla_mk2`, `thunderhead`. Tipe baru `bastion:thunderhead`.
- Nama (en_us dan id_id sama, aturan naming overhaul): "Tesla Coil Mk2", "Thunderhead Obelisk", part "Storm Spire", "Ion Uplink"; Mk1 jadi **"Tesla Coil Mk1"** (lang + `TurretStatsConfig.NAMES` + `NamingTests`; baris "Formerly: Tesla Coil Turret" tetap).
- Angka Mk2 (spec 6.2): damage 10, range **20**, `bolts` **8**, `bolts_per_target` **3**, `stun_ticks` **6**, `energy_per_shot` **4800**; sisanya = `tesla.json`. Mk1: + `stun_ticks` 0, selain itu tidak berubah.
- Angka Thunderhead (spec 6.3): range **32**, `charge_ticks` **40**, `fire_interval` **120**, `strikes` **5**, `strike_interval` **4**, damage **24**, `blast_radius` **3**, `blast_edge_damage` **12**, `stun_ticks` **6**, `static_radius` **2.5**, `static_ticks` **60**, `static_pulse_ticks` **10**, `static_damage` **2** (Ruling: `field_*` was taken by the Ion Rifle), `energy_per_shot` **15000**, `energy_capacity` **60000**, `max_input` **4000**, `strike_height` **40**, `manual_scatter` **1.5**, `turn_speed` 0, `energy_color` = Tesla `#86A8FF`.
- Stun: boss (`Tags.EntityTypes.BOSSES`) tidak pernah; tidak memperpanjang stun yang sedang jalan; kebal **20 tick** setelah habis (`BastionConfig` server `stunImmunityTicks`, 0..200).
- Semua damage/stun/field hanya ke **target sah** turret (`Bullets.validTargets`/filter turret); bukan target tidak pernah luka atau ter-stun. Tanpa api, tanpa `LightningBolt`, tanpa konversi mob.
- NO-VANILLA (PLAN §1); kode client hanya di package `client`; semua angka di JSON + `TurretStatsConfig` (`WEAPONS` setelah `"tesla"`, `NAMES`, `PARAMS` untuk param baru).
- `python3 tools/geo_check.py` → `total: 0`; model satu per satu (`cd tools/blockout && ~/miniforge3/bin/python3 gen_some.py <fn>:<geo>`); setelah `fit_item_display.py` pulihkan item model lain dari `build/resources/main/`; awas drift geo missile (memory).
- GameTest: jangan `.set()` config; ambang, bukan hitungan pas; tunggu multiblock terbentuk; uji langit terbuka di platform y 230 (pola `JavelinTests`); `disarm` di akhir.
- Suara: alur Hybrid SFX (CLAUDE.md); guntur organik → dari sampel (`sfx/tesla_coil_generated.wav`, potongan `sounds/tesla/*`, katalog earshot); QC earshot; user tetap mendengar sekali.
- Jangan jalankan dua run Gradle bersamaan. **Commit hanya kalau user minta.** Checkpoint = build/test lolos + baris ledger `.superpowers/sdd/2026-12-13-turret-upgrades-tesla/progress.md`.
- Model Thunderhead final hanya setelah user menyetujui render blockout (Task 2 → gate di Task 4).

## Review Focus

1. **Turret dimatikan, dihancurkan atau modul dicabut di tengah 5 sambaran** — sisa sambaran batal, tidak crash, tidak menyambar dari turret yang sudah hilang; field yang sudah ada tetap berjalan sampai habis. Dipaku: `thunderheadStopsStrikingWhenSwitchedOff` (Task 3).
2. **FE pas untuk satu siklus** (15000 tepat) — satu siklus 5 sambaran penuh lalu NO_AMMO; FE dibayar sekali di awal, bukan per sambaran. Dipaku: `thunderheadPaysOncePerCycle` (Task 3).
3. **Target mati sebelum gilirannya / semua target hilang** — sambaran berikut memilih ulang; tanpa target sisa sambaran batal. Dipaku: `thunderheadRepicksWhenItsTargetDies` (Task 3).
4. **Mk2 dan field men-stun mob yang sama berurutan** — aturan kebal 20 tick berlaku lintas sumber (Mk2, sambaran, field, beberapa turret). Dipaku: `stunImmunityCoversEverySource` (Task 1) + `overlappingFieldsPulseOnce` (Task 3).
5. **Overwatch ke titik beratap / di luar jangkauan** — ditolak seperti Javelin, tidak ada FE terpakai. Dipaku: `manualThunderheadRefusesRoofedPoints` (Task 3).

---

### Task 1: Stun + Tesla Coil Mk2

**Files:**
- Create: `turret/TurretStun.java`, `network/StunSync.java`, `client/StunEffects.java` (percikan biru, pola `BurnEffects`), `data/bastion/turret_weapons/tesla_mk2.json`, test `gametest/TeslaUpgradeTests.java` (pola `AntiAirUpgradeTests`)
- Modify: `weapon/types/TeslaWeapon.java` (stun per petir yang kena), `tesla.json` (+ `stun_ticks` 0), `config/BastionConfig.java` (`stunImmunityTicks`), `network/BastionNetwork.java` (StunSync, PROTOCOL "16"), `client/ClientPacketHandler.java`, `registry/BastionItems.java` (item setelah `TESLA_TURRET`, `upgrades`), `TurretStatsConfig.java` (`WEAPONS`, `NAMES` Mk1/Mk2, `PARAMS` `stun_ticks`), `ResearchTree.java` (`augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang en_us/id_id (nama Mk1/Mk2, ability Mk2), `NamingTests`
- Modify: `tools/blockout/design_weapons.py` (`tesla()`: bone `mk2_*` di akhir), `tools/gen_textures.py`, `tools/fit_item_display.py` (`"tesla_turret_mk2": "tesla_turret"`)

**Interfaces:**
- Produces: `public static boolean TurretStun.stun(LivingEntity e, int ticks)` (true bila stun baru berlaku; false untuk boss, sedang ter-stun, atau masih kebal); `public static boolean TurretStun.isStunned(LivingEntity)`; `public static boolean TurretStun.immune(LivingEntity)` (sedang dalam masa kebal). `StunSync(int entityId, int ticks)` S→C (0 = selesai). `BastionItems.TESLA_TURRET_MK2` (`WeaponModuleItem(…, Bastion.id("tesla_mk2"), BaseKind.LARGE, "tesla_turret")`); `upgrades(TESLA_TURRET) = [TESLA_TURRET_MK2]` (Task 3 menambah Mk3).

- [ ] **Step 1: Test gagal** (`TeslaUpgradeTests`)

```java
teslaMk2ReachesTwentyBlocks:   // husk di 18 blok: Mk2 mengenainya (10 per hit), Mk1 di posisi sama tidak pernah.
teslaMk2ThrowsEightBoltsThreePerTarget: // 4 husk: total 8 hit dalam satu tembakan; 1 husk sendirian: 3 hit per tembakan.
teslaMk2StunsWhatItHits:       // zombie berjalan ke villager: setelah kena, posisi horizontalnya tidak berubah (±0.05) selama 6 tick, villager tidak terluka selama stun.
stunnedCreeperDoesNotBlow:     // creeper menyala di sebelah pemain palsu: TurretStun.stun(creeper, 40) → getSwelling tidak naik selama 40 tick, tidak meledak.
bossesAreNeverStunned:         // wither: TurretStun.stun → false, isStunned false; Mk2 tetap memberi damage.
stunImmunityCoversEverySource: // stun 6 tick; tick 7..26 stun() → false; tick 27 → true. Stun saat masih ter-stun tidak memperpanjang.
teslaMk1DoesNotStun:           // Mk1 kena zombie → isStunned false.
moduleWorkstationMakesTeslaMk2; teslaMk2NeedsTheCoreResearchAndSharesTheMk1Model; stunSyncSurvivesTheWire;
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi.
- [ ] **Step 3: `TurretStun`** — `WeakHashMap<LivingEntity, Stun{ticks, immune}>`, server tick: selama ter-stun mob tidak bergerak horizontal (navigasi berhenti, `deltaMovement` x/z 0, gravitasi tetap), tidak menyerang (batalkan `LivingAttackEvent` yang sumbernya ter-stun, juga proyektilnya), creeper tidak menyala (pakai mixin bila perlu; proyek sudah memakai mixin). Saat habis → masa kebal `stunImmunityTicks`. Sinkron ke klien seperti `TurretBurn.sync`. Pemain: diserahkan ke builder (spec §8), minimal tidak crash.
- [ ] **Step 4: Mk2** — JSON (angka di Global Constraints), `TeslaWeapon.onFire`: petir yang memberi damage → `TurretStun.stun(target, stun_ticks)` bila > 0. Item, config, `gen_recipes.py` `MK2` (jalankan), riset, lang (ability Mk2: teks Mk1 + stun 0,3 dtk, boss kebal; angka dari `abilityArgs`), rename Mk1.
- [ ] **Step 5: Tampilan** — bone `mk2_*` (pelat armor + hazard band, sepola Mk2 lain) di akhir `tesla()`; `gen_some.py tesla:tesla_turret`, tekstur, `sync_bbmodel.py`, `fit_item_display.py`. Skrip scratch: bone non-`mk2_*` dan region UV lama sama dengan `git show HEAD:…`; `geo_check` 0. Klien: `StunEffects` percikan biru pada mob ter-stun (budget partikel).
- [ ] **Step 6: Jalankan** — `./gradlew build --offline -q && ./gradlew runGameTestServer --offline` → semua lolos (termasuk `teslaZapsFiveTargets`, `teslaLoneTargetTakesTwo`). **Checkpoint.**

---

### Task 2: Render blockout Thunderhead (untuk persetujuan user)

**Files:** Create `build/design-refs/thunderhead_blockout.py` (pola `aa_mk3_blockout.py`), render `build/design-refs/thunderhead_blockout.png` (4 arah + skala pemain).

- [ ] **Step 1:** Obelisk di atas Fortress 3x3 (`bounds` pola Javelin), tinggi total ±4 blok: kaki bersudut, badan meruncing dengan kumparan/pita glow, mahkota pemancar di puncak (titik asal sinyal ion = `pivot_height`). Bahasa desain Tesla Mk1 (toroid, kumparan tembaga).
- [ ] **Step 2:** Kirim render ke user dengan 1–2 kalimat; **jangan menunggu**, lanjut Task 3. Ledger: `Task 2: blockout dikirim`.

---

### Task 3: Thunderhead server (senjata, field, data, resep)

**Files:**
- Create: `weapon/types/ThunderheadWeapon.java`, `weapon/StaticFields.java`, `data/bastion/turret_weapons/thunderhead.json`, test `gametest/ThunderheadTests.java` (template/platform pola `JavelinTests`)
- Modify: `weapon/WeaponState.java` (`int strikesLeft, strikeTimer`; `Vec3 manualStrike` null), `network/TurretImpactEvent.java` (`THUNDER_STRIKE`, `STATIC_FIELD`), `registry/BastionWeaponTypes.java` (`THUNDERHEAD`), `BastionItems.java` (item setelah `TESLA_TURRET_MK2`, `PARTS`, `upgrades`), `TurretStatsConfig.java`, `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang

**Interfaces:**
- Consumes: `TurretStun.stun` (Task 1), `JavelinWeapon.openSky(Entity)`, `openSky(Level, BlockPos)`, `MortarWeapon.grounded`, `TargetSelector.findAll`, `Splash.around`, `Hitscan.trace`/`damage`, `Bullets.validTargets`.
- Produces: `ThunderheadWeapon.crownSeesSky(TurretBaseBlockEntity)` (puncak obelisk di bawah langit terbuka); `StaticFields.start(ServerLevel, Vec3 at, Field field, Predicate<Entity> canHit)`, `record Field(double radius, int ticks, int pulseTicks, float damage, int stunTicks)`, `StaticFields.active(ServerLevel)` (test).

- [ ] **Step 1: Test gagal** (`ThunderheadTests`)

```java
thunderheadNeedsTheFortress;                // fortress menerima, large/kecil menolak; kind FORTRESS.
thunderheadStrikesALoneTargetFiveTimes;     // 1 husk (1000 HP), langit terbuka: 5 hit 24 dalam satu siklus, jarak antar hit ≥ 3 tick.
thunderheadSpreadsOverAScatteredCrowd;      // 5 husk berjauhan: ≥ 2 husk berbeda kena dalam satu siklus.
thunderheadIgnoresRoofedAndFlyingTargets;   // husk di bawah atap + phantom sendirian: tidak ada hit dalam 200 tick.
thunderheadNeedsOpenSkyAboveItsCrown;       // blok di atas obelisk: state tidak menembak; blok dibuang → menembak.
aFlyerInTheColumnTakesTheStrike;            // phantom (target sah) 6 blok di atas husk: phantom kena 24, husk tidak kena dari sambaran itu, StaticFields.active == 0.
aBatInTheColumnDoesNotBlock;                // kelelawar di atas husk (bukan target): husk kena, kelelawar darah penuh, field muncul.
strikeBlastSparesNonTargets;                // villager 2 blok dari husk: tidak luka, tidak ter-stun; husk kedua 2 blok: kena blast antara 12 dan 24.
staticFieldStunsAndHurtsValidTargets;       // zombie di field: damage 2 per pulse, ter-stun 6 tick; sapi di field (bukan target) tidak luka; field hilang setelah 60 tick.
overlappingFieldsPulseOnce;                 // dua field di titik sama: zombie kena paling banyak 1 pulse per 10 tick.
noFireNoConversion;                         // rumput/kayu di sekitar titik sambaran: tidak ada blok api; creeper kena: tidak charged.
thunderheadPaysOncePerCycle;                // 15000 FE tepat: 5 sambaran lalu NO_AMMO.
thunderheadStopsStrikingWhenSwitchedOff;    // dimatikan setelah sambaran ke-2: tidak ada hit lagi; field yang ada tetap habis normal.
thunderheadRepicksWhenItsTargetDies;        // target di-kill() setelah sambaran 1, husk kedua ada: husk kedua kena; tanpa husk lain: tidak crash.
manualThunderheadStrikesTheCrosshair;       // Overwatch (pola manualJavelinDropsOnTheCrosshair): 5 sambaran dalam 1.5 blok dari titik.
manualThunderheadRefusesRoofedPoints;       // titik beratap / > 32 blok: tidak menembak, FE utuh.
assemblerMakesTheThunderhead; thunderheadAbilityNamesItsNumbers;
```

- [ ] **Step 2: Jalankan, pastikan gagal.**
- [ ] **Step 3: `StaticFields`** — pola `FirePatches` (posisi tanah lewat clip ke bawah, aktif per dimensi, tidak disimpan) tetapi lingkaran `radius`, tiap `pulseTicks`: entity yang `canHit` di dalamnya → damage (`TURRET_SHOCK`) + `TurretStun.stun`; cap per mob: `WeakHashMap<LivingEntity, Long>` pulse terakhir, lewati bila < `pulseTicks` lalu (lintas field). Predicate di-snapshot saat start, jadi field tetap jalan setelah turret hilang. Klien: `TurretImpactEvent.STATIC_FIELD`.
- [ ] **Step 4: `ThunderheadWeapon`** — `canTarget` = `grounded && openSky`; `sight` = `crownSeesSky ? target.position() : null` (tanpa garis pandang); `manualAim` pola Javelin (jangkauan + langit terbuka di titik + mahkota); `picksFeet` true. `onFire`: bayar FE (Tesla `cost`), `strikesLeft = strikes`, `strikeTimer = 0`, `manualStrike = context.manualPoint()`. `tick`: bila `strikesLeft > 0` dan turret aktif dan modul masih ini: saat `strikeTimer` habis jalankan satu sambaran, `strikeTimer = strike_interval`; dimatikan/modul dicabut → `strikesLeft = 0`. `busy` = `strikesLeft > 0`.
  Satu sambaran: target = acak dari `findAll(turret, stats, this, 64)` (atau titik manual + sebaran `manual_scatter`); tidak ada → `strikesLeft = 0`. Kolom: `Hitscan.trace` dari `target.position() + (0, strike_height, 0)` lurus ke bawah sampai kepala target, `canHit` = target sah yang tidak `grounded` → kena pertama (tertinggi) = penerima. Penerima: `Hitscan.damage` damage × `damageScale`, `TurretStun.stun`; blast `Splash.around(…, blast_radius, validTargets, penerima)` linear ke `blast_edge_damage` (pola Javelin); field hanya bila penerima = target darat. `TurretImpactEvent.THUNDER_STRIKE` (titik atas dan titik akhir).
- [ ] **Step 5: Data, item, resep, riset** — `thunderhead.json` (Global Constraints; `pivot_height` = mahkota dari blockout, disesuaikan di Task 4). Config (`PARAMS` baru: `strikes`, `strike_interval`, `strike_height`, `field_radius`, `field_ticks`, `field_pulse_ticks`, `field_damage`, `manual_scatter`; deskripsi satu kalimat, batas wajar). `MK3` di `gen_recipes.py`: part sepola part Mk3 lain (`LARGE_PART`), jalankan. `augment_core_mk3` membuka item + 2 part. Lang: nama, part, ability (langit terbuka, 5 sambaran, field yang men-stun; angka dari `abilityArgs`).
- [ ] **Step 6: Jalankan** — build + GameTest → semua lolos. **Checkpoint.**

---

### Task 4: Model Thunderhead, efek, suara

**Gate:** user sudah menyetujui render Task 2 (kalau belum, tanya sekali lalu tunggu).

**Files:**
- Modify: `tools/blockout/design_weapons.py` (`def thunderhead(path)` + baris bawah), `gen_textures.py`, `fit_item_display.py`; `assets/bastion/animations/thunderhead_turret.animation.json` (`deploy`, `idle`, `charge`, `held_idle`, `no_ammo`); `client/TeslaEffects.java` atau `client/ThunderEffects.java` baru (sinyal ion naik saat CHARGING, petir vertikal zig-zag tebal dari `strike_height`, kilat tanah + cincin kejut, cakram percikan field), `client/ClientPacketHandler.java`, `client/vfx/WeaponFx.java`, `registry/BastionSounds.java`, `sounds.json`, `sounds/thunderhead/*.ogg`, `tools/cut_sfx.py` (`thunderhead_sfx()`), `docs/SOUND_SHEET.md`
- Test: `ThunderheadTests` (`thunderheadSoundsAreRegistered`, `thunderImpactKindsSurviveTheWire`)

- [ ] **Step 1: Test gagal → model** dari blockout; `pivot_height` JSON = mahkota di geo (skrip scratch, selisih < 0,05); `geo_check` 0; `geo_render` 4 arah.
- [ ] **Step 2: Efek** — warna `energy_color`; partikel dan bunyi dalam budget (paling banyak satu bunyi sambaran per tick per turret).
- [ ] **Step 3: Suara** — `charge` (naik), `strike` (guntur dekat, hybrid dari sampel + sub punch), `strike_tail` (gemuruh jauh, attenuation 96), `field` (desis pelan, loop pendek). `earshot sfx check` clean, `measure`, `describe`/`realness`, `ab` vs `tesla.zap`; angka di SOUND_SHEET; `build/sfx-sheets/061_thunderhead_schedule.wav` (charge → 5 sambaran berjeda 4 tick → field).
- [ ] **Step 4: Jalankan** — build + GameTest lolos. **Checkpoint.**

---

### Task 5: Showcase, dokumen, verifikasi akhir

**Files:** `src/dev/java/dev/bastion/dev/UpgradesShowcase.java` (+ Tesla Mk2, Thunderhead di Fortress dengan kerumunan zombie + phantom di atasnya), `docs/TESTING.md`, `docs/HANDOFF.md` §0, `docs/release/UPLOAD.md` (changelog 0.6.1), `docs/release/DESCRIPTION.md` (+ `.curseforge.html`, satu baris di "And many more" bila perlu), `docs/TURRET_ROSTER.md`, ledger, spec (status dibangun)

- [ ] **Step 1: Showcase** (layar tidak terkunci) — `caffeinate -dimsu ./gradlew devClasses runClient --offline -Pshowcase=upgrades -PshowcaseWorld=showcase_fx`. Expected: bone Mk2 terlihat; Thunderhead charge → 5 petir dari langit, field biru di tanah, phantom di atas zombie menangkap petir.
- [ ] **Step 2: Dokumen** — TESTING (resep, Mk2 20 blok/8 petir/stun, boss kebal, Thunderhead hanya Fortress + langit terbuka, sambaran menumpuk/menyebar, phantom menghalangi, field berkedip, Overwatch, Codex/JEI, config, suara), changelog 0.6.1, HANDOFF, ROSTER.
- [ ] **Step 3: Verifikasi akhir** — `./gradlew build --offline && ./gradlew runGameTestServer --offline && ~/miniforge3/bin/python3 tools/geo_check.py && ~/miniforge3/bin/python3 tools/sync_bbmodel.py --check` → sukses, semua lolos, `total: 0`, in sync. Review akhir **Opus 5.5 xhigh** (read-only, file batch ini + ledger + spec + Review Focus), perbaiki semua temuan termasuk minor, suite penuh lagi, checklist tes manual untuk user. Commit menunggu user.
