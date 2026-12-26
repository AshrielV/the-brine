"""Makes the ping of the nickel ones, the crackle of their tethers, and the ring and the throw of the nickel blaze:
python art/nickel_sounds.py SHINE FIELD MACHINE RAILGUN

Needs numpy, scipy and soundfile. All four are CC0 recordings from freesound.org, in any format that soundfile reads: SHINE by WhiteFire43,
/s/641389, FIELD by emadb, /s/743979, MACHINE by StavSounds, /s/701702, and RAILGUN by Qvantor, /s/881261.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
# How low sounds.json plays the ring, and how long that runs, NickelBlaze.CHARGE.
RING_PITCH, RING = 0.7, 0.92


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=SR, output='sos'), x)


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def loudest(x, begin, end, seconds, before):
    """From just before the loudest moment in that part."""
    part = x[int(begin * SR):int(end * SR)]
    window = int(0.01 * SR)
    start = int(begin * SR) + int(np.convolve(part ** 2, np.ones(window) / window, 'same').argmax()) - int(before * SR)
    return x[max(0, start):][:int(seconds * SR)]


def warp(x, *speeds):
    """Plays it at speeds that change along the way: evenly spaced stops over its length."""
    speed = np.interp(np.linspace(0, 1, len(x)), np.linspace(0, 1, len(speeds)), speeds)
    at = np.concatenate([[0], np.cumsum(1 / speed)])
    return np.interp(np.interp(np.arange(0, at[-1]), at, np.arange(len(x) + 1)), np.arange(len(x)), x)


def climb(x, seconds, low, high):
    """Higher and higher, and louder and louder."""
    x = np.resize(x, int(seconds * SR * (low + high) / 2 * 1.08))
    y = warp(x, low, low + (high - low) * 0.35, high)[:int(seconds * SR)]
    return fade(y * (0.35 + 0.65 * np.linspace(0, 1, len(y)) ** 1.3), 0.04, 0.05)


def save(name, x):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), 85, 14500)
    window = int(0.04 * SR)
    x = np.tanh(x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * 0.2 / 0.92) * 0.92
    # Better than usual, as crackling is almost nothing but noise.
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS', compression_level=0.1)


shine, field, machine, railgun = map(load, sys.argv[1:])
save('nickel_ping', fade(loudest(shine, 2, 3.4, 1.5, 0.35), 0.15, 0.7))
# Out it gets higher and higher, and back it goes the other way around.
field = band(field, 150, 9000)[int(1.3 * SR):int(1.95 * SR)]
save('nickel_reach', fade(warp(field, 0.7, 1.3), 0.012, 0.12))
save('nickel_retract', fade(warp(field[::-1], 1.3, 0.7), 0.03, 0.08))
save('nickel_ring', climb(machine[int(0.2 * SR):], RING * RING_PITCH, 1.2, 2.2))
save('nickel_hurl', fade(loudest(railgun, 0, 1, 0.9, 0.03), 0.004, 0.5))
