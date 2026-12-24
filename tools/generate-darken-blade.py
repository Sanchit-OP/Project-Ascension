"""Darken Blade, redrawn after Aatrox's sword: two designs to choose from (docs/technical/combat-art-reference.md says why they look as they do).

    python tools/generate-darken-blade.py --preview DIR             pictures of both without the game
    python tools/generate-darken-blade.py --look prisoner --into X  one of them as a resource pack in folder X
    python tools/generate-darken-blade.py --look ribcage --awake --into X     the same with its light after a few blows

The shape is a list of facets. The painting is made from those facets: the script looks at the blade straight from the side, sees at every point which part lies
on top, how high and which way it faces, and paints plate, flesh, horn or cord there. So the picture always fits the shape, and no edge is painted where none is.

Coordinates as in tools/smooth_weapon.py: (s, f, z), along the weapon, toward the edge that leads the swing, and sideways.
"""
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

import smooth_weapon as sw

NAME = "darken_blade"
WIDE, HIGH = 512, 256                       # the picture; the shape's own measure for it is 128 by 64
PX = 9.0                                    # texels to a unit of the weapon
LOW_S, MID_F = -13.6, 8.8                   # what lies at the picture's left edge, and how far f reaches below 0
STRIP = 17.6                                # units of f in the picture
SMALL = 4                                   # from a distance a copy at a quarter of the size is shown, so that nothing sparkles
SMALL_Y = 180

PLATE, HORN, EDGE, FLESH, HEART, CORD, BONE, EMBER = range(8)
faces = []                                  # (corners 4x3, outward hint, material, (along, across) for each corner)


# ---------------------------------------------------------------------------------------------------------- the shape
def face(points, out, material, param=None, look=None):
    p = np.array(points, float)
    faces.append((p, np.array(out, float), material, np.array(param if param is not None else [(0, 0), (0, 1), (1, 1), (1, 0)], float), None if look is None else np.array(look, float)))


def both(points, out, material, param=None, mirror=False, look=None):
    """On either side of the blade, and with mirror on its other edge too."""
    for z in (1, -1):
        for f in ((1, -1) if mirror else (1,)):
            flip = np.array([1, f, z])
            face(np.array(points, float) * flip, np.array(out, float) * flip, material, param, None if look is None else np.array(look, float) * flip)


def loft(lines, material, mirror=False, out=(0, 0, 1), seen=None):
    """Skin between lines of points that run along the blade, all with the same number of points. Lines lie side by side across it.
    seen: a steep wall has next to no width in the picture, so it shows the strip that lies so far beside it (two offsets across the blade)."""
    n, m = len(lines[0]), len(lines)
    for j in range(m - 1):
        for i in range(n - 1):
            a, b, c, d = lines[j][i], lines[j + 1][i], lines[j + 1][i + 1], lines[j][i + 1]
            both([a, b, c, d], out, material, [(i / (n - 1), j / (m - 1)), (i / (n - 1), (j + 1) / (m - 1)), ((i + 1) / (n - 1), (j + 1) / (m - 1)), ((i + 1) / (n - 1), j / (m - 1))], mirror,
                 None if seen is None else [np.array(a) + [0, seen[0], 0], np.array(a) + [0, seen[1], 0], np.array(d) + [0, seen[1], 0], np.array(d) + [0, seen[0], 0]])


def claw(points, wide, deep, steps, material=HORN, mirror=False, power=.8, start=0.0, sides=4, lying=False):
    """A horn that ends in a point: a ridge down either side, an edge in front and behind. points are (s, f) or (s, f, z); one with z is drawn on both sides.
    lying: it lies on something, so only its upper faces are there."""
    solid = len(points[0]) == 2
    path = [(*p, 0.0) for p in points] if solid else points
    if sw.far:
        steps = 1 if steps <= 3 else max(steps // 2 - 1, 2)
    rings = []
    for i in range(steps + 1):
        k = i / steps
        c, t = sw.curve(path, k)
        n = np.array([-t[1], t[0], 0.0])
        n /= np.linalg.norm(n)
        up = np.cross(t, n)
        up = up if up[2] >= 0 else -up
        r = (1 - k) ** power if start == 0 else max(math.sin(math.pi * (start + (1 - start) * k)), 0) ** power
        rings.append((k, c, [c + n * (wide * r + .02) * math.cos(a) + up * (deep * r + .02) * math.sin(a) for a in (2 * math.pi * j / sides for j in range(sides + 1))]))
    for (k0, c0, p), (k1, c1, q) in zip(rings, rings[1:]):
        for j in range(sides):
            pts = [p[j], p[j + 1], q[j + 1], q[j]]
            hint = np.mean(pts, 0) - (c0 + c1) / 2
            if lying and j >= sides // 2:
                continue
            param = [(k0, j / sides), (k0, (j + 1) / sides), (k1, (j + 1) / sides), (k1, j / sides)]
            for f in ((1, -1) if mirror else (1,)):
                for z in ((1,) if solid else (1, -1)):
                    flip = np.array([1, f, z])
                    face(np.array(pts) * flip, hint * flip, material, param)


def turned(rows, material, sides=8, f0=0.0, phase=0.0):
    """Round a straight axis: rows of (s, half width along f, half width along z)."""
    if sw.far:
        rows, sides = rows[:1] + rows[1:-1][::2] + rows[-1:], min(sides, 5)
    n = len(rows) - 1
    ring = lambda s, a, b: [np.array([s, f0 + a * math.cos(q), b * math.sin(q)]) for q in (phase + 2 * math.pi * j / sides for j in range(sides + 1))]
    for i in range(n):
        p, q = ring(*rows[i]), ring(*rows[i + 1])
        mid = np.array([(rows[i][0] + rows[i + 1][0]) / 2, f0, 0])
        for j in range(sides):
            pts = [p[j], p[j + 1], q[j + 1], q[j]]
            face(pts, np.mean(pts, 0) - mid, material, [(i / n, j / sides), (i / n, (j + 1) / sides), ((i + 1) / n, (j + 1) / sides), ((i + 1) / n, j / sides)])


def along(table, stations):
    """A line of values that runs smoothly through (s, value) pairs."""
    s, v = np.array(table, float).T
    slope = np.gradient(v, s)
    out = []
    for x in stations:
        i = int(np.clip(np.searchsorted(s, x) - 1, 0, len(s) - 2))
        h = s[i + 1] - s[i]
        t = (x - s[i]) / h
        out.append((2 * t ** 3 - 3 * t ** 2 + 1) * v[i] + (t ** 3 - 2 * t ** 2 + t) * h * slope[i] + (-2 * t ** 3 + 3 * t ** 2) * v[i + 1] + (t ** 3 - t ** 2) * h * slope[i + 1])
    return out


def thin(stations):
    return stations if not sw.far else [stations[0], *stations[1:-1][::2], stations[-1]]


def heart(s, f, long, wide, deep):
    turned([(s - long, .05, .05), (s - long * .72, wide * .72, deep * .72), (s - long * .2, wide, deep), (s + long * .35, wide * .92, deep * .92), (s + long * .78, wide * .55, deep * .55), (s + long, .05, .05)],
           HEART, 8, f, math.pi / 8)


def prisoner():
    """A: Aatrox's own sword in outline. Two black rails hold a red body between them; it is narrow in the middle and ends in a broad split head."""
    # the rails
    at = thin([1.6, 3.2, 4.8, 6.2, 7.6, 9.2, 11.2, 13.6, 16.2, 18.8, 21.2, 23.4, 26.6])
    rim = [(1.6, 1.7), (3.2, 2.75), (4.8, 2.95), (6.2, 3.1), (7.6, 3.6), (9.2, 3.55), (13.6, 2.95), (18.8, 2.5), (23.4, 2.85), (26.6, 3.55)]
    outer = along(rim, at)
    inner = along([(1.6, 1.1), (3.2, 1.85), (4.8, 2.0), (6.2, 1.95), (7.6, 1.95), (9.2, 1.85), (13.6, 1.55), (18.8, 1.32), (23.4, 1.5), (26.6, 1.9)], at)
    high = along([(1.6, .5), (3.2, .95), (6.2, 1.0), (7.6, 1.0), (9.2, 1.02), (16.0, .86), (26.6, .74)], at)
    ridge = [i + (o - i) * .42 for i, o in zip(inner, outer)]
    loft([[(s, o, .02) for s, o in zip(at, outer)], [(s, r, h) for s, r, h in zip(at, ridge, high)], [(s, i, h * .80) for s, i, h in zip(at, inner, high)]], PLATE, True)
    loft([[(s, i, h * .80) for s, i, h in zip(at, inner, high)], [(s, i - .14, .06) for s, i in zip(at, inner)]], PLATE, True, (0, -1, .4), (.10, .42))
    # the body between them, swollen where it is not held down
    body = thin([2.2, 5.6, 7.6, 9.2, 11.2, 13.6, 16.2, 18.8, 21.2, 23.4, 25.2, 27.8])
    side = [w + .12 for w in along([(2.2, 1.45), (5.6, 1.9), (7.6, 1.95), (9.2, 1.85), (13.6, 1.55), (18.8, 1.32), (23.4, 1.5), (27.8, 1.9)], body)]
    swell = [(.64 + .08 * math.sin(s * 1.7)) * (1 - .55 * min(max((s - 23.6) / 4, 0), 1)) for s in body]      # it sinks where the light comes out
    loft([[(s, w, .16) for s, w in zip(body, side)], [(s, w * .52, h * .88) for s, w, h in zip(body, side, swell)], [(s, 0, h) for s, h in zip(body, swell)]], FLESH, True)
    # the head: broad shoulders that point back, two flats to each half, and a split with light in it
    k = thin([0, .16, .34, .54, .74, .9, 1])
    mix = lambda a, b, bow: [np.array(a) + (np.array(b) - np.array(a)) * t + np.array([0, bow * math.sin(math.pi * t), 0]) for t in k]
    edge, crest, lip = mix((23.6, 5.3, .02), (40.4, .07, .02), .42), mix((27.0, 2.95, 1.0), (39.6, .20, .16), .10), mix((27.4, 1.0, .68), (39.4, .10, .14), -.08)
    loft([edge, crest, lip], PLATE, True)
    loft([lip, mix((27.6, .86, .02), (39.3, .06, .0), -.08)], PLATE, True, (0, -1, .4), (.10, .42))
    tongue = thin([23.6, 25.0, 26.4, 27.8, 30.0, 33.0, 36.4, 39.3])
    wide = along([(23.6, .02), (25.0, .30), (26.4, .72), (27.8, 1.0), (30.0, .80), (33.0, .56), (39.3, .12)], tongue)
    tall = along([(23.6, .60), (25.0, .74), (26.4, .72), (27.8, .46), (30.0, .24), (33.0, .18), (39.3, .06)], tongue)
    loft([[(s, w, max(h - .2 * min(w, 1), .04)) for s, w, h in zip(tongue, wide, tall)], [(s, 0, h) for s, h in zip(tongue, tall)]], EMBER, True)
    for tri in ([(23.6, 5.3, .02), (25.7, 3.3, .30), (27.0, 2.95, 1.0), (27.0, 2.95, 1.0)], [(25.7, 3.3, .30), (25.8, 1.75, .66), (27.0, 2.95, 1.0), (27.0, 2.95, 1.0)],
                [(25.8, 1.75, .66), (27.4, 1.0, .68), (27.0, 2.95, 1.0), (27.0, 2.95, 1.0)]):
        both(tri, (-.6, 0, .8), PLATE, [(0, 0), (0, .5), (.12, .5), (.12, .5)], True)
    # four horns round the heart, as on his helmet: two that sweep back over the hand, two that lean into the blow
    claw([(2.1, .5), (2.5, 3.0), (1.5, 5.5), (-1.9, 7.8)], 1.22, .92, 7, mirror=True)
    claw([(6.9, 1.9), (6.4, 4.0), (7.7, 6.0), (11.4, 7.3)], 1.12, .84, 7, mirror=True)
    # hooks on the rails, no two alike
    for s, way, size in ((11.2, 1, 1.35), (12.4, -1, 1.05), (17.2, -1, .8), (18.6, 1, .95), (22.0, -1, .7)):
        f = along(rim, [s])[0]
        claw([(s - .7, way * (f - .6)), (s + .1, way * (f + .55 * size)), (s + 1.3 * size, way * (f + 1.25 * size)), (s + 3.0 * size, way * (f + 1.75 * size))], .98 * size, .56 * size, 3, power=.95)
    # the cage: black claws from either side close over the heart like fingers
    if not sw.far:
        for s, side_, lean, reach in ((2.6, 1, 1.5, -.35), (4.5, 1, 1.5, -.1), (3.4, -1, 1.5, .2), (5.3, -1, 1.4, .1)):
            claw([(s - .2, side_ * 2.75, .55), (s + lean * .2, side_ * 2.0, 1.34), (s + lean * .65, side_ * 1.0, 1.66), (s + lean, reach, 1.62)], .60, .40, 4, lying=True, power=.7)
    heart(4.5, 0, 2.7, 1.78, 1.38)
    turned([(.2, .85, .8), (.8, 1.5, 1.1), (2.2, 1.85, 1.2), (3.0, 1.35, .9)], HORN, 8, 0, math.pi / 8)
    turned([(-8.4, .60, .56), (-6.6, .74, .66), (-4.2, .80, .70), (-1.8, .76, .68), (.4, .90, .78)], CORD, 8)
    turned([(-12.6, .02, .02), (-10.2, .92, .72), (-9.5, .55, .5), (-9.0, .98, .84), (-8.2, .66, .6)], HORN, 4)


# B's lines, all along s
FRONT = [(1.6, 1.7), (3.2, 2.7), (4.8, 2.9), (6.0, 3.1), (7.6, 3.4), (12.0, 3.95), (18.0, 4.2), (24.0, 4.75), (29.0, 5.75), (32.6, 6.05), (35.6, 5.35), (38.4, 3.75), (40.4, 2.35)]
BOW = [(1.6, 1.1), (3.2, 1.8), (4.8, 1.9), (6.0, 1.8), (7.6, 1.62), (12.0, 1.62), (20.2, 1.85), (26.0, 2.15), (31.0, 2.45), (36.0, 2.5), (40.4, 2.3)]
BACK = [(1.6, -1.1), (3.2, -1.8), (4.8, -1.9), (6.0, -1.85), (7.6, -1.7), (12.0, -1.6), (20.2, -1.15), (26.0, -.25), (31.0, 1.75), (36.0, 2.3), (40.4, 2.28)]
SPINE = [(1.6, -1.7), (3.2, -2.7), (4.8, -2.85), (6.0, -2.95), (7.6, -3.05), (14.6, -3.15), (23.0, -2.75), (30.0, -1.55), (35.0, .05), (38.4, 1.35), (40.4, 2.25)]
NICKS = ((14.9, .55), (22.6, .85), (27.4, .45))


def ribcage():
    """B: the sword is a chest. A backbone with thorns, ribs over an open wound, and where the breastbone would be one great ground edge."""
    at = [1.6, 3.2, 4.8, 6.0, 7.6, 9.6, 12.0, 14.5, 14.9, 15.5, 18.0, 20.2, 22.0, 22.6, 23.4, 25.6, 27.0, 27.4, 27.9, 30.0, 32.6, 34.6, 36.4, 38.4, 40.4]
    at = [s for s in at if not sw.far or s in (1.6, 3.2, 6.0, 12.0, 18.0, 23.4, 27.9, 32.6, 36.4, 40.4)]
    front, bow, back, spine = (along(line, at) for line in (FRONT, BOW, BACK, SPINE))
    ground = [b + (f - b) * .66 for f, b in zip(front, bow)]
    front = [f - sum(d for n, d in NICKS if abs(n - s) < .01) for s, f in zip(at, front)]
    high = along([(1.6, .5), (3.2, .95), (6.0, 1.0), (7.6, 1.0), (12.0, 1.02), (28.4, .86), (36.0, .55), (40.4, .05)], at)
    # fewer steps behind the ground edge, where nothing is notched
    calm = [i for i, s in enumerate(at) if s not in (14.5, 14.9, 22.0, 22.6, 27.0, 27.4)]
    ground, high = (np.interp(at, [at[i] for i in calm], [line[i] for i in calm]) for line in (ground, high))
    loft([[(s, f, .02) for s, f in zip(at, front)], [(s, g, h * .66) for s, g, h in zip(at, ground, high)]], EDGE)
    loft([[(at[i], ground[i], high[i] * .66) for i in calm], [(at[i], bow[i] + (ground[i] - bow[i]) * .45, high[i]) for i in calm], [(at[i], bow[i], high[i] * .74) for i in calm]], PLATE)
    loft([[(at[i], back[i], high[i] * .74) for i in calm], [(at[i], spine[i] * .55 + back[i] * .45, high[i] * 1.12) for i in calm], [(at[i], spine[i], .02) for i in calm]], PLATE)
    # the wound: the flesh lies deep and swells between the ribs
    deep = [i for i in calm if at[i] <= 36.5]
    loft([[(at[i], bow[i], high[i] * .74) for i in deep], [(at[i], bow[i] - .14, .05) for i in deep]], PLATE, out=(0, -1, .4), seen=(.10, .42))
    loft([[(at[i], back[i], high[i] * .74) for i in deep], [(at[i], back[i] + .14, .05) for i in deep]], PLATE, out=(0, 1, .4), seen=(-.10, -.42))
    loft([[(at[i], bow[i] + .12, .15) for i in deep], [(at[i], (bow[i] + back[i]) / 2, max(.52 * high[i], .16)) for i in deep], [(at[i], back[i] - .12, .15) for i in deep]], FLESH)
    # ribs: rooted in the backbone, bent over the wound and on into the edge plate; each a little shorter than the last
    for n, s in enumerate((8.4, 11.5, 14.9, 17.9, 21.3, 24.2) if not sw.far else (8.4, 14.9, 21.3)):
        a, b, c = along(BACK, [s])[0], along(BOW, [s + 2.6])[0], 1 - .055 * n
        claw([(s - .9, a - 1.2, .75), (s - .2, a + .1, 1.36 * c + .1), (s + .9, a + (b - a) * .62, 1.62 * c), (s + 2.7, b + .35, 1.26 * c), (s + 4.7, b + 1.0, .78 * c)],
             .86 * c, .50 * c, 5, BONE, power=.55, lying=True)
    # the backbone's thorns, each leaning into the blow; one is broken off
    for s, size in ((7.6, .85), (10.9, 1.3), (13.9, .55), (16.8, 1.5), (20.6, 1.05), (23.6, 1.25), (27.4, .75), (30.6, .55)):
        f = along(SPINE, [s])[0]
        claw([(s - .5, f + .9), (s - .3, f - .5 * size), (s + .35 * size, f - 1.3 * size), (s + 1.75 * size, f - 2.0 * size)], 1.15 * size, .66 * size, 3, power=1.05)
    # the guard: one great horn toward the enemy, one that sweeps back over the hand
    claw([(2.4, .5), (2.2, 3.4), (4.4, 6.2), (9.0, 8.2)], 1.3, .95, 7)
    claw([(7.0, 1.9), (6.9, 3.9), (8.6, 5.4), (11.6, 6.0)], .95, .72, 5)
    claw([(2.4, -.5), (2.6, -3.2), (.9, -5.8), (-2.9, -7.9)], 1.22, .92, 7)
    if not sw.far:
        for s, side_, lean, reach in ((2.6, 1, 1.5, -.35), (4.5, 1, 1.5, -.1), (3.4, -1, 1.5, .2), (5.3, -1, 1.4, .1)):
            claw([(s - .2, side_ * 2.75, .55), (s + lean * .2, side_ * 2.0, 1.34), (s + lean * .65, side_ * 1.0, 1.66), (s + lean, reach, 1.62)], .60, .40, 4, BONE, lying=True, power=.7)
    heart(4.5, 0, 2.7, 1.74, 1.36)
    turned([(.2, .85, .8), (.8, 1.5, 1.1), (2.2, 1.85, 1.2), (3.0, 1.35, .9)], HORN, 8, 0, math.pi / 8)
    turned([(-8.4, .62, .58), (-6.4, .80, .70), (-4.0, .74, .66), (-1.6, .82, .72), (.4, .90, .78)], CORD, 8)
    # the pommel: a fist of claws shut round an ember
    turned([(-9.1, .55, .5), (-8.7, .95, .85), (-8.1, .7, .64)], HORN, 8)
    turned([(-11.4, .05, .05), (-10.7, .62, .62), (-9.7, .66, .66), (-9.0, .05, .05)], HEART, 6)
    claw([(-8.8, .7), (-9.9, 1.3), (-11.3, 1.05), (-12.4, .12)], .46, .42, 4, mirror=True)
    claw([(-8.8, 0, .7), (-9.9, 0, 1.15), (-11.2, 0, .9), (-12.0, 0, .2)], .36, .30, 4 if not sw.far else 2, lying=True)


LOOKS = {"prisoner": prisoner, "ribcage": ribcage}


def shape(look, simple=False, thick=1.0):
    """Builds it and hands every facet to the shared kit, which knows how a weapon lies in the game's own frame."""
    sw.begin(sw.HANDLE, simple, 1.0)
    faces.clear()
    LOOKS[look]()
    fat = np.array([1, thick, thick])
    for p, out, _, _, seen in faces:
        at = p if seen is None else seen
        u, v = (at[:, 0] - LOW_S) * PX, (at[:, 1] + MID_F) * PX
        if simple:
            u, v = u / SMALL, v / SMALL + SMALL_Y
        q = p * fat
        sw.quad(q, q, np.stack([u, v], 1) / 4, q.mean(0) - out)


# ------------------------------------------------------------------------------------------------------- the painting
def seen_from_the_side(over=2):
    """For every texel: how high the topmost part lies there, which way it faces, what it is made of, and where on its part it is."""
    w, h = WIDE * over, int(STRIP * PX) * over
    high, facing = np.full((h, w), -9.0), np.zeros((h, w, 3))
    made, param = np.full((h, w), -1), np.zeros((h, w, 2))
    for p, out, material, uv, borrowed in faces:
        if borrowed is not None:
            continue
        q = np.stack([(p[:, 0] - LOW_S) * PX * over, (p[:, 1] + MID_F) * PX * over, p[:, 2]], 1)
        n = np.cross(p[1] - p[0], p[2] - p[0])
        n = n if np.linalg.norm(n) > 1e-9 else np.cross(p[2] - p[0], p[3] - p[0])
        n = n / (np.linalg.norm(n) + 1e-12)
        n = n if n @ out >= 0 else -n
        if n[2] <= 0.02:
            continue
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = q[list(tri)]
            size = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if abs(size) < 1e-9:
                continue
            x0, y0 = np.maximum(np.floor(np.min([a, b, c], 0)[:2]).astype(int) - 1, 0)
            x1, y1 = np.minimum(np.ceil(np.max([a, b, c], 0)[:2]).astype(int) + 2, (w, h))
            gy, gx = np.mgrid[y0:y1, x0:x1] + .5
            wb = ((gx - a[0]) * (c[1] - a[1]) - (gy - a[1]) * (c[0] - a[0])) / size
            wc = ((b[0] - a[0]) * (gy - a[1]) - (b[1] - a[1]) * (gx - a[0])) / size
            wa = 1 - wb - wc
            z = wa * a[2] + wb * b[2] + wc * c[2]
            hit = (wa >= -1e-4) & (wb >= -1e-4) & (wc >= -1e-4) & (z > high[y0:y1, x0:x1])
            high[y0:y1, x0:x1][hit] = z[hit]
            facing[y0:y1, x0:x1][hit] = n
            made[y0:y1, x0:x1][hit] = material
            param[y0:y1, x0:x1][hit] = (wa[..., None] * uv[tri[0]] + wb[..., None] * uv[tri[1]] + wc[..., None] * uv[tri[2]])[hit]
    return high, facing, made, np.clip(param, 0, 1)


def blur(a, r):
    """A soft average over about r texels, three boxes one after another."""
    for axis in (0, 1):
        for _ in range(3):
            pad = [(0, 0)] * a.ndim
            pad[axis] = (r + 1, r)
            c = np.cumsum(np.pad(a, pad, mode="edge"), axis)
            a = (np.take(c, range(2 * r + 1, c.shape[axis]), axis) - np.take(c, range(c.shape[axis] - 2 * r - 1), axis)) / (2 * r + 1)
    return a


def noise(shape, cell, rng, stretch=1.0):
    """Smooth lumps about so many texels wide, stretch times as long."""
    h, w = shape
    gh, gw = int(h / cell) + 3, int(w / (cell * stretch)) + 3
    grid = rng.random((gh, gw))
    y, x = np.mgrid[0:h, 0:w]
    y, x = y / cell, x / (cell * stretch)
    i, j = y.astype(int), x.astype(int)
    a, b = y - i, x - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    return (grid[i, j] * (1 - a) + grid[i + 1, j] * a) * (1 - b) + (grid[i, j + 1] * (1 - a) + grid[i + 1, j + 1] * a) * b


IRON = [sw.rgb(c) for c in ("#07080d", "#10131c", "#1b202d", "#2a3242", "#3d485b", "#5a6a7e", "#8a9fae", "#d2e4e8")]
STEEL = [sw.rgb(c) for c in ("#1c222c", "#3a4452", "#5f6d7c", "#8b9aa6", "#b9c6cc", "#e6eef0", "#ffffff")]
MEAT = [sw.rgb(c) for c in ("#0e0207", "#26040d", "#4a0715", "#760d1e", "#a41a28", "#d03a36", "#f08a6a")]
FIRE = [sw.rgb(c) for c in ("#2e030c", "#6e0a18", "#b8161c", "#e83c1a", "#ff7a22", "#ffb650", "#ffeab8")]
SINEW = [sw.rgb(c) for c in ("#12050a", "#2c0a14", "#4e1220", "#74202c", "#9c3a3e", "#c86a5e")]
IVORY = [sw.rgb(c) for c in ("#120c12", "#2a2128", "#4a3d42", "#75655f", "#a3917f", "#cfbfa4", "#f2e8d0")]


def warmth(look, s, f, made):
    """How hot the body is there, 0 to 1: the heart most, then less and less down the blade; the split in A's head lights up once more."""
    base = np.exp(-np.clip(s - 5.0, 0, None) / (11.0 if look == "prisoner" else 13.0))
    if look == "prisoner":
        base = np.maximum(base, .55 * np.exp(-((s - 27.8) / 2.6) ** 2))
        base = np.where(made == EMBER, .30 + .55 * np.exp(-np.clip(s - 27, 0, None) / 6), base)
    return base


def vessels(look, s, f):
    """How deep inside a blood vessel a point lies, 0 at its wall and 1 in its middle: one great one that winds down from the heart, and branches."""
    rng, lines = np.random.default_rng(17), []
    if look == "prisoner":
        middle, half, end = lambda q: .42 * math.sin(q * .62 + .6) * math.exp(-q * .015), along([(5.0, 1.9), (9.2, 1.75), (13.6, 1.45), (18.8, 1.22), (23.4, 1.4), (28, 1.6)], range(5, 29)), 27.0
    else:
        middle, half, end = lambda q: float(np.mean([along(BOW, [q])[0], along(BACK, [q])[0]])) + .30 * math.sin(q * .7) * max(0, 1 - q / 40), None, 36.0
    trunk = [(q, middle(q)) for q in np.arange(4.6, end, .5)]
    lines.append((trunk, .36, .10, 1.0))
    q, way = 6.2, 1
    while q < end - 4:
        reach = 1.75 if look == "prisoner" else .56 * (along(BOW, [q])[0] - along(BACK, [q])[0])
        far_, long = rng.uniform(.55, 1.0) * reach, rng.uniform(4.0, 8.5)
        at = lambda k, side: (q + long * k, middle(q + long * k) + way * side + .16 * rng.normal())
        lines.append(([(q, middle(q)), at(.14, far_ * .55), at(.40, far_), at(.68, far_ * .80), at(1.0, far_ * .95)], rng.uniform(.13, .22), .03, .62))
        k = rng.uniform(.3, .55)
        lines.append(([at(k, far_ * .9), at(k + .16, far_ * .35), at(k + .42, far_ * .30)], .10, .03, .42))
        q, way = q + rng.uniform(1.1, 3.0), way if rng.random() < .25 else -way
    out = np.full(s.shape, -9.0)
    for points, thick, last, full in lines:
        points = [sw.curve([(*p, 0.0) for p in points], k)[0][:2] for k in np.linspace(0, 1, 14)] if len(points) < 6 else points
        for i, (a, b) in enumerate(zip(points, points[1:])):
            (s0, f0), (s1, f1) = a, b
            k = np.clip(((s - s0) * (s1 - s0) + (f - f0) * (f1 - f0)) / ((s1 - s0) ** 2 + (f1 - f0) ** 2 + 1e-9), 0, 1)
            d = np.hypot(s - s0 - k * (s1 - s0), f - f0 - k * (f1 - f0))
            r = thick + (last - thick) * (i + k) / (len(points) - 1)
            out = np.maximum(out, np.where(d < r, full, 1) * (1 - d / r))
    return out


def paint(look, awake=False):
    """The picture, its light at rest and its light after a few blows."""
    over = 2
    high, facing, made, param = seen_from_the_side(over)
    rng = np.random.default_rng(66)
    h, w = high.shape
    y, x = np.mgrid[0:h, 0:w] + .5
    s, f = x / (PX * over) + LOW_S, y / (PX * over) - MID_F
    there = made >= 0
    ground = np.where(there, high, blur(np.where(there, high, 0.0), 6))
    # the painted light comes from the point of the blade and from its leading edge; hollows are dark, crests worn bright
    light = facing @ (np.array([.34, .42, .84]) / np.linalg.norm([.34, .42, .84]))
    hollow, crest = np.clip(blur(ground, 14) - ground, 0, 1), np.clip(ground - blur(ground, 4), 0, 1)
    slope = np.stack(np.gradient(blur(ground, 1)), -1)
    sharp = np.clip(np.abs(np.gradient(facing[..., 1], axis=0)) + np.abs(np.gradient(facing[..., 0], axis=1)) + .6 * np.abs(np.gradient(facing[..., 2], axis=0)), 0, 1)
    sharp = blur(sharp, 1)
    long, lump, fine = noise((h, w), 5, rng, 16), noise((h, w), 46, rng, 1.6), noise((h, w), 2.4, rng, 1)
    heat = warmth(look, s, f, made)
    colour, glow, wake = np.zeros((h, w, 3)), np.zeros((h, w, 3)), np.zeros((h, w, 3))
    # flesh and plate have grown into each other: along the wound the flesh creeps up over the plate's rim
    creep = blur((made == FLESH).astype(float), 11) + .34 * (noise((h, w), 9, rng, 1.6) - .5) + .16 * (fine - .5)
    grown = (made == PLATE) & (creep > .36)
    made = np.where(grown, FLESH, made)

    def put(where, value):
        colour[where] = value[where]

    # black plate: grown in long layers, like horn; a red edge where the flesh shines on it
    k, t = param[..., 0], param[..., 1]
    shell = (s * .27 - np.abs(f) * .16 + .22 * lump) % 1                # each plate slides out from under the one before it
    value = .10 + .46 * light ** 2 + .16 * (long - .5) + .10 * (lump - .5) - .75 * hollow + 1.0 * crest + .55 * sharp * (light > .4) - .22 * (shell < .05) + .22 * np.clip(1 - (shell - .05) / .10, 0, 1) * (shell >= .05) - .10 * np.clip((shell - .7) / .3, 0, 1)
    plate = sw.ramp(IRON, value, 40)
    near_flesh = blur(np.where((made == FLESH) | (made == HEART) | (made == EMBER), heat, 0.0), 9)
    plate = plate + near_flesh[..., None] * np.array([120, 18, 14]) * (.35 + .65 * light)[..., None]
    put(made == PLATE, plate)
    rings = np.abs(((k * 11 + .6 * lump) % 1) - .5) * 2
    value = .08 + .44 * light ** 2 + .30 * k ** 2 + .14 * (long - .5) - .6 * hollow + .8 * crest + .5 * sharp * (light > .4) - .12 * (rings < .10)
    put(made == HORN, sw.ramp(IRON, value, 40) + near_flesh[..., None] * np.array([110, 16, 12]))
    # the ground edge: pale, with the marks of the stone across it
    stone = noise((h, w), 1.6, rng, .25)
    value = .30 + .55 * (1 - t) ** 1.4 + .16 * (light - .5) + .13 * (stone - .5) + .08 * (long - .5) - .10 * (np.abs(t - .93) < .07)
    put(made == EDGE, sw.ramp(STEEL, value, 40))
    # ribs
    value = .20 + .66 * light ** 2 + .22 * (long - .5) + .12 * (fine - .5) - .4 * hollow + .9 * crest + .45 * sharp - .26 * np.clip(1 - k * 4, 0, 1)      # dark where they root
    put(made == BONE, sw.ramp(IVORY, value * (.80 + .2 * np.sin(np.pi * k)), 40) + near_flesh[..., None] * np.array([90, 14, 8]))

    # flesh: long strands that draw together, wet along the top, and the vessels with the light in them
    blood = np.where(grown, np.minimum(vessels(look, s, f), -.9), vessels(look, s, f))
    inside = np.clip(blood, 0, 1)
    if look == "prisoner":
        run, middle = np.abs(f) * 5.4 - s * .55, 1 - np.clip(np.abs(f) / 1.9, 0, 1)
    else:
        run, middle = f * 5.0 - s * .75, np.sin(np.pi * np.clip(t, 0, 1))
    strand = .5 + .5 * np.sin(run * 1.7 + 6.5 * noise((h, w), 26, rng, 3.5))
    thread = .5 + .5 * np.sin(run * 5.2 + 9 * noise((h, w), 14, rng, 6))
    value = .13 + .22 * heat + .24 * middle + .24 * (strand - .5) + .11 * (thread - .5) - .5 * hollow - .16 * ((blood > -.8) & (blood < 0))
    wet = np.clip(strand - .84, 0, 1) * 6 * (thread > .5) * (.3 + middle)
    flesh = sw.ramp(MEAT, value, 40) + (wet * 34)[..., None]
    vessel = sw.ramp(FIRE, .16 + (.20 + .52 * heat) * inside ** .6 + .10 * (fine - .5), 40)
    put(made == FLESH, np.where((blood > 0)[..., None], vessel, flesh))
    near = np.clip(1 + blood * .30, 0, 1) ** 2                             # what shines through round them
    lit = heat * (.30 * middle + .34 * near + .12 * (strand - .5)) + (blood > 0) * (.16 + .62 * heat) * inside ** .5
    shine = sw.ramp(FIRE, .20 + .80 * lit, 40) * np.clip(.04 + .74 * lit, 0, .7)[..., None]
    glow[made == FLESH] = shine[made == FLESH]
    strong = np.clip(.16 + heat * (.45 * middle + .42 * near) + (blood > 0) * (.34 + .5 * heat) * inside ** .4 + .10 * (strand - .5), 0, 1.1)
    wake[made == FLESH] = (sw.ramp(FIRE, .22 + .80 * strong, 40) * np.clip(.12 + .92 * strong, 0, 1)[..., None])[made == FLESH]

    # the heart: dark muscle in strands wound round it, light in the seams between them, and one wet spot where the sky shines on it
    wound = .5 + .5 * np.sin(k * 15 + np.sin(t * 2 * np.pi) * 2.2 + 4.2 * lump)
    fibre = .5 + .5 * np.sin(k * 62 + np.sin(t * 2 * np.pi) * 9 + 10 * lump)
    seam = np.clip(1 - np.abs(wound - .5) * 5.0, 0, 1) ** 1.2 * (.60 + .40 * noise((h, w), 8, rng, 1))
    value = .20 + .34 * light ** 2 + .22 * wound + .13 * (fibre - .5) + .06 * (fine - .5)
    wetness = np.clip((light - .93) / .07, 0, 1) * (fibre > .35)
    muscle = sw.ramp(MEAT, value, 40) + (wetness * 58)[..., None]
    put(made == HEART, muscle * (1 - seam)[..., None] + sw.ramp(FIRE, .42 + .46 * seam, 40) * seam[..., None])
    glow[made == HEART] = (sw.ramp(FIRE, .22 + .62 * seam, 40) * (.13 + .62 * seam)[..., None])[made == HEART]
    wake[made == HEART] = (sw.ramp(FIRE, .34 + .16 * wound + .48 * seam, 40) * (.50 + .50 * seam)[..., None])[made == HEART]
    ripple = noise((h, w), 10, rng, 3)
    slit = np.clip(.62 * heat + .42 * (1 - np.clip(np.abs(f) / .75, 0, 1)) ** 1.5 + .34 * (ripple - .5), 0, 1)
    put(made == EMBER, sw.ramp(FIRE, .06 + .66 * slit, 40))
    glow[made == EMBER] = (sw.ramp(FIRE, .12 + .70 * slit, 40) * (.10 + .46 * slit)[..., None])[made == EMBER]
    wake[made == EMBER] = (sw.ramp(FIRE, .30 + .66 * slit, 40) * (.55 + .45 * slit)[..., None])[made == EMBER]

    # cord: raw sinew wound round the grip
    turn = (s * 1.15 + f * .55) % 1
    value = .10 + .52 * np.sin(np.pi * turn) ** .8 * (.45 + .55 * light) + .16 * (fine - .5) + .10 * (noise((h, w), 3, rng, 5) - .5)
    put(made == CORD, sw.ramp(SINEW, value, 40))

    # a hair of light in the cracks of the plates near the heart, only once it is awake
    crack = np.clip(1 - np.abs(noise((h, w), 26, rng, 1.3) - .5) * 34, 0, 1) * np.clip(heat * 1.7 * np.exp(-np.clip(np.abs(f) - 2, 0, None) / 1.6) - .25, 0, 1) * ((made == PLATE) | (made == HORN))
    wake += (crack * .75)[..., None] * FIRE[2]
    colour = np.where((crack > .35)[..., None], colour * .62, colour)
    colour *= (1 + .07 * (fine - .5))[..., None]

    # half the size, then the colour of every edge carried outward, so that no gap shows at the rim
    def shrink(a):
        weight = there.astype(float)
        for _ in range(over // 2):
            total = weight.reshape(h // 2, 2, w // 2, 2).sum((1, 3))
            a = (a * weight[..., None]).reshape(h // 2, 2, w // 2, 2, -1).sum((1, 3)) / np.maximum(total, 1e-6)[..., None]
        return a, total > 0

    out = []
    for a in (colour, glow, wake):
        a, solid = shrink(a)
        out.append(sheet(a, solid))
    return tuple(out)


def sheet(a, solid):
    a, solid = a.copy(), solid.copy()
    for _ in range(10):
        total, n = np.zeros_like(a), np.zeros(solid.shape)
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            total += np.roll(a * solid[..., None], (dy, dx), (0, 1))
            n += np.roll(solid, (dy, dx), (0, 1))
        grow = ~solid & (n > 0)
        a[grow] = (total / np.maximum(n, 1)[..., None])[grow]
        solid |= grow
    page = np.zeros((WIDE, WIDE, 3))
    page[:a.shape[0], :a.shape[1]] = a
    small = a[:a.shape[0] // SMALL * SMALL, :a.shape[1] // SMALL * SMALL]
    small = small.reshape(small.shape[0] // SMALL, SMALL, small.shape[1] // SMALL, SMALL, 3).mean((1, 3))
    page[SMALL_Y:SMALL_Y + small.shape[0], :small.shape[1]] = small
    return np.clip(page, 0, 255).astype(np.uint8)


# --------------------------------------------------------------------------------------------------------- the files
def mesh(light):
    out = []
    for rest, _, uv, _ in sw.quads:
        one = {"rest": [round(float(c), 3) for c in sw.world(rest).ravel()], "uv": [round(float(c), 2) for c in uv.ravel()]}
        x0, y0 = np.floor(uv.min(0) * 4).astype(int)
        x1, y1 = np.ceil(uv.max(0) * 4).astype(int) + 1
        if light[y0:y1, x0:x1].max() > 6:
            one["glow"] = True
        out.append(one)
    return out


def hold():
    third = sw.hold([0, -90, 55], [0, 4, .5], .72)
    first = sw.hold([0, -50, 62.35], [3.69, 1.14, -3.24], .45)
    return {"thirdperson_righthand": third, "thirdperson_lefthand": third, "firstperson_righthand": first, "firstperson_lefthand": first}


def write(look, into, awake=False):
    sw.DETAIL = 4
    shape(look)
    base, rest, wake = paint(look)
    glow = wake if awake else rest
    near = mesh(np.maximum(rest, wake))
    face, light = sw.icon(lambda thick=1.0: shape(look, thick=thick), base, glow, 1.12, 1.18)
    shape(look, simple=True)
    distant = mesh(np.maximum(rest, wake))
    home = pathlib.Path(into) / "assets/ascension_combat"
    for folder in ("textures/entity/weapon", "textures/item", "weapon_models", "models/item"):
        (home / folder).mkdir(parents=True, exist_ok=True)
    for name, a in ((f"{NAME}.png", base), (f"{NAME}_glow.png", glow)):
        Image.fromarray(a[:HIGH]).save(home / "textures/entity/weapon" / name, optimize=True)
    Image.fromarray(face).save(home / f"textures/item/{NAME}_icon.png", optimize=True)
    Image.fromarray(light).save(home / f"textures/item/{NAME}_icon_glow.png", optimize=True)
    where = f"ascension_combat:textures/entity/weapon/{NAME}"
    sw.write_json(home / f"weapon_models/{NAME}.json", {"texture": where + ".png", "glow_texture": where + "_glow.png", "texture_size": [WIDE // 4, HIGH // 4], "mesh": near, "far_mesh": distant}, True)
    sw.write_json(home / f"models/item/{NAME}_3d.json", {"parent": "minecraft:builtin/entity", "gui_light": "front", "textures": {"particle": f"ascension_combat:item/{NAME}_icon"}, "display": hold()})
    (pathlib.Path(into) / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 34, "description": "Darken Blade: " + look}}) + "\n", encoding="utf-8", newline="\n")
    print(f"{look}: {len(near)} facets, from far {len(distant)}")


def preview(folder):
    sw.DETAIL = 4
    for look in LOOKS:
        shape(look)
        base, rest, wake = paint(look)
        page = Image.new("RGB", (1500, 1130), (112, 116, 124))
        def lay(a, at):
            im = Image.fromarray(a)
            page.paste(im, at, im)
        sw.L, sw.F = np.array([1.0, 0, 0]), np.array([0, 1.0, 0])         # lying down, so that the whole of it fits
        lay(sw.picture(base, rest, 1480), (10, -480))
        lay(sw.picture(base, wake, 740, 0, 0, 1.0), (10, 230))
        lay(sw.picture(base, rest, 740, 0, .5, -.7), (750, 230))
        lay(sw.picture(base, None, 740), (10, 480))
        sw.L, sw.F = sw.DIAGONAL
        face, light = sw.icon(lambda thick=1.0: shape(look, thick=thick), base, rest, 1.12, 1.18)
        small = Image.fromarray(face)
        small.alpha_composite(Image.fromarray(light))
        page.paste((139, 139, 139), (780, 760, 1500, 1130))
        for size, at in ((256, (800, 790)), (96, (1080, 800)), (64, (1200, 800)), (32, (1290, 800))):
            im = small.resize((size, size), Image.NEAREST if size >= 64 else Image.BOX)
            page.paste(im, at, im)
        shape(look, simple=True)
        lay(sw.picture(base, rest, 150), (1330, 800))
        page.paste(Image.fromarray(base[:HIGH]).resize((740, 370)), (10, 950))
        page.save(pathlib.Path(folder) / f"blade-{look}.png")
        shape(look)
        print(look, len(sw.quads), "facets")


def main():
    args = sys.argv[1:]
    after = lambda key: args[args.index(key) + 1]
    if "--preview" in args:
        preview(after("--preview"))
    elif "--look" in args and "--into" in args:
        write(after("--look"), after("--into"), "--awake" in args)
    else:
        sys.exit(__doc__)


main()
