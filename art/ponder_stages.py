"""Builds the stages of the ponder scenes: run it from the root of the repository. What happens on them is in client/ponder."""
import gzip
import pathlib
import struct

OUT = pathlib.Path('src/main/resources/assets/the_brine/ponder')


# As much of the format of the game as this needs. A tag is (kind, value).
def string(text):
    raw = text.encode()
    return struct.pack('>H', len(raw)) + raw


def payload(value):
    if isinstance(value, bool): return 1, struct.pack('>b', value)
    if isinstance(value, int): return 3, struct.pack('>i', value)
    if isinstance(value, float): return 5, struct.pack('>f', value)
    if isinstance(value, str): return 8, string(value)
    if isinstance(value, tuple): return 11, struct.pack('>i', len(value)) + b''.join(struct.pack('>i', one) for one in value)
    if isinstance(value, list):
        parts = [payload(one) for one in value]
        return 9, struct.pack('>bi', parts[0][0] if parts else 0, len(parts)) + b''.join(part[1] for part in parts)
    return 10, b''.join(struct.pack('>b', payload(one)[0]) + string(key) + payload(one)[1] for key, one in value.items()) + b'\0'


def block(text):
    """From minecraft:lever[face=floor] to what the game saves."""
    name, _, rest = text.partition('[')
    state = {'Name': name if ':' in name else 'minecraft:' + name}
    if rest: state['Properties'] = dict(one.split('=') for one in rest.rstrip(']').split(','))
    return state


def stage(name, wide, high, blocks, floor=None):
    """blocks: place -> block, or (block, data)."""
    every = {(x, 0, z): 'white_concrete' if (x + z) % 2 else 'snow_block' for x in range(wide) for z in range(wide)}
    every.update(floor or {})
    every.update(blocks)
    palette, saved = [], []
    for (x, y, z), what in sorted(every.items(), key=lambda one: (one[0][1], one[0][2], one[0][0])):
        assert 0 <= x < wide and 0 <= z < wide and 0 <= y < high, (name, x, y, z)
        text, data = what if isinstance(what, tuple) else (what, None)
        state = block(text)
        if state not in palette: palette.append(state)
        one = {'pos': [x, y, z], 'state': palette.index(state)}
        if data is not None: one['nbt'] = data
        saved.append(one)
    kind, raw = payload({'size': [wide, high, wide], 'entities': [], 'blocks': saved, 'palette': palette, 'DataVersion': 3955})
    path = OUT / (name + '.nbt')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(bytes([kind]) + string('') + raw, mtime=0))
    print(name, len(saved), 'blocks')


BLAZE = {'Soul': {'id': 'minecraft:blaze'}}
FLICKER = {'Soul': {'id': 'the_brine:flicker'}}


def pylon(face='floor', facing='north'): return f'the_brine:blaze_pylon[face={face},facing={facing},occupied=true,open=false]', BLAZE


def prism(part, facing='up', ports='x'): return f'the_brine:blaze_prism[part={part},facing={facing},axis={ports}]'


def holder(kind, facing='up', axis='z'): return f'the_brine:{kind}[facing={facing},axis={axis},occupied=true,active=false]', FLICKER


LEVER = 'lever[face=floor,facing=north,powered=false]'
IRON = 'create:industrial_iron_block'

stage('blaze_pylon/catching', 5, 6, {
    (2, 1, 2): 'the_brine:blaze_pylon[face=floor,facing=north,occupied=false,open=false]',
    **{(4, y, 4): 'polished_andesite' for y in range(1, 5)}, (4, 4, 3): 'polished_andesite', (3, 2, 4): pylon('wall', 'west'), (4, 3, 3): pylon('ceiling'),
})
stage('blaze_pylon/working', 7, 5, {
    (3, 2, 4): pylon(), (3, 1, 4): 'create:fluid_pipe[up=true,down=false,north=false,south=false,east=true,west=false,waterlogged=false]',
    (4, 1, 4): 'create:mechanical_pump[facing=west,waterlogged=false]', (5, 1, 4): 'create:fluid_tank[bottom=true,top=true,shape=window,light_level=0]',
    (2, 1, 4): 'polished_andesite', (2, 2, 4): LEVER, (3, 3, 4): 'polished_andesite',
})
stage('blaze_prism/rising', 5, 6, {
    (2, 1, 2): pylon(), (2, 2, 2): prism('chamber'), (2, 3, 2): prism('burner'), (1, 1, 2): LEVER, (1, 3, 2): 'lever[face=wall,facing=west,powered=false]',
})
stage('blaze_prism/connecting', 9, 5, {
    (3, 2, 6): 'create:andesite_funnel[facing=west,extracting=false,powered=false,waterlogged=false]', (4, 1, 8): 'polished_andesite', (4, 2, 8): 'polished_andesite', (4, 2, 7): pylon('wall'), (4, 2, 6): prism('chamber', 'north'), (4, 2, 5): prism('burner', 'north'),
    (3, 1, 7): 'polished_andesite', (3, 2, 7): LEVER, (3, 2, 5): 'lever[face=wall,facing=west,powered=false]', (4, 1, 1): 'polished_andesite',
})

# A small ship with a pylon in the middle of its deck, which has its face at the bow.
DECK = {(x, 2, z): 'stripped_spruce_wood[axis=z]' if x in (2, 4) or z == 1 else 'spruce_planks' for x in (2, 3, 4) for z in range(1, 6)}
stage('blaze_pylon/gyroscope', 7, 5, {
    **DECK, (3, 2, 0): 'spruce_slab[type=top,waterlogged=false]', (3, 2, 3): 'redstone_block', (2, 3, 3): 'lever[face=floor,facing=north,powered=false]',
    (3, 3, 3): ('the_brine:blaze_pylon[face=floor,facing=north,occupied=true,open=false]', {'Soul': {'id': 'the_brine:lead_blaze'}}),
})

TURRET = {(0, 0, 0): 'redstone_block', (0, 0, -1): pylon('wall'), (0, 0, -2): prism('chamber', 'north'), (0, 0, -3): prism('burner', 'north')}


def turret(x, y, z): return {(x + dx, y + dy, z + dz): what for (dx, dy, dz), what in TURRET.items()}


stage('blaze_tether/turret', 9, 5, {
    (4, 1, 6): holder('blaze_tether'), **turret(4, 2, 6), (4, 3, 3): 'the_brine:tether_link[facing=up]', (4, 1, 5): 'lever[face=wall,facing=north,powered=false]',
    (5, 1, 6): 'create:cogwheel[axis=y]', (3, 1, 6): 'create:cogwheel[axis=y]',
})
stage('blaze_seeker/turret', 9, 7, {
    (4, 1, 5): holder('blaze_seeker'), (4, 2, 5): IRON, (4, 3, 5): IRON, (4, 4, 5): 'create:creative_motor[facing=east]', (5, 4, 5): 'create:cogwheel[axis=x]',
    (5, 3, 5): holder('blaze_tether', 'east', 'x'), (5, 3, 4): 'lever[face=wall,facing=north,powered=false]', **turret(6, 3, 5), (6, 4, 2): 'the_brine:tether_link[facing=up]',
    (3, 1, 5): 'create:cogwheel[axis=y]', (4, 1, 4): 'the_brine:tether_link[facing=north]',
})
POOL = {(x, 0, z): 'lava[level=0]' for x in (2, 3) for z in (2, 3)}
stage('flickering_rod/pool', 5, 4, {}, POOL)
stage('flickering_rod/hearth', 5, 4, {}, {**POOL, (1, 0, 1): 'netherrack'})

# What a turret aims with if it has no prism, and what steers two that have one.
stage('sparkling_foolglass/turret', 9, 6, {
    (4, 1, 6): holder('blaze_tether'), (5, 1, 6): 'create:cogwheel[axis=y]', (4, 1, 5): 'lever[face=wall,facing=north,powered=false]',
    (4, 2, 6): IRON, (4, 3, 6): IRON, (4, 4, 6): 'dispenser[facing=north,triggered=false]', (4, 3, 5): 'the_brine:tether_link[facing=up]',
    (4, 2, 5): ('the_brine:sparkling_foolglass[facing=north,lit=true]', {'Soul': {'id': 'the_brine:sparkling'}}),
})
# The same with a soul sparkling, and another glass next to that.
stage('sparkling_foolglass/soul', 9, 6, {
    (4, 1, 6): holder('blaze_tether'), (5, 1, 6): 'create:cogwheel[axis=y]', (4, 1, 5): 'lever[face=wall,facing=north,powered=false]',
    (4, 2, 6): IRON, (3, 2, 6): IRON, (4, 3, 6): IRON, (4, 4, 6): 'dispenser[facing=north,triggered=false]', (4, 3, 5): 'the_brine:tether_link[facing=up]',
    (4, 2, 5): ('the_brine:sparkling_foolglass[facing=north,lit=true,soul=true]', {'Soul': {'id': 'the_brine:soul_sparkling'}}),
    (3, 2, 5): ('the_brine:sparkling_foolglass[facing=north,lit=true]', {'Soul': {'id': 'the_brine:sparkling'}}),
})
stage('flickering_helm/turrets', 9, 5, {
    (4, 1, 2): ('the_brine:flickering_helm[facing=up,lit=true,raised=false]', FLICKER),
    **{place: what for x in (2, 6) for place, what in {
        (x, 1, 7): holder('blaze_tether'), (x + 1, 1, 7): 'create:cogwheel[axis=y]', **turret(x, 2, 7), (x, 3, 4): 'the_brine:tether_link[facing=up]', (x, 1, 6): 'the_brine:tether_link[facing=north]',
    }.items()},
})

# Blazes that take a pipe to their prism.
HOOD = 'the_brine:blaze_hood[face=floor,facing=north,lit=false]'


def pipe(kind='caged', **sides):
    every = {side: sides.get(side, 'none') for side in ('down', 'east', 'north', 'south', 'up', 'west')}
    return f'the_brine:{kind}_network_pipe[cased=false,' + ','.join(f'{side}={end}' for side, end in every.items()) + ',waterlogged=false]'


stage('blaze_hood/network', 9, 5, {
    (6, 1, 4): pylon(), (4, 1, 4): pylon(), (6, 2, 4): HOOD, (4, 2, 4): HOOD, (5, 1, 4): LEVER, (3, 1, 4): LEVER, (6, 2, 3): 'the_brine:tether_link[facing=north]',
    (6, 3, 4): pipe(down='end', west='pipe'), (5, 3, 4): pipe(east='pipe', west='pipe'), (4, 3, 4): pipe(down='end', east='pipe', west='pipe'), (3, 3, 4): pipe(east='pipe', west='end'),
    (2, 3, 4): prism('chamber', 'west', 'z'), (1, 3, 4): prism('burner', 'west', 'z'), (1, 3, 3): 'lever[face=wall,facing=north,powered=false]',
})
stage('blaze_hood/combinerator', 9, 7, {
    **{(x, y, 4): 'polished_andesite' for x in (0, 8) for y in (1, 2, 3)}, (8, 3, 3): 'lever[face=wall,facing=north,powered=false]', (0, 3, 3): 'lever[face=wall,facing=north,powered=false]',
    (7, 3, 4): pylon('wall', 'west'), (6, 3, 4): prism('chamber', 'west', 'z'), (5, 3, 4): prism('burner', 'west', 'z'),
    (1, 3, 4): pylon('wall', 'east'), (2, 3, 4): prism('chamber', 'east', 'z'), (3, 3, 4): prism('burner', 'east', 'z'),
    (4, 3, 4): 'the_brine:blaze_combinerator[facing=up,lit=false]', (4, 2, 4): 'the_brine:tether_link[facing=down]',
    (4, 4, 4): pipe(down='end', up='end'), (4, 5, 4): prism('chamber', 'up', 'z'), (4, 6, 4): prism('burner', 'up', 'z'), (4, 6, 3): 'lever[face=wall,facing=north,powered=false]',
})
stage('blaze_hood/chain', 9, 6, {
    (7, 1, 4): pylon(), (8, 1, 4): LEVER, (7, 2, 4): prism('chamber', 'up', 'z'), (7, 3, 4): prism('burner', 'up', 'z'), (7, 4, 4): 'the_brine:blaze_combinerator[facing=west,lit=false]',
    (3, 1, 4): pylon(), (2, 1, 4): LEVER, (3, 2, 4): prism('chamber', 'up', 'z'), (3, 3, 4): prism('burner', 'up', 'z'), (3, 4, 4): 'the_brine:blaze_combinerator[facing=north,lit=false]',
    (6, 4, 4): pipe('coiled', east='end', west='pipe'), (5, 4, 4): pipe('coiled', east='pipe', west='pipe'), (4, 4, 4): pipe('coiled', east='pipe', west='end'),
    (3, 4, 3): pipe(south='end', north='end'), (3, 4, 2): prism('chamber', 'north'), (3, 4, 1): prism('burner', 'north'), (2, 4, 4): 'the_brine:tether_link[facing=west]',
})
stage('blaze_hood/turret', 9, 7, {
    (4, 1, 6): pylon(), (3, 1, 6): LEVER, (4, 2, 6): HOOD, (4, 3, 6): pipe(down='end', up='end'), (4, 4, 6): holder('blaze_tether'), (5, 4, 6): 'create:cogwheel[axis=y]', (4, 4, 5): 'lever[face=wall,facing=north,powered=false]',
    (4, 5, 6): pipe(down='end', north='end'), (4, 5, 5): prism('chamber', 'north'), (4, 5, 4): prism('burner', 'north'), (4, 6, 4): 'the_brine:tether_link[facing=up]',
})
