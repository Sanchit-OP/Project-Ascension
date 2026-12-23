#!/usr/bin/env python3
"""Helium in three looks, and the air tanks (docs/technical/materials-art.md): the item, the ore in the ground, the tank it is carried in.

    python tools/generate-helium-art.py

Real helium is a colourless gas; it shows itself only when lit, by a pale peach glow going to violet at the edges. All three looks keep that
one fact and differ in what holds the gas:

  crystal   sealed in clear crystal, the glow drifting inside it
  frost     frozen into a pale, frosted metal
  vial      round pockets in the rock, carried home in a glass vial of the ancients

The look named in CHOSEN goes into the modules; the others become resource packs in design/materials/packs. Seeded; re-running changes no file.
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
CHOSEN = 'vial'
PACKS = os.path.join(ROOT, 'design', 'materials', 'packs')

_spec = importlib.util.spec_from_file_location('moon_art', os.path.join(HERE, 'generate-moon-materials-art.py'))
moon = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(moon)

GLASS = art.tones('#3f4258', '#747a92', '#aab2c6', '#d6dde9', '#f6f9fd', '#ffffff')
FROST = art.tones('#4c4a66', '#8480a4', '#b8b4d0', '#dcdaea', '#f3f1fa', '#ffffff')
BASALT = art.tones('#101018', '#22222e', '#383846', '#565666', '#7c7c8c')
PALE = art.tones('#5c5a56', '#8e8b85', '#bdb9b1', '#dedad2', '#f6f3ec')
STEEL = art.tones('#1a202a', '#343e4c', '#546171', '#7c8b9c', '#aab8c7', '#dce6ee')
CREAM, PEACH, ROSE, VIOLET = (255, 246, 232), (255, 198, 158), (238, 146, 176), (156, 112, 214)
GAS = art.tones('#4a3480', '#8a62c8', '#d888b8', '#ffb890', '#ffdcbc', '#fff6ea')   # its glow, from the rim to the middle
FRAMES, TICKS = 16, 4
OUTLINE = (34, 30, 48)


# ---- the item, 32 x 32 ------------------------------------------------------------------------------------------------------------------

def prism(p, foot, length, w, angle, phase):
    """A clear six-sided crystal, pointed at both ends, with the gas adrift in it: bright face, see-through face, dark face."""
    at = lambda *q: art.along(q, foot, angle)
    a, b, m = w * .9, length - w * 1.5, w * .34
    whole = p.mask(at((0, 0), (a, -w), (b, -w), (length, 0), (b, w), (a, w)))
    p.facet(at((b, -w), (a, -w), (a, -m), (b, -m)), GLASS, .74, .56)
    p.facet(at((a, -m), (b, -m), (b, m), (a, m)), GLASS, .22, .34)
    p.facet(at((a, m), (b, m), (b, w), (a, w)), GLASS, .10, .20)
    p.facet(at((length, 0), (b, -w), (b, -m)), GLASS, .96, .84)
    p.facet(at((length, 0), (b, -m), (b, m)), GLASS, .66, .48)
    p.facet(at((length, 0), (b, m), (b, w)), GLASS, .34, .22)
    p.facet(at((0, 0), (a, -w), (a, w)), GLASS, .12, .40)
    (x, y), = at((length * (.46 + .15 * math.sin(phase)), w * .10 * math.cos(phase)))
    inner = p.mask(at((a * .6, 0), (a, -w * .80), (b, -w * .80), (length - w * .5, 0), (b, w * .80), (a, w * .80)))
    p.tint(inner, VIOLET, .92 * p.blob(x, y, length * .36, w * 1.1, angle), lit=.34)
    p.tint(inner, ROSE, .95 * p.blob(x, y, length * .29, w * .80, angle))
    p.tint(inner, PEACH, .98 * p.blob(x, y, length * .20, w * .58, angle))
    p.tint(inner, CREAM, 1.0 * p.blob(x, y, length * .13, w * .40, angle))
    p.line(at((a, -m), (b, -m), (length, 0)), .9, GLASS, .90, inside=whole)
    p.line(at((a, m), (b, m), (length, 0)), .7, GLASS, .50, inside=whole)
    p.line(at((b, -w), (b, -m), (b, m), (b, w)), .7, GLASS, .80, inside=whole)
    p.line(at((a + 1, -w + .9), (b, -w + .9)), 1.5, GLASS, 1.0, inside=whole)


def crystal_item(k):
    t = 2 * math.pi * k / FRAMES
    p = art.Painting()
    prism(p, (34, 57), 36, 6.4, -34, t + 2.1)
    prism(p, (24, 58), 25, 5.4, -128, t + 4.2)
    prism(p, (25, 61), 59, 9.0, -72, t)
    return p.finish(32, OUTLINE)


def frost_item(k):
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
    return p.finish(32, OUTLINE)


def vial_item(k):
    t = 2 * math.pi * k / FRAMES
    p = art.Painting(5)
    at = lambda *q: art.along(q, (7, 57), -45)
    r = 10.5
    round_end = [(16 + r * math.sin(a) * -1, -r * math.cos(a)) for a in np.linspace(0, math.pi, 14)]
    glass = p.mask(at(*round_end, (38, r), (46, 5.2), (54, 5.2), (54, -5.2), (46, -5.2), (38, -r)))
    across = (p.X - 7 + p.Y - 57) * math.sqrt(.5)          # how far to the right of the axis
    length = (p.X - 7 - (p.Y - 57)) * math.sqrt(.5)
    p.round(glass, GLASS, .34, 2.4)
    inside = p.mask(at(*[(16 + (u - 16) * .80, v * .80) for u, v in round_end], (38, r * .80), (45, 3.6), (45, -3.6), (38, -r * .80)))
    wave = across - 1.5 * np.sin(length * .26 + t) - .8 * np.sin(length * .50 - 2 * t)
    ends = np.clip(1.25 - np.abs(length - 26) / 19, 0, 1)
    p.lay(inside, GAS, .06 + .94 * ends * np.exp(-(wave / 4.6) ** 2), lit=True)
    p.lay(glass & (across < -5.6) & (across > -7.4) & (length > 17) & (length < 36), GLASS, 1.0)
    p.lay(glass & (np.abs(across + 5.4) < .9) & (length > 39) & (length < 42), GLASS, 1.0)
    for u in (12.5, 34):                                    # the ancients' setting: two pale rings
        p.shape(at((u, -r - .8), (u + 2.8, -r - .8), (u + 2.8, r + .8), (u, r + .8)), PALE, .58, 1.5, smooth=False)
    p.shape(at((49, -6.4), (52, -6.4), (52, 6.4), (49, 6.4)), PALE, .62, 1.5, smooth=False)
    p.shape(at((52, -4.6), (56, -6.8), (62, -5.6), (64, 0), (62, 5.6), (56, 6.8), (52, 4.6)), BASALT, .55, 3)
    return p.finish(32, OUTLINE)


# ---- the ore, 16 x 16 -------------------------------------------------------------------------------------------------------------------

BIG = ['..w..', '.wgd.', 'wg*gd', 'w**gd', 'g**gd', 'g*g*d', 'gg**d', 'dg*gd', '.ddd.']
SMALL = ['.w..', 'wgd.', 'w*gd', 'g**d', 'g*gd', '.dd.']
CHIP = ['.w.', 'w*d', 'g*d', '.d.']
KEY = {'w': (250, 252, 255), 'g': (176, 184, 204), 'd': (92, 92, 120)}


def host(seed=14):
    return moon.deep_stone(random.Random(seed))


def gas(v):
    return tuple(int(c) for c in art.ramp(GAS, np.array([v]))[0])


def crystal_ore(k):
    face, light = host(), moon.new()
    t = 2 * math.pi * k / FRAMES
    for stamp, x0, y0, flip, turn in ((BIG, 1, 1, False, 0), (SMALL, 10, 0, True, 2.0), (SMALL, 7, 9, False, 4.0), (CHIP, 12, 8, True, 1.0), (CHIP, 2, 12, False, 3.0)):
        h = len(stamp)
        for y, row in enumerate(stamp):
            for x, c in enumerate(row[::-1] if flip else row):
                if c == '.':
                    continue
                at = (x0 + x, y0 + y)
                if c == '*':
                    colour = gas(.76 + .22 * math.sin(t + turn - y * 5 / h))
                    light.putpixel(at, colour + (255,))
                else:
                    colour = KEY[c if not flip else {'w': 'g', 'g': 'w' if y < 2 else 'g'}.get(c, c)]
                face.putpixel(at, colour + (255,))
    return face, light


GRAINS = [['..ffd.', '.fw*fd', 'fW**wd', 'fw**fd', '.d*wd.', '..dd..'], ['.fwf.', 'fW*wd', 'f**fd', '.ddd.'], ['.ff.', 'fW*d', '.dd.'], ['fw', 'wd']]


def frost_ore(k):
    """Metal grains rimed with frost, warm where the gas is thickest."""
    face, light = host(), moon.new()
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


BUBBLES = [['..kkk..', '.kW*vg.', 'kW*oo*w', 'k*ooo*w', 'kvoo*vw', '.gv*vw.', '..www..'], ['.kkk.', 'kW*vg', 'k*o*w', 'gv*vw', '.www.'], ['.k.', 'k*w', '.w.']]


def vial_ore(k):
    face, light = host(), moon.new()
    t = 2 * math.pi * k / FRAMES
    tone = {'k': (30, 28, 42), 'g': (112, 116, 140), 'w': (206, 212, 228), 'W': (255, 255, 255)}
    for b, x0, y0, turn in ((0, 0, 1, 0), (1, 9, 0, 2), (0, 8, 7, 4), (1, 1, 10, 1), (2, 6, 13, 3)):
        for y, row in enumerate(BUBBLES[b]):
            for x, c in enumerate(row):
                if c == '.':
                    continue
                at = (x0 + x, y0 + y)
                if c in tone:
                    face.putpixel(at, tone[c] + (255,))
                else:
                    colour = gas({'o': .96, '*': .72, 'v': .40}[c] + .07 * math.sin(t + turn + x - y))
                    face.putpixel(at, colour + (255,))
                    light.putpixel(at, colour + (255,))
    return face, light


# ---- the tanks, one 64 x 64 sheet each: eight sides of 8 x 26, then the small parts -------------------------------------------------------

def tank(look):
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
            if look == 'oxygen':
                if y in (9, 10, 11):
                    put(x, y, tuple(int(c) for c in moon.mix((120, 156, 184), (226, 240, 250), {9: .9, 10: .55, 11: .15}[y])))
                if side % 2 == 0 and 2 <= u <= 5 and 13 <= y <= 18:      # a sight glass with the liquid standing in it
                    rim = u in (2, 5) or y in (13, 18)
                    put(x, y, s(.10) if rim else (232, 246, 255) if y == 15 else (116, 178, 224) if y > 15 else (52, 78, 104), not rim and y >= 15)
            elif look == 'crystal':
                if y in (2, 3):
                    put(x, y, tuple(int(c) for c in GLASS[4 if y == 2 else 2]))
                if side % 2 == 0 and 8 <= y <= 19:                       # a tall window, pointed like the crystal
                    half = 3 if 10 <= y <= 17 else 2 if y in (9, 18) else 1
                    d = abs(u - 3.5)
                    if d < half + 1:
                        g = .98 - .20 * d - .055 * abs(y - 13.5) + .05 * math.sin(y * 1.3 + side)
                        put(x, y, tuple(int(c) for c in GLASS[4 if u < 4 else 1]) if d > half else gas(max(.15, g)), d <= half)
            elif look == 'frost':
                if y in (9, 10, 11):
                    put(x, y, gas({9: .95, 10: .78, 11: .5}[y]))
                if y >= 23 - edge[x] and y < 24:
                    top = y - (23 - edge[x])
                    put(x, y, f(.98 if top == 0 else .88 - .02 * top + rng.uniform(-.06, .04) - (.1 if u == 7 else 0)))
            elif look == 'vial':
                if 7 <= y <= 19:
                    rim = y in (7, 19)
                    bar = side % 2 and u in (3, 4)
                    g = .92 - .10 * abs(y - 13) + .10 * math.sin(x * 2 * math.pi / 16 + y * .6)
                    if rim:
                        put(x, y, s(.12))
                    elif bar:
                        put(x, y, s(.74 if u == 3 else .42))
                    else:
                        put(x, y, (255, 255, 255) if u == 1 and 9 <= y <= 12 else gas(max(.10, g)), True)
    accent = {'oxygen': (150, 196, 226), 'crystal': (255, 198, 158), 'frost': (214, 206, 240), 'vial': (238, 146, 176)}[look]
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


def tank_model(name):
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
    ring(4, 0, 12, None, False, '#glow', .02, True)
    ring(3, 12, 13.2, 7, True)
    block([6.8, 13.2, 6.8], [9.2, 14.4, 9.2], [4, 7, 5.5, 8])
    block([5, 14.4, 7.3], [11, 15.5, 8.7], [10, 7, 14, 8.25])
    block([9.2, 13.4, 7.4], [10.8, 14.2, 8.6], [5.5, 7, 7, 8])
    elements.append({'from': [5, 0, 5], 'to': [11, .01, 11], 'faces': {'down': {'uv': [.5, 7.5, 3.5, 10.5], 'texture': '#body'}}})
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'particle': tex, 'body': tex, 'glow': tex + '_glow'},
            'elements': elements, 'display': HELD}


HELD = {
    'gui': {'rotation': [24, 45, 0], 'translation': [0, 0, 0], 'scale': [1.05, 1.05, 1.05]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
    'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
    'firstperson_righthand': {'rotation': [4, 62, 0], 'translation': [-1, 4.4, 0], 'scale': [0.62, 0.62, 0.62]},
    'firstperson_lefthand': {'rotation': [4, 242, 0], 'translation': [-1, 4.4, 0], 'scale': [0.62, 0.62, 0.62]},
}

FULL = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
# The glow twice: unlit on top, or the hand's slanting light would grey it; and plain beneath, because a shader pack does not draw the unlit layer.
ITEM_MODEL = {
    'parent': 'minecraft:item/generated', 'loader': 'neoforge:item_layers',
    'textures': {'layer0': 'ascension_worlds:item/raw_helium', 'layer1': 'ascension_worlds:item/raw_helium_glow', 'layer2': 'ascension_worlds:item/raw_helium_glow'},
    'render_types': {'neoforge:item_unlit': [2]},
    'neoforge_data': {'layers': {'1': FULL, '2': FULL}}}


# ---- writing ----------------------------------------------------------------------------------------------------------------------------

LOOKS = {'crystal': (crystal_item, crystal_ore, True), 'frost': (frost_item, frost_ore, False), 'vial': (vial_item, vial_ore, True)}


def files(look):
    """Every file of one look: path under assets/ -> picture or JSON."""
    item, ore, moves = LOOKS[look]
    n = FRAMES if moves else 1
    out = {}
    w, a = 'ascension_worlds/', 'ascension_atmosphere/'
    for rel, frames in ((w + 'textures/item/raw_helium', [item(k) for k in range(n)]), (w + 'textures/block/lunar_helium_ore', [ore(k) for k in range(n)])):
        for j, tail in enumerate(('', '_glow')):
            out[rel + tail + '.png'] = art.strip([f[j] for f in frames]) if moves else frames[0][j]
            if moves:
                out[rel + tail + '.png.mcmeta'] = {'animation': {'frametime': TICKS, 'interpolate': True}}
    out[w + 'models/item/raw_helium.json'] = ITEM_MODEL
    out[a + 'textures/item/oxygen_tank_helium_body.png'], out[a + 'textures/item/oxygen_tank_helium_body_glow.png'] = tank(look)
    out[a + 'models/item/oxygen_tank_helium.json'] = tank_model('oxygen_tank_helium_body')
    return out


def oxygen_tank():
    a = 'ascension_atmosphere/'
    body, light = tank('oxygen')
    return {a + 'textures/item/oxygen_tank_body.png': body, a + 'textures/item/oxygen_tank_body_glow.png': light,
            a + 'models/item/oxygen_tank.json': tank_model('oxygen_tank_body')}


def write(path, what):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if isinstance(what, dict):
        with open(path, 'w', newline='\n') as f:
            json.dump(what, f, indent=2)
            f.write('\n')
    else:
        what.save(path)


def module_path(rel):
    module = {'ascension_worlds': 'worlds', 'ascension_atmosphere': 'atmosphere'}[rel.split('/')[0]]
    return os.path.join(ROOT, 'modules', module, 'src', 'main', 'resources', 'assets', rel)


def main():
    for rel, what in {**files(CHOSEN), **oxygen_tank()}.items():
        write(module_path(rel), what)
    for look in LOOKS:
        if look != CHOSEN:
            pack = os.path.join(PACKS, 'helium-' + look)
            write(os.path.join(pack, 'pack.mcmeta'), {'pack': {'pack_format': 34, 'description': f'Ascension helium, look: {look}'}})
            for rel, what in files(look).items():
                write(os.path.join(pack, 'assets', rel), what)


if __name__ == '__main__':
    main()
