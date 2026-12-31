#!/usr/bin/env python3
"""Designs the MIRA MD-950 and checks it. Run from anywhere:

    python3 tools/design_ship.py

It writes the block list the mod spawns from (data/claudespace/ship/) and the placeholder art, then
fails if part of the ship is detached or a room cannot be walked to. Needs Pillow.

Offsets are for a ship with its nose to the north (-z); -x is port. y = 0 is the lower deck's floor.
"""
import sys
from collections import deque

from design_art import DATA, PARTS, write_art, write_json

LEG_LENGTH = 4
HULL_CELLS = {}
S = "claudespace:"

LEG_MOUNTS = [(-7, 0, -13), (7, 0, -13), (-8, 0, 13), (8, 0, 13)]
THRUSTERS = [(0, -1, -12), (-4, -1, 12), (4, -1, 12)]
ENGINES = [(0, 2, 18), (-3, 2, 18), (3, 2, 18), (-4, 6, 18), (4, 6, 18)]
PILOT_SEAT = (-2, 5, -17)


def state(name, **properties):
    name = name if ":" in name else S + name
    if properties:
        name += "[" + ",".join("%s=%s" % (k, str(v).lower()) for k, v in sorted(properties.items())) + "]"
    return name


def put(x, y, z, name, **properties):
    HULL_CELLS[(x, y, z)] = state(name, **properties)


def fill(x1, x2, y1, y2, z1, z2, name, **properties):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            for z in range(z1, z2 + 1):
                put(x, y, z, name, **properties)


def clear(x1, x2, y1, y2, z1, z2):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            for z in range(z1, z2 + 1):
                HULL_CELLS.pop((x, y, z), None)


# ---------------------------------------------------------------------------------------- shell

def half_width(z):
    if z < -22 or z > 17:
        return -1
    return {-22: 3, -21: 4, -20: 5, -19: 6, 16: 6, 17: 5}.get(z, 7)


def front(y):
    """The nose slopes back as it rises above the bridge floor."""
    return {7: -21, 8: -20, 9: -19, 10: -18}.get(y, -22)


def perimeter(x, z):
    return abs(x) >= half_width(z) or abs(x) > half_width(z - 1) or abs(x) > half_width(z + 1)


def inward(x, z):
    if z == -22:
        return "south"
    if z == 17:
        return "north"
    return "west" if x > 0 else "east"


def shell():
    for z in range(-22, 18):
        for x in range(-half_width(z), half_width(z) + 1):
            edge = perimeter(x, z)
            put(x, 0, z, "hull_plate" if edge else "belly")
            put(x, 4, z, "hull_plate" if edge else "deck")
            for y in (1, 2, 3, 5, 6, 7):
                if edge and z >= front(y):
                    put(x, y, z, "hull_wall", facing=inward(x, z))
            if z >= -10:
                put(x, 8, z, "hull_plate" if edge else "roof")

    # Bridge: windowed sides, a sloping nose of canopy glass and a skylight.
    for y, z in ((6, -22), (7, -21), (8, -20), (9, -19)):
        for x in range(-half_width(z), half_width(z) + 1):
            put(x, y, z, "canopy", facing="north")
    for z in range(-21, -11):
        for x in range(-half_width(z), half_width(z) + 1):
            if not perimeter(x, z):
                continue
            for y in range(6, 10):
                if z <= front(y):
                    continue
                if y == 9:
                    put(x, y, z, "hull_wall", facing=inward(x, z))
                elif z % 4 == 0:
                    put(x, y, z, "bulkhead")
                else:
                    put(x, y, z, "minecraft:glass")
    for z in range(-18, -10):
        for x in range(-half_width(z), half_width(z) + 1):
            if perimeter(x, z):
                put(x, 10, z, "bulkhead")
            elif z > -15:
                put(x, 10, z, "roof")
            elif x in (-4, 0, 4) or z == -15:
                put(x, 10, z, "bulkhead")
            else:
                put(x, 10, z, "minecraft:glass")
    for x in (-4, 0, 4):
        put(x, 10, -12, "roof_light")

    # Galley side windows.
    for z in (-9, -8, -6, -5, -3, -2):
        for side in (-7, 7):
            put(side, 6, z, "minecraft:glass")


def exterior():
    for side in (-1, 1):
        for z in range(-2, 18):
            put(8 * side, 0, z, "hull_plate")
            if -1 <= z <= 16:
                put(8 * side, 1, z, "minecraft:orange_concrete" if 2 <= z <= 5 else "hull_plate")
        for z in range(2, 15):
            put(9 * side, 0, z, "hull_plate")
        put(8 * side, 0, 17, "minecraft:sea_lantern")
    fill(-1, 1, 1, 3, 18, 18, "minecraft:polished_blackstone")
    for x, y, z in ENGINES:
        put(x, y, z, "minecraft:sea_lantern")
        put(x, y + 1, z, "minecraft:polished_blackstone")
    for pos in THRUSTERS:
        put(*pos, "minecraft:sea_lantern")


# ---------------------------------------------------------------------------------------- rooms

def door(cells, y, kind="sliding_door", facing="north"):
    """`cells` are (x, z) pairs from the door's left to its right: two of them, or three."""
    sides = ("left", "right") if len(cells) == 2 else ("left", "middle", "right")
    for (x, z), side in zip(cells, sides):
        for dy, half in enumerate(("lower", "upper")):
            put(x, y + dy, z, kind, facing=facing, half=half, open=False, side=side)


def sign(name, cells, y, facing):
    """`cells` are (x, z) pairs from the left of someone reading the front."""
    for i, (x, z) in enumerate(cells):
        put(x, y, z, "sign_%s_%d" % (name, i), facing=facing)


def lower_deck():
    # Ramp bay: bulkhead to the Cryo Bay, port wall, rear wall.
    fill(-6, 6, 1, 3, -4, -4, "wall_panel")
    fill(-3, -3, 1, 3, -3, 12, "wall_panel")
    fill(-3, 3, 1, 3, 13, 13, "wall_panel")
    for z in (-1, 1, 6, 9, 12):
        fill(-3, -3, 1, 3, z, z, "pillar")
    door([(-1, -4), (0, -4), (1, -4)], 1)
    sign("cryo_bay", [(-1, -4), (0, -4), (1, -4)], 3, "south")
    fill(-2, -2, 1, 3, -4, -4, "pillar")
    fill(2, 2, 1, 3, -4, -4, "pillar")
    put(3, 2, -4, "wall_screen", facing="south")
    put(4, 2, -4, "wall_screen", facing="south")

    # Three lit suit stalls to starboard.
    fill(6, 6, 1, 3, -3, 5, "wall_panel")
    for z in (-1, 1, 3, 5):
        fill(5, 5, 1, 3, z, z, "pillar")
    for number, z in enumerate((0, 2, 4), 1):
        put(5, 1, z, "suit_legs", facing="west")
        put(5, 2, z, "suit_torso", facing="west")
        sign("eva%d" % number, [(5, z)], 3, "west")
    put(5, 1, -3, "crate_stack", facing="west")
    put(4, 1, -3, "crate", facing="north")
    put(5, 1, -2, "side_console", facing="west")

    fill(3, 6, 1, 3, 6, 6, "wall_panel")
    fill(3, 3, 1, 3, 7, 12, "wall_panel")
    for z in (6, 9, 12):
        fill(3, 3, 1, 3, z, z, "pillar")

    # Hatch surround, floor details, controls.
    for z in range(-1, 6):
        put(-2, 0, z, "belly_hazard")
        put(2, 0, z, "belly_hazard")
    for x in (-1, 0, 1):
        put(x, 0, -2, "belly_hazard")
        for z in (7, 8):
            put(x, 0, z, "belly_grate")
        put(x, 0, -1, "ramp_hatch")
        for z in range(0, 6):
            put(x, 0, z, "ramp_hatch")
    put(-2, 1, -3, "duffel", facing="east")
    put(2, 1, -3, "caution_sign", facing="south")
    put(2, 2, -3, "ramp_control", facing="south", down=False)
    put(-2, 2, 0, "ramp_control", facing="east", down=False)

    # Airlocks: port and starboard.
    for side, wall, inner, outer in ((-1, -3, "east", "east"), (1, 3, "west", "west")):
        xs = sorted((4 * side, 6 * side))
        fill(xs[0], xs[1], 1, 3, 8, 8, "wall_panel")
        fill(min(wall, 6 * side), max(wall, 6 * side), 1, 3, 13, 13, "wall_panel")
        door([(wall, 10), (wall, 11)], 1, facing="east")
        cells = [(wall, 11), (wall, 10)] if inner == "east" else [(wall, 10), (wall, 11)]
        sign("airlock", cells, 3, inner)
        for x in range(xs[0], xs[1] + 1):
            put(x, 0, 10, "belly_hazard")
            put(x, 0, 11, "belly_hazard")
        for z in (10, 11):
            put(7 * side, 1, z, "airlock_hatch", facing=outer)
            put(7 * side, 2, z, "airlock_hatch", facing=outer)
        put(5 * side, 4, 10, "deck_light")

    stairwell()
    cryo_bay()

    for x, z in ((1, -2), (-1, -2), (1, 2), (4, 2), (1, 9), (-1, 9)):
        put(x, 4, z, "deck_light")


def stairwell():
    for y1, y2 in ((1, 3), (5, 7)):
        fill(-6, -4, y1, y2, 2, 2, "wall_panel")
        fill(-6, -4, y1, y2, 8, 8, "wall_panel")
    door([(-3, 3), (-3, 4)], 1, facing="east")
    sign("stairs", [(-3, 4), (-3, 3)], 3, "east")

    clear(-6, -4, 4, 4, 5, 7)
    put(-6, 1, 5, "lit_step", facing="south")
    put(-6, 2, 6, "lit_step", facing="south")
    fill(-6, -4, 2, 2, 7, 7, "deck_grate")
    put(-4, 3, 6, "lit_step", facing="north")
    put(-4, 4, 5, "lit_step", facing="north")
    put(-5, 2, 5, "railing", facing="west")
    put(-5, 3, 6, "railing", facing="west")
    put(-6, 5, 5, "railing", facing="north")
    put(-5, 5, 5, "railing", facing="north")

    put(-6, 2, 3, "stencil_d", facing="east")
    put(-6, 2, 4, "extinguisher", facing="east")
    put(-6, 6, 3, "stencil_c", facing="east")
    put(-6, 4, 3, "deck_light")
    put(-5, 8, 5, "roof_light")


def cryo_bay():
    fill(-6, 6, 1, 3, -17, -17, "wall_panel")
    for number, z in enumerate((-16, -14, -12, -10, -8), 1):
        put(4, 1, z, "cryo_foot", facing="west")
        put(5, 1, z, "cryo_head_%d" % number, facing="west")
        put(3, 1, z + 1, "cryo_post_%d" % number, facing="west")
    for z in range(-16, -4):
        put(1, 0, z, "belly_line")
        put(6, 3, z, "ceiling_pipes", facing="north")
        put(-6, 3, z, "ceiling_pipes", facing="north")
    for z in (-15, -11, -7):
        fill(7, 7, 1, 3, z, z, "pillar")
    for z in (-12, -11):
        put(-7, 2, z, "wall_screen", facing="east")
    for z in (-14, -9):
        fill(-7, -7, 1, 3, z, z, "pillar")
    put(-6, 1, -16, "crate_stack", facing="east")
    put(-6, 1, -15, "crate", facing="east")
    put(-6, 1, -6, "duffel", facing="east")
    for z in (-14, -10, -6):
        put(-3, 4, z, "deck_light")
        put(2, 4, z, "deck_light")


def bridge():
    fill(-6, 6, 5, 9, -11, -11, "wall_panel")
    door([(-1, -11), (0, -11), (1, -11)], 5, kind="bridge_door")
    sign("bridge_galley", [(-1, -11), (0, -11), (1, -11)], 7, "south")
    fill(-2, -2, 5, 7, -11, -11, "pillar")
    fill(2, 2, 5, 7, -11, -11, "pillar")
    put(2, 6, -10, "keypad", facing="south")

    for x in (-3, -2, -1):
        put(x, 5, -19, "flight_console", facing="south")
    for x in (0, 1, 2, 3):
        put(x, 5, -19, "side_console", facing="south")
    put(*PILOT_SEAT, "pilot_seat", facing="north")
    put(2, 5, -17, "copilot_seat", facing="north")

    for x in (-1, 0, 1):
        for z in (-15, -14, -13):
            put(x, 5, z, "holo_table_edge", facing="north")
    put(0, 5, -14, "holo_table", facing="north")

    for z in (-16, -14):
        put(-6, 5, z, "side_console", facing="east")
        put(6, 5, z, "side_console", facing="west")
    for x, z in ((-4, -20), (4, -20), (-6, -12), (6, -12)):
        put(x, 5, z, "minecraft:potted_fern")

    # The loft above the door back to the galley.
    fill(-6, 6, 8, 8, -12, -12, "bulkhead")
    fill(-6, 6, 9, 9, -12, -12, "railing", facing="north")


def galley():
    for x in (-2, 2):
        fill(x, x, 5, 7, -3, -3, "pillar")

    for z in range(-9, -4):
        put(-4, 5, z, "table", facing="north")
        put(-5, 5, z, "minecraft:acacia_slab")
        put(-3, 5, z, "minecraft:acacia_slab")

    for z, couch in zip(range(-8, -4), ("couch_orange", "couch", "couch_yellow", "couch")):
        put(5, 5, z, couch, facing="west")
    put(4, 5, -9, "couch_teal", facing="south")
    put(3, 5, -9, "couch", facing="south")
    for x in (2, 3, 4):
        for z in range(-8, -4):
            put(x, 5, z, "rug", facing="north")
    put(3, 5, -7, "coffee_table", facing="north")

    put(-6, 5, 0, "fridge", facing="east")
    put(-6, 6, 0, "fridge_top", facing="east")
    put(-6, 5, -1, "sink", facing="east")
    put(-6, 5, -2, "stove", facing="east")
    put(-6, 5, -3, "microwave", facing="east")
    put(-6, 5, -4, "counter", facing="east")
    for z in range(-4, 0):
        put(-6, 7, z, "upper_cabinet", facing="east")
    for z in (-2, -1):
        put(-4, 5, z, "counter", facing="east")
    for x, z, plant in ((6, 0, "potted_azalea_bush"), (6, -10, "potted_azalea_bush"), (-6, -10, "potted_fern")):
        put(x, 5, z, "minecraft:" + plant)

    for x in (-4, 0, 4):
        for z in (-8, -4, 0):
            put(x, 8, z, "roof_light")


def corridor_and_quarters():
    fill(-6, 6, 5, 7, 1, 1, "wall_panel")
    door([(-1, 1), (0, 1), (1, 1)], 5)
    sign("galley_quarters", [(1, 1), (0, 1), (-1, 1)], 7, "north")
    fill(-2, -2, 5, 7, 1, 1, "pillar")
    fill(2, 2, 5, 7, 1, 1, "pillar")

    fill(-3, -3, 5, 7, 2, 14, "wall_panel")
    fill(3, 3, 5, 7, 2, 14, "wall_panel")
    fill(-6, 6, 5, 7, 15, 15, "wall_panel")
    for z in (5, 8, 9, 13):
        fill(-3, -3, 5, 7, z, z, "pillar")
    for z in (5, 8, 13):
        fill(3, 3, 5, 7, z, z, "pillar")
    door([(-3, 3), (-3, 4)], 5, facing="east")
    sign("stairs", [(-3, 4), (-3, 3)], 7, "east")
    door([(3, 6), (3, 7)], 5, facing="east")
    sign("quarters", [(3, 6), (3, 7)], 7, "west")

    for z in range(2, 15):
        put(-2, 4, z, "deck_strip", facing="west")
        put(2, 4, z, "deck_strip", facing="east")
        put(-1, 7, z, "ceiling_pipes", facing="north")
        put(1, 7, z, "ceiling_pipes", facing="north")
    for z in (10, 11):
        put(-3, 6, z, "conduit_panel", facing="east")
    put(1, 5, 9, "caution_sign", facing="south")
    put(-2, 5, 14, "minecraft:potted_fern")
    put(2, 5, 12, "crate", facing="west")
    for z in (4, 8, 12):
        put(0, 8, z, "roof_light")

    for z in (3, 4, 10, 11):
        put(5, 5, z, "bunk", facing="north")
    for z in (13, 14):
        put(6, 5, z, "locker", facing="west")
        put(6, 6, z, "locker", facing="west")
    for z in (5, 11):
        put(5, 8, z, "roof_light")


def build():
    shell()
    lower_deck()
    bridge()
    galley()
    corridor_and_quarters()
    exterior()


# ---------------------------------------------------------------------------------------- ramp and legs

def ramp_cells():
    """Top to bottom. Each block drops half a metre; the foot of the ramp is on the ground."""
    cells = []
    for i in range(10):
        for x, edge in ((-1, "left"), (0, "none"), (1, "right")):
            cells.append(((x, -(i // 2), i - 1), state("ramp", facing="north", part="upper" if i % 2 == 0 else "lower",
                                                        edge=edge, tip=i >= 8)))
    return cells


def legs():
    cells = {}
    for x, y, z in LEG_MOUNTS:
        for depth in range(1, LEG_LENGTH):
            cells[(x, y - depth, z)] = "minecraft:polished_basalt"
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            cells[(x + dx, y - LEG_LENGTH, z + dz)] = "minecraft:polished_blackstone"
    return cells


# ---------------------------------------------------------------------------------------- checks

def parse(value):
    name, _, rest = value.partition("[")
    return name, dict(p.split("=") for p in rest.rstrip("]").split(",") if p)


def turn(box, facing):
    x1, y1, z1, x2, y2, z2 = box
    return {"north": (x1, y1, z1, x2, y2, z2), "east": (16 - z2, y1, x1, 16 - z1, y2, x2),
            "south": (16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1), "west": (z1, y1, 16 - x2, z2, y2, 16 - x1)}[facing]


def hitboxes(value, doors_open=True):
    """Collision boxes in pixels, mirroring the Java shapes."""
    name, props = parse(value)
    short = name.split(":")[1]
    facing = props.get("facing", "north")
    full = [(0, 0, 0, 16, 16, 16)]
    if short in ("sliding_door", "bridge_door"):
        boxes = {"left": [(0, 0, 6, 3, 16, 10)], "middle": [], "right": [(13, 0, 6, 16, 16, 10)]}[props["side"]] if doors_open else [(0, 0, 6, 16, 16, 10)]
    elif short == "ramp":
        boxes = [(0, 10, 0, 16, 16, 8), (0, 6, 8, 16, 12, 16)] if props["part"] == "upper" else [(0, 2, 0, 16, 8, 8), (0, 0, 8, 16, 4, 16)]
    elif short == "ramp_control":
        boxes = []
    elif short == "pilot_seat":
        boxes = [(2, 0, 2, 14, 8, 14)]
    elif short == "acacia_slab":
        boxes = [(0, 0, 0, 16, 8, 16)]
    elif short.startswith("potted_"):
        boxes = [(5, 0, 5, 11, 6, 11)]
    elif short in ("cryo_foot",) or short.startswith("cryo_head"):
        boxes = [(0, 0, 0, 16, 9, 16)]
    elif short in PARTS:
        boxes = PARTS[short]["boxes"] if PARTS[short]["collide"] else []
    else:
        boxes = full
    return [turn(b, facing) for b in boxes]


def detached(cells):
    """Sable splits off any part that does not touch the rest by a face or an edge."""
    steps = [(x, y, z) for x in (-1, 0, 1) for y in (-1, 0, 1) for z in (-1, 0, 1) if 1 <= abs(x) + abs(y) + abs(z) <= 2]
    seen = {(0, 0, -13)}
    queue = deque(seen)
    while queue:
        x, y, z = queue.popleft()
        for dx, dy, dz in steps:
            n = (x + dx, y + dy, z + dz)
            if n in cells and n not in seen:
                seen.add(n)
                queue.append(n)
    return sorted(set(cells) - seen)


def walkable(cells):
    """Flood fills where a 0.6 x 1.8 player can walk, without jumping, from the ground behind the ramp."""
    grid = {}
    for (x, y, z), value in cells.items():
        for x1, y1, z1, x2, y2, z2 in hitboxes(value):
            solid = (x - 0.5 + x1 / 16, y + y1 / 16, z - 0.5 + z1 / 16, x - 0.5 + x2 / 16, y + y2 / 16, z - 0.5 + z2 / 16)
            for i in range(int((solid[0] + 100) // 1), int((solid[3] + 100) // 1) + 1):
                for k in range(int((solid[2] + 100) // 1), int((solid[5] + 100) // 1) + 1):
                    grid.setdefault((i - 100, k - 100), []).append(solid)

    def near(px, pz):
        out = set()
        for i in (px - 0.3, px + 0.3):
            for k in (pz - 0.3, pz + 0.3):
                out.update(grid.get((int((i + 100) // 1) - 100, int((k + 100) // 1) - 100), ()))
        return [b for b in out if b[0] < px + 0.299 and b[3] > px - 0.299 and b[2] < pz + 0.299 and b[5] > pz - 0.299]

    start = (0.0, -4.0, 12.0)
    seen = {start}
    queue = deque([start])
    while queue:
        px, py, pz = queue.popleft()
        for dx, dz in ((0.25, 0), (-0.25, 0), (0, 0.25), (0, -0.25)):
            nx, nz = px + dx, pz + dz
            if not (-12 <= nx <= 12 and -25 <= nz <= 22):
                continue
            boxes = near(nx, nz)
            floor = max([b[4] for b in boxes if b[4] <= py + 0.601] + [-4.0])
            if floor < py - 1.5 or any(b[1] < floor + 1.799 and b[4] > floor + 0.001 for b in boxes):
                continue
            n = (nx, floor, nz)
            if n not in seen:
                seen.add(n)
                queue.append(n)
    return seen


GOALS = {
    "top of the ramp": (0, 1, -2), "EVA 1": (4, 1, 0), "EVA 2": (4, 1, 2), "EVA 3": (4, 1, 4),
    "cryo bay, far end": (3, 1, -16), "cryo pod 5": (3, 1, -8), "port airlock": (-5, 1, 10), "starboard airlock": (5, 1, 11),
    "stair landing": (-5, 3, 7), "deck C landing": (-5, 5, 3), "corridor": (0, 5, 12), "quarters": (4, 5, 7),
    "galley": (0, 5, -6), "kitchen": (-5, 5, -2), "bridge": (0, 5, -12), "beside the pilot seat": (-2, 5, -16),
    "bridge consoles": (0, 5, -18),
}


def check():
    ramp = dict(ramp_cells())
    hatch = [pos for pos, value in HULL_CELLS.items() if value == S + "ramp_hatch"]
    closed = {**HULL_CELLS, **legs()}
    lowered = {**{p: v for p, v in closed.items() if p not in hatch}, **ramp}
    problems = []
    for label, cells in (("ramp raised", closed), ("ramp lowered", lowered)):
        loose = detached(cells)
        if loose:
            problems.append("%s: %d blocks not attached to the ship, e.g. %s" % (label, len(loose), loose[:8]))
    reached = walkable(lowered)
    for name, (x, y, z) in GOALS.items():
        if not any(abs(px - x) <= 0.5 and abs(py - y) <= 0.3 and abs(pz - z) <= 0.5 for px, py, pz in reached):
            problems.append("cannot walk from the ground to: " + name)
    for pos in [p for p in closed if p[1] < -4]:
        problems.append("block below the feet: %s" % (pos,))
    return problems


# ---------------------------------------------------------------------------------------- output

def export():
    ramp = ramp_cells()
    hatch = [(pos, value) for pos, value in HULL_CELLS.items() if value == S + "ramp_hatch"]
    palette = []

    def rows(cells):
        out = []
        for pos, value in cells:
            if value not in palette:
                palette.append(value)
            out.append([*pos, palette.index(value)])
        return out

    layout = {"hull": rows(sorted(HULL_CELLS.items())), "ramp": rows(ramp), "hatch": rows(sorted(hatch)),
              "legs": LEG_MOUNTS, "thrusters": THRUSTERS, "engines": ENGINES, "seat": PILOT_SEAT}
    layout["palette"] = palette
    write_json(DATA / "mira_md950.json", layout)


def main():
    write_art()
    build()
    problems = check()
    export()
    print("%d hull blocks, %d ramp blocks" % (len(HULL_CELLS), len(ramp_cells())))
    for problem in problems:
        print("PROBLEM:", problem)
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
