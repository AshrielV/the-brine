"""Draws the Blaze Tether, the Blaze Seeker and the Tether Link, and writes their models: python art/blaze_tether.py

What moves is not in here: the rods and the head of the Flicker, and whatever flows through the cage, see TetherRenderer.
"""
import json
import os
import random

from PIL import Image

A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine'); B = A + '/textures/block/'
# The same steel and the same brass as those of the prism.
STEEL = [(22, 19, 32), (28, 32, 46), (32, 46, 61), (42, 63, 80), (58, 85, 103), (86, 118, 135), (134, 164, 176)]
BRASS = {'a': (92, 58, 28), 'b': (139, 94, 42), 'c': (184, 134, 58), 'd': (222, 178, 86), 'e': (247, 219, 140)}
# Instead of that on a seeker.
ZINC = {'a': (70, 84, 82), 'b': (106, 125, 118), 'c': (148, 167, 156), 'd': (188, 204, 191), 'e': (225, 236, 224)}
VIOLET, HOLE, DEEP = (104, 28, 92), (13, 11, 18), (7, 6, 10)
rnd = random.Random(5)
sheet = Image.new('RGBA', (64, 64))
def put(x, y, c, a=255): sheet.putpixel((x, y), c + (a,))
def rows(x0, y0, text, dark=0):
    for y, row in enumerate(text):
        for x, c in enumerate(row):
            if c in BRASS: put(x0 + x, y0 + y, BRASS[c] if not dark else tuple(int(v * .6) for v in BRASS[c]))
            elif c == 'v': put(x0 + x, y0 + y, VIOLET)
            elif c == '_': put(x0 + x, y0 + y, DEEP)
            elif c != '.': put(x0 + x, y0 + y, STEEL[max(0, int(c) - dark)])

# From above and from below, 16 by 16 at 0: a rim, an angle of brass in each corner, and a pipe that ends in the middle. The dark hole in it is only painted.
FACE = ["5555555555555554",
        "5dc4444444444cb3",
        "5c............b3",
        "54............43",
        "54....4444....43",
        "54...cddddc...43",
        "54..4d____c4..43",
        "54..4d____c4..43",
        "54..4d____b4..43",
        "54..4c____b4..43",
        "54...bcbbbb...43",
        "54....3333....43",
        "54............43",
        "5c............a3",
        "5cb4444444444ba2",
        "4333333333333322"]
for y in range(16):
    for x in range(16):
        r = rnd.random(); put(x, y, STEEL[3 if r < .12 else 1 if r > .88 else 2])
rows(0, 0, FACE)
# The mouth of that pipe is as wide as those of others, and gets darker towards its middle.
for y in range(6, 10):
    for x in range(6, 10): put(x, y, DEEP if 7 <= x <= 8 and 7 <= y <= 8 else HOLE)

# The ledges of the plates, which one sees from the other side, 16 by 16 at 16: plain, with a rivet of brass in each corner.
for y in range(16):
    for x in range(16):
        d = min(x, y, 15 - x, 15 - y); r = rnd.random()
        put(16 + x, y, BRASS['d'] if d == 0 and x in (0, 15) and y in (0, 15) else STEEL[4 if x < y else 3] if d == 0 else STEEL[3 if r < .15 else 1 if r > .85 else 2])

# The sides of the plates, from the wide end to the narrow one: 16 by 2 with brass at the corners and a rivet in the middle, 14 by 1, and a thin line of brass, 12 by 1.
rows(0, 17, ["d55555544555555c", "b33333cb3333333a"])
rows(0, 20, ["34444344443444"[:13] + "2"]); rows(0, 22, ["bccccccccccb"])
# One of the two square panels next to each other, 6 by 6, with a dark field for its setting, and its edge.
rows(0, 24, ["eddddc",
             "d....b",
             "d....b",
             "d....b",
             "d....b",
             "cbbbba"])
for y in range(4):
    for x in range(4): put(1 + x, 25 + y, STEEL[0 if y == 0 or x == 0 else 1 if (x + y) % 5 else 2])
rows(0, 31, ["dcccdb"])

# The cage, 10 by 8 at 32: like that of a spawner, only as narrow as the chamber of a prism. From outside, and from inside at 42.
CAGE = ["5454545454",
        "4.3..4..3v",
        "5.3..3..33",
        "4434444343",
        "4.3..3..33",
        "5.3..4..3v",
        "4.3..3..32",
        "3323323322"]
rows(32, 0, CAGE); rows(42, 0, CAGE, 2)

# What holds a lever or a button on a side of it, 8 by 12 at 0, 34. TetherRenderer draws that.
rows(0, 34, ["55555554",
             "5d3443d3",
             "53222233",
             "54222233",
             "54222233",
             "54222233",
             "54222233",
             "54222233",
             "54222233",
             "53222233",
             "5b3333a2",
             "43333322"])

# The link. Its face, 10 by 14 at 32, 10: a frame of brass around two sockets, one above the other.
LINK = ["eddddddddc",
        "d54444443c",
        "d4cddddc3c",
        "d4d....b3c",
        "d4d....b3b",
        "d4d....b3b",
        "d4d....b3b",
        "d4ccccbb3b",
        "d4d....b3b",
        "c4d....b3b",
        "c4d....b3b",
        "c4d....b3b",
        "c3cbbbba2b",
        "cbbbbbbbba"]
rows(32, 10, LINK)
for y0, high in ((13, 4), (18, 4)):
    for y in range(high):
        for x in range(4): put(35 + x, y0 + y, STEEL[0 if y == 0 or x == 0 else 1])
# The same on its side at 0, 48, 14 by 10. Its upper end is on the left, and the light still comes from above.
for y in range(10):
    for x in range(14): sheet.putpixel((x, 48 + y), sheet.getpixel((32 + y, 10 + x)))
# Its edges, 14 by 3 and 10 by 3, and its back.
rows(43, 10, ["cdddcddddcdddb", "44443444434443", "22223222232222"]); rows(43, 14, ["cddcddcddb", "4443443443", "2222322322"])
for y in range(14):
    for x in range(10): put(32 + x, 26 + y, STEEL[1 if rnd.random() < .7 else 2])
# The stick of its antenna, 2 by 12 at 43, 20: brass below, then steel, and charred where it has burnt.
for y in range(12):
    c = ('d', 'b') if y > 8 else (4, 2) if y > 3 else (1, 0)
    for x in range(2): put(43 + x, 20 + y, BRASS[c[x]] if isinstance(c[x], str) else STEEL[c[x]] if y > 3 else ((44, 36, 34), (28, 23, 24))[x])
rows(46, 20, ["dc", "cb"])
sheet.save(B + 'blaze_tether.png', optimize=True)

# The seeker: the same without the link, and everything of brass is of zinc.
zinc = Image.new('RGBA', (64, 64))
swap = {tuple(int(v * s) for v in BRASS[c]): tuple(int(v * s) for v in ZINC[c]) for c in BRASS for s in (1, .6)}
for box_ in ((0, 0, 32, 32), (32, 0, 52, 8), (0, 34, 8, 46), (32, 26, 42, 40)):
    for y in range(box_[1], box_[3]):
        for x in range(box_[0], box_[2]):
            r, g, b_, a_ = sheet.getpixel((x, y)); zinc.putpixel((x, y), swap.get((r, g, b_), (r, g, b_)) + (a_,))
zinc.save(B + 'blaze_seeker.png', optimize=True)

# The head of the match: cold, smoldering, and burning. 16 by 16 with 4 by 4 pictures of it below each other for the frames.
def tip(name, frames, mcmeta=None):
    img = Image.new('RGBA', (16, 16 * len(frames)))
    for f, (low, high, spots) in enumerate(frames):
        r = random.Random(3)
        for y in range(16):
            for x in range(16):
                p = r.random() + (.25 if (x // 4 + y // 4 + f) % 3 == 0 else 0)
                c = high if p > spots else low
                img.putpixel((x, 16 * f + y), c + (255,))
    img.save(B + name + '.png', optimize=True)
    if mcmeta: open(B + name + '.png.mcmeta', 'w', newline='').write(json.dumps({"animation": mcmeta}, indent=2) + '\n')
tip('tether_link_tip', [((58, 30, 30), (92, 40, 36), .6)])
tip('tether_link_tip_smoldering', [((120, 28, 14), (226, 92, 22), .75), ((140, 34, 14), (240, 116, 28), .65), ((168, 46, 16), (252, 146, 40), .55), ((140, 34, 14), (240, 116, 28), .65)], {"frametime": 9, "interpolate": True})
tip('tether_link_tip_burning', [((250, 150, 40), (255, 236, 150), .5), ((252, 170, 52), (255, 246, 190), .45)], {"frametime": 3, "interpolate": True})

# Models
SIDES = ('north', 'east', 'south', 'west')
def dump(path, o):
    os.makedirs(os.path.dirname(A + '/' + path), exist_ok=True); open(A + '/' + path, 'w', newline='').write(json.dumps(o, indent=2) + '\n')
def u(x1, y1, x2, y2): return [x1 / 4, y1 / 4, x2 / 4, y2 / 4]
def box(a, b, texture='#tether', **faces): return {"from": a, "to": b, "faces": {d: {"uv": uv, "texture": texture} for d, uv in faces.items() if uv}}
def turn(face, by): face["rotation"] = by; return face
FULL, LEDGE = u(0, 0, 16, 16), u(16, 0, 32, 16)
tether = []
for low in (True, False):
    y = lambda a, b: (a, b) if low else (16 - b, 16 - a)
    wide, middle, narrow = u(0, 17, 16, 19), u(0, 20, 14, 21), u(0, 22, 12, 23)
    # The lower one stands on its head, so that its wide end is the lower one.
    flip = (lambda uv: [uv[2], uv[3], uv[0], uv[1]]) if low else (lambda uv: uv)
    a, b = y(0, 2); e = box([0, a, 0], [16, b, 16], up=LEDGE if low else FULL, down=FULL if low else LEDGE, **{d: flip(wide) for d in SIDES})
    for d in SIDES: e["faces"][d]["cullface"] = d
    e["faces"]['down' if low else 'up']["cullface"] = 'down' if low else 'up'
    tether.append(e)
    a, b = y(2, 3); tether.append(box([1, a, 1], [15, b, 15], **{d: flip(middle) for d in SIDES}, **{'up' if low else 'down': u(17, 1, 31, 15)}))
    a, b = y(3, 4); tether.append(box([2, a, 2], [14, b, 14], **{d: flip(narrow) for d in SIDES}, **{'up' if low else 'down': u(18, 2, 30, 14)}))
OUT, IN = u(32, 0, 42, 8), u(42, 0, 52, 8)
for front, back, a, b in (('north', 'south', [3, 4, 3], [13, 12, 3]), ('south', 'north', [3, 4, 13], [13, 12, 13]), ('west', 'east', [3, 4, 3], [3, 12, 13]), ('east', 'west', [13, 4, 3], [13, 12, 13])):
    tether.append(box(a, b, **{front: OUT, back: IN}))
bare = list(tether)
PLAQUE, EDGE = u(0, 24, 6, 30), u(0, 31, 6, 32)
# They leave a pixel free at the edges of the block, and two in between.
def plaque(x, z, side): return (box([x, 0, z], [x + 6, 6, z + 1], **{side: PLAQUE, 'north' if side == 'south' else 'south': u(32, 27, 38, 33)}, up=EDGE, down=EDGE, west=u(0, 24, 1, 30), east=u(5, 24, 6, 30)))
PLACES = ((-1, 'north'), (16, 'south'))
for z, side in PLACES:
    for x in (1, 9): tether.append(plaque(x, z, side))
# There is only one on a seeker, in the middle.
seeker = bare + [plaque(5, z, side) for z, side in PLACES]
TEXTURES = {"particle": "the_brine:block/blaze_prism_dust", "tether": "the_brine:block/blaze_tether"}
base = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": TEXTURES}
dump('models/block/blaze_tether.json', dict(base, elements=tether))
zincy = dict(base, textures=dict(TEXTURES, tether="the_brine:block/blaze_seeker"))
dump('models/block/blaze_seeker.json', dict(zincy, elements=seeker))


def quarter(element):
    """The same element after the whole model has made a quarter turn, clockwise from above."""
    (x1, y1, z1), (x2, y2, z2) = element["from"], element["to"]
    around = {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}
    faces = {}
    for side, face in element["faces"].items():
        face = dict(face)
        if side in ("up", "down"): face["rotation"] = (face.get("rotation", 0) + (90 if side == "up" else 270)) % 360
        if not face.get("rotation", 1): del face["rotation"]
        if "cullface" in face: face["cullface"] = around[face["cullface"]]
        faces[around[side]] = face
    return dict(element, **{"from": [16 - z2, y1, x1], "to": [16 - z1, y2, x2], "faces": faces})


# On a wall there is no quarter turn around its own axis, so that is another model.
dump('models/block/blaze_tether_turned.json', dict(base, elements=[quarter(e) for e in tether]))
dump('models/block/blaze_seeker_turned.json', dict(zincy, elements=[quarter(e) for e in seeker]))
WAYS = {"up": {}, "down": {"x": 180, "y": 180}, "north": {"x": 90}, "east": {"x": 90, "y": 90}, "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270}}
for name in ('blaze_tether', 'blaze_seeker'): dump(f'blockstates/{name}.json', {"variants": {f"axis={axis},facing={way}": dict({"model": f"the_brine:block/{name}" + ("_turned" if axis == 'x' else "")}, **turned) for way, turned in WAYS.items() for axis in 'zx'}})

STICK, KNOB, FACE_, BACK = u(43, 20, 45, 32), u(46, 20, 48, 22), u(32, 10, 42, 24), u(32, 26, 42, 40)
LONG, SHORT = u(43, 10, 57, 13), u(43, 14, 53, 17)
def head(a, b, state):
    e = box(a, b, '#tip', **{d: [0, 0, 2, 2] if d in ('north', 'south') else [2, 2, 4, 4] if d in ('east', 'west') else [4, 4, 6, 6] for d in SIDES + ('up', 'down')})
    if state: e["neoforge_data"] = {"block_light": 15, "sky_light": 15}
    return e
def stick(x, y1, y2, z, rows_):
    """One pixel thick, with the light and the dark side of its picture."""
    lit, dark = u(43, 20, 44, 20 + rows_), u(44, 20, 45, 20 + rows_)
    return box([x, y1, z], [x + 1, y2, z + 1], north=dark, west=lit, south=lit, east=dark, up=u(43, 20, 44, 21), down=u(44, 31, 45, 32))
# The nozzle of a prism is a bit narrower than a block, and its glass as well. So it stands on a foot that reaches down to them, and ends inside of anything else.
SOLE, ANKLE = u(34, 30, 40, 36), u(44, 14, 50, 16)
# A wrench moves the ember down its antenna, one step for each strength of the signal. So it is a model of its own for each of these places.
def embers(pose, state, name, tip, low):
    for strength in range(1, 16):
        down = round((15 - strength) * low / 14, 3)
        a = [tip[0], round(tip[1] - down, 3), tip[2]]
        dump(f'models/block/tether_link/ember{pose}{name}_{strength}.json', dict(base, textures=dict(TEXTURES, tip="the_brine:block/tether_link_tip" + name), elements=[head(a, [a[0] + 2, round(a[1] + 2, 3), a[2] + 2], state)]))
for state, name in ((0, ''), (1, '_smoldering'), (2, '_burning')):
    look = dict(base, textures=dict(TEXTURES, tip="the_brine:block/tether_link_tip" + name))
    # On the ground, with its upper end in the south.
    face = box([3, 0, 1], [13, 3, 15], up=FACE_, down=BACK, north=SHORT, south=SHORT, west=LONG, east=LONG); turn(face["faces"]["up"], 180)
    floor = [face, box([5, -2, 5], [11, 0, 11], down=SOLE, **{d: ANKLE for d in SIDES}), box([13, 0, 12.5], [14.5, 1.5, 14.5], up=KNOB, south=KNOB, east=KNOB, north=KNOB), stick(13, .5, 11.5, 13, 11), head([12.5, 11.5, 12.5], [14.5, 13.5, 14.5], state)]
    # The item has all of it at once.
    if not name:
        dump('models/block/tether_link.json', dict(look, elements=floor))
        dump('models/block/tether_link/base.json', dict(base, elements=floor[:-1]))
    embers('', state, name, floor[-1]["from"], 10)
    # On a wall in the south of it, and it looks north.
    wall = [box([3, 1, 13], [13, 15, 16], north=FACE_, south=BACK, up=SHORT, down=SHORT, west=LONG, east=LONG), box([5, 5, 16], [11, 11, 18], south=SOLE, up=ANKLE, down=ANKLE, west=ANKLE, east=ANKLE), box([1.5, 5, 12.5], [3, 6.5, 14.5], up=KNOB, north=KNOB, west=KNOB, down=KNOB, south=KNOB),
            stick(2, 5.5, 14.5, 13, 9), head([1.5, 14.5, 12.5], [3.5, 16.5, 14.5], state)]
    for d in ('west', 'east'):
        for one in wall[:2]: turn(one["faces"][d], 90)
    if not name: dump('models/block/tether_link/base_wall.json', dict(base, elements=wall[:-1]))
    embers('_wall', state, name, wall[-1]["from"], 8)
    # The same on its side, for a prism that lies on its side. Its upper end is in the east, next to the antenna, which still points up.
    level = [box([1, 3, 13], [15, 13, 16], north=u(0, 48, 14, 58), south=BACK, up=LONG, down=LONG, west=SHORT, east=SHORT), box([5, 5, 16], [11, 11, 18], south=SOLE, up=ANKLE, down=ANKLE, west=ANKLE, east=ANKLE), box([15, 5, 12.5], [16.5, 6.5, 14.5], up=KNOB, north=KNOB, east=KNOB, down=KNOB, south=KNOB),
             stick(15, 5.5, 14.5, 13, 9), head([14.5, 14.5, 12.5], [16.5, 16.5, 14.5], state)]
    turn(level[0]["faces"]["south"], 90)
    for d in ('west', 'east'):
        for one in level[:2]: turn(one["faces"][d], 90)
    if not name: dump('models/block/tether_link/base_wall_turned.json', dict(base, elements=level[:-1]))
    embers('_wall_turned', state, name, level[-1]["from"], 8)
parts = []
for facing, x, y in (('up', 0, 0), ('down', 180, 0), ('north', 0, 0), ('east', 0, 90), ('south', 0, 180), ('west', 0, 270)):
    for turned in ('false', 'true'):
        flat = facing in ('up', 'down')
        pose, around = '' if flat else '_wall_turned' if turned == 'true' else '_wall', 90 if flat and turned == 'true' else y
        def part(model, **when):
            v = {"model": "the_brine:block/tether_link/" + model}
            if x: v["x"] = x
            if around: v["y"] = around
            parts.append({"when": dict(facing=facing, turned=turned, **when), "apply": v})
        part('base' + pose)
        for strength in range(1, 16):
            part(f'ember{pose}_{strength}', linked='false', powered='false', strength=str(strength))
            part(f'ember{pose}_smoldering_{strength}', linked='true', powered='false', strength=str(strength))
            part(f'ember{pose}_burning_{strength}', powered='true', strength=str(strength))
dump('blockstates/tether_link.json', {"multipart": parts})
dump('models/item/tether_link.json', {"parent": "the_brine:block/tether_link", "display": {
    "gui": {"rotation": [30, 45, 0], "translation": [0, 2, 0], "scale": [.75] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [.4] * 3},
    "fixed": {"rotation": [270, 0, 0], "translation": [0, 0, -3], "scale": [.7] * 3},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 2], "scale": [.4] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 3, 0], "scale": [.45] * 3},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 3, 0], "scale": [.45] * 3}}})
pylon = json.load(open(A + '/models/item/blaze_pylon.json'))
for name in ('blaze_tether', 'blaze_seeker'): dump(f'models/item/{name}.json', {"parent": "minecraft:builtin/entity", "gui_light": "side", "textures": {"particle": "the_brine:block/blaze_prism_dust"}, "display": pylon["display"]})
