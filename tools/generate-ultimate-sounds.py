#!/usr/bin/env python3
"""The sounds of the four ultimates, made here from noise, sines and struck metal (docs/progression/combat-spectacle.md section 4). Each path sounds like its own
thing: Vanguard a hammer on an anvil, Reaver a blade drawn and then silence, Aetherwright a frozen lake that breaks, Bulwark doors of iron.

    python tools/generate-ultimate-sounds.py --listen FOLDER     to hear them
    python tools/generate-combat-sounds.py                       puts them into the mod with all the others
"""
import argparse
import importlib.util
from pathlib import Path

import numpy as np

spec = importlib.util.spec_from_file_location("combat_sounds", Path(__file__).resolve().parent / "generate-combat-sounds.py")
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
RATE, time, noise, band, low, put, glide, hall, chime = base.RATE, base.time, base.noise, base.band, base.low, base.put, base.glide, base.hall, base.chime

# How an anvil rings: not in tune with itself. (times the pitch, loudness, how fast it dies)
ANVIL = ((1.0, 1.0, 1.0), (1.51, 0.55, 1.3), (2.32, 0.6, 1.8), (2.94, 0.35, 2.4), (4.12, 0.30, 3.2), (5.43, 0.22, 4.5), (6.79, 0.14, 6.0))
GLASS = ((1.0, 1.0, 1.0), (2.76, 0.42, 1.9), (5.40, 0.22, 3.4), (8.93, 0.12, 5.5))


def struck(pitch, seconds, decay, parts, start=0.001):
    t = time(seconds)
    track = np.zeros_like(t)
    for ratio, loud, dies in parts:
        if pitch * ratio < 16000:
            track += loud * np.exp(-t * decay * dies) * (np.sin(2 * np.pi * pitch * ratio * t) + 0.6 * np.sin(2 * np.pi * pitch * ratio * 1.004 * t + ratio)) / 1.6
    return track * np.minimum(1, t / start)


def hammer(rng, pitch, seconds=0.9, decay=6.0):
    """Hammer on hot iron: a dull knock and the ring after it."""
    track = struck(pitch, seconds, decay, ANVIL) * 0.8
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 900, 7000) * np.exp(-t * 90), 0.0, 1.1)
    t = time(0.12)
    put(track, np.sin(2 * np.pi * 120 * t) * np.exp(-t * 38), 0.0, 0.7)
    return track


def thump(seconds, start, end, decay):
    return glide(seconds, start, end, 0.45) * np.exp(-time(seconds) * decay)


def rubble(rng, seconds, count, first=0.0):
    """Broken stone coming down: many small knocks, thinning out."""
    track = np.zeros(int(seconds * RATE))
    for _ in range(count):
        at = first + (seconds - first - 0.08) * rng.random() ** 1.9
        t = time(0.06)
        centre = rng.uniform(350, 2200)
        put(track, band(noise(rng, 0.06), centre * 0.7, centre * 1.5) * np.exp(-t * rng.uniform(60, 140)), at, rng.uniform(0.2, 1.0) * (1 - at / seconds))
    return track


def ready(rng):
    track = np.zeros(int(1.1 * RATE))
    put(track, chime(659.3, 1.0, 5.0), 0.0, 0.7)
    put(track, chime(987.8, 1.0, 4.4), 0.10, 1.0)
    return hall(rng, track, 0.8, 0.25)


def last_word_rise(rng):
    """Ends as the blade comes down: 29 ticks after it starts."""
    track = np.zeros(int(1.62 * RATE))
    t = time(1.45)
    roar = low(noise(rng, 1.45), 420) * (0.35 + 0.65 * (t / 1.45) ** 1.5) * np.minimum(1, t / 0.2)
    put(track, roar, 0.0, 1.5)
    for at, pitch, gain in ((0.12, 392, 0.65), (0.38, 440, 0.75), (0.64, 523, 0.9)):
        put(track, hammer(rng, pitch), at, gain)
    t = time(0.42)
    fall = band(noise(rng, 0.42), 250, 2600) * (t / 0.42) ** 2.4
    put(track, fall, 1.06, 1.7)
    put(track, glide(0.42, 340, 90, 1.4) * (t / 0.42) ** 2, 1.06, 0.5)
    t = time(0.12)
    put(track, band(noise(rng, 0.12), 400, 3000) * np.exp(-t * 40), 1.48, 0.5)
    return track


def last_word_land(rng):
    track = np.zeros(int(3.0 * RATE))
    put(track, thump(0.9, 105, 34, 5.0), 0.0, 1.15)
    t = time(0.35)
    put(track, low(noise(rng, 0.35), 2600) * np.exp(-t * 13), 0.0, 1.5)
    put(track, struck(196.0, 2.9, 1.5, ANVIL), 0.004, 1.15)
    put(track, struck(523.3, 2.2, 2.6, ANVIL), 0.004, 0.75)
    put(track, rubble(rng, 1.5, 70, 0.08), 0.0, 0.5)
    t = time(2.4)
    put(track, band(noise(rng, 2.4), 4500, 12000) * np.exp(-t * 1.6) * (0.6 + 0.4 * np.sin(t * 31) * np.sin(t * 7)), 0.15, 0.09)
    return hall(rng, track, 1.6, 0.30, 5000)


def nobody_saw_stance(rng):
    """Somebody goes low and the air tightens: a blade drawn back along the ground, nine ticks long."""
    track = np.zeros(int(0.55 * RATE))
    t = time(0.45)
    put(track, band(noise(rng, 0.45), 260, 900) * (t / 0.45) ** 2, 0.0, 0.9)
    put(track, band(noise(rng, 0.45), 2400, 5200) * (t / 0.45) ** 4 * (0.6 + 0.4 * np.sin(2 * np.pi * 31 * t) ** 2), 0.0, 0.5)
    put(track, thump(0.30, 96, 44, 9), 0.02, 0.8)
    return track


def nobody_saw_gone(rng):
    """A blade out of its sheath, and then nothing at all."""
    track = np.zeros(int(0.50 * RATE))
    t = time(0.26)
    sweep = noise(rng, 0.26)
    for lo, hi, start in ((1500, 3200, 0.0), (2600, 5200, 0.35), (4200, 9000, 0.7)):
        put(track, band(sweep, lo, hi) * np.exp(-((t / 0.26 - start - 0.1) / 0.32) ** 2), 0.0, 0.9)
    ring = struck(1865, 0.30, 9, ANVIL)
    put(track, ring * np.clip((0.22 - time(0.30)) / 0.02, 0, 1), 0.14, 0.32)
    put(track, thump(0.18, 120, 50, 18), 0.0, 0.5)
    return track


def nobody_saw_cut(rng):
    """Heard four ticks before the blow, which falls at its peak."""
    track = np.zeros(int(0.52 * RATE))
    t = time(0.19)
    put(track, band(noise(rng, 0.19), 900, 5200) * (t / 0.19) ** 3, 0.0, 0.9)
    t = time(0.07)
    put(track, band(noise(rng, 0.07), 2600, 11000) * np.exp(-t * 46), 0.185, 1.5)
    put(track, thump(0.14, 210, 70, 26), 0.185, 0.9)
    put(track, struck(1318, 0.32, 13, ANVIL), 0.19, 0.28)
    return track


def nobody_saw_back(rng):
    """The blade goes home: a scrape downwards and the click of the guard."""
    track = np.zeros(int(0.55 * RATE))
    t = time(0.24)
    sweep = noise(rng, 0.24)
    for lo, hi, start in ((4200, 8600, 0.0), (2400, 4800, 0.35), (1300, 2600, 0.7)):
        put(track, band(sweep, lo, hi) * np.exp(-((t / 0.24 - start - 0.1) / 0.32) ** 2), 0.0, 0.6)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 1200, 6000) * np.exp(-t * 110), 0.25, 1.5)
    put(track, thump(0.10, 260, 120, 32), 0.25, 0.7)
    return track


def nobody_saw_open(rng):
    """Five cuts open at once: each a hard crack and the tear after it, a hair apart, and under them the weight of all five."""
    track = np.zeros(int(1.9 * RATE))
    for i, at in enumerate((0.0, 0.016, 0.037, 0.052, 0.078)):
        t = time(0.05)
        put(track, band(noise(rng, 0.05), 1400 + 500 * i, 11000) * np.exp(-t * 75), at, 2.6)
        t = time(0.34)
        rip = band(noise(rng, 0.34), 700 + 260 * i, 3800 + 700 * i)
        teeth = 0.45 + 0.55 * (np.sin(2 * np.pi * (74 + 13 * i) * t * (1 - 0.5 * t)) > 0)
        put(track, rip * teeth * np.exp(-t * (8 + i)), at + 0.004, 1.7)
        put(track, struck(1480 + 210 * i, 0.5, 11, ANVIL), at, 0.13)
    put(track, thump(0.55, 150, 38, 7), 0.0, 1.4)
    t = time(0.16)
    put(track, low(noise(rng, 0.16), 900) * np.exp(-t * 26), 0.0, 1.2)
    t = time(0.30)
    put(track, band(noise(rng, 0.30), 240, 1300) * np.exp(-((t - 0.10) / 0.06) ** 2), 0.05, 1.6)
    put(track, low(rubble(rng, 0.8, 26, 0.1), 1500), 0.22, 0.5)
    return hall(rng, track, 1.5, 0.30, 2600)


def splinters(rng, seconds, count, first=0.0, spread=1.6):
    """Broken panes: short dry snaps with no note in them, thinning out."""
    track = np.zeros(int(seconds * RATE))
    for _ in range(count):
        at = first + (seconds - first - 0.05) * rng.random() ** spread
        t = time(0.045)
        centre = rng.uniform(2200, 7600)
        put(track, band(noise(rng, 0.045), centre * 0.8, min(15500, centre * 1.7)) * np.exp(-t * rng.uniform(90, 220)), at, rng.uniform(0.15, 1.0) * (1 - 0.7 * at / seconds))
    return track


def snap(rng, weight=1.0):
    """Thick ice giving way: a hard crack, its body, and the long groan that runs off through the sheet."""
    track = np.zeros(int(1.1 * RATE))
    t = time(0.035)
    put(track, band(noise(rng, 0.035), 1500, 12000) * np.exp(-t * 110), 0.0, 3.4)
    t = time(0.14)
    put(track, band(noise(rng, 0.14), 260, 1700) * np.exp(-t * 30), 0.002, 3.0 * weight)
    put(track, thump(0.32, 190, 48, 13), 0.0, 0.9 * weight)
    run = glide(0.75, 1650, 210, 0.35)      # how a frozen lake sounds when a crack runs across it
    t = time(0.75)
    put(track, run * np.exp(-t * 7.5) * np.minimum(1, t / 0.004), 0.004, 0.30)
    return track


def falling_sky_rise(rng):
    """The air goes up with them: a long breath inwards that climbs, and something very low waking under it. Its end is where the sky breaks, 0.8 s on."""
    track = np.zeros(int(1.0 * RATE))
    t = time(0.80)
    swell = (t / 0.80) ** 2.2 * np.clip((0.80 - t) / 0.03, 0, 1)
    air = noise(rng, 0.80)
    for lo, hi, start in ((180, 520, 0.0), (420, 1200, 0.35), (1100, 3400, 0.7)):
        put(track, band(air, lo, hi) * np.exp(-((t / 0.80 - start - 0.25) / 0.30) ** 2) * swell ** 0.5, 0.0, 2.4)
    put(track, glide(0.80, 38, 74, 1.4) * swell, 0.0, 0.7)
    put(track, glide(0.80, 57, 111, 1.4) * swell, 0.0, 0.5)
    return track


def falling_sky_crack(rng):
    """The sky gives way in three jerks (ticks 0, 3 and 5), its pieces come loose (from tick 6), and behind it is a cold wind out of a very large place. Gone by tick 17."""
    track = np.zeros(int(1.9 * RATE))
    for at, loud, weight in ((0.0, 1.0, 1.25), (0.13, 0.62, 0.7), (0.26, 0.85, 0.9)):
        put(track, snap(rng, weight), at, loud)
    put(track, splinters(rng, 0.62, 58, 0.0, 0.9), 0.27, 1.5)
    t = time(1.05)
    wind = np.sin(np.pi * np.clip(t / 1.05, 0, 1)) ** 1.4
    put(track, band(noise(rng, 1.05), 90, 480) * wind, 0.24, 0.8)
    put(track, band(noise(rng, 1.05), 700, 1900) * wind * (0.7 + 0.3 * np.sin(2 * np.pi * 2.3 * t)), 0.24, 0.16)
    put(track, glide(1.0, 62, 41, 1.0) * wind[:int(1.0 * RATE)], 0.24, 0.35)
    return hall(rng, track, 1.7, 0.34, 3600)


def falling_sky_pull(rng):
    """Both arms come down, and all of it with them."""
    track = np.zeros(int(0.62 * RATE))
    t = time(0.30)
    rush = noise(rng, 0.30)
    put(track, band(rush, 240, 1500) * (t / 0.30) ** 2.4, 0.0, 2.2)
    put(track, band(rush, 1500, 6000) * (t / 0.30) ** 4, 0.0, 2.0)
    put(track, glide(0.30, 160, 52, 0.7) * (t / 0.30) ** 1.6, 0.0, 0.35)
    t = time(0.22)
    put(track, band(noise(rng, 0.22), 500, 3200) * np.exp(-t * 17), 0.29, 0.5)
    return track


def falling_sky_star(rng):
    """A pane as tall as somebody goes into the ground, and through whoever stood there."""
    track = np.zeros(int(0.75 * RATE))
    put(track, thump(0.24, 175, 50, 15), 0.0, 1.0)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 1700, 13000) * np.exp(-t * 80), 0.0, 3.4)
    t = time(0.11)
    put(track, band(noise(rng, 0.11), 320, 1500) * np.exp(-t * 32), 0.0, 3.0)
    put(track, splinters(rng, 0.42, 24, 0.0, 1.8), 0.012, 2.0)
    put(track, low(rubble(rng, 0.4, 8), 1600), 0.05, 0.5)
    return hall(rng, track, 0.7, 0.16, 5000)


def falling_sky_last(rng):
    """The largest of them."""
    track = np.zeros(int(2.0 * RATE))
    put(track, thump(0.85, 125, 30, 4.6), 0.0, 1.7)
    put(track, snap(rng, 1.4), 0.0, 1.2)
    t = time(0.30)
    put(track, low(noise(rng, 0.30), 1200) * np.exp(-t * 14), 0.0, 1.7)
    put(track, splinters(rng, 0.95, 95, 0.0, 2.0), 0.02, 2.2)
    put(track, rubble(rng, 1.1, 40), 0.10, 1.2)
    return hall(rng, track, 1.7, 0.30, 4200)


def plate(rng, weight=1.0):
    """A door of iron that is struck or set down: a dull blow, and a body that is dead at once. Nothing in it rings."""
    track = np.zeros(int(0.42 * RATE))
    t = time(0.04)
    put(track, band(noise(rng, 0.04), 1100, 6500) * np.exp(-t * 120), 0.0, 1.9)
    t = time(0.18)
    put(track, band(noise(rng, 0.18), 210, 1100) * np.exp(-t * 28), 0.0, 2.6 * weight)
    for pitch, loud, dies in ((173, 0.9, 19), (291, 0.55, 25), (447, 0.40, 31), (823, 0.22, 40)):
        pitch *= rng.uniform(0.94, 1.06)
        t = time(0.36)
        put(track, np.sin(2 * np.pi * pitch * t) * np.exp(-t * dies), 0.0, loud * weight)
    put(track, thump(0.24, 120, 46, 17), 0.0, 0.9 * weight)
    return track


def hold_here_stand(rng):
    """The weapon goes into the ground, and twelve shields stand up out of it, from the front round to the back, both ways at once (from tick 0.6, two to the tick)."""
    track = np.zeros(int(1.9 * RATE))
    put(track, thump(0.40, 140, 42, 9), 0.0, 1.6)
    t = time(0.10)
    put(track, band(noise(rng, 0.10), 500, 4200) * np.exp(-t * 44), 0.0, 2.2)
    t = time(0.62)
    grind = band(noise(rng, 0.62), 160, 900) * (0.6 + 0.4 * np.sin(2 * np.pi * 31 * t))
    put(track, grind * np.sin(np.pi * np.clip(t / 0.62, 0, 1)) ** 0.8, 0.02, 1.5)
    for i in range(6):
        put(track, plate(rng, 0.8), 0.13 + 0.0475 * i, 0.50 + 0.05 * i)
        put(track, plate(rng, 0.8), 0.15 + 0.0475 * i, 0.40 + 0.05 * i)
    put(track, plate(rng, 1.6), 0.42, 1.1)
    put(track, rubble(rng, 0.9, 30), 0.30, 0.7)
    return hall(rng, track, 1.4, 0.24, 3200)


def hold_here_knock(rng):
    """Something strikes the wall."""
    track = np.zeros(int(0.6 * RATE))
    put(track, plate(rng, 1.0), 0.0, 1.0)
    t = time(0.03)
    put(track, band(noise(rng, 0.03), 3000, 12000) * np.exp(-t * 170), 0.0, 1.4)
    return hall(rng, track, 0.6, 0.16, 3500)


def hold_here_fall(rng):
    """The second stroke; the wall groans and goes over; and a fifth of a second on (tick 4) all of it meets the ground."""
    track = np.zeros(int(2.6 * RATE))
    put(track, thump(0.18, 170, 60, 20), 0.0, 1.1)
    t = time(0.07)
    put(track, band(noise(rng, 0.07), 700, 5200) * np.exp(-t * 60), 0.0, 1.5)
    t = time(0.20)
    rush = noise(rng, 0.20)
    put(track, band(rush, 200, 1300) * (t / 0.20) ** 2.2, 0.0, 1.6)
    put(track, band(rush, 1300, 5200) * (t / 0.20) ** 3.5, 0.0, 0.9)
    for i in range(12):
        put(track, plate(rng, 1.3), 0.197 + 0.011 * rng.random(), 0.75)
    put(track, thump(0.95, 118, 28, 4.4), 0.2, 2.6)
    t = time(0.34)
    put(track, low(noise(rng, 0.34), 1500) * np.exp(-t * 12), 0.2, 2.4)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 1500, 9000) * np.exp(-t * 80), 0.2, 3.0)
    put(track, rubble(rng, 1.5, 70), 0.30, 1.5)
    return hall(rng, track, 1.7, 0.30, 4200)


def finish_grab(rng):
    """A hand on a collar, and a weapon drawn back."""
    track = np.zeros(int(0.7 * RATE))
    t = time(0.06)
    put(track, band(noise(rng, 0.06), 400, 3200) * np.exp(-t * 60), 0.0, 1.2)
    put(track, thump(0.14, 170, 80, 24), 0.0, 0.9)
    t = time(0.40)
    put(track, band(noise(rng, 0.40), 1400, 5200) * np.sin(np.pi * t / 0.40) ** 2, 0.16, 0.35)
    put(track, struck(1180, 0.4, 9, ANVIL, 0.05), 0.22, 0.16)
    return track


def finish_thrust(rng):
    """Straight through: steel, what it meets, and steel again on the other side."""
    track = np.zeros(int(0.75 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 2600, 11000) * np.exp(-t * 70), 0.0, 1.2)
    put(track, thump(0.22, 190, 62, 17), 0.015, 1.2)
    t = time(0.13)
    put(track, low(noise(rng, 0.13), 1500) * np.exp(-t * 30), 0.02, 1.2)
    put(track, struck(1046, 0.6, 7.5, ANVIL), 0.05, 0.35)
    return track


def finish_split(rng):
    """Down through all of it and into the ground."""
    track = np.zeros(int(1.0 * RATE))
    t = time(0.07)
    put(track, band(noise(rng, 0.07), 1200, 8000) * np.exp(-t * 50), 0.0, 1.2)
    put(track, thump(0.35, 150, 44, 11), 0.03, 1.3)
    t = time(0.22)
    put(track, low(noise(rng, 0.22), 1900) * np.exp(-t * 20), 0.03, 1.3)
    put(track, struck(262, 0.8, 7, ANVIL), 0.05, 0.6)
    put(track, rubble(rng, 0.5, 14, 0.05), 0.05, 0.35)
    return track


def carried(track, less=0.62):
    """The deepest of it held back, so that a small loudspeaker carries what is left."""
    return track - less * low(track, 190)


def body_down(rng, weight=1.0):
    """A body meets the ground: cloth and weight, nothing hard."""
    track = np.zeros(int(0.5 * RATE))
    put(track, thump(0.30, 125, 48, 15), 0.0, 1.5 * weight)
    t = time(0.20)
    put(track, band(noise(rng, 0.20), 160, 1300) * np.exp(-t * 24), 0.0, 2.0 * weight)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 1300, 5200) * np.exp(-t * 60), 0.004, 0.7 * weight)
    put(track, low(noise(rng, 0.25), 700) * np.exp(-time(0.25) * 16), 0.06, 0.8 * weight)
    return track


def wet(rng, seconds=0.16, weight=1.0):
    """What a blade goes into."""
    t = time(seconds)
    track = band(noise(rng, seconds), 350, 2600) * (0.45 + 0.55 * np.abs(np.sin(2 * np.pi * (38 + 60 * t) * t))) * np.exp(-t * 5.0 / seconds)
    return track * 1.9 * weight


def rush(rng, seconds, low_end, high_end, loudest):
    """Something quick goes through the air; {loudest}: where in it, 0 to 1."""
    t = time(seconds)
    shape = np.where(t < loudest * seconds, (t / max(1e-3, loudest * seconds)) ** 2, np.exp(-(t - loudest * seconds) * 6 / seconds))
    return band(noise(rng, seconds), low_end, high_end) * shape


def finish_trip(rng):
    """A leg is taken away (tick 3), and all of it lies there (tick 6)."""
    track = np.zeros(int(0.95 * RATE))
    put(track, rush(rng, 0.20, 350, 2600, 0.6), 0.0, 1.0)
    t = time(0.09)
    put(track, band(noise(rng, 0.09), 260, 1800) * np.exp(-t * 48), 0.12, 2.0)
    put(track, thump(0.12, 210, 95, 28), 0.12, 0.8)
    put(track, body_down(rng), 0.30, 1.0)
    return carried(track)


def finish_chop(rng):
    """An axe, all the way down: through it, and into the ground."""
    track = np.zeros(int(1.1 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 900, 6500) * np.exp(-t * 75), 0.0, 2.6)
    put(track, wet(rng, 0.14), 0.005, 1.1)
    put(track, thump(0.40, 135, 38, 10), 0.012, 1.9)
    t = time(0.24)
    put(track, band(noise(rng, 0.24), 180, 1500) * np.exp(-t * 19), 0.015, 2.2)
    put(track, rubble(rng, 0.6, 16, 0.04), 0.05, 0.5)
    put(track, body_down(rng, 0.45), 0.24, 0.6)                             # its head, a little way off
    return carried(track)


def finish_nail(rng):
    """A great weight let fall."""
    track = np.zeros(int(1.6 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 700, 6000) * np.exp(-t * 70), 0.0, 3.0)
    put(track, thump(0.70, 128, 30, 5.6), 0.0, 2.6)
    t = time(0.30)
    put(track, low(noise(rng, 0.30), 1500) * np.exp(-t * 14), 0.004, 2.8)
    put(track, wet(rng, 0.12, 0.8), 0.01, 0.8)
    t = time(0.22)
    put(track, np.sin(2 * np.pi * 196 * t) * np.exp(-t * 26), 0.0, 0.7)      # iron, dead at once
    put(track, rubble(rng, 1.1, 46, 0.05), 0.06, 1.2)
    return hall(rng, carried(track, 0.5), 0.9, 0.16, 3000)


def finish_loose(rng):
    """A string, and an arrow that goes a long way up."""
    track = np.zeros(int(1.0 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 900, 6000) * np.exp(-t * 80), 0.0, 1.7)
    t = time(0.16)
    put(track, np.sin(2 * np.pi * (150 - 160 * t) * t) * np.exp(-t * 26), 0.0, 1.2)
    t = time(0.80)
    air = band(noise(rng, 0.80), 900, 3600)
    put(track, air * np.exp(-t * 5.2) * np.clip(t / 0.02, 0, 1), 0.01, 0.9)
    return carried(track)


def finish_pierce(rng):
    """It comes back: from very high, nearer and nearer, and there (tick 4)."""
    track = np.zeros(int(1.0 * RATE))
    t = time(0.20)
    put(track, band(noise(rng, 0.20), 1100, 5200) * (t / 0.20) ** 3, 0.0, 1.5)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 1000, 7000) * np.exp(-t * 75), 0.20, 2.6)
    put(track, wet(rng, 0.13), 0.202, 1.1)
    put(track, thump(0.26, 165, 55, 16), 0.205, 1.6)
    t = time(0.16)
    put(track, band(noise(rng, 0.16), 220, 1400) * np.exp(-t * 26), 0.21, 1.8)
    t = time(0.30)
    put(track, np.sin(2 * np.pi * 88 * t) * np.sin(2 * np.pi * 23 * t) * np.exp(-t * 12), 0.22, 0.7)   # the shaft trembles
    return carried(track)


def finish_throw(rng):
    """Thrown; it is hit (tick 2), and the point is in the ground behind it (tick 4)."""
    track = np.zeros(int(1.0 * RATE))
    put(track, rush(rng, 0.16, 400, 4200, 0.45), 0.0, 1.6)
    put(track, wet(rng, 0.15), 0.10, 1.3)
    put(track, thump(0.20, 175, 62, 18), 0.10, 1.5)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 900, 6500) * np.exp(-t * 80), 0.10, 1.8)
    put(track, thump(0.32, 120, 42, 12), 0.20, 1.6)
    t = time(0.18)
    put(track, band(noise(rng, 0.18), 200, 1500) * np.exp(-t * 24), 0.20, 2.2)
    t = time(0.40)
    put(track, np.sin(2 * np.pi * 74 * t) * np.sin(2 * np.pi * 19 * t) * np.exp(-t * 9), 0.21, 0.9)    # the shaft trembles
    put(track, rubble(rng, 0.5, 12, 0.04), 0.24, 0.4)
    return carried(track)


def finish_pull(rng):
    """Out of it, and there is nothing left that holds it up (tick 5)."""
    track = np.zeros(int(0.9 * RATE))
    t = time(0.17)
    put(track, band(noise(rng, 0.17), 420, 3200) * (0.4 + 0.6 * np.abs(np.sin(2 * np.pi * 46 * t))) * np.sin(np.pi * t / 0.17) ** 0.7, 0.0, 1.6)
    t = time(0.12)
    put(track, band(noise(rng, 0.12), 2600, 8000) * np.exp(-t * 26), 0.05, 0.7)
    put(track, thump(0.10, 150, 85, 30), 0.0, 0.8)
    put(track, body_down(rng), 0.26, 1.0)
    return carried(track)


def finish_low_cut(rng):
    """Past it, once. Hardly anything."""
    track = np.zeros(int(0.5 * RATE))
    put(track, rush(rng, 0.17, 1300, 7500, 0.35), 0.0, 1.5)
    put(track, wet(rng, 0.10, 0.8), 0.03, 0.8)
    put(track, thump(0.10, 200, 90, 30), 0.03, 0.5)
    return carried(track)


def finish_halves(rng):
    """It comes apart: the one half (tick 8), and the other (tick 12)."""
    track = np.zeros(int(1.2 * RATE))
    put(track, wet(rng, 0.34, 1.1), 0.0, 1.2)
    t = time(0.30)
    put(track, low(noise(rng, 0.30), 900) * np.sin(np.pi * t / 0.30), 0.0, 0.9)
    put(track, body_down(rng, 0.8), 0.40, 1.0)
    put(track, body_down(rng, 0.7), 0.61, 0.9)
    return carried(track)


def unmake_lift(rng):
    """Glass that is bent and does not break yet: ends as it does, 15 ticks after it starts."""
    track = np.zeros(int(0.80 * RATE))
    t = time(0.75)
    for pitch, gain in ((523.3, 0.7), (784.0, 0.6), (1174.7, 0.45), (1760.0, 0.25)):
        slide = 1 + 0.12 * (t / 0.75) ** 2
        put(track, np.sin(2 * np.pi * np.cumsum(pitch * slide) / RATE) * (t / 0.75) ** 1.7, 0.0, gain)
    for i in range(6):
        put(track, struck(rng.uniform(2400, 5200), 0.12, 34, GLASS), 0.18 + 0.09 * i, 0.12 + 0.05 * i)
    track[int(0.75 * RATE):] = 0
    return track


def unmake_apart(rng):
    """It gives, and the pieces go out one at a time."""
    track = np.zeros(int(1.5 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 2400, 12000) * np.exp(-t * 60), 0.0, 1.0)
    put(track, struck(659.3, 0.9, 5.5, GLASS), 0.0, 0.8)
    put(track, thump(0.25, 140, 50, 13), 0.0, 0.9)
    for i in range(11):
        put(track, struck(2093.0 * 0.93 ** i, 0.30, 15, GLASS), 0.15 + 0.085 * i, 0.30 - 0.018 * i)
    return hall(rng, track, 0.9, 0.35)


# name: (maker, versions, how far it is heard in blocks, peak)
SOUNDS = {
    "ready": (ready, 1, 16, 0.45),
    "last_word.rise": (last_word_rise, 1, 48, 0.72),
    "last_word.land": (last_word_land, 2, 64, 0.97),
    "nobody_saw.stance": (nobody_saw_stance, 1, 24, 0.55),
    "nobody_saw.gone": (nobody_saw_gone, 1, 32, 0.75),
    "nobody_saw.cut": (nobody_saw_cut, 3, 32, 0.85),
    "nobody_saw.back": (nobody_saw_back, 1, 32, 0.65),
    "nobody_saw.open": (nobody_saw_open, 2, 56, 0.96),
    "falling_sky.rise": (falling_sky_rise, 1, 32, 0.62),
    "falling_sky.crack": (falling_sky_crack, 1, 64, 0.94),
    "falling_sky.pull": (falling_sky_pull, 1, 32, 0.70),
    "falling_sky.star": (falling_sky_star, 4, 48, 0.86),
    "falling_sky.last": (falling_sky_last, 1, 64, 0.97),
    "hold_here.stand": (hold_here_stand, 1, 56, 0.90),
    "hold_here.knock": (hold_here_knock, 4, 32, 0.70),
    "hold_here.fall": (hold_here_fall, 1, 64, 0.97),
    "finisher.grab": (finish_grab, 1, 16, 0.60),
    "finisher.thrust": (finish_thrust, 2, 24, 0.90),
    "finisher.split": (finish_split, 2, 24, 0.92),
    "finisher.trip": (finish_trip, 2, 20, 0.85),
    "finisher.chop": (finish_chop, 1, 28, 0.94),
    "finisher.nail": (finish_nail, 1, 32, 0.95),
    "finisher.loose": (finish_loose, 1, 24, 0.75),
    "finisher.pierce": (finish_pierce, 1, 28, 0.92),
    "finisher.throw": (finish_throw, 1, 28, 0.92),
    "finisher.pull": (finish_pull, 1, 24, 0.85),
    "finisher.low_cut": (finish_low_cut, 1, 20, 0.75),
    "finisher.halves": (finish_halves, 1, 24, 0.88),
    "finisher.lift": (unmake_lift, 1, 24, 0.55),
    "finisher.apart": (unmake_apart, 2, 32, 0.80),
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path)
    args = parser.parse_args()
    for name, (maker, versions, _, peak) in SOUNDS.items():
        track = base.made(name, maker, 1, peak)
        base.describe(name, track)
        if args.listen:
            args.listen.mkdir(parents=True, exist_ok=True)
            base.write(track, args.listen / f"{name}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
