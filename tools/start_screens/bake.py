"""Bakes the pictures the start screens draw in the game, from the same kit as the design pictures.

    python tools/start_screens/bake.py            # all of them
    python tools/start_screens/bake.py earth name # some

What never changes is baked here (Earth's ground, the lettering, the small worlds); the light is computed by the shader
(sky.fsh), so it can move. Pictures with alpha are stored premultiplied, so their edges stay clean at any size.
"""
import math
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

import kit as k
import light

SKY = os.path.join(k.ROOT, 'modules/firstwindow/src/main/resources/com/ascension/firstwindow/sky')
GUI = os.path.join(k.ROOT, 'modules/startscreens/src/main/resources/assets/ascension_startscreens/textures/gui')

# The part of Earth's disc the camera can see, in shares of its radius (sky.fsh holds the same four numbers).
U0, U1, V0, V1 = -0.72, 0.72, 0.70, 1.0


def premultiplied(im):
    a = np.asarray(im.convert('RGBA'), np.float32)
    a[..., :3] *= a[..., 3:4] / 255
    return Image.fromarray((a + 0.5).astype(np.uint8))


def put(im, folder, name):
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, name + '.png')
    im.save(path, optimize=True)
    return os.path.relpath(path, k.ROOT), im.size, os.path.getsize(path)


def earth():
    """Earth's ground without light: colour in RGB (gamma 2.2), village lamps in alpha."""
    w, h, ss = 2592, 540, 2
    ys, xs = np.mgrid[0:h * ss, 0:w * ss].astype(np.float32)
    x = U0 + (xs + 0.5) / (w * ss) * (U1 - U0)
    y = V1 - (ys + 0.5) / (h * ss) * (V1 - V0)
    r2 = np.minimum(x * x + y * y, 0.9999)
    d = np.stack([x, y, np.sqrt(1 - r2)], -1) @ k.turn(216, 60)
    cell = k.blocks(d, 170)
    col, lamp_on = k.earth(cell)
    tilt = (k._hash(*[np.floor(cell[..., i] * 4000).astype(np.int64) for i in range(3)], 3) - 0.5) * 0.55
    col = np.clip(col * (1 + tilt)[..., None], 0, 1)
    spot = np.floor(d * light.R * 0.36).astype(np.int64)
    near = k.step(0.56, 0.74, k.fbm(d * 13, 2, 91))
    lamp = (k._hash(spot[..., 0], spot[..., 1], spot[..., 2], 9) > 1 - 0.16 * near) * (lamp_on[..., 0] / k.lin((255, 186, 96))[0])

    def smaller(a):
        return a.reshape((h, ss, w, ss) + a.shape[2:]).mean((1, 3))
    rgb = smaller(col) ** (1 / 2.2) * 255
    out = np.concatenate([rgb, smaller(lamp.astype(np.float32))[..., None] * 255], -1)
    return put(Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8), 'RGBA'), SKY, 'earth')


NAME_HEIGHT = 208                                          # the capitals, for a screen twice as tall as 1080


def name():
    """PROJECT ASCENSION. sky.fsh places it by its capitals: the numbers it needs are printed and kept in SkyPainter."""
    ui = k.Ui((2000, 420))
    left, right, bottom = k.name(ui, 30, 170, NAME_HEIGHT, light.PALE, light.GOLD, 'dawn')
    im = ui.img.resize(ui.size, Image.LANCZOS).crop((0, 0, int(right) + 30, int(bottom) + 30))
    print('name: capitals from y %d to %d, x %d to %d of %s' % (170, bottom, left, right, im.size))
    return put(premultiplied(im), SKY, 'name')


def phrase():
    ui = k.Ui((560, 80))
    ui.text(280, 40, 'Waking the worlds', 54, light.DIM, anchor='m')
    return put(premultiplied(ui.img.resize(ui.size, Image.LANCZOS)), SKY, 'phrase')


def sprite(paint, size):
    """A lit world on nothing: what is dark and outside the disc becomes see-through."""
    keep = k.W, k.H
    k.W, k.H = size
    try:
        img = np.zeros((k.H, k.W, 3), np.float32)
        disc = paint(img)
        rgb = np.asarray(k.develop(img), np.float32)
    finally:
        k.W, k.H = keep
    ys, xs = np.mgrid[0:size[1], 0:size[0]] + 0.5
    solid = np.clip(disc[2] - np.hypot(xs - disc[0], ys - disc[1]) + 0.5, 0, 1) if disc else np.zeros(size[::-1])
    alpha = np.maximum(solid, np.clip(rgb.max(-1) / 255 * 1.1, 0, 1))
    alpha[alpha < 0.012] = 0
    rgb[alpha == 0] = 0
    return Image.fromarray(np.dstack([np.minimum(rgb, alpha[..., None] * 255), alpha * 255 + 0.5]).astype(np.uint8), 'RGBA')


def road():
    """The other worlds of the title's sky, at twice their size at 1080 lines."""
    sun = (0.55, -0.62, 0.42)
    out = []

    def world(kind, r, **look):
        size = r * 2 + (int(r * 0.4) + 40)
        return sprite(lambda img: (k.planet(img, kind, size / 2, size / 2, r, sun, **look), (size / 2, size / 2, r))[1], (size, size))
    out.append(put(world('moon', 184, n=26, yaw=30, pitch=10, ambient=0.02, gain=1.2), SKY, 'moon'))
    out.append(put(world('burning', 88, n=22, yaw=-40, pitch=0, ambient=0.02, gain=1.3, lights=1.1), SKY, 'nether'))
    out.append(put(sprite(lambda img: k.belt(img, 160, 70, 124, count=420) is None or None, (320, 140)), SKY, 'end'))
    return out


def straight(im):
    """From premultiplied to plain alpha, with the edge's colour carried a little outwards, as Minecraft's GUI blends."""
    a = np.asarray(im, np.float32)
    alpha = a[..., 3]
    rgb = np.where(alpha[..., None] > 0, a[..., :3] * 255 / np.maximum(alpha[..., None], 1), 0)
    for _ in range(3):
        known = (rgb.sum(-1) > 0).astype(np.float32)
        total, near = np.zeros_like(rgb), np.zeros_like(known)
        for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            total += np.roll(rgb * known[..., None], (dy, dx), (0, 1))
            near += np.roll(known, (dy, dx), (0, 1))
        rgb = np.where(known[..., None] > 0, rgb, total / np.maximum(near, 1)[..., None])
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), alpha]).astype(np.uint8), 'RGBA')


KINDS = {'earth': 'earth', 'moon': 'moon', 'nether': 'burning'}


def ball(name):
    """A world beside its name: 200 pixels, drawn at 40 to 120."""
    size, r = 200, 94

    def paint(img):
        k.planet(img, KINDS[name], size / 2, size / 2, r, (-0.55, 0.55, 0.62), n=24, yaw=20, pitch=-14, ambient=0.03, gain=1.2)
        return size / 2, size / 2, r
    return put(straight(sprite(paint, (size, size))), GUI, 'ball_' + name)


def balls():
    out = [ball(name) for name in KINDS]
    out.append(put(straight(sprite(lambda img: k.belt(img, 100, 100, 92, count=300, tilt=0.42) is None or None, (200, 200))), GUI, 'ball_end'))

    def between(img):
        k.planet(img, 'earth', 66, 132, 56, (-0.55, 0.55, 0.62), n=20, yaw=20, pitch=-14, ambient=0.03, gain=1.2)
        k.planet(img, 'moon', 152, 48, 28, (-0.55, 0.55, 0.62), n=16, yaw=20, pitch=-14, ambient=0.03, gain=1.2)
        return 66, 132, 56
    out.append(put(straight(sprite(between, (200, 200))), GUI, 'ball_space'))
    return out


def view(name):
    """A world filling half the sky: 1200 pixels, as large as the design sheet shows it."""
    size, r = 1200, 540
    look = {'earth': dict(n=100, yaw=150, pitch=-24, gain=1.25), 'moon': dict(n=88, yaw=-20, pitch=12, gain=1.15),
            'nether': dict(n=80, yaw=-40, pitch=0, gain=1.3)}[name]

    def paint(img):
        k.planet(img, KINDS[name], size / 2, size / 2, r, (-0.66, 0.42, 0.52), ambient=0.012, **look)
        return size / 2, size / 2, r
    return put(straight(sprite(paint, (size, size))), GUI, 'view_' + name)


def view_end():
    return put(straight(sprite(lambda img: k.belt(img, 600, 600, 540, count=2600, tilt=0.34) is None or None, (1200, 1200))), GUI, 'view_end')


def panels():
    """Stretched panels at eight times their size in the GUI, so their corners stay round at every scale."""
    from PIL import ImageDraw
    k_, out = 8, []

    def panel(name, side, radius, fill, edge=None, width=0.0):
        big = Image.new('RGBA', (side * k_ * 4, side * k_ * 4), (edge or fill)[:3] + (0,))
        ImageDraw.Draw(big).rounded_rectangle([0, 0, big.width - 1, big.height - 1], radius * k_ * 4, fill=fill, outline=edge,
                                              width=int(width * k_ * 4))
        out.append(put(big.resize((side * k_, side * k_), Image.LANCZOS), GUI + '/sprites', name))
        with open(os.path.join(GUI, 'sprites', name + '.png.mcmeta'), 'w', newline='\n') as f:
            f.write('{ "gui": { "scaling": { "type": "nine_slice", "width": %d, "height": %d, "border": %d } } }\n' % (side, side, radius + 1))
    panel('row_chosen', 16, 4, (30, 42, 66, 205), light.GOLD + (215,), 0.6)
    panel('row_focused', 16, 4, (38, 52, 80, 225), light.GOLD + (255,), 1.0)
    panel('row_pointed', 16, 4, (30, 42, 66, 120))
    panel('gold', 16, 3, light.GOLD + (255,))
    panel('gold_lit', 16, 3, (255, 222, 170, 255))
    panel('gold_off', 16, 3, (58, 62, 74, 200))
    play = Image.new('RGBA', (512, 512), (255, 255, 255, 0))
    d = ImageDraw.Draw(play)
    d.ellipse([0, 0, 511, 511], fill=(8, 12, 22, 190))
    d.polygon([(196, 148), (196, 364), (380, 256)], fill=(255, 255, 255, 255))
    out.append(put(play.resize((64, 64), Image.LANCZOS), GUI + '/sprites', 'play'))
    ring = Image.new('RGBA', (1024, 1024), light.GOLD + (0,))
    ImageDraw.Draw(ring).ellipse([8, 8, 1015, 1015], outline=light.GOLD + (255,), width=40)
    out.append(put(ring.resize((256, 256), Image.LANCZOS), GUI, 'ring'))
    return out


def view_job(name):
    return lambda: view(name)


JOBS = {'earth': earth, 'name': name, 'phrase': phrase, 'road': road, 'balls': balls, 'panels': panels, 'view_end': view_end,
        **{'view_' + x: view_job(x) for x in KINDS}}


def run(job):
    done = JOBS[job]()
    return done if isinstance(done, list) else [done]


if __name__ == '__main__':
    wanted = sys.argv[1:] or list(JOBS)
    with ProcessPoolExecutor(4) as pool:
        for results in pool.map(run, wanted):
            for path, size, weight in results:
                print('%-100s %s %d KB' % (path, size, weight // 1024))
