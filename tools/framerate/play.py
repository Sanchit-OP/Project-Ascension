"""Starts a dev client or server without Gradle beside it, and waits for it to end.

    python tools/framerate/play.py <log file> <host> <client|server> <game folder> [--limit SECONDS] [java options ...] [-- options for the game ...]

host is the module whose launch files are used: tools/framerate for plain NeoForge with nothing but the measuring tool (or with
whatever jars lie in <game folder>/mods), modules/compat/chunky for the whole pack from this checkout. Make the files once with
    ./gradlew :<host>:prepareClientRun :<host>:createClientLaunchScript        (Server likewise)
Beside the log it writes <log file>.load.csv: once a second the graphics card's load, clock, heat and memory, this game's share of the processor
and everybody else's, with the busiest other programs, because another game or a build running makes a frame rate worthless.
It stops the game by itself when the machine has less than 2 GB of memory left, because the laptop hung once (2026-12-24, 7:15).
It only ever stops the process it started. Take the machine's lock yourself first (docs/technical/frame-rate.md).
"""
import ctypes
import ctypes.wintypes as w
import os
import re
import subprocess
import sys
import threading
import time

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
LEAST_FREE_MB = 2048
JAVA = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin/java.exe'


K, PS = ctypes.WinDLL('kernel32'), ctypes.WinDLL('psapi')
K.OpenProcess.restype = w.HANDLE
K.OpenProcess.argtypes = [w.DWORD, w.BOOL, w.DWORD]
K.CloseHandle.argtypes = [w.HANDLE]
K.GetProcessTimes.argtypes = [w.HANDLE] + [ctypes.POINTER(ctypes.c_ulonglong)] * 4
K.QueryFullProcessImageNameW.argtypes = [w.HANDLE, w.DWORD, w.LPWSTR, ctypes.POINTER(w.DWORD)]


class Memory(ctypes.Structure):
    _fields_ = [('size', w.DWORD), ('load', w.DWORD)] + [(n, ctypes.c_ulonglong) for n in 'total free pages freepages virtual freevirtual extended'.split()]


def busy_times():
    """{pid: (name, processor time)} of every program we may ask about, and the machine's (busy, all) time."""
    ids, got = (w.DWORD * 4096)(), w.DWORD()
    PS.EnumProcesses(ids, ctypes.sizeof(ids), ctypes.byref(got))
    found = {}
    for pid in ids[:got.value // 4]:
        handle = K.OpenProcess(0x1000, False, pid)
        if handle:
            t = [ctypes.c_ulonglong() for _ in range(4)]
            name, size = ctypes.create_unicode_buffer(400), w.DWORD(400)
            if K.GetProcessTimes(handle, *map(ctypes.byref, t)) and K.QueryFullProcessImageNameW(handle, 0, name, ctypes.byref(size)):
                found[pid] = (os.path.basename(name.value), t[2].value + t[3].value)
            K.CloseHandle(handle)
    idle, kernel, user = ctypes.c_ulonglong(), ctypes.c_ulonglong(), ctypes.c_ulonglong()
    K.GetSystemTimes(ctypes.byref(idle), ctypes.byref(kernel), ctypes.byref(user))
    return found, (kernel.value + user.value - idle.value, kernel.value + user.value)


def watch(run, path, over):
    """One line a second until the game ends. Shares are of the whole processor, all its threads together."""
    pid = run.pid
    before, (busy0, all0) = busy_times()
    with open(path, 'w') as out:
        out.write('time,gpu %,gpu MHz,gpu C,gpu W,gpu MB,game cpu %,others cpu %,free MB,busiest others\n')
        while not over.wait(1.0):
            card = subprocess.run(['nvidia-smi', '--query-gpu=utilization.gpu,clocks.sm,temperature.gpu,power.draw,memory.used', '--format=csv,noheader,nounits'],
                                  capture_output=True, text=True).stdout.strip().replace(' ', '')
            now, (busy1, all1) = busy_times()
            whole = max(1, all1 - all0)
            shares = {p: (100.0 * (t - before[p][1]) / whole, n) for p, (n, t) in now.items() if p in before}
            game = shares.pop(pid, (0.0, ''))[0]
            memory = Memory(ctypes.sizeof(Memory))
            K.GlobalMemoryStatusEx(ctypes.byref(memory))
            out.write('%s,%s,%.1f,%.1f,%d,%s\n' % (time.strftime('%H:%M:%S'), card, game, max(0.0, 100.0 * (busy1 - busy0) / whole - game), memory.free >> 20,
                                                  ' '.join('%s=%.1f' % (n.replace(' ', '_'), s) for s, n in sorted(shares.values(), reverse=True)[:4])))
            out.flush()
            if memory.free >> 20 < LEAST_FREE_MB:
                out.write('STOPPED: %d MB of memory free, less than %d\n' % (memory.free >> 20, LEAST_FREE_MB))
                run.kill()
                return
            before, busy0, all0 = now, busy1, all1


def main():
    log, host, side, game, *java = sys.argv[1:]
    limit = 1500
    java, said = (java[:java.index('--')], java[java.index('--') + 1:]) if '--' in java else (java, [])
    if java[:1] == ['--limit']:
        limit = int(java[1])
        java = java[2:]
    built = os.path.join(ROOT, host, 'build', 'moddev')
    with open(os.path.join(built, 'run%s.cmd' % side.capitalize())) as f:
        folders = re.search(r'-Dfml\.modFolders=(\S+)', f.read()).group(0).replace('%%%%', '%%')
    with open(os.path.join(built, side + 'RunVmArgs.txt')) as f:
        lines = [x for x in f.read().splitlines() if not x.startswith(('-XX:+UseZGC', '-XX:+ZGenerational'))]
    args = os.path.join(built, side + 'RunVmArgs.nogc.txt')      # which collector to use is the caller's to say
    with open(args, 'w') as f:
        f.write('\n'.join(lines))
    game = os.path.join(ROOT, game)
    command = [JAVA, '@' + os.path.join(built, side + 'RunClasspath.txt'), '@' + args, folders, *java,
               'net.neoforged.devlaunch.Main', '@' + os.path.join(built, side + 'RunProgramArgs.txt'), *said]
    with open(os.path.join(ROOT, log), 'wb') as out:
        run = subprocess.Popen(command, cwd=game, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT)
        print('pid', run.pid, flush=True)
        over = threading.Event()
        threading.Thread(target=watch, args=(run, os.path.join(ROOT, log) + '.load.csv', over), daemon=True).start()
        try:
            code = run.wait(limit)
        except subprocess.TimeoutExpired:
            run.kill()
            code = 'STOPPED after %d s, it did not end by itself' % limit
        over.set()
        out.write(('\n[play] ended: %s\n' % code).encode())
    print('ended:', code)


if __name__ == '__main__':
    main()
