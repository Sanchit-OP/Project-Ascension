"""The runes' emblems and icons, as smooth solid pieces (kit.py). Meanings are those of tools/generate-rune-art.py."""
import numpy as np

from kit import Icon, arc, curve, flip, polar, ramp_of, rgb, rounded, star, taper, turned

PATHS = {
    'vanguard': ramp_of(['#3a2208', '#7c4e14', '#bb8423', '#ebb848', '#fff0b4']),
    'reaver': ramp_of(['#2c080e', '#6c1422', '#a82636', '#e2505a', '#ffc4c0']),
    'aetherwright': ramp_of(['#1c0c34', '#482280', '#7846c6', '#a87cf0', '#ead8ff']),
    'bulwark': ramp_of(['#0c182c', '#24406c', '#3c6ca8', '#6ea0dc', '#d4e8ff']),
}
LEAF = ramp_of(['#16240c', '#34541c', '#5c8a2e', '#9ccc58', '#e6ffbe'])
SLATE = ramp_of(['#1c1d22', '#3a3b42', '#6c6d76', '#a4a4ac', '#dcdce2'])
BRASS = ramp_of(['#241a0c', '#5e4a26', '#a88a50', '#dcc48c', '#fff4d0'])
CHALK = ramp_of(['#4e4460', '#8c8299', '#c8c0d4', '#ece6f4', '#ffffff'])
XP = ramp_of(['#123004', '#2c6a0c', '#5cb41e', '#9cf04c', '#e2ffb8'])


# ------------------------------------------------------------ emblems
def emblem_vanguard(i):
    """A banner under a spear's tip."""
    i.piece(0.34, 3).stroke([(50, 14), (50, 94)], 7)
    cloth = [(22, 34), (78, 34), (78, 92), (50, 74), (22, 92)]
    i.piece(0.5, 5, 3).poly(cloth).line([(24, 52), (50, 38), (76, 52)], 2.6).line([(24, 64), (50, 50), (76, 64)], 2.6)
    i.piece(0.72, 3).poly(rounded(15, 27, 85, 36, 4))
    i.piece(0.8, 4, 2).oval(15, 31.5, 6.5).oval(85, 31.5, 6.5)
    i.piece(0.74, 9).poly([(50, -4), (63, 16), (50, 30), (37, 16)])


def emblem_reaver(i):
    """Three claw marks."""
    for k, pts in enumerate((((46, 2), (40, 24), (27, 48), (4, 76)), ((74, 6), (66, 34), (49, 62), (20, 92)), ((97, 26), (90, 48), (76, 72), (50, 98)))):
        i.piece(0.5 + 0.06 * (k == 1), 8, 0, soft=0.6).poly(taper(pts, [0.6, 7.5, 8.2, 0.6]))
        i.pieces[-1].shine([(pts[1][0] - 3, pts[1][1] - 6), (pts[2][0] - 4, pts[2][1] - 4)], 1.3)


def emblem_aetherwright(i):
    """A comet."""
    i.piece(0.36, 5, 3).poly(taper([(58, 24), (34, 46), (8, 70)], [6, 4.4, 0.4]))
    i.piece(0.42, 5, 3).poly(taper([(76, 46), (56, 68), (30, 92)], [6, 4.4, 0.4]))
    i.piece(0.55, 8, 4).poly(taper([(68, 32), (38, 64), (2, 99)], [15, 9, 0.4])).shine([(50, 46), (20, 78)], 1.6)
    i.piece(0.62, 6).oval(70, 30, 25)
    i.piece(0.56, 5, 12, gem=True).oval(70, 30, 19).shine([(60, 24), (66, 17)], 4.4)


def emblem_bulwark(i):
    """A round shield, rimmed, riveted, with a boss."""
    i.piece(0.62, 5).oval(50, 50, 47)
    i.piece(0.40, 3, 7).oval(50, 50, 36)
    for a in range(0, 360, 45):
        i.pieces[-1].line([polar(50, 50, 17, a + 22.5), polar(50, 50, 35, a + 22.5)], 1.8)
    studs = i.piece(0.86, 2, 1.2, shadow=0.5)
    for a in range(0, 360, 45):
        studs.oval(*polar(50, 50, 41.5, a), 2.7)
    i.piece(0.66, 4).oval(50, 50, 17)
    i.piece(0.6, 6, 7).oval(50, 50, 11).shine([(45, 46), (47, 44)], 2.6)


# ------------------------------------------------------------ keystones
def conquerors_resolve(i):
    """A crown."""
    i.piece(0.24, 3).poly([(16, 74), (24, 40), (38, 58), (50, 34), (62, 58), (76, 40), (84, 74)])
    i.piece(0.52, 6, 2).poly([(12, 76), (6, 30), (29, 54), (50, 10), (71, 54), (94, 30), (88, 76)]).shine([(12, 42), (16, 66)], 1.5) \
        .line(curve([(18, 64), (50, 58), (82, 64)]), 2)
    i.piece(0.68, 4, 2).poly(curve([(10, 72), (50, 68), (90, 72), (89, 90), (50, 94), (11, 90)], True)).line(curve([(15, 87), (50, 90), (85, 87)]), 1.6)
    i.piece(0.62, 3, 6, gem=True).oval(50, 80.5, 7, 6).oval(28, 79.5, 4.4).oval(72, 79.5, 4.4)
    i.piece(0.82, 5, 4).oval(50, 9, 7.6).oval(6, 28, 6.4).oval(94, 28, 6.4)


def cadence(i):
    """A metronome, its arm mid swing."""
    i.piece(0.42, 5, 1).poly([(20, 92), (34, 12), (66, 12), (80, 92)])
    i.piece(0.16, 2, shadow=0.4).poly([(34, 72), (41, 22), (59, 22), (66, 72)])
    dial = i.piece(0.62, 1, shadow=0)
    for k in range(6):
        y = 28 + k * 7.5
        dial.stroke([(50 - 4 - (k % 2) * 3, y), (50 + 4 + (k % 2) * 3, y)], 1.6)
    i.piece(0.66, 4).poly(rounded(12, 82, 88, 95, 4))
    i.piece(0.58, 3).poly(rounded(30, 7, 70, 16, 4))
    i.piece(0.88, 2).stroke([(50, 80), (84, 6)], 4.6)
    i.piece(0.74, 6).poly(turned([(58, 24), (76, 24), (72, 42), (62, 42)], 25, 67, 33))
    i.piece(0.8, 4, 3).oval(50, 80, 6)


def vein_breaker(i):
    """A pick biting into ore that splits."""
    rock = [(54, 26), (72, 14), (94, 20), (98, 46), (90, 66), (66, 72), (50, 56)]
    i.piece(0.34, 10).poly(rock).line([(74, 16), (70, 36), (80, 48), (74, 70)], 3.4).line([(70, 36), (54, 42)], 2)
    i.piece(0.74, 3, 5, gem=True).poly([(82, 24), (91, 28), (88, 38), (79, 35)], [(84, 50), (92, 52), (86, 62), (79, 58)], [(60, 28), (67, 25), (66, 34), (60, 36)],
                                       [(60, 54), (68, 52), (68, 62), (62, 64)])
    i.piece(0.46, 4).stroke([(6, 95), (46, 50)], 8).line([(14, 80), (20, 86)], 2).line([(19, 74), (25, 80)], 2)
    i.piece(0.70, 8).poly(taper([(14, 26), (36, 32), (53, 48), (62, 78)], [0.6, 8, 8.4, 0.6])).shine([(22, 27), (38, 32), (50, 43)], 1.5)
    i.piece(0.56, 3).poly(turned(rounded(34, 32, 54, 52, 4), 48, 44, 42))


def not_yet(i):
    """A heart cut across, its lower third held apart: the share of the blow that waits."""
    under = [(-20, 74), (120, 46), (120, 130), (-20, 130)]
    over = [(-20, 74), (120, 46), (120, -30), (-20, -30)]
    i.piece(0.40, 8).poly([(x + 5, y + 13) for x, y in heart(47, 45, 42)]).cut([(x + 5, y + 13) for x, y in over])
    i.piece(0.70, 8, 9).poly(heart(47, 45, 42)).cut(under).shine([(19, 34), (27, 21)], 4)
    i.piece(0.94, 2, shadow=0).poly(taper([(12, 65.5), (46, 58.5), (84, 51)], [0.4, 1.5, 0.4]))


def ambush(i):
    """A dagger driven down, the streaks of its strike behind."""
    for a, b, w in (((6, 46), (34, 74), 5), ((4, 70), (22, 88), 4), ((46, 6), (74, 34), 5), ((70, 4), (88, 22), 4)):
        i.piece(0.30, 3).poly(taper([a, ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2), b], [0.4, w / 2, 0.4], False))
    i.piece(0.68, 9).poly([(30, 44), (44, 30), (74, 58), (97, 97), (58, 74)]).line([(42, 42), (78, 78)], 2.4).shine([(36, 45), (62, 71)], 1.2)
    i.piece(0.42, 4).stroke([(10, 10), (34, 34)], 10).line([(12, 20), (20, 12)], 2).line([(18, 26), (26, 18)], 2)
    i.piece(0.60, 4, 2).poly(taper([(18, 54), (35, 35), (54, 18)], [3, 6.6, 3]))
    i.piece(0.66, 3, 5, gem=True).oval(9, 9, 8.4)


def deadeye(i):
    """An arrow in the middle of a target."""
    for r, tone in ((40, 0.62), (32, 0.20), (24, 0.56), (15, 0.22), (8, 0.74)):
        i.piece(tone, 2.6 if tone > 0.4 else 1.2, shadow=0.25).oval(58, 42, r)
    i.piece(0.80, 2.4).stroke([(8, 92), (55, 45)], 5)
    for s in (1, -1):
        vane = [(8, 92), (4, 74), (20, 62), (25, 75)] if s > 0 else [(8, 92), (26, 96), (38, 80), (25, 75)]
        i.piece(0.60, 3).poly(vane).line([(9, 82), (22, 69)] if s > 0 else [(18, 91), (31, 78)], 1.5)
    i.piece(0.92, 4).poly([(66, 34), (48, 40), (60, 52)])


def predator(i):
    """Three claws raking down."""
    for k, o in enumerate((0, 25, 50)):
        pts = [(10 + o, 2), (22 + o, 32), (30 + o, 64), (34 + o, 98)]
        i.piece(0.50 + 0.07 * (k == 1), 9, 0, soft=0.6).poly(taper(pts, [0.6, 9.6, 8.4, 0.6])).shine([(14 + o, 20), (24 + o, 50)], 1.4)


def starfall(i):
    """A star falling."""
    i.piece(0.34, 4, 2).poly(taper([(74, 52), (56, 74), (36, 98)], [7, 4.6, 0.4]))
    i.piece(0.34, 4, 2).poly(taper([(46, 24), (24, 44), (4, 66)], [7, 4.6, 0.4]))
    i.piece(0.50, 7, 3).poly(taper([(62, 38), (34, 66), (4, 98)], [14, 8, 0.4])).shine([(44, 52), (18, 80)], 1.5)
    i.piece(0.66, 17, soft=0.5).poly(star(66, 34, 35, 15.5, 5, -78))
    i.piece(0.86, 4, 5, gem=True).oval(66, 34, 7.4)


def bolt(i):
    """A bolt of lightning that forks."""
    i.piece(0.44, 3).poly(taper([(40, 62), (22, 72), (18, 82), (5, 95)], [5, 3.6, 3, 0.4], False))
    i.piece(0.44, 3).poly(taper([(62, 40), (80, 46), (84, 58), (97, 66)], [4.4, 3.4, 2.8, 0.4], False))
    i.piece(0.66, 9, soft=0.6).poly([(58, 0), (18, 56), (44, 53), (26, 100), (84, 36), (55, 39), (76, 0)]).shine([(56, 6), (26, 50)], 1.6)


def scholar(i):
    """An open book under an orb of experience."""
    i.piece(0.34, 3).poly(curve([(0, 42), (26, 38), (50, 46), (74, 38), (100, 42)]) + curve([(100, 90), (74, 86), (50, 97), (26, 86), (0, 90)]))
    for side in (lambda p: p, flip):
        page = curve([(4, 38), (26, 33), (49, 43)]) + curve([(49, 90), (26, 80), (4, 84)])
        p = i.piece(0.84, 3, 2, shadow=0.7).poly(side(page))
        for k in range(4):
            y = 47 + k * 9
            p.line(side(curve([(12, y - 1.5), (26, y - 3), (41, y + 3)])), 1.7)
    i.piece(0.30, 2, shadow=0).stroke([(50, 44), (50, 92)], 2.4)
    i.piece(0.58, 5, 12, gem=True).oval(50, 17, 15.5).shine([(43, 12), (47, 7.5)], 3.6)


def slow_burn(i):
    """A globe going to motes: its upper side lifts off, piece by piece."""
    bite = curve([(38, 20), (56, 34), (58, 50), (72, 54), (90, 66)]) + [(110, 66), (110, -10), (38, -10)]
    i.piece(0.46, 8, 16).oval(40, 62, 35).cut(bite).line(arc(52, 54, 44, 26, 100, 165), 2).shine([(17, 54), (25, 42)], 3.4)
    i.piece(0.92, 2.4, shadow=0).poly(taper([(39, 27), (55, 37), (58, 50), (71, 55), (75, 60)], [0.4, 2.2, 2.2, 2.2, 0.4]))
    for x, y, r, tone in ((72, 40, 8, 0.62), (57, 20, 7, 0.60), (84, 24, 6.4, 0.74), (72, 5, 5, 0.80), (95, 5, 4.2, 0.90)):
        i.piece(tone, 3, 4, gem=True, shadow=0.4).oval(x, y, r)


def brace(i):
    """A shield, the shockwave breaking to either side."""
    for r, w, tone in ((47, 5, 0.60), (38, 4, 0.40)):
        for a in (180, 0):
            pts = arc(50, 48, r, r, a - 42, a + 42)
            i.piece(tone, 3).poly(taper(pts, [0.4] + [w * 0.62] * (len(pts) - 2) + [0.4], False))
    shield = curve([(50, 6), (62, 12), (78, 14)]) + curve([(78, 14), (78, 48), (66, 74), (50, 94)]) + curve([(50, 94), (34, 74), (22, 48), (22, 14)]) + curve([(22, 14), (38, 12), (50, 6)])
    i.piece(0.64, 5).poly(shield)
    inner = [(50 + (x - 50) * 0.74, 48 + (y - 48) * 0.76) for x, y in shield]
    i.piece(0.42, 4, 3).poly(inner).line([(50, 18), (50, 80)], 2.6).line(curve([(31, 38), (50, 44), (69, 38)]), 2.2)
    i.piece(0.78, 4, 3).oval(50, 42, 6.6)


def pack_leader(i):
    """A paw print."""
    pad = curve([(50, 48), (67, 56), (78, 74), (70, 90), (50, 86), (30, 90), (22, 74), (33, 56)], True)
    i.piece(0.52, 8, 6).poly(pad).shine([(35, 66), (42, 58)], 2.6)
    for x, y, rx, ry, deg in ((15, 42, 10, 14, -24), (36, 21, 10, 15, -8), (64, 21, 10, 15, 8), (85, 42, 10, 14, 24)):
        i.piece(0.56, 7, 4).poly(turned(arc(x, y, rx, ry, 0, 360), deg, x, y)).shine([(x - 3, y - 6), (x - 1, y - 8)], 2)


def overheal(i):
    """A shield with a heart in it."""
    shield = curve([(50, 4), (66, 10), (86, 12)]) + curve([(86, 12), (86, 48), (72, 76), (50, 97)]) + curve([(50, 97), (28, 76), (14, 48), (14, 12)]) + curve([(14, 12), (34, 10), (50, 4)])
    i.piece(0.64, 5).poly(shield)
    i.piece(0.30, 3).poly([(50 + (x - 50) * 0.78, 48 + (y - 48) * 0.80) for x, y in shield])
    i.piece(0.70, 6, 9, gem=True).poly(heart(50, 47, 25)).shine([(36, 41), (41, 35)], 3)


def heart(cx, cy, r):
    side = [(0, -0.52), (0.30, -0.92), (0.74, -0.86), (0.98, -0.42), (0.80, 0.14), (0.40, 0.58), (0, 0.96)]
    right = curve(side)
    return [(cx + x * r, cy + y * r) for x, y in right] + [(cx - x * r, cy + y * r) for x, y in right[::-1]]


# ------------------------------------------------------------ minors
def second_wind(i):
    """A heart, a curl of wind across it."""
    i.piece(0.50, 8, 9).poly(heart(48, 50, 43)).shine([(20, 38), (28, 26)], 4)
    gust = curve([(8, 72), (40, 66), (68, 58), (86, 44), (82, 28), (68, 30), (70, 42)])
    i.piece(0.90, 3).poly(taper(gust[::4] + [gust[-1]], [0.6] + [4.6] * (len(gust[::4]) - 1) + [1.6]))
    i.piece(0.84, 2).poly(taper([(26, 84), (52, 78), (80, 66), (96, 56)], [0.4, 3, 2.6, 0.4]))


def momentum(i):
    """A ball rolling, its speed behind it."""
    for y, x0, x1, w in ((26, 12, 46, 3.6), (43, 0, 34, 4), (60, 4, 34, 4), (77, 14, 46, 3.6)):
        i.piece(0.44, 3).poly(taper([(x0, y), ((x0 + x1) / 2 + 6, y), (x1, y)], [0.4, w, w * 0.8], False))
    i.piece(0.50, 6, 18).oval(66, 52, 31).line(arc(48, 52, 31, 38, -52, 52), 2.2).line(arc(84, 52, 31, 38, 128, 232), 2.2).shine([(50, 40), (57, 32)], 4)


def blooded(i):
    """A drop of blood."""
    drop = curve([(50, 0), (62, 24), (80, 50), (82, 70), (68, 91), (50, 97), (32, 91), (18, 70), (20, 50), (38, 24)], True)
    i.piece(0.50, 7, 14, gem=True).poly(drop).shine(curve([(31, 58), (31, 68), (37, 78)]), 4.6).shine([(48, 24), (42, 34)], 2)


def relentless_strikes(i):
    """A blade mid swing, the arc of the last swing behind it."""
    for r, w, tone in ((72, 5, 0.36), (56, 4, 0.30)):
        pts = arc(8, 8, r, r, 2, 88)
        i.piece(tone, 3).poly(taper(pts, [0.4] + [w * k / len(pts) + 0.6 for k in range(1, len(pts) - 1)] + [0.4], False))
    i.piece(0.66, 9).poly([(20, 66), (34, 80), (88, 32), (98, 2), (68, 12)]).line([(30, 70), (86, 14)], 2.6).shine([(26, 64), (70, 18)], 1.4)
    i.piece(0.56, 4, 2).poly(taper([(12, 58), (27, 73), (42, 88)], [3, 6, 3]))
    i.piece(0.40, 4).stroke([(6, 94), (20, 80)], 9)


def killing_surge(i):
    """A flame."""
    outer = curve([(50, 98), (24, 90), (13, 66), (22, 44), (30, 52), (34, 30), (48, 0), (56, 26), (66, 40), (72, 26), (86, 52), (86, 74), (74, 92)], True)
    i.piece(0.44, 9, 3).poly(outer).shine(curve([(22, 70), (24, 58)]), 2)
    i.piece(0.72, 7, 3).poly(curve([(50, 95), (32, 86), (30, 68), (42, 56), (48, 36), (60, 56), (70, 66), (68, 84)], True))
    i.piece(0.98, 5, 3, shadow=0.3).poly(curve([(50, 93), (41, 84), (43, 72), (51, 60), (58, 74), (58, 85)], True))


def giant_slayer(i):
    """A great stone giant's head, split by a crack."""
    body = [(6, 96), (12, 52), (24, 22), (48, 4), (74, 14), (88, 44), (94, 96)]
    i.piece(0.42, 11).poly(body).line([(58, 6), (46, 30), (60, 44), (42, 66), (54, 80), (46, 97)], 4.6).line([(60, 44), (76, 52)], 2.4).line([(42, 66), (26, 72)], 2.4)
    i.piece(0.94, 2, shadow=0.2).poly([(24, 44), (38, 48), (36, 54), (25, 51)], [(68, 40), (80, 36), (80, 44), (70, 47)])


def pounce(i):
    """A leap that comes down hard."""
    leap = curve([(4, 92), (12, 48), (36, 16), (64, 20), (76, 48)])
    pick = leap[::6] + [leap[-1]]
    i.piece(0.50, 4).poly(taper(pick, [0.6 + 7.4 * k / (len(pick) - 1) for k in range(len(pick))])).shine(curve([(18, 48), (34, 26)]), 1.4)
    i.piece(0.70, 9).poly([(52, 50), (100, 42), (84, 94)])
    i.piece(0.34, 2).poly(taper([(58, 97), (80, 99), (100, 96)], [0.4, 2.4, 0.4]))


def drop_in(i):
    """A plate with a hole punched through it."""
    plate = curve([(6, 16), (50, 8), (94, 16)]) + curve([(94, 16), (90, 56), (50, 97)]) + curve([(50, 97), (10, 56), (6, 16)])
    i.piece(0.52, 6, 2).poly(plate).line([(36, 34), (16, 22)], 2.2).line([(64, 56), (82, 62)], 2.2).line([(52, 64), (48, 88)], 2.2).line([(64, 34), (76, 22)], 1.8)
    i.piece(0.70, 4, shadow=0.4).poly(star(50, 47, 25, 18, 9, -80))
    i.piece(0.04, 1, shadow=0).oval(50, 47, 14)
    i.piece(0.88, 2, 1, shadow=0.5).oval(16, 24, 3).oval(84, 24, 3).oval(50, 90, 3)


def vanish(i):
    """Smoke, its last wisps drifting off."""
    i.piece(0.34, 6, 5).oval(76, 58, 17).oval(22, 62, 17)
    i.piece(0.48, 8, 7).oval(48, 52, 25).shine(curve([(32, 46), (38, 36), (47, 32)]), 2.4)
    i.piece(0.56, 6, 5).oval(28, 74, 17).oval(54, 74, 20).oval(78, 76, 15)
    i.piece(0.44, 4, 3).oval(82, 28, 8).oval(94, 9, 4.6)


def finishing_blow(i):
    """A coin cut clean in two."""
    cut = [((-6, 106), (106, -6))]
    for s, tone in ((-1, 0.56), (1, 0.44)):
        o = 5.5 * s
        p = i.piece(tone, 5, 3).oval(50 + o, 50 + o, 41)
        p.cut([(-20 + 0, 120), (120, -20), (120, 120)] if s < 0 else [(-20, 120), (120, -20), (-20, -20)])
        p.line(arc(50 + o, 50 + o, 31, 31, 140 if s < 0 else -40, 310 if s < 0 else 130), 2)
    i.pieces[0].shine([(20, 42), (28, 28)], 2.4)
    i.piece(0.96, 1.6, shadow=0).poly(taper([(4, 96), (50, 50), (96, 4)], [0.3, 2.2, 0.3], False))


def overkill(i):
    """An impact bursting, a drop flung clear."""
    i.piece(0.36, 5).poly(star(43, 57, 43, 21, 9, -60))
    i.piece(0.62, 10, soft=0.6).poly(star(43, 57, 32, 15, 7, -72))
    i.piece(0.94, 4, 4, shadow=0.3).oval(43, 57, 8)
    i.piece(0.58, 4, 7, gem=True).poly(turned(curve([(86, 0), (94, 14), (92, 24), (84, 27), (77, 22), (78, 12)], True), 28, 85, 14))


def trophy_hunter(i):
    """Tally marks: four and a stroke across."""
    for k, x in enumerate((15, 35, 55, 75)):
        i.piece(0.52, 4.6).poly(taper([(x + 3, 6), (x + 1, 48), (x + 4, 94)], [3, 5.8, 1.6]))
    i.piece(0.78, 4.6).poly(taper([(0, 80), (48, 52), (100, 18)], [1.2, 6, 2.2]))


def attunement(i):
    """A faceted crystal."""
    for pts, tone in (([(50, 0), (22, 28), (40, 32)], 0.86), ([(50, 0), (40, 32), (62, 32)], 0.72), ([(50, 0), (62, 32), (78, 28)], 0.50),
                      ([(22, 28), (40, 32), (40, 68), (22, 72)], 0.68), ([(40, 32), (62, 32), (62, 68), (40, 68)], 0.52),
                      ([(62, 32), (78, 28), (78, 72), (62, 68)], 0.30), ([(22, 72), (40, 68), (50, 100)], 0.48),
                      ([(40, 68), (62, 68), (50, 100)], 0.36), ([(62, 68), (78, 72), (50, 100)], 0.20)):
        i.piece(tone, 1.6, shadow=0).poly(pts)
    i.pieces[3].shine([(28, 36), (28, 62)], 2.2)
    i.piece(0.62, 4, 1.5).poly([(8, 56), (18, 66), (16, 88), (6, 78)], [(90, 48), (96, 60), (92, 82), (84, 70)])


def unweave(i):
    """A ward ring broken open."""
    ring = arc(44, 56, 41, 41, -12, 282) + arc(44, 56, 27, 27, 282, -12)
    i.piece(0.52, 6, 1).poly(ring).line(arc(44, 56, 34, 34, 4, 268), 2)
    for a in (40, 100, 160, 220):
        i.pieces[-1].line([polar(44, 56, 28, a), polar(44, 56, 40, a)], 2)
    i.piece(0.76, 5).poly([(66, 10), (84, 0), (84, 18)], [(84, 26), (100, 28), (90, 42)], [(60, 28), (74, 24), (70, 38)])
    i.piece(0.60, 3, 5, gem=True).oval(44, 56, 9)


def cloudstep(i):
    """A cloud, an arrow rising clear of it."""
    i.piece(0.40, 6, 5).oval(24, 76, 18, 16).oval(78, 77, 18, 15)
    i.piece(0.52, 7, 6).oval(50, 68, 23, 20).shine(curve([(35, 62), (42, 54), (52, 51)]), 2.4)
    i.piece(0.60, 5, 4).oval(34, 82, 19, 13).oval(64, 83, 21, 13)
    i.piece(0.86, 6).poly([(50, -4), (74, 24), (59, 24), (59, 44), (41, 44), (41, 24), (26, 24)])


def heavy_sky(i):
    """A heavy star falling onto a line that sags under it."""
    for x, y0, y1, w in ((32, -4, 26, 3.4), (50, -10, 18, 4.4), (68, -4, 26, 3.4)):
        i.piece(0.44, 3).poly(taper([(x, y0), (x, (y0 + y1) / 2), (x, y1)], [0.3, w * 0.7, w], False))
    i.piece(0.54, 8, 20).oval(50, 47, 27).shine([(35, 38), (43, 29)], 4.4)
    i.piece(0.66, 4).poly(taper([(-4, 52), (14, 60), (26, 78), (50, 88), (74, 78), (86, 60), (104, 52)], [1, 3.4, 4.6, 5.4, 4.6, 3.4, 1]))


def siphon(i):
    """A goblet drinking magic back."""
    i.piece(0.48, 4, 3).poly(curve([(22, 92), (34, 84), (45, 78), (46, 56)]) + curve([(54, 56), (55, 78), (66, 84), (78, 92)]))
    i.piece(0.60, 4).poly(arc(50, 92, 30, 7, 0, 360))
    i.piece(0.50, 7, 6).poly(curve([(12, 14), (16, 40), (34, 60), (50, 63)]) + curve([(50, 63), (66, 60), (84, 40), (88, 14)])).shine(curve([(21, 28), (27, 42)]), 2.6)
    i.piece(0.70, 3).poly(arc(50, 14, 39, 10, 0, 360))
    i.piece(0.86, 3, 4, gem=True, shadow=0.3).poly(arc(50, 15, 31, 6.6, 0, 360))
    i.piece(0.74, 3, 3, gem=True).oval(50, 72, 5.4)


def quickening(i):
    """An hourglass running fast."""
    glass = curve([(24, 14), (28, 34), (46, 50), (28, 66), (24, 86)]) + curve([(76, 86), (72, 66), (54, 50), (72, 34), (76, 14)])
    i.piece(0.24, 4, 5, gem=True).poly(glass)
    i.piece(0.88, 3, 2, shadow=0).poly(curve([(33, 32), (50, 34), (67, 32)]) + [(53, 50), (47, 50)], curve([(30, 85), (36, 74), (50, 64), (64, 74), (70, 85)]))
    i.piece(0.95, 1, shadow=0).stroke([(50, 48), (50, 68)], 2.4)
    i.piece(0.46, 2.4).stroke([(17, 14), (17, 86)], 4.4).stroke([(83, 14), (83, 86)], 4.4)
    i.piece(0.62, 4).poly(rounded(8, 2, 92, 15, 4), rounded(8, 85, 92, 98, 4))


def gathering_charge(i):
    """A spiral drawing in to a bright core."""
    for turn_, tone in ((0, 0.56), (180, 0.40)):
        pts = [polar(50, 50, 47 - 36 * k / 40, turn_ + k * 9.5) for k in range(41)]
        i.piece(tone, 4.5).poly(taper(pts, [0.5] + [6.2 - 3.0 * k / 40 for k in range(1, 40)] + [1.4], False))
    i.piece(0.80, 4, 8, gem=True).oval(50, 50, 12.5).shine([(46, 46), (47.5, 44.5)], 3)


def plating(i):
    """A breastplate."""
    body = curve([(30, 8), (50, 18), (70, 8)]) + curve([(94, 18), (92, 44), (82, 60), (80, 88), (50, 98)]) + curve([(50, 98), (20, 88), (18, 60), (8, 44), (6, 18)])
    i.piece(0.50, 7, 5).poly(body).line([(50, 24), (50, 94)], 2.8).line(curve([(18, 58), (34, 64), (49, 56)]), 2.4).line(flip(curve([(18, 58), (34, 64), (49, 56)])), 2.4) \
        .line(curve([(22, 76), (36, 80), (49, 75)]), 2).line(flip(curve([(22, 76), (36, 80), (49, 75)])), 2)
    i.piece(0.66, 5, 2).poly(curve([(2, 26), (12, 8), (30, 6), (34, 18), (20, 32), (8, 38)], True), flip(curve([(2, 26), (12, 8), (30, 6), (34, 18), (20, 32), (8, 38)], True)))
    i.piece(0.86, 2, 1).oval(16, 21, 3).oval(84, 21, 3)


def unbowed(i):
    """An anvil, and the blow it does not feel."""
    i.piece(0.40, 5).poly([(18, 96), (18, 84), (34, 74), (36, 56), (70, 56), (72, 74), (86, 84), (86, 96)])
    i.piece(0.56, 5).poly(curve([(0, 36), (16, 46), (32, 56)]) + [(76, 60), (84, 48), (98, 44), (98, 30), (26, 30), (26, 36)]).shine([(30, 33), (94, 33)], 2)
    for a, r in ((-90, 23), (-128, 20), (-52, 20)):
        x, y = polar(60, 26, 8, a)
        i.piece(0.92, 2).poly(taper([(x, y), polar(60, 26, r * 0.7, a), polar(60, 26, r, a)], [0.6, 2.6, 0.4], False))


def deep_roots(i):
    """A stump, its roots spreading."""
    for pts in (((38, 56), (28, 68), (18, 78), (0, 90)), ((62, 56), (72, 68), (82, 78), (100, 90)), ((44, 60), (38, 76), (30, 86), (24, 100)),
                ((56, 60), (62, 76), (70, 86), (76, 100)), ((50, 60), (50, 76), (47, 88), (50, 102))):
        i.piece(0.42, 5, 2).poly(taper(pts, [9, 6, 4, 0.5]))
    i.piece(0.50, 6, 4).poly(curve([(26, 14), (30, 40), (22, 66)]) + curve([(78, 66), (70, 40), (74, 14)])).line(curve([(40, 26), (42, 44), (38, 64)]), 2).line(curve([(56, 26), (56, 46), (60, 62)]), 2)
    i.piece(0.80, 3).poly(arc(50, 14, 26, 11, 0, 360)).line(arc(50, 14, 16, 6.4, 0, 360), 1.6).line(arc(50, 14, 7, 2.8, 0, 360), 1.6)


def riposte(i):
    """A blow turned back off a shield."""
    shield = curve([(2, 22), (28, 16), (56, 22)]) + curve([(56, 22), (54, 60), (29, 95)]) + curve([(29, 95), (4, 60), (2, 22)])
    i.piece(0.62, 5).poly(shield)
    i.piece(0.42, 4, 2).poly([(29 + (x - 29) * 0.72, 52 + (y - 52) * 0.76) for x, y in shield]).line([(29, 30), (29, 78)], 2.4)
    back = curve([(98, 88), (76, 74), (66, 50), (78, 26)])
    i.piece(0.74, 4).poly(taper(back[::5] + [back[-1]], [0.5] + [5.4] * (len(back[::5]) - 1) + [5.0]))
    i.piece(0.82, 6).poly([(62, 26), (94, 0), (92, 40)])


def revitalize(i):
    """A flower opening."""
    for k in range(5):
        a = -90 + k * 72
        x, y = polar(50, 52, 28, a)
        petal = turned(curve([(x, y - 19), (x + 16, y - 6), (x + 11, y + 14), (x, y + 21), (x - 11, y + 14), (x - 16, y - 6)], True), a + 90, x, y)
        i.piece(0.52, 6, 5, shadow=0.7).poly(petal).line([polar(50, 52, 14, a), polar(50, 52, 36, a)], 1.8)
    i.piece(0.88, 5, 5).oval(50, 52, 11.5)
    dots = i.piece(0.42, 1, 1, shadow=0)
    for a in range(0, 360, 60):
        dots.oval(*polar(50, 52, 6, a), 1.6)


def challenge(i):
    """A war horn."""
    horn = [(6, 92), (14, 66), (32, 44), (56, 30), (78, 26)]
    i.piece(0.50, 8, 4).poly(taper(horn, [3.4, 7, 11, 15.5, 21])).shine(curve([(12, 70), (28, 44), (50, 26)]), 1.8)
    i.piece(0.72, 3).poly(taper([(24, 40), (36, 56)], [5, 5], False), taper([(48, 18), (58, 46)], [5, 5], False))
    i.piece(0.66, 4).poly(turned(arc(82, 25, 11, 27, 0, 360), -8, 82, 25))
    i.piece(0.12, 3).poly(turned(arc(83, 25, 6, 20, 0, 360), -8, 83, 25))
    i.piece(0.76, 3, 2).oval(6, 92, 5.4)


EMBLEMS = {'vanguard': emblem_vanguard, 'reaver': emblem_reaver, 'aetherwright': emblem_aetherwright, 'bulwark': emblem_bulwark}
KEYSTONES = {'vanguard': ('conquerors_resolve', 'cadence', 'not_yet'), 'reaver': ('ambush', 'deadeye', 'predator'),
             'aetherwright': ('starfall', 'arc', 'slow_burn'), 'bulwark': ('brace', 'pack_leader', 'overheal')}
MINORS = {'vanguard': ('second_wind', 'momentum', 'blooded', 'relentless_strikes', 'killing_surge', 'giant_slayer'),
          'reaver': ('pounce', 'drop_in', 'vanish', 'finishing_blow', 'overkill', 'trophy_hunter'),
          'aetherwright': ('attunement', 'unweave', 'heavy_sky', 'siphon', 'quickening', 'gathering_charge'),
          'bulwark': ('plating', 'unbowed', 'deep_roots', 'riposte', 'revitalize', 'challenge')}
WORLD = ('vein_breaker', 'scholar', 'cloudstep')           # no path's: leaf green, RuneKit.world


def shades(colour):
    """A ramp round one colour."""
    c = rgb(colour)
    return np.array([c * 0.20, c * 0.48, c * 0.92, c + (1 - c) * 0.32, c + (1 - c) * 0.72, np.array([1, 0.985, 0.95])])


# ------------------------------------------------------------ shards
STAT = {'ad': '#f0903c', 'as': '#f0d850', 'ms': '#dce4ec', 'armor': '#d8b070', 'mr': '#9c90f8', 'hp': '#62c86a'}


def shard_ad(i):
    i.piece(0.62, 9).poly([(28, 60), (40, 72), (86, 34), (96, 4), (66, 14)]).line([(36, 64), (82, 18)], 3)
    i.piece(0.56, 4).poly(taper([(14, 50), (32, 68), (50, 86)], [4, 7, 4]))
    i.piece(0.42, 4).stroke([(8, 92), (24, 76)], 11)


def shard_as(i):
    for o, tone in ((-19, 0.52), (19, 0.66)):
        i.piece(tone, 8).poly([(56 + o, 4), (24 + o, 54), (46 + o, 52), (38 + o, 98), (76 + o, 42), (54 + o, 44), (70 + o, 4)])


def shard_ms(i):
    for o, tone in ((0, 0.46), (30, 0.58), (60, 0.72)):
        i.piece(tone, 7).poly([(2 + o, 14), (18 + o, 14), (42 + o, 50), (18 + o, 86), (2 + o, 86), (24 + o, 50)])


def shard_armor(i):
    shield = curve([(50, 4), (68, 12), (90, 14)]) + curve([(90, 14), (88, 52), (50, 97)]) + curve([(50, 97), (12, 52), (10, 14)]) + curve([(10, 14), (32, 12), (50, 4)])
    i.piece(0.60, 6).poly(shield)
    i.piece(0.42, 5, 3).poly([(50 + (x - 50) * 0.70, 47 + (y - 47) * 0.72) for x, y in shield]).line([(50, 20), (50, 78)], 3)


def shard_mr(i):
    i.piece(0.62, 6).oval(50, 50, 46)
    i.piece(0.56, 6, 18, gem=True).oval(50, 50, 36).shine([(34, 38), (42, 28)], 6)


def shard_hp(i):
    i.piece(0.54, 8, 10).poly(heart(50, 50, 47)).shine([(20, 38), (28, 25)], 5)


SHARDS = {'ad': shard_ad, 'as': shard_as, 'ms': shard_ms, 'armor': shard_armor, 'mr': shard_mr, 'hp': shard_hp}


def padlock(i):
    i.piece(0.52, 4).poly(arc(50, 38, 25, 28, 180, 360) + [(75, 54), (64, 54)] + arc(50, 38, 14, 17, 360, 180) + [(36, 54), (25, 54)])
    i.piece(0.44, 6, 2).poly(rounded(14, 48, 86, 96, 8))
    i.piece(0.08, 1.4, shadow=0).oval(50, 66, 7).poly([(46, 68), (54, 68), (57, 84), (43, 84)])


def orb(i):
    """Experience."""
    i.piece(0.52, 5, 20, gem=True).oval(50, 50, 44).shine([(33, 38), (42, 27)], 8)


def chalk(i):
    """A stick of rune chalk, amethyst in its grain."""
    i.piece(0.62, 10, 4).poly(turned(rounded(38, 2, 62, 98, 10), 45)).line([(34, 54), (46, 66)], 2).line([(54, 34), (66, 46)], 2)
    i.piece(0.52, 2, 2, ramp=PATHS['aetherwright'], shadow=0.3).poly([(42, 50), (50, 46), (54, 54), (46, 58)], [(66, 24), (73, 22), (74, 30), (68, 32)], [(24, 72), (30, 70), (32, 78), (26, 80)])


def drawn(draw, ramp, **how):
    icon = Icon(ramp)
    draw(icon)
    return icon.draw(**how)


FUNCTIONS = {name: globals()['bolt' if name == 'arc' else name] for group in (KEYSTONES, MINORS, {'world': WORLD}) for names in group.values()
             for name in names}


# ---------------------------------------------------------------- the skill page: stats the shards do not have
def stat_leth(i):
    """Three claw marks: through any armour."""
    for x, y, long, tone in ((-24, 4, 0.86, 0.50), (0, 0, 1.0, 0.62), (24, 4, 0.86, 0.72)):
        points = [(70 + x, 6 + y), (56 + x, 34), (44 + x, 62), (30 + x, 6 + 88 * long)]
        i.piece(tone, 6, 2).poly(taper(points, [1, 7.5, 8, 1]))


def stat_pen(i):
    """A spearhead through a plate."""
    i.piece(0.36, 5, 2).poly(rounded(6, 54, 94, 76, 6)).cut([(36, 50), (64, 50), (58, 80), (42, 80)])
    i.piece(0.46, 4).stroke([(50, 40), (50, 95)], 11)
    i.piece(0.68, 12).poly([(50, 2), (76, 44), (58, 40), (50, 50), (42, 40), (24, 44)]).line([(50, 8), (50, 42)], 2.4)


def stat_omni(i):
    """A drop of blood."""
    drop = curve([(50, 3), (64, 28), (82, 54), (80, 78), (50, 96), (20, 78), (18, 54), (36, 28)], closed=True)
    i.piece(0.52, 9, 14, gem=True).poly(drop).shine([(33, 64), (34, 52), (41, 40)], 6)


def stat_dig(i):
    """A pickaxe."""
    i.piece(0.36, 5, 2).stroke([(20, 90), (64, 36)], 12)
    head = taper([(18, 22), (52, 16), (80, 34), (90, 74)], [1.5, 9, 10, 1.5])
    i.piece(0.66, 7).poly(head).line([(40, 19), (64, 22), (80, 42)], 2)


def stat_reach(i):
    """An arrow from a hand's ring to a block far off."""
    i.piece(0.60, 7).poly(rounded(74, 12, 98, 88, 5)).line([(86, 20), (86, 80)], 2.8)
    i.piece(0.44, 6).oval(17, 50, 17).cut_oval(17, 50, 7)
    i.piece(0.72, 8).poly([(28, 41), (44, 41), (44, 18), (72, 50), (44, 82), (44, 59), (28, 59)])


def stat_fall(i):
    """A feather."""
    vane = curve([(90, 6), (92, 30), (78, 56), (54, 74), (28, 80)]) + curve([(28, 80), (22, 62), (34, 38), (58, 18), (90, 6)])
    i.piece(0.66, 7, 4).poly(vane).cut([(84, 44), (62, 50), (76, 60)], [(24, 50), (42, 52), (22, 62)]).line([(80, 18), (30, 76)], 3)
    i.piece(0.48, 3).poly(taper([(40, 64), (24, 80), (8, 95)], [2.5, 3.6, 2]))


def stat_step(i):
    """Three stairs."""
    for x, y, tone in ((66, 14, 0.50), (36, 41, 0.60), (6, 68, 0.72)):
        i.piece(tone, 6).poly(rounded(x, y, 96, y + 28, 3))


def stat_power(i):
    """Three crystals out of one root: Magic Power."""
    for points, tone in (([(20, 40), (33, 52), (40, 90), (30, 92), (14, 66)], 0.44), ([(80, 40), (67, 52), (60, 90), (70, 92), (86, 66)], 0.56)):
        i.piece(tone, 6, 6, gem=True).poly(points)
    i.piece(0.66, 8, 10, gem=True).poly([(50, 2), (68, 26), (64, 78), (50, 97), (36, 78), (32, 26)]).line([(50, 8), (50, 92)], 1.6).shine([(41, 58), (41, 28)], 4)


def compass(i):
    """The middle of the web: a star with four long points and four short ones."""
    i.piece(0.42, 8).poly(turned(star(50, 50, 32, 12, 4), 45))
    i.piece(0.64, 14).poly(star(50, 50, 50, 11, 4)).line([(50, 6), (50, 94)], 1.4).line([(6, 50), (94, 50)], 1.4)
    i.piece(0.60, 5, 6, gem=True, ramp=PATHS['vanguard']).oval(50, 50, 9).shine([(47, 48), (50, 45)], 3)


STAT_ONLY = {'leth': (stat_leth, '#f0b060'), 'pen': (stat_pen, '#f0805c'), 'omni': (stat_omni, '#e05858'), 'dig': (stat_dig, '#c8a878'),
             'reach': (stat_reach, '#a0d8e8'), 'fall': (stat_fall, '#e8ecf4'), 'step': (stat_step, '#c8d0a0'), 'power': (stat_power, '#d07cff')}


# ---------------------------------------------------------------- the library page
PAPER = ramp_of(['#5a4a30', '#96845e', '#cdb98c', '#efe2bc', '#fffaf0'])
LEATHER = ramp_of(['#1e120c', '#4a2c1c', '#7c4e34', '#a8754e', '#dcae84'])


def closed_book(i, leather, gem):
    i.piece(0.60, 3, ramp=PAPER).poly(rounded(24, 12, 91, 95, 5)).line([(88, 20), (88, 90)], 1.6).line([(30, 91), (86, 91)], 1.6)
    i.piece(0.50, 6, 3, ramp=leather).poly(rounded(11, 4, 82, 87, 7)).line([(27, 7), (27, 84)], 3)
    for x, y, a, b in ((82, 4, -20, 20), (82, 87, -20, -20)):
        i.piece(0.66, 3, ramp=BRASS, shadow=0.6).poly([(x, y), (x + a, y), (x, y + b)])
    if gem:
        i.piece(0.60, 4, ramp=BRASS).oval(55, 46, 18).cut_oval(55, 46, 11)
        i.piece(0.66, 5, 8, gem=True).oval(55, 46, 12).shine([(50, 43), (54, 39)], 4)
    else:
        i.piece(0.58, 3, ramp=BRASS, shadow=0.5).poly([(27, 24), (82, 24), (82, 30), (27, 30)], [(27, 61), (82, 61), (82, 67), (27, 67)])


def tome(i):
    """An enchanted book."""
    closed_book(i, PATHS['aetherwright'], True)


def blank(i):
    """A plain book."""
    closed_book(i, LEATHER, False)


def picked(i):
    """Chosen: a ring with a tick in it."""
    i.piece(0.56, 5).oval(50, 50, 47).cut_oval(50, 50, 36)
    i.piece(0.72, 6, ramp=PATHS['vanguard']).poly([(26, 47), (37, 37), (47, 50), (72, 20), (84, 30), (49, 74)])


def unpicked(i):
    i.piece(0.40, 5).oval(50, 50, 47).cut_oval(50, 50, 36)


def onward(i):
    """An arrow from the blank book to the finished one."""
    i.piece(0.58, 5).poly([(2, 44), (70, 44), (70, 30), (98, 50), (70, 70), (70, 56), (2, 56)])
