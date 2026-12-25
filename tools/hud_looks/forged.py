"""The forged look: blackened steel with worn brass edges, and light set into it as enamel. Kin to the legendaries and the library page."""
import math
import os
import sys

import numpy as np

import shapes
from kit import Canvas, Letters, box, circle, from_icon, mix, noise, polygon, rgb, ridge, stroke, through

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'smooth_screens'))
import importlib.util  # noqa: E402


def _pages(name):
    """tools/smooth_screens has its own `kit`, so its files are loaded beside ours and not in their place."""
    here = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'smooth_screens', name + '.py')
    spec = importlib.util.spec_from_file_location('pages_' + name, here)
    module = importlib.util.module_from_spec(spec)
    ours = sys.modules.get('kit')
    if name == 'glyphs':
        sys.modules['kit'] = _pages('kit')
    try:
        spec.loader.exec_module(module)
    finally:
        if ours is not None:
            sys.modules['kit'] = ours
    return module


GLYPHS = _pages('glyphs')
ramp = lambda *h: np.array([rgb(c) for c in h] + [np.array([1, .985, .95])])
IRON = ramp('#07090c', '#1a1e25', '#343b46', '#606b7a', '#b9c4d2')
EDGE = ramp('#0b0d11', '#262b33', '#4d5663', '#8b95a3', '#e3e9ef')
BRASS = ramp('#1f1206', '#573816', '#9a7236', '#d3ac62', '#f8e2a8')
FLOOR = rgb('#07090d')
GRAIN = noise(1024, 6, 11, (1, 1))
WEAR = noise(1024, 9, 23, (1, 1))
BRUSH = noise(1024, 3, 31, (1, 26))

GREEN = ('#0c4a24', '#23a04c', '#5fe07c', '#c4ffc8')
WHITE = ('#5f6976', '#b4bfcc', '#eef3f8', '#ffffff')
GREY = ('#23272f', '#4d5562', '#79839a', '#a9b3c6')
RED = ('#4a0a10', '#b3202e', '#f2505c', '#ffb0a8')
OWED = ('#1c0509', '#5c1424', '#8a2236', '#c86a78')          # health that is still there and already lost (core's HealthOwed)

SPOTS = {
    'vitals.bar': (20, 14, 142, 8), 'vitals.edge': (4,), 'vitals.health': (24, 6.5), 'vitals.right': (158, 6.5),
    'vitals.level': (10, 17, 20), 'vitals.food': (172, 17, 20), 'vitals.figure': (10,),
    'stats': (76, 36, 39, 12), 'ring.end': (1,), 'boss': (182, 5), 'effect': (22,),
    'mount.bar': (54, 3, 74, 4), 'mount.jump': (54, 9, 74, 1.5), 'mount.sign': (39, 1.2, 10), 'mount.number': (145, 5.6),
}


def tex(field, c, per=20):
    return field[(c.Y * per).astype(int) % 1024, (c.X * per).astype(int) % 1024]


def steel(c, height, cover, bright=1.0, colours=IRON, along=False):
    grain = .12 * (tex(GRAIN, c) - .5)
    if along:                                              # drawn out by the file, with a few bright scratches
        grain = grain + .16 * (tex(BRUSH, c, 14) - .5) + .22 * np.clip(tex(BRUSH, c, 31) - .74, 0, 1) / .26
    return c.solid(height, cover, lambda e, n: through(colours, np.clip((e + grain) * bright, 0, 1.25)))


def edge(c, d, width, wear=.55, colours=BRASS, bright=1.0):
    """A strip of metal along an outline, rubbed bright in places and dull in others."""
    band = np.abs(d + width / 2) - width / 2
    rub = np.clip((tex(WEAR, c, 9) - .5) * 2.6 + .55, 0, 1)
    height = .5 * width * np.sqrt(np.clip(1 - (band / (width / 2) + 1) ** 2, 0, 1))
    return c.solid(height, c.cover(band), lambda e, n: through(colours, np.clip((e + .10) * bright * (1 - wear + wear * 1.25 * rub), 0, 1.3)))


def frame(c, d, thick, brass=.5):
    """A steel body with this outline: its shadow, its rounded edge, its face, and a brass thread let into the rim."""
    c.shadow(d, 1.1, .75, .4)
    steel(c, ridge(d, thick), c.cover(d), along=True)
    if brass:
        edge(c, d + c.hair(.5), c.hair(brass))
    rim = c.hair(.34)
    c.paint(c.cover(d) * (1 - c.cover(d + rim)), '#020305', .9)
    return c


def well(c, d, floor=FLOOR, alpha=1.0, deep=.9):
    """A pit cut into what is there, darkest under its upper left edge, with a lit lower lip."""
    up = c.cover(d)
    lip = np.clip(c.cover(d - c.hair(.34)) - up, 0, 1)
    slope = np.clip(.5 + .5 * ((c.Y - c.Y.mean()) + .5 * (c.X - c.X.mean())) / (np.abs(c.Y - c.Y.mean()).max() + 1e-6), 0, 1)
    c.light(lip * (.05 + .30 * slope), rgb('#a9b4c4'))
    c.paint(up, floor, alpha)
    from scipy import ndimage
    k = c.per
    shade = 1 - ndimage.shift(up, (.9 * k, .6 * k), order=1)
    c.paint(up * np.clip(c.blur(shade, .7), 0, 1), '#000000', .8 * deep)
    return c


def enamel(c, d, colours, x0, y0, w, h):
    """Glass with light in it, filling an outline: deep at its foot, a bright band where the light lies, clouds inside."""
    down = np.clip((c.Y - y0) / h, 0, 1)
    deep, body, lit, shine = (rgb(q) for q in colours)
    t = np.interp(down, [0, .12, .34, .62, 1], [.62, .95, .74, .42, .12])
    cloud = tex(noise(1024, 5, 47, (.6, 1.6)), c, 7) - .5
    t = np.clip(t + .20 * cloud * np.sin(down * math.pi), 0, 1)
    colour = np.where(t[..., None] < .5, mix(deep, body, t * 2), mix(body, lit, t * 2 - 1))
    c.paint(c.cover(d), colour)
    band = np.exp(-((down - .19) / .085) ** 2)
    c.light(c.cover(d + .5) * band * .34, shine)
    c.light(c.cover(d) * np.exp(-((down - .97) / .10) ** 2) * .16, lit)
    return c


# ---------------------------------------------------------------- pieces
def socket(c, cx, cy, size, thread=True):
    """A round setting: a steel collar, a groove for a ring of light, and a dark domed middle."""
    r = size / 2
    d = circle(c.X, c.Y, cx, cy, r)
    c.shadow(d, 1.0, .7, .4)
    steel(c, ridge(d, .9), c.cover(d))
    if thread:
        edge(c, d + c.hair(.3), c.hair(.55 if size >= 20 else .4))
    inner, outer = groove(size)
    well(c, shapes.ring(c, cx, cy, inner - .25, outer + .25), rgb('#040507'), 1, .7)
    dome = circle(c.X, c.Y, cx, cy, inner - .3)
    rr = np.clip(np.hypot(c.X - cx, c.Y - cy) / (inner - .3), 0, 1)
    steel(c, .55 * np.sqrt(np.clip(1 - rr ** 2, 0, 1)) * (inner / 6), c.cover(dome), .62)
    c.paint(c.cover(dome) * (.35 + .4 * rr ** 3), '#04060a')
    return c


def groove(size):
    """Inner and outer radius of the light in a socket of this size."""
    r = size / 2
    thick = {16: 1.1, 18: 1.25, 20: 1.4, 24: 1.6, 36: 2.2}.get(size, .07 * size)
    out = r - (1.15 if size < 24 else 1.35 if size < 36 else 1.8)
    return out - thick, out


def light_ring(s, size, inner, outer):
    """A full ring of light in white, for the game to colour and to show part of."""
    c = Canvas(-size / 2 - 1, -size / 2 - 1, size + 2, size + 2, s)
    d = shapes.ring(c, 0, 0, inner, outer)
    r = np.hypot(c.X, c.Y)
    across = np.clip((r - inner) / (outer - inner), 0, 1)
    body = .60 + .40 * np.sin(across * math.pi) ** .8
    top = np.clip(-(c.Y * .8 + c.X * .5) / r, 0, 1)
    c.light(c.blur(c.cover(d), .8) * .28, '#ffffff')
    c.paint(c.cover(d), np.stack([body + .14 * top] * 3, -1))
    return c.piece()


def ring_end(s):
    c = Canvas(-3, -3, 6, 6, s)
    r = np.hypot(c.X, c.Y)
    c.light(np.exp(-(r / 1.1) ** 2) * .9, '#ffffff')
    return c.piece()


def plate(s, w, h, split=None):
    """A thin steel plate with a dark field let into it."""
    c = Canvas(-3, -3, w + 6, h + 6, s)
    d = box(c.X, c.Y, w / 2, h / 2, w / 2, h / 2, 2.0)
    frame(c, d, .8, .45)
    field = box(c.X, c.Y, w / 2, h / 2, w / 2 - 1.75, h / 2 - 1.75, 1.0)
    well(c, field, rgb('#0a0d12'), .97)
    c.light(c.cover(field) * .030 * (tex(BRUSH, c, 14) - .2), rgb('#9fb0c8'))
    if h >= 24:
        for x, y in ((3.6, 3.6), (w - 3.6, 3.6), (3.6, h - 3.6), (w - 3.6, h - 3.6)):
            pin = circle(c.X, c.Y, x, y, .62)
            c.paint(c.cover(pin - .3), '#000000', .6)
            steel(c, .6 * np.sqrt(np.clip(1 - np.clip(1 + pin / .62, 0, 1) ** 2, 0, 1)), c.cover(pin), 1.0, BRASS)
    if split:
        x = split + c.hair(.25) / 2
        line = np.maximum(np.abs(c.X - x) - c.hair(.25) / 2, np.abs(c.Y - h / 2) - (h / 2 - 5))
        fade = np.clip(1 - (np.abs(c.Y - h / 2) / (h / 2 - 5)) ** 3, 0, 1)
        c.light(c.cover(line) * fade * .5, rgb('#a47c3e'))
    return c.piece()


def vitals_under(s):
    c = Canvas(-6, 4, 194, 28, s)
    bx, by, bw, bh = SPOTS['vitals.bar']
    lx, ly, ls = SPOTS['vitals.level']
    fx = SPOTS['vitals.food'][0]
    body = box(c.X, c.Y, 91, by + bh / 2, 80, bh / 2 + 2.6, 2.2)
    # its middle dips toward the hotbar in a shallow keel, which ties the two together
    keel = polygon(c.X, c.Y, [(40, by + bh), (142, by + bh), (131, 27.4), (51, 27.4)])
    body = np.minimum(body, keel)
    frame(c, body, .95, .5)
    well(c, box(c.X, c.Y, bx + bw / 2, by + bh / 2, bw / 2 + 3, bh / 2 + .5, 1.3), rgb('#050608'), 1, 1)
    for sign in (-1, 1):                                   # two threads of brass that run out from a stone in the keel
        thread = polygon(c.X, c.Y, [(91 + sign * 3.6, 25.2), (91 + sign * 30, 25.05), (91 + sign * 30, 25.35), (91 + sign * 3.6, 25.8)])
        c.solid(ridge(thread, .3), c.cover(thread - .05), lambda e, n: through(BRASS, np.clip(e * .9, 0, 1.2)))
    stone(c, 91, 25.4, 2.1)
    for x in (lx, fx):
        socket(c, x, ly, ls)
    return c.piece()


def stone(c, x, y, r):
    """A small brass lozenge."""
    d = polygon(c.X, c.Y, [(x, y - r), (x + r, y), (x, y + r), (x - r, y)])
    c.paint(c.cover(d - c.hair(.4)), '#0b0603', .9)
    return c.solid(ridge(d, r * .7), c.cover(d), lambda e, n: through(BRASS, np.clip(e * 1.08, 0, 1.25)))


def vitals_over(s):
    """What lies on the light: the glass, a mark at each quarter, and the shade of the collar at both ends."""
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx - 4, by - 2, bw + 8, bh + 4, s)
    lane = c.cover(box(c.X, c.Y, bx + bw / 2, by + bh / 2, bw / 2 + 3, bh / 2, 1.0))
    for i in (1, 2, 3):
        x = bx + round(bw * i / 4 * s) / s
        tall = bh * (.5 if i == 2 else .34)
        mark = np.maximum(np.abs(c.X - x - c.hair(.3) / 2) - c.hair(.3) / 2, c.Y - by - tall)
        c.paint(c.cover(mark) * lane, '#04060a', .62)
    c.paint(lane * np.clip(1 - (c.Y - by) / 1.4, 0, 1), '#000000', .42)
    c.light(lane * np.exp(-((c.Y - by - 1.9) / .45) ** 2) * .10, '#ffffff')
    return c.piece()


def fill(s, colours):
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by, bw, bh, s)
    return enamel(c, box(c.X, c.Y, bx + bw / 2, by + bh / 2, bw / 2 + 4, bh / 2, 0), colours, bx, by, bw, bh).piece()


def spill(s):
    """The light the bar throws on its frame."""
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by - 5, bw, bh + 10, s)
    out = np.maximum(np.abs(c.Y - by - bh / 2) - bh / 2, 0)
    c.light(np.exp(-(out / 1.7) ** 1.3) * (out > 0) * .34, '#ffffff')
    return c.piece()


def bar_edge(s):
    """Where the light ends: a hot line, and a glow into the empty part."""
    bh = SPOTS['vitals.bar'][3]
    c = Canvas(-6, -3, 12, bh + 6, s)
    inside = np.clip(.5 + (bh / 2 - np.abs(c.Y - bh / 2)) * c.per, 0, 1)
    c.light(inside * np.exp(-(np.abs(c.X) / .55) ** 2) * .85, '#ffffff')
    c.light(np.exp(-(np.hypot(c.X, (c.Y - bh / 2) * .55) / 2.3) ** 2) * .38, '#ffffff')
    return c.piece()


def flash(s):
    bx, by, bw, bh = SPOTS['vitals.bar']
    c = Canvas(bx, by, bw, bh, s)
    c.light(np.ones_like(c.X), '#ffffff')
    return c.piece()


def hotbar(s, slots=9):
    w = 2 + 20 * slots
    c = Canvas(-6, -5, w + 12, 27, s)
    d = box(c.X, c.Y, w / 2, 11 + 3, w / 2 + 2.5, 11 + 4.6, 2.6)
    frame(c, d, 1.0, .5)
    for i in range(slots):
        well(c, box(c.X, c.Y, 11 + 20 * i, 11, 9, 9, 1.3), rgb('#0a0c11'), .985)
    for i in range(1, slots):                              # a brass pin between two wells, at their foot
        pin = box(c.X, c.Y, 1 + 20 * i, 19.6, .32, 1.2, .3)
        steel(c, ridge(pin, .3), c.cover(pin), .9, BRASS)
    return c.piece()


def select(s):
    """The chosen slot: a brass frame standing proud of the bar, warm light on the floor."""
    c = Canvas(-6, -6, 34, 32, s)
    outer = box(c.X, c.Y, 11, 11, 12, 12, 2.2)
    inner = box(c.X, c.Y, 11, 11, 9.4, 9.4, 1.3)
    c.light(c.blur(c.cover(outer), 2.2) * .20, rgb('#ffb054'))
    c.light(c.cover(inner) * (.03 + .30 * np.clip((c.Y - 9) / 12, 0, 1) ** 2.2 + .10 * np.clip(1 + inner / 2.2, 0, 1) ** 2), rgb('#ff8f34'))
    band = np.maximum(outer, -inner)
    c.shadow(np.where(inner < 0, 9, outer), .7, .6, .3)
    c.solid(ridge(band, 1.1) * .9, c.cover(band), lambda e, n: through(BRASS, np.clip(e * 1.08 + .10 * (tex(WEAR, c, 9) - .4), 0, 1.3)))
    c.paint(c.cover(band) * (1 - c.cover(band + c.hair(.25))), '#0b0603', .8)
    tip = polygon(c.X, c.Y, [(8.4, -.6), (13.6, -.6), (11, -3.3)])         # shows which slot from the corner of the eye
    c.solid(ridge(tip, .8), c.cover(tip), lambda e, n: through(BRASS, np.clip(e * 1.15, 0, 1.3)))
    return c.piece()


def offhand(s):
    c = Canvas(-6, -5, 34, 27, s)
    frame(c, box(c.X, c.Y, 11, 11 + 3, 11.5, 11 + 4.6, 2.6), 1.0, .5)
    well(c, box(c.X, c.Y, 11, 11, 9, 9, 1.3), rgb('#0a0c11'), .985)
    return c.piece()


def veil(s):
    """Over an item that is resting."""
    c = Canvas(0, 0, 16, 16, s)
    c.paint(np.ones_like(c.X), '#05070b', .66)
    return c.piece()


def wear(s, part):
    """The strip under an item that shows what is left of it."""
    thick = max(1, round(1.2 * s)) / s
    if part == 'fill':
        c = Canvas(0, 0, 14, thick, s)
        c.paint(np.ones_like(c.X), np.stack([np.interp(c.Y / thick, [0, .4, 1], [1, .92, .66])] * 3, -1))
        return c.piece()
    edge_ = 1 / s
    c = Canvas(-edge_, -edge_, 14 + 2 * edge_, thick + 2 * edge_, s)
    c.paint(np.ones_like(c.X), '#020304', .85)
    return c.piece()


def boss_under(s):
    w, h = SPOTS['boss'][:2]
    c = Canvas(-14, -5, w + 28, h + 11, s)
    d = np.minimum(box(c.X, c.Y, w / 2, h / 2, w / 2 + 2.4, h / 2 + 2.1, 1.6),
                   np.minimum(polygon(c.X, c.Y, [(-1, -2.4), (-10, h / 2), (-1, h + 2.4)]), polygon(c.X, c.Y, [(w + 1, -2.4), (w + 10, h / 2), (w + 1, h + 2.4)])))
    frame(c, d, .9, .5)
    well(c, box(c.X, c.Y, w / 2, h / 2, w / 2 + .3, h / 2 + .3, .6), rgb('#050608'), 1, 1)
    for x in (-5, w + 5):
        stone(c, x, h / 2, 1.9)
    return c.piece()


def boss_fill(s):
    w, h = SPOTS['boss'][:2]
    c = Canvas(0, 0, w, h, s)
    return enamel(c, np.full_like(c.X, -9), ('#4c4c4c', '#a8a8a8', '#ececec', '#ffffff'), 0, 0, w, h).piece()


def mount_under(s):
    """The animal one rides: a smaller plate over one's own, a lane for its health and under it a thread for the charge of its jump."""
    c = Canvas(28, -4, 126, 21, s)
    body = box(c.X, c.Y, 91, 6.2, 53, 6.4, 2.0)
    wings = np.minimum(polygon(c.X, c.Y, [(39, -.2), (32, 6.2), (39, 12.6)]), polygon(c.X, c.Y, [(143, -.2), (150, 6.2), (143, 12.6)]))
    frame(c, np.minimum(body, wings), .85, .45)
    for name, room in (('mount.bar', .5), ('mount.jump', .3)):
        x, y, w, h = SPOTS[name]
        well(c, box(c.X, c.Y, x + w / 2, y + h / 2, w / 2 + room, h / 2 + room, .7), rgb('#050608'), 1, 1)
    return c.piece()


def mount_fill(s, name):
    x, y, w, h = SPOTS[name]
    h = max(1, round(h * s)) / s
    c = Canvas(x, y, w, h, s)
    return enamel(c, np.full_like(c.X, -9), ('#565656', '#b0b0b0', '#eeeeee', '#ffffff'), x, y, w, h).piece()


def horse_icon(i):
    i.piece(.62, 14, 8).poly(shapes.HORSE)
    x, y, r = shapes.HORSE_EYE
    i.piece(.05, 1, shadow=0).oval(x, y, r)


def glow(s, size=48):
    c = Canvas(-size / 2, -size / 2, size, size, s)
    r = np.hypot(c.X, c.Y) / (size / 2)
    c.light(np.clip(np.exp(-(r / .48) ** 2) - np.exp(-(1 / .48) ** 2), 0, 1), '#ffffff')
    return c.piece()


ICON = {'attack_damage': GLYPHS.shard_ad, 'attack_speed': GLYPHS.shard_as, 'armor': GLYPHS.shard_armor, 'magic_resist': GLYPHS.shard_mr,
        'move_speed': GLYPHS.shard_ms, 'omnivamp': GLYPHS.stat_omni}


def star_icon(i):
    i.piece(.62, 16).poly([(px, py) for px, py in shapes.star(50, 50, 50, 15)[:-1]])


def food_icon(i):
    spun = lambda points: shapes.spin(points, 45)
    i.piece(.72, 6, 3, ramp=GLYPHS.PAPER).stroke(spun([(50, 58), (50, 90)]), 13).oval(*spun([(40, 94)])[0], 10).oval(*spun([(60, 94)])[0], 10)
    meat = [(50 + 30 * math.sin(a) * (1 - .20 * math.cos(a)), 32 - 34 * math.cos(a)) for a in np.linspace(0, 2 * math.pi, 60, endpoint=False)]
    i.piece(.56, 12, 14, ramp=GLYPHS.shades('#c97a3a')).poly(spun(meat)).shine(spun([(36, 34), (38, 18)]), 6)


def pieces(s):
    yield 'vitals/breath', shapes.breath(s, '#04060a', .40)
    yield 'vitals/low', shapes.low(s, SPOTS['vitals.bar'], .4)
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
        c = Canvas(-size / 2 - 3, -size / 2 - 3, size + 6, size + 6, s)
        yield 'badge/%d' % size, socket(c, 0, 0, size).piece()
        yield 'ring/%d' % size, light_ring(s, size, *groove(size))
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
    yield 'mount/sign', from_icon(*GLYPHS.drawn(horse_icon, GLYPHS.BRASS), SPOTS['mount.sign'][2], s)
    yield 'glow', glow(min(s, 3))
    for name, draw in ICON.items():
        yield 'icon/' + name, from_icon(*GLYPHS.drawn(draw, GLYPHS.shades(shapes.STAT_COLOURS[name])), 8, s)
    yield 'icon/skill_point', from_icon(*GLYPHS.drawn(star_icon, GLYPHS.BRASS), 8, s)
    yield 'icon/heading', from_icon(*GLYPHS.drawn(lambda i: i.piece(.7, 18).poly(shapes.HEADING), GLYPHS.BRASS), 8, s)
    yield from shapes.common(s, SPOTS['boss'][1], '#e0b060')
    yield 'food', from_icon(*GLYPHS.drawn(food_icon, GLYPHS.shades('#c97a3a')), SPOTS['vitals.figure'][0], s)


FACES = {'big': ('barlow_semibold', 7.4), 'mid': ('barlow_semibold', 5.8), 'small': ('barlow_semibold', 4.7), 'light': ('barlow_regular', 4.7),
         'huge': ('barlow_semibold', 11.5)}
