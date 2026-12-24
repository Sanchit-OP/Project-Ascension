"""Heartwood of Pallas, the sounds of its wood and string (docs/progression/combat-spectacle.md, section 12): a war bow of old dry yew, close by. Made here from
nothing.

    python tools/generate-combat-sounds.py              writes these into the game, with every other combat sound
    python tools/generate-bow-sounds.py --listen D      one whole shot, and each part, as .mp3 files in D
    python tools/generate-bow-sounds.py --listen D --picture P    also draw what the shot looks like (time across, pitch up) to P

The first Heartwood sounds were the same small click repeated at an even pace, and Sanchit heard at once that it was not a bow. Bent wood does not click
evenly. It sticks, the strain builds, and it slips: the longer it held, the harder it lets go. So here the strain is worked out first and the sound follows:

 - {slips} pulls on a surface that holds until it cannot. Gaps and loudness come out of that together, with the pauses of an unsteady hand.
 - {fibres} breaks single fibres, thousands of small ones for each loud one, and more of them the further the bow is bent.
 - {Body} is what those knocks are heard through: the ringing of one piece of wood (or cord), tightening as it is bent.
 - {string} is a heavy cord stopped dead at the end of its travel, sharp for a moment and falling back to its own pitch.

Sanchit picked this one on 2026-12-24 out of three. The other two, a living limb and a cord of sinew, are in this file's history (commit 407e7dc). The thorn, the
burst and the miss are in generate-combat-sounds.py.

Needs numpy, scipy and ffmpeg.
"""

import argparse
import importlib.util
from pathlib import Path

import numpy as np
from scipy.signal import fftconvolve, stft

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("combat_sounds", HERE / "generate-combat-sounds.py")
base = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(base)
RATE, time, noise, band, low, put = base.RATE, base.time, base.noise, base.band, base.low, base.put

DRAW = 1.75     # seconds until the Hunt is ready: HeartwoodOfPallasEffects.CHARGE_THRESHOLD_TICKS
HOLD = 3.0      # seconds in one turn of the held bow


def high(signal, cut):
    return signal - low(signal, cut)


def smooth_noise(rng, seconds, rate):
    """A slow wander between about -1 and 1 that changes its mind {rate} times a second."""
    points = rng.normal(0, 0.6, int(seconds * rate) + 4)
    t = time(seconds) * rate + 1
    i = t.astype(int)
    f = t - i
    f = f * f * (3 - 2 * f)
    return points[i] * (1 - f) + points[i + 1] * f


# ---- what is struck

class Body:
    """A piece of wood or cord as the ear knows it: many short rings, the high ones dying first. {seed} makes it the same piece every time."""

    def __init__(self, seed, lowest, highest, count, q, tilt, seconds=0.35):
        rng = np.random.default_rng(seed)
        spread = np.linspace(0, 1, count) ** 0.9
        self.pitch = lowest * (highest / lowest) ** spread * rng.uniform(0.93, 1.07, count)
        self.fade = np.pi * self.pitch / (q * rng.uniform(0.6, 1.5, count)) + 9
        self.gain = (self.pitch / lowest) ** -tilt * 10 ** (rng.normal(0, 4.5, count) / 20)
        self.phase = rng.uniform(0, 2 * np.pi, count)
        self.seconds = seconds

    def ring(self, tight=1.0):
        t = time(self.seconds)[:, None]
        out = (self.gain * np.exp(-t * self.fade) * np.sin(2 * np.pi * self.pitch * tight * t + self.phase)).sum(axis=1)
        out *= np.minimum(1, time(self.seconds) / 0.0002)
        return out / np.sqrt((out ** 2).sum())

    def heard(self, knocks, strain=None):
        """The knocks through this body. With {strain} (0 to 1 along the track) its pitches climb a little, as wood under load does."""
        if strain is None:
            return fftconvolve(knocks, self.ring())[:len(knocks)]
        out = np.zeros(len(knocks))
        steps = 5
        for i in range(steps):
            share = np.clip(1 - np.abs(strain * (steps - 1) - i), 0, 1)
            out += fftconvolve(knocks * share, self.ring(1 + 0.16 * i / (steps - 1)))[:len(knocks)]
        return out


# ---- what strikes it

def slips(rng, pull, grip, wander=0.3, uneven=0.12, keep=0.3, snag=0.02):
    """Knocks of a surface that sticks and slips while it is dragged. {pull}: how fast the strain grows at each sample (nothing, or less, is a rest);
    {grip}: how much it takes before it lets go, a number or one for each sample. A slip is as loud as the strain it sets free. {uneven}: how much one
    slip differs from the next; small, and the slips run together into a groan with a pitch; large, and they are single cracks."""
    seconds = len(pull) / RATE
    grown = np.concatenate([[0], np.cumsum(np.maximum(pull, 0)) / RATE])
    grip = np.broadcast_to(grip, pull.shape)
    out = np.zeros(len(pull))
    mood, at, level = 0.0, 0, 0.0
    while at < len(pull) - 1:
        mood = 0.93 * mood + rng.normal(0, wander * 0.37)
        hold = grip[at] * np.exp(mood) * np.exp(rng.normal(0, uneven))
        if rng.random() < snag:
            hold *= rng.uniform(2.5, 5.0)
        next_at = int(np.searchsorted(grown, grown[at] + max(hold - level, 0)))
        next_at = max(next_at, at + int(0.0011 * RATE))
        if next_at >= len(pull) or seconds <= 0:
            break
        free = hold * rng.uniform(1 - keep, 1.0)
        level = hold - free
        speed = pull[next_at] if pull[next_at] > 0 else 0
        out[next_at] += free ** 1.25 * min(1.0, speed / 6 + 0.35) * rng.choice((1, 1, 1, -1))
        at = next_at
    return out


def soft(knocks, width, rough, rng):
    """A knock is not a needle: it lasts {width} seconds, with a little grit in it."""
    n = max(3, int(width * RATE))
    shape = np.hanning(n + 2)[1:-1]
    shape /= np.sqrt((shape ** 2).sum())
    grit_time = time(0.004)
    grit = rng.normal(0, 1, len(grit_time)) * np.exp(-grit_time * 900)
    grit /= np.sqrt((grit ** 2).sum())
    full = np.zeros(len(grit) + n)
    full[:n] += shape
    full[:len(grit)] += rough * grit
    return fftconvolve(knocks, full)[:len(knocks)]


def fibres(rng, strain, most, heaviest=30.0, power=1.7):
    """Single fibres giving way: many tiny, few loud (as breaking wood is measured to do), and in runs, because one breaks the next."""
    seconds = len(strain) / RATE
    out = np.zeros(len(strain))
    for _ in range(rng.poisson(most * seconds)):
        at = rng.uniform(0, seconds)
        if rng.random() > strain[int(at * RATE)] ** 2.5:
            continue
        size = min(heaviest, rng.pareto(power) + 1)
        for _ in range(1 + rng.poisson(0.5 + 0.12 * size)):
            i = int(at * RATE)
            if i < len(out):
                out[i] += size * rng.choice((-1, 1)) * rng.uniform(0.4, 1.0)
            at += rng.exponential(0.007)
            size *= rng.uniform(0.35, 0.9)
    return out


def bending():
    """How far the bow is bent (0 to 1) and how fast the hand moves, over the draw: quick at first, then against more and more weight."""
    t = time(DRAW) / DRAW
    bent = np.clip(1.32 * t - 0.32 * t ** 3, 0, 1) ** 1.08
    speed = np.gradient(bent) * RATE * DRAW
    speed *= np.minimum(1, t / 0.05) * np.clip((1 - t) / 0.06, 0, 1) ** 0.6
    return bent, speed


def outdoors(rng, track, wet=0.16, far=0.30):
    """Open air with ground underfoot: one early bounce off the earth, then a little scattered from trees."""
    out = track.copy()
    ground = low(track, 2600)
    late = int(0.0043 * RATE)
    out[late:] += 0.28 * ground[:-late]
    t = time(far)
    tail = rng.normal(0, 1, len(t)) * np.exp(-t * 6.9 / far) * (rng.random(len(t)) < 0.05 + 0.5 * t / far) * np.minimum(1, t / 0.012)
    tail = band(tail, 220, 3400)
    tail /= np.sqrt((tail ** 2).sum())
    out += wet * fftconvolve(track, tail)[:len(track)]
    return out


def level_to(track, loud):
    """To one loudness in its louder parts, so that directions and layers can be weighed against one another by one number."""
    window = int(0.05 * RATE)
    energy = np.sqrt(fftconvolve(track ** 2, np.ones(window) / window, mode="same").clip(0))
    top = np.percentile(energy, 92)
    return track * loud / max(top, 1e-9)


def warm(track, drive):
    """A little of the crowding a loud thing makes in the ear, and what lets a small speaker play a deep sound."""
    peak = np.max(np.abs(track))
    return np.tanh(track / peak * drive) / np.tanh(drive) * peak


# ---- the shot

def string(rng, seconds, pitch, stretch, fade, bright, partials=42, buzz=0.0):
    """A heavy cord that was moving fast and is stopped: all its rings start together, {stretch} sharp, and it falls back to its own pitch."""
    t = time(seconds)
    glide = pitch * (1 + stretch * np.exp(-t * 26) + 0.25 * stretch * np.exp(-t * 6))
    turn = 2 * np.pi * np.cumsum(glide) / RATE
    out = np.zeros(len(t))
    for n in range(1, partials + 1):
        if pitch * n > 9000:
            break
        off = np.sqrt(1 + 0.00045 * n * n)
        gain = (1.0 if n % 2 else 0.55) * n ** -bright * rng.uniform(0.6, 1.3)
        out += gain * np.cos(turn * n * off + rng.normal(0, 0.35)) * np.exp(-t * fade * (1 + 0.10 * n ** 1.35))
    if buzz:    # the cord beating against the limb while it still swings wide
        gate = np.maximum(0, np.sin(turn)) ** 8 * np.exp(-t * fade * 2.2)
        out += buzz * band(noise(rng, seconds), 700, 4200) * gate
    return out * np.minimum(1, t / 0.0004)


def air(rng, seconds, start, end, peak_at, fade, flutter=0.0, rate=64):
    """Air torn by something passing: noise whose pitch falls as it goes, with the shake of a shaft still bending."""
    t = time(seconds)
    n = noise(rng, seconds)
    out = np.zeros(len(t))
    steps = 10
    where = np.clip(t / seconds, 0, 1) * (steps - 1)
    for i in range(steps):
        centre = start * (end / start) ** (i / (steps - 1))
        out += band(n, centre * 0.62, min(centre * 1.6, 16000)) * np.clip(1 - np.abs(where - i), 0, 1)
    envelope = np.where(t < peak_at, (t / peak_at) ** 2, np.exp(-(t - peak_at) * fade))
    return out * envelope * (1 + flutter * np.sin(2 * np.pi * rate * t) * np.exp(-t * 9))


def thud(rng, seconds, pitch, drop, fade):
    """Weight stopping: a low push that sags in pitch, no longer than it takes."""
    t = time(seconds)
    turn = 2 * np.pi * np.cumsum(pitch * (1 + drop * np.exp(-t * 45))) / RATE
    return np.sin(turn) * np.exp(-t * fade) * np.minimum(1, t / 0.0015)


def knock(body, rng, width, rough, seconds=0.4, force=1.0):
    hit = np.zeros(int(seconds * RATE))
    hit[2] = force
    return body.heard(soft(hit, width, rough, rng))


# ---- the bow

# seed, lowest and highest pitch, how many, how long they ring, how much the high ones fall off
YEW_LIMB = Body(11, 330, 7200, 32, 15, 0.05)
YEW_BELLY = Body(12, 170, 3800, 26, 13, 0.25)
YEW_CORD = Body(13, 850, 7800, 26, 9, 0.15, 0.12)
FLESH = Body(41, 110, 1900, 22, 5, 0.45)
SHAFT = Body(42, 310, 4800, 18, 16, 0.4)


def phrases(rng, speed, rate, rest):
    """The same pull by a hand that gains, stops and gains again. {rest}: how much of the time nothing gives (0 to 1). Each phrase starts quickly and tires."""
    seconds = len(speed) / RATE
    wander = smooth_noise(rng, seconds, rate)
    wander = wander - np.quantile(wander, rest)
    return speed * np.where(wander > 0, 0.45 + 1.3 * np.minimum(wander, 0.8), 0)


def yew_draw(rng):
    bent, speed = bending()
    track = np.zeros(len(bent))
    # The shaft sliding over the hand: the plainest sign that a bow is being drawn.
    slide = band(noise(rng, DRAW), 1500, 6500) * np.abs(smooth_noise(rng, DRAW, 70)) ** 1.5 * speed ** 1.6
    limb = soft(slips(rng, phrases(rng, speed, 3.4, 0.30) * (22 + 26 * bent), 1.0, 0.48, 0.17), 0.00022, 0.6, rng)
    belly = soft(slips(rng, phrases(rng, speed, 2.6, 0.35) * (7 + 10 * bent), 1.0, 0.5, 0.35, snag=0.06), 0.0006, 0.4, rng)
    cord = soft(slips(rng, phrases(rng, speed, 5, 0.35) * (70 + 90 * bent), 1.0, 0.35, 0.16), 0.0001, 0.8, rng)
    split = soft(fibres(rng, bent, 60), 0.0001, 0.6, rng)
    track += level_to(slide, 0.022)
    track += level_to(YEW_LIMB.heard(limb, bent), 0.17) * (0.3 + 0.7 * bent)
    track += level_to(YEW_BELLY.heard(belly, bent), 0.12) * (0.2 + 0.8 * bent)
    track += level_to(YEW_CORD.heard(cord, bent), 0.035) * (0.3 + 0.7 * bent)
    track += level_to(YEW_LIMB.heard(split, bent), 0.05)
    put(track, knock(YEW_CORD, rng, 0.0002, 0.6, 0.15), 0.012, 0.5)          # the nock pressed on to the string
    put(track, knock(YEW_LIMB, rng, 0.0004, 0.4, 0.2), 0.031, 0.35)
    return outdoors(rng, track, 0.10)


def yew_loose(rng):
    track = np.zeros(int(1.0 * RATE))
    put(track, knock(YEW_CORD, rng, 0.00015, 0.8, 0.1), 0.0, 0.5)             # it leaves the fingers
    put(track, air(rng, 0.03, 900, 3200, 0.018, 260), 0.001, 0.9)             # the cord coming forward
    stop = 0.017
    put(track, knock(YEW_LIMB, rng, 0.00025, 0.9), stop, 5.2)                 # and stopping
    put(track, knock(YEW_BELLY, rng, 0.0006, 0.5), stop, 5.0)
    put(track, thud(rng, 0.25, 92, 1.4, 30), stop, 0.75)
    put(track, string(rng, 0.6, 118, 0.34, 11, 0.45, buzz=1.4), stop, 0.22)
    put(track, band(noise(rng, 0.03), 900, 7000) * np.exp(-time(0.03) * 170), stop, 1.9)
    put(track, air(rng, 0.42, 3000, 750, 0.035, 11, 0.55), stop + 0.004, 0.42)
    put(track, knock(YEW_LIMB, rng, 0.0005, 0.4), stop + 0.055, 0.45)         # the limbs shaking out
    put(track, knock(YEW_BELLY, rng, 0.001, 0.3), stop + 0.098, 0.40)
    return outdoors(rng, warm(track, 1.7), 0.22, 0.42)


def yew_hold(rng):
    """The bow at full draw. Nothing moves far any more: a slip here and there, single fibres, and the small shake of an arm under weight."""
    strain = np.full(int(HOLD * RATE), 0.93)
    shake = np.maximum(0, smooth_noise(rng, HOLD, 7) - 0.12) * np.maximum(0, smooth_noise(rng, HOLD, 1.7) + 0.25)
    slow = soft(slips(rng, shake * 13, 0.9, 0.5, 0.3, snag=0.06), 0.0004, 0.35, rng)
    fine = soft(slips(rng, np.maximum(0, smooth_noise(rng, HOLD, 9)) * 13 * 2.2, 1.0, 0.4, 0.25), 0.0001, 0.8, rng)
    split = soft(fibres(rng, strain * 0.8, 22, 24), 0.00015, 0.5, rng)
    track = level_to(YEW_LIMB.heard(slow), 0.11) + level_to(YEW_CORD.heard(fine), 0.030) + level_to(YEW_LIMB.heard(split), 0.035)
    track = outdoors(rng, track)
    over = int(0.12 * RATE)                                                   # its end runs into its start
    ramp = np.sqrt(np.linspace(0, 1, over))
    track[:over] = track[:over] * ramp + track[-over:] * ramp[::-1]
    return track[:-over]


def yew_flight(rng):
    """The shot going by."""
    return air(rng, 0.5, 2300, 900, 0.5 * 0.42, 9, 0.35, 41)


def yew_hit(rng):
    """The bolt going home: wood stopped by something soft and heavy."""
    track = np.zeros(int(0.6 * RATE))
    put(track, knock(FLESH, rng, 0.0009, 0.8), 0.0, 5.5)
    put(track, knock(SHAFT, rng, 0.0003, 0.6), 0.0008, 2.6)
    put(track, thud(rng, 0.25, 84, 1.4, 28), 0.0, 0.7)
    put(track, low(noise(rng, 0.09), 1500) * np.exp(-time(0.09) * 60), 0.0, 0.9)
    t = time(0.3)                                                             # the shaft goes on shaking in it
    put(track, np.sin(2 * np.pi * 47 * t) * band(noise(rng, 0.3), 260, 1200) * np.exp(-t * 15), 0.006, 0.5)
    return outdoors(rng, warm(track, 1.8), 0.18, 0.35)


# name: (maker, how many versions, how far it is heard in blocks, peak)
YEW = {
    "draw": (yew_draw, 2, 16, 0.62),
    "hold": (yew_hold, 1, 16, 0.30),
    "loose": (yew_loose, 2, 32, 0.95),
    "flight": (yew_flight, 1, 48, 0.22),
    "hit": (yew_hit, 1, 48, 0.85),
}


def made(name, maker, version, peak):
    rng = np.random.default_rng([sum(map(ord, "A-yew" + name)), version])     # the name it had when it was picked: another name, another take
    track = high(maker(rng), 28)
    if name != "hold":
        end = int(0.03 * RATE)
        track[-end:] *= np.linspace(1, 0, end)
    return track * peak / np.max(np.abs(track))


def part(name, version=1):
    maker, _, _, peak = YEW[name]
    return made(name, maker, version, peak)


def whole(burst):
    """Draw, a moment held, loose, flight, hit and the burst, as one shot in the game would run."""
    track = np.zeros(int(5.6 * RATE))
    put(track, part("draw"), 0.25)
    held = part("hold")[:int(0.95 * RATE)]
    held = held * np.minimum(1, time(0.95) / 0.12) * np.minimum(1, (0.95 - time(0.95)) / 0.02)
    put(track, held, 0.25 + DRAW - 0.1)
    loose = 0.25 + DRAW + 0.85
    put(track, part("loose"), loose)
    put(track, part("flight"), loose + 0.05)
    put(track, part("hit"), loose + 0.62)
    put(track, burst, loose + 0.66, 0.62)
    return np.clip(track, -1, 1)


def picture(path, tracks):
    """Time across, pitch up (on the ear's scale), brighter where louder: to see at least what nobody has heard."""
    from PIL import Image, ImageDraw
    height, width, rows = 220, 1500, []
    for name, track in tracks:
        f, _, z = stft(track, RATE, nperseg=1024, noverlap=896, boundary=None)
        db = 20 * np.log10(np.abs(z) + 1e-7)
        pitch = np.geomspace(45, 15000, height)[::-1]
        rows_at = np.clip(np.searchsorted(f, pitch), 0, len(f) - 1)
        columns = np.minimum((np.arange(width) * RATE / 128 / 340).astype(int), db.shape[1])
        padded = np.concatenate([db, np.full((db.shape[0], 1), -140.0)], axis=1)
        value = np.clip((padded[rows_at][:, columns] + 95) / 75, 0, 1)
        image = np.stack([value ** 0.8, value ** 1.6, np.clip(value * 1.6, 0, 1) * (1 - value) + value ** 4], axis=-1)
        tile = Image.fromarray((image * 255).astype(np.uint8))
        draw = ImageDraw.Draw(tile)
        draw.text((6, 4), name, fill="white")
        for mark in (100, 1000, 5000):
            draw.text((width - 40, int(np.argmin(np.abs(pitch - mark))) - 6), str(mark), fill="white")
        rows.append(tile)
    sheet = Image.new("RGB", (width, (height + 4) * len(rows)))
    for i, tile in enumerate(rows):
        sheet.paste(tile, (0, i * (height + 4)))
    sheet.save(path)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--listen", type=Path, required=True)
    parser.add_argument("--picture", type=Path)
    args = parser.parse_args()
    args.listen.mkdir(parents=True, exist_ok=True)
    mp3 = ("-c:a", "libmp3lame", "-b:a", "192k")
    maker, _, _, peak = base.HEARTWOOD["burst"]
    shot = whole(base.made("burst", maker, 1, peak))
    base.describe("whole", shot)
    base.write(shot, args.listen / "1-whole-shot.mp3", *mp3)
    for i, (name, (_, versions, _, _)) in enumerate(YEW.items(), 2):
        takes = [part(name, version) for version in range(1, versions + 1)]
        base.describe(name, takes[0])
        gap = np.zeros(int(0.5 * RATE))
        base.write(np.concatenate([np.concatenate([take, gap]) for take in takes]), args.listen / f"{i}-{name}.mp3", *mp3)
    if args.picture:
        picture(args.picture, [("whole", shot)])


if __name__ == "__main__":
    main()
