#!/usr/bin/env python3
"""The sounds four of the legendaries make for what they do, each from who the item is (docs/progression/legendary-sounds.md). Nothing is taken from the game or
from anybody else: noise, sines and struck metal, the same every time. Seven others are made from recordings: generate-recorded-sounds.py.

    python tools/generate-persona-sounds.py --listen FOLDER      to hear all of them
    python tools/generate-combat-sounds.py                       puts them into the mod with all the others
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


# --- the six that borrowed ---

def wraith(rng):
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


def despair(rng):
    """A sigh, as it gives back the life it took. Heard every two seconds, so it keeps its voice down. The chain before it went at Sanchit's word."""
    track = np.zeros(int(0.95 * RATE))
    sigh = voice(rng, 0.8, 120, ((560, 1.0), (980, 0.7), (2400, 0.3)), 0.0, 3.2, -0.35)
    put(track, sigh * swell(0.8, 0.22, 1.4, 1.8), 0.0, 0.75)
    return hall(rng, track, 1.0, 0.28, 3500)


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


# item: {sound: (maker, how many takes, heard how far, peak)}
SOUNDS = {
    "wraithblade": {"blink": (wraith, 1, 32, 0.80)},
    "unending_despair": {"pulse": (despair, 3, 20, 0.55)},
    "edge_of_night": {"armed": (night_armed, 1, 8, 0.40), "saved": (night_saved, 1, 24, 0.90)},
    "protean_mask": {"full": (mask_full, 1, 16, 0.65), "backfire": (mask_backfire, 1, 24, 0.90)},
}


def made(item, sound, version=1):
    make, _, _, peak = SOUNDS[item][sound]
    if (item, sound) != ("edge_of_night", "armed"):
        heavy = make
        make = lambda rng: lighter(heavy(rng))
    letter = "B" if item == "wraithblade" else "A"      # it was B of two, and the letter is part of what its noise is drawn from
    return base.made(f"{item}.{sound}.{letter}", make, version, peak)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path)
    args = parser.parse_args()
    for item, sounds in SOUNDS.items():
        for sound in sounds:
            track = made(item, sound)
            base.describe(f"{item} {sound}", track)
            if args.listen:
                args.listen.mkdir(parents=True, exist_ok=True)
                base.write(track, args.listen / f"{item}-{sound}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
