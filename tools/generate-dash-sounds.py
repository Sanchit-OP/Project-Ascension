"""The two dashes, Galeforce's and Rocketbelt's: three versions of each for Sanchit to pick from (docs/progression/combat-spectacle.md, section 12). Made here from
nothing: noise, sine waves and the small struck bodies of the yew bow.

    python tools/generate-dash-sounds.py --listen D                 one .mp3 for each version in D
    python tools/generate-dash-sounds.py --report                   how sharp each one starts and how much it crackles, against the game's two firework sounds
    python tools/generate-dash-sounds.py --picture P                what they look like (time across, pitch up)

Who they are, which is where the sounds come from:

  Galeforce is a storm somebody caught and strung into a bow. It is not angry, it is restless: it has waited to run, and when the hand opens it runs, and the
  archer goes with it. It is all air and cord. Nothing in it can burn or break, so nothing in it may bang.
      A  the gust          the storm itself: a broad rush that swells up from behind, passes over and leaves an eddy turning in the grass
      B  the cut           its edge: a thin fast line of air that sings past the ears and falls away behind
      C  the storm string  the bow answers: wind drives the cord up through its own notes, as it does a wind harp, and it hums on after the wind has gone

  Rocketbelt is an old machine by somebody who made few and made them well. It is worn on the hip, it does one thing, and it does it the same way every time:
  a catch, pressure, thrust, shut. It is proud of being on time. It pushes; it never goes off.
      A  pressed gas       the catch snaps open, gas leans on you and the valve closes on it; the brass ticks as it cools
      B  the turbine       a small wheel spools up faster than you can follow, carries you, and takes its time to run down
      C  three valves      three pipes open one after the other, each a note higher, and shut in the same order

A dash is a quarter of a second, and half a second after the key Rocketbelt lets go of what pressure is left: that is the moment that hurts whoever stands near, and
it had no sound until now. Here it is the soft breath at 0.5 s.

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
TICK = bow.Body(63, 2900, 8200, 5, 120, 0.3, 0.12)         # cooling metal
HOUSING = bow.Body(64, 210, 2400, 18, 9, 0.35, 0.2)        # what the catch is screwed to


def catch(rng, force=1.0):
    """Two small parts moving, one just after the other: a spring lets go, a plate meets its stop."""
    out = np.zeros(int(0.2 * RATE))
    put(out, bow.knock(BRASS, rng, 0.0011, 0.15, 0.12), 0.0, 0.5)
    put(out, bow.knock(BRASS, rng, 0.0009, 0.15, 0.12), 0.024, 0.8)
    put(out, bow.knock(HOUSING, rng, 0.0025, 0.05, 0.15), 0.024, 1.2)
    return out / np.max(np.abs(out)) * force


def cooling(rng, track, moments, loud):
    for at in moments:
        tick = bow.knock(TICK, rng, 0.0007, 0.0, 0.12)
        put(track, tick / np.max(np.abs(tick)), at, loud * rng.uniform(0.6, 1.0))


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


def cut(rng):
    s = 1.45
    # drawn in, then past: the pitch climbs while it comes and falls as it leaves, which is what tells the ear that something went by
    line = curve(((0, 1600), (0.05, 1950), (0.115, 2350), (0.15, 2150), (0.21, 1580), (0.34, 1300), (0.7, 1130), (1.45, 980)), s, True)
    line *= 1 + 0.006 * np.sin(2 * np.pi * 5.3 * time(s)) * curve(((0, 0), (0.3, 0), (0.6, 1), (1.45, 1)), s)
    near = curve(((0, 0), (0.03, 0.12), (0.06, 0.30), (0.12, 1.0), (0.17, 0.72), (0.26, 0.26), (0.42, 0.07), (0.8, 0.02), (1.45, 0)), s)
    tail = curve(((0, 0), (0.09, 0.05), (0.15, 0.55), (0.23, 1.0), (0.4, 0.60), (0.75, 0.26), (1.1, 0.08), (1.45, 0)), s)
    blade = air(rng, s, line, 0.20, near)
    sheath = air(rng, s, line * 1.9, 0.6, near ** 1.2)
    body = air(rng, s, line * 0.30, 0.6, near)
    # frayed enough to be wind: a clean tone that slides like this is a toy whistle
    song = thread(rng, line, 38, tail) + 0.45 * thread(rng, line * 1.335, 50, tail ** 1.4) + 0.2 * thread(rng, line * 2.01, 90, near)
    top = np.max(np.abs(blade))
    track = blade + 0.55 * sheath + 0.55 * body + 0.36 * song * top / np.max(np.abs(song))
    return open_air(rng, track, 0.12, 0.7)


def storm_string(rng):
    s = 2.1
    t = time(s)
    speed = curve(((0, 0.10), (0.05, 0.35), (0.14, 1.0), (0.24, 0.92), (0.4, 0.60), (0.7, 0.36), (1.2, 0.18), (2.1, 0.05)), s)
    lifts = curve(((0, 0), (0.05, 0.25), (0.14, 1.0), (0.26, 0.85), (0.45, 0.42), (0.8, 0.17), (1.3, 0.05), (1.9, 0), (2.1, 0)), s)
    note = 110.0
    top = 1 + 11 * speed        # the wind picks out one of the cord's own notes, a higher one the faster it blows
    song = np.zeros(len(t))
    fades = np.exp(t / 0.30)
    for n in (1, 2, 3, 4, 5, 6, 8, 9, 10, 12):      # without the ones that sit between our notes
        driven = np.exp(-((n - top) / 1.7) ** 2) * lifts
        rung = np.maximum.accumulate(driven * fades) / fades      # quick to answer, and it rings on after the wind has left it
        beat = 1 + 0.22 * bow.smooth_noise(rng, s, 7)
        for off, much in ((1.0, 1.0), (1.0017, 0.8), (0.9985, 0.6)):
            song += rung * beat * much * np.sin(2 * np.pi * note * n * off * t + rng.uniform(0, 6.28)) * n ** -0.25
    cord = bow.string(rng, 0.9, 110, 0.02, 5.5, 1.35, 18)
    colour = curve(((0, 600), (0.14, 1300), (0.3, 800), (0.6, 480), (2.1, 380)), s, True)
    wind = air(rng, s, colour, 0.8, curve(((0, 0), (0.05, 0.2), (0.14, 1), (0.25, 0.7), (0.42, 0.25), (0.8, 0.07), (2.1, 0)), s)) * unrest(rng, s, 12, 0.3)
    track = song / np.max(np.abs(song)) + 0.75 * wind / np.max(np.abs(wind))
    soft = np.minimum(1, time(0.9) / 0.012)
    put(track, cord / np.max(np.abs(cord)) * soft, 0.03, 0.30)
    return open_air(rng, track, 0.14, 0.9)


# ---- Rocketbelt

def vent(rng, seconds, high, deep, loud):
    """The pressure that is left, let go all round: half a second after the key."""
    puff = curve(((0, 0), (0.022, 1), (0.07, 0.55), (0.18, 0.18), (seconds, 0)), seconds)
    colour = curve(((0, high), (0.05, high * 0.6), (seconds, high * 0.3)), seconds, True)
    out = air(rng, seconds, colour, 0.9, puff) + 0.7 * air(rng, seconds, np.full(int(seconds * RATE), float(deep)), 0.5, puff)
    return out / np.max(np.abs(out)) * loud


def pressed_gas(rng):
    s = 1.7
    track = np.zeros(int(s * RATE))
    lean = curve(((0, 0), (0.02, 0.02), (0.05, 0.25), (0.10, 1.0), (0.25, 0.9), (0.33, 0.42), (0.42, 0.13), (0.49, 0), (1.7, 0)), s)
    colour = curve(((0, 3600), (0.03, 3000), (0.10, 1150), (0.25, 1000), (0.33, 1900), (0.42, 4300), (0.5, 5200), (1.7, 5200)), s, True)
    gas = air(rng, s, colour, 0.95, lean, 512)
    push = air(rng, s, np.full(len(track), 150.0), 0.55, lean ** 1.2) + 0.8 * air(rng, s, np.full(len(track), 380.0), 0.4, lean)
    pipe = thread(rng, curve(((0, 205), (0.1, 232), (0.26, 236), (0.45, 300), (1.7, 300)), s, True), 9, lean)      # the nozzle has a note of its own
    pipe = pipe + 0.5 * thread(rng, np.full(len(track), 466.0), 14, lean)
    track += gas / np.max(np.abs(gas)) + 0.75 * push / np.max(np.abs(push)) + 0.34 * pipe / np.max(np.abs(pipe))
    put(track, catch(rng), 0.0, 0.30)
    put(track, catch(rng)[:int(0.09 * RATE)] * np.linspace(1, 0, int(0.09 * RATE)), 0.452, 0.16)
    put(track, vent(rng, 0.42, 2400, 190, 1.0), 0.50, 0.42)
    cooling(rng, track, (0.93, 1.13, 1.43), 0.055)
    return open_air(rng, track, 0.08, 0.45)


def turbine(rng):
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
    put(track, vent(rng, 0.42, 1700, 170, 1.0), 0.50, 0.32)
    return open_air(rng, track, 0.08, 0.45)


def three_valves(rng):
    s = 1.7
    track = np.zeros(int(s * RATE))
    for opens, shuts, note in ((0.012, 0.34, 146.8), (0.092, 0.40, 196.0), (0.172, 0.46, 246.9)):
        held = curve(((0, 0), (opens, 0), (opens + 0.03, 1.0), (opens + 0.09, 0.8), (shuts - 0.03, 0.62), (shuts + 0.05, 0), (s, 0)), s)
        pitch = note * (1 - 0.10 * np.exp(-np.maximum(time(s) - opens, 0) * 55)) * (1 + 0.05 * np.clip((time(s) - shuts + 0.02) / 0.06, 0, 1))
        turn = 2 * np.pi * np.cumsum(pitch) / RATE
        pipe = (np.sin(turn) + 0.42 * np.sin(2 * turn + 0.4) + 0.34 * np.sin(3 * turn + 1.1) + 0.13 * np.sin(4 * turn) + 0.10 * np.sin(5 * turn + 2)) * unrest(rng, s, 30, 0.10)
        breath = air(rng, s, np.full(len(track), note * 7.0), 0.8, held ** 1.1, 512)
        deep = air(rng, s, np.full(len(track), note * 0.75), 0.4, held)
        track += 0.50 * pipe / 1.6 * held + 0.55 * breath / np.max(np.abs(breath)) + 0.35 * deep / np.max(np.abs(deep))
        put(track, catch(rng)[int(0.02 * RATE):], max(0.0, opens - 0.012), 0.17)
        put(track, catch(rng)[int(0.02 * RATE):], shuts + 0.02, 0.13)
    put(track, vent(rng, 0.45, 1500, 196, 1.0), 0.53, 0.42)
    ring = base.chime(1480.0, 0.9, 7.0, 0.5) * np.minimum(1, time(0.9) / 0.006)
    put(track, ring / np.max(np.abs(ring)), 0.50, 0.05)
    cooling(rng, track, (1.08, 1.31), 0.04)
    return open_air(rng, track, 0.08, 0.45)


VERSIONS = {
    "galeforce": {"A": ("the gust", gust), "B": ("the cut", cut), "C": ("the storm string", storm_string)},
    "rocketbelt": {"A": ("pressed gas", pressed_gas), "B": ("the turbine", turbine), "C": ("three valves", three_valves)},
}


# ---- finishing and checking

def as_heard(track):
    """What an ear makes of it: much less of the deep and the very high (the usual A curve)."""
    spectrum = np.fft.rfft(track)
    f2 = np.maximum(np.fft.rfftfreq(len(track), 1 / RATE), 1.0) ** 2
    curve_a = 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2)) * 1.2589
    return np.fft.irfft(spectrum * curve_a, len(track))


def loudest(track, seconds=0.12):
    n = int(seconds * RATE)
    return np.sqrt(np.max(fftconvolve(as_heard(track) ** 2, np.ones(n) / n, mode="valid")))


def made(item, letter):
    rng = np.random.default_rng([sum(map(ord, item)), ord(letter)])
    track = bow.high(VERSIONS[item][letter][1](rng), 40)
    end = int(0.08 * RATE)
    track[-end:] *= np.linspace(1, 0, end) ** 2
    track *= 0.17 / loudest(track)          # all of them equally loud, so that the pick is about the sound
    return np.tanh(track * 0.9) / 0.9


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
    print("loudest 120 ms as heard: launch as Galeforce played it %.3f, blast as Rocketbelt played it %.3f, ours %.3f" % (
        0.72 * loudest(firework("fireworks/launch1")), 0.81 * loudest(firework("fireworks/blast1")), loudest(made("galeforce", "A"))))
    line("(firework launch)", firework("fireworks/launch1"))
    line("(firework blast)", firework("fireworks/blast1"))
    for item, letters in VERSIONS.items():
        for letter, (words, _) in letters.items():
            line(f"{item} {letter}, {words}", made(item, letter))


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
                    + [(f"{item} {letter}", made(item, letter)) for item in VERSIONS for letter in VERSIONS[item]])
    if args.listen:
        args.listen.mkdir(parents=True, exist_ok=True)
        for item, letters in VERSIONS.items():
            for letter, (words, _) in letters.items():
                base.write(made(item, letter), args.listen / f"{item}-{letter}-{words.replace(' ', '-')}.mp3", "-c:a", "libmp3lame", "-b:a", "192k")


if __name__ == "__main__":
    main()
