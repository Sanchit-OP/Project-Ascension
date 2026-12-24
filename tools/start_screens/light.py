"""First Light: dawn from orbit. The light running along Earth's edge is the progress bar."""
import math

import numpy as np
from PIL import Image

import kit as k

GOLD = (255, 190, 112)
PALE = (246, 244, 238)
DIM = (170, 180, 198)
CX, CY, R = 1190, 2150, 1500


def horizon(progress, seed=4):
    """Earth's edge with the sun `progress` of the way round to rising (0 dark, 1 risen)."""
    img = k.stars(k.canvas((2, 3, 7)), seed)
    k.glow(img, 1500, 420, 900, (30, 44, 86), 0.20, 1.3, 0.8)
    a = math.radians(21)
    up = 0.10 + 0.50 * progress
    sun = (math.sin(a) * up, math.cos(a) * up, -math.sqrt(1 - up * up))
    k.planet(img, 'earth', CX, CY, R, sun, n=170, yaw=216, pitch=60, ambient=0.006, gain=1.7, haze=0.18, relief=0.55)
    return img, (CX + R * math.sin(a), CY - R * math.cos(a))


def flare(img, x, y, size):
    k.glow(img, x, y, 30 * size, (255, 250, 236), 2.6)
    k.glow(img, x, y, 120 * size, (255, 196, 120), 0.9)
    k.glow(img, x, y, 420 * size, (255, 132, 66), 0.17, 1.5, 0.75)
    k.glow(img, x, y, 900 * size, (120, 150, 255), 0.10, 1.8, 0.35)


def sweep(img, share):
    """The lit part of the edge: a thread of light from the left, ending in a bright head."""
    a0, a1 = -52.0, 29.0
    end = a0 + (a1 - a0) * share
    ys, xs = np.mgrid[0:k.H, 0:k.W].astype(np.float32)
    rad = np.hypot(xs - CX, ys - CY) - R
    ang = np.degrees(np.arctan2(xs - CX, CY - ys))
    start = k.step(a0 - 4, a0 + 16, ang)
    on, soft = start * (1 - k.step(end - 0.25, end + 0.05, ang)), start * (1 - k.step(end - 9, end + 1.5, ang))
    warm = k.step(end - 34, end, ang)[..., None]
    col = k.lin((104, 168, 255)) * (1 - warm) + k.lin((255, 206, 146)) * warm
    img += col * (on * np.exp(-(rad / 2.2) ** 2) * 1.5 + soft * (np.exp(-np.abs(rad) / 13) * 0.42 + np.exp(-np.abs(rad) / 60) * 0.10))[..., None]
    hx, hy = CX + R * math.sin(math.radians(end)), CY - R * math.cos(math.radians(end))
    flare(img, hx, hy, 0.52)
    return hx, hy


def road(img):
    """The other worlds, going up and away: the road the game is about."""
    sun = (0.55, -0.62, 0.42)
    k.planet(img, 'moon', 1330, 372, 92, sun, n=26, yaw=30, pitch=10, ambient=0.02, gain=1.2)
    k.planet(img, 'burning', 1588, 214, 44, sun, n=22, yaw=-40, pitch=0, ambient=0.02, gain=1.3, lights=1.1)
    k.belt(img, 1782, 104, 62, k=1.0, count=420)


def loading():
    img, _ = horizon(0.0)
    sweep(img, 0.5)
    pic = k.develop(img)
    ui = k.Ui()
    k.name(ui, 960, 372, 92, PALE, GOLD, 'dawn', anchor='m')
    ui.text(960, 560, 'Waking the worlds', 27, DIM, anchor='m')
    return ui.over(pic)


def title():
    img, (sx, sy) = horizon(1.0)
    road(img)
    flare(img, sx, sy, 1.15)
    pic = k.foot_shade(k.side_shade(k.develop(img), (2, 4, 9), 0.52, 0.55))
    ui = k.Ui()
    k.name(ui, 120, 190, 104, PALE, GOLD, 'dawn')
    y = 432
    for i, m in enumerate(k.MENU):
        first = i == 0
        if first:
            ui.rect(120, y - 24, 124, y + 24, GOLD)
        ui.text(150 if first else 122, y, m, 46 if first else 38, (255, 255, 255) if first else (214, 220, 232), bold=first)
        y += 84 if first else 70
    mods_row(ui, 122, 838, DIM)
    k.small_print(ui, DIM, 170)
    return ui.over(pic)


def mods_row(ui, x, y, colour):
    """Where buttons from other mods are gathered; plain shapes stand in for their icons."""
    ui.text(x, y - 36, 'From other mods', 19, colour, alpha=190)
    for i in range(3):
        ui.rect(x + i * 58, y - 16, x + i * 58 + 44, y + 28, (20, 28, 44), 190, r=8, edge=colour, edge_alpha=90)
        ui.disc(x + i * 58 + 22, y + 6, 8, colour, 130)


def worlds():
    img = k.stars(k.canvas((2, 3, 7)), 9)
    k.glow(img, 1500, 500, 800, (34, 46, 84), 0.22)
    k.planet(img, 'moon', 1500, 560, 540, (-0.66, 0.42, 0.52), n=88, yaw=-20, pitch=12, ambient=0.012, gain=1.15)
    pic = k.side_shade(k.develop(img), (2, 4, 9), 0.6, 0.72)
    ui = k.Ui()
    ui.text(120, 116, 'Your worlds', 62, PALE, bold=True)
    y = 214
    for i, (title_, kind, place, mode, when) in enumerate(k.SAVES):
        on = i == 0
        if on:
            ui.rect(96, y, 900, y + 148, (30, 42, 66), 200, r=14, edge=GOLD, edge_alpha=210, width=2)
        ui.image(ball(kind, 52), 122, y + 22, 104, 104)
        ui.text(262, y + 54, title_, 41, (255, 255, 255) if on else (218, 224, 236), bold=True)
        ui.text(262, y + 101, '%s   ·   %s   ·   %s' % (place, mode, when), 26, GOLD if on else DIM)
        y += 164
    ui.rect(96, 908, 420, 984, GOLD, 255, r=12)
    ui.text(258, 946, 'Play', 38, (26, 18, 10), bold=True, anchor='m')
    for x, s in ((452, 'New World'), (676, 'Edit'), (782, 'Delete'), (1800, 'Back')):
        ui.text(x, 946, s, 32, (222, 228, 240), anchor='r' if x == 1800 else 'l')
    return ui.over(pic)


def ball(kind, r, sun=(-0.55, 0.55, 0.62)):
    """A small world on a clear ground, for lists."""
    size = int(r * 2.5)
    keep = k.W, k.H
    k.W, k.H = size * 2, size * 2
    try:
        img = np.zeros((k.H, k.W, 3), np.float32)
        k.planet(img, kind, size, size, r * 2, sun, n=24, yaw=20, pitch=-14, ambient=0.03, gain=1.2)
        rgb = k.develop(img)
    finally:
        k.W, k.H = keep
    a = np.asarray(rgb, np.float32).max(-1)
    ys, xs = np.mgrid[0:size * 2, 0:size * 2]
    inside = np.hypot(xs + 0.5 - size, ys + 0.5 - size) < r * 2
    alpha = np.where(inside, 255, np.clip(a * 1.6, 0, 255)).astype(np.uint8)
    im = Image.merge('RGBA', (*rgb.split(), Image.fromarray(alpha)))
    m = int(size - r * 2 - 6)
    return im.crop((m, m, im.width - m, im.height - m))


def pause():
    pic = Image.open(k.FRAMES + '/earth-ship.jpg')
    pic = k.side_shade(pic, (4, 8, 16), 0.62, 0.90, floor=0.10)
    pic = k.side_shade(pic, (4, 8, 16), 0.34, 0.72, side='right')
    ui = k.Ui()
    ui.text(122, 150, 'Paused', 74, PALE, bold=True)
    ui.text(124, 214, 'The Long Way Up', 28, DIM)
    y = 344
    for i, m in enumerate(k.PAUSE):
        first = i == 0
        if first:
            ui.rect(120, y - 25, 124, y + 25, GOLD)
        ui.text(150 if first else 122, y, m, 46 if first else 38, (255, 255, 255) if first else (222, 228, 240), bold=first)
        y += 86 if first else 74
        if i == 4:
            y += 26
    x = 1690                                              # the road up, with where you are on it
    ui.line([(x, 190), (x, 890)], (214, 224, 240), 2.5, 120)
    for kind, py, r, label, here in (('earth', 880, 58, 'Earth', True), ('moon', 640, 40, 'The Moon', False),
                                     ('burning', 420, 40, 'The Nether', False)):
        im = ball(kind, r)
        ui.image(im, x - im.width / 4, py - im.height / 4, im.width / 2, im.height / 2)
        ui.text(x - 92, py - (14 if here else 0), label, 34 if here else 28, (255, 255, 255) if here else (206, 214, 228), bold=here, anchor='r', shadow=150)
    b = np.zeros((k.H, k.W, 3), np.float32)
    k.belt(b, 960, 540, 100, count=420)
    crop = k.develop(b).crop((830, 480, 1090, 600))
    a = Image.fromarray(np.clip(np.asarray(crop, np.float32).max(-1) * 1.5, 0, 255).astype(np.uint8))
    ui.image(Image.merge('RGBA', (*crop.split(), a)), x - 104, 170, 208, 96)
    ui.text(x - 112, 216, 'The End', 28, (206, 214, 228), anchor='r')
    ui.text(x - 92, 906, 'you are here', 26, GOLD, anchor='r')
    ui.arc(x, 880, 72, 0, 360, GOLD, 3)
    return ui.over(pic)


SCREENS = {'loading': loading, 'title': title, 'worlds': worlds, 'pause': pause}
