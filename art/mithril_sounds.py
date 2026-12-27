"""Makes the sounds of the mithril ones: python art/mithril_sounds.py CLANG RUSH MISSILE CHIMES IMPACT SHOCK

Needs numpy, scipy and soundfile. All six are CC0 recordings from freesound.org, in any format that soundfile reads: CLANG by ethanchase7744,
/s/439538, RUSH by d4nhardt, /s/688551, MISSILE by spookymodem, /s/249817, CHIMES by 13712885766, /s/789596, IMPACT by
CogFireStudios, /s/547042, and SHOCK by qubodup, /s/814053. The jab, the ringing of the broken guard and the sound of its return are made from scratch.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
# The guard is down for this many seconds.
DOWN = 5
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


def struck(x, begin, end, seconds, speed, fall, before=0.003):
    """From just before the loudest moment in that part."""
    piece = x[int(begin * SR):int(end * SR)]
    window = int(0.003 * SR)
    power = np.convolve(piece * piece, np.ones(window) / window, 'same')
    x = x[max(0, int(begin * SR) + int(np.argmax(power > 0.25 * power.max())) - int(before * SR)):]
    return fade(faster(x, speed)[:int(seconds * SR)], 0.0015, fall)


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


def ting(tone, seconds, lasts, click=0.4):
    """A thin rod of a light metal that is struck."""
    t = time(seconds)
    y = np.zeros_like(t)
    for ratio, much in ((1, 1), (1.51, 0.5), (2.32, 0.45), (3.07, 0.3), (4.6, 0.2)):
        for off in (0.9988, 1.0012):
            y += much * np.sin(2 * np.pi * tone * ratio * off * t + random.uniform(0, 2 * np.pi)) * np.exp(-t / (lasts / ratio ** 0.8))
    return fade(y + 4 * click * band(random.normal(size=len(t)) * np.exp(-t / 0.004), 1500, 12000), 0.001, seconds * 0.3)


def needle():
    t = time(0.12)
    air = band(random.normal(size=len(t)), 2500, 11000) * np.sin(np.pi * t / 0.12) ** 3
    return mix((even(fade(air, 0.01, 0.02)), 0), (0.7 * even(ting(2637, 0.5, 0.09, 0.6)), 0.085))


def plate(tone, lasts=3.4):
    t = time(DOWN)
    y = np.zeros_like(t)
    for ratio, much in ((1, 1), (1.483, 0.6), (2.29, 0.5), (3.31, 0.3), (4.71, 0.2)):
        for off in (-1, 1):
            y += much * np.sin(2 * np.pi * tone * ratio * (1 + off * 0.0022 / ratio) * t + random.uniform(0, 2 * np.pi)) * np.exp(-t / (lasts / ratio ** 0.5))
    return y


def warbling(x):
    """Louder and softer, and a little higher and lower, and all of that slower and slower."""
    t = np.arange(len(x)) / SR
    rate = 3.2 + 4.3 * np.exp(-t / 1.6)
    phase = 2 * np.pi * np.cumsum(rate) / SR
    x = np.interp(np.arange(len(x)) + 0.006 * SR * np.sin(phase) / (2 * np.pi * rate), np.arange(len(x)), x)
    return fade(x * (1 - 0.75 * (0.5 - 0.5 * np.cos(phase)) * np.clip(t / 0.25, 0, 1)), 0.001, 0.5)


def rise():
    """A ting backwards, and then two of them forwards."""
    back = fade(ting(1319, 0.55, 0.2, 0)[::-1], 0.02, 0.01)
    return mix((0.7 * even(back), 0), (even(ting(1319, 1.1, 0.35)), 0.52), (0.6 * even(ting(1976, 1, 0.3)), 0.56))


def save(name, x, low=85):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * 0.2 / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS', compression_level=0.3)


clang, rush, missile, chimes, impact, shock = [load(path) for path in sys.argv[1:]]
save('mithril_parry', struck(clang, 0.3, 0.7, 1, 1, 0.45))
save('mithril_jab', needle())
save('mithril_broken', mix((even(warbling(plate(587))), 0), (even(struck(clang, 0.3, 0.7, 1, 0.7, 0.45)), 0)))
save('mithril_restored', rise())
dash = part(rush, 0.2, 0.66, 0.02, 0.12, 1.1)
save('mithril_dash', dash)
# The blaze takes longer for it.
save('mithril_sweep', fade(faster(dash, 0.62), 0.005, 0.12))
save('mithril_spark', part(missile, 0.38, 1.75, 0.02, 0.5, 1.25), 120)
save('mithril_cleanse', faster(part(chimes, 0, 1.04, 0.01, 0.3), 0.8))
save('mithril_impale', struck(impact, 0, 0.2, 1.1, 0.85, 0.5), 50)
save('mithril_pulse', part(shock, 0, 0.7, 0.004, 0.4, 1.2), 45)
save('mithril_flash', faster(part(shock, 0, 2.2, 0.002, 1, 1.15), 0.9))
