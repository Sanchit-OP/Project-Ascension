"""The camera-only space shots of the second treatment (2026-12-15), written as camera plans for the standby camera.

    python tools/trailer/space_shots.py            # writes tools/trailer/shots/s-*-hold.txt and s-*-go.txt

Each shot has a hold plan (teleport, then stand on the first key, to check the frame) and a go plan (a cut, then the move).
Space draws the planets as spheres around y 0 at their `position` [x, z]; a player (the spectator camera too) whose x, z
come within a planet's body_radius is sent down to it, so no key here comes within body_radius + 15 of a centre.
Yaw is Minecraft's (0 = +z south, 90 = -x west); pitch is positive looking down.
"""
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
DIM = "ascension_worlds:space"
PLANETS = {"earth": (0, 0, 384), "moon": (4000, 0, 192), "nether": (10324, 14745, 320), "end": (-10945, 30070, 320)}


def look(frm, to):
    """Yaw and pitch from point frm to point to."""
    dx, dy, dz = to[0] - frm[0], to[1] - frm[1], to[2] - frm[2]
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
    return yaw, pitch


def along(centre, toward, distance, y):
    """The point `distance` from a planet's centre toward `toward` (x, z), at height y."""
    dx, dz = toward[0] - centre[0], toward[1] - centre[1]
    n = math.hypot(dx, dz)
    return (centre[0] + dx / n * distance, y, centre[1] + dz / n * distance)


def check(points):
    for p in points:
        for name, (cx, cz, r) in PLANETS.items():
            if math.hypot(p[0] - cx, p[2] - cz) < r + 15:
                raise SystemExit(f"a key at {p} is inside {name}'s body radius: the camera would be sent down")


def unwrap(yaws):
    out = [yaws[0]]
    for y in yaws[1:]:
        while y - out[-1] > 180:
            y -= 360
        while y - out[-1] < -180:
            y += 360
        out.append(y)
    return out


def write(name, note, keys, fov=70, ease=False):
    """keys: (t, point, aim point). Writes the hold and go plans."""
    check([k[1] for k in keys])
    angles = [look(p, a) for _, p, a in keys]
    yaws = unwrap([a[0] for a in angles])
    lines = [f"key {t:.2f} {DIM} {p[0]:.1f} {p[1]:.1f} {p[2]:.1f} {yaw:.1f} {a[1]:.1f} {fov}"
             for (t, p, _), yaw, a in zip(keys, yaws, angles)]
    p0 = keys[0][1]
    head = [f"# {name} (2026-12-15): {note}"]
    hold = ["cut"] + head + ["cmd gamemode spectator", f"cmd execute in {DIM} run tp @s {p0[0]:.1f} {p0[1]:.1f} {p0[2]:.1f}",
                             "ready 40", lines[0].replace(f"key {keys[0][0]:.2f}", "key 0", 1),
                             lines[0].replace(f"key {keys[0][0]:.2f}", "key 600", 1)]
    go = ["cut"] + head + (["ease"] if ease else []) + lines
    shots = os.path.join(HERE, "shots")
    with open(os.path.join(shots, f"{name}-hold.txt"), "w") as f:
        f.write("\n".join(hold) + "\n")
    with open(os.path.join(shots, f"{name}-go.txt"), "w") as f:
        f.write("\n".join(go) + "\n")
    print(name, f"{keys[-1][0]:.1f} s")


def main():
    earth, moon, nether, end = (PLANETS[k] for k in ("earth", "moon", "nether", "end"))
    ctr = lambda p: (p[0], 0, p[1])  # noqa: E731

    # C2: from the Moon's face, pulled back hard until it is small with Earth beside it.
    final = (2600, 300, 2600)
    keys, prev = [], None
    for t, d in ((0, 235), (0.35, 260), (1.0, 520), (1.7, 1250), (2.4, 2300), (3.2, 2950), (5.5, 3150)):
        p = along(moon, (final[0], final[2]), d, 25 + (final[1] - 25) * min(1, d / 2950))
        frac = min(1, max(0, (d - 600) / 2350))  # the aim slides from the Moon to between the Moon and Earth
        aim = (moon[0] * (1 - frac * 0.5), 0, 0)
        keys.append((t, p, aim))
    write("s-c2-moon-pull", "the pull's space half: off the Moon's face, back until the Moon is small and Earth beside it",
          keys, fov=72)

    # D1: a crash zoom into the red planet, from far off to its face.
    start = along(nether, (6500, 11000), 3400, 420)
    keys = []
    for t, d in ((0, 3400), (1.2, 3100), (2.2, 2300), (2.9, 1200), (3.35, 520), (3.6, 345)):
        p = along(nether, (start[0], start[2]), d, 420 * d / 3400 + 10)
        keys.append((t, p, ctr(nether)))
    write("s-d1-nether-crash", "a crash zoom from space into the red planet; joined on a blur to the warped forest", keys)

    # D10: the same into the belt.
    keys = []
    for t, d in ((0, 3400), (1.2, 3100), (2.2, 2300), (2.9, 1200), (3.35, 560), (3.6, 345)):
        p = along(end, (-9000, 27000), d, 520 * d / 3400 + 12)
        keys.append((t, p, ctr(end)))
    write("s-d10-belt-crash", "a crash zoom from space into the belt of tumbling rocks; joined on a blur to the End", keys)

    # D12: the last pull-back, slow, from straight above the middle of the four worlds: Earth, the Moon, the red planet
    # and the belt's ring small in the dark. Facing west (yaw 90) puts the long north-south spread across the screen.
    mid = (-310, 15035)
    keys = []
    for t, h in ((0, 12000), (14, 25000)):
        keys.append((t, (mid[0], h, mid[1]), (mid[0] - 30, 0, mid[1])))
    write("s-d12-last-pullback", "the last pull-back, slow, from straight above: the four worlds small in the dark",
          keys, fov=70, ease=True)


if __name__ == "__main__":
    main()
