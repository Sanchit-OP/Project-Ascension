#!/usr/bin/env python3
"""The sounds the legendaries make for what they do, each from who the item is (docs/progression/legendary-sounds.md). Nothing is taken from the game or from
anybody else: noise, sines and struck metal, the same every time.

Six items borrowed a Minecraft sound; those have two versions, A and B, for Sanchit to pick from. {PICKED} says which one is in the game.

    python tools/generate-persona-sounds.py --listen FOLDER      to hear all of them
    python tools/generate-combat-sounds.py                       puts the picked ones into the mod with all the others
"""
import argparse
import importlib.util
from pathlib import Path

import numpy as np
from scipy.signal import butter, sosfilt, sosfiltfilt

spec = importlib.util.spec_from_file_location("ultimate_sounds", Path(__file__).resolve().parent / "generate-ultimate-sounds.py")
ult = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ult)
base = ult.base
RATE, time, noise, band, low, put, glide, hall = base.RATE, base.time, base.noise, base.band, base.low, base.put, base.glide, base.hall
struck, thump, ANVIL, GLASS = ult.struck, ult.thump, ult.ANVIL, ult.GLASS

BELL = ((0.5, 0.55, 0.7), (1.0, 1.0, 1.0), (1.19, 0.7, 1.2), (1.5, 0.45, 1.5), (2.0, 0.8, 1.7), (2.74, 0.35, 2.4), (3.0, 0.3, 2.8), (4.07, 0.25, 3.8), (5.4, 0.12, 5.0))


def high(signal, cut):
    return sosfilt(butter(2, cut, "highpass", fs=RATE, output="sos"), signal)


def lighter(track, most=0.52):
    """Takes weight off the bottom until no more than {most} of the strength lies under 180 Hz: a laptop's speakers play nothing down there."""
    deep = sosfiltfilt(butter(2, 180, "lowpass", fs=RATE, output="sos"), track)
    rest = track - deep
    share = np.sum(deep ** 2) / (np.sum(deep ** 2) + np.sum(rest ** 2))
    return track if share <= most else rest + deep * np.sqrt(most / (1 - most) * (1 - share) / share)


def swell(seconds, top, before=2.0, after=2.0):
    """A hill: up to 1 at {top} (a share of the whole) and down again."""
    t = np.linspace(0, 1, int(seconds * RATE))
    return np.where(t < top, (t / top) ** before, np.clip((1 - t) / (1 - top), 0, 1) ** after)


def tear(rng, seconds, first, last, threads=170):
    """Cloth torn: threads snapping one after another, faster and faster, over the hiss of the edge."""
    track = band(noise(rng, seconds), min(first, last), max(first, last)) * 0.35
    for _ in range(threads):
        at = seconds * rng.random() ** 0.75 * 0.96
        t = time(0.012)
        centre = first + (last - first) * (at / seconds) * rng.uniform(0.6, 1.2)
        put(track, band(noise(rng, 0.012), centre * 0.6, min(centre * 1.6, 16000)) * np.exp(-t * 420), at, rng.uniform(0.6, 2.4))
    return track


def scrape(rng, seconds, centre, grain=90):
    """Stone on stone: a low rasp that catches and lets go."""
    t = time(seconds)
    catch = np.repeat(rng.random(int(seconds * grain) + 1), RATE // grain + 1)[:len(t)]
    catch = low(catch, 160)
    return (band(noise(rng, seconds), centre * 0.6, centre * 2.2) + 0.5 * band(noise(rng, seconds), centre * 3, centre * 6)) * (0.25 + catch)


def links(rng, seconds, count, size=1.0, spread=1.0):
    """A chain moving: many small iron rings knocking together."""
    track = np.zeros(int(seconds * RATE))
    for _ in range(count):
        at = (seconds - 0.12) * rng.random() ** spread
        pitch = rng.uniform(900, 2300) / size
        put(track, struck(pitch, 0.14, rng.uniform(26, 60), ANVIL, 0.0006), at, rng.uniform(0.15, 1.0))
        t = time(0.01)
        put(track, band(noise(rng, 0.01), 1500, 7000) * np.exp(-t * 400), at, 0.5)
    return track


def voice(rng, seconds, pitch, formants, rough=0.0, breath=0.0, bend=0.0):
    """Something with a throat: a buzz through {formants}, each (pitch, loudness). {rough}: how much it rattles."""
    t = time(seconds)
    wander = np.cumsum(rng.normal(0, 1, len(t))) / RATE
    line = pitch * (1 + bend * t / seconds) * (1 + 0.004 * np.sin(2 * np.pi * 4.7 * t) + 0.6 * low(wander, 6))
    phase = np.cumsum(line) / RATE
    buzz = 2 * (phase % 1) - 1
    if rough:
        buzz = buzz * (1 - rough + rough * np.abs(np.sin(np.pi * phase / 2 + 0.7 * np.sin(2 * np.pi * 23 * t))) ** 2 * 2)
    source = buzz + breath * noise(rng, seconds)
    track = np.zeros(len(t))
    for centre, loud in formants:
        track += loud * band(source, centre * 0.82, centre * 1.2)
    return track


def heart(rng, loud=1.0):
    """One beat of a big heart: two knocks, felt more than heard, with the skin over them so that small speakers have something to play."""
    track = np.zeros(int(0.45 * RATE))
    for at, start, gain in ((0.0, 88, 1.0), (0.17, 74, 0.72)):
        put(track, thump(0.24, start, 42, 15), at, gain)
        t = time(0.09)
        put(track, band(noise(rng, 0.09), 120, 520) * np.exp(-t * 55), at, 0.9 * gain)
    return track * loud


# --- the six that borrowed ---

def wraith_a(rng):
    """Cloth torn slowly, run backwards; nothing for an instant; the same tear closes, and a cold breath."""
    track = np.zeros(int(1.25 * RATE))
    rip = tear(rng, 0.34, 900, 6200)
    put(track, (rip * np.linspace(1, 0.15, len(rip)))[::-1], 0.0, 1.0)
    put(track, glide(0.34, 95, 260, 1.6) * np.linspace(0, 1, int(0.34 * RATE)) ** 2, 0.0, 0.45)
    shut = tear(rng, 0.20, 5200, 1400, 90)
    put(track, shut * np.linspace(1, 0, len(shut)) ** 0.8, 0.42, 0.95)
    put(track, thump(0.22, 150, 58, 15), 0.42, 0.8)
    cold = band(noise(rng, 0.62), 1700, 4200) * swell(0.62, 0.18, 1.5, 2.2) + 0.7 * band(noise(rng, 0.62), 600, 1000) * swell(0.62, 0.25, 1.5, 2.4)
    put(track, cold, 0.56, 0.55)
    return hall(rng, track, 0.7, 0.22)


def wraith_b(rng):
    """A blade heard through a wall: a voice in the steel is drawn in, and the ring comes out of nowhere where you arrive."""
    track = np.zeros(int(1.4 * RATE))
    t = time(0.36)
    ring = struck(740, 0.36, 5, GLASS) + 0.7 * struck(987, 0.36, 5, GLASS)
    put(track, ring[::-1] * (t / 0.36) ** 1.5, 0.0, 0.8)
    whisper = voice(rng, 0.36, 170, ((620, 1.0), (1180, 0.8), (2500, 0.5)), 0.0, 1.6, 0.5)
    put(track, whisper * (t / 0.36) ** 2, 0.0, 1.2)
    put(track, struck(554, 1.0, 4.5, GLASS), 0.41, 0.75)
    put(track, struck(831, 0.9, 6.0, GLASS), 0.41, 0.35)
    put(track, thump(0.2, 170, 62, 16), 0.41, 0.8)
    out = voice(rng, 0.5, 150, ((520, 1.0), (1050, 0.6)), 0.0, 2.4, -0.4)
    put(track, out * swell(0.5, 0.1, 1.0, 2.5), 0.45, 0.6)
    return hall(rng, track, 1.0, 0.35)


def darken_a(rng):
    """Black iron gives: one deep crack, a short roar of furnace air, and a hot hiss as the shield closes."""
    track = np.zeros(int(1.35 * RATE))
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 700, 6000) * np.exp(-t * 95), 0.0, 1.5)
    put(track, struck(138, 0.7, 9, ANVIL), 0.0, 0.8)
    put(track, thump(0.4, 125, 44, 9), 0.0, 1.2)
    t = time(0.75)
    fire = low(noise(rng, 0.75), 900) * swell(0.75, 0.16, 1.0, 1.6) * (0.75 + 0.25 * low(rng.normal(0, 40, len(t)), 18))
    put(track, fire, 0.03, 1.6)
    put(track, band(noise(rng, 0.75), 900, 2600) * swell(0.75, 0.14, 1.0, 2.2), 0.03, 0.5)
    put(track, high(noise(rng, 0.6), 4200) * swell(0.6, 0.08, 1.0, 2.6), 0.42, 0.28)
    return track


def darken_b(rng):
    """The creak first, very short, then the iron splits along its length and rings like a struck stove."""
    track = np.zeros(int(1.4 * RATE))
    creak = voice(rng, 0.11, 210, ((900, 1.0), (1700, 0.8), (2900, 0.5)), 0.8, 0.1, 0.7)
    put(track, creak * np.linspace(0.2, 1, len(creak)), 0.0, 0.9)
    for at, gain in ((0.10, 1.0), (0.135, 0.7), (0.165, 0.5)):
        t = time(0.04)
        put(track, band(noise(rng, 0.04), 900, 8000) * np.exp(-t * 120), at, 1.4 * gain)
    put(track, struck(185, 1.0, 5.5, ANVIL), 0.10, 0.9)
    put(track, struck(92, 1.0, 4.5, ((1, 1, 1), (2.3, 0.6, 1.4), (3.9, 0.4, 2.2))), 0.10, 0.9)
    put(track, low(noise(rng, 0.6), 700) * swell(0.6, 0.2, 1.0, 1.8), 0.12, 1.2)
    put(track, high(noise(rng, 0.45), 5000) * swell(0.45, 0.1, 1.0, 2.4), 0.5, 0.22)
    return track


def judge_prime_a(rng):
    """A low note like a choir behind a door. It says that the next blow is a verdict."""
    track = np.zeros(int(1.7 * RATE))
    for pitch, gain in ((98.0, 1.0), (146.8, 0.8), (196.0, 0.6), (293.7, 0.25)):
        for apart in (0.996, 1.0, 1.005):
            put(track, voice(rng, 1.6, pitch * apart, ((430, 1.0), (760, 0.8), (2300, 0.12)), 0.0, 0.05) * swell(1.6, 0.22, 1.3, 1.5), 0.0, gain * 0.5)
    put(track, struck(196, 1.2, 4, BELL), 0.0, 0.35)
    return hall(rng, track, 1.4, 0.4, 3500)


def judge_prime_b(rng):
    """The hammer is lifted: its weight in the handle, then iron humming in the raised hand."""
    track = np.zeros(int(1.3 * RATE))
    t = time(0.3)
    put(track, low(noise(rng, 0.3), 1200) * swell(0.3, 0.7, 2.0, 1.0), 0.0, 0.7)
    put(track, struck(233, 1.2, 3.2, BELL)[::-1][:int(0.3 * RATE)] * (t / 0.3) ** 2, 0.0, 1.0)
    hum = struck(116.5, 1.0, 2.4, BELL, 0.02) * (0.75 + 0.25 * np.sin(2 * np.pi * 7 * time(1.0)))
    put(track, hum, 0.26, 1.0)
    return hall(rng, track, 1.0, 0.25, 4000)


def judge_hit_a(rng):
    """A great bell struck with the hand on it: all of its weight, and cut off short."""
    track = np.zeros(int(1.0 * RATE))
    put(track, thump(0.4, 120, 40, 9), 0.0, 1.2)
    t = time(0.05)
    put(track, band(noise(rng, 0.05), 500, 5000) * np.exp(-t * 85), 0.0, 1.2)
    ring = struck(147, 0.9, 2.2, BELL) + 0.5 * struck(294, 0.9, 3.0, BELL)
    held = np.where(time(0.9) < 0.30, 1.0, np.exp(-(time(0.9) - 0.30) * 22))
    put(track, ring * held, 0.0, 1.1)
    return hall(rng, track, 0.7, 0.16, 4000)


def judge_hit_b(rng):
    """The gavel: hammer on a stone block, twice as dry, with the bell only as a shadow behind it."""
    track = np.zeros(int(1.2 * RATE))
    put(track, thump(0.35, 160, 46, 11), 0.0, 1.4)
    t = time(0.09)
    put(track, band(noise(rng, 0.09), 350, 2600) * np.exp(-t * 55), 0.0, 1.6)
    put(track, struck(330, 0.4, 14, ANVIL), 0.0, 0.7)
    put(track, struck(110, 1.1, 3.5, BELL, 0.03), 0.02, 0.5)
    put(track, ult.rubble(rng, 0.7, 14, 0.06), 0.0, 0.35)
    return hall(rng, track, 0.9, 0.22, 3500)


def gargoyle_a(rng):
    """Stone sliding on stone from the feet up, each plate a step lower, then one settled thump. No ring at all."""
    track = np.zeros(int(1.35 * RATE))
    for i, pitch in enumerate((560, 470, 390, 320, 260)):
        at = 0.125 * i
        slide = scrape(rng, 0.13, pitch)
        put(track, slide * swell(0.13, 0.6, 1.0, 1.0), at, 0.9)
        put(track, thump(0.12, pitch * 0.42, pitch * 0.25, 30), at + 0.10, 0.8)
        t = time(0.03)
        put(track, band(noise(rng, 0.03), pitch, pitch * 5) * np.exp(-t * 130), at + 0.10, 0.9)
    put(track, thump(0.45, 98, 38, 9), 0.70, 1.7)
    t = time(0.16)
    put(track, low(noise(rng, 0.16), 900) * np.exp(-t * 32), 0.70, 1.3)
    put(track, ult.rubble(rng, 0.5, 14), 0.74, 0.22)
    return track


def gargoyle_b(rng):
    """Heavier and shorter: three great slabs shut round him like doors."""
    track = np.zeros(int(1.2 * RATE))
    for at, pitch, gain in ((0.0, 420, 0.8), (0.17, 330, 0.95), (0.36, 230, 1.25)):
        slide = scrape(rng, 0.14, pitch, 60)
        put(track, slide * np.linspace(0.2, 1, len(slide)) ** 1.5, at, 0.8 * gain)
        put(track, thump(0.30, pitch * 0.40, 40, 13), at + 0.13, 1.4 * gain)
        t = time(0.08)
        put(track, low(noise(rng, 0.08), 1800) * np.exp(-t * 55), at + 0.13, 1.3 * gain)
    put(track, ult.rubble(rng, 0.6, 22), 0.52, 0.25)
    return hall(rng, track, 0.5, 0.12, 2500)


def despair_a(rng):
    """A slow heave of cold chain across a floor, and a sigh as it gives back the life it took. Heard every two seconds, so it keeps its voice down."""
    track = np.zeros(int(1.45 * RATE))
    put(track, links(rng, 0.62, 34, 1.5, 0.9) * swell(0.62, 0.45, 0.8, 0.9), 0.0, 0.55)
    put(track, scrape(rng, 0.62, 700, 70) * swell(0.62, 0.5, 1.2, 1.2), 0.0, 0.35)
    put(track, thump(0.3, 95, 45, 11), 0.05, 0.6)
    sigh = voice(rng, 0.8, 120, ((560, 1.0), (980, 0.7), (2400, 0.3)), 0.0, 3.2, -0.35)
    put(track, sigh * swell(0.8, 0.22, 1.4, 1.8), 0.55, 0.75)
    return hall(rng, track, 1.0, 0.28, 3500)


def despair_b(rng):
    """The chain is pulled tight once, and something at the other end of it groans."""
    track = np.zeros(int(1.4 * RATE))
    put(track, links(rng, 0.20, 16, 1.7, 1.6), 0.0, 0.6)
    put(track, struck(174, 0.5, 11, ANVIL), 0.17, 0.7)
    put(track, thump(0.25, 120, 50, 13), 0.17, 0.9)
    groan = voice(rng, 0.95, 78, ((330, 1.0), (640, 0.7), (1150, 0.25)), 0.35, 0.5, -0.22)
    put(track, groan * swell(0.95, 0.25, 1.2, 1.6), 0.22, 1.1)
    return hall(rng, track, 1.1, 0.3, 3000)


def wolf_a(rng):
    """Two heavy heartbeats, a growl under the breath; and the heart goes on, softly, while the shell holds."""
    track = np.zeros(int(4.6 * RATE))
    put(track, heart(rng), 0.0, 1.2)
    put(track, heart(rng), 0.52, 1.3)
    growl = voice(rng, 1.15, 74, ((290, 1.0), (560, 0.8), (1250, 0.4), (2300, 0.15)), 0.85, 0.5, 0.18)
    put(track, growl * swell(1.15, 0.45, 1.2, 1.4), 0.62, 1.15)
    for i in range(4):
        put(track, heart(rng, 0.42 - 0.07 * i), 1.62 + 0.72 * i, 1.0)
    return track


def wolf_b(rng):
    """The growl first, close and short, that turns into a bark of breath; the heart answers underneath."""
    track = np.zeros(int(3.4 * RATE))
    growl = voice(rng, 0.62, 92, ((340, 1.0), (680, 0.9), (1500, 0.5), (2600, 0.2)), 0.9, 0.6, 0.45)
    put(track, growl * np.linspace(0.3, 1, len(growl)) ** 1.3, 0.0, 1.2)
    bark = voice(rng, 0.26, 150, ((480, 1.0), (950, 0.9), (1900, 0.5)), 0.7, 1.4, -0.5)
    put(track, bark * np.exp(-time(0.26) * 11), 0.61, 1.7)
    put(track, thump(0.3, 105, 45, 10), 0.61, 1.1)
    for i in range(4):
        put(track, heart(rng, 0.9 * 0.72 ** i), 0.98 + 0.60 * i, 1.0)
    return track


# --- the six that were silent, one each ---

def night_armed(rng):
    """The world goes dull for a moment: a hush drawn over the ears. Only the wearer hears it."""
    track = np.zeros(int(0.9 * RATE))
    put(track, low(noise(rng, 0.8), 520) * swell(0.8, 0.35, 1.5, 1.6), 0.0, 1.0)
    put(track, glide(0.8, 160, 92) * swell(0.8, 0.3, 1.5, 1.8), 0.0, 0.5)
    return track


def night_saved(rng):
    """Heavy silk torn, close by the ear, and the blow it took dying behind it."""
    track = np.zeros(int(0.85 * RATE))
    rip = tear(rng, 0.30, 700, 4600, 210)
    put(track, rip * np.linspace(1, 0.5, len(rip)), 0.0, 1.3)
    put(track, low(noise(rng, 0.3), 480) * np.exp(-time(0.3) * 14), 0.0, 1.0)
    put(track, thump(0.3, 105, 40, 11), 0.0, 0.8)
    put(track, band(noise(rng, 0.45), 300, 1300) * swell(0.45, 0.15, 1.0, 2.2), 0.28, 0.35)
    return track


def collector(rng):
    """One heavy coin turning on a table, faster as it falls, and a hand laid flat on it."""
    track = np.zeros(int(1.25 * RATE))
    at, gap = 0.0, 0.120
    while at < 0.80:
        put(track, struck(2350 * rng.uniform(0.985, 1.015), 0.22, 22, ((1.0, 1.0, 1.0), (1.63, 0.7, 1.3), (2.41, 0.45, 1.9), (3.6, 0.2, 3.0)), 0.0006), at, 0.42 + 0.35 * (0.8 - at))
        put(track, thump(0.05, 420, 260, 70), at, 0.25)
        at += gap
        gap *= 0.86
    t = time(0.10)
    put(track, low(noise(rng, 0.10), 1400) * np.exp(-t * 48), 0.86, 1.6)
    put(track, thump(0.18, 150, 70, 20), 0.86, 1.3)
    return track


def shojin(step):
    def make(rng):
        """Two soft taps of jade, each higher, and on three a clear stroke straight through both."""
        track = np.zeros(int((0.5 if step < 3 else 1.3) * RATE))
        jade = ((1.0, 1.0, 1.0), (2.9, 0.25, 2.6), (5.1, 0.10, 4.5))
        pitch = {1: 784.0, 2: 1046.5, 3: 1568.0}[step]
        put(track, struck(pitch, 0.45 if step < 3 else 1.2, 13 if step < 3 else 4.2, jade), 0.0, 0.9)
        t = time(0.02)
        put(track, band(noise(rng, 0.02), 1800, 8000) * np.exp(-t * 260), 0.0, 0.5)
        if step == 3:
            put(track, struck(784.0, 1.1, 5.0, jade), 0.0, 0.5)
            put(track, struck(1046.5, 1.1, 5.0, jade), 0.0, 0.5)
            t = time(0.22)
            put(track, band(noise(rng, 0.22), 2600, 9000) * np.exp(-t * 17) * np.minimum(1, t / 0.006), 0.0, 0.8)
            put(track, thump(0.22, 190, 70, 15), 0.0, 0.7)
            track = hall(rng, track, 0.9, 0.25)
        return track
    return make


def mask_full(rng):
    """Scales closing one over the next like a shuffled deck, then a click."""
    track = np.zeros(int(0.75 * RATE))
    for i in range(22):
        at = 0.44 * (i / 22) ** 0.8
        t = time(0.018)
        centre = 1500 + 90 * i
        put(track, band(noise(rng, 0.018), centre * 0.7, centre * 1.9) * np.exp(-t * 230), at, 0.7 + 0.02 * i)
        put(track, struck(620 + 24 * i, 0.05, 70, ((1, 1, 1), (2.7, 0.4, 1.5))), at, 0.3)
    t = time(0.03)
    put(track, band(noise(rng, 0.03), 1200, 7000) * np.exp(-t * 170), 0.50, 1.8)
    put(track, struck(410, 0.2, 24, ANVIL), 0.50, 0.7)
    return track


def mask_backfire(rng):
    """All of them dropping at once."""
    track = np.zeros(int(1.0 * RATE))
    put(track, thump(0.25, 140, 48, 13), 0.0, 1.2)
    for _ in range(46):
        at = 0.6 * rng.random() ** 1.8
        t = time(0.02)
        centre = rng.uniform(900, 3400)
        put(track, band(noise(rng, 0.02), centre * 0.7, centre * 1.8) * np.exp(-t * 200), at, rng.uniform(0.3, 1.1))
        put(track, struck(rng.uniform(480, 1300), 0.07, 55, ((1, 1, 1), (2.7, 0.4, 1.5))), at, rng.uniform(0.1, 0.4))
    return track


def axe_dent(rng):
    """Thick plate giving way under the edge."""
    track = np.zeros(int(0.5 * RATE))
    put(track, thump(0.2, 210, 85, 18), 0.0, 1.0)
    put(track, struck(233, 0.45, 15, ANVIL), 0.0, 0.8)
    t = time(0.04)
    put(track, band(noise(rng, 0.04), 700, 4200) * np.exp(-t * 100), 0.0, 1.0)
    buckle = voice(rng, 0.10, 330, ((1100, 1.0), (2100, 0.6)), 0.8, 0.2, -0.5)
    put(track, buckle * np.linspace(1, 0, len(buckle)), 0.03, 0.5)
    return track


def axe_last(rng):
    """The last plate: a rivet line letting go, one after another, and the iron falling away."""
    track = np.zeros(int(1.25 * RATE))
    put(track, axe_dent(rng), 0.0, 1.1)
    for i in range(6):
        at = 0.09 + 0.058 * i
        t = time(0.02)
        put(track, band(noise(rng, 0.02), 1400, 8000) * np.exp(-t * 260), at, 1.0)
        put(track, struck(880 * 1.045 ** i, 0.16, 30, ANVIL, 0.0005), at, 0.45)
    put(track, struck(196, 0.7, 8, ANVIL), 0.50, 0.9)
    put(track, thump(0.25, 130, 52, 13), 0.50, 0.9)
    put(track, struck(247, 0.5, 13, ANVIL), 0.66, 0.4)
    return track


def hunger(rng):
    """A long wet draw. The game plays it lower the weaker the drinker is."""
    track = np.zeros(int(0.85 * RATE))
    t = time(0.62)
    gulp = 0.55 + 0.45 * np.sin(2 * np.pi * (9 + 5 * t) * t) ** 2
    draw = voice(rng, 0.62, 130, ((420, 1.0), (850, 0.9), (1900, 0.5)), 0.4, 2.6, 0.5)
    put(track, draw * gulp * swell(0.62, 0.7, 1.2, 0.8), 0.0, 1.0)
    for _ in range(16):
        at = 0.60 * rng.random()
        put(track, glide(0.03, rng.uniform(260, 520), rng.uniform(600, 1150)) * np.exp(-time(0.03) * 70), at, rng.uniform(0.2, 0.55))
    put(track, thump(0.16, 170, 75, 20), 0.62, 0.9)
    return track


# item: {sound: (maker, or two of them to pick from, how many takes, heard how far, peak)}
SOUNDS = {
    "wraithblade": {"blink": ((wraith_a, wraith_b), 1, 32, 0.80)},
    "darken_blade": {"burst": ((darken_a, darken_b), 2, 32, 0.90)},
    "divine_sunderer": {"prime": ((judge_prime_a, judge_prime_b), 1, 24, 0.60), "hit": ((judge_hit_a, judge_hit_b), 1, 40, 0.95)},
    "gargoyle_stoneplate": {"shield": ((gargoyle_a, gargoyle_b), 1, 32, 0.92)},
    "unending_despair": {"pulse": ((despair_a, despair_b), 3, 20, 0.55)},
    "steraks_harness": {"trigger": ((wolf_a, wolf_b), 1, 24, 0.92)},
    "edge_of_night": {"armed": ((night_armed,), 1, 8, 0.40), "saved": ((night_saved,), 1, 24, 0.90)},
    "collectors_pants": {"execute": ((collector,), 1, 24, 0.80)},
    "spear_of_shojin": {"one": ((shojin(1),), 1, 16, 0.38), "two": ((shojin(2),), 1, 16, 0.45), "three": ((shojin(3),), 1, 32, 0.80)},
    "protean_mask": {"full": ((mask_full,), 1, 16, 0.65), "backfire": ((mask_backfire,), 1, 24, 0.90)},
    "darius_axe": {"dent": ((axe_dent,), 2, 24, 0.65), "last": ((axe_last,), 1, 32, 0.92)},
    "endless_hunger": {"drink": ((hunger,), 3, 12, 0.60)},
}

# Which of the two is in the game. All A until he has picked.
PICKED = {"wraithblade": "A", "darken_blade": "A", "divine_sunderer": "A", "gargoyle_stoneplate": "A", "unending_despair": "A", "steraks_harness": "A"}


def maker(item, sound, letter=None):
    makers = SOUNDS[item][sound][0]
    return makers["AB".index(letter or PICKED.get(item, "A"))]


def made(item, sound, version=1, letter=None):
    make = maker(item, sound, letter)
    if (item, sound) != ("edge_of_night", "armed"):
        heavy = make
        make = lambda rng: lighter(heavy(rng))
    return base.made(f"{item}.{sound}.{letter or PICKED.get(item, 'A')}", make, version, SOUNDS[item][sound][3])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path)
    args = parser.parse_args()
    for item, sounds in SOUNDS.items():
        for sound, (makers, *_) in sounds.items():
            for letter in "AB"[:len(makers)]:
                track = made(item, sound, 1, letter)
                base.describe(f"{item} {sound} {letter}", track)
                if args.listen:
                    args.listen.mkdir(parents=True, exist_ok=True)
                    base.write(track, args.listen / f"{item}-{sound}-{letter}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
