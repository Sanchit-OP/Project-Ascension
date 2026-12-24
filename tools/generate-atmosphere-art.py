#!/usr/bin/env python3
"""The faces of the air machines, 16 x 16, and the air as a fluid (docs/technical/materials-art.md, oxygen-v2.md).

    python tools/generate-atmosphere-art.py

They were concentric squares on grey. Now each face is hand-placed pixels that say what the block does: a caged fan that draws air in, a nozzle with
fins that lets it out, a pipe flange where a pipe goes, a gauge. One steel, one frost blue for air, one copper for pipes, so they sit beside Create's
machines without being taken for them. Seeded; re-running changes no file. The tanks are drawn by tools/generate-helium-art.py.
"""
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
AIR = os.path.join(ROOT, 'modules', 'atmosphere', 'src', 'main', 'resources', 'assets', 'ascension_atmosphere', 'textures', 'block')
CREATE = os.path.join(ROOT, 'modules', 'compat', 'create', 'src', 'main', 'resources', 'assets', 'ascension_compat_create', 'textures', 'block')

KEY = {
    '#': (20, 25, 33), '0': (38, 46, 58), '1': (58, 69, 83), '2': (82, 95, 110), '3': (108, 122, 137), '4': (142, 156, 170), '5': (186, 198, 209), '6': (226, 234, 241),
    'a': (58, 96, 126), 'b': (98, 148, 184), 'c': (156, 202, 230), 'd': (222, 242, 252),        # air
    'p': (92, 50, 34), 'q': (146, 84, 56), 'r': (196, 122, 82), 's': (232, 172, 128),              # copper
    'n': (214, 74, 48),                                                                              # a needle
}

FACES = {
    # a fan behind a guard: four swept blades, two guard wires
    'air_compressor_side': (CREATE, '''
5444444444444443
4531111111111520
4310000000000120
410##cc####a#020
410#ccb###ba#020
410#cbb##bba#020
410##bb#bba##020
410###b65a###020
410##aa55b###020
410#abb#bb###020
410#abb##bbc#020
410#ab###bcc#020
410##a####cc#020
4210000000000120
4521111111112520
3000000000000000'''),
    # where the shaft goes in: a bearing in a bolted plate, with a copper oil line
    'air_compressor_end': (CREATE, '''
6555555555555553
5433333333333421
5363333333333631
5333320000233331
53332#4554#23331
5333#535535#3331
533053#11#350331
533045100154s331
533045100154r331
533053#11#35q331
5333#535535#q331
53332#4554#2q331
5333320000rrq331
5363333333333631
5433333333333421
3111111111111110'''),
    # the outlet: a round nozzle with a fin ring, frost where the air leaves
    'air_dispenser_side': (AIR, '''
5444444444444443
4532222222222531
4322222222222231
432221####122231
43221#5445#12231
4321#53dd35#1231
432#53dccd35#231
432#4dcbbcd4#231
432#4dcbbcd4#231
432#53dccd35#231
4321#53dd35#1231
43221#5445#12231
432221####122231
43bbcc2222ccbb31
4532222222222531
3111111111111110'''),
    # the inlet: a copper pipe flange, four bolts
    'air_dispenser_end': (AIR, '''
6555555555555553
5444444444444431
5463333333336431
5433333333333431
54333qrrrr333431
5433rrssrrq33431
5433rs####rq3431
543qrs#00#rq3431
543qrr#00#rp3431
5433qr####qp3431
54333qrrqqp33431
543333pppp333431
5433333333333431
5463333333336431
5444444444444431
3111111111111110'''),
    'oxygen_refill_station_side': (AIR, '''
5444444444444443
4322222222222231
432#####22222231
42#66666#2####31
42#66n66#2#cc#31
42#6n666#2#bc#31
42#55555#2#bb#31
432#####22#ab#31
432222222##aa#31
42rrrrrrr2####31
42s2222qr2222231
42r5445qr2333231
42r4##4qr2####31
4224##4222333231
4111111111####10
3000000000000000'''),
    'oxygen_refill_station_top': (AIR, '''
6555555555555553
5444444444444431
5463333333336431
5433222222233431
543211111112s431
54321######1r431
54321#5445#1r431
54321#4##4#1q431
54321#4##4#1q431
54321#5445#1q431
54321######1q431
54321111111qq431
5433222222233431
5463333333336431
5444444444444431
3111111111111110'''),
    'oxygen_refill_station_bottom': (AIR, '''
3222222222222221
2322222222222310
2222222222222210
2221111111112210
2221222222212210
2221222222212210
2221222222212210
2221222222212210
2221222222212210
2221222222212210
2221222222212210
2221222222212210
2221111111112210
2222222222222210
2322222222222310
1000000000000000'''),
    # the emitter: louvres that open downward, the air pale behind them
    'oxygen_emitter_side': (AIR, '''
5444444444444443
4532222222222531
4300000000000031
4304444444444031
4303222222222031
430#ccddddcc#031
4304444444444031
4303222222222031
430#bccddccb#031
4304444444444031
4303222222222031
430#abccccba#031
4303333333333031
4300000000000031
4532222222222531
3111111111111110'''),
    'oxygen_emitter_end': (AIR, '''
6555555555555553
5444444444444431
5463333333336431
543####33####431
54#cddc##cddc#31
54#dccd##dccd#31
54#cbbc##cbbc#31
543####33####431
543####33####431
54#cddc##cddc#31
54#dccd##dccd#31
54#cbbc##cbbc#31
543####33####431
5463333333336431
5444444444444431
3111111111111110'''),
}


def turned(im, name):
    """The two round things are worked out rather than placed: the fan's five swept blades, and the copper flange."""
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            lit = -(dx + dy) / (r * 1.414)
            c = None
            if name == 'air_compressor_side' and r < 5.9:
                b = (a + r * .20) % (2 * math.pi / 5)
                c = '6' if r < .8 else '4' if r < 1.6 else '#' if r > 5.2 or b > .84 else 'c' if b < .30 else 'b' if b < .60 else 'a'
            if name == 'air_dispenser_end' and r < 5.8:
                c = '#' if r < 1.8 else '0' if r < 2.6 else 'p' if r > 5 and lit < .3 else 's' if lit > .75 and r < 4.6 else 'r' if lit > -.1 else 'q'
            if c:
                im.putpixel((x, y), KEY[c] + (255,))
    return im


def face(name):
    rng, im = random.Random(name), Image.new('RGBA', (16, 16))
    rows = FACES[name][1].strip('\n').split('\n')
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            grain = rng.randint(-3, 3) if c in '1234' else 0
            im.putpixel((x, y), tuple(max(0, min(255, v + grain)) for v in KEY[c]) + (255,))
    return turned(im, name)


def clamp(v):
    return max(0, min(255, int(v)))


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


def wave(x, y, t, terms):
    """Tileable in x, y and t: every term uses whole numbers of periods."""
    v = 0.0
    for kx, ky, kt, ph, amp in terms:
        v += amp * math.cos(2 * math.pi * (kx * x / 16 + ky * y / 16 + kt * t) + ph)
    return v


def air(size, frames, seed):
    """Pale gas: low-contrast drifting frost on a faint translucent veil. White-ish, tinted in game."""
    rng = random.Random(seed)
    terms = [(rng.randint(1, 2), rng.randint(0, 2), rng.choice((-1, 1)), rng.uniform(0, 6.28), 1.0)
             for _ in range(4)]
    im = Image.new('RGBA', (size, size * frames))
    px = im.load()
    for f in range(frames):
        for y in range(size):
            for x in range(size):
                v = wave(x * 16 / size, y * 16 / size, f / frames, terms) / 4
                a = clamp(70 + 40 * v)
                c = mix((200, 224, 240), (244, 250, 255), 0.5 + 0.5 * v)
                px[x, f * size + y] = c + (a,)
    return im


def main():
    for name, (folder, _) in FACES.items():
        face(name).save(os.path.join(folder, name + '.png'))
    for name, size, seed in (('liquid_o2_still', 16, 701), ('liquid_o2_flow', 32, 702)):
        air(size, 16, seed).save(os.path.join(AIR, name + '.png'))
        with open(os.path.join(AIR, name + '.png.mcmeta'), 'w', newline='\n') as f:
            json.dump({'animation': {'frametime': 3, 'interpolate': True}}, f, indent=2)
            f.write('\n')


if __name__ == '__main__':
    main()
