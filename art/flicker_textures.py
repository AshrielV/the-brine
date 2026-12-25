"""Draws the textures of the Flicker and its rod: python art/flicker_textures.py (needs Pillow)

Charred wood at the top that turns into glowing embers at the bottom, the other way around than on a blaze.
flicker.png       what is always there, with dull embers
flicker_glow.png  the lit embers and eyes, drawn on top of it at full brightness and never quite still
flicker_heat.png  everything cherry red, faded in while it heats up
flicker_doused.png  only charred wood
"""
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/textures')
WOOD = ['0e0a09', '181210', '231a16', '30241d', '413127', '564233', '6d5642']
EMBER = ['2e0c09', '5c150b', '94260d', 'cb430f', 'f0701a', 'ffa632', 'ffdc72']
CHERRY = ['4a0610', '7a0a14', 'a81018', 'd2201c', 'f03c24', 'ff6a34', 'ffb45c']
# The eyes of a blaze.
WHITE, PUPIL = 'ffffff', '310e0b'


def rgb(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


# The front of the head, by hand. Letters are wood from dark to light, digits are embers.
FRONT = ['cdcbdcbc',
         'dedcdedb',
         'cefeeffd',
         'dWPfePWc',
         'cdedcedd',
         '2d3c2d32',
         '43524354',
         '65645665']
TOP = ['bcdcbbdc',
       'cbedcdcb',
       'dcbcfdbc',
       'edcbbcde',
       'cdb2bbdc',
       'bcd1cedb',
       'cdcbdcbc',
       'bcbdcbcb']
BOTTOM = ['34543454',
          '45656543',
          '56676654',
          '45677665',
          '56676764',
          '45666653',
          '34565644',
          '43453543']


def side(rng, width, wood_tone, reach):
    """Upright grain, with embers that lick up to an uneven height."""
    grid = [[None] * width for _ in range(8)]
    for x in range(width):
        tone, left = wood_tone(x), 0
        for y in range(8):
            if left == 0:
                # Short strokes, like the bark of vanilla's dark oak.
                left, shade = rng.choice((1, 2, 2, 3)), tone + rng.choice((-1, 0, 0, 1))
            left -= 1
            grid[y][x] = 'abcdefg'[max(0, min(6, shade - (y == 0)))]
        height = reach(x)
        for up in range(height):
            level = 6 - round(up / max(height - 1, 1) * 5) - rng.choice((0, 0, 1))
            grid[7 - up][x] = str(max(1, min(6, level)))
    # A few cracks in the wood smoulder on their own.
    for _ in range(width // 6):
        x, y = rng.randrange(width), rng.randrange(1, 4)
        for up, level in enumerate((2, 1)):
            if not grid[y + up][x].isdigit(): grid[y + up][x] = str(level)
    return [''.join(row) for row in grid]


def draw():
    rng = random.Random(8)
    sheet = {}

    def put(x0, y0, rows):
        for y, row in enumerate(rows):
            for x, c in enumerate(row): sheet[x0 + x, y0 + y] = c

    put(8, 0, TOP)
    put(16, 0, BOTTOM)
    heights = [3, 4, 3, 2, 4, 5, 3, 3] + [0] * 8 + [3, 2, 4, 3, 5, 4, 3, 2] + [3, 4, 4, 5, 3, 2, 4, 3]
    grain = [2, 3, 2, 3, 1, 3, 2, 1]
    strip = side(rng, 32, lambda x: grain[(x * 5 + x // 8) % 8], lambda x: heights[x])
    put(0, 8, strip)
    put(8, 8, FRONT)
    for rod in range(4):
        x0 = rod * 8
        put(x0 + 2, 16, (['cb', 'dc'], ['dc', 'cd'], ['bd', 'cb'], ['db', 'ce'])[rod])
        put(x0 + 4, 16, (['56', '65'], ['65', '66'], ['56', '66'], ['66', '55'])[rod])
        reach = ([4, 5, 4, 3, 5, 4, 3, 4], [3, 4, 5, 4, 4, 3, 4, 5], [5, 4, 3, 4, 5, 5, 4, 4], [4, 3, 4, 5, 3, 4, 5, 3])[rod]
        put(x0, 18, side(rng, 8, lambda x: (2, 3, 4, 3, 2, 3, 1, 2)[(x + rod) % 8], lambda x: reach[x]))

    names = ('flicker', 'flicker_glow', 'flicker_heat', 'flicker_doused')
    images = {name: Image.new('RGBA', (64, 32)) for name in names}
    dead = random.Random(3)
    for at, c in sheet.items():
        if c in 'WP':
            eye = WHITE if c == 'W' else PUPIL
            images['flicker'].putpixel(at, rgb(eye))
            if c == 'W': images['flicker_glow'].putpixel(at, rgb(eye))
            images['flicker_heat'].putpixel(at, rgb('fff2d8' if c == 'W' else PUPIL))
            images['flicker_doused'].putpixel(at, rgb('b9b0a8' if c == 'W' else '1c0f0d'))
        elif c.isdigit():
            level = min(int(c), 6)
            images['flicker'].putpixel(at, rgb(EMBER[max(level - 1, 0)]))
            images['flicker_glow'].putpixel(at, rgb(EMBER[level], 150 if level == 1 else 255))
            images['flicker_heat'].putpixel(at, rgb(CHERRY[min(level + 1, 6)]))
            # Burnt out: the darkest wood, with a trace of ash.
            images['flicker_doused'].putpixel(at, rgb(WOOD[dead.choice((0, 1, 1, 2, 2, 3))]))
        else:
            level = 'abcdefg'.index(c)
            images['flicker'].putpixel(at, rgb(WOOD[level]))
            images['flicker_heat'].putpixel(at, rgb(CHERRY[min(level, 4)]))
            images['flicker_doused'].putpixel(at, rgb(WOOD[max(level - 1, 0)]))
    folder = os.path.join(OUT, 'entity/flicker')
    os.makedirs(folder, exist_ok=True)
    for name, image in images.items(): image.save(os.path.join(folder, name + '.png'))


# The rod: charred at the bottom left, alight at the top right, as thick as a blaze rod.
ROD = 12


def rod():
    frames = 6
    image = Image.new('RGBA', (16, 16 * frames))
    grain = random.Random(12)
    # Strands from the upper left edge to the lower right one: offset, wood, how bright, and where the glow starts.
    strands = (((-1, 0), (2, 2, 3), -1, 6), ((0, 0), (4, 5, 6), 1, 4), ((1, 0), (3, 4, 4), 0, 5), ((1, 1), (0, 1, 1), -2, 6))
    wood = [[grain.choice(tones) for _ in range(ROD)] for _, tones, _, _ in strands]
    # Which strand flares up or dies down in which frame.
    pulse = ((0, 0, 0, 0), (0, 1, 0, 0), (1, 0, 0, 0), (0, 0, 1, 0), (0, 0, 0, 1), (0, -1, 0, 0))
    for frame in range(frames):
        for i in range(ROD):
            for n, ((dx, dy), _, light, start) in enumerate(strands):
                x, y = 2 + i + dx, 13 - i + dy
                # The ends are rounded.
                if i == ROD - 1 and n in (2, 3) or i == 0 and n == 0: continue
                glow = i - start
                if glow < 0: color = WOOD[wood[n][i]]
                else: color = EMBER[max(1, min(6, 1 + round(glow * 0.75) + light + (pulse[frame][n] if glow > 1 else 0)))]
                image.putpixel((x, y + 16 * frame), rgb(color))
    path = os.path.join(OUT, 'item/flickering_rod.png')
    image.save(path)
    with open(path + '.mcmeta', 'w', newline='\n') as f: f.write('{ "animation": { "frametime": 6, "interpolate": true } }\n')


draw()
rod()
