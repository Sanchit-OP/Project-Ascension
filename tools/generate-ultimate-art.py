#!/usr/bin/env python3
"""The pictures the ultimates are drawn with (docs/progression/combat-spectacle.md section 4): white light on black, tinted by the game in each path's colour,
and the four signs for the ring by the hotbar. All shapes are our own, drawn here; the same every time.

    python tools/generate-ultimate-art.py [--preview FILE]
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat/textures"
EFFECT, HUD = ASSETS / "effect/ultimate", ASSETS / "gui/hud"
SS = 4


def canvas(size):
    im = Image.new("L", (size * SS, size * SS), 0)
    return im, ImageDraw.Draw(im)


def glow(im, size, soft=2.2, much=0.75):
    """Shrinks a drawing and lays its own soft light under it."""
    sharp = np.asarray(im.resize((size, size), Image.LANCZOS), float) / 255
    wide = np.asarray(im.filter(ImageFilter.GaussianBlur(soft * SS)).resize((size, size), Image.LANCZOS), float) / 255
    return np.clip(sharp + wide * much, 0, 1)


def at(size, turn, r):
    """A point on a drawing: r is 0 in the middle and 1 at the edge."""
    c = size * SS / 2
    return c + math.cos(turn) * r * c, c + math.sin(turn) * r * c


def ring(d, size, r, wide, fill=255):
    c, a, b = size * SS / 2, r * size * SS / 2, wide * size * SS / 2
    d.ellipse([c - a - b / 2, c - a - b / 2, c + a + b / 2, c + a + b / 2], outline=fill, width=max(1, round(b)))


def halo():
    y, x = np.mgrid[-1:1:64j, -1:1:64j]
    return np.clip(1 - np.hypot(x, y), 0, 1) ** 2.4


def streak():
    """From its tail on the left to its head: thin, and brightest just before the end."""
    y, x = np.mgrid[-1:1:32j, 0:1:128j]
    along = np.clip(x, 0, 1) ** 1.6 * np.clip((1 - x) / 0.10, 0, 1) ** 0.6
    return np.clip(along * (np.exp(-(y / 0.20) ** 2) + 0.35 * np.exp(-(y / 0.55) ** 2) * (1 - y ** 2)), 0, 1)


def star():
    y, x = np.mgrid[-1:1:64j, -1:1:64j]
    r = np.hypot(x, y)
    fade = np.clip(1 - r, 0, 1)
    cross = np.exp(-(np.abs(x) * 26)) * fade ** 1.5 + np.exp(-(np.abs(y) * 26)) * fade ** 1.5
    return np.clip(cross + np.exp(-(r / 0.13) ** 2) + 0.25 * fade ** 3, 0, 1)


def thin_ring():
    im, d = canvas(256)
    ring(d, 256, 0.95, 0.022)
    return glow(im, 256, 2.0, 0.9)


def shock():
    """A wave running outward: a sharp front and light that trails behind it."""
    y, x = np.mgrid[-1:1:256j, -1:1:256j]
    r, a = np.hypot(x, y), np.arctan2(y, x)
    torn = 0.010 * np.sin(a * 5 + 1) + 0.008 * np.sin(a * 13 + 2) + 0.006 * np.sin(a * 29 + 4)
    front = 0.93 + torn
    return np.where(r < front, np.exp(-(front - r) / 0.055) + 0.18 * np.exp(-(front - r) / 0.22), np.clip(1 - (r - front) / 0.025, 0, 1))


def cracks():
    """The ground split from the middle: seven large ones that fork, wide where they start."""
    rng = np.random.default_rng(41)
    im, d = canvas(256)

    def run(x, y, way, wide, left):
        while left > 0 and wide > 0.6:
            step = rng.uniform(0.08, 0.17)
            nx, ny = x + math.cos(way) * step, y + math.sin(way) * step
            c = 128 * SS
            side = way + math.pi / 2
            next_wide = wide * rng.uniform(0.66, 0.82)
            w, n = wide * SS / 2, next_wide * SS / 2
            d.polygon([(c + x * c + math.cos(side) * w, c + y * c + math.sin(side) * w), (c + nx * c + math.cos(side) * n, c + ny * c + math.sin(side) * n),
                       (c + nx * c - math.cos(side) * n, c + ny * c - math.sin(side) * n), (c + x * c - math.cos(side) * w, c + y * c - math.sin(side) * w)], fill=255)
            if rng.random() < 0.2:
                run(nx, ny, way + rng.choice([-1, 1]) * rng.uniform(0.5, 1.0), wide * 0.55, left * 0.5)
            x, y, wide, left = nx, ny, next_wide, left - step
            way += rng.choice([-1, 1]) * rng.uniform(0.15, 0.5)
    for i in range(7):
        run(0.0, 0.0, 2 * math.pi * i / 7 + rng.uniform(-0.25, 0.25), rng.uniform(9, 13), rng.uniform(0.80, 0.94))
    out = glow(im, 256, 3.0, 0.8)
    y, x = np.mgrid[-1:1:256j, -1:1:256j]
    r = np.hypot(x, y)
    return np.clip(out * np.clip(1.25 - r, 0, 1) + 0.55 * np.exp(-(r / 0.13) ** 2), 0, 1)


def slash():
    """One thin cut from left to right: a sliver, thickest past its middle, with nothing soft about its upper edge."""
    y, x = np.mgrid[1:-1:128j, -1:1:256j]
    bow = 0.30 * (1 - x ** 2) - 0.10
    thick = 0.16 * np.clip(1 - np.abs((x - 0.12) / (1.12 - 0.0 * x)) ** 1.7, 0, 1) * np.where(np.abs(x) < 0.99, 1, 0)
    above = y - bow
    blade = np.where(above > 0, np.exp(-above / 0.012), np.where(-above < thick, 1 - (np.maximum(-above, 0) / np.maximum(thick, 1e-6)) ** 0.7, 0))
    return np.clip(blade + 0.22 * np.exp(-np.abs(above) / 0.07) * np.clip(1 - x ** 2, 0, 1), 0, 1) * np.clip((1 - np.abs(x)) / 0.12, 0, 1)


def forge_mark():
    """Vanguard: straight cuts. A square turned on its corner inside a ring, with short bars pointing in where the blow will fall."""
    im, d = canvas(256)
    ring(d, 256, 0.96, 0.02)
    for i in range(4):
        a, b = math.pi / 2 * i, math.pi / 2 * (i + 1)
        (x, y), (u, v) = at(256, a, 0.80), at(256, b, 0.80)
        for lo, hi in ((0.05, 0.40), (0.60, 0.95)):
            d.line([x + (u - x) * lo, y + (v - y) * lo, x + (u - x) * hi, y + (v - y) * hi], fill=230, width=5 * SS // 2)
        d.polygon([at(256, a - 0.045, 0.90), at(256, a + 0.045, 0.90), at(256, a, 0.44)], fill=255)
    for i in range(24):
        a = 2 * math.pi * (i + 0.5) / 24
        d.line([at(256, a, 0.89), at(256, a, 0.93)], fill=190, width=3 * SS // 2)
    return glow(im, 256)


def chart_mark():
    """Aetherwright: a chart of the sky as it is drawn by hand, all hairlines: circles, a scale round the rim, and seven stars joined by lines that never close."""
    size = 512
    im, d = canvas(size)
    for r, wide, fill in ((0.975, 0.0045, 255), (0.945, 0.0025, 150), (0.70, 0.0022, 120), (0.44, 0.0022, 95)):
        ring(d, size, r, wide, fill)
    for i in range(144):
        turn = 2 * math.pi * i / 144
        d.line([at(size, turn, 0.918 if i % 12 == 0 else 0.930 if i % 4 == 0 else 0.937), at(size, turn, 0.945)], fill=230 if i % 12 == 0 else 130, width=SS)
    for i in range(12):                 # the lines of the hours do not reach the middle
        turn = 2 * math.pi * (i + 0.5) / 12
        d.line([at(size, turn, 0.44), at(size, turn, 0.918)], fill=42, width=SS)
    c = size * SS / 2
    for tilt in (0.55, 2.35):           # two ways a planet goes
        path = []
        for k in range(181):
            t = 2 * math.pi * k / 180
            x, y = math.cos(t) * 0.80, math.sin(t) * 0.36
            path.append((c + (x * math.cos(tilt) - y * math.sin(tilt)) * c, c + (x * math.sin(tilt) + y * math.cos(tilt)) * c))
        d.line(path, fill=78, width=SS)
    stars = [(205, .86, 1.0), (168, .52, .7), (112, .74, 1.2), (38, .36, .8), (352, .80, 1.0), (298, .58, .7), (243, .40, .9), (72, .86, .7)]
    p = [at(size, math.radians(a), r) for a, r, _ in stars]
    for a, b in ((0, 1), (1, 2), (1, 3), (3, 4), (3, 5), (5, 6), (2, 7)):
        (x, y), (u, v) = p[a], p[b]     # a line stops short of its star
        far = math.hypot(u - x, v - y)
        off = 15 * SS / far
        d.line([(x + (u - x) * off, y + (v - y) * off), (u - (u - x) * off, v - (v - y) * off)], fill=205, width=round(1.4 * SS))
    for (x, y), (_, _, big) in zip(p, stars):
        r, w = 11 * SS * big, 2.0 * SS * big
        d.polygon([(x, y - r), (x + w, y - w), (x + r, y), (x + w, y + w), (x, y + r), (x - w, y + w), (x - r, y), (x - w, y - w)], fill=255)
        q = 15 * SS * big
        d.ellipse([x - q, y - q, x + q, y + q], outline=110, width=SS)
    return glow(im, size, 2.0, 0.5)


def galaxy():
    """One great wheel of stars, seen a little from the side: a burning middle, two arms and what is between them, lanes of dust, and thousands of single stars."""
    size = 512
    y, x = np.mgrid[-1:1:size * 1j, -1:1:size * 1j]
    turn = 0.5
    u, v = x * math.cos(turn) + y * math.sin(turn), (-x * math.sin(turn) + y * math.cos(turn)) / 0.62
    r, a = np.hypot(u, v), np.arctan2(v, u)
    winding = a - 2.9 * np.log(r + 0.06)
    arms = (0.5 + 0.5 * np.cos(2 * winding)) ** 2.2 + 0.32 * (0.5 + 0.5 * np.cos(2 * winding + 2.1)) ** 5
    clumps = smoke(31, size, 6, 6)
    fine = smoke(77, size, 16, 5)
    dust = np.clip((smoke(5, size, 8, 5) - 0.46) * 5, 0, 1) * (0.5 + 0.5 * np.cos(2 * winding - 0.75)) ** 3
    fade = np.clip(1 - r / 0.97, 0, 1) ** 1.15
    disc = arms * np.clip((clumps - 0.28) * 2.4, 0, 1.3) * (0.55 + 0.9 * np.clip((fine - 0.35) * 2.5, 0, 1)) * fade * np.exp(-r * 0.6)
    light = 1.55 * disc * (1 - 0.8 * dust) + 0.95 * np.exp(-(r / 0.10) ** 1.3) + 0.34 * np.exp(-r / 0.17) + 0.07 * fade ** 2 * clumps
    rng = np.random.default_rng(3)
    many = rng.random((size, size))
    light += np.where(many < 0.012 * np.clip(disc * 2.2 + 0.05, 0, 1), rng.random((size, size)) ** 2 * 0.9, 0) * (fade > 0)
    return np.clip(light, 0, 1) * np.clip((1 - np.maximum(np.abs(x), np.abs(y))) / 0.06, 0, 1)


def stars():
    """A field of stars that joins on to itself on every side: many faint ones, a few bright, the brightest with the thin cross that an eye sees."""
    size = 512
    rng = np.random.default_rng(12)
    out = np.zeros((size, size))
    span = np.arange(-24, 25)
    dy, dx = np.meshgrid(span, span, indexing="ij")
    for i in range(420):
        cx, cy = rng.random(2) * size
        bright = 0.16 + 0.84 * rng.random() ** 5
        wide = 0.55 + 1.1 * bright ** 3
        fx, fy = dx - cx % 1, dy - cy % 1
        spot = bright * np.exp(-(fx ** 2 + fy ** 2) / (2 * wide ** 2))
        if bright > 0.72:
            far = np.hypot(fx, fy)
            spot += bright * 0.55 * (np.exp(-np.abs(fx) * 1.7) + np.exp(-np.abs(fy) * 1.7)) * np.clip(1 - far / 20, 0, 1) ** 2 + 0.10 * np.exp(-far / 5)
        rows, cols = (int(cy) + span) % size, (int(cx) + span) % size
        out[np.ix_(rows, cols)] = np.maximum(out[np.ix_(rows, cols)], spot)
    return np.clip(out, 0, 1)


def plate_mark():
    """Bulwark: a ring of eight plates, each riveted, inside a plain ring."""
    im, d = canvas(256)
    for i in range(8):
        a, half = 2 * math.pi * i / 8, math.pi / 8 * 0.86
        outer = [at(256, a - half + 2 * half * k / 12, 0.97) for k in range(13)]
        inner = [at(256, a + half * 0.88 - 2 * half * 0.88 * k / 12, 0.80) for k in range(13)]
        d.polygon(outer + inner, outline=255, width=5 * SS // 2)
        shape = Image.new("L", im.size, 0)
        ImageDraw.Draw(shape).polygon(outer + inner, fill=58)
        im.paste(Image.fromarray(np.maximum(np.asarray(im), np.asarray(shape))))
        d = ImageDraw.Draw(im)
        for s in (-0.62, 0.62):
            x, y = at(256, a + half * s, 0.885)
            d.ellipse([x - 2 * SS, y - 2 * SS, x + 2 * SS, y + 2 * SS], fill=255)
    ring(d, 256, 0.74, 0.010, 200)
    return glow(im, 256)


def shield_drawing(back):
    """How high the steel of one side of a great shield stands, 0 to 1, and its grooves alone. Twice as tall as wide."""
    w, h = 256, 512
    im = Image.new("L", (w * SS, h * SS), 118)
    d = ImageDraw.Draw(im)
    lines = Image.new("L", im.size, 0)
    g = ImageDraw.Draw(lines)

    def p(x, y):
        return x * w * SS, y * h * SS

    def poly(points, fill):
        d.polygon([p(x, y) for x, y in points], fill=fill)

    def groove(points, wide=5):
        for draw, fill, more in ((d, 40, 0), (g, 255, 0)):
            draw.line([p(x, y) for x, y in points], fill=fill, width=round((wide + more) * SS), joint="curve")
    rivets = [(x, y) for y in (0.10, 0.26, 0.42, 0.58, 0.74, 0.90) for x in (0.052, 0.948)]
    d.rectangle([p(0, 0), p(1, 1)], outline=205, width=26 * SS)            # the band round it
    if back:
        for x in (0.33, 0.67):                                             # two uprights and three bars across them, as it is held together
            d.rectangle([p(x - 0.045, 0.03), p(x + 0.045, 0.97)], fill=165)
        for y in (0.20, 0.50, 0.80):
            d.rectangle([p(0.09, y - 0.022), p(0.91, y + 0.022)], fill=215)
            rivets += [(0.33, y), (0.67, y), (0.14, y), (0.86, y)]
        groove([(0.5, 0.075), (0.90, 0.125), (0.90, 0.935), (0.10, 0.935), (0.10, 0.125), (0.5, 0.075)], 4)
    else:
        poly([(0.5, 0.05), (0.60, 0.16), (0.60, 0.93), (0.5, 0.97), (0.40, 0.93), (0.40, 0.16)], 165)      # the ridge down its middle
        poly([(0.5, 0.05), (0.535, 0.13), (0.535, 0.94), (0.5, 0.97), (0.465, 0.94), (0.465, 0.13)], 235)
        for y in (0.30, 0.37, 0.44):                                       # three folds that hang from the ridge: the same three on the sign by the hotbar
            groove([(0.13, y - 0.085), (0.385, y + 0.02)])
            groove([(0.87, y - 0.085), (0.615, y + 0.02)])
        for x in (0.25, 0.75):                                             # and a closed gate under them
            groove([(x - 0.105, 0.86), (x - 0.105, 0.62), (x, 0.555), (x + 0.105, 0.62), (x + 0.105, 0.86), (x - 0.105, 0.86)])
            groove([(x, 0.60), (x, 0.82)], 3)
        poly([(0.5, 0.40), (0.63, 0.50), (0.5, 0.60), (0.37, 0.50)], 250)  # the boss
        groove([(0.5, 0.425), (0.602, 0.50), (0.5, 0.575), (0.398, 0.50), (0.5, 0.425)], 4)
    for x, y in rivets:
        r = 0.020
        d.ellipse([x * w * SS - r * w * SS, y * h * SS - r * w * SS, x * w * SS + r * w * SS, y * h * SS + r * w * SS], fill=255)
    def small(image, soft):
        return np.asarray(image.filter(ImageFilter.GaussianBlur(soft * SS)).resize((w, h), Image.LANCZOS), float) / 255
    return small(im, 1.2), small(lines, 0.7), small(lines, 3.5)


def shield():
    """A great shield of dark blue steel: its front on the left half, its back on the right. Hammered, scratched, bright where it is worn, dark in its grooves."""
    sides, grooves = [], []
    for back in (False, True):
        high, groove, soft = shield_drawing(back)
        h, w = high.shape
        seed = 60 + 7 * back
        hammered = np.asarray(Image.fromarray((smoke(seed, 512, 24, 3) * 255).astype("uint8")).resize((w, h)), float) / 255
        grain = np.asarray(Image.fromarray((smoke(seed + 1, 512, 8, 6) * 255).astype("uint8")).resize((w, h)), float) / 255
        rng = np.random.default_rng(seed)
        marks = Image.new("L", (w * 2, h * 2), 0)
        d = ImageDraw.Draw(marks)
        for _ in range(70 if not back else 26):                            # what other weapons left on it
            x, y, turn, far = rng.random() * w * 2, rng.random() * h * 2, rng.normal(0.9, 0.7), rng.uniform(8, 70)
            d.line([(x, y), (x + math.cos(turn) * far, y + math.sin(turn) * far)], fill=int(rng.uniform(60, 230)), width=1)
        marks = np.asarray(marks.resize((w, h), Image.LANCZOS), float) / 255
        relief = high * 5.0 + hammered * 0.9 - marks * 0.7
        dy, dx = np.gradient(relief)
        light = np.clip(0.62 - 1.35 * dy - 0.85 * dx, 0.12, 1.5)           # light from over its left shoulder
        worn = np.clip((high - 0.72) * 2.2, 0, 1) * np.clip((grain - 0.35) * 2.4, 0, 1)
        tone = light * (0.62 + 0.42 * grain) * (1 - 0.62 * groove) + 0.34 * worn + 0.30 * marks * light
        v = np.linspace(0, 1, h)[:, None]
        tone = tone * (1.08 - 0.34 * v ** 2) * (0.74 if back else 1.0)     # earth and shadow towards its foot
        steel = np.array([96, 112, 138]) * (1 - worn[..., None] * 0.6) + np.array([176, 186, 200]) * worn[..., None] * 0.6
        rust = np.clip((v - 0.80) * 4, 0, 1) * np.clip((grain - 0.45) * 4, 0, 1)
        colour = steel * (1 - 0.45 * rust[..., None]) + np.array([92, 74, 58]) * 0.45 * rust[..., None]
        sides.append(np.clip(tone[..., None] * colour * 1.38, 0, 255))
        grooves.append(np.clip(groove + 0.55 * soft, 0, 1))
    solid = np.concatenate(sides, axis=1)
    return np.dstack([solid, np.full(solid.shape[:2], 255.0)]).astype("uint8"), np.concatenate(grooves, axis=1)


def curtain():
    """Goes round four times: bright at the ground, gone at the top, in upright strips like the staves of a shield."""
    v, u = np.mgrid[0:1:64j, 0:1:128j]
    strips = 0.72 + 0.28 * np.cos(u * 2 * np.pi * 2)
    seam = np.exp(-(np.minimum((u * 2) % 1, 1 - (u * 2) % 1) / 0.02) ** 2) * 0.55
    return np.clip((strips + seam) * v ** 2.1 + np.exp(-((1 - v) / 0.03)) * 0.6, 0, 1)


def star_stone():
    rng = np.random.default_rng(5)
    grain = np.asarray(Image.fromarray((rng.random((8, 8)) * 255).astype("uint8")).resize((32, 32), Image.BILINEAR), float) / 255 + rng.random((32, 32)) * 0.25
    return np.dstack([24 + 30 * grain, 20 + 24 * grain, 34 + 42 * grain, np.full((32, 32), 255)]).clip(0, 255).astype("uint8")


def shade(light, thick=1.0):
    """The dark that lies under a light: white, and as solid as the light is bright, a little wider than it."""
    im = Image.fromarray((np.clip(light, 0, 1) * 255).astype("uint8"))
    wide = np.asarray(im.filter(ImageFilter.GaussianBlur(3)), float) / 255
    a = np.clip(np.maximum(light, wide * 1.6) * thick, 0, 1)
    return np.dstack([np.full_like(a, 255)] * 3 + [a * 255]).astype("uint8")


def rift():
    """One thin crack of light, standing upright, wide in its middle and jagged."""
    im, d = canvas(128)
    s = SS
    ys = np.linspace(8, 120, 12)
    xs = 64 + np.array([0, 6.56, -9.19, 8.75, -6.75, 10.62, -8.56, 6.5, -10.38, 5.31, -3.94, 0])
    left, right = [], []
    for i, (x, y) in enumerate(zip(xs, ys)):
        w = 0.29 + 7.62 * math.sin(math.pi * i / 11) ** 1.4
        left.append(((x - w) * s, y * s))
        right.append(((x + w) * s, y * s))
    d.polygon(left + right[::-1], fill=255)
    for i, way in ((3, 1), (6, -1)):
        x, y = xs[i], ys[i]
        d.polygon([(x * s, (y - 3) * s), ((x + way * 17) * s, (y - 12) * s), ((x + way * 2) * s, (y + 2) * s)], fill=235)
    return glow(im, 128, 2.0, 0.8)


def gash(light):
    """A long cut torn open, lying from left to right: its lips broken into hard steps, burning where they broke and dark between them.

    light: the burning lips, or else what lies between them, solid."""
    wide, high, s = 512, 128, SS
    rng = np.random.default_rng(31)
    xs = np.concatenate([[6], np.sort(rng.uniform(14, wide - 14, 46)), [wide - 6]])
    share = (xs - 6) / (wide - 12)
    open_ = 26 * np.sin(np.pi * share) ** 0.75
    bow = 64 - 9 * np.sin(np.pi * share)
    lips = []
    for way in (-1, 1):
        lip = []
        for x, o, b in zip(xs, open_, bow):
            y = b + way * o * rng.uniform(0.62, 1.12)
            lip += [(x * s, y * s)] if not lip or rng.random() < 0.45 else [(x * s, lip[-1][1]), (x * s, y * s)]
        lips.append(lip)
    im = Image.new("L", (wide * s, high * s), 0)
    d = ImageDraw.Draw(im)
    d.polygon(lips[0] + lips[1][::-1], fill=255)
    for i in rng.choice(np.arange(8, 38), 9, replace=False):  # splinters that stand off from it
        way = rng.choice([-1, 1])
        x, y = xs[i] * s, (bow[i] + way * open_[i]) * s
        d.polygon([(x - 5 * s, y), (x + rng.uniform(6, 16) * s * rng.choice([-1, 1]), y + way * rng.uniform(5, 14) * s), (x + 5 * s, y)], fill=255)
    solid = np.asarray(im.resize((wide, high), Image.LANCZOS), float) / 255
    if not light:
        return np.dstack([np.full_like(solid, 255)] * 3 + [solid * 255]).astype("uint8")
    deep = np.asarray(im.filter(ImageFilter.GaussianBlur(3.2 * s)).resize((wide, high), Image.LANCZOS), float) / 255
    inside = solid * np.clip(1.95 - 1.9 * deep, 0, 1) ** 1.5
    return np.clip(inside + (1 - solid) * deep ** 1.5 * 0.55, 0, 1)


def night():
    """A piece of night sky, torn at its edges, with a few stars too faint to be part of any figure."""
    rng = np.random.default_rng(12)
    y, x = np.mgrid[-1:1:128j, -1:1:256j]
    a = np.arctan2(y, x)
    torn = 0.06 * np.sin(a * 3 + 1) + 0.05 * np.sin(a * 7 + 2) + 0.03 * np.sin(a * 13 + 5)
    solid = np.clip((0.92 + torn - np.hypot(x, y)) / 0.55, 0, 1) ** 1.3
    cloud = np.asarray(Image.fromarray((rng.random((5, 9)) * 255).astype("uint8")).resize((256, 128), Image.BICUBIC), float) / 255
    colour = np.dstack([13 + 26 * cloud, 8 + 12 * cloud, 30 + 46 * cloud])
    for _ in range(90):
        sx, sy = rng.integers(8, 248), rng.integers(6, 122)
        colour[sy, sx] += rng.uniform(40, 150)
    return np.dstack([colour.clip(0, 255), solid * 255]).astype("uint8")


def smoke(seed, size, first=4, octaves=5):
    """Soft cloud, 0 to 1: noise laid over finer noise. Goes round at its edges."""
    rng, out, all_ = np.random.default_rng(seed), np.zeros((size, size)), 0.0
    for o in range(octaves):
        n = first * 2 ** o
        grid = rng.random((n, n))
        grid = np.pad(grid, 2, mode="wrap")
        big = Image.fromarray((grid * 255).astype("uint8")).resize((size * (n + 4) // n,) * 2, Image.BICUBIC)
        cut = size * 2 // n
        out += np.asarray(big, float)[cut:cut + size, cut:cut + size] / 255 * 0.55 ** o
        all_ += 0.55 ** o
    return out / all_


def round_and_out(seed, size, wind, turns, reach):
    """Cloud drawn out into arms round a middle: noise read by its angle and distance, wound up more the nearer it is."""
    y, x = np.mgrid[-1:1:size * 1j, -1:1:size * 1j]
    r, a = np.hypot(x, y), np.arctan2(y, x)
    field = smoke(seed, 512)
    u = ((a / (2 * np.pi) * turns + wind * np.log(r + 0.12)) % 1 * 511).astype(int)
    v = ((r * reach) % 1 * 511).astype(int)
    # Read a little way in both directions and blended, so that where the angle comes round there is no seam.
    return r, a, field[v, u]


def cloud():
    """The sky turned aside: dark cloud in slow arms, thickest at the rim of a clear middle, thin and torn outside. White, for its colour; the shape is how solid it is."""
    size = 256
    r, a, wisps = round_and_out(8, size, 0.55, 3, 0.9)
    fine = round_and_out(19, size, 0.8, 5, 1.7)[2]
    ragged = 0.30 + 0.07 * np.sin(a * 3 + 1) + 0.04 * np.sin(a * 7)
    inner = np.clip((r - ragged) / 0.13, 0, 1)
    outer = np.clip((1.0 - r) / 0.62, 0, 1) ** 1.15
    body = np.clip((wisps * 0.75 + fine * 0.45 - 0.33) * 2.3, 0, 1)
    solid = inner * outer * np.clip(0.30 * np.exp(-((r - 0.40) / 0.16) ** 2) + body, 0, 1)
    tone = 150 + 105 * np.clip(fine * 1.2 - 0.1, 0, 1)
    return np.dstack([tone] * 3 + [np.clip(solid, 0, 1) * 255]).astype("uint8")


def hole():
    """The hole in it, full of light: burning at the torn rim, softer inside, with rays that lean out over the cloud."""
    size = 256
    y, x = np.mgrid[-1:1:size * 1j, -1:1:size * 1j]
    r, a = np.hypot(x, y), np.arctan2(y, x)
    rim = 0.50 + 0.035 * np.sin(a * 3 + 1) + 0.025 * np.sin(a * 7) + 0.015 * np.sin(a * 17 + 2)
    inside = np.clip((rim - r) / 0.05, 0, 1) * (0.42 + 0.35 * (r / rim) ** 3)
    edge = np.exp(-((r - rim) / 0.030) ** 2) * 0.9
    rays = np.clip(0.5 + 0.5 * np.sin(a * 11 + 3 * np.sin(a * 2)), 0, 1) ** 3 * 0.45 + 0.25
    out = np.where(r > rim, np.exp(-(r - rim) / 0.13) * rays, 0) * np.clip((1 - r) / 0.15, 0, 1)
    return np.clip(inside + edge + out, 0, 1)


def shaft():
    """Light falling through a hole: u runs from the ground to the sky; soft at its sides, in a few strands."""
    v, u = np.mgrid[-1:1:64j, 0:1:128j]
    strands = 0.72 + 0.16 * np.cos(v * 9 + 0.6) + 0.12 * np.cos(v * 21 + u * 1.5)
    return np.clip(np.exp(-(v / 0.42) ** 2) * strands * (0.45 + 0.55 * u) * np.clip(u / 0.05, 0, 1) * np.clip((1 - u) / 0.14, 0, 1) * np.clip((1 - np.abs(v)) / 0.2, 0, 1), 0, 1)


def mark():
    """What lies dark under a mark on the ground, so that it is seen on bright grass: darkest at its edge."""
    y, x = np.mgrid[-1:1:128j, -1:1:128j]
    r = np.hypot(x, y)
    return np.clip((0.99 - r) / 0.05, 0, 1) * (0.45 + 0.55 * np.clip(r, 0, 1) ** 4)


def seam():
    """One piece of a crack that runs along the ground: its two ends meet the next piece's."""
    v, u = np.mgrid[-1:1:64j, 0:1:64j]
    mid = 0.10 * np.sin(u * 2 * np.pi) + 0.05 * np.sin(u * 6 * np.pi)
    wide = 0.10 + 0.04 * np.cos(u * 4 * np.pi) + 0.02 * np.cos(u * 10 * np.pi)
    d = np.abs(v - mid)
    return np.clip(np.clip((wide - d) / 0.05, 0, 1) + 0.55 * np.exp(-(d / 0.22) ** 2) * np.clip((1 - np.abs(v)) / 0.25, 0, 1), 0, 1)


def dust():
    """Four puffs of dust, lit from above: billows with a shaded underside."""
    out = np.zeros((128, 128, 4))
    for i in range(4):
        size = 64
        y, x = np.mgrid[-1:1:size * 1j, -1:1:size * 1j]
        rng = np.random.default_rng(60 + i)
        solid, light = np.zeros((size, size)), np.zeros((size, size))
        for _ in range(15):
            turn, far = rng.uniform(0, 2 * np.pi), rng.uniform(0, 0.50) ** 0.8
            cx, cy, big = math.cos(turn) * far, math.sin(turn) * far * 0.85, rng.uniform(0.24, 0.42)
            d = np.hypot(x - cx, y - cy) / big
            ball = np.clip(1 - d ** 2, 0, 1) ** 0.8
            lit = np.clip(0.62 - 0.45 * (y - cy) / big, 0.2, 1.1)
            light = np.where(ball > solid * 0.8, light * 0.4 + lit * 0.6, light)
            solid = 1 - (1 - solid) * (1 - ball * 0.62)
        grain = smoke(90 + i, size, 5, 4)
        solid = np.clip(solid * (0.65 + 0.7 * grain) - 0.08, 0, 1) * np.clip((1 - np.hypot(x, y)) / 0.22, 0, 1)
        tone = np.clip(150 + 105 * light * (0.75 + 0.5 * grain), 0, 255)
        tone, solid = (np.asarray(Image.fromarray(c.astype("uint8")).filter(ImageFilter.GaussianBlur(1.7)), float) for c in (tone, solid * 255))
        cell = np.dstack([tone] * 3 + [solid])
        out[(i // 2) * 64:(i // 2 + 1) * 64, (i % 2) * 64:(i % 2 + 1) * 64] = cell
    return out.astype("uint8")


def blood():
    """Three stains and, in the last corner, one drop. Paler where it is thin, so that the game's one dark red has some life in it."""
    out = Image.new("RGBA", (128, 128), (255, 255, 255, 0))
    for i in range(3):
        rng = np.random.default_rng(200 + i)
        im, d = canvas(64)
        n = 26
        pts = []
        for k in range(n):
            r = 0.40 + 0.10 * rng.standard_normal() * 0.6 + (0.28 if rng.random() < 0.16 else 0)
            pts.append(at(64, 2 * np.pi * k / n, min(0.9, max(0.22, r))))
        d.polygon(pts, fill=255)
        for _ in range(7):
            x, y = at(64, rng.uniform(0, 2 * np.pi), rng.uniform(0.55, 0.9))
            r = rng.uniform(0.7, 2.6) * SS
            d.ellipse([x - r, y - r, x + r, y + r], fill=255)
        im = im.filter(ImageFilter.GaussianBlur(1.6 * SS)).point(lambda v: max(0, min(255, (v - 105) * 5)))
        a = np.asarray(im.resize((64, 64), Image.LANCZOS), float)
        thick = np.asarray(im.filter(ImageFilter.GaussianBlur(5 * SS)).resize((64, 64), Image.LANCZOS), float) / 255
        tone = np.clip(255 - 95 * thick, 0, 255)
        out.paste(Image.fromarray(np.dstack([tone] * 3 + [a]).astype("uint8"), "RGBA"), (i % 2 * 64, i // 2 * 64))
    y, x = np.mgrid[-1:1:64j, -1:1:64j]
    drop = np.clip((1 - np.hypot(x / 0.8, y / 0.95)) * 4, 0, 1)
    tone = np.clip(190 + 110 * np.exp(-((x + 0.25) ** 2 + (y + 0.3) ** 2) / 0.08), 0, 255)
    out.paste(Image.fromarray(np.dstack([tone] * 3 + [drop * 255]).astype("uint8"), "RGBA"), (64, 64))
    return np.asarray(out)


# --- the four signs by the hotbar, in the order of the paths ---

def sign(name):
    im, d = canvas(64)
    s = SS

    def poly(points, fill=255):
        d.polygon([(x * s, y * s) for x, y in points], fill=fill)
    if name == "last_word":          # a blade standing in broken ground
        poly([(27, 14), (37, 14), (36, 46), (32, 54), (28, 46)])
        poly([(18, 10), (46, 10), (44, 15), (20, 15)])
        poly([(30, 1), (34, 1), (34, 10), (30, 10)])
        poly([(4, 60), (14, 47), (21, 60)])
        poly([(60, 60), (50, 47), (43, 60)])
        poly([(23, 60), (32, 56), (41, 60)])
    elif name == "nobody_saw":       # three cuts and nobody there
        for x, y, k in ((8, 40, 0.8), (14, 54, 1.0), (30, 58, 0.8)):
            poly([(x, y), (x + 34 * k, y - 38 * k), (x + 30 * k + 6, y - 30 * k)])
    elif name == "falling_sky":      # a star coming down, two behind it
        for x, y, r, tail in ((22, 44, 13, 34), (45, 27, 8, 18), (52, 51, 6, 14)):
            poly([(x, y - r), (x + r * .3, y - r * .3), (x + r, y), (x + r * .3, y + r * .3), (x, y + r), (x - r * .3, y + r * .3), (x - r, y), (x - r * .3, y - r * .3)])
            poly([(x + 2, y - r * .5), (x + r * .5, y - 2), (x + tail * .72, y - tail * .95)], 170)
    else:                            # a ring of plates and what it holds
        for i in range(6):
            a, half = math.pi / 3 * i - math.pi / 2, math.pi / 6 * 0.78
            outer = [(32 + 30 * math.cos(a - half + 2 * half * k / 6), 32 + 30 * math.sin(a - half + 2 * half * k / 6)) for k in range(7)]
            poly(outer + [(32 + 20 * math.cos(a + half * .8), 32 + 20 * math.sin(a + half * .8)), (32 + 20 * math.cos(a - half * .8), 32 + 20 * math.sin(a - half * .8))])
        poly([(32, 21), (41, 25), (40, 36), (32, 44), (24, 36), (23, 25)])
    mask = im.resize((64, 64), Image.LANCZOS)
    out = Image.new("RGBA", (64, 64), (255, 255, 255, 0))
    out.putalpha(mask)
    return out


SIGNS = ["last_word", "nobody_saw", "falling_sky", "hold_here"]
LIGHTS = dict(halo=halo, streak=streak, star=star, ring=thin_ring, shock=shock, cracks=cracks, slash=slash, forge_mark=forge_mark, chart_mark=chart_mark,
              plate_mark=plate_mark, curtain=curtain, rift=rift, hole=hole, shaft=shaft, seam=seam, galaxy=galaxy, stars=stars,
              gash=lambda: gash(True))


def save(im, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path)
    path.with_name(path.name + ".mcmeta").write_text(json.dumps({"texture": {"blur": True}}) + "\n", encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview", type=Path)
    args = parser.parse_args()
    made = {}
    for name, draw in LIGHTS.items():
        a = (np.clip(draw(), 0, 1) * 255).round().astype("uint8")
        # The game adds the colour and asks nothing of the alpha. A shader pack may lay haze upon it first, the black round a light too: it has to be nothing there.
        made[name] = Image.fromarray(np.dstack([a, a, a, np.clip(a.astype(int) * 8, 0, 255).astype("uint8")]), "RGBA")
        save(made[name], EFFECT / f"{name}.png")
    save(Image.new("RGBA", (8, 8), (255, 255, 255, 255)), EFFECT / "white.png")
    save(Image.fromarray(star_stone(), "RGBA"), EFFECT / "star_stone.png")
    save(Image.fromarray(shade(streak()), "RGBA"), EFFECT / "streak_shade.png")
    save(Image.fromarray(shade(slash(), 1.3), "RGBA"), EFFECT / "slash_shade.png")
    save(Image.fromarray(night(), "RGBA"), EFFECT / "night.png")
    save(Image.fromarray(shade(rift(), 1.4), "RGBA"), EFFECT / "rift_shade.png")
    save(Image.fromarray(shade(mark()), "RGBA"), EFFECT / "mark_shade.png")
    save(Image.fromarray(gash(False), "RGBA"), EFFECT / "gash_shade.png")
    steel, burning = shield()
    save(Image.fromarray(steel, "RGBA"), EFFECT / "shield.png")
    burning = (burning * 255).round().astype("uint8")
    save(Image.fromarray(np.dstack([burning] * 3 + [np.clip(burning.astype(int) * 8, 0, 255).astype("uint8")]), "RGBA"), EFFECT / "shield_grooves.png")
    for name, solid in dict(cloud=cloud, dust=dust, blood=blood).items():
        save(Image.fromarray(solid(), "RGBA"), EFFECT / f"{name}.png")
    sheet = Image.new("RGBA", (256, 64), (255, 255, 255, 0))
    for i, name in enumerate(SIGNS):
        sheet.paste(sign(name), (64 * i, 0))
    save(sheet, HUD / "ultimate_signs.png")
    print(f"{len(LIGHTS) + 14} pictures")
    if args.preview:
        out = Image.new("RGB", (6 * 262, 4 * 262), (20, 22, 28))
        tints = dict(forge_mark=(255, 138, 42), cracks=(255, 138, 42), shock=(255, 217, 160), slash=(255, 58, 72), chart_mark=(168, 124, 240), star=(234, 216, 255), plate_mark=(110, 160, 220), curtain=(110, 160, 220))
        for i, (name, im) in enumerate(made.items()):
            t = Image.new("RGB", im.size, tints.get(name, (235, 184, 72)))
            out.paste(Image.composite(t, Image.new("RGB", im.size), im.convert("L")).resize((256, 256)), (i % 6 * 262, i // 6 * 262))
        big = sheet.resize((1024, 256), Image.LANCZOS)
        out.paste(big, (0, 786), big)
        small = sheet.resize((128, 32), Image.LANCZOS)
        out.paste(small, (1060, 860), small)
        out.save(args.preview)


if __name__ == "__main__":
    main()
