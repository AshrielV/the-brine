"""Paints the spikes of silver blazes, the spear of the one in a prism, and what comes out of a silver rune. The shapes are the same as in SilverShape.java: how wide, how deep and how long each piece is in pixels, from the end to the tip."""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).parent.parent / 'src/main/resources/assets/the_brine/textures/entity/metal/silver_spike.png'
# From dark to light: a cold shade, silver, and the light of the moon.
RAMP = ((58, 66, 92), (92, 104, 134), (132, 146, 174), (172, 186, 208), (206, 218, 234), (232, 240, 250), (255, 255, 255))
MOON = ((44, 70, 128), (72, 112, 184), (112, 160, 226), (160, 204, 248), (206, 232, 255))
SPIKE = [(1, 1, 2), (2, 2, 2), (3, 3, 4), (2, 2, 4), (1, 1, 3)]
SPEAR = [(1, 1, 1), (3, 3, 2), (2, 2, 21), (3, 3, 1), (2, 2, 3), (4, 4, 3), (3, 3, 2), (5, 3, 9), (4, 2, 4), (3, 2, 4), (2, 1, 3), (1, 1, 3)]
SPIRE = [(7, 7, 12), (6, 6, 11), (5, 5, 10), (4, 4, 8), (3, 3, 6), (2, 2, 4), (1, 1, 3)]


def paint(image, steps, top, rng, gems=()):
    y = 0
    for step, (wide, deep, long) in enumerate(steps):
        for row in range(long):
            for side, width in enumerate((wide, deep)):
                left = side * 8 + (8 - width) // 2
                for x in range(width):
                    # Light from the left, a dark edge on the right, and a line that glints in the middle.
                    level = 4 if width == 1 else 5 if x == 0 else 2 if x == width - 1 else 4 if x < width / 2 else 3
                    level += (row == long - 1 and width > 1) - (row == 0 and width > 2)
                    level += rng.choice((0, 0, 0, 0, 1, -1)) if width > 1 else 0
                    ramp = MOON if step in gems else RAMP
                    level = max(0, min(len(ramp) - 1, level - (1 if ramp is MOON else 0)))
                    image.putpixel((left + x, top + y + row), ramp[level] + (255,))
        y += long
    # The very tip is white.
    for side in range(2):
        for row in range(2):
            image.putpixel((side * 8 + 3, top + y - 1 - row), RAMP[6 - row] + (255,))


def moon(image, top, first, last):
    """For the crescent: brighter towards its points."""
    for y in range(first, last):
        share = (y - first) / (last - first)
        for x in range(16):
            level = min(4, int(1.6 + share * 3 + (0.5 if (x + y) % 3 == 0 else 0)))
            image.putpixel((16 + x, top + y), MOON[level] + (255,))


def main():
    rng = random.Random(47)
    image = Image.new('RGBA', (32, 128))
    paint(image, SPIKE, 0, rng)
    paint(image, SPEAR, 16, rng, (1, 5))
    moon(image, 16, 28, 41)
    paint(image, SPIRE, 73, rng)
    image.save(OUT)


if __name__ == '__main__':
    main()
