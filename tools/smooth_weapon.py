"""The shared part of tools/generate-smooth-weapons.py: sweeping shapes along curves, painting, a small picture maker, and writing the game's files.

Coordinates while building are (s, f, z): along the weapon, toward its edge or its target, and sideways. The item's own frame puts s on the
diagonal of a 16x16 item, as the game's own bows and swords are drawn, so the game's own ways of holding them fit.
"""
import json
import math
import pathlib

import numpy as np
from PIL import Image

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
SIZE = 128
DETAIL = 1                         # texels painted for each step of the texture's own measure: 2 gives a 256x256 picture for the same shapes
RNG = np.random.default_rng(40)
BOW, HANDLE = np.array([5.5, 12.5, 8.0]), np.array([3.5, 3.5, 8.0])   # where (0, 0, 0) lies: a bow's grip, a sword's handle
ORIGIN = BOW
DIAGONAL = np.array([1, 1, 0]) / math.sqrt(2), np.array([-1, 1, 0]) / math.sqrt(2)
(L, F), Z = DIAGONAL, np.array([0, 0, 1.0])
quads = []                         # (rest 4x3, drawn 4x3, uv 4x2, arrow?)
stout = 1.0                        # more than 1 thickens everything: the icon has to read in a slot of 16 pixels
far = False                        # building the simpler shape that is drawn from a distance


def begin(origin, simple=False, thick=1.0, upright=False):
    """upright: the weapon stands along y, as tools/generate-combat-models.py builds, so what was fitted for its models fits here too."""
    global far, stout, ORIGIN, L, F
    far, stout, ORIGIN = simple, thick, origin
    L, F = (np.array([0, 1.0, 0]), np.array([-1.0, 0, 0])) if upright else DIAGONAL
    quads.clear()


def curve(points, t):
    """Catmull-Rom through the points, and its unit tangent."""
    p = np.array(points, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    x = min(max(t, 0), 1) * (len(points) - 1)
    i = min(int(x), len(points) - 2)
    u = x - i
    a, b, c, d = p[i:i + 4]
    at = .5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3)
    go = .5 * ((c - a) + 2 * (2 * a - 5 * b + 4 * c - d) * u + 3 * (3 * b - a - 3 * c + d) * u * u)
    return at, go / np.linalg.norm(go)


def quad(rest, drawn, uv, centre, arrow=False):
    """Adds a face, turned so that it looks away from the middle of its part."""
    rest, drawn, uv = np.array(rest, float), np.array(drawn, float), np.array(uv, float)
    n = np.cross(rest[1] - rest[0], rest[2] - rest[0])
    if np.linalg.norm(n) < 1e-9:
        n = np.cross(rest[2] - rest[0], rest[3] - rest[0])
    # (s, f, z) is left-handed next to the item's x, y, z only if L x F points at -z; it points at +z, so the sign holds
    if np.dot(n, rest.mean(0) - centre) < 0:
        rest, drawn, uv = rest[::-1], drawn[::-1], uv[::-1]
    quads.append((rest, drawn, uv, arrow))


def tube(rings, region, sides, turn=0.0, arrow=False, mirror=False):
    """rings: (u, rest centre, rest normal, drawn centre, drawn normal, depth, width), centres and normals in (s, f)."""
    x, y, w, h = region
    flip = np.array([-1, 1, 1]) if mirror else np.ones(3)

    def ring(centre, normal, depth, width):
        out = []
        for j in range(sides + 1):
            a = 2 * math.pi * j / sides + turn
            out.append(np.array([*(centre + normal * depth * math.cos(a)), width * math.sin(a)]) * flip)
        return out

    rings = [(*r[:5], r[5] * stout, r[6] * stout) for r in rings]
    for a, b in zip(rings, rings[1:]):
        ra, rb, da, db = ring(a[1], a[2], a[5], a[6]), ring(b[1], b[2], b[5], b[6]), ring(a[3], a[4], a[5], a[6]), ring(b[3], b[4], b[5], b[6])
        centre = np.array([*((a[1] + b[1]) / 2), 0]) * flip
        for j in range(sides):
            ua, ub = x + .1 + a[0] * (w - .2), x + .1 + b[0] * (w - .2)
            va, vb = y + .1 + j / sides * (h - .2), y + .1 + (j + 1) / sides * (h - .2)
            quad([ra[j], ra[j + 1], rb[j + 1], rb[j]], [da[j], da[j + 1], db[j + 1], db[j]], [(ua, va), (ua, vb), (ub, vb), (ub, va)], centre, arrow)


def normal(tangent):
    return np.array([-tangent[1], tangent[0]])


def fixed(points, region, sides, depth, width, steps, turn=0.0):
    rings = []
    if far:
        sides, steps = min(sides, 4), max(steps // 2, 2)
    for i in range(steps + 1):
        k = i / steps
        c, t = curve(points, k)
        rings.append((k, c, normal(t), c, normal(t), depth(k), width(k)))
    tube(rings, region, sides, turn)


def sweep(points, region, sides, radius, steps):
    """A round horn, vine or ribbon along a curve that leaves the weapon's plane. Points are (s, f, z)."""
    x, y, w, h = region
    if far:
        sides, steps = 3, max(steps // 2, 2)
    rings = []
    for i in range(steps + 1):
        k = i / steps
        c, t = curve(points, k)
        a = np.cross(t, [0.31, 0.17, 0.94] if abs(t[2]) < .8 else [0, 1.0, 0])
        a /= np.linalg.norm(a)
        b, r = np.cross(t, a), radius(k) * stout
        rings.append((k, c, [c + r * (a * math.cos(2 * math.pi * j / sides) + b * math.sin(2 * math.pi * j / sides)) for j in range(sides + 1)]))
    for (k0, c0, p), (k1, c1, q) in zip(rings, rings[1:]):
        u0, u1 = x + .1 + k0 * (w - .2), x + .1 + k1 * (w - .2)
        for j in range(sides):
            v0, v1 = y + .1 + j / sides * (h - .2), y + .1 + (j + 1) / sides * (h - .2)
            face = [p[j], p[j + 1], q[j + 1], q[j]]
            quad(face, face, [(u0, v0), (u0, v1), (u1, v1), (u1, v0)], (c0 + c1) / 2)


def stone(at, half, radius, region, sides=8):
    """A cut stone, long way along s."""
    x, y, w, h = region
    mid = np.array([*at, 0.0])
    levels = [(-half, .0), (-half * .58, radius), (half * .58, radius), (half, .0)]
    for (s0, r0), (s1, r1) in zip(levels, levels[1:]):
        for j in range(sides):
            a, b = 2 * math.pi * j / sides, 2 * math.pi * (j + 1) / sides
            p = [mid + np.array([s, r * math.cos(q), r * math.sin(q)]) for s, r, q in ((s0, r0, a), (s0, r0, b), (s1, r1, b), (s1, r1, a))]
            v0, v1 = y + 1 + (s0 + half) / (2 * half) * (h - 2), y + 1 + (s1 + half) / (2 * half) * (h - 2)
            u0, u1 = x + 1 + (j % 4) / 4 * (w - 2), x + 1 + (j % 4 + 1) / 4 * (w - 2)
            quad(p, p, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], mid)


def string(nock_rest, nock_drawn, middle_rest, middle_drawn, region):
    """Straight at rest and a V when drawn. Each point is (s, f)."""
    x, y, w, h = region
    for sign in (1, -1):
        flip = np.array([sign, 1])
        ends = [(np.array(nock_rest) * flip, np.array(middle_rest)), (np.array(nock_drawn) * flip, np.array(middle_drawn))]
        shapes = []
        for a, b in ends:
            t = (b - a) / np.linalg.norm(b - a)
            n = normal(t)
            shapes.append([[np.array([*(c + n * .1 * stout * math.cos(q)), .1 * math.sin(q)]) for q in (math.pi / 4 + math.pi / 2 * j for j in range(5))]
                           for c in (a, b)])
        r, d = shapes
        for j in range(4):
            quad([r[0][j], r[0][j + 1], r[1][j + 1], r[1][j]], [d[0][j], d[0][j + 1], d[1][j + 1], d[1][j]],
                 [(x + .5, y + j + .1), (x + .5, y + j + .9), (x + w - .5, y + j + .9), (x + w - .5, y + j + .1)], np.array([*(sum(ends[0]) / 2), 0]))


def bolt(s, tail_rest, tail_drawn, rows, region, sides=4):
    """A piece of the arrow, there only while the string is drawn. rows: (u, how far ahead of the string, radius)."""
    n = np.array([1.0, 0.0])
    tube([(u, np.array([s, tail_rest + f]), n, np.array([s, tail_drawn + f]), n, r, r) for u, f, r in rows], region, sides, math.pi / 4, arrow=True)


def rgb(code):
    return np.array([int(code[i:i + 2], 16) for i in (1, 3, 5)], float)


def ramp(colours, value, steps=14):
    """Clean steps rather than a photo's smooth blend: fine enough for a curve, still drawn."""
    value = np.round(np.clip(value, 0, 1) * steps) / steps * (len(colours) - 1)
    i = np.minimum(value.astype(int), len(colours) - 2)
    table = np.array(colours)
    return table[i] + (table[i + 1] - table[i]) * (value - i)[..., None]


def area(region):
    """Where a region lies in the texture, and u, v from 0 to 1 across it."""
    x, y, w, h = (n * DETAIL for n in region)
    v, u = np.mgrid[0:h, 0:w]
    return (slice(y, y + h), slice(x, x + w)), (u + .5) / w, (v + .5) / h


def grain(shape, amount):
    n = RNG.random(shape)
    return (n + np.roll(n, 1, 1) + np.roll(n, 2, 1) - 1.5) * amount


# --- a small picture maker, for the icon and for looking at the work without the game ---
def world(points):
    return ORIGIN + points[:, :1] * L + points[:, 1:2] * F + points[:, 2:3] * Z


def picture(texture, light, size, drawn=0.0, yaw=0.0, pitch=0.0, arrow=False, lit=None):
    ss = size * 4
    faces = [(world(r + (d - r) * drawn), uv) for r, d, uv, is_arrow in quads if arrow or not is_arrow]
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    turn = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    faces = [((p - 8) @ turn.T, uv) for p, uv in faces]
    everything = np.vstack([p for p, _ in faces])
    low, high = everything[:, :2].min(0), everything[:, :2].max(0)
    scale = ss * .97 / (high - low).max()
    out, depth = np.zeros((ss, ss, 4)), np.full((ss, ss), -1e9)
    for p, uv in faces:
        q = np.empty((4, 3))
        q[:, 0] = (p[:, 0] - (low + high)[0] / 2) * scale + ss / 2
        q[:, 1] = ss / 2 - (p[:, 1] - (low + high)[1] / 2) * scale
        q[:, 2] = p[:, 2]
        n = np.cross(p[1] - p[0], p[2] - p[0])
        if np.linalg.norm(n) < 1e-9:
            n = np.cross(p[2] - p[0], p[3] - p[0])
        n = n / (np.linalg.norm(n) + 1e-12)
        shade = min(1.0, .5 + .6 * max(0, n @ np.array([-.35, .75, .56])) + .25 * max(0, n @ np.array([.3, .2, .93])))
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = q[list(tri)]
            area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if abs(area) < 1e-9:
                continue
            x0, y0 = np.maximum(np.floor(np.min([a, b, c], 0)[:2]).astype(int), 0)
            x1, y1 = np.minimum(np.ceil(np.max([a, b, c], 0)[:2]).astype(int) + 1, ss)
            if x1 <= x0 or y1 <= y0:
                continue
            gy, gx = np.mgrid[y0:y1, x0:x1] + .5
            wb = ((gx - a[0]) * (c[1] - a[1]) - (gy - a[1]) * (c[0] - a[0])) / area
            wc = ((b[0] - a[0]) * (gy - a[1]) - (b[1] - a[1]) * (gx - a[0])) / area
            wa = 1 - wb - wc
            z = wa * a[2] + wb * b[2] + wc * c[2]
            hit = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6) & (z > depth[y0:y1, x0:x1])
            t = wa[..., None] * uv[tri[0]] + wb[..., None] * uv[tri[1]] + wc[..., None] * uv[tri[2]]
            tx, ty = (np.clip((t[..., n] * DETAIL).astype(int), 0, SIZE * DETAIL - 1) for n in (0, 1))
            colour = texture[ty, tx] * shade + (light[ty, tx].astype(float) if light is not None else 0)
            if lit == "only":
                colour = light[ty, tx].astype(float)
            out[y0:y1, x0:x1][hit] = np.concatenate([np.clip(colour, 0, 255), np.full(hit.shape + (1,), 255.0)], -1)[hit]
            depth[y0:y1, x0:x1][hit] = z[hit]
    small = out.reshape(size, 4, size, 4, 4).sum((1, 3))
    alpha = small[..., 3] / 255
    colour = small[..., :3] / np.maximum(alpha, 1)[..., None]
    return np.dstack([colour, np.where(alpha >= 5, 255, 0)]).astype(np.uint8)


def icon(build, base, glow, thick, bright):
    """The bow from the side at 64x64, hard-edged, with a dark outline so it reads in a slot."""
    global L, F
    build(thick=thick)
    L, F = DIAGONAL                                   # a slot shows every weapon corner to corner
    face, light = picture(base, None, 62), picture(base, glow, 62, lit="only")
    build()
    face, light = np.pad(face, ((1, 1), (1, 1), (0, 0))), np.pad(light, ((1, 1), (1, 1), (0, 0)))
    face[..., :3] = np.clip(face[..., :3] * bright + 12, 0, 255)
    solid = face[..., 3] > 0
    near = np.zeros_like(solid)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        near |= np.roll(solid, (dy, dx), (0, 1))
    face[near & ~solid] = (14, 6, 22, 255)
    light[..., 3] = np.where(light[..., :3].max(-1) > 60, 255, 0)
    # the glow layer is drawn over the face, so it carries the lit colour whole
    light[..., :3] = np.clip(face[..., :3].astype(int) + light[..., :3], 0, 255)
    light[light[..., 3] == 0] = 0
    return face, light


def write_flat(name, glows):
    """The icon as a menu or the hotbar shows it: from straight ahead, so its front is all there is to draw. The game's own way of making an item out of a
    picture gives it a rim as well, a sliver for every step along its edge, and at 64x64 that is some three hundred faces nobody sees there."""
    item = "ascension_combat:item/" + name
    front = [{"from": [0, 0, 7.5], "to": [16, 16, 8.5], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#" + layer}}} for layer in ("layer0", "layer1")[:1 + bool(glows)]]
    write_json(ASSETS / f"models/item/{name}_flat.json", {
        "gui_light": "front", "textures": {"particle": item + "_icon", "layer0": item + "_icon", **({"layer1": item + "_icon_glow"} if glows else {})}, "elements": front})


def write_json(path, data, tight=False):
    path.write_text(json.dumps(data, separators=(",", ":")) if tight else json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def as_json(glow, ready):
    mesh = []
    for rest, drawn, uv, arrow in quads:
        r, d = world(rest), world(drawn)
        one = {"rest": [round(float(c), 3) for c in r.ravel()], "uv": [round(float(c), 2) for c in uv.ravel()]}
        if np.abs(r - d).max() > 1e-4:
            one["drawn"] = [round(float(c), 3) for c in d.ravel()]
        if arrow:
            one["arrow"] = True
        x0, y0 = np.floor(uv.min(0)).astype(int)
        x1, y1 = np.ceil(uv.max(0)).astype(int) + 1
        if np.maximum(glow, ready)[y0:y1, x0:x1].max() > 0:
            one["glow"] = True
        mesh.append(one)
    return mesh


def hold(turn, move, size):
    return {"rotation": [round(float(a), 2) for a in turn], "translation": [round(float(a), 2) for a in move], "scale": [size] * 3}


def write(name, build, paint, hands, display, classic, thick=1.75, bright=1.5, preview=None):
    """Everything the game needs for one weapon.

    build(simple, thick) makes the shape; paint() gives (base, glow, ready glow or None); hands are points (s, f) for grip, string_rest and
    string_drawn; classic lists what the old item showed: (predicate, model suffix, model), the model None if another script writes it."""
    base, glow, ready = paint()
    face, light = icon(build, base, glow, thick, bright)
    build(simple=True)
    far_mesh = as_json(glow, glow if ready is None else ready)
    if preview:
        distant = picture(base, glow, 140)
    build()
    mesh = as_json(glow, glow if ready is None else ready)
    if preview:
        moves = any("drawn" in m for m in mesh)
        views = [picture(base, glow, 420), picture(base, glow, 420, 0, .9, .25)]
        views.append(picture(base, glow if ready is None else ready, 420, 1, arrow=True) if moves else picture(base, glow, 420, 0, -1.0, .3))
        sheet = Image.new("RGBA", (1260, 640), (139, 139, 139, 255))
        for i, view in enumerate(views):
            sheet.alpha_composite(Image.fromarray(view), (i * 420, 0))
        small = Image.fromarray(face)
        small.alpha_composite(Image.fromarray(light))
        sheet.alpha_composite(small.resize((192, 192), 0), (20, 435))
        sheet.alpha_composite(small.resize((48, 48), 0), (240, 450))
        sheet.alpha_composite(small.resize((32, 32), Image.BOX), (240, 520))
        sheet.alpha_composite(Image.fromarray(distant), (320, 450))
        sheet.alpha_composite(Image.fromarray(np.dstack([base, np.full((SIZE, SIZE), 255, np.uint8)])), (500, 450))
        sheet.save(pathlib.Path(preview) / f"smooth-{name}.png")

    textures = ASSETS / "textures/entity/weapon"
    where, item = f"ascension_combat:textures/entity/weapon/{name}", "ascension_combat:item/" + name
    model = {"texture": where + ".png", **({"glow_texture": where + "_glow.png"} if glow.any() else {})}
    Image.fromarray(base).save(textures / f"{name}.png", optimize=True)
    if glow.any():
        Image.fromarray(glow).save(textures / f"{name}_glow.png", optimize=True)
    if ready is not None:
        Image.fromarray(ready).save(textures / f"{name}_ready_glow.png", optimize=True)
        model["ready_glow_texture"] = where + "_ready_glow.png"
    Image.fromarray(face).save(ASSETS / f"textures/item/{name}_icon.png", optimize=True)
    if light.any():
        Image.fromarray(light).save(ASSETS / f"textures/item/{name}_icon_glow.png", optimize=True)
    points = {key: [round(float(c), 3) for c in world(np.array([[*at, 0.0]]))[0]] for key, at in hands.items()}
    write_json(ASSETS / f"weapon_models/{name}.json", {**model, "texture_size": [SIZE, SIZE], **points, "mesh": mesh, "far_mesh": far_mesh}, True)

    write_json(ASSETS / f"models/item/{name}.json", {
        "loader": "neoforge:separate_transforms", "gui_light": "front", "base": {"parent": item + "_3d"},
        "perspectives": {"gui": {"parent": item + "_flat"}, **{p: {"parent": item + "_icon"} for p in ("ground", "fixed")}},
        "overrides": [{"predicate": {"ascension_combat:classic": 1, **when}, "model": item + then} for when, then, _ in classic]})
    for _, then, old in classic:
        if old is not None:
            write_json(ASSETS / f"models/item/{name}{then}.json", old)
    write_json(ASSETS / f"models/item/{name}_3d.json", {
        "parent": "minecraft:builtin/entity", "gui_light": "front", "textures": {"particle": item + "_icon"}, "display": display})
    write_flat(name, light.any())
    write_json(ASSETS / f"models/item/{name}_icon.json", {"parent": "minecraft:item/generated", "textures": {"layer0": item + "_icon"}} if not light.any() else {
        "parent": "neoforge:item/default", "loader": "neoforge:item_layers", "textures": {"layer0": item + "_icon", "layer1": item + "_icon_glow"},
        "neoforge_data": {"layers": {"1": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}}})
    print(f"{name}: {len(mesh)} quads, {sum('glow' in m for m in mesh)} of them lit; from far {len(far_mesh)} and {sum('glow' in m for m in far_mesh)}")
