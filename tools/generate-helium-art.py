#!/usr/bin/env python3
"""Helium, and the air tanks (docs/technical/materials-art.md): the item, the ore in the ground, the tank it is carried in.

    python tools/generate-helium-art.py

Real helium is a colourless gas; it shows itself only when lit, by a pale peach glow going to violet at the edges. Here it is frozen into a
pale, frosted metal, warm in its cracks: the look Sanchit chose of three (2026-12-23). Seeded; re-running changes no file.
"""
import importlib.util
import json
import math
import os
import random

import numpy as np
from PIL import Image

import painted_icon as art

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

_spec = importlib.util.spec_from_file_location('moon_art', os.path.join(HERE, 'generate-moon-materials-art.py'))
moon = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(moon)

FROST = art.tones('#4c4a66', '#8480a4', '#b8b4d0', '#dcdaea', '#f3f1fa', '#ffffff')
STEEL = art.tones('#1a202a', '#343e4c', '#546171', '#7c8b9c', '#aab8c7', '#dce6ee')
PEACH, VIOLET = (255, 198, 158), (156, 112, 214)
GAS = art.tones('#4a3480', '#8a62c8', '#d888b8', '#ffb890', '#ffdcbc', '#fff6ea')   # its glow, from the rim to the middle
OUTLINE = (34, 30, 48)


# ---- the item, 32 x 32 ------------------------------------------------------------------------------------------------------------------

def item():
    p = art.Painting(11)
    A, B, C, D, E, F = (14, 22), (24, 10), (36, 14), (44, 6), (55, 16), (52, 30)
    G, H, I, J, L, M = (59, 40), (50, 54), (36, 50), (28, 58), (12, 52), (7, 38)
    P, Q, R, S = (25, 27), (45, 21), (40, 37), (22, 44)
    for face, v in (((B, A, P), .90), ((B, C, P), .98), ((D, C, Q), .97), ((D, E, Q), .80), ((E, F, Q), .42), ((C, Q, R, P), .72), ((Q, F, R), .50),
                    ((F, G, R), .36), ((G, H, R), .18), ((R, H, I), .26), ((A, P, S, M), .80), ((P, R, S), .58), ((S, R, I), .40), ((S, I, J), .20),
                    ((S, J, L), .32), ((M, L, S), .62)):
        p.facet(face, FROST, v + .05, v - .07)
    body = p.solid.copy()
    p.tint(body, PEACH, .50 * p.blob(28, 20, 12, 9))
    p.tint(body, VIOLET, .34 * p.blob(48, 46, 15, 12))
    crack = [P, (30, 31), (29, 37), R, (44, 44), (42, 50)]
    p.line(crack, 2.8, GAS, .45, lit=True, inside=body)
    p.line(crack, 1.4, GAS, .95, lit=True, inside=body)
    p.line([(29, 37), S, (15, 45)], 1.8, GAS, .72, lit=True, inside=body)
    for x, y, s in ((27, 14, 3.0), (49, 13, 2.6), (13, 32, 2.4)):
        p.line([(x - s, y + s), (x + s, y - s)], 1.4, FROST, 1.0)
        p.line([(x - s * .7, y - s * .7), (x + s * .7, y + s * .7)], 1.2, FROST, 1.0)
    return p.finish(32, OUTLINE)[0]


# ---- the ore, 16 x 16 -------------------------------------------------------------------------------------------------------------------

def gas(v):
    return tuple(int(c) for c in art.ramp(GAS, np.array([v]))[0])


GRAINS = [['..ffd.', '.fw*fd', 'fW**wd', 'fw**fd', '.d*wd.', '..dd..'], ['.fwf.', 'fW*wd', 'f**fd', '.ddd.'], ['.ff.', 'fW*d', '.dd.'], ['fw', 'wd']]


def ore():
    """Metal grains rimed with frost, warm where the gas is thickest."""
    face, light = moon.deep_stone(random.Random(14)), moon.new()
    tone = {'f': FROST[2], 'w': FROST[4], 'W': FROST[5], 'd': FROST[0]}
    for g, x0, y0, flip in ((0, 1, 1, False), (1, 10, 2, True), (2, 5, 9, False), (0, 9, 8, True), (1, 1, 12, False), (3, 14, 14, False), (3, 8, 5, True)):
        for y, row in enumerate(GRAINS[g]):
            for x, c in enumerate(row[::-1] if flip else row):
                at = ((x0 + x) % 16, (y0 + y) % 16)
                if c == '*':
                    light.putpixel(at, gas(.84 - .1 * y / 4) + (255,))
                    face.putpixel(at, gas(.84 - .1 * y / 4) + (255,))
                elif c != '.':
                    face.putpixel(at, tuple(int(v) for v in tone[c]) + (255,))
    return face, light


# ---- the tanks, one 64 x 64 sheet each: eight sides of 8 x 26, then the small parts -------------------------------------------------------

def tank(helium):
    rng = random.Random(301)
    im = Image.new('RGBA', (64, 64))
    light = Image.new('RGBA', (64, 64))
    s = lambda v: tuple(int(c) for c in art.ramp(STEEL, np.array([v]))[0])
    f = lambda v: tuple(int(c) for c in art.ramp(FROST, np.array([v]))[0])

    def put(x, y, c, lit=False):
        im.putpixel((x, y), c + (255,))
        if lit:
            light.putpixel((x, y), c + (255,))

    edge = [rng.randint(3, 10) for _ in range(64)]
    edge = [round((edge[i - 1] + 2 * edge[i] + edge[(i + 1) % 64]) / 4) + rng.choice((0, 0, 1, 2)) for i in range(64)]
    for x in range(64):
        side, u = divmod(x, 8)
        for y in range(26):
            v = .50 + (.10 if u == 0 else -.10 if u == 7 else 0) + rng.uniform(-.025, .025)
            if y in (0, 1):
                v += .20 - .12 * y
            if y in (4, 20):
                v += .26
            if y in (5, 21):
                v += .08
            if y in (6, 22):
                v -= .26
            if y >= 24:
                v = .16 if y == 24 else .08
            put(x, y, s(v))
            if side % 2 and u in (1, 6) and y in (5, 21):
                put(x, y, s(.95))
            if not helium:
                if y in (9, 10, 11):
                    put(x, y, tuple(int(c) for c in moon.mix((120, 156, 184), (226, 240, 250), {9: .9, 10: .55, 11: .15}[y])))
                if side % 2 == 0 and 2 <= u <= 5 and 13 <= y <= 18:      # a sight glass with the liquid standing in it
                    rim = u in (2, 5) or y in (13, 18)
                    put(x, y, s(.10) if rim else (232, 246, 255) if y == 15 else (116, 178, 224) if y > 15 else (52, 78, 104), not rim and y >= 15)
            else:
                if y in (9, 10, 11):
                    put(x, y, gas({9: .95, 10: .78, 11: .5}[y]))
                if y >= 23 - edge[x] and y < 24:
                    top = y - (23 - edge[x])
                    put(x, y, f(.98 if top == 0 else .88 - .02 * top + rng.uniform(-.06, .04) - (.1 if u == 7 else 0)))
    accent = (214, 206, 240) if helium else (150, 196, 226)
    for y in range(28, 44):                                               # the round top, seen from above
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 35.5), (abs(x - 7.5) + abs(y - 35.5)) * .7071)
            put(x, y, s(.72 - .05 * d + rng.uniform(-.02, .02) + (.12 if x + y < 42 else 0)))
    for y in range(28, 34):                                               # shoulder, neck, handle and spout
        for x in range(16, 40):
            put(x, y, s(.66 - .08 * (y - 28) + (.08 if (x - 16) % 6 == 0 else 0)))
        for x in range(40, 56):
            shade = 1.08 - .13 * (y - 28)
            put(x, y, tuple(min(255, int(c * shade)) for c in accent))
    return im, light


def tank_model(name, glows):
    """An octagonal bottle from four boxes, each lending its two ends; every side has its own strip of the sheet, so a window is where it is drawn."""
    tex = 'ascension_atmosphere:item/' + name
    elements = []

    def ring(radius, y0, y1, row, cap, texture='#body', out=0.0, lit=False):
        half = radius * math.tan(math.radians(22.5))
        for i, (axis, angle) in enumerate((('x', 0), ('x', 45), ('z', 0), ('x', -45))):
            r, h = radius + out, half
            lift = 0 if lit else .004 * i
            frm, to = ([8 - r, y0, 8 - h], [8 + r, y1 + lift, 8 + h]) if axis == 'x' else ([8 - h, y0, 8 - r], [8 + h, y1 + lift, 8 + r])
            faces = {}
            for j, face in enumerate(('west', 'east') if axis == 'x' else ('north', 'south')):
                s = (i + 4 * j) % 8
                uv = [s * 2, 0, s * 2 + 2, 6.5] if row is None else [4 + s % 4, row, 5 + s % 4, row + 1]
                faces[face] = {'uv': uv, 'texture': texture}
            if cap:
                faces['up'] = {'uv': [.5, 7.5, 3.5, 10.5], 'texture': texture}
            e = {'from': [round(v, 3) for v in frm], 'to': [round(v, 3) for v in to], 'faces': faces}
            if angle:
                e['rotation'] = {'angle': angle, 'axis': 'y', 'origin': [8, 0, 8]}
            if lit:
                e['shade'] = False
                e['neoforge_data'] = {'block_light': 14, 'sky_light': 14, 'ambient_occlusion': False}
            elements.append(e)

    def block(frm, to, uv):
        elements.append({'from': frm, 'to': to, 'faces': {n: {'uv': uv, 'texture': '#body'} for n in ('north', 'south', 'east', 'west', 'up', 'down')}})

    ring(4, 0, 12, None, True)
    if glows:
        ring(4, 0, 12, None, False, '#glow', .02, True)
    ring(3, 12, 13.2, 7, True)
    block([6.8, 13.2, 6.8], [9.2, 14.4, 9.2], [4, 7, 5.5, 8])
    block([5, 14.4, 7.3], [11, 15.5, 8.7], [10, 7, 14, 8.25])
    block([9.2, 13.4, 7.4], [10.8, 14.2, 8.6], [5.5, 7, 7, 8])
    elements.append({'from': [5, 0, 5], 'to': [11, .01, 11], 'faces': {'down': {'uv': [.5, 7.5, 3.5, 10.5], 'texture': '#body'}}})
    textures = {'particle': tex, 'body': tex}
    if glows:
        textures['glow'] = tex + '_glow'
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': textures, 'elements': elements, 'display': HELD}


HELD = {
    'gui': {'rotation': [24, 45, 0], 'translation': [0, 0, 0], 'scale': [1.05, 1.05, 1.05]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
    'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
    'firstperson_righthand': {'rotation': [4, 62, 0], 'translation': [-1, 4.4, 0], 'scale': [0.62, 0.62, 0.62]},
    'firstperson_lefthand': {'rotation': [4, 242, 0], 'translation': [-1, 4.4, 0], 'scale': [0.62, 0.62, 0.62]},
}


# ---- writing ----------------------------------------------------------------------------------------------------------------------------

def write(module, rel, what):
    path = os.path.join(ROOT, 'modules', module, 'src', 'main', 'resources', 'assets', 'ascension_' + module, rel)
    if isinstance(what, dict):
        with open(path, 'w', newline='\n') as f:
            json.dump(what, f, indent=2)
            f.write('\n')
    else:
        what.save(path)


def main():
    write('worlds', 'textures/item/raw_helium.png', item())
    for picture, tail in zip(ore(), ('', '_glow')):
        write('worlds', f'textures/block/lunar_helium_ore{tail}.png', picture)
    write('atmosphere', 'textures/item/oxygen_tank_helium_body.png', tank(True)[0])
    write('atmosphere', 'models/item/oxygen_tank_helium.json', tank_model('oxygen_tank_helium_body', False))
    for picture, tail in zip(tank(False), ('', '_glow')):
        write('atmosphere', f'textures/item/oxygen_tank_body{tail}.png', picture)
    write('atmosphere', 'models/item/oxygen_tank.json', tank_model('oxygen_tank_body', True))


if __name__ == '__main__':
    main()
