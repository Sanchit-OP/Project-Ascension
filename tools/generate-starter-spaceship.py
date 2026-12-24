"""The starter spaceship: one design, written out three ways.

Run from the repository root:
    python tools/generate-starter-spaceship.py                  # schematic + command script + previews
    python tools/generate-starter-spaceship.py --origin X Y Z   # the command script placed at a world position
    python tools/generate-starter-spaceship.py --plan T0 STEP   # the same lines as CameraPath `at T cmd` cues

Writes:
    pack/schematics/starter-spaceship.nbt      a Create schematic (the vanilla structure format, which Create reads),
                                               printable with a Schematicannon; the pack ships it in schematics/
    design/starter-spaceship/build-commands.txt   setblock/fill lines, bottom layer first, at --origin
    design/starter-spaceship/*.png             previews (no game needed)

Status: flown on a dedicated server (`FlightChecks`), not by a person. The pilot guide is docs/progression/starter-spaceship.md.

The design: a white hull with a glass cockpit at the nose,
swept wings and four landing legs. Twelve liquid Thrusters (Create Propulsion, ADR-0030) under the belly face up and
lift it; two at the stern push it forward; two small ones in the nose walls swing the nose left and right. Each
burns kerosene from its own 1,000 mB tank, filled by right-clicking it with a bucket. One analog lever is the
throttle, a second the main engines, two plain levers the nose jets. Two Gravity Sensors beside the throttle pass its
level on in the measure of the world's gravity, one to each row of lift thrusters, and comparators under the floor carry
it along the row without losing strength. An Aeroworks gyroscope, turned by a Portable Engine,
keeps it level.

Why it is shaped the way it is, all read from the mods' code (the guide repeats it for players):
- A Thruster's push is its fuel's (kerosene 1.15) times 533 force units at full throttle, so one lifts 56 mass
  against Sable's gravity of 11 per mass. It does not fade in thin air (Propulsion's useAtmosphericPressure is off).
- Its efficiency is the clear air behind the nozzle over ten blocks (AbstractThrusterBlockEntity.
  calculateObstructionEffect): standing on legs LEG blocks tall, it lifts off on LEG/10 of its full push, and must
  be light enough for that. The ship's mass is checked against it below.
- A thruster reads the strongest redstone signal next to it, 0-15. A comparator passes an analog level on unchanged,
  and powers the block in front of it strongly, so a line of comparator, block, comparator, block feeds a row of
  thrusters under it at the lever's exact level.

Coordinates: x runs stern (0) to nose, y up from the ground under the legs (0), z across with the centre line at 0.
The written files shift everything to non-negative positions; `world = origin + design + shift`.

Deterministic, no randomness.
"""

import argparse
import gzip
import importlib.util
import io
import math
import os
import struct
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..'))
SCHEMATIC = os.path.join(ROOT, 'pack', 'schematics', 'starter-spaceship.nbt')
DESIGN = os.path.join(ROOT, 'design', 'starter-spaceship')
DATA_VERSION = 3955  # 1.21.1


def B(name, **props):
    """A block state as 'ns:id[k=v,...]', properties sorted."""
    if not props:
        return name
    return name + '[' + ','.join(f'{k}={v}' for k, v in sorted(props.items())) + ']'


class Ship:
    def __init__(self):
        self.blocks = {}   # (x, y, z) -> state
        self.nbt = {}      # (x, y, z) -> block entity fields (without id), for blocks that need settings
        self.notes = {}    # name -> (x, y, z), points the guide and the scripts refer to

    def put(self, pos, state, nbt=None):
        self.blocks[pos] = state
        if nbt is not None:
            self.nbt[pos] = nbt
        elif pos in self.nbt:
            del self.nbt[pos]

    def clear(self, pos):
        self.blocks.pop(pos, None)
        self.nbt.pop(pos, None)


# --- palette -------------------------------------------------------------------------------------
WALL = 'minecraft:white_concrete'
WALL_LOW = 'minecraft:light_gray_concrete'
STRIPE = 'minecraft:orange_concrete'
DARK = 'minecraft:gray_concrete'
ROOF = B('minecraft:smooth_quartz_slab', type='top', waterlogged='false')
FLOOR = B('minecraft:birch_slab', type='top', waterlogged='false')         # wooden slabs weigh a quarter
CONDUCTOR = 'minecraft:polished_andesite'    # the blocks the comparators power; a thruster sits under each
CANOPY = 'minecraft:light_blue_stained_glass'
WING = B('minecraft:smooth_quartz_slab', type='top', waterlogged='false')
WING_EDGE = B('minecraft:acacia_slab', type='top', waterlogged='false')   # an orange leading edge
LEG = B('minecraft:iron_bars', east='false', north='false', south='false', west='false', waterlogged='false')
FOOT = B('minecraft:smooth_stone_slab', type='bottom', waterlogged='false')


def edge_stairs(facing, half):
    return B('minecraft:quartz_stairs', facing=facing, half=half, shape='straight', waterlogged='false')


def window(axis_x):
    # a pane in a wall that runs along x connects east and west
    return B('minecraft:light_blue_stained_glass_pane', east=str(axis_x).lower(), west=str(axis_x).lower(),
             north=str(not axis_x).lower(), south=str(not axis_x).lower(), waterlogged='false')


def thruster(facing):
    return B('createpropulsion:thruster', facing=facing, multi='false')


def comparator(facing):
    # `facing` is the way the comparator points (its output); vanilla's property names the opposite side
    opposite = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}[facing]
    return B('minecraft:comparator', facing=opposite, mode='compare', powered='false')


def gravity_sensor(facing):
    """A Gravity Sensor that passes the signal behind it on, scaled by the gravity. It is laid like a repeater, so `facing` is
    turned round as a comparator's is. Its floor is a setting, not part of the state: `data/create/tags/block/safe_nbt.json`
    in ascension-compat-sable lets a Schematicannon print it."""
    opposite = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}[facing]
    return B('ascension_compat_sable:gravity_sensor', facing=opposite, mode='scale', powered='false', weight='3')


SPACE_LIFT = 0               # the least a sensor passes on while the throttle is on: 0, so a ship comes to rest where nothing pulls


# --- the hull ------------------------------------------------------------------------------------
LEG_H = 7                    # clear air under the floor: the lift thrusters take off at LEG_H/10 of their push
Y_BELLY = LEG_H              # the lift thrusters' layer, under the floor
Y_FLOOR = LEG_H + 1          # the floor, with the comparators in it
Y_CABIN = LEG_H + 2
Y_WIN = LEG_H + 3
Y_ROOF = LEG_H + 4

LENGTH = 24
# half-width of the hull at each x (the walls stand at |z| == half), and its top layer at each x: a box body, then a
# nose that narrows and drops under the canopy to a point
HALF = [3] * 17 + [2, 2, 2, 1, 1, 1, 0]
TOP = [Y_ROOF] * 18 + [Y_WIN, Y_WIN, Y_CABIN, Y_CABIN, Y_CABIN, Y_FLOOR]
COCKPIT = range(15, 21)      # the glass canopy over these x
NOSE = 20                    # from here forward the floor is hull, not deck


def solid(x, y, z):
    return 0 <= x < LENGTH and abs(z) <= HALF[x] and Y_FLOOR <= y <= TOP[x]


def outside(x, y, z):
    return not solid(x, y, z)


def build_hull(s):
    for x in range(LENGTH):
        h = HALF[x]
        if h > 0:
            for z in (-h, h):       # a chine under each side: the hull's lower edge, rounded
                s.put((x, Y_BELLY, z), edge_stairs('south' if z < 0 else 'north', 'top'))
    cells = [(x, y, z) for x in range(LENGTH) for y in range(Y_FLOOR, Y_ROOF + 1) for z in range(-3, 4)
             if solid(x, y, z)]
    for (x, y, z) in cells:
        h = HALF[x]
        inward = 'south' if z < 0 else 'north'
        if y == Y_FLOOR:
            s.put((x, y, z), WALL if x >= NOSE or (y == TOP[x]) else FLOOR)
            continue
        shell = any(outside(*n) for n in ((x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1),
                                          (x, y + 1, z)))
        if not shell:
            continue                                                # the cabin
        on_top = outside(x, y + 1, z)
        if x in COCKPIT and (y >= Y_WIN or (on_top and y >= Y_CABIN)):
            # glass blocks on top, panes in the sides (a pane weighs a quarter of a block)
            side_wall = abs(z) == h and not on_top and not outside(x + 1, y, z)
            s.put((x, y, z), window(True) if side_wall else CANOPY)
        elif on_top and x + 1 < LENGTH and outside(x + 1, y, z):
            s.put((x, y, z), edge_stairs('west', 'bottom'))         # the nose slopes down forward
        elif on_top and abs(z) == h and h > 1 and y == Y_ROOF:
            s.put((x, y, z), edge_stairs(inward, 'bottom'))        # the roof's rounded edge
        elif on_top:
            s.put((x, y, z), ROOF)
        elif y == Y_CABIN and abs(z) == h:
            s.put((x, y, z), STRIPE)                                # an orange band along the sides
        elif y == Y_WIN and abs(z) == h and x in (4, 8, 10, 12):
            s.put((x, y, z), window(True))
        else:
            s.put((x, y, z), WALL)
    s.put((LENGTH - 1, Y_FLOOR, 0), edge_stairs('west', 'bottom'))  # the tip
    # the stern: a dark engine face
    for y in (Y_CABIN, Y_WIN):
        for z in range(-HALF[0] + 1, HALF[0]):
            s.put((0, y, z), DARK)
    # a tail fin on the roof, its leading edge sloped
    for y, x1 in ((Y_ROOF + 1, 3), (Y_ROOF + 2, 2), (Y_ROOF + 3, 1)):
        for x in range(0, x1 + 1):
            s.put((x, y, 0), STRIPE if y == Y_ROOF + 3 else WALL)
        s.put((x1 + 1, y, 0), edge_stairs('west', 'bottom'))
    # doorways in both sides, two high: you climb a rear leg's ladder onto the wing and walk in
    for z in (-HALF[X_DOOR], HALF[X_DOOR]):
        s.clear((X_DOOR, Y_CABIN, z))
        s.clear((X_DOOR, Y_WIN, z))
        s.notes['door_port' if z < 0 else 'door_starboard'] = (X_DOOR, Y_CABIN, z)


X_DOOR = 6


def wing_plate(facing):
    return B('minecraft:iron_trapdoor', facing=facing, half='top', open='false', powered='false', waterlogged='false')


def build_wings(s):
    """Delta wings of iron plates at floor level (a closed trapdoor weighs a quarter of a block), an orange leading
    edge, and a fin standing at each tip."""
    for side in (1, -1):
        for d in range(1, 7):                       # distance out from the wall
            z = side * (3 + d)
            x1 = 15 - 2 * d                         # the leading edge sweeps back two blocks for each one out
            for x in range(2, x1 + 1):
                s.put((x, Y_FLOOR, z), WING_EDGE if x == x1 else wing_plate('south' if side > 0 else 'north'))
        tip = side * 9
        for x in (2, 3):
            s.put((x, Y_CABIN, tip), WALL)
        s.put((2, Y_WIN, tip), STRIPE)
        s.put((3, Y_WIN, tip), edge_stairs('west', 'bottom'))


def build_legs(s):
    """Four legs to the ground on slab feet, under the wings. The front two are iron bars; the rear two are concrete
    posts with a ladder up their outer face, through a gap in the wing, beside the door."""
    for x, ladder in ((X_DOOR, True), (12, False)):
        for side in (1, -1):
            z = side * 4
            s.put((x, 0, z), FOOT)
            for y in range(1, Y_FLOOR):
                s.put((x, y, z), WALL_LOW if ladder else LEG)
            if ladder:
                s.put((x, Y_FLOOR, z), WALL_LOW)              # the post's top, in the wing
                facing = 'south' if side > 0 else 'north'     # a ladder faces away from the block it hangs on
                for y in range(1, Y_FLOOR + 1):
                    s.put((x, y, z + side), B('minecraft:ladder', facing=facing, waterlogged='false'))
                s.notes['ladder_port' if side < 0 else 'ladder_starboard'] = (x, 1, z + side)


# --- the machinery -------------------------------------------------------------------------------
X_HELM = 14       # the throttle's block; the lift rows run back from it two blocks at a step
LIFT_ROWS = 6     # thrusters in each of the two rows under the floor
X_NOSE_JETS = 17


def build_machinery(s):
    # The throttle: an analog lever on a block in the floor at the helm. A Gravity Sensor on either side passes its level
    # to one of the two lift rows (z = +-2), all of it on Earth and less where less pulls; along each row a comparator every other block passes it on aft, and
    # each powered block has a thruster under it, facing up.
    s.put((X_HELM, Y_FLOOR, 0), CONDUCTOR)
    s.put((X_HELM, Y_CABIN, 0), B('create:analog_lever', face='floor', facing='east'), {'State': 0})
    s.notes['throttle'] = (X_HELM, Y_CABIN, 0)
    for side in (1, -1):
        s.put((X_HELM, Y_FLOOR, side), gravity_sensor('south' if side > 0 else 'north'), {'floor': SPACE_LIFT})
        s.notes['gravity_sensor_port' if side < 0 else 'gravity_sensor_starboard'] = (X_HELM, Y_FLOOR, side)
        for k in range(LIFT_ROWS):
            x = X_HELM - 2 * k
            s.put((x, Y_FLOOR, 2 * side), CONDUCTOR)
            s.put((x, Y_BELLY, 2 * side), thruster('up'))
            if k < LIFT_ROWS - 1:
                s.put((x - 1, Y_FLOOR, 2 * side), comparator('west'))
    s.notes['lift_thrusters'] = [(X_HELM - 2 * k, Y_BELLY, 2 * sd) for k in range(LIFT_ROWS) for sd in (1, -1)]

    # The main engines: a second analog lever just aft of the throttle; a line of comparators down the middle of the
    # floor carries it to the stern, where the last powered block lights the three engines touching it.
    xf = X_HELM - 1 if X_HELM % 2 else X_HELM - 2      # even, so the line of comparators ends on the stern block
    s.put((xf, Y_FLOOR, 0), CONDUCTOR)
    s.put((xf, Y_CABIN, 0), B('create:analog_lever', face='floor', facing='east'), {'State': 0})
    s.notes['main_engines_lever'] = (xf, Y_CABIN, 0)
    x = xf - 1
    while x > 0:
        s.put((x, Y_FLOOR, 0), comparator('west'))
        s.put((x - 1, Y_FLOOR, 0), CONDUCTOR)
        x -= 2
    assert x == -1, 'the main engines\' line must end on the stern block'
    mains = [(0, Y_FLOOR, 1), (0, Y_FLOOR, -1), (0, Y_CABIN, 0)]
    for p in mains:
        s.put(p, thruster('east'))
    s.notes['main_thrusters'] = mains

    # The nose jets: one in each wall of the nose, facing in, so its exhaust blows out to the side. Each has a block
    # beside it with a lever on top. The jet in the left wall pushes the nose to the right, and the other way round.
    h = HALF[X_NOSE_JETS]
    for side in (1, -1):
        s.put((X_NOSE_JETS, Y_CABIN, side * h), thruster('north' if side > 0 else 'south'))
        s.put((X_NOSE_JETS, Y_CABIN, side * (h - 1)), CONDUCTOR)
        s.put((X_NOSE_JETS, Y_WIN, side * (h - 1)), B('minecraft:lever', face='floor', facing='east', powered='false'))
        s.notes['nose_jet_lever_port' if side < 0 else 'nose_jet_lever_starboard'] = (X_NOSE_JETS, Y_WIN, side * (h - 1))

    # The gyroscope at the stern, turned at 128 rpm: a Portable Engine (32 rpm) drives a large cogwheel, which
    # turns a small one at 64; that one's axle carries a second large cogwheel, turning a second small one at 128,
    # through a gearbox into the gyroscope's shaft from below. 128 rpm x 16 SU is the engine's whole 2,048 SU.
    s.put((4, Y_CABIN, 2), B('simulated:red_portable_engine', facing='west', lit='false'))
    s.put((3, Y_CABIN, 2), B('create:large_cogwheel', axis='x'))
    s.put((3, Y_WIN, 1), B('create:cogwheel', axis='x'))
    s.put((2, Y_WIN, 1), B('create:large_cogwheel', axis='x'))
    s.put((2, Y_CABIN, 0), B('create:cogwheel', axis='x'))
    s.put((1, Y_CABIN, 0), B('create:gearbox', axis='z'))
    s.put((1, Y_WIN, 0), B('aeroworks:gyroscope', facing='down'))
    s.notes['engine'] = (4, Y_CABIN, 2)
    s.notes['gyroscope'] = (1, Y_WIN, 0)

    # Seats at the helm, the assembler on the floor by the door.
    s.put((X_HELM + 2, Y_CABIN, 0), 'create:white_seat')
    s.put((X_HELM + 1, Y_CABIN, -1), 'create:white_seat')
    s.put((X_HELM + 1, Y_CABIN, 1), 'create:white_seat')
    # (z -1, not -2: the comparators of the lift row run along z -2 in the floor layer, and a comparator cannot carry it)
    s.put((X_DOOR + 1, Y_CABIN, -1), B('simulated:physics_assembler', face='floor', facing='east'))
    s.notes['assembler'] = (X_DOOR + 1, Y_CABIN, -1)
    support_comparators(s)


SUPPORT = 'minecraft:light_gray_concrete'
LAID = ('minecraft:comparator', 'ascension_compat_sable:gravity_sensor')     # what lies on a floor and drops off without one


def support_comparators(s):
    """A comparator, like a lever, drops off unless the block under it is a full one, and a ship built block by block (a
    Schematicannon prints it in order, a player places it) loses every one that floats: the first client-less flight test
    (2026-12-15) found 18 comparators and the assembler gone from the printed ship, so the lift rows had no signal.
    A Gravity Sensor needs the same. Wherever one of them has air under it, a block of the hull's grey goes there (the belly layer, between the thrusters)."""
    for (x, y, z), st in list(s.blocks.items()):
        if st.startswith(LAID) and (x, y - 1, z) not in s.blocks:
            s.put((x, y - 1, z), SUPPORT)


def sturdy_top(state):
    """True if a block of this state has a full top face (something that hangs on its top, a comparator or a lever, can stand on it)."""
    name = state.split('[')[0]
    if name.endswith('_slab'):
        return 'type=top' in state or 'type=double' in state
    return name.endswith('concrete') or name in ('minecraft:polished_andesite', 'minecraft:smooth_stone', 'minecraft:stone')


def build():
    s = Ship()
    build_hull(s)
    build_wings(s)
    build_legs(s)
    build_machinery(s)
    check(s)
    return s


# --- checks --------------------------------------------------------------------------------------
# Sable's weights (data/sable/physics_block_properties and its tags; untagged blocks weigh 1).
WOODS = ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped')
SUPER_LIGHT = ('wool', '_fence', 'trapdoor', 'lantern', 'chain', 'ladder', 'glass_pane', 'iron_bars', 'comparator',
               'repeater') + tuple(w + suffix for w in WOODS for suffix in ('_slab', '_stairs'))
LIGHT = ('planks', '_log', '_wood', 'barrel', 'chest', 'seat', 'shaft', 'cogwheel', '_slab', '_stairs')
HEAVY = ('createpropulsion:thruster', 'cobblestone', 'basalt', 'blackstone', 'obsidian')
SUPER_HEAVY = ('aeroworks:gyroscope',)   # its own file says 4
GRAVITY = 11.0                           # Sable's default gravity, per unit of mass
THRUST = 533.333 * 1.15                  # a Thruster at full throttle on kerosene
SCAN = 10                                # Propulsion's obstructionScanLength


def block_mass(state):
    name = state.split('[')[0]
    if name in ('create:analog_lever', 'minecraft:lever'):
        return 1.0
    if any(k in name for k in SUPER_HEAVY):
        return 4.0
    if any(k in name for k in HEAVY):
        return 2.0
    if any(k in name for k in SUPER_LIGHT):
        return 0.25
    if any(k in name for k in LIGHT):
        return 0.5
    return 1.0


def centre_of_mass(s):
    m = 0.0
    c = [0.0, 0.0, 0.0]
    for p, st in s.blocks.items():
        w = block_mass(st)
        m += w
        for i in range(3):
            c[i] += w * (p[i] + 0.5)
    return m, tuple(v / m for v in c)


def check(s):
    """What has to be true for it to fly, checked on the design itself."""
    lift = s.notes['lift_thrusters']
    # every exhaust has clear air: nothing of the ship below a lift thruster, behind a main engine or beside a jet
    for (x, y, z) in lift:
        assert all((x, yy, z) not in s.blocks for yy in range(0, y)), 'something under a lift thruster at %s' % ((x, z),)
    for (x, y, z) in s.notes['main_thrusters']:
        assert all((xx, y, z) not in s.blocks for xx in range(x - SCAN, x)), 'a main engine is blocked'
    # no comparator has a powered block or lever on either side (that would switch it off in compare mode)
    powered = {p for p, st in s.blocks.items() if st == CONDUCTOR}
    for p, st in s.blocks.items():
        if not st.startswith('minecraft:comparator'):
            continue
        facing = st.split('facing=')[1].split(',')[0].rstrip(']')
        sides = ((1, 0, 0), (-1, 0, 0)) if facing in ('north', 'south') else ((0, 0, 1), (0, 0, -1))
        for d in sides:
            n = (p[0] + d[0], p[1], p[2] + d[2])
            assert n not in powered, 'a powered block beside the comparator at %s' % (p,)
    # what hangs on a floor block must have one: vanilla (and so a Schematicannon, and a player) drops it otherwise
    for p, st in s.blocks.items():
        needs = st.startswith(LAID) or (st.split('[')[0] in (
            'minecraft:lever', 'create:analog_lever', 'simulated:physics_assembler') and 'face=floor' in st)
        if needs:
            under = s.blocks.get((p[0], p[1] - 1, p[2]))
            assert under is not None and sturdy_top(under), 'nothing sturdy under %s at %s (under it: %s)' % (st.split('[')[0], p, under)
    # nothing that fires is next to a powered block it should not hear
    for p, st in s.blocks.items():
        if st.startswith('createpropulsion:thruster') and p not in lift:
            for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                n = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
                if n in powered and n[1] == Y_FLOOR and abs(n[2]) == 2:
                    raise AssertionError('a non-lift thruster beside a lift block at %s' % (p,))
    m, com = centre_of_mass(s)
    tx = sum(p[0] + 0.5 for p in lift) / len(lift)
    tz = sum(p[2] + 0.5 for p in lift) / len(lift)
    s.notes['_mass'] = m
    s.notes['_com'] = com
    s.notes['_thrust_centre'] = (tx, tz)
    on_pad = len(lift) * THRUST * LEG_H / SCAN
    s.notes['_twr_pad'] = on_pad / (m * GRAVITY)
    s.notes['_twr_air'] = len(lift) * THRUST / (m * GRAVITY)
    assert s.notes['_twr_pad'] > 1.2, 'too heavy to leave the ground on its legs (%.2f)' % s.notes['_twr_pad']


# --- output --------------------------------------------------------------------------------------
def bounds(s):
    xs = [p[0] for p in s.blocks]
    ys = [p[1] for p in s.blocks]
    zs = [p[2] for p in s.blocks]
    return (min(xs), min(ys), min(zs)), (max(xs), max(ys), max(zs))


def shift_of(s):
    lo, _ = bounds(s)
    return (-lo[0], -lo[1], -lo[2])


class Dbl(float):
    """A double (NBT type 6): a plain float is written as a float, which entity positions and a glue's corners must not be."""


# A small NBT writer (big-endian, gzip), enough for a structure template.
def _tag(value):
    if isinstance(value, Dbl):
        return 6, struct.pack('>d', value)
    if isinstance(value, bool):
        return 1, struct.pack('>b', int(value))
    if isinstance(value, int):
        return 3, struct.pack('>i', value)
    if isinstance(value, float):
        return 5, struct.pack('>f', value)
    if isinstance(value, str):
        b = value.encode('utf-8')
        return 8, struct.pack('>H', len(b)) + b
    if isinstance(value, list):
        if not value:
            return 9, struct.pack('>bi', 0, 0)
        types = [_tag(v) for v in value]
        return 9, struct.pack('>bi', types[0][0], len(value)) + b''.join(t[1] for t in types)
    if isinstance(value, dict):
        out = b''
        for k, v in value.items():
            t, payload = _tag(v)
            kb = k.encode('utf-8')
            out += struct.pack('>bH', t, len(kb)) + kb + payload
        return 10, out + b'\x00'
    raise TypeError(type(value))


def write_nbt(path, root):
    t, payload = _tag(root)
    data = struct.pack('>bH', t, 0) + payload
    os.makedirs(os.path.dirname(path), exist_ok=True)
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode='wb', mtime=0) as f:
        f.write(data)
    with open(path, 'wb') as f:
        f.write(buf.getvalue())


def write_schematic(s, path):
    shift = shift_of(s)
    lo, hi = bounds(s)
    size = [hi[i] - lo[i] + 1 for i in range(3)]
    palette, index = [], {}
    blocks = []
    for pos in sorted(s.blocks, key=lambda p: (p[1], p[0], p[2])):
        st = s.blocks[pos]
        if st not in index:
            index[st] = len(palette)
            name = st.split('[')[0]
            entry = {'Name': name}
            if '[' in st:
                entry['Properties'] = dict(kv.split('=') for kv in st[st.index('[') + 1:-1].split(','))
            palette.append(entry)
        b = {'pos': [pos[i] + shift[i] for i in range(3)], 'state': index[st]}
        if pos in s.nbt:
            b['nbt'] = dict(s.nbt[pos], id=st.split('[')[0])
        blocks.append(b)
    write_nbt(path, {'DataVersion': DATA_VERSION, 'size': size, 'palette': palette, 'blocks': blocks,
                     'entities': [glue_entity(size)]})
    return size


def glue_entity(size):
    """One Super Glue over the whole ship. The Physics Assembler takes only the blocks that are glued to the one it stands on
    (its own ponder: "use Super Glue to select a group of blocks, then pull the lever"), so a schematic of loose blocks makes a ship of
    two blocks (found by the flight test, 2026-12-15). A glue holds every pair of touching blocks inside its box, and nothing
    outside it, so the pad under the legs stays out. Create's cannon prints it after the blocks and spends one glue's wear."""
    # A glue entity stands at the bottom middle of its box (the first try put it at the middle and the box came out 7.5 blocks
    # too high, which left the four legs out of the ship): From and To are the box's corners relative to that point.
    at = [size[0] / 2.0, 0.0, size[2] / 2.0]
    return {'pos': [Dbl(v) for v in at], 'blockPos': [int(v) for v in at],
            'nbt': {'id': 'create:super_glue', 'Pos': [Dbl(v) for v in at],
                    'From': [Dbl(-size[0] / 2.0), Dbl(0.0), Dbl(-size[2] / 2.0)],
                    'To': [Dbl(size[0] / 2.0), Dbl(float(size[1])), Dbl(size[2] / 2.0)]}}


def snbt(d):
    parts = []
    for k, v in d.items():
        if isinstance(v, bool):
            parts.append(f'{k}:{int(v)}b')
        elif isinstance(v, int):
            parts.append(f'{k}:{v}')
        elif isinstance(v, float):
            parts.append(f'{k}:{v}f')
        else:
            parts.append(f'{k}:"{v}"')
    return '{' + ','.join(parts) + '}'


def commands(s, origin):
    """Place the ship bottom layer first: each layer's plain blocks as fills along x where a run repeats, then the
    blocks that carry settings as single setblocks. Returns [(layer_y, [command, ...]), ...]."""
    shift = shift_of(s)
    out = []
    for y in sorted({p[1] for p in s.blocks}):
        lines = []
        layer = {p: st for p, st in s.blocks.items() if p[1] == y}
        done = set()
        for p in sorted(layer, key=lambda q: (q[2], q[0])):
            if p in done:
                continue
            st = layer[p]
            w = tuple(origin[i] + p[i] + shift[i] for i in range(3))
            if p in s.nbt:
                lines.append(f'setblock {w[0]} {w[1]} {w[2]} {st}{snbt(s.nbt[p])}')
                done.add(p)
                continue
            run = [p]
            q = (p[0] + 1, p[1], p[2])
            while q in layer and layer[q] == st and q not in s.nbt:
                run.append(q)
                q = (q[0] + 1, q[1], q[2])
            done.update(run)
            if len(run) == 1:
                lines.append(f'setblock {w[0]} {w[1]} {w[2]} {st}')
            else:
                e = tuple(origin[i] + run[-1][i] + shift[i] for i in range(3))
                lines.append(f'fill {w[0]} {w[1]} {w[2]} {e[0]} {e[1]} {e[2]} {st}')
        out.append((y + shift[1], lines))
    return out


# --- previews ------------------------------------------------------------------------------------
COLOURS = {
    'minecraft:white_concrete': (232, 234, 236), 'minecraft:light_gray_concrete': (140, 140, 134),
    'minecraft:orange_concrete': (224, 97, 1), 'minecraft:gray_concrete': (54, 57, 61),
    'minecraft:smooth_stone_slab': (160, 160, 160), 'minecraft:polished_andesite': (132, 134, 133), 'minecraft:acacia_slab': (168, 90, 50),
    'minecraft:quartz_stairs': (236, 230, 222), 'minecraft:smooth_quartz_slab': (236, 230, 222),
    'minecraft:birch_slab': (216, 200, 150), 'minecraft:light_blue_stained_glass': (110, 160, 220),
    'minecraft:light_blue_stained_glass_pane': (110, 160, 220), 'minecraft:iron_bars': (150, 150, 150),
    'minecraft:ladder': (125, 96, 56), 'minecraft:comparator': (160, 150, 150),
    'ascension_compat_sable:gravity_sensor': (170, 160, 130), 'minecraft:lever': (110, 100, 90),
    'createpropulsion:thruster': (180, 140, 70), 'create:analog_lever': (150, 140, 120),
    'simulated:red_portable_engine': (160, 40, 36), 'create:gearbox': (150, 140, 120),
    'aeroworks:gyroscope': (190, 150, 80), 'create:white_seat': (230, 230, 230),
    'simulated:physics_assembler': (150, 140, 120), 'minecraft:iron_trapdoor': (200, 200, 204),
    'create:large_cogwheel': (150, 120, 80), 'create:cogwheel': (150, 120, 80),
}


def previews(s, out_dir):
    spec = importlib.util.spec_from_file_location('rsp', os.path.join(HERE, 'render-structure-preview.py'))
    rsp = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(rsp)
    for name, c in COLOURS.items():
        rsp.STATE_GUESS[name] = c
    vox = dict(s.blocks)
    os.makedirs(out_dir, exist_ok=True)
    rsp.render_iso_states(vox, (-1, -0.7, -1.2), os.path.join(out_dir, 'iso-nose-port.png'), scale=14,
                          title='starter spaceship: nose, port side')
    rsp.render_iso_states(vox, (1, -0.6, 1.1), os.path.join(out_dir, 'iso-stern-starboard.png'), scale=14,
                          title='starter spaceship: stern, starboard side')
    rsp.render_iso_states(vox, (0.001, -0.02, 1), os.path.join(out_dir, 'side.png'), scale=14,
                          title='starter spaceship: side elevation')
    rsp.render_iso_states(vox, (0.001, -1, 0.002), os.path.join(out_dir, 'top.png'), scale=14,
                          title='starter spaceship: from above')
    rsp.render_perspective(vox, (40, 6, 30), (10, 8, 0), os.path.join(out_dir, 'camera-40m.png'), fov=50,
                           ground_y=-0.5, title='about 45 blocks off, nose quarter')


def material_list(s):
    c = Counter()
    for st in s.blocks.values():
        c[st.split('[')[0]] += 1
    return c


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--origin', nargs=3, type=int, default=[0, 100, 0],
                    help='world position of the schematic\'s corner (its lowest x, y and z)')
    ap.add_argument('--plan', nargs=2, type=float, metavar=('T0', 'STEP'),
                    help='also write the layers as CameraPath cues: layer n at T0 + n * STEP seconds')
    ap.add_argument('--no-previews', action='store_true')
    args = ap.parse_args()

    s = build()
    size = write_schematic(s, SCHEMATIC)
    shift = shift_of(s)
    os.makedirs(DESIGN, exist_ok=True)
    layers = commands(s, args.origin)
    with open(os.path.join(DESIGN, 'build-commands.txt'), 'w', newline='\n') as f:
        f.write('# The starter spaceship, bottom layer first (tools/generate-starter-spaceship.py --origin %d %d %d).\n'
                % tuple(args.origin))
        f.write('# Corner (lowest x y z): %d %d %d. Size %d x %d x %d. Nose toward +x (east).\n'
                % (*args.origin, *size))
        for y, lines in layers:
            f.write('# layer y=%d\n' % (args.origin[1] + y))
            for line in lines:
                f.write(line + '\n')
    if args.plan:
        t0, step = args.plan
        with open(os.path.join(DESIGN, 'build-cues.txt'), 'w', newline='\n') as f:
            for n, (y, lines) in enumerate(layers):
                for line in lines:
                    f.write('at %.2f cmd %s\n' % (t0 + n * step, line))
    if not args.no_previews:
        previews(s, DESIGN)
    n = s.notes
    print('mass %.1f, centre of mass x %.2f y %.2f z %.2f; lift centre x %.2f z %.2f' % (
        n['_mass'], *n['_com'], *n['_thrust_centre']))
    print('thrust to weight: %.2f on its legs, %.2f clear of the ground' % (n['_twr_pad'], n['_twr_air']))
    print('schematic: %s  size %s  blocks %d  layers %d  commands %d' % (
        os.path.relpath(SCHEMATIC, ROOT), size, len(s.blocks), len(layers), sum(len(l) for _, l in layers)))
    print('design-to-schematic shift: %s' % (shift,))
    for name, pos in sorted(n.items()):
        if name.startswith('_') or not isinstance(pos, tuple):
            continue
        print('  %-26s design %s  schematic %s' % (name, pos, tuple(pos[i] + shift[i] for i in range(3))))
    for name, k in sorted(material_list(s).items(), key=lambda kv: -kv[1]):
        print('  %5d  %s' % (k, name))


if __name__ == '__main__':
    main()
