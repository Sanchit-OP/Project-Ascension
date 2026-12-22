"""Pictures for combat effects (docs/progression/combat-spectacle.md): Heartwood of Pallas's thorns.

Everything is drawn here from a seed, in the bow's own colours. Writes into ascension-combat's assets:

    textures/effect/heartwood/   bark, the light in its cracks, dead bark, veins for four stages, the tail and the ring
    textures/particle/           light, embers and chips
    textures/item/               the lit core of a bow holding a ready Hunt

Pictures ending in _glow are drawn by the game's "eyes" render type, which adds their colour to the screen: black there means nothing at all.

    python tools/generate-combat-effects.py            write them
    python tools/generate-combat-effects.py --sheet F  also write a contact sheet to F, to look at
"""

import argparse
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
EFFECT = ASSETS / "textures/effect/heartwood"
PARTICLE = ASSETS / "textures/particle"
ITEM = ASSETS / "textures/item"

# The bow's palette (tools/generate-combat-art.py), and the crimson of its arrow.
BLACK, BARK, PLUM, VIOLET = (14, 8, 18), (30, 18, 42), (46, 27, 66), (74, 42, 106)
MAGENTA, LILAC, WHITE = (224, 80, 176), (176, 128, 240), (240, 224, 255)
WINE, CRIMSON = (90, 24, 48), (255, 74, 138)
DEAD = [(38, 32, 34), (52, 45, 44), (66, 57, 53), (82, 72, 64)]


def shade(colour, by):
    return tuple(max(0, min(255, round(c * by))) for c in colour)


def blank(size, additive=False):
    return Image.new("RGBA", (size, size), (0, 0, 0, 255 if additive else 0))


def bark(seed, ramp, size=16):
    """Grain that runs down the thorn and tiles both ways."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (size, size))
    column = [rng.random() for _ in range(size)]
    for x in range(size):
        drift = column[x]
        for y in range(size):
            drift = 0.8 * drift + 0.2 * rng.random()
            index = min(len(ramp) - 1, int(drift * len(ramp)))
            image.putpixel((x, y), ramp[index] + (255,))
    return image


def crack_path(rng, size, x, y, steps, heading, wander):
    """Pixels of one crack: a walk that keeps roughly to its heading and wraps round the edges."""
    path = []
    for _ in range(steps):
        path.append((int(x) % size, int(y) % size))
        heading += rng.uniform(-wander, wander)
        x += math.cos(heading)
        y += math.sin(heading)
    return path


def bark_glow(seed, colours, size=16):
    rng = random.Random(seed)
    image = blank(size, additive=True)
    for start in range(3):
        path = crack_path(rng, size, start * size / 3 + rng.uniform(0, 3), rng.uniform(0, size), size - 3, math.pi / 2, 0.55)
        for i, at in enumerate(path):
            hot = 1.0 - abs(i / len(path) - 0.5) * 2.0
            colour = colours[2] if hot > 0.8 else colours[1] if hot > 0.35 else colours[0]
            image.putpixel(at, colour + (255,))
    return image


def veins(stage, size=64):
    """Two pictures for a mob's skin: dark veins, and the light in the thickest of them.

    Every mob spreads its skin over the picture differently, so the veins cover it evenly. A later stage keeps all the veins of the one before.
    """
    rng = random.Random(0x7E1)
    dark, light = blank(size), blank(size, additive=True)
    trunks = {1: 7, 2: 13, 3: 20, 4: 30}[stage]
    steps = {1: 9, 2: 13, 3: 16, 4: 20}[stage]
    for trunk in range(30):
        x, y, heading = rng.uniform(0, size), rng.uniform(0, size), rng.uniform(0, 2 * math.pi)
        own = random.Random(trunk * 977 + 5)
        if trunk >= trunks:
            continue
        path = crack_path(own, size, x, y, steps, heading, 0.5)
        for i, (px, py) in enumerate(path):
            dark.putpixel((px, py), (BLACK if i < len(path) * 0.6 else BARK) + (255,))
            if stage >= 2 and i < len(path) * 0.5:
                dark.putpixel(((px + 1) % size, py), BARK + (255,))
            if stage >= 3 and i % 5 == 2:
                for bx, by in crack_path(own, size, px, py, 4 + stage, heading + own.choice([-1.2, 1.2]), 0.4):
                    dark.putpixel((bx, by), BARK + (255,))
            lit = {1: 0.35, 2: 0.45, 3: 0.45, 4: 0.5}[stage]
            if i < len(path) * lit and i % 7 != 6:
                light.putpixel((px, py), (MAGENTA if own.random() < 0.3 else shade(MAGENTA, 0.5)) + (255,))
    return dark, light


def tail():
    """Along: old to new, left to right. Across: a hot line in the middle of a crimson one."""
    image = Image.new("RGBA", (16, 8))
    rng = random.Random(11)
    for x in range(16):
        for y in range(8):
            middle = 1.0 - abs(y - 3.5) / 4.0
            if middle < 0.2 and rng.random() < 0.5:
                continue
            colour = WHITE if middle > 0.85 and x > 10 else CRIMSON if middle > 0.55 else shade(CRIMSON, 0.55) if middle > 0.3 else WINE
            alpha = round(255 * min(1.0, middle * 1.4) * (0.35 + 0.65 * x / 15))
            image.putpixel((x, y), colour + (alpha,))
    return image


def ring(size=48):
    """One thin ring, broken in places like a cut in bark."""
    image = blank(size)
    rng = random.Random(23)
    gaps = [rng.uniform(0, 2 * math.pi) for _ in range(5)]
    for x in range(size):
        for y in range(size):
            dx, dy = x - size / 2 + 0.5, y - size / 2 + 0.5
            radius, angle = math.hypot(dx, dy), math.atan2(dy, dx) % (2 * math.pi)
            if any(abs((angle - gap + math.pi) % (2 * math.pi) - math.pi) < 0.13 for gap in gaps):
                continue
            edge = abs(radius - size * 0.46)
            if edge < 0.8:
                image.putpixel((x, y), CRIMSON + (255,))
            elif edge < 1.7 and radius < size * 0.46:
                image.putpixel((x, y), WINE + (190,))
    return image


def dots(rows, key):
    image = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), key[letter] + (255,))
    return image


def particles():
    key = {"w": WHITE, "l": LILAC, "m": MAGENTA, "c": CRIMSON, "r": WINE, "k": BLACK, "b": BARK, "v": VIOLET}
    return {
        "thorn_light_0": dots([".w..", ".l..", ".l..", ".m.."], key),
        "thorn_light_1": dots(["....", "..w.", ".l..", ".m.."], key),
        "thorn_ember_0": dots([".mm.", "mwwm", "mwcm", ".mm."], key),
        "thorn_ember_1": dots([".mc.", "cmmc", ".cmr", "...."], key),
        "thorn_ember_2": dots(["....", ".cr.", ".rr.", "...."], key),
        "thorn_ember_3": dots(["....", ".rk.", ".k..", "...."], key),
        "thorn_chip_0": dots(["..k.", ".kv.", "kbk.", ".k.."], key),
        "thorn_chip_1": dots([".kk.", ".bvk", "..kk", "...."], key),
    }


def ready_core():
    """The bow at full draw with its core lit: the same light, spread one pixel along the wood and pushed towards white."""
    wood = Image.open(ITEM / "heartwood_of_pallas_pulling_2.png").convert("RGBA")
    light = Image.open(ITEM / "heartwood_of_pallas_pulling_2_glow.png").convert("RGBA")
    lit = Image.new("RGBA", light.size)
    width, height = light.size
    for x in range(width):
        for y in range(height):
            r, g, b, a = light.getpixel((x, y))
            if a:
                lit.putpixel((x, y), tuple(round(c + (w - c) * 0.6) for c, w in zip((r, g, b), WHITE)) + (255,))
            elif wood.getpixel((x, y))[3] and any(
                    0 <= x + dx < width and 0 <= y + dy < height and light.getpixel((x + dx, y + dy))[3]
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                lit.putpixel((x, y), MAGENTA + (255,))
    return lit


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--sheet", type=Path)
    args = parser.parse_args()

    effects = {
        "bark": bark(3, [BLACK, BARK, BARK, PLUM, VIOLET]),
        "bark_glow": bark_glow(5, [shade(MAGENTA, 0.45), MAGENTA, (255, 170, 230)]),
        "bolt_glow": bark_glow(9, [WINE, CRIMSON, (255, 190, 210)]),
        "dead": bark(4, DEAD),
        "tail": tail(),
        "ring": ring(),
    }
    for stage in range(1, 5):
        effects[f"veins_{stage}"], effects[f"veins_{stage}_glow"] = veins(stage)
    motes = particles()
    EFFECT.mkdir(parents=True, exist_ok=True)
    PARTICLE.mkdir(parents=True, exist_ok=True)
    for name, image in effects.items():
        image.save(EFFECT / f"{name}.png", optimize=True)
    for name, image in motes.items():
        image.save(PARTICLE / f"{name}.png", optimize=True)
    for kind in ("thorn_light", "thorn_ember", "thorn_chip"):
        write_json(ASSETS / f"particles/{kind}.json",
                   {"textures": [f"ascension_combat:{name}" for name in motes if name.startswith(kind)]})

    core = ready_core()
    core.save(ITEM / "heartwood_of_pallas_ready_glow.png", optimize=True)
    write_json(ASSETS / "models/item/heartwood_of_pallas_ready.json", {
        "parent": "ascension_combat:item/heartwood_of_pallas_classic",
        # Its own loader: models that inherit one share its textures (see the bows in generate-combat-art.py).
        "loader": "neoforge:item_layers",
        "textures": {"layer0": "ascension_combat:item/heartwood_of_pallas_pulling_2", "layer1": "ascension_combat:item/heartwood_of_pallas_ready_glow"},
        "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}},
    })
    print(f"{len(effects)} effect pictures, {len(motes)} particle pictures, 1 item picture")

    if args.sheet:
        tiles = list(effects.values()) + list(motes.values()) + [core]
        sheet = Image.new("RGBA", (8 * 136, (len(tiles) + 7) // 8 * 136), (70, 110, 70, 255))
        for i, tile in enumerate(tiles):
            scale = 128 // max(tile.size)
            big = tile.resize((tile.width * scale, tile.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, (i % 8 * 136 + 4, i // 8 * 136 + 4))
        sheet.save(args.sheet)


if __name__ == "__main__":
    main()
