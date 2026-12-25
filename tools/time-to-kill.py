#!/usr/bin/env python3
"""Time to kill: how long each combat weapon takes to kill a target, abilities used correctly.

A small discrete simulation of the damage code in modules/combat (docs/progression/balance.md section 5).
It mirrors what the effects classes do, and it reads each weapon's numbers from the game's own data
(`item_stats.json`), so the table is the game's, not a copy that can drift.

  python tools/time-to-kill.py                          # the 1000 HP, 150 Armor, 90 Magic Resist boss
  python tools/time-to-kill.py 4000 150 90              # another boss
  python tools/time-to-kill.py --tune endless_hunger 100 # the damage that makes it take 100 s alone
  python tools/time-to-kill.py --ultimates              # what each proposed ultimate system does to every weapon's time
  python tools/time-to-kill.py --players                # whole players (weapon, runes, growth, kit): sword, bow and magic, today and as docs/progression/power-rework.md proposes
  python tools/time-to-kill.py --enchanted              # the same players with the enchantments that grow with Magic Power
  python tools/time-to-kill.py --magic                  # the five items that carry Magic Power, on a whole late player, against every boss
  python tools/time-to-kill.py --finishers              # how often a normal mob is ever "weakened", and what a finisher costs

"Kit" is a typical full set of legendary armour worn with the weapon: together its pieces add about +8
Attack Damage and +8 Lethality to the wielder. The kit column is what a player nearer the end of the
game would see; the first column is the weapon on its own, which is what the weapon is worth by itself.

The formulas (all from the code):
  Armor and Magic Resist: damage taken = 0.5 ** (stat / 100).
  Lethality comes off Armor after percent Penetration; Armor never goes below 0.
  Melee: every swing at full charge, so damage is the weapon's Attack Damage figure.
  Arrows: a full draw's 6 base damage plus the shooter's whole Attack Damage, as physical damage.
  Percent-of-health procs are uncapped (Sanchit, 2026-10-19): a bigger boss takes more from them, and
  the later bosses carry more Armor and Magic Resist to answer it.
  Each ability's bonus is added where its class adds it (before Armor, after it, or true).
Assumed: the target stands still, every swing lands, a bow's full draw takes 1 s, a player lands at most
8 swings a second. A real fight is slower, which lengthens every figure and the weapons that need
positioning (the dashes, the blink) most.
"""

import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
STATS = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat',
                     'data_maps', 'item', 'item_stats.json')

STEP = 0.01
EDGE, EDGE_PER_MP = 4.0, 0.12                 # Arcane Edge and Aether Tip, a level: flat, and per Magic Power
BURST, BURST_PER_MP = 3.0, 0.2                # Spellburst, a level: every third hit
WOVEN = 6.0                                   # Spellwoven III: Magic Power a piece of armour
MAX_SECONDS = 900.0
MAX_SWINGS_PER_SECOND = 8.0
VEIGO_PCT, VEIGO_PER_AD = 0.04, 0.00075      # Veigo's Blade: share of the target's current health, and per Attack Damage
SPEAR_PCT, SPEAR_PER_AD = 0.008, 0.0002        # Spear of Shojin: true damage, share of max health
SUNDER_PCT, SUNDER_PER_AD = 0.025, 0.0007     # Divine Sunderer: each half
DARKEN_PCT, DARKEN_PER_MP = 0.047, 0.001       # Darken Blade: magic burst, and per Magic Power
HUNT_PER_STACK = 0.02            # Heartwood's Hunt: share of the target's missing health per stack
HEARTWOOD_MAGIC, HEARTWOOD_PER_MP = 6.0, 0.35   # Heartwood's on-hit magic: flat, and per Magic Power
GALE_PCT, GALE_PER_AD = 0.25, 0.007             # Galeforce's shot: share of the target's missing health, and per Attack Damage
ENDLESS_AS_PER_AD, ENDLESS_LIMIT = 0.006, 3.0   # Endless Hunger: attack speed per point of Attack Damage, and the most it may reach
KIT_AD, KIT_LETHALITY = 8.0, 8.0
RAGE_MAGIC, RAGE_SCALE, RAGE_PER_HIT, RAGE_LIMIT = 4.0, 0.10, 0.03, 7.5   # Ragefang's on-hit magic (flat, per Magic Power), attack speed per hit, and the most attack speed it may reach. Its blow is magic too

DUAL_WIELD = ['ragefang', 'endless_hunger']   # worn as a pair, one in each hand
MELEE = ['veigos_blade', 'darius_axe', 'spear_of_shojin', 'divine_sunderer', 'darken_blade', 'ragefang',
         'endless_hunger', 'wraithblade']
BOWS = ['mortal_reminder', 'heartwood_of_pallas', 'galeforce']
NAMES = {'veigos_blade': "Veigo's Blade", 'darius_axe': "Darius's Axe", 'spear_of_shojin': 'Spear of Shojin',
         'divine_sunderer': 'Divine Sunderer', 'darken_blade': 'Darken Blade', 'ragefang': 'Ragefang',
         'endless_hunger': 'Endless Hunger', 'wraithblade': 'Wraithblade', 'mortal_reminder': 'Mortal Reminder',
         'heartwood_of_pallas': 'Heartwood of Pallas', 'galeforce': 'Galeforce'}


def mult(stat):
    return 0.5 ** (max(stat, 0.0) / 100.0)


class Boss:
    def __init__(self, hp, armor, mr):
        self.hp, self.max_hp, self.armor, self.mr = hp, hp, armor, mr
        self.shred = 0

    def physical(self, raw, lethality=0.0, ignore_share=0.0):
        armor = max(self.armor * (1 - 0.05 * self.shred) - lethality, 0.0)
        reduction = 1.0 - mult(armor)
        return raw * (1.0 - reduction * (1.0 - ignore_share))

    def magic(self, raw):
        return raw * mult(self.mr)


def entry(name, overrides=None):
    with open(STATS, encoding='utf-8') as f:
        values = json.load(f)['values']
    e = dict(values['ascension_combat:' + name])
    e = json.loads(json.dumps(e))
    for k, v in (overrides or {}).items():
        if k == 'damage':
            e['weapon']['damage'] = v
        elif k == 'speed':
            e['weapon']['speed'] = v
        elif k == 'ad':
            e.setdefault('stats', {})['attack_damage'] = v
    return e


def ultimate_rules():
    """The game's own numbers, read from UltimateRules.java so that the two cannot drift apart."""
    path = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'java', 'com', 'ascension', 'combat', 'internal', 'ultimate', 'UltimateRules.java')
    with open(path, encoding='utf-8') as f:
        return {k: float(v) for k, v in re.findall(r'public static final double (\w+) = ([0-9.]+);', f.read())}


# What a late set of tools/setups.py has of the stats that are no weapon's: Magic Power (each Aetherwright), and a Bulwark's own Health and Armor (the middle one).
LATE_MAGIC, LATE_HEALTH, LATE_ARMOR = 55.0, 189.0, 97.0


class Ultimate:
    """One of the game's ultimates (docs/progression/combat-spectacle.md section 6). It fills over `charge` seconds of fighting and deals one number, worked out
    from the player's own stats, as true damage to a boss.
    `full` starts the fight with it charged, and `hold` keeps it for the killing blow instead of spending it at once: together
    they are the strongest way to use it, so they are what balance has to survive. `cast` is how long the player lands nothing
    else while it plays."""

    def __init__(self, kind, charge=80.0, cast=2.6, full=False, hold=False):
        self.kind, self.charge, self.cast, self.hold = kind, charge, cast, hold
        self.ready, self.uses, self.rules = 0.0 if full else charge, 0, ultimate_rules()

    def worth(self, ad, leth):
        n = self.rules
        return {'last_word': n['LAST_WORD_OF_ATTACK'] * ad,
                'nobody_saw': n['NOBODY_SAW_OF_ATTACK'] * ad + n['NOBODY_SAW_OF_LETHALITY'] * leth,
                'falling_sky': n['FALLING_SKY_ITSELF'] + n['FALLING_SKY_OF_MAGIC'] * LATE_MAGIC,
                'hold_here': n['HOLD_HERE_OF_HEALTH'] * LATE_HEALTH + n['HOLD_HERE_OF_ARMOR'] * LATE_ARMOR}[self.kind]

    def after(self, t, boss, ad, leth):
        """Called every step. Returns the seconds the player is busy casting. After one it rests for five minutes before it fills again."""
        if t < self.ready or boss.hp <= 0:
            return 0.0
        damage = self.worth(ad, leth)
        if self.hold and damage < boss.hp:
            return 0.0
        boss.hp -= damage
        self.ready, self.uses = t + 300.0 + self.charge, self.uses + 1
        return self.cast


def fight(name, boss, kit, overrides=None, pair=False, ultimate=None):
    """Seconds to kill, or infinity. `ultimate` is a proposal under test; the game's own times are without one."""
    e = entry(name, overrides)
    stats = e.get('stats', {})
    kit_ad, kit_leth = (KIT_AD, KIT_LETHALITY) if kit else (0.0, 0.0)
    leth = stats.get('lethality', 0.0) + kit_leth
    mp = stats.get('magic_power', 0.0) * (2 if pair else 1)
    t = 0.0

    if name in MELEE:
        damage, speed = e['weapon']['damage'], e['weapon']['speed']
        # Two copies (dual wield): each copy's damage adds, and a swing carries both. Better Combat swings the hands in turn.
        ad = (2 * damage - 1 if pair else damage) + kit_ad
        next_swing, hits, last_burst, sunder_ready, spd = 0.0, 0, -99.0, 0.0, speed
        while boss.hp > 0 and t < MAX_SECONDS:
            if t >= next_swing:
                hits += 1
                raw, true_bonus, magic_bonus = ad, 0.0, 0.0
                if name == 'veigos_blade':
                    raw += boss.hp * (VEIGO_PCT + VEIGO_PER_AD * ad)
                elif name == 'spear_of_shojin' and hits % 3 == 0:
                    true_bonus = boss.max_hp * (SPEAR_PCT + SPEAR_PER_AD * ad)
                elif name == 'divine_sunderer' and t >= sunder_ready:
                    sunder_ready = t + 5.0
                    share = boss.max_hp * (SUNDER_PCT + SUNDER_PER_AD * ad)
                    raw += share
                    magic_bonus = share
                elif name == 'darken_blade' and hits % 2 == 0 and t - last_burst >= 8.0:
                    last_burst = t
                    magic_bonus = boss.max_hp * (DARKEN_PCT + DARKEN_PER_MP * mp)
                elif name == 'ragefang':
                    magic_bonus = raw + (RAGE_MAGIC + RAGE_SCALE * mp) * (2 if hits % 3 == 0 else 1)
                    raw = 0.0
                boss.hp -= boss.physical(raw, leth) + boss.magic(magic_bonus) + true_bonus
                if name == 'darius_axe':
                    boss.shred = min(12, boss.shred + 1)
                if name == 'ragefang':
                    spd = min(speed * (1 + RAGE_PER_HIT * hits), RAGE_LIMIT)
                if name == 'endless_hunger':
                    spd = min(speed * (1 + ENDLESS_AS_PER_AD * ad), ENDLESS_LIMIT)
                next_swing = t + 1.0 / min(spd, MAX_SWINGS_PER_SECOND)
            if ultimate is not None:
                next_swing += ultimate.after(t, boss, ad, leth)
            t += STEP
    else:
        ad = 1.0 + stats.get('attack_damage', 0.0) + kit_ad
        shot_ready, busy_until, hunt_ready, dash_ready, hunt_stacks = 0.0, 0.0, 0.0, 0.0, 0
        while boss.hp > 0 and t < MAX_SECONDS:
            if name == 'galeforce' and t >= dash_ready:
                dash_ready = t + 8.0
                missing = boss.max_hp - boss.hp
                raw = 6.0 + ad + missing * (GALE_PCT + GALE_PER_AD * ad)
                boss.hp -= boss.physical(raw, leth)
            if t >= busy_until:
                raw, magic = 6.0 + ad, 0.0
                ignore = 0.6 if name == 'mortal_reminder' else 0.0
                took = 1.0
                if name == 'heartwood_of_pallas':
                    magic = HEARTWOOD_MAGIC + HEARTWOOD_PER_MP * mp
                    if t >= hunt_ready and hunt_stacks > 0:
                        hunt_ready, took = t + 15.0, 1.75
                        magic += (boss.max_hp - boss.hp) * hunt_stacks * HUNT_PER_STACK
                        hunt_stacks = 0
                    else:
                        hunt_stacks += 1
                boss.hp -= boss.physical(raw, leth, ignore) + boss.magic(magic)
                busy_until = t + took
            if ultimate is not None:
                busy_until += ultimate.after(t, boss, ad, leth)
            t += STEP
    return t if boss.hp <= 0 else float('inf')


def plain(damage, speed, kit, hp, armor, mr):
    boss = Boss(hp, armor, mr)
    ad = damage + (KIT_AD if kit else 0.0)
    leth = KIT_LETHALITY if kit else 0.0
    t, nxt = 0.0, 0.0
    while boss.hp > 0 and t < MAX_SECONDS:
        if t >= nxt:
            boss.hp -= boss.physical(ad, leth)
            nxt = t + 1.0 / speed
        t += STEP
    return t


def tune(name, target, hp, armor, mr, kit, pair=False):
    key = 'ad' if name in BOWS else 'damage'
    lo, hi = 0.5, 400.0
    for _ in range(40):
        mid = (lo + hi) / 2
        if fight(name, Boss(hp, armor, mr), kit, {key: mid}, pair) > target:
            lo = mid
        else:
            hi = mid
    return hi


ULTIMATES = [('Last Word', 'last_word'), ('Nobody Saw', 'nobody_saw'), ('Falling Sky', 'falling_sky'), ('Hold Here', 'hold_here')]


def ultimates():
    """How much sooner each weapon kills with each of the four ultimates, in the full kit: spent as it fills, and at its strongest
    (charged before the fight and kept for the killing blow)."""
    for label, hp, armor, mr in (('The Warden', 975.0, 80.0, 40.0), ('Standard boss', 1000.0, 150.0, 90.0),
                                 ('The Wither', 4225.0, 180.0, 110.0)):
        print('%s (%.0f HP), full kit: seconds without one, then the change (spent as it fills / at its strongest)' % (label, hp))
        print('%-22s %6s' % ('', 'none') + ''.join('  %22s' % name for name, _ in ULTIMATES))
        base_times, best_times = [], [[] for _ in ULTIMATES]
        for name in MELEE + BOWS:
            base = fight(name, Boss(hp, armor, mr), True)
            base_times.append(base)
            row = '%-22s %6.0f' % (NAMES[name], base)
            for i, (_, kind) in enumerate(ULTIMATES):
                spent = fight(name, Boss(hp, armor, mr), True, None, False, Ultimate(kind))
                best = fight(name, Boss(hp, armor, mr), True, None, False, Ultimate(kind, full=True, hold=True))
                best_times[i].append(best)
                row += '  %22s' % ('%+.0f%% / %+.0f%%' % ((spent / base - 1) * 100, (best / base - 1) * 100))
            print(row)
        print('%-22s %6.2f' % ('slowest / fastest', max(base_times) / min(base_times))
              + ''.join('  %22.2f' % (max(t) / min(t)) for t in best_times))
        print()


# Vanilla's own health, by tier (tags/entity_type/tier), for the mobs a finisher could be used on.
FINISHER_MOBS = [('zombie', 20, 'light'), ('spider', 16, 'light'), ('witch', 26, 'light'), ('enderman', 40, 'medium'),
                 ('blaze', 20, 'medium'), ('wither skeleton', 20, 'medium'), ('hoglin', 40, 'medium'),
                 ('piglin brute', 50, 'medium'), ('ravager', 100, 'heavy')]


def tier_numbers():
    data = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat')
    with open(os.path.join(data, 'mob_difficulty', 'normal.json'), encoding='utf-8') as f:
        health = {k: v.get('health_percent', 0) for k, v in json.load(f)['tiers'].items()}
    with open(os.path.join(data, 'data_maps', 'entity_type', 'mob_stats.json'), encoding='utf-8') as f:
        armor = {k.rsplit('/', 1)[1]: v['armor'] for k, v in json.load(f)['values'].items() if k.startswith('#')}
    return health, armor


def finishers():
    """Plain first hits (no ability) on normal mobs at Normal: how many it takes, and whether a hit ever leaves the mob weakened."""
    health, armor = tier_numbers()
    hits = [('Stone sword', 5.0), ('Iron sword', 6.0), ('Netherite sword', 8.0)] + [
        (NAMES[n], entry(n)['weapon']['damage']) for n in ('ragefang', 'veigos_blade', 'divine_sunderer', 'wraithblade', 'darius_axe')]
    print('Swings to kill at Normal. * = one swing on the way leaves it alive at or under 20% of its health.')
    print('%-18s' % 'mob (health)' + ''.join('%17s' % n for n, _ in hits))
    starred = 0
    for mob, base, tier in FINISHER_MOBS:
        hp = base * (1 + health[tier] / 100.0)
        row = '%-18s' % ('%s (%.0f)' % (mob, hp))
        for _, damage in hits:
            dealt = damage * mult(armor[tier])
            swings = int(-(-hp // dealt))
            left = hp - dealt * (swings - 1)
            weak = swings > 1 and left <= 0.2 * hp
            starred += weak
            row += '%17s' % ('%d%s' % (swings, '*' if weak else ''))
        print(row)
    print('Weakened at some point: %d of %d pairs.' % (starred, len(FINISHER_MOBS) * len(hits)))


# ---- whole players: docs/progression/power-rework.md

TARGETS = [('Zombie', 25, 10, 0), ('Piglin Brute', 65, 25, 10), ('Warden', 975, 80, 40), ('Ender Golem', 1625, 100, 50), ('Ender Guardian', 2080, 120, 60),
           ('Netherite Monstrosity', 2730, 140, 80), ('Ignis', 3380, 160, 90), ('Wither', 4225, 180, 110), ('Ender Dragon', 4550, 190, 90)]
STAGES = ('early', 'middle', 'late')

# What a player of each kind carries. early: iron and a few points; middle: a first legendary, 14 points; late: everything.
#   ad: all Attack Damage together (weapon, kit, growth); speed: swings or full draws a second; pen, mpen: shares of Armor and Magic Resist ignored
#   mp: Magic Power, which only the proposal has
SWORD = {'early': dict(ad=6, speed=1.6, leth=3), 'middle': dict(weapon='spear', ad=39, speed=1.4, leth=6), 'late': dict(weapon='spear', ad=51, speed=1.7, leth=20, pen=0.08)}
BOW = {'early': dict(ad=7 + 1, speed=1.0, leth=3), 'middle': dict(weapon='mortal', ad=6 + 32.5, speed=1.0, leth=6), 'late': dict(weapon='mortal', ad=6 + 44.5, speed=1.0, leth=20, pen=0.08)}
MAGIC = {'early': dict(ad=6, speed=1.6, leth=3, kinds=5), 'middle': dict(weapon='ragefang', ad=20, speed=1.4, leth=6, kinds=12),
         'late': dict(weapon='ragefang', ad=32, speed=1.7, leth=20, pen=0.03, mpen=0.22, kinds=20)}
# As built. Ragefang's own blow is magic, and all of its wielder's Attack Damage goes through it. The web's top (Magic Power) is 8 nodes of the 30 a late player
# holds, so nearly all the web's Attack Damage is there beside it; only the off-hand and the boots are magic pieces in place of a sword's.
#   middle: 9 on the weapon + 4 from 14 points; late: 9 + 10.5 from the web + 4 from helmet and legs
MAGIC_NEW = {'early': dict(ad=6, speed=1.6, mp=3, kinds=5), 'middle': dict(weapon='ragefang', pure=True, ad=9 + 4, speed=1.4, mp=12 + 12, mpen=0.0, kinds=12),
             'late': dict(weapon='ragefang', pure=True, ad=9 + 10.5 + 4, speed=1.7, leth=16, pen=0.08, mp=12 + 24 + 19, mpen=0.22, kinds=20)}


def rune(name):
    """A rune's own numbers, as the game reads them."""
    with open(os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat', 'ascension_combat', 'rune', name + '.json'),
              encoding='utf-8') as f:
        return json.load(f)['values']


STAR, ARC, BURN = rune('starfall'), rune('arc'), rune('slow_burn')
NEW = dict(attune=rune('attunement')['power_per_attack_damage'], kind=rune('gathering_charge')['power_per_kind'], star=(STAR['base_damage'], STAR['power_ratio']),
           arc=(ARC['base_damage'], ARC['power_ratio']), rage=(RAGE_MAGIC, RAGE_SCALE))


# The burn, "Wax and Wane": a share of the enemy's full health as magic over three seconds, one burn on an enemy whoever set it; and the setter's damage growing
# by the second. (burn at no Magic Power, more for each point of it, most), and the growth a second with its top.
WANE = dict(burn=(0.01, 0.0002, 0.02), over=3.0, wax=(0.02, 0.10), wax_magic_only=True)


def duel(p, target, runes, new=False, wane=None):
    """Seconds for a whole player to kill one target that stands still. `runes`: what is on the page. `new`: Magic Power as proposed."""
    return team([(p, runes, new)], target, wane)


def team(party, target, wane=None):
    """The same for several players at once on one target: `party` is a list of (player, runes, new)."""
    _, hp, armor, mr = target
    wane = wane or WANE
    each = [dict(p=p, runes=runes, new=new, bow='deadeye' in runes, speed=p['speed'], nxt=0.0, hits=0, star_at=None, star_ready=0.0, arc_at=0.0, gate=0.0, own=0.0, stacks=0) for p, runes, new in party]
    left, t, dealt_magic = float(hp), 0.0, 0.0
    burn_until, burn_share, burn_by = -1.0, 0.0, None

    while left > 0 and t < MAX_SECONDS:
        for m in each:
            p, runes, new, weapon = m['p'], m['runes'], m['new'], m['p'].get('weapon')
            boss = Boss(left, armor * (1 - p.get('pen', 0.0)), mr * (1 - p.get('mpen', 0.0)))
            boss.max_hp = float(hp)
            leth = p.get('leth', 0.0)
            ad = p['ad'] * (1 + 0.02 * min(10, int(t))) if 'resolve' in runes else p['ad']
            wax = 1 + min(wane['wax'][1], wane['wax'][0] * int(t)) if 'wane' in runes else 1.0
            if new:
                power = p.get('mp', 0.0) + NEW['kind'] * p.get('kinds', 0) + NEW['attune'] * ad
                boost = wax
            else:
                power = 0.0
                boost = wax * (1.15 if 'attunement' in runes else 1.0) * (1 + 0.0125 * p.get('kinds', 0) if 'gathering' in runes else 1.0)

            def cast(raw):
                done = boss.magic(raw * boost)
                boss.hp -= done
                return done

            struck = 0.0
            if m['star_at'] is not None and t >= m['star_at']:
                m['star_at'] = None
                struck += cast(NEW['star'][0] + NEW['star'][1] * power if new else 1.5 * ad)
            if burn_by is m and t < burn_until:          # its ticks set nothing else off
                dealt_magic += cast(burn_share * hp / wane['over'] * STEP)
            if t >= m['nxt']:
                m['hits'] += 1
                hits = m['hits']
                raw, true_bonus, on_hit, took = ad, 0.0, 0.0, 1.0
                if weapon == 'spear' and hits % 3 == 0:
                    true_bonus = boss.max_hp * (SPEAR_PCT + SPEAR_PER_AD * ad)
                if weapon == 'ragefang':
                    on_hit = (NEW['rage'][0] + NEW['rage'][1] * power if new else RAGE_MAGIC + RAGE_SCALE * ad) * (2 if hits % 3 == 0 else 1)
                    m['speed'] = min(p['speed'] * (1 + RAGE_PER_HIT * hits), RAGE_LIMIT)
                if weapon == 'darken' and hits % 2 == 0 and t >= m['own']:
                    m['own'] = t + 8.0
                    on_hit = boss.max_hp * (DARKEN_PCT + DARKEN_PER_MP * power)
                if weapon == 'heartwood':
                    on_hit = HEARTWOOD_MAGIC + HEARTWOOD_PER_MP * power
                    if t >= m['own'] and m['stacks'] > 0:       # Hunt: a longer draw, and a share of the missing health
                        m['own'], took = t + 15.0, 1.75
                        on_hit += (boss.max_hp - boss.hp) * m['stacks'] * HUNT_PER_STACK
                        m['stacks'] = 0
                    else:
                        m['stacks'] += 1
                if 'slayer' in runes:
                    raw *= 1.2 if boss.max_hp >= 200 else 1.0
                if 'relentless' in runes:
                    raw *= 1 + 0.04 * min(4, hits - 1)
                if 'finish' in runes and boss.hp < 0.4 * boss.max_hp:
                    raw *= 1.2
                if m['bow']:
                    raw *= 1.2 * (1 + 0.5 / 3)      # from twenty blocks off, one arrow in three to the head
                if not wane['wax_magic_only']:
                    raw *= wax
                if p.get('pure'):                       # a weapon whose own blow is magic too
                    struck += cast(raw)
                elif weapon == 'mortal':
                    boss.hp -= boss.physical(raw, leth, 0.6)
                else:
                    boss.hp -= boss.physical(raw, leth) + true_bonus
                on_hit += p.get('edge', 0) * (EDGE + EDGE_PER_MP * power)              # Arcane Edge or Aether Tip, by level
                if p.get('burst') and hits % 3 == 0:
                    on_hit += p['burst'] * (BURST + BURST_PER_MP * power)              # Spellburst, by level
                if on_hit:
                    struck += cast(on_hit)
                if 'starfall' in runes and m['star_at'] is None and t >= m['star_ready']:
                    m['star_at'], m['star_ready'] = t + 1.0, t + 8.0
                if 'arc' in runes and hits > 3 and t >= m['arc_at']:
                    m['arc_at'] = t + 0.3
                    struck += cast((NEW['arc'][0] + NEW['arc'][1] * power if new else 0.05 * ad) * 2.533)
                if 'wane' in runes and wane['burn'][2]:
                    share = min(wane['burn'][2], wane['burn'][0] + wane['burn'][1] * power)
                    if t >= burn_until or share >= burn_share:
                        burn_until, burn_share, burn_by = t + wane['over'], share, m
                m['nxt'] = t + took / min(m['speed'], MAX_SWINGS_PER_SECOND)
            if struck:
                dealt_magic += struck
                if 'starfall' in runes and t >= m['gate']:      # a magic hit shortens the wait, at most once a second
                    m['gate'], m['star_ready'] = t + 1.0, m['star_ready'] - 1.0
            left = boss.hp
        t += STEP
    return (t if left <= 0 else float('inf')), dealt_magic / hp


def burning():
    """The burn against the other two magic keystones, alone and with four players: docs/progression/power-rework.md, second round."""
    ways = [('no keystone', (), None), ('Starfall', ('starfall',), None), ('Arc', ('arc',), None),
            ('burn of 2% alone', ('wane',), dict(WANE, burn=(0.02, 0.0, 0.02), wax=(0.0, 0.0))),
            ('growth of 10% alone, all', ('wane',), dict(WANE, burn=(0.0, 0.0, 0.0), wax_magic_only=False)),
            ('both, as Sanchit said it', ('wane',), dict(WANE, burn=(0.02, 0.0, 0.02), wax_magic_only=False)),
            ('both, as proposed', ('wane',), WANE)]
    small = {'early': ('attunement', 'gathering'), 'middle': ('attunement', 'gathering', 'slayer'), 'late': ('attunement', 'gathering', 'slayer')}
    names = [t[0].split()[-1] for t in TARGETS if t[1] > 500]
    for stage in STAGES:
        targets = [t for t in TARGETS if t[1] > 500 and (stage != 'early' or t[1] <= 1000)]
        others = [(SWORD[stage], ('resolve', 'slayer') if stage != 'early' else ('resolve', 'relentless'), False), (BOW[stage], ('deadeye', 'finish'), False)]
        for size in (1, 4):
            print('%s, %s' % (stage, 'one magic player' if size == 1 else 'four players: a sword, a bow, two of magic'))
            print('%-26s' % '' + ' '.join('%9s' % n for n in names[:len(targets)]))
            for label, stone, wane in ways:
                me = (MAGIC_NEW[stage], small[stage] + stone, True)
                party = [me] if size == 1 else others + [me, me]
                print('%-26s' % label + ' '.join('%9.1f' % team(party, t, wane)[0] for t in targets))
            print()


def players():
    """Three whole players of the same standing against the same targets: today, and with Magic Power."""
    page = {'sword': {'early': ('resolve', 'relentless'), 'middle': ('resolve', 'slayer'), 'late': ('resolve', 'slayer', 'finish')},
            'bow': {'early': ('deadeye', 'finish'), 'middle': ('deadeye', 'finish', 'slayer'), 'late': ('deadeye', 'finish', 'slayer')},
            'magic': {'early': ('attunement', 'gathering'), 'middle': ('attunement', 'gathering', 'slayer'), 'late': ('attunement', 'gathering', 'slayer')}}
    for stage in STAGES:
        print('%s: seconds to kill (in brackets how much of it was magic)' % stage)
        print('%-22s %7s %7s | %15s %15s | %15s %15s' % ('', 'sword', 'bow', 'magic, Starfall', 'magic, Arc', 'NEW, Starfall', 'NEW, Arc'))
        ratios = [[], [], [], []]
        for target in TARGETS:
            if stage == 'early' and target[1] > 1000:
                continue
            sword, bow = duel(SWORD[stage], target, page['sword'][stage])[0], duel(BOW[stage], target, page['bow'][stage])[0]
            cells = []
            for new, kit in ((False, MAGIC), (True, MAGIC_NEW)):
                for keystone in ('starfall', 'arc'):
                    cells.append(duel(kit[stage], target, page['magic'][stage] + (keystone,), new))
            for i, cell in enumerate(cells):
                if target[1] > 500:
                    ratios[i].append(cell[0] / ((sword + bow) / 2))
            print('%-22s %7.1f %7.1f | ' % (target[0], sword, bow) + ' '.join('%8.1f (%3.0f%%)' % (c[0], c[1] * 100) + (' |' if i == 1 else '') for i, c in enumerate(cells)))
        print('%-22s %15s | ' % ('against sword and bow', '') + ' '.join('%14.2fx' % (sum(r) / len(r)) + (' |' if i == 1 else '') for i, r in enumerate(ratios)))
        print()


def enchanted():
    """What the enchantments for a magic player do (2026-12-26): each enchanted player against the same targets, a sword's with Vitality on the armour (60 health
    more) and a magic one's with Spellwoven in its place."""
    base = {'diamond': dict(ad=8 + 3 + 3, speed=1.6, leth=3), 'middle': MAGIC_NEW['middle'], 'late': MAGIC_NEW['late']}
    for stage, me in base.items():
        runes = ('attunement', 'gathering') + (() if stage == 'diamond' else ('slayer',))
        kinds = me.get('kinds', 5)
        sword = me if stage == 'diamond' else SWORD[stage]
        plain = ('resolve', 'relentless') if stage == 'diamond' else ('resolve', 'slayer') if stage == 'middle' else ('resolve', 'slayer', 'finish')
        rows = [('sword, Arcane Edge III', dict(sword, edge=3), plain), ('the same with Spellburst III', dict(sword, edge=3, burst=3), plain)]
        for pieces in (0, 2, 4):
            rows.append(('magic, Spellwoven on %d' % pieces, dict(me, kinds=kinds, edge=3, burst=3 if pieces else 0, mp=me.get('mp', 0) + WOVEN * pieces), runes + ('starfall',)))
        targets = [t for t in TARGETS if stage != 'diamond' or t[1] <= 1500]
        print('%s\n%-30s' % (stage, '') + ' '.join('%9s' % t[0].split()[-1] for t in targets))
        for label, p, page in rows:
            print('%-30s' % label + ' '.join('%9.1f' % duel(p, t, page, True)[0] for t in targets))
        print()


def magic_items():
    """The five items that carry Magic Power, each on a whole late player, against the six bosses and the Dragon: docs/progression/balance.md section 3c."""
    targets = TARGETS[2:]
    page = ('attunement', 'gathering', 'slayer')
    sword = [duel(SWORD['late'], t, ('resolve', 'slayer', 'finish'))[0] for t in targets]
    bow = [duel(BOW['late'], t, ('deadeye', 'finish', 'slayer'))[0] for t in targets]

    def row(label, player=None, runes=(), times=None):
        times = times or [duel(player, t, runes, True)[0] for t in targets]
        against = sum(a / b for a, b in zip(times, sword)) / len(times)
        print('%-44s' % label + ' '.join('%8.1f' % x for x in times) + ' | %5.2f' % against)
        return times

    print('Late game, seconds to kill, everything hits; the last number is the time against the sword player\'s.')
    print('%-44s' % '' + ' '.join('%8s' % t[0].split()[-1][:8] for t in targets))
    row('Spear of Shojin, a sword player', times=sword)
    row('Mortal Reminder, a bow player', times=bow)
    # Attack Damage: the weapon + 10.5 from the web + 4 from helmet and legs. Magic Power: 12 on the weapon, 12 on each of the two pieces, 19 from the web.
    full = MAGIC_NEW['late']
    weapons = [('Ragefang', full), ('Darken Blade', dict(full, weapon='darken', pure=False, ad=28 + 10.5 + 4)),
               ('Heartwood of Pallas', dict(full, weapon='heartwood', pure=False, ad=6 + 1 + 20 + 10.5 + 4, speed=1.0))]
    for name, player in weapons:
        for stone, label in (('starfall', 'Starfall'), ('arc', 'Arc'), ('wane', 'Slow Burn')):
            if name == 'Ragefang' or stone == 'starfall':
                row('%s, both pieces, %s' % (name, label), player, page + (stone,))
    print()
    for name, player in weapons:
        both = row('%s, both pieces' % name, player, page + ('starfall',))
        for label, change in (("Sterak's Harness, not Zonia's Hourglass", dict(mp=player['mp'] - 12, ad=player['ad'] + 1)),
                              ("Berserker's Greaves, not Wizard's Agony", dict(mp=player['mp'] - 12, mpen=0.10, ad=player['ad'] + 2,
                                                                             speed=player['speed'] if name.startswith('Heart') else player['speed'] + 1.4 * 0.27))):
            row('  ' + label, dict(player, **change), page + ('starfall',))


def main():
    if '--ultimates' in sys.argv:
        ultimates()
        return
    if '--burn' in sys.argv:
        burning()
        return
    if '--magic' in sys.argv:
        magic_items()
        return
    if '--enchanted' in sys.argv:
        enchanted()
        return
    if '--players' in sys.argv:
        players()
        return
    if '--finishers' in sys.argv:
        finishers()
        return
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    if '--tune' in sys.argv:
        name, target = args[0], float(args[1])
        pair = '--pair' in sys.argv
        hp, armor, mr = (float(args[2]), float(args[3]), float(args[4])) if len(args) >= 5 else (1000.0, 150.0, 90.0)
        print('%s: %s of %.1f takes %.0f s alone' % (name, 'attack damage' if name in BOWS else 'damage',
                                                    tune(name, target, hp, armor, mr, False, pair), target))
        return
    hp, armor, mr = (float(args[0]), float(args[1]), float(args[2])) if len(args) >= 3 else (1000.0, 150.0, 90.0)
    print('Target: %.0f HP, %.0f Armor (takes %.0f%%), %.0f Magic Resist (takes %.0f%%)'
          % (hp, armor, mult(armor) * 100, mr, mult(mr) * 100))
    print('Alone = the weapon only. Kit = with a full legendary set: +%.0f Attack Damage, +%.0f Lethality.'
          % (KIT_AD, KIT_LETHALITY))
    print('%-26s %9s %9s' % ('weapon', 'alone (s)', 'kit (s)'))
    for name in MELEE + BOWS:
        a = fight(name, Boss(hp, armor, mr), False)
        k = fight(name, Boss(hp, armor, mr), True)
        print('%-26s %9.0f %9.0f' % (NAMES[name], a, k))
    for name in DUAL_WIELD:
        a = fight(name, Boss(hp, armor, mr), False, None, True)
        k = fight(name, Boss(hp, armor, mr), True, None, True)
        print('%-26s %9.0f %9.0f' % (NAMES[name] + ' (a pair)', a, k))
    for label, dmg, spd in (('(netherite sword)', 8.0, 1.6), ('(mace, 12 at 0.8)', 12.0, 0.8), ('(trident, 15 at 1.5)', 15.0, 1.5),
                            ('(a boss weapon, 14 at 1.6)', 14.0, 1.6)):
        print('%-26s %9.0f %9.0f' % (label, plain(dmg, spd, False, hp, armor, mr), plain(dmg, spd, True, hp, armor, mr)))


if __name__ == '__main__':
    main()
