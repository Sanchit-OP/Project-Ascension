"""Writes our shader pack's per-world files, and zips the pack.

    python tools/build-shader-pack.py            write shaders/pack/shaders/<world>/*.vsh and *.fsh
    python tools/build-shader-pack.py --check    fail if they are stale (nothing is written)
    python tools/build-shader-pack.py --zip OUT  also write the pack as a zip a player can use

tools/build-curseforge-pack.py puts the same zip into the pack players download.

Iris takes a world's programs from that world's folder and nowhere else, so every world needs every file. They are all the
same few lines: which world, which stage, what is being drawn, and the one shared source (shaders/pack/shaders/program).
Edit the shared source; run this only when a program or a world is added.
"""
import argparse
import io
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "shaders", "pack")
SHADERS = os.path.join(PACK, "shaders")
FIXED_DATE = (2026, 10, 21, 0, 0, 0)

WORLDS = ("earth", "nether", "end", "moon", "space")
# The worlds with a sun that crosses the sky, and so with a shadow map. The others have no shadow program: Iris then draws none.
SHADOWED = ("earth", "moon", "space")

# program file -> (shared source, what it is drawing). A program not listed falls back to one that is (Iris's own table):
# line -> basic; skytextured, clouds, beaconbeam, armor_glint, spidereyes -> textured; entities, particles, hand
# -> textured_lit; block, damagedblock, water -> terrain.
PROGRAMS = {
    "prepare": ("prepare", ()),
    "gbuffers_basic": ("gbuffers", ()),
    "gbuffers_skybasic": ("skybasic", ()),
    "gbuffers_skytextured": ("skytextured", ()),
    "gbuffers_textured": ("gbuffers", ("TEXTURED", "NO_AIR")),
    "gbuffers_textured_lit": ("gbuffers", ("TEXTURED", "LIT", "SPLASHES")),
    "gbuffers_weather": ("gbuffers", ("TEXTURED", "LIT", "WEATHER")),
    "gbuffers_beaconbeam": ("gbuffers", ("TEXTURED",)),
    "gbuffers_armor_glint": ("gbuffers", ("TEXTURED", "GLINT")),
    "gbuffers_spidereyes": ("gbuffers", ("TEXTURED", "ENTITY")),
    "gbuffers_lightning": ("gbuffers", ()),
    "gbuffers_entities": ("gbuffers", ("TEXTURED", "LIT", "ENTITY")),
    "gbuffers_block": ("gbuffers", ("TEXTURED", "LIT")),
    "gbuffers_terrain": ("gbuffers", ("TEXTURED", "LIT", "BLOCKS")),
    "gbuffers_water": ("gbuffers", ("TEXTURED", "LIT", "BLOCKS", "WATER")),
    "gbuffers_damagedblock": ("gbuffers", ("TEXTURED", "NO_AIR")),
    "dh_terrain": ("dh", ()),
    "dh_water": ("dh", ("WATER",)),
    "shadow": ("shadow", ()),
    # What Create moves, drawn by Colorwheel (docs/technical/shaders.md section 4). Without these two its machinery is not drawn at all while our pack is on.
    "clrwl_gbuffers": ("gbuffers", ("TEXTURED", "LIT")),
    "clrwl_shadow": ("shadow", ()),
    "deferred": ("deferred", ()),
    "composite": ("shafts", ()),
    "composite1": ("glow_find", ()),
    "composite2": ("glow_spread", ()),
    "final": ("final", ()),
}

# Programs only some worlds have. Iris draws none where the file is missing.
ONLY = {
    "shadow": SHADOWED,
    "clrwl_shadow": SHADOWED,
    "gbuffers_weather": ("earth",),
    "deferred": ("earth",),
    "composite": ("earth",),
}


def files():
    """Every generated file: its path under shaders/pack/shaders, and its text."""
    out = {}
    for world in WORLDS:
        for program, (source, drawing) in PROGRAMS.items():
            if world not in ONLY.get(program, WORLDS):
                continue
            for extension, stage in (("vsh", "VERTEX"), ("fsh", "FRAGMENT")):
                lines = ["#version 330 compatibility"] + (["#define COLORWHEEL"] if program.startswith("clrwl_") else [])
                lines += [f"#define WORLD_{world.upper()}", f"#define {stage}"]
                lines += [f"#define {what}" for what in drawing]
                lines += [f'#include "/program/{source}.glsl"', ""]
                out[f"{world}/{program}.{extension}"] = "\n".join(lines)
    return out


def existing():
    found = set()
    for world in WORLDS:
        folder = os.path.join(SHADERS, world)
        if os.path.isdir(folder):
            found.update(f"{world}/{name}" for name in os.listdir(folder))
    return found


def stale_files():
    """The world files on disk that differ from what this script would write, or should not be there. Line ends do not count: git may turn them."""
    wanted = files()
    stale = sorted(existing() - set(wanted))
    for path, text in wanted.items():
        full = os.path.join(SHADERS, *path.split("/"))
        current = open(full, encoding="utf-8").read() if os.path.exists(full) else None
        if current != text:
            stale.append(path)
    return stale


def zipped():
    """The pack as the bytes of a zip: fixed order, dates and line ends, so the same sources make the same bytes on any computer."""
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as z:
        for folder, dirs, names in os.walk(PACK):
            dirs.sort()
            for name in sorted(names):
                full = os.path.join(folder, name)
                with open(full, "rb") as f:
                    data = f.read()
                if not name.endswith(".png"):
                    data = data.replace(b"\r\n", b"\n")
                info = zipfile.ZipInfo(os.path.relpath(full, PACK).replace(os.sep, "/"), FIXED_DATE)
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                z.writestr(info, data)
    return buffer.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--zip", metavar="OUT")
    options = parser.parse_args()

    wanted = files()
    stale = stale_files()
    for path in stale if not options.check else ():
        if path in wanted:
            full = os.path.join(SHADERS, *path.split("/"))
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w", encoding="utf-8", newline="") as f:
                f.write(wanted[path])
    if options.check:
        if stale:
            print("shader pack: stale, run python tools/build-shader-pack.py: " + ", ".join(stale[:8]))
            return 1
        print(f"shader pack: {len(wanted)} world files up to date")
        return 0
    for path in existing() - set(wanted):
        os.remove(os.path.join(SHADERS, *path.split("/")))
    print(f"shader pack: {len(wanted)} world files, {len(stale)} changed")

    if options.zip:
        with open(options.zip, "wb") as f:
            f.write(zipped())
        print(f"zip: {options.zip}, {os.path.getsize(options.zip)} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
