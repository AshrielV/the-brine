"""Makes the bonk of a copper rod: python art/copper_bonk.py RECORDING (needs numpy, scipy and soundfile)

RECORDING is a CC0 recording by Harrisando, freesound.org/s/466202, in any format that soundfile reads.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity/copper_bonk.ogg')


def loudness(x, seconds):
    window = int(seconds * SR)
    return np.convolve(x, np.ones(window) / window, 'same')


x, rate = sf.read(sys.argv[1], always_2d=True)
common = np.gcd(rate, SR)
x = resample_poly(x.mean(1), SR // common, rate // common)
# From just before the loudest hit, ringing out within half a second.
level = loudness(np.abs(x), 0.002)
start = int(level.argmax())
while start > 0 and level[start] > 0.06 * level.max(): start -= 1
x = x[max(0, start - 40):][:SR // 2]
t = np.arange(len(x)) / SR
x = x * np.clip((t[-1] - t) / 0.175, 0, 1) ** 1.5
x = sosfilt(butter(2, [85, 14000], 'band', fs=SR, output='sos'), x)
x = np.tanh(x / np.sqrt(loudness(x ** 2, 0.05).max()) * 0.2 / 0.92) * 0.92
sf.write(OUT, np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS')
