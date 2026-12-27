"""Makes the trumpet that those of copper play on: python art/copper_trumpet.py

Needs numpy, scipy and soundfile. Made from scratch: a tone whose overtones come in one after the other, as those of brass instruments do.
"""
import os

import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfilt

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/the_brine/sounds/entity')
TONE, SECONDS = 367.5, 0.42
random = np.random.default_rng(3)

t = np.arange(int(SECONDS * SR)) / SR
# It starts with a little too low lips, and swells after the attack.
pitch = TONE * (1 - 0.035 * np.exp(-t / 0.014)) * (1 + 0.004 * np.sin(2 * np.pi * 5.5 * t) * np.clip(t / 0.25, 0, 1))
phase = 2 * np.pi * np.cumsum(pitch) / SR
loud = (1 - np.exp(-t / 0.011)) * (0.72 + 0.38 * np.exp(-t / 0.05)) * np.clip((SECONDS - t) / 0.13, 0, 1) ** 1.4
y = np.zeros(len(t))
for part in range(1, 22):
    # The louder it is, the more of the high ones there are. The mouthpiece favors those around 1200 Hz.
    share = np.exp(-((part * TONE - 1200) / 1500) ** 2) + 0.25 / part
    y += share * loud ** (1 + 0.22 * part) * np.sin(part * phase + part * part * 0.4)
hiss = sosfilt(butter(2, [900, 5200], 'band', fs=SR, output='sos'), random.normal(size=len(t)))
y += 0.5 * hiss * np.exp(-t / 0.012) + 0.05 * hiss * loud
y = sosfilt(butter(2, 160, 'high', fs=SR, output='sos'), y)
y *= 0.2 / np.sqrt(np.mean(y[:int(0.3 * SR)] ** 2))
y = np.tanh(y * 1.1) / 1.1
sf.write(f'{OUT}/copper_trumpet.ogg', y, SR, format='OGG', subtype='VORBIS', compression_level=0.3)
