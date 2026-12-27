"""Makes the sounds of the invar ones: python art/invar_sounds.py ENGRAVING CIRCLE ROBOT BELLOWS STEAM FIRE LAVA SWORD WING

Needs numpy, scipy and soundfile. All nine are CC0 recordings from freesound.org, in any format that soundfile reads: ENGRAVING by vintprox, /s/432286,
CIRCLE by Ari_Glitch, /s/432287, ROBOT by Glitchedtones, /s/375943, BELLOWS by lensson, /s/368498, STEAM by pengo_au, /s/90143, FIRE by danielpodlovics,
/s/530355, LAVA by eyoudell, /s/385166, SWORD by XfiXy8, /s/467291, and WING by TurboFool, /s/561009. The rolling and the note in the steam are made
from scratch.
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


def ringing(tone, seconds, lasts, click):
    """A small bar of metal that is struck."""
    t = time(seconds)
    y = np.zeros_like(t)
    for ratio, much in ((1, 1), (2.756, 0.55), (5.404, 0.3), (8.933, 0.16)):
        for off in (0.9988, 1.0012):
            y += much * np.sin(2 * np.pi * tone * ratio * off * t + random.uniform(0, 2 * np.pi)) * np.exp(-t / (lasts / ratio ** 0.8))
    return fade(y + 4 * click * band(random.normal(size=len(t)) * np.exp(-t / 0.004), 1500, 12000), 0.001, seconds * 0.3)


def engraved(engraving, seconds):
    """For small signs and big ones: it goes over the loud part twice if once is not enough."""
    whole = part(engraving, 0.12, 2.2, 0.03, 0.3, 1.1)
    if seconds <= 1.5:
        return fade(part(engraving, 0.55, 2.15, 0.03, 0.05, 1.1)[:int(seconds * SR)], 0.03, 0.2)
    if seconds > len(whole) / SR:
        first = part(engraving, 0.12, 1.25, 0.03, 0.06, 1.1)
        rest = part(engraving, 0.4, 2.2, 0.06, 0.3, 1.1)
        whole = mix((first, 0), (rest, len(first) / SR - 0.06))
    return fade(whole[:int(seconds * SR)], 0.03, 0.2)


def side():
    """The cube comes down on one of its sides."""
    knock = band(random.normal(size=int(0.06 * SR)), 200, 1800) * np.exp(-time(0.06) / 0.012)
    return faster(mix((0.65 * even(ringing(1150 * random.uniform(0.9, 1.12), 0.25, 0.07, 0.8)), 0), (0.85 * even(knock), 0)), 0.95)


def beat(wing, speed):
    air = band(random.normal(size=int(0.45 * SR)), 90, 700) * np.sin(np.pi * np.clip(time(0.45) / 0.4, 0, 1)) ** 2
    return mix((faster(even(part(wing, 0.05, 0.5, 0.02, 0.15)), speed), 0), (0.7 * even(air), 0.06))


def save(name, x, low=85):
    x = band(np.concatenate([x, np.zeros(int(0.02 * SR))]), low, 14500)
    x = np.tanh(x / loud(x) * 0.2 / 0.92) * 0.92
    sf.write(f'{OUT}/{name}.ogg', np.concatenate([x, np.zeros(int(0.03 * SR))]), SR, format='OGG', subtype='VORBIS', compression_level=0.3)


recordings = [load(path) for path in sys.argv[1:]]
engraving, circle, robot, bellows, steam, fire, lava, sword, wing = recordings
for name, seconds in (('short', 1.35), ('middle', 1.8), ('long', 2.4)):
    save(f'invar_carve_{name}', engraved(engraving, seconds))
save('invar_rune', part(circle, 0, 1.65, 0.01, 0.3, 1.2))
save('invar_change', part(robot, 0, 1, 0.005, 0.15))
# It breathes faster and faster.
save('invar_bellows_long', part(bellows, 0.12, 1.8, 0.02, 0.25), 50)
save('invar_bellows_middle', part(bellows, 0.14, 1.12, 0.02, 0.3), 50)
save('invar_bellows_short', part(bellows, 0.2, 0.72, 0.02, 0.2), 50)
save('invar_hatch', mix((even(struck(steam, 0, 0.3, 1.1, 0.7, 0.6)), 0), (0.6 * even(ringing(523, 1.2, 0.4, 0.25)), 0), (0.4 * even(ringing(1046, 0.8, 0.25, 0.25)), 0.1)))
for number in range(1, 5):
    save(f'invar_roll_{number}', side())
save('invar_blast', faster(struck(fire, 0, 0.3, 0.5, 1, 0.2, 0.03), 0.95))
save('invar_dip', struck(lava, 3.3, 3.7, 0.4, 0.7, 0.18))
save('invar_draw', struck(sword, 0.1, 0.4, 1, 0.75, 0.45))
for number, speed in enumerate((1, 1.07, 0.96), 1):
    save(f'invar_fan_{number}', beat(wing, speed), 50)
