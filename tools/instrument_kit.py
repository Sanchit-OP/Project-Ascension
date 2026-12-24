"""Drawing kit for small instruments seen from close by: machined, inlaid and glazed things on a block's sixteen units.

A thing is described twice from the same numbers. From above it is a relief: outlines with a height, a bevelled edge and a
material, lit as solid pieces under one sky and made small afterwards; that is its picture. Round it goes a mesh with real
edges, turned parts and wires, written as an OBJ file, which NeoForge reads by itself. What a mesh part mirrors is looked up by
the way it faces in a round picture of a polished ball (`ball`), so a turned knob and the relief beside it are one metal.

Units are a block's sixteenths: x to the east, y up, z to the south. The light comes from the top left (docs/technical/art-guide.md).
"""
import math

import numpy as np
from PIL import Image
from scipy import ndimage

STOPS = np.array([0.0, 0.25, 0.5, 0.75, 1.0, 1.4])


def unit(v):
    v = np.asarray(v, float)
    return v / np.linalg.norm(v, axis=-1, keepdims=True)


KEY = unit([-0.42, 0.74, -0.52])


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) / 255


def ramp(*hexes):
    """Five colours, dark to light, and the white they burn out to."""
    return np.array([rgb(h) for h in hexes] + [np.array([1, 0.99, 0.96])])


def through(colours, t):
    t = np.clip(t, 0, STOPS[-1])
    return np.stack([np.interp(t, STOPS, colours[:, i]) for i in range(3)], -1)


BRASS = ramp('#2a1608', '#6b431c', '#b1843f', '#e2bd70', '#fbe9b4')
STEEL = ramp('#14171d', '#3c434e', '#838c99', '#c3cad3', '#f1f4f7')
SILVER = ramp('#3a3833', '#77746b', '#b4b0a3', '#dcd8ca', '#f6f3e8')
DARK = ramp('#07080b', '#12151b', '#232831', '#454d5a', '#a3adbc')


# ---------------------------------------------------------------- light
def surroundings(r):
    """How bright what a mirror sees in direction r is: a pale sky, a wide window at the top left, a dark horizon, a dim floor."""
    up = r[..., 1]
    toward = (r[..., 0] * KEY[0] + r[..., 2] * KEY[2]) / math.hypot(KEY[0], KEY[2])
    out = np.where(up > 0, 0.33 + 0.27 * np.clip(up, 0, 1), 0.33 + 0.12 * np.clip(up, -1, 0))
    out = out + 0.30 * toward * np.sqrt(np.clip(1 - up ** 2, 0, 1))
    out = out - 0.20 * np.exp(-((up + 0.05) / 0.17) ** 2)
    out = out + 0.85 * np.exp(-(1 - r @ KEY) / 0.075)
    return np.clip(out, 0, 1.4)


def mirrored(n, eye=(0, 1, 0)):
    """The direction an eye far away in direction `eye` sees in a mirror that faces n."""
    eye = np.asarray(eye, float)
    return 2 * (n @ eye)[..., None] * n - eye


def noise(size, cells, seed, stretch=(1, 1)):
    """Smooth noise from 0 to 1 that repeats at the picture's edge."""
    rng = np.random.default_rng(seed)
    out, total = np.zeros((size, size)), 0
    for octave in range(4):
        cy, cx = max(1, round(cells * stretch[1] * 2 ** octave)), max(1, round(cells * stretch[0] * 2 ** octave))
        grid = np.pad(rng.random((cy, cx)), ((1, 2), (1, 2)), mode='wrap')
        y, x = np.mgrid[0:size, 0:size]
        out += ndimage.map_coordinates(grid, [y * cy / size + 1, x * cx / size + 1], order=3, mode='nearest') / 2 ** octave
        total += 1 / 2 ** octave
    out /= total
    return np.clip((out - out.min()) / (out.max() - out.min()), 0, 1)


# ---------------------------------------------------------------- outlines: how far a point is outside
def circle(x, z, cx, cz, r):
    return np.hypot(x - cx, z - cz) - r


def box(x, z, cx, cz, hx, hz, r=0.0, turn=0.0):
    c, s = math.cos(math.radians(turn)), math.sin(math.radians(turn))
    a, b = (x - cx) * c + (z - cz) * s, -(x - cx) * s + (z - cz) * c
    a, b = np.abs(a) - hx + r, np.abs(b) - hz + r
    return np.hypot(np.maximum(a, 0), np.maximum(b, 0)) + np.minimum(np.maximum(a, b), 0) - r


def drop(x, z, cx, cz, big, tip, small):
    """The hull of a circle and a smaller one north of it: a drop with its point to the north."""
    px, py, h = np.abs(x - cx), cz - z, cz - tip
    b = (big - small) / h
    a = math.sqrt(1 - b * b)
    k = -b * px + a * py
    return np.where(k < 0, np.hypot(px, py) - big, np.where(k > a * h, np.hypot(px, py - h) - small, px * a + py * b - big))


def polygon(x, z, points):
    d, inside = np.full(x.shape, 1e9), np.zeros(x.shape, bool)
    for (ax, az), (bx, bz) in zip(points, points[1:] + points[:1]):
        ex, ez, wx, wz = bx - ax, bz - az, x - ax, z - az
        t = np.clip((wx * ex + wz * ez) / (ex * ex + ez * ez), 0, 1)
        d = np.minimum(d, np.hypot(wx - ex * t, wz - ez * t))
        inside ^= ((az > z) != (bz > z)) & (x < ex * (z - az) / (ez if ez else 1e-9) + ax)
    return np.where(inside, -d, d)


def stroke(x, z, points, width):
    d = np.full(x.shape, 1e9)
    for (ax, az), (bx, bz) in zip(points, points[1:]):
        ex, ez, wx, wz = bx - ax, bz - az, x - ax, z - az
        t = np.clip((wx * ex + wz * ez) / max(ex * ex + ez * ez, 1e-12), 0, 1)
        d = np.minimum(d, np.hypot(wx - ex * t, wz - ez * t))
    return d - width / 2


def arc(cx, cz, rx, rz, a0, a1, n=20):
    return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cz + rz * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]


def figure(sign, cx, cz, tall):
    """The strokes of an engraved numeral, our own drawing. The box is 0.6 wide for 1 high."""
    w = {
        '0': [arc(.3, .5, .27, .5, 0, 360)], '1': [[(.12, .2), (.34, 0), (.34, 1)]],
        '3': [arc(.27, .25, .27, .25, -150, 90) + arc(.27, .75, .3, .25, -90, 150)],
        '5': [[(.52, 0), (.1, 0), (.07, .44)] + arc(.25, .68, .3, .32, -128, 140)],
        '6': [[(.46, .02), (.08, .55)], arc(.3, .7, .27, .3, 0, 360)],
        '9': [arc(.3, .3, .27, .3, 0, 360), [(.55, .42), (.2, .99)]],
        '2': [arc(.29, .27, .26, .27, -165, 40) + [(.02, 1), (.58, 1)]],
    }[sign]
    return [[(cx + (px - .3) * tall, cz + (pz - .5) * tall) for px, pz in line] for line in w]


def number(text, cx, cz, tall):
    step = .74 * tall
    return [line for i, sign in enumerate(text) for line in figure(sign, cx + (i - (len(text) - 1) / 2) * step, cz, tall)]


# ---------------------------------------------------------------- the relief
class Relief:
    """What is seen from above: `size` pixels for `units` units, worked at `over` times that."""

    def __init__(self, size=512, units=16.0, over=2):
        self.size, self.over, self.n = size, over, size * over
        self.per = self.n / units
        z, x = (np.mgrid[0:self.n, 0:self.n] + .5) / self.per
        self.x, self.z = x, z
        self.height, self.what = np.zeros((self.n, self.n)), np.full((self.n, self.n), -1)
        self.cover = np.zeros((self.n, self.n), bool)
        self.materials, self.grain = [], np.zeros((self.n, self.n))

    def lay(self, d, top, material, bevel=0.2, base=None, dome=0.0):
        """Lays a piece whose outline is d (below 0 inside), its flat face at `top`, its edge rounded over `bevel`."""
        inside = d < 0
        t = np.clip(-d / max(bevel, 1e-6), 0, 1)
        face = top - bevel * (1 - np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1)))
        if dome:
            deep = np.clip(-d / (-d).max(), 0, 1)
            face = face + dome * np.sqrt(1 - (1 - deep) ** 2)
        if base is not None:
            face = np.maximum(face, base)
        self.height = np.where(inside, face, self.height)
        self.what = np.where(inside, len(self.materials), self.what)
        self.cover |= inside
        self.materials.append(material)
        return self

    def sink(self, d, floor, material, bevel=0.12):
        """A pit with a flat floor; its edge is broken by `bevel`."""
        edge = np.clip(d / bevel, 0, 1)
        self.height = np.where(d < 0, floor, np.where(d < bevel, self.height - bevel * (1 - np.sqrt(np.clip(1 - (1 - edge) ** 2, 0, 1))), self.height))
        self.what = np.where(d < 0, len(self.materials), self.what)
        self.materials.append(material)
        return self

    def inlay(self, d, material, proud=0.0):
        """Another material let into the face, level with it."""
        self.what = np.where(d < 0, len(self.materials), self.what)
        self.height = np.where(d < 0, self.height + proud, self.height)
        self.materials.append(material)
        return self

    def engrave(self, d, depth=0.06):
        self.height = self.height - depth * np.clip(-d * self.per / 1.5, 0, 1)
        return self

    def draw(self):
        soft = ndimage.gaussian_filter(self.height, 0.9)
        gz, gx = np.gradient(soft, 1 / self.per)
        n = unit(np.stack([-gx, np.ones_like(gx), -gz], -1))
        open_, lit = self.sky(soft)
        colour = np.zeros((self.n, self.n, 3))
        for i, material in enumerate(self.materials):
            here = self.what == i
            if here.any():
                colour[here] = material(Spot(self.x[here], self.z[here], n[here], open_[here], lit[here], self.height[here]))
        k = self.over
        cover = self.cover.astype(float)
        cover = cover.reshape(self.size, k, self.size, k).mean((1, 3))
        colour = (np.clip(colour, 0, 1) * self.cover[..., None]).reshape(self.size, k, self.size, k, 3).mean((1, 3)) / np.maximum(cover, 1e-6)[..., None]
        return colour, cover

    def sky(self, height):
        """How much of the sky each point sees, and how much of the light's side of it."""
        k = 4                                              # worked four times coarser: shade is soft
        small = height.reshape(self.n // k, k, self.n // k, k).mean((1, 3))
        per, ways, reach = self.per / k, 16, 3.2
        seen, light, weight = np.zeros_like(small), np.zeros_like(small), 0
        for w in range(ways):
            a = 2 * math.pi * w / ways
            dx, dz = math.cos(a), math.sin(a)
            horizon = np.zeros_like(small)
            for step in np.geomspace(1.0, reach * per, 14):
                far = ndimage.shift(small, (-dz * step, -dx * step), order=1, mode='nearest')
                horizon = np.maximum(horizon, (far - small) / (step / per))
            free = 1 / (1 + horizon ** 2)                  # cosine-weighted sky above the horizon
            toward = max(0, (dx * KEY[0] + dz * KEY[2]) / math.hypot(KEY[0], KEY[2]))
            seen += free / ways
            light += free * toward
            weight += toward
        grow = lambda a: ndimage.zoom(a, k, order=1, mode='nearest', grid_mode=True)
        return grow(seen), grow(light / weight)


class Spot:
    """Points of one material: where, how they face, how open they lie to the sky and to the light's side."""

    def __init__(self, x, z, n, open_, lit, y):
        self.x, self.z, self.n, self.open, self.lit, self.y = x, z, n, open_, lit, y

    def shade(self):
        return self.open * (0.55 + 0.45 * self.lit)

    def key(self):
        return np.clip(self.n @ KEY, 0, 1)


def metal(colours, bright=1.0, brushed=None, seed=5):
    """brushed: None, ('round', cx, cz) as on a lathe, or ('along', degrees)."""
    grain = noise(1024, 5, seed, (1, 1))
    lines = np.random.default_rng(seed + 1).random(4096)
    lines = ndimage.gaussian_filter1d(lines, 1.1, mode='wrap')
    lines = (lines - lines.mean()) / lines.std()

    def paint(s):
        e = surroundings(mirrored(s.n))
        if brushed:
            if brushed[0] == 'round':
                dx, dz = s.x - brushed[1], s.z - brushed[2]
                r = np.hypot(dx, dz) + 1e-6
                across, where = (dx / r, dz / r), r
            else:
                a = math.radians(brushed[1])
                across = (np.full(s.x.shape, -math.sin(a)), np.full(s.x.shape, math.cos(a)))
                where = s.x * across[0] + s.z * across[1] + 20
            flat = np.clip((s.n[..., 1] - .93) / .07, 0, 1)
            # light drawn out across the tool marks: the two bright fans of a turned face
            fan = np.abs(across[0] * KEY[0] + across[1] * KEY[2]) / math.hypot(KEY[0], KEY[2])
            e = e + flat * (0.42 * fan ** 3 - 0.13)
            e = e + flat * 0.035 * lines[(where * 110).astype(int) % 4096]
        e = e + 0.05 * (grain[(s.z * 64).astype(int) % 1024, (s.x * 64).astype(int) % 1024] - .5)
        return through(colours, e * bright * (0.30 + 0.70 * s.shade()))
    return paint


def enamel(base, gloss=0.9, seed=9, rays=None):
    """Glass on metal. rays: the middle of a pattern of rays cut into the metal, which shines through."""
    base = rgb(base) if isinstance(base, str) else base
    cloud = noise(1024, 3, seed)

    def paint(s):
        e = surroundings(mirrored(s.n))
        c = cloud[(s.z * 64).astype(int) % 1024, (s.x * 64).astype(int) % 1024]
        body = base * (0.50 + 0.55 * s.key() + 0.12 * (c - .5))[..., None] * s.shade()[..., None]
        if rays:
            dx, dz = s.x - rays[0], s.z - rays[1]
            r, a = np.hypot(dx, dz), np.arctan2(dz, dx)
            cut = np.abs(((a * 72 / (2 * np.pi) + .33 * np.sin(r * 2.6)) % 1) * 2 - 1)      # 72 waving rays
            fan = np.abs(-np.sin(a) * KEY[0] + np.cos(a) * KEY[2]) / math.hypot(KEY[0], KEY[2])
            body = body * (0.86 + 0.30 * cut * (0.35 + 0.65 * fan) + 0.26 * fan ** 4)[..., None]
        glaze = np.clip(e - 0.62, 0, 1) * gloss * 0.75 + 0.05 * e * gloss
        return body + (glaze * s.shade())[..., None] * np.array([.86, .93, 1.0])
    return paint


def wood(dark='#2a1710', mid='#5a3522', light='#8d5a38', turn=0.0, seed=3):
    """Oiled walnut, its grain running along z (or turned)."""
    a, b = noise(1024, 2, seed), noise(1024, 3, seed + 1, (9, 1))
    pores = noise(1024, 6, seed + 2, (22, 1.5))
    colours = np.array([rgb(dark), rgb(mid), rgb(light)])
    c, s_ = math.cos(math.radians(turn)), math.sin(math.radians(turn))

    def paint(s):
        u, v = s.x * c + s.z * s_, -s.x * s_ + s.z * c
        iz, ix = (v * 64).astype(int) % 1024, (u * 64).astype(int) % 1024
        rings = 0.5 + 0.5 * np.sin((u * 1.5 + 3.0 * a[iz, ix]) * 2 * math.pi)
        t = np.clip(0.22 + 0.28 * rings + 0.46 * b[iz, ix], 0, 1)
        t = t - 0.30 * np.clip((pores[iz, ix] - .60) * 5, 0, 1)
        tone = np.stack([np.interp(t, [0, .5, 1], colours[:, i]) for i in range(3)], -1)
        e = surroundings(mirrored(s.n))
        return tone * ((0.52 + 0.62 * s.key()) * s.shade())[..., None] + (np.clip(e - .66, 0, 1) * .42 * s.shade())[..., None]
    return paint


def plain(colour, bright=1.0):
    colour = rgb(colour) if isinstance(colour, str) else colour
    return lambda s: colour * (bright * (0.35 + 0.65 * s.shade()) * (0.75 + 0.3 * s.key()))[..., None]


def garnet(dark='#2a0606', deep='#5c0d0b', shine=0.8):
    """Redstone glass with no light in it."""
    a, b = rgb(dark), rgb(deep)

    def paint(s):
        e = surroundings(mirrored(s.n))
        t = np.clip(1.15 - s.key(), 0, 1)[..., None]
        return (a * (1 - t) + b * t) * (0.5 + 0.7 * s.shade())[..., None] + (np.clip(e - .58, 0, 1) * shine * s.shade())[..., None]
    return paint


# ---------------------------------------------------------------- round pictures: how a polished ball looks
def ball(colour_of, size=64, over=4):
    """A picture of a ball from the front; a mesh part is painted by looking up the way it faces. x right, y up, z to the eye."""
    n = size * over
    y, x = (np.mgrid[0:n, 0:n] + .5) / n * 2 - 1
    x, y = x * 1.02, -y * 1.02
    r = np.hypot(x, y)
    k = np.minimum(1, .999 / np.maximum(r, 1e-6))          # beyond the rim the rim goes on, so that nothing outside is ever seen
    x, y = x * k, y * k
    facing = np.stack([x, y, np.sqrt(np.clip(1 - x * x - y * y, 0, 1))], -1)
    return np.clip(colour_of(facing), 0, 1).reshape(size, over, size, over, 3).mean((1, 3))


def polished(colours, bright=1.0):
    """The same metal as the relief: the ball lies in the picture seen from above, so up in the picture is north."""
    def colour(n):
        above = np.stack([n[..., 0], n[..., 2], -n[..., 1]], -1)
        return through(colours, surroundings(mirrored(above)) * bright)
    return colour


# ---------------------------------------------------------------- the mesh
class Mesh:
    """Faces with a picture position and a direction at each corner, in named groups."""

    def __init__(self):
        self.faces = []                                    # (group, material, corners n x 3, picture n x 2, directions n x 3)

    def face(self, group, material, p, uv, n):
        p, uv, n = np.array(p, float), np.array(uv, float), np.array(n, float)
        area = np.cross(p[1] - p[0], p[2] - p[0]) + (np.cross(p[2] - p[0], p[3] - p[0]) if len(p) == 4 else 0)
        if np.linalg.norm(area) < 1e-9:
            return
        if area @ n.mean(0) < 0:
            p, uv, n = p[::-1], uv[::-1], n[::-1]
        self.faces.append((group, material, p, uv, unit(n)))

    def add(self, other):
        self.faces += other.faces
        return self

    def moved(self, turn=None, by=(0, 0, 0), about=(0, 0, 0)):
        out, turn = Mesh(), np.eye(3) if turn is None else turn
        about, by = np.array(about, float), np.array(by, float)
        out.faces = [(g, m, (p - about) @ turn.T + about + by, uv, n @ turn.T) for g, m, p, uv, n in self.faces]
        return out

    # -- flat pieces with a picture seen from above: uv = place / 16
    def band(self, group, material, a, ya, b, yb, na=None, nb=None, uv=None):
        """Joins two closed outlines (n x 2) at heights ya and yb. Directions are given or taken from the slope."""
        a, b = np.asarray(a, float), np.asarray(b, float)
        count = len(a)
        out = unit(np.stack([np.roll(a, -1, 0)[:, 1] - np.roll(a, 1, 0)[:, 1], -(np.roll(a, -1, 0)[:, 0] - np.roll(a, 1, 0)[:, 0])], -1))
        if ((a - a.mean(0)) * out).sum() < 0:
            out = -out
        if na is None:
            run, rise = np.mean(np.linalg.norm(b - a, axis=1)), ya - yb
            sign = 1 if ((b - a) * out).sum() >= 0 else -1
            slope = unit([rise * sign, run])               # outward part, upward part
            na = nb = np.stack([out[:, 0] * slope[0], np.full(count, slope[1]), out[:, 1] * slope[0]], -1)
        for i in range(count):
            j = (i + 1) % count
            p = [(a[i][0], ya, a[i][1]), (a[j][0], ya, a[j][1]), (b[j][0], yb, b[j][1]), (b[i][0], yb, b[i][1])]
            if uv is None:
                t = [(q[0] / 16, q[2] / 16) for q in p]
            else:
                u0, v0, u1, v1 = uv
                t = [(u0 + (u1 - u0) * i / count, v0), (u0 + (u1 - u0) * (i + 1) / count, v0), (u0 + (u1 - u0) * (i + 1) / count, v1), (u0 + (u1 - u0) * i / count, v1)]
            self.face(group, material, p, t, [na[i], na[j], nb[j], nb[i]])
        return self

    def cap(self, group, material, outline, y, up=1):
        """A flat lid on an outline that its middle can see."""
        outline = np.asarray(outline, float)
        c, count = outline.mean(0), len(outline)
        for i in range(0, count, 2):
            four = [c, outline[i], outline[(i + 1) % count], outline[(i + 2) % count]]
            self.face(group, material, [(q[0], y, q[1]) for q in four], [(q[0] / 16, q[1] / 16) for q in four], [(0, up, 0)] * 4)
        return self

    def sheet(self, group, material, x0, z0, x1, z1, y, uv):
        u0, v0, u1, v1 = uv
        self.face(group, material, [(x0, y, z0), (x0, y, z1), (x1, y, z1), (x1, y, z0)], [(u0, v0), (u0, v1), (u1, v1), (u1, v0)], [(0, 1, 0)] * 4)
        return self

    # -- turned and drawn pieces, painted with a ball's picture
    def lathe(self, group, material, profile, sides, look, at=(0, 0, 0), smooth=True, tilt=None):
        """profile: (radius, height) from the bottom up. tilt: how far each ring faces away from straight up, if not as its shape says."""
        profile, at = np.array(profile, float), np.array(at, float)
        d = np.gradient(profile, axis=0)
        slope = unit(np.stack([d[:, 1], -d[:, 0]], -1)) if tilt is None else np.stack([np.sin(tilt), np.cos(tilt)], -1)
        for k in range(len(profile) - 1):
            step = unit(np.array([profile[k + 1][1] - profile[k][1], -(profile[k + 1][0] - profile[k][0])]))
            ends = (slope[k], slope[k + 1]) if smooth else (step, step)
            for i in range(sides):
                corners, ways = [], []
                for (r, y), s, j in ((profile[k], ends[0], i), (profile[k], ends[0], i + 1), (profile[k + 1], ends[1], i + 1), (profile[k + 1], ends[1], i)):
                    a = 2 * math.pi * j / sides
                    corners.append(at + (r * math.cos(a), y, r * math.sin(a)))
                    ways.append((s[0] * math.cos(a), s[1], s[0] * math.sin(a)))
                self.face(group, material, corners, look(np.array(ways)), ways)
        return self

    def wire(self, group, material, points, radius, sides, look):
        """A round bar along a line of points; radius is a number or one per point."""
        p = np.array(points, float)
        t = unit(np.gradient(p, axis=0))
        side = unit(np.cross(t[0], [0.13, 0.31, 0.94]))
        rings = []
        for i in range(len(p)):
            side = unit(side - t[i] * (side @ t[i]))
            up = np.cross(t[i], side)
            r = radius if np.isscalar(radius) else radius[i]
            ways = [math.cos(2 * math.pi * j / sides) * side + math.sin(2 * math.pi * j / sides) * up for j in range(sides + 1)]
            rings.append(([p[i] + r * w for w in ways], ways))
        for (pa, na), (pb, nb) in zip(rings, rings[1:]):
            for j in range(sides):
                ways = [na[j], na[j + 1], nb[j + 1], nb[j]]
                self.face(group, material, [pa[j], pa[j + 1], pb[j + 1], pb[j]], look(np.array(ways)), ways)
        return self

    def obj(self, library, groups=None):
        """The file's text. Corners are shared, numbers are short, and the order is always the same."""
        lists, index = {'v': [], 'vt': [], 'vn': []}, {'v': {}, 'vt': {}, 'vn': {}}

        def place(kind, values, digits):
            key = tuple(round(float(v), digits) + 0.0 for v in values)
            if key not in index[kind]:
                lists[kind].append(kind + ' ' + ' '.join('%g' % v for v in key))
                index[kind][key] = len(lists[kind])
            return index[kind][key]
        body, last = [], (None, None)
        for group, material, p, uv, n in sorted(self.faces, key=lambda f: (f[0], f[1])):
            if groups is not None and group not in groups:
                continue
            if group != last[0]:
                body.append('g ' + group)
            if (group, material) != last:
                body.append('usemtl ' + material)
            last = (group, material)
            body.append('f ' + ' '.join('%d/%d/%d' % (place('v', a / 16, 5), place('vt', b, 5), place('vn', c, 3)) for a, b, c in zip(p, uv, n)))
        return '\n'.join(['mtllib ' + library] + lists['v'] + lists['vt'] + lists['vn'] + body) + '\n'


def look_of(rect, eye=(0, 1, 0), north=(0, 0, -1)):
    """Where a part that faces n finds itself in the ball's picture at rect (u0, v0, u1, v1), for an eye in direction `eye`."""
    eye = unit(eye)
    right = unit(np.cross(north, eye))
    up = np.cross(eye, right)
    u0, v0, u1, v1 = rect

    def look(n):
        n = unit(n)
        a, b, c = n @ right, n @ up, n @ eye
        k = np.where(c < 0, 1 / np.maximum(np.hypot(a, b), 1e-6), 1) * .97      # what faces away takes the rim
        return np.stack([u0 + (u1 - u0) * (.5 + .5 * a * k), v0 + (v1 - v0) * (.5 - .5 * b * k)], -1)
    return look


def ring(cx, cz, r, count, start=0.0):
    a = np.radians(start) + 2 * np.pi * np.arange(count) / count
    return np.stack([cx + r * np.cos(a), cz + r * np.sin(a)], -1)


def rounded(cx, cz, hx, hz, r, corner=5):
    out = []
    for sx, sz, a0 in ((1, 1, 0), (-1, 1, 90), (-1, -1, 180), (1, -1, 270)):
        out += arc(cx + sx * (hx - r), cz + sz * (hz - r), r, r, a0, a0 + 90, corner)
    return np.array(out)


def dropped(cx, cz, big, tip, small, count=48, point=6):
    """The outline of `drop`."""
    b = math.degrees(math.asin((big - small) / (cz - tip)))
    return np.array(arc(cx, tip, small, small, -90 - (90 - b), -90 + (90 - b), point) + arc(cx, cz, big, big, -b, 180 + b, count))


# ---------------------------------------------------------------- looking at it without the game
def photograph(mesh, pictures, eye, target, size=(640, 480), fov=45, over=2, ground=(.36, .37, .39), up=(0, 1, 0), lit=()):
    """The mesh as the game would draw it: pictures by material (h x w x 4, 0 to 1), nearest texel, the clear ones last and far to near."""
    w, h = size[0] * over, size[1] * over
    eye, target = np.array(eye, float), np.array(target, float)
    f = unit(target - eye)
    r = unit(np.cross(f, up))
    u = np.cross(r, f)
    k = h / 2 / math.tan(math.radians(fov) / 2)
    image, depth = np.ones((h, w, 3)) * ground, np.full((h, w), 1e9)
    faces = []
    for group, material, p, uv, n in mesh.faces:
        d = p - eye
        q = np.stack([d @ r, d @ u, d @ f], -1)
        clear = pictures[material][..., 3].min() < .999
        if q[:, 2].min() > .2 and (clear or np.cross(p[1] - p[0], p[2] - p[0]) @ (eye - p[0]) > -1e-6 or len(p) == 4):
            faces.append((clear, -q[:, 2].mean() if clear else 0, material, q, uv))
    faces.sort(key=lambda x: (x[0], x[1]))
    for clear, _, material, q, uv in faces:
        tex = pictures[material]
        sx, sy, iz = w / 2 + q[:, 0] / q[:, 2] * k, h / 2 - q[:, 1] / q[:, 2] * k, 1 / q[:, 2]
        for tri in ((0, 1, 2), (0, 2, 3))[:len(q) - 2]:
            (ax, bx, cx), (ay, by, cy), (za, zb, zc), t = sx[list(tri)], sy[list(tri)], iz[list(tri)], uv[list(tri)]
            area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
            if abs(area) < 1e-9 or area > 0:               # turned away from the eye
                continue
            x0, x1 = max(int(min(ax, bx, cx)), 0), min(int(max(ax, bx, cx)) + 2, w)
            y0, y1 = max(int(min(ay, by, cy)), 0), min(int(max(ay, by, cy)) + 2, h)
            if x1 <= x0 or y1 <= y0:
                continue
            gy, gx = np.mgrid[y0:y1, x0:x1] + .5
            wb = ((gx - ax) * (cy - ay) - (gy - ay) * (cx - ax)) / area
            wc = ((bx - ax) * (gy - ay) - (by - ay) * (gx - ax)) / area
            wa = 1 - wb - wc
            z = wa * za + wb * zb + wc * zc
            hit = (wa >= -1e-7) & (wb >= -1e-7) & (wc >= -1e-7) & (1 / np.maximum(z, 1e-9) < depth[y0:y1, x0:x1] - 1e-5)
            if not hit.any():
                continue
            st = (wa[..., None] * za * t[0] + wb[..., None] * zb * t[1] + wc[..., None] * zc * t[2])[hit] / z[hit][:, None]
            c = tex[np.clip((st[:, 1] * tex.shape[0]).astype(int), 0, tex.shape[0] - 1), np.clip((st[:, 0] * tex.shape[1]).astype(int), 0, tex.shape[1] - 1)]
            part = image[y0:y1, x0:x1]
            if clear:
                part[hit] = part[hit] * (1 - c[:, 3:]) + c[:, :3] * c[:, 3:]
            else:
                solid = c[:, 3] > .5
                where = np.argwhere(hit)[solid]
                part[where[:, 0], where[:, 1]] = c[solid, :3]
                depth[y0:y1, x0:x1][where[:, 0], where[:, 1]] = (1 / z[hit])[solid]
    small = image.reshape(size[1], over, size[0], over, 3).mean((1, 3))
    return Image.fromarray((np.clip(small, 0, 1) * 255).round().astype(np.uint8))


def picture(colour, cover=None):
    cover = np.ones(colour.shape[:2]) if cover is None else cover
    return Image.fromarray((np.clip(np.dstack([colour, cover]), 0, 1) * 255).round().astype(np.uint8), 'RGBA')
