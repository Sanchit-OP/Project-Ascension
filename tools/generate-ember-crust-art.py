#!/usr/bin/env python3
"""Textures, models and blockstate of the ember crust: lava that the Ember Walk enchantment has hardened for a few seconds (docs/progression/enchantments.md).

Four 16 x 16 textures, one for each step of its cracking. What it depicts: the skin on a lava flow, dark plates with the melt showing between them. The
plates are the same in all four; only the gaps open, from hairlines to more melt than crust, so a player sees under their feet how long is left. The plates
are the cells of a seeded scatter of points that wraps round at the edges, so the crust tiles without a seam. No teal, no letters, nothing taken from the game.

Deterministic: running it again writes the same bytes. `--check` writes nothing and fails when a file differs.

Run:  python tools/generate-ember-crust-art.py [--check]
"""

import io
import json
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
ASSETS = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat')
SIZE = 16
PLATES = 7
CRUST = [(33, 24, 24), (43, 31, 29), (54, 39, 35), (66, 48, 41)]          # darkest to lightest
MELT = [(110, 34, 14), (176, 62, 14), (226, 104, 20), (250, 158, 42), (255, 208, 96)]
# For each step: how far from a plate's edge the melt reaches, and how hot its middle is (an index into MELT).
STEPS = [(0.75, 1), (1.25, 2), (1.95, 3), (2.75, 4)]


def wrapped(a, b):
    d = abs(a - b) % SIZE
    return min(d, SIZE - d)


def plates(rng):
    """Points kept apart from each other, so that no plate is a sliver."""
    points = []
    while len(points) < PLATES:
        p = (rng.random() * SIZE, rng.random() * SIZE)
        if all((wrapped(p[0], q[0]) ** 2 + wrapped(p[1], q[1]) ** 2) ** 0.5 > 4.6 for q in points):
            points.append(p)
    return points


def textures():
    rng = random.Random(20261226)
    points = plates(rng)
    tone = [rng.choice([0, 1, 1, 2]) for _ in points]
    grain = [[rng.random() for _ in range(SIZE)] for _ in range(SIZE)]
    result = []
    for reach, hottest in STEPS:
        image = Image.new('RGB', (SIZE, SIZE))
        for y in range(SIZE):
            for x in range(SIZE):
                near = sorted(((wrapped(x + 0.5, p[0]) ** 2 + wrapped(y + 0.5, p[1]) ** 2) ** 0.5, i) for i, p in enumerate(points))
                gap = near[1][0] - near[0][0] + (grain[y][x] - 0.5) * 0.7      # 0 on the line between two plates
                if gap < reach:
                    heat = (1.0 - max(0.0, gap) / reach) * hottest
                    colour = MELT[max(0, min(hottest, int(heat + 0.5)))]
                else:
                    shade = tone[near[0][1]] + (1 if grain[y][x] > 0.8 else 0) - (1 if grain[y][x] < 0.18 else 0)
                    if gap < reach + 0.9:
                        shade = max(shade, 2)                                    # the lip of a plate catches the glow
                    colour = CRUST[max(0, min(3, shade))]
                image.putpixel((x, y), colour)
        result.append(image)
    return result


def files():
    out = {}
    for age, image in enumerate(textures()):
        data = io.BytesIO()
        image.save(data, 'PNG', optimize=True)
        out[os.path.join('textures', 'block', f'ember_crust_{age}.png')] = data.getvalue()
        out[os.path.join('models', 'block', f'ember_crust_{age}.json')] = (json.dumps(
            {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'ascension_combat:block/ember_crust_{age}'}}, indent=2) + '\n').encode()
    out[os.path.join('blockstates', 'ember_crust.json')] = (json.dumps(
        {'variants': {f'age={age}': {'model': f'ascension_combat:block/ember_crust_{age}'} for age in range(4)}}, indent=2) + '\n').encode()
    return out


def main():
    check = '--check' in sys.argv[1:]
    wrong = []
    for name, data in files().items():
        path = os.path.join(ASSETS, name)
        old = open(path, 'rb').read() if os.path.exists(path) else None
        if old == data or old is not None and name.endswith('.json') and old.replace(b'\r\n', b'\n') == data:
            continue
        wrong.append(name)
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'wb') as f:
                f.write(data)
    print(f'{len(files())} files, {len(wrong)} ' + ('differ: ' + ', '.join(wrong) if check else 'written'))
    return 1 if check and wrong else 0


if __name__ == '__main__':
    sys.exit(main())
