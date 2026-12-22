#!/usr/bin/env python3
"""Heartwood of Pallas as a smooth 3D bow: geometry, 128x128 textures and the 64x64 icon.

    python tools/generate-bow-model.py [--preview DIR]

Everything is swept along curves and painted by formula, so it is original and repeatable. The bow has two shapes with the same quads, at rest
and fully drawn, and the client moves between them (client/weapon/WeaponRenderer). Coordinates while building are (s, f, z): along the bow,
forward toward the target, and sideways. The 16x16 bow it replaces stays in the game as heartwood_of_pallas_classic, for comparison in a dev client.
"""
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
NAME = "heartwood_of_pallas"
SIZE = 128
RNG = np.random.default_rng(40)

# --- where things are painted: x, y, width, height ---
LIMB, GRIP, CORE, RIB = (0, 0, 128, 48), (0, 48, 48, 32), (48, 48, 32, 32), (80, 48, 48, 32)
CLAW, SHAFT, HEAD, STRING = (0, 80, 64, 24), (64, 80, 64, 8), (64, 88, 64, 16), (0, 104, 128, 4)

# --- the curves, (s, f): root to horn tip, then the same limb with the string drawn ---
REST = [(3.2, .3), (5.0, 1.5), (7.6, 1.9), (10.2, .7), (12.2, -1.7), (13.6, -3.7), (15.1, -4.3), (16.4, -3.3), (17.0, -1.9)]
DRAWN = [(3.2, .3), (4.9, 1.2), (7.3, .9), (9.6, -1.1), (11.1, -4.0), (12.0, -6.3), (13.3, -7.4), (14.8, -6.9), (15.7, -5.7)]
NOCK_T = .66                       # where on the limb the string sits
STRING_REST, STRING_DRAWN = -3.9, -12.6
ARROW_S = 2.0                      # the arrow goes through the core, just over the hand
PLATES = 9
ORIGIN = np.array([5.5, 12.5, 8.0])
L, F, Z = np.array([1, 1, 0]) / math.sqrt(2), np.array([-1, 1, 0]) / math.sqrt(2), np.array([0, 0, 1.0])

quads = []                         # (rest 4x3, drawn 4x3, uv 4x2, arrow?)
stout = 1.0                        # more than 1 thickens everything: the icon has to read in a slot of 16 pixels
far = False                        # building the simpler bow that is drawn from a distance


def curve(points, t):
    """Catmull-Rom through the points, and its unit tangent."""
    p = np.array(points, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    x = min(max(t, 0), 1) * (len(points) - 1)
    i = min(int(x), len(points) - 2)
    u = x - i
    a, b, c, d = p[i:i + 4]
    at = .5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3)
    go = .5 * ((c - a) + 2 * (2 * a - 5 * b + 4 * c - d) * u + 3 * (3 * b - a - 3 * c + d) * u * u)
    return at, go / np.linalg.norm(go)


def quad(rest, drawn, uv, centre, arrow=False):
    """Adds a face, turned so that it looks away from the middle of its part."""
    rest, drawn, uv = np.array(rest, float), np.array(drawn, float), np.array(uv, float)
    n = np.cross(rest[1] - rest[0], rest[2] - rest[0])
    if np.linalg.norm(n) < 1e-9:
        n = np.cross(rest[2] - rest[0], rest[3] - rest[0])
    # (s, f, z) is left-handed next to the item's x, y, z only if L x F points at -z; it points at +z, so the sign holds
    if np.dot(n, rest.mean(0) - centre) < 0:
        rest, drawn, uv = rest[::-1], drawn[::-1], uv[::-1]
    quads.append((rest, drawn, uv, arrow))


def tube(rings, region, sides, turn=0.0, arrow=False, mirror=False):
    """rings: (u, rest centre, rest normal, drawn centre, drawn normal, depth, width), centres and normals in (s, f)."""
    x, y, w, h = region
    flip = np.array([-1, 1, 1]) if mirror else np.ones(3)

    def ring(centre, normal, depth, width):
        out = []
        for j in range(sides + 1):
            a = 2 * math.pi * j / sides + turn
            out.append(np.array([*(centre + normal * depth * math.cos(a)), width * math.sin(a)]) * flip)
        return out

    rings = [(*r[:5], r[5] * stout, r[6] * stout) for r in rings]
    for a, b in zip(rings, rings[1:]):
        ra, rb, da, db = ring(a[1], a[2], a[5], a[6]), ring(b[1], b[2], b[5], b[6]), ring(a[3], a[4], a[5], a[6]), ring(b[3], b[4], b[5], b[6])
        centre = np.array([*((a[1] + b[1]) / 2), 0]) * flip
        for j in range(sides):
            ua, ub = x + .1 + a[0] * (w - .2), x + .1 + b[0] * (w - .2)
            va, vb = y + .1 + j / sides * (h - .2), y + .1 + (j + 1) / sides * (h - .2)
            quad([ra[j], ra[j + 1], rb[j + 1], rb[j]], [da[j], da[j + 1], db[j + 1], db[j]], [(ua, va), (ua, vb), (ub, vb), (ub, va)], centre, arrow)


def normal(tangent):
    return np.array([-tangent[1], tangent[0]])


def limb_ring(t, u, depth, width):
    (r, rt), (d, dt) = curve(REST, t), curve(DRAWN, t)
    return u, r, normal(rt), d, normal(dt), depth, width


def girth(t):
    body = .62 + .5 * math.sin(math.pi * min(t / .5, 1) * .5 + .5) - .55 * t
    return max(body * (1 - max(t - .6, 0) / .4) ** .8, .03)


def plate_edges():
    return [1 - (1 - i / PLATES) ** 1.12 for i in range(PLATES + 1)]


def limb(mirror):
    edges, rings = plate_edges(), []
    for a, b in zip(edges, edges[1:]):
        for k in (0, 1) if far else (0, .5, 1):                 # each plate flares, and the next one starts under its lip
            t = a + (b - a) * k
            g = girth(t) * (.86 + .26 * k)
            rings.append(limb_ring(t, t, g * .92, g))
    if far:
        rings = rings[::2] + rings[-1:]      # one step for each plate, and no lips
    tube(rings, LIMB, 4 if far else 6, mirror=mirror)
    # hooked claws: where on the limb, how long, how far they lean toward the tip, front or back
    for t, length, lean, side in ((.10, 3.0, .35, 1), (.27, 3.6, .75, 1), (.45, 2.6, 1.0, 1), (.36, 1.7, 1.0, -1)):
        (r, rt), (d, dt) = curve(REST, t), curve(DRAWN, t)
        out = []
        steps = 2 if far else 6
        for i in range(steps + 1):
            k = i / steps
            along, away = length * lean * k + length * .45 * k * k, side * (girth(t) * .5 + length * .62 * math.sin(k * 1.9))
            slope = np.array([length * lean + length * .9 * k, side * length * .62 * 1.9 * math.cos(k * 1.9)])
            slope /= np.linalg.norm(slope)
            thick = .44 * (1 - k) ** .75 * (length / 3) ** .5 + .015

            def place(base, tan):
                nor = normal(tan)
                direction = tan * slope[0] + nor * slope[1]
                return base + tan * along + nor * away, normal(direction)
            (rc, rn), (dc, dn) = place(r, rt), place(d, dt)
            out.append((k, rc, rn, dc, dn, thick * 1.15, thick * .8))
        tube(out, CLAW, 3 if far else 4, mirror=mirror)


def fixed(points, region, sides, depth, width, steps, turn=0.0):
    rings = []
    if far:
        sides, steps = 4, max(steps // 2, 2)
    for i in range(steps + 1):
        k = i / steps
        c, t = curve(points, k)
        rings.append((k, c, normal(t), c, normal(t), depth(k), width(k)))
    tube(rings, region, sides, turn)


def build(simple=False, thick=1.0):
    global far, stout
    far, stout = simple, thick
    quads.clear()
    limb(False)
    limb(True)
    swell = lambda k: .72 + .16 * math.sin(math.pi * k)
    fixed([(-3.3, .25), (-2.2, .0), (-1.0, .0), (.5, .2)], GRIP, 8, lambda k: swell(k) * 1.05, lambda k: swell(k) * .82, 8)
    # two ribs open round the core, one before it and one behind
    for way in (1, -1):
        fixed([(.2, .2), (.9, .3 + 1.25 * way), (2.0, .3 + 1.75 * way), (3.0, .3 + 1.25 * way), (3.7, .5)], RIB, 6,
              lambda k: .36 + .3 * abs(2 * k - 1) ** 2, lambda k: .5 + .3 * abs(2 * k - 1) ** 2, 10)
    # the core: a cut stone
    x, y, w, h = CORE
    mid = np.array([ARROW_S, .3, 0])
    levels = [(-1.3, .0), (-.75, .8), (.75, .8), (1.3, .0)]
    for (s0, r0), (s1, r1) in zip(levels, levels[1:]):
        for j in range(8):
            a, b = 2 * math.pi * j / 8, 2 * math.pi * (j + 1) / 8
            p = [mid + np.array([s, r * math.cos(q), r * math.sin(q)]) for s, r, q in ((s0, r0, a), (s0, r0, b), (s1, r1, b), (s1, r1, a))]
            v0, v1 = y + 1 + (s0 + 1.3) / 2.6 * (h - 2), y + 1 + (s1 + 1.3) / 2.6 * (h - 2)
            u0, u1 = x + 1 + (j % 4) / 4 * (w - 2), x + 1 + (j % 4 + 1) / 4 * (w - 2)
            quad(p, p, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], mid)
    # the string: straight at rest, a V to the arrow when drawn
    nr, nd = curve(REST, NOCK_T)[0], curve(DRAWN, NOCK_T)[0]
    x, y, w, h = STRING
    for sign in (1, -1):
        ends = [(np.array([sign * nr[0], nr[1]]), np.array([ARROW_S, STRING_REST])), (np.array([sign * nd[0], nd[1]]), np.array([ARROW_S, STRING_DRAWN]))]
        shapes = []
        for a, b in ends:
            t = (b - a) / np.linalg.norm(b - a)
            n = normal(t)
            shapes.append([[np.array([*(c + n * .1 * stout * math.cos(q)), .1 * math.sin(q)]) for q in (math.pi / 4 + math.pi / 2 * j for j in range(5))] for c in (a, b)])
        for j in range(4):
            r, d = shapes
            quad([r[0][j], r[0][j + 1], r[1][j + 1], r[1][j]], [d[0][j], d[0][j + 1], d[1][j + 1], d[1][j]],
                 [(x + .5, y + j + .1), (x + .5, y + j + .9), (x + w - .5, y + j + .9), (x + w - .5, y + j + .1)], np.array([*(sum(ends[0]) / 2), 0]))
    # the arrow: a thorn, there only while the string is drawn
    slide = STRING_REST - STRING_DRAWN
    def bolt(rows, region, sides):
        rings = []
        for u, f, r in rows:
            c = np.array([ARROW_S, STRING_DRAWN + f])
            n = np.array([1.0, 0.0])
            rings.append((u, c + [0, slide], n, c, n, r, r))
        tube(rings, region, sides, math.pi / 4, arrow=True)
    bolt([(0, -.3, .16), (1, 13.6, .14)], SHAFT, 4)
    bolt([(0, 13.0, .14), (.25, 13.7, .5), (.6, 15.2, .27), (1, 17.2, .01)], HEAD, 4)
    for back, length in () if far else ((13.4, 1.7), (12.2, 1.3), (11.0, 1.0)):   # barbs, swept back
        for a in range(4):
            q = math.pi / 2 * a
            d = np.array([math.cos(q), 0, math.sin(q)])
            side = np.array([-math.sin(q), 0, math.cos(q)]) * .1
            base = np.array([ARROW_S, STRING_DRAWN + back, 0])
            tip = base + d * length * .6 + [0, -length, 0]
            low = base + [0, -.6, 0]
            for face in ([base + side, tip, tip, low + side], [base - side, tip, tip, low - side], [base + side, base - side, tip, tip]):
                x, y, w, h = CLAW
                quad([p + [0, slide, 0] for p in face], face, [(x + 6, y + 2), (x + w - 2, y + 9), (x + w - 2, y + 9), (x + 6, y + 20)],
                     base + [0, slide, 0] - d * 3, True)


# --- paint ---
def rgb(code):
    return np.array([int(code[i:i + 2], 16) for i in (1, 3, 5)], float)


CHITIN = [rgb(c) for c in ("#0e0714", "#1c1024", "#2c1a40", "#3d2459", "#4a2a6a", "#6a3ca6", "#8a50e0", "#b98cf6")]
VIOLET = [rgb(c) for c in ("#4a2a8a", "#7a44dc", "#a878f8", "#d0b0ff", "#f6ecff")]
BLOOD = [rgb(c) for c in ("#22060f", "#4a0a22", "#86123c", "#c42a62", "#f07aa8")]
MAGENTA = [rgb(c) for c in ("#5a1450", "#a02c84", "#e050b0", "#ff9cdc", "#ffe4f6")]


def ramp(colours, value, steps=14):
    """Clean steps rather than a photo's smooth blend: fine enough for a curve, still drawn."""
    value = np.round(np.clip(value, 0, 1) * steps) / steps * (len(colours) - 1)
    i = np.minimum(value.astype(int), len(colours) - 2)
    table = np.array(colours)
    return table[i] + (table[i + 1] - table[i]) * (value - i)[..., None]


def paint():
    base, glow, ready = (np.zeros((SIZE, SIZE, 3)) for _ in range(3))

    def area(region):
        x, y, w, h = region
        v, u = np.mgrid[0:h, 0:w]
        return (slice(y, y + h), slice(x, x + w)), (u + .5) / w, (v + .5) / h

    def grain(shape, amount):
        n = RNG.random(shape)
        return (n + np.roll(n, 1, 1) + np.roll(n, 2, 1) - 1.5) * amount

    # limbs: overlapping plates, a pale lip on each, spots of light down both flanks, one vein through them
    at, u, v = area(LIMB)
    round_ = np.cos(2 * np.pi * v)                       # 1 at the front, -1 at the back
    flank = np.abs(np.sin(2 * np.pi * v))
    bent = np.clip(u - .012 * (1 - flank), 0, .9999)
    edges = np.array(plate_edges())
    k = np.clip(np.searchsorted(edges, bent, side="right") - 1, 0, PLATES - 1)
    inside = (bent - edges[k]) / (edges[k + 1] - edges[k])
    value = .10 + .34 * inside ** 1.3 + .16 * np.clip(round_, 0, 1) ** 4 + .05 * flank + grain(u.shape, .035)
    value = np.where(inside > .88, .74 + .14 * np.clip(round_, 0, 1), value)
    value = np.where(inside < .07, .02, value)
    value += .22 * np.clip((u - .72) / .28, 0, 1)        # the horn pales toward its point
    base[at] = ramp(CHITIN, value)
    side = np.where(v < .5, v - .25, v - .75) * 48       # texels from the middle of a flank
    long = (inside - .5) * (edges[k + 1] - edges[k]) * 128
    spot = 1 - np.sqrt((long / np.maximum(4.6 - 3.2 * u, 1.2)) ** 2 + (side / np.maximum(2.7 - 1.5 * u, 1.0)) ** 2)
    lit = spot > 0
    base[at] = np.where(lit[..., None], ramp(MAGENTA, .35 + .6 * spot), base[at])
    vein = np.exp(-((side - 1.6 * np.sin(u * 40)) / .8) ** 2) * (inside > .07)
    base[at] = np.where(((vein > .5) & ~lit)[..., None], ramp(MAGENTA, .12 + .1 * vein), base[at])
    glow[at] = ramp(MAGENTA, .2 + .7 * spot) * np.where(lit, .55, 0)[..., None]
    ready[at] = ramp(MAGENTA, .4 + .6 * np.maximum(spot, vein * .5)) * np.where(lit, .95, np.where(vein > .35, .6 * vein, 0))[..., None]

    # grip: a cord wound at a slant
    at, u, v = area(GRIP)
    wound = (u * 9 + v * 1.0) % 1
    base[at] = ramp(CHITIN, .10 + .30 * np.sin(np.pi * wound) + grain(u.shape, .04) + np.where(wound < .1, -.2, 0))

    # core: facets, brightest in the middle
    at, u, v = area(CORE)
    facet = np.abs((u * 4) % 1 - .5) * 2
    value = .8 - 1.3 * np.abs(v - .5) + .18 * (1 - facet) - .1 * ((u * 4).astype(int) % 2)
    base[at] = ramp(VIOLET, np.where(facet > .93, value + .25, value))
    glow[at] = base[at] * .16
    ready[at] = np.minimum(ramp(MAGENTA, value + .35) * .5 + ramp(VIOLET, value + .4) * .6, 255)

    # ribs: plain chitin with a lit inner line toward the core
    at, u, v = area(RIB)
    value = .16 + .3 * np.abs(np.cos(2 * np.pi * v)) + grain(u.shape, .04) + .25 * np.exp(-((v % .5 - .25) / .03) ** 2)
    base[at] = ramp(CHITIN, value)

    # claws: dark at the root, violet, and a bright point
    at, u, v = area(CLAW)
    base[at] = ramp(CHITIN, .12 + .62 * u ** 1.6 + .16 * np.abs(np.cos(4 * np.pi * v)) + grain(u.shape, .04))
    ready[at] = ramp(MAGENTA, u)  * (np.clip(u - .55, 0, 1) * 1.1)[..., None]

    at, u, v = area(SHAFT)
    base[at] = ramp(BLOOD, .2 + .3 * np.abs(np.sin(u * 60 + v * 6)) + .25 * u)
    ready[at] = ramp(BLOOD, .75 + 0 * u) * (.25 + .5 * u)[..., None]
    at, u, v = area(HEAD)
    base[at] = ramp(BLOOD, .3 + .5 * u + .2 * np.abs(np.cos(4 * np.pi * v)))
    glow[at] = ramp(BLOOD, .8 + 0 * u) * .25
    ready[at] = ramp(MAGENTA, .5 + .5 * u) * .8
    at, u, v = area(STRING)
    base[at] = ramp(VIOLET, .55 + .08 * np.sin(u * 200) + 0 * v)
    glow[at] = rgb("#8a50e0") * .35
    ready[at] = rgb("#d0a0ff") * .7
    return [np.clip(a, 0, 255).astype(np.uint8) for a in (base, glow, ready)]


# --- a small picture maker, for the icon and for looking at the work without the game ---
def world(points):
    return ORIGIN + points[:, :1] * L + points[:, 1:2] * F + points[:, 2:3] * Z


def picture(texture, light, size, drawn=0.0, yaw=0.0, pitch=0.0, arrow=False, lit=None):
    ss = size * 4
    faces = [(world(r + (d - r) * drawn), uv) for r, d, uv, is_arrow in quads if arrow or not is_arrow]
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    turn = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    faces = [((p - 8) @ turn.T, uv) for p, uv in faces]
    everything = np.vstack([p for p, _ in faces])
    low, high = everything[:, :2].min(0), everything[:, :2].max(0)
    scale = ss * .97 / (high - low).max()
    out, depth = np.zeros((ss, ss, 4)), np.full((ss, ss), -1e9)
    for p, uv in faces:
        q = np.empty((4, 3))
        q[:, 0] = (p[:, 0] - (low + high)[0] / 2) * scale + ss / 2
        q[:, 1] = ss / 2 - (p[:, 1] - (low + high)[1] / 2) * scale
        q[:, 2] = p[:, 2]
        n = np.cross(p[1] - p[0], p[2] - p[0])
        if np.linalg.norm(n) < 1e-9:
            n = np.cross(p[2] - p[0], p[3] - p[0])
        n = n / (np.linalg.norm(n) + 1e-12)
        shade = min(1.0, .5 + .6 * max(0, n @ np.array([-.35, .75, .56])) + .25 * max(0, n @ np.array([.3, .2, .93])))
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = q[list(tri)]
            area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if abs(area) < 1e-9:
                continue
            x0, y0 = np.maximum(np.floor(np.min([a, b, c], 0)[:2]).astype(int), 0)
            x1, y1 = np.minimum(np.ceil(np.max([a, b, c], 0)[:2]).astype(int) + 1, ss)
            if x1 <= x0 or y1 <= y0:
                continue
            gy, gx = np.mgrid[y0:y1, x0:x1] + .5
            wb = ((gx - a[0]) * (c[1] - a[1]) - (gy - a[1]) * (c[0] - a[0])) / area
            wc = ((b[0] - a[0]) * (gy - a[1]) - (b[1] - a[1]) * (gx - a[0])) / area
            wa = 1 - wb - wc
            z = wa * a[2] + wb * b[2] + wc * c[2]
            hit = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6) & (z > depth[y0:y1, x0:x1])
            t = wa[..., None] * uv[tri[0]] + wb[..., None] * uv[tri[1]] + wc[..., None] * uv[tri[2]]
            tx, ty = np.clip(t[..., 0].astype(int), 0, SIZE - 1), np.clip(t[..., 1].astype(int), 0, SIZE - 1)
            colour = texture[ty, tx] * shade + (light[ty, tx].astype(float) if light is not None else 0)
            if lit == "only":
                colour = light[ty, tx].astype(float)
            out[y0:y1, x0:x1][hit] = np.concatenate([np.clip(colour, 0, 255), np.full(hit.shape + (1,), 255.0)], -1)[hit]
            depth[y0:y1, x0:x1][hit] = z[hit]
    small = out.reshape(size, 4, size, 4, 4).sum((1, 3))
    alpha = small[..., 3] / 255
    colour = small[..., :3] / np.maximum(alpha, 1)[..., None]
    return np.dstack([colour, np.where(alpha >= 5, 255, 0)]).astype(np.uint8)


def icon(base, glow):
    """The bow from the side at 64x64, hard-edged, with a dark outline so it reads in a slot."""
    build(thick=1.75)
    face, light = picture(base, None, 62), picture(base, glow, 62, lit="only")
    build()
    face, light = np.pad(face, ((1, 1), (1, 1), (0, 0))), np.pad(light, ((1, 1), (1, 1), (0, 0)))
    face[..., :3] = np.clip(face[..., :3] * 1.5 + 12, 0, 255)
    solid = face[..., 3] > 0
    near = np.zeros_like(solid)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        near |= np.roll(solid, (dy, dx), (0, 1))
    face[near & ~solid] = (14, 6, 22, 255)
    light[..., 3] = np.where(light[..., :3].max(-1) > 60, 255, 0)
    # the glow layer is drawn over the face, so it carries the lit colour whole
    light[..., :3] = np.clip(face[..., :3].astype(int) + light[..., :3], 0, 255)
    light[light[..., 3] == 0] = 0
    return face, light


def write_json(path, data, tight=False):
    path.write_text(json.dumps(data, separators=(",", ":")) if tight else json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def as_json(glow, ready):
    mesh = []
    for rest, drawn, uv, arrow in quads:
        r, d = world(rest), world(drawn)
        one = {"rest": [round(float(c), 3) for c in r.ravel()], "uv": [round(float(c), 2) for c in uv.ravel()]}
        if np.abs(r - d).max() > 1e-4:
            one["drawn"] = [round(float(c), 3) for c in d.ravel()]
        if arrow:
            one["arrow"] = True
        x0, y0 = np.floor(uv.min(0)).astype(int)
        x1, y1 = np.ceil(uv.max(0)).astype(int) + 1
        if np.maximum(glow, ready)[y0:y1, x0:x1].max() > 0:
            one["glow"] = True
        mesh.append(one)
    return mesh


def main():
    base, glow, ready = paint()
    if "--preview-far" in sys.argv:
        build(simple=True)
        Image.fromarray(picture(base, glow, 160)).save(pathlib.Path(sys.argv[-1]) / "bow-far.png")
    build()
    if "--preview" in sys.argv:
        out = pathlib.Path(sys.argv[sys.argv.index("--preview") + 1])
        views = [picture(base, glow, 420), picture(base, glow, 420, .6, arrow=True), picture(base, ready, 420, 1, arrow=True),
                 picture(base, glow, 420, 0, .9, .25), picture(base, ready, 420, 1, -1.0, .2, arrow=True), None]
        face, light = icon(base, glow)
        i = Image.fromarray(face)
        i.alpha_composite(Image.fromarray(light))
        sheet = Image.new("RGBA", (1260, 840), (139, 139, 139, 255))
        for n, view in enumerate(views[:5]):
            sheet.alpha_composite(Image.fromarray(view), (n % 3 * 420, n // 3 * 420))
        sheet.alpha_composite(i.resize((320, 320), 0), (860, 440))
        sheet.alpha_composite(i.resize((32, 32), Image.BOX), (1200, 450))
        sheet.save(out / "bow-preview.png")
    tex = ASSETS / "textures/entity/weapon"
    tex.mkdir(parents=True, exist_ok=True)
    for suffix, image in (("", base), ("_glow", glow), ("_ready_glow", ready)):
        Image.fromarray(image).save(tex / f"{NAME}{suffix}.png", optimize=True)
    face, light = icon(base, glow)
    Image.fromarray(face).save(ASSETS / f"textures/item/{NAME}_icon.png", optimize=True)
    Image.fromarray(light).save(ASSETS / f"textures/item/{NAME}_icon_glow.png", optimize=True)

    mesh = as_json(glow, ready)
    build(simple=True)
    far_mesh = as_json(glow, ready)
    point = lambda s, f: [round(float(c), 3) for c in world(np.array([[s, f, 0.0]]))[0]]
    where = f"ascension_combat:textures/entity/weapon/{NAME}"
    write_json(ASSETS / f"weapon_models/{NAME}.json", {"texture": where + ".png", "glow_texture": where + "_glow.png",
               "ready_glow_texture": where + "_ready_glow.png", "texture_size": [SIZE, SIZE],
               "grip": point(-2.3, 0), "string_rest": point(ARROW_S, STRING_REST), "string_drawn": point(ARROW_S, STRING_DRAWN),
               "mesh": mesh, "far_mesh": far_mesh}, True)

    item = "ascension_combat:item/" + NAME
    classic = [({}, "_classic"), ({"pulling": 1}, "_pulling_0"), ({"pulling": 1, "pull": .65}, "_pulling_1"), ({"pulling": 1, "pull": .9}, "_pulling_2"),
               ({"pulling": 1, "ascension_combat:hunt_ready": 1}, "_ready")]
    write_json(ASSETS / f"models/item/{NAME}.json", {
        "loader": "neoforge:separate_transforms", "gui_light": "front", "base": {"parent": item + "_3d"},
        "perspectives": {p: {"parent": item + "_icon"} for p in ("gui", "ground", "fixed")},
        "overrides": [{"predicate": {"ascension_combat:classic": 1, **when}, "model": item + then} for when, then in classic]})
    hold = lambda turn, move, size: {"rotation": turn, "translation": move, "scale": [size] * 3}
    write_json(ASSETS / f"models/item/{NAME}_3d.json", {
        "parent": "minecraft:builtin/entity", "gui_light": "front", "textures": {"particle": item + "_icon"},
        "display": {"thirdperson_righthand": hold([-80, 260, -40], [-1, -2, 2.5], .9), "thirdperson_lefthand": hold([-80, -280, 40], [-1, -2, 2.5], .9),
                    "firstperson_righthand": hold([0, -90, 25], [1.13, 3.2, 1.13], .68), "firstperson_lefthand": hold([0, 90, -25], [1.13, 3.2, 1.13], .68)}})
    write_json(ASSETS / f"models/item/{NAME}_icon.json", {
        "parent": "neoforge:item/default", "loader": "neoforge:item_layers", "textures": {"layer0": item + "_icon", "layer1": item + "_icon_glow"},
        "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}}})
    print(f"{NAME}: {len(mesh)} quads, {sum('glow' in m for m in mesh)} of them lit; from far {len(far_mesh)} and {sum('glow' in m for m in far_mesh)}")


main()
