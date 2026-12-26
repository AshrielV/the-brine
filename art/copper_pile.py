"""Writes the models of the oxidized copper pile: python art/copper_pile.py

The same head and rods as on the Flicker and the blaze, where CopperMotions lets them fall. Its lists of pieces have to be the same as these.
"""
import json
import os

ASSETS = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine')
# Where the middle of each piece is in the block, which way it lies, and how far it is turned: around y for those that lie, else around the axis named second.
HEAD = {'flicker': (8, 3.5, 8.5, 22.5), 'blaze': (8, 4, 8.3, 22.5)}
RODS = {
    'flicker': [(4.6, 0.9, 3, 'x', 22.5), (13.4, 0.9, 7, 'z', -22.5), (4.6, 0.9, 14, 'x', 22.5), (2.4, 0.9, 8, 'z', 22.5),
                (3.4, 3.1, 11.2, 'yz', -45), (10, 3.1, 13.4, 'yx', -45), (8.4, 7.9, 8.2, 'x', -22.5), (11.8, 0.9, 2.2, 'x', -22.5)],
    'blaze': [(4.6, 1, 2.4, 'x', 22.5), (11.6, 1, 2, 'x', -22.5), (14.4, 1, 8, 'z', 0), (1.8, 1, 8, 'z', -22.5),
              (4.8, 1, 14.2, 'x', -22.5), (11.8, 1, 14.2, 'x', 22.5), (3, 3.5, 11, 'yz', -45), (13, 3.5, 6, 'yz', 45),
              (9.6, 3.5, 13.4, 'yx', -45), (8, 9, 8, 'x', 45), (8, 3, 2.2, 'x', 0), (2, 3, 5.6, 'z', 22.5)],
}
SCALE = {'flicker': 0.875, 'blaze': 1}


def uv(x0, y0, x1, y1):
    """From pixels of a sheet of 64x32."""
    return [x0 / 4, y0 / 2, x1 / 4, y1 / 2]


def box(center, size, axis, angle, faces):
    return {'from': [round(c - s / 2, 4) for c, s in zip(center, size)], 'to': [round(c + s / 2, 4) for c, s in zip(center, size)],
            'rotation': {'origin': list(center), 'axis': axis, 'angle': angle}, 'faces': {side: dict(face, texture='#sheet') for side, face in faces.items()}}


def head(x, y, z, angle, scale):
    faces = {'up': uv(8, 0, 16, 8), 'down': uv(16, 0, 24, 8), 'east': uv(0, 8, 8, 16), 'north': uv(8, 8, 16, 16), 'west': uv(16, 8, 24, 16), 'south': uv(24, 8, 32, 16)}
    return box((x, y, z), (8 * scale,) * 3, 'y', angle, {side: {'uv': face} for side, face in faces.items()})


def rod(design, x, y, z, way, angle, scale):
    u = design % 4 * 8
    sides = [uv(u + 2 * i, 18, u + 2 * i + 2, 26) for i in range(4)]
    ends = [uv(u + 2, 16, u + 4, 18), uv(u + 4, 16, u + 6, 18)]
    wide, long = 2 * scale, 8 * scale
    if way == 'x':
        faces = {'up': (sides[0], 90), 'north': (sides[1], 90), 'down': (sides[2], 90), 'south': (sides[3], 90), 'west': (ends[0], 0), 'east': (ends[1], 0)}
        return box((x, y, z), (long, wide, wide), 'y', angle, {side: {'uv': face, 'rotation': turn} for side, (face, turn) in faces.items()})
    if way == 'z':
        faces = {'up': (sides[0], 0), 'east': (sides[1], 90), 'down': (sides[2], 0), 'west': (sides[3], 90), 'north': (ends[0], 0), 'south': (ends[1], 0)}
        return box((x, y, z), (wide, wide, long), 'y', angle, {side: {'uv': face, 'rotation': turn} for side, (face, turn) in faces.items()})
    faces = {'east': sides[0], 'north': sides[1], 'west': sides[2], 'south': sides[3], 'up': ends[0], 'down': ends[1]}
    return box((x, y, z), (wide, long, wide), way[1], angle, {side: {'uv': face} for side, face in faces.items()})


def write(path, content):
    path = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', newline='\n') as file: file.write(json.dumps(content, indent=2) + '\n')


for kind, suffix in (('flicker', ''), ('blaze', '_blaze')):
    texture = f'the_brine:block/oxidized_copper_pile{suffix}'
    write(f'models/block/oxidized_copper_pile{suffix}.json', {
        'parent': 'minecraft:block/block', 'textures': {'sheet': texture, 'particle': 'minecraft:block/oxidized_copper'},
        'elements': [head(*HEAD[kind], SCALE[kind])] + [rod(i, *piece, SCALE[kind]) for i, piece in enumerate(RODS[kind])]})
write('blockstates/oxidized_copper_pile.json', {'variants': {
    f'blaze={str(blaze).lower()},facing={facing}': {'model': 'the_brine:block/oxidized_copper_pile' + ('_blaze' if blaze else '')} | ({'y': turn} if turn else {})
    for blaze in (False, True) for turn, facing in ((0, 'north'), (90, 'east'), (180, 'south'), (270, 'west'))}})
write('models/item/oxidized_copper_pile.json', {'parent': 'the_brine:block/oxidized_copper_pile'})
