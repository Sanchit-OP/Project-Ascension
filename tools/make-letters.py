"""Makes the lettering of our screens: one font file for each height that a screen shows words at, and the two Barlow fonts cut down
to the letters those need. Minecraft goes through every letter of every font when it loads, so what is not needed costs time.

    python tools/make-letters.py

Heights and letters are read from the Java class that draws the words; the rune, skill, library and stat pages have one and First
Light has one. Run again it gives the same bytes. Barlow is under the SIL Open Font License, which allows this (ofl-barlow.txt
beside the fonts).
"""
import os
import re
import struct
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SCREENS = [
    ('modules/combat/src/main/java/com/ascension/combat/client/smooth/SmoothText.java',
     'modules/combat/src/main/resources/assets/ascension_combat/font/smooth', 'ascension_combat:smooth/'),
    ('modules/startscreens/src/main/java/com/ascension/startscreens/client/screen/Letters.java',
     'modules/startscreens/src/main/resources/assets/ascension_startscreens/font', 'ascension_startscreens:'),
]
KEEP = ('OS/2', 'cmap', 'cvt ', 'fpgm', 'gasp', 'glyf', 'head', 'hhea', 'hmtx', 'loca', 'maxp', 'name', 'prep')


def tables(data):
    count = struct.unpack('>H', data[4:6])[0]
    out = {}
    for i in range(count):
        tag, _, at, size = struct.unpack('>4sIII', data[12 + 16 * i:28 + 16 * i])
        out[tag.decode()] = data[at:at + size]
    return out


def letters(cmap):
    """Which picture belongs to which letter, from the table's Unicode part (format 4)."""
    for i in range(struct.unpack('>H', cmap[2:4])[0]):
        platform, coding, at = struct.unpack('>HHI', cmap[4 + 8 * i:12 + 8 * i])
        if (platform, coding) == (3, 1):
            break
    t = cmap[at:]
    n = struct.unpack('>H', t[6:8])[0] // 2
    ends, starts, deltas, offsets = (struct.unpack('>%dH' % n, t[p:p + 2 * n]) for p in (14, 16 + 2 * n, 16 + 4 * n, 16 + 6 * n))
    out = {}
    for i in range(n):
        for c in range(starts[i], min(ends[i], 0xFFFE) + 1):
            glyph = c if not offsets[i] else struct.unpack('>H', t[(p := 16 + 6 * n + 2 * i + offsets[i] + 2 * (c - starts[i])):p + 2])[0]
            if glyph:
                out[c] = (glyph + deltas[i]) & 0xFFFF
    return out


def new_cmap(chosen):
    runs = []
    for c in sorted(chosen):
        if runs and c == runs[-1][1] + 1 and chosen[c] - c == runs[-1][2]:
            runs[-1][1] = c
        else:
            runs.append([c, c, chosen[c] - c])
    runs.append([0xFFFF, 0xFFFF, 1])
    n = len(runs)
    power = 2 ** (n.bit_length() - 1)
    body = struct.pack('>HHHH', 2 * n, 2 * power, n.bit_length() - 1, 2 * (n - power))
    body += b''.join(struct.pack('>H', r[1]) for r in runs) + b'\0\0' + b''.join(struct.pack('>H', r[0]) for r in runs)
    body += b''.join(struct.pack('>H', r[2] & 0xFFFF) for r in runs) + b'\0\0' * n
    return struct.pack('>HHHHI', 0, 1, 3, 1, 12) + struct.pack('>HHH', 4, len(body) + 6, 0) + body


def parts(glyph):
    """The other pictures that a picture is put together from."""
    if len(glyph) < 10 or struct.unpack('>h', glyph[:2])[0] >= 0:
        return
    at, more = 10, True
    while more:
        flags, index = struct.unpack('>HH', glyph[at:at + 4])
        yield index
        at += 4 + (4 if flags & 1 else 2) + (2 if flags & 8 else 4 if flags & 0x40 else 8 if flags & 0x80 else 0)
        more = flags & 0x20


def trim(data, wanted):
    t = tables(data)
    chosen = {c: g for c, g in letters(t['cmap']).items() if c in wanted}
    missing = sorted(wanted - set(chosen))
    if missing:
        sys.exit('Barlow has no ' + ' '.join('U+%04X' % c for c in missing))
    count = struct.unpack('>H', t['maxp'][4:6])[0]
    wide = struct.unpack('>h', t['head'][50:52])[0]
    loca = struct.unpack('>%d%s' % (count + 1, 'I' if wide else 'H'), t['loca'])
    loca = [p if wide else 2 * p for p in loca]
    needed, todo = set(), [0, *chosen.values()]
    while todo:
        g = todo.pop()
        if g not in needed:
            needed.add(g)
            todo += parts(t['glyf'][loca[g]:loca[g + 1]])
    glyf, places = b'', []
    for g in range(count):
        places.append(len(glyf))
        if g in needed:
            glyf += t['glyf'][loca[g]:loca[g + 1]]
            glyf += b'\0' * (-len(glyf) % 4)
    places.append(len(glyf))
    t['glyf'], t['loca'], t['cmap'] = glyf, struct.pack('>%dI' % (count + 1), *places), new_cmap(chosen)
    t['head'] = t['head'][:8] + b'\0' * 4 + t['head'][12:50] + struct.pack('>h', 1) + t['head'][52:]
    names = [k for k in KEEP if k in t]
    n = len(names)
    power = 2 ** (n.bit_length() - 1)
    total = lambda b: sum(struct.unpack('>%dI' % ((len(b) + 3) // 4), b + b'\0' * (-len(b) % 4))) & 0xFFFFFFFF
    head, body = struct.pack('>IHHHH', 0x10000, n, 16 * power, n.bit_length() - 1, 16 * (n - power)), b''
    for name in names:
        head += struct.pack('>4sIII', name.encode(), total(t[name]), 12 + 16 * n + len(body), len(t[name]))
        body += t[name] + b'\0' * (-len(t[name]) % 4)
    whole = head + body
    at = whole.index(t['head'], len(head)) + 8
    return whole[:at] + struct.pack('>I', (0xB1B0AFBA - total(whole)) & 0xFFFFFFFF) + whole[at + 4:]


def make(java, folder, name):
    with open(os.path.join(ROOT, java), encoding='utf-8') as f:
        source = f.read()
    heights = lambda which: [int(n) for n in re.search(which + r' = \{([\d, ]+)\}', source).group(1).split(',')]
    text = lambda which: {int(c, 16) for c in re.findall(r'\\u([0-9a-f]{4})', re.search(which + r' = "([^"]*)"', source).group(1))}
    wanted = ({*range(0x20, 0x7F), *range(0xA0, 0x180)} | text('MORE')) - text('LESS')
    folder = os.path.join(ROOT, folder)
    for old in os.listdir(folder):
        if re.fullmatch(r'(regular|semibold)_\d+\.json', old):
            os.remove(os.path.join(folder, old))
    for weight in ('regular', 'semibold'):
        path = os.path.join(folder, 'barlow_%s.ttf' % weight)
        with open(path, 'rb') as f:
            before = f.read()
        after = trim(before, wanted)
        with open(path, 'wb') as f:
            f.write(after)
        for high in heights(weight.upper()):
            with open(os.path.join(folder, '%s_%d.json' % (weight, high)), 'w', newline='\n') as f:
                f.write('{ "providers": [ { "type": "ttf", "file": "%sbarlow_%s.ttf", "size": 10.0, "oversample": %.1f, "shift": [0.0, 0.0] } ] }\n'
                        % (name, weight, high / 10))
        print('%s: %d letters, %d bytes (was %d), heights %s' % (weight, len(wanted), len(after), len(before), heights(weight.upper())))


if __name__ == '__main__':
    for screen in SCREENS:
        if os.path.exists(os.path.join(ROOT, screen[0])):
            print(screen[2])
            make(*screen)
