#!/usr/bin/env python3
"""The worn and off-hand legendaries as 64x64 icons, painted by formula: python tools/generate-sharp-icons.py [--preview DIR]

Each icon is a stack of shapes drawn four times too large, lit from the top left as if each were rounded, then brought down with hard edges and a dark
outline. The 16x16 item it replaces stays as <name>_classic for comparison in a dev client. Coordinates run from 0 to 64, y downward.
"""
import pathlib
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import smooth_weapon as sw

BIG = 256
LEATHER = [sw.rgb(c) for c in ("#1e0f08", "#40220f", "#6a3c1e", "#8e5830", "#b27a48", "#d8a870")]
STEEL = [sw.rgb(c) for c in ("#23262e", "#474c58", "#727a88", "#a0a8b4", "#cdd4dc", "#f8fafc")]
CREAM = [sw.rgb(c) for c in ("#6e5c48", "#a08c70", "#c8b698", "#e4d8c0", "#f6f0e2", "#ffffff")]
FUR = [sw.rgb(c) for c in ("#8c98b0", "#b8c4d8", "#dce4f0", "#f4f8ff", "#ffffff")]
GOLD = [sw.rgb(c) for c in ("#3a2208", "#7a4c10", "#b87e1e", "#e8b440", "#ffe080", "#fff8d8")]
SAPPHIRE = [sw.rgb(c) for c in ("#0a1450", "#1a34a8", "#3a6cf0", "#80b0ff", "#e8f4ff")]
OLIVE = [sw.rgb(c) for c in ("#1c2410", "#364420", "#566a32", "#7c9048", "#a8b870")]
BOLT = [sw.rgb(c) for c in ("#c87808", "#f8b818", "#ffe850", "#fffbd0")]


class Icon:
    def __init__(self):
        self.colour, self.solid, self.glow = np.zeros((BIG, BIG, 3)), np.zeros((BIG, BIG), bool), np.zeros((BIG, BIG), bool)
        self.rng = np.random.default_rng(7)

    def put(self, mask, colours, value, bulge, lit):
        """bulge: how far in from its edge a shape goes on rising, in icon pixels."""
        high = np.asarray(Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(bulge * 4)), float) / 255
        dy, dx = np.gradient(high * bulge * 4)
        shade = value + .62 * (dx * .55 + dy * .83) + .10 * (high - .6) + (self.rng.random(mask.shape) - .5) * .03
        self.colour[mask] = sw.ramp(colours, shade)[mask]
        self.solid |= mask
        self.glow[mask] = lit

    def _mask(self, draw):
        image = Image.new("L", (BIG, BIG))
        draw(ImageDraw.Draw(image))
        return np.asarray(image) > 127

    def shape(self, points, colours, value=.5, bulge=3.0, smooth=True, lit=False, inside=None):
        p = np.array(points, float)
        if smooth:
            n, out = len(p), []
            for i in range(n):
                a, b, c, d = p[i - 1], p[i], p[(i + 1) % n], p[(i + 2) % n]
                for u in np.linspace(0, 1, 8, endpoint=False):
                    out.append(.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3))
            p = np.array(out)
        mask = self._mask(lambda d: d.polygon([tuple(q * 4) for q in p], fill=255))
        if inside is not None:
            mask &= inside
        self.put(mask, colours, value, bulge, lit)
        return mask

    def disc(self, x, y, r, colours, value=.5, bulge=None, lit=False):
        self.put(self._mask(lambda d: d.ellipse([(x - r) * 4, (y - r) * 4, (x + r) * 4, (y + r) * 4], fill=255)), colours, value, bulge or r * .5, lit)

    def line(self, points, width, colours, value=.5, lit=False, inside=None):
        mask = self._mask(lambda d: d.line([(x * 4, y * 4) for x, y in points], fill=255, width=int(width * 4), joint="curve"))
        self.put(mask if inside is None else mask & inside, colours, value, max(width * .4, .5), lit)

    def finish(self, mirror=False):
        cells = lambda a: a.reshape(64, 4, 64, 4, -1).sum((1, 3))
        count = cells(self.solid.astype(float))[..., 0]
        colour = cells(self.colour * self.solid[..., None]) / np.maximum(count, 1)[..., None]
        face = np.dstack([colour, np.where(count >= 8, 255, 0)])
        solid = face[..., 3] > 0
        near = np.zeros_like(solid)
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            near |= np.roll(np.pad(solid, 1), (dy, dx), (0, 1))[1:-1, 1:-1]
        face[near & ~solid] = (16, 10, 14, 255)
        light = np.where((cells(self.glow.astype(float))[..., 0] >= 8)[..., None] & solid[..., None], face, 0)
        face, light = (np.clip(a, 0, 255).astype(np.uint8) for a in (face, light))
        return (face[:, ::-1], light[:, ::-1]) if mirror else (face, light)


BOOT = [(16, 7), (37, 7), (37, 20), (38, 29), (43, 35), (52, 39), (59, 45), (59, 51), (15, 51), (14, 42), (17, 30), (17, 18)]


def sole(i, colours, value=.4):
    i.shape([(13, 50), (60, 50), (60, 56), (34, 56), (32, 54), (27, 54), (26, 58), (13, 58)], colours, value, 1.6, smooth=False)


def mercury_treads():
    i = Icon()
    boot = i.shape(BOOT, LEATHER, .50, 5)
    i.shape([(42, 33), (53, 38), (61, 45), (61, 52), (44, 52), (46, 43)], STEEL, .58, 3)
    sole(i, STEEL, .42)
    i.line([(15, 41), (24, 43), (33, 41), (40, 34)], 1.0, LEATHER, .14, inside=boot)
    for x, y in ((47, 47), (52, 47), (57, 47)):
        i.disc(x, y, 1.1, STEEL, .85)
    i.shape([(13, 5), (39, 5), (40, 12), (26, 14), (14, 12)], LEATHER, .68, 2.2)
    for x in range(17, 38, 4):
        i.line([(x, 10.6), (x + 1.6, 10.8)], .8, CREAM, .5)
    i.line([(16, 37), (38, 29)], 3.0, LEATHER, .30, inside=boot)
    i.disc(27, 26, 9.2, GOLD, .52, 2.4)
    i.disc(27, 26, 6.6, GOLD, .16, 1.0)
    i.disc(27, 26, 5.8, SAPPHIRE, .46, 2.6, lit=True)
    i.shape([(24, 23), (28, 22), (26, 25), (23.5, 26.5)], SAPPHIRE, .95, .8, lit=True)
    return i.finish()


def ninja_tabi():
    i = Icon()
    i.shape(BOOT, OLIVE, .48, 5)
    sole(i, STEEL, .30)
    for y, a, b in ((8, 14, 39), (17, 14.5, 39), (26, 14, 40)):          # plates that overlap down the shin
        i.shape([(a, y), (b, y), (b + 1.5, y + 8), ((a + b) / 2 + 1, y + 11.5), (a - .5, y + 8)], STEEL, .56, 2.2, smooth=False)
        i.line([(a, y + 8), ((a + b) / 2 + 1, y + 11.2), (b + 1, y + 8)], .9, STEEL, .95)
        for x in (a + 3.5, b - 3.5):
            i.disc(x, y + 4, 1.3, STEEL, .95)
    for x, y, w in ((40, 34, 12), (47, 38, 12), (53, 42, 9)):             # and over the foot
        i.shape([(x - 5, y + 1), (x + 4, y), (x + w - 2, y + 9), (x + w - 3, 51), (x - 3, 51)], STEEL, .58, 2.4)
    for x, y, up in ((41, 33, 6), (48, 37, 7), (55, 41.5, 6)):            # studs
        i.shape([(x - 2.4, y + 2.5), (x + 1.2, y - up), (x + 3.2, y + 3)], STEEL, .75, 1.2, smooth=False)
    i.shape([(17, 8), (13, 2), (22, 7)], STEEL, .75, 1.2, smooth=False)
    i.shape([(32, 7), (41, 1.5), (38, 9)], STEEL, .75, 1.2, smooth=False)
    return i.finish(mirror=True)


def swifty():
    i = Icon()
    for k, (x, y, r) in enumerate(((12, 24, 12), (11, 30, 12), (12, 36, 11))):    # feathers behind the heel
        i.shape([(20, y - 3), (x - 2, y - 7), (x - r + 1, y - 6 + k), (x - 4, y + 1), (20, y + 4)], FUR, .55, 1.8)
        i.line([(20, y), (x - r + 4, y - 5 + k)], .7, FUR, .05)
    boot = i.shape(BOOT, CREAM, .56, 5)
    sole(i, LEATHER, .45)
    i.line([(38, 27), (31, 33), (20, 35), (15, 40)], 1.0, CREAM, .12, inside=boot)
    i.line([(43, 35), (44, 43), (42, 50)], 1.0, CREAM, .15, inside=boot)
    for k in range(3):
        i.line([(27 + 2 * k, 20 + 5 * k), (37 + k, 18 + 5 * k)], 1.3, LEATHER, .55, inside=boot)
    rng = np.random.default_rng(3)
    for k in range(34):                                                  # the fur
        i.disc(13 + 27 * rng.random(), 5.5 + 8 * rng.random(), 2.2 + 1.5 * rng.random(), FUR, .50 + .22 * rng.random(), 1.2)
    return i.finish(mirror=True)


def berserkers_greaves():
    i = Icon()
    boot = i.shape(BOOT, LEATHER, .46, 5)
    sole(i, LEATHER, .22)
    for x in (43, 49):
        i.line([(x, 34), (x + 1, 44), (x - 1, 50)], 1.0, LEATHER, .12, inside=boot)
    i.shape([(13, 4), (27, 7), (40, 4), (40, 20), (38, 33), (27, 38), (15, 33), (14, 20)], STEEL, .54, 4, smooth=False)
    i.shape([(27, 7), (31, 8), (30, 36), (27, 38), (24, 36), (23, 8)], STEEL, .72, 1.6, smooth=False)
    for y in (13, 30):
        i.line([(14, y), (27, y + 3.5), (39, y)], 2.6, GOLD, .50)
    for x in (17.5, 36.5):
        for y in (9, 22):
            i.disc(x, y, 1.3, STEEL, .95)
    for bolt in ([(6, 14), (12, 20), (8, 24), (15, 31), (10, 36), (16, 44)], [(46, 8), (42, 15), (48, 18), (43, 26), (51, 30)], [(36, 41), (43, 43), (46, 39), (53, 45), (60, 41)]):
        i.line(bolt, 2.6, BOLT, .30, lit=True)
        i.line(bolt, 1.1, BOLT, .98, lit=True)
    return i.finish()


NAVY = [sw.rgb(c) for c in ("#0a0c1c", "#161c38", "#26305a", "#3c4a80", "#6478b0", "#a8b8e0")]
MAGENTA = [sw.rgb(c) for c in ("#6a0a58", "#c020a0", "#f060d8", "#ffb8f4")]
BONE = [sw.rgb(c) for c in ("#5c4644", "#a08884", "#d0bcb4", "#ece0d8", "#fcf6f0", "#ffffff")]
BLOOD = [sw.rgb(c) for c in ("#28040a", "#5c0a18", "#a01428", "#e02c48", "#ff8090")]
GLASS = [sw.rgb(c) for c in ("#4878a0", "#7cb0d4", "#b0dcf4", "#e0f6ff", "#ffffff")]
AMBER = [sw.rgb(c) for c in ("#a85808", "#e89018", "#ffc040", "#fff0a8")]
STONE = [sw.rgb(c) for c in ("#34363a", "#5c6066", "#868a90", "#acb0b4", "#d0d4d6", "#f4f6f6")]
CYAN = [sw.rgb(c) for c in ("#086878", "#18b0c8", "#50e8f8", "#b8fcff", "#ffffff")]
DARK = [sw.rgb(c) for c in ("#0e1014", "#1e2228", "#343a44", "#505a68", "#7c8898", "#b8c4d0")]
MOSS = [sw.rgb(c) for c in ("#060e0c", "#10201c", "#1c3830", "#30564a", "#54806e", "#90b8a4")]
VOID = [sw.rgb(c) for c in ("#120820", "#28143e", "#442264", "#643890", "#8c5cc0", "#c4a0ec")]
PLATE = [sw.rgb(c) for c in ("#1a0a18", "#381a30", "#5a2c48", "#7e4460", "#a86c84", "#dcaebc")]
VEIL = [sw.rgb(c) for c in ("#0a0820", "#1a1640", "#2e2868", "#4a4298", "#7068c8", "#b0a8f0")]


def both(points):
    """The same points on the other side of the middle."""
    return [(64 - x, y) for x, y in points]


def wizards_agony():
    i = Icon()
    for arc in ([(8, 30), (5, 40), (8, 50)], [(44, 14), (51, 20), (54, 30)], [(60, 28), (62, 36), (61, 38)]):
        i.line(arc, 1.6, MAGENTA, .55, lit=True)
    boot = i.shape(BOOT, NAVY, .50, 5)
    sole(i, GOLD, .46)
    i.shape([(35, 14), (40, 14), (41, 29), (48, 36), (44, 40), (36, 31)], STEEL, .60, 2)
    i.shape([(14, 38), (24, 40), (26, 50), (14, 50)], STEEL, .52, 2.4)
    i.line([(16, 21), (30, 26), (40, 40), (43, 50)], 2.2, GOLD, .55, inside=boot)
    i.shape([(13, 5), (40, 3), (41, 12), (27, 15), (13, 13)], GOLD, .55, 2.2, smooth=False)
    i.shape([(27, 5), (31, 9), (27, 13), (23, 9)], MAGENTA, .55, 1.2, smooth=False, lit=True)
    for k in range(8):
        a = np.pi / 4 * k + .3
        i.shape([(54 + 4 * np.cos(a - .5), 43 + 4 * np.sin(a - .5)), (54 + 9.4 * np.cos(a), 43 + 9.4 * np.sin(a)), (54 + 4 * np.cos(a + .5), 43 + 4 * np.sin(a + .5))], DARK, .62, .8, smooth=False)
    i.disc(54, 43, 6.2, DARK, .34, 3)
    i.disc(54.5, 43.5, 2.4, MAGENTA, .60, lit=True)
    return i.finish(mirror=True)


def tasted_blood():
    i = Icon()
    for x, y, up in ((17, 9, 7), (24, 8, 6), (31, 8, 7), (37, 9, 6)):
        i.shape([(x - 3.6, y + 3), (x, y - up), (x + 3.6, y + 3)], BONE, .62, 1.4, smooth=False)
    for y in (18, 28, 38):
        i.shape([(18, y - 4), (7, y - 6), (17, y + 4)], BONE, .60, 1.4, smooth=False)
    boot = i.shape(BOOT, BONE, .55, 5)
    sole(i, BLOOD, .34)
    i.shape([(34, 12), (37, 16), (32, 24), (34, 30), (24, 42), (27, 31), (24, 28), (30, 20)], BLOOD, .62, 1.4, smooth=False)
    for y in (17, 25):
        i.line([(17, y), (25, y + 3)], 1.0, BONE, .10, inside=boot)
    i.shape([(40, 42), (48, 38), (58, 41), (62, 47), (60, 54), (44, 54), (39, 49)], BLOOD, .16, 3)
    for x, y in ((43, 40.5), (48.5, 38.5), (54, 39.5), (59, 42.5)):
        i.shape([(x - 2.6, y), (x + 2.6, y + .6), (x + .3, y + 8)], BONE, .78, 1, smooth=False)
    for x in (45, 51, 57):
        i.shape([(x - 2.6, 55), (x + 2.6, 55), (x, 48)], BONE, .70, 1, smooth=False)
    i.disc(42, 34, 2.0, BLOOD, .80)
    return i.finish()


def zonias_hourglass():
    i = Icon()
    glass = i.shape([(19, 13), (45, 13), (44, 22), (35, 31), (35, 33), (44, 42), (45, 51), (19, 51), (20, 42), (29, 33), (29, 31), (20, 22)], GLASS, .50, 4, smooth=False)
    i.shape([(21, 20), (32, 18.5), (43, 20), (42, 23), (33, 31.5), (31, 31.5), (22, 23)], AMBER, .55, 2, smooth=False, lit=True, inside=glass)
    i.line([(32, 30), (32, 46)], 1.4, AMBER, .75, lit=True)
    i.shape([(20, 51), (24, 46), (32, 41), (40, 46), (44, 51)], AMBER, .55, 2, lit=True, inside=glass)
    i.line([(23, 15), (24, 21), (29, 27)], 1.3, GLASS, 1.0)
    for side in (lambda p: p, both):
        i.shape(side([(9, 10), (15, 10), (17, 22), (13, 32), (17, 42), (15, 54), (9, 54), (11, 42), (6, 32), (11, 22)]), GOLD, .54, 2, smooth=False)
        i.shape(side([(6, 32), (10, 27), (14, 32), (10, 37)]), SAPPHIRE, .60, 1.4, smooth=False)
    for y, up in ((3, 1), (61, -1)):
        i.shape([(5, y + 2 * up), (24, y), (32, y - 2 * up), (40, y), (59, y + 2 * up), (56, y + 10 * up), (8, y + 10 * up)], GOLD, .56, 2.4, smooth=False)
        i.line([(12, y + 6.4 * up), (52, y + 6.4 * up)], 1.2, GOLD, .12)
        i.disc(32, y + 5 * up, 3, GOLD, .74)
    return i.finish()


def guardian_wing():
    i = Icon()
    i.shape([(27, 38), (37, 38), (36, 54), (32, 62), (28, 54)], DARK, .56, 2, smooth=False)
    i.line([(32, 40), (32, 58)], 1.0, DARK, .95)
    for side in (lambda p: p, both):
        for k, (x, y, w) in enumerate(((2, 5, 9), (2, 14, 8), (5, 23, 7.5), (10, 31, 7), (16, 38, 6))):
            i.shape(side([(28, 21 + 3.4 * k), (x + 8, y), (x, y + .5), (x + 5, y + w), (27, 28 + 3 * k)]), FUR, .58 - .02 * k, 2)
            i.line(side([(26, 24 + 3 * k), (x + 4, y + 2.6)]), .7, FUR, .05)
        i.shape(side([(30, 9), (21, 17), (17, 30), (23, 41), (31, 46), (31, 40), (25, 35), (23, 28), (26, 20), (31, 16)]), GOLD, .56, 2)
    i.shape([(32, 13), (41, 22), (40, 34), (32, 43), (24, 34), (23, 22)], CYAN, .50, 3.4, smooth=False, lit=True)
    i.shape([(32, 13), (36, 22), (32, 43), (28, 24)], CYAN, .82, 1.6, smooth=False, lit=True)
    i.shape([(32, 3), (36, 11), (32, 15), (28, 11)], GOLD, .66, 1.4, smooth=False)
    return i.finish()


CHEST = [(20, 7), (26, 12), (32, 14), (38, 12), (44, 7), (49, 12), (49, 30), (46, 44), (47, 57), (32, 61), (17, 57), (18, 44), (15, 30), (15, 12)]


def gargoyle_stoneplate():
    i = Icon()
    i.shape(CHEST, STONE, .50, 6)
    i.shape([(17, 15), (31, 18), (31, 35), (18, 32)], STONE, .60, 3.4)
    i.shape(both([(17, 15), (31, 18), (31, 35), (18, 32)]), STONE, .56, 3.4)
    for y in (39, 46, 53):
        i.line([(18, y), (32, y + 3), (46, y)], 1.2, STONE, .10)
    i.line([(32, 17), (32, 58)], 1.2, STONE, .12)
    for side in (lambda p: p, both):
        i.shape(side([(3, 13), (12, 4), (22, 7), (21, 16), (13, 23), (4, 25)]), STONE, .60, 4)
        i.shape(side([(4, 23), (13, 20), (14, 29), (6, 32)]), STONE, .48, 2)
        i.shape(side([(5, 13), (3, 4), (11, 8)]), STONE, .72, 1.4, smooth=False)
    for crack in ([(20, 19), (26, 24), (24, 29), (32, 33), (38, 30), (44, 35)], [(32, 33), (30, 41), (35, 47), (31, 54)], [(38, 30), (42, 22), (46, 18)], [(24, 29), (18, 35)], [(8, 12), (13, 15), (11, 20)], [(56, 12), (51, 15), (53, 20)]):
        i.line(crack, 2.2, AMBER, .12, lit=True)
        i.line(crack, 1.0, AMBER, .90, lit=True)
    return i.finish()


def rocketbelt():
    i = Icon()
    for side in (lambda p: p, both):
        i.shape(side([(7, 44), (19, 44), (17, 53), (13, 63), (9, 53)]), CYAN, .50, 2.4, smooth=False, lit=True)
        i.shape(side([(10, 44), (16, 44), (13, 56)]), CYAN, .98, 1.2, smooth=False, lit=True)
        i.shape(side([(13, 2), (19, 11), (20, 35), (6, 35), (7, 11)]), GOLD, .52, 3.4)
        i.shape(side([(13, 2), (17, 8), (9, 8)]), BLOOD, .66, 1.6)
        i.shape(side([(8, 35), (18, 35), (22, 46), (4, 46)]), DARK, .60, 2.2, smooth=False)
        for y in (14, 30):
            i.line(side([(6.5, y), (19.5, y)]), 1.8, LEATHER, .34)
        i.disc(side([(13, 22)])[0][0], 22, 2.6, CYAN, .60, lit=True)
    i.shape([(17, 21), (47, 21), (47, 38), (17, 38)], LEATHER, .52, 3, smooth=False)
    for y in (24, 35):
        i.line([(18, y), (46, y)], 1.4, GOLD, .60)
    i.shape([(32, 13), (44, 20), (44, 39), (32, 46), (20, 39), (20, 20)], GOLD, .56, 2.6, smooth=False)
    i.shape([(32, 18), (39.5, 23), (39.5, 36), (32, 41), (24.5, 36), (24.5, 23)], SAPPHIRE, .52, 3, smooth=False, lit=True)
    i.shape([(32, 18), (36, 27), (32, 41), (28, 27)], SAPPHIRE, .84, 1.4, smooth=False, lit=True)
    return i.finish()


LEG = [(13, 10), (32, 10), (32, 22), (30, 38), (29, 59), (13, 59), (11, 40), (11, 22)]


def leggings(i, colours):
    legs = i.shape(LEG, colours, .50, 5) | i.shape(both(LEG), colours, .47, 5)
    i.line([(32, 22), (32, 60)], 1.2, colours, .0)
    return legs


def collectors_pants():
    i = Icon()
    legs = leggings(i, DARK)
    for side in (lambda p: p, both):
        i.shape(side([(12, 31), (21, 28), (30, 31), (28, 41), (21, 45), (14, 41)]), DARK, .68, 2.6)
        for curl in ([(15, 19), (20, 17), (25, 20), (24, 25), (19, 25), (19, 21.5)], [(16, 48), (15, 53), (19, 56), (24, 54), (24, 49), (20, 48.5)], [(28, 15), (27, 22), (29, 27)]):
            i.line(side(curl), 1.5, GOLD, .60, inside=legs)
        i.line(side([(14, 32), (21, 29.4), (28, 32), (26.6, 40), (21, 43.4), (15.4, 40), (14, 32)]), 1.2, GOLD, .58)
        i.shape(side([(21, 32), (24, 36.5), (21, 41), (18, 36.5)]), GOLD, .66, 1.2, smooth=False)
        i.line(side([(12, 57.5), (30, 57.5)]), 2.4, GOLD, .50, inside=legs)
    i.shape([(10, 5), (54, 5), (54, 13), (10, 13)], GOLD, .52, 2.2, smooth=False)
    i.shape([(25, 3), (39, 3), (39, 16), (25, 16)], DARK, .60, 2, smooth=False)
    i.disc(32, 9.5, 4.6, GOLD, .60)
    i.disc(32, 9.5, 2.6, DARK, .06)
    return i.finish()


def unending_despair():
    i = Icon()
    for side in (lambda p: p, both):
        for x, y, dx, dy in ((13, 16, -10, -7), (12, 27, -10, -5), (12, 38, -9, -3), (13, 49, -8, -1)):
            i.shape(side([(x + 2, y - 4), (x + dx, y + dy), (x + 2, y + 5)]), MOSS, .66, 1.6, smooth=False)
    legs = leggings(i, MOSS)
    for side in (lambda p: p, both):
        for y in (25, 35, 45, 54):
            i.shape(side([(12, y - 3), (21, y - 7), (30, y - 3), (29, y + 4), (21, y + 7), (13, y + 4)]), MOSS, .58, 2.4, smooth=False, inside=legs)
            i.line(side([(17, y + 2), (21, y + 4), (25, y + 2)]), 1.2, CYAN, .45, lit=True)
    i.shape([(8, 6), (32, 2), (56, 6), (53, 18), (32, 23), (11, 18)], MOSS, .60, 3, smooth=False)
    for x in (16, 24, 40, 48):
        i.shape([(x - 3, 7), (x, 0.6), (x + 3, 7)], MOSS, .72, 1.2, smooth=False)
    i.disc(32, 12.5, 8, MOSS, .24, 2)
    i.disc(32, 12.5, 6, CYAN, .50, 3.4, lit=True)
    i.disc(31, 11.5, 2.4, CYAN, .98, lit=True)
    return i.finish()


def protean_mask():
    i = Icon()
    for side in (lambda p: p, both):
        for spike in ([(28, 12), (25, 0.8), (20, 13)], [(20, 14), (12, 2), (12, 19)], [(13, 20), (2, 9), (9, 29)], [(9, 30), (1, 26), (10, 40)], [(17, 50), (14, 62), (24, 55)]):
            i.shape(side(spike), VOID, .66, 1.8, smooth=False)
    face = i.shape([(32, 7), (45, 10), (54, 21), (55, 35), (49, 48), (40, 57), (32, 62), (24, 57), (15, 48), (9, 35), (10, 21), (19, 10)], VOID, .50, 7)
    for side in (lambda p: p, both):
        i.shape(side([(12, 23), (22, 19), (30, 25), (29, 29), (20, 25), (12, 29)]), VOID, .72, 2)
        i.shape(side([(13, 38), (21, 41), (26, 51), (22, 54), (15, 47)]), VOID, .62, 2)
        i.shape(side([(13, 30), (21, 28), (29, 34), (22, 37), (15, 35)]), VOID, .02, 1.4, smooth=False)
        i.shape(side([(15.5, 31.4), (21, 30), (27, 33.8), (21.6, 35.2)]), MAGENTA, .55, 1.4, smooth=False, lit=True)
        for crack in ([(29, 38), (25, 42), (28, 47), (25, 52)], [(24, 11), (27, 16), (24, 20)], [(12, 38), (17, 40), (19, 46)]):
            i.line(side(crack), 1.3, BLOOD, .80, lit=True, inside=face)
    i.shape([(32, 7), (35, 20), (34, 42), (32, 46), (30, 42), (29, 20)], VOID, .74, 1.8)
    i.line([(26, 53), (32, 50.5), (38, 53)], 1.6, MAGENTA, .45, lit=True)
    return i.finish()


def edge_of_night():
    i = Icon()
    i.shape([(32, 2), (42, 8), (51, 22), (56, 40), (61, 58), (48, 62), (41, 57), (32, 61), (23, 57), (16, 62), (3, 58), (8, 40), (13, 22), (22, 8)], VEIL, .50, 7)
    i.shape([(32, 13), (42, 21), (46, 36), (43, 50), (32, 56), (21, 50), (18, 36), (22, 21)], VEIL, .0, 3)
    for side in (lambda p: p, both):
        for fold in ([(28, 5), (18, 20), (13, 40), (9, 57)], [(21, 14), (14, 34), (15, 58)]):
            i.line(side(fold), 1.3, VEIL, .12)
        i.line(side([(32, 12), (22, 20.5), (17.4, 36), (20.6, 50.6), (32, 57)]), 1.8, VEIL, .92)
        i.shape(side([(23, 34), (29, 36), (28.6, 38.6), (24, 37.6)]), GLASS, .80, 1, smooth=False, lit=True)
    i.shape([(27, 43), (32, 41.5), (37, 43), (36, 50), (32, 53), (28, 50)], BONE, .34, 2.4)
    for x in (29.6, 32, 34.4):
        i.line([(x, 46), (x, 50)], .8, VEIL, .0)
    i.shape([(32, 53), (37, 57), (32, 63), (27, 57)], STEEL, .66, 1.6, smooth=False)
    return i.finish()


def steraks_harness():
    i = Icon()
    i.shape([(17, 43), (47, 43), (50, 61), (14, 61)], PLATE, .46, 4, smooth=False)
    for y in (48, 55):
        i.line([(15, y), (32, y + 2.4), (49, y)], 1.5, GOLD, .52)
    i.shape([(9, 21), (52, 19), (57, 31), (52, 44), (32, 48), (12, 44), (7, 33)], PLATE, .52, 6)
    for k, x in enumerate((9, 20, 31, 42)):                              # four plated fingers, a spike on each knuckle
        i.shape([(x + 1, 20), (x + 5.5, 3), (x + 10, 20)], STEEL, .66, 1.8, smooth=False)
        i.shape([(x, 17), (x + 5.5, 14), (x + 11, 17), (x + 11, 28), (x, 28)], PLATE, .66, 2.4)
        i.shape([(x + .5, 28), (x + 10.5, 28), (x + 10, 37), (x + 5.5, 42), (x + 1, 37)], PLATE, .54, 2.2, smooth=False)
        i.line([(x, 28), (x + 11, 28)], 1.0, PLATE, .02)
        i.shape([(x + 2, 37), (x + 9, 37), (x + 4.6, 47)], STEEL, .60, 1.4, smooth=False)
    i.shape([(50, 26), (59, 28), (61, 38), (53, 48), (43, 47), (44, 42), (51, 38)], PLATE, .60, 3)
    i.shape([(44, 41), (45, 48), (36, 46)], STEEL, .62, 1.4, smooth=False)
    i.disc(32, 53, 4.4, GOLD, .52)
    i.disc(32, 53, 2.8, BLOOD, .72, lit=True)
    return i.finish()


ICONS = {f.__name__: f for f in (mercury_treads, ninja_tabi, swifty, berserkers_greaves, wizards_agony, tasted_blood, zonias_hourglass, guardian_wing,
                                  gargoyle_stoneplate, rocketbelt, collectors_pants, unending_despair, protean_mask, edge_of_night, steraks_harness)}


ON_THE_HAND = {"steraks_harness"}
IN_THE_HAND = {"zonias_hourglass"}    # held as a 3D model, which tools/generate-worn-models.py writes


def main():
    models, sheet = sw.ASSETS / "models/item", Image.new("RGB", (270 * 5, 200 * ((len(ICONS) + 4) // 5)), (139, 139, 139))
    for n, (name, draw) in enumerate(ICONS.items()):
        face, light = (Image.fromarray(a) for a in draw())
        glows, item = np.asarray(light)[..., 3].any(), "ascension_combat:item/" + name
        face.save(sw.ASSETS / f"textures/item/{name}_icon.png", optimize=True)
        layers = {"layer0": item + "_icon"}
        if glows:
            light.save(sw.ASSETS / f"textures/item/{name}_icon_glow.png", optimize=True)
            layers["layer1"] = item + "_icon_glow"
        classic = models / f"{name}_classic.json"
        if not classic.exists():                       # the first time: what the item was until now
            classic.write_bytes((models / f"{name}.json").read_bytes())
        model = {"parent": "minecraft:item/generated", "textures": layers}
        if glows:
            model = {"parent": "neoforge:item/default", "loader": "neoforge:item_layers", "textures": layers,
                     "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}}}
        overrides = {"overrides": [{"predicate": {"ascension_combat:classic": 1}, "model": item + "_classic"}]}
        if name in ON_THE_HAND:                        # in a hand the client draws it itself (WornRenderer), so there the item shows nothing
            sw.write_json(models / f"{name}_icon.json", model)
            sw.write_json(models / "nothing.json", {"textures": {"particle": item + "_icon"}, "elements": []})
            model = {"loader": "neoforge:separate_transforms", "gui_light": "front", "base": {"parent": item + "_icon"}, "perspectives": {
                f"{person}person_{hand}hand": {"parent": "ascension_combat:item/nothing"} for person in ("third", "first") for hand in ("right", "left")}}
        if name in IN_THE_HAND:
            sw.write_json(models / f"{name}_icon.json", model)
            model = {"loader": "neoforge:separate_transforms", "gui_light": "front", "base": {"parent": item + "_3d"},
                     "perspectives": {p: {"parent": item + "_icon"} for p in ("gui", "ground", "fixed")}}
        sw.write_json(models / f"{name}.json", {**model, **overrides})
        sheet.paste(face.resize((192, 192), 0), (270 * (n % 5) + 4, 200 * (n // 5) + 4), face.resize((192, 192), 0))
        sheet.paste(face.resize((48, 48), Image.BOX), (270 * (n % 5) + 205, 200 * (n // 5) + 10), face.resize((48, 48), Image.BOX))
        sheet.paste(face.resize((32, 32), Image.BOX), (270 * (n % 5) + 205, 200 * (n // 5) + 70), face.resize((32, 32), Image.BOX))
    if "--preview" in sys.argv:
        sheet.save(pathlib.Path(sys.argv[sys.argv.index("--preview") + 1]) / "icons.png")
    print("icons:", ", ".join(ICONS))


main()
