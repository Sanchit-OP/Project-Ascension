"""Sounds for combat effects (docs/progression/combat-spectacle.md): Heartwood of Pallas. Made from noise and sine waves here, from nothing.

    python tools/generate-combat-sounds.py           write them
    python tools/generate-combat-sounds.py --report  also print each one's length, peak, loudness and where its energy sits

Needs numpy, scipy and ffmpeg. Mono, so the game can place them in the world. Nobody has heard them until a person says so: the report only
shows they are not silent, not clipped and not longer than their moment.
"""

import argparse
import json
import subprocess
from pathlib import Path

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ASSETS = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
OUT = ASSETS / "sounds/item/heartwood_of_pallas"


def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def noise(rng, seconds):
    return rng.uniform(-1, 1, int(seconds * RATE))


def band(signal, low, high):
    return sosfilt(butter(2, [low, high], "bandpass", fs=RATE, output="sos"), signal)


def low(signal, cut):
    return sosfilt(butter(2, cut, "lowpass", fs=RATE, output="sos"), signal)


def put(track, sound, at, gain=1.0):
    start = int(at * RATE)
    end = min(len(track), start + len(sound))
    track[start:end] += sound[:end - start] * gain


def glide(seconds, start, end, bend=1.0):
    """A sine whose pitch slides from start to end."""
    t = time(seconds)
    pitch = start + (end - start) * (t / seconds) ** bend
    return np.sin(2 * np.pi * np.cumsum(pitch) / RATE)


def crack(rng, seconds, centre, sharp):
    """Dry wood breaking: a click of noise around one pitch, with a little of the wood ringing after it."""
    t = time(seconds)
    snap = band(noise(rng, seconds), centre * 0.6, min(centre * 2.2, 18000)) * np.exp(-t * sharp)
    ring = np.sin(2 * np.pi * centre * 0.42 * t) * np.exp(-t * sharp * 0.45) * 0.35
    return snap + ring


def creak(rng):
    """Bent wood: hundreds of tiny slips that come faster as it tightens, heard through the hollow of the bow."""
    length = 0.55
    track = np.zeros(int(length * RATE))
    at, gap = 0.0, 0.017
    while at < length - 0.06:
        put(track, crack(rng, 0.03, rng.uniform(700, 1100), 260), at, rng.uniform(0.4, 1.0) * np.sin(np.pi * at / length) ** 0.7)
        gap *= 0.985
        at += gap * rng.uniform(0.75, 1.3)
    return band(track, 180, 3200) + 0.5 * band(track, 260, 520)


def ready(rng):
    """One heartbeat, two beats close together, with a faint high note that stays: the core has lit."""
    track = np.zeros(int(0.9 * RATE))
    for at, gain, pitch in ((0.0, 1.0, 74), (0.17, 0.72, 62)):
        t = time(0.32)
        beat = glide(0.32, pitch * 1.9, pitch, 0.35) * np.exp(-t * 13) + low(noise(rng, 0.32), 240) * np.exp(-t * 55) * 1.2
        beat += glide(0.32, pitch * 5.2, pitch * 3.1, 0.35) * np.exp(-t * 22) * 0.5  # what a small speaker can still play
        put(track, beat, at, gain)
    t = time(0.75)
    glow = sum(np.sin(2 * np.pi * f * t) * g for f, g in ((392, 1.0), (587.3, 0.6), (1174.7, 0.22)))
    put(track, glow * np.minimum(1, t / 0.05) * np.exp(-t * 5), 0.14, 0.11)
    return track


def loose(rng):
    """A deep snap: the string, then the weight of it, then air closing behind the bolt."""
    track = np.zeros(int(0.85 * RATE))
    put(track, crack(rng, 0.12, 1500, 70), 0.0, 3.0)
    t = time(0.45)
    put(track, glide(0.45, 190, 48, 0.4) * np.exp(-t * 9), 0.004, 0.7)
    put(track, np.sin(2 * np.pi * 146 * t + 3 * np.sin(2 * np.pi * 31 * t)) * np.exp(-t * 15), 0.01, 0.35)
    t = time(0.6)
    put(track, band(noise(rng, 0.6), 500, 2600) * np.minimum(1, t / 0.04) * np.exp(-t * 8), 0.03, 0.4)
    return track


def thorn(rng):
    """One thorn pushing up: three small cracks and a dull knock."""
    track = np.zeros(int(0.3 * RATE))
    for at, centre, gain in ((0.0, 1900, 0.8), (0.035, 2500, 0.5), (0.08, 1500, 1.0)):
        put(track, crack(rng, 0.12, centre, 85), at, gain)
    t = time(0.16)
    put(track, np.sin(2 * np.pi * 205 * t) * np.exp(-t * 32), 0.078, 0.45)
    return track


def burst(rng):
    """Branches tearing through: a blow, a spray of cracks that thins out, and embers settling."""
    track = np.zeros(int(1.5 * RATE))
    t = time(0.6)
    put(track, glide(0.6, 150, 38, 0.35) * np.exp(-t * 7), 0.0, 0.8)
    put(track, low(noise(rng, 0.6), 900) * np.exp(-t * 18), 0.0, 0.9)
    at = 0.0
    while at < 0.42:
        put(track, crack(rng, 0.16, rng.uniform(700, 2600), rng.uniform(45, 95)), at, (1 - at / 0.5) * rng.uniform(1.4, 2.6))
        at += rng.uniform(0.008, 0.045)
    for _ in range(46):
        put(track, crack(rng, 0.03, rng.uniform(3000, 6500), 320), rng.uniform(0.5, 1.4), rng.uniform(0.15, 0.5))
    return track


def miss(rng):
    """Dead wood on stone: a knock with nothing after it."""
    track = np.zeros(int(0.35 * RATE))
    t = time(0.3)
    put(track, np.sin(2 * np.pi * 128 * t) * np.exp(-t * 26) + 0.9 * np.sin(2 * np.pi * 311 * t) * np.exp(-t * 48), 0.0, 1.0)
    put(track, low(crack(rng, 0.1, 800, 60), 1400), 0.0, 0.8)
    return track


SOUNDS = {
    # name: (maker, how many versions, how far it is heard in blocks, peak)
    "creak": (creak, 3, 16, 0.55),
    "ready": (ready, 1, 16, 0.85),
    "loose": (loose, 2, 32, 0.9),
    "thorn": (thorn, 4, 24, 0.7),
    "burst": (burst, 3, 48, 0.95),
    "miss": (miss, 2, 24, 0.75),
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", action="store_true")
    report = parser.parse_args().report
    OUT.mkdir(parents=True, exist_ok=True)
    events = {}
    for name, (maker, versions, distance, peak) in SOUNDS.items():
        entries = []
        for version in range(1, versions + 1):
            rng = np.random.default_rng([sum(map(ord, name)), version])
            track = maker(rng)
            track[-int(0.01 * RATE):] *= np.linspace(1, 0, int(0.01 * RATE))
            track = np.tanh(track / np.max(np.abs(track)) * 1.4)
            track *= peak / np.max(np.abs(track))
            path = OUT / f"{name}{version}.ogg"
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "4",
                            "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)],
                           input=track.astype("<f4").tobytes(), check=True)
            entries.append({"name": f"ascension_combat:item/heartwood_of_pallas/{name}{version}", "attenuation_distance": distance})
            if report:
                power = np.abs(np.fft.rfft(track)) ** 2
                pitch = np.fft.rfftfreq(len(track), 1 / RATE)
                parts = [power[(pitch >= a) & (pitch < b)].sum() / power.sum() for a, b in ((0, 200), (200, 1000), (1000, 4000), (4000, 22050))]
                print(f"{name}{version}: {len(track) / RATE:.2f} s, peak {np.max(np.abs(track)):.2f}, rms {20 * np.log10(np.sqrt(np.mean(track ** 2))):.1f} dB,"
                      f" energy below 200 Hz / 1k / 4k / above: " + " / ".join(f"{p:.0%}" for p in parts))
        events[f"item.heartwood_of_pallas.{name}"] = {"subtitle": f"subtitles.ascension_combat.heartwood_of_pallas.{name}", "sounds": entries}
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"{sum(v for _, v, _, _ in SOUNDS.values())} sounds for {len(events)} events")


if __name__ == "__main__":
    main()
