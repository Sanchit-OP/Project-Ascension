"""Sounds for combat effects (docs/progression/combat-spectacle.md): Heartwood of Pallas, and stasis. Made from noise and sine waves here, from nothing.

    python tools/generate-combat-sounds.py             write them
    python tools/generate-combat-sounds.py --report    also print each one's length, peak, loudness and where its energy sits
    python tools/generate-combat-sounds.py --listen D  also write .mp3 files to D for a person to hear, with stasis in all three of its versions

Stasis has three versions to choose from (bell, clock, choir); IN_GAME says which one the game plays.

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
OUT = ASSETS / "sounds/item"
IN_GAME = "bell"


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


# --- stasis: a golden chime that stops time, a shimmer while it stands still, and a clean release ---
# How a struck bar of bright metal rings: each overtone's pitch against the lowest, how loud, how fast it dies.
METAL = ((1.0, 1.0, 1.0), (2.0, 0.55, 1.2), (2.76, 0.6, 1.7), (4.07, 0.3, 2.3), (5.4, 0.34, 2.9), (8.93, 0.16, 4.6))
LOOP = 2.0      # seconds in one turn of the shimmer; everything in it comes round a whole number of times


def chime(pitch, seconds, decay, bright=1.0, bend=0.0):
    """One struck bell. Every overtone is two, a hair apart, which is what makes metal shimmer. {bend} is how far it starts above its pitch."""
    t = time(seconds)
    slide = 1 + bend * np.exp(-t * 22)
    phase = 2 * np.pi * np.cumsum(pitch * slide) / RATE
    track = np.zeros_like(t)
    for ratio, loud, dies in METAL:
        if pitch * ratio > 15000:
            continue
        gain = loud * (bright if ratio > 2.5 else 1.0) * np.exp(-t * decay * dies)
        track += gain * (np.sin(phase * ratio) + 0.8 * np.sin(phase * ratio * 1.0023 + ratio)) / 1.8
    return track * np.minimum(1, t / 0.0015)


def hall(rng, track, seconds, wet, cut=7500):
    """Rings on in a large bright room."""
    t = time(seconds)
    room = band(noise(rng, seconds), 300, cut) * np.exp(-t * 5.2 / seconds) * np.minimum(1, t / 0.012)
    size = len(track) + len(room) - 1
    tail = np.fft.irfft(np.fft.rfft(track, size) * np.fft.rfft(room, size), size)[:len(track)]
    return track + tail / max(np.max(np.abs(tail)), 1e-9) * np.max(np.abs(track)) * wet


def breath_in(rng, seconds, low_end, high_end):
    """Air drawn in: noise that climbs and stops dead."""
    t = time(seconds)
    grow = (t / seconds) ** 2.6
    return band(noise(rng, seconds), low_end, high_end) * grow


def looped(parts):
    """Steady tones for the shimmer, each (pitch, loudness, how many times it swells in one turn, where the swell starts)."""
    t = time(LOOP)
    track = np.zeros_like(t)
    for pitch, loud, swells, start in parts:
        pitch = round(pitch * LOOP) / LOOP
        track += loud * np.sin(2 * np.pi * pitch * t) * (0.62 + 0.38 * np.sin(2 * np.pi * (swells * t / LOOP + start)))
    return track


def wrap(track, sound, at, gain):
    """Puts a sound in the loop; what runs over the end goes on at the start."""
    start = int(at * RATE)
    where = (start + np.arange(len(sound))) % len(track)
    np.add.at(track, where, sound * gain)


def bell_begin(rng):
    """A great bright bell with a small high one inside it, struck once; its pitch sags for an instant, as if the air had thickened."""
    track = np.zeros(int(2.3 * RATE))
    for pitch, gain, decay in ((659.3, 1.0, 2.3), (987.8, 0.75, 2.8), (1318.5, 0.6, 3.2), (1661.2, 0.42, 3.8), (2637.0, 0.26, 5.0)):
        put(track, chime(pitch, 2.2, decay, 1.0, 0.05), 0.0, gain)
    t = time(0.5)
    put(track, glide(0.5, 210, 82, 0.35) * np.exp(-t * 8), 0.0, 1.0)                       # the weight of it
    put(track, band(noise(rng, 0.05), 3000, 12000) * np.exp(-time(0.05) * 130), 0.0, 0.7)  # the strike
    return hall(rng, track, 1.9, 0.5)


def bell_hold(rng):
    track = looped(((659.3, 0.5, 1, 0.0), (661.0, 0.4, 2, 0.3), (987.8, 0.36, 2, 0.1), (989.6, 0.3, 1, 0.6), (1318.5, 0.26, 3, 0.2), (1975.5, 0.14, 2, 0.8),
                    (2637.0, 0.1, 3, 0.5), (164.8, 0.4, 1, 0.5)))
    for _ in range(7):
        wrap(track, chime(rng.choice([2637.0, 3322.4, 3951.1, 5274.0]), 0.9, 6.0), rng.uniform(0, LOOP), rng.uniform(0.05, 0.13))
    return track


def bell_end(rng):
    """The gold lets go: two rising notes and a rush of air."""
    track = np.zeros(int(1.5 * RATE))
    put(track, chime(987.8, 1.2, 4.6), 0.0, 0.8)
    put(track, chime(1318.5, 1.3, 4.2), 0.07, 1.0)
    put(track, chime(1975.5, 1.3, 4.6), 0.14, 0.7)
    t = time(0.5)
    put(track, band(noise(rng, 0.5), 1800, 9000) * np.minimum(1, t / 0.02) * np.exp(-t * 9), 0.0, 0.5)
    return hall(rng, track, 1.2, 0.4)


def tick(rng, pitch):
    """One beat of a large clock: brass on brass."""
    return crack(rng, 0.07, pitch, 120) * 0.8 + chime(pitch * 0.9, 0.07, 45) * 0.9


def clock_begin(rng):
    """A heavy gong of a chime, and under it a clock that ticks slower, and slower, and stops."""
    track = np.zeros(int(2.4 * RATE))
    for pitch, gain, decay in ((440.0, 1.0, 1.9), (659.3, 0.8, 2.4), (1108.7, 0.6, 3.0), (1760.0, 0.4, 4.2), (3520.0, 0.18, 6.0)):
        put(track, chime(pitch, 2.3, decay, 1.1, 0.16), 0.0, gain)
    t = time(0.7)
    put(track, glide(0.7, 260, 55, 0.3) * np.exp(-t * 6), 0.0, 1.2)
    for at, gain, pitch in ((0.10, 1.3, 2500), (0.24, 1.15, 2350), (0.46, 0.95, 2150), (0.82, 0.75, 1900), (1.4, 0.5, 1600)):
        put(track, tick(rng, pitch), at, gain)
    return hall(rng, track, 1.7, 0.42)


def clock_hold(rng):
    return looped(((440.0, 0.5, 1, 0.0), (441.5, 0.45, 1, 0.5), (659.3, 0.34, 2, 0.2), (1108.7, 0.22, 2, 0.7), (1110.5, 0.18, 1, 0.1), (1760.0, 0.12, 3, 0.4),
                   (3520.0, 0.05, 4, 0.0), (110.0, 0.5, 1, 0.25), (111.0, 0.35, 1, 0.75)))


def clock_end(rng):
    """The clock starts again: ticks that run together into one bright stroke."""
    track = np.zeros(int(1.6 * RATE))
    for at, gain in ((0.0, 0.8), (0.11, 0.9), (0.18, 1.0), (0.225, 1.0)):
        put(track, tick(rng, 2300 + 900 * at), at, gain)
    for pitch, gain in ((880.0, 0.9), (1318.5, 0.8), (1760.0, 0.6), (2217.5, 0.4)):
        put(track, chime(pitch, 1.2, 4.4, 1.0, -0.05), 0.26, gain)
    return hall(rng, track, 1.2, 0.4)


def voices(pitch, seconds, rng):
    """Many voices on one note, far off, singing an open vowel."""
    t = time(seconds)
    track = np.zeros_like(t)
    for _ in range(5):
        wander = 1 + 0.004 * np.sin(2 * np.pi * rng.uniform(4.2, 5.8) * t + rng.uniform(0, 6)) + rng.uniform(-0.004, 0.004)
        phase = 2 * np.pi * np.cumsum(pitch * wander) / RATE
        for k in range(1, 14):
            f = pitch * k
            vowel = np.exp(-((f - 760) / 260) ** 2) + 0.7 * np.exp(-((f - 1220) / 300) ** 2) + 0.3 * np.exp(-((f - 2700) / 500) ** 2) + 0.05
            track += np.sin(phase * k + rng.uniform(0, 6)) * vowel / k ** 0.3
    return track / np.max(np.abs(track))


def choir_begin(rng):
    """Five small golden notes running up into one held chord, with voices behind it."""
    track = np.zeros(int(2.5 * RATE))
    for i, pitch in enumerate((784.0, 987.8, 1174.7, 1568.0, 2349.3)):
        put(track, chime(pitch, 2.0, 2.9 + 0.3 * i, 1.0, 0.02), 0.036 * i, 0.62 + 0.09 * i)
    put(track, breath_in(rng, 0.15, 2500, 12000), 0.0, 0.8)
    t = time(2.2)
    for pitch in (392.0, 587.3, 784.0):
        put(track, voices(pitch, 2.2, rng) * np.minimum(1, t / 0.09) * np.exp(-t * 1.6), 0.12, 0.42)
    t = time(0.45)
    put(track, glide(0.45, 180, 98, 0.35) * np.exp(-t * 8), 0.15, 0.9)
    return hall(rng, track, 2.1, 0.5)


def choir_hold(rng):
    track = looped(((392.0, 0.4, 1, 0.0), (393.0, 0.35, 1, 0.5), (587.3, 0.4, 2, 0.2), (588.5, 0.3, 1, 0.7), (784.0, 0.5, 1, 0.3), (785.5, 0.4, 2, 0.8), (1174.7, 0.34, 2, 0.6),
                    (1568.0, 0.15, 3, 0.1), (196.0, 0.4, 1, 0.4)))
    for i in range(10):
        wrap(track, chime(rng.choice([2349.3, 3136.0, 3951.1, 4698.6]), 0.8, 7.0), LOOP * (i + rng.uniform(0, 0.7)) / 10, rng.uniform(0.06, 0.15))
    return track


def choir_end(rng):
    """The same notes let fall upwards, quick and light, and the voices breathe out."""
    track = np.zeros(int(1.6 * RATE))
    for i, pitch in enumerate((1174.7, 1568.0, 2349.3, 3136.0)):
        put(track, chime(pitch, 1.1, 5.0), 0.05 * i, 0.9 - 0.1 * i)
    t = time(0.8)
    put(track, voices(784.0, 0.8, rng) * np.minimum(1, t / 0.03) * np.exp(-t * 5.5), 0.0, 0.5)
    put(track, band(noise(rng, 0.8), 1500, 8000) * np.minimum(1, t / 0.05) * np.exp(-t * 7), 0.0, 0.35)
    return hall(rng, track, 1.3, 0.45)


STASIS = {"bell": (bell_begin, bell_hold, bell_end), "clock": (clock_begin, clock_hold, clock_end), "choir": (choir_begin, choir_hold, choir_end)}

HEARTWOOD = {
    # name: (maker, how many versions, how far it is heard in blocks, peak)
    "creak": (creak, 3, 16, 0.55),
    "ready": (ready, 1, 16, 0.85),
    "loose": (loose, 2, 32, 0.9),
    "thorn": (thorn, 4, 24, 0.7),
    "burst": (burst, 3, 48, 0.95),
    "miss": (miss, 2, 24, 0.75),
}


ITEMS = {
    "heartwood_of_pallas": HEARTWOOD,
    "stasis": {name: (maker, 1, 32 if name != "hold" else 20, peak)
               for name, maker, peak in zip(("begin", "hold", "end"), STASIS[IN_GAME], (0.92, 0.42, 0.75))},
}


def made(name, maker, version, peak, turns=False):
    """One finished sound. {turns}: it plays round and round, so its ends must meet and not be faded."""
    rng = np.random.default_rng([sum(map(ord, name)), version])
    track = maker(rng)
    if turns:
        return track * peak / np.max(np.abs(track))
    track[-int(0.01 * RATE):] *= np.linspace(1, 0, int(0.01 * RATE))
    track = np.tanh(track / np.max(np.abs(track)) * 1.4)
    return track * peak / np.max(np.abs(track))


def write(track, path, *how):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", *how,
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)],
                   input=track.astype("<f4").tobytes(), check=True)


def describe(name, track):
    power = np.abs(np.fft.rfft(track)) ** 2
    pitch = np.fft.rfftfreq(len(track), 1 / RATE)
    parts = [power[(pitch >= a) & (pitch < b)].sum() / power.sum() for a, b in ((0, 200), (200, 1000), (1000, 4000), (4000, 22050))]
    print(f"{name}: {len(track) / RATE:.2f} s, peak {np.max(np.abs(track)):.2f}, rms {20 * np.log10(np.sqrt(np.mean(track ** 2))):.1f} dB,"
          f" energy below 200 Hz / 1k / 4k / above: " + " / ".join(f"{p:.0%}" for p in parts))


def listen(folder):
    """For a person's ears: stasis whole, as three seconds in the game would sound, and Heartwood's sounds one after another."""
    folder.mkdir(parents=True, exist_ok=True)
    mp3 = ("-c:a", "libmp3lame", "-b:a", "192k")
    for letter, (version, (begin, hold, end)) in zip("ABC", STASIS.items()):
        track = np.zeros(int(5.0 * RATE))
        put(track, made("begin", begin, 1, 0.92), 0.2)
        turn = made("hold", hold, 1, 0.42)
        held = np.tile(turn, 3)[:int(3.05 * RATE)] * 0.7
        held *= np.minimum(1, time(3.05) / 0.5) * np.minimum(1, (3.05 - time(3.05)) / 0.2)
        put(track, held, 0.2)
        put(track, made("end", end, 1, 0.75), 3.2)
        describe(f"stasis {letter} {version}", track)
        write(np.clip(track, -1, 1), folder / f"stasis-{letter}-{version}.mp3", *mp3)
    sounds = {name: [made(name, maker, v, peak) for v in range(1, versions + 1)] for name, (maker, versions, _, peak) in HEARTWOOD.items()}
    for name, takes in sounds.items():
        write(np.concatenate([np.concatenate([take, np.zeros(int(0.5 * RATE))]) for take in takes]), folder / f"heartwood-{name}.mp3", *mp3)
    # A whole fight with the bow: three thorns, a held draw, ready, the shot, and what it does.
    fight = np.zeros(int(8.5 * RATE))
    for i in range(3):
        put(fight, sounds["thorn"][i], 0.2 + 0.7 * i, 0.6)
    put(fight, sounds["creak"][0], 2.6, 0.8)
    put(fight, sounds["creak"][1], 3.3, 0.8)
    put(fight, sounds["ready"][0], 4.1)
    put(fight, sounds["loose"][0], 5.3)
    put(fight, sounds["burst"][0], 5.6)
    write(np.clip(fight, -1, 1), folder / "heartwood-a-whole-hunt.mp3", *mp3)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", action="store_true")
    parser.add_argument("--listen", type=Path)
    args = parser.parse_args()
    events = {}
    for item, sounds in ITEMS.items():
        (OUT / item).mkdir(parents=True, exist_ok=True)
        for name, (maker, versions, distance, peak) in sounds.items():
            entries = []
            for version in range(1, versions + 1):
                track = made(name, maker, version, peak, turns=name == "hold")
                write(track, OUT / item / f"{name}{version}.ogg", "-c:a", "libvorbis", "-q:a", "4")
                entries.append({"name": f"ascension_combat:item/{item}/{name}{version}", "attenuation_distance": distance})
                if args.report:
                    describe(f"{item} {name}{version}", track)
            events[f"item.{item}.{name}"] = {"subtitle": f"subtitles.ascension_combat.{item}.{name}", "sounds": entries}
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"{sum(versions for sounds in ITEMS.values() for _, versions, _, _ in sounds.values())} sounds for {len(events)} events")
    if args.listen:
        listen(args.listen)


if __name__ == "__main__":
    main()
