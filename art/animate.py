"""Adds the cast, spin and collapse animations to the two loops of the original Brine.

They only use channels that the loops leave alone, so they can start at any point of a loop without a jump.
Run it again after changing something: python art/animate.py
"""
import json
import pathlib

FILE = pathlib.Path(__file__).parent.parent / 'src/main/resources/assets/the_brine/animations/entity/brine.animation.json'
# The outward swing of each rod, as (bone, axis, sign).
RODS = [('upperBodyParts0', 2, 1), ('upperBodyParts1', 2, -1), ('upperBodyParts2', 0, -1), ('upperBodyParts3', 0, 1)]
ONE = [1, 1, 1]


def key(ticks):
    return str(round(ticks / 20, 4))


def track(*frames, ease='easeInOutSine'):
    """Frames are (tick, vector) or (tick, vector, easing)."""
    return {key(f[0]): {'vector': f[1], 'easing': f[2] if len(f) > 2 else ease} for f in frames}


def swing(axis, degrees):
    return [degrees if i == axis else 0 for i in range(3)]


def rods(*frames):
    return {bone: {'rotation': track(*[(f[0], swing(axis, sign * f[1]), *f[2:]) for f in frames])} for bone, axis, sign in RODS}


# Raises the rods for ten ticks and slams them down by tick 15. The magic leaves at tick 16.
cast = rods((0, 0), (10, 62, 'easeOutCubic'), (15, -22, 'easeInCubic'), (17, -22), (25, 0))
cast['upper'] = {'position': track((0, [0, 0, 0]), (10, [0, 3, 0], 'easeOutCubic'), (15, [0, -2, 0], 'easeInCubic'), (17, [0, -2, 0]), (25, [0, 0, 0]))}
cast['realhead'] = {'position': track((0, [0, 0, 0]), (10, [0, 2.5, 0], 'easeOutCubic'), (15, [0, -1.5, 0], 'easeInCubic'), (17, [0, -1.5, 0]), (25, [0, 0, 0]))}

# Holds the rods out level while the renderer turns the whole body.
spin = rods((0, 0), (10, 15), (15, 58, 'easeOutBack'), (65, 58), (70, 0))
spin['upper'] = {'position': track((0, [0, 0, 0]), (15, [0, 2, 0]), (65, [0, 2, 0]), (70, [0, 0, 0]))}

# The head sinks into the body, then the rods draw in. The renderer shakes it from tick 42 on.
collapse = {
    'realhead': {'position': track((0, [0, 0, 0]), (8, [0, 1.5, 0], 'easeOutSine'), (32, [0, -9, 0], 'easeInOutCubic'), (80, [0, -9, 0]))},
    'upper': {'position': track((0, [0, 0, 0]), (14, [0, 0, 0]), (42, [0, -5, 0]), (80, [0, -5, 0]))},
    'LowerBodyParts0': {'scale': track((0, ONE), (12, ONE), (38, [0, 0, 0], 'easeInCubic'), (80, [0, 0, 0])),
                        'position': track((0, [0, 0, 0]), (12, [0, 0, 0]), (38, [0, -10, 0]), (80, [0, -10, 0]))},
}
for number, (bone, axis, sign) in enumerate(RODS):
    start = 14 + number * 2
    collapse[bone] = {'scale': track((0, ONE), (start, ONE), (start + 22, [0, 0, 0], 'easeInCubic'), (80, [0, 0, 0])),
                      'rotation': track((0, [0, 0, 0]), (start, swing(axis, sign * 8)), (start + 22, swing(axis, sign * -30)), (80, swing(axis, sign * -30)))}

data = json.loads(FILE.read_text(encoding='utf-8'))
data['animations'].pop('animation.brine.new', None)
for name, ticks, bones in [('cast', 25, cast), ('spin', 70, spin), ('collapse', 80, collapse)]:
    data['animations'][f'animation.brine.{name}'] = {'animation_length': ticks / 20, 'bones': bones}
FILE.write_text(json.dumps(data, indent='\t') + '\n', encoding='utf-8', newline='\n')
