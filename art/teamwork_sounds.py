"""Makes the sounds of what the metals do together: python art/teamwork_sounds.py TRUMPET SAW BLADE STEAM

Needs numpy, scipy and soundfile. All four are CC0 recordings from freesound.org, in any format that soundfile reads: TRUMPET by sgossner, /s/374142,
SAW by NikoletB, /s/846421, BLADE by a user who is gone, /s/320521, and STEAM by sniperous, /s/365071. The ringing in the ears is made from scratch.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
random = np.random.default_rng(7)


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=SR, output='sos'), x)


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def part(x, begin, end, rise, fall, speed=1.0):
    x = x[int(begin * SR):int(end * SR)]
    return fade(np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x), rise, fall)


def loud(x):
    window = int(0.04 * SR)
    return np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max())


def even(x):
    return x / loud(x) * 0.2


def both(x, y):
    x, y = [np.concatenate([z, np.zeros(max(len(x), len(y)) - len(z))]) for z in (x, y)]
    return x + y


def ringing(seconds):
    """Two high tones that rub against each other, and some rumble that is soon gone."""
    t = np.arange(int(seconds * SR)) / SR
    tones = np.sin(2 * np.pi * 5230 * t) + 0.8 * np.sin(2 * np.pi * 5236.5 * t) + 0.35 * np.sin(2 * np.pi * 7480 * t)
    x = 0.8 * even(tones) + 0.8 * even(band(random.normal(size=len(t)), 90, 420) * np.exp(-t / 0.9))
    return fade(x * (1 - np.linspace(0, 1, len(x))) ** 1.1, 0.03, 1.2)


def save(name, x, low=85, volume=0.2):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * volume / 0.92) * 0.92
    with sf.SoundFile(f'{OUT}/{name}.ogg', 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=0.3) as file:
        # All at once is too much for some versions of the library.
        for begin in range(0, len(x), SR):
            file.write(x[begin:begin + SR])


trumpet, saw, blade, steam = [load(path) for path in sys.argv[1:]]
# It has to be in tune with the flute of the brass ones, 367.5 Hz.
save('copper_trumpet', part(trumpet, 0.02, 0.5, 0.004, 0.16, 367.5 / 394.2), 160)
save('tin_trance', part(saw, 0.75, 3.6, 0.05, 0.5))
save('invar_weapon', both(even(part(blade, 0.03, 2.4, 0.002, 1.0)), 0.3 * even(part(steam, 0.5, 2.0, 0.02, 1.1))))
save('uranium_whine', ringing(4.5), volume=0.11)
