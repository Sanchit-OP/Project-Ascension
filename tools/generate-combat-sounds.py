"""Sounds for combat effects (docs/progression/combat-spectacle.md): Heartwood of Pallas, and stasis. Made from noise and sine waves here, from nothing.
Heartwood's draw, hold, loose, flight and hit come from generate-bow-sounds.py, and the dashes of Galeforce and Rocketbelt from generate-dash-sounds.py; all of
them are written into the game from here, and so are those of the other legendaries (generate-persona-sounds.py from nothing, generate-recorded-sounds.py from
recordings) and of the ultimates and finishers (generate-ultimate-sounds.py).

    python tools/generate-combat-sounds.py             write them
    python tools/generate-combat-sounds.py --check     write nothing: every file sounds.json names is there, unpacks, is mono, is not cut off at full scale and
                                                       does not begin with silence; prints each one's length and loudness
    python tools/generate-combat-sounds.py --report    also print each one's length, peak, loudness and where its energy sits
    python tools/generate-combat-sounds.py --listen D  also write .mp3 files to D for a person to hear, each a whole moment long

Stasis is a bell that stops time, chosen by Sanchit from three (2026-12-23).

Needs numpy, scipy and ffmpeg. Mono, so the game can place them in the world. Nobody has heard them until a person says so: the report only
shows they are not silent, not clipped and not longer than their moment.
"""

import argparse
import importlib.util
import json
import subprocess
from pathlib import Path

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
ASSETS = Path(__file__).resolve().parent.parent / "modules/combat/src/main/resources/assets/ascension_combat"
OUT = ASSETS / "sounds/item"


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


STASIS = {
    "begin": (bell_begin, 1, 32, 0.92),
    "hold": (bell_hold, 1, 20, 0.42),
    "end": (bell_end, 1, 32, 0.75),
}

HEARTWOOD = {
    # name: (maker, how many versions, how far it is heard in blocks, peak)
    "thorn": (thorn, 4, 24, 0.7),
    "burst": (burst, 3, 48, 0.95),
    "miss": (miss, 2, 24, 0.75),
}


def beside(name):
    """A sound script next to this one, which is built out of what is above."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), Path(__file__).resolve().parent / f"generate-{name}.py")
    script = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(script)
    return script


# How far each dash sound is heard, in blocks. It is played on the player, who carries it along.
DASHES = {"dash": 24, "vent": 20}


# The game plays an arrow's hit up to a third higher than it was made: this takes that back.
SLOWER = {"hit": 0.83}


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
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-threads", "1", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", *how, "-threads", "1",
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)],
                   input=track.astype("<f4").tobytes(), check=True)


def describe(name, track):
    power = np.abs(np.fft.rfft(track)) ** 2
    pitch = np.fft.rfftfreq(len(track), 1 / RATE)
    parts = [power[(pitch >= a) & (pitch < b)].sum() / power.sum() for a, b in ((0, 200), (200, 1000), (1000, 4000), (4000, 22050))]
    print(f"{name}: {len(track) / RATE:.2f} s, peak {np.max(np.abs(track)):.2f}, rms {20 * np.log10(np.sqrt(np.mean(track ** 2))):.1f} dB,"
          f" energy below 200 Hz / 1k / 4k / above: " + " / ".join(f"{p:.0%}" for p in parts))


def check():
    """What can be known of the finished files without the game."""
    recorded = beside("recorded-sounds")
    problems, named = [], set()
    for event, about in json.loads((ASSETS / "sounds.json").read_text(encoding="utf-8")).items():
        if not about["sounds"]:
            problems.append(f"{event} is silent")
        for entry in about["sounds"]:
            space, _, name = entry["name"].partition(":")
            if space != "ascension_combat" or entry.get("type") == "event":
                problems.append(f"{event} plays {entry['name']}, which is not ours")
                continue
            file = ASSETS / f"sounds/{name}.ogg"
            named.add(file)
            if not file.is_file():
                problems.append(f"{event}: {name}.ogg is missing")
                continue
            channels = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "stream=codec_name,channels", "-of", "csv=p=0", str(file)], capture_output=True, text=True)
            if channels.stdout.strip() != "vorbis,1":
                problems.append(f"{name}: {channels.stdout.strip() or channels.stderr.strip()} instead of one channel of Vorbis")
                continue
            track = recorded.decoded(file)
            peak = np.max(np.abs(track))
            begins = np.argmax(np.abs(track) > 0.02 * peak) / RATE
            if peak > 1.12:
                problems.append(f"{name}: peak {peak:.2f}, cut off")
            if begins > 0.5:
                problems.append(f"{name}: {begins:.2f} s of silence at its start")
            print(f"{name}: {len(track) / RATE:.2f} s, begins at {begins * 1000:.0f} ms, peak {peak:.2f}, loudest 0.1 s {recorded.heard(track):.1f} dB,"
                  f" 0.4 s {recorded.heard(track, 0.4):.1f} dB")
    problems += [f"{file.name} is named nowhere" for file in sorted((ASSETS / "sounds").rglob("*.ogg")) if file not in named]
    print("\n".join(problems) or f"{len(named)} files, nothing wrong")
    return len(problems)


def listen(folder):
    """For a person's ears: stasis whole, as three seconds in the game would sound, and Heartwood's sounds one after another."""
    folder.mkdir(parents=True, exist_ok=True)
    mp3 = ("-c:a", "libmp3lame", "-b:a", "192k")
    track = np.zeros(int(5.0 * RATE))
    put(track, made("begin", bell_begin, 1, 0.92), 0.2)
    held = np.tile(made("hold", bell_hold, 1, 0.42), 3)[:int(3.05 * RATE)] * 0.7
    held *= np.minimum(1, time(3.05) / 0.5) * np.minimum(1, (3.05 - time(3.05)) / 0.2)
    put(track, held, 0.2)
    put(track, made("end", bell_end, 1, 0.75), 3.2)
    write(np.clip(track, -1, 1), folder / "stasis.mp3", *mp3)
    for name, (maker, versions, _, peak) in HEARTWOOD.items():
        takes = [made(name, maker, v, peak) for v in range(1, versions + 1)]
        write(np.concatenate([np.concatenate([take, np.zeros(int(0.5 * RATE))]) for take in takes]), folder / f"heartwood-{name}.mp3", *mp3)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", action="store_true")
    parser.add_argument("--listen", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    if args.check:
        raise SystemExit(1 if check() else 0)
    bow = beside("bow-sounds")
    dashes = beside("dash-sounds").made()
    made_by = [("heartwood_of_pallas", bow.YEW, bow.made), ("heartwood_of_pallas", HEARTWOOD, made),
               ("stasis", STASIS, lambda name, maker, version, peak: made(name, maker, version, peak, turns=name == "hold"))]
    made_by += [(item, {name: (track, 1, DASHES[name], 0) for name, track in sounds.items()}, lambda name, track, version, peak: track)
                for item, sounds in dashes.items()]
    events = {}
    count = 0
    for item, sounds, maker_of in made_by:
        (OUT / item).mkdir(parents=True, exist_ok=True)
        for name, (maker, versions, distance, peak) in sounds.items():
            entries = []
            for version in range(1, versions + 1):
                track = maker_of(name, maker, version, peak)
                write(track, OUT / item / f"{name}{version}.ogg", "-c:a", "libvorbis", "-q:a", "4")
                entry = {"name": f"ascension_combat:item/{item}/{name}{version}", "attenuation_distance": distance}
                if item == "heartwood_of_pallas" and name in SLOWER:
                    entry["pitch"] = SLOWER[name]
                entries.append(entry)
                count += 1
                if args.report:
                    describe(f"{item} {name}{version}", track)
            events[f"item.{item}.{name}"] = {"subtitle": f"subtitles.ascension_combat.{item}.{name}", "sounds": entries}
    personas, recorded = beside("persona-sounds"), beside("recorded-sounds")
    for script, item, sounds in [(script, item, sounds) for script in (personas, recorded) for item, sounds in script.SOUNDS.items()]:
        (OUT / item).mkdir(parents=True, exist_ok=True)
        for name, (_, versions, distance, _) in sounds.items():
            entries = []
            for version in range(1, versions + 1):
                write(script.made(item, name, version), OUT / item / f"{name}{version}.ogg", "-c:a", "libvorbis", "-q:a", "4")
                entries.append({"name": f"ascension_combat:item/{item}/{name}{version}", "attenuation_distance": distance})
                count += 1
            events[f"item.{item}.{name}"] = {"subtitle": f"subtitles.ascension_combat.{item}.{name}", "sounds": entries}
    ultimates = beside("ultimate-sounds").SOUNDS
    (ASSETS / "sounds/ultimate").mkdir(parents=True, exist_ok=True)
    for name, (maker, versions, distance, peak) in ultimates.items():
        entries = []
        for version in range(1, versions + 1):
            file = f"ultimate/{name.replace('.', '_')}{version}"
            write(made(name, maker, version, peak), ASSETS / f"sounds/{file}.ogg", "-c:a", "libvorbis", "-q:a", "4")
            entries.append({"name": f"ascension_combat:{file}", "attenuation_distance": distance})
            count += 1
        events[f"ultimate.{name}"] = {"subtitle": f"subtitles.ascension_combat.ultimate.{name}", "sounds": entries}
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"{count} sounds for {len(events)} events")
    if args.listen:
        listen(args.listen)


if __name__ == "__main__":
    main()
