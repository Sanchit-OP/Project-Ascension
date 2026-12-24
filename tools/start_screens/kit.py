"""The shared drawing kit for the start-screen mock-ups (docs/technical/start-screens.md).

Everything here is ours: planets, stars and lettering are made from seeded noise and vector shapes. The
only fonts are the two Barlow files the HUD already ships (SIL Open Font Licence). Light is added in linear
space and turned into a picture once, at the end, with a little seeded dither so dark skies do not band.
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'design', 'start-screens')
FRAMES = os.path.join(OUT, 'frames')
FONT_DIR = os.path.join(ROOT, 'modules/hud/src/main/resources/assets/ascension_hud/font')
WORLDS_TEX = os.path.join(ROOT, 'modules/worlds/src/main/resources/assets/ascension_worlds/textures')
W, H = 1920, 1080
SS = 2                                   # interface shapes are drawn at twice the size, then reduced


# --- colour ------------------------------------------------------------------------------------------

def lin(c):
    return (np.asarray(c, np.float32) / 255.0) ** 2.2


def canvas(colour=(3, 4, 8)):
    c = np.empty((H, W, 3), np.float32)
    c[:] = lin(colour)
    return c


def develop(c, seed=11):
    c = np.clip(c, 0, None)
    c = np.where(c < 0.7, c, 0.7 + 0.3 * (1 - np.exp(-(c - 0.7) / 0.3)))     # a soft shoulder for the sun
    out = np.clip(c, 0, 1) ** (1 / 2.2) * 255
    out += np.random.default_rng(seed).random(out.shape[:2], np.float32)[..., None] - 0.5
    return Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8))


def undevelop(img):
    return lin(np.asarray(img.convert('RGB'), np.float32))


# --- noise -------------------------------------------------------------------------------------------

def _hash(x, y, z, seed):
    with np.errstate(over='ignore'):
        h = (x.astype(np.uint32) * np.uint32(374761393) + y.astype(np.uint32) * np.uint32(668265263)
             + z.astype(np.uint32) * np.uint32(2246822519) + np.uint32(seed * 3266489917 & 0xFFFFFFFF))
        h = (h ^ (h >> np.uint32(13))) * np.uint32(1274126177)
        h = h ^ (h >> np.uint32(16))
    return h.astype(np.float32) / 4294967296.0


def noise(p, seed):
    i = np.floor(p).astype(np.int64)
    f = (p - i).astype(np.float32)
    f = f * f * (3 - 2 * f)
    x, y, z = i[..., 0], i[..., 1], i[..., 2]
    fx, fy, fz = f[..., 0], f[..., 1], f[..., 2]

    def edge(dy, dz):
        a, b = _hash(x, y + dy, z + dz, seed), _hash(x + 1, y + dy, z + dz, seed)
        return a + (b - a) * fx
    a = edge(0, 0) + (edge(1, 0) - edge(0, 0)) * fy
    b = edge(0, 1) + (edge(1, 1) - edge(0, 1)) * fy
    return a + (b - a) * fz


def fbm(p, octaves, seed):
    total, amp, norm = 0.0, 0.5, 0.0
    for o in range(octaves):
        total = total + amp * noise(p * (2.03 ** o) + 17.7 * o, seed + o)
        norm += amp
        amp *= 0.5
    return total / norm


def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


# --- the worlds --------------------------------------------------------------------------------------

def blocks(d, n):
    """The direction of the middle of the block a direction falls in: a sphere laid out as a cube of n x n x 6."""
    a = np.abs(d)
    axis = np.argmax(a, axis=-1)
    major = np.take_along_axis(d, axis[..., None], -1)[..., 0]
    q = d / np.abs(major)[..., None]
    c = (np.floor(np.arctan(q) * (4 / math.pi) * n / 2) + 0.5) * 2 / n
    c = np.tan(np.clip(c, -1, 1) * math.pi / 4)
    np.put_along_axis(c, axis[..., None], np.sign(major)[..., None], -1)
    return (c / np.linalg.norm(c, axis=-1, keepdims=True)).astype(np.float32)


def ramp(t, stops):
    t = np.clip(t, 0, 1) * (len(stops) - 1)
    i = np.minimum(t.astype(int), len(stops) - 2)
    s = np.stack([lin(c) for c in stops])
    f = (t - i)[..., None]
    return s[i] * (1 - f) + s[i + 1] * f


# The planets in the game's skies are drawn from these too (tools/generate-planet-faces.py), so a menu planet is the planet you fly to.
def earth(c, seed=5):
    land = fbm(c * 1.55 + 3.1, 5, seed)
    wet = fbm(c * 2.4 - 8.0, 3, seed + 20)
    lat = np.abs(c[..., 1])
    col = ramp((land - 0.28) / 0.23, [(12, 32, 84), (18, 46, 108), (28, 72, 150), (52, 118, 178)])
    ground = ramp(wet * 1.7 - 0.3, [(204, 180, 124), (120, 146, 80), (74, 128, 60), (40, 88, 44)])
    ground = np.where((land > 0.63)[..., None], lin((120, 108, 92)), ground)
    ground = np.where((land > 0.69)[..., None], lin((214, 218, 220)), ground)
    col = np.where((land > 0.515)[..., None], ground, col)
    ice = lat + 0.16 * (fbm(c * 5, 2, seed + 40) - 0.5) > 0.86
    col = np.where(ice[..., None], lin((226, 236, 242)), col)
    swirl = c * np.array([1.7, 3.4, 1.7], np.float32) + 0.9 * fbm(c * 2.2, 2, seed + 60)[..., None]
    cloud = step(0.54, 0.68, fbm(swirl, 4, seed + 70))
    col = col * (1 - 0.86 * cloud[..., None]) + lin((244, 248, 252)) * 0.86 * cloud[..., None]
    return col, np.where((land > 0.53)[..., None], lin((255, 186, 96)), 0) * (1 - cloud[..., None])


def moon(c, seed=14):
    base = fbm(c * 1.5 + 1.3, 4, seed)
    sea = step(0.52, 0.56, base)
    grain = fbm(c * 9, 3, seed + 9)
    col = ramp(grain, [(178, 176, 170), (206, 204, 196), (224, 222, 214)]) * (1 - sea[..., None]) \
        + ramp(grain, [(98, 102, 116), (118, 122, 136), (132, 136, 148)]) * sea[..., None]
    rng = np.random.default_rng(seed)
    for k in range(90):
        d = rng.normal(size=3)
        d /= np.linalg.norm(d)
        r = 0.022 + 0.15 * rng.random() ** 4
        a = np.arccos(np.clip(c @ d.astype(np.float32), -1, 1)) / r
        col = np.where((a < 0.78)[..., None], col * 0.66, col)
        lip = 0.42 * (0.55 + 0.45 * np.sign(c @ unit((-0.7, 0.7, 0.1))  - d @ unit((-0.7, 0.7, 0.1))))
        col = np.where(((a >= 0.78) & (a < 1.0))[..., None], col * (1 - lip[..., None]) + lin((238, 236, 228)) * lip[..., None], col)
    return col, np.zeros_like(col)


def burning(c, seed=33):
    g = fbm(c * 2.0, 5, seed)
    col = ramp((g - 0.3) * 2.4, [(46, 17, 17), (60, 23, 21), (88, 37, 31), (112, 22, 25), (64, 56, 52)])
    forest = fbm(c * 1.6 - 5, 3, seed + 30) > 0.61
    col = np.where(forest[..., None], ramp(g, [(16, 70, 72), (24, 96, 94)]), col)
    vein = 1 - np.abs(fbm(c * 2.3 + 9, 4, seed + 50) - 0.5) * 2
    hot = step(0.93, 0.995, vein) * (~forest)
    pool = step(0.63, 0.7, fbm(c * 1.9 + 21, 4, seed + 80)) * (~forest)
    hot = np.maximum(hot * 0.8, pool)
    return col, ramp(hot, [(0, 0, 0), (138, 42, 12), (232, 112, 30), (255, 204, 118)]) * step(0.02, 0.3, hot)[..., None]


SURFACE = {'earth': earth, 'moon': moon, 'burning': burning}
AIR = {'earth': ((86, 158, 255), 1.0), 'moon': ((150, 156, 170), 0.0), 'burning': ((255, 96, 42), 0.42)}


def turn(yaw, pitch):
    a, b = math.radians(yaw), math.radians(pitch)
    ry = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    rx = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    return (ry @ rx).astype(np.float32)


def unit(v):
    v = np.asarray(v, np.float32)
    return v / np.linalg.norm(v)


def planet(img, kind, cx, cy, r, sun, n=64, yaw=0, pitch=0, ambient=0.012, gain=1.0, lights=1.0, relief=0.10, haze=1.0):
    """One world: block-shaped detail, smooth light, a thin line of air. `sun` points from it to the sun (z to us)."""
    sun = unit(sun)
    air, thick = AIR[kind]
    pad = int(r * 0.16 + 30) if thick else 3
    x0, x1 = max(0, int(cx - r - pad)), min(W, int(cx + r + pad) + 1)
    y0, y1 = max(0, int(cy - r - pad)), min(H, int(cy + r + pad) + 1)
    if x0 >= x1 or y0 >= y1:
        return img
    ys, xs = np.mgrid[y0:y1, x0:x1].astype(np.float32)
    x, y = (xs + 0.5 - cx) / r, (cy - ys - 0.5) / r
    rad = np.sqrt(x * x + y * y)
    part = img[y0:y1, x0:x1]
    if thick:                                             # the glow outside the edge
        edge = np.stack([x, y, np.zeros_like(x)], -1) / np.maximum(rad, 1e-6)[..., None]
        day = step(-0.30, 0.42, edge @ sun)
        out = np.exp(-np.maximum(rad - 1, 0) / (0.010 + 0.5 / r)) * 0.62 + np.exp(-np.maximum(rad - 1, 0) / 0.042) * 0.15
        warm = lin(air) * day[..., None] + lin((255, 128, 58)) * (step(-0.42, -0.08, edge @ sun) * (1 - day))[..., None] * 0.5
        part += warm * (out * thick * (rad > 0.985))[..., None]
    m = rad < 1 + 1 / r
    if not m.any():
        return img
    xi, yi, ri = x[m], y[m], np.minimum(rad[m], 0.9999)
    s = ri / np.maximum(rad[m], 1e-6)
    d = np.stack([xi * s, yi * s, np.sqrt(1 - ri * ri)], -1).astype(np.float32)
    cell = blocks(d @ turn(yaw, pitch), n)
    col, glow = SURFACE[kind](cell)
    ndl = d @ sun
    tilt = (_hash(*[np.floor(cell[..., k] * 4000).astype(np.int64) for k in range(3)], 3) - 0.5) * relief
    day = step(-0.06, 0.55, ndl) * np.clip(ndl * 1.15 + 0.12, 0, 1) * (1 + tilt)
    body = col * (ambient + day * gain)[..., None]
    if thick:
        rim = (1 - d[..., 2]) ** (3.2 + 5 * (1 - haze))
        body = body * (1 - 0.6 * rim * thick)[..., None] + lin(air) * (rim * step(-0.12, 0.5, ndl) * 0.95 * thick * haze)[..., None]
        dusk = np.exp(-((ndl - 0.02) / 0.075) ** 2)
        body = body + lin((255, 116, 52)) * (dusk * 0.17 * thick * haze * (0.35 + rim))[..., None]
    if kind == 'earth':                                   # villages: small lamps, in groups, only at night
        spot = np.floor((d @ turn(yaw, pitch)) * r * 0.36).astype(np.int64)
        near = step(0.56, 0.74, fbm((d @ turn(yaw, pitch)) * 13, 2, 91))
        lamp = _hash(spot[..., 0], spot[..., 1], spot[..., 2], 9) > 1 - 0.16 * near
        glow = glow * (lamp * (1 - step(-0.12, 0.10, ndl)) * 0.8)[..., None]
    body = body + glow * lights
    cover = np.clip((1 - rad[m]) * r + 0.5, 0, 1)[..., None]
    part[m] = part[m] * (1 - cover) + body * cover
    return img


def stars(img, seed, count=1500, top=0.9, tint=True):
    rng = np.random.default_rng(seed)
    xs, ys = rng.random(count) * (W - 6) + 3, rng.random(count) * (H - 6) + 3
    mag = rng.random(count) ** 9 * top + 0.05
    for x, y, m, t in zip(xs, ys, mag, rng.random(count)):
        c = lin([(255, 255, 255), (190, 214, 255), (255, 226, 190)][int(t * 3) if tint else 0]) * m
        i, j = int(y), int(x)
        img[i, j] += c
        if m > 0.32:
            for di, dj in ((0, 1), (1, 0), (0, -1), (-1, 0)):
                img[i + di, j + dj] += c * 0.3
    return img


def glow(img, cx, cy, radius, colour, k=1.0, sx=1.0, sy=1.0, power=2.0):
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((xs - cx) / sx) ** 2 + ((ys - cy) / sy) ** 2) / radius
    img += lin(colour) * (k * np.exp(-d ** (2 / power) * 2.2))[..., None]
    return img


def belt(img, cx, cy, width, seed=8, tilt=0.26, count=900, sun=(0.6, -0.5, 0.4), k=1.0):
    """The End from space: tumbling rocks on a flat ring round a bright core."""
    rng = np.random.default_rng(seed)
    glow(img, cx, cy, width * 0.24, (190, 130, 255), 0.55 * k, 1.0, 0.5)
    lay = Image.new('RGBA', (int(width * 2.6), int(width * 1.3)), (0, 0, 0, 0))
    s, d = 2, None
    lay = lay.resize((lay.width * s, lay.height * s))
    d = ImageDraw.Draw(lay)
    ox, oy = lay.width / 2, lay.height / 2
    rocks = sorted(((math.sin(a), a, rng.random(), rng.random(), rng.random()) for a in rng.random(count) * 2 * math.pi))
    for dep, a, q, t, v in rocks:
        rr = width * (0.42 + 0.58 * q ** 0.8) * s
        x, y = ox + math.cos(a) * rr, oy + math.sin(a) * rr * tilt + (v - 0.5) * width * 0.05 * s
        size = width * (0.004 + 0.03 * t ** 5) * s * (1 + 0.35 * dep)
        pts = [(x + math.cos(u + t * 6) * size * f, y + math.sin(u + t * 6) * size * f * 0.85)
               for u, f in zip(np.linspace(0, 2 * math.pi, 7)[:-1], 0.7 + 0.5 * rng.random(6))]
        l = 0.45 + 0.55 * v
        d.polygon(pts, fill=(int(150 * l), int(122 * l), int(196 * l), 255))
        d.polygon([(px * 0.55 + (x + size * 0.3 * sun[0]) * 0.45, py * 0.55 + (y - size * 0.3 * sun[1]) * 0.45) for px, py in pts],
                  fill=(int(206 * l), int(184 * l), int(238 * l), 255))
    lay = lay.resize((lay.width // s, lay.height // s), Image.LANCZOS)
    paste(img, lay, cx - lay.width / 2, cy - lay.height / 2, k)
    glow(img, cx, cy, width * 0.07, (255, 236, 255), 1.1 * k, 1.0, 0.7)
    return img


def paste(img, layer, x, y, k=1.0):
    x, y = int(round(x)), int(round(y))
    a = np.asarray(layer.convert('RGBA'), np.float32)
    x0, y0, x1, y1 = max(0, x), max(0, y), min(W, x + a.shape[1]), min(H, y + a.shape[0])
    if x0 >= x1 or y0 >= y1:
        return
    a = a[y0 - y:y1 - y, x0 - x:x1 - x]
    al = a[..., 3:4] / 255 * k
    img[y0:y1, x0:x1] = img[y0:y1, x0:x1] * (1 - al) + lin(a[..., :3]) * al


# --- interface ---------------------------------------------------------------------------------------

_fonts = {}


def font(size, bold=False):
    key = (round(size * SS), bold)
    if key not in _fonts:
        _fonts[key] = ImageFont.truetype(os.path.join(FONT_DIR, 'barlow_semibold.ttf' if bold else 'barlow_regular.ttf'), key[0])
    return _fonts[key]


class Ui:
    """A see-through layer over the picture. Coordinates are pixels of the 1920 x 1080 screen."""

    def __init__(self, size=(W, H)):
        self.size = size
        self.img = Image.new('RGBA', (size[0] * SS, size[1] * SS), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)
        self.lay = Image.new('RGBA', self.img.size, (0, 0, 0, 0))      # a scratch layer, wiped after each use

    def _over(self, draw):
        draw(ImageDraw.Draw(self.lay))
        box = self.lay.getbbox()
        if box:                                               # only the part that was drawn on is laid over
            self.img.alpha_composite(self.lay, box[:2], box)
            self.lay.paste((0, 0, 0, 0), box)
            self.d = ImageDraw.Draw(self.img)

    def width(self, s, size, bold=False, track=0.0):
        f = font(size, bold)
        return (sum(f.getlength(ch) for ch in s) + track * SS * (len(s) - 1)) / SS if track else f.getlength(s) / SS

    def text(self, x, y, s, size, colour=(244, 246, 250), bold=False, track=0.0, anchor='l', alpha=255, shadow=0):
        """`y` is the middle of the capitals."""
        f = font(size, bold)
        w = self.width(s, size, bold, track)
        x = x - (w if anchor == 'r' else w / 2 if anchor == 'm' else 0)
        base = (y + size * 0.35) * SS

        def go(d):
            for dx, fill in ((1, (0, 0, 0, shadow)), (0, tuple(colour) + (alpha,))):
                if dx and not shadow:
                    continue
                px = x * SS + dx * 2
                if not track:
                    d.text((px, base + dx * 3), s, font=f, fill=fill, anchor='ls')
                    continue
                for ch in s:
                    d.text((px, base + dx * 3), ch, font=f, fill=fill, anchor='ls')
                    px += f.getlength(ch) + track * SS
        self._over(go) if alpha < 255 or shadow else go(self.d)
        return x + w

    def line(self, pts, colour, width=1.0, alpha=255):
        self._over(lambda d: d.line([(px * SS, py * SS) for px, py in pts], fill=tuple(colour) + (alpha,),
                                    width=max(1, round(width * SS)), joint='curve'))

    def rect(self, x0, y0, x1, y1, fill=None, alpha=255, r=0, edge=None, edge_alpha=255, width=1.0):
        self._over(lambda d: d.rounded_rectangle([x0 * SS, y0 * SS, x1 * SS, y1 * SS], r * SS,
                                                 fill=tuple(fill) + (alpha,) if fill else None,
                                                 outline=tuple(edge) + (edge_alpha,) if edge else None,
                                                 width=max(1, round(width * SS)) if edge else 0))

    def arc(self, cx, cy, r, a0, a1, colour, width=1.0, alpha=255):
        b = [(cx - r) * SS, (cy - r) * SS, (cx + r) * SS, (cy + r) * SS]
        self._over(lambda d: d.arc(b, a0, a1, fill=tuple(colour) + (alpha,), width=max(1, round(width * SS))))

    def disc(self, cx, cy, r, colour, alpha=255):
        b = [(cx - r) * SS, (cy - r) * SS, (cx + r) * SS, (cy + r) * SS]
        self._over(lambda d: d.ellipse(b, fill=tuple(colour) + (alpha,)))

    def poly(self, pts, colour, alpha=255):
        self._over(lambda d: d.polygon([(px * SS, py * SS) for px, py in pts], fill=tuple(colour) + (alpha,)))

    def image(self, im, x, y, w=None, h=None, alpha=1.0, smooth=True):
        im = im.convert('RGBA').resize((round((w or im.width) * SS), round((h or im.height) * SS)),
                                       Image.LANCZOS if smooth else Image.NEAREST)
        if alpha < 1:
            im.putalpha(im.getchannel('A').point(lambda v: int(v * alpha)))
        self.img.alpha_composite(im, (round(x * SS), round(y * SS)))
        self.d = ImageDraw.Draw(self.img)

    def bloom(self, radius, k=1.0):
        """Adds a soft copy of everything drawn so far underneath it."""
        g = self.img.filter(ImageFilter.GaussianBlur(radius * SS))
        g.putalpha(g.getchannel('A').point(lambda v: min(255, int(v * k))))
        g.alpha_composite(self.img)
        self.img = g
        self.d = ImageDraw.Draw(self.img)

    def over(self, picture):
        small = self.img.resize(self.size, Image.LANCZOS)
        out = picture.convert('RGBA')
        out.alpha_composite(small)
        return out.convert('RGB')


def side_shade(picture, colour, reach, strength, side='left', floor=0.0):
    """Darkens one side smoothly, so words stay readable on any picture."""
    a = np.asarray(picture.convert('RGB'), np.float32)
    x = np.arange(a.shape[1], dtype=np.float32) / a.shape[1]
    x = x if side == 'left' else 1 - x
    k = (floor + (strength - floor) * (1 - step(0.0, reach, x)))[None, :, None]
    return Image.fromarray((a * (1 - k) + np.array(colour, np.float32) * k + 0.5).astype(np.uint8))


def foot_shade(picture, colour=(2, 3, 6), rows=170, strength=0.78):
    """Darkens the bottom edge, where the legal lines are."""
    a = np.asarray(picture.convert('RGB'), np.float32)
    y = np.arange(a.shape[0], dtype=np.float32)
    q = (step(a.shape[0] - rows, a.shape[0] - 20, y) * strength)[:, None, None]
    return Image.fromarray((a * (1 - q) + np.array(colour, np.float32) * q + 0.5).astype(np.uint8))


# --- the name ----------------------------------------------------------------------------------------

def _bez(p0, p1, p2, p3, n=22):
    t = np.linspace(0, 1, n)[:, None]
    p0, p1, p2, p3 = map(np.array, (p0, p1, p2, p3))
    return [tuple(q) for q in (1 - t) ** 3 * p0 + 3 * (1 - t) ** 2 * t * p1 + 3 * (1 - t) * t * t * p2 + t ** 3 * p3]


def _strokes(ch):
    """Our own capitals on a 100-high body: (width, strokes). The A has no bar: it is the way up."""
    if ch == 'A':
        return 84, [[(3, 100), (42, 0), (81, 100)]]
    if ch == 'S':
        return 64, [_bez((58, 17), (51, 4), (42, 0), (31, 0)) + _bez((31, 0), (12, 0), (4, 11), (4, 25))
                    + _bez((4, 25), (4, 43), (18, 46), (32, 50)) + _bez((32, 50), (47, 54), (61, 58), (61, 75))
                    + _bez((61, 75), (61, 91), (49, 100), (32, 100)) + _bez((32, 100), (18, 100), (8, 95), (2, 82))]
    if ch == 'C':
        return 78, [[(42 + 41 * math.cos(math.radians(a)), 50 + 50 * math.sin(math.radians(a))) for a in range(-48, -313, -5)]]
    if ch == 'E':
        return 56, [[(54, 0), (3, 0), (3, 100), (54, 100)], [(3, 49), (46, 49)]]
    if ch == 'N':
        return 76, [[(3, 100), (3, 0), (73, 100), (73, 0)]]
    if ch == 'I':
        return 6, [[(3, 0), (3, 100)]]
    if ch == 'O':
        return 100, []
    raise KeyError(ch)


def wordmark(height, colour=(246, 246, 242), weight=9.0, track=34, o='ring', accent=(255, 176, 92), scale=3):
    """PROJECT over ASCENSION. The O is the one letter each look draws its own way."""
    s = height / 100 * scale
    word = 'ASCENSION'
    total = sum(_strokes(c)[0] for c in word) + track * (len(word) - 1)
    pad = 26
    im = Image.new('RGBA', (int((total + pad * 2) * s), int((100 + pad * 2) * s)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    x, lw = pad, weight * s
    for ch in word:
        w, strokes = _strokes(ch)
        for st in strokes:
            pts = [((x + px) * s, (pad + py) * s) for px, py in st]
            d.line(pts, fill=colour + (255,), width=round(lw), joint='curve')
            if ch in 'SC':
                for px, py in (pts[0], pts[-1]):
                    d.ellipse([px - lw / 2, py - lw / 2, px + lw / 2, py + lw / 2], fill=colour + (255,))
        if ch == 'O':
            cx, cy, r = (x + 50) * s, (pad + 50) * s, 50 * s
            box = [cx - r - lw / 2, cy - r - lw / 2, cx + r + lw / 2, cy + r + lw / 2]
            if o == 'dawn':                               # a world with the light coming round it
                d.ellipse(box, fill=accent + (255,))
                k = 0.17 * r
                d.ellipse([box[0] - k * 0.62, box[1] + k * 0.62 + lw * 0.3, box[2] - k - lw * 0.3, box[3] - 0 + k * 0.0], fill=(0, 0, 0, 0))
                d.arc(box, 0, 360, fill=colour + (255,), width=round(lw * 0.42))
                d.arc(box, -80, 28, fill=accent + (255,), width=round(lw))
            elif o == 'gate':                             # the ring, and the eye in it
                d.ellipse(box, outline=colour + (255,), width=round(lw))
                e = [(cx + math.copysign(abs(math.cos(t)) ** 1.0, math.cos(t)) * r * 0.56,
                      cy + math.sin(t) * abs(math.sin(t)) ** 0.35 * r * 0.27) for t in np.linspace(0, 2 * math.pi, 60)]
                d.polygon(e, fill=accent + (255,))
                q = r * 0.15
                d.ellipse([cx - q * 0.55, cy - q * 1.5, cx + q * 0.55, cy + q * 1.5], fill=(6, 14, 18, 255))
            elif o == 'orbit':                            # two orbits and a world on each
                d.ellipse(box, outline=colour + (255,), width=round(lw * 0.5))
                rr = r * 0.56
                d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], outline=colour + (255,), width=round(lw * 0.34))
                for rad, ang, q in ((r, -48, 0.17), (rr, 130, 0.13), (0, 0, 0.12)):
                    px, py = cx + rad * math.cos(math.radians(ang)), cy + rad * math.sin(math.radians(ang))
                    q *= r
                    d.ellipse([px - q, py - q, px + q, py + q], fill=accent + (255,))
            else:
                d.ellipse(box, outline=colour + (255,), width=round(lw))
        x += w + track
    return im.resize((im.width // scale, im.height // scale), Image.LANCZOS), pad * height / 100


def name(ui, x, y, height, colour=(246, 246, 242), accent=(255, 176, 92), o='ring', weight=9.0, anchor='l', small=None, gap=0.62, track=34):
    """Places the wordmark with the top of its capitals at y; returns (left, right, bottom)."""
    im, pad = wordmark(height * SS, colour, weight, track, o, accent, scale=2)
    pad /= SS
    w = im.width / SS - 2 * pad
    left = x - (w / 2 if anchor == 'm' else w if anchor == 'r' else 0)
    ui.image(im, left - pad, y - pad, im.width / SS, im.height / SS)
    ui.text(left + (w / 2 if anchor == 'm' else 1), y - height * gap, 'PROJECT', height * 0.34, small or colour, bold=True,
            track=height * 0.26, anchor='m' if anchor == 'm' else 'l')
    return left, left + w, y + height


# --- words every look shares -------------------------------------------------------------------------

MENU = ['Singleplayer', 'Multiplayer', 'Mods', 'Options', 'Quit Game']
PAUSE = ['Back to Game', 'Advancements', 'Statistics', 'Options', 'Mods', 'Save and Quit']
NOT_OFFICIAL = 'Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.'
RIGHTS = 'Copyright Mojang AB. Do not distribute!'
VERSION = 'Minecraft 1.21.1   NeoForge   Project Ascension 0.1.0'
SAVES = [('The Long Way Up', 'moon', 'The Moon', 'Survival', 'today'),
         ('Riverside', 'earth', 'Earth', 'Survival', 'yesterday'),
         ('Two Friends, One Ship', 'burning', 'The Nether', 'Survival', '4 days ago'),
         ('Hardcore, Try Six', 'earth', 'Earth', 'Hardcore', '2 weeks ago')]


def small_print(ui, colour, alpha=150):
    ui.text(120, H - 58, NOT_OFFICIAL, 17, colour, alpha=alpha)
    ui.text(120, H - 30, VERSION, 17, colour, alpha=alpha)
    ui.text(W - 60, H - 30, RIGHTS, 17, colour, alpha=alpha, anchor='r')


def save(img, look, screen):
    folder = os.path.join(OUT, look)
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, screen + '.png')
    img.convert('RGB').save(path, optimize=True)
    return path
