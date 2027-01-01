"""Draws the Caged Network Pipe and the Blaze Hood, and writes their models: python art/pipes.py"""
import json
import math
import os
import random

from PIL import Image

A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine'); B = A + '/textures/block/'
# The same steel as the cage of a pylon, and the same brass as its brazier.
STEEL = [(22, 19, 32), (28, 32, 46), (32, 46, 61), (42, 63, 80), (58, 85, 103), (86, 118, 135), (134, 164, 176)]
BRASS = {'a': (92, 58, 28), 'b': (139, 94, 42), 'c': (184, 134, 58), 'd': (222, 178, 86), 'e': (247, 219, 140)}
SIDES = ('north', 'east', 'south', 'west')
WAYS = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "east": {"x": 90, "y": 90}, "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270}}
rnd = random.Random(18)
sheet = None
def new():
    global sheet
    sheet = Image.new('RGBA', (64, 64))
def rows(x0, y0, text, dark=0):
    for y, row in enumerate(text):
        for x, c in enumerate(row):
            if c in BRASS: sheet.putpixel((x0 + x, y0 + y), tuple(int(v * (.6 if dark else 1)) for v in BRASS[c]) + (255,))
            elif c in 'xyz': sheet.putpixel((x0 + x, y0 + y), ((v := {'x': 255, 'y': 226, 'z': 190}[c]), v, v, 255))
            elif c != '.': sheet.putpixel((x0 + x, y0 + y), STEEL[max(0, int(c) - dark)] + (255,))
def dump(path, o):
    os.makedirs(os.path.dirname(A + '/' + path), exist_ok=True); open(A + '/' + path, 'w', newline='').write(json.dumps(o, indent=2) + '\n')
def u(x, y, w, h): return [x / 4, y / 4, (x + w) / 4, (y + h) / 4]
def box(a, b, **faces): return {"from": a, "to": b, "faces": {d: {"uv": uv, "texture": "#all"} for d, uv in faces.items() if uv}}
def around(uv): return {d: uv for d in SIDES}
def model(name, elements, texture): dump(f'models/block/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": {"particle": "the_brine:block/blaze_prism_dust", "all": texture}, "elements": elements})

# The pipe. Its cage is as wide as a fluid pipe of Create, with windows like those of a spawner, and the tube in there is half of that.
new()
CAGE = ["65554554",
        "5..43..3",
        "5..32..3",
        "54433332",
        "54333332",
        "5..32..3",
        "4..32..2",
        "43333322"]
rows(0, 0, CAGE); rows(9, 0, CAGE, 2)
TUBE = ["dcba", "ecbb", "dcba", "dcbb", "dcba", "ecbb", "dcba", "dcbb"]
rows(18, 0, TUBE)
rows(23, 0, ["dddc", "dccb", "dccb", "cbba"])
# The flare, 6 and 8 wide, and the wrap around its end, 10 by 2, with what one sees of all that from the front.
rows(0, 10, ["dccbba", "cbbaaa"]); rows(8, 10, ["eddccbba", "dccbbbaa"])
rows(0, 14, ["eeddddcccb", "cbbbbbbbaa"])
rows(0, 18, ["eeeddddddc", "edccccccbb", "dc222222bb", "dc200002bb", "dc200002bb", "dc200002bb", "dc200002bb", "dc222222ba", "dbbbbbbbaa", "cbbbbaaaaa"])
rows(12, 18, ["dddddddddc", "dccccccccb", "dccccccccb", "dccccccccb", "dccccccccb", "dccccccccb", "dccccccccb", "dccccccccb", "dccccccccb", "cbbbbbbbba"])
# What one sees of it in a casing: the rim of the cage, and the tube further in.
def rim(x0, y0, light, mid, dark):
    for y in range(8):
        for x in range(8):
            edge = x in (0, 7) or y in (0, 7)
            if edge: c = light if y == 0 or x == 0 else dark if y == 7 or x == 7 else mid
            else: c = STEEL[0] + (255,) if x in (1, 6) or y in (1, 6) else BRASS['dcba'[min(3, (x + y - 4) // 2)]] + (255,) if x in (2, 5) or y in (2, 5) else (24, 15, 14, 255)
            sheet.putpixel((x0 + x, y0 + y), c)
rim(24, 18, STEEL[6] + (255,), STEEL[5] + (255,), STEEL[3] + (255,))
sheet.save(B + 'caged_network_pipe.png', optimize=True)
# The other kind is the same, with wide ribbons of brass wound around it. They go on from one block to the next: a turn takes 8 pixels, and whoever turns a pipe upside down gets the same again.
rim(24, 18, BRASS['e'] + (255,), BRASS['c'] + (255,), BRASS['b'] + (255,))
RIBBON = {-2: 'b', -1: 'c', 0: 'd', 1: 'e'}
for k in range(4):
    for x in range(8):
        across = x + .5 + 8 * k - 4; rise = math.floor(abs(across) / 4 + .5) * (1 if across > 0 else -1)
        for y in range(16):
            row = math.floor((15.5 - y - rise + 4) % 8 - 4)
            if row not in RIBBON: continue
            # A bit of wear, and a seam every now and then.
            c = RIBBON[row]
            if row in (-1, 0) and (x * 5 + y * 3 + k * 7) % 11 == 0: c = chr(ord(c) - 1)
            sheet.putpixel((k * 8 + x, 40 + y), BRASS[c] + (255,))
            sheet.putpixel((32 + k * 8 + x, 40 + y), tuple(int(v * .5) for v in BRASS[c]) + (255,))
sheet.save(B + 'coiled_network_pipe.png', optimize=True)
def coil(y1, y2):
    """The ribbons between two heights. Seen from outside, they go on to the right from each side to the next."""
    a, b = 3.7, 12.3; out = []
    for k, (d, back, f, t) in enumerate((('east', 'west', [b, y1, a], [b, y2, b]), ('north', 'south', [a, y1, a], [b, y2, a]), ('west', 'east', [a, y1, a], [a, y2, b]), ('south', 'north', [a, y1, b], [b, y2, b]))):
        x1, v1, x2, v2 = u(k * 8, 56 - y2, 8, y2 - y1)
        out.append(box(f, t, **{d: [x1, v1, x2, v2], back: [x2 + 8, v1, x1 + 8, v2]}))
    return out
def cage(y1, y2):
    """Four walls from one height to another, seen from both sides."""
    h = y2 - y1; out, back = u(0, 0, 8, h), u(9, 0, 8, h)
    return [box([4, y1, 4], [12, y2, 4], north=out, south=back), box([4, y1, 12], [12, y2, 12], south=out, north=back), box([4, y1, 4], [4, y2, 12], west=out, east=back), box([12, y1, 4], [12, y2, 12], east=out, west=back)]
END = [box([6, 10, 6], [10, 12, 10], **around(u(18, 0, 4, 2))),
       box([5, 12, 5], [11, 13, 11], down=u(13, 19, 6, 6), **around(u(0, 10, 6, 1))),
       box([4, 13, 4], [12, 14, 12], down=u(13, 19, 8, 8), **around(u(8, 10, 8, 1))),
       box([3, 14, 3], [13, 16, 13], up=u(0, 18, 10, 10), down=u(12, 18, 10, 10), **around(u(0, 14, 10, 2)))]
# In a casing: a side is either a whole one, or has the pipe in it. See CasedModel for what is on it.
def plain(a, b, uv): return {"from": a, "to": b, "faces": {"up": {"uv": uv, "texture": "#casing", "cullface": "up"}}}
WHOLE = [plain([0, 16, 0], [16, 16, 16], [0, 0, 16, 16])]
MOUTH = [plain([x1, 16, z1], [x2, 16, z2], [x1, z1, x2, z2]) for x1, z1, x2, z2 in ((0, 0, 16, 4), (0, 12, 16, 16), (0, 4, 4, 12), (12, 4, 16, 12))]
RIM = [box([x1, 16, z1], [x2, 16, z2], up=u(20 + x1, 14 + z1, x2 - x1, z2 - z1)) for x1, z1, x2, z2 in ((4, 4, 12, 5), (4, 11, 12, 12), (4, 5, 5, 11), (11, 5, 12, 11))]
DEEP = u(18, 21, 1, 1)
RIM += [box([5, 15, 5], [11, 15, 11], up=u(25, 19, 6, 6)), box([5, 15, 5], [11, 16, 5], south=DEEP), box([5, 15, 11], [11, 16, 11], north=DEEP), box([5, 15, 5], [5, 16, 11], east=DEEP), box([11, 15, 5], [11, 16, 11], west=DEEP)]
for e in RIM: e["faces"] = {d: dict(f, cullface="up") for d, f in e["faces"].items()}
# The ribbons only fit together if the opposite side is turned around the other axis.
OPPOSITE = dict(WAYS, south={"x": 270}, west={"x": 270, "y": 90})
for pipe in ('caged_network_pipe', 'coiled_network_pipe'):
    texture = "the_brine:block/" + pipe; coiled = pipe.startswith('coiled')
    model(pipe + '/core', [box([6, 6, 6], [10, 10, 10], up=u(23, 0, 4, 4), down=u(23, 0, 4, 4), **around(u(23, 0, 4, 4)))], texture)
    model(pipe + '/wall', [box([4, 12, 4], [12, 12, 12], up=u(0, 0, 8, 8), down=u(9, 0, 8, 8))], texture)
    model(pipe + '/arm', cage(12, 16) + [box([6, 10, 6], [10, 16, 10], **around(u(18, 0, 4, 6)))], texture)
    model(pipe + '/end', END, texture)
    for name, elements in (('whole', WHOLE), ('mouth', MOUTH + RIM)): dump(f'models/block/{pipe}/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "the_brine:block/prism_casing", "casing": "the_brine:block/prism_casing", "all": texture}, "elements": elements})
    parts = [{"when": {"cased": "false"}, "apply": {"model": f"the_brine:block/{pipe}/core"}}]
    for way, turned in WAYS.items():
        for value, name in (('none', 'wall'), ('pipe', 'arm'), ('end', 'end')): parts.append({"when": {way: value, "cased": "false"}, "apply": dict({"model": f"the_brine:block/{pipe}/{name}"}, **turned)})
        for value, name in (('none', 'whole'), ('pipe|end', 'mouth')): parts.append({"when": {way: value, "cased": "true"}, "apply": dict({"model": f"the_brine:block/{pipe}/{name}"}, **turned)})
    if coiled:
        model(pipe + '/coil_arm', coil(12, 16), texture); model(pipe + '/coil', coil(4, 12), texture)
        for way, turned in OPPOSITE.items(): parts.append({"when": {way: "pipe", "cased": "false"}, "apply": dict({"model": f"the_brine:block/{pipe}/coil_arm"}, **turned)})
        for one, other in (('up', 'down'), ('north', 'south'), ('east', 'west')):
            straight = {w: "pipe|end" if w in (one, other) else "none" for w in WAYS}
            parts.append({"when": dict(straight, cased="false"), "apply": dict({"model": f"the_brine:block/{pipe}/coil"}, **WAYS[one])})
    dump(f'blockstates/{pipe}.json', {"multipart": parts})

# In somebody's hand: upright, with an end at the top and one at the bottom.
def flip(e):
    f = dict(e, **{"from": [e["from"][0], 16 - e["to"][1], e["from"][2]], "to": [e["to"][0], 16 - e["from"][1], e["to"][2]]}); faces = dict(e["faces"])
    f["faces"] = {{'up': 'down', 'down': 'up'}.get(d, d): dict(v, uv=[v["uv"][0], v["uv"][3], v["uv"][2], v["uv"][1]] if d in SIDES else v["uv"]) for d, v in faces.items()}
    return f
DISPLAY = json.load(open(A + '/models/item/blaze_prism.json'))["display"]
DISPLAY = dict(DISPLAY, gui={"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.72] * 3})
def item(name, elements, texture, scale=.72): dump(f'models/item/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "the_brine:block/blaze_prism_dust", "all": texture}, "elements": elements, "display": dict(DISPLAY, gui=dict(DISPLAY["gui"], scale=[scale] * 3))})
item('caged_network_pipe', cage(4, 12) + [box([6, 4, 6], [10, 12, 10], **around(u(18, 0, 4, 8)))] + END + [flip(e) for e in END], "the_brine:block/caged_network_pipe", .8)
item('coiled_network_pipe', cage(4, 12) + [box([6, 4, 6], [10, 12, 10], **around(u(18, 0, 4, 8)))] + coil(4, 12) + END + [flip(e) for e in END], "the_brine:block/coiled_network_pipe", .8)

# The hood. While nobody uses it, it is a whole block: riveted plates between two rails, a grate in the front, and the end of a pipe on top. Its flaps are not in here, see HoodRenderer.
new()
def plates(x0, y0, w, h, light=4, dark=1):
    for y in range(h):
        for x in range(w):
            r = rnd.random(); c = 3 if r < .13 else 1 if r > .88 else 2
            if y == 0 or x == 0: c = light
            elif y == h - 1 or x == w - 1: c = dark
            sheet.putpixel((x0 + x, y0 + y), STEEL[c] + (255,))
def dots(x0, y0, places, c):
    for x, y in places: sheet.putpixel((x0 + x, y0 + y), BRASS[c] + (255,))
# The front and the back, with a rail of brass above the flaps. The grate is eight by five, and one looks through between its bars.
RAIL = ["6555555555555554", "5d333333333333d3", "4322222222222221", "eddddcccccccbbba", "1111111111111111"]
for x0 in (0, 17):
    plates(x0, 0, 16, 16); rows(x0, 0, RAIL)
    dots(x0, 0, ((1, 14), (14, 14)), 'b')
rows(3, 7, ["eddddccccb",
            "d4.4.4.4.b",
            "d4.4.4.4.b",
            "c3.3.3.3.b",
            "c3.3.3.3.a",
            "c2.2.2.2.a",
            "bbbbbaaaaa"])
for y in range(8, 13):
    for x in (5, 7, 9, 11): sheet.putpixel((x, y), (0, 0, 0, 0))
# Slits for the air in the back.
for y in (8, 10, 12):
    for x in range(4, 12): sheet.putpixel((17 + x, y), STEEL[0] + (255,)); sheet.putpixel((17 + x, y + 1), STEEL[3] + (255,))
# The upper part of the other two sides, 16 by 7, and what is behind the flaps, 16 by 9.
plates(34, 0, 16, 7); rows(34, 0, RAIL[:4]); rows(34, 4, ["1111111111111111", "3222222322222221", "1111111111111111"])
for y in range(9):
    for x in range(16): sheet.putpixel((34 + x, 8 + y), STEEL[1 if x % 4 else 0] + (255,))
# A flap, 16 by 9, from outside and from inside, and its edges.
plates(0, 17, 16, 9, 4, 1); rows(0, 17, ["5444444444444443"]); rows(0, 25, ["dccccccccccbbbba"])
rows(3, 20, ["3333333333", "1111111111"]); rows(3, 22, ["3333333333", "1111111111"]); dots(0, 17, ((1, 1), (14, 1), (1, 6), (14, 6)), 'c')
plates(17, 17, 16, 9, 3, 1); rows(17, 25, ["2222222222222221"]); rows(17, 17, ["eedddddccccccbbb", "bbbbbaaaaaaaaaaa"]); rows(17, 21, ["1111111111111111"])
rows(34, 18, ["4433333333333332", "bbbbaaaaaaaaaaaa"])
# From above: the end of a pipe in the middle of a plate. From below: a dark opening.
plates(0, 27, 16, 16); dots(0, 27, ((1, 1), (14, 1), (1, 14), (14, 14)), 'd')
rows(3, 30, ["eeeddddddc", "edccccccbb", "dc222222bb", "dc211111bb", "dc211111bb", "dc211111bb", "dc211111bb", "dc211111ba", "dbbbbbbbaa", "cbbbbaaaaa"])
for y in range(16):
    for x in range(16): d = min(x, y, 15 - x, 15 - y); sheet.putpixel((17 + x, 27 + y), STEEL[3 if d == 0 else 2] + (255,))
for y in range(4):
    for x in range(4): sheet.putpixel((34 + x, 27 + y), STEEL[0] + (255,))
sheet.save(B + 'blaze_hood.png', optimize=True)

# What smolders behind the grate, in eight pictures of eight by five that come one after the other, in shades that take on the color of the blaze. And the cold ash that is there otherwise.
COALS = [[rnd.random() for x in range(8)] for y in range(5)]
glow = Image.new('RGBA', (16, 16 * 8), (0, 0, 0, 255))
for frame in range(8):
    for y in range(16):
        for x in range(16):
            cx, cy = min(x, 7), min(y, 4); beat = .5 + .5 * math.sin((frame / 8 + COALS[cy][cx]) * 2 * math.pi)
            v = (.34 + .13 * cy) * (.55 + .45 * beat) + (.25 if COALS[cy][cx] > .7 else 0); v = min(255, int(v * 255) // 28 * 28)
            glow.putpixel((x, frame * 16 + y), (v, v, v, 255))
glow.save(B + 'blaze_hood_embers.png', optimize=True)
open(B + 'blaze_hood_embers.png.mcmeta', 'w', newline='').write(json.dumps({"animation": {"frametime": 5, "interpolate": True}}, indent=2) + '\n')
ash = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16): ash.putpixel((x, y), STEEL[1 if COALS[min(y, 4)][min(x, 7)] > .75 and y > 2 else 0] + (255,))
ash.save(B + 'blaze_hood_ash.png', optimize=True)

BEHIND, DARK = u(34, 8, 16, 9), u(35, 28, 2, 2)
# The flaps hang in the sides from 3 to 12, so that they come to lie on the open cage below.
LOWER = u(34, 4, 16, 3)
hood = [box([0, 12, 0], [16, 16, 16], north=u(0, 0, 16, 4), south=u(17, 0, 16, 4), west=u(34, 0, 16, 4), east=u(34, 0, 16, 4), down=DARK),
        box([0, 0, 0], [16, 3, 16], north=u(0, 13, 16, 3), south=u(17, 13, 16, 3), west=LOWER, east=LOWER, up=DARK),
        # The front stays in one piece, and the edges of the flaps are next to it.
        box([1, 3, 0], [15, 12, 0], north=u(1, 4, 14, 9)), box([1, 3, 16], [15, 12, 16], south=u(18, 4, 14, 9)),
        box([1, 3, 0], [1, 12, 16], west=BEHIND, east=DARK), box([15, 3, 0], [15, 12, 16], east=BEHIND, west=DARK),
        box([1, 3, 1.5], [15, 12, 1.5], south=DARK), box([1, 3, 16], [15, 12, 16], north=DARK)]
def frame(y, up, uv, low, high):
    """A plate with a square hole in it."""
    out = []
    for x1, z1, x2, z2 in ((0, 0, 16, low), (0, high, 16, 16), (0, low, low, high), (high, low, 16, high)):
        out.append(box([x1, y, z1], [x2, y, z2], **{'up' if up else 'down': u(uv[0] + x1, uv[1] + (z1 if up else 16 - z2), x2 - x1, z2 - z1)}))
    return out
def walls(low, high, y1, y2): return [box([low, y1, low], [high, y2, low], south=DARK), box([low, y1, high], [high, y2, high], north=DARK), box([low, y1, low], [low, y2, high], east=DARK), box([high, y1, low], [high, y2, high], west=DARK)]
hood += frame(16, True, (0, 27), 5, 11) + walls(5, 11, 13, 16) + [box([5, 13, 5], [11, 13, 11], up=DARK)] + frame(0, False, (17, 27), 2, 14)
def behind(texture, **more): return dict({"from": [4, 3, 1], "to": [12, 8, 1], "faces": {"north": dict({"uv": [0, 0, 8, 5], "texture": texture}, **more)}})
glowing = dict(behind('#embers', tintindex=0), shade=False, neoforge_data={"block_light": 15, "sky_light": 15})
def flap(x):
    out, inner = u(0, 17, 16, 9), u(17, 17, 16, 9); left = x == 0
    return box([x + .02, 3.02, .02], [x + .98, 11.98, 15.98], west=out if left else inner, east=inner if left else out, north=u(15 if left else 0, 4, 1, 9), south=u(17 if left else 32, 4, 1, 9), up=u(34, 18, 16, 1), down=u(34, 19, 16, 1))
MORE = {"embers": "the_brine:block/blaze_hood_embers", "ash": "the_brine:block/blaze_hood_ash"}
def named(name, elements): dump(f'models/block/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": dict({"particle": "the_brine:block/blaze_prism_dust", "all": "the_brine:block/blaze_hood"}, **MORE), "elements": elements})
named('blaze_hood', hood + [behind('#ash')]); named('blaze_hood_lit', hood + [glowing]); named('blaze_hood_flap_left', [flap(0)]); named('blaze_hood_flap_right', [flap(15)])
variants = {}
for face, x in (('floor', 0), ('wall', 90), ('ceiling', 180)):
    for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for lit in ('false', 'true'):
            v = {"model": "the_brine:block/blaze_hood" + ('_lit' if lit == 'true' else '')}
            if x: v["x"] = x
            if x == 180: y2 = (y + 180) % 360
            else: y2 = y
            if y2: v["y"] = y2
            variants[f"face={face},facing={facing},lit={lit}"] = v
dump('blockstates/blaze_hood.json', {"variants": variants})
item('blaze_hood', hood + [behind('#ash'), flap(0), flap(15)], "the_brine:block/blaze_hood", .625)
held = json.load(open(A + '/models/item/blaze_hood.json')); held["textures"].update(MORE); dump('models/item/blaze_hood.json', held)

# The plates of its bellows, see HoodRenderer: a strip that is four wide at its tip and two at the hinge, from the front, and below that the same from outside, sixteen long. The lower edge of each is in the shade of whatever is above it.
sheet = Image.new('RGBA', (16, 16))
rows(0, 0, ["2111", "6543", "5432", "4432", "4321", ".43.", ".32.", ".32.", ".21."])
rows(0, 10, ["3222232222322221", "4333343333433332", "5444454444544443", "1111211111121111"])
sheet.save(A + '/textures/entity/hood_bellows.png', optimize=True)

# The combinerator: a hollow case of steel on a foot, a window in each side behind a ring for a pipe, and a crystal between four claws on top. In its middle is the beacon that it is made of.
new()
plates(0, 0, 12, 11); dots4 = ((1, 1), (10, 1), (1, 9), (10, 9))
for x, y in dots4: sheet.putpixel((x, y), STEEL[6] + (255,))
for y in range(1, 9):
    for x in range(2, 10): sheet.putpixel((x, y), (0, 0, 0, 0))
plates(0, 12, 12, 12)
plates(13, 12, 14, 14, 5, 2)
for x, y in ((1, 1), (12, 1), (1, 12), (12, 12)): sheet.putpixel((13 + x, 12 + y), STEEL[6] + (255,))
rows(13, 27, ["65555444444333", "32222222222111"])
# A ring from the front, ten wide with a window of eight, and its edge.
rows(28, 0, ["6655555554"] + ["5........3"] * 8 + ["4333333332"])
rows(28, 11, ["5554444333", "3222222211"]); rows(28, 14, ["53", "42", "42", "42", "42", "42", "42", "42", "42", "31"])
# What holds the crystal: its rim from the side and from above, and a claw.
rows(40, 3, ["6555544443", "3222222221"])
rows(40, 8, ["6555555554", "5444444433", "54......33", "54......33", "54......33", "54......33", "54......33", "54......33", "5433333333", "4333333332"])
rows(52, 8, ["65", "43", "32"])
# The dark glass behind the windows, eight by eight, with some light on it.
for y in range(8):
    for x in range(8): sheet.putpixel((40 + x, 20 + y), ((70, 112, 128) if (x + y) % 8 in (0, 1) else (40, 66, 84) if x in (0, 7) or y in (0, 7) else (52, 86, 104)) + (255,))
sheet.save(B + 'blaze_combinerator.png', optimize=True)
# The windows and the crystal. Both of them one can see through.
clear = Image.new('RGBA', (32, 32))
for y in range(8):
    for x in range(8):
        d = min(x, y, 7 - x, 7 - y)
        clear.putpixel((x, y), (214, 244, 250, 190) if d == 0 and (x + y < 7 or (x, y) == (7, 7)) else (150, 200, 216, 130) if d == 0 else (244, 254, 255, 92) if x + y == 5 and x in (1, 2, 3) or (x, y) in ((1, 2), (2, 1)) else (236, 252, 255, 60) if x + y == 11 else (176, 224, 236, 22))
for y in range(5):
    for x in range(5):
        d = min(x, y, 4 - x, 4 - y); v, a = (255, 240) if d == 0 and x + y < 5 else (206, 215) if d == 0 else (255, 200) if x == y else (226, 170)
        clear.putpixel((16 + x, y), (v, v, v, a))
clear.save(B + 'blaze_combinerator_glass.png', optimize=True)
# The beacon in the color of the blazes, in shades: bright edges, a brighter heart.
core = Image.new('RGBA', (16, 16), (255, 255, 255, 255))
for y in range(6):
    for x in range(6): d = min(x, y, 5 - x, 5 - y); v = (214, 168, 255)[d] + (26 if x + y < 5 and d < 2 else 0); core.putpixel((x, y), (v, v, v, 255))
core.save(B + 'blaze_combinerator_core.png', optimize=True)
DEEP = u(40, 20, 8, 8)
def turned(side, a, b, faces):
    """Something that is written down for the north side."""
    (x1, y1, z1), (x2, y2, z2) = a, b; turns = SIDES.index(side)
    for _ in range(turns): x1, z1, x2, z2 = 16 - z2, x1, 16 - z1, x2
    return box([x1, y1, z1], [x2, y2, z2], **{d if d in ('up', 'down') else SIDES[(SIDES.index(d) + turns) % 4]: uv for d, uv in faces.items()})
def bright(e, light, texture, tint=False):
    for f in e["faces"].values(): f["texture"] = texture; f.update(dict(tintindex=0) if tint else {})
    return dict(e, shade=False, neoforge_data={"block_light": light, "sky_light": light})
def case():
    edge = u(28, 11, 10, 2); upright = u(28, 14, 2, 10)
    out = [box([1, 0, 1], [15, 2, 15], up=u(13, 12, 14, 14), down=u(13, 12, 14, 14), **around(u(13, 27, 14, 2))),
           box([2, 2, 2], [14, 13, 14], up=u(0, 12, 12, 12), **around(u(0, 0, 12, 11))),
           box([3, 13, 3], [13, 14, 13], up=u(40, 8, 10, 10), down=u(13, 12, 10, 10), **around(u(40, 3, 10, 1)))]
    for x in (3, 11):
        for z in (3, 11): out.append(box([x, 14, z], [x + 2, 16, z + 2], up=u(52, 8, 2, 2), **around(u(52, 9, 2, 2))))
    for side in SIDES:
        out += [turned(side, [3, 3, 0], [13, 13, 2], dict(north=u(28, 0, 10, 10), up=edge, down=edge, east=upright, west=upright)),
                # The inside of the ring, and of the wall behind that.
                bright(turned(side, [4, 4, .01], [12, 4, 4], dict(up=u(40, 20, 8, 4))), 9, '#all'), bright(turned(side, [4, 12, .01], [12, 12, 4], dict(down=u(40, 20, 8, 4))), 9, '#all'),
                bright(turned(side, [4, 4, .01], [4, 12, 4], dict(east=u(40, 20, 4, 8))), 9, '#all'), bright(turned(side, [12, 4, .01], [12, 12, 4], dict(west=u(40, 20, 4, 8))), 9, '#all')]
    # The room in the middle has no walls, as its windows are as wide as that.
    return out + [bright(box([4, 4, 4], [12, 4, 12], up=DEEP), 9, '#all'), bright(box([4, 12, 4], [12, 12, 12], down=DEEP), 9, '#all')]
def core_(lit): uv = [0, 0, 6, 6] if lit else [5, 5, 11, 11]; return bright(box([5, 5, 5], [11, 11, 11], up=uv, down=uv, **around(uv)), 15, '#core', lit)
def glass(lit):
    pane = [0, 0, 4, 4]; gem = [8, 0, 10.5, 2.5]
    return [bright(turned(side, [4, 4, 1], [12, 12, 1], dict(north=pane)), 12, '#glass') for side in SIDES] + [bright(box([5.5, 12, 5.5], [10.5, 15.98, 10.5], up=gem, **around(gem)), 15, '#glass', True)]
def machine(lit, **more):
    textures = {"particle": "the_brine:block/blaze_prism_dust", "all": "the_brine:block/blaze_combinerator", "glass": "the_brine:block/blaze_combinerator_glass", "core": "the_brine:block/blaze_combinerator_core" if lit else "minecraft:block/beacon"}
    def part(kind, elements): return {"parent": "minecraft:block/block", "render_type": f"minecraft:{kind}", "ambientocclusion": False, "textures": textures, "elements": elements}
    return dict({"parent": "minecraft:block/block", "loader": "neoforge:composite", "ambientocclusion": False, "textures": {"particle": textures["particle"]}, "children": {"case": part('cutout', case() + [core_(lit)]), "glass": part('translucent', glass(lit))}, "item_render_order": ["case", "glass"]}, **more)
dump('models/block/blaze_combinerator.json', machine(False)); dump('models/block/blaze_combinerator_lit.json', machine(True))
dump('blockstates/blaze_combinerator.json', {"variants": {f"facing={way},lit={lit}": dict({"model": "the_brine:block/blaze_combinerator" + ('_lit' if lit == 'true' else '')}, **turned_) for way, turned_ in WAYS.items() for lit in ('false', 'true')}})
dump('models/item/blaze_combinerator.json', machine(False, display=dict(DISPLAY, gui=dict(DISPLAY["gui"], scale=[.625] * 3))))
