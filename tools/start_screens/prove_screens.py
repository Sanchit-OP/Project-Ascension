"""Plays our screens in a real client and checks them (launch.py, StartScreenChecks).

    python tools/start_screens/prove_screens.py [run ...] [--wait minutes] [--host chunky]

Runs: make-world (creates the save the others need), title, worlds, pause, keyboard, switch, fail; pack-title and pack-pause only when named.
Pictures land in run/client/screenshots/start-*.png, logs in run/checks/screens-<run>/. Every widget must be whole and on
the screen and no two may cover each other, at each window size and GUI scale.
"""
import gzip
import os
import re
import shutil
import struct
import subprocess
import sys
import time

from launch import ROOT

GAME = os.path.join(ROOT, 'run', 'client')
SAVES = os.path.join(GAME, 'saves')
BASE = 'New World'                                       # what Minecraft calls the first one; made by make-world
#            window       GUI scales (Minecraft lowers one that does not fit)
WINDOWS = [((1920, 1080), (1, 2, 3, 4)), ((1280, 720), (1, 2, 3)), ((854, 480), (1, 2)), ((640, 480), (2,)), ((700, 1000), (2,))]
PLACES = [('The Long Way Up', 'ascension_worlds:moon', 0), ('Riverside', 'minecraft:overworld', 1),
          ('Two Friends, One Ship', 'minecraft:the_nether', 4), ('The Last Lamp', 'minecraft:the_end', 40),
          ('Half Way There', 'ascension_worlds:space', 9), ('Somewhere Else', 'other_mod:deep_dark', 12)]


def sizes(name, settle=6):
    steps = []
    for (w, h), scales in WINDOWS:
        steps += ['size %d %d' % (w, h), 'wait %d' % settle]
        for scale in scales:
            steps += ['gui %d' % scale, 'wait %d' % settle, 'inside', 'shot %s-%dx%d-gui%d' % (name, w, h, scale)]
    return steps + ['size 1920 1080', 'wait 6', 'gui 0', 'wait 6']


TITLE = ['title', 'shot title-first-frame', 'wait 25', 'shot title-sunrise', 'wait 60']
RUNS = {
    'make-world': TITLE[:1] + ['wait 60', 'click Singleplayer', 'until CreateWorldScreen', 'wait 20', 'shot create',
                               'click Create New World', 'inworld', 'wait 60', 'key escape', 'wait 20', 'screen', 'inside', 'list',
                               'shot pause-first', 'click Save and Quit', 'title', 'wait 40', 'shot title-after-world', 'quit'],
    'title': TITLE + ['screen', 'list'] + sizes('title') + ['click Options', 'wait 30', 'shot options', 'inside', 'key escape',
                                                          'wait 20', 'click Multiplayer', 'wait 30', 'screen', 'shot multiplayer',
                                                          'key escape', 'wait 10', 'screen', 'click Mods', 'wait 30', 'screen',
                                                          'shot mods', 'key escape', 'wait 10', 'click Copyright', 'wait 20', 'screen', 'quit'],
    'worlds': TITLE[:1] + ['wait 60', 'click Singleplayer', 'wait 5', 'shot worlds-tilting', 'wait 30', 'screen', 'list'] + sizes('worlds')
              + ['key down', 'wait 5', 'shot worlds-second-turning', 'wait 20', 'shot worlds-second', 'key down', 'wait 25', 'shot worlds-third',
                 'key down', 'wait 25', 'shot worlds-fourth', 'click Edit', 'wait 20', 'screen', 'key escape', 'wait 10', 'screen',
                 'click Delete', 'wait 20', 'screen', 'shot delete-asks', 'click Cancel', 'wait 10', 'screen', 'click Re-Create', 'wait 30',
                 'screen', 'key escape', 'wait 10', 'screen', 'click Back', 'wait 10', 'screen', 'quit'],
    'pause': TITLE[:1] + ['wait 60', 'world ' + BASE, 'inworld', 'wait 60', 'key escape', 'wait 20', 'screen', 'list'] + sizes('pause')
             + ['click Advancements', 'wait 10', 'screen', 'key escape', 'wait 10', 'screen', 'click Options', 'wait 10', 'screen',
                'key escape', 'wait 10', 'screen', 'click Back to Game', 'wait 10', 'screen', 'key escape', 'wait 10',
                'click Save and Quit', 'title', 'wait 20', 'quit'],
    'keyboard': TITLE[:1] + ['wait 60'] + ['key tab', 'wait 2', 'focus'] * 12 + ['shot title-focus', 'click Singleplayer', 'wait 30']
                + ['focus'] + ['key tab', 'wait 2', 'focus'] * 9 + ['shot worlds-focus', 'key escape', 'wait 10', 'screen',
                                                                   'world ' + BASE, 'inworld', 'wait 40', 'key escape', 'wait 10']
                + ['key tab', 'wait 2', 'focus'] * 11 + ['shot pause-focus', 'quit'],
    # with the whole pack (--host chunky): other mods' buttons, in a save of its own
    'pack-title': TITLE + ['screen', 'list'] + sizes('pack-title') + ['quit'],
    'pack-pause': TITLE[:1] + ['world Riverside', 'inworld', 'wait 60', 'shot pack-world', 'wait 5', 'key escape', 'wait 20', 'screen', 'list'] + sizes('pack-pause') + ['quit'],
    'switch': TITLE[:1] + ['wait 60', 'click Options', 'wait 10', 'click Start screens', 'wait 5', 'key escape', 'wait 20', 'screen',
                           'shot switch-off', 'click Singleplayer', 'wait 10', 'screen', 'key escape', 'wait 10', 'click Options', 'wait 10',
                           'click Start screens', 'wait 5', 'key escape', 'wait 20', 'screen', 'quit'],
    # one of ours fails while it is open: Minecraft's own must stand there at once
    'fail': TITLE[:1] + ['wait 60', 'screen', 'fail', 'wait 10', 'screen', 'click Singleplayer', 'wait 10', 'screen', 'quit'],
}


def text(s):
    b = s.encode()
    return struct.pack('>H', len(b)) + b


def make_saves():
    """Copies of the check world, left in other places on other days."""
    for name, place, days in PLACES:
        folder = os.path.join(SAVES, name.replace(',', ''))
        if os.path.isdir(folder):
            shutil.rmtree(folder)                          # ours: made here, by this name, in the dev run's folder
        shutil.copytree(os.path.join(SAVES, BASE), folder, ignore=shutil.ignore_patterns('region', 'entities', 'poi', 'session.lock', 'icon.png'))
        path = os.path.join(folder, 'level.dat')
        data = gzip.open(path).read()
        data, one = re.subn(rb'\x08' + re.escape(text('Dimension') + text('minecraft:overworld')),
                            lambda _: b'\x08' + text('Dimension') + text(place), data)
        data, two = re.subn(rb'\x08' + re.escape(text('LevelName') + text(BASE)), lambda _: b'\x08' + text('LevelName') + text(name), data)
        when = int((time.time() - days * 86400) * 1000)
        data, three = re.subn(rb'\x04' + re.escape(text('LastPlayed')) + rb'.{8}',
                              lambda _: b'\x04' + text('LastPlayed') + struct.pack('>q', when), data, flags=re.S)
        assert one and two and three, (name, one, two, three)
        with gzip.open(path, 'wb') as f:
            f.write(data)


def main():
    option = lambda name, default: sys.argv[sys.argv.index(name) + 1] if name in sys.argv else default
    wanted = [x for x in sys.argv[1:] if x in RUNS] or [x for x in RUNS if not x.startswith('pack')]
    bad = 0
    if os.path.isdir(os.path.join(SAVES, BASE)) and len(wanted) > 1 and 'make-world' in wanted:
        wanted.remove('make-world')
    for run in wanted:
        if run == 'worlds':
            make_saves()
        command = [sys.executable, os.path.join(ROOT, 'tools', 'start_screens', 'launch.py'), 'screens-' + run, '--limit', option('--limit', '240'),
                   '--wait', option('--wait', '0'), '--host', option('--host', 'startscreens'), '--steps', '; '.join(RUNS[run])]
        said = subprocess.run(command, capture_output=True, text=True, encoding='utf-8', errors='replace').stdout
        lines = [x for x in said.splitlines() if '[start-screens]' in x or 'AscensionStartScreens' in x or 'ended with' in x or 'STOPPED' in x]
        faults = [x for x in lines if 'FAIL' in x or '/ERROR]' in x and run != 'fail' or 'STOPPED' in x or 'ended with' in x and 'ended with code 0' not in x]
        bad += bool(faults) or not lines
        print('%s %s' % ('FAIL' if faults or not lines else 'PASS', run), flush=True)
        for line in lines or said.splitlines()[-15:]:
            print('   ' + re.sub(r'^.*?\[(AscensionStartScreens|start-screens)[^\]]*\]:?\s*(\[start-screens\])?', '', line)[:200], flush=True)
    print('RESULT: %d runs, %d failures' % (len(wanted), bad))
    return bad


if __name__ == '__main__':
    sys.exit(1 if main() else 0)
