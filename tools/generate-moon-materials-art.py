"""Authoring helper for the worlds module's raw materials: the Moon's stones, raw and polished, with the
blockstates that lay several pictures of one stone at random, Earth's titanium ore, and the gateway key.
Helium has its own script, and so have the things carried (generate-worlds-item-art.py). No build or
runtime dependency.

Run from the repository root:  python tools/generate-moon-materials-art.py
Needs Pillow. Rewrites every PNG it owns under
modules/worlds/src/main/resources/assets/ascension_worlds/textures/ and a contact sheet under
design/moon-materials/, so hand edits to those PNGs are lost on the next run -- edit this file.

Palettes and helpers are imported from tools/generate-gateway-art.py, not copied: the raw
anorthosite and basalt here and the bricks the gateway is dressed from must stay one material.

Everything is original procedural or hand-placed pixel art (docs/technical/moon-materials-art.md).
Nothing is traced or sampled from vanilla or any other pack; vanilla is only the yardstick for
tone (an Earth ore that spawns in the deepslate band should sit at deepslate's brightness).
"""
import importlib.util
import json
import math
import os
import random

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location('gateway_art', os.path.join(HERE, 'generate-gateway-art.py'))
art = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(art)

BASALT, ANORTH, FLECK, TEAL = art.BASALT, art.ANORTH, art.FLECK, art.TEAL
mix, shade, new, save = art.mix, art.shade, art.new, art.save
DESIGN = os.path.join(art.ROOT, 'design/moon-materials')

# Regolith is neither of the rocks it is ground from: a neutral grey, between pale highland and
# dark mare, so the surface reads as one dust over both.
REGOLITH = [(84, 83, 83), (106, 105, 104), (127, 126, 124), (147, 146, 143), (166, 165, 161), (188, 186, 181)]
# Earth's deep band: a neutral layered grey at deepslate's brightness, where titanium spawns.
DEEP = [(38, 38, 41), (54, 54, 57), (71, 71, 74), (88, 88, 91), (106, 106, 109), (126, 126, 130)]
# Titanium: cold silver with the blue-violet of anodised metal.
TITAN = [(58, 58, 82), (104, 108, 140), (150, 156, 188), (196, 202, 226), (238, 242, 255)]
TINTS = [(150, 128, 204), (112, 168, 214)]


def ramp(pal, v):
    """Continuous lookup: v in 0..1 across the whole palette."""
    v = max(0.0, min(1.0, v)) * (len(pal) - 1)
    i = min(int(v), len(pal) - 2)
    return mix(pal[i], pal[i + 1], v - i)


def tile_noise(rng, cells):
    """Smooth 0..1 noise that wraps at 16 px: a cells x cells lattice, cosine-interpolated."""
    g = [[rng.random() for _ in range(cells)] for _ in range(cells)]
    out = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            fx, fy = x * cells / 16, y * cells / 16
            x0, y0 = int(fx), int(fy)
            tx = (1 - math.cos((fx - x0) * math.pi)) / 2
            ty = (1 - math.cos((fy - y0) * math.pi)) / 2
            a, b = g[y0 % cells][x0 % cells], g[y0 % cells][(x0 + 1) % cells]
            c, d = g[(y0 + 1) % cells][x0 % cells], g[(y0 + 1) % cells][(x0 + 1) % cells]
            out[y][x] = (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty
    return out


def wrap(x, y):
    return x % 16, y % 16


# --- the three stones ---------------------------------------------------------------------

def relief(high, strength):
    """Light and shade over a height map that wraps at 16 px, lit from the top left, as every picture of ours is."""
    return [[strength * (.55 * (high[y][x] - high[y][x - 1]) + .83 * (high[y][x] - high[y - 1][x])) for x in range(16)] for y in range(16)]


def paint(palette, value, steps):
    """A picture from brightness, 0 to 1, in a few tones only: a pixel then belongs to a patch and not to noise."""
    img = new()
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = ramp(palette, round(value[y][x] * steps) / steps) + (255,)
    return img


def level(value, middle):
    """Every tile of one ground equally bright on the whole, or neighbours would show as a chessboard from afar."""
    off = middle - sum(map(sum, value)) / 256
    return [[v + off for v in row] for row in value]


def regolith(rng, feature=None):
    """The surface of the whole planet: powder ground out of rock by four billion years of small impacts. Soft clumps, hardly any
    contrast. Three tiles are powder alone and are laid at random, turned at random; the rarer ones carry a `feature`."""
    clump, fine = tile_noise(rng, 8), tile_noise(rng, 16)
    high = [[.62 * clump[y][x] + .38 * fine[y][x] for x in range(16)] for y in range(16)]
    marks = {}
    if feature == 'crater':                                # where a pebble from space came down, a hand wide
        cx, cy, r = rng.uniform(6, 10), rng.uniform(6, 10), rng.uniform(2.6, 3.6)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + .5 - cx, y + .5 - cy) / r
                high[y][x] += -.95 * max(0, 1 - d * d) + .42 * math.exp(-((d - 1.15) / .22) ** 2)
    elif feature == 'stones':
        for _ in range(3):
            x, y = rng.randrange(2, 13), rng.randrange(2, 13)
            wide = rng.choice((1, 2))
            for i in range(wide + 1):
                marks[x + i, y], marks[x + i, y + 1] = .98 if i == 0 else .86, .60
                marks[x + i + 1, y + 2] = .14
    light = relief(high, .34)
    value = [[.52 + light[y][x] + .10 * (clump[y][x] - .5) for x in range(16)] for y in range(16)]
    value = level(value, .52)
    for (x, y), v in marks.items():
        value[y % 16][x % 16] = v
    return paint(REGOLITH, value, 12)


def anorthosite(rng):
    """Highland rock: impact breccia. Pale feldspar clasts, broken and re-cemented by four billion
    years of impacts, in a thin grey matrix -- not vanilla diorite's salt-and-pepper."""
    img = new()
    px = img.load()
    seeds = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.choice((0.56, 0.62, 0.68, 0.74, 0.80)))
             for _ in range(12)]

    def tdist(ax, ay, bx, by):
        dx = min(abs(ax - bx), 16 - abs(ax - bx))
        dy = min(abs(ay - by), 16 - abs(ay - by))
        return math.hypot(dx, dy)

    for y in range(16):
        for x in range(16):
            ds = sorted((tdist(x + 0.5, y + 0.5, sx, sy), tone) for sx, sy, tone in seeds)
            (d1, tone), (d2, _) = ds[0], ds[1]
            if d2 - d1 < 0.6:
                c = ramp(ANORTH, 0.44 + rng.uniform(-0.04, 0.04))        # matrix seam
            else:
                c = ramp(ANORTH, tone + rng.uniform(-0.04, 0.04))
            r = rng.random()
            if r < 0.015:
                c = mix(BASALT[4], ANORTH[1], 0.6)                        # pyroxene grain
            elif r < 0.045:
                c = mix(c, FLECK, 0.5)                                    # feldspar glint
            px[x, y] = c + (255,)
    return img


def moon_basalt(rng):
    """Mare rock: fine-grained and full of holes, frozen gas bubbles from when the seas were lava. Each hole is dark on the side the light
    comes over and lit on the far lip. Vanilla basalt's columns are a thing of Earth."""
    clump, fine = tile_noise(rng, 5), tile_noise(rng, 16)
    high = [[.45 * clump[y][x] + .30 * fine[y][x] for x in range(16)] for y in range(16)]
    dark = [[0.0] * 16 for _ in range(16)]
    holes = []
    while len(holes) < 9:
        r = rng.choice((.8, .8, .9, 1.3, 1.5, 2.1)) if len(holes) else 2.2
        x, y = rng.uniform(0, 16), rng.uniform(0, 16)
        if all(math.hypot(min(abs(x - a), 16 - abs(x - a)), min(abs(y - b), 16 - abs(y - b))) > r + q + 1.2 for a, b, q in holes):
            holes.append((x, y, r))
    for hx, hy, r in holes:
        for y in range(16):
            for x in range(16):
                dx, dy = (x + .5 - hx + 8) % 16 - 8, (y + .5 - hy + 8) % 16 - 8
                d = math.hypot(dx, dy * 1.15) / r
                if d < 1:
                    high[y][x] -= .9 * (1 - d * d)
                    dark[y][x] = .24 - .17 * (dx + dy) / r     # its near wall is in shadow
                elif d < 1 + 1.0 / r and dx + dy > 0:
                    dark[y][x] = -.11                          # its far lip catches the light
    light = relief(high, .30)
    value = level([[.47 + light[y][x] + .10 * (clump[y][x] - .5) - dark[y][x] for x in range(16)] for y in range(16)], .44)
    img = paint(BASALT, value, 12)
    px = img.load()
    for _ in range(2):                                         # laths of pale feldspar
        x, y = rng.randrange(16), rng.randrange(16)
        px[wrap(x, y)] = px[wrap(x + 1, y - 1)] = mix(BASALT[4], ANORTH[1], .08) + (255,)
    return img


def polished_basalt(rng):
    """The same rock cut and honed: the holes are flat dark flecks now, and light lies across it in one soft band."""
    fine = tile_noise(rng, 16)
    value = [[.42 + .05 * (fine[y][x] - .5) + .07 * math.exp(-((x + y - 13) / 4.0) ** 2) for x in range(16)] for y in range(16)]
    for _ in range(rng.choice((2, 3, 4))):
        x, y, wide = rng.randrange(2, 12), rng.randrange(2, 13), rng.randrange(3)
        for i in range(wide):
            value[y][x + i] = .30
        value[y + (wide > 1)][x + wide // 2] = .27
    for i in range(16):                                        # a narrow worked edge
        value[0][i], value[i][0] = .66, .62
        value[15][i], value[i][15] = .16, .20
    value[0][15] = value[15][0] = .40
    return paint(BASALT, value, 14)


# --- ores ----------------------------------------------------------------------------------

def deep_stone(rng):
    """Earth's deep band, our own: beds of rock pressed flat and broken into shards, each lit along its top, dark in the gap under it. As bright as
    the deepslate it is set in (measured: 80 of 255), or an ore would show as a dark square in the wall."""
    fine = tile_noise(rng, 16)
    value = [[0.0] * 16 for _ in range(16)]
    y0 = 0
    for tall in (3, 2, 3, 3, 2, 3):
        x = rng.randrange(16)
        lengths = rng.choice(((5, 4, 7), (6, 3, 3, 4), (4, 6, 6), (3, 5, 4, 4)))
        for long in lengths:
            tone, drop = .54 + rng.uniform(-.13, .13), rng.choice((0, 0, 1))
            for i in range(long):
                for k in range(tall):
                    v = tone + (.13 if k == 0 else -.24 if k == tall - 1 else 0) - (.17 if i == long - 1 else 0) + (.04 if i == 0 else 0)
                    at = wrap(x + i, y0 + k + (drop if i > long // 2 else 0))
                    value[at[1]][at[0]] = v
            x += long
        y0 += tall
    value = [[v + .16 * (f - .5) for v, f in zip(row, noise)] for row, noise in zip(value, fine)]
    return paint(DEEP, level(value, .48), 12)


# Broken plates of metal: W where the light strikes, L and s across the face, v on the side turned away, b and p the metal's own blue and violet,
# k the shadow it throws on the rock.
PLATES = [['.WWs.', 'WLsvk', 'Lbsvk', '.pvk.'],
          ['..Ws.', '.WLvk', 'WLbvk', 'spvk.', '.kk..'],
          ['WLs.', 'Lpvk', '.kk.']]


def titanium_ore(rng):
    """Plates of silver metal, blue and violet where they turn from the light, in deepslate-dark strata: titanium spawns at y -64..0, the deep
    band, so a stone-grey host would look wrong where it is found."""
    img = deep_stone(rng)
    px = img.load()
    tone = {'W': TITAN[4], 'L': TITAN[3], 's': TITAN[2], 'v': TITAN[1], 'k': DEEP[0], 'b': mix(TITAN[2], TINTS[1], .7), 'p': mix(TITAN[2], TINTS[0], .7)}
    for plate, x0, y0 in ((0, 0, 1), (1, 9, 0), (1, 5, 6), (2, 11, 7), (0, 2, 11), (2, 10, 13), (2, 14, 4)):
        for y, row in enumerate(PLATES[plate]):
            for x, c in enumerate(row):
                if c != '.':
                    px[wrap(x0 + x, y0 + y)] = tone[c] + (255,)
    return img


# --- items ---------------------------------------------------------------------------------

def outline_and_shade(mask, light, mid, dark, edge):
    """Pixel-art finish for a filled shape: lit where it faces up-left, shadowed where it faces
    down-right, and a one-pixel outline around the outside."""
    img = new()
    px = img.load()
    for (x, y) in mask:
        ul = (x - 1, y) not in mask or (x, y - 1) not in mask
        dr = (x + 1, y) not in mask or (x, y + 1) not in mask
        px[x, y] = (light if ul and not dr else dark if dr and not ul else mid) + (255,)
    for x in range(16):
        for y in range(16):
            if (x, y) not in mask and any((x + dx, y + dy) in mask
                                          for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = edge + (255,)
    return img


def gateway_key():
    """The Moon boss's drop, in the network's own language: a pale stone key whose bow is the
    gateway's floating eye, with a teal pupil and a run of rune inlay down the shaft."""
    body = set()
    cx, cy, r = 4, 4, 3.6
    for y in range(16):
        for x in range(16):
            d = abs(x + 0.5 - cx - 0.5) + abs(y + 0.5 - cy - 0.5)
            if r - 1.6 <= d <= r:
                body.add((x, y))                                     # hollow diamond bow
    for i in range(7, 15):                                           # shaft, two wide, diagonal
        body.add((i, i))
        body.add((i - 1, i))
    for i in (10, 13):                                               # bit: two teeth
        body.add((i - 2, i + 1))
        body.add((i - 3, i + 2))
    img = outline_and_shade(body, ANORTH[5], ANORTH[3], ANORTH[1], (40, 40, 46))
    px = img.load()
    for (x, y) in ((4, 4), (5, 4), (4, 5), (5, 5)):                  # pupil
        px[x, y] = TEAL[3] + (255,)
    px[4, 4] = TEAL[5] + (255,)
    for (x, y) in ((4, 3), (3, 4), (6, 5), (5, 6)):
        px[x, y] = TEAL[1] + (255,)
    for i in (8, 10, 12):                                            # rune inlay on the shaft
        px[i, i] = TEAL[2] + (255,)
    return img


# --- one block, several pictures ---------------------------------------------------------------

def several(put, block, turned, fixed):
    """Writes a block's pictures, a model for each, and the blockstate that lets the game pick one by where the block stands. `turned` ones may
    lie any way round and are common; `fixed` ones hold light and shade that must not turn. The first picture keeps the block's plain name,
    so the item, and anything else that asks for `block/<name>`, is unchanged."""
    choices = []
    for k, img in enumerate(turned + fixed):
        name = block if k == 0 else f'{block}_{k}'
        put(f'block/{name}.png', img)
        write_json(f'models/block/{name}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'ascension_worlds:block/{name}'}})
        model = {'model': f'ascension_worlds:block/{name}'}
        if k < len(turned):
            choices += [{**model, **({'y': y} if y else {}), 'weight': 8} for y in (0, 90, 180, 270)]
        else:
            choices.append({**model, 'weight': 2} if turned else model)
    write_json(f'blockstates/{block}.json', {'variants': {'': choices}})


def write_json(rel, what):
    with open(os.path.join(os.path.dirname(art.TEX), rel), 'w', newline='\n') as f:
        json.dump(what, f, indent=2)
        f.write('\n')


# --- contact sheet -------------------------------------------------------------------------

def main():
    made = {}

    def put(rel, img):
        save(img, rel)
        made[rel] = img

    dust = [regolith(random.Random(s)) for s in (31, 32, 33)]
    rare = [regolith(random.Random(41), 'crater'), regolith(random.Random(42), 'crater'), regolith(random.Random(51), 'stones')]
    several(put, 'moon_regolith', dust, rare)
    put('block/anorthosite.png', anorthosite(random.Random(12)))
    several(put, 'moon_basalt', [], [moon_basalt(random.Random(s)) for s in (61, 62, 63, 64)])
    several(put, 'polished_moon_basalt', [], [polished_basalt(random.Random(s)) for s in (71, 72, 73)])
    put('block/titanium_ore.png', titanium_ore(random.Random(15)))
    put('item/gateway_key.png', gateway_key())

    art.sheet(list(made.items()), os.path.join(DESIGN, 'textures.png'))
    in_context(made)
    for rel in made:
        print('wrote', rel)


def in_context(made, n=6, scale=2):
    """Each stone tiled n x n as the game lays it (repeats are what a cliff face shows), then each
    ore as a vein in its own deep-band host. Only this file's art, so it is safe to commit."""
    from PIL import Image

    def patch(tile_of):
        img = Image.new('RGBA', (16 * n, 16 * n))
        for i in range(n):
            for j in range(n):
                img.paste(tile_of(i, j), (i * 16, j * 16))
        return img.resize((16 * n * scale, 16 * n * scale), Image.NEAREST)

    host = deep_stone(random.Random(15))
    vein = {(2, 2), (3, 2), (3, 3), (2, 4), (4, 3)}
    rng = random.Random(9)
    dust = [made[f'block/moon_regolith{t}.png'] for t in ('', '_1', '_2')]
    rare = [made[f'block/moon_regolith_{k}.png'] for k in (3, 4, 5)]
    sea = [made[f'block/moon_basalt{t}.png'] for t in ('', '_1', '_2', '_3')]
    ground = lambda i, j: rng.choice(rare) if rng.random() < .06 else rng.choice(dust).rotate(90 * rng.randrange(4))
    panels = [patch(ground), patch(lambda i, j: made['block/anorthosite.png']), patch(lambda i, j: rng.choice(sea))]
    for ore in ('block/titanium_ore.png',):
        panels.append(patch(lambda i, j, ore=ore: made[ore] if (i, j) in vein else host))
    gap = 12
    out = Image.new('RGBA', (sum(p.width for p in panels) + gap * (len(panels) - 1), panels[0].height),
                    (24, 26, 34, 255))
    x = 0
    for p in panels:
        out.paste(p, (x, 0))
        x += p.width + gap
    out.save(os.path.join(DESIGN, 'in-context.png'))


if __name__ == '__main__':
    main()
