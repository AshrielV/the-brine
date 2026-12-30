"""Makes the sounds of the blaze prism: python art/prism_sounds.py FOLDER [sound ...]

Needs numpy, scipy and soundfile. FOLDER has the CC0 recordings from freesound.org as <number>.ogg; whose they are is in the README. Everything else is made from nothing.
There is some chance in all of this: the files in the mod come from the same recipes, but no two runs are the same.
"""
import functools
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, iirpeak, lfilter, resample_poly, sosfilt

SR = 44100
pi2 = 2 * np.pi
SOURCE = sys.argv[1]
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/prism')
R = np.random.default_rng(101)
SAW = tuple((k, 1 / k) for k in range(1, 24))
LEAD = ((1, 1), (1.62, .7), (2.41, .45), (3.3, .25))
ZINC = [(612, 28, 1), (985, 34, .9), (1490, 40, .8), (2310, 46, .6), (3570, 50, .5)]


@functools.lru_cache(None)
def load(n):
    x, sr = sf.read(f'{SOURCE}/{n}.ogg', always_2d=True)
    x = x.mean(1)
    g = int(np.gcd(sr, SR))
    return resample_poly(x, SR // g, sr // g)


def filt(x, lo, hi, n=2):
    return sosfilt(butter(n, [lo, min(hi, 21000)], 'band', fs=SR, output='sos'), x)


def tt(d):
    return np.arange(int(round(d * SR))) / SR


def speed(x, s):
    return np.interp(np.arange(0, len(x) - 1, s), np.arange(len(x)), x)


def fades(x, rise, fall, k=1.3):
    t = np.arange(len(x)) / SR
    return x * np.clip(t / max(rise, 1e-05), 0, 1) * np.clip((t[-1] - t) / max(fall, 1e-05), 0, 1) ** k


def cut(n, a, b, rise=0.004, fall=0.1, s=1):
    return fades(speed(load(n)[int(a * SR):int(b * SR)], s), rise, fall)


def peak(x, w=0.04):
    k = int(w * SR)
    return np.sqrt(np.convolve(x * x, np.ones(k) / k, 'same').max())


def norm(x, level=0.2, w=0.04):
    return x / (peak(x, w) + 1e-12) * level


def rms(x):
    return np.sqrt((x * x).mean())


def mix(*parts, dur=None):
    n = max((int(at * SR) + len(x) for x, at in parts))
    n = int(dur * SR) if dur else n
    y = np.zeros(n)
    for x, at in parts:
        i = int(at * SR)
        x = x[:n - i]
        y[i:i + len(x)] += x
    return fades(y, 0, 0.08) if dur else y


def drive(x, k):
    m = np.abs(x).max()
    return np.tanh(x / m * k) / np.tanh(k) * m


def env(x, tau):
    k = 1 - np.exp(-1 / (tau * SR))
    return np.sqrt(lfilter([k], [1, k - 1], x * x))


def squash(x, amount=0.5, tau=0.05):
    e = env(x, tau)
    return x * ((e + 0.02 * e.max()) / e.max()) ** (-amount)


def curve(d, *pts):
    """A line through (second, value) points."""
    t = tt(d)
    a, b = zip(*pts)
    return np.interp(t, a, b)


def white(d):
    return R.normal(size=int(round(d * SR)))


def ring(x, partials, wet):
    y = np.zeros_like(x)
    for f, q, a in partials:
        b, c = iirpeak(f, q, fs=SR)
        y += a * lfilter(b, c, x)
    return (1 - wet) * x + wet * y / np.abs(y).max() * np.abs(x).max()


def bar(f, dur, tau, partials=((1, 1), (2.756, 0.55), (5.404, 0.3), (8.933, 0.16)), click=0.25, beat=0.0012):
    t = tt(dur)
    y = np.zeros_like(t)
    for p, a in partials:
        for k in (-1, 1):
            y += a * np.sin(pi2 * f * p * (1 + k * beat) * t + R.uniform(0, 6.28)) * np.exp(-t / (tau / p ** 0.8))
    n = R.normal(size=len(t)) * np.exp(-t / 0.004)
    return fades(y + filt(n, 1500, 12000) * click * 4, 0.001, dur * 0.3)


def moving(x, f, q=1.1, lo=60, hi=12000, n=20):
    """Noise (or anything) through a band whose middle follows the curve f."""
    y = np.zeros_like(x)
    f = np.broadcast_to(f, x.shape)
    for c in np.geomspace(lo, hi, n):
        y += filt(x, c * 0.84, c * 1.19) * np.exp(-(np.log2(f / c) * q) ** 2)
    return y


def glide(f, shape=((1, 1),), phase=0):
    ph = pi2 * np.cumsum(f) / SR + phase
    return sum((a * np.sin(k * ph) for k, a in shape))


def verb(x, sec, lo=300, hi=7000, wet=0.35, tail=None, seed=5, pre=0.012):
    """A big room: the sound smeared over noise that dies away."""
    r = np.random.default_rng(seed)
    t = tt(sec * 1.6)
    ir = filt(r.normal(size=len(t)), lo, hi) * np.exp(-t / (sec / 3))
    ir = np.concatenate([np.zeros(int(pre * SR)), ir])
    ir /= np.sqrt((ir ** 2).sum())
    y = fftconvolve(x, ir)
    n = len(x) + int((sec if tail is None else tail) * SR)
    y = y[:n]
    o = np.zeros(n)
    o[:len(x)] = x
    o += y * wet
    return fades(o, 0.0005, min(0.4, sec * 0.4)) if tail != 0 else o


def impulse_train(d, rate):
    """Clicks whose number per second follows the curve rate."""
    n = int(round(d * SR))
    p = np.broadcast_to(rate, (n,)) / SR
    return (R.random(n) < p).astype(float)


def crackle(d, rate, lo, hi, tau=0.004, sizes=1.2):
    """Many tiny breaks of different sizes."""
    k = impulse_train(d, rate) * R.lognormal(0, sizes, int(round(d * SR)))
    t = tt(tau * 7)
    g = R.normal(size=len(t)) * np.exp(-t / tau)
    return filt(fftconvolve(k, g)[:len(k)], lo, hi)


def pings(d, rate, f0, f1, tau=0.05, partials=((1, 1), (2.32, 0.5), (4.1, 0.25)), loud=None, wrap=False):
    """Little struck crystals, each with its own height."""
    n = int(round(d * SR))
    y = np.zeros(n + int(tau * 9 * SR))
    hits = np.flatnonzero(impulse_train(d, rate))
    for i in hits:
        f = np.exp(R.uniform(np.log(f0), np.log(f1)))
        t = tt(tau * R.uniform(3, 8))
        t = t[:int(tau * 8.9 * SR)]
        g = sum((a * np.sin(pi2 * f * p * t + R.uniform(0, 6)) * np.exp(-t / (tau / p ** 0.7)) for p, a in partials if f * p < 19000)) * R.lognormal(-0.6, 0.6) * (1 if loud is None else loud[i])
        g[:20] *= np.linspace(0, 1, 20)
        y[i:i + len(g)] += g
    if wrap:
        k = len(y) - n
        y[:k] += y[n:]
    return y[:n]


def cf(x, lo, hi, n=2):
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    f[0] = 1e-09
    return np.fft.irfft(X / np.sqrt(1 + (lo / f) ** (2 * n)) / np.sqrt(1 + (f / hi) ** (2 * n)), len(x))


def tune(f, L):
    return max(1, round(f * L)) / L


def tone(L, f, a=1, wob=0, rate=1, phase=None):
    """A sine that fits a whole number of times in L seconds, with a wobble that does so too."""
    t = tt(L)
    return a * np.sin(pi2 * tune(f, L) * t + wob * np.sin(pi2 * tune(rate, L) * t + 1.1) + (R.uniform(0, 6.28) if phase is None else phase))


def lfo(L, rate, phase=0):
    return 0.5 + 0.5 * np.sin(pi2 * tune(rate, L) * tt(L) + phase)


def cnoise(L, lo, hi, n=2):
    return cf(white(L), lo, hi, n)


def cmoving(x, f, q=1.1, lo=60, hi=12000, n=20):
    y = np.zeros_like(x)
    for c in np.geomspace(lo, hi, n):
        y += cf(x, c * 0.84, c * 1.19) * np.exp(-(np.log2(f / c) * q) ** 2)
    return y


def wrap(parts, L):
    """Sounds with their beginning; those that go on past the end go on at the beginning."""
    n = int(round(L * SR))
    y = np.zeros(n)
    for x, at in parts:
        i = int(at * SR) % n
        while len(x):
            k = min(len(x), n - i)
            y[i:i + k] += x[:k]
            x = x[k:]
            i = 0
    return y


def cverb(x, sec, lo=300, hi=7000, wet=0.35, seed=5):
    r = np.random.default_rng(seed)
    t = tt(sec * 1.6)
    ir = filt(r.normal(size=len(t)), lo, hi) * np.exp(-t / (sec / 3))
    ir /= np.sqrt((ir ** 2).sum())
    k = wrap([(ir, 0)], len(x) / SR)
    return x + wet * np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(k), len(x))


def cenv(x, tau):
    t = np.minimum(np.arange(len(x)), len(x) - np.arange(len(x))) / SR
    g = np.exp(-(t / tau) ** 2)
    g /= g.sum()
    return np.sqrt(np.maximum(np.fft.irfft(np.fft.rfft(x * x) * np.fft.rfft(g), len(x)), 0))


def even(x, amount=0.8, tau=0.12):
    e = cenv(x, tau)
    return x * ((e + 0.03 * e.max()) / e.max()) ** (-amount)


def looped(n, a, L, x=0.5, s=1):
    """A stretch of a recording whose end melts into its beginning."""
    r = speed(load(n)[int(a * SR):int((a + (L + x) * s + 0.02) * SR)], s) if isinstance(n, (int, str)) else n[int(a * SR):]
    N = int(round(L * SR))
    k = int(x * SR)
    assert len(r) >= N + k, (n, len(r) / SR, L + x)
    y = r[:N].copy()
    u = np.linspace(0, np.pi / 2, k)
    y[:k] = r[:k] * np.sin(u) + r[N:N + k] * np.cos(u)
    return y


def present(x, g):
    """More of what small speakers can play."""
    m = filt(x, 380, 7000)
    return x + g * m * rms(x) / rms(m)


def calm(x):
    """Turns a loop so that it begins where it is quiet and near zero."""
    e = cenv(cf(x, 3000, 15000), 0.004)
    e = e / np.median(e) + 0.5 * cenv(x, 0.004) / rms(x) + 0.6 * np.abs(x) / rms(x) + 4 * np.abs(np.diff(x, append=x[0])) / np.abs(np.diff(x)).mean() * 0.1
    return np.roll(x, -int(e.argmin()))


def n1(x):
    return norm(x, .2)


def up(d, k=2):
    return np.linspace(0, 1, int(round(d * SR))) ** k


def thump(f0, f1, d, tau, drop=.05):
    t = tt(d)
    return fades(drive(glide(f1 + (f0 - f1) * np.exp(-t / drop)) * np.exp(-t / tau), 1.8), .002, d * .3)


def blow(n, a, b, dur, s=1, fall=None):
    """From just before the first loud moment between a and b."""
    x, w = load(n), int(.003 * SR)
    p = x[int(a * SR):int(b * SR)]
    e = np.convolve(p * p, np.ones(w) / w, 'same')
    x = speed(x[max(0, int((a - .003) * SR) + int(np.argmax(e > .2 * e.max()))):], s)[:int(dur * SR)]
    return fades(x, .0015, fall or len(x) / SR * .45)


def finish(x, level=.2, lo=70, hi=15000):
    x = norm(filt(np.concatenate([x, np.zeros(int(.02 * SR))]), lo, hi), level)
    return fades(np.concatenate([np.tanh(x / .92) * .92, np.zeros(int(.03 * SR))]), .0003, .03)


def write(name, x):
    sf.write(f'{OUT}/{name}.ogg', x.astype('float32'), SR, format='OGG', subtype='VORBIS')


def save(name, x, level=.2, lo=70, hi=15000):
    """Something that is heard once."""
    write(name, finish(x, level, lo, hi))


def split(first, second, x, at):
    i, fall, rise = int(at * SR), int(.012 * SR), int(.002 * SR)
    one, two = x[:i + fall].copy(), x[i:].copy()
    one[-fall:] *= np.linspace(1, 0, fall)
    two[:rise] *= np.linspace(0, 1, rise)
    write(first, one)
    write(second, two)


def keep(name, x, level=.13, turn=True):
    """Something that comes round and round."""
    x = cf(x - x.mean(), 60, 14000)
    x = calm(x) if turn else x
    write(name, np.tanh(x / rms(x) * level / .92) * .92)


def lead_weld():
    """Rods scrape along each other and lock. The sparks begin at 0.5 s, and the rod is whole at 1.5 s."""
    clack = lambda f=150, l=.35: mix((n1(bar(f, .35, .05, LEAD, .5)), 0), (n1(thump(120, 60, .3, .07)), 0))
    glow = n1(drive(glide(curve(1.75, (0, 44), (1.75, 98)), SAW) * curve(1.75, (0, .05), (.5, .25), (1.6, 1), (1.75, 0)), 1.5))
    parts = [(filt(glow, 60, 1100) * .5, 0)]
    for i, (at, s) in enumerate(((.02, .8), (.42, .74), (.78, .86), (1.08, .95))):
        parts.append((n1(ring(cut(323369, .24, .56, .03, .08, s), [(240, 12, 1), (410, 16, .7), (690, 20, .5)], .35)) * (.6 + .1 * i), at))
    parts += [(n1(blow(571419, 1.3, 1.6, .5, .72)), 1.52), (n1(clack(120)) * 1.15, 1.52), (n1(crackle(1.1, curve(1.1, (0, 100), (1, 2500), (1.1, 0)), 2500, 12000, .002)) * .35, .5)]
    save('lead_weld', mix(*parts, dur=2.05), .2, 60, 11000)


def silver_frost():
    """Crystals that grow for three seconds, and ring in the end."""
    D = 3.
    small = n1(pings(D, curve(D, (0, 5), (1.5, 40), (2.85, 190), (2.95, 0), (D, 0)), 2600, 11000, .035, loud=.4 + .6 * up(D, 1)))
    ice = n1(filt(squash(load(452645)[int(1.2 * SR):int((1.2 + D) * SR)], .4), 2500, 14000)) * curve(D, (0, .25), (2.8, 1), (D, 0))
    end = n1(mix(*[(bar(f, 1., .32, ((1, 1), (2.32, .5), (4.1, .25)), .1), i * .012) for i, f in enumerate((1568, 2349, 3136))]))
    save('silver_frost', verb(mix((small, 0), (ice * .55, 0), (end * .9, 2.86)), .9, 1500, 11000, .3, tail=.2), .18, 300)


def copper_bubbles():
    """Bubbles, heard from below."""
    L = 4.5
    deep, more = looped(852478, 8, L, .8), looped(478653, .1, 1.9, .6)
    more = np.resize(speed(np.tile(more, 3), 3 * len(more) / (L * SR)), len(deep))
    drops = []
    for i in range(14):
        f, e = R.uniform(250, 620), tt(R.uniform(.05, .11))
        drops.append((fades(glide(f * (1 + .9 * (e / e[-1]) ** 1.5)) * np.exp(-e / .035), .002, .02) * R.uniform(.3, 1), (i + R.uniform(.1, .9)) * L / 14))
    throb = tone(L, 92, 1, 1.2, .45) + .5 * tone(L, 138, 1, 1, .67)
    keep('copper_bubbles', n1(even(cf(deep, 120, 2600), .5)) + n1(cf(more, 200, 3000)) * .3 + n1(cverb(wrap(drops, L), .5, 500, 6000, .5)) * .6 + n1(throb * (.5 + .5 * lfo(L, .9))) * .28, .12)


def zinc_pull():
    """Three heavy tugs a second, with zinc that rings along."""
    L = 4.
    saw = sum(sum(tone(L, f * k, 1 / k, phase=k * .9 * f) for k in range(1, 40)) for f in (55, 55.5, 82.5))
    p = np.arange(int(L * SR)) / SR * 3 % 1
    pull = cmoving(saw, 2400 * 2 ** (-3.6 * p), 1.2, 60, 9000) * np.clip(p / .05, 0, 1) * (1 - p) ** .6
    pull = ring(np.tile(pull, 3), ZINC, .3)[len(pull):2 * len(pull)]
    keep('zinc_pull', n1(pull) + n1(cf(saw, 50, 300)) * .4, .12)


def electrum_ship():
    """It tears across the sky, and then booms and crackles. The mod plays the two parts one after the other, as a ship is somewhere else by then."""
    d = .95
    crack = lambda d=.25, tau=.03: n1(crackle(d, 9000 * np.exp(-tt(d) / tau), 700, 15000, .0015, 1.6))
    tear = n1(moving(load(871766)[int(2 * SR):int((2 + d) * SR)], curve(d, (0, 9000), (d, 1100)), 1., 300, 15000)) * curve(d, (0, .12), (.8, .8), (d, 1))
    parts = [(tear * .8, 0), (crack(.4, .06), d - .02), (n1(cut(741174, 0, 3.6, .002, 2.)), d), (n1(thump(85, 34, 1.6, .45, .12)) * .9, d)]
    for i, at in enumerate((.5, .95, 1.5, 2.05)):
        parts.append((n1(fades(load(871766)[int((4 + i * .6) * SR):int((4.2 + i * .6) * SR)], .002, .15)) * (.42 / (1 + i * .7)), d + at))
    split('electrum_tear', 'electrum_streak', finish(present(mix(*parts), .45), .24, 38, 15500), .925)


def electrum_bolt():
    """A swish, a crack and a zing, in two parts as well."""
    d, e = .2, tt(.55)
    swish = n1(moving(white(d), curve(d, (0, 500), (d, 5200)), 1.8, 300, 12000)) * up(d, 2)
    snap = n1(R.normal(size=int(.09 * SR)) * np.exp(-tt(.09) / .007))
    zing = n1(glide(500 + 3600 * np.exp(-e / .09), ((1, 1), (2, .4), (3, .2))) * np.exp(-e / .13))
    x = verb(mix((swish * .5, 0), (snap * 1.2, d), (zing * .45, d + .004), (n1(thump(230, 90, .2, .04)) * .5, d)), .7, 500, 8000, .28, tail=.35)
    split('electrum_swish', 'electrum_whip', finish(x, .2, 120, 15000), .195)


def dawnstone_fire():
    """Fire with a growl in it."""
    L = 4.
    x, t = n1(cf(looped(581078, 1.3, L, .8), 80, 4000)) + n1(cf(looped(867029, 6, L, .8), 150, 6000)) * .7, tt(L)
    growl = .35 + .65 * np.maximum(0, np.sin(pi2 * 26 * t + 2.2 * np.sin(pi2 * .5 * t) + .8 * np.sin(pi2 * 1.75 * t))) ** 1.4
    voice = sum(cf(x, f * .8, f * 1.25, 3) * a for f, a in ((190, 1), (430, 1.), (950, .7), (2100, .4)))
    keep('dawnstone_fire', n1(voice * growl * (.65 + .35 * lfo(L, .5))) + n1(cf(x, 900, 7000)) * .3, .15)


def platinum_drill():
    """A wide ray that wavers."""
    keep('platinum_drill', n1(cf(np.tile(looped(584191, .05, 1.6, .3), 2), 150, 11000)), .115)


def nickel_magnet():
    """Wom, wom, wom."""
    L = 4.
    y = sum(a * (tone(L, f) + tone(L, f + d)) for f, d, a in ((110, 2, 1), (165, 3, .6), (1180, 1.5, .35), (1770, 2, .22), (2960, 3, .12)))
    keep('nickel_magnet', n1(y) + n1(cnoise(L, 150, 700) * lfo(L, 2) ** 2) * .45 + n1(tone(L, 330) + tone(L, 332) + .5 * tone(L, 550) + .5 * tone(L, 552)) * .4, .11)


def nickel_snap():
    """Clack!"""
    magnet = lambda s: n1(blow(803547, 2.6, 3., .16, s, .1))
    save('nickel_snap', mix((magnet(.8) * .7, 0), (magnet(.55) * 1.1, .042), (n1(thump(210, 95, .22, .045)) * .9, .042), (n1(bar(1480, .6, .13, ((1, 1), (1.5, .8), (2.51, .6), (3.9, .3)), .2)) * .4, .043)), .22, 70)


def uranium_geiger():
    """Ten seconds of clicks that get closer together."""
    D = 10.
    t, click = tt(D), n1(blow(555934, .05, 1., .02, 1, .012))
    clicks = fftconvolve(impulse_train(D, 3 * 170 ** up(D, 1.)) * R.uniform(.6, 1, int(D * SR)), click)[:len(t)]
    hum = glide(45 * 4 ** up(D, 1.3), ((1, 1), (2, .6), (3, .4), (4, .2), (5, .12))) * (.1 + .9 * up(D, 1.6))
    whine = glide(700 * 4.4 ** up(D, 2), ((1, 1), (2, .2))) * np.clip((t - 5) / 5, 0, 1) ** 1.8
    save('uranium_geiger', mix((clicks / np.percentile(np.abs(clicks[clicks != 0]), 99.5) * .42, 0), (n1(hum) * .62, 0), (n1(whine) * .38, 0)), .2, 60, 14000)


def uranium_flash():
    """Everything turns white, and the ears ring."""
    D = 3.2
    t = tt(D)
    white_ = n1(moving(white(D), 180 + 9000 * np.exp(-t / .5), .75, 50, 15000, 22) * np.exp(-t / .75))
    ears = n1(glide(3100 * np.ones(len(t))) + .6 * glide(4650 * np.ones(len(t)))) * np.clip(t / .05, 0, 1) * np.exp(-t / 1.1)
    save('uranium_flash', mix((n1(filt(white(.16), 1500, 12000))[::-1] * up(.16, 2) * .5, 0), (white_, .17), (n1(thump(110, 30, 1.6, .5, .15)), .17), (ears * .16, .2)), .24, 36, 16000)


def brass_tune():
    """A music box. The mod plays it a bit higher."""
    L, steel = 8., ((1, 1), (2.0, .12), (6.27, .3), (9.1, .1))
    key = lambda n: 440 * 2 ** (n / 12)
    parts = [(bar(key(n), 1.8, .55, steel, .04, .0008) * (1 if i % 8 == 0 else .7), i * .5) for i, n in enumerate((-7, 0, 5, 9, 12, 9, 5, 0, -5, 2, 7, 11, 14, 11, 7, 2))]
    parts += [(bar(key(n + 12), 1.6, .4, steel, .03, .0008) * .3, i * 2 + 1.25) for i, n in enumerate((12, 17, 14, 19))]
    keep('brass_tune', cverb(wrap(parts, L), 1.8, 600, 8000, .45), .085, turn=False)


def bronze_bell():
    """A great bell calls the dead, and they rattle."""
    bell = n1(bar(131, 2.8, 1.05, ((1, 1), (1.51, .8), (2.08, .7), (2.74, .6), (3.9, .4), (5.3, .25), (7.1, .15)), .3, .003))
    before = bell[::-1][:len(up(.7))] * up(.7, 2.2)
    bones = n1(filt(squash(load(202102)[int(3.7 * SR):int(4.5 * SR)], .35), 250, 11000))
    save('bronze_bell', present(mix((before * .6, 0), (bell, .7), (n1(cut(592572, 0, 1.7, .02, .9, .9)) * .7, .68), (bones * .35, 1.25), dur=3.), .35), .2, 55, 11000)


def iron_blow():
    """A short breath, then a fat bang and steam."""
    d = .35
    breath = n1(moving(white(d), curve(d, (0, 300), (d, 2600)), 1.6, 150, 8000)) * up(d, 2.5)
    slap = n1(filt(white(.05), 900, 14000) * np.exp(-tt(.05) / .008))
    parts = (breath * .45, 0), (n1(drive(cut(259300, 0, 1.7, .001, 1.1, 1.15), 2.5)), d), (slap * .9, d), (n1(thump(170, 40, .9, .2, .05)), d), (n1(cut(50620, .1, 1.2, .05, .8)) * .22, d + .12)
    save('iron_blow', present(mix(*parts), .5), .24, 42, 14500)


if __name__ == '__main__':
    for make in (lead_weld, silver_frost, copper_bubbles, zinc_pull, electrum_ship, electrum_bolt, dawnstone_fire, platinum_drill, nickel_magnet, nickel_snap, uranium_geiger, uranium_flash, brass_tune, bronze_bell, iron_blow):
        if len(sys.argv) < 3 or make.__name__ in sys.argv[2:]:
            make()
