"""Moves the insides of cages a bit inwards: python art/inner_faces.py, after any other script that writes models of blocks

A side of a cage that one also sees from the inside would otherwise be just where the next block begins, and the two of them would flicker.
"""
import glob
import json
import os

MODELS = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/models/block/*.json')
GAP = 0.1
# Which side looks inwards at which end of the block.
INWARDS = {'west': (0, 16), 'east': (0, 0), 'down': (1, 16), 'up': (1, 0), 'north': (2, 16), 'south': (2, 0)}

for path in sorted(glob.glob(MODELS)):
    text = open(path, encoding='utf-8').read()
    model = json.loads(text)
    elements = []
    for element in model.get('elements', []):
        moved = []
        for side, (axis, end) in INWARDS.items():
            if 'rotation' in element or side not in element['faces'] or element['from'][axis] != end or element['to'][axis] != end: continue
            inner = dict(element, **{'from': list(element['from']), 'to': list(element['to']), 'faces': {side: element['faces'].pop(side)}})
            inner['from'][axis] = inner['to'][axis] = abs(end - GAP)
            moved.append(inner)
        elements += [element] * bool(element['faces']) + moved
    if len(elements) == len(model.get('elements', [])) and json.loads(text).get('elements', []) == elements: continue
    model['elements'] = elements
    lines = text.count('\n') > 1
    open(path, 'w', encoding='utf-8', newline='\n').write(json.dumps(model, indent=2 if lines else None) + '\n' * text.endswith('\n'))
    print(os.path.basename(path))
