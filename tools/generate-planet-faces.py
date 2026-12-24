"""The planets' faces as they hang in space and in each other's skies: 1024 x 1024, without light on them (docs/technical/worlds-api.md).

Run from the repository root:  python tools/generate-planet-faces.py          writes the pictures and design/sky/planets.png
                               python tools/generate-planet-faces.py --check  says whether the written ones are up to date

All ours: the worlds are the seeded ones First Light's screens show (tools/start_screens/kit.py), so the planet on the start screen is
the planet you fly to. A face is a square whose inscribed circle is the disc; the game puts the sun's light, the air's rim and the
sunset on it (FaceLight.java), so nothing here is shaded. What a world lights by itself, Earth's villages and the burning world's lava,
is a second picture whose alpha is its strength.
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'start_screens'))
import kit as k  # noqa: E402

SIZE = 1024
SMOOTH = 2                                                # drawn this many times larger, then averaged
OUT = os.path.join(k.WORLDS_TEX, 'environment')
SHEET = os.path.join(k.ROOT, 'design', 'sky', 'planets.png')

# name: the kit's world, the side it shows (yaw, pitch), blocks along a quarter of it, how much one block differs from the next
FACES = {
    'earth': ('earth', 180, 25, 84, 0.10),
    'moon': ('moon', 315, 10, 72, 0.08),
    'nether': ('burning', 45, 0, 72, 0.12),
}
AIRS = {'earth': (111, 180, 255), 'moon': None, 'nether': (178, 74, 38)}
GLOWS = {'earth': 'earth_lights', 'nether': 'nether_glow'}


def smaller(a):
    return a.reshape((SIZE, SMOOTH, SIZE, SMOOTH) + a.shape[2:]).mean((1, 3))


def sphere():
    """The direction each texel shows. Past the disc's edge the edge is carried outward, so no corner bleeds into it."""
    at = (np.arange(SIZE * SMOOTH, dtype=np.float32) + 0.5) / (SIZE * SMOOTH) * 2 - 1
    u, v = np.meshgrid(at, -at)
    r = np.sqrt(u * u + v * v)
    s = np.minimum(1.0, 0.9995 / np.maximum(r, 1e-6))
    u, v = u * s, v * s
    return np.stack([u, v, np.sqrt(np.maximum(0, 1 - u * u - v * v))], -1).astype(np.float32)


def face(name):
    """The world's ground and its own light, in linear space."""
    kind, yaw, pitch, n, grain = FACES[name]
    d = sphere() @ k.turn(yaw, pitch)
    cell = k.blocks(d, n)
    col, own = k.SURFACE[kind](cell)
    tilt = (k._hash(*[np.floor(cell[..., i] * 4000).astype(np.int64) for i in range(3)], 3) - 0.5) * grain * 2
    col = col * (1 + tilt)[..., None]
    if kind == 'earth':                                   # villages: small lamps in groups, on land, not under clouds
        spot = np.floor(d * SIZE * 0.13).astype(np.int64)
        near = k.step(0.56, 0.74, k.fbm(d * 13, 2, 91))
        own = own * (k._hash(spot[..., 0], spot[..., 1], spot[..., 2], 9) > 1 - 0.16 * near)[..., None]
    return smaller(col), smaller(own)


def srgb(a):
    return np.clip(np.clip(a, 0, 1) ** (1 / 2.2) * 255 + 0.5, 0, 255).astype(np.uint8)


def glow_picture(own):
    """Its colour at full strength, its strength in the alpha."""
    strength = own.max(-1)
    colour = own / np.maximum(strength, 1e-6)[..., None]
    return Image.fromarray(np.dstack([srgb(colour) * (strength > 0.002)[..., None], srgb(strength) * (strength > 0.002)]), 'RGBA')


def lit(col, own, air, sun, ambient=0.012):
    """What FaceLight.java makes of a face, for the sheet and for tuning."""
    d = sphere().reshape(SIZE, SMOOTH, SIZE, SMOOTH, 3)[:, 0, :, 0]
    ndl = d @ k.unit(sun)
    day = k.step(-0.06, 0.55, ndl) * np.clip(ndl * 1.15 + 0.12, 0, 1) * 1.2
    body = col * (ambient + day)[..., None]
    if air is not None:
        rim = (1 - d[..., 2]) ** 3.2
        body = body * (1 - 0.6 * rim)[..., None] + k.lin(air) * (rim * k.step(-0.12, 0.5, ndl) * 0.95)[..., None]
        body = body + k.lin((255, 116, 52)) * (np.exp(-((ndl - 0.02) / 0.075) ** 2) * 0.17 * (0.35 + rim))[..., None]
    body = body + own * (1 - k.step(-0.12, 0.10, ndl))[..., None]
    at = (np.arange(SIZE) + 0.5) / SIZE * 2 - 1
    inside = np.hypot(*np.meshgrid(at, at)) <= 1
    return np.dstack([srgb(body), inside * 255]).astype(np.uint8)


def world(name):
    """One planet's pictures and, for the sheet, the planet by day and by night. In a process of its own: the noise is slow."""
    col, own = face(name)
    files = {name: Image.fromarray(srgb(col), 'RGB')}
    if name in GLOWS:
        files[GLOWS[name]] = glow_picture(own)
    balls = [Image.fromarray(lit(col, own, AIRS[name], sun), 'RGBA').resize((500, 500), Image.LANCZOS)
             for sun in ((-0.55, 0.45, 0.70), (-0.80, 0.25, -0.55))]
    return files, balls


def main():
    check = '--check' in sys.argv
    sheet = Image.new('RGBA', (3 * 520, 2 * 520), (4, 5, 9, 255))
    stale = []
    out = {}
    with ProcessPoolExecutor(len(FACES)) as pool:
        for i, (files, balls) in enumerate(pool.map(world, FACES)):
            out.update(files)
            for j, ball in enumerate(balls):
                sheet.paste(ball, (10 + 520 * i, 10 + 520 * j), ball)
    for name, picture in out.items():
        path = os.path.join(OUT, name + '.png')
        if check:
            if not os.path.exists(path) or np.abs(np.asarray(Image.open(path), int) - np.asarray(picture, int)).max() > 1:
                stale.append(name)
        else:
            picture.save(path, optimize=True)
            print(name, picture.size, picture.mode, os.path.getsize(path) // 1024, 'KB')
    if check:
        print('planet faces: ' + ('out of date: ' + ', '.join(stale) if stale else f'{len(out)} up to date'))
        sys.exit(1 if stale else 0)
    sheet.convert('RGB').save(SHEET, optimize=True)


if __name__ == '__main__':
    main()
