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

# The two sides where fluids go in and out: the mouth of a pipe lies flat in the glass, held by a strut above it and one below. From outside at 0, from inside at 12.
PORT = ["444444444444",
        "3....43....2",
        "3....43....2",
        "3..cddedc..2",
        "3..c0000b..2",
        "3..d0000b..2",
        "3..d0000b..2",
        "3..c0001b..2",
        "3..bbbbba..2",
        "3....32....2",
        "3....32....2",
        "222222222222"]
rows(0, 26, PORT); rows(12, 26, PORT, 2)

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

# The scrolls between the chamber and the burner, 12 by 3. What is between them is only dark, as one could look through at the corners otherwise.
rows(24, 0, ["554455445544",
             "401cd01dc014",
             "3340cbbc0433"])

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

# Models. They stand upright with the mouths of their pipes in the west and in the east, or, for the other one, in the north and in the south.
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
    # Both ends of what the bars look like all around.
    left, right = u(0, 13, 2, 15), u(12, 13, 14, 15)
    return [box([1, y, 1], [15, y + 2, 3], north=out, south=[0, inner[1], 3.5, inner[3]], west=left, east=right, up=top, down=bottom),
            box([1, y, 13], [15, y + 2, 15], south=out, north=[0, inner[1], 3.5, inner[3]], west=right, east=left, up=top, down=bottom),
            box([1, y, 3], [3, y + 2, 13], west=u(2, 13, 12, 15), east=inner, up=u(2, 16, 12, 18)[0:1] + u(2, 16, 12, 18)[1:] , down=u(2, 18, 12, 20)),
            box([13, y, 3], [15, y + 2, 13], east=u(2, 13, 12, 15), west=inner, up=u(2, 16, 12, 18), down=u(2, 18, 12, 20))]
OUT, IN, PORT_OUT, PORT_IN = u(0, 0, 12, 12), u(12, 0, 24, 12), u(0, 26, 12, 38), u(12, 26, 24, 38)
def pane(a, b, front, back, port): return box(a, b, **{front: PORT_OUT if port else OUT, back: PORT_IN if port else IN})
def panes(ports):
    return [pane(a, b, front, back, front in ports) for a, b, front, back in (([2, 2, 2], [14, 14, 2], 'north', 'south'), ([2, 2, 14], [14, 14, 14], 'south', 'north'), ([2, 2, 2], [2, 14, 14], 'west', 'east'), ([14, 2, 2], [14, 14, 14], 'east', 'west'))]
chamber = ring(0, True) + ring(14, False)
# The bars across run along z, so what is drawn on them from above has to be turned.
for e in chamber:
    if e["to"][2] - e["from"][2] == 10:
        for d in ('up', 'down'): e["faces"][d]["rotation"] = 90
chamber, turned = chamber + panes(('west', 'east')), chamber + panes(('north', 'south'))

burner = []
SCROLL = u(24, 0, 36, 3)
burner.append(box([2, 0, 2], [14, 3, 14], **{d: SCROLL for d in SIDES}))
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
dump('models/block/blaze_prism_chamber.json', dict(base, elements=chamber))
dump('models/block/blaze_prism_chamber_turned.json', dict(base, elements=turned))
dump('models/block/blaze_prism_burner.json', dict(base, elements=burner))

# In a casing: a whole block, with the mouths of the pipes where they were, and nothing but a dark hole where the nozzle is. What is on it is up to the casing, see CasedModel.
casing = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16): casing.putpixel((x, y), STEEL[4 if x == 0 or y == 0 else 1 if x == 15 or y == 15 else rnd.choice((2, 2, 3))] + (255,))
casing.save(B + 'prism_casing.png', optimize=True)
def cased(a, b, d, uv, cull=False):
    face = {"uv": uv, "texture": "#casing"}
    if cull: face["cullface"] = d
    return {"from": a, "to": b, "faces": {d: face}}
def frame(d, low, high, outer):
    """One side of the block with a square hole in it, from the first to the last pixel."""
    out = []
    for x1, y1, x2, y2 in ((0, 0, 16, low), (0, high, 16, 16), (0, low, low, high), (high, low, 16, high)):
        if d in ('west', 'east'): a, b = [outer, 16 - y2, x1], [outer, 16 - y1, x2]
        elif d in ('north', 'south'): a, b = [x1, 16 - y2, outer], [x2, 16 - y1, outer]
        else: a, b = [x1, outer, y1], [x2, outer, y2]
        uv = [16 - x2, y1, 16 - x1, y2] if d in ('north', 'east') else [x1, 16 - y2, x2, 16 - y1] if d == 'down' else [x1, y1, x2, y2]
        out.append(cased(a, b, d, uv, True))
    return out
DARK = u(37, 11, 39, 13)
def mouth(d):
    """The frame of a pipe, level with the casing, and what is in there one pixel further in."""
    far = {'west': 0, 'north': 0, 'east': 16, 'south': 16}[d]; step = 1 if far == 0 else -1; flat = d in ('west', 'east'); out = []
    def part(x1, y1, x2, y2, deep, uv):
        at = far + step * deep; out.append(box([at, y1, x1] if flat else [x1, y1, at], [at, y2, x2] if flat else [x2, y2, at], **{d: uv}))
    # The texture has its upper left corner at 3, 29.
    def cut(x1, y1, x2, y2):
        left = 16 - x2 if d in ('north', 'east') else x1
        return u(3 + left - 5, 29 + (11 - y2), 3 + left - 5 + x2 - x1, 29 + (11 - y1))
    for r in ((5, 10, 11, 11), (5, 5, 11, 6), (5, 6, 6, 10), (10, 6, 11, 10)): part(*r, 0, cut(*r))
    part(6, 6, 10, 10, 1, DARK)
    a, b = sorted((far, far + step))
    for y, side in ((6, 'up'), (10, 'down')): out.append(box([a, y, 6] if flat else [6, y, a], [b, y, 10] if flat else [10, y, b], **{side: DARK}))
    for x, side in ((6, 'south' if flat else 'east'), (10, 'north' if flat else 'west')): out.append(box([a, 6, x] if flat else [x, 6, a], [b, 10, x] if flat else [x, 10, b], **{side: DARK}))
    return out
def pit(d, low, high, deep):
    """Dark all the way in, at the upper or at the lower end."""
    y1, y2 = (16 - deep, 16) if d == 'up' else (0, deep); floor = y1 if d == 'up' else y2
    return [box([low, floor, low], [high, floor, high], **{d: DARK}), box([low, y1, low], [high, y2, low], south=DARK), box([low, y1, high], [high, y2, high], north=DARK), box([low, y1, low], [low, y2, high], east=DARK), box([high, y1, low], [high, y2, high], west=DARK)]
FULL = [0, 0, 16, 16]
def whole(d): return cased(*{'north': ([0, 0, 0], [16, 16, 0]), 'south': ([0, 0, 16], [16, 16, 16]), 'west': ([0, 0, 0], [0, 16, 16]), 'east': ([16, 0, 0], [16, 16, 16])}[d], d, FULL, True)
def case(ports): return [e for d in SIDES for e in (frame(d, 5, 11, {'west': 0, 'north': 0, 'east': 16, 'south': 16}[d]) + mouth(d) if d in ports else [whole(d)])] + frame('down', 2, 14, 0) + pit('down', 2, 14, 2)
shell = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "the_brine:block/prism_casing", "prism": "the_brine:block/blaze_prism", "casing": "the_brine:block/prism_casing"}}
dump('models/block/cased_prism_chamber.json', dict(shell, elements=case(('west', 'east'))))
dump('models/block/cased_prism_chamber_turned.json', dict(shell, elements=case(('north', 'south'))))
dump('models/block/cased_prism_burner.json', dict(shell, elements=[whole(d) for d in SIDES] + frame('up', 4, 12, 16) + pit('up', 4, 12, 6)))

# Blockstates: which way the nozzle points, along which axis the ports are, and which half it is. Those of a prism on its side are level in any case.
variants = {}
for facing, x, y in (('up', 0, 0), ('down', 180, 0), ('north', 90, 0), ('east', 90, 90), ('south', 90, 180), ('west', 90, 270)):
    for axis in 'xz':
        for part in ('chamber', 'burner'):
            for lit in ('false', 'true'):
                v = {"model": "the_brine:block/blaze_prism_" + ('chamber_turned' if part == 'chamber' and axis == 'z' and not y and x != 90 else part)}
                if x: v["x"] = x
                if y: v["y"] = y
                variants[f"axis={axis},cased=false,facing={facing},lit={lit},part={part}"] = v
                variants[f"axis={axis},cased=true,facing={facing},lit={lit},part={part}"] = dict(v, model=v["model"].replace('blaze_prism', 'cased_prism'))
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
    "elements": small(chamber, 0) + small(burner + crown, 16) + [crystal], "display": {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.95] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [.45] * 3},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [.8] * 3},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.6] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [.65] * 3},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 1, 0], "scale": [.65] * 3}}})
