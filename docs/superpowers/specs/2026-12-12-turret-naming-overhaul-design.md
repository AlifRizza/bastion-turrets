# Turret naming overhaul (0.6.0)

Status: draft, awaiting user approval. User 2026-12-12 20:05 (paste "Struktur penamaannya..."), 20:06 "tetap bahasa inggris
saja", 20:07 option 3 ("merubah semua nama tapi tidak merusak turret dari world lama").

## Why
The user likes a firmer, hierarchical naming: Mk1/Mk2 are short functional weapon names with no "Turret" word, Mk3 is
"[Codename] [Weapon type]" to mark the jump to a bigger base; standalone turrets drop "Turret" and their names grow with
their base (Makeshift and 1x1 short, Large and Fortress grander).

## Goals
- Every turret module gets its new name everywhere a player reads it: item name, Codex, research tree, JEI, tooltips and
  ability lines, sound subtitles, part names that carry the turret's name, chat/status text; both en_us and id_id.
- Names stay English in id_id too (user 20:06); only the descriptions are translated.
- Mk numbers as "Mk1 / Mk2" (Arabic, no space), as Range Module Mk2 / Augment Core Mk3 already are; Mk1 written out only
  on the six upgrade lines.
- 0.6.x: a grey tooltip line on each renamed module, "Formerly: <old name>" (id_id: "Dulu: <old Indonesian name>"), so
  players of 0.5.x recognise their turrets; removed again in 0.7.0.
- Docs and store text follow: TURRET_ROSTER, TESTING, HANDOFF, UPLOAD changelog (an "old name -> new name" list),
  DESCRIPTION_UPDATE_0.6.0.

## Non-goals / anti-goals
- No ID changes: item ids, weapon data ids, sound ids, entity ids, asset file names, Java class and constant names and
  config sections stay. Old worlds, recipes, configs and datapacks keep working (that is why option 3, not a full rename).
- Turret bases, workstations, ammo and modules other than turret modules keep their names.

## Approaches (user picked 3)
1. Display names only. Safe; old names no longer searchable in JEI.
2. Full rename incl. ids with remapping. Consistent code, but breaks configs, datapacks and other mods' recipes. Rejected.
3. Option 1 plus a "Formerly" tooltip line for 0.6.x. **Picked.**

## Names
| id | now | new |
|---|---|---|
| `gun_turret` | Gun Turret | **Sentry Mk1** |
| `gun_turret_mk2` | Gun Turret Mk2 | **Sentry Mk2** |
| `executioner_turret` | Executioner | **Executioner Rifle** |
| `machine_gun_turret` | Machine Gun Turret | **Gatling Mk1** |
| `machine_gun_turret_mk2` | Machine Gun Turret Mk2 | **Gatling Mk2** |
| `autocannon_turret` | Autocannon Turret | **Vulcan Autocannon** |
| `shotgun_turret` | Shotgun Turret | **Scattergun Mk1** |
| `shotgun_turret_mk2` | Shotgun Turret Mk2 | **Scattergun Mk2** |
| `flak_cannon_turret` | Flak Cannon Turret | **Hellstorm Flak Cannon** |
| `flamethrower_turret` | Flamethrower Turret | **Incinerator Mk1** |
| `flamethrower_turret_mk2` | Flamethrower Turret Mk2 | **Incinerator Mk2** |
| `blue_inferno_turret` | Blue Inferno | **Blue Inferno** |
| `laser_rifle_turret` | Laser Rifle Turret | **Beam Lance Mk1** |
| `laser_rifle_turret_mk2` | Laser Rifle Turret Mk2 | **Beam Lance Mk2** |
| `laser_scythe_turret` | Laser Scythe | **Laser Scythe** |
| `anti_air_turret` | Anti-Air Turret | **Interceptor Mk1** |
| `anti_air_turret_mk2` | Anti-Air Turret Mk2 | **Interceptor Mk2** |
| `skyguard_turret` | Skyguard | **Aegis Skyguard** |
| `cobblestone_turret` | Cobblestone Turret | **Cobble Slinger** |
| `snowball_repeater` | Snowball Repeater | **Snow Repeater** |
| `potato_shotgun` | Potato Shotgun | **Spud Blaster** |
| `arrow_launcher` | Arrow Launcher | **Volley Launcher** |
| `sniper_turret` | Sniper Turret | **Longshot** |
| `rocket_launcher_turret` | Rocket Launcher Turret | **Salvo Pod** |
| `repulsor_turret` | Repulsor | **Repulsor** |
| `ion_rifle_turret` | Ion Rifle Turret | **Ion Projector** |
| `plasma_repeater_turret` | Plasma Repeater Turret | **Plasma Repeater** |
| `mortar_turret` | Mortar Turret | **Hellfire Mortar** |
| `railgun_turret` | Railgun Turret | **Railgun** |
| `tesla_turret` | Tesla Coil Turret | **Tesla Coil** |
| `plasma_cannon_turret` | Plasma Cannon Turret | **Plasma Cannon** |
| `missile_launcher_turret` | Missile Launcher Turret | **Hydra Missile Pod** |
| `repulsor_dome_turret` | Repulsor Dome | **Repulsor Dome** |
| `javelin_turret` | Javelin Missile Turret | **Javelin** |
| `brood_cannon_turret` | Brood Cannon Turret | **Broodmother Cannon** |
| `hive_carrier_turret` | Hive Carrier Turret | **Hive Carrier** |

Builder's calls (user may override): Spud Blaster instead of Potato Scattergun (clashes with the Scattergun line); the
second choice where the paste offered "or" for Railgun, Plasma Cannon, Javelin, Hive Carrier, the first elsewhere.
Unchanged names (Blue Inferno, Laser Scythe, Repulsor, Repulsor Dome) get no "Formerly" line.

## Left to the builder
- Part names: a part named after its turret takes the new family word (e.g. "Machine Gun Barrels" -> "Gatling Barrels",
  "Skyguard Pods" -> "Aegis Skyguard Pods" only if it reads well, else "Skyguard Pods" stays); list every change in the plan.
- A GameTest that pins it: every turret module's en_us and id_id name is the table's, none contains "Turret", and every
  renamed one has its "Formerly" line.
