#!/usr/bin/env python3
"""Textures, models and block state of the Gravity Sensor (ascension-compat-sable). Original art, drawn here with tools/instrument_kit.py;
run again to get the same files.

    python tools/generate-ship-art.py               write the files
    python tools/generate-ship-art.py --check       fail if a file is not what this script makes
    python tools/generate-ship-art.py --preview X   pictures without the game, in folder X

A silvered dial on walnut, and in the corner beside it a weight on a spring: it hangs low where gravity is strong and floats where there is none.
As many of the fifteen lamps round the dial burn as the gravity is strong. A lit red arrow points where the signal goes; its shaft lights up, and
the tap at the back stands in line with it, only while the plate passes a signal on. What stands up tall keeps to its corner, so that from a seat
on any of the four sides it hides no number, no lamp and no part of the arrow.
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
from instrument_kit import (BRASS, DARK, KEY, SILVER, STEEL, Mesh, Relief, arc, ball, box, circle, garnet, look_of,
                            metal, mirrored, noise, number, photograph, picture, plain, polished, polygon, ramp, rgb,
                            ring, rounded, stroke, surroundings, through, unit, wood)

ASSETS = pathlib.Path(__file__).resolve().parent.parent / 'modules/compat/sable/src/main/resources/assets/ascension_compat_sable'
SPACE, NAME = 'ascension_compat_sable', 'gravity_sensor'
PARTS, CLEAR = 256, 512                                    # pixels of the pictures for round parts and for what is seen through
WHITE_HOT, HOT, EMBER = rgb('#ffc79a'), rgb('#ff3a16'), rgb('#cf0d08')
LUME = rgb('#f3e6c0')                                      # the paint on a pilot's instruments that can be read in the dark


# ---------------------------------------------------------------- pictures
def cell(x, y, w, h, of=PARTS):
    return x / of, y / of, (x + w) / of, (y + h) / of


BALLS = {'brass': cell(0, 0, 64, 64), 'steel': cell(64, 0, 64, 64), 'dark': cell(128, 0, 64, 64), 'lead': cell(192, 0, 64, 64)}
WALL, WOODEN = cell(0, 64, 256, 16), cell(0, 80, 256, 16)
BAR = cell(0, 96, 128, 48)                                 # the tap's handle, from above
TURN = 0.4                                                 # a wall's picture goes this much further than once round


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
    for name, colour in (('brass', polished(BRASS)), ('steel', polished(STEEL)), ('dark', polished(DARK)), ('lead', turned(BRASS))):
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


# ---------------------------------------------------------------- the instrument
class Plumb:
    CX, CZ, OUT, HOLE = 8, 5.75, 5.15, 3.85                # the dial
    PLATE, BEZEL, DIAL = 1.8, 2.7, 2.2
    JOINT, LENGTH, WIDE = (8, 13.2), 3.5, .85              # the tap
    FOOT, HOOK, HIGH = (14.55, 14.6), (14.0, 12.2), 10.2   # the crook the weight hangs from, and its dish
    DISH, DISH_OUT, DISH_IN = 1.95, 1.6, 1.32
    HEAD = (4.92, 1.6, 11.08, 6.0)
    ROUND = 4.5
    LAMPS = [(8 + 4.5 * math.cos(math.radians(-90 + (i - 7) * 21.4)), 5.75 + 4.5 * math.sin(math.radians(-90 + (i - 7) * 21.4))) for i in range(15)]
    GLOW, SHAFT, SHADOW, LAMP, SLIT = (cell(0, 0, 140, 100, CLEAR), cell(0, 104, 160, 40, CLEAR), cell(192, 0, 64, 64, CLEAR), cell(192, 64, 48, 48, CLEAR),
                                       cell(0, 150, 112, 32, CLEAR))
    PAINT = cell(256, 0, 256, 256, CLEAR)
    ITEM = 1.0

    def __init__(self, bold=False):
        """bold: for the slot, where a lamp is two pixels wide: fewer and larger things, no fine lines."""
        self.bold, self.fat = bold, 1.7 if bold else 1

    def head(self, x, z):
        k = 1.28 if self.bold else 1
        return polygon(x, z, [(8 + a * k, 5.75 + b * k) for a, b in ((0, -3.42), (1.95, -.42), (.52, -.86), (.52, .0), (-.52, .0), (-.52, -.86), (-1.95, -.42))])

    def shaft(self, x, z):
        return box(x, z, 8, 7.62 if not self.bold else 7.9, .52 if not self.bold else .66, 1.72, .1)

    def ink(self, x, z):
        """Fifteen parts from lamp to lamp, five steps each, and the numbers."""
        d, cx, cz = np.full(x.shape, 1e9), self.CX, self.CZ
        if self.bold:
            return d
        for k in range(71):
            a = math.radians(-90 - 7 * 21.4 + k * 21.4 / 5)
            long = k % 5 == 0
            d = np.minimum(d, stroke(x, z, [(cx + r * math.cos(a), cz + r * math.sin(a)) for r in (3.70, 3.28 if long else 3.50)], .09 if long else .05))
        for text, i in (('3', 2), ('6', 5), ('9', 9), ('12', 11.1), ('15', 13.9)):
            a = math.radians(-90 + (i - 7) * 21.4)
            for line in number(text, cx + 2.78 * math.cos(a), cz + 2.78 * math.sin(a), .72):
                d = np.minimum(d, stroke(x, z, line, .13))
        return d

    def top(self):
        r = Relief(512)
        x, z, cx, cz = r.x, r.z, self.CX, self.CZ
        plate = box(x, z, 8, 8, 7.7, 7.7, 1.1)
        r.lay(plate, self.PLATE, wood(), .35)
        if not self.bold:
            r.inlay(np.abs(box(x, z, 8, 8, 7.0, 7.0, .5)) - .06, metal(BRASS, 1.05))
        for sx in (-1, 1):
            for sz in (-1, 1):
                r.lay(np.maximum(plate, np.abs(x - 8 - sx * 7.7) + np.abs(z - 8 - sz * 7.7) - 3.0), 1.9, metal(BRASS, 1.0, ('along', 45 * sx * sz)), .3)
                if (sx, sz) != (1, 1) and not self.bold:
                    px, pz = 8 + sx * 6.75, 8 + sz * 6.75
                    r.lay(circle(x, z, px, pz, .42), 2.05, metal(BRASS, 1.05, ('round', px, pz)), .16, 1.88)
                    r.engrave(box(x, z, px, pz, .38, .07, 0, 30 * sx + 20 * sz), .14)
        r.sink(box(x, z, 8, 13.2, .42, 3.1, .1), 1.5, garnet(), .1)
        for zz in (0, 16):
            r.lay(box(x, z, 8, zz, 1.5, .62, .15), 1.95, metal(BRASS, 1.0, ('along', 90)), .18)
        if not self.bold:
            r.lay(circle(x, z, *self.HOOK, self.DISH_OUT), 2.25, metal(BRASS, .97, ('round', *self.HOOK)), .2, self.PLATE)
            r.sink(circle(x, z, *self.HOOK, self.DISH_IN), self.DISH, metal(SILVER, .9, ('round', *self.HOOK)), .12)
        r.lay(circle(x, z, *self.FOOT, .82), 2.25, metal(BRASS, 1.0, ('round', *self.FOOT)), .25, self.PLATE)
        r.lay(circle(x, z, *self.JOINT, .75), 2.4, metal(BRASS, 1.0, ('round', *self.JOINT)), .2, self.PLATE)
        r.lay(circle(x, z, cx, cz, self.OUT), self.BEZEL, metal(BRASS, .97, ('round', cx, cz)), .42, self.PLATE)
        r.sink(circle(x, z, cx, cz, self.HOLE), self.DIAL, metal(SILVER, 1.0, ('round', cx, cz)), .22)
        for px, pz in self.LAMPS[::2] if self.bold else self.LAMPS:
            k = 1.35 if self.bold else 1
            r.lay(circle(x, z, px, pz, .51 * k), 2.85, metal(BRASS, 1.1), .16, self.BEZEL)
            r.sink(circle(x, z, px, pz, .39 * k), 2.6, garnet(), .05)
            r.lay(circle(x, z, px, pz, .38 * k), 2.78, garnet(shine=1.1), .28, 2.6)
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
        sheet[104:144, 0:160] = patch(lambda x, z: lit(self.shaft(z, x), .6, .5), 5.2, 7.0, 10.0, 9.0, 160, 40)
        soft = lambda x, z: np.dstack([np.zeros((*x.shape, 3)), .55 * np.clip(1 - np.hypot(x, z), 0, 1) ** 1.4])
        sheet[0:64, 192:256] = patch(soft, -1, -1, 1, 1, 64, 64)
        sheet[64:112, 192:240] = patch(lambda x, z: lit(circle(x, z, 0, 0, .38 * (1.35 if self.bold else 1)), .66, .75), -1.05, -1.05, 1.05, 1.05, 48, 48)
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
        if not self.bold:
            dish = [ring(*self.HOOK, r, 24) for r in (self.DISH_OUT, self.DISH_OUT - .12, self.DISH_IN + .12, self.DISH_IN)]
            wall(m, 'body', dish[0], self.PLATE, 2.13, WALL)
            for a, b, y0, y1 in ((dish[0], dish[1], 2.13, 2.25), (dish[1], dish[2], 2.25, 2.25), (dish[2], dish[3], 2.25, 2.15)):
                m.band('body', 'top', a, y0, b, y1)
            wall(m, 'body', dish[3], self.DISH, 2.15, WALL, True)
            m.cap('body', 'top', dish[3], self.DISH)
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
            stud(m, 'body', px, pz, .51, self.BEZEL, 2.88, 8, .1)
        for z0, z1 in ((0, .62), (15.38, 16)):
            slab(m, 'body', 6.5, z0, 9.5, z1, 0, 1.95)
        stud(m, 'body', *self.JOINT, .75, self.PLATE, 2.4)
        # the crook: up from its foot in the corner and over the dish, thinner towards the hook
        look, (fx, fz), (hx, hz) = look_of(BALLS['brass']), self.FOOT, self.HOOK
        m.lathe('body', 'parts', [(.82, self.PLATE), (.82, 2.05), (.68, 2.25), (.50, 2.35), (.42, 2.8), (.58, 2.92), (.58, 3.1), (.36, 3.3), (.32, 3.7)], 14, look, (fx, 0, fz))
        way = lambda k: (fx + (hx - fx) * k, fz + (hz - fz) * k)
        line = [(*way(0), 3.5), (*way(0), 6.0), (*way(0), 8.6), (*way(.08), 10.2), (*way(.34), 11.3), (*way(.68), 11.35), (*way(.94), 10.75), (*way(1.0), 10.3)]
        smooth = []
        p = np.array([(a, y, b) for a, b, y in line])
        q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
        for i in range(len(p) - 1):
            a, b, c, d = q[i:i + 4]
            for u in np.linspace(0, 1, 4, endpoint=False):
                smooth.append(.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3))
        smooth.append(p[-1])
        m.wire('body', 'parts', smooth, np.linspace(.34, .20, len(smooth)) * self.fat, 8, look)
        m.lathe('body', 'parts', [(0, 9.95), (.28, 10.03), (.33, 10.24), (.23, 10.5), (0, 10.58)], 10, look, (hx, 0, hz))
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
        line.face('light', 'clear', [(7, y, 5.2), (7, y, 10.0), (9, y, 10.0), (9, y, 5.2)], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], [(0, 1, 0)] * 4)
        u0, v0, u1, v1 = self.SLIT
        z = self.JOINT[1]
        line.face('light', 'clear', [(7.55, 2.83, z - 1.6), (7.55, 2.83, z + 1.6), (8.45, 2.83, z + 1.6), (8.45, 2.83, z - 1.6)], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], [(0, 1, 0)] * 4)
        return out, line

    def glass(self):
        """No glass here: the paint on the dial that shines by itself."""
        h = self.HOLE
        return Mesh().sheet('glass', 'light', self.CX - h, self.CZ - h, self.CX + h, self.CZ + h, self.DIAL + .008, self.PAINT)

    WEIGHT = [(0, 0), (.12, .19), (.47, 1.06), (.78, 1.74), (.93, 2.13), (.95, 2.42), (.88, 2.59), (.61, 2.68), (.50, 2.81), (.50, 2.93), (.23, 3.02), (.17, 3.23), (0, 3.32)]

    @staticmethod
    def hang(gravity):
        """How high the weight's point hangs over the block's foot."""
        return 2.6 + 2.7 * (1 - min(gravity, 1.0)) ** 1.3

    def moving(self, gravity, eye):
        m, look = Mesh(), look_of(BALLS['lead'], eye, (0, 1, 0) if abs(unit(eye)[1]) < .9 else (0, 0, -1))
        y, (hx, hz) = self.hang(gravity), self.HOOK
        lean, off = (.35, np.array([.35, -.3])) if gravity <= 0 else (0, np.zeros(2))
        turn = np.array([[math.cos(lean), math.sin(lean), 0], [-math.sin(lean), math.cos(lean), 0], [0, 0, 1]])
        weight = Mesh().lathe('moving', 'parts', [(r * self.fat, h) for r, h in self.WEIGHT], 20, lambda n: look(n @ turn.T), (0, 0, 0))
        m.add(weight.moved(turn, (hx + off[0], y, hz + off[1])))
        top = np.array([hx + off[0], y, hz + off[1]]) + turn @ np.array([0, 3.27, 0])
        a, b, turns = np.array([hx, 10.0, hz]), top, 7 if not self.bold else 4
        coil = []
        for k in np.linspace(0, 1, turns * 8 + 1):
            w = 2 * math.pi * turns * k
            r = .36 * self.fat * min(1, 8 * k, 8 * (1 - k))
            c = a + (b - a) * k + (np.array([.45, .0, .3]) * math.sin(math.pi * k) if gravity <= 0 else 0)
            coil.append(c + (r * math.cos(w), 0, r * math.sin(w)))
        m.wire('moving', 'parts', coil, .075 * self.fat ** 2, 4, look_of(BALLS['steel'], eye, (0, 1, 0) if abs(unit(eye)[1]) < .9 else (0, 0, -1)))
        u = self.DISH_IN
        m.sheet('moving', 'clear', hx - u, hz - u, hx + u, hz + u, self.DISH + .03, self.SHADOW)
        for px, pz in self.LAMPS[::2] if self.bold else self.LAMPS[:round(15 * gravity)]:
            m.sheet('moving', 'clear', px - 1.05, pz - 1.05, px + 1.05, pz + 1.05, 2.92, self.LAMP)
        return m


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


def files():
    made, out = Plumb(), {}
    colour, cover = made.top()
    out[f'textures/block/{NAME}_top.png'] = picture(colour)
    out[f'textures/block/{NAME}_parts.png'] = picture(made.parts())
    sheet = made.clear()
    out[f'textures/block/{NAME}_clear.png'] = picture(sheet[..., :3], sheet[..., 3])
    out[f'models/block/{NAME}.mtl'] = library(NAME)
    light, line = made.lights()
    pieces = {'body': (made.body(), False), 'read': (made.switch(False), False), 'scale': (made.switch(True), False),
              'arrow': (lighted(light), True), 'line': (lighted(line), True), 'glass': (made.glass(), True)}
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
            many.append({'when': {'facing': facing, **when}, 'apply': {'model': f'{SPACE}:block/{NAME}_{name}', **({'y': turn} if turn else {})}})
    out[f'blockstates/{NAME}.json'] = {'multipart': many}
    slot = Plumb(True)
    m = Mesh().add(slot.body()).add(slot.moving(1, unit([0, .84, .54]))).add(slot.lights()[0]).add(slot.lights()[1])
    solid = lambda c: np.dstack([c, np.ones(c.shape[:2])])
    out[f'textures/item/{NAME}.png'] = icon(m, {'top': solid(slot.top()[0]), 'parts': solid(slot.parts()), 'clear': slot.clear(), 'light': slot.clear()})
    out[f'models/item/{NAME}_flat.json'] = {'gui_light': 'front', 'textures': {'particle': f'{SPACE}:item/{NAME}', 'layer0': f'{SPACE}:item/{NAME}'}, 'elements': [
        {'from': [0, 0, 7.5], 'to': [16, 16, 8.5], 'faces': {'south': {'uv': [0, 0, 16, 16], 'texture': '#layer0'}}}]}
    child = lambda name: {'parent': f'{SPACE}:block/{NAME}_{name}'}
    names = ['body', 'read', 'moving_parts', 'arrow', 'moving_clear', 'glass']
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
    """What a slot shows: the thing from above and in front, with a dark line round it. Its contours are drawn a little harder than they are,
    because the game mixes it with its half-sized copy where a slot is smaller than the picture."""
    a = math.radians(58)
    eye, low, high = np.array([8, 3.4, 7.6]) + 200 * np.array([0, math.sin(a), math.cos(a)]), *(np.array([[c] * 3 for c in (0.0, 1.0)]))
    dark, pale = (np.asarray(photograph(mesh, pictures, eye, (8, 2.5, 8.1), (size, size), 2 * math.degrees(math.atan(8.35 / 200)), 8, tuple(g)), float) / 255 for g in (low, high))
    cover = np.clip(1 - (pale - dark).mean(-1), 0, 1)
    colour = dark / np.maximum(cover, 1e-3)[..., None] * 1.12
    solid = cover > .45
    near = [np.roll(np.where(solid[..., None], colour, 0), s, (0, 1)) for s in ((1, 0), (-1, 0), (0, 1), (0, -1))]
    count = sum(np.roll(solid, s, (0, 1)) for s in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    colour = np.clip(colour + .55 * (colour - sum(near) / np.maximum(count, 1)[..., None]) * (count > 0)[..., None], 0, 1)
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
    made = Plumb()
    solid = lambda c: np.dstack([c, np.ones(c.shape[:2])])
    pictures = {'top': solid(made.top()[0]), 'parts': solid(made.parts()), 'clear': made.clear()}
    pictures['light'] = pictures['clear']
    light, line = made.lights()

    def seen(gravity, closed, eye, size, wide):
        m = Mesh().add(made.body()).add(made.switch(closed)).add(made.moving(gravity, unit(np.array(eye) - (8, 3, 8)))).add(made.glass())
        for part, on in ((light, gravity > 0), (line, gravity > 0 and closed)):
            if on:
                m.add(part)
        return photograph(m, pictures, eye, (8, 2.4, 7.8), (size, size), wide)
    sheet = Image.new('RGB', (1680, 1540))
    for i, (gravity, closed, eye) in enumerate(((1, True, (8, 40, 14)), (.2, False, (24, 15, 26)), (0, True, (-6, 11, 26)))):
        sheet.paste(seen(gravity, closed, eye, 560, 27 if eye[1] > 30 else 34), (560 * i, 0))
    # from a seat one block away on each of the four sides, and from one two blocks away
    for i, (dx, dz) in enumerate(((0, 1), (1, 0), (0, -1), (-1, 0))):
        for j, (far, high) in enumerate(((20, 24), (34, 22))):
            sheet.paste(seen(1, i % 2 == 0, (8 + dx * far, 2 + high, 8 + dz * far), 420, 30 if j == 0 else 24), (420 * i, 560 + 420 * j))
    sheet.save(folder / 'gravity_sensor.png')
    print({k: len(m.faces) for k, m in (('body', made.body()), ('switch', made.switch(True)), ('glass', made.glass()), ('moving', made.moving(1, (0, 1, 0))))}, 'faces')


def main():
    options = dict(zip(sys.argv[1:], sys.argv[2:] + ['']))
    if '--preview' in options:
        return preview(options['--preview'])
    wrong = []
    for name, content in files().items():
        path, new = ASSETS / name, data(content)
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
