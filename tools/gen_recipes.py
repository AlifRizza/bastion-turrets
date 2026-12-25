#!/usr/bin/env python3
"""Survival recipes (PLAN Fase 9): the crafting table only makes the workstations; everything else is a
bastion:workstation recipe. Balance lives here (time in ticks, energy in FE per craft); re-run after editing:

    python3 tools/gen_recipes.py

Writes data/bastion/recipes/workstation/<station>/<item>.json and the four workstation crafting recipes, and removes the
old crafting-table recipes of turret items.
"""
import json
import shutil
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "src/main/resources/data/bastion/recipes"


def item(i):
    return i if ":" in i or i.startswith("#") else "minecraft:" + i


def ingredient(name, count):
    name = item(name)
    entry = {"tag": name[1:]} if name.startswith("#") else {"item": name}
    entry["count"] = count
    return entry


def recipe(station, category, result, ingredients, time, energy, count=1):
    return {"type": "bastion:workstation", "station": station, "category": item(category),
            "ingredients": [ingredient(n, c) for n, c in ingredients.items()],
            "result": {"item": item(result), "count": count} if count > 1 else {"item": item(result)},
            "time": time, "energy": energy}


B = "bastion:"
SMALL_PART, SPECIAL_PART, LARGE_PART = (100, 3000), (140, 5000), (160, 6000)

# Part Workstation: three parts per base and weapon (the old crafting recipe's materials, split up).
PARTS = {
    "turret_base": {"turret_base_plating": ({"smooth_stone": 3, "iron_ingot": 1}, SMALL_PART),
                    "turret_base_housing": ({"iron_ingot": 2, "redstone": 1}, SMALL_PART),
                    "turret_base_turntable": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "large_turret_base": {"large_base_plating": ({"iron_block": 2, "smooth_stone": 4}, LARGE_PART),
                          "large_base_housing": ({"iron_block": 2, "redstone_block": 1}, LARGE_PART),
                          "large_base_turntable": ({"iron_ingot": 4, "copper_ingot": 2, "observer": 1}, LARGE_PART)},
    "gun_turret": {"gun_barrel": ({"iron_ingot": 3, "copper_ingot": 1}, SMALL_PART),
                   "gun_receiver": ({"iron_ingot": 2, "dispenser": 1, "redstone": 1}, SMALL_PART),
                   "gun_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "machine_gun_turret": {"machine_gun_barrels": ({"iron_ingot": 3, "copper_ingot": 2}, SMALL_PART),
                           "machine_gun_receiver": ({"iron_ingot": 2, "dispenser": 2, "redstone": 1}, SMALL_PART),
                           "machine_gun_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "shotgun_turret": {"shotgun_barrels": ({"iron_ingot": 3, "gunpowder": 1}, SMALL_PART),
                       "shotgun_receiver": ({"iron_ingot": 1, "dispenser": 1, "redstone": 1}, SMALL_PART),
                       "shotgun_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "sniper_turret": {"sniper_barrel": ({"iron_ingot": 3, "copper_ingot": 1}, SMALL_PART),
                      "sniper_receiver": ({"iron_ingot": 1, "dispenser": 1, "redstone": 1}, SMALL_PART),
                      "sniper_scope_mount": ({"iron_ingot": 1, "observer": 1, "spyglass": 1}, SPECIAL_PART)},
    "rocket_launcher_turret": {"rocket_pod": ({"iron_ingot": 2, "dispenser": 2, "firework_rocket": 1}, SPECIAL_PART),
                               "rocket_pod_housing": ({"iron_ingot": 2, "redstone": 1}, SMALL_PART),
                               "rocket_launcher_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "missile_launcher_turret": {"missile_pod": ({"iron_ingot": 4, "dispenser": 2, "firework_rocket": 1}, LARGE_PART),
                                "missile_guidance_core": ({"diamond": 1, "observer": 1, "redstone_block": 1}, LARGE_PART),
                                "missile_launcher_mount": ({"iron_ingot": 4, "copper_ingot": 2}, LARGE_PART)},
    "tesla_turret": {"tesla_coil": ({"copper_block": 2, "lightning_rod": 1}, LARGE_PART),
                     "tesla_crown": ({"lightning_rod": 1, "iron_ingot": 2}, LARGE_PART),
                     "tesla_capacitor_bank": ({"diamond": 1, "redstone_block": 1, "observer": 1}, LARGE_PART)},
    "flamethrower_turret": {"flamethrower_nozzle": ({"iron_ingot": 2, "flint_and_steel": 1}, SPECIAL_PART),
                            "flamethrower_fuel_tanks": ({"iron_ingot": 3, "copper_ingot": 1}, SMALL_PART),
                            "flamethrower_housing": ({"iron_ingot": 1, "dispenser": 1, "observer": 1, "redstone": 1}, SMALL_PART)},
    "laser_rifle_turret": {"laser_focus_barrel": ({"iron_ingot": 3, "glass": 2}, SMALL_PART),
                           "laser_emitter_crystal": ({"amethyst_shard": 1, "glass": 1, "redstone": 1}, SPECIAL_PART),
                           "laser_housing": ({"iron_ingot": 1, "redstone_block": 1, "observer": 1, "dispenser": 1}, SMALL_PART)},
    "railgun_turret": {"railgun_rails": ({"iron_block": 2, "copper_block": 2, "lightning_rod": 1}, LARGE_PART),
                       "railgun_receiver": ({"diamond": 2, "redstone_block": 1, "observer": 1, "dispenser": 1}, LARGE_PART),
                       "railgun_mount": ({"iron_ingot": 4, "copper_ingot": 2, "observer": 1}, LARGE_PART)},
    "mortar_turret": {"mortar_barrel": ({"iron_block": 2, "blast_furnace": 1}, LARGE_PART),
                      "mortar_housing": ({"iron_block": 2, "smooth_stone": 4, "redstone": 2}, LARGE_PART),
                      "mortar_ring": ({"iron_ingot": 4, "copper_ingot": 2, "observer": 1}, LARGE_PART)},
    "repulsor_turret": {"repulsor_emitter": ({"iron_ingot": 2, "copper_ingot": 1, "piston": 1}, SMALL_PART),
                        "repulsor_coil": ({"copper_ingot": 2, "redstone": 2}, SMALL_PART),
                        "repulsor_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "ion_rifle_turret": {"ion_barrel": ({"iron_ingot": 2, "copper_ingot": 1, "amethyst_shard": 1}, SPECIAL_PART),
                         "ion_capacitor": ({"copper_ingot": 2, "redstone": 2, "gold_ingot": 1}, SMALL_PART),
                         "ion_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "plasma_repeater_turret": {"plasma_barrel": ({"iron_ingot": 2, "glass": 1, "glowstone_dust": 2}, SMALL_PART),
                               "plasma_chamber": ({"copper_ingot": 2, "glowstone_dust": 2, "blaze_powder": 1}, SPECIAL_PART),
                               "repeater_mount": ({"iron_ingot": 1, "observer": 1}, SMALL_PART)},
    "plasma_cannon_turret": {"plasma_cannon_core": ({"diamond": 1, "glowstone": 1, "blaze_rod": 1}, LARGE_PART),
                             "plasma_cannon_barrel": ({"iron_block": 1, "copper_block": 1}, LARGE_PART),
                             "plasma_cannon_mount": ({"iron_ingot": 4, "copper_ingot": 2, "observer": 1}, LARGE_PART)},
    # Fortress Turret Base weapons (0.5.0, PLAN "Turret 3x3"): heavy parts, assembled under the large-weapon tab.
    "anti_air_turret": {"anti_air_barrels": ({"iron_block": 2, "iron_ingot": 6}, LARGE_PART),
                        "anti_air_housing": ({"iron_block": 2, "redstone_block": 1, "observer": 1}, LARGE_PART),
                        "anti_air_mount": ({"iron_ingot": 6, "copper_ingot": 2, "redstone_block": 1}, LARGE_PART)},
    "javelin_turret": {"javelin_silo": ({"iron_block": 3, "dispenser": 1, "piston": 2}, LARGE_PART),
                       "javelin_radar": ({"diamond": 1, "observer": 2, "copper_block": 1}, LARGE_PART),
                       "javelin_mount": ({"iron_ingot": 6, "copper_ingot": 2, "redstone_block": 1}, LARGE_PART)},
    "brood_cannon_turret": {"brood_barrel": ({"iron_block": 3, "blast_furnace": 1}, LARGE_PART),
                            "brood_chamber": ({"diamond": 1, "glass": 4, "copper_block": 2}, LARGE_PART),
                            "brood_mount": ({"iron_ingot": 6, "copper_ingot": 2, "redstone_block": 1}, LARGE_PART)},
    "hive_carrier_turret": {"hive_hangar": ({"iron_block": 4, "copper_block": 2}, LARGE_PART),
                            "hive_relay": ({"diamond": 1, "observer": 2, "lightning_rod": 1}, LARGE_PART),
                            "hive_bays": ({"iron_ingot": 6, "piston": 3, "redstone_block": 1}, LARGE_PART)},
}
LARGE = {"large_turret_base", "missile_launcher_turret", "tesla_turret", "railgun_turret", "mortar_turret", "plasma_cannon_turret", "anti_air_turret"}
HUGE = {"javelin_turret", "brood_cannon_turret", "hive_carrier_turret"}  # Fortress Turret Base modules: a longer, costlier assembly
PART_COUNT = {"missile_pod": 2}  # the launcher has two pods

# Module Workstation: the old crafting recipes as ingredient counts; ammo likewise at the Ammo Workstation.
MODULE = {"range_module": "spyglass", "rapid_cycler": "clock", "damage_amplifier": "blaze_powder", "penetrator": "amethyst_shard",
          "ammo_recycler": "hopper", "coolant_loop": "packed_ice", "overclock": "redstone_block", "targeting_ai": "ender_eye"}
TOOLS = {"repair_kit": ({"iron_ingot": 2, "copper_ingot": 1, "redstone": 1}, 60, 1000, 1),
         "tier_upgrade_kit_t2": ({"gold_ingot": 4, "iron_ingot": 4, "diamond": 1}, 160, 6000, 1),
         "tier_upgrade_kit_t3": ({"diamond": 4, "netherite_scrap": 4, B + "tier_upgrade_kit_t2": 1}, 240, 12000, 1),
         "turret_configurator": ({"iron_ingot": 6, "redstone": 1, "glass_pane": 1, "comparator": 1}, 80, 1500, 1),
         "feed_hub": ({"iron_block": 1, "hopper": 2, "copper_ingot": 4, "redstone": 2}, 100, 3000, 1),
         "augment_core_mk2": ({"diamond": 2, "redstone": 4, "gold_ingot": 2}, 100, 4000, 1),
         "augment_core_mk3": ({"netherite_scrap": 1, "diamond": 2, "amethyst_shard": 2}, 140, 8000, 1)}
# Turret upgrades (0.6.0): Mk1 module + Augment Core Mk2 -> Mk2 at the Module Workstation, in a tab of their own.
MK2 = {"gun_turret_mk2": "gun_turret", "machine_gun_turret_mk2": "machine_gun_turret", "shotgun_turret_mk2": "shotgun_turret",
       "flamethrower_turret_mk2": "flamethrower_turret", "laser_rifle_turret_mk2": "laser_rifle_turret", "anti_air_turret_mk2": "anti_air_turret",
       "tesla_turret_mk2": "tesla_turret", "rocket_launcher_turret_mk2": "rocket_launcher_turret",
       "plasma_repeater_turret_mk2": "plasma_repeater_turret", "plasma_cannon_turret_mk2": "plasma_cannon_turret", "repulsor_turret_mk2": "repulsor_turret",
       "sniper_turret_mk2": "sniper_turret", "mortar_turret_mk2": "mortar_turret", "railgun_turret_mk2": "railgun_turret",
       "missile_launcher_turret_mk2": "missile_launcher_turret", "ion_rifle_turret_mk2": "ion_rifle_turret"}
# Mk3 (0.6.0): each part at the Part Workstation (its own tab), then Mk2 + Augment Core Mk3 + the parts at the Part
# Assembler, next to the other Large Base modules. target: (Mk2 module, {part: (ingredients, (time, energy))})
MK3 = {"executioner_turret": ("gun_turret_mk2", {
    "executioner_barrel": ({"iron_block": 2, "iron_ingot": 4, "obsidian": 2}, LARGE_PART),
    "executioner_scope": ({"iron_block": 1, "spyglass": 2, "redstone": 4}, LARGE_PART)}),
       # Older than the upgrades (0.2.0), a Mk3 since 0.6.4: it keeps all three of its parts.
       "repulsor_dome_turret": ("repulsor_turret_mk2", {
    "dome_core": ({"diamond": 1, "redstone_block": 1, "piston": 2}, LARGE_PART),
    "dome_pylons": ({"iron_block": 1, "copper_block": 1}, LARGE_PART),
    "dome_mount": ({"iron_ingot": 4, "copper_ingot": 2, "observer": 1}, LARGE_PART)}),
       "ion_resonator_turret": ("ion_rifle_turret_mk2", {
    "resonance_pillars": ({"iron_block": 2, "copper_block": 2, "amethyst_shard": 4}, LARGE_PART),
    "ion_sphere": ({"iron_block": 1, "diamond": 2, "ender_eye": 1, "lapis_block": 1}, LARGE_PART)}),
       "oblivion_turret": ("railgun_turret_mk2", {
    "oblivion_rails": ({"netherite_scrap": 1, "iron_block": 3, "copper_block": 3, "lightning_rod": 2}, LARGE_PART),
    "flux_capacitor": ({"redstone_block": 3, "diamond": 2, "amethyst_shard": 4}, LARGE_PART)}),
       "harbinger_turret": ("missile_launcher_turret_mk2", {
    "swarm_silo": ({"iron_block": 4, "dispenser": 4, "firework_rocket": 4}, LARGE_PART),
    "swarm_guidance_core": ({"netherite_scrap": 1, "observer": 2, "ender_eye": 2, "redstone_block": 1}, LARGE_PART)}),
       "firestorm_turret": ("mortar_turret_mk2", {
    "firestorm_barrel": ({"iron_block": 4, "copper_block": 1, "obsidian": 2}, LARGE_PART),
    "firestorm_furnace": ({"netherite_scrap": 1, "blast_furnace": 2, "blaze_rod": 3}, LARGE_PART)}),
       "reaper_turret": ("sniper_turret_mk2", {
    "reaper_barrel": ({"iron_block": 3, "iron_ingot": 4, "obsidian": 2}, LARGE_PART),
    "reaper_seeker_core": ({"iron_block": 1, "spyglass": 2, "diamond": 1, "ender_eye": 1}, LARGE_PART)}),
       "autocannon_turret": ("machine_gun_turret_mk2", {
    "autocannon_barrels": ({"iron_block": 2, "iron_ingot": 4, "copper_ingot": 2}, LARGE_PART),
    "autocannon_drum": ({"iron_block": 1, "redstone_block": 1, "hopper": 1}, LARGE_PART)}),
       "flak_cannon_turret": ("shotgun_turret_mk2", {
    "flak_barrels": ({"iron_block": 2, "iron_ingot": 4, "gunpowder": 2}, LARGE_PART),
    "flak_magazine": ({"iron_block": 1, "redstone_block": 1, "dispenser": 1}, LARGE_PART)}),
       "blue_inferno_turret": ("flamethrower_turret_mk2", {
    "blue_inferno_tanks": ({"iron_block": 2, "blaze_rod": 2, "copper_ingot": 2}, LARGE_PART),
    "blue_inferno_nozzle": ({"iron_block": 1, "blaze_powder": 4, "soul_sand": 2}, LARGE_PART)}),
       "laser_scythe_turret": ("laser_rifle_turret_mk2", {
    "laser_scythe_emitter": ({"iron_block": 1, "diamond": 2, "amethyst_shard": 4}, LARGE_PART),
    "laser_scythe_gimbal": ({"iron_block": 2, "iron_ingot": 4, "redstone": 4}, LARGE_PART)}),
       "skyguard_turret": ("anti_air_turret_mk2", {
    "skyguard_pods": ({"iron_block": 2, "iron_ingot": 4, "copper_ingot": 4}, LARGE_PART),
    "skyguard_radar": ({"iron_block": 1, "redstone": 6, "gold_ingot": 2}, LARGE_PART)}),
       "thunderhead_turret": ("tesla_turret_mk2", {
    "thunderhead_spire": ({"iron_block": 2, "copper_block": 2, "lightning_rod": 2}, LARGE_PART),
    "thunderhead_uplink": ({"iron_block": 1, "amethyst_shard": 4, "redstone_block": 1}, LARGE_PART)}),
       "cluster_battery_turret": ("rocket_launcher_turret_mk2", {
    "cluster_tubes": ({"iron_block": 2, "iron_ingot": 4, "dispenser": 2}, LARGE_PART),
    "cluster_warheads": ({"iron_block": 1, "tnt": 2, "firework_rocket": 4}, LARGE_PART)}),
       "hyperion_array_turret": ("plasma_repeater_turret_mk2", {
    "hyperion_barrels": ({"iron_block": 2, "copper_ingot": 6, "glass": 2}, LARGE_PART),
    "hyperion_core": ({"iron_block": 1, "glowstone": 2, "diamond": 2}, LARGE_PART)}),
       "supernova_cannon_turret": ("plasma_cannon_turret_mk2", {
    "supernova_barrel": ({"iron_block": 3, "copper_block": 2, "glass": 2}, LARGE_PART),
    "supernova_core": ({"netherite_scrap": 1, "glowstone": 2, "ender_eye": 2}, LARGE_PART)})}

# Turret Control Hub (PLAN "Turret Control Hub"): its own tab at the Module Workstation. result: (ingredients, time, energy, count)
HUB = {"hub_casing": ({"iron_ingot": 4, "copper_ingot": 2, "redstone": 1}, 60, 1000, 8),
       "hub_power_port": ({B + "hub_casing": 1, "redstone_block": 1, "copper_ingot": 2}, 60, 1500, 1),
       "hub_interface": ({B + "hub_casing": 1, "diamond": 1, "glass_pane": 3, "redstone": 2, "comparator": 1}, 100, 3000, 1),
       "satellite_uplink_t1": ({"iron_ingot": 3, "copper_ingot": 2, "ender_pearl": 1, "redstone": 1}, 100, 3000, 1),
       "satellite_uplink_t2": ({B + "satellite_uplink_t1": 1, "diamond": 2, "gold_ingot": 2, "ender_eye": 1}, 140, 6000, 1),
       "satellite_uplink_t3": ({B + "satellite_uplink_t2": 1, "netherite_scrap": 1, "diamond": 2, "ender_eye": 2}, 180, 10000, 1),
       "hub_connector": ({"copper_ingot": 2, "redstone": 1, "ender_pearl": 1}, 60, 1000, 4),
       "overwatch_link": ({B + "hub_connector": 1, "diamond": 2, "ender_eye": 1, "spyglass": 1, "observer": 1}, 200, 12000, 1)}
AMMO = {  # result: (ingredients, time, energy, count, tab)
    "kinetic_rounds": ({"copper_ingot": 1, "gunpowder": 1, "iron_nugget": 1}, 40, 400, 16, "kinetic_rounds"),
    "scatter_shells": ({"paper": 1, "gunpowder": 1, "copper_ingot": 1}, 40, 400, 8, "kinetic_rounds"),
    "sniper_rounds": ({"copper_ingot": 1, "gunpowder": 1, "iron_ingot": 1}, 40, 500, 8, "kinetic_rounds"),
    "rockets": ({"iron_ingot": 3, "tnt": 1, "firework_rocket": 1}, 60, 800, 4, "rockets"),
    "missiles": ({"iron_nugget": 3, "gunpowder": 1, "firework_rocket": 1}, 60, 800, 6, "rockets"),
    "fuel_canister": ({"iron_ingot": 3, "iron_nugget": 1, "#minecraft:coals": 1}, 40, 300, 3, "laser_cell"),
    "empty_laser_cell": ({"iron_ingot": 2, "glass": 1, "redstone": 1}, 40, 400, 4, "laser_cell"),
    "empty_plasma_cell": ({"iron_ingot": 2, "glass": 1, "glowstone_dust": 1}, 40, 400, 4, "laser_cell"),
    "rail_slugs": ({"iron_ingot": 2, "copper_ingot": 1, "redstone": 1}, 60, 800, 4, "kinetic_rounds"),
    "mortar_shells": ({"iron_ingot": 2, "gunpowder": 2, "#minecraft:coals": 1}, 60, 600, 4, "rockets"),
    "javelin_missile": ({"iron_ingot": 4, "tnt": 2, "firework_rocket": 1, "redstone": 2}, 100, 2000, 1, "rockets"),
    "brood_capsule": ({"iron_ingot": 3, "copper_ingot": 1, "redstone": 2, "spider_eye": 1}, 80, 1500, 1, "rockets"),
    "hive_drone": ({"iron_ingot": 2, "copper_ingot": 2, "redstone": 1, "feather": 1}, 100, 2500, 1, "rockets"),
}
# Charging Station: ammo that stores energy.
CHARGE = {"laser_cell": ({B + "empty_laser_cell": 1}, 60, 3000, 1), "plasma_cell": ({B + "empty_plasma_cell": 1}, 80, 4000, 1)}

WORKSTATIONS = {  # crafting table: pattern, key
    "part_workstation": (["PSP", "RCR", "III"], {"P": "piston", "S": "smithing_table", "R": "redstone", "C": "crafting_table", "I": "iron_ingot"}),
    "part_assembler": (["SWS", "RDR", "BIB"], {"S": "sticky_piston", "W": B + "part_workstation", "R": "redstone", "D": "diamond",
                                               "B": "iron_block", "I": "iron_ingot"}),
    "module_workstation": (["GQG", "RCR", "III"], {"G": "gold_ingot", "Q": "quartz", "R": "redstone", "C": "crafting_table", "I": "iron_ingot"}),
    "ammo_workstation": (["IPI", "GCG", "III"], {"P": "piston", "G": "gunpowder", "C": "crafting_table", "I": "iron_ingot"}),
    "charging_station": (["ILI", "RCR", "IBI"], {"L": "lightning_rod", "R": "redstone", "C": "copper_block", "B": "redstone_block",
                                                 "I": "iron_ingot"}),
}

# Early game (0.4.0): crafting-table recipes, all with iron.
EARLY = {
    "makeshift_turret_base": (["CIC", "LIL", "CIC"], {"C": "cobblestone", "I": "iron_ingot", "L": "#minecraft:logs"}),
    "cobblestone_turret": (["CSC", "ICI", "P P"], {"C": "cobblestone", "S": "string", "I": "iron_ingot", "P": "#minecraft:planks"}),
    "snowball_repeater": (["SBS", "IPI", "PIP"], {"S": "stick", "B": "snow_block", "I": "iron_ingot", "P": "#minecraft:planks"}),
    "potato_shotgun": (["IOI", "IHI", "P P"], {"O": "potato", "H": "leather", "I": "iron_ingot", "P": "#minecraft:planks"}),
    "arrow_launcher": (["PXP", "IPI", " I "], {"X": "crossbow", "I": "iron_ingot", "P": "#minecraft:planks"}),
}

# Crafting-table recipes that the workstations replace.
OLD = ["turret_base", "large_turret_base", "turret_base_from_damaged", "large_turret_base_from_damaged", "gun_turret",
       "machine_gun_turret", "shotgun_turret", "sniper_turret", "rocket_launcher_turret", "missile_launcher_turret", "tesla_turret",
       "flamethrower_turret", "laser_rifle_turret", *MODULE, "choke_module", *TOOLS, "kinetic_rounds", "scatter_shells",
       "sniper_rounds", "rockets", "missiles", "fuel_canister"]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main():
    out = DATA / "workstation"
    shutil.rmtree(out, ignore_errors=True)
    n = 0
    for target, parts in PARTS.items():
        for part, (ingredients, (time, energy)) in parts.items():
            write(out / "part_workstation" / f"{part}.json", recipe("part_workstation", B + target, B + part, ingredients, time, energy))
            n += 1
        tab = "turret_base" if target.endswith("base") else "missile_launcher_turret" if target in LARGE | HUGE else "gun_turret"
        time, energy = (400, 25000) if target in HUGE else (300, 15000) if target in LARGE else (160, 5000) if target == "turret_base" else (200, 8000)
        write(out / "part_assembler" / f"{target}.json", recipe("part_assembler", B + tab, B + target,
                                                                {B + p: PART_COUNT.get(p, 1) for p in parts}, time, energy))
        n += 1
    write(out / "part_assembler" / "turret_base_from_damaged.json", recipe("part_assembler", B + "turret_base", B + "turret_base",
                                                                         {B + "damaged_turret_base": 1, B + "repair_kit": 1}, 160, 4000))
    write(out / "part_assembler" / "large_turret_base_from_damaged.json", recipe("part_assembler", B + "turret_base", B + "large_turret_base",
                                                                               {B + "damaged_large_turret_base": 1, B + "repair_kit": 2}, 240, 8000))
    # Fortress Turret Base (0.5.0): its own frame (listed under the Large Base tab: no new tab) plus Large Base parts.
    write(out / "part_workstation" / "fortress_frame.json", recipe("part_workstation", B + "large_turret_base", B + "fortress_frame",
                                                                  {"iron_block": 4, "diamond": 1, "redstone_block": 1}, 200, 8000))
    write(out / "part_assembler" / "fortress_turret_base.json", recipe("part_assembler", B + "turret_base", B + "fortress_turret_base",
                                                                     {B + "fortress_frame": 1, B + "large_base_plating": 2, B + "large_base_housing": 1,
                                                                      B + "large_base_turntable": 1}, 400, 25000))
    write(out / "part_assembler" / "fortress_turret_base_from_damaged.json", recipe("part_assembler", B + "turret_base", B + "fortress_turret_base",
                                                                                  {B + "damaged_fortress_turret_base": 1, B + "repair_kit": 3}, 300, 12000))
    n += 3
    for module, core in MODULE.items():
        write(out / "module_workstation" / f"{module}.json", recipe("module_workstation", B + "range_module", B + module,
                                                                  {"iron_nugget": 4, "redstone": 2, "copper_ingot": 2, core: 1}, 80, 2000))
    write(out / "module_workstation" / "choke_module.json", recipe("module_workstation", B + "choke_module", B + "choke_module",
                                                                 {"iron_nugget": 4, "redstone": 2, "copper_ingot": 2, "hopper": 1}, 80, 2000))
    write(out / "module_workstation" / "autoloader.json", recipe("module_workstation", B + "choke_module", B + "autoloader",
                                                               {"iron_nugget": 4, "redstone": 2, "copper_ingot": 2, "piston": 1}, 80, 2000))
    # Mk2 / Mk3 (PLAN 4.6): upgrade the tier below at the Module Workstation, listed under the same tab as the Mk1.
    for module in [*MODULE, "choke_module", "autoloader"]:
        tab = B + ("choke_module" if module in ("choke_module", "autoloader") else "range_module")
        write(out / "module_workstation" / f"{module}_mk2.json", recipe("module_workstation", tab, B + f"{module}_mk2",
                                                                      {B + module: 1, "diamond": 2, "redstone": 4}, 100, 4000))
        write(out / "module_workstation" / f"{module}_mk3.json", recipe("module_workstation", tab, B + f"{module}_mk3",
                                                                      {B + f"{module}_mk2": 1, "netherite_scrap": 1, "diamond": 2, "amethyst_shard": 1},
                                                                      140, 8000))
        n += 2
    for tool, (ingredients, time, energy, count) in TOOLS.items():
        write(out / "module_workstation" / f"{tool}.json", recipe("module_workstation", B + "repair_kit", B + tool, ingredients, time, energy, count))
    for mk2, mk1 in MK2.items():
        write(out / "module_workstation" / f"{mk2}.json", recipe("module_workstation", B + "augment_core_mk2", B + mk2,
                                                               {B + mk1: 1, B + "augment_core_mk2": 1}, 100, 4000))
    n += len(MK2)
    for target, (mk2, parts) in MK3.items():
        for part, (ingredients, (time, energy)) in parts.items():
            write(out / "part_workstation" / f"{part}.json", recipe("part_workstation", B + target, B + part, ingredients, time, energy))
        write(out / "part_assembler" / f"{target}.json", recipe("part_assembler", B + "missile_launcher_turret", B + target,
                                                                {B + mk2: 1, B + "augment_core_mk3": 1, **{B + p: 1 for p in parts}}, 300, 15000))
        n += len(parts) + 1
    for part, (ingredients, time, energy, count) in HUB.items():
        write(out / "module_workstation" / f"{part}.json", recipe("module_workstation", B + "hub_interface", B + part, ingredients, time, energy, count))
    n += len(HUB)
    for ammo, (ingredients, time, energy, count, tab) in AMMO.items():
        write(out / "ammo_workstation" / f"{ammo}.json", recipe("ammo_workstation", B + tab, B + ammo, ingredients, time, energy, count))
    for cell, (ingredients, time, energy, count) in CHARGE.items():
        write(out / "charging_station" / f"{cell}.json", recipe("charging_station", B + cell, B + cell, ingredients, time, energy, count))
    n += 2 + len(MODULE) + 1 + len(TOOLS) + len(AMMO) + len(CHARGE)
    for station, (pattern, key) in WORKSTATIONS.items():
        write(DATA / f"{station}.json", {"type": "bastion:research_shaped", "category": "misc", "pattern": pattern,  # 0.6.0: needs Workstations researched
                                        "key": {k: {"item": item(v)} for k, v in key.items()}, "result": {"item": B + station, "count": 1}})
    for result, (pattern, key) in EARLY.items():
        write(DATA / f"{result}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                                       "key": {k: ({"tag": v[1:]} if v.startswith("#") else {"item": item(v)}) for k, v in key.items()},
                                       "result": {"item": B + result, "count": 1}})
    # The Turret Codex (0.6.0): always craftable, it explains why the rest needs research.
    write(DATA / "turret_codex.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                       "ingredients": [{"item": item(v)} for v in ("book", "iron_ingot", "redstone")],
                                       "result": {"item": B + "turret_codex", "count": 1}})
    removed = [name for name in OLD if (DATA / f"{name}.json").exists()]
    for name in removed:
        (DATA / f"{name}.json").unlink()
    print(f"{n} workstation recipes, {len(WORKSTATIONS)} workstation and {len(EARLY)} early crafting recipes, removed {len(removed)} old recipes")


if __name__ == "__main__":
    main()