"""Makes the sounds of the uranium ones: python art/uranium_sounds.py PICKAXE DARK CANNON BONES EXPLOSION

Needs numpy, scipy and soundfile. All five are CC0 recordings from freesound.org, in any format that soundfile reads: PICKAXE by NoisyRedFox,
/s/760567, DARK by Qvantor, /s/886827, CANNON by zombiefish17, /s/404851, BONES by rydra_wong, /s/621977, and EXPLOSION by qubodup, /s/741174.
What is left of somebody after the beam is made from scratch.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, lfilter, resample_poly, sosfilt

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


def level(x, seconds):
    """As loud everywhere as it is on average over so many seconds."""
    share = 1 - np.exp(-1 / (seconds * SR))
    power = np.sqrt(lfilter([share], [1, share - 1], x * x)) + 1e-4
    return x / np.maximum(power, power.max() * 0.05)


def longer(x, times, grain):
    """It takes longer and does not get any lower: small pieces, each laid where it goes on from the last one as smoothly as possible."""
    size, step = int(grain * SR), int(grain * SR) // 4
    window, count = np.hanning(size), int(len(x) * times)
    y, weight, last = np.zeros(count + size), np.zeros(count + size), None
    x = np.concatenate([x, np.zeros(size * 2)])
    for at in range(0, count, step):
        begin = int(at / times)
        if last is not None:
            wanted = x[last + step:last + step + size // 2]
            begin = max(range(max(0, begin - size // 4), begin + size // 4, 24), key=lambda i: float(np.dot(wanted, x[i:i + len(wanted)])) if i + len(wanted) <= len(x) else -1)
        piece = x[begin:begin + size]
        y[at:at + len(piece)] += piece * window[:len(piece)]
        weight[at:at + len(piece)] += window[:len(piece)]
        last = begin
    return (y / np.maximum(weight, 0.3))[:count]


def growing(x, seconds, low, power, rise, fall):
    """Louder and louder, for exactly that long."""
    x = np.concatenate([x, np.zeros(int(seconds * SR))])[:int(seconds * SR)]
    return fade(x * (low + (1 - low) * np.linspace(0, 1, len(x)) ** power), rise, fall)


def ash():
    """Something is gone at once, and what is left of it trickles to the ground."""
    t = time(1.6)
    noise = lambda low, high: band(random.normal(size=len(t)), low, high)
    crumbs = noise(3500, 12000) * (random.random(len(t)) > 0.55) * np.exp(-t / 0.45) * np.clip(t / 0.05, 0, 1)
    thud = np.sin(2 * np.pi * (60 * t + 2 * (1 - np.exp(-t / 0.03)))) * np.exp(-t / 0.1)
    return mix((even(noise(250, 3500) * np.exp(-t / 0.16)), 0), (0.8 * even(thud), 0), (0.5 * even(crumbs), 0.02))


def save(name, x, low=85, volume=0.2, long=False):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * volume / 0.92) * 0.92
    x = np.concatenate([x, np.zeros(int(0.03 * SR))])
    with sf.SoundFile(f'{OUT}/{name}.ogg', 'w', SR, 1, format='OGG', subtype='VORBIS', compression_level=0.6 if long else 0.3) as file:
        # All at once is too much for some versions of the library.
        for begin in range(0, len(x), SR):
            file.write(x[begin:begin + SR])


pickaxe, dark, cannon, bones, explosion = [load(path) for path in sys.argv[1:]]
save('uranium_tap', struck(pickaxe, 0, 0.1, 0.16, 1, 0.07), 120)
# As long as the light grows, and as long as it takes to blow up.
save('uranium_charge', growing(level(dark[int(1.75 * SR):int(4.3 * SR)], 0.3), 2.5, 0.12, 1.6, 0.03, 0.06))
save('uranium_beam', struck(cannon, 0, 0.2, 1.6, 1.05, 0.72), 45, 0.25)
save('uranium_vaporize', ash())
save('uranium_drag', part(bones, 0, 0.62, 0.002, 0.12), 110)
save('uranium_meltdown', growing(longer(level(dark[int(0.3 * SR):int(4.3 * SR)], 0.4), 2.15, 0.12), 8.5, 0.3, 1.4, 0.15, 0.05), long=True)
save('uranium_blast', fade(explosion[:int(7 * SR)], 0.001, 2.8), 28, 0.28, long=True)
