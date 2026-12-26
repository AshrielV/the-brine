"""Makes the lightning of the electrum Flicker, the blip as they vanish, and the creaking rods of the electrum blaze:
python art/electrum_sounds.py SPARK BLIP CREAK

Needs numpy, scipy and soundfile. All three are CC0 recordings from freesound.org, in any format that soundfile reads: SPARK by
The_Chemical_Workshop, /s/403252, BLIP by MichellePamelaLyons, /s/135513, and CREAK by ingudios, /s/119468.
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


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def loudest(x, begin, end, seconds):
    """From just before the loudest moment in that part."""
    x = x[int(begin * SR):int(end * SR)]
    window = int(0.01 * SR)
    start = int(np.convolve(x ** 2, np.ones(window) / window, 'same').argmax()) - int(0.02 * SR)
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
    x = sosfilt(butter(2, [85, 14500], 'band', fs=SR, output='sos'), np.concatenate([x, np.zeros(int(0.02 * SR))]))
    window = int(0.04 * SR)
    x = np.tanh(x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * 0.2 / 0.92) * 0.92
    # Better than usual, as sparks are almost nothing but noise.
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS', compression_level=0.1)


spark, blip, creak = map(load, sys.argv[1:])
save('electrum_zap', fade(loudest(spark, 0.6, 1.3, 0.5), 0.003, 0.25))
save('electrum_blink', fade(blip[:int(0.7 * SR)], 0.003, 0.4))
# As long as the rods shake, ElectrumBlaze.CHARGE.
save('electrum_creak', climb(fade(creak[int(0.75 * SR):int(2.35 * SR)], 0.004, 0.02), 1.5, 0.75, 1.5))
