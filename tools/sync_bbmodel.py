#!/usr/bin/env python3
"""Rebuilds the cubes of each blockbench/*.bbmodel from its geo.json (the geo is what the game loads; the blockout
scripts write it), keeping the project's groups, textures, animations and every cube's uuid and name.

    python3 tools/sync_bbmodel.py           # every bbmodel under blockbench/
    python3 tools/sync_bbmodel.py --check   # only report which ones differ from their geo

Cubes go in geo order, bone by bone (a group's cubes before its sub-groups, as Blockbench lists them). Bedrock geo
stores x mirrored from Blockbench: from.x = -(origin.x + size.x), pivot x negated, rotation x and y negated. A face
the geo leaves without a UV (culled: inside the model) gets texture null, which Blockbench does not export.
"""
import copy
import json
import sys
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GEO = ROOT / "src/main/resources/assets/bastion/geo"
NAMES = ("north", "east", "south", "west", "up", "down")


def r(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def element(c, old):
    o, s = c["origin"], c["size"]
    e = copy.deepcopy(old) if old else {"name": "cube", "box_uv": False, "render_order": "default", "locked": False,
                                        "export": True, "scope": 0, "allow_mirror_modeling": True, "autouv": 0,
                                        "color": 0, "type": "cube", "uuid": str(uuid.uuid4())}
    e["from"] = [r(-(o[0] + s[0])), r(o[1]), r(o[2])]
    e["to"] = [r(-o[0]), r(o[1] + s[1]), r(o[2] + s[2])]
    if "rotation" in c:
        rx, ry, rz = c["rotation"]
        e["rotation"] = [r(-rx), r(-ry), r(rz)]
        e["origin"] = [r(-c["pivot"][0]), r(c["pivot"][1]), r(c["pivot"][2])]
    else:
        e.pop("rotation", None)
        e["origin"] = (old or {}).get("origin", [0, 0, 0]) if old and "rotation" not in old else [0, 0, 0]
    faces = {}
    for name in NAMES:
        f = c["uv"].get(name)
        if f is None:
            faces[name] = {"uv": [0, 0, 0, 0], "texture": None}
            continue
        (u, v), (w, h) = f["uv"], f["uv_size"]
        uv = [u + w, v + h, u, v] if name in ("up", "down") else [u, v, u + w, v + h]
        faces[name] = {"uv": [r(x) for x in uv], "texture": 0}
    e["faces"] = faces
    return e


def add_missing_groups(bb, bones):
    """Gives every geo bone the project lacks a group (a copy of its parent's, new uuid, name and pivot) under its
    parent's outliner node, in geo order: a bone added by a blockout script (the Mk2 mk2_* bones) shows in Blockbench."""
    by_name = {g["name"]: g for g in bb["groups"]}
    nodes = {}

    def index(children):
        for node in children:
            if not isinstance(node, str):
                nodes[node["uuid"]] = node
                index(node["children"])

    index(bb["outliner"])
    for name, bone in bones.items():
        if name in by_name or bone.get("parent") not in by_name:
            continue
        parent = by_name[bone["parent"]]
        group = copy.deepcopy(parent)
        group.update(name=name, uuid=str(uuid.uuid4()), children=[],
                     origin=[r(-bone["pivot"][0]), r(bone["pivot"][1]), r(bone["pivot"][2])],
                     rotation=[r(-v) if i < 2 else r(v) for i, v in enumerate(bone.get("rotation", [0, 0, 0]))])
        bb["groups"].append(group)
        by_name[name] = group
        node = {"uuid": group["uuid"], "isOpen": False, "children": []}
        nodes[parent["uuid"]]["children"].append(node)
        nodes[group["uuid"]] = node


def sync(bb_path, geo_path):
    """The bbmodel with its cubes rebuilt from the geo."""
    bb = json.loads(bb_path.read_text())
    bones = {b["name"]: b for b in json.loads(geo_path.read_text())["minecraft:geometry"][0]["bones"]}
    add_missing_groups(bb, bones)
    groups = {g["uuid"]: g["name"] for g in bb["groups"]}
    old = {e["uuid"]: e for e in bb["elements"]}
    elements = []

    def walk(nodes):
        for node in nodes:
            if isinstance(node, str):
                continue
            name = groups[node["uuid"]]
            olds = [old[u] for u in node["children"] if isinstance(u, str)]
            new = [element(c, olds[i] if i < len(olds) else None) for i, c in enumerate(bones[name].get("cubes", []))]
            elements.extend(new)
            node["children"] = [e["uuid"] for e in new] + [n for n in node["children"] if not isinstance(n, str)]
            walk(node["children"])

    walk(bb["outliner"])
    bb["elements"] = elements
    return bb


def main():
    check = "--check" in sys.argv
    status = 0
    for bb_path in sorted((ROOT / "blockbench").rglob("*.bbmodel")):
        rel = bb_path.relative_to(ROOT / "blockbench").with_suffix("").as_posix()
        geo_path = GEO / f"{rel}.geo.json"
        bb = sync(bb_path, geo_path)
        before = json.loads(bb_path.read_text())
        same = ({e["uuid"]: e for e in bb["elements"]} == {e["uuid"]: e for e in before["elements"]}
                and len(bb["groups"]) == len(before["groups"]))
        print(f"{rel}: {'in sync' if same else 'differs from its geo' if check else 'rebuilt'} ({len(bb['elements'])} cubes)")
        if not same:
            status = 1
            if not check:
                bb_path.write_text(json.dumps(bb, indent="\t") + "\n")
    return status if check else 0


if __name__ == "__main__":
    sys.exit(main())
