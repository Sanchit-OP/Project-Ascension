#!/usr/bin/env python3
"""Animated story titles for the trailer, rendered as video with transparency (ProRes 4444) for a DaVinci track.

  python tools/trailer/kinetic_titles.py "NO PORTALS." 2.7 build/trailer/resolve/titles/01-no-portals.mov

The letters slam in from wide tracking with a blur, settle, breathe slowly outwards, and leave wider and blurred; a teal
glow sits under cream type, and two brass rules grow out from the word. Barlow SemiBold (SIL OFL, in the HUD module).
Seeded nothing, so a rerun writes the same frames. Original work: no template, no other mod's or film's titles.
"""
import os
import shutil
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import BRASS, CREAM, FONT_SEMIBOLD, FPS, H, TEAL, W, tool  # noqa: E402

BAND = 360  # the text is drawn on a band this tall, centred, then pasted into the frame (blurs stay cheap)


def ease_out(x):
    x = min(1.0, max(0.0, x))
    return 1 - (1 - x) ** 3


def ease_in(x):
    x = min(1.0, max(0.0, x))
    return x ** 3


def draw_tracked(draw, cx, cy, text, fnt, fill, tracking):
    widths = [draw.textlength(ch, font=fnt) for ch in text]
    total = sum(widths) + tracking * fnt.size * (len(text) - 1)
    x = cx - total / 2
    for ch, w in zip(text, widths):
        draw.text((x, cy), ch, font=fnt, fill=fill, anchor='lm')
        x += w + tracking * fnt.size
    return total


SETTLED = 0.18      # tracking once the word has landed, as a fraction of the font size
MAX_WIDTH = 1500    # the settled line never runs wider than this, so it stays well inside the frame


def fit(text, size):
    """The font size, and the tracking the word slams in from, that keep the line inside the frame."""
    def width(sz, tr):
        f = ImageFont.truetype(FONT_SEMIBOLD, sz)
        return sum(f.getlength(ch) for ch in text) + tr * sz * (len(text) - 1)
    while size > 40 and width(size, SETTLED + 0.05) > MAX_WIDTH:
        size -= 2
    chars = width(size, 0)
    start = min(0.55, (1820 / 1.10 - chars) / (size * max(1, len(text) - 1)))
    return size, max(start, SETTLED + 0.05)


def frame(text, t, dur, size, start_tracking=0.55):
    fnt = ImageFont.truetype(FONT_SEMIBOLD, size)
    t_in, t_out = 0.28, 0.32
    a_in = ease_out(t / t_in)
    a_out = 1 - ease_in((t - (dur - t_out)) / t_out) if t > dur - t_out else 1.0
    alpha = a_in * a_out
    # tracking: wide -> tight on the slam, slow drift outwards, wider again on the way out
    tracking = start_tracking - (start_tracking - SETTLED) * a_in + 0.05 * (t / dur) + 0.08 * (1 - a_out)
    blur = 14 * (1 - a_in) + 9 * (1 - a_out)

    band = Image.new('RGBA', (W, BAND), (0, 0, 0, 0))
    d = ImageDraw.Draw(band)
    width = draw_tracked(d, W / 2, BAND / 2, text, fnt, CREAM + (255,), tracking)

    glow = Image.new('RGBA', (W, BAND), (0, 0, 0, 0))
    draw_tracked(ImageDraw.Draw(glow), W / 2, BAND / 2, text, fnt, TEAL + (255,), tracking)
    glow = glow.filter(ImageFilter.GaussianBlur(22))
    glow.putalpha(glow.getchannel('A').point(lambda v: int(v * 0.85)))

    shadow = Image.new('RGBA', (W, BAND), (0, 0, 0, 0))
    draw_tracked(ImageDraw.Draw(shadow), W / 2, BAND / 2 + 4, text, fnt, (0, 0, 0, 255), tracking)
    shadow = shadow.filter(ImageFilter.GaussianBlur(16))
    shadow.alpha_composite(shadow)  # a dense dark halo, so cream type reads over a bright sky

    out = Image.new('RGBA', (W, BAND), (0, 0, 0, 0))
    out.alpha_composite(shadow)
    out.alpha_composite(glow)
    out.alpha_composite(band)

    # two brass rules growing out from the word's ends
    grow = ease_out((t - 0.15) / 0.6)
    if grow > 0:
        rd = ImageDraw.Draw(out)
        half = width / 2 + 40
        length = max(0, min(220, W / 2 - half - 160)) * grow  # the rules stop well inside the frame
        y = BAND / 2 + 2
        rd.rectangle((W / 2 - half - length, y - 1, W / 2 - half, y + 1), fill=BRASS + (230,))
        rd.rectangle((W / 2 + half, y - 1, W / 2 + half + length, y + 1), fill=BRASS + (230,))

    # the punch: the word lands a little large and settles to its size
    scale = 1 + 0.10 * (1 - ease_out(t / 0.45))
    if scale > 1.001:
        big = out.resize((round(W * scale), round(BAND * scale)), Image.BICUBIC)
        out = big.crop(((big.width - W) // 2, (big.height - BAND) // 2, (big.width - W) // 2 + W, (big.height - BAND) // 2 + BAND))
    if blur > 0.3:
        out = out.filter(ImageFilter.GaussianBlur(blur))
    out.putalpha(out.getchannel('A').point(lambda v: int(v * alpha)))
    full = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    full.paste(out, (0, (H - BAND) // 2))
    return full


def render(text, dur, out, size=138):
    size, start = fit(text, size)
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    tmp = tempfile.mkdtemp(prefix='kt-')
    try:
        n = round(dur * FPS)
        for i in range(n):
            frame(text, i / FPS, dur, size, start).save(os.path.join(tmp, 'f%05d.png' % i))
        subprocess.run([tool('ffmpeg'), '-v', 'error', '-y', '-framerate', str(FPS), '-i', os.path.join(tmp, 'f%05d.png'),
                        '-c:v', 'prores_ks', '-profile:v', '4444', '-pix_fmt', 'yuva444p10le', '-vendor', 'apl0', out],
                       check=True)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
    print('wrote', out, '(%d frames)' % round(dur * FPS))


if __name__ == '__main__':
    render(sys.argv[1], float(sys.argv[2]), sys.argv[3])
