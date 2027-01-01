"""Draws the textures of the sparkling and the scorchling: python art/kindle_textures.py (needs Pillow)

The kindle is the head of a Flicker, but black as the coal it comes from. Its glow is that of the Flicker.
kindle.png             flicker.png in the shades of the scorchling
sparkling.png          four times the same spark, as it flickers, and its eyes
sparkling_glow.png     what is added to that, so that it shines
soul_sparkling*.png    both of them in soul fire, as well as flicker_soul*.png for the rods around one in a glass
scorchling.png         coal: flat facets, each in one shade, with a few edges that catch the light
scorchling_cracks.png  the edges between the facets, glowing, faded in as it gets warm
scorchling_hot.png     all of it, just before it burns
scorchling_eyes.png    what is added to the eyes, so that one sees them in the dark
"""
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/textures/entity/kindle')
COAL = ['101013', '1a1a1f', '24242a', '303037', '3f3f48', '53535f', '6d6d7b', '9090a0']
EMBER = ['5c150b', '94260d', 'cb430f', 'f0701a', 'ffa632', 'ffdc72', 'fff6cc']
SOUL = ['0a2c3d', '0e4f6b', '15799f', '25a9de', '52d3f2', '9df3fb', 'e2ffff']
EYE, EYE_LOW, SPARK_EYE = 'fff4dc', 'e8c79a', '4a1206'


def rgb(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def faces(u, v, w, h, d):
    """Where the game looks for each side of a box."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


def scorchling():
    rng = random.Random(5)
    cold, cracks, hot, eyes = (Image.new('RGBA', (64, 32)) for _ in range(4))
    # The body and its two ends, the knobs on its head and at its back, arms and legs, as in ScorchlingRenderer.
    boxes = [(0, 0, 8, 5, 6), (0, 11, 6, 1, 5), (0, 17, 6, 1, 4), (22, 11, 3, 1, 3), (28, 0, 5, 3, 1), (24, 17, 2, 3, 2), (32, 17, 2, 3, 2), (40, 17, 2, 2, 2), (48, 17, 2, 2, 2)]
    shade = {'top': 1.2, 'bottom': -1.2, 'right': -0.3, 'left': -0.3, 'front': 0, 'back': -0.5}
    for box in boxes:
        for side, (x0, y0, w, h) in faces(*box).items():
            count = max(1, round(w * h / 7))
            seeds = [(rng.uniform(0, w), rng.uniform(0, h), rng.choice((1, 2, 2, 3, 3, 4))) for _ in range(count)]
            of = {(x, y): min(range(count), key=lambda i: (seeds[i][0] - x - 0.5) ** 2 + (seeds[i][1] - y - 0.5) ** 2 * 1.4) for x in range(w) for y in range(h)}
            for (x, y), i in of.items():
                level = seeds[i][2] + shade[side] - (0.8 if y >= h - 1 and side not in ('top', 'bottom') else 0)
                # The upper left edge of a facet catches the light, the lower right one lies in its shadow.
                lit = of.get((x, y - 1), i) != i
                dark = of.get((x, y + 1), i) != i or of.get((x + 1, y), i) != i
                if lit: level += 1.4 + (rng.random() < 0.22) * 1.6
                elif dark: level -= 1
                level = max(0, min(7, round(level)))
                at = (x0 + x, y0 + y)
                cold.putpixel(at, rgb(COAL[level]))
                hot.putpixel(at, rgb(EMBER[max(1, min(5, level - (level > 3) + (1 if dark else 0)))]))
                if dark: cracks.putpixel(at, rgb(EMBER[rng.choice((2, 3, 3, 4))]))
                elif rng.random() < 0.1: cracks.putpixel(at, rgb(EMBER[1], 170))
    for u in (28, 32):
        for side, (x0, y0, w, h) in faces(u, 6, 1, 2, 1).items():
            for y in range(h):
                for x in range(w):
                    for image in (cold, cracks, hot): image.putpixel((x0 + x, y0 + y), rgb(EYE if y == 0 else EYE_LOW))
                    eyes.putpixel((x0 + x, y0 + y), rgb('8a8068' if y == 0 else '6a563c'))
    cold.save(os.path.join(OUT, 'scorchling.png'))
    cracks.save(os.path.join(OUT, 'scorchling_cracks.png'))
    hot.save(os.path.join(OUT, 'scorchling_hot.png'))
    eyes.save(os.path.join(OUT, 'scorchling_eyes.png'))


def kindle():
    wood = ['0e0a09', '181210', '231a16', '30241d', '413127', '564233', '6d5642']  # as in flicker_textures.py
    shades = {rgb(brown): rgb(coal) for brown, coal in zip(wood, COAL)}
    image = Image.open(os.path.join(OUT, '../flicker/flicker.png')).convert('RGBA')
    for x in range(image.width):
        for y in range(image.height): image.putpixel((x, y), shades.get(image.getpixel((x, y)), image.getpixel((x, y))))
    image.save(os.path.join(OUT, 'kindle.png'))


def sparkling():
    image = Image.new('RGBA', (64, 16))
    rng = random.Random(11)
    # Hot in the middle, and never quite the same.
    front = [['354', '565', '454'], ['453', '565', '344'], ['434', '656', '543'], ['543', '556', '453']]
    for frame in range(4):
        for side, (x0, y0, w, h) in faces(12 * frame, 0, 3, 3, 3).items():
            for x in range(w):
                for y in range(h):
                    if side == 'front': level = int(front[frame][y][x])
                    else:
                        level = 5 if x == 1 and y == 1 else rng.choice((3, 4, 4, 5))
                        level += 1 if side == 'top' and rng.random() < 0.4 else -1 if side == 'bottom' else 0
                    image.putpixel((x0 + x, y0 + y), rgb(EMBER[max(2, min(6, level))]))
    for x in range(4):
        for y in range(8, 10): image.putpixel((x, y), rgb(SPARK_EYE))
    image.save(os.path.join(OUT, 'sparkling.png'))
    # As much light as the shade of the game takes away from its front.
    glow = Image.new('RGBA', image.size)
    for x in range(image.width):
        for y in range(image.height):
            r, g, b, a = image.getpixel((x, y))
            if a: glow.putpixel((x, y), (0, 0, 0, 255) if y >= 8 else (r * 2 // 5, g * 2 // 5, b * 2 // 5, 255))
    glow.save(os.path.join(OUT, 'sparkling_glow.png'))


def soul():
    """The same shades of fire, but blue."""
    def light(c): return sum(c[:3]) / 765
    ramp = [(light(rgb(a)), rgb(a), rgb(b)) for a, b in zip(EMBER, SOUL)]
    def blue(p):
        r, g, b, a = p
        if not a or r - b < 30 or r - b < 40 and r < 2 * b: return p  # clear, charred or white
        level = light(p)
        for (l0, _, c0), (l1, _, c1) in zip(ramp, ramp[1:]):
            if level <= l1: break
        t = max(0, min(1, (level - l0) / (l1 - l0))) if level >= ramp[0][0] else 0
        dim = min(1, level / ramp[0][0])
        return tuple(round((c0[i] + (c1[i] - c0[i]) * t) * dim) for i in range(3)) + (a,)
    for source, out in (('sparkling', 'soul_sparkling'), ('../flicker/flicker', '../flicker/flicker_soul'), ('../flicker/flicker_glow', '../flicker/flicker_soul_glow')):
        image = Image.open(os.path.join(OUT, source + '.png')).convert('RGBA')
        image.putdata([blue(p) for p in image.getdata()])
        image.save(os.path.join(OUT, out + '.png'))
    image = Image.open(os.path.join(OUT, 'soul_sparkling.png'))
    image.putdata([(0, 0, 0, 0) if not p[3] else (0, 0, 0, 255) if i // image.width >= 8 else tuple(c * 2 // 5 for c in p[:3]) + (255,) for i, p in enumerate(image.getdata())])
    image.save(os.path.join(OUT, 'soul_sparkling_glow.png'))


os.makedirs(OUT, exist_ok=True)
scorchling()
sparkling()
kindle()
soul()
