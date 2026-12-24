#!/usr/bin/env python3
"""Textures, models and block state of the Gravity Sensor (ascension-compat-sable), in two looks. Original art, drawn here with
tools/instrument_kit.py; run again to get the same files.

    python tools/generate-ship-art.py                       write the files, in the look the game uses
    python tools/generate-ship-art.py --check               fail if a file is not what this script makes
    python tools/generate-ship-art.py --look plumb --into X the same block in the other look, as a resource pack in folder X
    python tools/generate-ship-art.py --preview X           pictures of both looks without the game, in folder X

quicksilver  a drop of quicksilver in a dish under glass: strong gravity presses it flat and wide, out to the ring that says how strong;
             the Moon leaves it a bead, and in space it is a ball that floats. The brass round it is a drop too, and points where the signal goes.
plumb        a plumb weight on a spring over a silvered dial, on walnut: it hangs low where gravity is strong and floats where there is none.
             As many of the fifteen lamps round it burn as the gravity is strong.

In both, a lit red arrow points where the signal goes, and a red line from the back joins it only while the plate passes a signal on: the
switch (quicksilver) or the tap (plumb) at the back stands in line then, and across when the plate shows the gravity by itself.
What moves is drawn by GravitySensorRenderer from the pictures made here; everything else is part of the world's own mesh.
"""
import io
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from instrument_kit import (BRASS, DARK, KEY, SILVER, STEEL, Mesh, Relief, arc, ball, box, circle, drop, dropped, enamel, garnet, look_of, metal,
                            mirrored, noise, number, photograph, picture, plain, polished, polygon, ramp, rgb, ring, rounded, stroke, surroundings,
                            through, unit, wood)

ASSETS = pathlib.Path(__file__).resolve().parent.parent / 'modules/compat/sable/src/main/resources/assets/ascension_compat_sable'
SPACE, NAME = 'ascension_compat_sable', 'gravity_sensor'
GAME = 'quicksilver'                                       # the look the game uses
PARTS, CLEAR = 256, 512                                    # pixels of the pictures for round parts and for what is seen through
WHITE_HOT, HOT, EMBER = rgb('#ffc79a'), rgb('#ff3a16'), rgb('#cf0d08')
LUME = rgb('#f3e6c0')                                      # the paint on a pilot's instruments that can be read in the dark


# ---------------------------------------------------------------- pictures both looks share
def cell(x, y, w, h, of=PARTS):
    return x / of, y / of, (x + w) / of, (y + h) / of


BALLS = {'brass': cell(0, 0, 64, 64), 'steel': cell(64, 0, 64, 64), 'dark': cell(128, 0, 64, 64), 'lead': cell(192, 0, 64, 64), 'mercury': cell(128, 112, 128, 128)}
WALL, WOODEN = cell(0, 64, 256, 16), cell(0, 80, 256, 16)
BAR = cell(0, 96, 128, 48)                                 # the switch's blade or the tap's handle, from above
TURN = 0.4                                                 # a wall's picture goes this much further than once round


def mercury(n):
    """Liquid metal: the sky it mirrors is dark overhead and pale at the edge of the world, then comes a dark line,
    and under it the drop's own bright rim."""
    eye = unit([0, .70, .71])
    right, up = np.array([1.0, 0, 0]), np.cross(eye, [1.0, 0, 0])
    world = n[..., :1] * right + n[..., 1:2] * up + n[..., 2:] * eye
    r = mirrored(world, eye)
    high = r[..., 1]
    steps = [-1, -.72, -.50, -.30, -.12, -.03, .05, .16, .48, 1]
    tones = [rgb(c) for c in ('#eef2f5', '#c4c4bb', '#8d8a86', '#525c6e', '#1b2230', '#0c0f16', '#dfe9f2', '#f6fafc', '#b4c1cf', '#74859a')]
    colour = np.stack([np.interp(high, steps, [t[i] for t in tones]) for i in range(3)], -1)
    toward = (r[..., 0] * KEY[0] + r[..., 2] * KEY[2]) / math.hypot(KEY[0], KEY[2])
    colour = colour * (1 + .16 * toward * (high > 0))[..., None]
    window = np.maximum(np.abs(r @ unit(np.cross(KEY, [0, 1, 0]))) - .22, np.abs(r @ unit(np.cross(np.cross(KEY, [0, 1, 0]), KEY))) - .15)
    glare = np.clip(.5 - window / .03, 0, 1) * (r @ KEY > 0)
    colour = colour + (1 - colour) * glare[..., None]
    return colour * (.55 + .45 * np.clip(n[..., 2:], 0, 1) ** .4)


def turned(colours):
    """A polished weight as the renderer shows it: seen a little from above, with a window at the top left, whatever way one stands to it."""
    eye = unit([0, .62, .78])
    up = np.cross(eye, [1.0, 0, 0])

    def colour(n):
        world = n[..., :1] * np.array([1.0, 0, 0]) + n[..., 1:2] * up + n[..., 2:] * eye
        r = mirrored(world, eye)
        return through(colours, surroundings(r) * 1.05 - .28 * np.exp(-((r[..., 1] + .1) / .16) ** 2) + .10 * (r[..., 1] < -.3))
    return colour


def walls(colours, wooden=False):
    """Upright edges, once round from the east, light above and shaded towards the foot."""
    h, w = 16 * 4, 256 * 4
    v, u = np.mgrid[0:h, 0:w]
    a, t = (u + .5) / w * (2 * math.pi + 2 * TURN) - TURN, (v + .5) / h
    n = np.stack([np.cos(a), np.zeros_like(a), np.sin(a)], -1)
    side = -(n[..., 0] * KEY[0] + n[..., 2] * KEY[2]) / math.hypot(KEY[0], KEY[2])
    e = .50 - .20 * side + .30 * np.exp(-((t - .10) / .07) ** 2) - .30 * t ** 2
    if wooden:
        grain = noise(1024, 3, 71, (3, 40))[:h, :]
        colour = through(ramp('#1c0f0a', '#432617', '#6a4129', '#8d5a38', '#b98558'), e * .8 + .20 * (grain - .5))
    else:
        colour = through(colours, e)
    return colour.reshape(16, 4, 256, 4, 3).mean((1, 3))


def on_wall(rect):
    """Picture places for an upright band, by the way each corner faces: (direction, 0 at the top and 1 at the foot, the angle before)."""
    u0, v0, u1, v1 = rect

    def place(n, t, near=None):
        a = math.atan2(n[2], n[0]) % (2 * math.pi)
        if near is not None:
            while a - near > math.pi:
                a -= 2 * math.pi
            while near - a > math.pi:
                a += 2 * math.pi
        return (u0 + (u1 - u0) * (a + TURN) / (2 * math.pi + 2 * TURN), v0 + (v1 - v0) * (.03 + .94 * t)), a
    return place


def wall(mesh, group, outline, low, high, rect, inward=False):
    outline, place = np.asarray(outline, float), on_wall(rect)
    out = unit(np.stack([np.roll(outline, -1, 0)[:, 1] - np.roll(outline, 1, 0)[:, 1], np.zeros(len(outline)), np.roll(outline, 1, 0)[:, 0] - np.roll(outline, -1, 0)[:, 0]], -1))
    if ((outline - outline.mean(0)) * out[:, ::2]).sum() < 0:
        out = -out
    out = -out if inward else out
    for i in range(len(outline)):
        j = (i + 1) % len(outline)
        (ta, a), (tb, _) = place(out[i], 0), place(out[i], 1)
        (tc, _), (td, _) = place(out[j], 0, a), place(out[j], 1, a)
        p, q = outline[i], outline[j]
        mesh.face(group, 'parts', [(p[0], high, p[1]), (q[0], high, q[1]), (q[0], low, q[1]), (p[0], low, p[1])], [ta, tc, td, tb], [out[i], out[j], out[j], out[i]])


def slab(mesh, group, x0, z0, x1, z1, low, high, bevel=.15, rect=WALL):
    """A bar whose top is part of the picture from above."""
    foot = np.array([(x0, z0), (x1, z0), (x1, z1), (x0, z1)], float)
    top = np.array([(x0 + bevel, z0 + bevel), (x1 - bevel, z0 + bevel), (x1 - bevel, z1 - bevel), (x0 + bevel, z1 - bevel)], float)
    for i in range(4):
        j, side = (i + 1) % 4, [(0, 0, -1), (1, 0, 0), (0, 0, 1), (-1, 0, 0)][i]
        (ta, a), (tb, _) = on_wall(rect)(side, 0), on_wall(rect)(side, 1)
        mesh.face(group, 'parts', [(*foot[i][:1], high - bevel, foot[i][1]), (foot[j][0], high - bevel, foot[j][1]), (foot[j][0], low, foot[j][1]), (foot[i][0], low, foot[i][1])],
                  [ta, (ta[0] + .02, ta[1]), (tb[0] + .02, tb[1]), tb], [side] * 4)
    mesh.band(group, 'top', foot, high - bevel, top, high)
    mesh.face(group, 'top', [(x, high, z) for x, z in top], [(x / 16, z / 16) for x, z in top], [(0, 1, 0)] * 4)


def stud(mesh, group, cx, cz, r, low, high, count=12, bevel=.18):
    foot, top = ring(cx, cz, r, count), ring(cx, cz, r - bevel, count)
    mesh.band(group, 'top', foot * .999 + np.array([cx, cz]) * .001, low, foot, high - bevel, *[np.stack([(foot[:, 0] - cx) / r, np.zeros(count), (foot[:, 1] - cz) / r], -1)] * 2)
    mesh.band(group, 'top', foot, high - bevel, top, high)
    mesh.cap(group, 'top', top, high)


def seen_from(outline, cx, cz, angles):
    """The outline met by rays from a point inside it, so that it can be joined to a circle round that point."""
    outline, out = np.asarray(outline, float), []
    for a in angles:
        d = np.array([math.cos(a), math.sin(a)])
        best = 0
        for p, q in zip(outline, np.roll(outline, -1, 0)):
            e, w = q - p, p - (cx, cz)
            det = d[0] * -e[1] + d[1] * e[0]
            if abs(det) > 1e-9:
                t, s = (w[0] * -e[1] + w[1] * e[0]) / det, (d[0] * w[1] - d[1] * w[0]) / det
                if -1e-6 <= s <= 1 + 1e-6 and t > best:
                    best = t
        out.append((cx + d[0] * best, cz + d[1] * best))
    return np.array(out)


def floor_round(mesh, group, outline, cx, cz, r, y, count=48):
    """A flat top with a round hole in it. The rays go through the outline's corners, so its shape is kept."""
    outline = np.asarray(outline, float)
    angles = np.unique(np.round(np.concatenate([np.arctan2(outline[:, 1] - cz, outline[:, 0] - cx), np.linspace(-math.pi, math.pi, count, endpoint=False)]), 4))
    keep = [angles[0]]
    for a in angles[1:]:
        if a - keep[-1] > .02:
            keep.append(a)
    keep = np.array(keep)
    hole = np.stack([cx + r * np.cos(keep), cz + r * np.sin(keep)], -1)
    flat = np.tile([0.0, 1, 0], (len(keep), 1))
    mesh.band(group, 'top', seen_from(outline, cx, cz, keep), y, hole, y, flat, flat)


def lit(d, halo=.9, strength=.55, per=None):
    """Glass with light in it, from how far a point is outside it: hot in the middle, red at the edge, and a glow round it. RGBA."""
    deep = np.clip(-d / max((-d).max(), 1e-6), 0, 1)[..., None] ** .8
    colour = np.where(deep < .5, EMBER * (1 - 2 * deep) + HOT * 2 * deep, HOT * (2 - 2 * deep) + WHITE_HOT * (2 * deep - 1))
    soft = strength * np.exp(-np.clip(d, 0, None) / (halo * .38)) * np.clip(1 - d / halo, 0, 1)
    alpha = np.where(d < 0, 1, soft)
    edge = np.clip(.5 - d * (per or 16), 0, 1)
    return np.dstack([colour, np.maximum(edge, np.minimum(alpha, 1) * (d >= 0) if d.ndim == 2 else alpha)])


def patch(function, x0, z0, x1, z1, w, h, over=4):
    """A picture of function(x, z) -> h x w x 4 over a piece of the block's top."""
    z, x = (np.mgrid[0:h * over, 0:w * over] + .5) / over
    c = np.clip(function(x0 + x * (x1 - x0) / w, z0 + z * (z1 - z0) / h), 0, 1)
    a = c[..., 3:]
    pre = np.dstack([c[..., :3] * a, a]).reshape(h, over, w, over, 4).mean((1, 3))
    return np.dstack([pre[..., :3] / np.maximum(pre[..., 3:], 1e-4), pre[..., 3]])


def spill(sheet):
    """Gives clear pixels the colour of their neighbours, so that no dark fringe shows when the picture is made smaller."""
    for _ in range(24):
        a = sheet[..., 3:] > .004
        total, count = np.zeros_like(sheet[..., :3]), np.zeros_like(sheet[..., 3:])
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            total += np.roll(sheet[..., :3] * (sheet[..., :3].sum(-1, keepdims=True) > 0), (dy, dx), (0, 1))
            count += np.roll(sheet[..., :3].sum(-1, keepdims=True) > 0, (dy, dx), (0, 1))
        empty = ~a & (sheet[..., :3].sum(-1, keepdims=True) == 0) & (count > 0)
        sheet[..., :3] = np.where(empty, total / np.maximum(count, 1), sheet[..., :3])
    return sheet


def parts(bar):
    out = np.zeros((PARTS, PARTS, 3))
    for name, colour in (('brass', polished(BRASS)), ('steel', polished(STEEL)), ('dark', polished(DARK)), ('lead', turned(BRASS)), ('mercury', mercury)):
        u0, v0, u1, v1 = (round(q * PARTS) for q in BALLS[name])
        out[v0:v1, u0:u1] = ball(colour, u1 - u0)
    out[64:80] = walls(BRASS)
    out[80:96] = walls(None, True)
    out[96:144, :128] = bar
    return out


def bar_picture(length, wide, slit, material):
    """The movable bar from above, lying along x with its joint at the left, on a cell of 128 x 48 for `length` by 3/8 of it."""
    r = Relief(128, length, 4)
    mid = length * 48 / 128 / 2
    r.lay(box(r.x, r.z, length / 2, mid, length / 2, length, 0), .5, material, 0.001)
    r.lay(box(r.x, r.z, length / 2, mid, length / 2 - .02, wide / 2, wide / 2.2), 1, material, .16, .5)
    r.lay(box(r.x, r.z, *slit, .14), .98, garnet(), .1, .6)
    r.lay(circle(r.x, r.z, wide / 2, mid, wide * .30), 1.12, metal(BRASS, 1.05, ('round', wide / 2, mid)), .1, .9)
    return r.draw()[0][:48]


def bar(mesh, group, at, length, wide, low, high, turn):
    """The bar itself, its joint at `at`, turned by `turn` degrees from pointing south."""
    a = math.radians(90 + turn)
    d, s = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])
    u0, v0, u1, v1 = BAR
    h = wide / 2
    outline = [(t, q) for t, q in arc(h, 0, h, h, 90, 270, 6) + arc(length - h, 0, h, h, -90, 90, 6)]
    place = lambda t, q: (u0 + (u1 - u0) * np.clip(t / length, .002, .998), (v0 + v1) / 2 + (v1 - v0) * q / (length * 48 / 128))
    spot = lambda t, q, y: (at[0] + d[0] * (t - h) + s[0] * q, y, at[1] + d[1] * (t - h) + s[1] * q)
    flat = [np.array(outline), np.array([(np.clip(t, h, length - h) + (t - np.clip(t, h, length - h)) * .72, q * .72) for t, q in outline])]
    n = len(outline)
    for i in range(n):
        j = (i + 1) % n
        (t0, q0), (t1, q1), (t2, q2), (t3, q3) = flat[0][i], flat[0][j], flat[1][j], flat[1][i]
        out = [unit([(d[0] * (t - np.clip(t, h, length - h)) + s[0] * q), 0, (d[1] * (t - np.clip(t, h, length - h)) + s[1] * q)]) for t, q in (flat[0][i], flat[0][j])]
        rise = [unit(o + (0, 1, 0)) for o in out]
        mesh.face(group, 'parts', [spot(t0, q0, high - .13), spot(t1, q1, high - .13), spot(t2, q2, high), spot(t3, q3, high)], [place(t0, q0), place(t1, q1), place(t2, q2), place(t3, q3)], [rise[0], rise[1], rise[1], rise[0]])
        (ta, a0), (tb, _) = on_wall(WALL)(out[0], 0), on_wall(WALL)(out[0], 1)
        (tc, _), (td, _) = on_wall(WALL)(out[1], 0, a0), on_wall(WALL)(out[1], 1, a0)
        mesh.face(group, 'parts', [spot(t0, q0, high - .13), spot(t1, q1, high - .13), spot(t1, q1, low), spot(t0, q0, low)], [ta, tc, td, tb], [out[0], out[1], out[1], out[0]])
        mesh.face(group, 'parts', [spot(t0, q0, low), spot(t1, q1, low), spot(length / 2, 0, low)], [place(t0, q0), place(t1, q1), place(length / 2, 0)], [(0, -1, 0)] * 3)
    for i in range(0, n, 2):
        four = [(length / 2, 0), flat[1][i], flat[1][(i + 1) % n], flat[1][(i + 2) % n]]
        mesh.face(group, 'parts', [spot(t, q, high) for t, q in four], [place(t, q) for t, q in four], [(0, 1, 0)] * 4)
    return spot


# ---------------------------------------------------------------- quicksilver: what the renderer draws, in one place for the preview
BALL, POOL = 1.25, 2.30                                    # the drop's radius with no pull, and what Earth's pull adds


def drop_shape(gravity):
    """Radius, height and the height of its middle over the dish, for a share of Earth's gravity. Its volume never changes."""
    r = BALL + POOL * min(gravity, 1.0)
    return r, BALL ** 3 / r ** 2


class Quicksilver:
    CX, CZ, BIG, TIP, SMALL, HOLE = 8, 7.45, 4.6, 1.3, .5, 3.7
    PLATE, BEZEL, DISH = 1.7, 2.75, 1.15
    JOINT, LENGTH, WIDE = (8, 12.75), 3.0, .95
    HORN = (3.0, 0.0, 13.0, 7.0)                           # the piece of the top that the arrow's light covers

    def __init__(self):
        self.arrow = lambda x, z: np.maximum.reduce([drop(x, z, self.CX, self.CZ, self.BIG, self.TIP, self.SMALL) + .46, -circle(x, z, self.CX, self.CZ + .62, 4.70), (z - 5.4) * .7])

    def top(self):
        r = Relief(512)
        x, z, cx, cz = r.x, r.z, self.CX, self.CZ
        plate, panel = box(x, z, 8, 8, 7.7, 7.7, 1.5), box(x, z, 8, 8, 7.22, 7.22, 1.1)
        r.lay(plate, self.PLATE, metal(BRASS, .95, ('along', 0)), .3)
        r.inlay(panel, enamel('#1b2943', rays=(cx, cz)))
        r.engrave(np.abs(panel) - .05, .05)
        r.inlay(np.abs(box(x, z, 8, 8, 6.7, 6.7, .7)) - .07, metal(BRASS, 1.05))
        for px, pz, turn in self.screws():
            r.lay(circle(x, z, px, pz, .62), 1.95, metal(BRASS, 1.05, ('round', px, pz)), .22, self.PLATE)
            r.engrave(box(x, z, px, pz, .55, .09, 0, turn), .16)
        r.sink(np.maximum(box(x, z, 8, 14.0, .42, 2.3, .1), -circle(x, z, cx, cz, self.BIG - .2)), 1.4, garnet(), .1)
        for zz in (0, 16):
            r.lay(box(x, z, 8, zz, 1.5, .62, .15), 1.85, metal(BRASS, 1.0, ('along', 90)), .18)
        d = drop(x, z, cx, cz, self.BIG, self.TIP, self.SMALL)
        r.lay(d, self.BEZEL, metal(BRASS, 1.0, ('round', cx, cz)), .42, self.PLATE)
        horn = self.arrow(x, z)
        r.sink(horn, 2.5, garnet(), .1)
        r.lay(horn + .06, 2.72, garnet(shine=1.0), .32, 2.5)
        r.sink(circle(x, z, cx, cz, self.HOLE), self.DISH, enamel('#0b1220', .6), .22)
        r.inlay(self.marks(x, z), metal(BRASS, 1.3))
        r.lay(circle(x, z, *self.JOINT, .62), 2.3, metal(BRASS, 1.0, ('round', *self.JOINT)), .2, self.PLATE)
        r.lay(box(x, z, 8, 14.9, .62, .3, .1), 2.3, metal(BRASS, 1.0, ('along', 0)), .15, self.PLATE)
        return r.draw()

    def marks(self, x, z):
        """How far the drop spreads under a pull of 3, 9 and 15: three rings, broken by their numbers."""
        d, cx, cz = np.full(x.shape, 1e9), self.CX, self.CZ
        for text, angle, back, size in (('3', 80, .12, .56), ('9', 50, .12, .56), ('15', 22, .43, .46)):
            r, a = drop_shape(int(text) / 15)[0], math.radians(angle)
            px, pz = cx + (r - back) * math.cos(a), cz + (r - back) * math.sin(a)
            d = np.minimum(d, np.maximum(np.abs(circle(x, z, cx, cz, r)) - .055, -circle(x, z, px, pz, .36)))
            for line in number(text, px, pz, size):
                d = np.minimum(d, stroke(x, z, line, .10 if size > .5 else .085))
        return d

    @staticmethod
    def screws():
        return [(8 + sx * 5.85, 8 + sz * 5.85, 35 + 40 * sx + 25 * sz) for sx in (-1, 1) for sz in (-1, 1)]

    def parts(self):
        return parts(bar_picture(self.LENGTH, self.WIDE, (1.52, .5625, .66, .22), metal(BRASS, 1.0, ('along', 0))))

    GLASS, GLOW, SHADOW, SLIT, DIAL = (cell(0, 0, 128, 128, CLEAR), cell(0, 128, 160, 112, CLEAR), cell(128, 0, 64, 64, CLEAR), cell(128, 64, 96, 32, CLEAR),
                                       cell(256, 0, 256, 256, CLEAR))

    def clear(self):
        sheet = np.zeros((CLEAR, CLEAR, 4))
        rim = self.HOLE + .12

        def glass(x, z):
            x, z = x / rim, z / rim
            q = np.hypot(x, z)
            up = np.sqrt(np.clip(1 - (q * .80) ** 2, 0, 1))
            n = np.stack([x * .80, up, z * .80], -1)
            e = surroundings(mirrored(n))
            lamp = np.exp(-np.clip(np.maximum(np.abs((x * .77 + z * .64) + .56) - .10, np.abs(-x * .64 + z * .77) - .30), 0, None) / .025)
            back = np.exp(-np.clip(np.maximum(np.abs(np.hypot(x, z) - .84) - .03, np.abs(np.degrees(np.arctan2(z, x)) - 48) / 60 - .42), 0, None) / .02)
            alpha = .03 + .30 * q ** 7 + .62 * lamp * (.55 + .45 * -(x * .77 + z * .64)) + .30 * back
            colour = np.clip(np.array([.80, .90, 1.0]) * (.55 + .5 * e)[..., None] + (lamp + back)[..., None], 0, 1)
            return np.dstack([colour, alpha * (q < 1.03)])
        sheet[0:128, 0:128] = patch(glass, -rim, -rim, rim, rim, 128, 128)
        sheet[128:240, 0:160] = patch(lambda x, z: lit(self.arrow(x, z), 1.0, .5), *self.HORN, 160, 112)
        soft = lambda x, z: np.dstack([np.zeros((*x.shape, 3)), .62 * np.clip(1 - np.hypot(x, z), 0, 1) ** 1.4])
        sheet[0:64, 128:192] = patch(soft, -1, -1, 1, 1, 64, 64)
        sheet[64:96, 128:224] = patch(lambda x, z: lit(box(x, z, 0, 0, .66, .22, .14), .45, .6), -1.35, -.45, 1.35, .45, 96, 32)
        h = self.HOLE
        sheet[0:256, 256:512] = patch(lambda x, z: np.dstack([np.broadcast_to(LUME, (*x.shape, 3)), np.clip(.5 - self.marks(x, z) * 34, 0, 1) * .62]),
                                      self.CX - h, self.CZ - h, self.CX + h, self.CZ + h, 256, 256)
        return spill(sheet)

    def body(self):
        m, cx, cz = Mesh(), self.CX, self.CZ
        foot = rounded(8, 8, 7.7, 7.7, 1.5)
        lid = rounded(8, 8, 7.45, 7.45, 1.25)
        wall(m, 'body', foot, 0, self.PLATE - .22, WALL)
        m.band('body', 'top', foot, self.PLATE - .22, lid, self.PLATE)
        floor_round(m, 'body', lid, cx, cz, self.HOLE + .4, self.PLATE)
        m.face('body', 'parts', [(.8, 0, .8), (15.2, 0, .8), (15.2, 0, 15.2), (.8, 0, 15.2)], [(.1, .30), (.12, .30), (.12, .31), (.1, .31)], [(0, -1, 0)] * 4)
        ways = [dropped(cx, cz, self.BIG - k, self.TIP, self.SMALL - k) for k in (0, .10, .40)]
        wall(m, 'body', ways[0], self.PLATE, self.BEZEL - .34, WALL)
        m.band('body', 'top', ways[0], self.BEZEL - .34, ways[1], self.BEZEL - .12)
        m.band('body', 'top', ways[1], self.BEZEL - .12, ways[2], self.BEZEL)
        floor_round(m, 'body', ways[2], cx, cz, self.HOLE + .2, self.BEZEL)
        m.band('body', 'top', ring(cx, cz, self.HOLE + .2, 48), self.BEZEL, ring(cx, cz, self.HOLE, 48), self.BEZEL - .2)
        wall(m, 'body', ring(cx, cz, self.HOLE, 48), self.DISH, self.BEZEL - .2, WALL, True)
        m.cap('body', 'top', ring(cx, cz, self.HOLE, 48), self.DISH)
        for px, pz, _ in self.screws():
            stud(m, 'body', px, pz, .62, self.PLATE, 1.95)
        for z0, z1 in ((0, .62), (15.38, 16)):
            slab(m, 'body', 6.5, z0, 9.5, z1, 0, 1.85)
        stud(m, 'body', *self.JOINT, .62, self.PLATE, 2.3)
        slab(m, 'body', 7.38, 14.6, 8.62, 15.2, self.PLATE, 2.3)
        return m

    def switch(self, closed):
        m = Mesh()
        spot = bar(m, 'switch', self.JOINT, self.LENGTH, self.WIDE, 2.3, 2.72, 0 if closed else -82)
        x, _, z = spot(self.LENGTH - self.WIDE / 2 - .02, 0, 0)
        look = look_of(BALLS['dark'])
        m.lathe('switch', 'parts', [(.15, 2.7), (.15, 2.82), (.29, 2.9), (.33, 3.05), (.26, 3.2), (0.0, 3.27)], 12, look, (x, 0, z))
        return m

    def lights(self):
        out, line = Mesh(), Mesh()
        x0, z0, x1, z1 = self.HORN
        out.sheet('light', 'clear', x0, z0, x1, z1, self.BEZEL + .03, self.GLOW)
        u0, v0, u1, v1 = self.SLIT
        z = self.JOINT[1] - self.WIDE / 2 + 1.52
        line.face('light', 'clear', [(8 - .45, 2.75, z - 1.35), (8 - .45, 2.75, z + 1.35), (8 + .45, 2.75, z + 1.35), (8 + .45, 2.75, z - 1.35)], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], [(0, 1, 0)] * 4)
        return out, line

    def glass(self):
        m, h, rim, (u0, v0, u1, v1) = Mesh(), self.HOLE, self.HOLE + .1, self.GLASS
        m.sheet('glass', 'light', self.CX - h, self.CZ - h, self.CX + h, self.CZ + h, self.DISH + .008, self.DIAL)
        high, sides = 2.35, 32
        rows = [(rim * math.cos(a), self.BEZEL - .1 + high * math.sin(a)) for a in np.radians([0, 14, 30, 48, 68, 90])]
        for (r0, y0), (r1, y1) in zip(rows, rows[1:]):
            for i in range(sides):
                q = [(r, y, 2 * math.pi * j / sides) for r, y, j in ((r0, y0, i), (r0, y0, i + 1), (r1, y1, i + 1), (r1, y1, i))]
                p = [(self.CX + r * math.cos(a), y, self.CZ + r * math.sin(a)) for r, y, a in q]
                uv = [((u0 + u1) / 2 + (u1 - u0) / 2 * r / rim * .97 * math.cos(a), (v0 + v1) / 2 + (v1 - v0) / 2 * r / rim * .97 * math.sin(a)) for r, y, a in q]
                m.face('glass', 'clear', p, uv, [(r * math.cos(a) / rim, .4 + (y - 2.6) / high, r * math.sin(a) / rim) for r, y, a in q])
        return m

    def moving(self, gravity, eye):
        """What GravitySensorRenderer draws, for the item and the preview."""
        m, look = Mesh(), look_of(BALLS['mercury'], eye, (0, 1, 0) if abs(unit(eye)[1]) < .9 else (0, 0, -1))
        r, h = drop_shape(gravity)
        steps = np.linspace(0, 1, 13)[::-1]
        if gravity > 0:                                    # flat in the middle, round at the edge; the mirror bends more than the shape does
            bend = 1 + 1.5 * gravity
            profile = [(r * k, h * math.sqrt(1 - k ** (2 * bend))) for k in steps]
            tilt = [math.radians(88) * k ** bend for k in steps]
            middle = self.DISH + .02
        else:
            tilt = [math.pi * (1 - k) for k in np.linspace(0, 1, 17)]
            profile = [(r * math.sin(t), r * math.cos(t)) for t in tilt]
            middle = 3.2
        u, w = r * 1.45 if gravity > 0 else 1.7, self.SHADOW
        m.sheet('moving', 'clear', self.CX - u, self.CZ - u, self.CX + u, self.CZ + u, self.DISH + .01, w)
        m.lathe('moving', 'parts', profile, 28, look, (self.CX, middle, self.CZ), tilt=tilt)
        return m

    ITEM = 0.2


class Plumb:
    CX, CZ, OUT, HOLE = 8, 7.0, 6.0, 4.55
    PLATE, BEZEL, DIAL = 1.8, 2.7, 2.2
    JOINT, LENGTH, WIDE = (8, 14.25), 3.5, .85
    HOOK, HIGH = (8, 7.0), 12.2
    FOOT = (2.75, 12.6)
    HEAD = (4.5, 1.75, 11.5, 6.75)
    LAMPS = [(8 + 5.27 * math.cos(math.radians(-90 + (i - 7) * 21.4)), 7.0 + 5.27 * math.sin(math.radians(-90 + (i - 7) * 21.4))) for i in range(15)]
    GLOW, SHAFT, SHADOW, LAMP, SLIT = (cell(0, 0, 140, 100, CLEAR), cell(0, 104, 160, 40, CLEAR), cell(192, 0, 64, 64, CLEAR), cell(192, 64, 48, 48, CLEAR),
                                       cell(0, 150, 112, 32, CLEAR))
    PAINT = cell(256, 0, 256, 256, CLEAR)
    ITEM = 1.0

    @staticmethod
    def head(x, z):
        return np.maximum(polygon(x, z, [(8, 2.75), (10.45, 6.0), (8.55, 5.45), (8.55, 6.4), (7.45, 6.4), (7.45, 5.45), (5.55, 6.0)]), -circle(x, z, 8, 7.0, 1.2))

    @staticmethod
    def shaft(x, z):
        return np.maximum(box(x, z, 8, 9.85, .5, 1.6, .1), -circle(x, z, 8, 7.0, 1.2))

    def ink(self, x, z):
        """Fifteen parts from lamp to lamp, five steps each, and the numbers."""
        d, cx, cz = np.abs(circle(x, z, self.CX, self.CZ, 1.45)) - .04, self.CX, self.CZ
        for k in range(71):
            a = math.radians(-90 - 7 * 21.4 + k * 21.4 / 5)
            if abs(math.cos(a)) >= .16:
                long = k % 5 == 0
                d = np.minimum(d, stroke(x, z, [(cx + 4.38 * math.cos(a), cz + 4.38 * math.sin(a)), (cx + (3.85 if long else 4.12) * math.cos(a), cz + (3.85 if long else 4.12) * math.sin(a))], .10 if long else .055))
        for text, i in (('3', 2), ('6', 5), ('9', 8.15), ('12', 11), ('15', 14)):
            a = math.radians(-90 + (i - 7) * 21.4)
            for line in number(text, cx + 3.38 * math.cos(a), cz + 3.38 * math.sin(a), .72):
                d = np.minimum(d, stroke(x, z, line, .13))
        return d

    def top(self):
        r = Relief(512)
        x, z, cx, cz = r.x, r.z, self.CX, self.CZ
        plate = box(x, z, 8, 8, 7.7, 7.7, 1.1)
        r.lay(plate, self.PLATE, wood(), .35)
        r.inlay(np.abs(box(x, z, 8, 8, 7.0, 7.0, .5)) - .06, metal(BRASS, 1.05))
        for sx in (-1, 1):
            for sz in (-1, 1):
                r.lay(np.maximum(plate, np.abs(x - 8 - sx * 7.7) + np.abs(z - 8 - sz * 7.7) - 3.0), 1.9, metal(BRASS, 1.0, ('along', 45 * sx * sz)), .3)
                px, pz = 8 + sx * 6.75, 8 + sz * 6.75
                r.lay(circle(x, z, px, pz, .42), 2.05, metal(BRASS, 1.05, ('round', px, pz)), .16, 1.88)
                r.engrave(box(x, z, px, pz, .38, .07, 0, 30 * sx + 20 * sz), .14)
        r.sink(box(x, z, 8, 14.0, .42, 2.3, .1), 1.5, garnet(), .1)
        for zz in (0, 16):
            r.lay(box(x, z, 8, zz, 1.5, .62, .15), 1.95, metal(BRASS, 1.0, ('along', 90)), .18)
        r.lay(circle(x, z, *self.FOOT, 1.05), 2.25, metal(BRASS, 1.0, ('round', *self.FOOT)), .25, self.PLATE)
        r.lay(circle(x, z, *self.JOINT, .75), 2.4, metal(BRASS, 1.0, ('round', *self.JOINT)), .2, self.PLATE)
        r.lay(circle(x, z, cx, cz, self.OUT), self.BEZEL, metal(BRASS, .97, ('round', cx, cz)), .42, self.PLATE)
        r.sink(circle(x, z, cx, cz, self.HOLE), self.DIAL, metal(SILVER, 1.0, ('round', cx, cz)), .22)
        for px, pz in self.LAMPS:
            r.lay(circle(x, z, px, pz, .58), 2.85, metal(BRASS, 1.1), .16, self.BEZEL)
            r.sink(circle(x, z, px, pz, .43), 2.6, garnet(), .05)
            r.lay(circle(x, z, px, pz, .42), 2.78, garnet(shine=1.1), .30, 2.6)
        r.inlay(self.ink(x, z), plain('#1a1714'))
        for shape in (self.head(x, z), self.shaft(x, z)):
            r.sink(shape, 2.0, garnet(), .07)
            r.lay(shape + .05, 2.18, garnet(shine=1.0), .26, 2.0)
        return r.draw()

    def parts(self):
        return parts(bar_picture(self.LENGTH, self.WIDE, (1.75, .656, 1.0, .15), metal(BRASS, 1.0, ('along', 0))))

    def clear(self):
        sheet = np.zeros((CLEAR, CLEAR, 4))
        sheet[0:100, 0:140] = patch(lambda x, z: lit(self.head(x, z), .8, .5), *self.HEAD, 140, 100)
        sheet[104:144, 0:160] = patch(lambda x, z: lit(self.shaft(z, x), .6, .5), 7.45, 7.0, 12.25, 9.0, 160, 40)
        soft = lambda x, z: np.dstack([np.zeros((*x.shape, 3)), .55 * np.clip(1 - np.hypot(x, z), 0, 1) ** 1.4])
        sheet[0:64, 192:256] = patch(soft, -1, -1, 1, 1, 64, 64)
        sheet[64:112, 192:240] = patch(lambda x, z: lit(circle(x, z, 0, 0, .42), .75, .75), -1.2, -1.2, 1.2, 1.2, 48, 48)
        sheet[150:182, 0:112] = patch(lambda x, z: lit(box(x, z, 0, 0, 1.0, .15, .12), .45, .6), -1.6, -.45, 1.6, .45, 112, 32)
        h = self.HOLE
        lamp = lambda x, z: np.dstack([np.broadcast_to(LUME, (*x.shape, 3)), .26 * (np.minimum.reduce([-circle(x, z, self.CX, self.CZ, h - .05) * 20, self.head(x, z) * 20, self.shaft(x, z) * 20, self.ink(x, z) * 20]).clip(0, 1))])
        sheet[0:256, 256:512] = patch(lamp, self.CX - h, self.CZ - h, self.CX + h, self.CZ + h, 256, 256)
        return spill(sheet)

    def body(self):
        m, cx, cz = Mesh(), self.CX, self.CZ
        foot, lid = rounded(8, 8, 7.7, 7.7, 1.1), rounded(8, 8, 7.45, 7.45, .85)
        wall(m, 'body', foot, 0, self.PLATE - .25, WOODEN)
        m.band('body', 'top', foot, self.PLATE - .25, lid, self.PLATE)
        floor_round(m, 'body', lid, cx, cz, self.HOLE + .6, self.PLATE)
        m.face('body', 'parts', [(.8, 0, .8), (15.2, 0, .8), (15.2, 0, 15.2), (.8, 0, 15.2)], [(.1, .33), (.12, .33), (.12, .34), (.1, .34)], [(0, -1, 0)] * 4)
        rings = [ring(cx, cz, self.OUT - k, 48) for k in (0, .10, .40)]
        wall(m, 'body', rings[0], self.PLATE, self.BEZEL - .34, WALL)
        m.band('body', 'top', rings[0], self.BEZEL - .34, rings[1], self.BEZEL - .12)
        m.band('body', 'top', rings[1], self.BEZEL - .12, rings[2], self.BEZEL)
        flat = np.tile([0.0, 1, 0], (48, 1))
        m.band('body', 'top', rings[2], self.BEZEL, ring(cx, cz, self.HOLE + .2, 48), self.BEZEL, flat, flat)
        m.band('body', 'top', ring(cx, cz, self.HOLE + .2, 48), self.BEZEL, ring(cx, cz, self.HOLE, 48), self.BEZEL - .2)
        wall(m, 'body', ring(cx, cz, self.HOLE, 48), self.DIAL, self.BEZEL - .2, WALL, True)
        m.cap('body', 'top', ring(cx, cz, self.HOLE, 48), self.DIAL)
        for px, pz in self.LAMPS:
            stud(m, 'body', px, pz, .58, self.BEZEL, 2.88, 8, .1)
        for z0, z1 in ((0, .62), (15.38, 16)):
            slab(m, 'body', 6.5, z0, 9.5, z1, 0, 1.95)
        stud(m, 'body', *self.JOINT, .75, self.PLATE, 2.4)
        # the arm: up from its foot and over the middle of the dial, thinner towards the hook
        look, (fx, fz), (hx, hz) = look_of(BALLS['brass']), self.FOOT, self.HOOK
        m.lathe('body', 'parts', [(1.05, self.PLATE), (1.05, 2.1), (.85, 2.3), (.62, 2.4), (.52, 2.9), (.70, 3.05), (.70, 3.25), (.42, 3.45), (.38, 3.9)], 14, look, (fx, 0, fz))
        way = lambda k: (fx + (hx - fx) * k, fz + (hz - fz) * k)
        line = [(*way(0), 3.7), (*way(0), 7.0), (*way(.02), 9.0), (*way(.10), 11.0), (*way(.27), 12.55), (*way(.50), 13.3), (*way(.75), 13.35), (*way(.93), 13.0), (*way(1.0), 12.35)]
        smooth = []
        p = np.array([(a, y, b) for a, b, y in line])
        q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
        for i in range(len(p) - 1):
            a, b, c, d = q[i:i + 4]
            for u in np.linspace(0, 1, 4, endpoint=False):
                smooth.append(.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3))
        smooth.append(p[-1])
        m.wire('body', 'parts', smooth, np.linspace(.40, .24, len(smooth)), 8, look)
        m.lathe('body', 'parts', [(0, 12.0), (.34, 12.1), (.40, 12.35), (.28, 12.65), (0, 12.75)], 10, look, (hx, 0, hz))
        return m

    def switch(self, closed):
        m = Mesh()
        a = math.radians(90 if closed else 0)
        start = (self.JOINT[0] - math.cos(a) * (self.LENGTH - self.WIDE) / 2, self.JOINT[1] - math.sin(a) * (self.LENGTH - self.WIDE) / 2)
        bar(m, 'switch', start, self.LENGTH, self.WIDE, 2.4, 2.8, 0 if closed else -90)
        return m

    def lights(self):
        out, line = Mesh(), Mesh()
        x0, z0, x1, z1 = self.HEAD
        out.sheet('light', 'clear', x0, z0, x1, z1, self.DIAL + .03, self.GLOW)
        u0, v0, u1, v1 = self.SHAFT
        y = self.DIAL + .04
        line.face('light', 'clear', [(7, y, 7.45), (7, y, 12.25), (9, y, 12.25), (9, y, 7.45)], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], [(0, 1, 0)] * 4)
        u0, v0, u1, v1 = self.SLIT
        z = self.JOINT[1]
        line.face('light', 'clear', [(7.55, 2.83, z - 1.6), (7.55, 2.83, z + 1.6), (8.45, 2.83, z + 1.6), (8.45, 2.83, z - 1.6)], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], [(0, 1, 0)] * 4)
        return out, line

    def glass(self):
        """No glass here: the paint on the dial that shines by itself."""
        h = self.HOLE
        return Mesh().sheet('glass', 'light', self.CX - h, self.CZ - h, self.CX + h, self.CZ + h, self.DIAL + .008, self.PAINT)

    WEIGHT = [(0, 0), (.16, .22), (.62, 1.25), (1.02, 2.05), (1.22, 2.5), (1.25, 2.85), (1.16, 3.05), (.80, 3.15), (.66, 3.3), (.66, 3.45), (.30, 3.55), (.22, 3.8), (0, 3.9)]

    @staticmethod
    def hang(gravity):
        """How high the weight's point hangs over the block's foot."""
        return 2.75 + 3.6 * (1 - min(gravity, 1.0)) ** 1.3

    def moving(self, gravity, eye):
        m, look = Mesh(), look_of(BALLS['lead'], eye, (0, 1, 0) if abs(unit(eye)[1]) < .9 else (0, 0, -1))
        y, (hx, hz) = self.hang(gravity), self.HOOK
        lean, off = (.42, np.array([1.1, .5])) if gravity <= 0 else (0, np.zeros(2))
        turn = np.array([[math.cos(lean), math.sin(lean), 0], [-math.sin(lean), math.cos(lean), 0], [0, 0, 1]])
        weight = Mesh().lathe('moving', 'parts', self.WEIGHT, 20, lambda n: look(n @ turn.T), (0, 0, 0))
        m.add(weight.moved(turn, (hx + off[0], y, hz + off[1])))
        top = np.array([hx + off[0], y, hz + off[1]]) + turn @ np.array([0, 3.85, 0])
        a, b, turns = np.array([hx, 12.05, hz]), top, 7
        coil = []
        for k in np.linspace(0, 1, turns * 8 + 1):
            w = 2 * math.pi * turns * k
            r = .42 * min(1, 8 * k, 8 * (1 - k))
            c = a + (b - a) * k + (np.array([.7, .0, .5]) * math.sin(math.pi * k) if gravity <= 0 else 0)
            coil.append(c + (r * math.cos(w), 0, r * math.sin(w)))
        m.wire('moving', 'parts', coil, .085, 4, look_of(BALLS['steel'], eye, (0, 1, 0) if abs(unit(eye)[1]) < .9 else (0, 0, -1)))
        u = 1.6 + .25 * (y - 2.7)
        m.sheet('moving', 'clear', hx + off[0] - u, hz + off[1] - u, hx + off[0] + u, hz + off[1] + u, self.DIAL + .05, self.SHADOW)
        for px, pz in self.LAMPS[:round(15 * gravity)]:
            m.sheet('moving', 'clear', px - 1.2, pz - 1.2, px + 1.2, pz + 1.2, 2.92, self.LAMP)
        return m


LOOKS = {'quicksilver': Quicksilver, 'plumb': Plumb}


# ---------------------------------------------------------------- the files
def library(prefix):
    texture = lambda name: f'{SPACE}:block/{NAME}_{name}'
    lines = []
    for name in ('top', 'parts', 'clear'):
        lines += ['newmtl ' + name, 'map_Kd ' + texture(name)]
        if name == 'clear':
            lines += ['newmtl light', 'Ka 1 1 1', 'map_Kd ' + texture(name)]
    return '\n'.join(lines) + '\n'


def lighted(mesh):
    out = Mesh()
    out.faces = [(g, 'light', p, uv, n) for g, _, p, uv, n in mesh.faces]
    return out


def obj_model(name, clear=False):
    return {'parent': 'minecraft:block/block', 'loader': 'neoforge:obj', 'model': f'{SPACE}:models/block/{NAME}_{name}.obj',
            'render_type': 'minecraft:translucent' if clear else 'minecraft:solid', 'automatic_culling': False, 'shade_quads': False,
            'ambientocclusion': False, 'textures': {'particle': f'{SPACE}:block/{NAME}_top'}}


def files(look):
    made, out = LOOKS[look](), {}
    colour, cover = made.top()
    out[f'textures/block/{NAME}_top.png'] = picture(colour)
    out[f'textures/block/{NAME}_parts.png'] = picture(made.parts())
    sheet = made.clear()
    out[f'textures/block/{NAME}_clear.png'] = picture(sheet[..., :3], sheet[..., 3])
    out[f'models/block/{NAME}.mtl'] = library(NAME)
    light, line = made.lights()
    pieces = {'body': (made.body(), False), 'read': (made.switch(False), False), 'scale': (made.switch(True), False),
              'arrow': (lighted(light), True), 'line': (lighted(line), True), 'glass': (made.glass(), True)}
    pieces = {k: v for k, v in pieces.items() if v[0].faces}
    for name, (mesh, clear) in pieces.items():
        out[f'models/block/{NAME}_{name}.obj'] = mesh.obj(NAME + '.mtl')
        out[f'models/block/{NAME}_{name}.json'] = obj_model(name, clear)
    # in the hand and in a slot the moving part stands still, as the Moon has it
    for name, mesh in (('moving', made.moving(made.ITEM, unit([.0, .8, .6]))),):
        for part, clear in (('parts', False), ('clear', True)):
            only = Mesh()
            only.faces = [f for f in mesh.faces if f[1] == part]
            out[f'models/block/{NAME}_{name}_{part}.obj'] = only.obj(NAME + '.mtl')
            out[f'models/block/{NAME}_{name}_{part}.json'] = obj_model(name + '_' + part, clear)
    many = []
    for facing, turn in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
        for name, when in (('body', {}), ('glass', {}), ('read', {'mode': 'read'}), ('scale', {'mode': 'scale'}), ('arrow', {'powered': 'true'}),
                           ('line', {'powered': 'true', 'mode': 'scale'})):
            if name in pieces:
                many.append({'when': {'facing': facing, **when}, 'apply': {'model': f'{SPACE}:block/{NAME}_{name}', **({'y': turn} if turn else {})}})
    out[f'blockstates/{NAME}.json'] = {'multipart': many}
    m = Mesh().add(made.body()).add(made.switch(False)).add(made.moving(made.ITEM, unit([0, .84, .54]))).add(made.lights()[0]).add(made.glass())
    out[f'textures/item/{NAME}.png'] = icon(m, {'top': np.dstack([colour, np.ones(colour.shape[:2])]), 'parts': np.dstack([made.parts(), np.ones((PARTS, PARTS))]), 'clear': sheet, 'light': sheet})
    out[f'models/item/{NAME}_flat.json'] = {'gui_light': 'front', 'textures': {'particle': f'{SPACE}:item/{NAME}', 'layer0': f'{SPACE}:item/{NAME}'}, 'elements': [
        {'from': [0, 0, 7.5], 'to': [16, 16, 8.5], 'faces': {'south': {'uv': [0, 0, 16, 16], 'texture': '#layer0'}}}]}
    child = lambda name: {'parent': f'{SPACE}:block/{NAME}_{name}'}
    names = ['body', 'read', 'moving_parts', 'arrow', 'moving_clear'] + (['glass'] if 'glass' in pieces else [])
    out[f'models/item/{NAME}.json'] = {'loader': 'neoforge:separate_transforms', 'gui_light': 'front', 'base': {'parent': f'{SPACE}:item/{NAME}_3d'},
                                      'perspectives': {'gui': {'parent': f'{SPACE}:item/{NAME}_flat'}}}
    out[f'models/item/{NAME}_3d.json'] = {
        'loader': 'neoforge:composite', 'gui_light': 'front', 'textures': {'particle': f'{SPACE}:block/{NAME}_top'},
        'children': {n: child(n) for n in names}, 'item_render_order': names,
        'display': {
            'fixed': {'rotation': [-90, 0, 0], 'translation': [0, 0, -5], 'scale': [.9] * 3},
            'ground': {'translation': [0, 3, 0], 'scale': [.4] * 3},
            'thirdperson_righthand': {'rotation': [72, 0, 0], 'translation': [0, 2.8, 1.5], 'scale': [.38] * 3},
            'firstperson_righthand': {'rotation': [32, 6, 0], 'translation': [.6, 3.4, 0], 'scale': [.38] * 3},
            'firstperson_lefthand': {'rotation': [32, -6, 0], 'translation': [.6, 3.4, 0], 'scale': [.38] * 3}}}
    return out


def icon(mesh, pictures, size=64):
    """What a slot shows: the thing from above and in front, with a dark line round it."""
    a = math.radians(57)
    eye, low, high = np.array([8, 3.4, 8]) + 200 * np.array([0, math.sin(a), math.cos(a)]), *(np.array([[c] * 3 for c in (0.0, 1.0)]))
    dark, pale = (np.asarray(photograph(mesh, pictures, eye, (8, 3.4, 8), (size, size), 2 * math.degrees(math.atan(8.45 / 200)), 8, tuple(g)), float) / 255 for g in (low, high))
    cover = np.clip(1 - (pale - dark).mean(-1), 0, 1)
    colour = np.clip(dark / np.maximum(cover, 1e-3)[..., None] * 1.12, 0, 1)
    solid = cover > .45
    wide = np.pad(solid, 1)
    near = wide[:-2, 1:-1] | wide[2:, 1:-1] | wide[1:-1, :-2] | wide[1:-1, 2:]
    colour[near & ~solid] = rgb('#160d08')
    return picture(colour, (solid | near).astype(float))


def data(content):
    if isinstance(content, dict):
        return (json.dumps(content, indent=2) + '\n').encode()
    if isinstance(content, str):
        return content.encode()
    buffer = io.BytesIO()
    content.save(buffer, 'PNG')
    return buffer.getvalue()


def preview(folder):
    folder = pathlib.Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    for look, kind in LOOKS.items():
        if look not in sys.argv and any(k in sys.argv for k in LOOKS):
            continue
        made = kind()
        colour, _ = made.top()
        solid = lambda c: np.dstack([c, np.ones(c.shape[:2])])
        pictures = {'top': solid(colour), 'parts': solid(made.parts()), 'clear': made.clear()}
        pictures['light'] = pictures['clear']
        light, line = made.lights()
        shots = []
        for gravity, closed, eye in ((1, False, (8, 40, 14)), (.2, True, (8, 40, 14)), (0, True, (8, 40, 14)), (1, True, (24, 15, 26)), (.2, False, (24, 15, 26)), (0, False, (-6, 9, 24))):
            m = Mesh().add(made.body()).add(made.switch(closed)).add(made.moving(gravity, unit(np.array(eye) - (8, 3, 8)))).add(made.glass())
            if gravity > 0:
                m.add(light)
                if closed:
                    m.add(line)
            shots.append(photograph(m, pictures, eye, (8, 2.4, 7.8), (560, 560), 27 if eye[1] > 30 else 32))
        sheet = Image.new('RGB', (1680, 1120))
        for i, shot in enumerate(shots):
            sheet.paste(shot, (560 * (i % 3), 560 * (i // 3)))
        sheet.save(folder / f'{look}.png')
        print(look, {k: len(m.faces) for k, m in (('body', made.body()), ('switch', made.switch(True)), ('glass', made.glass()), ('moving', made.moving(1, (0, 1, 0))))}, 'faces')


def main():
    options = dict(zip(sys.argv[1:], sys.argv[2:] + ['']))
    if '--preview' in options:
        return preview(options['--preview'])
    look, target = options.get('--look', GAME), ASSETS
    if '--into' in options:
        root = pathlib.Path(options['--into'])
        target = root / 'assets' / SPACE
        target.mkdir(parents=True, exist_ok=True)
        (root / 'pack.mcmeta').write_text(json.dumps({'pack': {'pack_format': 34, 'description': f'Gravity Sensor: {look}'}}), encoding='utf-8')
    wrong = []
    for name, content in files(look).items():
        path, new = target / name, data(content)
        old = path.read_bytes() if path.exists() else None
        if old is not None and old.replace(b'\r\n', b'\n') == new.replace(b'\r\n', b'\n'):
            continue
        wrong.append(name)
        if '--check' not in sys.argv:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(new)
    if '--check' in sys.argv and wrong:
        sys.exit('not what tools/generate-ship-art.py makes: ' + ', '.join(wrong))
    print(f'{len(wrong)} files ' + ('differ' if '--check' in sys.argv else 'written'))


if __name__ == '__main__':
    main()
