#!/usr/bin/env python3
"""Draws the start-screen mock-ups (docs/technical/start-screens.md).

    python tools/start_screens/render.py                    every picture, then the comparison sheet
    python tools/start_screens/render.py light              one look (gate, light, chart)
    python tools/start_screens/render.py light/title sheet  one picture, and the sheet

Writes design/start-screens/<look>/<screen>.png. Seeded, so the same scripts make the same pictures.
"""
import importlib
import os
import sys
import time
from concurrent.futures import ProcessPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
LOOKS = ('gate', 'light', 'chart')
SCREENS = ('loading', 'title', 'worlds', 'pause')


def draw(job):
    look, screen = job
    import kit
    t = time.time()
    path = kit.save(importlib.import_module(look).SCREENS[screen](), look, screen)
    return '%s  %.1fs' % (os.path.relpath(path, kit.ROOT), time.time() - t)


def main():
    args = sys.argv[1:] or list(LOOKS) + ['sheet']
    jobs = []
    for a in args:
        if a != 'sheet':
            look, _, screen = a.partition('/')
            jobs += [(look, s) for s in ([screen] if screen else SCREENS)]
    if jobs:
        with ProcessPoolExecutor(min(4, len(jobs))) as pool:
            for line in pool.map(draw, jobs):
                print(line)
    if 'sheet' in args:
        import sheet
        print(sheet.main())


if __name__ == '__main__':
    main()
