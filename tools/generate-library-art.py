#!/usr/bin/env python3
"""Builds the Enchantment Library: its block model and textures. Original art (docs/technical/art-guide.md), seeded, so
running it again writes the same bytes.

    python tools/generate-library-art.py            the model and its textures
    python tools/generate-library-art.py --classic  the flat cube it was until 2026-12-24, for a picture of old beside new

A walnut bookcase with four open sides: brass-shod corner posts on a dark stone foot, two shelves to a side, books of
every size that stand out by different amounts, one leaning, and on each side one book whose spine glows. A book lies open
in the lid. Everything keeps to Minecraft's sixteen pixels to a block. The recesses are closed in by the frame, so two
libraries side by side hide each other's insides (EnchantmentLibraryBlock.skipRendering): a wall of them costs what its
outside costs. The glow is one animated picture and full-bright faces, not light, and nothing here is drawn by code each
frame.
"""
import json
import os
import random
import sys

import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
ASSETS = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat')
NAME = 'ascension_combat:block/enchantment_library'
SIDES = ('north', 'east', 'south', 'west')

WALNUT = [(33, 21, 18), (48, 31, 25), (63, 42, 32), (80, 55, 41), (101, 72, 53)]
STONE = [(17, 13, 26), (27, 21, 41), (39, 31, 58), (56, 45, 82), (84, 70, 118)]
BRASS = [(74, 56, 28), (124, 97, 51), (178, 146, 84), (224, 196, 132), (250, 234, 186)]
PAPER = [(150, 132, 100), (190, 172, 134), (218, 203, 166), (237, 226, 196)]
GLOW = [(92, 44, 190), (140, 84, 236), (186, 138, 255), (232, 208, 255)]
# a book's leather, dark to light
LEATHER = {
    'wine': [(58, 14, 24), (92, 24, 36), (128, 40, 50), (164, 66, 70)],
    'navy': [(16, 24, 56), (28, 42, 88), (44, 64, 122), (74, 98, 160)],
    'moss': [(22, 40, 24), (38, 64, 36), (58, 90, 50), (90, 122, 74)],
    'ochre': [(88, 56, 18), (128, 86, 28), (170, 120, 44), (206, 160, 76)],
    'plum': [(42, 22, 60), (66, 36, 92), (94, 56, 126), (130, 88, 162)],
    'slate': [(34, 38, 48), (54, 60, 74), (80, 88, 104), (116, 124, 140)],
    'rust': [(80, 32, 14), (118, 52, 24), (156, 78, 40), (192, 114, 68)],
    'rune': [(20, 12, 38), (32, 20, 60), (48, 32, 86), (70, 50, 118)],
}
CELL = {name: (8 * (i % 4), 8 * (i // 4)) for i, name in enumerate(LEATHER)}   # in library_books.png, 32 x 32

# one row a shelf, upper then lower, for each side: (leather, width, height, how far it stands out); a gap is ('', width);
# a leaning book is marked by a fifth value
SHELVES = {
    'north': ([('navy', 2, 5, 1.9), ('ochre', 1, 4, 1.6), ('wine', 2, 4, 2.3), ('rune', 3, 5, 2.7), ('moss', 2, 4, 1.7), ('slate', 2, 5, 2.1)],
              [('rust', 2, 4, 2.2), ('plum', 3, 5, 1.8), ('moss', 1, 5, 2.3), ('navy', 2, 4, 1.7), ('', 2.4), ('ochre', 1.6, 4.6, 2.0, 'lean')]),
    'east': ([('plum', 2, 4, 2.2), ('slate', 2, 5, 1.7), ('', 2.4), ('wine', 1.6, 4.6, 2.1, 'lean'), ('ochre', 2, 5, 1.8), ('navy', 2, 4, 2.4)],
             [('moss', 2, 5, 1.8), ('wine', 1, 4, 2.2), ('rune', 3, 5, 2.7), ('rust', 2, 5, 1.9), ('slate', 1, 4, 1.6), ('plum', 3, 4, 2.2)]),
    'south': ([('ochre', 2, 4, 2.0), ('rune', 3, 5, 2.7), ('navy', 1, 4, 1.6), ('wine', 2, 5, 2.1), ('moss', 2, 4, 2.4), ('rust', 2, 5, 1.7)],
              [('slate', 3, 5, 2.0), ('navy', 2, 4, 2.4), ('plum', 1, 5, 1.7), ('rust', 2, 4, 2.1), ('wine', 2, 5, 1.8), ('ochre', 2, 4, 2.3)]),
    'west': ([('moss', 3, 4, 2.1), ('rust', 2, 5, 1.8), ('navy', 2, 5, 2.3), ('plum', 2, 4, 1.7), ('', 1.4), ('slate', 1.6, 4.6, 2.0, 'lean')],
             [('wine', 2, 5, 2.2), ('ochre', 2, 4, 1.7), ('slate', 1, 5, 2.0), ('moss', 2, 4, 2.4), ('rune', 3, 5, 2.7), ('navy', 2, 4, 1.8)]),
}
FLOORS = (8, 2)                                            # where each shelf's books stand
BACK = 3                                                   # how deep the shelves are


# ---------------------------------------------------------------- textures
def canvas(w, h=None):
    return np.zeros((h or w, w, 4), np.uint8)


def put(px, x, y, colour):
    px[y, x] = (*colour, 255)


def wood(rng, dark=0):
    """Upright boards, four pixels wide, with a quiet grain."""
    px = canvas(16)
    for x in range(16):
        board, along = x // 4, x % 4
        lean = rng.randrange(2)
        for y in range(16):
            tone = 2 + (along == 0) - (along == 3) - dark
            if (y * 7 + board * 5 + lean) % 11 == 0 and along in (1, 2):
                tone -= 1
            elif rng.random() < 0.10:
                tone += rng.choice((-1, 1))
            put(px, x, y, WALNUT[max(0, min(4, tone))])
    return px


def frame(rng):
    """The outside of the case: a stone foot, walnut posts shod in brass, a walnut head with a brass line."""
    px = canvas(16)
    for y in range(16):
        for x in range(16):
            post = min(x, 15 - x)
            if y >= 14:                                    # the foot
                tone = 3 if y == 14 else 1
                put(px, x, y, STONE[max(0, min(4, tone + (rng.random() < 0.18) - (rng.random() < 0.18)))])
            elif y < 3:                                    # the head
                tone = {0: 4, 1: 3, 2: 1}[y] - (rng.random() < 0.2)
                put(px, x, y, WALNUT[tone])
            else:
                left = x < 8
                tone = (3 if post == 0 else 2) if left else (1 if post == 0 else 2)
                put(px, x, y, WALNUT[tone - (rng.random() < 0.12)])
    for x in range(16):
        if 2 <= x <= 13:
            put(px, x, 1, BRASS[2 if x % 3 else 3])
    for x, tones in ((0, (3, 2)), (1, (2, 1)), (14, (3, 2)), (15, (2, 0))):
        put(px, x, 13, BRASS[tones[0]])                    # shoes and collars
        put(px, x, 12, BRASS[tones[1]])
        put(px, x, 3, BRASS[tones[0]])
    return px


def lid(rng):
    """From above: a rim of walnut with brass corners round a dark inlaid field; the open book lies in it."""
    px = canvas(16)
    for y in range(16):
        for x in range(16):
            ring = min(x, y, 15 - x, 15 - y)
            if ring < 2:
                lit = x == ring or y == ring
                put(px, x, y, WALNUT[(4 if ring == 0 else 3) if lit else (2 if ring == 0 else 1)])
            else:
                put(px, x, y, STONE[1 + (rng.random() < 0.22) - (ring == 2 and (x == 2 or y == 2))])
    for x in (0, 1, 14, 15):
        for y in (0, 1, 14, 15):
            put(px, x, y, BRASS[4 - (x in (1, 15)) - (y in (1, 15))])
    for i in range(4, 12):                                 # a thin inlay round the field
        for x, y in ((i, 3), (3, i), (i, 12), (12, i)):
            put(px, x, y, STONE[3])
    return px


def foot(rng):
    px = canvas(16)
    for y in range(16):
        for x in range(16):
            put(px, x, y, STONE[max(0, min(3, 1 + (rng.random() < 0.25) - (rng.random() < 0.2)))])
    return px


def books():
    """For each leather an 8 x 8 cell: the spine (3 x 5), the cover beside it (3 x 5), the paper on top (3 x 3)."""
    px = canvas(32)
    for i, (name, tones) in enumerate(LEATHER.items()):
        cx, cy = CELL[name]
        for y in range(5):
            for x in range(3):
                put(px, cx + x, cy + y, tones[(3, 2, 1)[x] if y else 3])
                put(px, cx + 3 + x, cy + y, tones[1 if y else 2])
        if name == 'rune':
            for x in range(3):
                put(px, cx + x, cy, BRASS[(3, 2, 1)[x]])
                put(px, cx + x, cy + 4, BRASS[(2, 2, 1)[x]])
        else:
            for y in ((1,), (3,), (1, 3), ())[(i * 3 + i // 4) % 4]:      # bands of gold leaf, four ways
                for x in range(3):
                    put(px, cx + x, cy + y, BRASS[(3, 2, 1)[x]])
        for y in range(3):
            for x in range(3):
                put(px, cx + x, cy + 5 + y, PAPER[2 if (x + y) % 2 else 1] if x != 0 or name != 'rune' else tones[2])
    # the open book: its cover, then two pages of 5 x 7, at the bottom of the picture
    for y in range(9):
        for x in range(12):
            edge = min(x, y, 11 - x, 8 - y)
            put(px, x, 16 + y, LEATHER['rune'][2 if edge == 0 and (x == 0 or y == 0) else 1])
    for x, y in ((0, 0), (11, 0), (0, 8), (11, 8)):
        put(px, x, 16 + y, BRASS[3])
    for y in range(7):
        for x in range(5):
            put(px, 13 + x, 16 + y, PAPER[3 if x < 3 else 2 if x == 3 else 1])
            put(px, 19 + x, 16 + y, PAPER[3 if x > 1 else 2 if x == 1 else 1])
    for x in range(12):
        put(px, 13 + x, 24, PAPER[1])                      # the cut edge of the pages
    return px


def glow(frames=16):
    """What shines, one frame under another: a slit in a spine (3 x 5), and broken lines of script on each page (5 x 7)."""
    px = canvas(16, 16 * frames)
    spine = [(1, 1), (1, 2), (1, 3)]
    left = [(0, 1), (1, 1), (3, 1), (1, 3), (2, 3), (0, 5), (2, 5), (3, 5)]
    right = [(1, 1), (3, 1), (4, 1), (1, 3), (2, 3), (4, 3), (1, 5), (2, 5)]
    for f in range(frames):
        for group, ox, oy, share in ((spine, 0, 0, 0.0), (left, 4, 0, 0.25), (right, 10, 0, 0.5)):
            for x, y in group:
                wave = 0.5 + 0.5 * np.cos(2 * np.pi * (f / frames - share - y / 9))
                t = 0.7 + wave * 2.3
                lo, hi = GLOW[int(t)], GLOW[min(3, int(t) + 1)]
                colour = tuple(round(a + (b - a) * (t - int(t))) for a, b in zip(lo, hi))
                put(px, ox + x, 16 * f + oy + y, colour)
    return px


# ---------------------------------------------------------------- the model
def around(k, element):
    """The same element on the side k quarter turns further: north, east, south, west."""
    for _ in range(k):
        (x0, y0, z0), (x1, y1, z1) = element['from'], element['to']
        element = dict(element, **{'from': [16 - z1, y0, x0], 'to': [16 - z0, y1, x1]})
        element['faces'] = {(SIDES[(SIDES.index(f) + 1) % 4] if f in SIDES else f):
                            dict(face, **({'cullface': SIDES[(SIDES.index(face['cullface']) + 1) % 4]} if face.get('cullface') in SIDES else {}))
                            for f, face in element['faces'].items()}
        if 'rotation' in element:
            r = element['rotation']
            x, y, z = r['origin']
            element['rotation'] = {'origin': [16 - z, y, x], 'axis': 'x' if r['axis'] == 'z' else 'z',
                                   'angle': -r['angle'] if r['axis'] == 'z' else r['angle']}
    return element


def tidy(v):
    return int(v) if v == int(v) else round(v, 3)


def face(texture, u0, v0, u1, v1, cull=None, of=16):
    out = {'uv': [tidy(q * 16 / of) for q in (u0, v0, u1, v1)], 'texture': '#' + texture}
    if cull:
        out['cullface'] = cull
    return out


def book(leather, x, wide, high, out, floor, left, right):
    """A standing book seen from the north; left and right say whether that side can be seen. x runs to the viewer's left."""
    cx, cy = CELL[leather]
    z = BACK - out
    faces = {'north': face('books', cx, cy, cx + wide, cy + 5, 'north', 32),
             'up': face('books', cx, cy + 5, cx + wide, cy + 5 + out, 'north', 32)}
    if left:
        faces['east'] = face('books', cx + 3, cy, cx + 3 + out, cy + 5, 'north', 32)
    if right:
        faces['west'] = face('books', cx + 3, cy, cx + 3 + out, cy + 5, 'north', 32)
    return {'from': [x, floor, z], 'to': [x + wide, floor + high, BACK], 'faces': faces}


def shining(element, faces):
    return dict(element, shade=False, neoforge_data={'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}, faces=faces)


def shelf(k, row, floor):
    """A row of books on side k, from the viewer's right to their left."""
    out, x = [], 2.0
    for i, item in enumerate(row):
        if not item[0]:
            x += item[1]
            continue
        leather, wide, high, depth = item[:4]
        if len(item) == 5:                                 # it leans on the books before it
            element = book(leather, x - 0.2, wide, high, depth, floor, True, True)
            element['rotation'] = {'origin': [tidy(x + wide), floor, 1.5], 'axis': 'z', 'angle': 22.5}
        else:
            def hidden(other):
                return other is None or (other[0] and len(other) == 4 and other[2] >= high and other[3] >= depth)
            element = book(leather, x, wide, high, depth, floor, not hidden(row[i + 1] if i + 1 < len(row) else None),
                           not hidden(row[i - 1] if i else None))
        out.append(around(k, element))
        if leather == 'rune':
            z = BACK - depth - 0.02
            out.append(around(k, shining({'from': [x, floor, z], 'to': [x + wide, floor + high, z]},
                                         {'north': face('glow', 0, 0, 3, 5, 'north')})))
        x += wide
    return out


def tidied(element):
    return dict(element, **{'from': [tidy(v) for v in element['from']], 'to': [tidy(v) for v in element['to']]})


def model():
    parts = [
        {'from': [0, 0, 0], 'to': [16, 2, 16], 'faces': dict(
            {s: face('frame', 0, 14, 16, 16, s) for s in SIDES}, up=face('foot', 0, 0, 16, 16), down=face('foot', 0, 0, 16, 16, 'down'))},
        {'from': [0, 13, 0], 'to': [16, 15, 16], 'faces': dict(
            {s: face('frame', 0, 1, 16, 3, s) for s in SIDES}, up=face('lid', 0, 0, 16, 16, 'up'), down=face('back', 0, 0, 16, 16))},
    ]
    for k, side in enumerate(SIDES):
        parts.append(around(k, {'from': [0, 15, 0], 'to': [16 if k % 2 == 0 else 14, 16, 2], 'faces': {
            'north': face('frame', 0 if k % 2 == 0 else 2, 0, 16, 1, 'north'), 'south': face('wood', 2, 0, 14, 1, 'up'),
            'up': face('lid', 0, 0, 16 if k % 2 == 0 else 14, 2, 'up')}}) if k % 2 == 0 else
            around(k, {'from': [2, 15, 0], 'to': [14, 16, 2], 'faces': {
                'north': face('frame', 2, 0, 14, 1, 'north'), 'south': face('wood', 2, 0, 14, 1, 'up'), 'up': face('lid', 2, 0, 14, 2, 'up')}}))
        parts.append(around(k, {'from': [0, 2, 0], 'to': [2, 13, 2], 'faces': {
            'north': face('frame', 14, 3, 16, 14, 'north'), 'west': face('frame', 0, 3, 2, 14, 'west'),
            'east': face('wood', 5, 3, 7, 14, 'north'), 'south': face('wood', 5, 3, 7, 14, 'west')}}))
        parts.append(around(k, {'from': [BACK, 2, BACK], 'to': [16 - BACK, 13, BACK], 'faces': {
            'north': face('back', 3, 3, 13, 14, 'north')}}))
        parts.append(around(k, {'from': [2, 2, 2], 'to': [3, 13, 3], 'faces': {      # keeps the corners of two sides apart
            'north': face('back', 13, 3, 14, 14, 'north'), 'west': face('back', 2, 3, 3, 14, 'west'),
            'east': face('back', 13, 3, 14, 14, 'north'), 'south': face('back', 2, 3, 3, 14, 'west')}}))
        parts.append(around(k, {'from': [2, 7, 0.5], 'to': [14, 8, BACK], 'faces': {
            'north': face('wood', 2, 15, 14, 16, 'north'), 'up': face('wood', 2, 4, 14, 6.5, 'north'), 'down': face('back', 2, 4, 14, 6.5, 'north')}}))
        for row, floor in zip(SHELVES[side], FLOORS):
            parts += shelf(k, row, floor)
    # the open book in the lid, read from the south
    parts.append({'from': [2.5, 15, 3.8], 'to': [13.5, 15.3, 12.2], 'faces': dict(
        {s: face('books', 1, 17, 11, 17.3, 'up', 32) for s in SIDES}, up=face('books', 0, 16, 12, 25, 'up', 32))})
    for x0, x1, u, g in ((3, 7.9, 13, 4), (8.1, 13, 19, 10)):
        parts.append({'from': [x0, 15.3, 4.4], 'to': [x1, 15.85, 11.6], 'faces': dict(
            {s: face('books', 13, 24, 18, 24.5, 'up', 32) for s in SIDES}, up=face('books', u, 16, u + 5, 23, 'up', 32))})
        parts.append(shining({'from': [x0, 15.87, 4.4], 'to': [x1, 15.87, 11.6]}, {'up': face('glow', g, 0, g + 5, 7, 'up')}))
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': dict(
        {'particle': NAME + '_wood'}, **{t: NAME + '_' + t for t in ('frame', 'wood', 'back', 'lid', 'foot', 'books', 'glow')}),
        'elements': [tidied(p) for p in parts]}


# ---------------------------------------------------------------- the flat cube it was
def classic():
    planks, lids = [(58, 38, 26), (70, 46, 31), (50, 32, 22)], [(64, 42, 120), (78, 52, 140), (54, 34, 100)]
    spines, rune = [(120, 40, 52), (46, 84, 110), (70, 110, 70), (150, 118, 50), (96, 60, 130), (40, 40, 60)], (170, 120, 230)
    rng = random.Random(11)
    side = [[planks[rng.randrange(3)] for _ in range(16)] for _ in range(16)]
    for top in (1, 9):
        x = 1
        while x < 15:
            width, colour = rng.choice((1, 2, 2, 3)), spines[rng.randrange(6)]
            for xx in range(x, min(x + width, 15)):
                for yy in range(top, top + 6):
                    side[yy][xx] = tuple(max(0, c - 12 * (xx == x)) for c in colour)
            x += width
    for xx in range(16):
        side[0][xx] = side[7][xx] = side[8][xx] = side[15][xx] = planks[2]
    for xx in (3, 7, 11):
        side[7][xx] = rune
    rng = random.Random(12)
    lid_ = [[lids[rng.randrange(3)] for _ in range(16)] for _ in range(16)]
    for i in range(16):
        lid_[0][i] = lid_[15][i] = lid_[i][0] = lid_[i][15] = lids[2]
    for i in range(5, 11):
        lid_[5][i] = lid_[10][i] = lid_[i][5] = lid_[i][10] = rune
    save(np.dstack([np.array(side, np.uint8), np.full((16, 16), 255, np.uint8)]), 'side')
    save(np.dstack([np.array(lid_, np.uint8), np.full((16, 16), 255, np.uint8)]), 'top')
    return {'parent': 'minecraft:block/cube_column', 'textures': {'end': NAME + '_top', 'side': NAME + '_side'}}


def save(px, name):
    Image.fromarray(px, 'RGBA').save(os.path.join(ASSETS, 'textures', 'block', 'enchantment_library_%s.png' % name), optimize=True)


def main():
    if '--classic' in sys.argv:
        made = classic()
    else:
        for name, px in (('frame', frame(random.Random(21))), ('wood', wood(random.Random(22))), ('back', wood(random.Random(23), 2)),
                         ('lid', lid(random.Random(24))), ('foot', foot(random.Random(25))), ('books', books()), ('glow', glow())):
            save(px, name)
        with open(os.path.join(ASSETS, 'textures', 'block', 'enchantment_library_glow.png.mcmeta'), 'w', newline='\n') as f:
            f.write('{ "animation": { "frametime": 3, "interpolate": true } }\n')
        made = model()
    lines = [json.dumps(e) for e in made.pop('elements', [])]
    text = json.dumps(made, indent=2)[:-2]
    if lines:
        text += ',\n  "elements": [\n    ' + ',\n    '.join(lines) + '\n  ]'
    with open(os.path.join(ASSETS, 'models', 'block', 'enchantment_library.json'), 'w', newline='\n') as f:
        f.write(text + '\n}\n')
    print('%d elements, %d faces' % (len(lines), sum(line.count('"uv"') for line in lines)))


if __name__ == '__main__':
    main()
