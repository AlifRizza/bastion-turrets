# Flak Cannon buckshot + Anti-Air Turret — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Flak Cannon becomes explosive buckshot (12 pellets that each blow up small), and a new Anti-Air Turret (Large Base, flyers only, 4 barrels) joins 0.6.0.

**Architecture:** Flak = `Bullets` pellets like the Shotgun's, whose `Bullets.Hit` does direct damage and a small `Splash` blast where a pellet stops (mob or block); the air-burst code goes. Anti-Air = new `AntiAirWeapon` (lead bullets like the Gun) whose `canTarget` accepts flying mobs only, four muzzles in turn. Both use the existing client impact path (`WeaponFx` impact preset) for their hits.

**Tech Stack:** Forge 1.20.1 (47.4.26), GeckoLib 4.8.4, Java 17, Forge GameTest, Python 3 generators in `tools/`.

**Spec:** `docs/superpowers/specs/2026-11-21-turret-upgrades-mg-shotgun-design.md` (revision: 7.3, 7.8 and the lines marked "revisi")

## Global Constraints

- Same as the first plan (`2026-11-21-turret-upgrades-mg-shotgun.md`): `mod_version` stays 0.5.2; commit only when the user asks; generators run one function at a time (`gen_some.py` in the scratchpad; never the whole `design_weapons.py`, it rebuilds the hand-edited Missile Launcher); `geo_check` total 0; PLAN §1 NO-VANILLA, §9 client/server split.
- Ids: weapon `anti_air`, type `bastion:anti_air`, item `anti_air_turret`, parts `anti_air_barrels`, `anti_air_housing`, `anti_air_mount`; research node `anti_air` (Turret tab col 4 row 4, parent `shotgun`, requires `large_turret_base`, R3).
- Names en_us / id_id: "Anti-Air Turret" / "Turret Anti-Udara"; parts "Anti-Air Barrels/Housing/Mount" / "Laras/Rumah/Dudukan Anti-Udara".
- Flak numbers (spec 7.3): `pellets` 12, `spread` 8, `damage` 5, `blast_radius` 1.5, `blast_damage` 6, `fire_interval` 30, range 20, `bullet_speed` 4, `max_pitch` 60, `min_pitch` -10, ammo `bastion:ammo/scatter` 1 per shot.
- Anti-Air numbers (spec 7.8): `damage` 12, `fire_interval` 5.7, range 40, `spread` 0.4, `bullet_speed` 6, `lead_accuracy` 1, `turn_speed` 10, `min_pitch` -10, `max_pitch` 90, ammo `bastion:ammo/kinetic` 1 per shot.
- "Flying" (spec 7.8): not on the ground and not in water, and one of `FlyingMob`, `FlyingAnimal`, `Blaze`, `Vex`, `isNoGravity()`, or a player that `isFallFlying()` or `getAbilities().flying`.
- Ledger: the same workspace `.superpowers/sdd/2026-11-21-turret-upgrades-mg-shotgun/progress.md` (section "Revision"); the air-burst Flak is backed up in `airburst-flak-backup/` there.

## Review Focus

1. **Flak blast and friendlies**: a villager or tame wolf inside a pellet's blast radius next to a hostile target takes nothing; blocks stay. Pinned: `flakBlastSparesFriends` (Task 1).
2. **Anti-Air and the ground**: a jumping or knocked-up zombie, a blaze standing on a floor, a bee on a flower are never targets. Pinned: `antiAirIgnoresGroundMobs`, `antiAirSkipsAFlyerOnTheGround` (Task 2).
3. **Old config files**: `run/config/bastion-turrets.toml` (and a player's) still holds the air-burst keys `burst_*`/`shell_speed` and old defaults for `flak_cannon`; Forge must correct the file without crashing. Pinned: `runConfigLeavesEveryValueAtDefault` after the section is regenerated (Task 1).
4. **Overwatch with the Anti-Air**: a manual shot only locks flyers. By reading `ManualAim` (uses the type's filter) plus one test if it is cheap (Task 2).
5. **Particle budget**: 12 pellet blasts per Flak shot. The impact preset stays small (≤ 12 particles each) so a volley stays under the 120/s turret budget.

---

### Task 1: Flak Cannon becomes explosive buckshot

**Files:** `weapon/types/FlakCannonWeapon.java` (rewrite), `data/bastion/turret_weapons/flak_cannon.json`, `config/TurretStatsConfig.java` (drop `burst_cone`, `burst_distance`, `burst_reach`; `pellets` comment back to "Pellets per shot."), `network/TurretImpactEvent.java` (drop `FLAK_BURST`), `client/ClientPacketHandler.java` (drop its branch), `client/vfx/VfxPresets.java` (`FLAK_BURST` → `FLAK_PELLET_BLAST`, a small blast round the impact normal), `client/vfx/WeaponFx.java`, `registry/BastionSounds.java` + `sounds.json` + lang (drop `flak.burst`), `turret_modifiers/choke_module.json` (+ `bastion:flak_cannon`, then `gen_modifier_tiers.py`), `tools/blockout/design_weapons.py` (`flak_cannon` rewritten), `tools/gen_textures.py`, `assets/bastion/parts.json`, `animations/flak_cannon_turret.animation.json`, lang ability text, `run/config/bastion-turrets.toml` (delete the `[flak_cannon]` section; the mod rewrites it), tests in `UpgradeTests.java` and `TurretSystemsTests.java`.

**Interfaces:**
- Produces: `record FlakCannonWeapon.Blast(double radius, float damage)`; `static Bullets.Hit FlakCannonWeapon.pellet(ServerLevel level, float damage, Blast blast, Predicate<Entity> canHit, DamageSource source)` (public for the tests): `hit` = `Hitscan.damage(bullet, hit, source, damage)` then the blast at the hit point; `blocked` = the blast at `at`; `expired` = nothing. Blast = every `Splash.around(level, at, radius, canHit, null)` target takes `damage * (1 - 0.5 * distance / radius)` through `Hitscan.damage(target, source, amount)`.
- `onFire`: `pellets` directions `Hitscan.spread(direction, spread, random)`, `Bullets.fire(context, this, 0, directions, bullet_speed, pierce, Bullets.validTargets(...), pellet(level, stats.damage(), new Blast(blast_radius, blast_damage * stats.damageScale()), Bullets.filtered(...), turretShot))`; `aimPoint` leads with `bullet_speed`.

- [ ] **Step 1: Tests first.** In `UpgradeTests` delete the air-burst tests (`flakFragmentsHitAhead`, `flakOnlyBurstsForward`, `flakFuseLeadsAMovingTarget`, `flakShellBurstsOnAMob`, `flakShellBurstsOnceOnABlock`, `flakTargetDiesMidFlight`, `flakSparesWhatIsNotATarget`) and the `BURST`/`shell` helpers; rename `flakBurstsWhenItsFuseRunsOut` to `bulletsReportRunningOut` (the generic `expired` hook stays). Add:

```java
flakPelletHitsAndBlasts      // pellet(...) bullet at a sturdy husk (1000 hp): hurts include one 5 (direct) and one in [3, 6] (its blast)
flakPelletBlastsOnABlock     // pellet bullet into a stone block; husk 1 block beside the impact, off the path: hurt only by the blast (amount in [3, 6])
flakPelletFizzlesAtRange     // pellet bullet range 3 into open air, husk 1 block past the end: no hurt
flakBlastSparesFriends       // real Large Base + Flak + scatter shells (default filter); sturdy husk 10 blocks out; villager and tame wolf 1 block beside it, glass block beside it: husk hurt, villager/wolf never, glass intact (260 ticks)
flakFiresTwelvePellets       // real turret: Bullets.active(level) rises by 12 in the tick of the first shot
```

`TurretSystemsTests`: Choke `{shotgun, shotgun_mk2, flak_cannon}`, Penetrator adds `flak_cannon`.

- [ ] **Step 2: RED** — `./gradlew runGameTestServer --offline` → compile errors (`pellet`, `Blast` missing).
- [ ] **Step 3: Implement** the interfaces above and the data: `flak_cannon.json` with the Global Constraints numbers (`params`: `pellets`, `bullet_speed`, `blast_radius`, `blast_damage`, `lead_accuracy` 0.9); config, packet, VFX, sound and lang clean-ups listed in Files; Choke list; `WeaponFx.FLAK_CANNON` = `SG_MUZZLE`, impact and lock impact `FLAK_PELLET_BLAST`, tracer 0.06 wide at 4, kick 70, casing true, pump false.
- [ ] **Step 4: Model.** `flak_cannon(path)` rewritten (spec 7.3: short fat one-barrel cannon, wide barrel `barrel_0` with a big ported brake and dark `bore`, a drum magazine `magazine` with red shell ends showing, low shield `body_frame`; bones `yaw_pivot`, `axle`, `pitch_pivot`, `body`, `glow_strips`, `vent_l/r`, `sensor`/`glow_lens`, `muzzle_0`, `eject_0`; clears the pedestal over -10..60). Materials in `gen_textures.py` (shell ends `status` red is not available: use a new `shell` material, red paint, no glow). `parts.json`: `flak_barrels` → barrel bones, `flak_magazine` → body, frame, magazine, strips, vents. Animation: `deploy`, `idle`, `held_idle`, `fire` (barrel back 2.5 px, body kick, magazine turns 30°), `no_ammo`. Run gen_some + `gen_textures.py` + `fit_item_display.py` (revert drift) + `geo_check` (total 0). Render with `geo_render.py` and look.
- [ ] **Step 5: GREEN** — delete `[flak_cannon]` from `run/config/bastion-turrets.toml`, then `./gradlew build --offline && ./gradlew runGameTestServer --offline` → all pass.
- [ ] **Step 6: Checkpoint** (ledger; no commit).

---

### Task 2: Anti-Air Turret

**Files:** create `weapon/types/AntiAirWeapon.java`, `data/bastion/turret_weapons/anti_air.json`, `animations/anti_air_turret.animation.json`; modify `registry/BastionWeaponTypes.java`, `registry/BastionItems.java` (item after `PLASMA_CANNON_TURRET`; three parts in `PARTS`), `research/ResearchTree.java`, `config/TurretStatsConfig.java` (`WEAPONS` after `plasma_cannon`, `NAMES`), `tools/gen_recipes.py` (`PARTS["anti_air_turret"]`, `LARGE`), `tools/blockout/design_weapons.py` (`anti_air(path)`), `tools/gen_textures.py`, `tools/fit_item_display.py`, `parts.json`, `client/vfx/WeaponFx.java`, `registry/BastionSounds.java`, `sounds.json`, lang, `dev/UpgradesShowcase.java` (a 7th slot with a phantom 8 blocks up), tests in `UpgradeTests.java`, `ResearchTests.java` (67 nodes, 20 turrets), `TurretSystemsTests.java` (Penetrator + `anti_air`).

**Interfaces:**
- Produces: `public static boolean AntiAirWeapon.flying(Entity entity)` (the Global Constraints rule); `canTarget(entity, turret)` = `flying(entity)`; `aimPoint` = `LeadSolver.lead(..., bullet_speed)`; `onFire` = one bullet per shot from `muzzle_0..3` in turn (`state.muzzle`), `Bullets.fire` + `Hitscan.damage(bullet, hit, turretShot, damage)`.
- `BastionItems.ANTI_AIR_TURRET` (`Bastion.id("anti_air")`, `BaseKind.LARGE`); `BastionWeaponTypes.ANTI_AIR` (`"anti_air"`).

- [ ] **Step 1: Tests first** in `UpgradeTests`:

```java
antiAirNeedsTheLargeBase      // needsTheLargeBase(helper, ANTI_AIR_TURRET, GUN_TURRET)
antiAirShootsFlyers           // Large Base + Anti-Air + creative ammo; a no-AI phantom 10 out and 6 up: hurts all 12, >= 2 of them (200 ticks)
antiAirIgnoresGroundMobs      // a husk 10 out on the ground, nothing else: after 120 ticks no hurt and turret.target() == null
antiAirSkipsAFlyerOnTheGround // a no-AI blaze standing on the floor 10 out: no hurt after 120 ticks; AntiAirWeapon.flying(blaze) false
antiAirFlyingRule             // flying(): phantom in the air true; zombie mid-jump (setOnGround(false), velocity up) false
assemblerMakesTheAntiAir      // Part Assembler: the three parts -> anti_air_turret
```

- [ ] **Step 2: RED** — compile errors.
- [ ] **Step 3: Implement** type, item, parts, recipes (`PARTS["anti_air_turret"]` with `LARGE_PART` costs: barrels `{iron_block 2, iron_ingot 6}`, housing `{iron_block 2, redstone_block 1, observer 1}`, mount `{iron_ingot 6, copper_ingot 2, redstone_block 1}`), research node, config, JSON (Global Constraints numbers), `WeaponFx.ANTI_AIR` (`GUN_MUZZLE`, `GUN_IMPACT`, tracer 0.08 at 9, kick 25, casing true), placeholder sounds `anti_air.fire`/`anti_air.fire_tail` (Gun files pitch 0.8), lang (item, parts, ability "Shoots flying mobs only: phantoms, ghasts, blazes in the air...", subtitle).
- [ ] **Step 4: Model** `anti_air(path)` after the user's reference (spec 7.8): round stepped turntable on `yaw_pivot`; on `pitch_pivot` an armoured box `body` with sloped sides and top panels, a big round mantlet front-left (`body_frame`), two side pods (`pod_l`, `pod_r`) each with two barrels (upper longer) and ported brakes (`barrel_0..3`, `bores`), sensor box + antenna on top (`sensor`, `glow_lens`), ammo box right rear; `muzzle_0..3` at the four brakes, `eject_0`. Compact round the axle so it clears the pedestal at 90°. Animation: `deploy`, `idle` (sensor sweeps the sky), `held_idle`, `fire` (both pods kick 1 px), `no_ammo`. Materials, parts.json (`anti_air_barrels` → pods/barrels/bores, `anti_air_housing` → body/frame/sensor, `anti_air_mount` → yaw_pivot/axle), fit display, geo_check 0, render and look.
- [ ] **Step 5: GREEN** — build + all GameTests.
- [ ] **Step 6: Checkpoint.**

---

### Task 3: Docs, showcase, final check

- [ ] PLAN §9 budget: "Raycast per turret per tembakan: 1 (Shotgun: 8, Flak Cannon: 12)".
- [ ] `docs/TESTING.md` upgrades section: Flak item rewritten (12 pellets, small blasts, friendlies safe, no block damage), new Anti-Air item (phantoms at night, blaze in the air vs on the floor, a jumping zombie ignored, Overwatch locks flyers only), GameTest count.
- [ ] `docs/release/UPLOAD.md` 0.6.0 draft and `DESCRIPTION_UPDATE_0.6.0.md`: Flak text rewritten; Anti-Air added (in the upgrades section as "and a new turret"; no table row, store style).
- [ ] `docs/SOUND_SHEET.md`: Anti-Air placeholder; Flak burst sound gone.
- [ ] `docs/HANDOFF.md` §0 NOW: the revision.
- [ ] Showcase `-Pshowcase=upgrades` (screen unlocked): Flak volley and Anti-Air vs the phantom; look at the shots.
- [ ] Final: `./gradlew build && ./gradlew runGameTestServer --offline && python3 tools/geo_check.py && python3 tools/sync_bbmodel.py --check`; also `-PwithXersian` once. Then a fresh Opus xhigh review of the revision, one fix pass.
