"""Rough design sheets for mobs of our own, before anyone builds a model.

Run from the repository root:
    python tools/render-mob-sketches.py

Writes design/mobs/tender-directions.png: three directions for the Tender (docs/progression/mobs.md), each from the front and
from the side beside a player, and all three side by side at one scale. They are box models at the game's own density (16
pixels to a block), so the sizes on the sheet are true and the box counts it prints are a fair guess at the real model.

Our own art only: the stone and titanium palettes come from generate-gateway-art.py and generate-moon-materials-art.py, the
camera and the stand-in player from render-item-model.py. GAS is helium's glow and FROST its frozen look, copied from
generate-helium-art.py on claude/materials; import them from there once that branch is in main. A sketch is not evidence that
anything works in the game (ADR-0008). Needs numpy and Pillow.
"""
import importlib.util
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'design', 'mobs', 'tender-directions.png')


def load(name, file):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, file))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


R = load('item_render', 'render-item-model.py')
gate = load('gateway_art', 'generate-gateway-art.py')
moon = load('moon_art', 'generate-moon-materials-art.py')

GAS = [(74, 52, 128), (138, 98, 200), (216, 136, 184), (255, 184, 144), (255, 220, 188), (255, 246, 234)]
FROST = [(76, 74, 102), (132, 128, 164), (184, 180, 208), (220, 218, 234), (243, 241, 250), (255, 255, 255)]
MATERIALS = {'basalt': (gate.BASALT, 3), 'dark': (gate.BASALT, 1), 'pale': (gate.ANORTH, 3), 'pale_low': (gate.ANORTH, 1),
             'titan': (moon.TITAN, 2), 'titan_dark': (moon.TITAN, 1), 'frost': (FROST, 3)}
T, S, RY, RX, RZ = R.T, R.S, (lambda d: R.Rdeg('y', d)), (lambda d: R.Rdeg('x', d)), (lambda d: R.Rdeg('z', d))
PX = 1 / 16


SUN = {'front': np.array([-0.45, 0.70, 0.62]), 'side': np.array([0.62, 0.70, 0.45])}
sun = SUN['front']


def daylight(normal, emissive, night):
    """Low sun from the upper left of whoever looks, a little behind them. Lamps ignore it."""
    return 1.0 if emissive else 0.50 + 0.60 * max(0.0, float(normal @ sun))


R.shade = daylight


# ---- textures and boxes -----------------------------------------------------------------------------------------------------

def stone(material, w, h, rng):
    """One face: noise in neighbouring steps of the ramp, a lit top edge, a dark bottom one."""
    pal, base = MATERIALS[material]
    img = np.zeros((h, w, 4), np.float32)
    for y in range(h):
        for x in range(w):
            i = base + (rng.random() < .16) - (rng.random() < .16)
            if h > 3 and y == 0 or w > 5 and x == 0:
                i = base + 1
            if h > 3 and y == h - 1 or w > 5 and x == w - 1:
                i = base - 1
            img[y, x, :3] = pal[max(0, min(len(pal) - 1, i))]
            img[y, x, 3] = 255
    return img / 255


def lamp(w, h, rng):
    """Helium light: cream in the middle, peach, rose, violet at the rim."""
    img = np.ones((h, w, 4), np.float32)
    for y in range(h):
        for x in range(w):
            d = max(abs(x + .5 - w / 2) / (w / 2), abs(y + .5 - h / 2) / (h / 2)) if min(w, h) > 3 else .45
            t = ((1 - d) * 6 + .5 if min(w, h) > 9 else (1 - d) * 6 + 2) + rng.uniform(-.2, .2)       # a big lamp shows every step
            i = max(0, min(4, int(t)))
            img[y, x, :3] = np.array(gate.mix(GAS[i], GAS[i + 1], max(0, min(1, t - i)))) / 255
    return img


class Sketch:
    def __init__(self, seed):
        self.quads, self.rng, self.boxes = [], random.Random(seed), 0

    def box(self, m, lo, hi, material, carve=None):
        """A box in pixels, lo to hi, placed by m (in blocks). carve(face, texture) may draw on a face."""
        self.boxes += 1
        lo, hi = np.array(lo, float), np.array(hi, float)
        size = np.maximum(1, np.round(hi - lo).astype(int))
        for face, corners in R.FACE_CORNERS.items():
            w, h = {'up': (size[0], size[2]), 'down': (size[0], size[2]), 'east': (size[2], size[1]),
                    'west': (size[2], size[1])}.get(face, (size[0], size[1]))
            tex = lamp(w, h, self.rng) if material == 'lamp' else stone(material, w, h, self.rng)
            if carve:
                carve(face, tex)
            p = np.array([[(hi if c else lo)[i] for i, c in enumerate(k)] for k in corners]) * PX
            p = (np.c_[p, np.ones(4)] @ m.T)[:, :3]
            self.quads.append(R.Quad(p, np.array([(0, 0), (0, 1), (1, 1), (1, 0)], float), tex, emissive=material == 'lamp'))

    def beam(self, m, a, b, thick, material, over=0):
        """A square bar from a to b (pixels), for limbs: thick wide, `over` longer at both ends."""
        a, b = np.array(a, float), np.array(b, float)
        d = b - a
        n = np.linalg.norm(d)
        y = d / n
        x = np.cross(y, (0, 0, 1) if abs(y[2]) < .9 else (1, 0, 0))
        x /= np.linalg.norm(x)
        turn = np.eye(4)
        turn[:3, 0], turn[:3, 1], turn[:3, 2], turn[:3, 3] = x, y, np.cross(x, y), a * PX
        self.box(m @ turn, (-thick / 2, -over, -thick / 2), (thick / 2, n + over, thick / 2), material)


def ring_carving(size):
    """The Sealers' closed ring, cut into a pale face."""
    def carve(face, tex):
        h, w = tex.shape[:2]
        if face != 'south' or w < size or h < size:
            return
        cx, cy = w / 2 - .5, min(h / 2, size / 2 + 2) - .5
        for y in range(h):
            for x in range(w):
                r = max(abs(x - cx), abs(y - cy)) * .55 + (abs(x - cx) + abs(y - cy)) * .32
                if size / 2 - 1.1 < r < size / 2 + .1 or r < .8:
                    tex[y, x, :3] = np.array(gate.ANORTH[0]) / 255 * .72
    return carve


def leg(k, m, yaw, hip, knee, foot, thick, material, pad):
    """One of three legs: out and up to the knee, then down to a broad foot. hip, knee, foot are (out, up) in pixels."""
    at = m @ RY(yaw)
    k.beam(at, (0, hip[1], hip[0]), (0, knee[1], knee[0]), thick * .8, 'titan', thick * .2)
    k.box(at @ T(0, knee[1] * PX, knee[0] * PX), (-thick * .7,) * 3, (thick * .7,) * 3, 'basalt')
    k.beam(at, (0, knee[1], knee[0]), (0, thick * .6, foot[0]), thick, material, 0)
    k.box(at @ T(0, 0, foot[0] * PX), (-pad, 0, -pad), (pad, thick * .7, pad), 'basalt')


# ---- the three directions ---------------------------------------------------------------------------------------------------

def tender(seed=11, polishing=False):
    """Waist high. A lantern on three legs, under a wide stone cap."""
    k, m = Sketch(seed), np.eye(4)
    for yaw in (60, 180, 300):
        leg(k, m, yaw, (3, 4.5), (8.5, 7), (9.5, 0), 2, 'pale', 1.8)
    m = T(0, -3 * PX, 0)
    k.box(m, (-4, 6, -4), (4, 8, 4), 'titan_dark')
    k.box(m, (-4.5, 8, -4.5), (4.5, 14, 4.5), 'pale')
    k.box(m, (-3, 8.5, 4), (3, 13.5, 5.2), 'lamp')
    for x in (-4, 3):
        k.box(m, (x, 8, 4.2), (x + 1, 14, 6), 'titan')
    k.box(m, (-6, 14, -6), (6, 16, 6.5), 'basalt')
    k.box(m, (-3.5, 16, -3.5), (3.5, 17.5, 3.5), 'basalt')
    k.box(m, (-1, 17.5, -1), (1, 19.5, 1), 'titan')
    elbow, hand = ((-9, 9, 5), (-9, 14, 9)) if polishing else ((-9, 8, 4), (-8, 11, 10))
    k.beam(m, (-5, 12, 0), elbow, 1.3, 'titan', .4)
    k.beam(m, elbow, hand, 1.3, 'titan', .4)
    pad = m @ T(hand[0] * PX, hand[1] * PX, hand[2] * PX)
    k.box(pad, (-2.5, -1.5, 0), (2.5, 1.5, 1.4), 'frost')
    k.box(pad, (-1.5, -2.5, 0), (1.5, 2.5, 1.4), 'frost')
    k.box(pad, (-.6, -.6, -1), (.6, .6, 1.9), 'titan_dark')
    k.beam(m, (5, 12, 0), (8.5, 9, 3), 1.3, 'titan', .4)
    k.beam(m, (8.5, 9, 3), (7.5, 6.5, 7), 1.3, 'titan', .4)
    k.box(m @ T(7.5 * PX, 6 * PX, 7.5 * PX), (-1.2, -1.2, -1), (1.2, 1.2, 1.2), 'basalt')
    return k


def doorward(seed=23):
    """Three blocks. The guard in the old mural, made as a door: posts for arms, a lintel for shoulders, a slab for a body."""
    k, m = Sketch(seed), np.eye(4)
    for x in (-8, 2):
        k.box(m, (x - .5, 0, -4), (x + 6.5, 3, 5), 'basalt')
        k.box(m, (x, 3, -3), (x + 6, 14, 3), 'dark')
    k.box(m, (-8, 13, -4), (8, 32, 1), 'dark')
    k.box(m, (-7, 8, 1), (7, 32, 4), 'pale', ring_carving(11))
    k.box(m, (-15, 32, -5), (15, 38, 5), 'pale')
    for side in (-1, 1):
        a = 14 * side
        k.box(m, (a - 4.5, 30, -5.6), (a + 4.5, 40, 5.6), 'basalt')
        k.beam(m, (a, 31, 0), (a, 21, 1), 6, 'dark', .5)
        k.beam(m, (a, 21, 1), (a, 17, 7), 6, 'basalt', .5)
        k.box(m @ T(a * PX, 16.5 * PX, 8 * PX), (-3.4, -3.4, -3.4), (3.4, 3.4, 3.4), 'titan')
        k.box(m @ T(25 * side * PX, 16.5 * PX, 8 * PX) @ RZ(45), (-3, -3, -1.2), (3, 3, 1.2), 'frost')
    k.beam(m, (-25, 16.5, 8), (25, 16.5, 8), 2.4, 'titan')
    k.box(m, (-4.5, 38, -4.5), (4.5, 46, 4.5), 'basalt')
    k.box(m, (-3, 39.5, 4), (3, 43.5, 5.2), 'lamp')
    k.box(m, (-7, 46, -5.5), (7, 48, 6), 'pale')
    return k


def ringwright(seed=37):
    """A boss of the Moon, over seven blocks. The Tender grown huge, with the gate ring it cut on its back."""
    k, m = Sketch(seed), np.eye(4)
    for yaw in (60, 180, 300):
        leg(k, m, yaw, (12, 44), (40, 60), (47, 0), 11, 'pale', 10)
        at = m @ RY(yaw)
        k.beam(at, (0, 40, 43), (0, 34, 43.8), 13, 'titan')
    k.box(m, (-20, 38, -20), (20, 46, 20), 'titan_dark')
    k.box(m, (-24, 46, -22), (24, 70, 22), 'pale')
    k.box(m, (-13, 48, 21), (13, 68, 27), 'lamp')
    for x in (-18, 13):
        k.box(m, (x, 46, 21), (x + 5, 70, 31), 'titan')
    k.box(m, (-30, 70, -28), (30, 78, 31), 'basalt')
    k.box(m, (-19, 78, -19), (19, 84, 19), 'basalt')
    centre, radius, parts = 82, 41, 16
    for i in range(parts):
        if i == 2:
            continue                                                             # the stone it never got to set
        at = m @ T(0, centre * PX, -30 * PX) @ RZ(i * 360 / parts + 11.25)
        k.box(at, (-8.6, radius - 6, -5), (8.6, radius + 6, 5), 'pale' if i % 2 else 'pale_low')
        if i in (0, 3, 13):
            k.box(at, (-4, radius - 4, -6.5), (4, radius + 4, 6.5), 'lamp')
    k.box(m, (-9, 46, -34), (9, 62, -20), 'titan_dark')
    k.beam(m, (-26, 60, 4), (-46, 46, 20), 8, 'titan', 2)                        # the cutting arm
    k.box(m @ T(-46 * PX, 46 * PX, 20 * PX), (-6, -6, -6), (6, 6, 6), 'basalt')
    k.beam(m, (-46, 46, 20), (-42, 54, 50), 7, 'titan', 1)
    k.beam(m, (-42, 54, 50), (-41, 56.5, 60), 10, 'basalt')
    k.beam(m, (-41, 56.5, 60), (-40.6, 57.5, 64), 5, 'lamp')
    k.beam(m, (26, 60, 4), (46, 44, 18), 8, 'titan', 2)                          # the arm that carries the missing stone
    k.box(m @ T(46 * PX, 44 * PX, 18 * PX), (-6, -6, -6), (6, 6, 6), 'basalt')
    k.beam(m, (46, 44, 18), (42, 30, 42), 7, 'titan', 1)
    k.box(m @ T(42 * PX, 24 * PX, 46 * PX) @ RZ(-14), (-8.6, -6, -5), (8.6, 6, 5), 'pale_low')
    return k


def player():
    """The stand-in player with the teal mark on the right hand, facing the reader."""
    quads = R.player_quads(R.Body(right=(0, 0, 0)))
    s = .9375
    lo, hi = np.array((-7, 12.6, 1.95)) * s, np.array((-5, 15, 2.1)) * s
    front = np.array([(lo[0], hi[1], hi[2]), (lo[0], lo[1], hi[2]), (hi[0], lo[1], hi[2]), (hi[0], hi[1], hi[2])]) * PX
    quads.append(R.Quad(front, color=np.array([c / 255 for c in gate.TEAL[4]] + [1]), emissive=True))
    look = Sketch(5)
    look.box(S(s), (-4.2, 29.8, -4.2), (4.2, 32.2, 4.2), 'dark')
    look.box(S(s), (-4.2, 26, -4.2), (4.2, 30, 0), 'dark')
    for x in (-2.5, 1.5):
        look.box(S(s), (x, 27, 4), (x + 1, 28, 4.15), 'dark')
    return quads + look.quads


# ---- pictures ---------------------------------------------------------------------------------------------------------------

SKY, LOW, GROUND = (84, 84, 104), (142, 140, 152), (176, 173, 170)


def view(quads, size, blocks_wide, side=False, centre=0.0, floor=.12):
    """A straight-on view without perspective, blocks_wide across; the ground is `floor` of the height from the bottom."""
    w, h = size[0] * 2, size[1] * 2
    half_w, half_h = blocks_wide / 2, blocks_wide / 2 * h / w
    back = np.zeros((h, w, 3), np.float32)
    ground = int(h * (1 - floor))
    for y in range(h):
        t = min(1, y / ground)
        back[y] = np.array(gate.mix(SKY, LOW, t * t)) / 255 if y < ground else np.array(GROUND) / 255 * (1 - .22 * (y - ground) / (h - ground))
    eye_y = half_h * (1 - 2 * floor)
    target = np.array([0, eye_y, centre]) if side else np.array([centre, eye_y, 0])
    cam = R.look_at(target + (np.array([20, 0, 0]) if side else np.array([0, 0, 20])), target)
    proj = R.ortho(half_w, half_h)
    global sun
    sun = SUN['side' if side else 'front'] / np.linalg.norm(SUN['front'])
    img = R.rasterise(quads, proj, cam, (w, h), back)
    black = [R.Quad(q.pos, q.uv, q.tex, q.color, q.emissive) if q.emissive else R.Quad(q.pos, color=np.array([0, 0, 0, 1.0])) for q in quads]
    glow = R.to_image(R.rasterise(black, proj, cam, (w, h), np.zeros((h, w, 3), np.float32)))
    spread = w / blocks_wide * .16
    img = np.clip(img, 0, 1)
    around = 1 - .8 * (np.asarray(glow, np.float32).max(axis=2, keepdims=True) > 8)                  # light falls on what is round a lamp, not on the lamp
    for blur, strength in ((spread, .45), (spread * 3, .5)):
        img = img + np.asarray(glow.filter(ImageFilter.GaussianBlur(blur)), np.float32) / 255 * strength * np.array([1.0, .80, .74], np.float32) * around
    return R.to_image(img).resize(size, Image.LANCZOS)


def moved(quads, x=0.0, z=0.0, yaw=0.0):
    return R.transformed(quads, T(x, 0, z) @ RY(yaw))


def font(size, bold=False):
    for name in (('segoeuib.ttf', 'DejaVuSans-Bold.ttf') if bold else ('segoeui.ttf', 'DejaVuSans.ttf')):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default(size)


PAGE, INK, SOFT, GLOW, LINE = (20, 20, 28), (240, 238, 234), (176, 174, 190), (255, 200, 160), (52, 52, 68)
W, PAD = 1080, 36


def paragraph(d, x, y, label, text, width=W - 2 * PAD):
    """A coloured label and its text, wrapped by measured width. Returns the next y."""
    bold, plain = font(33, True), font(33)
    d.text((x, y), label, font=bold, fill=GLOW)
    indent, words, line = d.textlength(label + ' ', font=bold), text.split(), ''
    for word in words + [None]:
        trial = (line + ' ' + word).strip() if word else None
        if word is None or d.textlength(trial, font=plain) > width - indent:
            d.text((x + indent, y), line, font=plain, fill=INK)
            y, indent, line = y + 43, 0, word
        else:
            line = trial
    return y + 9


DIRECTIONS = [
    dict(name='1. The Tender', tag='1 block, waist high', make=tender, wide=(2.9, 2.9), side_centre=.42, player=(1.02, .95), foot=.12,
         idea='A lantern on three legs that still cleans the old carvings.',
         moves='walk, polish, notice you, slap, fold up. 5 in all.',
         fight='Charges a marked hand. Hit the lamp. In a dust storm your mark goes dark, and it goes back to work.',
         cost='The lowest. {boxes} pieces in the model, one new rule.'),
    dict(name='2. The Doorward', tag='3 blocks', make=doorward, wide=(4.8, 4.8), side_centre=.6, player=(2.1, 1.25), foot=.10,
         idea='The guard from the old mural: a door that stands up, its staff across the way.',
         moves='stand guard, walk, sweep, thrust, block, lift the staff, stagger, fall. 8 in all.',
         fight='Stops every hit from the front. Get behind it, or come in a storm, when it lifts the staff and lets you by.',
         cost='In between. {boxes} pieces. Blocking and holding a doorway are new work.'),
    dict(name='3. The Ringwright', tag='8 blocks, a boss', make=ringwright, wide=(9.6, 9.6), side_centre=.4, player=(4.1, 3.9), foot=.06,
         idea='The machine that cut the Moon\'s gate, still carrying a ring it never finished. The Tenders are its small helpers.',
         moves='wake, walk, stamp, cutting beam, roll the ring, call Tenders, kneel, three staggers, fall. 11 in all.',
         fight='Break the three lamps on its ring. Small Tenders climb up and mend them, and a storm gives them time.',
         cost='The highest by far. {boxes} pieces, a ring that comes off, its own arena, music and two-player tests.'),
]


def main():
    H = 5000
    page = Image.new('RGB', (W, H), PAGE)
    d = ImageDraw.Draw(page)
    d.text((PAD, 24), 'The Tender: three rough directions', font=font(56, True), fill=INK)
    d.text((PAD, 98), 'Shapes and sizes only. Nothing is built.', font=font(33), fill=SOFT)
    line_up = moved(player(), -5.2) + moved(tender().quads, -3.75) + moved(doorward().quads, -1.05) + moved(ringwright().quads, 4.35)
    page.paste(view(line_up, (W, 730), 14.6, centre=1.3, floor=.07), (0, 156))
    d.text((PAD, 172), 'All at one scale', font=font(33, True), fill=INK)
    y = 156 + 730 + 40
    for spec in DIRECTIONS:
        k = spec['make']()
        d.text((PAD, y), spec['name'], font=font(48, True), fill=INK)
        d.text((W - PAD, y + 14), spec['tag'], font=font(33), fill=SOFT, anchor='ra')
        y += 74
        panel, gap = (W - 12) // 2, 12
        px, pz = spec['player']
        height = 620 if spec['foot'] < .1 else 520
        extra = []
        if spec['make'] is ringwright:
            extra = moved(tender(12, True).quads, -3.6, -.75, 35)
        front = view(k.quads + extra + moved(player(), px), (panel, height), spec['wide'][0], centre={.12: .28, .10: .42}.get(spec['foot'], .15), floor=spec['foot'])
        side = view(k.quads + extra + moved(player(), 1.0 if spec['make'] is ringwright else 0, pz + spec['side_centre'], 180), (panel, height), spec['wide'][1] * 1.0,
                    side=True, centre=spec['side_centre'], floor=spec['foot'])
        page.paste(front, (0, y))
        page.paste(side, (panel + gap, y))
        d.text((PAD, y + 10), 'front', font=font(30, True), fill=INK)
        d.text((panel + gap + 24, y + 10), 'side', font=font(30, True), fill=INK)
        y += height + 22
        for label, key in (('Idea', 'idea'), ('Moves', 'moves'), ('Fight', 'fight'), ('Cost', 'cost')):
            y = paragraph(d, PAD, y, label, spec[key].format(boxes=k.boxes))
        print(spec['name'], k.boxes, 'boxes')
        y += 26
        d.line((PAD, y, W - PAD, y), fill=LINE, width=3)
        y += 30
    y = paragraph(d, PAD, y, 'My pick:', 'the Ringwright, as our first own boss. Build the Tender first. The boss needs it as its helper, and it tries out the same '
                  'legs, lamp and storm rule at the lowest cost. Leave the Doorward out: the Moon already has a big guard.')
    page = page.crop((0, 0, W, y + 24))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    page.save(OUT, optimize=True)
    print(os.path.normpath(OUT), page.size)


if __name__ == '__main__':
    main()
