"""Plays the smooth pages in a dev client, photographs them beside the old ones and times both (client/dev/PageChecks).
--old only names the library's pictures: they show whatever is built.

    python tools/smooth_screens/check.py runes|skills|sheet|library|block|times|items|sizes|portraits|broken|server ... [--old] [--pack] [--stay]
                                         [--wait minutes] [--limit seconds] [--jfr]

"server" starts a dedicated server without other mods, joins it and does everything as a player would, by clicks. --pack plays in the
whole pack (host chunky). --stay lets another script open the world, First Light's checks for one.
Prepare once: gradlew :modules:combat:prepareClientRun :modules:combat:prepareServerRun :modules:combat:createLaunchScripts
:modules:combat:classes -PnoDevMods (or :modules:compat:chunky:... without the switch, for --pack)
and copy a test world to run/client/saves/runes-test. Pictures land in run/client/screenshots/page-*.png, the log in
run/checks/pages.txt. Takes the machine's heavy-job lock, unless ASCENSION_HEAVY_JOB says a batch holds it already.
"""
import os
import re
import shutil
import subprocess
import sys
import time

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
GAME = os.path.join(ROOT, 'run', 'client')
LOCK = 'E:/code/Project-Ascension/run/heavy-job.lock'
JAVA = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin/java.exe'

VANGUARD = 'runes vanguard cadence blooded,giant_slayer bulwark plating,riposte vein_breaker'
OTHERS = ['runes reaver deadeye pounce,trophy_hunter aetherwright heavy_sky,quickening scholar',
          'runes aetherwright slow_burn attunement,gathering_charge bulwark plating,riposte cloudstep',
          'runes bulwark brace deep_roots,revitalize reaver vanish,overkill']
STORED = {'sharpness': 5, 'unbreaking': 3, 'mending': 1, 'looting': 3, 'sweeping_edge': 3, 'fire_aspect': 2, 'protection': 4, 'feather_falling': 4,
          'efficiency': 5, 'fortune': 3, 'silk_touch': 1, 'respiration': 3, 'smite': 4, 'power': 5}
SHELF = 'ascension_combat:enchantment_library{Library:{%s}}' % ','.join('"minecraft:%s":%d' % e for e in STORED.items())
# a stage high in the air: the library among Minecraft's own blocks
STAGE = ['cmd time set 6000', 'cmd gamerule doDaylightCycle false', 'cmd weather clear', 'cmd gamemode creative', 'cmd forceload add 0 0',
         'cmd tp @s 4 151 9 180 25', 'wait 60', 'cmd fill -6 147 -6 14 149 12 minecraft:stone_bricks', 'cmd fill -6 150 -6 14 162 12 minecraft:air',
         'cmd fill -1 150 0 9 153 0 minecraft:oak_planks', 'cmd setblock 1 150 1 minecraft:bookshelf', 'cmd setblock 2 150 1 minecraft:bookshelf',
         'cmd setblock 2 151 1 minecraft:lantern', 'cmd setblock 4 150 1 ' + SHELF, 'cmd setblock 6 150 1 minecraft:enchanting_table',
         'cmd setblock 7 150 1 minecraft:lectern', 'cmd setblock 5 150 3 ' + SHELF, 'cmd gamemode spectator', 'hud off']
VIEWS = [('near', '5.9 150.1 5.6 160 22'), ('row', '4.5 150.2 6.4 180 14'), ('above', '4.2 151.2 4.6 197 48')]
PORT = 25599
FULL = ['cmd give @s %s' % i for i in ('diamond_sword', 'book 12', 'enchanted_book', 'diamond_pickaxe', 'bow', 'stone 64', 'torch 64', 'bread 32', 'oak_log 64',
        'iron_ingot 40', 'gold_ingot 9', 'shield', 'water_bucket', 'ender_pearl 16', 'white_wool 3', 'crafting_table', 'chest 2', 'diamond_helmet')]
GRANTS = ['cmd advancement grant @s only ascension_combat:growth/' + boss for boss in ('warden', 'wither', 'ender_dragon')]
STEPS = {
    'block': ['size 1920 1080', 'gui 4', 'close'] + STAGE + [s for name, at in VIEWS for s in ('cmd tp @s ' + at, 'wait 30', 'shot block-@-' + name)]
             + ['cmd time set 18000', 'cmd tp @s 4.5 150.2 6.4 180 14', 'wait 30', 'shot block-@-night', 'cmd time set 6000',
                'cmd fill -6 150 -6 14 153 12 minecraft:bookshelf', 'cmd tp @s 4 158 22 180 35', 'wait 80', 'time 1596-bookshelves 100',
                'cmd fill -6 150 -6 14 153 12 ascension_combat:enchantment_library', 'wait 80', 'time 1596-libraries-@- 100', 'shot block-@-many',
                'cmd fill -6 150 -6 14 153 12 minecraft:air', 'hud on'],
    'library': ['size 1920 1080', 'gui 4', 'close'] + STAGE + ['cmd gamemode creative', 'cmd clear @s', 'cmd tp @s 4 150 3 180 10', 'cmd give @s diamond_sword',
                'cmd give @s book 12', 'cmd give @s enchanted_book', 'cmd xp set @s 30 levels', 'point 5 5', 'library 4 150 1', 'shot library-@-', 'pick minecraft:sharpness',
                'pick minecraft:unbreaking', 'pick minecraft:looting', 'slot 1 minecraft:book', 'shot library-@-picked', 'time library-@- 100', 'point 480 420', 'wait 4', 'shot library-@-over', 'point 948 536', 'wait 4',
                'shot library-@-tooltip', 'point 5 5', 'press', 'wait 6',
                'shot library-@-taken']
               + [s for w, h, g in ((1920, 1080, 3), (1920, 1080, 2), (1920, 1080, 1), (854, 480, 2), (640, 480, 2))
                  for s in ('size %d %d' % (w, h), 'gui %d' % g, 'wait 5', 'shot library-@-%dx%d-gui%d' % (w, h, g))] + ['close', 'point off', 'hud on'],
    'runes': ['size 1920 1080', 'gui 4', 'old runes', 'open runes', 'shot runes-old-new-player', 'new runes', 'open runes', 'shot runes-new-player',
              'close'] + GRANTS + ['wait 10', VANGUARD, 'old runes', 'open runes', 'shot runes-old', 'hover 130 104', 'wait 5', 'shot runes-old-card', 'new runes',
              'open runes', 'shot runes', 'hover 130 104', 'wait 5', 'shot runes-card', 'hover 37 87', 'wait 5', 'shot runes-card-minor',
              'hover 227 153', 'wait 5', 'shot runes-card-shard', 'hover off', 'click 98 159', 'wait 6', 'shot runes-changed',
              'click 175 35', 'wait 1', 'shot runes-turning', 'wait 8', 'shot runes-reaver-unsaved', 'click 330 11', 'close']
             + [s for o in OTHERS for s in ('close', o, 'open runes', 'shot runes-' + o.split()[1])]
             + ['close', VANGUARD, 'open runes']
             + [s for w, h, g in ((1920, 1080, 3), (1920, 1080, 2), (1920, 1080, 1), (1280, 720, 3), (854, 480, 2), (640, 480, 2), (700, 1000, 2))
                for s in ('size %d %d' % (w, h), 'gui %d' % g, 'open runes', 'shot runes-%dx%d-gui%d' % (w, h, g))] + ['close'],
    'skills': ['size 1920 1080', 'gui 4', 'new skills', 'open skills', 'shot skills-new-player']
              + GRANTS
              + ['shot skills-points']
              + ['click %d %d' % at for at in ((150, 136), (156, 121), (150, 106), (165, 91), (181, 75), (178, 121))]
              + ['shot skills-six-marked', 'click 372 9', 'wait 4', 'shot skills-taking', 'wait 20', 'click 196 60', 'click 175 137', 'wait 4', 'shot skills',
                 'hover 181 75', 'wait 5', 'shot skills-card', 'hover 135 35', 'wait 5', 'shot skills-card-locked', 'hover off', 'click 82 175', 'wait 2',
                 'shot skills-refused', 'old skills', 'open skills', 'click 196 60', 'click 175 137', 'shot skills-old', 'hover 181 75', 'wait 5',
                 'shot skills-old-card', 'new skills']
              + [s for w, h, g in ((1920, 1080, 3), (1920, 1080, 2), (1920, 1080, 1), (1280, 720, 3), (854, 480, 2), (640, 480, 2))
                 for s in ('size %d %d' % (w, h), 'gui %d' % g, 'open skills', 'shot skills-%dx%d-gui%d' % (w, h, g))] + ['close'],
    'sheet': ['size 1920 1080', 'gui 4', 'close', 'cmd gamemode survival', 'cmd item replace entity @s armor.chest with diamond_chestplate',
              'cmd item replace entity @s weapon.mainhand with diamond_sword', 'wait 10', 'old sheet', 'open sheet', 'shot sheet-old', 'time sheet-old 60',
              'new sheet', 'open sheet', 'wait 8', 'shot sheet', 'time sheet-new 60', 'point 900 460', 'wait 4', 'shot sheet-card', 'point off', 'close',
              'cmd gamemode creative'],
    # the pictures for compare.py: each page in use, the pointer out of the way
    'portraits': ['size 1920 1080', 'gui 4', 'close', 'point 5 5', 'cmd gamemode survival', 'cmd item replace entity @s armor.chest with diamond_chestplate',
                  'cmd item replace entity @s weapon.mainhand with diamond_sword'] + GRANTS + [VANGUARD, 'open runes', 'wait 8', 'shot portrait-runes', 'open skills']
                 + ['click %d %d' % at for at in ((150, 136), (156, 121), (150, 106), (165, 91), (181, 75), (178, 121))] + ['click 372 9', 'wait 30', 'shot portrait-skills',
                 'open sheet', 'wait 8', 'shot portrait-sheet', 'close', 'point off', 'cmd gamemode creative'],
    'broken': ['size 1920 1080', 'gui 4', 'close', VANGUARD, 'break', 'open runes', 'wait 5', 'shot broken-runes', 'open skills', 'wait 5', 'shot broken-skills',
               'open sheet', 'wait 5', 'shot broken-sheet', 'close', 'library 4 150 1', 'wait 5', 'shot broken-library', 'close'],
    # every page at every size once more, for a look at the letters
    'sizes': ['close', VANGUARD] + [s for w, h, g in ((1920, 1080, 4), (1920, 1080, 3), (1920, 1080, 2), (1920, 1080, 1), (854, 480, 2), (640, 480, 2))
              for s in ['size %d %d' % (w, h), 'gui %d' % g] + [t for p in ('runes', 'skills', 'sheet')
                                                              for t in ('open ' + p, 'wait 4', 'shot %s-%dx%d-gui%d' % (p, w, h, g))]] + ['close'],
    # what the items cost on the library's page: none, three, eighteen
    'items': ['size 1920 1080', 'gui 4', 'close'] + STAGE + ['cmd gamemode creative', 'cmd tp @s 4 150 3 180 10', 'cmd xp set @s 30 levels', 'point 5 5']
             + [s for name, fill in (('no', []), ('three', FULL[:3]), ('eighteen', FULL)) for s in ['close', 'cmd clear @s'] + fill
                + [t for which in ('old', 'new') for t in ('close', which + ' library', 'library 4 150 1', 'wait 20', 'time library-%s-%s-items 100' % (which, name))]]
             + ['close', 'point off', 'hud on'],
    # on a dedicated server, where a page is only right if the server says the same: everything by clicks, then opened again
    'server': ['size 1920 1080', 'gui 4'] + STAGE[:-2] + ['cmd gamemode survival', 'cmd tp @s 4 150 3 180 10', 'cmd clear @s', 'cmd give @s diamond_sword',
               'cmd give @s book 3', 'cmd give @s enchanted_book[stored_enchantments={levels:{"minecraft:frost_walker":2}}]',
               'cmd give @s ascension_combat:rune_chalk 2', 'cmd xp set @s 60 levels'] + GRANTS + ['cmd advancement grant @s only ascension_combat:growth/discovery/ancient_city',
               'wait 40', 'open runes', 'shot server-runes-new']
              + ['click %d %d' % at for at in ((21, 35), (130, 103), (37, 87), (159, 157), (369, 61), (220, 99), (276, 53), (227, 153), (291, 153), (338, 153))]
              + ['wait 4', 'shot server-runes-marked', 'click 367 10', 'wait 30', 'close', 'open runes', 'shot server-runes-saved', 'cmd ascension runes show',
                 'click 98 159', 'wait 4', 'shot server-runes-swap', 'click 367 10', 'wait 30', 'shot server-runes-swapped', 'close', 'cmd ascension runes show',
                 'open skills', 'shot server-skills-new'] + ['click %d %d' % at for at in ((150, 136), (156, 121), (150, 106), (165, 91), (181, 75))]
              + ['wait 4', 'shot server-skills-marked', 'click 372 9', 'wait 30', 'close', 'open skills', 'wait 5', 'shot server-skills-taken', 'close', 'cmd ascension growth',
                 'library 4 150 1', 'shot server-library', 'sort minecraft:enchanted_book', 'wait 8', 'shot server-library-fed', 'pick minecraft:sharpness',
                 'pick minecraft:unbreaking', 'sort minecraft:book', 'wait 8', 'shot server-library-picked', 'press', 'wait 12', 'shot server-library-taken', 'close',
                 'cmd item replace entity @s armor.chest with diamond_chestplate', 'open sheet', 'wait 5', 'shot server-sheet', 'close', 'cmd ascension stats'],
    'times': ['size 1920 1080', 'gui 4'] + GRANTS + ['wait 10', VANGUARD, 'close', 'time nothing-open 100']
             + [s for _ in range(2) for s in ('old runes', 'open runes', 'wait 20', 'time runes-old 100', 'new runes', 'open runes', 'wait 20',
                                              'time runes-new 100', 'hover 130 104', 'time runes-new-with-card 60', 'old runes', 'open runes',
                                              'hover 130 104', 'time runes-old-with-card 60', 'new runes',
                                              'old skills', 'open skills', 'wait 20', 'time skills-old 100', 'new skills', 'open skills', 'wait 20',
                                              'time skills-new 100')] + ['close'],
}


def start(which, host, *more):
    built = os.path.join(ROOT, host, 'build', 'moddev')
    with open(os.path.join(built, 'run%s.cmd' % which.capitalize())) as f:
        folders = re.search(r'-Dfml\.modFolders=(\S+)', f.read()).group(0).replace('%%%%', '%%')
    os.makedirs(os.path.join(ROOT, 'run', 'checks'), exist_ok=True)
    path = os.path.join(ROOT, 'run', 'checks', 'pages.txt' if which == 'client' else 'pages-server.txt')
    with open(path, 'wb') as log:
        return path, subprocess.Popen([JAVA, *more, '@' + os.path.join(built, which + 'RunClasspath.txt'), '@' + os.path.join(built, which + 'RunVmArgs.txt'),
                                       folders, 'net.neoforged.devlaunch.Main', '@' + os.path.join(built, which + 'RunProgramArgs.txt')],
                                      cwd=os.path.join(ROOT, 'run', which), stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT)


def start_server(host):
    """A flat world of its own, for the Dev player only, on a port no other check uses. Mojang's licence was accepted by Sanchit in that file."""
    folder = os.path.join(ROOT, 'run', 'server')
    for name in ('eula.txt', 'ops.json'):
        shutil.copyfile('E:/code/Project-Ascension/run/server/' + name, os.path.join(folder, name))
    with open(os.path.join(folder, 'server.properties'), 'w') as f:
        f.write('online-mode=false\nserver-ip=127.0.0.1\nserver-port=%d\nlevel-name=pages-check\nlevel-type=minecraft\\:flat\nspawn-protection=0\n'
                'view-distance=6\nspawn-monsters=false\n' % PORT)
    path, server = start('server', host, '-Xmx2G')
    for _ in range(240):
        with open(path, encoding='utf-8', errors='replace') as f:
            if 'Done (' in f.read():
                return path, server
        if server.poll() is not None:
            break
        time.sleep(0.5)
    server.kill()
    sys.exit('The server did not start: ' + path)


def main():
    option = lambda name, default: int(sys.argv[sys.argv.index(name) + 1]) if name in sys.argv else default
    host = 'modules/compat/chunky' if '--pack' in sys.argv else 'modules/combat'
    served = 'server' in sys.argv
    steps = [s.replace('@-', ('old' if '--old' in sys.argv else 'new') + '-') if s.startswith(('shot', 'time')) else s
             for name in sys.argv[1:] if name in STEPS for s in STEPS[name]] + ['quit']
    steps = (['join 127.0.0.1:%d' % PORT] if served else ['stay', 'wait 400'] if '--stay' in sys.argv else []) + steps
    until, mine, logs, server = time.time() + option('--wait', 0) * 60, 'ASCENSION_HEAVY_JOB' not in os.environ, [], None
    while mine:
        try:
            os.mkdir(LOCK)
            break
        except FileExistsError:
            if time.time() > until:
                sys.exit('The machine is busy.')
            time.sleep(3)
    try:
        if mine:
            with open(os.path.join(LOCK, 'owner'), 'w') as f:
                f.write('hd-screens (tools/smooth_screens/check.py)\n')
        if served:
            path, server = start_server(host)
            logs.append(path)
        with open(os.path.join(GAME, 'page-checks.txt'), 'w') as f:
            f.write('\n'.join(steps) + '\n')
        path, game = start('client', host, *(['-XX:StartFlightRecording=filename=pages.jfr,settings=profile'] if '--jfr' in sys.argv else []))
        logs.append(path)
        try:
            game.wait(option('--limit', 300))
        except subprocess.TimeoutExpired:
            game.kill()
            game.wait()
            print('STOPPED: it did not finish by itself')
        print('ended with code %s' % game.returncode)
    finally:
        if server is not None:
            try:
                server.communicate(b'stop\n', 60)
            except subprocess.TimeoutExpired:
                server.kill()
            print('server ended with code %s' % server.returncode)
        if mine:
            os.remove(os.path.join(LOCK, 'owner'))
            os.rmdir(LOCK)
    for path in logs:
        print(os.path.basename(path))
        with open(path, encoding='utf-8', errors='replace') as f:
            for line in f:
                if re.search(r'\[page-checks\]|\[CHAT\]|smooth .* page failed|/ERROR\]|/FATAL\]|Crash report|^Caused by', line) and 'ChunkSerializer' not in line:
                    print('  ' + line.rstrip()[:300])


if __name__ == '__main__':
    main()
