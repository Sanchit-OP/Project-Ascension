"""Signs for the items whose active is on a key while they are worn: a breastplate (Gargoyle Stoneplate), a rocket (Rocketbelt)
and an hourglass (Zonia's Hourglass). White, to be tinted, beside each other in the order of combat's `WornAbilitiesElement`.

    python tools/hud_looks/abilities.py [--check]
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import ROOT, circle, polygon, stroke  # noqa: E402
from shapes import smooth, spin  # noqa: E402

CELL, OVER = 64, 6
OUT = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat', 'textures', 'gui', 'hud', 'ability_signs.png')


def signs(X, Y):
    """Each a list of what is added (True) and what is cut away (False), on a grid of 100."""
    line = lambda points, wide: stroke(X, Y, points, wide)
    solid = lambda points: polygon(X, Y, points)
    half = [(50, 22), (50, 22), (62, 14), (70, 6), (70, 6), (88, 12), (96, 32), (96, 32), (80, 42), (80, 42), (84, 62), (76, 88), (76, 88), (50, 97)]
    plate = smooth(half + [(100 - x, y) for x, y in reversed(half[:-1])])
    yield [(True, solid(plate)), (False, line([(50, 34), (50, 90)], 5)), (False, line([(28, 50), (44, 56)], 5)), (False, line([(72, 50), (56, 56)], 5)),
           (False, line([(29, 68), (43, 72)], 5)), (False, line([(71, 68), (57, 72)], 5))]
    tilted = lambda points: solid(spin(points, 45))        # flying to the upper right
    hull = smooth([(50, -8), (50, -8), (64, 10), (68, 34), (62, 62), (62, 62), (38, 62), (38, 62), (32, 34), (36, 10)])
    fins = [(33, 38), (16, 58), (18, 78), (38, 64)]
    fire = smooth([(41, 69), (41, 69), (59, 69), (59, 69), (62, 82), (50, 110), (50, 110), (38, 82)])
    yield [(True, tilted(fins)), (True, tilted([(100 - px, py) for px, py in fins])), (False, tilted([(28, 30), (28, 66), (72, 66), (72, 30)]) - 1), (True, tilted(hull)),
           (False, circle(X, Y, *spin([(50, 28)], 45)[0], 8)), (True, tilted(fire))]
    glass = [(24, 16), (76, 16), (74, 30), (56, 50), (74, 70), (76, 84), (24, 84), (26, 70), (44, 50), (26, 30)]
    yield [(True, line([(16, 9), (84, 9)], 13)), (True, line([(16, 91), (84, 91)], 13)), (True, solid(glass)), (False, solid([(34, 20), (66, 20), (62, 27), (38, 27)])),
           (False, solid([(50, 58), (63, 72), (37, 72)]))]


def picture():
    n = CELL * OVER
    y, x = np.mgrid[0:n, 0:n]
    grid = 100 / (CELL - 4)                                # two pixels of room round each
    X, Y = ((x + .5) / OVER - 2) * grid, ((y + .5) / OVER - 2) * grid
    cells = []
    for parts in signs(X, Y):
        cover = np.zeros(X.shape)
        for added, d in parts:
            here = np.clip(.5 - d * OVER / grid, 0, 1)
            cover = np.maximum(cover, here) if added else cover * (1 - here)
        cells.append(cover.reshape(CELL, OVER, CELL, OVER).mean((1, 3)))
    a = np.concatenate(cells, 1)
    return Image.fromarray(np.stack([np.full(a.shape, 255)] * 3 + [a * 255 + .5], -1).astype(np.uint8), 'RGBA')


if __name__ == '__main__':
    made = picture()
    if '--check' in sys.argv:
        same = os.path.exists(OUT) and Image.open(OUT).convert('RGBA').tobytes() == made.tobytes()
        sys.exit(0 if same else 'ability_signs.png differs from what tools/hud_looks/abilities.py makes')
    made.save(OUT, optimize=True)
    with open(OUT + '.mcmeta', 'w', encoding='utf-8', newline='\n') as f:
        f.write('{"texture": {"blur": true}}\n')
