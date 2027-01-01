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
sheet.save(B + 'caged_network_pipe.png', optimize=True)
def cage(y1, y2):
    """Four walls from one height to another, seen from both sides."""
    h = y2 - y1; out, back = u(0, 0, 8, h), u(9, 0, 8, h)
    return [box([4, y1, 4], [12, y2, 4], north=out, south=back), box([4, y1, 12], [12, y2, 12], south=out, north=back), box([4, y1, 4], [4, y2, 12], west=out, east=back), box([12, y1, 4], [12, y2, 12], east=out, west=back)]
model('caged_network_pipe/core', [box([6, 6, 6], [10, 10, 10], up=u(23, 0, 4, 4), down=u(23, 0, 4, 4), **around(u(23, 0, 4, 4)))], "the_brine:block/caged_network_pipe")
model('caged_network_pipe/wall', [box([4, 12, 4], [12, 12, 12], up=u(0, 0, 8, 8), down=u(9, 0, 8, 8))], "the_brine:block/caged_network_pipe")
model('caged_network_pipe/arm', cage(12, 16) + [box([6, 10, 6], [10, 16, 10], **around(u(18, 0, 4, 6)))], "the_brine:block/caged_network_pipe")
END = [box([6, 10, 6], [10, 12, 10], **around(u(18, 0, 4, 2))),
       box([5, 12, 5], [11, 13, 11], down=u(13, 19, 6, 6), **around(u(0, 10, 6, 1))),
       box([4, 13, 4], [12, 14, 12], down=u(13, 19, 8, 8), **around(u(8, 10, 8, 1))),
       box([3, 14, 3], [13, 16, 13], up=u(0, 18, 10, 10), down=u(12, 18, 10, 10), **around(u(0, 14, 10, 2)))]
model('caged_network_pipe/end', END, "the_brine:block/caged_network_pipe")
parts = [{"apply": {"model": "the_brine:block/caged_network_pipe/core"}}]
for way, turned in WAYS.items():
    for value, name in (('none', 'wall'), ('pipe', 'arm'), ('end', 'end')): parts.append({"when": {way: value}, "apply": dict({"model": f"the_brine:block/caged_network_pipe/{name}"}, **turned)})
dump('blockstates/caged_network_pipe.json', {"multipart": parts})

# In somebody's hand: upright, with an end at the top and one at the bottom.
def flip(e):
    f = dict(e, **{"from": [e["from"][0], 16 - e["to"][1], e["from"][2]], "to": [e["to"][0], 16 - e["from"][1], e["to"][2]]}); faces = dict(e["faces"])
    f["faces"] = {{'up': 'down', 'down': 'up'}.get(d, d): dict(v, uv=[v["uv"][0], v["uv"][3], v["uv"][2], v["uv"][1]] if d in SIDES else v["uv"]) for d, v in faces.items()}
    return f
DISPLAY = json.load(open(A + '/models/item/blaze_prism.json'))["display"]
DISPLAY = dict(DISPLAY, gui={"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.72] * 3})
def item(name, elements, texture, scale=.72): dump(f'models/item/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "the_brine:block/blaze_prism_dust", "all": texture}, "elements": elements, "display": dict(DISPLAY, gui=dict(DISPLAY["gui"], scale=[scale] * 3))})
item('caged_network_pipe', cage(4, 12) + [box([6, 4, 6], [10, 12, 10], **around(u(18, 0, 4, 8)))] + END + [flip(e) for e in END], "the_brine:block/caged_network_pipe", .8)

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

# The combinerator. A case of steel on a foot with brass rails, a dark mouth with a ring of brass on each side for a pipe, and a large brass pipe on top.
new()
plates(0, 0, 12, 11); dots(0, 0, ((1, 1), (10, 1), (1, 9), (10, 9)), 'c')
plates(0, 12, 12, 12)
plates(13, 12, 14, 14, 5, 2); dots(13, 12, ((1, 1), (12, 1), (1, 12), (12, 12)), 'd')
rows(13, 27, ["eddddccccccbbb", "baaaaaaaaaaaaa"])
# A mouth from the front, ten wide, and the edge of its ring.
rows(28, 0, ["eeeddddddc", "edccccccbb", "dc......bb", "dc......bb", "dc......bb", "dc......bb", "dc......bb", "dc......ba", "dbbbbbbbaa", "cbbbbaaaaa"])
rows(28, 11, ["dddccccbbb", "baaaaaaaaa"]); rows(28, 14, ["db", "da", "ca", "ca", "ca", "ca", "ba", "ba", "ba", "ba"])
# The pipe: its neck, its wrap, and what one sees from above.
rows(40, 0, ["eddccbba", "dccbbbaa"]); rows(40, 3, ["eeddddcccb", "dccccccbbb", "cbbbbbbbaa"])
rows(40, 8, ["eeeddddddc", "edccccccbb", "dc......bb", "dc......bb", "dc......bb", "dc......bb", "dc......bb", "dc......ba", "dbbbbbbbaa", "cbbbbaaaaa"])
for x in (40, 46):
    for y in range(4):
        for i in range(6): sheet.putpixel((x + i, 20 + y), STEEL[1 if y < 2 else 0] + (255,))
sheet.save(B + 'blaze_combinerator.png', optimize=True)
SHADE = u(40, 20, 6, 2)
def mouth(side):
    """A ring that stands out from the case on this side, and what is behind it."""
    def put(a, b, **faces):
        # Written down for the north side.
        (x1, y1, z1), (x2, y2, z2) = a, b; turns = SIDES.index(side)
        for _ in range(turns): x1, z1, x2, z2 = 16 - z2, x1, 16 - z1, x2
        return box([x1, y1, z1], [x2, y2, z2], **{d if d in ('up', 'down') else SIDES[(SIDES.index(d) + turns) % 4]: uv for d, uv in faces.items()})
    edge = u(28, 11, 10, 2)
    return [put([3, 3, 0], [13, 13, 2], north=u(28, 0, 10, 10), up=edge, down=edge, east=u(28, 14, 2, 10), west=u(28, 14, 2, 10)),
            put([5, 5, .01], [11, 5, 2], up=SHADE), put([5, 11, .01], [11, 11, 2], down=SHADE), put([5, 5, .01], [5, 11, 2], east=SHADE), put([11, 5, .01], [11, 11, 2], west=SHADE)]
def coals(side, texture, **more):
    a, b = {'north': ([5, 5, 1.9], [11, 11, 1.9]), 'south': ([5, 5, 14.1], [11, 11, 14.1]), 'west': ([1.9, 5, 5], [1.9, 11, 11]), 'east': ([14.1, 5, 5], [14.1, 11, 11])}[side]
    return {"from": a, "to": b, "faces": {side: dict({"uv": [0, 0, 6, 6], "texture": texture}, **more)}}
def body(lit):
    embers = (lambda e: dict(e, shade=False, neoforge_data={"block_light": 15, "sky_light": 15})) if lit else (lambda e: e)
    more = dict(tintindex=0) if lit else {}; texture = '#embers' if lit else '#ash'
    out = [box([1, 0, 1], [15, 2, 15], up=u(13, 12, 14, 14), down=u(13, 12, 14, 14), **around(u(13, 27, 14, 2))),
           box([2, 2, 2], [14, 13, 14], up=u(0, 12, 12, 12), **around(u(0, 0, 12, 11))),
           box([4, 13, 4], [12, 14, 12], **around(u(40, 0, 8, 1))),
           box([3, 14, 3], [13, 16, 13], up=u(40, 8, 10, 10), down=u(13, 12, 10, 10), **around(u(40, 3, 10, 2))),
           box([5, 13, 5], [11, 16, 5], south=SHADE), box([5, 13, 11], [11, 16, 11], north=SHADE), box([5, 13, 5], [5, 16, 11], east=SHADE), box([11, 13, 5], [11, 16, 11], west=SHADE),
           embers({"from": [5, 13.1, 5], "to": [11, 13.1, 11], "faces": {"up": dict({"uv": [0, 0, 6, 6], "texture": texture}, **more)}})]
    for side in SIDES: out += mouth(side) + [embers(coals(side, texture, **more))]
    return out
def machine(name, elements): dump(f'models/block/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": dict({"particle": "the_brine:block/blaze_prism_dust", "all": "the_brine:block/blaze_combinerator"}, **MORE), "elements": elements})
machine('blaze_combinerator', body(False)); machine('blaze_combinerator_lit', body(True))
dump('blockstates/blaze_combinerator.json', {"variants": {f"facing={way},lit={lit}": dict({"model": "the_brine:block/blaze_combinerator" + ('_lit' if lit == 'true' else '')}, **turned) for way, turned in WAYS.items() for lit in ('false', 'true')}})
item('blaze_combinerator', body(False), "the_brine:block/blaze_combinerator", .625)
held = json.load(open(A + '/models/item/blaze_combinerator.json')); held["textures"].update(MORE); dump('models/item/blaze_combinerator.json', held)
