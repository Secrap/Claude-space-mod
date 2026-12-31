"""Placeholder textures, block models and the part list for the MIRA MD-950 interior."""
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = ROOT / "assets/claudespace"
DATA = ROOT / "data/claudespace/ship"
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}

HULL, HULL_D = (62, 66, 74), (44, 47, 54)
WHITE, WHITE_D = (208, 211, 210), (168, 172, 174)
FRAME, FRAME_D = (50, 54, 60), (30, 33, 38)
FLOOR, FLOOR_D = (72, 76, 82), (46, 49, 55)
ORANGE, YELLOW = (212, 100, 36), (236, 182, 40)
GLOW, SCREEN, CYAN = (214, 244, 255), (16, 42, 52), (112, 218, 236)
TEAL, WOOD, OLIVE, TAN = (40, 118, 122), (176, 112, 62), (96, 104, 60), (168, 138, 92)
RED, BLACK = (168, 40, 34), (18, 20, 24)

FONT = {  # 5x7
    "A": "01110 10001 10001 11111 10001 10001 10001", "B": "11110 10001 11110 10001 10001 10001 11110",
    "C": "01110 10001 10000 10000 10000 10001 01110", "D": "11110 10001 10001 10001 10001 10001 11110",
    "E": "11111 10000 11110 10000 10000 10000 11111", "G": "01110 10001 10000 10111 10001 10001 01110",
    "I": "11111 00100 00100 00100 00100 00100 11111", "K": "10001 10010 11100 10010 10001 10001 10001",
    "L": "10000 10000 10000 10000 10000 10000 11111", "O": "01110 10001 10001 10001 10001 10001 01110",
    "P": "11110 10001 10001 11110 10000 10000 10000", "Q": "01110 10001 10001 10001 10101 10010 01101",
    "R": "11110 10001 10001 11110 10100 10010 10001", "S": "01111 10000 01110 00001 00001 00001 11110",
    "T": "11111 00100 00100 00100 00100 00100 00100", "U": "10001 10001 10001 10001 10001 10001 01110",
    "V": "10001 10001 10001 10001 01010 01010 00100", "Y": "10001 01010 00100 00100 00100 00100 00100",
    "1": "00100 01100 00100 00100 00100 00100 01110", "2": "01110 10001 00001 00110 01000 10000 11111",
    "3": "11110 00001 00110 00001 00001 10001 01110", "4": "00010 00110 01010 10010 11111 00010 00010",
    "5": "11111 10000 11110 00001 00001 10001 01110", " ": "000 000 000 000 000 000 000",
}

textures = {}


def text_width(text):
    return sum(len(FONT[c].split()[0]) + 1 for c in text) - 1


def write_text(draw, x, y, text, colour, scale=1):
    for char in text:
        rows = FONT[char].split()
        for j, row in enumerate(rows):
            for i, bit in enumerate(row):
                if bit == "1":
                    draw.rectangle([x + i * scale, y + j * scale, x + (i + 1) * scale - 1, y + (j + 1) * scale - 1], fill=colour)
        x += (len(rows[0]) + 1) * scale


def tex(name, base, paint=None, size=16, noise=4):
    """Registers a texture: a flat colour with a little grain, then whatever `paint` draws on it."""
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0) if base is None else base + (255,))
    if base is not None and noise:
        rng = random.Random(name)
        for x in range(size):
            for y in range(size):
                shift = rng.randint(-noise, noise)
                r, g, b, a = image.getpixel((x, y))
                image.putpixel((x, y), (max(0, min(255, r + shift)), max(0, min(255, g + shift)), max(0, min(255, b + shift)), a))
    if paint:
        paint(ImageDraw.Draw(image), image)
    textures[name] = image
    return name


def border(colour):
    return lambda d, _: d.rectangle([0, 0, 15, 15], outline=colour + (255,))


def make_textures():
    tex("hull", HULL, border(HULL_D))
    tex("white", WHITE, lambda d, _: (d.rectangle([0, 0, 15, 15], outline=FRAME), d.line([1, 1, 14, 1], fill=(232, 234, 232))))
    tex("frame", FRAME, border(FRAME_D))
    tex("pillar", FRAME, lambda d, _: (border(FRAME_D)(d, _), d.rectangle([6, 3, 9, 12], fill=ORANGE)))
    tex("orange", ORANGE, border((150, 68, 22)))
    tex("black", BLACK, noise=2)
    tex("floor", FLOOR, border(FLOOR_D))
    tex("grate", FLOOR, lambda d, _: [d.line([2, y, 13, y], fill=FRAME_D) for y in range(2, 15, 3)] and border(FLOOR_D)(d, _))
    tex("ceiling", FRAME, border(FRAME_D))
    tex("light", (246, 250, 252), border((150, 158, 166)), noise=1)
    tex("glow", GLOW, noise=1)
    tex("line_orange", FLOOR, lambda d, _: (border(FLOOR_D)(d, _), d.rectangle([7, 0, 8, 15], fill=ORANGE)))

    def hazard(d, _):
        for offset in range(-16, 32, 8):
            d.polygon([(offset, 15), (offset + 4, 15), (offset + 12, 0), (offset + 8, 0)], fill=YELLOW)
    tex("hazard", (32, 34, 38), hazard)

    def diamonds(d, _):
        for cx in (4, 12):
            d.polygon([(cx, 3), (cx + 2, 8), (cx, 12), (cx - 2, 8)], fill=YELLOW)
    tex("diamonds", FLOOR, diamonds)
    tex("tread", (38, 42, 52), lambda d, _: (d.rectangle([0, 0, 15, 1], fill=(120, 138, 160)), d.rectangle([0, 8, 15, 9], fill=(120, 138, 160))))

    tex("wall_screen", SCREEN, lambda d, _: (
        d.rectangle([0, 0, 15, 15], outline=FRAME), [d.line([x, 12, x, 12 - h], fill=CYAN) for x, h in ((2, 3), (4, 6), (6, 4), (8, 8))],
        d.line([2, 3, 13, 3], fill=CYAN), d.line([10, 7, 13, 7], fill=CYAN), d.line([10, 9, 13, 9], fill=ORANGE), d.line([10, 11, 12, 11], fill=CYAN)), noise=1)

    def arcs(d, _):
        d.rectangle([0, 0, 31, 31], outline=CYAN)
        for r in (10, 7, 4):
            d.arc([15 - r, 13 - r, 15 + r, 13 + r], 150, 360, fill=(255, 178, 96), width=2)
        d.line([2, 16, 29, 16], fill=(52, 110, 124))
        d.line([(2, 27), (7, 24), (11, 26), (16, 19), (20, 25), (25, 22), (29, 26)], fill=(236, 248, 255), width=2)
    tex("arc_screen", SCREEN, arcs, size=32, noise=1)
    tex("keys", SCREEN, lambda d, _: [d.rectangle([x, y, x + 2, y + 1], fill=CYAN if (x + y) % 3 else ORANGE) for x in range(1, 15, 4) for y in range(2, 15, 4)], noise=1)
    tex("keypad", FRAME, lambda d, _: (d.rectangle([5, 4, 10, 7], fill=GLOW), [d.point((x, y), fill=WHITE) for x in (6, 8, 10) for y in (9, 11)]), noise=2)
    tex("ramp_control", FRAME, lambda d, _: (d.rectangle([5, 4, 10, 11], fill=GLOW), d.rectangle([6, 9, 9, 10], fill=ORANGE)), noise=2)

    tex("door_top", (92, 98, 106), lambda d, _: (d.rectangle([0, 0, 15, 15], outline=FRAME), d.rectangle([2, 2, 13, 5], fill=WHITE), d.rectangle([2, 8, 13, 15], fill=BLACK)))
    tex("door_bottom", (92, 98, 106), lambda d, _: (d.rectangle([0, 0, 15, 15], outline=FRAME), d.rectangle([2, 2, 13, 3], fill=ORANGE), d.rectangle([2, 6, 13, 13], fill=WHITE)))
    for half in ("top", "bottom"):
        seamed = textures["door_" + half].copy()
        ImageDraw.Draw(seamed).rectangle([7, 0, 8, 15], fill=FRAME_D)
        textures["door_%s_mid" % half] = seamed
        accent = textures["door_" + half].copy()
        ImageDraw.Draw(accent).rectangle([0, 0, 1, 15], fill=ORANGE)
        ImageDraw.Draw(accent).rectangle([14, 0, 15, 15], fill=ORANGE)
        textures["bridge_door_" + half] = accent
        middle = accent.copy()
        ImageDraw.Draw(middle).rectangle([7, 0, 8, 15], fill=ORANGE)
        ImageDraw.Draw(middle).rectangle([0, 0, 1, 15], fill=(92, 98, 106))
        ImageDraw.Draw(middle).rectangle([14, 0, 15, 15], fill=(92, 98, 106))
        textures["bridge_door_%s_mid" % half] = middle

    tex("hatch_outer", (232, 236, 238), lambda d, _: d.rectangle([0, 0, 15, 15], outline=ORANGE, width=2))
    for letter in ("C", "D"):
        tex("stencil_" + letter.lower(), None, lambda d, _, letter=letter: write_text(d, 3, 1, letter, ORANGE, 2))
    tex("conduit", FRAME, lambda d, _: [d.line(points, fill=colour) for points, colour in (
        ([(2, 0), (2, 6), (5, 9), (5, 15)], (210, 52, 44)), ([(7, 0), (7, 4), (10, 7), (10, 15)], (58, 172, 78)),
        ([(12, 0), (12, 9), (8, 12), (8, 15)], YELLOW))] and d.rectangle([0, 0, 15, 15], outline=ORANGE))

    tex("suit", (226, 228, 226), lambda d, _: (d.line([0, 4, 15, 4], fill=ORANGE), d.line([0, 11, 15, 11], fill=ORANGE), d.line([0, 15, 15, 15], fill=WHITE_D)))
    tex("suit_dark", (58, 60, 66), lambda d, _: [d.line([0, y, 15, y], fill=(36, 38, 42)) for y in range(1, 16, 3)])
    tex("visor", None, lambda d, _: (d.rectangle([0, 0, 15, 15], fill=(150, 200, 214, 90), outline=(236, 238, 238, 255)), d.line([3, 3, 6, 12], fill=(255, 255, 255, 120))))
    tex("glass_teal", None, lambda d, _: (d.rectangle([0, 0, 15, 15], fill=(60, 160, 164, 70)), d.rectangle([0, 0, 15, 1], fill=(34, 96, 102, 255)), d.line([0, 0, 0, 15], fill=(34, 96, 102, 255))))
    tex("canopy", None, lambda d, _: (d.rectangle([0, 0, 15, 15], fill=(150, 196, 220, 40)), d.line([0, 0, 0, 15], fill=FRAME + (255,), width=2), d.line([0, 0, 15, 0], fill=FRAME + (255,), width=1)))
    tex("lid", None, lambda d, _: (d.rectangle([0, 0, 15, 15], fill=(180, 224, 236, 48)), d.line([0, 0, 0, 15], fill=(230, 234, 236, 255)), d.line([15, 0, 15, 15], fill=(230, 234, 236, 255))))

    tex("table_top", (222, 224, 222), border(WHITE_D), noise=2)
    tex("wood", WOOD, lambda d, _: [d.line([0, y, 15, y], fill=(148, 92, 50)) for y in (4, 10)])
    for name, colour in (("grey", (96, 100, 108)), ("orange", ORANGE), ("yellow", YELLOW), ("teal", TEAL), ("olive", OLIVE), ("tan", TAN), ("red", RED), ("copper", (164, 100, 68))):
        tex("cloth_" + name, colour, noise=6)
    tex("rug", WHITE, lambda d, _: [d.rectangle([x, 0, x + 1, 15], fill=c) for x, c in ((0, RED), (3, TEAL), (6, RED), (9, WHITE_D), (11, TEAL), (14, RED))])
    tex("cabinet", WHITE, lambda d, _: (d.rectangle([0, 0, 15, 15], outline=WHITE_D), d.line([8, 0, 8, 15], fill=WHITE_D), d.line([5, 5, 5, 8], fill=FRAME), d.line([11, 5, 11, 8], fill=FRAME)), noise=2)
    tex("steel", (176, 182, 188), border((130, 136, 144)))
    tex("burner", BLACK, lambda d, _: [d.ellipse([x, y, x + 5, y + 5], outline=(190, 70, 40)) for x in (1, 9) for y in (1, 9)], noise=2)
    tex("crate", (132, 136, 142), lambda d, _: (d.rectangle([0, 0, 15, 15], outline=FRAME), d.line([3, 0, 3, 15], fill=YELLOW), d.line([12, 0, 12, 15], fill=YELLOW), d.rectangle([6, 6, 9, 8], fill=FRAME)))
    tex("caution", YELLOW, lambda d, _: (d.rectangle([0, 0, 15, 15], outline=(160, 120, 20)), d.rectangle([4, 4, 11, 11], fill=BLACK)))
    tex("holo_rings", None, lambda d, _: [d.ellipse([16 - r, 16 - r, 15 + r, 15 + r], outline=(150, 232, 246, 210)) for r in (5, 9, 13, 16)], size=32)
    tex("sun", (255, 196, 120), noise=8)
    tex("planet", (176, 232, 250), noise=10)
    tex("mattress", (150, 160, 172), border((110, 118, 130)))
    tex("locker", (112, 118, 126), lambda d, _: (d.rectangle([0, 0, 15, 15], outline=FRAME), d.line([8, 0, 8, 15], fill=FRAME), [d.line([2, y, 5, y], fill=FRAME) for y in (3, 5, 7)]))


# ---------------------------------------------------------------------------------------- models

def box(x1, y1, z1, x2, y2, z2, tex_name, glow=False, faces=None, rotation=None):
    """A model element. `tex_name` is one texture or a {face: texture} map with a "*" default."""
    if not isinstance(tex_name, dict):
        tex_name = {"*": tex_name}
    element = {"from": [x1, y1, z1], "to": [x2, y2, z2], "faces": {}}
    outside = min(x1, y1, z1) < 0 or max(x2, y2, z2) > 16
    for face in faces or ("down", "up", "north", "south", "west", "east"):
        data = {"texture": "#" + tex_name.get(face, tex_name["*"])}
        if outside:
            data["uv"] = [0, 0, 16, 16]
        element["faces"][face] = data
    if glow:
        element["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
    if rotation:
        element["rotation"] = rotation
    return element


def cube(faces):
    """A full block. `faces` maps north/south/east/west/up/down (and "*") to textures."""
    element = box(0, 0, 0, 16, 16, 16, faces)
    for face, data in element["faces"].items():
        data["cullface"] = face
    return element


def panel(face, tex_name, inset=0):
    """A fullbright sheet just in front of one face of a full block."""
    a, b = inset, 16 - inset
    spans = {"north": (a, a, -0.02, b, b, 0), "south": (a, a, 16, b, b, 16.02),
             "down": (a, -0.02, a, b, 0, b), "up": (a, 16, a, b, 16.02, b)}
    element = box(*spans[face], tex_name, glow=True, faces=[face])
    element["faces"][face]["uv"] = [0, 0, 16, 16]
    return element


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(",", ":")) + "\n")


def model(name, elements, render=None, particle=None):
    used = sorted({f["texture"][1:] for e in elements for f in e["faces"].values()})
    refs = {t: "claudespace:block/" + t for t in used}
    refs["particle"] = "claudespace:block/" + (particle or (used[0] if used else "frame"))
    value = {"parent": "minecraft:block/block", "textures": refs, "elements": elements}
    if render:
        value["render_type"] = "minecraft:" + render
    write_json(ASSETS / "models/block" / (name + ".json"), value)


def variant(name, facing):
    value = {"model": "claudespace:block/" + name}
    if FACINGS[facing]:
        value["y"] = FACINGS[facing]
    return value


def facing_states(name):
    write_json(ASSETS / "blockstates" / (name + ".json"), {"variants": {"facing=" + f: variant(name, f) for f in FACINGS}})


PARTS = {}
NAMES = {}
FULL = [[0, 0, 0, 16, 16, 16]]


def part(name, elements, boxes=None, collide=True, light=0, hint=None, render=None, title=None):
    """A static ship block: one model facing north, plus its hitbox (also facing north)."""
    boxes = FULL if boxes is None else boxes
    model(name, elements, render)
    facing_states(name)
    PARTS[name] = {"boxes": boxes, "collide": collide, "light": light, "opaque": boxes == FULL and render is None}
    if hint:
        PARTS[name]["hint"] = hint
    NAMES[name] = title or name.replace("_", " ").title()


def plain(name, **faces):
    part(name, [cube(faces)])


def make_structure():
    plain("wall_panel", **{"*": "white", "up": "frame", "down": "frame"})
    plain("bulkhead", **{"*": "frame"})
    plain("pillar", **{"*": "pillar", "up": "frame", "down": "frame"})
    plain("hull_plate", **{"*": "hull"})
    plain("hull_wall", **{"*": "white", "south": "hull", "up": "hull", "down": "hull"})
    plain("belly", **{"*": "hull", "up": "floor"})
    plain("belly_grate", **{"*": "hull", "up": "grate"})
    plain("belly_hazard", **{"*": "hull", "up": "diamonds"})
    plain("belly_line", **{"*": "hull", "up": "line_orange"})
    plain("deck", **{"*": "hull", "up": "floor", "down": "ceiling"})
    plain("deck_grate", **{"*": "hull", "up": "grate", "down": "ceiling"})
    plain("roof", **{"*": "hull", "down": "ceiling"})
    part("roof_light", [cube({"*": "hull", "down": "ceiling"}), panel("down", "light", 3)], light=15)
    part("deck_light", [cube({"*": "hull", "up": "floor", "down": "ceiling"}), panel("down", "light", 3)], light=15)
    # The glow line runs along the north edge; FACING turns it towards a wall.
    part("deck_strip", [cube({"*": "hull", "up": "floor", "down": "ceiling"}), box(0, 16, 0, 16, 16.05, 2, "glow", glow=True, faces=["up"])], light=7)
    part("belly_strip", [cube({"*": "hull", "up": "floor"}), box(0, 16, 0, 16, 16.05, 2, "glow", glow=True, faces=["up"])], light=7)
    part("wall_screen", [cube({"*": "white", "south": "hull", "up": "frame", "down": "frame"}), panel("north", "wall_screen", 1)], light=6)
    part("conduit_panel", [cube({"*": "white", "north": "conduit", "south": "hull"}), box(3, 2, -1, 5, 14, 0, "cloth_red"), box(8, 1, -1, 10, 11, 0, "cloth_yellow")])
    part("airlock_hatch", [cube({"*": "hull", "north": "hazard", "south": "hatch_outer"})], title="Airlock Hatch")


def make_signs():
    """Door labels: full blocks, `width` in a row, readable from both sides."""
    signs = {"cryo_bay": (3, "CRYO BAY", "CRYO BAY"), "galley_quarters": (3, "QUARTERS", "GALLEY"),
             "bridge_galley": (3, "BRIDGE", "GALLEY"), "stairs": (2, "STAIRS", "STAIRS"),
             "airlock": (2, "AIRLOCK", "AIRLOCK"), "quarters": (2, "QUARTERS", "QUARTERS"),
             "eva1": (1, "EVA 1", "EVA 1"), "eva2": (1, "EVA 2", "EVA 2"), "eva3": (1, "EVA 3", "EVA 3")}
    for name, (width, front, back) in signs.items():
        strips = []
        for side, text in (("f", front), ("b", back)):
            strip = Image.new("RGBA", (32 * width, 32), FRAME + (255,))
            draw = ImageDraw.Draw(strip)
            draw.rectangle([0, 0, 32 * width - 1, 31], outline=FRAME_D)
            scale = 2 if text_width(text) * 2 <= 32 * width - 2 else 1
            write_text(draw, (32 * width - text_width(text) * scale) // 2, 16 - 7 * scale // 2, text, (240, 244, 246), scale)
            for i in range(width):
                textures["sign_%s_%s%d" % (name, side, i)] = strip.crop((32 * i, 0, 32 * (i + 1), 32))
            strips.append(side)
        for i in range(width):
            # Block i counts from the reader's left, seen from the front.
            front_tex, back_tex = "sign_%s_f%d" % (name, i), "sign_%s_b%d" % (name, width - 1 - i)
            faces = {"*": "frame", "north": front_tex, "south": back_tex}
            light = 12 if name.startswith("eva") else 4
            part("sign_%s_%d" % (name, i), [cube(faces), panel("north", front_tex), panel("south", back_tex)], light=light,
                 title="Door Sign")


def make_fittings():
    """Thin things on a wall. FACING points away from the wall they hang on."""
    for letter in ("c", "d"):
        part("stencil_" + letter, [box(0, 0, 15.8, 16, 16, 16, "stencil_" + letter, faces=["north"])],
             [[2, 2, 15, 14, 14, 16]], collide=False, render="cutout", title="Deck Stencil " + letter.upper())
    part("keypad", [box(4, 3, 14, 12, 13, 16, {"*": "frame", "north": "keypad"}), box(6, 9, 13.9, 10, 12, 14, "glow", glow=True, faces=["north"])],
         [[4, 3, 14, 12, 13, 16]], collide=False, title="Keycard Pad")
    part("extinguisher", [box(5, 1, 11, 11, 11, 15, "cloth_red"), box(6, 11, 12, 10, 13, 14, "black"), box(9, 12, 10, 10, 13, 13, "black"), box(4, 5, 15, 12, 7, 16, "frame")],
         [[4, 1, 10, 12, 13, 16]], collide=False, title="Fire Extinguisher")
    part("ceiling_pipes", [box(2, 12, 0, 5, 15, 16, "cloth_copper"), box(10, 13, 0, 13, 16, 16, "steel")], [[2, 12, 0, 13, 16, 16]], collide=False)
    part("upper_cabinet", [box(0, 3, 8, 16, 16, 16, {"*": "table_top", "north": "cabinet"})], [[0, 3, 8, 16, 16, 16]])


def make_furniture():
    top = lambda t: {"*": "frame", "up": t}
    part("table", [box(0, 12, 0, 16, 14, 16, {"*": "table_top", "down": "frame"}), box(6, 0, 6, 10, 12, 10, "frame")], [[0, 0, 0, 16, 14, 16]])
    part("coffee_table", [box(2, 6, 2, 14, 8, 14, {"*": "cloth_teal", "up": "black"}), box(6, 0, 6, 10, 6, 10, "frame")], [[2, 0, 2, 14, 8, 14]])
    for cushion in ("", "orange", "yellow", "teal"):
        elements = [box(0, 1, 0, 16, 7, 16, "cloth_grey"), box(0, 0, 1, 16, 1, 15, "frame"), box(0, 7, 11, 16, 15, 16, "cloth_grey")]
        if cushion:
            elements.append(box(3, 7, 7, 13, 14, 11, "cloth_" + cushion))
        part("couch" + ("_" + cushion if cushion else ""), elements, [[0, 0, 0, 16, 7, 16], [0, 7, 11, 16, 15, 16]])
    part("rug", [box(0, 0, 0, 16, 0.5, 16, "rug")], [[0, 0, 0, 16, 1, 16]], collide=False, title="Striped Rug")
    cabinet = [box(0, 0, 1, 16, 14, 16, {"*": "table_top", "north": "cabinet"}), box(0, 14, 0, 16, 16, 16, "wood")]
    part("counter", cabinet)
    part("sink", cabinet + [box(3, 16, 4, 13, 16.1, 12, "black", faces=["up"]), box(7, 16, 12, 9, 21, 14, "steel"), box(7, 20, 8, 9, 21, 12, "steel")])
    part("stove", [box(0, 0, 1, 16, 15, 16, {"*": "steel", "north": "frame"}), box(0, 15, 0, 16, 16, 16, {"*": "frame", "up": "burner"})])
    part("microwave", cabinet + [box(2, 16, 5, 14, 24, 15, {"*": "steel", "north": "black"}), box(11, 18, 4.9, 13, 22, 5, "keys", glow=True, faces=["north"])])
    part("fridge", [box(0, 0, 2, 16, 16, 16, "table_top"), box(2, 2, 1, 3, 14, 2, "steel")], [[0, 0, 2, 16, 16, 16]])
    part("fridge_top", [box(0, 0, 2, 16, 14, 16, "table_top"), box(2, 1, 1, 3, 10, 2, "steel"), box(7, 4, 1.9, 13, 10, 2, "wall_screen", glow=True, faces=["north"])], [[0, 0, 2, 16, 14, 16]], title="Fridge")
    part("crate", [box(1, 0, 1, 15, 13, 15, "crate")], [[1, 0, 1, 15, 13, 15]], title="Storage Crate")
    part("crate_stack", [box(1, 0, 1, 15, 9, 15, "crate"), box(3, 9, 2, 13, 15, 12, "crate")], [[1, 0, 1, 15, 15, 15]], title="Storage Crates")
    part("duffel", [box(2, 0, 4, 14, 7, 12, "cloth_olive"), box(5, 7, 7, 11, 8, 9, "frame")], [[2, 0, 4, 14, 7, 12]], title="Duffel Bag")
    lean = lambda angle: {"origin": [8, 0, 8], "axis": "x", "angle": angle}
    part("caution_sign", [box(4, 0, 4, 12, 14, 5, "caution", rotation=lean(22.5)), box(4, 0, 11, 12, 14, 12, "caution", rotation=lean(-22.5))],
         [[4, 0, 4, 12, 13, 12]], title="Caution Sign")
    part("bunk", [box(0, 0, 0, 16, 5, 16, "frame"), box(1, 5, 1, 15, 8, 15, "mattress"), box(3, 8, 10, 13, 10, 14, "table_top")], [[0, 0, 0, 16, 8, 16]])
    part("locker", [cube({"*": "frame", "north": "locker"})])

    # Consoles: the screen faces north, the keys slope towards the viewer.
    desk = [box(0, 0, 2, 16, 8, 16, "frame"), box(1, 8, 2, 15, 8.2, 10, "keys", glow=True, faces=["up"])]

    def monitor(screen):
        return desk + [box(1, 8, 12, 15, 18, 13, "black"), box(1.5, 8.5, 11.9, 14.5, 17.5, 12, screen, glow=True, faces=["north"])]
    elements = monitor("arc_screen")
    elements[-1]["faces"]["north"]["uv"] = [0, 0, 16, 16]
    part("flight_console", elements, [[0, 0, 2, 16, 8, 16], [1, 8, 11, 15, 18, 13]], light=7)
    elements = monitor("wall_screen")
    elements[-1]["faces"]["north"]["uv"] = [0, 0, 16, 16]
    part("side_console", elements, [[0, 0, 2, 16, 8, 16], [1, 8, 11, 15, 18, 13]], light=6)

    part("copilot_seat", [box(6, 0, 6, 10, 5, 10, "black"), box(3, 0, 3, 13, 1, 13, "frame"), box(2, 5, 2, 14, 8, 13, "cloth_olive"),
                          box(3, 8, 11, 13, 22, 14, "cloth_tan"), box(5, 22, 11, 11, 25, 14, "cloth_olive"),
                          box(1, 8, 4, 3, 11, 12, "frame"), box(13, 8, 4, 15, 11, 12, "frame")],
         [[2, 0, 2, 14, 8, 14], [3, 8, 11, 13, 16, 14]])

    # One block draws the whole 3x3 table; the eight around it are invisible hitboxes.
    holo = [box(5, 0, 5, 11, 10, 11, "frame"), box(2, 0, 2, 14, 2, 14, "frame"),
            box(-12, 10, -6, 28, 12, 22, "cloth_teal"), box(-6, 10, -12, 22, 12, 28, "cloth_teal"),
            box(-10, 12, -10, 26, 12.1, 26, "holo_rings", glow=True, faces=["up"])]
    for x, z, y, size, t in ((8, 8, 21, 5, "sun"), (-3, 5, 19, 3, "planet"), (17, 13, 18, 3, "planet"), (11, -4, 23, 2, "planet"), (2, 21, 20, 2, "planet")):
        holo += [box(x - 0.25, 12, z - 0.25, x + 0.25, y, z + 0.25, "glow", glow=True),
                 box(x - size / 2, y, z - size / 2, x + size / 2, y + size, z + size / 2, t, glow=True)]
    part("holo_table", holo, [[0, 0, 0, 16, 12, 16]], light=8, title="Holographic Table")
    part("holo_table_edge", [], [[0, 0, 0, 16, 12, 16]], title="Holographic Table")

    part("railing", [box(0, 0, 0.5, 16, 15, 1.5, "glass_teal"), box(0, 15, 0, 16, 17, 2, "cloth_teal"), box(0, 0, 0, 1, 15, 2, "frame")],
         [[0, 0, 0, 16, 16, 2]], render="translucent", title="Glass Railing")
    lit = []
    for y1, z1, z2 in ((0, 0, 16), (8, 0, 8)):
        lit.append(box(0, y1, z1, 16, y1 + 8, z2, {"*": "frame", "up": "grate"}))
        lit.append(box(0, y1 + 8, z2 - 1, 16, y1 + 8.1, z2, "glow", glow=True, faces=["up"]))
        lit.append(box(0, y1 + 7, z2, 16, y1 + 8, z2 + 0.1, "glow", glow=True, faces=["south"]))
    part("lit_step", lit, [[0, 0, 0, 16, 8, 16], [0, 8, 0, 16, 16, 8]], light=5, title="Lit Stair")
    part("canopy", [box(0, -3.3, 7.4, 16, 19.3, 8.6, "canopy", rotation={"origin": [8, 8, 8], "axis": "x", "angle": 45})],
         [[0, 0, 0, 16, 8, 8], [0, 8, 8, 16, 16, 16]], render="translucent", title="Canopy Glass")


def make_suits_and_pods():
    hint = "claudespace.hint.suit"
    part("suit_legs", [box(3, 0, 4, 7, 3, 11, "suit_dark"), box(9, 0, 4, 13, 3, 11, "suit_dark"), box(3, 3, 6, 7, 11, 11, "suit"),
                       box(9, 3, 6, 9 + 4, 11, 11, "suit"), box(2.5, 11, 5.5, 13.5, 16, 11.5, "suit")],
         [[2, 0, 4, 14, 16, 12]], hint=hint, title="EVA Suit")
    part("suit_torso", [box(2, 0, 5, 14, 2, 11, "suit_dark"), box(2, 2, 4, 14, 9, 12, "suit"), box(-1, 0, 6, 2, 9, 11, "suit"), box(14, 0, 6, 17, 9, 11, "suit"),
                        box(5, 3, 3, 11, 7, 4, "frame"), box(5.5, 3.5, 2.9, 10.5, 6.5, 3, "wall_screen", glow=True, faces=["north"]),
                        box(3, 9, 4, 13, 10, 12, "orange"), box(3, 10, 4, 13, 15, 5, "visor"), box(3, 10, 5, 4, 15, 12, "suit"),
                        box(12, 10, 5, 13, 15, 12, "suit"), box(3, 10, 11, 13, 15, 12, "suit"), box(3, 15, 4, 13, 16, 12, "suit")],
         [[2, 0, 4, 14, 16, 12]], light=9, hint=hint, render="translucent", title="EVA Suit")

    base = [box(0, 0, 0, 16, 5, 16, "black"), box(-0.1, 2, 0, 16.1, 3, 16, "cloth_teal", glow=True, faces=["west", "east"]),
            box(0, 5, 0, 2, 9, 16, "table_top"), box(14, 5, 0, 16, 9, 16, "table_top"), box(2, 5, 0, 14, 6, 16, "mattress")]
    cryo_hint = "claudespace.hint.cryo"
    # FACING is the way the sleeper's feet point.
    foot = base + [box(0, 9, 0, 16, 13, 13, "table_top"), box(1, 13, 0, 15, 14, 12, "table_top"), box(3, 14, 0, 4, 14.2, 12, "orange"),
                   box(12, 14, 0, 13, 14.2, 12, "orange"), box(0, 5, 0, 16, 9, 2, "table_top"), box(1, 13, 12, 15, 14.5, 14, "frame")]
    model("cryo_foot", foot, render="translucent")
    facing_states("cryo_foot")
    NAMES["cryo_foot"] = "Cryo Pod"
    for number in range(1, 6):
        tex("cryo_label_%d" % number, (232, 236, 238), lambda d, _: write_text(d, (32 - text_width("CRYO %d" % number)) // 2, 12, "CRYO %d" % number, ORANGE), size=32, noise=0)
        head = base + [box(0, 5, 14, 16, 12, 16, "table_top"), box(4, 6, 8, 12, 7.5, 13, "table_top"),
                       box(0, 9, 0, 1, 14, 15, "lid"), box(15, 9, 0, 16, 14, 15, "lid"), box(1, 14, 0, 15, 14.5, 14, "lid"),
                       box(0, 13.5, 14, 16, 15, 16, "table_top"), box(3, 15, 13, 13, 15.2, 16, "cryo_label_%d" % number, faces=["up"]),
                       box(3, 10, 16, 13, 15, 16.2, "cryo_label_%d" % number, faces=["south"])]
        head[-1]["faces"]["south"]["uv"] = [0, 4, 16, 12]
        head[-2]["faces"]["up"]["uv"] = [0, 4, 16, 12]
        model("cryo_head_%d" % number, head, render="translucent")
        facing_states("cryo_head_%d" % number)
        NAMES["cryo_head_%d" % number] = "Cryo Pod %d" % number

        def status(d, _, number=number):
            d.rectangle([0, 0, 63, 63], outline=ORANGE)
            write_text(d, 4, 8, "READY", (240, 244, 246))
            write_text(d, 4, 20, "SLEEP TO", CYAN)
            write_text(d, 4, 29, "ARRIVE", CYAN)
            write_text(d, (64 - text_width("CRYO %d" % number) * 1) // 2, 48, "CRYO %d" % number, ORANGE)
        tex("cryo_status_%d" % number, SCREEN, status, size=64, noise=0)
        post = [box(7, 0, 7, 9, 10, 9, "steel"), box(5, 0, 5, 11, 1, 11, "frame"), box(1, 9, 7, 15, 20, 9, "black"),
                box(2, 10, 6.9, 14, 19, 7, "cryo_status_%d" % number, glow=True, faces=["north"])]
        post[-1]["faces"]["north"]["uv"] = [0, 0, 16, 16]
        part("cryo_post_%d" % number, post, [[4, 0, 6, 12, 16, 10]], light=3, title="Cryo Status")


def make_special():
    """Blocks with their own Java classes."""
    for kind in ("sliding_door", "bridge_door"):
        prefix = "bridge_door" if kind == "bridge_door" else "door"
        states = {}
        for side in ("left", "middle", "right"):
            for half, row in (("lower", "bottom"), ("upper", "top")):
                texture = "%s_%s%s" % (prefix, row, "_mid" if side == "middle" else "")
                closed = "%s_%s_%s" % (kind, side, half)
                model(closed, [box(0, 0, 6, 16, 16, 10, {"*": "frame", "north": texture, "south": texture})])
                opened = closed + "_open"
                elements = []
                if side != "middle":
                    x1 = 0 if side == "left" else 13
                    elements = [box(x1, 0, 6, x1 + 3, 16, 10, {"*": "frame", "north": texture, "south": texture})]
                model(opened, elements, particle="frame")
                for facing in FACINGS:
                    for is_open, name in (("false", closed), ("true", opened)):
                        states["facing=%s,half=%s,open=%s,side=%s" % (facing, half, is_open, side)] = variant(name, facing)
        write_json(ASSETS / "blockstates" / (kind + ".json"), {"variants": states})
        NAMES[kind] = "Bridge Door" if kind == "bridge_door" else "Sliding Door"

    # Two treads per block, four pixels apart; ascending towards north.
    treads = {"upper": ((10, 16, 0, 8), (6, 12, 8, 16)), "lower": ((2, 8, 0, 8), (0, 4, 8, 16))}
    states = {}
    for part_name, pairs in treads.items():
        for edge in ("left", "right", "none"):
            for tip in (False, True):
                name = "ramp_%s_%s%s" % (part_name, edge, "_tip" if tip else "")
                elements = []
                for y1, y2, z1, z2 in pairs:
                    elements.append(box(0, y1, z1, 16, y2, z2, {"*": "frame", "up": "hazard" if tip else "tread", "down": "hull"}))
                    if edge != "none":
                        x1 = 0 if edge == "left" else 14
                        elements.append(box(x1, y2, z1, x1 + 2, y2 + 2, z2, "glow", glow=True))
                model(name, elements)
                for facing in FACINGS:
                    states["edge=%s,facing=%s,part=%s,tip=%s" % (edge, facing, part_name, str(tip).lower())] = variant(name, facing)
    write_json(ASSETS / "blockstates/ramp.json", {"variants": states})
    NAMES["ramp"] = "Boarding Ramp"

    model("ramp_hatch", [cube({"*": "frame", "up": "diamonds", "down": "hazard"})])
    write_json(ASSETS / "blockstates/ramp_hatch.json", {"variants": {"": {"model": "claudespace:block/ramp_hatch"}}})
    NAMES["ramp_hatch"] = "Ramp Hatch"

    states = {}
    for down in ("false", "true"):
        name = "ramp_control_" + down
        model(name, [box(4, 3, 14, 12, 13, 16, {"*": "frame", "north": "ramp_control"}),
                     box(6, 9, 13.9, 10, 12, 14, "orange" if down == "true" else "glow", glow=True, faces=["north"])])
        for facing in FACINGS:
            states["down=%s,facing=%s" % (down, facing)] = variant(name, facing)
    write_json(ASSETS / "blockstates/ramp_control.json", {"variants": states})
    NAMES["ramp_control"] = "Ramp Control"


def frost_overlay():
    """The cryo vignette: snowflakes crowding the corners, clear in the middle."""
    width, height = 256, 144
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    rng = random.Random("frost")
    for _ in range(2600):
        x, y = rng.randrange(width), rng.randrange(height)
        dx, dy = abs(x / width - 0.5) * 2, abs(y / height - 0.5) * 2
        edge = max(dx, dy) * 0.6 + dx * dy * 0.6
        if rng.random() > max(0.0, edge - 0.55) * 1.8:
            continue
        colour = (rng.randint(150, 200), rng.randint(215, 240), 245, min(235, int(edge * 190)))
        arm = rng.choice((0, 1, 1, 2, 3, 4))
        draw.line([x - arm, y, x + arm, y], fill=colour)
        draw.line([x, y - arm, x, y + arm], fill=colour)
        if arm > 1:
            draw.line([x - arm + 1, y - arm + 1, x + arm - 1, y + arm - 1], fill=colour)
            draw.line([x - arm + 1, y + arm - 1, x + arm - 1, y - arm + 1], fill=colour)
    path = ASSETS / "textures/gui/cryo_frost.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def write_art():
    make_textures()
    make_structure()
    make_signs()
    make_fittings()
    make_furniture()
    make_suits_and_pods()
    make_special()
    frost_overlay()
    (ASSETS / "textures/block").mkdir(parents=True, exist_ok=True)
    for name, image in textures.items():
        image.save(ASSETS / "textures/block" / (name + ".png"))
    write_json(DATA / "parts.json", PARTS)
    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text())
    lang.update({"block.claudespace." + name: title for name, title in NAMES.items()})
    lang_path.write_text(json.dumps(lang, indent=2) + "\n")
