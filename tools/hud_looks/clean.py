"""The clean look: lines of light on dark glass, and much air. Kin to First Light, whose horizon every bar here is a piece of."""
import math

import numpy as np

import shapes
from kit import Canvas, box, circle, mix, polygon, rgb

NIGHT = rgb('#060a16')                                     # First Light's sky
ICE = rgb('#cfe0ff')
SUN = rgb('#ffbe70')

GREEN = ('#1f9a4c', '#4fdc78', '#c8ffd2')
WHITE = ('#b9c6d6', '#f4f8ff', '#ffffff')
GREY = ('#4c5669', '#78849b', '#a7b3c9')
RED = ('#b01f30', '#ff4d5c', '#ffc0b8')
OWED = ('#54101e', '#8c2338', '#d07888')                     # health that is still there and already lost (core's HealthOwed)

SPOTS = {
    'vitals.bar': (22, 15, 138, 5), 'vitals.edge': (2.5,), 'vitals.health': (23, 7.5), 'vitals.right': (159, 7.5),
    'vitals.level': (9, 17.5, 18), 'vitals.food': (173, 17.5, 18), 'vitals.figure': (9,),
    'stats': (76, 36, 38, 11), 'ring.end': (1,), 'boss': (200, 4), 'effect': (20,),
    'mount.bar': (54, 4, 74, 3), 'mount.jump': (54, 9.5, 74, 1), 'mount.sign': (41, 1.2, 9), 'mount.number': (142, 5.8),
}


def glass(c, d, dark=.64, rim=.26, lit=.5):
    """A pane: dark enough to read on over snow, a hairline round it that is brighter where the light comes from."""
    c.shadow(d, 1.6, .30, .3)
    down = np.clip((c.Y - c.Y[c.cover(d) > .5].min()) / max(np.ptp(c.Y[c.cover(d) > .5]), 1e-6), 0, 1)
    c.paint(c.cover(d), mix(rgb('#101a30'), NIGHT, down), dark)
    line = c.cover(d) * (1 - c.cover(d + c.hair(.25)))
    c.light(line * (rim + lit * (1 - down) ** 3 * .5), ICE)
    return c


def groove(size):
    r = size / 2
    thick = {16: .8, 18: .9, 20: 1.0, 24: 1.2, 36: 1.6}.get(size, .05 * size)
    return r - .7 - thick, r - .7


def disc(c, cx, cy, size):
    """The dark round pane behind a ring, and the ring's whole way round as a faint thread."""
    d = circle(c.X, c.Y, cx, cy, size / 2)
    c.shadow(d, 1.5, .32, .2)
    r = np.hypot(c.X - cx, c.Y - cy) / (size / 2)
    c.paint(c.cover(d), mix(rgb('#0c1428'), NIGHT, np.clip(r, 0, 1)), .76)
    inner, outer = groove(size)
    c.light(c.cover(shapes.ring(c, cx, cy, inner, outer)) * .15, ICE)
    return c


def light_ring(s, size):
    inner, outer = groove(size)
    c = Canvas(-size / 2 - 2, -size / 2 - 2, size + 4, size + 4, s)
    d = shapes.ring(c, 0, 0, inner, outer)
    c.light(c.blur(c.cover(d), .9) * .5, '#ffffff')
    c.paint(c.cover(d), '#ffffff')
    return c.piece()


def ring_end(s):
    """The sun on that horizon."""
    c = Canvas(-5, -5, 10, 10, s)
    r = np.hypot(c.X, c.Y)
    c.light(np.exp(-(r / .75) ** 2) + .32 * np.exp(-(r / 2.0) ** 2), '#ffffff')
    return c.piece()


def plate(s, w, h, split=None):
    """No plate at all, only a dimness that the figures stand in."""
    c = Canvas(-8, -8, w + 16, h + 16, s)
    d = box(c.X, c.Y, w / 2, h / 2, w / 2 - 1, h / 2 - 1, 4)
    c.paint(c.blur(c.cover(d), 2.4), NIGHT, .58)
    if split:
        x = split + c.hair(.25) / 2
        fade = np.clip(1 - (np.abs(c.Y - h / 2) / (h / 2 - 3)) ** 2, 0, 1)
        c.light(c.cover(np.abs(c.X - x) - c.hair(.25) / 2) * fade * .34, ICE)
    return c.piece()


def lane(c, grow=0.0):
    bx, by, bw, bh = SPOTS['vitals.bar']
    return box(c.X, c.Y, bx + bw / 2, by + bh / 2, bw / 2 + grow, bh / 2 + grow, bh / 2 + grow)


def vitals_under(s):
    c = Canvas(-8, -6, 198, 40, s)
    d = box(c.X, c.Y, 91, 17, 88, 6, 6)
    c.paint(c.blur(c.cover(d), 4), NIGHT, .38)
    c.paint(c.cover(lane(c, 1)), NIGHT, .66)
    line = c.cover(lane(c, 1)) * (1 - c.cover(lane(c, 1) + c.hair(.25)))
    c.light(line * .30, ICE)
    for name in ('vitals.level', 'vitals.food'):
        disc(c, *SPOTS[name])
    return c.piece()


def fill(s, colours):
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by, bw, bh, s)
    down = np.clip((c.Y - by) / bh, 0, 1)
    deep, body, shine = (rgb(q) for q in colours)
    colour = mix(body, deep, np.clip(down * 1.15 - .15, 0, 1) ** 1.2)
    colour = mix(colour, shine, np.exp(-((down - .20) / .13) ** 2) * .60)
    c.paint(c.cover(lane(c)), colour)
    return c.piece()


def spill(s):
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by - 6, bw, bh + 12, s)
    out = np.clip(np.abs(c.Y - by - bh / 2) - bh / 2, 0, None)
    c.light(np.exp(-(out / 2.0) ** 1.2) * (c.cover(-np.abs(c.Y - by - bh / 2) + bh / 2)) * .30 * np.clip((c.X - bx) / 6, 0, 1), '#ffffff')
    return c.piece()


def bar_edge(s):
    bh = SPOTS['vitals.bar'][3]
    c = Canvas(-12, -10, 24, bh + 20, s)
    y = c.Y - bh / 2
    c.light(np.exp(-(np.hypot(c.X, y * .42) / .75) ** 2) * .95, '#ffffff')
    c.light(np.exp(-(np.hypot(c.X, y) / 3.4) ** 2) * .34, '#ffffff')
    c.light(np.exp(-(c.X / 6.0) ** 2) * np.exp(-(y / .42) ** 2) * .5, '#ffffff')          # the flare along the horizon
    return c.piece()


def flash(s):
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by, bw, bh, s)
    c.light(c.cover(lane(c)), '#ffffff')
    return c.piece()


def vitals_over(s):
    """A gap at each quarter."""
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by, bw, bh, s)
    for i in (1, 2, 3):
        x = bx + round(bw * i / 4 * s) / s
        c.paint(c.cover(np.abs(c.X - x - c.hair(.4) / 2) - c.hair(.4) / 2), NIGHT, .72 if i == 2 else .5)
    return c.piece()


def hotbar(s, slots=9):
    w = 2 + 20 * slots
    c = Canvas(-8, -8, w + 16, 30, s)
    d = box(c.X, c.Y, w / 2, 11 + 4, w / 2, 11 + 4, 3)
    c.shadow(d, 2.2, .34)
    c.paint(c.cover(d), mix(rgb('#111b32'), NIGHT, np.clip(c.Y / 22, 0, 1)), .60)
    along = np.clip(np.abs(c.X - w / 2) / (w / 2), 0, 1)
    line = c.cover(d) * (1 - c.cover(d + c.hair(.25)))
    c.light(line * (.62 - .40 * along ** 1.5), mix(rgb('#ffe3bd'), ICE, np.clip(along * 1.6, 0, 1)))
    for i in range(1, slots):
        x = 1 + 20 * i
        fade = np.clip(1 - np.abs(c.Y - 11) / 7.5, 0, 1) ** .7
        c.light(c.cover(np.abs(c.X - x - c.hair(.25) / 2) - c.hair(.25) / 2) * fade * .24, ICE)
    return c.piece()


def select(s):
    """The chosen slot: a brighter pane with a small sunrise along its top edge."""
    c = Canvas(-12, -14, 46, 40, s)
    d = box(c.X, c.Y, 11, 11, 11, 11, 3)
    inside = c.cover(d)
    c.paint(inside, '#26365c', .50)
    c.light(inside * .30 * np.exp(-np.clip(c.Y, 0, None) / 6.5) * np.exp(-((c.X - 11) / 9) ** 2), SUN)
    line = inside * (1 - c.cover(d + c.hair(.34)))
    c.light(line * (.38 + .62 * np.exp(-np.clip(c.Y, 0, None) / 5)), mix(rgb('#ffe9cc'), ICE, np.clip(c.Y / 16, 0, 1)))
    y = c.Y - c.hair(.5) / 2
    c.light(np.exp(-((c.X - 11) / 6.5) ** 2) * np.exp(-(y / .55) ** 2) * .95, rgb('#fff1dc'))
    c.light(np.exp(-(np.hypot((c.X - 11) * .55, y) / 2.8) ** 2) * .42, SUN)
    return c.piece()


def offhand(s):
    c = Canvas(-8, -8, 38, 30, s)
    d = box(c.X, c.Y, 11, 11 + 4, 11, 11 + 4, 3)
    c.shadow(d, 2.2, .34)
    c.paint(c.cover(d), mix(rgb('#111b32'), NIGHT, np.clip(c.Y / 22, 0, 1)), .60)
    c.light(c.cover(d) * (1 - c.cover(d + c.hair(.25))) * .34, ICE)
    return c.piece()


def veil(s):
    c = Canvas(0, 0, 16, 16, s)
    c.paint(np.ones_like(c.X), '#060a16', .62)
    return c.piece()


def wear(s, part):
    thick = max(1, round(1.0 * s)) / s
    c = Canvas(0, 0, 14, thick, s)
    c.paint(np.ones_like(c.X), '#ffffff' if part == 'fill' else '#04060c', 1 if part == 'fill' else .72)
    return c.piece()


def boss_under(s):
    w, h = SPOTS['boss'][:2]
    c = Canvas(-10, -10, w + 20, h + 20, s)
    d = box(c.X, c.Y, w / 2, h / 2, w / 2 + 1, h / 2 + 1, h / 2 + 1)
    c.paint(c.blur(c.cover(d), 3.2), NIGHT, .50)
    c.paint(c.cover(d), NIGHT, .64)
    c.light(c.cover(d) * (1 - c.cover(d + c.hair(.25))) * .30, ICE)
    return c.piece()


def boss_fill(s):
    w, h = SPOTS['boss'][:2]
    c = Canvas(0, 0, w, h, s)
    down = c.Y / h
    level = 1 - .42 * np.clip(down * 1.2 - .2, 0, 1)
    c.paint(c.cover(box(c.X, c.Y, w / 2, h / 2, w / 2, h / 2, h / 2)), np.stack([level] * 3, -1))
    return c.piece()


def mount_lane(c, name, grow=0.0):
    x, y, w, h = SPOTS[name]
    return box(c.X, c.Y, x + w / 2, y + h / 2, w / 2 + grow, h / 2 + grow, h / 2 + grow)


def mount_under(s):
    c = Canvas(26, -10, 130, 32, s)
    c.paint(c.blur(c.cover(box(c.X, c.Y, 91, 6, 53, 5.5, 5)), 3.2), NIGHT, .52)
    for name, lit in (('mount.bar', .30), ('mount.jump', .18)):
        d = mount_lane(c, name, c.hair(.7))
        c.paint(c.cover(d), NIGHT, .60)
        c.light(c.cover(d) * (1 - c.cover(d + c.hair(.25))) * lit, ICE)
    return c.piece()


def mount_fill(s, name):
    x, y, w, h = SPOTS[name]
    h = max(1, round(h * s)) / s
    c = Canvas(x, y, w, h, s)
    down = (c.Y - y) / h
    c.paint(c.cover(mount_lane(c, name)), np.stack([1 - .36 * np.clip(down * 1.2 - .2, 0, 1)] * 3, -1))
    return c.piece()


def mount_sign(s):
    size = SPOTS['mount.sign'][2]
    c = Canvas(-2, -2, size + 4, size + 4, s)
    k = size / 100
    x, y, r = shapes.HORSE_EYE
    d = np.maximum(polygon(c.X, c.Y, [(px * k, py * k) for px, py in shapes.HORSE]), -circle(c.X, c.Y, x * k, y * k, r * k * 1.5))
    c.paint(c.blur(c.cover(d - .25), .5), NIGHT, .55)
    c.paint(c.cover(d), mix(rgb('#ffe9d2'), rgb('#f0bd8c'), np.clip(c.Y / size, 0, 1)))
    return c.piece()


def glow(s, size=48):
    c = Canvas(-size / 2, -size / 2, size, size, s)
    r = np.hypot(c.X, c.Y) / (size / 2)
    c.light(np.clip(np.exp(-(r / .45) ** 2) - np.exp(-(1 / .45) ** 2), 0, 1), '#ffffff')
    return c.piece()


def icon(s, name, size, colour):
    c = Canvas(-2, -2, size + 4, size + 4, s)
    width = max(1.5, round(.95 * s)) / s
    d = shapes.line_figure(c, name, width / 2, width / 2, size - width, width)
    c.light(c.blur(c.cover(d), .8) * .22, colour)
    c.paint(c.blur(c.cover(d - .25), .5), NIGHT, .55)
    c.paint(c.cover(d), mix(rgb(colour), np.ones(3), np.full(c.X.shape, .12)))
    return c.piece()


def drumstick(s, size):
    """Too small a thing for a line: a solid, with a gap between meat and bone."""
    c = Canvas(-2, -2, size + 4, size + 4, s)
    meat, bone = shapes.full_figure(c, 0, 0, size)
    whole = np.minimum(meat, np.maximum(bone, .55 - meat))
    c.paint(c.blur(c.cover(whole - .25), .5), NIGHT, .55)
    c.paint(c.cover(whole), mix(rgb('#ffe6c8'), rgb('#ffc88a'), np.clip((c.X + c.Y) / (2 * size), 0, 1)))
    return c.piece()


def heading(s, size=8):
    c = Canvas(-2, -2, size + 4, size + 4, s)
    d = polygon(c.X, c.Y, [(x * size / 100, y * size / 100) for x, y in shapes.HEADING])
    c.paint(c.blur(c.cover(d - .25), .5), NIGHT, .55)
    return c.paint(c.cover(d), '#fff2cc').piece()


def pieces(s):
    yield 'vitals/breath', shapes.breath(s, NIGHT, .38)
    yield 'vitals/low', shapes.low(s, SPOTS['vitals.bar'], SPOTS['vitals.bar'][3] / 2)
    yield 'vitals/under', vitals_under(s)
    yield 'vitals/now', fill(s, GREEN)
    yield 'vitals/shield', fill(s, WHITE)
    yield 'vitals/due', fill(s, GREY)
    yield 'vitals/lost', fill(s, RED)
    yield 'vitals/owed', fill(s, OWED)
    yield 'vitals/flash', flash(s)
    yield 'vitals/spill', spill(s)
    yield 'vitals/edge', bar_edge(s)
    yield 'vitals/over', vitals_over(s)
    for size in (16, 18, 20, 24, 36):
        c = Canvas(-size / 2 - 5, -size / 2 - 5, size + 10, size + 10, s)
        yield 'badge/%d' % size, disc(c, 0, 0, size).piece()
        yield 'ring/%d' % size, light_ring(s, size)
    yield 'ring/end', ring_end(s)
    for w, h, split in ((76, 36, 38), (92, 12, None), (40, 12, None), (104, 118, None)):
        yield 'panel/%dx%d' % (w, h), plate(s, w, h, split)
    yield 'panel', plate(s, 24, 24)
    yield 'hotbar/bar', hotbar(s)
    yield 'hotbar/select', select(s)
    yield 'hotbar/offhand', offhand(s)
    yield 'hotbar/veil', veil(s)
    yield 'wear/under', wear(s, 'under')
    yield 'wear/fill', wear(s, 'fill')
    yield 'boss/under', boss_under(s)
    yield 'boss/fill', boss_fill(s)
    yield 'mount/under', mount_under(s)
    yield 'mount/fill', mount_fill(s, 'mount.bar')
    yield 'mount/jump', mount_fill(s, 'mount.jump')
    yield 'mount/sign', mount_sign(s)
    yield 'glow', glow(min(s, 3))
    for name, colour in shapes.STAT_COLOURS.items():
        yield 'icon/' + name, icon(s, name, 8, colour)
    yield 'food', drumstick(s, SPOTS['vitals.figure'][0])
    yield 'icon/heading', heading(s)
    yield from shapes.common(s, SPOTS['boss'][1], ICE)


FACES = {'big': ('barlow_semibold', 7.6), 'mid': ('barlow_semibold', 5.6), 'small': ('barlow_semibold', 4.7), 'light': ('barlow_regular', 4.7),
         'huge': ('barlow_semibold', 11.5)}
