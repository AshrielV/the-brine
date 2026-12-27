"""Draws the swords and axes that invar blazes forge: python art/weapon_textures.py (needs Pillow)

They are of one piece, so the grip has the color of the blade as well. All of them are drawn along the diagonal, like those of the game: u counts
the pixels from the pommel in the lower left corner to the point, and v those across, with the upper side below 0. Every metal has its own shape.
forged_<metal>_sword.png, forged_<metal>_axe.png
"""
import math
import os

from PIL import Image

import flicker_textures as flicker
from metal_textures import RAMPS

OUT = os.path.join(flicker.OUT, 'item')
SIZE = 16
# From the outline to the shine. Those that are only red or pink while they are molten have their usual color.
RAMP = {metal: ramps[0].split() for metal, ramps in RAMPS.items()}
RAMP['iron'] = '23262b 454a52 737a84 9ea6b0 c4cbd3 e4e9ee ffffff'.split()
RAMP['aluminum'] = '2c2a33 565361 878493 b3aebb d3cdd6 ebe6ea ffffff'.split()


def clip(value, low, high):
    return max(low, min(high, value))


class Shape:
    """Pixels with a brightness from 1 to 6. The outline comes by itself."""

    def __init__(self):
        self.pixels = {}

    def put(self, u, v, tone):
        if (u + v) % 2:
            return
        x, y = (u + v) // 2, SIZE - 1 - (u - v) // 2
        if 0 <= x < SIZE and 0 <= y < SIZE:
            self.pixels[x, y] = clip(tone, 1, 6)

    def bar(self, start, end, left, right, middle=lambda u: 0, tone=None):
        """Something long. How far it reaches to both sides can change along the way."""
        for u in range(start, end + 1):
            c, l, r = round(middle(u)), left(u) if callable(left) else left, right(u) if callable(right) else right
            for v in range(c - round(l), c + round(r) + 1):
                off = v - c
                self.put(u, v, tone(u, off) if tone else 5 if off < 0 else 4 if off == 0 else 3)

    def line(self, points, width, tone):
        """From one point to the next."""
        for (u0, v0), (u1, v1) in zip(points, points[1:]):
            steps = max(abs(u1 - u0), abs(v1 - v0)) * 2
            for i in range(steps + 1):
                u, v = u0 + (u1 - u0) * i / steps, v0 + (v1 - v0) * i / steps
                for du in range(-width, width + 1):
                    for dv in range(-width, width + 1):
                        if abs(du) + abs(dv) <= width:
                            self.put(round(u) + du, round(v) + dv, tone(du, dv))

    def dot(self, u, v, tone):
        """Changes only what is there."""
        x, y = (u + v) // 2, SIZE - 1 - (u - v) // 2
        if (x, y) in self.pixels:
            self.pixels[x, y] = tone

    def image(self, ramp):
        image = Image.new('RGBA', (SIZE, SIZE))
        for (x, y), tone in self.pixels.items():
            open_sides = [(dx, dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, y + dy) not in self.pixels]
            if len(open_sides) > 1 and any((-dx, -dy) in open_sides for dx, dy in open_sides):
                # There is nothing but outline where it is thin, so that has to shine as well.
                tone = max(1, tone - 1)
            elif open_sides:
                # Darker on the side away from the light.
                tone = 0 if (1, 0) in open_sides or (0, 1) in open_sides else 1
            image.putpixel((x, y), flicker.rgb(ramp[tone])[:3] + (255,))
        return image


def grip(shape, start=2, end=10, pommel=2, wrap=True):
    shape.bar(start, end, 1, 1, tone=lambda u, off: (2 if u % 4 < 2 and wrap else 3) + (1 if off < 0 else 0))
    shape.bar(max(0, start - 1), start + 2, pommel, pommel, tone=lambda u, off: 4 if off <= 0 else 3)


def taper(width, end, over=4):
    """As wide as this, and then a point."""
    return lambda u: min(width, (end - u) * width / over)


def guard(shape, at, reach, bend=0, thick=1):
    """Across, with ends that point to the blade or away from it."""
    for v in range(-reach, reach + 1):
        up = at + round(bend * (abs(v) / reach) ** 2)
        for u in range(up - thick, up + thick + 1):
            shape.put(u, v, 5 if v < 0 else 4)


def sword(metal):
    s = Shape()
    wave = lambda u: 0
    if metal == 'lead':  # a slab
        grip(s, pommel=3)
        s.bar(11, 27, 4, 4)
        guard(s, 11, 6, thick=2)
    elif metal == 'platinum':  # a thin blade that comes out of a ring
        grip(s)
        s.bar(11, 30, taper(2, 31, 5), taper(2, 31, 5), tone=lambda u, off: 6 if off <= 0 else 4)
        for i in range(48):
            a = i * math.tau / 48
            s.put(round(11 + math.cos(a) * 4), round(math.sin(a) * 5), 5)
    elif metal == 'gold':  # a leaf, below a crown
        grip(s, pommel=3)
        s.bar(11, 29, lambda u: min(2 + 2 * math.sin((u - 11) / 18 * math.pi), 31 - u), lambda u: min(2 + 2 * math.sin((u - 11) / 18 * math.pi), 31 - u))
        guard(s, 10, 6, bend=5)
    elif metal == 'iron':  # just a sword
        grip(s)
        s.bar(11, 29, taper(3, 31), taper(3, 31))
        guard(s, 11, 6)
    elif metal == 'dawnstone':  # a flame
        grip(s)
        wave = lambda u: 1.5 * math.sin((u - 11) * 0.75)
        s.bar(11, 29, taper(3, 31, 6), taper(3, 31, 6), middle=lambda u: wave(u) * min(1, (30 - u) / 6), tone=lambda u, off: 6 if off == 0 else 5 if off < 0 else 3)
        guard(s, 11, 5, bend=3)
    elif metal == 'silver':  # a needle with a cross
        grip(s, pommel=1)
        s.bar(9, 30, taper(1.6, 31, 8), taper(1.6, 31, 8), tone=lambda u, off: 6 if off <= 0 else 4)
        guard(s, 12, 7)
        guard(s, 16, 3)
    elif metal == 'copper':  # a cleaver
        grip(s)
        s.bar(11, 28, 2, lambda u: 2 + 3 * clip((u - 11) / 9, 0, 1) if u < 26 else 5 - (u - 25))
        guard(s, 11, 4)
        s.dot(24, 2, 0)
    elif metal == 'tin':  # it has seen better days
        grip(s)
        s.bar(11, 28, lambda u: min(3, 31 - u) - (2 if u in (17, 18) else 0), lambda u: min(3, 30 - u) - (2 if u in (22, 23) else 0), middle=lambda u: 1 if u > 20 else 0)
        guard(s, 11, 5, bend=-2)
    elif metal == 'zinc':  # the sabre of a rider
        grip(s, wrap=False)
        s.bar(11, 29, taper(2, 31, 7), 2, middle=lambda u: -2.6 * math.sin((u - 9) / 21 * math.pi))
        guard(s, 11, 4)
        for u in range(3, 12):
            s.put(u, 5 - abs(u - 7) // 2, 4)
            s.put(u, 4 - abs(u - 7) // 2, 3)
    elif metal == 'aluminum':  # light, with wings
        grip(s, pommel=1)
        s.bar(11, 30, taper(2, 31, 9), taper(2, 31, 9), tone=lambda u, off: 6 if off < 0 else 5 if off == 0 else 4)
        guard(s, 10, 8, bend=7)
        guard(s, 10, 6, bend=2)
    elif metal == 'electrum':  # lightning
        grip(s)
        s.line(((11, 0), (17, -4), (17, 3), (24, -3), (24, 2), (30, 0)), 2, lambda du, dv: 6 if dv <= 0 else 4)
        guard(s, 10, 5)
    elif metal == 'nickel':  # between the poles of a magnet
        grip(s)
        s.bar(11, 29, taper(2, 31), taper(2, 31))
        guard(s, 9, 6, bend=2)
        for side in (-6, 5):
            s.bar(11, 18, 0, 1, middle=lambda u, side=side: side, tone=lambda u, off: 6 if u > 15 else 4)
    elif metal == 'bronze':  # short and broad, from long ago
        grip(s, pommel=3)
        s.bar(11, 27, lambda u: min(3 + (1 if 19 < u < 25 else 0), (29 - u) * 1.1), lambda u: min(3 + (1 if 19 < u < 25 else 0), (29 - u) * 1.1), tone=lambda u, off: 3 if off == 0 else 5 if off < 0 else 4)
        guard(s, 10, 5, thick=2)
    elif metal == 'brass':  # with the holes of a pipe, and the bell of a horn
        grip(s, start=5)
        s.bar(1, 5, lambda u: 5 - u, lambda u: 5 - u)
        s.bar(11, 29, taper(3, 31), taper(3, 31))
        guard(s, 11, 5, bend=2)
        for u in range(14, 27, 4):
            s.dot(u, 0, 1)
    elif metal == 'constantan':  # one plate after the other
        grip(s, pommel=2, wrap=False)
        s.bar(11, 28, lambda u: 1 if (u - 11) % 6 == 5 else 4, lambda u: 1 if (u - 11) % 6 == 5 else 4, tone=lambda u, off: 5 if off < 0 else 4 if off < 2 else 3)
        guard(s, 10, 4)
    elif metal == 'invar':  # with signs in it
        grip(s)
        s.bar(11, 29, taper(3, 31), taper(3, 31), tone=lambda u, off: 4 if off < 0 else 3)
        guard(s, 11, 6, bend=-3)
        for u, v in ((14, 0), (16, 0), (17, 1), (19, -1), (20, 0), (22, 0), (23, -1), (25, 1), (26, 0)):
            s.dot(u, v, 6)
    elif metal == 'mithril':  # for a hero
        grip(s, pommel=1)
        s.bar(11, 30, lambda u: min(2.6 if u < 16 or u > 21 else 2, (31 - u) * 0.6), lambda u: min(2.6 if u < 16 or u > 21 else 2, (31 - u) * 0.6), tone=lambda u, off: 6 if off <= 0 else 4)
        guard(s, 11, 7, bend=-4)
        guard(s, 11, 4, bend=3)
        s.dot(11, 1, 6)
    elif metal == 'uranium':  # with a core that glows
        grip(s)
        s.bar(11, 28, lambda u: min(4 - (u - 11) % 5 // 2, 31 - u), lambda u: min(4 - (u - 9) % 5 // 2, 30 - u), tone=lambda u, off: 6 if off == 0 else 5 if abs(off) == 1 else 2)
        guard(s, 11, 5)
    return s


def axe(metal):
    s = Shape()

    def shaft(end=27, pommel=1):
        s.bar(2, end, 1, 1, tone=lambda u, off: (2 if u % 6 < 2 else 3) + (1 if off < 0 else 0))
        s.bar(1, 3, pommel, pommel)

    def head(reach, near, far, side=-1, at=22, curve=1.0, tone=None):
        """A blade to one side: how far it reaches, how long it is at the shaft and at its edge."""
        for i in range(reach + 1):
            half = near + (far - near) * (i / reach) ** 1.6 if reach else near
            for u in range(math.ceil(at - half), math.floor(at + half) + 1):
                if i == reach and abs(u - at) > half - curve:
                    continue
                s.put(u, side * (i + 1), tone(u, i) if tone else 6 if i >= reach - 2 else 5 if side < 0 and i > reach // 2 else 4 if side < 0 else 3)

    if metal == 'lead':  # a hammer with an edge
        shaft(pommel=2)
        head(8, 5, 5)
        head(5, 5, 5, side=1)
    elif metal == 'platinum':  # a ring
        shaft()
        for i in range(90):
            a = i * math.tau / 90
            for r in (3, 4, 5):
                s.put(round(20 + math.cos(a) * r), round(-5 + math.sin(a) * r), 6 if r == 6 else 5)
    elif metal == 'gold':  # with a curl at both ends
        shaft(pommel=2)
        head(8, 2, 7)
        head(3, 2, 1, side=1)
        s.bar(26, 29, 2, 2)
    elif metal == 'iron':
        shaft()
        head(8, 3, 6)
        head(3, 2, 2, side=1)
    elif metal == 'dawnstone':  # flames for an edge
        shaft()
        head(6, 3, 6, tone=lambda u, i: 6 if i > 3 else 4)
        for u in (17, 21, 25):
            s.bar(u - 1, u + 1, 9, -6, tone=lambda u, off: 6)
        head(3, 2, 1, side=1)
    elif metal == 'silver':  # a pick
        shaft()
        for i in range(11):
            half = max(0.6, 2.4 - i * 0.2)
            for u in range(math.ceil(22 - i * 0.35 - half), math.floor(22 - i * 0.35 + half) + 1):
                s.put(u, -i - 1, 6 if i > 5 else 5)
        head(4, 2, 1, side=1)
    elif metal == 'copper':  # a hatchet
        shaft()
        for i in range(8):
            for u in range(22 - 3 - i // 2, 26):
                s.put(u, -i - 1, 6 if i > 5 else 5 if i > 3 else 4)
        head(1, 3, 3, side=1)
    elif metal == 'tin':  # crooked
        shaft()
        head(7, 3, 5, at=21, tone=lambda u, i: 5 if (u + i) % 7 else 2)
        for u, v in ((17, -9), (18, -8), (25, -7), (24, -8)):
            s.pixels.pop(((u + v) // 2, SIZE - 1 - (u - v) // 2), None)
        head(2, 1, 3, side=1, at=23)
    elif metal == 'zinc':  # like the hoof of a horse
        shaft()
        for i in range(120):
            a = math.pi * (0.62 + i / 120 * 1.5)
            for r in (4, 5, 6):
                s.put(round(21 + math.sin(a) * r), round(-5 + math.cos(a) * r), 6 if r == 6 else 4)
        head(2, 2, 1, side=1)
    elif metal == 'aluminum':  # two wings
        shaft()
        for side in (-1, 1):
            for i in range(9):
                for u in range(20 + i // 2, 24 + i - (i > 6) * 3):
                    s.put(u, side * (i + 1), 6 if side < 0 else 4)
    elif metal == 'electrum':  # a bolt right through it
        shaft()
        s.line(((15, -9), (22, -6), (18, -3), (24, 0), (21, 3), (26, 6)), 2, lambda du, dv: 6 if dv <= 0 else 4)
    elif metal == 'nickel':  # a magnet
        shaft()
        head(3, 3, 5)
        for at in (17, 26):
            for i in range(3, 10):
                for u in range(at - 1, at + 2):
                    s.put(u, -i - 1, 6 if i > 6 else 4)
        head(1, 2, 2, side=1)
    elif metal == 'bronze':  # with an edge on both sides
        shaft()
        head(6, 2, 6)
        head(6, 2, 6, side=1)
    elif metal == 'brass':  # a horn
        shaft(pommel=3)
        head(8, 2, 6, tone=lambda u, i: 6 if i > 6 else 5 if i % 3 else 3)
        head(4, 1, 1, side=1)
    elif metal == 'constantan':  # a square
        shaft()
        head(9, 5, 5, curve=0, tone=lambda u, i: 3 if i in (4, 5) and abs(u - 22) < 2 else 5 if i < 8 else 6)
        head(1, 2, 2, side=1)
    elif metal == 'invar':  # with signs in it
        shaft()
        head(8, 4, 6, tone=lambda u, i: 5 if i > 6 else 3)
        head(3, 3, 1, side=1)
        for u, v in ((22, -4), (21, -5), (23, -5), (20, -6), (24, -6), (22, -6)):
            s.dot(u, v, 6)
    elif metal == 'mithril':  # a crescent
        shaft(end=28)
        for u in range(12, 31):
            for v in range(-10, 0):
                if math.hypot(u - 21, v + 1) < 8.6 and math.hypot(u - 21, v - 3) > 7.4:
                    s.put(u, v, 6 if math.hypot(u - 21, v + 1) > 6 else 5)
        head(5, 1, 1)
        head(4, 1, 0.5, side=1)
    elif metal == 'uranium':  # with a core that glows
        shaft()
        head(8, 4, 6, tone=lambda u, i: 6 if abs(u - 22) + abs(i - 4) < 3 else 5 if i > 6 else 2)
        head(3, 2, 2, side=1)
    return s


def main():
    os.makedirs(OUT, exist_ok=True)
    for metal, ramp in RAMP.items():
        sword(metal).image(ramp).save(os.path.join(OUT, f'forged_{metal}_sword.png'))
        axe(metal).image(ramp).save(os.path.join(OUT, f'forged_{metal}_axe.png'))


if __name__ == '__main__':
    main()
