"""What both looks are made of: the outlines of the figures, and rings."""
import math

import numpy as np

from kit import Canvas, arc, box, circle, polygon, stroke

STATS = ('attack_damage', 'attack_speed', 'armor', 'magic_resist', 'move_speed', 'omnivamp', 'skill_point')   # core's HudIcon, in its order
STAT_COLOURS = {'attack_damage': '#f0903c', 'attack_speed': '#f0d850', 'armor': '#d8b070', 'magic_resist': '#9c90f8', 'move_speed': '#dce4ec',
                'omnivamp': '#e05858', 'skill_point': '#ffd070'}


def ring(c, cx, cy, inner, outer):
    r = np.hypot(c.X - cx, c.Y - cy)
    return np.maximum(inner - r, r - outer)


def common(s, high, thread):
    """What both looks draw alike, to be tinted: a circle's line, a dot, the light at the screen's edge, a bar's notch, a rule between two columns.

    `high` is the height of a boss's bar, `thread` the colour of a rule."""
    c = Canvas(-1.5, 0, 3, 1, s)
    half = max(1.0, .42 * s) / s / 2
    yield 'line', c.paint(np.clip((half + .5 / s - np.abs(c.X)) * s, 0, 1), '#ffffff').piece()
    c = Canvas(-5, -5, 10, 10, s)
    d = circle(c.X, c.Y, 0, 0, 3)
    c.shadow(d, .7, .6)
    yield 'dot', c.paint(c.cover(d), '#ffffff').light(c.cover(d + 1.2) * 0, '#ffffff').piece()
    c = Canvas(0, 0, 64, 36, 2)
    off = np.maximum(np.abs(c.X / 64 - .5), np.abs(c.Y / 36 - .5)) * 2
    round_ = np.hypot((c.X / 64 - .5) * 2, (c.Y / 36 - .5) * 2) / 1.41
    yield 'edge', c.paint(np.clip((.55 * off + .45 * round_ - .62) / .38, 0, 1) ** 2.2, '#ffffff').piece()
    c = Canvas(-1, 0, 2, high, s)
    yield 'boss/notch', c.paint(c.cover(np.abs(c.X) - c.hair(.3) / 2), '#04060a', .7).piece()
    c = Canvas(0, 0, 1, 20, s)
    fade = np.clip(1 - (np.abs(c.Y - 10) / 10) ** 3, 0, 1)
    yield 'divider', c.light(c.cover(c.X - c.hair(.3)) * fade * .5, thread).piece()


def smooth(points, steps=6):
    """A closed outline through these points, rounded (Catmull-Rom); a point given twice stays a corner."""
    p, out = np.array(points, float), []
    n = len(p)
    for i in range(n):
        a, b, c, d = p[i - 1], p[i], p[(i + 1) % n], p[(i + 2) % n]
        for t in np.arange(steps) / steps:
            q = .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
            if not out or np.hypot(*(q - out[-1])) > 1e-6:
                out.append(tuple(q))
    return out[:-1] if np.hypot(out[0][0] - out[-1][0], out[0][1] - out[-1][1]) < 1e-6 else out


# A horse's head and neck, looking to the right; and what is cut out of it: the eye and the line of the cheek.
HORSE = smooth([(41, 2), (41, 2), (51, 15), (62, 23), (76, 41), (91, 59), (95, 68), (90, 78), (80, 80), (71, 73), (58, 69), (52, 74), (54, 85), (62, 98), (62, 98),
                (10, 98), (10, 98), (9, 72), (14, 45), (25, 23), (35, 12)])
HORSE_EYE = (58, 38, 4.2)

def breath(s, colour, strength):
    """The dark that a group of figures stands in, so that they read over snow. Counted from the middle of the figures, 44 wide."""
    c = Canvas(-34, -15, 68, 30, s)
    return c.paint(c.blur(c.cover(box(c.X, c.Y, 0, 0, 17, 3.6, 3.5)), 4.6), colour, strength).piece()



def low(s, bar, corner):
    """Little health left: a red light round the bar and along the inside of its empty part. It is drawn before what the bar holds, which stays green."""
    x, y, w, h = bar
    c = Canvas(x - 9, y - 9, w + 18, h + 18, s)
    d = box(c.X, c.Y, x + w / 2, y + h / 2, w / 2, h / 2, corner)
    c.paint(np.where(d > 0, np.exp(-(np.clip(d, 0, None) / 2.6) ** 1.25) * .80, .16 + .62 * np.exp(-(d / 1.5) ** 2)), '#ff2f3c')
    return c.piece()


HEADING = [(50, 12), (82, 84), (50, 66), (18, 84)]


def spin(points, deg, cx=50, cy=50):
    k, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [(cx + (x - cx) * k - (y - cy) * s, cy + (x - cx) * s + (y - cy) * k) for x, y in points]


def line_figure(c, name, x, y, size, width):
    """A figure as one even line: how far each point lies outside it. The figures are drawn on a grid of 100."""
    k = size / 100
    at = lambda points: [(x + px * k, y + py * k) for px, py in points]
    lines = lambda *many: np.minimum.reduce([stroke(c.X, c.Y, at(p), width) for p in many])
    if name == 'attack_damage':                            # a sword, its point at the top right
        return lines([(34, 58), (84, 8), (92, 8), (92, 16), (42, 66), (34, 58)], [(18, 50), (50, 82)], [(34, 66), (10, 90)])
    if name == 'attack_speed':                             # two strokes of a blade, one after the other
        return lines(arc(10, 90, 78, 78, -78, -12), arc(10, 90, 44, 44, -78, -12), [(10, 90), (26, 74)])
    if name == 'armor':                                    # a shield
        return lines([(50, 6), (88, 18), (88, 48)] + arc(50, 48, 38, 46, 0, 90)[1:] + arc(50, 48, 38, 46, 90, 180)[1:] + [(12, 18), (50, 6)])
    if name == 'magic_resist':                             # a cut stone, light turned aside in it
        return lines([(50, 4), (90, 27), (90, 73), (50, 96), (10, 73), (10, 27), (50, 4)], [(50, 30), (67, 50), (50, 70), (33, 50), (50, 30)])
    if name == 'move_speed':                               # three marks of haste
        return lines([(8, 20), (36, 50), (8, 80)], [(38, 20), (66, 50), (38, 80)], [(68, 20), (96, 50), (68, 80)])
    if name == 'omnivamp':                                 # a drop
        return lines([(50, 4), (24, 44)] + arc(50, 62, 32, 32, 215, -35, 30)[0:] + [(76, 44), (50, 4)], arc(50, 62, 16, 16, 20, 90))
    if name == 'skill_point':                              # a star with four points
        return lines(star(50, 50, 48, 14))
    raise KeyError(name)


def star(cx, cy, big, small):
    out = [(cx + (big if i % 2 == 0 else small) * math.sin(i * math.pi / 4), cy - (big if i % 2 == 0 else small) * math.cos(i * math.pi / 4)) for i in range(8)]
    return out + out[:1]


def full_figure(c, x, y, size):
    """The drumstick as a solid: (meat, bone)."""
    k = size / 100
    at = lambda points: [(x + px * k, y + py * k) for px, py in points]
    meat = polygon(c.X, c.Y, at(spin([(50 + 27 * math.sin(a) * (1 - .18 * math.cos(a)), 32 - 31 * math.cos(a)) for a in np.linspace(0, 2 * math.pi, 48, endpoint=False)], 45)))
    bone = np.minimum.reduce([stroke(c.X, c.Y, at(spin([(50, 56), (50, 88)], 45)), 12 * k)]
                             + [circle(c.X, c.Y, *at(spin([p], 45))[0], 9 * k) for p in ((42, 90), (58, 90))])
    return meat, bone
