"""The thirteen legendaries worn as armour, for tools/generate-worn-models.py: their shapes and their paint. Likenesses: docs/technical/combat-art-reference.md.
All of it is our own drawing. See tools/worn_shapes.py for the axes: s down the part, f outward, z backward (the front is -z)."""
import math

import numpy as np

import smooth_weapon as sw
from worn_shapes import Paint, between, both, foot, gem, loft, p, ribbon, ring_of, rod, spike


def ramp(*codes):
    return [sw.rgb("#" + c) for c in codes]


STEEL = ramp("1b1e26", "3f4552", "737c8b", "a7b0bc", "dbe2ea", "ffffff")
GOLD = ramp("3a2208", "7a4c10", "b87e1e", "e8b440", "ffe080", "fff8d8")
BONE = ramp("3a2a26", "7c675c", "b8a596", "dccfc0", "f6eee2", "ffffff")
LEATHER = ramp("1c0f08", "3b2212", "5f3a1e", "86562e", "b07c48", "dcb080")
WHITE = ramp("5a6478", "98a4ba", "c8d2e2", "e8eef8", "ffffff", "ffffff")
CYAN = ramp("043040", "0878a0", "20c8e8", "90f4ff", "ffffff")
SAPPHIRE = ramp("061040", "1030a0", "2a68f0", "80b8ff", "f0f8ff")

# where things lie in the 128x128 texture
A, B, C, D = (0, 0, 64, 64), (64, 0, 32, 64), (96, 0, 32, 64), (0, 64, 64, 32)
E, G, L, M = (64, 64, 64, 16), (64, 80, 64, 16), (64, 96, 64, 8), (64, 104, 64, 24)
J, K = (0, 96, 32, 32), (32, 96, 32, 32)


# ================================================================ boots: one leg, the left; the other is its mirror image
def shaft(region, top=6.4, wide=2.95, sides=14):
    loft([(0, (top, 0, 0), wide, wide, 4), (.35, (top + 1.6, 0, 0), 2.76, 2.76, 4), (.75, (10.2, 0, 0), 2.72, 2.72, 4), (1, (11.6, 0, .1), 2.72, 2.8, 4)], region, sides)


def shoe(region, toe=0.0, fat=0.0, sides=12):
    foot([(0, (10.6, 0, 3.05 + fat), 1.6, 1.3, 2.4), (.12, (10.2, 0, 2.5 + fat), 2.55 + fat, 2.0, 3), (.45, (10.2, 0, -1.7), 2.72 + fat, 2.1 + fat, 3),
          (.62, (10.6, .16, -2.9 - toe * .3), 2.4 + fat, 1.75 + fat, 2.8), (.88, (11.1, .28, -4.5 - toe), 1.85 + fat, 1.15 + fat, 2.4),
          (1, (11.5, .3, -5.1 - toe - fat), .8, .5, 2)], region, sides)


def cap(region, start=-2.7, toe=0.0, fat=.22, sides=12):
    """Over the toes. Its lip lies at the open end, so the paint runs from the toe back."""
    foot([(1, (10.62, .14, start), 2.42 + fat, 1.72 + fat, 2.9), (.90, (10.62, .14, start - .12), 2.5 + fat, 1.84 + fat, 2.9), (.6, (10.9, .24, -3.9 - toe * .6), 2.15 + fat, 1.38 + fat, 2.6),
          (.25, (11.2, .3, -4.85 - toe), 1.6 + fat, .92 + fat, 2.3), (.1, (11.55, .3, -5.25 - toe - fat), .5, .4, 2)], region, sides)


def sole(region, toe=0.0, wide=3.0, high=.62):
    outline = [(3.3, 1.2, 0), (2.5, 2.4, 0), (.5, wide - .1, 0), (-1.8, wide - .15, .05), (-3.4, wide - .5, .2), (-4.7 - toe, wide - 1.0, .3), (-5.4 - toe, 1.1, .3)]
    foot([(i / 6, (12.05 - high / 2, f, z), half, high / 2 + .05, 5) for i, (z, half, f) in enumerate(outline)], region, 10)


def band(region, s, wide=.45, out=2.98, tilt=0.0, lean=0.0):
    loft([(k, (s + wide * (2 * k - 1), 0, 0), out + .16 * math.sin(math.pi * k), out + .16 * math.sin(math.pi * k), 4, tilt, lean) for k in (0, .3, .7, 1)], region, 14)


def mercury_treads():
    shaft(A, 6.6)
    shoe(D)
    band(E, 6.55, .85, 3.12)
    cap(B)
    foot([(0, (10.7, 0, 3.35), 1.5, 1.2, 2.4), (.4, (10.4, 0, 2.7), 2.72, 2.0, 3), (.92, (10.8, 0, .9), 2.9, 1.7, 3), (1, (10.8, 0, .8), 2.8, 1.6, 3)], B)
    sole(M)
    band(G, 9.75, .34, 2.95, .2)
    # the sapphire on the outer side, and three gold pinions swept back from it
    ring_of((8.15, 3.05, -.1), (0, 1, 0), 1.38, .33, G)
    gem((8.15, 3.0, -.1), (0, 1, 0), 1.2, .75, J)
    for i in range(3):
        ribbon([(8.3 - i * .5, 3.1, 1.0), (7.3 - i * 1.0, 3.7, 2.6 + i * .1), (5.4 - i * 1.55, 3.9 + i * .1, 4.6 - i * .3)], (1, 0, .5), G, lambda k: .62 * (1 - k) ** .5 + .05, lambda k: .2, 5)


def paint_mercury_treads():
    q = Paint(11)
    q.leather(A, LEATHER, (.0, .5))
    q.leather(D, LEATHER, (.25,), .40)
    q.leather(E, ramp("2a1a10", "4a2e1a", "7a5230", "a87a4c", "d6ac78", "f4dcb0"), (.3, .8), .50)
    q.plate(B, STEEL, 1, .54, creases=(.75,), marks=5)
    q.plate(M, STEEL, 1, .30, marks=2)
    q.gold(G, GOLD)
    q.jewel(J, SAPPHIRE, .45)
    return q.done()


def ninja_tabi():
    shaft(A, 5.7, 3.0)
    shoe(A)
    between(((6.9, 0, 0), 3.15, 3.15, 4, .5, .5), ((11.0, 0, 0), 2.9, 2.95, 4, .2, .2), 3, B, 14, .10)
    # four plates that slide over each other along the foot
    for i in range(4):
        z, up = -1.5 - i * 1.02, .32 * i
        out = 2.8 - .16 * i - .04 * i * i
        foot([(k, (10.35 + up, .1 + .07 * i, z - 1.35 * k), out + .16 * (1 - k), (2.05 - up * .75) + .2 * (1 - k), 2.8) for k in (0, .12, 1)], C, closed=False)
    foot([(.5, (11.35, .3, -5.4), 1.7, 1.05, 2.5), (.2, (11.7, .3, -5.95), .8, .4, 2)], C)
    sole(M, .4)
    # the knee plate and its studs
    ribbon([(8.4, 0, -3.1), (6.4, 0, -3.55), (4.0, 0, -3.3)], (0, 1, 0), B, lambda k: 2.0 * (1 - k ** 2.2) + .05, lambda k: .32, 6)
    for k in (-1, 1):
        for s, z in ((7.9, -1.3), (9.3, -1.2), (10.6, -1.1)):
            spike((s, k * 2.95, z), (s - .35, k * 4.35, z - .1), .5, K)
            spike((s, k * 2.95, z + 2.4), (s - .3, k * 4.1, z + 2.6), .42, K)
        spike((10.0, k * 1.1, -3.6), (8.9, k * 1.3, -4.6), .42, K)
    spike((11.3, 0, -5.6), (10.9, 0, -7.0), .55, K)


def paint_ninja_tabi():
    q = Paint(12)
    q.cloth(A, ramp("14180c", "2a3218", "465228", "64743a", "8a9a56", "b8c684"), 10, .44)
    q.plate(B, STEEL, 3, .52, creases=(.75,))
    q.plate(C, STEEL, 1, .56, creases=(.75,), marks=6)
    q.plate(M, STEEL, 1, .24, marks=2)
    q.horn(K, STEEL)
    return q.done()


def swifty():
    shaft(A, 6.8)
    shoe(D)
    sole(C, 0, 3.0, .7)
    rng = np.random.default_rng(3)
    # the fur cuff: a soft ring with tufts standing out of it
    loft([(k, (5.3 + 2.4 * k, 0, 0), 2.75 + .85 * math.sin(math.pi * k) ** .7, 2.75 + .85 * math.sin(math.pi * k) ** .7, 3) for k in (0, .2, .5, .8, 1)], M, 14)
    for row in range(3):
        for i in range(8 if sw.far else 15):
            a = 2 * math.pi * (i + .5 * (row % 2) + rng.uniform(-.2, .2)) / (8 if sw.far else 15)
            out, s = p(0, math.cos(a), math.sin(a)), 5.7 + row * .8
            spike(p(s, 0, 0) + out * 2.9, p(s + (-.75, .35, 1.15)[row] + rng.uniform(-.25, .25), 0, 0) + out * (3.85 + rng.uniform(-.1, .25)), .95, M, 5, out * .42)
    # wings of white feathers at the ankle
    for i in range(5):
        long = (4.6, 5.2, 4.8, 3.9, 2.9)[i]
        a = math.radians(-62 + i * 19)
        tip = (9.4 + long * math.sin(a), 4.0 + .15 * i, .8 + long * math.cos(a))
        ribbon([(9.4, 2.9, .3), (9.4 + long * .55 * math.sin(a - .12), 3.8, .3 + long * .55 * math.cos(a)), tip], (1, 0, -.4), E, lambda k: .85 * math.sin(math.pi * (.16 + .80 * k)) ** .8, lambda k: .16, 5)
    ring_of((9.4, 3.0, .2), (0, 1, 0), .75, .26, G)
    gem((9.4, 2.95, .2), (0, 1, 0), .68, .5, J)
    for i in range(3):
        s = 8.4 + i * .85
        rod([(s, -1.5, -2.75), (s + .45, 0, -3.0), (s, 1.5, -2.75)], G, .2, 5, 4)


def paint_swifty():
    q = Paint(13)
    cream = ramp("6a5038", "a08058", "cfb48a", "ecdcb8", "fbf4e0", "ffffff")
    q.leather(A, cream, (.0, .5), .56)
    q.leather(D, cream, (.25,), .54)
    q.leather(C, LEATHER, (), .40)
    fur = ramp("8c8478", "c4bcae", "e6e0d6", "f6f2ec", "ffffff", "ffffff")
    at, u, v = sw.area(M)
    q.put(M, fur, .58 + .22 * u + .16 * np.sin(v * 75 + 4 * np.sin(u * 9)) + q.noise(u.shape, .12))
    q.feather(E, WHITE)
    q.gold(G, GOLD)
    q.jewel(J, SAPPHIRE, .4)
    return q.done()


def bolt(points, thick):
    """A stroke of lightning: straight pieces with hard corners."""
    for i, (a, b) in enumerate(zip(points, points[1:])):
        rod([a, b], L, lambda k, i=i: thick * (1 - .75 * (i + k) / (len(points) - 1)), 4, 1)


def berserkers_greaves():
    shaft(A, 6.2)
    shoe(D)
    sole(M)
    cap(B, -2.9, .1, .2)
    # the greave: a plate round the front, a second over the shin, a point at the knee
    loft([(0, (5.6, 0, 0), 3.3, 3.45, 3.6, 0, -.9), (.15, (6.3, 0, 0), 3.2, 3.35, 3.6, 0, -.7), (.6, (9.0, 0, 0), 3.0, 3.1, 3.6, 0, 0), (.92, (11.0, 0, -.1), 3.1, 3.3, 3.4, 0, .5),
          (1, (11.3, 0, -.1), 3.0, 3.15, 3.4, 0, .5)], B, 14, (.46, 1.04))
    ribbon([(11.0, 0, -3.35), (8.4, 0, -3.5), (5.6, 0, -4.0), (2.7, 0, -3.5)], (0, 1, 0), C, lambda k: (1.15 + 1.0 * math.sin(math.pi * k) ** 1.4) * (1 - k ** 5) + .04, lambda k: .42, 8)
    for k in (-1, 1):
        for i, (s, z) in enumerate(((6.4, -.4), (8.0, .1), (9.5, .5))):
            spike((s, k * 3.05, z), (s - 2.2 + i * .3, k * (4.4 - i * .25), z + 2.3), .62, K, 5, (.3, k * .25, 0))
        spike((6.5, k * 1.9, -3.2), (4.2, k * 3.0, -4.0), .5, K)
    band(G, 11.0, .3, 2.98)
    # lightning that crawls round it
    bolt([(11.3, 3.2, -2.2), (10.0, 3.9, -1.0), (9.6, 3.4, -1.5), (7.9, 4.0, .3), (7.6, 3.5, -.4), (5.6, 4.1, 1.0)], .26)
    bolt([(5.0, -1.2, -4.0), (6.3, -2.6, -3.9), (6.6, -1.9, -3.9), (8.4, -3.4, -2.9), (8.6, -2.7, -3.3), (10.6, -3.7, -1.2)], .24)
    bolt([(9.9, 1.4, 3.1), (8.6, .3, 3.7), (8.3, 1.1, 3.4), (6.4, -.6, 3.9)], .22)


def paint_berserkers_greaves():
    q = Paint(14)
    q.leather(A, LEATHER, (.25,), .40)
    q.leather(D, LEATHER, (), .38)
    q.plate(B, STEEL, 1, .46, GOLD, creases=(.75,))
    q.plate(C, STEEL, 1, .64, GOLD, creases=(.25, .75), marks=6)
    q.plate(M, STEEL, 1, .24, marks=2)
    q.horn(K, STEEL)
    q.gold(G, GOLD, 12)
    q.light(L, ramp("a06000", "f0b010", "ffe860", "ffffc8", "ffffff"), .75, .2)
    return q.done()


def wizards_agony():
    shaft(A, 6.2)
    shoe(A, .2)
    between(((6.0, 0, 0), 3.3, 3.3, 4, .4, .5), ((11.0, 0, 0), 2.92, 2.98, 4, 0, .3), 3, B, 14, .09)
    sole(M, .2)
    cap(C, -2.6, .3, .2)
    band(G, 5.75, .3, 3.32, .4, .5)
    band(G, 11.0, .28, 3.0)
    # silver leaves up the shin and at the sides
    ribbon([(10.4, 0, -3.35), (7.6, 0, -3.65), (4.0, 0, -3.9)], (0, 1, 0), C, lambda k: 1.25 * math.sin(math.pi * (.2 + .8 * k)) ** .8 + .03, lambda k: .36, 7)
    for k in (-1, 1):
        ribbon([(9.6, k * 2.9, -.6), (7.0, k * 3.5, .2), (3.9, k * 4.4, 1.6)], (0, 0, 1), C, lambda t: 1.2 * math.sin(math.pi * (.2 + .8 * t)) ** .8 + .03, lambda t: .3, 6)
        rod([(11.2, k * 2.9, 1.8), (9.4, k * 3.2, 1.2), (7.4, k * 3.4, 1.9), (5.6, k * 3.55, .9)], L, lambda t: .2 * (1 - .4 * t), 4, 7)
    # the thorned orb at the toe, its light showing between the thorns
    c = p(10.55, .45, -5.9)
    loft([(k, c + p(1.2 * -math.cos(math.pi * k), 0, 0), 1.2 * math.sin(math.pi * k) + .01, 1.2 * math.sin(math.pi * k) + .01, 2) for k in np.linspace(0, 1, 7)], J, 10)
    for i in range(9):
        a, b = 2.399963 * i, math.acos(1 - 2 * (i + .5) / 11)
        way = p(-math.cos(b), math.sin(b) * math.cos(a), math.sin(b) * math.sin(a))
        if way[2] < .75 and way[0] < .75:
            spike(c + way * 1.0, c + way * 2.3, .42, K, 4)


def paint_wizards_agony():
    q = Paint(15)
    navy = ramp("070914", "141a30", "26304e", "44527a", "7684ae", "b8c4e4")
    violet = ramp("30084a", "8018c0", "d040ff", "f8a8ff", "ffffff")
    q.leather(A, navy, (.0,), .36)
    q.plate(B, navy, 3, .50, GOLD, creases=(.75,))
    q.plate(C, STEEL, 1, .60, creases=(.25, .75), marks=5)
    q.plate(M, navy, 1, .24, marks=0)
    q.gold(G, GOLD, 14)
    q.light(L, violet, .7, .3)
    q.put(J, navy, .16 + q.noise(sw.area(J)[1].shape, .1))
    q.cracks(J, violet, navy, 5, 8, .035, .75, aspect=.5)
    q.horn(K, navy, 0)
    return q.done()


def tasted_blood():
    shaft(A, 6.2, 3.0)
    loft([(k, (5.5 + 1.5 * k, 0, 0), 3.05 + .3 * math.sin(math.pi * k), 3.05 + .3 * math.sin(math.pi * k), 3.4) for k in (0, .4, 1)], A, 14)
    foot([(0, (10.6, 0, 3.1), 1.6, 1.3, 2.4), (.2, (10.2, 0, 2.5), 2.6, 2.0, 3), (.7, (10.2, 0, -1.4), 2.75, 2.1, 3), (1, (10.4, 0, -2.3), 2.6, 1.9, 3)], D)
    # the maw: an upper jaw that lifts, a lower one along the ground, and the dark red between them
    foot([(.8, (9.7, 0, -1.2), 2.8, 1.9, 2.8), (.6, (9.2, .15, -3.2), 2.45, 1.35, 2.6), (.4, (8.9, .25, -5.0), 2.0, 1.0, 2.4), (.2, (8.9, .3, -6.1), 1.35, .75, 2.2), (.1, (9.0, .3, -6.6), .5, .35, 2)], B)
    foot([(.8, (11.6, 0, -1.2), 2.75, .8, 2.6), (.55, (11.65, .2, -3.9), 2.2, .65, 2.4), (.25, (11.6, .3, -5.4), 1.55, .55, 2.2), (.1, (11.5, .3, -6.1), .5, .35, 2)], B)
    foot([(0, (10.6, 0, -1.6), 2.4, 1.3, 2.6), (.6, (10.4, 0, -3.9), 2.1, 1.1, 2.4), (1, (10.4, 0, -5.0), 1.2, .8, 2)], M)
    for i in range(9):
        a = math.pi * (i + .5) / 9
        f, z = math.cos(a), math.sin(a)
        big = 1.25 if i in (2, 6) else .85
        spike((9.75, .25 + f * 2.05, -2.4 - 3.7 * z), (9.75 + 1.45 * big, .25 + f * 2.1, -2.5 - 3.9 * z), .36 * big, K, 4)
        if i % 2:
            spike((11.3, .25 + f * 1.95, -2.3 - 3.2 * z), (10.1, .25 + f * 2.05, -2.4 - 3.4 * z), .33, K, 4)
    both(lambda k: gem((8.45, .22 + k * 1.5, -3.9), (-.8, k * .8, -.35), .52, .3, J, 6))
    # jagged bone up the shaft and round its mouth
    for i in range(9):
        a = 2 * math.pi * (i + .3) / 9
        out, long = p(0, math.cos(a), math.sin(a)), (2.6, 1.6, 2.1)[i % 3]
        spike(p(6.0, 0, 0) + out * 3.0, p(6.0 - long, 0, 0) + out * 4.0, .8, K, 5, out * .35)
    for k in (-1, 1):
        for s, long in ((7.6, 2.2), (9.1, 1.7)):
            spike((s, k * 2.7, .6), (s - long, k * (2.9 + long * .7), 1.7), .62, K, 5, (.2, k * .3, 0))
    for s in (7.4, 8.9, 10.3):
        spike((s, 0, 2.7), (s - 1.7, 0, 4.7), .62, K, 5, (.2, 0, .3))
    rod([(11.2, 2.2, -2.0), (9.6, 2.8, -.9), (8.0, 2.95, -1.7), (6.2, 3.1, -.9)], L, lambda t: .26 * (1 - .5 * t), 4, 6)


def paint_tasted_blood():
    q = Paint(16)
    blood = ramp("26020a", "6c0818", "b81428", "f04050", "ffb0a8")
    q.plate(A, BONE, 1, .60, creases=(.0, .5), marks=5)
    q.cracks(A, blood, BONE, 3, 12, .016, .15, (.9, .7))
    q.plate(D, BONE, 1, .54, marks=5)
    q.plate(B, BONE, 1, .66, marks=5)
    q.cracks(B, blood, BONE, 2, 8, .022, .2)
    q.put(M, blood, .22 + q.noise(sw.area(M)[1].shape, .25), np.full(sw.area(M)[1].shape, .3))
    q.horn(K, BONE)
    q.jewel(J, blood, .8)
    q.light(L, blood, .45, .4)
    return q.done()


# ================================================================ leggings: a belt on the body, and one leg
def belt(region, top=8.9, low=12.3, out=(4.9, 2.98), sides=20):
    loft([(k, (top + (low - top) * k, 0, 0), out[0] + .14 * math.sin(math.pi * k), out[1] + .14 * math.sin(math.pi * k), 4) for k in (0, .12, .5, .88, 1)], region, sides)


def thigh(region, low=7.2, sides=14):
    loft([(k, (-.2 + (low + .2) * k, 0, 0), 2.62, 2.62, 4.6) for k in (0, .5, 1)], region, sides)


def rocketbelt_body():
    belt(A)
    belt(B, 9.5, 11.7, (5.05, 3.12))
    ring_of((10.55, 0, -3.35), (0, 0, -1), 1.75, .42, G)
    gem((10.55, 0, -3.2), (0, 0, -1), 1.55, 1.05, J)
    for k in (-1, 1):
        ribbon([(10.55, k * 1.8, -3.4), (10.2, k * 3.4, -3.5), (10.5, k * 5.0, -2.2)], (1, 0, 0), G, lambda t: .85 - .45 * t, lambda t: .26, 5)
        # a thruster on each hip: tank, collar, bell and the jet
        top, end = p(6.9, k * 3.5, 3.9), p(12.0, k * 5.0, 5.2)
        way = (end - top) / np.linalg.norm(end - top)
        loft_on(top, way, [(-.9, .1), (-.75, .8), (-.2, 1.3), (.6, 1.45), (4.3, 1.45), (4.9, 1.15), (5.2, .9)], B, 12)
        for t in (.5, 2.4, 4.2):
            ring_of(top + way * t, way, 1.47, .24, G, 1, 12)
        loft_on(top, way, [(5.1, .9), (5.7, 1.1), (6.7, 1.65), (7.6, 1.95), (7.6, 1.7), (6.6, 1.3)], C, 12)
        loft_on(top, way, [(6.9, 1.45), (7.7, 1.45), (9.0, 1.05), (10.6, .55), (12.0, .02)], L, 8)
        rod([top + way * 1.0 + p(0, 0, -1.2), (8.6, k * 5.0, 1.6), (9.9, k * 5.1, -1.0), (10.4, k * 3.4, -3.3)], G, .27, 5, 8)
        for a in (-1, 1):
            side = np.cross(way, p(0, 0, 1)) * a
            ribbon([top + way * 4.2 + side * 1.3, top + way * 5.6 + side * 2.6, top + way * 7.0 + side * 3.2], way, C, lambda t: 1.0 * (1 - t) + .1, lambda t: .14, 3)


def loft_on(at, way, rows, region, sides):
    """Round rings along a line that need not lie along the part. rows: (how far along, radius)."""
    from worn_shapes import rounded, skin
    a = np.cross(way, p(0, 0, 1) if abs(way[2]) < .8 else p(1, 0, 0))
    a /= np.linalg.norm(a)
    b, long = np.cross(way, a), rows[-1][0] - rows[0][0]
    rings = [((t - rows[0][0]) / (long if abs(long) > .1 else 1), at + way * t, rounded(at + way * t, a, b, r, r, 2, max(6, sides // 2) if sw.far else sides)) for t, r in rows]
    span = [min(1.0, i / (len(rows) - 1)) for i in range(len(rows))]
    skin([(u, c, q) for u, (_, c, q) in zip(span, rings)], region)


def rocketbelt_leg():
    thigh(A)
    between(((.3, 0, 0), 3.0, 3.0, 4, .5, .4), ((5.6, 0, 0), 2.82, 2.85, 4, .2, .2), 2, B, 12, .07, (.50, 1.12))
    band(G, 6.6, .4, 2.82)
    ribbon([(4.5, 0, -3.1), (6.3, 0, -3.65), (8.9, 0, -2.9)], (0, 1, 0), B, lambda k: 1.95 * (1 - k ** 2.4) + .05, lambda k: .42, 7)
    ring_of((2.6, 3.15, 0), (0, 1, 0), 1.05, .28, G, 1, 12)
    gem((2.6, 3.1, 0), (0, 1, 0), .92, .55, J)


def paint_rocketbelt():
    q = Paint(21)
    brass = ramp("2a1406", "5c3310", "96601e", "cc9238", "f0c468", "fff0b8")
    q.leather(A, LEATHER, (.0, .5), .40)
    q.plate(B, brass, 1, .54, GOLD, creases=(.75,))
    q.plate(C, STEEL, 1, .40, brass, marks=3)
    q.gold(G, GOLD)
    q.jewel(J, SAPPHIRE, .75)
    q.light(L, ramp("1030a0", "2080ff", "80d0ff", "e8fbff", "ffffff"), .95, .75)
    return q.done()


GUNMETAL = ramp("0c0e14", "1e222c", "363c4a", "586072", "8c96aa", "ccd6e4")


def collectors_pants_body():
    belt(A)
    belt(G, 9.9, 10.9, (5.0, 3.08))
    # a gold coin for a buckle
    loft_on(p(10.5, 0, -3.0), p(0, 0, -1.0), [(0, 1.85), (.5, 1.85), (.62, 1.55), (.5, 1.4), (.55, .01)], J, 14)
    ring_of((10.5, 0, -3.55), (0, 0, -1), 1.72, .2, G)
    for k in (-1, 1):
        # the coat's tails
        ribbon([(11.4, k * 2.3, 3.0), (14.0, k * 2.7, 3.9), (17.6, k * 3.3, 4.4)], (0, 1, 0), D, lambda t: 1.9 + .45 * t, lambda t: .3 - .12 * t, 6, 8)
        spike((9.4, k * 4.9, 0), (8.3, k * 6.0, 0), .5, G)
    # the pistol at the hip: a barrel that opens like a horn, bound in gold, its grip forward
    top, end = p(9.2, 5.6, -2.2), p(14.4, 6.3, 1.0)
    way = (end - top) / np.linalg.norm(end - top)
    loft_on(top, way, [(-.6, .3), (-.5, .95), (1.4, 1.0), (4.2, .8), (5.6, .95), (6.6, 1.45), (7.2, 1.85), (7.2, 1.5), (6.2, .8)], C, 10)
    for t, r in ((.2, 1.05), (2.4, .98), (5.2, .95), (7.1, 1.85)):
        ring_of(top + way * t, way, r, .2, G, 1, 12)
    rod([top + way * .4, top + p(-.9, 0, -1.1), top + p(-.4, .1, -2.6), top + p(1.1, .1, -3.6)], E, lambda t: .85 - .2 * t, 7, 6)
    ribbon([(9.0, 4.9, -1.6), (10.4, 5.9, -.4), (11.6, 5.0, .9)], (0, 0, 1), A, lambda t: .7, lambda t: .2, 4)


def collectors_pants_leg():
    thigh(A)
    between(((.1, 0, 0), 3.0, 3.0, 4, .5, .5), ((6.6, 0, 0), 2.8, 2.82, 4, .2, .3), 3, B, 14, .08)
    ribbon([(8.4, 0, -2.95), (6.6, 0, -3.6), (4.2, 0, -3.3)], (0, 1, 0), C, lambda k: 1.75 * math.sin(math.pi * (.08 + .8 * k)), lambda k: .42, 6)
    ring_of((6.4, 0, -3.85), (0, 0, -1), .72, .2, G, 1, 10)
    gem((6.4, 0, -3.8), (0, 0, -1), .62, .35, J)
    for s in (1.6, 3.7):
        spike((s, 3.0, 0), (s - .8, 4.4, .4), .5, G)


def paint_collectors_pants():
    q = Paint(22)
    q.leather(A, ramp("08090e", "14161e", "242834", "3a4050", "5c6478", "8a94a8"), (.0, .5), .46)
    q.plate(B, GUNMETAL, 3, .48, GOLD, creases=(.75,))
    q.scrolls(B, GOLD, 4, 2)
    q.plate(C, GUNMETAL, 1, .50, GOLD, marks=4)
    q.scrolls(C, GOLD, 3, 2)
    q.cloth(D, ramp("120610", "2a0c1c", "4a142c", "702240", "a04468", "d484a0"), 5, .46, GOLD)
    q.leather(E, LEATHER, (.5,), .46)
    q.gold(G, GOLD)
    q.gold(J, GOLD)
    q.over(J, ((sw.area(J)[1] - .86) / .10) ** 2 < 1, GOLD, .92)
    return q.done()


def unending_despair_body():
    belt(A)
    between(((8.8, 0, 0), 5.0, 3.1, 4, .3, .2), ((12.2, 0, 0), 5.1, 3.2, 4, .4, .3), 2, B, 20, .06)
    gem((10.5, 0, -3.3), (0, 0, -1), 1.75, 1.35, J)
    for i in range(7):                                  # claws that close over the core
        a = 2 * math.pi * (i + .5) / 7
        out = p(math.sin(a), math.cos(a), 0)
        spike(p(10.5, 0, -3.2) + out * 2.35, p(10.5, 0, -5.0) + out * .75, .62, K, 5, out * .75 + p(0, 0, -.45))
    for k in (-1, 1):
        for s, z, long in ((9.4, -1.7, 2.6), (10.2, .2, 3.6), (10.8, 2.0, 2.8)):
            spike((s, k * 4.8, z), (s - 1.6, k * (4.8 + long), z + .9), .85, K, 5, (.7, 0, 0))
        spike((10.0, k * 2.4, 3.1), (8.0, k * 3.2, 5.8), .8, K, 5, (.6, 0, .3))
        rod([(10.5, k * 1.9, -3.5), (9.9, k * 3.4, -3.45), (10.7, k * 4.7, -2.4), (10.1, k * 5.35, -.6)], L, lambda t: .22 * (1 - .6 * t), 4, 6)


def unending_despair_leg():
    thigh(A)
    between(((.0, 0, 0), 3.05, 3.05, 4, .6, .5), ((6.8, 0, 0), 2.82, 2.85, 4, .3, .4), 3, B, 14, .11)
    for s, long in ((1.2, 3.0), (3.4, 2.4), (5.5, 1.8)):
        spike((s, 2.9, 0), (s - long * .75, 2.9 + long, .5), .75, K, 5, (.5, .1, 0))
        spike((s + .4, 2.3, 2.3), (s - long * .5, 3.0 + long * .4, 2.6 + long * .5), .5, K, 4)
    gem((6.1, 0, -3.0), (-.1, 0, -1), 1.0, .8, J)
    for k in (-1, 1):
        spike((7.2, k * 1.0, -2.8), (5.2, k * .45, -4.5), .6, K, 5, (.1, k * .55, -.5))
        rod([(5.3, k * .6, -3.2), (3.6, k * 1.5, -3.2), (2.2, k * 1.0, -3.3), (.6, k * 1.9, -3.1)], L, lambda t: .2 * (1 - .6 * t), 4, 6)
    spike((4.9, 0, -3.0), (2.9, 0, -4.4), .6, K, 5, (.2, 0, -.4))


def paint_unending_despair():
    q = Paint(23)
    shell = ramp("040a08", "0c1c18", "183630", "2c5a4e", "4c8c7a", "94d0b8")
    q.leather(A, shell, (), .28)
    q.plate(B, shell, 3, .46, creases=(.68, .82))
    q.cracks(B, CYAN, shell, 3, 9, .013, .7)
    q.horn(K, shell, .1)
    q.jewel(J, CYAN, .85)
    q.light(L, CYAN, .8, .5)
    return q.done()


# ================================================================ chests: the body and one arm
def cuirass(region, out=0.0, sides=22):
    loft([(0, (-.25, 0, 0), 4.5, 2.7, 4), (.10, (.5, 0, 0), 4.95 + out, 2.95, 4), (.34, (3.4, 0, -.12), 5.05 + out, 3.35 + out, 3.6), (.62, (7.0, 0, 0), 4.75 + out, 3.0, 4),
          (.86, (9.6, 0, 0), 4.85 + out, 2.95, 4), (1, (11.4, 0, 0), 5.1 + out, 3.15, 4)], region, sides)


def gargoyle_stoneplate_body():
    cuirass(A)
    loft([(k, (-.75 + 1.7 * k, 0, 0), 3.7 + 1.0 * k, 2.6 + .5 * k + .15 * math.sin(math.pi * k), 3.4, 0, .4) for k in (0, .15, .6, 1)], B, 18)
    for k in (-1, 1):
        # the breast: two thick slabs, cut at an edge
        ribbon([(2.2, k * .15, -3.5), (2.7, k * 2.2, -3.75), (3.0, k * 4.7, -2.9)], (1, 0, 0), D, lambda t: 2.15 - .35 * t, lambda t: .75 - .15 * t, 5, 8)
        for i, s in enumerate((6.0, 7.7, 9.4)):
            ribbon([(s, k * .1, -3.35), (s + .1, k * 1.5, -3.4), (s + .1, k * 3.2, -3.0)], (1, 0, 0), D, lambda t: .88 - .2 * t, lambda t: .42, 4, 6)
        spike((1.0, k * 3.0, 3.0), (-1.4, k * 4.4, 5.6), .95, K, 6, (.7, 0, .5))
    # the gargoyle on the breastbone: brow, horns, muzzle, two embers for eyes
    loft([(0, (1.3, 0, -4.2), .5, .4, 2.4), (.25, (1.9, 0, -4.45), 1.45, .85, 2.6), (.5, (2.8, 0, -4.55), 1.3, 1.0, 2.6), (.8, (3.9, 0, -4.6), .85, .9, 2.4), (1, (4.7, 0, -4.3), .3, .4, 2)], B, 10)
    for k in (-1, 1):
        rod([(1.7, k * 1.1, -4.5), (.6, k * 2.2, -5.0), (-.9, k * 2.4, -4.9), (-1.9, k * 1.7, -5.0)], K, lambda t: .55 * (1 - t) ** .8 + .03, 6, 7)
        ribbon([(2.25, k * .25, -5.35), (2.1, k * .75, -5.35), (1.8, k * 1.25, -5.0)], (1, 0, 0), L, lambda t: .28 * math.sin(math.pi * (.2 + .7 * t)), lambda t: .16, 3, 4)
        spike((4.1, k * .5, -5.1), (5.1, k * .55, -5.3), .22, K, 4)
    for i, s in enumerate((1.2, 3.5, 5.8, 8.0)):
        spike((s, 0, 3.0), (s - 1.1, 0, 5.6 - i * .45), 1.0 - .1 * i, K, 5, (.35, 0, .3))
    ribbon([(10.9, 0, -3.3), (12.4, 0, -3.4), (14.2, 0, -3.0)], (0, 1, 0), D, lambda t: 1.8 * (1 - t ** 2) + .1, lambda t: .35, 4, 6)


def pauldron(region, plates=3, wide=1.0, sides=16, top=-3.5, low=3.6):
    loft([(0, (top, .2, 0), .3, .3, 2, 0), (.10, (top + .12, .3, 0), 1.7 * wide, 1.8 * wide, 2.6, .1), (.22, (top + .8, .4, 0), 3.0 * wide, 2.95 * wide, 3, .3), (.36, (top + 2.2, .5, 0), 3.55 * wide, 3.3 * wide, 3.2, .5),
          (.44, (top + 2.9, .55, 0), 3.75 * wide, 3.45 * wide, 3.2, .6)], region, sides)
    between(((top + 2.0, .5, 0), 3.35 * wide, 3.15 * wide, 3.4, .6), ((low, .15, 0), 2.95 * wide, 2.9 * wide, 3.8, .2), plates - 1, region, sides, .11)


def gargoyle_stoneplate_arm():
    pauldron(C, 3, 1.08)
    for s, z, long in ((-2.9, -1.6, 2.6), (-3.2, .2, 3.6), (-2.9, 1.9, 2.8)):
        spike((s, 1.9, z), (s - long * .75, 2.2 + long * .75, z * 1.25), .95, K, 6, (-.25, .55, 0))
    loft([(k, (5.6 + 3.8 * k, 0, 0), 2.75 + .35 * math.sin(math.pi * k), 2.75 + .35 * math.sin(math.pi * k), 4, -.5 * (1 - k)) for k in (0, .12, .5, .88, 1)], B, 14)
    spike((6.4, 2.8, 0), (4.4, 4.6, .3), .75, K, 5, (.4, .3, 0))


def paint_gargoyle_stoneplate():
    q = Paint(31)
    rock = ramp("22262c", "4a5058", "777f88", "a4abb2", "d0d5d8", "f8faf8")
    ember = ramp("481200", "a83c00", "f07800", "ffa828", "ffe090")
    for region, count, start in ((A, 1, None), (B, 1, None), (C, 3, None), (D, 1, None)):
        q.plate(region, rock, count, .50, marks=16)
        q.cracks(region, ember, rock, 7 if region in (A, C) else 3, 8, .010, .45, start)
    q.horn(K, rock)
    q.light(L, ember, .95, .2)
    return q.done()


def feather(root, tip, bend, across, wide, region=None):
    root, tip = p(*root), p(*tip)
    ribbon([root, (root + tip) / 2 + p(*bend), tip], across, region or D, lambda k: wide * (math.sin(math.pi * (.10 + .84 * k)) ** .6), lambda k: .17 * (1 - .6 * k) + .02, 6, 6)


def guardian_wing_body():
    cuirass(A)
    loft([(k, (-.7 + 1.5 * k, 0, 0), 3.8 + .95 * k, 2.6 + .45 * k + .12 * math.sin(math.pi * k), 3.4, 0, .5) for k in (0, .15, .6, 1)], G, 18)
    # the crystal in its frame over the heart
    gem((3.9, 0, -3.5), (0, 0, -1), 1.6, 1.25, J, 8, 1.0)
    ring_of((3.9, 0, -3.6), (0, 0, -1), 1.85, .42, G, 1.0, 16)
    for a in range(4):
        way = p(math.sin(a * math.pi / 2), math.cos(a * math.pi / 2), 0)
        spike(p(3.9, 0, -3.7) + way * 2.0, p(3.9, 0, -3.9) + way * (4.2 if a == 1 else 3.1), .55, G)
    for k in (-1, 1):
        # a wing worked in gold and white over each breast
        for i in range(4):
            a = math.radians(-38 + i * 21)
            feather((3.6 + i * .4, k * 1.9, -3.75), (3.8 + i * .5 + 3.3 * math.sin(a), k * (1.9 + (3.6 - .35 * i) * math.cos(a)), -3.0 + .1 * i), (-.3, 0, -.65), (1, 0, 0), .75)
        ribbon([(8.0, k * .1, -3.2), (8.5, k * 2.2, -3.3), (7.7, k * 4.7, -2.4)], (1, 0, 0), G, lambda t: .4, lambda t: .22, 5)
        ribbon([(10.0, k * .1, -3.15), (10.4, k * 2.2, -3.2), (9.7, k * 4.8, -2.3)], (1, 0, 0), G, lambda t: .4, lambda t: .22, 5)
        # the wings themselves, half raised: a gold arm, long feathers, short ones over their roots
        joint, wrist = p(1.6, k * 1.6, 3.2), p(-3.6, k * 6.0, 5.2)
        rod([joint, p(-.2, k * 4.4, 4.9), wrist, p(-6.6, k * 7.0, 5.0)], G, lambda t: .62 * (1 - .75 * t), 6, 8)
        for i in range(8):
            t = i / 7
            a = math.radians(-74 + 126 * t ** 1.1)
            long = 9.2 - 4.6 * t ** 1.4
            root = joint + (wrist - joint) * (1 - t) + p(0, 0, .15 + .05 * i)
            feather(root, root + p(math.sin(a), k * math.cos(a) * .92, .30 + .1 * t) * long, (-.5, 0, .5), (1, 0, 0) if abs(math.sin(a)) < .8 else (0, 1, 0), 1.12)
            if i < 7:
                feather(root + p(0, 0, .3), root + p(math.sin(a + .1), k * math.cos(a + .1) * .92, .34) * long * .5 + p(0, 0, .3), (-.3, 0, .3), (1, 0, 0) if abs(math.sin(a)) < .8 else (0, 1, 0), .85, E)


def guardian_wing_arm():
    pauldron(B, 2, 1.0, 16, -3.4, 2.2)
    for i in range(4):
        feather((-1.6 + i * .7, 3.2, 1.2 - i * .2), (-2.2 + i * 1.9, 6.8 - i * .6, 3.4 + i * .1), (-.7, .4, 0), (1, .2, -.3), .95)
    ring_of((-1.2, 3.75, -.6), (-.25, 1, -.1), .95, .26, G, 1, 12)
    gem((-1.2, 3.7, -.6), (-.25, 1, -.1), .82, .5, J)
    loft([(k, (6.0 + 3.0 * k, 0, 0), 2.7 + .25 * math.sin(math.pi * k), 2.7 + .25 * math.sin(math.pi * k), 4, -.5 * (1 - k)) for k in (0, .12, .5, .88, 1)], B, 14)


def paint_guardian_wing():
    q = Paint(32)
    plate = ramp("4a2c08", "8c5c14", "cc9628", "f2c850", "ffeb9c", "fffbe6")
    q.plate(A, plate, 1, .52, creases=(.75,), marks=6)
    at, u, v = sw.area(A)
    for s in (.20, .60, .82):                            # engraved lines that follow the ribs
        off = np.abs(u - s - .05 * np.abs(np.cos(2 * np.pi * (v - .75))))
        q.over(A, off < .010, plate, .10)
        q.over(A, np.abs(off - .018) < .007, plate, .92)
    q.plate(B, plate, 2, .56, WHITE, creases=(.0,), marks=5)
    q.feather(D, WHITE)
    q.feather(E, ramp("7a5a28", "b89858", "e6d8b4", "f8f2e2", "ffffff", "ffffff"))
    q.gold(G, GOLD)
    q.jewel(J, CYAN, .8)
    return q.done()


# ================================================================ helmets
def protean_mask():
    loft([(0, (-9.7, 0, .6), .3, .3, 2), (.10, (-9.5, 0, .5), 2.6, 2.8, 2.6), (.24, (-8.75, 0, .2), 4.7, 4.8, 3.6), (.45, (-6.4, 0, 0), 5.35, 5.35, 4), (.75, (-2.8, 0, 0), 5.3, 5.3, 4), (1, (.1, 0, .2), 5.0, 4.9, 4, 0, .3)], A, 20)
    # the mask: brow, cheeks and a long jaw that stand out from the shell
    loft([(0, (-7.6, 0, -.2), 4.9, 5.4, 3, 0, -.4), (.12, (-7.0, 0, -.3), 5.4, 5.85, 3, 0, -.2), (.42, (-4.4, 0, -.2), 5.35, 5.5, 3.2), (.7, (-2.2, 0, -.2), 5.2, 5.75, 2.8, 0, .4), (1, (.6, 0, -.6), 3.5, 5.3, 2.4, 0, .9)], B, 14, (.585, .915))
    for k in (-1, 1):
        ribbon([(-5.6, k * .5, -5.85), (-6.2, k * 2.6, -5.7), (-7.9, k * 5.0, -4.0)], (1, 0, 0), C, lambda t: .75 * (1 - .45 * t), lambda t: .55 - .2 * t, 5)   # brow
        ribbon([(-4.15, k * .9, -5.85), (-4.55, k * 2.4, -5.65), (-5.4, k * 3.9, -4.95)], (1, 0, 0), L, lambda t: .58 * math.sin(math.pi * (.12 + .8 * t)), lambda t: .3, 5, 6)          # eye
        rod([(-3.4, k * 2.8, -5.45), (-2.2, k * 3.6, -5.2), (-1.2, k * 2.9, -5.6), (.1, k * 2.0, -5.9)], L, lambda t: .2 * (1 - .5 * t), 4, 6)
        rod([(-5.6, k * 4.7, -4.2), (-5.9, k * 5.6, -1.6), (-5.2, k * 5.55, .8), (-6.2, k * 5.4, 3.0)], L, lambda t: .2 * (1 - .6 * t), 4, 7)
        rod([(-1.0, k * 3.9, -4.6), (.8, k * 3.4, -6.1), (1.5, k * 1.8, -7.0), (1.3, k * .7, -7.2)], K, lambda t: .72 * (1 - t) ** .7 + .04, 6, 7)                  # mandible
        for (s, z), long in (((-7.4, -2.6), 3.2), ((-6.3, -.2), 4.6), ((-4.6, 1.6), 3.8), ((-2.6, 2.6), 2.8)):
            spike((s, k * 5.0, z), (s - long * .55, k * (5.0 + long * .55), z + long * .95), .95, K, 5, (-.1, k * .6, 0))
    for i, (s, z, long) in enumerate(((-9.0, -3.2, 2.8), (-9.6, -.8, 3.6), (-9.2, 1.8, 4.0), (-7.4, 4.4, 3.6), (-4.6, 5.1, 2.8))):
        way = p(-.62 + .16 * i, 0, .5 + .13 * i)
        spike((s, 0, z), p(s, 0, z) + way * long, 1.05, K, 5, (-.4, 0, 0))


def paint_protean_mask():
    q = Paint(41)
    chitin = ramp("0a0414", "1c0c34", "341a5c", "54308a", "8458bc", "c8a4ee")
    fire = ramp("500020", "c00848", "ff3070", "ff9ab8", "ffffff")
    q.plate(A, chitin, 4, .42, creases=(.25,), marks=8)
    q.cracks(A, fire, chitin, 3, 9, .010, .7)
    q.plate(B, chitin, 1, .52, creases=(.5,), marks=6)
    q.cracks(B, fire, chitin, 3, 9, .014, .8, (.45, .5))
    q.plate(C, chitin, 1, .60, marks=3)
    q.horn(K, chitin, .1)
    q.light(L, fire, .95, .25)
    return q.done()


def edge_of_night():
    # the hood: closed over the crown, drawn to a point behind, open from the brow down
    loft([(0, (-10.4, 0, 1.4), .3, .3, 2), (.14, (-10.1, 0, 1.0), 2.4, 2.9, 2.4), (.34, (-9.2, 0, .4), 4.7, 5.2, 3), (.62, (-7.8, 0, 0), 5.75, 6.0, 3, 0, .3), (1, (-6.3, 0, -.1), 6.05, 6.45, 2.8, 0, .9)], A, 22)
    loft([(0, (-8.0, 0, .1), 5.5, 5.75, 2.9), (.12, (-6.8, 0, .1), 5.85, 5.95, 2.9), (.35, (-4.2, 0, .3), 6.0, 6.0, 2.8), (.62, (-1.4, 0, .4), 5.95, 5.9, 2.7), (.8, (.2, 0, .4), 6.4, 5.7, 2.6), (1, (2.2, 0, .5), 7.4, 5.2, 2.6, .8)], A, 22, (.865, 1.635))
    rod([(-5.6, 0, 1.6), (-6.6, 0, 5.2), (-6.0, 0, 8.6), (-3.4, 0, 11.0)], A, lambda t: 4.75 * (1 - t) ** .9 + .05, 14, 9)
    # nothing inside but the dark, and two lights in it
    loft([(0, (-7.6, 0, 0), 4.7, 4.66, 4), (1, (.4, 0, 0), 4.7, 4.66, 4)], D, 10, (.55, .95))
    for k in (-1, 1):
        ribbon([(-3.9, k * .9, -4.95), (-4.15, k * 1.9, -4.95), (-4.7, k * 3.0, -4.8)], (1, 0, 0), L, lambda t: .46 * math.sin(math.pi * (.12 + .8 * t)), lambda t: .2, 4, 6)
        rod([(-7.0, 0, -6.95), (-6.6, k * 2.6, -6.2), (-5.4, k * 4.1, -5.0), (-2.6, k * 4.35, -4.55), (.4, k * 4.2, -4.4), (2.4, k * 3.4, -4.8)], G, lambda t: .42, 5, 12)
        # bony fingers that hold it shut
        for i in range(3):
            s = -2.6 + i * 1.5
            rod([(s - .8, k * 6.0, -2.0), (s - .5, k * 5.9, -3.9), (s, k * 4.6, -5.3), (s + .35, k * 3.0, -5.5)], K, lambda t: .58 * (1 - .6 * t) + .16 * (abs((t * 3) % 1 - .5) < .14), 6, 12)
    ribbon([(1.4, 0, -5.0), (3.0, 0, -5.4), (5.4, 0, -4.4)], (0, 1, 0), K, lambda t: .75 * (1 - t ** 1.6) + .03, lambda t: .2, 5)


def paint_edge_of_night():
    q = Paint(42)
    night = ramp("08061a", "18123c", "2c2262", "46388c", "6e5cbc", "b0a0ea")
    lilac = ramp("38208c", "7850e8", "b8a0ff", "f0e8ff", "ffffff")
    q.cloth(A, night, 7, .44, deep=.12)
    q.put(D, ramp("020108", "06040f", "0c0820"), .3 + q.noise(sw.area(D)[1].shape, .3))
    q.cloth(G, ramp("241a58", "463690", "7c68cc", "b4a4f0", "e6deff", "ffffff"), 2, .56)
    q.horn(K, BONE, .1)
    q.light(L, lilac, .95, .1)
    return q.done()


ARMOUR = {
    "protean_mask": (paint_protean_mask, {"head": protean_mask}),
    "edge_of_night": (paint_edge_of_night, {"head": edge_of_night}),
    "gargoyle_stoneplate": (paint_gargoyle_stoneplate, {"body": gargoyle_stoneplate_body, "arm": gargoyle_stoneplate_arm}),
    "guardian_wing": (paint_guardian_wing, {"body": guardian_wing_body, "arm": guardian_wing_arm}),
    "rocketbelt": (paint_rocketbelt, {"body": rocketbelt_body, "leg": rocketbelt_leg}),
    "collectors_pants": (paint_collectors_pants, {"body": collectors_pants_body, "leg": collectors_pants_leg}),
    "unending_despair": (paint_unending_despair, {"body": unending_despair_body, "leg": unending_despair_leg}),
    "mercury_treads": (paint_mercury_treads, {"leg": mercury_treads}),
    "ninja_tabi": (paint_ninja_tabi, {"leg": ninja_tabi}),
    "swifty": (paint_swifty, {"leg": swifty}),
    "berserkers_greaves": (paint_berserkers_greaves, {"leg": berserkers_greaves}),
    "wizards_agony": (paint_wizards_agony, {"leg": wizards_agony}),
    "tasted_blood": (paint_tasted_blood, {"leg": tasted_blood}),
}
