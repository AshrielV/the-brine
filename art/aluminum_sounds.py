"""Makes the take-off and the dive of the aluminum Flicker, and the pass of the aluminum blaze: python art/aluminum_sounds.py TUBE STICK PIPE WHOOSH

Needs numpy, scipy and soundfile. All four are CC0 recordings from freesound.org, in any format that soundfile reads: TUBE by
TRP, /s/577327, STICK and WHOOSH by Sadiquecat, /s/802461 and /s/802449, and PIPE by DavidFrbr, /s/327512.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def even(x):
    window = int(0.04 * SR)
    return x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * 0.2


def swell(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) ** 1.5 * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def swing(x, begin, end, before, after):
    """What goes past at its loudest in that part."""
    window = int(0.05 * SR)
    loudest = int(begin * SR) + int(np.convolve(x[int(begin * SR):int(end * SR)] ** 2, np.ones(window) / window, 'same').argmax())
    return swell(x[max(0, loudest - int(before * SR)):loudest + int(after * SR)], before * 0.8, after * 0.8)


def warp(x, *speeds):
    """Plays it at speeds that change along the way: evenly spaced stops over its length."""
    speed = np.interp(np.linspace(0, 1, len(x)), np.linspace(0, 1, len(speeds)), speeds)
    at = np.concatenate([[0], np.cumsum(1 / speed)])
    return np.interp(np.interp(np.arange(0, at[-1]), at, np.arange(len(x) + 1)), np.arange(len(x)), x)


def mix(*parts):
    """Sounds with the second at which they begin."""
    y = np.zeros(max(int(at * SR) + len(x) for x, at in parts))
    for x, at in parts: y[int(at * SR):int(at * SR) + len(x)] += x
    return y


def save(name, x):
    x = sosfilt(butter(2, [85, 14500], 'band', fs=SR, output='sos'), np.concatenate([x, np.zeros(int(0.02 * SR))]))
    x = np.tanh(even(x) / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS')


tube, stick, pipe, whoosh = map(load, sys.argv[1:])
# Whirled faster and faster.
save('aluminum_wind', swell(warp(even(swing(tube, 46, 53, 0.9, 1.1)), 0.95, 1.25, 1.7), 0.25, 0.5))
save('aluminum_dart', swing(stick, 0, 0.6, 0.3, 0.3))
# The same swing again and again, like the blades of a rotor that goes past.
blade, blades, at = even(swing(pipe, 0, 14, 0.13, 0.16)), [], 0
for i in range(9):
    q = i / 8
    blades.append((warp(blade, 1 + 0.1 * q) * (0.45 + 0.55 * q), at))
    at += 0.09 - 0.02 * q
save('aluminum_pass', swell(mix((warp(mix(*blades), 1.4, 1.4, 1.05, 0.95), 0), (even(swing(whoosh, 0, 0.7, 0.5, 0.25)) * 0.7, 0.05)), 0.2, 0.25))
