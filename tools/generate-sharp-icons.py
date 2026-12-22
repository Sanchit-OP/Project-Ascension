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


ICONS = {f.__name__: f for f in (mercury_treads, ninja_tabi, swifty, berserkers_greaves)}


def main():
    models, sheet = sw.ASSETS / "models/item", Image.new("RGB", (270 * len(ICONS), 260), (139, 139, 139))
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
        sw.write_json(models / f"{name}.json", {**model, "overrides": [{"predicate": {"ascension_combat:classic": 1}, "model": item + "_classic"}]})
        sheet.paste(face.resize((192, 192), 0), (270 * n + 4, 4), face.resize((192, 192), 0))
        sheet.paste(face.resize((48, 48), Image.BOX), (270 * n + 205, 10), face.resize((48, 48), Image.BOX))
        sheet.paste(face.resize((32, 32), Image.BOX), (270 * n + 205, 70), face.resize((32, 32), Image.BOX))
    if "--preview" in sys.argv:
        sheet.save(pathlib.Path(sys.argv[sys.argv.index("--preview") + 1]) / "icons.png")
    print("icons:", ", ".join(ICONS))


main()
