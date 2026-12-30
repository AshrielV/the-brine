"""Paints the spikes of silver blazes, the spear of the one in a prism, and what comes out of a silver rune. SilverShape.java shows each of them on two flat pieces that cross, like a flower, and the slices on a third one across them."""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).parent.parent / 'src/main/resources/assets/the_brine/textures/entity/metal/silver_spike.png'
# From dark to light: a cold shade, silver, and the light of the moon.
RAMP = ((44, 50, 76), (74, 84, 114), (112, 126, 156), (152, 167, 193), (190, 204, 224), (224, 234, 247), (255, 255, 255))
MOON = ((36, 58, 116), (62, 100, 176), (100, 148, 220), (150, 197, 246), (206, 232, 255))
# How wide and how long each part is in pixels, from the end to the tip.
SPIKE = [(1, 2), (2, 1), (3, 5), (2, 4), (1, 3)]
SPEAR = [(2, 1), (4, 2), (2, 21), (4, 1), (2, 3), (4, 3), (4, 2), (6, 9), (4, 6), (3, 2), (2, 3), (1, 3)]
SPIRE = [(7, 12), (6, 11), (5, 10), (4, 8), (3, 6), (2, 4), (1, 3)]
# The crescent below the blade: flat pieces from the middle outwards, each with two corners.
CRESCENT = [(2, 28, 4, 30), (4, 29, 6, 32), (6, 31, 7, 37), (5, 36, 6, 39), (4, 38, 5, 41)]


def put(image, x, y, color):
    image.putpixel((x, y), color + (255,))


def paint(image, steps, left, width, rng, gems=(), facets=False):
    """Light from the left, a dark edge on the right, and a ridge in the middle of whatever is wide enough."""
    y, length = 0, sum(long for _, long in steps)
    for step, (wide, long) in enumerate(steps):
        start = left + (width - wide) // 2
        narrower = step + 1 < len(steps) and steps[step + 1][0] < wide
        for row in range(long):
            for x in range(wide):
                share = (x + 0.5) / wide
                level = 5 if wide == 1 else 5 if x == 0 else 1 if x == wide - 1 else 6 if x == (wide - 1) // 2 else 4 if share < 0.5 else 2
                if wide == 2: level = (5, 2)[x]
                # Where it gets narrower, the corner catches the light, and what is above the ground is darker at its end.
                if narrower and row == long - 1 and wide > 2: level += 1 if x < wide / 2 else -1
                if facets and wide > 2:
                    level += ((y + row + x * 2) % 9 == 0) - ((y + row - x * 2) % 11 == 0)
                    level -= y + row < 5
                elif wide > 2 and rng.random() < 0.12: level += rng.choice((1, -1))
                ramp = MOON if step in gems else RAMP
                if ramp is MOON: level = {6: 4, 5: 3, 4: 3, 2: 1, 1: 0}.get(level, 2)
                put(image, start + x, y + row, ramp[max(0, min(len(ramp) - 1, level))])
        y += long
    # The very tip is white.
    for row in range(3): put(image, left + (width - 1) // 2, length - 1 - row, RAMP[6 if row < 2 else 5])


def moon(image, middle):
    """The crescent gets brighter towards its points. Its inner edge is light, and its outer one dark."""
    spots = {(x, y) for x0, y0, x1, y1 in CRESCENT for x in range(x0, x1) for y in range(y0, y1)}
    first, last = min(y for _, y in spots), max(y for _, y in spots)
    for x, y in spots:
        level = 1.2 + 2.8 * (y - first) / (last - first)
        if (x + 1, y) not in spots or (x, y - 1) not in spots: level -= 1
        if (x, y + 1) not in spots or (x - 1, y) not in spots: level += 0.8
        for at in (middle + x, middle - 1 - x): put(image, at, y, MOON[max(0, min(4, round(level)))])


def slices(image):
    """What one sees of them from the front and from behind."""
    small = ('.4.', '465', '.3.')
    for y, row in enumerate(small):
        for x, spot in enumerate(row):
            if spot != '.': put(image, 32 + x, 24 + y, RAMP[int(spot)])
    # The crescent has four arms from there.
    for i in range(14):
        for j in range(14):
            x, y = abs(i - 6.5), abs(j - 6.5)
            if x + y <= 3: put(image, 32 + i, 32 + j, RAMP[6 if x + y <= 1 else 5 if x + y <= 2 else 3])
            elif min(x, y) < 1: put(image, 32 + i, 32 + j, MOON[1 if max(x, y) > 5 else 3 if max(x, y) > 4 else 2])


def main():
    rng = random.Random(47)
    image = Image.new('RGBA', (64, 64))
    paint(image, SPEAR, 0, 16, rng, (1, 5))
    moon(image, 8)
    paint(image, SPIRE, 16, 7, rng, facets=True)
    paint(image, SPIKE, 32, 3, rng)
    slices(image)
    image.save(OUT)


if __name__ == '__main__':
    main()
