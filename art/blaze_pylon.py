"""Draws the brazier of the Blaze Pylon and the fire in it, and writes its models: python art/blaze_pylon.py

The cage is not in here: its models use the spawner texture of the game.
"""
import json
import math
import os
import random

from PIL import Image

A = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine'); B = A + '/textures/block/'; E = A + '/textures/entity/'
BRASS = [(92, 58, 28), (139, 94, 42), (184, 134, 58), (222, 178, 86), (247, 219, 140)]
IRON = [(24, 24, 29), (36, 36, 43), (50, 50, 59), (66, 66, 77), (88, 88, 101)]
def new(w=16, h=16): return Image.new('RGBA', (w, h))
def save(img, path): img.save(path, optimize=True)
rnd = random.Random(7)

# The plinth from above: a dark plate with worn spots, framed in brass, with a rivet in each corner.
top = new()
for y in range(16):
    for x in range(16):
        d = min(x, y, 15 - x, 15 - y)
        if d == 0: c = BRASS[3] if (x < y or y == 0) and x + y < 15 else BRASS[1] if x + y > 15 else BRASS[2]
        elif d == 1: c = BRASS[1] if x + y < 15 else BRASS[0]
        else: c = IRON[2 if rnd.random() < .72 else 1 if rnd.random() < .6 else 3]
        top.putpixel((x, y), c + (255,))
for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
    for dx, dy, c in ((0, 0, BRASS[4]), (1, 0, BRASS[3]), (0, 1, BRASS[2]), (1, 1, BRASS[0])): top.putpixel((x + dx, y + dy), c + (255,))
save(top, B + 'blaze_pylon_top.png')
bottom = new()
for y in range(16):
    for x in range(16):
        d = min(x, y, 15 - x, 15 - y); bottom.putpixel((x, y), (IRON[0] if d == 0 else IRON[3] if d == 1 and (x < y) else IRON[1 if rnd.random() < .6 else 2]) + (255,))
# In the middle of it, the mouth of the pipe that its molten metal comes through, as wide as those of others: a flange with four bolts, a ring of brass, and a hole that one sees the lower wall of.
MOUTH = [".33333333.",
         "3e222222e2",
         "32dddddc21",
         "32d____b21",
         "32d_..xb21",
         "32d_.xxb21",
         "32c_xxyb21",
         "32cbbbba21",
         "3e222222e1",
         ".22111111."]
SHADES = {'a': BRASS[0], 'b': BRASS[1], 'c': BRASS[2], 'd': BRASS[3], 'e': BRASS[3], '_': (5, 5, 8), '.': (9, 9, 13), 'x': (17, 16, 21), 'y': IRON[0]}
for y, row in enumerate(MOUTH):
    for x, c in enumerate(row):
        if c != '.' or 2 < x < 7 and 2 < y < 7: bottom.putpixel((3 + x, 3 + y), (SHADES[c] if c in SHADES else IRON[int(c) + 1]) + (255,))
save(bottom, B + 'blaze_pylon_bottom.png')

# All the rest on one picture. Rows 0 to 2: the side of the plinth, and the hinges on the right. From row 4: posts (0 to 1) and their caps (3 to 5). From row 8 on the right: filigree. Lower left: coals. To the right of them: the plaque.
parts = new(32, 32)
def put(x, y, c, a=255): parts.putpixel((x, y), c + (a,))
for x in range(16):
    put(x, 0, BRASS[4] if x in (3, 4, 11) else BRASS[3] if x % 5 else BRASS[2]); put(x, 1, BRASS[0] if x in (3, 4, 11) else IRON[3] if x % 4 == 1 else IRON[2]); put(x, 2, IRON[1] if x % 6 else IRON[0])
for y in range(6):
    put(0, 4 + y, BRASS[3] if y % 3 != 1 else BRASS[4]); put(1, 4 + y, BRASS[1] if y % 3 != 1 else BRASS[0])
for y in range(3):
    for x in range(3): put(3 + x, 4 + y, BRASS[4] if x + y == 0 else BRASS[3] if x + y < 3 else BRASS[1])
for x in range(16): put(16 + x, 0, BRASS[1] if x % 4 == 0 else BRASS[2] if x % 4 == 1 else BRASS[3]); put(16 + x, 1, BRASS[0] if x % 4 in (0, 3) else BRASS[1])
# The filigree: two scrolls that meet at a drop in the middle, between a rail above and one below. 8 wide, 6 high, with its shadow side one row darker.
SCROLLS = ["44334433",
           "3.1..1.3",
           ".322223.",
           "3..43..3",
           "23.33.32",
           "33222233"]
for y, row in enumerate(SCROLLS):
    for x, c in enumerate(row):
        if c != '.': put(16 + x, 8 + y, BRASS[int(c)])
        if c != '.': put(24 + x, 8 + y, BRASS[max(0, int(c) - 2)])
for y in range(10):
    for x in range(10):
        r = rnd.random(); put(x, 16 + y, (22, 18, 18) if r < .35 else (38, 31, 29) if r < .75 else (56, 46, 42))
# The plaque: a brass frame, bright at the top, around a dark field that its settings show up on. Below it, its edge.
PLAQUE = ["34444443",
          "3......2",
          "3......2",
          "3......1",
          "2......1",
          "22111111"]
for y, row in enumerate(PLAQUE):
    for x, c in enumerate(row):
        put(16 + x, 16 + y, BRASS[int(c)] if c != '.' else IRON[0] if y == 1 or x == 1 else IRON[1] if (x + y) % 5 else IRON[2])
for x in range(8): put(16 + x, 22, BRASS[2 if x % 7 else 3])
save(parts, B + 'blaze_pylon_parts.png')

# The glow in the coals, in shades of its fire, as a mask with cracks between them.
glow = new()
for y in range(10):
    for x in range(10):
        p = parts.getpixel((x, 16 + y))[0]; d = math.hypot(x - 4.5, y - 4.5)
        if p < 30: glow.putpixel((x, y), (255, 255, 255, 230 if d < 4 else 150))
        elif d < 4.6 and p < 50: glow.putpixel((x, y), (200, 200, 200, 90))
save(glow, E + 'pylon_embers.png')

# 16 frames of fire: tall flame, its hot part, low flame, its hot part. Each is 10 wide in a column of 16, and 12 high.
FR, H = 16, 12
fire = new(64, H * FR)
def tongues(x, f, tall):
    w = 2 * math.pi / FR; a = f * w
    spikes = ((0.6, 7.2, 0), (3.4, 9.4, 2.1), (6.0, 7.8, 4.0), (8.8, 10.0, 5.3)) if tall else ((1.2, 3.8, 1.0), (4.6, 3.0, 3.1), (8.0, 4.0, 5.0))
    best = 0
    for at, h, ph in spikes:
        top = h + 1.7 * math.sin(a + ph) + .7 * math.sin(3 * a + ph * 2.3) if tall else h + .9 * math.sin(a + ph) + .4 * math.sin(3 * a + ph)
        sway = .6 * math.sin(a * 2 + ph)
        best = max(best, top - abs(x - at - sway) * (2.6 if tall else 1.5))
    return max(best, 1.6 if tall else 1.1)
for f in range(FR):
    for tall in (True, False):
        col = 0 if tall else 32
        for x in range(10):
            h = tongues(x, f, tall)
            for up in range(H):
                left = h - up
                if left <= 0: continue
                y = f * H + H - 1 - up
                fire.putpixel((col + x, y), (255, 255, 255, 235) if left > 1 else (226, 226, 226, 190))
                hot = left - (3.4 if tall else 1.9)
                if hot > 0: fire.putpixel((col + 16 + x, y), (255, 255, 255, 235 if hot > 1 else 170))
        # A spark that has come loose.
        if tall:
            for n, (x, ph) in enumerate(((2, 0), (7, 8))):
                up = 7 + (f + ph) % FR // 3
                if up < H and up > tongues(x, f, True): fire.putpixel((col + x, f * H + H - 1 - up), (255, 255, 255, 200))
save(fire, E + 'pylon_flames.png')

# A ring of fire, cut open: 8 frames of it, each with its hot part below it. 8 pieces of 6 pixels, and 6 high.
JF, JW, JH = 8, 48, 6
jets = new(JW, JH * 2 * JF)
for f in range(JF):
    for x in range(JW):
        a, w = x / JW * 2 * math.pi, f / JF * 2 * math.pi
        # Many small tongues that lick along it, and it closes at both ends.
        tall = 3.6 + 1.4 * math.sin(9 * a + w) + 1.1 * math.sin(14 * a - w + 1.3) + .5 * math.sin(5 * a + 2 * w)
        for up in range(JH):
            left = tall - up
            if left <= 0: continue
            y = f * 2 * JH + JH - 1 - up
            # It is torn off below, where only every other pixel is left.
            if up == 0 and (x + f) % 2 or up == 1 and (x + f) % 4 == 0: continue
            jets.putpixel((x, y), (255, 255, 255, 235 if left > 1 else 150))
            hot = left - 1.6
            if hot > 0 and 0 < up < 4: jets.putpixel((x, y + JH), (255, 255, 255, 235 if hot > .8 else 150))
save(jets, E + 'pylon_jets.png')

# Its eyes while there is molten metal below it, in the place where all blazes have theirs, and the shine around them.
eyes, glare = new(64, 32), new(64, 32)
for x in (9, 10, 13, 14): eyes.putpixel((x, 11), (255, 255, 255, 255))
for y in range(8, 16):
    for x in range(8, 16):
        d = min(math.hypot(x - e, (y - 11) * 1.15) for e in (9, 10, 13, 14))
        v = int(62 * max(0, 1 - d / 2.3)) if d else 0
        if v: glare.putpixel((x, y), (v, v, v, 255))
save(eyes, E + 'pylon_eyes.png'); save(glare, E + 'pylon_glare.png')

# What its plaque shows: a skull if it only goes for monsters, a crosshair if it goes for everything, and rods that whirl if that of lead never stops.
SKULL = ["................", "................", "....333333......", "...34444443.....", "..3444444443....", "..3444444443....", "..3411441143....", "..3411441143....", "..3444114443....", "...34444443.....", "....343434......", "....323232......", "................", "................", "................", "................"]
SKULL = ['.' + r[:15] for r in SKULL]
CROSS = ["................", ".......44.......", ".......43.......", ".....444443.....", "....43....33....", "...43......32...", "...4...44...2...", ".444..4433..332.", ".433..4332..222.", "...3...32...2...", "...33......22...", "....33....22....", ".....332222.....", ".......32.......", ".......22.......", "................"]
WHIRL = ["................", "......344.......", "....33.44.......", "...3...44...3...", ".......44....2..", ".......43....2..", "..............2.", ".44444.33.33222.", ".44443.33.32222.", ".3..............", "..3....33.......", "..3....32.......", "...3...22...2...", ".......22.22....", ".......222......", "................"]
GREY = {'1': (40, 40, 44), '2': (176, 176, 182), '3': (212, 212, 216), '4': (255, 255, 255)}
os.makedirs(A + '/textures/gui', exist_ok=True)
for name, rows in (('hostile', SKULL), ('all', CROSS), ('always', WHIRL)):
    icon = new()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': icon.putpixel((x, y), GREY[c] + (255,))
    save(icon, A + f'/textures/gui/targets_{name}.png')

# Models
def dump(path, o): open(A + '/' + path, 'w', newline='').write(json.dumps(o, indent=2) + '\n')
u = lambda x1, y1, x2, y2: [x1 / 2, y1 / 2, x2 / 2, y2 / 2]
def box(a, b, sides, **own):
    faces = {}
    for d in ('north', 'east', 'south', 'west', 'up', 'down'):
        uv = own.get(d, sides)
        if uv: faces[d] = {"uv": uv, "texture": "#parts"}
    return {"from": a, "to": b, "faces": faces}
els = [{"from": [0, 0, 0], "to": [16, 3, 16], "faces": dict(
    {d: {"uv": u(0, 0, 16, 3), "texture": "#parts", "cullface": d} for d in ('north', 'east', 'south', 'west')},
    up={"uv": [0, 0, 16, 16], "texture": "#top"}, down={"uv": [0, 0, 16, 16], "texture": "#bottom", "cullface": "down"})}]
for x in (2, 12):
    for z in (2, 12):
        els.append(box([x, 3, z], [x + 2, 9, z + 2], u(0, 4, 2, 10), up=None, down=None))
        els.append(box([x - .5, 9, z - .5], [x + 2.5, 10, z + 2.5], u(3, 4, 6, 5), up=u(3, 4, 6, 7), down=u(3, 6, 6, 7)))
# Hinges on both sides, that the cage turns around.
for x in (0, 15):
    for z in (3, 11): els.append(box([x, 3, z], [x + 1, 4, z + 2], u(16, 0, 18, 1)))
# Walls of filigree, seen from both sides, with a rail along the top.
W, I = u(16, 8, 24, 14), u(24, 8, 32, 14)
els.append(box([4, 3, 3], [12, 9, 3], None, north=W, south=I)); els.append(box([4, 3, 13], [12, 9, 13], None, south=W, north=I))
els.append(box([3, 3, 4], [3, 9, 12], None, west=W, east=I)); els.append(box([13, 3, 4], [13, 9, 12], None, east=W, west=I))
# A plaque in the front and one in the back, just outside of the cage.
for z, side in ((-1, 'north'), (16, 'south')):
    edge = u(16, 22, 24, 23)
    els.append(box([4, 0, z], [12, 6, z + 1], None, **{side: u(16, 16, 24, 22)}, up=edge, down=edge, west=u(16, 16, 17, 22), east=u(23, 16, 24, 22)))
# Coals, whose sides are behind the lower rail.
els.append(box([3, 3, 3], [13, 4, 13], None, up=u(0, 16, 10, 26)))
dump('models/block/blaze_pylon.json', {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {"particle": "the_brine:block/blaze_pylon_top", "top": "the_brine:block/blaze_pylon_top", "bottom": "the_brine:block/blaze_pylon_bottom", "parts": "the_brine:block/blaze_pylon_parts"}, "elements": els})
def plane(a, b, *sides): return {"from": a, "to": b, "faces": {d: {"texture": "#cage"} for d in sides}}
for name, x1, x2, out in (('left', 0, 8, 0), ('right', 8, 16, 16)):
    dump(f'models/block/blaze_pylon_cage_{name}.json', {"ambientocclusion": False, "render_type": "minecraft:cutout", "textures": {"particle": "minecraft:block/spawner", "cage": "minecraft:block/spawner"}, "elements": [
        plane([x1, 3, 0], [x2, 16, 0], 'north', 'south'), plane([x1, 3, 16], [x2, 16, 16], 'north', 'south'),
        plane([out, 3, 0], [out, 16, 16], 'west', 'east'), plane([x1, 16, 0], [x2, 16, 16], 'up', 'down')]})
dump('blockstates/blaze_pylon.json', {"variants": {f"facing={d}": dict({"model": "the_brine:block/blaze_pylon"}, **({"y": y} if y else {})) for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
dump('models/item/blaze_pylon.json', {"parent": "minecraft:builtin/entity", "gui_light": "side", "textures": {"particle": "the_brine:block/blaze_pylon_top"}, "display": {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.625] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [.25] * 3},
    "head": {"rotation": [0, 180, 0], "translation": [0, 14, 0], "scale": [1] * 3},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [.5] * 3},
    "thirdperson_righthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [.375] * 3},
    "thirdperson_lefthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [.375] * 3},
    "firstperson_righthand": {"rotation": [0, 205, 0], "translation": [0, 0, 0], "scale": [.4] * 3},
    "firstperson_lefthand": {"rotation": [0, 155, 0], "translation": [0, 0, 0], "scale": [.4] * 3}}})
