package dev.bastion.registry;

import dev.bastion.Bastion;
import dev.bastion.weapon.WeaponType;
import dev.bastion.weapon.types.ArrowLauncherWeapon;
import dev.bastion.weapon.types.ExecutionerWeapon;
import dev.bastion.weapon.types.GunWeapon;
import dev.bastion.weapon.types.IonRifleWeapon;
import dev.bastion.weapon.types.BroodCannonWeapon;
import dev.bastion.weapon.types.HiveCarrierWeapon;
import dev.bastion.weapon.types.JavelinWeapon;
import dev.bastion.weapon.types.AntiAirWeapon;
import dev.bastion.weapon.types.AutocannonWeapon;
import dev.bastion.weapon.types.FlakCannonWeapon;
import dev.bastion.weapon.types.MachineGunWeapon;
import dev.bastion.weapon.types.PlasmaCannonWeapon;
import dev.bastion.weapon.types.PlasmaRepeaterWeapon;
import dev.bastion.weapon.types.BlueInfernoWeapon;
import dev.bastion.weapon.types.FlamethrowerWeapon;
import dev.bastion.weapon.types.LaserRifleWeapon;
import dev.bastion.weapon.types.LaserScytheWeapon;
import dev.bastion.weapon.types.MissileLauncherWeapon;
import dev.bastion.weapon.types.MortarWeapon;
import dev.bastion.weapon.types.RailgunWeapon;
import dev.bastion.weapon.types.RepulsorDomeWeapon;
import dev.bastion.weapon.types.RepulsorWeapon;
import dev.bastion.weapon.types.RocketLauncherWeapon;
import dev.bastion.weapon.types.ShotgunWeapon;
import dev.bastion.weapon.types.SniperWeapon;
import dev.bastion.weapon.types.SlingWeapon;
import dev.bastion.weapon.types.TeslaWeapon;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegistryBuilder;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

/** Custom registry {@code bastion:weapon_type}; weapon JSON (PLAN 2) refers to entries by id. */
public final class BastionWeaponTypes {
    public static final DeferredRegister<WeaponType> REGISTER = DeferredRegister.create(Bastion.id("weapon_type"), Bastion.MOD_ID);
    public static final Supplier<IForgeRegistry<WeaponType>> REGISTRY = REGISTER.makeRegistry(RegistryBuilder::new);

    public static final RegistryObject<WeaponType> GUN = REGISTER.register("gun", GunWeapon::new);
    public static final RegistryObject<WeaponType> EXECUTIONER = REGISTER.register("executioner", ExecutionerWeapon::new);
    public static final RegistryObject<WeaponType> MACHINE_GUN = REGISTER.register("machine_gun", MachineGunWeapon::new);
    public static final RegistryObject<WeaponType> AUTOCANNON = REGISTER.register("autocannon", AutocannonWeapon::new);
    public static final RegistryObject<WeaponType> SHOTGUN = REGISTER.register("shotgun", ShotgunWeapon::new);
    public static final RegistryObject<WeaponType> FLAK_CANNON = REGISTER.register("flak_cannon", FlakCannonWeapon::new);
    public static final RegistryObject<WeaponType> ANTI_AIR = REGISTER.register("anti_air", AntiAirWeapon::new);
    public static final RegistryObject<WeaponType> SKYGUARD = REGISTER.register("skyguard", dev.bastion.weapon.types.SkyguardWeapon::new);
    public static final RegistryObject<WeaponType> SNIPER = REGISTER.register("sniper", SniperWeapon::new);
    public static final RegistryObject<WeaponType> REAPER = REGISTER.register("reaper", dev.bastion.weapon.types.ReaperWeapon::new);
    public static final RegistryObject<WeaponType> ROCKET_LAUNCHER = REGISTER.register("rocket_launcher", RocketLauncherWeapon::new);
    public static final RegistryObject<WeaponType> CLUSTER_BATTERY = REGISTER.register("cluster_battery", dev.bastion.weapon.types.ClusterBatteryWeapon::new);
    public static final RegistryObject<WeaponType> MISSILE_LAUNCHER = REGISTER.register("missile_launcher", MissileLauncherWeapon::new);
    public static final RegistryObject<WeaponType> TESLA = REGISTER.register("tesla", TeslaWeapon::new);
    public static final RegistryObject<WeaponType> THUNDERHEAD = REGISTER.register("thunderhead", dev.bastion.weapon.types.ThunderheadWeapon::new);
    public static final RegistryObject<WeaponType> FLAMETHROWER = REGISTER.register("flamethrower", FlamethrowerWeapon::new);
    public static final RegistryObject<WeaponType> BLUE_INFERNO = REGISTER.register("blue_inferno", BlueInfernoWeapon::new);
    public static final RegistryObject<WeaponType> LASER_RIFLE = REGISTER.register("laser_rifle", LaserRifleWeapon::new);
    public static final RegistryObject<WeaponType> LASER_SCYTHE = REGISTER.register("laser_scythe", LaserScytheWeapon::new);
    public static final RegistryObject<WeaponType> RAILGUN = REGISTER.register("railgun", RailgunWeapon::new);
    public static final RegistryObject<WeaponType> MORTAR = REGISTER.register("mortar", MortarWeapon::new);
    public static final RegistryObject<WeaponType> OBLIVION = REGISTER.register("oblivion", dev.bastion.weapon.types.OblivionWeapon::new);
    public static final RegistryObject<WeaponType> HARBINGER = REGISTER.register("harbinger", dev.bastion.weapon.types.HarbingerWeapon::new);
    public static final RegistryObject<WeaponType> FIRESTORM = REGISTER.register("firestorm", dev.bastion.weapon.types.FirestormWeapon::new);
    public static final RegistryObject<WeaponType> REPULSOR = REGISTER.register("repulsor", RepulsorWeapon::new);
    public static final RegistryObject<WeaponType> REPULSOR_DOME = REGISTER.register("repulsor_dome", RepulsorDomeWeapon::new);
    public static final RegistryObject<WeaponType> ION_RIFLE = REGISTER.register("ion_rifle", IonRifleWeapon::new);
    public static final RegistryObject<WeaponType> ION_RESONATOR = REGISTER.register("ion_resonator", dev.bastion.weapon.types.IonResonatorWeapon::new);
    public static final RegistryObject<WeaponType> PLASMA_REPEATER = REGISTER.register("plasma_repeater", PlasmaRepeaterWeapon::new);
    public static final RegistryObject<WeaponType> HYPERION_ARRAY = REGISTER.register("hyperion_array", dev.bastion.weapon.types.HyperionArrayWeapon::new);
    public static final RegistryObject<WeaponType> PLASMA_CANNON = REGISTER.register("plasma_cannon", PlasmaCannonWeapon::new);
    public static final RegistryObject<WeaponType> SUPERNOVA_CANNON = REGISTER.register("supernova_cannon", dev.bastion.weapon.types.SupernovaCannonWeapon::new);
    public static final RegistryObject<WeaponType> JAVELIN = REGISTER.register("javelin", JavelinWeapon::new);
    public static final RegistryObject<WeaponType> BROOD_CANNON = REGISTER.register("brood_cannon", BroodCannonWeapon::new);
    public static final RegistryObject<WeaponType> HIVE_CARRIER = REGISTER.register("hive_carrier", HiveCarrierWeapon::new);
    // The early flingers share one implementation; each JSON names its own type id.
    public static final RegistryObject<WeaponType> COBBLESTONE = REGISTER.register("cobblestone", SlingWeapon::new);
    public static final RegistryObject<WeaponType> SNOWBALL = REGISTER.register("snowball", SlingWeapon::new);
    public static final RegistryObject<WeaponType> POTATO = REGISTER.register("potato", SlingWeapon::new);
    public static final RegistryObject<WeaponType> ARROW_LAUNCHER = REGISTER.register("arrow_launcher", ArrowLauncherWeapon::new);

    /** A charged beam through every target in its line (charge sound and glow, pierce "∞"): the Laser Rifle and the Laser Scythe. */
    public static boolean laser(net.minecraft.resources.ResourceLocation type) {
        return LASER_RIFLE.getId().equals(type) || LASER_SCYTHE.getId().equals(type);
    }

    /** A charged plasma ball that implodes: the Plasma Cannons and the Supernova Cannon. */
    public static boolean plasmaCannon(net.minecraft.resources.ResourceLocation type) {
        return PLASMA_CANNON.getId().equals(type) || SUPERNOVA_CANNON.getId().equals(type);
    }

    /** A flame stream on the client (the jet, the pilot light, the roar): the Flamethrower and the Blue Inferno. */
    public static boolean flame(net.minecraft.resources.ResourceLocation type) {
        return FLAMETHROWER.getId().equals(type) || BLUE_INFERNO.getId().equals(type);
    }
}