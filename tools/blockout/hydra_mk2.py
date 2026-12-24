#!/usr/bin/env python3
"""Adds the Mk2 parts (0.6.7) to the hand-edited Missile Launcher geo: a fourth row of tubes on top of each pod (tubes 12-13 left,
14-15 right, as MissileLauncherWeapon numbers them), with mk2_* bones that show only on the Mk2 module. Safe to run again.

    cd tools/blockout && python3 hydra_mk2.py
"""
import json
import sys

sys.path.insert(0, ".")
from kit import GEO, Kit  # noqa: E402
import geo_check  # noqa: E402

P, POD_X, COLUMN, ROW = 12.0, 11.75, 2.9, 5.2  # design_weapons.py ML_*
FREE = 64  # the Mk1's faces end above this row of its 128x128 sheet
NAME = "missile_launcher_turret"

path = GEO + NAME + ".geo.json"
data = json.load(open(path))
geo = data["minecraft:geometry"][0]
own = lambda n: n.startswith(("mk2_", "glow_mk2_")) or n in {f"{b}_{i}" for b in ("missile", "muzzle") for i in range(12, 16)}
geo["bones"] = [b for b in geo["bones"] if not own(b["name"])]
k = Kit(128)
k.cursor = [0, FREE, 0]
y = P + 2 * ROW
for side, n in ((-1, "l"), (1, "r")):
    x0, x1 = sorted((side * 5.5, side * 18))
    k.bone(f"mk2_pod_{n}", f"pod_{n}", pivot=(side * POD_X, P + 8, 0), cubes=[
        k.box("mk2pod", x0 + 0.1, P + 7.9, -9.9, x1 - 0.1, y + 3.0, 8.9), k.box("mk2lip", x0 - 0.2, P + 8.35, -10.4, x1 + 0.2, y + 3.4, -9.5)])
    k.bone(f"mk2_stripe_{n}", f"mk2_pod_{n}", pivot=(side * POD_X, y, 0), cubes=[k.box("mk2band", x0 - 0.1, y - 1.6, 3.4, x1 + 0.1, y + 3.25, 6.0)])
    e0, e1 = sorted((side * 17.9, side * 18.05))
    k.bone(f"glow_mk2_pod_{n}", f"mk2_pod_{n}", pivot=(side * 18, y, 0), cubes=[k.box("mk2glow", e0, y + 0.8, -8.0, e1, y + 1.5, 2.4)])
    xs = [side * (POD_X - COLUMN), side * (POD_X + COLUMN)]
    k.bone(f"mk2_bores_{n}", f"mk2_pod_{n}", pivot=(side * POD_X, y, -10.4), cubes=[k.box("mk2bore", x - 2, y - 2, -10.5, x + 2, y + 2, -10.3) for x in xs])
    for c, x in enumerate(xs):
        i = 12 + (0 if side < 0 else 2) + c
        k.bone(f"missile_{i}", f"mk2_pod_{n}", pivot=(x, y, -10.4), cubes=[k.box("mnose", x - 1.6, y - 1.6, -11, x + 1.6, y + 1.6, -10.4),
               k.box("mtip", x - 0.9, y - 0.9, -11.8, x + 0.9, y + 0.9, -11), k.box("mpoint", x - 0.4, y - 0.4, -12.2, x + 0.4, y + 0.4, -11.8)])
        k.bone(f"muzzle_{i}", f"mk2_pod_{n}", pivot=(x, y, -12.4))
assert k.cursor[1] + k.cursor[2] <= 128, "texture too small"
fresh = {b["name"] for b in k.bones}
before = [json.dumps(b) for b in geo["bones"]]
bones = geo["bones"] + k.bones
merged, left = geo_check.optimize(NAME, bones, 128, 128)
assert not left, f"z-fighting {sorted(left)[:5]}"
changed = [b["name"] for b, old in zip(bones, before) if json.dumps(b) != old]
print("Mk1 bones the check touched:", changed)
geo["bones"] = bones
json.dump(data, open(path, "w"), indent="\t")
print("wrote", len(fresh), "bones, rows to", k.cursor[1] + k.cursor[2])
