# Upload sheet: 0.6.9

Icon: [icon.png](icon.png) (512 px, rendered in game: `-Pshowcase=icon` + `tools/make_icon.py`).
Project page text: [DESCRIPTION.md](DESCRIPTION.md) (Modrinth, Markdown) or
[DESCRIPTION.curseforge.html](DESCRIPTION.curseforge.html) (CurseForge editor: Source code view, links to CurseForge pages;
swap each `[IMAGE: ...]` line for that picture). Gallery images: [screenshots/](screenshots/); in-description images
under 850 px wide: [screenshots-840/](screenshots-840/).
Ready-to-upload folders (local, git-ignored; built 2026-10-23): `build/upload/0.3.2/` and `build/upload/0.4.0/`, each
with the jar, `changelog.txt`, the store text of that version and `LANGKAH.md` (steps in Indonesian). The 0.3.2 jar
there is rebuilt from commit 2cacf9d: the one first left in `build/libs` was built mid-0.4.0 and held early-game files.

## Project fields


| Field                 | Value                                                                                                                                         |
| --------------------- | --------------------------------------------------------------------------------------------------------------------------------------------- |
| Name                  | Bastion Turrets                                                                                                                               |
| Slug                  | bastion-turrets                                                                                                                               |
| Summary               | Futuristic modular turrets with tiered bases, automatable ammo, FE workstations and fully custom effects.                                     |
| License               | All Rights Reserved (`mod_license` in gradle.properties)                                                                                      |
| Source / Issues       | [https://github.com/AlifRizza/bastion-turrets](https://github.com/AlifRizza/bastion-turrets) (repo must be public for players to open issues) |
| CurseForge categories | Technology; Armor, Tools, and Weapons                                                                                                         |
| Modrinth categories   | Technology, Equipment                                                                                                                         |
| Modrinth environment  | Client: required, Server: required                                                                                                            |


## Version fields


| Field                  | Value                                                     |
| ---------------------- | --------------------------------------------------------- |
| File                   | `build/upload/0.6.9/bastion-1.20.1-0.6.9.jar` (built from its commit) |
| Version number         | 0.6.9                                                     |
| Version name           | Bastion Turrets 0.6.9                                     |
| Release channel / type | Beta                                                      |
| Loader                 | Forge                                                     |
| Game version           | 1.20.1                                                    |
| Java                   | 17                                                        |
| Dependencies           | GeckoLib: required. Create, JEI, Jade: optional.          |


Versions (user 2026-10-07): betas `0.1.0-beta.1` .. `-beta.4`, then plain numbers on the Beta channel: `0.1.1`, `0.1.2`,
... Bump `mod_version` in `gradle.properties`, rebuild, upload as Beta. First Release: `1.0.0`.
The next one is **0.2.0**, not 0.1.2 (user 2026-10-14: too many changes for a patch number; still Beta). Big
updates bump the middle number, fixes the last. 0.2.1 (user 2026-10-19): the config file and the Dome push, after
0.2.0 was uploaded. 0.2.2 (user 2026-10-20): JEI and Jade support, a patch number like 0.2.1. 0.3.0 (user 2026-10-21):
Overwatch Link, a big update, so the middle number. 0.3.2 (user 2026-10-22): launcher control under Overwatch and the
fixes. From 0.3.2 on, versions are committed and pushed with their changelog and store text ready, but uploaded later by
the user: 0.3.2 a few days after 2026-10-22, 0.4.0 about a week after that. Development goes on in between.
0.4.0 (user 2026-10-22 22:00): the early game turrets, a big update, so the middle number. Prepared on 2026-10-23
(changelog below, store text in `DESCRIPTION_UPDATE_0.4.0.md`), committed 2026-10-23, not pushed or uploaded yet: the user uploads it
about a week after 0.3.2.
0.5.0 (user roadmap 2026-10-23): the Fortress Turret Base and the first three 3x3 turrets (Javelin Missile, Brood Cannon,
Hive Carrier), with the user's adjustments of 2026-10-24. Changelog below, store text in `DESCRIPTION_UPDATE_0.5.0.md`;
committed 2026-10-24, not pushed or uploaded yet. Upload folder: `build/upload/0.5.0/`.
0.6.0 (user roadmap 2026-10-23, spec approved 2026-10-24): research and the Turret Codex, a big update, so the middle
number. Changelog below, store text in `DESCRIPTION_UPDATE_0.6.0.md` (new gallery image `23_turret_codex`); committed
2026-10-24 (`38c1c15`), then `ac32476` and `649e2e5` (2026-10-27: Brood climb and leap, real sounds, Hive drone
balance); not pushed or uploaded yet. Upload folder: `build/upload/0.6.0/` (jars from `649e2e5`).
Renumbered 2026-10-31 (user): 0.3.2 was skipped (its changelog went into 0.4.0, uploaded 2026-10-28), and the 0.6.0
work ships as **0.5.0** together with the Fortress and 3x3 turrets, so the 0.5.0 upload has the real sounds. There is
no separate 0.6.0 any more: next is 0.6.0 upgrades, 0.7.0 hybrids, 0.8.0 utility turrets, 0.9.x fixes and balance,
then 1.0.0. Store text: `DESCRIPTION_UPDATE_0.5.0.md` (0.5.0 and 0.6.0 parts in one).
0.5.1 (2026-11-01): the camera-mod crash fix, uploaded. 0.5.2 (TurretHitEvent, part hitboxes) was never uploaded on its own
and ships inside **0.6.0** (2026-12-12): turret upgrades Mk2/Mk3, the Interceptor, new turret names. Store text: the whole
description is replaced (`DESCRIPTION.curseforge.html`, Weapons table gone, user 2026-12-12); `DESCRIPTION_UPDATE_0.6.0.md`.
0.6.1 (2026-12-13, user brainstorm): Tesla Coil Mk2 and the Thunderhead Obelisk; committed 2026-12-22, not uploaded.
Store text: `DESCRIPTION.md` / `.curseforge.html` (38 turrets, Tesla Coil Mk2 line, Thunderhead Mk3 line, Overwatch line).

0.6.2 (user 2026-12-22): Salvo Pod Mk2 and the Devastator Cluster Battery, new explosions for rockets and plasma; committed
2026-12-24, not uploaded.

0.6.3 (user 2026-12-23): the plasma overhaul (Superheated, implosions, four new turrets); committed 2026-12-24, not uploaded. Store text: `DESCRIPTION.md` / `.curseforge.html` are at 0.6.9 now.

0.6.4 (user 2026-12-24): the Repulsor's path (Repulsor Mk2, the Dome as its Mk3, both deflect); committed 2026-12-24, not uploaded. Upload this one instead of
0.6.3, whose Supernova Cannon and Cluster Battery can aim at a straggler. `DESCRIPTION.*` say 45 turrets and have the Repulsor lines.

0.6.5 (user 2026-12-24): the Longshot's path (Longshot Mk2, the Reaper Marksman); committed 2026-12-24, not uploaded. `DESCRIPTION.*` say 47 turrets and have the
Longshot lines.

0.6.6 (user 2026-12-24): the Mortar's path (round fires with a new look, Hellfire Mortar Mk2, the Cataclysm Firestorm); committed 2026-12-24, not uploaded.
`DESCRIPTION.*` say 49 turrets and have the Mortar lines.

0.6.7 (user 2026-12-24): the Railgun's and the Hydra's paths (four new turrets); committed 2026-12-25, not uploaded. `DESCRIPTION.*` say 53 turrets and have their lines.

0.6.8 (user 2026-12-25): the Ion Projector's path (Ion Projector Mk2, the Phased Ion Resonator) and the Brood capsule's physics; committed 2026-12-25, not uploaded. `DESCRIPTION.*` say 55 turrets and have its lines.

0.6.9 (user 2026-12-25): fixes and adjustments after 0.6.8; committed and pushed 2026-12-25. This is the one that goes to CurseForge: nothing between 0.6.0 and it was uploaded,
so its store changelog is the merged one right below.

## Store changelog: 0.6.9 (everything since 0.6.0)

Markdown, for the CurseForge changelog field (also `build/upload/0.6.9/changelog.txt`).

0.6.9 brings everything since 0.6.0: nineteen new turrets, new effects and a round of fixes. The server and every player need the same version.

**New: every one-block and large turret has its Mk2 and Mk3 now**

Mk2 is the module plus an Augment Core Mk2 at the Module Workstation. Mk3 is a new turret with a new job on a bigger base, built at the Part Assembler.

- **Tesla Coil Mk2**: 20 blocks, eight bolts, and a short stun on what they hit. **Thunderhead Obelisk** (Mk3, Fortress base): calls five lightning strikes from the open sky onto ground enemies; each leaves a Static Field that hurts and stuns for 5 s.
- **Salvo Pod Mk2**: harder, faster rockets that leave shrapnel on the ground. **Devastator Cluster Battery** (Mk3, Large base): four big rockets that split above the thickest crowd into 24 bomblets, over walls too.
- **Plasma Repeater Mk2** and **Hyperion Plasma Array** (Mk3, Large base): Superheated. Every plasma hit melts armor and makes everything hurt the target more, your sword too. The Hyperion heats its targets until they burst and set off the ones beside them. The Mk1 heats its targets as well.
- **Plasma Cannon Mk2** and **Supernova Cannon** (Mk3, Fortress base): plasma balls that pull a crowd together before they burst. The Supernova lifts everyone within 9 blocks, holds them, then goes off, on flyers too. The Mk1 pulls as well.
- **Repulsor Mk2** and the **Repulsor Dome** (now the Repulsor's Mk3): send enemy arrows, fireballs, potions and bullets back at whoever shot them. Domes you already have do it too.
- **Longshot Mk2**: through three targets in a line and half of their armor. Hunter's Mark: what survives takes 25% more from every other turret for 5 s. **Reaper Marksman** (Mk3, Large base): one smart bullet that turns from mob to mob, up to eight of them, 40 damage on the first and 15 more on each one after.
- **Hellfire Mortar Mk2**: three shells a volley and bigger fires. **Cataclysm Firestorm** (Mk3, Fortress base): a fire tornado that walks from mob to mob and flings the light ones about. It never burns your friends or your blocks.
- **Railgun Mk2**: Fractured. What survives takes 20% more damage from everything. **Oblivion Rail-Cannon** (Mk3, Fortress base): one line through everyone on it and up to 8 blocks of wall, stronger the more health a boss has.
- **Hydra Missile Pod Mk2**: sixteen missiles. **Harbinger Swarm Array** (Mk3, Fortress base): forty-eight small missiles for up to 24 targets, or all of them for one boss.
- **Ion Projector Mk2**: its field jumps on to mobs it has not hit yet. **Phased Ion Resonator** (Mk3, Large base): ties up to eight mobs into one web; hurt one and you hurt them all.

**New looks and controls**

- New explosions for rockets, missiles and mortars, new plasma, fire, lightning, lasers and rail shots: smooth, no pixels. Rockets and missiles have a bright engine and a flame that bends with their flight.
- Overwatch: the path and landing mark of everything that lobs its shots are easier to see, true to the area they hit, and visible behind hills.
- Railguns: set the least max health worth a slug in the turret's screen, and it waits for the boss (0 = shoots at everything).
- Broodmother Cannon: the capsule bounces, rolls and floats, then shatters differently every time.

**Changed**

- The Hellfire Mortar's fire is round now, 2 blocks around the middle (was a 3x3 square). In `bastion-turrets.toml` patch_radius replaces patch_size.
- The Repulsor throws harder up close, like the Dome.
- The Repulsor Dome is built from a Repulsor Mk2, an Augment Core Mk3 and its three parts, and is researched with Augment Core Mk3. If you had researched only the Dome, research Augment Core Mk3 to build more.
- Turrets with upgrades are called Mk1 now. Your turrets, recipes and configs are unchanged.

**Fixed**

- A turret that was switched off kept its heat instead of cooling down.
- Railguns did next to nothing to mobs with body parts that break.
- Turrets, missiles and drones no longer waste ammo on the Ender Dragon, which their shots never hurt.
- Turrets with a long barrel could fire past a mob standing right under it.
- Effects are drawn in the right order next to Oculus and ImmediatelyFast.
- The Railgun's wind-up falls silent when its target is gone.

**For server owners**

- New options: stunImmunityTicks in the server config, and the shared Superheated numbers in `bastion-common.toml` (superheat...).

## Changelog: 0.6.9

Committed 2026-12-25. Same network protocol as 0.6.8 (23).

**If you have a `config/bastion-turrets.toml` from an older version**, it keeps its old numbers: delete the `[reaper]` part (or the file) to get the new Reaper.

**Changed**
- Reaper Marksman: one bullet now hits up to eight targets instead of three, 15 damage more each time (40 to 145). A Penetrator adds targets; no hit is raised above 150.
- Supernova Cannon: its ball goes off when it touches the crowd it was sent at, flyers too, instead of flying on to the ground. Its fragments fall all the way down and leave their plasma there, however high it went off.
- Overwatch: the path and landing mark of everything that lobs its shots are new: easier to see, true to the area it hits, and visible behind hills.
- Thunderhead Obelisk: new lightning, storm clouds and Static Fields.

**Fixed**
- A turret that was switched off kept its heat instead of cooling down.
- Railguns and the Oblivion Rail-Cannon did next to nothing to mobs with body parts that break: the part took the whole hit. Now it breaks and the mob takes the full damage as well.

## Changelog: 0.6.8

Committed 2026-12-25. Network protocol 23: 0.6.7 clients cannot join a 0.6.8 server.

```
New: tied together
- Ion Projector Mk2 (Augment Core Mk2 at the Module Workstation): 11 damage (was 8), 36 blocks, a field that reaches 4 blocks for 7 damage (was 3 blocks for 5), and the field jumps on once to
  mobs it has not hit yet. Nobody is hit twice.
- Phased Ion Resonator (Mk3 of the Ion Projector, Large Turret Base): every 5 s its beam jumps from one mob to up to seven around it, the ones farthest apart, through walls, and ties them into one wide web
  for 4 s. Whatever hurts one of them hurts all the others for 40 % of it: every turret's shots, and your own blows. They walk half as fast, and others who cross between
  the threads are hurt and slowed too. A tied mob that dies blows up and stuns those around it; when the time is up, the rest go off one after another.

Changed
- Broodmother Cannon: the capsule no longer stops dead where it lands. It bounces, rolls, drops off edges and floats, then rocks, cracks and shatters; the pieces of its shell fall
  and tumble by themselves, differently every time, and the spiders hop out of it. It hatches where it comes to rest, a few blocks past where it landed.
- Ion Projector -> Ion Projector Mk1 (your turrets are unchanged).
```

## Changelog: 0.6.7

Committed 2026-12-25. Network protocol 22: 0.6.6 clients cannot join a 0.6.7 server.

```
New: nowhere to hide
- Railgun Mk2 (Augment Core Mk2 at the Module Workstation): 85 damage (was 60), 100 blocks, a shot every 4.4 s, x2.2 to bosses and everything over 150 max health.
  What survives is Fractured: it takes 20 % more damage from everything, you too, for 6 s.
- Oblivion Rail-Cannon (Mk3 of the Railgun, Fortress Turret Base): charges for 6 s, then an instant line through everyone on it and up to 8 blocks of wall, which it
  leaves whole. It finds bosses behind walls. The more health they have, the harder it hits; it takes their buffs off, staggers them and finishes them faster under 25 % health.
  Enemies within 6 blocks of a target take half its base damage.
- Hydra Missile Pod Mk2 (Augment Core Mk2): sixteen missiles, 10 + 8 damage, 56 blocks, and a missile whose target dies looks farther for another.
- Harbinger Swarm Array (Mk3 of the Hydra, Fortress Turret Base): forty-eight small missiles every 12 s, winding through the sky over any wall, two each for up to
  24 targets on the ground and in the air, or all of them for a lone boss.

- Railguns: set the least max health worth a slug in the turret's screen, and it waits for the boss (0 = shoots at everything).

Changed
- Lasers, rail shots, tracers and bolts are drawn anew: soft along the whole line, with no cut-off ends.
- Every rocket and missile burns: a bright engine, a flame that bends with its flight and a smooth trail (Salvo Pod, Hydra, Cluster Battery, Javelin).
- Railgun -> Railgun Mk1, Hydra Missile Pod -> Hydra Missile Pod Mk1 (your turrets are unchanged).

Fixed
- Turrets, missiles and drones no longer go for the Ender Dragon and waste their ammo: no shot of theirs ever hurt it.
- The Railgun's wind-up falls silent when its target is gone.
```

## Changelog: 0.6.6

Committed 2026-12-24. Network protocol 21: 0.6.5 clients cannot join a 0.6.6 server.

```
New: a fire that walks
- Hellfire Mortar Mk2 (Augment Core Mk2 at the Module Workstation): volleys of three shells every 3 s, each at another mob of the crowd, 28 damage (was 20), fires
  3 blocks round for 7 s, 4 damage a second.
- Cataclysm Firestorm (Mk3 of the Hellfire Mortar, Fortress Turret Base): one huge shell, 56 blocks, every 10 s. A fire tornado rises from its blast and walks from mob
  to mob for 6 s: 16 damage a second, fire-proof mobs too. It sweeps up light mobs, whirls them round up there and flings them out; big and heavy ones only stagger, golems and bosses stand in it. Its trail
  burns your enemies only, never your friends or your blocks.

Changed
- The Mortar's fire is round now and as wide as it looks: 2 blocks round the middle (was a 3x3 square), with new flames, scorched ground, embers and smoke.
- Hellfire Mortar -> Hellfire Mortar Mk1 (your turrets are unchanged). In bastion-turrets.toml patch_radius replaces patch_size.
```

## Changelog: 0.6.5

Committed 2026-12-24. Network protocol 20: 0.6.4 clients cannot join a 0.6.5 server.

```
New: hunters
- Longshot Mk2 (Augment Core Mk2 at the Module Workstation): 36 damage (was 24), 72 blocks (was 64), a shorter charge, through three targets in a
  line (was two), and half of their armor does not count.
- Hunter's Mark: whatever survives a Longshot Mk2 or a Reaper takes 25 % more damage from every other turret for 5 s. Red brackets show it, through
  walls too. It adds to Superheated.
- Reaper Marksman (Mk3 of the Longshot, Large Turret Base): one smart bullet, 80 blocks, every 3 s. Where it hits, it turns to the healthiest target within
  12 blocks, then to a third: 40, 55, 70 damage. It marks them all. A Penetrator adds a target per level. A target on its own is hit once: for bosses there
  is the Railgun.

Changed
- Longshot -> Longshot Mk1 (your turrets and configs are unchanged).

Fixed
- Turrets with a long barrel could fire past a mob standing right under it.
```

## Changelog: 0.6.4

Committed 2026-12-24. Network protocol 19: 0.6.3 clients cannot join a 0.6.4 server.

```
New: Repulsors that shoot back
- Deflector: the Repulsor Mk2 and the Repulsor Dome send enemy arrows, fireballs, potions and bullets back at whoever shot them. Your own
  shots pass, and nobody but your enemies is hurt by what comes back. A Ghast dies by its own fireball. Shulker bullets, lingering potions
  and dragon's breath are destroyed. 200 FE each.
- Repulsor Mk2 (Augment Core Mk2 at the Module Workstation): pushes from 7 blocks (was 5), 6 blocks away or more (was 4), in a wider cone, and moves
  ravagers and wardens a little. Deflects within 5 blocks from every side, one every half second.
- The Repulsor Dome is the Repulsor's Mk3 now. It deflects within 9 blocks: up to 8 at once, 8 a second. Domes you already have do it too.

Changed
- The Repulsor throws harder up close, like the Dome: 4 blocks at the edge of its reach, one more per block closer (Mk2: 6, one more per block).
- The Repulsor Dome is made from a Repulsor Mk2, an Augment Core Mk3 and its three parts, and is researched with Augment Core Mk3 instead of on
  a card of its own. If you had researched only the Dome, research Augment Core Mk3 to build more.
- Repulsor -> Repulsor Mk1 (your turrets and configs are unchanged).

Fixed
- The Supernova Cannon and the Devastator Cluster Battery could aim at a lone mob in front of a crowd instead of the middle of it.
```

## Changelog: 0.6.3

Committed 2026-12-24, not uploaded yet. Upload folder: `build/upload/0.6.3/`.
Network protocol 18: 0.6.2 clients cannot join a 0.6.3 server.

```
New: plasma that melts
- Superheated: every target a Plasma Repeater hurts gets a stack, up to 5. Each stack melts 8 % of its armor (60 % at most) and makes
  everything hurt it 5 % more: your other turrets, your sword, anything. Plasma cracks open on its body as it heats up. Your Plasma
  Repeaters do this from now on.
- Plasma Repeater Mk2 (Augment Core Mk2 at the Module Workstation): 7 damage and 4 of splash (was 5 and 3), up to 8 stacks, and
  hot targets slow down.
- Hyperion Plasma Array (Mk3 of the Plasma Repeater, Large Turret Base): six spinning barrels, ten plasma balls a second, 32 blocks.
  Plasma Meltdown: a target heated all the way, or killed while hot, bursts for 8 damage around it and heats the two nearest, which
  can burst in turn: crowds go off in a chain. Then it stays molten for 2 s, at its softest. 20 shots per Plasma Cell; it vents
  after about 8 s of fire.
- Plasma hits no longer swallow your own blows: a mob under plasma fire takes your full hit.
- Config: the shared Superheated numbers are in bastion-common.toml (superheat...).

New: plasma that pulls
- The Plasma Cannon's ball now collapses where it lands: for a moment it pulls every target within 4 blocks into one spot, then bursts
  in the middle of them. Your Plasma Cannons do this from now on; bosses stay put.
- Ionized Searing: whoever a Plasma Cannon's blast hurts burns with plasma for 3 s: 3 damage a second straight through armor, and 30 %
  slower.
- Plasma Cannon Mk2 (Augment Core Mk2 at the Module Workstation): 25 + 20 damage (was 18 + 14), pulls from 5.5 blocks, and mobs thrown
  into each other take 8 more. The searing lasts 4 s.
- Supernova Cannon (Mk3 of the Plasma Cannon, Fortress Turret Base): sends a captive sun into the densest crowd within 48 blocks. A dark
  star opens over them, lifts everyone within 9 blocks and holds them for 1.5 s, then goes supernova for 80 damage. Survivors have no
  armor for 5 s, and eight fragments leave a ring of burning plasma. 4 Plasma Cells a shot, one every 10 s.
- Config: ammo_per_shot can be more than 1 now.

Renamed
- Plasma Repeater -> Plasma Repeater Mk1, Plasma Cannon -> Plasma Cannon Mk1 (your turrets and configs are unchanged).
```

## Changelog: 0.6.2

Committed 2026-12-24, not uploaded yet. Upload folder: `build/upload/0.6.2/`.
Network protocol 17: 0.6.1 clients cannot join a 0.6.2 server.

```
New: Salvo Pod upgrades
- Salvo Pod Mk2 (Augment Core Mk2 at the Module Workstation): 12 damage on impact and 16 of blast (was 8 and 12), blast
  radius 4.5 (was 3.5), and a full salvo every 5.4 s (was 7.2). Each blast leaves shrapnel on the ground for 1.5 s that
  cuts enemies in it; overlapping shrapnel adds up. It only hurts what the turret may shoot, and sets nothing on fire.
- Devastator Cluster Battery (Mk3 of the Salvo Pod, Large Turret Base): fires four big rockets at once at the thickest
  crowd on the ground within 56 blocks, over walls if need be. 12 blocks above it they split into 24 bomblets that cover
  the area evenly, 80 damage each at the centre; blasts that overlap add up. Under a roof they split just below it, over a smaller
  area; with less than 5 blocks of room it holds fire. Four Rockets per volley, one volley every 8 s.
- Overwatch: the Cluster Battery shows its rockets' arcs and the area they will cover. The mark of where the barrel points
  is gone for the Javelin and the Thunderhead Obelisk, whose shots come down from above.
- Autoloader modules also work on the Salvo Pod Mk2.
- Rockets, missiles and mortar shells stay visible at any distance they are tracked.
- Research: the Augment Cores open both; the Salvo Pod's Codex page lists them.

Improved
- New explosions for everything that fires rockets: a white flash, a ball of rolling fire that cools into thick smoke, hot jets, a
  front of flame that snaps over the ground out to the blast's real radius, and dust rolling out behind it. Smooth, no pixels.
  Salvo Pods, Hydra Missile Pod, Cluster Battery, Javelin, Hellfire Mortar and the Hive Carrier's diving drones; bigger blasts are
  bigger and slower. Looks only, damage is unchanged. Lighter on low VFX quality.
- Plasma Cannon and Plasma Repeater: new explosion and impacts, a white-hot ball of plasma full of bright threads with
  lightning crackling out of it.

Fixed
- With Oculus or ImmediatelyFast installed, explosions looked dull and scorch marks showed through the smoke: effects are now
  always drawn in the right order, with or without a shader pack.

Renamed
- Salvo Pod -> Salvo Pod Mk1 (your turrets and configs are unchanged).
```

## Changelog: 0.6.1

Committed 2026-12-22, not uploaded yet. Upload folder: `build/upload/0.6.1/`.
Network protocol 16: 0.6.0 clients cannot join a 0.6.1 server.

```
New: Tesla Coil upgrades
- Tesla Coil Mk2 (Augment Core Mk2 at the Module Workstation): reaches 20 blocks (was 16), throws 8 bolts (was 5), up to 3
  on one target, same damage. Static Shock: a bolt that hits stuns its target for 0.3 s: it stops, cannot attack, and a
  creeper's fuse falls back. Bosses are never stunned, and a mob cannot be stunned again for 1 s after a stun.
- Thunderhead Obelisk (Mk3 of the Tesla Coil, Fortress Turret Base): charges, sends an ion signal into the sky, then calls
  five lightning strikes from the sky onto random ground enemies within 32 blocks under open sky: a bunched crowd takes
  them on one spot, a scattered one all over. Each strike deals 24, a small blast around it and a 0.3 s stun. A flyer in a
  bolt's path takes the strike instead. Each ground strike leaves a Static Field for 5 s, a glowing ring 5 blocks round,
  that hurts and stuns enemies in it. Its own lightning: no fire, nothing turned into anything. Needs open sky over its spire; runs on FE.
- Overwatch: aim the Thunderhead at a spot and its strikes come down there.
- Research: the Augment Cores open both; the Tesla Coil's Codex page lists them.

Renamed
- Tesla Coil -> Tesla Coil Mk1 (your coils and configs are unchanged).

For server owners
- New server config stunImmunityTicks (default 20).
```

## Changelog: 0.6.0

Committed and pushed 2026-12-12, uploaded by the user. Holds 0.5.2 too (never uploaded on its own).
Upload folder: `build/upload/0.6.0/`.

```
New: turret upgrades
- An Augment Core turns a weapon module into its next Mk. Mk2: the module plus an Augment Core Mk2 at the Module
  Workstation, same base, stronger, new look. Mk3: a new turret with a new job on a bigger base, assembled at the Part
  Assembler from the Mk2, an Augment Core Mk3 and two new parts.
- Sentry Mk2: heavier rounds (10) and the Sentry's Precision Lock.
- Executioner Rifle (Mk3 of the Sentry, Large Turret Base): accurate, heavier (14, 40 blocks), and Execute: a hit on a
  mob under 30% health deals x3, bosses too (with the lock and a headshot up to x6.75). Finishes what other turrets
  wounded.
- Gatling Mk2 and Scattergun Mk2: heavier rounds, a new look.
- Vulcan Autocannon (Mk3 of the Gatling, Large Turret Base): a heavy rotary cannon, big armour-piercing rounds, slower
  fire.
- Hellstorm Flak Cannon (Mk3 of the Scattergun, Large Turret Base): explosive buckshot, twelve pellets that each blow up
  small where they hit, for crowds.
- Incinerator Mk2: longer, wider flames. Beam Lance Mk2: a stronger beam.
- Blue Inferno (Mk3 of the Incinerator, Large Turret Base): blue fire, farther, wider and hotter; mobs burn blue.
- Laser Scythe (Mk3 of the Beam Lance, Large Turret Base): charges, then sweeps its beam across a wide front, through
  every mob in its path; it burns a mob every tick the beam is on it (up to 6 times a sweep).
- Interceptor Mk2: heavier rounds (16), a new look.
- Aegis Skyguard (Mk3 of the Interceptor, Fortress Turret Base): three cannon pods round a radar, each turning all the
  way round and firing on its own (16 a bolt, 48 blocks): up to three flyers at once, and pods with nothing of their own
  join in on the same one (up to 120 damage a second on one flyer).
- Research: Augment Core Mk2 and Mk3 in the Workshop tab; the Turret Codex lists each turret's upgrades.

New turret
- Interceptor Mk1 (Large Turret Base): shoots flying mobs only (phantoms, ghasts, blazes in the air), four barrels in
  turn, heavy glowing rounds; at rest its barrels point up.

Renamed
- 32 of the 36 turrets have new names: no "Turret" in them, Mk1 / Mk2, and a codename for each Mk3. Your turrets,
  recipes and configs are unchanged, and in 0.6 a turret's tooltip still says what it was called.
- Gun Turret → Sentry, Machine Gun Turret → Gatling, Shotgun Turret → Scattergun, Flamethrower Turret → Incinerator,
  Laser Rifle Turret → Beam Lance, Cobblestone Turret → Cobble Slinger, Snowball Repeater → Snow Repeater, Potato
  Shotgun → Spud Blaster, Arrow Launcher → Volley Launcher, Sniper Turret → Longshot, Rocket Launcher Turret → Salvo
  Pod, Ion Rifle Turret → Ion Projector, Mortar Turret → Hellfire Mortar, Missile Launcher Turret → Hydra Missile Pod,
  Javelin Missile Turret → Javelin, Brood Cannon Turret → Broodmother Cannon; Plasma Repeater, Railgun, Tesla Coil,
  Plasma Cannon and Hive Carrier drop the word "Turret".

Changes
- Turrets aim at the middle of a mob's body, then its head when the body is hidden. The Sentry still aims at the head
  first, for its Precision Lock headshots.
- Turret shots hit the extra hitboxes of multipart mobs instead of passing through them. One shot hits a mob once, at
  the first of its hitboxes it meets; the mob itself takes the damage. A destroyed turret's blast no longer hurts such a
  mob again for each of its parts.
- Turrets shoot MmmMmmMmmMmm's Target Dummy by default, the ground-only ones too (the Interceptors only when it stands 10
  or more blocks above them), and players near the dummy see the turret's damage numbers and DPS on the action bar; a
  Never rule in the Targeting tab stops them.

Fixes
- No more flickering textures on the turret models.

For mod makers
- New server event dev.bastion.api.TurretHitEvent on the Forge event bus: posted right before a turret hit that has a
  real impact point (bullets, pellets, beams, bolts, slugs, a rocket's or capsule's direct hit, drone bullets), with the
  target, the hit point, the shot's direction, the weapon and the DamageSource the hit uses. Splash, fire and Tesla
  chains do not post it. On a multipart mob the target is the parent and getHitPart() is the part the shot met.
- Other mods' entities can join through the entity tags bastion:always_targeted and bastion:grounded (stands on the
  ground although its gravity is off).
```

## Changelog: 0.5.2

Never uploaded on its own: shipped inside 0.6.0. Built for ../Anatomy and ../Xersian (unreleased): the store changelog must not mention them.

```
Changes
- Turrets now aim at the middle of a mob's body, then its head when the body is hidden. The Gun Turret still aims at
  the head first, for its Precision Lock headshots.
- Turret shots hit the extra hitboxes of multipart mobs (Forge PartEntity) instead of passing through them. One shot
  hits a mob once, at the first of its hitboxes it meets; the mob itself takes the damage. A destroyed turret's blast
  no longer hurts such a mob again for each of its parts.

For mod makers
- New server event dev.bastion.api.TurretHitEvent on the Forge event bus: posted right before a turret hit that has a
  real impact point (bullets, pellets, beams, bolts, slugs, a rocket's or capsule's direct hit, drone bullets), with the
  target, the hit point, the shot's direction, the weapon and the DamageSource the hit uses. Splash, fire and Tesla
  chains do not post it. On a multipart mob the target is the parent and getHitPart() is the part the shot met (null
  for the mob's own hitbox).
```

## Changelog: 0.5.1

Uploaded to CurseForge and approved 2026-11-01. Jar = 0.5.0 + the camera-mod crash fix only, built from 27bb322.

```
Fixes
- The game no longer crashes on startup next to camera mods that change how the mouse turns the player (GitHub issue
  #1). Overwatch zoom still slows the mouse down.
```

## Changelog: 0.5.0

Also holds what was first planned as 0.6.0 (user 2026-10-31: the 0.5.0 upload should already have the real sounds, so
the 0.6.0 work ships as 0.5.0 and the roadmap moves down one number).

```
New: Fortress Turret Base
- A 3x3 base for huge weapon modules, on the floor only. It takes the 3x3 around the block you click; the hologram
  shows the spot, red where something is in the way. Breaking any of its nine blocks takes the whole base and drops
  it once.
- T1 to T3 with the same Tier Upgrade Kits: slots, regeneration and turn speed as on every base, 500 / 1,250 / 2,500
  HP. Its glow strips show the HP like the other bases' lights. T2 adds vented side blocks, T3 cooling fins.
- Destroyed, it blasts a little wider than the Large base; the modules drop, plus a Damaged Fortress Turret Base that
  the Part Assembler restores with three Repair Kits, at the tier it had. Mined, it keeps its contents.
- Made at the Part Assembler: a new part, the Fortress Frame (Part Workstation: 4 iron blocks, a diamond and a redstone
  block), two Heavy Base Plating, a Heavy Base Housing and a Heavy Servo Turntable.
- A Feed Hub feeds it when all nine blocks stand on the same 3x3 hub. Control Hub, Overwatch Link, the
  Turret Configurator, Jade and JEI work with it as with the Large base.

New: Javelin Missile Turret
- The first huge weapon, for the Fortress Turret Base: an armoured launch silo and a radar mast. Every 8 seconds it
  fires one big missile: gas pushes it half out of the silo, it waits there a moment, its engine lights and it climbs, slow
  at first, then faster and faster until it is gone. A few seconds later it drops straight down out of the sky on the
  thickest crowd of ground enemies in range (8 to 48 blocks) that stand under open sky. The target is marked from launch to impact: a hologram chevron
  over it and a ring on the ground that shrinks to the impact, red in the last second. A crowd a missile (any
  Javelin's) is already coming down on is passed over for the next shot while another crowd is in range.
- The missile follows its target while it stays under open sky; if it ducks under a roof, the missile comes down on its
  last open spot. The blast: 40 damage in the middle down to 15 at 6 blocks, only to what the turret may shoot, no
  block damage.
- Each shot takes a Javelin Missile (Ammo Workstation: 4 iron ingots, 2 TNT, a firework rocket and 2 redstone) and
  10,000 FE. It never fires under a roof, underground or in the Nether, and never at flying mobs.
- Made at the Part Assembler from three new parts: Javelin Silo, Javelin Radar Mast and Javelin Mount.
- Overwatch: aim at open ground and fire; the mark shows where the missile will come down, red where it can't.

New: Brood Cannon Turret
- The second huge weapon, for the Fortress Turret Base: a short fat cannon over a round brood chamber whose lit windows
  show folded spiders. Every 6 seconds it lobs an armoured capsule on a high arc (over walls, like the Mortar) onto
  enemies on the ground 6 to 32 blocks away. The capsule lands, opens like a flower, and three robot spiders climb out;
  one that comes down on an enemy's head deals it 10 damage. Against a crowd the capsules spread over it.
- The spiders (16 HP) hunt only what the turret may shoot, spreading over a crowd: a bite of 8 every second. They climb
  walls like spiders, so enemies up on a wall or a tower are in reach too, and leap at prey 2 to 5 blocks away (every
  3 seconds), biting as they land. With nothing left to hunt for 10 seconds they self-destruct, so none pile up after
  a fight. Hostile mobs go after them, so they also draw attackers off your base.
- At 0 HP a spider's eyes blink red and it leaps at the nearest enemy within 5 blocks and bursts on it (with none in
  reach it bursts where it is): 15 damage within 4 blocks, again only to valid targets. They keep fighting if their
  turret is destroyed; they are not saved when the area unloads.
- Up to 12 spiders per turret (capsules in the air count): at the cap it waits and spends nothing. The server config
  maxTurretUnits (96) caps all turret units in a dimension.
- Each shot takes a Brood Capsule (Ammo Workstation: 3 iron ingots, a copper ingot, 2 redstone and a spider eye) and
  4,000 FE. Made at the Part Assembler from three new parts: Brood Barrel, Brood Chamber and Brood Mount.
- Overwatch: aims like the Mortar (the arc shows where the capsule lands); press to fire.

New: Hive Carrier Turret
- The third huge weapon, for the Fortress Turret Base: a big hollow hive of honeycomb plating with a relay mast on
  top. While enemies are within 64 blocks it sends out a wave of three combat drones every 15 seconds; they fly out
  of the doorways in its side and climb away, and come home through the same doorways. Look in through a doorway:
  docked drones stand on racks inside, and between waves a new drone is welded together on each empty pad.
- A wave goes out only for enemies the drones can get at: under open sky, or in sight of the hive (over its cap or
  from its doorways). A mob in a cave or behind walls does not send them out.
- Drones (20 HP, 300 bullets) shoot whatever the turret may shoot within 32 blocks, flyers too: 3.5 damage, 10 shots
  a second. They patrol round the carrier. Out of bullets, below a quarter HP or shot down with an enemy in reach they
  dive kamikaze: 15 damage within 4.5 blocks, again only to valid targets. With nothing left to shoot they fly home,
  dock and wait; the next wave launches them again with fresh bullets for 1,000 FE each. Hostile mobs go after them
  (skeletons shoot them down). They keep fighting if the carrier is destroyed. Docked drones are saved with the
  carrier (mining the base keeps them, taking the module off gives them back as Hive Drone items); drones in flight are
  gone when the area unloads, and the next wave replaces them with new Hive Drones.
- Up to 9 drones per carrier, docked ones included: at the cap it waits and spends nothing. Each new drone takes a
  Hive Drone (Ammo Workstation: 2 iron ingots, 2 copper ingots, a redstone and a feather) and 2,000 FE. Made at the
  Part Assembler from three new parts: Hive Hangar, Hive Relay Mast and Hive Launch Bays.
- Overwatch: the carrier can be watched, not steered.

New: Research and the Turret Codex
- The Turret Codex: every player gets one the first time they join a world (it is also crafted from a book, an iron
  ingot and redstone). Right-click it: on the left the research tree in three tabs (Turrets, Workshop, Modules),
  growing from the early turrets up to the 3x3 ones, with what each card brings along (ammo, stations, tools) beside it;
  on the right a page for the card you pick: the item in 3D, its base
  and ammo, bars for damage, fire rate and range, its description, what it unlocks and what it still needs.
- Most recipes now need research first: the workstations, every turret but the four early ones, the bases, the tier
  kits, the modules (Mk1, Mk2 and Mk3 each), the Feed Hub, the Control Hub and the Overwatch Link. A turret opens its
  parts and its ammo with it. A card needs the cards below it, and a turret also the base of its size.
- Press Research on a card to pay its cost from your inventory: iron, copper and redstone for the first steps, gold
  for the later 1x1 turrets, diamonds for the 2x2 ones, diamonds and netherite scrap for the 3x3 ones. Creative players
  research for free.
- Research is shared by everyone in the world; a chat line tells everyone what was researched. Gear you got another
  way (loot, creative, another mod) still places and works.
- Worlds that ran before 0.5.0 start with everything researched; new worlds start from the early turrets.
- A locked recipe shows a padlock in its workstation (and in JEI, where its + button says why) and says what to
  research; a locked item's tooltip says so too.
- JEI: a Research page for every card with its cost, what it unlocks, what it needs and what it leads to (R on an iron
  ingot, U on a turret). The Codex's Recipe button opens JEI on the item.
- config/bastion-research.toml: every card's cost, research on or off, and the first-join Codex. Admins:
  /bastion research grant <card|all>, /bastion research revoke <card|all>, /bastion research list.

Changes
- The server config has fortressBaseHealthMultiplier (5.0: a Fortress has five times a standard base's HP) and
  maxTurretUnits (96: turret units, spiders and drones, alive at once in one dimension).
- config/bastion-turrets.toml is less than half as long (about 800 lines, was 2,100): each turret lists only the stats
  it uses (no aiming on the Tesla Coil, heat only on the Machine Gun and Plasma Repeater, and so on), with one comment
  line per stat. Numbers you changed stay; the unused lines go away on the first start.

Sounds
- Real sounds for the four early turrets and the Makeshift Turret Base (they were placeholders in 0.4.0); the Javelin
  Missile, Brood Cannon and Hive Carrier have their own from the start.
- The Javelin's silo doors hiss open when it finds a target and slam shut when it goes idle.
- Brood spiders skitter as they walk and climb.
- Arrow Launcher arrows thunk like vanilla arrows when they hit or stick (they were silent).

Fixes
- The Turret Configurator now copies and pastes settings on any block of a Large (or Fortress) Turret Base; before,
  only one of the Large base's four blocks worked.
- Glow on some base faces flickered with dark lines (the Large base's side panels); it is solid now.
- A comparator beside any block of a Large (or Fortress) Turret Base now updates when its ammo changes; before, only
  one beside the right block did.
- Damage sparks on a Large Turret Base come off all four sides, not only two.
- A turret's invisible hit box could be blown away by an explosion's knockback (or carried off by a mob) and stay
  there for good, far from its turret: mobs crowded round empty air attacking it. It now stays on its turret.
- Fungal Infection: Spore: the Howitzer's bombs, its landing stomp and its walking through walls deleted turrets (and
  the block under them) outright, whatever their HP. They now leave the turret and the block it stands on; the blast
  still damages the turret by its HP.
- The Part Workstation's row of tabs (one per turret) ran past the right edge of its screen; it now shows as many
  as fit with arrows at both ends (click them, or scroll the mouse wheel over the tabs).

Note
- The research sound is a placeholder for now.
- Clients need this version to join a 0.5.0 server (new blocks and items).
```

## Changelog: 0.4.0

```
New: early game turrets, made at the crafting table, no FE needed
- Makeshift Turret Base: a crate of wood, stone and iron (3 iron ingots, 2 logs, 4 cobblestone). Floor, wall or
  ceiling. 50 HP (server config makeshiftBaseHealth), no tiers, module slots, FE or Connector slot. Only the four
  turrets below fit on it, and they fit no other base. Cracks and wood splinters show its damage; nothing glows.
  Destroyed, it falls apart without a blast, drops an iron ingot and two oak planks, and the weapon and ammo are lost.
  Mined, it keeps its contents.
- Cobblestone Turret: a spring cannon. One cobblestone (or cobbled deepslate) per shot, 3 damage, a shot every
  0.75 s, 16 blocks.
- Snowball Repeater: a crank drum. 5 shots a second of 1.5 damage, one snowball for 4 shots, 14 blocks.
- Potato Shotgun: a spud gun. 5 chunks of 2 damage in a wide cone every 1.5 s, 10 blocks. Poisonous potatoes work
  too (no poison).
- Arrow Launcher (floor base only): a hwacha, an arrow box on a wheeled cart, always tilted up. One arrow fires a
  volley of 6 every 2.5 s on a high arc over walls, one onto the target and five around it, 3 damage each. Mobs on
  the ground 6 to 32 blocks away, never flyers. Any arrow: tipped arrows keep their effect, spectral arrows make the
  target glow; Creative Ammo fires plain arrows. The arrows fly through what the turret may not shoot, can't be
  picked up and vanish 10 s after they stick.
- The four have their own rustic models, shots, impacts and sounds, with no glow or light.
- Hoppers and pipes load them like any turret. An empty Makeshift Turret Base takes only early ammo, and the other
  bases never take it.
- JEI: a Turret Weapons page for each of the four and an information page for the base. Jade shows the base without
  a tier.

Changes
- config/bastion-turrets.toml has a section for each new turret (the Arrow Launcher's adds arrows per volley, ring
  radius, arc speed, gravity, drag and how long a stuck arrow stays). The server config has makeshiftBaseHealth (50).

Fixes
- A damaged turret base that does not regenerate (T1 by default) showed full-health lights after you rejoined or came
  back from far away.
- Rocket, missile and mortar shell smoke trails glowed at night; they are now as dark as the night around them (the
  exhaust glow still shines).

Note
- Clients need this version to join a 0.4.0 server (new blocks, items and an entity).
- The sounds of the four new turrets and the makeshift base are placeholders for now.
```

## Changelog: 0.3.2

```
New
- Overwatch: Rocket and Missile Launchers fire one shot per click while a tube is loaded (no waiting for the fire
  interval); R switches Single / Salvo.
- Missile Launcher under control: the crosshair's mob is locked (amber brackets); with none, the missile goes for a random
  enemy of the turret's filter and flies past what the filter spares. In Salvo, click a mob to lock a missile on it,
  12 locks launch the salvo (one mob can take several, shown as x3), right-click undoes the last lock.
- The camera HUD shows numbers: HP, ammo count, FE, tubes, heat, charge and reload.

Fixes
- Switching turret with the arrow keys keeps F5 and the zoom.
- No Jade popup while controlling a turret.
- Zoomed in, the mouse turns the view slower (like a spyglass).
- Missiles can no longer be locked on mobs the launcher cannot see.
- Creative and spectator players are never hit by controlled shots.
- The Control Hub map hint no longer gets cut off on the smallest screen.
- The arrow keys skip turrets your game has not loaded, instead of ending the control.

Note
- Clients need this version to join a 0.3.2 server (new network packets).
```

## Changelog: 0.3.0

```
New
- Overwatch Link: a Hub Connector with a camera and fire control, made at the Module Workstation. Shift + right-click a
  Hub Interface to link it, put it in a turret's Connector slot, then on the hub's map shift-click that turret and press
  Take control.
- You see from the turret (a raised third-person view, F5 for a sight over the barrel), aim with the mouse and fire with
  attack. Manual aim ignores turn speed; a controlled turret reaches 1.5x farther (server config
  overwatchRangeMultiplier) and fires even when switched off. Scroll to zoom, arrow keys to switch turret, sneak to
  leave; taking damage also ends it.
- The camera HUD shows HP, ammo or FE, heat, charge and reload, and marks where the shot really lands. Mortar shots show
  their arc and landing ring. Tesla Coils and Repulsor Domes can be watched.
- Jade and the turret GUI show who is controlling a turret.

Changes
- Right-clicking a Hub Interface opens its screen whatever you hold; shift + right-click links a Hub Connector or places a
  block.
- Gun, Shotgun and Sniper bullets are amber like the Machine Gun's (their sights and holograms keep their colours); the
  Shotgun's spent shells are brass.

Fixes
- A Machine Gun switched off mid-burst kept its barrels spinning.

Note
- Clients need this version to join a 0.3.0 server (new network packets).
```

## Changelog: 0.2.2

```
New
- JEI support: a recipe page for each of the 5 workstations (ingredients with counts, time, FE), a "Turret Weapons"
  page per weapon (its base, ammo and stats; press U on an ammo to see which turrets fire it), information pages for
  bases, kits, hubs and the Creative Power Source, and the + button that moves a recipe's ingredients into an open
  station.
- Jade support: look at a turret for its weapon, tier, HP and state (Shift: owner, modules, heat, target); at a
  workstation for what it makes and its progress; at a Feed Hub or Control Hub for what it feeds or reaches. Any block
  of a big machine shows the whole machine.

Note
- Clients need this version to join a server running it (new network packet).
```

## Changelog: 0.2.1

```
New
- Turret stats config: config/bastion-turrets.toml holds every turret's stats (damage, range, fire rate, ammo or FE
  per shot, turn speed, heat, ...) and its own numbers (charge time, blast radius, knockback, ...). Each value starts
  at the mod's own number; type another to change it (left at the mod's number, a datapack's value still counts).
  Saving the file applies it at once, no restart; on a server, the server's file counts.

Changes
- Repulsor Dome: the closer a mob is, the harder it is thrown: 6 blocks at the edge of its 9-block reach, one more
  per block closer (a mob right against the dome flies about 12).

Fixes
- A turret weapon set to 0 damage or a 0 blast radius (by a datapack) no longer breaks the health of the mobs it hits.
```

## Changelog: 0.2.0

```
New turrets
- Ion Rifle (standard base, FE): fires a fast blue ion bolt. Where it stops, an ion core zaps every valid target
  within 3 blocks with a beam for 5 damage, even through thin walls. 1,200 FE per shot.
- Plasma Repeater (standard base): rapid plasma balls you can watch fly, each splashing the targets around where it
  lands. Heats up and vents like the Machine Gun. 10 shots per Plasma Cell.
- Plasma Cannon (Large Turret Base): charges for a second, then fires a big slow plasma ball that explodes like a
  BFG: every enemy within 4 blocks takes up to 14 damage (half at the edge), the one it hits 18 on top. One Plasma
  Cell per shot.
- Plasma Cell: made at the Ammo Workstation; empty cells refill at the Charging Station.

New: Turret Control Hub
- Build a 3x3x3 cube (all parts made at the Module Workstation): a Hub Interface in the middle of one side at eye
  level, Hub Casings (8 per craft) with at least one Hub Power Port, and a Satellite Uplink on top. Right-click an
  unfinished Interface and a hologram shows what is missing.
- Hub Connector (4 per craft): right-click the Interface to link a stack, then put one in a turret's new Connector
  slot. Only turrets holding a connector linked to that hub show up in it.
- The hub screen shows those turrets within 1, 3x3 or 7x7 chunks (Satellite Uplink T1/T2/T3) on a map and in a list,
  coloured by health, with ammo and state. Click one to open its own screen from the hub (swap modules, top up ammo,
  change targeting), or select many and change categories, priority, mob rules, trusted players or on/off at once.
- Runs on FE: 20 / 60 / 150 FE per tick (T1/T2/T3) from a 200,000 FE buffer filled through the Power Ports (up to
  2,000 FE/t each). Out of FE it goes OFFLINE and comes back once it holds 5 seconds of upkeep.

New sounds
- Every turret has real sound effects now instead of placeholders: shots, charge-ups, reloads, rocket and missile
  flight, blasts, plus muffled versions you hear from far away. The Machine Gun spins up, fires one solid barrage and
  winds down; Rocket and Missile Launchers clank as each round slides in; the Large Turret Base has its own
  destruction sound.
- Mobs hit by turrets groan at most twice a second and quieter (server config turretHurtSoundInterval and
  turretHurtSoundVolume): before, every single bullet played a hurt sound. Death sounds are unchanged.
- Removed for now: bullet impact sounds, and the Mortar shell's falling whistle (shells now fall silently).

New
- Upgrade modules come in Mk1, Mk2 and Mk3 (x1.5 / x2 of Mk1, Penetrator +1/+2/+3): upgrade the one you have at the
  Module Workstation (2 diamonds + 4 redstone, then 1 netherite scrap + 2 diamonds + 1 amethyst shard). One of each
  kind per turret, whatever its Mk.
- Rocket Launcher: Salvo mode (fire-mode button in the turret screen, like the Missile Launcher). It waits for all 4
  tubes, fires all four together, side by side, at its target, then reloads one tube at a time: same damage per
  second as Single, all in one burst.
- Placement hologram: holding a Large Turret Base or a multi-block workstation shows a see-through model and a box
  per block where it will go, red where something is in the way.
- Health lights: a turret base's lights turn yellow below half HP and blink red below a quarter, with sparks (the
  weapon keeps its glow); before, it only blinked red under 30%. The base lights are bigger: tall window slits and a
  thicker energy ring (the Large Base ring no longer spins, its straight bars cut through the body as they turned).
- Creative tab: Turret Base and Large Turret Base also come ready-made at T2 and T3.
- Modules: hold Shift on a module to see which turrets it actually does something on (e.g. Coolant Loop: Machine Gun).

Compatibility
- Guns from other mods (tested: TaCZ) now hit turrets: their bullets used to fly through. Owner protection still
  applies, so only turrets that are not yours (or hostile mobs) can break them.
- Fungal Infection: Spore: its mobs are shot by turrets and attack them like any other hostile mob.

Changes
- Repulsor Dome reaches 9 blocks (was 7); it still throws them about 6 blocks.
- A destroyed turret (0 HP) now loses its weapon module and its ammo; only the modules drop. The base always drops as
  a Damaged Turret Base that remembers its tier: restore it at the Part Assembler with a Repair Kit and it comes back
  as T1, T2 or T3 (before: everything dropped and the base only fell one tier). Mining your own base still keeps all.
- Mortar: blast damage 6 -> 20 (a shell now kills a plain zombie where it lands).
- Burning (Flamethrower and Mortar fire patch): 1.5 -> 3 damage per second.
- Lighter camera shake: Rocket Launcher launches and explosions and the Repulsor Dome burst shake much less, and
  shakes from several turrets no longer add up (many turrets firing at once shake like the strongest one).

Fixes
- Leaving and rejoining a world with several Large Turret Bases could hang the world load forever.
- Turrets now hit a mob pressed right against the muzzle (the shot started inside it and passed through).
- Railgun: the ion trail no longer flashes through and past the target for a moment before the hit shows; it stops
  where the slug lands from the first frame.
- Railgun: ignored mobs on the ground a few blocks away when it stood on a raised base (it could only dip 10°, now
  30°), and its slugs vanished when fired downward near the bottom of the world (superflat worlds). The second fix
  covers every bullet weapon.
- Workstations: placing one no longer builds its upper/back blocks around a mob or pet standing there (it
  suffocated).
- Feed Hub: an ammo item a turret refused at the last moment could vanish; it now stays in the hub.
- Textures: a few small faces showed the wrong strip of their texture (Machine Gun fan blades and barrel rings,
  Flamethrower fuel pipe, Part Workstation bottom drawer and one wrench on its tool board).
```

## Changelog: 0.1.1

```
New turrets (no damage, FE-powered): they push mobs away from your turrets, which can't shoot what hugs their barrels.
- Repulsor (standard base): turns to its target, charges, then a wave of force throws every valid target in a 35°
  cone up to 5 blocks out about 4 blocks back, several at once. Walls stop it. 500 FE per push, every 1.5 s.
- Repulsor Dome (Large Turret Base): a dome of force bursts out and throws every valid target within 7 blocks about
  6 blocks away, through walls. 2,000 FE per pulse, every 4 s.
- Heavy mobs (server config "repulsorHeavyMobs": iron golem, ravager, warden by default, add modded ones): the
  Repulsor leaves them alone, the Dome throws them 60% less far ("repulsorHeavyMobPush").
- Both: only valid targets (you, pets and villagers stay put), parts and recipes at the Part Workstation / Part
  Assembler.

New block: Feed Hub
- Mount turret bases on its faces and feed only the hub (pipes, belts, funnels, hoppers, Mechanical Arms): it hands
  the ammo out to the turrets whose weapon takes it, the emptiest first, and keeps what doesn't fit yet in a 9-slot
  buffer. Made at the Module Workstation.
- Feed Hubs placed together merge into one block, up to 3x3x3 (square base, never taller than wide), with one frame
  and glow line around it. The structure shares its slots (9 per block) and stores FE (50,000 per block, up to
  4,000 FE/t in per block) for the energy turrets on it. Large Turret Bases standing on top of a 2x2 or wider
  structure are fed too. Breaking one block drops only its own slots; the rest re-forms.
- GUI with a Summary tab (size, turrets, energy, ammo totals) and a scrolling Storage tab.

Fixes
- Shift-clicking ammo into a turret's GUI onto a stack already there, or taking only part of a stack out (inventory
  nearly full), was not saved: after a reload the rounds put in were gone, or the ones taken came back.
- Creative Power Source: cables and pipes that pull energy (Pipez, Mekanism, ...) now connect to it and draw endless FE.
```

## Changelog: 0.1.0-beta.4

```
New turrets (Large Turret Base):
- Railgun: the anti-boss gun. Each shot takes a Rail Slug and 8,000 FE. The coils light up one by one,
  electricity crawls over the barrel, then a slug flies at 40 blocks per tick: 60 damage that ignores armor,
  double against bosses, and a shockwave that throws mobs around the impact away. Always aims at the
  biggest target in range.
- Mortar: lobs shells on a high arc over walls at mobs on the ground (never flyers). It shells the spot where
  its target stands, so it's best against crowds; a lone mob that keeps walking gets away. Each shell leaves a
  3x3 fire patch for 5 seconds that burns everyone standing in it, you and your animals too, and sets
  burnable blocks on fire with real fire (server config "mortarBlockFire" turns that off).
- New ammo: Rail Slugs and Mortar Shells (Ammo Workstation). New parts for both turrets.

Balance:
- Tesla Coil: lightning now hits up to 5 targets per discharge (was 2), at most 2 bolts per target.
  A lone mob still takes 2 bolts (20 damage). FE cost unchanged (3,000 per discharge).
- Shotgun: 5 damage per pellet (was 2.5). Point blank, one blast kills a zombie.
```

## Changelog: 0.1.0-beta.3

```
- Missile salvo trails no longer zigzag: each trail ends at its own missile's blast.
- Homing missiles fly smooth arcs instead of weaving around targets thrown by blasts.
```

## Changelog: 0.1.0-beta.2

```
- Rockets and missiles leave smoke trails: thick grey smoke behind rockets, white contrails behind missiles, a hot
  exhaust glow at the nozzle. The smoke widens, drifts and fades over about two seconds.
- New Autoloader module: +40% reload speed for the Rocket and Missile Launcher.
- Rockets and missiles explode where they hit a mob's body, not at its feet.
- Turrets pick their next target the moment the current one dies. The Flamethrower keeps its flame on while it
  swings to the next mob, the Machine Gun keeps firing through short swings.
```

## Changelog: 0.1.0-beta.1

```
First public beta.
- 9 turret weapons: Gun, Machine Gun, Shotgun, Sniper, Rocket Launcher, Flamethrower, Laser Rifle,
  Missile Launcher and Tesla Coil.
- Turret Base (floor, wall, ceiling) and Large Turret Base (2x2), tiers T1-T3, HP, repair, destruction.
- Targeting filters, owner/trusted protection, redstone control, Turret Configurator.
- 9 modules, incl. the Shotgun-only Choke Module.
- Ammo automation (hoppers, Create belts/funnels/chutes, Mechanical Arms with Create).
- 5 FE-powered workstations for survival crafting: Part Workstation, Part Assembler,
  Module Workstation, Ammo Workstation, Charging Station.
- Gun, Machine Gun, Shotgun and Sniper fire bullets with travel time; turrets lead moving
  targets; bullets fly through non-targets.
- Built for big bases (load-tested with 400 turrets firing).
- Custom VFX for every weapon. Sounds are placeholders.
```

## Gallery captions


| File                  | Title            | Description                                                                  |
| --------------------- | ---------------- | ---------------------------------------------------------------------------- |
| 01_laser_rifle_beam   | Laser Rifle      | One beam through every valid target in line.                                 |
| 02_laser_rifle_charge | Charging up      | Light gathers at the emitter before the shot.                                |
| 03_tesla_coil         | Tesla Coil       | Lightning into up to five targets at once, powered by FE.                    |
| 04_night_defense      | Night defense    | Flamethrower and Tesla Coil holding a line.                                  |
| 05_missile_salvo      | Missile salvo    | 12 homing missiles spread over every target in range.                        |
| 06_rocket_explosion   | Rocket Launcher  | Custom explosions that only hurt valid targets.                              |
| 07_floor_wall_ceiling | Any surface      | Turrets mount on floors, walls and ceilings.                                 |
| 08_create_automation  | Automation       | Create belts and Mechanical Arms keep turrets loaded.                        |
| 09_workstations       | Workstations     | Five FE-powered machines make every part, weapon and round.                  |
| 10_part_assembler_gui | Part Assembler   | Recipe list, 3D preview, have/need, energy and progress.                     |
| 11_repulsor_dome      | Repulsor Dome    | A dome of force throws every mob within 9 blocks away from your turrets.     |
| 12_railgun_charge     | Railgun charging | The coils light up, then electricity crawls over the barrel before the shot. |
| 13_early_turrets      | Early turrets    | Four rustic turrets for the Makeshift Turret Base, made at a crafting table. |
| 14_arrow_launcher     | Arrow Launcher   | A hwacha: one arrow fires a volley of six high over walls.                   |
| 15_spectral_volley    | Spectral volley  | One arrow at the feet, five around; spectral arrows make the target glow.    |
| 16_makeshift_mounts   | Makeshift bases  | Makeshift Turret Bases on a floor, a wall and a ceiling.                     |
| 17_fortress_base      | Fortress base    | The 3x3 Fortress Turret Base, built for the huge turrets to come.            |
| 18_javelin_launch     | Javelin launch   | Pushed half out of its silo, the missile ignites and climbs out of sight.     |
| 19_javelin_strike     | Javelin strike   | Straight down on the marked crowd: a huge blast that spares the cow.          |
| 20_brood_spiders      | Brood spiders    | Robot spiders out of a Brood capsule go for the husks behind the wall.        |
| 21_hive_carrier       | Hive Carrier     | A wave of combat drones flies out of the hive's side doorways.                |
| 22_hive_inside        | Inside the hive  | A new drone, built between waves, ready on its pad inside the hive.           |


Featured image: `01_laser_rifle_beam` (or the generated banner below).

## Image prompts

Reference images (in-game, cropped from the screenshots) are in [reference/](reference/). Always attach them so the
generated turrets match the mod's models:


| File                                              | Shows                                                             |
| ------------------------------------------------- | ----------------------------------------------------------------- |
| `ref_all_turrets.png`                             | all six on one sheet: use this when the tool takes a single image |
| `ref_gun_turret.png`                              | Gun Turret on the standard base (best match for the icon)         |
| `ref_rocket_launcher.png`, `ref_flamethrower.png` | other standard-base weapons                                       |
| `ref_tesla_coil.png`, `ref_missile_launcher.png`  | the large 2x2 base weapons                                        |
| `ref_laser_rifle.png`                             | Laser Rifle barrel close-up with its focus rings                  |


Put any title text on afterwards in an editor: generated lettering is unreliable.

**Icon / logo** (square, 1:1, export 512x512; must still read at 64x64). Attach `ref_gun_turret.png` (+ `ref_all_turrets.png`):

```
Game mod icon. Recreate the turret from the reference image as faithfully as possible: same blocky voxel shapes
built from cubes, same dark gunmetal grey armor plates, same thin glowing cyan accent lines in the same places,
same octagonal tower base with the dark ring under the weapon head, same long barrel. Keep the Minecraft-like
pixel textures, do not smooth or redesign it. Show it alone at a three-quarter angle, barrel aimed slightly toward
the viewer, centered and filling about 80% of the frame. Bold clean silhouette, strong cyan rim light, dark navy to
black radial gradient background with a soft cyan glow behind the turret. High contrast, no text, no logo, no watermark.
```

Negative prompt (if supported): `text, letters, watermark, Minecraft logo, Mojang, realistic photo, people, smooth curved surfaces, different turret design, extra barrels, blurry, busy background`

**Banner / featured image** (16:9, 1920x1080). Attach `ref_all_turrets.png` (+ `ref_tesla_coil.png`, `ref_missile_launcher.png`, `ref_laser_rifle.png` if allowed):

```
Wide cinematic scene in a blocky voxel Minecraft style at dusk. A stone fortress wall defended by the turrets from
the reference images, reproduced faithfully (same blocky shapes, dark gunmetal plates, thin glowing cyan lines, no
redesign): the Laser Rifle turret fires a bright red beam, the Tesla Coil on its square base arcs blue-white
lightning into blocky zombies, the Missile Launcher with two 6-tube pods fires a salvo with smoke trails. Orange
explosion glow on the ground, dark blue sky, soft volumetric light, low dramatic camera angle. Keep the left third
of the image calm and dark for a title. No text, no logo, no watermark.
```

If the result drifts from the models, regenerate with a stronger reference weight (where the tool has one) or a
single reference instead of the sheet.

## Before you press publish

- [ ] Test the built jar outside the dev environment: a clean CurseForge or Modrinth app instance with Forge 1.20.1,

  GeckoLib and one FE mod. Craft a station, power it, make a turret in survival.
- [ ] Join that instance's world from a dedicated server (`./gradlew runServer` or a real server) with the same jar.
- [ ] Repo public (or remove the issues link from DESCRIPTION.md).

