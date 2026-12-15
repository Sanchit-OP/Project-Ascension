"""Stage the trailer's starter spaceship on the dev server over RCON (the s28 method, 2026-12-14, moved to any site).

    python tools/trailer/ship_site.py flatten X Y Z      # clear a 46 x 41 pad around the ship's corner, ground top at Y-1
    python tools/trailer/ship_site.py build X Y Z [SECONDS] [TIME_STEP]   # layer by layer, the sun moving TIME_STEP a line
    python tools/trailer/ship_site.py liftoff X Y Z [THROTTLE] [PLAYER]  # open the exhaust trenches, throttle, assemble

X Y Z is the ship's low north-west corner (its thrusters' row sits at Y, on ground whose top is Y-1). The ship is 24 x 8 x
19 (x, y, z) and its blocks are tools/trailer/ship-take.txt, relative to that corner. Lift-off sets the helm's analog
lever (the lift throttle, 0 to 15) and runs Sable's `sable assemble area` as the player, since Sable's commands only answer
when a player runs them. The thrusters are creative ones, so the ship needs no fuel (it cannot be printed in survival).
"""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import rcon  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SIZE = (24, 8, 19)
HELM_LEVER = (14, 2, 9)   # the lift throttle
LIFT_ROWS_Z = (7, 11)     # the two rows of lift thrusters, x 3..15


def lines():
    with open(os.path.join(HERE, "ship-take.txt"), encoding="utf-8") as f:
        return [l.strip() for l in f if l.strip() and not l.startswith("#")]


def at(x, y, z, command):
    return f"execute in minecraft:overworld positioned {x} {y} {z} run {command}"


def flatten(r, x, y, z):
    x0, z0, x1, z1 = x - 11, z - 11, x + SIZE[0] + 10, z + SIZE[2] + 10
    for y0 in range(y, y + 24, 8):  # air above, in slabs under the 32,768-block fill limit
        print(r.run(f"execute in minecraft:overworld run fill {x0} {y0} {z0} {x1} {y0 + 7} {z1} minecraft:air"))
    print(r.run(f"execute in minecraft:overworld run fill {x0} {y - 4} {z0} {x1} {y - 1} {z1} minecraft:sand"))
    print(r.run(f"execute in minecraft:overworld run fill {x0} {y - 6} {z0} {x1} {y - 5} {z1} minecraft:sandstone"))


def build(r, x, y, z, seconds, time_step):
    cmds = lines()
    step = seconds / len(cmds)
    t0 = time.time()
    for i, c in enumerate(cmds):
        r.run(at(x, y, z, c))
        if time_step:
            r.run(f"time add {time_step}")
        wait = t0 + (i + 1) * step - time.time()
        if wait > 0:
            time.sleep(wait)
    print(f"built {len(cmds)} lines in {time.time() - t0:.1f} s")


def liftoff(r, x, y, z, throttle, player):
    for rz in LIFT_ROWS_Z:
        print(r.run(f"execute in minecraft:overworld run fill {x + 3} {y - 11} {z + rz} {x + 15} {y - 1} {z + rz} minecraft:air"))
    time.sleep(1.0)
    hx, hy, hz = x + HELM_LEVER[0], y + HELM_LEVER[1], z + HELM_LEVER[2]
    print(r.run(f"execute in minecraft:overworld run data merge block {hx} {hy} {hz} {{State:{throttle},ChangeTimer:2}}"))
    time.sleep(0.6)
    print(r.run(f"execute as {player} in minecraft:overworld run sable assemble area {x} {y} {z} "
                f"{x + SIZE[0]} {y + SIZE[1]} {z + SIZE[2] - 1}"))


def main(argv):
    what = argv[0]
    x, y, z = (int(v) for v in argv[1:4])
    r = rcon.Rcon()
    try:
        if what == "flatten":
            flatten(r, x, y, z)
        elif what == "build":
            build(r, x, y, z, float(argv[4]) if len(argv) > 4 else 20, int(argv[5]) if len(argv) > 5 else 0)
        elif what == "liftoff":
            liftoff(r, x, y, z, int(argv[4]) if len(argv) > 4 else 6, argv[5] if len(argv) > 5 else "Devil0701")
        else:
            raise SystemExit(__doc__)
    finally:
        r.close()


if __name__ == "__main__":
    main(sys.argv[1:])
