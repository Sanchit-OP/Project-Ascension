"""Shapes and paints for tools/generate-worn-models.py, on top of tools/smooth_weapon.py.

Points are (s, f, z) in the pixels of one part of the player's body: s down it, f outward (to the player's left on the head and the body), z backward, so the
front is -z. Round a closed shape v runs from the outer side (0) over the back (.25) and the inner side (.5) to the front (.75).
"""
import math

import numpy as np

import smooth_weapon as sw

S, F, Z = np.eye(3)
ITEM = [16, 23, 40, 99]


def p(*at):
    return np.array(at, float)


def skin(rings, region, closed=True):
    """Quads between rings of points. rings: (u, centre, points)."""
    x, y, w, h = region
    for (k0, c0, a), (k1, c1, b) in zip(rings, rings[1:]):
        u0, u1, n = x + .1 + k0 * (w - .2), x + .1 + k1 * (w - .2), len(a) - 1
        for j in range(n):
            v0, v1 = y + .1 + j / n * (h - .2), y + .1 + (j + 1) / n * (h - .2)
            face = [a[j], a[j + 1], b[j + 1], b[j]]
            sw.quad(face, face, [(u0, v0), (u0, v1), (u1, v1), (u1, v0)], (c0 + c1) / 2)


def rounded(centre, along, across, half_a, half_b, power, sides, arc=(0.0, 1.0)):
    out = []
    for j in range(sides + 1):
        a = 2 * math.pi * (arc[0] + (arc[1] - arc[0]) * j / sides)
        c, s = math.cos(a), math.sin(a)
        out.append(centre + along * half_a * math.copysign(abs(c) ** (2 / power), c) + across * half_b * math.copysign(abs(s) ** (2 / power), s))
    return out


def thinner(rings, sides, least=8):
    if not sw.far:
        return rings, sides
    return rings[::2] + (rings[-1:] if len(rings) % 2 == 0 else []), max(least, sides // 2)


def loft(rows, region, sides=16, arc=(0.0, 1.0)):
    """Rings across the part. rows: (u, (s, f, z), half f, half z, power, tilt, lean): tilt lowers the outer side, lean lowers the front."""
    rows, sides = thinner(rows, sides)
    rings = []
    for u, at, half_f, half_z, power, *more in rows:
        tilt, lean = (list(more) + [0, 0])[:2]
        ring = rounded(p(*at), F, Z, half_f, half_z, power, sides, arc)
        rings.append((u, p(*at), [q + S * (tilt * (q[1] - at[1]) / half_f - lean * (q[2] - at[2]) / half_z) for q in ring]))
    skin(rings, region)


def between(a, b, count, region, sides=16, lip=.08, arc=(0.0, 1.0), over=.14):
    """Overlapping plates from row a to row b (rows as in loft, without u), each flaring at its lower end over the next."""
    for i in range(count):
        rows = []
        for k in (0, .5, .88, 1):
            t = (i + k * (1 + over)) / count
            mix = [np.array(m, float) + (np.array(n, float) - np.array(m, float)) * t for m, n in zip(a, b)]
            flare = 1 + lip * k ** 1.6 - (.05 if k == 1 else 0) + (0 if k else -.02)
            rows.append(((i + k) / count, mix[0], float(mix[1]) * flare, float(mix[2]) * flare, *(float(m) for m in mix[3:])))
        loft(rows, region, sides, arc)


def foot(rows, region, sides=12, floor=12.04, closed=True):
    """Rings along the foot, heel to toe. rows: (u, (s, f, z), half f, half s, power). Nothing goes below the ground."""
    rows, sides = thinner(rows, sides)
    rings = []
    for u, at, half_f, half_s, power in rows:
        ring = rounded(p(*at), F, S, half_f, half_s, power, sides)
        rings.append((u, p(*at), [p(min(q[0], floor), q[1], q[2]) for q in ring]))
    for n in (0, -1) if closed else ():
        u, centre, ring = rings[n]
        rings.insert(0 if n == 0 else len(rings), (u, centre, [centre + (q - centre) * .02 for q in ring]))
    skin(rings, region)


def ribbon(points, across, region, width, thick, steps=6, sides=6):
    """A flat strip along a curve: a feather, a strap, a horn's blade. across is the way its width lies."""
    if sw.far:
        steps, sides = max(2, steps // 2), 4
    across, rings = p(*across), []
    for i in range(steps + 1):
        k = i / steps
        c, t = sw.curve([p(*q) for q in points], k)
        a = across - t * (across @ t)
        a /= np.linalg.norm(a)
        rings.append((k, c, rounded(c, a, np.cross(t, a), max(width(k), .01), max(thick(k), .01), 2, sides)))
    skin(rings, region)


def spike(root, tip, wide, region, sides=5, bend=(0, 0, 0)):
    root, tip = p(*root), p(*tip)
    sw.sweep([root, (root + tip) / 2 + p(*bend), tip], region, sides, lambda k: wide * (1 - k) ** .85 + .015, 4)


def rod(points, region, radius, sides=6, steps=8):
    sw.sweep([p(*q) for q in points], region, sides, radius if callable(radius) else lambda k: radius, steps)


def ring_of(centre, normal, radius, thick, region, squash=1.0, steps=14):
    """A hoop of metal round something."""
    normal = p(*normal) / np.linalg.norm(p(*normal))
    a = np.cross(normal, S if abs(normal @ S) < .8 else F)
    a /= np.linalg.norm(a)
    b = np.cross(normal, a)
    steps, sides = (8, 3) if sw.far else (steps, 5)
    rings = []
    for i in range(steps + 1):
        q = 2 * math.pi * i / steps
        out = a * math.cos(q) + b * math.sin(q) * squash
        c = p(*centre) + out * radius
        rings.append((i / steps, c, [c + thick * (out * math.cos(r) + normal * math.sin(r)) for r in (2 * math.pi * j / sides for j in range(sides + 1))]))
    skin(rings, region)


def gem(centre, normal, radius, height, region, sides=8, squash=1.0):
    """A cut stone, set with its table toward normal."""
    normal = p(*normal) / np.linalg.norm(p(*normal))
    a = np.cross(normal, S if abs(normal @ S) < .8 else F)
    a /= np.linalg.norm(a)
    b = np.cross(normal, a)
    rings = []
    for u, out, up in ((0, 1.0, 0.0), (.45, .92, .55), (.8, .5, 1.0), (1, .01, 1.05)):
        c = p(*centre) + normal * height * up
        rings.append((u, c, [c + radius * out * (a * math.cos(q) + b * math.sin(q) * squash) for q in (2 * math.pi * j / sides for j in range(sides + 1))]))
    skin(rings, region)


def both(build):
    for k in (1, -1):
        build(k)


# ---------------------------------------------------------------- paint
class Paint:
    def __init__(self, seed):
        self.base, self.glow = (np.zeros((sw.SIZE * sw.DETAIL, sw.SIZE * sw.DETAIL, 3)) for _ in range(2))
        self.rng = np.random.default_rng(seed)

    def put(self, region, ramp, value, light=None):
        at, _, _ = sw.area(region)
        self.base[at] = sw.ramp(ramp, value)
        if light is not None:
            self.glow[at] = self.base[at] * np.asarray(light)[..., None]

    def over(self, region, where, ramp, value, light=0.0):
        """Paints on part of a region. light: how much of the colour also glows."""
        at, _, _ = sw.area(region)
        colour = sw.ramp(ramp, np.broadcast_to(value, where.shape).astype(float))
        self.base[at] = np.where(where[..., None], colour, self.base[at])
        if np.any(np.asarray(light) > 0):
            self.glow[at] = np.where(where[..., None], colour * np.broadcast_to(light, where.shape)[..., None], self.glow[at])

    def noise(self, shape, amount):
        n = self.rng.random(shape)
        return (n + np.roll(n, 1, 1) + np.roll(n, 1, 0) - 1.5) * amount

    def plate(self, region, ramp, count=1, light=.46, edge=None, creases=(), marks=8, front=.75):
        """Hammered plates, their lit lips at the lower end. edge: a second ramp for a trimmed lip."""
        at, u, v = sw.area(region)
        along = (u * count) % 1
        value = light + .10 * np.cos(2 * np.pi * (v - front)) - .16 * along + .10 + self.noise(u.shape, .05)
        for where in creases:
            off = np.abs((v - where + .5) % 1 - .5)
            value = np.where(off < .012, value + .20, np.where(off < .03, value - .16, value))
        for _ in range(marks):
            x, y, lean, long = self.rng.random(), self.rng.random(), self.rng.uniform(-1.2, 1.2), self.rng.uniform(.02, .05)
            value = np.where((np.abs((v - y) - lean * (u - x)) < .012) & (np.abs(u - x) < long), value + .13, value)
        value = np.where(along < .07, value - .22, np.where(np.abs(along - .80) < .03, value - .18, value))
        self.put(region, ramp, value)
        self.over(region, along > .88, edge or ramp, .80 - .5 * (along > .97))

    def leather(self, region, ramp, seams=(), light=.44):
        at, u, v = sw.area(region)
        self.put(region, ramp, light + .12 * np.cos(2 * np.pi * (v - .75)) + .06 * np.sin(u * 23 + 3 * np.sin(v * 19)) + self.noise(u.shape, .12))
        for where in seams:
            off = np.abs(v - where)
            self.over(region, off < .02, ramp, .12)
            self.over(region, (np.abs(off - .035) < .012) & ((u * 14) % 1 < .55), ramp, .76)

    def cloth(self, region, ramp, folds=9, light=.42, hem=None, deep=.22):
        at, u, v = sw.area(region)
        self.put(region, ramp, light + deep * np.sin(2 * np.pi * folds * v + 1.6 * np.sin(5 * u)) * (.35 + .65 * u) - .10 * u + self.noise(u.shape, .06))
        if hem is not None:
            self.over(region, u > .90, hem, .55 + .3 * ((v * 40) % 1 < .5))

    def horn(self, region, ramp, dark=.15):
        """Spikes, claws and teeth: dark at the root, light at the point, one ridge down each face."""
        at, u, v = sw.area(region)
        self.put(region, ramp, .30 + .55 * u + .16 * np.abs((v * 5) % 1 - .5) + self.noise(u.shape, .05) - np.where(u < .10, dark, 0))

    def gold(self, region, ramp, beads=0):
        at, u, v = sw.area(region)
        value = .46 + .26 * np.cos(4 * np.pi * v) + .10 * np.sin(2 * np.pi * u) + self.noise(u.shape, .05)
        self.put(region, ramp, value - (np.where((u * beads) % 1 < .16, .26, 0) if beads else 0))

    def feather(self, region, ramp):
        at, u, v = sw.area(region)
        side = np.abs((v * 2) % 1 - .5) * 2             # 0 along the quill, 1 at the vane's edge
        value = .66 + .22 * u - .16 * (np.sin(46 * u + 9 * side) > .55) * (side > .25) + self.noise(u.shape, .05)
        self.put(region, ramp, np.where(side < .14, .38 + .3 * u, value) - np.where(u < .12, .22, 0))

    def jewel(self, region, ramp, light=.6):
        at, u, v = sw.area(region)
        value = .34 + .42 * u + .22 * (((v * 8).astype(int) % 2) == 0) - .12 * ((v * 4).astype(int) % 2)
        self.put(region, ramp, value, light * (.5 + .5 * u))

    def light(self, region, ramp, strength=.6, fade=.5):
        at, u, v = sw.area(region)
        self.put(region, ramp, .78 - .35 * u, strength * (1 - fade * u))

    def cracks(self, region, ramp, dark, count, long=9, wide=.013, glow=.7, start=None, wander=.7, aspect=.4):
        """Lines that branch across a surface, dark lipped and lit from inside. aspect: how long the region is down the part beside its way round."""
        at, u, v = sw.area(region)
        near = np.full(u.shape, 9.0)
        heads = [(*(start or (self.rng.random(), self.rng.random())), self.rng.uniform(0, 2 * math.pi)) for _ in range(count)]
        left = count * 3                                 # so that branches of branches come to an end
        while heads and left:
            left -= 1
            x, y, way = heads.pop()
            for i in range(long):
                way += self.rng.uniform(-wander, wander)
                nx, ny = x + .045 / aspect * math.cos(way), y + .045 * math.sin(way)
                dx, dy = nx - x, ny - y
                t = np.clip(((u - x) * dx * aspect ** 2 + (v - y) * dy) / ((dx * aspect) ** 2 + dy * dy), 0, 1)
                near = np.minimum(near, np.hypot((u - x - t * dx) * aspect, v - y - t * dy) + .0009 * i)
                if self.rng.random() < .13 and len(heads) < 12:
                    heads.append((nx, ny, way + self.rng.choice((-1, 1)) * .9))
                x, y = nx, ny
        self.over(region, near < wide * 2.1, dark, .10)
        self.over(region, near < wide, ramp, np.clip(1 - near / wide * .6, 0, 1), glow)

    def scrolls(self, region, ramp, across=4, down=2, wide=.10):
        """Our own filigree: rows of curling stems."""
        at, u, v = sw.area(region)
        x, y = (u * down) % 1 - .5, (v * across) % 1 - .5
        flip = np.where((v * across).astype(int) % 2 == 0, 1, -1)
        r, a = np.hypot(x, y * 1.15), np.arctan2(y * flip, x)
        curl = np.abs(((a / (2 * np.pi) - r * 3.0) % 1) - .5) < wide * 1.4
        self.over(region, curl & (r < .43) & (r > .07), ramp, .70 - .35 * r)
        self.over(region, r < .065, ramp, .95)

    def done(self):
        return np.clip(self.base, 0, 255).astype(np.uint8), np.clip(self.glow, 0, 255).astype(np.uint8)
