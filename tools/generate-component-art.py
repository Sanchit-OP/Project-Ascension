#!/usr/bin/env python3
"""The 23 build-path components and the 6 boss hearts as painted 64 x 64 items (docs/technical/materials-art.md).

    python tools/generate-component-art.py [--preview OUT.png]

They used to be recoloured stamps of a dozen shapes. Now each is a thing of its own, in the likeness of its League namesake (our own pixels, art guide
rule 1) or, for the hearts, made of what its boss is made of. Seeded; re-running changes no file. tools/generate-build-paths.py owns their recipes,
names and models, and leaves the pictures to this script.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

from painted_icon import Painting, along, curve, tones

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat', 'textures', 'item')

STEEL = tones('#1e222c', '#444b5a', '#737d8e', '#a4aebb', '#d3dbe3', '#fbfdff')
BLUE = tones('#141c34', '#2c3f6c', '#4f6ca6', '#84a4d6', '#bcd4f4', '#f2f8ff')
DARK = tones('#0c0a12', '#242130', '#423d54', '#686280', '#9a94b4', '#d4d0e6')
GOLD = tones('#3a2208', '#7a4c10', '#b87e1e', '#e8b440', '#ffe080', '#fff8d8')
WOOD = tones('#24130a', '#472a16', '#6e4526', '#956539', '#bd8a54', '#e0b684')
LEATHER = tones('#1e0f08', '#40220f', '#6a3c1e', '#8e5830', '#b27a48', '#d8a870')
CLOTH = tones('#33241a', '#64492f', '#947048', '#bd9768', '#dfc094', '#f8e6c4')
RED = tones('#2c060c', '#661020', '#a4203a', '#d84860', '#f68c98', '#ffdade')
FIRE = tones('#4a1004', '#a02c08', '#e0601a', '#fc9a34', '#ffd470', '#fffbe0')
PURPLE = tones('#190c34', '#3a2070', '#6340ac', '#926cdc', '#c4a6f8', '#f2e8ff')
MANTLE = tones('#0e1838', '#1f3470', '#3a5aa8', '#688cd8', '#a4c4f8', '#e8f2ff')
BONE = tones('#4a4034', '#86785e', '#bcae8c', '#e2d8b8', '#f8f2dc', '#ffffff')
GHOST = tones('#0a2a24', '#1c6450', '#3cae88', '#80ecc0', '#d0ffe8', '#ffffff')
SCULK = tones('#04141a', '#08303a', '#105460', '#1c8088', '#48c4bc', '#c0fff0')
ENDSTONE = tones('#5c5638', '#928a5c', '#c4bc84', '#e2dcaa', '#f6f2cc', '#fffde8')
CHAR = tones('#08080a', '#1c1c22', '#36363e', '#585862', '#8a8a96', '#c8c8d2')
NETHERITE = tones('#120e12', '#2a2428', '#453c42', '#655a60', '#8c8086', '#c0b6ba')


def blade(p, u0, u1, w, tip, colours, fuller=True, axis=None):
    """A straight two-edged blade: the upper half in the light, the lower in shade."""
    a = axis or (lambda *q: along(q))
    p.facet(a((u0, -w), (u1, -w), (tip, 0), (u0, 0)), colours, .80, .94)
    p.facet(a((u0, w), (u1, w), (tip, 0), (u0, 0)), colours, .36, .52)
    if fuller:
        p.line(a((u0 + 2, 0), (u1 - 3, 0)), max(w * .34, 1), colours, .58)
    p.line(a((u0 + 1, -w + .5), (u1, -w + .5), (tip, 0)), .8, colours, 1.0, inside=p.solid)


def grip(p, u0, u1, w, colours, turns=4, wrap=None):
    p.shape(along([(u0, -w), (u1, -w), (u1, w), (u0, w)]), colours, .5, 1.6, smooth=False)
    for i in range(turns):
        u = u0 + (i + .5) * (u1 - u0) / turns
        p.line(along([(u - .8, -w), (u + .8, w)]), .9, colours if wrap is None else wrap, .12 if wrap is None else .6)


def gem(p, x, y, r, colours, lit=False):
    p.disc(x, y, r, colours, .42, r * .8, lit)
    p.disc(x - r * .3, y - r * .35, r * .32, colours, 1.0, 1, lit)


# ---- weapons ----------------------------------------------------------------------------------------------------------------------------

def long_sword(p):
    blade(p, 21, 60, 4.6, 68, STEEL)
    grip(p, 5, 19, 2.3, LEATHER)
    p.shape(along([(17, -11), (20, -12), (22.5, -5), (22.5, 5), (20, 12), (17, 11), (18, 4), (18, -4)]), GOLD, .55, 1.8)
    p.disc(*along([(3, 0)])[0], 3.4, GOLD, .55)


def bf_sword(p):
    a = lambda *q: along(q, (7, 57))
    p.facet(a((22, -11), (54, -12), (69, -3), (69, 0), (22, 0)), STEEL, .74, .90)
    p.facet(a((22, 10), (58, 11), (69, 0), (22, 0)), STEEL, .30, .46)
    p.facet(a((24, -4), (56, -4), (62, 0), (56, 4), (24, 4)), BLUE, .34, .58)
    p.line(a((24, -4), (56, -4), (62, 0)), .8, BLUE, .9)
    p.line(a((23, -10.3), (54, -11.3), (68, -3)), 1.3, STEEL, 1.0, inside=p.solid)
    grip(p, 3, 19, 2.8, LEATHER, 5)
    p.shape(a((16, -16), (21, -17), (25, -9), (24, 0), (25, 9), (21, 17), (16, 16), (18, 6), (18, -6)), GOLD, .55, 2.4)
    gem(p, *a((21, 0))[0], 3.6, RED)
    p.disc(*a((1.5, 0))[0], 4, GOLD, .5)


def dagger(p):
    a = lambda *q: along(q, (13, 51))
    p.facet(a((18, -5), (32, -5.6), (44, -3), (54, 3), (18, 0)), STEEL, .82, .94)
    p.facet(a((18, 4.6), (34, 5), (54, 3), (44, 0), (18, 0)), STEEL, .34, .50)
    p.line(a((19, -4.4), (32, -5), (44, -2.4), (53, 3)), .9, STEEL, 1.0, inside=p.solid)
    p.shape(a((1, -2.6), (14, -2.6), (14, 2.6), (1, 2.6)), PURPLE, .42, 1.6, smooth=False)
    for u in (3, 6, 9, 12):
        p.line(a((u - 1, -2.6), (u + 1, 2.6)), .9, PURPLE, .85)
    p.shape(a((13.5, -8), (17, -9), (19, 0), (17, 8), (13.5, 7), (15, 0)), GOLD, .5, 1.6)
    p.disc(*a((-1.5, 0))[0], 3.4, GOLD, .5)


def serrated_dirk(p):
    a = lambda *q: along(q, (10, 54))
    teeth = [(20, 5)]
    for i in range(6):
        teeth += [(23 + i * 6, 9.5 - i * .9), (25 + i * 6, 5 - i * .35)]
    p.facet(a((20, -5.5), (48, -6), (65, 2), *teeth[::-1]), DARK, .52, .30)
    p.facet(a((20, -5.5), (48, -6), (65, 2), (46, -1), (20, -.5)), DARK, .80, .95)
    for i in range(6):
        p.line(a((21 + i * 6, 5 - i * .3), (23 + i * 6, 9 - i * .9), (25 + i * 6, 4.6 - i * .3)), .9, STEEL, .95, inside=p.solid)
    p.line(a((24, 1.4), (54, .8)), 1.3, RED, .62, inside=p.solid)
    grip(p, 2, 16, 2.5, DARK, 4, RED)
    p.shape(a((14, -9), (18, -7), (21, 0), (19, 8), (23, 13), (15, 10), (15, 0)), DARK, .62, 1.8)
    p.shape(a((3, -3), (3, 3), (-4, 1)), DARK, .7, 1.4)


def last_whisper(p):
    """An arrow made to go through plate."""
    a = lambda *q: along(q, (8, 56))
    p.shape(a((8, -1.7), (50, -1.7), (50, 1.7), (8, 1.7)), DARK, .56, 1, smooth=False)
    for k, s in ((0, -1), (1, 1)):
        p.facet(a((2, 2 * s), (20, 2 * s), (13, 9.5 * s), (-4, 9.5 * s)), BLUE, .80 - .36 * k, .52 - .30 * k)
        for u in (1, 6, 11):
            p.line(a((u + 4, 2 * s), (u - 2, 9.5 * s)), .8, BLUE, .22)
    p.facet(a((44, -8), (50, -5), (70, 0), (46, 0)), STEEL, .84, 1.0)
    p.facet(a((44, 8), (50, 5), (70, 0), (46, 0)), STEEL, .30, .55)
    p.line(a((48, 0), (68, 0)), .9, BLUE, .8)
    for u in (24, 40):
        p.shape(a((u, -2.8), (u + 3, -2.8), (u + 3, 2.8), (u, 2.8)), GOLD, .55, 1, smooth=False)


def recurve_bow(p):
    limb = [(48, 4), (51, 10), (43, 16), (35, 25), (31, 32), (25, 35), (16, 43), (10, 51), (4, 48)]
    p.line([(48, 5), (47, 29), (29, 47), (5, 48)], .9, BONE, .8)
    p.line(limb, 5.4, WOOD, .52, smooth=True)
    p.line([(46, 13.5), (34, 24.5), (30, 31), (24, 34.5), (13.5, 45)], 1.3, WOOD, .95, smooth=True, inside=p.solid)
    p.line([(35.5, 26.5), (27, 35)], 7.2, LEATHER, .4)
    for x, y in ((47.5, 12), (12, 47.5)):
        p.disc(x, y, 3.3, STEEL, .6)
    p.line([(42, 42), (18, 18)], 1.8, WOOD, .75)
    p.facet([(10, 10), (22, 15), (15, 22)], STEEL, .96, .5)
    p.facet([(38, 44), (44, 38), (50, 44), (44, 50)], RED, .75, .35)
    p.line([(40, 40), (47, 47)], 1.2, RED, .1)


def noonquiver(p):
    for x0, y0, c in ((25, 5, BLUE), (34, 3, BONE), (43, 6, BLUE)):
        p.line([(x0 + 2, y0 + 8), (x0 + (31 - x0) * .4, 30)], 1.8, WOOD, .7)
        p.facet([(x0 + 1, y0), (x0 - 4, y0 + 3), (x0 - 3, y0 + 15), (x0 + 2, y0 + 12)], c, .90, .55)
        p.facet([(x0 + 1, y0), (x0 + 7, y0 + 3), (x0 + 6, y0 + 15), (x0 + 2, y0 + 12)], c, .55, .25)
    p.shape([(17, 22), (47, 22), (45, 42), (38, 58), (25, 58), (19, 42)], LEATHER, .48, 6)
    p.shape([(15, 20), (49, 20), (49, 27), (15, 27)], GOLD, .55, 2, smooth=False)
    p.shape([(20, 41), (45, 41), (43.5, 46), (21.5, 46)], GOLD, .5, 1.6, smooth=False)
    p.shape([(25, 55), (39, 55), (36, 61), (28, 61)], GOLD, .55, 1.6)
    sun = 32, 34
    for i in range(8):
        t = i * math.pi / 4 + .39
        p.line([sun, (sun[0] + 6.6 * math.cos(t), sun[1] + 6.6 * math.sin(t))], 1.5, GOLD, .85)
    gem(p, *sun, 3.6, FIRE)


def pickaxe(p):
    a = lambda *q: along(q, (8, 56))
    p.shape(a((0, -2.4), (58, -2), (58, 2), (0, 2.4)), WOOD, .55, 1.6, smooth=False)
    for u in (4, 8, 12):
        p.line(a((u, -2.4), (u + 1.6, 2.4)), 1.1, LEATHER, .3)
    p.shape([(8, 12), (22, 5), (40, 7), (53, 14), (58, 27), (56, 44), (52, 56), (49, 42), (47, 29), (41, 21), (30, 16), (18, 14)], STEEL, .56, 3)
    p.line([(12, 11), (24, 7), (40, 9.4), (51, 16)], 1.5, STEEL, 1.0, smooth=True, inside=p.solid)
    p.shape([(39, 9), (55, 25), (47, 31), (33, 17)], BLUE, .45, 2.4, smooth=False)
    for x, y in ((42, 15), (48.5, 21.5)):
        p.disc(x, y, 1.6, GOLD, .7)


def caulfields_warhammer(p):
    a = lambda *q: along(q, (7, 57))
    p.shape(a((0, -2.6), (50, -2.4), (50, 2.4), (0, 2.6)), WOOD, .5, 1.6, smooth=False)
    for u in (5, 10, 15):
        p.line(a((u, -2.6), (u + 2, 2.6)), 1.3, GOLD, .6)
    p.shape(a((38, -20), (56, -20), (58, -8), (58, 8), (56, 20), (38, 20), (41, 8), (41, -8)), BLUE, .48, 3.6, smooth=False)
    for s in (-1, 1):
        p.shape(a((36, 15 * s), (58, 15 * s), (60, 21 * s), (34, 21 * s)), STEEL, .62, 2, smooth=False)
    p.shape(a((38, -5), (60, -5), (60, 5), (38, 5)), GOLD, .5, 2, smooth=False)
    gem(p, *a((50, 0))[0], 3.4, MANTLE)
    p.disc(*a((-1, 0))[0], 3.6, STEEL, .5)


def executioners_calling(p):
    a = lambda *q: along(q, (8, 56))
    p.shape(a((0, -2.4), (62, -2.2), (62, 2.2), (0, 2.4)), DARK, .5, 1.5, smooth=False)
    for u in (3, 7, 11, 15):
        p.line(a((u, -2.4), (u + 1.6, 2.4)), 1.2, RED, .5)
    edge = a((30, -22), (40, -26), (52, -24), (62, -16), (66, -6), (60, -4), (50, -2.6), (40, -4), (37, -11))
    m = p.shape(edge, DARK, .56, 4)
    p.line(a((29, -22), (40, -25.6), (52, -23.6), (62, -15.6), (66, -6)), 3.0, STEEL, .88, smooth=True, inside=m)
    p.line(a((45, -20), (47, -11), (52, -5)), 1.6, RED, .55, smooth=True, inside=m)
    p.line(a((54, -18), (54, -10)), 1.4, RED, .5, inside=m)
    p.shape(a((44, 3), (52, 12), (55, 3)), DARK, .5, 1.6, smooth=False)
    p.shape(a((40, -4), (59, -4), (59, 4), (40, 4)), STEEL, .4, 1.8, smooth=False)


def hearthbound_axe(p):
    a = lambda *q: along(q, (8, 56))
    p.shape(a((0, -2.6), (60, -2.4), (60, 2.4), (0, 2.6)), WOOD, .55, 1.6, smooth=False)
    for u in (4, 8, 12):
        p.line(a((u, -2.6), (u + 1.6, 2.6)), 1.2, LEATHER, .2)
    m = p.shape(a((36, -20), (46, -25), (58, -22), (64, -13), (60, -5), (56, 3), (42, 3), (41, -7)), STEEL, .40, 4)
    p.line(a((36, -20), (46, -24.6), (58, -21.6), (63.6, -13)), 6.5, FIRE, .55, lit=True, smooth=True, inside=m)
    p.line(a((36, -20.6), (46, -25), (58, -22), (64, -13)), 2.6, FIRE, .95, lit=True, smooth=True, inside=m)
    p.shape(a((40, -4), (58, -4), (58, 4), (40, 4)), GOLD, .5, 1.8, smooth=False)
    gem(p, *a((49, 0))[0], 2.8, FIRE, True)


def phage(p):
    a = lambda *q: along(q, (8, 56))
    p.shape(a((0, -2.4), (40, -2.2), (40, 2.2), (0, 2.4)), DARK, .5, 1.5, smooth=False)
    for u in (3, 7, 11):
        p.line(a((u, -2.4), (u + 1.6, 2.4)), 1.2, RED, .6)
    for w, v in ((17, .40), (-17, .72)):                    # a flanged mace: outer blades, then the one that faces us
        p.facet(a((36, w * .2), (42, w), (56, w), (63, w * .35)), STEEL, v + .16, v - .14)
        p.line(a((42, w), (56, w)), 1.4, STEEL, v + .28, inside=p.solid)
    p.shape(a((35, -7), (41, -10), (59, -10), (65, -5), (65, 5), (59, 10), (41, 10), (35, 7)), DARK, .50, 5, smooth=False)
    for w, v in ((-5.6, .84), (5.6, .46)):
        p.facet(a((38, w - 1.8), (44, w - 2.6), (57, w - 2.6), (62, w - 1.4), (62, w + 1.4), (57, w + 2.6), (44, w + 2.6), (38, w + 1.8)), STEEL, v + .08, v - .10)
    p.shape(a((40, 0), (45, -2.6), (56, -2.6), (61, 0), (56, 2.6), (45, 2.6)), RED, .70, 1.8, lit=True)
    p.shape(a((63, -4.5), (71, 0), (63, 4.5)), STEEL, .74, 1.8, smooth=False)
    p.shape(a((31, -4.5), (36, -8), (36, 8), (31, 4.5)), GOLD, .5, 1.8, smooth=False)


def vampiric_scepter(p):
    a = lambda *q: along(q, (9, 55))
    p.shape(a((0, -2.2), (42, -2), (42, 2), (0, 2.2)), DARK, .54, 1.4, smooth=False)
    for u in (12, 24):
        p.shape(a((u, -3.4), (u + 3, -3.4), (u + 3, 3.4), (u, 3.4)), GOLD, .55, 1.2, smooth=False)
    for s in (-1, 1):
        p.shape(a((36, 2 * s), (43, 14 * s), (56, 17 * s), (66, 9 * s), (57, 11 * s), (50, 8 * s), (45, 2 * s)), DARK, .60, 2.2)
        p.line(a((44, 13 * s), (55, 15.4 * s), (63, 10.4 * s)), 1.0, DARK, .95, smooth=True, inside=p.solid)
    c = a((52, 0))[0]
    p.disc(*c, 8.6, RED, .45, 5, lit=True)
    p.disc(c[0] - 2.6, c[1] - 3, 2.4, RED, 1.0, 1, lit=True)
    p.shape(a((-6, 0), (0, -4), (3, 0), (0, 4)), DARK, .6, 1.6)


# ---- worn things ------------------------------------------------------------------------------------------------------------------------

VEST = [(14, 9), (24, 6), (27, 12), (32, 14), (37, 12), (40, 6), (50, 9), (58, 18), (51, 26), (50, 38), (52, 56), (32, 60), (12, 56), (14, 38), (13, 26), (6, 18)]


def cloth_armor(p):
    m = p.shape(VEST, CLOTH, .52, 6, smooth=False)
    for pts in ([(20, 24), (18, 40), (21, 56)], [(44, 24), (46, 40), (43, 56)], [(26, 44), (25, 57)], [(38, 44), (39, 57)]):
        p.line(pts, 1.5, CLOTH, .22, smooth=True, inside=m)
    p.facet([(27, 12), (37, 12), (32, 32)], CLOTH, .06, .20)
    for y in (17, 22, 27):
        d = (32 - y) * .30
        p.line([(32 - d - 2, y), (32 + d + 2, y + 3)], 1.1, BONE, .8)
        p.line([(32 + d + 2, y), (32 - d - 2, y + 3)], 1.1, BONE, .55)
    p.shape([(12, 38), (52, 38), (51.5, 44), (12.5, 44)], LEATHER, .5, 2, smooth=False)
    p.shape([(28, 36.5), (36, 36.5), (36, 45.5), (28, 45.5)], STEEL, .6, 1.4, smooth=False)
    p.shape([(30.4, 39), (33.6, 39), (33.6, 43), (30.4, 43)], LEATHER, .2, 1, smooth=False)
    p.line([(12.6, 53.5), (32, 57.4), (51.4, 53.5)], 1.2, BONE, .5, inside=m)


def chain_vest(p):
    m = p.shape(VEST, STEEL, .40, 7, smooth=False)
    for j in range(16):
        for i in range(17):
            x, y = 4 + i * 3.6 + (j % 2) * 1.8, 10 + j * 3.2
            ring = m & (np.abs(np.hypot(p.X - x, (p.Y - y) * 1.1) - 1.6) < .55)
            p.tint(ring & (p.Y < y + .3), STEEL[4], .75)
            p.tint(ring & (p.Y >= y + .3), STEEL[0], .75)
    for s in (0, 1):
        f = lambda pts: [(64 - x, y) if s else (x, y) for x, y in pts]
        p.shape(f([(5, 18), (13, 8), (25, 5), (26, 13), (18, 18), (13, 27)]), LEATHER, .52, 3)
        p.disc(*f([(17, 13)])[0], 1.6, GOLD, .7)
    p.shape([(12.5, 40), (51.5, 40), (51.5, 46), (12.5, 46)], LEATHER, .5, 2, smooth=False)
    p.shape([(27, 38.5), (37, 38.5), (37, 47.5), (27, 47.5)], GOLD, .55, 1.6, smooth=False)


def cloak(p, main, lining, hem):
    p.shape([(20, 12), (44, 12), (50, 30), (57, 54), (46, 60), (32, 57), (18, 60), (7, 54), (14, 30)], main, .46, 6)
    p.shape([(28, 16), (36, 16), (41, 40), (43, 58), (32, 56), (21, 58), (23, 40)], lining, .22, 5)
    for pts in ([(20, 24), (15, 42), (14, 56)], [(44, 24), (49, 42), (50, 56)]):
        p.line(pts, 1.8, main, .16, smooth=True, inside=p.solid)
    m = p.solid.copy()
    p.line([(8, 52), (18, 57), (22, 56)], 2.4, hem, .65, smooth=True, inside=m)
    p.line([(56, 52), (46, 57), (42, 56)], 2.4, hem, .5, smooth=True, inside=m)


def null_magic_mantle(p):
    cloak(p, MANTLE, DARK, STEEL)
    p.shape([(12, 22), (18, 10), (32, 6), (46, 10), (52, 22), (42, 27), (32, 22), (22, 27)], MANTLE, .60, 4)
    p.shape([(20, 9), (32, 4), (44, 9), (40, 15), (32, 12), (24, 15)], STEEL, .55, 2.4)
    gem(p, 32, 21, 4.6, BLUE)


def negatron_cloak(p):
    cloak(p, PURPLE, DARK, GOLD)
    for s in (-1, 1):
        for k in (2, 1, 0):                                 # three plates down each shoulder
            p.shape([(32 + (7 + k * 2) * s, 9 + k * 5), (32 + (17 + k * 2.4) * s, 9 + k * 5.4), (32 + (24 + k * 2.2) * s, 19 + k * 5.4), (32 + (21 + k * 2) * s, 23 + k * 5.2),
                     (32 + (12 + k * 2) * s, 17 + k * 5)], GOLD if k != 1 else PURPLE, .56 - .06 * k, 2.2)
        for x, y in ((18, 41), (20, 49)):
            p.line([(32 + (x - 2) * s, y + 2), (32 + x * s, y - 2), (32 + (x + 2) * s, y + 2)], 1.4, PURPLE, .95, lit=True, inside=p.solid)
    p.shape([(23, 12), (32, 6), (41, 12), (32, 28)], GOLD, .5, 2.6)
    gem(p, 32, 15, 5, PURPLE, True)


def spectres_cowl(p):
    p.shape([(32, 3), (47, 10), (54, 26), (54, 40), (62, 52), (52, 61), (32, 58), (12, 61), (2, 52), (10, 40), (10, 26), (17, 10)], DARK, .46, 6)
    p.shape([(32, 12), (42, 18), (46, 32), (42, 46), (32, 52), (22, 46), (18, 32), (22, 18)], DARK, .02, 4)
    p.line([(20, 47), (16, 32), (21, 17), (32, 10), (43, 17), (48, 32), (44, 47)], 2.4, GHOST, .40, smooth=True)
    dark = p.mask([(32, 12), (42, 18), (46, 32), (42, 46), (32, 52), (22, 46), (18, 32), (22, 18)], True)
    p.tint(dark, GHOST[1], .55 * p.blob(32, 42, 13, 11))
    for s in (-1, 1):
        p.shape([(32 + 3 * s, 32), (32 + 10 * s, 26.5), (32 + 10.5 * s, 30.5), (32 + 6 * s, 34)], GHOST, .9, 1.4, lit=True, light=.2)
    for pts in ([(12, 44), (8, 54)], [(52, 44), (56, 54)], [(24, 55), (22, 60)], [(40, 55), (42, 60)]):
        p.line(pts, 1.6, DARK, .12, inside=p.solid)
    p.shape([(26, 52), (32, 49), (38, 52), (32, 59)], GHOST, .5, 2, lit=True)


def giants_belt(p):
    p.shape([(3, 24), (14, 20), (32, 18), (50, 20), (61, 24), (61, 43), (50, 47), (32, 48), (14, 47), (3, 43)], LEATHER, .52, 5)
    for y in (24.2, 42.6):
        p.line([(4, y + 1.8 * (1 if y < 30 else -1)), (32, y - 1.6 if y < 30 else y + 2), (60, y + 1.8 * (1 if y < 30 else -1))], 1.4, CLOTH, .6, smooth=True)
    for x in (9, 55):
        p.shape([(x - 4, 28), (x, 24), (x + 4, 28), (x + 4, 39), (x, 43), (x - 4, 39)], GOLD, .45, 1.8, smooth=False)
        p.disc(x, 33.5, 2.2, RED, .55)
    p.shape([(20, 17), (32, 11), (44, 17), (50, 33), (44, 49), (32, 55), (20, 49), (14, 33)], GOLD, .52, 4, smooth=False)
    p.shape([(24, 22), (32, 18), (40, 22), (44, 33), (40, 44), (32, 48), (24, 44), (20, 33)], RED, .22, 2.4, smooth=False)
    c = (32, 33)
    ring = [(27, 24), (37, 24), (41, 33), (37, 42), (27, 42), (23, 33)]
    for i, v in enumerate((.95, .70, .40, .22, .34, .72)):
        p.facet([c, ring[i], ring[(i + 1) % 6]], RED, v, v - .14)


def seekers_armguard(p):
    m = p.shape([(16, 6), (46, 4), (52, 16), (49, 38), (45, 58), (24, 60), (18, 40), (12, 18)], LEATHER, .48, 6)
    for y in (45, 51):
        p.line([(19, y), (33, y + 2), (47, y - 1)], 2.4, LEATHER, .20, inside=m)
        p.disc(33, y + 1.6, 2, GOLD, .6)
    p.shape([(11, 6), (30, 1), (53, 4), (55, 13), (32, 11), (12, 16)], GOLD, .55, 2.4)
    p.shape([(18, 17), (32, 14), (46, 16), (45, 30), (33, 43), (21, 31)], GOLD, .52, 3)
    p.shape([(23, 20), (32, 18), (41, 19.6), (40, 28), (33, 36), (25, 29)], DARK, .3, 2)
    gem(p, 32.4, 25.5, 6.2, BLUE)
    p.shape([(20, 56), (47, 54), (45, 61), (23, 62)], GOLD, .5, 1.8, smooth=False)


def basic_boots(p):
    for dx, dy, v in ((14, -5, .34), (0, 0, .52)):
        s = lambda pts: [(x * .86 + dx, y * .92 + 5 + dy) for x, y in pts]
        boot = p.shape(s([(9, 7), (29, 7), (29, 22), (30, 32), (36, 38), (47, 42), (53, 48), (53, 54), (8, 54), (7, 44), (10, 32), (10, 20)]), LEATHER, v, 5)
        p.shape(s([(6, 53), (54, 53), (54, 58.5), (28, 58.5), (26, 56.5), (21, 56.5), (20, 60), (6, 60)]), DARK, v - .1, 1.6, smooth=False)
        p.shape(s([(6, 5), (32, 5), (33, 13), (20, 15), (5, 13)]), CLOTH, v + .06, 2.2)
        for y in (21, 27, 33):
            p.line(s([(20 + (y - 21) * .3, y), (29 + (y - 21) * .4, y - 2)]), 1.4, CLOTH, v + .30, inside=boot)
        p.line(s([(8, 44), (18, 46), (30, 42)]), 1.2, LEATHER, .10, smooth=True, inside=boot)


# ---- stones -----------------------------------------------------------------------------------------------------------------------------

def cut_stone(p, ring, table, colours, values, lit=False):
    n = len(ring)
    for i in range(n):
        p.facet([ring[i], ring[(i + 1) % n], table[(i + 1) % n], table[i]], colours, values[i] + .05, values[i] - .08, lit)
    p.facet(table, colours, .74, .42, lit)


def ruby_crystal(p):
    ring = [(32, 2), (48, 15), (51, 34), (32, 62), (13, 34), (16, 15)]
    table = [(32, 14), (40, 21), (41, 33), (32, 47), (23, 33), (24, 21)]
    cut_stone(p, ring, table, RED, (.66, .42, .16, .28, .68, .96))
    p.line([(24, 21), (32, 14), (40, 21)], 1.1, RED, 1.0)
    p.facet([(26, 24), (31, 20), (30, 30), (26, 33)], RED, 1.0, .82)


def kindlegem(p):
    ring = [(22, 5), (42, 5), (57, 20), (57, 42), (42, 58), (22, 58), (7, 42), (7, 20)]
    table = [(26, 15), (38, 15), (48, 24), (48, 38), (38, 48), (26, 48), (16, 38), (16, 24)]
    cut_stone(p, ring, table, FIRE, (.62, .46, .26, .10, .08, .22, .48, .70))
    m = p.mask(table)
    p.lay(m, FIRE, .20)
    p.shape([(32, 17), (37, 26), (43, 32), (42, 41), (36, 47), (27, 47), (21, 41), (22, 33), (27, 30), (28, 23)], FIRE, .58, 4, lit=True, inside=m)
    p.shape([(33, 27), (36, 34), (38, 39), (34, 46), (29, 46), (26, 41), (29, 36)], FIRE, .95, 3, lit=True, inside=m)
    p.line([(8.5, 20), (22.5, 6), (40, 6)], 1.4, FIRE, .95)


# ---- hearts -----------------------------------------------------------------------------------------------------------------------------

HEART = [(30, 16), (38, 11), (49, 13), (56, 23), (55, 36), (47, 48), (35, 60), (27, 56), (15, 46), (8, 34), (9, 22), (17, 14)]
VESSELS = ([(24, 20), (22, 10), (15, 4)], [(32, 20), (33, 8), (41, 2)], [(42, 18), (48, 9), (55, 8)])


def flesh(p, colours, value=.46, vessels=True, bulge=8):
    if vessels:
        for i, v in enumerate(VESSELS):
            p.line(v, (6.5, 7.5, 5)[i], colours, value + .04, smooth=True)
            p.disc(*v[-1], (2.2, 2.6, 1.7)[i], colours, .05)
    return p.shape(HEART, colours, value, bulge)


def veins(p, m, colours, lines, width=2.0, value=.75, lit=True):
    for pts in lines:
        p.line(pts, width + 1.3, colours, value - .45, lit=lit, smooth=True, inside=m)
    for pts in lines:
        p.line(pts, width, colours, value, lit=lit, smooth=True, inside=m)


def warden_heart(p):
    m = flesh(p, SCULK, .30)
    for x, y, r in ((19, 25, 2.2), (45, 40, 2), (25, 47, 1.8), (47, 24, 1.6), (15, 36, 1.4)):
        p.disc(x, y, r, SCULK, .86, 1, lit=True)
    veins(p, m, SCULK, ([(31, 18), (27, 28), (31, 38), (28, 52)], [(27, 28), (18, 31), (13, 40)], [(31, 38), (41, 34), (51, 36)], [(31, 18), (40, 24), (44, 18)]), 1.8, .92)
    p.shape([(30, 25), (36, 30), (33, 41), (27, 37)], SCULK, .98, 3, lit=True, light=.2)


def wither_heart(p):
    m = flesh(p, CHAR, .42)
    for pts in ([(12, 24), (24, 28), (30, 24)], [(11, 33), (24, 37), (31, 33)], [(16, 43), (26, 46), (33, 42)], [(36, 24), (45, 27), (55, 24)], [(37, 34), (46, 36), (54, 33)], [(37, 44), (43, 45), (48, 43)]):
        p.line(pts, 3.4, CHAR, .72, smooth=True, inside=m)
    p.line([(33.5, 16), (34, 30), (33, 44), (32, 58)], 3.6, CHAR, .80, smooth=True, inside=m)
    for x, y in ((23, 32.5), (45, 31.5), (25, 42), (43, 40)):
        p.disc(x, y, 1.9, BONE, .95, 1, lit=True)


def ender_guardian_heart(p):
    m = flesh(p, PURPLE, .34)
    veins(p, m, PURPLE, ([(14, 24), (18, 34), (28, 44), (30, 56)], [(52, 24), (50, 36), (40, 48)]), 1.6, .82)
    p.shape([(16, 32), (24, 23), (33, 20), (42, 23), (50, 31), (42, 40), (33, 43), (24, 40)], DARK, .20, 3)
    p.disc(33, 31.5, 8.8, PURPLE, .72, 5, lit=True)
    p.shape([(33, 24), (35.4, 31.5), (33, 39), (30.6, 31.5)], DARK, .02, 1.4)
    p.disc(29.4, 27.6, 1.7, PURPLE, 1.0, 1, lit=True)


def stone_heart(p, colours, seam, plates, values):
    m = p.shape(HEART, seam, .60, 6, lit=True)
    for q, v in zip(plates, values):
        c = np.mean(np.array(q, float), 0)
        inner = [tuple(c + (np.array(pt) - c) * .86) for pt in q]
        p.shape(inner, colours, v, 2.6, smooth=False, inside=m)
    return m


PLATES = ([(8, 20), (18, 12), (29, 16), (27, 28), (14, 31)], [(29, 16), (39, 10), (47, 18), (40, 29), (27, 28)], [(47, 18), (50, 11), (58, 24), (55, 38), (40, 29)],
          [(6, 30), (14, 31), (27, 28), (26, 42), (16, 48)], [(27, 28), (40, 29), (43, 42), (34, 50), (26, 42)], [(40, 29), (55, 38), (46, 51), (43, 42)],
          [(16, 48), (26, 42), (34, 50), (33, 62), (24, 57)], [(34, 50), (43, 42), (46, 51), (34, 62)])


def ender_golem_heart(p):
    stone_heart(p, ENDSTONE, PURPLE, PLATES, (.66, .60, .40, .56, .46, .30, .38, .24))
    gem(p, 33, 35.5, 4.6, PURPLE, True)


def netherite_monstrosity_heart(p):
    for i, v in enumerate(VESSELS[:2]):
        p.line(v, (7, 8)[i], NETHERITE, .5, smooth=False)
        p.disc(*v[-1], (2.4, 2.8)[i], FIRE, .8, 1, lit=True)
    m = stone_heart(p, NETHERITE, FIRE, PLATES, (.62, .54, .36, .50, .42, .26, .34, .22))
    for x, y in ((18, 21), (36, 19), (51, 26), (19, 38), (47, 42)):
        p.disc(x, y, 1.7, GOLD, .7, inside=m)


def ignis_heart(p):
    p.shape([(8, 38), (4, 24), (12, 27), (12, 10), (21, 17), (28, 1), (36, 15), (47, 4), (48, 18), (59, 13), (55, 28), (61, 36), (53, 47), (35, 62), (16, 52)], FIRE, .36, 5, lit=True)
    p.shape([(14, 38), (12, 28), (19, 26), (22, 18), (28, 22), (32, 12), (38, 22), (46, 17), (48, 28), (52, 34), (46, 45), (34, 56), (21, 48)], FIRE, .62, 5, lit=True)
    p.shape([(23, 36), (24, 29), (31, 26), (39, 28), (43, 35), (38, 44), (32, 49), (26, 44)], FIRE, .96, 5, lit=True)
    m = p.solid.copy() & (p.Y > 30)
    for k in range(5):                                      # an iron basket: the fire stands over its rim
        x = 10 + k * 11.5
        p.line([(x, 35), (32 + (x - 32) * .86, 46), (34, 61)], 3.0, NETHERITE, .56 - .06 * k, smooth=True, inside=m)
    p.line([(6, 32), (18, 37.5), (33, 39.5), (48, 37), (60, 31)], 5.0, NETHERITE, .56, smooth=True, inside=m)
    for x, y in ((14, 36), (26, 39), (40, 39), (53, 35)):
        p.disc(x, y, 1.5, GOLD, .7)


ALL = [basic_boots, bf_sword, caulfields_warhammer, chain_vest, cloth_armor, dagger, executioners_calling, giants_belt, hearthbound_axe, kindlegem, last_whisper, long_sword,
       negatron_cloak, noonquiver, null_magic_mantle, phage, pickaxe, recurve_bow, ruby_crystal, seekers_armguard, serrated_dirk, spectres_cowl, vampiric_scepter,
       ender_golem_heart, ender_guardian_heart, ignis_heart, netherite_monstrosity_heart, warden_heart, wither_heart]


def paint(thing):
    p = Painting()
    thing(p)
    return p.finish(64)


def main():
    for thing in ALL:
        face, _ = paint(thing)
        face.save(os.path.join(OUT, thing.__name__ + '.png'))


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == '--preview':
        S, cols = 192, 8
        im = Image.new('RGB', (cols * S, -(-len(ALL) // cols) * S), (108, 108, 112))
        for i, thing in enumerate(ALL):
            face, _ = paint(thing)
            big = face.resize((160, 160), Image.NEAREST)
            im.paste(big, (i % cols * S + 4, i // cols * S + 4), big)
            small = face.resize((32, 32), Image.BOX)
            im.paste(small, (i % cols * S + 158, i // cols * S + 156), small)
        im.save(sys.argv[2])
    else:
        main()
