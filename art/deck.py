"""Draws the Sparkling Foolglass, the Flickering Helm, the Bubble Pylon and the Bubble Core, and writes their models: python art/deck.py

What moves is not in here: the rods, whoever is in there, and the water.
"""
import json
import os
import random

from PIL import Image

A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine'); B = A + '/textures/block/'
# The color of a spawner, as for the cage of a pylon.
STEEL = [(22, 19, 32), (28, 32, 46), (32, 46, 61), (42, 63, 80), (58, 85, 103), (86, 118, 135), (134, 164, 176)]
BRASS = {'a': (92, 58, 28), 'b': (139, 94, 42), 'c': (184, 134, 58), 'd': (222, 178, 86), 'e': (247, 219, 140)}
GLASS = {'g': (240, 252, 255), 'h': (206, 234, 240), 'i': (168, 206, 218)}
SIDES = ('north', 'east', 'south', 'west')
WAYS = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "east": {"x": 90, "y": 90}, "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270}}


class Sheet:
    """64 by 64 pixels, with a letter for each color."""
    def __init__(self, seed): self.img, self.rnd, self.colors = Image.new('RGBA', (64, 64)), random.Random(seed), {**BRASS, **GLASS}
    def put(self, x, y, c, a=255): self.img.putpixel((x, y), tuple(c) + (a,))
    def rows(self, x0, y0, text, dark=0):
        for y, row in enumerate(text):
            for x, c in enumerate(row):
                if c in self.colors: self.put(x0 + x, y0 + y, self.colors[c] if not dark else tuple(int(v * .6) for v in self.colors[c]))
                elif c != '.': self.put(x0 + x, y0 + y, STEEL[max(0, int(c) - dark)])
    def worn(self, x0, y0, w, h, light=3, base=2, deep=1):
        for y in range(h):
            for x in range(w):
                r = self.rnd.random(); self.put(x0 + x, y0 + y, STEEL[light if r < .13 else deep if r > .86 else base])
    def save(self, name): self.img.save(B + name + '.png', optimize=True)


def dump(path, o):
    os.makedirs(os.path.dirname(A + '/' + path), exist_ok=True); open(A + '/' + path, 'w', newline='').write(json.dumps(o, indent=2) + '\n')
def u(x, y, w, h): return [x / 4, y / 4, (x + w) / 4, (y + h) / 4]
def box(a, b, texture, **faces): return {"from": a, "to": b, "faces": {d: {"uv": uv, "texture": texture} for d, uv in faces.items() if uv}}
def around(uv): return {d: uv for d in SIDES}
def model(name, elements, texture, **more): dump(f'models/block/{name}.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False, "textures": {"particle": "the_brine:block/blaze_prism_dust", "all": texture, **more}, "elements": elements})
def lattice(a, b, out, inner, top=None, under=None):
    """A box that one can see through: each side from outside, and from inside."""
    (x1, y1, z1), (x2, y2, z2) = a, b
    all_ = [box([x1, y1, z1], [x2, y2, z1], '#all', north=out, south=inner), box([x1, y1, z2], [x2, y2, z2], '#all', south=out, north=inner),
            box([x1, y1, z1], [x1, y2, z2], '#all', west=out, east=inner), box([x2, y1, z1], [x2, y2, z2], '#all', east=out, west=inner)]
    if top: all_.append(box([x1, y2, z1], [x2, y2, z2], '#all', up=top, down=inner if under is None else under))
    return all_
def blockstate(name, extra=()):
    dump(f'blockstates/{name}.json', {"variants": {f"facing={way}": dict({"model": f"the_brine:block/{name}"}, **turned) for way, turned in WAYS.items()}})
pylon = json.load(open(A + '/models/item/blaze_pylon.json'))
def item(name): dump(f'models/item/{name}.json', {"parent": "minecraft:builtin/entity", "gui_light": "side", "textures": {"particle": "the_brine:block/blaze_prism_dust"}, "display": pylon["display"]})


# The Sparkling Foolglass: a jar with a cap and a foot of steel.
# With a soul sparkling in it, its glass is a bit blue, and so is the brass on its cap.
SOUL = {'b': (21, 92, 122), 'c': (37, 148, 190), 'd': (110, 220, 240), 'g': (214, 250, 255), 'h': (150, 222, 240), 'i': (96, 178, 208)}
for name, tint in (('sparkling_foolglass', {}), ('soul_sparkling_foolglass', SOUL)):
    s = Sheet(11); s.colors.update(tint)
    # Its foot, 11 by 4, and from below, 11 by 11, with a dark field for what it is set to.
    s.rows(0, 0, ["65555555554", "43333333333", "42322232223", "32222122222"])
    s.worn(0, 8, 11, 11)
    for i in range(11): s.put(i, 8, STEEL[4]); s.put(0, 8 + i, STEEL[4]); s.put(i, 18, STEEL[1]); s.put(10, 8 + i, STEEL[1])
    s.rows(2, 10, ["4444443", "4000002", "4011112", "4011112", "4011112", "4011112", "3222221"])
    s.worn(12, 8, 11, 11)
    for i in range(11): s.put(12 + i, 8, STEEL[5]); s.put(12, 8 + i, STEEL[5]); s.put(12 + i, 18, STEEL[3]); s.put(22, 8 + i, STEEL[3])
    # The glass, 10 by 9: only its edges and two glints.
    PANE = ["hgggggghhi", "g.......hi", "g..g.....i", "g.g......i", "gg.....g.i", "g.....g..h", "g....g...h", "i........h", "ihhhhhhhhi"]
    s.rows(24, 0, PANE); s.rows(35, 0, PANE, 1)
    s.rows(24, 10, ["hggggggghh", "g........h", "g........h", "g........h", "g........h", "g........h", "g........h", "h........i", "h........i", "hhhhhhhiii"])
    # The cap, 8 by 3 with grooves to hold on to, and from above.
    s.rows(0, 21, ["65555554", "42424242", "32323231"])
    s.rows(0, 25, ["65555554", "54444443", "54333342", "543ddc42", "543dcb42", "54322242", "54444443", "43333332"])
    s.save(name)
FOOT, CAP = u(0, 0, 11, 4), u(0, 21, 8, 3)
glass = [box([2.5, 0, 2.5], [13.5, 4, 13.5], '#all', up=u(12, 8, 11, 11), down=u(0, 8, 11, 11), **around(FOOT))]
glass += lattice([3, 4, 3], [13, 13, 13], u(24, 0, 10, 9), u(35, 0, 10, 9), u(24, 10, 10, 10), u(24, 10, 10, 10))
glass.append(box([4, 13, 4], [12, 16, 12], '#all', up=u(0, 25, 8, 8), down=u(0, 25, 8, 8), **around(CAP)))
for name in ('sparkling_foolglass', 'soul_sparkling_foolglass'): model(name, glass, f"the_brine:block/{name}")
dump('blockstates/sparkling_foolglass.json', {"variants": {f"facing={way},soul={soul}": dict({"model": f"the_brine:block/{name}"}, **turned) for soul, name in (('false', 'sparkling_foolglass'), ('true', 'soul_sparkling_foolglass')) for way, turned in WAYS.items()}})
item('sparkling_foolglass')

# The Flickering Helm. Its slab from above, 16 by 16: filigree around the place where the cage sits.
s = Sheet(12)
s.worn(0, 0, 16, 16)
CORNER = ["65555555",
          "5dcccc3c",
          "5c.b..c3",
          "5cb.....",
          "5c......",
          "5c......",
          "53c.....",
          "5c3....."]
for y in range(8):
    for x in range(8):
        c = CORNER[y][x]
        if c == '.': continue
        for flip_x in (0, 1):
            for flip_y in (0, 1):
                # The light comes from the upper left.
                shade = flip_x + flip_y
                p = 'abcde'[max(0, 'abcde'.index(c) - shade)] if c in BRASS else str(max(2, int(c) - shade))
                s.rows(15 - x if flip_x else x, 15 - y if flip_y else y, [p])
s.worn(16, 0, 16, 16)
for i in range(16): s.put(16 + i, 0, STEEL[3]); s.put(16, i, STEEL[3]); s.put(16 + i, 15, STEEL[1]); s.put(31, i, STEEL[1])
# Its sides, 16 by 4: two scrolls that meet in the middle, below a rail.
s.rows(0, 17, ["6555555555555554", "3cdc33c33cdc33c3", "c3223cb3c3223cb2", "2111211112111121"])
# The cage, 10 by 10, from outside, from inside, and from above.
CAGE = ["6555555554", "5..4..4..3", "5..4..4..3", "5444444443", "5..4..4..3", "5..4..4..3", "5444444433", "5..4..3..3", "5..4..3..3", "4333333332"]
s.rows(0, 24, CAGE); s.rows(11, 24, CAGE, 2)
s.rows(22, 24, ["6555555554", "5.4....4.3", "544....433", "5........3", "5...dc...3", "5...cb...3", "5........3", "544....433", "5.4....4.3", "4333333332"])
s.save('flickering_helm')
model('flickering_helm', [box([0, 0, 0], [16, 4, 16], '#all', up=u(0, 0, 16, 16), down=u(16, 0, 16, 16), **around(u(0, 17, 16, 4)))], "the_brine:block/flickering_helm")
model('flickering_helm_cage', lattice([3, 4, 3], [13, 14, 13], u(0, 24, 10, 10), u(11, 24, 10, 10), u(22, 24, 10, 10), u(22, 24, 10, 10)) + [box([3, 4.01, 3], [13, 4.01, 13], '#all', up=u(22, 24, 10, 10), down=u(22, 24, 10, 10))], "the_brine:block/flickering_helm")
# One link of the chain that the cage hangs on, if it is upside down.
model('flickering_helm_chain', [dict(box([6.5, 0, 8], [9.5, 4, 8], '#chain', north=[0, 0, 3, 4], south=[0, 0, 3, 4]), rotation={"origin": [8, 8, 8], "axis": "y", "angle": 45}),
                                dict(box([8, 0, 6.5], [8, 4, 9.5], '#chain', west=[3, 0, 6, 4], east=[3, 0, 6, 4]), rotation={"origin": [8, 8, 8], "axis": "y", "angle": 45})], "the_brine:block/flickering_helm", chain="minecraft:block/chain")
blockstate('flickering_helm'); item('flickering_helm')

# A rod of a brine, as it is on the mob itself, 2 by 8 by 2.
brine = Image.open(A + '/textures/entity/brine.png').convert('RGBA')
s = Sheet(13)
s.img.paste(brine.crop((0, 16, 8, 26)), (0, 0))
# The drop of the sea: 6 by 6, light in its middle, with ripples.
SEA = [(16, 44, 120), (24, 78, 168), (34, 122, 206), (52, 168, 232), (110, 214, 246), (204, 246, 255)]
DROP = ["112211", "123321", "134432", "234543", "123432", "112321"]
for y, row in enumerate(DROP):
    for x, c in enumerate(row): s.put(16 + x, y, SEA[int(c)])
s.save('bubble_pylon')
def rod(x, y, z): return box([x - 1, y, z - 1], [x + 1, y + 8, z + 1], '#all', west=u(0, 2, 2, 8), north=u(2, 2, 2, 8), east=u(4, 2, 2, 8), south=u(6, 2, 2, 8), up=u(2, 0, 2, 2), down=u(4, 0, 2, 2))
model('brine_rod', [rod(0, -4, 0)], "the_brine:block/bubble_pylon")
model('bubble_pylon_heart', [box([-3, -3, -3], [3, 3, 3], '#all', up=u(16, 0, 6, 6), down=u(16, 0, 6, 6), **around(u(16, 0, 6, 6)))], "the_brine:block/bubble_pylon")
dump('models/block/bubble_pylon.json', {"textures": {"particle": "minecraft:block/blue_ice"}})
dump('blockstates/bubble_pylon.json', {"variants": {"": {"model": "the_brine:block/bubble_pylon"}}}); item('bubble_pylon')

# The Bubble Core: a cage of steel with corners like the rods of a brine, and copper knobs in the middle of each edge.
s = Sheet(14)
SCALE = [(24, 6, 82), (34, 1, 109), (0, 62, 79), (38, 105, 199), (0, 175, 233), (0, 196, 252), (71, 255, 197)]
KNOB = [(96, 42, 28), (150, 72, 42), (202, 108, 62), (240, 160, 100)]
for side in (0, 17):
    d = .55 if side else 1
    def dot(x, y, c): s.put(side + x, y, tuple(int(v * d) for v in c))
    for i in range(16):
        for k in (0, 1, 14, 15):
            c = STEEL[(4, 2, 2, 1)[(0, 1, 14, 15).index(k)]]
            dot(i, k, c); dot(k, i, c)
    for i in range(2, 14):
        for k in (5, 10): dot(k, i, STEEL[3 if i % 5 else 4]); dot(i, k, STEEL[2 if i % 5 else 4])
    for cx in (0, 11):
        for cy in (0, 11):
            for x in range(5):
                for y in range(5):
                    if (x if cx == 0 else 4 - x) + (y if cy == 0 else 4 - y) > 6: continue
                    r = s.rnd.random(); lit = 1 if x + y < 3 else 0
                    dot(cx + x, cy + y, SCALE[min(6, (2 if r < .2 else 3 if r < .5 else 4 if r < .8 else 5 if r < .95 else 6) - (0 if lit else 1) - (1 if x + y > 6 else 0))])
    for i in range(4):
        for k in range(3):
            c = KNOB[max(0, 3 - k - (i > 2))]
            dot(6 + i, k, c); dot(6 + i, 15 - k, KNOB[max(0, k - (i > 2))]); dot(k, 6 + i, c); dot(15 - k, 6 + i, KNOB[max(0, k - (i > 2))])
# The head of a brine, as it is on the mob.
s.img.paste(brine.crop((0, 0, 32, 16)), (0, 24))
s.save('bubble_core')
OUT, IN = u(0, 0, 16, 16), u(17, 0, 16, 16)
core = lattice([0, 0, 0], [16, 16, 16], OUT, IN, OUT, IN) + [box([0, 0, 0], [16, 0, 16], '#all', down=OUT, up=IN)]
model('bubble_core', core, "the_brine:block/bubble_core")
dump('blockstates/bubble_core.json', {"variants": {"": {"model": "the_brine:block/bubble_core"}}}); item('bubble_core')
model('brine_head', [box([-4, -4, -4], [4, 4, 4], '#all', up=u(8, 24, 8, 8), down=u(16, 24, 8, 8), east=u(0, 32, 8, 8), north=u(8, 32, 8, 8), west=u(16, 32, 8, 8), south=u(24, 32, 8, 8))], "the_brine:block/bubble_core")
dump('models/block/enchanted_bubble.json', {"textures": {"particle": "minecraft:block/blue_ice"}})
dump('blockstates/enchanted_bubble.json', {"variants": {"": {"model": "the_brine:block/enchanted_bubble"}}})

# The Seafarer's Wand: a heart of the sea on a brine rod, with the flukes and the ring of an anchor.
WAND = ["....o......111..",
        "...oho....13431.",
        "..ohwho..1356431",
        "...omho..1465431",
        "....oho..1344321",
        "....omho..13321.",
        ".....omhh..111..",
        "......omwm......",
        "......npdmo.....",
        ".....npqodmooo..",
        "....npq..odmmmo.",
        "...npq....oodhmo",
        ".mhpq.......omo.",
        "m..d.........o..",
        "d..o............",
        ".oo............."]
HEART = {'1': (10, 34, 78), '2': (18, 74, 134), '3': (28, 112, 176), '4': (44, 160, 208), '5': (120, 222, 236), '6': (226, 255, 255)}
ROD = {'n': (71, 230, 210), 'p': (0, 175, 233), 'q': (34, 40, 140), 'o': (58, 33, 20), 'd': (112, 68, 34), 'm': (172, 116, 54), 'h': (226, 182, 96), 'w': (252, 226, 150)}
img = Image.new('RGBA', (16, 16))
for y, row in enumerate(WAND):
    for x, c in enumerate(row):
        if c != '.': img.putpixel((x, y), {**HEART, **ROD}[c] + (255,))
img.save(A + '/textures/item/seafarers_wand.png', optimize=True)
dump('models/item/seafarers_wand.json', {"parent": "minecraft:item/handheld", "textures": {"layer0": "the_brine:item/seafarers_wand"}})
