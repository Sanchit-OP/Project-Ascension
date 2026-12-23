"""A small painter for item pictures, by formula (docs/technical/art-guide.md, "Painted items").

Shapes are laid on each other on a canvas eight times finer than needed, each lit from the top left, and brought down to 32 or 64
pixels with hard edges and a dark outline. Coordinates always run 0 to 64, y downward, whatever the final size. The same family as the
combat items' icons, so a component looks like it belongs to what is built from it. Seeded: the same calls give the same bytes.
"""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

FINE = 512
K = FINE / 64


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (1, 3, 5))


def tones(*texts):
    return np.array([rgb(t) for t in texts], float)


def ramp(colours, v):
    v = np.clip(v, 0, 1) * (len(colours) - 1)
    i = np.minimum(v.astype(int), len(colours) - 2)
    return colours[i] + (colours[i + 1] - colours[i]) * (v - i)[..., None]


def curve(points, closed=True, steps=8):
    """A smooth line through the points."""
    p, n, out = np.array(points, float), len(points), []
    for i in range(n if closed else n - 1):
        a, b, c, d = (p[j % n] if closed else p[min(max(j, 0), n - 1)] for j in (i - 1, i, i + 1, i + 2))
        for u in np.linspace(0, 1, steps, endpoint=False):
            out.append(.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3))
    return out if closed else out + [p[-1]]


def along(points, origin=(9, 55), angle=-45):
    """Points of a thing drawn along an axis (first number: how far along, second: to its right) as places on the canvas."""
    c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
    return [(origin[0] + u * c - v * s, origin[1] + u * s + v * c) for u, v in points]


class Painting:
    Y, X = np.mgrid[0:FINE, 0:FINE] / K

    def __init__(self, seed=7):
        self.colour = np.zeros((FINE, FINE, 3))
        self.solid = np.zeros((FINE, FINE), bool)
        self.glow = np.zeros((FINE, FINE), bool)
        self.rng = np.random.default_rng(seed)

    def mask(self, points, smooth=False):
        im = Image.new('L', (FINE, FINE))
        ImageDraw.Draw(im).polygon([(x * K, y * K) for x, y in (curve(points) if smooth else points)], fill=255)
        return np.asarray(im) > 127

    def lay(self, mask, colours, value, lit=False):
        self.colour[mask] = ramp(colours, np.broadcast_to(value, mask.shape))[mask]
        self.solid |= mask
        self.glow[mask] = lit
        return mask

    def round(self, mask, colours, value=.5, bulge=3.0, lit=False, light=.62, grain=.03):
        """A swelling thing: bulge is how far in from its edge it goes on rising."""
        im = Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(bulge * K))
        high = np.asarray(im, float) / 255
        dy, dx = np.gradient(high * bulge * K)
        noise = np.kron(self.rng.random((128, 128)) - .5, np.ones((FINE // 128, FINE // 128)))
        return self.lay(mask, colours, value + light * (dx * .55 + dy * .83) + .10 * (high - .6) + noise * grain, lit)

    def shape(self, points, colours, value=.5, bulge=3.0, smooth=True, lit=False, inside=None, **more):
        m = self.mask(points, smooth)
        return self.round(m if inside is None else m & inside, colours, value, bulge, lit, **more)

    def facet(self, points, colours, v0, v1=None, lit=False, inside=None):
        """A flat face: v0 at its first point, fading to v1 at the point farthest from it."""
        m = self.mask(points)
        if inside is not None:
            m = m & inside
        if v1 is None:
            return self.lay(m, colours, v0, lit)
        (x0, y0), p = points[0], np.array(points, float)
        x1, y1 = p[np.argmax(((p - p[0]) ** 2).sum(1))]
        t = ((self.X - x0) * (x1 - x0) + (self.Y - y0) * (y1 - y0)) / max((x1 - x0) ** 2 + (y1 - y0) ** 2, 1e-6)
        return self.lay(m, colours, v0 + (v1 - v0) * np.clip(t, 0, 1), lit)

    def disc(self, x, y, r, colours, value=.5, bulge=None, lit=False, inside=None, ry=None):
        m = ((self.X - x) / r) ** 2 + ((self.Y - y) / (ry or r)) ** 2 <= 1
        return self.round(m if inside is None else m & inside, colours, value, bulge or r * .5, lit)

    def line(self, points, width, colours, value=.5, lit=False, inside=None, smooth=False, bulge=None):
        im = Image.new('L', (FINE, FINE))
        pts = curve(points, False) if smooth else points
        d = ImageDraw.Draw(im)
        d.line([(x * K, y * K) for x, y in pts], fill=255, width=max(int(width * K), 1), joint='curve')
        m = np.asarray(im) > 127
        return self.round(m if inside is None else m & inside, colours, value, bulge or max(width * .4, .5), lit)

    def limb(self, points, w0, w1, colours, value=.5, lit=False, inside=None, bulge=None):
        """A bent, thinning thing: a branch, a claw. w0 wide at its first point and w1 at its last."""
        im = Image.new('L', (FINE, FINE))
        d, pts = ImageDraw.Draw(im), curve(points, False, 24)
        for i, (x, y) in enumerate(pts):
            r = (w0 + (w1 - w0) * i / (len(pts) - 1)) / 2
            d.ellipse([(x - r) * K, (y - r) * K, (x + r) * K, (y + r) * K], fill=255)
        m = np.asarray(im) > 127
        return self.round(m if inside is None else m & inside, colours, value, bulge or max(w0 * .35, .6), lit)

    def tint(self, mask, colour, strength, lit=None):
        """Light or colour laid over what is there; strength 0 to 1, a number or a field."""
        s = (np.broadcast_to(strength, mask.shape) * mask)[..., None]
        self.colour = self.colour * (1 - s) + np.array(colour, float) * s
        if lit is not None:
            self.glow[mask & (s[..., 0] > lit)] = True

    def blob(self, x, y, r, ry=None, angle=0):
        """A soft round field, 1 in the middle, for tint."""
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        dx, dy = self.X - x, self.Y - y
        return np.exp(-(((dx * c + dy * s) / r) ** 2 + ((dy * c - dx * s) / (ry or r)) ** 2))

    def finish(self, size=64, edge=(16, 10, 14)):
        """The picture and its glow layer, as RGBA images."""
        n = FINE // size
        cells = lambda a: a.reshape(size, n, size, n, -1).sum((1, 3))
        count = cells(self.solid.astype(float))[..., 0]
        colour = cells(self.colour * self.solid[..., None]) / np.maximum(count, 1)[..., None]
        face = np.dstack([colour, np.where(count >= n * n / 2, 255, 0)])
        solid = face[..., 3] > 0
        near = np.zeros_like(solid)
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            near |= np.roll(np.pad(solid, 1), (dy, dx), (0, 1))[1:-1, 1:-1]
        face[near & ~solid] = (*edge, 255)
        lit = cells(self.glow.astype(float))[..., 0] >= n * n / 2
        light = np.where((lit & solid)[..., None], face, 0)
        return tuple(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA') for a in (face, light))
