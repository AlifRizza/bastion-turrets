#!/usr/bin/env python3
"""Centres and sizes the GeckoLib item models (builtin/entity) from their geo bounds.

Re-run after resizing a model:  python3 tools/fit_item_display.py
For each display context: keep its rotation, scale the model so its longest side is TARGET blocks, and pick the
translation that puts the model's bounding-box centre on the item centre (vanilla clamps translation to +-80px).
"""
import json
import math
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bastion"
GECKO_OFFSET = 0.51  # GeoItemRenderer lifts the model origin to y 0.51 above the item corner plane
CONTEXTS = {  # rotation (deg), longest side in blocks
    "gui": ([25, 135, 0], 0.95), "ground": ([0, 0, 0], 0.45), "fixed": ([0, 90, 0], 0.85), "head": ([0, 180, 0], 0.9),
    "thirdperson_righthand": ([75, 180, 0], 0.6), "thirdperson_lefthand": ([75, 180, 0], 0.6),
    "firstperson_righthand": ([0, 170, 0], 0.7), "firstperson_lefthand": ([0, 190, 0], 0.7),
}
MODELS = {"turret_base": "turret_base", "gun_turret": "gun_turret", "gun_turret_mk2": "gun_turret", "executioner_turret": "executioner_turret", "machine_gun_turret": "machine_gun_turret",
          "machine_gun_turret_mk2": "machine_gun_turret", "autocannon_turret": "autocannon_turret", "shotgun_turret": "shotgun_turret", "shotgun_turret_mk2": "shotgun_turret", "flak_cannon_turret": "flak_cannon_turret", "anti_air_turret": "anti_air_turret", "anti_air_turret_mk2": "anti_air_turret", "skyguard_turret": "skyguard_turret", "sniper_turret": "sniper_turret", "sniper_turret_mk2": "sniper_turret", "mortar_turret_mk2": "mortar_turret", "firestorm_turret": "firestorm_turret", "oblivion_turret": "oblivion_turret", "harbinger_turret": "harbinger_turret", "reaper_turret": "reaper_turret",
          "rocket_launcher_turret": "rocket_launcher_turret", "rocket_launcher_turret_mk2": "rocket_launcher_turret", "cluster_battery_turret": "cluster_battery_turret", "large_turret_base": "large_turret_base",
          "fortress_turret_base": "fortress_turret_base",
          "missile_launcher_turret": "missile_launcher_turret", "missile_launcher_turret_mk2": "missile_launcher_turret", "flamethrower_turret": "flamethrower_turret", "flamethrower_turret_mk2": "flamethrower_turret", "blue_inferno_turret": "blue_inferno_turret",
          "tesla_turret": "tesla_turret", "tesla_turret_mk2": "tesla_turret", "thunderhead_turret": "thunderhead_turret", "laser_rifle_turret": "laser_rifle_turret", "laser_rifle_turret_mk2": "laser_rifle_turret", "laser_scythe_turret": "laser_scythe_turret", "railgun_turret": "railgun_turret", "railgun_turret_mk2": "railgun_turret", "mortar_turret": "mortar_turret",
          "repulsor_turret": "repulsor_turret", "repulsor_turret_mk2": "repulsor_turret", "repulsor_dome_turret": "repulsor_dome_turret",
          "ion_rifle_turret": "ion_rifle_turret", "ion_rifle_turret_mk2": "ion_rifle_turret", "ion_resonator_turret": "ion_resonator_turret", "plasma_repeater_turret": "plasma_repeater_turret", "plasma_repeater_turret_mk2": "plasma_repeater_turret", "hyperion_array_turret": "hyperion_array_turret", "plasma_cannon_turret": "plasma_cannon_turret", "plasma_cannon_turret_mk2": "plasma_cannon_turret", "supernova_cannon_turret": "supernova_cannon_turret", "javelin_turret": "javelin_turret", "brood_cannon_turret": "brood_cannon_turret", "hive_carrier_turret": "hive_carrier_turret",
          "part_workstation": "part_workstation", "part_assembler": "part_assembler",
          "module_workstation": "module_workstation", "ammo_workstation": "ammo_workstation", "charging_station": "charging_station",
          "satellite_uplink_t1": "satellite_uplink_t1", "satellite_uplink_t2": "satellite_uplink_t2", "satellite_uplink_t3": "satellite_uplink_t3",
          "makeshift_turret_base": "makeshift_turret_base", "cobblestone_turret": "cobblestone_turret",
          "snowball_repeater": "snowball_repeater", "potato_shotgun": "potato_shotgun", "arrow_launcher": "arrow_launcher"}
# Parts (PLAN Fase 9) show some bones of a weapon or base model: fit each to just those bones.
PARTS = json.loads((ASSETS / "parts.json").read_text())  # item model -> geo
SIZE_FACTOR = {"turret_base": 0.68, "makeshift_turret_base": 0.68, "large_turret_base": 0.8, "fortress_turret_base": 0.85, "part_workstation": 0.8, "part_assembler": 0.8,
               "module_workstation": 0.75, "ammo_workstation": 0.75, "charging_station": 0.68,
               "satellite_uplink_t1": 0.8, "satellite_uplink_t2": 0.8, "satellite_uplink_t3": 0.8}  # a block-sized model reads right a bit smaller, like vanilla's 0.625 blocks


def held_pitch():
    """Held weapons drawn at their rest elevation (WeaponModel.heldPitch, degrees up): the weapon JSON's rest_pitch inside
    its limits, for a weapon that sets one; pitch_pivot and below tilt about its pivot. Keyed by geo (an item named the
    weapon id or the id + "_turret")."""
    out = {}
    for p in sorted((ASSETS.parent.parent / "data/bastion/turret_weapons").glob("*.json")):
        d = json.loads(p.read_text())
        if d.get("rest_pitch", 0) == 0:
            continue
        rest = min(max(d["rest_pitch"], d.get("min_pitch", -30)), d.get("max_pitch", 60))
        item = next(i for i in (p.stem + "_turret", p.stem, p.stem.replace("_mk2", "_turret_mk2")) if i in MODELS)
        out[MODELS[item]] = rest
    return out


HELD_PITCH = held_pitch()


def bounds(geo, only=None, rotated=False, mk2=False):
    """Model bounds in blocks; {rotated}: turn each cube's corners by its rotation (rings of rotated segments, parts);
    the mk2_* bones count only for a Mk2 item (they are hidden on the Mk1 that shares the model)."""
    lo, hi = [1e9] * 3, [-1e9] * 3
    bones = json.loads((ASSETS / f"geo/{geo}.geo.json").read_text())["minecraft:geometry"][0]["bones"]
    parent = {b["name"]: b.get("parent") for b in bones}
    pitch_pivot = next((b["pivot"] for b in bones if b["name"] == "pitch_pivot"), None)

    def tilted(name):
        while name and name != "pitch_pivot": name = parent[name]
        return name == "pitch_pivot" and geo in HELD_PITCH and only is None  # part items draw their bones level

    for bone in bones:
        if only is not None and bone["name"] not in only or bone["name"].startswith(("mk2_", "glow_mk2_")) and not mk2:
            continue
        for c in bone.get("cubes", []):
            o, sz = c["origin"], c["size"]
            corners = [(o[0] + dx * sz[0], o[1] + dy * sz[1], o[2] + dz * sz[2]) for dx in (0, 1) for dy in (0, 1) for dz in (0, 1)]
            if rotated and c.get("rotation"):
                pv = c.get("pivot", [0, 0, 0])
                corners = [tuple(a + b for a, b in zip(rotate(tuple(v - q for v, q in zip(corner, pv)), c["rotation"]), pv)) for corner in corners]
            if tilted(bone["name"]):  # the front (-Z) goes up
                t, (_, py, pz) = math.radians(HELD_PITCH[geo]), pitch_pivot
                corners = [(x, py + (y - py) * math.cos(t) - (z - pz) * math.sin(t), pz + (z - pz) * math.cos(t) + (y - py) * math.sin(t))
                           for x, y, z in corners]
            for corner in corners:
                for i in range(3):
                    lo[i] = min(lo[i], corner[i])
                    hi[i] = max(hi[i], corner[i])
    lo[0], hi[0] = -hi[0], -lo[0]  # GeckoLib mirrors X
    return [v / 16 for v in lo], [v / 16 for v in hi]


def rotate(v, deg):
    """Vanilla ItemTransform: rotationXYZ, i.e. R = Rx * Ry * Rz applied to v."""
    x, y, z = v
    rx, ry, rz = (math.radians(a) for a in deg)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    return x, y, z


def display(geo, factor=1.0, only=None, mk2=False):
    lo, hi = bounds(geo, only, rotated=only is not None, mk2=mk2)
    centre = [(a + b) / 2 for a, b in zip(lo, hi)]
    centre[1] += GECKO_OFFSET - 0.5  # relative to the item centre
    longest = max(b - a for a, b in zip(lo, hi))
    out = {}
    for name, (rot, size) in CONTEXTS.items():
        s = round(size * factor / longest, 3)
        offset = rotate([c * s for c in centre], rot)
        t = [round(max(-80, min(80, -o * 16)), 2) for o in offset]
        out[name] = {"rotation": rot, "translation": t, "scale": [s, s, s]}
    return out


if __name__ == "__main__":
    for item, geo in MODELS.items():
        path = ASSETS / f"models/item/{item}.json"
        model = json.loads(path.read_text()) if path.exists() else {"parent": "builtin/entity", "gui_light": "side"}  # a new model
        model["display"] = display(geo, SIZE_FACTOR.get(item, 1.0), mk2=item.endswith("_mk2"))
        path.write_text(json.dumps(model, indent=2) + "\n")
        print(item, model["display"]["gui"])
    for item, part in PARTS.items():
        path = ASSETS / f"models/item/{item}.json"
        model = {"parent": "builtin/entity", "gui_light": "side", "display": display(part["model"], 0.85, set(part["bones"]))}
        path.write_text(json.dumps(model, indent=2) + "\n")
    print(len(PARTS), "parts fitted")