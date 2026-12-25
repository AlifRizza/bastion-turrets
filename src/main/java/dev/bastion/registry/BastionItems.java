package dev.bastion.registry;

import dev.bastion.Bastion;
import dev.bastion.hub.HubConnectorItem;
import dev.bastion.hub.OverwatchLinkItem;
import dev.bastion.hub.SatelliteUplinkItem;
import dev.bastion.modifier.ModifierItem;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.TurretBaseItem;
import dev.bastion.research.TurretCodexItem;
import dev.bastion.turret.TurretConfiguratorItem;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.workstation.PartItem;
import dev.bastion.workstation.WorkstationBlock;
import dev.bastion.workstation.WorkstationItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class BastionItems {
    public static final DeferredRegister<Item> REGISTER = DeferredRegister.create(ForgeRegistries.ITEMS, Bastion.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Bastion.MOD_ID);

    public static final RegistryObject<TurretBaseItem> TURRET_BASE = REGISTER.register("turret_base",
            () -> new TurretBaseItem(BastionBlocks.TURRET_BASE.get(), new Item.Properties()));
    public static final RegistryObject<TurretBaseItem> LARGE_TURRET_BASE = REGISTER.register("large_turret_base",
            () -> new TurretBaseItem(BastionBlocks.LARGE_TURRET_BASE.get(), new Item.Properties().stacksTo(16)));
    public static final RegistryObject<TurretBaseItem> FORTRESS_TURRET_BASE = REGISTER.register("fortress_turret_base",
            () -> new TurretBaseItem(BastionBlocks.FORTRESS_TURRET_BASE.get(), new Item.Properties().stacksTo(16)));
    public static final RegistryObject<TurretBaseItem> MAKESHIFT_TURRET_BASE = REGISTER.register("makeshift_turret_base",
            () -> new TurretBaseItem(BastionBlocks.MAKESHIFT_TURRET_BASE.get(), new Item.Properties()));

    // Weapon modules, PLAN 7; each names its data/bastion/turret_weapons JSON.
    public static final RegistryObject<WeaponModuleItem> GUN_TURRET = REGISTER.register("gun_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("gun")));
    public static final RegistryObject<WeaponModuleItem> GUN_TURRET_MK2 = REGISTER.register("gun_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("gun_mk2"), BaseKind.STANDARD, "gun_turret"));
    public static final RegistryObject<WeaponModuleItem> EXECUTIONER_TURRET = REGISTER.register("executioner_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("executioner"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> MACHINE_GUN_TURRET = REGISTER.register("machine_gun_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("machine_gun")));
    /** Mk2 modules (0.6.0): the Mk1 plus an Augment Core Mk2 at the Module Workstation; same base, same model with mk2_* bones. */
    public static final RegistryObject<WeaponModuleItem> MACHINE_GUN_TURRET_MK2 = REGISTER.register("machine_gun_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("machine_gun_mk2"), BaseKind.STANDARD, "machine_gun_turret"));
    /** Mk3 (0.6.0): the Mk2 plus an Augment Core Mk3 and its own parts at the Part Assembler; a new turret on the Large Base. */
    public static final RegistryObject<WeaponModuleItem> AUTOCANNON_TURRET = REGISTER.register("autocannon_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("autocannon"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> SHOTGUN_TURRET = REGISTER.register("shotgun_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("shotgun")));
    public static final RegistryObject<WeaponModuleItem> SHOTGUN_TURRET_MK2 = REGISTER.register("shotgun_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("shotgun_mk2"), BaseKind.STANDARD, "shotgun_turret"));
    public static final RegistryObject<WeaponModuleItem> FLAK_CANNON_TURRET = REGISTER.register("flak_cannon_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("flak_cannon"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> SNIPER_TURRET = REGISTER.register("sniper_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("sniper")));
    /** Longshot Mk2 (0.6.5): 36 damage through three targets and half their armor; survivors carry a Hunter's Mark. Same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> SNIPER_TURRET_MK2 = REGISTER.register("sniper_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("sniper_mk2"), BaseKind.STANDARD, "sniper_turret"));
    /** Reaper Marksman (0.6.5, Mk3 of the Longshot): one bullet that turns from target to target; Large Turret Base. */
    public static final RegistryObject<WeaponModuleItem> REAPER_TURRET = REGISTER.register("reaper_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("reaper"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> ROCKET_LAUNCHER_TURRET = REGISTER.register("rocket_launcher_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("rocket_launcher")));
    /** Salvo Pod Mk2 (0.6.2): 12 + 16 damage, a faster salvo, shrapnel; same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> ROCKET_LAUNCHER_TURRET_MK2 = REGISTER.register("rocket_launcher_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("rocket_launcher_mk2"), BaseKind.STANDARD, "rocket_launcher_turret"));
    /** Devastator Cluster Battery (0.6.2, Mk3 of the Salvo Pod): four parent rockets that split into 24 bomblets over a crowd; Large Turret Base. */
    public static final RegistryObject<WeaponModuleItem> CLUSTER_BATTERY_TURRET = REGISTER.register("cluster_battery_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("cluster_battery"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> FLAMETHROWER_TURRET = REGISTER.register("flamethrower_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("flamethrower")));
    public static final RegistryObject<WeaponModuleItem> FLAMETHROWER_TURRET_MK2 = REGISTER.register("flamethrower_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("flamethrower_mk2"), BaseKind.STANDARD, "flamethrower_turret"));
    public static final RegistryObject<WeaponModuleItem> BLUE_INFERNO_TURRET = REGISTER.register("blue_inferno_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("blue_inferno"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> LASER_RIFLE_TURRET = REGISTER.register("laser_rifle_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("laser_rifle")));
    public static final RegistryObject<WeaponModuleItem> LASER_RIFLE_TURRET_MK2 = REGISTER.register("laser_rifle_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("laser_rifle_mk2"), BaseKind.STANDARD, "laser_rifle_turret"));
    public static final RegistryObject<WeaponModuleItem> LASER_SCYTHE_TURRET = REGISTER.register("laser_scythe_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("laser_scythe"), BaseKind.LARGE));
    /** Pushes mobs away from the turrets, no damage; runs on FE. */
    public static final RegistryObject<WeaponModuleItem> REPULSOR_TURRET = REGISTER.register("repulsor_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("repulsor")));
    /** Repulsor Mk2 (0.6.4): pushes farther, shifts heavy mobs, sends enemy projectiles back; same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> REPULSOR_TURRET_MK2 = REGISTER.register("repulsor_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("repulsor_mk2"), BaseKind.STANDARD, "repulsor_turret"));
    /** A fast ion bolt; where it stops, every target within 3 blocks is zapped too; runs on FE. */
    public static final RegistryObject<WeaponModuleItem> ION_RIFLE_TURRET = REGISTER.register("ion_rifle_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("ion_rifle")));
    /** Ion Projector Mk2 (0.6.8): a harder bolt, a wider field that jumps on once; same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> ION_RIFLE_TURRET_MK2 = REGISTER.register("ion_rifle_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("ion_rifle_mk2"), BaseKind.STANDARD, "ion_rifle_turret"));
    /** Phased Ion Resonator (0.6.8, Mk3 of the Ion Projector): ties up to eight foes into one web that shares their wounds. */
    public static final RegistryObject<WeaponModuleItem> ION_RESONATOR_TURRET = REGISTER.register("ion_resonator_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("ion_resonator"), BaseKind.LARGE));
    /** Rapid plasma balls that splash; heats up and vents like the Machine Gun; Plasma Cells. */
    public static final RegistryObject<WeaponModuleItem> PLASMA_REPEATER_TURRET = REGISTER.register("plasma_repeater_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("plasma_repeater")));
    /** Plasma Repeater Mk2 (0.6.3): more damage, up to 8 stacks of Superheated, and they slow; same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> PLASMA_REPEATER_TURRET_MK2 = REGISTER.register("plasma_repeater_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("plasma_repeater_mk2"), BaseKind.STANDARD, "plasma_repeater_turret"));
    /** Hyperion Plasma Array (0.6.3, Mk3 of the Plasma Repeater): ten balls a second and the chained Plasma Meltdown; Large Turret Base. */
    public static final RegistryObject<WeaponModuleItem> HYPERION_ARRAY_TURRET = REGISTER.register("hyperion_array_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("hyperion_array"), BaseKind.LARGE));
    // Big modules: Large Turret Base only.
    public static final RegistryObject<WeaponModuleItem> MISSILE_LAUNCHER_TURRET = REGISTER.register("missile_launcher_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("missile_launcher"), true));
    /** Hydra Missile Pod Mk2 (0.6.7): sixteen stronger missiles that look farther for a new target. Same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> MISSILE_LAUNCHER_TURRET_MK2 = REGISTER.register("missile_launcher_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("missile_launcher_mk2"), BaseKind.LARGE, "missile_launcher_turret"));
    /** Runs on Forge Energy fed into the base, no ammo. */
    public static final RegistryObject<WeaponModuleItem> TESLA_TURRET = REGISTER.register("tesla_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("tesla"), true));
    /** Tesla Coil Mk2 (0.6.1): 20 blocks, 8 bolts, each stuns (Static Shock); same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> TESLA_TURRET_MK2 = REGISTER.register("tesla_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("tesla_mk2"), BaseKind.LARGE, "tesla_turret"));
    /** Thunderhead Obelisk (0.6.1, Mk3 of the Tesla Coil): lightning from the sky on ground targets, Static Fields; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> THUNDERHEAD_TURRET = REGISTER.register("thunderhead_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("thunderhead"), BaseKind.FORTRESS));
    /** Anti-boss gun: a Rail Slug and FE per shot. */
    public static final RegistryObject<WeaponModuleItem> RAILGUN_TURRET = REGISTER.register("railgun_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("railgun"), true));
    /** Railgun Mk2 (0.6.7): hits harder and farther, and what survives is fractured. Same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> RAILGUN_TURRET_MK2 = REGISTER.register("railgun_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("railgun_mk2"), BaseKind.LARGE, "railgun_turret"));
    /** Lobs shells that leave fire patches; ground targets only. */
    public static final RegistryObject<WeaponModuleItem> MORTAR_TURRET = REGISTER.register("mortar_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("mortar"), true));
    /** Hellfire Mortar Mk2 (0.6.6): volleys of three shells and wider, longer fires. Same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> MORTAR_TURRET_MK2 = REGISTER.register("mortar_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("mortar_mk2"), BaseKind.LARGE, "mortar_turret"));
    /** Oblivion Rail-Cannon (0.6.7, Mk3 of the Railgun): shoots through walls, the bigger the target the harder; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> OBLIVION_TURRET = REGISTER.register("oblivion_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("oblivion"), BaseKind.FORTRESS));
    /** Harbinger Swarm Array (0.6.7, Mk3 of the Hydra): volleys of 48 small homing missiles; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> HARBINGER_TURRET = REGISTER.register("harbinger_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("harbinger"), BaseKind.FORTRESS));
    /** Cataclysm Firestorm (0.6.6, Mk3 of the Hellfire Mortar): a shell that lets a fire tornado loose; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> FIRESTORM_TURRET = REGISTER.register("firestorm_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("firestorm"), BaseKind.FORTRESS));
    /** Throws every mob around it away from the turrets, no damage; runs on FE. */
    public static final RegistryObject<WeaponModuleItem> REPULSOR_DOME_TURRET = REGISTER.register("repulsor_dome_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("repulsor_dome"), true));
    /** A big slow plasma ball that pulls everyone around it together, then bursts and sears them; Plasma Cells. */
    public static final RegistryObject<WeaponModuleItem> PLASMA_CANNON_TURRET = REGISTER.register("plasma_cannon_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("plasma_cannon"), true));
    /** Plasma Cannon Mk2 (0.6.3): a stronger, wider pull, and those it throws together hurt each other; same model as the Mk1. */
    public static final RegistryObject<WeaponModuleItem> PLASMA_CANNON_TURRET_MK2 = REGISTER.register("plasma_cannon_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("plasma_cannon_mk2"), BaseKind.LARGE, "plasma_cannon_turret"));
    /** Supernova Cannon (0.6.3, Mk3 of the Plasma Cannon): holds a whole crowd in the air, then a supernova; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> SUPERNOVA_CANNON_TURRET = REGISTER.register("supernova_cannon_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("supernova_cannon"), BaseKind.FORTRESS));
    /** Anti-Air Turret (0.6.0, user 2026-11-21): flying mobs only, four barrels, Large Turret Base. */
    public static final RegistryObject<WeaponModuleItem> ANTI_AIR_TURRET = REGISTER.register("anti_air_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("anti_air"), BaseKind.LARGE));
    public static final RegistryObject<WeaponModuleItem> ANTI_AIR_TURRET_MK2 = REGISTER.register("anti_air_turret_mk2",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("anti_air_mk2"), BaseKind.LARGE, "anti_air_turret"));
    /** Skyguard (0.6.0, Mk3 of the Anti-Air): three pods aim and fire on their own at up to three flyers; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> SKYGUARD_TURRET = REGISTER.register("skyguard_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("skyguard"), BaseKind.FORTRESS));
    /** One big missile straight up, then straight down on the densest crowd under open sky; Fortress Turret Base. */
    public static final RegistryObject<WeaponModuleItem> JAVELIN_TURRET = REGISTER.register("javelin_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("javelin"), BaseKind.FORTRESS));
    public static final RegistryObject<WeaponModuleItem> BROOD_CANNON_TURRET = REGISTER.register("brood_cannon_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("brood_cannon"), BaseKind.FORTRESS));
    public static final RegistryObject<WeaponModuleItem> HIVE_CARRIER_TURRET = REGISTER.register("hive_carrier_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("hive_carrier"), BaseKind.FORTRESS));

    // Ammo, PLAN 7.4; tagged bastion:ammo/kinetic and bastion:ammo/scatter.
    public static final RegistryObject<Item> KINETIC_ROUNDS = REGISTER.register("kinetic_rounds", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SCATTER_SHELLS = REGISTER.register("scatter_shells", () -> new Item(new Item.Properties().stacksTo(32)));
    public static final RegistryObject<Item> SNIPER_ROUNDS = REGISTER.register("sniper_rounds", () -> new Item(new Item.Properties().stacksTo(32)));
    public static final RegistryObject<Item> ROCKETS = REGISTER.register("rockets", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> MISSILES = REGISTER.register("missiles", () -> new Item(new Item.Properties().stacksTo(32)));
    /** One Laser Rifle shot: an Empty Laser Cell charged with FE at the Charging Station. */
    public static final RegistryObject<Item> LASER_CELL = REGISTER.register("laser_cell", () -> new Item(new Item.Properties().stacksTo(16)));
    /** Charged into a Laser Cell with FE at the Charging Station. */
    public static final RegistryObject<Item> EMPTY_LASER_CELL = REGISTER.register("empty_laser_cell", () -> new Item(new Item.Properties().stacksTo(16)));
    /** Ammo of the Plasma Repeater (10 shots) and the Plasma Cannon (1 shot): an Empty Plasma Cell charged at the Charging Station. */
    public static final RegistryObject<Item> PLASMA_CELL = REGISTER.register("plasma_cell", () -> new Item(new Item.Properties().stacksTo(16)));
    /** Charged into a Plasma Cell with FE at the Charging Station. */
    public static final RegistryObject<Item> EMPTY_PLASMA_CELL = REGISTER.register("empty_plasma_cell", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> FUEL_CANISTER = REGISTER.register("fuel_canister", () -> new Item(new Item.Properties().stacksTo(16)));
    /** One Railgun shot (plus FE from the base). */
    public static final RegistryObject<Item> RAIL_SLUGS = REGISTER.register("rail_slugs", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> MORTAR_SHELLS = REGISTER.register("mortar_shells", () -> new Item(new Item.Properties().stacksTo(16)));
    /** One Javelin shot (plus FE from the base). */
    public static final RegistryObject<Item> JAVELIN_MISSILE = REGISTER.register("javelin_missile", () -> new Item(new Item.Properties().stacksTo(16)));
    /** One Brood Cannon shot: a capsule of spiders (plus FE from the base). */
    public static final RegistryObject<Item> BROOD_CAPSULE = REGISTER.register("brood_capsule", () -> new Item(new Item.Properties().stacksTo(16)));
    /** One Hive Carrier drone, spent when it first leaves (plus FE from the base); a docked drone relaunches for FE only. */
    public static final RegistryObject<Item> HIVE_DRONE = REGISTER.register("hive_drone", () -> new Item(new Item.Properties().stacksTo(16)));
    /** Creative-only (no recipe): fits every weapon and is never used up. */
    public static final RegistryObject<Item> CREATIVE_AMMO = REGISTER.register("creative_ammo",
            () -> hinted(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "creative_ammo"));

    // Modifiers, PLAN 4.6; effects in data/bastion/turret_modifiers/<name>.json.
    /** Mk2 and Mk3 of every modifier, each registered right after its Mk1 so the creative tab keeps them together (PLAN 4.6). */
    public static final List<RegistryObject<ModifierItem>> MODIFIER_TIERS = new ArrayList<>();
    public static final RegistryObject<ModifierItem> RANGE_MODULE = modifier("range_module");
    public static final RegistryObject<ModifierItem> RAPID_CYCLER = modifier("rapid_cycler");
    public static final RegistryObject<ModifierItem> DAMAGE_AMPLIFIER = modifier("damage_amplifier");
    public static final RegistryObject<ModifierItem> PENETRATOR = modifier("penetrator");
    public static final RegistryObject<ModifierItem> AMMO_RECYCLER = modifier("ammo_recycler");
    public static final RegistryObject<ModifierItem> COOLANT_LOOP = modifier("coolant_loop");
    public static final RegistryObject<ModifierItem> OVERCLOCK = modifier("overclock");
    public static final RegistryObject<ModifierItem> TARGETING_AI = modifier("targeting_ai");
    // Weapon-specific modules (fit only their weapon, see ModifierEffect#weapons).
    public static final RegistryObject<ModifierItem> CHOKE_MODULE = modifier("choke_module");
    /** Weapon-specific: reloads faster, Rocket Launcher and Missile Launcher only. */
    public static final RegistryObject<ModifierItem> AUTOLOADER = modifier("autoloader");

    // Tools, PLAN 4.1 / 4.7.
    public static final RegistryObject<Item> REPAIR_KIT = REGISTER.register("repair_kit", () -> hinted(new Item.Properties().stacksTo(16), "repair_kit"));
    public static final RegistryObject<Item> TIER_UPGRADE_KIT_T2 = REGISTER.register("tier_upgrade_kit_t2", () -> hinted(new Item.Properties().stacksTo(16), "tier_upgrade_kit", 1));
    public static final RegistryObject<Item> TIER_UPGRADE_KIT_T3 = REGISTER.register("tier_upgrade_kit_t3", () -> hinted(new Item.Properties().stacksTo(16), "tier_upgrade_kit", 2));
    /** Turret upgrades (0.6.0): with a weapon module at a station it makes the module's next Mk. */
    public static final RegistryObject<Item> AUGMENT_CORE_MK2 = REGISTER.register("augment_core_mk2", () -> hinted(new Item.Properties().stacksTo(16), "augment_core", 2));
    public static final RegistryObject<Item> AUGMENT_CORE_MK3 = REGISTER.register("augment_core_mk3", () -> hinted(new Item.Properties().stacksTo(16), "augment_core", 3));
    public static final RegistryObject<TurretConfiguratorItem> TURRET_CONFIGURATOR = REGISTER.register("turret_configurator",
            () -> new TurretConfiguratorItem(new Item.Properties()));
    /** The guide and research tree (PLAN 8 "Riset & Turret Codex"); its recipe never needs research. */
    public static final RegistryObject<TurretCodexItem> TURRET_CODEX = REGISTER.register("turret_codex",
            () -> new TurretCodexItem(new Item.Properties().stacksTo(1)));
    /** What a destroyed base leaves behind (its tier in BlockEntityTag Tier); restored at the Part Assembler with repair kits. */
    public static final RegistryObject<Item> DAMAGED_TURRET_BASE = REGISTER.register("damaged_turret_base", () -> damaged(new Item.Properties(), "damaged_turret_base"));
    public static final RegistryObject<Item> DAMAGED_LARGE_TURRET_BASE = REGISTER.register("damaged_large_turret_base",
            () -> damaged(new Item.Properties().stacksTo(16), "damaged_large_turret_base"));
    public static final RegistryObject<Item> DAMAGED_FORTRESS_TURRET_BASE = REGISTER.register("damaged_fortress_turret_base",
            () -> damaged(new Item.Properties().stacksTo(16), "damaged_fortress_turret_base"));

    // Workstations (PLAN Fase 9): the only way to make turret items in survival.
    public static final RegistryObject<WorkstationItem> PART_WORKSTATION = workstation(BastionBlocks.PART_WORKSTATION);
    public static final RegistryObject<WorkstationItem> PART_ASSEMBLER = workstation(BastionBlocks.PART_ASSEMBLER);
    public static final RegistryObject<WorkstationItem> MODULE_WORKSTATION = workstation(BastionBlocks.MODULE_WORKSTATION);
    public static final RegistryObject<WorkstationItem> AMMO_WORKSTATION = workstation(BastionBlocks.AMMO_WORKSTATION);
    public static final RegistryObject<WorkstationItem> CHARGING_STATION = workstation(BastionBlocks.CHARGING_STATION);
    public static final RegistryObject<BlockItem> FEED_HUB = REGISTER.register("feed_hub", () -> new BlockItem(BastionBlocks.FEED_HUB.get(),
            new Item.Properties()) {
        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.bastion.feed_hub").withStyle(ChatFormatting.GRAY));
        }
    });
    // Turret Control Hub parts (PLAN "Turret Control Hub"); their tooltips come from the blocks.
    public static final RegistryObject<BlockItem> HUB_INTERFACE = REGISTER.register("hub_interface",
            () -> new BlockItem(BastionBlocks.HUB_INTERFACE.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> HUB_CASING = REGISTER.register("hub_casing",
            () -> new BlockItem(BastionBlocks.HUB_CASING.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> HUB_POWER_PORT = REGISTER.register("hub_power_port",
            () -> new BlockItem(BastionBlocks.HUB_POWER_PORT.get(), new Item.Properties()));
    public static final RegistryObject<SatelliteUplinkItem> SATELLITE_UPLINK_T1 = REGISTER.register("satellite_uplink_t1",
            () -> new SatelliteUplinkItem(BastionBlocks.SATELLITE_UPLINK_T1.get(), new Item.Properties().stacksTo(16)));
    public static final RegistryObject<SatelliteUplinkItem> SATELLITE_UPLINK_T2 = REGISTER.register("satellite_uplink_t2",
            () -> new SatelliteUplinkItem(BastionBlocks.SATELLITE_UPLINK_T2.get(), new Item.Properties().stacksTo(16)));
    public static final RegistryObject<SatelliteUplinkItem> SATELLITE_UPLINK_T3 = REGISTER.register("satellite_uplink_t3",
            () -> new SatelliteUplinkItem(BastionBlocks.SATELLITE_UPLINK_T3.get(), new Item.Properties().stacksTo(16)));
    /** Links a turret to a Turret Control Hub (PLAN "Hub Connector"); goes in the turret's Connector slot. */
    public static final RegistryObject<HubConnectorItem> HUB_CONNECTOR = REGISTER.register("hub_connector",
            () -> new HubConnectorItem(new Item.Properties().stacksTo(16)));
    /** A Hub Connector with remote control (PLAN "Overwatch Link"); same Connector slot. */
    public static final RegistryObject<OverwatchLinkItem> OVERWATCH_LINK = REGISTER.register("overwatch_link",
            () -> new OverwatchLinkItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final RegistryObject<BlockItem> CREATIVE_POWER_SOURCE = REGISTER.register("creative_power_source",
            () -> new BlockItem(BastionBlocks.CREATIVE_POWER_SOURCE.get(), new Item.Properties().rarity(Rarity.EPIC)));

    /**
     * Parts, a set of three per base and weapon (the Missile Launcher takes two pods; the Fortress has one, its frame, plus
     * Large Base parts), made at the Part Workstation and assembled at the Part Assembler. Which bones of which model each
     * one shows: assets/bastion/parts.json.
     */
    public static final List<RegistryObject<PartItem>> PARTS = Stream.of(
            "turret_base_plating", "turret_base_housing", "turret_base_turntable",
            "large_base_plating", "large_base_housing", "large_base_turntable",
            "fortress_frame",
            "gun_barrel", "gun_receiver", "gun_mount",
            "machine_gun_barrels", "machine_gun_receiver", "machine_gun_mount",
            "shotgun_barrels", "shotgun_receiver", "shotgun_mount",
            "executioner_barrel", "executioner_scope", "autocannon_barrels", "autocannon_drum", "flak_barrels", "flak_magazine", "blue_inferno_tanks", "blue_inferno_nozzle",
            "laser_scythe_emitter", "laser_scythe_gimbal", "skyguard_pods", "skyguard_radar", "thunderhead_spire", "thunderhead_uplink", "cluster_tubes", "cluster_warheads",
            "hyperion_barrels", "hyperion_core", "supernova_barrel", "supernova_core", "reaper_barrel", "reaper_seeker_core", "firestorm_barrel", "firestorm_furnace", "oblivion_rails", "flux_capacitor", "swarm_silo", "swarm_guidance_core", "resonance_pillars", "ion_sphere",
            "sniper_barrel", "sniper_receiver", "sniper_scope_mount",
            "rocket_pod", "rocket_pod_housing", "rocket_launcher_mount",
            "missile_pod", "missile_guidance_core", "missile_launcher_mount",
            "tesla_coil", "tesla_crown", "tesla_capacitor_bank",
            "flamethrower_nozzle", "flamethrower_fuel_tanks", "flamethrower_housing",
            "laser_focus_barrel", "laser_emitter_crystal", "laser_housing",
            "railgun_rails", "railgun_receiver", "railgun_mount",
            "mortar_barrel", "mortar_housing", "mortar_ring",
            "repulsor_emitter", "repulsor_coil", "repulsor_mount",
            "dome_core", "dome_pylons", "dome_mount",
            "ion_barrel", "ion_capacitor", "ion_mount",
            "plasma_barrel", "plasma_chamber", "repeater_mount",
            "plasma_cannon_core", "plasma_cannon_barrel", "plasma_cannon_mount",
            "anti_air_barrels", "anti_air_housing", "anti_air_mount",
            "javelin_silo", "javelin_radar", "javelin_mount",
            "brood_barrel", "brood_chamber", "brood_mount",
            "hive_hangar", "hive_relay", "hive_bays"
    ).map(id -> REGISTER.register(id, () -> new PartItem(new Item.Properties().stacksTo(16)))).toList();
    /** The Fortress Turret Base's own part; the rest of its recipe is Large Base parts. */
    public static final RegistryObject<PartItem> FORTRESS_FRAME = PARTS.stream().filter(p -> p.getId().getPath().equals("fortress_frame")).findFirst().orElseThrow();

    /** A weapon module's upgrades, Mk2 then Mk3 (the Codex lists them on its page); empty for a module without any. */
    public static List<Item> upgrades(Item module) {
        if (module == GUN_TURRET.get()) return List.of(GUN_TURRET_MK2.get(), EXECUTIONER_TURRET.get());
        if (module == MACHINE_GUN_TURRET.get()) return List.of(MACHINE_GUN_TURRET_MK2.get(), AUTOCANNON_TURRET.get());
        if (module == SHOTGUN_TURRET.get()) return List.of(SHOTGUN_TURRET_MK2.get(), FLAK_CANNON_TURRET.get());
        if (module == FLAMETHROWER_TURRET.get()) return List.of(FLAMETHROWER_TURRET_MK2.get(), BLUE_INFERNO_TURRET.get());
        if (module == LASER_RIFLE_TURRET.get()) return List.of(LASER_RIFLE_TURRET_MK2.get(), LASER_SCYTHE_TURRET.get());
        if (module == ANTI_AIR_TURRET.get()) return List.of(ANTI_AIR_TURRET_MK2.get(), SKYGUARD_TURRET.get());
        if (module == ROCKET_LAUNCHER_TURRET.get()) return List.of(ROCKET_LAUNCHER_TURRET_MK2.get(), CLUSTER_BATTERY_TURRET.get());
        if (module == PLASMA_REPEATER_TURRET.get()) return List.of(PLASMA_REPEATER_TURRET_MK2.get(), HYPERION_ARRAY_TURRET.get());
        if (module == PLASMA_CANNON_TURRET.get()) return List.of(PLASMA_CANNON_TURRET_MK2.get(), SUPERNOVA_CANNON_TURRET.get());
        if (module == RAILGUN_TURRET.get()) return List.of(RAILGUN_TURRET_MK2.get(), OBLIVION_TURRET.get());
        if (module == MISSILE_LAUNCHER_TURRET.get()) return List.of(MISSILE_LAUNCHER_TURRET_MK2.get(), HARBINGER_TURRET.get());
        if (module == ION_RIFLE_TURRET.get()) return List.of(ION_RIFLE_TURRET_MK2.get(), ION_RESONATOR_TURRET.get());
        if (module == MORTAR_TURRET.get()) return List.of(MORTAR_TURRET_MK2.get(), FIRESTORM_TURRET.get());
        if (module == SNIPER_TURRET.get()) return List.of(SNIPER_TURRET_MK2.get(), REAPER_TURRET.get());
        if (module == REPULSOR_TURRET.get()) return List.of(REPULSOR_TURRET_MK2.get(), REPULSOR_DOME_TURRET.get());
        if (module == TESLA_TURRET.get()) return List.of(TESLA_TURRET_MK2.get(), THUNDERHEAD_TURRET.get());
        return List.of();
    }

    private static RegistryObject<WorkstationItem> workstation(RegistryObject<WorkstationBlock> block) {
        return REGISTER.register(block.getId().getPath(), () -> new WorkstationItem(block.get(), new Item.Properties()));
    }

    /** Plain item with a one-line usage hint, tooltip.bastion.<key>. */
    private static Item hinted(Item.Properties properties, String key, Object... args) {
        return new Item(properties) {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable("tooltip.bastion." + key, args).withStyle(ChatFormatting.GRAY));
            }
        };
    }

    /** A damaged base: the usage hint and the tier it comes back as. */
    private static Item damaged(Item.Properties properties, String key) {
        return new Item(properties) {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable("tooltip.bastion.turret_base.tier", TurretBaseItem.tier(stack).ordinal() + 1).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("tooltip.bastion." + key).withStyle(ChatFormatting.GRAY));
            }
        };
    }

    private static RegistryObject<ModifierItem> modifier(String name) {
        RegistryObject<ModifierItem> mk1 = REGISTER.register(name, () -> new ModifierItem(new Item.Properties().stacksTo(1), 1));
        for (int mk = 2; mk <= 3; mk++) {
            int tier = mk;
            MODIFIER_TIERS.add(REGISTER.register(name + "_mk" + mk, () -> new ModifierItem(new Item.Properties().stacksTo(1), tier)));
        }
        return mk1;
    }

    // Creative tabs (user: bases, weapon modules, ammo and modules apart), sorted by item type so new items land in the
    // right tab by themselves. Tools (repair and upgrade kits, configurator, damaged bases) sit with the bases.
    public static final RegistryObject<CreativeModeTab> TAB = tab("bastion", TURRET_BASE, null,
            item -> !(item instanceof WeaponModuleItem) && !(item instanceof ModifierItem) && !isAmmo(item) && !workshop(item)
                    && !(item instanceof PartItem) && item != EMPTY_LASER_CELL.get() && item != EMPTY_PLASMA_CELL.get());
    public static final RegistryObject<CreativeModeTab> WEAPONS_TAB = tab("bastion_weapons", GUN_TURRET, "bastion",
            item -> item instanceof WeaponModuleItem);
    public static final RegistryObject<CreativeModeTab> AMMO_TAB = tab("bastion_ammo", KINETIC_ROUNDS, "bastion_weapons",
            item -> isAmmo(item) || item == EMPTY_LASER_CELL.get() || item == EMPTY_PLASMA_CELL.get());
    public static final RegistryObject<CreativeModeTab> MODULES_TAB = tab("bastion_modules", RANGE_MODULE, "bastion_ammo",
            item -> item instanceof ModifierItem);
    /** The five stations and the creative power source (PLAN Fase 9). */
    public static final RegistryObject<CreativeModeTab> WORKSHOP_TAB = tab("bastion_workshop", PART_WORKSTATION, "bastion_modules",
            BastionItems::workshop);
    public static final RegistryObject<CreativeModeTab> PARTS_TAB = tab("bastion_parts", PARTS.get(0), "bastion_workshop",
            item -> item instanceof PartItem);

    private static boolean workshop(Item item) {
        return item instanceof WorkstationItem || item == CREATIVE_POWER_SOURCE.get();
    }

    // Early modules (0.4.0): Makeshift Turret Base only.
    public static final RegistryObject<WeaponModuleItem> COBBLESTONE_TURRET = REGISTER.register("cobblestone_turret",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("cobblestone"), BaseKind.MAKESHIFT));
    public static final RegistryObject<WeaponModuleItem> SNOWBALL_REPEATER = REGISTER.register("snowball_repeater",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("snowball"), BaseKind.MAKESHIFT));
    public static final RegistryObject<WeaponModuleItem> POTATO_SHOTGUN = REGISTER.register("potato_shotgun",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("potato"), BaseKind.MAKESHIFT));
    public static final RegistryObject<WeaponModuleItem> ARROW_LAUNCHER = REGISTER.register("arrow_launcher",
            () -> new WeaponModuleItem(new Item.Properties().stacksTo(1), Bastion.id("arrow_launcher"), BaseKind.MAKESHIFT));

    /** Anything in the bastion:ammo tag (incl. Creative Ammo); tags are bound by the time a tab's contents are built. */
    private static boolean isAmmo(Item item) {
        return new ItemStack(item).is(TurretInventory.AMMO);
    }

    private static RegistryObject<CreativeModeTab> tab(String name, Supplier<? extends Item> icon, @Nullable String after, Predicate<Item> holds) {
        return TABS.register(name, () -> {
            CreativeModeTab.Builder builder = CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + name))
                    .icon(() -> icon.get().getDefaultInstance())
                    .displayItems((params, output) -> REGISTER.getEntries().stream().map(RegistryObject::get).filter(holds).forEach(item -> {
                        output.accept(item);
                        if (item instanceof TurretBaseItem base && base.kind() != BaseKind.MAKESHIFT) { // no tiers on a makeshift base; ready-made T2 and T3 bases next to the plain one (user 2026-10-07)
                            output.accept(TurretBaseItem.withTier(item, TurretTier.T2));
                            output.accept(TurretBaseItem.withTier(item, TurretTier.T3));
                        }
                    }));
            if (after != null) builder.withTabsBefore(Bastion.id(after));
            return builder.build();
        });
    }
}
