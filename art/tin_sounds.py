"""Makes the sounds of the tin rods and the shriek of the tin blaze: python art/tin_sounds.py KNOCK TUMBLE

Needs numpy, scipy and soundfile. KNOCK is a CC0 recording by nickronk123, freesound.org/s/489767, and TUMBLE one by
BenParamoreAudio, freesound.org/s/874532, both in any format that soundfile reads. The shriek needs no recording.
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


def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=SR, output='sos'), x)


def loudness(x, seconds):
    window = int(seconds * SR)
    return np.convolve(x, np.ones(window) / window, 'same')


def save(name, x, level):
    x = band(x, 85, 14500)
    x = np.tanh(x / np.sqrt(loudness(x ** 2, 0.05).max()) * level / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS')


def knock(x):
    """The loudest hit near the beginning, from just before it."""
    x = x[int(0.1 * SR):int(0.4 * SR)]
    level = loudness(np.abs(x), 0.002)
    start = int(level.argmax())
    while start > 0 and level[start] > 0.08 * level.max(): start -= 1
    x = x[max(0, start - 30):][:int(0.16 * SR)]
    t = np.arange(len(x)) / SR
    return x * np.exp(-t / 0.06) * np.clip((t[-1] - t) / 0.048, 0, 1)


def tumble(x):
    """All of the hits, and the last ones die away."""
    x = x[int(0.03 * SR):int(1.5 * SR)]
    t = np.arange(len(x)) / SR
    return x * np.clip(t / 0.004, 0, 1) * np.clip((t[-1] - t) / 0.5, 0, 1) ** 1.3


def cry():
    """Tin crackles when it is bent. Here there are so many of these tiny cracks that they turn into a scream."""
    rng = np.random.default_rng(5)
    t = np.arange(int(1.5 * SR)) / SR
    pitch = np.interp(t, [0, 0.12, 0.5, 1.1, 1.5], [340, 690, 760, 640, 380]) * (1 + 0.03 * np.sin(2 * np.pi * 11 * t))
    cracks = np.flatnonzero(np.diff(np.floor(np.cumsum(pitch) / SR)) > 0)
    cracks = np.clip(cracks + rng.normal(0, 0.05 * SR / 600, len(cracks)).astype(int), 0, len(t) - 1)
    x = np.zeros_like(t)
    x[cracks] = rng.uniform(0.5, 1, len(cracks)) * rng.choice([1, 1, 1, -1], len(cracks))
    # What the metal adds to it.
    x = sum(loud * band(x, tone * 0.93, tone * 1.07) for tone, loud in ((1450, 1), (2350, 1.2), (3700, 0.9), (5600, 0.5)))
    return x * np.interp(t, [0, 0.05, 0.9, 1.5], [0, 1, 0.85, 0])


save('tin_roll', knock(load(sys.argv[1])), 0.16)
save('tin_scatter', tumble(load(sys.argv[2])), 0.2)
save('tin_shriek', cry(), 0.2)
