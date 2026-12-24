"""The two dashes, Galeforce's and Rocketbelt's (docs/progression/combat-spectacle.md, section 12). Made here from nothing: noise, sine waves and the small struck
bodies of the yew bow.

    python tools/generate-combat-sounds.py             writes these into the game, with every other combat sound
    python tools/generate-dash-sounds.py --listen D    one .mp3 for each in D
    python tools/generate-dash-sounds.py --report      how sharp each one starts and how much it crackles, against the game's two firework sounds they replaced
    python tools/generate-dash-sounds.py --picture P   what they look like (time across, pitch up)

Who they are, which is where the sounds come from:

  Galeforce is a storm somebody caught and strung into a bow. It is not angry, it is restless: it has waited to run, and when the hand opens it runs, and the
  archer goes with it. It is all air and cord. Nothing in it can burn or break, so nothing in it may bang. Its dash is the gust: a broad rush that swells up from
  behind, passes over and leaves an eddy turning in the grass.

  Rocketbelt is an old machine by somebody who made few and made them well. It is worn on the hip, it does one thing, and it does it the same way every time. It
  is proud of being on time. It pushes; it never goes off. Its dash is the turbine: a catch snaps open, a small wheel spools up faster than you can follow,
  carries you, and takes its time to run down. Half a second after the key it lets go of what pressure is left, and that is the moment that hurts whoever stands
  near: the vent, a sound of its own, because it is heard where the player has got to.

Sanchit picked these two on 2026-12-24, each out of three. The other four (the cut, the storm string, pressed gas, three valves) are in this file's history
(commit 6b7ade55).

Needs numpy, scipy and ffmpeg.
"""

import argparse
import importlib.util
import json
import subprocess
from pathlib import Path

import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.signal import butter, fftconvolve, istft, sosfilt, stft

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("bow_sounds", HERE / "generate-bow-sounds.py")
bow = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(bow)
base = bow.base
RATE, time, put = bow.RATE, bow.time, bow.put


# ---- what they are made of

def curve(points, seconds, pitch=False):
    """A smooth line through (when, how much). {pitch}: even steps for the ear, which hears ratios."""
    when, much = np.array(points, float).T
    much = np.log(much) if pitch else much
    out = PchipInterpolator(when, much)(np.clip(time(seconds), when[0], when[-1]))
    return np.exp(out) if pitch else np.maximum(out, 0)


def air(rng, seconds, centre, wide, loud, grain=1024):
    """Moving air: noise whose colour is a hill around {centre} hertz, {wide} octaves to each side, as loud as {loud}; all three are lines over time."""
    hiss = rng.normal(0, 1, int(seconds * RATE))
    pitch, when, picture = stft(hiss, RATE, nperseg=grain, noverlap=grain * 3 // 4)
    at = np.minimum((when * RATE).astype(int), len(hiss) - 1)
    away = np.log2(np.maximum(pitch, 20)[:, None] / centre[at][None, :]) / np.broadcast_to(wide, len(hiss))[at][None, :]
    hill = np.exp(-0.5 * away ** 2) / np.sqrt(centre[at] / 1000)[None, :]      # as much air in a high hill as in a low one
    out = istft(picture * hill, RATE, nperseg=grain, noverlap=grain * 3 // 4)[1][:len(hiss)]
    return np.pad(out, (0, len(hiss) - len(out))) * loud


def thread(rng, pitch, frays, loud):
    """A thread of wind that sings: a tone that is never quite steady. {frays}: over how many hertz it is spread."""
    n = len(pitch)
    sos = butter(2, frays, "lowpass", fs=RATE, output="sos")
    lead = RATE // 4
    wander = sosfilt(sos, rng.normal(0, 1, n + lead))[lead:] + 1j * sosfilt(sos, rng.normal(0, 1, n + lead))[lead:]
    wander /= np.sqrt(np.mean(np.abs(wander) ** 2))
    return np.real(wander * np.exp(2j * np.pi * np.cumsum(pitch) / RATE)) * loud


def unrest(rng, seconds, rate, depth):
    """Wind is never even: a slow wander around 1."""
    return np.maximum(0.15, 1 + depth * bow.smooth_noise(rng, seconds, rate))


def open_air(rng, track, wet=0.10, far=0.55):
    return bow.outdoors(rng, track, wet, far)


BRASS = bow.Body(61, 1700, 6800, 15, 34, 0.15, 0.12)       # the small catch
HOUSING = bow.Body(64, 210, 2400, 18, 9, 0.35, 0.2)        # what the catch is screwed to


def catch(rng, force=1.0):
    """Two small parts moving, one just after the other: a spring lets go, a plate meets its stop."""
    out = np.zeros(int(0.2 * RATE))
    put(out, bow.knock(BRASS, rng, 0.0011, 0.15, 0.12), 0.0, 0.5)
    put(out, bow.knock(BRASS, rng, 0.0009, 0.15, 0.12), 0.024, 0.8)
    put(out, bow.knock(HOUSING, rng, 0.0025, 0.05, 0.15), 0.024, 1.2)
    return out / np.max(np.abs(out)) * force


def rms(x):
    return np.sqrt(np.mean(x ** 2)) + 1e-12


# ---- Galeforce

def gust(rng):
    s = 1.7
    swell = curve(((0, 0), (0.035, 0.16), (0.07, 0.24), (0.15, 1.0), (0.24, 0.78), (0.38, 0.32), (0.55, 0.13), (0.72, 0.17), (0.95, 0.08), (1.3, 0.025), (1.7, 0)), s)
    colour = curve(((0, 520), (0.06, 900), (0.15, 1500), (0.26, 900), (0.45, 480), (0.72, 640), (1.1, 420), (1.7, 330)), s, True)
    wind = air(rng, s, colour, 0.85, swell) * unrest(rng, s, 13, 0.30)
    deep = air(rng, s, colour * 0.24, 0.55, swell ** 1.15) * unrest(rng, s, 9, 0.35)
    edge = air(rng, s, colour * 3.2, 0.7, swell ** 1.6)
    song = thread(rng, colour * 0.86, 26, swell ** 0.7) + 0.6 * thread(rng, colour * 1.29, 34, swell)
    track = wind + 0.75 * deep + 0.30 * edge + 0.40 * song * rms(wind) / rms(song)
    return open_air(rng, track, 0.10, 0.7)


# ---- Rocketbelt

def vent(rng, seconds, high, deep, loud):
    """The pressure that is left, let go all round: half a second after the key."""
    puff = curve(((0, 0), (0.022, 1), (0.07, 0.55), (0.18, 0.18), (seconds, 0)), seconds)
    colour = curve(((0, high), (0.05, high * 0.6), (seconds, high * 0.3)), seconds, True)
    out = air(rng, seconds, colour, 0.9, puff) + 0.7 * air(rng, seconds, np.full(int(seconds * RATE), float(deep)), 0.5, puff)
    return out / np.max(np.abs(out)) * loud


def turbine(rng):
    """The dash, and the vent as a track of its own: {(both together, the dash alone, the vent alone)}."""
    s = 2.0
    t = time(s)
    wheel = curve(((0, 0.10), (0.04, 0.22), (0.13, 0.72), (0.21, 1.0), (0.33, 1.02), (0.5, 0.80), (0.9, 0.47), (1.4, 0.26), (2.0, 0.15)), s)
    power = curve(((0, 0), (0.03, 0.08), (0.13, 0.75), (0.2, 1.0), (0.32, 0.95), (0.42, 0.45), (0.7, 0.21), (1.1, 0.10), (1.6, 0.035), (2.0, 0)), s)
    shaft = 2 * np.pi * np.cumsum(wheel * 128) / RATE
    worn = 1 + 0.16 * np.sin(shaft) + 0.08 * np.sin(2 * shaft + 1)      # one blade a little out of true: once a turn
    whine = np.zeros(len(t))
    for ratio, much in ((17, 1.0), (17.09, 0.5), (11, 0.55), (34, 0.16), (5, 0.5)):
        whine += much * np.sin(ratio * shaft + ratio)
    whine = whine * worn + 0.5 * thread(rng, wheel * 128 * 17, 40, 1.0)
    growl = sum(np.sin(n * shaft + n * n) / n ** 0.7 for n in range(1, 7))
    jet = air(rng, s, 260 + 900 * wheel, 0.9, power ** 1.5) + 0.55 * air(rng, s, 60 + 120 * wheel, 0.5, power ** 1.5)
    drawn = air(rng, s, 128 * 17 * wheel + 200, 0.35, power)
    track = 0.85 * jet / np.max(np.abs(jet)) + 0.36 * whine / np.max(np.abs(whine)) * power ** 0.9 + 0.30 * growl / np.max(np.abs(growl)) * power + 0.3 * drawn / np.max(np.abs(drawn))
    put(track, catch(rng), 0.0, 0.24)
    left = np.zeros(int(0.8 * RATE))
    put(left, vent(rng, 0.42, 1700, 170, 1.0), 0.0, 0.32)
    dash, left = open_air(rng, track, 0.08, 0.45), open_air(rng, left, 0.08, 0.45)
    both = dash.copy()
    put(both, left, 0.50)
    return both, dash, left


# ---- finishing and checking

LOUD = 0.17     # how loud their loudest eighth of a second is to an ear


def as_heard(track):
    """What an ear makes of it: much less of the deep and the very high (the usual A curve)."""
    spectrum = np.fft.rfft(track)
    f2 = np.maximum(np.fft.rfftfreq(len(track), 1 / RATE), 1.0) ** 2
    curve_a = 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2)) * 1.2589
    return np.fft.irfft(spectrum * curve_a, len(track))


def loudest(track, seconds=0.12):
    n = int(seconds * RATE)
    return np.sqrt(np.max(fftconvolve(as_heard(track) ** 2, np.ones(n) / n, mode="valid")))


def finish(track, gain):
    track = bow.high(track, 40)
    end = int(0.08 * RATE)
    track[-end:] *= np.linspace(1, 0, end) ** 2
    return np.tanh(track * gain * 0.9) / 0.9


def made():
    """{item: {name: the finished track}}. Both dashes are equally loud; the vent is as loud as it was when Sanchit heard it inside the turbine."""
    wind = gust(np.random.default_rng([sum(map(ord, "galeforce")), ord("A")]))         # the takes he heard: another seed, another take
    both, dash, left = turbine(np.random.default_rng([sum(map(ord, "rocketbelt")), ord("B")]))
    gain = LOUD / loudest(bow.high(both, 40))
    return {"galeforce": {"dash": finish(wind, LOUD / loudest(bow.high(wind, 40)))}, "rocketbelt": {"dash": finish(dash, gain), "vent": finish(left, gain)}}


def firework(name):
    """The game's own, to measure against; read from the game's files, never copied into ours."""
    assets = Path.home() / ".gradle/caches/neoformruntime/assets"
    code = json.load(open(assets / "indexes/17.json", encoding="utf-8"))["objects"][f"minecraft/sounds/{name}.ogg"]["hash"]
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(assets / "objects" / code[:2] / code), "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-"], capture_output=True, check=True)
    return np.frombuffer(raw.stdout, "<f4").astype(float)


def nature(track):
    """(how long it takes to get loud in ms, how much of its loudest is there after 10 ms, sharp clicks a second that stand far above what is around them)"""
    heard = as_heard(np.concatenate([np.zeros(RATE // 10), track]))
    fine = np.sqrt(np.maximum(fftconvolve(heard ** 2, np.ones(132) / 132, mode="same"), 0))      # 3 ms
    top = np.max(fine)
    begins, full = np.argmax(fine > 0.05 * top), np.argmax(fine > 0.8 * top)
    early = np.max(fine[begins:begins + int(0.010 * RATE)]) / top
    around = np.sqrt(np.maximum(fftconvolve(heard ** 2, np.ones(4410) / 4410, mode="same"), 0))   # 100 ms
    peaks = [i for i in range(132, len(fine) - 132, 66) if fine[i] > 2.6 * around[i] and fine[i] > 0.12 * top and fine[i] == np.max(fine[i - 132:i + 133][::1])]
    spiky = np.mean((fine > 2.6 * around) & (fine > 0.12 * top)) * len(fine) / RATE * 1000
    return (full - begins) / RATE * 1000, early, spiky


def report():
    def line(name, track):
        rise, early, spiky = nature(track)
        power = np.abs(np.fft.rfft(track)) ** 2
        pitch = np.fft.rfftfreq(len(track), 1 / RATE)
        parts = " / ".join(f"{power[(pitch >= a) & (pitch < b)].sum() / power.sum():.0%}" for a, b in ((0, 200), (200, 1000), (1000, 4000), (4000, 22050)))
        print(f"{name:32} loud after {rise:4.0f} ms; {early:4.0%} of its loudest in the first 10 ms; sharp spikes {spiky:5.1f} ms; {len(track) / RATE:.2f} s; "
              f"peak {np.max(np.abs(track)):.2f}; below 200 Hz / 1k / 4k / above {parts}")
    line("(firework launch)", firework("fireworks/launch1"))
    line("(firework blast)", firework("fireworks/blast1"))
    for item, sounds in made().items():
        for name, track in sounds.items():
            line(f"{item} {name}", track)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path)
    parser.add_argument("--report", action="store_true")
    parser.add_argument("--picture", type=Path)
    args = parser.parse_args()
    if args.report:
        report()
    if args.picture:
        bow.picture(args.picture, [("firework launch", firework("fireworks/launch1")), ("firework blast", firework("fireworks/blast1"))]
                    + [(f"{item} {name}", track) for item, sounds in made().items() for name, track in sounds.items()])
    if args.listen:
        args.listen.mkdir(parents=True, exist_ok=True)
        for item, sounds in made().items():
            for name, track in sounds.items():
                base.write(track, args.listen / f"{item}-{name}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
