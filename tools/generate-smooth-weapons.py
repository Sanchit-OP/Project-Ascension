#!/usr/bin/env python3
"""The legendaries as smooth 3D weapons: geometry, 128x128 textures and 64x64 icons, one section for each weapon.

    python tools/generate-smooth-weapons.py [names...] [--preview DIR]

Everything is swept along curves and painted by formula, so it is original and repeatable. tools/smooth_weapon.py holds what they share. A bow has
two shapes with the same quads, at rest and fully drawn, and the client moves between them (client/weapon/WeaponRenderer). The 16x16 item each one
replaces stays in the game as <name>_classic, for comparison in a dev client. The likenesses are in docs/technical/combat-art-reference.md.
"""
import json
import math
import sys

import numpy as np

import smooth_weapon as sw

# ================================================================ Heartwood of Pallas: Varus's living bow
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
def limb_ring(t, u, depth, width):
    (r, rt), (d, dt) = sw.curve(REST, t), sw.curve(DRAWN, t)
    return u, r, sw.normal(rt), d, sw.normal(dt), depth, width


def girth(t):
    body = .62 + .5 * math.sin(math.pi * min(t / .5, 1) * .5 + .5) - .55 * t
    return max(body * (1 - max(t - .6, 0) / .4) ** .8, .03)


def plate_edges():
    return [1 - (1 - i / PLATES) ** 1.12 for i in range(PLATES + 1)]


def limb(mirror):
    edges, rings = plate_edges(), []
    for a, b in zip(edges, edges[1:]):
        for k in (0, 1) if sw.far else (0, .5, 1):                 # each plate flares, and the next one starts under its lip
            t = a + (b - a) * k
            g = girth(t) * (.86 + .26 * k)
            rings.append(limb_ring(t, t, g * .92, g))
    if sw.far:
        rings = rings[::2] + rings[-1:]      # one step for each plate, and no lips
    sw.tube(rings, LIMB, 4 if sw.far else 6, mirror=mirror)
    # hooked claws: where on the limb, how long, how far they lean toward the tip, front or back
    for t, length, lean, side in ((.10, 3.0, .35, 1), (.27, 3.6, .75, 1), (.45, 2.6, 1.0, 1), (.36, 1.7, 1.0, -1)):
        (r, rt), (d, dt) = sw.curve(REST, t), sw.curve(DRAWN, t)
        out = []
        steps = 2 if sw.far else 6
        for i in range(steps + 1):
            k = i / steps
            along, away = length * lean * k + length * .45 * k * k, side * (girth(t) * .5 + length * .62 * math.sin(k * 1.9))
            slope = np.array([length * lean + length * .9 * k, side * length * .62 * 1.9 * math.cos(k * 1.9)])
            slope /= np.linalg.norm(slope)
            thick = .44 * (1 - k) ** .75 * (length / 3) ** .5 + .015

            def place(base, tan):
                nor = sw.normal(tan)
                direction = tan * slope[0] + nor * slope[1]
                return base + tan * along + nor * away, sw.normal(direction)
            (rc, rn), (dc, dn) = place(r, rt), place(d, dt)
            out.append((k, rc, rn, dc, dn, thick * 1.15, thick * .8))
        sw.tube(out, CLAW, 3 if sw.far else 4, mirror=mirror)


def heartwood(simple=False, thick=1.0):
    sw.begin(sw.BOW, simple, thick)
    limb(False)
    limb(True)
    swell = lambda k: .72 + .16 * math.sin(math.pi * k)
    sw.fixed([(-3.3, .25), (-2.2, .0), (-1.0, .0), (.5, .2)], GRIP, 8, lambda k: swell(k) * 1.05, lambda k: swell(k) * .82, 8)
    # two ribs open round the core, one before it and one behind
    for way in (1, -1):
        sw.fixed([(.2, .2), (.9, .3 + 1.25 * way), (2.0, .3 + 1.75 * way), (3.0, .3 + 1.25 * way), (3.7, .5)], RIB, 6,
              lambda k: .36 + .3 * abs(2 * k - 1) ** 2, lambda k: .5 + .3 * abs(2 * k - 1) ** 2, 10)
    sw.stone((ARROW_S, .3), 1.3, .8, CORE)
    sw.string(sw.curve(REST, NOCK_T)[0], sw.curve(DRAWN, NOCK_T)[0], (ARROW_S, STRING_REST), (ARROW_S, STRING_DRAWN), STRING)
    slide = STRING_REST - STRING_DRAWN
    sw.bolt(ARROW_S, STRING_REST, STRING_DRAWN, [(0, -.3, .16), (1, 13.6, .14)], SHAFT)
    sw.bolt(ARROW_S, STRING_REST, STRING_DRAWN, [(0, 13.0, .14), (.25, 13.7, .5), (.6, 15.2, .27), (1, 17.2, .01)], HEAD)
    for back, length in () if sw.far else ((13.4, 1.7), (12.2, 1.3), (11.0, 1.0)):   # barbs, swept back
        for a in range(4):
            q = math.pi / 2 * a
            d = np.array([math.cos(q), 0, math.sin(q)])
            side = np.array([-math.sin(q), 0, math.cos(q)]) * .1
            base = np.array([ARROW_S, STRING_DRAWN + back, 0])
            tip = base + d * length * .6 + [0, -length, 0]
            low = base + [0, -.6, 0]
            for face in ([base + side, tip, tip, low + side], [base - side, tip, tip, low - side], [base + side, base - side, tip, tip]):
                x, y, w, h = CLAW
                sw.quad([p + [0, slide, 0] for p in face], face, [(x + 6, y + 2), (x + w - 2, y + 9), (x + w - 2, y + 9), (x + 6, y + 20)],
                     base + [0, slide, 0] - d * 3, True)


CHITIN = [sw.rgb(c) for c in ("#0e0714", "#1c1024", "#2c1a40", "#3d2459", "#4a2a6a", "#6a3ca6", "#8a50e0", "#b98cf6")]
VIOLET = [sw.rgb(c) for c in ("#4a2a8a", "#7a44dc", "#a878f8", "#d0b0ff", "#f6ecff")]
BLOOD = [sw.rgb(c) for c in ("#22060f", "#4a0a22", "#86123c", "#c42a62", "#f07aa8")]
MAGENTA = [sw.rgb(c) for c in ("#5a1450", "#a02c84", "#e050b0", "#ff9cdc", "#ffe4f6")]


def paint_heartwood():
    base, glow, ready = (np.zeros((sw.SIZE, sw.SIZE, 3)) for _ in range(3))

    # limbs: overlapping plates, a pale lip on each, spots of light down both flanks, one vein through them
    at, u, v = sw.area(LIMB)
    round_ = np.cos(2 * np.pi * v)                       # 1 at the front, -1 at the back
    flank = np.abs(np.sin(2 * np.pi * v))
    bent = np.clip(u - .012 * (1 - flank), 0, .9999)
    edges = np.array(plate_edges())
    k = np.clip(np.searchsorted(edges, bent, side="right") - 1, 0, PLATES - 1)
    inside = (bent - edges[k]) / (edges[k + 1] - edges[k])
    value = .10 + .34 * inside ** 1.3 + .16 * np.clip(round_, 0, 1) ** 4 + .05 * flank + sw.grain(u.shape, .035)
    value = np.where(inside > .88, .74 + .14 * np.clip(round_, 0, 1), value)
    value = np.where(inside < .07, .02, value)
    value += .22 * np.clip((u - .72) / .28, 0, 1)        # the horn pales toward its point
    base[at] = sw.ramp(CHITIN, value)
    side = np.where(v < .5, v - .25, v - .75) * 48       # texels from the middle of a flank
    long = (inside - .5) * (edges[k + 1] - edges[k]) * 128
    spot = 1 - np.sqrt((long / np.maximum(4.6 - 3.2 * u, 1.2)) ** 2 + (side / np.maximum(2.7 - 1.5 * u, 1.0)) ** 2)
    lit = spot > 0
    base[at] = np.where(lit[..., None], sw.ramp(MAGENTA, .35 + .6 * spot), base[at])
    vein = np.exp(-((side - 1.6 * np.sin(u * 40)) / .8) ** 2) * (inside > .07)
    base[at] = np.where(((vein > .5) & ~lit)[..., None], sw.ramp(MAGENTA, .12 + .1 * vein), base[at])
    glow[at] = sw.ramp(MAGENTA, .2 + .7 * spot) * np.where(lit, .55, 0)[..., None]
    ready[at] = sw.ramp(MAGENTA, .4 + .6 * np.maximum(spot, vein * .5)) * np.where(lit, .95, np.where(vein > .35, .6 * vein, 0))[..., None]

    # grip: a cord wound at a slant
    at, u, v = sw.area(GRIP)
    wound = (u * 9 + v * 1.0) % 1
    base[at] = sw.ramp(CHITIN, .10 + .30 * np.sin(np.pi * wound) + sw.grain(u.shape, .04) + np.where(wound < .1, -.2, 0))

    # core: facets, brightest in the middle
    at, u, v = sw.area(CORE)
    facet = np.abs((u * 4) % 1 - .5) * 2
    value = .8 - 1.3 * np.abs(v - .5) + .18 * (1 - facet) - .1 * ((u * 4).astype(int) % 2)
    base[at] = sw.ramp(VIOLET, np.where(facet > .93, value + .25, value))
    glow[at] = base[at] * .16
    ready[at] = np.minimum(sw.ramp(MAGENTA, value + .35) * .5 + sw.ramp(VIOLET, value + .4) * .6, 255)

    # ribs: plain chitin with a lit inner line toward the core
    at, u, v = sw.area(RIB)
    value = .16 + .3 * np.abs(np.cos(2 * np.pi * v)) + sw.grain(u.shape, .04) + .25 * np.exp(-((v % .5 - .25) / .03) ** 2)
    base[at] = sw.ramp(CHITIN, value)

    # claws: dark at the root, violet, and a bright point
    at, u, v = sw.area(CLAW)
    base[at] = sw.ramp(CHITIN, .12 + .62 * u ** 1.6 + .16 * np.abs(np.cos(4 * np.pi * v)) + sw.grain(u.shape, .04))
    ready[at] = sw.ramp(MAGENTA, u)  * (np.clip(u - .55, 0, 1) * 1.1)[..., None]

    at, u, v = sw.area(SHAFT)
    base[at] = sw.ramp(BLOOD, .2 + .3 * np.abs(np.sin(u * 60 + v * 6)) + .25 * u)
    ready[at] = sw.ramp(BLOOD, .75 + 0 * u) * (.25 + .5 * u)[..., None]
    at, u, v = sw.area(HEAD)
    base[at] = sw.ramp(BLOOD, .3 + .5 * u + .2 * np.abs(np.cos(4 * np.pi * v)))
    glow[at] = sw.ramp(BLOOD, .8 + 0 * u) * .25
    ready[at] = sw.ramp(MAGENTA, .5 + .5 * u) * .8
    at, u, v = sw.area(STRING)
    base[at] = sw.ramp(VIOLET, .55 + .08 * np.sin(u * 200) + 0 * v)
    glow[at] = sw.rgb("#8a50e0") * .35
    ready[at] = sw.rgb("#d0a0ff") * .7
    return [np.clip(a, 0, 255).astype(np.uint8) for a in (base, glow, ready)]




# ================================================================ Galeforce: a silver bow with limbs like swept wings
G_LIMB, G_FEATHER, G_RISER, G_GEM = (0, 0, 128, 40), (0, 40, 128, 24), (0, 64, 64, 24), (64, 64, 24, 24)
G_SHAFT, G_HEAD, G_STRING = (0, 90, 64, 8), (64, 90, 64, 12), (0, 104, 128, 4)
G_REST = [(3.4, .9), (5.6, 2.9), (8.6, 3.7), (11.6, 2.3), (13.8, -.6), (15.6, -4.0), (17.6, -7.4)]
G_DRAWN = [(3.4, .9), (5.4, 2.6), (8.1, 2.8), (10.7, .7), (12.3, -2.7), (13.4, -6.5), (14.8, -10.2)]
G_NOCK = .84
G_BACK, G_FULL = -4.1, -12.8
STEEL = [sw.rgb(c) for c in ("#3c4858", "#6a788c", "#94a2b6", "#b4c0d0", "#d6e0ea", "#f0f4fa", "#ffffff")]
NIGHT = [sw.rgb(c) for c in ("#080c18", "#101828", "#162030", "#22344e", "#345074", "#6a90b8")]
WIND = [sw.rgb(c) for c in ("#1a5a88", "#2c9cd0", "#62d0f4", "#a8ecff", "#e8fcff")]


def g_limb(mirror):
    rings = []
    steps = 6 if sw.far else 16
    for i in range(steps + 1):
        t = i / steps
        (r, rt), (d, dt) = sw.curve(G_REST, t), sw.curve(G_DRAWN, t)
        deep = (.75 + .75 * math.sin(math.pi * min(t * 1.35, 1)) ** .8) * (1 - t ** 3) + .02
        rings.append((t, r, sw.normal(rt), d, sw.normal(dt), deep, .5 * (1 - .75 * t)))
    sw.tube(rings, G_LIMB, 4, mirror=mirror)
    # three long feathers, one behind the other, swept toward the tip
    for t, length, lean in ((.10, 5.2, .55), (.29, 5.6, .80), (.48, 4.8, .97)):
        (r, rt), (d, dt) = sw.curve(G_REST, t), sw.curve(G_DRAWN, t)
        away = math.sqrt(1 - lean * lean) + .12
        out, steps = [], 2 if sw.far else 5
        for i in range(steps + 1):
            k = i / steps
            along, up = length * lean * k + .5 * k * k, .4 + length * away * k - 1.1 * k * k
            slope = np.array([length * lean + k, length * away - 2.2 * k])
            slope /= np.linalg.norm(slope)

            def place(base, tan):
                nor = sw.normal(tan)
                return base + tan * along + nor * up, sw.normal(tan * slope[0] + nor * slope[1])
            (rc, rn), (dc, dn) = place(r, rt), place(d, dt)
            wide = (.35 + .5 * math.sin(math.pi * min(k * 1.6 + .2, 1))) * (1 - k ** 2.5) + .015
            out.append((k, rc, rn, dc, dn, wide, .17 * (1 - k) + .02))
        sw.tube(out, G_FEATHER, 4, mirror=mirror)


def galeforce(simple=False, thick=1.0):
    sw.begin(sw.BOW, simple, thick)
    g_limb(False)
    g_limb(True)
    # the grip, then two blades that leave a gap for the arrow
    sw.fixed([(-3.6, .8), (-2.4, .1), (-1.0, .0), (.6, .3)], G_RISER, 8, lambda k: .78 + .1 * math.sin(math.pi * k), lambda k: .62, 7)
    for way in (1, -1):
        sw.fixed([(.2, .3), (1.0, .4 + 1.2 * way), (2.0, .4 + 1.5 * way), (3.0, .5 + 1.2 * way), (4.0, 1.2)], G_LIMB, 4,
                 lambda k: .34 + .34 * abs(2 * k - 1) ** 2, lambda k: .42 + .2 * abs(2 * k - 1) ** 2, 8)
    sw.stone((4.5, 1.9), 1.0, .72, G_GEM, 6)
    sw.stone((-4.5, 1.9), 1.0, .72, G_GEM, 6)
    sw.string(sw.curve(G_REST, G_NOCK)[0], sw.curve(G_DRAWN, G_NOCK)[0], (2.0, G_BACK), (2.0, G_FULL), G_STRING)
    sw.bolt(2.0, G_BACK, G_FULL, [(0, -.3, .15), (1, 14.0, .13)], G_SHAFT)
    sw.bolt(2.0, G_BACK, G_FULL, [(0, 13.6, .12), (.3, 14.2, .62), (1, 17.4, .01)], G_HEAD)
    if not sw.far:
        for turn in range(4):                       # its own four feathers
            a = math.pi / 2 * turn + math.pi / 4
            d = np.array([math.cos(a), 0, math.sin(a)])
            face = [np.array([2.0, G_FULL + back, 0]) + d * out for back, out in ((.4, .1), (.0, .75), (1.5, .75), (2.6, .1))]
            x, y, w, h = G_FEATHER
            sw.quad([p + [0, G_BACK - G_FULL, 0] for p in face], face, [(x + 4, y + 2), (x + 4, y + 10), (x + 60, y + 10), (x + 90, y + 2)],
                    np.array([2.0, G_BACK, 0]) - d * 3, True)


def paint_galeforce():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))

    def blade(region, inlay):
        """Polished steel: bright at both edges, a bevel line, and a darker hollow that the wind runs through."""
        at, u, v = sw.area(region)
        rise = np.abs((v * 2) % 1 - .5) * 2                  # 0 on the middle ridge, 1 at the front and back edges
        value = .50 + .20 * np.cos(rise * 5.2) + .10 * u + sw.grain(u.shape, .03)
        value = np.where(rise > .80, .97 - .3 * (1 - rise), value)
        value = np.where((rise > .72) & (rise <= .80), .22, value)
        slant = (u * 11 + rise * .9) % 1
        value -= np.where((slant < .05) & (rise < .72), .24, 0)
        base[at] = sw.ramp(STEEL, value)
        if inlay:
            hollow = rise < .26 - .12 * u
            base[at] = np.where(hollow[..., None], sw.ramp(NIGHT, .25 + .3 * u), base[at])
            flow = np.exp(-((rise - .10 - .05 * np.sin(u * 26)) / .055) ** 2) * hollow
            base[at] = np.where((flow > .4)[..., None], sw.ramp(WIND, .35 + .6 * flow), base[at])
            glow[at] = sw.ramp(WIND, .3 + .6 * flow) * np.where(flow > .4, .6, 0)[..., None]
        else:
            vein = np.exp(-(rise / .10) ** 2)
            base[at] = np.where((vein > .5)[..., None], sw.ramp(STEEL, .12 + .3 * u), base[at])

    blade(G_LIMB, True)
    blade(G_FEATHER, False)
    at, u, v = sw.area(G_RISER)
    bands = (u * 7 + v * .5) % 1
    base[at] = sw.ramp(NIGHT, .25 + .32 * np.sin(np.pi * bands) + sw.grain(u.shape, .04))
    trim = (u < .06) | (u > .94)
    base[at] = np.where(trim[..., None], sw.ramp(STEEL, .5 + .4 * np.abs(np.cos(2 * np.pi * v))), base[at])
    at, u, v = sw.area(G_GEM)
    facet = np.abs((u * 4) % 1 - .5) * 2
    base[at] = sw.ramp(WIND, .85 - 1.2 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2) + np.where(facet > .9, .2, 0))
    glow[at] = base[at] * .35
    at, u, v = sw.area(G_SHAFT)
    base[at] = sw.ramp(STEEL, .35 + .35 * np.abs(np.cos(2 * np.pi * v)))
    at, u, v = sw.area(G_HEAD)
    base[at] = sw.ramp(WIND, .35 + .6 * u)
    glow[at] = base[at] * .55
    at, u, v = sw.area(G_STRING)
    base[at] = sw.ramp(WIND, .72 + .08 * np.sin(u * 200))
    glow[at] = sw.rgb("#2c9cd0") * .3
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Divine Sunderer: a golden half-moon on a dark shaft
D_HEAD, D_HAFT, D_GOLD, D_GEM, D_WRAP = (0, 0, 128, 72), (0, 72, 128, 16), (0, 88, 64, 32), (64, 88, 32, 32), (96, 88, 32, 32)
GOLD = [sw.rgb(c) for c in ("#2a1806", "#5a380c", "#9a6a18", "#cc9226", "#e8b440", "#ffe080", "#fff8d8")]
EMERALD = [sw.rgb(c) for c in ("#04281a", "#0c5a38", "#1c8a4c", "#2ab060", "#74eaa8", "#dcffea")]
NAVY = [sw.rgb(c) for c in ("#0a0e20", "#141a34", "#1e2648", "#33406e", "#5868a0")]
D_EYE = 25.0                                          # where along the shaft the head is centred


def sunderer(simple=False, thick=1.0):
    sw.begin(sw.HANDLE, simple, thick)
    small = thick > 1                                 # the icon: a shorter shaft, so that the head fills the slot
    butt = -3.0 if small else -12.0
    line = lambda a, b, n=6: [(a + (b - a) * i / n, 0.0) for i in range(n + 1)]
    sw.fixed(line(butt, 32.0), D_HAFT, 8, lambda k: .68, lambda k: .62, 5)
    sw.fixed(line(-3.6, 4.4), D_WRAP, 8, lambda k: .82, lambda k: .76, 3)
    beads = [(butt, .95), (17.6, 1.05), (31.4, 1.0)] + ([] if small else [(5.0, .9), (-4.2, .9)])
    for at, r in beads:                               # turned gold rings
        sw.fixed(line(at - .8, at + .8), D_GOLD, 8, lambda k: r * (.72 + .42 * math.sin(math.pi * k)), lambda k: r * (.68 + .4 * math.sin(math.pi * k)), 4)
    sw.fixed(line(butt - 2.6, butt - .4), D_GOLD, 6, lambda k: .05 + .75 * k ** .7, lambda k: .05 + .7 * k ** .7, 3)
    sw.fixed(line(31.8, 37.0), D_GOLD, 6, lambda k: .8 * (1 - k) ** .8 + .02 + .35 * math.sin(math.pi * min(k * 2, 1)), lambda k: .5 * (1 - k) ** .8 + .02, 6)

    # the half-moon: a bevelled plate bent round the shaft's head, thick inside, sharp outside
    rings, steps = [], 10 if sw.far else 28
    for i in range(steps + 1):
        k = i / steps
        a = math.radians(-104 + 208 * k)
        c = np.array([D_EYE + 8.7 * math.sin(a), -.6 + 8.2 * math.cos(a)])
        n = np.array([math.sin(a), math.cos(a)])
        full = math.sin(math.pi * k)
        rings.append((k, c + n * 1.1 * full, n, c + n * 1.1 * full, n, .05 + 3.3 * full ** .75, .03 + .80 * full ** .5))
    sw.tube(rings, D_HEAD, 6)
    # what holds it: a stem at the middle and two curling arms
    sw.fixed([(D_EYE, .3), (D_EYE, 2.5), (D_EYE, 5.4)], D_GOLD, 6, lambda k: 1.5 - .5 * math.sin(math.pi * k), lambda k: .62, 4)
    for way in (1, -1):
        sw.fixed([(D_EYE + 2.2 * way, .2), (D_EYE + 4.6 * way, 1.5), (D_EYE + 5.6 * way, 3.6), (D_EYE + 4.6 * way, 5.8)], D_GOLD, 6,
                 lambda k: .62 - .2 * k, lambda k: .5 - .12 * k, 7)
        # and on the back, two short horns beside the hammer
        sw.fixed([(D_EYE + 1.8 * way, -.3), (D_EYE + 3.2 * way, -1.9), (D_EYE + 5.4 * way, -2.6)], D_GOLD, 5,
                 lambda k: .6 * (1 - k) ** .7 + .02, lambda k: .5 * (1 - k) ** .7 + .02, 5)
    sw.fixed([(D_EYE, -.3), (D_EYE, -1.8), (D_EYE, -3.0), (D_EYE, -4.4)], D_GOLD, 8, lambda k: 1.05 + .75 * k ** 2, lambda k: .8 + .6 * k ** 2, 4)
    sw.fixed([(D_EYE, -4.38), (D_EYE, -4.6)], D_GOLD, 8, lambda k: 1.8 * (1 - k) + .01, lambda k: 1.4 * (1 - k) + .01, 1)
    sw.fixed(line(D_EYE - 2.7, D_EYE + 2.7), D_GOLD, 8, lambda k: 1.25, lambda k: 1.0, 3)
    sw.stone((D_EYE, .0), 1.9, 1.32, D_GEM)


def paint_sunderer():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(D_HEAD)
    side = np.minimum(v, 1 - v) * 2                    # 0 at the cutting edge, 1 at the inner rim
    face = np.clip((side - 1 / 3) * 3, 0, 1)           # across the flat, from the bevel to the rim
    value = .52 + .10 * np.cos(u * 9) + .12 * (1 - face) + sw.grain(u.shape, .03)
    value = np.where(side < 1 / 3, .72 + .28 * (1 - side * 3) - .05 * ((u * 60).astype(int) % 2), value)   # ground bright
    value = np.where(np.abs(side - 1 / 3) < .022, .14, value)
    value = np.where(side > 2 / 3, .34, value)
    base[at] = sw.ramp(GOLD, value)
    flat = (side > .37) & (side < .655)
    swing = np.minimum(np.abs(face - .5 - .30 * np.sin(u * 4 * np.pi)), np.abs(face - .5 + .30 * np.sin(u * 4 * np.pi)))   # two bands that cross
    taper = np.sin(np.pi * u) ** .6
    inlay = flat & (swing < .15 * taper)
    rim = flat & (swing < .15 * taper + .07) & ~inlay
    base[at] = np.where(rim[..., None], sw.ramp(GOLD, .12 + 0 * u), base[at])
    base[at] = np.where(inlay[..., None], sw.ramp(EMERALD, .78 - swing * 3.0 + .1 * np.sin(u * 50)), base[at])
    glow[at] = sw.ramp(EMERALD, .7 - swing * 2) * np.where(inlay, .30, 0)[..., None]

    at, u, v = sw.area(D_HAFT)
    value = .30 + .22 * np.abs(np.cos(2 * np.pi * v)) + sw.grain(u.shape, .05) + .05 * np.sin(u * 90 + 9 * np.sin(v * 6))
    base[at] = sw.ramp(NAVY, value)
    thread = np.abs((u * 6 + v) % 1 - .5) < .035       # a gold thread winding up the shaft
    base[at] = np.where(thread[..., None], sw.ramp(GOLD, .55 + .2 * np.cos(2 * np.pi * v)), base[at])
    at, u, v = sw.area(D_GOLD)
    value = .50 + .26 * np.cos(2 * np.pi * (v * 2)) + .10 * np.sin(np.pi * u) + sw.grain(u.shape, .04)
    base[at] = sw.ramp(GOLD, np.where((u < .05) | (u > .95), .2, value))
    at, u, v = sw.area(D_WRAP)
    wound = (u * 8 + v) % 1
    base[at] = sw.ramp(NAVY, .12 + .5 * np.sin(np.pi * wound) + sw.grain(u.shape, .05) - np.where(wound < .12, .2, 0))
    at, u, v = sw.area(D_GEM)
    facet = np.abs((u * 4) % 1 - .5) * 2
    base[at] = sw.ramp(EMERALD, .86 - 1.1 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2) + np.where(facet > .92, .22, 0))
    glow[at] = base[at] * .35
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Mortal Reminder: a steel bow with saw teeth on a crossbow's frame
M_LIMB, M_TOOTH, M_FRAME, M_GOLD = (0, 0, 128, 48), (0, 48, 64, 16), (64, 48, 64, 32), (0, 64, 64, 16)
M_SHAFT, M_HEAD, M_STRING = (0, 82, 64, 8), (64, 82, 64, 16), (0, 104, 128, 4)
M_REST = [(3.0, .4), (5.2, 1.7), (8.2, 2.0), (11.0, .7), (13.4, -1.8), (15.2, -4.3), (16.2, -5.8)]
M_DRAWN = [(3.0, .4), (5.1, 1.4), (7.9, 1.1), (10.3, -1.0), (12.1, -4.2), (13.3, -7.2), (13.9, -8.9)]
M_NOCK = .93
M_BACK, M_FULL = -5.0, -12.6
IRON = [sw.rgb(c) for c in ("#1c1e26", "#343844", "#525866", "#747c8c", "#9aa2b2", "#c4cad6", "#f0f2f8")]
FRAME = [sw.rgb(c) for c in ("#17131f", "#2a2338", "#40364f", "#594c6c", "#786a8c", "#a296b4")]


def m_ring(t, more=1.0):
    (r, rt), (d, dt) = sw.curve(M_REST, t), sw.curve(M_DRAWN, t)
    return t, r, sw.normal(rt), d, sw.normal(dt), (1.02 - .62 * t) * more, (.86 - .5 * t) * more


def m_limb(mirror):
    steps = 6 if sw.far else 14
    sw.tube([m_ring(i / steps) for i in range(steps + 1)] + [(*m_ring(1)[:5], .02, .02)], M_LIMB, 4 if sw.far else 6, mirror=mirror)
    for t in (.09, .40, .68, .93):                    # gold bands
        rings = [(k, *m_ring(t + (k - .5) * .055, more)[1:]) for k, more in ((0, .9), (.2, 1.26), (.8, 1.26), (1, .9))]
        sw.tube(rings, M_GOLD, 4 if sw.far else 6, mirror=mirror)
    for i in range(7):                                # saw teeth along the front, all leaning toward the tip
        t = .16 + .115 * i
        if min(abs(t - b) for b in (.40, .68)) < .03:
            t += .035
        (r, rt), (d, dt) = sw.curve(M_REST, t), sw.curve(M_DRAWN, t)
        size, foot = 1.75 - .11 * i, (1.02 - .62 * t) * .7
        rings = []
        for k in (0, 1):
            along, up = size * .75 * k, foot + size * k
            rings.append((k, r + rt * along + sw.normal(rt) * up, rt, d + dt * along + sw.normal(dt) * up, dt, .62 * (1 - k) + .01, .26 * (1 - k) + .01))
        sw.tube(rings, M_TOOTH, 4, mirror=mirror)


def mortal_reminder(simple=False, thick=1.0):
    sw.begin(sw.BOW, simple, thick)
    m_limb(False)
    m_limb(True)
    sw.fixed([(-3.4, .5), (-2.2, .0), (-.8, .0), (.6, .1)], M_FRAME, 8, lambda k: .82 + .12 * math.sin(math.pi * k), lambda k: .68, 6)
    # the frame: a rail the bolt lies on, and an open brace over it
    sw.fixed([(1.0, -2.6), (1.05, 0.0), (1.05, 2.6), (1.0, 5.2)], M_FRAME, 4, lambda k: .5, lambda k: .62, 6, math.pi / 4)
    sw.fixed([(1.0, 4.7), (1.0, 5.6)], M_GOLD, 4, lambda k: .72, lambda k: .85, 2, math.pi / 4)
    sw.fixed([(1.0, -2.9), (1.0, -2.1)], M_GOLD, 4, lambda k: .66, lambda k: .8, 2, math.pi / 4)
    for way in (1, -1):
        sw.fixed([(1.0, .2 + 1.6 * way), (2.2, .2 + 1.9 * way), (3.2, .3 + 1.2 * way), (3.9, .9)], M_FRAME, 6, lambda k: .46, lambda k: .6, 6)
    sw.string(sw.curve(M_REST, M_NOCK)[0], sw.curve(M_DRAWN, M_NOCK)[0], (2.0, M_BACK), (2.0, M_FULL), M_STRING)
    sw.bolt(2.0, M_BACK, M_FULL, [(0, -.3, .2), (1, 13.4, .18)], M_SHAFT)
    sw.bolt(2.0, M_BACK, M_FULL, [(0, 13.0, .2), (.12, 12.7, .95), (.5, 14.8, .62), (1, 17.4, .01)], M_HEAD)


def paint_mortal_reminder():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(M_LIMB)
    front = np.cos(2 * np.pi * v)
    value = .46 + .20 * front + .10 * np.cos(4 * np.pi * v) + sw.grain(u.shape, .05)
    side = np.abs((v * 2) % 1 - .5) * 2               # 0 in the middle of a flank
    panel = (side < .42) & ((u * 7) % 1 > .10)
    edge = (side < .50) & ~panel & (side > .36)
    value = np.where(panel, .22 + .16 * ((u * 7) % 1) + .05 * front, value)
    value = np.where(edge, .78, value)
    base[at] = sw.ramp(IRON, value)
    rivet = panel & (np.hypot(((u * 7) % 1 - .55) * 18, side * 12) < 1.7)
    base[at] = np.where(rivet[..., None], sw.ramp(GOLD, .62), base[at])
    at, u, v = sw.area(M_TOOTH)
    base[at] = sw.ramp(IRON, .38 + .6 * u + .10 * np.cos(4 * np.pi * v))
    at, u, v = sw.area(M_FRAME)
    groove = np.abs((u * 6 + .5 * np.abs(v - .5)) % 1 - .5) < .07
    base[at] = sw.ramp(FRAME, .42 + .24 * np.cos(4 * np.pi * v) + sw.grain(u.shape, .05) - np.where(groove, .28, 0))
    at, u, v = sw.area(M_GOLD)
    base[at] = sw.ramp(GOLD, np.where((u < .12) | (u > .88), .18, .50 + .3 * np.cos(4 * np.pi * v) + sw.grain(u.shape, .04)))
    at, u, v = sw.area(M_SHAFT)
    base[at] = sw.ramp(FRAME, .35 + .3 * np.abs(np.cos(2 * np.pi * v)))
    at, u, v = sw.area(M_HEAD)
    base[at] = sw.ramp(IRON, .45 + .5 * u + .15 * np.cos(4 * np.pi * v))
    at, u, v = sw.area(M_STRING)
    base[at] = sw.ramp(IRON, .80 + .1 * np.sin(u * 200))
    return np.clip(base, 0, 255).astype(np.uint8), glow.astype(np.uint8), None


# ================================================================ straight blades: what the two swords share
def blade(rows, region, sides=6):
    """rows: (s, how far forward its middle lies, half width, half thickness). Edges front and back, flats between."""
    if sw.far:
        rows = rows[:1] + rows[1:-1][::2] + rows[-1:]
    low, high, n = rows[0][0], rows[-1][0], np.array([0.0, 1.0])
    sw.tube([((s - low) / (high - low), np.array([s, f]), n, np.array([s, f]), n, w, t) for s, f, w, t in rows], region, sides)


def shaft(a, b, region, depth, width, steps=5, sides=8):
    sw.fixed([(a + (b - a) * i / 4, 0.0) for i in range(5)], region, sides, depth, width, steps)


# ================================================================ Darken Blade: Aatrox's greatsword
K_BLADE, K_BARB, K_HILT, K_WRAP = (0, 0, 128, 72), (0, 72, 64, 24), (64, 72, 64, 24), (0, 96, 64, 24)
K_EYE = (64, 96, 32, 24)
DUSK = [sw.rgb(c) for c in ("#0f0f16", "#1d1d28", "#2e2e3a", "#40414f", "#55576a", "#7c7f96", "#b4b8cc")]
CRIMSON = [sw.rgb(c) for c in ("#2a0610", "#6a0e22", "#c0203a", "#ff5060", "#ffb0a8")]


def darken_blade(simple=False, thick=1.0):
    sw.begin(sw.HANDLE, simple, thick)
    blade([(3.6, 0, 2.3, .75), (5.0, 0, 3.0, .80), (9.0, .1, 3.2, .78), (14.0, .2, 3.4, .75), (19.0, .3, 3.7, .72), (24.0, .4, 4.1, .68), (28.0, .5, 4.5, .62),
           (30.5, .7, 4.3, .56), (33.5, 1.4, 3.1, .44), (36.0, 2.3, 1.7, .28), (38.4, 3.4, .03, .02)], K_BLADE)
    # hooked barbs down both edges, no two alike
    for s, side, size in ((7.0, 1, 2.2), (12.4, 1, 2.9), (18.2, 1, 2.4), (24.6, 1, 3.2), (9.6, -1, 2.6), (15.6, -1, 2.2), (21.4, -1, 3.1), (27.4, -1, 2.5)):
        edge = side * (2.7 + .055 * s)
        sw.fixed([(s - .9, edge - side * .5), (s - .3, edge + side * size * .40), (s + size * .55, edge + side * size * .72), (s + size * 1.25, edge + side * size * .74)],
                 K_BARB, 4, lambda k: 1.05 * (1 - k) ** .8 + .02, lambda k: .42 * (1 - k) + .02, 5)
    for way in (1, -1):                               # the guard: two horns that rise toward the blade, and two that fall
        sw.fixed([(2.7, .5 * way), (2.6, 2.6 * way), (3.6, 4.8 * way), (6.4, 6.3 * way)], K_HILT, 6, lambda k: 1.15 * (1 - k) ** .7 + .03, lambda k: .85 * (1 - k) ** .7 + .03, 7)
        sw.fixed([(2.2, .6 * way), (1.3, 2.0 * way), (-.4, 3.2 * way)], K_HILT, 5, lambda k: .6 * (1 - k) + .03, lambda k: .5 * (1 - k) + .03, 4)
    shaft(1.4, 4.4, K_HILT, lambda k: 1.5 - .3 * abs(2 * k - 1), lambda k: 1.05, 3)
    shaft(-6.0, 1.6, K_WRAP, lambda k: .68 + .14 * math.sin(math.pi * k), lambda k: .60 + .1 * math.sin(math.pi * k), 6)
    shaft(-9.6, -5.8, K_HILT, lambda k: .04 + 1.15 * math.sin(math.pi * k ** .55) ** .8 * (k > 0), lambda k: .04 + .9 * math.sin(math.pi * k ** .55) ** .8 * (k > 0), 6, 6)
    sw.stone((2.9, 0), 1.5, 1.22, K_EYE)


def paint_darken_blade():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(K_BLADE)
    side = np.minimum(np.abs(v * 2 % 1 - 0), 1 - v * 2 % 1) * 2    # 0 at either edge, 1 in the middle of a flat
    value = .34 + .10 * side + sw.grain(u.shape, .05)
    value = np.where(side < .34, .52 + .42 * (1 - side * 3) + .06 * np.sin(u * 120), value)
    value = np.where(np.abs(side - .35) < .03, .06, value)
    scale = np.abs(((u * 9 + side * .8) % 1) - .02) < .035
    value = np.where(scale & (side > .4), value - .2, value)
    base[at] = sw.ramp(DUSK, value)
    # the channel: wide at the guard, a thread at the point, with cracks that run from it to the edges
    wide = .30 * (1 - u) ** .6 + .05
    way = 1 - side + .05 * np.sin(u * 34) + .03 * np.sin(u * 91)
    heat = 1 - way / wide
    crack = (np.abs((u * 6.0 + .55 * side) % 1 - .5) < .018) & (side > .42)
    hot = heat > 0
    base[at] = np.where((np.abs(heat) < .25)[..., None] & ~hot[..., None], sw.ramp(DUSK, .03 + 0 * u), base[at])
    base[at] = np.where(hot[..., None], sw.ramp(CRIMSON, .30 + .75 * heat), base[at])
    base[at] = np.where((crack & ~hot)[..., None], sw.ramp(CRIMSON, .45 + 0 * u), base[at])
    glow[at] = sw.ramp(CRIMSON, .35 + .6 * heat) * np.where(hot, .45, np.where(crack, .30, 0))[..., None]
    at, u, v = sw.area(K_BARB)
    base[at] = sw.ramp(DUSK, .28 + .55 * u + .16 * np.cos(4 * np.pi * v) + sw.grain(u.shape, .04))
    at, u, v = sw.area(K_HILT)
    base[at] = sw.ramp(DUSK, .20 + .24 * np.abs(np.cos(2 * np.pi * v)) + .34 * u ** 2 + sw.grain(u.shape, .05) - np.where((u * 8) % 1 < .1, .14, 0))
    at, u, v = sw.area(K_WRAP)
    wound = (u * 9 + v) % 1
    base[at] = sw.ramp(CRIMSON, .04 + .30 * np.sin(np.pi * wound) + sw.grain(u.shape, .04))
    at, u, v = sw.area(K_EYE)
    base[at] = sw.ramp(CRIMSON, .92 - 1.3 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .5
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Wraithblade: Youmuu's ghostly longsword
W_BLADE, W_GOLD, W_WRAP, W_GEM = (0, 0, 128, 64), (0, 64, 64, 32), (64, 64, 64, 24), (0, 96, 32, 28)
PALE = [sw.rgb(c) for c in ("#4e5264", "#7c8296", "#a4aabc", "#c6ccda", "#e4e8f0", "#ffffff")]
BRONZE = [sw.rgb(c) for c in ("#26160a", "#523210", "#8c5c1c", "#c08a34", "#e6bc5c", "#fff0b4")]
GHOST = [sw.rgb(c) for c in ("#3a0a52", "#7a1ca0", "#c43ce0", "#f080ff", "#ffe0ff")]
PLUM = [sw.rgb(c) for c in ("#0e0716", "#1f1130", "#33204c", "#4c346c", "#6e5290")]


def wraithblade(simple=False, thick=1.0):
    sw.begin(sw.HANDLE, simple, thick)
    blade([(3.4, 0, 1.45, .46), (4.6, 0, 1.30, .46), (9.0, 0, 1.25, .44), (14.0, 0, 1.22, .42), (19.0, 0, 1.18, .39), (24.0, 0, 1.12, .35), (27.0, 0, .95, .30),
           (29.0, 0, .55, .20), (30.6, 0, .02, .02)], W_BLADE)
    for way in (1, -1):                               # the guard: a scroll each side that curls back at its end, and a leaf along the blade
        sw.fixed([(2.6, .7 * way), (2.3, 2.4 * way), (2.9, 4.1 * way), (4.5, 4.9 * way), (5.3, 4.0 * way), (4.6, 3.3 * way)], W_GOLD, 6,
                 lambda k: .72 - .5 * k, lambda k: .62 - .4 * k, 12)
        sw.fixed([(3.0, .9 * way), (4.6, 1.75 * way), (6.6, 1.55 * way)], W_GOLD, 5, lambda k: .5 * (1 - k) ** .8 + .02, lambda k: .55 * (1 - k) ** .8 + .02, 5)
        sw.fixed([(2.2, .7 * way), (1.2, 1.7 * way), (.2, 1.9 * way)], W_GOLD, 5, lambda k: .42 * (1 - k) + .02, lambda k: .42 * (1 - k) + .02, 4)
    shaft(1.4, 4.0, W_GOLD, lambda k: 1.05 + .25 * math.sin(math.pi * k), lambda k: .80 + .1 * math.sin(math.pi * k), 4)
    shaft(-3.6, 1.6, W_WRAP, lambda k: .58 + .10 * math.sin(math.pi * k), lambda k: .52 + .08 * math.sin(math.pi * k), 5)
    shaft(-5.8, -3.4, W_GOLD, lambda k: .06 + 1.0 * math.sin(math.pi * min(k * .92 + .02, 1)) ** .7, lambda k: .06 + .85 * math.sin(math.pi * min(k * .92 + .02, 1)) ** .7, 6)
    sw.stone((2.7, 0), 1.25, 1.12, W_GEM)


def paint_wraithblade():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(W_BLADE)
    side = np.minimum(v * 2 % 1, 1 - v * 2 % 1) * 2
    value = .52 + .12 * np.cos(u * 7 + side) + sw.grain(u.shape, .03)
    value = np.where(side < .34, .80 + .2 * (1 - side * 3), value)
    value = np.where(np.abs(side - .35) < .03, .22, value)
    hollow = (side > .72) & (u < .80)
    value = np.where(hollow, .16 + .2 * (side - .72) / .28 + .1 * u, value)
    base[at] = sw.ramp(PALE, value)
    # a ghost's breath in the hollow: petals of light, thinning toward the point
    petal = np.cos((u * 9 - .5) * 2 * np.pi) * .5 + .5
    lit = hollow & (side > .98 - .20 * petal * (1 - .7 * u))
    base[at] = np.where(lit[..., None], sw.ramp(GHOST, .45 + .4 * petal), base[at])
    glow[at] = sw.ramp(GHOST, .40 + .3 * petal) * np.where(lit, .6, 0)[..., None]
    at, u, v = sw.area(W_GOLD)
    base[at] = sw.ramp(BRONZE, .48 + .28 * np.cos(4 * np.pi * v) + .10 * np.sin(np.pi * u) + sw.grain(u.shape, .04) - np.where((u * 6) % 1 < .07, .18, 0))
    at, u, v = sw.area(W_WRAP)
    wound = np.minimum((u * 7 + v) % 1, (u * 7 - v) % 1)       # crossed cord
    base[at] = sw.ramp(PLUM, .14 + 1.1 * wound + sw.grain(u.shape, .04))
    at, u, v = sw.area(W_GEM)
    base[at] = sw.ramp(GHOST, .90 - 1.2 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .5
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Endless Hunger: a black sickle edged in gold, with a second hook below the hand
E_BLADE, E_GOLD, E_WRAP, E_GEM = (0, 0, 128, 60), (0, 60, 64, 32), (64, 60, 64, 24), (64, 84, 32, 28)
SOOT = [sw.rgb(c) for c in ("#08070b", "#131118", "#1f1c26", "#302b39", "#4a4356", "#786f88")]
HUNGER = [sw.rgb(c) for c in ("#4a0420", "#9a0e40", "#e82a68", "#ff78a0", "#ffe0ea")]


def endless_hunger(simple=False, thick=1.0):
    sw.begin(sw.HANDLE, simple, thick)
    sw.fixed([(3.0, .1), (6.4, -1.5), (11.0, -2.6), (16.2, -2.0), (20.8, .7), (24.0, 4.9), (25.0, 9.8), (24.0, 13.4)], E_BLADE, 6,
             lambda k: (1.05 + 1.35 * math.sin(math.pi * min(k * 1.15, 1)) ** .8) * (1 - k ** 4) + .02, lambda k: .50 * (1 - k ** 3) + .02, 20)
    sw.fixed([(-3.2, .0), (-5.6, .9), (-8.0, .5), (-9.6, -1.6), (-9.4, -4.4)], E_BLADE, 6,
             lambda k: (.60 + .62 * math.sin(math.pi * k)) * (1 - k ** 4) + .02, lambda k: .40 * (1 - k ** 3) + .02, 10)
    sw.fixed([(9.0, -4.4), (11.6, -5.6), (14.8, -5.7)], E_GOLD, 4, lambda k: .75 * (1 - k) ** .8 + .02, lambda k: .3 * (1 - k) + .02, 5)
    for way in (1, -1):
        sw.fixed([(2.6, .5 * way), (3.0, 1.9 * way), (4.6, 2.9 * way), (6.2, 2.5 * way)], E_GOLD, 5, lambda k: .62 * (1 - k) ** .7 + .02, lambda k: .55 * (1 - k) ** .7 + .02, 7)
    shaft(1.6, 3.8, E_GOLD, lambda k: 1.0 + .2 * math.sin(math.pi * k), lambda k: .78, 3)
    shaft(-3.0, 1.8, E_WRAP, lambda k: .60 + .10 * math.sin(math.pi * k), lambda k: .54 + .08 * math.sin(math.pi * k), 5)
    shaft(-3.9, -2.8, E_GOLD, lambda k: .82 + .15 * math.sin(math.pi * k), lambda k: .70 + .1 * math.sin(math.pi * k), 3)
    sw.stone((2.7, 0), 1.1, 1.05, E_GEM)


def paint_endless_hunger():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(E_BLADE)
    front = 1 - np.minimum(v, 1 - v) * 2              # 1 at the cutting edge, 0 along the back
    value = .30 + .16 * front + .10 * np.cos(u * 20 + front * 5) + sw.grain(u.shape, .05)
    base[at] = sw.ramp(SOOT, value)
    back = front < .20
    base[at] = np.where(back[..., None], sw.ramp(GOLD, .42 + .45 * (.20 - front) / .20), base[at])
    base[at] = np.where((np.abs(front - .215) < .022)[..., None], sw.ramp(SOOT, 0 * u), base[at])
    line = np.abs(front - .42 - .05 * np.sin(u * 30)) < .022      # a fine gold line, and hunger along the edge
    base[at] = np.where(line[..., None], sw.ramp(GOLD, .62 + 0 * u), base[at])
    bite = front - (.80 + .07 * np.sin(u * 46) + .04 * np.sin(u * 101))
    hot = bite > 0
    base[at] = np.where(hot[..., None], sw.ramp(HUNGER, .30 + 4.0 * bite), base[at])
    glow[at] = sw.ramp(HUNGER, .3 + 3.4 * bite) * np.where(hot, .5, 0)[..., None]
    at, u, v = sw.area(E_GOLD)
    base[at] = sw.ramp(GOLD, .46 + .26 * np.cos(4 * np.pi * v) + .12 * np.sin(np.pi * u) + sw.grain(u.shape, .04))
    at, u, v = sw.area(E_WRAP)
    wound = (u * 8 + v) % 1
    base[at] = sw.ramp(SOOT, .16 + .5 * np.sin(np.pi * wound) + sw.grain(u.shape, .05))
    at, u, v = sw.area(E_GEM)
    base[at] = sw.ramp(HUNGER, .92 - 1.3 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .45
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Ragefang: Guinsoo's blade, shaped like a flame
R_BLADE, R_TONGUE, R_GOLD, R_WRAP, R_GEM = (0, 0, 128, 64), (0, 64, 64, 24), (64, 64, 64, 32), (0, 88, 64, 24), (64, 96, 32, 28)
FLAME = [sw.rgb(c) for c in ("#5a1206", "#a82a0a", "#e85a14", "#f8922a", "#ffc84a", "#fff0a0", "#fffbe6")]
BARK = [sw.rgb(c) for c in ("#140a06", "#2a160c", "#432414", "#623820", "#8a5634")]


def ragefang(simple=False, thick=1.0):
    sw.begin(sw.HANDLE, simple, thick)
    sway = lambda s: 1.05 * math.sin((s - 3.4) * .46) * min((s - 3.4) / 5, 1)
    rows = []
    for i in range(23):
        k = i / 22
        s = 3.4 + 24.6 * k
        rows.append((s, sway(s), (1.35 + .85 * math.sin(math.pi * k ** .8) + .22 * math.sin(k * 22)) * (1 - k ** 5) + .02, .52 * (1 - k ** 3) + .02))
    blade(rows, R_BLADE)
    for s, side, size in ((6.2, 1, 3.0), (11.6, 1, 3.8), (17.4, 1, 3.2), (8.8, -1, 3.4), (14.6, -1, 3.9), (20.4, -1, 2.8)):   # tongues that lick up off both edges
        edge = sway(s) + side * 1.75
        sw.fixed([(s - 1.6, edge - side * .9), (s + .2, edge + side * .45), (s + size * .62, edge + side * .85), (s + size * 1.25, edge + side * .35)], R_TONGUE, 4,
                 lambda k: .95 * (1 - k) ** .8 + .02, lambda k: .36 * (1 - k) + .02, 6)
    for way in (1, -1):
        sw.fixed([(2.5, .5 * way), (2.2, 2.0 * way), (3.0, 3.5 * way), (5.0, 4.1 * way)], R_GOLD, 6, lambda k: .85 * (1 - k) ** .7 + .02, lambda k: .66 * (1 - k) ** .7 + .02, 7)
    shaft(1.4, 4.0, R_GOLD, lambda k: 1.15 + .2 * math.sin(math.pi * k), lambda k: .84, 3)
    shaft(-3.6, 1.6, R_WRAP, lambda k: .60 + .10 * math.sin(math.pi * k), lambda k: .54 + .08 * math.sin(math.pi * k), 5)
    shaft(-6.0, -3.4, R_GOLD, lambda k: .05 + .95 * math.sin(math.pi * k ** .6) ** .8 * (0 < k < 1), lambda k: .05 + .8 * math.sin(math.pi * k ** .6) ** .8 * (0 < k < 1), 6, 6)
    sw.stone((2.7, 0), 1.2, 1.1, R_GEM)


def paint_ragefang():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(R_BLADE)
    side = np.minimum(v * 2 % 1, 1 - v * 2 % 1) * 2
    lick = .10 * np.sin(u * 30 + 2 * side) + .06 * np.sin(u * 71)
    value = .80 - .55 * np.clip(side + lick, 0, 1) + sw.grain(u.shape, .03)      # yellow at the edges, red in the middle
    value = np.where(side < .30, .84 + .16 * (1 - side / .30), value)
    value = np.where(np.abs(side - .32) < .025, .28, value)
    base[at] = sw.ramp(FLAME, value)
    core = np.clip(1 - (1 - side) / (.20 + .10 * np.sin(u * 24) ** 2), 0, 1) * (u < .9)
    base[at] = np.where((core > .15)[..., None], sw.ramp(FLAME, .10 + .75 * core), base[at])
    glow[at] = sw.ramp(FLAME, .25 + .45 * core) * np.where(core > .15, .45, .12 * (side < .30))[..., None]
    at, u, v = sw.area(R_TONGUE)
    base[at] = sw.ramp(FLAME, .30 + .58 * u + .12 * np.cos(4 * np.pi * v) + sw.grain(u.shape, .03))
    glow[at] = base[at] * .15
    at, u, v = sw.area(R_GOLD)
    base[at] = sw.ramp(GOLD, .44 + .28 * np.cos(4 * np.pi * v) + .10 * np.sin(np.pi * u) + sw.grain(u.shape, .04))
    at, u, v = sw.area(R_WRAP)
    wound = (u * 8 + v) % 1
    base[at] = sw.ramp(BARK, .14 + .62 * np.sin(np.pi * wound) + sw.grain(u.shape, .05))
    at, u, v = sw.area(R_GEM)
    base[at] = sw.ramp(FLAME, .75 - 1.1 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .4
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ how each is held, and what it was before
BOW_HOLD = {"thirdperson_righthand": sw.hold([-80, 260, -40], [-1, -2, 2.5], .9), "thirdperson_lefthand": sw.hold([-80, -280, 40], [-1, -2, 2.5], .9),
            "firstperson_righthand": sw.hold([0, -90, 25], [1.13, 3.2, 1.13], .68), "firstperson_lefthand": sw.hold([0, 90, -25], [1.13, 3.2, 1.13], .68)}


# ================================================================ the three that were box models: they stand upright, and keep the holds fitted for those
UPRIGHT = np.array([8.0, 0.0, 8.0])                    # s is the old model's y


def old_hold(name, first=None):
    """How the box model was held (tools/generate-combat-models.py), which was fitted by eye with Sanchit; first: a new way in first person."""
    held = json.loads((sw.ASSETS / f"models/item/{name}_classic_3d.json").read_text(encoding="utf-8"))["display"]
    return held if first is None else {**held, "firstperson_righthand": first, "firstperson_lefthand": first}


# ================================================================ Veigo's Blade: Viego's spectral longsword
V_BLADE, V_GUARD, V_WRAP, V_GEM = (0, 0, 128, 64), (0, 64, 96, 24), (0, 88, 64, 24), (96, 64, 32, 28)
JADE = [sw.rgb(c) for c in ("#03211c", "#0a463a", "#1b7a64", "#38b490", "#78e6c2", "#dcfff2")]
MIST = [sw.rgb(c) for c in ("#0a6a62", "#1cc0a6", "#66f4d4", "#d4fff2")]


def veigos_blade(simple=False, thick=1.0):
    sw.begin(UPRIGHT, simple, thick, upright=True)
    blade([(16.6, 0, 1.05, .46), (17.6, 0, 1.45, .50), (19.0, 0, 1.38, .48), (25.0, 0, 1.30, .45), (31.0, 0, 1.24, .41), (36.5, 0, 1.14, .36), (39.8, 0, .92, .29),
           (42.2, 0, .50, .18), (44.0, 0, .02, .02)], V_BLADE)
    for way in (1, -1):
        # the small guard: horns that rise beside the blade
        sw.fixed([(16.2, .4 * way), (15.9, 1.7 * way), (16.6, 2.9 * way), (18.6, 3.3 * way), (20.2, 2.8 * way)], V_GUARD, 6,
                 lambda k: .62 * (1 - k) ** .7 + .02, lambda k: .58 * (1 - k) ** .7 + .02, 8)
        # the great guard: an arm to a crescent that opens outward, hooked at both ends
        sw.fixed([(8.6, .9 * way), (8.6, 2.4 * way), (8.6, 4.2 * way)], V_GUARD, 6, lambda k: .62 - .14 * k, lambda k: .55 - .1 * k, 3)
        sw.fixed([(11.4, 8.3 * way), (12.4, 7.4 * way), (12.0, 5.9 * way), (10.5, 4.7 * way), (8.6, 4.3 * way), (6.7, 4.7 * way), (5.2, 5.9 * way), (4.8, 7.4 * way), (5.8, 8.3 * way)], V_GUARD, 6,
                 lambda k: .04 + .78 * math.sin(math.pi * k) ** .8, lambda k: .04 + .60 * math.sin(math.pi * k) ** .8, 18)
        # thorns along the great guard's arms
        sw.fixed([(9.0, 2.1 * way), (10.1, 2.5 * way), (11.2, 2.3 * way)], V_GUARD, 5, lambda k: .36 * (1 - k) + .02, lambda k: .34 * (1 - k) + .02, 3)
        # the pommel's crescent: horns up toward the blade
        sw.fixed([(1.1, 0), (1.3, 1.2 * way), (2.7, 2.2 * way), (4.3, 2.1 * way), (5.2, 1.2 * way)], V_GUARD, 6, lambda k: .62 * (1 - k) ** .7 + .02, lambda k: .58 * (1 - k) ** .7 + .02, 8)
    shaft(15.4, 17.2, V_GUARD, lambda k: .85 + .35 * math.sin(math.pi * k), lambda k: .72 + .2 * math.sin(math.pi * k), 4)
    shaft(9.8, 15.7, V_WRAP, lambda k: .66 + .10 * math.sin(math.pi * k), lambda k: .60 + .08 * math.sin(math.pi * k), 6)
    shaft(7.0, 10.2, V_GUARD, lambda k: .60 + .95 * math.sin(math.pi * k) ** 1.4, lambda k: .60 + .35 * math.sin(math.pi * k), 6)
    shaft(3.0, 7.3, V_WRAP, lambda k: .52, lambda k: .48, 4)
    shaft(.5, 3.4, V_GUARD, lambda k: .06 + .70 * math.sin(math.pi * min(k + .06, 1)) ** .7, lambda k: .06 + .62 * math.sin(math.pi * min(k + .06, 1)) ** .7, 5)
    sw.stone((8.6, 0), 1.7, 1.22, V_GEM)
    sw.stone((4.9, 0), 1.2, .84, V_GEM)


def paint_veigos_blade():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(V_BLADE)
    side = np.minimum(v * 2 % 1, 1 - v * 2 % 1) * 2    # 0 at either edge, 1 in the middle of a flat
    value = .46 + .16 * side - .10 * u + .05 * np.sin(u * 23 + 5 * side) + sw.grain(u.shape, .03)
    value = np.where(side < .34, .80 + .20 * (1 - side * 3), value)
    value = np.where(np.abs(side - .355) < .03, .20, value)
    base[at] = sw.ramp(JADE, value)
    # the mist inside: a river down the middle, breaking into wisps that drift toward the edges
    river = .26 + .07 * np.sin(u * 31) + .05 * np.sin(u * 71 + 1)
    way = 1 - side
    wisp = (np.abs((u * 5.0 - .75 * way) % 1 - .5) < .05 * (1 - way)) & (way > .2) & (side > .42)
    heat = np.clip(1 - way / river, 0, 1)
    hot = way < river
    base[at] = np.where((~hot & (way < river + .07))[..., None], sw.ramp(JADE, .10 + 0 * u), base[at])
    base[at] = np.where(hot[..., None], sw.ramp(MIST, .30 + .75 * heat), base[at])
    base[at] = np.where((wisp & ~hot)[..., None], sw.ramp(MIST, .62 + 0 * u), base[at])
    glow[at] = sw.ramp(MIST, .30 + .6 * heat) * np.where(hot, .55, np.where(wisp, .40, np.where(side < .34, .20, .07)))[..., None]
    at, u, v = sw.area(V_GUARD)
    value = .34 + .30 * np.cos(4 * np.pi * v) + .22 * u + sw.grain(u.shape, .04) - np.where((u * 9) % 1 < .08, .16, 0)
    base[at] = sw.ramp(JADE, value)
    at, u, v = sw.area(V_WRAP)
    wound = (u * 8 + v) % 1
    base[at] = sw.ramp(JADE, .02 + .34 * np.sin(np.pi * wound) + sw.grain(u.shape, .04))
    at, u, v = sw.area(V_GEM)
    base[at] = sw.ramp(MIST, .98 - 1.2 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .55
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


# ================================================================ Darius's Axe: the Black Cleaver
A_HEAD, A_IRON, A_HAFT, A_WRAP = (0, 0, 128, 72), (0, 72, 64, 24), (64, 72, 64, 24), (0, 96, 64, 24)
A_RIVET = (64, 96, 32, 24)
BLACK = [sw.rgb(c) for c in ("#0b0c10", "#191b22", "#2a2d37", "#454a58", "#7a8294", "#bcc4d0", "#f4f8fc")]
OAK = [sw.rgb(c) for c in ("#160b06", "#321a0d", "#553019", "#7c4c2a", "#a87246", "#cf9c6c")]


def plate(rows, region):
    """A flat piece whose slices run along the haft. rows: (s, inner rim, outer rim, half thickness); the cutting edge is the outer one."""
    blade([(s, (a + b) / 2, abs(b - a) / 2, t) for s, a, b, t in rows], region)


def darius_axe(simple=False, thick=1.0):
    sw.begin(UPRIGHT, simple, thick, upright=True)
    low = 17.0 if thick > 1 else 0.6                    # the icon: a shorter haft, so that the head fills the slot
    shaft(low, 44.0, A_HAFT, lambda k: .80, lambda k: .74, 6)
    if low < 1:
        shaft(6.0, 16.0, A_WRAP, lambda k: .96 + .05 * math.sin(math.pi * k), lambda k: .90, 5)
        for s in (5.8, 16.2, 23.0):
            shaft(s - .5, s + .5, A_IRON, lambda k: .85 + .28 * math.sin(math.pi * k), lambda k: .80 + .26 * math.sin(math.pi * k), 3)
    shaft(low - 1.6, low + 1.2, A_IRON, lambda k: .03 + 1.15 * min(k * 2.2, 1) ** .8, lambda k: .03 + 1.05 * min(k * 2.2, 1) ** .8, 4)
    # the cleaver: a broad bearded blade, long below and horned above
    plate([(24.6, 11.0, 11.3, .03), (26.2, 9.3, 12.4, .26), (28.4, 7.0, 13.0, .50), (30.6, 4.6, 13.35, .72), (32.4, 2.2, 13.5, .92), (33.8, .6, 13.55, 1.0), (37.0, .4, 13.5, 1.02),
           (40.4, .4, 13.2, 1.0), (42.2, 1.8, 12.9, .85), (43.8, 4.6, 12.5, .62), (45.4, 7.6, 12.0, .40), (47.4, 10.6, 11.0, .03)], A_HEAD)
    # the lesser blade behind it, broken into teeth
    plate([(31.2, -1.0, -1.3, .05), (32.8, -.6, -3.2, .55), (36.0, -.4, -3.9, .80), (39.6, -.4, -3.7, .80), (42.2, -.6, -2.6, .55), (43.4, -1.0, -1.3, .05)], A_HEAD)
    for s, reach, up in ((32.6, 3.0, .2), (35.6, 4.0, 1.4), (38.8, 4.2, 2.4), (41.6, 3.2, 2.8)):
        sw.fixed([(s, -2.4), (s + up * .35, -2.4 - reach * .55), (s + up, -2.4 - reach)], A_IRON, 5, lambda k: 1.05 * (1 - k) ** .9 + .02, lambda k: .62 * (1 - k) ** .9 + .02, 4)
    # what holds them: a socket with collars, cheeks down the haft and a spike on top
    shaft(30.8, 44.2, A_IRON, lambda k: 1.55, lambda k: 1.42, 4)
    for s in (31.0, 37.4, 43.8):
        shaft(s - .7, s + .7, A_IRON, lambda k: 1.55 + .30 * math.sin(math.pi * k), lambda k: 1.42 + .30 * math.sin(math.pi * k), 3)
    shaft(24.6, 31.0, A_IRON, lambda k: .84 + .40 * k, lambda k: .80 + .36 * k, 3)
    shaft(44.0, 49.6, A_IRON, lambda k: 1.15 * (1 - k) ** .8 + .02, lambda k: 1.0 * (1 - k) ** .8 + .02, 5)
    for s in (34.2, 40.6):
        sw.stone((s, 0), .85, 1.72, A_RIVET, 8)


def paint_darius_axe():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(A_HEAD)
    front = np.abs(v - .5) * 2                          # 1 at the cutting edge, 2/3 where the grinding starts, 0 at the inner rim
    hammered = .10 * np.sin(u * 41 + 9 * front) * np.sin(front * 27 + u * 13)
    value = .26 + .10 * front + hammered + sw.grain(u.shape, .05)
    # plates that overlap, each with a dark seam and a worn rim
    seam = (u * 4.0 + .9 * front) % 1
    value = np.where(seam < .035, .02, np.where(seam < .075, .56, value))
    # cracks: broken lines from the ground edge inward
    rng = np.random.default_rng(12)
    for _ in range(9):
        x, y = rng.uniform(.08, .92), .68
        for _ in range(14):
            near = (np.abs(u - x) < .006) & (np.abs(front - y) < .022)
            rim = (np.abs(u - x - .010) < .005) & (np.abs(front - y) < .022)
            value = np.where(rim, .62, np.where(near, .0, value))
            x, y = x + rng.uniform(-.016, .016), y - rng.uniform(.012, .034)
    ground = front > 2 / 3
    polish = .66 + .34 * (front - 2 / 3) * 3 + .05 * np.sin(u * 29 + 6 * front) + sw.grain(u.shape, .03)
    chips = np.zeros_like(u, bool)
    for x, wide in ((.17, .010), (.31, .006), (.46, .012), (.63, .007), (.78, .010)):       # the notches of a few wars
        chips |= np.abs(u - x) < wide * (front - .84) / .16
    value = np.where(ground, np.where(chips, .36, polish), value)
    value = np.where(np.abs(front - 2 / 3) < .02, .06, value)
    value = np.where(front < .05, .50, value)
    base[at] = sw.ramp(BLACK, value)
    at, u, v = sw.area(A_IRON)
    base[at] = sw.ramp(BLACK, .30 + .20 * np.cos(4 * np.pi * v) + .30 * u ** 2 + sw.grain(u.shape, .05) - np.where((u < .06) | (u > .97), .22, 0))
    at, u, v = sw.area(A_HAFT)
    base[at] = sw.ramp(OAK, .40 + .18 * np.cos(2 * np.pi * v) + .10 * np.sin(v * 38 + 2.4 * np.sin(u * 17)) + sw.grain(u.shape, .06))
    at, u, v = sw.area(A_WRAP)
    wound = (u * 9 + v) % 1
    base[at] = sw.ramp(BLACK, .06 + .30 * np.sin(np.pi * wound) + sw.grain(u.shape, .05))
    at, u, v = sw.area(A_RIVET)
    base[at] = sw.ramp(BLACK, .80 - 1.1 * np.abs(v - .5) - .10 * ((u * 4).astype(int) % 2))
    return np.clip(base, 0, 255).astype(np.uint8), glow.astype(np.uint8), None


# ================================================================ Spear of Shojin: a dragon's claw of jade on a long haft
H_BLADE, H_GOLD, H_HAFT, H_WRAP = (0, 0, 128, 64), (0, 64, 64, 28), (64, 64, 64, 28), (0, 92, 64, 24)
H_WIND, H_GEM = (64, 92, 64, 10), (64, 102, 32, 24)
LIME = [sw.rgb(c) for c in ("#0c3410", "#1f6a1c", "#4aa82a", "#82e040", "#bdf872", "#f2ffd0")]
GILT = [sw.rgb(c) for c in ("#2a1606", "#66400f", "#a8701c", "#dca53a", "#ffd872", "#fff6cc")]
TEAL = [sw.rgb(c) for c in ("#0a5a60", "#20b0a8", "#78f0dc", "#e0fff8")]


def spear_of_shojin(simple=False, thick=1.0):
    sw.begin(UPRIGHT, simple, thick, upright=True)
    icon = thick > 1
    low = 22.0 if icon else 1.0                         # the icon: a shorter haft, so that the head fills the slot
    shaft(low, 35.6, H_HAFT, lambda k: .64, lambda k: .60, 6)
    if not icon:
        shaft(13.0, 19.0, H_WRAP, lambda k: .78 + .04 * math.sin(math.pi * k), lambda k: .74, 4)
        for s in (12.7, 19.3, 7.0):
            shaft(s - .45, s + .45, H_GOLD, lambda k: .70 + .24 * math.sin(math.pi * k), lambda k: .66 + .22 * math.sin(math.pi * k), 3)
    for s in (26.0, 31.6):
        shaft(s - .5, s + .5, H_GOLD, lambda k: .70 + .28 * math.sin(math.pi * k), lambda k: .66 + .26 * math.sin(math.pi * k), 3)
    shaft(low - 1.4, low + 1.0, H_GOLD, lambda k: .03 + .92 * math.sin(math.pi * min(k * .8 + .05, 1)) ** .8, lambda k: .03 + .86 * math.sin(math.pi * min(k * .8 + .05, 1)) ** .8, 5)
    # the claw: broad and swept back, its point hooking forward again
    blade([(36.6, 0, .75, .52), (38.0, -.15, 1.55, .62), (40.0, -.55, 2.25, .62), (42.4, -1.10, 2.70, .56), (44.8, -1.55, 2.70, .48), (47.0, -1.65, 2.25, .40), (49.0, -1.20, 1.60, .30),
           (50.8, -.25, .95, .20), (52.2, .90, .40, .10), (53.2, 2.0, .02, .02)], H_BLADE)
    for s, reach in ((40.2, 1.5), (43.2, 1.9), (46.2, 1.6)):   # barbs down its back
        back = -.55 - 2.2 - (.45 if s > 41 else 0) - (.6 if s > 43 else 0)
        sw.fixed([(s - .9, back + .7), (s, back - reach * .35), (s + 1.5, back - reach)], H_BLADE, 5, lambda k: .85 * (1 - k) ** .9 + .02, lambda k: .34 * (1 - k) + .02, 4)
    # the collar: a gold knot with claws round the blade's foot and spikes that point down the haft
    shaft(33.8, 37.6, H_GOLD, lambda k: .80 + .75 * math.sin(math.pi * k) ** .8, lambda k: .76 + .62 * math.sin(math.pi * k) ** .8, 6)
    for a in np.arange(8) * math.pi / 4 + (0 if not icon else 0):
        f, z = math.cos(a), math.sin(a) * .9
        if round(a / (math.pi / 4)) % 2 == 0:
            wide = 2.6 if abs(f) > .5 else 1.35
            sw.sweep([(35.8, 1.0 * f, 1.0 * z), (36.6, wide * .9 * f, 1.9 * z), (38.4, wide * f, 1.9 * z), (40.4, wide * .86 * f, .95 * z)], H_GOLD, 5, lambda k: .50 * (1 - k) ** .8 + .02, 6)
        else:
            sw.sweep([(35.4, 1.0 * f, 1.0 * z), (34.4, 2.0 * f, 2.0 * z), (32.8, 2.3 * f, 2.3 * z)], H_GOLD, 5, lambda k: .36 * (1 - k) ** .9 + .02, 4)
    sw.stone((35.7, 0), .95, 1.62, H_GEM)
    if not icon:                                        # the wind that follows it, wound round the haft
        for start in (0, math.pi):
            sw.sweep([(23.0 + 1.5 * i, (.85 + .11 * i) * math.cos(start + i * .95), (.85 + .11 * i) * math.sin(start + i * .95)) for i in range(8)], H_WIND, 3,
                     lambda k: .16 * math.sin(math.pi * k) ** .7 + .01, 16)


def paint_spear_of_shojin():
    base, glow = np.zeros((sw.SIZE, sw.SIZE, 3)), np.zeros((sw.SIZE, sw.SIZE, 3))
    at, u, v = sw.area(H_BLADE)
    side = np.minimum(v * 2 % 1, 1 - v * 2 % 1) * 2
    value = .40 + .22 * side + .04 * np.sin(u * 19) + sw.grain(u.shape, .03)
    vein = np.abs((u * 7 - .9 * (1 - side)) % 1 - .5) < .035       # veins that run back from the spine, as in a claw or a leaf of jade
    value = np.where(vein & (side > .4), value - .16, value)
    value = np.where(side < .34, .78 + .22 * (1 - side * 3), value)
    value = np.where(np.abs(side - .355) < .03, .14, value)
    base[at] = sw.ramp(LIME, value)
    spine = 1 - side < .13 * (1 - u) ** .5 + .04
    rim = (1 - side < .13 * (1 - u) ** .5 + .11) & ~spine
    base[at] = np.where(rim[..., None], sw.ramp(LIME, .16 + 0 * u), base[at])
    base[at] = np.where(spine[..., None], sw.ramp(LIME, .82 + .16 * np.sin(u * 40)), base[at])
    glow[at] = sw.ramp(LIME, .66 + 0 * u) * np.where(spine, .50, np.where(side < .34, .16, .05))[..., None]
    at, u, v = sw.area(H_GOLD)
    base[at] = sw.ramp(GILT, .46 + .28 * np.cos(4 * np.pi * v) + .16 * u + sw.grain(u.shape, .04) - np.where((u * 5) % 1 < .08, .20, 0))
    at, u, v = sw.area(H_HAFT)
    base[at] = sw.ramp(OAK, .28 + .16 * np.cos(2 * np.pi * v) + .08 * np.sin(v * 34 + 2 * np.sin(u * 15)) + sw.grain(u.shape, .05))
    inlay = np.abs((u * 5 + v) % 1 - .5) < .03
    base[at] = np.where(inlay[..., None], sw.ramp(GILT, .55 + .2 * np.cos(2 * np.pi * v)), base[at])
    at, u, v = sw.area(H_WRAP)
    wound = np.minimum((u * 6 + v) % 1, (u * 6 - v) % 1)
    base[at] = sw.ramp(OAK, .04 + .9 * wound + sw.grain(u.shape, .04))
    at, u, v = sw.area(H_WIND)
    base[at] = sw.ramp(TEAL, .20 + .40 * np.sin(np.pi * u))
    glow[at] = base[at] * .35
    at, u, v = sw.area(H_GEM)
    base[at] = sw.ramp(TEAL, .95 - 1.2 * np.abs(v - .5) - .12 * ((u * 4).astype(int) % 2))
    glow[at] = base[at] * .45
    return np.clip(base, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8), None


def long_hold(scale, first=None):
    """The game's own way of holding a sword, and in first person the way Darius's Axe is held (tools/generate-combat-models.py), whose main hand is
    at (3.89, 3.89) from the item's middle in this frame and ours at (-4.5, -4.5). first: a weapon's own way, from render-item-model.py --fit."""
    y, z = math.radians(-50), math.radians(67.08)
    turn = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]]) @ np.array(
        [[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    move = np.array([-.29, -2.1, 3.02]) + .55 * turn @ np.array([8.39, 8.39, 0])
    first, third = first or sw.hold([0, -50, 67.08], move, .55), sw.hold([0, -90, 55], [0, 4, .5], scale)
    return {"thirdperson_righthand": third, "thirdperson_lefthand": third, "firstperson_righthand": first, "firstperson_lefthand": first}


def old_bow(ready=False):
    """What showed the 16x16 bow; tools/generate-combat-art.py and generate-combat-effects.py write those models."""
    out = [({}, "_classic", None), ({"pulling": 1}, "_pulling_0", None), ({"pulling": 1, "pull": .65}, "_pulling_1", None),
           ({"pulling": 1, "pull": .9}, "_pulling_2", None)]
    return out + ([({"pulling": 1, "ascension_combat:hunt_ready": 1}, "_ready", None)] if ready else [])


HELD = lambda name: [({}, "_classic", {"parent": "minecraft:item/handheld", "textures": {"layer0": "ascension_combat:item/" + name}})]
WEAPONS = {
    "heartwood_of_pallas": (heartwood, paint_heartwood, {"grip": (-2.3, 0), "string_rest": (ARROW_S, STRING_REST), "string_drawn": (ARROW_S, STRING_DRAWN)},
                            BOW_HOLD, old_bow(True), 1.75, 1.5),
    "galeforce": (galeforce, paint_galeforce, {"grip": (-2.2, 0), "string_rest": (2.0, G_BACK), "string_drawn": (2.0, G_FULL)},
                  BOW_HOLD, old_bow(), 1.6, 1.1),
    "mortal_reminder": (mortal_reminder, paint_mortal_reminder, {"grip": (-2.2, 0), "string_rest": (2.0, M_BACK), "string_drawn": (2.0, M_FULL)},
                        BOW_HOLD, old_bow(), 1.45, 1.35),
    "divine_sunderer": (sunderer, paint_sunderer, {}, long_hold(.75), HELD("divine_sunderer"), 1.25, 1.1),
    # smaller and further out than the others: so broad a blade covered the middle of the screen (Sanchit, 2026-12-23)
    # --fit 0,-50,0.45 --point 0.32,0.32,8:0.90,1.12 --point 30.65,30.65,8:0.72,0.24
    "darken_blade": (darken_blade, paint_darken_blade, {}, long_hold(.72, sw.hold([0, -50, 62.35], [3.69, 1.14, -3.24], .45)), [({}, "_classic", {"parent": "neoforge:item/default-tool", "loader": "neoforge:item_layers", "textures": {"layer0": "ascension_combat:item/darken_blade", "layer1": "ascension_combat:item/darken_blade_glow"}, "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}}})], 1.3, 1.25),
    "wraithblade": (wraithblade, paint_wraithblade, {}, long_hold(.85), [({}, "_classic", {"parent": "neoforge:item/default-tool", "loader": "neoforge:item_layers", "textures": {"layer0": "ascension_combat:item/wraithblade", "layer1": "ascension_combat:item/wraithblade_glow"}, "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}}})], 1.3, 1.25),
    "endless_hunger": (endless_hunger, paint_endless_hunger, {}, long_hold(.75), [({}, "_classic", {'parent': 'neoforge:item/default-tool', 'loader': 'neoforge:item_layers', 'textures': {'layer0': 'ascension_combat:item/endless_hunger', 'layer1': 'ascension_combat:item/endless_hunger_glow'}, 'neoforge_data': {'layers': {'1': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}}}})], 1.3, 1.25),
    "veigos_blade": (veigos_blade, paint_veigos_blade, {}, old_hold("veigos_blade"), [({}, "_classic", None)], 1.35, 1.2),
    # --fit 0,-50,0.45 --point 8,13.5,8:0.88,1.08 --point 8,49,8:0.72,0.16, so that the edge stays off the crosshair
    "darius_axe": (darius_axe, paint_darius_axe, {}, old_hold("darius_axe", sw.hold([0, -50, 14.74], [1.7, -2.88, 1.16], .45)), [({}, "_classic", None)], 1.3, 1.35),
    # --fit 0,-50,0.52 --point 8,16,8:0.87,1.10 --point 6,53,8:0.62,0.06, so that the whole claw shows
    "spear_of_shojin": (spear_of_shojin, paint_spear_of_shojin, {}, old_hold("spear_of_shojin", sw.hold([0, -50, 18.62], [1.09, -4.01, 2.56], .52)), [({}, "_classic", None)], 1.25, 1.2),
    "ragefang": (ragefang, paint_ragefang, {}, long_hold(.8), [({}, "_classic", {'parent': 'neoforge:item/default-tool', 'loader': 'neoforge:item_layers', 'textures': {'layer0': 'ascension_combat:item/ragefang', 'layer1': 'ascension_combat:item/ragefang_glow'}, 'neoforge_data': {'layers': {'1': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}}}})], 1.3, 1.25),
}


def main():
    args = sys.argv[1:]
    preview = None
    if "--preview" in args:
        i = args.index("--preview")
        preview = args[i + 1]
        del args[i:i + 2]
    for name in args or WEAPONS:
        build, paint, hands, display, classic, thick, bright = WEAPONS[name]
        sw.RNG = np.random.default_rng(40)
        sw.write(name, build, paint, hands, display, classic, thick, bright, preview)


main()
