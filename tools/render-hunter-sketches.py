"""Rough design sheet for our first own boss: Pip and his four hunters (docs/progression/mobs.md, "Our first own boss").

Run from the repository root:
    python tools/render-hunter-sketches.py            the sheet, design/mobs/hunter-directions.png
    python tools/render-hunter-sketches.py --walk     the moving picture, design/mobs/wardhound-walk-and-howl.gif

Three directions, each with Pip, the four and a player at one scale, the four signs, and the Pip that has taken them over. Box
models at the game's own density (16 pixels to a block), so sizes and piece counts are true to the drawing. The shapes, colours
and textures are ours: Planet 5's palette (docs/lore/planet-5.md section 5) is written here for the first time. Nothing on
that world has eyes, so its animals are pale, like things that live in caves, and the only colour is blood.

Uses the boxes, the player and the page of render-mob-sketches.py. A sketch is not evidence that anything works in the game
(ADR-0008). Needs numpy and Pillow.
"""
import importlib.util
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'design', 'mobs', 'hunter-directions.png')
OUT_WALK = os.path.join(HERE, '..', 'design', 'mobs', 'wardhound-walk-and-howl.gif')

spec = importlib.util.spec_from_file_location('mob_sketches', os.path.join(HERE, 'render-mob-sketches.py'))
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
R, T, RX, RY, RZ, PX, mix = base.R, base.T, base.RX, base.RY, base.RZ, base.PX, base.gate.mix

# ---- Planet 5's palette, dark to light ----------------------------------------------------------------------------------------

PALE = [(84, 80, 80), (120, 115, 111), (154, 148, 141), (186, 180, 170), (211, 206, 195), (232, 228, 218)]       # hide that never needed a colour
ASH = [(44, 46, 48), (60, 62, 63), (78, 80, 80), (98, 100, 98), (120, 121, 117), (142, 142, 136)]                 # the back, where the weather gets at it
BARK = [(58, 56, 52), (92, 88, 80), (128, 122, 110), (158, 152, 138), (184, 178, 163), (206, 201, 187)]           # the forest's pale trunks
LEAF = [(13, 19, 16), (20, 29, 23), (29, 40, 31), (41, 55, 42), (58, 74, 56), (80, 98, 74)]                       # green that reads as black
SKIN = [(74, 50, 52), (104, 74, 73), (136, 101, 96), (166, 131, 123), (192, 160, 149), (212, 185, 173)]           # mouth, ears, wings
BLOOD = [(74, 10, 14), (112, 16, 20), (154, 26, 26), (196, 42, 34), (226, 72, 54), (244, 118, 88)]
RUST = [(50, 24, 20), (80, 36, 27), (112, 51, 35), (144, 70, 45), (172, 95, 61), (198, 126, 86)]                  # the fence, the collars
BONE = [(142, 132, 114), (172, 162, 142), (199, 190, 170), (220, 212, 194), (236, 230, 216), (247, 244, 235)]
BRASS = [(66, 48, 26), (102, 76, 38), (142, 108, 54), (182, 144, 78), (214, 180, 110), (238, 214, 154)]
ROPE = [(70, 62, 50), (100, 90, 72), (130, 118, 96), (158, 146, 120), (184, 172, 146), (206, 196, 172)]
NIGHT = [(16, 16, 19), (24, 24, 28), (34, 34, 38), (46, 46, 50), (60, 60, 64), (78, 78, 80)]                      # noses, scars
WHITE, SOUND, REDLIGHT, GLINT = (240, 240, 232), (222, 230, 222), (226, 60, 46), (255, 246, 206)

HIDES = {'pale': (PALE, 3, 'fur'), 'pale_low': (PALE, 2, 'fur'), 'white': (PALE, 4, 'fur'), 'ash': (ASH, 3, 'fur'), 'ash_low': (ASH, 2, 'fur'),
         'bark': (BARK, 3, 'bark'), 'bark_low': (BARK, 2, 'bark'), 'leaf': (LEAF, 2, 'leaf'), 'skin': (SKIN, 3, 'plain'), 'skin_low': (SKIN, 1, 'plain'),
         'throat': (SKIN, 3, 'ribs'), 'red': (BLOOD, 3, 'plain'), 'raw': (BLOOD, 2, 'rough'), 'iron': (RUST, 2, 'rough'), 'bone': (BONE, 4, 'plain'), 'brass': (BRASS, 3, 'plain'),
         'rope': (ROPE, 3, 'rough'), 'night': (NIGHT, 1, 'plain'), 'wing': (SKIN, 4, 'wing'), 'petal': (BONE, 5, 'plain'), 'eye': (BRASS, 4, 'eye')}


def hide(material, w, h, rng):
    """One face of a box in one of our hides."""
    if material not in HIDES:
        return stone(material, w, h, rng)
    pal, mid, kind = HIDES[material]
    img = np.ones((h, w, 4), np.float32)
    strand = [rng.choice((-1, 0, 0, 0, 1)) for _ in range(w)]
    for y in range(h):
        for x in range(w):
            i = mid
            if kind == 'fur':                                                    # short strands that hang, lighter above than below
                if rng.random() < .22:
                    strand[x] = rng.choice((-1, 0, 0, 0, 1))
                i += strand[x] + (1 if h > 5 and y < h * .16 else 0) - (1 if h > 5 and y > h * .82 else 0)
            elif kind == 'bark':
                i += (rng.random() < .14) - (rng.random() < .14) - 3 * ((x * 7 + y * 3 + (y // 5) * 5) % 17 < 3 and y % 5 == 2)
            elif kind == 'leaf':
                i += rng.choice((-1, -1, 0, 0, 1, 2 if rng.random() < .3 else 0))
            elif kind == 'ribs':
                i += (1, 1, 0, -2)[y % 4]
            elif kind == 'wing':
                i += (rng.random() < .10) - (rng.random() < .10) - ((x + y // 3) % 9 == 0)
            elif kind == 'eye':
                d = max(abs(x + .5 - w / 2) / (w / 2), abs(y + .5 - h / 2) / (h / 2))
                img[y, x, :3] = np.array(NIGHT[0] if abs(x + .5 - w / 2) < max(.6, w * .12) and d < .8 else BRASS[5 if d < .75 else 4]) / 255
                continue
            else:
                p = .30 if kind == 'rough' else .10
                i += (rng.random() < p) - (rng.random() < p) + (h > 3 and y == 0) - (h > 3 and y == h - 1)
            img[y, x, :3] = np.array(pal[max(0, min(5, i))]) / 255
    return img


stone = base.stone
base.stone = hide


def strands(material, w, h, rng, ragged=.45):
    """A flat panel of long hair or cloth: solid at the top, ragged at the bottom."""
    img = hide(material, w, h, rng)
    for x in range(w):
        img[int(h * (1 - ragged * rng.random())):, x, 3] = 0
        if ragged > .15 and rng.random() < .12:
            img[int(h * .3):, x, 3] = 0
    return img


# ---- light --------------------------------------------------------------------------------------------------------------------

SUN = np.array([-.42, .74, .55]) / np.linalg.norm([-.42, .74, .55])


def grey_day(normal, emissive, night):
    return 1.0 if emissive else .60 + .46 * max(0.0, float(normal @ SUN)) - .10 * max(0.0, float(-normal[1]))


R.shade = grey_day


# ---- a body made of boxes and bones -------------------------------------------------------------------------------------------

def unit(v):
    return v / np.linalg.norm(v)


class Beast(base.Sketch):
    """Boxes in pixels, scaled by s. An animal looks along +z, its right side is -x."""

    def __init__(self, seed, s=1.0):
        super().__init__(seed)
        self.s, self.seed = s, seed

    def at(self, m, x=0, y=0, z=0, rx=0, ry=0, rz=0):
        return m @ T(x * self.s * PX, y * self.s * PX, z * self.s * PX) @ RY(ry) @ RX(rx) @ RZ(rz)

    def box(self, m, lo, hi, material, carve=None):
        self.rng = random.Random(self.seed * 7919 + self.boxes)                  # a piece keeps its texture while it moves
        super().box(m, np.array(lo, float) * self.s, np.array(hi, float) * self.s, material, carve)

    def pos(self, m, p):
        return (m @ np.append(np.array(p, float) * self.s * PX, 1))[:3]

    def bone(self, a, b, wide, deep, material, side, over=0.0):
        """A bar between two places in the world; side is the animal's own left, so that legs do not twist."""
        y = unit(b - a)
        x = unit(side - (side @ y) * y)
        turn = np.eye(4)
        turn[:3, 0], turn[:3, 1], turn[:3, 2], turn[:3, 3] = x, y, np.cross(x, y), a
        self.box(turn, (-wide / 2, -over, -deep / 2), (wide / 2, np.linalg.norm(b - a) / (self.s * PX) + over, deep / 2), material)

    def panel(self, m, corners, material, ragged=.45, tex=None):
        """A flat piece: corners are top left, bottom left, bottom right, top right."""
        self.rng = random.Random(self.seed * 7919 + self.boxes)
        self.boxes += 1
        c = [np.array(p, float) for p in corners]
        w, h = (max(1, int(round(np.linalg.norm(v) * self.s))) for v in (c[3] - c[0], c[1] - c[0]))
        tex = strands(material, w, h, self.rng, ragged) if tex is None else tex
        at, uv = np.array([self.pos(m, p) for p in c]), np.array([(0, 0), (0, 1), (1, 1), (1, 0)], float)
        if np.cross(at[1] - at[0], at[2] - at[0]) @ SUN < 0:                     # both sides of a flat piece catch the light
            at, uv = at[::-1], uv[::-1]
        self.quads.append(R.Quad(at, uv, tex))

    def glow(self, points, colour):
        self.quads.append(R.Quad(np.array(points, float), color=np.array([c / 255 for c in colour] + [1]), emissive=True))


def knee(a, b, l1, l2, bend):
    """Two bones from a to b; where the joint between them is, on the side of bend."""
    d = b - a
    n = np.linalg.norm(d)
    l1, l2 = l1 * max(1, n / (l1 + l2) * 1.001), l2 * max(1, n / (l1 + l2) * 1.001)
    along = (l1 * l1 - l2 * l2 + n * n) / (2 * n)
    y = d / n
    return a + y * along + unit(bend - (bend @ y) * y) * math.sqrt(max(0, l1 * l1 - along * along))


STAND = dict(pitch=0, sink=0, feet=((0, 0), (0, 0), (0, 0), (0, 0)), neck=32, head=8, turn=0, jaw=4, ears=0, tail=(62, 20), tilt=0)


def four_legs(k, m, c, pose, coat='pale', dark='ash', paw='ash_low'):
    """The part all hounds share. c holds the sizes. Returns the torso's frame and the head's."""
    H, L, W, D = c['height'], c['length'], c['wide'], c['deep']
    back, thick = c.get('hip', H), c.get('leg', 4.2)
    torso = k.at(m, 0, back - pose['sink'], -L / 2, rx=-pose['pitch'] - math.degrees(math.atan2(H - back, L)))
    k.box(torso, (-W / 2, -D, L * .46), (W / 2, 1, L + 4), coat)
    k.box(torso, (-W * .36, -D * c.get('waist', .56), 2), (W * .36, .4, L * .5), coat)
    k.box(torso, (-W * .43, -D * .72, -5), (W * .43, .6, 5), coat)
    k.box(torso, (-W * .30, .2, -3), (W * .30, 2.2, L + 2), dark)
    side, ahead = m[:3, 0], m[:3, 2]
    for i, (x, fore) in enumerate(((1, True), (-1, True), (1, False), (-1, False))):
        dz, dy = pose['feet'][i]
        x *= W / 2 - thick * (.15 if fore else .35)
        top = k.pos(torso, (x, -D * .42, L if fore else 0))
        foot = k.pos(m, (x * 1.06, 1.2 + dy, (L / 2 + 1 if fore else -L / 2 - c.get('stance', 2)) + dz))
        reach = k.s * PX
        if fore:
            mid = knee(top, foot, H * c.get('fore', .37) * reach, H * .42 * reach, -ahead)
            k.bone(top, mid, thick * 1.15, thick * 1.5, coat, side, 1)
            k.bone(mid, foot, thick * .78, thick * .82, coat, side, .6)
        else:
            hock = foot + (m[:3, 1] * back * .27 - ahead * back * .13) * reach
            mid = knee(top, hock, back * .40 * reach, back * .36 * reach, ahead)
            k.bone(top, mid, thick * 1.2, thick * 1.9, coat, side, 1)
            k.bone(mid, hock, thick * .8, thick * .95, coat, side, .5)
            k.bone(hock, foot, thick * .68, thick * .7, coat, side, .5)
        at = np.eye(4)
        at[:3, :3], at[:3, 3] = m[:3, :3], foot
        k.box(at, (-thick * .62, -1.2, -thick * .5), (thick * .62, thick * .42, thick * 1.05), paw)
    tail = k.at(torso, 0, -1, -4, rx=pose['tail'][0], ry=180)
    long = c.get('tail', 12)
    k.box(tail, (-1.3, -1.3, 0), (1.3, 1.3, long * .55), dark)
    tail = k.at(tail, 0, 0, long * .5, rx=pose['tail'][1])
    k.box(tail, (-1, -1, 0), (1, 1, long * .6), coat)
    n = c.get('neck', 10)
    neck = k.at(torso, 0, -D * .22, L + 2, rx=pose['pitch'] + math.degrees(math.atan2(H - back, L)) - pose['neck'], ry=pose['turn'] * .4)
    nw = c.get('neck_wide', W * .55)
    k.box(neck, (-nw / 2, -nw * .55, -2), (nw / 2, nw * .5, n + 2), coat)
    p = k.pos(neck, (0, 0, n))
    head = np.eye(4)
    head[:3, :3], head[:3, 3] = m[:3, :3], p
    return torso, neck, head @ RY(pose['turn']) @ RX(pose['head']) @ RZ(pose['tilt'])


def face(k, h, pose, size=1.0, eyes='none', ears='fold', coat='pale', muzzle='white', old=False):
    """Pip's face: a long blunt muzzle, a smooth brow with nothing under it, and ears that fold like a pup's."""
    z = size
    k.box(h, (-4.6 * z, -3.6 * z, -3 * z), (4.6 * z, 4.6 * z, 6 * z), coat)
    k.box(h, (-4 * z, 1.6 * z, 1 * z), (4 * z, 5.4 * z, 7.4 * z), 'bone')                                   # the brow plate
    k.box(h, (-3 * z, -1.6 * z, 6 * z), (3 * z, 2.6 * z, 14 * z), muzzle)
    k.box(h, (-1.7 * z, .9 * z, 13.4 * z), (1.7 * z, 3 * z, 15 * z), 'night')
    jaw = k.at(h, 0, -1.8 * z, 3 * z, rx=pose['jaw'])
    k.box(jaw, (-2.5 * z, -1.9 * z, 0), (2.5 * z, 0, 10 * z), muzzle)
    if pose['jaw'] > 12:
        k.box(jaw, (-1.8 * z, 0, 2 * z), (1.8 * z, .7 * z, 8.6 * z), 'skin')
    for x in (-1, 1):
        if eyes == 'scar':
            k.box(k.at(h, x * 4.05 * z, 3.2 * z, 4.6 * z, rx=0, rz=0), (-.35 * z, -.45 * z, -1.9 * z), (.35 * z, .45 * z, 1.9 * z), 'night')
            k.box(k.at(h, x * 2.4 * z, 3.2 * z, 7.35 * z, rz=x * 14), (-1.1 * z, -.4 * z, -.3 * z), (1.1 * z, .4 * z, .3 * z), 'night')
        elif eyes == 'open':
            k.box(h, (x * 2.6 * z - 1.5 * z, 2 * z, 7.2 * z), (x * 2.6 * z + 1.5 * z, 4.8 * z, 7.9 * z), 'eye')
            k.box(h, (x * 4.2 * z - .4 * z, 2 * z, 2.8 * z), (x * 4.2 * z + .4 * z, 4.8 * z, 6 * z), 'eye')
        lift = pose['ears'] if isinstance(pose['ears'], (int, float)) else pose['ears'][(x + 1) // 2]
        if ears == 'fold':
            e = k.at(h, x * 3.6 * z, 4.4 * z, -.5 * z, rz=-x * (52 - lift))
            k.box(e, (-1.7 * z, 0, -1.6 * z), (1.7 * z, 4 * z, 1 * z), coat)
            f = k.at(e, 0, 4 * z, 0, rz=-x * max(0, 112 - lift * 1.6))
            k.box(f, (-1.5 * z, -.4 * z, -1.4 * z), (1.5 * z, 5 * z, .6 * z), 'ash' if old else 'ash_low')


def collar(k, neck, n, wide, tag=False):
    w = wide / 2 + 1
    k.box(neck, (-w, -w * 1.08, n), (w, w * .98, n + 2.6), 'iron')
    if tag:
        k.box(k.at(neck, 0, -w * 1.05, n + 1.3), (-2.2, -5, -.5), (2.2, 0, .5), 'brass')


# ---- the four tokens of direction 3, hung from a point --------------------------------------------------------------------------

def bell(k, m, z=1.0, swing=0):
    b = k.at(m, 0, 0, 0, rx=0, rz=swing)
    k.box(b, (-.7 * z, -2 * z, -.7 * z), (.7 * z, 0, .7 * z), 'iron')
    k.box(b, (-2.2 * z, -6 * z, -2.2 * z), (2.2 * z, -2 * z, 2.2 * z), 'brass')
    k.box(b, (-3 * z, -7.4 * z, -3 * z), (3 * z, -6 * z, 3 * z), 'brass')
    k.box(b, (-.8 * z, -8.6 * z, -.8 * z), (.8 * z, -7.2 * z, .8 * z), 'night')


def ribbons(k, m, z=1.0, up=0.0):
    """White strips that hang when nothing moves and stand out when something does (up: 0 to 1)."""
    k.box(m, (-1.6 * z, -1.4 * z, -1.4 * z), (1.6 * z, 1.4 * z, 1.4 * z), 'iron')
    for i, (yaw, long) in enumerate(((-90, 12), (-40, 14), (0, 15), (40, 14), (90, 12))):
        s = k.at(m, 0, 0, 0, ry=yaw, rx=0)
        a = math.radians(-90 + up * (70 + 26 * (i % 3)))
        n, v = long * z, np.array((0, math.sin(a), math.cos(a) if up else 0))
        o = np.array((0, 0, .5 * i))
        k.panel(s, (o + (-1.3 * z, 0, 0), o + (-1.3 * z, 0, 0) + v * n, o + (1.3 * z, 0, 0) + v * n, o + (1.3 * z, 0, 0)), 'petal', .15)


def rag(k, m, z=1.0):
    k.box(m, (-1.8 * z, -1.6 * z, -1.4 * z), (1.8 * z, 1 * z, 1.4 * z), 'red')
    k.panel(k.at(m, 0, 0, .8 * z, rz=9), ((-3 * z, 0, 0), (-3.6 * z, -10 * z, 0), (1.4 * z, -10 * z, 0), (1 * z, 0, 0)), 'red', .4)
    k.panel(k.at(m, 0, 0, -.4 * z, rz=-12), ((-1 * z, 0, 0), (-1 * z, -8 * z, 0), (3.4 * z, -8 * z, 0), (2.6 * z, 0, 0)), 'red', .4)


def glass(k, m, z=1.0):
    k.box(m, (-3.4 * z, -7.4 * z, -.7 * z), (3.4 * z, -.6 * z, .7 * z), 'iron')
    k.box(m, (-2.5 * z, -6.5 * z, .5 * z), (2.5 * z, -1.5 * z, 1 * z), 'frost')
    k.box(m, (-.8 * z, -1 * z, -.8 * z), (.8 * z, .8 * z, .8 * z), 'iron')


def rope(k, a, b, sag, parts=9, thick=1.1):
    """A lead between two places in the world, hanging by sag blocks."""
    pts = [a + (b - a) * t - np.array((0, sag * 4 * t * (1 - t), 0)) for t in np.linspace(0, 1, parts + 1)]
    side = unit(np.cross(b - a, (0, 1, 0)) + 1e-6)
    boxes = k.boxes
    for p, q in zip(pts, pts[1:]):
        p, q = p.copy(), q.copy()
        p[1], q[1] = max(p[1], .04), max(q[1], .04)
        k.bone(p, q, thick, thick, 'rope', side, .2)
    k.boxes = boxes                                                              # the game draws a lead as one strip, as it does today


# ---- the hunters ----------------------------------------------------------------------------------------------------------------

WARDHOUND = dict(height=23, hip=20, length=23, wide=13, deep=11, leg=3.9, neck=8, neck_wide=8, tail=14, waist=.46)


def wardhound(k, m, pose=None, kin=False, swell=0.0):
    """Hearing. Low and broad, with a ribbed throat that fills like a frog's before it howls."""
    pose = {**STAND, 'neck': 14, 'head': 6, **(pose or {})}
    torso, neck, head = four_legs(k, m, WARDHOUND, pose)
    if kin:
        face(k, head, pose, 1.0)
        collar(k, neck, 0, 9)
    else:
        z = 1.12
        k.box(head, (-6 * z, -3 * z, -3 * z), (6 * z, 4 * z, 6 * z), 'pale')
        k.box(head, (-4.4 * z, -1.4 * z, 6 * z), (4.4 * z, 3 * z, 12 * z), 'white')
        k.box(head, (-2 * z, 1.4 * z, 11.6 * z), (2 * z, 3.2 * z, 12.6 * z), 'night')
        jaw = k.at(head, 0, -1.6 * z, 2 * z, rx=pose['jaw'])
        k.box(jaw, (-4.8 * z, -2.4 * z, 0), (4.8 * z, 0, 9.4 * z), 'white')
        if pose['jaw'] > 12:
            k.box(jaw, (-3.6 * z, 0, 1), (3.6 * z, .8, 8.4 * z), 'skin')
        for x in (-1, 1):                                                        # ears like cupped hands
            e = k.at(head, x * 5 * z, 3 * z, -1 * z, rz=-x * (46 - pose['ears'] * .5), rx=-8)
            k.box(e, (-3.2 * z, 0, -1.4 * z), (3.2 * z, 8 * z, .4 * z), 'ash')
            k.box(e, (-2.2 * z, .8 * z, .4 * z), (2.2 * z, 7 * z, .9 * z), 'skin')
    w, d = 4 + 3.4 * swell, 4 + 7 * swell
    t = k.at(neck, 0, -4 - d * .5, 3.4)
    k.box(t, (-w, -d * .62, -4 - swell), (w, d * .62, 4.6 + swell * 2), 'throat')
    return dict(torso=torso, neck=neck, head=head, throat=k.pos(t, (0, 0, 4)))


def crown(k, m, wide, dead=False):
    """What makes a Stilt look like a tree from below."""
    k.box(m, (-wide, 0, -wide * 1.1), (wide, 9, wide * .95), 'leaf')
    k.box(k.at(m, 3, 8, -3, ry=18), (-wide * .72, 0, -wide * .8), (wide * .66, 9, wide * .7), 'leaf')
    k.box(k.at(m, -wide * .7, -4, -wide * .6, ry=9), (-7, 0, -7), (8, 8, 8), 'leaf')
    for x, z, a in ((-wide * .7, wide * .5, 26), (wide * .8, -wide * .5, -30)):
        k.box(k.at(m, x, 5, z, rz=a), (-.9, 0, -.9), (.9, 18 if dead else 13, .9), 'bark_low')


def stilt(k, m, kin=False, lift=0.0, reach=0.0, hair=0.0):
    """Movement. A small body on four legs like tree trunks, and hair that feels the air."""
    hip = 84
    for x, z in ((-1, 1), (1, 1), (-1, -1), (1, -1)):
        up = lift * 34 if (x, z) == (1, 1) else 0
        a, foot = k.pos(m, (x * 8, hip, z * 12)), k.pos(m, (x * 11, 2 + up, z * 17 + up * .7))
        mid = knee(a, foot, 41.5 * PX * k.s, 42.5 * PX * k.s, m[:3, 0] * x * .5 + m[:3, 2] * z)
        k.bone(a, mid, 6.4, 6.4, 'bark', m[:3, 0], 1.5)
        k.bone(mid, foot, 7.6, 7.6, 'bark', m[:3, 0], 1.5)
        at = np.eye(4)
        at[:3, :3], at[:3, 3] = m[:3, :3], foot
        k.box(at, (-6, -2, -4), (6, 2.4, 7), 'bark_low')
    k.box(m, (-9, hip - 7, -16), (9, hip + 6, 17), 'pale')
    crown(k, k.at(m, 0, hip + 5, -2), 17, dead=not kin)
    for x, z in ((-8.6, -10), (8.6, -10), (-8.6, 4), (8.6, 4)):                  # the hair it feels with
        o, v = np.array((x, hip - 5, z)), (np.array((np.sign(x) * hair, -1 + hair * .75, 0)))
        n = 24 * unit(v)
        k.panel(m, (o, o + n, o + n + (0, 0, 9), o + (0, 0, 9)), 'white', .5)
    a = k.pos(m, (0, hip + 1, 16))
    b = k.pos(m, (0, hip - 2 - 16 * reach, 30 + 4 * reach))
    c = k.pos(m, (0, hip - 14 - 36 * reach, 38 + 2 * reach))
    k.bone(a, b, 5.4, 5.4, 'pale', m[:3, 0], 2)
    k.bone(b, c, 4.8, 4.8, 'pale', m[:3, 0], 1.5)
    head = np.eye(4)
    head[:3, :3], head[:3, 3] = m[:3, :3], c
    head = head @ RX(34)
    if kin:
        face(k, head, {**STAND, 'ears': 4}, 1.3)
        neck = np.eye(4)
        neck[:3, 1], neck[:3, 3] = unit(c - b), b
        neck[:3, 0], neck[:3, 2] = m[:3, 0], np.cross(m[:3, 0], neck[:3, 1])
        k.box(neck, (-3.8, 7, -3.8), (3.8, 9.6, 3.8), 'iron')
    else:                                                                        # a blind head like a worn root
        k.box(head, (-4, -4, -3), (4, 4, 9), 'pale')
        k.box(head, (-3, -2.6, 9), (3, 2.4, 13), 'white')
        for x in (-3, 3):
            k.panel(head, ((x, -3, 2), (x * 1.4, -14, 4), (x * 1.4, -14, 11), (x, -3, 10)), 'white', .5)
    return dict(head=head, neck=(b + c) / 2, foot=k.pos(m, (13, 0, 30)), body=k.pos(m, (0, hip, 0)))


GAUNT = dict(height=36, hip=26, length=22, wide=9, deep=13, leg=3.4, neck=16, neck_wide=5, tail=15, stance=3)


def gaunt(k, m, pose=None, kin=False, flare=0.0):
    """Blood. Thin, high in front and low behind, and most of its head is nose."""
    pose = {**STAND, 'neck': 6, 'head': 26, 'tail': (76, 6), **(pose or {})}
    torso, neck, head = four_legs(k, m, GAUNT, pose, 'pale', 'ash_low')
    for z in (12, 16, 20):                                                       # its ribs
        k.box(torso, (-5.1, -11, z), (5.1, -2, z + 1.6), 'white')
    if kin:
        face(k, head, pose, .92)
        collar(k, neck, 5, 5)
        nose = k.pos(head, (0, 1.8, 14))
    else:
        k.box(head, (-3, -3, -3), (3, 3, 6), 'pale')
        k.box(head, (-2.2, -2, 6), (2.2, 1.8, 17), 'white')
        k.box(head, (-2.8 - flare, -1.6 - flare * .5, 16), (2.8 + flare, 2.4 + flare, 19.4), 'raw' if flare else 'skin_low')
        k.box(k.at(head, 0, -2.4, 3, rx=pose['jaw']), (-1.7, -1.2, 0), (1.7, 0, 12), 'white')
        for x in (-1, 1):
            k.box(k.at(head, x * 2.6, 2, -2, rz=-x * 70, rx=-20), (-1, 0, -1), (1, 5, .4), 'ash')
        nose = k.pos(head, (0, .4, 19.6))
    return dict(torso=torso, neck=neck, head=head, nose=nose)


def kite(k, m, kin=False, beat=0.0):
    """Sight. The only one with eyes. Glides on skin stretched between its legs, pale underneath."""
    k.box(m, (-5, -4, -12), (5, 3, 13), 'pale')
    k.box(m, (-3.6, 2.4, -11), (3.6, 4, 11), 'ash')
    if kin:
        head = k.at(m, 0, 1, 16, rx=46)
        k.box(m, (-2.8, -2.6, 11), (2.8, 2.2, 18), 'pale')
        k.box(m, (-3.8, -3.6, 13), (3.8, 3.2, 15.4), 'iron')
        face(k, k.at(head, 0, 0, 3), {**STAND, 'ears': 26}, .95, eyes='open')
    else:                                                                        # a flat head as wide as its eyes
        head = k.at(m, 0, 0, 13, rx=10)
        k.box(head, (-7, -2.4, 0), (7, 2.4, 9), 'pale')
        k.box(head, (-4, -1.8, 9), (4, 1.4, 13), 'white')
        for x in (-1, 1):
            k.box(head, (x * 6.4 - 1.8, -1.8, 4), (x * 6.4 + 1.8, 2.9, 9.4), 'eye')
    for x in (-1, 1):
        w = k.at(m, x * 4, 1, 0, rz=x * (9 + beat))
        span = 56 if not kin else 46
        shoulder, wrist, tip, hip = (0, 0, 10), (x * span * .5, 1.5, 15 if not kin else 20), (x * span, 0, -4 if not kin else 6), (x * 2, 0, -12)
        heel = (x * span * .34, 0, -26) if kin else (x * span * .42, 0, -18)
        world = [k.pos(w, p) for p in (shoulder, wrist, tip, hip, heel)]
        up = w[:3, 1]
        k.bone(world[0], world[1], 2.6, 3, 'pale', up, .6)
        k.bone(world[1], world[2], 2, 2.2, 'pale', up, .4)
        k.bone(world[1], world[4], 1.2, 1.4, 'pale_low', up, 0)
        k.panel(w, (shoulder, hip, heel, wrist), 'wing', .0)
        k.panel(w, (wrist, heel, (x * span * .74, 0, -15 if not kin else -8), tip), 'wing', .12)
        if kin:
            k.bone(world[3], world[4], 3, 3, 'pale', up, .5)
            for paw in (world[2], world[4]):
                at = np.eye(4)
                at[:3, :3], at[:3, 3] = w[:3, :3], paw
                k.box(at, (-2, -1, -1.6), (2, 1.2, 3), 'ash_low')
    t = k.at(m, 0, 0, -12, ry=180, rx=-4)
    k.box(t, (-1.2, -1, 0), (1.2, 1, 22 if kin else 30), 'ash')
    k.panel(t, ((-6, 0, 14), (-2, 0, 32), (2, 0, 32), (6, 0, 14)), 'wing', .1)
    return dict(head=head, neck=k.pos(m, (0, -4, 14)), body=k.pos(m, (0, -3, 0)))


LITTER = dict(height=30, hip=27, length=26, wide=12, deep=13, leg=4.2, neck=12, neck_wide=6.6, tail=18)


def litter(k, m, sense, pose=None, on=0.0):
    """Direction 2: one body, four heads. sense: ears, hair, nose, eyes; on: how far the sign is shown."""
    pose = {**STAND, 'neck': 34, 'head': 8, **(pose or {})}
    torso, neck, head = four_legs(k, m, LITTER, pose)
    family(k, torso, neck, head, pose, {sense: max(on, .01)}, LITTER['length'], sense != 'eyes')
    collar(k, neck, 3, 6.6, tag=True)
    return dict(torso=torso, neck=neck, head=head, nose=k.pos(head, (0, 1.6, 15 + (4 if sense == 'nose' else 0))))


def family(k, torso, neck, head, pose, on, length, blind=True, z=1.0, scars=False):
    """The senses a body of the litter can carry. on: sense to how far it is shown."""
    face(k, head, {**pose, 'jaw': pose['jaw'] + 10 * on.get('nose', 0)}, z, eyes='scar' if scars else 'none', ears='none' if 'ears' in on else 'fold')
    if 'ears' in on:                                                             # as tall as its neck is long
        for x in (-1, 1):
            e = k.at(head, x * 3.6 * z, 4 * z, 0, rz=-x * (74 - 40 * on['ears']), rx=-14)
            k.box(e, (-2.6 * z, 0, -.8 * z), (2.6 * z, 5 * z, .8 * z), 'pale')
            k.box(e, (-4.6 * z, 5 * z, -.8 * z), (4.6 * z, 15 * z, .6 * z), 'ash')
            k.box(e, (-3.4 * z, 4 * z, .4 * z), (3.4 * z, 13.6 * z, 1.1 * z), 'skin')
    if 'hair' in on:
        up = on['hair']
        for x in (-1, 1):
            v = unit(np.array((x * (1.1 - up * .5), -1 + 2 * up, 0))) * 13 * z
            for o, m, n in (((x * 3, 1, 2), torso, length), ((x * 2.4 * z, 2 * z, 0), neck, 12 * z)):
                o = np.array(o, float)
                k.panel(m, (o, o + v, o + v + (0, 0, n), o + (0, 0, n)), 'petal', .6)
            w = unit(np.array((x * 1.0, -.7 + up * 1.2, .2))) * 11 * z
            o = np.array((x * 2.8 * z, 0, 8 * z))
            k.panel(head, (o, o + w, o + w + (0, 0, 5 * z), o + (0, 0, 5 * z)), 'petal', .6)
    if 'nose' in on:
        f = on['nose']
        k.box(head, (-2.6 * z, -1.2 * z, 13 * z), (2.6 * z, 2.6 * z, 18 * z), 'skin')
        k.box(head, ((-3 - f) * z, (-1.4 - f * .4) * z, 17.6 * z), ((3 + f) * z, (3 + f) * z, 20 * z), 'raw' if f > .3 else 'skin_low')
        for x in (-1, 1):
            k.box(head, ((x * 1.7 - .8) * z, .2 * z, 19.7 * z), ((x * 1.7 + .8) * z, 2.2 * z, 20.3 * z), 'night')
        for x in (-1, 1):
            k.box(k.at(head, x * 3 * z, 0, 9 * z, ry=x * (10 + 26 * f)), (-.7 * z, -1.4 * z, 0), (.7 * z, 2.2 * z, 8 * z), 'raw' if f > .3 else 'skin')
    if 'eyes' in on:
        s = 1 + .25 * on['eyes']
        for x in (-1, 1):
            k.box(head, ((x * 3.4 - 2.6 * s) * z, 1.4 * z, 6.6 * z), ((x * 3.4 + 2.6 * s) * z, (1.4 + 5 * s) * z, 8.4 * z), 'eye')


# ---- Pip ------------------------------------------------------------------------------------------------------------------------

PIP = dict(height=30, hip=27, length=31, wide=17, deep=17, leg=6, neck=12, neck_wide=10, tail=24, stance=3)
SIT = dict(pitch=34, sink=15, feet=((-6, 0), (-6, 0), (9, 0), (9, 0)), neck=54, head=6, tail=(24, 10))


def pip(k, m, pose=None, wild=False, on=None, swell=0.0, garden=True):
    """The Devourer. A very old dog, four blocks at the shoulder, with moss and white flowers on a back that has not moved for a long time."""
    pose = {**STAND, 'neck': 30, 'head': 10, 'ears': (30, 0), **(pose or {})}
    coat, hair = ('ash', 'leaf') if wild else ('pale', 'white')
    torso, neck, head = four_legs(k, m, PIP, pose, coat, 'leaf' if wild else 'ash')
    L = PIP['length']
    for x in (-1, 1):                                                            # the long coat of an old dog
        for z0, z1, y in ((L * .5, L + 3, -12), (4, L * .5, -9), (-4, 5, -11)):
            o = x * (8.8 if z0 > 4 else 7.4)
            k.panel(torso, ((o, -3, z0), (o * 1.05, y - 9, z0), (o * 1.05, y - 9, z1), (o, -3, z1)), hair, .55)
        k.panel(neck, ((x * 5.2, 3, 0), (x * 6, -11, 0), (x * 6, -11, 12), (x * 5.2, 3, 12)), hair, .5)
    k.panel(torso, ((-7, -2, L + 4.3), (-7, -21, L + 4.6), (7, -21, L + 4.6), (7, -2, L + 4.3)), hair, .5)
    if garden:
        k.box(torso, (-6.4, 1.6, L * .34), (6, 3.4, L * .92), 'leaf')
        k.box(torso, (-4, 1.8, 1), (5.4, 3.0, L * .3), 'leaf')
        for x, z in ((-4, L * .5), (2, L * .64), (4.4, L * .42), (-1, L * .82), (0, 5)):
            k.box(torso, (x - .8, 3, z - .8), (x + .8, 4.8, z + .8), 'petal')
    if on:
        family(k, torso, neck, head, pose, on, L, z=1.12, scars='eyes' not in on)
    else:
        face(k, head, pose, 1.12, eyes='scar', coat=coat, muzzle='pale' if wild else 'white', old=True)
    collar(k, neck, 4, 10, tag=True)
    if swell:
        d = 5 + 6 * swell
        k.box(k.at(neck, 0, -5.6 - d * .5, 9), (-5 - 2 * swell, -d * .6, -4), (5 + 2 * swell, d * .6, 5), 'throat')
    return dict(torso=torso, neck=neck, head=head, mouth=k.pos(head, (0, -1.8, 11)), nose=k.pos(head, (0, 2, 17)), ring=k.pos(neck, (0, -7, 5.4)))


# ---- signs in the world -----------------------------------------------------------------------------------------------------------

def ring(k, centre, radius, thick, colour=SOUND, gaps=0, axis=None):
    """A flat ring on the ground, or standing across axis. gaps: how many of every five pieces are left out."""
    n, c = 40, np.array(centre, float)
    if axis is None:
        u, v = np.array((1.0, 0, 0)), np.array((0, 0, 1.0))
    else:
        u = unit(np.cross((0, 1, 0), axis))
        v = np.cross(axis, u)
    for i in range(n):
        if i % 5 < gaps:
            continue
        a, b = 2 * math.pi * i / n, 2 * math.pi * (i + 1.02) / n
        k.glow([c + (u * math.cos(t) + v * math.sin(t)) * r for t, r in ((a, radius), (a, radius - thick), (b, radius - thick), (b, radius))], colour)


def petals(k, centre, wide, high, count, seed=3):
    """White petals that hang in the air: something has felt you move."""
    rng = random.Random(seed)
    for _ in range(count):
        p = np.array(centre) + (rng.uniform(-wide, wide), rng.uniform(.1, high), rng.uniform(-wide, wide) * .6)
        m = np.eye(4)
        m[:3, 3] = p
        base.Sketch.box(k, m @ RY(rng.uniform(0, 90)) @ RX(rng.uniform(-40, 40)), (-1, -.3, -.8), (1, .3, .8), 'petal')


def thread(k, a, b, sag=.25):
    """The red line from what bleeds to what smells it."""
    pts = [a + (b - a) * t - np.array((0, sag * 4 * t * (1 - t), 0)) for t in np.linspace(0, 1, 15)]
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        for up in np.array((0, .036, 0)), np.array((.036, 0, 0)):
            k.glow([p + up, p - up, q - up, q + up], REDLIGHT)
        if i % 4 == 2:
            d = np.array((.045, 0, 0))
            k.glow([p - d, p - d - (0, .20, 0), p + d - (0, .20, 0), p + d], REDLIGHT)


def star(k, p, size, colour=GLINT):
    """A glint: a thin cross that faces the reader."""
    p = np.array(p, float) + (0, 0, .4)
    for a, b in (((1, 0, 0), (0, 1, 0)), ((0, 1, 0), (1, 0, 0)), ((.42, .42, 0), (.42, -.42, 0)), ((.42, -.42, 0), (.42, .42, 0))):
        a, b = np.array(a, float) * size, unit(np.array(b, float)) * size * .09
        k.glow([p - a, p + b, p + a, p - b], colour)


def shadow(k, x, z, wide, deep, winged=True):
    """A dark shape on the ground, before the thing that casts it."""
    k0 = (13, 17, 15)
    shape = [(-1, .1), (-.45, -.45), (0, -.2), (.45, -.45), (1, .1), (.4, .22), (0, .9), (-.4, .22)] if winged else \
        [(math.cos(t), math.sin(t)) for t in np.linspace(0, 2 * math.pi, 17)[:-1]]
    n = len(shape)
    for i in range(n):
        a, b = shape[i], shape[(i + 1) % n]
        k.quads.append(R.Quad(np.array([(x, .02, z), (x, .02, z), (x + a[0] * wide, .02, z + a[1] * deep), (x + b[0] * wide, .02, z + b[1] * deep)]),
                              color=np.array([c / 255 for c in k0] + [1]), emissive=True))


# ---- pictures -----------------------------------------------------------------------------------------------------------------------

HIGH, MIST, NEAR = (28, 35, 34), (104, 114, 109), (34, 41, 35)
PITCH = 9.0


class Wrapped:
    """Draws rectangles, and draws them again one width away when the picture has to go round."""

    def __init__(self, pic, width):
        self.d, self.width = ImageDraw.Draw(pic), width

    def rectangle(self, box, fill):
        for dx in (0, -self.width, self.width) if self.width else (0,):
            self.d.rectangle((box[0] + dx, box[1], box[2] + dx, box[3]), fill=fill)


def forest(size, floor, scale, seed, loop=False):
    """Black trees with pale trunks in grey mist, a rusted post far off, white flowers. floor: where the ground meets the mist. loop: its two ends meet."""
    w, h = size
    rng, horizon = random.Random(seed), int(h * (1 - floor))
    img = np.zeros((h, w, 3), np.float32)
    for y in range(h):
        if y < horizon:
            img[y] = np.array(mix(HIGH, MIST, (y / horizon) ** 1.7))
        else:
            img[y] = np.array(mix(MIST, NEAR, min(1, ((y - horizon) / max(1, h - horizon)) ** .55 * 1.05)))
    pic = Image.fromarray(img.astype(np.uint8))
    d = Wrapped(pic, w if loop else 0)
    px = scale * PX
    for far in (.70, .40):
        for _ in range(int(w / scale / (1.7 if far > .5 else 3.0)) + 1):
            x, t = rng.uniform(-.02, 1.02) * w, (rng.uniform(3, 7) if far > .5 else rng.uniform(6, 11)) * px
            trunk, leaves = mix(BARK[2], MIST, far), mix(LEAF[1], MIST, far * .86)
            top = rng.uniform(-.1, .34) * horizon
            d.rectangle((x, top, x + t, horizon + rng.uniform(0, .02) * h), fill=trunk)
            for _ in range(4):
                a, b, y = rng.uniform(1.0, 2.4) * scale, rng.uniform(.5, 1.2) * scale, top + rng.uniform(-.8, 1.4) * scale
                x0 = x + t / 2 + rng.uniform(-.7, .7) * scale
                d.rectangle((x0 - a / 2, y - b, x0 + a / 2, y), fill=leaves)
        if far > .5:
            x = rng.choice((.17, .84)) * w                                       # one post of the fence round the world
            for i in range(24):
                t = (1.05 - i * .035) * .42 * scale
                d.rectangle((x - t / 2, horizon * (1 - (i + 1) / 24 * .97), x + t / 2, horizon * (1 - i / 24 * .97)), fill=mix(RUST[3], MIST, .52))
    pic = pic.filter(ImageFilter.GaussianBlur(max(.6, scale * .012)))
    d = Wrapped(pic, w if loop else 0)
    for _ in range(int(w * (h - horizon) / (px * px) / 26)):
        x, y = rng.uniform(0, w), horizon + (h - horizon) * rng.uniform(.12, 1) ** .8
        c = LEAF[3] if rng.random() < .55 else LEAF[4] if rng.random() < .7 else BARK[2]
        d.rectangle((x, y - px * rng.uniform(1, 3), x + px * .8, y), fill=c)
    for _ in range(int(w / scale * 1.6)):
        x, y = rng.uniform(0, w), horizon + (h - horizon) * rng.uniform(.25, 1)
        d.rectangle((x, y - px * 2, x + px * 1.6, y - px * .4), fill=BONE[4])
    return np.asarray(pic, np.float32) / 255


def picture(quads, size, blocks_wide, centre=(0.0, 0.0), floor=.2, seed=1, yaw=0.0, back=None, supersample=2):
    """No perspective, seen from a little above, so every size is true. centre: x of the middle, and the height of the bottom edge."""
    w, h = size[0] * supersample, size[1] * supersample
    scale = w / blocks_wide
    half_w, half_h = blocks_wide / 2, h / scale / 2
    back = forest((w, h), floor, scale, seed) if back is None else back
    a, b = math.radians(PITCH), math.radians(yaw)
    ahead = np.array((math.sin(b) * math.cos(a), math.sin(a), math.cos(b) * math.cos(a)))
    drop = 1 / math.cos(a)
    target = np.array((centre[0], (centre[1] + half_h) * drop, 0))
    cam, proj = R.look_at(target + ahead * 40, target), R.ortho(half_w, half_h)
    img = np.clip(R.rasterise(quads, proj, cam, (w, h), back), 0, 1)
    lamps = [q for q in quads if q.emissive and q.color is not None and max(q.color[:3]) > .4]
    if lamps:
        black = [q if any(q is x for x in lamps) else R.Quad(q.pos, q.uv, q.tex, np.array([0, 0, 0, 1.0]) if q.tex is None else None) for q in quads]
        keep, R.shade = R.shade, lambda n, e, night: 1.0 if e else 0.0
        glow = R.to_image(R.rasterise(black, proj, cam, (w, h), np.zeros((h, w, 3), np.float32)))
        R.shade = keep
        img = img + np.asarray(glow.filter(ImageFilter.GaussianBlur(scale * .09)), np.float32) / 255 * .55
    out = R.to_image(img).resize(size, Image.LANCZOS)

    def where(p):
        q = proj @ cam @ np.append(np.array(p, float), 1)
        return (q[0] + 1) / 2 * size[0], (1 - q[1]) / 2 * size[1]
    return out, where


def place(x=0.0, z=0.0, yaw=0.0, y=0.0):
    return T(x, y, z) @ RY(yaw)


def person(x, z, yaw=0.0):
    return base.moved(base.player(), x, z, yaw)


def hang(m, p):
    """Upright at a place in the world, turned the way m is."""
    out = np.eye(4)
    out[:3, :3], out[:3, 3] = m[:3, :3], p
    return out


GLIDE = RX(-52)                                                                 # the Kite shows its pale underside


# ---- the three directions ---------------------------------------------------------------------------------------------------------

BIG = 2.13                                                                       # Pip: four blocks at the shoulder


class Scene:
    def __init__(self, seed):
        self.seed, self.quads, self.counts = seed, [], {}

    def add(self, name, s, make):
        k = Beast(self.seed + len(self.counts), s)
        out = make(k)
        self.quads += k.quads
        self.counts[name] = k.boxes
        return out

    def loose(self, make):
        k = Beast(self.seed + 90)
        make(k)
        self.quads += k.quads


def token(k, which, m, z=1.0, on=0.0):
    {'hearing': lambda: bell(k, m, z, 24 * on), 'movement': lambda: ribbons(k, m, z, on), 'blood': lambda: rag(k, m, z), 'sight': lambda: glass(k, m, z)}[which]()


def hunter(scene, kin, which, m, on=0.0):
    """One of the four breeds, stronger. kin: with Pip's face, a collar and its token (direction 3)."""
    s = {'hearing': 1.12, 'movement': 1.12, 'blood': 1.12, 'sight': 1.2}[which]

    def make(k):
        if which == 'hearing':
            j = wardhound(k, m, dict(neck=14 + 34 * on, head=6 - 40 * on, jaw=4 + 24 * on, ears=60 * on), kin, 0 if kin else on)
            tie = k.pos(j['neck'], (0, -6 if kin else -4, 2))
        elif which == 'movement':
            j = stilt(k, m, kin, lift=on, hair=0 if kin else on, reach=.35)
            tie = j['neck'] - m[:3, 1] * .2
        elif which == 'blood':
            j = gaunt(k, m, dict(neck=8 + 10 * on, head=26 - 16 * on, jaw=4 + 14 * on), kin, 0 if kin else 1.6 * on)
            tie = k.pos(j['neck'], (0, -3.4, 6))
        else:
            j = kite(k, m, kin, beat=8)
            tie = k.pos(m, (0, -4, 14))
        j['tie'] = tie
        if kin:
            token(k, which, hang(np.eye(4) if which == 'sight' else m, tie), {'hearing': 1.15, 'movement': 2.0, 'blood': 1.7, 'sight': 1.6}[which], on)
        return j
    return scene.add(which, s, make)


def around(a, b=0.0):
    """Yaw that looks from place a towards place b on the ground."""
    return math.degrees(math.atan2(b[0] - a[0], b[1] - a[1]))


HAND = np.array((-.36, .82, .12))                                                # where the player bleeds, from its feet


def breeds(kin):
    """Directions 1 and 3: Pip sits, the four stand round a player."""
    sc, you = Scene(41 if kin else 7), (-1.0, 3.4)
    sc.quads += person(*you, 14)
    ties = {}
    for which, at, m in (('movement', (-6.0, -.6), None), ('hearing', (-5.4, 3.6), None), ('blood', (6.7, 3.0), None), ('sight', (-1.4, -1.6), place(-1.5, -1.6, 12, 7.1) @ GLIDE @ RZ(-7))):
        m = place(*at, max(-64, min(64, around(at, you)))) if m is None else m
        ties[which] = hunter(sc, kin, which, m)['tie']
    p = place(3.7, -.6, -52) if kin else place(4.6, -1.6, -58)
    j = sc.add('Pip', BIG, lambda k: pip(k, p, {**SIT, 'jaw': 9} if kin else dict(neck=16, head=14, feet=((4, 0), (-3, 0), (-3, 0), (4, 0)), tail=(40, 14)), wild=not kin))
    if kin:
        sc.loose(lambda k: [rope(k, j['mouth'], t, .55 if w != 'sight' else .3, thick=1.6) for w, t in ties.items()])
    return sc


def children():
    """Direction 2: the litter round a player."""
    sc, you = Scene(23), (-.9, 3.6)
    sc.quads += person(*you, 14)
    for name, sense, at, pose in (('Bristle', 'hair', (-6.2, -1.6), dict(neck=30, head=14)), ('Flap', 'ears', (-4.4, 4.0), dict(neck=26, head=2)), ('Blink', 'eyes', (.2, -1.6), dict(neck=44)),
                                  ('Snout', 'nose', (6.4, 3.6), dict(neck=8, head=24))):
        yaw = max(-60, min(60, around(at, you))) if name != 'Blink' else -34
        sc.add(name, 1.0, lambda k: litter(k, place(*at, yaw), sense, pose, .25))
    sc.add('Pip', BIG, lambda k: pip(k, place(4.6, -1.4, -50), SIT, garden=False))
    return sc


def sign(direction, which):
    """One hunter as it gives its sign. Returns the quads and how to frame them: blocks across, middle, bottom."""
    sc = Scene(60 + direction)
    if direction != 2:
        kin = direction == 3
        if which == 'hearing':
            j = hunter(sc, kin, which, place(0, 0, 52), 1.0)
            c = j['tie'] if kin else j['throat']
            sc.loose(lambda k: [ring(k, (c[0] * .6, .03, c[2]), r, .10) for r in (1.5, 2.15, 2.8)])
            return sc.quads, 4.4, (.42, -.55)
        if which == 'movement':
            j = hunter(sc, kin, which, place(-.5, 0, 34), 1.0)
            f = j['foot']
            sc.loose(lambda k: [ring(k, (f[0], .03, f[2]), 1.05, .14, gaps=1), ring(k, (f[0], .03, f[2]), .55, .10), petals(k, (f[0], 0, f[2]), 1.7, 2.3, 26)])
            sc.quads += person(f[0] + .1, f[2] + .1, 10)
            return sc.quads, 7.0, (.35, -.5)
        if which == 'blood':
            j = hunter(sc, kin, which, place(-1.5, 0, 62), 1.0)
            sc.quads += person(2.1, .8, -20)
            end = j['tie'] - (0, .7, 0) if kin else j['nose']
            sc.loose(lambda k: thread(k, end, np.array((1.85, .95, .95))))
            return sc.quads, 5.6, (.1, -.6)
        j = hunter(sc, kin, which, place(0, -.5, 8, 4.4) @ GLIDE, 1.0)
        sc.loose(lambda k: shadow(k, .1, 1.4, 3.2, 1.5))
        if kin:
            sc.loose(lambda k: star(k, j['tie'] - (0, .42, 0), 1.25))
        sc.quads += person(.6, 1.6, 10)
        return sc.quads, 8.6, (0, -.8)
    name = {'hearing': 'ears', 'movement': 'hair', 'blood': 'nose', 'sight': 'eyes'}[which]
    pose = {'hearing': dict(neck=36, head=-4), 'movement': dict(neck=22, head=18, jaw=8), 'blood': dict(neck=10, head=16), 'sight': dict(neck=40, head=10, turn=-18)}[which]
    j = sc.add(name, 1.0, lambda k: litter(k, place(-.5, 0, 48 if which != 'sight' else 34), name, pose, 1.0))
    if which == 'blood':
        sc.quads += person(2.0, .9, -20)
        sc.loose(lambda k: thread(k, j['nose'], np.array((1.75, .95, 1.05))))
        return sc.quads, 5.0, (.2, -.6)
    if which == 'sight':
        sc.loose(lambda k: [star(k, k.pos(j['head'], (x * 3.4, 3.9, 9)), .36) for x in (-1, 1)])
    return sc.quads, 4.0, (.05, -.35)


def taken(direction):
    """Pip in the second part, with every sign at once. In the fight he shows one at a time."""
    sc, m = Scene(80 + direction), place(-1.3, -.5, 56)
    you = (4.3, 2.2)
    sc.quads += person(*you, -24)
    bleed = np.array((you[0] - .3, .95, you[1] + .2))
    marks = {}
    if direction == 1:
        feet = ((8, 9), (-3, 0), (4, 0), (-4, 0))
        j = sc.add('Pip', BIG, lambda k: pip(k, m, dict(feet=feet, neck=38, head=-6, jaw=20, tail=(40, 10)), wild=True, swell=1.0))
        paw = m @ np.array((.95, 0, 4.0, 1))
        sc.loose(lambda k: [ring(k, (j['ring'][0] - 1.6, .03, 1.2), r, .13) for r in (2.2, 2.9, 3.6)] +
                 [ring(k, (paw[0], .05, paw[2]), 1.0, .15, gaps=1), petals(k, (paw[0], 0, paw[2]), 1.5, 2.2, 24), thread(k, j['nose'], bleed, .5), shadow(k, 4.2, 1.9, 1.5, 1.7, False)])
        sc.loose(lambda k: base.Sketch.box(k, hang(m, j['nose']), (-3, -2, -3), (3, 2, 1), 'raw'))
        marks = dict(hearing=j['ring'], movement=paw[:3] + (0, 1.35, 0), blood=j['nose'], sight=np.array((5.2, 0, 2.6)))
    elif direction == 2:
        j = sc.add('Pip', BIG, lambda k: pip(k, m, dict(feet=((5, 0), (-3, 0), (4, 0), (-4, 0)), neck=34, head=8, jaw=10, tail=(30, 10)),
                                            on=dict(ears=1.0, hair=.85, nose=.9, eyes=.6), garden=False))
        sc.loose(lambda k: thread(k, j['nose'], bleed, .5))
        k = Beast(1, BIG)
        for x in (-1, 1):
            sc.loose(lambda q: star(q, k.pos(j['head'], (x * 3.8, 4.4, 9.8)), .6))
        marks = dict(hearing=k.pos(j['head'], (3, 16, 0)), movement=k.pos(j['torso'], (4, 10, 12)), blood=j['nose'], sight=k.pos(j['head'], (0, 5, 9)))
    else:
        def make(k):
            j = pip(k, m, dict(feet=((5, 0), (-3, 0), (4, 0), (-4, 0)), neck=30, head=6, jaw=7, tail=(34, 12)))
            j['bell'], j['rag'] = k.pos(j['neck'], (0, -5.6, 5)), k.pos(j['neck'], (-6.6, 1, 5.4))
            j['ribbons'], j['glass'] = k.pos(j['neck'], (-3.4, 6.2, 5.4)), k.pos(j['head'], (2.4, -2.2, 12))
            k.s = 1.6
            bell(k, hang(m, j['bell']), 1.35, 22)
            ribbons(k, hang(m @ RY(-76), j['ribbons']), 2.0, 1.0)
            rag(k, hang(m, j['rag']), 1.6)
            glass(k, hang(m @ RY(-24), j['glass'] - np.array((0, .55, 0))), 1.25)
            rope(k, j['glass'], j['glass'] - np.array((0, .5, 0)), 0, 1, 1)
            for x, z, n in ((-5, 5, 3.4), (-4, 8, 2.4), (-5, 3, 4.4)):              # the leads, let go, trailing behind him
                a = k.pos(j['neck'], (x * 1.2, -2, z * .7))
                rope(k, a, np.array((a[0] - n, .05, a[2] + .8 + n * .3)), .5, thick=1.1)
            return j
        j = sc.add('Pip', BIG, make)
        c = j['bell'] - np.array((0, .9, 0))
        sc.loose(lambda k: [ring(k, (c[0], .03, c[2]), r, .13) for r in (1.7, 2.5, 3.3)] + [star(k, j['glass'] - np.array((0, .95, 0)), 1.0), petals(k, j['ribbons'] + np.array((-.6, .3, 0)), 1.7, 1.5, 14)])
        marks = dict(hearing=c, movement=j['ribbons'] + np.array((-.5, .8, 0)), blood=j['rag'] - np.array((.1, 1.0, 0)), sight=j['glass'] - np.array((0, .9, 0)))
    return sc, marks


# ---- the page -------------------------------------------------------------------------------------------------------------------------

W, PAD = base.W, base.PAD
SENSES = ('hearing', 'movement', 'blood', 'sight')

DIRECTIONS = [
    dict(name='1. The old breeds', tag='four bodies, four faces', group=lambda: breeds(False),
         names=(('Stilt', -7.6, 8.3), ('Kite', -1.4, 8.9), ('Wardhound', -5.9, -.55), ('Gaunt', 6.6, -.55), ('Pip', 5.2, 5.35)),
         signs=('its throat fills', 'a foot goes up', 'a red line to you', 'its shadow, first'),
         labels=dict(hearing=('throat', -120, 60), movement=('raised foot', -40, 74), blood=('red line', 60, -46), sight=('shadow', -20, 50)),
         lines=(('Idea', 'The planet\'s own animals, the oldest of each. Pip is older than all of them, and the forest has begun to grow on him.'),
                ('Part two', 'He does what they did: the same throat, the same raised foot, the same red line, and his shadow falls on you before he does.'),
                ('To build', '{pieces} pieces, 5 bodies, about 32 movements. The planet needs these four animals anyway.'),
                ('Per frame', 'like {zombies} zombies while all five are there, like {alone} when only Pip is left. Counted from the pieces, not measured.'))),
    dict(name='2. One litter', tag='one body, four faces', group=children,
         names=(('Bristle', -6.6, 3.4), ('Flap', -4.7, -.55), ('Blink', .0, 3.6), ('Snout', 6.2, -.55), ('Pip', 4.4, 7.3)),
         signs=('ears go up', 'hair stands up', 'its nose opens', 'eyes light up'),
         labels=dict(hearing=('ears', 90, 0), movement=('hair', -40, -70), blood=('nose', 110, 30), sight=('eyes', 150, -40)),
         lines=(('Idea', 'Pip\'s own litter, each with one sense grown huge. A child named them: Flap hears, Bristle feels you move, Snout smells blood, Blink sees.'),
                ('Part two', 'Pip grows what they lost: the ears, the hair, the nose, and the eyes that were put out.'),
                ('To build', '{pieces} pieces, but only 2 bodies and 4 heads, about 24 movements. The cheapest fight, but the planet\'s own animals still have to be made as well.'),
                ('Per frame', 'like {zombies} zombies, then like {alone}.'),
                ('Against it', 'Five dogs on the ground. The four fights feel alike, and it is the closest to League\'s pack.'))),
    dict(name='3. The empty leads', tag='four bodies, one face', group=lambda: breeds(True),
         names=(('Stilt', -7.6, 8.3), ('Kite', -1.4, 8.9), ('Wardhound', -5.9, -.55), ('Gaunt', 6.6, -.55), ('Pip', 4.4, 7.3)),
         signs=('the bell rings', 'ribbons stand out', 'the red rag drips', 'the glass flashes'),
         labels=dict(hearing=('bell', -96, 60), movement=('ribbons', -90, -56), blood=('rag', -130, 30), sight=('glass', 100, 10)),
         lines=(('Idea', 'Pip was told to stay and mind the others, so he still holds their leads. The fight starts when he opens his mouth and lets go.'),
                ('Part two', 'When a hunter falls, he howls and picks up its lead. In the end he wears all four tokens, and the bell that rings on him means the attack of the one that wore it.'),
                ('To build', '{pieces} pieces, 5 bodies, about 34 movements. The same animals as in 1, with one head made once for all five, a collar, four tokens and four leads.'),
                ('Per frame', 'like {zombies} zombies, then like {alone}.'))),
]
PICK = ('number 3. You learn four things you can see and hear, and then you meet them again on Pip. And you see on him how many are down. The animals are the planet\'s own, so nothing is '
        'made twice. The story already has the empty leads. Build the Wardhound first.')


def label(d, at, text, off, size):
    """A word with a line to the thing it names."""
    x, y = at
    f = base.font(30, True)
    n = d.textlength(text, font=f)
    tx, ty = min(max(x + off[0], n / 2 + 14), size[0] - n / 2 - 14), min(max(y + off[1], 24), size[1] - 24)
    d.line((x, y, tx, ty), fill=base.GLOW, width=3)
    d.ellipse((x - 6, y - 6, x + 6, y + 6), fill=base.GLOW)
    d.rounded_rectangle((tx - n / 2 - 10, ty - 22, tx + n / 2 + 10, ty + 20), 8, fill=base.PAGE)
    d.text((tx, ty), text, font=f, fill=base.INK, anchor='mm')


def sheet():
    page = Image.new('RGB', (W, 9000), base.PAGE)
    d = ImageDraw.Draw(page)
    f = base.font
    d.text((PAD, 24), 'Pip and his four hunters', font=f(56, True), fill=base.INK)
    d.text((PAD, 98), 'Three rough directions. Shapes and sizes only, nothing is built.', font=f(33), fill=base.SOFT)
    y = base.paragraph(d, PAD, 156, 'The fight:', 'each hunter has one sense, and shows its own sign before it strikes. Pip watches and howls when one falls. When all four are down he comes himself, with their attacks and their signs.')
    y += 18
    for n, spec in enumerate(DIRECTIONS, 1):
        d.line((PAD, y, W - PAD, y), fill=base.LINE, width=3)
        y += 24
        d.text((PAD, y), spec['name'], font=f(48, True), fill=base.INK)
        d.text((W - PAD, y + 14), spec['tag'], font=f(33), fill=base.SOFT, anchor='ra')
        y += 76
        sc = spec['group']()
        size = (W, 690)
        img, where = picture(sc.quads, size, 17, (0, -1.0), floor=.24, seed=n + 1)
        g = ImageDraw.Draw(img)
        for name, bx, by in spec['names']:
            g.text(((bx + 8.5) / 17 * W, size[1] - (by + 1.0) / 17 * W), name, font=f(30, True), fill=base.INK, anchor='mm', stroke_width=3, stroke_fill=(24, 30, 28))
        page.paste(img, (0, y))
        y += size[1] + 10
        tile, gap = (264, 312), 8
        for i, which in enumerate(SENSES):
            quads, wide, centre = sign(n, which)
            img, _ = picture(quads, tile, wide, centre, floor=.24, seed=n * 7 + i)
            x = i * (tile[0] + gap)
            page.paste(img, (x, y))
            d.text((x + tile[0] / 2, y + tile[1] + 24), which.capitalize(), font=f(31, True), fill=base.GLOW, anchor='mm')
            d.text((x + tile[0] / 2, y + tile[1] + 62), spec['signs'][i], font=f(30), fill=base.INK, anchor='mm')
        y += tile[1] + 96
        last, marks = taken(n)
        size = (W, 652)
        img, where = picture(last.quads, size, 12.5, (.2, -.7), floor=.24, seed=n + 11)
        g = ImageDraw.Draw(img)
        g.text((PAD, 14), 'Pip with all four signs, in the fight one at a time', font=f(31, True), fill=base.INK, stroke_width=3, stroke_fill=(24, 30, 28))
        for which, (text, dx, dy) in spec['labels'].items():
            label(g, where(marks[which]), text, (dx, dy), size)
        page.paste(img, (0, y))
        y += size[1] + 22
        pieces, alone = sum(sc.counts.values()), last.counts['Pip']
        print(spec['name'], sc.counts, pieces, 'pieces; Pip with all four', alone)
        for head, text in spec['lines']:
            y = base.paragraph(d, PAD, y, head, text.format(pieces=pieces, zombies=round(pieces / ZOMBIE), alone=round(alone / ZOMBIE)))
        y += 26
    d.line((PAD, y, W - PAD, y), fill=base.LINE, width=3)
    y = base.paragraph(d, PAD, y + 26, 'My pick:', PICK)
    page = page.crop((0, 0, W, y + 24))
    page.save(OUT, optimize=True)
    print(os.path.normpath(OUT), page.size)


ZOMBIE = 7                                                                       # boxes in the game's own zombie; a count, not a measured cost



# ---- the moving picture ---------------------------------------------------------------------------------------------------------------

FPS, CYCLE, CYCLES, HOWL = 15, .95, 6, 4.2                                       # frames a second, seconds a stride, strides, seconds of the howl
DUTY, REACH = .64, 5.6                                                           # how much of a stride a paw is on the ground, and how far it goes


def smooth(x, a=0.0, b=1.0):
    x = max(0.0, min(1.0, (x - a) / (b - a)))
    return x * x * (3 - 2 * x)


def paw(phase, size):
    """Where a paw is in its stride: (forwards, up) from where it stands. On the ground it goes back at a steady pace."""
    phase %= 1
    if phase < DUTY:
        return size * REACH * (1 - 2 * phase / DUTY), 0.0
    u = (phase - DUTY) / (1 - DUTY)
    return size * REACH * (2 * smooth(u) - 1), size * 4.6 * math.sin(math.pi * u) ** 1.2


def hound_at(t, walk, size):
    """The Wardhound of direction 3 at second t of the howl (below 0: walking), walk strides along, its stride size (0 to 1)."""
    k, m, s = Beast(5, 1.12), place(0, 0, 70), math.sin
    turn = 2 * math.pi * walk
    listen = smooth(t, 0, .5) * (1 - smooth(t, .9, 1.4))
    fill = smooth(t, .8, 1.6) * (1 - smooth(t, 1.9, 3.3))
    up = smooth(t, 1.0, 1.7) * (1 - smooth(t, 3.3, 4.0))
    sound = smooth(t, 1.65, 1.85) * (1 - smooth(t, 3.1, 3.4))
    shake = .5 * s(t * 38) * sound
    feet = [paw(walk + o, size) for o in (.25, .75, 0, .5)]
    feet = [(x + up * (1.6 if i < 2 else -.8), y) for i, (x, y) in enumerate(feet)]
    pose = dict(sink=.7 * size * (.5 - .5 * math.cos(2 * turn + .6)) + 1.1 * up, pitch=2.5 * up, feet=feet,
                neck=10 + 3 * size * s(2 * turn) + 12 * listen + 40 * up + shake, head=9 - 4 * size * s(2 * turn + .8) - 8 * listen - 57 * up + shake,
                turn=2.5 * size * s(turn) - 24 * listen, tilt=16 * listen, jaw=3 + 25 * sound, ears=(6 + 5 * size * s(2 * turn - .9) + 52 * listen + 30 * up,) * 2,
                tail=(62 - 26 * up + 4 * size * s(2 * turn), 20 + 8 * size * s(turn)))
    j = wardhound(k, m, {**STAND, **pose}, True, .72 * fill)
    tie = k.pos(j['neck'], (0, -6 - 6.4 * fill, 2 + 2 * fill))
    bell(k, hang(m, tie), 1.15, 9 * size * s(turn - .7) + 26 * sound * s(t * 13))
    if sound > .02:
        c = m @ np.array((0, 0, 1.0, 1))
        for i in range(3):
            u = ((t - 1.65) / .85 + i / 3) % 1
            if t - 1.65 > u * .85:
                ring(k, (c[0], .03, c[2]), .5 + 3.0 * u, .16 * (1 - u) + .03, tuple(int(a) for a in mix(SOUND, NEAR, max(u ** 1.4, 1 - sound))))
    return k.quads


def moving():
    size, wide, soft = (540, 400), 5.4, 2
    n = round(CYCLES * CYCLE * FPS)
    strides, way, stride, frames = [], 0.0, 0.0, []
    for i in range(n):                                                           # slower and shorter at both ends, so that it stops standing
        x = i / n * CYCLES
        amount = smooth(x, 0, .8) * (1 - smooth(x, CYCLES - .9, CYCLES))
        strides.append((stride, amount, way))
        stride += CYCLES / n
        way += amount * 2 * REACH / DUTY * 1.12 * PX * math.sin(math.radians(70)) * CYCLES / n
    scale = size[0] * soft / wide
    ground = forest((round(way * scale), size[1] * soft), .27, scale, 9, loop=True)
    span = ground.shape[1]
    total = n + round(HOWL * FPS)
    for i in range(total):
        walk, amount, gone = strides[i] if i < n else (CYCLES, 0.0, way)
        off = int(round(gone * scale)) % span
        back = np.take(ground, np.arange(off, off + size[0] * soft) % span, axis=1)
        img, _ = picture(hound_at((i - n) / FPS if i >= n else -1, walk, amount), size, wide, (.25, -.75), back=back, supersample=soft)
        frames.append(img)
    pal = Image.new('RGB', (size[0], size[1] * 3 + 120))                         # one set of colours for all frames; the small bright things get their share
    for i, ramp in enumerate((BRASS, RUST, SKIN)):
        for x, colour in enumerate(ramp):
            pal.paste(colour, (x * size[0] // 6, size[1] * 3 + i * 40, (x + 1) * size[0] // 6, size[1] * 3 + i * 40 + 40))
    for i, f in enumerate((0, n + int(2.0 * FPS), n + int(1.0 * FPS))):
        pal.paste(frames[f], (0, i * size[1]))
    pal = pal.quantize(232, Image.Quantize.MEDIANCUT)
    frames = [f.quantize(palette=pal, dither=Image.Dither.NONE) for f in frames]
    frames[0].save(OUT_WALK, save_all=True, append_images=frames[1:], duration=round(1000 / FPS / 10) * 10, loop=0, optimize=True)
    print(os.path.normpath(OUT_WALK), size, total, 'frames', os.path.getsize(OUT_WALK) // 1024, 'KB; the ground is', round(way, 2), 'blocks round')


if __name__ == '__main__':
    moving() if '--walk' in sys.argv else sheet()
