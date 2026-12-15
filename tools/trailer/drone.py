#!/usr/bin/env python3
"""A placeholder music bed for test edits: a slow, seeded ambient pad written as a 48 kHz stereo WAV.

  python tools/trailer/drone.py --seconds 12 --out build/trailer/audio/drone.wav

It exists so an edit can be timed and mixed before the real music is chosen (plans/trailer/feasibility.md, "Music"). It is
original (synthesised here, nothing sampled), so it is safe to upload, but it is not trailer music: replace it.
"""
import argparse
import os
import wave

import numpy as np

RATE = 48000


def pad(seconds, seed=3):
    rng = np.random.default_rng(seed)
    t = np.arange(int(seconds * RATE)) / RATE
    # D minor add9, spread over three octaves; each voice slightly detuned left and right.
    notes = [73.42, 110.00, 146.83, 174.61, 220.00, 329.63]
    left = np.zeros_like(t)
    right = np.zeros_like(t)
    for i, f in enumerate(notes):
        amp = 0.16 / (1 + i * 0.35)
        lfo = 0.6 + 0.4 * np.sin(2 * np.pi * (0.05 + 0.02 * i) * t + rng.uniform(0, 6.28))
        for det, ch in ((-0.15, 'l'), (0.15, 'r')):
            ph = rng.uniform(0, 6.28)
            v = np.sin(2 * np.pi * (f + det) * t + ph) + 0.25 * np.sin(2 * np.pi * 2 * (f + det) * t + ph)
            if ch == 'l':
                left += amp * lfo * v
            else:
                right += amp * lfo * v
    # Soft wind: white noise through a moving one-pole low-pass.
    noise = rng.normal(0, 1, t.size)
    wind = np.empty_like(noise)
    acc = 0.0
    k = 0.004
    for n in range(noise.size):
        acc += k * (noise[n] - acc)
        wind[n] = acc
    wind *= 0.5 * (0.6 + 0.4 * np.sin(2 * np.pi * 0.07 * t))
    left += wind
    right += np.roll(wind, 900)
    # Swell in over 3 s, out over 2 s.
    env = np.minimum(1, t / 3.0) * np.minimum(1, (seconds - t) / 2.0).clip(0, 1)
    stereo = np.stack([left * env, right * env], axis=1)
    stereo /= max(1e-9, np.abs(stereo).max()) / 0.7
    return (stereo * 32767).astype('<i2')


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--seconds', type=float, default=12)
    p.add_argument('--out', required=True)
    p.add_argument('--seed', type=int, default=3)
    a = p.parse_args()
    os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
    data = pad(a.seconds, a.seed)
    with wave.open(a.out, 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data.tobytes())
    print('wrote', a.out, '(%.1f s)' % a.seconds)


if __name__ == '__main__':
    main()
