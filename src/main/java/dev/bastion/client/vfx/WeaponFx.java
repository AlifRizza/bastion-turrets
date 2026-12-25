package dev.bastion.client.vfx;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.Map;

/**
 * Client look and sound of each weapon type (PLAN 7.1-7.3): presets, tracer shape, recoil kick, casing and
 * sounds. Colours come from the weapon JSON's energy_color.
 *
 * @param tracerSpeed blocks per tick of the visual bullet; the tracer takes 2-4 ticks to arrive (PLAN 5.3)
 * @param recoilKick  impulse on the pitch recoil spring, degrees per second
 * @param casing      eject a casing per shot from eject_0
 * @param pump        play the pump clip after each shot and eject a big shell mid-pump (Shotgun)
 */
public record WeaponFx(VfxPreset muzzle, VfxPreset impact, VfxPreset lockImpact, float tracerWidth, float tracerSpeed,
                       float recoilKick, boolean casing, boolean pump, RegistryObject<SoundEvent> fire, RegistryObject<SoundEvent> fireTail) {
    public static final WeaponFx GUN = new WeaponFx(VfxPresets.GUN_MUZZLE, VfxPresets.GUN_IMPACT, VfxPresets.GUN_LOCK_IMPACT,
            0.075f, 12f, 55f, true, false, BastionSounds.GUN_FIRE, BastionSounds.GUN_FIRE_TAIL);
    /** Executioner (0.6.0): the Gun's muzzle and lock impact on a thicker, faster tracer and a harder kick; an execute hit's red burst and thud come as their own event (ClientPacketHandler, EXECUTE). */
    public static final WeaponFx EXECUTIONER = new WeaponFx(VfxPresets.GUN_MUZZLE, VfxPresets.GUN_IMPACT, VfxPresets.GUN_LOCK_IMPACT,
            0.11f, 14f, 75f, true, false, BastionSounds.EXECUTIONER_FIRE, BastionSounds.EXECUTIONER_FIRE_TAIL);
    public static final WeaponFx MACHINE_GUN = new WeaponFx(VfxPresets.MG_MUZZLE, VfxPresets.MG_IMPACT, VfxPresets.MG_IMPACT,
            0.05f, 10f, 14f, true, false, BastionSounds.MACHINE_GUN_FIRE, BastionSounds.MACHINE_GUN_FIRE_TAIL);
    /** Autocannon (0.6.0): the Gun's heavier muzzle flash and impact on a thick, slower tracer, and a hard kick. */
    public static final WeaponFx AUTOCANNON = new WeaponFx(VfxPresets.GUN_MUZZLE, VfxPresets.GUN_IMPACT, VfxPresets.GUN_IMPACT,
            0.1f, 8f, 40f, true, false, BastionSounds.AUTOCANNON_FIRE, BastionSounds.AUTOCANNON_FIRE_TAIL);
    public static final WeaponFx SHOTGUN = new WeaponFx(VfxPresets.SG_MUZZLE, VfxPresets.SG_PELLET_IMPACT, VfxPresets.SG_PELLET_IMPACT,
            0.04f, 6f, 120f, false, true, BastionSounds.SHOTGUN_FIRE, BastionSounds.SHOTGUN_FIRE_TAIL);

    /** Flak Cannon (0.6.0 explosive buckshot): the Shotgun's muzzle blast, thin pellet tracers, a small blast where each stops. */
    public static final WeaponFx FLAK_CANNON = new WeaponFx(VfxPresets.SG_MUZZLE, VfxPresets.FLAK_PELLET_BLAST, VfxPresets.FLAK_PELLET_BLAST,
            0.06f, 4f, 70f, true, false, BastionSounds.FLAK_FIRE, BastionSounds.FLAK_FIRE);
    /**
     * Anti-Air (0.6.0): the Gun's muzzle flash and impact; its rounds fly as heavy glowing bolts (TurretFireEffects: a ball
     * head and a ribbon one tick of travel long, 0.16 wide: twice the Gun's tracer, user 23:00), not as the Gun's thin tracer.
     */
    public static final WeaponFx ANTI_AIR = new WeaponFx(VfxPresets.GUN_MUZZLE, VfxPresets.GUN_IMPACT, VfxPresets.GUN_IMPACT,
            0.16f, 9f, 25f, true, false, BastionSounds.ANTI_AIR_FIRE, BastionSounds.ANTI_AIR_FIRE_TAIL);
    /** Skyguard (0.6.0 batch 4): the Anti-Air's bolts and flash from each pod; no kick on the radar (the pods recoil, fire_i). */
    public static final WeaponFx SKYGUARD = new WeaponFx(VfxPresets.GUN_MUZZLE, VfxPresets.GUN_IMPACT, VfxPresets.GUN_IMPACT,
            0.16f, 9f, 0f, true, false, BastionSounds.SKYGUARD_FIRE, BastionSounds.SKYGUARD_FIRE_TAIL);
    public static final WeaponFx SNIPER = new WeaponFx(VfxPresets.SNIPER_MUZZLE, VfxPresets.SNIPER_IMPACT, VfxPresets.SNIPER_IMPACT,
            0.11f, 32f, 95f, true, false, BastionSounds.SNIPER_FIRE, BastionSounds.SNIPER_FIRE_TAIL);
    /** Its bullet flies as a bolt with a long ribbon, then turns from target to target (RicochetEffects). */
    public static final WeaponFx REAPER = new WeaponFx(VfxPresets.REAPER_MUZZLE, VfxPresets.REAPER_IMPACT, VfxPresets.REAPER_IMPACT,
            0.15f, 12f, 70f, true, false, BastionSounds.REAPER_FIRE, BastionSounds.REAPER_FIRE_TAIL);
    /** No tracer: the rocket is a real entity with its own renderer and trail (RocketEffects). */
    public static final WeaponFx ROCKET_LAUNCHER = new WeaponFx(VfxPresets.ROCKET_LAUNCH, v -> {}, v -> {},
            0, 1f, 70f, false, false, BastionSounds.ROCKET_LAUNCH, BastionSounds.ROCKET_LAUNCH_TAIL);

    /** The line itself comes as a RailBeamEvent (OblivionEffects); the heaviest kick of all. */
    public static final WeaponFx OBLIVION = new WeaponFx(v -> {}, v -> {}, v -> {},
            0, 1f, 170f, false, false, BastionSounds.OBLIVION_FIRE, BastionSounds.OBLIVION_FIRE_TAIL);

    /** Forty-eight missiles, one event: each flashes as it leaves its cell (SwarmEffects). */
    public static final WeaponFx HARBINGER = new WeaponFx(v -> {}, v -> {}, v -> {},
            0, 1f, 0f, false, false, BastionSounds.HARBINGER_LAUNCH, BastionSounds.HARBINGER_LAUNCH_TAIL);

    /** Four rockets at once, one event (ClusterEffects). */
    public static final WeaponFx CLUSTER_BATTERY = new WeaponFx(VfxPresets.CLUSTER_LAUNCH, v -> {}, v -> {},
            0, 1f, 25f, false, false, BastionSounds.CLUSTER_FIRE, BastionSounds.CLUSTER_TAIL);

    public static final WeaponFx MISSILE_LAUNCHER = new WeaponFx(VfxPresets.MISSILE_LAUNCH, v -> {}, v -> {},
            0, 1f, 12f, false, false, BastionSounds.MISSILE_LAUNCH, BastionSounds.ROCKET_LAUNCH_TAIL);

    /** Lightning bolts instead of tracers (TeslaEffects); a coil has no recoil. */
    public static final WeaponFx TESLA = new WeaponFx(VfxPresets.TESLA_DISCHARGE, VfxPresets.TESLA_IMPACT, VfxPresets.TESLA_IMPACT,
            0.07f, 1f, 0f, false, false, BastionSounds.TESLA_ZAP, BastionSounds.TESLA_ZAP_TAIL);
    /** The ion signal into the sky (ThunderEffects); the strikes come as their own events. */
    public static final WeaponFx THUNDERHEAD = new WeaponFx(VfxPresets.TESLA_DISCHARGE, VfxPresets.TESLA_IMPACT, VfxPresets.TESLA_IMPACT,
            0f, 1f, 0f, false, false, BastionSounds.THUNDERHEAD_STRIKE, BastionSounds.THUNDERHEAD_STRIKE_TAIL);
    /** A flame stream instead of tracers (FlameEffects); the roar is a loop (ClientTurret), the fire sound starts a burst. */
    public static final WeaponFx FLAMETHROWER = new WeaponFx(VfxPresets.FLAME_STREAM, VfxPresets.FLAME_SPLASH, VfxPresets.FLAME_SPLASH,
            0, 1f, 2f, false, false, BastionSounds.FLAMETHROWER_IGNITE, BastionSounds.FLAMETHROWER_IGNITE);
    /** Blue Inferno (0.6.0): the Flamethrower's stream in its own colour (blue_inferno.json), with its own deeper roar. */
    public static final WeaponFx BLUE_INFERNO = new WeaponFx(VfxPresets.FLAME_STREAM, VfxPresets.FLAME_SPLASH, VfxPresets.FLAME_SPLASH,
            0, 1f, 2f, false, false, BastionSounds.BLUE_INFERNO_IGNITE, BastionSounds.BLUE_INFERNO_IGNITE);

    /** Laser Scythe (0.6.0): its beam burns a sweep, one event a tick (LaserEffects.sweep); a slight shiver, not a kick. */
    public static final WeaponFx LASER_SCYTHE = new WeaponFx(VfxPresets.LASER_MUZZLE, VfxPresets.LASER_IMPACT, VfxPresets.LASER_IMPACT,
            0.13f, 1f, 2f, false, false, BastionSounds.LASER_SCYTHE_SWEEP, BastionSounds.LASER_FIRE_TAIL);

    /** A beam instead of a tracer (LaserEffects); a heavy kick. */
    public static final WeaponFx LASER_RIFLE = new WeaponFx(VfxPresets.LASER_MUZZLE, VfxPresets.LASER_IMPACT, VfxPresets.LASER_IMPACT,
            0.13f, 1f, 80f, false, false, BastionSounds.LASER_FIRE, BastionSounds.LASER_FIRE_TAIL);

    /** A slug, rings and an ion trail (RailgunEffects); the heaviest kick of all. */
    public static final WeaponFx RAILGUN = new WeaponFx(VfxPresets.RAIL_MUZZLE, VfxPresets.RAIL_IMPACT, VfxPresets.RAIL_IMPACT,
            0.2f, 1f, 140f, false, false, BastionSounds.RAILGUN_FIRE, BastionSounds.RAILGUN_FIRE_TAIL);

    /** No tracer: the shell is a real entity (RocketEffects); the barrel slams down. */
    public static final WeaponFx MORTAR = new WeaponFx(VfxPresets.MORTAR_LAUNCH, v -> {}, v -> {},
            0, 1f, 40f, false, false, BastionSounds.MORTAR_FIRE, BastionSounds.MORTAR_FIRE_TAIL);

    /** A howitzer: a blast of fire and smoke out of the bell; the clip slides the barrel back, the spring adds little. */
    public static final WeaponFx FIRESTORM = new WeaponFx(VfxPresets.FIRESTORM_LAUNCH, v -> {}, v -> {},
            0, 1f, 60f, false, false, BastionSounds.FIRESTORM_FIRE, BastionSounds.FIRESTORM_FIRE_TAIL);

    /** A wave of rings instead of tracers (RepulsorEffects); the horn kicks back. */
    public static final WeaponFx REPULSOR = new WeaponFx(VfxPresets.REPULSOR_MUZZLE, VfxPresets.REPULSOR_HIT, VfxPresets.REPULSOR_HIT,
            0, 1f, 60f, false, false, BastionSounds.REPULSOR_PUSH, BastionSounds.REPULSOR_PUSH_TAIL);

    /** A dome of force around the turret (RepulsorEffects); it never turns, so no recoil. */
    public static final WeaponFx REPULSOR_DOME = new WeaponFx(VfxPresets.DOME_BURST, VfxPresets.REPULSOR_HIT, VfxPresets.REPULSOR_HIT,
            0, 1f, 0f, false, false, BastionSounds.DOME_BURST, BastionSounds.DOME_BURST_TAIL);

    /** A blue streak to where the bolt stops, then the ion core's beams (IonEffects). */
    public static final WeaponFx ION_RIFLE = new WeaponFx(VfxPresets.ION_MUZZLE, VfxPresets.ION_HIT, VfxPresets.ION_HIT,
            0.4f, 1f, 50f, false, false, BastionSounds.ION_FIRE, BastionSounds.ION_FIRE);
    /** The beam out of the sphere is IonWebEffects'; a tower has no recoil. */
    public static final WeaponFx ION_RESONATOR = new WeaponFx(v -> {}, v -> {}, v -> {},
            0, 1f, 0f, false, false, BastionSounds.ION_RESONATOR_FIRE, BastionSounds.ION_RESONATOR_FIRE_TAIL);

    /** Glowing balls instead of tracers, a splash where each lands (PlasmaEffects). */
    public static final WeaponFx PLASMA_REPEATER = new WeaponFx(VfxPresets.PLASMA_MUZZLE, VfxPresets.PLASMA_HIT, VfxPresets.PLASMA_HIT,
            0.28f, 1f, 18f, false, false, BastionSounds.PLASMA_REPEATER_FIRE, BastionSounds.PLASMA_REPEATER_FIRE);

    /** The Repeater's balls from six spinning barrels, ten a second (0.6.3). */
    public static final WeaponFx HYPERION_ARRAY = new WeaponFx(VfxPresets.PLASMA_MUZZLE, VfxPresets.PLASMA_HIT, VfxPresets.PLASMA_HIT,
            0.32f, 1f, 9f, false, false, BastionSounds.HYPERION_FIRE, BastionSounds.HYPERION_FIRE);

    /** A big slow ball that implodes where it lands (PlasmaEffects, ImplosionEffects); a heavy kick. */
    public static final WeaponFx PLASMA_CANNON = new WeaponFx(VfxPresets.PLASMA_CANNON_MUZZLE, VfxPresets.PLASMA_BURST, VfxPresets.PLASMA_BURST,
            0.6f, 1f, 110f, false, false, BastionSounds.PLASMA_CANNON_FIRE, BastionSounds.PLASMA_CANNON_FIRE);

    /** The captive sun itself leaves the jaw (0.6.3); the clip kicks the whole gun, the spring adds little. */
    public static final WeaponFx SUPERNOVA_CANNON = new WeaponFx(VfxPresets.SUPERNOVA_MUZZLE, VfxPresets.PLASMA_BURST, VfxPresets.PLASMA_BURST,
            1f, 1f, 60f, false, false, BastionSounds.SUPERNOVA_FIRE, BastionSounds.SUPERNOVA_FIRE);

    /** No tracer and no recoil: a still silo cold-launches a missile that flies as an entity (JavelinEffects). */
    public static final WeaponFx JAVELIN = new WeaponFx(VfxPresets.JAVELIN_LAUNCH, v -> {}, v -> {},
            0, 1f, 0f, false, false, BastionSounds.JAVELIN_LAUNCH, BastionSounds.ROCKET_LAUNCH_TAIL);

    /** No tracer: the capsule is an entity (BroodEffects); the barrel slams back like the Mortar's. */
    public static final WeaponFx BROOD_CANNON = new WeaponFx(VfxPresets.BROOD_LAUNCH, v -> {}, v -> {},
            0, 1f, 35f, false, false, BastionSounds.BROOD_FIRE, BastionSounds.MORTAR_FIRE_TAIL);

    /** A wave of drones (entities: HiveEffects); it never moves, so no recoil. */
    public static final WeaponFx HIVE_CARRIER = new WeaponFx(VfxPresets.HIVE_LAUNCH, v -> {}, v -> {},
            0, 1f, 0f, false, false, BastionSounds.HIVE_LAUNCH, BastionSounds.HIVE_LAUNCH);

    // Early game (PLAN "Turret early game", EarlyEffects): rustic, nothing glows. The sling shots fly as lit sprites
    // (tracerWidth = their size across); the Arrow Launcher's arrows are entities, so it has no impact of its own.
    public static final WeaponFx COBBLESTONE = new WeaponFx(VfxPresets.COBBLE_MUZZLE, VfxPresets.COBBLE_IMPACT, VfxPresets.COBBLE_IMPACT,
            0.3f, 1f, 30f, false, false, BastionSounds.COBBLESTONE_FIRE, BastionSounds.COBBLESTONE_FIRE);
    public static final WeaponFx SNOWBALL = new WeaponFx(VfxPresets.SNOW_MUZZLE, VfxPresets.SNOW_IMPACT, VfxPresets.SNOW_IMPACT,
            0.28f, 1f, 6f, false, false, BastionSounds.SNOWBALL_FIRE, BastionSounds.SNOWBALL_FIRE);
    public static final WeaponFx POTATO = new WeaponFx(VfxPresets.POTATO_MUZZLE, VfxPresets.POTATO_IMPACT, VfxPresets.POTATO_IMPACT,
            0.2f, 1f, 45f, false, false, BastionSounds.POTATO_FIRE, BastionSounds.POTATO_FIRE);
    public static final WeaponFx ARROW_LAUNCHER = new WeaponFx(VfxPresets.ARROW_SNAP, v -> {}, v -> {},
            0, 1f, 10f, false, false, BastionSounds.ARROW_LAUNCHER_FIRE, BastionSounds.ARROW_LAUNCHER_FIRE);

    private static final Map<ResourceLocation, WeaponFx> BY_TYPE = Map.ofEntries(
            Map.entry(Bastion.id("gun"), GUN), Map.entry(Bastion.id("executioner"), EXECUTIONER), Map.entry(Bastion.id("machine_gun"), MACHINE_GUN), Map.entry(Bastion.id("autocannon"), AUTOCANNON), Map.entry(Bastion.id("shotgun"), SHOTGUN), Map.entry(Bastion.id("flak_cannon"), FLAK_CANNON), Map.entry(Bastion.id("anti_air"), ANTI_AIR), Map.entry(Bastion.id("skyguard"), SKYGUARD),
            Map.entry(Bastion.id("sniper"), SNIPER), Map.entry(Bastion.id("reaper"), REAPER), Map.entry(Bastion.id("rocket_launcher"), ROCKET_LAUNCHER),
            Map.entry(Bastion.id("cluster_battery"), CLUSTER_BATTERY), Map.entry(Bastion.id("missile_launcher"), MISSILE_LAUNCHER), Map.entry(Bastion.id("tesla"), TESLA), Map.entry(Bastion.id("thunderhead"), THUNDERHEAD),
            Map.entry(Bastion.id("flamethrower"), FLAMETHROWER), Map.entry(Bastion.id("blue_inferno"), BLUE_INFERNO), Map.entry(Bastion.id("laser_rifle"), LASER_RIFLE), Map.entry(Bastion.id("laser_scythe"), LASER_SCYTHE),
            Map.entry(Bastion.id("railgun"), RAILGUN), Map.entry(Bastion.id("oblivion"), OBLIVION), Map.entry(Bastion.id("harbinger"), HARBINGER), Map.entry(Bastion.id("mortar"), MORTAR), Map.entry(Bastion.id("firestorm"), FIRESTORM),
            Map.entry(Bastion.id("repulsor"), REPULSOR), Map.entry(Bastion.id("repulsor_dome"), REPULSOR_DOME),
            Map.entry(Bastion.id("ion_rifle"), ION_RIFLE), Map.entry(Bastion.id("ion_resonator"), ION_RESONATOR), Map.entry(Bastion.id("plasma_repeater"), PLASMA_REPEATER), Map.entry(Bastion.id("hyperion_array"), HYPERION_ARRAY),
            Map.entry(Bastion.id("plasma_cannon"), PLASMA_CANNON), Map.entry(Bastion.id("supernova_cannon"), SUPERNOVA_CANNON), Map.entry(Bastion.id("cobblestone"), COBBLESTONE),
            Map.entry(Bastion.id("snowball"), SNOWBALL), Map.entry(Bastion.id("potato"), POTATO),
            Map.entry(Bastion.id("arrow_launcher"), ARROW_LAUNCHER), Map.entry(Bastion.id("javelin"), JAVELIN),
            Map.entry(Bastion.id("brood_cannon"), BROOD_CANNON), Map.entry(Bastion.id("hive_carrier"), HIVE_CARRIER));

    /** An early weapon (EarlyEffects): no glow, light, casing or heat haze. */
    public boolean early() {
        return this == COBBLESTONE || this == SNOWBALL || this == POTATO || this == ARROW_LAUNCHER;
    }

    public static WeaponFx of(ResourceLocation weaponType) {
        return BY_TYPE.getOrDefault(weaponType, GUN);
    }
}