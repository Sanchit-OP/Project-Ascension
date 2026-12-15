"""Write a CameraPath plan that circles a point slowly while keeping a player centred (watch), for actor shots.

    python tools/trailer/orbit_plan.py --name Devil0701 --at -154 69 244 --radius 8 --height 1.8 \
        --from 180 --sweep 120 --seconds 240 --time 12300 > run/client/camera-next.txt

--at is the arena's centre (feet), --from the start angle in degrees (0 = south of the centre, +z; 90 = west, -x,
as Minecraft's yaw), --sweep how far it turns. The camera joins the dev server, stands at the first key, and the plan
starts no recording: OBS is started and stopped over its WebSocket when the actor says go. The output is a shot for a
camera already on standby (tools/trailer/shots/00-standby.txt): write it to run/client/camera-next.txt. Keys every 10 degrees make
a smooth curve; the camera's angles come from watch, so each key's yaw and pitch are offsets (0 0 keeps the actor
centred).
"""
import argparse
import math


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--name", default="Devil0701")
    p.add_argument("--at", nargs=3, type=float, required=True)
    p.add_argument("--dim", default="minecraft:overworld")
    p.add_argument("--radius", type=float, default=8)
    p.add_argument("--height", type=float, default=1.8, help="eye height above the centre's feet")
    p.add_argument("--from", dest="start", type=float, default=180)
    p.add_argument("--sweep", type=float, default=120)
    p.add_argument("--seconds", type=float, default=240)
    p.add_argument("--fov", type=float, default=70)
    p.add_argument("--time", type=int, default=None)
    p.add_argument("--pitch", type=float, default=0, help="pitch offset; positive looks lower")
    a = p.parse_args()

    cx, cy, cz = a.at
    lines = [
        f"# Orbit around {cx:.1f} {cy:.1f} {cz:.1f}, radius {a.radius}, {a.sweep:g} degrees in {a.seconds:g} s, "
        f"watching {a.name}. Written by tools/trailer/orbit_plan.py.",
        "cmd gamemode spectator", "cmd weather clear",
    ]
    if a.time is not None:
        lines.append(f"cmd time set {a.time}")
    lines.append("ready 100")
    lines.append(f"cmd say Camera in place. Tell Claude go.")
    lines.append(f"watch {a.name}")
    steps = max(2, int(abs(a.sweep) / 10) + 1)
    for i in range(steps):
        f = i / (steps - 1)
        ang = math.radians(a.start + a.sweep * f)
        # yaw 0 faces +z; a camera south of the centre (at +z) is at angle 0 here
        x = cx - math.sin(ang) * a.radius
        z = cz + math.cos(ang) * a.radius
        lines.append(f"key {a.seconds * f:.2f} {a.dim} {x:.2f} {cy + a.height:.2f} {z:.2f}  0 {a.pitch:g} {a.fov:g}")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
