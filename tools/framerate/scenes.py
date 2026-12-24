"""Writes the script FramerateCheck plays: the same scenes for plain Minecraft and for the pack.

    python tools/framerate/scenes.py <all|shared|pack|near|name,name...> [--passes 2] [--seconds 20] [--make] [--warm] [--shots] [--before "line; line"]

Both games open the same save, `bench`, made by plain Minecraft from one seed, so the ground, the village and its people are the same
blocks. "shared" scenes exist in both; "pack" scenes (a Create workshop, a flying ship, the Moon, the pack's own open Nether) only in the
pack, "near" is one look at each planet from close by. --warm visits every place once before measuring, so chunks (and Distant Horizons' far view) are built and not being built.
"""
import argparse
import math

SEED = 20261224
# The nearest to 0 0, found by the game that makes the world and kept in the save: "{woods}" in a command becomes its x 0 z.
PLACES = ['place woods minecraft:overworld biome minecraft:dark_forest', 'place village minecraft:overworld structure minecraft:village',
          'place plains minecraft:overworld biome minecraft:plains']
RULES = ['cmd gamerule %s false' % r for r in ('doDaylightCycle', 'doWeatherCycle', 'doMobSpawning', 'doPatrolSpawning', 'doTraderSpawning', 'doInsomnia',
                                              'doMobLoot', 'sendCommandFeedback')]
NETHER = '20 70 20'
NETHER_OPEN = '4000 90 4000'             # ground only the pack ever makes: its own open Nether
SHIP = (600, 220, -600)                      # flight-checks.txt in the game folder builds the starter ship here (lab=true)
SPACE = '-10945 150 28900'                   # beside the belt, looking at it
PLANETS = {'earth': (0, 0, 572), 'moon': (4000, 0, 380), 'nether': (10324, 14745, 508)}     # x, z, and how far off a ship is just before it comes down


def on_ground(dim, spot):
    return ['cmd execute in %s positioned %s run tp @s ~ 200 ~ 0 0' % (dim, spot), 'wait 60',    # under every sky: above it our mods carry a player to space
            'cmd execute in %s positioned %s positioned over motion_blocking_no_leaves run tp @s ~0.5 ~0.1 ~0.5 0 0' % (dim, spot)]


def day():
    return ['cmd time set 6000', 'cmd weather clear 1000000']


SAFE = ['cmd effect give @s minecraft:resistance infinite 4 true', 'cmd effect give @s minecraft:saturation infinite 4 true']



def forest():
    return ['cmd gamemode spectator', *on_ground('minecraft:overworld', '{woods}'), *day(), 'cmd gamemode survival', *SAFE]


def village():
    return ['cmd gamemode spectator', *on_ground('minecraft:overworld', '{village}'), *day(), 'cmd gamemode survival', *SAFE]


def nether():
    return ['cmd gamemode spectator', 'cmd execute in minecraft:the_nether run tp @s %s 0 0' % NETHER, 'wait 40']


def nether_open():
    return ['cmd gamemode spectator', 'cmd execute in minecraft:the_nether run tp @s %s 0 0' % NETHER_OPEN, 'wait 40']


def end():
    return ['cmd gamemode spectator', *on_ground('minecraft:the_end', '45 0 45'), 'cmd kill @e[type=minecraft:ender_dragon]', 'cmd gamemode survival', *SAFE]


def moon():
    return ['cmd gamemode spectator', *on_ground('ascension_worlds:moon', '100 0 100'), 'cmd gamemode creative']


def space():
    """Beside the belt, the most our own drawing ever does at once."""
    return ['cmd gamemode spectator', 'cmd execute in ascension_worlds:space run tp @s %s 0 0' % SPACE, 'wait 60']


def planet(name):
    """Straight at one planet from as near as a ship gets, camera still: the same picture every time, so two builds can be compared dot by dot."""
    x, z, far = PLANETS[name]
    return ['cmd gamemode spectator', *day(), 'cmd execute in ascension_worlds:space run tp @s %d 20 %d 90 0' % (x + far, z), 'wait 60']


def fight():
    """By day, so it can be seen: husks do not burn. They stand all round the player from the start."""
    lines = ['cmd gamemode spectator', *on_ground('minecraft:overworld', '{plains}'), *day(), 'cmd gamemode survival', *SAFE,
             'cmd kill @e[type=!minecraft:player,distance=..60]']
    for i in range(40):
        turn, far = 2 * math.pi * i / 40, 4 + i % 4 * 2
        lines.append('cmd execute at @s positioned ~%.1f 0 ~%.1f positioned over motion_blocking_no_leaves run summon minecraft:%s ~ ~ ~ {PersistenceRequired:1b}'
                     % (far * math.cos(turn), far * math.sin(turn), 'pillager' if i % 4 == 3 else 'husk'))
    return lines


HIT = 'every 5 execute as @e[type=minecraft:husk,distance=..24,sort=random,limit=2] run damage @s 1 minecraft:player_attack by @p'


def workshop():
    """About 300 turning parts in the air over the plains: motors driving shafts, cogwheels, flywheels, fans, drills, saws and presses."""
    at = 'cmd execute in minecraft:overworld positioned {plains} positioned ~200 150 ~ run '
    lines = ['cmd gamemode spectator', at + 'tp @s ~10 ~3 ~12 0 0', 'wait 60', *day(), at + 'fill ~-2 ~-1 ~-2 ~22 ~-1 ~30 minecraft:smooth_stone']
    rows = ['create:shaft[axis=x]', 'create:cogwheel[axis=x]', 'create:large_cogwheel[axis=x]', 'create:flywheel[axis=x]',
            'create:shaft[axis=x]', 'create:cogwheel[axis=x]', 'create:large_cogwheel[axis=x]', 'create:shaft[axis=x]', 'create:cogwheel[axis=x]']
    ends = ['create:encased_fan[facing=east]', 'create:mechanical_drill[facing=east]', 'create:mechanical_saw[facing=east]']
    for n, block in enumerate(rows):
        z = n * 3
        lines += [at + 'setblock ~ ~1 ~%d create:creative_motor[facing=east]' % z,
                  at + 'fill ~1 ~1 ~%d ~18 ~1 ~%d %s' % (z, z, block),
                  at + 'setblock ~19 ~1 ~%d %s' % (z, ends[n % 3]),
                  at + 'fill ~4 ~4 ~%d ~14 ~4 ~%d create:mechanical_press[facing=south]' % (z, z),
                  at + 'setblock ~3 ~4 ~%d create:creative_motor[facing=east]' % z,
                  at + 'fill ~4 ~ ~%d ~14 ~ ~%d create:depot' % (z + 1, z + 1)]
    return lines + [at + 'tp @s ~9 ~2 ~13 0 0']


def ship():
    x, y, z = SHIP
    return ['cmd gamemode creative', 'cmd execute in minecraft:overworld run tp @s %.1f %d %.1f 0 0' % (x + 10.5, y + 9, z + 9.5), 'wait 40', *day()]


SCENES = {'forest': (forest, 'shared'), 'village': (village, 'shared'), 'nether': (nether, 'shared'), 'end': (end, 'shared'), 'fight': (fight, 'shared'),
          'workshop': (workshop, 'pack'), 'moon': (moon, 'pack'), 'space': (space, 'pack'), 'nether_open': (nether_open, 'pack'), 'ship': (ship, 'pack'),
          **{'near_' + n: (lambda n=n: planet(n), 'near') for n in PLANETS}}


WINDOWS = {'shown': [], 'hidden': ['shown off'], 'small': ['window 1600 900'], 'vsync': ['vsync on']}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('which')
    p.add_argument('--passes', type=int, default=2)
    p.add_argument('--seconds', type=float, default=20)
    p.add_argument('--warm', action='store_true')
    p.add_argument('--shots', action='store_true')
    p.add_argument('--before', default='')
    p.add_argument('--no-quit', action='store_true')
    p.add_argument('--profile', type=float, default=0, help='one more round of this many seconds a scene after a line MARK PROFILE, for a recording')
    p.add_argument('--windows', default='', help='instead of --passes, one round for each of: shown, hidden, small, vsync, comma between; the scenes get that name added')
    p.add_argument('--distances', default='', help='instead of --passes, one round for each render distance, e.g. 12,16,8; the scenes get _r12 and so on added')
    p.add_argument('--loading', action='store_true', help='first of all one round straight after opening the world, while Distant Horizons is still at work; the scenes get _loading added')
    p.add_argument('--dhquiet', type=int, default=0, help='before each reading but those of --loading, wait until Distant Horizons has finished, so many seconds at most')
    p.add_argument('--make', action='store_true', help='make the save first (plain Minecraft only, once)')
    a = p.parse_args()
    names = [n for n, (_, kind) in SCENES.items() if a.which == 'all' or {kind, n} & set(a.which.split(','))]
    out = ['window 1920 1080', 'create bench %d' % SEED if a.make else 'open bench', 'wait 60', *RULES, *PLACES, *[x.strip() for x in a.before.split(';') if x.strip()], 'report']
    if a.warm:
        for n in names:
            if n != 'ship':
                out += [*SCENES[n][0](), 'wait 40', 'settle', 'wait 100']
    def round_of(seconds, shots, tag='', quiet=a.dhquiet):
        for n in names:
            out.extend([*SCENES[n][0](), 'wait 60', 'settle', *(['dhquiet %d' % quiet] if quiet else []), 'wait 60'])
            if shots:
                out.append('shot fr-' + n)
            if n == 'ship':
                out.extend(['cmd ascension lab lever 0 9', 'cmd ascension lab lever 1 6', 'wait 40', 'ask ascension lab status', 'still ship %g' % seconds,
                            'ask ascension lab status', *(['shot fr-ship-after'] if shots else []),
                            'cmd ascension lab lever 1 0', 'cmd ascension lab lever 0 0'])
            elif n.startswith('near_'):
                out.append('still %s %g' % (n, seconds))
            else:
                out.append('scene %s%s %g 5 %s' % (n, tag, seconds, HIT if n == 'fight' else ''))
            if n == 'fight':
                if shots:
                    out.append('shot fr-fight-after')
                out.append('cmd kill @e[type=!minecraft:player,distance=..80]')

    for how in filter(None, a.windows.split(',')):
        out += ['mark WINDOW ' + how, *WINDOWS[how], 'wait 40']
        round_of(a.seconds, False, '_' + how)
        out += ['vsync off', 'shown on', 'window 1920 1080']
    if a.loading:
        round_of(a.seconds, False, '_loading', 0)
    for far in filter(None, a.distances.split(',')):
        out += ['render ' + far, 'wait 100']
        round_of(a.seconds, False, '_r' + far)
    for i in range(0 if a.windows or a.distances else a.passes):
        round_of(a.seconds, a.shots and i == 0)
    if a.profile:
        out.extend(['mark PROFILE', 'wait 60'])
        round_of(a.profile, False)
    print('\n'.join(out + ([] if a.no_quit else ['quit'])))


if __name__ == '__main__':
    main()
