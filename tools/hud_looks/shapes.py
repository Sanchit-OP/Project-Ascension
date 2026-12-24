"""What both looks are made of: the outlines of the figures, and rings."""
import math

import numpy as np

from kit import arc, box, circle, polygon, stroke

STATS = ('attack_damage', 'attack_speed', 'armor', 'magic_resist', 'move_speed', 'omnivamp', 'skill_point')   # core's HudIcon, in its order
STAT_COLOURS = {'attack_damage': '#f0903c', 'attack_speed': '#f0d850', 'armor': '#d8b070', 'magic_resist': '#9c90f8', 'move_speed': '#dce4ec',
                'omnivamp': '#e05858', 'skill_point': '#ffd070'}


def ring(c, cx, cy, inner, outer):
    r = np.hypot(c.X - cx, c.Y - cy)
    return np.maximum(inner - r, r - outer)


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
    if name == 'food':                                     # a drumstick
        return lines(spin([(50, 4)] + arc(50, 30, 25, 28, -90, 60)[1:] + [(56, 62), (56, 82)] + arc(62, 88, 8, 8, -130, 60, 8) + arc(50, 94, 5, 4, 0, 180, 6)
                          + arc(38, 88, 8, 8, 120, 310, 8) + [(44, 82), (44, 62)] + arc(50, 30, 25, 28, 120, 270)[:], 45))
    raise KeyError(name)


def star(cx, cy, big, small):
    out = [(cx + (big if i % 2 == 0 else small) * math.sin(i * math.pi / 4), cy - (big if i % 2 == 0 else small) * math.cos(i * math.pi / 4)) for i in range(8)]
    return out + out[:1]


def full_figure(c, name, x, y, size):
    """The drumstick as a solid: (meat, bone)."""
    k = size / 100
    at = lambda points: [(x + px * k, y + py * k) for px, py in points]
    meat = polygon(c.X, c.Y, at(spin([(50 + 27 * math.sin(a) * (1 - .18 * math.cos(a)), 32 - 31 * math.cos(a)) for a in np.linspace(0, 2 * math.pi, 48, endpoint=False)], 45)))
    bone = np.minimum.reduce([stroke(c.X, c.Y, at(spin([(50, 56), (50, 88)], 45)), 12 * k)]
                             + [circle(c.X, c.Y, *at(spin([p], 45))[0], 9 * k) for p in ((42, 90), (58, 90))])
    return meat, bone
