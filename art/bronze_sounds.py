"""Makes the parry and the snort of the bronze Flicker, the call and the deep bell of the bronze blaze, the clang that saves its monsters,
and the rasp of the bone blazes: python art/bronze_sounds.py SHIELD IRON TEMPLE HORSE GUIRO MONSTER

Needs numpy, scipy and soundfile. All six are CC0 recordings from freesound.org, in any format that soundfile reads: SHIELD by nekoninja,
/s/370203, IRON by Mrthenoronha, /s/371353, TEMPLE by tec_studio, /s/668647, HORSE by craigsmith, /s/479792, GUIRO by SamuelGremaud,
/s/517614, and MONSTER by ecfike, /s/132864. The bells that ring along are made from scratch.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, iirpeak, lfilter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
# What rings along in a body of bronze: how high, how long, and how loud.
BRONZE = [(330, 34, 1), (392, 38, 0.8), (655, 44, 0.9), (985, 50, 0.6), (1340, 54, 0.5), (2210, 60, 0.35)]
# The same for a bell, as parts of its tone.
BELL = [(0.5, 0.55), (1, 0.9), (1.19, 0.8), (1.5, 0.45), (2, 1), (2.51, 0.5), (2.66, 0.45), (3.01, 0.5), (4.1, 0.4), (5.4, 0.3), (6.8, 0.22), (8.2, 0.15)]


def load(path):
    x, rate = sf.read(path, always_2d=True)
    common = np.gcd(rate, SR)
    return resample_poly(x.mean(1), SR // common, rate // common)


def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=SR, output='sos'), x)


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def cut(x, begin, end, fall, speed):
    x = x[int(begin * SR):int(end * SR)]
    return fade(np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x), 0.004, fall)


def warp(x, *speeds):
    """Plays it at speeds that change along the way: evenly spaced stops over its length."""
    speed = np.interp(np.linspace(0, 1, len(x)), np.linspace(0, 1, len(speeds)), speeds)
    at = np.concatenate([[0], np.cumsum(1 / speed)])
    return np.interp(np.interp(np.arange(0, at[-1]), at, np.arange(len(x) + 1)), np.arange(len(x)), x)


def loudest(x, begin, end, seconds, speed=1):
    """From just before the loudest moment in that part."""
    part = x[int(begin * SR):int(end * SR)]
    window = int(0.004 * SR)
    start = int(begin * SR) + int(np.convolve(part ** 2, np.ones(window) / window, 'same').argmax()) - window
    x = x[max(0, start):]
    return (x if speed == 1 else warp(x, speed, speed))[:int(seconds * SR)]


def bell(tone, seconds, rings, bright, seed):
    """Cast bronze, struck: each part of its tone twice, so that it beats, and the high ones are gone first."""
    random = np.random.default_rng(seed)
    t = np.arange(int(seconds * SR)) / SR
    y = np.zeros_like(t)
    for part, loud in BELL:
        for side in (-1, 1):
            off = 1 + side * 0.0011 * random.uniform(0.6, 1.4)
            y += loud * (bright if part > 2.2 else 1) * np.sin(2 * np.pi * tone * part * off * t + random.uniform(0, 6.28)) * np.exp(-t / (rings / part ** 0.75))
    y += band(random.normal(size=len(t)) * np.exp(-t / 0.006), 900, 9000) * 2.4 * bright
    return fade(y, 0.0015, seconds * 0.35)


def ring_along(x, wet):
    """As if it had been breathed through bronze."""
    y = sum(loud * lfilter(*iirpeak(tone, long, fs=SR), x) for tone, long, loud in BRONZE)
    return (1 - wet) * x + wet * y / np.abs(y).max() * np.abs(x).max()


def level(x, loud=0.2):
    window = int(0.04 * SR)
    return x / np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max()) * loud


def together(*parts):
    """Sounds, each with how loud it is and when it begins."""
    y = np.zeros(max(int(at * SR) + len(x) for x, loud, at in parts))
    for x, loud, at in parts:
        y[int(at * SR):int(at * SR) + len(x)] += level(x) * loud
    return y


def save(name, x, low=85):
    x = np.tanh(level(band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)) / 0.92) * 0.92
    x = np.concatenate([x, np.zeros(int(0.03 * SR))])
    sf.write(f'{OUT}/{name}.ogg', x, SR, format='OGG', subtype='VORBIS', compression_level=0.3)


shield, iron, temple, horse, guiro, monster = map(load, sys.argv[1:])
save('bronze_clang', together((loudest(shield, 0, 0.3, 0.8), 1, 0), (bell(392, 1.3, 0.42, 0.8, 1), 0.4, 0)))
blow = loudest(shield, 0, 0.3, 0.6)
save('bronze_snort', together((ring_along(level(cut(horse, 24.15, 25, 0.3, 0.8)), 0.5), 1, 0), (blow, 0.75, 0.02), (blow, 0.75 * 0.45, 0.19)))
knock = loudest(iron, 1.5, 2.2, 0.6)
save('bronze_call', together((knock, 0.8, 0), (bell(294, 2.4, 1, 1, 7), 0.9, 0), (loudest(iron, 1.5, 2.2, 0.4), 0.3, 0.09)))
# One stroke. The blaze plays it four times.
save('bronze_toll', fade(warp(temple[int(0.03 * SR):int(1.9 * SR)], 0.55, 0.55), 0.004, 1.7), 45)
save('bronze_ward', together((loudest(shield, 0, 0.3, 0.4, 1.5), 1, 0), (bell(784, 0.8, 0.25, 0.8, 13), 0.5, 0)))
growl = level(cut(monster, 0.2, 1.1, 0.4, 1.1))
save('bone_rasp', together((fade(warp(guiro[int(1.15 * SR):int(1.65 * SR)], 0.6, 0.5), 0.01, 0.2), 0.8, 0), (fade(band(growl, 500, 6000), 0.05, 0.4), 0.6, 0.05)))
