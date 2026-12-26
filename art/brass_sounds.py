"""Makes the instruments of the brass ones: python art/brass_sounds.py TRIANGLE HARP GUITAR

Needs numpy, scipy and soundfile. All three are CC0 recordings from freesound.org, in any format that soundfile reads: TRIANGLE by cabled_mess,
/s/349504, HARP by tarane468, /s/347626, and GUITAR by mealticketalex, /s/677237. The flute, the whistle, the alarm and the hum are made from scratch.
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


def noise(t):
    return random.normal(size=len(t))


def time(seconds):
    return np.arange(int(seconds * SR)) / SR


def wave(frequency):
    """A sine whose frequency may change along the way."""
    return np.sin(2 * np.pi * np.cumsum(frequency) / SR)


def fade(x, rise, fall):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / rise, 0, 1) * np.clip((t[-1] - t) / fall, 0, 1) ** 1.3


def struck(x, begin, end, seconds, speed=1.0):
    """From just before something is struck in that part."""
    part = x[int(begin * SR):int(end * SR)]
    window = int(0.003 * SR)
    loud = np.convolve(part * part, np.ones(window) / window, 'same')
    x = x[max(0, int(begin * SR) + int(np.argmax(loud > 0.25 * loud.max())) - window):]
    x = np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x)[:int(seconds * SR)]
    return fade(x, 0.0015, seconds * 0.45)


def pipe(tone, seconds, breath, chiff, overtones):
    """A pipe that is blown: a puff at first, and breath in it all the time."""
    t = time(seconds)
    y = sum(loud * wave(tone * part * (1 - 0.02 * np.exp(-t / 0.02))) for part, loud in enumerate(overtones, 1))
    n = noise(t)
    y += 3 * breath * band(n, tone * 0.8, min(tone * 4, 12000)) + 3 * chiff * band(n, tone * 1.5, min(tone * 6, 13000)) * np.exp(-t / 0.025)
    return y * (1 - np.exp(-t / 0.012)) * np.exp(-np.clip(t - seconds + 0.12, 0, 1) / 0.035)


def whistle(seconds, *tones):
    """A steam whistle: all tones at once, a little too low at first."""
    t = time(seconds)
    dip = 1 - 0.06 * np.exp(-t / 0.05)
    y = sum(wave(tone * (dip + 0.004 * np.sin(2 * np.pi * 6 * t))) + 0.3 * wave(tone * 2 * dip) for tone in tones)
    return fade(y + 2.2 * band(noise(t), 1500, 9000), 0.03, 0.22)


def stroke(tone, seconds, rings):
    """A small bell of thin metal. Where each of its waves begins makes a difference, so that is no accident."""
    t = time(seconds)
    y = np.zeros_like(t)
    begins = iter((4.40, 2.00, 0.33, 1.01, 4.91, 3.23, 3.20, 2.21, 2.83, 3.29))
    for part, loud in ((1, 1), (1.5, 0.4), (2.02, 0.6), (2.9, 0.5), (4.1, 0.35)):
        for off in (0.998, 1.002):
            y += loud * np.sin(2 * np.pi * tone * part * off * t + next(begins)) * np.exp(-t / (rings / part ** 0.8))
    return fade(y + 1.6 * band(noise(t) * np.exp(-t / 0.004), 1500, 12000), 0.001, seconds * 0.3)


def alarm(x, strokes, apart):
    y = np.zeros(int((strokes - 1) * apart * SR) + len(x))
    for i in range(strokes):
        at = int(i * apart * SR)
        y[at:at + len(x)] += x * (1 - 0.06 * i) * (0.82 if i % 2 else 1)
    return y


def loud(x):
    window = int(0.04 * SR)
    return np.sqrt(np.convolve(x ** 2, np.ones(window) / window, 'same').max())


def save(name, x, low=85, loop=False, level=0.2):
    if loop:
        # Three times, so that the filter is in the same state at both ends.
        x = band(np.tile(x, 3), low, 14500)[len(x):2 * len(x)]
    else:
        x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * level / 0.92) * 0.92
    if not loop:
        x = np.concatenate([x, np.zeros(int(0.03 * SR))])
    sf.write(f'{OUT}/{name}.ogg', x, SR, format='OGG', subtype='VORBIS', compression_level=0.3)


triangle, harp, guitar = map(load, sys.argv[1:])
save('brass_chime', struck(triangle, 0, 0.4, 1.3, 0.62))
# Two pipes that are a little out of tune, and one an octave above.
STEAM = (1, 0.6, 0.75, 0.19, 0.135)
save('brass_flute', pipe(735, 0.32, 0.18, 0.9, STEAM) + 0.8 * pipe(741.5, 0.32, 0.05, 0, STEAM) + 0.35 * pipe(1480, 0.32, 0.02, 0, (1, 0.32, 0.4, 0.1, 0.07)))
save('brass_whistle', whistle(0.95, 988, 1175, 1480))
save('brass_bell', alarm(stroke(1180, 1.1, 0.4), 7, 0.095), 60)
save('brass_harp', struck(harp, 0, 0.3, 1.8, 0.95))
save('brass_snap', struck(guitar, 1.5, 2, 0.9))
t = time(0.55)
save('brass_tighten', fade(wave(180 + 420 * (t / 0.55) ** 2) * (0.3 + 0.7 * t / 0.55) * (1 + 0.6 * np.sign(wave(20 + 40 * t))), 0.02, 0.05), 40)
# Two tuning forks that beat against each other. All of it fits into two seconds a whole number of times, so it can go on forever.
t = time(2)
y = sum(np.sin(2 * np.pi * tone * t + i) * much for i, (tone, much) in enumerate(((220, 1), (223.5, 1), (440, 0.5), (447, 0.5), (1381, 0.22), (1393, 0.22), (110, 0.6))))
# Louder than the rest, as nobody is supposed to stand it.
save('brass_thrum', np.tanh(y / np.abs(y).max() * 2.2) * (1 + 0.35 * np.sin(2 * np.pi * 13 * t)), 40, loop=True, level=0.32)
