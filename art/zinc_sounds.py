"""Makes the snort of the zinc Flicker, and the rods and the cage of the zinc blaze: python art/zinc_sounds.py HORSE PAN RODS GATE

Needs numpy, scipy and soundfile. All four are CC0 recordings from freesound.org, in any format that soundfile reads: HORSE by
craigsmith, /s/479792, PAN by tomwilkinson, /s/568786, RODS by Zott820, /s/271170, and GATE by FartMuffin, /s/571419.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, iirpeak, lfilter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
# What rings along in zinc: pitch, sharpness, loudness.
ZINC = (612, 28, 1), (985, 34, 0.9), (1490, 40, 0.8), (2310, 46, 0.6), (3570, 50, 0.5), (5200, 50, 0.35)


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def cut(x, begin, end, fade):
    x = x[int(begin * SR):int(end * SR)]
    t = np.arange(len(x)) / SR
    return x * np.clip(t / 0.004, 0, 1) * np.clip((t[-1] - t) / fade, 0, 1) ** 1.3


def hit(x, begin, end, seconds, decay, speed=1):
    """The loudest hit in that part, from just before it."""
    x = x[int(begin * SR):int(end * SR)]
    window = int(0.002 * SR)
    level = np.convolve(np.abs(x), np.ones(window) / window, 'same')
    start = int(level.argmax())
    while start > 0 and level[start] > 0.08 * level.max(): start -= 1
    x = x[max(0, start - 30):]
    x = np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x)[:int(seconds * SR)]
    t = np.arange(len(x)) / SR
    return x * np.exp(-t / decay) * np.clip((t[-1] - t) / (seconds * 0.3), 0, 1)


def even(x, level):
    window = int(0.04 * SR)
    return x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * level


def ring(x, wet):
    """As if it came out of a metal pipe."""
    y = sum(loud * lfilter(*iirpeak(tone, sharp, fs=SR), x) for tone, sharp, loud in ZINC)
    return (1 - wet) * x + wet * y / np.abs(y).max() * np.abs(x).max()


def save(name, x):
    x = sosfilt(butter(2, [85, 14500], 'band', fs=SR, output='sos'), np.concatenate([x, np.zeros(int(0.02 * SR))]))
    x = np.tanh(even(x, 0.2) / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS')


horse, pan, rods, gate = map(load, sys.argv[1:])
snort, clang = ring(even(cut(horse, 24.15, 25, 0.3), 0.2), 0.35), even(hit(pan, 0.5, 1, 0.7, 0.16, 1.1), 0.2)
late = int(0.03 * SR)
both = np.zeros(max(late + len(snort), len(clang)))
both[late:late + len(snort)] += snort
both[:len(clang)] += 0.9 * clang
save('zinc_snort', both)
save('zinc_bat', hit(rods, 12.6, 13.4, 0.5, 0.12))
save('zinc_cage', cut(gate, 1.36, 2.5, 0.5))
