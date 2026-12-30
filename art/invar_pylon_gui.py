"""Draws the windows of invar blazes: a plate of invar with a frame of blaze rods and a sheet of drawing paper. All of it is made here."""
import random
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).parent.parent / 'src/main/resources/assets/the_brine/textures/gui'
PLATE, LIGHT, SHADE, DARK = (164, 178, 176), (206, 218, 214), (118, 132, 132), (52, 62, 64)
PAPER, GRID, FINE = (38, 66, 104), (62, 96, 138), (46, 76, 116)
ROD, ROD_LIGHT, ROD_DARK = (226, 150, 38), (255, 214, 92), (150, 84, 20)
FAINT = (104, 118, 120)


def plate(draw, width, height, seed):
    """Brushed from left to right, with a rod under the title and a rivet in each corner."""
    rng = random.Random(seed)
    draw.rectangle((1, 0, width - 2, height - 1), fill=DARK)
    draw.rectangle((0, 1, width - 1, height - 2), fill=DARK)
    draw.rectangle((1, 1, width - 2, height - 2), fill=PLATE)
    for y in range(2, height - 2):
        x = 2
        while x < width - 2:
            length, shift = rng.randint(6, 30), rng.choice((-5, -2, 0, 0, 2, 5))
            draw.line((x, y, min(x + length, width - 3), y), fill=tuple(c + shift for c in PLATE))
            x += length + 1
    draw.line((1, 1, width - 3, 1), fill=LIGHT)
    draw.line((1, 1, 1, height - 3), fill=LIGHT)
    draw.line((2, height - 2, width - 2, height - 2), fill=SHADE)
    draw.line((width - 2, 2, width - 2, height - 2), fill=SHADE)
    draw.rectangle((8, 16, width - 9, 19), fill=DARK)
    draw.line((9, 17, width - 10, 17), fill=ROD_LIGHT)
    draw.line((9, 18, width - 10, 18), fill=ROD)
    for x in range(14, width - 14, 9):
        draw.line((x, 17, x + 2, 17), fill=ROD)
        draw.line((x + 1, 18, x + 3, 18), fill=ROD_DARK)
    for x, y in ((4, 4), (width - 7, 4), (4, height - 7), (width - 7, height - 7)):
        draw.rectangle((x, y, x + 2, y + 2), fill=SHADE)
        draw.point((x, y), fill=LIGHT)
        draw.point((x + 2, y + 2), fill=DARK)


def paper(draw, left, top, right, bottom):
    draw.rectangle((left - 1, top - 1, right + 1, bottom + 1), fill=DARK)
    draw.rectangle((left, top, right, bottom), fill=PAPER)
    for x in range(left + 3, right, 4):
        draw.line((x, top, x, bottom), fill=GRID if (x - left - 3) % 16 == 0 else FINE)
    for y in range(top + 3, bottom, 4):
        draw.line((left, y, right, y), fill=GRID if (y - top - 3) % 16 == 0 else FINE)
    draw.line((left - 1, bottom + 2, right + 2, bottom + 2), fill=LIGHT)


def slot(draw, x, y):
    """In a frame of rods. Its inside begins here."""
    draw.rectangle((x - 3, y - 3, x + 18, y + 18), fill=DARK)
    draw.rectangle((x - 2, y - 2, x + 17, y + 17), fill=ROD)
    draw.line((x - 2, y - 2, x + 17, y - 2), fill=ROD_LIGHT)
    draw.line((x - 2, y - 2, x - 2, y + 17), fill=ROD_LIGHT)
    draw.line((x - 1, y + 17, x + 17, y + 17), fill=ROD_DARK)
    draw.line((x + 17, y - 1, x + 17, y + 17), fill=ROD_DARK)
    draw.rectangle((x - 1, y - 1, x + 16, y + 16), fill=DARK)
    draw.rectangle((x, y, x + 15, y + 15), fill=(84, 96, 98))


def signs(draw, x, y, colors, rows):
    for i, row in enumerate(rows):
        for j, pixel in enumerate(row):
            if pixel != '.':
                draw.point((x + j, y + i), fill=colors[pixel])


def pylon():
    """With a schematic drawn into the slot."""
    image = Image.new('RGBA', (256, 256))
    draw = ImageDraw.Draw(image)
    plate(draw, 212, 95, 64)
    paper(draw, 45, 22, 196, 59)
    slot(draw, 15, 32)
    draw.rectangle((18, 35, 27, 44), outline=FAINT)
    draw.line((18, 41, 23, 41), fill=FAINT)
    draw.line((23, 35, 23, 41), fill=FAINT)
    image.save(OUT / 'invar_pylon.png')


def prism():
    """What to make on the left, and how to do that on the paper. Below the window are the marks for recipes."""
    image = Image.new('RGBA', (256, 256))
    draw = ImageDraw.Draw(image)
    plate(draw, 248, 126, 65)
    paper(draw, 51, 24, 232, 114)
    slot(draw, 18, 26)
    # A hammer.
    draw.rectangle((21, 29, 29, 32), outline=FAINT)
    draw.line((25, 33, 25, 39), fill=FAINT)
    # Everything that is on a list, two next to each other.
    draw.rectangle((7, 49, 45, 115), fill=DARK)
    draw.rectangle((8, 50, 44, 114), fill=SHADE)
    draw.line((7, 116, 46, 116), fill=LIGHT)
    # For the handle on the right of the paper.
    draw.rectangle((235, 23, 241, 115), fill=DARK)
    draw.rectangle((236, 24, 240, 114), fill=(84, 96, 98))
    draw.line((235, 116, 242, 116), fill=LIGHT)
    # The handle, and the marks: chosen, not chosen yet, impossible, and only with fuel.
    draw.rectangle((0, 130, 4, 143), fill=ROD)
    draw.line((0, 130, 4, 130), fill=ROD_LIGHT)
    draw.line((0, 130, 0, 143), fill=ROD_LIGHT)
    draw.line((0, 143, 4, 143), fill=ROD_DARK)
    draw.line((4, 131, 4, 143), fill=ROD_DARK)
    for y in (134, 136, 138):
        draw.line((1, y, 3, y), fill=ROD_DARK)
    signs(draw, 8, 130, {'#': (92, 214, 92), 'o': (20, 62, 28)}, ('......oo', '.....o##', 'oo..o##o', '##oo##o.', 'o####o..', '.o##o...', '..oo....'))
    signs(draw, 18, 130, {'#': (255, 214, 92), 'o': (96, 52, 12)}, ('.oooo.', 'o####o', 'o#oo#o', '.oo##o', '.o##o.', '.oooo.', '.o##o.', '.oooo.'))
    signs(draw, 28, 130, {'#': (240, 96, 84), 'o': (84, 20, 20)}, ('oo...oo', '##o.o##', 'o##o##o', '.o###o.', 'o##o##o', '##o.o##', 'oo...oo'))
    signs(draw, 38, 130, {'o': (70, 92, 94), '#': (156, 200, 194), '+': (242, 255, 252)}, ('...o....', '..o#o...', '..o##o..', '.o##o#o.', 'o##+###o', 'o#++++#o', 'o#+++##o', '.o#++#o.', '..oooo..'))
    image.save(OUT / 'invar_prism.png')


if __name__ == '__main__':
    pylon()
    prism()
