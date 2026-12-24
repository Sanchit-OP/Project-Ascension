"""Breaks our first loading window on purpose, in every place it can break, and checks that the game still starts.

    python tools/start_screens/prove_first_window.py [case ...] [--wait minutes]

Each case is one launch of the dev client (tools/start_screens/launch.py, prepared as described in
docs/technical/start-screens.md section 9). A case passes when the title screen was reached and the log shows the window
that was meant to take over. Logs and pictures stay in run/checks/first-window-<case>/.
"""
import os
import re
import subprocess
import sys
import time

from launch import ROOT

GAME = os.path.join(ROOT, 'run', 'client')
NOTE = os.path.join(GAME, 'local', 'ascension', 'first-window-opening.txt')
CONFIG = os.path.join(GAME, 'config', 'ascension_startscreens-client.toml')
MODS = os.path.join(GAME, 'mods')
OURS, NEOFORGES = 'Our loading window is open', 'Trying GL version'
PLAIN = 'Failed to find ImmediateWindowProvider'
BREAK = '-Dascension.firstwindow.break='

# case: (JVM argument, lines the log must have, lines it must not have)
CASES = {
    'works': (None, [OURS, 'Minecraft takes the window'], [NEOFORGES]),
    'error-at-start': (BREAK + 'start', ['failed while starting', NEOFORGES], [OURS]),
    'error-in-first-frame': (BREAK + 'shader', [OURS, "NeoForge's takes over", NEOFORGES], []),
    'error-while-drawing': (BREAK + 'draw', [OURS, "NeoForge's takes over", NEOFORGES], []),
    'error-at-hand-over': (BREAK + 'handover', [OURS, 'while handing the window', NEOFORGES], []),
    'error-after-hand-over': (BREAK + 'late', [OURS, "Minecraft's own loading screen shows the rest"], [NEOFORGES]),
    'error-in-overlay': (BREAK + 'overlay', [OURS, "Minecraft's own loading screen shows the rest"], [NEOFORGES]),
    'crash-1-dies': (BREAK + 'kill', [], []),
    'crash-2-stands-aside': (None, ['Not opening our loading window: the last launch ended', NEOFORGES], [OURS]),
    'crash-3-tries-again': (None, [OURS], [NEOFORGES]),
    'switched-off': (None, ['switched off by the player', NEOFORGES], [OURS]),
    'jar-missing': (None, [PLAIN], [OURS, NEOFORGES]),
}


def change_config(on):
    lines = open(CONFIG, encoding='utf-8').read().splitlines() if os.path.isfile(CONFIG) else []
    lines = [x for x in lines if not x.startswith('ourScreens')] + ['ourScreens = ' + ('true' if on else 'false')]
    os.makedirs(os.path.dirname(CONFIG), exist_ok=True)
    with open(CONFIG, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')


def main():
    wait = sys.argv[sys.argv.index('--wait') + 1] if '--wait' in sys.argv else '0'
    wanted = [x for x in sys.argv[1:] if x in CASES] or list(CASES)
    jar = next(x for x in os.listdir(MODS) if x.startswith('ascension_firstwindow'))
    bad = 0
    for case in wanted:
        argument, present, absent = CASES[case]
        if not case.startswith('crash-') and os.path.isfile(NOTE):
            os.remove(NOTE)
        change_config(case != 'switched-off')
        if case == 'jar-missing':
            os.replace(os.path.join(MODS, jar), os.path.join(GAME, jar + '.aside'))
        try:
            begin = time.time()
            command = [sys.executable, os.path.join(ROOT, 'tools', 'start_screens', 'launch.py'), 'first-window-' + case,
                       '--every', '1', '--wait', wait, '--limit', '100']
            said = subprocess.run(command + (['--jvm', argument] if argument else []), capture_output=True, text=True)
        finally:
            if case == 'jar-missing':
                os.replace(os.path.join(GAME, jar + '.aside'), os.path.join(MODS, jar))
            change_config(True)
        path = os.path.join(ROOT, 'run', 'checks', 'first-window-' + case, 'log.txt')
        log = open(path, encoding='utf-8', errors='replace').read() if os.path.isfile(path) else ''
        faults = ['no line "%s"' % x for x in present if x not in log] + ['unwanted line "%s"' % x for x in absent if x in log]
        started = '[start-screens] screen TitleScreen' in log or '[start-screens] screen FirstLight' in log
        if started == (case == 'crash-1-dies'):
            faults.append('the title screen was%s reached' % ('' if started else ' not'))
        bad += bool(faults)
        print('%s %-22s %5.1f s  %s' % ('FAIL' if faults else 'PASS', case, time.time() - begin, '; '.join(faults)), flush=True)
        for line in log.splitlines():
            if re.search(r'AscensionFirstWindow|EARLYDISPLAY.*(Trying|Requested)|ImmediateWindowProvider', line):
                print('       ' + line.strip()[:210], flush=True)
        if not log:
            print(said.stdout[-800:] + said.stderr[-800:], flush=True)
    print('RESULT: %d cases, %d failures' % (len(wanted), bad))
    return bad


if __name__ == '__main__':
    sys.exit(1 if main() else 0)
