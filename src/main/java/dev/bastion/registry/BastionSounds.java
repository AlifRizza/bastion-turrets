package dev.bastion.registry;

import dev.bastion.Bastion;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Every Bastion sound (PLAN 5.7). Variants and per-file pitch live in assets/bastion/sounds.json; the files
 * are placeholders from tools/gen_sounds.py until release.
 */
public final class BastionSounds {
    public static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Bastion.MOD_ID);

    public static final RegistryObject<SoundEvent> DEBUG_PING = register("debug.ping");

    public static final RegistryObject<SoundEvent> TURRET_DEPLOY = register("turret.deploy");
    public static final RegistryObject<SoundEvent> TURRET_IDLE_HUM = register("turret.idle_hum");
    public static final RegistryObject<SoundEvent> TURRET_SERVO = register("turret.servo");
    public static final RegistryObject<SoundEvent> TURRET_DESTROYED = register("turret.destroyed");
    public static final RegistryObject<SoundEvent> TURRET_DESTROYED_LARGE = register("turret.destroyed_large");
    public static final RegistryObject<SoundEvent> TURRET_TIER_UP = register("turret.tier_up");
    public static final RegistryObject<SoundEvent> TURRET_REPAIR = register("turret.repair");

    public static final RegistryObject<SoundEvent> GUN_FIRE = register("gun.fire");
    public static final RegistryObject<SoundEvent> GUN_FIRE_TAIL = register("gun.fire_tail");
    public static final RegistryObject<SoundEvent> GUN_LOCK = register("gun.lock");
    /** Executioner (0.6.0): its shot (near / far) and the heavy thud of an execute hit. */
    public static final RegistryObject<SoundEvent> EXECUTIONER_FIRE = register("executioner.fire");
    public static final RegistryObject<SoundEvent> EXECUTIONER_FIRE_TAIL = register("executioner.fire_tail");
    public static final RegistryObject<SoundEvent> EXECUTIONER_EXECUTE = register("executioner.execute");

    public static final RegistryObject<SoundEvent> MACHINE_GUN_FIRE = register("machine_gun.fire");
    public static final RegistryObject<SoundEvent> MACHINE_GUN_FIRE_TAIL = register("machine_gun.fire_tail");
    /** Autocannon (0.6.0); until the user's own takes arrive, sounds.json plays the Machine Gun's lower and louder. */
    public static final RegistryObject<SoundEvent> AUTOCANNON_FIRE = register("autocannon.fire");
    public static final RegistryObject<SoundEvent> AUTOCANNON_FIRE_TAIL = register("autocannon.fire_tail");
    public static final RegistryObject<SoundEvent> MACHINE_GUN_SPIN_UP = register("machine_gun.spin_up");
    public static final RegistryObject<SoundEvent> MACHINE_GUN_SPIN_DOWN = register("machine_gun.spin_down");
    public static final RegistryObject<SoundEvent> MACHINE_GUN_SPIN_LOOP = register("machine_gun.spin_loop");
    public static final RegistryObject<SoundEvent> MACHINE_GUN_OVERHEAT = register("machine_gun.overheat");

    public static final RegistryObject<SoundEvent> SNIPER_CHARGE = register("sniper.charge");
    public static final RegistryObject<SoundEvent> SNIPER_FIRE = register("sniper.fire");
    public static final RegistryObject<SoundEvent> SNIPER_FIRE_TAIL = register("sniper.fire_tail");
    public static final RegistryObject<SoundEvent> REAPER_FIRE = register("reaper.fire");
    public static final RegistryObject<SoundEvent> REAPER_FIRE_TAIL = register("reaper.fire_tail");
    /** Its bullet bending towards the next target; higher with every turn. */
    public static final RegistryObject<SoundEvent> REAPER_TURN = register("reaper.turn");
    /** A Hunter's Mark snapping shut (Longshot Mk2, Reaper Marksman). */
    public static final RegistryObject<SoundEvent> REAPER_MARK = register("reaper.mark");

    public static final RegistryObject<SoundEvent> ROCKET_LAUNCH = register("rocket.launch");
    public static final RegistryObject<SoundEvent> ROCKET_LAUNCH_TAIL = register("rocket.launch_tail");
    public static final RegistryObject<SoundEvent> ROCKET_FLY = register("rocket.fly");
    public static final RegistryObject<SoundEvent> ROCKET_EXPLODE = register("rocket.explode");
    /** A rocket sliding into an emptied tube (client side, with the tube animation). */
    public static final RegistryObject<SoundEvent> ROCKET_RELOAD = register("rocket.reload");

    /** Cluster Battery (0.6.2): the volley leaving (near / far), a parent rocket splitting, a bomblet's blast. */
    public static final RegistryObject<SoundEvent> CLUSTER_FIRE = register("cluster.fire");
    public static final RegistryObject<SoundEvent> CLUSTER_TAIL = register("cluster.tail");
    public static final RegistryObject<SoundEvent> CLUSTER_SPLIT = register("cluster.split");
    public static final RegistryObject<SoundEvent> CLUSTER_BOMBLET = register("cluster.bomblet");

    public static final RegistryObject<SoundEvent> MISSILE_LAUNCH = register("missile.launch");
    public static final RegistryObject<SoundEvent> MISSILE_RELOAD = register("missile.reload");
    public static final RegistryObject<SoundEvent> MISSILE_EXPLODE = register("missile.explode");

    public static final RegistryObject<SoundEvent> TESLA_CHARGE = register("tesla.charge");
    public static final RegistryObject<SoundEvent> TESLA_ZAP = register("tesla.zap");
    public static final RegistryObject<SoundEvent> TESLA_ZAP_TAIL = register("tesla.zap_tail");
    public static final RegistryObject<SoundEvent> TESLA_CRACKLE = register("tesla.crackle");
    public static final RegistryObject<SoundEvent> THUNDERHEAD_CHARGE = register("thunderhead.charge");
    public static final RegistryObject<SoundEvent> THUNDERHEAD_STRIKE = register("thunderhead.strike");
    public static final RegistryObject<SoundEvent> THUNDERHEAD_STRIKE_TAIL = register("thunderhead.strike_tail");
    /** Oblivion Rail-Cannon: the 6 s wind-up, the shot, where it hits; Fractured: a body cracks. Harbinger: its lids, the volley leaving. */
    public static final RegistryObject<SoundEvent> OBLIVION_CHARGE = register("oblivion.charge");
    public static final RegistryObject<SoundEvent> OBLIVION_FIRE = register("oblivion.fire");
    public static final RegistryObject<SoundEvent> OBLIVION_FIRE_TAIL = register("oblivion.fire_tail");
    public static final RegistryObject<SoundEvent> OBLIVION_IMPACT = register("oblivion.impact");
    public static final RegistryObject<SoundEvent> FRACTURE_CRACK = register("fracture.crack");
    public static final RegistryObject<SoundEvent> HARBINGER_OPEN = register("harbinger.open");
    public static final RegistryObject<SoundEvent> HARBINGER_LAUNCH = register("harbinger.launch");
    public static final RegistryObject<SoundEvent> HARBINGER_LAUNCH_TAIL = register("harbinger.launch_tail");
    public static final RegistryObject<SoundEvent> RAILGUN_CHARGE = register("railgun.charge");
    public static final RegistryObject<SoundEvent> RAILGUN_FIRE = register("railgun.fire");
    public static final RegistryObject<SoundEvent> RAILGUN_FIRE_TAIL = register("railgun.fire_tail");
    public static final RegistryObject<SoundEvent> RAILGUN_IMPACT = register("railgun.impact");
    public static final RegistryObject<SoundEvent> MORTAR_FIRE = register("mortar.fire");
    public static final RegistryObject<SoundEvent> MORTAR_FIRE_TAIL = register("mortar.fire_tail");
    /** The Firestorm's furnace drawing breath before a shot; its shot, the shell bursting, the tornado (a loop), a mob swept up. */
    public static final RegistryObject<SoundEvent> FIRESTORM_CHARGE = register("firestorm.charge");
    public static final RegistryObject<SoundEvent> FIRESTORM_FIRE = register("firestorm.fire");
    public static final RegistryObject<SoundEvent> FIRESTORM_FIRE_TAIL = register("firestorm.fire_tail");
    public static final RegistryObject<SoundEvent> FIRESTORM_BURST = register("firestorm.burst");
    public static final RegistryObject<SoundEvent> FIRESTORM_ROAR = register("firestorm.roar");
    public static final RegistryObject<SoundEvent> FIRESTORM_THROW = register("firestorm.throw");
    public static final RegistryObject<SoundEvent> REPULSOR_CHARGE = register("repulsor.charge");
    public static final RegistryObject<SoundEvent> REPULSOR_PUSH = register("repulsor.push");
    public static final RegistryObject<SoundEvent> REPULSOR_PUSH_TAIL = register("repulsor.push_tail");
    public static final RegistryObject<SoundEvent> REPULSOR_DEFLECT = register("repulsor.deflect");
    public static final RegistryObject<SoundEvent> REPULSOR_DEFLECT_TAIL = register("repulsor.deflect_tail");
    public static final RegistryObject<SoundEvent> DOME_CHARGE = register("repulsor.dome_charge");
    public static final RegistryObject<SoundEvent> DOME_BURST = register("repulsor.dome_burst");
    public static final RegistryObject<SoundEvent> DOME_BURST_TAIL = register("repulsor.dome_burst_tail");
    // Ion Rifle and Plasma (PLAN "Ion Rifle, Plasma Repeater & Plasma Cannon"); placeholders until docs/SOUND_SHEET.md is done.
    public static final RegistryObject<SoundEvent> ION_FIRE = register("ion.fire");
    /** The Mk2's field jumping on. */
    public static final RegistryObject<SoundEvent> ION_JUMP = register("ion.jump");
    // Phased Ion Resonator (0.6.8).
    public static final RegistryObject<SoundEvent> ION_RESONATOR_CHARGE = register("ion_resonator.charge");
    public static final RegistryObject<SoundEvent> ION_RESONATOR_FIRE = register("ion_resonator.fire");
    public static final RegistryObject<SoundEvent> ION_RESONATOR_FIRE_TAIL = register("ion_resonator.fire_tail");
    public static final RegistryObject<SoundEvent> ION_RESONATOR_WEB = register("ion_resonator.web");
    public static final RegistryObject<SoundEvent> ION_RESONATOR_BURST = register("ion_resonator.burst");
    public static final RegistryObject<SoundEvent> PLASMA_REPEATER_FIRE = register("plasma_repeater.fire");
    public static final RegistryObject<SoundEvent> PLASMA_VENT = register("plasma.vent");
    // Hyperion Plasma Array and Plasma Meltdown (0.6.3).
    public static final RegistryObject<SoundEvent> HYPERION_FIRE = register("hyperion.fire");
    public static final RegistryObject<SoundEvent> HYPERION_VENT = register("hyperion.vent");
    public static final RegistryObject<SoundEvent> MELTDOWN_BURST = register("meltdown.burst");
    public static final RegistryObject<SoundEvent> PLASMA_CANNON_CHARGE = register("plasma_cannon.charge");
    public static final RegistryObject<SoundEvent> PLASMA_CANNON_FIRE = register("plasma_cannon.fire");
    public static final RegistryObject<SoundEvent> PLASMA_CANNON_HIT = register("plasma_cannon.hit");
    public static final RegistryObject<SoundEvent> PLASMA_CANNON_IMPLODE = register("plasma_cannon.implode");
    public static final RegistryObject<SoundEvent> SUPERNOVA_CHARGE = register("supernova.charge");
    public static final RegistryObject<SoundEvent> SUPERNOVA_FIRE = register("supernova.fire");
    public static final RegistryObject<SoundEvent> SUPERNOVA_HOLD = register("supernova.hold");
    public static final RegistryObject<SoundEvent> SUPERNOVA_BURST = register("supernova.burst");
    // Turret Control Hub (PLAN "Turret Control Hub"); placeholders until docs/SOUND_SHEET.md is done.
    public static final RegistryObject<SoundEvent> CONTROL_HUB_ONLINE = register("control_hub.online");
    public static final RegistryObject<SoundEvent> CONTROL_HUB_OFFLINE = register("control_hub.offline");
    public static final RegistryObject<SoundEvent> CONTROL_HUB_DISH_LOOP = register("control_hub.dish_loop");
    public static final RegistryObject<SoundEvent> CONTROL_HUB_UI_SELECT = register("control_hub.ui_select");

    public static final RegistryObject<SoundEvent> LASER_CHARGE = register("laser.charge");
    public static final RegistryObject<SoundEvent> LASER_FIRE = register("laser.fire");
    public static final RegistryObject<SoundEvent> LASER_FIRE_TAIL = register("laser.fire_tail");
    public static final RegistryObject<SoundEvent> LASER_SCYTHE_SWEEP = register("laser_scythe.sweep");
    public static final RegistryObject<SoundEvent> LASER_SCYTHE_CHARGE = register("laser_scythe.charge");

    public static final RegistryObject<SoundEvent> FLAMETHROWER_IGNITE = register("flamethrower.ignite");
    public static final RegistryObject<SoundEvent> FLAMETHROWER_LOOP = register("flamethrower.loop");
    public static final RegistryObject<SoundEvent> BLUE_INFERNO_IGNITE = register("blue_inferno.ignite");
    public static final RegistryObject<SoundEvent> BLUE_INFERNO_LOOP = register("blue_inferno.loop");
    public static final RegistryObject<SoundEvent> BURNING = register("flamethrower.burning");

    public static final RegistryObject<SoundEvent> WORKSTATION_LOOP = register("workstation.loop");
    public static final RegistryObject<SoundEvent> WORKSTATION_WELD = register("workstation.weld");
    public static final RegistryObject<SoundEvent> WORKSTATION_PRESS = register("workstation.press");
    public static final RegistryObject<SoundEvent> WORKSTATION_DONE = register("workstation.done");

    public static final RegistryObject<SoundEvent> SHOTGUN_FIRE = register("shotgun.fire");
    public static final RegistryObject<SoundEvent> SHOTGUN_FIRE_TAIL = register("shotgun.fire_tail");
    public static final RegistryObject<SoundEvent> SHOTGUN_PUMP = register("shotgun.pump");
    public static final RegistryObject<SoundEvent> SHOTGUN_SHELL = register("shotgun.shell");
    /** Flak Cannon (0.6.0); until the user's own takes arrive, sounds.json plays the Shotgun's shot, lower. */
    public static final RegistryObject<SoundEvent> FLAK_FIRE = register("flak.fire");
    /** Anti-Air Turret (0.6.0); until the user's own takes arrive, sounds.json plays the Gun's shot, lower. */
    public static final RegistryObject<SoundEvent> ANTI_AIR_FIRE = register("anti_air.fire");
    public static final RegistryObject<SoundEvent> ANTI_AIR_FIRE_TAIL = register("anti_air.fire_tail");
    public static final RegistryObject<SoundEvent> SKYGUARD_FIRE = register("skyguard.fire");
    public static final RegistryObject<SoundEvent> SKYGUARD_FIRE_TAIL = register("skyguard.fire_tail");

    // Early game (PLAN "Turret early game"): no hum, no hit sounds (user decision).
    public static final RegistryObject<SoundEvent> COBBLESTONE_FIRE = register("cobblestone.fire");
    public static final RegistryObject<SoundEvent> SNOWBALL_FIRE = register("snowball.fire");
    public static final RegistryObject<SoundEvent> POTATO_FIRE = register("potato.fire");
    public static final RegistryObject<SoundEvent> ARROW_LAUNCHER_FIRE = register("arrow_launcher.fire");
    /** The makeshift base's wood creak: placing it (its SoundType) and mounting a weapon on it. */
    public static final RegistryObject<SoundEvent> MAKESHIFT_BASE_PLACE = register("makeshift_base.place");
    /** A makeshift base destroyed: wood crunching apart. */
    public static final RegistryObject<SoundEvent> MAKESHIFT_BASE_DESTROYED = register("makeshift_base.destroyed");

    // Javelin Missile (PLAN "Turret 3x3")
    public static final RegistryObject<SoundEvent> JAVELIN_LAUNCH = register("javelin.launch");
    /** The engine's roar riding the missile up (a loop). */
    public static final RegistryObject<SoundEvent> JAVELIN_FLY = register("javelin.fly");
    /** The dive's falling whistle; the client raises its pitch as it comes down. */
    public static final RegistryObject<SoundEvent> JAVELIN_DIVE = register("javelin.dive");
    public static final RegistryObject<SoundEvent> JAVELIN_EXPLODE = register("javelin.explode");
    /** The silo's blast doors swinging open (a target found) and shut (idle again), user 2026-10-27. */
    public static final RegistryObject<SoundEvent> JAVELIN_DOORS_OPEN = register("javelin.doors_open");
    public static final RegistryObject<SoundEvent> JAVELIN_DOORS_CLOSE = register("javelin.doors_close");

    // Brood Cannon (PLAN "Turret 3x3")
    public static final RegistryObject<SoundEvent> BROOD_FIRE = register("brood.fire");
    public static final RegistryObject<SoundEvent> BROOD_CAPSULE_LAND = register("brood.capsule_land");
    public static final RegistryObject<SoundEvent> BROOD_CAPSULE_OPEN = register("brood.capsule_open");
    public static final RegistryObject<SoundEvent> SPIDER_BITE = register("brood_spider.bite");
    public static final RegistryObject<SoundEvent> SPIDER_BURST = register("brood_spider.burst");
    /** A spider's leap at its prey (user 2026-10-26). */
    public static final RegistryObject<SoundEvent> SPIDER_LEAP = register("brood_spider.leap");
    /** A spider's legs skittering, one per step walked or climbed (user 2026-10-27). */
    public static final RegistryObject<SoundEvent> SPIDER_STEP = register("brood_spider.step");

    // Hive Carrier (PLAN "Turret 3x3")
    public static final RegistryObject<SoundEvent> HIVE_LAUNCH = register("hive.launch");
    /** A drone's fans (a loop, at most a few at once). */
    public static final RegistryObject<SoundEvent> DRONE_HUM = register("hive_drone.hum");
    public static final RegistryObject<SoundEvent> DRONE_SHOT = register("hive_drone.shot");
    public static final RegistryObject<SoundEvent> DRONE_KAMIKAZE = register("hive_drone.kamikaze");
    /** A research done in the Turret Codex (PLAN 8 "Riset & Turret Codex"), to the researcher only. */
    public static final RegistryObject<SoundEvent> RESEARCH_COMPLETE = register("research.complete");

    private static RegistryObject<SoundEvent> register(String name) {
        return REGISTER.register(name, () -> SoundEvent.createVariableRangeEvent(Bastion.id(name)));
    }
}