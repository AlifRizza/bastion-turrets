package dev.bastion.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.WeaponDataSync;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * config/bastion-turrets.toml (PLAN 8 "Config stat turret", user 2026-10-17): the stats and params each built-in turret
 * weapon reads (user 2026-10-28), one comment line each, written with the mod's own numbers (user 2026-10-18). A number left at the mod's value overrides nothing, so a
 * datapack's value stands; any other number replaces it. Built from the mod's own JSON in the jar, so the keys, the
 * defaults and the "Default" comments always match it. WeaponDataLoader lays the overrides over the loaded JSON.
 */
public final class TurretStatsConfig {
    public static final String FILE = "bastion-turrets.toml";

    /** A key's one-line help (with its unit) and the numbers it accepts. */
    public record Key(String description, double min, double max) {
        public boolean accepts(Object value) {
            return value instanceof Number n && n.doubleValue() >= min && n.doubleValue() <= max;
        }
    }

    /** The built-in weapons (data/bastion/turret_weapons/<id>.json), in the order of the store description's weapon table. */
    public static final List<String> WEAPONS = List.of("gun", "gun_mk2", "executioner", "machine_gun", "machine_gun_mk2", "autocannon", "shotgun", "shotgun_mk2", "flak_cannon", "sniper", "sniper_mk2", "reaper", "rocket_launcher", "rocket_launcher_mk2", "cluster_battery",
            "flamethrower", "flamethrower_mk2", "blue_inferno", "laser_rifle", "laser_rifle_mk2", "laser_scythe", "repulsor", "repulsor_mk2", "ion_rifle", "ion_rifle_mk2", "ion_resonator", "plasma_repeater", "plasma_repeater_mk2", "hyperion_array", "missile_launcher", "missile_launcher_mk2", "harbinger", "tesla", "tesla_mk2", "thunderhead", "railgun", "railgun_mk2", "oblivion",
            "mortar", "mortar_mk2", "firestorm", "repulsor_dome", "plasma_cannon", "plasma_cannon_mk2", "supernova_cannon", "anti_air", "anti_air_mk2", "skyguard", "cobblestone", "snowball", "potato", "arrow_launcher", "javelin", "brood_cannon", "hive_carrier");

    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("gun", "Sentry Mk1"), Map.entry("gun_mk2", "Sentry Mk2"), Map.entry("executioner", "Executioner Rifle"), Map.entry("machine_gun", "Gatling Mk1"),
            Map.entry("machine_gun_mk2", "Gatling Mk2"), Map.entry("autocannon", "Vulcan Autocannon"), Map.entry("shotgun", "Scattergun Mk1"), Map.entry("shotgun_mk2", "Scattergun Mk2"), Map.entry("flak_cannon", "Hellstorm Flak Cannon"),
            Map.entry("sniper", "Longshot Mk1"), Map.entry("sniper_mk2", "Longshot Mk2"), Map.entry("reaper", "Reaper Marksman"), Map.entry("rocket_launcher", "Salvo Pod Mk1"), Map.entry("rocket_launcher_mk2", "Salvo Pod Mk2"), Map.entry("cluster_battery", "Devastator Cluster Battery"),
            Map.entry("flamethrower", "Incinerator Mk1"), Map.entry("flamethrower_mk2", "Incinerator Mk2"), Map.entry("blue_inferno", "Blue Inferno"), Map.entry("laser_rifle", "Beam Lance Mk1"), Map.entry("laser_rifle_mk2", "Beam Lance Mk2"), Map.entry("laser_scythe", "Laser Scythe"),
            Map.entry("repulsor", "Repulsor Mk1"), Map.entry("repulsor_mk2", "Repulsor Mk2"), Map.entry("ion_rifle", "Ion Projector Mk1"), Map.entry("ion_rifle_mk2", "Ion Projector Mk2"), Map.entry("ion_resonator", "Phased Ion Resonator"),
            Map.entry("plasma_repeater", "Plasma Repeater Mk1"), Map.entry("plasma_repeater_mk2", "Plasma Repeater Mk2"), Map.entry("hyperion_array", "Hyperion Plasma Array"), Map.entry("missile_launcher", "Hydra Missile Pod Mk1"), Map.entry("missile_launcher_mk2", "Hydra Missile Pod Mk2"), Map.entry("harbinger", "Harbinger Swarm Array"),
            Map.entry("tesla", "Tesla Coil Mk1"), Map.entry("tesla_mk2", "Tesla Coil Mk2"), Map.entry("thunderhead", "Thunderhead Obelisk"), Map.entry("railgun", "Railgun Mk1"), Map.entry("railgun_mk2", "Railgun Mk2"), Map.entry("oblivion", "Oblivion Rail-Cannon"), Map.entry("mortar", "Hellfire Mortar Mk1"), Map.entry("mortar_mk2", "Hellfire Mortar Mk2"), Map.entry("firestorm", "Cataclysm Firestorm"),
            Map.entry("repulsor_dome", "Repulsor Dome"), Map.entry("plasma_cannon", "Plasma Cannon Mk1"), Map.entry("plasma_cannon_mk2", "Plasma Cannon Mk2"), Map.entry("supernova_cannon", "Supernova Cannon"), Map.entry("anti_air", "Interceptor Mk1"), Map.entry("anti_air_mk2", "Interceptor Mk2"), Map.entry("skyguard", "Aegis Skyguard"),
            Map.entry("cobblestone", "Cobble Slinger"), Map.entry("snowball", "Snow Repeater"), Map.entry("potato", "Spud Blaster"),
            Map.entry("arrow_launcher", "Volley Launcher"), Map.entry("javelin", "Javelin"), Map.entry("brood_cannon", "Broodmother Cannon"), Map.entry("hive_carrier", "Hive Carrier"));

    private static final String[] HEADER = {
            "Bastion Turrets: weapon stats. Each value starts at the mod's own number (\"Default\" in its comment).",
            "  Left at that number, the weapon stays as the mod (or a datapack in data/bastion/turret_weapons) makes it.",
            "  Any other number replaces it. A number out of range, or text in quotes, is reset to the mod's number (see the log).",
            "Times are in ticks (20 ticks = 1 second), distances in blocks, angles in degrees.",
            "Each turret lists only the stats it uses.",
            "Saving this file while the game runs applies it at once. On a server, the server's copy of this file counts."};

    /** The stats a weapon can have, in file order; each weapon lists only those it reads ({@link #keys}). */
    public static final Map<String, Key> COMMON = ordered(
            "range", new Key("Targeting range in blocks.", 0.5, 256),
            "fire_interval", new Key("Ticks between shots (lower = faster).", 0.5, 12000),
            "damage", new Key("Damage per hit.", 0, 10000),
            "spread", new Key("Inaccuracy in degrees.", 0, 90),
            "ammo_per_shot", new Key("Ammo items used per shot (0.5 = one item every two shots, 4 = four for every shot).", 0, 64),
            "turn_speed", new Key("Degrees the weapon turns per tick.", 0, 180),
            "aim_tolerance", new Key("Degrees off target it still fires at.", 0, 180),
            "aim_lock_ticks", new Key("Ticks it must stay on target before its first shot.", 0, 200),
            "min_pitch", new Key("Lowest barrel angle in degrees (negative = down).", -90, 90),
            "max_pitch", new Key("Highest barrel angle in degrees.", -90, 90),
            "sweep_tolerance", new Key("Degrees off aim it keeps firing while a burst swings to the next target (0 = aim_tolerance).", 0, 180),
            "heat_per_shot", new Key("Heat added per shot (0 = never overheats).", 0, 1000),
            "heat_dissipation_per_second", new Key("Heat lost per second.", 0, 100000),
            "max_heat", new Key("Heat at which it overheats.", 1, 3000),
            "overheat_ticks", new Key("Ticks it stays locked after overheating.", 0, 12000));

    /** Every weapon-specific param a built-in weapon JSON uses (a GameTest checks the list against the JSON). */
    public static final Map<String, Key> PARAMS = Map.ofEntries(
            Map.entry("acceleration", new Key("Speed gained per tick, in blocks per tick per tick.", 0, 10)),
            Map.entry("apex", new Key("Blocks it climbs above the silo before it dives (less under the build limit).", 4, 256)),
            Map.entry("armor_pierce", new Key("Share of the target's armor its rounds ignore (0 to 1).", 0, 1)),
            Map.entry("arrows", new Key("Arrows per volley; one arrow item fires one volley.", 1, 64)),
            Map.entry("base_pierce", new Key("Extra targets each round passes through.", 0, 64)),
            Map.entry("bite_interval", new Key("Ticks between a spider's bites (damage is the bite).", 1, 1200)),
            Map.entry("blast_damage", new Key("Blast damage at the centre (half at the edge).", 0, 10000)),
            Map.entry("blast_edge_damage", new Key("Blast damage at the edge of blast_radius (damage is the centre's).", 0, 10000)),
            Map.entry("blast_radius", new Key("Blast radius in blocks.", 0, 64)),
            Map.entry("bolt_speed", new Key("Bolt speed in blocks per tick.", 0.01, 100)),
            Map.entry("bomblets", new Key("Bomblets each rocket splits into.", 1, 32)),
            Map.entry("bolts", new Key("Lightning bolts per discharge.", 1, 64)),
            Map.entry("bolts_per_target", new Key("Most bolts one target takes per discharge.", 1, 64)),
            Map.entry("stun_ticks", new Key("Ticks a hit stuns for (bosses never; 0 = no stun).", 0, 200)),
            Map.entry("strikes", new Key("Lightning strikes per cycle.", 1, 64)),
            Map.entry("strike_interval", new Key("Ticks between the strikes of a cycle.", 1, 200)),
            Map.entry("strike_height", new Key("Blocks above its target a strike comes down from (a flyer in that column takes it).", 1, 256)),
            Map.entry("static_radius", new Key("Radius in blocks of the Static Field a ground strike leaves.", 0, 16)),
            Map.entry("static_ticks", new Key("Ticks a Static Field lasts.", 1, 1200)),
            Map.entry("static_pulse_ticks", new Key("Ticks between a Static Field's pulses (each hurts and stuns).", 1, 200)),
            Map.entry("static_damage", new Key("Damage of each Static Field pulse.", 0, 1000)),
            Map.entry("manual_scatter", new Key("Blocks the strikes scatter round the crosshair under Overwatch.", 0, 16)),
            Map.entry("multiplier_step", new Key("How much boss_multiplier grows for every multiplier_per_health of max health over giant_health.", 0, 100)),
            Map.entry("multiplier_per_health", new Key("Max health that adds one multiplier_step (0 = it never grows).", 0, 1000000)),
            Map.entry("max_multiplier", new Key("The most the multiplier against giants grows to.", 0, 1000)),
            Map.entry("max_solid", new Key("Blocks of wall it shoots through and finds giants behind.", 0, 64)),
            Map.entry("execute_health", new Key("Share of max health (0 to 1) under which a target takes execute_multiplier.", 0, 1)),
            Map.entry("stagger_ticks", new Key("Ticks a giant it hits stands still (0 = none).", 0, 1200)),
            Map.entry("stagger_immune_ticks", new Key("Ticks after that in which nothing can stagger it again.", 0, 12000)),
            Map.entry("missiles", new Key("Missiles per volley.", 1, 256)),
            Map.entry("launch_ticks", new Key("Ticks a volley takes to leave.", 1, 200)),
            Map.entry("climb", new Key("Blocks its missiles climb before they turn to their targets (less under a roof).", 0, 64)),
            Map.entry("min_room", new Key("Free blocks it needs above it to fire.", 0, 64)),
            Map.entry("weave", new Key("How wide its missiles wind round their course (0 = straight).", 0, 2)),
            Map.entry("giant_health", new Key("Everything with more max health than this counts as a giant, like bosses do (0 = bosses only).", 0, 1000000)),
            Map.entry("fracture_bonus", new Key("Fractured: how much more everything hurts what it hit (0.2 = 20 %; 0 = no fracture).", 0, 10)),
            Map.entry("fracture_ticks", new Key("Ticks Fractured lasts after the last hit.", 0, 12000)),
            Map.entry("tubes", new Key("Missile tubes (16 at most).", 1, 16)),
            Map.entry("retarget_range", new Key("How far a missile looks for another target when its own is gone, in blocks.", 0, 64)),
            Map.entry("boss_multiplier", new Key("Damage multiplier against bosses.", 0, 100)),
            Map.entry("bullet_speed", new Key("Bullet speed in blocks per tick.", 0.01, 100)),
            Map.entry("burn_damage", new Key("Damage per second while burning.", 0, 10000)),
            Map.entry("burn_ticks", new Key("Ticks a target keeps burning.", 0, 12000)),
            Map.entry("charge_ticks", new Key("Ticks it charges before each shot.", 0, 12000)),
            Map.entry("climb_ticks", new Key("Ticks it climbs straight up once its engine lights (slow, then faster and faster).", 1, 1200)),
            Map.entry("cone_angle", new Key("Half-angle of its cone in degrees.", 0, 180)),
            Map.entry("cruise_speed", new Key("Top speed in blocks per tick.", 0.01, 100)),
            Map.entry("death_damage", new Key("Damage a spider's burst deals when it dies.", 0, 10000)),
            Map.entry("death_radius", new Key("Reach of a dying spider's burst in blocks.", 0, 16)),
            Map.entry("deflect_charges", new Key("Enemy projectiles it can deflect at once (0 = it deflects none).", 0, 256)),
            Map.entry("deflect_radius", new Key("How close in blocks an enemy projectile gets before it is deflected.", 0, 64)),
            Map.entry("deflect_recharge", new Key("Ticks until it can deflect one more.", 0.05, 12000)),
            Map.entry("dive_ticks", new Key("Ticks it dives straight down.", 1, 1200)),
            Map.entry("hang_ticks", new Key("Ticks it waits out of sight at the top before it dives.", 0, 1200)),
            Map.entry("heavy_push", new Key("Share of repulsorHeavyMobPush (bastion-common.toml) that heavy mobs get from it; 0 = it cannot move them.", 0, 10)),
            Map.entry("hold_ticks", new Key("Ticks it waits over its silo before its engine lights.", 0, 1200)),
            Map.entry("drag", new Key("Share of its speed an arrow keeps each tick in the air (vanilla arrows 0.99; below 1).", 0.5, 0.999)),
            Map.entry("drone_ammo", new Key("Bullets a drone carries (refilled when it docks and relaunches).", 1, 10000)),
            Map.entry("drone_health", new Key("A drone's HP.", 1, 10000)),
            Map.entry("drone_speed", new Key("A drone's flying speed in blocks per tick.", 0.01, 4)),
            Map.entry("drones_per_wave", new Key("Drones in one wave.", 1, 64)),
            Map.entry("energy_capacity", new Key("FE the turret's capacitor holds.", 0, 3000000)),
            Map.entry("energy_per_deflect", new Key("FE for each projectile it deflects.", 0, 10000000)),
            Map.entry("energy_per_drone", new Key("FE for each new drone (with a Hive Drone item).", 0, 10000000)),
            Map.entry("energy_per_shot", new Key("FE per shot.", 0, 10000000)),
            Map.entry("falloff_end", new Key("Distance in blocks where pellet damage bottoms out.", 0, 256)),
            Map.entry("falloff_min", new Key("Share of pellet damage left at falloff_end (0 to 1).", 0, 1)),
            Map.entry("falloff_start", new Key("Distance in blocks where pellet damage starts to drop.", 0, 256)),
            Map.entry("field_damage", new Key("Damage the ion core deals to each other target around it.", 0, 10000)),
            Map.entry("field_radius", new Key("Reach of the ion core in blocks.", 0, 64)),
            Map.entry("field_jumps", new Key("How often the ion core's field jumps on to targets it has not hit.", 0, 16)),
            Map.entry("jump_delay", new Key("Ticks until it jumps.", 1, 200)),
            Map.entry("max_links", new Key("Most targets its beam jumps on to from the one it hits.", 0, 60)),
            Map.entry("link_radius", new Key("How far round that one it looks for them, in blocks.", 0, 32)),
            Map.entry("link_damage", new Key("Damage to each of them (damage is the first one's).", 0, 10000)),
            Map.entry("web_ticks", new Key("Ticks they stay tied; then they blow up one after another.", 1, 12000)),
            Map.entry("web_share", new Key("Share of any damage to one of them that the others take too (0.4 = 40 %).", 0, 1)),
            Map.entry("web_slow", new Key("How much slower the tied ones and those between them walk (0.5 = half as fast).", 0, 1)),
            Map.entry("zone_damage", new Key("Damage of each pulse to other targets between the threads.", 0, 10000)),
            Map.entry("zone_interval", new Key("Ticks between those pulses.", 1, 200)),
            Map.entry("zone_reach", new Key("How close to a thread counts as between them, in blocks.", 0, 16)),
            Map.entry("chain_interval", new Key("Ticks between the blasts when a web's time is up.", 1, 200)),
            Map.entry("field_ticks", new Key("Ticks the ion core's beams stay visible.", 0, 200)),
            Map.entry("fire_ticks", new Key("Ticks a fire patch burns.", 0, 12000)),
            Map.entry("fuel_ticks", new Key("Ticks of flight before its fuel runs out.", 0, 12000)),
            Map.entry("glow_ticks", new Key("Ticks of Glowing a spectral arrow gives its target.", 0, 1200)),
            Map.entry("gravity", new Key("Shell or arrow gravity in blocks per tick per tick.", 0.001, 1)),
            Map.entry("capsule_damage", new Key("Damage to the creature a capsule comes down on (it alone, no area).", 0, 10000)),
            Map.entry("self_destruct_ticks", new Key("Ticks a spider with nothing to hunt waits before it bursts (it waits again once it sees one).", 1, 12000)),
            Map.entry("leap_range", new Key("Farthest a spider leaps at its prey (and, at 0 HP, at the nearest enemy to burst on it), in blocks.", 0, 32)),
            Map.entry("leap_ticks", new Key("Ticks a spider's leap takes in the air (fewer = faster).", 2, 40)),
            Map.entry("leap_cooldown", new Key("Ticks between a spider's leaps.", 0, 1200)),
            Map.entry("headshot_multiplier", new Key("Damage multiplier on a headshot.", 0, 100)),
            Map.entry("homing_delay", new Key("Ticks after launch before it starts steering.", 0, 200)),
            Map.entry("hot_spread", new Key("Spread in degrees while hot.", 0, 90)),
            Map.entry("hot_spread_threshold", new Key("Share of max heat (0 to 1) above which hot_spread applies.", 0, 1)),
            Map.entry("execute_multiplier", new Key("Damage multiplier of an Executioner Rifle hit on a target under execute_threshold.", 0, 100)),
            Map.entry("dummy_min_height", new Key("Blocks above the turret a target dummy must hang before it shoots it.", 0, 256)),
            Map.entry("execute_threshold", new Key("Share of max health (0 to 1) under which an Executioner Rifle hit executes.", 0, 1)),
            Map.entry("idle_ticks", new Key("Ticks a drone flies with nothing to shoot before it heads home.", 1, 12000)),
            Map.entry("kamikaze_damage", new Key("Damage of a drone's kamikaze burst.", 0, 10000)),
            Map.entry("kamikaze_health", new Key("Share of its HP (0 to 1) below which a drone dives kamikaze.", 0, 1)),
            Map.entry("kamikaze_radius", new Key("Reach of a kamikaze burst in blocks.", 0, 16)),
            Map.entry("knockback", new Key("Knockback strength (Repulsors: about how many blocks a target at the edge of their reach is thrown, +1 block per block closer).", 0, 100)),
            Map.entry("launch_speed", new Key("Speed out of the tube in blocks per tick.", 0.01, 100)),
            Map.entry("lead_accuracy", new Key("How well it aims ahead of moving targets (0 = not at all, 1 = perfectly).", 0, 1)),
            Map.entry("lift", new Key("Upward push.", 0, 10)),
            Map.entry("max_input", new Key("Most FE it takes in per transfer.", 0, 10000000)),
            Map.entry("max_targets", new Key("Most targets one burst pushes.", 1, 1024)),
            Map.entry("min_range", new Key("Closest distance in blocks it fires at.", 0, 256)),
            Map.entry("min_spin_to_fire", new Key("Barrel spin (0 to 1) needed before it fires.", 0, 1)),
            Map.entry("open_ticks", new Key("Least ticks from landing to hatching; it also waits until it lies still, at most 80 more (0 = opens where it lands).", 0, 1200)),
            Map.entry("orb_speed", new Key("Plasma ball speed in blocks per tick.", 0.01, 100)),
            Map.entry("patch_radius", new Key("Radius of the fire it leaves in blocks.", 0, 16)),
            Map.entry("patrol_radius", new Key("Blocks round the carrier its drones patrol (they circle at half of it).", 1, 256)),
            Map.entry("pellets", new Key("Pellets per shot.", 1, 64)),
            Map.entry("precision_lock_multiplier", new Key("Damage multiplier of the shot after holding a target for precision_lock_ticks.", 0, 100)),
            Map.entry("precision_lock_ticks", new Key("Ticks on one target before the precision shot.", 0, 12000)),
            Map.entry("reload_energy", new Key("FE to refill and relaunch a docked drone.", 0, 10000000)),
            Map.entry("reload_ticks", new Key("Ticks to reload one tube.", 1, 12000)),
            Map.entry("ring_radius", new Key("Radius in blocks of the ring the volley lands on around the target.", 0, 16)),
            Map.entry("rockets", new Key("Rockets per volley; it holds fire until it has that many.", 1, 16)),
            Map.entry("split_height", new Key("Blocks above its target a rocket splits at (less under a roof).", 1, 64)),
            Map.entry("min_split_height", new Key("Least height above a target its rockets may split at (they split a block under a roof); lower than that, it does not fire there.", 1, 64)),
            Map.entry("spread_radius", new Key("Radius in blocks the bomblets cover from split_height (less when they split lower).", 0, 32)),
            Map.entry("rocket_speed", new Key("Rocket speed in blocks per tick.", 0.01, 100)),
            Map.entry("salvo_interval", new Key("Salvo mode: ticks between the rounds of a salvo (0 = all at once).", 0, 200)),
            Map.entry("salvo_reload_interval", new Key("Salvo mode: ticks to reload each tube (lower = faster; single mode uses fire_interval).", 1, 12000)),
            Map.entry("shrapnel_damage", new Key("Damage of each pulse of the shrapnel a blast leaves on the ground.", 0, 1000)),
            Map.entry("shrapnel_pulse_ticks", new Key("Ticks between the shrapnel's pulses.", 1, 200)),
            Map.entry("shrapnel_ticks", new Key("Ticks the shrapnel a blast leaves lies on the ground, as wide as the blast (0 = none).", 0, 1200)),
            Map.entry("shell_speed", new Key("Shell or arrow launch speed in blocks per tick.", 0.01, 100)),
            Map.entry("sweep_ticks", new Key("Ticks a Laser Scythe beam sweeps.", 1, 200)),
            Map.entry("sweep_arc", new Key("Full width of a Laser Scythe sweep, in degrees.", 0, 180)),
            Map.entry("sweep_max_hits", new Key("Most hits one Laser Scythe sweep gives one target (one a tick the beam touches it).", 1, 200)),
            Map.entry("shock_damage", new Key("Share of its base damage (0.5 = half) that the wave round each target deals to others near it (0 = it only throws them).", 0, 100)),
            Map.entry("shock_knockback", new Key("How hard the impact's shockwave throws mobs.", 0, 100)),
            Map.entry("shock_radius", new Key("Reach of the impact's shockwave in blocks.", 0, 64)),
            Map.entry("shot_interval", new Key("Ticks between a drone's shots.", 1, 1200)),
            Map.entry("shot_range", new Key("Blocks a drone shoots (and looks for prey).", 1, 128)),
            Map.entry("slowness_amplifier", new Key("Level of the Slowness its hits apply (0 = Slowness I).", 0, 10)),
            Map.entry("slowness_ticks", new Key("Ticks of Slowness per hit.", 0, 12000)),
            Map.entry("slug_speed", new Key("Slug speed in blocks per tick.", 0.01, 100)),
            Map.entry("spider_health", new Key("A spider's HP.", 1, 10000)),
            Map.entry("spider_sight", new Key("Blocks a spider looks for prey.", 1, 64)),
            Map.entry("spider_speed", new Key("A spider's movement speed (a zombie is 0.23).", 0.01, 2)),
            Map.entry("spin_down_ticks", new Key("Ticks the barrels take to spin down.", 1, 12000)),
            Map.entry("spin_up_ticks", new Key("Ticks the barrels take to spin up.", 1, 12000)),
            Map.entry("splash_damage", new Key("Splash damage to targets around the impact.", 0, 10000)),
            Map.entry("meltdown_damage", new Key("Damage of a Plasma Meltdown to everyone it reaches.", 0, 10000)),
            Map.entry("meltdown_radius", new Key("Reach of a Plasma Meltdown in blocks.", 0, 16)),
            Map.entry("meltdown_delay", new Key("Ticks between a target being hot enough and its Meltdown.", 0, 200)),
            Map.entry("meltdown_spread_stacks", new Key("Stacks of Superheated a Meltdown passes on.", 0, 8)),
            Map.entry("meltdown_spread_targets", new Key("How many of the nearest targets it passes them on to.", 0, 64)),
            Map.entry("meltdown_death_stacks", new Key("Stacks from which a target it kills bursts too.", 1, 9)),
            Map.entry("molten_ticks", new Key("Ticks a target stays molten after its Meltdown (full effect, no new stacks). Keep it well over meltdown_delay: this is what ends a chain.", 10, 1200)),
            Map.entry("superheat_cap", new Key("Most stacks of Superheated its hits build up (each hit adds one; 0 = none).", 0, 8)),
            Map.entry("superheat_slows", new Key("1 = its stacks also slow the target, 0 = they do not.", 0, 1)),
            Map.entry("pull_radius", new Key("How far in blocks its ball pulls targets in before it bursts.", 0, 16)),
            Map.entry("pull_ticks", new Key("Ticks it pulls them before it bursts (0 = it bursts at once).", 0, 200)),
            Map.entry("slam_damage", new Key("Damage to each pulled target that runs into another one (0 = none).", 0, 10000)),
            Map.entry("sear_damage", new Key("Damage per second of the searing its blast leaves, through armor.", 0, 10000)),
            Map.entry("sear_ticks", new Key("Ticks the searing lasts; it also slows by 30 % (0 = none).", 0, 12000)),
            Map.entry("sear_strips_armor", new Key("1 = a seared target has no armor, 0 = it keeps it.", 0, 1)),
            Map.entry("shells", new Key("Shells per volley.", 1, 16)),
            Map.entry("shell_interval", new Key("Ticks between the shells of a volley.", 1, 200)),
            Map.entry("storm_ticks", new Key("Ticks its fire tornado lives.", 1, 1200)),
            Map.entry("storm_speed", new Key("Speed of its fire tornado in blocks per tick.", 0, 2)),
            Map.entry("storm_radius", new Key("Radius in blocks in which its fire tornado hurts and throws.", 0.5, 16)),
            Map.entry("storm_seek", new Key("How far its fire tornado looks for the next target in blocks.", 0, 64)),
            Map.entry("storm_pulse_ticks", new Key("Ticks between hits of its fire tornado.", 1, 200)),
            Map.entry("storm_damage", new Key("Damage of each hit of its fire tornado.", 0, 10000)),
            Map.entry("throw_height", new Key("How high its fire tornado throws the lightest mobs in blocks (heavier ones less).", 0, 64)),
            Map.entry("shards", new Key("Plasma fragments its supernova throws out.", 0, 32)),
            Map.entry("shard_damage", new Key("Damage of each fragment's burst.", 0, 10000)),
            Map.entry("shard_radius", new Key("Reach of each fragment's burst in blocks.", 0, 16)),
            Map.entry("shard_spread", new Key("How far from the supernova the fragments land, in blocks.", 0, 32)),
            Map.entry("pool_radius", new Key("Radius in blocks of the burning plasma each fragment leaves on the ground.", 0, 16)),
            Map.entry("pool_ticks", new Key("Ticks that plasma burns.", 1, 12000)),
            Map.entry("pool_pulse_ticks", new Key("Ticks between its pulses.", 1, 200)),
            Map.entry("pool_damage", new Key("Damage of each pulse.", 0, 10000)),
            Map.entry("splash_radius", new Key("Splash radius in blocks.", 0, 64)),
            Map.entry("stuck_ticks", new Key("Ticks an arrow stays stuck in a block before it vanishes (vanilla's 1200 at most).", 0, 1200)),
            Map.entry("mark_bonus", new Key("Hunter's Mark: how much more every other turret hurts what it hit (0.25 = 25 %; 0 = no mark).", 0, 10)),
            Map.entry("mark_ticks", new Key("Ticks a Hunter's Mark lasts after the last hit.", 0, 12000)),
            Map.entry("turns", new Key("How often its bullet turns to another target.", 0, 64)),
            Map.entry("turn_radius", new Key("How far from a target it hit the bullet looks for the next, in blocks.", 0, 64)),
            Map.entry("turn_bonus", new Key("How much harder each hit after a turn is than the one before, as a share of damage.", 0, 10)),
            Map.entry("turn_bonus_max", new Key("The most turn_bonus adds up to, as a share of damage.", 0, 100)),
            Map.entry("turn_flight_speed", new Key("Speed after a turn in blocks per tick (a turn takes 3 ticks at least).", 0.1, 100)),
            Map.entry("turn_rate", new Key("Degrees it can turn per tick while homing.", 0, 180)),
            Map.entry("unit_cap", new Key("Most spiders (and unopened capsules' spiders) one turret has out; it waits at the cap.", 1, 256)),
            Map.entry("units_per_capsule", new Key("Spiders in one capsule.", 1, 64)));

    /** A stat's description where it means something else on that weapon ("weapon.key"). */
    private static final Map<String, String> WORDING = Map.ofEntries(
            Map.entry("mortar_mk2.fire_interval", "Ticks from one volley to the next (lower = faster)."),
            Map.entry("mortar_mk2.ammo_per_shot", "Ammo items each shell of a volley uses."),
            Map.entry("ion_resonator.damage", "Damage to the target its beam hits (link_damage to the others)."),
            Map.entry("ion_resonator.fire_interval", "Ticks from one shot to the next, charge_ticks aside (lower = faster)."),
            Map.entry("ion_resonator.blast_damage", "Damage of the blast when a tied target dies or its time is up."),
            Map.entry("ion_resonator.stun_ticks", "Ticks such a blast stuns for (bosses never; 0 = no stun)."),
            Map.entry("harbinger.max_targets", "Most targets a volley spreads over."),
            Map.entry("harbinger.fire_interval", "Ticks from one volley to the next, the lids' charge_ticks aside (lower = faster)."),
            Map.entry("harbinger.ammo_per_shot", "Ammo items a whole volley uses."),
            Map.entry("harbinger.charge_ticks", "Ticks its lids take to open before a volley."),
            Map.entry("railgun_mk2.boss_multiplier", "Damage multiplier against bosses and everything over giant_health."),
            Map.entry("oblivion.boss_multiplier", "Damage multiplier against bosses and everything over giant_health, before it grows with their max health."),
            Map.entry("firestorm.damage", "Damage of its shell's blast at the centre (half at the edge)."),
            Map.entry("cluster_battery.damage", "Blast damage of each bomblet at its centre."),
            Map.entry("cluster_battery.ammo_per_shot", "Ammo items the first rocket of a volley uses (the others use one each)."),
            Map.entry("hive_carrier.damage", "Damage per drone bullet."),
            Map.entry("hive_carrier.fire_interval", "Ticks between drone waves (lower = more often)."),
            Map.entry("hive_carrier.range", "Blocks round the carrier a target must be for it to send drones."),
            Map.entry("hive_carrier.unit_cap", "Most drones one carrier has (docked and flying); it waits at the cap."),
            Map.entry("brood_cannon.damage", "Damage of a spider's bite."),
            Map.entry("brood_cannon.fire_interval", "Ticks between capsules (lower = faster)."),
            Map.entry("javelin.damage", "Blast damage at the centre (blast_edge_damage at the edge)."),
            Map.entry("laser_scythe.damage", "Damage each tick the beam touches a target (at most sweep_max_hits a sweep)."),
            Map.entry("skyguard.damage", "Damage of one pod's bullet."),
            Map.entry("skyguard.fire_interval", "Ticks between one pod's shots (each of the three pods fires on its own)."));

    public static final ForgeConfigSpec SPEC;
    private static final Map<String, Map<String, Setting>> VALUES = new LinkedHashMap<>();

    /** A key in the file and the mod's own value for it (a number equal to that overrides nothing). */
    private record Setting(ForgeConfigSpec.ConfigValue<Object> value, float modValue) {
    }

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        for (String weapon : WEAPONS) {
            WeaponData data = builtIn(weapon);
            List<String> comment = new ArrayList<>();
            if (weapon.equals(WEAPONS.get(0))) comment.addAll(List.of(HEADER));
            comment.add(NAMES.get(weapon));
            b.comment(comment.toArray(String[]::new)).push(weapon);
            Map<String, Setting> values = new LinkedHashMap<>();
            for (String key : keys(data)) {
                Key spec = key(key);
                double modValue = builtInValue(data, key);
                String description = WORDING.getOrDefault(weapon + "." + key, spec.description());
                values.put(key, new Setting(b.comment(description + " Default " + format(modValue) + ", allowed " + format(spec.min()) + " ~ "
                        + format(spec.max())).define(key, number(modValue), spec::accepts), (float) modValue));
            }
            VALUES.put(weapon, values);
            b.pop();
        }
        SPEC = b.build();
    }

    private TurretStatsConfig() {
    }

    /** The mod's own JSON for {@code weapon}, read from the jar (never a datapack's). */
    public static WeaponData builtIn(String weapon) {
        String path = "/data/" + Bastion.MOD_ID + "/turret_weapons/" + weapon + ".json";
        try (InputStream in = TurretStatsConfig.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing built-in turret weapon " + path);
            JsonElement json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return WeaponData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(false, error -> {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A weapon's keys in file order: the common stats it reads, then its params alphabetically. */
    public static List<String> keys(WeaponData data) {
        List<String> keys = new ArrayList<>(COMMON.keySet().stream().filter(key -> reads(data, key)).toList());
        data.params().keySet().stream().sorted().forEach(keys::add);
        return keys;
    }

    /**
     * Whether the weapon reads a common stat (user 2026-10-28: list only those, the file had grown too long to search). What
     * its own JSON leaves at 0 it never reads (spread, damage, ammo items, sweep, heat); a weapon that never turns has no
     * use for aim or pitch, nor a fixed barrel for pitch.
     */
    private static boolean reads(WeaponData d, String key) {
        return switch (key) {
            case "damage" -> d.damage() > 0;
            case "spread" -> d.spread() > 0;
            case "ammo_per_shot" -> d.ammoPerShot() > 0;
            case "turn_speed", "aim_tolerance", "aim_lock_ticks" -> d.aim().turnSpeed() > 0;
            case "min_pitch", "max_pitch" -> d.aim().turnSpeed() > 0 && !d.aim().fixedPitch();
            case "sweep_tolerance" -> d.aim().sweepTolerance() > 0;
            case "heat_per_shot", "heat_dissipation_per_second", "max_heat", "overheat_ticks" -> d.heat().perShot() > 0;
            default -> true;
        };
    }

    /**
     * The numbers changed for {@code weapon} (keys at the mod's value are absent). Empty while the file isn't loaded yet,
     * so the JSON stands as it is.
     */
    public static Map<String, Double> overrides(String weapon) {
        Map<String, Setting> values = VALUES.get(weapon);
        if (values == null || !SPEC.isLoaded()) return Map.of();
        Map<String, Double> set = new HashMap<>();
        values.forEach((key, setting) -> {
            if (setting.value().get() instanceof Number n && (float) n.doubleValue() != setting.modValue()) set.put(key, n.doubleValue());
        });
        return set;
    }

    /**
     * Forge saw the file change (mod bus, its file-watcher thread): rebuild on the server thread. Without a running server
     * (a client on someone else's server) there is nothing to do: that server's file counts and its numbers arrive by packet.
     */
    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != SPEC) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(TurretStatsConfig::reloaded);
    }

    /** Rebuilds the effective weapons and sends them to every player; turrets use them from their next tick. */
    public static void reloaded() {
        WeaponDataLoader.rebuild();
        BastionNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), WeaponDataSync.current());
        Bastion.LOGGER.info("Reloaded {}", FILE);
    }

    private static Key key(String name) {
        Key key = COMMON.containsKey(name) ? COMMON.get(name) : PARAMS.get(name);
        if (key == null) throw new IllegalStateException("TurretStatsConfig.PARAMS has no entry for weapon param " + name);
        return key;
    }

    private static double builtInValue(WeaponData d, String key) {
        return switch (key) {
            case "range" -> d.range();
            case "fire_interval" -> d.fireInterval();
            case "damage" -> d.damage();
            case "spread" -> d.spread();
            case "ammo_per_shot" -> d.ammoPerShot();
            case "turn_speed" -> d.aim().turnSpeed();
            case "aim_tolerance" -> d.aim().tolerance();
            case "aim_lock_ticks" -> d.aim().lockTicks();
            case "min_pitch" -> d.aim().minPitch();
            case "max_pitch" -> d.aim().maxPitch();
            case "sweep_tolerance" -> d.aim().sweepTolerance();
            case "heat_per_shot" -> d.heat().perShot();
            case "heat_dissipation_per_second" -> d.heat().dissipationPerSecond();
            case "max_heat" -> d.heat().max();
            case "overheat_ticks" -> d.heat().overheatTicks();
            default -> d.param(key);
        };
    }

    /** 24 -> "24", 1.6667 -> "1.6667", 10000000 -> "10000000" (floats from the JSON print as written). */
    private static String format(double value) {
        return new BigDecimal(Float.toString((float) value)).stripTrailingZeros().toPlainString();
    }

    /** The file's value for {@code value}: 24 as an int (written "24", not "24.0"), 1.6667 as the double the JSON wrote. */
    private static Object number(double value) {
        BigDecimal exact = new BigDecimal(format(value));
        return exact.scale() <= 0 ? (Object) exact.intValueExact() : (Object) exact.doubleValue();
    }

    private static <V> Map<String, V> ordered(Object... pairs) {
        Map<String, V> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            @SuppressWarnings("unchecked") V value = (V) pairs[i + 1];
            map.put((String) pairs[i], value);
        }
        return java.util.Collections.unmodifiableMap(map);
    }
}