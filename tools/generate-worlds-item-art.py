#!/usr/bin/env python3
"""Four things a player carries, painted at 32 x 32 (docs/technical/materials-art.md): raw titanium, its ingot, the portable tablet and the
Warden's tendril.

    python tools/generate-worlds-item-art.py [--preview OUT.png]

Colours come from the scripts that draw the same stuff as blocks, so the ore, the lump and the bar stay one metal, and the tablet is cut from
the Archive's stone. Seeded; re-running changes no file.
"""
import importlib.util
import os
import sys

import numpy as np
from PIL import Image

import painted_icon as art

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(HERE), 'modules/worlds/src/main/resources/assets/ascension_worlds/textures/item')

_spec = importlib.util.spec_from_file_location('moon_art', os.path.join(HERE, 'generate-moon-materials-art.py'))
moon = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(moon)

TITAN, ROCK, STONE = (np.array(p, float) for p in (moon.TITAN, moon.DEEP, moon.ANORTH))
TEAL = np.array(moon.TEAL[1:], float)
METAL = art.tones('#23253a', '#4a4f6c', '#7a82a4', '#aab2ce', '#dfe5f4', '#ffffff')
SHEEN = art.tones('#5b6fc0', '#7fa6e6', '#a88ce0', '#d3a6dc')       # anodised titanium, thin film to thick
HIDE = art.tones('#050910', '#0a1622', '#112636', '#18404c', '#2a686c', '#62a8a0')
LIT = art.tones('#0f6f78', '#22aeb0', '#63e6da', '#e6fffa')
CUT = art.tones('#2a0f16', '#5a2430', '#93505a', '#d8b8a8')


def raw_titanium():
    """A broken lump of dark rock with the metal showing in it: hard grey faces, bright only along their edges, blue and violet in the dents."""
    p = art.Painting(21)
    for face, v in ((((4, 40), (12, 30), (24, 34), (26, 48), (10, 52)), .58), (((10, 52), (26, 48), (36, 60), (19, 60)), .30), (((26, 48), (46, 46), (54, 55), (36, 60)), .16),
                    (((46, 46), (58, 42), (61, 50), (54, 55)), .10)):
        p.facet(face, ROCK, v, v - .14)
    A, B, C, D, E, F = (10, 24), (19, 12), (30, 17), (36, 5), (48, 9), (60, 26)
    G, H, I, J, L, M = (58, 43), (46, 49), (28, 51), (14, 41), (25, 32), (43, 28)
    faces = (((A, B, C, L), .74, .50, 0), ((A, L, J), .44, .30, 2), ((C, D, M, L), .86, .56, 1), ((D, E, M), .62, .40, 0), ((E, F, M), .34, .16, 2),
             ((F, G, H, M), .20, .08, 2), ((L, M, H, I), .50, .28, 1), ((L, I, J), .24, .14, 0))
    for points, v0, v1, tint in faces:
        m = p.facet(points, METAL, v0, v1)
        x, y = np.mean(points, 0)
        p.tint(m, SHEEN[tint] * .85, .46 * p.blob(x + 2, y + 3, 7, 5, 30))
    whole = p.solid.copy()
    for edge, v in (((A, B, C, D, E), 1.0), ((L, C), .92), ((L, M, E), .88), ((M, H), .52), ((J, L), .72)):
        p.line(edge, 1.5, METAL, v, inside=whole)
    for x, y in ((22, 25), (39, 40), (50, 33)):                        # dents, still holding rock
        p.disc(x, y, 2.6, ROCK, .30, ry=1.8)
    for x, y in ((9, 45), (24, 56), (47, 54)):
        p.disc(x, y, 1.7, METAL, .60)
    return p


def titanium_ingot():
    """A cast bar with sloping sides, a maker's hollow in its top, and the metal's own rainbow across it."""
    p = art.Painting(22)
    at = lambda a, b, z: (4 + 38 * a + 18 * b, 43 - 20 * a + 11 * b - 15 * z)
    top = [at(.07, .15, 1), at(.93, .15, 1), at(.93, .85, 1), at(.07, .85, 1)]
    end = p.facet([at(0, 0, 0), at(0, 1, 0), top[3], top[0]], TITAN, .46, .66)
    side = p.facet([at(0, 1, 0), at(1, 1, 0), top[2], top[3]], TITAN, .16, .36)
    face = p.facet(top, TITAN, .92, .74)
    hollow = p.facet([at(.20, .34, 1), at(.80, .34, 1), at(.80, .68, 1), at(.20, .68, 1)], TITAN, .58, .78)
    p.line([at(.20, .34, 1), at(.80, .34, 1)], 1.6, TITAN, .34, inside=face)
    p.line([at(.20, .68, 1), at(.80, .68, 1)], 1.4, TITAN, 1.0, inside=face)
    for d, tint in ((.30, .0), (.46, .35), (.62, .70), (.76, 1.0)):
        x, y = at(d, .5, 1)
        p.tint(face, art.ramp(SHEEN, np.array([tint]))[0], .42 * p.blob(x, y, 4.0, 16, 25))
    x, y = at(.55, 1, .5)
    p.tint(side, SHEEN[2], .45 * p.blob(x, y, 15, 5, -28))
    p.line([top[3], top[2]], 1.4, TITAN, 1.0, inside=face | side)
    p.line([top[0], top[3]], 1.4, TITAN, 1.0, inside=face | end)
    return p


# The builders' script, a mark a cell: carved (c), carved and still alight (l). Placed on the finished 32 x 32 picture.
INSCRIPTION = ['.....ccc.....',
               '...cc.l.cc...',
               '..c..lll..c..',
               '...cc.l.cc...',
               '.....ccc.....',
               '.............',
               'll.l.lll.l.ll',
               '.l.lll..ll.l.',
               '.............',
               'l.ll.l.lll.cc',
               'lll..lll.l.c.',
               '.............',
               'll.lll.cc....',
               '.lll.l..c....',
               '.............',
               'ccc.c.cc.c...',
               '..c.ccc..cc..']


def archive_tablet():
    """A slab of the Archive's pale stone, one corner lost, the eye at its head and the voice's words under it."""
    p = art.Painting(23)
    back = [(13, 9), (41, 9), (46, 14), (46, 21), (53, 25), (53, 59), (17, 59), (13, 55)]
    p.shape(back, STONE, .12, 1.0, smooth=False)
    front = [(10, 6), (38, 6), (40, 11), (44, 13), (43, 18), (49, 22), (49, 55), (10, 55)]
    f = p.shape(front, STONE, .66, 2.2, smooth=False, light=.45, grain=.10)
    p.tint(f, STONE[1], .30 * p.blob(46, 52, 16, 14))
    p.line([(43, 18), (38, 24), (40, 28)], 1.6, STONE, .16, inside=f)
    p.line([(10, 47), (15, 50), (16, 55)], 1.6, STONE, .18, inside=f)
    return p


def inscribe(picture, left=8, top=8):
    picture = picture.copy()
    px = picture.load()
    for y, row in enumerate(INSCRIPTION):
        for x, c in enumerate(row):
            if c != '.' and px[left + x, top + y][3]:
                px[left + x, top + y] = tuple(int(v) for v in (STONE[0] * .72 if c == 'c' else TEAL[2] if (x + 2 * y) % 5 else TEAL[3])) + (255,)
    return picture


def warden_tendril():
    """What the blind guard hears with, cut from its head: one bent beam like an antler's, points on its outer side only, soul lights in its hide."""
    p = art.Painting(24)
    beam = [(9, 56), (13, 45), (23, 37), (37, 34), (49, 27), (58, 13)]
    points = (([(12, 47), (6, 37), (4, 26), (7, 14)], 9), ([(21, 38), (17, 26), (18, 14), (24, 3)], 10), ([(35, 35), (35, 24), (38, 14), (45, 5)], 9.5))
    for bend, wide in points:
        p.limb(bend, wide, 2.0, HIDE, .56)
    p.limb(beam, 14, 2.0, HIDE, .64, bulge=5)
    whole = p.solid.copy()
    p.tint(whole, HIDE[0], .62 * p.blob(35, 43, 20, 8, -28))           # the side turned from the light
    for bend in (beam, *(b for b, _ in points)):                       # light gathers toward each tip
        line, tip = art.curve(bend, False), bend[-1]
        p.limb([line[int(len(line) * .62)], line[int(len(line) * .82)], tip], .8, 2.0, LIT, .36, lit=True, inside=whole)
        p.lay(whole & (p.blob(*tip, 4.4) > .5), LIT, .25 + .8 * p.blob(*tip, 4.4), lit=True)
        p.tint(whole, LIT[1], .26 * p.blob(*tip, 9))
    for x, y, r in ((13.5, 45.5, 2.7), (22.5, 37.5, 2.7), (35, 33.5, 2.4), (46.5, 28, 1.9), (18, 27, 1.7), (6, 34, 1.5), (36, 23.5, 1.6)):
        p.tint(whole, LIT[1], .34 * p.blob(x, y, r * 2.4))
        p.disc(x, y, r, LIT, .62, r * .8, lit=True, inside=whole)
    p.disc(9, 56.2, 5.6, CUT, .16, 1.0, ry=4.6)                        # the cut: a dark rim, raw flesh, bone in the middle
    p.disc(9, 55.8, 4.3, CUT, .52, 1.2, ry=3.3)
    p.disc(8.6, 55.6, 1.7, CUT, 1.0, 1.0, ry=1.3)
    return p


ALL = {'raw_titanium': lambda: raw_titanium().finish(32, (22, 22, 34))[0], 'titanium_ingot': lambda: titanium_ingot().finish(32, (26, 26, 42))[0],
       'archive_tablet': lambda: inscribe(archive_tablet().finish(32, (52, 50, 47))[0]), 'warden_tendril': lambda: warden_tendril().finish(32, (2, 8, 11))[0]}


def main():
    made = {n: f() for n, f in ALL.items()}
    if '--preview' in sys.argv:
        sheet = Image.new('RGB', (330 * len(made), 370), (120, 120, 126))
        for i, im in enumerate(made.values()):
            big, small = im.resize((320, 320), 0), im
            sheet.paste(big, (330 * i + 5, 5), big)
            sheet.paste(small, (330 * i + 150, 332), small)
        sheet.save(sys.argv[sys.argv.index('--preview') + 1])
        return
    for name, im in made.items():
        im.save(os.path.join(OUT, name + '.png'))


if __name__ == '__main__':
    main()
