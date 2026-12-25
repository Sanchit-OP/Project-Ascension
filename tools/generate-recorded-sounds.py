#!/usr/bin/env python3
"""The seven legendaries whose first sounds Sanchit rejected, made again from recordings (docs/progression/legendary-sounds.md). The first ones were one thin
synthetic layer each. A heavy hit is four at once: the rush before it, the crack of the material, a low thump, and the tail of the place.

The recordings are public domain (CC0); tools/recordings/README.md names each one's title, maker and page, and holds the pieces cut out of them. The thump, the
heart and the tail are made here.

    python tools/generate-recorded-sounds.py                     measure all of them, A and B
    python tools/generate-recorded-sounds.py --listen FOLDER     one mp3 an item: A, a second of silence, B
    python tools/generate-recorded-sounds.py --cut FOLDER        cut the pieces again out of the whole recordings (FOLDER holds 146054.mp3 and so on)
    python tools/generate-combat-sounds.py                       puts version A, or the one named in PICKED, into the mod with all the others

Every sound starts at the moment something happens in the game, so the blow itself has to fall within the first twentieth of a second.
"""
import argparse
import functools
import importlib.util
import subprocess
from pathlib import Path

import numpy as np
from scipy.signal import butter, lfilter, sosfilt, sosfiltfilt, stft, istft

spec = importlib.util.spec_from_file_location("combat_sounds", Path(__file__).resolve().parent / "generate-combat-sounds.py")
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
RATE, time, noise, band, glide = base.RATE, base.time, base.noise, base.band, base.glide
PIECES = Path(__file__).resolve().parent / "recordings"

# piece: (recording, from, to), in seconds. 541132 has somebody talking in it up to 23.6 s and again at 43 s: only its blows from 27 s on may be used.
CUTS = {
    "gore": ("641040", 0.0, 0.88),
    "bones": ("403646", 0.265, 0.76),
    "crunch": ("403646", 0.385, 0.76),
    "slide": ("146054", 1.05, 3.27),
    "melon": ("739189", 1.31, 1.72),
    "peel": ("739189", 2.49, 3.05),
    "knock": ("739189", 0.395, 0.62),
    "rip1": ("411683", 10.43, 10.62),
    "rip2": ("411683", 16.08, 16.32),
    "rip3": ("411683", 9.765, 9.90),
    "sledge1": ("351312", 8.705, 9.05),
    "sledge2": ("351312", 12.525, 12.87),
    "anvil": ("386130", 0.0, 0.45),
    "swing": ("475135", 0.02, 0.80),
    "stick": ("485279", 0.015, 0.40),
    "whoosh": ("737541", 28.36, 28.66),
    "blade1": ("523514", 26.615, 26.95),
    "blade2": ("523514", 0.185, 0.55),
    "blade3": ("523514", 22.565, 22.85),
    "lid1": ("541132", 27.165, 28.30),
    "lid2": ("541132", 29.245, 30.40),
    "lid3": ("541132", 31.955, 33.00),
    "lid4": ("541132", 34.285, 35.05),
    "lid5": ("541132", 38.245, 38.95),
    "lid6": ("541132", 39.795, 40.55),
    "slab1": ("593489", 0.845, 1.40),
    "drag": ("738784", 8.05, 9.00),
    "stone1": ("669719", 5.845, 6.40),
    "stone2": ("669719", 4.545, 5.10),
    "links": ("734608", 10.70, 11.34),
    "link": ("734608", 1.425, 1.62),
    "breath": ("434830", 0.76, 1.95),
}


# --- working with a piece ---

def decoded(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-threads", "1", "-i", str(path), "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-"], capture_output=True, check=True)
    return np.frombuffer(raw.stdout, "<f4").astype(float)


@functools.cache
def piece(name):
    return decoded(PIECES / f"{name}.flac")


def high(signal, cut):
    return sosfilt(butter(2, cut, "highpass", fs=RATE, output="sos"), signal)


def low(signal, cut):
    return sosfilt(butter(4, cut, "lowpass", fs=RATE, output="sos"), signal)


def slower(signal, times):
    """Played at {times} of its speed: 0.5 is an octave lower and twice as long. That is what makes a small thing sound large."""
    if times < 1:
        return np.interp(np.arange(int(len(signal) / times)) * times, np.arange(len(signal)), signal)
    return np.interp(np.arange(int(len(signal) / times)) * times, np.arange(len(signal)), sosfiltfilt(butter(4, 0.45 * RATE / times, fs=RATE, output="sos"), signal))


def held(signal, seconds, let_go=0.03):
    """A hand on it: it stops after {seconds}, over {let_go}."""
    t = np.arange(len(signal)) / RATE
    end = min(len(signal), int((seconds + 5 * let_go) * RATE))
    return (signal * np.where(t < seconds, 1.0, np.exp(-(t - seconds) / let_go)))[:end]


def dying(signal, how_fast):
    """The recorder of the iron lid turned itself up after each blow, so the ring came out as loud as the blow: this puts the fall back."""
    return signal * np.exp(-np.arange(len(signal)) / RATE * how_fast)


def growing(signal, bend=2.0):
    """Comes up from nothing to its own strength at the end."""
    return signal * np.linspace(0, 1, len(signal)) ** bend


def ends(signal, first=0.002, last=0.02):
    """No click where a piece was cut."""
    signal = signal.copy()
    a, b = min(len(signal), int(first * RATE)), min(len(signal), int(last * RATE))
    signal[:a] *= np.linspace(0, 1, a)
    signal[-b:] *= np.linspace(1, 0, b)
    return signal


def heard(signal, seconds=0.1):
    """How loud its loudest {seconds} are to an ear, in dB (the weighting of ITU-R BS.1770). A small loudspeaker is the same after high(signal, 300)."""
    signal = lfilter([1.5308412300498355, -2.6509799951536985, 1.1690790799210682], [1, -1.6636551132560204, 0.7125954280732254], signal)
    signal = lfilter([1, -2, 1], [1, -1.9891696736297957, 0.9891990357870394], signal)
    n = int(seconds * RATE)
    total = np.cumsum(np.concatenate([[0], signal ** 2, np.zeros(n)]))
    return -0.691 + 10 * np.log10(np.max(total[n:] - total[:-n]) / n + 1e-12)


class Track:
    """Layers laid over one another. Each is first brought to the same loudness to an ear, so that {loud}, in dB, says how it stands beside the others."""

    def __init__(self, seconds):
        self.sound = np.zeros(int(seconds * RATE))

    def lay(self, signal, at, loud=0.0):
        signal = ends(signal)
        base.put(self.sound, signal, at, 10 ** ((loud - heard(signal)) / 20))
        return self

    def blow(self, signal, at, loud=0.0):
        """The same for a piece whose loudest moment, and not whose start, has to fall at {at}."""
        strength = np.convolve(np.abs(signal), np.ones(220) / 220, "same")
        early = max(0, int(np.argmax(strength)) - int(at * RATE))
        signal = signal[early:].copy()
        rise = int(np.argmax(strength)) - early
        signal[:rise] *= np.linspace(0, 1, rise)
        return self.lay(signal, at - rise / RATE, loud)


def thump(seconds, start, end, dies, bite=2.2):
    """The weight. {bite} drives it until its overtones carry it where a small loudspeaker has no low end."""
    deep = glide(seconds, start, end, 0.45) * np.exp(-time(seconds) * dies)
    return np.tanh(bite * deep) * np.minimum(1, time(seconds) / 0.0015)


def crack(rng, first, last, dies=85):
    """The first instant of a blow, before the material has a voice: what makes it land."""
    t = time(0.05)
    return band(noise(rng, 0.05), first, last) * np.exp(-t * dies)


def place(rng, track, seconds, loud, dark=2400):
    """Where it happens: a few walls near by, then the rest of the place, dark and short. {loud}: dB below the sound itself."""
    t = time(seconds)
    room = noise(rng, seconds) * np.exp(-t * 6.0 / seconds) * np.clip(t / 0.03, 0, 1) * 0.12
    for at, strength in ((0.013, 1.0), (0.021, -0.7), (0.034, 0.6), (0.047, -0.45), (0.062, 0.35)):
        if at < seconds:
            room[int(at * RATE)] += strength
    size = len(track) + len(room)
    tail = np.fft.irfft(np.fft.rfft(track, size) * np.fft.rfft(room, size), size)[:len(track)]
    tail = band(tail, 90, dark)
    return track + tail * 10 ** ((heard(track, 0.2) - heard(tail, 0.2) + loud) / 20)


def cleaned(signal, quiet):
    """Takes out the room's own hiss, learned from {quiet}, a stretch in which nothing happens."""
    size = 1024
    _, _, hiss = stft(quiet, RATE, nperseg=size)
    level = np.mean(np.abs(hiss), axis=1, keepdims=True)
    _, _, spectrum = stft(signal, RATE, nperseg=size)
    keep = np.clip(1 - 2.0 * level / np.maximum(np.abs(spectrum), 1e-9), 0.03, 1)
    return istft(spectrum * keep, RATE, nperseg=size)[1][:len(signal)]


# --- Darken Blade: a blade that goes into a body, with weight, and is pulled out again ---

def darken_a(rng, take):
    """It goes in to the guard and is dragged out slowly."""
    speed = (0.80, 0.76)[take - 1]
    track = Track(1.45)
    track.blow(slower(piece("whoosh"), 0.9), 0.035, -9)
    track.lay(held(slower(piece("gore"), speed), 0.26, 0.05), 0.03, 0)
    track.lay(slower(piece("knock"), 0.72), 0.03, -4)
    track.lay(held(high(slower(piece("bones"), 0.72), 180), 0.16), 0.045, -6)
    track.lay(held(high(slower(piece("slide")[int(1.0 * RATE):], 0.75), 900), 0.10), 0.03, -13)
    track.lay(thump(0.34, 120, 40, 9), 0.03, -2)
    track.lay(crack(rng, 900, 6500), 0.03, -2)
    track.lay(growing(slower(piece("peel"), 0.86), 0.6), 0.31, -2)
    track.lay(growing(high(slower(piece("slide")[-int(0.55 * RATE):], 0.84), 500), 0.8), 0.31, -4)
    track.lay(slower(piece(("rip1", "rip2")[take - 1]), 0.72), 0.93, -3)
    track.lay(thump(0.16, 170, 72, 20), 0.93, -8)
    return place(rng, track.sound, 0.45, -17, 2000)


def darken_b(rng, take):
    """It is hacked in, bone and all, and torn out at once."""
    speed = (0.78, 0.73)[take - 1]
    track = Track(1.0)
    track.blow(slower(piece("whoosh"), 1.0), 0.03, -9)
    track.lay(slower(piece("crunch"), speed), 0.02, 0)
    track.lay(held(slower(piece("gore"), 0.95), 0.18, 0.04), 0.025, -2)
    track.lay(held(low(slower(piece("sledge1"), 0.40), 2600), 0.07, 0.02), 0.025, -9)
    track.lay(thump(0.30, 140, 44, 11), 0.025, -1)
    track.lay(crack(rng, 1100, 7500), 0.022, -1)
    track.lay(slower(piece(("rip2", "rip1")[take - 1]), 0.70), 0.30, -2)
    track.lay(growing(high(slower(piece("slide")[-int(0.30 * RATE):], 1.15), 700), 1.0), 0.29, -8)
    track.lay(slower(piece("melon"), 0.95), 0.34, -7)
    track.lay(piece("gore")[int(0.52 * RATE):], 0.56, -15)
    return place(rng, track.sound, 0.40, -17, 2000)


# --- Divine Sunderer: a plain heavy weapon. No bell, no choir ---

def prime_a(rng, take):
    """The next blow is ready: the shaft drops into the palm, the iron on it shifts, and it is swung up."""
    track = Track(0.80)
    track.lay(low(slower(piece("stick"), 0.75), 2400), 0.0, 0)
    track.lay(held(low(slower(piece("link"), 0.42), 3200), 0.09, 0.03), 0.045, -10)
    track.lay(slower(piece("swing"), 1.0), 0.10, -3)
    track.lay(slower(piece("whoosh"), 0.62), 0.19, -9)
    return track.sound


def prime_b(rng, take):
    """Only the head, set straight on its shaft: one dull knock of iron."""
    track = Track(0.45)
    track.lay(held(low(slower(piece("sledge1"), 0.34), 1500), 0.06, 0.025), 0.0, 0)
    track.lay(held(low(slower(piece("lid4"), 0.62), 900), 0.08, 0.04), 0.0, -2)
    track.lay(thump(0.14, 170, 80, 24), 0.0, -4)
    return place(rng, track.sound, 0.25, -20, 1800)


def hit_a(rng, take):
    """The hammer lands: iron on iron, and a hand on the iron at once, so nothing is left ringing."""
    track = Track(1.10)
    track.blow(piece("swing"), 0.045, -7)
    track.lay(held(low(slower(piece("sledge1"), 0.42), 5200), 0.07, 0.035), 0.04, 0)
    track.lay(held(low(slower(piece("anvil"), 0.45), 3800), 0.05, 0.025), 0.04, -8)
    track.lay(dying(low(slower(piece("lid1"), 0.56), 1900), 11), 0.04, -3)
    track.lay(held(slower(piece("stone1"), 0.80), 0.10, 0.06), 0.04, -5)
    track.lay(crack(rng, 700, 5000, 95), 0.038, 3)
    track.lay(thump(0.42, 108, 36, 10), 0.04, 0)
    return place(rng, track.sound, 0.55, -16, 2200)


def hit_b(rng, take):
    """Hardly any iron: the weight, and what breaks under it."""
    track = Track(1.10)
    track.blow(piece("swing"), 0.045, -6)
    track.lay(slower(piece("slab1"), 0.74), 0.04, 2)
    track.lay(slower(piece("stone1"), 0.90), 0.04, -2)
    track.lay(crack(rng, 450, 3200, 60), 0.038, 0)
    track.lay(held(slower(piece("gore"), 0.88), 0.17, 0.05), 0.045, -5)
    track.lay(held(low(slower(piece("sledge2"), 0.30), 1100), 0.05, 0.02), 0.04, -8)
    track.lay(thump(0.44, 92, 34, 7.5), 0.04, -2)
    return place(rng, track.sound, 0.55, -16, 1900)


# --- Gargoyle Stoneplate: stone clicking shut, or a beat on an iron shield ---

def shield_a(rng, take):
    """Three slabs slide and click shut round him, each larger than the last."""
    track = Track(1.55)
    drag = piece("drag")
    for at, start, speed, length, loud in ((0.0, 0.10, 0.98, 0.13, -5), (0.27, 0.36, 0.86, 0.16, -3), (0.58, 0.60, 0.74, 0.20, 0)):
        slide = slower(drag[int(start * RATE):int((start + 0.24) * RATE)], speed)[:int(length * RATE)]
        shut = at + length
        track.lay(high(growing(slide, 0.7), 90), at, loud - 7)
        last = loud == 0
        track.lay(held(slower(piece("slab1"), speed), 0.40 if last else 0.09, 0.05), shut, loud + 2)
        track.lay(held(slower(piece("stone1" if last else "stone2"), speed), 0.40 if last else 0.12, 0.05), shut, loud - 3)
        track.lay(crack(rng, 700, 4200, 110), shut - 0.002, loud - 1)
    track.lay(thump(0.42, 100, 36, 8), 0.78, -3)
    return place(rng, track.sound, 0.50, -17, 2000)


def shield_b(rng, take):
    """He beats three times on his own iron shield, the last with all his strength."""
    track = Track(1.60)
    for at, lid, speed, dies, loud in ((0.0, "lid3", 0.74, 19, -4), (0.30, "lid1", 0.74, 17, -3), (0.60, "lid2", 0.66, 8.5, 0)):
        track.lay(dying(low(slower(piece(lid), speed), 4200), dies), at, loud)
        track.lay(held(low(slower(piece("sledge2"), 0.36), 2200), 0.04, 0.02), at, loud - 7)
        track.lay(crack(rng, 800, 5500, 90), at, loud - 1)
        track.lay(thump(0.26 if loud else 0.40, 135, 50 if loud else 38, 15 if loud else 9), at, loud - 2)
    return place(rng, track.sound, 0.55, -17, 2200)


# --- Sterak's Harness: the heart stays, the growl goes ---

def beat(rng, loud=0.0):
    """Two knocks of a big heart, felt more than heard: stone struck far below, the muscle, and the skin over it."""
    track = Track(0.62)
    for at, start, less in ((0.0, 92, 0), (0.17, 78, -4)):
        track.lay(thump(0.24, start, 40, 14, 4.0), at, less)
        track.lay(low(slower(piece("stone2"), 0.80), 700), at, less - 2)
        track.lay(low(slower(piece("knock"), 0.62), 900), at, less - 1)
        t = time(0.10)
        track.lay(band(noise(rng, 0.10), 220, 780) * np.exp(-t * 42), at, less)
    return ends(low(track.sound, 1100), 0.004, 0.12) * 10 ** (loud / 20)


def breath(speed):
    whole = piece("breath")
    clean = cleaned(whole, whole[-int(0.22 * RATE):])[int(0.02 * RATE):int(0.98 * RATE)]
    return high(slower(clean, speed), 110)


def trigger_a(rng, take):
    """Two heavy beats, one hard breath out through the teeth, and the heart goes on, softly, while the shell holds."""
    track = np.zeros(int(4.4 * RATE))
    base.put(track, beat(rng), 0.0)
    base.put(track, beat(rng, 1), 0.56)
    out = breath(0.84)
    base.put(track, ends(out, 0.01, 0.1), 0.70, 10 ** ((-1.5 - heard(out)) / 20))
    for i in range(4):
        base.put(track, beat(rng, -7 - 1.8 * i), 1.62 + 0.70 * i)
    return track


def trigger_b(rng, take):
    """The blow that should have done it; nothing for a moment; and the heart starts again, close and fast, and calms down. No breath."""
    track = Track(3.9)
    track.lay(low(held(slower(piece("gore"), 0.62), 0.20, 0.06), 700), 0.0, 0)
    track.lay(thump(0.40, 105, 34, 8), 0.0, -1)
    for i, at in enumerate((0.52, 0.98, 1.48, 2.04, 2.66, 3.34)):
        base.put(track.sound, beat(rng, (0, 1, -1, -4, -7, -10)[i]), at)
    return track.sound


# --- Spear of Shojin: one, two, three. The third must not sound like a toy ---

def strike_a(step):
    def make(rng, take):
        """One and two: the shaft through the air. Three: the point goes through metal and into what wears it."""
        if step < 3:
            track = Track(0.42)
            track.lay(slower(piece("stick"), (0.92, 1.04)[step - 1]), 0.0, 0)
            track.blow(slower(piece("whoosh"), (1.05, 1.22)[step - 1]), 0.05, -4)
            return track.sound
        track = Track(0.95)
        track.blow(slower(piece("whoosh"), 0.95), 0.04, -6)
        track.lay(held(slower(piece("blade1"), 0.52), 0.06, 0.03), 0.035, -3)
        track.lay(held(low(slower(piece("sledge2"), 0.55), 6000), 0.05, 0.02), 0.035, -5)
        track.lay(held(slower(piece("gore"), 1.05), 0.14, 0.04), 0.045, -2)
        track.lay(thump(0.30, 150, 46, 11), 0.04, -1)
        track.lay(crack(rng, 1200, 8000, 95), 0.036, 0)
        track.lay(shaft(0.42), 0.07, -11)
        return place(rng, track.sound, 0.40, -17, 2400)
    return make


def strike_b(step):
    def make(rng, take):
        """One and two: the butt of the shaft knocks on the ground. Three: it goes all the way in, no metal, and the shaft shakes."""
        if step < 3:
            track = Track(0.35)
            track.lay(slower(piece("knock"), (1.25, 1.45)[step - 1]), 0.0, 0)
            track.lay(held(low(slower(piece("stick"), (1.2, 1.4)[step - 1]), 1800), 0.10, 0.03), 0.0, -5)
            return track.sound
        track = Track(1.0)
        track.blow(slower(piece("whoosh"), 0.80), 0.045, -4)
        track.lay(held(slower(piece("gore"), 0.92), 0.22, 0.05), 0.04, 0)
        track.lay(held(high(slower(piece("bones"), 0.85), 200), 0.12), 0.05, -7)
        track.lay(thump(0.32, 135, 42, 10), 0.04, -2)
        track.lay(crack(rng, 700, 4500, 80), 0.038, 0)
        track.lay(shaft(0.65), 0.08, -8)
        return place(rng, track.sound, 0.40, -17, 2200)
    return make


def shaft(seconds):
    """A shaft that shakes after the point has stopped."""
    t = time(seconds)
    return np.tanh(2.5 * np.sin(2 * np.pi * 92 * t) * np.sin(2 * np.pi * 21 * t) * np.exp(-t * 8))


# --- Darius's Axe: armour broken by a huge axe ---

def dent_a(rng, take):
    """The plate gives under the edge."""
    track = Track(0.60)
    track.lay(dying(low(slower(piece(("lid4", "lid5")[take - 1]), (0.80, 0.74)[take - 1]), 5000), 15), 0.0, 0)
    track.lay(crack(rng, 900, 6000, 95), 0.0, -1)
    track.lay(held(slower(piece("sledge2"), 0.50), 0.05, 0.02), 0.0, -5)
    track.lay(held(high(slower(piece("bones"), 0.6), 300), 0.05, 0.02), 0.012, -10)
    track.lay(thump(0.22, 165, 62, 15), 0.0, -1)
    return place(rng, track.sound, 0.30, -19, 2200)


def last_a(rng, take):
    """The whole of it caves in, what is behind it breaks, and links and pieces come down."""
    track = Track(1.50)
    track.blow(piece("swing"), 0.045, -7)
    track.lay(held(low(slower(piece("sledge1"), 0.36), 5200), 0.09, 0.04), 0.04, 0)
    track.lay(dying(low(slower(piece("lid2"), 0.55), 3600), 6.5), 0.04, 0)
    track.lay(crack(rng, 700, 6000, 90), 0.038, 4)
    track.lay(held(slower(piece("gore"), 0.72), 0.24, 0.06), 0.06, -7)
    track.lay(slower(piece("bones"), 0.60), 0.10, -5)
    track.lay(thump(0.50, 100, 32, 8), 0.04, 1)
    track.lay(dying(low(slower(piece("lid6"), 0.72), 4200), 14), 0.21, -7)
    track.lay(low(slower(piece("links"), 0.74), 6500), 0.34, -9)
    track.lay(dying(low(slower(piece("lid4"), 0.92), 3000), 12), 0.66, -9)
    return place(rng, track.sound, 0.60, -16, 2200)


def dent_b(rng, take):
    """The edge bites and stays in it."""
    track = Track(0.55)
    track.lay(held(low(slower(piece(("blade2", "blade3")[take - 1]), 0.42), 2600), 0.04, 0.018), 0.0, 0)
    track.lay(held(slower(piece("rip3"), 0.50), 0.12, 0.05), 0.02, -7)
    track.lay(crack(rng, 1300, 8000, 100), 0.0, -1)
    track.lay(thump(0.22, 150, 60, 15), 0.0, -1)
    return place(rng, track.sound, 0.30, -19, 2200)


def last_b(rng, take):
    """The edge goes in and the plate is torn off, and a moment later the whole of it hits the stone."""
    track = Track(1.65)
    track.blow(piece("swing"), 0.045, -7)
    track.lay(held(low(slower(piece("blade2"), 0.36), 4200), 0.10, 0.05), 0.04, 0)
    track.lay(held(low(slower(piece("sledge2"), 0.34), 3600), 0.08, 0.03), 0.04, -3)
    track.lay(thump(0.44, 108, 36, 8), 0.04, 0)
    track.lay(crack(rng, 900, 7000, 90), 0.038, 3)
    torn = np.tanh(6 * slower(piece("slide")[-int(0.24 * RATE):], 0.50) / 0.2)
    track.lay(held(high(torn, 350), 0.36, 0.05), 0.12, -5)
    track.lay(slower(piece("rip2"), 0.48), 0.13, -4)
    track.lay(dying(low(slower(piece("lid1"), 0.62), 3600), 8), 0.66, -2)
    track.lay(crack(rng, 500, 3500, 70), 0.658, -3)
    track.lay(slower(piece("stone1"), 0.85), 0.66, -4)
    track.lay(thump(0.36, 115, 40, 9), 0.66, -4)
    track.lay(low(slower(piece("links"), 0.80), 6000), 0.72, -15)
    return place(rng, track.sound, 0.60, -16, 2200)


# --- Endless Hunger: slashes, not drinking. The game plays it lower the weaker its wielder is ---

def slash_a(rng, take):
    """One quick slash and the short tear it leaves."""
    track = Track(0.50)
    track.blow(slower(piece("whoosh"), (1.20, 1.32, 1.12)[take - 1]), 0.035, -3)
    track.lay(held(high(slower(piece(("blade1", "blade3", "blade2")[take - 1]), 0.80), 2200), 0.03, 0.015), 0.035, -12)
    track.lay(crack(rng, 2200, 9500, 110), 0.036, 2)
    track.lay(dying(slower(piece(("rip1", "rip2", "rip3")[take - 1]), (0.92, 1.0, 0.85)[take - 1]), 13), 0.04, 0)
    track.lay(held(slower(piece("gore"), 1.25), 0.05, 0.02), 0.045, -6)
    track.lay(thump(0.16, 190, 74, 21), 0.038, -2)
    return place(rng, track.sound, 0.22, -20, 2600)


def slash_b(rng, take):
    """Two, one across the other: the first light, the second through."""
    track = Track(0.65)
    first, second = (("rip3", "rip1"), ("rip3", "rip2"), ("rip2", "rip1"))[take - 1]
    track.blow(slower(piece("whoosh"), 1.42), 0.03, -4)
    track.lay(held(slower(piece(first), 1.25), 0.08, 0.02), 0.035, -5)
    track.lay(crack(rng, 2600, 10000, 130), 0.031, -3)
    track.lay(thump(0.12, 210, 95, 24), 0.033, -7)
    track.blow(slower(piece("whoosh"), 1.05), 0.205, -3)
    track.lay(crack(rng, 1800, 9000, 100), 0.206, 2)
    track.lay(dying(slower(piece(second), 0.85), 12), 0.21, 0)
    track.lay(held(slower(piece("gore"), 1.15), 0.06, 0.025), 0.215, -6)
    track.lay(thump(0.18, 180, 66, 19), 0.208, -2)
    return place(rng, track.sound, 0.22, -20, 2600)


# item: {sound: ((A, B), how many takes, heard how far, how loud its loudest tenth of a second is, in dB)}. The ultimates' and finishers' blows are at -7 to -12.
SOUNDS = {
    "darken_blade": {"burst": ((darken_a, darken_b), 2, 32, -11.0)},
    "divine_sunderer": {"prime": ((prime_a, prime_b), 1, 24, -18.0), "hit": ((hit_a, hit_b), 1, 40, -10.0)},
    "gargoyle_stoneplate": {"shield": ((shield_a, shield_b), 1, 32, -11.0)},
    "steraks_harness": {"trigger": ((trigger_a, trigger_b), 1, 24, -12.0)},
    "spear_of_shojin": {"one": ((strike_a(1), strike_b(1)), 1, 16, -19.0), "two": ((strike_a(2), strike_b(2)), 1, 16, -17.5),
                        "three": ((strike_a(3), strike_b(3)), 1, 32, -11.0)},
    "darius_axe": {"dent": ((dent_a, dent_b), 2, 24, -14.0), "last": ((last_a, last_b), 1, 32, -10.0)},
    "endless_hunger": {"drink": ((slash_a, slash_b), 3, 12, -14.0)},
}
PICKED = {}         # item: "B", once Sanchit prefers it. Every other item plays its A in the game
CEILING = 0.88      # Vorbis overshoots a little: what is written at this peak stays under full scale when the game unpacks it

# How an item is played to somebody who has to judge it: (sound, seconds from the start), at about the pace of the game.
SHOWN = {
    "darken_blade": (("burst", 0.0),),
    "divine_sunderer": (("prime", 0.0), ("hit", 0.9)),
    "gargoyle_stoneplate": (("shield", 0.0),),
    "steraks_harness": (("trigger", 0.0),),
    "spear_of_shojin": (("one", 0.0), ("two", 0.6), ("three", 1.2)),
    "darius_axe": (("dent", 0.0), ("last", 0.8)),
    "endless_hunger": (("drink", 0.0),),
}


def made(item, sound, version=1, letter=None):
    """One finished sound: brought to its loudness, its highest peaks rounded off instead of cut."""
    letter = letter or PICKED.get(item, "A")
    makers, _, _, loud = SOUNDS[item][sound]
    rng = np.random.default_rng([sum(map(ord, f"{item}.{sound}.{letter}")), version])
    track = ends(high(makers["AB".index(letter)](rng, version), 28), 0.001, 0.06)
    gain = 10 ** ((loud - heard(track)) / 20)
    for _ in range(12):
        done = CEILING * np.tanh(track * gain / CEILING)
        gain *= 10 ** ((loud - heard(done)) / 20)
    return CEILING * np.tanh(track * gain / CEILING)


def shown(item, letter):
    track = np.zeros(0)
    for sound, at in SHOWN[item]:
        one = made(item, sound, 1, letter)
        track = np.concatenate([track, np.zeros(max(0, int(at * RATE) + len(one) - len(track)))])
        base.put(track, one, at)
    return track


def cut(folder):
    PIECES.mkdir(exist_ok=True)
    for name, (recording, first, last) in CUTS.items():
        track = decoded(folder / f"{recording}.mp3")[int(first * RATE):int(last * RATE)]
        base.write(track * min(1.0, 0.98 / np.max(np.abs(track))) if name != "breath" else track * 0.9 / np.max(np.abs(track)), PIECES / f"{name}.flac",
                   "-c:a", "flac", "-sample_fmt", "s16", "-compression_level", "12")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path)
    parser.add_argument("--cut", type=Path)
    args = parser.parse_args()
    if args.cut:
        cut(args.cut)
        return
    for number, (item, sounds) in enumerate(SOUNDS.items(), 1):
        for sound, (_, takes, _, _) in sounds.items():
            for letter in "AB":
                for take in range(1, takes + 1):
                    track = made(item, sound, take, letter)
                    print(f"{item} {sound}{take} {letter}: {len(track) / RATE:.2f} s, peak {np.max(np.abs(track)):.2f}, loudest 0.1 s {heard(track):.1f} dB,"
                          f" 0.4 s {heard(track, 0.4):.1f} dB, on a phone {heard(high(high(track, 300), 300)):.1f} dB")
        if args.listen:
            args.listen.mkdir(parents=True, exist_ok=True)
            base.write(np.concatenate([shown(item, "A"), np.zeros(RATE), shown(item, "B")]), args.listen / f"{number}-{item.replace('_', '-')}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
