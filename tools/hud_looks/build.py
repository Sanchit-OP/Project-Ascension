"""Makes the HUD's pictures: textures/gui/hud/<look>_<scale>.png with a .json beside each that says where every piece lies.

    python tools/hud_looks/build.py [--look forged|clean] [--scale 3] [--check] [--into DIR]
"""
import argparse
import json
import os
import sys
from multiprocessing import Pool

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import effects  # noqa: E402
from kit import ROOT, SCALES, Letters, Sheet, write_index  # noqa: E402

OUT = os.path.join(ROOT, 'modules', 'hud', 'src', 'main', 'resources', 'assets', 'ascension_hud', 'textures', 'gui', 'hud')
LOOKS = ('forged', 'clean')
FIGURES = '0123456789'
CAPITALS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'
ALL = ' ' + ''.join(map(chr, range(33, 127))) + '\u00d7\u00b7\u2013\u2019'
SIGNS = {'big': FIGURES + ' /+.,%', 'huge': FIGURES + CAPITALS + ' ', 'mid': ALL, 'small': ALL, 'light': ALL}
WIDE = {2: 512, 3: 1024, 4: 1024, 5: 1536, 6: 2048}


def make(job):
    look, s = job
    module = __import__(look)
    sheet = Sheet(s)
    for name, piece in module.pieces(s):
        sheet.add(name, piece)
    for name, piece in effects.pieces(s):
        sheet.add(name, piece)
    for name, (face, high) in module.FACES.items():
        sheet.letters[name] = Letters(face, high, s, SIGNS[name])
    sheet.spots = dict(module.SPOTS)
    for size in (16, 18, 20, 24, 36):
        sheet.spots['ring.%d' % size] = module.groove(size)
    image, index = sheet.pack(WIDE[s])
    return look, s, image, index


def main():
    args = argparse.ArgumentParser()
    args.add_argument('--look', choices=LOOKS)
    args.add_argument('--scale', type=int, choices=SCALES)
    args.add_argument('--into', default=OUT)
    args.add_argument('--check', action='store_true')
    args = args.parse_args()
    jobs = [(look, s) for look in LOOKS if args.look in (None, look) for s in SCALES if args.scale in (None, s)]
    os.makedirs(args.into, exist_ok=True)
    wrong = 0
    with Pool(min(4, len(jobs))) as pool:
        for look, s, image, index in pool.imap_unordered(make, jobs):
            path = os.path.join(args.into, '%s_%d' % (look, s))
            if args.check:
                from PIL import Image
                same = os.path.exists(path + '.png') and Image.open(path + '.png').convert('RGBA').tobytes() == image.tobytes()
                wrong += not same
                print(look, s, 'same' if same else 'DIFFERS')
                continue
            image.save(path + '.png', optimize=True)
            write_index(path + '.json', index)
            json.load(open(path + '.json', encoding='utf-8'))
            print(look, s, image.size, os.path.getsize(path + '.png') // 1024, 'KB', flush=True)
    if wrong:
        sys.exit('%d pictures differ' % wrong)


if __name__ == '__main__':
    main()
