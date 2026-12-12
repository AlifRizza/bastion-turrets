# Upgrade turret Mk2/Mk3 (Gun Turret) — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Gun Turret → Gun Turret Mk2 → Executioner (Mk3, Large Base) dengan sistem upgrade yang sudah ada; Executioner memberi ×3 pada target yang darahnya di bawah 30%.

**Architecture:** Mk2 = JSON baru bertipe `bastion:gun`, geo Mk1 + bone `mk2_*`. Executioner = tipe `bastion:executioner`, `ExecutionerWeapon extends GunWeapon`; `GunWeapon` mendapat satu hook `amount(...)` (damage satu hit: lock, headshot) yang Executioner kalikan dengan execute. Hit execute dikirim ke klien sebagai `TurretImpactEvent` jenis baru `EXECUTE` (efek merah + bunyi berat), tanpa paket baru.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 (`tools/`), earshot (suara).

**Spec:** `docs/superpowers/specs/2026-11-22-turret-upgrades-gun-design.md` (disetujui user 2026-11-28 20:51, termasuk angka usulan). Sistem dasar: `2026-11-21-turret-upgrades-mg-shotgun-design.md`; pola plan: `docs/superpowers/plans/2026-11-22-turret-upgrades-flamethrower-laser.md`.

## Global Constraints

- Masuk 0.6.0; `mod_version` tetap `0.5.2`; `PROTOCOL` tetap `"15"` (belum dirilis; jenis event baru tidak mengubah format kabel).
- Id item: `gun_turret_mk2`, `executioner_turret`; part `executioner_barrel`, `executioner_scope`. Id weapon (JSON): `gun_mk2`, `executioner`. Tipe baru: `bastion:executioner`.
- Nama en_us / id_id (sementara): "Gun Turret Mk2" / "Turret Senapan Mk2", "Executioner" / "Executioner"; part "Executioner Barrel" / "Laras Executioner", "Executioner Scope" / "Teropong Executioner".
- Angka (spec 7.1/7.2, semua di JSON): Gun Mk2 damage **10**, sisanya = `gun.json`. Executioner damage **14**, range **40**, `fire_interval` 12, `bullet_speed` **8**, `execute_threshold` **0.3**, `execute_multiplier` **3**, Precision Lock/headshot/`lead_accuracy` = Gun.
- Execute: darah target **di bawah** (strictly `<`) `execute_threshold × max health` saat peluru mengenainya → damage hit itu × `execute_multiplier`; ditumpuk dengan lock dan headshot (14 → 42; lock 63; lock + headshot 94,5); boss juga; per target yang dikenai (lock tetap hanya target pertama); multipart: darah induk.
- Gun Mk1 tidak berubah: `gun.json`, bone dan region UV geo Mk1, damage 7.
- Hanya target sah yang kena (`Bullets.validTargets`); NO-VANILLA (PLAN §1); kode client hanya di package `client`.
- `python3 tools/geo_check.py` → `total: 0`; model satu per satu (`cd tools/blockout && python3 gen_some.py <fn>:<geo>`).
- GameTest: jangan `.set()` config; ambang, bukan hitungan pas; `disarm` di akhir.
- Suara: alur Hybrid SFX (CLAUDE.md): dari take lokal, satu gain per take, QC earshot.
- **Commit hanya kalau user minta.** Checkpoint = build/test lolos + baris ledger.

## Review Focus

1. **Tepat di ambang** — darah tepat 30%: bukan execute. Dipaku: `executeStartsBelowTheThreshold` (Task 2).
2. **Peluru tembus (Penetrator)** — tiap target dinilai sendiri: husk sehat di depan 14, husk luka di belakang 42. Dipaku: `pierceJudgesEachTarget` (Task 2).
3. **Target tidak sah yang luka** — villager luka di garis tembak tidak pernah kena. Dipaku: `executionerSparesAWoundedVillager` (Task 2).
4. **Angka dari config** — override `execute_threshold`/`execute_multiplier` berlaku; husk berdarah 0 (0%) tetap dihitung execute. Max health 0 tidak mungkin terjadi (atribut MAX_HEALTH minimal 1), jadi tidak diuji. Dipaku: `executeReadsItsData` (Task 2).
5. **Multipart** — part (bukan LivingEntity) tidak mematikan execute: darah induk yang dibaca. Dipaku: `executeReadsTheParentsHealth` (Task 2).

---

### Task 1: Gun Turret Mk2

**Files:**
- Create: `src/main/resources/data/bastion/turret_weapons/gun_mk2.json`, test `src/main/java/dev/bastion/gametest/GunUpgradeTests.java` (pola `FlameLaserUpgradeTests`)
- Modify: `registry/BastionItems.java` (item tepat setelah `GUN_TURRET`, `upgrades`), `config/TurretStatsConfig.java` (`WEAPONS`, `NAMES`), `research/ResearchTree.java` (node `augment_core_mk2`), `tools/gen_recipes.py` (`MK2`), lang en_us/id_id, `gametest/TurretSystemsTests.java:400` (Penetrator: + `gun_mk2`)
- Modify: `tools/blockout/design_weapons.py` (`gun`: bone `mk2_*` di akhir), `tools/gen_textures.py` (`MODEL_MATERIALS`), `tools/fit_item_display.py` (`MODELS`)

**Interfaces:**
- Consumes: `WeaponModuleItem(Item.Properties, ResourceLocation, BaseKind, @Nullable String mk1Model)`, `UpgradeTests.stationMakes`, `MK2` di `gen_recipes.py`.
- Produces: `BastionItems.GUN_TURRET_MK2`; `upgrades(GUN_TURRET) = [GUN_TURRET_MK2]` (Task 2 menambah Mk3).

- [ ] **Step 1: Test gagal** (`GunUpgradeTests`)

```java
@GameTest(template = ARENA, timeoutTicks = 120) gunMk2HitsHarder:
  // base kecil + gun_turret_mk2 + 64 kinetic, husk diam di (9,2,3): dalam 100 tick ≥ 2 hit bernilai 10f (±1e-4),
  // setiap hit ∈ {10, 15, 22.5} (hit Precision Lock ×1,5 dan headshot ×1,5).
@GameTest(template = ARENA, timeoutTicks = 300) moduleWorkstationMakesGunMk2:
  // gun_turret + augment_core_mk2 → gun_turret_mk2 (UpgradeTests.stationMakes).
@GameTest gunMk2NeedsTheCoreResearchAndSharesTheMk1Model:
  // ResearchTree.unlocking(GUN_TURRET_MK2) memuat "augment_core_mk2"; GUN_TURRET_MK2.modelName() == "gun_turret", mk2() true,
  // kind STANDARD; GUN_TURRET.mk2() false; upgrades(GUN_TURRET).get(0) == GUN_TURRET_MK2.
```

- [ ] **Step 2: Jalankan, pastikan gagal** — `./gradlew runGameTestServer --offline` → FAIL kompilasi (`GUN_TURRET_MK2` belum ada).
- [ ] **Step 3: Data dan item** — JSON salin `gun.json`, `damage` 10. Item `Bastion.id("gun_mk2")`, `STANDARD`, `"gun_turret"`. Config `WEAPONS` sesudah `"gun"`, `NAMES` "Gun Turret Mk2". `gen_recipes.py` `MK2` + `"gun_turret_mk2": "gun_turret"`; jalankan. Node `augment_core_mk2` membuka `gun_turret_mk2`. Lang: nama, ability = teks Gun + "; heavier rounds" / "; peluru lebih berat". Penetrator test + `gun_mk2`.
- [ ] **Step 4: Tampilan Mk2** — di akhir `gun()` sebelum `k.write`: `mk2_armor` (pelat pipi di kedua sisi receiver di luar sideplate), `mk2_shroud` (selongsong lapis kedua di laras, di depan `collar`), `mk2_stripe` (pita hazard di `rcvrear`); tiap permukaan ≥ 0,1 px dari face Mk1 yang sejajar. Material `"armor"`/`"steel"`, stripe `"status"`. Run `cd tools/blockout && python3 gen_some.py gun:gun_turret && cd ../.. && python3 tools/gen_textures.py && python3 tools/sync_bbmodel.py && python3 tools/fit_item_display.py`; kembalikan item model lain yang hanya bergeser ≤ 0,06.
- [ ] **Step 5: Mk1 tidak berubah** — skrip scratch: tiap bone non-`mk2_*` di `gun_turret.geo.json` sama dengan `git show HEAD:<path>` (cubes, origin, size, uv) dan piksel region UV lama di `item/gun_turret.png` sama; `geo_check` → `total: 0`; `sync_bbmodel.py --check` in sync; `geo_render.py gun_turret` → bone Mk2 terlihat, laras/bore tidak tertutup.
- [ ] **Step 6: Jalankan** — `./gradlew build --offline -q && ./gradlew runGameTestServer --offline` → semua lolos. **Checkpoint.**

---

### Task 2: Executioner (server, model, data, resep)

**Files:**
- Create: `weapon/types/ExecutionerWeapon.java`, `data/bastion/turret_weapons/executioner.json`, `assets/bastion/animations/executioner_turret.animation.json`
- Modify: `weapon/types/GunWeapon.java` (hook `amount`), `registry/BastionWeaponTypes.java` (`EXECUTIONER`), `BastionItems.java` (item setelah `GUN_TURRET_MK2`, `PARTS`, `upgrades`), `TurretStatsConfig.java` (`WEAPONS`, `NAMES`, `PARAMS`), `ResearchTree.java` (`augment_core_mk3`), `tools/gen_recipes.py` (`MK3`), `assets/bastion/parts.json`, lang, `TurretSystemsTests.java:400` (+ `executioner`)
- Modify: `network/TurretImpactEvent.java` (`EXECUTE = 12`), `tools/blockout/design_weapons.py` (`executioner`), `gen_textures.py`, `fit_item_display.py`
- Test: `GunUpgradeTests.java`

**Interfaces:**
- Produces: `protected float GunWeapon.amount(WeaponData data, float damage, boolean lockedHit, EntityHitResult hit)` (Gun: damage × lock × headshot, perilaku lama); `static boolean ExecutionerWeapon.executes(Entity target, WeaponData data)`; `ExecutionerWeapon.amount` = super × `execute_multiplier` bila `executes`; `TurretImpactEvent.EXECUTE` (pos = titik kena, scale 1, source = id target); `BastionItems.EXECUTIONER_TURRET` (`Bastion.id("executioner")`, `LARGE`); `BastionWeaponTypes.EXECUTIONER`.

- [ ] **Step 1: Test gagal**

```java
@GameTest executionerNeedsTheLargeBase: // UpgradeTests.needsTheLargeBase(helper, EXECUTIONER_TURRET, GUN_TURRET_MK2)
@GameTest executeStacksWithLockAndHeadshot:
  // husk max 100: health 20 → amount(data, 14, false, hit badan) == 42; lock badan == 63; lock + hit di kepala == 94.5;
  // health 50 → 14; Gun Mk1 (GunWeapon) di health 20 → 7 (Gun tidak execute).
@GameTest executeStartsBelowTheThreshold: // health tepat 30 dari 100 → 14; 29.9 → 42.
@GameTest executeReadsItsData:
  // data.withOverrides(execute_threshold 0.5, execute_multiplier 2): health 40/100 → 28; max health 0 tidak NaN/crash.
@GameTest executeWorksOnBosses: // Wither (EntityType.WITHER.create) health 20% max → 42.
@GameTest executeReadsTheParentsHealth: // Hitscan.Hit(parent PartedZombie luka 20%, loc, part) → 42.
@GameTest(template = RANGE, timeoutTicks = 200) executionerTriplesOnAWoundedHusk:
  // large base + executioner + kinetic; husk max 1000 health 200 di 12 blok: ≥ 2 hit 42f, setiap hit ∈ {42, 63, 94.5}.
@GameTest(template = RANGE, timeoutTicks = 200) executionerHitsAHealthyHuskNormally:
  // husk 1000/1000: ≥ 2 hit 14f, setiap hit ∈ {14, 21, 31.5}.
@GameTest(template = RANGE, timeoutTicks = 200) executionerSparesAWoundedVillager:
  // villager health 20% di garis tembak di depan husk luka: villager tidak pernah menerima LivingHurtEvent, husk kena 42.
@GameTest(template = RANGE, timeoutTicks = 200) pierceJudgesEachTarget:
  // + Penetrator di slot modul; husk sehat (1000/1000) di depan, husk luka (1000, health 200) sebaris di belakang:
  // husk depan hanya ∈ {14, 21, 31.5}, husk belakang menerima 42 (tembus: bonus lock tak pernah ke husk belakang).
@GameTest(timeoutTicks = 400) assemblerMakesTheExecutioner:
  // gun_turret_mk2 + augment_core_mk3 + executioner_barrel + executioner_scope → executioner_turret.
@GameTest executionerAbilityNamesItsNumbers: // ability(): args dari data == ["30", "3"].
```

- [ ] **Step 2: Jalankan, pastikan gagal** — FAIL kompilasi.
- [ ] **Step 3: Hook Gun** — `GunWeapon.onFire` memanggil `amount(data, damage, lock && bullet.hits == 0, hit)`; isi lama pindah ke `amount`. Suite Gun lama harus tetap hijau.
- [ ] **Step 4: Executioner** — `executes(target, data)`: `target instanceof LivingEntity l && l.getHealth() < data.param("execute_threshold") * l.getMaxHealth()`. `ExecutionerWeapon.onFire` = Gun-nya; pada hit execute kirim `TurretImpactEvent(hit.getLocation(), EXECUTE, 1, Vec3.ZERO, target id)` via `BastionNetwork.sendNear` (cek execute sebelum damage). `abilityArgs` = `[round(threshold×100), fmt(multiplier)]`. JSON: Global Constraints + `energy_color` `#4FD8FF`, `bullet_color` `#FFB347` (amber Gun; merah `EXECUTE_RED` saat ditembakkan ke target di bawah ambang, user 2026-11-29 lewat flag `execute` di `TurretFireEvent`), `turn_speed` 7, `aim_tolerance` 1.2, `aim_lock_ticks` 3, pitch & `pivot_height`/`muzzle_length` dari model (Step 5). Config `PARAMS`: `execute_threshold` ("Share of max health (0 to 1) under which a hit executes.", 0, 1), `execute_multiplier` ("Damage multiplier of an execute hit.", 0, 100). Item, `upgrades(GUN_TURRET) = [Mk2, Executioner]`, `PARTS`, node `augment_core_mk3` membuka item + dua part. `gen_recipes.py` `MK3`: `"executioner_turret": ("gun_turret_mk2", {"executioner_barrel": ({"iron_block": 2, "iron_ingot": 4, "obsidian": 2}, LARGE_PART), "executioner_scope": ({"iron_block": 1, "spyglass": 2, "redstone": 4}, LARGE_PART)})`. Lang: nama, part, ability ("Precision Lock as the Gun's; Execute: a target under %s%% health takes x%s from each hit" / padanan id_id), subtitle.
- [ ] **Step 5: Model** — `executioner(path)` untuk Large Base (acuan `autocannon`, `EX_P` = 13): turntable + pedestal + dua lengan, receiver panjang berlapis, laras tunggal panjang dan tebal dengan muzzle brake besar, teropong panjang di atas (`sensor`/`glow_lens`), pita merah emissive. Bone sama nama dengan Gun (`body`, `body_frame`, `glow_strips`, `vent_l/r`, `sensor`, `glow_lens`, `barrel_0`, `glow_barrel`, `muzzle_brake`, `bore`, `muzzle_0`, `eject_0`). Animasi: salin `gun_turret.animation.json`, prefix `animation.executioner_turret.`. `parts.json`: `executioner_barrel` → barrel_0, glow_barrel, muzzle_brake, bore; `executioner_scope` → body, body_frame, glow_strips, vent_l, vent_r, sensor, glow_lens. Tekstur, `fit_item_display`, `gen_some.py executioner:executioner_turret`, `geo_check` → `total: 0`.
- [ ] **Step 6: Jalankan** — build + GameTest → semua lolos. **Checkpoint.**

---

### Task 3: Executioner di klien (efek, suara)

**Files:**
- Modify: `client/vfx/WeaponFx.java` (`EXECUTIONER`, `BY_TYPE`), `client/vfx/VfxPresets.java` (`EXECUTE_IMPACT`, `ALL`), `client/ClientPacketHandler.java` (`turretImpact`: `EXECUTE`), `registry/BastionSounds.java`, `assets/bastion/sounds.json`, `tools/cut_sfx.py` (`hybrid_060`), `docs/SOUND_SHEET.md`

**Interfaces:**
- Consumes: `TurretImpactEvent.EXECUTE` (Task 2).
- Produces: `BastionSounds.EXECUTIONER_FIRE` (`"executioner.fire"`), `EXECUTIONER_FIRE_TAIL` (`"executioner.fire_tail"`), `EXECUTIONER_EXECUTE` (`"executioner.execute"`); `VfxPresets.EXECUTE_IMPACT`.

- [ ] **Step 1: Efek** — `WeaponFx.EXECUTIONER` = Gun dengan tracer 0,11, `tracerSpeed` 14, recoil 75, casing, suara Executioner. `EXECUTE_IMPACT` (warna `#FF2A2A` dari event, bukan dari JSON): `GUN_LOCK_IMPACT` diperbesar (ring 3,4, 14 spark, ember) + `light(10, 4)`. `turretImpact` `EXECUTE`: play `EXECUTE_IMPACT` di pos + `EXECUTIONER_EXECUTE` (SoundSource.HOSTILE, 1.2). Budget light ≤ 24 tetap (1 light per hit execute, fire_interval 12).
- [ ] **Step 2: Suara (Hybrid SFX)** — `executioner/fire_{0..2}`: take `gun_fire.wav` (satu gain), turun ±3 semitone, + `sfx/earshot/sub_punch.wav` di bawah puncak, ekor `outdoor()`; `executioner/fire_tail_{0..1}`: `rifle_gun_tail.wav` turun & digelapkan; `executioner/execute`: transient `railgun_impact_generated.wav` dipendekkan dan dinaikkan + `sub_kick` (bunyi hantaman berat, ≤ 0,6 s). QC: `earshot sfx check` clean, `measure` (puncak 50 ms tembakan ±1,5 dB dari Gun), `match` "a heavy sniper rifle shot" / "a heavy bullet impact", `ab` melawan `gun/fire_0`. `sounds.json` + subtitle; SOUND_SHEET.
- [ ] **Step 3: Jalankan** — `./gradlew build --offline -q && ./gradlew devClasses --offline -q && ./gradlew runGameTestServer --offline` → semua lolos. **Checkpoint.**

---

### Task 4: Showcase, dokumen, verifikasi akhir

**Files:**
- Modify: `src/dev/java/dev/bastion/dev/UpgradesShowcase.java` (`weapons()` + Gun, Gun Mk2, Executioner = 16 slot; husk Executioner health 20% supaya execute terlihat)
- Modify: `docs/TESTING.md`, `docs/HANDOFF.md` §0, `docs/release/UPLOAD.md`, `docs/release/DESCRIPTION_UPDATE_0.6.0.md`, `docs/TURRET_ROSTER.md` (baris 33–34), spec (status disetujui)

- [ ] **Step 1: Showcase** (layar tidak terkunci: `ioreg -n Root -d1 -a | grep -c CGSSessionScreenIsLocked` = 0) — `./gradlew devClasses runClient --offline -Pshowcase=upgrades -PshowcaseWorld=showcase_fx`. Expected: bone Mk2 Gun terlihat, Executioner di Large Base, tracer lebih tebal, impact merah di husk luka.
- [ ] **Step 2: Dokumen** — TESTING bagian baru (resep, tampilan Mk2, angka 10, Executioner hanya Large Base, execute ×3 di bawah 30% termasuk boss, efek merah + bunyi berat, Overwatch, Codex/JEI, config, suara), changelog + teks store 0.6.0, HANDOFF §0 NOW, TURRET_ROSTER, SOUND_SHEET.
- [ ] **Step 3: Verifikasi akhir** — `./gradlew build --offline && ./gradlew runGameTestServer --offline && python3 tools/geo_check.py && python3 tools/sync_bbmodel.py --check` → build sukses, semua GameTest lolos, `total: 0`, in sync. Lalu review akhir Opus xhigh (subagent), perbaiki semua temuan termasuk minor, checklist tes manual untuk user. Commit menunggu user.
