# Turret Naming Overhaul Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every turret module shows its new name (Sentry Mk1, Aegis Skyguard, ...) everywhere a player reads it, in en_us and id_id, with a 0.6.x "Formerly: <old name>" tooltip line; no id changes.

**Architecture:** Display text only: lang values in `assets/bastion/lang/en_us.json` and `id_id.json`, player-facing strings in Java (config comments), docs and store text. `WeaponModuleItem.appendHoverText` adds one grey line from a per-item lang key `tooltip.bastion.formerly.<id>` when the language has it. A GameTest pins the table.

**Tech Stack:** Forge 1.20.1, Java 17, GameTest.

**Spec:** `docs/superpowers/specs/2026-12-12-turret-naming-overhaul-design.md` (approved 2026-12-12 20:09 "setuju").

## Global Constraints
- No id changes: item, weapon data, sound, entity ids, asset file names, Java class / constant names, config section names stay.
- Turret names are English in id_id too; descriptions stay translated.
- "Mk1 / Mk2" Arabic, no space. Mk1 written out only on the six upgrade lines.
- No commits (the user commits). Reply in Indonesian.

## Review Focus
1. A lang value still naming an old turret ("Gun Turret", "Machine Gun", "Anti-Air", "Flamethrower", "Laser Rifle", "Sniper", "Rocket Launcher", "Missile Launcher", "Cobblestone Turret", "Snowball Repeater", "Potato Shotgun", "Arrow Launcher", "Ion Rifle", "Mortar Turret", "Brood Cannon") where a player reads a turret's name: the new name.
2. id_id: a turret name translated (Turret Senapan ...) instead of the English name.
3. The "Formerly" line on an unchanged name (Blue Inferno, Laser Scythe, Repulsor, Repulsor Dome) or missing on a renamed one.
4. Two items with the same display name (the turret "Tesla Coil" and its part "Tesla Coil"; turret "Salvo Pod" and part "Rocket Pod").
5. Docs or store text still selling an old name.

## Names (turret modules)
| id | now (en_us) | new (en_us and id_id) | Formerly line |
|---|---|---|---|
| `gun_turret` | Gun Turret | Sentry Mk1 | yes |
| `gun_turret_mk2` | Gun Turret Mk2 | Sentry Mk2 | yes |
| `executioner_turret` | Executioner | Executioner Rifle | yes |
| `machine_gun_turret` | Machine Gun Turret | Gatling Mk1 | yes |
| `machine_gun_turret_mk2` | Machine Gun Turret Mk2 | Gatling Mk2 | yes |
| `autocannon_turret` | Autocannon Turret | Vulcan Autocannon | yes |
| `shotgun_turret` | Shotgun Turret | Scattergun Mk1 | yes |
| `shotgun_turret_mk2` | Shotgun Turret Mk2 | Scattergun Mk2 | yes |
| `flak_cannon_turret` | Flak Cannon Turret | Hellstorm Flak Cannon | yes |
| `flamethrower_turret` | Flamethrower Turret | Incinerator Mk1 | yes |
| `flamethrower_turret_mk2` | Flamethrower Turret Mk2 | Incinerator Mk2 | yes |
| `blue_inferno_turret` | Blue Inferno | Blue Inferno | – |
| `laser_rifle_turret` | Laser Rifle Turret | Beam Lance Mk1 | yes |
| `laser_rifle_turret_mk2` | Laser Rifle Turret Mk2 | Beam Lance Mk2 | yes |
| `laser_scythe_turret` | Laser Scythe | Laser Scythe | – |
| `anti_air_turret` | Anti-Air Turret | Interceptor Mk1 | yes |
| `anti_air_turret_mk2` | Anti-Air Turret Mk2 | Interceptor Mk2 | yes |
| `skyguard_turret` | Skyguard | Aegis Skyguard | yes |
| `cobblestone_turret` | Cobblestone Turret | Cobble Slinger | yes |
| `snowball_repeater` | Snowball Repeater | Snow Repeater | yes |
| `potato_shotgun` | Potato Shotgun | Spud Blaster | yes |
| `arrow_launcher` | Arrow Launcher | Volley Launcher | yes |
| `sniper_turret` | Sniper Turret | Longshot | yes |
| `rocket_launcher_turret` | Rocket Launcher Turret | Salvo Pod | yes |
| `repulsor_turret` | Repulsor | Repulsor | – |
| `ion_rifle_turret` | Ion Rifle Turret | Ion Projector | yes |
| `plasma_repeater_turret` | Plasma Repeater Turret | Plasma Repeater | yes |
| `mortar_turret` | Mortar Turret | Hellfire Mortar | yes |
| `railgun_turret` | Railgun Turret | Railgun | yes |
| `tesla_turret` | Tesla Coil Turret | Tesla Coil | yes |
| `plasma_cannon_turret` | Plasma Cannon Turret | Plasma Cannon | yes |
| `missile_launcher_turret` | Missile Launcher Turret | Hydra Missile Pod | yes |
| `repulsor_dome_turret` | Repulsor Dome | Repulsor Dome | – |
| `javelin_turret` | Javelin Missile Turret | Javelin | yes |
| `brood_cannon_turret` | Brood Cannon Turret | Broodmother Cannon | yes |
| `hive_carrier_turret` | Hive Carrier Turret | Hive Carrier | yes |

Formerly text: en_us "Formerly: <now en_us>", id_id "Dulu: <now id_id>" (e.g. "Dulu: Turret Senapan").

## Other strings (decided here)
- Parts take the new family word where the turret's word changed: Gun Barrel/Receiver/Mount -> Sentry ...; Machine Gun
  Receiver/Mount -> Gatling ...; Shotgun Receiver/Mount -> Scattergun ...; Autocannon Barrels/Drum -> Vulcan ...; Flak
  Barrels/Magazine -> Hellstorm ...; Anti-Air Barrels/Housing/Mount -> Interceptor ...; Sniper Barrel/Receiver -> Longshot
  ...; Rocket Pod / Rocket Pod Housing / Rocket Launcher Mount -> Salvo Tubes / Salvo Housing / Salvo Mount; Missile Pod ->
  Hydra Pod; Mortar Barrel -> Hellfire Barrel; part Tesla Coil -> Tesla Coil Core; Brood Barrel/Chamber/Mount ->
  Broodmother ...; every other part with the same family word (Executioner, Skyguard, Javelin, Hive, Railgun, laser and
  flame parts not listed: check each) follows the same rule. id_id parts: Indonesian noun + English family word
  ("Laras Sentry", "Dudukan Gatling", "Pod Aegis Skyguard" only where the turret name itself changed).
- Ammo, projectiles and entities keep their names (Rockets, Missiles, Mortar Shells, Sniper Rounds, Javelin Missile,
  Brood Spider, Hive Drone, ...): they are things, not turrets.
- Subtitles name the turret without Mk: "Sentry fires", "Gatling fires", "Vulcan Autocannon fires", "Hellstorm Flak
  Cannon fires", "Interceptor fires", "Scattergun fires/pumps", "Longshot charges/fires", "Incinerator ignites/roars",
  "Hellfire Mortar fires", "Ion Projector fires", "Cobble Slinger fires", "Snow Repeater fires", "Spud Blaster fires",
  "Volley Launcher fires", "Broodmother Cannon fires"; the rest unchanged. id_id: "<new name> menembak" etc.
- Ability lines, JEI info lines, Codex and research text that name another turret use the new name ("Precision Lock as
  the Sentry's", "than the Incinerator's", the Large / Makeshift base lists).

---

### Task 1: Names in game

**Files:**
- Modify: `src/main/resources/assets/bastion/lang/en_us.json`, `id_id.json`
- Modify: `src/main/java/dev/bastion/weapon/WeaponModuleItem.java` (appendHoverText)
- Modify: `src/main/java/dev/bastion/config/TurretStatsConfig.java` (comment text only), any other Java string a player reads
- Test: `src/main/java/dev/bastion/gametest/NamingTests.java` (new, register like the other test classes)

- [ ] **Step 1: Write the failing tests** in NamingTests (read both lang files from the classpath, as the sound/lang tests do):
  - `turretsWearTheirNewNames`: for every row of the table, en_us and id_id `item.bastion.<id>` == new name; no turret module's name in either language contains "Turret".
  - `renamedTurretsSayWhatTheyWere`: `tooltip.bastion.formerly.<id>` exists in both languages exactly for the rows marked yes, en_us == "Formerly: " + old en_us name, id_id starts with "Dulu: ".
  - `noTwoItemsShareAName`: no two `item.bastion.*` values are equal in en_us (and in id_id).
  - `noOldTurretNameLeft`: no en_us value under item., subtitles., tooltip., jei., research., codex. contains an old name from Review Focus 1 (exceptions: ammo/entity keys listed above).
- [ ] **Step 2: Run** `./gradlew runGameTestServer --offline` → Expected: the four tests fail (old names).
- [ ] **Step 3: Implement** the table and the "Other strings" rules in both lang files (a scratchpad script that applies an explicit old->new map, then hand-check each changed value); add the formerly keys; appendHoverText adds `Component.translatable("tooltip.bastion.formerly." + id).withStyle(ChatFormatting.DARK_GRAY)` when `Language.getInstance().has(key)`, last line.
- [ ] **Step 4: Run** the suite → Expected: all pass (known flakes aside, rerun those).
- [ ] **Step 5: Build** `./gradlew build --offline` → exit 0.

### Task 2: Docs and store text

**Files:** `docs/TURRET_ROSTER.md` (names, a "dulu" column), `docs/TESTING.md` (0.6.0 sections and every turret name a tester looks for), `docs/HANDOFF.md` (one note: display-only rename, ids unchanged), `docs/release/UPLOAD.md` (0.6.0 changelog: "Renamed" list old -> new), `docs/release/DESCRIPTION_UPDATE_0.6.0.md` (main turrets only, store style), `docs/PLAN.md` only where it lists turret names for players.

- [ ] **Step 1:** Update each file; grep the old names afterwards and justify each remaining hit (history, ids).
- [ ] **Step 2:** Manual checklist for the user: tooltips (new name + Formerly line), JEI search by new name, subtitles, Codex, research tree, id_id.
