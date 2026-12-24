"""Draws the two little pictures of damage over time (docs/technical/lingering-damage.md): a mote and a drop.

White, 16 by 16; the kind's colour is laid on in the game. The rim is darker than the middle, so that a mote is seen against a bright sky as well.
Original, made from the shapes below and nothing else. `--check` only compares.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat/textures/effect/lingering"
SIZE = 16


def picture(kind):
    big = SIZE * 8
    y, x = np.mgrid[0:big, 0:big]
    x = (x + 0.5) / big * 2 - 1
    y = (y + 0.5) / big * 2 - 1
    if kind == "drop":  # thin at the top, round below
        t = np.clip((y + 1) / 2, 0, 1)
        half = 0.10 + 0.46 * t ** 1.6 * np.sqrt(np.clip(1 - ((t - 0.78) / 0.22).clip(0) ** 2, 0, 1))
        r = np.abs(x) / np.maximum(half, 1e-3)
        r = np.where((t < 0.06) | (t > 0.99), 2.0, r)
    else:
        r = np.hypot(x, y) / 0.86
    alpha = np.clip((1.0 - r) * 3.2, 0, 1)
    shade = 0.62 + 0.38 * np.clip((0.75 - r) * 2.4, 0, 1)
    out = np.dstack([shade, shade, shade, alpha])
    out = out.reshape(SIZE, 8, SIZE, 8, 4)
    weight = out[..., 3:]
    colour = (out[..., :3] * weight).sum((1, 3)) / np.maximum(weight.sum((1, 3)), 1e-6)
    return Image.fromarray(np.rint(np.dstack([colour, weight.mean((1, 3))]) * 255).astype(np.uint8), "RGBA")


def main():
    stale = False
    for kind in ("mote", "drop"):
        path = OUT / f"{kind}.png"
        image = picture(kind)
        if "--check" in sys.argv:
            stale |= not path.exists() or list(Image.open(path).getdata()) != list(image.getdata())
        else:
            OUT.mkdir(parents=True, exist_ok=True)
            image.save(path)
    if stale:
        sys.exit("lingering art is stale: run python tools/generate-lingering-art.py")


main()
