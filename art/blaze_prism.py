"""Draws the Blaze Prism and writes its models: python art/blaze_prism.py

It is two blocks high. The lower one is a chamber of glass between two rings of steel, the upper one a burner with a nozzle of wire. What moves is not in here:
the sleeve that comes down over the pylon, the lens in the nozzle and the crown around that, see PrismRenderer.
"""
import json
import os
import random

from PIL import Image

A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine'); B = A + '/textures/block/'; E = A + '/textures/entity/'
# As dark and as blue as the cage of the pylon, with a touch of violet in the shadows, and the brass of its brazier for whatever is meant to shine.
STEEL = [(22, 19, 32), (28, 32, 46), (32, 46, 61), (42, 63, 80), (58, 85, 103), (86, 118, 135), (134, 164, 176)]
BRASS = {'a': (92, 58, 28), 'b': (139, 94, 42), 'c': (184, 134, 58), 'd': (222, 178, 86), 'e': (247, 219, 140)}
VIOLET = (104, 28, 92)
GLASS = (206, 226, 232)
rnd = random.Random(11)
sheet = Image.new('RGBA', (64, 64))
def put(x, y, c, a=255): sheet.putpixel((x, y), c + (a,))
def rows(x0, y0, text, dark=0):
    for y, row in enumerate(text):
        for x, c in enumerate(row):
            if c in BRASS: put(x0 + x, y0 + y, BRASS[c] if not dark else tuple(int(v * .6) for v in BRASS[c]))
            elif c != '.': put(x0 + x, y0 + y, STEEL[max(0, int(c) - dark)])
def plate(x0, y0, w, h, base=2):
    """A sheet of steel with light on its upper and left edge."""
    for y in range(h):
        for x in range(w):
            r = rnd.random(); c = base + (1 if r < .12 else -1 if r > .86 else 0)
            if y == 0: c = base + 2
            elif y == h - 1: c = base - 1
            if x == 0: c = max(c, base + 1)
            elif x == w - 1: c = min(c, base - 1)
            put(x0 + x, y0 + y, STEEL[max(0, c)])

# A side of the chamber, 12 by 12: edges of steel around clear glass, with nothing but a streak of light in one corner, so that one can see the blaze. From outside at 0, from inside at 12.
SIDE = ["444444444444",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "3..........2",
        "222222222222"]
for x0, dark in ((0, 0), (12, 2)):
    rows(x0, 0, SIDE, dark)
    if not dark:
        for x, y in ((2, 4), (3, 3), (4, 2)): put(x0 + x, y, GLASS)

# Rings: 14 wide and 2 high, with rivets.
for x in range(14):
    # A rivet of brass near each corner, and a speck of the violet that is in the cage as well.
    put(x, 13, BRASS['d'] if x in (2, 11) else STEEL[4 if x % 6 else 3]); put(x, 14, BRASS['a'] if x in (2, 11) else VIOLET if x == 7 else STEEL[2])
# The same from above and from below: 14 by 2.
for x in range(14):
    put(x, 16, STEEL[4 if x < 13 else 2]); put(x, 17, STEEL[3 if x % 5 else 2])
    put(x, 18, STEEL[2]); put(x, 19, STEEL[1])
# From inside.
for x in range(14): put(x, 21, STEEL[2]); put(x, 22, STEEL[1])

# A port: a flange of 6 by 6 with a hole of 4 by 4, and its edge.
rows(16, 13, ["cddedc",
              "c....b",
              "d....b",
              "d....b",
              "c....b",
              "bbbbba"])
for x in range(6): put(16 + x, 20, BRASS['d' if x else 'e']); put(16 + x, 21, STEEL[3]); put(16 + x, 22, STEEL[2]); put(16 + x, 23, STEEL[0])

# The scrolls between the chamber and the burner, 12 by 3, and what is behind them.
rows(24, 0, ["545545545545",
             "4.33..3..334"[:5] + "4334" + "334"[:3],
             "323323323323"])
rows(24, 0, ["554455445544"])
rows(24, 1, ["4..cd..dc..4", "334.cbbc.433"])
for y in range(3):
    for x in range(12): put(24 + x, 4 + y, STEEL[1 if (x + y) % 3 else 0])

# The burner: its plates (13 by 1), its corners (3 by 5) and its walls (6 by 5) with a hole in a bright frame.
for x in range(13): put(24 + x, 8, STEEL[5 if x < 2 else 4 if x < 12 else 2]); put(24 + x, 9, STEEL[3 if x < 12 else 1])
rows(24, 11, ["543",
              "432",
              "432",
              "432",
              "321"])
rows(28, 11, ["d4554c",
              "5....4",
              "5....4",
              "4....3",
              "c3332b"])
# What is in the holes.
for y in range(4):
    for x in range(4): put(36 + x, 11 + y, STEEL[1 if y == 3 else 0])
# Plates from above, 13 by 13.
plate(24, 17, 13, 13, 2)
for x, y in ((1, 1), (11, 1), (1, 11), (11, 11)): put(24 + x, 17 + y, BRASS['d'])
# The collar below the nozzle, 8 by 1.
for x in range(8): put(40 + x, 9, BRASS['dcdcdcdb'[x]])

# The wire of the nozzle: a side of 9 by 4, once from outside and once from inside, and posts.
WIRE = ["445454544",
        "4.3...3.3",
        "4..3.3..3",
        "334343433"]
WIRE = ["454545454",
        "4..2.2..3",
        "4.2...2.3",
        "343434343"]
rows(44, 0, WIRE); rows(44, 5, WIRE, 2)
for y in range(4): put(54, y, STEEL[4 if y % 2 else 5]); put(55, y, STEEL[2])
# The crown around its mouth, 11 by 4: three points of brass on each side that grow out of the wire, once from outside and once from inside.
CROWN = ["e....e....e",
         "cd..cdc..dc",
         ".b4.3b3.4b.",
         "..4345434.."]
rows(40, 17, CROWN); rows(40, 22, CROWN, 2)
sheet.save(B + 'blaze_prism.png', optimize=True)

# The crystal in the nozzle, in shades that take on any color: bright edges, a facet in each corner, and a cross of light in the middle.
lens = Image.new('RGBA', (16, 16))
for y in range(10):
    for x in range(10):
        d = min(x, y, 9 - x, 9 - y); v, a = (255, 235) if d == 0 else (214, 150) if x + y < 7 else (178, 130) if x + y > 11 else (232, 165)
        if d == 1 and (x + y) % 9 == 0: v, a = 255, 200
        lens.putpixel((x, y), (v, v, v, a))
for x, y in ((2, 3), (3, 2), (2, 2), (6, 7), (7, 6)): lens.putpixel((x, y), (255, 255, 255, 225))
lens.save(E + 'prism_lens.png', optimize=True)

# One rib of the sleeve from outside (two rows, light and dark), from inside, and its lower edge.
sleeve = Image.new('RGBA', (16, 16))
for x in range(16):
    for y, c in enumerate((5 if x % 7 == 3 else 4, 3, 2, 1)): sleeve.putpixel((x, y), STEEL[c] + (255,))
    for y, c in enumerate((3, 2, 1, 1)): sleeve.putpixel((x, 4 + y), STEEL[c] + (255,))
    sleeve.putpixel((x, 8), STEEL[2] + (255,)); sleeve.putpixel((x, 9), STEEL[0] + (255,))
sleeve.save(E + 'prism_sleeve.png', optimize=True)

# Models. They stand upright with their ports in the west and in the east, or, for the other one, in the north and in the south.
SIDES = ('north', 'east', 'south', 'west')
def dump(path, o):
    os.makedirs(os.path.dirname(A + '/' + path), exist_ok=True); open(A + '/' + path, 'w', newline='').write(json.dumps(o, indent=2) + '\n')
def u(x1, y1, x2, y2): return [x1 / 4, y1 / 4, x2 / 4, y2 / 4]
def box(a, b, rotation=None, **faces):
    e = {"from": a, "to": b, "faces": {d: {"uv": uv, "texture": "#prism"} for d, uv in faces.items() if uv}}
    if rotation: e["rotation"] = rotation
    return e
def ring(y, lower):
    """Four bars around an opening."""
    out, top, bottom, inner = u(0, 13, 14, 15), u(0, 16, 14, 18), u(0, 18, 14, 20), u(2, 21, 12, 23)
    end = [out[2] - .5, out[1], out[2], out[3]]
    return [box([1, y, 1], [15, y + 2, 3], north=out, south=[0, inner[1], 3.5, inner[3]], up=top, down=bottom),
            box([1, y, 13], [15, y + 2, 15], south=out, north=[0, inner[1], 3.5, inner[3]], up=top, down=bottom),
            box([1, y, 3], [3, y + 2, 13], west=u(2, 13, 12, 15), east=inner, up=u(2, 16, 12, 18)[0:1] + u(2, 16, 12, 18)[1:] , down=u(2, 18, 12, 20)),
            box([13, y, 3], [15, y + 2, 13], east=u(2, 13, 12, 15), west=inner, up=u(2, 16, 12, 18), down=u(2, 18, 12, 20))]
OUT, IN = u(0, 0, 12, 12), u(12, 0, 24, 12)
def pane(a, b, front, back): return box(a, b, **{front: OUT, back: IN})
chamber = ring(0, True) + ring(14, False)
# The bars across run along z, so what is drawn on them from above has to be turned.
for e in chamber:
    if e["to"][2] - e["from"][2] == 10:
        for d in ('up', 'down'): e["faces"][d]["rotation"] = 90
chamber += [pane([2, 2, 2], [14, 14, 2], 'north', 'south'), pane([2, 2, 14], [14, 14, 14], 'south', 'north'), pane([2, 2, 2], [2, 14, 14], 'west', 'east'), pane([14, 2, 2], [14, 14, 14], 'east', 'west')]
def port(high):
    """Four bars around a hole, from the glass to the edge of the block."""
    a, b = (14, 16) if high else (0, 2); face, back = ('east', 'west') if high else ('west', 'east')
    lit, mid, low, dark = u(16, 20, 22, 21), u(16, 21, 22, 22), u(16, 22, 22, 23), u(16, 23, 22, 24)
    bars = [box([a, 10, 5], [b, 11, 11], **{face: u(16, 13, 22, 14)}, up=lit, down=dark, north=mid, south=mid), box([a, 5, 5], [b, 6, 11], **{face: u(16, 18, 22, 19)}, up=low, down=low, north=mid, south=mid),
            box([a, 6, 5], [b, 10, 6], **{face: u(16, 14, 17, 18)}, north=mid, south=dark), box([a, 6, 10], [b, 10, 11], **{face: u(21, 14, 22, 18)}, south=mid, north=dark)]
    return bars
def turned(elements):
    """The same a quarter further around the axis: what was in the west is in the north then."""
    out, way = [], {'west': 'north', 'north': 'east', 'east': 'south', 'south': 'west', 'up': 'up', 'down': 'down'}
    for e in elements:
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        t = {"from": [16 - z2, y1, x1], "to": [16 - z1, y2, x2], "faces": {}}
        for d, f in e["faces"].items():
            f = dict(f)
            if d in ('up', 'down'): f["rotation"] = (f.get("rotation", 0) + 90) % 360
            if not f.get("rotation", 1): del f["rotation"]
            t["faces"][way[d]] = f
        out.append(t)
    return out
ports = port(False) + port(True)

burner = []
SCROLL, BEHIND = u(24, 0, 36, 3), u(24, 4, 36, 7)
burner.append(box([2, 0, 2], [14, 3, 14], **{d: SCROLL for d in SIDES}))
burner.append(box([2.5, 0, 2.5], [13.5, 3, 13.5], **{d: BEHIND for d in SIDES}))
RIM, FLAT = u(24, 8, 37, 9), u(24, 17, 37, 30)
for y in (3, 9): burner.append(box([1.5, y, 1.5], [14.5, y + 1, 14.5], up=FLAT, down=FLAT, **{d: u(24, 8 + (y == 9), 37, 9 + (y == 9)) if y == 3 else RIM for d in SIDES}))
for x in (1.5, 11.5):
    for z in (1.5, 11.5): burner.append(box([x, 4, z], [x + 3, 9, z + 3], **{d: u(24, 11, 27, 16) for d in SIDES}))
WALL, HOLE = u(28, 11, 34, 16), u(36, 11, 40, 15)
# A frame in each side, and a dark box with an opening behind it.
for d, a, b in (('north', [5, 4, 2], [11, 9, 2]), ('south', [5, 4, 14], [11, 9, 14]), ('west', [2, 4, 5], [2, 9, 11]), ('east', [14, 4, 5], [14, 9, 11])): burner.append(box(a, b, **{d: WALL}))
burner.append(box([4.5, 4, 4.5], [11.5, 9, 11.5], **{d: HOLE for d in SIDES}))
burner.append(box([4, 10, 4], [12, 11, 12], up=u(26, 19, 34, 27), **{d: u(40, 9, 48, 10) for d in SIDES}))
for d, back, a, b in (('north', 'south', [3.5, 11, 3.5], [12.5, 15, 3.5]), ('south', 'north', [3.5, 11, 12.5], [12.5, 15, 12.5]), ('west', 'east', [3.5, 11, 3.5], [3.5, 15, 12.5]), ('east', 'west', [12.5, 11, 3.5], [12.5, 15, 12.5])):
    burner.append(box(a, b, **{d: u(44, 0, 53, 4), back: u(44, 5, 53, 9)}))
# Flat like the wire, and each side leans outwards. Only the item has this, as in the world it lies against the wire until the crystal shines, see PrismRenderer.
crown = []
CROWN_OUT, CROWN_IN = u(40, 17, 51, 21), u(40, 22, 51, 26)
for d, back, a, b, axis, angle in (('north', 'south', [2.5, 12.5, 3.4], [13.5, 16.5, 3.4], 'x', -22.5), ('south', 'north', [2.5, 12.5, 12.6], [13.5, 16.5, 12.6], 'x', 22.5),
                                   ('west', 'east', [3.4, 12.5, 2.5], [3.4, 16.5, 13.5], 'z', 22.5), ('east', 'west', [12.6, 12.5, 2.5], [12.6, 16.5, 13.5], 'z', -22.5)):
    crown.append(box(a, b, {"origin": [a[0] if axis == 'z' else 8, 12.5, a[2] if axis == 'x' else 8], "axis": axis, "angle": angle}, **{d: CROWN_OUT, back: CROWN_IN}))

TEXTURES = {"particle": "the_brine:block/blaze_prism", "prism": "the_brine:block/blaze_prism"}
base = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": dict(TEXTURES, particle="the_brine:block/blaze_prism_dust")}
dust = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16): dust.putpixel((x, y), STEEL[rnd.choice((1, 2, 2, 3, 3, 4))] + (255,))
dust.save(B + 'blaze_prism_dust.png', optimize=True)
dump('models/block/blaze_prism_chamber.json', dict(base, elements=chamber + ports))
dump('models/block/blaze_prism_chamber_turned.json', dict(base, elements=chamber + turned(ports)))
dump('models/block/blaze_prism_burner.json', dict(base, elements=burner))

# Blockstates: which way the nozzle points, along which axis the ports are, and which half it is. Those of a prism on its side are level in any case.
variants = {}
for facing, x, y in (('up', 0, 0), ('down', 180, 0), ('north', 90, 0), ('east', 90, 90), ('south', 90, 180), ('west', 90, 270)):
    for axis in 'xz':
        for part in ('chamber', 'burner'):
            for lit in ('false', 'true'):
                v = {"model": "the_brine:block/blaze_prism_" + ('chamber_turned' if part == 'chamber' and axis == 'z' and not y and x != 90 else part)}
                if x: v["x"] = x
                if y: v["y"] = y
                variants[f"axis={axis},facing={facing},lit={lit},part={part}"] = v
dump('blockstates/blaze_prism.json', {"variants": variants})

# In somebody's hand: both halves, half as large, and the crystal, which is an ordinary part of it there.
def small(elements, up):
    out = []
    for e in elements:
        half = lambda p, dy: [p[0] / 2 + 4, (p[1] + dy) / 2, p[2] / 2 + 4]
        n = dict(e, **{"from": half(e["from"], up), "to": half(e["to"], up)})
        if "rotation" in e: n["rotation"] = dict(e["rotation"], origin=half(e["rotation"]["origin"], up))
        out.append(n)
    return out
crystal = {"from": [6.75, 13.25, 6.75], "to": [9.25, 15.75, 9.25], "faces": {d: {"uv": [0, 0, 10, 10], "texture": "#lens"} for d in SIDES + ('up', 'down')}}
item_lens = lens.copy()
for y in range(16):
    for x in range(16):
        r, g, b, a = item_lens.getpixel((x, y))
        if a: item_lens.putpixel((x, y), (int(r * .92), int(g * .97), b, a))
os.makedirs(A + '/textures/item', exist_ok=True); item_lens.save(B + 'blaze_prism_lens.png', optimize=True)
dump('models/item/blaze_prism.json', {"parent": "minecraft:block/block", "render_type": "minecraft:translucent", "textures": dict(base["textures"], lens="the_brine:block/blaze_prism_lens"),
    "elements": small(chamber + ports, 0) + small(burner + crown, 16) + [crystal], "display": {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.95] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [.45] * 3},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [.8] * 3},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.6] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [.65] * 3},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 1, 0], "scale": [.65] * 3}}})
