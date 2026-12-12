#!/usr/bin/env python3
"""Regenerates only the named models of design_weapons.py (its bottom block rebuilds every weapon, including the
hand-edited Missile Launcher, and takes minutes): run from tools/blockout/, function:geo-name pairs.

    cd tools/blockout && python3 gen_some.py anti_air:anti_air_turret flak_cannon:flak_cannon_turret
"""
import sys

sys.path.insert(0, ".")
src = open("design_weapons.py").read()
body = src[:src.index("\nout = sys.argv[1]")]
ns = {"__name__": "design_weapons"}
exec(compile(body, "design_weapons.py", "exec"), ns)
for arg in sys.argv[1:]:
    fn, geo = arg.split(":")
    ns[fn](ns["GEO"] + f"{geo}.geo.json")
    print("wrote", geo)
