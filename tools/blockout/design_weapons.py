"""Weapon modules v2 (~1 block): shared yoke + per-weapon receiver and barrels. PLAN 6.2 bone names.
Origin = top of the base's turntable (weapon_mount), +Y = mount axis, barrels point north (-Z). Units px."""
import math
import os
import sys
from kit import Kit, GEO, TAN22

P = 7.0  # pitch axle height above the mount -> pivot_height 0.4375


def yoke(k):
    """Turntable, base plate and two arms holding the pitch axle (all on yaw_pivot)."""
    cubes = k.octagon("turn", 4.6, 0, 1.4)
    cubes.append(k.box("yplate", -5.6, 1.4, -3.4, 5.6, 2.6, 3.4))
    for side in (-1, 1):
        x0, x1 = sorted((side * 5.0, side * 6.6))
        cubes.append(k.box("arm", x0, 2.6, -2.6, x1, P + 1.2, 2.6))
        cubes.append(k.box("armcap", x0, P + 1.2, -1.8, x1, P + 2.2, 1.8))
        cubes.append(k.box("armrib", min(side * 6.6, side * 7.1), 3.2, -1.2, max(side * 6.6, side * 7.1), P - 0.5, 1.2))
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -7.2, 7.2, 2.4))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))


def gun(path):
    k = Kit(128)
    yoke(k)
    body = [k.box("rcv", -4.2, 3.4, -6.0, 4.2, 10.6, 6.0),
            k.box("rcvtop", -3.4, 10.6, -5.0, 3.4, 11.6, 5.0),
            k.box("rcvrear", -3.4, 4.2, 6.0, 3.4, 9.8, 7.6)]
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=body)
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -4.9, 4.0, -5.0, -4.2, 10.0, 4.6), k.box("sideplate", 4.2, 4.0, -5.0, 4.9, 10.0, 4.6),
        k.box("chin", -3.0, 2.6, -6.0, 3.0, 3.4, 1.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.95, 8.6, -4.0, -4.85, 9.1, 3.6), k.box("gstrip", 4.85, 8.6, -4.0, 4.95, 9.1, 3.6)])
    k.bone("vent_l", "body", pivot=(-1.6, 11.6, 5.0), cubes=[k.box("vent", -3.0, 11.6, 1.4, -0.4, 12.2, 5.0)])
    k.bone("vent_r", "body", pivot=(1.6, 11.6, 5.0), cubes=[k.box("vent", 0.4, 11.6, 1.4, 3.0, 12.2, 5.0)])
    k.bone("sensor", "body", pivot=(-2.0, 12.2, -2.0), cubes=[
        k.box("scope", -3.3, 11.6, -4.6, -0.7, 13.6, 1.0), k.box("scopehood", -3.5, 13.0, -5.2, -0.5, 13.8, -3.6)])
    k.bone("glow_lens", "sensor", pivot=(-2.0, 12.6, -4.7), cubes=[k.box("lens", -2.8, 11.9, -4.75, -1.2, 13.0, -4.6)])
    barrel = k.rod_z("gbarrel", 0, P, -23.6, -6.0, 2.4) + [
        k.box("shroud", -2.1, P - 2.1, -12.0, 2.1, P + 2.1, -6.0),
        k.box("collar", -1.5, P - 1.5, -18.0, 1.5, P + 1.5, -17.2)]
    k.bone("barrel_0", "body", pivot=(0, P, -6.0), cubes=barrel)
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -9.0), cubes=[
        k.box("gring", -2.2, P - 2.2, -8.4, 2.2, P + 2.2, -7.8), k.box("gring", -2.2, P - 2.2, -11.0, 2.2, P + 2.2, -10.4)])
    k.bone("muzzle_brake", "barrel_0", pivot=(0, P, -23.6), cubes=[
        k.box("brake", -1.6, P - 1.3, -25.2, 1.6, P + 1.3, -23.4), k.box("brakefin", -1.9, P - 0.4, -24.9, 1.9, P + 0.4, -23.7)])
    k.bone("bore", "barrel_0", pivot=(0, P, -25.2), cubes=[k.box("bore", -0.8, P - 0.8, -25.25, 0.8, P + 0.8, -25.15)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -25.4))
    k.bone("eject_0", "body", pivot=(4.9, P + 0.5, 0.5))
    # Mk2 (0.6.0 batch 3): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays,
    # inside the yoke arms (|x| < 4.9), each face at least 0.1 px off the Mk1's. Cheek plates either side of the shroud on
    # the receiver's front, a second magazine on top beside the scope (a taller silhouette; 0.2 px short of the right vent,
    # which opens in the clips), a second sleeve on the barrel ahead of the collar, and hazard bands round the receiver's
    # back and the magazine.
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2cheek", -4.0, 4.0, -6.6, -2.4, 10.0, -6.1), k.box("mk2cheek", 2.4, 4.0, -6.6, 4.0, 10.0, -6.1)])
    k.bone("mk2_mag", "body", pivot=(0, P, 0), cubes=[k.box("mk2mag", 0.6, 11.7, -3.6, 3.2, 13.6, 1.0)])
    k.bone("mk2_shroud", "barrel_0", pivot=(0, P, -20.0), cubes=[k.box("mk2sleeve", -1.6, P - 1.6, -22.6, 1.6, P + 1.6, -18.4)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -3.5, 4.1, 6.4, 3.5, 9.9, 7.4),
                                                       k.box("mk2band2", 0.5, 12.3, -1.6, 3.3, 13.0, -0.6)])
    k.write("gun_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def machine_gun(path):
    k = Kit(128)
    yoke(k)
    body = [k.box("rcv", -4.3, 3.0, -5.0, 4.3, 11.0, 6.0),
            k.box("rcvtop", -3.6, 11.0, -4.2, 3.6, 11.8, 6.0)]
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=body)
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("ammobox", -3.0, 11.8, -0.5, 3.4, 15.0, 5.6), k.box("ammolid", -3.2, 15.0, 0.0, 3.6, 15.6, 5.2),
        k.box("feed", 3.4, 12.2, 0.6, 4.4, 14.6, 3.4), k.box("sideplate", -4.9, 3.6, -4.0, -4.3, 10.4, 5.0),
        k.box("sideplate", 4.3, 3.6, -4.0, 4.9, 10.4, 5.0), k.box("collar", -3.3, P - 3.3, -6.4, 3.3, P + 3.3, -5.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.95, 9.0, -3.4, -4.85, 9.5, 4.4), k.box("gstrip", 4.85, 9.0, -3.4, 4.95, 9.5, 4.4),
        k.box("ammoglow", -2.4, 13.0, -0.55, 2.8, 13.6, -0.45)])
    k.bone("vent_l", "body", pivot=(-4.9, 5.0, 3.0), cubes=[k.box("vent", -5.0, 4.2, 2.6, -4.85, 6.6, 5.4)])
    k.bone("vent_r", "body", pivot=(4.9, 5.0, 3.0), cubes=[k.box("vent", 4.85, 4.2, 2.6, 5.0, 6.6, 5.4)])
    k.bone("fan", "body", pivot=(0, P, 6.4), cubes=[
        k.box("fanframe", -2.8, P - 2.8, 6.0, 2.8, P + 2.8, 6.8), k.box("blade", -2.3, P - 0.4, 6.8, 2.3, P + 0.4, 7.1),
        k.box("bladev", -0.4, P - 2.3, 6.8, 0.4, P + 2.3, 7.1)])
    k.bone("sensor", "body", pivot=(-2.4, 11.8, -3.0), cubes=[k.box("scope", -3.6, 11.0, -4.8, -1.2, 12.6, -1.4)])
    k.bone("glow_lens", "sensor", pivot=(-2.4, 11.8, -4.9), cubes=[k.box("lens", -3.1, 11.3, -4.9, -1.7, 12.3, -4.75)])
    # rotary cluster around the bore axis (0, P): six barrels, rear hub, mid and front clamps
    import math
    cluster = [k.box("hub", -2.9, P - 2.9, -8.0, 2.9, P + 2.9, -6.4),
               k.box("clamp", -2.9, P - 2.9, -14.6, 2.9, P + 2.9, -13.8),
               k.box("front", -2.8, P - 2.8, -21.4, 2.8, P + 2.8, -20.7),
               k.box("spindle", -0.6, P - 0.6, -21.0, 0.6, P + 0.6, -8.0)]
    for i in range(6):
        a = math.radians(60 * i + 30)
        cx, cy = 1.9 * math.cos(a), P + 1.9 * math.sin(a)
        cluster.append(k.box("mgbarrel", cx - 0.55, cy - 0.55, -24.0, cx + 0.55, cy + 0.55, -8.0))
    k.bone("barrel_cluster", "body", pivot=(0, P, -6.4), cubes=cluster)
    k.bone("glow_barrels", "barrel_cluster", pivot=(0, P, -14), cubes=[
        k.box("gring", -3.0, P - 3.0, -13.75, 3.0, P + 3.0, -13.45), k.box("gring2", -2.9, P - 2.9, -20.65, 2.9, P + 2.9, -20.35)])
    for i in range(4):  # four of the six barrel tips; the code reads up to four muzzles
        a = math.radians(60 * (i + 1) - 30)
        k.bone(f"muzzle_{i}", "barrel_cluster", pivot=(round(1.9 * math.cos(a), 4), round(P + 1.9 * math.sin(a), 4), -24.2))
    k.bone("eject_0", "body", pivot=(4.9, P - 1.0, 0.5))
    # Mk2 (0.6.0): bones named mk2_* show only on the Mk2 module (WeaponModel). Added last so the Mk1's UV layout stays.
    # Kept inside the yoke arms (|x| < 4.9): cheek plates either side of the barrel collar on the receiver's front, a
    # plate on the receiver beside the scope, a second ammo box stacked on the first (a taller silhouette), and a
    # hazard-striped rank band round each box.
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2cheek", -4.4, 3.4, -5.5, -3.5, 10.6, -5.0), k.box("mk2cheek", 3.5, 3.4, -5.5, 4.4, 10.6, -5.0),
        k.box("mk2top", -1.0, 11.8, -4.2, 3.6, 12.6, -0.8)])
    k.bone("mk2_ammo", "body", pivot=(0, P, 0), cubes=[k.box("mk2box", -3.0, 15.6, 0.4, 3.4, 17.8, 5.0)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2band", -3.1, 11.9, 3.5, 3.5, 14.9, 4.7), k.box("mk2band2", -3.1, 16.2, 0.3, 3.5, 17.0, 5.1)])
    k.write("machine_gun_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def shotgun(path):
    k = Kit(128)
    yoke(k)
    body = [k.box("rcv", -4.4, 3.4, -5.0, 4.4, 10.4, 6.0),
            k.box("rcvtop", -3.8, 10.4, -4.2, 3.8, 11.0, 5.4)]
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=body)
    fins = [k.box("sink", x - 0.3, 11.0, -3.0, x + 0.3, 12.6, 4.2) for x in (-2.7, -0.9, 0.9, 2.7)]
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=fins + [
        k.box("sideplate", -4.95, 4.0, -4.0, -4.4, 9.8, 5.0), k.box("sideplate", 4.4, 4.0, -4.0, 4.95, 9.8, 5.0),
        k.box("stock", -3.0, 4.4, 6.0, 3.0, 9.0, 8.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -5.0, 5.0, -3.4, -4.9, 5.5, 4.4), k.box("gstrip", 4.9, 5.0, -3.4, 5.0, 5.5, 4.4)])
    k.bone("vent_l", "body", pivot=(-4.95, 8.0, 3.0), cubes=[k.box("vent", -5.05, 6.4, 1.0, -4.95, 9.2, 4.6)])
    k.bone("vent_r", "body", pivot=(4.95, 8.0, 3.0), cubes=[k.box("vent", 4.95, 6.4, 1.0, 5.05, 9.2, 4.6)])
    k.bone("sensor", "body", pivot=(2.4, 11.0, 0.0), cubes=[k.box("scope", 1.2, 11.0, -2.6, 3.6, 12.4, 1.6)])
    k.bone("glow_lens", "sensor", pivot=(2.4, 11.7, -2.7), cubes=[k.box("lens", 1.7, 11.2, -2.75, 3.1, 12.2, -2.6)])
    barrels = k.rod_z("sgbarrel", -1.5, P + 0.4, -21.0, -5.0, 2.4) + k.rod_z("sgbarrel", 1.5, P + 0.4, -21.0, -5.0, 2.4)
    barrels.append(k.box("rib", -0.5, P + 1.4, -20.0, 0.5, P + 1.9, -5.0))
    k.bone("barrel_0", "body", pivot=(0, P + 0.4, -5.0), cubes=barrels)
    k.bone("muzzle_shroud", "barrel_0", pivot=(0, P + 0.4, -21.0), cubes=[
        k.box("collar", -2.95, P - 1.05, -21.4, -0.05, P + 1.85, -20.0), k.box("collar", 0.05, P - 1.05, -21.4, 2.95, P + 1.85, -20.0),
        k.box("bridge", -0.6, P - 0.2, -21.2, 0.6, P + 1.0, -20.2)])
    k.bone("bores", "muzzle_shroud", pivot=(0, P + 0.4, -21.4), cubes=[
        k.box("bore", -2.2, P - 0.3, -21.45, -0.8, P + 1.1, -21.35), k.box("bore", 0.8, P - 0.3, -21.45, 2.2, P + 1.1, -21.35)])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P + 0.4, -18.0), cubes=[
        k.box("gring", -3.0, P - 1.1, -18.6, -0.1, P + 1.9, -18.3), k.box("gring", 0.1, P - 1.1, -18.6, 3.0, P + 1.9, -18.3)])
    k.bone("pump", "barrel_0", pivot=(0, P - 1.4, -12.0), cubes=[
        k.box("pump", -2.9, P - 2.4, -15.0, 2.9, P - 0.8, -9.4), k.box("pumpgrip", -3.1, P - 2.2, -14.2, 3.1, P - 1.0, -13.4),
        k.box("pumpgrip", -3.1, P - 2.2, -11.8, 3.1, P - 1.0, -11.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P + 0.4, -21.6))
    k.bone("eject_0", "body", pivot=(4.95, P - 0.6, 1.0))
    # Mk2 (0.6.0), shown only on the Mk2 module: a heat shield over the barrels, a shell carrier on the stock's left side,
    # a rank band round the stock's end (all inside the yoke arms). Added last so the Mk1's UV layout stays.
    k.bone("mk2_heatshield", "barrel_0", pivot=(0, P + 0.4, -5.0), cubes=[
        k.box("mk2shield", -3.0, P + 2.0, -18.0, 3.0, P + 2.4, -7.0),
        k.box("mk2skirt", -3.0, P + 0.4, -18.0, -2.8, P + 2.0, -7.0), k.box("mk2skirt", 2.8, P + 0.4, -18.0, 3.0, P + 2.0, -7.0)])
    k.bone("mk2_shells", "body", pivot=(0, P, 0), cubes=[k.box("mk2carrier", -3.5, 4.8, 6.1, -3.0, 8.6, 7.1)] + [
        k.box("mk2shell", -3.9, y, 6.2, -3.5, y + 0.6, 7.0) for y in (5.0, 5.9, 6.8, 7.7)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -3.1, 4.3, 7.3, 3.1, 9.1, 7.9)])
    k.write("shotgun_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def sniper(path):
    """Long slim rifle with a big scope; the barrel reaches ~1.8 blocks."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -3.6, 3.6, -8.0, 3.6, 10.2, 7.0), k.box("rcvtop", -2.8, 10.2, -7.0, 2.8, 10.8, 5.0),
        k.box("stock", -2.4, 4.4, 7.0, 2.4, 9.4, 11.0), k.box("cheek", -1.8, 9.4, 7.4, 1.8, 10.4, 10.4)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -4.3, 4.2, -6.0, -3.6, 9.6, 5.0), k.box("sideplate", 3.6, 4.2, -6.0, 4.3, 9.6, 5.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.4, 8.0, -5.0, -4.3, 8.4, 4.0), k.box("gstrip", 4.3, 8.0, -5.0, 4.4, 8.4, 4.0)])
    k.bone("vent_l", "body", pivot=(-1.4, 10.8, 4.6), cubes=[k.box("vent", -2.4, 10.8, 1.0, -0.4, 11.2, 4.6)])
    k.bone("vent_r", "body", pivot=(1.4, 10.8, 4.6), cubes=[k.box("vent", 0.4, 10.8, 1.0, 2.4, 11.2, 4.6)])
    k.bone("sensor", "body", pivot=(0, 12.3, -2.0), cubes=[
        k.box("scope", -1.1, 11.2, -7.0, 1.1, 13.4, 3.0), k.box("bell", -1.4, 10.9, -8.2, 1.4, 13.7, -7.0),
        k.box("eyepiece", -0.9, 11.4, 3.0, 0.9, 13.2, 4.2),
        k.box("mount", -0.6, 10.8, -4.6, 0.6, 11.2, -3.4), k.box("mount", -0.6, 10.8, 0.6, 0.6, 11.2, 1.8)])
    k.bone("glow_lens", "sensor", pivot=(0, 12.3, -8.25), cubes=[k.box("lens", -1.0, 11.3, -8.3, 1.0, 13.3, -8.2)])
    k.bone("barrel_0", "body", pivot=(0, P, -8.0), cubes=k.rod_z("snbarrel", 0, P, -27.6, -8.0, 1.8) + [
        k.box("heatshroud", -1.3, P - 1.3, -14.0, 1.3, P + 1.3, -8.0)])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -11.0), cubes=[
        k.box("gring", -1.4, P - 1.4, -10.4, 1.4, P + 1.4, -10.0), k.box("gring", -1.4, P - 1.4, -13.0, 1.4, P + 1.4, -12.6)])
    k.bone("muzzle_brake", "barrel_0", pivot=(0, P, -27.6), cubes=[
        k.box("brake", -1.1, P - 0.9, -28.6, 1.1, P + 0.9, -27.2), k.box("brakefin", -1.4, P - 0.3, -28.4, 1.4, P + 0.3, -27.4)])
    k.bone("bore", "barrel_0", pivot=(0, P, -28.6), cubes=[k.box("bore", -0.5, P - 0.5, -28.65, 0.5, P + 0.5, -28.55)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -28.8))
    k.bone("eject_0", "body", pivot=(4.3, P + 0.5, -1.0))
    # Mk2 (0.6.5): mk2_* bones show only on the Mk2 module; added last so the Mk1's UV layout stays. A long suppressor over
    # the muzzle with a lit slit on each side, a designator with its own eye beside the scope, armour on the stock, a hazard band.
    k.bone("mk2_suppressor", "barrel_0", pivot=(0, P, -28.8), cubes=[
        k.box("mk2can", -1.7, P - 1.3, -28.45, 1.7, P + 1.3, -19.5), k.box("mk2canv", -1.3, P - 1.7, -28.4, 1.3, P + 1.7, -19.6),
        k.box("mk2cap", -1.45, P - 1.45, -28.55, 1.45, P + 1.45, -28.0)])
    k.bone("glow_mk2_slits", "mk2_suppressor", pivot=(0, P, -24), cubes=[
        k.box("mk2slit", x0, P - 0.25, z0, x1, P + 0.25, z0 + 2.6) for x0, x1 in ((-1.8, -1.7), (1.7, 1.8)) for z0 in (-27.4, -23.6)])
    k.bone("mk2_designator", "sensor", pivot=(2.3, 12.3, -2.0), cubes=[k.box("mk2pod", 1.45, 11.5, -5.6, 3.2, 13.3, 0.4), k.box("mk2hood", 1.3, 11.3, -6.4, 3.4, 13.5, -5.6)])
    k.bone("glow_mk2_eye", "mk2_designator", pivot=(2.35, 12.4, -6.45), cubes=[k.box("mk2eye", 1.75, 11.8, -6.5, 2.95, 13.0, -6.4)])
    k.bone("mk2_armor", "body", pivot=(0, P, 9), cubes=[k.box("mk2stock", -2.9, 4.0, 8.4, 2.9, 9.0, 11.6)])
    k.bone("mk2_stripe", "body", pivot=(0, P, -5), cubes=[k.box("mk2band", -4.42, 4.6, -5.6, -4.3, 7.4, -3.8), k.box("mk2band", 4.3, 4.6, -5.6, 4.42, 7.4, -3.8)])
    k.write("sniper_turret", path, bounds=(4, 2.5), offset=(0, 0.5, 0))


TUBES = ((-2.15, P + 2.15), (2.15, P + 2.15), (2.15, P - 2.15), (-2.15, P - 2.15))  # muzzle_0..3, clockwise from top-left


def rocket_launcher(path):
    """Box pod with four tubes (2x2); loaded rocket noses peek out of the dark bores."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("pod", -4.6, 2.8, -8.0, 4.6, 11.2, 5.0), k.box("podtop", -4.0, 11.2, -7.0, 4.0, 11.8, 4.0),
        k.box("exhaust", -3.6, 3.6, 5.0, 3.6, 10.4, 6.4)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -4.95, 3.4, -7.0, -4.6, 10.6, 4.0), k.box("sideplate", 4.6, 3.4, -7.0, 4.95, 10.6, 4.0),
        k.box("faceplate", -4.8, 2.6, -8.8, 4.8, 11.4, -8.0)])
    tubes, bores = [], []
    for cx in (-2.15, 2.15):
        for cy in (P + 2.15, P - 2.15):
            tubes.append(k.box("tube", cx - 1.7, cy - 1.7, -10.2, cx + 1.7, cy + 1.7, -8.8))
            bores.append(k.box("tbore", cx - 1.2, cy - 1.2, -10.25, cx + 1.2, cy + 1.2, -10.2))
    k.bone("tubes", "body", pivot=(0, P, -9.0), cubes=tubes)
    k.bone("bores", "tubes", pivot=(0, P, -10.2), cubes=bores)
    # One loaded rocket per tube, in muzzle order; the client empties a tube when it fires and slides a new one in.
    for i, (cx, cy) in enumerate(TUBES):
        k.bone(f"rocket_{i}", "body", pivot=(cx, cy, -10.4), cubes=[
            k.box("rbody", cx - 0.8, cy - 0.8, -10.4, cx + 0.8, cy + 0.8, -9.4),
            k.box("rnose", cx - 0.55, cy - 0.55, -10.9, cx + 0.55, cy + 0.55, -10.4),
            k.box("rtip", cx - 0.25, cy - 0.25, -11.15, cx + 0.25, cy + 0.25, -10.9)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gband", -4.4, 11.0, -8.95, 4.4, 11.3, -8.85), k.box("gstrip", -5.0, 9.4, -6.0, -4.95, 9.8, 3.0),
        k.box("gstrip", 4.95, 9.4, -6.0, 5.0, 9.8, 3.0)])
    k.bone("vent_l", "body", pivot=(-4.95, 5.6, 3.3), cubes=[k.box("vent", -5.05, 4.2, 2.0, -4.95, 7.0, 4.6)])
    k.bone("vent_r", "body", pivot=(4.95, 5.6, 3.3), cubes=[k.box("vent", 4.95, 4.2, 2.0, 5.05, 7.0, 4.6)])
    k.bone("sensor", "body", pivot=(-2.7, 11.8, -4.0), cubes=[k.box("scope", -3.8, 11.8, -6.0, -1.6, 13.2, -2.0)])
    k.bone("glow_lens", "sensor", pivot=(-2.7, 12.5, -6.05), cubes=[k.box("lens", -3.4, 12.0, -6.1, -2.0, 13.0, -6.0)])
    for i, (cx, cy) in enumerate(TUBES):
        k.bone(f"muzzle_{i}", "body", pivot=(cx, cy, -10.8))
    # Mk2 (0.6.2): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. A blast
    # hood over the tube mouths and a cross brace between them, a reload magazine on top beside the scope (a taller
    # silhouette, clear of the scope's swing) and a hazard band round it.
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2hood", -4.4, 11.5, -10.5, 4.4, 12.1, -7.1), k.box("mk2brace", -0.35, 2.9, -10.0, 0.35, 11.1, -8.9),
        k.box("mk2bar", -3.9, P - 0.35, -9.9, 3.9, P + 0.35, -8.9)])
    k.bone("mk2_mag", "body", pivot=(0, P, 0), cubes=[k.box("mk2mag", -0.2, 11.9, -5.6, 3.7, 14.8, 3.4)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -0.3, 12.0, 0.6, 3.8, 14.9, 1.8)])
    k.write("rocket_launcher_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


# Missile Launcher tube layout: MUST match MissileLauncherWeapon (POD_X, COLUMN, ROW, MOUTH) and its tube numbering.
ML_P, ML_POD_X, ML_COLUMN, ML_ROW, ML_MOUTH = 12.0, 11.75, 2.9, 5.2, 12.4


def ml_tube(i):
    """Tube i -> (x, y) in px: pod i // 6 (0 = -X side), row (top first), column (inner first)."""
    pod, k = divmod(i, 6)
    row, col = divmod(k, 2)
    x = (-1 if pod == 0 else 1) * (ML_POD_X + (-ML_COLUMN if col == 0 else ML_COLUMN))
    return x, ML_P + (1 - row) * ML_ROW


def missile_launcher(path):
    """Big module for the Large Turret Base: a turntable and pedestal (yaw only), a centre housing on the axle and two
    pods of six tubes each, held at a fixed upward angle by the code. Every tube shows its missile nose while loaded."""
    k = Kit(128)
    P = ML_P
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=k.octagon("turn", 7.5, 0, 1.6) + [
        k.box("pedestal", -4.5, 1.6, -5, 4.5, P - 3, 5),
        k.box("holder", -6.4, P - 3, -2.2, -4.5, P + 2, 2.2), k.box("holder", 4.5, P - 3, -2.2, 6.4, P + 2, 2.2)])
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -6.6, 6.6, 2.2))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("housing", -4.5, P - 4.6, -7, 4.5, P + 4.6, 7), k.box("housingcap", -3.6, P + 4.6, -5, 3.6, P + 5.4, 5)])
    for side, name in ((-1, "pod_l"), (1, "pod_r")):
        x0, x1 = sorted((side * 5.5, side * 18))
        outer = side * 18
        cubes = [k.box("pod", x0, P - 8, -10, x1, P + 8, 9),
                 k.box("podlip", x0 - 0.3, P - 8.3, -10.4, x1 + 0.3, P + 8.3, -9.6)]
        for gx in (side * 8.5, side * 15):  # grooves along the top
            cubes.append(k.box("groove", gx - 0.5, P + 8, -8, gx + 0.5, P + 8.3, 7))
        e0, e1 = sorted((outer, outer + side * 0.4))
        cubes.append(k.box("emblem", e0, P - 5, -6, e1, P + 5, 6))
        k.bone(name, "body", pivot=(side * 11.75, P, 0), cubes=cubes)
        tubes = range(0, 6) if side < 0 else range(6, 12)
        bores = [k.box("bore", x - 2, y - 2, -10.45, x + 2, y + 2, -10.4) for x, y in map(ml_tube, tubes)]
        k.bone(name + "_bores", name, pivot=(side * 11.75, P, -10.4), cubes=bores)
        gl0, gl1 = sorted((outer, outer + side * 0.1))
        k.bone("glow_" + name, name, pivot=(side * 11.75, P + 6.5, 0), cubes=[k.box("podglow", gl0, P + 6.2, -9, gl1, P + 6.8, 8)])
    for i in range(12):
        x, y = ml_tube(i)
        k.bone(f"missile_{i}", "pod_l" if i < 6 else "pod_r", pivot=(x, y, -10.4), cubes=[
            k.box("mnose", x - 1.6, y - 1.6, -11, x + 1.6, y + 1.6, -10.4),
            k.box("mtip", x - 0.9, y - 0.9, -11.8, x + 0.9, y + 0.9, -11),
            k.box("mpoint", x - 0.4, y - 0.4, -12.2, x + 0.4, y + 0.4, -11.8)])
        k.bone(f"muzzle_{i}", "pod_l" if i < 6 else "pod_r", pivot=(x, y, -ML_MOUTH))
    k.bone("sensor", "body", pivot=(0, P + 6, -2), cubes=[k.box("scope", -1.6, P + 5.4, -4, 1.6, P + 7, 1)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 6.2, -4.05), cubes=[k.box("lens", -1, P + 5.7, -4.1, 1, P + 6.7, -4)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[k.box("gstrip", -4.6, P + 2.6, -6, -4.5, P + 3.1, 6),
                                                          k.box("gstrip", 4.5, P + 2.6, -6, 4.6, P + 3.1, 6)])
    k.write("missile_launcher_turret", path, bounds=(3, 3), offset=(0, 0.6, 0))


def missile(path):
    """Missile projectile: slimmer than the rocket, origin at its centre, nose north (-Z)."""
    k = Kit(32)
    k.bone("root")
    k.bone("body", "root", cubes=k.rod_z("mbody", 0, 0, -2.4, 2.4, 1.2, 0.9))
    k.bone("nose", "body", pivot=(0, 0, -2.4), cubes=[k.box("nose", -0.4, -0.4, -3.0, 0.4, 0.4, -2.4),
                                                       k.box("tip", -0.18, -0.18, -3.4, 0.18, 0.18, -3.0)])
    k.bone("fins", "body", pivot=(0, 0, 1.8), cubes=[k.box("finh", -1.3, -0.1, 1.3, 1.3, 0.1, 2.4),
                                                      k.box("finv", -0.1, -1.3, 1.35, 0.1, 1.3, 2.35)])
    k.bone("glow_nozzle", "body", pivot=(0, 0, 2.5), cubes=[k.box("nozzle", -0.45, -0.45, 2.4, 0.45, 0.45, 2.7)])
    k.write("turret_missile", path, bounds=(1, 1), offset=(0, 0, 0))


def rocket(path):
    """The projectile: origin at its centre, nose north (-Z)."""
    k = Kit(32)
    k.bone("root")
    k.bone("body", "root", cubes=k.rod_z("rbody", 0, 0, -2.6, 2.6, 1.6, 1.2))
    k.bone("nose", "body", pivot=(0, 0, -2.6), cubes=[k.box("nose", -0.55, -0.55, -3.4, 0.55, 0.55, -2.6),
                                                       k.box("tip", -0.25, -0.25, -3.8, 0.25, 0.25, -3.4)])
    k.bone("fins", "body", pivot=(0, 0, 2.0), cubes=[k.box("finh", -1.8, -0.12, 1.2, 1.8, 0.12, 2.6),
                                                      k.box("finv", -0.12, -1.8, 1.25, 0.12, 1.8, 2.55)])
    k.bone("glow_nozzle", "body", pivot=(0, 0, 2.7), cubes=[k.box("nozzle", -0.6, -0.6, 2.6, 0.6, 0.6, 2.9)])
    k.write("turret_rocket", path, bounds=(1, 1), offset=(0, 0, 0))



def flamethrower(path):
    """Flamethrower: a stubby receiver with two fuel tanks strapped along its back, a finned flame tube, a flared nozzle
    and an igniter rod under the mouth. muzzle_0 = the nozzle mouth, muzzle_1 = down the bore (the barrel's direction)."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -4.0, 3.4, -5.0, 4.0, 10.2, 5.4), k.box("rcvtop", -3.2, 10.2, -4.2, 3.2, 10.8, 4.6),
        k.box("manifold", -3.0, 4.2, 5.4, 3.0, 8.8, 7.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -4.6, 4.0, -4.0, -4.0, 9.6, 4.4), k.box("sideplate", 4.0, 4.0, -4.0, 4.6, 9.6, 4.4),
        k.box("strap", -4.2, 10.8, 0.6, 4.2, 14.8, 1.4), k.box("strap", -4.2, 10.8, 4.0, 4.2, 14.8, 4.8)])
    tanks = []
    for x in (-2.1, 2.1):
        tanks += k.rod_z("tank", x, 12.6, -2.6, 6.6, 3.6)
        tanks += [k.box("tankcap", x - 1.2, 11.4, 6.6, x + 1.2, 13.8, 7.4), k.box("valve", x - 0.5, 14.4, -2.2, x + 0.5, 15.2, -1.2)]
    k.bone("tanks", "body", pivot=(0, 12.6, 2.0), cubes=tanks)
    k.bone("feed", "body", pivot=(0, 10.5, -3.6), cubes=[k.box("pipe", -0.6, 10.8, -4.0, 0.6, 12.2, -2.6),
                                                        k.box("pipe2", -0.6, 10.2, -5.4, 0.6, 11.4, -4.0)])
    tube = k.rod_z("ftube", 0, P, -16.0, -5.0, 3.4)
    tube += [k.box("fin", -2.4, P - 2.4, z - 0.6, 2.4, P + 2.4, z) for z in (-7.0, -9.0, -11.0, -13.0)]
    k.bone("barrel_0", "body", pivot=(0, P, -5.0), cubes=tube)
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -14.6), cubes=[k.box("gring", -2.0, P - 2.0, -14.9, 2.0, P + 2.0, -14.3)])
    k.bone("nozzle", "barrel_0", pivot=(0, P, -16.0), cubes=[
        k.box("nzl", -1.9, P - 1.9, -18.6, 1.9, P + 1.9, -16.0), k.box("nzllip", -2.4, P - 2.4, -19.6, 2.4, P + 2.4, -18.6)])
    k.bone("bore", "nozzle", pivot=(0, P, -19.6), cubes=[k.box("bore", -1.7, P - 1.7, -19.65, 1.7, P + 1.7, -19.55)])
    k.bone("igniter", "barrel_0", pivot=(0, P - 2.9, -15.0), cubes=[k.box("ign", -0.4, P - 3.3, -19.4, 0.4, P - 2.5, -12.0)])
    k.bone("glow_igniter", "igniter", pivot=(0, P - 2.9, -19.7), cubes=[k.box("igntip", -0.55, P - 3.45, -20.0, 0.55, P - 2.35, -19.4)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.7, 7.6, -3.4, -4.6, 8.1, 3.8), k.box("gstrip", 4.6, 7.6, -3.4, 4.7, 8.1, 3.8)])
    k.bone("vent_l", "body", pivot=(-4.7, 5.4, 2.0), cubes=[k.box("vent", -4.75, 4.4, 0.6, -4.6, 6.6, 3.6)])
    k.bone("vent_r", "body", pivot=(4.7, 5.4, 2.0), cubes=[k.box("vent", 4.6, 4.4, 0.6, 4.75, 6.6, 3.6)])
    k.bone("sensor", "body", pivot=(-2.6, 10.8, -3.0), cubes=[k.box("scope", -3.6, 10.8, -4.6, -1.6, 12.2, -1.4)])
    k.bone("glow_lens", "sensor", pivot=(-2.6, 11.5, -4.7), cubes=[k.box("lens", -3.2, 11.0, -4.7, -2.0, 12.0, -4.6)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -20.0))
    k.bone("muzzle_1", "barrel_0", pivot=(0, P, -16.0))
    # Mk2 (0.6.0 batch 2): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout
    # stays, inside the yoke arms (|x| < 4.9), each face at least 0.1 px off the Mk1's. A heat shield over the finned
    # tube, cheek plates either side of the tube on the receiver's front, a third canister on top of the two tanks, and a
    # hazard band round it. Cheeks at z -5.5, not -5.6: pitched to 90 their front would lie on the yoke plate's
    # underside (y 1.4), as the Machine Gun's did.
    k.bone("mk2_heatshield", "barrel_0", pivot=(0, P, -10.0), cubes=[k.box("mk2shield", -2.2, P + 2.6, -15.4, 2.2, P + 3.1, -6.4)])
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2cheek", -3.9, 3.8, -5.5, -2.2, 9.8, -5.1), k.box("mk2cheek", 2.2, 3.8, -5.5, 3.9, 9.8, -5.1)])
    k.bone("mk2_tank", "body", pivot=(0, P, 0), cubes=[k.box("mk2can", -1.2, 14.9, -1.0, 1.2, 16.5, 5.0)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -1.3, 15.0, 2.0, 1.3, 16.6, 2.6)])
    k.write("flamethrower_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def laser_rifle(path):
    """Laser Rifle: a capacitor receiver with coil packs on its flanks, a long barrel with focusing rings (the client
    spins focus_rings up while it charges) and a crystal emitter between four prongs at the tip, where the light gathers
    (muzzle_0)."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -3.8, 3.6, -7.0, 3.8, 10.0, 6.0), k.box("rcvtop", -3.0, 10.0, -6.0, 3.0, 10.8, 4.6),
        k.box("stock", -2.4, 4.6, 6.0, 2.4, 9.0, 9.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("coilpack", -5.0, 4.4, -5.0, -3.8, 9.2, 3.0), k.box("coilpack", 3.8, 4.4, -5.0, 5.0, 9.2, 3.0),
        k.box("capacitor", -2.2, 10.8, -4.0, 2.2, 12.2, 2.4)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -5.05, 6.4, -4.4, -4.95, 7.2, 2.4), k.box("gstrip", 4.95, 6.4, -4.4, 5.05, 7.2, 2.4),
        k.box("capglow", -1.6, 12.2, -3.4, 1.6, 12.3, 1.8)])
    k.bone("vent_l", "body", pivot=(-3.85, 5.2, 4.5), cubes=[k.box("vent", -3.9, 4.0, 3.4, -3.75, 6.4, 5.6)])
    k.bone("vent_r", "body", pivot=(3.85, 5.2, 4.5), cubes=[k.box("vent", 3.75, 4.0, 3.4, 3.9, 6.4, 5.6)])
    k.bone("sensor", "body", pivot=(-2.9, 11.4, -4.0), cubes=[k.box("scope", -3.4, 10.8, -5.6, -2.4, 12.0, -2.6)])
    k.bone("glow_lens", "sensor", pivot=(-2.9, 11.4, -5.65), cubes=[k.box("lens", -3.3, 11.0, -5.65, -2.5, 11.8, -5.6)])
    k.bone("barrel_0", "body", pivot=(0, P, -7.0), cubes=k.rod_z("lbarrel", 0, P, -24.0, -7.0, 2.0) + [
        k.box("shroud", -1.6, P - 1.6, -12.0, 1.6, P + 1.6, -7.0)])
    rings, glow = [], []
    for z in (-14.0, -17.5, -21.0):
        rings += [k.box("ring", -2.2, P - 2.2, z - 0.7, 2.2, P + 2.2, z), k.box("ringfin", -2.6, P - 0.35, z - 0.6, 2.6, P + 0.35, z - 0.1)]
        glow.append(k.box("focusglow", -1.7, P - 1.7, z, 1.7, P + 1.7, z + 0.5))
    k.bone("focus_rings", "barrel_0", pivot=(0, P, -17.5), cubes=rings)
    k.bone("glow_focus", "focus_rings", pivot=(0, P, -17.5), cubes=glow)
    prongs = [k.box("prong", sx * 1.3 - 0.25, P + sy * 1.3 - 0.25, -27.2, sx * 1.3 + 0.25, P + sy * 1.3 + 0.25, -26.0)
              for sx in (-1, 1) for sy in (-1, 1)]
    k.bone("emitter", "barrel_0", pivot=(0, P, -24.0), cubes=[k.box("emhousing", -1.5, P - 1.5, -26.0, 1.5, P + 1.5, -24.0)] + prongs)
    k.bone("glow_emitter", "emitter", pivot=(0, P, -26.4), cubes=[k.box("crystal", -0.7, P - 0.7, -26.8, 0.7, P + 0.7, -26.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -27.6))
    # Mk2 (0.6.0 batch 2): mk2_* bones show only on the Mk2 module; added last, inside the yoke arms, faces 0.1 px off
    # the Mk1's. Heat-sink fins on the capacitor, an armoured sleeve between the shroud and the first focus ring, and a
    # hazard band round the stock.
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[
        k.box("mk2fin", -2.0, 12.4, z, 2.0, 13.6, z + 0.4) for z in (-3.2, -1.6, 0.0, 1.6)])
    k.bone("mk2_shroud", "barrel_0", pivot=(0, P, -13.0), cubes=[k.box("mk2sleeve", -1.5, P - 1.5, -13.8, 1.5, P + 1.5, -12.1)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -2.5, 4.5, 7.2, 2.5, 9.1, 7.8)])
    k.write("laser_rifle_turret", path, bounds=(4, 2.5), offset=(0, 0.5, 0))


# Tesla Coil: the terminal on top is the pivot the code fires from: pivot_height = TESLA_TERMINAL / 16 in tesla.json.
TESLA_TERMINAL = 31.0


def tesla(path):
    """Tesla Coil for the Large Turret Base: capacitor housing with four cans, a column wound with coil rings (glowing
    between them), a toroid crown, a terminal on top and four electrode posts. It never turns or tilts. muzzle_0 = the
    terminal, muzzle_1..4 = the crown rim (charging arcs leap off them)."""
    k = Kit(128)
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=k.octagon("turn", 11, 0, 1.6))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, TESLA_TERMINAL, 0))
    k.bone("body", "yaw_pivot", pivot=(0, 1.6, 0), cubes=k.chamfer("housing", 8, 2.5, 1.6, 9.0) + k.chamfer("lid", 6.6, 2, 9.0, 10.0))
    k.bone("body_frame", "body", pivot=(0, 1.6, 0), cubes=k.faces4("cap", 8, 2.6, 8.0, 4.0, 1.4))
    k.bone("glow_strips", "body", pivot=(0, 6.9, 0), cubes=k.faces4("gstrip", 9.4, 6.6, 7.2, 2.4, 0.1))
    k.bone("column", "body", pivot=(0, 10, 0), cubes=k.octagon("column", 2.4, 10, 24.2))
    rings, glow = [], []
    for i in range(6):
        y = 11 + 2.2 * i
        rings += k.octagon("coilring", 3.9, y, y + 1.1)
        glow += k.octagon("coilglow", 3.3, y + 1.1, y + 2.2)
    k.bone("coil", "column", pivot=(0, 10, 0), cubes=rings)
    k.bone("glow_coil", "column", pivot=(0, 10, 0), cubes=glow)
    k.bone("crown", "column", pivot=(0, 25.2, 0), cubes=k.octagon("hub", 4.2, 24.0, 26.4) + k.ring8("toroid", 4.2, 23.6, 26.8, 3.6)
           + k.ring8("toroidlip", 4.6, 26.8, 27.4, 2.8) + k.ring8("toroidbase", 4.6, 23.0, 23.6, 2.8))
    k.bone("glow_crown", "crown", pivot=(0, 25.2, 0), cubes=k.ring8("crownglow", 7.8, 24.9, 25.5, 0.12))
    k.bone("terminal", "crown", pivot=(0, 28.6, 0), cubes=k.octagon("term", 1.5, 27.4, 29.8) + [k.box("termcap", -1.0, 29.8, -1.0, 1.0, 30.6, 1.0)])
    k.bone("glow_terminal", "terminal", pivot=(0, 28.6, 0), cubes=k.octagon("termglow", 1.65, 28.3, 28.8))
    posts, tips = [], []
    for x in (-6.2, 6.2):
        for z in (-6.2, 6.2):
            posts += [k.box("post", x - 0.5, 9.0, z - 0.5, x + 0.5, 15.0, z + 0.5), k.box("ball", x - 0.9, 15.0, z - 0.9, x + 0.9, 16.6, z + 0.9)]
            tips.append(k.box("tip", x - 0.6, 16.6, z - 0.6, x + 0.6, 17.0, z + 0.6))
    k.bone("electrodes", "body", pivot=(0, 9.0, 0), cubes=posts)
    k.bone("glow_electrodes", "electrodes", pivot=(0, 16.8, 0), cubes=tips)
    k.bone("sensor", "body", pivot=(0, 10.8, -5.6), cubes=[k.box("scope", -1.4, 10.0, -6.6, 1.4, 11.6, -4.6)])
    k.bone("glow_lens", "sensor", pivot=(0, 10.8, -6.65), cubes=[k.box("lens", -0.9, 10.3, -6.65, 0.9, 11.3, -6.6)])
    k.bone("muzzle_0", "terminal", pivot=(0, TESLA_TERMINAL, 0))
    for i, (x, z) in enumerate(((0, -7.9), (7.9, 0), (0, 7.9), (-7.9, 0))):
        k.bone(f"muzzle_{i + 1}", "crown", pivot=(x, 25.2, z))
    # Mk2 (0.6.1): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. Two
    # armour plates on each face of the housing, either side of its cap, and a hazard band round its foot under the caps.
    plates = []
    for along in (-4.0, 4.0):
        plates += k.faces4("mk2plate", 8.0, 3.0, 7.6, 2.4, 0.6, along=along)
    k.bone("mk2_armor", "body", pivot=(0, 1.6, 0), cubes=plates)
    k.bone("mk2_stripe", "body", pivot=(0, 1.6, 0), cubes=k.faces4("mk2band", 8.0, 1.8, 2.5, 11.0, 0.3))
    k.write("tesla_turret", path, bounds=(3, 3), offset=(0, 1, 0))

# Railgun: pitch axle height and where the channel runs; railgun.json pivot_height = RG_P / 16, muzzle_length = -RG_TIP / 16.
RG_P, RG_BREECH, RG_TIP = 18.0, -22.0, -74.5
RG_COILS = (-30.0, -39.0, -48.0, -57.0, -66.0)  # coil clamps along the rails (RailgunEffects lights them in this order)


def railgun(path):
    """Railgun for the Large Turret Base (user reference: a heavy two-rail gun on a yoke, drum magazine on its side).
    A turntable and pedestal with two arms, a long receiver on the axle with the drum on its left, and a barrel of two
    rails (upper and lower) with a glowing channel between them, held by five coil clamps; ~4.6 blocks from the axle to
    the muzzle. muzzle_0 = the muzzle, muzzle_1 = the back of the channel, muzzle_2/3 = the upper/lower rail tips (the
    client lights the channel and runs arcs along the rails from these); eject_0 = the vents (steam after a shot)."""
    k = Kit(256)  # long rails: their faces do not fit a 128 sheet
    P = RG_P
    k.bone("root")
    yaw = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 6.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 9.4, side * 12.6))
        yaw += [k.box("arm", x0, 6.0, -5.0, x1, P + 3.5, 5.0), k.box("armcap", x0, P + 3.5, -3.4, x1, P + 5.0, 3.4)]
        r0, r1 = sorted((side * 12.6, side * 13.4))
        yaw.append(k.box("armrib", r0, 6.6, -2.0, r1, P - 1.5, 2.0))
    k.bone("yaw_pivot", "root", cubes=yaw)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -13.0, 13.0, 3.4))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -7.5, P - 6.0, -20.0, 7.5, P + 6.0, 9.0), k.box("rcvtop", -6.0, P + 6.0, -17.0, 6.0, P + 7.4, 6.0),
        k.box("rcvrear", -6.0, P - 4.0, 9.0, 6.0, P + 4.0, 11.5), k.box("chin", -5.0, P - 7.2, -18.0, 5.0, P - 6.0, 2.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -8.3, P - 5.0, -18.0, -7.5, P + 5.0, 7.0), k.box("sideplate", 7.5, P - 5.0, -18.0, 8.3, P + 5.0, 7.0),
        k.box("rearplate", -5.0, P - 3.0, 11.5, 5.0, P + 3.0, 12.1)])
    # Drum magazine on the weapon's left (geo +X, GeckoLib mirrors X): outboard of the arms and forward of them, so it
    # clears them over the whole pitch range; a bracket ties it to the receiver.
    # The fire clip turns the drum a quarter (square caps, so the turn loops without a jump); bracket and gauge stay put.
    k.bone("drum", "body", pivot=(17.4, P - 0.5, -13.5), cubes=k.rod_z("drum", 17.4, P - 0.5, -20.0, -7.0, 7.6) + [
        k.box("drumcap", 14.0, P - 3.9, -20.8, 20.8, P + 2.9, -19.8), k.box("drumcap", 14.0, P - 3.9, -7.2, 20.8, P + 2.9, -6.2)])
    k.bone("drum_mount", "body", pivot=(11.0, P, -13.5), cubes=[k.box("drumbracket", 8.3, P - 2.0, -17.0, 13.8, P + 1.0, -10.0)])
    k.bone("glow_drum", "body", pivot=(17.4, P - 0.5, -13.5), cubes=[k.box("drumglow", 21.25, P - 1.2, -18.0, 21.35, P + 0.2, -9.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -8.4, P + 2.6, -16.0, -8.3, P + 3.2, 5.0), k.box("gstrip", 8.3, P + 2.6, -16.0, 8.4, P + 3.2, 5.0)])
    k.bone("vent_l", "body", pivot=(-2.5, P + 7.4, 5.0), cubes=[k.box("vent", -4.6, P + 7.4, -2.0, -0.6, P + 8.0, 5.0)])
    k.bone("vent_r", "body", pivot=(2.5, P + 7.4, 5.0), cubes=[k.box("vent", 0.6, P + 7.4, -2.0, 4.6, P + 8.0, 5.0)])
    k.bone("sensor", "body", pivot=(-3.8, P + 8.6, -12.0), cubes=[k.box("scope", -5.6, P + 7.4, -16.0, -2.0, P + 9.8, -8.0)])
    k.bone("glow_lens", "sensor", pivot=(-3.8, P + 8.6, -16.05), cubes=[k.box("lens", -5.0, P + 7.8, -16.1, -2.6, P + 9.4, -16.0)])
    # The barrel slides back on each shot (fire clip): breech block, two rails with the channel between, spines.
    barrel = [k.box("breech", -6.2, P - 6.6, -24.0, 6.2, P + 6.6, -20.0),
              k.box("rail", -4.5, P + 1.5, RG_TIP + 1.0, 4.5, P + 5.5, -24.0), k.box("rail", -4.5, P - 5.5, RG_TIP + 1.0, 4.5, P - 1.5, -24.0),
              k.box("spine", -1.6, P + 5.5, -68.0, 1.6, P + 6.8, -24.0), k.box("spine", -1.6, P - 6.8, -68.0, 1.6, P - 5.5, -24.0),
              k.box("railtip", -5.0, P + 1.5, RG_TIP - 0.5, 5.0, P + 6.2, RG_TIP + 1.0),
              k.box("railtip", -5.0, P - 6.2, RG_TIP - 0.5, 5.0, P - 1.5, RG_TIP + 1.0)]
    k.bone("barrel_0", "body", pivot=(0, P, -20.0), cubes=barrel)
    k.bone("coils", "barrel_0", pivot=(0, P, -48.0), cubes=[k.box("coil", -5.8, P - 7.0, z, 5.8, P + 7.0, z + 2.6) for z in RG_COILS])
    for i, z in enumerate(RG_COILS):  # one bone per band: while charging, the client lights them breech to muzzle
        k.bone(f"glow_coil_{i}", "coils", pivot=(0, P, z + 1.3), cubes=[k.box("coilglow", -5.9, P - 7.1, z + 1.0, 5.9, P + 7.1, z + 1.6)])
    k.bone("glow_channel", "barrel_0", pivot=(0, P, -48.0), cubes=[k.box("channel", -2.6, P - 0.35, RG_TIP + 2.0, 2.6, P + 0.35, -24.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, RG_TIP))
    k.bone("muzzle_1", "barrel_0", pivot=(0, P, RG_BREECH))
    k.bone("muzzle_2", "barrel_0", pivot=(0, P + 3.5, RG_TIP))
    k.bone("muzzle_3", "barrel_0", pivot=(0, P - 3.5, RG_TIP))
    k.bone("eject_0", "body", pivot=(0, P + 8.2, 1.5))
    # Mk2 (0.6.7): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. Armour over the
    # receiver, a heavy brake round the rail tips, capacitor bottles on its right, a hazard band.
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[c for s in (-1, 1) for c in (
        k.box("mk2side", *sorted((s * 8.4, s * 9.2))[:1], P - 4.0, -16.0, sorted((s * 8.4, s * 9.2))[1], P + 2.0, 5.0),
        k.box("mk2roof" + ("r" if s > 0 else "l"), *sorted((s * 1.2, s * 6.6))[:1], P + 7.5, -15.0 if s > 0 else -7.0, sorted((s * 1.2, s * 6.6))[1], P + 8.9, -3.0))])
    k.bone("mk2_brake", "barrel_0", pivot=(0, P, RG_TIP), cubes=[k.box("mk2brake", -6.4, P + 6.3, RG_TIP - 1.5, 6.4, P + 8.1, RG_TIP + 7.0), k.box("mk2brake", -6.4, P - 8.1, RG_TIP - 1.5, 6.4, P - 6.3, RG_TIP + 7.0)]
           + [k.box("mk2cheek", *sorted((s * 5.2, s * 6.5))[:1], P + y0, RG_TIP - 1.4, sorted((s * 5.2, s * 6.5))[1], P + y1, RG_TIP + 6.0) for s in (-1, 1) for y0, y1 in ((1.8, 6.4), (-6.4, -1.8))])
    k.bone("mk2_bottles", "body", pivot=(-16, P, -13), cubes=[c for y in (-3.4, 2.2) for c in tube_z(k, "mk2bottle", 2.3, -16.1, P + y, -20.0, -7.4)] + [k.box("mk2rack", -15.0, P - 2.6, -16.0, -8.2, P + 1.4, -11.6)])
    k.bone("glow_mk2_bottles", "mk2_bottles", pivot=(-16, P, -13), cubes=[k.box("mk2glow", -18.55, P + y - 0.4, -18.4, -18.42, P + y + 0.4, -9.0) for y in (-3.4, 2.2)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -6.7, P + 7.45, 3.0, 6.7, P + 7.75, 5.4)])
    k.write("railgun_turret", path, bounds=(6, 4), offset=(0, 1, 0))


# Mortar: trunnion height and barrel tip; mortar.json pivot_height = MO_P / 16, muzzle_length = -MO_TIP / 16.
MO_P, MO_TIP = 13.0, -24.5


def mortar(path):
    """Mortar for the Large Turret Base (user reference: a squat riveted armoured housing on a turning ring, a short fat
    barrel standing steeply up). The barrel pivots on trunnions in two cheeks on top of the housing; the code keeps it
    between 45 and 85 degrees up, so its breech sinks into the housing. muzzle_0 = the barrel's mouth."""
    k = Kit(128)
    P = MO_P
    k.bone("root")
    yaw = (k.octagon("turn", 12, 0, 1.6) + k.chamfer("housing", 10.5, 3, 1.6, 9.5) + k.chamfer("hood", 8, 2.5, 9.5, 12.5)
           + k.faces4("plate", 10.5, 3.0, 8.5, 9.0, 0.8))
    for side in (-1, 1):
        x0, x1 = sorted((side * 4.6, side * 7.6))
        yaw.append(k.box("cheek", x0, 12.5, -4.0, x1, P + 3.0, 4.0))
    k.bone("yaw_pivot", "root", cubes=yaw)
    k.bone("glow_strips", "yaw_pivot", pivot=(0, 6.0, 0), cubes=k.faces4("gstrip", 11.3, 5.7, 6.3, 6.0, 0.1))
    k.bone("vent_l", "yaw_pivot", pivot=(-3.5, 12.5, 6.5), cubes=[k.box("vent", -6.0, 12.5, 4.5, -1.0, 13.1, 7.5)])
    k.bone("vent_r", "yaw_pivot", pivot=(3.5, 12.5, 6.5), cubes=[k.box("vent", 1.0, 12.5, 4.5, 6.0, 13.1, 7.5)])
    k.bone("sensor", "yaw_pivot", pivot=(-8.5, 11.0, -6.0), cubes=[k.box("scope", -9.6, 9.5, -8.0, -7.0, 12.5, -4.0)])
    k.bone("glow_lens", "sensor", pivot=(-8.3, 11.0, -8.05), cubes=[k.box("lens", -9.2, 10.2, -8.1, -7.4, 11.8, -8.0)])
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -8.2, 8.2, 3.6))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[k.box("breech", -3.8, P - 3.8, -2.0, 3.8, P + 3.8, 6.0),
                                                          k.box("breechcap", -2.8, P - 2.8, 6.0, 2.8, P + 2.8, 7.2)])
    # The barrel slides down into the breech on each shot (fire clip).
    k.bone("barrel_0", "body", pivot=(0, P, -2.0), cubes=k.rod_z("mbarrel", 0, P, MO_TIP + 1.5, -2.0, 8.0, 6.4) + [
        k.box("collar", -4.7, P - 4.7, -6.5, 4.7, P + 4.7, -3.0), k.box("lip", -4.5, P - 4.5, MO_TIP, 4.5, P + 4.5, MO_TIP + 1.5)])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -4.75), cubes=[k.box("collarglow", -4.8, P - 4.8, -5.1, 4.8, P + 4.8, -4.4)])
    k.bone("bore", "barrel_0", pivot=(0, P, MO_TIP), cubes=[k.box("bore", -2.8, P - 2.8, MO_TIP - 0.05, 2.8, P + 2.8, MO_TIP + 0.05)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, MO_TIP - 0.3))
    # Mk2 (0.6.6): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. What feeds
    # its volleys: a drum of shells on each side of the housing, their noses glowing, a heavier muzzle, and armour on the front.
    drums, noses = [], []
    for s in (-1, 1):
        x0, x1 = sorted((s * 10.6, s * 14.6))
        for i, rx in enumerate((0, 45, 90, -45)):
            side = 2 * 4.4 * TAN22
            drums.append(k.box("mk2drum", x0 + 0.02 * s * i, 7.4 - 4.4, -side / 2, x1 + 0.02 * s * i, 7.4 + 4.4, side / 2, rot=[rx, 0, 0], pivot=[0, 7.4, 0]))
        for a in range(6):
            t = math.radians(60 * a + 30)
            y, z = 7.4 + 2.7 * math.sin(t), 2.7 * math.cos(t)
            n0, n1 = sorted((s * 14.55, s * 15.2))
            noses.append(k.box("mk2nose", n0, y - 0.7, z - 0.7, n1, y + 0.7, z + 0.7))
    k.bone("mk2_drums", "yaw_pivot", pivot=(0, 7.4, 0), cubes=drums)
    k.bone("glow_mk2_noses", "mk2_drums", pivot=(0, 7.4, 0), cubes=noses)
    k.bone("mk2_muzzle", "barrel_0", pivot=(0, P, MO_TIP), cubes=[k.box("mk2lip", -5.2, P - 5.2, MO_TIP + 1.7, 5.2, P + 5.2, MO_TIP + 4.0), k.box("mk2band", -4.75, P - 4.75, -13.6, 4.75, P + 4.75, -11.4)])
    k.bone("glow_mk2_muzzle", "mk2_muzzle", pivot=(0, P, MO_TIP), cubes=[k.box("mk2ring", -5.3, P - 5.3, MO_TIP + 2.6, 5.3, P + 5.3, MO_TIP + 3.1)])
    k.bone("mk2_armor", "yaw_pivot", pivot=(0, 6, -11), cubes=[k.box("mk2plate", -7.0, 2.6, -12.4, 7.0, 9.0, -11.3), k.box("mk2plate2", -5.0, 9.0, -11.9, 5.0, 10.8, -10.4)])
    k.bone("mk2_stripe", "yaw_pivot", pivot=(0, 6, -12.4), cubes=[k.box("mk2hazard", -6.0, 3.4, -12.6, 6.0, 5.0, -12.4)])
    k.write("mortar_turret", path, bounds=(3, 3), offset=(0, 1, 0))


# Cataclysm Firestorm (0.6.6, Mk3 of the Hellfire Mortar). firestorm.json: pivot_height = FS_P / 16, muzzle_length = -FS_TIP / 16.
FS_P, FS_TIP = 27.0, -39.0


def firestorm(path):
    """Cataclysm Firestorm for the Fortress Turret Base (look approved by the user 2026-12-24 from build/design-refs/firestorm_blockout.png):
    a huge short howitzer: a barrel wrapped in three twisted fins like a whirlwind, open to a bell, on a round furnace for a
    breech with slots of fire all round, a smokestack behind each cheek (flap_l / flap_r: WeaponModel opens them as it heats
    up). The barrel stands between 45 and 86 degrees and slides back on each shot. muzzle_0 = the bell's mouth."""
    k = SizedKit(256)
    P, tip = FS_P, FS_TIP

    def around(tag, x0, y0, z0, x1, y1, z1, n, turn=0.0):  # the same box n times round the barrel's axis
        return [k.box(tag, x0, P + y0, z0 - 0.02 * i, x1, P + y1, z1 - 0.02 * i, rot=[0, 0, turn + 360 / n * i], pivot=[0, P, z0]) for i in range(n)]

    k.bone("root")
    yaw, frame, strips = k.octagon("turn", 20.0, 0, 2.2) + k.octagon("deck", 16.5, 2.2, 4.4), [], []
    for s in (-1, 1):
        def span(a, b): return sorted((s * a, s * b))
        (a0, a1), (u0, u1), (b0, b1), (r0, r1), (o0, o1), (c0, c1), (g0, g1) = span(11.6, 16.0), span(11.7, 15.9), span(12.0, 15.6), span(12.4, 15.2), span(16.0, 17.2), span(11.2, 16.6), span(17.2, 17.3)
        yaw += [k.box("cheek", a0, 4.3, -9.0, a1, 15.0, 9.0), k.box("cheekup", u0, 13.5, -6.5, u1, P + 1.0, 6.5)]
        frame += [k.box("brace", b0, 3.6, -15.5, b1, 7.4, 15.5), k.box("rib", r0, 5.0, -13.4, r1, 20.0, -10.4, rot=[-24, 0, 0], pivot=[0, 5, -12]),
                  k.box("rib", r0, 5.0, 10.4, r1, 20.0, 13.4, rot=[24, 0, 0], pivot=[0, 5, 12]), k.box("cap", c0, P - 5.0, -5.0, c1, P + 5.0, 5.0),
                  k.box("capin", o0, P - 3.2, -3.2, o1, P + 3.2, 3.2), k.box("panel", o0, 6.4, -6.4, o1, 14.0, 1.0)]
        strips += [k.box("strip", g0, 7.4, z0, g1, 8.4, z1) for z0, z1 in ((-5.6, -3.2), (-2.4, 0.2))] + [k.box("capglow", g0, P - 1.4, -1.4, g1, P + 1.4, 1.4)]
    k.bone("yaw_pivot", "root", cubes=yaw)
    k.bone("yaw_frame", "yaw_pivot", cubes=frame)
    k.bone("glow_strips", "yaw_pivot", cubes=strips)
    for s, n in ((-1, "l"), (1, "r")):
        cx, z = s * 14.6, 18.4
        p0, p1 = sorted((cx - s * 5.0, cx - s * 2.0))
        k.bone(f"stack_{n}", "yaw_pivot", pivot=(cx, 4, 17), cubes=k.octagon("stack", 3.4, 4.0, 30.0, cx=cx, cz=z) + [k.box("pipe", p0, 12.0, 16.6, p1, 15.0, 20.0)])
        k.bone(f"stackbands_{n}", f"stack_{n}", pivot=(cx, 4, 17), cubes=k.octagon("stackband", 4.1, 8.0, 10.0, cx=cx, cz=z) + k.octagon("stackband", 4.1, 20.0, 22.0, cx=cx, cz=z)
               + k.octagon("stacklip", 4.4, 29.0, 31.6, cx=cx, cz=z))
        k.bone(f"glow_stack_{n}", f"stack_{n}", pivot=(cx, 31, z), cubes=[k.box("fire", cx - 2.6, 31.6, z - 2.6, cx + 2.6, 31.75, z + 2.6)]
               + [k.box("slot", cx - 0.6, y, z - 3.55, cx + 0.6, y + 4.4, z - 3.42) for y in (11.4, 23.4)])
        k.bone(f"flap_{n}", f"stack_{n}", pivot=(cx + s * 4.2, 32.0, z), cubes=[k.box("flap", cx - 4.2, 31.9, z - 4.2, cx + 4.2, 32.9, z + 4.2)])
        k.bone("eject_0" if n == "l" else "eject_1", f"stack_{n}", pivot=(cx, 33.0, z))  # where its smoke rises
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -11.8, 11.8, 6.4))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=tube_z(k, "furnace", 9.6, 0, P, -6.0, 12.0) + tube_z(k, "hatch", 7.0, 0, P, 12.0, 14.6))
    bands = []
    for z0, z1 in ((-6.6, -3.8), (1.2, 3.2), (9.8, 12.6)): bands += tube_z(k, "fband", 10.5, 0, P, z0, z1)
    k.bone("bands", "body", pivot=(0, P, 0), cubes=bands + around("bolt", 7.4, -0.8, 12.6, 9.0, 0.8, 13.4, 8, 22.5))
    k.bone("wheel", "body", pivot=(0, P, 15), cubes=[k.box("spoke", -4.6, P - 0.6, 14.5, 4.6, P + 0.6, 15.6), k.box("spokev", -0.6, P - 4.6, 14.52, 0.6, P + 4.6, 15.62)])
    k.bone("glow_furnace", "body", pivot=(0, P, 0), cubes=[c for x in (-2.6, -0.6, 1.4) for c in around("grate", x, 9.62, 4.4, x + 1.2, 9.78, 8.8, 8)] + around("window", -2.4, 9.62, -2.8, 2.4, 9.78, 0.2, 8))
    k.bone("barrel_0", "body", pivot=(0, P, -6), cubes=tube_z(k, "barrel", 7.0, 0, P, -31.0, -5.0) + tube_z(k, "collar", 8.6, 0, P, -11.0, -6.7))
    bell = []
    for r, z0, z1 in ((7.9, -32.4, -30.0), (8.9, -34.6, -32.3), (9.9, -36.8, -34.5), (10.9, tip, -36.7)): bell += tube_z(k, "bell", r, 0, P, z0, z1)
    k.bone("bell", "barrel_0", pivot=(0, P, tip), cubes=bell)
    fins, edge = [], []
    for i in range(13):  # three helices, a step at a time
        z1 = -10.6 - i * 1.6
        fins += around("fin", -1.5, 6.4, z1 - 1.7, 1.5, 9.4, z1, 3, 12.5 * i)
        edge += around("finedge", -0.5, 9.4, z1 - 1.65, 0.5, 9.75, z1 - 0.05, 3, 12.5 * i)
    k.bone("fins", "barrel_0", pivot=(0, P, -20), cubes=fins)
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -20), cubes=edge)
    k.bone("bore", "barrel_0", pivot=(0, P, tip), cubes=tube_z(k, "bore", 8.4, 0, P, tip - 0.15, tip + 0.2))
    k.bone("glow_bore", "barrel_0", pivot=(0, P, tip), cubes=around("ember", -1.9, 8.5, tip - 0.2, 1.9, 9.1, tip - 0.02, 8))
    rams = []
    for s in (-1, 1): rams += tube_z(k, "ram", 1.7, s * 9.6, P - 7.4, -17.0, 4.0) + tube_z(k, "ramhead", 2.2, s * 9.6, P - 7.4, -19.0, -16.9)
    k.bone("rams", "body", pivot=(0, P, 0), cubes=rams)
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, tip - 0.3))
    k.write("firestorm_turret", path, bounds=(7, 6), offset=(0, 1.5, 0))


# Oblivion Rail-Cannon (0.6.7, Mk3 of the Railgun). oblivion.json: pivot_height = OB_P / 16, muzzle_length = -OB_TIP / 16.
OB_P, OB_TIP = 34.0, -96.0
OB_COILS = (-29.0, -40.0, -51.0, -62.0, -73.0, -84.0)


def ring_z(k, tag, P, r, d, z0, z1, width=None):
    """A hollow ring of eight flat plates round the barrel's axis at height P, r inside, d thick."""
    w = 2 * (r + d) * TAN22 if width is None else width
    return [k.box(tag, -w / 2, P + r, z0 - 0.06 * (i % 2), w / 2, P + r + d, z1 - 0.06 * (i % 2), rot=[0, 0, 45 * i], pivot=[0, P, z0]) for i in range(8)]


def oblivion(path):
    """Oblivion Rail-Cannon for the Fortress Turret Base (look approved by the user 2026-12-24 from build/design-refs/oblivion_blockout.png):
    two heavy barrels side by side with the channel between them, held by six hollow inductor rings that shrink towards the
    muzzle, four claws round the mouth (claw_0..3, up, down, left, right of the axis; WeaponModel opens them as it charges) and behind the receiver a
    drum of six capacitors (capacitor: WeaponModel spins it up). muzzle_0 = the mouth, muzzle_1 = the breech, eject_0 = the vents."""
    k = SizedKit(256)
    P, tip = OB_P, OB_TIP

    def around(tag, x0, y0, z0, x1, y1, z1, n, turn=0.0):
        return [k.box(tag, x0, P + y0, z0 - 0.02 * i, x1, P + y1, z1 - 0.02 * i, rot=[0, 0, turn + 360 / n * i], pivot=[0, P, z0]) for i in range(n)]

    k.bone("root")
    yaw, frame, strips = k.octagon("turn", 22.0, 0, 2.2) + k.octagon("deck", 19.0, 2.2, 4.6), [], []
    for s in (-1, 1):
        def span(a, b): return sorted((s * a, s * b))
        (a0, a1), (u0, u1), (b0, b1), (r0, r1), (o0, o1), (c0, c1), (g0, g1) = span(15.0, 19.4), span(15.1, 19.3), span(15.4, 19.0), span(15.8, 18.6), span(19.4, 20.8), span(14.6, 20.0), span(20.8, 20.9)
        yaw += [k.box("cheek", a0, 4.5, -10.0, a1, 18.0, 10.0), k.box("cheekup", u0, 16.5, -7.0, u1, P + 2.0, 7.0)]
        frame += [k.box("brace", b0, 3.8, -14.0, b1, 8.0, 14.0), k.box("rib", r0, 5.4, -13.6, r1, 25.0, -10.4, rot=[-18, 0, 0], pivot=[0, 5.4, -12]),
                  k.box("rib", r0, 5.4, 10.4, r1, 25.0, 13.6, rot=[18, 0, 0], pivot=[0, 5.4, 12]), k.box("cap", c0, P - 6.0, -6.0, c1, P + 6.0, 6.0),
                  k.box("capin", o0, P - 3.8, -3.8, o1, P + 3.8, 3.8), k.box("panel", o0, 7.0, -7.2, o1, 16.0, 7.2)]
        strips += [k.box("strip", g0, 8.6, z0, g1, 9.8, z1) for z0, z1 in ((-5.6, -2.4), (-1.6, 1.6), (2.4, 5.6))] + [k.box("capglow", g0, P - 1.7, -1.7, g1, P + 1.7, 1.7)]
    k.bone("yaw_pivot", "root", cubes=yaw)
    k.bone("yaw_frame", "yaw_pivot", cubes=frame)
    k.bone("glow_strips", "yaw_pivot", cubes=strips)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -15.2, 15.2, 7.0))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=tube_z(k, "rcv", 11.2, 0, P, -16.0, 7.0) + tube_z(k, "rcvback", 9.0, 0, P, 6.6, 9.0) + [k.box("rcvtop", -4.4, P + 10.9, -13.0, 4.4, P + 13.4, 5.0)])
    k.bone("bands", "body", pivot=(0, P, 0), cubes=tube_z(k, "band", 12.4, 0, P, -18.4, -14.4) + tube_z(k, "band", 12.2, 0, P, -3.0, -0.6))
    k.bone("vent_l", "body", pivot=(-2.1, P + 13.4, 4), cubes=[k.box("vent", -3.4, P + 13.3, -1.6, -0.8, P + 14.6, 4.2)])
    k.bone("vent_r", "body", pivot=(2.1, P + 13.4, 4), cubes=[k.box("vent", 0.8, P + 13.3, -1.6, 3.4, P + 14.6, 4.2)])
    k.bone("eject_0", "body", pivot=(0, P + 14.8, 1.5))
    k.bone("sensor", "body", pivot=(0, P + 15, -9), cubes=[k.box("scope", -2.2, P + 13.3, -13.6, 2.2, P + 17.0, -4.4), k.box("hood", -2.6, P + 16.6, -14.6, 2.6, P + 17.6, -8.0)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 15, -13.7), cubes=[k.box("lens", -1.4, P + 14.2, -13.75, 1.4, P + 16.4, -13.6)])
    k.bone("glow_body", "body", pivot=(0, P, 0), cubes=around("window", -2.6, 11.22, -12.6, 2.6, 11.36, -10.8, 8) + around("window", -2.6, 11.22, -7.4, 2.6, 11.36, -5.6, 8))
    cans = [(9.4 * math.sin(math.radians(60 * i)), P + 9.4 * math.cos(math.radians(60 * i))) for i in range(6)]
    k.bone("capacitor", "body", pivot=(0, P, 16.5), cubes=tube_z(k, "core", 5.0, 0, P, 8.8, 24.6) + tube_z(k, "plate", 13.4, 0, P, 9.6, 11.4) + tube_z(k, "plate", 13.4, 0, P, 22.2, 24.0) + tube_z(k, "knob", 4.0, 0, P, 24.3, 26.0))
    k.bone("cans", "capacitor", pivot=(0, P, 16.5), cubes=[c for x, y in cans for c in tube_z(k, "can", 3.4, x, y, 11.2, 22.4)])
    k.bone("glow_capacitor", "capacitor", pivot=(0, P, 16.5), cubes=around("canglow", -0.9, 12.78, 12.6, 0.9, 12.95, 21.0, 6) + around("cell", -1.6, 6.6, 24.06, 1.6, 11.6, 24.22, 6))
    barrels = []
    for s in (-1, 1): barrels += tube_z(k, "barrel", 3.5, s * 5.0, P, -86.0, -15.0) + tube_z(k, "collar", 4.3, s * 5.0, P, -90.0, -85.8) + tube_z(k, "collar", 4.2, s * 5.0, P, -30.0, -18.0)
    k.bone("barrel_0", "body", pivot=(0, P, -16), cubes=barrels)
    k.bone("spines", "barrel_0", pivot=(0, P, -16), cubes=[k.box("spine", -1.9, P + 2.9, -84.0, 1.9, P + 6.6, -15.5), k.box("spine", -1.9, P - 6.6, -84.0, 1.9, P - 2.9, -15.5)])
    k.bone("glow_channel", "barrel_0", pivot=(0, P, -50), cubes=[k.box("channel", -1.3, P - 1.1, -88.0, 1.3, P + 1.1, -18.0)]
           + [k.box("fuse", -0.5, P + s * 6.65 - 0.12, z, 0.5, P + s * 6.65 + 0.12, z + 5.0) for s in (-1, 1) for z in (-78.4, -67.4, -56.4, -45.4, -34.4)])
    rings, rims, spokes = [], [], []
    for i, z in enumerate(OB_COILS):
        r = 11.0 - 0.55 * i
        rings += ring_z(k, "ring", P, r, 2.4, z, z + 4.6)
        rims += ring_z(k, "rim", P, r + 2.3, 1.0, z + 0.9, z + 3.7)
        spokes += [k.box("spoke", s * 9.6 - 1.4, P - 1.1, z + 0.6, s * 9.6 + 1.4, P + 1.1, z + 4.0) for s in (-1, 1)] + [k.box("spokev", -1.1, P + s * 8.2 - 2.0, z + 0.6, 1.1, P + s * 8.2 + 2.0, z + 4.0) for s in (-1, 1)]
    k.bone("coils", "barrel_0", pivot=(0, P, -50), cubes=rings)
    k.bone("coil_rims", "coils", pivot=(0, P, -50), cubes=rims)
    k.bone("coil_spokes", "coils", pivot=(0, P, -50), cubes=spokes)
    for i, z in enumerate(OB_COILS):  # one bone per ring: while charging, the client lights them breech to muzzle
        r = 11.0 - 0.55 * i
        k.bone(f"glow_coil_{i}", "coils", pivot=(0, P, z + 2.3), cubes=ring_z(k, "coilglow", P, r + 3.22, 0.24, z + 1.8, z + 2.8, width=2 * r * TAN22 * 0.8))
    for i, rz in enumerate((0, 180, 90, -90)):
        px, py = round(-math.sin(math.radians(rz))), round(math.cos(math.radians(rz)))
        k.bone(f"claw_{i}", "barrel_0", pivot=(8.6 * px, P + 8.6 * py, -86.0), cubes=[k.box("claw", -2.6, P + 7.2, -98.0, 2.6, P + 10.4, -84.5, rot=[0, 0, rz], pivot=[0, P, 0]),
               k.box("clawtip", -1.7, P + 5.8, -105.0, 1.7, P + 9.4, -97.0, rot=[0, 0, rz], pivot=[0, P, 0])])
        k.bone(f"glow_claw_{i}", f"claw_{i}", pivot=(8.6 * px, P + 8.6 * py, -86.0), cubes=[k.box("clawglow", -0.6, P + 7.0, -96.6, 0.6, P + 7.24, -86.0, rot=[0, 0, rz], pivot=[0, P, 0])])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, tip))
    k.bone("muzzle_1", "barrel_0", pivot=(0, P, -18.0))
    k.bone("muzzle_2", "barrel_0", pivot=(0, P + 9.0, -104.0))
    k.bone("muzzle_3", "barrel_0", pivot=(0, P - 9.0, -104.0))
    k.write("oblivion_turret", path, bounds=(15, 9), offset=(0, 2, 0))


# Harbinger Swarm Array (0.6.7, Mk3 of the Hydra): MUST match HarbingerWeapon (PITCH, TOWER_TOP, POD_TOP, LEAN, POD_ROWS) and its cell numbering.
HB_C, HB_TOP, HB_LOW, HB_LEAN, HB_ROWS = 4.7, 35.0, 20.0, 11, (-13.5, -18.2)


def harbinger(path):
    """Harbinger Swarm Array for the Fortress Turret Base (look approved by the user 2026-12-24 from build/design-refs/harbinger_blockout.png):
    a stepped block of 48 upright cells: sixteen in the tower, eight in each of four lower pods leaning outward, every row under
    its own lid (lid_t0..3, lid_<pod>_<row>: WeaponModel opens them), a strut and mast on every corner, a radar on one.
    missiles_* = what stands in the cells (WeaponModel hides them once launched). muzzle_0 = the tower's top, muzzle_1..4 = the pods'."""
    k = SizedKit(256)
    top, low, c = HB_TOP, HB_LOW, HB_C
    xs = [c * (i - 1.5) for i in range(4)]
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=k.octagon("turn", 22.0, 0, 2.2) + k.octagon("deck", 19.5, 2.2, 4.6))

    def cells(name, parent, pivot, zs, y):
        k.bone(f"wells_{name}", parent, pivot=pivot, cubes=[k.box("well", x - 1.95, y - 0.1, z - 1.95, x + 1.95, y + 0.08, z + 1.95) for x in xs for z in zs])
        k.bone(f"missiles_{name}", parent, pivot=pivot, cubes=[k.box("missile", x - 1.25, y + 0.05, z - 1.25, x + 1.25, y + 0.7, z + 1.25) for x in xs for z in zs])
        k.bone(f"tips_{name}", f"missiles_{name}", pivot=pivot, cubes=[k.box("tip", x - 0.75, y + 0.65, z - 0.75, x + 0.75, y + 1.4, z + 0.75) for x in xs for z in zs])

    k.bone("tower", "yaw_pivot", pivot=(0, 5, 0), cubes=[k.box("tower", -9.2, 4.5, -9.2, 9.2, top - 1.6, 9.2)])
    k.bone("tower_bands", "tower", pivot=(0, 5, 0), cubes=[k.box("lip", -9.9, top - 2.4, -9.9, 9.9, top, 9.9), k.box("band", -9.7, 24.0, -9.7, 9.7, 25.6, 9.7)]
           + [k.box("rail", *sorted((s * 9.6, s * 9.9))[:1], top - 0.1, -9.85, sorted((s * 9.6, s * 9.9))[1], top + 1.55, 9.85) for s in (-1, 1)])
    k.bone("glow_tower", "tower", pivot=(0, 28, 0), cubes=k.faces4("strip", 9.2, 27.2, 28.2, 12.0, 0.12) + k.faces4("dash", 9.2, 29.6, 30.6, 5.0, 0.12))
    cells("t", "tower", (0, top, 0), xs, top)
    for r, z in enumerate(xs):
        hinge = z - c / 2 if r < 2 else z + c / 2
        k.bone(f"lid_t{r}", "tower", pivot=(0, top + 1.6, hinge), cubes=[k.box("lid", -9.6, top + 1.6, z - c / 2 + 0.1, 9.6, top + 2.5, z + c / 2 - 0.1), k.box("lidrib", -9.4, top + 2.45, z - 0.5, 9.4, top + 2.9, z + 0.5)])
    k.bone("muzzle_0", "tower", pivot=(0, top + 1, 0))
    for i in range(4):
        k.bone(f"side_{i}", "yaw_pivot", pivot=(0, 0, 0), rotation=[0, 90 * i, 0])
        k.bone(f"pod_{i}", f"side_{i}", pivot=(0, 5, -10.4), rotation=[HB_LEAN, 0, 0], cubes=[k.box("pod", -9.8, 5.0, -21.2, 9.8, low - 1.4, -10.4)])
        k.bone(f"pod_bands_{i}", f"pod_{i}", pivot=(0, 5, -10.4), cubes=[k.box("podlip", -10.3, low - 2.2, -21.8, 10.3, low, -10.2), k.box("podplate", -7.4, 7.0, -22.0, 7.4, 13.6, -21.1), k.box("podband", -10.1, 5.4, -21.6, 10.1, 6.6, -10.6)])
        k.bone(f"glow_pod_{i}", f"pod_{i}", pivot=(0, 15, -21.3), cubes=[k.box("podstrip", -6.2, 15.0, -21.34, 6.2, 16.0, -21.1)] + [k.box("dot", x - 1.1, 9.6, -22.14, x + 1.1, 11.0, -21.9) for x in (-4.4, 0, 4.4)])
        cells(str(i), f"pod_{i}", (0, low, -16), HB_ROWS, low)
        for r, z in enumerate(HB_ROWS):
            k.bone(f"lid_{i}_{r}", f"pod_{i}", pivot=(0, low + 1.6, z - c / 2), cubes=[k.box("podlid", -10.0, low + 1.6, z - c / 2 + 0.1, 10.0, low + 2.5, z + c / 2 - 0.1), k.box("podrib", -9.8, low + 2.45, z - 0.5, 9.8, low + 2.9, z + 0.5)])
        k.bone(f"muzzle_{i + 1}", f"pod_{i}", pivot=(0, low + 1, -15.85))
        k.bone(f"corner_{i}", f"side_{i}", pivot=(0, 5, 0), rotation=[0, 45, 0], cubes=[k.box("strut", -2.6, 4.5, -20.0, 2.6, 16.0, -12.8), k.box("strutup", -1.8, 14.0, -16.4, 1.8, 28.0, -13.0)])
        k.bone(f"mast_{i}", f"corner_{i}", pivot=(0, 28, -14.7), cubes=[k.box("mast", -1.1, 27.9, -15.8, 1.1, 33.0, -13.6)])
        k.bone(f"glow_corner_{i}", f"corner_{i}", pivot=(0, 10, -20), cubes=[k.box("strutglow", -0.7, 6.4, -20.12, 0.7, 14.6, -19.9)])
        k.bone(f"glow_warn_{i}", f"corner_{i}", pivot=(0, 21, -16.4), cubes=[k.box("warn", -0.6, 17.0, -16.52, 0.6, 26.0, -16.3)])
    k.bone("radar", "corner_0", pivot=(0, 33, -14.7), cubes=[k.box("post", -1.0, 32.9, -15.7, 1.0, 36.7, -13.7), k.box("dish", -5.2, 36.6, -15.3, 5.2, 41.0, -14.1), k.box("dishrim", -5.6, 38.2, -15.6, 5.6, 39.2, -13.8)])
    k.bone("glow_radar", "radar", pivot=(0, 37, -15.4), cubes=[k.box("radarglow", -4.2, 37.2, -15.42, 4.2, 37.8, -15.25)])
    k.write("harbinger_turret", path, bounds=(6, 6), offset=(0, 1.5, 0))


def firestorm_shell(path):
    """The Firestorm's shell: a fat round wound with three glowing fins, origin at its centre, nose north (-Z)."""
    k = SizedKit(64)
    k.bone("root")
    k.bone("body", "root", cubes=tube_z(k, "case", 4.2, 0, 0, -4.0, 6.0) + tube_z(k, "tail", 3.2, 0, 0, 6.0, 8.0))
    k.bone("nose", "root", cubes=tube_z(k, "cone", 3.4, 0, 0, -6.4, -4.0) + tube_z(k, "tip", 2.2, 0, 0, -8.2, -6.4))
    twist, hot = [], []
    for i in range(6):
        z = -3.6 + i * 1.6
        for a in range(3):
            r = 120 * a + 16 * i
            twist.append(k.box("twist", -0.9, 3.9, z, 0.9, 5.4, z + 1.7, rot=[0, 0, r], pivot=[0, 0, z]))
            hot.append(k.box("hot", -0.4, 5.4, z + 0.05, 0.4, 5.65, z + 1.65, rot=[0, 0, r], pivot=[0, 0, z]))
    k.bone("fins", "root", cubes=twist)
    k.bone("glow_nozzle", "root", cubes=hot + tube_z(k, "fuse", 2.0, 0, 0, 7.9, 8.2))
    k.write("turret_firestorm_shell", path, bounds=(2, 2), offset=(0, 0, 0))


def mortar_shell(path):
    """Mortar shell: a fat teardrop with tail fins, origin at its centre, nose north (-Z); the tail fuse glows."""
    k = Kit(32)
    k.bone("root")
    k.bone("body", "root", cubes=k.rod_z("sbody", 0, 0, -1.6, 1.6, 2.4, 1.8))
    k.bone("nose", "body", pivot=(0, 0, -1.6), cubes=[k.box("nose", -0.8, -0.8, -2.6, 0.8, 0.8, -1.6),
                                                       k.box("tip", -0.35, -0.35, -3.1, 0.35, 0.35, -2.6)])
    k.bone("fins", "body", pivot=(0, 0, 2.4), cubes=[k.box("tail", -0.6, -0.6, 1.6, 0.6, 0.6, 3.2),
                                                      k.box("finh", -1.4, -0.1, 2.4, 1.4, 0.1, 3.4),
                                                      k.box("finv", -0.1, -1.4, 2.45, 0.1, 1.4, 3.35)])
    k.bone("glow_nozzle", "body", pivot=(0, 0, 3.3), cubes=[k.box("fuse", -0.4, -0.4, 3.2, 0.4, 0.4, 3.5)])
    k.write("turret_mortar_shell", path, bounds=(1, 1), offset=(0, 0, 0))



# Javelin Missile (Fortress Turret Base): muzzle_0 = the silo mouth, JavelinWeapon.MOUTH = JV_MOUTH / 16; the loaded
# missile's tail sits at JV_SEAT, where the flying one starts (JavelinWeapon.SEAT = JV_SEAT / 16).
JV_MOUTH, JV_SEAT, JV_TOP, JV_WELL = 30.0, 4.0, 28.0, 5.0
JV_MAST = (-17.0, 10.0)  # radar mast axis (x, z) on the weapon's right rear: the yaw_pivot turns about it


def javelin_turret(path):
    """Javelin Missile for the Fortress Turret Base (PLAN "Turret 3x3"): an armoured vertical launch silo that stands
    still on a deck plate, tapering in steps, with two blast doors over its well (they open while it aims) and the loaded
    missile's nose in the well under them; beside it a radar mast that turns to face the target (yaw_pivot about the
    mast), its dish sweeping while idle, lens glowing. muzzle_0 = the silo mouth; vents = the uptake hatches."""
    k = Kit(256)  # a 2.5-block deck plate: its faces do not fit a 128 sheet
    mx, mz = JV_MAST
    k.bone("root")
    k.bone("deck", "root", cubes=k.octagon("deckplate", 20, 0, 1.6) + k.octagon("skirt", 18.5, -3, 0))
    silo = k.chamfer("plinth", 14, 3, 1.6, 4) + k.chamfer("lower", 13, 3, 4, 15) + k.chamfer("upper", 12, 2.6, 15, 21)
    w = JV_WELL
    silo += [k.box("rimn", -10.5, 21, -10.5, 10.5, JV_TOP, -w), k.box("rimn", -10.5, 21, w, 10.5, JV_TOP, 10.5),
             k.box("rimw", -10.5, 21, -w, -w, JV_TOP, w), k.box("rimw", w, 21, -w, 10.5, JV_TOP, w)]
    # Sloped glacis plates on the lower body's four sides, leaning in toward the top (a thick armoured trapezoid).
    silo += [k.box("glacis", -11, 3.5, -15.2, 11, 15, -14.0, rot=[-16, 0, 0], pivot=[0, 3.5, -14.6]),
             k.box("glacis", -11, 3.5, 14.0, 11, 15, 15.2, rot=[16, 0, 0], pivot=[0, 3.5, 14.6]),
             k.box("glacisx", -15.2, 3.5, -11, -14.0, 15, 11, rot=[0, 0, 16], pivot=[-14.6, 3.5, 0]),
             k.box("glacisx", 14.0, 3.5, -11, 15.2, 15, 11, rot=[0, 0, -16], pivot=[14.6, 3.5, 0])]
    k.bone("silo", "root", cubes=silo)
    k.bone("well", "silo", pivot=(0, 21, 0), cubes=[k.box("well", -w, 20.95, -w, w, 21.05, w)])
    k.bone("glow_strips", "silo", pivot=(0, 17, 0), cubes=k.faces4("gstrip", 12, 17.2, 17.8, 12, 0.1))
    # Blast doors: each covers half the well and laps onto the rim, hinged at its outer edge (aim swings them up).
    for side, name in ((1, "door_l"), (-1, "door_r")):
        x0, x1 = sorted((0, side * (w + 1.2)))
        r0, r1 = sorted((side * 1.2, side * (w - 0.6)))
        k.bone(name, "silo", pivot=(side * (w + 1.2), JV_TOP, 0), cubes=[
            k.box("door", x0, JV_TOP, -w - 1.2, x1, JV_TOP + 1.4, w + 1.2),
            k.box("doorrib", r0, JV_TOP + 1.4, -1.0, r1, JV_TOP + 1.9, 1.0)])
    # Uptake hatches over the rim's front corners: they pop open as the missile leaves (exhaust gas).
    for side, name in ((1, "vent_l"), (-1, "vent_r")):
        x0, x1 = sorted((side * 7.0, side * 10.0))
        k.bone(name, "silo", pivot=(side * 8.5, JV_TOP, -7.0), cubes=[k.box("vent", x0, JV_TOP, -10.0, x1, JV_TOP + 0.6, -7.0)])
    # The loaded missile: only its top shows, in the well; the fire clip sends it up, the next one rises from below.
    k.bone("round", "silo", pivot=(0, JV_SEAT, 0), cubes=[
        k.box("rbody", -1.7, 14.0, -1.7, 1.7, 23.5, 1.7), k.box("rnose", -1.3, 23.5, -1.3, 1.3, 26.0, 1.3),
        k.box("rtip", -0.7, 26.0, -0.7, 0.7, 27.2, 0.7),
        k.box("rcanard", -2.8, 18.5, -0.15, 2.8, 20.0, 0.15), k.box("rcanardx", -0.15, 18.5, -2.8, 0.15, 20.0, 2.8)])
    k.bone("muzzle_0", "root", pivot=(0, JV_MOUTH, 0))
    # Radar mast: turns with the aim about its own axis.
    k.bone("yaw_pivot", "root", pivot=(mx, 0, mz), cubes=k.octagon("collar", 3.4, 1.6, 3.4, cx=mx, cz=mz) + [
        k.box("mast", mx - 1.4, 3.4, mz - 1.4, mx + 1.4, 29.0, mz + 1.4),
        k.box("mastrib", mx - 0.5, 5.0, mz - 2.0, mx + 0.5, 27.0, mz + 2.0),
        k.box("head", mx - 2.4, 29.0, mz - 2.4, mx + 2.4, 32.0, mz + 2.4)])
    k.bone("pitch_pivot", "yaw_pivot", pivot=(mx, 34, mz))
    # The dish faces forward (-Z), tilted back 20 degrees to the sky; it sweeps round the mast while idle.
    tilt = dict(rot=[20, 0, 0], pivot=[mx, 34, mz])
    k.bone("sensor", "yaw_pivot", pivot=(mx, 34, mz), cubes=[
        k.box("dish", mx - 5.5, 29.5, mz - 1.2, mx + 5.5, 38.5, mz - 0.2, **tilt),
        k.box("dishrim", mx - 6.0, 29.0, mz - 2.0, mx + 6.0, 29.6, mz - 0.2, **tilt),
        k.box("dishrim", mx - 6.0, 38.4, mz - 2.0, mx + 6.0, 39.0, mz - 0.2, **tilt),
        k.box("dishside", mx - 6.0, 29.6, mz - 2.0, mx - 5.4, 38.4, mz - 0.2, **tilt),
        k.box("dishside", mx + 5.4, 29.6, mz - 2.0, mx + 6.0, 38.4, mz - 0.2, **tilt),
        k.box("feed", mx - 0.4, 33.6, mz - 5.0, mx + 0.4, 34.4, mz - 1.2, **tilt),
        k.box("dishback", mx - 1.6, 32.4, mz - 0.2, mx + 1.6, 35.6, mz + 1.6)])
    k.bone("glow_lens", "sensor", pivot=(mx, 34, mz - 5.2), cubes=[k.box("lens", mx - 0.9, 33.1, mz - 5.6, mx + 0.9, 34.9, mz - 4.8, **tilt)])
    k.write("javelin_turret", path, bounds=(5, 4), offset=(0, 1, 0))


def javelin_missile(path):
    """Javelin missile in flight: origin at its centre, nose north (-Z), ~1.4 blocks long; four tail fins, small
    canards, a glowing sensor nose."""
    k = Kit(64)
    k.bone("root")
    k.bone("body", "root", cubes=k.rod_z("jbody", 0, 0, -7.5, 9.0, 3.4, 2.6) + [
        k.box("band", -1.9, -1.9, -2.6, 1.9, 1.9, -1.6), k.box("band", -1.9, -1.9, 5.0, 1.9, 1.9, 6.0)])
    k.bone("nose", "body", pivot=(0, 0, -7.5), cubes=[k.box("nose", -1.3, -1.3, -10.0, 1.3, 1.3, -7.5),
                                                       k.box("cone", -0.8, -0.8, -11.2, 0.8, 0.8, -10.0)])
    k.bone("glow_nose", "nose", pivot=(0, 0, -11.2), cubes=[k.box("tip", -0.45, -0.45, -11.9, 0.45, 0.45, -11.2)])
    k.bone("fins", "body", pivot=(0, 0, 8.0), cubes=[k.box("finh", -3.6, -0.15, 6.0, 3.6, 0.15, 9.6),
                                                      k.box("finv", -0.15, -3.6, 6.05, 0.15, 3.6, 9.55),
                                                      k.box("canard", -2.6, -0.12, -5.6, 2.6, 0.12, -4.0),
                                                      k.box("canardv", -0.12, -2.6, -5.55, 0.12, 2.6, -4.05)])
    k.bone("nozzle", "body", pivot=(0, 0, 9.3), cubes=[k.box("nozzle", -1.1, -1.1, 9.0, 1.1, 1.1, 10.2)])
    k.write("turret_javelin", path, bounds=(2, 2), offset=(0, 0, 0))


# Brood Cannon (Fortress Turret Base): brood_cannon.json pivot_height = BC_P / 16, muzzle_length = -BC_TIP / 16.
BC_P, BC_TIP = 18.0, -17.5


def brood_cannon_turret(path):
    """Brood Cannon for the Fortress Turret Base (PLAN "Turret 3x3"): a short fat wide-bore cannon on trunnions over a
    round armoured brood chamber; lit windows in the chamber show folded spiders waiting; a loader arm at the back swings
    a capsule into the breech after each shot. The barrel pitches 45-85 degrees up like the Mortar's. muzzle_0 = the bore."""
    k = Kit(256)  # a 2-block deck plate: its faces do not fit a 128 sheet
    P = BC_P
    k.bone("root")
    yaw = k.octagon("turn", 16, 0, 1.6) + k.octagon("chamber", 11, 1.6, 13.2) + k.octagon("chambercap", 9.5, 13.2, 14.6)
    yaw += k.ring8("band", 11, 3.0, 4.2, 0.6) + k.ring8("band", 11, 10.6, 11.8, 0.6)
    for side in (-1, 1):  # trunnion cheeks on the chamber's top
        x0, x1 = sorted((side * 6.0, side * 9.0))
        yaw.append(k.box("cheek", x0, 14.6, -4.0, x1, P + 3.0, 4.0))
    k.bone("yaw_pivot", "root", cubes=yaw)
    # Windows on the four diagonals: a lit back plate in a recess, a folded spider in front of it.
    windows, spiders = [], []
    for a in (45, 135, 225, 315):
        windows.append(k.box("window", -2.6, 5.2, -11.15, 2.6, 9.8, -11.05, rot=[0, a, 0], pivot=[0, 5.2, 0]))
        spiders += [k.box("fold", -1.6, 6.0, -11.3, 1.6, 8.0, -11.15, rot=[0, a, 0], pivot=[0, 6.0, 0]),
                    k.box("foldleg", -2.2, 6.6, -11.35, 2.2, 7.2, -11.2, rot=[0, a, 0], pivot=[0, 6.6, 0])]
    k.bone("glow_windows", "yaw_pivot", pivot=(0, 7.5, 0), cubes=windows)
    k.bone("brood", "yaw_pivot", pivot=(0, 7.0, 0), cubes=spiders)
    k.bone("glow_strips", "yaw_pivot", pivot=(0, 12.4, 0), cubes=k.ring8("gstrip", 11.6, 12.2, 12.6, 0.1, width=6))
    k.bone("vent_l", "yaw_pivot", pivot=(-4.0, 14.6, 6.0), cubes=[k.box("vent", -6.5, 14.6, 4.0, -1.5, 15.2, 8.0)])
    k.bone("vent_r", "yaw_pivot", pivot=(4.0, 14.6, 6.0), cubes=[k.box("vent", 1.5, 14.6, 4.0, 6.5, 15.2, 8.0)])
    k.bone("sensor", "yaw_pivot", pivot=(9.8, 17.0, -2.0), cubes=[k.box("scope", 9.0, 15.2, -4.5, 11.4, 18.4, 1.0)])
    k.bone("glow_lens", "sensor", pivot=(10.2, 16.8, -4.55), cubes=[k.box("lens", 9.4, 15.8, -4.6, 11.0, 17.8, -4.5)])
    # Loader arm at the back: it swings a capsule up into the breech (fire clip).
    k.bone("loader", "yaw_pivot", pivot=(0, 14.6, 9.0), cubes=[
        k.box("loaderbase", -2.0, 13.8, 8.0, 2.0, 15.6, 10.6), k.box("loaderarm", -0.9, 15.6, 8.6, 0.9, 22.0, 10.0),
        k.box("loaderclaw", -2.2, 21.4, 7.4, 2.2, 22.6, 10.0)])
    k.bone("loader_capsule", "loader", pivot=(0, 23.5, 8.7), cubes=[
        k.box("lcap", -1.8, 22.6, 7.0, 1.8, 26.4, 10.4), k.box("lcaptip", -1.1, 26.4, 7.7, 1.1, 27.2, 9.7)])
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -9.4, 9.4, 3.6))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[k.box("breech", -5.2, P - 5.2, -2.0, 5.2, P + 5.2, 6.0),
                                                          k.box("breechcap", -4.0, P - 4.0, 6.0, 4.0, P + 4.0, 7.4)])
    # Short fat barrel with a wide bore; it slides back into the breech on each shot (fire clip).
    k.bone("barrel_0", "body", pivot=(0, P, -2.0), cubes=k.rod_z("bbarrel", 0, P, BC_TIP + 1.5, -2.0, 10.0, 8.0) + [
        k.box("collar", -5.8, P - 5.8, -6.0, 5.8, P + 5.8, -3.6), k.box("lip", -5.6, P - 5.6, BC_TIP, 5.6, P + 5.6, BC_TIP + 1.5)])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -4.8), cubes=[k.box("collarglow", -5.9, P - 5.9, -5.1, 5.9, P + 5.9, -4.5)])
    k.bone("bore", "barrel_0", pivot=(0, P, BC_TIP), cubes=[k.box("bore", -3.8, P - 3.8, BC_TIP - 0.05, 3.8, P + 3.8, BC_TIP + 0.05)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, BC_TIP - 0.3))
    k.write("brood_cannon_turret", path, bounds=(4, 4), offset=(0, 1, 0))


def brood_capsule(path):
    """Brood capsule: an armoured pod on a round foot, closed by three petals that open like a flower (petal_0..2 turn
    each to its third; the open clip tips leaf_0..2 out about their foot), a glowing core inside. Origin at its foot."""
    k = Kit(64)
    k.bone("root")
    k.bone("base", "root", cubes=k.octagon("foot", 4.6, 0, 2.2) + k.octagon("rim", 5.0, 2.2, 3.0))
    k.bone("glow_core", "root", pivot=(0, 3, 0), cubes=[k.box("core", -2.0, 3.0, -2.0, 2.0, 8.0, 2.0)])
    for i in range(3):  # petal_i turns its third about the axis; leaf_i is the petal, hinged at its foot
        k.bone(f"petal_{i}", "root", pivot=(0, 3.0, 0), rotation=[0, 120 * i, 0])
        k.bone(f"leaf_{i}", f"petal_{i}", pivot=(0, 3.0, -4.8), cubes=[
            k.box("petal", -4.0, 3.0, -4.8, 4.0, 9.0, -3.2), k.box("petaltop", -3.0, 9.0, -4.0, 3.0, 11.0, -2.0),
            k.box("petaltip", -1.6, 11.0, -2.8, 1.6, 12.2, -0.6)])
    k.write("turret_brood_capsule", path, bounds=(1, 1), offset=(0, 0.4, 0))


def brood_spider(path):
    """Brood spider (~0.6 block): a robot hexapod, segmented body (abdomen, thorax, head), a cluster of glowing eyes, two
    needle fangs, six two-segment legs (leg_l0..2, leg_r0..2, pivots at the thorax). Origin at its feet, facing north."""
    k = Kit(64)
    k.bone("root")
    k.bone("body", "root", pivot=(0, 5.0, 0), cubes=[
        k.box("abdomen", -2.8, 3.6, 0.5, 2.8, 7.4, 6.5), k.box("abdomenplate", -2.2, 7.4, 1.2, 2.2, 8.0, 5.8),
        k.box("thorax", -2.2, 3.8, -3.5, 2.2, 6.6, 0.5)])
    k.bone("head", "body", pivot=(0, 5.2, -3.5), cubes=[k.box("headbox", -1.6, 4.0, -6.2, 1.6, 6.4, -3.5)])
    k.bone("glow_eyes", "head", pivot=(0, 5.6, -6.25), cubes=[
        k.box("eye", -1.2, 5.4, -6.3, -0.4, 6.0, -6.2), k.box("eye", 0.4, 5.4, -6.3, 1.2, 6.0, -6.2),
        k.box("eyesmall", -0.3, 4.7, -6.3, 0.3, 5.2, -6.2), k.box("eyesmall", -0.3, 5.9, -6.3, 0.3, 6.4, -6.2)])
    k.bone("fangs", "head", pivot=(0, 4.4, -6.0), cubes=[
        k.box("fang", -1.1, 2.6, -7.4, -0.6, 4.4, -6.2, rot=[-20, 0, 0], pivot=[0, 4.4, -6.2]),
        k.box("fang", 0.6, 2.6, -7.4, 1.1, 4.4, -6.2, rot=[-20, 0, 0], pivot=[0, 4.4, -6.2])])
    k.bone("glow_strip", "body", pivot=(0, 7.4, 3.5), cubes=[k.box("strip", -0.4, 7.4, 1.0, 0.4, 8.1, 6.0)])
    for side, name in ((1, "l"), (-1, "r")):
        for i, z in enumerate((-2.8, -1.0, 0.8)):
            x0 = side * 2.2
            upper0, upper1 = sorted((x0, side * 6.0))
            low0, low1 = sorted((side * 5.6, side * 6.6))
            k.bone(f"leg_{name}{i}", "body", pivot=(x0, 5.4, z), cubes=[
                k.box("legup", upper0, 5.0, z - 0.4, upper1, 6.6, z + 0.4, rot=[0, 0, side * 25], pivot=[x0, 5.4, z]),
                k.box("legdown", low0, 0.0, z - 0.35, low1, 6.4, z + 0.35)])
    k.write("brood_spider", path, bounds=(1.2, 1), offset=(0, 0.3, 0))


# Hive Carrier (Fortress Turret Base): its landing pads, px over the turntable; MUST match HiveCarrierWeapon.BAYS (x, y, z).
# The floor stands over the armed base's solid top (8 px, FortressTurretBaseBlock.ARMED); each pad sits behind a hole.
HC_FLOOR = 10.0
HC_BAYS = ((0.0, -12.0), (10.392, 6.0), (-10.392, 6.0))
HC_HOLE = (16.0, HC_FLOOR, 20.0)  # width, bottom, top (a drone is ~14 px wide, ~5.5 high)
# Where docked drones stand: on the pad, then on two shelves over it (feet heights); slot i = pad i % 3, level i // 3.
HC_SHELVES = (HC_FLOOR + 0.3, HC_FLOOR + 6.6, HC_FLOOR + 13.1)


def drone_cubes(k, ox, oy, oz):
    """A docked or half-built Hive drone inside the hive (hive_drone() made lighter: ducts as plates), feet at
    (ox, oy, oz), nose north. Returns (legs, body, rotors, glow): the stages it is built in, then its lights."""
    def b(tag, x0, y0, z0, x1, y1, z1, **kw):
        return k.box(tag, ox + x0, oy + y0, oz + z0, ox + x1, oy + y1, oz + z1, **kw)
    legs = [b("dskid", -2.4, 0, -2.6, -1.9, 0.5, 2.6), b("dskid", 1.9, 0, -2.6, 2.4, 0.5, 2.6),
            b("dstrut", -2.4, 0.5, -0.4, -1.9, 2.0, 0.4), b("dstrut", 1.9, 0.5, -0.4, 2.4, 2.0, 0.4)]
    body = [b("dhull", -2.6, 2.0, -3.2, 2.6, 4.4, 3.2), b("dtop", -1.8, 4.4, -2.4, 1.8, 5.0, 2.0), b("dgun", -0.8, 1.2, -3.6, 0.8, 2.0, -1.6)]
    rotors = []
    for x, z in ((-4.6, -4.6), (4.6, -4.6), (4.6, 4.6), (-4.6, 4.6)):
        rotors += [b("darm", min(0, x) - 0.4 if x < 0 else -0.4, 3.2, -0.4, max(0, x) + 0.4 if x > 0 else 0.4, 3.8, 0.4,
                     rot=[0, 45 if x * z > 0 else -45, 0], pivot=[ox, oy + 3.2, oz]),
                   b("dduct", x - 2.3, 3.0, z - 2.3, x + 2.3, 3.6, z + 2.3), b("dblade", x - 1.9, 3.6, z - 0.25, x + 1.9, 3.75, z + 0.25)]
    glow = [b("dstatus", -0.6, 5.0, 1.0, 0.6, 5.4, 2.2), b("deye", -1.2, 3.0, -3.25, 1.2, 3.8, -3.2)]
    return legs, body, rotors, glow


def hexagon(k, tag, r, y0, y1, cx=0.0, cz=0.0):
    """Regular hexagon prism, flats at distance r (three overlapping boxes turned 0/60/120 degrees about its axis)."""
    w = 2 * r * math.tan(math.radians(30))
    return [k.box(tag, cx - w / 2, y0 + 0.01 * i, cz - r, cx + w / 2, y1 + 0.01 * i, cz + r, rot=[0, 60 * i, 0], pivot=[cx, y0, cz],
                  hide=("north", "south")) for i in range(3)]


def hex_face(j):
    """Unit outward normal (x, z) of hexagon face j (rot 60 j about +Y, as GeckoLib turns a cube: Ry(+y), preview.py)."""
    b = math.radians(60 * j)
    return -math.sin(b), -math.cos(b)


def hex_wall(k, tag, r, y0, y1, t, holes=()):
    """A hollow hexagonal wall, flats at distance r (outside), t thick: six panels; on the faces in holes a doorway of
    HC_HOLE (two pillars and a lintel) instead of the panel."""
    w = 2 * r * math.tan(math.radians(30))
    hw, hb, ht = HC_HOLE
    out = []
    for j in range(6):
        rot, piv = [0, 60 * j, 0], [0, y0, 0]
        if j in holes:
            out += [k.box(tag + "pl", -w / 2, y0, -r, -hw / 2, y1, -r + t, rot=rot, pivot=piv),
                    k.box(tag + "pl", hw / 2, y0, -r, w / 2, y1, -r + t, rot=rot, pivot=piv),
                    k.box(tag + "li", -hw / 2, ht, -r, hw / 2, y1, -r + t, rot=rot, pivot=piv)]
        else:
            out.append(k.box(tag, -w / 2, y0, -r, w / 2, y1, -r + t, rot=rot, pivot=piv))
    return out


def hex_shelf(k, tag, r_out, r_in, y0, y1):
    """A flat hexagonal ring between flats r_in and r_out (six trapezoid-ish panels): the ledge where the nest narrows."""
    w = 2 * r_out * math.tan(math.radians(30))
    return [k.box(tag, -w / 2, y0, -r_out, w / 2, y1, -r_in, rot=[0, 60 * j, 0], pivot=[0, y0, 0]) for j in range(6)]


def hive_carrier_turret(path):
    """Hive Carrier for the Fortress Turret Base (PLAN "Turret 3x3", user 2026-10-24): a big hollow wasp-nest hive nearly
    as wide as the 3x3 on a slim pedestal: honeycomb-plated layers (hex material), each with an overhanging lip, swelling
    out above the doorways and narrowing to a cap. Three doorways in its lowest layer (north, south-east, south-west)
    lead into the hollow, where a landing pad with cyan lights waits behind each (bays, glow_bays); drones fly level out
    of a doorway and in again. A relay mast rises out of the cap, its antenna pulsing while it controls its drones. It
    never turns (everything hangs off root)."""
    k = Kit(256)
    k.bone("root")
    holes = [j for j in range(6) if any(abs(hex_face(j)[0] - bx / 12) < 0.05 and abs(hex_face(j)[1] - bz / 12) < 0.05 for bx, bz in HC_BAYS)]
    assert len(holes) == 3, holes
    f = HC_FLOOR
    # Honeycomb layers, (wall radius, bottom, top); the lowest carries the doorways. Between layers: a lip, then a ledge in.
    layers = ((21.0, f, 20.5), (22.0, 22.0, 26.5), (20.5, 27.6, 31.0), (17.0, 31.8, 34.5), (12.8, 35.2, 37.2))
    walls = []
    for i, (r, y0, y1) in enumerate(layers):
        walls += hex_wall(k, f"wall_{i}", r, y0, y1, 1.5, holes if i == 0 else ())
    k.bone("hive", "root", cubes=walls)
    # Armoured frame: the pedestal, the underside, the lips and ledges between the layers, the cap.
    frame = (hexagon(k, "foot", 18.0, 0.0, 1.5) + hexagon(k, "pedestal", 13.0, 1.5, 7.0)
             + hexagon(k, "under", 17.0, 7.0, 8.6) + hexagon(k, "floor", 20.6, 8.6, f)
             + hex_wall(k, "lip_0", 22.6, 20.5, 22.0, 2.6) + hex_shelf(k, "step_1", 22.6, 20.0, 20.5, 21.2)
             + hex_wall(k, "lip_1", 22.8, 26.5, 27.6, 2.4) + hex_shelf(k, "step_2", 22.0, 19.0, 27.0, 27.6)
             + hex_wall(k, "lip_2", 21.2, 31.0, 31.8, 2.0) + hex_shelf(k, "step_3", 20.5, 15.5, 31.0, 31.8)
             + hex_wall(k, "lip_3", 17.6, 34.5, 35.2, 1.8) + hex_shelf(k, "step_4", 17.0, 11.3, 34.5, 35.2)
             + hexagon(k, "cap", 13.2, 37.2, 38.6) + hexagon(k, "crown", 7.0, 38.6, 40.0))
    for j in holes:  # a hood over each doorway
        frame.append(k.box("hood", -HC_HOLE[0] / 2 - 1.2, HC_HOLE[2], -22.4, HC_HOLE[0] / 2 + 1.2, HC_HOLE[2] + 0.5, -20.6,
                           rot=[0, 60 * j, 0], pivot=[0, f, 0]))
    k.bone("hive_frame", "root", cubes=frame)
    pads, lights, rims = [], [], []
    for bx, bz in HC_BAYS:
        pads += hexagon(k, "pad", 4.6, f, f + 0.3, bx, bz)
        for c in range(6):
            ang = math.radians(60 * c)
            lx, lz = bx + math.cos(ang) * 5.4, bz + math.sin(ang) * 5.4
            lights.append(k.box("padlight", lx - 0.35, f, lz - 0.35, lx + 0.35, f + 0.4, lz + 0.35))
    hw, hb, ht = HC_HOLE
    for j in holes:  # cyan frame round each doorway, on the wall's face
        rot, piv = [0, 60 * j, 0], [0, f, 0]
        rims += [k.box("rimv", -hw / 2 - 0.6, hb, -21.15, -hw / 2, ht, -20.9, rot=rot, pivot=piv),
                 k.box("rimv", hw / 2, hb, -21.15, hw / 2 + 0.6, ht, -20.9, rot=rot, pivot=piv),
                 k.box("rimh", -hw / 2 - 0.6, ht - 0.6, -21.15, hw / 2 + 0.6, ht, -20.9, rot=rot, pivot=piv)]
    # Racks: two shelves over each pad, on two posts at its back (docked drones stand three deep, bottoms first).
    pad_faces = [next(j for j in holes if abs(hex_face(j)[0] - bx / 12) < 0.05 and abs(hex_face(j)[1] - bz / 12) < 0.05) for bx, bz in HC_BAYS]
    racks = []
    for (bx, bz), j in zip(HC_BAYS, pad_faces):
        for y in HC_SHELVES[1:]:
            racks += hexagon(k, "shelf", 4.6, y - 0.4, y, bx, bz)
        dx, dz = hex_face(j)
        for side in (-1, 1):
            cx, cz = bx - dx * 4.2 - dz * 3.0 * side, bz - dz * 4.2 + dx * 3.0 * side
            racks.append(k.box("rackpost", cx - 0.4, f, cz - 0.4, cx + 0.4, HC_SHELVES[2], cz + 0.4))
    k.bone("racks", "root", pivot=(0, f, 0), cubes=racks)
    # Docked drones, one bone per slot (WeaponModel shows as many as are docked), nose out to its doorway.
    for i in range(9):
        (bx, bz), j, y = HC_BAYS[i % 3], pad_faces[i % 3], HC_SHELVES[i // 3]
        legs, body, rotors, glow = drone_cubes(k, bx, y, bz)
        k.bone(f"dock_{i}", "root", pivot=(bx, y, bz), rotation=[0, 60 * j, 0], cubes=legs + body + rotors)
        k.bone(f"glow_dock_{i}", f"dock_{i}", pivot=(bx, y, bz), cubes=glow)
    # A new drone being built on each empty pad between waves: legs, body, rotors, then its lights over a lit plate.
    for p, ((bx, bz), j) in enumerate(zip(HC_BAYS, pad_faces)):
        y = HC_SHELVES[0]
        stages = drone_cubes(k, bx, y, bz)
        k.bone(f"build_{p}", "root", pivot=(bx, y, bz), rotation=[0, 60 * j, 0])
        for n in range(3):
            k.bone(f"build_{p}_{n}", f"build_{p}", pivot=(bx, y, bz), cubes=stages[n])
        k.bone(f"glow_build_{p}", f"build_{p}", pivot=(bx, y, bz), cubes=hexagon(k, "buildplate", 4.2, y + 0.02, y + 0.12, bx, bz))
        k.bone(f"glow_build_{p}_lit", f"build_{p}", pivot=(bx, y, bz), cubes=stages[3])
    k.bone("bays", "root", pivot=(0, f, 0), cubes=pads)
    k.bone("glow_bays", "root", pivot=(0, f, 0), cubes=lights + rims)
    k.bone("glow_strips", "root", pivot=(0, 26.0, 0), cubes=hex_wall(k, "gstrip", 22.1, 25.8, 26.2, 0.3))
    # The middle of each doorway's mouth, 1.4 blocks past its pad (HiveDroneEntity.EXIT): a wave's puffs play there.
    for i, (bx, bz) in enumerate(HC_BAYS):
        r = math.hypot(bx, bz)
        k.bone(f"muzzle_{i}", "root", pivot=(bx * (r + 22.4) / r, f + 4.0, bz * (r + 22.4) / r))
    # Relay mast: from the floor up through the cap; it rises a little further on deploy; its antenna pulses.
    k.bone("relay", "root", pivot=(0, 40.0, 0), cubes=hexagon(k, "mastfoot", 2.6, f, f + 2.0) + [
        k.box("mast", -1.2, f + 2.0, -1.2, 1.2, 49.0, 1.2),
        k.box("mastring", -2.6, 42.0, -2.6, 2.6, 42.8, 2.6), k.box("mastring", -2.6, 45.4, -2.6, 2.6, 46.2, 2.6)])
    k.bone("sensor", "relay", pivot=(0, 50.0, 0), cubes=[k.box("masthead", -1.8, 49.0, -1.8, 1.8, 51.2, 1.8),
                                                         k.box("antenna", -0.3, 51.2, -0.3, 0.3, 55.0, 0.3)])
    k.bone("glow_antenna", "sensor", pivot=(0, 55.5, 0), cubes=[k.box("antennatip", -0.7, 55.0, -0.7, 0.7, 56.4, 0.7)])
    k.write("hive_carrier_turret", path, bounds=(4, 4), offset=(0, 1.5, 0))


def hive_drone(path):
    """Hive drone: a compact quadcopter, four ducted fans on short arms (fan_0..3 spin), a small gun under the chin, a
    status light on its back, two skids. Origin at its feet, nose north (-Z)."""
    k = Kit(64)
    k.bone("root")
    body = [k.box("hull", -2.6, 2.0, -3.2, 2.6, 4.4, 3.2), k.box("hulltop", -1.8, 4.4, -2.4, 1.8, 5.0, 2.0),
            k.box("skid", -2.4, 0.0, -2.6, -1.9, 0.5, 2.6), k.box("skid", 1.9, 0.0, -2.6, 2.4, 0.5, 2.6),
            k.box("strut", -2.4, 0.5, -0.4, -1.9, 2.0, 0.4), k.box("strut", 1.9, 0.5, -0.4, 2.4, 2.0, 0.4)]
    for i, (x, z) in enumerate(((-4.6, -4.6), (4.6, -4.6), (4.6, 4.6), (-4.6, 4.6))):
        body.append(k.box("arm", min(0, x) - 0.4 if x < 0 else -0.4, 3.2, -0.4, max(0, x) + 0.4 if x > 0 else 0.4, 3.8, 0.4,
                          rot=[0, 45 if x * z > 0 else -45, 0], pivot=[0, 3.2, 0]))
        body += [k.box("ductwall", x - 2.3, 2.9, z - 2.3, x + 2.3, 4.1, z - 1.9), k.box("ductwall", x - 2.3, 2.9, z + 1.9, x + 2.3, 4.1, z + 2.3),
                 k.box("ductwallx", x - 2.3, 2.9, z - 1.9, x - 1.9, 4.1, z + 1.9), k.box("ductwallx", x + 1.9, 2.9, z - 1.9, x + 2.3, 4.1, z + 1.9)]
        k.bone(f"fan_{i}", "root", pivot=(x, 3.5, z), cubes=[k.box("blade", x - 1.9, 3.4, z - 0.25, x + 1.9, 3.6, z + 0.25),
                                                             k.box("bladex", x - 0.25, 3.42, z - 1.9, x + 0.25, 3.58, z + 1.9)])
    k.bone("body", "root", pivot=(0, 3.0, 0), cubes=body)
    k.bone("gun", "body", pivot=(0, 1.6, -2.6), cubes=[k.box("gunbox", -0.8, 1.2, -3.6, 0.8, 2.0, -1.6),
                                                        k.box("gunbarrel", -0.3, 1.4, -5.4, 0.3, 1.8, -3.6)])
    k.bone("glow_status", "body", pivot=(0, 5.0, 1.6), cubes=[k.box("status", -0.6, 5.0, 1.0, 0.6, 5.4, 2.2),
                                                               k.box("eye", -1.2, 3.0, -3.25, 1.2, 3.8, -3.2)])
    k.write("hive_drone", path, bounds=(1, 1), offset=(0, 0.3, 0))


def square_frame(k, tag, cy, z0, z1, half, t):
    """A square ring around the Z axis: four bars `t` thick, outer half-width `half`."""
    h, v = tag + "h", tag + "v"  # the top/bottom bars and the side bars differ in size: their own UV regions
    return [k.box(h, -half, cy + half - t, z0, half, cy + half, z1), k.box(h, -half, cy - half, z0, half, cy - half + t, z1),
            k.box(v, -half, cy - half + t, z0, -half + t, cy + half - t, z1), k.box(v, half - t, cy - half + t, z0, half, cy + half - t, z1)]


def repulsor(path):
    """Repulsor: a short, wide square horn on the yoke (four frames widening to the mouth) with three glowing rings set
    in it, back to front (glow_coil_0..2: the client lights them one by one while it charges), finned flanks.
    muzzle_0 = the mouth (repulsor.json muzzle_length 0.75 = 12 px)."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -4.2, 3.4, -4.0, 4.2, 10.6, 5.6), k.box("rcvtop", -3.4, 10.6, -3.0, 3.4, 11.4, 4.6),
        k.box("rcvrear", -3.0, 4.6, 5.6, 3.0, 9.4, 7.0)])
    horn = []
    # One tag per size: faces with the same tag share one UV region, and a bigger face would read past it.
    for i, (z0, z1, half) in enumerate(((-6.0, -4.0, 3.6), (-8.0, -6.0, 4.4), (-10.0, -8.0, 5.2), (-12.0, -10.0, 6.0))):
        horn += square_frame(k, f"horn{i}", P, z0, z1, half, 0.9)
    horn.append(k.box("throat", -2.6, P - 2.6, -4.6, 2.6, P + 2.6, -4.0))
    k.bone("barrel_0", "body", pivot=(0, P, -4.0), cubes=horn)
    for i, (z, half) in enumerate(((-5.4, 2.9), (-7.9, 3.7), (-10.4, 4.5))):
        k.bone(f"glow_coil_{i}", "barrel_0", pivot=(0, P, z), cubes=square_frame(k, f"ring{i}", P, z - 0.25, z + 0.25, half, 0.35))
    fins = []
    for side in (-1, 1):
        x0, x1 = sorted((side * 4.2, side * 4.9))
        fins += [k.box("fin", x0, y, -3.0, x1, y + 0.6, 4.4) for y in (4.4, 5.8, 7.2, 8.6)]
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=fins)
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[k.box("gstrip", -3.5, 11.4, -2.4, 3.5, 11.5, 4.0)])
    k.bone("vent_l", "body", pivot=(-4.9, 6.0, 0.7), cubes=[k.box("vent", -4.95, 5.0, -2.0, -4.8, 7.0, 3.4)])
    k.bone("vent_r", "body", pivot=(4.9, 6.0, 0.7), cubes=[k.box("vent", 4.8, 5.0, -2.0, 4.95, 7.0, 3.4)])
    k.bone("sensor", "body", pivot=(2.6, 11.4, -1.0), cubes=[k.box("scope", 1.6, 11.4, -2.6, 3.6, 12.6, 0.6)])
    k.bone("glow_lens", "sensor", pivot=(2.6, 12.0, -2.65), cubes=[k.box("lens", 2.0, 11.6, -2.65, 3.2, 12.4, -2.6)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -12.0))
    # Mk2 (0.6.4): mk2_* bones show only on the Mk2 module; added last so the Mk1's UV layout stays. The deflector: a second
    # frame round the horn on four short struts, an emitter pod at each corner with a lit face, armour on the back, a hazard band.
    ring, struts, pods, lights = square_frame(k, "mk2ring", P, -9.6, -8.4, 6.8, 0.6), [], [], []
    for s in (-1, 1):
        x0, x1 = sorted((s * 5.15, s * 6.25))
        struts += [k.box("mk2strutx", x0, P - 0.7, -9.3, x1, P + 0.7, -8.7), k.box("mk2struty", -0.7, P + x0, -9.3, 0.7, P + x1, -8.7)]
        for t in (-1, 1):
            x, y = s * 6.35, P + t * 6.35
            pods.append(k.box("mk2pod", x - 0.6, y - 0.6, -11.4, x + 0.6, y + 0.6, -7.9))
            lights.append(k.box("mk2light", x - 0.4, y - 0.4, -11.45, x + 0.4, y + 0.4, -11.4))
    k.bone("mk2_ring", "barrel_0", pivot=(0, P, -9.0), cubes=ring + struts)
    k.bone("mk2_pods", "barrel_0", pivot=(0, P, -9.0), cubes=pods)
    k.bone("glow_mk2_pods", "mk2_pods", pivot=(0, P, -11.4), cubes=lights)
    k.bone("mk2_armor", "body", pivot=(0, P, 7.0), cubes=[k.box("mk2back", -3.6, 5.2, 6.9, 3.6, 8.8, 7.8)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 7.8), cubes=[k.box("mk2band", -3.0, 6.4, 7.8, 3.0, 7.6, 7.9)])
    k.write("repulsor_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


DOME_ORB = 16.0  # orb centre above the mount; repulsor_dome.json pivot_height = DOME_ORB / 16


def repulsor_dome(path):
    """Repulsor Dome for the Large Turret Base: a squat round generator, an orb (glow_orb) in a cage of four bent
    pylons, a ring around the orb (dome_ring: the client spins it up while it charges, WeaponModel turns it about Y).
    It never turns or tilts. muzzle_0 = the orb centre."""
    k = Kit(128)
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=k.octagon("turn", 11, 0, 1.6))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, DOME_ORB, 0))
    k.bone("body", "yaw_pivot", pivot=(0, 1.6, 0), cubes=k.chamfer("housing", 9, 3, 1.6, 7.0) + k.chamfer("lid", 7, 2.4, 7.0, 8.4)
           + k.octagon("socket", 3.4, 8.4, 11.0))
    k.bone("glow_strips", "body", pivot=(0, 5.0, 0), cubes=k.faces4("gstrip", 9.1, 4.6, 5.4, 6.0, 0.1))
    pylons = []
    for x, z in ((-6.5, -6.5), (6.5, -6.5), (-6.5, 6.5), (6.5, 6.5)):
        ix, iz = (-1 if x > 0 else 1), (-1 if z > 0 else 1)  # towards the middle
        pylons += [k.box("pylon", x - 1.0, 8.4, z - 1.0, x + 1.0, 18.0, z + 1.0),
                   k.box("pylonbend", min(x, x + ix * 2.6) - 0.9, 18.0, min(z, z + iz * 2.6) - 0.9,
                         max(x, x + ix * 2.6) + 0.9, 19.4, max(z, z + iz * 2.6) + 0.9),
                   k.box("pyloncap", x - 1.3, 7.8, z - 1.3, x + 1.3, 8.6, z + 1.3)]
    k.bone("pylons", "body", pivot=(0, 8.4, 0), cubes=pylons)
    k.bone("dome_ring", "body", pivot=(0, DOME_ORB, 0), cubes=k.ring8("ring", 6.2, DOME_ORB - 0.5, DOME_ORB + 0.5, 1.0))
    k.bone("glow_orb", "body", pivot=(0, DOME_ORB, 0), cubes=k.octagon("orbcap", 2.0, DOME_ORB - 3.4, DOME_ORB - 2.4)
           + k.octagon("orb", 3.4, DOME_ORB - 2.4, DOME_ORB + 2.4) + k.octagon("orbtop", 2.0, DOME_ORB + 2.4, DOME_ORB + 3.4))
    k.bone("sensor", "body", pivot=(0, 9.6, -7.4), cubes=[k.box("scope", -1.4, 8.6, -8.4, 1.4, 10.4, -6.4)])
    k.bone("glow_lens", "sensor", pivot=(0, 9.5, -8.45), cubes=[k.box("lens", -0.9, 9.0, -8.45, 0.9, 10.0, -8.4)])
    k.bone("muzzle_0", "body", pivot=(0, DOME_ORB, 0))
    k.write("repulsor_dome_turret", path, bounds=(3, 3), offset=(0, 1, 0))

def octagon_z(k, tag, r, cy, z0, z1, step=0.01):
    """Octagon prism along Z (a barrel or chamber seen end-on), flats at distance r: four boxes turned about Z."""
    a = 2 * r * TAN22
    return [k.box(tag, -r, cy - a / 2, z0 - step * i, r, cy + a / 2, z1 - step * i, rot=[0, 0, rz], pivot=[0, cy, z0], hide=("up", "down"))
            for i, rz in enumerate((0, 45, 90, -45))]


def ion_rifle(path):
    """Ion Rifle (after Crimsonland's): a slim receiver with a capacitor block behind, a long thin barrel with three coil
    rings near the tip (glow_coils; the fire clip pulses them) and a short emitter tip. muzzle_0 = the tip
    (ion_rifle.json muzzle_length 1.5375 = 24.6 px)."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -3.4, 3.8, -6.0, 3.4, 10.0, 5.0), k.box("rcvtop", -2.6, 10.0, -5.0, 2.6, 10.8, 3.6),
        k.box("cap", -3.0, 4.4, 5.0, 3.0, 9.4, 8.6)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[k.box("capfin", -3.4, y, 5.4, 3.4, y + 0.5, 8.2) for y in (5.0, 6.6, 8.2)] + [
        k.box("rail", -4.2, 5.6, -5.0, -3.4, 8.4, 3.0), k.box("rail", 3.4, 5.6, -5.0, 4.2, 8.4, 3.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.25, 6.6, -4.4, -4.15, 7.4, 2.4), k.box("gstrip", 4.15, 6.6, -4.4, 4.25, 7.4, 2.4),
        k.box("capglow", -2.0, 9.4, 5.8, 2.0, 9.5, 7.8)])
    k.bone("vent_l", "body", pivot=(-3.45, 5.0, 2.0), cubes=[k.box("vent", -3.5, 4.2, 0.6, -3.35, 5.8, 3.4)])
    k.bone("vent_r", "body", pivot=(3.45, 5.0, 2.0), cubes=[k.box("vent", 3.35, 4.2, 0.6, 3.5, 5.8, 3.4)])
    k.bone("sensor", "body", pivot=(2.6, 11.2, -3.0), cubes=[k.box("scope", 1.8, 10.8, -4.6, 3.4, 11.8, -1.6)])
    k.bone("glow_lens", "sensor", pivot=(2.6, 11.3, -4.65), cubes=[k.box("lens", 2.0, 11.0, -4.65, 3.2, 11.6, -4.6)])
    k.bone("barrel_0", "body", pivot=(0, P, -6.0), cubes=k.rod_z("ibarrel", 0, P, -23.0, -6.0, 1.8) + [
        k.box("shroud", -1.4, P - 1.4, -10.0, 1.4, P + 1.4, -6.0), k.box("tip", -1.1, P - 1.1, -24.2, 1.1, P + 1.1, -23.0)])
    coils, glow = [], []
    for z in (-15.0, -18.0, -21.0):
        coils += square_frame(k, "icoil", P, z - 0.6, z + 0.6, 2.4, 0.8)
        glow += square_frame(k, "icoilglow", P, z - 0.25, z + 0.25, 1.6, 0.3)
    k.bone("coils", "barrel_0", pivot=(0, P, -18.0), cubes=coils)
    k.bone("glow_coils", "coils", pivot=(0, P, -18.0), cubes=glow)
    k.bone("glow_tip", "barrel_0", pivot=(0, P, -24.25), cubes=[k.box("tipglow", -0.6, P - 0.6, -24.3, 0.6, P + 0.6, -24.2)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -24.6))
    # Mk2 (0.6.8): mk2_* bones show only on the Mk2 module; added last so the Mk1's UV layout stays. A four-pronged emitter
    # round the tip that throws the field on, twin capacitor cans on the receiver and a rank band.
    prong = []
    for sx, sy in ((-1, 1), (1, 1), (1, -1), (-1, -1)):
        (x0, x1), (y0, y1) = sorted((sx * 1.5, sx * 2.5)), sorted((P + sy * 1.5, P + sy * 2.5))
        prong.append(k.box("mk2prong", x0, y0, -26.4, x1, y1, -21.8))
    k.bone("mk2_prongs", "barrel_0", pivot=(0, P, -22.0), cubes=prong + square_frame(k, "mk2ring", P, -23.4, -22.4, 2.8, 0.9))
    k.bone("glow_mk2_prongs", "mk2_prongs", pivot=(0, P, -26.4), cubes=[k.box("mk2spark", c["origin"][0] + 0.2, c["origin"][1] + 0.2, -26.7, c["origin"][0] + 0.8, c["origin"][1] + 0.8, -26.4) for c in prong])
    k.bone("mk2_cans", "body", pivot=(0, P, 0), cubes=[b for x in (-1.5, 1.5) for b in k.rod_z("mk2can", x, 12.0, -3.4, 3.2, 2.4)] + [k.box("mk2strap", -2.9, 10.7, -0.8, 2.9, 13.4, 0.4)])
    k.bone("glow_mk2_cans", "mk2_cans", pivot=(0, P, 0), cubes=[k.box("mk2cell", x - 0.5, 11.5, 3.2, x + 0.5, 12.5, 3.35) for x in (-1.5, 1.5)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -3.5, 3.9, -5.6, 3.5, 10.06, -4.6)])
    k.write("ion_rifle_turret", path, bounds=(3.5, 2.5), offset=(0, 0.5, 0))


# Phased Ion Resonator (0.6.8): the middle of its sphere (ion_resonator.json pivot_height 1.34375), where the pillars' heads are hinged.
IR_S, IR_HINGE = 21.5, 29.4


def ion_resonator(path):
    """Phased Ion Resonator (0.6.8, Mk3 of the Ion Projector, Large Turret Base; blockout build/design-refs/resonator_blockout.png,
    after the user's idea): four bent inductor pillars on a carousel round a floating ion sphere, over a coil-wound emitter;
    two tuning rings cross round the sphere. WeaponModel turns the carousel and the rings against each other and opens the
    heads (tip_0..3) as it charges; the tower itself never turns. muzzle_0 = the sphere, muzzle_1..4 = the heads' electrodes."""
    k = SizedKit(256)
    S, H = IR_S, IR_HINGE
    k.bone("root")
    k.bone("deck", "root", cubes=k.octagon("deckplate", 14.2, 0, 1.8) + k.octagon("skirt", 12.6, 1.8, 3.0))
    k.bone("glow_deck", "deck", cubes=k.ring8("gdeck", 13.2, 1.8, 2.15, 0.35, width=4.2))
    k.bone("pedestal", "root", cubes=k.chamfer("plinth", 6.4, 2.0, 3.0, 6.4) + k.octagon("neck", 3.6, 6.4, 11.0) + k.octagon("dish", 5.2, 11.0, 12.2) + k.ring8("dishlip", 5.0, 12.2, 13.4, 1.0))
    k.bone("coils", "pedestal", cubes=k.ring8("coilband", 3.6, 7.2, 8.2, 0.9) + k.ring8("coilband", 3.6, 9.2, 10.2, 0.9))
    k.bone("glow_throat", "pedestal", cubes=k.octagon("gthroat", 3.4, 12.2, 12.8) + k.ring8("gneck", 3.62, 8.35, 9.05, 0.35))
    k.bone("sphere", "root", pivot=(0, S, 0))
    ball = []
    for lo, hi, r in ((-1, -0.72, 0.52), (-0.72, -0.3, 0.8), (-0.3, 0.3, 1), (0.3, 0.72, 0.8), (0.72, 1, 0.52)):
        ball += k.octagon("gball", 3.7 * r, S + 3.7 * lo, S + 3.7 * hi)  # its light (IonWebEffects) is wider
    k.bone("glow_sphere", "sphere", pivot=(0, S, 0), cubes=ball)
    k.bone("cradle", "root", pivot=(0, S, 0))
    for n, lean in (("a", 24), ("b", -24)):
        k.bone(f"cradle_{n}", "cradle", pivot=(0, S, 0), rotation=[lean, 0, 0], cubes=k.ring8("tuning", 6.8, S - 0.45, S + 0.45, 0.8))
    k.bone("carousel", "root", cubes=k.ring8("track", 9.4, 3.0, 5.0, 3.0))
    k.bone("carousel_rim", "carousel", cubes=k.ring8("rim", 9.9, 5.0, 5.8, 1.9))
    for i in range(4):
        k.bone(f"side_{i}", "carousel", rotation=[0, 45 + 90 * i, 0])
        k.bone(f"pillar_{i}", f"side_{i}", pivot=(0, 5, -11.8), rotation=[-7, 0, 0], cubes=[k.box("foot", -2.6, 3.0, -14.4, 2.6, 8.4, -9.2), k.box("footcap", -2.0, 8.4, -14.0, 2.0, 9.6, -9.6),
               k.box("spine", -1.5, 9.0, -13.4, 1.5, 29.6, -10.4)])
        k.bone(f"cans_{i}", f"pillar_{i}", pivot=(0, 5, -11.8), cubes=[k.box("can", -2.3, y, -14.2, 2.3, y + 2.2, -9.6) for y in (11.4, 15.0, 18.6, 22.2, 25.8)])
        k.bone(f"glow_pillar_{i}", f"pillar_{i}", pivot=(0, 5, -11.8), cubes=[k.box("ggap", -1.62, y, -13.52, 1.62, y + 0.9, -10.28) for y in (13.85, 17.45, 21.05, 24.65)]
               + [k.box("gfoot", -0.6, 4.2, -14.52, 0.6, 7.4, -14.4)])
        k.bone(f"tip_{i}", f"pillar_{i}", pivot=(0, H, -11.9))
        k.bone(f"head_{i}", f"tip_{i}", pivot=(0, H, -11.9), rotation=[-52, 0, 0], cubes=[k.box("claw", -1.9, 28.4, -13.8, 1.9, 35.4, -10.0)])
        k.bone(f"headcap_{i}", f"head_{i}", pivot=(0, H, -11.9), cubes=[k.box("clawtip", -1.2, 35.4, -13.0, 1.2, 38.0, -10.8), k.box("collar", -2.3, 31.0, -14.2, 2.3, 32.4, -9.6)])
        k.bone(f"glow_head_{i}", f"head_{i}", pivot=(0, H, -11.9), cubes=[k.box("gelectrode", -0.7, 38.0, -12.6, 0.7, 38.9, -11.2), k.box("gclaw", -0.5, 32.9, -13.92, 0.5, 35.0, -13.8)])
        k.bone(f"muzzle_{i + 1}", f"head_{i}", pivot=(0, 38.9, -11.9))
    k.bone("muzzle_0", "root", pivot=(0, S, 0))
    k.write("ion_resonator_turret", path, bounds=(4, 4), offset=(0, 1, 0))


def plasma_repeater(path):
    """Plasma Repeater: a squat finned receiver, a round containment chamber at the base of a short thick barrel
    (glow_chamber windows; the client tints the model glow teal as it heats), two flaps on top that swing open when it
    overheats (vent_l / vent_r). muzzle_0 = the mouth (plasma_repeater.json muzzle_length 1.05 = 16.8 px)."""
    k = Kit(128)
    yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -3.8, 3.4, -4.0, 3.8, 10.4, 5.4), k.box("rcvtop", -3.0, 10.4, -3.0, 3.0, 11.2, 4.4),
        k.box("rcvrear", -2.8, 4.6, 5.4, 2.8, 9.2, 6.8)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[k.box("fin", x0, y, -2.4, x1, y + 0.6, 4.6)
                                                         for side in (-1, 1) for x0, x1 in [sorted((side * 3.8, side * 4.7))]
                                                         for y in (4.4, 5.8, 7.2, 8.6)])
    k.bone("chamber", "body", pivot=(0, P, -6.5), cubes=octagon_z(k, "chamber", 3.4, P, -9.0, -4.0) + octagon_z(k, "chambercap", 2.6, P, -9.8, -3.2))
    k.bone("glow_chamber", "chamber", pivot=(0, P, -6.5), cubes=[
        k.box("window", -3.5, P - 0.9, -7.6, -3.4, P + 0.9, -5.4), k.box("window", 3.4, P - 0.9, -7.6, 3.5, P + 0.9, -5.4),
        k.box("windowtop", -0.9, P + 3.4, -7.6, 0.9, P + 3.5, -5.4)])
    k.bone("barrel_0", "body", pivot=(0, P, -9.8), cubes=k.rod_z("pbarrel", 0, P, -15.8, -9.8, 3.2, 2.4) + [
        k.box("lip", -2.1, P - 2.1, -16.8, 2.1, P + 2.1, -15.8)])
    k.bone("bore", "barrel_0", pivot=(0, P, -16.8), cubes=[k.box("bore", -1.3, P - 1.3, -16.85, 1.3, P + 1.3, -16.8)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[k.box("gstrip", -3.0, 11.2, 3.8, 3.0, 11.3, 4.3)])
    k.bone("vent_l", "body", pivot=(-2.9, 11.2, 0.6), cubes=[k.box("vent", -2.9, 11.2, -2.2, -0.3, 11.7, 3.4)])
    k.bone("vent_r", "body", pivot=(2.9, 11.2, 0.6), cubes=[k.box("vent", 0.3, 11.2, -2.2, 2.9, 11.7, 3.4)])
    k.bone("sensor", "body", pivot=(0, 11.7, -3.2), cubes=[k.box("scope", -1.0, 11.2, -4.0, 1.0, 12.2, -2.4)])
    k.bone("glow_lens", "sensor", pivot=(0, 11.7, -4.05), cubes=[k.box("lens", -0.6, 11.4, -4.05, 0.6, 12.0, -4.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -16.8))
    # Mk2 (0.6.3): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. A coil
    # jacket round the barrel, cheeks on the chamber above and below its windows, a second plasma tank on the back with a
    # hazard band.
    k.bone("mk2_shroud", "barrel_0", pivot=(0, P, -13.0), cubes=octagon_z(k, "mk2jacket", 2.3, P, -14.9, -13.7) + octagon_z(k, "mk2jacket2", 2.35, P, -12.6, -11.4))
    k.bone("mk2_armor", "body", pivot=(0, P, 0), cubes=[k.box(tag, *sorted((s * 3.3, s * 4.5))[:1], y0, -9.3, *sorted((s * 3.3, s * 4.5))[1:], y1, -4.4)
                                                        for s in (-1, 1) for tag, y0, y1 in (("mk2cheek", 3.4, 5.7), ("mk2brow", 8.3, 10.1))])
    k.bone("mk2_tank", "body", pivot=(0, P, 7), cubes=octagon_z(k, "mk2tank", 2.5, P, 6.9, 10.4) + octagon_z(k, "mk2cap", 1.7, P, 10.4, 11.2))
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=octagon_z(k, "mk2band", 2.65, P, 8.1, 9.1))
    k.write("plasma_repeater_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


HY_P, HY_RING, HY_TIP = 18.0, 5.9, -35.0  # Hyperion axle height, barrel circle radius, barrel mouths (hyperion_array.json pivot_height, muzzle_length)


class SizedKit(Kit):
    """A Kit that gives every size of box its own UV tag."""

    def box(self, tag, x0, y0, z0, x1, y1, z1, **kw):
        return super().box(f"{tag}~{x1 - x0:.2f}x{y1 - y0:.2f}x{z1 - z0:.2f}", x0, y0, z0, x1, y1, z1, **kw)


def hyperion_array(path):
    """Hyperion Plasma Array (0.6.3, Mk3 of the Plasma Repeater, Large Turret Base; look approved by the user 2026-12-24 from
    build/design-refs/hyperion_blockout.png): a caged plasma sun between two tall arms, its plasma running down a glowing
    spine into six coil barrels that spin round it between three containment rings (barrel_cluster: the client turns it), two
    fans of heat fins on the back that spread while it vents (vent_l / vent_r). muzzle_0 = the top barrel's mouth."""
    k = SizedKit(256)
    P, core, back = HY_P, 7.6, 1.0  # the cage's half-width and the middle of the sun along Z

    def ring(tag, r, thick, z0, z1):  # eight bars round the Z axis: a ring to see through
        side = 2 * r * TAN22
        return [k.box(tag, -side / 2, P + r - thick, z0 - 0.06 * (i % 2), side / 2, P + r, z1 - 0.06 * (i % 2), rot=[0, 0, 45 * i], pivot=[0, P, z0]) for i in range(8)]

    k.bone("root")
    fork = k.octagon("turn", 13, 0, 1.8) + k.chamfer("pedestal", 9.5, 3, 1.8, 4.6)
    strips, hubs = [], []
    for s in (-1, 1):
        def span(a, b): return sorted((s * a, s * b))
        (a0, a1), (b0, b1), (c0, c1), (g0, g1) = span(10.6, 14.2), span(8.0, 10.6), span(14.2, 15.2), span(15.2, 15.3)
        fork += [k.box("arm", a0, 1.6, -4.6, a1, P + 2.4, 4.6), k.box("armcap", a0 + 0.3, P + 2.4, -3.2, a1 - 0.3, P + 4.0, 3.2),
                 k.box("armfoot", b0, 1.9, -4.2, b1, 5.0, 4.2), k.box("armrib", c0, 3.4, -2.6, c1, P - 2.4, 2.6)]
        strips.append(k.box("armglow", g0, 5.0, -0.6, g1, P - 4.0, 0.6))
        hubs += k.rod_x("hub", P, 0, *span(7.4, 10.6), 6.4) + k.rod_x("hubcap", P, 0, *span(14.2, 15.8), 5.2)
    k.bone("yaw_pivot", "root", cubes=fork)
    k.bone("glow_arms", "yaw_pivot", cubes=strips)
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("axle", "pitch_pivot", pivot=(0, P, 0), cubes=hubs)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0))
    z = back
    k.bone("glow_core", "body", pivot=(0, P, z), cubes=tube_z(k, "sun", 6.1, 0, P, z - 2.6, z + 2.6) + tube_z(k, "sun", 5.2, 0, P, z - 4.8, z + 4.8)
           + tube_z(k, "sun", 3.6, 0, P, z - 5.5, z + 5.5))
    cage = ring("band", core, 1.3, z - 1.0, z + 1.0) + tube_z(k, "plate", 6.6, 0, P, z - 8.0, z - 5.6) + tube_z(k, "plate", 6.6, 0, P, z + 5.6, z + 8.4)
    cage += [k.box("rib", -0.8, P + 6.0, z - 6.4, 0.8, P + core + 0.4, z + 6.4, rot=[0, 0, 22.5 + 45 * i], pivot=[0, P, z]) for i in range(8)]
    k.bone("cage", "body", pivot=(0, P, z), cubes=cage)
    k.bone("rear", "body", pivot=(0, P, z + 8), cubes=tube_z(k, "rearcap", 5.0, 0, P, z + 8.4, z + 10.6))
    k.bone("rear_bore", "rear", pivot=(0, P, z + 10.7), cubes=tube_z(k, "rearhole", 3.4, 0, P, z + 10.6, z + 10.9))
    k.bone("glow_rear", "rear", pivot=(0, P, z + 11), cubes=tube_z(k, "rearglow", 2.2, 0, P, z + 10.9, z + 11.2))
    for name, s in (("vent_l", -1), ("vent_r", 1)):
        fins, hot = [], []
        for i, angle in enumerate((18, 40, 62)):
            turn, high = [0, 0, -s * (90 - angle)], P + 14.4 - 0.7 * i
            fins.append(k.box("fin", -1.5, P + 6.2, z + 5.8 + 0.06 * i, 1.5, high, z + 7.4 + 0.06 * i, rot=turn, pivot=[0, P, z]))
            hot.append(k.box("finglow", -0.35, P + 7.6, z + 5.66 + 0.06 * i, 0.35, high - 0.8, z + 7.54 + 0.06 * i, rot=turn, pivot=[0, P, z]))
        k.bone(name, "body", pivot=(s * 4.5, P + 3, z + 6.6), cubes=fins)
        k.bone("glow_" + name, name, pivot=(s * 4.5, P + 3, z + 6.6), cubes=hot)
    k.bone("collar", "body", pivot=(0, P, z - 8), cubes=tube_z(k, "collar", 8.0, 0, P, z - 10.4, z - 8.0) + tube_z(k, "lip", 7.2, 0, P, z - 11.6, z - 10.4))
    root = z - 11.6
    circle = [(round(HY_RING * math.cos(math.radians(90 + 60 * i)), 4), round(P + HY_RING * math.sin(math.radians(90 + 60 * i)), 4)) for i in range(6)]
    barrels, bores, coils = [], [], []
    for cx, cy in circle:
        barrels += tube_z(k, "barrel", 1.45, cx, cy, HY_TIP + 1.6, root) + tube_z(k, "mouth", 1.95, cx, cy, HY_TIP, HY_TIP + 2.2)
        bores += tube_z(k, "bore", 1.15, cx, cy, HY_TIP - 0.2, HY_TIP)
        coils += tube_z(k, "mouthglow", 0.7, cx, cy, HY_TIP - 0.45, HY_TIP - 0.2)
        for at in (-16.0, -18.4, -25.2, -27.6):
            coils += tube_z(k, "coil", 1.75, cx, cy, at - 0.55, at + 0.55)
    k.bone("barrel_cluster", "body", pivot=(0, P, root), cubes=barrels)
    k.bone("rings", "barrel_cluster", pivot=(0, P, -22), cubes=ring("cring", HY_RING + 2.5, 1.5, -14.2, -12.3) + ring("cring", HY_RING + 2.6, 1.5, -22.8, -20.9)
           + ring("cring", HY_RING + 2.5, 1.5, -31.6, -29.7) + [k.box("spoke", -0.7, P - HY_RING, z0 + 0.3 + 0.06 * i, 0.7, P + HY_RING, z0 + 1.5 + 0.06 * i, rot=[0, 0, 60 * i], pivot=[0, P, z0])
                                                               for z0 in (-22.8, -31.6) for i in range(3)])
    k.bone("bores", "barrel_cluster", pivot=(0, P, HY_TIP), cubes=bores)
    k.bone("glow_spine", "barrel_cluster", pivot=(0, P, -22), cubes=tube_z(k, "spine", 1.9, 0, P, -30.6, root) + tube_z(k, "spinetip", 1.2, 0, P, -32.4, -30.6))
    k.bone("glow_barrels", "barrel_cluster", pivot=(0, P, -22), cubes=coils)
    k.bone("sensor", "body", pivot=(0, P + 8.6, z - 6), cubes=[k.box("scope", -1.7, P + 7.6, z - 8.6, 1.7, P + 10.2, z - 3.6)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 9, z - 8.6), cubes=[k.box("lens", -1.0, P + 8.3, z - 8.72, 1.0, P + 9.6, z - 8.6)])
    k.bone("muzzle_0", "barrel_cluster", pivot=(*circle[0], HY_TIP - 0.2))
    k.write("hyperion_array_turret", path, bounds=(6, 4), offset=(0, 1, 0))


# Reaper Marksman (0.6.5): axle height -> pivot_height 1.25, muzzle -> muzzle_length 3.2625, the vanes' hinges.
RP_P, RP_TIP, RP_HINGE = 20.0, -52.0, -43.0


def reaper(path):
    """Reaper Marksman (0.6.5, Mk3 of the Longshot, Large Turret Base; look approved by the user 2026-12-24 from
    build/design-refs/reaper_blockout.png): a very long, slim rifle between two blade arms, a skeleton stock behind it and a
    twin sensor head on top (scope and seeker eye). Four scythe-shaped steering vanes lie along the barrel, hinged near the
    muzzle (vane_0..3 up, down, right, left in the frame of `vanes`, which is turned 45 degrees): WeaponModel swings them
    open as it charges."""
    k = SizedKit(256)
    P, tip, hinge = RP_P, RP_TIP, RP_HINGE
    k.bone("root")
    fork, strips = k.octagon("turn", 12.5, 0, 1.8) + k.chamfer("pedestal", 8.5, 2.5, 1.8, 5.0), []
    for s in (-1, 1):  # a wide foot, a narrow blade leaning back to the axle, a cap round it
        def span(a, b): return sorted((s * a, s * b))
        (a0, a1), (r0, r1), (c0, c1), (g0, g1) = span(6.0, 8.6), span(8.6, 9.4), span(5.8, 8.8), span(9.4, 9.5)
        fork += [k.box("armfoot", a0, 1.9, -5.5, a1, 9.0, 5.5), k.box("arm", a0 + 0.06, 8.0, -4.0, a1 - 0.06, P + 2.6, 3.0, rot=[-7, 0, 0], pivot=[0, 8, 0]),
                 k.box("armcap", c0, P - 2.8, -3.2, c1, P + 2.8, 3.2), k.box("armrib", r0, 3.0, -2.2, r1, P - 4.0, 1.2, rot=[-4, 0, 0], pivot=[0, 3, 0])]
        strips.append(k.box("armglow", g0, 5.0, -0.9, g1, P - 6.0, -0.1, rot=[-4, 0, 0], pivot=[0, 3, 0]))
    k.bone("yaw_pivot", "root", cubes=fork)
    k.bone("glow_arms", "yaw_pivot", cubes=strips)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -9.8, 9.8, 3.4))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -3.8, P - 3.6, -11.0, 3.8, P + 3.6, 6.0), k.box("rcvtop", -2.6, P + 3.6, -13.0, 2.6, P + 4.8, 5.0),
        k.box("nose", -3.0, P - 2.5, -16.0, 3.0, P + 2.5, -11.0), k.box("nose", -2.3, P - 2.2, -20.0, 2.3, P + 2.2, -16.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("plate", -4.7, P - 2.4, -9.5, -3.8, P + 3.0, 3.5), k.box("plate", 3.8, P - 2.4, -9.5, 4.7, P + 3.0, 3.5)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -4.8, P + 0.8, -8.5, -4.7, P + 1.5, 2.5), k.box("gstrip", 4.7, P + 0.8, -8.5, 4.8, P + 1.5, 2.5)])
    k.bone("magazine", "body", pivot=(0, P - 3.6, -6), cubes=[k.box("mag", -2.2, P - 7.2, -9.2, 2.2, P - 3.4, -4.4, rot=[-8, 0, 0], pivot=[0, P - 3.6, -6])])
    k.bone("stock", "body", pivot=(0, P, 6), cubes=[
        k.box("stockrail", -1.5, P + 1.6, 6.0, 1.5, P + 3.4, 12.0), k.box("stockstrut", -1.3, P - 3.2, 5.8, 1.3, P - 1.6, 11.6, rot=[-10, 0, 0], pivot=[0, P - 2.4, 6]),
        k.box("butt", -1.9, P - 4.4, 11.4, 1.9, P + 4.0, 13.2)])
    k.bone("vent_l", "body", pivot=(-1.6, P + 4.8, 4.4), cubes=[k.box("vent", -2.4, P + 4.8, 2.3, -0.4, P + 5.3, 4.6)])
    k.bone("vent_r", "body", pivot=(1.6, P + 4.8, 4.4), cubes=[k.box("vent", 0.4, P + 4.8, 2.3, 2.4, P + 5.3, 4.6)])
    barrel = tube_z(k, "barrel", 1.7, 0, P, tip + 4.4, -20.0) + [
        k.box("rail", -0.8, P + 1.5, -41.0, 0.8, P + 2.9, -20.0), k.box("rail", -0.8, P - 2.9, -41.0, 0.8, P - 1.5, -20.0)]
    for z in (-25.0, -33.0): barrel += tube_z(k, "band", 2.5, 0, P, z - 1.4, z)
    k.bone("barrel_0", "body", pivot=(0, P, -20), cubes=barrel)
    k.bone("muzzle_brake", "barrel_0", pivot=(0, P, tip), cubes=tube_z(k, "hinge", 2.9, 0, P, hinge - 1.6, hinge + 2.4) + tube_z(k, "brake", 2.4, 0, P, tip, tip + 1.6)
           + tube_z(k, "brake", 2.4, 0, P, tip + 2.8, tip + 4.4) + tube_z(k, "brakecore", 1.5, 0, P, tip + 0.5, tip + 4.0))
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -30), cubes=[
        k.box("slit", x0, P - 0.4, z0, x1, P + 0.4, z1) for x0, x1 in ((-1.82, -1.72), (1.72, 1.82)) for z0, z1 in ((-32.8, -26.6), (-40.4, -34.6), (-24.8, -20.2))])
    k.bone("bore", "barrel_0", pivot=(0, P, tip), cubes=tube_z(k, "bore", 1.1, 0, P, tip - 0.3, tip + 0.2))
    k.bone("vanes", "barrel_0", pivot=(0, P, hinge), rotation=[0, 0, 45])
    for i, (dx, dy) in enumerate(((0, 1), (0, -1), (1, 0), (-1, 0))):
        s = dx + dy

        def blade(tag, r0, r1, z0, z1, w, bend):  # one segment of the scythe, bent outward round its front end
            a, b = sorted((r0 * s, r1 * s))
            rot, piv = ([s * bend, 0, 0], [0, P + r0 * s, z0]) if dy else ([0, s * bend, 0], [r0 * s, P, z0])
            return k.box(tag + ("" if dy else "x"), *((-w, P + a, z0, w, P + b, z1) if dy else (a, P - w, z0, b, P + w, z1)), rot=rot, pivot=piv)
        k.bone(f"vane_{i}", "vanes", pivot=(dx * 2.8, P + dy * 2.8, hinge), cubes=[
            blade("vane", 2.8, 5.6, hinge - 1.0, hinge + 6.4, 0.5, 4), blade("vane", 3.3, 5.7, hinge + 5.8, hinge + 12.0, 0.42, 11), blade("vane", 4.4, 6.0, hinge + 11.4, hinge + 17.0, 0.34, 20)])
        k.bone(f"glow_vane_{i}", f"vane_{i}", pivot=(dx * 2.8, P + dy * 2.8, hinge), cubes=[
            blade("vedge", 5.6, 5.95, hinge - 0.6, hinge + 6.2, 0.2, 4), blade("vedge", 5.7, 6.05, hinge + 6.0, hinge + 11.8, 0.2, 11), blade("vedge", 6.0, 6.3, hinge + 11.6, hinge + 16.4, 0.16, 20)])
    k.bone("sensor", "body", pivot=(0, P + 7, -3), cubes=[k.box("scopemount", -2.0, P + 4.8, -5.0, 2.0, P + 5.8, 2.0)] + tube_z(k, "scope", 1.8, -1.7, P + 7.7, -10.0, 4.0)
           + tube_z(k, "hood", 2.2, -1.7, P + 7.7, -12.4, -10.0) + [k.box("pod", 0.6, P + 5.8, -7.6, 4.8, P + 9.8, 0.6), k.box("podhood", 0.3, P + 5.5, -9.0, 5.1, P + 10.1, -7.6)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 7.7, -12.4), cubes=tube_z(k, "lens", 1.5, -1.7, P + 7.7, -12.7, -12.3) + [k.box("eye", 1.2, P + 6.4, -9.12, 4.2, P + 9.2, -9.0)])
    k.bone("eject_0", "body", pivot=(4.8, P + 0.5, -2.0))
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, tip - 0.2))
    k.write("reaper_turret", path, bounds=(7, 5), offset=(0, 1, 0))


# Plasma Cannon v2 (user 2026-10-10 06:28, reference: Kromlech "Battle Tank Turret: Plasma Cannon"): a big armoured tank
# turret. The hull only turns (yaw); the barrel pitches on a mantlet at the hull's front. plasma_cannon.json pivot_height =
# PC_P / 16 (the server aims from the turning axis at that height), muzzle_length = -PC_TIP / 16.
PC_P, PC_MANTLET, PC_TIP = 11.5, -10.0, -34.3


def plasma_cannon(path):
    """Plasma Cannon for the Large Turret Base: a tall armoured hull (user 06:38: it looked flat) standing on a raised
    turret ring (stepped glacis, riveted side skirts, a rear bustle with vent flaps, a domed hatch, glowing coil tubes on the
    rear deck, the sensor up front) and, on a round mantlet, a thick coil barrel: dark ribs over a glowing core (glow_coils;
    the client turns the model glow green while it charges), a heavy cap with one dark round muzzle. muzzle_0 = the cap's
    face."""
    k = Kit(256)
    P = PC_P
    k.bone("root")
    hull = k.octagon("turn", 12, 0, 1.6) + k.chamfer("ring", 10, 2.5, 1.6, 5.0) + [
        k.box("hull", -11, 5, -9, 11, 13, 14), k.box("hullup", -9.5, 13, -7, 9.5, 18, 13),
        k.box("glacis", -10, 5, -11.5, 10, 11, -9), k.box("glacisup", -9.5, 11, -9, 9.5, 13, -7),
        k.box("bustle", -8, 8, 14, 8, 16, 18)]
    k.bone("yaw_pivot", "root", cubes=hull)
    k.bone("hull_plates", "yaw_pivot", pivot=(0, 12, 0), cubes=[
        k.box("skirt", -11.8, 6.5, -7, -11, 13, 12), k.box("skirt", 11, 6.5, -7, 11.8, 13, 12),
        k.box("cheek", -10.4, 13, -6, -9.5, 17, 10), k.box("cheek", 9.5, 13, -6, 10.4, 17, 10),
        k.box("deck", -7.5, 18, 6, 7.5, 18.7, 12.5), k.box("brow", -8.5, 17, -8, 8.5, 18, -7)])
    rivets = [k.box("rivet", x - 0.3, 13, z - 0.3, x + 0.3, 13.5, z + 0.3) for x in (-11.4, 11.4) for z in (-5, -1, 3, 7, 11)]
    rivets += [k.box("rivet", x - 0.3, 11, -10.6, x + 0.3, 11.5, -10.0) for x in (-8, -4, 0, 4, 8)]
    rivets += [k.box("rivet", x - 0.3, 16, 17.0, x + 0.3, 16.5, 17.6) for x in (-7.2, 7.2)]
    k.bone("rivets", "yaw_pivot", pivot=(0, 12, 0), cubes=rivets)
    k.bone("dome", "yaw_pivot", pivot=(0, 18.5, 0), cubes=k.octagon("dome", 4.5, 18, 19.7) + k.octagon("cupola", 2.6, 19.7, 20.9))
    glow = [k.box("slit", -11.85, 9, -5, -11.75, 9.8, 10), k.box("slit", 11.75, 9, -5, 11.85, 9.8, 10)]
    glow += k.ring8("domeglow", 4.55, 18.6, 19.1, 0.1) + k.faces4("ringglow", 10, 3.0, 3.6, 8.0, 0.1)
    for cz in (8.3, 10.7):
        glow += k.rod_x("rearcoil", 19.4, cz, -6.5, -1.5, 1.6) + k.rod_x("rearcoil", 19.4, cz, 1.5, 6.5, 1.6)
    k.bone("glow_strips", "yaw_pivot", pivot=(0, 12, 0), cubes=glow)
    k.bone("vent_l", "yaw_pivot", pivot=(-4, 16, 16), cubes=[k.box("vent", -7, 16, 14.5, -1, 16.6, 17.5)])
    k.bone("vent_r", "yaw_pivot", pivot=(4, 16, 16), cubes=[k.box("vent", 1, 16, 14.5, 7, 16.6, 17.5)])
    k.bone("sensor", "yaw_pivot", pivot=(-6, 19, -5), cubes=[k.box("scope", -7.4, 18, -6.5, -4.6, 19.9, -3.5)])
    k.bone("glow_lens", "sensor", pivot=(-6, 18.95, -6.55), cubes=[k.box("lens", -7, 18.4, -6.55, -5, 19.5, -6.5)])
    # The barrel turns about the mantlet, not the hull's centre, so the long hull never tips into the base.
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, PC_MANTLET))
    k.bone("body", "pitch_pivot", pivot=(0, P, PC_MANTLET), cubes=octagon_z(k, "mantlet", 5.2, P, -13.0, -8.0) + [
        k.box("mantletplate", -6.5, P - 4.5, -12.2, 6.5, P + 4.5, -11.4)])
    k.bone("barrel_0", "body", pivot=(0, P, -13.0), cubes=octagon_z(k, "core", 2.8, P, -30.0, -13.0)
           + octagon_z(k, "collar", 4.9, P, -30.6, -29.2) + octagon_z(k, "cap", 5.4, P, PC_TIP, -30.6)
           + [k.box("spine", -1.0, P + 4.7, -29.0, 1.0, P + 5.6, -13.5)])
    ribs = []
    for i in range(9):
        z = -28.6 + i * 1.7
        ribs += octagon_z(k, "rib", 4.6, P, z, z + 0.7)
    k.bone("coils", "barrel_0", pivot=(0, P, -21.0), cubes=ribs)
    k.bone("glow_coils", "coils", pivot=(0, P, -21.0), cubes=octagon_z(k, "coilglow", 4.1, P, -29.0, -13.6))
    # One round muzzle (user 06:35: two slots looked odd): a dark octagon in the cap's face, a lip of cap around it.
    k.bone("bore", "barrel_0", pivot=(0, P, PC_TIP), cubes=octagon_z(k, "bore", 3.0, P, PC_TIP - 0.05, PC_TIP + 0.05))
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, PC_TIP - 0.3))
    # Mk2 (0.6.3): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays. What
    # throws the crowd together shows: four magnet claws round the muzzle (inside its length), two field coils over the
    # ribs, a plasma tank on each flank of the hull, a hazard band on the cap.
    claws = [k.box("mk2claw", -1.3, P + 4.6, PC_TIP + 0.4, 1.3, P + 7.4, PC_TIP + 7.6, rot=[0, 0, 45 + 90 * i], pivot=[0, P, PC_TIP]) for i in range(4)]
    claws += [k.box("mk2clawtip", -0.9, P + 3.7, PC_TIP - 1.4, 0.9, P + 6.5, PC_TIP + 0.4, rot=[0, 0, 45 + 90 * i], pivot=[0, P, PC_TIP]) for i in range(4)]
    k.bone("mk2_claws", "barrel_0", pivot=(0, P, PC_TIP), cubes=claws)
    k.bone("mk2_coils", "barrel_0", pivot=(0, P, -21.0), cubes=octagon_z(k, "mk2coil", 5.9, P, -25.9, -23.7) + octagon_z(k, "mk2coil2", 5.95, P, -18.3, -16.1))
    tanks, bands = [], []
    for s in (-1, 1):
        tanks += tube_z(k, "mk2tank", 2.5, s * 13.4, 11.2, -4.0, 9.0) + tube_z(k, "mk2tankcap", 1.7, s * 13.4, 11.2, -5.2, -4.0)
        bands += tube_z(k, "mk2tankglow", 2.62, s * 13.4, 11.2, 0.6, 1.6) + tube_z(k, "mk2tankglow", 2.62, s * 13.4, 11.2, 4.0, 5.0)
    k.bone("mk2_tanks", "yaw_pivot", pivot=(0, 11, 2), cubes=tanks)
    k.bone("glow_mk2_tanks", "mk2_tanks", pivot=(0, 11, 2), cubes=bands)
    k.bone("mk2_stripe", "barrel_0", pivot=(0, P, -32), cubes=octagon_z(k, "mk2band", 5.55, P, -32.9, -31.4))
    k.write("plasma_cannon_turret", path, bounds=(4, 3), offset=(0, 1, 0))


# Supernova Cannon (0.6.3, Mk3 of the Plasma Cannon). supernova_cannon.json: pivot_height = SN_P / 16, muzzle_length = -SN_ORB / 16.
SN_P, SN_TIP, SN_ORB = 27.0, -48.0, -30.0


def supernova_cannon(path):
    """Supernova Cannon for the Fortress Turret Base (spec 2026-12-24; the look is mine, not yet approved by the user): no
    barrel but an open jaw: four heavy prongs reach out of a reactor breech and close in at the tip, and a captive plasma sun
    hangs between them in the open (glow_orb: the clips let it go with a shot and grow it again). Three gyro rings turn
    round the prongs (gyro_0..2: WeaponModel turns them, faster as it charges), two tall towers carry it, four heat sinks fan out behind. muzzle_0 = the sun: the shot is that sun."""
    k = SizedKit(256)
    P, orb = SN_P, SN_ORB

    def ring(tag, r, thick, z0, z1):  # eight bars round the Z axis: a ring to see through
        side = 2 * r * TAN22
        return [k.box(tag, -side / 2, P + r - thick, z0 - 0.06 * (i % 2), side / 2, P + r, z1 - 0.06 * (i % 2), rot=[0, 0, 45 * i], pivot=[0, P, z0]) for i in range(8)]

    def spokes(tag, x0, y0, z0, x1, y1, z1, turn=45, n=4):  # the same box round the Z axis
        return [k.box(tag, x0, y0, z0 - 0.06 * i, x1, y1, z1 - 0.06 * i, rot=[0, 0, turn + 360 / n * i], pivot=[0, P, z0]) for i in range(n)]

    k.bone("root")
    towers = k.octagon("turn", 19.5, 0, 2.2) + k.octagon("pedestal", 14.5, 2.2, 5.2)
    plates, strips, hubs = [], [], []
    for s in (-1, 1):
        def span(a, b): return sorted((s * a, s * b))
        (a0, a1), (b0, b1), (c0, c1), (g0, g1) = span(17.2, 21.6), span(11.0, 17.2), span(21.6, 22.8), span(22.8, 22.9)
        towers += [k.box("tower", a0, 1.8, -6.6, a1, P + 3.2, 6.6), k.box("towercap", a0 + 0.4, P + 3.2, -4.8, a1 - 0.4, P + 5.6, 4.8),
                   k.box("towerfoot", b0, 2.4, -6.0, b1, 7.4, 6.0), k.box("buttress", a0 + 0.6, 1.9, 6.6, a1 - 0.6, P - 9.0, 10.6),
                   k.box("buttress", a0 + 0.6, 1.9, -10.6, a1 - 0.6, P - 9.0, -6.6)]
        plates += [k.box("plate", c0, 4.2, -5.0, c1, P - 7.4, -1.4), k.box("plate", c0, 4.2, 1.4, c1, P - 7.4, 5.0)]
        strips += [k.box("towerglow", c0 + 0.25, 5.4, -0.8, c1 - 0.25, P - 8.4, 0.8)]
        hubs += k.rod_x("hub", P, 0, *span(9.0, 17.2), 8.6) + k.rod_x("hubcap", P, 0, *span(21.6, 23.4), 7.4)
        strips += k.rod_x("hubglow", P, 0, *span(23.4, 23.55), 4.0)
    k.bone("yaw_pivot", "root", cubes=towers)
    k.bone("plates", "yaw_pivot", pivot=(0, 12, 0), cubes=plates)
    k.bone("glow_strips", "yaw_pivot", pivot=(0, 12, 0), cubes=strips)
    k.bone("glow_deck", "yaw_pivot", pivot=(0, 4, 0), cubes=k.ring8("deckglow", 14.5, 3.4, 4.2, 0.12, width=8))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("axle", "pitch_pivot", pivot=(0, P, 0), cubes=hubs)
    # Reactor breech: a drum, its lit throat facing the jaw, a collar the prongs grow from.
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=tube_z(k, "drum", 9.6, 0, P, -4.0, 9.0) + tube_z(k, "drumback", 7.6, 0, P, 9.0, 13.0)
           + tube_z(k, "collar", 11.4, 0, P, -7.6, -4.0))
    k.bone("drum_ribs", "body", pivot=(0, P, 3), cubes=ring("drumrib", 10.6, 1.2, -1.4, 0.2) + ring("drumrib", 10.6, 1.2, 2.6, 4.2) + ring("drumrib", 10.6, 1.2, 6.4, 8.0))
    k.bone("glow_drum", "body", pivot=(0, P, 3), cubes=tube_z(k, "drumglow", 9.75, 0, P, 0.8, 2.0) + tube_z(k, "drumglow", 9.75, 0, P, 4.8, 5.8))
    k.bone("throat", "body", pivot=(0, P, -7.6), cubes=tube_z(k, "throat", 6.6, 0, P, -8.2, -7.6))
    k.bone("glow_throat", "body", pivot=(0, P, -8), cubes=tube_z(k, "throatglow", 4.8, 0, P, -8.6, -8.2) + tube_z(k, "lance", 1.3, 0, P, orb + 7.6, -8.6))
    k.bone("rear_bore", "body", pivot=(0, P, 13), cubes=tube_z(k, "rearhole", 5.4, 0, P, 13.0, 13.4))
    k.bone("glow_rear", "body", pivot=(0, P, 13.4), cubes=tube_z(k, "rearglow", 3.6, 0, P, 13.4, 13.8))
    # The jaw: each prong in three steps, thick at the root, leaning in towards the tip.
    k.bone("prongs", "body", pivot=(0, P, -8), cubes=spokes("prong", -2.4, P + 8.6, -27.0, 2.4, P + 12.8, -5.0) + spokes("prongb", -2.0, P + 9.2, -39.0, 2.0, P + 12.4, -26.0))
    k.bone("claws", "body", pivot=(0, P, -40), cubes=spokes("claw", -1.8, P + 6.4, -44.4, 1.8, P + 11.6, -38.6) + spokes("clawtip", -1.3, P + 3.8, SN_TIP, 1.3, P + 8.8, -43.6))
    k.bone("prong_armor", "body", pivot=(0, P, -16), cubes=spokes("prongplate", -1.7, P + 12.8, -21.0, 1.7, P + 13.5, -9.0))
    k.bone("glow_prongs", "body", pivot=(0, P, -20), cubes=spokes("pronglight", -0.6, P + 8.3, -37.4, 0.6, P + 9.4, -9.4) + spokes("clawlight", -0.5, P + 5.9, -43.2, 0.5, P + 6.6, -39.4))
    for i, (z, r) in enumerate(((-14.0, 15.6), (-24.4, 15.6), (-34.8, 15.2))):
        k.bone(f"gyro_{i}", "body", pivot=(0, P, z), cubes=ring("gyro", r, 1.5, z - 1.5, z + 1.5) + [
            k.box("lug", -1.6, P + r, z - 1.0, 1.6, P + r + 0.9, z + 1.0, rot=[0, 0, 90 * j], pivot=[0, P, z]) for j in range(4)])
        k.bone(f"glow_gyro_{i}", f"gyro_{i}", pivot=(0, P, z), cubes=ring("gyroglow", r - 0.35, 0.8, z - 1.72, z - 1.5) + ring("gyroglow", r - 0.35, 0.8, z + 1.5, z + 1.72))
    k.bone("glow_orb", "body", pivot=(0, P, orb), cubes=tube_z(k, "sun", 7.0, 0, P, orb - 2.6, orb + 2.6) + tube_z(k, "sun", 6.0, 0, P, orb - 4.9, orb + 4.9)
           + tube_z(k, "sun", 4.2, 0, P, orb - 6.4, orb + 6.4) + tube_z(k, "sun", 2.2, 0, P, orb - 7.2, orb + 7.2))
    for name, s in (("vent_l", -1), ("vent_r", 1)):
        fins, hot = [], []
        for i, angle in enumerate((22, 52)):
            turn, high = [0, 0, -s * (90 - angle)], P + 16.6 - 0.8 * i
            fins.append(k.box("sink", -2.0, P + 7.0, 9.2 + 0.06 * i, 2.0, high, 11.4 + 0.06 * i, rot=turn, pivot=[0, P, 9]))
            hot.append(k.box("sinkglow", -0.45, P + 8.6, 9.06 + 0.06 * i, 0.45, high - 1.0, 11.54 + 0.06 * i, rot=turn, pivot=[0, P, 9]))
        k.bone(name, "body", pivot=(s * 5, P + 4, 10), cubes=fins)
        k.bone("glow_" + name, name, pivot=(s * 5, P + 4, 10), cubes=hot)
    k.bone("sensor", "body", pivot=(0, P + 11.6, 0), cubes=[k.box("scope", -2.0, P + 10.6, -2.6, 2.0, P + 14.0, 5.0)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 12.4, -2.6), cubes=[k.box("lens", -1.2, P + 11.5, -2.74, 1.2, P + 13.2, -2.6)])
    k.bone("muzzle_0", "body", pivot=(0, P, orb))
    k.write("supernova_cannon_turret", path, bounds=(8, 6), offset=(0, 1.5, 0))


# --- early game (PLAN "Turret early game", Tampilan): rustic, wood / stone / iron / rope / leather, no glow, no sensor ---

def rustic_yoke(k):
    """yoke() for the early line: the same pivot (painted wood) with an iron strap and two rivets round each arm."""
    yoke(k)
    straps, rivets = [], []
    for side in (-1, 1):
        x0, x1 = sorted((side * 4.85, side * 7.25))
        straps.append(k.box("armstrap", x0, 3.6, -2.75, x1, 4.4, 2.75))
        r0, r1 = sorted((side * 7.25, side * 7.5))
        rivets += [k.box("yrivet", r0, 3.75, z - 0.25, r1, 4.25, z + 0.25) for z in (-1.8, 1.8)]
    k.bone("yoke_iron", "yaw_pivot", pivot=(0, 4.0, 0), cubes=straps)
    k.bone("yoke_rivets", "yoke_iron", pivot=(0, 4.0, 0), cubes=rivets)


def cobblestone_turret(path):
    """Cobblestone Turret: a short, wide spring cannon on a wooden pivot. A stave barrel bound with iron hoops lies in a
    wooden cradle with a cobblestone loaded in its mouth; behind it a coil spring runs over two guide rods to an iron
    back plate. The fire clip kicks the barrel back, squeezing the spring, and the stone is gone until it reloads.
    muzzle_0 = the mouth (cobblestone.json muzzle_length 0.8625 = 13.8 px)."""
    k = Kit(128)
    rustic_yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("bed", -4.4, 3.0, -5.6, 4.4, 4.2, 6.6),
        k.box("cheek", -4.6, 4.2, -4.4, -3.6, 9.8, 1.4), k.box("cheek", 3.6, 4.2, -4.4, 4.6, 9.8, 1.4)])
    k.bone("body_iron", "body", pivot=(0, P, 0), cubes=[
        k.box("backplate", -3.4, P - 3.4, 5.4, 3.4, P + 3.4, 6.4),
        k.box("guide", -3.5, 4.2, 1.4, -2.9, 4.8, 5.4), k.box("guide", 2.9, 4.2, 1.4, 3.5, 4.8, 5.4),
        k.box("bedstrap", -4.6, 2.8, -5.4, 4.6, 4.4, -4.6), k.box("bedstrap", -4.6, 2.8, 3.0, 4.6, 4.4, 3.8)])
    k.bone("body_rivets", "body_iron", pivot=(0, P, 0), cubes=[
        k.box("crivet", x0, y, z, x0 + 0.3, y + 0.6, z + 0.6) for x0 in (-4.9, 4.6) for y in (4.8, 8.6) for z in (-3.6, -0.4)])
    # The spring squeezes towards the back plate: its pivot sits on the plate.
    k.bone("spring", "body", pivot=(0, P, 5.4), cubes=k.rod_z("coil", 0, P, 0.9, 5.4, 4.8, 3.6))
    k.bone("barrel_0", "body", pivot=(0, P, 0), cubes=k.rod_z("stave", 0, P, -12.0, 0.0, 7.0, 5.0))
    k.bone("barrel_iron", "barrel_0", pivot=(0, P, -6.0), cubes=k.rod_z("hoop", 0, P, -6.2, -5.3, 7.6, 5.6)
           + k.rod_z("hoop", 0, P, -9.2, -8.3, 7.6, 5.6) + k.rod_z("lip", 0, P, -13.4, -12.0, 8.6, 6.6)
           + [k.box("breech", -2.8, P - 2.8, 0.0, 2.8, P + 2.8, 0.9)])
    rivets = []
    for z in (-5.75, -8.75):
        rivets += [k.box("hrivet", -0.3, P + 3.8, z - 0.3, 0.3, P + 4.1, z + 0.3),
                   k.box("hrivetx", -4.1, P - 0.3, z - 0.3, -3.8, P + 0.3, z + 0.3), k.box("hrivetx", 3.8, P - 0.3, z - 0.3, 4.1, P + 0.3, z + 0.3)]
    k.bone("barrel_rivets", "barrel_iron", pivot=(0, P, -6.0), cubes=rivets)
    k.bone("bore", "barrel_0", pivot=(0, P, -13.4), cubes=[k.box("bore", -2.9, P - 2.9, -13.45, 2.9, P + 2.9, -13.4)])
    k.bone("stone_load", "barrel_0", pivot=(0, P, -12.6), cubes=[
        k.box("pebble", -2.0, P - 1.7, -13.7, 2.0, P + 1.6, -11.6), k.box("pebblev", -1.5, P - 2.1, -13.6, 1.5, P + 2.1, -11.7)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -13.8))
    k.write("cobblestone_turret", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def snowball_repeater(path):
    """Snowball Repeater: a crank gun. A wooden gearbox with a snow hopper on top turns a drum of four iron barrels (2x2
    with square plates, so a quarter turn looks the same: the fire clip turns it 90 degrees a shot, which reads as steady
    turning while it fires), cranked by a handle at the back through a gear on its flank. muzzle_0 = the upper right
    barrel's tip, where a barrel always stands when a shot leaves (snowball.json muzzle_length 1.0125 = 16.2 px)."""
    k = Kit(128)
    rustic_yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[k.box("gearbox", -3.8, 3.4, -2.0, 3.8, 10.2, 5.6)])
    k.bone("body_iron", "body", pivot=(0, P, 0), cubes=[
        k.box("gbstrap", -4.0, 3.2, 0.4, 4.0, 10.4, 1.2), k.box("gbstrap", -4.0, 3.2, 3.6, 4.0, 10.4, 4.4),
        k.box("bearing", -2.6, P - 2.6, -2.6, 2.6, P + 2.6, -2.0)])
    k.bone("hopper", "body", pivot=(0, 10.2, 1.8), cubes=[
        k.box("neck", -1.8, 10.2, 0.0, 1.8, 11.2, 3.6), k.box("funnel", -2.8, 11.2, -0.8, 2.8, 12.2, 4.4),
        k.box("bowl", -3.6, 12.2, -1.6, 3.6, 14.2, 5.2),
        k.box("rimx", -3.6, 14.2, -1.6, 3.6, 15.0, -1.0), k.box("rimx", -3.6, 14.2, 4.6, 3.6, 15.0, 5.2),
        k.box("rimz", -3.6, 14.2, -1.0, -3.0, 15.0, 4.6), k.box("rimz", 3.0, 14.2, -1.0, 3.6, 15.0, 4.6)])
    k.bone("hopper_iron", "hopper", pivot=(0, 13.2, 1.8), cubes=[k.box("hband", -3.8, 12.8, -1.8, 3.8, 13.6, 5.4)])
    k.bone("snow", "hopper", pivot=(0, 14.2, 1.8), cubes=[
        k.box("snowfill", -3.0, 14.2, -1.0, 3.0, 14.8, 4.6), k.box("heap", -2.0, 14.8, 0.0, 2.0, 15.5, 3.6),
        k.box("heaptop", -1.0, 15.5, 0.8, 1.0, 16.0, 2.8)])
    # The drum turns about the bore axis (fire clip); everything on it is 4-fold symmetric.
    k.bone("drum", "body", pivot=(0, P, -4.6), cubes=k.rod_z("drum", 0, P, -7.0, -2.6, 7.6, 5.6))
    k.bone("drum_iron", "drum", pivot=(0, P, -4.6), cubes=k.rod_z("dhoop", 0, P, -6.6, -5.8, 8.0, 6.0)
           + k.rod_z("dhoop", 0, P, -3.8, -3.0, 8.0, 6.0) + [
               k.box("clamp", -3.4, P - 3.4, -11.0, 3.4, P + 3.4, -10.2), k.box("clamp2", -3.2, P - 3.2, -14.8, 3.2, P + 3.2, -14.0)])
    tubes = [(sx * 1.9, P + sy * 1.9) for sx in (-1, 1) for sy in (-1, 1)]
    k.bone("barrel_0", "drum", pivot=(0, P, -7.0), cubes=[c for x, y in tubes for c in k.rod_z("sbarrel", x, y, -16.0, -7.0, 2.4, 1.6)])
    k.bone("bores", "barrel_0", pivot=(0, P, -16.0), cubes=[k.box("sbore", x - 0.6, y - 0.6, -16.05, x + 0.6, y + 0.6, -16.0) for x, y in tubes])
    gy, gz = P + 1.0, 3.6
    k.bone("gear", "body", pivot=(4.3, gy, gz), cubes=[
        k.box("gear", 4.0, gy - 1.7, gz - 1.7, 4.6, gy + 1.7, gz + 1.7),
        k.box("gear", 4.0, gy - 1.7, gz - 1.7, 4.6, gy + 1.7, gz + 1.7, rot=[45, 0, 0], pivot=[4.3, gy, gz])])
    k.bone("crank", "body", pivot=(0, P, 5.6), cubes=[
        k.box("crankhub", -1.0, P - 1.0, 5.6, 1.0, P + 1.0, 6.6), k.box("crankarm", -0.5, P - 0.5, 6.6, 0.5, P + 4.0, 7.4)])
    k.bone("crank_handle", "crank", pivot=(0, P + 3.6, 7.4), cubes=[k.box("handle", -0.7, P + 2.9, 7.4, 0.7, P + 4.3, 9.8)])
    k.bone("muzzle_0", "body", pivot=(-1.9, P + 1.9, -16.2))
    k.write("snowball_repeater", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


def potato_shotgun(path):
    """Potato Shotgun, a spud gun: a fat iron pipe strapped with leather to a wooden fore-stock, a riveted pressure tank
    behind it and a hand pump standing on the tank (the fire clip pumps it down and up). One muzzle_0 for all the pellets
    (potato.json muzzle_length 1.20625 = 19.3 px)."""
    k = Kit(128)
    rustic_yoke(k)
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[k.box("forestock", -2.2, 3.0, -13.0, 2.2, 4.8, -3.6)])
    k.bone("tank", "body", pivot=(0, P, 1.5), cubes=k.rod_z("tank", 0, P, -3.0, 6.0, 8.6, 6.6)
           + k.rod_z("tankcap", 0, P, 6.0, 6.8, 6.4, 4.4) + k.rod_z("reducer", 0, P, -3.8, -3.0, 6.8, 5.0))
    rivets = []
    for z in (-2.3, 5.3):
        rivets += [k.box("trivet", -0.35, P + 4.3, z - 0.35, 0.35, P + 4.6, z + 0.35),
                   k.box("trivetx", -4.6, P - 0.35, z - 0.35, -4.3, P + 0.35, z + 0.35), k.box("trivetx", 4.3, P - 0.35, z - 0.35, 4.6, P + 0.35, z + 0.35)]
    k.bone("tank_rivets", "tank", pivot=(0, P, 1.5), cubes=rivets)
    k.bone("straps", "body", pivot=(0, P, 0), cubes=k.rod_z("tstrap", 0, P, 0.2, 1.0, 9.0, 7.0) + [
        k.box("pstrap", -2.9, 2.8, -8.4, 2.9, 9.9, -7.6), k.box("pstrap", -2.9, 2.8, -14.6, 2.9, 9.9, -13.8)])
    k.bone("pump_barrel", "body", pivot=(0, P + 6.5, 3.6), cubes=[
        k.box("pumptube", -1.1, P + 4.0, 2.5, 1.1, P + 9.0, 4.7), k.box("pumptubev", -0.75, P + 4.0, 2.15, 0.75, P + 9.0, 5.05),
        k.box("pumpcap", -1.4, P + 9.0, 2.2, 1.4, P + 9.6, 5.0)])
    # The plunger: it drops into the tube on each shot (fire clip).
    k.bone("pump", "body", pivot=(0, P + 9.6, 3.6), cubes=[k.box("plunger", -0.35, P + 9.6, 3.25, 0.35, P + 12.0, 3.95)])
    k.bone("pump_handle", "pump", pivot=(0, P + 12.4, 3.6), cubes=[k.box("tbar", -3.0, P + 12.0, 3.0, 3.0, P + 12.9, 4.2)])
    k.bone("pump_grips", "pump_handle", pivot=(0, P + 12.4, 3.6), cubes=[
        k.box("grip", -3.2, P + 11.9, 2.9, -2.0, P + 13.0, 4.3), k.box("grip", 2.0, P + 11.9, 2.9, 3.2, P + 13.0, 4.3)])
    k.bone("barrel_0", "body", pivot=(0, P, -3.8), cubes=k.rod_z("pipe", 0, P, -18.0, -3.8, 5.4, 4.0)
           + k.rod_z("coupling", 0, P, -11.0, -9.6, 6.4, 5.0) + k.rod_z("mouth", 0, P, -19.0, -17.4, 6.6, 5.2))
    k.bone("bore", "barrel_0", pivot=(0, P, -19.0), cubes=[k.box("bore", -2.1, P - 2.1, -19.05, 2.1, P + 2.1, -19.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -19.3))
    k.write("potato_shotgun", path, bounds=(3, 2.5), offset=(0, 0.5, 0))


# Arrow Launcher: the arrow tips sit at the JSON muzzle (arrow_launcher.json pivot_height 0.4375 = P / 16, muzzle_length
# 1.5875 = -AL_TIP / 16; kept as they are, its min-range reach margin is thin). muzzle_0..5 = AL_ARROWS, top row first.
AL_TIP = -25.4
AL_ARROWS = [(x, P + y) for y in (1.3, -1.3) for x in (-2.4, 0.0, 2.4)]
# Hwacha box (user 2026-10-23: the ballista read as a crossbow aimed level): half width, half height, front and back z.
# Every point of it is further than 6 px from the axle, so it clears the yoke arms over the whole pitch range.
AL_BOX = (6.0, 5.2, -20.0, -8.0)
# Bow (per side, geo +X shown) on the box's back corners: the arm swept back AL_SWEEP degrees from its root, the string
# from its tip to the slider's lug (AL_LUG), all behind the box. The fire clip straightens the strings (keyframe -string
# angle) and slides the slider forward.
AL_ROOT, AL_ARM, AL_SWEEP, AL_LUG = (6.0, -8.6), 4.5, 25.0, (5.0, -4.7)
# Cart wheels on the yaw pivot, round the axle: inside the bow and string's sweep (both stay over 5.5 px from the axle).
AL_WHEEL_X, AL_WHEEL_R = (7.7, 8.9), 5.0


def al_string():
    """Bow tip, string length and string angle (degrees, geo +X side)."""
    tip = (AL_ROOT[0] + AL_ARM * math.cos(math.radians(AL_SWEEP)), AL_ROOT[1] + AL_ARM * math.sin(math.radians(AL_SWEEP)))
    dx, dz = AL_LUG[0] - tip[0], AL_LUG[1] - tip[1]
    return tip, math.hypot(dx, dz), math.degrees(math.atan2(dz, -dx))


def arrow_launcher(path):
    """Arrow Launcher, a hwacha (user 2026-10-23): a wooden box with a grid of 20 arrow holes in its face, six of them
    loaded (2 rows of 3, tips out), on a two-wheeled cart with pull shafts. A small bow on the box's back corners is drawn
    by two strings to a slider behind the arrows; a windlass with rope sits on the stock. The code keeps it pitched 40-85
    degrees up, so it never looks level. Fire clip: the strings snap straight, the slider jumps forward, the rack
    empties, the windlass winds it back and six new arrows slide in from behind. muzzle_0..5 = the arrow tips (AL_TIP)."""
    k = Kit(128)
    rustic_yoke(k)
    wx0, wx1 = AL_WHEEL_X
    R, a, at = AL_WHEEL_R, 2 * AL_WHEEL_R * TAN22, 2 * (AL_WHEEL_R + 0.35) * TAN22
    wheels, tyres = [], []
    for side in (-1, 1):
        x0, x1 = sorted((side * wx0, side * wx1))
        for i in range(8):
            spin = dict(rot=[45 * i, 0, 0], pivot=[x0, P, 0])
            wheels.append(k.box("rim", x0, P + R - 1.0, -a / 2, x1, P + R, a / 2, **spin))
            tyres.append(k.box("tyre", x0 + 0.15, P + R, -at / 2, x1 - 0.15, P + R + 0.35, at / 2, **spin))
        wheels += [k.box("wspoke", x0 + 0.3, P - R + 0.6, -0.4, x1 - 0.3, P + R - 0.6, 0.4, rot=[45 * i, 0, 0], pivot=[x0, P, 0])
                   for i in range(4)]
        tyres += k.rod_x("hub", P, 0, *sorted((side * 7.0, side * 9.6)), 2.0)
    k.bone("wheels", "yaw_pivot", pivot=(0, P, 0), cubes=wheels)
    k.bone("wheel_iron", "wheels", pivot=(0, P, 0), cubes=tyres)
    k.bone("shafts", "yaw_pivot", pivot=(0, 2.0, 3.4), cubes=[
        k.box("pole", x0, 1.6, 3.4, x0 + 0.8, 2.4, 7.6) for x0 in (-4.4, 3.6)])
    bx, by, z0, z1 = AL_BOX
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("stock", -4.4, P - 3.0, -3.0, 4.4, P + 2.0, 2.5), k.box("trough", -4.4, P - 3.4, z1 - 0.4, 4.4, P - 2.6, -3.0),
        k.box("rail", -4.4, P - 2.6, z1 - 0.4, -3.6, P - 1.6, -3.0), k.box("rail", 3.6, P - 2.6, z1 - 0.4, 4.4, P - 1.6, -3.0),
        k.box("post", -3.8, P + 2.0, 0.6, -3.0, P + 4.4, 2.0), k.box("post", 3.0, P + 2.0, 0.6, 3.8, P + 4.4, 2.0)])
    k.bone("barrel_0", "body", pivot=(0, P, (z0 + z1) / 2), cubes=[  # the box the arrows leave from, open at the back
        k.box("lid", -bx, P + by - 0.8, z0 + 1.0, bx, P + by, z1), k.box("floor", -bx, P - by, z0 + 1.0, bx, P - by + 0.8, z1),
        k.box("wall", -bx, P - by + 0.8, z0 + 1.0, -bx + 0.8, P + by - 0.8, z1), k.box("wall", bx - 0.8, P - by + 0.8, z0 + 1.0, bx, P + by - 0.8, z1)])
    k.bone("box_face", "barrel_0", pivot=(0, P, z0), cubes=[k.box("face", -bx, P - by, z0, bx, P + by, z0 + 1.0)])
    k.bone("holes", "box_face", pivot=(0, P, z0), cubes=[
        k.box("hole", x - 0.7, P + y - 0.7, z0 - 0.05, x + 0.7, P + y + 0.7, z0) for y in (-3.9, -1.3, 1.3, 3.9) for x in (-4.8, -2.4, 0.0, 2.4, 4.8)])
    iron = [k.box("bowmount", x0, P - 1.0, AL_ROOT[1] - 0.8, x0 + 0.6, P + 1.0, AL_ROOT[1] + 0.8) for x0 in (-bx - 0.6, bx)]
    for zb in (z0 + 2.4, z1 - 3.0):  # bands round the box
        iron += [k.box("bandtop", -bx - 0.2, P + by, zb, bx + 0.2, P + by + 0.2, zb + 0.6),
                 k.box("bandtop", -bx - 0.2, P - by - 0.2, zb, bx + 0.2, P - by, zb + 0.6),
                 k.box("bandside", -bx - 0.2, P - by, zb, -bx, P + by, zb + 0.6), k.box("bandside", bx, P - by, zb, bx + 0.2, P + by, zb + 0.6)]
    k.bone("body_iron", "body", pivot=(0, P, (z0 + z1) / 2), cubes=iron)
    k.bone("body_rivets", "body_iron", pivot=(0, P, (z0 + z1) / 2), cubes=[
        k.box("arivet", x0, P + y - 0.25, z + 0.05, x0 + 0.25, P + y + 0.25, z + 0.55)
        for x0 in (-bx - 0.45, bx + 0.2) for y in (-3.0, 3.0) for z in (z0 + 2.4, z1 - 3.0)])
    k.bone("slider", "body", pivot=(0, P, -4.9), cubes=[k.box("slider", -3.5, P - 2.5, -5.6, 3.5, P + 2.6, -4.2)])
    k.bone("slider_iron", "slider", pivot=(0, P, -4.7), cubes=[
        k.box("lug", -5.2, P - 0.5, -5.2, -3.5, P + 0.5, -4.2), k.box("lug", 3.5, P - 0.5, -5.2, 5.2, P + 0.5, -4.2)])
    # The rack empties and refills by scaling this bone (fire clip); its pivot sits on the arrow tails.
    k.bone("arrows", "body", pivot=(0, P, -5.6), cubes=[k.box("shaft", x - 0.3, y - 0.3, -24.0, x + 0.3, y + 0.3, -5.6) for x, y in AL_ARROWS])
    k.bone("arrowheads", "arrows", pivot=(0, P, -24.5), cubes=[
        c for x, y in AL_ARROWS for c in (k.box("head", x - 0.6, y - 0.2, -25.0, x + 0.6, y + 0.2, -24.0),
                                          k.box("headtip", x - 0.25, y - 0.15, AL_TIP, x + 0.25, y + 0.15, -25.0))])
    k.bone("fletching", "arrows", pivot=(0, P, -7.4), cubes=[
        c for x, y in AL_ARROWS for c in (k.box("fletch", x - 0.8, y - 0.08, -9.0, x + 0.8, y + 0.08, -5.8),
                                          k.box("fletchv", x - 0.08, y - 0.8, -9.0, x + 0.08, y + 0.8, -5.8))])
    tip, length, angle = al_string()
    for side, name in ((1, "l"), (-1, "r")):
        rx, rz = side * AL_ROOT[0], AL_ROOT[1]
        x0, x1 = sorted((rx, rx + side * AL_ARM))
        r0, r1 = sorted((rx, rx + side * 3.0))
        k.bone(f"bow_{name}", "body", pivot=(rx, P, rz), cubes=[
            k.box("bowarm", x0, P - 0.6, rz - 0.6, x1, P + 0.6, rz + 0.6, rot=[0, -side * AL_SWEEP, 0], pivot=[rx, P, rz]),
            k.box("bowroot", r0, P - 0.9, rz - 0.8, r1, P + 0.9, rz + 0.8, rot=[0, -side * AL_SWEEP, 0], pivot=[rx, P, rz])])
        tx = side * tip[0]
        s0, s1 = sorted((tx, tx - side * length))
        k.bone(f"string_{name}", f"bow_{name}", pivot=(tx, P, tip[1]), cubes=[
            k.box("string", s0, P - 0.15, tip[1] - 0.15, s1, P + 0.15, tip[1] + 0.15, rot=[0, side * angle, 0], pivot=[tx, P, tip[1]])])
    k.bone("windlass", "body", pivot=(0, P + 3.4, 1.3), cubes=k.rod_x("roller", P + 3.4, 1.3, -3.0, 3.0, 2.0))
    spokes = []
    for x0 in (-4.4, 3.8):
        spokes += [k.box("spoke", x0, P + 1.2, 1.0, x0 + 0.6, P + 5.6, 1.6), k.box("spokez", x0, P + 3.1, -0.9, x0 + 0.6, P + 3.7, 3.5)]
    k.bone("windlass_spokes", "windlass", pivot=(0, P + 3.4, 1.3), cubes=spokes)
    for i, (x, y) in enumerate(AL_ARROWS):
        k.bone(f"muzzle_{i}", "body", pivot=(x, y, AL_TIP))
    k.write("arrow_launcher", path, bounds=(3.5, 2.5), offset=(0, 0.5, 0))


LS_P = 13.0  # Laser Scythe axle height above the Large Base mount -> pivot_height 0.8125


def laser_scythe(path):
    """Laser Scythe (0.6.0, Mk3 of the Laser Rifle) for the Large Turret Base: a long beam lance on a wide gimbal. A pedestal
    and two arms hold the axle; a capacitor receiver with cooling fins on its flanks and a glowing capacitor bank on top
    carries a long barrel through four big focusing rings (focus_rings: the client spins them up while it charges, as on
    the Laser Rifle) to a large lens between four prongs (emitter), where the light gathers (muzzle_0). The barrel clears
    the base's edge from -30 to 90 degrees."""
    k = Kit(256)
    P = LS_P
    k.bone("root")
    cubes = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 5.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 8.0, side * 10.6))
        r0, r1 = sorted((side * 10.6, side * 11.4))
        cubes += [k.box("arm", x0, 5.0, -4.0, x1, P + 2.0, 4.0), k.box("armcap", x0, P + 2.0, -3.0, x1, P + 3.4, 3.0),
                  k.box("armrib", r0, 5.6, -2.0, r1, P - 1.0, 2.0)]
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -8.0, 8.0, 3.0))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -5.5, P - 4.5, -8.0, 5.5, P + 4.5, 5.0), k.box("rcvtop", -4.5, P + 4.5, -7.0, 4.5, P + 5.2, 4.0)])
    fins = [k.box("fin", sx0, P - 3.2, z, sx1, P + 3.2, z + 0.6) for z in (-6.0, -3.0, 0.0, 3.0)
            for sx0, sx1 in ((-7.4, -5.6), (5.6, 7.4))]
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=fins + [k.box("capbank", -3.5, P + 5.3, -6.0, 3.5, P + 7.0, 3.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("capglow", -2.8, P + 7.0, -5.2, 2.8, P + 7.1, 2.2),
        k.box("gstrip", -5.6, P + 3.6, -7.4, -5.5, P + 4.2, 4.4), k.box("gstrip", 5.5, P + 3.6, -7.4, 5.6, P + 4.2, 4.4)])
    k.bone("vent_l", "body", pivot=(-5.55, P - 2.0, 2.0), cubes=[k.box("vent", -5.6, P - 3.6, 0.8, -5.5, P - 0.4, 4.4)])
    k.bone("vent_r", "body", pivot=(5.55, P - 2.0, 2.0), cubes=[k.box("vent", 5.5, P - 3.6, 0.8, 5.6, P - 0.4, 4.4)])
    k.bone("sensor", "body", pivot=(-4.0, P + 5.2, -6.0), cubes=[k.box("scope", -5.2, P + 5.2, -7.6, -3.8, P + 6.6, -4.4)])
    k.bone("glow_lens", "sensor", pivot=(-4.5, P + 5.9, -7.65), cubes=[k.box("lens", -5.0, P + 5.5, -7.7, -4.0, P + 6.3, -7.6)])
    k.bone("barrel_0", "body", pivot=(0, P, -8.0), cubes=k.rod_z("lbarrel", 0, P, -36.0, -8.0, 3.2) + [
        k.box("shroud", -2.4, P - 2.4, -14.0, 2.4, P + 2.4, -8.0)])
    rings, glow = [], []
    for z in (-18.0, -22.5, -27.0, -31.5):
        rings += [k.box("ring", -3.4, P - 3.4, z - 1.0, 3.4, P + 3.4, z), k.box("ringfin", -4.0, P - 0.5, z - 0.9, 4.0, P + 0.5, z - 0.1)]
        glow.append(k.box("focusglow", -2.7, P - 2.7, z, 2.7, P + 2.7, z + 0.6))
    k.bone("focus_rings", "barrel_0", pivot=(0, P, -24.75), cubes=rings)
    k.bone("glow_focus", "focus_rings", pivot=(0, P, -24.75), cubes=glow)
    prongs = [k.box("prong", sx * 2.1 - 0.35, P + sy * 2.1 - 0.35, -40.2, sx * 2.1 + 0.35, P + sy * 2.1 + 0.35, -38.0)
              for sx in (-1, 1) for sy in (-1, 1)]
    k.bone("emitter", "barrel_0", pivot=(0, P, -36.0), cubes=[k.box("emhousing", -2.6, P - 2.6, -38.0, 2.6, P + 2.6, -36.0)] + prongs)
    k.bone("glow_emitter", "emitter", pivot=(0, P, -38.6), cubes=[k.box("crystal", -1.4, P - 1.4, -39.6, 1.4, P + 1.4, -38.0)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -41.0))
    k.write("laser_scythe_turret", path, bounds=(5.5, 3.5), offset=(0, 1, 0))


BI_P = 13.0  # Blue Inferno axle height above the Large Base mount -> pivot_height 0.8125


EX_P = 13.0  # Executioner axle height above the Large Base mount -> pivot_height 0.8125


def executioner(path):
    """Executioner (0.6.0, Mk3 of the Gun Turret) for the Large Turret Base: a heavy marksman cannon on a yoke. A pedestal
    and two tall arms hold the axle; a long armoured receiver with side plates and glow strips carries one long thick
    barrel with two glowing cooling rings (glow_barrel), a collar and a big two-fin muzzle brake with a dark bore; a long
    scope sits on top (sensor, its lens glow_lens) as the Gun's, the casing port on the right (eject_0). Bone names are the
    Gun's, so its clips and parts read the same. The receiver ends 6 px behind the axle and its chin 9 px ahead, so the gun
    clears the pedestal (top 5 px) from -15 to 90 degrees."""
    k = Kit(256)
    P = EX_P
    k.bone("root")
    cubes = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 5.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 7.0, side * 9.6))
        r0, r1 = sorted((side * 9.6, side * 10.4))
        cubes += [k.box("arm", x0, 5.0, -4.0, x1, P + 2.0, 4.0), k.box("armcap", x0, P + 2.0, -3.0, x1, P + 3.4, 3.0),
                  k.box("armrib", r0, 5.6, -2.0, r1, P - 1.0, 2.0)]
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -10.0, 10.0, 3.0))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -5.0, P - 4.5, -9.0, 5.0, P + 4.5, 6.0), k.box("rcvtop", -4.0, P + 4.5, -8.0, 4.0, P + 5.5, 5.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("sideplate", -6.0, P - 3.5, -8.0, -5.0, P + 3.8, 4.5), k.box("sideplate", 5.0, P - 3.5, -8.0, 6.0, P + 3.8, 4.5),
        k.box("chin", -3.5, P - 5.5, -9.0, 3.5, P - 4.5, -2.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -6.1, P + 1.6, -7.0, -6.0, P + 2.4, 3.5), k.box("gstrip", 6.0, P + 1.6, -7.0, 6.1, P + 2.4, 3.5)])
    k.bone("vent_l", "body", pivot=(-2.0, P + 5.5, 4.5), cubes=[k.box("vent", -3.6, P + 5.5, 0.5, -0.6, P + 6.1, 4.5)])
    k.bone("vent_r", "body", pivot=(2.0, P + 5.5, 4.5), cubes=[k.box("vent", 0.6, P + 5.5, 0.5, 3.6, P + 6.1, 4.5)])
    k.bone("sensor", "body", pivot=(0, P + 7.0, -3.0), cubes=[
        k.box("scopemount", -1.0, P + 5.5, -4.0, 1.0, P + 6.5, 0.0), k.box("scope", -1.6, P + 6.5, -10.0, 1.6, P + 9.3, 2.0),
        k.box("scopehood", -1.9, P + 6.2, -11.6, 1.9, P + 9.6, -10.0)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 7.9, -11.65), cubes=[k.box("lens", -1.2, P + 6.7, -11.7, 1.2, P + 9.1, -11.6)])
    barrel = k.rod_z("xbarrel", 0, P, -38.0, -9.0, 4.4) + [
        k.box("shroud", -3.3, P - 3.3, -16.0, 3.3, P + 3.3, -9.0),
        k.box("collar", -2.8, P - 2.8, -30.0, 2.8, P + 2.8, -28.6)]
    k.bone("barrel_0", "body", pivot=(0, P, -9.0), cubes=barrel)
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -19.0), cubes=[
        k.box("gring", -2.6, P - 2.6, -18.6, 2.6, P + 2.6, -17.8), k.box("gring", -2.6, P - 2.6, -22.2, 2.6, P + 2.6, -21.4)])
    k.bone("muzzle_brake", "barrel_0", pivot=(0, P, -38.0), cubes=[
        k.box("brake", -3.1, P - 2.6, -42.0, 3.1, P + 2.6, -37.8),
        k.box("brakefin", -3.8, P - 0.7, -41.6, 3.8, P + 0.7, -40.6), k.box("brakefin", -3.8, P - 0.7, -39.4, 3.8, P + 0.7, -38.4)])
    k.bone("bore", "barrel_0", pivot=(0, P, -42.0), cubes=[k.box("bore", -1.5, P - 1.5, -42.05, 1.5, P + 1.5, -41.95)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -42.2))
    k.bone("eject_0", "body", pivot=(6.0, P + 0.5, 0.0))
    k.write("executioner_turret", path, bounds=(5.5, 3.5), offset=(0, 1, 0))


def blue_inferno(path):
    """Blue Inferno (0.6.0, Mk3 of the Flamethrower) for the Large Turret Base: the Flamethrower grown up. A pedestal and two
    arms hold the axle; a short receiver with heat plates on its flanks carries two big fuel tanks on its back (blue
    bands), a feed pipe into the breech, a finned flame tube under a heat shield, and a wide nozzle with a glowing guide
    either side of its mouth and an igniter under it. muzzle_0 = the nozzle mouth, muzzle_1 = down the bore (the jet's
    axis, FlameJetRenderer). The receiver stays short behind the axle so the tanks clear the pedestal from -20 to 60.
    Straps run over the tanks' tops and the glow strips sit above the axle line: in the deploy animation (body scaled 0.9,
    tanks raised, barrel drawn back 3 px) no face then lies on another."""
    k = Kit(256)
    P = BI_P
    k.bone("root")
    cubes = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 5.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 8.0, side * 10.6))
        r0, r1 = sorted((side * 10.6, side * 11.4))
        cubes += [k.box("arm", x0, 5.0, -4.0, x1, P + 2.0, 4.0), k.box("armcap", x0, P + 2.0, -3.0, x1, P + 3.4, 3.0),
                  k.box("armrib", r0, 5.6, -2.0, r1, P - 1.0, 2.0)]
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -8.0, 8.0, 3.0))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -6.0, P - 4.5, -6.0, 6.0, P + 4.5, 5.0), k.box("rcvtop", -5.0, P + 4.5, -5.0, 5.0, P + 5.2, 4.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[
        k.box("heatplate", -7.0, P - 3.6, -5.0, -6.1, P + 3.6, 4.0), k.box("heatplate", 6.1, P - 3.6, -5.0, 7.0, P + 3.6, 4.0),
        k.box("strap", -5.6, P + 5.3, -0.2, 5.6, P + 10.8, 0.8), k.box("strap", -5.6, P + 5.3, 5.2, 5.6, P + 10.8, 6.2)])
    tanks = []
    for x in (-2.8, 2.8):
        tanks += k.rod_z("tank", x, P + 7.8, -2.4, 8.4, 5.0)
        tanks += [k.box("tankcap", x - 1.6, P + 6.2, 8.4, x + 1.6, P + 9.4, 9.4), k.box("valve", x - 0.6, P + 10.4, -1.8, x + 0.6, P + 11.4, -0.6)]
    k.bone("tanks", "body", pivot=(0, P + 7.8, 3.0), cubes=tanks)
    k.bone("glow_tanks", "tanks", pivot=(0, P + 7.8, 3.0), cubes=[c for x in (-2.8, 2.8) for c in k.rod_z("tankband", x, P + 7.8, 2.6, 3.4, 5.2)])
    k.bone("feed", "body", pivot=(0, P + 5.0, -5.4), cubes=[k.box("pipe", -0.9, P + 5.2, -5.8, 0.9, P + 7.4, -3.8),
                                                         k.box("pipe2", -0.9, P + 4.4, -7.6, 0.9, P + 6.0, -5.8)])
    tube = k.rod_z("ftube", 0, P, -24.0, -6.0, 5.0)
    tube += [k.box("fin", -3.4, P - 3.4, z - 0.6, 3.4, P + 3.4, z) for z in (-10.0, -13.0, -16.0, -19.0)]
    k.bone("barrel_0", "body", pivot=(0, P, -6.0), cubes=tube)
    k.bone("heatshield", "barrel_0", pivot=(0, P + 3.8, -15.0), cubes=[k.box("hshield", -3.2, P + 3.5, -22.0, 3.2, P + 4.1, -8.0)])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -22.6), cubes=[k.box("gring", -2.9, P - 2.9, -22.9, 2.9, P + 2.9, -22.3)])
    k.bone("nozzle", "barrel_0", pivot=(0, P, -24.0), cubes=[
        k.box("nzl", -3.6, P - 2.4, -28.0, 3.6, P + 2.4, -24.0), k.box("nzllip", -4.2, P - 3.0, -29.2, 4.2, P + 3.0, -28.0)])
    k.bone("bore", "nozzle", pivot=(0, P, -29.2), cubes=[k.box("bore", -3.0, P - 1.8, -29.25, 3.0, P + 1.8, -29.15)])
    k.bone("glow_guides", "nozzle", pivot=(0, P, -28.6), cubes=[
        k.box("guide", -4.6, P - 2.2, -29.0, -4.3, P + 2.2, -25.0), k.box("guide", 4.3, P - 2.2, -29.0, 4.6, P + 2.2, -25.0)])
    k.bone("igniter", "barrel_0", pivot=(0, P - 3.4, -20.0), cubes=[k.box("ign", -0.5, P - 3.9, -29.0, 0.5, P - 3.1, -20.5)])
    k.bone("glow_igniter", "igniter", pivot=(0, P - 3.5, -29.4), cubes=[k.box("igntip", -0.65, P - 4.05, -29.6, 0.65, P - 2.95, -29.0)])
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -7.1, P + 1.9, -4.4, -7.0, P + 2.5, 3.4), k.box("gstrip", 7.0, P + 1.9, -4.4, 7.1, P + 2.5, 3.4)])
    k.bone("vent_l", "body", pivot=(-6.05, P - 2.0, 2.2), cubes=[k.box("vent", -6.1, P - 3.4, 0.8, -6.0, P - 0.6, 3.6)])
    k.bone("vent_r", "body", pivot=(6.05, P - 2.0, 2.2), cubes=[k.box("vent", 6.0, P - 3.4, 0.8, 6.1, P - 0.6, 3.6)])
    k.bone("sensor", "body", pivot=(-4.0, P + 5.2, -4.0), cubes=[k.box("scope", -5.4, P + 5.2, -5.8, -2.6, P + 7.0, -2.4)])
    k.bone("glow_lens", "sensor", pivot=(-4.0, P + 6.1, -5.85), cubes=[k.box("lens", -4.9, P + 5.6, -5.9, -3.1, P + 6.6, -5.8)])
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -29.6))
    k.bone("muzzle_1", "barrel_0", pivot=(0, P, -24.0))
    k.write("blue_inferno_turret", path, bounds=(5, 3.5), offset=(0, 1, 0))


AC_P = 13.0  # Autocannon axle height above the Large Base mount -> pivot_height 0.8125


def autocannon(path):
    """Autocannon (0.6.0, Mk3 of the Machine Gun) for the Large Turret Base: a heavy rotary cannon on a yoke. A pedestal and
    two tall arms hold the axle; the receiver carries a front shield round the barrels, a big ammo drum on its back with a
    belt down into the breech, and a scope; three thick barrels turn in a cluster (barrel_cluster: the client spins it as
    on the Machine Gun) between a hub and two clamps, with dark bores. muzzle_0..2 = the barrel tips (fired in turn),
    eject_0 = the casing port on the right. The receiver stays short behind the axle so the gun clears the pedestal from
    -15 to 60 degrees."""
    k = Kit(256)
    P = AC_P
    k.bone("root")
    cubes = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 5.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 8.0, side * 10.6))
        r0, r1 = sorted((side * 10.6, side * 11.4))
        cubes += [k.box("arm", x0, 5.0, -4.0, x1, P + 2.0, 4.0), k.box("armcap", x0, P + 2.0, -3.0, x1, P + 3.4, 3.0),
                  k.box("armrib", r0, 5.6, -2.0, r1, P - 1.0, 2.0)]
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -11.0, 11.0, 3.0))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("rcv", -6.5, P - 5.0, -7.0, 6.5, P + 5.0, 5.0), k.box("rcvtop", -5.5, P + 5.0, -6.0, 5.5, P + 6.0, 4.5)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[  # the front shield, open round the barrel cluster
        k.box("shieldside", -7.6, P - 5.5, -8.6, -4.6, P + 5.8, -7.0), k.box("shieldside", 4.6, P - 5.5, -8.6, 7.6, P + 5.8, -7.0),
        k.box("shieldtop", -4.6, P + 4.2, -8.6, 4.6, P + 5.8, -7.0), k.box("shieldlow", -4.6, P - 5.5, -8.6, 4.6, P - 4.2, -7.0)])
    k.bone("drum", "body", pivot=(0, P + 7.5, 1.0), cubes=k.rod_x("drum", P + 7.5, 1.0, -6.0, 2.0, 7.0)
           + k.rod_x("drumcap", P + 7.5, 1.0, -6.6, -6.0, 6.0) + k.rod_x("drumcap", P + 7.5, 1.0, 2.0, 2.6, 6.0)
           + [k.box("belt", 2.6, P + 5.0, 0.0, 4.0, P + 9.0, 2.0)])
    glow = [k.box("gstrip", -6.6, P + 1.5, -5.5, -6.5, P + 2.1, 3.5), k.box("gstrip", 6.5, P + 1.5, -5.5, 6.6, P + 2.1, 3.5)]
    glow += k.rod_x("drumglow", P + 7.5, 1.0, -2.2, -1.8, 7.2)
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=glow)
    k.bone("vent_l", "body", pivot=(-6.6, P - 2.0, 2.2), cubes=[k.box("vent", -6.65, P - 3.5, 0.5, -6.5, P - 0.5, 4.0)])
    k.bone("vent_r", "body", pivot=(6.6, P - 2.0, 2.2), cubes=[k.box("vent", 6.5, P - 3.5, 0.5, 6.65, P - 0.5, 4.0)])
    k.bone("sensor", "body", pivot=(4.5, P + 6.0, -4.0), cubes=[k.box("scope", 3.2, P + 6.0, -6.0, 5.8, P + 8.2, -2.0)])
    k.bone("glow_lens", "sensor", pivot=(4.5, P + 7.1, -6.0), cubes=[k.box("lens", 3.7, P + 6.5, -6.1, 5.3, P + 7.7, -5.95)])
    tips = []
    for i in range(3):
        a = math.radians(90 + 120 * i)
        tips.append((round(2.5 * math.cos(a), 4), round(P + 2.5 * math.sin(a), 4)))
    cluster = (octagon_z(k, "hub", 4.0, P, -11.0, -8.0) + octagon_z(k, "clamp", 4.2, P, -21.0, -20.0)
               + octagon_z(k, "front", 4.0, P, -31.5, -30.5) + k.rod_z("spindle", 0, P, -31.0, -11.0, 1.6))
    for cx, cy in tips:
        cluster += k.rod_z("acbarrel", cx, cy, -34.0, -11.0, 2.4) + k.rod_z("actip", cx, cy, -35.0, -34.0, 2.8)
    k.bone("barrel_cluster", "body", pivot=(0, P, -8.0), cubes=cluster)
    k.bone("bores", "barrel_cluster", pivot=(0, P, -35.0), cubes=[c for cx, cy in tips for c in k.rod_z("acbore", cx, cy, -35.1, -35.0, 1.4)])
    k.bone("glow_barrels", "barrel_cluster", pivot=(0, P, -20.5), cubes=octagon_z(k, "gring", 4.35, P, -20.8, -20.2)
           + octagon_z(k, "gring2", 4.15, P, -31.3, -30.7))
    for i, (cx, cy) in enumerate(tips):
        k.bone(f"muzzle_{i}", "barrel_cluster", pivot=(cx, cy, -35.2))
    k.bone("eject_0", "body", pivot=(6.6, P - 1.0, 0.0))
    k.write("autocannon_turret", path, bounds=(5, 3.5), offset=(0, 1, 0))


FK_P = 12.0  # Flak Cannon axle height above the Large Base mount -> pivot_height 0.75


def flak_cannon(path):
    """Flak Cannon (0.6.0, Mk3 of the Shotgun; explosive buckshot, user 2026-11-21 21:39) for the Large Turret Base: a short,
    fat one-barrel cannon, nothing like the four-barrel Anti-Air. Two heavy trunnion cheeks hold the axle; a squat breech
    behind a low shield, a wide barrel with a heat jacket and a big ported muzzle brake, a revolver drum standing on the
    breech with its red shell ends showing (magazine / shells: the fire clip turns it), a scope on the right. muzzle_0 =
    the brake's face, eject_0 = the casing port on the right. Short behind the axle so it clears the pedestal over -10..60."""
    k = Kit(256)
    P = FK_P
    k.bone("root")
    cubes = k.octagon("turn", 12, 0, 1.6) + k.chamfer("pedestal", 9, 2.5, 1.6, 4.0)
    for side in (-1, 1):
        x0, x1 = sorted((side * 6.6, side * 9.4))
        cubes += [k.box("cheek", x0, 4.0, -4.0, x1, P + 2.5, 4.0), k.box("cheekcap", x0, P + 2.5, -3.0, x1, P + 3.6, 3.0)]
    k.bone("yaw_pivot", "root", cubes=cubes)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -9.6, 9.6, 3.2))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[k.box("breech", -6.0, P - 4.5, -4.0, 6.0, P + 4.5, 6.0)])
    k.bone("body_frame", "body", pivot=(0, P, 0), cubes=[  # the low shield, open round the barrel
        k.box("fkshield", -6.4, P - 4.8, -5.4, -3.8, P + 4.8, -4.0), k.box("fkshield", 3.8, P - 4.8, -5.4, 6.4, P + 4.8, -4.0),
        k.box("fkshieldtop", -3.8, P + 3.6, -5.4, 3.8, P + 4.8, -4.0), k.box("fkshieldlow", -3.8, P - 4.8, -5.4, 3.8, P - 3.6, -4.0)])
    k.bone("magazine", "body", pivot=(0, P + 6.0, 1.5), cubes=k.octagon("drum", 3.4, P + 4.5, P + 7.5, 0, 1.5)
           + k.octagon("drumcap", 2.6, P + 7.5, P + 7.9, 0, 1.5))
    shells = []
    for n in range(6):
        a = math.radians(60 * n + 30)
        cx, cz = 2.2 * math.cos(a), 1.5 + 2.2 * math.sin(a)
        shells.append(k.box("shellend", cx - 0.45, P + 7.5, cz - 0.45, cx + 0.45, P + 7.75, cz + 0.45))
    k.bone("shells", "magazine", pivot=(0, P + 7.6, 1.5), cubes=shells)
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -6.15, P + 1.0, -2.0, -6.0, P + 1.6, 4.0), k.box("gstrip", 6.0, P + 1.0, -2.0, 6.15, P + 1.6, 4.0)])
    k.bone("vent_l", "body", pivot=(-6.1, P - 2.2, 2.5), cubes=[k.box("vent", -6.15, P - 3.5, 1.0, -6.0, P - 1.0, 4.0)])
    k.bone("vent_r", "body", pivot=(6.1, P - 2.2, 2.5), cubes=[k.box("vent", 6.0, P - 3.5, 1.0, 6.15, P - 1.0, 4.0)])
    k.bone("sensor", "body", pivot=(4.6, P + 4.5, -2.0), cubes=[k.box("scope", 3.8, P + 4.5, -3.5, 5.6, P + 6.3, -0.5)])
    k.bone("glow_lens", "sensor", pivot=(4.7, P + 5.4, -3.5), cubes=[k.box("lens", 4.1, P + 4.9, -3.6, 5.3, P + 5.9, -3.45)])
    brake = octagon_z(k, "brake", 3.4, P, -28.0, -24.0)
    # The barrel's ends sit inside the jacket and the brake (no shared end planes: an octagon is several boxes).
    k.bone("barrel_0", "body", pivot=(0, P, -4.0), cubes=octagon_z(k, "fkbarrel", 2.4, P, -23.6, -4.4)
           + octagon_z(k, "jacket", 3.0, P, -12.0, -4.0) + brake)
    k.bone("ports", "barrel_0", pivot=(0, P, -26.0), cubes=[  # the brake's side ports, dark
        k.box("port", x0, P - 0.9, -27.4, x1, P + 0.9, -24.6) for x0, x1 in ((-3.5, -3.35), (3.35, 3.5))])
    k.bone("glow_barrel", "barrel_0", pivot=(0, P, -8.2), cubes=octagon_z(k, "fkgring", 3.15, P, -8.4, -8.0))
    k.bone("bore", "barrel_0", pivot=(0, P, -28.0), cubes=octagon_z(k, "fkbore", 1.8, P, -28.1, -28.0))
    k.bone("muzzle_0", "barrel_0", pivot=(0, P, -28.2))
    k.bone("eject_0", "body", pivot=(6.2, P - 1.0, 2.0))
    k.write("flak_cannon_turret", path, bounds=(4, 3), offset=(0, 1, 0))

AA_P = 12.0  # Anti-Air pod axle height above the Large Base mount -> pivot_height 0.75


def anti_air(path):
    """Anti-Air Turret (0.6.0, user 2026-11-21 with a reference picture) for the Large Turret Base: a round stepped turntable,
    an armoured box hull (sloped front, top panel, a big round mantlet front-left, an ammo box at the right rear, a sensor
    box and an antenna on top) that only turns, and two side pods that elevate (pitch_pivot), each with two barrels (the
    upper one longer) ending in ported brakes. muzzle_0..3 = left upper, right upper, left lower, right lower (fired in that
    order); eject_0 = the right pod's port. Only the pods pitch, so the hull never meets the pedestal, up to 90 deg."""
    k = Kit(256)
    P = AA_P
    k.bone("root")
    k.bone("yaw_pivot", "root", cubes=k.octagon("turn", 12, 0, 1.6) + k.octagon("ring", 9.5, 1.6, 3.2) + k.octagon("ring2", 7.5, 3.2, 4.6))
    k.bone("body", "yaw_pivot", pivot=(0, P, 0), cubes=[
        k.box("hull", -7.2, 4.6, -6.0, 7.2, P + 4.0, 8.0), k.box("hulltop", -6.2, P + 4.0, -4.5, 6.2, P + 5.2, 7.0),
        k.box("glacis", -6.6, 6.0, -7.4, 6.6, P + 2.8, -6.0), k.box("ammobox", 3.0, 8.0, 8.0, 6.8, 14.0, 11.0)])
    k.bone("body_frame", "body", pivot=(-2.6, P + 0.2, -8.4), cubes=k.rod_z("mantlet", -2.6, P + 0.2, -9.4, -7.4, 7.6))
    k.bone("glow_strips", "body", pivot=(0, P, 0), cubes=[
        k.box("gstrip", -7.3, P + 1.6, -4.5, -7.2, P + 2.2, 6.5), k.box("gstrip", 7.2, P + 1.6, -4.5, 7.3, P + 2.2, 6.5)])
    k.bone("sensor", "body", pivot=(0, P + 6.2, -0.5), cubes=[
        k.box("sensorbox", -2.0, P + 5.2, -2.5, 2.0, P + 7.2, 1.5), k.box("antenna", 3.6, P + 5.2, 5.0, 3.9, P + 11.0, 5.3)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 6.2, -2.5), cubes=[k.box("lens", -1.2, P + 5.7, -2.6, 1.2, P + 6.7, -2.45)])
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    for side, name in ((-1, "l"), (1, "r")):
        x0, x1 = sorted((side * 7.8, side * 12.8))
        cx = side * 10.3
        k.bone(f"pod_{name}", "pitch_pivot", pivot=(cx, P, 0), cubes=[k.box("pod", x0, P - 3.8, -5.5, x1, P + 3.8, 5.5)])
        k.bone(f"barrels_{name}", f"pod_{name}", pivot=(cx, P, -5.0), cubes=k.rod_z("aabarrelup", cx, P + 1.7, -30.0, -5.5, 2.6)
               + k.rod_z("aabarrellow", cx, P - 1.7, -26.0, -5.5, 2.6) + k.rod_z("aabrakeup", cx, P + 1.7, -33.0, -30.0, 3.4)
               + k.rod_z("aabrakelow", cx, P - 1.7, -29.0, -26.0, 3.4))
        k.bone(f"bores_{name}", f"barrels_{name}", pivot=(cx, P, -33.0), cubes=k.rod_z("aaboreup", cx, P + 1.7, -33.1, -33.0, 1.6)
               + k.rod_z("aaborelow", cx, P - 1.7, -29.1, -29.0, 1.6))
        k.bone(f"glow_pod_{name}", f"pod_{name}", pivot=(cx, P, 0), cubes=[
            k.box("podglow", 12.8 if side > 0 else -12.9, P + 0.6, -3.5, 12.9 if side > 0 else -12.8, P + 1.0, 3.5)])
    for i, (cx, cy, tip) in enumerate(((-10.3, P + 1.7, -33.2), (10.3, P + 1.7, -33.2), (-10.3, P - 1.7, -29.2), (10.3, P - 1.7, -29.2))):
        k.bone(f"muzzle_{i}", "barrels_l" if cx < 0 else "barrels_r", pivot=(cx, cy, tip))
    k.bone("eject_0", "pod_r", pivot=(12.9, P - 1.0, 0.0))
    # Mk2 (0.6.0 batch 4): mk2_* bones show only on the Mk2 module (WeaponModel); added last so the Mk1's UV layout stays,
    # faces 0.1 px off the Mk1's. An armour plate on top of each pod (it elevates with the pod) and a hazard band round the
    # hull's rear, clear of the glow strips and the ammo box.
    for side, name in ((-1, "l"), (1, "r")):
        x0, x1 = sorted((side * 8.2, side * 12.4))
        k.bone(f"mk2_armor_{name}", f"pod_{name}", pivot=(side * 10.3, P, 0), cubes=[k.box("mk2plate", x0, P + 3.9, -4.5, x1, P + 4.6, 3.5)])
    k.bone("mk2_stripe", "body", pivot=(0, P, 0), cubes=[k.box("mk2band", -7.3, 5.0, 6.8, 7.3, P + 3.6, 7.6)])
    k.write("anti_air_turret", path, bounds=(5, 3.5), offset=(0, 1, 0))


SG_R = float(os.environ.get("SG_R", 17.0))  # pod axis distance from the middle (model px): pods out of each other's barrel reach
SG_PODS = [(round(-SG_R * math.sqrt(3) / 2, 2), round(-SG_R / 2, 2)), (round(SG_R * math.sqrt(3) / 2, 2), round(-SG_R / 2, 2)), (0.0, SG_R)]  # SkyguardWeapon.POD_PX
SG_PIVOT = float(os.environ.get("SG_PIVOT", 22.0))  # pod elevation axle height; SkyguardWeapon.POD_PX y
SG_BARREL = float(os.environ.get("SG_BARREL", 18.5))  # brake mouth distance from the elevation axle; SkyguardWeapon.POD_MUZZLE
SG_RADAR = float(os.environ.get("SG_RADAR", 11.0))  # radar head centre -> skyguard.json pivot_height


def skyguard(path):
    """Skyguard (0.6.0, Mk3 of the Anti-Air, user 2026-12-12 "A", remodelled 2026-12-12 "3 ubah model") for the Fortress
    Turret Base: an octagonal deck with a glowing rim, a low core whose radar head turns to the target (yaw_pivot; the
    phased-array panel tilts with pitch_pivot, its idle sweep on "array"), and three cannon pods on tall posts at the deck's
    corners (front-left, front-right, rear). The pods stand out of each other's barrel reach and above the radar, so each
    turns all the way round (pod_yaw_i, at rest facing outward) and elevates (pod_pitch_i, at rest 35 deg up); its two
    barrels (barrels_i, which recoil) end in brakes. muzzle_2i / muzzle_2i+1 = pod i's left / right barrel mouth, fired in
    turn; eject_i = pod i's drum port."""
    k = Kit(256)
    o, r, B = SG_PIVOT - 10.2, SG_RADAR - 28.0, SG_BARREL  # o: pod parts up from the first layout; r: radar parts down
    k.bone("root")
    k.bone("deck", "root", cubes=k.octagon("deckplate", 20, 0, 1.6) + k.octagon("skirt", 18.5, -2.5, 0))
    k.bone("glow_deck", "deck", cubes=k.ring8("gdeck", 19.0, 1.6, 1.9, 0.4, width=5))
    k.bone("core", "root", cubes=k.chamfer("core", 4.6, 1.6, 1.6, 7) + [
        k.box("mast", -1.4, 7, -1.4, 1.4, 27 + r, 1.4), k.box("mastring", -2.4, 7, -2.4, 2.4, 8, 2.4)])
    k.bone("yaw_pivot", "root", pivot=(0, SG_RADAR, 0), cubes=[k.box("radarhead", -2.6, 27 + r, -2.6, 2.6, 30 + r, 2.6)])
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, SG_RADAR, -1))
    tilt = dict(rot=[-25, 0, 0], pivot=[0, 28 + r, -1])
    k.bone("array", "pitch_pivot", pivot=(0, SG_RADAR, -1), cubes=[
        k.box("array", -5.5, 28 + r, -1.6, 5.5, 35 + r, -0.6, **tilt), k.box("arrayback", -4.5, 29 + r, -0.6, 4.5, 34 + r, 0.6, **tilt)])
    k.bone("glow_radar", "array", pivot=(0, 31 + r, -2), cubes=[
        k.box("glens", -3.8, 30.5 + r, -1.8, 3.8, 31.3 + r, -1.6, **tilt), k.box("glens", -3.8, 32.5 + r, -1.8, 3.8, 33.3 + r, -1.6, **tilt)])
    for i, (cx, cz) in enumerate(SG_PODS):
        rest = round(math.degrees(math.atan2(-cx, -cz)), 1)  # facing outward
        k.bone(f"pedestal_{i}", "root", cubes=k.octagon("pedestal", 5.6, 1.6, 3.4, cx=cx, cz=cz)
               + k.octagon("post", 3.4, 3.4, 4.4 + o, cx=cx, cz=cz)
               + k.octagon("collar", 4.2, 8.0, 9.6, cx=cx, cz=cz))
        k.bone(f"pod_yaw_{i}", "root", pivot=(cx, 4.4 + o, cz), rotation=[0, rest, 0], cubes=k.octagon("podring", 5.0, 4.4 + o, 5.8 + o, cx=cx, cz=cz) + [
            k.box("cheek", cx - 5.8, 5.8 + o, cz - 2.4, cx - 4.6, 12.6 + o, cz + 2.4), k.box("cheek", cx + 4.6, 5.8 + o, cz - 2.4, cx + 5.8, 12.6 + o, cz + 2.4)])
        k.bone(f"pod_pitch_{i}", f"pod_yaw_{i}", pivot=(cx, SG_PIVOT, cz), rotation=[-35, 0, 0], cubes=[
            k.box("pod", cx - 4.5, 6.4 + o, cz - 5.5, cx + 4.5, 14.0 + o, cz + 5.5), k.box("podtop", cx - 3.6, 14.0 + o, cz - 4.2, cx + 3.6, 15.0 + o, cz + 3.8),
            k.box("drum", cx + 4.6, 7.2 + o, cz - 1.2, cx + 6.8, 12.8 + o, cz + 4.8)])
        k.bone(f"hazard_{i}", f"pod_pitch_{i}", pivot=(cx, SG_PIVOT, cz), cubes=[k.box("hazard", cx - 4.55, 6.4 + o, cz - 4.0, cx + 4.55, 14.0 + o, cz - 3.3)])
        k.bone(f"glow_pod_{i}", f"pod_pitch_{i}", pivot=(cx, SG_PIVOT, cz), cubes=[k.box("glensp", cx - 2.6, 12.4 + o, cz - 5.6, cx + 2.6, 13.2 + o, cz - 5.5)])
        k.bone(f"barrels_{i}", f"pod_pitch_{i}", pivot=(cx, SG_PIVOT, cz - 5.5), cubes=
               k.rod_z("shroud", cx, 9.6 + o, cz - 10.0, cz - 5.5, 5.4)
               + k.rod_z("barrel", cx - 2.0, 11.0 + o, cz - B + 3, cz - 5.5, 2.2) + k.rod_z("barrel", cx + 2.0, 11.0 + o, cz - B + 3, cz - 5.5, 2.2)
               + k.rod_z("brake", cx - 2.0, 11.0 + o, cz - B, cz - B + 3, 3.2) + k.rod_z("brake", cx + 2.0, 11.0 + o, cz - B, cz - B + 3, 3.2))
        k.bone(f"bores_{i}", f"barrels_{i}", pivot=(cx, 11.0 + o, cz - B), cubes=
               k.rod_z("sgbore", cx - 2.0, 11.0 + o, cz - B - 0.1, cz - B, 1.4) + k.rod_z("sgbore", cx + 2.0, 11.0 + o, cz - B - 0.1, cz - B, 1.4))
        for b, side in enumerate((-1, 1)):
            k.bone(f"muzzle_{2 * i + b}", f"barrels_{i}", pivot=(cx + side * 2.0, 11.0 + o, cz - B - 0.2))
        k.bone(f"eject_{i}", f"pod_pitch_{i}", pivot=(cx + 6.9, 10.0 + o, cz + 1.8))
    k.write("skyguard_turret", path, bounds=(6, 4), offset=(0, 1, 0))


# Thunderhead Obelisk: the spire tip is where the ion signal leaves, ThunderheadWeapon.CROWN = THUNDERHEAD_TIP / 16 (and
# pivot_height in thunderhead.json). Approved blockout: build/design-refs/thunderhead_blockout.py.
THUNDERHEAD_TIP = 70.0


def thunderhead(path):
    """Thunderhead Obelisk (0.6.1, Mk3 of the Tesla Coil) for the Fortress Turret Base: a tall obelisk tapering in steps,
    wound with copper coil bands and glowing seams, four capacitor pylons on the deck corners, three ion halos round the
    upper shaft (WeaponModel turns them, every other one the other way, and lifts them as they speed up while it
    charges), an emitter crown and spire on top. It never turns. muzzle_0 = the spire tip (the ion signal), muzzle_1..4 =
    the pylon tips (charging arcs leap from them to the obelisk)."""
    k = Kit(256)
    k.bone("root")
    k.bone("deck", "root", cubes=k.octagon("deckplate", 20, 0, 1.6) + k.octagon("skirt", 18.5, -2.5, 0))
    k.bone("glow_deck", "deck", cubes=k.ring8("gdeck", 19.0, 1.6, 1.9, 0.4, width=5))
    body = (k.chamfer("plinth", 10, 3, 1.6, 5) + k.chamfer("lower", 8, 2.5, 5, 22) + k.chamfer("mid", 6.5, 2, 22, 40)
            + k.chamfer("upper", 5, 1.6, 40, 54) + k.chamfer("neck", 3.5, 1, 54, 58))
    k.bone("obelisk", "root", cubes=body)
    bands = []
    for y in (8, 12, 16):
        bands += k.ring8("coilband", 8.0, y, y + 1.6, 0.8)
    for y in (26, 31, 36):
        bands += k.ring8("coilbandm", 6.5, y, y + 1.4, 0.7)
    k.bone("coils", "obelisk", cubes=bands)
    k.bone("glow_seams", "obelisk", cubes=k.faces4("gseam", 6.5, 22.5, 39.5, 0.8, 0.1) + k.faces4("gseamu", 5.0, 40.5, 53.5, 0.8, 0.1))
    pylons, tips, corners = [], [], ((-13.5, -13.5), (13.5, -13.5), (13.5, 13.5), (-13.5, 13.5))
    for x, z in corners:
        pylons += k.octagon("pylon", 2.2, 1.6, 14, cx=x, cz=z) + k.octagon("pylonring", 2.8, 6, 7.2, cx=x, cz=z)
        pylons += [k.box("ball", x - 1.6, 14, z - 1.6, x + 1.6, 17, z + 1.6)]
        tips.append(k.box("gtip", x - 0.8, 17, z - 0.8, x + 0.8, 17.6, z + 0.8))
    k.bone("pylons", "root", cubes=pylons)
    k.bone("glow_pylons", "pylons", cubes=tips)
    for i, (y, r) in enumerate(((43, 9.0), (48, 8.0), (52.5, 7.0))):
        k.bone(f"halo_{i}", "obelisk", pivot=(0, y, 0), cubes=k.ring8(f"halo{i}", r, y, y + 0.9, 0.9))
        k.bone(f"glow_halo_{i}", f"halo_{i}", pivot=(0, y, 0), cubes=k.ring8(f"ghalo{i}", r - 0.9, y + 0.2, y + 0.7, 0.1))
    crown = (k.octagon("crownhub", 4.2, 58, 61) + k.ring8("toroid", 4.2, 58.5, 61.5, 3.4) + k.octagon("spire", 1.6, 61, 66)
             + k.octagon("spiretop", 0.9, 66, 69))
    k.bone("crown", "obelisk", pivot=(0, 60, 0), cubes=crown)
    k.bone("glow_crown", "crown", pivot=(0, 60, 0), cubes=k.ring8("gcrown", 7.6, 59.6, 60.4, 0.12)
           + [k.box("gspire", -0.6, 69, -0.6, 0.6, THUNDERHEAD_TIP, 0.6)])
    k.bone("muzzle_0", "crown", pivot=(0, THUNDERHEAD_TIP, 0))
    for i, (x, z) in enumerate(corners):
        k.bone(f"muzzle_{i + 1}", "pylons", pivot=(x, 17.6, z))
    k.write("thunderhead_turret", path, bounds=(5, 5), offset=(0, 1, 0))

# Devastator Cluster Battery: MUST match ClusterBatteryWeapon.TUBE_MOUTHS (tube centres round the axle, mouth) and
# cluster_battery.json (pivot_height = CB_P / 16, muzzle_length = -CB_MOUTH / 16). Approved blockout:
# build/design-refs/cluster_battery_blockout.py (axle 1.5 px higher here: tipped 85 up its tubes clear the pedestal).
CB_P, CB_X, CB_Y, CB_MOUTH = 18.5, 7.6, 5.3, -17.6


def tube_z(k, tag, r, cx, cy, z0, z1, step=0.06):
    """Octagon prism along Z round (cx, cy), flats at distance r (octagon_z off the centre line); its four boxes' ends sit
    step apart, over geo_check's PLANE_TOL, so nested tubes need no nudging."""
    a = 2 * r * TAN22
    return [k.box(tag, cx - r, cy - a / 2, z0 - step * i, cx + r, cy + a / 2, z1 - step * i, rot=[0, 0, rz], pivot=[cx, cy, z0], hide=("up", "down"))
            for i, rz in enumerate((0, 45, 90, -45))]


def cluster_battery(path):
    """Devastator Cluster Battery (0.6.2, Mk3 of the Salvo Pod; spec 2026-12-22) for the Large Turret Base: four giant tubes
    in two stacked pairs either side of a spine, clamped by two heavy frames, in a fork that tips the whole battery up; a fat
    warhead with an orange band sticks out of every loaded tube (rocket_i: WeaponModel empties and refills them)."""
    k = Kit(256)
    P, R, z0, z1 = CB_P, 4.5, CB_MOUTH + 0.6, 12.0
    centres = ((-CB_X, P + CB_Y), (CB_X, P + CB_Y), (CB_X, P - CB_Y), (-CB_X, P - CB_Y))  # muzzle_0..3, as the Salvo Pod's
    k.bone("root")
    fork, glow = k.octagon("turn", 13, 0, 1.8) + k.chamfer("pedestal", 9.5, 3, 1.8, 4.2), []
    for side in (-1, 1):
        x0, x1 = sorted((side * 13.2, side * 16.0))
        fork += [k.box("fork", x0, 1.0, -5.0, x1, P + 3.2, 5.0), k.box("forkcap", x0, P + 3.2, -3.4, x1, P + 4.6, 3.4)]
        f0, f1 = sorted((side * 8.0, side * 13.2))
        fork.append(k.box("forkfoot", f0, 1.9, -4.6, f1, 4.0, 4.6))
        g0, g1 = sorted((side * 16.0, side * 16.12))
        glow.append(k.box("gfork", g0, 5.0, -0.5, g1, P - 3.6, 0.5))
    k.bone("yaw_pivot", "root", cubes=fork)
    k.bone("glow_fork", "yaw_pivot", cubes=glow)
    k.bone("axle", "yaw_pivot", pivot=(0, P, 0), cubes=k.rod_x("axle", P, 0, -16.6, 16.6, 4.2))
    k.bone("pitch_pivot", "yaw_pivot", pivot=(0, P, 0))
    k.bone("body", "pitch_pivot", pivot=(0, P, 0), cubes=[
        k.box("spine", -2.4, P - 9.0, -9.0, 2.4, P + 10.7, 10.0), k.box("spinecap", -1.7, P + 10.7, -7.0, 1.7, P + 11.8, 7.0)])
    frames = []
    for f in (-11.0, 5.0):  # two clamp frames round all four tubes
        frames += [k.box("clampv", x, P - 10.6, f, x + 1.6, P + 10.6, f + 3.0) for x in (-12.9, 11.3)]
        frames += [k.box("clamph", -11.3, y, f + 0.1, 11.3, y + 1.3, f + 2.9) for y in (P - 10.5, P + 9.2)]
    k.bone("frames", "body", pivot=(0, P, 0), cubes=frames)
    tubes, bores, rings = [], [], []
    for cx, cy in centres:
        tubes += tube_z(k, "tube", R, cx, cy, z0 + 0.5, z1) + tube_z(k, "lip", R + 0.5, cx, cy, z0, z0 + 2.4) + tube_z(k, "tail", R - 1.0, cx, cy, z1 - 0.2, z1 + 1.6)
        bores += tube_z(k, "bore", R - 0.7, cx, cy, z0 - 0.3, z0 + 0.1) + tube_z(k, "tailhole", R - 2.0, cx, cy, z1 + 1.5, z1 + 1.95)
        rings += tube_z(k, "gring", R + 0.15, cx, cy, z0 + 3.4, z0 + 4.2)
    k.bone("tubes", "body", pivot=(0, P, 0), cubes=tubes)
    k.bone("bores", "body", pivot=(0, P, 0), cubes=bores)
    k.bone("glow_rings", "body", pivot=(0, P, 0), cubes=rings)
    for i, (cx, cy) in enumerate(centres):
        k.bone(f"rocket_{i}", "body", pivot=(cx, cy, z0), cubes=tube_z(k, "wshoulder", 3.3, cx, cy, z0 - 2.0, z0 + 1.0)
               + tube_z(k, "wnose", 2.5, cx, cy, z0 - 3.6, z0 - 1.9) + tube_z(k, "wtip", 1.5, cx, cy, z0 - 4.9, z0 - 3.5))
        band = tube_z(k, "wband", 3.42, cx, cy, z0 - 1.5, z0 - 0.6)
        for c in band:  # its ends are 0.12 px rims on the shoulder: no faces there, they would fight the tube's as it slides in
            del c["uv"]["north"], c["uv"]["south"]
        k.bone(f"band_{i}", f"rocket_{i}", pivot=(cx, cy, z0), cubes=band + tube_z(k, "wpoint", 0.6, cx, cy, z0 - 5.75, z0 - 4.8))
    k.bone("sensor", "body", pivot=(0, P + 11.8, -3.5), cubes=[k.box("scope", -1.5, P + 11.8, -6.0, 1.5, P + 14.0, -1.0)])
    k.bone("glow_lens", "sensor", pivot=(0, P + 12.9, -6), cubes=[k.box("glens", -0.9, P + 12.3, -6.12, 0.9, P + 13.5, -6.0)])
    for i, (cx, cy) in enumerate(centres):
        k.bone(f"muzzle_{i}", "body", pivot=(cx, cy, CB_MOUTH))
    k.write("cluster_battery_turret", path, bounds=(5, 4), offset=(0, 1, 0))


def cluster_rocket(path):
    """The Cluster Battery's parent rocket: nearly a block long, the warhead of the tubes on a fat body; origin at its
    centre, nose north (-Z)."""
    k = Kit(64)
    k.bone("root")
    k.bone("body", "root", cubes=tube_z(k, "cbody", 2.9, 0, 0, -4.0, 7.0))
    k.bone("nose", "body", pivot=(0, 0, -4.0), cubes=tube_z(k, "cshoulder", 3.2, 0, 0, -6.0, -3.6) + tube_z(k, "cnose", 2.4, 0, 0, -7.6, -5.9)
           + tube_z(k, "ctip", 1.4, 0, 0, -8.9, -7.5))
    k.bone("band", "body", pivot=(0, 0, -5.0), cubes=tube_z(k, "cband", 3.32, 0, 0, -5.4, -4.4) + tube_z(k, "cpoint", 0.6, 0, 0, -9.8, -8.8))
    k.bone("fins", "body", pivot=(0, 0, 5.0), cubes=[k.box("cfinh", -5.6, -0.25, 3.6, 5.6, 0.25, 7.4), k.box("cfinv", -0.25, -5.6, 3.65, 0.25, 5.6, 7.35)])
    k.bone("glow_nozzle", "body", pivot=(0, 0, 7.0), cubes=tube_z(k, "cnozzle", 1.9, 0, 0, 6.9, 7.8))
    k.write("turret_cluster_rocket", path, bounds=(2, 2), offset=(0, 0, 0))

out = sys.argv[1] if len(sys.argv) > 1 else GEO
gun(f"{out}/gun_turret.geo.json")
machine_gun(f"{out}/machine_gun_turret.geo.json")
autocannon(f"{out}/autocannon_turret.geo.json")
shotgun(f"{out}/shotgun_turret.geo.json")
flak_cannon(f"{out}/flak_cannon_turret.geo.json")
anti_air(f"{out}/anti_air_turret.geo.json")
skyguard(f"{out}/skyguard_turret.geo.json")
sniper(f"{out}/sniper_turret.geo.json")
rocket_launcher(f"{out}/rocket_launcher_turret.geo.json")
rocket(f"{out}/entity/turret_rocket.geo.json")
cluster_battery(f"{out}/cluster_battery_turret.geo.json")
cluster_rocket(f"{out}/entity/turret_cluster_rocket.geo.json")
missile_launcher(f"{out}/missile_launcher_turret.geo.json")
missile(f"{out}/entity/turret_missile.geo.json")
flamethrower(f"{out}/flamethrower_turret.geo.json")
tesla(f"{out}/tesla_turret.geo.json")
thunderhead(f"{out}/thunderhead_turret.geo.json")
laser_rifle(f"{out}/laser_rifle_turret.geo.json")
railgun(f"{out}/railgun_turret.geo.json")
mortar(f"{out}/mortar_turret.geo.json")
mortar_shell(f"{out}/entity/turret_mortar_shell.geo.json")
firestorm(f"{out}/firestorm_turret.geo.json")
oblivion(f"{out}/oblivion_turret.geo.json")
harbinger(f"{out}/harbinger_turret.geo.json")
firestorm_shell(f"{out}/entity/turret_firestorm_shell.geo.json")
repulsor(f"{out}/repulsor_turret.geo.json")
repulsor_dome(f"{out}/repulsor_dome_turret.geo.json")
ion_rifle(f"{out}/ion_rifle_turret.geo.json")
ion_resonator(f"{out}/ion_resonator_turret.geo.json")
plasma_repeater(f"{out}/plasma_repeater_turret.geo.json")
hyperion_array(f"{out}/hyperion_array_turret.geo.json")
reaper(f"{out}/reaper_turret.geo.json")
plasma_cannon(f"{out}/plasma_cannon_turret.geo.json")
supernova_cannon(f"{out}/supernova_cannon_turret.geo.json")
cobblestone_turret(f"{out}/cobblestone_turret.geo.json")
snowball_repeater(f"{out}/snowball_repeater.geo.json")
potato_shotgun(f"{out}/potato_shotgun.geo.json")
arrow_launcher(f"{out}/arrow_launcher.geo.json")
javelin_turret(f"{out}/javelin_turret.geo.json")
javelin_missile(f"{out}/entity/turret_javelin.geo.json")
brood_cannon_turret(f"{out}/brood_cannon_turret.geo.json")
brood_capsule(f"{out}/entity/turret_brood_capsule.geo.json")
brood_spider(f"{out}/entity/brood_spider.geo.json")
hive_carrier_turret(f"{out}/hive_carrier_turret.geo.json")
hive_drone(f"{out}/entity/hive_drone.geo.json")
