"""Draws the window of a pylon with an invar blaze: a plate of invar with a frame of blaze rods and a sheet of drawing paper. All of it is made here."""
import random
from pathlib import Path

from PIL import Image, ImageDraw

WIDTH, HEIGHT = 212, 95
OUT = Path(__file__).parent.parent / 'src/main/resources/assets/the_brine/textures/gui/invar_pylon.png'
PLATE, LIGHT, SHADE, DARK = (164, 178, 176), (206, 218, 214), (118, 132, 132), (52, 62, 64)
PAPER, GRID, FINE = (38, 66, 104), (62, 96, 138), (46, 76, 116)
ROD, ROD_LIGHT, ROD_DARK = (226, 150, 38), (255, 214, 92), (150, 84, 20)


def main():
    rng = random.Random(64)
    image = Image.new('RGBA', (256, 256))
    draw = ImageDraw.Draw(image)
    # The plate, brushed from left to right.
    draw.rectangle((1, 0, WIDTH - 2, HEIGHT - 1), fill=DARK)
    draw.rectangle((0, 1, WIDTH - 1, HEIGHT - 2), fill=DARK)
    draw.rectangle((1, 1, WIDTH - 2, HEIGHT - 2), fill=PLATE)
    for y in range(2, HEIGHT - 2):
        x = 2
        while x < WIDTH - 2:
            length, shift = rng.randint(6, 30), rng.choice((-5, -2, 0, 0, 2, 5))
            draw.line((x, y, min(x + length, WIDTH - 3), y), fill=tuple(c + shift for c in PLATE))
            x += length + 1
    draw.line((1, 1, WIDTH - 3, 1), fill=LIGHT)
    draw.line((1, 1, 1, HEIGHT - 3), fill=LIGHT)
    draw.line((2, HEIGHT - 2, WIDTH - 2, HEIGHT - 2), fill=SHADE)
    draw.line((WIDTH - 2, 2, WIDTH - 2, HEIGHT - 2), fill=SHADE)
    # A rod under the title.
    draw.rectangle((8, 16, WIDTH - 9, 19), fill=DARK)
    draw.line((9, 17, WIDTH - 10, 17), fill=ROD_LIGHT)
    draw.line((9, 18, WIDTH - 10, 18), fill=ROD)
    for x in range(14, WIDTH - 14, 9):
        draw.line((x, 17, x + 2, 17), fill=ROD)
        draw.line((x + 1, 18, x + 3, 18), fill=ROD_DARK)
    # Rivets.
    for x, y in ((4, 4), (WIDTH - 7, 4), (4, HEIGHT - 7), (WIDTH - 7, HEIGHT - 7)):
        draw.rectangle((x, y, x + 2, y + 2), fill=SHADE)
        draw.point((x, y), fill=LIGHT)
        draw.point((x + 2, y + 2), fill=DARK)
    # The paper.
    left, top, right, bottom = 45, 22, 196, 59
    draw.rectangle((left - 1, top - 1, right + 1, bottom + 1), fill=DARK)
    draw.rectangle((left, top, right, bottom), fill=PAPER)
    for x in range(left + 3, right, 4):
        draw.line((x, top, x, bottom), fill=GRID if (x - left - 3) % 16 == 0 else FINE)
    for y in range(top + 3, bottom, 4):
        draw.line((left, y, right, y), fill=GRID if (y - top - 3) % 16 == 0 else FINE)
    draw.line((left - 1, bottom + 2, right + 2, bottom + 2), fill=LIGHT)
    # The slot, with a schematic drawn into it. Its inside begins at 15, 32.
    draw.rectangle((12, 29, 33, 50), fill=DARK)
    draw.rectangle((13, 30, 32, 49), fill=ROD)
    draw.line((13, 30, 32, 30), fill=ROD_LIGHT)
    draw.line((13, 30, 13, 49), fill=ROD_LIGHT)
    draw.line((14, 49, 32, 49), fill=ROD_DARK)
    draw.line((32, 31, 32, 49), fill=ROD_DARK)
    draw.rectangle((14, 31, 31, 48), fill=DARK)
    draw.rectangle((15, 32, 30, 47), fill=(84, 96, 98))
    faint = (104, 118, 120)
    draw.rectangle((18, 35, 27, 44), outline=faint)
    draw.line((18, 41, 23, 41), fill=faint)
    draw.line((23, 35, 23, 41), fill=faint)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    image.save(OUT)


main()
