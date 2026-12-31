"""Makes the sounds of the foolglass, the helm, and all that has to do with bubbles: python art/deck_sounds.py FOLDER [sound ...]

Needs numpy, scipy and soundfile. FOLDER has the CC0 recordings from freesound.org as <number>.ogg; whose they are is in the README. The voice of the brine is its own, from Kiwi's Elementals. Everything else is made from nothing.
There is some chance in all of this: the files in the mod come from the same recipes, but no two runs are the same.
"""
import functools
import os
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, lfilter, resample_poly, sosfilt

SR = 44100
pi2 = 2 * np.pi
SOURCE = sys.argv[1]
SOUNDS = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds')
R = np.random.default_rng(11)


@functools.lru_cache(None)
def load(n):
    x, sr = sf.read(f'{SOUNDS}/entity/brine_ambient_1.ogg' if n == 'b1' else f'{SOURCE}/{n}.ogg', always_2d=True)
    x = x.mean(1)
    g = int(np.gcd(sr, SR))
    return resample_poly(x, SR // g, sr // g)


def write(n, x, loop):
    os.makedirs(f'{SOUNDS}/deck', exist_ok=True)
    sf.write(f'{SOUNDS}/deck/{n}.ogg', x.astype('float32'), SR, format='OGG', subtype='VORBIS')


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


def curve(d, *pts):
    """A line through (second, value) points."""
    t = tt(d)
    a, b = zip(*pts)
    return np.interp(t, a, b)


def white(d):
    return R.normal(size=int(round(d * SR)))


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

SAW = tuple(((k, 1 / k) for k in range(1, 24)))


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


def reverse(x):
    return x[::-1].copy()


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


def save(n, x, level=0.2, lo=70, hi=15000, w=0.04):
    """Something that is heard once."""
    x = np.concatenate([x, np.zeros(int(0.02 * SR))])
    x = filt(x, lo, hi)
    x = norm(x, level, w)
    x = np.tanh(x / 0.92) * 0.92
    x = fades(np.concatenate([x, np.zeros(int(0.03 * SR))]), 0.0003, 0.03)
    write(n, x, False)


def present(x, g):
    """More of what small speakers can play."""
    m = filt(x, 380, 7000)
    return x + g * m * rms(x) / rms(m)


def calm(x):
    """Turns a loop so that it begins where it is quiet and near zero."""
    e = cenv(cf(x, 3000, 15000), 0.004)
    e = e / np.median(e) + 0.5 * cenv(x, 0.004) / rms(x) + 0.6 * np.abs(x) / rms(x) + 4 * np.abs(np.diff(x, append=x[0])) / np.abs(np.diff(x)).mean() * 0.1
    return np.roll(x, -int(e.argmin()))


def keep(n, x, level=0.13, lo=60, hi=14000, turn=True):
    """A loop."""
    x = cf(x - x.mean(), lo, hi)
    x = calm(x) if turn else x
    x = x / rms(x) * level
    x = np.tanh(x / 0.92) * 0.92
    write(n, x, True)

n1 = lambda x: norm(x, 0.2)


def hitcut(n, a, b, dur, s=1, fall=None, before=0.003):
    x = load(n)
    p = x[int(a * SR):int(b * SR)]
    w = int(0.003 * SR)
    e = np.convolve(p * p, np.ones(w) / w, 'same')
    i = int(np.argmax(e > 0.2 * e.max()))
    x = x[max(0, int((a - before) * SR) + i):]
    x = speed(x, s)[:int(dur * SR)]
    return fades(x, 0.0015, fall or len(x) / SR * 0.45)


def thump(f0, f1, d, tau, drop=0.05):
    t = tt(d)
    f = f1 + (f0 - f1) * np.exp(-t / drop)
    return fades(drive(glide(f) * np.exp(-t / tau), 1.8), 0.002, d * 0.3)


def up(d, k=2):
    return np.linspace(0, 1, int(round(d * SR))) ** k


def blip(f, d=0.09, rise=1.0, tau=0.035):
    """A single bubble: a note that slides upwards."""
    e = tt(d)
    return fades(glide(f * (1 + rise * (e / d) ** 1.5)) * np.exp(-e / tau), 0.002, d * 0.25)


def bubbles(d, k, lo, hi, when=None, big=1.0):
    P = []
    for i in range(k):
        u = (i + R.uniform(0.1, 0.9)) / k
        P.append((blip(R.uniform(lo, hi), R.uniform(0.05, 0.11) * big, R.uniform(0.5, 1.2), 0.03 * big) * R.uniform(0.35, 1), (when(u) if when else u) * d))
    return mix(*P)


def bend(x, f):
    """Plays it at a speed that follows the curve f."""
    f = np.broadcast_to(f, (int(len(x) * 1.2),)) if np.ndim(f) == 0 else f
    p = np.cumsum(f)
    p = p[p < len(x) - 2]
    return np.interp(p, np.arange(len(x)), x)


def warbled(x, rate, deep, trem=0.5):
    """Water in a bowl: the pitch and the loudness go up and down together."""
    t = np.arange(len(x)) / SR
    r = np.broadcast_to(rate, x.shape)
    ph = pi2 * np.cumsum(r) / SR
    d = np.broadcast_to(deep, x.shape)
    return np.interp(np.clip(np.arange(len(x)) + np.cumsum(d * np.sin(ph)), 0, len(x) - 1), np.arange(len(x)), x) * (1 - trem * (0.5 - 0.5 * np.cos(ph + 0.8)))

GLASS = ((1, 1), (2.32, 0.45), (4.25, 0.25), (6.63, 0.12))

BOWL = ((1, 1), (2.71, 0.6), (5.15, 0.35), (8.2, 0.15))

GONG = ((1, 1), (1.48, 0.7), (2.05, 0.55), (2.77, 0.45), (3.6, 0.3), (4.9, 0.2))


def verbed(x, s=1.4, w=0.4, tail=None):
    return verb(x, s, 300, 7000, w, tail=tail)


def voice(n, *pts):
    """The brine itself (Kiwi's recordings), with another melody: (second, speed) points."""
    x = load(n)[int({'b1': 1.35, 'b2': 0.2}[n] * SR):]
    d = pts[-1][0]
    return bend(x, curve(d, *pts))


# The sounds


def bubble_hit():
    D = 2.4
    t = tt(D)
    f = curve(D, (0, 190), (0.12, 340), (D, 300))
    f = f * (1 + 0.13 * np.sin(pi2 * np.cumsum(curve(D, (0, 8), (D, 4))) / SR))
    y = glide(f, ((1, 1), (2, 0.35), (3, 0.18), (4, 0.08))) * np.exp(-t / 0.45)
    y = n1(fades(y, 0.003, 0.4))
    e = mix((y, 0), (filt(y, 200, 1500) * 0.5, 0.31), (filt(y, 200, 1100) * 0.27, 0.62), (filt(y, 200, 800) * 0.14, 0.93))
    save('bubble_hit', verbed(mix((e, 0), (n1(bubbles(0.7, 7, 500, 1300)) * 0.3, 0.12)), 1.5, 0.35, tail=0.4), 0.2, 90)


def bubble_tumble():
    save('bubble_tumble', mix((n1(filt(hitcut(767043, 0.3, 0.5, 0.35, 1.25), 180, 9000)), 0), (n1(bar(740, 0.5, 0.1, GLASS, 0.1)) * 0.35, 0.01), (n1(bar(988, 0.4, 0.08, GLASS, 0.1)) * 0.22, 0.09), (n1(bubbles(0.25, 3, 600, 1200)) * 0.3, 0.06)), 0.2, 120)


def bubble_impact():
    D = 1.3
    save('bubble_impact', mix((n1(speed(load(878410), 0.8)), 0), (n1(cut(193755, 3.02, 3.9, 0.02, 0.6)) * 0.35, 0.02), (n1(warbled(bar(587, D, 0.3, GLASS, 0.05), 11, 0.03, 0.7)) * 0.35, 0.02)), 0.24, 60)


def bubble_ambient():
    L = [(bar(f, 1.2, 0.35, GLASS, 0.05) * l, at) for f, at, l in ((1568, 0, 0.8), (2093, 0.16, 0.6), (1760, 0.37, 0.7), (2637, 0.52, 0.45), (2349, 0.86, 0.5))]
    P = [(n1(blip(f * 0.5, 0.07, 1.1)) * 1.1, at) for f, at in ((1568, 0), (2093, 0.16), (1760, 0.37), (2637, 0.52), (2349, 0.86))]
    save('bubble_ambient', verbed(mix((n1(mix(*L)), 0), (n1(mix(*P)) * 0.6, 0)), 1.2, 0.4, tail=0.4), 0.16, 250)


def bubble_close():
    D = 1.2
    x = n1(mix(*[(bar(f, D, 0.5, GONG, 0.1), 0) for f in (131, 196, 262)]))
    x = reverse(x) * up(D, 1.6)[:len(x)]
    hum = n1(glide(curve(D, (0, 60), (D, 240)), SAW) * up(D, 1.4))
    snap = mix((n1(hitcut(392624, 0.1, 0.2, 0.3)), 0), (n1(thump(220, 60, 0.5, 0.12)) * 0.9, 0), (n1(warbled(bar(784, 1.2, 0.35, GLASS, 0.05), 9, 0.03, 0.6)) * 0.45, 0.03))
    save('bubble_close', present(mix((n1(x), 0), (filt(hum, 60, 1200) * 0.4, 0), (snap * 1.2, D)), 0.3), 0.23, 50)


def bubble_open():
    gl = n1(hitcut(553954, 1.75, 1.9, 0.6, 0.7))
    save('bubble_open', mix((n1(hitcut(392624, 0.1, 0.2, 0.4, 0.62)) * 1.1, 0), (gl * 0.6, 0.05), (n1(cut(683100, 0.0, 1.1, 0.003, 0.4)) * 0.8, 0.12), (n1(moving(white(0.9), curve(0.9, (0, 4000), (0.9, 500)), 1.2)) * np.exp(-tt(0.9) / 0.22) * 0.6, 0), (n1(thump(150, 55, 0.5, 0.13)) * 0.9, 0)), 0.24, 50)


def bubble_refuse():
    b = lambda f: mix((n1(warbled(bar(f, 0.6, 0.14, BOWL, 0.05), 14, 0.03, 0.5)), 0), (n1(thump(140, 90, 0.2, 0.05)) * 0.7, 0))
    save('bubble_refuse', mix((b(262), 0), (b(208) * 1.05, 0.2)), 0.2, 80)


def core_hum():
    L = 6
    throb = lambda f, r: tone(L, f) * (0.55 + 0.45 * np.sin(pi2 * tune(r, L) * tt(L))) + 0.6 * tone(L, f * 2, 1, 0.6, 0.33) + 0.25 * tone(L, f * 3)
    save_ = lambda n, x, l=0.13: keep(n, x, l, 45)
    c = sum((tone(L, f * (1 + k), a, 1.6, r) for f, a, r in ((110, 1, 0.5), (165, 0.8, 0.67), (220, 0.6, 0.83), (330, 0.35, 1), (440, 0.2, 1.17)) for k in (-0.003, 0.003)))
    b2 = wrap([(bubbles(L, 40, 250, 900), 0)], L)
    save_('core_hum', n1(cverb(c, 2.0, 100, 3000, 0.5)) + n1(throb(41, 0.5)) * 0.7 + n1(cmoving(cnoise(L, 100, 5000), 420 * 2 ** (0.8 * np.sin(pi2 * tune(0.33, L) * tt(L))), 1.3)) * 0.6 + n1(b2) * 0.3)


def core_start():
    save('core_start', verbed(mix((n1(warbled(mix(*[(bar(f, 2.0, 0.7, BOWL, 0.02), 0.12 * i) for i, f in enumerate((131, 196, 262, 392))]), curve(2.36, (0, 3), (2.36, 10)), 0.02, 0.5)), 0), (n1(thump(110, 46, 0.9, 0.25)) * 0.9, 0), (n1(cut(193755, 2.98, 4.2, 0.05, 0.8)) * 0.35, 0.1)), 1.6, 0.4, tail=0.4), 0.22, 42)


def core_stop():
    save('core_stop', verbed(mix((n1(warbled(mix(*[(bar(f, 1.6, 0.5, BOWL, 0.02), 0.13 * i) for i, f in enumerate((392, 262, 196, 131))]), curve(1.99, (0, 9), (1.99, 2.5)), 0.025, 0.5)), 0), (n1(bubbles(1.0, 12, 250, 900, lambda u: u ** 1.5)) * 0.4, 0.1)), 1.4, 0.35, tail=0.3), 0.21, 60)


def pylon_tune():
    note = lambda f, tau=0.2: n1(bar(f, 0.7, tau, ((1, 1), (3.93, 0.3), (9.2, 0.08)), 0.05))
    save('pylon_tune', mix((n1(speed(load(348022), 0.8)), 0), (n1(blip(523, 0.22, 0.5, 0.09)) * 0.8, 0), (note(1047, 0.12) * 0.25, 0.04)), 0.2, 150)


def pylon_bond():
    save('pylon_bond', mix((n1(thump(120, 58, 0.4, 0.1)), 0), (n1(thump(110, 52, 0.5, 0.12)) * 0.85, 0.24), (n1(warbled(mix((bar(330, 1.4, 0.5, BOWL, 0.02), 0), (bar(494, 1.4, 0.5, BOWL, 0.02), 0)), 6, 0.02, 0.5)) * 0.5, 0.26), (n1(bubbles(0.6, 6, 400, 900)) * 0.3, 0.3)), 0.2, 55)


def pylon_fetch():
    D = 1.3
    save('pylon_fetch', verbed(mix((n1(warbled(mix((bar(294, D + 0.2, 0.7, BOWL, 0.03), 0), (bar(440, D + 0.2, 0.7, BOWL, 0.03), 0), (bar(587, D + 0.2, 0.7, BOWL, 0.03), 0)), curve(D + 0.2, (0, 5), (D + 0.2, 14)), 0.03, 0.6)), 0), (n1(moving(white(D), curve(D, (0, 350), (D, 3500)), 1.4)) * curve(D, (0, 0.1), (1.0, 1), (D, 0)) * 0.6, 0)), 1.1, 0.3, tail=0.3), 0.22, 70)


def helm_rise():
    fl = n1(cut(592572, 0, 0.5, 0.03, 0.3))
    cr = n1(cut(138260, 1.33, 1.85, 0.003, 0.05, 1.25))
    save('helm_rise', mix((cr, 0), (n1(hitcut(214851, 1.85, 2.0, 0.3)) * 1.0, 0.4), (fl * 0.35, 0.1)), 0.2, 90)


def helm_catch():
    door = n1(hitcut(571419, 1.35, 1.5, 0.5, 1.35))
    fl = n1(cut(592572, 0, 0.7, 0.02, 0.5))
    ch = n1(cut(162156, 5.4, 5.9, 0.003, 0.3))
    em = n1(crackle(0.9, curve(0.9, (0, 500), (0.9, 30)), 900, 9000, 0.005))
    save('helm_catch', mix((fl * 0.6, 0), (door, 0.2), (ch * 0.4, 0.28), (em * 0.3, 0.3)), 0.21, 80)


def glass_catch():
    gl = lambda s=1: n1(hitcut(171939, 0, 0.05, 0.35, s))
    tw = lambda k=6, f=2093: n1(verbed(mix(*[(bar(f * 2 ** (s / 12), 0.5, 0.12, GLASS, 0.05) * 0.7, 0.055 * i) for i, s in enumerate((0, 4, 7, 12, 11, 16, 19, 24)[:k])]), 0.7, 0.3, tail=0.2))
    fizz = lambda d, r: n1(crackle(d, curve(d, (0, r), (d, 20)), 2500, 13000, 0.003))
    save('glass_catch', mix((n1(reverse(cut(445963, 0.05, 0.5, 0.02, 0.1))) * 0.5, 0), (n1(hitcut(335358, 0, 0.05, 0.3, 1.3)), 0.4), (gl(1.3) * 0.5, 0.42), (tw(6) * 0.45, 0.45), (fizz(0.8, 300) * 0.25, 0.45)), 0.2, 120)


def core_catch():
    sp = n1(cut(193755, 2.98, 4.0, 0.005, 0.8))
    ch = n1(cut(162156, 5.4, 6.1, 0.003, 0.4))
    save('core_catch', verbed(mix((sp * 0.6, 0), (n1(warbled(bar(147, 2.0, 0.8, GONG, 0.2), curve(2.0, (0, 8), (2.0, 3)), 0.02, 0.5)), 0.2), (ch * 0.4, 0.2), (n1(thump(110, 48, 0.5, 0.13)) * 0.7, 0.2)), 1.3, 0.3, tail=0.2), 0.23, 50)


def brine_happy():
    save('brine_happy', mix((n1(voice('b1', (0, 1.1), (0.25, 1.6), (0.45, 1.2), (0.7, 1.75), (0.95, 1.35), (1.4, 1.9))), 0), (n1(bubbles(1.4, 20, 500, 1500)) * 0.45, 0)), 0.2, 90)


def brine_sad():
    save('brine_sad', mix((n1(moving(white(1.2), curve(1.2, (0, 1100), (1.2, 200)), 1.5)) * curve(1.2, (0, 0), (0.12, 1), (1.2, 0)) * 0.5, 0), (n1(voice('b1', (0, 0.75), (1.3, 0.55))) * 0.9, 0.05), (n1(blip(240, 0.2, 0.4, 0.09)) * 0.6, 0.95), (n1(blip(180, 0.24, 0.3, 0.1)) * 0.5, 1.2)), 0.2, 60)


ALL = [bubble_hit, bubble_tumble, bubble_impact, bubble_ambient, bubble_close, bubble_open, bubble_refuse, core_hum, core_start, core_stop, pylon_tune, pylon_bond, pylon_fetch, helm_rise, helm_catch, glass_catch, core_catch, brine_happy, brine_sad]
for sound in ALL:
    if len(sys.argv) < 3 or sound.__name__ in sys.argv[2:]: sound()
