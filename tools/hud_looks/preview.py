"""The HUD laid over a picture of the game, by the same rules as the game's own code (modules/hud, `HudPen`), to try a drawing before starting the game.

    python tools/hud_looks/preview.py SHEETS OUT GROUND.png LOOK SCALE SCENE
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image


class Pen:
    def __init__(self, sheets, look, s, ground):
        path = os.path.join(sheets, '%s_%d' % (look, s))
        self.sheet = np.asarray(Image.open(path + '.png').convert('RGBA'), float) / 255
        self.index, self.s = json.load(open(path + '.json', encoding='utf-8')), s
        self.out = np.asarray(ground.convert('RGB'), float) / 255
        self.h, self.w = self.out.shape[:2]
        self.gw, self.gh, self.at = self.w / s, self.h / s, (0, 0)

    def spot(self, name):
        return self.index['spots'][name]

    def quad(self, src, px, py, tint, alpha=1.0, cover=1.0, mask=None):
        h, w = src.shape[:2]
        x0, y0, x1, y1 = max(0, px), max(0, py), min(self.w, px + w), min(self.h, py + h)
        if x1 <= x0 or y1 <= y0:
            return
        src = src[y0 - py:y1 - py, x0 - px:x1 - px]
        if mask is not None:
            src = src * mask[y0 - py:y1 - py, x0 - px:x1 - px, None]
        colour = np.array([(tint >> 16 & 255), (tint >> 8 & 255), tint & 255]) / 255 * alpha
        under = self.out[y0:y1, x0:x1]
        self.out[y0:y1, x0:x1] = np.clip(under * (1 - src[..., 3:] * alpha * cover) + src[..., :3] * colour, 0, 1)

    def piece(self, name):
        x, y, w, h, ox, oy, uw, uh = self.index['pieces'][name]
        return self.sheet[y:y + h, x:x + w], ox, oy

    def pos(self, x, y):
        return round((self.at[0] + x) * self.s), round((self.at[1] + y) * self.s)

    def put(self, name, x=0.0, y=0.0, tint=0xFFFFFF, alpha=1.0, cover=1.0, scale=1.0):
        src, ox, oy = self.piece(name)
        native = src.shape[1] / self.index['pieces'][name][6]
        k = scale * self.s / native
        if abs(k - 1) > 1e-3:
            size = max(1, round(src.shape[1] * k)), max(1, round(src.shape[0] * k))
            src = np.stack([np.asarray(Image.fromarray(src[..., i].astype(np.float32)).resize(size, Image.BILINEAR)) for i in range(4)], -1)
        px, py = self.pos(x + ox * scale, y + oy * scale)
        self.quad(src, px, py, tint, alpha, cover)

    def crop(self, name, x0, x1, tint=0xFFFFFF, alpha=1.0, cover=1.0):
        """Only what lies between these two places, counted as the piece counts."""
        src, ox, oy = self.piece(name)
        a, b = max(0, round((x0 - ox) * self.s)), min(src.shape[1], round((x1 - ox) * self.s))
        if b > a:
            px, py = self.pos(ox, oy)
            self.quad(src[:, a:b], px + a, py, tint, alpha, cover)

    def sweep(self, size, x, y, share, tint, alpha=1.0):
        near = min((16, 18, 20, 24, 36), key=lambda q: abs(q - size))
        src, ox, oy = self.piece('ring/%d' % near)
        h, w = src.shape[:2]
        gy, gx = np.mgrid[0:h, 0:w]
        turn = (np.degrees(np.arctan2(gx + .5 - w / 2, -(gy + .5 - h / 2))) % 360) / 360
        k = size / near
        if k != 1:
            big = max(1, round(w * k))
            src = np.stack([np.asarray(Image.fromarray(src[..., i].astype(np.float32)).resize((big, big), Image.BILINEAR)) for i in range(4)], -1)
            gy, gx = np.mgrid[0:big, 0:big]
            turn = (np.degrees(np.arctan2(gx + .5 - big / 2, -(gy + .5 - big / 2))) % 360) / 360
        px, py = self.pos(x + ox * k, y + oy * k)
        self.quad(src, px, py, tint, alpha, 1, (turn <= share) * 1.0)
        if .01 < share < .995:
            inner, outer = self.spot('ring.%d' % near)
            r, a = (inner + outer) / 2 * k, share * 2 * math.pi
            self.put('ring/end', x + r * math.sin(a), y - r * math.cos(a), self.pale(tint), alpha)

    @staticmethod
    def pale(tint):
        return sum(min(255, (tint >> q & 255) + (255 - (tint >> q & 255)) // 2) << q for q in (16, 8, 0))

    def badge(self, size, x, y, share, tint, alpha=1.0):
        self.put('badge/%d' % size, x, y, alpha=alpha)
        self.sweep(size, x, y, share, tint, alpha)

    def width(self, face, text):
        return sum(self.index['letters'][face]['signs'][c][8] for c in text) / self.s

    def write(self, face, text, x, y, tint=0xFFFFFF, alpha=1.0, end=0.0):
        """y: the middle of the capitals; end: 0 from here on, 1 up to here, 0.5 round here."""
        letters = self.index['letters'][face]
        px, py = self.pos(x, y)
        px = round((self.at[0] + x) * self.s - end * self.width(face, text) * self.s)
        py = round((self.at[1] + y) * self.s - letters['capital'] / 2) + letters['capital']
        for dark in (True, False):
            at = px
            for c in text:
                wx, wy, w, h, bx, by, dx, dy, step = letters['signs'][c]
                if w:
                    q, r = (bx, by) if dark else (wx, wy)
                    self.quad(self.sheet[r:r + h, q:q + w], at + dx, py + dy, tint, alpha)
                at += step

    def result(self):
        return Image.fromarray((np.clip(self.out, 0, 1) * 255 + .5).astype(np.uint8))


GREEN, RED, AMBER, BLUE = 0x5FE07C, 0xFF5A64, 0xFFB23A, 0x46C8FF


def vitals(p, v):
    left, top = p.gw / 2 - 91, p.gh - 22 - 4 - 26
    p.at = (left, top)
    p.put('vitals/breath', p.spot('vitals.health')[0] + 18, p.spot('vitals.health')[1])
    if v['shield'] or v['due']:
        p.put('vitals/breath', p.spot('vitals.right')[0] - (14 if v['shield'] and v['due'] else 6), p.spot('vitals.right')[1])
    p.put('vitals/under')
    if v['now'] < .3 * v['max']:
        p.put('vitals/low', alpha=.85)
    bx, by, bw, bh = p.spot('vitals.bar')
    top_ = v['max']
    now, shield, due, lost = (bx + bw * min(1, q / top_) for q in (v['now'], v['now'] + v['shield'], v['now'] + v['shield'] + v['due'],
                                                                   v['now'] + v['shield'] + v['due'] + v['lost']))
    p.crop('vitals/spill', bx, now, 0x4FE078)
    p.crop('vitals/lost', due, lost)
    if v.get('flash'):
        p.crop('vitals/flash', due, lost, 0xFFFFFF, v['flash'])
    p.crop('vitals/due', shield, due)
    p.crop('vitals/shield', now, shield)
    p.crop('vitals/now', bx, now)
    p.put('vitals/over')
    if v['now'] < top_:
        p.put('vitals/edge', now, by, 0xB8FFC4 if not v['shield'] else 0xFFFFFF, .9)
    for name, share, tint in (('vitals.level', v['xp'], 0xA6F058), ('vitals.food', v['food'] / 20, 0x6FE08A if v['food'] >= 18 else RED if v['food'] <= 6 else 0xFFB04A)):
        x, y, size = p.spot(name)
        p.sweep(size, x, y, share, tint)
    x, y, size = p.spot('vitals.level')
    p.write('mid' if v['level'] < 100 else 'small', str(v['level']), x, y, 0xE4FFC8, 1, .5)
    x, y, size = p.spot('vitals.food')
    f = p.spot('vitals.figure')[0]
    p.put('food', x - f / 2, y - f / 2)
    x, y = p.spot('vitals.health')
    p.write('big', str(v['now']), x, y - .7, 0xFF9A94 if v['now'] < .3 * v['max'] else 0xFFFFFF)
    p.write('light', '/ %d' % v['max'], x + p.width('big', str(v['now'])) + 2, y + .6, 0xD2DAE6)
    x, y = p.spot('vitals.right')
    if v['due']:
        p.write('mid', '+%d' % v['due'], x, y, 0xBCC8DC, 1, 1)
        x -= p.width('mid', '+%d' % v['due']) + 4
    if v['shield']:
        p.write('mid', '+%d' % v['shield'], x, y, 0xFFFFFF, 1, 1)


def hotbar(p, v):
    left = p.gw / 2 - 91
    p.at = (left, p.gh - 22)
    p.put('hotbar/bar')
    p.at = (left + 20 * v['slot'], p.gh - 22)
    p.put('hotbar/select')
    p.at = (left, p.gh - 22)
    if v.get('offhand'):
        p.at = (left - 29, p.gh - 22)
        p.put('hotbar/offhand')
    p.at = (left, p.gh - 22)
    for i, item in enumerate(v.get('items', ())):
        if not item:
            continue
        picture, count, worn, rest = item
        x = 3 + 20 * i
        src = Image.open(picture).convert('RGBA').resize((16 * p.s, 16 * p.s), Image.NEAREST if Image.open(picture).size[0] <= 32 else Image.LANCZOS)
        a = np.asarray(src, float) / 255
        a[..., :3] *= a[..., 3:]
        px, py = p.pos(x, 3)
        p.quad(a, px, py, 0xFFFFFF)
        if rest:
            sheet, ox, oy = p.piece('hotbar/veil')
            cut = round(16 * p.s * (1 - rest))
            p.quad(sheet[cut:], px, py + cut, 0xFFFFFF)
            p.write('mid', str(round(rest * 14)), x + 8, 11, 0xFFFFFF, 1, .5)
        if worn is not None:
            p.put('wear/under', x + 1, 13.6)
            x0 = p.at
            p.at = (x0[0] + x + 1, x0[1] + 13.6)
            green = int(255 * worn)
            p.crop('wear/fill', 0, 14 * worn, (255 - green // 2) << 16 | (90 + int(150 * worn)) << 8 | 0x50)
            p.at = x0
        if count > 1:
            p.write('small', str(count), x + 17, 14.2, 0xFFFFFF, 1, 1)


def stats(p, v):
    w, h, second, row = p.spot('stats')
    left = p.gw / 2 - 91 - 4 - w - (29 if v.get('offhand') else 0)
    p.at = (left - v.get('nudge', 0), p.gh - h - 1)
    p.put('panel/%dx%d' % (w, h))
    names = ('attack_damage', 'attack_speed', 'omnivamp', 'armor', 'magic_resist', 'move_speed')
    for i, (name, value) in enumerate(zip(names, v['stats'])):
        x, y = (i // 3) * second, h / 2 + (i % 3 - 1) * (h - 5) / 3
        p.put('icon/' + name, x + 4, y - 4)
        text, colour = value if isinstance(value, tuple) else (value, 0xF4F6FA)
        p.write('mid', text, x + w / 2 - 4, y, colour, 1, 1)


def runes(p, v):
    x = p.gw / 2 + 91 + 6
    if v.get('ultimate') is not None:
        share, colour = v['ultimate']
        p.at = (x, p.gh - 25)
        if share >= 1:
            p.put('glow', 12, 12, colour, .55, 0, 42 / 48)
        p.badge(24, 12, 12, share, colour)
        p.put('icon/skill_point', 12 - 6, 12 - 6, 0xFFFFFF, 1, 1, 12 / 8)
        if share >= 1:
            p.write('small', 'G', 25, 22, 0xFFFFFF, 1, 1)
        x += 28
    for share, colour, number in v.get('runes', ()):
        p.at = (x, p.gh - 21)
        if share >= 1:
            p.put('glow', 10, 10, colour, .30, 0, 32 / 48)
        p.badge(20, 10, 10, share, colour)
        p.put('icon/magic_resist', 5, 5, 0xFFFFFF, 1, 1, 10 / 8)
        if number is not None:
            p.write('small', str(number), 21, 18, 0xFFFFFF, 1, 1)
        x += 23


def points(p, n):
    p.at = (p.gw / 2 - 20, p.gh - 22 - 4 - 26 - 4 - 12)
    p.put('panel/40x12')
    p.put('icon/skill_point', 4, 2)
    p.write('mid', str(n), 15, 6, 0xFFD870)
    p.write('light', 'K', 34, 6, 0xAEB8C8, 1, .5)


def oxygen(p, lungs, tank, seconds):
    p.at = (p.gw / 2 - 24, p.gh - 22 - 4 - 26 - 4 - 56)
    colour = RED if seconds <= 10 else AMBER if seconds <= 30 else BLUE
    p.put('glow', 24, 20, colour, .45, 0, 60 / 48)
    p.badge(36, 24, 20, lungs, colour)
    if tank is not None:
        p.sweep(24, 24, 20, tank, AMBER)
    p.write('big', 'O' if False else '2', 28, 23, colour, 1, .5) if False else None
    p.write('huge', 'O', 22.3, 19.5, colour, 1, .5)
    p.write('small', '2', 28.2, 23.5, colour, 1, .5)
    p.write('mid', '%ds' % seconds, 24, 44, colour, 1, .5)


def boss(p, name, share, colour):
    w, h = p.spot('boss')
    p.at = (p.gw / 2 - w / 2, 18)
    p.put('boss/under')
    p.crop('boss/fill', 0, w * share, colour)
    p.put('vitals/edge', w * share, h / 2 - p.spot('vitals.bar')[3] / 2, Pen.pale(colour), .8)
    p.write('mid', name, w / 2, -8.5, 0xF4F1EA, 1, .5)


def scene(p, kind):
    v = {'max': 63, 'now': 63, 'shield': 0, 'due': 0, 'lost': 0, 'xp': .62, 'level': 27, 'food': 20, 'slot': 0, 'stats': ('12', '1.60', '4%', '33', '20', '0%'),
         'runes': [(.6, 0xE8B848, 3), (.3, 0xE8B848, None), (1, 0x7AB8FF, None)], 'ultimate': (.45, 0xF0B050)}
    v['items'] = ITEMS
    if kind == 'fight':
        v.update(now=17, shield=8, due=6, lost=14, flash=.35, food=11, xp=.2, level=84, offhand=True, ultimate=(1, 0xF0B050),
                 stats=(('28', 0x7AF08A), ('1.92', 0x7AF08A), '12%', ('21', 0xFF7A70), '20', '+15%'))
    if kind == 'space':
        v.update(now=49, food=14, xp=.8)
    if kind == 'boss':
        v.update(now=41, lost=5, food=17)
    vitals(p, v)
    hotbar(p, v)
    stats(p, v)
    runes(p, v)
    if kind == 'calm':
        points(p, 5)
    if kind == 'space':
        oxygen(p, .35, .55, 9)
    if kind == 'ride':
        mount(p, .62, .7, 19)
        name(p, 'Heartwood of Pallas', 46)
    if kind == 'space':
        world(p, 'The Moon', '1,240 blocks', p.gw / 2 + 60, p.gh / 2 + 20)
    if kind == 'boss':
        boss(p, 'The Ender Dragon', .62, 0xE060E8)


def mount(p, share, jump, number):
    p.at = (p.gw / 2 - 91, p.gh - 22 - 4 - 26 - 4 - 12)
    p.put('mount/under')
    x, y, w, h = p.spot('mount.bar')
    p.crop('mount/fill', x + w * share, x + w * min(1, share + .1), 0xFFE8D8, .7)
    p.crop('mount/fill', x, x + w * share, 0xF0A860)
    p.put('mount/sign', *p.spot('mount.sign')[:2])
    x, y, w, h = p.spot('mount.jump')
    p.crop('mount/jump', x, x + w * jump, 0xFFE2B0)
    p.write('small', str(number), *p.spot('mount.number'), 0xFFFFFF, 1, 1)


def name(p, words, above):
    p.at = (0, 0)
    p.write('mid', words, p.gw / 2, p.gh - 22 - above - 5.5, 0x7AB8FF, 1, .5)


def world(p, words, distance, x, y):
    p.at = (0, 0)
    p.write('mid', words, x, y, 0xFFFFFF, 1, .5)
    p.write('light', distance, x, y + 7.6, 0xB4BCCB, 1, .5)


def find_items():
    from kit import ROOT
    base = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat', 'textures', 'item')
    want = [('darken_blade', 1, None, 0), ('heartwood_of_pallas', 1, .7, .5), ('galeforce', 1, .22, 0), ('trinity_force', 1, None, 0)]
    out = []
    names = sorted(f[:-4] for f in os.listdir(base) if f.endswith('.png'))
    for i, (name, *rest) in enumerate(want):
        pick = name if name in names else names[(i * 7 + 3) % len(names)]
        out.append((os.path.join(base, pick + '.png'), *rest))
    return out + [None, (os.path.join(base, names[5] + '.png'), 16, None, 0), None, (os.path.join(base, names[11] + '.png'), 3, None, 0)]


ITEMS = []
if __name__ == '__main__':
    sheets, out, ground, look, s, kind = sys.argv[1:]
    ITEMS[:] = find_items()
    pen = Pen(sheets, look, int(s), Image.open(ground).convert('RGB').resize((1920, 1080)) if Image.open(ground).size != (1920, 1080) else Image.open(ground))
    scene(pen, kind)
    pen.result().save(out)
