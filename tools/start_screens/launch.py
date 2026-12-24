"""Starts the dev client for the start-screen checks and records what a player would see (Windows only).

    python tools/start_screens/launch.py <name> [--steps "title; shot title; quit"] [--jvm -Dx=y ...] [--every 0.5]
                                         [--host startscreens|chunky] [--limit 120] [--behind] [--args --width 1280 ...]

Prepare it once with Gradle (see docs/technical/start-screens.md section 9). Takes the machine's heavy-job lock, writes
run/checks/<name>/log.txt and pictures of the game's own window (nothing else on the screen), and prints when things
happened. It only ever stops the process it started.
"""
import argparse
import ctypes
import ctypes.wintypes as w
import os
import re
import subprocess
import sys
import time

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
LOCK = 'E:/code/Project-Ascension/run/heavy-job.lock'
HELD = 'ASCENSION_HEAVY_JOB'
JAVA = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin/java.exe'
HOSTS = {'startscreens': 'modules/startscreens', 'chunky': 'modules/compat/chunky'}

user32, gdi32 = ctypes.windll.user32, ctypes.windll.gdi32
user32.SetProcessDPIAware()
for f in ('GetWindowDC', 'CreateCompatibleDC', 'CreateCompatibleBitmap', 'SelectObject', 'GetForegroundWindow'):
    getattr(user32 if f in ('GetWindowDC', 'GetForegroundWindow') else gdi32, f).restype = ctypes.c_void_p


def windows_of(pid):
    found = []

    def each(hwnd, _):
        owner = w.DWORD()
        user32.GetWindowThreadProcessId(hwnd, ctypes.byref(owner))
        if owner.value == pid and user32.IsWindowVisible(hwnd):
            r = w.RECT()
            user32.GetClientRect(hwnd, ctypes.byref(r))
            if r.right > 200 and r.bottom > 100:
                title = ctypes.create_unicode_buffer(200)
                user32.GetWindowTextW(hwnd, title, 200)
                found.append((hwnd, title.value, r.right, r.bottom))
        return True
    user32.EnumWindows(ctypes.WINFUNCTYPE(ctypes.c_bool, w.HWND, w.LPARAM)(each), 0)
    return found


def picture(hwnd, wide, high):
    """The window's own content, even when another window covers it."""
    dc = ctypes.c_void_p(user32.GetWindowDC(hwnd))
    mem = ctypes.c_void_p(gdi32.CreateCompatibleDC(dc))
    bmp = ctypes.c_void_p(gdi32.CreateCompatibleBitmap(dc, wide, high))
    gdi32.SelectObject(mem, bmp)
    user32.PrintWindow(hwnd, mem, 3)                       # client area only, with what the graphics card drew
    head = (ctypes.c_uint32 * 10)(40, wide, (1 << 32) - high, 1 | 32 << 16, 0, 0, 0, 0, 0, 0)
    data = ctypes.create_string_buffer(wide * high * 4)
    gdi32.GetDIBits(mem, bmp, 0, high, data, head, 0)
    gdi32.DeleteObject(bmp)
    gdi32.DeleteDC(mem)
    user32.ReleaseDC(hwnd, dc)
    return Image.frombuffer('RGB', (wide, high), data, 'raw', 'BGRX', 0, 1)


def put_behind(hwnd, front):
    """Under every other window, and the keyboard back to whoever had it: somebody may be working at this machine."""
    user32.SetWindowPos(w.HWND(hwnd), w.HWND(1), 0, 0, 0, 0, 0x0013)      # HWND_BOTTOM; no move, no size, no activate
    if front and user32.GetForegroundWindow() == hwnd:
        user32.SetForegroundWindow(w.HWND(front))


def take_lock(name, minutes):
    if HELD in os.environ:                                 # with_lock.py holds it for the whole batch
        return
    owner, until = os.path.join(LOCK, 'owner'), time.time() + minutes * 60
    while True:
        try:
            os.mkdir(LOCK)
            break
        except FileExistsError:
            if time.time() > until:
                sys.exit('The machine is busy: ' + (open(owner).read() if os.path.isfile(owner) else 'no owner named'))
            time.sleep(3)
    with open(owner, 'w') as f:
        f.write('start-screens (launch.py %s)\n' % name)


def leave_lock():
    if HELD not in os.environ:
        os.remove(os.path.join(LOCK, 'owner'))
        os.rmdir(LOCK)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('name')
    p.add_argument('--steps', default='title; screen; quit')
    p.add_argument('--jvm', nargs='*', default=[])
    p.add_argument('--args', nargs=argparse.REMAINDER, default=[])
    p.add_argument('--every', type=float, default=0.0)
    p.add_argument('--host', default='startscreens')
    p.add_argument('--limit', type=int, default=120)
    p.add_argument('--behind', action='store_true', help='keep the game behind the other windows')
    p.add_argument('--wait', type=int, default=0, help='minutes to wait for the machine')
    a = p.parse_args(['\0' + x[1:] if x.startswith(('-D', '-Xm')) else x for x in sys.argv[1:]])
    a.jvm = [x.replace('\0', '-', 1) for x in a.jvm]

    built = os.path.join(ROOT, HOSTS[a.host], 'build', 'moddev')
    game = os.path.join(ROOT, 'run', 'client')
    out = os.path.join(ROOT, 'run', 'checks', a.name)
    os.makedirs(out, exist_ok=True)
    for old in os.listdir(out):
        os.remove(os.path.join(out, old))
    with open(os.path.join(built, 'runClient.cmd')) as f:
        folders = re.search(r'-Dfml\.modFolders=(\S+)', f.read()).group(0).replace('%%%%', '%%')
    take_lock(a.name, a.wait)
    try:
        with open(os.path.join(game, 'start-screen-checks.txt'), 'w') as f:
            f.write('\n'.join(s.strip() for s in a.steps.split(';')) + '\n')
        log = open(os.path.join(out, 'log.txt'), 'wb')
        command = [JAVA, '@' + os.path.join(built, 'clientRunClasspath.txt'), '@' + os.path.join(built, 'clientRunVmArgs.txt'),
                   folders.replace('%%', '%%'), *a.jvm, 'net.neoforged.devlaunch.Main',
                   '@' + os.path.join(built, 'clientRunProgramArgs.txt'), *a.args]
        begin = time.time()
        print('started at %.3f' % begin)
        run = subprocess.Popen(command, cwd=game, stdout=log, stderr=subprocess.STDOUT)
        seen, last, n, front = [], 0.0, 0, None
        while run.poll() is None and time.time() - begin < a.limit:
            now = time.time() - begin
            shown = windows_of(run.pid)
            if a.behind and not shown:
                front = user32.GetForegroundWindow()
            elif a.behind:
                put_behind(shown[0][0], front)
            titles = [t for _, t, _, _ in shown]
            if titles != seen:
                print('%6.2f s  windows: %s' % (now, titles or 'none'))
                seen = titles
            if a.every and now - last >= a.every and shown:
                last = now
                hwnd, _, wide, high = shown[0]
                picture(hwnd, wide, high).save(os.path.join(out, 'seen-%06.2f.jpg' % now), quality=95, subsampling=0)
                n += 1
            time.sleep(0.01 if a.every else 0.05)
        if run.poll() is None:
            run.kill()
            run.wait()
            print('STOPPED after %d s: it did not finish by itself' % a.limit)
        print('%6.2f s  ended with code %s, %d pictures' % (time.time() - begin, run.returncode, n))
    finally:
        leave_lock()
    interesting = re.compile(r'AscensionFirstWindow|EARLYDISPLAY|ImmediateWindow|\[start-screens\]|AscensionStartScreens|'
                             r'Broken on purpose|Failed to|ERROR|FATAL|Crash report')
    with open(os.path.join(out, 'log.txt'), encoding='utf-8', errors='replace') as f:
        for line in f:
            if interesting.search(line):
                print('  ' + line.rstrip()[:230])


if __name__ == '__main__':
    main()
