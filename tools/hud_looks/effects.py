"""Signs for the status effects: solid, white, each to be known by its outline at the size of a fingernail. Drawn on a grid of 100.

Each is a list of what is added (True) and what is cut away (False), in order. An effect without one shows its own mod's picture.
"""
import math

import numpy as np

import shapes
from kit import Canvas, arc, circle, polygon, stroke

SIZE = 14


def signs(c, k):
    X, Y = (c.X + SIZE / 2) / k, (c.Y + SIZE / 2) / k      # on the grid
    line = lambda points, wide=11: stroke(X, Y, points, wide)
    solid = lambda points: polygon(X, Y, points)
    disc = lambda x, y, r: circle(X, Y, x, y, r)
    union = lambda *many: np.minimum.reduce(many)

    def heart(cx=50, cy=50, size=1.0, turn=0):
        points = []
        for a in np.linspace(0, 2 * math.pi, 72, endpoint=False):
            points.append((cx + size * 2.62 * 16 * math.sin(a) ** 3, cy - 4 * size - size * 2.62 * (13 * math.cos(a) - 5 * math.cos(2 * a) - 2 * math.cos(3 * a) - math.cos(4 * a))))
        return solid(shapes.spin(points, turn, cx, cy))

    shield = solid([(50, 6), (90, 20)] + arc(50, 48, 40, 48, 0, 180) + [(10, 20)])
    plus = lambda x, y, r, wide: union(line([(x - r, y), (x + r, y)], wide), line([(x, y - r), (x, y + r)], wide))
    sword = lambda: [solid([(38, 54), (80, 8), (94, 6), (92, 20), (46, 62)]), line([(20, 48), (52, 80)], 11), line([(34, 66), (12, 88)], 12)]
    pick = lambda: [line(arc(36, 64, 50, 50, -118, 28, 24), 13), line([(60, 40), (12, 88)], 12)]
    eye = lambda: [solid(arc(50, 82, 60, 56, -143, -37, 24) + arc(50, 18, 60, 56, 37, 143, 24)), None]
    flame = lambda s=1.0, y=0.0: solid([(50 + (px - 50) * s, 94 + (py - 94) * s + y) for px, py in
                                        [(54, 4), (60, 26), (76, 40), (84, 62), (78, 82), (62, 94), (38, 94), (22, 82), (16, 62), (22, 44), (32, 34), (36, 48), (44, 34), (46, 18)]])
    drop = lambda: solid([(50, 4), (24, 44)] + arc(50, 62, 32, 32, 215, -35, 30) + [(76, 44)])
    meat = np.minimum(solid(shapes.spin([(50 + 29 * math.sin(a) * (1 - .18 * math.cos(a)), 34 - 32 * math.cos(a)) for a in np.linspace(0, 2 * math.pi, 48, endpoint=False)], 45)),
                      union(line(shapes.spin([(50, 58), (50, 90)], 45), 11), *(disc(*shapes.spin([p], 45)[0], 9) for p in ((42, 92), (58, 92)))))
    chevron = lambda x, y, way, r=26, wide=13: line([(x - r * .5 * way, y - r), (x + r * .5 * way, y), (x - r * .5 * way, y + r)], wide)
    peak = lambda y, r=30, wide=13: line([(50 - r, y + r * .5), (50, y - r * .5), (50 + r, y + r * .5)], wide)
    slash = lambda: [(False, line([(16, 78), (84, 22)], 22)), (True, line([(14, 80), (86, 20)], 8))]
    add = lambda *many: [(True, d) for d in many]

    yield 'speed', add(chevron(34, 50, 1, 34), chevron(66, 50, 1, 34))
    yield 'slowness', add(chevron(34, 50, -1, 34), chevron(66, 50, -1, 34))
    yield 'strength', add(*sword())
    yield 'weakness', add(*sword()) + [(False, line([(44, 24), (56, 34), (54, 46), (70, 60)], 9))]
    yield 'haste', add(*pick())
    yield 'mining_fatigue', add(*pick()) + [(False, line([(22, 56), (34, 62), (36, 72), (50, 80)], 9))]
    yield 'regeneration', add(heart()) + [(False, plus(50, 46, 17, 11))]
    yield 'absorption', add(shield) + [(False, heart(50, 48, .62))]
    yield 'health_boost', add(heart(43, 54, .82)) + [(False, plus(80, 24, 16, 24)), (True, plus(80, 24, 14, 11))]
    yield 'instant_health', add(plus(50, 50, 36, 26))
    yield 'instant_damage', add(heart()) + [(False, line([(50, 10), (40, 34), (58, 50), (44, 68), (52, 96)], 9))]
    yield 'resistance', add(shield) + [(False, np.maximum(shield + 13, 50 - X))]
    yield 'fire_resistance', add(shield) + [(False, flame(.62, -14))]
    yield 'water_breathing', add(disc(38, 60, 30), disc(74, 28, 17), disc(80, 74, 10)) + [(False, disc(38, 60, 19)), (False, disc(74, 28, 8))]
    yield 'night_vision', add(eye()[0]) + [(False, disc(50, 50, 21)), (True, disc(50, 50, 12))]
    yield 'blindness', add(eye()[0]) + [(False, disc(50, 50, 21)), (True, disc(50, 50, 12))] + slash()
    yield 'darkness', add(disc(48, 50, 42)) + [(False, disc(66, 40, 35))]
    yield 'invisibility', add(*(line(arc(50, 50, 38, 38, a, a + 30, 8), 11) for a in range(0, 360, 60)), disc(50, 50, 11))
    yield 'hunger', add(meat) + [(False, line([(16, 22), (84, 78)], 22)), (True, line([(14, 20), (86, 80)], 8))]
    yield 'saturation', add(meat)
    yield 'poison', add(drop()) + [(False, disc(42, 60, 10)), (False, disc(60, 74, 7)), (False, disc(56, 46, 5))]
    yield 'wither', add(disc(50, 42, 38), solid([(30, 66), (70, 66), (68, 94), (32, 94)])) + [
        (False, disc(35, 46, 11)), (False, disc(65, 46, 11)), (False, solid([(50, 58), (56, 70), (44, 70)])), (False, line([(43, 82), (43, 98)], 5)), (False, line([(57, 82), (57, 98)], 5))]
    yield 'jump_boost', add(peak(34, 34), peak(68, 34))
    yield 'levitation', add(peak(24, 30), line([(50, 14), (50, 62)], 13), line([(20, 86), (80, 86)], 12))
    yield 'slow_falling', add(solid([(90, 6), (88, 34), (74, 58), (48, 72), (30, 70), (30, 50), (46, 24), (68, 10)]), line([(44, 58), (10, 92)], 8)) + [
        (False, line([(80, 18), (36, 64)], 5)), (False, line([(64, 60), (54, 48)], 5)), (False, line([(78, 44), (66, 34)], 5))]
    yield 'glowing', add(disc(50, 50, 20), *(line([(50 + 32 * math.cos(a), 50 + 32 * math.sin(a)), (50 + 43 * math.cos(a), 50 + 43 * math.sin(a))], 9)
                                             for a in np.arange(8) * math.pi / 4))
    yield 'nausea', add(line([(50 + (4 + a * 2.35) * math.cos(a), 50 + (4 + a * 2.35) * math.sin(a)) for a in np.linspace(0, 5.2 * math.pi, 90)], 9))
    yield 'luck', add(*(heart(50 + 22 * x, 48 + 22 * y, .5, turn) for x, y, turn in ((0, -1, 0), (1, 0, 90), (0, 1, 180), (-1, 0, -90))), line([(52, 50), (84, 92)], 7))
    yield 'dolphins_grace', add(*(line([(8 + i * 3, y + 9 * math.sin(i * .45)) for i in range(29)], 11) for y in (28, 54, 80)))
    yield 'hero_of_the_village', add(solid([(50 + (46 if i % 2 == 0 else 20) * math.sin(i * math.pi / 5), 53 - (46 if i % 2 == 0 else 20) * math.cos(i * math.pi / 5)) for i in range(10)]))
    yield 'ascension_combat/grievous_wounds', add(heart()) + [(False, line([(16, 30), (80, 66)], 8)), (False, line([(30, 14), (86, 46)], 8)), (False, line([(20, 54), (62, 80)], 8))]


def pieces(s):
    c = Canvas(-SIZE / 2 - 1, -SIZE / 2 - 1, SIZE + 2, SIZE + 2, s)
    k = SIZE / 100
    for name, parts in signs(c, k):
        cover = np.zeros(c.X.shape)
        for added, d in parts:
            here = c.cover(d * k)
            cover = np.maximum(cover, here) if added else cover * (1 - here)
        one = Canvas(c.x, c.y, c.w, c.h, s)
        one.paint(np.clip(one.blur(cover, .5) * 1.4, 0, 1), '#04060a', .6)
        yield 'effect/' + (name if '/' in name else 'minecraft/' + name), one.paint(cover, '#ffffff').piece()
