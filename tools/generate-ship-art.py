#!/usr/bin/env python3
"""Textures, models and block state of the Gravity Sensor (ascension-compat-sable).

A redstone plate with a small brass gallows on it, and a lead weight on a string: straight down and low where a ship is heavy, higher where
it is lighter, loose and floating in space. The arrow on the plate shows where the signal goes; it is lit in the mode that passes a signal on,
and the round dial is lit in the mode that shows the gravity. Original art, drawn here; run again to get the same files.

    python tools/generate-ship-art.py          write the files
    python tools/generate-ship-art.py --check  fail if a file is not what this script makes
"""
import io
import json
import pathlib
import random
import sys

from PIL import Image

ASSETS = pathlib.Path(__file__).resolve().parent.parent / 'modules/compat/sable/src/main/resources/assets/ascension_compat_sable'
NAME = 'gravity_sensor'

# Plate: cold slate, so it is not taken for a repeater's stone. Brass for what is made; the weight is lead.
SLATE = ['#2b3038', '#363c45', '#414852', '#4c5460', '#5a6370']
BRASS = ['#5e3d1c', '#87602c', '#b08540', '#d3ad5f', '#efd694']
LEAD = ['#23252b', '#33363e', '#474b55', '#60656f', '#7d838d']
DARK, LIT, HOT = '#4a2a1a', '#ff9d3a', '#ffe0a0'

# a: arrow, d: dial, b: brass rim, .: plate. Up is where the signal goes.
TOP = '''
bbbbbbbbbbbbbbbb
b......aa......b
b.....aaaa.....b
b....aaaaaa....b
b......aa......b
b......aa......b
b..............b
b..............b
b..............b
b..............b
b.....dddd.....b
b....d....d....b
b....d.dd.d....b
b....d....d....b
b.....dddd.....b
bbbbbbbbbbbbbbbb
'''.split()


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def plate(mode):
    grain = random.Random(41)
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(TOP):
        for x, cell in enumerate(row):
            if cell == 'b':
                shade = 3 if x == 0 or y == 0 else 1
                shade = 4 if (x, y) == (0, 0) else 0 if (x, y) == (15, 15) else shade
                colour = BRASS[shade]
            elif cell == '.':
                colour = SLATE[grain.choice([1, 2, 2, 2, 3])]
            else:
                on = (cell == 'a') == (mode == 'scale')
                centre = (cell == 'a' and x in (7, 8)) or (cell == 'd' and y == 12 and x in (7, 8))
                colour = (HOT if centre else LIT) if on else DARK
            im.putpixel((x, y), rgb(colour))
    return im


def ramp(colours, seed):
    """Metal in light from the upper left, for parts of any size cut out of it."""
    grain = random.Random(seed)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            level = 4 - (x % 4 + y % 4) * 0.6 + grain.uniform(-0.4, 0.4)
            im.putpixel((x, y), rgb(colours[max(0, min(4, round(level)))]))
    return im


def side():
    grain = random.Random(43)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), rgb(BRASS[2] if y % 2 == 0 else SLATE[grain.choice([0, 1, 1])]))
    return im


def box(start, end, texture, faces='north south east west up down'):
    return {'from': start, 'to': end, 'faces': {f: {'texture': texture, 'uv': cut(start, end, f)} for f in faces.split()}}


def cut(start, end, face):
    w = {'north': 0, 'south': 0, 'up': 0, 'down': 0}.get(face, 2)
    h = 2 if face in ('up', 'down') else 1
    return [0, 0, max(1, end[w] - start[w]), max(1, end[h] - start[h])]


def model(mode, weight):
    low = {3: 3, 2: 4.5, 1: 6}.get(weight, 7)
    parts = [
        {'from': [0, 0, 0], 'to': [16, 2, 16], 'faces': {
            'up': {'texture': '#top', 'uv': [0, 0, 16, 16]},
            'down': {'texture': '#side', 'uv': [0, 1, 16, 2], 'cullface': 'down'},
            **{f: {'texture': '#side', 'uv': [0, 0, 16, 2], 'cullface': f} for f in ('north', 'south', 'east', 'west')}}},
        box([3, 2, 7.5], [4, 12, 8.5], '#brass'), box([12, 2, 7.5], [13, 12, 8.5], '#brass'),
        box([3, 12, 7.5], [13, 13, 8.5], '#brass')]
    if weight:
        parts += [box([6.5, low, 6.5], [9.5, low + 3, 9.5], '#lead'), box([7.75, low + 3, 7.75], [8.25, 12, 8.25], '#brass', 'north south east west')]
    else:
        # Nothing pulls: the weight drifts off to one side, turned, its string slack.
        drift = box([7, low, 5.5], [10, low + 3, 8.5], '#lead')
        drift['rotation'] = {'origin': [8.5, low + 1.5, 7], 'axis': 'z', 'angle': 22.5}
        parts += [drift, box([7.75, 10.5, 7.75], [8.25, 12, 8.25], '#brass', 'north south east west')]
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': {
        'particle': f'ascension_compat_sable:block/{NAME}_side', 'top': f'ascension_compat_sable:block/{NAME}_top_{mode}',
        'side': f'ascension_compat_sable:block/{NAME}_side', 'brass': f'ascension_compat_sable:block/{NAME}_brass',
        'lead': f'ascension_compat_sable:block/{NAME}_lead'}, 'elements': parts}


def files():
    out = {f'textures/block/{NAME}_top_{m}.png': plate(m) for m in ('read', 'scale')}
    out[f'textures/block/{NAME}_side.png'] = side()
    out[f'textures/block/{NAME}_brass.png'] = ramp(BRASS, 47)
    out[f'textures/block/{NAME}_lead.png'] = ramp(LEAD, 53)
    variants = {}
    for mode in ('read', 'scale'):
        for weight in range(4):
            out[f'models/block/{NAME}_{mode}_{weight}.json'] = model(mode, weight)
            for facing, turn in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
                variants[f'facing={facing},mode={mode},weight={weight}'] = {
                    'model': f'ascension_compat_sable:block/{NAME}_{mode}_{weight}', **({'y': turn} if turn else {})}
    out[f'blockstates/{NAME}.json'] = {'variants': variants}
    out[f'models/item/{NAME}.json'] = {'parent': f'ascension_compat_sable:block/{NAME}_read_3'}
    return out


def data(content):
    if isinstance(content, dict):
        return (json.dumps(content, indent=2) + '\n').encode()
    buffer = io.BytesIO()
    content.save(buffer, 'PNG')
    return buffer.getvalue()


def main():
    wrong = []
    for name, content in files().items():
        path = ASSETS / name
        new = data(content)
        old = path.read_bytes() if path.exists() else None
        if old is not None and old.replace(b'\r\n', b'\n') == new.replace(b'\r\n', b'\n'):
            continue
        wrong.append(name)
        if '--check' not in sys.argv:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(new)
    if '--check' in sys.argv and wrong:
        sys.exit('not what tools/generate-ship-art.py makes: ' + ', '.join(wrong))
    print(f'{len(wrong)} files ' + ('differ' if '--check' in sys.argv else 'written'))


if __name__ == '__main__':
    main()
