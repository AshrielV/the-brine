"""Draws the textures of the metal Flickers and blazes: python art/metal_textures.py (needs Pillow)

Every metal has a ramp from its cooled crust to its hottest glow, taken from the look of the molten metal in Embers, and another one for
when it heats up for an attack. The Flickers are the ones of flicker_textures.py with other embers. The blazes have the shape and the eyes
of vanilla's, but are drawn from scratch.
<metal>_flicker.png, _flicker_glow.png, _flicker_heat.png  like those of the plain Flicker
<metal>_blaze.png, _blaze_heat.png                         always at full brightness, and what is faded in over it
<metal>_blaze_dull.png                                     a rod that is spent or was knocked down
<metal>_glob.png                                           a drop of it
copper_<kind>_patina_1.png to _8.png                       the green that grows on copper under water, drawn on top
copper_<kind>_blank.png                                    its eyes without pupils, for when it lies in pieces
tin_trance.png                                             nothing but the eyes of a tin one, all white
constantan_flicker_blank.png                               the same, for when it has lost its shield
aluminum_blaze_blank.png                                   the same, for when there is no air
bone_blaze.png, _glow.png, _heat.png                       the charred bones of a dead one, the blue embers in them, and all of it when it
                                                           spits fire. Its skull comes from the game, so only its glow is in here
soul_charge.png                                            the fire that it spits, in four frames
forgeling.png, _glow.png, _heat.png                        the cube with an eye that an invar blaze makes, the eye, and all of it while it is new
invar_rune_0.png to _15.png                                the signs that invar Flickers carve. Their shapes are in InvarRune.java
stain_0.png to _3.png                                      what is left of somebody after the beam of a uranium blaze
radiation.png                                              a side of the cube that a uranium Flicker sends out, can be repeated
uranium_blaze_white.png                                    nothing but the head, in white
ronald.png, ronald_bones.png                               what is not crust on the rods of a blaze with that name, in gray
mushroom_smoke.png                                         a lump of the cloud when it blows up
"""
import math
import os
import random
import re

from PIL import Image

import flicker_textures as flicker

OUT = os.path.join(flicker.OUT, 'entity/metal')
PARTICLES = os.path.join(flicker.OUT, 'particle')
rgb = flicker.rgb

RAMPS = {
    'lead': ('1c1524 3d3446 5a4e68 70637e 8f7fa6 b7a3d4 e6d9fc', flicker.CHERRY),
    'platinum': ('12343a 2b666c 4f9aa0 83c9cf aedfea d8f3fa ffffff', '4fa3ab 83c9cf a8e0e8 c9f0f6 e2fafd f4ffff ffffff'.split()),
    'gold': ('4a2408 8a4f12 cc8e27 f9c026 ffe04a fff47d feffd8', 'cc8e27 f9c026 ffd93a ffec5a fff68c fffbc0 ffffee'.split()),
    'iron': ('2c0504 5a0b08 84170d b5260f de4a2a f58452 ffc79a', '6a0608 a00c0c d01a10 f0321a ff5a30 ff9050 ffd090'.split()),
    'dawnstone': ('3a1608 7c360e c2651e ee8d1e f7b75a fbdc9a fff6dc', 'c2651e ee8d1e ffab3c ffc768 ffdf98 fff0c4 ffffee'.split()),
    'silver': ('20272e 434f59 74858f 9fb3bf c3d6e5 e4eff7 ffffff', '74858f 9fb3bf bdd0de d6e6f1 ebf5fb ffffff ffffff'.split()),
    'copper': ('3a160c 7a3418 b8542a e07a44 f09a68 fbc09a ffe9d6', 'b8542a e07a44 f59060 ffad82 ffc9a8 ffe2cf fff4ea'.split()),
    'tin': ('1d1a16 3d3a33 66675f 87918b a5b0aa c4cfc9 e6eee9', '7a7b74 a3aeaa bfcac6 d6e0dc e8f0ec f6fbf8 ffffff'.split()),
    'aluminum': ('26283a 484c60 7c7686 bd8d86 e8a693 f7d0bb fff3e8', 'c97766 dd9585 eba993 f5bca6 fbd3c0 ffe8da fffaf2'.split()),
    'electrum': ('2a2a1c 55533a 8c8750 c8bb62 efe07a fff999 fdffd6', 'c9b65f e0cc66 f4e984 fff48f fffab0 ffffd8 ffffff'.split()),
    'nickel': ('242219 48463a 737059 a8a270 cfcb9a e6e3c0 fbfae6', 'a8a270 b7b783 cdc994 dddaa6 ebecc6 f8f7e0 ffffff'.split()),
    'bronze': ('2a1b0d 543818 82592a ad7c39 cf9c52 e8c27e f8e6bd', 'b0742c cf9140 e6ab57 f4c67a fadca0 fff0cc fffbee'.split()),
    'brass': ('2e240c 5c4a1c 8f7528 c4a236 e3c04e f6df86 fff7d2', 'c4a236 e0bd45 f2d25e fbe184 fff0ad fffad6 ffffee'.split()),
    'constantan': ('2b1512 5a2c22 8c4a3a b96a53 dd917b f3bda9 fff0e6', 'b8583f cc7256 e39278 f3b29a fcd0bd ffe9df fff8f4'.split()),
    'invar': ('1a2425 344648 566e70 7ba09e a0c1c1 c3dbdd f2fffc', '7ba09e 94b7b6 a9c9c9 bcd6d8 d6eaec ecf8f8 ffffff'.split()),
    'mithril': ('2a2f24 454d3c 6e7a61 93a47e b9cf9e dcf5c1 f9fff2', '93a47e b0c49b c3d9ab dcf5c1 ebffd6 f7ffec ffffff'.split()),
    'uranium': ('0d150c 1b2c1a 2d412c 46683f 6fae55 a9ef7c ecffd6', '46683f 5f9a4c 7ecb55 9dee62 c2ff85 e2ffbd ffffff'.split()),
    'zinc': ('1c211b 3b423a 5e6356 868974 a3ab96 b5d1ba e4f7e2', '686c5d 999985 adbfa0 b5d1ba cfe8cf e6f8e2 ffffff'.split()),
}
# What copper looks like when it is exposed, weathered and oxidized, each from the dark parts to the bright ones.
PATINA = ['4a2f22 6b4a38 8a5f49 a87762 ba8277 ce8d83 dca49a'.split(),
          '26382f 3b5446 497164 64a077 6c975c 7ab799 94cba9'.split(),
          '1d352d 2c5046 3b6655 4c9484 4fab90 59b292 7fd6b0'.split()]
# The white of each eye and the pupil next to it.
EYE_PIXELS = {(9, 11): (10, 11), (14, 11): (13, 11)}
STAGES = 8
EYES = {'W': 'ffffff', 'P': '310e0b'}

# The front of a blaze, by hand: from 0 for the crust to 6 for the hottest part.
FRONT = ['65666656',
         '56655665',
         '55566555',
         '4WP45PW4',
         '43344334',
         '32233423',
         '21322132',
         '10211201']
TOP = ['56655665',
       '65666556',
       '56656665',
       '66565666',
       '65666565',
       '56665666',
       '66556656',
       '56656565']
BOTTOM = ['10110201',
          '01211010',
          '11023110',
          '02132201',
          '10223120',
          '01131011',
          '10101201',
          '01210010']


def drips(rng, width, tall):
    """The glow runs down from the top in uneven strands, and cools on the way."""
    grid = [[0] * width for _ in range(8)]
    for x in range(width):
        length = tall[x % len(tall)]
        for y in range(8):
            level = 6 - y * 5.4 / length + rng.choice((-0.7, -0.3, 0, 0, 0.3, 0.6))
            grid[y][x] = max(0, min(6, round(level)))
    # A few bright beads that have not cooled yet.
    for _ in range(width // 8):
        x, y = rng.randrange(width), rng.randrange(5, 7)
        grid[y][x] = min(6, grid[y][x] + 2)
    return [''.join(map(str, row)) for row in grid]


def blaze_sheet():
    rng = random.Random(21)
    sheet = {}

    def put(x0, y0, rows):
        for y, row in enumerate(rows):
            for x, c in enumerate(row): sheet[x0 + x, y0 + y] = c

    put(8, 0, TOP)
    put(16, 0, BOTTOM)
    put(0, 8, drips(rng, 32, (7, 8, 6, 7, 9, 6, 8, 7, 6, 9)))
    put(8, 8, FRONT)
    for rod in range(4):
        x0 = rod * 8
        put(x0 + 2, 16, (['66', '65'], ['56', '66'], ['65', '66'], ['66', '56'])[rod])
        put(x0 + 4, 16, (['10', '01'], ['01', '10'], ['11', '00'], ['00', '11'])[rod])
        put(x0, 18, drips(rng, 8, ((8, 9, 7, 8), (9, 7, 8, 8), (7, 8, 9, 7), (8, 7, 8, 9))[rod]))
    return sheet


def dull(color):
    """Nearly colorless and dark, like metal that has gone cold."""
    r, g, b = rgb(color)[:3]
    gray = r * 0.35 + g * 0.45 + b * 0.2
    return tuple(int((c * 0.12 + gray * 0.88) * 0.42 + 14) for c in (r, g, b)) + (255,)


def save(image, name, folder=OUT):
    os.makedirs(folder, exist_ok=True)
    image.save(os.path.join(folder, name + '.png'))


def draw(metal, ramp, heat):
    # The Flicker: its embers are redrawn, its wood and its eyes stay.
    colors = dict(zip(flicker.EMBER, ramp)) | dict(zip(flicker.CHERRY, heat))
    folder = os.path.join(flicker.OUT, 'entity/flicker')
    for part in ('', '_glow', '_heat'):
        image = Image.open(os.path.join(folder, f'flicker{part}.png')).convert('RGBA')
        table = {rgb(old)[:3]: rgb(new)[:3] for old, new in colors.items()}
        for y in range(image.height):
            for x in range(image.width):
                *color, alpha = image.getpixel((x, y))
                if alpha: image.putpixel((x, y), table.get(tuple(color), tuple(color)) + (alpha,))
        save(image, f'{metal}_flicker{part}')

    normal, hot, cold = (Image.new('RGBA', (64, 32)) for _ in range(3))
    for at, c in SHEET.items():
        if c in EYES:
            normal.putpixel(at, rgb(EYES[c]))
            hot.putpixel(at, rgb('fffaf0' if c == 'W' else EYES[c]))
            cold.putpixel(at, rgb('8a8480' if c == 'W' else '1c0f0d'))
        else:
            level = int(c)
            normal.putpixel(at, rgb(ramp[level]))
            hot.putpixel(at, rgb(heat[min(6, level + 1)]))
            cold.putpixel(at, dull(ramp[level]))
    save(normal, f'{metal}_blaze')
    save(hot, f'{metal}_blaze_heat')
    save(cold, f'{metal}_blaze_dull')
    glob(metal, ramp)


def glob(metal, ramp):
    """A round drop that boils: three frames above each other."""
    rng = random.Random(5)
    image = Image.new('RGBA', (16, 48))
    for frame in range(3):
        bubbles = [(rng.uniform(4, 11), rng.uniform(4, 11), rng.uniform(1.2, 2.6)) for _ in range(4)]
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                edge = 6.9 + 0.5 * math.sin(math.atan2(dy, dx) * 3 + frame * 2.1)
                d = math.hypot(dx, dy)
                if d > edge: continue
                level = 5.2 - (d / edge) ** 2 * 3.6 - (dx + dy) * 0.12
                for bx, by, r in bubbles:
                    away = math.hypot(x - bx, y - by)
                    if away < r: level += 1
                    elif away < r + 1: level -= 0.8
                image.putpixel((x, y + frame * 16), rgb(ramp[max(1, min(6, round(level)))]))
    save(image, f'{metal}_glob')


def patina():
    """It starts in a few spots, spreads from there, and each spot goes from brown to green. The wood and the eyes stay as they are."""
    for kind in ('flicker', 'blaze'):
        source = Image.open(os.path.join(OUT, f'copper_{kind}.png')).convert('RGBA')
        levels = {rgb(color)[:3]: level for level, color in enumerate(RAMPS['copper'][0].split())}
        rng = random.Random(12)
        spots = [(rng.uniform(0, 64), rng.uniform(0, 32)) for _ in range(70)]
        molten = {}
        for y in range(source.height):
            for x in range(source.width):
                *color, alpha = source.getpixel((x, y))
                if alpha and tuple(color) in levels: molten[x, y] = levels[tuple(color)]
        away = {at: min(math.hypot(at[0] - x, at[1] - y) for x, y in spots) + rng.uniform(0, 1.3) for at in molten}
        order = {at: i / len(molten) for i, at in enumerate(sorted(molten, key=away.get))}
        for stage in range(1, STAGES + 1):
            image = Image.new('RGBA', source.size)
            for at, level in molten.items():
                age = (stage / STAGES - order[at] * 0.7) / 0.3
                if age > 0: image.putpixel(at, rgb(PATINA[min(2, int(age * 3))][level]))
            save(image, f'copper_{kind}_patina_{stage}')
        # What lies in the pile: no fire left, and green all over.
        base = Image.open(os.path.join(flicker.OUT, 'entity/flicker/flicker_doused.png')).convert('RGBA') if kind == 'flicker' else source
        pile, blank = Image.alpha_composite(base, image), Image.new('RGBA', source.size)
        for white, pupil in EYE_PIXELS.items():
            for at in white, pupil:
                blank.putpixel(at, base.getpixel(white))
        save(blank, f'copper_{kind}_blank')
        save(Image.alpha_composite(pile, blank), 'oxidized_copper_pile' + ('_blaze' if kind == 'blaze' else ''), os.path.join(flicker.OUT, 'block'))


def faint():
    """A constantan Flicker without a fire looks like any that is out, and there is nobody behind its eyes."""
    base, blank = Image.open(os.path.join(flicker.OUT, 'entity/flicker/flicker_doused.png')).convert('RGBA'), Image.new('RGBA', (64, 32))
    for white, pupil in EYE_PIXELS.items():
        for at in white, pupil: blank.putpixel(at, base.getpixel(white))
    save(blank, 'constantan_flicker_blank')


def breathless():
    """An aluminum blaze where there is no air."""
    base, blank = Image.open(os.path.join(flicker.OUT, 'entity/metal/aluminum_blaze.png')).convert('RGBA'), Image.new('RGBA', (64, 32))
    for white, pupil in EYE_PIXELS.items():
        for at in white, pupil: blank.putpixel(at, base.getpixel(white))
    save(blank, 'aluminum_blaze_blank')


def trance():
    """What those of tin see while a bronze blaze rings its bell: nothing."""
    image = Image.new('RGBA', (64, 32))
    for white, pupil in EYE_PIXELS.items():
        for at in white, pupil: image.putpixel(at, (255, 255, 255, 255))
    save(image, 'tin_trance')


def spike():
    """One column for each of the four sides of the spike, the tip at the top."""
    ramp = RAMPS['silver'][0].split()
    image = Image.new('RGBA', (16, 16))
    for side, base in enumerate((5, 3, 4, 2)):
        for y in range(16):
            for x in range(4):
                level = base + (1 if x == 1 else -1 if x == 3 else 0) + (1 if y < 5 else 0) - (1 if y > 12 else 0)
                image.putpixel((side * 4 + x, y), rgb(ramp[max(1, min(6, level))]))
    save(image, 'silver_spike')


# Particles are gray and get their color in the game.

def gray(value, alpha=255):
    value = max(0, min(255, int(value)))
    return value, value, value, max(0, min(255, int(alpha)))


def glow():
    """Also drawn as a flare at the ends of beams."""
    image = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5) / 16
            light = max(0, 1 - d) ** 2.2
            light = round(light * 14) / 14
            image.putpixel((x, y), gray(255 * light, 255 * min(1, light * 1.3)))
    save(image, 'glow', PARTICLES)
    # The same for particles, which cover what is behind them: they must not get darker towards the edge.
    glint = Image.new('RGBA', image.size)
    glint.putdata([(255, 255, 255, min(255, int(a * (0.55 + 0.45 * r / 236)))) for r, _, _, a in image.getdata()])
    save(glint, 'glint', PARTICLES)


FLAME = ['...4....',
         '...54...',
         '..465...',
         '..5664..',
         '.456765.',
         '.567776.',
         '.4677765',
         '..56654.']


def flames():
    """A lick of fire that burns down over six frames."""
    for frame in range(6):
        image = Image.new('RGBA', (8, 8))
        for y, row in enumerate(FLAME):
            for x, c in enumerate(row):
                if c == '.': continue
                level = int(c) - frame * 0.75 + (y - 4) * 0.12 * frame
                if level < 2.6: continue
                image.putpixel((x, y), gray(95 + level * 23))
        save(image, f'metal_flame_{frame}', PARTICLES)


def breath():
    """Tongues of fire: dense and pointed at first, then they roll open, tear up from the inside and vanish over eight frames."""
    rng = random.Random(21)
    grid = [[rng.random() for _ in range(9)] for _ in range(9)]

    def noise(x, y):
        x, y = x % 8, y % 8
        i, j, u, v = int(x), int(y), x % 1, y % 1
        u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
        at = lambda c, r: grid[r % 8][c % 8]
        return (at(i, j) * (1 - u) + at(i + 1, j) * u) * (1 - v) + (at(i, j + 1) * (1 - u) + at(i + 1, j + 1) * u) * v

    for frame in range(8):
        image, age = Image.new('RGBA', (16, 16)), frame / 7
        for y in range(16):
            for x in range(16):
                dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 7.5
                # Licks that point upwards, like those of a flame.
                lick = noise(x * 0.5 + 3 * age, y * 0.3 + 5 + 4 * age) * 0.65 + noise(x * 0.95 + 11, y * 0.6 + 2 + 6 * age) * 0.35
                body = 1.05 - math.hypot(dx * 1.12, dy * (1.0 if dy > 0 else 0.86))
                heat = body + (lick - 0.5) * (0.9 + age * 0.9) - age * 0.42
                if heat < 0.2: continue
                step = min(4, int((heat - 0.2) / 0.17))
                image.putpixel((x, y), gray((150, 186, 215, 238, 255)[step], (150, 205, 235, 250, 255)[step]))
        save(image, f'fire_breath_{frame}', PARTICLES)


def pinned():
    """The icon of being nailed to a wall: a red-hot rod in a cracked stone."""
    image = Image.new('RGBA', (18, 18))
    stone = ['5c5c62', '6d6d74', '7d7d85', '8e8e96']
    rng = random.Random(9)
    for y in range(18):
        for x in range(18):
            if math.hypot(x - 8.5, y - 8.5) < 7.6 + 0.6 * math.sin(math.atan2(y - 8.5, x - 8.5) * 5): image.putpixel((x, y), rgb(rng.choice(stone)))
    for x, y in ((8, 9), (7, 10), (6, 10), (5, 11), (4, 13), (9, 10), (10, 12), (11, 13), (11, 14), (6, 6), (5, 5), (4, 5), (7, 7)): image.putpixel((x, y), rgb('2c2c31'))
    for i in range(9):
        color = flicker.CHERRY[min(6, 1 + (9 - i) * 5 // 9)]
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            x, y = 8 + i + dx, 8 - i + dy
            if 0 <= x < 18 and 0 <= y < 18: image.putpixel((x, y), rgb(color))
    save(image, 'pinned', os.path.join(flicker.OUT, 'mob_effect'))


def chime():
    """The sound of a bronze blaze: rings of pixels that spread from a bright middle, one after the other."""
    ramp = RAMPS['bronze'][0].split()
    for frame in range(6):
        image = Image.new('RGBA', (16, 16))
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 1.6: image.putpixel((x, y), rgb(ramp[6]))
                for ring in range(2):
                    radius = 2.2 + (frame / 6 + ring) * 2.7
                    if abs(d - radius) < 0.56:
                        # The outer ones are cooler, and have gaps.
                        level = 6 - round((radius - 2) * 0.62)
                        if radius > 5.4 and (x * 3 + y * 5) % 4 == 0: continue
                        image.putpixel((x, y), rgb(ramp[max(3, level)]))
        save(image, f'chime_{frame}', PARTICLES)


TUNES = [["....##....",
          "....###...",
          "....####..",
          "....#.##..",
          "....#..#..",
          "....#..#..",
          "....#.#...",
          "....#.....",
          ".####.....",
          "#####.....",
          "#####.....",
          ".###......"],
         ["...########",
          "...########",
          "...#......#",
          "...#......#",
          "...#......#",
          "...#......#",
          "...#......#",
          ".###...####",
          "####..#####",
          "####..#####",
          ".##....###."],
         ["....##",
          "....##",
          "....##",
          "....##",
          "....##",
          "....##",
          "....##",
          ".#####",
          "######",
          "######",
          ".####."]]


def tunes():
    """The notes of the brass ones: flat, with a dark edge, and light from the upper left."""
    ramp = RAMPS['brass'][0].split()
    for number, rows in enumerate(TUNES):
        image, left, top = Image.new('RGBA', (16, 16)), (16 - len(rows[0])) // 2, (16 - len(rows)) // 2
        cells = {(left + x, top + y) for y, row in enumerate(rows) for x, c in enumerate(row) if c == '#'}
        for y in range(16):
            for x in range(16):
                around = [(x + dx, y + dy) in cells for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))]
                if (x, y) in cells:
                    level = 6 if not around[0] and not around[2] else 5 if not around[0] or not around[2] else 3 if not around[1] and not around[3] else 4
                    image.putpixel((x, y), rgb(ramp[level]))
                elif any(around): image.putpixel((x, y), rgb(ramp[1]))
        save(image, f'tune_{number}', PARTICLES)


SOUL = '0b2a33 0f5560 12868c 1fc3c9 6fe6e4 b9fbf6 f3ffff'.split()


def bones():
    """Charred in the middle and pale at the ends, with embers in the cracks. Each rod is a shaft at (8 * i, 16) with two knobs of (3, 2, 3) at (32, 16 + 5 * k)."""
    rng = random.Random(14)
    char, bone = ['0f0d0e', '191617', '252122', '332d2c'], ['5e564c', '7e7566', '9d937f', 'b8ae98']
    image, glow_image, heat = (Image.new('RGBA', (64, 32)) for _ in range(3))
    for rod in range(4):
        x0 = rod * 8
        # One crack that winds around the shaft.
        crack = {}
        x = rng.randrange(8)
        for y in range(18, 26):
            crack[x0 + x % 8, y] = 1
            x += rng.choice((-1, 0, 1, 1))
            if rng.random() < 0.4: crack[x0 + x % 8, y] = 1
        for y in range(16, 26):
            for i in range(8):
                if y < 18 and not 2 <= i < 6: continue
                end = min(y - 18, 25 - y) if y >= 18 else 0
                burnt = end + rng.random() * 1.6 > 1.3
                at = x0 + i, y
                image.putpixel(at, rgb(rng.choice(char if burnt else bone[:2])))
                level = 2
                if at in crack and burnt:
                    image.putpixel(at, rgb(SOUL[2]))
                    glow_image.putpixel(at, rgb(SOUL[3 if rng.random() < 0.6 else 4]))
                    level = 6
                elif burnt and rng.random() < 0.3: level = 3
                heat.putpixel(at, rgb(SOUL[min(6, level + (1 if burnt else 0))]))
    for knob in range(2):
        x0, y0 = 32, 16 + knob * 5
        for y in range(5):
            for x in range(12):
                if y < 3 and not 3 <= x < 9: continue
                soot = rng.random() < 0.28
                image.putpixel((x0 + x, y0 + y), rgb(rng.choice(char[2:] if soot else bone[1:])))
                heat.putpixel((x0 + x, y0 + y), rgb(SOUL[3 if soot else 4]))
    # The skull of the game has its eyes in the fifth row, its nose below them, and its teeth in the seventh one.
    for x in (9, 10, 13, 14):
        glow_image.putpixel((x, 12), rgb(SOUL[5 if x in (10, 13) else 3]))
        heat.putpixel((x, 12), rgb(SOUL[6]))
    for x in (11, 12): heat.putpixel((x, 13), rgb(SOUL[4]))
    for x in range(9, 15): heat.putpixel((x, 14), rgb(SOUL[4 if x % 2 else 5]))
    save(image, 'bone_blaze')
    save(glow_image, 'bone_blaze_glow')
    save(heat, 'bone_blaze_heat')


def soul_charge():
    """A dark lump with blue fire around it, which flickers."""
    image = Image.new('RGBA', (16, 64))
    for frame in range(4):
        rng = random.Random(30 + frame)
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 8.5
                d, around = math.hypot(dx, dy), math.atan2(dy, dx)
                edge = 5.6 + 1.1 * math.sin(around * 5 + frame * math.pi / 2) + (1.4 if dy < -2 and abs(dx) < 3 else 0)
                if d > edge: continue
                if d < 2.7: level = 0 if (x + y + frame) % 3 else 1
                else: level = 6 - (d - 2.7) / (edge - 2.7) * 4 + rng.uniform(-0.5, 0.5)
                color = ['15262b', '1f4249'][level] if d < 2.7 else SOUL[max(1, min(6, round(level)))]
                image.putpixel((x, y + frame * 16), rgb(color))
    save(image, 'soul_charge')


FORGELING = ['56655665',
             '54433445',
             '541EE145',
             '53EHHE35',
             '53EHHE35',
             '431EE134',
             '44322344',
             '34433443']


def forgeling():
    """A lump of invar with worn edges, and a hole in the front through which its inside glows."""
    rng = random.Random(6)
    cold, (ramp, heat) = '23292b 343c3f 4a5458 626e72 7b888c 96a3a6 b5c0c2'.split(), RAMPS['invar']
    ramp = ramp.split()
    image, glow_image, hot = (Image.new('RGBA', (32, 16)) for _ in range(3))
    # Top and bottom, then the right side, the front, the left side and the back.
    for x0, y0, light in ((8, 0, 1), (16, 0, -1), (0, 8, 0), (8, 8, 0), (16, 8, 0), (24, 8, 0)):
        front = (x0, y0) == (8, 8)
        # A few dents.
        dents = {(rng.randrange(1, 7), rng.randrange(1, 7)) for _ in range(3)}
        for y in range(8):
            for x in range(8):
                edge = min(x, y, 7 - x, 7 - y)
                level = (5 if edge == 0 else 3 if edge == 1 else 4) + light + rng.choice((-1, 0, 0, 0, 1)) - (y > 5 and light == 0)
                if (x, y) in dents: level -= 2
                cell = FORGELING[y][x] if front else str(max(0, min(6, level)))
                at = x0 + x, y0 + y
                if cell in 'EH':
                    color = rgb('9ad8d0' if cell == 'E' else 'f2fffc')
                    image.putpixel(at, color)
                    glow_image.putpixel(at, color)
                    hot.putpixel(at, rgb('ffffff'))
                else:
                    image.putpixel(at, rgb(cold[int(cell)]))
                    hot.putpixel(at, rgb(heat[max(1, min(6, int(cell) + 1))]))
    save(image, 'forgeling')
    save(glow_image, 'forgeling_glow')
    save(hot, 'forgeling_heat')


def runes():
    """Lines that are cut into something: dark under their upper edge, and light where they end."""
    source = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/java/io/github/ashrielv/thebrine/metal/InvarRune.java'), encoding='utf8').read()
    shapes = [shape.split() for shape in re.findall(r'"((?:[.#]{8} ?){8})"', source)]
    rng = random.Random(3)
    for sign, shape in enumerate(shapes):
        image = Image.new('RGBA', (16, 16))
        cut = lambda x, y: 0 <= x < 8 and 0 <= y < 8 and shape[y][x] == '#'
        for y in range(8):
            for x in range(8):
                if not cut(x, y): continue
                color = '232c2e' if not cut(x, y - 1) else '8ea7a7' if not cut(x, y + 1) else rng.choice(('3b4a4c', '465759'))
                if not cut(x, y - 1) and not cut(x, y + 1): color = rng.choice(('3b4a4c', '4c5f61'))
                image.putpixel((4 + x, 4 + y), rgb(color))
        save(image, f'invar_rune_{sign}', os.path.join(flicker.OUT, 'block'))


def spark():
    """Nothing but a square."""
    image = Image.new('RGBA', (8, 8))
    for y in range(2, 6):
        for x in range(2, 6): image.putpixel((x, y), gray(255))
    save(image, 'metal_spark', PARTICLES)


def stains():
    """What is left of somebody: a burnt middle, tongues that shot out of it, and drops that flew farther."""
    for shape in range(4):
        rng = random.Random(40 + shape)
        tongues = [(k * math.tau / 7 + rng.uniform(-0.35, 0.35), rng.uniform(4.6, 8.4)) for k in range(7)]
        image = Image.new('RGBA', (16, 16))
        body = set()
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                far, angle = math.hypot(dx, dy), math.atan2(dy, dx)
                reach = 3.7 + 0.5 * math.sin(angle * 3 + shape)
                for at, length in tongues:
                    off = abs((angle - at + math.pi) % math.tau - math.pi)
                    # They get narrower towards their ends.
                    if off * far < 1.1 * (1 - far / (length + 1.5)) + 0.45: reach = max(reach, length)
                if far <= reach: body.add((x, y))
        for _ in range(6):
            angle, far = rng.uniform(0, math.tau), rng.uniform(6.2, 8.6)
            x, y = round(7.5 + math.cos(angle) * far), round(7.5 + math.sin(angle) * far)
            if 0 <= x < 16 and 0 <= y < 16: body.add((x, y))
        for x, y in body:
            far = math.hypot(x - 7.5, y - 7.5)
            rim = any((x + i, y + j) not in body for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            color = rng.choice(('1d1c1b', '262422', '1d1c1b')) if rim else rng.choice(('0a0a0a', '0f0e0e', '141312'))
            # A little of what did it is still in there.
            if not rim and far < 3.2 and rng.random() < 0.1: color = '2c3f24'
            image.putpixel((x, y), rgb(color))
        save(image, f'stain_{shape}', os.path.join(flicker.OUT, 'block'))


def radiation():
    """What the sides of a wave are made of: light that is a little brighter here and there. It repeats."""
    rng = random.Random(92)
    size = 64
    field = [[rng.random() for _ in range(size)] for _ in range(size)]
    for _ in range(24): field = [[(field[y][x] * 2 + field[y][x - 1] + field[y][(x + 1) % size] + field[y - 1][x] + field[(y + 1) % size][x]) / 6 for x in range(size)] for y in range(size)]
    ranks = {at: i / size / size for i, at in enumerate(sorted(((x, y) for x in range(size) for y in range(size)), key=lambda at: field[at[1]][at[0]]))}
    image = Image.new('RGBA', (size, size))
    for (x, y), rank in ranks.items():
        level = 150 if rank < 0.35 else 180 if rank < 0.65 else 210 if rank < 0.88 else 240
        image.putpixel((x, y), (level, level, level, 255))
    save(image, 'radiation')


def whiteout():
    """The head of a uranium blaze just before the end: white all over, with nothing left of its face but a shade."""
    image = Image.new('RGBA', (64, 32))
    for y in range(16):
        for x in range(32): image.putpixel((x, y), (255, 255, 255, 255))
    save(image, 'uranium_blaze_white')


def smoke():
    """A side of one of the lumps that a mushroom cloud is made of. Gray, the color comes from how hot it is."""
    rng = random.Random(15)
    size = 16
    field = [[rng.random() for _ in range(size)] for _ in range(size)]
    for _ in range(2): field = [[(field[y][x] * 2 + field[y][x - 1] + field[y][(x + 1) % size] + field[y - 1][x] + field[(y + 1) % size][x]) / 6 for x in range(size)] for y in range(size)]
    flat = sorted(value for row in field for value in row)
    image = Image.new('RGBA', (size, size))
    for y in range(size):
        for x in range(size): image.putpixel((x, y), gray((176, 200, 222, 240, 255)[min(4, sum(value < field[y][x] for value in flat) * 5 // len(flat))]))
    save(image, 'mushroom_smoke')


def rainbow():
    """The rods without their crust, in gray, for the game to color."""
    shades = {2: 128, 3: 160, 4: 196, 5: 228, 6: 255}
    rods = Image.new('RGBA', (64, 32))
    for (x, y), c in SHEET.items():
        if y >= 16 and int(c) in shades: rods.putpixel((x, y), (shades[int(c)],) * 3 + (255,))
    save(rods, 'ronald')
    embers, bones = Image.open(os.path.join(OUT, 'bone_blaze_glow.png')).convert('RGBA'), Image.new('RGBA', (64, 32))
    for x in range(32):
        for y in range(16, 32):
            *color, alpha = embers.getpixel((x, y))
            if alpha: bones.putpixel((x, y), (max(150, max(color)),) * 3 + (255,))
    save(bones, 'ronald_bones')


SHEET = blaze_sheet()
for name, (ramp, heat) in RAMPS.items(): draw(name, ramp.split(), heat)
patina()
faint()
breathless()
trance()
spike()
glow()
flames()
breath()
pinned()
chime()
tunes()
bones()
rainbow()
soul_charge()
forgeling()
runes()
spark()
stains()
radiation()
whiteout()
smoke()
