#!/usr/bin/env python3
"""Procedural texture generator for Bastion Turrets (docs/PLAN.md 5.4, 6.5, 7.5 and 9 "Aset").

Every texture is a pure function of fixed seeds, so re-running reproduces identical PNGs.
- Sprites (items, GUI): functions returning an RGBA float array, listed in TEXTURES.
- Blockbench models: paint_model() reads the exported geo.json and paints every UV face with the
  material of its bone (MODEL_MATERIALS), giving <name>.png plus the emissive <name>_e.png.
  Re-run after every model export.

    pip install numpy pillow
    python3 tools/gen_textures.py
"""
import json
import math
from functools import cache
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bastion"
OUT = ASSETS / "textures"


def rgb(hex_code):
    return np.array([int(hex_code[i:i + 2], 16) for i in (0, 2, 4)], dtype=float) / 255


# Palette, PLAN 7.5: off-white matte panels, graphite frame, small metal accents, per-weapon energy colour.
PANEL = rgb("D9DDE2")
GRAPHITE = rgb("2A2E35")
METAL = rgb("8A929C")
EMITTER = rgb("EEF6FF")
KINETIC = rgb("BDEBFF")
MAGENTA = rgb("FF4FD8")
OUTLINE = rgb("15181D")

# GUI palette
UI_BG = rgb("1E232A")
UI_EDGE = rgb("3C4550")
UI_LIGHT = rgb("5F6B79")
UI_SLOT = rgb("111418")
UI_ACCENT = rgb("9FC4E8")


# --- primitives -------------------------------------------------------------------------------

def noise(shape, amount, seed):
    """Per-pixel brightness jitter that breaks up flat fills."""
    return 1 + np.random.default_rng(seed).normal(0, amount, shape)


def rect(img, x, y, w, h, colour):
    img[y:y + h, x:x + w, :3] = colour
    img[y:y + h, x:x + w, 3] = 1


def pixel_art(rows, palette, size=16):
    """Hand-placed pixels: one character per pixel, '.' is transparent."""
    img = np.zeros((size, size, 4))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                rect(img, x, y, 1, 1, palette[ch])
    return img


def outline(img, colour):
    """1px outline around every opaque pixel (4-neighbour), the usual Minecraft item readability trick."""
    solid = img[..., 3] > 0
    grown = solid.copy()
    grown[1:] |= solid[:-1]
    grown[:-1] |= solid[1:]
    grown[:, 1:] |= solid[:, :-1]
    grown[:, :-1] |= solid[:, 1:]
    ring = grown & ~solid
    img[ring, :3] = colour
    img[ring, 3] = 1
    return img


def stamp(img, sprite, x, y):
    """Copies the opaque pixels of `sprite` (a list of rows) onto img at (x, y)."""
    h, w = len(sprite.rows), len(sprite.rows[0])
    part = pixel_art(sprite.rows, sprite.palette, size=max(w, h))[:h, :w]
    mask = part[..., 3] > 0
    img[y:y + h, x:x + w][mask] = part[mask]


class Sprite:
    def __init__(self, rows, palette):
        self.rows, self.palette = rows, palette


# --- model painter ----------------------------------------------------------------------------

# Material per bone of each Blockbench model. Every bone that owns cubes must be listed.
MODEL_MATERIALS = {
    "turret_base": {"plinth": "hex", "buttress": "armor", "body": "armor", "glow_windows": "status",
                    "status_light": "status", "deck": "frame", "energy_ring": "status", "weapon_mount": "steel",
                    "armor_t2": "hex", "fins_t3": "frame", "glow_fins_t3": "status"},
    "gun_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter",
                   "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                   "glow_barrel": "emitter", "muzzle_brake": "steel", "bore": "bore",
                   "mk2_armor": "armor", "mk2_mag": "hex", "mk2_shroud": "hex", "mk2_stripe": "hazard"},
    "executioner_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter",
                           "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                           "glow_barrel": "emitter", "muzzle_brake": "steel", "bore": "bore"},
    "machine_gun_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex",
                           "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "fan": "steel", "sensor": "steel",
                           "glow_lens": "emitter", "barrel_cluster": "frame", "glow_barrels": "emitter",
                           "mk2_armor": "armor", "mk2_ammo": "hex", "mk2_stripe": "hazard"},
    "autocannon_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "drum": "steel",
                          "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter",
                          "barrel_cluster": "frame", "bores": "bore", "glow_barrels": "emitter"},
    "anti_air_turret": {"yaw_pivot": "armor", "body": "armor", "body_frame": "steel", "glow_strips": "emitter", "sensor": "steel",
                        "glow_lens": "emitter", "pod_l": "hex", "pod_r": "hex", "barrels_l": "frame", "barrels_r": "frame",
                        "bores_l": "bore", "bores_r": "bore", "glow_pod_l": "emitter", "glow_pod_r": "emitter",
                        "mk2_armor_l": "armor", "mk2_armor_r": "armor", "mk2_stripe": "hazard"},
    "flak_cannon_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "magazine": "steel",
                           "shells": "shell", "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "sensor": "steel",
                           "glow_lens": "emitter", "barrel_0": "frame", "ports": "bore", "glow_barrel": "emitter", "bore": "bore"},
    "shotgun_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "frame", "glow_strips": "emitter",
                       "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                       "muzzle_shroud": "armor", "bores": "bore", "glow_barrel": "emitter", "pump": "steel",
                       "mk2_heatshield": "hex", "mk2_shells": "steel", "mk2_stripe": "hazard"},
    "sniper_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter",
                      "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                      "glow_barrel": "emitter", "muzzle_brake": "steel", "bore": "bore",
                      "mk2_suppressor": "steel", "glow_mk2_slits": "emitter", "mk2_designator": "hex", "glow_mk2_eye": "emitter",
                      "mk2_armor": "armor", "mk2_stripe": "hazard"},
    "reaper_turret": {"yaw_pivot": "armor", "glow_arms": "emitter", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter", "magazine": "frame",
                      "stock": "frame", "vent_l": "vent", "vent_r": "vent", "barrel_0": "frame", "muzzle_brake": "steel", "glow_barrel": "emitter", "bore": "bore",
                      **{f"vane_{i}": "steel" for i in range(4)}, **{f"glow_vane_{i}": "emitter" for i in range(4)}, "sensor": "steel", "glow_lens": "emitter"},
    "rocket_launcher_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "tubes": "frame",
                               "bores": "bore", "rocket_0": "steel", "rocket_1": "steel", "rocket_2": "steel",
                               "rocket_3": "steel", "glow_strips": "emitter", "vent_l": "vent",
                               "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter",
                               "mk2_armor": "armor", "mk2_mag": "hex", "mk2_stripe": "hazard"},
    "cluster_battery_turret": {"yaw_pivot": "armor", "glow_fork": "emitter", "axle": "steel", "body": "hex", "frames": "frame", "tubes": "armor",
                               "bores": "bore", "glow_rings": "emitter", **{f"rocket_{i}": "steel" for i in range(4)},
                               **{f"band_{i}": "warhead" for i in range(4)}, "sensor": "steel", "glow_lens": "emitter"},
    "entity/turret_cluster_rocket": {"body": "armor", "nose": "steel", "band": "warhead", "fins": "frame", "glow_nozzle": "emitter"},
    "entity/turret_rocket": {"body": "armor", "nose": "steel", "fins": "frame", "glow_nozzle": "emitter"},
    "entity/turret_missile": {"body": "steel", "nose": "armor", "fins": "frame", "glow_nozzle": "emitter"},
    "entity/turret_firestorm_shell": {"body": "armor", "nose": "warhead", "fins": "frame", "glow_nozzle": "emitter"},
    "entity/turret_mortar_shell": {"body": "armor", "nose": "steel", "fins": "frame", "glow_nozzle": "emitter"},
    "entity/turret_javelin": {"body": "steel", "nose": "armor", "glow_nose": "emitter", "fins": "frame", "nozzle": "bore"},
    "entity/turret_brood_capsule": {"base": "frame", "glow_core": "emitter", "leaf_0": "armor", "leaf_1": "armor", "leaf_2": "armor"},
    "entity/hive_drone": {"body": "armor", "gun": "steel", "glow_status": "emitter", **{f"fan_{i}": "frame" for i in range(4)}},
    "hive_carrier_turret": {"hive": "hex", "hive_frame": "armor", "bays": "bore", "glow_bays": "emitter", "glow_strips": "emitter",
                            "relay": "steel", "sensor": "frame", "glow_antenna": "emitter", "racks": "frame",
                            **{f"dock_{i}": "armor" for i in range(9)}, **{f"glow_dock_{i}": "emitter" for i in range(9)},
                            **{f"build_{p}": "armor" for p in range(3)}, **{f"build_{p}_{n}": "armor" for p in range(3) for n in range(3)},
                            **{f"glow_build_{p}": "emitter" for p in range(3)}, **{f"glow_build_{p}_lit": "emitter" for p in range(3)}},
    "entity/brood_spider": {"body": "armor", "head": "steel", "glow_eyes": "emitter", "fangs": "steel", "glow_strip": "emitter",
                            **{f"leg_{s}{i}": "frame" for s in "lr" for i in range(3)}},
    "brood_cannon_turret": {"yaw_pivot": "armor", "glow_windows": "emitter", "brood": "steel", "glow_strips": "emitter", "vent_l": "vent",
                            "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "loader": "frame", "loader_capsule": "steel",
                            "axle": "steel", "body": "frame", "barrel_0": "steel", "glow_barrel": "emitter", "bore": "bore"},
    "skyguard_turret": {"deck": "hex", "glow_deck": "emitter", "core": "armor", "yaw_pivot": "steel", "array": "frame", "glow_radar": "emitter",
                        **{f"{bone}_{i}": material for i in range(3) for bone, material in (("pedestal", "armor"), ("pod_yaw", "steel"),
                           ("pod_pitch", "hex"), ("hazard", "hazard"), ("glow_pod", "emitter"), ("barrels", "frame"), ("bores", "bore"))}},
    "javelin_turret": {"deck": "hex", "silo": "armor", "well": "bore", "glow_strips": "emitter", "door_l": "frame",
                       "door_r": "frame", "vent_l": "vent", "vent_r": "vent", "round": "steel", "yaw_pivot": "armor",
                       "sensor": "steel", "glow_lens": "emitter"},
    "mortar_turret": {"yaw_pivot": "armor", "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "sensor": "steel",
                      "glow_lens": "emitter", "axle": "steel", "body": "frame", "barrel_0": "steel", "glow_barrel": "emitter",
                      "bore": "bore", "mk2_drums": "steel", "glow_mk2_noses": "emitter", "mk2_muzzle": "frame", "glow_mk2_muzzle": "emitter",
                      "mk2_armor": "armor", "mk2_stripe": "hazard"},
    "oblivion_turret": {"yaw_pivot": "armor", "yaw_frame": "frame", "glow_strips": "emitter", "axle": "steel", "body": "armor", "bands": "steel", "vent_l": "vent", "vent_r": "vent",
                        "sensor": "steel", "glow_lens": "emitter", "glow_body": "emitter", "capacitor": "frame", "cans": "steel", "glow_capacitor": "emitter", "barrel_0": "steel",
                        "spines": "frame", "glow_channel": "emitter", "coils": "hex", "coil_rims": "steel", "coil_spokes": "frame", **{f"glow_coil_{i}": "emitter" for i in range(6)},
                        **{f"claw_{i}": "armor" for i in range(4)}, **{f"glow_claw_{i}": "emitter" for i in range(4)}},
    "harbinger_turret": {"yaw_pivot": "armor", "tower": "hex", "tower_bands": "steel", "glow_tower": "emitter", "radar": "steel", "glow_radar": "emitter",
                         **{f"lid_t{r}": "armor" for r in range(4)}, **{f"lid_{p}_{r}": "armor" for p in range(4) for r in range(2)},
                         **{f"{b}_{n}": m for n in "t0123" for b, m in (("wells", "bore"), ("missiles", "armor"), ("tips", "warhead"))},
                         **{f"{b}_{n}": m for n in range(4) for b, m in (("pod", "hex"), ("pod_bands", "steel"), ("glow_pod", "emitter"), ("corner", "frame"), ("mast", "steel"),
                            ("glow_corner", "emitter"), ("glow_warn", "emitter"))}},
    "firestorm_turret": {"yaw_pivot": "armor", "yaw_frame": "frame", "glow_strips": "emitter", "axle": "steel", "body": "armor", "bands": "steel", "wheel": "warhead",
                         "glow_furnace": "emitter", "barrel_0": "frame", "bell": "steel", "fins": "hex", "glow_barrel": "emitter", "bore": "bore", "glow_bore": "emitter", "rams": "steel",
                         **{f"{b}_{n}": m for n in "lr" for b, m in (("stack", "frame"), ("stackbands", "steel"), ("glow_stack", "emitter"), ("flap", "vent"))}},
    "large_turret_base": {"plinth": "hex", "body": "armor", "glow_windows": "status", "status_light": "status",
                          "deck": "frame", "energy_ring": "status", "weapon_mount": "steel", "armor_t2": "hex",
                          "fins_t3": "frame", "glow_fins_t3": "status"},
    "fortress_turret_base": {"plinth": "hex", "body": "armor", "buttress": "armor", "glow_windows": "status",
                             "status_light": "status", "deck": "frame", "energy_ring": "status", "weapon_mount": "steel",
                             "armor_t2": "hex", "vents_t2": "vent", "fins_t3": "frame", "glow_fins_t3": "status"},
    "missile_launcher_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "pod_l": "armor", "pod_r": "armor",
                                "pod_l_bores": "bore", "pod_r_bores": "bore", "glow_pod_l": "emitter", "glow_pod_r": "emitter",
                                **{f"missile_{i}": "steel" for i in range(16)}, "sensor": "steel", "glow_lens": "emitter",
                                "glow_strips": "emitter", **{f"{b}_{n}": m for n in "lr" for b, m in (("mk2_pod", "hex"), ("mk2_stripe", "hazard"),
                                   ("glow_mk2_pod", "emitter"), ("mk2_bores", "bore"))}},
    "blue_inferno_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "tanks": "steel",
                            "glow_tanks": "emitter", "feed": "frame", "barrel_0": "frame", "heatshield": "hex", "glow_barrel": "emitter",
                            "nozzle": "steel", "bore": "bore", "glow_guides": "emitter", "igniter": "frame", "glow_igniter": "emitter",
                            "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter"},
    "flamethrower_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "tanks": "steel",
                            "feed": "frame", "barrel_0": "frame", "glow_barrel": "emitter", "nozzle": "steel", "bore": "bore",
                            "igniter": "frame", "glow_igniter": "emitter", "glow_strips": "emitter", "vent_l": "vent",
                            "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter",
                            "mk2_heatshield": "hex", "mk2_armor": "armor", "mk2_tank": "steel", "mk2_stripe": "hazard"},
    "laser_scythe_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter",
                            "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                            "focus_rings": "steel", "glow_focus": "emitter", "emitter": "steel", "glow_emitter": "emitter"},
    "laser_rifle_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "glow_strips": "emitter",
                           "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                           "focus_rings": "steel", "glow_focus": "emitter", "emitter": "steel", "glow_emitter": "emitter",
                           "mk2_armor": "hex", "mk2_shroud": "armor", "mk2_stripe": "hazard"},
    "railgun_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "hex", "drum": "steel", "drum_mount": "frame",
                       "glow_drum": "emitter", "glow_strips": "emitter", "vent_l": "vent", "vent_r": "vent", "sensor": "steel",
                       "glow_lens": "emitter", "barrel_0": "frame", "coils": "armor", **{f"glow_coil_{i}": "emitter" for i in range(5)},
                       "glow_channel": "emitter", "mk2_armor": "hex", "mk2_brake": "steel", "mk2_bottles": "steel", "glow_mk2_bottles": "emitter",
                       "mk2_stripe": "hazard"},
    # workstations (PLAN Fase 9)
    "part_workstation": {"frame": "frame", "body": "armor", "top": "hex", "tools": "steel", "glow_drawers": "emitter",
                         "screen": "frame", "glow_screen": "emitter", "carriage": "steel", "spindle": "frame",
                         "glow_spindle": "emitter"},
    "part_assembler": {"base": "hex", "frame": "frame", "glow_frame": "emitter", "turntable": "steel", "glow_turntable": "emitter",
                       "scanner": "steel", "glow_scanner": "emitter", "mount_l": "armor", "mount_r": "armor", "arm_l": "steel",
                       "arm_r": "steel", "fore_l": "frame", "fore_r": "frame", "glow_torch_l": "emitter", "glow_torch_r": "emitter",
                       "console": "armor", "glow_console": "emitter"},
    "module_workstation": {"body": "armor", "frame": "frame", "desk": "hex", "glow_body": "emitter", "glow_screen": "emitter",
                           "gantry": "steel", "head": "frame", "glow_head": "emitter"},
    "ammo_workstation": {"body": "armor", "frame": "frame", "table": "hex", "vents": "vent", "glow_body": "emitter",
                         "ram": "steel", "glow_ram": "emitter"},
    "charging_station": {"body": "armor", "plate": "hex", "glow_plate": "emitter", "cradle": "frame", "pylons": "steel",
                         "coils": "frame", "glow_tips": "emitter"},
    "repulsor_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "frame", "glow_strips": "emitter",
                        "barrel_0": "frame", "glow_coil_0": "emitter", "glow_coil_1": "emitter", "glow_coil_2": "emitter",
                        "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter",
                        "mk2_ring": "steel", "mk2_pods": "hex", "glow_mk2_pods": "emitter", "mk2_armor": "armor", "mk2_stripe": "hazard"},
    "repulsor_dome_turret": {"yaw_pivot": "armor", "body": "hex", "glow_strips": "emitter", "pylons": "steel", "dome_ring": "frame",
                             "glow_orb": "emitter", "sensor": "steel", "glow_lens": "emitter"},
    "ion_rifle_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "frame", "glow_strips": "emitter",
                         "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "barrel_0": "frame",
                         "coils": "steel", "glow_coils": "emitter", "glow_tip": "emitter", "mk2_prongs": "frame", "glow_mk2_prongs": "emitter",
                         "mk2_cans": "copper", "glow_mk2_cans": "emitter", "mk2_stripe": "hazard"},
    "ion_resonator_turret": {"deck": "hex", "glow_deck": "emitter", "pedestal": "armor", "coils": "copper", "glow_throat": "emitter", "glow_sphere": "emitter",
                             "cradle_a": "steel", "cradle_b": "steel", "carousel": "steel", "carousel_rim": "frame",
                             **{f"{bone}_{i}": material for i in range(4) for bone, material in (("pillar", "armor"), ("cans", "copper"), ("glow_pillar", "emitter"),
                                ("head", "armor"), ("headcap", "steel"), ("glow_head", "emitter"))}},
    "plasma_repeater_turret": {"yaw_pivot": "armor", "axle": "steel", "body": "armor", "body_frame": "frame", "chamber": "hex",
                               "glow_chamber": "emitter", "glow_strips": "emitter", "barrel_0": "steel", "bore": "bore",
                               "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter",
                               "mk2_shroud": "frame", "mk2_armor": "armor", "mk2_tank": "hex", "mk2_stripe": "hazard"},
    "hyperion_array_turret": {"yaw_pivot": "armor", "glow_arms": "emitter", "axle": "steel", "glow_core": "emitter", "cage": "hex", "rear": "frame", "rear_bore": "bore",
                              "glow_rear": "emitter", "vent_l": "frame", "vent_r": "frame", "glow_vent_l": "emitter", "glow_vent_r": "emitter", "collar": "armor",
                              "barrel_cluster": "steel", "rings": "armor", "bores": "bore", "glow_spine": "emitter", "glow_barrels": "emitter", "sensor": "steel", "glow_lens": "emitter"},
    "plasma_cannon_turret": {"yaw_pivot": "armor", "hull_plates": "hex", "rivets": "steel", "dome": "steel", "glow_strips": "emitter",
                             "vent_l": "vent", "vent_r": "vent", "sensor": "steel", "glow_lens": "emitter", "body": "armor",
                             "barrel_0": "steel", "coils": "frame", "glow_coils": "emitter", "bore": "bore",
                             "mk2_claws": "armor", "mk2_coils": "copper", "mk2_tanks": "hex", "glow_mk2_tanks": "emitter", "mk2_stripe": "hazard"},
    "supernova_cannon_turret": {"yaw_pivot": "armor", "plates": "hex", "glow_strips": "emitter", "glow_deck": "emitter", "axle": "steel", "body": "armor", "drum_ribs": "frame",
                                "glow_drum": "emitter", "throat": "bore", "glow_throat": "emitter", "rear_bore": "bore", "glow_rear": "emitter", "prongs": "steel", "claws": "armor",
                                "prong_armor": "hex", "glow_prongs": "emitter", **{f"gyro_{i}": "frame" for i in range(3)}, **{f"glow_gyro_{i}": "emitter" for i in range(3)},
                                "glow_orb": "emitter", "vent_l": "frame", "vent_r": "frame", "glow_vent_l": "emitter", "glow_vent_r": "emitter", "sensor": "steel", "glow_lens": "emitter"},
    "thunderhead_turret": {"deck": "hex", "glow_deck": "emitter", "obelisk": "armor", "coils": "copper", "glow_seams": "emitter",
                           "pylons": "steel", "glow_pylons": "emitter", "halo_0": "frame", "halo_1": "frame", "halo_2": "frame",
                           "glow_halo_0": "emitter", "glow_halo_1": "emitter", "glow_halo_2": "emitter", "crown": "steel", "glow_crown": "emitter"},
    "tesla_turret": {"yaw_pivot": "armor", "body": "hex", "body_frame": "frame", "glow_strips": "emitter", "column": "steel",
                     "coil": "frame", "glow_coil": "emitter", "crown": "armor", "glow_crown": "emitter", "terminal": "steel",
                     "glow_terminal": "emitter", "electrodes": "steel", "glow_electrodes": "emitter", "sensor": "steel",
                     "glow_lens": "emitter", "mk2_armor": "armor", "mk2_stripe": "hazard"},
    **{f"satellite_uplink_t{tier}": {"base": "hex", "mast": "steel", "collars": "frame", "servo": "armor", "glow_servo": "emitter",
                                     "head": "frame", "dish": "armor", "dish_rim": "frame", "feed": "steel", "glow_beacon": "emitter",
                                     **({"antenna": "steel"} if tier >= 2 else {}), **({"glow_beacons": "emitter"} if tier == 3 else {})}
       for tier in (1, 2, 3)},
    # early game (PLAN "Turret early game"): rustic materials, no emitter anywhere
    "makeshift_turret_base": {"plinth": "stone", "body": "wood", "posts": "wood_dark", "rope": "rope", "deck": "wood",
                              "bands": "iron_band", "rivets": "rivet", "weapon_mount": "wood_dark", "mount_plate": "iron_band"},
    **{name: {"yaw_pivot": "wood", "yoke_iron": "iron_band", "yoke_rivets": "rivet", "axle": "iron_band", **bones} for name, bones in {
        "cobblestone_turret": {"body": "wood", "body_iron": "iron_band", "body_rivets": "rivet", "spring": "spring",
                               "barrel_0": "wood_dark", "barrel_iron": "iron_band", "barrel_rivets": "rivet", "bore": "bore",
                               "stone_load": "stone"},
        "snowball_repeater": {"body": "wood", "body_iron": "iron_band", "hopper": "wood_dark", "hopper_iron": "iron_band",
                              "snow": "snow", "drum": "wood_dark", "drum_iron": "iron_band", "barrel_0": "iron", "bores": "bore",
                              "gear": "iron", "crank": "iron_band", "crank_handle": "wood"},
        "potato_shotgun": {"body": "wood", "tank": "iron_band", "tank_rivets": "rivet", "straps": "leather", "pump_barrel": "iron",
                           "pump": "rivet", "pump_handle": "wood", "pump_grips": "leather", "barrel_0": "iron", "bore": "bore"},
        "arrow_launcher": {"wheels": "wood_dark", "wheel_iron": "iron_band", "shafts": "wood", "body": "wood", "barrel_0": "wood",
                           "box_face": "wood_dark", "holes": "bore", "body_iron": "iron_band", "body_rivets": "rivet", "slider": "wood",
                           "slider_iron": "iron_band", "arrows": "wood", "arrowheads": "rivet", "fletching": "feather",
                           "bow_l": "wood_dark", "string_l": "rope", "bow_r": "wood_dark", "string_r": "rope", "windlass": "rope",
                           "windlass_spokes": "wood_dark"}}.items()},
}


# Model palette (redesign 2026-10-06, user: "jangan warna-warni"): gunmetal hard-surface, one cyan glow for
# every turret. Weapon identity lives in the VFX colours, not on the models.
GUNMETAL = rgb("4E555E")
STEEL = rgb("858E99")
DARKSTEEL = rgb("272B30")
BORE = rgb("111316")
GLOW_BASE = rgb("2E9FBF")  # emitter texels as seen without the emissive layer
STATUS_BASE = rgb("3A4046")  # base glow texels: neutral, the translucent health glow (cyan/yellow/red) must not mix with cyan
# v1 material names still map, so an unconverted model keeps painting
MATERIAL_ALIASES = {"panel": "armor", "panel_plain": "armor", "graphite": "frame", "metal": "steel"}
MATERIAL_COLOURS = {"armor": GUNMETAL, "hex": GUNMETAL, "frame": DARKSTEEL, "steel": STEEL, "vent": DARKSTEEL,
                    "bore": BORE, "emitter": GLOW_BASE, "status": STATUS_BASE,
                    "hazard": rgb("E8B23A"),  # Mk2 rank band (0.6.0): yellow and dark diagonal stripes
                    "shell": rgb("B8322A"),  # Flak Cannon drum: red shell ends (0.6.0)
                    "copper": rgb("B8733A"),  # Thunderhead coil bands (0.6.1)
                    "warhead": rgb("E0681E"),  # Cluster Battery warhead bands and tips (0.6.2)
                    # rustic, for the early-game base and turrets: wood, stone, iron, rope, leather, springs
                    "wood": rgb("A0723F"), "wood_dark": rgb("5C3D24"), "stone": rgb("75716A"), "iron_band": rgb("4A4C50"),
                    "rivet": rgb("A3A6AA"), "rope": rgb("BFA073"), "leather": rgb("7A4A2A"), "spring": rgb("80868D"),
                    "iron": rgb("6C7075"), "snow": rgb("E6ECF0"), "feather": rgb("D8D2C4")}


def hex_lines(h, w, size=3.0):
    """Outline mask of a small hex grid (the panelling on the reference turrets)."""
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    q = (xx * np.sqrt(3) / 3 - yy / 3) / size
    r = yy * 2 / 3 / size
    # cube rounding distance: near a cell border when two of the three cube coords sit near .5
    cx, cz = q, r
    cy = -cx - cz
    fx, fy, fz = [np.abs(c - np.round(c)) for c in (cx, cy, cz)]
    return np.maximum(np.maximum(np.minimum(fx, fy), np.minimum(fy, fz)), np.minimum(fx, fz)) > 0.36


def rustic(material, side, shade, rough, seed):
    """Surface detail of the rustic materials (early game); other materials pass through unchanged."""
    h, w = shade.shape
    rng = np.random.default_rng(seed + 7)
    yy, xx = np.mgrid[0:h, 0:w]
    along_w = w >= h  # wood grain and spring axis run along the longer side
    if material in ("wood", "wood_dark"):
        shade = shade * (1 + rng.normal(0, 0.09, (h, 1) if along_w else (1, w)))  # grain streaks
        if material == "wood" and min(w, h) >= 4:  # board seams every 4 texels
            shade[(yy if along_w else xx) % 4 == 3] *= 0.62
        if w * h >= 40 and min(w, h) >= 3:  # a knot
            ky, kx = rng.integers(1, h - 1), rng.integers(1, w - 1)
            shade[ky - 1:ky + 2, kx - 1:kx + 2] *= 0.85
            shade[ky, kx] *= 0.7
        rough = 0.05
    elif material == "stone":  # speckled, with block joints on the sides
        speck = rng.random((h, w))
        shade[speck < 0.14] *= 0.74
        shade[speck > 0.9] *= 1.16
        if side and h >= 4:
            shade[2] *= 0.72
            shade[(yy < 2) & (xx % 6 == 2)] *= 0.72
            shade[(yy > 2) & (xx % 6 == 5)] *= 0.72
        rough = 0.06
    elif material == "iron_band":  # dark iron, a soft highlight towards the top
        if side and h >= 2:
            shade *= (1.15 - 0.3 * np.linspace(0, 1, h))[:, None]
        rough = 0.03
    elif material == "iron":  # worn iron (pipes, barrels): pitted, a soft highlight towards the top
        shade[rng.random((h, w)) < 0.08] *= 0.78
        if side and h >= 2:
            shade *= (1.12 - 0.24 * np.linspace(0, 1, h))[:, None]
        rough = 0.03
    elif material == "snow":  # packed snow: a few grey and bright grains
        grain = rng.random((h, w))
        shade[grain < 0.1] *= 0.9
        shade[grain > 0.93] *= 1.06
        rough = 0.015
    elif material == "rivet":
        shade *= 1.1
        rough = 0.02
    elif material == "rope":  # twisted strands
        shade[(xx + yy) % 3 == 0] *= 0.7
        rough = 0.05
    elif material == "leather":  # smooth, a stitched seam under the top edge
        if side and h >= 3 and w >= 3:
            shade[1, 1:-1:2] *= 1.35
        rough = 0.025
    elif material == "spring":  # coil turns across the spring's axis
        shade[(xx if along_w else yy) % 2 == 0] *= 0.6
        rough = 0.02
    return shade, rough


def face_pixels(material, face, w, h, seed):
    """Colour and glow intensity of one UV face. Side faces are painted top row first."""
    material = MATERIAL_ALIASES.get(material, material)
    base = MATERIAL_COLOURS[material]
    shade = np.ones((h, w))
    glow = np.zeros((h, w))
    rough = 0.035
    if material == "steel":  # brushed: streaks along the face
        shade *= 1 + np.random.default_rng(seed + 1).normal(0, 0.05, (h, 1))
        rough = 0.02
    if material == "vent" and h >= 2:  # slats with dark gaps
        shade[0::2] *= 0.55
        shade[1::2] *= 1.55
    # Detail only on side faces: octagon tops are overlapping boxes, where edge lines would draw a star.
    side = face not in ("up", "down")
    if side and material == "hex" and w >= 4 and h >= 4:
        shade[hex_lines(h, w)] *= 0.72
    if side and material in ("armor", "hex") and w >= 8:
        shade[:, w // 2] *= 0.7  # panel seam
    if side and material in ("armor", "hex") and w >= 6 and h >= 6:
        for y, x in ((1, 1), (1, w - 2), (h - 2, 1), (h - 2, w - 2)):
            shade[y, x] *= 1.35  # rivets
    shade, rough = rustic(material, side, shade, rough, seed)
    if material == "hazard":
        yy, xx = np.mgrid[0:h, 0:w]
        shade[(xx + yy) // 2 % 2 == 1] *= 0.22
    # bevels: light catches the top-left edges, the bottom-right ones fall into shadow
    if side and material not in ("bore", "emitter", "status"):
        if h > 1:
            shade[0] *= 1.28
            shade[-1] *= 0.66
        if w > 2:
            shade[:, 0] *= 1.1
            shade[:, -1] *= 0.82
    if face == "up":
        shade *= 1.1
    elif face == "down":
        shade *= 0.55
    if material in ("emitter", "status"):
        glow[:] = 1
        shade *= 1 + 0.15 * np.linspace(1, -1, h)[:, None]  # a little gradient inside the strip
        rough = 0.01
    colour = base * (shade * noise((h, w), rough, seed))[..., None]
    return np.clip(colour, 0, 1), glow


@cache
def paint_model(name):
    """Returns (base, emissive) textures for assets/bastion/geo/<name>.geo.json.

    Faces sharing a UV region keep the paint of the first bone that reaches it, so put the
    bone whose look should win for shared hidden faces first in the outliner.
    """
    geo = json.loads((ASSETS / f"geo/{name}.geo.json").read_text())["minecraft:geometry"][0]
    size = (geo["description"]["texture_height"], geo["description"]["texture_width"])
    base, glow = np.zeros(size + (4,)), np.zeros(size + (4,))
    for bone in geo["bones"]:
        for cube in bone.get("cubes", []):
            for face, f in cube["uv"].items():
                (u, v), (w, h) = f["uv"], f["uv_size"]
                x0, y0 = math.floor(min(u, u + w)), math.floor(min(v, v + h))
                x1, y1 = math.ceil(max(u, u + w)), math.ceil(max(v, v + h))
                if base[y0:y1, x0:x1, 3].all():
                    continue
                colour, light = face_pixels(MODEL_MATERIALS[name][bone["name"]], face, x1 - x0, y1 - y0, x0 * 977 + y0)
                base[y0:y1, x0:x1, :3], base[y0:y1, x0:x1, 3] = colour, 1
                glow[y0:y1, x0:x1] = light[..., None]  # white, alpha = intensity
    return base, glow


# --- items ------------------------------------------------------------------------------------

# Shading letters: upper case = lit (left), lower = mid, last = shade (right).
ROUND = Sprite([
    ".M.",
    "MMm",
    "Wws",
    "Wws",
    "Wws",
    "ccc",
    "Wws",
    "Ggk",
    "Ggk",
    "Mmn",
], {"M": METAL * 1.25, "m": METAL, "n": METAL * 0.7, "W": PANEL * 1.08, "w": PANEL, "s": PANEL * 0.75,
    "c": KINETIC, "G": GRAPHITE * 1.6, "g": GRAPHITE * 1.2, "k": GRAPHITE * 0.9})

SHELL = Sprite([
    "WWws",
    "Wwws",
    "Mmmn",
    "Gggk",
    "PPpq",
    "PPpq",
    "Gggk",
    "Gggk",
    "MMmn",
    "MMmn",
    "nnnn",
], {"W": PANEL * 1.08, "w": PANEL, "s": PANEL * 0.75, "M": METAL * 1.25, "m": METAL, "n": METAL * 0.65,
    "G": GRAPHITE * 1.7, "g": GRAPHITE * 1.25, "k": GRAPHITE * 0.9, "P": MAGENTA * 1.0, "p": MAGENTA * 0.8,
    "q": MAGENTA * 0.55})


def kinetic_rounds():
    """Three staggered kinetic rounds with a pale energy band (PLAN 7.4)."""
    img = np.zeros((16, 16, 4))
    for x, y in ((2, 4), (6, 2), (10, 4)):
        stamp(img, ROUND, x, y)
    return outline(img, OUTLINE)


def creative_ammo():
    """Kinetic rounds banded in all three weapon colours: fits every turret (creative only)."""
    img = np.zeros((16, 16, 4))
    for (x, y), band in zip(((2, 4), (6, 2), (10, 4)), ("4FD8FF", "FFB347", "FF4FD8")):
        stamp(img, Sprite(ROUND.rows, {**ROUND.palette, "c": rgb(band)}), x, y)
    return outline(img, OUTLINE)


SNIPER_ROUND = Sprite([
    ".M.",
    "MMm",
    "MMm",
    "Wws",
    "Wws",
    "Wws",
    "Wws",
    "ccc",
    "Wws",
    "Ggk",
    "Ggk",
    "Mmn",
], {**ROUND.palette, "c": rgb("9DFF6A")})

ROCKET = Sprite([
    "..R..",
    ".RRr.",
    ".MMm.",
    ".WWs.",
    ".WWs.",
    ".ccc.",
    ".WWs.",
    "GWWsG",
    "GGgkG",
    ".kkk.",
], {"R": rgb("FF7A2E"), "r": rgb("C24E16"), "M": METAL * 1.25, "m": METAL, "W": GUNMETAL * 1.5, "s": GUNMETAL,
    "c": rgb("FF7A2E") * 0.85, "G": GRAPHITE * 1.7, "g": GRAPHITE * 1.25, "k": GRAPHITE * 0.8})


MISSILE = Sprite([
    ".m.",
    "MMm",
    "WWs",
    "WWs",
    "ccc",
    "WWs",
    "WWs",
    "GgG",
    "GkG",
], {"m": METAL, "M": METAL * 1.25, "W": STEEL * 1.15, "s": STEEL * 0.8, "c": rgb("4FD8FF"), "G": GRAPHITE * 1.7,
    "g": GRAPHITE * 1.25, "k": GRAPHITE * 0.8})


def missiles():
    """Three small homing missiles, tilted in a little rack."""
    img = np.zeros((16, 16, 4))
    for x, y in ((2, 4), (6, 2), (10, 4)):
        stamp(img, MISSILE, x, y)
    return outline(img, OUTLINE)


FUEL_CAN = Sprite([
    "...MMMMm......",
    "...M...m..NN..",
    "..GGGGGGGGNNg.",
    "..GWWWWWWWWWsk",
    "..GWwwwwwwwwsk",
    "..GOOOOOOOOOok",
    "..GWwwwYwwwwsk",
    "..GWwwYFYwwwsk",
    "..GWwwYFFYwwsk",
    "..GWwwwYYwwwsk",
    "..GOOOOOOOOOok",
    "..GWwwwwwwwwsk",
    "..Gggggggggggk",
    "...kkkkkkkkkk.",
], {"M": METAL * 1.25, "m": METAL * 0.85, "N": rgb("C24E16"), "W": GUNMETAL * 1.55, "w": GUNMETAL * 1.2, "s": GUNMETAL * 0.8,
    "G": GRAPHITE * 1.7, "g": GRAPHITE * 1.25, "k": GRAPHITE * 0.8, "O": rgb("FF7A1E"), "o": rgb("C24E16"),
    "Y": rgb("FFC266"), "F": rgb("FF7A1E")})


def fuel_canister():
    """Flamethrower fuel: a gunmetal jerrycan with orange hazard bands and a flame glyph."""
    img = np.zeros((16, 16, 4))
    stamp(img, FUEL_CAN, 0, 1)
    return outline(img, OUTLINE)


LASER_CELL = Sprite([
    "..MMMm..",
    ".GMMMmg.",
    ".GWWWsk.",
    ".GRrrqk.",
    ".GYRrqk.",
    ".GRrrqk.",
    ".GRrrqk.",
    ".GYRrqk.",
    ".GRrrqk.",
    ".GWWWsk.",
    ".GMMMmg.",
    "..MMMm..",
], {"M": METAL * 1.25, "m": METAL * 0.85, "W": GUNMETAL * 1.55, "s": GUNMETAL * 0.8, "G": GRAPHITE * 1.7, "g": GRAPHITE * 1.25,
    "k": GRAPHITE * 0.8, "R": rgb("FF3046"), "r": rgb("C21F33"), "q": rgb("7A1420"), "Y": rgb("FFC2C8")})


def laser_cell():
    """Laser Rifle ammo: two charged cells, a red core glowing through a window."""
    img = np.zeros((16, 16, 4))
    for x, y in ((1, 3), (7, 1)):
        stamp(img, LASER_CELL, x, y)
    return outline(img, OUTLINE)


def damaged_large_base():
    """The small damaged base, twice: a broken 2x2 slab."""
    img = np.zeros((16, 16, 4))
    stamp(img, Sprite(DAMAGED_BASE.rows, DAMAGED_BASE.palette), 0, 5)
    top = Sprite(["gggggggggggggggg", "gPPPkPPPPPPkPPPg", "gPPPPkPPPPkPPPPg", "gggggggggggggggg"], DAMAGED_BASE.palette)
    stamp(img, top, 0, 1)
    return outline(img, OUTLINE)


def damaged_fortress_base():
    """The small damaged base, three times: a broken stepped platform, the 2x2 band with a narrower core band on top."""
    img = np.zeros((16, 16, 4))
    stamp(img, Sprite(["gggggggggggg", "gPPkPPPPkPPg", "gggggggggggg"], DAMAGED_BASE.palette), 2, 0)
    stamp(img, Sprite(["gggggggggggggggg", "gPPPkPPPPPPkPPPg", "gPPPPkPPPPkPPPPg", "gggggggggggggggg"], DAMAGED_BASE.palette), 0, 2)
    stamp(img, Sprite(DAMAGED_BASE.rows, DAMAGED_BASE.palette), 0, 5)
    return outline(img, OUTLINE)


RAIL_SLUG = Sprite([
    ".M.",
    "MMm",
    "Ggk",
    "Ggk",
    "Vvq",
    "Ggk",
    "Ggk",
    "Ggk",
    "Vvq",
    "Ggk",
    "Mmn",
], {"M": METAL * 1.25, "m": METAL * 0.85, "n": METAL * 0.65, "G": GRAPHITE * 1.9, "g": GRAPHITE * 1.4, "k": GRAPHITE,
    "V": rgb("D8B8FF"), "v": rgb("B57CFF"), "q": rgb("6A3FA0")})


def rail_slugs():
    """Railgun ammo: three dark ferrous slugs with violet driving bands."""
    img = np.zeros((16, 16, 4))
    for x, y in ((2, 4), (6, 2), (10, 4)):
        stamp(img, RAIL_SLUG, x, y)
    return outline(img, OUTLINE)


MORTAR_SHELL = Sprite([
    ".MM.",
    "MMMm",
    "WWWs",
    "OOOo",
    "WWWs",
    "WWWs",
    "WWWs",
    ".Gk.",
    "GGgk",
    "G.gk",
], {"M": METAL * 1.25, "m": METAL * 0.85, "W": GUNMETAL * 1.5, "s": GUNMETAL * 0.85, "G": GRAPHITE * 1.8, "g": GRAPHITE * 1.3,
    "k": GRAPHITE * 0.9, "O": rgb("FFA040"), "o": rgb("B05A1C")})


def mortar_shells():
    """Mortar ammo: two fat finned shells with a fire-orange band."""
    img = np.zeros((16, 16, 4))
    for x, y in ((3, 2), (9, 4)):
        stamp(img, MORTAR_SHELL, x, y)
    return outline(img, OUTLINE)


JAVELIN_MISSILE = Sprite([
    "..c..",
    ".cCc.",
    ".MMm.",
    ".WWs.",
    ".OOo.",
    ".WWs.",
    ".WWs.",
    ".WWs.",
    ".WWs.",
    "GWWsG",
    "GWWsG",
    "GGgkG",
    "G.k.G",
], {"c": rgb("4FD8FF") * 0.85, "C": rgb("BFF4FF"), "M": METAL * 1.25, "m": METAL, "W": GUNMETAL * 1.5, "s": GUNMETAL,
    "O": rgb("FF8C3A"), "o": rgb("B5561C"), "G": GRAPHITE * 1.7, "g": GRAPHITE * 1.25, "k": GRAPHITE * 0.8})


BROOD_CAPSULE = Sprite([
    "..MMm..",
    ".MAAas.",
    "MAAAaas",
    "MAGcGas",
    "MAGcGas",
    "MAAAaas",
    ".MAAas.",
    ".kkkkk.",
    "kkkkkkk",
], {"M": METAL * 1.25, "m": METAL, "A": GUNMETAL * 1.5, "a": GUNMETAL * 1.1, "s": GUNMETAL * 0.8, "G": rgb("9DFF6A") * 0.7, "c": rgb("BFF4FF"),
    "k": GRAPHITE * 1.1})


def brood_capsule():
    """Brood Cannon ammo: an armoured three-petal pod on its round foot, green light in the seams, a cyan core."""
    img = np.zeros((16, 16, 4))
    stamp(img, BROOD_CAPSULE, 4, 3)
    return outline(img, OUTLINE)


HIVE_DRONE = Sprite([
    "kk.....kk",
    "kMk...kMk",
    ".kAAAAAk.",
    "..AaCaA..",
    "..AaaaA..",
    ".kAAAAAk.",
    "kMk.g.kMk",
    "kk..g..kk",
], {"M": METAL * 1.25, "A": GUNMETAL * 1.5, "a": GUNMETAL * 1.1, "C": rgb("4FD8FF"), "g": GRAPHITE * 1.6, "k": GRAPHITE * 1.1})


def hive_drone():
    """Hive Carrier ammo: a small quadcopter seen from above, four fans, a cyan light, its gun."""
    img = np.zeros((16, 16, 4))
    stamp(img, HIVE_DRONE, 3, 4)
    return outline(img, OUTLINE)


def javelin_missile():
    """Javelin ammo: one big finned missile, sensor nose glowing cyan, an orange band (the Javelin's VFX colour)."""
    img = np.zeros((16, 16, 4))
    stamp(img, JAVELIN_MISSILE, 5, 1)
    return outline(img, OUTLINE)


def sniper_rounds():
    img = np.zeros((16, 16, 4))
    for x, y in ((4, 1), (9, 3)):
        stamp(img, SNIPER_ROUND, x, y)
    return outline(img, OUTLINE)


def rockets():
    img = np.zeros((16, 16, 4))
    for x, y in ((2, 2), (9, 4)):
        stamp(img, ROCKET, x, y)
    return outline(img, OUTLINE)


def scatter_shells():
    """Two staggered scatter shells with the Shotgun's magenta stripe (PLAN 7.4)."""
    img = np.zeros((16, 16, 4))
    for x, y in ((3, 3), (9, 1)):
        stamp(img, SHELL, x, y)
    return outline(img, OUTLINE)


# --- modifier chips & tools (PLAN 4.6, 4.1, 4.7) -------------------------------------------------

CHIP = Sprite([
    "...m.m.m.m.m...",
    "..ggggggggggg..",
    ".mgPPPPPPPPPgm.",
    "..gPcccccccPg..",
    ".mgPcccccccPgm.",
    "..gPcccccccPg..",
    ".mgPcccccccPgm.",
    "..gPcccccccPg..",
    ".mgPcccccccPgm.",
    "..gPcccccccPg..",
    ".mgPPPPPPPPPgm.",
    "..ggggggggggg..",
    "...m.m.m.m.m...",
], {"m": METAL, "g": GRAPHITE, "P": PANEL * 0.85, "c": GRAPHITE * 0.6})

# 7x7 glyph per modifier, drawn in its accent colour ('a') with a darker shade ('d').
MODIFIER_GLYPHS = {
    "range_module": ("4FD8FF", ["...a...", "..a.a..", ".a...a.", "aa.d.aa", ".a...a.", "..a.a..", "...a..."]),
    "rapid_cycler": ("FFB347", ["a..a...", ".a..a..", "..a..a.", "...a..a", "..a..a.", ".a..a..", "a..a..."]),
    "damage_amplifier": ("FF5A4F", ["...a...", "..aaa..", ".aaaaa.", "...a...", "...a...", "..ddd..", "..ddd.."]),
    "penetrator": ("D7C6FF", ["...d...", "...d...", "aaaaaaa", ".aaaaa.", "..aaa..", "...a...", "...d..."]),
    "ammo_recycler": ("7CFF8A", ["..aaa..", ".a...a.", "a.....a", "a..d..a", "a.....d", ".a...dd", "..aa.dd"]),
    "coolant_loop": ("A8E6FF", ["...a...", ".a.a.a.", "..aaa..", "aaadaaa", "..aaa..", ".a.a.a.", "...a..."]),
    "overclock": ("FFE14F", ["....aa.", "...aa..", "..aa...", ".aaaaa.", "...aa..", "..aa...", ".aa...."]),
    "targeting_ai": ("FF4FD8", [".aaaaa.", "a.....a", "a.ddd.a", "a.dad.a", "a.ddd.a", "a.....a", ".aaaaa."]),
    # weapon-specific: a funnel squeezing the pellets into a tight stream (Shotgun)
    "choke_module": ("FF8AE6", ["a.....a", "a.....a", ".a...a.", "..a.a..", "..ada..", "..ada..", "...d..."]),
    # weapon-specific: the reload arrow going round (Rocket and Missile Launcher)
    "autoloader": ("FF8A3C", ["..aaa.d", ".a...dd", "a...ddd", "a......", "a.....a", ".a...a.", "..aaa.."]),
}


TIER_FRAME = {1: GRAPHITE, 2: rgb("2FA8CC"), 3: rgb("E0A81C")}  # Mk1 as before, Mk2 cyan, Mk3 gold (PLAN 4.6)
TIER_PIP = {1: METAL * 1.2, 2: rgb("7FE6FF"), 3: rgb("FFE07A")}


def modifier_chip(name, mk=1):
    """Circuit chip with a per-modifier glyph; the frame colour and 1-3 pips in the lower right corner tell the Mk."""
    img = np.zeros((16, 16, 4))
    stamp(img, Sprite(CHIP.rows, {**CHIP.palette, "g": TIER_FRAME[mk]}), 0, 1)
    hex_code, rows = MODIFIER_GLYPHS[name]
    accent = rgb(hex_code)
    stamp(img, Sprite(rows, {"a": accent, "d": accent * 0.55}), 4, 4)
    for i in range(mk):
        rect(img, 11 - 2 * i, 11, 1, 1, TIER_PIP[mk])
    return outline(img, OUTLINE)


REPAIR_KIT = Sprite([
    "................",
    ".....kkkkkk.....",
    ".....k....k.....",
    "..gggggggggggg..",
    ".gPPPPPPPPPPPPg.",
    ".gPPPPPaaPPPPPg.",
    ".gPPPPPaaPPPPPg.",
    ".gPPPaaaaaaPPPg.",
    ".gPPPaaaaaaPPPg.",
    ".gPPPPPaaPPPPPg.",
    ".gPPPPPaaPPPPPg.",
    ".gPPPPPPPPPPPPg.",
    ".gmmmmmmmmmmmmg.",
    "..gggggggggggg..",
], {"k": GRAPHITE * 1.4, "g": GRAPHITE, "P": PANEL, "a": rgb("7CFF8A"), "m": METAL})


def repair_kit():
    img = np.zeros((16, 16, 4))
    stamp(img, REPAIR_KIT, 0, 1)
    return outline(img, OUTLINE)


def upgrade_kit(level):
    """Hex plate with one chevron per tier it reaches: two for T2, three for T3."""
    rows = [
        "....gggggggg....",
        "...gPPPPPPPPg...",
        "..gPPPPPPPPPPg..",
        ".gPPPPPPPPPPPPg.",
        "gPPPPPPPPPPPPPPg",
        "gPPPPPPPPPPPPPPg",
        "gPPPPPPPPPPPPPPg",
        "gPPPPPPPPPPPPPPg",
        "gPPPPPPPPPPPPPPg",
        "gPPPPPPPPPPPPPPg",
        ".gPPPPPPPPPPPPg.",
        "..gPPPPPPPPPPg..",
        "...gPPPPPPPPg...",
        "....gggggggg....",
    ]
    img = np.zeros((16, 16, 4))
    stamp(img, Sprite(rows, {"g": METAL * 0.8, "P": GRAPHITE * 1.2}), 0, 1)
    chevron = Sprite(["...a...", "..aaa..", ".aa.aa.", "aa...aa"], {"a": rgb("4FD8FF")})
    top = 3 if level == 3 else 4
    for i in range(level):
        stamp(img, chevron, 4, top + 3 * i + (1 if level == 2 else 0))
    return outline(img, OUTLINE)


def augment_core(mk):
    """Turret upgrade core (0.6.0): a glowing core held in a frame; the frame takes the Mk colour of the modules (Mk2 cyan,
    Mk3 gold) and the Mk3 frame grows four prongs round the core."""
    rows = [
        "......gggg......",
        "....ggFFFFgg....",
        "...gFFggggFFg...",
        "..gFggccccggFg..",
        "..gFgcCCCCcgFg..",
        ".gFgcCWWWWCcgFg.",
        ".gFgcCWWWWCcgFg.",
        ".gFgcCWWWWCcgFg.",
        ".gFgcCWWWWCcgFg.",
        "..gFgcCCCCcgFg..",
        "..gFggccccggFg..",
        "...gFFggggFFg...",
        "....ggFFFFgg....",
        "......gggg......",
    ]
    img = np.zeros((16, 16, 4))
    core = rgb("4FD8FF")
    stamp(img, Sprite(rows, {"g": GRAPHITE, "F": TIER_FRAME[mk], "c": core * 0.45, "C": core * 0.8, "W": rgb("D8F8FF")}), 0, 1)
    if mk == 3:
        prong = TIER_FRAME[3] * 1.15
        for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
            rect(img, x, y, 1, 1, prong)
    return outline(img, OUTLINE)


CONFIGURATOR = Sprite([
    "......mm........",
    "......mm........",
    "....gggggggg....",
    "...gPPPPPPPPg...",
    "...gPssssssPg...",
    "...gPsaaaasPg...",
    "...gPsabbasPg...",
    "...gPsaaaasPg...",
    "...gPssssssPg...",
    "...gPPPPPPPPg...",
    "...gPkPPPPkPg...",
    "...gPPPkkPPPg...",
    "...gPPPPPPPPg...",
    "....gggggggg....",
], {"m": METAL, "g": GRAPHITE, "P": PANEL, "s": GRAPHITE * 0.6, "a": KINETIC * 0.8, "b": rgb("4FD8FF"), "k": GRAPHITE * 1.5})


def configurator():
    img = np.zeros((16, 16, 4))
    stamp(img, CONFIGURATOR, 0, 1)
    return outline(img, OUTLINE)


CODEX = Sprite([
    "................",
    "..gggggggggggg..",
    "..gSGGGGGGGGGg..",
    "..gSGGGGGGGbGg..",
    "..gSGGGGGGbGGg..",
    "..gSGGGbbbGGGg..",
    "..gSGGbbbbbGGg..",
    "..gSGGbbbbbGGg..",
    "..gSGGGGbGGGGg..",
    "..gSGGbbbbbGGg..",
    "..gSGbbbbbbbGg..",
    "..gSGGGGGGGGGg..",
    "..gSPPPPPPPPPg..",
    "..gggggggggggg..",
], {"g": GRAPHITE * 0.8, "S": METAL * 0.7, "G": GRAPHITE * 1.35, "P": PANEL, "b": rgb("4FD8FF")})


def codex():
    """The Turret Codex (0.6.0): a gunmetal book with a metal spine, its page edge, and a cyan turret glyph on the cover."""
    img = np.zeros((16, 16, 4))
    stamp(img, CODEX, 0, 1)
    return outline(img, OUTLINE)


DAMAGED_BASE = Sprite([
    "....gggggggg....",
    "...gPPPkPPPPg...",
    "..gPPPPkPPPPPg..",
    ".gPPPPPPkkPPPPg.",
    "gggggggggkgggggg",
    "gmmmmmmmmkmmmmmg",
    "gaggggrgggkgaggg",
    "gggggggggkgggggg",
    ".gGGGGGGkGGGGGg.",
    ".gGGGGGkGGGGGGg.",
    "..gggggggggggg..",
], {"g": GRAPHITE, "P": PANEL * 0.75, "k": OUTLINE, "m": METAL * 0.7, "a": rgb("FF8A3C"), "r": rgb("FF4F4F"), "G": GRAPHITE * 1.4})


def damaged_base():
    """Turret base side view: cracked, with a dead status light and one red fault light."""
    img = np.zeros((16, 16, 4))
    stamp(img, DAMAGED_BASE, 0, 3)
    return outline(img, OUTLINE)


# Crack centres spread over the tile; projected on the makeshift base's sides, rows 12-15 fall on the stone plinth,
# 4-11 on the crate and 2-3 on the deck edge.
CRACK_CENTRES = ((4, 6), (11, 13), (12, 4), (3, 12), (8, 9), (13, 8))
CRACK_COUNTS, CRACK_BRANCHES, CRACK_REACH = (2, 4, 6), (2, 3, 3), (3, 4, 5)
DIRECTIONS = [(dx, dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy]


def makeshift_cracks(level):
    """Damage overlay of the makeshift base (TurretBaseRenderer, health <= 75 / 50 / 25 %): thin dark cracks running out
    from a few points, box-projected at one texel per model px so the tile spans the block. Each level keeps the cracks
    of the one before, makes them longer and adds more; the last also knocks a chip out at two of the points."""
    rng = np.random.default_rng(41)
    crack = np.zeros((16, 16), dtype=bool)
    for i, (cx, cy) in enumerate(CRACK_CENTRES):
        dirs = rng.permutation(len(DIRECTIONS))[:3]  # drawn for every centre at every level, so cracks only grow
        wander = rng.random((3, 6))
        if i >= CRACK_COUNTS[level]:
            continue
        crack[cy, cx] = True
        for b in range(CRACK_BRANCHES[level]):
            dx, dy = DIRECTIONS[dirs[b]]
            x, y = cx, cy
            for step in range(CRACK_REACH[level]):
                sx, sy = dx, dy
                if wander[b, step] < 0.3:  # a jag: a straight branch steps aside, a diagonal one goes straight
                    aside = 1 if wander[b, step] < 0.15 else -1
                    sx, sy = (dx, 0) if dx and dy else (dx or aside, dy or aside)
                x, y = x + sx, y + sy
                if not (0 <= x < 16 and 0 <= y < 16):
                    break
                crack[y, x] = True
    if level == 2:
        for cx, cy in CRACK_CENTRES[:2]:
            crack[cy:cy + 2, cx:cx + 2] = True
    img = np.zeros((16, 16, 4))
    img[crack, :3], img[crack, 3] = rgb("21170F"), 1
    return img


# --- GUI --------------------------------------------------------------------------------------

# Layout (GUI pixels) mirrored in TurretMenu / TurretScreen: group labels sit above their slots so
# longer translations never run into the next group.
GUI_W, GUI_H = 216, 200
SLOT, LOCKED_SLOT = (216, 0), (234, 0)  # sprite positions
CONNECTOR_ICON = (216, 66)  # 16x16 faint plug drawn in the empty Connector slot
TAB, TAB_ACTIVE = (216, 18), (216, 42)  # 24x24 side tabs, left of the panel
WEAPON_SLOT = (17, 43)  # slot frame; the item sits 1px inside
PLAYER_INV = (27, 114)  # top-left slot frame of the 3x9 grid; hotbar 58px lower
DIVIDER_Y = 98


def slot(img, x, y, locked=False):
    """18x18 inset slot frame whose top-left corner is (x, y)."""
    rect(img, x, y, 18, 18, UI_LIGHT)
    rect(img, x, y, 17, 17, UI_SLOT * 0.6)
    rect(img, x + 1, y + 1, 16, 16, UI_SLOT)
    if locked:
        yy, xx = np.mgrid[0:16, 0:16]
        stripes = (xx + yy) % 4 == 0
        img[y + 1:y + 17, x + 1:x + 17][stripes, :3] = UI_EDGE


def tab(img, x, y, active):
    """Side tab, open on its right edge so the active one merges into the panel."""
    rect(img, x, y, 24, 24, UI_EDGE)
    rect(img, x + 1, y + 1, 23, 22, UI_BG * (1.0 if active else 0.7))
    rect(img, x + 1, y + 1, 1, 22, UI_LIGHT if active else UI_EDGE)
    rect(img, x + 1, y + 1, 22 if active else 21, 1, UI_LIGHT if active else UI_EDGE)
    if not active:
        rect(img, x + 23, y, 1, 24, UI_EDGE)
    for i in range(2):  # chamfered left corners
        img[y + i, x:x + 2 - i, 3] = 0
        img[y + 23 - i, x:x + 2 - i, 3] = 0


WS_W, WS_H = 256, 236
WS_INPUT, WS_OUTPUT, WS_PLAYER = (8, 130), (154, 130), (47, 155)  # top-left of the slot frames (WorkstationMenu - 1)


def workstation_gui():
    """Workstation screen background (PLAN Fase 9): the panel, title rule, the six input slots and the output (with a
    bracket like the weapon bay), the player inventory. Lists, preview, gauges and buttons are drawn by the screen."""
    img = np.zeros((256, 256, 4))
    yy, _ = np.mgrid[0:WS_H, 0:WS_W]
    img[:WS_H, :WS_W, :3] = UI_BG * (1.08 - 0.12 * yy / WS_H)[..., None] * noise((WS_H, WS_W), 0.012, seed=8)[..., None]
    img[:WS_H, :WS_W, 3] = 1
    img[0, :WS_W, :3] = img[WS_H - 1, :WS_W, :3] = UI_EDGE
    img[:WS_H, 0, :3] = img[:WS_H, WS_W - 1, :3] = UI_EDGE
    img[1, 1:WS_W - 1, :3] = img[1:WS_H - 1, 1, :3] = UI_LIGHT
    for i in range(3):  # chamfered corners
        for cx, cy, dx, dy in ((0, 0, 1, 1), (WS_W - 1, 0, -1, 1), (0, WS_H - 1, 1, -1), (WS_W - 1, WS_H - 1, -1, -1)):
            for j in range(3 - i):
                img[cy + dy * i, cx + dx * j, 3] = 0
    rect(img, 8, 16, WS_W - 16, 1, UI_ACCENT * 0.55)  # under the title
    rect(img, 8, 151, WS_W - 16, 1, UI_EDGE)  # station / player divider
    ix, iy = WS_INPUT
    for i in range(6):
        slot(img, ix + i * 18, iy)
    ox, oy = WS_OUTPUT
    rect(img, ox - 3, oy - 3, 24, 24, UI_EDGE)
    rect(img, ox - 2, oy - 2, 22, 22, UI_BG * 0.8)
    for bx, by in ((ox - 3, oy - 3), (ox + 18, oy - 3), (ox - 3, oy + 18), (ox + 18, oy + 18)):
        rect(img, bx, by, 3, 3, UI_ACCENT * 0.7)
    slot(img, ox, oy)
    px, py = WS_PLAYER
    for row in range(3):
        for col in range(9):
            slot(img, px + col * 18, py + row * 18)
    for col in range(9):
        slot(img, px + col * 18, py + 58)
    return img


def creative_power_source():
    """Creative FE block: a dark armoured cube with a glowing bolt on every face."""
    img = np.zeros((16, 16, 4))
    img[..., :3], img[..., 3] = GRAPHITE * 1.3 * noise((16, 16), 0.04, seed=91)[..., None], 1
    img[0, :, :3] = img[:, 0, :3] = METAL * 0.9
    img[15, :, :3] = img[:, 15, :3] = GRAPHITE * 0.7
    bolt = ["....aa..", "...aa...", "..aaaa..", "....aa..", "...aa...", "..aa...."]
    stamp(img, Sprite(bolt, {"a": rgb("4FD8FF")}), 4, 5)
    return img


EMPTY_CELL = Sprite(LASER_CELL.rows, {**LASER_CELL.palette, "R": GRAPHITE * 1.9, "r": GRAPHITE * 1.5, "q": GRAPHITE * 1.1,
                                      "Y": GRAPHITE * 2.4})


def empty_laser_cell():
    """A Laser Cell with a dark, uncharged core."""
    img = np.zeros((16, 16, 4))
    for x, y in ((1, 3), (7, 1)):
        stamp(img, EMPTY_CELL, x, y)
    return outline(img, OUTLINE)


PLASMA_CELL = Sprite(LASER_CELL.rows, {**LASER_CELL.palette, "R": rgb("3DFF6E"), "r": rgb("1FBF4C"), "q": rgb("0F6B29"), "Y": rgb("C9FFD6")})
EMPTY_PLASMA = Sprite(LASER_CELL.rows, {**LASER_CELL.palette, "R": rgb("2E5A3A"), "r": rgb("24452D"), "q": rgb("17301E"), "Y": rgb("3F7550")})


def plasma_cell():
    """Plasma Cannon / Repeater ammo: the Laser Cell's casing with a green core."""
    img = np.zeros((16, 16, 4))
    for x, y in ((1, 3), (7, 1)):
        stamp(img, PLASMA_CELL, x, y)
    return outline(img, OUTLINE)


def empty_plasma_cell():
    """A Plasma Cell with a dark green, uncharged core (darker than the Empty Laser Cell, so the two are told apart)."""
    img = np.zeros((16, 16, 4))
    for x, y in ((1, 3), (7, 1)):
        stamp(img, EMPTY_PLASMA, x, y)
    return outline(img, OUTLINE)


def panel(img, w, h):
    """Screen background w x h in the top-left of img: shaded body, edge line, inner highlight, chamfered corners."""
    yy, _ = np.mgrid[0:h, 0:w]
    body = UI_BG * (1.08 - 0.12 * yy / h)[..., None] * noise((h, w), 0.012, seed=7)[..., None]
    img[:h, :w, :3], img[:h, :w, 3] = body, 1
    img[0, :w, :3] = img[h - 1, :w, :3] = UI_EDGE
    img[:h, 0, :3] = img[:h, w - 1, :3] = UI_EDGE
    img[1, 1:w - 1, :3] = img[1:h - 1, 1, :3] = UI_LIGHT
    for i in range(3):
        for cx, cy, dx, dy in ((0, 0, 1, 1), (w - 1, 0, -1, 1), (0, h - 1, 1, -1), (w - 1, h - 1, -1, -1)):
            for j in range(3 - i):
                img[cy + dy * i, cx + dx * j, 3] = 0
        img[i, 3 - i, :3] = img[i, w - 4 + i, :3] = UI_EDGE
        img[h - 1 - i, 3 - i, :3] = img[h - 1 - i, w - 4 + i, :3] = UI_EDGE


def turret_gui(plain=False):
    """Turret screen background plus slot and tab sprites (PLAN 4.7). plain = Targeting/Info tabs, no slots."""
    img = np.zeros((256, 256, 4))
    panel(img, GUI_W, GUI_H)
    rect(img, 10, 19, GUI_W - 20, 1, UI_ACCENT * 0.55)  # under the title
    if plain:
        return img
    rect(img, 10, DIVIDER_Y, GUI_W - 20, 1, UI_EDGE)  # turret / player divider

    # weapon bay: bracketed frame around the weapon slot
    wx, wy = WEAPON_SLOT
    rect(img, wx - 8, wy - 8, 34, 34, UI_EDGE)
    rect(img, wx - 7, wy - 7, 32, 32, UI_BG * 0.8)
    for bx, by in ((wx - 8, wy - 8), (wx + 22, wy - 8), (wx - 8, wy + 22), (wx + 22, wy + 22)):
        rect(img, bx, by, 4, 4, UI_ACCENT * 0.7)
    slot(img, wx, wy)

    px, py = PLAYER_INV
    for row in range(3):
        for col in range(9):
            slot(img, px + col * 18, py + row * 18)
    for col in range(9):
        slot(img, px + col * 18, py + 58)

    slot(img, *SLOT)
    slot(img, *LOCKED_SLOT, locked=True)
    tab(img, *TAB, active=False)
    tab(img, *TAB_ACTIVE, active=True)
    icon = hub_connector()
    icon[..., :3] *= 0.45  # a faint hint on the dark slot
    x, y = CONNECTOR_ICON
    img[y:y + 16, x:x + 16] = icon
    return img


FEED_HUB_W, FEED_HUB_H = 192, 194  # FeedHubScreen imageWidth / imageHeight


def feed_hub_gui(plain=False):
    """Feed Hub screen (PLAN "Feed Hub", 2b), 192 x 194. Storage tab: 9 x 4 slot grid (FeedHubScreen draws the scrollbar
    right of it), divider, inventory; sprites right of the panel: locked slot (192, 0), side tab (192, 18) and active tab
    (192, 42). plain = Summary tab, which FeedHubScreen draws on. Slot frames sit 1 px outside the item (FeedHubMenu)."""
    img = np.zeros((256, 256, 4))
    w, h = FEED_HUB_W, FEED_HUB_H
    panel(img, w, h)
    rect(img, 8, 16, w - 16, 1, UI_ACCENT * 0.55)  # under the title
    if plain:
        return img
    for i in range(36):
        slot(img, 7 + i % 9 * 18, 17 + i // 9 * 18)
    rect(img, 8, 96, w - 16, 1, UI_EDGE)  # storage | player
    for row in range(3):
        for col in range(9):
            slot(img, 7 + col * 18, 111 + row * 18)
    for col in range(9):
        slot(img, 7 + col * 18, 169)
    slot(img, 192, 0, locked=True)
    tab(img, 192, 18, active=False)
    tab(img, 192, 42, active=True)
    return img


def control_hub_gui():
    """Control Hub screen (PLAN "Turret Control Hub"), a 256 x 200 panel; sprites under it: side tab (0, 200), active tab
    (24, 200), checkbox (48, 200) and ticked checkbox (56, 200), 8 x 8. ControlHubScreen draws the map, rows and bars."""
    img = np.zeros((256, 256, 4))
    panel(img, 256, 200)
    rect(img, 8, 16, 240, 1, UI_ACCENT * 0.55)  # under the title
    tab(img, 0, 200, active=False)
    tab(img, 24, 200, active=True)
    for x, ticked in ((48, False), (56, True)):
        rect(img, x, 200, 8, 8, UI_LIGHT)
        rect(img, x + 1, 201, 6, 6, UI_SLOT)
        if ticked:
            rect(img, x + 2, 202, 4, 4, UI_ACCENT)
    return img


def feed_hub():
    """Feed Hub block: an armoured gunmetal cube with a feed port in every face, chevrons pointing in, corner bolts."""
    img = np.zeros((16, 16, 4))
    img[..., :3], img[..., 3] = GUNMETAL * 1.1 * noise((16, 16), 0.04, seed=93)[..., None], 1
    img[1, 1:15, :3] = img[1:15, 1, :3] = GUNMETAL * 1.35
    img[14, 1:15, :3] = img[1:15, 14, :3] = GUNMETAL * 0.7
    img[0, :, :3] = img[15, :, :3] = img[:, 0, :3] = img[:, 15, :3] = DARKSTEEL
    rect(img, 5, 5, 6, 6, STEEL)
    rect(img, 6, 6, 4, 4, BORE)
    for x, y, w, h in ((7, 2, 2, 2), (7, 12, 2, 2), (2, 7, 2, 2), (12, 7, 2, 2)):
        rect(img, x, y, w, h, DARKSTEEL)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img[y, x, :3] = METAL * 1.2
    return img


def feed_hub_glow():
    """Fullbright overlay of the Feed Hub (forge_data block_light): a cyan ring around each port."""
    img = np.zeros((16, 16, 4))
    rect(img, 4, 4, 8, 1, rgb("4FD8FF"))
    rect(img, 4, 11, 8, 1, rgb("4FD8FF"))
    rect(img, 4, 5, 1, 6, rgb("4FD8FF"))
    rect(img, 11, 5, 1, 6, rgb("4FD8FF"))
    return img



def feed_hub_panel():
    """Face of a merged Feed Hub (4a): plain gunmetal plating that tiles without seams; the frame is the edge overlay."""
    img = np.zeros((16, 16, 4))
    img[..., :3], img[..., 3] = GUNMETAL * 1.1 * noise((16, 16), 0.04, seed=93)[..., None], 1
    return img


def feed_hub_edge():
    """Frame strip of a merged Feed Hub along the texture's top; the models turn it onto each outer edge. Row 0 sits
    under the glow line (feed_hub_edge_glow), drawn after every frame so the lines of two edges meet in the corner."""
    img = np.zeros((16, 16, 4))
    rect(img, 0, 0, 16, 2, DARKSTEEL)
    rect(img, 0, 2, 16, 1, GUNMETAL * 1.35)  # bevel
    rect(img, 0, 3, 16, 1, GUNMETAL * 0.7)   # shadow onto the panel
    return img


def feed_hub_edge_glow():
    """Fullbright cyan line on a merged Feed Hub's outer edge (forge_data block_light 15)."""
    img = np.zeros((16, 16, 4))
    rect(img, 0, 0, 16, 1, rgb("4FD8FF"))
    return img


# --- Turret Control Hub (PLAN "Turret Control Hub") -------------------------------------------------

def hub_casing():
    """Hub Casing: gunmetal plate, dark rim with a bevel, a recessed cross groove and four corner bolts."""
    img = np.zeros((16, 16, 4))
    img[..., :3], img[..., 3] = GUNMETAL * 1.05 * noise((16, 16), 0.04, seed=611)[..., None], 1
    img[0, :, :3] = img[15, :, :3] = img[:, 0, :3] = img[:, 15, :3] = DARKSTEEL
    img[1, 1:15, :3] = img[1:15, 1, :3] = GUNMETAL * 1.35
    img[14, 1:15, :3] = img[1:15, 14, :3] = GUNMETAL * 0.7
    rect(img, 7, 3, 2, 10, DARKSTEEL)
    rect(img, 3, 7, 10, 2, DARKSTEEL)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        img[y, x, :3] = STEEL * 1.2
    return img


def hub_power_port():
    """Hub Power Port: the casing plate with a round socket (steel collar, dark bore) and a small lightning glyph."""
    img = hub_casing()
    yy, xx = np.mgrid[0:16, 0:16]
    d = np.hypot(xx - 7.5, yy - 7.5)
    img[(d >= 3.5) & (d < 5.5), :3] = STEEL * 0.9
    img[d < 3.5, :3] = BORE
    for x, y in ((8, 5), (7, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (7, 9), (6, 10)):
        img[y, x, :3] = STEEL * 1.3
    return img


def hub_power_port_glow():
    """Fullbright cyan ring round the Power Port socket (formed hub only)."""
    img = np.zeros((16, 16, 4))
    yy, xx = np.mgrid[0:16, 0:16]
    ring = (np.hypot(xx - 7.5, yy - 7.5) >= 4.6) & (np.hypot(xx - 7.5, yy - 7.5) < 5.6)
    img[ring, :3], img[ring, 3] = rgb("4FD8FF"), 1
    return img


def hub_interface_front():
    """Hub Interface front: the casing plate with the screen recess cut out (rows 4-11, columns 2-13 see-through); the
    frame overlay covers the 4 rows above it."""
    img = hub_casing()
    img[4:12, 2:14, 3] = 0
    return img


def hub_interface_recess():
    """Back plate in the Interface's screen recess: dark steel with a faint grid."""
    img = np.zeros((16, 16, 4))
    img[..., :3], img[..., 3] = DARKSTEEL * noise((16, 16), 0.05, seed=612)[..., None], 1
    img[::4, :, :3] *= 1.25
    img[:, ::4, :3] *= 1.25
    return img


def hub_screen_off():
    """Interface screen, hub not formed: dark glass with a soft diagonal reflection."""
    img = np.zeros((16, 16, 4))
    yy, xx = np.mgrid[0:16, 0:16]
    shine = np.clip(1 - np.abs(xx - yy - 3) / 3, 0, 1) * 0.12
    img[..., :3], img[..., 3] = BORE + shine[..., None], 1
    return img


def hub_screen_radar():
    """Interface screen online: 8 frames (16x128) of a radar sweep, rings, a turning beam with a fading trail, two blips."""
    frames = []
    yy, xx = np.mgrid[0:16, 0:16]
    d = np.hypot(xx - 7.5, yy - 7.5)
    ang = (np.degrees(np.arctan2(yy - 7.5, xx - 7.5)) + 360) % 360
    for f in range(8):
        img = np.zeros((16, 16, 4))
        img[..., :3], img[..., 3] = rgb("061A1F"), 1
        sweep = f * 45
        trail = np.clip(1 - ((sweep - ang) % 360) / 120, 0, 1) * (d < 7.2)
        img[..., :3] += rgb("4FD8FF") * (0.75 * trail)[..., None]
        for r in (3.5, 6.5):
            ring = np.abs(d - r) < 0.5
            img[ring, :3] = np.maximum(img[ring, :3], rgb("1F6F80"))
        img[7:9, 7:9, :3] = rgb("BFF4FF")
        for bx, by, at in ((11, 5, 300), (5, 11, 135)):  # blips light up as the beam passes
            lit = np.clip(1 - ((sweep - at) % 360) / 180, 0, 1)
            img[by, bx, :3] = np.maximum(img[by, bx, :3], rgb("7CFF8A") * (0.3 + 0.7 * lit))
        frames.append(np.clip(img, 0, 1))
    return np.concatenate(frames, axis=0)


def hub_screen_alert():
    """Interface screen offline: 2 frames (16x32), a red power glyph blinking on dark glass."""
    glyph = [(7, 3), (8, 3), (7, 4), (8, 4), (7, 5), (8, 5), (7, 6), (8, 6), (4, 6), (11, 6), (3, 7), (12, 7), (3, 8), (12, 8),
             (3, 9), (12, 9), (4, 10), (11, 10), (5, 11), (10, 11), (6, 12), (7, 12), (8, 12), (9, 12)]
    frames = []
    for bright in (1.0, 0.35):
        img = hub_screen_off()
        for x, y in glyph:
            img[y, x, :3] = rgb("FF3A30") * bright
        frames.append(img)
    return np.concatenate(frames, axis=0)


def hub_connector(linked=False):
    """Hub Connector item: a gunmetal plug with two steel prongs and a cable; its lamp turns cyan once linked to a hub."""
    img = np.zeros((16, 16, 4))
    for x in (5, 9):  # prongs
        rect(img, x, 1, 2, 5, OUTLINE)
        rect(img, x, 1, 2, 4, STEEL * 1.15)
    rect(img, 3, 5, 10, 8, OUTLINE)  # body
    rect(img, 4, 6, 8, 6, GUNMETAL * 1.1)
    rect(img, 4, 6, 8, 1, GUNMETAL * 1.45)  # top bevel
    rect(img, 7, 13, 2, 3, OUTLINE)  # cable
    rect(img, 7, 13, 2, 2, DARKSTEEL * 1.4)
    rect(img, 7, 8, 2, 2, rgb("4FD8FF") if linked else BORE)  # lamp
    return img


def overwatch_link(linked=False):
    """Overwatch Link item: the Hub Connector plug with a camera lens on its body and a tally light; the lens glows amber once linked."""
    img = hub_connector()
    rect(img, 5, 7, 6, 4, OUTLINE)  # lens housing
    rect(img, 6, 7, 4, 4, DARKSTEEL * 1.3)
    rect(img, 7, 8, 2, 2, rgb("FFB347") if linked else BORE)  # lens
    rect(img, 11, 6, 1, 1, rgb("FF3A30"))  # tally light
    return img

# --- VFX sprites (PLAN 5.2-5.4) -----------------------------------------------------------------
# White/greyscale with alpha: particles and renderers tint them with the weapon energy colour at runtime.


def dome_shell():
    """Repulsor Dome shell (RepulsorEffects): soft white with slow swirling streaks, tileable on both axes, alpha in the
    texture so the sphere reads as rushing air rather than glass."""
    size = 64
    yy, xx = np.mgrid[0:size, 0:size] / size
    swirl = 0.62 + 0.22 * np.sin(2 * np.pi * (3 * xx + 0.5 * np.sin(2 * np.pi * yy))) + 0.12 * np.sin(2 * np.pi * (7 * xx - 2 * yy))
    img = np.ones((size, size, 4))
    img[..., 3] = np.clip(swirl * noise((size, size), 0.03, seed=211), 0, 1)
    return img

def grid(w, h=None):
    h = h or w
    y, x = np.mgrid[0:h, 0:w]
    return (x + 0.5) / w * 2 - 1, (y + 0.5) / h * 2 - 1  # -1..1 across the sprite

def white(alpha):
    img = np.ones(alpha.shape + (4,))
    img[..., 3] = np.clip(alpha, 0, 1)
    return img

def soft(r, power=2.0):
    return np.clip(1 - r, 0, 1) ** power

def value_noise(size, cells, seed):
    """Smooth value noise in 0..1 (bilinear over a random lattice with smoothstep)."""
    rng = np.random.default_rng(seed)
    lat = rng.random((cells + 1, cells + 1))
    t = (np.arange(size) + 0.5) / size * cells
    i = np.minimum(t.astype(int), cells - 1); f = t - i; f = f * f * (3 - 2 * f)
    a = lat[np.ix_(i, i)]; b = lat[np.ix_(i, i + 1)]; c = lat[np.ix_(i + 1, i)]; d = lat[np.ix_(i + 1, i + 1)]
    fx, fy = f[None, :], f[:, None]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy

# --- particles -----------------------------------------------------------------------------------

def spark():
    """Hot streak: bright core line along X with soft falloff; the renderer stretches it along velocity."""
    x, y = grid(16)
    a = soft(np.abs(y) * 4, 1.5) * soft(np.abs(x), 0.6)
    return white(a)

def ember():
    x, y = grid(8)
    return white(soft(np.hypot(x, y), 2.2) * 1.2)

def smoke_puff(seed):
    x, y = grid(32)
    r = np.hypot(x, y)
    n = value_noise(32, 4, seed) * 0.6 + value_noise(32, 8, seed + 1) * 0.4
    a = soft(r * (0.8 + 0.5 * n), 1.4) * (0.55 + 0.45 * n)
    img = white(a)
    img[..., :3] = (0.75 + 0.25 * n)[..., None]  # slight grey variation, tinted later
    return img

def heat_haze(seed):
    x, y = grid(32)
    n = value_noise(32, 6, seed)
    a = soft(np.hypot(x, y), 1.0) * (0.25 + 0.35 * n) * (0.5 + 0.5 * np.sin(y * 9 + n * 6))
    return white(a * 0.6)

def shockwave_ring():
    x, y = grid(64)
    r = np.hypot(x, y)
    a = np.exp(-((r - 0.82) / 0.06) ** 2) + 0.35 * np.exp(-((r - 0.74) / 0.12) ** 2)
    return white(a)

def muzzle_flash(frame):
    """4-frame flash: a star of spikes plus a hot core; spikes shorten and the core fades per frame."""
    x, y = grid(32)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    rng = np.random.default_rng(40 + frame)
    spikes = 6 + frame % 2
    phase = rng.random() * np.pi
    star = np.abs(np.cos(th * spikes / 2 + phase)) ** 6
    reach = [1.0, 0.85, 0.62, 0.4][frame]
    a = soft(r / reach, 1.2) * (0.35 + 0.65 * star) + soft(r / (0.38 * reach + 0.08), 1.5) * 1.4
    return white(a * [1.0, 0.95, 0.8, 0.6][frame])

def debris(seed):
    """Small irregular chip, grey with lit top edge; tinted with the hit block's colour at spawn."""
    rng = np.random.default_rng(seed)
    img = np.zeros((8, 8, 4))
    pts = rng.integers(1, 7, size=(5, 2))
    for yy in range(8):
        for xx in range(8):
            if min(abs(xx - px) + abs(yy - py) for px, py in pts) <= 1:
                img[yy, xx] = [0.85, 0.85, 0.85, 1]
    solid = img[..., 3] > 0
    top = solid & ~np.roll(solid, 1, axis=0)
    img[top, :3] = 1.0
    bottom = solid & ~np.roll(solid, -1, axis=0)
    img[bottom, :3] = 0.55
    return img

def muzzle_ring():
    x, y = grid(32)
    r = np.hypot(x, y)
    return white(np.exp(-((r - 0.78) / 0.07) ** 2) * 1.2 + 0.25 * soft(r, 3))

def impact_splash(frame):
    """Energy crown: radial spikes from the impact point, opening and thinning over 3 frames."""
    x, y = grid(32)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    rng = np.random.default_rng(70)
    lens = 0.6 + 0.4 * rng.random(9)
    k = (th + np.pi) / (2 * np.pi) * 9
    idx = k.astype(int) % 9
    spike = np.exp(-((k - np.floor(k) - 0.5) / 0.12) ** 2)
    open_ = [0.55, 0.8, 1.0][frame]
    a = spike * soft(r / (lens[idx] * open_), 1.0) * (r > 0.15 * open_) + soft(r / (0.3 * open_), 2) * [1.2, 0.7, 0.3][frame]
    return white(a)

def smoke_wisp(frame):
    x, y = grid(16, 32)
    n = value_noise(32, 5, 90 + frame)[:, :16]
    sway = np.sin((y + 1) * 3 + frame) * 0.25
    a = soft(np.abs(x - sway) * 2.2, 1.2) * soft((y + 1) / 2, 0.7)[::-1] * (0.4 + 0.6 * n)
    return white(a * 0.8)

# --- rocket explosion & exhaust ------------------------------------------------------------------

def fireball(frame):
    """6-frame burning puff: dense turbulent ball that swells, then tears into holes as it burns out.
    Greyscale with a brighter core; the particle ramps its colour white-hot -> orange -> red -> soot."""
    x, y = grid(32)
    r = np.hypot(x, y)
    f = frame / 5
    turb = value_noise(32, 4, 200 + frame) * 0.5 + value_noise(32, 8, 210 + frame) * 0.3 + value_noise(32, 16, 220) * 0.2
    edge = 0.6 + 0.25 * f + 0.4 * (turb - 0.5)
    body = soft(r / np.maximum(edge, 0.2), 0.8)
    # Torn, not thinned: holes have crisp edges and the rest stays solid, so a burning-out puff never turns into a
    # see-through haze (which reads pale against a daytime sky).
    holes = np.clip((turb - (0.08 + 0.5 * f)) / 0.08, 0, 1)
    a = np.clip(body * 1.6, 0, 1) * holes
    img = white(a)
    core = soft(r / (0.5 - 0.3 * f + 0.15), 1.2)
    img[..., :3] = np.clip(0.55 + 0.45 * core + 0.25 * (turb - 0.5), 0, 1)[..., None]
    return img

def blast_smoke(seed):
    """Billowing black smoke: a cluster of round puffs, lit from above so it reads as volume."""
    rng = np.random.default_rng(seed)
    x, y = grid(32)
    d = np.zeros_like(x)
    for _ in range(6):
        cx, cy, rr = rng.uniform(-0.35, 0.35), rng.uniform(-0.3, 0.35), rng.uniform(0.32, 0.52)
        d = np.maximum(d, soft(np.hypot(x - cx, y - cy) / rr, 0.6))
    n = value_noise(32, 6, seed) * 0.5 + value_noise(32, 12, seed + 1) * 0.5
    img = white(np.clip(d * (0.8 + 0.6 * (n - 0.5)) * 1.25, 0, 1))
    light = np.clip(0.5 - y * 0.55, 0, 1)  # top lit, belly in shadow
    img[..., :3] = np.clip(0.45 + 0.55 * light + 0.2 * (n - 0.5), 0, 1)[..., None]
    return img

def flame(variant):
    """Flame tongue along X for stretched particles: soft teardrop with flickering density."""
    x, y = grid(32, 16)
    n = value_noise(32, 6, 400 + variant)[:16, :]
    taper = 1.4 + 1.2 * (1 - (x + 1) / 2)  # thicker at the head (+X)
    a = soft(np.abs(y) * taper, 1.1) * soft(np.abs(x), 0.7) * (0.6 + 0.7 * n)
    img = white(np.clip(a * 1.3, 0, 1))
    img[..., :3] = np.clip(0.6 + 0.4 * soft(np.abs(y) * 3, 1), 0, 1)[..., None]
    return img

def flame_jet(frame):
    """6-frame flame puff for the Flamethrower stream: a ragged blob with licking tongues that tears apart as it burns
    out. Greyscale with a bright core; the particle ramps it white-hot -> orange -> red -> soot."""
    x, y = grid(32)
    f = frame / 5
    turb = 0.6 * value_noise(32, 5, 700 + frame) + 0.4 * value_noise(32, 10, 710 + frame)
    lick = 0.5 * (value_noise(32, 6, 720 + frame) - 0.5)  # tongues: the outline wavers
    r = np.hypot(x * 1.05, (y + lick * (1 - y)) * 0.9)
    edge = 0.62 + 0.18 * f + 0.45 * (turb - 0.5)
    body = soft(r / np.maximum(edge, 0.2), 0.8)
    holes = np.clip((turb - (0.05 + 0.55 * f)) / 0.1, 0, 1)
    inside = np.clip((1 - np.hypot(x, y)) / 0.2, 0, 1)  # never reaches the sprite's edge
    img = white(np.clip(body * 1.7, 0, 1) * holes * inside)
    core = soft(r / (0.6 - 0.25 * f), 1.1)
    img[..., :3] = np.clip(0.6 + 0.4 * core + 0.25 * (turb - 0.5), 0, 1)[..., None]
    return img

def dust_ring():
    """Ground dust sweeping out from a blast: ragged ring over a faint fill."""
    x, y = grid(64)
    r = np.hypot(x, y)
    n = value_noise(64, 10, 300)
    jag = 0.78 + 0.18 * (n - 0.5)
    a = (np.exp(-((r - jag) / 0.13) ** 2) + soft(r / jag, 1.6) * 0.3) * (0.55 + 0.45 * value_noise(64, 20, 301))
    return white(np.clip(a, 0, 1))

def scorch():
    """Blast scorch decal: dark burnt centre, ragged rim, radial streaks thrown out by the blast."""
    x, y = grid(256)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    n = value_noise(256, 8, 310)
    rim = 0.62 + 0.12 * np.sin(th * 5 + 0.7) + 0.08 * np.sin(th * 11) + 0.15 * (n - 0.5)
    body = soft(r / rim, 0.9)
    streaks = np.abs(np.sin(th * 9 + 2.0 * value_noise(256, 3, 311))) ** 12 * soft(r / 0.98, 1.0) * (r > rim * 0.7)
    return white(np.clip(body * (0.75 + 0.35 * n) + streaks * 0.7, 0, 1))

def wind_streak():
    """Pale streak of air (early game, lit, not glowing): a soft thin line along X, fading toward both ends."""
    x, y = grid(16)
    return white(soft(np.abs(y) * 3, 1.2) * soft(np.abs(x), 0.8) * 0.9)

# --- early sling shots (TracerRenderer pellets, lit by the world) ------------------------------------------

def lump(seed, rough, size=16):
    """An irregular round lump: its alpha (a soft 1 px rim), its light (lit from the top left) and its 0..1 radius."""
    x, y = grid(size)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    rng = np.random.default_rng(seed)
    edge = 0.8 + sum(rng.uniform(-rough, rough) / (1 + k / 6) * np.cos(k * th + rng.uniform(0, 2 * np.pi)) for k in (2, 3, 5, 7, 11))
    alpha = np.clip((edge - r) * size / 2, 0, 1)
    nz = np.sqrt(np.clip(1 - (r / edge) ** 2, 0, 1))
    light = np.clip((-0.5 * x / edge - 0.6 * y / edge + 0.62 * nz) / 0.95, 0.25, 1)
    return alpha, light, np.clip(r / edge, 0, 1)

def pebble():
    """Cobblestone Turret shot: a rough grey rock, speckled, darker at its rim."""
    a, light, r = lump(1300, 0.13)
    grain = value_noise(16, 8, 1301)
    grey = (0.5 + 0.3 * (grain - 0.5)) * (0.55 + 0.6 * light) * (1 - 0.25 * r ** 4) * np.where(grain > 0.78, 0.6, 1)  # dark pits
    img = white(a)
    img[..., :3] = np.clip(grey, 0, 1)[..., None]
    return img

def snow_clump():
    """Snowball Repeater shot: a soft white clump, bumpy, shaded pale blue."""
    a, light, r = lump(1310, 0.07)
    img = white(a * (1 - 0.3 * r ** 6))  # a softer rim than a stone's
    shade = 0.82 + 0.18 * light + 0.05 * (value_noise(16, 6, 1311) - 0.5)
    img[..., 0], img[..., 1], img[..., 2] = shade * 0.94, shade * 0.97, np.minimum(shade * 1.03, 1)
    return img

def potato_chunk():
    """Potato Shotgun shot: a chunk of potato, brown skin round a pale yellow cut face, with a dark eye or two."""
    a, light, r = lump(1320, 0.1)
    skin, flesh = np.array([0.55, 0.4, 0.22]), np.array([0.93, 0.83, 0.55])
    img = white(a)
    img[..., :3] = np.where((r > 0.72)[..., None], skin, flesh) * (0.6 + 0.45 * light)[..., None]
    img[5:7, 9:11, :3] = skin * 0.5
    img[10, 5, :3] = skin * 0.5
    return np.clip(img, 0, 1)

# --- renderer textures (textures/vfx) -----------------------------------------------------------

def tracer():
    """Stretched tracer: white-hot core line, coloured glow falloff across, fading tail along X (head at x=+1)."""
    x, y = grid(64, 16)
    along = np.clip((x + 1) / 2, 0, 1) ** 1.6
    core = np.exp(-(y / 0.12) ** 2)
    glow = np.exp(-(y / 0.55) ** 2) * 0.6
    img = white((core + glow) * along)
    img[..., 0] = img[..., 1] = img[..., 2] = np.clip(0.55 + core, 0, 1)  # core whiter than the glow (tint multiplies)
    return img

def arc():
    """Lightning strip (ArcRenderer): even along u, across v a hard white core in a soft glow."""
    x, y = grid(16, 32)
    core = np.exp(-(y / 0.14) ** 2)
    img = white(core + np.exp(-(y / 0.6) ** 2) * 0.55)
    img[..., :3] = np.clip(0.5 + core, 0, 1)[..., None]
    return img

def wrapped_noise(w, h, cells_u, cells_v, seed):
    """Smooth value noise that repeats along u (strips the renderers scroll)."""
    lat = np.random.default_rng(seed).random((cells_v + 1, cells_u + 1)); lat[:, -1] = lat[:, 0]
    tu = (np.arange(w) + 0.5) / w * cells_u; tv = (np.arange(h) + 0.5) / h * cells_v
    iu = np.minimum(tu.astype(int), cells_u - 1); iv = np.minimum(tv.astype(int), cells_v - 1)
    fu = tu - iu; fv = tv - iv; fu = fu * fu * (3 - 2 * fu); fv = fv * fv * (3 - 2 * fv)
    a = lat[np.ix_(iv, iu)]; b = lat[np.ix_(iv, iu + 1)]; c = lat[np.ix_(iv + 1, iu)]; d = lat[np.ix_(iv + 1, iu + 1)]
    return (a * (1 - fu) + b * fu) * (1 - fv[:, None]) + (c * (1 - fu) + d * fu) * fv[:, None]

def orb():
    """Gathering light at the Laser Rifle's emitter: a hot centre in a wide soft glow."""
    x, y = grid(32)
    r = np.hypot(x, y)
    img = white(np.clip(soft(r, 1.8) * 0.8 + np.exp(-(r / 0.22) ** 2), 0, 1))
    img[..., :3] = np.clip(0.55 + 0.45 * np.exp(-(r / 0.3) ** 2), 0, 1)[..., None]
    return img

def flare():
    """Lens flare streak: a thin horizontal line of light, brightest in the middle."""
    x, y = grid(64, 16)
    return white(np.clip(np.exp(-(y / 0.18) ** 2) * soft(np.abs(x), 1.4) * 1.3, 0, 1))

# --- bomb blasts (BlastWaves): high-resolution, soft-edged, drawn with linear filtering --------------------------

BLAST_CELL, BLAST_FRAMES = 160, 16  # a 4x4 flipbook; the renderer cross-fades neighbouring frames


@cache
def blast_volume():
    """Tileable 3D billow noise (0..1): round lumps with creases between them, the cauliflower of an explosion."""
    rng, out = np.random.default_rng(900), np.zeros((96, 96, 96))
    k = np.sqrt(sum(np.square(f) for f in np.meshgrid(*[np.fft.fftfreq(96) * 96] * 3, indexing="ij")))
    for cells, amount in ((4, 0.60), (9, 0.27), (19, 0.10), (36, 0.03)):
        n = np.fft.ifftn(np.fft.fftn(rng.normal(size=out.shape)) * np.exp(-((k - cells) / (cells * 0.4)) ** 2)).real
        out += amount * np.sqrt(np.square(n / n.std()) + 0.02)
    lo, hi = np.percentile(out, (1, 99))
    return np.clip((out - lo) / (hi - lo), 0, 1)


@cache
def blast_sheets():
    """(smoke, fire): one burst of gas ray-marched through 3D noise. Smoke is grey, shaded from above, and thins to wisps
    over its life; fire is the hot inside showing through the creases, over the first half of that life."""
    from scipy.ndimage import gaussian_filter, map_coordinates
    n, depth = BLAST_CELL, 64
    axis, z = (np.arange(n) + 0.5) / n * 2 - 1, (np.arange(depth) + 0.5) / depth * 2 - 1
    Z, Y, X = np.meshgrid(z, -axis, axis, indexing="ij")  # Y up, Z away from the viewer
    r = np.sqrt(X * X + Y * Y + Z * Z)
    ramp = np.array([[0.30, 0.04, 0.01], [0.80, 0.16, 0.02], [1.0, 0.42, 0.07], [1.0, 0.74, 0.30], [1.0, 0.96, 0.84]])
    step = 2 / depth

    def gas(t):
        """Lumps, density and how much of the light reaches the eye from each cell at age t (0..1)."""
        s = 0.30 / (1 + 0.45 * t)  # the lumps swell with the cloud
        lumps = map_coordinates(blast_volume(), [c * 96 for c in (Z * s + 0.5 + 0.10 * t, Y * s + 0.5 - 0.12 * t, X * s + 0.5)], order=1, mode="grid-wrap")
        body = 0.62 + 0.10 * t - r + 0.42 * (lumps - 0.45) - 0.24 * t ** 1.5
        density = np.clip(body * (8 - 6.2 * t), 0, 1) * np.clip((0.96 - r) / 0.2, 0, 1)
        absorb = 1 - np.exp(-density * step * (16 - 13.6 * t ** 0.8))
        clear = np.cumprod(np.concatenate([np.ones((1, n, n)), 1 - absorb[:-1]]), axis=0)
        return lumps, density, absorb, clear

    smoke, fire = np.zeros((4 * n, 4 * n, 4)), np.zeros((4 * n, 4 * n, 4))
    for frame in range(BLAST_FRAMES):
        t = frame / (BLAST_FRAMES - 1)
        row, col = divmod(frame, 4)
        cell = np.s_[row * n:(row + 1) * n, col * n:(col + 1) * n]
        lumps, density, absorb, clear = gas(t)
        shade = np.zeros_like(density)  # smoke between here and the light: above and a little in front
        for k in range(1, 9):
            shade += np.roll(np.roll(density, 5 * k, axis=1), k, axis=0)
        light = 0.34 + 0.66 * np.exp(-0.42 * gaussian_filter(shade, 1.5))
        alpha = (clear * absorb).sum(0)
        grey = (clear * absorb * light).sum(0) / np.maximum(alpha, 1e-3)
        smoke[cell] = np.dstack([np.repeat(np.where(alpha > 0.02, grey, 0.6)[..., None], 3, -1), alpha])

        lumps, density, absorb, clear = gas(0.5 * t)
        heat = np.clip(1.55 - 1.0 * t - 0.6 * r - (0.25 + 0.95 * t) * lumps, 0, 1.5)
        glow = (clear ** 0.7 * density * heat).sum(0) * step * (7.5 - 1.5 * t) * (1 - t) ** 0.6
        hot = np.clip(glow * 0.85, 0, 1)
        colour = np.stack([np.interp(hot, np.linspace(0, 1, 5), ramp[:, c]) for c in range(3)], -1)
        fire[cell] = np.dstack([colour, np.clip(glow * 1.6 - 0.03, 0, 1)])
    return smoke, fire


@cache
def plasma_sheets():
    """(body, core): a burst of plasma, same flipbook layout. No smoke and no soft lumps as in fire: bright filaments wound
    through a clear gas (thin where two noise fields both cross zero), a white-hot heart, then the gas tears and only
    threads are left. Body is grey for the turret's energy colour, core is what burns through to white."""
    from scipy.ndimage import map_coordinates
    n, depth = BLAST_CELL, 64
    k = np.sqrt(sum(np.square(f) for f in np.meshgrid(*[np.fft.fftfreq(96) * 96] * 3, indexing="ij")))

    def field(cells, seed):
        f = np.fft.ifftn(np.fft.fftn(np.random.default_rng(seed).normal(size=(96,) * 3)) * np.exp(-((k - cells) / (cells * 0.35)) ** 2)).real
        return f / f.std()

    fa, fb = field(5, 910) + 0.35 * field(12, 911), field(5, 912) + 0.35 * field(12, 913)
    axis, z = (np.arange(n) + 0.5) / n * 2 - 1, (np.arange(depth) + 0.5) / depth * 2 - 1
    Z, Y, X = np.meshgrid(z, -axis, axis, indexing="ij")
    r = np.sqrt(X * X + Y * Y + Z * Z)
    body, core = np.zeros((4 * n, 4 * n, 4)), np.zeros((4 * n, 4 * n, 4))
    for frame in range(BLAST_FRAMES):
        t = frame / (BLAST_FRAMES - 1)
        s = 0.34 / (1 + 0.5 * t)
        d = 0.72 * t  # how far it has decayed: something is left to see until the last frames
        at = [c * 96 for c in (Z * s + 0.5 + 0.12 * t, Y * s + 0.5, X * s + 0.5 - 0.06 * t)]
        a, b = (map_coordinates(f, at, order=1, mode="grid-wrap") for f in (fa, fb))
        lumps = map_coordinates(blast_volume(), at, order=1, mode="grid-wrap")
        shell = np.clip((0.70 + 0.10 * t - r + 0.34 * (lumps - 0.45)) * 5, 0, 1) * np.clip((0.96 - r) / 0.2, 0, 1)
        gas = shell * np.clip(1.25 - 1.9 * d + 0.9 * (lumps - 0.5), 0, 1)
        wide = 0.34 - 0.14 * d
        threads = shell * np.exp(-(a * a + b * b) / (wide * wide)) * np.clip(2.2 - 2.2 * d - 0.8 * r, 0, 2)
        heart = np.exp(-(r / (0.36 - 0.18 * d)) ** 2) * np.clip(1 - 2.2 * d, 0, 1)
        g, f, h = (v.sum(0) * 2 / depth for v in (gas, threads, heart))
        row, col = divmod(frame, 4)
        cell = np.s_[row * n:(row + 1) * n, col * n:(col + 1) * n]
        rim = g / (0.25 + g)  # thick gas glows, its edge stays dark and saturated
        light = np.clip(0.30 + 0.45 * rim + 1.6 * f + 0.5 * h, 0, 1)
        body[cell] = np.dstack([np.repeat(light[..., None], 3, -1), np.clip(1.5 * g + 3.4 * f + 0.8 * h, 0, 1) * np.clip((1 - t) * 6, 0, 1)])
        core[cell] = np.dstack([np.ones((n, n, 3)), np.clip(5.5 * f ** 1.25 + 1.5 * h ** 1.5, 0, 1) * np.clip((1 - t) * 5, 0, 1)])
    return body, core


# --- Superheated (client SuperheatEffects): plasma shining out of cracks, laid over whatever mob is hot ------------------

SUPERHEAT = 128  # px a block, where a mob has 16


def tiled_noise(n, cells, seed):
    """Smooth noise that tiles, mean 0, deviation 1."""
    k = np.sqrt(sum(np.square(f) for f in np.meshgrid(np.fft.fftfreq(n) * n, np.fft.fftfreq(n) * n, indexing="ij")))
    f = np.fft.ifft2(np.fft.fft2(np.random.default_rng(seed).normal(size=(n, n))) * np.exp(-((k - cells) / (cells * 0.45)) ** 2)).real
    return f / f.std()


def superheat(level):
    """Cracks for level 0 (a stack or two: a few hairlines) to 3 (all of them, wide open), 4 = molten: the crust is gone, white-hot,
    green where it cools. RGB is the light, alpha how far the crust has charred over the mob underneath (premultiplied; never
    under a tenth, which the shader throws away). One tile is one block."""
    n = SUPERHEAT
    v, u = (np.mgrid[0:n, 0:n] + 0.5) / n
    u = u + 0.020 * tiled_noise(n, 5, 731) + 0.0045 * tiled_noise(n, 17, 732)
    v = v + 0.020 * tiled_noise(n, 5, 733) + 0.0045 * tiled_noise(n, 17, 734)
    grid, rng, seeds = 4, np.random.default_rng(735), []
    for i in range(grid):
        for j in range(grid):
            seeds.append(((i + 0.2 + 0.6 * rng.random()) / grid, (j + 0.2 + 0.6 * rng.random()) / grid))
    d = np.sort(np.stack([np.hypot((u - a + 0.5) % 1 - 0.5, (v - b + 0.5) % 1 - 0.5) for a, b in seeds]), axis=0)
    gap = d[1] - d[0]                                              # 0 on the border between two plates
    calm = np.clip(0.5 + 0.32 * tiled_noise(n, 3, 736), 0, 1)      # where the cracks open first
    if level == 4:
        scum = np.clip(0.5 + 0.30 * tiled_noise(n, 6, 737) + 0.16 * tiled_noise(n, 15, 738), 0, 1)
        heat, char = np.clip(1.02 + 0.40 * scum + 0.25 * np.exp(-(gap / 0.06) ** 2), 0, 1.6), np.full((n, n), 0.95)
    else:
        share, wide, base, crust = ((0.46, 0.0085, 0.02, 0.20), (0.70, 0.0105, 0.05, 0.38), (0.92, 0.0135, 0.09, 0.56), (1.2, 0.018, 0.15, 0.70))[level]
        open_ = np.clip((share - calm) / 0.20, 0, 1)
        heat = open_ * (1.5 * np.exp(-(gap / wide) ** 2) + 0.36 * np.exp(-gap / (wide * 3.4))) + base * (0.45 + 1.1 * calm)
        char = np.clip(crust * (0.75 + 0.5 * calm), 0.12, 0.85)
    ramp = np.array([[0, 0, 0, 0], [0.30, 0.02, 0.30, 0.10], [0.70, 0.16, 0.95, 0.36], [1.05, 0.62, 1.0, 0.70], [1.4, 1, 1, 0.96]])
    rgb = np.stack([np.interp(heat, ramp[:, 0], ramp[:, c]) for c in (1, 2, 3)], -1)
    return np.dstack([rgb, char])


# --- Plasma Cannon implosions and the Supernova's burning ground (client ImplosionEffects) --------------------------------

def vortex():
    """What an implosion drags in, seen from above: threads of light wound into the middle, soft everywhere."""
    x, y = grid(512)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    wind = 2.7 * np.log(r + 0.06)
    warp = 0.55 * tiled_noise(512, 5, 760) + 0.22 * tiled_noise(512, 13, 761)
    arms = sum(w * np.clip(np.cos(n * (a + wind) + s + k * warp), 0, 1) ** p for n, w, p, s, k in ((3, 0.55, 5, 0.0, 0.9), (7, 0.42, 9, 1.7, 1.3), (15, 0.30, 12, 4.1, 1.6)))
    haze = 0.16 * np.clip(0.5 + 0.4 * tiled_noise(512, 7, 762), 0, 1)
    band = np.clip((1 - r) / 0.42, 0, 1) ** 1.4 * np.clip((r - 0.05) / 0.16, 0, 1)
    return white(np.clip(arms + haze, 0, 1) * band * (0.55 + 0.75 * np.exp(-(r / 0.42) ** 2)))


def plasma_web():
    """Threads of plasma crawling over the ground; tiles both ways."""
    n = 256
    a, b, c = tiled_noise(n, 3.2, 770), tiled_noise(n, 6.5, 771), tiled_noise(n, 13, 772)
    f, g = a + 0.35 * b + 0.12 * c, np.roll(b, 91, 0) + 0.3 * c
    threads = np.exp(-(f / 0.16) ** 2) + 0.55 * np.exp(-(g / 0.12) ** 2)
    glow = 0.40 * np.exp(-(f / 0.6) ** 2) + 0.12
    return white(np.clip(threads * (0.75 + 0.25 * np.clip(b, -1, 1)) + glow, 0, 1))


def deflect_cells():
    """The deflector's skin (DeflectEffects): a honeycomb of light, each cell's walls bright and its inside a faint sheen, no two
    cells alike. Tiles both ways: 8 cells across, 2 x 4 rows down (the picture is 512 x 443, the ratio of a hexagon grid)."""
    w, h, across = 512, 443, 8
    step = w / across
    y, x = np.mgrid[0:h, 0:w]
    px, py = (x + 0.5) / step, (y + 0.5) / h * across * np.sqrt(3) / 2
    row = np.sqrt(3) / 2
    best, second, cell = np.full((h, w), 9.0), np.full((h, w), 9.0), np.zeros((h, w))
    shade = np.random.default_rng(880).random((across, across))
    for j in range(-1, across + 2):  # distance to the nearest and the next cell centre
        for i in range(-1, across + 2):
            d = np.hypot(px - i - 0.5 * (j % 2), py - j * row)
            near = d < best
            second = np.where(near, best, np.minimum(second, d))
            cell = np.where(near, shade[j % across, i % across], cell)
            best = np.where(near, d, best)
    wall = second - best  # 0 on a wall, 1 in the middle
    lines = np.exp(-(wall / 0.055) ** 2) + 0.34 * np.exp(-(wall / 0.22) ** 2)
    return white(np.clip(lines * (0.7 + 0.3 * cell) + 0.10 + 0.16 * cell * np.clip(1 - best / 0.6, 0, 1), 0, 1))


STORM_DISC = 0.8  # a storm picture's disc in its square: ThunderEffects lays it over whole blocks, turned, and what sticks out must find nothing


def storm_figure(variant):
    """Where lightning went into the ground, seen from above: a Lichtenberg figure, limbs that wander outwards and split ever finer
    until they fray out at the rim, bright and thin in a soft light (ThunderEffects)."""
    from PIL import ImageDraw, ImageFilter
    n, rng = 1920, np.random.default_rng(1010 + variant)
    layers = [Image.new("L", (n, n), 0) for _ in range(3)]  # trunks, branches, twigs
    pens = [ImageDraw.Draw(layer) for layer in layers]

    def limb(x, y, heading, left, width, depth):
        jag, side = 0.0, rng.choice((-1, 1))
        while left > 0:
            step = 0.013 + 0.014 * rng.random()
            jag = 0.62 * jag + rng.normal(0, 0.36)  # it jerks about its heading and always comes back to it
            nx, ny = x + math.cos(heading + jag) * step, y + math.sin(heading + jag) * step
            r = math.hypot(nx, ny)
            if r > 0.97:
                return
            pens[min(depth, 2)].line([(v * STORM_DISC * 0.5 + 0.5) * n for v in (x, y, nx, ny)], fill=255, width=max(2, round(width)))
            x, y, left = nx, ny, left - step
            width *= 0.988
            if depth < 4 and r > 0.10 and rng.random() < (0.30, 0.24, 0.16, 0.10)[depth]:
                side = -side  # left and right in turn, a feather
                limb(x, y, heading + side * (0.38 + 0.42 * rng.random()), (0.50, 0.26, 0.14, 0.08)[depth] * (0.45 + 0.75 * rng.random()) * (0.45 + 0.75 * r), width * 0.62, depth + 1)

    limbs = 7 + variant
    for i in range(limbs):
        limb(0, 0, (i + 0.45 * rng.random()) * 2 * math.pi / limbs, 0.95 + 0.3 * rng.random(), 8.0, 0)
    out = np.zeros((640, 640))
    for layer, bright in zip(layers, (1.0, 0.82, 0.62)):
        for blur, amount in ((1.6, 1.0), (7, 0.75), (22, 0.7)):
            out += bright * amount * np.asarray(layer.filter(ImageFilter.GaussianBlur(blur)).resize((640, 640), Image.LANCZOS), dtype=float) / 255
    return white(np.clip(out, 0, 1) * np.clip((1 - storm_radius(640)) / 0.06, 0, 1))


def storm_radius(n):
    """Distance from the middle, 1 at the rim of a storm picture's disc."""
    x, y = grid(n)
    return np.hypot(x, y) / STORM_DISC


def storm_haze():
    """What a Static Field lies in: thin over the middle, deep towards the rim, ending in a soft edge there."""
    r = storm_radius(256)
    return white((0.40 + 0.60 * np.clip((r - 0.45) / 0.5, 0, 1) ** 2) * np.clip((1.0 - r) / 0.09, 0, 1))


def storm_wave():
    """The light running out from a strike: a bright lip with a soft tail behind it."""
    r = storm_radius(256)
    return white(np.exp(-((r - 0.90) / 0.045) ** 2) + 0.55 * np.clip((r - 0.35) / 0.55, 0, 1) ** 2.2 * np.clip((0.92 - r) / 0.04, 0, 1))


def blast_glow():
    """Round glow with no edge at all: the flash and, stretched, the jets."""
    x, y = grid(128)
    r = np.clip(np.hypot(x, y), 0, 1)
    return white((np.exp(-(r / 0.38) ** 2) * 0.75 + np.exp(-(r / 0.14) ** 2) * 0.5) * (1 - r ** 4))


def blast_front():
    """The fire front, tileable along u: v runs from its tail (0) over the bright lip (0.8) to nothing (1)."""
    w, h = 512, 64
    v = (np.arange(h)[:, None] + 0.5) / h
    n = 0.5 * wrapped_noise(w, h, 16, 3, 840) + 0.3 * wrapped_noise(w, h, 40, 4, 841) + 0.2 * wrapped_noise(w, h, 96, 6, 842)
    lip = np.exp(-((v - 0.78) / 0.085) ** 2)
    tail = np.clip(v / 0.8, 0, 1) ** 1.2 * np.clip((0.88 - v) / 0.1, 0, 1)
    img = white(np.clip(lip * np.clip(1.9 * n - 0.15, 0.12, 1) + tail * np.clip(3.2 * (n - 0.34), 0, 1), 0, 1) * np.clip((1 - v) / 0.1, 0, 1))
    img[..., :3] = np.clip(0.72 + 0.4 * lip + 0.2 * (n - 0.5), 0, 1)[..., None]
    return img


@cache
def flame_sheet():
    """A tongue of flame, 16 frames that loop, 4 x 4 (client MortarEffects): the same rolling gas as blast_sheets, ray-marched, but
    standing on the ground: wide at the foot, torn into licks at the top, white-yellow low in the middle and red at the tips."""
    from scipy.ndimage import map_coordinates
    n, depth = 192, 48
    axis, z = (np.arange(n) + 0.5) / n * 2 - 1, (np.arange(depth) + 0.5) / depth * 2 - 1
    Z, Y, X = np.meshgrid(z, -axis, axis, indexing="ij")
    up = (Y + 1) / 2                                               # 0 at the foot, 1 at the top
    ramp = np.array([[0.34, 0.03, 0.01], [0.86, 0.15, 0.02], [1.0, 0.42, 0.06], [1.0, 0.76, 0.28], [1.0, 0.97, 0.82]])
    sheet = np.zeros((4 * n, 4 * n, 4))
    for frame in range(16):
        t = frame / 16
        climb = up * 0.62 - t                                      # one whole turn of the volume a loop: it meets itself again
        sway = 0.20 * up ** 1.3 * np.sin(2 * np.pi * (t - 0.75 * up)) + 0.10 * up * np.sin(2 * np.pi * (2 * t - 1.6 * up) + 1.3)
        s = 0.30
        lumps = map_coordinates(blast_volume(), [c * 96 for c in (Z * s + 0.31, climb, (X - sway) * s + 0.5)], order=1, mode="grid-wrap")
        fine = map_coordinates(blast_volume(), [c * 96 for c in (Z * s * 2 + 0.7, climb * 2, (X - sway) * s * 2 + 0.2)], order=1, mode="grid-wrap")
        r = np.hypot((X - sway) * 1.0, Z * 1.15)
        wide = 0.60 * np.clip(up / 0.10, 0, 1) ** 0.5 * (1 - up) ** 0.62  # the outline of a candle, then torn by the lumps
        body = wide - r + (0.26 + 0.72 * up) * (lumps - 0.47) + (0.08 + 0.24 * up) * (fine - 0.46)
        density = np.clip(body * 7, 0, 1) * np.clip((0.97 - up) / 0.12, 0, 1) * np.clip((0.96 - np.abs(X)) / 0.1, 0, 1)
        step = 2 / depth
        absorb = 1 - np.exp(-density * step * 6.5)
        clear = np.cumprod(np.concatenate([np.ones((1, n, n)), 1 - absorb[:-1]]), axis=0)
        heat = np.clip(1.30 - 1.0 * up ** 0.8 + 2.4 * np.clip(body, 0, 0.6) - 0.7 * (fine - 0.35), 0.05, 2.2)
        glow = (clear ** 0.8 * density * heat).sum(0) * step * 3.0
        alpha = np.clip(1.25 * (clear * absorb).sum(0), 0, 1) ** 0.8
        hot = np.clip(glow * 0.92, 0, 1)
        colour = np.stack([np.interp(hot, np.linspace(0, 1, 5), ramp[:, c]) for c in range(3)], -1)
        row, col = divmod(frame, 4)
        foot = np.clip((np.arange(n)[::-1, None] + 0.5) / n / 0.07, 0, 1)  # soft where it meets the ground
        sheet[row * n:(row + 1) * n, col * n:(col + 1) * n] = np.dstack([colour, alpha * foot])
    return sheet


def fire_ground(glow):
    """The ground under a fire (r = 1 at its edge): scorched in soft patches with a ragged rim, or (glow) what shines on it:
    the flames' warm light and small embers strewn about. No cracks: it burns on the ground, not out of it."""
    n = 512
    x, y = grid(n)
    x, y = x * 1.1, y * 1.1
    r = np.hypot(x + 0.05 * tiled_noise(n, 6, 921) + 0.012 * tiled_noise(n, 22, 922), y + 0.05 * tiled_noise(n, 6, 923) + 0.012 * tiled_noise(n, 22, 924))
    patches = np.clip(0.86 + 0.16 * tiled_noise(n, 5, 926) + 0.08 * tiled_noise(n, 16, 927), 0, 1)
    if not glow:
        rim = np.clip((1.05 - r) / 0.26, 0, 1) ** 0.8
        shade = 0.085 + 0.05 * np.clip(0.5 + 0.4 * tiled_noise(n, 24, 928), 0, 1)
        return np.dstack([shade * 1.25, shade, shade * 0.8, 0.92 * rim * patches])
    light = 0.20 * np.clip(1 - r / 0.95, 0, 1) ** 0.7 * (0.6 + 0.4 * patches)
    rng, specks = np.random.default_rng(925), np.zeros((n, n))
    yy, xx = np.mgrid[0:n, 0:n]
    for _ in range(230):
        a, d, size = rng.uniform(0, 2 * np.pi), 0.92 * np.sqrt(rng.random()), rng.uniform(1.1, 2.9)
        cx, cy = (0.5 + 0.5 * np.cos(a) * d / 1.1) * n, (0.5 + 0.5 * np.sin(a) * d / 1.1) * n
        q = ((xx - cx) ** 2 + (yy - cy) ** 2) / size ** 2
        specks = np.maximum(specks, rng.uniform(0.35, 1.0) * (np.exp(-q) + 0.10 * np.exp(-q / 12)))
    ramp = np.array([[0, 0.9, 0.26, 0.05], [0.4, 1.0, 0.40, 0.08], [1.0, 1.0, 0.72, 0.34]])
    return np.dstack([np.stack([np.interp(specks, ramp[:, 0], ramp[:, c]) for c in (1, 2, 3)], -1), np.clip(light + specks, 0, 1)])


def storm_wall(fire):
    """The wall of a fire tornado: streaks that climb as they go round, torn into threads. Tiles both ways. In fire, or (not
    {@code fire}) white for its smoke."""
    w, h = 1024, 512
    def streaks(long, thin, seed):  # smooth noise, long round the funnel, then sheared by whole turns so that it still tiles
        kx, ky = np.meshgrid(np.fft.fftfreq(w) * w, np.fft.fftfreq(h) * h)
        f = np.fft.ifft2(np.fft.fft2(np.random.default_rng(seed).normal(size=(h, w))) * np.exp(-((np.abs(kx) - long) / (long * 0.7)) ** 2 - ((np.abs(ky) - thin) / (thin * 0.5)) ** 2)).real
        f /= f.std()
        rows = (np.arange(h)[:, None] + np.round(np.arange(w) * h / w * 2).astype(int)[None, :]) % h
        return f[rows, np.arange(w)[None, :]]
    a, b, c = streaks(2.0, 3.5, 931), streaks(4, 8, 932), streaks(8, 18, 933)
    if not fire:
        a, b, c = np.roll(a, 311, 1), np.roll(b, 97, 1), np.roll(c, 533, 1)
    v = np.clip(0.50 + 0.30 * a + 0.16 * b + 0.07 * c, 0, 1.25)
    if not fire:
        return white(np.clip(v * 1.15 - 0.12, 0, 1) ** 1.2)
    threads = np.clip(b * 0.5 + c * 0.35 - 0.45, 0, 1) * np.clip(v * 1.5, 0, 1)
    heat = np.clip(v * 0.92 + 0.45 * threads, 0, 1.2)
    ramp = np.array([[0.0, 0.20, 0.02, 0.0], [0.30, 0.55, 0.07, 0.01], [0.55, 1.0, 0.33, 0.04], [0.8, 1.0, 0.63, 0.18], [1.1, 1.0, 0.94, 0.72]])
    return np.dstack([np.stack([np.interp(heat, ramp[:, 0], ramp[:, k]) for k in (1, 2, 3)], -1), np.clip((heat - 0.16) * 1.75, 0, 1)])


def flame_strip():
    """Flamethrower jet strip (FlameJetRenderer), tileable along u, which the renderer scrolls: streaky turbulent fire,
    dense along the middle and ragged at the edges across v."""
    w, h = 64, 32
    n = 0.55 * wrapped_noise(w, h, 4, 6, 810) + 0.3 * wrapped_noise(w, h, 8, 12, 811) + 0.15 * wrapped_noise(w, h, 16, 16, 812)
    x, y = grid(w, h)
    edge = 0.62 + 0.5 * (n - 0.5)  # ragged edge across the strip
    a = soft(np.abs(y) / np.maximum(edge, 0.15), 0.9) * (0.65 + 0.7 * (n - 0.5))
    img = white(np.clip(a * 1.5, 0, 1))
    img[..., :3] = np.clip(0.7 + 0.3 * soft(np.abs(y) / 0.5, 1) + 0.2 * (n - 0.5), 0, 1)[..., None]
    return img

def reticle():
    """Hologram lock-on reticle: broken outer ring, inner ring, 4 ticks, centre dot."""
    x, y = grid(64)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    outer = np.exp(-((r - 0.86) / 0.035) ** 2) * (np.cos(th * 4) > -0.35)
    inner = np.exp(-((r - 0.5) / 0.03) ** 2) * 0.7
    ticks = ((np.abs(x) < 0.035) | (np.abs(y) < 0.035)) & (r > 0.58) & (r < 0.78)
    dot = soft(r / 0.07, 2)
    return white(outer + inner + ticks * 0.9 + dot)

def chevron():
    """Javelin target mark: two stacked chevrons pointing down, the lower one brighter."""
    x, y = grid(64)
    out = np.zeros_like(x)
    for top, a in ((-0.55, 0.55), (0.0, 1.0)):
        d = np.abs(y - top - 0.55 * (1 - np.abs(x) / 0.8)) * (np.abs(x) < 0.8)
        out = np.maximum(out, a * np.exp(-(d / 0.07) ** 2) * (np.abs(x) < 0.8))
    return white(out)

def scanlines():
    """Tiling hologram scanline mask (multiplied over hologram quads)."""
    y = np.arange(16)[:, None] * np.ones((1, 16))
    a = 0.55 + 0.45 * (y % 4 < 2)
    return white(a)

def decal():
    """Impact scorch: hot centre and jagged rim; renderer cools it from energy colour to dark over 3-5 s."""
    x, y = grid(16)
    r, th = np.hypot(x, y), np.arctan2(y, x)
    jag = 0.75 + 0.2 * np.sin(th * 7 + 1.3) + 0.08 * np.sin(th * 13)
    return white(soft(r / jag, 1.3))

def casing():
    """Casing texture: metal shell with a glowing energy band, mapped on a tiny box by CasingRenderer."""
    img = np.zeros((8, 8, 4)); img[..., 3] = 1
    img[..., :3] = 0.62
    img[0, :, :3] = 0.85; img[-1, :, :3] = 0.35
    img[3:5, :, :3] = 1.0  # band, emissive-tinted
    return img

VFX_SPRITES = {
    "particle/spark.png": spark, "particle/ember.png": ember,
    **{f"particle/smoke_puff_{i}.png": (lambda i=i: smoke_puff(10 + i)) for i in range(4)},
    **{f"particle/heat_haze_{i}.png": (lambda i=i: heat_haze(20 + i)) for i in range(2)},
    "particle/shockwave_ring.png": shockwave_ring,
    **{f"particle/muzzle_flash_{i}.png": (lambda i=i: muzzle_flash(i)) for i in range(4)},
    **{f"particle/debris_{i}.png": (lambda i=i: debris(30 + i)) for i in range(4)},
    "particle/muzzle_ring.png": muzzle_ring,
    **{f"particle/impact_splash_{i}.png": (lambda i=i: impact_splash(i)) for i in range(3)},
    **{f"particle/smoke_wisp_{i}.png": (lambda i=i: smoke_wisp(i)) for i in range(3)},
    "vfx/tracer.png": tracer, "vfx/reticle.png": reticle, "vfx/chevron.png": chevron, "vfx/scanlines.png": scanlines,
    "vfx/decal.png": decal, "vfx/casing.png": casing, "vfx/scorch.png": scorch,
    **{f"particle/fireball_{i}.png": (lambda i=i: fireball(i)) for i in range(6)},
    **{f"particle/blast_smoke_{i}.png": (lambda i=i: blast_smoke(500 + i)) for i in range(4)},
    **{f"particle/flame_{i}.png": (lambda i=i: flame(i)) for i in range(3)},
    "particle/dust_ring.png": dust_ring,
    **{f"particle/flame_jet_{i}.png": (lambda i=i: flame_jet(i)) for i in range(6)},
    "particle/wind_streak.png": wind_streak,
    "vfx/pebble.png": pebble, "vfx/snow_clump.png": snow_clump, "vfx/potato_chunk.png": potato_chunk,
    "vfx/blast_smoke.png": lambda: blast_sheets()[0], "vfx/blast_fire.png": lambda: blast_sheets()[1],
    "vfx/plasma_body.png": lambda: plasma_sheets()[0], "vfx/plasma_core.png": lambda: plasma_sheets()[1],
    **{f"vfx/superheat_{i}.png": (lambda i=i: superheat(i)) for i in range(5)},
    "vfx/deflect_cells.png": deflect_cells, "vfx/vortex.png": vortex, "vfx/plasma_web.png": plasma_web, "vfx/blast_glow.png": blast_glow, "vfx/blast_front.png": blast_front,
    "vfx/arc.png": arc, "vfx/flame_jet.png": flame_strip, "vfx/flame_tongue.png": flame_sheet, "vfx/fire_char.png": lambda: fire_ground(False), "vfx/fire_embers.png": lambda: fire_ground(True),
    "vfx/storm_fire.png": lambda: storm_wall(True), "vfx/storm_smoke.png": lambda: storm_wall(False), "vfx/orb.png": orb, "vfx/flare.png": flare,
    **{f"vfx/storm_figure_{i}.png": (lambda i=i: storm_figure(i)) for i in range(3)}, "vfx/storm_haze.png": storm_haze, "vfx/storm_wave.png": storm_wave,
}


TEXTURES = {
    "block/turret_base.png": lambda: paint_model("turret_base")[0],
    "block/turret_base_e.png": lambda: paint_model("turret_base")[1],
    "item/gun_turret.png": lambda: paint_model("gun_turret")[0],
    "item/gun_turret_e.png": lambda: paint_model("gun_turret")[1],
    "item/machine_gun_turret.png": lambda: paint_model("machine_gun_turret")[0],
    "item/machine_gun_turret_e.png": lambda: paint_model("machine_gun_turret")[1],
    "item/executioner_turret.png": lambda: paint_model("executioner_turret")[0],
    "item/executioner_turret_e.png": lambda: paint_model("executioner_turret")[1],
    "item/autocannon_turret.png": lambda: paint_model("autocannon_turret")[0],
    "item/autocannon_turret_e.png": lambda: paint_model("autocannon_turret")[1],
    "item/anti_air_turret.png": lambda: paint_model("anti_air_turret")[0],
    "item/anti_air_turret_e.png": lambda: paint_model("anti_air_turret")[1],
    "item/flak_cannon_turret.png": lambda: paint_model("flak_cannon_turret")[0],
    "item/flak_cannon_turret_e.png": lambda: paint_model("flak_cannon_turret")[1],
    "item/shotgun_turret.png": lambda: paint_model("shotgun_turret")[0],
    "item/shotgun_turret_e.png": lambda: paint_model("shotgun_turret")[1],
    "item/kinetic_rounds.png": kinetic_rounds,
    "item/scatter_shells.png": scatter_shells,
    "item/creative_ammo.png": creative_ammo,
    "item/sniper_rounds.png": sniper_rounds,
    "item/rockets.png": rockets,
    "item/sniper_turret.png": lambda: paint_model("sniper_turret")[0],
    "item/sniper_turret_e.png": lambda: paint_model("sniper_turret")[1],
    "item/rocket_launcher_turret.png": lambda: paint_model("rocket_launcher_turret")[0],
    "item/rocket_launcher_turret_e.png": lambda: paint_model("rocket_launcher_turret")[1],
    "item/cluster_battery_turret.png": lambda: paint_model("cluster_battery_turret")[0],
    "item/cluster_battery_turret_e.png": lambda: paint_model("cluster_battery_turret")[1],
    "entity/turret_cluster_rocket.png": lambda: paint_model("entity/turret_cluster_rocket")[0],
    "entity/turret_cluster_rocket_e.png": lambda: paint_model("entity/turret_cluster_rocket")[1],
    "entity/turret_rocket.png": lambda: paint_model("entity/turret_rocket")[0],
    "entity/turret_brood_capsule.png": lambda: paint_model("entity/turret_brood_capsule")[0],
    "entity/turret_brood_capsule_e.png": lambda: paint_model("entity/turret_brood_capsule")[1],
    "entity/hive_drone.png": lambda: paint_model("entity/hive_drone")[0],
    "entity/hive_drone_e.png": lambda: paint_model("entity/hive_drone")[1],
    "entity/brood_spider.png": lambda: paint_model("entity/brood_spider")[0],
    "entity/brood_spider_e.png": lambda: paint_model("entity/brood_spider")[1],
    "entity/turret_javelin.png": lambda: paint_model("entity/turret_javelin")[0],
    "entity/turret_javelin_e.png": lambda: paint_model("entity/turret_javelin")[1],
    "entity/turret_missile.png": lambda: paint_model("entity/turret_missile")[0],
    "entity/turret_missile_e.png": lambda: paint_model("entity/turret_missile")[1],
    "block/large_turret_base.png": lambda: paint_model("large_turret_base")[0],
    "block/large_turret_base_e.png": lambda: paint_model("large_turret_base")[1],
    "block/fortress_turret_base.png": lambda: paint_model("fortress_turret_base")[0],
    "block/fortress_turret_base_e.png": lambda: paint_model("fortress_turret_base")[1],
    "item/missile_launcher_turret.png": lambda: paint_model("missile_launcher_turret")[0],
    "item/missile_launcher_turret_e.png": lambda: paint_model("missile_launcher_turret")[1],
    "item/missiles.png": missiles,
    "item/blue_inferno_turret.png": lambda: paint_model("blue_inferno_turret")[0],
    "item/blue_inferno_turret_e.png": lambda: paint_model("blue_inferno_turret")[1],
    "item/flamethrower_turret.png": lambda: paint_model("flamethrower_turret")[0],
    "item/flamethrower_turret_e.png": lambda: paint_model("flamethrower_turret")[1],
    "item/thunderhead_turret.png": lambda: paint_model("thunderhead_turret")[0],
    "item/thunderhead_turret_e.png": lambda: paint_model("thunderhead_turret")[1],
    "item/tesla_turret.png": lambda: paint_model("tesla_turret")[0],
    "item/tesla_turret_e.png": lambda: paint_model("tesla_turret")[1],
    "item/fuel_canister.png": fuel_canister,
    "item/laser_cell.png": laser_cell,
    "item/empty_laser_cell.png": empty_laser_cell,
    "item/plasma_cell.png": plasma_cell, "item/empty_plasma_cell.png": empty_plasma_cell,
    "block/creative_power_source.png": creative_power_source,
    "gui/workstation.png": workstation_gui,
    **{f"block/{n}.png": (lambda n=n: paint_model(n)[0]) for n in ("part_workstation", "part_assembler", "module_workstation", "ammo_workstation", "charging_station")},
    **{f"block/{n}_e.png": (lambda n=n: paint_model(n)[1]) for n in ("part_workstation", "part_assembler", "module_workstation", "ammo_workstation", "charging_station")},
    "item/laser_scythe_turret.png": lambda: paint_model("laser_scythe_turret")[0],
    "item/laser_scythe_turret_e.png": lambda: paint_model("laser_scythe_turret")[1],
    "item/laser_rifle_turret.png": lambda: paint_model("laser_rifle_turret")[0],
    "item/laser_rifle_turret_e.png": lambda: paint_model("laser_rifle_turret")[1],
    "item/rail_slugs.png": rail_slugs,
    "item/mortar_shells.png": mortar_shells,
    "item/javelin_missile.png": javelin_missile, "item/hive_drone.png": hive_drone, "item/brood_capsule.png": brood_capsule,
    "item/mortar_turret.png": lambda: paint_model("mortar_turret")[0],
    "item/mortar_turret_e.png": lambda: paint_model("mortar_turret")[1],
    "item/repulsor_turret.png": lambda: paint_model("repulsor_turret")[0],
    "item/repulsor_turret_e.png": lambda: paint_model("repulsor_turret")[1],
    "item/repulsor_dome_turret.png": lambda: paint_model("repulsor_dome_turret")[0],
    "item/repulsor_dome_turret_e.png": lambda: paint_model("repulsor_dome_turret")[1],
    "vfx/dome.png": lambda: dome_shell(),
    "entity/turret_firestorm_shell.png": lambda: paint_model("entity/turret_firestorm_shell")[0],
    "entity/turret_firestorm_shell_e.png": lambda: paint_model("entity/turret_firestorm_shell")[1],
    "entity/turret_mortar_shell.png": lambda: paint_model("entity/turret_mortar_shell")[0],
    "entity/turret_mortar_shell_e.png": lambda: paint_model("entity/turret_mortar_shell")[1],
    **{f"item/{name}{suffix}.png": (lambda name=name, i=i: paint_model(name)[i])
       for name in ("ion_rifle_turret", "plasma_repeater_turret", "hyperion_array_turret", "plasma_cannon_turret", "supernova_cannon_turret", "reaper_turret", "firestorm_turret", "oblivion_turret", "harbinger_turret", "ion_resonator_turret") for i, suffix in ((0, ""), (1, "_e"))},
    "item/hive_carrier_turret.png": lambda: paint_model("hive_carrier_turret")[0],
    "item/hive_carrier_turret_e.png": lambda: paint_model("hive_carrier_turret")[1],
    "item/brood_cannon_turret.png": lambda: paint_model("brood_cannon_turret")[0],
    "item/brood_cannon_turret_e.png": lambda: paint_model("brood_cannon_turret")[1],
    "item/skyguard_turret.png": lambda: paint_model("skyguard_turret")[0],
    "item/skyguard_turret_e.png": lambda: paint_model("skyguard_turret")[1],
    "item/javelin_turret.png": lambda: paint_model("javelin_turret")[0],
    "item/javelin_turret_e.png": lambda: paint_model("javelin_turret")[1],
    "item/railgun_turret.png": lambda: paint_model("railgun_turret")[0],
    "item/railgun_turret_e.png": lambda: paint_model("railgun_turret")[1],
    "item/damaged_large_turret_base.png": damaged_large_base,
    "item/damaged_fortress_turret_base.png": damaged_fortress_base,
    "entity/turret_rocket_e.png": lambda: paint_model("entity/turret_rocket")[1],
    **{f"item/{name}.png": (lambda name=name: modifier_chip(name)) for name in MODIFIER_GLYPHS},
    **{f"item/{name}_mk{mk}.png": (lambda name=name, mk=mk: modifier_chip(name, mk)) for name in MODIFIER_GLYPHS for mk in (2, 3)},
    "item/repair_kit.png": repair_kit,
    "item/tier_upgrade_kit_t2.png": lambda: upgrade_kit(2),
    "item/tier_upgrade_kit_t3.png": lambda: upgrade_kit(3),
    "item/augment_core_mk2.png": lambda: augment_core(2),
    "item/augment_core_mk3.png": lambda: augment_core(3),
    "item/turret_configurator.png": configurator,
    "item/turret_codex.png": codex,
    "item/damaged_turret_base.png": damaged_base,
    "block/makeshift_turret_base.png": lambda: paint_model("makeshift_turret_base")[0],
    "block/makeshift_turret_base_e.png": lambda: paint_model("makeshift_turret_base")[1],  # all transparent: no glow
    **{f"block/makeshift_cracks_{level}.png": (lambda level=level: makeshift_cracks(level)) for level in range(3)},
    **{f"item/{name}{suffix}.png": (lambda name=name, i=i: paint_model(name)[i])  # early game: the _e is all transparent (no glow)
       for name in ("cobblestone_turret", "snowball_repeater", "potato_shotgun", "arrow_launcher") for i, suffix in ((0, ""), (1, "_e"))},
    "gui/turret.png": turret_gui,
    "gui/turret_plain.png": lambda: turret_gui(plain=True),
    "gui/control_hub.png": control_hub_gui,
    "gui/feed_hub.png": feed_hub_gui, "gui/feed_hub_plain.png": lambda: feed_hub_gui(plain=True), "block/feed_hub.png": feed_hub, "block/feed_hub_glow.png": feed_hub_glow,
    "block/feed_hub_panel.png": feed_hub_panel, "block/feed_hub_edge.png": feed_hub_edge,
    "block/feed_hub_edge_glow.png": feed_hub_edge_glow,
    "block/hub_casing.png": hub_casing, "block/hub_power_port.png": hub_power_port, "block/hub_power_port_glow.png": hub_power_port_glow,
    "block/hub_interface_front.png": hub_interface_front, "block/hub_interface_recess.png": hub_interface_recess, "block/hub_screen_off.png": hub_screen_off,
    "block/hub_screen_radar.png": hub_screen_radar, "block/hub_screen_alert.png": hub_screen_alert,
    "item/hub_connector.png": hub_connector, "item/hub_connector_linked.png": lambda: hub_connector(linked=True),
    "item/overwatch_link.png": overwatch_link, "item/overwatch_link_linked.png": lambda: overwatch_link(linked=True),
    **{f"block/satellite_uplink_t{tier}{suffix}.png": (lambda tier=tier, i=i: paint_model(f"satellite_uplink_t{tier}")[i])
       for tier in (1, 2, 3) for i, suffix in ((0, ""), (1, "_e"))},
    **VFX_SPRITES,
}
MCMETA = {"block/hub_screen_radar.png": {"animation": {"frametime": 3}}, "block/hub_screen_alert.png": {"animation": {"frametime": 10}}}

if __name__ == "__main__":
    for rel, make in TEXTURES.items():
        path = OUT / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        pixels = (np.clip(make(), 0, 1) * 255).round().astype(np.uint8)
        Image.fromarray(pixels, "RGBA").save(path)
        print("wrote", path.relative_to(OUT.parents[5]))
    for rel, meta in MCMETA.items():
        (OUT / (rel + ".mcmeta")).write_text(json.dumps(meta) + "\n")
