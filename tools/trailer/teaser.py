#!/usr/bin/env python3
"""The teaser (cut 4, plans/trailer/treatment-v2.md): the 2026-12-15 shader takes cut to the same song as cut 3.

  python tools/trailer/teaser.py              # shots, three titles, the Resolve timeline and a 1080p preview
  python tools/trailer/teaser.py --no-preview
  python tools/trailer/teaser.py --thumb TAKE SECONDS OUT.jpg [--sub TEXT]   # a YouTube thumbnail from a take's frame

Show, don't list: three lines of text, every world met as a planet from space, crash zooms joined on a white flash.
Built on resolve_timeline.py's pieces (the song, its bars, the name card, the titles, the FCPXML and the preview), with
its own shot list, grades for the shader footage, and two more effects: speed (a take played faster or slower),
whiteout (the shot ends in white, for a crash zoom's join) lift (the picture raised above the bottom bar)
stab (vid.stab, two passes, for the follow camera's wobble) and focus (a crop-in on a point). Writes build/trailer/teaser/ (shots/, titles/, teaser.fcpxml)
and build/trailer/trailer-teaser.mp4.

In-points were picked from timestamped contact sheets of each take (2026-12-15). No game audio: the song only.
"""
import argparse
import hashlib
import json
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import resolve_timeline as rt  # noqa: E402
from assemble import GRADES, VIGNETTE  # noqa: E402
from common import FPS, H, OUT, W, run, tool  # noqa: E402

RES = os.path.join(OUT, 'teaser')
rt.RES = RES  # titles() and name-card rendering write under RES
bar, s, fr, at = rt.bar, rt.s, rt.fr, rt.at

# Shader footage is graded lightly (the old grades lift gamma for unshaded takes and would wash these out).
GRADES.update({
    'sh': 'eq=contrast=1.05:saturation=1.08',
    'shdark': 'eq=gamma=1.55:contrast=1.08:saturation=1.15',  # the deep dark: lift it just enough to read
    'storm': 'eq=contrast=1.18:saturation=0.95:gamma=1.12,colorbalance=bs=0.05:rh=0.02',  # the Moon's dust storm
    'shend': 'eq=contrast=1.08:saturation=1.05:gamma=1.08',
    # space without shaders: the sky turns navy while the camera moves; crush it back to black
    'void': 'colorlevels=rimin=0.06:gimin=0.08:bimin=0.13,eq=contrast=1.12:saturation=1.2',
})

# (until, take, start in the take, look, effects). Effects as resolve_timeline.py, plus speed (x) and whiteout (s).
SHOTS = [
    # I. Something is closed. Dawn at a dead portal; the Warden rises and lunges into the lens on the lift (bar 4).
    (2, 'a01-dawn-portal', 3.0, 'sh', {'fade_in': 1.6, 'speed': 1.5}),
    (4, 'a03-warden-light', 10.8, 'shdark', {'shake': (3.9, 8)}),
    (5.5, 'a04-ring-lights', 2.75, 'sh', {'flash': True}),                 # the ring lights on the lift
    (6.5, 'a04-mark', 2.2, 'sh', {'lift': True}),                 # and the mark on the hand
    (8, 'b00-ship-timelapse', 6.0, 'sh', {'speed': 8}),                    # the ship built as the sun comes up
    # II. The journey, on the band.
    (9.5, 'b01-liftoff', 6.0, 'sh', {'flash': True, 'speed': 1.4}),
    (10.5, 'b02-ship-to-space', 12.0, 'sh', {'speed': 4}),
    (11.5, 'b02-ship-to-space', 62.6, 'void', {'zoom': 0.05}),             # Earth below, a sphere
    (12.5, 'b04-moon-landing', 30.0, 'void', {'speed': 4}),                # the Moon whole behind the ship
    # Sanchit (2026-12-15): the reland, not the first crash landing, and the step-out; steadied. The follow camera
    # jumps once at 106.4 s between the two, so they are two shots.
    (s(29.0), 'b04-moon-landing', 104.4, 'moon', {'speed': 1.1, 'stab': True}),   # it swings round and settles
    (s(31.0), 'b04-moon-landing', 106.6, 'moon', {'speed': 1.5, 'stab': True, 'focus': (1150, 440, 2.0)}),  # he walks out
    # III. The pull: over the shoulder on the Moon, then straight up, faster and faster, into white; space.
    (s(33.2), 'c01-pull', 2.8, 'moon', {'ramp': (0.8, 1.0, 3.2), 'whiteout': 0.18}),
    (16, 'c02-moon-pull', 2.0, 'void', {'flash': True}),
    # IV. The worlds, at full. Each entered from space.
    (16.75, 'd01-nether-crash-space', 3.3, 'void', {'flash': True, 'whiteout': 0.12}),
    (18, 'd01-forest-dive', 3.0, 'sh', {'flash': True}),
    (19, 'd02-monstrosity', 6.8, 'sh', {'crop': 0.35}),
    (20.5, 'a03-fight-behind', 12.6, 'sh', {}),
    (21.5, 'd08-dust-storm-2', 4.0, 'storm', {'speed': 1.5}),
    (22.5, 'd07-warden-boom', 17.9, 'shdark', {}),
    (23.5, 'proof-archive-dolly', 3.0, 'archive', {}),
    (24.25, 'd10-belt-crash-space', 4.0, 'void', {'whiteout': 0.12}),
    (25.5, 'd11-dragon-wide', 13.6, 'shend', {'flash': True}),
    (27, 'd11-dragon-dive', 9.5, 'shend', {}),
    (28, 'd11-dragon-dive', 27.5, 'shend', {}),
    (29, 'a03-fight-behind', 17.0, 'sh', {}),
    # The last pull-back, slow now: Earth and the Moon small in the dark.
    (31.5, 'c02-moon-pull', 3.5, 'void', {'speed': 0.63, 'fade_out': 0.6}),
    (32, 'black', 0, 'none', {}),
    (s(rt.END), 'name-card', 0, 'none', {'flash': True, 'fade_out': 1.2}),
]

TITLES = [  # three lines in the whole film
    ('EVERY PORTAL IS DEAD.', 0.9, 1.95),
    ('FOUR WORLDS. MORE COMING.', s(32.4), 16, 104),
    ('ALPHA OUT FOR TESTING.', 30.2, 31.45, 104),
]
rt.TITLES = TITLES
rt.MARKERS = [(bar(4), 'Lift: the Warden, the ring'), (bar(8), 'Hit: lift-off'), (31.0, 'Dip: the pull'),
              (bar(16), 'Hit: the worlds'), (rt.NAME_AT, 'Phrase end: the name')]


def segment(i, until_prev, shot):
    """Renders one finished shot; returns (path, frames). resolve_timeline.segment with speed and whiteout added."""
    until, take, start, look, fx = shot
    n = fr(at(until)) - until_prev
    secs = n / FPS
    key = hashlib.sha1(json.dumps([take, start, look, fx, n, GRADES.get(look), 't1'], sort_keys=True).encode()).hexdigest()[:10]
    out = os.path.join(RES, 'shots', '%02d-%s-%s.mp4' % (i + 1, take, key))
    if os.path.exists(out):
        return out, n
    if take in ('black', 'name-card'):
        saved = rt.RES
        p, k = rt.segment(i, until_prev, shot)
        rt.RES = saved
        return p, k

    v, slow = [], False
    src = os.path.join(rt.TAKES, take + '.mkv')
    if fx.get('ramp'):
        a, s1, s2 = fx['ramp']  # the first a seconds of the take at speed s1, the rest at s2
        need = a + (secs - a / s1) * s2
        pts = "'(if(lt(T,%f),T/%f,%f+(T-%f)/%f))/TB'" % (a, s1, a / s1, a, s2)
        slow = min(s1, s2) < 1
    else:
        k = float(fx.get('speed', 1))
        need, pts, slow = secs * k, 'PTS/%f' % k if k != 1 else 'PTS-STARTPTS', k < 1
    args = ['-ss', str(start), '-t', '%.4f' % (need + 0.5), '-i', src]
    v.append('[0:v]setpts=%s' % pts)
    if slow:
        v.append('minterpolate=fps=%d:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1' % FPS)
    v.append('fps=%d,scale=%d:%d:force_original_aspect_ratio=increase,crop=%d:%d,setsar=1' % (FPS, W, H, W, H))
    if fx.get('stab'):  # two passes of vid.stab on the same frames: measure the shake, then smooth it out
        trf = os.path.basename(out) + '.trf'  # relative: a Windows drive colon would break the filter string
        subprocess.run([tool('ffmpeg'), '-v', 'error', '-y', *args, '-filter_complex',
                        ','.join(v) + ',vidstabdetect=shakiness=7:accuracy=15:result=%s' % trf, '-f', 'null', '-'],
                       cwd=os.path.join(RES, 'shots'), check=True)
        v.append('vidstabtransform=input=%s:smoothing=24:zoom=4:optzoom=0:interpol=bicubic,unsharp=5:5:0.6' % trf)
    if fx.get('focus'):  # a fixed crop-in around (x, y) of the 1080p frame, z times; for a player far off
        cx, cy, z = fx['focus']
        cw, ch = round(W / z / 2) * 2, round(H / z / 2) * 2
        v.append('crop=%d:%d:%d:%d,scale=%d:%d:flags=lanczos,setsar=1'
                 % (cw, ch, min(max(cx - cw // 2, 0), W - cw), min(max(cy - ch // 2, 0), H - ch), W, H))
    z0, zf = float(fx.get('crop', 0)), float(fx.get('zoom', 0))
    if z0 or zf:
        v.append("scale=w='trunc(iw*(1+%f+%f*t/%f)/2)*2':h='trunc(ih*(1+%f+%f*t/%f)/2)*2':eval=frame,crop=%d:%d"
                 % (z0, zf, secs, z0, zf, secs, W, H))
    if fx.get('lift'):  # the hand sits under the bottom bar: raise the picture by the bar's height
        v.append('pad=iw:ih+%d:0:0:black,crop=iw:ih-%d:0:%d' % (rt.BARH, rt.BARH, rt.BARH))
    if fx.get('shake'):
        t0, amp = fx['shake']
        env = '%f*exp(-2.6*max(t-%f,0))*gte(t,%f)' % (amp, t0, t0)
        v.append("scale=%d:%d,crop=%d:%d:x='%d+%s*sin(61*t)':y='%d+%s*cos(47*t)'"
                 % (W + 4 * amp, H + 4 * amp, W, H, 2 * amp, env, 2 * amp, env))
    if GRADES.get(look):
        v.append(GRADES[look])
    v.append(VIGNETTE)
    v.append('trim=end_frame=%d' % n)
    if fx.get('fade_in'):
        v.append('fade=t=in:st=0:d=%s' % fx['fade_in'])
    if fx.get('flash'):
        v.append('fade=t=in:st=0:d=0.22:color=white')
    if fx.get('whiteout'):
        v.append('fade=t=out:st=%.4f:d=%s:color=white' % (secs - fx['whiteout'], fx['whiteout']))
    if fx.get('fade_out'):
        v.append('fade=t=out:st=%.4f:d=%s' % (secs - fx['fade_out'], fx['fade_out']))
    v.append('drawbox=x=0:y=0:w=iw:h=%d:color=black:t=fill,drawbox=x=0:y=ih-%d:w=iw:h=%d:color=black:t=fill,format=yuv420p'
             % (rt.BARH, rt.BARH, rt.BARH))
    tmp = out + '.part.mp4'
    subprocess.run([tool('ffmpeg'), '-v', 'error', '-y', *args, '-filter_complex', ','.join(v) + '[v]', '-map', '[v]',
                    '-an', '-frames:v', str(n), '-c:v', 'libx264', '-preset', 'slow', '-crf', '12', '-profile:v', 'high',
                    '-pix_fmt', 'yuv420p', '-r', str(FPS), '-movflags', '+faststart', tmp],
                   cwd=os.path.join(RES, 'shots'), check=True)  # cwd: where a stab shot's .trf is
    os.replace(tmp, out)
    got = rt.probe_frames(out)
    if abs(got - n) > 1:
        raise SystemExit('%s: wanted %d frames, got %d (does the take run that long?)' % (take, n, got))
    return out, n


def thumbnail(take, at_s, out, sub='ALPHA OUT NOW'):
    """1280 x 720: a frame of a take, its top darkened, the name across it and one line under it. Our own frame and our
    own type (Barlow, OFL); no logo of anyone's."""
    from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont
    from common import CREAM, FONT_REGULAR, FONT_SEMIBOLD, TEAL
    png = out + '.frame.png'
    run([tool('ffmpeg'), '-v', 'error', '-y', '-ss', str(at_s), '-i', os.path.join(rt.TAKES, take + '.mkv'),
         '-frames:v', '1', png])
    img = Image.open(png).convert('RGB')
    os.remove(png)
    g = img.convert('L')
    bottom = img.height  # a capture can carry a black strip along the foot: trim it and keep 16:9
    while bottom > img.height * 0.8 and max(g.crop((0, bottom - 1, img.width, bottom)).getdata()) < 12:
        bottom -= 1
    w = round(bottom * 16 / 9)
    img = img.crop(((img.width - w) // 2, 0, (img.width - w) // 2 + w, bottom)).resize((1280, 720), Image.LANCZOS)
    img = ImageEnhance.Contrast(ImageEnhance.Color(img).enhance(1.25)).enhance(1.12)
    shade = Image.new('L', (1280, 720))
    sd = ImageDraw.Draw(shade)
    for y in range(720):
        sd.line([(0, y), (1280, y)], fill=int(205 * max(0.0, 1 - y / 330) ** 1.4))
    img.paste(Image.new('RGB', (1280, 720), (4, 3, 12)), (0, 0), shade)
    title, small = ImageFont.truetype(FONT_SEMIBOLD, 112), ImageFont.truetype(FONT_REGULAR, 46)
    glow = Image.new('RGBA', (1280, 720), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for text, f, y, col in (('PROJECT', title, 118, CREAM), ('ASCENSION', title, 226, CREAM), (sub, small, 290, TEAL)):
        gd.text((640, y), text, font=f, fill=(0, 0, 0, 230), anchor='ms', stroke_width=10)
    glow = glow.filter(ImageFilter.GaussianBlur(9))
    img = Image.alpha_composite(img.convert('RGBA'), glow)
    d = ImageDraw.Draw(img)
    d.text((640, 118), 'PROJECT', font=title, fill=CREAM, anchor='ms')
    d.text((640, 226), 'ASCENSION', font=title, fill=CREAM, anchor='ms')
    d.text((640, 290), sub, font=small, fill=TEAL, anchor='ms')
    img.convert('RGB').save(out, quality=93)
    print('wrote', out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--no-preview', action='store_true')
    ap.add_argument('--thumb', nargs=3, metavar=('TAKE', 'SECONDS', 'OUT'))
    ap.add_argument('--sub', default='ALPHA OUT NOW')
    a = ap.parse_args()
    if a.thumb:
        thumbnail(a.thumb[0], float(a.thumb[1]), a.thumb[2], a.sub)
        return
    for d in ('shots', 'titles', 'media'):
        os.makedirs(os.path.join(RES, d), exist_ok=True)
    song = os.path.join(RES, 'media', 'ascension-trailer.wav')
    if not os.path.exists(song):
        run([tool('ffmpeg'), '-v', 'error', '-y', '-i', rt.SONG_SRC, '-ar', '48000', '-c:a', 'pcm_s24le', song])

    shots, prev = [], 0
    for i, shot in enumerate(SHOTS):
        p, n = segment(i, prev, shot)
        print('shot %2d  %-24s %5.2f s' % (i + 1, shot[1], n / FPS), flush=True)
        shots.append((p, n))
        prev += n
    tits = rt.titles()
    xml = rt.fcpxml(shots, tits, song, prev).replace('Ascension trailer, cut 2', 'Ascension teaser, cut 4')
    with open(os.path.join(RES, 'teaser.fcpxml'), 'w', encoding='utf-8') as f:
        f.write(xml)
    print('wrote %s: %d shots, %d titles, %.2f s' % (os.path.join(RES, 'teaser.fcpxml'), len(shots), len(tits), prev / FPS))
    if not a.no_preview:
        out = os.path.join(OUT, 'trailer-teaser.mp4')
        rt.preview(shots, tits, song, prev, out)
        print('wrote', out)


if __name__ == '__main__':
    main()
