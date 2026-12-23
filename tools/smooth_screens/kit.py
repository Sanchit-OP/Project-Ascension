"""Drawing kit for the smooth screens: shapes are given as geometry, lit as solid pieces, and only then made small.

Every icon is drawn on a grid of 100 x 100, y down, whatever size it ends up. A piece is a silhouette with an edge
(bevel), an optional dome, engraved lines and bright lines; pieces lie on each other and cast a soft shadow. The light
comes from the top left, as in everything else we draw (docs/technical/art-guide.md). Nothing here is random.
"""
import math

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

WORK = 480                                                 # pixels an icon is worked in
PAD = 12                                                   # room round the grid for outline and glow
LIGHT = np.array([-0.46, -0.62, 0.635])
HALF = (LIGHT + (0, 0, 1)) / np.linalg.norm(LIGHT + (0, 0, 1))
STOPS = np.array([0.0, 0.22, 0.5, 0.78, 1.0, 1.3])         # where a ramp's five colours sit; beyond them, white


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) / 255


def ramp_of(hexes):
    return np.array([rgb(h) for h in hexes] + [np.array([1, 0.985, 0.95])])


def through(ramp, t):
    """The ramp's colour at each strength in t."""
    t = np.clip(t, 0, STOPS[-1])
    return np.stack([np.interp(t, STOPS, ramp[:, i]) for i in range(3)], -1)


def blur(a, units, per):
    return ndimage.gaussian_filter(a, units * per)


# ---------------------------------------------------------------- geometry
def polar(cx, cy, r, deg):
    a = math.radians(deg)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def arc(cx, cy, rx, ry, a0, a1, n=48):
    return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n)))
            for i in range(n + 1)]


def curve(points, closed=False, n=14):
    """A smooth line through the points (Catmull-Rom)."""
    p = [np.array(q, float) for q in points]
    p = [p[-1]] + p + [p[0], p[1]] if closed else [2 * p[0] - p[1]] + p + [2 * p[-1] - p[-2]]
    out = []
    for i in range(1, len(p) - 2):
        a, b, c, d = p[i - 1], p[i], p[i + 1], p[i + 2]
        for k in range(n):
            t = k / n
            out.append(tuple(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)))
    return out if closed else out + [tuple(p[-2])]


def taper(points, widths, smooth=True):
    """A stroke that swells and thins: half widths at the given points."""
    if smooth:
        n = 14
        where = np.linspace(0, len(points) - 1, (len(points) - 1) * n + 1)
        widths = np.interp(where, range(len(points)), widths)
        points = curve(points, n=n)
    left, right = [], []
    for i, (x, y) in enumerate(points):
        ax, ay = points[max(0, i - 1)]
        bx, by = points[min(len(points) - 1, i + 1)]
        d = math.hypot(bx - ax, by - ay) or 1
        nx, ny = -(by - ay) / d, (bx - ax) / d
        left.append((x + nx * widths[i], y + ny * widths[i]))
        right.append((x - nx * widths[i], y - ny * widths[i]))
    return left + right[::-1]


def star(cx, cy, big, small, n=5, turn=-90):
    return [polar(cx, cy, big if i % 2 == 0 else small, turn + i * 180 / n) for i in range(2 * n)]


def flip(points, about=50):
    return [(2 * about - x, y) for x, y in points]


def turned(points, deg, cx=50, cy=50):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [(cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c) for x, y in points]


def rounded(x0, y0, x1, y1, r):
    return (arc(x0 + r, y0 + r, r, r, 180, 270, 10) + arc(x1 - r, y0 + r, r, r, 270, 360, 10)
            + arc(x1 - r, y1 - r, r, r, 0, 90, 10) + arc(x0 + r, y1 - r, r, r, 90, 180, 10))


# ---------------------------------------------------------------- pieces
class Mask:
    """A drawing surface over the padded grid; twice the working size, so that its edges are soft."""

    def __init__(self, work=WORK, grid=100, pad=PAD):
        self.k = 2 * work / (grid + 2 * pad)
        self.pad, self.work = pad, work
        self.image = Image.new('L', (2 * work, 2 * work), 0)
        self.draw = ImageDraw.Draw(self.image)

    def at(self, points):
        return [((x + self.pad) * self.k, (y + self.pad) * self.k) for x, y in points]

    def poly(self, points, value=255):
        self.draw.polygon(self.at(points), fill=value)

    def oval(self, cx, cy, rx, ry=None, value=255):
        ry = rx if ry is None else ry
        self.draw.ellipse(self.at([(cx - rx, cy - ry), (cx + rx, cy + ry)])[0] + self.at([(cx + rx, cy + ry)])[0], fill=value)

    def stroke(self, points, width, value=255):
        self.draw.line(self.at(points), fill=value, width=max(1, round(width * self.k)), joint='curve')
        for x, y in (points[0], points[-1]):
            self.oval(x, y, width / 2, value=value)

    def array(self):
        return np.asarray(self.image.resize((self.work, self.work), Image.BOX), float) / 255


class Piece:
    """tone: 0 to 1, how light it is; bevel: how wide its edge is; dome: how round its face; gem: glass, lit from below."""

    def __init__(self, tone, bevel, dome, gem, ramp, soft, shadow):
        self.tone, self.bevel, self.dome, self.gem, self.ramp, self.soft, self.shadow = tone, bevel, dome, gem, ramp, soft, shadow
        self.shape, self.lines, self.bright = Mask(), Mask(), Mask()

    def poly(self, *shapes):
        for points in shapes:
            self.shape.poly(points)
        return self

    def oval(self, cx, cy, rx, ry=None):
        self.shape.oval(cx, cy, rx, ry)
        return self

    def stroke(self, points, width):
        self.shape.stroke(points, width)
        return self

    def cut(self, *shapes):
        for points in shapes:
            self.shape.poly(points, 0)
        return self

    def cut_oval(self, cx, cy, rx, ry=None):
        self.shape.oval(cx, cy, rx, ry, 0)
        return self

    def cut_stroke(self, points, width):
        self.shape.stroke(points, width, 0)
        return self

    def line(self, points, width=2.2):
        self.lines.stroke(points, width)
        return self

    def shine(self, points, width=2.0):
        self.bright.stroke(points, width)
        return self


def light(mask, per, bevel, dome=0.0, soft=0.8, lines=None, depth=1.8):
    """How a solid with this silhouette takes the light: (diffuse, 0 for a level face; what it mirrors; highlight)."""
    inside = ndimage.distance_transform_edt(mask > 0.5) / per
    t = np.clip(inside / bevel, 0, 1)
    height = bevel * np.sqrt(1 - (1 - t) ** 2) + 0.9 * np.clip(inside / 1.5, 0, 1)     # the edge, and a fine chamfer on it
    if dome:
        deep = inside / max(inside.max(), 1e-6)
        height = height + dome * np.sqrt(np.clip(1 - (1 - deep) ** 2, 0, 1))
    if lines is not None:
        height = height - depth * blur(lines, 0.45, per)
    height = blur(height, soft, per)
    gy, gx = np.gradient(height, 1 / per)
    n = np.stack([-gx, -gy, np.ones_like(gx)], -1)
    n /= np.linalg.norm(n, axis=-1, keepdims=True)
    up = -(n[..., 1] * 0.85 + n[..., 0] * 0.52)
    mirror = 0.55 * np.exp(-((up - 0.62) / 0.20) ** 2) - 0.40 * np.exp(-((up + 0.42) / 0.26) ** 2) + 0.16 * np.exp(-((up + 0.86) / 0.12) ** 2)
    return n @ LIGHT - LIGHT[2], mirror, np.clip(n @ HALF, 0, 1) ** 60


class Icon:
    def __init__(self, ramp, pieces=None):
        self.ramp, self.pieces = ramp, []

    def piece(self, tone=0.5, bevel=5.0, dome=0.0, gem=False, ramp=None, soft=0.8, shadow=1.0):
        self.pieces.append(Piece(tone, bevel, dome, gem, self.ramp if ramp is None else ramp, soft, shadow))
        return self.pieces[-1]

    def draw(self, outline=2.6):
        """Colour (WORK x WORK x 3) and coverage, not yet small."""
        per = WORK / (100 + 2 * PAD)
        colour = np.zeros((WORK, WORK, 3))
        cover = np.zeros((WORK, WORK))
        down = (np.mgrid[0:WORK, 0:WORK][0] / per - PAD) / 100
        for p in self.pieces:
            mask, lines, bright = p.shape.array(), p.lines.array(), p.bright.array()
            if cover.any() and p.shadow:
                cast = ndimage.shift(blur(mask, 2.2, per), (2.4 * per, 1.6 * per), order=1)
                colour *= (1 - 0.6 * p.shadow * cast)[..., None]
            diffuse, mirror, high = light(mask, per, p.bevel, p.dome, p.soft, lines)
            if p.gem:                                      # light falls through and gathers at the far side
                t = 0.9 * p.tone - 0.06 + 0.40 * (down - 0.5) - 0.62 * diffuse
            else:
                t = 0.94 * p.tone - 0.09 + 0.80 * diffuse + 0.70 * mirror + 0.30 * (0.5 - down)
            t = t - 0.26 * blur(lines, 0.4, per)
            face = through(p.ramp, np.clip(t, 0.02, 1.12))
            glint = np.clip(0.8 * (high - 0.45) / 0.55, 0, 1) + 0.42 * blur(bright, 0.9, per)
            face = face + (through(p.ramp, np.full_like(t, 1.12)) - face) * np.clip(glint, 0, 0.92)[..., None]
            colour = colour * (1 - mask[..., None]) + face * mask[..., None]
            cover = cover + mask * (1 - cover)
        if outline:
            ring = np.clip(1.2 - np.maximum(ndimage.distance_transform_edt(cover < 0.5) / per - outline * 0.55, 0) / (outline * 0.45), 0, 1)
            ring = np.where(cover > 0.5, 1, np.minimum(ring, 1))
            dark = self.ramp[0] * 0.55
            total = np.maximum(cover, ring * 0.92)
            share = np.divide(cover, total, out=np.zeros_like(cover), where=total > 0)[..., None]
            colour = colour * share + dark * (1 - share)
            cover = total
        return colour, cover


# ---------------------------------------------------------------- small pictures
def picture(colour, cover, size):
    """The finished picture: made small with its coverage taken into account, colours kept past the edge."""
    a = np.clip(cover, 0, 1)
    planes = [Image.fromarray((colour[..., i] * a).astype(np.float32)).resize((size, size), Image.LANCZOS) for i in range(3)]
    small = np.clip(np.asarray(Image.fromarray(a.astype(np.float32)).resize((size, size), Image.LANCZOS)), 0, 1)
    out = np.stack([np.asarray(p) for p in planes], -1) / np.maximum(small, 1e-4)[..., None]
    return as_image(out, small)


def as_image(colour, cover):
    data = np.concatenate([np.clip(colour, 0, 1), np.clip(cover, 0, 1)[..., None]], -1)
    return Image.fromarray((data * 255 + 0.5).astype(np.uint8), 'RGBA')


def rested(colour):
    """An icon that is only open to choose: quieter, and nearer to slate."""
    grey = (colour @ (0.3, 0.59, 0.11))[..., None]
    return (grey + (colour - grey) * 0.66) * 0.90


def barred(colour):
    grey = (colour @ (0.3, 0.59, 0.11))[..., None]
    return grey * np.array([0.44, 0.46, 0.55]) + 0.02
