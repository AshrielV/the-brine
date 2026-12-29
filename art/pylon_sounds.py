"""Makes the sounds of the zinc and invar blazes in pylons: python art/pylon_sounds.py ICE ROBOT

Needs numpy, scipy and soundfile. Both are CC0 recordings from freesound.org, in any format that soundfile reads: ICE by j_p_higgins, /s/262635, and
ROBOT by Jerimee, /s/521775.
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


def part(x, begin, end, rise, fall):
    x = x[int(begin * SR):int(end * SR)]
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def hit(x, begin, end, length):
    """The first blow between these two, from right before it, in seconds."""
    some, window = x[int(begin * SR):int(end * SR)], int(0.003 * SR)
    power = np.convolve(some * some, np.ones(window) / window, 'same')
    start = max(0, int(begin * SR) + int(np.argmax(power > 0.25 * power.max())) - window)
    return part(x[start:], 0, length, 0.0015, length * 0.45)


def loud(x):
    window = int(0.04 * SR)
    return np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max())


def save(name, x, low):
    x = sosfilt(butter(2, [low, 14500], 'band', fs=SR, output='sos'), np.concatenate([x, np.zeros(int(0.02 * SR))]))
    x = np.tanh(x / loud(x) * 0.2 / 0.92) * 0.92
    with sf.SoundFile(f'{OUT}/{name}.ogg', 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=0.3) as file:
        # All at once is too much for some versions of the library.
        for begin in range(0, len(x), SR):
            file.write(x[begin:begin + SR])


ice, robot = [load(path) for path in sys.argv[1:]]
# One sharp crack, and a small one right after it.
crack, small = hit(ice, 0.45, 0.7, 0.3), hit(ice, 0.05, 0.2, 0.12)
crack = crack / loud(crack)
at = int(0.075 * SR)
crack[at:at + len(small)] += small / loud(small) * 0.55
save('zinc_char', crack, 160)
save('invar_cry', part(robot, 0.26, 1.0, 0.01, 0.08), 180)
