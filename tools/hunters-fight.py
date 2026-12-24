#!/usr/bin/env python3
"""The numbers of Pip and his four hunters, on paper (docs/progression/hunters-fight.md section 3).

Nothing in the game reads this file. It holds the proposed numbers in one place and prints the tables of
that document, so that a changed number can be judged again in a second.

  python tools/hunters-fight.py

Kill times come from tools/time-to-kill.py, which reads the weapons from the game's own data. Everything
under "GUESSES" is a guess about how people play, not a measurement: the first real fight replaces it.
"""

import importlib.util
import os
import statistics

HERE = os.path.dirname(os.path.abspath(__file__))
SPEC = importlib.util.spec_from_file_location('time_to_kill', os.path.join(HERE, 'time-to-kill.py'))
TTK = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(TTK)
TTK.STEP = 0.02
TTK.MAX_SECONDS = 3000.0

# ---- The proposal ----------------------------------------------------------------------------------------
#            health on Normal, Armor, Magic Resist
HUNTERS = {'Wardhound': (1100, 80, 40), 'Gaunt': (1200, 70, 60), 'Kite': (900, 60, 60), 'Stilt': (1700, 140, 40)}
PIP = (3600, 180, 100)
HEALTH = {'Easy': 0.85, 'Normal': 1.0, 'Hard': 1.25}         # as the other bosses (balance.md section 5)
DAMAGE = {'Easy': 0.85, 'Normal': 1.0, 'Hard': 1.20}         # our own percent, before the game's own rule below
PER_EXTRA_PLAYER = 0.8                                       # how much more of a fight each further player makes it
SIGN, HIT, PIP_ANNOUNCES = 1.3, 1.2, 0.4                     # seconds: the average sign, the hit and getting up, the token
PAUSE = {1: 3.5, 2: 3.5, 3: 2.5, 4: 2.0}                     # seconds between a hunter's attacks, by players
PIP_PAUSE = 1.4
HITS = [('Hunter, light', 20, 'physical'), ('Hunter, normal', 30, 'physical'), ('Hunter, howl', 30, 'magic'),
        ('Hunter, heavy (the Stilt)', 45, 'physical'), ('Pip, normal', 36, 'physical'), ('Pip, heavy', 50, 'physical')]
AVERAGE_HIT = {'hunters': 30, 'Pip': 38}

# ---- GUESSES ---------------------------------------------------------------------------------------------
LOST_PER_SIGN = 1.6       # seconds a player stops hitting to answer one sign
REACH = 0.9               # share of the remaining time in which the target is in reach
OPENING, OPENINGS = 3.0, 0.25   # an opening lasts this long and hits count double; a good player gets one in four signs
PLAYERS = {'netherite': (60, 69, 49), 'late': (100, 100, 80), 'late, built for defence': (144, 130, 105)}   # health, Armor, Magic Resist


def game_rule(amount, difficulty):
    """What Minecraft does to a mob's hit on a player, after our own percent (NeoForge's IScalingFunction.DEFAULT)."""
    return min(amount / 2 + 1, amount) if difficulty == 'Easy' else amount * 1.5 if difficulty == 'Hard' else amount


def times(body):
    """Seconds to kill with a full legendary kit, standing still: fastest, middle, slowest. And a netherite sword without the kit."""
    runs = [TTK.fight(n, TTK.Boss(*body), True) for n in TTK.MELEE + TTK.BOWS]
    runs += [TTK.fight(n, TTK.Boss(*body), True, None, True) for n in TTK.DUAL_WIELD]
    return min(runs), statistics.median(runs), max(runs), TTK.plain(8.0, 1.6, False, *body)


def factor(players):
    return 1 + PER_EXTRA_PLAYER * (players - 1)


def signs_a_minute(players):
    """For the whole fight: how many signs come, in the first part and against Pip."""
    attackers = min(4, 2 * players)
    first = attackers * 60 / (SIGN + HIT + PAUSE[players])
    pip = 60 / (SIGN + PIP_ANNOUNCES + HIT + PIP_PAUSE) * (1.2 if players < 3 else 1.6)   # pairs from 60%, two players marked from three on
    return first, pip


def uptime(signs, openings):
    share = REACH * max(1 - LOST_PER_SIGN * signs / 60, 0.1)
    return share + (OPENINGS * OPENING * signs / 60 if openings else 0)


def clock(seconds):
    return '%d:%02d' % divmod(round(seconds), 60)


def main():
    print('Health on Easy / Normal / Hard, and seconds to kill with a full kit, standing still')
    total = [0.0] * 4
    for name, body in list(HUNTERS.items()) + [('Pip', PIP)]:
        t = times(body)
        total = [a + b for a, b in zip(total, t)]
        print('| %s | %s | %d | %d | %.0f / %.0f / %.0f | %.0f |' % (
            name, ' / '.join('{:,.0f}'.format(body[0] * HEALTH[d]) for d in HEALTH), body[1], body[2], *t))
    print('| all five | %s | | | %.0f / %.0f / %.0f | %.0f |' % (
        ' / '.join('{:,.0f}'.format((sum(b[0] for b in HUNTERS.values()) + PIP[0]) * HEALTH[d]) for d in HEALTH), *total))
    print('  the Ender Dragon, for comparison: %.0f / %.0f / %.0f | %.0f' % times((4550, 190, 90)))

    print('\nWhat one hit takes from a player (health): netherite 60 | late 100 | defence 144')
    for label, raw, kind in HITS:
        row = []
        for d in DAMAGE:
            amount = game_rule(raw * DAMAGE[d], d)
            row.append(' / '.join('%.0f' % (amount * TTK.mult(a if kind == 'physical' else m)) for _, a, m in PLAYERS.values()))
        print('| %s | %d %s | %s |' % (label, raw, kind, ' | '.join(row)))

    print('\nLength by players, middle weapon: signs per player and minute (first part, Pip), then no opening used to one in four')
    first_t, pip_t = sum(times(b)[1] for b in HUNTERS.values()), times(PIP)[1]
    for n in PAUSE:
        first, pip = signs_a_minute(n)
        slow = first_t * factor(n) / n / uptime(first / n, False), pip_t * factor(n) / n / uptime(pip / n, False)
        fast = first_t * factor(n) / n / uptime(first / n, True), pip_t * factor(n) / n / uptime(pip / n, True)
        print('| %d | damage / %.1f | %.0f | %.0f | %s to %s | %s to %s | %s to %s |' % (
            n, factor(n), first / n, pip / n, clock(fast[0]), clock(slow[0]), clock(fast[1]), clock(slow[1]),
            clock(sum(fast)), clock(sum(slow))))
        if n == 1:
            signs = slow[0] / 60 * first + slow[1] / 60 * pip
            lost = {who: TTK.mult(PLAYERS['late'][1]) * hit for who, hit in AVERAGE_HIT.items()}
            for heal in (20, 45, 100):
                pool = PLAYERS['late'][0] + heal * sum(slow) / 60
                misses = pool / ((lost['hunters'] * slow[0] * first + lost['Pip'] * slow[1] * pip) / (slow[0] * first + slow[1] * pip))
                print('  alone, late, healing %d a minute: %.0f signs in all, may miss %.0f of them (1 in %.0f)' % (heal, signs, misses, signs / misses))

    print('\nFour players, seconds against Pip: health x%.1f, or damage taken / %.1f' % (factor(4), factor(4)))
    hp, armor, mr = PIP
    for name in ('spear_of_shojin', 'divine_sunderer', 'veigos_blade', 'darken_blade', 'darius_axe', 'endless_hunger'):
        print('| %s | %.0f | %.0f |' % (TTK.NAMES[name], TTK.fight(name, TTK.Boss(hp * factor(4), armor, mr), True) / 4,
                                       TTK.fight(name, TTK.Boss(hp, armor, mr), True) * factor(4) / 4))


if __name__ == '__main__':
    main()
