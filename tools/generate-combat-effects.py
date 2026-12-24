"""Pictures for combat effects (docs/progression/combat-spectacle.md): Heartwood of Pallas's thorns, and gold light.

Everything is drawn here from a seed, in the bow's own colours. Writes into ascension-combat's assets:

    textures/effect/heartwood/   bark, the light in its cracks, dead bark, veins for four stages, the tail and the ring
    textures/effect/radiance/    gold light, for a dropped legendary and for stasis: halo, rays, dial, ring, curtain, glint, sheen, streak, the screen's edge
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

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
EFFECT = ASSETS / "textures/effect/heartwood"
RADIANCE = ASSETS / "textures/effect/radiance"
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
    key = {"w": WHITE, "l": LILAC, "m": MAGENTA, "c": CRIMSON, "r": WINE, "k": BLACK, "b": BARK, "v": VIOLET,
           "W": (255, 246, 214), "g": (255, 206, 92), "a": (214, 128, 26)}
    return {
        "thorn_light_0": dots([".w..", ".l..", ".l..", ".m.."], key),
        "thorn_light_1": dots(["....", "..w.", ".l..", ".m.."], key),
        "thorn_ember_0": dots([".mm.", "mwwm", "mwcm", ".mm."], key),
        "thorn_ember_1": dots([".mc.", "cmmc", ".cmr", "...."], key),
        "thorn_ember_2": dots(["....", ".cr.", ".rr.", "...."], key),
        "thorn_ember_3": dots(["....", ".rk.", ".k..", "...."], key),
        "thorn_chip_0": dots(["..k.", ".kv.", "kbk.", ".k.."], key),
        "thorn_chip_1": dots([".kk.", ".bvk", "..kk", "...."], key),
        # Gold dust: a grain, a flake and a spark.
        "gilt_mote_0": dots([".g..", "gWg.", ".g..", "...."], key),
        "gilt_mote_1": dots(["....", ".Wg.", ".ga.", "...."], key),
        "gilt_mote_2": dots(["..g.", ".gW.", ".Wg.", ".g.."], key),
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


# --- gold light. All but the last are added to the screen, so black is nothing and the strength is in the colour (docs/technical/shaders.md) ---
GOLD_LIGHT = np.array([(0, 0, 0), (96, 40, 4), (214, 124, 22), (255, 200, 84), (255, 244, 206)], float)


def lit(strength):
    """Strength 0 to 1 as gold light: amber where it is weak, nearly white where it is strong."""
    at = np.clip(strength, 0, 1) * (len(GOLD_LIGHT) - 1)
    i = np.minimum(at.astype(int), len(GOLD_LIGHT) - 2)
    colour = GOLD_LIGHT[i] + (GOLD_LIGHT[i + 1] - GOLD_LIGHT[i]) * (at - i)[..., None]
    return Image.fromarray(np.dstack([colour.round().astype(np.uint8), np.full(strength.shape, 255, np.uint8)]), "RGBA")


def polar(size):
    y, x = (np.mgrid[0:size, 0:size] + 0.5) / size * 2 - 1
    return np.hypot(x, y), np.arctan2(y, x) % (2 * math.pi)


def bump(value, centre, width):
    return np.exp(-((value - centre) / width) ** 2)


def halo(size=128):
    r, _ = polar(size)
    return lit(np.clip(1 - r, 0, 1) ** 2.4 * 0.62 + bump(r, 0, 0.2) * 0.34)


def rays(seed, count, size=256):
    """Long thin wedges of light of different lengths, soft at both ends."""
    rng = np.random.default_rng(seed)
    r, a = polar(size)
    total = np.zeros_like(r)
    for i in range(count):
        middle = (i + rng.uniform(-0.3, 0.3)) / count * 2 * math.pi
        away = np.abs((a - middle + math.pi) % (2 * math.pi) - math.pi)
        length, width = rng.uniform(0.55, 1.0), rng.uniform(0.035, 0.1)
        total += np.exp(-(away / width) ** 2) * np.clip(1 - r / length, 0, 1) ** 1.3 * rng.uniform(0.45, 0.8)
    return lit(total * np.clip(r / 0.12, 0, 1))


def dial(size=256):
    """The floor under stasis: a clock's face with no hands. Twelve hours, sixty minutes, all standing still."""
    r, a = polar(size)
    total = bump(r, 0.93, 0.012) * 1.0 + bump(r, 0.93, 0.05) * 0.4 + bump(r, 0.76, 0.008) * 0.45
    for marks, inner, width, strength in ((60, 0.86, 0.006, 0.4), (12, 0.79, 0.013, 0.85), (4, 0.62, 0.02, 0.9)):
        step = 2 * math.pi / marks
        away = np.abs((a + step / 2) % step - step / 2) * r
        total += np.exp(-(away / width) ** 2) * ((r > inner) & (r < 0.92)) * strength
    return lit(total + np.clip(1 - np.abs(r - 0.8) / 0.8, 0, 1) ** 2 * 0.16 * (r < 1))


def forged_ring(size=256):
    """The floor under a dropped legendary: one ring, cut in three places, with a finer one inside it."""
    r, a = polar(size)
    cut = np.min([np.abs((a - k * 2 * math.pi / 3 - 0.4 + math.pi) % (2 * math.pi) - math.pi) for k in range(3)], 0)
    outer, inner = np.clip((cut - 0.09) / 0.03, 0, 1), np.clip((1.047 - cut - 0.16) / 0.03, 0, 1)
    total = (bump(r, 0.86, 0.018) + bump(r, 0.86, 0.075) * 0.4) * outer + (bump(r, 0.68, 0.01) * 0.7 + bump(r, 0.68, 0.04) * 0.2) * inner
    return lit(total + np.clip(1 - r, 0, 1) ** 1.6 * 0.35)


def curtain(width=256, height=64):
    """A low wall of light: strongest where it leaves the floor, streaked, and it joins up with itself left to right."""
    rng = np.random.default_rng(61)
    u = np.arange(width) / width * 2 * math.pi
    streaks = sum(np.sin(u * k + rng.uniform(0, 6.3)) / (1 + k * 0.05) for k in (3, 7, 11, 17, 23, 31, 43))
    streaks = (streaks - streaks.min()) / (streaks.max() - streaks.min())
    up = 1 - (np.arange(height) + 0.5) / height            # the picture's bottom row is the floor
    reach = 0.35 + 0.65 * streaks
    fade = np.clip(1 - (1 - up[::-1, None]) / reach[None], 0, 1) ** 1.7
    return lit(fade * (0.3 + 0.45 * streaks[None]) + bump(1 - up[::-1, None], 0, 0.05) * 0.35)


def glint(size=64):
    """The far mark: a four-pointed star that stays a few pixels wide however far off it is."""
    y, x = np.abs((np.mgrid[0:size, 0:size] + 0.5) / size * 2 - 1)
    star = np.clip(1 - np.sqrt(x) - np.sqrt(y) * 1.0, 0, 1) + bump(np.hypot(x, y), 0, 0.16) * 0.9
    arms = np.exp(-(np.minimum(x, y) / 0.035) ** 2) * np.clip(1 - np.maximum(x, y), 0, 1) ** 2
    return lit(np.maximum(star, arms))


def sheen(size=128):
    """A gleam that slides over the statue: one broad soft band and one hard thin one, on a slant."""
    y, x = (np.mgrid[0:size, 0:size] + 0.5) / size
    along = (x + y) % 1.0
    return lit(bump(along, 0.45, 0.07) * 0.5 + bump(along, 0.6, 0.012) * 0.7)


def gold_edge(width=320, height=180):
    """Gold closing in from the edges of the screen as you turn. Not added but laid over, so this one has alpha."""
    rng = np.random.default_rng(8)
    y, x = np.mgrid[0:height, 0:width]
    inward = np.minimum(np.minimum(x, width - 1 - x), np.minimum(y, height - 1 - y)) / (height * 0.42)
    uneven = np.zeros((height, width))
    for step in (40, 20, 10):
        small = Image.fromarray((rng.random((height // step + 2, width // step + 2)) * 255).astype(np.uint8))
        uneven += np.asarray(small.resize((width, height), Image.BICUBIC), float) / 255 * step / 70
    strength = np.clip(1 - inward - uneven * 0.55 + 0.2, 0, 1) ** 1.5
    tone = np.clip(0.35 + strength * 0.5 + (uneven - 0.5) * 0.3, 0, 1)[..., None]
    colour = np.array([196, 112, 20]) * (1 - tone) + np.array([255, 226, 130]) * tone
    return Image.fromarray(np.dstack([colour, strength * 235]).round().astype(np.uint8), "RGBA")


def feather(width=32, height=128):
    """One golden feather, quill at the top: barbs swept down from the shaft, split in a few places, bright along the edge."""
    rng = random.Random(77)
    image = Image.new("RGBA", (width, height))
    ramp = [(92, 44, 8), (150, 84, 14), (206, 134, 30), (244, 190, 78), (255, 236, 168)]
    splits = [(rng.choice((-1, 1)), rng.uniform(0.35, 0.92)) for _ in range(5)]
    for y in range(height):
        down = (y + 0.5) / height
        half = 0.96 * min(1.0, (down / 0.12) ** 0.6 if down < 0.12 else 1.0) * (1.0 if down < 0.72 else max(0.0, 1 - ((down - 0.72) / 0.28) ** 2.2) ** 0.6)
        for x in range(width):
            across = (x + 0.5) / width * 2 - 1
            shaft = abs(across) < (0.13 * (1 - down) + 0.035)
            if abs(across) > half and not (shaft and down < 0.97):
                continue
            barb = down - abs(across) * 0.13                         # barbs sweep towards the tip
            if not shaft and any(side * across > 0.25 and abs(barb - at) < 0.006 + 0.012 * (abs(across) - 0.25) for side, at in splits):
                continue
            tone = 0.42 + 0.16 * math.sin(barb * 210) + 0.16 * down + 0.2 * max(0, abs(across) / max(half, 0.01) - 0.72) / 0.28 - 0.18 * (abs(across) < 0.25)
            tone = 0.95 if shaft and across < 0.02 else 0.55 if shaft else tone
            tone = max(0.0, min(0.999, tone - (0.22 if down < 0.1 else 0))) * (len(ramp) - 1)
            low, part = ramp[int(tone)], tone - int(tone)
            high = ramp[int(tone) + 1]
            image.putpixel((x, y), tuple(round(a + (b - a) * part) for a, b in zip(low, high)) + (255,))
    return image


def streak(width=128, height=16):
    """Something thin going by very fast: soft across, thin at both ends. White, because air and fire each colour it."""
    y, x = (np.mgrid[0:height, 0:width] + 0.5) / np.array([height, width])[:, None, None] * 2 - 1
    thin = np.clip(1 - np.abs(x) ** 2, 0, 1) ** 1.5
    light = np.exp(-(y / (0.12 + 0.36 * thin)) ** 2) * thin * np.clip((1 - np.abs(y)) * 4, 0, 1)
    grey = (np.clip(light, 0, 1) * 255).round().astype(np.uint8)
    return Image.fromarray(np.dstack([grey, grey, grey, np.full_like(grey, 255)]), "RGBA")


def radiance():
    return {"streak": streak(), "feather": feather(), "halo": halo(), "rays": rays(3, 13), "rays_fine": rays(12, 21), "dial": dial(), "ring": forged_ring(), "curtain": curtain(), "glint": glint(),
            "sheen": sheen(), "gold_edge": gold_edge()}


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
    motes, light = particles(), radiance()
    EFFECT.mkdir(parents=True, exist_ok=True)
    PARTICLE.mkdir(parents=True, exist_ok=True)
    RADIANCE.mkdir(parents=True, exist_ok=True)
    for name, image in light.items():
        image.save(RADIANCE / f"{name}.png", optimize=True)
    for name, image in effects.items():
        image.save(EFFECT / f"{name}.png", optimize=True)
    for name, image in motes.items():
        image.save(PARTICLE / f"{name}.png", optimize=True)
    for kind in ("thorn_light", "thorn_ember", "thorn_chip", "gilt_mote"):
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
    print(f"{len(effects) + len(light)} effect pictures, {len(motes)} particle pictures, 1 item picture")

    if args.sheet:
        tiles = [t.resize((128, 128 * t.height // t.width), Image.BILINEAR) for t in light.values()] + list(effects.values()) + list(motes.values()) + [core]
        sheet = Image.new("RGBA", (8 * 136, (len(tiles) + 7) // 8 * 136), (70, 110, 70, 255))
        for i, tile in enumerate(tiles):
            scale = 128 // max(tile.size)
            big = tile.resize((tile.width * scale, tile.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, (i % 8 * 136 + 4, i // 8 * 136 + 4))
        sheet.save(args.sheet)


if __name__ == "__main__":
    main()
