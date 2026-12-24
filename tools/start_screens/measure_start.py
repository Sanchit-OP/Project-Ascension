"""How long the game takes to its title screen with our first window and screens, against NeoForge's window and Minecraft's.

    python tools/start_screens/measure_start.py [--rounds 4] [--host chunky] [--wait minutes]

Launches take turns, so that a warm disk or a busy machine helps neither. Time runs from starting java to the first tick with
the title screen free to press.
"""
import os
import re
import subprocess
import sys

from launch import ROOT
from prove_first_window import change_config

GAME = os.path.join(ROOT, 'run', 'client')
FML = os.path.join(GAME, 'config', 'fml.toml')
MARK = os.path.join(GAME, 'screenshots', 'start-measured.png')


def provider(name):
    text = open(FML, encoding='utf-8').read()
    with open(FML, 'w', encoding='utf-8') as f:
        f.write(re.sub(r'earlyWindowProvider = "\w+"', 'earlyWindowProvider = "%s"' % name, text))


def launch(ours, host, wait):
    provider('ascension' if ours else 'fmlearlywindow')
    change_config(ours)
    if os.path.isfile(MARK):
        os.remove(MARK)
    said = subprocess.run([sys.executable, os.path.join(ROOT, 'tools', 'start_screens', 'launch.py'), 'measure', '--limit', '240', '--host', host,
                           '--wait', wait, '--steps', 'title; shot measured; wait 5; quit'], capture_output=True, text=True).stdout
    began = float(re.search(r'started at ([\d.]+)', said).group(1))
    window = re.search(r"([\d.]+) s  windows: \['", said)
    return os.path.getmtime(MARK) - began, float(window.group(1))


def main():
    option = lambda name, default: sys.argv[sys.argv.index(name) + 1] if name in sys.argv else default
    host, wait = option('--host', 'startscreens'), option('--wait', '0')
    times = {True: [], False: []}
    try:
        launch(True, host, wait)                           # warms the disk, not counted
        for n in range(int(option('--rounds', '4'))):
            for ours in ((True, False) if n % 2 == 0 else (False, True)):
                title, window = launch(ours, host, wait)
                times[ours].append((title, window))
                print('%-10s title after %6.2f s, a window after %5.2f s' % ('ours' if ours else "NeoForge's", title, window), flush=True)
    finally:
        provider('ascension')
        change_config(True)
    middle = lambda values: sorted(values)[len(values) // 2] if len(values) % 2 else sum(sorted(values)[len(values) // 2 - 1:len(values) // 2 + 1]) / 2
    a, b = [[middle([t[i] for t in times[ours]]) for i in (0, 1)] for ours in (True, False)]
    print('MIDDLE VALUES on %s: ours %.2f s, NeoForge\'s %.2f s, difference %+.2f s; window %.2f s against %.2f s'
          % (host, a[0], b[0], a[0] - b[0], a[1], b[1]))


if __name__ == '__main__':
    main()
