"""The sound of the pack film, made from nothing but sums: python tools/monsters/film-sound.py OUT.wav
Each clip starts where film.mjs puts it. No recording is used."""
import sys, wave
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
SR = 48000; rng = np.random.default_rng(5)
LEN = {'hark': 4.2, 'mire': 4.2, 'gaunt': 4.2, 'kite': 4.2, 'pip': 6.0, 'eye': 2.6, 'home': 5.4}
start, t0 = {}, 0.0
for k, v in LEN.items(): start[k] = t0; t0 += round(v * 24) / 24
N = int((t0 + .2) * SR); out = np.zeros(N)
T = lambda s: np.arange(int(s * SR)) / SR
band = lambda x, lo, hi, o=2: sosfilt(butter(o, [lo, hi], 'band', fs=SR, output='sos'), x)
low = lambda x, f, o=2: sosfilt(butter(o, f, 'low', fs=SR, output='sos'), x)
noise = lambda n: rng.standard_normal(n)
def put(clip, at, x, gain=1.0):
    i = int((start[clip] + at) * SR); x = x[:max(0, N - i)]; out[i:i + len(x)] += x * gain
def env(n, a, r, hold=1.0):
    t = np.linspace(0, 1, n); return np.clip(t / a, 0, 1) ** .7 * np.clip((1 - t) / r, 0, 1) ** 1.4 * hold
def slow(n, hz, lo=0., hi=1.):
    p = rng.random(int(n / SR * hz) + 4); x = np.interp(np.arange(n) / SR * hz, np.arange(len(p)), p); return lo + (hi - lo) * x
def throat(sec, f, formants, rough=28, dirt=.5, bend=None):
    """a big animal: a buzzing cord with a trembling pitch, through a mouth, with breath on top"""
    t = T(sec); n = len(t); u = t / sec; pitch = f * (bend(u) if bend else 1) * (1 + .05 * (slow(n, 17) - .5) + .1 * (slow(n, 5) - .5)); ph = 2 * np.pi * np.cumsum(pitch) / SR
    cord = sum(np.sin(ph * k + rng.random() * 6) / k ** .8 for k in range(1, 26)) + .7 * sum(np.sin(ph * .5 * k) / k for k in range(1, 9)); breath = noise(n) * (.5 + .5 * np.sin(ph * .5) ** 2)
    x = sum(band(cord * (1 - dirt * .5) + breath * 2.2 * dirt, q * .75, q * 1.3) * g for q, g in formants) + low(cord, 150) * .9
    x *= 1 - .45 * (.5 + .5 * np.sin(2 * np.pi * rough * t + 3 * slow(n, 9))); x /= np.abs(x).max() + 1e-9; return np.tanh(x * 3.2) * .8
def thump(f=55, sec=.7): t = T(sec); return np.sin(2 * np.pi * np.cumsum(f * (1 + 2.2 * np.exp(-t * 26))) / SR) * np.exp(-t * 6.5)
def crack(sec=.25, lo=500, hi=6000, d=40): t = T(sec); return band(noise(len(t)), lo, hi) * np.exp(-t * d)
def sniff(sec=.28, c=1500): n = int(sec * SR); return band(noise(n), c * .55, c * 1.7) * env(n, .55, .35) * (1 + .4 * np.sin(2 * np.pi * 34 * T(sec)[:n]))
# the wood: wind and something far below hearing
t = np.arange(N) / SR; wind = band(noise(N), 140, 620) * slow(N, .7, .25, 1) + band(noise(N), 700, 1500) * slow(N, 1.1, 0, .25); out += wind * .035 + np.sin(2 * np.pi * 41 * t) * .035 * slow(N, .5, .5, 1) + np.sin(2 * np.pi * 61.5 * t) * .018
# Hark: ticks as it listens, a hum that fills, the scream
for a in (.72, .84, .95): put('hark', a, crack(.06, 1800, 7000, 90), .35)
h = T(1.5); put('hark', .85, np.sin(2 * np.pi * np.cumsum(70 + 210 * (h / 1.5) ** 2.4) / SR) * (h / 1.5) ** 2 * (1 + .5 * np.sin(2 * np.pi * 23 * h)), .24)
x = throat(1.6, 175, [(520, 1), (1250, .9), (2900, .6)], 41, .45, lambda u: 1.25 - .55 * u); put('hark', 2.32, x * env(len(x), .04, .55), .62); put('hark', 2.32, thump(48, 1.1), .8)
r = T(1.6); put('hark', 2.34, sum(np.sin(2 * np.pi * q * r) for q in (612, 921, 1377)) * np.exp(-r * 3.4), .05)
# Mire: nothing at all, then the bristles, then the jaw
i0 = int(start['mire'] * SR); out[i0:i0 + int(1.55 * SR)] *= np.linspace(.8, .25, int(1.55 * SR)); put('mire', 1.55, band(noise(int(.35 * SR)), 2500, 7000) * env(int(.35 * SR), .8, .2) * (np.sin(2 * np.pi * 60 * T(.35)) > 0), .3)
x = throat(.42, 70, [(300, 1), (800, .8)], 24, .8); put('mire', 1.86, x * env(len(x), .15, .3), .5); put('mire', 2.27, crack(.3, 300, 5200, 30), 1.1); put('mire', 2.28, crack(.12, 1500, 9000, 70), .8); put('mire', 2.27, thump(52, .9), 1.0)
x = throat(1.7, 38, [(180, 1), (420, .7)], 13, .5); put('mire', 2.75, x * env(len(x), .3, .5), .34)
# Gaunt: it smells for you, twice, and finds you
for a, c in ((.92, 1300), (1.2, 1700), (1.62, 1500), (1.84, 2000)): put('gaunt', a, sniff(.24, c), .55)
x = throat(1.7, 82, [(380, 1), (880, .9), (1900, .5)], 27, .75, lambda u: 1.15 - .35 * u); put('gaunt', 2.52, x * env(len(x), .07, .5), .72); put('gaunt', 2.52, thump(50, .8), .5); put('gaunt', 2.6, band(noise(int(1.4 * SR)), 250, 900) * env(int(1.4 * SR), .1, .7) * (.5 + .5 * np.sin(2 * np.pi * 19 * T(1.4))) , .25)
# Kite: a leather sweep and a screech with two voices
for a, g in ((1.62, .9), (2.55, .5), (3.0, .6)): n = int(.6 * SR); put('kite', a, low(noise(n), 420) * np.sin(np.linspace(0, np.pi, n)) ** 2, g)
x = throat(1.35, 560, [(1150, 1), (2300, 1), (3900, .7)], 53, .3, lambda u: .75 + .75 * np.sin(np.pi * np.minimum(u * 1.25, 1)) - .25 * u); put('kite', 2.0, x * env(len(x), .06, .5), .42); x = throat(1.3, 96, [(420, 1), (900, .7)], 31, .5); put('kite', 2.02, x * env(len(x), .06, .5), .35)
# Pip: breath, a growl you feel, and then everything
for a, c in ((1.55, 700), (1.95, 850)): put('pip', a, sniff(.36, c), .7)
x = throat(1.5, 34, [(140, 1), (330, .8)], 11, .45); put('pip', 1.6, x * env(len(x), .5, .25), .5)
x = throat(2.5, 58, [(260, 1), (620, 1), (1400, .7), (2600, .35)], 23, .7, lambda u: .8 + .5 * np.sin(np.pi * np.minimum(u * 1.5, 1)) - .3 * u); put('pip', 2.93, x * env(len(x), .05, .45), 1.0); x = throat(2.3, 87, [(500, 1), (1100, .8)], 37, .5); put('pip', 2.95, x * env(len(x), .07, .5), .45); put('pip', 2.93, thump(38, 1.6), 1.1)
# the band breaks
put('eye', .78, crack(.5, 900, 8000, 16), .9); c = T(1.8); put('eye', .78, sum(np.sin(2 * np.pi * q * c) * np.exp(-c * d) for q, d in ((431, 5), (1187, 7), (1913, 9), (2733, 12))), .16); put('eye', .78, thump(44, 1.0), .9)
c = T(1.75); put('eye', .85, sum(np.sin(2 * np.pi * q * c + 2 * np.sin(2 * np.pi * 5.3 * c)) for q in (233, 247, 466, 703)) * env(len(c), .2, .25), .07)
# home: wind, and five notes somebody used to whistle
i0 = int(start['home'] * SR)
for a, f, d in ((.9, 1318.5, .34), (1.24, 1568, .34), (1.58, 1174.7, .5), (2.3, 1318.5, .34), (2.66, 987.8, 1.0)):
    q = T(d + .12); v = 1 + .006 * np.sin(2 * np.pi * 5.5 * q) * np.clip(q * 5, 0, 1); put('home', a, (np.sin(2 * np.pi * np.cumsum(f * v) / SR) + .06 * band(noise(len(q)), f * .9, f * 1.1)) * env(len(q), .12, .3), .1)
x = throat(1.8, 31, [(130, 1), (260, .5)], 7, .35); put('home', 3.45, x * env(len(x), .4, .55), .3)
ir = noise(int(1.9 * SR)) * np.exp(-T(1.9) * 3.6); ir = low(ir, 3200); wet = fftconvolve(out, ir)[:N]; wet /= np.abs(wet).max(); out = out + wet * .42
fade = int(.8 * SR); out[-fade:] *= np.linspace(1, 0, fade); out = np.tanh(out * 1.15); out *= .89 / np.abs(out).max()
w = wave.open(sys.argv[1], 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((out * 32767).astype('<i2').tobytes()); w.close(); print(round(N / SR, 2), 's', {k: round(v, 3) for k, v in start.items()})
