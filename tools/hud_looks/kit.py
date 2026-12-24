"""Drawing kit for the HUD: every picture is made once for each GUI scale, so that one of its pixels is one pixel of the screen.

A picture is described in GUI units (what Minecraft counts in; the hotbar is 182 by 22 of them), worked several times
larger and made small by plain averaging. Edges that lie on whole units stay hard that way, and a hairline is asked for
with `Canvas.hair`, which gives a width of whole pixels at the scale being made. Colours are kept multiplied by their
coverage throughout: a glow is a colour with no coverage at all, and it is added to whatever is under it.

The light comes from the top left (docs/technical/art-guide.md). Nothing here is random but for seeded noise.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, os.path.dirname(HERE))
from instrument_kit import KEY, arc, box, circle, mirrored, noise, polygon, stroke, surroundings, through, unit  # noqa: E402,F401

SCALES = (2, 3, 4, 5, 6)
FONTS = os.path.join(ROOT, 'modules', 'hud', 'src', 'main', 'resources', 'assets', 'ascension_hud', 'font')
CAPITALS = 0.7                                             # Barlow's capitals and figures are seven tenths of its size


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) / 255


def mix(a, b, t):
    t = np.asarray(t, float)[..., None]
    return a * (1 - t) + b * t


class Canvas:
    """The rectangle from (x, y), `w` by `h` units, for a screen with `s` pixels to the unit."""

    def __init__(self, x, y, w, h, s):
        self.x, self.y, self.w, self.h, self.s = x, y, w, h, s
        self.over_ = {2: 6, 3: 4, 4: 3, 5: 3, 6: 2}[s]
        self.per = s * self.over_
        ny, nx = round(h * self.per), round(w * self.per)
        gy, gx = np.mgrid[0:ny, 0:nx]
        self.X, self.Y = (gx + .5) / self.per + x, (gy + .5) / self.per + y
        self.rgb, self.a = np.zeros((ny, nx, 3)), np.zeros((ny, nx))

    def hair(self, units):
        """The nearest width of whole pixels, one at least."""
        return max(1, round(units * self.s)) / self.s

    def cover(self, d):
        """An outline (below 0 inside) as coverage, its edge one working pixel soft."""
        return np.clip(.5 - d * self.per, 0, 1)

    def blur(self, a, units):
        return ndimage.gaussian_filter(a, units * self.per, mode='constant')

    def paint(self, cover, colour, alpha=1.0):
        a = np.clip(cover * alpha, 0, 1)
        colour = rgb(colour) if isinstance(colour, str) else colour
        self.rgb = self.rgb * (1 - a[..., None]) + colour * a[..., None]
        self.a = self.a * (1 - a) + a
        return self

    def light(self, strength, colour):
        colour = rgb(colour) if isinstance(colour, str) else colour
        self.rgb = self.rgb + colour * np.asarray(strength)[..., None]
        return self

    def dim(self, share):
        """Darkens what is there, not what will be under it."""
        self.rgb = self.rgb * (1 - np.clip(share, 0, 1))[..., None]
        return self

    def cut(self, cover):
        keep = 1 - np.clip(cover, 0, 1)
        self.rgb, self.a = self.rgb * keep[..., None], self.a * keep
        return self

    def shadow(self, d, reach, strength, drop=0.0):
        """A soft dark edge round an outline, for reading over snow; nothing under the outline itself is spared."""
        inside = self.cover(d)
        if drop:
            inside = ndimage.shift(inside, (drop * self.per, 0), order=1)
        return self.paint(self.blur(inside, reach), '#04060a', strength)

    def done(self):
        k = self.over_
        ny, nx = self.a.shape[0] // k, self.a.shape[1] // k
        colour = np.clip(self.rgb, 0, 1).reshape(ny, k, nx, k, 3).mean((1, 3))
        cover = np.clip(self.a, 0, 1).reshape(ny, k, nx, k).mean((1, 3))
        return np.concatenate([colour, cover[..., None]], -1)

    def piece(self):
        return Piece(self.done(), self.x, self.y, self.w, self.h)

    # ------------------------------------------------------------ solid things
    def solid(self, height, cover, colour_of, open_=0.9):
        """A relief: `height` in units, lit under one sky; colour_of(brightness, normals) gives the colour."""
        h = ndimage.gaussian_filter(height, .05 * self.per)
        gy, gx = np.gradient(h, 1 / self.per)
        n = unit(np.stack([-gx, np.ones_like(gx), -gy], -1))
        shade = 1.0
        for reach, share in ((.5, .35), (1.6, .45)):       # hollows see less of the sky
            shade = shade - share * np.clip((ndimage.gaussian_filter(h, reach * self.per, mode='nearest') - h) / reach, 0, 1) * open_
        e = surroundings(mirrored(n))
        return self.paint(cover, colour_of(e * np.clip(shade, .15, 1), n))


def ridge(d, width):
    """The height of a rounded edge that is `width` wide, 0 at the outline and `width` on the face."""
    t = np.clip(-d / width, 0, 1)
    return width * np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1))


class Piece:
    """A finished picture and the rectangle it covers, in units from the middle or corner that its owner counts from."""

    def __init__(self, picture, x, y, w, h):
        self.picture, self.x, self.y, self.w, self.h = picture, x, y, w, h


def from_icon(colour, cover, size, s, x=0.0, y=0.0):
    """An icon of tools/smooth_screens (a grid of 100 with 12 of room round it), its grid `size` units wide, its corner at (x, y)."""
    side = colour.shape[0]
    grid = side / 124                                      # its pixels to one step of the grid
    n = math.ceil(size * s * 1.24 / 2 - size * s / 2 % 1) * 2 + round(size * s) % 2
    a = np.clip(cover, 0, 1)
    room = side // 4
    src = np.pad(np.concatenate([colour * a[..., None], a[..., None]], -1), ((room, room), (room, room), (0, 0)))
    half = n / (size * s) * 50 * grid
    middle = room + side / 2
    span = (middle - half, middle - half, middle + half, middle + half)
    planes = [np.asarray(Image.fromarray(src[..., i].astype(np.float32)).resize((n, n), Image.LANCZOS, box=span)) for i in range(4)]
    wide = n / s
    return Piece(np.clip(np.stack(planes, -1), 0, 1), x + (size - wide) / 2, y + (size - wide) / 2, wide, wide)


# ---------------------------------------------------------------- letters
class Letters:
    """One face at one height: a white letter for each sign, and apart from it the soft dark edge that lies under it."""

    def __init__(self, face, high, s, signs, halo=.62, reach=.55):
        self.high, self.s = high, s
        self.capital = max(5, round(high * s))
        font = ImageFont.truetype(os.path.join(FONTS, face + '.ttf'), self.capital / CAPITALS)
        figure = max(font.getlength(c) for c in '0123456789')
        pad = max(2, math.ceil(reach * s * 1.6))
        self.pad, self.signs = pad, {}
        for sign in signs:
            left, top, right, bottom = font.getbbox(sign, anchor='ls')
            advance = figure if sign in '0123456789' else font.getlength(sign)
            advance = max(1, round(advance))
            if right <= left or bottom <= top:
                self.signs[sign] = (None, None, 0, 0, advance)
                continue
            w, h = right - left + 2 * pad, bottom - top + 2 * pad
            image = Image.new('L', (w, h), 0)
            ImageDraw.Draw(image).text((pad - left, pad - top), sign, font=font, fill=255, anchor='ls')
            a = np.asarray(image, float) / 255
            dark = np.clip(ndimage.gaussian_filter(ndimage.grey_dilation(a, size=(3, 3)), reach * s * .55) * 1.5, 0, 1) * halo
            shift = left + round((advance - font.getlength(sign)) / 2) if sign in '0123456789' else left
            white = np.stack([a] * 4, -1)
            black = np.concatenate([np.zeros(a.shape + (3,)), dark[..., None]], -1)
            self.signs[sign] = (white, black, shift - pad, top - pad, advance)


# ---------------------------------------------------------------- one picture for all
class Sheet:
    def __init__(self, s):
        self.s, self.pieces, self.letters, self.spots = s, {}, {}, {}

    def add(self, name, piece):
        assert name not in self.pieces, name
        self.pieces[name] = piece

    def pack(self, wide):
        """Shelves, tallest first, with an empty pixel round everything."""
        items = [(('p', name), p.picture) for name, p in self.pieces.items()]
        for name, letters in self.letters.items():
            for sign, (white, black, *_) in letters.signs.items():
                if white is not None:
                    items += [(('w', name, sign), white), (('b', name, sign), black)]
        items.sort(key=lambda i: (-i[1].shape[0], -i[1].shape[1], str(i[0])))
        at, x, y, row = {}, 1, 1, 0
        for key, picture in items:
            h, w = picture.shape[:2]
            if x + w + 1 > wide:
                x, y, row = 1, y + row + 1, 0
            at[key] = (x, y, w, h)
            x, row = x + w + 1, max(row, h)
        high = (y + row + 1 + 3) // 4 * 4
        whole = np.zeros((high, wide, 4))
        for key, picture in items:
            x, y, w, h = at[key]
            whole[y:y + h, x:x + w] = picture
        image = Image.fromarray((np.clip(whole, 0, 1) * 255 + .5).astype(np.uint8), 'RGBA')
        r = lambda v: round(float(v), 4)
        index = {
            'scale': self.s,
            'pieces': {name: [*at[('p', name)], r(p.x), r(p.y), r(p.w), r(p.h)] for name, p in sorted(self.pieces.items())},
            'letters': {name: {'capital': l.capital, 'high': l.high, 'pad': l.pad, 'signs': {
                sign: ([*at[('w', name, sign)], *at[('b', name, sign)][:2]] if white is not None else [0] * 6) + [dx, dy, step]
                for sign, (white, black, dx, dy, step) in l.signs.items()}} for name, l in sorted(self.letters.items())},
            'spots': {name: [r(v) for v in values] for name, values in sorted(self.spots.items())},
        }
        return image, index


def write_index(path, index):
    """JSON with one line for each piece, so that a change can be read."""
    lines = ['{', ' "scale": %d,' % index['scale'], ' "pieces": {']
    lines += [',\n'.join('  %s: %s' % (json.dumps(k), json.dumps(v)) for k, v in index['pieces'].items()), ' },', ' "spots": {']
    lines += [',\n'.join('  %s: %s' % (json.dumps(k), json.dumps(v)) for k, v in index['spots'].items()), ' },', ' "letters": {']
    faces = []
    for name, face in index['letters'].items():
        signs = ',\n'.join('    %s: %s' % (json.dumps(k), json.dumps(v)) for k, v in face['signs'].items())
        faces.append('  %s: {"capital": %d, "high": %s, "pad": %d, "signs": {\n%s\n  }}' % (json.dumps(name), face['capital'], face['high'], face['pad'], signs))
    lines += [',\n'.join(faces), ' }', '}', '']
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(lines))
