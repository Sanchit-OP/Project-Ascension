"""The Chart: a fine engraved instrument. It draws itself while the game loads, and the menu is written on it."""
import importlib.util
import math
import os

import numpy as np
from PIL import Image

import kit as k

GOLD = (212, 174, 98)
BRIGHT = (255, 226, 158)
IVORY = (240, 234, 218)
DIM = (150, 146, 136)
INK = (9, 13, 22)


def glyphs():
    """The seven gate letters, from the script's own sheet (tools/generate-lore-art.py)."""
    spec = importlib.util.spec_from_file_location('lore', os.path.join(k.ROOT, 'tools', 'generate-lore-art.py'))
    lore = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(lore)
    return lore.GLYPHS


def paper():
    img = k.canvas(INK)
    k.glow(img, 1240, 520, 1000, (36, 52, 84), 0.5, 1.2, 0.9)
    ys, xs = np.mgrid[0:k.H, 0:k.W].astype(np.float32)
    grain = k.fbm(np.stack([xs / 5, ys / 90, xs * 0], -1), 2, 61)
    img *= (0.90 + 0.2 * grain)[..., None]
    pic = k.develop(img)
    ui = k.Ui()
    for i in range(1, 16):                                # a very faint grid, like survey paper
        ui.line([(i * 120, 0), (i * 120, k.H)], (120, 140, 180), 1, 15)
    for i in range(1, 9):
        ui.line([(0, i * 120), (k.W, i * 120)], (120, 140, 180), 1, 15)
    return pic, ui


def engraved(ui, kind, cx, cy, r, sun=(-0.6, 0.45, 0.66), pitch=6.0, colour=GOLD, gain=1.0, ring=True, turn_=(20, -14)):
    """A world as an engraver would cut it: curved lines that swell where the light falls."""
    keep = k.W, k.H
    k.W = k.H = int(r * 2 + 12)
    try:
        img = np.zeros((k.H, k.W, 3), np.float32)
        c = k.W / 2
        k.planet(img, kind, c, c, r, sun, n=30, yaw=turn_[0], pitch=turn_[1], ambient=0.02, gain=1.25, haze=0.2, lights=1.0)
        lum = (np.clip(img, 0, 1) ** (1 / 2.2)).max(-1)
    finally:
        k.W, k.H = keep
    if kind == 'moon':                                       # pale ground: keep the seas and craters apart from it
        lum = np.clip((lum - 0.34) * 1.42, 0, 1) ** 1.5
    s = k.SS
    ui.disc(cx, cy, r, INK, 255)
    n = int(2 * r / pitch)
    for i in range(1, n):
        lat = -1 + 2 * i / n
        half = r * math.sqrt(max(0, 1 - lat * lat))
        xs = np.arange(-half, half + 1, 1.5)
        bow = lat * r + 0.16 * r * np.sqrt(np.clip(1 - (xs / max(half, 1)) ** 2, 0, 1)) * (1 - abs(lat)) - 0.08 * r * (1 - abs(lat))
        yy, xx = np.clip((c + bow).astype(int), 0, lum.shape[0] - 1), np.clip((c + xs).astype(int), 0, lum.shape[1] - 1)
        w = np.clip((lum[yy, xx] - 0.10) * 1.18 * gain, 0, 0.92) * pitch / 2
        w = np.convolve(np.pad(w, 1, mode='edge'), [0.25, 0.5, 0.25], 'valid')
        for run in np.split(np.arange(len(xs)), np.where(np.diff((w > 0.22).astype(int)))[0] + 1):
            if len(run) > 1 and w[run[0]] > 0.22:
                top = [((cx + xs[j]) * s, (cy + bow[j] - w[j]) * s) for j in run]
                low = [((cx + xs[j]) * s, (cy + bow[j] + w[j]) * s) for j in run[::-1]]
                ui.d.polygon(top + low, fill=tuple(colour) + (255,))
    if ring:
        ui.arc(cx, cy, r, 0, 360, colour, 1.8, 230)


def engraved_belt(ui, cx, cy, r, colour=GOLD, seed=5, count=260, tilt=0.34):
    rng = np.random.default_rng(seed)
    for a, q, t in rng.random((count, 3)):
        rr = r * (0.52 + 0.48 * q)
        x, y = cx + math.cos(a * 2 * math.pi) * rr, cy + math.sin(a * 2 * math.pi) * rr * tilt
        z = 1.1 + 5.2 * t ** 5 * r / 110
        ui.poly([(x - z, y), (x - z * 0.2, y - z * 0.9), (x + z, y - z * 0.2), (x + z * 0.3, y + z * 0.8)], colour, 235 if t > 0.4 else 150)
    ui.disc(cx, cy, r * 0.085, BRIGHT)
    for j in (0.16, 0.25):
        ui.d.ellipse([(cx - r * j) * k.SS, (cy - r * j * 0.6) * k.SS, (cx + r * j) * k.SS, (cy + r * j * 0.6) * k.SS], outline=tuple(colour) + (170,), width=3)


def polar(cx, cy, r, deg):
    a = math.radians(deg - 90)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def bezel(ui, cx, cy, r, share=1.0, letters=True, dim=70):
    """The instrument's rim: two rings, a tick every 2 degrees, the seven letters. `share` of it is lit."""
    ui.arc(cx, cy, r, 0, 360, GOLD, 1.6, dim)
    ui.arc(cx, cy, r + 34, 0, 360, GOLD, 1.6, dim)
    if share > 0:
        ui.arc(cx, cy, r, -90, -90 + 360 * share, GOLD, 3.0)
        ui.arc(cx, cy, r + 34, -90, -90 + 360 * share, GOLD, 2.0, 220)
    for i in range(180):
        lit = i / 180 < share
        long_ = i % 15 == 0
        a, b = polar(cx, cy, r + (4 if long_ else 20), i * 2), polar(cx, cy, r + 30, i * 2)
        ui.d.line([(a[0] * 2, a[1] * 2), (b[0] * 2, b[1] * 2)], fill=(BRIGHT if long_ and lit else GOLD) + (255 if lit else dim,), width=4 if long_ else 2)
    if letters:
        for i, rows in enumerate(glyphs()):
            x, y = polar(cx, cy, r + 72, 360 / 7 * i)
            lit = i / 7 < share
            q = 6
            for j, row in enumerate(rows):
                for m, ch in enumerate(row):
                    if ch not in ' .':
                        ui.rect(x + (m - 2.5) * q, y + (j - 2.5) * q, x + (m - 1.5) * q, y + (j - 1.5) * q, BRIGHT if lit else GOLD, 255 if lit else 80)


def centre(ui, cx, cy, r):
    ui.disc(cx, cy, r, BRIGHT)
    for i in range(24):
        a, b = polar(cx, cy, r * 1.45, i * 15), polar(cx, cy, r * (2.3 if i % 2 else 1.9), i * 15)
        ui.line([a, b], GOLD, 1.6, 230)


ORBITS = (('earth', 0.34, 0.155), ('moon', 0.56, 0.105), ('burning', 0.77, 0.125))


def orrery(ui, cx, cy, r, share, spots, end=300):
    """The worlds on their orbits. Orbits are drawn as far as `share`; a world appears once the pen has passed it."""
    centre(ui, cx, cy, r * 0.055)
    for (kind, at, size), deg in zip(ORBITS, spots):
        ui.arc(cx, cy, r * at, 0, 360, GOLD, 1.2, 46)
        ui.arc(cx, cy, r * at, -90, -90 + 360 * share, GOLD, 2.2, 255)
        if deg / 360 <= share:
            engraved(ui, kind, *polar(cx, cy, r * at, deg), r * size, pitch=max(4.2, r * size / 11), colour=BRIGHT)
        if share < 1:
            x, y = polar(cx, cy, r * at, 360 * share)
            ui.disc(x, y, 5, BRIGHT)
    if share >= 1:
        engraved_belt(ui, *polar(cx, cy, r * 0.93, end), r * 0.15, count=170)


def loading():
    pic, ui = paper()
    cx, cy, r = 960, 432, 300
    bezel(ui, cx, cy, r, 0.5)
    orrery(ui, cx, cy, r, 0.5, (52, 128, 96))
    x, y = polar(cx, cy, r + 17, 180)
    ui.disc(x, y, 9, (255, 246, 222))
    ui.bloom(9, 0.55)
    k.name(ui, 960, 932, 74, IVORY, GOLD, 'orbit', anchor='m', weight=7.5)
    return ui.over(pic)


def title():
    pic, ui = paper()
    cx, cy, r = 1370, 530, 400
    bezel(ui, cx, cy, r, 1.0)
    orrery(ui, cx, cy, r, 1.0, (238, 62, 152), end=330)
    ui.bloom(8, 0.40)
    k.name(ui, 120, 170, 96, IVORY, GOLD, 'orbit', weight=7.5, track=30)
    y = 402
    for i, m in enumerate(k.MENU):
        on = i == 0
        end = ui.text(120, y, m, 46 if on else 38, (255, 250, 236) if on else (214, 208, 194), bold=on)
        if on:                                            # the chosen line points at the world it means
            tx, ty = polar(cx, cy, r * 0.34, 238)
            ui.line([(end + 26, y), (850, y), (tx - 76, ty - 20)], BRIGHT, 2.2)
            ui.disc(end + 26, y, 5, BRIGHT)
        else:
            ui.line([(120, y + 38), (560, y + 38)], GOLD, 1.2, 70)
        if on:
            ui.line([(120, y + 44), (560, y + 44)], GOLD, 1.6, 200)
        y += 86 if on else 78
    ui.text(120, 838, 'From other mods', 19, DIM)
    for i in range(3):
        ui.arc(320 + i * 58, 838, 22, 0, 360, GOLD, 1.6, 170)
        ui.disc(320 + i * 58, 838, 7, GOLD, 170)
    k.small_print(ui, DIM, 220)
    return ui.over(k.foot_shade(pic, INK, strength=0.4))


def worlds():
    """Your worlds are pinned on the route, each under the place where you left it."""
    pic, ui = paper()
    y = 400
    ui.line([(0, y), (k.W, y)], GOLD, 1.6, 110)
    for i in range(0, 97):
        ui.line([(i * 20, y - (12 if i % 5 == 0 else 6)), (i * 20, y)], GOLD, 1.2, 80)
    stops = [('earth', 330, 150, 'Earth'), ('moon', 780, 122, 'The Moon'), ('burning', 1220, 134, 'The Nether'), (None, 1630, 165, 'The End')]
    for kind, x, r, label in stops:
        if kind:
            engraved(ui, kind, x, y, r, pitch=6.4, colour=BRIGHT)
        else:
            engraved_belt(ui, x, y, r, count=420)
    ui.arc(780, y, 146, 0, 360, BRIGHT, 3)
    ui.bloom(8, 0.38)
    ui.text(120, 104, 'Your worlds', 62, IVORY, bold=True)
    for kind, x, r, label in stops:
        ui.text(x, 612, label, 32, GOLD, anchor='m', bold=True)

    def pin(x, top, name_, line, on=False):
        w = 372
        if on:
            ui.rect(x - w / 2, top, x + w / 2, top + 112, (40, 36, 26), 235, r=6, edge=BRIGHT, width=2.4)
        else:
            ui.rect(x - w / 2, top, x + w / 2, top + 112, (18, 23, 34), 215, r=6, edge=GOLD, edge_alpha=90, width=1.4)
        ui.text(x, top + 40, name_, 31, (255, 250, 236) if on else (220, 214, 200), bold=True, anchor='m')
        ui.text(x, top + 79, line, 24, BRIGHT if on else DIM, anchor='m')
    pin(330, 656, 'Riverside', 'Survival  ·  yesterday')
    pin(330, 780, 'Hardcore, Try Six', 'Hardcore  ·  2 weeks ago')
    pin(780, 656, 'The Long Way Up', 'Survival  ·  today', True)
    pin(1220, 656, 'Two Friends, One Ship', 'Survival  ·  4 days ago')
    ui.text(1630, 712, 'nobody here yet', 25, DIM, anchor='m')
    ui.rect(120, 942, 440, 1018, GOLD, 255, r=6)
    ui.text(280, 980, 'Play', 38, (28, 20, 8), bold=True, anchor='m')
    for x, s in ((486, 'New World'), (712, 'Edit'), (824, 'Delete')):
        ui.text(x, 980, s, 32, (226, 220, 206))
    ui.text(1800, 980, 'Back', 32, (226, 220, 206), anchor='r')
    return ui.over(pic)


def pause():
    """The pause menu is a dial: the lines sit round its rim."""
    a = np.asarray(Image.open(os.path.join(k.FRAMES, 'nether.jpg')).convert('RGB'), np.float32)
    pic = Image.fromarray(np.clip(a * 1.45, 0, 255).astype(np.uint8))
    pic = k.side_shade(pic, INK, 0.70, 0.95, floor=0.12)
    ui = k.Ui()
    cx, cy, r = -330, 540, 760
    ui.disc(cx, cy, r, INK, 235)
    bezel(ui, cx, cy, r, 1.0, letters=False)
    engraved(ui, 'burning', 176, 540, 132, pitch=6.2, colour=BRIGHT)
    ui.bloom(7, 0.35)
    ui.text(64, 118, 'Paused', 66, IVORY, bold=True)
    ui.text(66, 178, 'The Nether', 28, GOLD)
    for i, m in enumerate(k.PAUSE):
        deg = 90 + (i - 2.5) * 11.4
        on = i == 0
        x, y = polar(cx, cy, r + 34, deg)
        x2, y2 = polar(cx, cy, r + 78, deg)
        ui.line([(x, y), (x2, y2)], BRIGHT if on else GOLD, 3 if on else 1.8, 255 if on else 190)
        ui.disc(x, y, 9 if on else 6, BRIGHT if on else GOLD)
        ui.text(x2 + 20, y2, m, 48 if on else 39, (255, 250, 236) if on else (224, 218, 204), bold=on, shadow=170)
    return ui.over(pic)


SCREENS = {'loading': loading, 'title': title, 'worlds': worlds, 'pause': pause}
