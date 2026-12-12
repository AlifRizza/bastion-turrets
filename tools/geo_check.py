#!/usr/bin/env python3
"""Model checks for the Bastion geo files (after ../Xersian/tools/geo_check.py; flicker hunt 2026-11-21).

    python3 tools/geo_check.py                  # every model: faces, z-fighting pairs over every pose
    python3 tools/geo_check.py gun_turret -v    # one model, every pair with the poses it shows up in
    python3 tools/geo_check.py --fix NAME...    # optimize() a geo in place (the blockout kit runs it on every write)
    python3 tools/geo_check.py --compare DIR    # markdown table: DIR (a copy of geo/ from before) against now

- z-fight: two faces of different cubes facing the same way in (nearly) the same plane and overlapping. GeckoLib draws
  both, so they flicker. Faces facing each other in one plane (cubes touching) are inside the model and never show.
- Poses: rest, every keyframe of every clip in animations/<name>.animation.json and the midpoints between them, and
  the bones code turns (WeaponModel: yaw_pivot, pitch_pivot, barrel_cluster, focus_rings, dome_ring, the Javelin doors,
  the rocket slide). In a clip a pair counts only if the gap between the two planes changes slowly enough (1/60 s
  before or after) to stay inside the PLANE_TOL band for DWELL: a keyframe the pose rests on, a part sliding along the
  other's plane. A face sweeping through another's plane (a barrel sliding home, a body scaling up) or a part growing from
  nothing only passes there for a frame or two, and a 0.1 px nudge would just move the crossing elsewhere. Frames where
  either face's bone is scaled under MIN_SCALE across the face (a part popping in or out, a pile squashed flat) are
  left out too: every gap in the part shrinks with it, so no nudge can hold it apart there.
- cull(bones, name): drops faces fully inside another cube of the same bone (never seen in any pose: a bone moves its
  cubes together), or of another bone that never moves against it in any pose, is never hidden by code (WeaponModel,
  TurretBaseModel) and shows in every part item (parts.json) that shows the face's bone. A face on the other cube's
  surface facing the same way is not inside: that is a z-fight, fixed by fix().
Face names in geo coordinates: north -Z, south +Z, east -X, west +X (x mirrored from Blockbench), down -Y, up +Y.
Needs numpy and shapely.
"""
import copy
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
from shapely.geometry import Polygon

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bastion"
GEO = ASSETS / "geo"
ANIMATIONS = ASSETS / "animations"
HOLD = 1 / 60  # s: one frame at 60 fps
DWELL = 3 / 60  # s: a z-fight shorter than three frames does not show as flicker
MIN_SCALE = 0.5
PLANE_TOL = 0.05  # px: closer than this in depth flickers at a distance
AREA_TOL = 0.01  # px²
NUDGE = 0.1  # px: how far fix() moves a face out of its neighbour's plane
MAX_MOVES = 3  # NUDGE steps a face may move in all: past 0.3 px the look starts to change
LAST_RESORT = 4  # ... unless no step up to MAX_MOVES clears it (a stack with no free slot left)
EPS = 1e-4
FACES = {"east": (0, 0), "west": (0, 1), "down": (1, 0), "up": (1, 1), "north": (2, 0), "south": (2, 1)}
# Bones code turns or slides (WeaponModel), with the values sampled; degrees, px.
CODE_POSES = {
    "yaw_pivot": ("rotation", 1, (15, 30, 45, 60, 90, 135, 180, -45, -90)),
    "pitch_pivot": ("rotation", 0, (-60, -30, -15, 15, 30, 45, 60, 90)),
    "barrel_cluster": ("rotation", 2, (15, 30, 45, 60, 90, 120)),
    "focus_rings": ("rotation", 2, (15, 30, 45, 60, 90)),
    "dome_ring": ("rotation", 1, (15, 30, 45, 60, 90)),
    "door_l": ("rotation", 2, (-90, -60, -30, 30, 60, 90)),
    "door_r": ("rotation", 2, (-90, -60, -30, 30, 60, 90)),
    **{f"rocket_{i}": ("position", 2, (-6, -3, -1, 1, 3, 6)) for i in range(4)},
}


# --- transforms (GeckoLib, in geo coordinates; formulas checked against Blockbench in ../Xersian/tools/grazer_boxes.py) ---

def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def rotation(deg):
    """x and z turn the other way round from right-handed, y the right-handed way; x first, then y, then z."""
    x, y, z = (math.radians(v) for v in deg)
    return rz(-z) @ ry(y) @ rx(-x)


def affine(rot, pivot, pos, scale=(1, 1, 1)):
    """T(pos) . T(pivot) . R . S . T(-pivot)."""
    m = np.eye(4)
    m[:3, :3] = rot @ np.diag(scale)
    m[:3, 3] = np.array(pivot) - m[:3, :3] @ np.array(pivot) + np.array(pos)
    return m


def world_matrices(bones, frame):
    by_name = {b["name"]: b for b in bones}
    out = {}

    def get(name):
        if name not in out:
            b = by_name[name]
            ch = frame.get(name, {})
            rot = np.array(b.get("rotation", [0, 0, 0]), float) + np.array(ch.get("rotation", [0, 0, 0]), float)
            m = affine(rotation(rot), b["pivot"], ch.get("position", [0, 0, 0]), ch.get("scale", [1, 1, 1]))
            out[name] = get(b["parent"]) @ m if "parent" in b else m
        return out[name]

    for b in bones:
        get(b["name"])
    return out


def cube_matrix(c):
    """Cube space -> bone space: the cube's own rotation around its pivot."""
    return affine(rotation(c["rotation"]), c["pivot"], [0, 0, 0]) if "rotation" in c else np.eye(4)


def transform(m, pts):
    return (m[:3, :3] @ pts.T).T + m[:3, 3]


def face_quad(c, name):
    """The face's 4 corners in cube space and its outward normal."""
    lo = np.array(c["origin"], float)
    hi = lo + np.array(c["size"], float)
    axis, side = FACES[name]
    u, v = [a for a in range(3) if a != axis]
    pts = []
    for du, dv in ((0, 0), (1, 0), (1, 1), (0, 1)):
        p = lo.copy()
        p[axis] = hi[axis] if side else lo[axis]
        p[u] = hi[u] if du else lo[u]
        p[v] = hi[v] if dv else lo[v]
        pts.append(p)
    n = np.zeros(3)
    n[axis] = 1 if side else -1
    return np.array(pts), n


# --- poses -----------------------------------------------------------------------------------

def sample(channel, t):
    """A keyframe channel ({time: [x, y, z]}, linear) at time t."""
    if isinstance(channel, list):
        return channel
    keys = sorted(channel, key=float)
    times = [float(k) for k in keys]
    if t <= times[0]:
        return channel[keys[0]]
    for i in range(1, len(times)):
        if t <= times[i]:
            a, b = np.array(channel[keys[i - 1]], float), np.array(channel[keys[i]], float)
            f = (t - times[i - 1]) / (times[i] - times[i - 1])
            return list(a + (b - a) * f)
    return channel[keys[-1]]


def poses(name, bones):
    """(label, frame, nearby frames) for every pose to check: frame = {bone: {"rotation"|"position"|"scale": [x, y, z]}};
    nearby = the clip HOLD s before and after (none for a pose that holds: rest and code poses)."""
    out = [("rest", {}, [])]
    path = ANIMATIONS / f"{name}.animation.json"
    if path.exists():
        for clip, data in json.loads(path.read_text())["animations"].items():
            channels = data.get("bones", {})
            times = sorted({float(t) for ch in channels.values() for v in ch.values() if isinstance(v, dict) for t in v})
            times = sorted(set(times) | {(a + b) / 2 for a, b in zip(times, times[1:])}) or [0.0]
            at = lambda t: {bn: {k: sample(v, t) for k, v in ch.items()} for bn, ch in channels.items()}
            length, loop = float(data.get("animation_length", times[-1])), data.get("loop", False)

            def nearby(t):
                """The clip 1/60 s before and after t: across the loop seam, held on the last frame, or nothing
                (a clip that just started, or one that ended and gives the bones back)."""
                out = []
                if t - HOLD >= 0 or loop is True:
                    out.append(at(t - HOLD if t - HOLD >= 0 else length + t - HOLD))
                if t + HOLD <= length or loop is True or loop == "hold_on_last_frame":
                    out.append(at(t + HOLD if t + HOLD <= length else (t + HOLD - length if loop is True else t)))
                return out

            for t in times:
                out.append((f"{clip.split('.')[-1]}@{t:g}", at(t), nearby(t)))
    names = {b["name"] for b in bones}
    for bone, (key, axis, values) in CODE_POSES.items():
        if bone in names:
            for value in values:
                vec = [0, 0, 0]
                vec[axis] = value
                out.append((f"{bone}.{key}{'xyz'[axis]}={value}", {bone: {key: vec}}, []))
    return out


# --- checks ----------------------------------------------------------------------------------

def world_faces(bones, frame):
    mats = world_matrices(bones, frame)
    out = []
    for b in bones:
        for ci, c in enumerate(b.get("cubes", [])):
            m = mats[b["name"]] @ cube_matrix(c)
            for fname in FACES:
                axis = FACES[fname][0]
                if fname in c.get("uv", {}) and all(c["size"][a] > EPS for a in range(3) if a != axis):  # a flat cube's edge faces are lines
                    pts, n = face_quad(c, fname)
                    out.append(((b["name"], ci, fname), transform(m, pts), m[:3, :3] @ n))
    return out


def plane_polygon(origin, n, pts):
    e1 = pts[1] - pts[0]
    e1 = e1 / np.linalg.norm(e1)
    e2 = np.cross(n, e1)
    return lambda q: Polygon([((p - origin) @ e1, (p - origin) @ e2) for p in q])


def zfights(bones, frame, tol=PLANE_TOL):
    """[(area, gap, face_a, face_b, scale_a, scale_b)] in this pose; face = (bone, cube index, face name), gap = how
    far b's plane is in front of a's (0 <= gap <= tol), scale = how much the pose scales each face's cube across it
    (a NUDGE there moves the face NUDGE * scale)."""
    faces = [f for f in world_faces(bones, frame) if np.linalg.norm(f[2]) > 1e-6]  # scale 0 hides a bone
    # group by direction, then sweep along the plane offset
    groups = {}
    for key, pts, n in faces:
        scale = float(np.linalg.norm(n))
        n = n / scale
        groups.setdefault(tuple(np.round(n, 3)), []).append((float(pts[0] @ n), key, pts, n, scale))
    found = []
    for members in groups.values():
        members.sort(key=lambda m: m[0])
        for i, (di, ki, pi, ni, si) in enumerate(members):
            to2d = None
            for dj, kj, pj, nj, sj in members[i + 1:]:
                if dj - di > tol:
                    break
                if ki[:2] == kj[:2] or ni @ nj < 0.9999:
                    continue
                to2d = to2d or plane_polygon(pi[0], ni, pi)
                area = to2d(pi).intersection(to2d(pj)).area
                if area > AREA_TOL:
                    found.append((area, dj - di, ki, kj, si, sj))
    return found


def gap(faces, a, b):
    """Signed distance from face a's plane to face b's, or None when they no longer face the same way."""
    if a not in faces or b not in faces:
        return None
    (pa, na), (pb, nb) = faces[a], faces[b]
    na, nb = na / np.linalg.norm(na), nb / np.linalg.norm(nb)
    return (pb[0] - pa[0]) @ na if na @ nb >= 0.9999 else None


def all_zfights(name, bones, tol=PLANE_TOL, gaps=False):
    """{(face_a, face_b): [pose labels]} over every pose; gaps=True: [(label, gap from a's plane to b's)] instead."""
    pairs = {}
    for label, frame, nearby in poses(name, bones):
        found = zfights(bones, frame, tol)
        if "@" in label:
            found = [z for z in found if min(z[4], z[5]) >= MIN_SCALE]
        if found and (nearby or "@" in label):
            now = {k: (p, n) for k, p, n in world_faces(bones, frame)}
            near = [{k: (p, n) for k, p, n in world_faces(bones, f)} for f in nearby]

            def held(a, b):
                """The gap changes slowly enough, before or after, to stay inside the PLANE_TOL band for DWELL (also for
                a gap outside the band: fix() needs those to keep a nudged face from landing on them)."""
                g0 = gap(now, a, b)
                return any(g is not None and abs(g - g0) / HOLD * DWELL <= 2 * PLANE_TOL for g in (gap(f, a, b) for f in near))

            found = [z for z in found if held(z[2], z[3])]
        for area, depth, a, b, sa, sb in found:
            if a > b:
                a, b, depth, sa, sb = b, a, -depth, sb, sa
            pairs.setdefault((a, b), []).append((label, depth, sa, sb) if gaps else label)
    return pairs


def inside(o, pts):
    """Every point within cube o (pts in o's bone space)."""
    local = transform(np.linalg.inv(cube_matrix(o)), pts)
    lo = np.array(o["origin"], float)
    hi = lo + np.array(o["size"], float)
    return bool(np.all(local >= lo - EPS) and np.all(local <= hi + EPS)), local, lo, hi


def hidden(c, fname, o, rel=None):
    """Face fname of cube c never shows because cube o encloses it (o in the same bone, or in a bone placed by rel:
    o's bone space -> c's); a face lying on o's surface and facing the same way as that surface is a z-fight, not
    hidden."""
    pts, n = face_quad(c, fname)
    to_o = np.linalg.inv(rel) if rel is not None else np.eye(4)
    pts = transform(to_o @ cube_matrix(c), pts)
    ok, local, lo, hi = inside(o, pts)
    if not ok:
        return False
    nl = np.linalg.inv(cube_matrix(o))[:3, :3] @ ((to_o @ cube_matrix(c))[:3, :3] @ n)
    axis = int(np.argmax(np.abs(nl)))
    if abs(abs(nl[axis]) - 1) < 1e-6:
        bound = hi[axis] if nl[axis] > 0 else lo[axis]
        if np.all(np.abs(local[:, axis] - bound) < EPS):
            return False  # on o's face, facing out with it
    return True


# Bones the renderers hide by code (WeaponModel, TurretBaseModel), with all their children: never a cover.
HIDDEN_BY_CODE = re.compile(r"(armor_t2|fins_t3|mk2_[a-z0-9_]+|missile_\d+|dock_\d+|build_\d+(_\d+)?|glow_build_\d+_lit|glow_coil_\d+|rocket_\d+)$")
PARTS = ASSETS / "parts.json"


_COVERS = {}


def covers(name, bones):
    """{bone: [(other bone that may hide its faces, its space -> this bone's)]}: never moved against it in any pose,
    never hidden by code, shown in every part item that shows it. Depends on bones and poses only, not on cube sizes."""
    key = (name, json.dumps([[b["name"], b.get("parent"), b["pivot"], b.get("rotation")] for b in bones]))
    if key not in _COVERS:
        _COVERS[key] = _covers(name, bones)
    return _COVERS[key]


def _covers(name, bones):
    by_name = {b["name"]: b for b in bones}

    def hideable(n):
        while n:
            if HIDDEN_BY_CODE.match(n):
                return True
            n = by_name[n].get("parent")
        return False

    shows = [set(p["bones"]) for p in json.loads(PARTS.read_text()).values() if p["model"] == name] if PARTS.exists() else []
    frames = [world_matrices(bones, frame) for _, frame, _ in poses(name, bones)]
    names = [b["name"] for b in bones if b.get("cubes")]
    flat = {n for m in frames for n in names if abs(np.linalg.det(m[n][:3, :3])) < 1e-9}  # scaled to nothing in a clip
    inv = [{n: np.linalg.inv(m[n]) for n in names if n not in flat} for m in frames]
    out = {}
    for a in names:
        for c in names:
            if c == a or a in flat or c in flat or hideable(c) or any(a in s and c not in s for s in shows):
                continue
            rest = inv[0][a] @ frames[0][c]
            if all(np.allclose(i[a] @ m[c], rest, atol=1e-5) for i, m in zip(inv[1:], frames[1:])):
                out.setdefault(a, []).append((c, rest))
    return out


def region(f):
    return tuple(f["uv"]) + tuple(f["uv_size"])


def paint_owners(bones):
    """{UV region: (bone, cube index, face) of the first face using it}: tools/gen_textures.py paints a region shared by
    several faces the way its first face wants (that bone's material; tops brighter, bottoms darker), in bone, cube and
    face order, so that face has to stay (cull() keeps it, hidden or not) while other faces use the region."""
    owners = {}
    for b in bones:
        for ci, c in enumerate(b.get("cubes", [])):
            for fname, f in c.get("uv", {}).items():
                owners.setdefault(region(f), (b["name"], ci, fname))
    return owners


def cull(bones, name=None, owners=None):
    """Drops every face fully inside another cube of the same bone (and, given the model's name, of a bone that covers
    it: covers()), except the face that paints a region other faces still use (paint_owners(), taken before any cull);
    returns how many."""
    dropped = 0
    other = covers(name, bones) if name else {}
    by_name = {b["name"]: b for b in bones}
    for b in bones:
        if "cubes" in b:
            b["cubes"] = [copy.deepcopy(c) for c in b["cubes"]]  # a generator may list one cube object twice
    shared = {}
    for b in bones:
        for c in b.get("cubes", []):
            for f in c.get("uv", {}).values():
                shared[region(f)] = shared.get(region(f), 0) + 1
    for b in bones:
        cubes = b.get("cubes", [])
        gone = []
        for ci, c in enumerate(cubes):
            for f in c.get("uv", {}):
                if any(hidden(c, f, o) for oi, o in enumerate(cubes) if oi != ci) or any(
                        hidden(c, f, o, rel) for cover, rel in other.get(b["name"], []) for o in by_name[cover]["cubes"]):
                    gone.append((ci, c, f))
        for ci, c, f in gone:
            key = region(c["uv"][f])
            if owners and owners.get(key) == (b["name"], ci, f) and shared.get(key, 0) > 1:
                continue  # the face that paints a region other faces use: the paint stays as it was
            del c["uv"][f]
            dropped += 1
    return dropped


# --- fixes ----------------------------------------------------------------------------------

OPPOSITE = {"east": "west", "west": "east", "up": "down", "down": "up", "north": "south", "south": "north"}
UV_KIND = {"north": "ns", "south": "ns", "east": "ew", "west": "ew", "up": "ud", "down": "ud"}


def face_dims(size, fname):
    """uv_size of a face as the blockout kit lays it out (tools/blockout/kit.py Kit.box)."""
    sx, sy, sz = size
    return {"ns": (sx, sy), "ew": (sz, sy), "ud": (sx, sz)}[UV_KIND[fname]]


class Atlas:
    """Free texture space for faces that grow (merged cubes): first spot, row by row, with a 1-texel gap."""

    def __init__(self, bones, width, height):
        self.used = np.zeros((height, width), bool)
        for b in bones:
            for c in b.get("cubes", []):
                for f in c.get("uv", {}).values():
                    (u, v), (w, h) = f["uv"], f["uv_size"]
                    self.take(math.floor(min(u, u + w)), math.floor(min(v, v + h)),
                              math.ceil(max(u, u + w)), math.ceil(max(v, v + h)))

    def take(self, x0, y0, x1, y1):
        self.used[max(0, y0 - 1):y1 + 1, max(0, x0 - 1):x1 + 1] = True

    def place(self, w, h):
        w, h = max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))
        rows, cols = self.used.shape
        for y in range(rows - h + 1):
            for x in range(cols - w + 1):
                if not self.used[y:y + h, x:x + w].any():
                    self.take(x, y, x + w, y + h)
                    return [x, y]
        raise ValueError(f"no room for a {w}x{h} face in the texture")


def r4(v):
    return round(float(v), 4)


def merge(bones, width, height):
    """Joins two cubes of one bone that share their UV (one blockout tag), turn alike and make one box together:
    equal in two axes, touching or overlapping in the third. Faces along the joined axis get a new UV region."""
    atlas = None
    merged = 0
    for b in bones:
        cubes = b.get("cubes", [])
        again = True
        while again:
            again = False
            for i in range(len(cubes)):
                for j in range(i + 1, len(cubes)):
                    a, c = cubes[i], cubes[j]
                    if a["uv"] != c["uv"] or a.get("rotation") != c.get("rotation") or a.get("pivot") != c.get("pivot"):
                        continue
                    alo, clo = np.array(a["origin"], float), np.array(c["origin"], float)
                    ahi, chi = alo + np.array(a["size"], float), clo + np.array(c["size"], float)
                    same = [abs(alo[k] - clo[k]) < EPS and abs(ahi[k] - chi[k]) < EPS for k in range(3)]
                    if sum(same) != 2:
                        continue
                    k = same.index(False)
                    if ahi[k] < clo[k] - EPS or chi[k] < alo[k] - EPS:
                        continue
                    lo, hi = np.minimum(alo, clo), np.maximum(ahi, chi)
                    joined = copy.deepcopy(a)
                    joined["origin"], joined["size"] = [r4(v) for v in lo], [r4(v) for v in hi - lo]
                    atlas = atlas or Atlas(bones, width, height)
                    regions = {}
                    for fname, f in joined["uv"].items():
                        if FACES[fname][0] == k:
                            continue  # the end caps keep their size and their paint
                        w, h = face_dims(joined["size"], fname)
                        kind = UV_KIND[fname]
                        if kind not in regions:
                            regions[kind] = atlas.place(w, h)
                        f["uv"], f["uv_size"] = list(regions[kind]), [r4(w), r4(h)]
                    cubes[i] = joined
                    del cubes[j]
                    merged += 1
                    again = True
                    break
                if again:
                    break
    return merged


def move_face(c, fname, outward):
    """Pushes a face NUDGE px out of its cube (outward) or into it."""
    axis, side = FACES[fname]
    step = NUDGE if outward else -NUDGE
    origin, size = list(c["origin"]), list(c["size"])
    size[axis] += step
    if not side:
        origin[axis] -= step
    c["origin"], c["size"] = [r4(v) for v in origin], [r4(v) for v in size]


def fix(name, bones, rounds=20, moves=None, owners=None):
    """Takes every z-fight out of every pose by moving faces along their normal in NUDGE steps, at most MAX_MOVES from
    where they started (LAST_RESORT when nothing else clears a face). Faces that z-fight are ranked front to back as
    they stand (glow first, then the face a hair in front, then on an exact tie the smaller one) and each group of faces
    that z-fight together gets the smallest steps (solve()) that keep every face clear of the faces near it and keep the
    order between bones (a bore in front of its barrel, glow in front), and as far as it can the order within a bone (the
    face that showed before still shows). A cube too thin to sink shifts instead. Hidden faces are culled every round.
    Returns the pairs left."""
    by_name = {b["name"]: b for b in bones}
    moves = {} if moves is None else moves
    shift = {}  # face -> NUDGE steps moved so far, + outward

    def cube(f):
        return by_name[f[0]]["cubes"][f[1]]

    def area(f):
        c = cube(f)
        u, v = [a for a in range(3) if a != FACES[f[2]][0]]
        return c["size"][u] * c["size"][v]

    def glow(f):
        return f[0].startswith("glow")

    reach = 2 * MAX_MOVES * NUDGE + PLANE_TOL  # two faces moving apart or together
    owners = owners or paint_owners(bones)
    for _ in range(rounds):
        cull(bones, name, owners)
        near = all_zfights(name, bones, reach, gaps=True)
        gaps = {}  # face -> [(other face, gap from face's plane to the other's)]
        partners = {}
        for (a, b), seen in near.items():
            for label, g, sa, sb in seen:
                gaps.setdefault(a, []).append((b, g, sa, sb))
                gaps.setdefault(b, []).append((a, -g, sb, sa))
                if abs(g) <= PLANE_TOL:
                    partners.setdefault(a, set()).add(b)
                    partners.setdefault(b, set()).add(a)
        if not partners:
            return {}
        offset = {}
        rest = {k: (p, n / np.linalg.norm(n)) for k, p, n in world_faces(bones, {})}

        def depth(f):
            p, n = rest.get(f, (None, None))
            return float(p[0] @ n) if p is not None else 0.0

        # Front to back as things stand: glow first, then whichever is a hair in front (the face that showed most of
        # the time), then on an exact tie the smaller face (a detail flush with a panel stays seen).
        rank = {f: i for i, f in enumerate(sorted(partners, key=lambda f: (not glow(f), -round(depth(f), 4), area(f), f)))}

        def kind(f, n, g):
            """2: the order of f and n must hold (another bone, or glow against non-glow: a bore set in a barrel's
            mouth, a glow strip); 1: it should (one bone, a hair apart: a stack whose top face shows); 0: no order (an
            exact tie in one bone: a ring)."""
            if glow(f) != glow(n) or f[0] != n[0]:
                return 2
            return 1 if abs(g) > 1e-4 else 0

        def side_ok(f, n, left):
            return left > PLANE_TOL if rank[n] < rank[f] else left < -PLANE_TOL

        def steps(f):
            """Offsets f may take this round, nearest first, its own side first."""
            thick = cube(f)["size"][FACES[f[2]][0]]
            big = max(partners[f], key=lambda n: (area(n), n))
            way = 1 if rank[f] < rank[big] else -1
            out = []
            back = offset.get(f[:2] + (OPPOSITE[f[2]],), 0)  # its back face's step, if a group before chose one
            for o in sorted(range(-LAST_RESORT, LAST_RESORT + 1), key=lambda o: (abs(o), -o * way)):
                # never sink a cube thinner than 0.05 px (both faces of a crossed blade would, and cancel out)
                if abs(shift.get(f, 0) + o) <= LAST_RESORT and not (o < 0 and thick + (o + back) * NUDGE < 0.05):
                    out.append(o)
            return out

        def solve(group, hard=True):
            """Offsets for one group of faces that z-fight with each other: depth-first, front face first, every face
            clear of every face near it (the rest of the model stays put this round) and the order of kind 2 kept;
            fewest kind-1 orders broken, then the smallest largest step, then the fewest steps. None if none fits.
            hard=False: a kind-2 order may break too (counted as 100 kind-1 ones), only clearance is a must."""
            group = sorted(group, key=lambda f: rank[f])
            inside = set(group)
            domains = {}
            for f in group:
                ok = []
                for o in steps(f):
                    if all(abs(g - o * sf * NUDGE) > PLANE_TOL for n, g, sf, sn in gaps[f] if n not in inside):
                        ok.append(o)
                domains[f] = ok
            best = [None, (1e9,)]
            chosen = {}
            budget = [60000]

            def cost_of(f, o):
                """Kind-1 orders o breaks against the faces already chosen, or None if it breaks a hard rule."""
                broken = 0
                for n, g, sf, sn in gaps[f]:
                    if n not in chosen:
                        continue
                    left = g - (o * sf - chosen[n] * sn) * NUDGE
                    if abs(left) <= PLANE_TOL:
                        return None
                    if abs(g) <= PLANE_TOL:
                        k = kind(f, n, g)
                        if k and not side_ok(f, n, left):
                            if k == 2 and hard:
                                return None
                            broken += 100 if k == 2 else 1
                return broken

            def dfs(i, broken, worst, total):
                budget[0] -= 1
                if budget[0] < 0:
                    return
                if (broken, worst, total) >= best[1]:
                    return
                if i == len(group):
                    best[0], best[1] = dict(chosen), (broken, worst, total)
                    return
                f = group[i]
                for o in domains[f]:
                    c = cost_of(f, o)
                    if c is None:
                        continue
                    chosen[f] = o
                    dfs(i + 1, broken + c, max(worst, abs(o) + (abs(o) > MAX_MOVES) * 10), total + abs(o))
                    del chosen[f]

            dfs(0, 0, 0, 0)
            return best[0]

        # groups: faces linked by z-fights this round
        seen, groups = set(), []
        for f in sorted(partners, key=lambda f: rank[f]):
            if f in seen:
                continue
            stack, group = [f], []
            seen.add(f)
            while stack:
                x = stack.pop()
                group.append(x)
                for n in partners[x]:
                    if n not in seen:
                        seen.add(n)
                        stack.append(n)
            groups.append(group)
        for group in groups:
            offset.update(solve(group) or solve(group, hard=False) or {f: 0 for f in group})
        # a face sinking deeper than its cube is thick: the back face comes out by as much, so the cube shifts
        for f, o in list(offset.items()):
            back = f[:2] + (OPPOSITE[f[2]],)
            thick = cube(f)["size"][FACES[f[2]][0]]
            need = math.ceil(round((0.05 - thick - o * NUDGE) / NUDGE, 6))
            if o < 0 and offset.get(back, 0) < need:
                offset[back] = need
        changed = False
        for f, o in offset.items():
            if not o:
                continue
            for _ in range(abs(o)):
                move_face(cube(f), f[2], outward=o > 0)
            shift[f] = shift.get(f, 0) + o
            moves[f] = moves.get(f, 0) + abs(o)
            changed = True
        if not changed:
            break
    return all_zfights(name, bones)


def optimize(name, bones, width, height):
    """merge, cull and fix; returns (merged, z-fights left)."""
    merged = merge(bones, width, height)
    owners = paint_owners(bones)  # after merge(): it renumbers cubes and gives joined faces regions of their own
    left = fix(name, bones, owners=owners)
    cull(bones, name, owners)
    return merged, left


def counts(bones):
    cubes = [c for b in bones for c in b.get("cubes", [])]
    return len(cubes), sum(len(c.get("uv", {})) for c in cubes)


def load(name):
    return json.loads((GEO / f"{name}.geo.json").read_text())


def names():
    return sorted(str(p.relative_to(GEO))[:-len(".geo.json")] for p in GEO.rglob("*.geo.json"))


def optimize_file(name, path=None):
    """optimize() the geo at path (default: the asset); returns (cubes, faces, merged, pairs left) after."""
    path = Path(path or GEO / f"{name}.geo.json")
    data = json.loads(path.read_text())
    geo = data["minecraft:geometry"][0]
    d = geo["description"]
    merged, left = optimize(name, geo["bones"], d["texture_width"], d["texture_height"])
    path.write_text(json.dumps(data, indent="\t"))
    return (*counts(geo["bones"]), merged, len(left))


def largest_move(old, new):
    """How far (px) any face of a cube moved: each new cube against the closest old cube of its bone that turns alike
    (a joined cube against the longer of its two halves)."""
    worst = 0.0
    olds = {b["name"]: b.get("cubes", []) for b in old}
    for b in new:
        for c in b.get("cubes", []):
            lo, hi = np.array(c["origin"]), np.array(c["origin"]) + np.array(c["size"])
            alike = [(np.array(o["origin"]), np.array(o["origin"]) + np.array(o["size"])) for o in olds[b["name"]]
                     if o.get("rotation") == c.get("rotation") and o.get("pivot") == c.get("pivot")]
            boxes = alike + [(np.minimum(p[0], q[0]), np.maximum(p[1], q[1])) for i, p in enumerate(alike) for q in alike[i + 1:]]
            best = min((max(np.abs(lo - olo).max(), np.abs(hi - ohi).max()) for olo, ohi in boxes), default=0.0)
            worst = max(worst, best)
    return worst


def compare(before_dir):
    print("| Model | Cubes | Faces | Z-fight pairs | Largest face move |")
    print("|---|---|---|---|---|")
    for name in names():
        old = json.loads((Path(before_dir) / f"{name}.geo.json").read_text())["minecraft:geometry"][0]["bones"]
        new = load(name)["minecraft:geometry"][0]["bones"]
        (c0, f0), (c1, f1) = counts(old), counts(new)
        z0, z1 = len(all_zfights(name, old)), len(all_zfights(name, new))
        print(f"| {name} | {c0} → {c1} | {f0} → {f1} | {z0} → {z1} | {largest_move(old, new):.2f} px |", flush=True)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("-")]
    verbose = "-v" in sys.argv
    if "--compare" in sys.argv:
        compare(args[0])
        return 0
    if "--fix" in sys.argv:
        bad = 0
        for name in args:
            cubes, faces, merged, left = optimize_file(name)
            bad += left
            print(f"{name}: {cubes} cubes, {faces} faces, {merged} merged, {left} z-fighting pairs left")
        return 1 if bad else 0
    total = 0
    for name in args or names():
        bones = load(name)["minecraft:geometry"][0]["bones"]
        cubes, faces = counts(bones)
        pairs = all_zfights(name, bones)
        total += len(pairs)
        print(f"{name}: {cubes} cubes, {faces} faces, {len(pairs)} z-fighting pairs")
        if verbose:
            for (a, b), labels in sorted(pairs.items()):
                print(f"  {a[0]}[{a[1]}].{a[2]} ~ {b[0]}[{b[1]}].{b[2]}: {', '.join(labels[:4])}{' ...' if len(labels) > 4 else ''}")
    print(f"total: {total} z-fighting pairs")
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main())
