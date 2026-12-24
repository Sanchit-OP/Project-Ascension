"""The brass and glass the icons sit in, the dial, the night sky behind them and the page's frame: worked out point by
point from circles and lines, so that every edge is as sharp as the picture allows. Colours come back with coverage,
not multiplied together."""
import math

import numpy as np
from scipy import ndimage

from glyphs import BRASS, SLATE
from kit import HALF, LIGHT, through

AMBER = np.array([255, 190, 112]) / 255                    # First Light's gold


def grid(size, dense, over=3):
    """Coordinates in GUI pixels from the middle of a picture `size` wide; `dense` texels to a GUI pixel."""
    n = round(size * dense) * over
    axis = (np.arange(n) + 0.5) / (dense * over) - size / 2
    x, y = np.meshgrid(axis, axis)
    return x, y


def small(colour, cover, over=3):
    h, w = cover.shape
    a = cover.reshape(h // over, over, w // over, over).mean((1, 3))
    c = (colour * cover[..., None]).reshape(h // over, over, w // over, over, 3).mean((1, 3))
    return c / np.maximum(a, 1e-5)[..., None], a


def edge(value, soft):
    """1 where value is well above 0, 0 below, soft in between."""
    return np.clip(value / soft + 0.5, 0, 1)


def over(under, top):
    (c0, a0), (c1, a1) = under, top
    a = a1 + a0 * (1 - a1)
    return (c1 * a1[..., None] + c0 * (a0 * (1 - a1))[..., None]) / np.maximum(a, 1e-6)[..., None], a


def metal(nx, ny, tone, ramp, down=0.0, shine=0.8):
    """The colour of polished metal that leans by nx, ny."""
    nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0.02, 1))
    diffuse = nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2] - LIGHT[2]
    up = -(ny * 0.85 + nx * 0.52)
    mirror = 0.55 * np.exp(-((up - 0.62) / 0.20) ** 2) - 0.40 * np.exp(-((up + 0.42) / 0.26) ** 2) + 0.20 * np.exp(-((up + 0.86) / 0.12) ** 2)
    high = np.clip(nx * HALF[0] + ny * HALF[1] + nz * HALF[2], 0, 1) ** 40
    return through(ramp, np.clip(tone + 0.72 * diffuse + 0.7 * mirror + down, 0.03, 1.1) + shine * 0.3 * high)


def ring(x, y, inner, outer, tone, ramp=BRASS, soft=0.12, flat=0.0):
    """A round bar of metal bent into a ring; flat: the share of its face that is level."""
    r = np.hypot(x, y)
    s = np.clip((r - (inner + outer) / 2) / ((outer - inner) / 2), -1, 1)
    s = np.sign(s) * np.clip((np.abs(s) - flat) / (1 - flat), 0, 1)
    lean = s * 0.94
    colour = metal(lean * x / np.maximum(r, 1e-6), lean * y / np.maximum(r, 1e-6), tone, ramp)
    return colour, edge(np.minimum(r - inner, outer - r), soft)


def glass(x, y, radius, soft=0.12):
    """Dark glass, a little lighter below, a sheen across its upper left."""
    r = np.hypot(x, y) / radius
    down = y / radius
    base = np.array([5, 8, 18]) / 255 + np.clip(0.35 + 0.65 * down, 0, 1)[..., None] * np.array([15, 22, 44]) / 255
    base = base * (1 - 0.55 * np.clip((r - 0.72) / 0.28, 0, 1) ** 2)[..., None]
    sheen = np.exp(-(((x / radius + 0.36) / 0.52) ** 2 + ((y / radius + 0.52) / 0.30) ** 2) * 1.6) * 0.17
    rim = np.clip((r - 0.80) / 0.17, 0, 1) * np.clip(-(x + y) / (radius * 1.2), 0, 1) * np.clip((0.985 - r) / 0.04, 0, 1) * 0.30
    colour = base + (sheen + rim)[..., None] * np.array([0.75, 0.86, 1.0])
    return colour, edge(radius - np.hypot(x, y), soft) * 0.94


def shadow(x, y, radius, reach, strength):
    r = np.hypot(x - 0.4, y - 0.9)
    a = strength * np.clip(1 - (r - radius) / reach, 0, 1) ** 2 * (r > radius * 0.5)
    return np.zeros(x.shape + (3,)), a


def socket(room, radius, dense, state):
    """A round setting: brass, or iron when it is locked. radius: the outer edge of the metal."""
    x, y = grid(room, dense)
    lit = state == 'lit'
    ramp = SLATE if state == 'locked' else BRASS
    tone = {'lit': 0.66, 'open': 0.34, 'locked': 0.16}[state]
    return small(*over(shadow(x, y, radius, 2.6, 0.55), socket_face(x, y, radius, lit, tone, ramp)))


def notable(room, radius, dense, state):
    """A setting with a second ring round it and a point to each side: for the few larger skills."""
    x, y = grid(room, dense)
    lit = state == 'lit'
    ramp = SLATE if state == 'locked' else BRASS
    tone = {'lit': 0.70, 'open': 0.40, 'locked': 0.20}[state]
    out = shadow(x, y, radius + 2.4, 2.4, 0.4)
    out = over(out, ring(x, y, radius + 1.55, radius + 2.25, tone * 0.9, ramp, 0.2))
    ax, ay = np.maximum(np.abs(x), np.abs(y)), np.minimum(np.abs(x), np.abs(y))
    reach = np.clip((radius + 5.2 - ax) / 4.6, 0, 1) * 1.75
    side = np.where(np.abs(x) > np.abs(y), np.sign(y), np.sign(x))
    face = metal(np.where(np.abs(x) > np.abs(y), 0, side * 0.55), np.where(np.abs(x) > np.abs(y), side * 0.55, 0), tone + 0.05, ramp)
    out = over(out, (face, edge(reach - ay, 0.2) * (ax > radius * 0.8) * (ax < radius + 5.2)))
    face, a = socket_face(x, y, radius, lit, tone, ramp)
    return small(*over(out, (face, a)))


def socket_face(x, y, radius, lit, tone, ramp):
    wide = 0.105 * radius + 0.35
    out = over(glass(x, y, radius - wide * 0.8), ring(x, y, radius - wide, radius, tone, ramp))
    groove, a = ring(x, y, radius - wide - 0.75, radius - wide - 0.35, tone * 0.8, ramp, 0.2)
    return over(out, (groove, a * (0.85 if lit else 0.5)))


def inner_light(room, radius, dense):
    """White, to be tinted: what a chosen setting glows with, from below and along its edge."""
    x, y = grid(room, dense)
    r = np.hypot(x, y) / radius
    a = 0.62 * np.clip((r - 0.35) / 0.65, 0, 1) ** 2.2 * (0.55 + 0.45 * np.clip(y / radius, -1, 1)) + 0.30 * np.clip(1 - np.hypot(x, y - radius * 0.35) / (radius * 0.9), 0, 1) ** 2
    return small(np.ones(x.shape + (3,)), a * edge(radius - np.hypot(x, y), 0.12))


def halo(size, dense, hole=0.0):
    """White, to be tinted: a soft light, strongest at the edge of what stands in it."""
    x, y = grid(size, dense, 1)
    r = np.hypot(x, y) / (size / 2)
    a = np.clip(1 - r, 0, 1) ** 2.0 if not hole else np.where(r < hole, 0.9 * (r / hole) ** 6, 0.9 * np.clip((1 - r) / (1 - hole), 0, 1) ** 2.2)
    return np.ones(x.shape + (3,)), a


def orbit(size, dense, wide, high, back):
    """The path of a small moon round a world's setting, tilted: its far half or its near half."""
    x, y = grid(size, dense)
    a = math.radians(-14)
    u, v = x * math.cos(a) + y * math.sin(a), -x * math.sin(a) + y * math.cos(a)
    q = np.hypot(u / wide, v / high)
    slope = np.hypot(u / wide ** 2, v / high ** 2) / np.maximum(q, 1e-6)
    line = edge(0.36 - np.abs(q - 1) / np.maximum(slope, 1e-6), 0.25) * ((v < 0) if back else (v >= 0))
    return small(through(BRASS, np.clip(0.62 - 0.3 * u / wide, 0.2, 1)), line * (0.55 if back else 1))


def ball(size, radius, dense, ramp, tone=0.6):
    x, y = grid(size, dense)
    d = np.hypot(x, y)
    near = d < radius
    out = shadow(x, y, radius, 1.2, 0.5)
    return small(*over(out, (metal(np.where(near, x / radius, 0) * 0.95, np.where(near, y / radius, 0) * 0.95, tone, ramp), edge(radius - d, 0.15))))


def dial(size, rim, dense, circles=((0.615, 0.10), (0.30, 0.10)), spokes=8):
    """An astrolabe's face: a stepped brass rim cut with a scale, dark glass with fine circles (share of the rim, strength)."""
    x, y = grid(size, dense, 2)
    r, angle = np.hypot(x, y), np.degrees(np.arctan2(y, x)) % 360
    out = shadow(x, y, rim, 3.0, 0.6)
    face = np.array([7, 11, 24]) / 255 + np.clip(0.5 + 0.5 * y / rim, 0, 1)[..., None] * np.array([10, 16, 32]) / 255
    face = face * (1 - 0.42 * np.clip(r / rim, 0, 1) ** 3)[..., None]
    out = over(out, (face, edge(rim - 1 - r, 0.2) * 0.62))

    def engrave(out, radius, width, strength):
        return over(out, (np.broadcast_to(BRASS[3], x.shape + (3,)), edge(width / 2 - np.abs(r - radius), 0.18) * strength))

    for radius, strength in circles:
        out = engrave(out, rim * radius, 0.35, strength)
    apart = 360 / spokes
    off = np.minimum(np.abs(((angle + apart / 2) % apart) - apart / 2) * np.pi / 180 * r, 9)
    out = over(out, (np.broadcast_to(BRASS[3], x.shape + (3,)), edge(0.16 - off, 0.25) * 0.075 * (r > rim * 0.19) * (r < rim * 0.9)))
    scale = r > rim * 0.905
    for step, length, wide, strength in ((3, 0.030, 0.22, 0.42), (15, 0.052, 0.34, 0.75), (45, 0.075, 0.5, 1.0)):
        off = np.abs(((angle + step / 2) % step) - step / 2) * np.pi / 180 * r
        band = edge(r - rim * (0.945 - length), 0.2) * edge(rim * 0.945 - r, 0.2)
        out = over(out, (np.broadcast_to(BRASS[3], x.shape + (3,)), edge(wide / 2 - off, 0.2) * band * strength))
    out = over(out, ring(x, y, rim * 0.945, rim * 0.958, 0.36, soft=0.15))
    out = over(out, ring(x, y, rim * 0.962, rim, 0.46, soft=0.15, flat=0.45))
    out = over(out, ring(x, y, rim * 0.978, rim * 0.985, 0.18, soft=0.15))
    for a in range(0, 360, 45):                            # eight studs in the rim
        dx, dy = x - rim * 0.981 * math.cos(math.radians(a)), y - rim * 0.981 * math.sin(math.radians(a))
        d, rr = np.hypot(dx, dy), 1.25
        out = over(out, (metal(np.where(d < rr, dx / rr, 0) * 0.95, np.where(d < rr, dy / rr, 0) * 0.95, 0.72, BRASS), edge(rr - d, 0.15)))
    return small(*out, 2)


# ---------------------------------------------------------------- the page
def cloud(rng, h, w, cells, octaves=5):
    """Smooth, seeded unevenness between 0 and 1."""
    total, weight, sum_ = np.zeros((h, w)), 1.0, 0.0
    for o in range(octaves):
        ch = max(2, int(cells * h / w)) * 2 ** o + 3
        cw = cells * 2 ** o + 3
        field = rng.random((ch, cw))
        total += weight * ndimage.zoom(field, (h / (ch - 3), w / (cw - 3)), order=3)[:h, :w]
        sum_ += weight
        weight *= 0.5
    total /= sum_
    return np.clip((total - 0.25) / 0.5, 0, 1)


def night(w, h, dense, seed, horizon=True):
    """The sky of a page, in GUI pixels w x h: deep blue, thin clouds of light, stars, and dawn on a planet's edge below;
    soft, because every page has words there."""
    rng = np.random.default_rng(seed)
    W, H = w * dense, h * dense
    y, x = np.mgrid[0:H, 0:W]
    x, y = (x + 0.5) / dense, (y + 0.5) / dense
    v = y / h
    sky = np.array([9, 13, 30]) / 255 * (1 - v)[..., None] + np.array([5, 7, 16]) / 255 * v[..., None]
    # a band of far stars across the page, from the lower left to the upper right, torn by dark dust
    off = (x / w - 0.5) * 0.62 + (v - 0.48) * 0.70 + 0.34 * (cloud(rng, H, W, 3, 4) - 0.5)
    band = np.exp(-(off / 0.20) ** 2) * (0.30 + 0.70 * cloud(rng, H, W, 7, 7))
    dark = np.exp(-((off + 0.03) / 0.07) ** 2) * cloud(rng, H, W, 9, 6)
    tint = cloud(rng, H, W, 3, 4)[..., None]
    glow = np.clip(band - 0.75 * dark, 0, 1) ** 1.5
    sky = sky + glow[..., None] * (tint * np.array([52, 38, 78]) + (1 - tint) * np.array([24, 44, 84])) / 255
    dust = np.zeros((H, W))
    for count, reach, bright in ((int(w * h / 55), 0.20, 0.30), (int(w * h / 420), 0.30, 0.62), (int(w * h / 3400), 0.42, 1.0)):
        for sx, sy, b in zip(rng.uniform(4, w - 4, count), rng.uniform(4, h - 4, count), rng.uniform(0.4, 1, count)):
            x0, x1, y0, y1 = [int(q * dense) for q in (sx - 4, sx + 4, sy - 4, sy + 4)]
            x0, y0 = max(0, x0), max(0, y0)
            d2 = (x[y0:y1, x0:x1] - sx) ** 2 + (y[y0:y1, x0:x1] - sy) ** 2
            star = bright * b * np.exp(-d2 / (2 * reach * reach))
            if bright == 1:
                star = star + 0.10 * np.exp(-np.sqrt(d2) / 0.9)
            dust[y0:y1, x0:x1] = np.maximum(dust[y0:y1, x0:x1], star)
    sky = sky + dust[..., None] * np.array([0.86, 0.91, 1.0]) * 0.85
    if horizon:
        big = w * 1.35
        cx, cy = w * 0.36, h * 0.93 + big
        d = np.hypot(x - cx, y - cy) - big                 # above the edge of the planet: positive
        dawn = np.exp(-((x - w * 0.60) / (w * 0.24)) ** 2)
        body = edge(-d, 0.6)
        sky = sky * (1 - 0.80 * body[..., None])
        air = np.where(d > 0, np.exp(-d / 5.5), np.exp(d / 2.2))
        far = np.exp(-np.clip(d, 0, None) / 26) * (d > 0)
        sky = sky + (air * (0.10 + 0.24 * dawn))[..., None] * np.array([0.42, 0.60, 1.0]) + (far * dawn * 0.11)[..., None] * AMBER * np.array([1, 0.82, 0.72])
        sky = sky + (np.exp(-np.abs(d) / 1.6) * (0.05 + 0.09 * dawn ** 3))[..., None] * np.array([1.0, 0.90, 0.78])
    return np.clip(sky, 0, 1)


def box(x, y, x0, y0, x1, y1, r):
    """How far inside a rounded rectangle (negative: outside)."""
    qx, qy = np.abs(x - (x0 + x1) / 2) - (x1 - x0) / 2 + r, np.abs(y - (y0 + y1) / 2) - (y1 - y0) / 2 + r
    return -(np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - r)


def frame(size, dense, reach=14):
    """The brass round a page, to be stretched between its corners; the sky lies under it."""
    x, y = grid(size, dense, 2)
    h = size / 2
    inside = box(x, y, -h, -h, h, h, 4)
    out = np.zeros(x.shape + (3,)), 0.5 * np.clip(1 - inside / reach, 0, 1) ** 1.6 * edge(inside - 0.6, 0.3)
    gy, gx = np.gradient(ndimage.gaussian_filter(inside, 1), 1 / (dense * 2))
    for d0, d1, tone, strength in ((0.0, 1.9, 0.50, 1.0), (3.1, 3.6, 0.52, 0.55)):
        mid, half = (d0 + d1) / 2, (d1 - d0) / 2
        s = np.clip((inside - mid) / half, -1, 1)
        out = over(out, (metal(-gx * s * 0.92, -gy * s * 0.92, tone, BRASS), edge(half - np.abs(inside - mid), 0.28) * strength))
    ax, ay = np.abs(x) - h, np.abs(y) - h
    corner = np.hypot(ax, ay)
    for radius, strength in ((13, 0.75), (9.6, 0.4)):
        out = over(out, (np.broadcast_to(BRASS[2], x.shape + (3,)), edge(0.26 - np.abs(corner - radius), 0.25) * strength * edge(inside - 3.6, 0.2)))
    dx, dy = np.sign(x) * (ax + 3.4), np.sign(y) * (ay + 3.4)
    d, rr = np.hypot(dx, dy), 2.1
    near = d < rr
    out = over(out, (metal(np.where(near, dx / rr, 0) * 0.95, np.where(near, dy / rr, 0) * 0.95, 0.70, BRASS), edge(rr - d, 0.25)))
    return small(*out, 2)


def plate(size, dense, corner, part):
    """White, to be tinted and stretched: the body of a rounded plate, the line round it, or the soft shadow under it."""
    x, y = grid(size, dense)
    if part == 'shadow':
        inside = box(x, y, -size / 2 + 5, -size / 2 + 5, size / 2 - 5, size / 2 - 5, corner)
        a = np.clip(1 + inside / 5, 0, 1) ** 2
    else:
        inside = box(x, y, -size / 2, -size / 2, size / 2, size / 2, corner)
        a = edge(inside, 0.12) if part == 'body' else edge(0.30 - np.abs(inside - 0.34), 0.16)
    return small(np.ones(x.shape + (3,)), a)


def soft_line(dense=8):
    """White, to be tinted: the cross-section of a line, soft at both sides, the same all along."""
    n = 4 * dense
    v = (np.arange(n) + 0.5) / n * 2 - 1
    a = np.clip((1 - np.abs(v)) * 2.2, 0, 1)
    a = np.repeat((a * a * (3 - 2 * a))[:, None], 16, 1)
    return np.ones(a.shape + (3,)), a


# ---------------------------------------------------------------- the library page
def well(size, dense, side, brass):
    """A square setting for an item, its hollow dark: a thin line of brass round it, or a whole frame with a stud at each corner."""
    x, y = grid(size, dense)
    h = side / 2
    inside = box(x, y, -h, -h, h, h, 2.2)
    out = np.zeros(x.shape + (3,)), 0.5 * np.clip(1 + box(x, y - 0.8, -h, -h, h, h, 3) / 2.4, 0, 1) ** 2
    if brass:
        gy, gx = np.gradient(ndimage.gaussian_filter(inside, 1), 1 / (dense * 3))
        s = np.clip((inside - 1.1) / 1.1, -1, 1)
        out = over(out, (metal(-gx * s * 0.92, -gy * s * 0.92, 0.54, BRASS), edge(1.1 - np.abs(inside - 1.1), 0.2)))
    depth = inside - (2.2 if brass else 0)
    face = np.array([5, 7, 15]) / 255 + np.clip(0.5 + y / side, 0, 1)[..., None] * np.array([12, 16, 32]) / 255
    face = face * (1 - 0.5 * np.exp(-np.clip(depth, 0, None) / 1.4) * (y < 0))[..., None]
    out = over(out, (face, edge(depth, 0.2) * 0.93))
    out = over(out, (np.broadcast_to(BRASS[2], x.shape + (3,)), edge(0.24 - np.abs(depth - 0.24), 0.2) * (0.35 if brass else 0.62)))
    if brass:
        dx, dy = np.sign(x) * (np.abs(x) - h + 1.2), np.sign(y) * (np.abs(y) - h + 1.2)
        d, rr = np.hypot(dx, dy), 1.7
        near = d < rr
        out = over(out, (metal(np.where(near, dx / rr, 0) * 0.95, np.where(near, dy / rr, 0) * 0.95, 0.72, BRASS), edge(rr - d, 0.2)))
    return small(*out)


def hall(w, h, dense, seed):
    """The library's own room, out of focus behind the page: long shelves of old books, a lamp to the upper right, and the
    violet light of what they hold from below on the left."""
    rng = np.random.default_rng(seed)
    W, H = w * dense, h * dense
    y, x = (np.mgrid[0:H, 0:W] + 0.5) / dense
    leathers = np.array([[96, 26, 38], [30, 44, 92], [40, 66, 38], [136, 92, 32], [72, 40, 98], [58, 64, 78], [124, 58, 28], [150, 132, 98]]) / 255
    room = np.empty((H, W, 3))
    room[:] = np.array([20, 13, 10]) / 255
    floor = 34.0
    while floor < h + 40:
        at = -rng.uniform(0, 6)
        while at < w:
            wide, high = rng.uniform(4, 10), rng.uniform(22, 32)
            if rng.random() > 0.07:                        # a gap now and then
                colour = leathers[rng.integers(len(leathers))] * rng.uniform(0.6, 1.1)
                x0, x1, y0, y1 = [int(max(0, q) * dense) for q in (at, at + wide - 0.4, floor - high, floor)]
                if x1 > x0 and y1 > y0 and y0 < H:
                    across = (x[y0:y1, x0:x1] - at) / wide
                    room[y0:y1, x0:x1] = colour * (0.45 + 0.75 * np.sin(np.clip(across, 0, 1) * np.pi * 0.86 + 0.35))[..., None]
                    for share in ((0.16,), (0.16, 0.80), ())[rng.integers(3)]:
                        band = np.abs(y[y0:y1, x0:x1] - (floor - high * (1 - share))) < 0.8
                        room[y0:y1, x0:x1][band] = np.array([200, 160, 92]) / 255 * 0.8
            at += wide
        y0, y1 = int(min(floor, h) * dense), int(min(floor + 5, h) * dense)
        room[y0:y1] = np.array([84, 56, 38]) / 255 * (1.1 - (y[y0:y1] - floor) / 5 * 0.7)[..., None]
        floor += 38
    room = np.stack([ndimage.gaussian_filter(room[..., i], 1.5 * dense) for i in range(3)], -1)
    lamp = np.exp(-(((x - w * 0.80) / (w * 0.42)) ** 2 + ((y + h * 0.02) / (h * 0.55)) ** 2))
    magic = np.exp(-(((x - w * 0.10) / (w * 0.40)) ** 2 + ((y - h * 0.98) / (h * 0.50)) ** 2))
    room = room * (0.15 + 0.62 * lamp[..., None] * np.array([1.0, 0.86, 0.66]) + 0.34 * magic[..., None] * np.array([0.72, 0.58, 1.25]))
    room = room + lamp[..., None] ** 2 * np.array([34, 22, 10]) / 255 + magic[..., None] ** 2 * np.array([20, 10, 42]) / 255
    for cx, cy, r, b in zip(rng.uniform(0, w, 46), rng.uniform(0, h, 46), rng.uniform(0.5, 2.6, 46), rng.uniform(0.02, 0.10, 46)):
        near = lamp if rng.random() < 0.6 else magic       # dust in the light
        tint = np.array([1, 0.84, 0.58]) if near is lamp else np.array([0.78, 0.60, 1])
        room = room + (edge(r - np.hypot(x - cx, y - cy), 0.7) * b * near)[..., None] * tint
    return np.clip(room, 0, 1)
