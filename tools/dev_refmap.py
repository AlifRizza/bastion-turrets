#!/usr/bin/env python3
"""A dev-only copy of a mod jar whose mixins name Minecraft members by bare SRG name (m_6475_(...), no owner) and ship
no refmap, so they load in a ForgeGradle dev run (user 2026-11-22: MmmMmmMmmMmm's Target Dummy, for turret DPS).

In a dev run the game's members carry their mapped names; Mixin remaps a refmap's entries through
build/createSrgToMcp/output.srg (mixin.env.remapRefMap in build.gradle), but only an entry that names its owner, and
a jar without a refmap has none. This writes one: every bare SRG name in each mixin class's constant pool, mapped to
"L<owner>;<name>", the owner being the mixin's target class (its own Utf8 "Lnet/minecraft/...;") that declares that
name in output.srg, else the class output.srg lists it under first. The copy also gets "refmap" in its mixin config.
The original jar is read as data only; the copy is for local dev runs, never shipped.

    python3 tools/dev_refmap.py [IN.jar OUT.jar]
    # no arguments: MmmMmmMmmMmm 1.20-2.0.12 from the Gradle cache (./gradlew dependencies --configuration dummySource
    # fetches it) -> build/dev-mods/dummmmmmy-dev-1.20-2.0.12.jar, what -PwithDummy loads
"""
import json
import re
import struct
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRG = ROOT / "build/createSrgToMcp/output.srg"
BARE = re.compile(r"^(m_\d+_|f_\d+_)")


def utf8s(data):
    """The Utf8 strings of a class file's constant pool."""
    i, n, out, k = 10, struct.unpack(">H", data[8:10])[0], [], 1
    while k < n:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack(">H", data[i + 1:i + 3])[0]
            out.append(data[i + 3:i + 3 + ln].decode("utf-8", "replace"))
            i += 3 + ln
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            i += 5
        elif tag in (5, 6):
            i += 9
            k += 1
        elif tag in (7, 8, 16, 19, 20):
            i += 3
        elif tag == 15:
            i += 4
        else:
            raise ValueError(f"constant pool tag {tag}")
        k += 1
    return out


def owners():
    """SRG member name -> the classes output.srg lists it under, in file order."""
    table = {}
    for line in SRG.read_text().splitlines():
        if line.startswith(("MD: ", "FD: ")):
            owner, name = line.split()[1].rsplit("/", 1)
            table.setdefault(name, []).append(owner)
    return table


def refmap(jar, config, table):
    data = json.loads(jar.read(config))
    package = data.get("package", "").replace(".", "/")
    mappings = {}
    for mixin in (data.get("mixins") or []) + (data.get("client") or []) + (data.get("server") or []):
        path = f"{package}/{mixin.replace('.', '/')}"
        if f"{path}.class" not in jar.namelist():
            continue
        strings = utf8s(jar.read(f"{path}.class"))
        targets = [s[1:-1] for s in strings if s.startswith("Lnet/minecraft/") and s.endswith(";")]
        entries = {}
        for ref in strings:
            if not BARE.match(ref):
                continue
            name = re.match(r"^[mf]_\d+_", ref).group(0)
            known = table.get(name, [])
            owner = next((t for t in targets if t in known), known[0] if known else None)
            if owner is None:
                print(f"  {path}: {ref} is in no SRG line, left as it is")
                continue
            entries[ref] = f"L{owner};{ref}"
        if entries:
            mappings[path] = entries
    return mappings


def main():
    if len(sys.argv) >= 3:
        source, target = Path(sys.argv[1]), Path(sys.argv[2])
    else:
        found = sorted(Path.home().glob(".gradle/caches/modules-2/files-2.1/maven.modrinth/mmmmmmmmmmmm/c1HMqDvI/*/mmmmmmmmmmmm-c1HMqDvI.jar"))
        if not found:
            sys.exit("MmmMmmMmmMmm is not in the Gradle cache: ./gradlew dependencies --configuration dummySource")
        source, target = found[0], ROOT / "build/dev-mods/dummmmmmy-dev-1.20-2.0.12.jar"
    table = owners()
    target.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(source) as jar, zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as out:
        configs = [n for n in jar.namelist() if n.endswith("mixins.json")]
        added = {}
        for config in configs:
            data = json.loads(jar.read(config))
            if data.get("refmap"):
                continue
            mappings = refmap(jar, config, table)
            if mappings:
                name = config.replace(".mixins.json", "-dev-refmap.json")
                added[config] = (name, mappings)
                print(f"{config}: {sum(len(v) for v in mappings.values())} names in {len(mappings)} mixins -> {name}")
        for item in jar.infolist():
            if item.filename.startswith("META-INF/") and item.filename.endswith((".SF", ".RSA", ".DSA")):
                continue  # a signature would no longer match
            body = jar.read(item.filename)
            if item.filename in added:
                data = json.loads(body)
                data["refmap"] = added[item.filename][0]
                body = json.dumps(data, indent=2).encode()
            out.writestr(item, body)
        for name, mappings in added.values():
            out.writestr(name, json.dumps({"mappings": mappings, "data": {"searge": mappings}}, indent=2))
    print("wrote", target)


if __name__ == "__main__":
    main()
