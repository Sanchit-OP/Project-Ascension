"""Draws the two pictures of Starfall and Arc (docs/progression/power-rework.md section 5): the light their lines are made of, and the stone.

light.png, 128 by 64: on the left the profile of a line, on the right a round light. White; the game lays the colour on.
stone.png, 32 by 32: dark rock, for the falling stone and the splinters of the ground.
Original, made from the numbers below and nothing else. `--check` only compares.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat/textures/effect/magic"


def falloff(r):
    """Full in the middle, soft to the rim."""
    return np.clip(1 - r, 0, 1) ** 1.4 * 0.35 + np.clip((0.62 - r) / 0.34, 0, 1) * 0.65


def light():
    v = np.abs((np.arange(64) + 0.5) / 32 - 1)
    alpha = np.zeros((64, 128))
    alpha[:, :64] = falloff(v)[:, None]
    y, x = np.mgrid[0:64, 0:64]
    alpha[:, 64:] = falloff(np.hypot((x + 0.5) / 32 - 1, (y + 0.5) / 32 - 1))
    out = np.full((64, 128, 4), 255, np.uint8)
    out[..., 3] = np.rint(alpha * 255)
    return Image.fromarray(out, "RGBA")


def stone():
    rng = np.random.default_rng(4141)
    # Each pixel belongs to the nearest of a few grains; grains differ a little, and where two meet it is darker.
    seeds = rng.random((26, 2)) * 32
    tone = 0.75 + 0.5 * rng.random(26)
    y, x = np.mgrid[0:32, 0:32] + 0.5
    away = []
    for sx, sy in seeds:
        dx = np.abs(x - sx)
        dy = np.abs(y - sy)
        away.append(np.hypot(np.minimum(dx, 32 - dx), np.minimum(dy, 32 - dy)))
    away = np.array(away)
    order = np.argsort(away, 0)
    near = np.take_along_axis(away, order[:2], 0)
    shade = tone[order[0]] * np.where(near[1] - near[0] < 0.9, 0.62, 1.0) * (0.92 + 0.16 * rng.random((32, 32)))
    rgb = np.clip(np.array([58, 46, 82])[None, None] * shade[..., None], 0, 255)
    return Image.fromarray(np.dstack([rgb, np.full((32, 32), 255)]).astype(np.uint8), "RGBA")


def main():
    stale = False
    for name, image in (("light", light()), ("stone", stone())):
        path = OUT / f"{name}.png"
        if "--check" in sys.argv:
            stale |= not path.exists() or list(Image.open(path).getdata()) != list(image.getdata())
        else:
            OUT.mkdir(parents=True, exist_ok=True)
            image.save(path)
    if stale:
        sys.exit("magic art is stale: run python tools/generate-magic-art.py")


main()
