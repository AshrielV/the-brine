"""Makes the sounds of the Flicker: python art/flicker_sounds.py RECORDINGS (needs numpy, scipy and soundfile)

There are four sets of the sounds that a blaze has, from CC0 recordings and synthesized wind. PICK says which set each sound comes from.
RECORDINGS holds:
  staff/s01.wav ... s25.wav  "Fire Staff Sound Effects" by LEGIT Audio, opengameart.org/content/fire-staff-sound-effects
  src/fs_848457_14122564.ogg "Torch 3" by lfyaudio, freesound.org/s/848457
  src/fs_727387_14889307.ogg "Embers in a bread oven" by Sacha.Julien, freesound.org/s/727387
  src/fs_870180_15636277.ogg "Water Poured onto a Burning Fireplace" by bassimat, freesound.org/s/870180
The sounds of the ember fountain are fire_burst1 to 3 of Dry Twigs.
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, resample_poly, sosfilt, sosfiltfilt

SR = 44100
ROOT = sys.argv[1]
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
PICK = {'ambient': 'bellows', 'burn': 'torch', 'hurt': 'torch', 'death': 'bellows', 'shoot': 'hollow'}
FILES = {'torch': 'src/fs_848457_14122564.ogg', 'embers': 'src/fs_727387_14889307.ogg', 'steam': 'src/fs_870180_15636277.ogg'}
cache = {}


def load(name, start=0., dur=None, speed=1.):
    """A piece of a recording, slowed down or sped up like a tape."""
    if name not in cache:
        x, sr = sf.read(os.path.join(ROOT, FILES.get(name, f'staff/{name}.wav')), always_2d=True)
        g = np.gcd(sr, SR)
        cache[name] = resample_poly(x.mean(1), SR // g, sr // g)
    x = cache[name][int(start * SR):None if dur is None else int((start + dur * speed) * SR)]
    if speed != 1:
        x = np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x)
    return x if dur is None else fit(x, dur)


def band(x, lo=None, hi=None, order=2):
    if lo and hi: sos = butter(order, [lo, hi], 'band', fs=SR, output='sos')
    elif lo: sos = butter(order, lo, 'high', fs=SR, output='sos')
    else: sos = butter(order, hi, 'low', fs=SR, output='sos')
    return sosfilt(sos, x)


def fit(x, dur):
    n = int(dur * SR)
    return np.pad(x, (0, max(0, n - len(x))))[:n]


def curve(dur, *points):
    """Smooth line through (seconds, value) points."""
    t, v = zip(*points)
    line = np.interp(np.arange(int(dur * SR)) / SR, t, v)
    return sosfiltfilt(butter(2, 18, fs=SR, output='sos'), line)


def slow_noise(rng, n, rate):
    """Noise from about -1 to 1 that changes about `rate` times a second."""
    x = sosfiltfilt(butter(2, rate, fs=SR, output='sos'), rng.standard_normal(n + SR))[SR // 2:][:n]
    return x / (np.abs(x).max() + 1e-9)


def sputter(rng, n, rate, depth):
    """A flame that keeps catching and dropping: quick dips of uneven depth."""
    x = 0.5 + 0.5 * slow_noise(rng, n, rate)
    x = x ** 1.7
    x = x / x.max() * (0.75 + 0.25 * slow_noise(rng, n, rate * 0.25))
    return 1 - depth + depth * x * 1.6


def resonant(x, freq, q):
    """A band that follows `freq`: a state variable filter."""
    f = 2 * np.sin(np.pi * np.minimum(freq, 9000) / SR)
    out = np.empty_like(x)
    low = mid = 0.
    d = 1 / q
    for i, (s, c) in enumerate(zip(x.tolist(), f.tolist())):
        low += c * mid
        high = s - low - d * mid
        mid += c * high
        out[i] = mid
    return out * d


def wind(rng, dur, freq, q=1.4, hiss=0.12):
    """Air: noise around a moving pitch with a little hiss above it."""
    n = int(dur * SR)
    white = rng.standard_normal(n + 2000)
    pink = sosfilt(butter(1, 500, fs=SR, output='sos'), white) * 3 + white * 0.15
    freq = freq * (1 + 0.10 * slow_noise(rng, n, 5))
    return resonant(pink[2000:], freq, q) + hiss * band(white[2000:], 1300, 5500, 1)


def ring(x, delays, feedback, mix):
    """The hollow, metallic edge that a blaze's breath has, from short feedback delays."""
    out = np.zeros_like(x)
    for d in delays:
        n = int(d * SR)
        y = x.copy()
        for i in range(n, len(y), n):
            y[i:i + n] += feedback * y[i - n:i][:len(y[i:i + n])]
        out += band(y, 250) / len(delays)
    return x * (1 - mix) + out * mix


def crackle(rng, dur, rate, bright=3200):
    """Small dry snaps, more of them quiet than loud."""
    n = int(dur * SR)
    out = np.zeros(n)
    for t in np.cumsum(rng.exponential(1 / rate, int(rate * dur * 3) + 2)):
        i, m = int(t * SR), int(SR * rng.uniform(0.002, 0.012))
        if i + m >= n: break
        snap = rng.standard_normal(m) * np.exp(-np.arange(m) / (m * rng.uniform(0.12, 0.3)))
        out[i:i + m] += band(snap, bright * rng.uniform(0.4, 0.8), min(bright * 2.4, 12000), 1) * rng.pareto(2.2) * 0.35
    return np.clip(out, -1, 1)


def level(x, rms):
    return x * 10 ** (rms / 20) / (np.sqrt((x ** 2).mean()) + 1e-9)


def mix(dur, *parts):
    """Adds (sound, loudness in dB, start) up."""
    out = np.zeros(int(dur * SR))
    for x, db, start in parts:
        i = int(start * SR)
        x = level(x, db)[:len(out) - i]
        out[i:i + len(x)] += x
    return out


def save(name, x, rms, fade_in=0.01, fade_out=0.15):
    x = band(x, 70)
    n = np.arange(len(x)) / SR
    x = x * np.clip(n / fade_in, 0, 1) * np.clip((n[-1] - n) / fade_out, 0, 1) ** 1.5
    x = level(x, rms)
    peak = 0.89
    x = np.tanh(x / peak) * peak
    with sf.SoundFile(os.path.join(OUT, f'flicker_{name}.ogg'), 'w', SR, 1, format='OGG', subtype='VORBIS') as file:
        # All at once is too much for its encoder.
        for i in range(0, len(x), 4096): file.write(x[i:i + 4096])


def breath(dur, a, b, gap, height=0.55):
    """In, a short pause, and out again."""
    return curve(dur, (0, 0), (a * 0.45, 1), (a, .12), (a + gap, .05), (a + gap + (dur - a - gap) * 0.3, height), (dur - 0.05, 0))


def bellows(rng, i):
    """1. A blaze's breath, but smaller, softer and out of puff."""
    for k in range(3):
        dur = 2.3 + 0.2 * k
        pitch = curve(dur, (0, 420 + 50 * k), (0.5, 760 + 60 * k), (1.0, 430), (1.5, 560), (dur, 330))
        air = ring(wind(rng, dur, pitch, 1.3), (0.0031 - 0.0002 * k, 0.0047), 0.62, 0.55) * breath(dur, 0.95 + 0.06 * k, 0, 0.12)
        flame = fit(band(load(('s17', 's19', 's04')[k], 0.1, dur, 0.9), 120, 3500), dur) * breath(dur, 1.0, 0, 0.1)
        yield f'ambient_{k + 1}', mix(dur, (air * sputter(rng, len(air), 14, 0.35), -20, 0), (flame, -27, 0), (crackle(rng, dur, 7), -41, 0)), -24
    for k in range(2):
        dur = 1.5
        bed = fit(band(load('s19', 0.2 + 0.4 * k, dur, 0.95), 150, 4500), dur)
        yield f'burn_{k + 1}', mix(dur, (bed * sputter(rng, len(bed), 11, 0.8), -24, 0), (crackle(rng, dur, 14), -36, 0)) * curve(dur, (0, .2), (.3, 1), (1.1, .9), (dur, 0)), -28
    for k in range(3):
        dur = 0.55
        air = ring(wind(rng, dur, curve(dur, (0, 1700 - 200 * k), (.12, 1100), (dur, 450)), 1.6, 0.3), (0.0021 + 0.0002 * k, 0.0034), 0.7, 0.5)
        yield f'hurt_{k + 1}', mix(dur, (air * curve(dur, (0, 1), (.08, .9), (.2, .35), (dur, 0)), -19, 0),
                                   (fit(load(('s06', 's08', 's09')[k], 0.0, .5, 1.25), dur), -25, 0), (crackle(rng, dur, 25), -34, 0)), -21
    dur = 2.7
    air = ring(wind(rng, dur, curve(dur, (0, 1000), (.4, 720), (1.5, 380), (dur, 200)), 1.4), (0.0033, 0.0051), 0.68, 0.55)
    yield 'death', mix(dur, (air * curve(dur, (0, .7), (.15, 1), (1, .5), (2, .16), (dur, 0)) * sputter(rng, len(air), 10, 0.6), -19, 0),
                       (fit(band(load('s18', 0, dur, 1.), 100, 4000), dur), -26, 0), (crackle(rng, dur, 9), -36, 0)), -22
    dur = 1.3
    gust = ring(wind(rng, dur, curve(dur, (0, 350), (.18, 1200), (.6, 700), (dur, 300)), 1.0, .25), (0.0039,), .5, .35)
    yield 'shoot', mix(dur, (fit(load('s03', 0, dur, 1.1), dur), -20, 0), (gust * curve(dur, (0, 0), (.12, 1), (.5, .5), (dur, 0)), -21, 0)), -20


def torch(rng, i):
    """2. Real flames swung through the air."""
    for k, (name, start, speed) in enumerate((('s13', 0, .80), ('s15', 0, .95), ('s12', 0, .95))):
        dur = 2.4
        flame = fit(load(name, start, dur, speed), dur)
        soft = band(flame, 110, 2600) + 0.35 * band(flame, 2600, 7000, 1)
        yield f'ambient_{k + 1}', mix(dur, (soft * sputter(rng, len(soft), 16, 0.3), -21, 0), (fit(band(load('torch', 2 + 5 * k, dur), 900), dur), -35, 0)), -25
    for k, start in enumerate((0.05, 0.6)):
        dur = 1.5
        flame = fit(band(load('s10', start, dur, .92), 130, 5000), dur)
        yield f'burn_{k + 1}', mix(dur, (flame, -24, 0), (band(load('torch', 9 + 3 * k, dur), 700), -32, 0)) * curve(dur, (0, .1), (.25, 1), (1.1, .8), (dur, 0)), -28
    for k, (name, start) in enumerate((('s06', 0), ('s09', 0), ('s08', .02))):
        dur = 0.6
        flame = fit(band(load(name, start, dur, 1.2), 160, 6500), dur) * curve(dur, (0, 1), (.15, .8), (.35, .3), (dur, 0))
        yield f'hurt_{k + 1}', mix(dur, (flame, -20, 0), (crackle(rng, dur, 22, 2600), -31, 0)), -21
    dur = 2.8
    flame = fit(np.concatenate([load('s02', 0, 1.6, .85) * curve(1.6, (0, 1), (1.6, .7)), load('s18', .2, 1.6, .8)]), dur)
    yield 'death', mix(dur, (band(flame, 110, 4500) * curve(dur, (0, .8), (.2, 1), (1.4, .6), (2.2, .2), (dur, 0)), -20, 0),
                       (fit(load('embers', 1, dur), dur) * curve(dur, (0, 0), (1, .5), (2, 1), (dur, .1)), -34, 0)), -23
    dur = 1.25
    yield 'shoot', mix(dur, (band(fit(load('s01', 0, dur, .95), dur), 100, 7500), -19, 0), (fit(load('s16', .2, dur, 1.), dur), -26, 0)), -20


def embers(rng, i):
    """3. A campfire that is nearly out: dry crackle, and sparks that flare up when it breathes."""
    for k in range(3):
        dur = 2.4
        swell = curve(dur, (0, 0), (.7 + .1 * k, 1), (1.25, .25), (1.7, .6), (dur, 0))
        air = wind(rng, dur, curve(dur, (0, 700), (.8, 1250 + 100 * k), (1.4, 800), (dur, 600)), .8, .5)
        bed = fit(load('embers', .3 + 3.1 * k, dur, .9), dur)
        yield f'ambient_{k + 1}', mix(dur, (air * swell * sputter(rng, len(air), 22, .55), -25, 0), (band(bed, 300) * (.35 + .65 * swell), -25, 0),
                                      (fit(band(load('s23', 1 + 3 * k, dur), 120, 1500), dur) * swell, -33, 0)), -27
    for k in range(2):
        dur = 1.6
        yield f'burn_{k + 1}', mix(dur, (band(load('embers', 6 + 2.4 * k, dur), 250), -26, 0), (crackle(rng, dur, 18, 2800), -31, 0)) * curve(dur, (0, .3), (.3, 1), (1.2, .8), (dur, 0)), -29
    for k in range(3):
        dur = 0.5
        spit = band(load('steam', .35 + .5 * k, dur, 1.1), 900, 8000) * curve(dur, (0, 1), (.1, .55), (dur, 0))
        snap = np.exp(-np.arange(int(.05 * SR)) / 250) * rng.standard_normal(int(.05 * SR))
        yield f'hurt_{k + 1}', mix(dur, (fit(spit, dur), -23, 0), (fit(band(snap, 700 + 200 * k, 4500), dur), -24, .004), (crackle(rng, dur, 45, 2400), -26, 0)), -22
    dur = 2.9
    hiss = fit(band(load('steam', 1.2, dur, .85), 500, 6000), dur) * curve(dur, (0, .9), (.3, 1), (1.4, .35), (2.4, .08), (dur, 0))
    yield 'death', mix(dur, (hiss, -25, 0), (fit(load('embers', 0, dur, .8), dur) * curve(dur, (0, 1), (1, .8), (2.4, .3), (dur, 0)), -24, 0),
                       (wind(rng, dur, curve(dur, (0, 900), (dur, 350)), 1.) * curve(dur, (0, .5), (.4, 1), (dur, 0)), -27, 0)), -24
    dur = 1.2
    puff = band(fit(load('s20', 0, dur, .95), dur), 120, 6000)
    yield 'shoot', mix(dur, (puff, -21, 0), (fit(band(load('steam', .5, dur), 800, 7000), dur) * curve(dur, (0, 0), (.1, 1), (dur, 0)), -28, 0), (crackle(rng, dur, 40, 2600), -29, 0)), -21


def hollow(rng, i):
    """4. Wind that whistles through a burnt log."""
    for k in range(3):
        dur = 2.6
        note = (430, 510, 380)[k]
        pitch = curve(dur, (0, note), (.6, note * 1.45), (1.1, note * 1.1), (1.7, note * 1.3), (dur, note * .8))
        whistle = wind(rng, dur, pitch, 24, 0.01) + .4 * wind(rng, dur, pitch * 2.02, 30, 0)
        air = wind(rng, dur, pitch * 1.3, .9, .15)
        env = curve(dur, (0, 0), (.6, 1), (1.15, .35), (1.65, .7), (dur, 0))
        yield f'ambient_{k + 1}', mix(dur, (whistle * env * sputter(rng, len(air), 9, .4), -23, 0), (air * env * sputter(rng, len(air), 17, .5), -24, 0),
                                      (band(load('embers', 2 + 2 * k, dur), 600), -38, 0)), -25
    for k in range(2):
        dur = 1.6
        air = wind(rng, dur, curve(dur, (0, 500), (.5, 650), (dur, 420)), 1.6, .2)
        yield f'burn_{k + 1}', mix(dur, (air * sputter(rng, len(air), 13, .9), -24, 0), (fit(band(load('s02', .3 + .5 * k, dur), 150, 3000), dur), -28, 0), (crackle(rng, dur, 9), -38, 0)) * curve(dur, (0, .1), (.3, 1), (1.2, .8), (dur, 0)), -28
    for k in range(3):
        dur = 0.6
        pitch = curve(dur, (0, 900 + 120 * k), (.1, 1250 + 120 * k), (dur, 520))
        yelp = wind(rng, dur, pitch, 16, .03) * curve(dur, (0, .6), (.08, 1), (.3, .45), (dur, 0))
        yield f'hurt_{k + 1}', mix(dur, (yelp, -21, 0), (fit(band(load(('s09', 's06', 's08')[k], 0, dur, 1.3), 200, 5000), dur), -23, 0)), -21
    dur = 3.0
    pitch = curve(dur, (0, 820), (.3, 900), (1.3, 480), (dur, 210))
    moan = wind(rng, dur, pitch, 24, .01) + .3 * wind(rng, dur, pitch * 2.02, 30, 0)
    env = curve(dur, (0, .5), (.25, 1), (1.4, .5), (2.4, .15), (dur, 0))
    yield 'death', mix(dur, (moan * env * sputter(rng, len(moan), 8, .45), -21, 0), (wind(rng, dur, pitch * 1.4, 1, .2) * env, -24, 0), (fit(band(load('s18', 0, dur, .9), 120, 3000), dur), -29, 0)), -23
    dur = 1.3
    gust = wind(rng, dur, curve(dur, (0, 300), (.2, 1100), (.7, 600), (dur, 280)), 3, .3) * curve(dur, (0, 0), (.15, 1), (.55, .45), (dur, 0))
    yield 'shoot', mix(dur, (gust, -20, 0), (band(fit(load('s03', .05, dur, 1.), dur), 120, 5000), -22, 0)), -20


def charge(rng):
    """Heating up: the flame catches faster and faster, and the air is drawn in."""
    dur = 1.65
    t = np.arange(int(dur * SR)) / SR
    rate = 5 + 16 * (t / dur) ** 2
    pulse = (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(rate) / SR)) ** 1.5
    flame = band(load('s19', 0.1, dur, 1.), 140, 5000)
    air = wind(rng, dur, curve(dur, (0, 380), (dur, 1500)), 2.2, .2)
    rise = curve(dur, (0, .1), (1.2, .8), (1.55, 1), (dur, .5))
    yield 'charge', mix(dur, (flame * (.25 + .75 * pulse) * rise, -22, 0), (air * rise ** 2 * (.5 + .5 * pulse), -24, 0), (crackle(rng, dur, 20) * rise, -34, 0)), -23


if __name__ == '__main__':
    for number, make in enumerate((bellows, torch, embers, hollow)):
        if make.__name__ not in PICK.values(): continue
        for name, sound, rms in make(np.random.default_rng(20 + number), number):
            if PICK[name.split('_')[0]] == make.__name__: save(name, sound, rms)
    for name, sound, rms in charge(np.random.default_rng(30)): save(name, sound, rms)
