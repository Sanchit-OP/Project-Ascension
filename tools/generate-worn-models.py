#!/usr/bin/env python3
"""What legendaries look like on the body, as smooth 3D shapes with 256x256 textures: python tools/generate-worn-models.py [names...] [--preview DIR]

The same way of building and painting as the smooth weapons (tools/smooth_weapon.py). Each model belongs to one part of the player's body and is measured
in that part's own pixels, so the client hangs it there and it moves as the body does (client/weapon/WornRenderer). Coordinates while building are
(s, f, z): down the part, outward from the body, and backward. Everything is original; the likenesses are in docs/technical/combat-art-reference.md.
"""
import math
import pathlib
import sys

import numpy as np
from PIL import Image

import smooth_weapon as sw
from worn_armour import ARMOUR

sw.DETAIL = 2

CRIMSON = [sw.rgb(c) for c in ("#16060f", "#34101f", "#5a1f38", "#863a58", "#b8648a", "#eebcd2")]
STEEL = [sw.rgb(c) for c in ("#23262e", "#474c58", "#7c8492", "#aeb6c0", "#dce2e8", "#ffffff")]
GOLD = [sw.rgb(c) for c in ("#3a2208", "#7a4c10", "#b87e1e", "#e8b440", "#ffe080", "#fff8d8")]
BLOOD = [sw.rgb(c) for c in ("#3c0208", "#a00c1c", "#f03038", "#ff9a80", "#fff0e0")]
LEATHER = [sw.rgb(c) for c in ("#120a0c", "#26161a", "#3e262a", "#5c3c3e", "#7c5856")]


def loft(rings, region, sides=16, turn=0.0):
    """A shape through rounded-square rings. rings: (u, (s, f, z), half f, half z, power, tilt); power 2 is an ellipse and more is squarer; tilt leans
    the ring, its outer side further down the part."""
    x, y, w, h = region
    if sw.far:
        sides, rings = 8, rings[::2] + (rings[-1:] if len(rings) % 2 == 0 else [])

    def ring(at, half_f, half_z, power, tilt):
        out = []
        for j in range(sides + 1):
            a = 2 * math.pi * j / sides + turn
            c, s = math.cos(a), math.sin(a)
            f, z = half_f * math.copysign(abs(c) ** (2 / power), c), half_z * math.copysign(abs(s) ** (2 / power), s)
            out.append(np.array([at[0] + tilt * f / max(half_f, .01), at[1] + f, at[2] + z]))
        return out

    for a, b in zip(rings, rings[1:]):
        p, q = ring(*a[1:]), ring(*b[1:])
        centre = (np.array(a[1], float) + np.array(b[1], float)) / 2
        for j in range(sides):
            ua, ub = x + .1 + a[0] * (w - .2), x + .1 + b[0] * (w - .2)
            va, vb = y + .1 + j / sides * (h - .2), y + .1 + (j + 1) / sides * (h - .2)
            face = [p[j], p[j + 1], q[j + 1], q[j]]
            sw.quad(face, face, [(ua, va), (ua, vb), (ub, vb), (ub, va)], centre)


def lames(a, b, count, region, sides=16, lip=.10):
    """Overlapping plates from ring a to ring b, each flaring at its upper end over the one before. a and b: (at, half f, half z, power, tilt)."""
    for i in range(count):
        rings = []
        for k in (0, .12, .5, 1):
            t = (i + k * 1.12) / count
            flare = 1 + lip * (1 - k) ** 1.6 - (.05 if k == 0 else 0)
            at = np.array(a[0], float) + (np.array(b[0], float) - np.array(a[0], float)) * t
            half_f, half_z, power, tilt = (a[n] + (b[n] - a[n]) * t for n in range(1, 5))
            rings.append(((i + k) / count, at, half_f * flare, half_z * flare, power, tilt))
        loft(rings, region, sides)


def spike(root, tip, wide, region, sides=5, bend=(0, 0, 0)):
    root, tip = np.array(root, float), np.array(tip, float)
    middle = (root + tip) / 2 + np.array(bend, float)
    sw.sweep([root, middle, tip], region, sides, lambda k: wide * (1 - k) ** .85 + .015, 5)


# ================================================================ Sterak's Harness: one great fist of plate
G_PLATE, G_HAND, G_FINGER, G_STEEL, G_GOLD = (0, 0, 128, 32), (0, 32, 128, 24), (0, 56, 96, 32), (96, 56, 32, 32), (0, 88, 64, 16)
G_GEM, G_VEIN, G_PALM = (64, 88, 24, 24), (88, 88, 40, 8), (0, 104, 64, 24)
FINGERS = (-2.95, -1.0, .95, 2.85)


def steraks_harness(simple=False, thick=1.0):
    sw.begin(np.array([8.0, 1.5, 8.0]), simple, thick, upright=True)
    # the forearm: three plates over leather, wide at the elbow
    loft([(0, (.6, 0, 0), 2.25, 2.25, 3, 0), (1, (7.6, 0, 0), 2.3, 2.3, 3, 0)], G_PALM, 12)
    lames(((.9, .15, 0), 3.35, 3.2, 2.7, -.75), ((6.7, .15, 0), 2.75, 2.75, 2.7, -.25), 3, G_PLATE, 16, .15)
    loft([(k, (.55 + .75 * k, .15, 0), 3.55 + .28 * math.sin(math.pi * k), 3.4 + .28 * math.sin(math.pi * k), 2.7, -.8) for k in (0, .33, .66, 1)], G_GOLD)
    # the wrist: a gold band
    loft([(k, (6.35 + 1.0 * k, .1, 0), 2.86 + .26 * math.sin(math.pi * k), 2.9 + .26 * math.sin(math.pi * k), 2.8, 0) for k in (0, .3, .7, 1)], G_GOLD)
    # the hand: leather inside, a broad plate on its back in two steps
    loft([(0, (7.0, -.1, 0), 2.3, 2.7, 3, 0), (.5, (8.6, -.25, 0), 2.55, 3.45, 3.4, 0), (1, (11.0, -.2, 0), 2.35, 3.6, 3.4, 0)], G_PALM, 12)
    lames(((7.0, .55, 0), 2.35, 3.2, 3.0, -.35), ((11.2, .6, 0), 2.55, 4.05, 3.6, -.1), 2, G_HAND, 16, .11)
    # four fingers, closed: over the knuckles, down the front and back into the palm
    for i, z in enumerate(FINGERS):
        reach = (0, .35, .3, -.1)[i]
        across = z * 1.02
        path = [(10.2, 1.9, across), (11.9 + reach, 1.75, across), (12.75 + reach, .3, across), (12.55 + reach, -1.55, across * .98), (11.2 + reach, -2.95, across * .95), (9.6, -2.75, across * .92)]
        sw.sweep(path, G_FINGER, 8, lambda k: 1.06 * (1.0 + .16 * (1 - (k * 3.0) % 1) ** 2 - .16 * k), 15)
        # its knuckle: a steel boss and a spike
        sw.sweep([(10.0, 2.2, across), (11.2 + reach, 2.75, across), (12.3 + reach, 2.0, across)], G_STEEL, 7, lambda k: .98 * math.sin(math.pi * (.12 + .76 * k)) ** .7, 5)
        spike((11.0 + reach, 2.5, across), (14.6 + reach * 1.6 - abs(z) * .1, 4.3, across * 1.12), .74, G_STEEL, 5, (.1, .32, 0))
    # the thumb, forward of the fist and across it (forward is -z)
    sw.sweep([(7.9, -.5, -3.2), (9.4, -1.5, -4.25), (11.2, -2.5, -4.1), (12.1, -3.45, -2.6), (12.0, -3.9, -.9)], G_FINGER, 8, lambda k: 1.12 * (1.0 + .15 * (1 - (k * 3.0) % 1) ** 2 - .2 * k), 14)
    spike((9.5, -1.2, -5.0), (10.7, -.7, -6.6), .5, G_STEEL)
    # horns up the outside of the forearm, swept back to the elbow
    for s, long in ((5.5, 2.0), (3.5, 2.7), (1.6, 3.4)):
        spike((s + .7, 2.9, 0), (s - long * .75, 3.1 + long, 0), .78, G_STEEL, 5, (.55, .35, 0))
    for side in (-1, 1):
        spike((1.3, 1.2, side * 3.2), (-1.5, 2.6, side * 5.0), .55, G_STEEL, 5, (.4, .1, side * .3))
    # the heart of it on the back of the hand, in a gold setting, and the channels its light runs in
    sw.stone((8.8, 3.05), 1.25, .92, G_GEM, 8)
    for k in (-1, 1):
        sw.sweep([(7.5, 3.1, 0), (8.0, 3.2, 1.0 * k), (8.8, 3.2, 1.35 * k), (9.6, 3.2, 1.0 * k), (10.2, 3.1, 0)], G_GOLD, 5, lambda t: .30, 8)
    for z, out in ((-1, -2.9), (0, 0), (1, 2.9)):
        sw.sweep([(10.1, 3.25, .5 * z), (10.7, 3.22, .55 * out), (11.1, 2.85, .95 * out)] if z else [(10.1, 3.25, 0), (10.6, 3.25, 0), (11.0, 3.0, 0)], G_VEIN, 4, lambda t: .17, 4)
        sw.sweep([(7.5, 3.15, .5 * z), (6.2, 3.35, 1.0 * z), (4.4, 3.35, 1.7 * z), (2.4, 3.6, 2.2 * z)], G_VEIN, 4, lambda t: .15 * (1 - .5 * t), 6)


def paint_steraks_harness():
    base, glow = (np.zeros((sw.SIZE * sw.DETAIL, sw.SIZE * sw.DETAIL, 3)) for _ in range(2))
    # v goes round the arm from the outer side; each plate is one third of u on the arm and one half on the hand, its lip at the low end
    rng = np.random.default_rng(5)
    for region, count in ((G_PLATE, 3), (G_HAND, 2)):
        at, u, v = sw.area(region)
        along = (u * count) % 1
        ridge = np.minimum(v, 1 - v) * 2                # 0 down the outer side, 1 on the side of the body
        value = .44 + .16 * np.cos(2 * np.pi * v) + .16 * (1 - along) - .10 + sw.grain(u.shape, .04)
        value = np.where(ridge < .035, value + .16, np.where(ridge < .07, value - .14, value))      # a crease down the middle of each
        value = np.where(np.abs(along - .30) < .018, .16, np.where(np.abs(along - .345) < .018, value + .12, value))  # a line engraved round it
        for _ in range(9):                              # what a few hundred blocked swords leave
            x, y, lean, long = rng.uniform(0, 1), rng.uniform(0, 1), rng.uniform(-1.2, 1.2), rng.uniform(.02, .05)
            line = (np.abs((v - y) - lean * (u - x)) < .02) & (np.abs(u - x) < long / 2)
            value = np.where(line, value + .13, value)
        rivet = ((along - .66) / .13) ** 2 + (((v * 10) % 1 - .5) / .17) ** 2 < 1
        base[at] = sw.ramp(CRIMSON, np.where(along < .085, .84, np.where(along < .15, .08, value)))
        base[at] = np.where(rivet[..., None], sw.ramp(GOLD, .62 + 0 * u), base[at])
    at, u, v = sw.area(G_FINGER)
    joint = (u * 3) % 1
    value = .46 + .20 * np.cos(2 * np.pi * v) - .10 * joint + sw.grain(u.shape, .05)
    value = np.where(joint < .07, .80, np.where(joint < .14, .14, np.where(joint > .95, .06, value)))
    base[at] = sw.ramp(CRIMSON, value)
    at, u, v = sw.area(G_STEEL)
    facet = np.abs((v * 5) % 1 - .5) * 2                # one ridge of light down each face
    base[at] = sw.ramp(STEEL, .46 + .18 * facet + .34 * u + sw.grain(u.shape, .03) - np.where(u < .08, .25, 0))
    at, u, v = sw.area(G_GOLD)
    base[at] = sw.ramp(GOLD, .46 + .24 * np.cos(4 * np.pi * v) + .16 * np.sin(np.pi * u) + sw.grain(u.shape, .04) - np.where((v * 16) % 1 < .10, .22, 0))
    at, u, v = sw.area(G_GEM)
    base[at] = sw.ramp(BLOOD, .80 - 1.0 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .55
    at, u, v = sw.area(G_VEIN)
    base[at] = sw.ramp(BLOOD, .62 - .30 * u)
    glow[at] = base[at] * (.55 - .25 * u)[..., None]
    at, u, v = sw.area(G_PALM)
    weave = np.sin(u * 90) * np.sin(v * 110)
    base[at] = sw.ramp(LEATHER, .42 + .12 * weave + sw.grain(u.shape, .08))
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8)


# name: (build, paint, the part of the body it hangs on)
# ================================================================ Zonia's Hourglass: held upright, or hung at the belt from the relic slot
H_GLASS, H_CAP, H_POST, H_GEM = (0, 0, 80, 56), (0, 56, 64, 40), (64, 56, 64, 24), (80, 0, 32, 28)
H_GOLD = [sw.rgb(c) for c in ("#4a2606", "#96560c", "#d6921c", "#f6c03a", "#ffe27c", "#fffbe0")]
H_PANE = [sw.rgb(c) for c in ("#0c2c34", "#1c5660", "#3c8c94", "#7cc8c8", "#c4f0ea", "#ffffff")]
H_SAND = [sw.rgb(c) for c in ("#a84a08", "#e07c14", "#f8b030", "#ffdc70", "#fff8d0")]
H_BLUE = [sw.rgb(c) for c in ("#081a4a", "#123a8c", "#2a6cd8", "#6cb0ff", "#dcf0ff")]


def zonias_hourglass(simple=False, thick=1.0):
    """Stands along y round the middle of the item's own box. Two bulbs with a waist, a stepped cap at each end, four posts that bow outward."""
    sw.begin(np.array([8.0, 8.0, 8.0]), simple, thick, upright=True)
    up = lambda k: -5.0 + 10.0 * k
    bulb = lambda k: .42 + 2.55 * abs(math.sin(math.pi * min(max((k - .5) * 2, -1), 1) ** 1 * .62)) ** .85 * (1 - .10 * abs(2 * k - 1) ** 6)
    sw.fixed([(up(0), 0), (0, 0), (up(1), 0)], H_GLASS, 12, bulb, bulb, 18)
    for way in (1, -1):
        rows = [(4.75, .02), (4.75, 3.7), (5.15, 4.1), (5.75, 4.1), (6.05, 3.5), (6.45, 3.2), (6.85, 2.2), (7.0, .9), (7.5, .75), (7.95, .55), (8.2, .02)]
        for (a, r), (b, q) in zip(rows, rows[1:]):
            i = rows.index((a, r)) / (len(rows) - 1)
            j = i + 1 / (len(rows) - 1)
            sides = 5 if sw.far else 12
            x, y, w, h = H_CAP
            ring = lambda s, radius, n: [way * s, radius * math.cos(2 * math.pi * n / sides), radius * math.sin(2 * math.pi * n / sides)]
            for n in range(sides):
                face = [ring(a, r, n), ring(a, r, n + 1), ring(b, q, n + 1), ring(b, q, n)]
                u0, u1 = x + .1 + i * (w - .2), x + .1 + j * (w - .2)
                v0, v1 = y + .1 + n / sides * (h - .2), y + .1 + (n + 1) / sides * (h - .2)
                sw.quad(face, face, [(u0, v0), (u0, v1), (u1, v1), (u1, v0)], np.array([way * ((a + b) / 2 + (1.2 if i == 0 else 0)), 0, 0]))
    for n in range(4):
        c, s = math.cos(math.pi * (n / 2 + .25)), math.sin(math.pi * (n / 2 + .25))
        out = lambda h, r: (h, r * c, r * s)
        sw.sweep([out(-5.0, 3.35), out(-3.2, 3.1), out(-1.4, 3.7), out(0, 4.15), out(1.4, 3.7), out(3.2, 3.1), out(5.0, 3.35)], H_POST, 6,
                 lambda k: .36 + .30 * math.exp(-((k - .5) / .10) ** 2) + .16 * math.exp(-((min(k, 1 - k) - .04) / .06) ** 2), 14)
        gem(out(0, 4.55), (0, c, s), .95, .62, H_GEM)


def gem(at, outward, tall, wide, region):
    """A cut stone set on a post, its point away from the glass."""
    at, outward = np.array(at, float), np.array(outward, float)
    side = np.cross([1.0, 0, 0], outward)
    x, y, w, h = region
    tip = at + outward * .5
    rim = [at + np.array([tall, 0, 0]), at + side * wide, at - np.array([tall, 0, 0]), at - side * wide]
    for n in range(4):
        face = [rim[n], rim[(n + 1) % 4], tip, tip]
        u = x + 1 + n * (w - 2) / 4
        sw.quad(face, face, [(u, y + h - 1), (u + (w - 2) / 4, y + h - 1), (u + (w - 2) / 8, y + 1), (u + (w - 2) / 8, y + 1)], at - outward)


def paint_zonias_hourglass():
    size = sw.SIZE * sw.DETAIL
    base, glow = np.zeros((size, size, 3)), np.zeros((size, size, 3))
    at, u, v = sw.area(H_GLASS)                       # u runs from the bottom to the top, v round the glass
    arc = np.abs(np.abs(u - .5) - .27) < .15           # a curved glint on each bulb, and none at the waist
    shine = arc * (np.exp(-((v - .16) / .016) ** 2) + .75 * np.exp(-((v - .205) / .007) ** 2) + .8 * np.exp(-((v - .66) / .014) ** 2))
    base[at] = sw.ramp(H_PANE, .34 + .26 * np.abs(2 * u - 1) + .12 * np.cos(2 * np.pi * (v - .16)))
    wave = .010 * np.sin(2 * np.pi * v * 3)
    fallen = u < .20 + .035 * np.cos(2 * np.pi * v * 2) + wave
    waiting = (u > .52) & (u < .80 + wave)
    stream = (np.abs(u - .36) < .17) & (np.minimum(np.abs(v * 4 % 1 - .5), 1) < .06)
    sand = fallen | waiting | stream
    value = np.where(fallen, .35 + 1.7 * u, np.where(waiting, .34 + 1.6 * (u - .52), .95)) + sw.grain(u.shape, .16)
    base[at] = np.where(sand[..., None], sw.ramp(H_SAND, value), base[at])
    glow[at] = np.where(sand[..., None], sw.ramp(H_SAND, value) * .55, sw.ramp(H_SAND, .4 + 0 * u) * .10)
    lit = shine > .45
    base[at] = np.where(lit[..., None], sw.ramp(H_PANE, .55 + .45 * shine), base[at])
    at, u, v = sw.area(H_CAP)
    step = (u * 10) % 1
    value = .50 + .24 * np.cos(4 * np.pi * v + .6) + .16 * (step - .5) + sw.grain(u.shape, .05)
    value = np.where(np.minimum(step, 1 - step) < .07, .14, value)
    band = (u > .205) & (u < .295)                     # a dark band with round studs in it, two to a side
    bead = ((v * 24) % 1 - .5) ** 2 / .13 + ((u - .25) / .034) ** 2
    value = np.where(band, np.where(bead < 1, .98 - .34 * bead, .10), value)
    base[at] = sw.ramp(H_GOLD, value)
    glow[at] = base[at] * .05
    at, u, v = sw.area(H_POST)
    twist = (u * 14 + v) % 1
    base[at] = sw.ramp(H_GOLD, .50 + .34 * np.cos(4 * np.pi * v + .5) + .10 * np.sin(np.pi * twist) + sw.grain(u.shape, .03) - .34 * (np.abs(np.abs(u - .5) - .09) < .012) - .34 * (np.abs(np.abs(u - .5) - .40) < .012))
    at, u, v = sw.area(H_GEM)
    base[at] = sw.ramp(H_BLUE, .30 + .16 * ((u * 4).astype(int) % 3) + .40 * (1 - v) + .3 * (np.abs(u * 4 % 1 - .5) < .05))
    glow[at] = base[at] * .35
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8)


MODELS = {"steraks_harness": (steraks_harness, paint_steraks_harness)}


def as_json(glow):
    """In the part's own pixels: x outward, y down, z backward. That is a mirror image of (s, f, z), so the corners are walked the other way round."""
    mesh = []
    for rest, _, uv, _ in sw.quads:
        one = {"rest": [round(float(c), 3) for p in rest[::-1] for c in (p[1], p[0], p[2])], "uv": [round(float(c), 2) for c in uv[::-1].ravel()]}
        x0, y0 = np.floor(uv.min(0) * sw.DETAIL).astype(int)
        x1, y1 = np.ceil(uv.max(0) * sw.DETAIL).astype(int) + 1
        if glow[y0:y1, x0:x1].max() > 0:
            one["glow"] = True
        mesh.append(one)
    return mesh


def write(name, piece, base, glow, build):
    """One piece: its two shapes, near and far. The textures are the item's."""
    texture = name
    build(simple=True)
    far = as_json(glow)
    build()
    mesh = as_json(glow)
    where = f"ascension_combat:textures/entity/worn/{texture}"
    (sw.ASSETS / "worn_models").mkdir(exist_ok=True)
    sw.write_json(sw.ASSETS / f"worn_models/{piece}.json",
                  {"texture": where + ".png", "glow_texture": where + "_glow.png", "texture_size": [sw.SIZE, sw.SIZE], "mesh": mesh, "far_mesh": far}, True)
    print(f"{piece}: {len(mesh)} quads, {sum('glow' in m for m in mesh)} of them lit; from far {len(far)}")


def write_hourglass():
    """It is held like a weapon, so the client draws it as one (WeaponRenderer); WornRenderer hangs the same model at the belt."""
    base, glow = paint_zonias_hourglass()
    folder, name = sw.ASSETS / "textures/entity/weapon", "zonias_hourglass"
    Image.fromarray(base).save(folder / f"{name}.png", optimize=True)
    Image.fromarray(glow).save(folder / f"{name}_glow.png", optimize=True)
    lit = glow.reshape(sw.SIZE, sw.DETAIL, sw.SIZE, sw.DETAIL, 3).max((1, 3))
    zonias_hourglass(simple=True)
    far = sw.as_json(lit, lit)
    zonias_hourglass()
    mesh = sw.as_json(lit, lit)
    where = f"ascension_combat:textures/entity/weapon/{name}"
    sw.write_json(sw.ASSETS / f"weapon_models/{name}.json", {"texture": where + ".png", "glow_texture": where + "_glow.png", "texture_size": [sw.SIZE, sw.SIZE],
                                                             "mesh": mesh, "far_mesh": far}, True)
    third, first = sw.hold([75, 45, 0], [0, 1.5, 1.5], .55), sw.hold([0, 45, 0], [1.0, 3.2, 0], .62)
    sw.write_json(sw.ASSETS / f"models/item/{name}_3d.json", {
        "parent": "minecraft:builtin/entity", "gui_light": "front", "textures": {"particle": f"ascension_combat:item/{name}_icon"},
        "display": {"thirdperson_righthand": third, "thirdperson_lefthand": third, "firstperson_righthand": first, "firstperson_lefthand": first}})
    print(f"{name}: {len(mesh)} quads; from far {len(far)}")


def shape(build):
    """The builders in worn_armour take no arguments; this gives them the ones the gauntlet has."""
    def run(simple=False, thick=1.0):
        sw.begin(np.zeros(3), simple, thick, upright=True)
        build()
    return run


def main():
    args = sys.argv[1:]
    preview = args[args.index("--preview") + 1] if "--preview" in args else None
    every = {name: (paint, {"": build}) for name, (build, paint) in MODELS.items()}
    every.update({name: (paint, {"_" + part: shape(build) for part, build in parts.items()}) for name, (paint, parts) in ARMOUR.items()})
    names = [a for a in args if a in every] or list(every)
    if not args or "zonias_hourglass" in args:
        write_hourglass()
        if args == ["zonias_hourglass"]:
            return
    folder = sw.ASSETS / "textures/entity/worn"
    folder.mkdir(parents=True, exist_ok=True)
    for name in names:
        paint, parts = every[name]
        base, glow = paint()
        Image.fromarray(base).save(folder / f"{name}.png", optimize=True)
        Image.fromarray(glow).save(folder / f"{name}_glow.png", optimize=True)
        for part, build in parts.items():
            write(name, name + part, base, glow, build)
    if preview:
        for name in names:
            mannequin([name], every).save(pathlib.Path(preview) / f"worn-{name}.png")


# where each part of the body hangs, in the body's own pixels (x to the player's left, y down, z backward), and its box
JOINTS = {"head": (0, 0, 0), "body": (0, 0, 0), "arm": (5, 2, 0), "leg": (1.9, 12, 0), "": (5, 2, 0)}
SKIN = [((-4, -8, -4), (4, 0, 4), 0), ((-4, 0, -2), (4, 12, 2), 1), ((4, 0, -2), (8, 12, 2), 0), ((-8, 0, -2), (-4, 12, 2), 0), ((0, 12, -2), (4, 24, 2), 2), ((-4, 12, -2), (0, 24, 2), 2)]


def mannequin(names, every, views=((2.65, .12), (.5, .15), (4.0, .30)), size=400):
    """What the pieces look like together on a body, without the game: only to look at the work."""
    cells, faces, big = 4, [], sw.DETAIL
    atlas = np.full((512 * big, 512 * big, 3), 128, np.uint8)
    light = np.zeros_like(atlas)
    for i, name in enumerate(names):
        paint, parts = every[name]
        x, y = i % cells * 128, i // cells * 128
        at = slice(y * big, (y + 128) * big), slice(x * big, (x + 128) * big)
        atlas[at], light[at] = paint()
        for part, build in parts.items():
            build()
            joint = np.array(JOINTS[part.strip("_")], float)
            for rest, _, uv, _ in list(sw.quads):
                for side in ((1,) if part in ("_head", "_body") else (1, -1)):
                    at = np.array([[side * (joint[0] + q[1] + (1 if part in ("", "_arm") else 0)), joint[1] + q[0], joint[2] + q[2]] for q in rest])
                    at, to = (at, uv) if side == 1 else (at[::-1], uv[::-1])
                    faces.append((at, to + [x, y]))
    for n, colour in enumerate(((176, 132, 104), (70, 96, 128), (52, 56, 84))):
        atlas[448 * big:, (384 + n * 32) * big:(416 + n * 32) * big] = colour
    for low, high, n in SKIN:
        c = np.array([low, high], float)
        for axis in range(3):
            a, b = [i for i in range(3) if i != axis]
            for end in (0, 1):
                corner = np.array([[c[0]] * 4]).reshape(4, 3)
                corner[:, axis] = c[end, axis]
                corner[1, a] = corner[2, a] = c[1, a]
                corner[2, b] = corner[3, b] = c[1, b]
                out = np.zeros(3)
                out[axis] = 1 if end else -1
                if np.cross(corner[1] - corner[0], corner[2] - corner[0]) @ out > 0:
                    corner = corner[::-1]
                faces.append((corner, np.full((4, 2), 0.0) + [400 + n * 32, 480]))
    # the picture maker thinks in (s, f, z) with s up: s = -y, f = x
    sw.quads[:] = [(np.stack([-at[:, 1], at[:, 0], at[:, 2]], 1), None, uv, False) for at, uv in faces]
    sw.quads[:] = [(r, r, uv, a) for r, _, uv, a in sw.quads]
    # the item's own way round is x, y down, z; standing it up mirrors it, so its faces are turned back
    sw.ORIGIN, sw.L, sw.F, full = np.zeros(3), np.array([0, 1.0, 0]), np.array([1.0, 0, 0]), sw.SIZE
    sw.SIZE = 512
    sheet = Image.new("RGBA", (len(views) * size, size), (139, 139, 139, 255))
    for i, (yaw, pitch) in enumerate(views):
        sheet.alpha_composite(Image.fromarray(sw.picture(atlas, light, size - 10, 0, yaw, pitch)), (i * size + 5, 5))
    sw.SIZE = full
    return sheet


if __name__ == "__main__":
    main()
