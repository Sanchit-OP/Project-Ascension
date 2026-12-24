"""Authoring helper for the smaller things in the skies: the sun through the burning world's haze, and the blank that hides
vanilla's moon. The planets' faces are tools/generate-planet-faces.py. No build or runtime dependency.

Run from the repository root:  python tools/generate-sky-art.py
Needs Pillow. Rewrites nether_sun.png under modules/worlds/src/main/resources/assets/ascension_worlds/textures/environment/
and the blank vanilla moon override, so hand edits to those are lost on the next run -- edit this file instead.

The blank override: minecraft:textures/environment/moon_phases.png, fully transparent at vanilla's
size, so vanilla's additively blended moon adds nothing and ours (ascension_sky/overworld.json) is
the only Moon over Earth. Nothing of vanilla's image is read or copied; this file only makes an
empty one.
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'modules/worlds/src/main/resources/assets/ascension_worlds/textures/environment')
VANILLA_OUT = os.path.join(ROOT, 'modules/worlds/src/main/resources/assets/minecraft/textures/environment')
# Vanilla's moon_phases.png is a 4 x 2 grid of 32 px phases; the blank keeps that size so the UVs
# vanilla computes still land inside it.
VANILLA_MOON_SIZE = (128, 64)

SIZE = 64

# The sun through the burning world's smoke: the dim red sun the Archive's Ring on Ash mural shows
# over Planet 3, now hanging in its sky (ascension_sky/the_nether.json).
N_SUN = [(52, 14, 6), (92, 30, 12), (124, 48, 20), (148, 70, 34)]


class Noise3:
    """Seeded 3D value noise with smoothstep interpolation; enough for continents and clouds."""

    def __init__(self, seed):
        rng = random.Random(seed)
        self.perm = list(range(256))
        rng.shuffle(self.perm)
        self.perm += self.perm
        self.values = [rng.random() for _ in range(256)]

    def _lattice(self, x, y, z):
        return self.values[self.perm[(self.perm[(self.perm[x & 255] + y) & 255] + z) & 255]]

    def at(self, x, y, z):
        xi, yi, zi = math.floor(x), math.floor(y), math.floor(z)
        xf, yf, zf = x - xi, y - yi, z - zi
        sx, sy, sz = (t * t * (3 - 2 * t) for t in (xf, yf, zf))

        def lerp(a, b, t):
            return a + (b - a) * t

        c = [[[self._lattice(xi + i, yi + j, zi + k) for k in (0, 1)] for j in (0, 1)] for i in (0, 1)]
        x00 = lerp(c[0][0][0], c[1][0][0], sx)
        x10 = lerp(c[0][1][0], c[1][1][0], sx)
        x01 = lerp(c[0][0][1], c[1][0][1], sx)
        x11 = lerp(c[0][1][1], c[1][1][1], sx)
        return lerp(lerp(x00, x10, sy), lerp(x01, x11, sy), sz)

    def fbm(self, x, y, z, octaves=4):
        total, amplitude, frequency, norm = 0.0, 1.0, 1.0, 0.0
        for _ in range(octaves):
            total += amplitude * self.at(x * frequency, y * frequency, z * frequency)
            norm += amplitude
            amplitude *= 0.5
            frequency *= 2.0
        return total / norm


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def nether_sun():
    """The sun from inside the burning world's haze, as the sun looks through wildfire smoke: a flat,
    dull red disc with almost no limb, crossed by a couple of faint wisps. Drawn by adding light
    (the sky file's `additive`), so its rim fades out through alpha and the wisps let the haze
    colour through."""
    smoke = Noise3(404)
    img = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    for py in range(SIZE):
        for px in range(SIZE):
            u = (px + 0.5) / SIZE * 2 - 1
            v = 1 - (py + 0.5) / SIZE * 2
            r = math.hypot(u, v)
            if r > 1:
                continue
            t = 1 - r * r * 0.35
            colour = mix(N_SUN[2], N_SUN[3], max(0.0, (t - 0.75) / 0.25))
            alpha = 1.0 if r < 0.9 else max(0.0, (1 - r) / 0.1)
            wisp = smoke.fbm(u * 0.9 + 3, v * 3.2 + 1, 2.0, 2)
            alpha *= 1 - 0.2 * min(1.0, max(0.0, (wisp - 0.55) / 0.1))
            img.putpixel((px, py), colour + (int(255 * alpha),))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(VANILLA_OUT, exist_ok=True)
    nether_sun().save(os.path.join(OUT, 'nether_sun.png'))
    print('wrote nether_sun.png')
    Image.new('RGBA', VANILLA_MOON_SIZE, (0, 0, 0, 0)).save(os.path.join(VANILLA_OUT, 'moon_phases.png'))
    print('wrote the blank minecraft:textures/environment/moon_phases.png')


if __name__ == '__main__':
    main()
