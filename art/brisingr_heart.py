"""Draws the Brisingr Heart: python art/brisingr_heart.py [preview]

Three layers that the item tints: its dark parts, its flesh, and the fire in its vessels. Each has 32 frames of one tick, drawn anew from soft shapes. With a path, there is also a picture
of all frames (.png) and an animation in the colors of every metal (.gif).
"""
import math
import os
import re
import sys

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..')
OUT = os.path.join(ROOT, 'src/main/resources/assets/the_brine/textures/item')
N, F = 16, 32
TURN = 2 * math.pi / F
# When it beats, and how hard: twice in a row, then it rests.
BEATS = [(4, 1.0), (12, .62)]

def beat(t):
    """How far it has swollen, how far its tip swings, and how much of the pulse is in the vessels."""
    swell = swing = 0
    for start, power in BEATS:
        for turn in (-F, 0, F):
            dt = t + turn - start
            if dt < -2.5: continue
            # It draws in first, then it jumps, and comes to rest like something soft.
            swell += power * (-.8 * math.sin((dt + 2.5) / 2.5 * math.pi) if dt < 0 else 1.3 * math.exp(-dt / 3.4) * math.cos(dt * .6) * min(1, .6 + dt * .4))
            if dt >= 0: swing += power * 1.25 * math.exp(-dt / 5.5) * math.sin(dt * .72)
    return swell, swing + .3 * math.sin(TURN * t + 1)

def wave(t, way):
    """The pulse as it runs along the vessels: how bright they are, so many pixels from where it starts."""
    best = 0
    for start, power in BEATS:
        for turn in (0, F):
            dt = t + turn - start - way * .5
            if dt > -1: best = max(best, power * (1 + dt if dt < 0 else math.exp(-dt / 3.5)))
    return best

# The vessels, from dark (0) to light (6): the vein on the left, the arch of the aorta with two branches, and the artery that goes to the right in front of it.
VESSELS = [
    "................",
    ".......3..3.....",
    ".......4..2.....",
    "...4..5443322...",
    "...3.442001321..",
    "...3.43.443320..",
    "...43305432232..",
    "..453305443211..",
    "..34............",
    "..23............",
    "................"]
# Where they are cut open and show the fire in them, and how far the pulse has to go to get there.
CUTS = {(7, 1): 6, (10, 1): 7, (3, 3): 5, (13, 6): 4}

def body(swell, swing):
    """Both chambers: wide above, with the tip below, a little to the right. The tip is what swings."""
    wide, long = 4.45 * (1 + .2 * swell), 8.85 * (1 + .05 * swell); top = 6.1 - .5 * swell
    def at(x, y):
        k = (y - top) / long
        if not -.02 <= k <= 1: return 99, 0, k
        middle = 7.5 + 1.0 * k + swing * k * k * 1.3
        half = wide * (math.sqrt(max(0, 1 - ((.34 - k) / .40) ** 2)) if k < .34 else max(0, 1 - ((k - .34) / .66) ** 2.4) ** .62)
        return abs(x - middle) - half, (x - middle) / max(half, .5), k
    return at

def frame(t):
    swell, swing = beat(t)
    level = [[None] * N for _ in range(N)]; glow = [[0] * N for _ in range(N)]
    for y, row in enumerate(VESSELS):
        # The ends sway along with the tip.
        off = -(swing > .6) + (swing < -.5) if y < 3 else 0
        for x, c in enumerate(row):
            if c == '.': continue
            level[y][x + off] = int(c)
            if (x, y) in CUTS: glow[y][x + off] = .4 + .6 * wave(t, CUTS[x, y])
    at = body(swell, swing); inside = [[at(x + .5, y + .5) for x in range(N)] for y in range(N)]
    # No single pixel at its tip.
    for y in range(N):
        row = [x for x in range(N) if inside[y][x][0] < 0]
        if len(row) == 1: inside[y][row[0]] = (99, 0, 1)
    for y in range(N):
        for x in range(N):
            d, side, k = inside[y][x]
            if d < 0:
                # Round, with the light from the upper left.
                shade = 4.9 - 1.9 * (side + .35) ** 2 * (1 if side > -.35 else 2.6) - 2.4 * max(0, k - .4)
                level[y][x] = max(1, min(5, round(shade)))
                if abs(side + .42) < .24 and abs(k - .24 - side * .1) < .065 or abs(side + .55) < .16 and abs(k - .36) < .065: level[y][x] = 6
                glow[y][x] = 0
                # It comes out from under the vessels.
                if k < .02 + .22 * abs(side - .05): level[y][x] = min(level[y][x], 2)
                elif k < .1: level[y][x] = min(level[y][x], 3)
            elif level[y][x] is not None and d < .7 and .1 < k < .5: level[y][x] = min(level[y][x], 1)
    # The arteries on it: one between the chambers, and a branch to the left. One pixel in each row.
    for line in ([(.50, .14), (.22, .36), (.34, .62), (.16, .90)], [(.06, .44), (-.38, .78)]):
        for y in range(N):
            row = [(x, inside[y][x]) for x in range(N) if inside[y][x][0] < 0]
            if not row: continue
            k = row[0][1][2]; part = [(a, b) for a, b in zip(line, line[1:]) if a[1] <= k <= b[1]]
            if not part: continue
            (s1, k1), (s2, k2) = part[0]; side = s1 + (s2 - s1) * (k - k1) / (k2 - k1)
            x = min(row, key=lambda one: abs(one[1][1] - side))[0]; g = wave(t, 1 + k * 7)
            level[y][x] = 2 if level[y][x] > 2 else 1
            glow[y][x] = max(glow[y][x], g if g > .12 else 0)
    # A dark line all around it.
    shell, fire, core = (Image.new('RGBA', (N, N)) for _ in range(3))
    solid = lambda x, y: 0 <= x < N and 0 <= y < N and level[y][x] is not None
    for y in range(N):
        for x in range(N):
            v = level[y][x]
            if v is None:
                if any(solid(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): shell.putpixel((x, y), (96, 96, 96, 255))
                continue
            shell.putpixel((x, y), (int(255 * (.42, .72, .95, 1, 1, 1, 1)[v]),) * 3 + (255,))
            flesh = (0, 0, .16, .40, .66, .92, 1)[v]; g = round(glow[y][x] * 5) / 5
            if g: flesh = max(flesh, .45 + .55 * g)
            if flesh: fire.putpixel((x, y), (255, 255, 255, int(255 * flesh)))
            hot = max(.42 if v == 6 else 0, (g - .35) * 1.5)
            if hot > 0: core.putpixel((x, y), (255, 255, 255, int(255 * min(1, hot))))
    return shell, fire, core

def tint(img, c):
    r, g, b = c >> 16 & 255, c >> 8 & 255, c & 255; out = img.copy(); px = out.load()
    for y in range(N):
        for x in range(N):
            p = px[x, y]; px[x, y] = (min(255, p[0] * r // 255), min(255, p[1] * g // 255), min(255, p[2] * b // 255), p[3])
    return out

def colors():
    """Dark, flame and core color of an ordinary one and of all metals."""
    java = os.path.join(ROOT, 'src/main/java/io/github/ashrielv/thebrine')
    ordinary = re.search(r'FLAME = 0x(\w+), CORE = 0x(\w+), DARK = 0x(\w+)', open(java + '/pet/Soul.java', encoding='utf-8').read())
    metals = re.findall(r'^    [A-Z]+\("\w+", 0x(\w+), 0x(\w+), 0x(\w+),', open(java + '/metal/Metal.java', encoding='utf-8').read(), re.M)
    return [(int(dark, 16), int(fire, 16), int(core, 16)) for fire, core, dark in [ordinary.groups()] + metals]


if __name__ == '__main__':
    frames = [frame(t) for t in range(F)]
    for i, name in enumerate(('shell', 'flesh', 'fire')):
        strip = Image.new('RGBA', (N, N * F))
        for t in range(F): strip.paste(frames[t][i], (0, t * N))
        strip.save(f'{OUT}/brisingr_heart_{name}.png', optimize=True)
        with open(f'{OUT}/brisingr_heart_{name}.png.mcmeta', 'w', newline='') as file: file.write('{\n  "animation": {\n    "frametime": 1\n  }\n}\n')
    if len(sys.argv) < 2: sys.exit()
    preview = sys.argv[1]
    colors = colors(); Z = 9; cols = 5; rows = -(-len(colors) // cols); cell = N * Z + 14
    pics = []
    for t in range(F):
        sheet = Image.new('RGBA', (cols * cell, rows * cell), (43, 45, 52, 255))
        for i, own in enumerate(colors):
            pic = Image.new('RGBA', (N, N))
            for layer, c in zip(frames[t], own): pic = Image.alpha_composite(pic, tint(layer, c))
            pic = pic.resize((N * Z, N * Z), Image.NEAREST); sheet.alpha_composite(pic, (i % cols * cell + 7, i // cols * cell + 7))
        pics.append(sheet.convert('RGB').quantize(255, method=Image.MEDIANCUT, dither=Image.NONE))
    pics[0].save(preview + '.gif', save_all=True, append_images=pics[1:], duration=50, loop=0)
    still = Image.new('RGBA', (8 * (N * 8 + 6), 4 * (N * 8 + 6)), (43, 45, 52, 255))
    for t in range(F):
        pic = Image.new('RGBA', (N, N))
        for layer, c in zip(frames[t], colors[0]): pic = Image.alpha_composite(pic, tint(layer, c))
        still.alpha_composite(pic.resize((N * 8, N * 8), Image.NEAREST), (t % 8 * (N * 8 + 6), t // 8 * (N * 8 + 6)))
    still.save(preview + '.png')
