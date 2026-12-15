#!/usr/bin/env python3
"""YouTube thumbnails for the teaser, composed from our own takes (2026-12-15).

  python tools/trailer/thumbnails.py            # writes build/trailer/teaser/thumb-*.jpg

Sanchit: the first try (the Dragon) did not say "Minecraft" enough. These lead with what reads as Minecraft at a glance
(the player in iron armour, pillagers and a ravager, a mesa and sand, the blocky ship) and pair it with space. Every
picture is a real frame of a take, nothing pasted in (planets cut out of space shots looked fake in a day sky); the type
is Barlow (OFL). Three designs:
  liftoff  the ship lifting off the desert, the mesa behind it
  journey  the ship lifting off on the left, the ship flying at the Moon on the right, a bright diagonal seam
  fight    the fight in the desert on the left, the ship at the Moon on the right
"""
import os
import subprocess
import sys

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from common import CREAM, FONT_REGULAR, FONT_SEMIBOLD, OUT, ROOT, TEAL, tool  # noqa: E402

TAKES = os.path.join(ROOT, 'run', 'client', 'camera-takes')
DEST = os.path.join(OUT, 'teaser')
TW, TH = 1280, 720


def frame(take, t):
    """A full-size frame of a take, with any black strip along the foot trimmed and 16:9 kept."""
    png = os.path.join(DEST, '_frame.png')
    subprocess.run([tool('ffmpeg'), '-v', 'error', '-y', '-ss', str(t), '-i', os.path.join(TAKES, take + '.mkv'),
                    '-frames:v', '1', png], check=True)
    img = Image.open(png).convert('RGB')
    img.load()
    os.remove(png)
    g = img.convert('L')
    bottom = img.height
    while bottom > img.height * 0.8 and max(g.crop((0, bottom - 1, img.width, bottom)).getdata()) < 12:
        bottom -= 1
    w = round(bottom * 16 / 9)
    return img.crop(((img.width - w) // 2, 0, (img.width - w) // 2 + w, bottom))


def grade(img):
    return ImageEnhance.Contrast(ImageEnhance.Color(img).enhance(1.3)).enhance(1.12)


def title(base, x, y, anchor, sub='MINECRAFT SPACE MODPACK', size=104):
    """The name in two lines with a dark glow behind it, and one line under it."""
    big, small = ImageFont.truetype(FONT_SEMIBOLD, size), ImageFont.truetype(FONT_SEMIBOLD, int(size * 0.4))
    lines = [('PROJECT', big, y, CREAM), ('ASCENSION', big, y + size * 0.98, CREAM),
             (sub, small, y + size * 0.98 + size * 0.62, TEAL)]
    glow = Image.new('RGBA', base.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for text, f, yy, _ in lines:
        gd.text((x, yy), text, font=f, fill=(0, 0, 0, 235), anchor=anchor, stroke_width=12)
    base = Image.alpha_composite(base, glow.filter(ImageFilter.GaussianBlur(10)))
    d = ImageDraw.Draw(base)
    for text, f, yy, col in lines:
        d.text((x, yy), text, font=f, fill=col, anchor=anchor, stroke_width=2, stroke_fill=(10, 10, 20))
    return base


def save(img, name):
    p = os.path.join(DEST, name)
    img.convert('RGB').save(p, quality=93)
    print('wrote', p)


def get(take, t, crop=None, gamma=None):
    """A graded frame at thumbnail size; crop is (x0, y0, x1, y1) as fractions of the frame, gamma lifts a dark shot."""
    img = frame(take, t)
    if crop:
        img = img.crop(tuple(int(v * (img.width if i % 2 == 0 else img.height)) for i, v in enumerate(crop)))
    if gamma:
        img = img.point(lambda v: int(255 * (v / 255) ** (1 / gamma)))
    return grade(img).resize((TW, TH), Image.LANCZOS).convert('RGBA')


def space_panel(take, t, box, fit, at, gamma=1.5, seed=7):
    """The right-hand space picture: the Moon and the ship cut from a frame (box as fractions), fitted into fit = (w, h)
    and placed at at = (x, y) on black with a seeded starfield of our own, its edges feathered into it."""
    import random
    img = frame(take, t)
    img = img.crop(tuple(int(v * (img.width if i % 2 == 0 else img.height)) for i, v in enumerate(box)))
    img = img.point(lambda v: int(255 * (v / 255) ** (1 / gamma)))
    k = min(fit[0] / img.width, fit[1] / img.height)
    img = grade(img).resize((int(img.width * k), int(img.height * k)), Image.LANCZOS).convert('RGBA')
    canvas = Image.new('RGBA', (TW, TH), (0, 0, 2, 255))
    d = ImageDraw.Draw(canvas)
    rnd = random.Random(seed)
    for _ in range(420):
        x, y, b = rnd.randrange(TW), rnd.randrange(TH), rnd.randrange(110, 255)
        d.point((x, y), fill=(b, b, b, 255))
        if b > 235:
            d.point((x + 1, y), fill=(b, b, b, 255))
    feather = Image.new('L', img.size, 0)
    ImageDraw.Draw(feather).rectangle((14, 14, img.width - 15, img.height - 15), fill=255)
    img.putalpha(ImageChops.multiply(img.getchannel('A'), feather.filter(ImageFilter.GaussianBlur(10))))
    canvas.alpha_composite(img, at)
    return canvas


def split(left, right, top=700, bottom=520):
    """Left and right pictures joined along a diagonal with a bright seam."""
    mask = Image.new('L', (TW, TH), 0)
    ImageDraw.Draw(mask).polygon([(top, 0), (TW, 0), (TW, TH), (bottom, TH)], fill=255)
    s = Image.composite(right, left, mask)
    seam = Image.new('RGBA', (TW, TH), (0, 0, 0, 0))
    ImageDraw.Draw(seam).line([(top, 0), (bottom, TH)], fill=(150, 240, 255, 255), width=12)
    s = Image.alpha_composite(s, seam.filter(ImageFilter.GaussianBlur(6)))
    ImageDraw.Draw(s).line([(top, 0), (bottom, TH)], fill=(235, 255, 255, 255), width=4)
    return s


def main():
    os.makedirs(DEST, exist_ok=True)
    liftoff = get('b01-liftoff', 8.5)
    # the ship flying at the Moon, the two fitted into the right-hand part
    moon = space_panel('b04-moon-landing', 52, (0.10, 0.0, 0.70, 0.82), (600, 580), (672, 110))
    fight = get('a03-fight-behind', 19.8)

    save(title(liftoff, 46, 128, 'ls', size=96), 'thumb-liftoff.jpg')
    save(title(split(liftoff, moon, 720, 580), 40, 112, 'ls', size=88), 'thumb-journey.jpg')
    save(title(split(fight, moon, 720, 580), 40, 112, 'ls', size=88), 'thumb-fight.jpg')


if __name__ == '__main__':
    main()
