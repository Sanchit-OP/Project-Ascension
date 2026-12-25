#!/usr/bin/env python3
"""Twelve whole setups, one for each keystone, at three moments of the game: how hard each hits, how much it takes, what it heals.

  python tools/setups.py                  # the tables (docs/progression/setups.md)
  python tools/setups.py --json out.json  # the same figures as data
  python tools/setups.py --swap           # every setup with every other keystone in it: is its own the best for it?
  python tools/setups.py --blows          # how many clean blows of each boss, and of each world's mobs, every kind of player survives
  python tools/setups.py --markdown       # the document's tables
  python tools/setups.py --worth          # what each setup loses without its keystone, and without its second path
  python tools/setups.py --server run/server/setup-checks.json   # four of them for the game to fight (SetupChecks), to hold this against
  python tools/setups.py --one cadence late "Wither"   # one fight, told second by second

Built on tools/time-to-kill.py's formulas; runes, items and the skill web are read from the game's own files. What it adds: runes, burns, Exposed, several
enemies, healing, shields and the blows a boss gives back.

Assumed, the same for everybody: both stand still and every swing lands at full charge; no enchantments, food, potions, ultimates or finishers; a swing strikes
two of four enemies (Better Combat's arc), an arrow one; one arrow in three hits the head. "Taking it" lets the boss strike on its own clock and nobody dodges,
blocks or freezes: a real player does, so it compares setups and does not foretell a fight.
"""

import importlib.util
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('ttk', os.path.join(HERE, 'time-to-kill.py'))
ttk = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ttk)
DATA = os.path.join(ttk.ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'data', 'ascension_combat')
DT = 0.05
LIMIT = 600.0

with open(ttk.STATS, encoding='utf-8') as f:
    ITEMS = {k.split(':')[1]: v for k, v in json.load(f)['values'].items()}
RUNES = {}
for name in os.listdir(os.path.join(DATA, 'ascension_combat', 'rune')):
    RUNES[name[:-5]] = ttk.rune(name[:-5])
WEB = {}
for name in os.listdir(os.path.join(DATA, 'ascension_combat', 'growth_node', 'web')):
    with open(os.path.join(DATA, 'ascension_combat', 'growth_node', 'web', name), encoding='utf-8') as f:
        node = json.load(f)
    WEB[name[:-5]] = dict(start=node.get('start', False), links={x.split('/')[-1] for x in node['links']},
                          stats=[(s['attribute'].split(':')[-1].replace('generic.', ''), s['amount']) for s in node['stats']])
for name, node in WEB.items():
    for other in node['links']:
        WEB[other]['links'].add(name)

# Bosses on Normal: health, Armor, Magic Resist (balance.md section 5), and a blow: damage, share of your health, magic?, seconds between two, the most of your
# health that one blow may take. The damage is worked out from BLOWS and the game's own mob_difficulty files.
def difficulty(name='normal'):
    """The mob_difficulty files of one difficulty, laid over each other as the game does."""
    out = {'tiers': {}, 'types': {}, 'worlds': {}}
    for module, space in ((('combat',), 'ascension_combat'), (('compat', 'cataclysm'), 'ascension_compat_cataclysm')):
        with open(os.path.join(ttk.ROOT, 'modules', *module, 'src', 'main', 'resources', 'data', space, 'mob_difficulty', name + '.json'), encoding='utf-8') as f:
            for part, entries in json.load(f).items():
                if part in out:
                    out[part].update(entries)
    return out


# A boss's plain blow and its hardest: base damage, by its Attack Damage attribute?, share of your health, magic?, seconds. Read from the mobs' own code.
BLOWS = {'Warden': ('minecraft:warden', (30.0, True, 0.0, False, 0.9), (30.0, True, 0.0, False, 0.9)),
         'Ender Golem': ('cataclysm:ender_golem', (10.0, True, 0.0, False, 2.0), (15.0, True, 0.0, False, 4.0)),
         'Ender Guardian': ('cataclysm:ender_guardian', (16.0, True, 0.05, False, 2.0), (16.0, True, 0.10, False, 4.0)),
         'Monstrosity': ('cataclysm:netherite_monstrosity', (25.0, True, 0.0, False, 2.5), (25.0, True, 0.08, False, 5.0)),
         'Ignis': ('cataclysm:ignis', (14.0, True, 0.05, False, 2.5), (21.0, True, 0.15, False, 6.0)),
         'Wither': ('minecraft:wither', (8.0, False, 0.0, True, 1.0), (15.0, False, 0.0, True, 2.0)),
         'Ender Dragon': ('minecraft:ender_dragon', (10.0, False, 0.0, False, 1.5), (10.0, False, 0.0, False, 1.5))}


def blow_of(boss, heavy=False, data=None):
    mob, *blows = BLOWS[boss]
    damage, attribute, share, magic, gap = blows[1 if heavy else 0]
    own = (data or NORMAL)['types'].get(mob, {})
    dealt = 1 + own.get('damage_dealt_percent', 0) / 100
    return (damage * (1 + own.get('attack_damage_percent', 0) / 100 if attribute else 1) * dealt, share * dealt + own.get('player_health_percent_a_hit', 0) / 100, magic, gap, own.get('most_health_percent_a_hit', 1e9) / 100)


NORMAL = difficulty()
BOSSES = {'Warden': (975, 80, 40), 'Ignis': (3380, 160, 90), 'Wither': (4225, 180, 110), 'Ender Dragon': (4550, 190, 90)}
BOSSES = {name: numbers + (blow_of(name),) for name, numbers in BOSSES.items()}
MOBS = {'early': ('zombies', 25, 10, 0), 'middle': ('piglin brutes', 65, 25, 10), 'late': ('elites of 150 health', 150, 50, 30)}
STAGES = {'early': dict(points=4, kinds=8, second=False), 'middle': dict(points=18, kinds=14, second=True), 'late': dict(points=35, kinds=20, second=True)}
VANILLA = {'early': dict(armor=69, magic_resist=49), 'middle': dict(armor=69, magic_resist=49, health=40), 'late': {}}   # diamond, then netherite (10 Health a piece)
SHARE = {'helmet': 0.14, 'chest': 0.41, 'legs': 0.31, 'boots': 0.14}
SLOT = {'protean_mask': 'helmet', 'edge_of_night': 'helmet', 'gargoyle_stoneplate': 'chest', 'guardian_wing': 'chest', 'rocketbelt': 'legs', 'collectors_pants': 'legs',
        'unending_despair': 'legs'}
SLOT.update({b: 'boots' for b in ('ninja_tabi', 'mercury_treads', 'swifty', 'berserkers_greaves', 'wizards_agony', 'tasted_blood')})

# Ways through the web, by where a player wants to go. A point buys a node next to one already taken.
AD = ['r3_nw', 'r4_nw', 'r3_w', 'r4_w', 'r2_sw_w', 'r3_w_r']
SPEED = ['r3_ne', 'r4_ne']
VAMP = ['r3_e', 'r4_e', 'r2_ne_e']
MAGIC = ['r3_n', 'r4_n', 'r3_n_l', 'r3_n_r', 'r2_nw_n', 'r2_n_ne']
LIFE = ['r3_se', 'r4_se', 'r4_e']
GUARD = ['r3_s', 'r4_s', 'r2_e_se', 'r3_e_r']

SETUPS = [
    dict(key='cadence', path='Vanguard', minors=('blooded', 'giant_slayer'), second=('Reaver', 'drop_in', 'finishing_blow'), world='vein_breaker', web=AD + SPEED + VAMP + LIFE,
         weapon='spear_of_shojin', first='collectors_pants', worn=('edge_of_night', 'guardian_wing', 'collectors_pants', 'berserkers_greaves', 'steraks_harness'), shards=('speed', 'ad', 'health')),
    dict(key='conquerors_resolve', path='Vanguard', minors=('blooded', 'giant_slayer'), second=('Bulwark', 'plating', 'revitalize'), world='vein_breaker', web=AD + LIFE + VAMP + GUARD,
         weapon='divine_sunderer', first='steraks_harness', worn=('protean_mask', 'guardian_wing', 'collectors_pants', 'mercury_treads', 'steraks_harness'), shards=('ad', 'ad', 'health')),
    dict(key='not_yet', path='Vanguard', minors=('blooded', 'relentless_strikes'), second=('Bulwark', 'deep_roots', 'revitalize'), world='vein_breaker', web=SPEED + VAMP + LIFE + AD,
         weapon='endless_hunger', pair=True, first='tasted_blood', worn=('protean_mask', 'guardian_wing', 'collectors_pants', 'tasted_blood'), shards=('speed', 'ad', 'health')),
    dict(key='starfall', path='Aetherwright', minors=('attunement', 'siphon'), second=('Reaver', 'vanish', 'finishing_blow'), world='scholar', web=MAGIC + AD + LIFE,
         weapon='heartwood_of_pallas', first='wizards_agony', worn=('edge_of_night', 'guardian_wing', 'collectors_pants', 'wizards_agony', 'zonias_hourglass'), shards=('ad', 'ad', 'health')),
    dict(key='arc', path='Aetherwright', minors=('attunement', 'gathering_charge'), second=('Vanguard', 'momentum', 'giant_slayer'), world='cloudstep', web=MAGIC + SPEED + AD + VAMP,
         weapon='ragefang', first='zonias_hourglass', worn=('edge_of_night', 'guardian_wing', 'rocketbelt', 'wizards_agony', 'zonias_hourglass'), shards=('speed', 'ad', 'health')),
    dict(key='slow_burn', path='Aetherwright', minors=('unweave', 'siphon'), second=('Bulwark', 'plating', 'revitalize'), world='scholar', web=MAGIC + LIFE + AD + GUARD,
         weapon='darken_blade', first='zonias_hourglass', worn=('protean_mask', 'guardian_wing', 'unending_despair', 'wizards_agony', 'zonias_hourglass'), shards=('ad', 'ad', 'health')),
    dict(key='ambush', path='Reaver', minors=('drop_in', 'finishing_blow'), second=('Vanguard', 'momentum', 'giant_slayer'), world='cloudstep', web=AD + SPEED + VAMP,
         weapon='wraithblade', first='rocketbelt', worn=('edge_of_night', 'guardian_wing', 'rocketbelt', 'swifty', 'steraks_harness'), shards=('ad', 'ad', 'health')),
    dict(key='deadeye', path='Reaver', minors=('drop_in', 'finishing_blow'), second=('Vanguard', 'momentum', 'giant_slayer'), world='cloudstep', web=AD + LIFE + VAMP,
         weapon='mortal_reminder', first='collectors_pants', worn=('edge_of_night', 'guardian_wing', 'collectors_pants', 'swifty', 'steraks_harness'), shards=('ad', 'ad', 'health')),
    dict(key='predator', path='Reaver', minors=('vanish', 'trophy_hunter'), second=('Vanguard', 'blooded', 'giant_slayer'), world='vein_breaker', web=['r3_nw_r', 'r2_w_nw'] + AD + SPEED + VAMP,
         weapon='wraithblade', first='collectors_pants', worn=('edge_of_night', 'guardian_wing', 'collectors_pants', 'berserkers_greaves', 'steraks_harness'), shards=('speed', 'ad', 'health')),
    dict(key='brace', path='Bulwark', minors=('plating', 'riposte'), second=('Vanguard', 'second_wind', 'giant_slayer'), world='vein_breaker', web=GUARD + LIFE + AD,
         weapon='divine_sunderer', first='gargoyle_stoneplate', worn=('protean_mask', 'gargoyle_stoneplate', 'unending_despair', 'ninja_tabi', 'shield'), shards=('ad', 'armor', 'health')),
    dict(key='overheal', path='Bulwark', minors=('deep_roots', 'revitalize'), second=('Vanguard', 'blooded', 'giant_slayer'), world='vein_breaker', web=VAMP + SPEED + LIFE + AD,
         weapon='veigos_blade', first='tasted_blood', worn=('protean_mask', 'guardian_wing', 'unending_despair', 'tasted_blood', 'steraks_harness'), shards=('speed', 'ad', 'health')),
    dict(key='pack_leader', path='Bulwark', minors=('deep_roots', 'challenge'), second=('Reaver', 'vanish', 'finishing_blow'), world='scholar', web=GUARD + LIFE + VAMP + AD, wolves=4,
         weapon='darius_axe', first='gargoyle_stoneplate', worn=('protean_mask', 'gargoyle_stoneplate', 'unending_despair', 'mercury_treads', 'steraks_harness'), shards=('ad', 'armor', 'health')),
]
KEYSTONES = [s['key'] for s in SETUPS]
# Name, what the hands do, what no other setup can.
SAYS = {
    'cadence': ("The Drummer", "Stay on one enemy: one, two, and the third blow cracks it open.", "Whoever strikes the cracked enemy deals 20% more, friends too."),
    'conquerors_resolve': ("The Conqueror", "Walk in, keep swinging, do not leave; after ten seconds you are at your strongest.", "Grows with the length of the fight and heals the most at full strength."),
    'not_yet': ("The Debtor", "Two blades, three hits a second: take the blow and strike the debt away before it is due.", "A third of every blow can be fought off after it landed."),
    'starfall': ("The Star Caller", "One full blow calls the stone; step back, let it fall, strike again.", "One blow hurts everything within three blocks, from the first hour on."),
    'arc': ("The Storm", "Never stop: every hit is faster than the last, and from the fourth on lightning jumps.", "Hurts four enemies at once without choosing one."),
    'slow_burn': ("The Ember", "Touch each enemy once and keep it burning; every eight seconds a burst and a shield.", "A share of the enemy's health, so no boss is too big, and it goes on while you run."),
    'ambush': ("The Shadow", "Blink in, one huge blow, and out again until the blink is back.", "The largest single blow in the game."),
    'deadeye': ("The Long Shot", "Twenty blocks away, breathe, aim for the head.", "Deals its damage where nothing reaches it."),
    'predator': ("The Hunter", "Kill the small ones first and carry the five marks to the big one.", "Sharper with every kill: the fastest through a crowd that has a boss at its end."),
    'brace': ("The Wall", "Wait behind the shield, block, and strike in the three seconds after.", "Blocks and answers with a shockwave: takes the least of all."),
    'overheal': ("The Bloodwell", "Strike while you are full: what you heal too much becomes a shield.", "A shield that comes back with every hit, before the next blow."),
    'pack_leader': ("The Pack", "Send four wolves, stand before them, take the blows meant for them.", "The only one that does not fight alone when nobody else is there."),
}
KIND_RUNES = [('blooded', 'omnivamp_per_kind', 'omnivamp'), ('deep_roots', 'health_per_kind', 'health'), ('trophy_hunter', 'lethality_per_kind', 'lethality'),
              ('gathering_charge', 'power_per_kind', 'magic_power')]


def web(goals, points):
    """The nodes that so many points buy on the shortest way to each goal in turn."""
    have = []
    for goal in goals:
        if goal in have:
            continue
        paths, seen = [[n] for n in WEB if WEB[n]['start'] and n not in have] + [[n] for h in have for n in sorted(WEB[h]['links']) if n not in have], set()
        while paths:
            path = paths.pop(0)
            if path[-1] == goal:
                have += path[:points - len(have)]
                break
            if path[-1] not in seen:
                seen.add(path[-1])
                paths += [path + [n] for n in sorted(WEB[path[-1]]['links']) if n not in seen and n not in have]
        if len(have) >= points:
            break
    return have


class Player:
    def __init__(self, setup, stage, keystone=None):
        at = STAGES[stage]
        self.setup, self.stage, self.kinds = setup, stage, at['kinds']
        self.key = keystone or setup['key']
        self.runes = {self.key, *setup['minors']} | (set(setup['second'][1:]) if at['second'] else set())
        self.bow = setup['weapon'] in ttk.BOWS
        worn = () if stage == 'early' else (setup['first'],) if stage == 'middle' else setup['worn']
        self.worn, self.weapon = set(worn), 'plain' if stage == 'early' else setup['weapon']
        self.pair = setup.get('pair', False) and stage == 'late'
        self.extra = {}                                                         # what neither an item nor a rune's own code gives: skill points, shards, kinds
        s = dict(health=20.0, armor=0.0, magic_resist=0.0, attack_damage=0.0, attack_speed=0.0, lethality=0.0, omnivamp=0.0, magic_power=0.0, magic_penetration=0.0, armor_penetration=0.0)

        def add(stats):
            for k, v in stats.items():
                if k in s:
                    s[k] += v
        covered = sum(SHARE[SLOT[p]] for p in worn if p in SLOT)
        for k, v in VANILLA[stage].items():
            s[k] += v * (1 - covered)
        for piece in worn:
            add(ITEMS.get(piece, {}).get('stats', {}))
        entry = ITEMS.get(self.weapon, {})
        for _ in range(2 if self.pair else 1):
            add(entry.get('stats', {}))
        for name in web(setup['web'], at['points']):
            for k, v in WEB[name]['stats']:
                k = k.replace('_percent', '')
                k = {'max_health': 'health'}.get(k, k)
                if k in s:
                    self.extra[k] = self.extra.get(k, 0.0) + v * (100 if k in ('attack_speed', 'omnivamp', 'magic_penetration', 'armor_penetration') else 1)
                    s[k] += v * (100 if k in ('attack_speed', 'omnivamp', 'magic_penetration', 'armor_penetration') else 1)
        if at['second']:
            shard = {'ad': ('attack_damage', 1), 'speed': ('attack_speed', 8), 'health': ('health', 3), 'armor': ('armor', 5)}
            for x in setup['shards']:
                s[shard[x][0]] += shard[x][1]
                self.extra[shard[x][0]] = self.extra.get(shard[x][0], 0.0) + shard[x][1]
        r = self.rune
        s['omnivamp'] += r('blooded', 'omnivamp_per_kind') * self.kinds
        s['health'] += r('deep_roots', 'health_per_kind') * self.kinds
        s['lethality'] += r('trophy_hunter', 'lethality_per_kind') * self.kinds
        for rune, value, stat in KIND_RUNES:
            if rune in self.runes:
                self.extra[stat] = self.extra.get(stat, 0.0) + r(rune, value) * self.kinds
        if 'protean_mask' in self.worn:
            s['armor'] += 16
            s['magic_resist'] += 16
        if 'steraks_harness' in self.worn:
            s['attack_damage'] += 0.10 * s['health']
        if self.bow:
            base, self.speed = 6.0 + 1.0 + (5.0 if stage == 'early' else 0.0), 1.0
        else:
            damage, speed = (7.0, 1.6) if stage == 'early' else (entry['weapon']['damage'], entry['weapon']['speed'])
            base, self.speed = (2 * damage - 1 if self.pair else damage), speed * (1 + s['attack_speed'] / 100)
        s['attack_damage'] += base
        self.s, self.hp_max = s, s['health']
        self.reset()

    def rune(self, name, value):
        return RUNES[name][value] if name in self.runes else 0.0

    def reset(self):
        self.hp, self.shield, self.owed, self.hits, self.ready = self.hp_max, 0.0, [], 0, {}
        self.until = {'drop': -1.0, 'primed': 0.0 + 1.0, 'brace': -1.0, 'plating': -1.0, 'lifeline': -1.0}
        self.star, self.plates, self.stacks, self.healed, self.dealt, self.magic_dealt, self.lost, self.biggest, self.hardest = None, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0

    def off(self, what, t, seconds, haste=False):
        """Whether `what` is off cooldown; starts it."""
        if t < self.ready.get(what, 0.0):
            return False
        self.ready[what] = t + seconds * (1 - self.rune('quickening', 'haste') if haste else 1)
        return True

    def heal(self, amount):
        if amount <= 0:
            return
        low = self.hp < self.rune('revitalize', 'low_health') * self.hp_max
        amount *= 1 + (self.rune('revitalize', 'low_bonus') if low else self.rune('revitalize', 'bonus'))
        used = min(amount, self.hp_max - self.hp)
        self.hp += used
        self.healed += amount
        if self.key == 'overheal':
            cap = min(self.rune('overheal', 'cap_absolute'), self.hp_max * self.rune('overheal', 'shield_cap'))
            self.shield = max(self.shield, min(cap, self.shield + amount - used + used * self.rune('overheal', 'convert_share')))

    def lose(self, amount):
        self.lost += amount
        soaked = min(self.shield, amount)
        self.shield -= soaked
        self.hp -= amount - soaked


class Foe:
    def __init__(self, hp, armor, mr, boss):
        self.hp = self.max = float(hp)
        self.armor, self.mr, self.boss = armor, mr, boss
        self.shred, self.weave, self.exposed, self.burn, self.chain = 0, 0.0, -1.0, (-1.0, 0.0), 0


def attack(p, foes, t):
    """Everything the player does to `foes` in this tick."""
    s, r = p.s, p.rune
    alive = [f for f in foes if f.hp > 0]
    if not alive:
        return
    ad = s['attack_damage'] * (1 + r('conquerors_resolve', 'attack_damage_percent_per_stack') * min(10, int(t)))
    vamp = s['omnivamp'] / 100 + r('conquerors_resolve', 'omnivamp_per_stack') * min(10, int(t))
    if p.weapon == 'endless_hunger':
        vamp += 0.07 * (2 if p.pair else 1) * (1 - p.hp / p.hp_max)
    if t < p.until['lifeline']:
        vamp += 0.10
    power = s['magic_power'] + r('gathering_charge', 'power_per_kind') * p.kinds + r('attunement', 'power_per_attack_damage') * ad
    grow = 1 + min(r('slow_burn', 'growth_most'), r('slow_burn', 'growth') * int(t))
    dash = {'galeforce': 8.0, 'wraithblade': 10.0}.get(p.weapon, 15.0 if 'rocketbelt' in p.worn else 0.0)
    moved = bool(dash) and p.off('dash', t, dash, True)
    if 'rocketbelt' in p.worn and p.weapon in ('galeforce', 'wraithblade') and p.off('belt', t, 15.0, True):
        moved = True
    if moved:
        p.until['drop'] = t + r('drop_in', 'seconds')
        p.until['primed'] = t + r('ambush', 'primed_seconds')
    drop = t < p.until['drop']
    leth = s['lethality'] + (r('drop_in', 'lethality') if drop else 0.0) + r('predator', 'lethality_per_stack') * p.stacks

    def deal(foe, physical=0.0, magic=0.0, true=0.0, ignore=0.0, beat=False):
        if foe.hp <= 0:
            return 0.0
        armor = foe.armor * (1 - 0.05 * foe.shred) * (1 - (s['armor_penetration'] + (r('drop_in', 'penetration') if drop else 0.0)) / 100)
        cut = 1 - ttk.mult(max(0.0, armor - leth))
        m = magic * grow * ttk.mult(max(0.0, (foe.mr - foe.weave) * (1 - s['magic_penetration'] / 100)))
        done = (physical * (1 - cut * (1 - ignore)) + m + true) * (1 + RUNES['cadence']['exposed_amplify'] if t < foe.exposed else 1.0)
        done = min(done, foe.hp)
        foe.hp -= done
        if 'collectors_pants' in p.worn and 0 < foe.hp < 0.05 * foe.max:
            done, foe.hp = done + foe.hp, 0.0
        p.dealt += done
        p.biggest = max(p.biggest, done)
        p.magic_dealt += min(m, done)
        p.heal(done * vamp + min(m, done) * r('siphon', 'heal'))
        if magic and not beat:
            foe.weave = min(r('unweave', 'resist_most'), foe.weave + r('unweave', 'resist_per_hit'))
        if foe.hp <= 0 and p.key == 'predator':
            p.stacks = min(5, p.stacks + 1)
        return done

    if p.star and t >= p.star:                                                  # Starfall lands
        p.star = None
        for foe in alive:
            deal(foe, magic=RUNES['starfall']['base_damage'] + RUNES['starfall']['power_ratio'] * power)
    for foe in alive:                                                           # the burn, half a second apart
        if t < foe.burn[0] and int(t * 20) % 10 == 0:
            deal(foe, magic=foe.burn[1] * foe.max / 6, beat=True)
    if 'unending_despair' in p.worn and t > 10 and p.off('despair', t, 2.0):
        p.heal(sum(deal(foe, magic=12 + 0.1 * p.hp_max) for foe in alive))
    if p.wave:                                                                  # Brace's shockwave
        p.wave = False
        for foe in alive:
            deal(foe, physical=RUNES['brace']['base_damage'] + RUNES['brace']['armor_ratio'] * (s['armor'] + 80))
    if 'gargoyle_stoneplate' in p.worn and p.off('stone', t, 20.0, True):
        p.shield += (4 + 0.05 * s['armor']) * len(alive)
    if 'rocketbelt' in p.worn and p.off('burst', t, 15.0, True):
        for foe in alive:
            deal(foe, physical=6 + 0.5 * ad)
    if p.setup.get('wolves') and p.off('bite', t, 1.0 / wolves_landing(p)):      # four wolves; how often a bite counts: see there
        deal_wolf(p, alive[0])
    if not p.off('swing', t, p.wait if hasattr(p, 'wait') else 0.0):
        return
    p.wait = 1.0 / p.speed
    p.hits += 1
    struck = alive[:1] if p.bow else alive[:2]
    for n, foe in enumerate(struck):
        raw, extra, magic, true, ignore = ad, 0.0, 0.0, 0.0, 0.6 if p.weapon == 'mortal_reminder' else 0.0
        if p.weapon == 'veigos_blade':
            extra = foe.hp * (ttk.VEIGO_PCT + ttk.VEIGO_PER_AD * ad)
        elif p.weapon == 'spear_of_shojin' and p.hits % 3 == 0:
            true = foe.max * (ttk.SPEAR_PCT + ttk.SPEAR_PER_AD * ad)
        elif p.weapon == 'divine_sunderer' and n == 0 and p.off('sunder', t, 5.0, True):
            extra = magic = foe.max * (ttk.SUNDER_PCT + ttk.SUNDER_PER_AD * ad)
        elif p.weapon == 'darken_blade' and n == 0 and p.hits % 2 == 0 and p.off('burst', t, 8.0):
            magic = foe.max * (ttk.DARKEN_PCT + ttk.DARKEN_PER_MP * power)
            p.shield = max(p.shield, 10 + 0.8 * ad)
        elif p.weapon == 'heartwood_of_pallas':
            magic = ttk.HEARTWOOD_MAGIC + ttk.HEARTWOOD_PER_MP * power
            if p.plates_of_hunt(t):
                magic += (foe.max - foe.hp) * p.hunt * ttk.HUNT_PER_STACK
                p.hunt, p.wait = 0, 1.75
            else:
                p.hunt += 1
        if moved_shot(p, t):
            extra += (foe.max - foe.hp) * (ttk.GALE_PCT + ttk.GALE_PER_AD * ad)
        lead = 1.0
        if 'giant_slayer' in p.runes:
            ratio = foe.max / p.hp_max
            lead *= 1.0 if ratio < 1.1 else 1 + min(0.2, 0.05 + 0.15 * (ratio - 1.1) / 0.9)
        if 'relentless_strikes' in p.runes:
            lead *= 1 + 0.04 * min(4, p.hits - 1)
        if p.crit:
            lead, p.crit = lead * 1.5, False
        if foe.hp < r('finishing_blow', 'below_health') * foe.max:
            lead *= 1 + r('finishing_blow', 'bonus')
        if p.key == 'deadeye' and p.bow:                                        # twenty blocks off, one arrow in three to the head
            lead *= 1.2 * (1 + 0.5 / 3)
        if p.key == 'predator':
            lead *= 1 + r('predator', 'damage_per_lethality') * leth
        if p.key == 'ambush' and t < p.until['primed']:
            lead *= 2 + r('ambush', 'lethality_bonus') * leth
            ignore = max(ignore, min(0.75, 0.25 + 0.01 * leth))
            if n == len(struck) - 1:
                p.until['primed'] = -1.0
        if p.key == 'cadence' and n == 0:
            foe.chain += 1
            if foe.chain % 3 == 0:
                lead *= 1 + r('cadence', 'bonus_percent')
        if p.weapon == 'ragefang':
            magic = raw * lead + (ttk.RAGE_MAGIC + ttk.RAGE_SCALE * power) * (2 if p.hits % 3 == 0 else 1)
            raw, lead = 0.0, 1.0
            p.wait = 1.0 / min(p.speed * (1 + ttk.RAGE_PER_HIT * p.hits), ttk.RAGE_LIMIT)
        if p.weapon == 'endless_hunger':
            p.wait = 1.0 / min(p.speed * (1 + ttk.ENDLESS_AS_PER_AD * ad), ttk.ENDLESS_LIMIT)
        done = deal(foe, raw * lead + extra, magic, true, ignore)
        if p.weapon == 'divine_sunderer' and extra:
            p.heal(done * 0.6)                                                  # what the primed part of the hit dealt
        if p.weapon == 'darius_axe':
            foe.shred = min(12, foe.shred + 1)
        if p.key == 'cadence' and n == 0 and foe.chain % 3 == 0:
            foe.exposed = t + r('cadence', 'exposed_seconds')
        if p.key == 'slow_burn':
            foe.burn = (t + 3.0, max(foe.burn[1] if t < foe.burn[0] else 0.0, min(0.02, 0.01 + 0.0002 * power)))
    if p.key == 'starfall' and not p.star and p.off('star', t, 8.0):
        p.star = t + 1.0
    elif p.key == 'starfall' and p.weapon in ('ragefang', 'heartwood_of_pallas') and p.off('gate', t, 1.0):
        p.ready['star'] = p.ready.get('star', 0.0) - 1.0                        # a magic hit shortens the wait
    if p.key == 'arc' and p.hits > 3 and p.off('arc', t, 0.3):
        near = [f for f in foes if f.hp > 0]
        for i in range(4):
            if near:
                deal(near[i % len(near)], magic=(RUNES['arc']['base_damage'] + RUNES['arc']['power_ratio'] * power) * 0.7 ** i)
    p.owed = [(a * (1 - r('not_yet', 'struck_off')), end) for a, end in p.owed]


def plates_of_hunt(p, t):
    p.hunt = getattr(p, 'hunt', 0)
    return p.hunt > 0 and p.off('hunt', t, 15.0)


Player.plates_of_hunt = plates_of_hunt


def moved_shot(p, t):
    return p.weapon == 'galeforce' and p.off('gale', t, 8.0, True)


def wolves_landing(p):
    """Bites a second that count. An enemy just hurt takes nothing smaller for half a second, so between a player's own blows only the rest of the time is open;
    four wolves bite once a second each, and one bite closes the door for the others."""
    open_share = max(0.05, 1 - 0.5 * min(p.speed, 2.0))
    return min(2.0, 4 * open_share)


def deal_wolf(p, foe):
    bite = 4.0 + p.rune('pack_leader', 'bonus_damage')
    done = min(foe.hp, bite * ttk.mult(foe.armor))
    foe.hp -= done
    p.dealt += done
    p.wolf = getattr(p, 'wolf', 0.0) + done


def struck(p, blow, t, foes):
    """One blow of the boss on the player."""
    damage, share, magic, _, most = blow
    s, r = p.s, p.rune
    raw = damage + share * p.hp_max
    if 'challenge' in p.runes:
        raw *= 1 - r('challenge', 'softer')
    if t < p.until['plating'] and p.plates > 0:
        p.plates -= 1
        raw *= 1 - r('plating', 'reduction')
    elif 'plating' in p.runes and raw >= 0.08 * p.hp_max and p.off('plating', t, r('plating', 'cooldown_seconds')):
        p.until['plating'], p.plates = t + r('plating', 'window_seconds'), 4
    if 'edge_of_night' in p.worn and p.off('edge', t, 1e9):
        return
    guard = s['magic_resist' if magic else 'armor'] + (80 if t < p.until['brace'] else 0)
    hurt = min(raw * ttk.mult(guard), most * p.hp_max)
    p.hardest = max(p.hardest, hurt / p.hp_max)
    if 'shield' in p.worn and p.off('block', t, 8.0):                           # who carries a shield lifts it for one blow in eight seconds
        hurt = 0.0
        p.crit = 'riposte' in p.runes
    if p.key == 'brace' and (hurt == 0.0 or hurt >= 0.25 * p.hp_max) and p.off('brace', t, r('brace', 'cooldown_seconds')):
        p.until['brace'] = t + r('brace', 'seconds')
        p.wave = True
    if p.key == 'not_yet':
        waits = hurt * r('not_yet', 'waits')
        p.owed.append((waits, t + r('not_yet', 'seconds')))
        hurt -= waits
    p.lose(hurt)
    if 'steraks_harness' in p.worn and p.hp < 0.5 * p.hp_max and p.off('lifeline', t, 60.0):
        p.shield += 0.5 * p.hp_max
        p.until['lifeline'] = t + 10


def fight(p, foes, blow=None, tell=False, idle=False, revive=True):
    """Seconds until all are dead, or until the player is; with `blow` the boss strikes back; `idle` never hits it, so nothing is stolen back."""
    p.reset()
    p.hunt, p.wolf, p.crit, p.wave = 0, 0.0, False, False
    t, blows, lives = 0.0, 0, 1 if 'guardian_wing' in p.worn and revive and not idle else 0
    while t < LIMIT and any(f.hp > 0 for f in foes):
        if not idle:
            attack(p, foes, t)
        elif 'unending_despair' in p.worn and t > 10 and p.off('despair', t, 2.0):  # it hurts and heals by itself, whether its wearer strikes or not
            p.heal((12 + 0.1 * p.hp_max) * ttk.mult(foes[0].mr))
        if blow:
            for i, (amount, end) in enumerate(p.owed):                          # what waits under Not Yet is paid evenly until its end
                if end > t:
                    part = min(amount, amount * DT / max(DT, end - t))
                    p.lose(part)
                    p.owed[i] = (amount - part, end)
            p.owed = [o for o in p.owed if o[1] > t and o[0] > 0.001]
            if p.hp < r_low(p):
                p.heal(p.rune('second_wind', 'heal_fraction') * p.hp_max * DT)
            if p.off('blow', t + 1e-9, blow[3]):
                blows += 1
                struck(p, blow, t, foes)
                if tell:
                    print('%5.1f s  blow %2d  health %5.1f  shield %5.1f  owed %4.1f  boss %6.0f' % (t, blows, p.hp, p.shield, sum(o[0] for o in p.owed), foes[0].hp))
            if p.hp <= 0:
                if not lives:
                    return dict(seconds=t, blows=blows, won=False)
                lives, p.hp, p.owed = 0, 0.5 * p.hp_max, []
                p.ready['blow'] = t + 4.0                                       # four seconds in stasis, and the player strikes nobody
                p.ready['swing'] = t + 4.0
        t += DT
    return dict(seconds=t, blows=blows, won=True)


def r_low(p):
    return p.rune('second_wind', 'below_health') * p.hp_max


def bears(p, boss):
    """How many times harder the boss could hit before this player, standing still and striking back, dies to it (a revive not counted). A blow that takes more
    than all health at once ends it too, so for who heals much this is the size of one blow."""
    hp, armor, mr, (damage, share, magic, gap, _) = BOSSES[boss]
    low, high = 0.0, 60.0
    for _ in range(9):
        mid = (low + high) / 2
        if fight(p, [Foe(hp, armor, mr, True)], (damage * mid, share * mid, magic, gap, 1e9), revive=False)['won']:
            low = mid
        else:
            high = mid
    return low


def figures(setup, stage, keystone=None):
    p = Player(setup, stage, keystone)
    out = dict(health=p.hp_max, armor=p.s['armor'], magic_resist=p.s['magic_resist'], attack_damage=p.s['attack_damage'], swings=p.speed, magic_power=p.s['magic_power'],
               lethality=p.s['lethality'], omnivamp=p.s['omnivamp'], against_blows=p.hp_max / ttk.mult(p.s['armor']), against_magic=p.hp_max / ttk.mult(p.s['magic_resist']))
    for name, (hp, armor, mr, blow) in BOSSES.items():
        if stage == 'early' and name != 'Warden':
            continue
        kill = fight(p, [Foe(hp, armor, mr, True)])
        out[name] = dict(kill=kill['seconds'], dps=p.dealt / kill['seconds'], heals=p.healed / kill['seconds'], biggest=p.biggest, magic=p.magic_dealt / p.dealt, wolves=p.wolf / p.dealt)
        taken = fight(p, [Foe(hp, armor, mr, True)], blow)
        out[name].update(takes=p.lost / taken['seconds'], blows=taken['blows'], stands=taken['seconds'], won=taken['won'], in_a_row=fight(p, [Foe(hp, armor, mr, True)], blow, idle=True)['blows'] - 1)
    out['bears'] = {b: bears(p, b) for b in (['Warden'] if stage == 'early' else ['Ignis', 'Wither'])}
    _, hp, armor, mr = MOBS[stage]
    kill = fight(p, [Foe(hp, armor, mr, False) for _ in range(4)])
    out['four'] = dict(kill=kill['seconds'], dps=p.dealt / (kill['seconds'] + p.wait))     # the last swing's time counts: four can fall to two swings
    return out


def table(stage):
    """One moment of the game: for each boss the seconds to kill it, damage and healing a second, and how many of its blows in a row the player survives without
    hitting back (the revive of Guardian Wing not counted)."""
    rows = {s['key']: figures(s, stage) for s in SETUPS}
    names = [b for b in BOSSES if stage != 'early' or b == 'Warden']
    print('\n%s; then four %s' % (stage.upper(), MOBS[stage][0]))
    print('%-19s %4s %4s %4s | %5s %5s | %-11s | %s | %s' % ('', 'hp', 'arm', 'mr', 'blows', 'magic', 'bears x', ' | '.join('%-24s' % (b[:7] + ' kill dps heal row') for b in names), 'four: kill dps'))
    for k, o in rows.items():
        print('%-19s %4.0f %4.0f %4.0f | %5.0f %5.0f | %-11s | %s | %5.1f %5.0f' % (k, o['health'], o['armor'], o['magic_resist'], o['against_blows'], o['against_magic'], ' '.join('%5.1f' % x for x in o['bears'].values()), ' | '.join(
            '%6.1f %5.0f %5.1f %3d%s  ' % (o[b]['kill'], o[b]['dps'], o[b]['heals'], o[b]['in_a_row'], ' ' if o[b]['won'] else '!') for b in names), o['four']['kill'], o['four']['dps']))
    return rows


def swap(stage='late'):
    """Every setup with every keystone in it: seconds for Ignis and the Wither together, and blows of Ignis it stands."""
    print('\n%s: Ignis + Wither, seconds; rows are setups, columns the keystone put in' % stage)
    print('%-19s' % '' + ' '.join('%8s' % k[:8] for k in KEYSTONES))
    for s in SETUPS:
        cells = []
        for k in KEYSTONES:
            p = Player(s, stage, k)
            cells.append(sum(fight(p, [Foe(*BOSSES[b][:3], True)])['seconds'] for b in ('Ignis', 'Wither')))
        best = min(cells)
        print('%-19s' % s['key'] + ' '.join('%7.0f%s' % (c, '*' if c == best else ' ') for c in cells))


def in_a_row(p, blow, resist=90):
    """Clean blows from full health that the player survives without striking back, and the largest share of its health one of them takes."""
    survived = fight(p, [Foe(1e6, 0, resist, True)], blow, idle=True)['blows'] - 1
    return survived, p.hardest


# Ordinary mobs of each world on Normal: the raw hit before the difficulty's shares, by its attribute?, magic?, tier (Minecraft's own numbers).
WORLD_MOBS = {('early', 'minecraft:overworld'): {'zombie': (3, True, False, 'light'), 'skeleton arrow': (4, False, False, 'light'), 'creeper, two blocks off': (22, False, True, 'light')},
              ('middle', 'ascension_worlds:moon'): {'moon enderman': (7, True, False, 'medium')},
              ('middle', 'minecraft:the_nether'): {'piglin brute': (13, True, False, 'medium'), 'wither skeleton': (8, True, False, 'medium'), 'blaze fireball': (5, False, True, 'medium'), 'hoglin': (6, True, False, 'medium')},
              ('late', 'minecraft:the_end'): {'enderman': (7, True, False, 'medium'), 'shulker bullet': (4, False, False, 'medium')}}


def blows_table(data=None):
    """How many clean blows in a row each kind of player survives, today's data, or `data`."""
    data = data or NORMAL
    print('\n%-46s %s' % ('clean blows in a row: lowest three, middle, highest three', 'largest share of health one blow takes (plain, hardest)'))
    for stage, names in (('middle', ['Warden', 'Ender Golem', 'Ender Guardian', 'Monstrosity', 'Ignis', 'Wither']), ('late', ['Ignis', 'Wither', 'Ender Dragon'])):
        players = [Player(s, stage) for s in SETUPS]
        for boss in names:
            rows = [in_a_row(p, blow_of(boss, False, data)) for p in players]
            hard = [in_a_row(p, blow_of(boss, True, data))[1] for p in players]
            n = sorted(r[0] for r in rows)
            print('%-7s %-15s %-10s %5.1f  %-12s  %3.0f%% %3.0f%%' % (stage, boss, n[:3], (n[5] + n[6]) / 2, n[-3:], 100 * max(r[1] for r in rows), 100 * max(hard)))
    for (stage, world), mobs in WORLD_MOBS.items():
        for name, (base, attribute, magic, tier) in mobs.items():
            for who in ('early', stage) if stage != 'early' else ('early',):
                own = data['types'].get('minecraft:' + name.replace(' ', '_'), data['tiers'].get(tier, {}))
                raw = base * (1 + own.get('attack_damage_percent', 0) / 100 if attribute else 1)
                raw *= 1 if own.get('same_in_every_world') else 1 + data['worlds'].get(world, {}).get('damage_dealt_percent', 0) / 100
                n = sorted(p.hp_max / (raw * ttk.mult(p.s['magic_resist' if magic else 'armor'])) for p in (Player(s, who) for s in SETUPS))
                print('%-7s %-24s %-22s hits to kill: %4.1f to %4.1f, middle %4.1f' % (who, name, world.split(':')[1], n[0], n[-1], (n[5] + n[6]) / 2))


def markdown():
    """The tables of docs/progression/setups.md."""
    for stage, title in (('late', 'At the Dragon: the full set, 35 skill points'), ('middle', 'After the Nether: the weapon and one more legendary, 18 points'), ('early', 'Before the Warden: diamond, a plain sword or bow, 4 points')):
        names = ['Warden'] if stage == 'early' else ['Warden', 'Ignis', 'Wither', 'Ender Dragon']
        main = 'Warden' if stage == 'early' else 'Ignis'
        rows = ['Warden'] if stage == 'early' else ['Ignis', 'Wither'] + ['Ender Dragon'] * (stage == 'late')
        print('\n### %s\n' % title)
        print('| Keystone | Damage a second: one boss / four mobs | Seconds to kill: %s / four %s | Health behind armour: blows / magic | Heals / loses a second | Clean blows in a row: %s |' % (
            ', '.join(names), MOBS[stage][0], ', '.join(rows)))
        print('|---|---|---|---|---|---|')
        for s in SETUPS:
            o = figures(s, stage)
            print('| **%s** | %.0f / %.0f | %s / %.1f | %.0f / %.0f | %.0f / %.0f | %s |' % (s['key'].replace('_', ' ').capitalize().replace('Conquerors', "Conqueror's"), o[main]['dps'], o['four']['dps'],
                  ', '.join('%.0f' % o[b]['kill'] for b in names), o['four']['kill'], o['against_blows'], o['against_magic'], o[main]['heals'], o[main]['takes'], ', '.join('%d' % o[b]['in_a_row'] if o[b]['in_a_row'] < 60 else 'over 60' for b in rows)))


def worth():
    """Each setup with and without its keystone, at the Dragon: seconds, damage and healing a second against Ignis and the Wither, blows of Ignis in a row, four elites."""
    print('%-19s %-21s %-21s %-19s %-15s %-15s' % ('late, with > without', 'Ignis + Wither, s', 'damage a second', 'healing a second', 'bears Ignis x', 'takes a second'))
    for s in SETUPS:
        both = [figures(s, 'late', k) for k in (None, 'none')]
        cells = [[o['Ignis']['kill'] + o['Wither']['kill'] for o in both], [o['Ignis']['dps'] for o in both], [o['Ignis']['heals'] for o in both],
                 [o['bears']['Ignis'] for o in both], [o['Ignis']['takes'] for o in both]]
        print('%-19s ' % s['key'] + ' '.join('%6.1f > %6.1f (%+3.0f%%)' % (a, b, 100 * (a / b - 1) if b else 0) for a, b in cells))


def for_the_server(keys=('cadence', 'arc', 'not_yet', 'pack_leader'), only=''):
    """What SetupChecks plays: four setups against bosses that stand still and bosses that strike back, and every setup taking clean blows in a row."""
    ids = {boss: numbers[0] for boss, numbers in BLOWS.items()}
    row = {'Warden': (0, 1, 0, 0.9), 'Ender Golem': (0, 1, 0, 2.0), 'Ender Guardian': (0, 1, 0.05, 2.0), 'Monstrosity': (0, 1, 0, 2.5), 'Ignis': (0, 1, 0.05, 2.5), 'Wither': (8, 0, 0, 1.0), 'Ender Dragon': (10, 0, 0, 1.5)}     # fixed damage, or times its Attack Damage; a share of your health; seconds
    plays = [('row', s, b, k) for s, b in [('middle', b) for b in ids if b != 'Ender Dragon'] + [('late', 'Ignis'), ('late', 'Wither'), ('late', 'Ender Dragon')] for k in KEYSTONES] + [
        ('kill', 'late', b, k) for b in ('Wither', 'Ender Dragon') for k in keys] + [('awake', s, b, k) for s, b in (('middle', 'Warden'), ('late', 'Ignis'), ('late', 'Wither')) for k in keys]
    if only == 'bow':       # the archers, alone and beside a fast sword, with the game's half second after a hit and without; and the best sword to hold them against
        plays = [('kill', 'late', b, 'cadence') for b in ('Ignis', 'Wither')] + [('bow', 'late', b, k) for b in ('Ignis', 'Wither') for k in ('starfall', 'deadeye')]
    fights = []
    for mode, stage, boss, key in [play for play in plays if only == 'bow' or play[0] in (only or play[0])]:
        setup = next(s for s in SETUPS if s['key'] == key)
        p = Player(setup, stage)
        fixed, times, share, gap = row[boss]
        fight = dict(name='%s, %s, %s, %s' % (mode, stage, boss, key), mode=mode, boss=ids[boss], damage=fixed, times=times, share=share, gap=gap, skull=boss == 'Wither', path=setup['path'],
                     keystone=key, wolves=setup.get('wolves', 0) if mode != 'row' else 0, minors=[r for r in sorted(p.runes) if r != key and r not in [k[0] for k in KIND_RUNES]], extra=p.extra,
                     mainhand='ascension_combat:' + setup['weapon'])
        if p.pair:
            fight['offhand'] = fight['mainhand']
        for slot, vanilla in (('helmet', 'head'), ('chest', 'chest'), ('legs', 'legs'), ('boots', 'feet')):
            mine = [x for x in p.worn if SLOT.get(x) == slot]
            fight[vanilla] = 'ascension_combat:' + mine[0] if mine else 'minecraft:netherite_' + {'chest': 'chestplate', 'legs': 'leggings'}.get(slot, slot)
        for x in p.worn:
            if x not in SLOT:
                fight['offhand'] = 'minecraft:shield' if x == 'shield' else 'ascension_combat:' + x
        if mode == 'bow':
            for weapon, blocks in ((fight['mainhand'], 12),) + ((('ascension_combat:galeforce', 12), ('minecraft:crossbow', 12), ('minecraft:crossbow', 2.5)) if key == 'deadeye' else ()):
                for friend in (0, 7):
                    for held in (True, False):
                        fights.append(dict(fight, mainhand=weapon, blocks=blocks, friend=friend, held=held, name='%s, %s from %s blocks, %s, %s' % (
                            boss, weapon.split(':')[1], blocks, 'beside a sword' if friend else 'alone', 'BEFORE' if held else 'NOW')))
            continue
        fights.append(fight)
    return fights


def main():
    if '--server' in sys.argv:
        with open(sys.argv[sys.argv.index('--server') + 1], 'w', encoding='utf-8') as f:
            json.dump(for_the_server(only=sys.argv[sys.argv.index('--only') + 1] if '--only' in sys.argv else ''), f, indent=1)
        return
    if '--one' in sys.argv:
        key, stage, boss = sys.argv[sys.argv.index('--one') + 1:][:3]
        hp, armor, mr, blow = BOSSES[boss]
        p = Player(next(s for s in SETUPS if s['key'] == key), stage)
        print({k: round(v, 1) for k, v in p.s.items()}, web(p.setup['web'], STAGES[stage]['points']))
        print(fight(p, [Foe(hp, armor, mr, True)], blow, True))
        return
    if '--blows' in sys.argv:
        blows_table()
        return
    if '--markdown' in sys.argv:
        markdown()
        return
    if '--worth' in sys.argv:
        worth()
        return
    if '--swap' in sys.argv:
        swap('middle')
        swap('late')
        return
    out = {stage: table(stage) for stage in STAGES}
    if '--json' in sys.argv:
        page = []
        for s in SETUPS:
            name, hands, only = SAYS[s['key']]
            page.append(dict(keystone=s['key'], name=name, hands=hands, only=only, path=s['path'], minors=s['minors'], second_path=s['second'][0], second_minors=s['second'][1:], world=s['world'],
                             shards=s['shards'], weapon=s['weapon'], pair=s.get('pair', False), worn=s['worn'], first_legendary=s['first'], wolves=s.get('wolves', 0),
                             figures={stage: json.loads(json.dumps(out[stage][s['key']]), parse_float=lambda x: round(float(x), 2)) for stage in STAGES}))
        with open(sys.argv[sys.argv.index('--json') + 1], 'w', encoding='utf-8', newline='\n') as f:
            json.dump(page, f, indent=1)


if __name__ == '__main__':
    main()
