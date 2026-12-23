#!/usr/bin/env python3
"""Puts everything the smooth pages are drawn from on one picture, with a list of where each piece lies.

    python tools/smooth_screens/build.py

Writes textures/gui/smooth/pages.png (colours multiplied by their coverage, as SmoothBatch draws them) and pages.json
(piece: x, y, width, height on the picture, then its width and height on the page in GUI pixels) into ascension-combat's
assets, and design/smooth-screens/pieces.png to look at. The same input gives the same files.
"""
import json
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

import glyphs as g
import pieces as p
from kit import PAD, as_image, barred, picture, rested

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat', 'textures', 'gui', 'smooth')
WIDTH = 2048
RINGS = tuple((21.5 * r / 96, s) for r, s in ((1, 0.16), (2, 0.16), (3, 0.16), (4, 0.10)))   # GrowthScreen.UNIT, the web's rings
GAP = 4                                                    # empty texels between pieces, so that small copies do not mix them
FINE = 6                                                   # texels to a GUI pixel, for everything small
EVERY = ('', '_open', '_barred')
STATES = {'': lambda c: c, '_open': rested, '_barred': barred}


def icon(draw, ramp, size, states=('', '_open')):
    """An icon `size` GUI pixels wide on its page, in each state."""
    colour, cover = g.drawn(draw, ramp)
    wide = size * (100 + 2 * PAD) / 100
    return {s: (picture(STATES[s](colour), cover, round(wide * FINE)), wide) for s in states}


def made(make, wide, *args):
    return {'': (as_image(*make(*args)), wide)}


def jobs():
    """name: (function, arguments); the function gives {suffix: (picture, width on the page)}."""
    out = {}
    for path, ramp in g.PATHS.items():
        out['path/' + path] = (icon, g.EMBLEMS[path], ramp, 20, EVERY)
        for size, names in ((21.5, g.KEYSTONES[path]), (15.5, g.MINORS[path])):
            for name in names:
                out['rune/' + name] = (icon, g.FUNCTIONS[name], ramp, size)
    for stat, colour in g.STAT.items():
        out['shard/' + stat] = (icon, g.SHARDS[stat], g.shades(colour), 9, EVERY)
    out['padlock'] = (icon, g.padlock, g.SLATE, 11, ('',))
    out['xp'] = (icon, g.orb, g.XP, 8, ('',))
    out['chalk'] = (icon, g.chalk, g.CHALK, 9, ('',))
    for kind, room, radius in (('key', 40, 15.4), ('minor', 30, 11.0), ('shard', 22, 7.7)):
        for state in ('lit', 'open', 'locked'):
            out['socket/%s_%s' % (kind, state)] = (made, p.socket, room, room, radius, FINE, state)
    out['socket/light'] = (made, p.inner_light, 40, 40, 13.6, FINE)
    out['halo'] = (made, p.halo, 60, 60, 3, 0.52)
    out['glow'] = (made, p.halo, 60, 60, 2)
    out['orbit/far'] = (made, p.orbit, 44, 44, FINE, 19.5, 6.4, True)
    out['orbit/near'] = (made, p.orbit, 44, 44, FINE, 19.5, 6.4, False)
    out['orbit/moon'] = (made, p.ball, 8, 8, 2.2, FINE, g.BRASS)
    out['dial'] = (made, p.dial, 182, 182, 88, 5)
    for stat, (draw, colour) in g.STAT_ONLY.items():
        out['stat/' + stat] = (icon, draw, g.shades(colour), 9, EVERY)
    out['web/star'] = (icon, g.compass, g.BRASS, 23, ('',))
    for state in ('lit', 'open', 'locked'):
        out['web/small_' + state] = (made, p.socket, 20, 20, 6.7, FINE, state)
        out['web/notable_' + state] = (made, p.notable, 34, 34, 9.6, FINE, state)
    out['web/chart'] = (made, p.dial, 200, 200, 96, 4, RINGS, 12)
    out['frame'] = (made, p.frame, 60, 60, FINE)
    for part in ('body', 'line'):
        out['plate/' + part] = (made, p.plate, 16, 16, 8, 2.6, part)
    out['plate/shadow'] = (made, p.plate, 28, 28, 4, 4, 'shadow')
    out['line'] = (made, p.soft_line, 2)
    out['sky'] = (sky,)
    return out


def sky():
    colour = p.night(400, 224, 4, 2203)
    return {'': (as_image(colour, np.ones(colour.shape[:2])), 400)}


def run(job):
    name, (function, *args) = job
    return name, function(*args)


def pack(pictures):
    """Tallest first, each where it ends highest up: `top` is how far down each column of the picture is taken."""
    places, top = {}, np.zeros(WIDTH, int)
    for name, (image, wide) in sorted(pictures.items(), key=lambda e: (-e[1][0].height, -e[1][0].width, e[0])):
        w, h = image.width + GAP, image.height + GAP
        rows = np.lib.stride_tricks.sliding_window_view(top[GAP // 2:WIDTH - GAP // 2], w).max(1)
        x = int(rows.argmin())
        places[name] = (x + GAP, int(rows[x]) + GAP)
        top[GAP // 2 + x:GAP // 2 + x + w] = rows[x] + h
    return places, int(top.max()) + GAP


def main():
    with ProcessPoolExecutor(int(os.environ.get('JOBS', '6'))) as pool:
        done = list(pool.map(run, jobs().items()))
    pictures = {name + suffix: made_ for name, group in done for suffix, made_ in group.items()}
    places, height = pack(pictures)
    sheet = Image.new('RGBA', (WIDTH, height))
    index = {}
    for name in sorted(places):
        image, wide = pictures[name]
        sheet.paste(image, places[name])
        index[name] = [*places[name], image.width, image.height, round(wide, 3), round(wide * image.height / image.width, 3)]
    ground = Image.new('RGBA', sheet.size, (20, 26, 44, 255))
    ground.alpha_composite(sheet)
    data = np.asarray(sheet, np.uint16)
    solid = np.concatenate([(data[..., :3] * data[..., 3:] + 127) // 255, data[..., 3:]], -1).astype(np.uint8)
    os.makedirs(OUT, exist_ok=True)
    Image.fromarray(solid, 'RGBA').save(os.path.join(OUT, 'pages.png'), optimize=True)
    with open(os.path.join(OUT, 'pages.json'), 'w', newline='\n') as f:
        f.write('{\n' + ',\n'.join('  "%s": %s' % (k, json.dumps(v)) for k, v in index.items()) + '\n}\n')
    look = os.path.join(ROOT, 'design', 'smooth-screens')
    os.makedirs(look, exist_ok=True)
    ground.convert('RGB').save(os.path.join(look, 'pieces.png'))
    print('%d pieces on %d x %d, %.1f MB' % (len(index), WIDTH, height, os.path.getsize(os.path.join(OUT, 'pages.png')) / 1e6))


if __name__ == '__main__':
    sys.exit(main())
