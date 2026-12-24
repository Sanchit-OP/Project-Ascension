"""Draws the little picture of damage over time (docs/technical/lingering-damage.md): a mote.

White, 16 by 16; the kind's colour is laid on in the game. The rim is darker than the middle, so that a mote is seen against a bright sky as well.
Original, made from the shapes below and nothing else. `--check` only compares.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat/textures/effect/lingering"
SIZE = 16


def picture():
    big = SIZE * 8
    y, x = np.mgrid[0:big, 0:big]
    x = (x + 0.5) / big * 2 - 1
    y = (y + 0.5) / big * 2 - 1
    r = np.hypot(x, y) / 0.86
    alpha = np.clip((1.0 - r) * 3.2, 0, 1)
    shade = 0.62 + 0.38 * np.clip((0.75 - r) * 2.4, 0, 1)
    out = np.dstack([shade, shade, shade, alpha])
    out = out.reshape(SIZE, 8, SIZE, 8, 4)
    weight = out[..., 3:]
    colour = (out[..., :3] * weight).sum((1, 3)) / np.maximum(weight.sum((1, 3)), 1e-6)
    return Image.fromarray(np.rint(np.dstack([colour, weight.mean((1, 3))]) * 255).astype(np.uint8), "RGBA")


def main():
    path = OUT / "mote.png"
    image = picture()
    if "--check" not in sys.argv:
        OUT.mkdir(parents=True, exist_ok=True)
        image.save(path)
    elif not path.exists() or list(Image.open(path).getdata()) != list(image.getdata()):
        sys.exit("lingering art is stale: run python tools/generate-lingering-art.py")


main()
