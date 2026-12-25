#!/usr/bin/env python3
"""Checks the legendary balance (docs/progression/balance.md section 3).

Weapons are balanced by time to kill, not points: a weapon's worth is mostly its ability, which no stat
sum can say. Each legendary weapon must kill the standard boss (1000 HP, 150 Armor, 90 Magic Resist) in
its written number of seconds, give or take 6%, and the fastest and slowest may not be further apart than
1.7 times (it was 2.2 before the 2026-10-22 buff), so nobody runs one weapon. A weapon that carries utility
(Darius's shred, Wraithblade's blink) is a little slower on purpose.

The same is held at the Wither (4225 HP, 180 Armor, 110 Magic Resist), the last boss of the ladder, where
the weapons that deal flat damage fall behind the ones that deal a share of the boss's health: each weapon's
written time there, and a wider spread limit that says how far behind a flat weapon may fall.

Armour, boots and the off-hand are balanced by points: every stat is worth some points and every slot has
one budget; a piece must land within 3 points of its slot's (or its own written target, for the few that
are set by hand). No Cataclysm armour may pass 70% of its slot's budget, so a legendary stays well clear, and what is smithed
from netherite may not be under it. Cataclysm's boss weapons take about 130 seconds (115 for a fusion) of plain hits to kill the
standard boss, never under twice the slowest legendary, so none passes a legendary.

Also rules a number cannot say: melee damage is one figure in `weapon`, bows carry damage only, Penetration
only on Wizard's Agony, Omnivamp on five items, Magic Power on five.

Run:  python tools/check-balance.py            (prints the tables)
      python tools/check-balance.py --check    (exits 1 on a violation; the build runs this)
"""

import importlib.util
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
BASE = os.path.join(ROOT, 'modules')
STATS = os.path.join(BASE, 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat', 'data_maps', 'item', 'item_stats.json')
CATACLYSM_STATS = os.path.join(BASE, 'compat', 'cataclysm', 'src', 'main', 'resources', 'data', 'ascension_combat',
                               'data_maps', 'item', 'item_stats.json')

spec = importlib.util.spec_from_file_location('ttk', os.path.join(ROOT, 'tools', 'time-to-kill.py'))
ttk = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ttk)

# Seconds to kill the standard boss alone, written down: the design, not an output.
# Narrower than the first spread (Sanchit, 2026-10-19: lessen the split): strong weapons are a little
# faster, the ones that carry utility for a team (Darius's shred, Mortal Reminder's anti-heal) a little
# slower, and the two dual-wield weapons are slow alone and strong as a pair.
# 2026-10-19 (Sanchit: "dont want to keep the kill time intact"): Ragefang's attack-speed limit went to 7.5 with its
# damage left as it was, so it is the fastest weapon, and Endless Hunger swings half as fast and hits harder.
# 2026-10-22 (Sanchit: "currently the player is weak against the fuking bosses, we need them all some buffs"): every
# weapon's base damage and scaling went up, so each kills the standard boss in about two thirds of the time it did
# (the old figures were 52 to 110 s) and the Wither in about half. The flat-damage weapons (Darius's Axe, Wraithblade,
# Mortal Reminder, Endless Hunger) were raised furthest, since a share-of-health weapon grows with the boss and they do not.
TTK_TARGET = {
    'spear_of_shojin': 46, 'veigos_blade': 48, 'divine_sunderer': 54, 'darken_blade': 55, 'galeforce': 55,
    'heartwood_of_pallas': 53, 'ragefang': 36, 'mortal_reminder': 44, 'darius_axe': 47, 'wraithblade': 42,
    'endless_hunger': 51,
}
PAIR_TARGET = {'ragefang': 28, 'endless_hunger': 24}   # worn one in each hand
TTK_TOLERANCE = 0.06
TTK_SPREAD = 1.7
BOSS = (1000.0, 150.0, 90.0)

# The same weapons against the Wither (the 2026-10-19 numbers, balance.md section 5), alone. A flat weapon falls behind
# here (Endless Hunger most: its damage is flat and its sustain does little against 180 Armor), which Sanchit parked until
# a real fight says it matters, so the spread limit is wide and written down rather than closed.
WITHER_TARGET = {
    'spear_of_shojin': 105, 'veigos_blade': 111, 'divine_sunderer': 116, 'darken_blade': 174, 'galeforce': 144,
    'heartwood_of_pallas': 175, 'ragefang': 100, 'mortal_reminder': 194, 'darius_axe': 209, 'wraithblade': 219,
    'endless_hunger': 270,
}
WITHER_PAIR_TARGET = {'ragefang': 71, 'endless_hunger': 125}
WITHER_SPREAD = 2.8
WITHER = (4225.0, 180.0, 110.0)

# Points per unit of a defensive piece's stats. Omnivamp and Penetration are set by hand, not scored.
WEIGHTS = {
    'health': 1.0, 'armor': 0.5, 'magic_resist': 0.5, 'attack_damage': 4.0, 'attack_speed': 0.8,
    'move_speed': 1.5, 'lethality': 1.2, 'omnivamp': 0.0, 'armor_penetration': 0.0, 'magic_penetration': 0.0,
    'magic_power': 0.6,
}
BUDGETS = {'helmet': 37, 'chest': 57, 'legs': 47, 'boots': 30, 'offhand': 37}
TOLERANCE = 3.0
CEILING = 0.70

SLOTS = {
    'helmet': ['protean_mask', 'edge_of_night'],
    'chest': ['gargoyle_stoneplate', 'guardian_wing'],
    'legs': ['rocketbelt', 'collectors_pants', 'unending_despair'],
    'boots': ['ninja_tabi', 'mercury_treads', 'swifty', 'berserkers_greaves', 'wizards_agony', 'tasted_blood'],
    'offhand': ['zonias_hourglass', 'steraks_harness'],
}
# Written by hand: the two defensive boots sit below their slot (they felt strong), and the two
# identity boots are not scored (Wizard's Agony: Magic Power and Penetration; Tasted Blood: Omnivamp).
TARGET = {'ninja_tabi': 24, 'mercury_treads': 24}
HAND_SET = {'wizards_agony', 'tasted_blood'}

MELEE = ttk.MELEE
BOWS = ttk.BOWS
OMNIVAMP = {'veigos_blade': 4, 'endless_hunger': 7, 'spear_of_shojin': 3, 'divine_sunderer': 3, 'tasted_blood': 8}
PENETRATION = {'wizards_agony': 12}
NO_PENETRATION = ('armor_penetration', 'magic_penetration')
# Magic Power (docs/progression/power-rework.md): these five carry it and no other legendary does.
MAGIC_POWER = {'ragefang': 12, 'darken_blade': 12, 'heartwood_of_pallas': 12, 'zonias_hourglass': 12, 'wizards_agony': 12}
BOW_STATS = {'attack_damage', 'move_speed', 'magic_power'}
MELEE_NOT_IN_STATS = {'attack_damage', 'attack_speed'}

# Cataclysm armour as the mod made it, measured 2026-10-16 (item-stats.md section 8): slot, Armor, Magic Resist, Health.
CATACLYSM = {
    'ignitium_helmet': ('helmet', 21, 15, 10), 'ignitium_chestplate': ('chest', 38, 27, 10),
    'ignitium_leggings': ('legs', 31, 22, 10), 'ignitium_boots': ('boots', 21, 15, 10),
    'cursium_helmet': ('helmet', 17, 12, 10), 'cursium_chestplate': ('chest', 35, 25, 10),
    'cursium_leggings': ('legs', 28, 20, 10), 'cursium_boots': ('boots', 17, 12, 10),
    'bone_reptile_chestplate': ('chest', 38, 27, 6), 'monstrous_helm': ('helmet', 10, 7, 7),
    'ignitium_elytra_chestplate': ('chest', 38, 27, 10),
}

# Netherite, piece by piece (the vanilla armour points at 3.5 Armor and 2.5 Magic Resist, rounded down, and its own 10 Health): Armor, Magic
# Resist, Health. Cataclysm's Ignitium, Cursium and Monstrous Helm are smithed out of a netherite piece, so each must be at least that piece in
# all three (docs/progression/item-audit.md section 1: the two-thirds cut of 2026-10-19 had put most of them under it).
NETHERITE = {'helmet': (10, 7, 10), 'chest': (28, 20, 10), 'legs': (21, 15, 10), 'boots': (10, 7, 10)}
FROM_NETHERITE = ('ignitium_', 'cursium_', 'monstrous_helm')

# Cataclysm's boss weapons (docs/progression/item-audit.md section 3): the attack speed the mod gave each (measured 2026-10-23), and the tier
# the damage is set for. Plain hits only, against the standard boss: a base boss drop takes about 130 seconds, a fusion of two bosses' weapons 115,
# where a netherite sword takes 221. The abilities are Cataclysm's own numbers and not modelled, so the floor is more than twice the slowest
# legendary alone (which kills in about 54 seconds with its ability): no Cataclysm weapon can pass a legendary.
CATACLYSM_WEAPONS = {
    'infernal_forge': (1.0, 'base'), 'astrape': (1.4, 'base'), 'ceraunus': (0.7, 'base'), 'soul_render': (1.05, 'base'),
    'the_incinerator': (1.4, 'base'), 'the_annihilator': (1.6, 'base'), 'meat_shredder': (1.4, 'base'),
    'ancient_spear': (1.4, 'base'), 'tidal_claws': (1.6, 'base'), 'gauntlet_of_guard': (1.6, 'base'),
    'brontes': (1.0, 'fusion'), 'void_forge': (1.0, 'fusion'), 'the_immolator': (1.6, 'fusion'),
    'gauntlet_of_bulwark': (1.6, 'fusion'), 'gauntlet_of_maelstrom': (1.6, 'fusion'),
}
CATACLYSM_PLAIN_TARGET = {'base': 130, 'fusion': 115}
CATACLYSM_CAPPED = ('ender_guardian', 'netherite_monstrosity', 'ignis', 'harbinger', 'leviathan', 'ancient_remnant', 'maledictus', 'scylla', 'clawdian')
CATACLYSM_FLOOR = 2.0   # times the slowest legendary alone


# The skill tree (docs/progression/growth.md section 8): what all 56 nodes add up to, written down. Raised on 2026-10-22
# (Sanchit: "+0.5 AD or 1 lethality or 1 HP is nothing in the bigger picture"): the nodes were sized against a 7-damage
# sword and a 20-health player, and the legendary weapons are 12 to 34. Nobody holds the whole web (41 points of 56
# nodes), so a committed player has about two corners of it. Attack speed was left as it was: 3% a node is already 3%
# more damage.
GROWTH = os.path.join(BASE, 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat', 'ascension_combat', 'growth_node', 'web')
WEB_TOTAL = {
    'max_health': 44, 'armor': 30, 'magic_resist': 25, 'attack_damage': 11.5, 'magic_power': 19, 'lethality': 9, 'armor_penetration_percent': 0.08,
    'magic_penetration_percent': 0.10, 'attack_speed': 0.39, 'omnivamp': 0.19, 'movement_speed': 0.40,
}
GROWTH_POINTS = 41


def check_growth(problems):
    totals, by_theme = {}, {}
    nodes = 0
    for name in sorted(os.listdir(GROWTH)):
        with open(os.path.join(GROWTH, name), encoding='utf-8') as f:
            node = json.load(f)
        nodes += 1
        for stat in node['stats']:
            key = stat['attribute'].split(':')[-1].replace('generic.', '')
            totals[key] = totals.get(key, 0.0) + stat['amount']
            theme = by_theme.setdefault(node['arm'], {})
            theme[key] = theme.get(key, 0.0) + stat['amount']
    print('Skill tree: %d nodes, %d points to spend; the whole web adds up to:' % (nodes, GROWTH_POINTS))
    for key, written in WEB_TOTAL.items():
        got = totals.get(key, 0.0)
        flag = '' if abs(got - written) < 1e-6 else '   <-- off'
        print('  %-28s %8.2f %8.2f%s' % (key, got, written, flag))
        if flag:
            problems.append('the skill tree gives %s %.3f in all, written %.3f' % (key, got, written))
    for theme in sorted(by_theme):
        shown = ', '.join('%s %.2f' % (k, v) for k, v in sorted(by_theme[theme].items())
                          if k in WEB_TOTAL)
        print('  %-9s %s' % (theme, shown))


def score(entry):
    return sum(WEIGHTS[s] * x for s, x in entry.get('stats', {}).items())


def main():
    check = '--check' in sys.argv
    with open(STATS, encoding='utf-8') as f:
        values = json.load(f)['values']
    with open(CATACLYSM_STATS, encoding='utf-8') as f:
        extras = json.load(f)['values']
    problems = []

    print('Weapons: seconds to kill the standard boss (%d HP, %d Armor, %d Magic Resist)' % BOSS)
    print('  %-22s %8s %8s %8s' % ('weapon', 'alone', 'target', 'kit'))
    alone = {}
    for name in TTK_TARGET:
        a = ttk.fight(name, ttk.Boss(*BOSS), False)
        k = ttk.fight(name, ttk.Boss(*BOSS), True)
        alone[name] = a
        flag = '' if abs(a - TTK_TARGET[name]) <= TTK_TARGET[name] * TTK_TOLERANCE else '   <-- off'
        print('  %-22s %8.0f %8d %8.0f%s' % (name, a, TTK_TARGET[name], k, flag))
        if flag:
            problems.append('%s kills in %.0f s, written %d s' % (name, a, TTK_TARGET[name]))
    for name, target in PAIR_TARGET.items():
        a = ttk.fight(name, ttk.Boss(*BOSS), False, None, True)
        k = ttk.fight(name, ttk.Boss(*BOSS), True, None, True)
        flag = '' if abs(a - target) <= target * 0.08 else '   <-- off'
        print('  %-22s %8.0f %8d %8.0f%s' % (name + ' (a pair)', a, target, k, flag))
        if flag:
            problems.append('%s as a pair kills in %.0f s, written %d s' % (name, a, target))
    spread = max(alone.values()) / min(alone.values())
    print('  spread slowest / fastest: %.2f (limit %.1f)' % (spread, TTK_SPREAD))
    if spread > TTK_SPREAD:
        problems.append('the weapons are %.2f times apart in time to kill, limit %.1f' % (spread, TTK_SPREAD))

    print('The Wither (%d HP, %d Armor, %d Magic Resist), alone:' % WITHER)
    print('  %-22s %8s %8s %8s' % ('weapon', 'alone', 'target', 'kit'))
    late = {}
    for name in WITHER_TARGET:
        a = ttk.fight(name, ttk.Boss(*WITHER), False)
        k = ttk.fight(name, ttk.Boss(*WITHER), True)
        late[name] = a
        flag = '' if abs(a - WITHER_TARGET[name]) <= WITHER_TARGET[name] * TTK_TOLERANCE else '   <-- off'
        print('  %-22s %8.0f %8d %8.0f%s' % (name, a, WITHER_TARGET[name], k, flag))
        if flag:
            problems.append('%s kills the Wither in %.0f s, written %d s' % (name, a, WITHER_TARGET[name]))
    for name, target in WITHER_PAIR_TARGET.items():
        a = ttk.fight(name, ttk.Boss(*WITHER), False, None, True)
        k = ttk.fight(name, ttk.Boss(*WITHER), True, None, True)
        flag = '' if abs(a - target) <= target * 0.08 else '   <-- off'
        print('  %-22s %8.0f %8d %8.0f%s' % (name + ' (a pair)', a, target, k, flag))
        if flag:
            problems.append('%s as a pair kills the Wither in %.0f s, written %d s' % (name, a, target))
    late_spread = max(late.values()) / min(late.values())
    print('  spread slowest / fastest: %.2f (limit %.1f)' % (late_spread, WITHER_SPREAD))
    if late_spread > WITHER_SPREAD:
        problems.append('the weapons are %.2f times apart at the Wither, limit %.1f' % (late_spread, WITHER_SPREAD))

    print('Armour, boots and off-hand (points, target):')
    for slot, names in SLOTS.items():
        for name in names:
            entry = values.get('ascension_combat:' + name)
            if entry is None:
                problems.append('%s has no entry in item_stats.json' % name)
                continue
            if name in HAND_SET:
                print('  %-8s %-22s set by hand' % (slot, name))
                continue
            target = TARGET.get(name, BUDGETS[slot])
            s = score(entry)
            flag = '' if abs(s - target) <= TOLERANCE else '   <-- off by %.1f' % (s - target)
            print('  %-8s %-22s %6.1f / %d%s' % (slot, name, s, target, flag))
            if flag:
                problems.append('%s scores %.1f, its target is %d (+/-%.0f)' % (name, s, target, TOLERANCE))

    for name in list(TTK_TARGET) + [n for ns in SLOTS.values() for n in ns]:
        entry = values.get('ascension_combat:' + name, {})
        stats = entry.get('stats', {})
        for stat in NO_PENETRATION:
            if stat in stats and PENETRATION.get(name) != stats[stat]:
                problems.append('%s has %s: Penetration is only on %s' % (name, stat, sorted(PENETRATION)))
        if stats.get('magic_power', 0) != MAGIC_POWER.get(name, 0):
            problems.append('%s has %s Magic Power, written %s' % (name, stats.get('magic_power', 0), MAGIC_POWER.get(name, 0)))
        if 'omnivamp' in stats and OMNIVAMP.get(name) != stats['omnivamp']:
            problems.append('%s has omnivamp %s; only %s may' % (name, stats['omnivamp'], OMNIVAMP))
        if name in OMNIVAMP and stats.get('omnivamp') != OMNIVAMP[name]:
            problems.append('%s should have omnivamp %s' % (name, OMNIVAMP[name]))
        if name in BOWS and not set(stats) <= BOW_STATS:
            problems.append('%s (a bow) has %s; bows carry %s only' % (name, sorted(set(stats) - BOW_STATS), sorted(BOW_STATS)))
        if name in MELEE and (set(stats) & MELEE_NOT_IN_STATS or 'weapon' not in entry):
            problems.append('%s: damage and speed belong in `weapon` as one figure' % name)

    print('Cataclysm armour (share of its slot budget; ceiling %d%%):' % (CEILING * 100))
    for name, (slot, armor, mr, hp) in CATACLYSM.items():
        named = extras.get('cataclysm:' + name, {}).get('stats', {})
        a, m, h = named.get('armor', armor), named.get('magic_resist', mr), named.get('health', hp)
        s = a * WEIGHTS['armor'] + m * WEIGHTS['magic_resist'] + h * WEIGHTS['health']
        share = s / BUDGETS[slot]
        flag = '   <-- over the ceiling' if share > CEILING else ''
        print('  %-8s %-26s %6.1f  %3.0f%%%s' % (slot, name, s, share * 100, flag))
        if flag:
            problems.append('%s is %.0f%% of its slot budget, over %.0f%%' % (name, share * 100, CEILING * 100))

    print('Cataclysm armour smithed from netherite (at least the netherite piece in Armor / Magic Resist / Health):')
    for name, (slot, armor, mr, hp) in CATACLYSM.items():
        if not name.startswith(FROM_NETHERITE):
            continue
        named = extras.get('cataclysm:' + name, {}).get('stats', {})
        have = (named.get('armor', armor), named.get('magic_resist', mr), named.get('health', hp))
        floor = NETHERITE[slot]
        flag = '' if all(h >= f for h, f in zip(have, floor)) else '   <-- under netherite'
        print('  %-8s %-26s %2d / %2d / %2d   netherite %2d / %2d / %2d%s' % ((slot, name) + have + floor + (flag,)))
        if flag:
            problems.append('%s (%s) is under the netherite %s it is made from (%s)' % (name, have, slot, floor))

    print('Cataclysm boss weapons: plain hits to kill the standard boss (%d HP, %d Armor), seconds:' % BOSS[:2])
    slowest_legendary = max(alone.values())
    for name, (speed, tier) in CATACLYSM_WEAPONS.items():
        weapon = extras.get('cataclysm:' + name, {}).get('weapon')
        if weapon is None:
            problems.append('cataclysm:%s has no weapon entry' % name)
            continue
        damage = weapon['damage']
        seconds = BOSS[0] / (damage * weapon['speed'] * 0.5 ** (BOSS[1] / 100.0))
        target = CATACLYSM_PLAIN_TARGET[tier]
        flag = ''
        if weapon['speed'] != speed:
            flag = '   <-- speed is not the %.2f Cataclysm gave it' % speed
        elif abs(seconds - target) > target * TTK_TOLERANCE:
            flag = '   <-- off its %d' % target
        elif seconds < CATACLYSM_FLOOR * slowest_legendary:
            flag = '   <-- too close to the legendaries'
        print('  %-22s %5.1f x %.2f  %6.0f s  (%s %d)%s' % (name, damage, weapon['speed'], seconds, tier, target, flag))
        if flag:
            problems.append('%s: %.0f s plain, written %d (%s)%s' % (name, seconds, target, tier, flag.replace('<--', '').strip()))

    check_growth(problems)

    # How hard Cataclysm's bosses hit is written in mob_difficulty; a multiplier in the pack's copy of Cataclysm's own config would come on top of it.
    with open(os.path.join(ROOT, 'pack', 'config', 'cataclysm-common.toml'), encoding='utf-8') as f:
        toml = f.read()
    for number in re.findall(r'^\s*attack_multiplier\s*=\s*([\d.]+)', toml, re.M):
        if float(number) != 1.0:
            problems.append('pack/config/cataclysm-common.toml has attack_multiplier = %s: bosses would hit that much harder than mob_difficulty says' % number)
    # Cataclysm throws away what a boss is dealt above 20 to 25 at once and 12 to 20 a second. Off for every boss that has it (Sanchit, 2026-12-25).
    for boss in CATACLYSM_CAPPED:
        block = re.search(r'^\s*\[mobs\.%s\.cap_config\]\s*\n((?:(?!\s*\[).*\n?)*)' % boss, toml, re.M)
        caps = dict(re.findall(r'^\s*(damage_cap|dps_cap)\s*=\s*([\d.]+)', block.group(1), re.M)) if block else {}
        if any(float(caps.get(name, 0)) < 999999 for name in ('damage_cap', 'dps_cap')):
            problems.append('pack/config/cataclysm-common.toml leaves %s a limit on the damage it can be dealt' % boss)
    # And it makes far hits count less, for the Ender Golem as well. Off too: far arrows do full damage (Sanchit, 2026-12-25).
    for boss in CATACLYSM_CAPPED + ('ender_golem',):
        block = re.search(r'^\s*\[mobs\.%s\.cap_config\]\s*\n((?:(?!\s*\[).*\n?)*)' % boss, toml, re.M)
        far = re.search(r'^\s*range_cap\s*=\s*([\d.]+)', block.group(1), re.M) if block else None
        if not far or float(far.group(1)) < 1000000:
            problems.append('pack/config/cataclysm-common.toml lets a far hit on %s count less' % boss)

    for p in problems:
        print('balance: ' + p)
    print('%d problems' % len(problems))
    if check and problems:
        sys.exit(1)


if __name__ == '__main__':
    main()
