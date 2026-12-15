#!/usr/bin/env python3
"""Title cards, caption overlays and the thumbnail for the trailer: original art from a seeded script.

  python tools/trailer/title_card.py title   --out build/trailer/cards/title.png
  python tools/trailer/title_card.py line    --text "The doors are dead." --out build/trailer/cards/doors.png
  python tools/trailer/title_card.py end     --out build/trailer/cards/end.png
  python tools/trailer/title_card.py caption --text "Earth from orbit" --out build/trailer/cards/cap.png
  python tools/trailer/title_card.py thumb   --frame build/gallery/02-earth-from-orbit.jpg --out build/trailer/thumbnail.jpg

Nothing is copied: the starfield, the planet's limb and the glow are drawn here with a fixed seed (a rerun writes the same
bytes), and the type is Barlow (SIL Open Font License, already in the HUD module). No Minecraft logo, no other mod's art.
Cards are drawn at 2x (3840 x 2160) so a slow zoom in the edit stays sharp; captions and the thumbnail at their final size.
"""
import argparse
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import BRASS, CREAM, FONT_REGULAR, FONT_SEMIBOLD, H, SPACE_BOTTOM, SPACE_TOP, TEAL, W  # noqa: E402

TITLE = 'PROJECT ASCENSION'
DISCLAIMER = 'NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.'


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def font(path, size):
    return ImageFont.truetype(path, size)


def tracked(draw, xy, text, fnt, fill, tracking=0.0, anchor_center=True):
    """Draws text with extra space between letters (tracking is a fraction of the font size)."""
    size = fnt.size
    widths = [draw.textlength(ch, font=fnt) for ch in text]
    total = sum(widths) + tracking * size * (len(text) - 1)
    x, y = xy
    if anchor_center:
        x -= total / 2
    for ch, w in zip(text, widths):
        draw.text((x, y), ch, font=fnt, fill=fill, anchor='ls')
        x += w + tracking * size
    return total


def space_background(w, h, seed, limb=True):
    """Deep-space gradient, a faint nebula, seeded stars and (optionally) a lit planet's limb rising from the bottom."""
    rnd = random.Random(seed)
    img = Image.new('RGB', (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        d.line([(0, y), (w, y)], fill=lerp(SPACE_TOP, SPACE_BOTTOM, (y / h) ** 1.4))

    glow = Image.new('RGB', (w, h), (0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for cx, cy, r, c in ((0.72, 0.30, 0.30, (60, 40, 120)), (0.22, 0.42, 0.25, (20, 60, 130))):
        gd.ellipse(((cx - r) * w, (cy - r) * h * 1.6, (cx + r) * w, (cy + r) * h * 1.6), fill=c)
    glow = glow.filter(ImageFilter.GaussianBlur(w * 0.08)).point(lambda v: int(v * 0.6))
    img = ImageChops.add(img, glow)
    d = ImageDraw.Draw(img)

    s = w / 1920
    for _ in range(int(900 * s * s)):
        x, y = rnd.random() * w, rnd.random() * h * (0.82 if limb else 1)
        r = (0.5 + rnd.random() ** 3 * 1.6) * s
        a = 90 + int(rnd.random() * 165)
        warm = rnd.random()
        col = lerp((200, 215, 255), (255, 240, 205), warm)
        d.ellipse((x - r, y - r, x + r, y + r), fill=lerp((0, 0, 0), col, a / 255))

    if limb:
        # A planet far bigger than the frame, its edge an arc low in the picture, lit from the upper left.
        R = w * 1.9
        cx, cy = w * 0.5, h * 0.80 + R
        atmo = Image.new('L', (w, h), 0)
        ad = ImageDraw.Draw(atmo)
        for i in range(40):
            rr = R + (40 - i) * 3.2 * s
            ad.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), fill=int(6 + i * 5.6))
        atmo = atmo.filter(ImageFilter.GaussianBlur(14 * s))
        img.paste(Image.new('RGB', (w, h), (70, 170, 230)), (0, 0), atmo)
        body = Image.new('RGB', (w, h), (0, 0, 0))
        bd = ImageDraw.Draw(body)
        for i in range(60):
            t = i / 59
            rr = R * (1 - t * 0.02)
            bd.ellipse((cx - rr - t * 40 * s, cy - rr, cx + rr - t * 40 * s, cy + rr), fill=lerp((6, 12, 26), (28, 60, 96), t ** 2))
        mask = Image.new('L', (w, h), 0)
        ImageDraw.Draw(mask).ellipse((cx - R, cy - R, cx + R, cy + R), fill=255)
        img.paste(body, (0, 0), mask)
        rim = Image.new('L', (w, h), 0)
        ImageDraw.Draw(rim).arc((cx - R, cy - R, cx + R, cy + R), 180 + 35, 360 - 35, fill=255, width=int(3 * s))
        rim = rim.filter(ImageFilter.GaussianBlur(1.2 * s))
        img.paste(Image.new('RGB', (w, h), (190, 235, 255)), (0, 0), rim)
    return img


def title_card(out, sub='A handcrafted Minecraft campaign, from stone tools to the stars', seed=7, scale=2):
    w, h = W * scale, H * scale
    img = space_background(w, h, seed)
    d = ImageDraw.Draw(img)
    big = font(FONT_SEMIBOLD, 132 * scale)
    tracked(d, (w / 2, h * 0.47), TITLE, big, CREAM, tracking=0.18)
    d.line([(w / 2 - 300 * scale, h * 0.50), (w / 2 + 300 * scale, h * 0.50)], fill=BRASS, width=2 * scale)
    tracked(d, (w / 2, h * 0.565), sub, font(FONT_REGULAR, 38 * scale), lerp(CREAM, SPACE_BOTTOM, 0.25), tracking=0.04)
    img.save(out)


def line_card(out, text, sub=None, seed=11, scale=2):
    """A single line of story text on a dark field, no planet (for cold-open beats between shots)."""
    w, h = W * scale, H * scale
    img = space_background(w, h, seed, limb=False)
    img = Image.blend(img, Image.new('RGB', (w, h), (0, 0, 0)), 0.55)
    d = ImageDraw.Draw(img)
    tracked(d, (w / 2, h * 0.52), text, font(FONT_SEMIBOLD, 76 * scale), CREAM, tracking=0.06)
    if sub:
        tracked(d, (w / 2, h * 0.60), sub, font(FONT_REGULAR, 34 * scale), TEAL, tracking=0.08)
    img.save(out)


def end_card(out, version='0.1.0-alpha.3', seed=7, scale=2):
    w, h = W * scale, H * scale
    img = space_background(w, h, seed)
    d = ImageDraw.Draw(img)
    tracked(d, (w / 2, h * 0.40), TITLE, font(FONT_SEMIBOLD, 112 * scale), CREAM, tracking=0.18)
    d.line([(w / 2 - 260 * scale, h * 0.43), (w / 2 + 260 * scale, h * 0.43)], fill=BRASS, width=2 * scale)
    tracked(d, (w / 2, h * 0.50), 'Alpha ' + version + '  ·  free on CurseForge', font(FONT_REGULAR, 44 * scale), CREAM, tracking=0.05)
    tracked(d, (w / 2, h * 0.555), 'Minecraft 1.21.1  ·  NeoForge', font(FONT_REGULAR, 34 * scale), TEAL, tracking=0.08)
    tracked(d, (w / 2, h * 0.93), DISCLAIMER, font(FONT_REGULAR, 20 * scale), lerp(CREAM, SPACE_BOTTOM, 0.45), tracking=0.06)
    img.save(out)


def center_text(out, text, size=64):
    """A transparent full-frame overlay: one story line, tracked capitals-free Barlow, centred, with a soft shadow."""
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    shadow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    f = font(FONT_SEMIBOLD, size)
    for layer, fill in ((shadow, (0, 0, 0, 230)), (img, CREAM + (255,))):
        tracked(ImageDraw.Draw(layer), (W / 2, H * 0.53), text, f, fill, tracking=0.05)
    shadow = shadow.filter(ImageFilter.GaussianBlur(10))
    shadow.alpha_composite(shadow)  # a denser halo, so the line reads over bright footage
    shadow.alpha_composite(img)
    shadow.save(out)


def caption(out, text, sub=None):
    """A transparent lower-third overlay: brass rule, cream text with a soft shadow, bottom left."""
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    shadow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    big, small = font(FONT_SEMIBOLD, 54), font(FONT_REGULAR, 30)
    x, y = 120, H - 150
    for layer, fill, fill2 in ((shadow, (0, 0, 0, 200), (0, 0, 0, 200)), (img, CREAM + (255,), TEAL + (255,))):
        d = ImageDraw.Draw(layer)
        d.text((x, y), text, font=big, fill=fill, anchor='ls')
        if sub:
            d.text((x, y + 46), sub, font=small, fill=fill2, anchor='ls')
    ImageDraw.Draw(img).rectangle((x, y - 74, x + 64, y - 70), fill=BRASS + (255,))
    shadow = shadow.filter(ImageFilter.GaussianBlur(6))
    shadow.alpha_composite(img)
    shadow.save(out)


def thumbnail(out, frame, text=TITLE, sub='Build your way to the stars'):
    """1280 x 720: an in-game frame, darkened to the left, with the title over it."""
    img = Image.open(frame).convert('RGB').resize((1280, 720), Image.LANCZOS)
    shade = Image.new('L', (1280, 720))
    sd = ImageDraw.Draw(shade)
    for x in range(1280):
        sd.line([(x, 0), (x, 720)], fill=int(210 * max(0.0, 1 - x / 820) ** 1.3))
    img.paste(Image.new('RGB', (1280, 720), (2, 4, 12)), (0, 0), shade)
    d = ImageDraw.Draw(img)
    words = text.split()
    f = font(FONT_SEMIBOLD, 108)
    for i, word in enumerate(words):
        for dx, dy in ((4, 4), (0, 0)):
            d.text((70 + dx, 300 + i * 112 + dy), word, font=f, fill=(0, 0, 0) if dx else CREAM, anchor='ls')
    d.rectangle((72, 300 + len(words) * 112 - 70, 72 + 90, 300 + len(words) * 112 - 64), fill=BRASS)
    d.text((72, 300 + len(words) * 112 - 14), sub, font=font(FONT_REGULAR, 44), fill=TEAL, anchor='ls')
    img.save(out, quality=92)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('kind', choices=['title', 'line', 'end', 'caption', 'thumb'])
    p.add_argument('--out', required=True)
    p.add_argument('--text')
    p.add_argument('--sub')
    p.add_argument('--frame')
    a = p.parse_args()
    os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
    if a.kind == 'title':
        title_card(a.out, **({'sub': a.sub} if a.sub else {}))
    elif a.kind == 'line':
        line_card(a.out, a.text, a.sub)
    elif a.kind == 'end':
        end_card(a.out)
    elif a.kind == 'caption':
        caption(a.out, a.text, a.sub)
    else:
        thumbnail(a.out, a.frame, **({'sub': a.sub} if a.sub else {}))
    print('wrote', a.out)


if __name__ == '__main__':
    main()
