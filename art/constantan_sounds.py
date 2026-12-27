"""Makes the sounds of the constantan ones: python art/constantan_sounds.py LANDING FIELD WHOOSH DOWN DRAIN

Needs numpy, scipy and soundfile. All five are CC0 recordings from freesound.org, in any format that soundfile reads: LANDING by unfa, /s/584173,
FIELD by LilMati, /s/702771, WHOOSH by florianreichelt, /s/683101, DOWN by colorsCrimsonTears, /s/577960, and DRAIN by qubodup, /s/742835. The
squeeze, the buzz when something is hit, the shattering and the slam are made from scratch.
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


def time(seconds):
    return np.arange(int(seconds * SR)) / SR


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def faster(x, speed):
    return np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x)


def part(x, begin, end, rise, fall, speed=1.0):
    return fade(faster(x[int(begin * SR):int(end * SR)], speed), rise, fall)


def struck(x, begin, end, seconds, speed, fall, before):
    """From just before the loudest moment in that part."""
    piece = x[int(begin * SR):int(end * SR)]
    window = int(0.003 * SR)
    power = np.convolve(piece * piece, np.ones(window) / window, 'same')
    x = x[max(0, int(begin * SR) + int(np.argmax(power > 0.25 * power.max())) - int(before * SR)):]
    return fade(faster(x, speed)[:int(seconds * SR)], 0.0015, fall)


def sweep(frequency, seconds):
    """The phase of a tone, whose frequency depends on how much of the time is over."""
    return 2 * np.pi * np.cumsum(frequency(time(seconds) / seconds)) / SR


def noise(seconds, low, high):
    return band(random.normal(size=int(seconds * SR)), low, high)


def drive(x, much):
    return np.tanh(x / np.abs(x).max() * much) / np.tanh(much)


def loud(x):
    window = int(0.04 * SR)
    return np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max())


def even(x):
    return x / loud(x) * 0.2


def mix(*parts):
    """Sounds with the second at which they begin."""
    y = np.zeros(max(int(at * SR) + len(x) for x, at in parts))
    for x, at in parts:
        y[int(at * SR):int(at * SR) + len(x)] += x
    return y


def squeeze(seconds):
    """Force that is pressed together: a hum that only goes up."""
    phase = sweep(lambda u: 66 + 165 * u ** 2.2, seconds)
    y = np.sin(phase) + 0.5 * np.sin(2 * phase + 1) + 0.35 * np.sin(3.01 * phase) + 0.2 * np.sin(5.02 * phase)
    return fade(drive(y, 1.8) * np.linspace(0.35, 1, len(phase)), 0.03, 0.05)


def buzz():
    t = time(0.45)
    y = sum(np.sin(2 * np.pi * tone * t + 2.2 * np.sin(2 * np.pi * 61 * t) * np.exp(-t / 0.1)) for tone in (233, 466.5, 701))
    return fade(even(drive(y, 3) * np.exp(-t / 0.11)) + 0.7 * even(noise(0.45, 1800, 8000) * np.exp(-t / 0.012)), 0.001, 0.2)


# Frequency, volume and second of every little piece.
PIECES = ((3229, 0.60, 0.009), (3315, 0.66, 0.010), (3302, 0.83, 0.033), (820, 0.33, 0.043), (3249, 0.72, 0.056), (3380, 0.74, 0.057), (3228, 0.64, 0.058),
          (2281, 0.62, 0.074), (844, 0.57, 0.096), (1664, 0.39, 0.098), (1692, 0.52, 0.098), (1387, 0.33, 0.111), (2235, 0.62, 0.115), (1119, 0.64, 0.117),
          (1649, 0.63, 0.159), (1358, 0.40, 0.177), (3396, 0.41, 0.180), (1418, 0.47, 0.182), (1114, 0.35, 0.188), (1362, 0.33, 0.233), (837, 0.37, 0.246),
          (1686, 0.22, 0.260), (1379, 0.27, 0.283), (2228, 0.19, 0.336), (3384, 0.31, 0.468), (2782, 0.26, 0.766))


def piece(tone):
    t = time(0.35)
    y = np.zeros_like(t)
    for ratio, much in ((1, 1), (2.756, 0.55), (5.404, 0.3), (8.933, 0.16)):
        for off in (0.9988, 1.0012):
            y += much * np.sin(2 * np.pi * tone * ratio * off * t + random.uniform(0, 2 * np.pi)) * np.exp(-t / (0.07 / ratio ** 0.8))
    return fade(y + 2.4 * band(random.normal(size=len(t)) * np.exp(-t / 0.004), 1500, 12000), 0.001, 0.105)


def shatter():
    fall = sweep(lambda u: 700 * np.exp(-u * 4) + 70, 0.5)
    y = mix((even(mix(*((piece(tone) * much, at) for tone, much, at in PIECES))), 0), (0.7 * even(drive(np.sin(fall), 3) * np.exp(-time(0.5) / 0.12)), 0),
            (0.8 * even(noise(0.3, 2000, 12000) * np.exp(-time(0.3) / 0.03)), 0))
    return faster(fade(y[:int(1.3 * SR)], 0.001, 0.5), 0.7)


def slam():
    t = time(0.6)
    y = even(np.sin(sweep(lambda u: 44 + 130 * np.exp(-u * 14), 0.6)) * np.exp(-t / 0.13)) + 0.8 * even(noise(0.6, 300, 2600) * np.exp(-t / 0.035))
    return fade(mix((y, 0), (0.45 * even(buzz()), 0)), 0.001, 0.2)


def save(name, x, low=85):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * 0.2 / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS', compression_level=0.3)


landing, field, whoosh, down, drain = map(load, sys.argv[1:])
# The first one is as long as a Flicker takes, the other one as a blaze does.
save('constantan_squeeze', squeeze(0.88), 60)
save('constantan_raise', squeeze(0.52), 60)
save('constantan_spring', part(landing, 0, 1, 0.002, 0.5))
save('constantan_hit', buzz())
save('constantan_shatter', shatter(), 60)
save('constantan_rush', mix((0.7 * even(part(field, 0, 0.8, 0.06, 0.3, 1.6)), 0), (even(struck(whoosh, 0, 0.6, 0.6, 0.5, 0.3, 0.06)), 0.02)))
save('constantan_faint', part(down, 0, 0.88, 0.01, 0.1))
save('constantan_shrink', fade(part(drain, 0, 1.7, 0.01, 0.05)[::-1], 0.1, 0.05))
save('constantan_slam', slam(), 45)
