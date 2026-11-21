#!/usr/bin/env python3
"""Software render of a Bastion geo with its texture, for before/after checks of model edits (2026-11-21).

    python3 tools/geo_render.py gun_turret out.png              # 4 views (north, east, south, west), rest pose
    python3 tools/geo_render.py gun_turret out.png --before old.geo.json old.png
        # rows: before, after, difference (red = changed pixels), and the share of changed pixels per view

Orthographic, z-buffered, nearest texel, both sides of every face drawn (GeckoLib's no-cull), every bone shown (tier and
reload bones too), the emissive texture added in the model glow colour. Texel orientation per face is this tool's own,
the same before and after: good for comparing, not for judging a texture's direction.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import geo_check  # noqa: E402

TEXTURES = geo_check.ASSETS / "textures"
SIZE = 320
ELEVATION = 25  # degrees above the horizon
GLOW = np.array([0x4F, 0xD8, 0xFF]) / 255  # EmissiveLayer.MODEL_GLOW
LIGHT = np.array([0.4, 0.85, 0.35]) / np.linalg.norm([0.4, 0.85, 0.35])


def texture(name):
    base = name.split("/")[-1]
    for folder in (("entity", "block", "item") if name.startswith("entity/") else ("block", "item", "entity")):
        path = TEXTURES / folder / f"{base}.png"
        if path.exists():
            img = np.asarray(Image.open(path).convert("RGBA"), float) / 255
            glow = TEXTURES / folder / f"{base}_e.png"
            e = np.asarray(Image.open(glow).convert("RGBA"), float) / 255 if glow.exists() else None
            return img, e
    raise FileNotFoundError(f"no texture for {name}")


def faces(geo):
    """(corners 4x3, normal, uv origin, uv size) for every face with a UV, in the rest pose."""
    bones = geo["bones"]
    mats = geo_check.world_matrices(bones, {})
    out = []
    for b in bones:
        for c in b.get("cubes", []):
            m = mats[b["name"]] @ geo_check.cube_matrix(c)
            for fname, f in c.get("uv", {}).items():
                pts, n = geo_check.face_quad(c, fname)
                out.append((geo_check.transform(m, pts), m[:3, :3] @ n, f["uv"], f["uv_size"], fname))
    return out


def camera(azimuth):
    a, e = math.radians(azimuth), math.radians(ELEVATION)
    turn = np.array([[math.cos(a), 0, -math.sin(a)], [0, 1, 0], [math.sin(a), 0, math.cos(a)]])
    tilt = np.array([[1, 0, 0], [0, math.cos(e), -math.sin(e)], [0, math.sin(e), math.cos(e)]])  # from above
    return tilt @ turn  # x right, y up, z toward the viewer


def frame(points, azimuth):
    """Scale and centre of one view, kept for the after image so before and after line up."""
    p = points @ camera(azimuth).T
    lo, hi = p[:, :2].min(0), p[:, :2].max(0)
    return (SIZE - 16) / max(hi - lo), (lo + hi) / 2


def render(face_list, tex, glow, azimuth, scale, centre):
    rot = camera(azimuth)
    img = np.zeros((SIZE, SIZE, 3)) + 0.12
    depth = np.full((SIZE, SIZE), -np.inf)
    th, tw = tex.shape[:2]
    for pts, n, (u, v), (w, h), fname in face_list:
        p = pts @ rot.T
        sx = (p[:, 0] - centre[0]) * scale + SIZE / 2
        sy = SIZE / 2 - (p[:, 1] - centre[1]) * scale
        nn = n / (np.linalg.norm(n) or 1)
        shade = 0.45 + 0.55 * abs(nn @ LIGHT)
        for tri, st in (((0, 1, 2), ((0, 0), (1, 0), (1, 1))), ((0, 2, 3), ((0, 0), (1, 1), (0, 1)))):
            x, y, z = sx[list(tri)], sy[list(tri)], p[list(tri), 2]
            x0, x1 = max(int(math.floor(x.min())), 0), min(int(math.ceil(x.max())), SIZE - 1)
            y0, y1 = max(int(math.floor(y.min())), 0), min(int(math.ceil(y.max())), SIZE - 1)
            if x0 > x1 or y0 > y1:
                continue
            gy, gx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + 0.5
            d = (y[1] - y[2]) * (x[0] - x[2]) + (x[2] - x[1]) * (y[0] - y[2])
            if abs(d) < 1e-9:
                continue
            l0 = ((y[1] - y[2]) * (gx - x[2]) + (x[2] - x[1]) * (gy - y[2])) / d
            l1 = ((y[2] - y[0]) * (gx - x[2]) + (x[0] - x[2]) * (gy - y[2])) / d
            l2 = 1 - l0 - l1
            inside = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
            if not inside.any():
                continue
            zz = l0 * z[0] + l1 * z[1] + l2 * z[2]
            s = l0 * st[0][0] + l1 * st[1][0] + l2 * st[2][0]
            t = l0 * st[0][1] + l1 * st[1][1] + l2 * st[2][1]
            tx = np.clip((u + s * w).astype(int), 0, tw - 1)
            ty = np.clip((v + t * h).astype(int), 0, th - 1)
            texel = tex[ty, tx]
            ok = inside & (texel[..., 3] > 0.5) & (zz > depth[y0:y1 + 1, x0:x1 + 1])
            colour = texel[..., :3] * shade
            if glow is not None:
                a = glow[ty, tx, 3:4]
                colour = colour * (1 - a) + GLOW * a
            depth[y0:y1 + 1, x0:x1 + 1][ok] = zz[ok]
            img[y0:y1 + 1, x0:x1 + 1][ok] = colour[ok]
    return img


VIEWS = (0, 90, 180, 270)  # looking from north, east, south, west


def views(name, geo, tex, glow, frames=None):
    fl = faces(geo)
    if frames is None:
        points = np.concatenate([f[0] for f in fl])
        frames = [frame(points, az) for az in VIEWS]
    return [render(fl, tex, glow, az, *fr) for az, fr in zip(VIEWS, frames)], frames


def save(rows, path):
    sheet = np.concatenate([np.concatenate(r, axis=1) for r in rows], axis=0)
    Image.fromarray((np.clip(sheet, 0, 1) * 255).round().astype(np.uint8)).save(path)


def compare(name, before_geo, after_geo, before_tex, after_tex, path):
    """Saves before / after / difference rows; returns the share of changed pixels per view."""
    before, frames = views(name, before_geo, *before_tex)
    after, _ = views(name, after_geo, *after_tex, frames=frames)
    diffs, shares = [], []
    for b, a in zip(before, after):
        changed = np.abs(b - a).max(-1) > 0.08
        shares.append(float(changed.mean()))
        d = b * 0.35
        d[changed] = [1, 0.15, 0.15]
        diffs.append(d)
    save([before, after, diffs], path)
    return shares


def main():
    name, out = sys.argv[1], sys.argv[2]
    geo = geo_check.load(name)["minecraft:geometry"][0]
    tex = texture(name)
    if "--before" in sys.argv:
        i = sys.argv.index("--before")
        old_geo = json.loads(Path(sys.argv[i + 1]).read_text())["minecraft:geometry"][0]
        old_tex = (np.asarray(Image.open(sys.argv[i + 2]).convert("RGBA"), float) / 255, tex[1])
        print(name, ["%.4f" % s for s in compare(name, old_geo, geo, old_tex, tex, out)])
    else:
        imgs, _ = views(name, geo, *tex)
        save([imgs], out)


if __name__ == "__main__":
    main()
