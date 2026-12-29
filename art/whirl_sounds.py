"""Makes the whirl of lead and the angry buzz of the aluminum blaze: python art/whirl_sounds.py BULLROARER BUMBLEBEE

Needs numpy, scipy and soundfile. Both are CC0 recordings from freesound.org, in any format that soundfile reads: BULLROARER by tubbers, /s/269049, and
BUMBLEBEE by Breviceps, /s/466795.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, lfilter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
RANDOM = np.random.default_rng(7)


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=SR, output='sos'), x)


def speed(x, factor):
    return np.interp(np.arange(0, len(x) - 1, factor), np.arange(len(x)), x)


def loudest(x, length, factor, low):
    """The loudest part that lasts for so many seconds once it is played at this speed."""
    window = min(int(length * factor * SR), len(x) - 3)
    total = np.concatenate([[0], np.cumsum(band(x, low, 12000) ** 2)])
    start = int((total[window:] - total[:-window]).argmax())
    return speed(x[start:start + window + 2], factor)


def flat(x):
    """The same loudness all along."""
    k = 1 - np.exp(-1 / (0.03 * SR))
    power = np.sqrt(lfilter([k], [1, k - 1], x * x))
    return x / (power + 0.15 * power.max())


def swell(x):
    """Comes and goes without a blow."""
    return x * np.sin(np.pi * np.linspace(0, 1, len(x))) ** 1.5


def fades(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def norm(x):
    window = int(0.04 * SR)
    return x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * 0.2


def mix(*parts):
    y = np.zeros(max(int(at * SR) + len(x) for x, at in parts))
    for x, at in parts:
        y[int(at * SR):int(at * SR) + len(x)] += x
    return y


def air(length, low, high):
    """Noise whose pitch rises and sinks, as when something heavy goes past."""
    noise = RANDOM.normal(size=int(length * SR))
    center = low * (high / low) ** np.sin(np.pi * np.linspace(0, 1, len(noise)))
    return sum(band(noise, f * 0.85, f * 1.18) * np.exp(-(np.log2(f / center) * 1.2) ** 2) for f in np.geomspace(low * 0.7, high * 1.5, 14))


def bend(x, begin, end):
    """Its speed goes from one to the other."""
    at = np.cumsum(np.linspace(begin, end, len(x)))
    return np.interp(at[at < len(x) - 1], np.arange(len(x)), x)


def tile(x, length, seam=441):
    while len(x) < length * SR:
        x = np.concatenate([x[:-seam], x[-seam:] * np.linspace(1, 0, seam) + x[:seam] * np.linspace(0, 1, seam), x[seam:]])
    return x


def save(name, x, low, high):
    x = norm(band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, high))
    x = np.tanh(x / 0.92) * 0.92
    with sf.SoundFile(f'{OUT}/{name}.ogg', 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=0.3) as file:
        # All at once is too much for some versions of the library.
        for begin in range(0, len(x), SR):
            file.write(x[begin:begin + SR])


roarer, bee = [load(path) for path in sys.argv[1:]]
# One for each half turn. With some air, or small speakers would play next to nothing of it.
save('lead_whirl', mix((norm(swell(flat(loudest(roarer, 0.8, 0.8, 60)))), 0), (norm(swell(air(0.8, 160, 460))) * 0.4, 0)), 45, 3800)
# A short snap, and then a long one that gets louder and higher.
buzz = tile(flat(loudest(bee, 0.9, 0.9, 150)), 1.6)
snap = int(0.12 * SR)
rest = bend(buzz[int(snap * 0.5):], 0.85, 1.3)[:int(0.565 * SR)]
save('aluminum_buzz', mix((norm(fades(bend(buzz[:int(snap * 1.3)], 1.1, 1.25)[:snap], 0.006, 0.04)) * 0.75, 0),
                          (norm(fades(rest * np.linspace(0.45, 1, len(rest)), 0.01, 0.05)), 0.155)), 120, 14500)
