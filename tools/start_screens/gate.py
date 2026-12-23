"""The Gate: the Moon's own gate, block for block from its data files. Loading lights its runes, then it opens."""
import json
import math
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

import kit as k

TEAL = (138, 246, 234)
PALE = (236, 236, 230)
DIM = (158, 166, 178)
STONE = (14, 15, 20)
DATA = os.path.join(k.ROOT, 'modules/worlds/src/main/resources/data/ascension_worlds/ascension_worlds')
BOX = (240, 56, 240)                                       # the scene: x across, y up, z away from the viewer
FRONT = (112, 9, 92)                                       # the frame's own first cell
FIELD = 'gateway_field'


def tex(name):
    im = Image.open(os.path.join(k.WORLDS_TEX, 'block', name + '.png')).convert('RGBA')
    return im.crop((0, 0, 16, 16))


def scene():
    """(ids, names, slab flags, ring cells in the order they light)."""
    names, ids = [None], np.zeros(BOX, np.uint8)

    def idx(n):
        if n not in names:
            names.append(n)
        return names.index(n)
    xs, zs = np.meshgrid(np.arange(BOX[0]), np.arange(BOX[2]), indexing='ij')
    q = np.stack([xs, zs * 0, zs], -1).astype(np.float32)
    cx, cz = FRONT[0] + 7, FRONT[2]
    away = np.hypot(xs - cx, zs - cz)
    high = 7 + (k.fbm(q / 34, 3, 71) - 0.5) * 9 * k.step(16, 70, away) + 26 * k.step(70, 150, away) * k.fbm(q / 40 + 9, 3, 72) ** 1.4
    rng = np.random.default_rng(6)
    for _ in range(26):
        x, z, r = rng.random() * BOX[0], rng.random() * BOX[2], 4 + 11 * rng.random() ** 2
        if math.hypot(x - cx, z - cz) < r + 24:
            continue
        d = np.hypot(xs - x, zs - z) / r
        high += np.where(d < 1, (d * d - 1) * r * 0.32, 0) + np.exp(-((d - 1.08) / 0.16) ** 2) * r * 0.11
    high = np.clip(np.floor(high), 2, 46).astype(int)
    ys = np.arange(BOX[1])[None, :, None]
    ids[np.broadcast_to(ys <= high[:, None, :], BOX)] = idx('moon_regolith')
    frame = json.load(open(os.path.join(DATA, 'gateway_frame/gateway.json')))
    site = json.load(open(os.path.join(DATA, 'gateway_site/gateway_moon_site.json')))
    off, ring = site['frame_offset'], []

    def put(x, y, z, n):
        ids[FRONT[0] + x, FRONT[1] + y, FRONT[2] + z] = idx(n) if n else 0
    for y, layer in enumerate(site['layers']):
        for z, row in enumerate(layer):
            for x, ch in enumerate(row):
                if ch != ' ':
                    put(x - off[0], y - off[1], z - off[2], site['key'][ch]['block'].split(':')[1])
    for y, layer in enumerate(frame['layers']):
        for z, row in enumerate(layer):
            for x, ch in enumerate(row):
                if ch == ' ':
                    continue
                if ch == frame['field']:
                    put(x, y, z, FIELD)
                    continue
                e = frame['key'][ch]
                put(x, y, z, (e.get('block') or e['place']).split(':')[1])
                if ch in 'GK':
                    ring.append((FRONT[0] + x, FRONT[1] + y, FRONT[2] + z))
    mx, my = np.mean([c[0] for c in ring]), np.mean([c[1] for c in ring])
    ring.sort(key=lambda c: math.atan2(c[0] - mx, c[1] - my) % (2 * math.pi))
    return ids, names, ring


def march(ids, slab, skip, o, d):
    """First solid cell along each ray: (distance, cell, axis). A batch at a time; slabs are half cells."""
    n = len(d)
    o = np.broadcast_to(np.asarray(o, np.float32), (n, 3))
    flat, shape = ids.ravel(), np.array(ids.shape)
    stride = np.array([shape[1] * shape[2], shape[2], 1])
    pos = np.floor(o).astype(np.int64)
    ahead = d >= 0
    dt = np.abs(1 / np.where(np.abs(d) < 1e-7, 1e-7, d)).astype(np.float32)
    tm = (np.where(ahead, pos + 1 - o, o - pos) * dt).astype(np.float32)
    move = np.where(ahead, stride, -stride)
    left = np.where(ahead, shape - 1 - pos, pos)             # steps before the ray leaves the scene
    at = pos @ stride
    t_out, code, ax_out = np.full(n, np.inf, np.float32), np.zeros(n, np.int64), np.zeros(n, np.int8)
    live = np.arange(n)
    while live.size:
        r = np.arange(live.size)
        ax = np.argmin(tm, 1)
        t = tm[r, ax]
        at += move[r, ax]
        tm[r, ax] += dt[r, ax]
        left[r, ax] -= 1
        keep = left[r, ax] >= 0
        got = flat[np.where(keep, at, 0)]
        hit = keep & (got > 0) & ~skip[got]
        half = np.where(hit & slab[got])[0]
        if half.size:
            w = live[half]
            y = o[w, 1] + d[w, 1] * np.stack([t[half], tm[half].min(1)])
            hit[half] = y.min(0) - (at[half] // shape[2]) % shape[1] < 0.5
        w = live[hit]
        t_out[w], code[w], ax_out[w] = t[hit], at[hit], ax[hit]
        keep &= ~hit
        if not keep.all():
            live, at, tm, dt, move, left = live[keep], at[keep], tm[keep], dt[keep], move[keep], left[keep]
    return t_out, np.stack(np.unravel_index(code, ids.shape), -1), ax_out


_scene = {}


def materials():
    if not _scene:
        ids, names, ring = scene()
        ids = ids[:, :int(np.where(ids.any((0, 2)))[0].max()) + 1]        # nothing above this row: rays end sooner
        art, top, glow_art = [], [], {}
        for n in names:
            base = (n or 'moon_regolith').replace('_brick_slab', '_bricks')
            t = k.lin(np.asarray(tex(base).convert('RGB'), np.float32))
            cap = base + '_top'
            has_cap = os.path.exists(os.path.join(k.WORLDS_TEX, 'block', cap + '.png'))
            art.append(t)
            top.append(k.lin(np.asarray(tex(cap).convert('RGB'), np.float32)) if has_cap else t)
            if base in ('inscribed_gatestone', 'gateway_keystone'):
                g = np.asarray(tex(base + '_glow'), np.float32)
                glow_art[n] = k.lin(g[..., :3]) * (g[..., 3:4] / 255)
        _scene.update(ids=ids, names=names, ring=ring, art=np.stack(art), top=np.stack(top), glow=glow_art)
    return _scene


def shade(d, eye, lit, opened, sun, sun_k, footprint):
    """Colour seen along each ray, whether it met anything, and a number that is the same across one flat face."""
    m = materials()
    ids, names, ring = m['ids'], m['names'], m['ring']
    lit_cells = ring[:round(lit * len(ring))]
    slab = np.array([bool(n) and n.endswith('_slab') for n in names])
    field = np.array([n == FIELD for n in names])
    skip = field & (not opened)
    t, cell, ax = march(ids, slab, skip, eye, d)
    out, face_id = np.zeros((len(d), 3), np.float32), np.full(len(d), -1, np.int32)
    h = np.where(np.isfinite(t))[0]
    if not h.size:
        return out, np.isfinite(t), face_id
    p = np.asarray(eye, np.float32) + d[h] * t[h, None]
    cell, a = cell[h], ax[h].astype(np.int32)
    frac = p - cell
    u = np.where(a == 0, frac[:, 2], frac[:, 0])
    v = np.where(a == 1, frac[:, 2], 1 - frac[:, 1])
    ui_, vi = np.clip((u * 16).astype(int), 0, 15), np.clip((v * 16).astype(int), 0, 15)
    kind = ids[tuple(cell.T)].astype(np.int32)
    face_id[h] = a * 1000 + cell[np.arange(len(h)), a] * 4 + kind * 100000
    fine = np.where((a == 1)[:, None], m['top'][kind, vi, ui_], m['art'][kind, vi, ui_])
    plain = m['art'].mean((1, 2))[kind]                      # far away a texel is smaller than a pixel: use the average
    far = k.step(0.6, 2.2, t[h] * footprint * 16)[:, None]
    col = fine * (1 - far) + plain * far
    nrm = np.zeros((len(h), 3), np.float32)
    nrm[np.arange(len(h)), a] = -np.sign(d[h, a])
    s = k.unit(sun)
    face = np.clip(nrm @ s, 0, 1)
    light = k.lin((60, 74, 104)) * (0.8 * (0.42 + 0.58 * np.clip(nrm[:, 1] * 0.5 + 0.5, 0, 1)))[:, None]
    if sun_k:
        want = np.where(face > 0)[0]
        ts, _, _ = march(ids, slab, field, p[want] + nrm[want] * 0.01, np.broadcast_to(s, (len(want), 3)))
        light[want] += (np.isinf(ts) * face[want] * sun_k)[:, None] * k.lin((255, 246, 232))

    def lamp(at, colour, power, soft):
        to = np.asarray(at, np.float32) - p
        dist = np.linalg.norm(to, axis=1)
        return k.lin(colour) * (power * np.clip((nrm * to).sum(1) / dist * 0.8 + 0.2, 0, 1) / (soft + dist * dist))[:, None]
    mid = np.mean(ring, 0) + 0.5
    if opened:
        for at in ((-1.5, -2, -1.2), (1.5, -2, -1.2), (0, 1, -1.2), (0, -1, 1.8)):
            light += lamp(mid + at, (96, 232, 226), 13.0, 5)
    for c in lit_cells:
        light += lamp(np.add(c, (0.5, 0.5, -0.35)), (96, 232, 226), 0.55, 1.2)
    col = col * light
    awake = np.zeros(ids.shape, bool)
    for c in lit_cells:
        awake[c] = True
    awake = awake[tuple(cell.T)]
    for n, g in m['glow'].items():
        sel = awake & (kind == names.index(n))
        col[sel] += g[vi[sel], ui_[sel]] * 1.9
    if opened:
        sel = field[kind]
        q = np.floor(p[sel] * 16) / 16                       # the field in block pixels, slow and broad
        w = k.fbm(np.stack([q[:, 0] / 2.3, q[:, 1] / 3.1, q[:, 0] * 0], -1), 3, 44)
        col[sel] = k.ramp((w - 0.26) * 1.9, [(28, 120, 128), (58, 192, 192), (100, 226, 218), (190, 252, 244)])
    out[h] = col
    return out, np.isfinite(t), face_id


def band(job):
    """A strip of the picture: one ray a pixel, then four more wherever two faces meet."""
    y0, y1, w, hgt, eye, target, fov, args = job
    f = k.unit(np.subtract(target, eye))
    right = k.unit(np.cross([0, 1, 0], f))                   # z runs away from us, so x stays to the right
    upv = np.cross(f, right)
    m = math.tan(math.radians(fov) / 2)

    def rays(px, py):
        d = f + ((px / w * 2 - 1) * m * w / hgt)[:, None] * right + ((1 - py / hgt * 2) * m)[:, None] * upv
        return (d / np.linalg.norm(d, axis=1, keepdims=True)).astype(np.float32)

    def run(px, py):
        parts = [shade(rays(px[i:i + 60000], py[i:i + 60000]), eye, *args, 2 * m / hgt) for i in range(0, len(px), 60000)]
        return [np.concatenate(z) for z in zip(*parts)]
    e0, e1 = max(0, y0 - 1), min(hgt, y1 + 1)
    gy, gx = np.mgrid[e0:e1, 0:w].astype(np.float32)
    col, met, face = run(gx.ravel() + 0.5, gy.ravel() + 0.5)
    face = face.reshape(gx.shape)
    edge = np.zeros(gx.shape, bool)
    dy, dx = face[1:] != face[:-1], face[:, 1:] != face[:, :-1]
    edge[1:] |= dy
    edge[:-1] |= dy
    edge[:, 1:] |= dx
    edge[:, :-1] |= dx
    e = np.where(edge.ravel())[0]
    met = met.astype(np.float32)
    if e.size:
        ex, ey = gx.ravel()[e], gy.ravel()[e]
        sub = [run(ex + ox, ey + oy)[:2] for ox, oy in ((0.125, 0.375), (0.625, 0.125), (0.875, 0.625), (0.375, 0.875))]
        col[e] = np.mean([q[0] for q in sub], 0)
        met[e] = np.mean([q[1].astype(np.float32) for q in sub], 0)
    cut = slice(y0 - e0, y0 - e0 + y1 - y0)
    return col.reshape(gx.shape + (3,))[cut], met.reshape(gx.shape)[cut]


def view(eye, target, fov, lit, opened, sun, sun_k, earth=None):
    """The gate at night or in hard sunlight. `lit` runes glow; `opened` pours the field in and its light out."""
    div = int(os.environ.get('DRAFT', 1))                    # DRAFT=4 draws a quarter of the size, to judge the view
    w, h = k.W // div, k.H // div
    cuts = np.linspace(0, h, 17).astype(int)
    jobs = [(a, b, w, h, eye, target, fov, (lit, opened, sun, sun_k)) for a, b in zip(cuts[:-1], cuts[1:])]
    with ProcessPoolExecutor(4) as pool:
        parts = list(pool.map(band, jobs))
    ground = np.concatenate([q[0] for q in parts]).repeat(div, 0).repeat(div, 1)
    met = np.concatenate([q[1] for q in parts]).repeat(div, 0).repeat(div, 1)[..., None]
    sky = k.stars(k.canvas((2, 2, 5)), 21, 1900)
    if earth:
        k.planet(sky, 'earth', *earth, sun=(-0.66, 0.36, 0.5), n=40, yaw=130, pitch=-16, ambient=0.01, gain=1.25, haze=0.8)
    img = sky * (1 - met) + ground
    bright = np.clip(ground - 0.32, 0, None)                 # what glows, glows a little past its edge
    for rad, amt in ((3, 0.35), (13, 0.30), (45, 0.26)):
        img += gaussian_filter(bright, (rad, rad, 0)) * amt
    return img


MID = (FRONT[0] + 7.5, FRONT[1] + 7, FRONT[2] + 3.5)


def loading():
    img = view((MID[0], MID[1] - 1.4, MID[2] - 27), (MID[0], MID[1] + 1.9, MID[2]), 47, 0.5, False, (-0.5, 0.35, 0.6), 0.05)
    pic = k.develop(img)
    ui = k.Ui()
    ui.text(960, 1010, 'Waking the ring', 29, (196, 214, 218), anchor='m', shadow=150)
    return ui.over(pic)


def title():
    img = view((MID[0] - 9.5, MID[1] - 3.6, MID[2] - 30), (MID[0] - 10.2, MID[1] + 2.4, MID[2]), 50, 1, True, (-0.72, 0.36, -0.42), 0.62, earth=(1745, 190, 96))
    pic = k.foot_shade(k.side_shade(k.develop(img), (3, 4, 8), 0.55, 0.80))
    ui = k.Ui()
    k.name(ui, 120, 170, 104, PALE, TEAL, 'gate')
    y = 372
    for i, m in enumerate(k.MENU):
        slab_button(ui, 120, y, 470, 82, m, i == 0)
        y += 96
    mods_row(ui, 122, 912)
    k.small_print(ui, DIM, 190)
    return ui.over(pic)


_bricks = {}


def dressed(name_, w, h, dark, px=5):
    """A dressed-stone face from our own block texture, shaded so words sit on it."""
    key = (name_, w, h, dark)
    if key not in _bricks:
        t = tex(name_).convert('RGB')
        im = Image.new('RGB', (math.ceil(w / px / 16) * 16, math.ceil(h / px / 16) * 16))
        for x in range(0, im.width, 16):
            for y in range(0, im.height, 16):
                im.paste(t, (x, y))
        im = im.resize((im.width * px, im.height * px), Image.NEAREST).crop((0, 0, w, h))
        a = np.asarray(im, np.float32) * dark
        a *= np.linspace(1.12, 0.86, h)[:, None, None]
        _bricks[key] = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    return _bricks[key]


def slab_button(ui, x, y, w, h, label, on, size=36):
    ui.image(dressed('polished_moon_basalt', w, h, 1.15 if on else 0.62), x, y, w, h, 0.96)
    ui.rect(x, y, x + w, y + 3, (150, 158, 176), 150)
    ui.rect(x, y + h - 4, x + w, y + h, (0, 0, 0), 170)
    if on:
        ui.rect(x, y, x + 8, y + h, TEAL)
    ui.text(x + 36, y + h / 2, label, size + (4 if on else 0), (255, 255, 255) if on else (216, 220, 228), bold=on, shadow=140)


def mods_row(ui, x, y):
    ui.text(x, y, 'From other mods', 19, DIM, alpha=210)
    for i in range(3):
        ui.rect(x + 176 + i * 58, y - 22, x + 220 + i * 58, y + 22, STONE, 220, edge=(110, 118, 134), edge_alpha=190)
        ui.disc(x + 198 + i * 58, y, 8, DIM, 150)


def worlds():
    """Every world is a doorway, and you see the place you left through it."""
    img = k.stars(k.canvas((3, 4, 8)), 31, 900)
    k.glow(img, 960, 1180, 900, (40, 120, 124), 0.10, 1.4, 0.6)
    ui = k.Ui()
    ui.text(120, 104, 'Your worlds', 62, PALE, bold=True)
    pics = ('moon-gate.jpg', 'earth-lift.jpg', 'nether.jpg', 'end.jpg')
    saves = [k.SAVES[0], k.SAVES[1], k.SAVES[2], ('Dragon Weekend', 'end', 'The End', 'Survival', '3 weeks ago')]
    x, px = 120, 6
    for i, (save_, pic) in enumerate(zip(saves, pics)):
        on = i == 0
        cols, rows = 4, 6                                   # the doorway in blocks, ring included
        b = 16 * px
        w, h = cols * b, rows * b
        top = 196 + (0 if on else 18)
        view_ = Image.open(os.path.join(k.FRAMES, pic)).convert('RGB')
        iw = int((h - 2 * b) * 0 + (w - 2 * b)) + 2 * b - 24
        ih = h - 24
        cut = view_.height * iw / ih
        cx = {0: 1000, 1: 900, 2: 760, 3: 1180}[i]
        view_ = view_.crop((int(cx - cut / 2), 0, int(cx + cut / 2), view_.height)).resize((iw, ih), Image.LANCZOS)
        g = np.asarray(view_, np.float32)
        gain = {0: 1.75, 1: 1.0, 2: 1.45, 3: 1.35}[i] * (1 if on else 0.62)
        ui.image(Image.fromarray(np.clip(g * gain, 0, 255).astype(np.uint8)), x + 12, top + 12)
        stone = np.asarray(tex('inscribed_gatestone').convert('RGB'), np.float32) * (1.25 if on else 0.8)
        stone = Image.fromarray(np.clip(stone, 0, 255).astype(np.uint8)).resize((48, 48), Image.NEAREST)
        rune = tex('inscribed_gatestone_glow').resize((48, 48), Image.NEAREST)
        spots = [(x + c * 48, yy) for c in range(8) for yy in (top, top + h - 48)] + [(xx, top + r * 48) for r in range(1, 11) for xx in (x, x + w - 48)]
        for sx, sy in spots:
            ui.image(stone, sx, sy)
            if on:
                ui.image(rune, sx, sy)
        ui.text(x + 4, top + h + 48, save_[0], 35 if on else 32, (255, 255, 255) if on else (206, 212, 222), bold=True)
        ui.text(x + 4, top + h + 90, '%s  ·  %s' % (save_[2], save_[4]), 25, TEAL if on else DIM)
        x += w + 48
    slab_button(ui, 120, 946, 300, 82, 'Enter', True)
    for x, s in ((470, 'New World'), (700, 'Edit'), (816, 'Delete')):
        ui.text(x, 987, s, 32, (222, 226, 234))
    ui.text(1800, 987, 'Back', 32, (222, 226, 234), anchor='r')
    return ui.over(k.develop(img))


def pause():
    a = np.asarray(Image.open(os.path.join(k.FRAMES, 'moon-gate.jpg')).convert('RGB'), np.float32)
    pic = Image.fromarray(np.clip(a * 1.55, 0, 255).astype(np.uint8))
    pic = k.side_shade(pic, (3, 4, 8), 0.6, 0.6, floor=0.0)
    ui = k.Ui()
    w, h, px = 620, 1080, 6                                 # a pillar of the gate, standing at the left
    ui.image(dressed('moon_basalt_bricks', w, h, 0.52, px), 72, 0)
    for x in (72, 72 + w - 48):
        for y in range(0, h, 48):
            t = tex('inscribed_gatestone').convert('RGB').resize((48, 48), Image.NEAREST)
            ui.image(Image.fromarray((np.asarray(t, np.float32) * 1.1).clip(0, 255).astype(np.uint8)), x, y)
            if 288 <= y < 384:                              # only the chosen line's runes are lit
                ui.image(tex('inscribed_gatestone_glow').resize((48, 48), Image.NEAREST), x, y)
    ui.text(160, 132, 'Paused', 70, PALE, bold=True, shadow=170)
    ui.text(162, 196, 'The Long Way Up  ·  The Moon', 27, (190, 200, 210), shadow=170)
    y = 296
    for i, m in enumerate(k.PAUSE):
        slab_button(ui, 152, y, 460, 82, m, i == 0)
        y += 98 if i != 4 else 128
    return ui.over(pic)


SCREENS = {'loading': loading, 'title': title, 'worlds': worlds, 'pause': pause}
