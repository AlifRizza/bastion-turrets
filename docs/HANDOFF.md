# Bastion Turrets — Session Handoff (2026-10-24, 15:30 WIB)

Read this first in a new session, then `CLAUDE.md` and `docs/PLAN.md` (the spec). Manual test list: `docs/TESTING.md`.
Store/upload material: `docs/release/` (DESCRIPTION.md, DESCRIPTION.curseforge.html, UPLOAD.md, icon.png, screenshots).

---

## 0. Where we stopped

**NOW (2026-12-24): 0.6.3 plasma overhaul, part 1: the Plasma Repeater's path** (spec and plan `2026-12-23-plasma-repeater-overhaul*` in
`docs/superpowers/`, user "setuju" 23:48, "native" 23:55, Hyperion blockout approved 2026-12-24 00:01), committed 2026-12-24 (not pushed, not uploaded), `mod_version`
0.6.3. Ledger `.superpowers/sdd/2026-12-23-plasma-repeater-overhaul/progress.md`. `turret/Superheat` (server map like `TurretStun`: stacks,
armour and speed modifiers, `LivingHurtEvent` bonus, molten state; shared numbers in `BastionConfig` superheat*), `Hitscan.aside` (plasma hits
put vanilla's hurt cooldown back, `LivingEntityAccessor`), `PlasmaRepeaterWeapon.heat`; `HyperionArrayWeapon` adds `weapon/Meltdown` (queue per
dimension, 8 bursts a tick, chain = 3 stacks to the 2 nearest; no endless chain because molten mobs take no stacks). PROTOCOL 18 (`SuperheatSync`;
`MeltdownBurst`, a TurretEvents kind). Client `SuperheatEffects`: every hot mob is drawn a second time through its own renderer into a
`VertexConsumer` that keeps the faces and lays cracks on them (`BastionRenderTypes.modelHeat`, equal depth, premultiplied; sheets
`gen_textures.py superheat`), so any mod's mobs work; a renderer that throws is left out (`REFUSED`). Dev scene `-Pshowcase=superheat`.
Final review Opus 5.6 xhigh 2026-12-24 01:20: 3 important, 11 minor, all fixed 01:47, 685/685.

**Part 2: the Plasma Cannon's path** (user 2026-12-24 01:49 "lanjut plasma cannon lgsg, saya mau tinggal tidur": built without asking; spec and
plan `2026-12-24-plasma-cannon-overhaul*`, ledger `.superpowers/sdd/2026-12-24-plasma-cannon-overhaul/progress.md` with my rulings), in the same
commit. `weapon/Implosion`: where a Cannon's ball ends a well opens for `pull_ticks`; each tick it sets the speed of every valid target in
`pull_radius` so all arrive as it ends, in a disc by room per mob (vanilla cramming hurts over 24 in one spot, and hundreds shoving stall the
server; cramming damage is cancelled for 3 s), then collisions (`slam_damage`), blast, `turret/Searing` (turret_sear bypasses armor; own map,
`SearSync`). A holding well (Supernova) lifts and swings them, Endermen cannot teleport. Mobs without AI do not move (vanilla). `SupernovaCannonWeapon`:
densest crowd (`ClusterBatteryWeapon.densest`), the ball flies through whom it meets and ends at the aimed distance (`Bullets.fire` with a range),
fragments = bullets that meet no one + `StaticFields.Kind.PLASMA`. `ammo_per_shot` over 1 works now (it took one item at most). Impact kinds IMPLOSION,
PLASMA_BLAST, SUPERNOVA, PLASMA_POOL. Client `ImplosionEffects` (vortex and web textures from `gen_textures.py`), `SearEffects`; `gyro_0..2` bones turn in
`WeaponModel`. Dev scene `-Pshowcase=cannon`. Final review Opus 5.6 xhigh
2026-12-24 02:49: 2 important, 9 minor, all fixed, 701/701. The Supernova's look, name and numbers were mine; the user played all five plasma turrets (11:45–11:52) and said "commit" at 12:02.

**0.6.4: the Repulsor's path, committed 2026-12-24 (not pushed, not uploaded), `mod_version` 0.6.4** (native, user 12:12; ledger `.superpowers/sdd/2026-12-24-repulsor-upgrades/progress.md`; spec `docs/superpowers/specs/2026-12-24-repulsor-upgrades-design.md`, user "setuju" 12:02): Repulsor Mk2 is new, the Repulsor
Dome becomes its Mk3, both send enemy projectiles back. `weapon/Deflector`: every projectile a living thing shot is tracked from EntityJoinLevelEvent (its shooter kept);
turrets put themselves on guard in `WeaponType.tick`, projectiles are looked at when the next level tick starts, along the way they are about to go. A deflected
one has no owner any more (`ProjectileAccessor`: vanilla's setOwner(null) does nothing) and hurts only the turret's targets (ProjectileImpactEvent, and
LivingAttackEvent for TaCZ and blasts). Params `deflect_*`, `heavy_push`; config `repulsorIgnoredProjectiles`; PROTOCOL 19 (`DeflectEvent`). Client
`DeflectEffects` (`vfx/deflect_cells.png`). Dev scene `-Pshowcase=deflector`, `-PstressArrows=8`. Also fixed `ClusterBatteryWeapon.densest` (an edge mob
could tie with a crowd's middle and win by being nearer; it is in the committed 0.6.3). Final review Opus 5.6 xhigh 2026-12-24 13:34: 0 critical, 6
important, 7 minor, all fixed (friends are left out in `ProjectileMixin` canHitEntity), 728/728 at 14:00. User 14:03: Mk1 and Mk2 throw harder up close, like the Dome (729/729 at 14:12). The user got 0.6.4-test jars for the PC at 14:16 and said "commit" at 14:46. Makeshift turrets never get upgrades, Fortress ones probably not (Mk2 at most).

**0.6.5: the Longshot's path, committed 2026-12-24 (not pushed, not uploaded), `mod_version` 0.6.5** (spec and plan `2026-12-24-longshot-upgrades*`, user "setuju" 14:46, "setuju, native" 15:27,
Reaper blockout approved with it; ledger `.superpowers/sdd/2026-12-24-longshot-upgrades/progress.md`). `SniperWeapon.Round` (armor_pierce = a transient MULTIPLY_TOTAL armor
modifier around one hit, then the mark), `turret/HuntersMark` (one mark per entity, the last marker's; damage type tag `bastion:turret` plus units and Volley arrows by
direct entity), `turret/DamageBonus` (the one LivingHurtEvent listener: Superheated + mark), `ReaperWeapon` + `weapon/Ricochet` (server legs after the first bullet's hit, plain
data). PROTOCOL 20 (`MarkSync`, `RicochetLeg` in TurretEvents). `TurretBaseBlockEntity.muzzleBefore`: a shot starts just before a target inside the barrel's length, all weapons.
Client `MarkEffects` (through walls: own depth shard, vanilla's NO_DEPTH_TEST does nothing in the level pass), `RicochetEffects` (curve, ribbon, slashes, muzzle flash),
vanes in `WeaponModel`. Dev scene `-Pshowcase=longshot`. GameTests fire by hand from tick 3 on (in tick 0 the area's entities may not be found yet).
Final review Opus 5.6 xhigh 2026-12-24 16:27: 0 critical, 2 important, 2 minor, all fixed (the Reaper's turns keep to the filter under Overwatch too), 762/762, also with TaCZ and Spore
(one run there had `manualPickOnPartReturnsTheParent` fail once, not reproduced, cause unknown). Played by the user 17:28-17:31 ("beeeestt").

**0.6.6: the Mortar's path, committed 2026-12-24 (not pushed, not uploaded), `mod_version` 0.6.6** (spec and plan `2026-12-24-mortar-upgrades*`, user "okee setuju" 17:41, "setuju native commit, amaze me bro" 17:44; ledger
`.superpowers/sdd/2026-12-24-mortar-upgrades/progress.md`). `FirePatches`: round, optional target filter (null = burns everyone: the Mortars; the storm's trail: valid targets, lights nothing).
`MortarWeapon`: volleys (`shells`, `shell_interval`, `WeaponState.volleySpots`); Volley Launcher and Brood Cannon inherit from it and have neither. `FirestormWeapon` + `weapon/Firestorm` (storms as
plain data per level; `GRIPS`: whom one whirls or threw lately), `Repulsion.lift` (size and weight). PROTOCOL 21 (`StormSync` in TurretEvents, FIRE_PATCH carries its radius, FIRESTORM_BLAST).
Client `MortarEffects` (rewritten: flipbook tongues, char and cracks, rim), `FirestormEffects` (funnel, ribbons, clouds, skirt; `BlastWaves.cloud/halo/View` shared). Dev scene `-Pshowcase=firestorm`.
Final review Opus 5.6 xhigh 2026-12-24 19:14: 0 critical, 7 important, 9 minor, all fixed (storm and extra shells keep to the filter under Overwatch, fires stop at walls, cut volleys still reload); 790/790, also with
TaCZ and Spore. User 19:43: mobs circle the storm for 2.5 s before they are flung (`WHIRL_TICKS`), knee-high flames, scorched ground with
small embers instead of glowing cracks; 790/790 at 19:58. GameTests wait for their chunks with `gametest/Loaded.await` (entities are found only once a chunk ticks; two old tests failed that way on a busy Mac).

**0.6.7: the Railgun's and the Hydra's paths, committed 2026-12-25 (not pushed, not uploaded), `mod_version` 0.6.7** (spec and plan `2026-12-24-railgun-hydra-upgrades*`, user "setuju, native" 20:40; ledger `.superpowers/sdd/2026-12-24-railgun-hydra-upgrades/progress.md`).
`turret/Fracture` (in `DamageBonus`), `RailgunWeapon.giant/multiplier` (param `giant_health`; Mk1 has none: boss tag only), `OblivionWeapon` + `weapon/ThroughWalls` (a ray by the thickness of what it crosses; never loads a chunk), `TurretStun.stagger`
(cancels the mob's tick, bosses too), `MissileLauncherWeapon.tubes` (param `tubes`; tubes 12-15 sit above the pods, `tools/blockout/hydra_mk2.py` adds them to the hand-edited geo), `HarbingerWeapon` + `TurretRocketEntity.swarm` (climb, weave, turn tighter close by).
User adjustments 2026-12-24 22:53: the Harbinger never turns (turn_speed 0; the base then holds yaw 0, under Overwatch too), the Rail-Cannon's wave deals `shock_damage` (0.5) of the base damage to
foes within 6 blocks of whoever is on the line (once a shot; full damage only on the line), `TargetFilter.minHealth` (Status tab, all three railguns: `RailgunWeapon.canTarget`; 0 = everyone; the two Railguns' slugs fly past
smaller ones to their target, a controller's slug and the Rail-Cannon's line hit whoever is there), and `client/render/SoftBeam` draws every beam, tracer, bolt and the rails' trail (width per point, no edge, rounded ends; `TrailRenderer.segment` is left for the Overwatch arc and the charge streaks). Dev scene `-Pshowcase=beams`.
PROTOCOL 22 (`FractureSync`, `RailBeamEvent`, 16 locks, MICRO_BLAST). Client `FractureEffects`, `OblivionEffects`, `SwarmEffects`. Dev scene `-Pshowcase=railhydra`.
Two final reviews by Opus 5.6 xhigh (2026-12-24 22:02: 1 critical, 4 important, 9 minor; 2026-12-25 01:02 on the fixes, the adjustments and the rockets: 3 important, 5 minor), all fixed.

**0.6.8: the Ion Projector's path and the rolling Brood capsule, committed 2026-12-25 (not pushed, not uploaded), `mod_version` 0.6.8** (spec and plan `2026-12-25-ion-upgrades*`; the user chose the web and "A saja" 00:00 and went to sleep 00:52: spec details, shape and
looks are decided by Claude and wait for the user's verdict; ledger `.superpowers/sdd/2026-12-25-ion-upgrades/progress.md`). `IonRifleWeapon.Field` has `jumps` (param `field_jumps`; the Mk1 has none) and waits in `JUMPS`; an
`IonField` with bullet `JUMPED` is such a jump. `IonResonatorWeapon` (still, `pivot_height` = the sphere) + `weapon/IonWebs`: webs per level, `LivingDamageEvent` collects the blows on tied foes, shares are dealt at the end of the
tick by attacker, or by DamageSource without one (whoever it hit itself gets no share of it), damage type `turret_resonance` (bypasses armor), `unshared()` marks the web's own damage; burns are not shared, an attacker's blows in one tick count as one, whoever moves 5 blocks in a tick is let go (`ResonanceBurst` with radius 0); links, zone, blasts and the Mk2's jump keep to the filter under Overwatch. PROTOCOL 23 (`IonWebEvent`, `ResonanceBurst`). Client
`IonWebEffects`: everything is a standing wave (strings, film, sphere, three-ring bursts). Sounds `ion_sfx()`. Dev scene `-Pshowcase=ionweb`. GameTests that add steps from within a step use `gametest/Later` (vanilla's map breaks).
`IonResonatorWeapon.spread()` ties those farthest apart, seen from above, the target's level first (user 12:00: a wide web). Nothing that lands with a hit may ring (user 11:31, 11:38): burst, jump, shot and web are Tesla, Ion and Dome takes.
**0.6.9: fixes and adjustments, committed and pushed 2026-12-25, `mod_version` 0.6.9, the version for CurseForge (live there before it: 0.6.0; merged changelog in `docs/release/UPLOAD.md`)** (user 15:36, six points; full words and log at the end of `.superpowers/sdd/2026-12-25-ion-upgrades/progress.md`; "okee commit, push, waktunya upload curseforge" 17:15). Next: 0.7.0 hybrids. `TurretBaseBlockEntity.tickServer` cools before
it returns for a switched-off turret. `DamageBonus.onSlug` / `onSlugThrough` (LivingHurtEvent HIGHEST and LOWEST): a TURRET_RAIL hit on a mob with parts (`AnatomyCompat.hasParts`: Forge multipart or an Anatomy host, looked up by class name)
gets back what a body-part library took off it. `Bullets.Bullet.stop()`; `PlasmaCannonWeapon.launch` takes whom the ball collapses on (Supernova: its target, or anyone within half the pull radius of its mark; steered: anyone); fragments look for
the ground up to 96 blocks down. Reaper `turns` 7, `turn_bonus_max` 2.75. `OverwatchArc` and `ThunderEffects` rewritten (`BastionRenderTypes.smoothThrough`, `gen_textures.py storm_figure/storm_haze/storm_wave`, a field is laid on whole block columns). Dev scene `-Pshowcase=storm`.
Final review Opus 5.6 xhigh 17:22: 0 critical, 1 important (fragments beside a wall ended in the air: each looks for its own ground now), 4 minor, all fixed. A shot that a Mourn's barrier stops now tells its weapon (`Bullets.step`). Anatomy cancels a hit through the gaps of a Mourn on purpose.
Known, vanilla: a large base that breaks makes every mob near find its way anew (~250 ms with 300 zombies).

Also in 0.6.8 (user 12:50): the Brood capsule is a loose body that rolls, hatches at rest and shatters (`BroodCapsuleEntity`, `ShellShards`, `pod_sfx()`, dev scene `-Pshowcase=pod`; see the Brood Cannon entry below).
Reviews Opus 5.6 xhigh 2026-12-25: 02:23 (1 critical, 4 important, 7 minor) and 14:13 (1 critical, 1 important, 10 minor; `review.md`, `review2.md`), all fixed; 877/877 with TaCZ and Spore.

**NOW (2026-12-22): 0.6.2 Salvo Pod upgrades (spec `docs/superpowers/specs/2026-12-22-turret-upgrades-salvo-pod-design.md`, user
"setuju tapi tidak ada batas damage per mob" 14:00; plan `docs/superpowers/plans/2026-12-22-turret-upgrades-salvo-pod.md`,
"native" 14:02; Mk3 blockout "setuju" 14:28), committed 2026-12-24 (not pushed, not uploaded), `mod_version` 0.6.2.** Ledger with rulings:
`.superpowers/sdd/2026-12-22-turret-upgrades-salvo-pod/progress.md`. Salvo Pod Mk2 (`rocket_launcher_mk2`, type rocket_launcher,
12 + 16 r 4.5; param `salvo_reload_interval` 27, absent on the Mk1 = its fire_interval; geo `mk2_armor`/`mk2_mag`/`mk2_stripe`); its
rockets leave shrapnel: `StaticFields.Kind.SHRAPNEL` (turret_shot, no stun, r = splash_radius, 30 ticks, 2 every 10),
`ShrapnelEffects` (streaks and a ring, no particles). Mk1 renamed "Salvo Pod Mk1". Devastator Cluster Battery
(`cluster_battery_turret`, Large, `ClusterBatteryWeapon`): `plan()` = roof check (split 12 up, or a block under the roof, least 4),
4 split points, one flight time for all (usual arc, steeper, then flatter), each path ray-cast from its own tube mouth; `sight` caches it 10 ticks
(`WeaponState.volley`), `rank` = `densest` (4-block cubes, linear) minus crowds under a volley in flight, 12 roomy spots a search, the next
search goes on after them when none was reachable (`missedSearches`);
`onFire` 4 `TurretRocketEntity.cluster(..)` (type `turret_cluster_rocket`), each `release`s 6 `Bullets` with a `Bomblet` hit
(`BastionExplosion` 80 r 3.5, user 15:31 "naikkan lagi damagenya" after a test on 50 HP zombies, was 32; no cap per mob). Ammo: ammo_per_shot 1 + `takeOneAmmo` for the other three (param `rockets`), `outOfAmmo`
under 4. 60 ticks before each volley it re-picks its crowd (`retarget()` in tick() now
searches again in the same tick). PROTOCOL 17 (`ClusterSplit`, a TurretEvents kind; impact kinds SHRAPNEL
15, BOMBLET_BLAST 16). Client: `ClusterEffects`, arcs and area in `OverwatchArc`; the HUD's barrel mark is off for every
`picksFeet()` weapon. Model `design_weapons.cluster_battery` (CB_* = the weapon's TUBE_MOUTHS), `tube_z` steps its octagon ends 0.06
(0.01 z-fights when tubes nest). Sounds `cut_sfx.py cluster_sfx()`, listen `build/sfx-sheets/062_cluster_schedule.wav` (not heard by the
user yet). Load, server only, 300 husks: 5 batteries 5.1 / 4.3 ms a tick, none 4.3 / 4.2.
Final review Opus 5.6 xhigh 2026-12-22 14:52: 3 important, 14 minor, all fixed. Showcase not run (no auto-open client): user runs
`-Pshowcase=upgrades`. Shockwaves on all rocket-type blasts (user 15:38 "efek impact
yg sekarang kaya kurang", 15:40; the first version's bubble was the Repulsor Dome's mesh, user 15:50 "persis dengan repulsor", so rebuilt after reading
up on game explosions: fast, ragged, burning out): `client/BlastWaves` from `ClientPacketHandler.rocketBlast` (radius = the
event's scale x 3.5): flash, fire and smoke clouds, jets, fire front, ground dust, one `Look` per kind; one wide front per Cluster Battery volley
(`ClusterEffects.VOLLEYS`). Client only, no test; checked in an offline mock-up, not in game by me.
User 17:15 "masih keliatan blocky vanilla": the 32 px fireball and smoke particles (nearest-filtered atlas) are gone from these blasts; fire and
smoke are 160 px ray-marched flipbooks (`gen_textures.py blast_sheets`, needs scipy) drawn through `BastionRenderTypes.smoothLit/smoothGlow`
(vanilla's other shaders discard alpha < 0.1, a hard edge). `*_EXPLOSION` presets keep sparks, light, shake. Hive kamikaze uses it too.
User 17:45 "sudah bagus banget" (rockets), and the same for plasma: `BlastWaves.plasma` (Cannon blast, Repeater splash), sheets
`plasma_body`/`plasma_core` (`gen_textures.py plasma_sheets`: threads where two noise fields cross zero), arcs from `ArcRenderer`.
Third review (Opus 5.6 xhigh, 18:04, these effects): 5 important, 12 minor, all fixed 18:18, 649/649. `BlastWaves` sorts whole clouds itself
(`smoothLit` must stay unsorted), fades them towards the floor and the wall they burst on (`card`), and draws before the tracers and arcs.
Stress test (user 18:22, M4, 2560x1440, HIGH, 400 packed zombies that cannot die): with 60 Salvo Pod Mk2 the blasts cost 33 ms a frame (22 FPS), now
about 5 (45-48 FPS in three of four runs, 32 in one). `BlastWaves` writes vertices through the buffer's fast path, and with more than 30 blasts at once older smoke clears up to 4x
faster and is drawn from one flipbook frame; below that nothing changed (offline renders identical). `SmokeTrailRenderer`: no more dark spikes
in the thick columns (points that step back at a server correction; where a bent trail twists seen end-on it thins out, straight ones stay whole).
Fourth review (Opus 5.6 xhigh, 2026-12-24, all after the third): 1 important, 6 minor, all fixed; `TurretHolograms` now draws kind by kind. Not fixed: a LARGE base destroyed beside hundreds of mobs
costs one server tick of 100-500 ms, all their paths being recomputed (`Level.sendBlockUpdated`, vanilla).
Tests `SalvoPodUpgradeTests` (14), `ClusterBatteryTests` (29).

**NOW (2026-12-13 15:40): 0.6.1 Tesla upgrades (spec `docs/superpowers/specs/2026-12-13-turret-upgrades-tesla-design.md`,
user "setuju" 14:14; plan `docs/superpowers/plans/2026-12-13-turret-upgrades-tesla.md`, "native" 14:30), committed
2026-12-22 (user "commit"), `mod_version` 0.6.1, not pushed or uploaded.** Ledger with rulings: `.superpowers/sdd/2026-12-13-turret-upgrades-tesla/progress.md`.
Stun: `TurretStun` (own tracker like TurretBurn; speed modifier -100%, target and path dropped before AI every tick,
direct blows cancelled, creeper swellDir -1 at tick end; bosses never; no stacking; `stunImmunityTicks` 20 after) +
`StunSync` (PROTOCOL 16) + `StunEffects`. Tesla Coil Mk2 (`tesla_mk2`, type tesla, `stun_ticks` 6, 20 blocks, 8 bolts,
3 a target, 4800 FE; geo `mk2_armor`/`mk2_stripe`); Mk1 renamed "Tesla Coil Mk1". Thunderhead Obelisk
(`thunderhead_turret`, Fortress, `ThunderheadWeapon`): charge 40, `onFire` pays 15000 FE and queues 5 strikes
(`WeaponState.strikesLeft`, `busy()`), `tick()` strikes every 4 ticks: random valid grounded target under open sky
(`findAll`), `Hitscan.trace` down from 40 above: first flyer the turret may hit takes it (no field); 24 + linear blast r3
to 12, stun; ground strikes start `StaticFields` (r 5, 100 ticks (user 2026-12-13 19:11, was 2.5 / 60), pulse 10: 2 dmg + stun, overlapping fields stack in
full (user 19:45), rule snapshotted). Params `static_*` (`field_*` are the Ion Rifle's). Overwatch: new `WeaponType.steerable`
(turn_speed 0 weapons stay watch-only except the Thunderhead). Client: `ThunderEffects` (charge arcs + signal, strike
bolts, field discs), halos turn/lift in WeaponModel (focusAngle), sounds `thunderhead.charge/strike/strike_tail`
(`cut_sfx.py thunderhead_sfx()`, QC in SOUND_SHEET, listen `build/sfx-sheets/061_thunderhead_schedule.wav`). Model from
the blockout `build/design-refs/thunderhead_blockout.png` (user has not answered on it yet). Showcase not run (no
auto-open client): user runs `-Pshowcase=upgrades`. Tests `TeslaUpgradeTests` (15), `ThunderheadTests` (21).

**NOW (2026-12-12 23:15): 0.6.0 released to git.** `mod_version` 0.6.0; committed and pushed (user "commit push"), upload
folder `build/upload/0.6.0/` (release + dev jar from that commit, changelog, paste-ready description with the live
pictures, LANGKAH.md). Store description: Weapons table replaced by eight turrets and "many more" (user). The user
uploads to CurseForge by hand. Next: 0.7.0 (hybrids; drop the Formerly tooltip line).

**NOW (2026-12-12 20:25): 0.6.0 naming overhaul (spec `docs/superpowers/specs/2026-12-12-turret-naming-overhaul-design.md`,
plan `docs/superpowers/plans/2026-12-12-turret-naming-overhaul.md`, user "setuju" 20:09, "native" 20:10), built, not
committed.** Display names only: every turret module, the parts and subtitles that carry its name, in en_us AND id_id
(English names in both, user 20:06), plus `TurretStatsConfig.NAMES` (config comments) and a 0.6.x tooltip line
`tooltip.bastion.formerly.<id>` ("Formerly: Gun Turret" / "Dulu: Turret Senapan"; WeaponModuleItem adds it when the
language has the key; **drop it in 0.7.0**). Item, weapon, sound and entity ids, file names, class names and config
sections are unchanged (that is why old worlds keep working); this file, PLAN.md and SOUND_SHEET still use the old names
for history. Table: `docs/TURRET_ROSTER.md`. Tests: `NamingTests` (4).

**NOW (2026-12-12 17:20): 0.6.0 batch 4, Anti-Air upgrades (user 2026-12-12: spec "setuju" 15:44, plan "lanjut" 15:48),
built, not committed.** Spec `docs/superpowers/specs/2026-12-12-turret-upgrades-anti-air-design.md`, plan
`docs/superpowers/plans/2026-12-12-turret-upgrades-anti-air.md`, ledger
`.superpowers/sdd/2026-12-12-turret-upgrades-anti-air/progress.md` (rulings). Executed native, final review by an Opus
xhigh agent. Anti-Air Mk2 (`anti_air_mk2`, 16 a hit, same geo + `mk2_armor_l`/`_r`/`mk2_stripe`) → **Skyguard**
(`skyguard_turret`, Fortress, `SkyguardWeapon extends AntiAirWeapon`): three pods (`pod_yaw_i`/`pod_pitch_i`, rest
outward and 35 up) each aim (`LeadSolver.intercept` from `podPivot`) and fire (16, every 8 ticks, muzzle `2i`/`2i+1`)
on their own at up to 3 flyers (`TargetSelector.findAll(.., 3)`, re-split every 10 ticks or when a pod's target is
gone); spare pods join the target they turn to least (user "ikut"). `busy()` while the pods work (the turret neither
aims nor fires; the radar = `holdAim`); each pod shot pays through the new `TurretBaseBlockEntity.payShot` (ammo, heat;
`fire()` shares `shotFired`). Remodelled (user "3 ubah model", for "3 pod semua"): pods on 22 px posts at radius 17, barrels
18.5 px, radar head low (pivot_height 0.6875) under the barrels' sweep: every pod turns all the way round (no `pod_arc`),
facing the radar (> 150 off rest) only at or over the horizon (`SkyguardWeapon.lowest`, from the geo sweep). New `PodSync` (a `TurretEvents` kind, PROTOCOL stays 15) → `ClientTurret` eases
`WeaponAnimatable.podYaw/podPitch` → `WeaponModel` turns the pod bones (held: geo rest pose). Target Dummy rule for all
three Anti-Airs: shot only when its feet are `dummy_min_height` (10) above the pivot. Sounds `cut_sfx.py skyguard_sfx()`
(Anti-Air take -2 st + sub punch + outdoor tail), QC in SOUND_SHEET, listen file
`build/sfx-sheets/060_skyguard_schedule.wav`. `UpgradesShowcase` 18 slots. Tests `AntiAirUpgradeTests` (18) and
`CompatModTests.antiAirShootsTheDummyOnlyHighUp` (`-PwithDummy`; a Target Dummy over air breaks itself every 20 ticks,
so the test stands it on a block). Flakes seen this batch, green on rerun: `BroodTests.spidersNeverWalkIntoAMoat`
(new), `knockbackDoesNotBendTheDyingLeap`, `antiAirSkipsAFlyerOnTheGround`. Open for the user: listen to the
Skyguard sounds, the manual test (`docs/TESTING.md` "Anti-Air"), commit/push.

**NOW (2026-11-28 22:00): 0.6.0 batch 3, Gun Turret upgrades (user 20:51 "lanjut implementasi upgrade gun turret" = spec
approved with its proposed numbers), built, not committed.** Spec `docs/superpowers/specs/2026-11-22-turret-upgrades-gun-design.md`,
plan `docs/superpowers/plans/2026-11-28-turret-upgrades-gun.md`, ledger `.superpowers/sdd/2026-11-28-turret-upgrades-gun/progress.md`
(rulings). Executed native (user 20:51-20:52: implement in the session, final review dispatched to an Opus xhigh agent as in
Claude Code). Gun Turret Mk2 (`gun_mk2`, 10 a hit, same geo + `mk2_armor`/`mk2_mag`/`mk2_shroud`/`mk2_stripe`) → **Executioner**
(`executioner_turret`, Large Base, 14, 40 blocks, bullet 8 b/t, aim -15..90): `ExecutionerWeapon extends GunWeapon`; new
`GunWeapon.amount(data, damage, lockedHit, hit)` (lock x headshot) and `onHit` hook; Execute = `health / max <
execute_threshold` (0.3; the ratio, since 0.3f * 100 > 30) → x `execute_multiplier` (3), stacked with lock + headshot (42 /
63 / 94.5), bosses too, multipart = the parent (Hitscan lists it). An x3 hit sends `TurretImpactEvent.EXECUTE` (12, no new
packet, PROTOCOL stays 15): red `EXECUTE_IMPACT` + `executioner.execute` thud. Sounds `cut_sfx.py executioner_sfx()` (Gun
take -3 st + sub punch + outdoor tail; execute = Railgun impact crack + sub kick), QC in SOUND_SHEET, listen file
`build/sfx-sheets/060_executioner_schedule.wav`. Parts `executioner_barrel` / `executioner_scope`. `UpgradesShowcase` 16 slots
(Executioner's husk at 20% health). Tests `GunUpgradeTests` (17); `TurretCombatTests.fastBulletIntoTheVoidStillHits` now waits
until the level lists its husk (it fired on the spawn tick and failed once the new tests moved it into a fresh chunk).
Tools need `~/miniforge3/bin/python3` (numpy, PIL); `fit_item_display.py` rewrites ~67 item models by old drift: restore all
but the new ones from `build/resources/main/...` after running it. State 2026-11-29 00:05: final review (Opus xhigh agent,
`.superpowers/sdd/2026-11-28-turret-upgrades-gun/final-review.md`) With fixes, 0 Critical / 1 Important / 4 Minor, all
fixed (execute thud attenuation 48; `ExecutionerWeapon.signals` = no burst for a x1/0 hit, test
`executeSignalsOnlyARaisedHit`; dead-husk assert; comments; changelog). Build OK, **All 544 required tests passed** after the amber/red change (00:17; the run
before it hit the two known flakes antiAirSkipsAFlyerOnTheGround + knockbackDoesNotBendTheDyingLeap, green on rerun).
User 00:06: bullets amber, red when the x3 is on -> `executioner.json` `#FFB347`; `WeaponType.executeShot(context)` (Executioner:
`signals` on the aimed target) rides a new `execute` flag in `TurretFireEvent` (PROTOCOL stays 15, unreleased), the client
draws that shot's flash/tracer/casing/impact in `EXECUTE_RED`; shortcut documented on `ExecutionerWeapon.executeShot`.
Open for the user: the execute burst reads thin at 15-25 blocks (his eye), the sounds (listen file), commit/push/release.

**NOW (2026-11-22 14:30): Laser Scythe hits every tick (user 14:15-14:18, option B), done, not committed.** A sweep used
to hit each target once (45); now 20 every tick the beam's slice touches it, at most `sweep_max_hits` 6 a sweep
(`WeaponState.sweepHits` counts per entity id; new param in JSON and `TurretStatsConfig`). A far zombie takes 1-2 hits, the
target the sweep centres on more (the beam leaves it and crosses it again), a wide or near mob up to 6 (120). Dev config
`run/config/bastion-turrets.toml` `[laser_scythe] damage` set to 20 (it held the old default 45, which would override the
JSON; unreleased, so no player config has it). Tests: `scytheHitsAWideMobEachTickUpToTheCap` (new), `scytheSweepsAFront`,
`scytheHitsAMobAtItsMuzzle` RED (one 45) → GREEN. Opus xhigh review (1 Important, 4 Minor), all fixed: the sweep's slice is
measured round the pivot (was round the muzzle: gaps a thin mob slipped through at a fast sweep); a datapack JSON without
`sweep_max_hits` no longer crashes (cap = sweep_ticks); per-tick hits stay in the particle budget (full impact on a mob's
first hit only, lighter wall effect every other tick); the ability line says "up to 6 times, 120 damage a sweep" from the
data (`WeaponType.abilityArgs`, `WeaponModuleItem.ability()`). 527/527. Showcase not run (screen locked 14:53): check the
sweep in game.

**NOW (2026-11-22 12:50): DPS on the Target Dummy (user 12:21), done, not committed.** The dummy's DPS (its action bar
message, not over the dummy) never showed for turrets: it counts DPS only while its vanilla `CombatTracker` is in combat,
and vanilla starts combat only for a living attacker (`CombatTracker.shouldEnterCombat`); turret damage has no entity.
`TargetDummyCompat.afterTurretHurt` starts it for a turret hit that landed (reflection, SRG field names; `beforeTurretHurt`
tracks the players nearby). GameTest `targetDummyShowsTurretDpsToPlayersNearby` RED ("8 turret hits, the watcher read no
DPS") → GREEN. Opus xhigh review: 1 Important + 5 Minor, all fixed: the Arrow Launcher's arrows and Brood spider bites
(vanilla hurt paths) call the hooks too; a hit that lands nothing starts no fight; tests clean up on a timeout too and the
DPS test reads the dummy's DPS_mode; a failed `track` no longer switches the compat off. Found on the way: the dummy turns
its gravity off every tick, so it counted as a flyer and the ground-only turrets never shot it: new tag `bastion:grounded`
(`TargetSelector.GROUNDED`). Flaky fixed: `TurretPlacementTests.stationRefusesToBuildInsideAMob` waits until the level shows
its cow. 523 GameTests. Other Forge 1.20.1 dummies with DPS checked (web, 12:35): only Powerful Dummy has a Forge 1.20.1 build (DPS
scope undocumented); Bonefire Sparring Dummy (per-attacker), Training Dummy (NeoForge 1.21+), Damage Tester (26.x) do not
fit; MmmMmmMmmMmm stays. The black flames past the dummy: dropped (user 12:34: only happens when shooting the dummy, not a
problem to solve).

**NOW (2026-11-22 11:40): Target Dummy for DPS (user).** `-PwithDummy` loads Moonlight + MmmMmmMmmMmm (dev copy with a
generated refmap, `tools/dev_refmap.py`: the published jar's mixins use bare SRG names a dev run cannot remap); turrets shoot
the dummy by default (tag `bastion:always_targeted`, `TargetFilter.ALWAYS_TARGETED`; a Never rule wins); players within 32
blocks see its numbers and DPS (`compat/TargetDummyCompat`, from `Hitscan.damage`). Two flaky tests now wait for their
state (blaze landing, hub forming). 518/518 with and without it. Not committed.

**NOW (2026-11-22 night): 0.6.0 batch 2, Flamethrower and Laser Rifle upgrades (user 00:35-00:57), built, not
committed.** Spec `docs/superpowers/specs/2026-11-22-turret-upgrades-flamethrower-laser-design.md`, plan
`docs/superpowers/plans/2026-11-22-turret-upgrades-flamethrower-laser.md`, ledger
`.superpowers/sdd/2026-11-22-turret-upgrades-flamethrower-laser/progress.md` (rulings). Flamethrower Mk2 (11 blocks, 22°)
→ **Blue Inferno** (Large Base, blue, 14 blocks, 28°, 2.0 a pulse, burn 5/s blue: `TurretBurn` carries a colour, the
strongest burn wins, `BurnSync` has the colour); Laser Rifle Mk2 (39) → **Laser Scythe** (Large Base: charge 2 s, a 1 s
sweep ±40° from the target out and across, 45 each once a sweep, one cell a sweep; `WeaponType.busy` lets it hold the
barrel, `TurretBaseBlockEntity.holdAim/muzzle/aimDirection`; hits the slice swept each tick). Names temporary (user: all
turret names get an overhaul; list `docs/TURRET_ROSTER.md`; ids stay). Before it, the previous review's six minors fixed
(rest_pitch is the one source of the held pose, Autocannon one gain per take and quieter, test can fail, ...). Showcase
`-Pshowcase=upgrades` now 13 slots: run 2026-11-22 11:20, looks right (the scene itself fixed: flame husks without Fire
Resistance, sweep frames read on the server thread, old lime walls cleared). Final review (Opus xhigh): no Critical, 1
Important (client barrel follows the sweep: `holdSweepAim`) and 9 minors, all fixed (ledger "Final:"). GameTests 515/515.

**NOW (2026-11-21 23:30): three adjustments (user 23:00), done, not committed.** (1) The Autocannon's fire sound is the
Machine Gun's barrage made heavier (`tools/cut_sfx.py` `hybrid_060()`: the MG roar from its three cut points -5.7 st, sub
punch, clank; tail from the MG trail take; earshot "heavy autocannon" z +4.21, p_real 0.90, cosine 0.80 to the MG). (2) The
Anti-Air rests 35° up (user): new optional JSON aim field `rest_pitch` (default 0 = level, `Aim.rest()` clamps it to the
limits); the server holds it with no target and switched off (`TurretBaseBlockEntity.rest`, only weapons that set it), the
client idle sweep uses it; in hand and in the Codex `WeaponModel.HELD_PITCH` / `fit_item_display.py` HELD_PITCH
(`anti_air_turret` 35; the tilt now applies only to whole models, part items stay level). (3) Its rounds are thick glowing
bolts (`TurretFireEffects` → `TracerRenderer.spawnBolt`, width 0.16, head 0.11, ribbon 2.5; `bullet_color` #FFB02E).
GameTest `UpgradeTests.antiAirRestsTiltedUp`; 492/492; showcase checked (`showcase_upgrades_near_06`, `_fire_06_bolt0..2`).
Everything since 22a1c38 is uncommitted.
Then (user 23:45) the **Anti-Air's sound** rebuilt from the user's own take: a video they generated from the turret's
reference renders (`-Pshowcase=refs` → `tools/make_refs.py` → `build/video-refs/`), its audio in
`sfx/anti_air_turret_video.wav` (raw copy in `.tmp/raw_sfx/2026-11-21_anti_air_video/`). `cut_sfx.py` `hybrid_060()`:
three shots cut before the next + `outdoor()` tail; far tails = darkened shots + the take's own roll. QC in SOUND_SHEET
(near z +4.8..+5.2 vs old +3.3). Review minors deferred (ledger "Final: minor").

**NOW (2026-11-21 night): revision (user 21:31-21:49): Flak Cannon = explosive buckshot, new Anti-Air Turret.** Not
committed. Plan `docs/superpowers/plans/2026-11-21-flak-buckshot-anti-air.md`, spec 7.3/7.8 (same spec file), ledger
"Revision" section. Flak: 12 `Bullets` pellets (spread 8, 5 each) that blow up small where they stop on a mob or block
(`FlakCannonWeapon.pellet`, `Splash`, 6 at the centre in 1.5 blocks; no blast at range end); air-burst code, `FLAK_BURST`,
`flak.burst`, `burst_*` keys gone (backup in the ledger folder `airburst-flak-backup/`); Choke fits it; PLAN §9 budget
"Flak Cannon: 12". Anti-Air: `AntiAirWeapon` (lead bullets, 12, 3.5/s, 40 blocks, 4 muzzles in turn), `flying()` = airborne
flying kinds (FlyingMob, FlyingAnimal, Blaze, Vex, no-gravity) or elytra/creative-flying players; research `anti_air`
(Turret tab 4,4 above the Shotgun, R3, Large Base); only its pods pitch. Showcase `-Pshowcase=upgrades` has 7 slots (a
phantom for the Anti-Air). Sounds of the Autocannon, Flak and Anti-Air: hybrid kitbash (CLAUDE.md workflow, user 22:34),
`tools/cut_sfx.py --only hybrid`, earshot layers in `sfx/earshot/`, QC numbers in SOUND_SHEET; listen file
`build/sfx-sheets/060_hybrid_schedule.wav`.

**NOW (2026-11-21 evening): 0.6.0 turret upgrades, Machine Gun and Shotgun lines (user).** Not committed (user commits);
`mod_version` still 0.5.2 until the user calls the release. Spec `docs/superpowers/specs/2026-11-21-turret-upgrades-mg-shotgun-design.md`
(PLAN §8 pointer), plan `docs/superpowers/plans/2026-11-21-turret-upgrades-mg-shotgun.md`, ledger
`.superpowers/sdd/2026-11-21-turret-upgrades-mg-shotgun/progress.md` (rulings). Machine Gun → Machine Gun Mk2 → **Autocannon**,
Shotgun → Shotgun Mk2 → **Flak Cannon**; Augment Core Mk2 (Module Workstation: module + core) and Mk3 (Part Assembler:
Mk2 + core + two Mk3 parts); station only (user). Mk2 = own item and JSON, same type and **same geo** as its Mk1
(`WeaponModuleItem(…, mk1Model)`, `mk2()`, `abilityKey()`); bones named `mk2_*` show only on the Mk2 (`WeaponModel`), are
hidden by code for `geo_check`, left out of Mk1 part items and Mk1 icon bounds (`fit_item_display.py`). Autocannon =
`AutocannonWeapon extends MachineGunWeapon` (3 muzzles). Flak: SUPERSEDED the same night by explosive buckshot (NOW
above; the air-burst shell, `FLAK_BURST` and its fuse are gone; `TurretImpactEvent` normals stay floats, protocol 15). Research: nodes `augment_core_mk2/mk3` (Workshop) open
the cores and the upgrades (`treeIsWhole` needs a node per recipe result). Codex: "Upgrades" row (`BastionItems.upgrades`).
To add another turret's upgrades (0.6.x): JSON + item (+ `mk1Model` for a Mk2), `mk2_*` bones in its generator, an
`upgrades` entry, `MK2`/`MK3` in `gen_recipes.py`, the unlock in the core's node, config `WEAPONS`/`NAMES`. Generators:
run one function at a time (the bottom block of `design_weapons.py` rebuilds the hand-edited Missile Launcher). Also fixed:
`ModelsShowcase` crashed every dev client at mod loading (registry read in a static block), FOV 12 refused (now 30).
Sounds of the Autocannon and Flak are placeholders (SOUND_SHEET). Network PROTOCOL 15 (impact packet). Final review (Opus
xhigh) fixed: protocol bump, the Flak fuse aims at the led point, a friendly-fire test that can fail. 482/482 GameTests;
showcase checked (in-game shots). The review's minors fixed too (user 20:35): Codex page icons open JEI recipes on click,
Flak hit/blocked/target-dies tests, spin-up gate test, FLAK_BURST source -1, store text `DESCRIPTION_UPDATE_0.6.0.md`.
486/486 GameTests (BroodTests.knockbackDoesNotBendTheDyingLeap is flaky: failed twice today, passes on rerun).
New run flag `-PwithXersian` (user 21:00): loads ../Xersian and ../Anatomy from their build/libs jars (flatDir +
fg.deobf) in runClient and runGameTestServer; `CompatModTests.xersianGrazerIsShotThroughItsParts`; 487/487 with it, and
the client starts with it (TESTING "Xersian and Anatomy").

**NOW (2026-11-21): model optimisation, no more flickering textures (z-fighting), all 42 geo models.** Committed
2026-11-21 (user 18:37), not pushed. `tools/geo_check.py`: finds faces that z-fight (same direction, < 0.05 px apart, overlapping) in the
rest pose, every keyframe and midpoint of every clip (a pair counts only where the gap holds for 3 frames: a face
sweeping through a plane, or a part scaled under 0.5, is not flicker) and the poses code drives (yaw, pitch, barrel
spin, doors, rocket slide); `optimize()` joins cubes that share a UV tag and make one box (drone arms: Hive Drone 38→36,
Hive Carrier 441→417 cubes), culls faces inside another cube of the same bone or of a bone that never moves against it,
is never hidden by code and shows in every part item (parts.json), then moves z-fighting faces in 0.1 px steps (max
0.3, 0.4 as a last resort), solved per group of faces that z-fight together: the face that showed stays in front (glow
first; across bones the smaller one, e.g. a bore plate in a barrel's mouth), a ring of one bone just alternates.
`tools/geo_render.py` + a blob check (changed areas that survive a 3 px erosion) caught the cases where an earlier
greedy version hid a muzzle bore or reordered a turntable top. `tools/blockout/kit.py` runs it on every
write (so regenerating keeps the fix); the Missile Launcher geo is hand-edited and differs from its generator (since
the initial commit): fixed with `geo_check.py --fix`, never regenerate it from design_weapons without re-applying
that. `tools/sync_bbmodel.py` rebuilds the 10 blockbench/*.bbmodel from the geo (3 were already out of date).
`tools/geo_render.py` = 4-view software render with before/after diff. Dev scene `-Pshowcase=models`. Textures
regenerated (gen_textures.py: culled faces no longer paint their regions). Checklist: TESTING "No flickering
textures". In-game check pending (screen was locked).

**NOW (2026-11-12): 0.5.2, turret shots hit Forge part entities (user, for Anatomy's bone-following hitboxes; first
mob xersian:grazer).** Spec `docs/superpowers/specs/2026-11-10-turret-hits-part-entities-design.md`, plan
`docs/superpowers/plans/2026-11-10-turret-hits-part-entities.md`, ledger `.superpowers/sdd/2026-11-10-turret-hits-part-entities/`.
`Hitscan.throughParts(canHit)`: a part counts when it is pickable and its parent passes the filter; `Hitscan.trace`
lists each mob once (nearest box) before the pierce budget, as a `Hitscan.Hit` (entity = parent, `part`); projectiles,
`ManualAim.pick` and the Arrow use the same helper; damage, effects and kills go to the parent. `TurretHitEvent.getHitPart()`
(nullable; the 5-arg constructor stays). `BastionExplosion` skips parts (was a double hit). Javelin: the mob it touches
takes the full blast. Ender dragon still immune (user 2026-11-10: not pickable, so its parts are rejected too). Test mob
`gametest/PartedZombie` (a zombie with one part, no new entity type). Committed 2026-11-21 (user 18:37), not pushed. Anatomy's
`BastionCompat` may read `getHitPart()` (prompt handed to the Xersian session).

**NOW (2026-11-01): 0.5.1 = 0.5.0 + the camera-mod startup crash fix only (GitHub issue #1, commit 27bb322), for
CurseForge. The store changelog never mentions Anatomy or Xersian (unreleased, user 2026-11-01).**

**NOW (2026-10-31 evening): 0.5.2, turret hits → body parts (user, for ../Anatomy and ../Xersian).** Plan
`docs/superpowers/plans/2026-10-31-turret-hit-anatomy.md`. `dev.bastion.api.TurretHitEvent` (Forge bus, server) is posted
by `Hitscan.damage(target, source, amount, hitPos, direction, weapon)` / `Hitscan.damage(bullet, hit, source, amount)`
right before the hurt, with the very DamageSource the hurt gets (Anatomy matches its pending hit by that instance: turret
shots have no direct entity). Bastion knows nothing of Anatomy. Posts / does not post:

| Posts (has a real hit point) | Posts nothing (why) |
|---|---|
| Gun, Machine Gun, Shotgun (each pellet), Sniper, Sling, Railgun (the slug), Laser Rifle (each target the beam crosses), Ion Rifle (the bolt), Plasma Repeater (the ball), Plasma Cannon (the orb), Rocket and Missile (direct hit), Brood Capsule (landing on a head), Hive drone bullets | Tesla (a chain, no point), Flamethrower and burning (fire), every splash and blast (Anatomy spreads those itself from the source position), Ion field, Javelin and Mortar (blast only), Brood spider bite (vanilla melee: Anatomy traces it), its death burst and the Hive kamikaze (splash), Arrow Launcher (`TurretArrowEntity` is an `Arrow`: Anatomy traces projectiles), a destroyed turret's blast |

`weapon` = the weapon type (`bastion:gun`...) or, for projectiles and units, the entity type (`bastion:turret_rocket`,
`bastion:turret_missile`, `bastion:turret_brood_capsule`, `bastion:hive_drone`); null only for GameTest-made bullets.
**Aim (user 2026-10-31):** turrets aim at the body centre first, then the eyes (`TargetSelector.aimPoint`); the Gun alone
keeps eyes first (`GunWeapon.sight`, Precision Lock headshots). Checklist: `docs/TESTING.md` "Turret hits → body parts
(0.5.2)". Xersian's `bastion_jar_version` is 0.5.2 (the `0.6.0` jar in build/libs is the pre-renumber build).

**NOW (2026-10-31): renumbered (user 17:09).** The "0.6.0" work below (research + Codex, real sounds, Brood climb/leap,
short config, hit-box and Spore fixes) ships as **0.5.0** with the Fortress and 3x3 turrets, so the 0.5.0 upload has the
real sounds; `mod_version=0.5.0`. 0.3.2 was skipped: 0.4.0 went up 2026-10-28 with the 0.3.2 changelog, and the
CurseForge description was brought to the 0.4.0 text in Chrome (it had missed the 0.3.0 and 0.3.2 parts) plus a
placeholder-sound line. Changelog `UPLOAD.md` "0.5.0" (0.5.0 + 0.6.0 in one), store text `DESCRIPTION_UPDATE_0.5.0.md`
(parts 1-10; part 10 drops the placeholder-sound line); `DESCRIPTION_UPDATE_0.6.0.md` is gone. Roadmap (PLAN §8): 0.6.0
upgrades, 0.7.0 hybrids, 0.8.0 utility turrets, 0.9.x fixes and balance, 1.0.0. Older notes below keep the old numbers
(their "0.6.0" = this 0.5.0, their "0.7.0" upgrades/hybrids = 0.6.0/0.7.0). Upload folder `build/upload/0.5.0/`.

**NOW (2026-10-27 17:17): 0.6.0 is committed up to `649e2e5` ("Brood spiders climb and leap, real sounds for the early and 3x3 turrets"; not pushed, no tag: push/tag only on request). Upload folder `build/upload/0.6.0/` (git-ignored): release and -dev jars rebuilt from `649e2e5` in a worktree, changelog.txt and LANGKAH.md refreshed (PC config note: six [hive_carrier] lines). Before that: 0.6.0 "Research & Turret Codex" committed as `38c1c15`, jar built from `38c1c15` in a worktree, `changelog.txt`, store text, `gallery/23_turret_codex.png`, `gambar-deskripsi/`, `LANGKAH.md` (PC test + CurseForge steps, Indonesian). The user is testing the jar on their PC: bugs they report come first (a 0.6.x fix). Review (Opus xhigh): with fixes; the Important and all 9 minors fixed; then the Part Workstation tab-row fix and the tree's companions (user 16:14, 16:24). 414/414 GameTests, build green.**
- Spec PLAN §8 "Riset & Turret Codex" (approved 14:28), plan `docs/superpowers/plans/2026-10-24-research-codex.md` (5 tasks,
  native), ledger with every Ruling `.superpowers/sdd/2026-10-24-research-codex/progress.md`. 414/414 GameTests, build green,
  `-Pshowcase=codex` run and read (7 shots; its scratch world deleted). `mod_version=0.6.0`; changelog `UPLOAD.md` "0.6.0", store text
  `DESCRIPTION_UPDATE_0.6.0.md` (applied to both DESCRIPTION files), gallery `23_turret_codex`, TESTING "Research & Turret
  Codex (0.6.0)", SOUND_SHEET 90.
- Tree (user's diagram + 5 approved changes): Cobblestone → Gun → Sniper → Laser → Railgun, Gun → Ion → Tesla; Snowball →
  MG → Plasma Repeater → Plasma Cannon; Potato → Shotgun → Flamethrower / Repulsor → Dome; Arrow → Rocket → Missile →
  Javelin, Arrow → Mortar → Brood → Hive. Tabs Turret / Workshop / Modul (Modul: two bands of five columns, Mk1 → Mk3).
  Parents required; a turret also requires its base node; ammo, parts and the Charging Station open with their turret.
- Code: `research/` (ResearchNode, ResearchTree = the table, ResearchData = SavedData `bastion_research`, Research = rules +
  client copy, ResearchEvents, ResearchCommand, ResearchShapedRecipe, TurretCodexItem), `config/ResearchConfig`
  (`bastion-research.toml`: enabled, giveCodexOnFirstJoin, [costs]), `network/ResearchSync` + `ResearchRequest` (PROTOCOL
  14), `client/screen/Codex{Screen,Tree,Page}`, `client/ResearchTooltips`, JEI `ResearchCategory` + `JeiBridge`.
- **Lesson: GameTests must never write a ForgeConfigSpec value** (Forge saves at once; its watcher loaded an in-between
  value back after the restore and left `gun = []` in run/config/bastion-research.toml; put back by hand). Test pure
  functions (`Research.State`, `ResearchConfig.costOf`, `Research.pay`) instead.
- Committed after 74c2a92 as "0.6.0: Hive Carrier reach 64 and waves only for reachable targets" (jars in build/upload/0.6.0
  rebuilt from it, LANGKAH.md names the hash): Hive Carrier reach 64 / patrol_radius 64 / shot_range 32 (was
  32/32/16; test `hiveReachesSixtyFourBlocks`, HiveTests STATS/NEAR follow; run/config's three [hive_carrier] lines set to
  the new defaults with the user's OK). Old bastion-turrets.toml files keep 32/32/16 as overrides (changelog note).
  User 17:09: waves only for targets drones can reach: `HiveCarrierWeapon.sight` = open sky (JavelinWeapon.openSky) or line of
  sight from 3.0 or 1.0 blocks over the base top (`LOOKOUTS`); tests `carrierSkipsTargetsDronesCannotReach`,
  `carrierLaunchesForATargetItSees`, `dronesUnderALowRoofStillDock` reworked. `domePushesHeavyMobsLess` now checks the launch speed
  (0.8 b/t), not the landing (a no-AI ravager on a chunk border slid 4 or 6 blocks run to run once the layout shifted). 417/417.
- 2026-10-26 (user, into 0.6.0, NOT committed yet): Brood spiders climb (WallClimberNavigation + synced CLIMBING; a path
  ending within 2 blocks under the prey counts as reachable), leap at prey within `leap_range` 5 in `leap_ticks` 8 every
  `leap_cooldown` 60 (bite on arrival), and at 0 HP leap at the nearest valid target within 5 and burst on touch or landing
  (idle self-destruct and no prey: in place). Clip `animation.brood_spider.leap`, sound `brood_spider.leap` (91). Tests
  spidersClimbToTargetsOnWalls, spidersLeapAtPreyInRange, dyingSpiderLeapsAndBurstsOnTheEnemy; scene `-Pshowcase=spiderleap`.
  Final review (Opus xhigh) fixed: navigation steers only while hunting, null paths mid-climb are not misses, prey must be
  a block above the path end to count as a climb, target search a full 16-block cube with 200 unseen ticks (towers). 423/423
  (also -PwithCompatMods). User 2026-10-27: minors fixed except M2 (the dying leap may still pick a flyer): no leap under
  LEAP_MIN 2, no bite-cooldown reset at take-off, in-air steering to the aim point (`aiStep`) + LIFT 0.1, the dying leap
  starts on the first `tickDeath` tick (no more `die` override), a leap ends against a wall or in water/lava, CLIMBING
  cleared at take-off, subtitle/tooltip text. 12 tests added (BroodTests, review M1–M9); rulings in that ledger.
  Ledger `.superpowers/sdd/2026-10-26-brood-leap/progress.md`.
- Next: the user's PC test of the jar (TESTING "Research & Turret Codex (0.6.0)"); then 0.7.0. After that: 0.7.0
  (Augment Core Mk2/Mk3 on the turret page's Upgrades section, Fusion Core hybrids hanging between both parents).

**2026-10-24 13:55: 0.5.0 is finished and committed; the next session starts 0.6.0 (research + tech-tree wiki).**
- 0.5.0 commits: `6e496f2` (Fortress Turret Base + Javelin Missile, Brood Cannon, Hive Carrier and the user's same-day
  adjustments), `ab9fa7e` (deferred minors after the second final review, gallery 18-22), `ee7562a` (changelog lines).
  **Not pushed, no tag** (the user pushes/tags only on request). 391/391 GameTests, build green.
- Upload folder `build/upload/0.5.0/` (git-ignored): jar built from `ab9fa7e` in a worktree, `changelog.txt`, the store
  text, `gallery/`, `gambar-deskripsi/`, `LANGKAH.md` (PC test + CurseForge steps, Indonesian). The user is testing the
  jar on their PC; bugs they report from that come first (a 0.5.x fix). They upload 0.3.2 → 0.4.0 → 0.5.0 themselves.
- Trailer `build/trailer/bastion-0.5.0-trailer.mp4` (720p, <10 MB for Discord, no sound) predates the hive's insides and
  the 15 s waves; re-record on request: `-Pshowcase=trailer -PshowcaseWorld=showcase_fx -PnoDevMods`, then
  `python3 tools/make_trailer.py`.
- Every 0.5.0 decision and ruling: `.superpowers/sdd/2026-10-24-0.5.0-adjustments/progress.md` (plus the three turret
  ledgers next to it). Dev scenes now refuse to build in `run/saves/showcase` (Showcase.server guard).

**0.6.0 = research + tech-tree wiki: no spec yet.** Brainstorm 2026-10-23 (user-confirmed unless marked):
- Everything needs research except the early (makeshift) line: workstations, all turrets, bases, modules, ammo, the
  Control Hub and Feed Hub, the Overwatch Link. Early research is cheap.
- Research = pay items from the inventory with a "Research" button; the items and amounts per node live in config.
- It locks **recipes only**: items got another way still place and work.
- Shared per world (for now). Old worlds count as fully researched; a config switch turns research off.
- The wiki opens from an **item** (name "Turret Codex": my default, unconfirmed).
- Layout **B**, two panels: the tech tree on the left growing bottom to top (Mindustry style), the selected page on the
  right (3D model, stat bars, text, base size, upgrades, a JEI recipe button); red = not researched; 0.7.0 hybrids will
  hang between both parents on dashed gold lines.
- JEI: a Research page per item with its cost and its slice of the tree.
- Unconfirmed guess: a node needs its parent(s) researched first.
- Process: superpowers:brainstorming for the open points → the spec into `docs/PLAN.md` as a new §8 section (Indonesian,
  like the others) → the user approves → superpowers:writing-plans → the execution method the user picks (0.5.0 ran
  native, executing-plans) → final review by Opus 5.6 at xhigh (never Fable) → showcase in a scratch world.
- After it, 0.7.0: Augment Core (Mk2/Mk3) and Fusion Core (hybrids); the 3x3 base hosts the Mk3 of 2x2 turrets.

**2026-10-24 01:45: 0.5.0 built: Javelin Missile and Brood Cannon done (final reviews + fix passes, showcases checked);
Hive Carrier done too (final review + fix pass, showcase checked 05:56; 366/366). Committed 2026-10-24 13:25 as 0.5.0
after the user's adjustments below and a second final review (390/390); the deferred minors fixed and committed after it
(391/391), gallery 18-22 added; upload folder build/upload/0.5.0 (jar from that commit); not pushed, no tag (user:
push/tag only on request)**

**2026-10-24 06:33–07:20, user adjustments** (ledger `.superpowers/sdd/2026-10-24-0.5.0-adjustments/progress.md`, every
Ruling there): (1) Javelin flight COLD (pushed out, still `hold_ticks` 10) → CLIMB (engine, height ∝ e^(4t)−1: crawls,
then ~6 blocks/tick) → HIDDEN (`hang_ticks` 60, invisible, over the drop point) → DIVE; RocketRenderer skips invisible
rockets and points a still one by its pitch; ignition burst + rocket.launch at pitch 0.7. (2) Bursts 15: spider radius 4,
drone 4.5 (VFX scale with the radius; run/config's 4 lines set with the user's OK). (3) Hive model rebuilt: hollow
wasp-nest hive on a pedestal, doorways N/SE/SW; pads inside at 10 px (over the armed base's solid top, 8 px); drones
LAUNCH level out of the doorway then up 3, RETURN high → down in front of the doorway (settled) → level in; door bones
gone (fire clip spins the sensor). 372/372, build green. Showcases `-Pshowcase=javelin` and `-Pshowcase=hive` (retimed/re-aimed
for this) run and checked 10:48–10:53 (user "continuw" after the 07:12 locked screen). Final review (Opus xhigh) + fix
pass 11:00–11:15: the held missile was drawn upside down (client lerpMotion; fixed) and now holds half out of the silo
(user); docking marks the turret dirty; the Fortress loot table copies DockedDrones; taking the Hive module off gives
the docked drones back as items (user), destruction loses them; the Javelin puts clusters a live missile is already on
last (user). 378/378, build green; Javelin showcase rerun 11:17 (nose up, half out, still). Deferred minors in the
ledger (launch puff now hidden inside the hive, blocked doorways, docked count vs a lowered cap). Those minors fixed
11:20–11:30 (383/383). Trailer for the user's friends (no sound, <10 MB for Discord): `-Pshowcase=trailer
-PshowcaseWorld=showcase_fx -PnoDevMods` (src/dev TrailerShowcase, one take with a scripted camera) then
`python3 tools/make_trailer.py` → `build/trailer/bastion-0.5.0-trailer.mp4` (53.9 s, 720p30, 9.7 MB). Inside the hive
(user 12:03): docked drones on racks (geo `dock_0..8`, pads then two shelves) and new drones built on empty pads over the
wait between waves (`build_p_0..2` + `glow_build_p(_lit)`), driven by WeaponAnimatable.parked/build (ClientTurret: docked
count synced by block updates on dock and launch; build = time since the last wave / fire interval), sparks
HiveEffects.weld; checked with `-Pshowcase=hivedock` (src/dev HiveDockShowcase). The trailer predates this.
(the Fortress below, the Javelin, and the 0.4.0 release docs/gallery images from earlier today all sit in the working
tree; the user commits). 0.5.0 = Fortress Turret Base + **three** 3x3 turrets (user 22:14): **Javelin Missile → Brood
Cannon → Hive Carrier**, one at a time, executed **native** (superpowers:executing-plans; user 21:34), each with its own
plan; upload waits for the Hive Carrier. Spec (approved "Setuju" 22:16): PLAN §8 "Turret 3x3: Javelin Missile, Brood
Cannon, Hive Carrier". **User 23:47: they sleep while the Brood Cannon and Hive Carrier are built; at a locked screen
skip the showcase (never bypass the lock), finish the rest, and list the skipped scenes: they ask to run them after
waking.**

**Javelin Missile** (plan `docs/superpowers/plans/2026-10-23-javelin-missile.md`, ledger with every Ruling
`.superpowers/sdd/2026-10-23-javelin-missile/progress.md`, `big-weapon-map.md` = file:line map of how the big weapons
are built, `snap.sh`/`package.sh` for snapshot-tree review packages, `preview.py`/`sheet.py`, showcase picks in `t5/`).
Server: `weapon/types/JavelinWeapon.java` (ground-only via `MortarWeapon.grounded`, outside min_range, target eye under
open sky, silo sees the sky; `rank()` = densest cluster; item + FE per shot; `manualAim` for Overwatch: in reach,
outside min_range, the block over the point under open sky; `picksFeet()`), new hooks `WeaponType#rank` (in
`TargetSelector.findAll`) and `WeaponType#picksFeet` (Overwatch pick; default `ballistic()`);
`projectile/JavelinMissileEntity.java` (flight from `SEAT` 0.25 above the turntable: climb t² to `min(apex, build limit
− 4 − y)` in climb_ticks, moved over the drop point, linear dive in dive_ticks; the drop point follows the target every
tick while it stands under open sky, else stays on its last open spot; sidestep ≤ 1 block/tick; hits valid targets or
blocks; Splash blast lerp damage → blast_edge_damage, turret's filter or `Enemy` once the turret is gone; synced
target id, drop point, phase, ticks to impact, radius; never saved; discarded without a blast when it missed its flight
time, i.e. its chunk was unloaded and loaded again; render distance 160). **Open sky = the MOTION_BLOCKING heightmap and
never in a ceiling dimension** (`JavelinWeapon.openSky`; the Nether's heightmap stops at its roof). `turret_weapons/
javelin.json` (range 48, fire_interval 160, damage 40, min_range 8, blast_radius 6, blast_edge_damage 15, energy
10000/shot of 30000, max_input 4000, apex 60, climb_ticks 40, dive_ticks 20). `TurretImpactEvent.JAVELIN_BLAST`.
Client: model `design_weapons.py` `javelin_turret` (Kit 256; silo on root, still; radar mast = `yaw_pivot` turning about
its own axis `JV_MAST`; `door_l`/`door_r` **procedural**: `WeaponAnimatable.doors`, opened by `ClientTurret` while
engaged, kicked open by a launch in `TurretFireEffects`, eased in `WeaponModel`; `round` = the loaded missile, hidden by
the fire clip until the next rises, and by no_ammo) and entity `turret_javelin` (cyan nose via `RocketRenderer<T>`,
now generic with a glow colour); `client/JavelinEffects.java` (climb and dive trail with flame: `SmokeTrailRenderer` `COLUMN` and `ROCKET`, the dive
under `diveTrail(id)`, roar and rising whistle `Follow` sounds, the mark: hologram double chevron `vfx/chevron.png` +
a flat alpha-blended ring band (orb texture) shrinking from the blast radius, cyan → red blinking in the last 20
ticks; Overwatch drop marker at the crosshair); presets `JAVELIN_LAUNCH/EXPLOSION`; `ClientPacketHandler.
rocketBlast(level, event, preset, dust)`; sounds `javelin.launch/fly/dive/explode` (placeholders, SOUND_SHEET 77–80).
Parts `javelin_silo/radar/mount` (`gen_recipes.py` `HUGE` set: assembler 400 ticks / 25,000 FE, Missile Launcher tab),
ammo recipe 4 iron + 2 TNT + 1 firework rocket + 2 redstone (100 ticks, 2,000 FE). Tests `JavelinTests` (17). Showcase
`-Pshowcase=javelin` (`JavelinShowcase`, event-driven by launches; module mounted at tick 70 once the camera is set).
Final review findings fixed (RED→GREEN): drop point frozen during the climb, the Nether roof counted as open sky,
Overwatch refused slabs/paths, a missile in an unloaded chunk resumed later. Deferred minors (ledger "Final: minor"):
float drop point far out, the climb column's head lingers during the dive, peak particles at impact ~210/s, cluster
ranking counts only candidates, Overwatch on a wall face / sky miss, no "no open sky" hint, `affects()` may load the
turret's chunk, per-frame entity scan. Open, the user's eye: the module icon's dish pokes ~2 px above the hotbar slot;
the cold-launch gas is modest; the Overwatch drop marker was not seen in a scene. How to test: `docs/TESTING.md`
"Javelin Missile (0.5.0)".

**Brood Cannon** (2026-10-24 00:10–00:58; plan `docs/superpowers/plans/2026-10-23-brood-cannon.md`, ledger with every
Ruling `.superpowers/sdd/2026-10-23-brood-cannon/progress.md`; Tasks 1–4 + showcase done, 339/339; final review next).
Shared unit layer in `unit/` for the Hive Carrier too: `TurretUnit` (home, unitWeight), `TurretUnits` (counts a unit
only while it ticks; a unit that skipped ticks, i.e. came back from an unloaded chunk, discards itself: non-saved
entities are neither saved nor removed on unload; units register at spawn; cleared on server stop),
`TurretBaseBlockEntity.hits` never hits a unit, `TurretAggro` adds a
unit target goal (priority 3), server config `maxTurretUnits` 96. `BroodSpiderEntity` (PathfinderMob, GeoEntity; stats
from `SpiderStats.of(StatSheet)`; a NearestAttackableTargetGoal (randomInterval 10, mustSee) whose findTarget takes the
nearest candidate a path reaches (≤ 3 path searches: 1.20.1 ignores mustReach there) over `canAttack` = super + filter
copy + grounded; Chase repaths every 20 ticks, drops a target two short paths in a row, bites with a pounce; GoHome +
restricted stroll; `.noSave()` types, no portals, no leads (else a boat's passengers or a portal clone them);
owner/trusted hurt it only with trustedCanDamage; death: 10 ticks of red blink, then a flat burst, no vanilla poof).
`BroodCannonWeapon extends MortarWeapon` (arc, ground-only, min range, Overwatch from the Mortar; item + FE; `ready()`
over `WeaponState.unitsFull`); `BroodCapsuleEntity` (Mortar's half-step gravity path, ignores creatures; since 0.6.8 a loose body from the first touch: states FLYING, LOOSE,
HATCHING, OPEN; `fly()` and `roll()` run on both sides, `lean()` tips it off edges; hatches at rest, open_ticks after landing at the earliest,
ROLL_MAX later at the latest; releases min(units, room) spiders, unitWeight until open);
`brood_cannon.json` (range 32, interval 120, damage 4 = bite, energy 4000/16000, cap 12, 3 per capsule, spider 16 HP,
speed 0.27, sight 16, burst 6 r 2.5, home 6). Client: models `brood_cannon_turret`, `turret_brood_capsule`
(petal_i/leaf_i), `brood_spider`; `BroodSpiderRenderer` (health glow, red blink dying, no tip-over),
`BroodCapsuleRenderer` (draws `turn`, the lowest corner on the ground), `ShellShards` (the model cut by random planes, rigid bodies, client only), `BroodEffects` (`TurretImpactEvent` BROOD_LAND 7, BROOD_OPEN 8, SPIDER_BURST 9), presets
BROOD_LAUNCH/LAND/OPEN, SPIDER_BURST; sounds 81–85 (placeholders). Lesson: **`GameTestHelper.onEachTick` keeps its
runnables in a hash map, so their order changes every tick: never key a test on an exact counter seen by two
runnables** (it caused the javelinFollowsThroughTheClimb flake). How to test: `docs/TESTING.md` "Brood Cannon (0.5.0)".

**Hive Carrier** (2026-10-24 01:20–01:45; plan `docs/superpowers/plans/2026-10-24-hive-carrier.md`, ledger
`.superpowers/sdd/2026-10-24-hive-carrier/progress.md`; Tasks 1–5 done, 366/366; showcase `-Pshowcase=hive` run and
checked 2026-10-24 05:56 at the user's word: launch, drones up close, sky fight with the phantom, kamikaze, docking,
night relaunch, GUI, icons). `HiveDroneEntity`
(PathfinderMob, no gravity, no navigation: per-state desired point + velocity lerp through vanilla move, which keeps it
out of blocks; LAUNCH/PATROL/ENGAGE/RETURN/KAMIKAZE synced; target goal searches a full cube (vanilla looks ±4 blocks
vertically); hitscan bullets from the chin, valid targets only, flyers too; kamikaze below 25 % HP or out of bullets
with a target; docks at its bay; shot down: falls, no blast); `DroneStats.of`; `HiveCarrierWeapon` (turn_speed 0 =
Overwatch watch-only; ammo_per_shot 0, onFire pays per drone: docked first for reload_energy, then new for a Hive Drone
+ energy_per_drone; `WeaponState.dockedDrones` saved as DockedDrones (and copied by the Fortress loot table), given back as Hive Drone items when the module comes off, lost when the base is destroyed; bays `BAYS` = design HC_BAYS; `dock()`);
`hive_carrier.json` (range 32, interval 600, damage 2 = bullet, 3 per wave, cap 9, 2000/500 FE, drone 20 HP, 60
bullets, shot every 5 ticks, reach 16, patrol 32, kamikaze 25 % / 10 / 3, speed 0.45, idle 100). `TurretImpactEvent`
DRONE_SHOT 10, DRONE_KAMIKAZE 11; client `HiveDroneRenderer`, `HiveEffects` (tracers, kamikaze trail and blast, fan
hum ≤ 3), presets HIVE_LAUNCH, DRONE_MUZZLE/TRAIL/KAMIKAZE; sounds 86–89; parts hive_hangar/relay/bays;
`WeaponStatRows` Hive branch (energy/drone, drones/wave) and two-decimal fire rates under 0.1/s. Final review (Opus
xhigh) fixed: a kamikaze bursting on the previous tick's collision (under ceilings, in leaves), drones stuck in LAUNCH
under a low roof (give up after 40 ticks or a roof), drones docking into another module (home must hold a Hive
Carrier), drones stuck over the roof above their bay (dock after 40 ticks without progress within 4 blocks), bullet
impacts over the particle budget (lean DRONE_IMPACT, none on mid-air misses). Docked drones are saved with the
turret (`DockedDrones` in its NBT; the user chose this 2026-10-24 06:02, test `dockedDronesAreSaved`); flying ones are
not. Homeless-drone tests use `HiveTests.NEAR` (patrol radius 8, home 6-8 blocks off the husk): on the wide circle a
drone that missed its husk early could hover out of reach (one flake, 06:04).
How to test: `docs/TESTING.md` "Hive Carrier (0.5.0)".

**2026-10-23: 0.5.0 "Fortress Turret Base" built, NOT committed, not tested by the user in game** (spec PLAN §8
"Fortress Turret Base 3x3", plan `docs/superpowers/plans/2026-10-23-fortress-turret-base.md`, 4 subagent tasks; every
ruling in the ledger `.superpowers/sdd/2026-10-23-fortress-turret-base/progress.md`, task reports beside it). Everything
sits in the working tree; the user commits. `mod_version=0.5.0`, changelog `UPLOAD.md` "0.5.0", store text
`DESCRIPTION_UPDATE_0.5.0.md` (already applied to both DESCRIPTION files), gallery `17_fortress_base`. **Only the base**:
no huge (3x3) weapon exists yet, the user designs the first ones (roadmap: 0.5.0 = base + 1–2 such turrets); until
then a Fortress stays empty and every current module is refused on it. **0.5.0 ships the Fortress with all three 3x3 turrets (user 22:14): do not upload before the Hive Carrier is done** (final review; user 21:34–21:47: Javelin Missile → Brood Cannon → Hive Carrier, one at a time, native execution; spiders/drones have HP, attack animations, and draw mob aggro). Final review (Opus xhigh): ready with fixes, all done 21:50–22:10 (tests RED→GREEN, 301/301): comparator change notices reach every cell's neighbours (`TurretBaseBlockEntity.setChanged`, also fixes Large), a stray Fortress cell leads to no core (`FortressTurretBaseBlock.corePos` checks a real core), one `TurretBaseBlock#footprint(state, pos)` used by redstone and the Feed Hub, an explosion test (one drop), damage sparks from the hull's rim per kind (`ClientTurret`; only armed bases have a ClientTurret, so a Fortress sparks once a 3x3 weapon exists), weapon glows re-checked after the MODEL_GLOW polygon offset (default scene, no bleed). What it is: `BaseKind.FORTRESS` (last ordinal:
it goes over the wire); `FortressTurretBaseBlock` (`CELL` 0–8, the core is cell 4 in the middle and holds the
`TurretBaseBlockEntity`, the 8 parts are `TurretPartBlockEntity`; `corePosOf` is arithmetic; `placeAt(level, core,
block)`; floor only, the 3x3 centred on the clicked block); every former `large()` ternary is an exhaustive switch per
kind (HP, blast, damaged drop, `TurretHitboxEntity` kind field, redstone over all 9 blocks, mount centre, render box,
tooltips, Overwatch camera, muzzle fallback; the `large()` shims are gone); HP from server config
`fortressBaseHealthMultiplier` 5.0; loot table `cell: "4"`; model `tools/blockout/design_fortress_base.py` (bones plinth,
body, buttress, `glow_windows`/`status_light` = the corner plates' strips, deck, energy_ring, weapon_mount, armor_t2 +
vents_t2, fins_t3 + glow_fins_t3), textures generated one at a time; the Fortress Frame part (`parts.json`: bones plinth
+ buttress) and the recipes in `tools/gen_recipes.py` `main()`; Feed Hub `findFeeds` takes each multiblock's own
footprint (all 9 blocks on one structure); the Turret Configurator finds the core through `TurretBaseBlock.core` (this
also fixes the Large base, where only its core block worked); a JEI info page. Tests: `FortressBaseTests` (14), 298 in
all. Showcase `-Pshowcase=fortress` (`FortressShowcase`, 2026-10-23 21:10–21:20): tiers distinct, health colours,
hologram 3x3 on the crosshair block, Feed Hub, wreck and drop, items, night not fullbright. **Fixed from it**: glow
z-fighting. A base's faces are in the chunk mesh (`BakedTurretBaseModel`) and the glow pass redraws its glow faces
through GeckoLib, whose float rounding differs; on sloped faces (the Fortress strips and T3 spines) the glow lost every
other pixel row (dark hatching). `BastionRenderTypes` MODEL_GLOW now has `POLYGON_OFFSET_LAYERING` (a decal offset).
That also cleared the same hatching on the Large base's side panels (visible in the 2026-10-08 `showcase_health_large`);
a `-Pshowcase=health` rerun showed the standard and Large bases and the Tesla Coil otherwise unchanged. Before/after
crops: `.superpowers/sdd/2026-10-23-fortress-turret-base/task4-previews/`. My calls (controller; the user may change
them): core in the centre, the footprint centred on the clicked block; HP ×5.0 (500/1,250/2,500); 3 Repair Kits; blast
`detonate(4.5f, 6f, 1.4f)` and DESTROYED scale 2.0 (the large destroy sound); hitbox 2.95 wide, reach 2.6; Overwatch
camera 5 above / 8 behind; render box inflate 8; muzzle fallback 100 (squared); Fortress Frame = 4 iron blocks + 1
diamond + 1 redstone block (200 ticks, 8,000 FE, Large Turret Base tab); Fortress = frame + 2 Heavy Base Plating + Heavy
Base Housing + Heavy Servo Turntable (400 ticks, 25,000 FE); repair 300 ticks, 12,000 FE; the centre cell is checked
for mobs in the hologram (Large skips its clicked block); `status_light` = the two front plates' strips; the Fortress
Frame item shows no glow; id_id "Base Turret Benteng" / "Rangka Benteng"; the decal offset on every model glow;
`BastionNetwork.PROTOCOL` stays 13. Open, the user's eye: the T3 fin banks read as spiky combs side-on; the turntable
top shows a radial star (as on the other bases); the hand view shows mostly the core top (same fit as Large); T1 and T2
hotbar icons differ little; the Fortress Frame icon is a flat ring. Parked minors (reviews): a direct "a huge module
fits only a Fortress" test once one exists; creative `playerWillDestroy` on a part untested and no build-height or
world-border check (both as Large); configurator PASS/denied paths untested. How to test: `docs/TESTING.md` "Fortress
Turret Base (0.5.0)".

**2026-10-23: 0.4.0 "early game turrets" built, NOT committed, not tested by the user in game** (spec PLAN §8 "Turret
early game", plan `docs/superpowers/plans/2026-10-22-early-game-turrets.md`, 7 subagent tasks; every ruling in the
ledger `.superpowers/sdd/2026-10-22-early-game-turrets/progress.md`). Everything sits in the working tree; the user
commits. `mod_version=0.4.0`, changelog `UPLOAD.md` "0.4.0", store text `DESCRIPTION_UPDATE_0.4.0.md` (already applied
to both DESCRIPTION files). Not uploaded: 0.3.2 goes up a few days after 2026-10-22, 0.4.0 about a week after that. What
it is: `BaseKind` (STANDARD/LARGE/MAKESHIFT) on `TurretInventory` and `WeaponModuleItem`; the Makeshift Turret Base
(`MakeshiftTurretBaseBlock`, HP 50 from server config `makeshiftBaseHealth`, no tier/modules/FE/Connector, cracks
`CrackLayer`, scrap loot `bastion:gameplay/makeshift_scrap`); four MAKESHIFT modules: Cobblestone Turret, Snowball
Repeater, Potato Shotgun (`SlingWeapon`, data bullets drawn as lit sprites by `TracerRenderer.spawnPellet`) and Arrow
Launcher (`ArrowLauncherWeapon extends MortarWeapon`, `TurretArrowEntity extends Arrow`, drag-aware
`Ballistics.highArc`, floor only through the `TurretInventory` upright check); ammo tags
`bastion:ammo/{pebble,snow,potato,arrow}` and `#bastion:ammo_early` (kept out of `#bastion:ammo`); crafting-table recipes
(`tools/gen_recipes.py` EARLY); models by `tools/blockout/design_makeshift_base.py` and `design_weapons.py`; client VFX
`client/EarlyEffects`; client mixins `ArrowMixin`/`AbstractArrowMixin` (`require = 0`); 6 placeholder sounds
(SOUND_SHEET #71–76; drop the changelog's placeholder Note once real ones are in). **Known state**: (1)
`run/config/bastion-turrets.toml` had a stale `[arrow_launcher] shell_speed = 2.2` (written by Forge before the JSON
default became 1.4; it overrides the JSON and failed 6 GameTests). Reset to 1.4 with the user's permission on
2026-10-23 06:19. All 283 GameTests pass (`build/gt-blast-green2.log`; laserHitsAStrafingTarget flaked once, known). (2) Showcase run 2026-10-23 06:23 and 06:31 (`-Pshowcase=early
-PshowcaseWorld=showcase_fx`, `run/screenshots/showcase_early_*`): models, fire clips (Arrow Launcher strings
straighten, rack refills; Snowball drum turns; Potato pump; Cobblestone reload), side views, wreck, items and GUI read
as designed. Fixed from it: (a) vanilla `position_color_tex_lightmap` never reads the lightmap, so `translucentGlow` is
fullbright whatever light is passed; the sling shots and every `SmokeTrailRenderer` trail (arrow wind streaks, and
rocket/missile/mortar smoke since they shipped) glowed at night. New `BastionRenderTypes.translucentLit` (vanilla text
shader, same vertex format, reads the lightmap, fogs) for both; before/after night frames confirm. (b) `ARROW_MIST`
scale 0.5 → 2 (0.05 → 0.2 blocks), life 14 → 18: the tipped mist was invisible from 15 blocks; now faint green puffs.
(c) `EarlyShowcase` landed frames follow the stuck volley (the launcher shoots the nearest husk past min range, not its
own). Open, the user's eye: the heaviest crack stage (15 % HP) reads as near-black blotches, not cracks; proposed
thinner 1-px jagged lines in dark brown. (3) Committed 2026-10-23 as 0.4.0 (69c08c1, user "commit" 13:32); not pushed, not uploaded. Upload folders `build/upload/{0.3.2,0.4.0}` (jar, changelog, store text, gallery, LANGKAH.md); the 0.3.2 jar was rebuilt from 2cacf9d because the old `build/libs` one held 0.4.0 work. Gallery 13–16 from a `-PnoDevMods` showcase run. User decisions: design 2026-10-14 (a separate locked base, every
arrow with its effect, iron in every recipe, the spec's numbers); 2026-10-22 22:00 version 0.4.0, 22:03 models by
script, 22:15 scrap drop (1 iron ingot + 2 planks), floor/wall/ceiling with the Arrow Launcher on floors only, subagent
execution. My calls (controller; the user may change them): bullet speeds 2.0/2.5/1.8 with lead 0.9; Arrow Launcher
`shell_speed` 1.4 (2.2 cannot reach min_range 6 and arcs 38 blocks high), gravity 0.05, drag 0.99, pitch 40–85 (user 12:59, was 20–85); a
volley is 1 arrow at the target's feet + 5 on the 1.5 ring (6 on the ring miss a lone mob); stuck arrows vanish after
`stuck_ticks` 200; an empty makeshift base takes `#bastion:ammo_early`; axe and pickaxe; Creative Ammo fires plain
arrows; id_id name "Base Turret Darurat"; locked ammo frames hidden on a makeshift base; the arrows' tipped swirls
replaced by our mist, water bubbles and splash suppressed, spectral ammo drawn with the spectral texture, arrows stuck
in a player stay vanilla; a destroyed makeshift base bursts into wood and dust (no amber blast), mounting creaks, no
smoke wisp; Snowball fire clip 0.15 s; Arrow Launcher pivot/muzzle kept; the update tag carries the HP (also fixes a
standard base's lights after a rejoin); a re-placed base drops a weapon that no longer fits; a mob hit by a tipped or
spectral turret arrow keeps vanilla's effect swirls (the game's display of a potion effect; vanilla
`Arrow.doPostHurtEffects` keeps the potion's visibility; the Machine Gun's slowness hides its own), the store intro says
so; `BastionNetwork.PROTOCOL` stays 13 (no `bastion:main` packet changed; the menu's open data rides Forge's
`NetworkHooks`, and new registry entries keep 0.3.2 clients out). Final review (Opus, xhigh): no Critical; the drag
closed form matches vanilla's arrow tick to 1e-14. Fixed after it: an empty makeshift base on a wall or ceiling refuses
arrows (`TurretInventory.isAmmo`; no Arrow Launcher can mount there, so a hopper would fill it with dead stock; test
`wallMakeshiftRefusesArrowsWhenEmpty`); the spectral Glowing time is the JSON param `glow_ticks` (200). **User
decisions 2026-10-23 06:19**: (a) the Arrow Launcher keeps aiming at the feet, no lead (Mortar solver; flight 2.1–2.7
s, so it hits standing mobs and crowds, a walking zombie mostly escapes; TESTING step 9 keeps `ai false`). (b) A
destroyed makeshift base no longer blasts (`TurretBaseBlockEntity.destroy` skips `BastionExplosion` for MAKESHIFT;
test `destroyedMakeshiftDoesNotExplode`); it only bursts into wood and dust. **User decision 2026-10-23 12:59**: the
Arrow Launcher's ballista read as a crossbow that could aim level (it rested at min_pitch 20 and was built like one), so
it is now a hwacha (`design_weapons.py arrow_launcher`: a box with 20 holes on a two-wheeled cart, small bow at the
box's back, arrows slide in from behind; the scratch `write_anims.py` regenerated its clips) and `min_pitch` 40 in the
JSON and, with permission, `run/config` (test `arrowLauncherRestsLookingUp`; the drag solve never goes under 45, so
reach is unchanged). The held item is drawn tilted 40 (`WeaponModel.HELD_PITCH`, matched by `fit_item_display.py
HELD_PITCH`). Showcase 13:16 checked the model, fire clip, hotbar and GUI icons. 284/284 GameTests
(`build/gt-hwacha.log`); satelliteHalvesBreakTogether flaked once in the RED run ("drops: []", unrelated). Tool
drift: `design_weapons.py` rewrites `missile_launcher_turret.geo.json` and `fit_item_display.py` rewrites the two
`*_turntable.json` item models differently from the committed files; restore those after running them. Deferred minors (ledger): the drag solve runs about 400–700 evaluations per tracking launcher-tick (cache per tick,
fewer bisections), arrow hits skip `TurretHurtSounds`, a client arrow may puff dust at a hit mob's feet for a tick.
Flaky in the Task 7 runs: bulletsTakeTime, controlHubInfoLines (once each, compat runs, code unchanged). How to test:
`docs/TESTING.md` "Early game turrets (0.4.0)" (reset the config line first).

**2026-10-22: 0.3.2 committed and pushed (not tagged, not uploaded): Overwatch launcher control + every Overwatch minor;
not yet tested by the user in game** (spec PLAN §8 "Overwatch: mode, tembak per klik & lock Rocket/Missile", plan
`docs/superpowers/plans/2026-10-22-overwatch-launcher-control.md`). Release plan (user 22:00): versions are now committed
with changelog (`UPLOAD.md`) and store text (`DESCRIPTION_UPDATE_0.3.2.md`) ready, uploaded later by the user: 0.3.2 in a
few days, 0.4.0 (next, started 2026-10-22) about a week after. Under control the Rocket and Missile
Launchers fire one shot per press (`WeaponType.firesPerClick`, `TurretBaseBlockEntity.tickPerClick`; fire_interval
ignored, holding fires once, presses on empty tubes dropped); R (`OverwatchClient.MODE`, `OverwatchSessions.toggleMode`)
flips the turret's own Salvo setting. Missile Single: the crosshair's mob, else a random filter enemy that hits by the
filter (`TurretRocketEntity.underFilter`); a controlled missile that loses its target turns to the filter
(`randomRetarget`). Missile Salvo: presses lock (`ManualControl` locks, `OverwatchLocks` S->C), 12 locks + 12 tubes
launch, never a partial load; use key undoes the last lock. HUD numbers on every turret, lock brackets with xN. PROTOCOL 13.
Changelog in `UPLOAD.md` ("0.3.2"). Manual checklist:
`docs/TESTING.md` "Overwatch: launchers". Flaky seen during the build: feedHubScrollFollowsShrink, laserHitsAStrafingTarget,
feedHubDropsOwnShare, powerPortTakesFeOnlyWhenFormed (all outside the changed code). Final review (Opus, xhigh): no
Critical; 2 Important fixed (presses arriving in one tick now fire one per tick while a tube is loaded; crosshair red
while a launcher cannot fire, Missile Salvo excepted). Then (user 21:00) every minor fixed, this review's and the 0.3.0
review's: presses kept per input in order with their own target (`ManualControl.takePresses`, UNLOCK), dropped on a
weapon change; locks need the launcher's sight (no locking through walls); `MAX_LOCKS`; `TargetSelector.random` (sight
checks only until one fits); taking control or letting go stops a running salvo; a Single rocket fires only once seated
(a slide timer per tube, `WeaponState.slideTicks`); ←/→ and R once per `REQUEST_TICKS` (4) on the server, R once per press on the client;
←/→ skips turrets whose chunk the client lacks; ending a session never loads the turret's chunk; creative/spectator
players never hit by controlled shots; ←/→ keeps F5 and zoom; no Jade popup in a session
(`client.compat.jade.OverwatchJadePlugin`); mouse turns 1/zoom as fast (`MouseHandlerMixin`); hover bracket skips owner
and self and needs the launcher's sight; HP number from the bar's health; "lock" hint in Missile Salvo; JEI text says the
key can be changed; the hub's map hint shrinks to fit. Second review (Opus, xhigh, no Critical/Important) minors fixed
too: each press fires at its own creature (Missile Single in a lag spike); a session's end releases its `ManualControl`, so
a turret out of reach lets go on its next tick; `MouseHandlerMixin` is optional (`require = 0`); R state resets per
session; the hover bracket skips creative/spectator players; the rocket click test runs from the launcher's first tick. Kept on purpose: the Workstation's Craft button greys out when it
cannot craft (0.3.0 review noted it; it is the intended feedback). The "0 locked" GameTest flake's cause: a test in a
fresh chunk cannot look entities up by id for a few ticks; lock tests now wait (`once`/`clickOn`). 245/245 (with
`-PwithCompatMods`: only the known fixed-tick flake feedHubScrollFollowsShrink); 248/248 after the second review.

**2026-10-21: 0.3.0 committed and pushed: Overwatch Link** (spec PLAN §8 "Overwatch Link: kendali turret jarak jauh",
plan `docs/superpowers/plans/2026-10-20-overwatch-link.md`). A Hub Connector with remote control: Take control of a
linked turret from the Control Hub's map; client-side camera (Camera mixin, approach like Superb Warfare's drone, code
not copied): raised third-person "sky view", F5 sight over the barrel, CCTV HUD (HP, ammo/FE, heat, charge, reload,
shot marker), Mortar arc, manual aim/fire, 1.5x reach (`overwatchRangeMultiplier`), works on switched-off turrets. Also
in 0.3.0: amber Gun/Shotgun/Sniper bullets (`bullet_color`), hub right-click opens the screen with anything in hand
(shift + right-click links/places), the Machine Gun spin-down fix. 224/224 GameTests. Changelog in `UPLOAD.md`, store
text in `DESCRIPTION_UPDATE_0.3.0.md`. Dev only (src/dev, never in a jar): `/bastiondev ai true|false` and
`knockbackimmune true|false`; a mixin that draws ToroHealth's damage numbers bright (ToroHealth passes light 0).
Still to check in game: `docs/TESTING.md` "Overwatch Link" 15h–15j (F5 clear on the Railgun, shot marker, thin
crosshair, RELOAD bar). Open: missile homing under control (user still deciding; now: only the crosshair's mob, else
straight); flaky multiblock/drop GameTests got more frequent (fixed-tick formation checks; harden them on request);
"Damage Numbers" mod (CurseForge 1754205) is <2 weeks old: reconsider after ~2026-11-03.
Deferred minors from the 0.3.0 review: switching turret resets F5/zoom; Jade popup may show during a session; the
Workstation's Craft button now greys out when inactive (FlatButton); no mouse-sensitivity drop when zoomed; a modified
client can spam ←/→ or lock missiles through walls; creative players can be hit by manual shots with PvP on; a session
ends if ←/→ lands on a turret the client has not loaded (only with a config-enlarged reach); ending a session can load
the turret's chunk; the hub hint has little room at the minimum panel size.

**2026-10-20: 0.2.2 committed, tagged `v0.2.2` and pushed: JEI & Jade compat** (plan
`docs/superpowers/plans/2026-10-20-jei-jade-compat.md`, spec PLAN §8 "Compat JEI & Jade"). Changelog in `UPLOAD.md`, store
text changes in `docs/release/DESCRIPTION_UPDATE_0.2.2.md`. Tested in game by the user: JEI station/weapon/info pages,
Jade on turrets. Still to test (`docs/TESTING.md` "JEI & Jade"): the + button (R on Kinetic Rounds in the Ammo
Workstation GUI), Jade on stations/hubs, runs without JEI/Jade. Next round after that: The One Probe (`BlockInfo` is ready).

**2026-10-19: 0.2.1 committed, tagged `v0.2.1` and pushed** (with the 0.2.0 commit; 0.2.0 was uploaded by the user,
never tagged). 0.2.1 = the turret stats config and the Dome push below; changelog in `docs/release/UPLOAD.md`, store
text changes in `docs/release/DESCRIPTION_UPDATE_0.2.1.md`. The user uploads the jar.

**2026-10-18: Repulsor Dome push by distance (in 0.2.1).** `RepulsorDomeWeapon.push(knockback, range, distance)` =
knockback + (range - distance from the orb), so 6 at the edge of its 9 blocks, +1 per block closer, 15 in the middle
(~12.5 against the 2x2 base). Config `knockback` for the Dome now means the push at the edge. 179/179 GameTests.

**2026-10-17: turret stats config (in 0.2.1; tested by the user in game 10-18, live reload works).** `config/bastion-turrets.toml`
(`config/TurretStatsConfig`, spec PLAN §8 "Config stat turret", plan `docs/superpowers/plans/2026-10-17-turret-stats-config.md`):
16 weapons x (15 common stats + their JSON params), written with the mod's numbers (user 10-18; a number equal to the
mod's value is no override, so datapacks still count); `WeaponDataLoader` keeps raw JSON and
serves raw + overrides (`WeaponData.withOverrides`, `merge`, `rebuild`); `ModConfigEvent.Reloading` -> server thread
`TurretStatsConfig.reloaded()` -> rebuild + `WeaponDataSync` to all. 175/175 GameTests (also with compat mods). Final-review fixes: `Hitscan.damage` ignores 0/NaN, `StatSheet.damageScale()` for splash/blast/field, ammo_per_shot 0~1 (0~0 on no-item weapons), energy_capacity <= 3,000,000 and max_heat <= 3000 (GUI 16-bit bars). GameTests restore the previous config value; `runConfigLeavesEveryValueAtDefault` names numbers left in run/config.

**2026-10-17 00:15: 0.2.0 committed** (`mod_version` 0.2.0; changelog and store text in `docs/release/UPLOAD.md` /
DESCRIPTION.*): Control Hub cube + Hub Connector, Ion/Plasma turrets, every turret's sounds from Gemini Omni takes
(`tools/cut_sfx.py`, video scenes in src/dev VideoShowcase), Mortar whistle removed, hang + groan fixes. Uploaded by
the user; pushed with 0.2.1 on 10-19. Not committed on purpose: `sfx/` (sound sources, the user decides), `modlist.html`.
Remaining placeholders: machine_gun.overheat (user supplies), Workstation, Control Hub, turret.tier_up. The notes
below are the history that led here.

**State at a glance (2026-10-10 16:30):**
- **Turret Control Hub, cube + Hub Connector revision: built, uncommitted, not yet tested by the user in game** (NOW 0).
  User 15:01: the hub became a **3x3x3 cube** (Interface in the middle layer at eye level, satellite on top, 5 tall) and
  turrets only show in a hub when they hold a **Hub Connector** linked to it (new turret slot; satellite reach still
  applies; 8 casings per craft; 4 connectors = 2 copper, 1 redstone, 1 ender pearl). Design 15:10, 5 s restart rule
  15:10, spec (PLAN §8 "Turret Control Hub") 15:19. Plan `docs/superpowers/plans/2026-10-10-control-hub-cube-connector.md`,
  all 6 tasks done (native / executing-plans, ledger `.superpowers/sdd/2026-10-10-control-hub-cube-connector/progress.md`,
  kept until the commit; the first version's ledger `.superpowers/sdd/2026-10-10-turret-control-hub/` too).
  Final review (fresh reviewer, opus): no Critical, 2 Important, both fixed test-first (shift + right-click on any block
  cleared a connector stack's link, now only in the air; no test for a foreign block in the bottom/top layer or for the
  problem order, now pinned), 2 Minor deferred (NOW 0). 152/152 GameTests after the fixes, also with `-PwithCompatMods`.
- Git: `main` at `4abf5ab` ("Ion Rifle, Plasma Repeater, Plasma Cannon; Plasma Cell; sound sheet"), **4 commits not
  pushed** (`32ba29a` 0.1.2 work, `d25ce7d` compat + Railgun trail, `73fa0df` module tiers + Dome reach, `4abf5ab`
  Ion/Plasma); GitHub has `v0.1.1` (`40db2a2`). `mod_version` is still **0.1.1**; the next release is **0.2.0** (user 10-14, was going to be 0.1.2: too many changes;
  still Beta; "0.1.2 work" below = 0.2.0), not released (changelog in
  `docs/release/UPLOAD.md`). Uncommitted now: the whole Control Hub with its cube + connector revision (code, assets,
  generators, docs) and the `feedHubIdleIsCheap` rewrite; plus `modlist.html` (the user's file, never commit it). Commit
  only when the user says "commit" (commit the hub as one piece, never the 3x3 version alone).
- **Bug from the user's PC (18:47), fixed, confirmed fixed by the user on the PC (19:03):** after placing 6+ Large Turret Bases, leaving
  and rejoining hung the world load (not reproducible on the Mac). Cause: both base blocks use `dynamicShape()`, so the
  light engine (own thread) calls `propagatesSkylightDown` -> `getShape` -> `TurretBaseBlock.core` with the ServerLevel;
  `level.getBlockState` off the server thread does `supplyAsync(main).join()`, and while chunks load the server thread
  waits for that light work -> deadlock (timing-dependent: more bases, chunk borders, more cores). Fix: `core()` returns
  null off the server thread (plain block shape there). Test `TurretBaseTests.baseShapeNeverWaitsForTheServerThread`
  (RED: timed out after 2 s; GREEN). If the PC still hangs, get `logs/latest.log` + a thread dump from the PC.
- **Real SFX (user 21:51), built 22:00, not yet heard by the user in game:** the user's sources in `sfx/` (root; Gun,
  Shotgun, Sniper, turret base, Pixabay minigun, `plasma_gun.mp3`) -> `tools/cut_sfx.py` (cut / split / loop / variants by
  pitch, levelled by RMS = placeholder +2 dB, mono OGG via soundfile; ffmpeg here has no libvorbis) -> 28 files.
  Machine Gun, rebuilt 10-11 from the user's three new takes (the Pixabay minigun is no longer used): the barrels' whir
  (`minigun spin up - spinning - spin down.mp3`, one gain for all three cuts so they join level) ~10 dB under the
  barrage: `spin_up` when the synced spin leaves 0, `spin_loop` (ClientTurret, TurretLoopSound) fading in over the last
  quarter of the spin and out as it slows, `spin_down` once the spin drops from >1/3. On top, per shot again
  (`machine_gun_fire.wav`): each shot plays the burst's roar from one of three points inside it through its decay, so
  shots 50-100 ms apart chain into one barrage (checked by mixing on the game's schedule: no dip over 6 dB while firing).
  Far: `machine_gun_fire_trail.wav`, 2-3 distant shots per piece. `fire_loop` removed.
  Plasma Repeater shots re-cut from 3-4 s (user: the opening burst was wrong);
  `turret.destroyed_large` for Large Turret Bases (DESTROYED event scale 1.6). 68 events, all files mono, 155/155 (10-11).
  SOUND_SHEET: status table, Pixabay credit, MiniMax H3 Audio prompts per turret for the rest (user 10-11: ComfyUI node `t22m003/ComfyUI-MiniMaxH3Audio`, three
  fields integrated_multimodal_description / overall_soundscape / non_diegetic_music = N/A, positive wording only since H3
  ignores negatives, FPS-game keywords, 4-12 s; earlier: video-generator prompts 23:07, user 22:52: one natural take of the
  whole event, e.g. a minigun spinning up, firing, winding down; never separated sounds or gaps: I cut, loop and combine;
  tails and variants derived from the take).
  Video-to-audio (user 10-14, Google Gemini Omni: input video <= 10 s, 720p 16:9): `-Pshowcase=video
  -PshowcaseWorld=showcase_fx` records a silent Rocket Launcher clip (src/dev VideoShowcase: side view, 1280x720 frames
  named by their ms into build/video-frames, ~24 fps; ffmpeg concat + fps=30). Cut 1.6-10.9 s ->
  build/omni/rocket_launcher_silent.mp4 (9.3 s): launches 0.5 / 2.3 / 4.1 / 5.9 / 7.7 s, explosions 0.8 / 2.6 / 4.4 /
  6.3 / 8.1 s: cut rocket.launch / rocket.explode from Omni's audio at those times. Omni's first pass used vanilla
  Minecraft rocket/TNT sounds (it recognised the game); the prompt that worked asks for an original AAA military
  shooter sound design and rules out fireworks/TNT/Minecraft. Its audio -> `sfx/rocket_launcher_generated.wav` ->
  cut_sfx.py: launch 0.555-0.95 s (+ pitch 0.94 variant: shots 2-5 start over the last rumble), explosions 0.95-2.37 /
  6.305-7.69 s. `rocket.fly` and `rocket.launch_tail` still placeholders. 155/155.
  Missile Launcher (user 10-14: single mode, one missile at a time so nothing overlaps, husks far for a long flight
  sound): `-Pshowcase=video_missile`, T3, empty tubes, one Missiles item handed over at 0.5 / 3.8 / 7.1 s (it loads and
  fires at once), husks 30-34 blocks out -> build/omni/missile_launcher_silent.mp4 (9.9 s): launches 0.5 / 3.7 / 7.0 s,
  ~1.45 s flights, impacts 1.9 / 5.2 / 8.5 s. Omni's audio (user: "pretty similar with rocket but okay") ->
  `sfx/missile_launcher_generated.wav` -> cut_sfx.py: missile.launch shots 1-2, missile.explode shots 1-2, `rocket.fly`
  = steady flight of shots 2+3 chained into a 1.34 s loop (new `chain()`; seams within the roar's own +-2.5 dB),
  `rocket.launch_tail` = shot 1 launch+flight through `muffle()` (900 Hz). Rocket + missile sets now all real except
  missile.reload (reload and launch fall on the same tick in game). 155/155.
  Laser Rifle (10-15): `-Pshowcase=video_laser -PnoDevMods` (no ToroHealth bars), T1, husks arrive 0.5 s into the
  recording in a row on the beam line (8.5 / 11 / 13.5 blocks) so the first charge is on camera ->
  build/omni/laser_rifle_silent.mp4 (9.9 s): charges start 0.35 / 5.30 s, beams 2.90 / 7.83 s (frame check), each
  beam ~0.4 s bright. Cycle is cooldown 50 + charge 50 ticks, so 5 s per shot. Omni's audio (user file
  build/omni/laser_rfile_generated.mp4) -> `sfx/laser_rifle_generated.wav` -> cut_sfx.py: charge = last 2.5 s of
  charge 2 (Omni started charge 1 late), +4 dB over the take's gain; fire_0/1 = shots 1/2 to the end of the ring-out
  (1.9-2.1 s); fire_tail = shot 1 muffled at 900 Hz. Game-schedule mix: build/sfx-sheets/laser_preview.wav, the
  charge->shot seam dips 2.5 dB at most. 157/157.
  Flamethrower (10-15): `-Pshowcase=video_flame -PnoDevMods`, T1 switched on/off (setEnabled, FLAME_BURSTS) so the bursts
  have any length; husks 4.5-6 blocks out, they keep burning (red) between bursts and get pushed back a little by each
  pulse -> build/omni/flamethrower_silent.mp4 (9.9 s): stream on 0.25-3.75 s and 6.2-8.75 s (frame check), 1.15 s
  tail. Omni's audio -> `sfx/flamethrower_generated.wav` -> cut_sfx.py: ignite_0/1 (renamed from ignite, sounds.json +
  gen_sounds.py) = each burst's swell, levelled to the roar (Omni made no distinct whoomph); loop = 6 s texture() of
  both steady roars (burst 1 is 4 dB darker before 1.1 s, skipped); burning = crackle 4.2-5.1 s. Previews:
  build/sfx-sheets/flame_preview_now.wav (as in game: the roar cuts from -17 to -33 dB in one tick) and
  flame_preview_with_stop.wav (+ Omni's 0.3 s collapse at 3.66-4.6 s, a possible `flamethrower.stop`, not added:
  asked the user, no answer yet). 157/157. Events: flamethrower.ignite (first pulse; Mortar fire patch too), .loop (while
  flaming, drops to 0 four ticks after the last pulse: no stop sound yet), .burning (burning targets, Mortar patch).
  Tesla Coil (10-15): `-Pshowcase=video_tesla -PnoDevMods`, Large Turret Base at ORIGIN with no FE; 3000 FE (one
  discharge) handed over at TESLA_SHOTS so the four discharges never overlap; husks 7-10 blocks out ->
  build/omni/tesla_coil_silent.mp4 (9.9 s): charges 0.21 / 2.61 / 5.01 / 7.41 s, bolts 0.83 / 3.23 / 5.60 / 8.03 s
  (frame check), ~0.4 s on screen, struck husks crawl with small arcs ~0.7 s after. Omni's audio (the user left it
  in ~/Downloads; copied to build/omni) -> `sfx/tesla_coil_generated.wav` -> cut_sfx.py: charge = charge 4 (the only
  one 0.6 s long; Omni started each charge late) +3 dB; zap_0/1 = strikes 2 and 4, 1.3 s; crackle_0/1 = first 0.3 s
  of charges 2 and 3; zap_tail = strike 2 muffled. Game-schedule mix: build/sfx-sheets/tesla_preview.wav, no dip at
  the charge->strike seam. 157/157. Events:
  tesla.charge (0.6 s, charge_ticks 12), tesla.zap (x2, volume 1.2), tesla.zap_tail (past 32 blocks), tesla.crackle
  (x2: idle sparks at 0.35, Railgun charge, Workstation).
  Sniper redo (user 10-16: replace the old takes with an Omni score): `-Pshowcase=video_sniper -PnoDevMods`, T1, camera
  behind the turret's shoulder, husks in a row 10-17 blocks out arriving 0.5 s in -> build/omni/sniper_silent.mp4
  (9.9 s, trim 0.4): charges 0.27 / 3.22 / 6.17 / 9.12 s (1.5 s, charge_ticks 30; the last runs off the end), shots
  0.27+1.53 = 1.80 / 4.74 / 7.70 s (muzzle-flash frame check). Omni's audio -> `sfx/sniper_generated.wav` ->
  cut_sfx.py: shots at 1.80 / 4.775 / 7.77 s, ring-out gone by ~2.1 s; fire_0/1 = shots 2 and 3 (both from silence),
  2.1 s; fire_tail = shot 2 muffled. One gain: shot 2's first 0.3 s at -14.5 dBFS, as the old take, Laser and Gun.
  No charge in this take: Omni scored a noise rumble at 0.05-1.75 s (flatness 0.75, no rising tone) and nothing
  before shots 2 and 3; the laser sight is faint from behind the turret (charge from the second take below).
  sniper_fire.wav / sniper_fire_tail.wav no longer used. Game-schedule mix:
  build/sfx-sheets/sniper_preview.wav. 157/157.
  Second take for the charge only: the scene now films from the side and above (camera -6.5/+3.5/+6.5 from the
  turret, husks 9-13 blocks out) so the green sight crosses the frame over the floor (over the pale sky its additive
  glow vanished) -> build/omni/sniper_charge_silent.mp4 (9.9 s, trim 0.4): charges 0.31 / 3.30 / 6.25 / 9.15 s,
  hits 1.82 / 4.75 / 7.73 s (husks-turn-red frame check). Omni's audio -> `sfx/sniper_charge_generated.wav`: four
  charges (0.35 / 3.35 / 6.35 / 9.20 s), each a hiss as the sight appears then a buzz; only the 3rd grows brighter
  into its shot (3 kHz band +16 dB), the others stay flat or fade. sniper.charge = its last 1.5 s before the shot
  (6.278-7.778 s), gain ref that take's shot 2 (4.815 s) at -14.5, +6 dB (Omni ~11 dB under the shot; ClientTurret
  plays it at 0.8, so in game it sits where the Laser's charge does). Shot cuts moved to 3 ms before each attack
  (4.787 / 7.772 s): the preview had a 25 ms hole at the charge->shot seam, now none. 157/157.
  Railgun (10-16): two clips, since a slug (40 blocks/tick) lands the tick it is fired and Omni would score one sound
  for shot and impact. `-Pshowcase=video_railgun -PnoDevMods`: Large Turret Base, 16 Rail Slugs (Creative Ammo would
  pay the FE too), no FE; 8000 FE at RAIL_SHOTS -> build/omni/railgun_silent.mp4 (9.9 s, trim 0.3): charges 0.29 /
  5.24 s (3 s; coil bands light up, arcs crawl over the barrel from 2.19 / 7.23 s), shots 3.33 / 8.27 s (hit-flash
  frame check). `-Pshowcase=video_railgun_impact`: no turret, four staged impacts (RAIL_IMPACT + RAIL_GROUND as
  RailgunEffects.land plays a block hit, colour 0xFF000000|energy_color as TurretFireEffects passes it). First take
  staged them on husks: Omni returned the video with NO audio track at all (likely its safety filter: people hit by
  an unseen gun). Now on the bare floor -> build/omni/railgun_impact_silent.mp4 (trim 0.1): impacts 0.43 / 2.80 /
  5.21 / 7.59 s (violet-flash frame check). Omni's audio -> `sfx/railgun_generated.wav`,
  `sfx/railgun_impact_generated.wav` -> cut_sfx.py: charge = first 3 s of charge 1 (0.312-3.312 s; charge 2 came in
  short), a crackling attack then a hum that brightens ~10 dB, left ~7 dB under the shot as Omni put it; fire_0/1 =
  shots 1 and 2 (3.405 / 8.143 s, to the end of the sizzle, ~1.85 s); one gain, shot 1's first 0.3 s at -13 (1.5 dB
  over Sniper/Laser); fire_tail = shot 1 muffled, -19.5. impact_0/1 = impacts 3 and 4 (5.303 / 7.597 s, both from
  silence), 1.8 s, own gain at -14 (a missile blast). Omni scored no arc crackle (user: fine, use the Tesla crackle):
  RailgunEffects.charging already plays tesla.crackle (0.5, pitch 0.8-1.1, 1 in 3 ticks once the arcs show at 65 %),
  now the Omni crackle, ~7 dB under the hum. Game-schedule mix with those crackles: build/sfx-sheets/railgun_preview.wav
  (seam dip 4 dB for 5 ms; fire + impact together peak -0.1, the placeholders were hotter). 157/157.
  Plasma Cannon (10-16): `-Pshowcase=video_plasma_cannon -PnoDevMods`, Large Turret Base, one Plasma Cell at each
  PCANNON_SHOTS (3.4 s apart, so a blast dies before the next charge), husks ~20 blocks out so the ball flies ~0.9 s
  (at 10 blocks it was 0.4 s: the shot's ring-out would sit under the blast); camera behind the gun's shoulder.
  Take 1 with husks: Omni returned NO audio track (second time, after the railgun impact on husks): the targets are
  now NoAI magma cubes (size 2; invisible husks still render to the spectator camera) ->
  build/omni/plasma_cannon_silent.mp4 (9.9 s, trim 0.3): charges 0.25 / 3.58 / 6.95 s (1 s), shots 1.29 / 4.59 /
  7.91 s, blasts 2.35 / 5.58 / 8.94 s (blast-flash frame check). Omni then refused the 9.9 s clip ("edited video
  duration 9.875 s does not match config duration 10 s": it re-times to 24 fps): clips are now exactly 10.0 s, 240
  frames at 24 fps (ffmpeg `fps=24,trim=start=<t>:duration=10 -r 24`). Omni's audio -> `sfx/plasma_cannon_generated.wav`
  -> cut_sfx.py (files plasma/cannon_*): one charge only (0.325-1.33 s, 1 s, as the game's; user: fine); shots 1.33 /
  4.63 / 8.05 s (~1 s each), blasts 2.37 / 5.63 / 9.01 s, a stray burst at 7.20 s where charge 3 should be. fire_0/1 =
  shots 1 and 2, hit_0/1 = blasts 1 (2.2 s, dies out) and 2 (to 7.18 s); shot 3 runs into blast 3. One gain: shot 1's
  first 0.3 s at -14 (between Railgun and Sniper); charge ~3 dB under the shot as Omni put it (as Tesla, Railgun).
  Game-schedule mix (2.5 s cycle, blast 0.6 s after the shot): build/sfx-sheets/plasma_cannon_preview.wav, seam
  smooth. 157/157.
  Repulsor and Repulsor Dome (10-16): two clips. Targets are cave spiders with removeFreeWill(), not NoAI: NoAI mobs
  skip physics and were never pushed (the GameTests' spawnWithNoFreeWill only drops goals); magma cubes squashed,
  stretched and dropped flames when they landed. `-Pshowcase=video_repulsor -PnoDevMods`: Repulsor (T1, Creative Ammo
  taken out, it pays FE), three pairs right / left / behind it, 500 FE at REP_SHOTS; each push throws one pair out of
  range and it turns to the next -> build/omni/repulsor_silent.mp4 (10.0 s @24 fps, trim 0.1): charges 0.34 / 3.03 /
  5.73 s (0.5 s), waves 0.87 / 3.55 / 6.25 s. `-Pshowcase=video_repulsor_dome`: Dome on a Large Turret Base, six
  spiders at radius 2.2, 2000 FE at DOME_SHOTS; burst 1 throws them to ~8 blocks (still in range), burst 2 out ->
  build/omni/repulsor_dome_silent.mp4 (trim 0.1): charges 0.35 / 4.82 s, domes 0.86 / 5.36 s (brightness frame
  check). Repulsor audio -> `sfx/repulsor_generated.wav` -> cut_sfx.py: three waves from silence (0.90 / 3.66 /
  6.11 s), each a whoosh swelling ~0.5 s and gone in ~1.5 s; push_0/1 = waves 1 and 3; push_tail = wave 1 muffled;
  one gain, wave 1's loudest 0.3 s at -14.5. No charge from Omni (neither clip): repulsor.charge = wave 1's tail
  reversed (1.81-2.41 s), 0.6 s so its loud end fades under the push's swell (a 0.5 s version left an 18 dB hole for
  40 ms; now a 5 dB wobble). Preview: build/sfx-sheets/repulsor_preview.wav. 157/157.
  Dome take 1 (user: the bursts sound like gunshots, a sharp crack then a boom; no charge): re-shot close up
  (camera -5/+3.2/-4.5 from the base; the ring spinning up is in frame, the dome sweeps past the camera) ->
  build/omni/repulsor_dome_silent.mp4: charges 0.35 / 4.85 s, domes 0.87 / 5.35 s; new prompt asks for wind and a
  pressure wave with no sharp transient. Take 2 (user: "better, like wind now"; again no charge) ->
  `sfx/repulsor_dome_generated.wav` (take 1 kept as repulsor_dome_take1_generated.wav) -> cut_sfx.py: gusts from
  silence at 0.79 / 5.32 s, a wind roar held ~1 s, gone by ~3 s; dome_burst_0/1 = each gust from ~70 ms in (its
  first rise from silence left a hole under the charge's fading end), dome_burst_tail = gust 1 muffled; gain: gust 1's
  loudest 0.3 s at -15; dome_charge = gust 1's tail reversed (1.75-2.35 s, 0.6 s, as the Repulsor's). Preview:
  build/sfx-sheets/dome_preview.wav, seam within the wind's own wobble. 157/157.
  Ion Rifle (10-16): `-Pshowcase=video_ion -PnoDevMods`, T1, Creative Ammo taken out, 1200 FE at each ION_SHOTS
  (1.8 s apart; logged as the capacitor dropping), three NoAI magma cubes close together (the core zaps the other
  two), camera from the side and above -> build/omni/ion_silent.mp4 (10.0 s @24 fps, trim 0.1): shots 0.54 / 2.20 /
  3.99 / 5.79 / 7.60 s, bolts land ~0.1 s later. Only ion.fire to cut (2 variants; it is also the far sound).
  Omni's audio -> `sfx/ion_generated.wav` -> cut_sfx.py: five shots from silence (0.600 / 2.230 / 4.070 / 5.820 /
  7.675 s, zap-crack and sizzle, ~0.9 s); fire_0/1 = shots 2 and 5 (least alike by spectrum); gain: shot 2's first
  0.3 s at -15.5. Preview at the game's 0.8 s rate: build/sfx-sheets/ion_preview.wav. 157/157.
  Mortar (10-16): `-Pshowcase=video_mortar -PnoDevMods`, Large Turret Base, one Mortar Shell at each MORTAR_SHOTS
  (4.5 s apart), three NoAI magma cubes ~15 blocks out (fire-proof: the patch does not burn them); the log gives
  launch, the top of the arc (where RocketEffects starts mortar.whistle) and the blast. The arc tops out ~22 blocks
  up, so the camera sits 16 back and tilts up to hold it (closer, the shell left the frame for 2.5 s and fell into
  view only 0.3 s before the blast) -> build/omni/mortar_silent.mp4 (10.0 s @24 fps, trim 0.1): launches 0.47 / 4.80
  s, tops 1.93 / 6.29 s, blasts 3.55 / 7.86 s. To cut: fire (2), fire_tail, whistle (the blast stays rocket.explode,
  the patch flamethrower). Omni's audio (user added fire crackle to the prompt) -> `sfx/mortar_generated.wav`:
  launches 0.49 / 4.85 s, blasts 3.595 / 7.835 s with a quiet crackle after, NO whistle (the falling shell is small).
  cut_sfx.py: fire_0/1 = launch 1 (0.487-1.85 s) and the same 0.94 lower (launch 2 sits on blast 1's crackle),
  levelled to rms -20 (first 0.3 s -14.1); fire_tail = launch 1 muffled. The patch keeps flamethrower.burning (an
  Omni crackle already; this take's is under the blast tails). Whistle clip: `-Pshowcase=video_mortar_fall`, camera
  low by the cubes looking up the shell's way down (eye 1.8 up: at 0.5 the player's feet sank into the floor and
  the view came out level) -> build/omni/mortar_fall_silent.mp4 (10.0 s @24 fps, trim 0.1): launches 0.55 / 4.83
  s, tops 2.03 / 6.30 s, landings 3.60 / 7.85 s (just under the frame). Not used: the user dropped the whistle (10-17)
  and the fall scene went with it. mortar.whistle REMOVED: BastionSounds.MORTAR_WHISTLE, the sounds.json entry, en/id
  subtitles, gen_sounds.py's mortar_whistle, and sounds/mortar/whistle.ogg (git-tracked: stage the deletion at commit,
  as flamethrower/ignite.ogg); RocketEffects no longer starts a Roar for shells (rockets and missiles keep theirs).
  68 events, no missing files, no orphans. 157/157.
  Early game (user 2026-10-27, "stop development, sfx via Omni, start with the early turrets"): VideoShowcase scenes
  `video_cobblestone`, `video_snowball`, `video_potato`, `video_arrow` (makeshift base, NoAI magma cubes, ammo handed
  over at EARLY_AMMO so shots stand apart; the shot is logged from ClientTurret.lastShotTick, ~0.05 s after the
  projectile shows) and `video_makeshift` (MAKESHIFT_STEPS: place, arm, place, destroy, destroy). Clips in build/omni
  (10.0 s @24 fps, trim 0.1), times from frames: Cobblestone shots 0.45 / 1.85 / 3.55 / 5.15 / 6.70 / 8.25; Snowball
  bursts of 4 at 0.35 / 1.95 / 3.60 / 8.55, a 12-shot burst 5.35-7.50; Potato 0.30 / 2.30 / 4.25 / 6.25 / 8.15; Arrow
  volleys 0.40 / 3.15 / 5.95 / 8.75 (they climb out of the top of the frame); Makeshift place 0.30 / 3.45, arm 1.90,
  destroy 5.08 / 7.50. Takes cut (10-27, tools/cut_sfx.py, sources sfx/<name>_generated.wav): cobblestone 2
  (then replaced: the user heard a gate being rammed; now sfx/cobblestone_fire.wav from an SFX generator + pitch 1.06),
  snowball 3, potato 2, arrow 2 (volleys 3 and 4 only: the user heard 1 and 2 as vanilla); new limit() bends the
  Snowball's and Arrow's few ms of clipping peaks. Preview build/sfx-sheets/early_preview.wav. Makeshift: Omni kept
  giving vanilla wood, so the user made place/destroyed in an SFX generator (prompts in SOUND_SHEET 75/76): cut from
  sfx/makeshift_base_{place,destroyed}.wav, preview build/sfx-sheets/makeshift_preview.wav. All 6 early events real now.
  Arrow Launcher arrows no longer silent (user 10-27, "untuk arrow vanilla saja"): setSilent(true) removed from
  TurretArrowEntity, so vanilla's hit/stick thunk and splash play; arrowsCannotBePickedUp asserts !isSilent(). 435/435.
  3x3 sounds (user 10-27, SFX generator while Omni was rate-limited): 17 events cut from sfx/javelin*/javeline*
  (sic, the user's names), brood_*, hive_* (tools/cut_sfx.py, take() = level by the first 0.3 s); previews
  build/sfx-sheets/{javelin,brood,hive}_preview.wav. New events: javelin.doors_open/doors_close (ClientTurret, as the
  doors start to swing from fully shut/open) and brood_spider.step (4 variants, playStepSound at 0.35); 92 events,
  newSoundsHaveFilesAndSubtitles checks them. Hive drones: shot_interval 5 -> 2 and damage 2 -> 3.5 (35 DPS each, user:
  "30-35"; the drone_shot take is a machine gun at 11.7/s, 20/2 = 10 is the nearest tick rate); HiveTests.STATS too.
  run/config/bastion-turrets.toml held damage 2 / shot_interval 5 / drone_ammo 120: set to 3.5 / 2 / 300 with the
  user's leave (10-27, "edit run/config"). drone_ammo 120 -> 300 (user 10-27: still 30 s of fire), in the run/config
  file too (120 there).
  Flaky: releasedControlLetsGo (OverwatchTests, asserts at tick 3) failed two runs in a row, passed the third; its
  code untouched. After the run/config edit: 435/435.
  Javelin roar (user 10-27, "saat menghilang di langit suaranya kaya cut"): JavelinEffects.Follow cut the climb's loop
  the tick the missile went HIDDEN; now it keeps rising at its last speed and fades (quadratic) over CLIMB_FADE 40 ticks,
  inside the 60-tick hang. Client only; preview build/sfx-sheets/javelin_preview.wav redone on the game's timings.
  `/bastiondev turrets [tier] [unlimitedHealth]` (user 20:21): true puts "Invulnerable" in the item's BlockEntityTag;
  TurretBaseBlockEntity saves/loads it and takeDamage refuses all damage (main code, so a /give with that NBT works in the
  release jar too; no UI); the four base loot tables copy it, so a base broken with a pickaxe stays unlimited. Tests
  invulnerableTurretTakesNoDamage, brokenInvulnerableBaseStaysInvulnerable; 437/437. Not in the build/upload/0.6.0 jars
  (649e2e5) yet.
  User 20:45, three things: (1) `/bastiondev spawn <mob> [health] [count]`: ResourceArgument over ENTITY_TYPE with
  SUMMONABLE_ENTITIES suggestions; non-mobs refused; finalizeSpawn (weapons, a mod's own start) then armour, baby,
  riders, effects, reinforcements and MAX_HEALTH modifiers stripped; the named shortcuts unchanged (no finalizeSpawn).
  (2) Hive drone shot down: tickDeath picks the nearest valid target in sight within shot_range and dives into it as
  KAMIKAZE (burst on a hit, a collision, the target gone or 60 ticks), else drops as before; HiveEffects draws the red
  trail for a dying diver. Test shotDownDroneDivesIntoItsTarget. (3) Spore Howitzer (2.2.0j, All Rights Reserved: read
  with javap, nothing copied): its FleshBomb calls Utilities.explodeCircle, which removeBlock()s everything under a
  hardness in a sphere (turrets 3.5/5 hardness, no HP check, contents gone); grief(AABB) destroyBlock()s what it walks
  through; damageStomp throws up blocks with air under them (FallingBlockEntity.fall + removeBlock); its nuke only
  evaporates water and sets fire/acid on top. @Pseudo mixins mixin/compat/SporeUtilitiesMixin and SporeHowitzerMixin
  (remap false, @At remap true: refmap has m_7471_, m_46953_, m_201971_) skip TurretBaseBlock.spared(pos): a turret
  block or the block a base part stands on (its FACING points away). Tests turretsAndWhatTheyStandOnAreSpared
  (TurretBaseTests) and sporeSparesTurrets (dev CompatModTests, reflection; real only with -PwithCompatMods). Final:
  440/440 compat and 440/440 normal. Flakes on the way, one old test a run, code untouched:
  spidersAreNotStarvedByUnreachableTargets, largeBaseIsOneBlock, knockbackDoesNotBendTheDyingLeap (compat),
  overrideReachesFurther (normal; passed on the rerun).
  Orphan hitboxes (user 22:33, screenshots: invisible "Turret Base 500/500" and "1250/1250" boxes on empty ground and
  in the air, mobs chasing them, /kill useless): not the unlimited HP. TurretHitboxEntity was placed once by bind() and
  never put back; vanilla explosions (Spore's Griefer, Volatile, bombs) push every entity not ignoreExplosion() and the
  box has no gravity and no physics, so it drifted off for good, and a rider/kidnapper could carry it; it only discards
  when its turret is gone, and its turret still stood. Now tick() stops riding, zeroes its motion and sets it back on
  its bind() spot (ignoreExplosion() would also cancel the blast's damage, so not that). Test hitboxStaysOnItsBase
  (pushed and made to ride a cow). /kill still cannot remove a hitbox (hurt ignores sourceless damage): unchanged.
  Condensed bastion-turrets.toml (user 2026-10-28 00:54, "go" 01:00; run/config rewrite OK'd): TurretStatsConfig.keys()
  lists only the common stats a weapon reads (reads(): damage/spread/ammo_per_shot/sweep_tolerance only > 0 in its JSON,
  the 4 heat keys only with heat_per_shot > 0, aim keys only with turn_speed > 0, pitch also not for a fixed barrel),
  one comment line "<what it does> Default X, allowed min ~ max", turret-name prefixes ("Hive Carrier: ") dropped from
  PARAMS, WORDING map for stats that mean something else on one turret (Hive damage = per drone bullet, fire_interval =
  waves, range, unit_cap = drones; Brood damage = bite, fire_interval; Javelin damage = centre blast). NO_AMMO_ITEMS gone
  (no ammo_per_shot key at 0). 2,117 → 804 lines, 512 → 364 keys; Forge rewrote run/config on the first GameTest run with
  every value kept (compared before/after: 0 changed). The user's Hive "damage is useless" guess was wrong: it is the drones'
  bullet damage. Tests configListsOnlyTheStatsATurretReads, configCommentsSpeakOfTheirOwnTurret (+4 updated); 443 GameTests.
  Reloads (user 10-14, plain SFX generator prompts): both takes came out looped (sound wraps round the file end).
  missile.reload = slide + clunk 0.50-0.72 s minus the hiss after it (user: "delete the artifact"); new event
  `rocket.reload` (BastionSounds, sounds.json, en/id subtitles): `WeaponAnimatable.tickTubes` now returns true when a
  rocket starts sliding into an empty tube; ClientTurret plays it then (Rocket Launcher only: a fresh mount of any
  weapon empties the tubes too), vol 0.5, pitch +-10%. Client-only, no GameTest. 69 events, 155/155.
  Missile flight sound (user 10-14 "travel belum beres suara udah hilang"): RocketEffects gave missiles no roar on
  purpose (12 at once); now they roar at 0.6 (rockets 0.9), at most MAX_MISSILE_ROARS 3 at a time (a waiting one
  starts mid-flight); `rocket.fly` attenuation 32 -> 64 (missiles fly 48). Client-only.
  Rocket Launcher Salvo (user 10-14; answers: same DPS, all 4 at one target): `rocket_launcher.json` `salvo_interval`
  2 (that key is what shows the GUI fire-mode button). RocketLauncherWeapon keeps `WeaponState.spentTubes` (spent,
  not loaded, so fresh/loaded launchers start full; not saved), reloads the lowest spent tube every fire interval, or
  8 ticks after the shot for a lone tube in single mode (so the clank never lands on the next launch); RackSync carries
  the spent mask, `WeaponAnimatable.tickTubes(hasAmmo, spent)` slides a rocket in only once the server reloaded it.
  Single mode unchanged (shots every 35-36 ticks, measured). Tests `rocketSalvoFiresFourThenReloadsAll` (RED: shots
  every 36 ticks) and `rocketSingleFiresEveryIntervalAndReloadsAtOnce` (RED: no tube ever spent). 157/157. Version:
  next release 0.2.0 (see top).
  Salvo rework (user 10-14 22:04: clank before the rocket shows; salvo fired before the 4th rocket appeared; wants the
  four "literally together, side by side"): salvo fires all four tubes in ONE onFire, each from its own tube mouth
  (`TUBE_MOUTHS` = geo muzzle_0..3, (+-2.15, +-2.15, -10.8) px, via new `WeaponType.modelPoint`, which
  MissileLauncherWeapon.mouth now uses too); the base pays one ammo, the other three `takeOneAmmo` each. A reloaded
  rocket seats after `SLIDE_TICKS` 14 (client RELOAD_TICKS uses the same constant); `seatTimer` = slide + 6 hold, and
  salvo ready() waits for it; the first reload after a salvo comes `interval - 20` ticks in, so the cycle stays 4
  intervals (144). `salvo_interval` is 0 (only its presence shows the GUI button). Client: the clank plays when a
  rocket seats (the take's hit is at its start); several fire events from one turret in one tick (a rocket salvo, a
  missile volley) kick and sound once, each still flashes at its tube. Test renamed
  `rocketSalvoFiresFourTogetherThenReloadsAll` (RED: [16, 17, 19, 21]; checks same tick, rockets >0.2 apart, gap
  4 intervals, and >SLIDE_TICKS after the last reload; negative control with the old timing fails "left 1 ticks
  after"). 157/157.
  Flight loop repeated audibly (user 10-14 22:23): rocket.fly rebuilt as 8 s of random 0.25 s grains from the steady
  flight of all three Omni shots (`texture()` in cut_sfx.py: sine window, half overlap = constant power), looped;
  envelope self-similarity max 0.12 (the 1.34 s loop: ~1 at its period). Roar pitch now random 0.95-1.05 per
  instance (a 4-rocket salvo's roars, started in the same tick, no longer play identical samples). 157/157.
- **Early-game turrets: DESIGN ONLY (user 10-14 23:13, "untuk nanti banget"), spec in PLAN.md section 8 "Turret early
  game".** Makeshift Turret Base (locked: only the 4 early modules, no tier/modules/FE/Connector, HP 50) + Cobblestone
  Turret, Snowball Repeater, Potato Shotgun, Arrow Launcher (vanilla arrows incl. tipped/spectral with effects, 6 per
  volley, mortar-like arc). Crafting table, all need iron. Exceptions to NO-VANILLA recorded there. Version not decided
  (recommended 0.3.0). Next step when the user wants it: writing-plans from that section; no code yet.
  `tools/cut_sfx.py --sheet <file> <s>...` draws waveform + log spectrogram with cut marks into build/sfx-sheets/ (user
  10-11, idea from github.com/Bodila51/opus-sound-layer; plasma check: the take opens with UI-like beeps, shots every 250 ms
  from 1.85 s; cut starts 9-13 ms before the high-band onsets 3.095/3.331/3.585).
  Open: which events to drop (user: "several sound is unnecessary"), the licence of the generated .wav files, whether
  `sfx/` sources get committed.
- **User 22:31, built 22:40:** (1) projectile hit sounds removed for now (`impact.kinetic`, `plasma.hit_small`, `ion.hit`:
  playback, events, files, gen_sounds entries; 69 events). (2) `/bastiondev turrets [t1|t2|t3]`: one armed base per weapon
  module with Creative Ammo (dev test `devCommandGivesArmedTurrets`). (3) Zombie groan spam: every turret hit clears the
  damage cooldown, so each bullet played the hurt sound; `damage/TurretHurtSounds` (via `Hitscan.damage`, now also used by
  rockets, blasts and burn) lets a mob's hurt sound through once per `turretHurtSoundInterval` (10 t) at
  `turretHurtSoundVolume` (0.5), death sounds untouched (test `turretHitsGroanOncePerInterval`, RED "groaned 5 times").
  `feedHubDropsOwnShare` now clears loose items right before its break (placing its hubs over a hub left at that spot
  spilled 10 rounds after the clear at the start; the new tests had moved it there). 155/155.
- Test jar for another PC (user 19:42): `./gradlew build --offline -PwithDevCommands` -> `build/libs/bastion-1.20.1-<v>-dev.jar`
  = the mod + `/bastiondev` (DevCommands; `automation` only when Create is loaded; max_health cap raised via
  `ObfuscationReflectionHelper` SRG `f_22308_`). Never upload the `-dev` jar; the store jar is the plain `./gradlew build`.
- Tests: **155/155** GameTests (152 + the hang test + hurt-sound test + dev turrets-command test)
  Flaky, to investigate: `ControlHubTests.powerPortTakesFeOnlyWhenFormed` failed once ("did not form" at tick 5) in ~12
  runs on 10-10 (22:24), passed on the rerun; not touched by that change (sounds). Suspect: leftovers in the reused arena. (`./gradlew runGameTestServer --offline`; with `-PwithCompatMods` also 152). 128 at `4abf5ab`.
  The flaky one was `feedHubIdleIsCheap` (wall-clock limit), now a same-thread ratio test (NOW 0).
- Open user decisions: upgrade modules still drop from destroyed turrets (user 14:45 "biarkan dulu"); the "no new turrets
  until the placeholder sounds are replaced" rule (23:37) was lifted by the user 10-09 23:40 (the user is making SFX from
  `docs/SOUND_SHEET.md`; `tools/gen_sounds.py` only writes missing files now); addon "turret pack" support is backlog for
  ~1.0.0 (PLAN 7.6 end). Plasma effects are green `#3DFF6E` (user 01:08), the Ion is blue `#8099FF`.
- The user played the new turrets with TaCZ + Spore (10-10 01:47, 06:23): no errors. The latest Cannon changes (BFG
  blast 06:15, tank model 06:28, one muzzle 06:35, taller 06:38) were checked in the showcase scenes, not yet in the user's game.
- Deferred minors (offer when relevant): NOW item 3 below (fire-rate display cap, Mortar range vs Range Mk2/3, tooltip x.5%
  rounding, unused `MODIFIER_TIERS`, long Range recipe tab), the placement hologram item (clicked cell not red for an
  entity, hologram where a click opens a GUI / adventure / F1, scene shots) and from the Ion/Plasma review: ion beams can
  be lost when the bolt lands right at max range with lag; an evicted tracer (512 cap) skips its own impact effect;
  datapack edge values not clamped (`field_ticks` >127); no Cannon `charge` clip (glow + orb do the job).
- Scenes run in the scratch world `-PshowcaseWorld=showcase_fx` (a copy of the user's `showcase`); never the default.

**NOW (read first, newest first):**
0. **Turret Control Hub: built 10-10 (user request 11:25, design "oke" 11:43, spec "oke" 11:51, plan "native" 12:44),
   revised the same day into a 3x3x3 cube + Hub Connector (user 15:01, design 15:10, spec 15:19, built 15:40-16:30,
   native execution); uncommitted, not yet tested by the user in game.** A hand-built 3x3x3 multiblock (like the
   Tinkers' smeltery) to reach every turret of the base from one place. User answers 11:30/11:39/15:01-15:10: T3 reach
   **7x7 chunks** (satellite in the middle), turrets shown = **the ones holding a Hub Connector linked to this hub** that
   the player may open (`canConfigure`), **FE via a Hub Power Port**, batch = **whole Targeting tab + on/off**, the
   Satellite Uplink **stands on the cube's top middle block** (1x1x2 mast + spinning dish, bigger per tier; 5 tall in all).
   - Package `dev.bastion.hub`: `ControlHubStructure` (one layout check: server forms, client draws the blueprint).
     `slots(iface, facing)` = the 26 cube blocks besides the Interface in problem order: bottom layer, middle, top; in each
     layer the front row first, left to right seen from in front (index 0 bottom-front-left, 10 middle-front-right, 12 the
     hidden core, 21 top middle, 25 top-back-right). `center` = one block behind the Interface (the core; reach is counted
     from its chunk), `satellite(center)` = `center.above(2)`. Formed casings/ports carry `x`/`y`/`z` = alone/low/middle/
     high (`FeedHubBlock.Part`, so the Feed Hub edge models outline the cube); `partCenter` reads them back, which is how a
     hub tells its parts from another hub's (one block belongs to one hub). `notifyAround` schedules every Interface 2 out
     sideways, 1 up and 2 down (an Interface sits 1 above a bottom part, 1 below a top part, 2 below the satellite).
     `HubInterfaceBlock`/`BlockEntity` (status UNFORMED/ONLINE/OFFLINE in block state, re-check 1 tick after a part changes
     + every 20 ticks, FE 200,000, upkeep [20, 60, 150] FE/t, OFFLINE without it, back ONLINE only after
     `controlHubRestartTicks` (100) ticks of upkeep, confirmed 15:10), `HubCasingBlock` (x/y/z), `HubPowerPortBlock`/
     `BlockEntity` (receive-only FE, 2,000/t per port, nothing when not formed), `SatelliteUplinkBlock`/`BlockEntity`/`Item`
     (1x1x2, GeckoLib clips folded / deploy / spin / offline), `HubEdit` (one batch change: validate, apply), `FilterMix`.
     Config: `controlHubEnergyCapacity`, `controlHubPortMaxInput`, `controlHubUpkeep`, `controlHubRange` [1, 3, 7],
     `controlHubRestartTicks`.
   - **Hub Connector** (`HubConnectorItem`, stacks to 16, main tab): NBT `HubLink` {`Pos` long, `Dimension` string};
     `onItemUseFirst` on a Hub Interface (formed or not) links the whole stack in hand and never opens the hub screen;
     shift + use in the air clears it (only in the air: vanilla also calls `use` after a sneaking click on a block, so `use`
     passes while `getPlayerPOVHitResult` hits a block in reach); tooltip = the hub's coordinates or "not linked"; item property `bastion:linked` lights
     the lamp (`models/item/hub_connector.json` override). `link/isLinked/linkedTo` (position + dimension).
   - Turrets: `TurretInventory.CONNECTOR` (index 14, `SIZE` 15), always open on every tier and base, only a
     `HubConnectorItem`; automation never sees it (`AmmoOnlyItemHandler` exposes ammo slots only); a destroyed turret drops
     it with its modules, a mined one keeps it; `setSize` never shrinks below 15, so 14-slot saves (and mined turret items)
     load with an empty Connector slot. GUI: `TurretMenu.CONNECTOR_X/Y` (128, 55) between the ammo grid and the modules,
     faint plug sprite at (216, 66) of `gui/turret.png` while empty, hover tooltip. `HubInterfaceBlockEntity.connected
     (turret)` gates `visibleTurrets` (roster) and `reachable` (remote turret GUIs through `TurretMenu.stillValid`,
     `HubAction` OPEN, batch edits): taking the connector out closes a GUI opened through the hub.
   - Screen: `ControlHubMenu` (slot-less; `HubRoster` S->C every 10 ticks: header + up to 256 turrets nearest first, each
     turret's filter only when it changed, max 32 filters per packet) and `ControlHubScreen` (user 16:56: the panel fills
     most of the screen, `layout()` sizes map / side column / list rows / batch lists from it, min 256x200, max 640x400,
     drawn by code (`panel()`), one text size per group via `scaleFor`; map + / - buttons, left-drag pans (a click opens on
     release), one zoom level per wheel notch or trackpad swipe (scroll events < 200 ms apart), list rows from a trackpad's
     fractional deltas; tabs Map / List / Batch
     settings; `HubMap` terrain texture from client chunks, redrawn every 100 ticks; `HubSelection` keeps selection, tab,
     zoom and view while the player visits a turret GUI and comes back; with no connected turret the Map shows "No
     connected turrets: link a Hub Connector to this hub, then put it in a turret" wrapped over the map, the List the same
     line through `fit()`). `HubAction` C->S: OPEN / BACK / EDIT, re-checked per turret (`reachable`: online, player within
     8 blocks of the Interface, in reach, loaded, connected, `canConfigure`). Remote turret GUIs reuse `TurretMenu` with a
     hub link (open data); "◀ Map" in `TurretScreen`. `TurretConfigUpdate.apply` needs the sender's open, valid
     `TurretMenu` for that turret. Protocol 9 -> **10**. `MobList` (client) is the mob search shared by the turret
     Targeting tab and the batch tab.
   - Client: `HubBlueprint` (right-click an unfinished Interface: 10 s blueprint, cyan boxes + turning item where a part
     is missing, red where wrong / another hub's, amber on every casing without a Power Port; a cube-tall scan sheet when
     it forms), `ControlHubEffects` (scan + dish flash at `center` + 3.8 on forming, dish hum loop while online),
     `SatelliteUplinkRenderer` (glow cyan / red / dim). Assets: `tools/gen_control_hub_models.py` (casing/port/interface
     models + blockstates; formed parts get the Feed Hub frame + glow line on every face at a cube end, x/y/z; the
     Interface, mid-face, has none), `tools/blockout/design_control_hub.py` (3 satellite geos + clips), textures in
     `gen_textures.py` (incl. `gui/control_hub.png`, `hub_interface_front.png`, `item/hub_connector(_linked).png`, the
     connector sprite in `gui/turret.png`), recipes in the Module Workstation's own tab (8 Hub Casings; 4 Hub Connectors
     = 2 copper, 1 redstone, 1 ender pearl, 60 t, 1,000 FE; 127 workstation recipes), 4 placeholder sounds
     (`control_hub.online/offline/dish_loop/ui_select`, SOUND_SHEET 67-70).
   - Changed while building (rulings in the ledgers): first version: the Interface model is one full cube with a front
     texture cut open over a 3 px recess (partial lip faces z-fought with the edge glow lines); the map hint is small print
     (0.75); the map texture is created right before it is drawn; `fit_item_display.py` starts a missing GeckoLib item
     model itself. Revision: the old tooltips that still said "3x3" (Interface, Casing, Power Port, Satellite Uplink,
     "needs a Satellite Uplink") now describe the cube; two plan test setups fixed (a cube with no port has 26 casings;
     the cube's bottom layer replaces the GameTest floor at y 1).
   - Scene `-Pshowcase=hub` (`ControlHubShowcase`, scratch world `showcase_fx`): T1/T2/T3 cubes standing on the floor
     (Interfaces one block up, `FIELD` = floor anchor of the turrets), an unfinished cube (no satellite, the middle layer's
     front-right casing missing) with its blueprint, day/night, Map / List / zoom / turret GUI (Connector slot filled) /
     back / Batch / OFFLINE screens; every turret but the Ion Rifle holds a connector linked to the T3 hub (header "5
     turrets"). All checked 16:16.
   - Flaky test found and fixed first: `feedHubIdleIsCheap` (TurretFeedHubTests) timed 200 idle ticks against a fixed 40 ms
     and failed in 3 of 9 runs (56-76 ms); a probe showed CPU time = wall time and no GC: the server thread just ran slower
     (M4: 4 fast + 6 slow cores). Now it times 243 stacks against 1 stack on the same thread (best of 5) and needs < x20:
     x2-4 normally, x122 with the per-tick memory disabled (checked RED, code restored).
   - Tests: `gametest/ControlHubTests` (24): cube layout (26 slots, x/y/z of every part, slots 0/10/12/21/25 pinned), first
     problem (incl. stone in the bottom and top layers, bottom named first), other hub's parts
     (shared wall), break/unform (bottom, top, satellite), broken Interface, chunk border, satellite halves, upkeep per
     tier, OFFLINE/ONLINE, port intake, recipes (incl. the connector), reach square, connector link (+ other dimension,
     shift-clear in the air only), Connector slot (only connectors, no automation), old 14-slot save, connector drops, who is listed +
     filter send-once, only connected turrets listed / opened / batch-edited, remote GUI validity (+ connector taken out),
     config needs a valid GUI, batch edit, bad input + 256 cap, FilterMix, underfed hub. Negative controls this session:
     the old `notifyAround` reach fails the break test; a `linkedTo` without the dimension fails the connector test; a
     reversed layer order fails both order tests.
   - First version's final review (fresh reviewer, opus): no Critical, 2 Important, both fixed test-first (the underfed
     hub flipping ONLINE/OFFLINE every tick -> `controlHubRestartTicks`; the dish hum silent after a rejoin / F3+T).
   - Deferred minors from the first review (offer when relevant): `HubSelection.returning` can stay set when "◀ Map" does
     not reopen the hub; the roster's filter change check uses `CompoundTag.hashCode` (two category flips in one 10-tick
     window can cancel); `TurretMenu.stillValid`/`ControlHubMenu.reopen` call `getBlockEntity(hub)` before `isLoaded`
     (a cross-dimension /tp with a hub-opened turret GUI loads one chunk); test gaps (close-range `TurretConfigUpdate.apply`,
     `visibleTurrets` vs `covers` are two "in reach" codes); `controlHubRange` has no upper bound. Also a dev-only one:
     scenes set the hotbar slot on the server only (`selected = n`, no packet), so a scene after one that saved another
     slot shows an empty main hand (the placement scene's first run today).
   - Revision's final review (fresh reviewer, opus, 16:25-16:42): no Critical; 2 Important fixed test-first (see State at
     a glance); 14 "declined to judge" lines ruled in the ledger (e.g. pistons can push formed casings with their glow
     lines, first-version behaviour; the core may hold the only Power Port, as the spec says).
   - Deferred minor from the revision's review (offer when relevant): the link test covers only an unformed hub through
     `onItemUseFirst` (a click through `gameMode.useItemOn` on a formed hub would pin "links, never opens the screen").
     (The other one, the List tab's shrunk empty message, went with the bigger screen: centred messages now wrap.)
1. **Ion Rifle, Plasma Repeater, Plasma Cannon built (user 10-09 23:40 "gas implement", Native execution), committed 10-10 06:41 (`4abf5ab`),
   not yet tested by the user in game.** Spec PLAN §8, plan `docs/superpowers/plans/2026-10-10-ion-plasma-turrets.md`.
   Shared: `weapon/Splash` (who a burst reaches: box distance, no line of sight), `Bullets.filtered` (filter without
   range), `Bullets.create/launch` (bullets from anywhere; launched during the level's bullet step they join after it),
   damage type `turret_plasma`. Ion: `IonRifleWeapon` (bolt -> `IonField` packet with the zapped ids, capped at 64 beams;
   client `IonEffects`: streak + core flash/ring + `BeamRenderer` beams, chained to the bolt's tracer landing). Repeater:
   `PlasmaRepeaterWeapon` (splash via Splash, MG heat; client: teal heat glow, `plasma.vent` sound). Cannon:
   `PlasmaCannonWeapon` (orb -> **BFG-style blast** since 10-10 06:15, see below; charge orb via LaserChargeRenderer x1.6). Client `TracerRenderer`: orb tracers, trail in blocks, early landings,
   `onLanding(id, task)`; arrivals now run after its tick loop (the Cannon crashed the client with a CME until then).
   Protocol 9. Plasma Cell + Empty Plasma Cell (Ammo Workstation / Charging Station), 9 placeholder SFX (gen_sounds.py
   now only writes missing files, `--force` rewrites all), models/clips/textures/parts/recipes, lang en/id. 19 new
   GameTests (132). Scenes `-Pshowcase=ion` / `plasma` (EnergyShowcase, clears the stage first) checked day + night:
   ion streak, core ring, star beams; repeater balls, splashes; cannon charge orb, big ball, blast.
   Final review (fresh reviewer) fixes, each RED -> GREEN: a Cannon swapped mid-flight crashed the server (canTarget read
   the new weapon's missing min_range; shared `WeaponType.outsideMinRange` with default 0 now in Rocket/Missile/Railgun/
   Mortar/Cannon); the ring flew at head height over short mobs (now feet + 0.5); fragments skipped a mob pressed against
   the struck one (start where each ray leaves the box; `Hitscan.trace` counts a ray starting inside a box as a hit, all
   weapons). Deferred minors: TracerRenderer late landing / eviction / EARLY cap, datapack edge values (field_ticks >127,
   fragments >32 or <0), no Cannon charge clip (code-driven glow instead).
   User 01:08: plasma green `#3DFF6E` (was teal `#3DFFB5`, read cyan).
   **User 06:01-06:06: Cannon ring -> explosion** (the fragments mostly missed: they flew ahead past the front mob), after Vic's
   Point Blank BFG 9000 (frames studied from the user's Short): blast radius 4, 14 at the centre -> 7 at the edge, struck
   target 18 + blast, no LOS/knockback/block damage; charge and shot unchanged. Removed: fragments, `PlasmaBurst`, the
   `plasma.fragment` sound, TracerRenderer EARLY landings (M3 gone). Visual `VfxPresets.PLASMA_BURST`: white flash, green
   shockwave, FIREBALL cloud thrown to the edge + glowing lime blobs, sparks, dark specks, light/shake/flash, big scorch (on
   the ground below when it hit a mob). `VfxParticle.fireRamp`: a cool colour darkens in its own hue (no red/soot); fire
   colours unchanged. Tests: `cannonBlastHitsEveryoneAround`, `cannonBlastOnAWall` replace the 6 ring tests (128 total).
   **User 06:28: Cannon model redesigned** after Kromlech "Battle Tank Turret: Plasma Cannon": armoured tank hull (yaw only:
   stepped glacis, riveted skirts, bustle + vents, dome hatch, glowing coil tubes on the rear deck) and a thick coil barrel
   that pitches on a front mantlet (model pitch pivot at z -10, the server still aims from the axis: pivot_height 0.71875 since
   user 06:38 "pipih" -> taller hull on a raised turret ring, muzzle_length 2.14375; one round muzzle since 06:35). Gunmetal + cyan kept (palette rule); `glow_coils` turn green while charging. Parts re-mapped.
   User 01:00 "tembakan diperbesar, terutama ion": ion = `TracerRenderer.spawnBolt` (thick streak 0.4 + glowing head +
   deep alpha-blended halo so it reads by day; Gun tracer is 0.075), beams 0.42; plasma balls 0.28 / orb 0.6 / fragments 0.22.
   Also fixed on the way: flaky `repulsionHeavyMobsGoLess` / `repulsionTravelsAsSet` (pushed at tick 5 while the mobs
   were still landing; now tick 15); `moduleListsTurretsItWorksOn` no longer hardcodes 13 weapons.
   **Sound sheet (user 18:18), uncommitted:** `docs/SOUND_SHEET.md`: all 58 events + the 9 planned ones, each with
   search keywords + an AI prompt, durations/variants/reach read from sounds.json and the files; 8 P1 to replace first;
   4 events are registered but never played (debug.ping, turret.servo, machine_gun.spin_up/down). Replaced files must
   not be overwritten: `tools/gen_sounds.py` rewrites every sound file.
2. **Repulsor Dome reach 7 → 9 (user 14:45, push unchanged at 6), committed 10-08 16:00:** `repulsor_dome.json` range 9; test
   `domeReachesNineBlocks` (husk 8.5 out, RED at 7 → GREEN); dome sphere/dust ring follow the range (scene repulsor
   checked). 113/113. User 14:45: destroyed turrets keep dropping their upgrade modules for now ("biarkan dulu").
3. **Module tiers Mk1/Mk2/Mk3 (user 13:35, design + 4 answers 13:39, plan "oke, langsung" 13:43), committed 10-08 16:00.** Spec PLAN
   §4.6 "Tier modul", plan `docs/superpowers/plans/2026-10-08-module-tiers.md`. `ModifierItem(props, mk)` + `mk()` +
   `family()` (Mk1 id); `BastionItems.modifier()` registers `<id>_mk2/_mk3` right after each Mk1 (`MODIFIER_TIERS`);
   `TurretInventory.hasModifierElsewhere` compares families. Data + item models from `tools/gen_modifier_tiers.py`
   (x1.5/x2, pierce x mk, weapons copied); upgrade recipes in `gen_recipes.py` (Mk2: +2 diamond +4 redstone 100 t 4k FE;
   Mk3: +netherite scrap +2 diamond +amethyst shard 140 t 8k FE, Range or Choke tab); chips: frame graphite/cyan/gold +
   1-3 pips (`modifier_chip(name, mk)`); lang "<name> Mk2/Mk3" + `tooltip.bastion.modifier.mk`. Tests
   `TurretModifierTierTests` (one per kind, scaling of every field, upgrade at the Module Workstation, upgrade by
   hopper), **113/113**. Final review fixed: hopper-fed upgrades jammed the Module Workstation (modules stack to one and
   filled all 6 inputs) → `WorkstationBlockEntity.acceptsInto`: automation opens an empty input only while the inputs
   hold less of that ingredient than one craft takes. Deferred minors: fire rate shown above the real 1 shot/tick cap
   (MG + Overclock Mk3 + Rapid Cycler Mk3: Info 26/s, real 20/s; clamp in StatSheet); Mortar range with Range Mk2/Mk3
   exceeds a shell's ~45-block reach; tooltip rounds x.5% (Overclock Mk2 shows -22%); `BastionItems.MODIFIER_TIERS`
   unused; Range tab now lists 24 recipes in a 4-row list.
   Found on the way: GameTest arenas keep loose items an earlier batch left (a turret broken when the next arena was
   placed spilled 10 rounds); the two drop-counting tests now discard items present at their start. Scene
   `-Pshowcase=modules` (hotbar: all models load).
4. **Railgun trail overshoot (user 12:51, there since the Railgun was built), committed 10-08 13:32 (not pushed):** the shot event carries the
   path's far end (range, MISS); the trail head runs `speed x (age+1)` = 40 blocks on frame one and was only trimmed by
   `trail.land()` when the tracer *arrived*, so for a tick it drew past the target. `TracerRenderer.Landing` got a default
   `known(end)`, called from `TracerRenderer.land` the moment the server's `BulletImpact` arrives; RailgunEffects trims
   the trail there. Shown with a temporary side-view, wall-less railgun scene: frame 82 trail to the screen edge before,
   ends at the husk after (scene restored). 109/109.
5. **Mod compat (user 11:10), committed 10-08 13:32 (not pushed):** `-PwithCompatMods` (build.gradle `compatMods`: Fungal Infection: Spore
   2.2.0j `PbOZOahW`, TaCZ 1.1.8-hotfix2 `AzCBJlex`, runClient + GameTests). Dev `CompatModTests` (pass at once without
   the mods): Spore Infected is shot and attacks an unarmed turret (worked as is: `Infected extends Monster`, Calamity/
   Organoid implement Enemy, so TargetFilter HOSTILE + TurretAggro apply); TaCZ picks bullet hits with
   `EntityUtil.findEntityOnPath` = box swept by motion + `isPickable && !isSpectator` → turret hitbox was never hit. Fix
   (user picked "server-side"): `TurretHitboxEntity.isPickable()` = `!level().isClientSide` (client crosshair still goes
   to the block). RED with the old value, GREEN; 108/108 with and without the compat mods. Owner protection unchanged
   (user: own turrets only fall to hostile mobs); for testing `/bastiondev owndamage true|false` sets trustedCanDamage.
   Not checked by hand: a real TaCZ gun shot (needs the user's gun pack). User 12:19: `/bastiondev busser` added (dev test
   `devCommandSpawnsBussers`, RED→GREEN, 109/109 with and without compat mods) to test turrets vs flyers and stingers.
   Watch: Mortar `grounded()` knows vanilla flyers only; Spore's Busser is a Monster (marker FlyingInfected).
6. **Railgun fix (user 10:31, screenshot: raised Railgun ignoring a zombie crowd ~7 blocks out), committed 10-08 10:53 (0.1.2 work, not pushed).**
   Two root causes, each pinned by a test that failed first: (1) `railgun.json` `min_pitch` -10 → **-30** (from a base
   one block up the head of a ground mob 6.5 out is 12° down: `TargetSelector.firstVisible` rejected it → IDLE;
   `railgunShootsDownFromARaisedBase`); (2) `Bullets.step` dropped a whole step when its far end was unloaded or out of
   the world, so a 40 b/t slug aimed down near y -64 (superflat) vanished even with a target 2 blocks ahead; now the
   step is halved until its end is loaded (`fastBulletIntoTheVoidStillHits`, all bullet weapons). **105/105** twice.
   Not checked on screen: the barrel at -30° (computed: clears the base edge by ~0.5 block).
7. **Placement hologram (user 00:44, design B 00:46, plan approved "native" 00:53), committed 10-08 10:53 (0.1.2 work, not pushed).** Spec PLAN
   "Hologram penempatan multiblock", plan `docs/superpowers/plans/2026-10-08-placement-hologram.md`, ledger in
   `.superpowers/sdd/2026-10-08-placement-hologram/`. `turret/Multiblock` + `Footprint(blocks, blocked, front)`:
   LargeTurretBaseBlock/WorkstationBlock `footprint(BlockPlaceContext)` feeds both `getStateForPlacement` and the
   preview (1x1 stations: null). Client `PlacementPreview` (RenderLevelStageEvent **AFTER_PARTICLES**; AFTER_TRANSLUCENT_BLOCKS
   drew nothing) builds the click's context from `mc.hitResult` (main hand's block wins), draws boxes
   (`BastionRenderTypes.ghostBox()` fill 15% + vanilla line box 60%) and `GhostRenderer` (GeoObjectRenderer,
   `PlacementGhost.of(blockIdPath, tier)`, `GhostModel` resets shared bones to rest + `showTier`, translucentEmissive,
   40% alpha, cyan / red 0xFF3A30). Tests `TurretPlacementTests` (large base + assembler with a blocker + `stationRefusesToBuildInsideAMob`), **103/103**.
   Final review (fresh reviewer): fixed workstations building around mobs in their other cells (pre-existing; now
   `isUnobstructed` like the large base). Deferred minors: clicked cell not red for an entity; hologram shows where the
   click would open a GUI / adventure mode / F1; scene lacks red-assembler and large-base night shots.
   Scene `-Pshowcase=placement` (PlacementShowcase): checked free/blocked/west-facing ghost vs placed/main hand wins/night.
8. **Dev command (user 00:28):** `/bastiondev` also spawns `skeleton` (bow, drop chance 0) and `ravager`, count up to
   200 (sunflower spiral, one body width apart), HP up to 5,000 (vanilla max_health cap 1,024 raised in DevCommands'
   static init, src/dev only). Dev GameTest `DevCommandTests.devCommandSpawnsTankyMobs` runs the real command (failed
   before, passes). **100/100.**
9. **Health lights, creative T2/T3 bases, module Shift tooltip (user 23:55; tooltip = "turrets it affects"),
   committed 10-08 10:53 (0.1.2 work, not pushed).** `EmissiveLayer.healthGlow(health)`: cyan, yellow < `DAMAGED_FRACTION` 0.5, red blinking
   (10-tick cycle bright/dim) < `CRITICAL_FRACTION` 0.25, used by the **base glow only** (user 00:15: weapon stays cyan,
   the earlier weapon tint was removed). User 00:15 also: bigger base glow (design_base: slits 2 x 3.4 px, seam
   10.9-11.6 depth 0.4; design_large_base: slits 12 x 2, seam 11.2-12 depth 0.35) and a fix for cyan showing through
   yellow/red: base glow bones use gen_textures material `status` (neutral STATUS_BASE albedo, glows like `emitter`)
   instead of cyan `emitter`. Large Base idle clip no longer spins `energy_ring` (straight bars on a square cut through
   the body while turning). Sparks 1/40 per tick below half, 1/8 below a quarter.
   Creative: `BastionItems.tab` adds `TurretBaseItem.withTier(item, T2/T3)` after each base. Modules: `ModifierEffect.affects`
   (fits + per stat: damage>0, heat_per_shot>0, turn speed>0, lead_accuracy param, bullet_speed/slug_speed for pierce,
   ammo_per_shot>0, spread>0; range/fire rate/max HP/reload = all), `ModifierItem.worksOn()`, Shift via DistExecutor +
   Screen::hasShiftDown; > half the turrets → "every turret except". Tests `moduleListsTurretsItWorksOn` + creative T2/T3
   asserts; **99/99**. New dev scene `-Pshowcase=health` (HealthShowcase: T1 Gun bases + T3 Large Tesla bases at
   100/40/15% HP, day/night/large shots): colours pure, weapon cyan, no diagonal bars.
10. **Destruction rule (user 23:42, answers: modifiers drop / ammo lost, damaged base keeps its tier), committed 10-08 10:53 (0.1.2 work, not pushed):**
   `TurretBaseBlockEntity.destroy` drops only the modifier slots, clears weapon + ammo, drops DAMAGED(_LARGE)_TURRET_BASE
   with `BlockEntityTag.Tier` when T2/T3. `WorkstationBlockEntity.result()` puts the first consumed ingredient's tier on
   the result (so the Part Assembler repair recipes give T2/T3 back); `outputFits` checks that real result. Damaged items
   show "Tier N" (`BastionItems.damaged`). Tests: `destroyedLosesWeaponAndAmmo`, `destroyedT3KeepsTierOnDamagedBase`
   (replace the old T1/T3 drop tests), `assemblerRestoresDamagedTier`; failed before, pass after. **98/98.**
   Also the **Feed Hub fix**: a refused real insert goes back into its slot (`feedAmmo`, was voided). Store text
   (DESCRIPTION.md/.html) already describes the new rule: it ships with 0.1.2 (DESCRIPTION_UPDATE_0.1.1.md untouched).
11. **Balance (user 23:01), committed 10-08 10:53 (0.1.2 work, not pushed):** Mortar `damage` 6 → 20; `burn_damage` 1.5 → 3 per second in
   both `mortar.json` and `flamethrower.json` (the only two users of TurretBurn). 97/97 GameTests (the mortar test still
   sees the husk burning after the blast).
12. **Lighter camera shake (user 22:53 "terlalu geter kalau banyak turret dan gw deket"), committed 10-08 10:53 (0.1.2 work, not pushed):**
   `CameraShake.add` takes the max instead of adding (sources no longer stack; PLAN 5.6). Presets: ROCKET_LAUNCH
   0.3/10 → 0.15/8, ROCKET_EXPLOSION 0.75/18 → 0.5/14 (Missile explosion untouched, 0.35/12), DOME_BURST 0.9 → 0.5
   (radius 10). Shake = trauma²: rocket blast at 3 blocks 0.39 → 0.15, dome at 2 blocks 0.52 → 0.16, and 4 turrets
   together no longer hit the cap. 97/97 GameTests; shake can't be seen in a screenshot: the user checks it in game.
13. **UV fix in 3 older models (user 22:41 "boleh perbaiki dulu semua"), committed 10-08 10:53 (0.1.2 work, not pushed):** boxes of different
   sizes shared one kit tag, so they shared one UV region (paint_model keeps the first face's paint: a bigger face
   repainted it, a smaller one lost its dark bevel row). New tags: Machine Gun `bladev` (fan), `gring2` (barrel ring),
   Flamethrower `pipe2` (feed), Part Workstation `drawer2` (bottom drawer), `wrench2`. **Guard:** `Kit.region()` now
   asserts a reused tag has the same face size (all 4 design scripts pass; negative control fires). Changed: 3 geo +
   6 textures + kit/design scripts. 97/97 GameTests; scenes default/elemental/workshop checked (scratch world
   `run/saves/showcase_fx`, a copy of `showcase`). `blockbench/machine_gun_turret.bbmodel` was already out of sync
   with its geo (left alone). `build/libs/bastion-1.20.1-0.1.1.jar` was rebuilt and now contains this fix (tag v0.1.1
   does not). Changelog block "0.1.2 (not released yet)" in UPLOAD.md; `mod_version` still 0.1.1.
14. **0.1.1 released to GitHub (2026-10-07 ~20:05, user: "commit, push"):** commits `fad802f` (Feed Hub multiblock + energy,
   turret GUI shift-click fix, Creative Power Source pull fix, Pipez dev mod) and the 0.1.1 commit (Repulsor + Repulsor
   Dome, version bump), tag `v0.1.1`, pushed. **The user uploads `build/libs/bastion-1.20.1-0.1.1.jar` to CurseForge and
   Modrinth** (fields + changelog in `docs/release/UPLOAD.md`). Store text: the user pastes only the changed parts,
   `docs/release/DESCRIPTION_UPDATE_0.1.1.md` (7 parts, Markdown + HTML, since the beta.2/beta.3 text on both stores).
   New gallery images `11_repulsor_dome`, `12_railgun_charge` (screenshots/ + screenshots-840/, captions in UPLOAD.md),
   from `-PnoDevMods -Pshowcase=repulsor` (low camera, 8 husks) and `-Pshowcase=railgun` frame r_barrel_29. Changelog in
   UPLOAD.md reordered (new turrets first, then Feed Hub, then Fixes). **Uncommitted since `v0.1.1`:** the store
   docs above (DESCRIPTION.md/.html markers + FE/config sentences, UPLOAD.md, DESCRIPTION_UPDATE_0.1.1.md, 4 images),
   HANDOFF, and the RepulsorShowcase camera/8-husk tweak; commit only on "commit" (not part of the jar).
   Versioning (user 20:04): stays on the **Beta** channel
   with plain numbers `0.1.1`, `0.1.2`, ...; the first Release will be **1.0.0**. Never commit `modlist.html`.
15. **Feed Hub multiblock + energy: built** (design 15:35, approved 15:47 incl. the full 4a look; defaults taken without
   an answer: 8 items/tick **per block**, FE of a broken block is **lost**). See "Feed Hub multiblock" below.
16. **Released in 0.1.1: Repulsor (1x1) + Repulsor Dome (2x2)** (user idea 18:29: turrets can't hit
   mobs hugging/behind their barrel; these push valid targets away, no damage, FE). Decisions 18:32: 1a names, 2a FE,
   3a no damage, 4a 1.5 s / 4 s with a 0.5 s charge; approach A (weapon modules); spec PLAN "Repulsor & Repulsor Dome";
   plan `docs/superpowers/plans/2026-10-07-repulsor.md`. **92/92 GameTests**, scene `-Pshowcase=repulsor` checked,
   independent review done (wall-mount push fixed, dome shake radius 10).
   **User test 19:45: buffed** (Repulsor range 5 / push 4, Dome range 7 / push 6) + **heavy mobs** (config
   `repulsorHeavyMobs` = iron golem, ravager, warden; Repulsor never targets them, Dome pushes them x`repulsorHeavyMobPush`
   0.4, their vanilla KB resistance ignored; the hop is now the same for every mob so distance scales evenly). **97/97 GameTests.**
   Tested in game by the user (19:45 buff, 20:00 orb colour fix). See "Repulsor" below.

**Repulsor (built 2026-10-07 19:15):**
- `weapon/Repulsion.push(target, from, fallback, blocks, lift)`: horizontal launch `blocks x SPEED_PER_BLOCK (0.2)` +
  lift 0.35, scaled by (1 - knockback resistance); calibrated by GameTest `repulsionTravelsAsSet` (lands 2.99 / 4.98
  blocks for 3 / 5). NoAI mobs ignore physics (scene uses `removeFreeWill`).
- `RepulsorWeapon` (`repulsor.json`): AREA_PULSE, FE like Tesla (`cost()` from energy_per_shot 500, cap 10k, in 500/t),
  turns 12°/t, pitch -90..90, charge 10 t, every 30 t; cone 35° **from the pivot** (from the horn's mouth a husk beside
  the target fell outside and took a second pulse; test asserts one pulse), line of sight from the pivot, shares
  `FlamethrowerWeapon.inCone`. `RepulsorDomeWeapon` (`repulsor_dome.json`): never turns, `sight` = no line of sight,
  all valid targets within 6 of the pivot (orb, pivot_height 1.0) pushed 5, 2,000 FE (cap 40k, in 2,000/t), every 80 t.
- Client `RepulsorEffects`: wave = REPULSOR_MUZZLE + 4 SHOCKWAVE_RING rings + haze + a translucent air cone (`Wave`,
  6 ticks) along the barrel (not toward the first mob); dome = sphere mesh (12x24, rim-bright, `vfx/dome.png` streaks)
  growing to range in 8 t then fading 8 t, a sand dust ring drawn on the floor at the sphere's edge (shaded by light:
  the render type is fullbright), DOME_BURST (flash, speed-line sparks, shake, flash). Dust at each pushed mob
  (REPULSOR_HIT). Charge: Repulsor horn rings `glow_coil_0..2` light via `coilFill`, Dome ring `dome_ring` spins via
  `focusAngle` (WeaponModel `setRotY`), glow brightens (`chargeGlow`). Sounds `repulsor.*` placeholders.
- Models `design_weapons.py repulsor()/repulsor_dome()`, clips hand-written, parts `repulsor_emitter/coil/mount`,
  `dome_core/pylons/mount` (parts.json, gen_recipes), test arena `yard` (28x28). GameTests `TurretRepulsorTests` (9).
- Review (19:25): pushes start from where the base is attached (`alongMount(0)`), so a wall Repulsor pushes mobs off
  the wall (fallback: the facing); dome shake radius 10. Not reproduced, kept as guard tests: aim/push mismatch behind
  a fence (line of sight uses 1-block outlines), aim on the mount axis. Deferred minors: riders / KB-resistance-1 mobs
  still cost FE, visuals use data.range() not stats.range() (Range Module), wave drawn from the muzzle, focusAngle
  unbounded.
  `gen_structures.py` rewrites every template with a new gzip timestamp: restore the untouched ones from git.

**Feed Hub multiblock (built 2026-10-07 16:55, PLAN "Feed Hub" → "Multiblock + energi"):**
- Shapes 1x1x1..3x3x3 (square, H <= W). A hub's place lives in blockstate `x`/`y`/`z` = alone/low/middle/high
  (`FeedHubBlock.Part`), so no BE structure data, client gets it with the block. Placing/breaking schedules a 1-tick
  block tick (`FeedHubBlock.tick` → `FeedHubStructure.reform`): flood fill of connected hubs (cap 512, loaded only),
  re-partition from scratch, lowest block first (y, x, z), largest shape first; `setBlock(UPDATE_CLIENTS)` only.
  `FeedHubStructure.Box.of` reads a structure back from the states (never loads chunks).
- `FeedHubBlockEntity.Group`: one structure for one tick, built by the lowest block (controller) and shared:
  members (slot order), `CombinedInvWrapper` of their 9-slot buffers, feeds (standard bases on outer faces with their
  back on it + Large Turret Bases with all 4 blocks on top, dedup by core), FE (per-block `energy` int, fill/drain in
  order, per-tick input `received`). A member whose controller is not loaded runs alone. Capabilities on every block are
  views over `group()` (`StorageView`, `EnergyView` receive-only), so a pipe's cached handler stays right across merges.
  Controller tick: `feedAmmo(8 x blocks)` (least stock first), `feedEnergy()` (least charged first, turret max_input).
- Config (server, per block): `feedHubEnergyCapacity` 50000, `feedHubMaxInput` 4000, `feedHubItemsPerTick` 8.
- GUI `FeedHubMenu`/`FeedHubScreen` 192x194, side tabs **Summary** (size, turrets + up to 12 weapon icons, FE bar, up to
  8 ammo totals; ContainerData ints as 16-bit halves) and **Storage** (9x4 window, scroll by wheel/bar →
  `clickMenuButton(row)`; server slots = `Window` into the structure, client slots = plain mirror; shift-click fills the
  whole structure). Textures `gui/feed_hub.png` + `feed_hub_plain.png` (`feed_hub_gui(plain)`).
- Look: `tools/gen_feed_hub_models.py` writes the multipart blockstate + `feed_hub_panel` + 6 `feed_hub_frame_*` + 6
  `feed_hub_glow_*` models (full-face overlays, strip at the texture top turned by face `rotation`; all glow after all
  frames so lines meet in the corner); lone hub keeps `block/feed_hub`. Textures `feed_hub_panel/edge/edge_glow`.
- GameTests `TurretFeedHubTests` now 13: forms, splits, sharesStorage (cached handler sees the merge), feedsLargeBase
  (Mortar: an idle Missile Launcher loads its tubes from its slots), dropsOwnShare, newControllerFeeds, powersTesla,
  menuScrolls (server side of the GUI), partialShiftClickSaves, staleStateStaysApart, skipsRemovedTurret (review fixes),
  scrollFollowsShrink, idleIsCheap + the 2 old ones unchanged. Scene `-Pshowcase=feedhub`: lone hub, 2x2x1 + Tesla,
  3x3x2 with five turrets, Creative Power Sources, day/night, GUI Summary/Storage/scrolled.
- Create's Item Vault source (MIT) was read for reference (deferred forming, combined handler); code is our own.
- Review (fresh reviewer 16:55): fixed (1) partial shift-click out of Storage did not mark the hub changed (dupe on
  reload), (2) `Box.intact`: a block whose structure is not whole + loaded runs alone (a just-broken block's stale
  states read a wrong box spanning two structures; a chunk-border box could force-load via `TurretBaseBlock.core`),
  (3) a turret removed earlier in the tick makes the Group stale. Then fixed on the user's go (17:16): **turret GUI**
  shift-click merge/partial take-out was never saved (item loss / dupe on reload; `TurretSlot.setChanged` →
  `TurretInventory.changedInPlace`, GameTest `menuShiftClickMarksTurretChanged`, in the beta.5 changelog), Storage scroll
  follows a shrinking structure (`FeedHubMenu.scroll()` clamps; `feedHubScrollFollowsShrink`), idle cost of a full
  structure (ammo kinds with no room remembered per tick: 200 ticks of a full 3x3x3 + 27 full guns 238 → 11 ms;
  `feedHubIdleIsCheap`, fails over 40 ms). Still deferred (user decides): real insert result ignored in feedAmmo,
  `stillValid` ignores `isRemoved`, two misplaced registry comments (BastionBlocks:36, BastionBlockEntities:36).
- 17:55 (user test with Pipez): Creative Power Source exposed no ENERGY capability, so pull-based pipes never attached;
  it now offers endless extract-only FE on every side (GameTest `creativePowerSourceCanBePulled`; dev GameTest
  `PipezEnergyTests` runs real Pipez: source -> 2 energy pipes -> Feed Hub, negative control checked). **83/83 GameTests.**
  Pipez keeps a pipe's connections in its blockstate and only recomputes them on `neighborChanged`: pipes placed before
  the fix must be broken and re-placed.

**Released (public beta):**
- **0.1.1** committed, tagged `v0.1.1` and pushed 2026-10-07 ~20:05 (user asked). Upload pending by the user.
- GitHub `AlifRizza/bastion-turrets` is **public**. **0.1.0-beta.4** committed, tagged `v0.1.0-beta.4` and pushed
  2026-10-07 13:30 (the user asked for the push this time; otherwise the user pushes). Tags beta.1-4 all on GitHub.
- **beta.4 upload**: the user uploads `build/libs/bastion-1.20.1-0.1.0-beta.4.jar` to CurseForge and Modrinth
  (fields + changelog in `docs/release/UPLOAD.md`).
- **CurseForge**: beta.1 and beta.2 uploaded by the user (beta.2 = `e43a732`, must stay as uploaded).
- **Modrinth**: user is creating the project; **beta.3** (`build/libs/bastion-1.20.1-0.1.0-beta.3.jar`) is its first
  version. Icon `docs/release/icon.png` (Modrinth refused AI art; this one is rendered from our model).
- beta.4 = the balance changes, Railgun and Mortar below (user tested in game, "commit" 13:30). For the working tree
  now see NOW above.

**In beta.4 (2026-10-07 ~01:10): balance** (`mod_version=0.1.0-beta.4`). Waiting for the user's
in-game test and "commit". Never commit `modlist.html`.
1. **Tesla Coil**: `tesla.json` `bolts` 2 → 5, new `bolts_per_target` 2 (user pick): `TeslaWeapon` throws
   `min(bolts, bolts_per_target x targets)` round-robin, so 1 mob takes 2 bolts (20, same as before), 3 mobs 2+2+1, 5+
   mobs 1 each; leftover bolts are not thrown. FE 3k per discharge kept (user pick). GameTests renamed
   `teslaZapsFiveTargets` (6 husks, exactly 5 struck) and `teslaLoneTargetTakesTwo` (alive at ~0.3 HP after one discharge).
2. **Shotgun**: `shotgun.json` `damage` 2.5 → **5** per pellet (user pick over the proposed 4.0).
Docs updated: tooltips en_us/id_id, TESTING.md, DESCRIPTION.md + .curseforge.html, UPLOAD.md (beta.4 changelog, version
fields, Tesla gallery caption). Screenshot `03_tesla_coil` still shows 2 bolts (caption says "up to five": still true).
3. **GameTest fix (build.gradle)**: `runGameTestServer` uses its own world `run/gametestworld` and deletes only its
   `entities/` before each run. It used to share `run/world` (runServer's) and saved arenas' mobs and drops on exit; the
   next run loaded them back into its tests (entities load after an arena is cleared), so drop/target counts failed at
   random once the arena layout changed. Wiping the whole world instead cost ~25 s of terrain per run and once hung on a
   vanilla worldgen race (`MissingPaletteEntryException` in the light engine). `run/world` is no longer touched.

**In beta.4 (2026-10-07 ~12:00): Railgun** (user design, approved 10:45-11:14, accepted in game 12:09; PLAN
7.6). In the beta.4 changelog and both descriptions.
- Large module `railgun_turret`, weapon `railgun.json` (type `bastion:railgun`, `RailgunWeapon`): 60 dmg, damage type
  `turret_rail` in `minecraft:bypasses_armor` + `always_hurts_ender_dragons` (NOT `is_projectile`: endermen would dodge),
  x`boss_multiplier` 2 vs `forge:bosses`, range 80, charge 60 t + 40 t, slug 40 b/t (Bullets, lead), `min_range` 5,
  pitch -30..60 (was -10, 10-08), turn 3°/t. Cost: 1 `rail_slugs` (Ammo Workstation) + 8k FE (cap 80k, 2k/t). Shockwave: `BastionExplosion`
  with damage 0 (push only, valid targets) at the hit or block (`Bullets.Hit#blocked`, new). Target order: new hook
  `WeaponType#targetOrder` (biggest max HP first, GUI priority breaks ties).
- Model `tools/blockout/design_weapons.py railgun()` (Kit 256; RG_* constants = railgun.json pivot/muzzle and the client's
  coil fractions): muzzle_0 tip, muzzle_1 breech end of the channel, muzzle_2/3 rail tips, eject_0 vents; bones
  `glow_coil_0..4`. Charge visuals: `WeaponAnimatable.coilFill/chargeGlow` (ClientTurret) hide unlit bands
  (`WeaponModel`) and blend the glow to violet (`WeaponModelRenderer.glowColor`); arcs `RailgunEffects`; slot core,
  afterglow and the ion trail with helix `RailRenderer`. Presets `RAIL_*`. Sounds `railgun.*` (gen_sounds).
- Parts `railgun_rails/receiver/mount` (parts.json, gen_recipes LARGE_PART). Info tab shows Ammo instead of Bolts for it.
- GameTests `TurretRailgunTests` (5): needs FE, needs slugs, ignores armor (exact 60 through diamond), picks the boss +
  x2 (Wither with `setNoAi`: a free Wither flies over the turret, out of reach), shockwave pushes the valid husk, not
  the cow. **63/63 pass** (twice). Scene `-Pshowcase=railgun` (RailgunShowcase) checked: fill, arcs, shot, trail, push.

**In beta.4 (2026-10-07 ~12:40, fixed 13:25): Mortar** (design approved 12:09; PLAN 7.6). In the beta.4 changelog/descriptions.
- Large module `mortar_turret`, `mortar.json` (`MortarWeapon`): high-arc ballistic solve (`highArc`, re-solved from the
  muzzle 3x, elevation 45..86), **no lead** (user 13:15: it shells where the target stood when it fired; walkers can
  escape, it is for crowds; the lead first built looked like homing), `sight` = feet if the arc is clear
  (parabola cast in 2-tick segments, cached in `WeaponState.arc*` for 10 t), `canTarget` = grounded (no FlyingMob,
  FlyingAnimal, AmbientCreature, Blaze, Vex, Allay, Wither, Dragon, noGravity) + `min_range` 8. Shell speed 1.5, gravity 0.05
  (range 45 flat), every 60 t, 1 `mortar_shells`. Blast = `stats.damage` 20 (was 6, user 10-07 23:01) r1.5 (valid targets), no direct hit damage.
- Shell = third `TurretRocketEntity` type `turret_mortar_shell` via `ballistic(gravity, patch)`: gravity half before /
  half after each move (exact parabola, matches the solver), server-side, velocity synced every tick (`hasImpulse`).
- `weapon/FirePatches`: patch on the ground below the burst (clip down 4), size x size blocks, 100 t, every 5 t
  `TurretBurn.ignite` (60 t, 3/s since 10-07 23:01) on **every** living entity in it (fire-immune skipped by TurretBurn); vanilla fire in
  free spots touching a flammable block (`BaseFireBlock.canBePlacedAt`) unless config `mortarBlockFire` false. Client:
  `TurretImpactEvent` MORTAR_BLAST + FIRE_PATCH (scale = seconds, source = width) → `MortarEffects`: renders the patch
  itself (user 13:15: the whole 3x3 must look burnt; scattered particles read as ~1 block): an alpha-blended ember layer
  over exactly the square + 4 flame sheets per block (texture `vfx/fire_sheet.png`, tileable, climbing) in 3 layers, plus
  a few particles, light, crackle, scorch. Scene step `m_patch` shows a patch alone on stone. Whistle on descent (`RocketEffects`). Barrel pitch is now clamped to the weapon's elevation
  limits on server and in the client idle pose (generalised from the Missile Launcher's fixed pitch).
- GameTests `TurretMortarTests` (2) in the new tall template `pit` (26x32x13): over a wall onto a husk, husk + cow burn,
  planks catch fire; never at a phantom or a husk inside 8 blocks. **65/65 pass.** Scene `-Pshowcase=mortar` checked.

**Built, uncommitted (2026-10-07 ~15:05): Feed Hub** (user idea, the simple stand-in for the extender; PLAN "Feed Hub").
`turret/FeedHubBlock` + `FeedHubBlockEntity` (9-slot buffer = the item capability on every side; `isItemValid` = some
armed mounted turret takes it; `distribute()` moves up to 8 items/tick one by one to the mounted turret with the least
of that ammo, through the base's own ammo capability; `feeds()` = standard bases on the 6 faces whose FACING points
away from the hub). `menu/FeedHubMenu` (client uses the client BE's buffer so slot validity matches),
`client/screen/FeedHubScreen` (176x170, `gui/feed_hub.png` from `feed_hub_gui()`; `panel()` helper now shared with the
turret GUI, its PNGs unchanged). Block model: cube + fullbright glow overlay element (`forge_data` block/sky light 15).
A block item in hand passes the click, so bases can be placed on the hub. Recipe Module Workstation (TOOLS table).
GameTests `TurretFeedHubTests` (2): even split 8/8, shells to the shotgun, rockets refused, unarmed / merely adjacent
bases skipped; buffer holds when the gun is full and drains when it has room. **67/67 pass.** Scene `-Pshowcase=feedhub`.
Changelog block for 0.1.0-beta.5 in UPLOAD.md (version not bumped yet).

**Base Extender (PLAN Fase 10): "tidak direncanakan dulu"** (user 2026-10-07 14:31). Spec approved and kept in PLAN.md, no
implementation plan; postponed as long and maybe unnecessary. The user has two shorter ideas, one a much simpler
workaround for it. Do not build unless the user brings it back. Exploration notes for later: base API surface is large
(base used as weapon host by every WeaponType; plan was a `TurretMount` refactor with the base delegating to mount 0),
the extender block could reuse the `bastion:turret_base` baked-model loader (only needs FACING + a geo).

**Open items the user mentioned (do not build unasked):** Plasma Cell + its turret (Charging Station `CHARGE` table in
`tools/gen_recipes.py`); weapon module tiers Mk1/Mk2/Mk3 (bonuses **undecided**, ask); 3x3x1 large base; whether to add
an FE generator (Bastion has none; survival needs an FE mod, stated in the description); stacking the same module twice
(today refused, one of each kind per base: user asked, answered, offered to change it).

---

## 1. Project basics

- Minecraft Forge **1.20.1**, Forge 47.4.26 (min `[47.2,)`), Parchment 2023.09.03, **GeckoLib 4.8.4**, Java 17, Gradle 8.8.
- Mod id `bastion`, package `dev.bastion`, root `/Users/alifrizzaz/Documents/Minecraft Modding/Turret`.
- Version in `gradle.properties` (`mod_version=0.1.1`), jar `bastion-1.20.1-<version>.jar`, authors `AlifRizza`,
  license All Rights Reserved.
- **Git**: branch `main`, remote `origin` = GitHub (public). Commits: `df3660b` initial, `f1819a3`, `f460e59` Fase 9,
  `05d4bb9` tabs, `ae44021` release prep (beta.1), `2c08cd7` bullets + performance, `e43a732` beta.2, `f2c8179` beta.3.
  Commit **only when the user says "commit"**; the user pushes. Ignored: `run/`, `build/`, `.gradle/`, `/references/`.
- Build/run: `./gradlew build`, `./gradlew runClient --offline` (see §9), `./gradlew runGameTestServer` (**97 tests**).
- Dev runs include `src/dev` (never in the jar): dev commands, dev-only GameTests, scripted scenes.
- Dev runtime mods: Create 6.0.8 + Ponder + Flywheel + Registrate + MixinExtras (runtimeOnly); **Pipez** forge-1.20.1-1.2.26
  (runtimeOnly, Modrinth id `Mtjt7u5h`, user 17:14: Universal Pipe = items + FE for testing hubs/turrets); **ToroHealth** damage
  numbers (`clientDevMods`, runClient only; dropped with `-PnoDevMods` and in the stress scene).
- Language: answer in the language of the user's message (mostly Indonesian). Code, comments, docs in English.
- The user has ADHD-mode + ponytail output styles on: action first, short, minimal code, numbered steps, one next action.

## 2. Hard rules (CLAUDE.md + PLAN §1, §9)

- Read `docs/PLAN.md` before work; do only what is asked. Ask before guessing gameplay (PLAN 9.7).
- **NO-VANILLA visuals**: no vanilla particles, sounds, textures, explosion visuals, GUI textures, vanilla fire.
  Everything comes from our generators (`tools/`) and the VFX framework.
- No copying GPL code (`references/` is study only). Store art must not be generative AI (Modrinth rule).
- Strict client/server split (client code only in `client` packages, reached via `DistExecutor`/client events).
- Balance numbers in JSON / config / `tools/gen_recipes.py`, never hardcoded.
- After each feature: `./gradlew build` passes + a checklist in `docs/TESTING.md`.
- Never write `eula=true`. Never bypass macOS TCC or the screen lock.
- **Never overwrite `run/saves/showcase`** (the user's hand-built Create rig). Scenes run in a scratch copy:
  `cp -R "run/saves/New World" run/saves/showcase_fx` then `-PshowcaseWorld=showcase_fx`, delete after.

## 3. Decisions (user-confirmed unless marked)

| When | Decision |
|---|---|
| 10-06 Fase 0/1 | Create only as dev runtime (+ optional compat). Mined base keeps tier + inventory. GUI 216x200, no text overlap. |
| 10-06 morning | Creative Ammo (creative-only, fits every weapon, never used up). `/bastiondev zombie [hp] [count]`. ToroHealth. |
| 10-06 09:05 | Hitbox must not block clicks; zombies attack turrets (`TurretAggro`). GUI state = lamp. Players cannot melee turrets. |
| 10-06 11:00 | Redesign: uniform **gunmetal + one cyan glow**, per-weapon colours only in VFX. Base 1 block, floor/wall/ceiling. |
| 10-06 11:45 | Sniper: charge shot, pierces 2. Rocket Launcher: dumb-fire, splash only valid targets, min range 4. |
| 10-06 13:10 | **Large Turret Base 2x2x1** (floor only). **Missile Launcher**: 6+6 tubes, yaw only, fixed 30°, homing, Single/Salvo. |
| 10-06 14:35 | **Tesla Coil** (2x2, FE, 2 random valid targets). **Flamethrower** (1x1, Fuel Canister, cone, custom burn). |
| 10-06 15:45 | **Laser Rifle** (Laser Cell, single heavy beam, pierces valid targets, stops at blocks). |
| 10-06 16:40 | Weapon-specific modules (first: Choke Module). Mk1-3 weapon tiers planned, bonuses **undecided**. |
| 10-06 17:01 | **Fase 9 Workstations** (5 FE stations, crafting table only makes them, own part set per weapon). |
| 10-06 18:00 | Creative tabs: Turret Bases, Weapon Modules, Ammo, Modules, Workstations, Parts. |
| 10-06 18:30 | **Bullets with travel time** (Gun/MG/Shotgun/Sniper, "like TaCZ"), **option B**: data stepped per tick, no entities. Modpack target: tens to hundreds of turrets per base; optimise by measurement. |
| 10-06 20:00 | Public beta on CurseForge + Modrinth, beta channel, version `0.1.0-beta.N`. Repo public. |
| 10-06 20:46 | **Smoke trails** for rockets and missiles. |
| 10-06 22:40 | Flamethrower/MG must not stop between targets; flame stays on until nothing is in range. |
| 10-06 23:10 | **Autoloader** module for weapons with a reload. Same module twice: still refused (answered, not changed). |
| 10-06 23:25 | Store icon from an in-game render (no AI art). Disclaimer sentence: code AI-generated, art made by the AI through scripts and Blockbench MCP (not generative image AI). |
| 10-07 00:50 | Tesla **5 bolts, max 2 per target**, FE 3k kept. Shotgun **5 per pellet**. Version 0.1.0-beta.4. |
| 10-07 10:45 | **Railgun** (2x2, anti-boss, slug + FE, user's reference image: long two-rail barrel, drum; charge = barrel lights up then arcs over it). |
| 10-07 11:18 | **Mortar** (2x2, arcing, ground only, 3x3 fire patch burns everyone, vanilla fire on burnable blocks). Approved 12:09. |
| 10-07 12:09 | Railgun approved in game. **beta.4 ships after the Mortar** (balance + Railgun + Mortar). |
| 10-08 14:45 | Repulsor Dome range 9 (push 6 unchanged). Upgrade modules still drop from destroyed turrets (left as is). |
| 10-08 13:39 | Module tiers Mk1-Mk3: modifier modules only, Mk2 x1.5 / Mk3 x2 (Penetrator +1/+2/+3), upgrade at the Module Workstation, one per kind. |
| 10-08 11:10 | TaCZ bullets hit turrets (server-side pickable hitbox); own turrets stay protected (dev `owndamage` toggle for testing). Spore mobs fight turrets as is. |
| 10-08 10:31 | Railgun min pitch -30 (was -10); bullets no longer vanish when a step ends out of the world. |
| 10-08 00:46 | Placement hologram, design B (ghost model + per-block boxes, red where blocked). |
| 10-08 00:15 | Health colour on the base only (weapon stays cyan); bigger base glow; no cyan mixing in. |
| 10-07 23:55 | Health glow yellow < 50%, red blinking < 25%. T2/T3 bases in creative. Module Shift tooltip lists the turrets it affects (answer: affected, not merely fits). |
| 10-07 23:42 | Destroyed turret: weapon module + ammo lost, modifiers drop, base drops as a Damaged Base that keeps its tier (restored at the Part Assembler). Feed Hub insert fix. |
| 10-07 23:37 | **No new turrets for now**, until the placeholder sounds (58 events in sounds.json) are replaced by generated or found SFX. 0.1.2 = adjustments, balancing, small additions. |
| 10-07 23:09 | Addon support (TaCZ-style turret packs) goes in the backlog, after release. |
| 10-07 23:01 | Mortar damage 20; burn (Flamethrower + Mortar patch) 3 per second. |
| 10-07 22:53 | Less camera shake from Rocket Launcher and Repulsor Dome; shakes from many turrets must not add up. |
| 10-07 22:41 | Fix the UV overlap in the 3 older models (offer (a) below). |
| 10-14 21:35 | Next release is **0.2.0**, not 0.1.2: a big update bumps the middle number (still Beta channel). |
| 10-07 20:04 | Versioning: Beta channel with plain numbers (0.1.1, 0.1.2, ...), first Release = 1.0.0. Repulsor Dome orb all blue (UV fix). |
| 10-07 19:45 | Repulsor buff: range 5 / push 4; Dome range 7 / push 6. Heavy mobs (config list, default iron golem, ravager, warden): Repulsor cannot push them (ignores them), Dome x0.4. |
| 10-07 18:32 | **Repulsor + Repulsor Dome** (push mobs off the turrets, FE, no damage, 1.5 s / 4 s, charge 0.5 s). Cone measured from the pivot (19:08, so one push hits mobs crowding the turret's sides). |
| 10-07 13:15 | Mortar: **no lead** (hits where the target stood; misses walkers, for crowds); fire patch must visibly cover 3x3. |
| defaults, **not confirmed** | No bullet drop; auto-lead `lead_accuracy` 0.9; bullets fly through non-targets (old hitscan hit anything); speeds Gun 6, MG 5, Shotgun 4, Sniper 12 b/t. `sweep_tolerance` Flamethrower 180, MG 30. Autoloader +40%, recipe nuggets/redstone/copper/piston. Mismatched ammo never fires. Precision Lock x1.5 stacks with headshot. Default targets Hostile+Boss. Repair kit 40%. Large base HP x2.5. Tesla 60k/1k per tick. Flamethrower ignores fire-immune mobs. Workstation FE 50k, 2k/t. License All Rights Reserved. |

## 4. What exists

Fase 0–7 complete; Fase 8 partial (lang en_us/id_id done; Jade/JEI/Ponder compat and profiling vs PLAN budgets not
started; Embeddium/Oculus checked, see §7); Fase 9 (workstations) built.

**Blocks**: `turret_base` (1x1, any face), `large_turret_base` (2x2, `quadrant`/`core`), five stations, `creative_power_source`.

**Items**: 9 weapon modules, ammo (kinetic_rounds, scatter_shells, sniper_rounds, rockets, missiles, fuel_canister,
laser_cell, empty_laser_cell, creative_ammo), **10 modules** (8 general + choke_module + autoloader), repair_kit,
tier_upgrade_kit_t2/t3, turret_configurator, damaged (large) turret bases, 33 parts. Six creative tabs (by item type).

**Weapons** (`data/bastion/turret_weapons/*.json`, types in `BastionWeaponTypes`):

| Weapon | Profile | Key numbers |
|---|---|---|
| Gun | bullet 6 b/t, Precision Lock | 7 dmg, 32 range, 12 t, lock 20 t → x1.5 (+x1.5 headshot) |
| Machine Gun | bullet 5 b/t, spin-up, heat, slowness, sweep 30° | 2.5 dmg, 24 range, 12/s at full spin, 0.5 ammo/shot |
| Shotgun | 8 bullets 4 b/t, falloff, knockback, pump | **5/pellet**, 12 range, 24 t, spread 12° (Choke: 7.2°) |
| Sniper | charged bullet 12 b/t + laser sight | 24 dmg, 64 range, 30 t charge, pierces 2 |
| Rocket Launcher | projectile, lead, splash, smoke trail | 8 + 12 splash r3.5, 40 range, 36 t (Autoloader: /1.4), min range 4 |
| Missile Launcher (large) | homing, fixed 30°, 12 tubes, contrails | 7 + 6 splash r2.2, 48 range, reload 30 t/tube (Autoloader: /1.4) |
| Tesla Coil (large) | ARC, never turns, FE | 10/bolt **x5 bolts, max 2 per target**, 16 range, 12 t charge + 18 t, 3k FE/discharge |
| Flamethrower | CONE, custom burn, sweep 180° | 1.2/pulse every 2 t + burn 3/s 4 s, 8 range |
| Laser Rifle | CHARGED beam, pierces all valid targets | 28, 40 range, 50 t charge + 50 t, 1 Laser Cell/shot |
| Railgun (large) | charged slug 40 b/t, ignores armor, boss x2, biggest first, push shockwave r4 | 60, 80 range, 60 t + 40 t, 1 slug + 8k FE |
| Mortar (large) | ballistic shell (45-86°), no lead, ground targets, over walls, 3x3 fire patch 5 s burns everyone | 20 blast r1.5, 8-40 range, 60 t, 1 shell; patch burn 3/s |
| Repulsor | no damage, cone 35° push, line of sight, FE, ignores heavy mobs | push 4 blocks, range 5, charge 10 t, every 30 t, 500 FE |
| Repulsor Dome (large) | no damage, push everything around, through walls, FE, heavy mobs x0.4 | push 6 blocks, range 7, charge 10 t, every 80 t, 2,000 FE |

**Turret systems**: tiers T1–T3 (module slots 1/2/4), HP via `TurretHitboxEntity`, regen, repair, destruction,
owner/trusted, redstone, filters, configurator, modifiers (one of each kind per base, weapon-specific ones), servo + scan
sweep, lead, state machine, comparator, ammo-only automation, FE for energy weapons.

**VFX**: per-weapon muzzles/impacts, bullet tracers, rocket/missile smoke trails (`SmokeTrailRenderer`) + custom
explosions, Tesla arcs, laser beam + charge, flame jet + burn, scorch decals, workstation effects, dynamic lights,
camera shake, screen flash. Debug: `/bastion vfx <preset>`.

**Network** (`BastionNetwork`, PROTOCOL **"8"**): registered packets TurretEvents (S→C bundle), WeaponDataSync,
TurretConfigUpdate (C→S), BurnSync, WorkstationAction (C→S). `sendNear` queues TurretStateSync, TurretFireEvent (bullet
`speed`), BulletImpact, SpinSync, RackSync, TurretImpactEvent (`source` = exploding rocket's entity id); one packet per
player per level tick.

## 5. Architecture notes that are easy to get wrong

- **Mount frame**: turret logic in turret space (+Y = mount axis); `toWorld/toLocal` use `facing().getRotation()`.
- **Weapon hooks** (`WeaponType`): `tick`, `fireInterval`, `ready`, `chargeTicks`, `canTarget`, `aimPoint` (lead),
  `sight`, `outOfAmmo`, `firesAsItReloads` (Rocket Launcher: reload_speed also shortens its fire interval).
- **Targeting**: a lost target triggers a search the same tick (`searchTimer = 0`); `Aim.sweep_tolerance` applies within
  `SWEEP_GRACE` (10 t) of the last shot so bursts continue while swinging. Charge holding: a charge survives aim drift.
- **Never use `EntityHitResult#getLocation` / `ProjectileUtil.getEntityHitResult` for points**: it is the target's feet.
  Rockets use `TurretRocketEntity.impactPoint` (flight segment vs box); the aiming laser uses `Hitscan.trace`.
- **Homing**: missiles lead on `targetVelocity`, smoothed 0.8/0.2 per tick (raw velocity of blast-knocked mobs made them weave).
- **Effect order** (`VfxManager.inOrder`, 2026-12-23): the effects draw into a buffer of their own, emptied at every change of
  type. Never go back to `renderBuffers().bufferSource()` there: Oculus (shaders off too) and ImmediatelyFast collect all
  types and draw them in their own order (on the user's PC: smoke over the fire, scorch stars over the smoke).
- **Smoke trails** (`SmokeTrailRenderer`, fed by `RocketEffects`): ribbon through tick positions; a flying rocket's own
  tick point is skipped (it lies ahead of the interpolated model) and the ribbon starts at the drawn nozzle; edges shared
  per point; `end(id, at)` on `TurretImpactEvent` (by id, never nearest) runs the trail into the blast, since the server
  removes a rocket a tick before its hit point. Since 0.6.7 (user 2026-12-25: "sama bagusnya" as the Harbinger's) each `Kind` has its engine: light and a flame
  tongue along its own path, no flame particles; smoke is `blast_glow.png` shaded by the light where it hangs, bends rounded (Catmull-Rom). The flame's body needs a render
  type of its own: in one with the smoke, the depth sort mixed the two in stripes. Dev scene `-Pshowcase=rockets`.
- **Bullets** (`weapon/Bullets`): `Bullets.fire` steps once at once; stepped at LevelTickEvent START, `Hit.endTick` at END.
  Fire event shots carry the bullet id in `blockState`; `TracerRenderer.spawnBullet` flies until `BulletImpact` lands it.
- **Baked base** (`BakedTurretBaseModel`, loader `bastion:turret_base`): built from `GeckoLibCache` per facing x tier x
  quadrant, tier via ModelData; `TurretBaseRenderer` draws only `energy_ring` + glow faces. Muzzle-flash dynamic light no
  longer brightens the base.
- **Glow pass** (`GlowCubes`): only faces with alpha in the `_e` texture, unsorted render type. Shader packs show it white.
- **Modifiers**: `ModifierEffect` fields are summed (`plus`); `reload_speed` → `StatSheet.reloadRate`; `weapons` list makes
  a module weapon-specific; `TurretInventory.hasModifierElsewhere` refuses a second copy of a kind.
- **GeckoLib mirrors geo X** (model +X is the weapon's left). **Render buffers**: finish one render type's pass before
  `getBuffer` of another. `TurretBaseBlock.core(level, pos)` resolves any base block.
- **Energy weapons**: turret `energy`, receive-only FE capability; Creative Ammo pays for shots. Tesla bolt hits carry the
  target id in `Shot.blockState`.
- **Workstation multiblock**: part index = x + width·(z + depth·y); `WorkstationBlock.core`. Parts render as model pieces
  (`assets/bastion/parts.json`, `PartModel`).

## 6. Asset pipeline

- Geometry: `tools/blockout/` → `assets/bastion/geo/*.geo.json` (after `design_weapons.py`, `git checkout` the
  missile_launcher geo: different bone order than the committed file).
- `tools/gen_textures.py` (models, `_e` glow, items incl. module glyphs `MODIFIER_GLYPHS`, particles, GUIs, `smoke_strip`):
  deterministic. Single texture: `python3 -c "import gen_textures as g; ..."` from `tools/` (see TEXTURES dict).
- `tools/gen_recipes.py`: all survival recipes (workstations); edit tables, run it.
- `tools/gen_sounds.py` (placeholders), `tools/fit_item_display.py`, `tools/gen_structures.py` (GameTest arenas).
- **Store icon**: `./gradlew runClient -Pshowcase=icon -PshowcaseWorld=showcase_fx` (T3 Gun Turret on lime, angles
  15/25/35/325/335/345) then `python3 tools/make_icon.py [angle]` (default 335) → `docs/release/icon.png`.
- Store screenshots: `docs/release/screenshots/` (full) + `screenshots-840/` (CurseForge description, < 850 px); take new
  ones with `-PnoDevMods` (no ToroHealth numbers). `DESCRIPTION.curseforge.html` is generated from DESCRIPTION.md
  (python `markdown` in a scratch venv, Modrinth links swapped for CurseForge ones, screenshot markers → `[IMAGE: ...]`).

## 7. Testing

- **GameTests: 97 pass**: TurretRepulsorTests 14, TurretFeedHubTests 15, TurretMortarTests 2, TurretRailgunTests 5, TurretBaseTests 5, TurretCombatTests 7 (bullets take time, pass non-targets),
  TurretSystemsTests 22 (Choke, creative tabs, zombie attacks turret), TurretLargeTests 7 (Autoloader reloads faster),
  TurretTeslaFlameTests 7 (flamethrower sweeps to next target), TurretLaserTests 4, TurretWorkstationTests 7, dev
  CreatePlacementTests 1, dev PipezEnergyTests 1. Negative controls were checked for the bullet pass-through and sweep tests.
- **Scenes** (`-Pshowcase=<name> -PshowcaseWorld=showcase_fx`): default, `weapons`, `missiles`, `automation`,
  `elemental`, `laser`, `workshop`, `stress`, `blasts`, `superheat` and `cannon` (scratch copies), `icon`, `railgun`, `mortar`, `feedhub`, `repulsor`, `health`, `placement`, `modules`. Shots in
  `run/screenshots/showcase_*.png`. Store shots: add `-PnoDevMods` (no ToroHealth numbers).
- **Load test**: `-Pshowcase=stress -PstressCount=200 [-Pjfr=<file>]` over the spawn chunks; `[stress]` MSPT/FPS lines.
  `-PstressMobs=400 -PstressWeapon=machine_gun_turret` (a comma list mixes weapons, large ones too; the last phase wipes the blasts to show their cost) (10-10): 400 zombies packed as /bastiondev spawns them, measured
  alone, then with the turrets. Mac M4, 60 MG + 400 zombies: empty 2.2 ms, zombies only 8.5 ms, combat 9.6 ms (turrets
  ~1 ms; JFR: ~9% of server time in Bastion code, the rest vanilla movement/collisions/AI). The user's PC (Ultra 5 225F)
  showed ~100 ms in the same kind of test: cause not found yet (asked for a spark profile).
  With -PwithCompatMods (Spore + TaCZ), 60 MG, 400 packed mobs (`-PstressMob=`): vanilla zombies 16.2 ms alone / 21.2 ms in
  combat; Spore `inf_human` 17.8 / 12.0 ms (21 of 60 turrets destroyed in 15 s). JFR: Bastion ~9% of server time in both,
  Spore's Infected AI 44% with infected; top Bastion frame `TurretHitboxEntity.tick`. The scene now discards leftover
  entities first (persistent stress mobs stayed in showcase_fx and skewed the first run).
  **User's PC instance replayed here (10-10 21:00)**: the user copied their Prism instance to `1.20.1(1)/` in the repo root
  (never commit it). A real Forge 47.4.13 dedicated server in the session scratchpad (user accepted the EULA themselves),
  their 45 server-side mods, a copy of `New World`, simulation distance 24, forceloaded 13x13 chunks round (137, -13),
  /bastiondev 600 zombies @100 HP + 50 ravagers @50 HP, JFR: 86 ms before the spawns (their earlier persistent test mobs
  are saved in the world), 150-184 ms after. Server thread: vanilla 57%, Sabotage Mobs 26% (SabotageAttackGoal.tick,
  config string matching per tick), Enhanced AI + InsaneLib 13%, Bastion 0.9%. Without Sabotage Mobs: 67 ms before,
  76-79 ms after (Enhanced AI ~30%, Bastion ~5% early). Advice given: `/kill @e[tag=bastion_dummy]` between tests.
  Without Enhanced AI + Sabotage, dummies killed first, 800 zombies: 13.8 ms before, 24-33 ms after (TPS 20; vanilla 84%,
  Bastion ~0%). That world still held 523 untagged zombies + 413 items and only 7 of the user's 60 turrets (2 after the
  wave): the PC's 60-70 ms were ~1,300 zombies with almost no turrets left, plus the client sharing the CPU.
  Mac (M4 Air): 200 turrets idle 75-80 FPS, combat 55, MSPT ~7; 400 turrets combat 39 FPS, MSPT 10.
- **`-PwithPerfMods`** (Radium, AI Improvements, ModernFix, FerriteCore, Clumps): combat MSPT -35%, spikes gone; tests pass.
- **`-PwithRenderMods`** (Embeddium + Oculus, MakeUp shader in `run/shaderpacks`): Embeddium identical; with shaders the
  model glow is white and holograms green (known limit in DESCRIPTION.md).
- Dev commands: `/bastiondev zombie|skeleton|ravager [hp <= 5000] [count <= 200]` (+ `busser [hp] [count] [variant]` when Spore is
  loaded, variant via Busser#setVariant(int): default 0, kidnapper 1, kamikaze 2, noxious 3 = stingers, transporter 4; `owndamage true|false`) (DevCommands raises the max_health
  cap by reflection, dev only; dev test `devCommandSpawnsTankyMobs`), `/bastiondev automation [report]`, `/bastion vfx <preset>`,
  `/bastiondev turret <name> [tier] [unlimitedHealth]` (2026-12-24: one turret by its display name as one word; `turrets` gives
  all and drops what does not fit, as creative `Inventory.add` deletes items when full).

## 8. Backlog / known gaps

- Base Extender (PLAN Fase 10): spec kept, **tidak direncanakan dulu**.
- Both user ideas of 2026-10-07 are done (Feed Hub multiblock, Repulsor). Addon support ("turret pack", like TaCZ gun packs, no Java; recorded 23:09, after release ~1.0.0, PLAN 7.6 end). User-planned next: Plasma Cell turret, Mk1-3
  tiers (bonuses undecided), 3x3x1 base.
- **Offered, waiting for the user's answer:** (a) UV overlap in 3 older models: **done 22:50** (see NOW 0); (b) a night version of
  `12_railgun_charge` (violet reads much stronger at night); (c) Repulsor Dome pylon caps are steel grey like other
  turrets' steel parts: make them dark gunmetal or glowing blue if the user meant those (orb fixed 20:01).
- Deferred minors (user decides): FeedHubMenu.stillValid ignores
  isRemoved, two misplaced registry comments (BastionBlocks:36, BastionBlockEntities:36); Repulsor riders cost FE without
  moving, wave/dome visuals use data.range() not stats.range() (Range Module), the wave is drawn from the muzzle
  (~0.75 block past the push reach), focusAngle unbounded (Laser too).
- Shader packs: paint the cyan into `_e` textures and tint only for damage/heat (glow shows white under Oculus).
- Fase 8: Jade/JEI/Ponder compat (JEI would list workstation recipes), particle budget (flamethrower ~130/s vs 120),
  dedicated server test with a second player. All sounds are placeholders.
- No FE generator in the mod (ask before adding one).

## 9. Environment gotchas

- **Run with `--offline`**: ForgeGradle downloads Mojang version metadata (`DownloadMCMeta`) every run without a read
  timeout; a stalled connection hangs Gradle at "Configure project" with ~0% CPU. Kill it (`jstack <pid>` shows
  `DownloadMCMeta`), rerun with `--offline`. Asset downloads can also time out ("Failed to get asset"): just retry.
- Load tests away from the spawn chunks measure chunk generation, not turrets.
- zsh does not word-split `$VAR` (list paths literally); zsh aborts a chain on a glob with no match.
- `rtk` hook rewrites `grep`: use `rtk proxy grep`. `-PperfMods` clashed with the configuration name: flags are `withX`.
- **Never** `open(p,"w").write(open(p).read()...)` in one expression (it once truncated a file).
- `runClient` fails with "Can't find a primary monitor" while the Mac screen is locked; keep `caffeinate -dimsu` on.
- Blockbench MCP renders stale images while its window is hidden. Contact sheets hide thin lines: check full-res crops.
- GameTest: own world `run/gametestworld`, entities wiped per run; structures sit a block up, so a template's floor is at
  test y 1 (stand things at y 2); `destroyBlock` never drops loot; arenas persist (closed boxes, one batch per test, disarm turrets);
  `helper.onEachTick` for tick-exact checks; `FakePlayerFactory` for player-driven tests.
- GameTest arenas are hollow stone boxes: blocks and **loose items** a test leaves inside stay for the next batch placed
  there (adding tests reshuffles which test lands where). Tests that count drops must discard items present at their
  start; tests that place workstations/sources should clear them. Spawn mobs at absolute coords when comparing with
  absolute footprints (`helper.relativePos` → `spawnWithNoFreeWill(Vec3)` landed elsewhere once).
- `runClient` with `-PwithCompatMods` loads Spore + TaCZ; Spore logs its own recipe/model errors (not ours).
- The dev source set (`src/dev`) is compiled by `runGameTestServer`/`runClient`, not by `./gradlew build`: run
  `./gradlew compileDevJava --offline` after editing dev classes.
- Memory: `~/.claude/projects/-Users-alifrizzaz-Documents-Minecraft-Modding-Turret/memory/bastion-phase0-defaults.md`.
