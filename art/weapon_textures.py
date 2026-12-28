"""Draws the swords and axes that invar blazes forge: python art/weapon_textures.py (needs Pillow)

They look like any other sword or axe, with the light from the upper left, and are made of one metal from the point to the pommel, so the grip is a
darker shade of it. A metal differs from the others in its colors, and in one or two parts: the blade, the guard, the pommel, or the head of the axe.
forged_<metal>_sword.png, forged_<metal>_axe.png
"""
import os

from PIL import Image

import flicker_textures as flicker

OUT = os.path.join(flicker.OUT, 'item')
SIZE = 16
# From the outline to the shine. Shadows lean toward the cold side, and lights toward the warm one.
RAMP = {metal: colors.split() for metal, colors in {
    'lead': '1c1a2b 322f48 4d4a68 6b6988 8b8ba8 afb1c9 d9dcea',
    'platinum': '1a2b38 31505f 547a88 7fa6b0 add0d5 d5eded f7ffff',
    'gold': '3d1f0b 703e10 a96a15 da9c20 f3c93b fde96b fffcc8',
    'iron': '1b1b20 3b3c44 5e606a 878a94 b2b5bc d8dade ffffff',
    'dawnstone': '3b140d 702a13 aa4b19 de7c25 f7a83d ffd26d fff3c0',
    'silver': '192132 35445c 5a6f8a 879db4 b5c7d8 dde8f2 ffffff',
    'copper': '341210 63271b 964027 c5643a e38b59 f6b586 ffdeba',
    'tin': '202424 3d4544 5e6b68 85948f afbdb6 d3ddd6 f5fbf5',
    'zinc': '1b2726 354b48 527069 789b8e a3c3b1 cbe3d0 effaec',
    'aluminum': '27242f 4b4757 726e7f 9d99a7 c6c1cb e8e1e5 fffbfa',
    'electrum': '382910 67511d 9d8431 d0ba4d ede27a fbf5b0 fffee8',
    'nickel': '27231b 494330 706a4d 9a9470 c3bd98 e3dec0 fcf9ea',
    'bronze': '2c140d 55301b 81512b ad7a3b d1a355 eccb80 fff1c3',
    'brass': '34200d 61431b 906d29 c09a3d e0c25b f4e08e fffbd3',
    'constantan': '34161b 61302f 925148 be7964 dda289 f2cab2 ffecde',
    'invar': '18232b 32454f 516973 78929a a4bbbf cddde0 f2fafb',
    'mithril': '1a2b22 34513f 577b5e 86a882 b7d1a5 dfeec8 fbffee',
    'uranium': '0e1c13 1e3a21 34602f 55923d 83c550 b8ef7b eeffcc'}.items()}
OUTLINE, SHADE = 1, 0


class Picture:
    """u counts the pixels from the pommel in the lower left corner to the point, and v those across. Above and to the left of the middle v is below 0."""

    def __init__(self, metal):
        self.ramp = RAMP[metal]
        self.image = Image.new('RGBA', (SIZE, SIZE))

    def pixel(self, x, y, tone):
        if 0 <= x < SIZE and 0 <= y < SIZE:
            self.image.putpixel((x, y), tuple(int(self.ramp[tone][i:i + 2], 16) for i in (0, 2, 4)) + (255,))

    def put(self, u, v, tone):
        if (u + v) % 2 == 0:
            self.pixel((u + v) // 2, SIZE - 1 - (u - v) // 2, tone)

    def edge(self, u, v):
        self.put(u, v, OUTLINE if v <= 0 else SHADE)


# Swords: how wide the blade is along the way, with or without a groove, which guard, and which pommel.
STRAIGHT, BROAD, LEAF, TAPERED = range(4)
BAR, SWEPT, STUD, SHORT = range(4)
SQUARE, ROUND, FLAT = range(3)
SWORDS = {
    'lead': (BROAD, False, SHORT, SQUARE), 'platinum': (STRAIGHT, True, SWEPT, ROUND), 'gold': (LEAF, False, SWEPT, ROUND),
    'iron': (STRAIGHT, False, BAR, SQUARE), 'dawnstone': (TAPERED, True, SWEPT, SQUARE), 'silver': (TAPERED, False, BAR, ROUND),
    'copper': (LEAF, False, SHORT, ROUND), 'tin': (STRAIGHT, False, SHORT, FLAT), 'zinc': (STRAIGHT, True, STUD, FLAT),
    'aluminum': (TAPERED, False, SHORT, FLAT), 'electrum': (STRAIGHT, True, BAR, ROUND), 'nickel': (TAPERED, False, STUD, SQUARE),
    'bronze': (LEAF, True, BAR, FLAT), 'brass': (BROAD, True, BAR, ROUND), 'constantan': (BROAD, False, STUD, SQUARE),
    'invar': (BROAD, True, SHORT, SQUARE), 'mithril': (LEAF, True, SWEPT, FLAT), 'uranium': (TAPERED, True, STUD, ROUND)}


def width(blade, u):
    if u > 28: return 0
    if blade == BROAD: return 2 if u < 27 else 1
    if blade == LEAF: return 2 if 17 <= u < 25 else 1
    if blade == TAPERED: return 2 if u < 18 else 1
    return 1


def sword(metal):
    blade, groove, guard, pommel = SWORDS[metal]
    p = Picture(metal)
    for u in range(12, 31):
        w = width(blade, u)
        for v in range(-w - 1, w + 2):
            if (u + v) % 2: continue
            if abs(v) > w: p.edge(u, v if v else -1) if u > 12 else None
            elif v < 0: p.put(u, v, 6 if v == -w or u > 24 else 5)
            elif v == 0: p.put(u, v, (3 if groove and u < 25 else 5) if w < 2 or groove else 5)
            else: p.put(u, v, 4 if v < 2 else 3)
    # The point
    for x, y, tone in ((13, 0, 1), (14, 0, 1), (15, 0, 1), (15, 1, 0), (14, 1, 6)): p.pixel(x, y, tone)
    # Grip
    for u in range(3, 10):
        for v, tone in ((-1, 1), (0, 2 if u % 4 == 0 else 3), (1, 0)): p.put(u, v, tone)
    # Guard: a thin bar across, darker than the blade
    reach = {SHORT: 4, STUD: 4}.get(guard, 5)
    cells = {(11 if v % 2 else 10, v): 4 if v < 0 else 3 if v == 0 else 2 for v in range(-reach, reach + 1)}
    cells[12, 0] = 4
    if guard == SWEPT: cells.update({(12, -6): 5, (12, 6): 3})
    if guard == STUD: cells.update({(10, 0): 6, (11, -1): 5, (11, 1): 3, (9, -1): 4, (9, 1): 2, (8, 0): 3})
    if guard == BAR: cells[11, -5] = 5
    around = {(u + a, v + b) for u, v in cells for a, b in ((1, 1), (-1, -1), (1, -1), (-1, 1))} - set(cells)
    for u, v in around:
        if u > 12 and abs(v) <= width(blade, u): continue
        p.put(u, v, SHADE if v > 0 or v == 0 and u < 11 else OUTLINE)
    for (u, v), tone in cells.items(): p.put(u, v, tone)
    # Its shadow on the blade
    for v in (-1, 0, 1): p.put(13 if v else 14, v, 3 if v < 1 else 2)
    # Pommel
    for x, y, tone in {SQUARE: ((0, 13, 1), (1, 13, 1), (2, 13, 1), (0, 14, 1), (1, 14, 4), (2, 14, 0), (0, 15, 1), (1, 15, 0), (2, 15, 0)),
                       ROUND: ((1, 12, 1), (0, 13, 1), (1, 13, 5), (2, 13, 3), (0, 14, 1), (1, 14, 4), (2, 14, 3), (3, 14, 0), (1, 15, 0), (2, 15, 0)),
                       FLAT: ((0, 12, 1), (1, 13, 4), (0, 13, 1), (1, 12, 1), (2, 14, 3), (1, 14, 1), (3, 14, 0), (3, 15, 0), (2, 15, 0))}[pommel]:
        p.pixel(x, y, tone)
    return p.image


# Heads of axes: straight edges that end in points. Digits are shades. From the left: the ground edge, which shines, the bevel and the flat behind it,
# the shaft, which goes through the head in the diagonal, and behind that the butt, or a second edge in the shadow.
CLASSIC, BEARDED, BROADAXE, DOUBLE = range(4)
HEADS = {
    CLASSIC: """
        .........1......
        ........161.....
        .......1651.....
        ......16541.....
        .....16544112...
        ....165444230...
        ...165443230....
        ....000023320...
        .......11020....
        ..........0.....""",
    BEARDED: """
        ................
        ........1.......
        .......161......
        ......16541.....
        .....16544112...
        ....165444230...
        ...165443230....
        ..16500023320...
        ...00..11020....
        ..........0.....""",
    BROADAXE: """
        .........1......
        ........161.....
        .......1651.....
        ......16541.....
        .....16544112...
        ....165444230...
        ...165443230....
        ..16540023320...
        ...000.11020....
        ..........0.....""",
    DOUBLE: """
        ................
        .........1......
        ........161.....
        .......1651.....
        ......1654112...
        .....16544230...
        ....16544232000.
        .....00023223350
        .......11223350.
        .........02350..
        .........0250...
        .........050....
        ..........0....."""}
# What is on the head: nothing, a line engraved behind the edge, or a rivet.
PLAIN, LINE, RIVET = range(3)
FRONT = ((9, 3), (8, 4), (7, 5), (6, 6))
MARKS = {LINE: {CLASSIC: FRONT, BEARDED: FRONT, BROADAXE: FRONT, DOUBLE: ((8, 4), (7, 5), (6, 6))}, RIVET: {kind: ((8, 5),) for kind in HEADS}}
AXES = {
    'lead': (BROADAXE, PLAIN), 'platinum': (CLASSIC, LINE), 'gold': (BROADAXE, LINE), 'iron': (CLASSIC, PLAIN), 'dawnstone': (BEARDED, LINE), 'silver': (BROADAXE, LINE),
    'copper': (CLASSIC, RIVET), 'tin': (CLASSIC, PLAIN), 'zinc': (BEARDED, PLAIN), 'aluminum': (BEARDED, RIVET), 'electrum': (DOUBLE, PLAIN), 'nickel': (CLASSIC, RIVET),
    'bronze': (DOUBLE, RIVET), 'brass': (BROADAXE, LINE), 'constantan': (BEARDED, RIVET), 'invar': (DOUBLE, LINE), 'mithril': (BEARDED, LINE), 'uranium': (BROADAXE, RIVET)}


def axe(metal):
    p = Picture(metal)
    for u in range(2, 21):
        for v, tone in ((0, 1), (1, 3 if u % 4 == 1 else 2), (2, 0)): p.put(u, v, tone)
    p.pixel(1, 15, 1), p.pixel(1, 14, 1), p.pixel(2, 15, 0)
    kind, mark = AXES[metal]
    for y, row in enumerate(HEADS[kind].split()):
        for x, tone in enumerate(row):
            if tone != '.': p.pixel(x, y, int(tone))
    for x, y in MARKS.get(mark, {}).get(kind, ()): p.pixel(x, y, 3 if mark == LINE else 2)
    return p.image


def main():
    for metal in RAMP:
        sword(metal).save(os.path.join(OUT, f'forged_{metal}_sword.png'), optimize=True)
        axe(metal).save(os.path.join(OUT, f'forged_{metal}_axe.png'), optimize=True)


if __name__ == '__main__':
    main()
