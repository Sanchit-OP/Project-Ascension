#!/usr/bin/env python3
"""Builds the trailer, cut to Sanchit's song, as finished shots plus a DaVinci Resolve timeline of them.

  python tools/trailer/resolve_timeline.py              # shots, titles, the Resolve timeline and a 1080p preview
  python tools/trailer/resolve_timeline.py --no-preview

Every effect is baked into the shots, so Resolve needs no setup: the colour look and vignette, the 2.39 letterbox, the
crop-ins and slow pushes, white flashes on the song's hits, the shake when the Warden rises, the speed ramp on lift-off,
the slow motion as the Dragon passes. Writes build/trailer/resolve/:
  shots/         one finished clip per shot, 1080p60 (no game audio: OBS caught Minecraft's own music, not ours to publish)
  titles/        the story lines, animated, with transparency (kinetic_titles.py, ProRes 4444)
  trailer.fcpxml the timeline: shots on V1, titles on V2, the song on the audio track, markers on its hits
and build/trailer/trailer-cut2.mp4, the same cut rendered straight from these files, to watch before opening Resolve.

The story (Sanchit, 2026-12-14): a spyglass on the Moon; the gate, dead; the Warden, who has the key; the gate lit; build
a ship; the Moon and on to the Dragon; then what the pack has, on its hits; alpha out for testing; the name on the last hit.

The song: "Ascension (Trailer)" (Sanchit, Suno), 111.15 bpm, first downbeat 0.290 s, a bar 2.1592 s. Played straight from
the start (Sanchit, 2026-12-15: a jump to its ending sounded like a cut); the name lands on bar 32 (69.38 s), where a phrase
ends and the song breathes, and the song fades out under it. 74.4 s in all.
"""
import argparse
import hashlib
import json
import os
import subprocess
import sys
from xml.sax.saxutils import quoteattr

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import kinetic_titles  # noqa: E402
import title_card  # noqa: E402
from assemble import GRADES, VIGNETTE  # noqa: E402
from common import CREAM, FONT_REGULAR, FPS, H, OUT, ROOT, W, run, tool  # noqa: E402

RES = os.path.join(OUT, 'resolve')
TAKES = os.path.join(ROOT, 'run', 'client', 'camera-takes')
SONG_SRC = os.path.join(OUT, 'audio', 'ascension-trailer.mp3')
BARH = round((H - W / 2.39) / 2)  # the letterbox bar

BAR, FIRST = 2.1592, 0.290
NAME_AT = FIRST + 32 * BAR  # 69.38 s
END = NAME_AT + 5.0
MUSIC_FADE = 3.5


def bar(k):
    return 0.0 if k == 0 else FIRST + k * BAR


def s(t):
    return '%.4fs' % t


# (until, take, start in the take, look, effects). A shot runs from the one before to its own "until": a bar, or a time
# in the cut as s(t). Effects: flash (white in, on a hit), fade_in / fade_out (black, seconds), zoom (a push over the
# shot), crop (a fixed crop-in, to lose an info panel), dim (behind a title), shake (t, pixels), ramp (input seconds at
# normal speed... see segment()), x4 (the take sped up four times).
SHOTS = [
    # I. Quiet. Looking up at the Moon; every gate is dead; the Warden has the key (it rises on the lift, bar 4); the gate lit.
    (2, 's07-spyglass-moon', 0.3, 'space', {'fade_in': 1.4}),
    (3, 's01-dead-portal', 4.0, 'dawn', {}),
    (4, 's05-earth-ring', 0.0, 'dawn', {'zoom': 0.04}),               # still dead: it lights 2.6 s into the take
    (6, 's04-warden-city-manual', 100.2, 'cave', {'shake': (0.2, 9)}),
    (7.5, 's05-earth-ring', 2.3, 'dawn', {}),                         # and now it lights
    (8, 's06-mark', 2.4, 'dawn', {}),
    # II. Up. The band comes in on the build.
    (10, 's28-ship-timelapse', 2.0, 'day', {'x4': True, 'flash': True}),
    (12, 's28-ship-timelapse', 26.2, 'day', {'ramp': (0.8, 0.5, 1.6)}),  # lifts off slow, then away
    (13.5, 's28-ship-timelapse', 33.2, 'day', {}),
    (16, 's12-space-earth', 3.0, 'space', {'zoom': 0.06}),
    # III. The Moon, the Archive, the Nether, the belt, and the Dragon as the climax.
    (17, 's13-moon-boots', 1.4, 'moon', {'flash': True}),
    (17.5, 's14-moon-gate', 5.0, 'moon', {}),
    (18, 's15-moon-storm', 3.2, 'moon', {}),
    (19.5, 'proof-archive-dolly', 3.0, 'archive', {}),
    (20.5, 's18-nether-crane', 1.0, 'fire', {}),
    (21, 's19-nether-forest', 8.4, 'fire', {}),
    (21.5, 's20-space-belt', 4.0, 'space', {}),
    (24, 's21-end-dragon', 13.2, 'end', {'ramp': (1.5, 1.0, 0.5)}),  # slows as it passes the camera
    # IV. What the pack has, a bar each; the name on bar 32, where the song's phrase ends.
    (25, 's22-legendary', 2.0, 'day', {'flash': True, 'dim': True}),
    (26, 's17-ender-golem', 12.5, 'archive', {'crop': 0.14, 'dim': True}),
    (27, 's28-ship-timelapse', 43.0, 'day', {'dim': True}),
    (28, 's28-ship-timelapse', 36.5, 'day', {'dim': True}),
    (29, 's12-space-earth', 8.4, 'space', {'dim': True, 'zoom': 0.05}),
    (30.5, 's20-space-belt', 8.0, 'space', {'dim': True, 'zoom': 0.05, 'fade_out': 0.3}),
    (32, 'black', 0, 'none', {}),
    (s(END), 'name-card', 0, 'none', {'flash': True, 'fade_out': 1.2}),
]

TITLES = [  # (text, from, to[, size]): bars, or s(t)
    ('EVERY PORTAL IS DEAD.', 2.05, 3.9),
    ('THE KEY SLEEPS BELOW.', 4.3, 5.9),
    ('BUILD YOUR WAY UP.', 8, 9.6),
    ('NO AIR.', 16, 16.9),
    ('26 LEGENDARY ITEMS', 24.03, 24.97, 104),
    ('NEW BOSSES AND MOBS', 25.03, 25.97, 104),
    ('BUILD YOUR OWN SHIP.', 26.03, 26.97, 104),
    ('FLY IT TO OTHER WORLDS.', 27.03, 27.97, 104),
    ('NO AUTO-JUMPS.', 28.03, 28.97, 104),
    ('MANY MORE COMING SOON.', 29.1, 30.45, 104),
    ('ALPHA OUT FOR TESTING.', 30.6, 31.95, 104),
]

MARKERS = [(bar(4), 'Lift: the Warden'), (bar(8), 'Hit: the band comes in'), (bar(16), 'Hit: after the dip'),
           (bar(24), 'What the pack has'), (NAME_AT, 'Phrase end: the name')]


def at(k):
    if isinstance(k, str) and k.endswith('s'):
        return float(k[:-1])
    return bar(k)


def fr(t):
    return round(t * FPS)


def ft(n):
    return '%d/%ds' % (n, FPS) if n % FPS else '%ds' % (n // FPS)


def probe_frames(p):
    out = subprocess.run([tool('ffprobe'), '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', p],
                         capture_output=True, text=True, check=True).stdout
    return int(float(out) * FPS)


def name_card(png):
    """The name alone over our own space background, with the Mojang line small at the foot."""
    from PIL import Image, ImageDraw, ImageFont
    bg = title_card.space_background(W, H, seed=11).convert('RGBA')
    d = ImageDraw.Draw(bg)
    f = ImageFont.truetype(FONT_REGULAR, 17)
    d.text((W / 2, H - BARH - 26), title_card.DISCLAIMER, font=f, fill=CREAM + (120,), anchor='mm')
    bg.save(png)


def segment(i, until_prev, shot):
    """Renders one finished shot; returns (path, frames)."""
    until, take, start, look, fx = shot
    n = fr(at(until)) - until_prev
    secs = n / FPS
    key = hashlib.sha1(json.dumps([take, start, look, fx, n, GRADES.get(look), 3], sort_keys=True).encode()).hexdigest()[:10]
    out = os.path.join(RES, 'shots', '%02d-%s-%s.mp4' % (i + 1, take, key))
    if os.path.exists(out):
        return out, n

    v = []
    if take == 'black':
        args = ['-f', 'lavfi', '-i', 'color=black:s=%dx%d:r=%d:d=%.4f' % (W, H, FPS, secs)]
    elif take == 'name-card':
        png = os.path.join(RES, 'shots', 'name-card-bg.png')
        name_card(png)
        mov = os.path.join(RES, 'titles', 'name.mov')
        kinetic_titles.render('PROJECT ASCENSION', secs, mov, size=150)
        args = ['-loop', '1', '-framerate', str(FPS), '-t', '%.4f' % secs, '-i', png, '-i', mov]
        v.append("[0:v]scale=%d:%d,zoompan=z='1+0.03*on/%d':x='(iw-iw/zoom)/2':y='(ih-ih/zoom)/2':d=1:s=%dx%d:fps=%d[bg];"
                 "[bg][1:v]overlay=format=auto,format=yuv420p" % (W * 2, H * 2, n, W, H, FPS))
    else:
        src = os.path.join(TAKES, take + '.mkv')
        if fx.get('x4'):
            need, pts = secs * 4, 'PTS/4'
        elif fx.get('ramp'):
            a, s1, s2 = fx['ramp']  # the first a seconds of the take at speed s1, the rest at s2
            need = a + (secs - a / s1) * s2
            pts = "'(if(lt(T,%f),T/%f,%f+(T-%f)/%f))/TB'" % (a, s1, a / s1, a, s2)  # quoted: commas inside
        else:
            need, pts = secs, 'PTS-STARTPTS'
        args = ['-ss', str(start), '-t', '%.4f' % (need + 0.5), '-i', src]
        v.append('[0:v]setpts=%s' % pts)
        if fx.get('ramp') and min(fx['ramp'][1:]) < 1:
            v.append('minterpolate=fps=%d:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1' % FPS)
        v.append('fps=%d,scale=%d:%d:force_original_aspect_ratio=increase,crop=%d:%d,setsar=1' % (FPS, W, H, W, H))
        z0, zf = float(fx.get('crop', 0)), float(fx.get('zoom', 0))
        if z0 or zf:
            v.append("scale=w='trunc(iw*(1+%f+%f*t/%f)/2)*2':h='trunc(ih*(1+%f+%f*t/%f)/2)*2':eval=frame,crop=%d:%d"
                     % (z0, zf, secs, z0, zf, secs, W, H))
        if fx.get('shake'):
            t0, amp = fx['shake']
            env = '%f*exp(-2.6*max(t-%f,0))*gte(t,%f)' % (amp, t0, t0)
            v.append("scale=%d:%d,crop=%d:%d:x='%d+%s*sin(61*t)':y='%d+%s*cos(47*t)'"
                     % (W + 4 * amp, H + 4 * amp, W, H, 2 * amp, env, 2 * amp, env))
        if GRADES.get(look):
            v.append(GRADES[look])
        if look not in ('none', 'ui'):
            v.append(VIGNETTE)
        if fx.get('dim'):
            v.append('eq=brightness=-0.07:saturation=0.85,vignette=angle=PI/3.2')
    v.append('trim=end_frame=%d' % n)
    if fx.get('fade_in'):
        v.append('fade=t=in:st=0:d=%s' % fx['fade_in'])
    if fx.get('flash'):
        v.append('fade=t=in:st=0:d=0.22:color=white')
    if fx.get('fade_out'):
        v.append('fade=t=out:st=%.4f:d=%s' % (secs - fx['fade_out'], fx['fade_out']))
    v.append('drawbox=x=0:y=0:w=iw:h=%d:color=black:t=fill,drawbox=x=0:y=ih-%d:w=iw:h=%d:color=black:t=fill,format=yuv420p'
             % (BARH, BARH, BARH))
    graph = ','.join(v) if not v[0].startswith('[0:v]scale') else v[0] + ',' + ','.join(v[1:])
    if not graph.startswith('['):
        graph = '[0:v]' + graph
    tmp = out + '.part.mp4'
    run([tool('ffmpeg'), '-v', 'error', '-y', *args, '-filter_complex', graph + '[v]', '-map', '[v]', '-an', '-frames:v', str(n),
         '-c:v', 'libx264', '-preset', 'slow', '-crf', '12', '-profile:v', 'high', '-pix_fmt', 'yuv420p', '-r', str(FPS),
         '-movflags', '+faststart', tmp])
    os.replace(tmp, out)
    got = probe_frames(out)
    if abs(got - n) > 1:
        raise SystemExit('%s: wanted %d frames, got %d (does the take run that long?)' % (take, n, got))
    return out, n


def titles():
    out = []
    for k, (text, a, b, *size) in enumerate(TITLES):
        n = fr(at(b)) - fr(at(a))
        size = size[0] if size else 138
        slug = ''.join(c if c.isalnum() else '-' for c in text.lower()).strip('-')
        p = os.path.join(RES, 'titles', '%02d-%s-%d-%d.mov' % (k + 1, slug, n, size))
        if not os.path.exists(p):
            kinetic_titles.render(text, n / FPS, p, size)
        out.append((p, fr(at(a)), n))
    return out


def uri(p):
    return 'file:///' + os.path.abspath(p).replace('\\', '/')


def fcpxml(shots, tits, song, total):
    assets, ids = [], {}

    def asset(p, audio=False):
        if p not in ids:
            ids[p] = 'a%d' % (len(ids) + 1)
            assets.append('<asset id="%s" name=%s start="0s" duration="%s" hasVideo="%d" hasAudio="%d" format="r1"%s>'
                          '<media-rep kind="original-media" src=%s/></asset>'
                          % (ids[p], quoteattr(os.path.splitext(os.path.basename(p))[0]), ft(probe_frames(p)), not audio,
                             audio, ' audioSources="1" audioChannels="2" audioRate="48000"' if audio else '',
                             quoteattr(uri(p))))
        return ids[p]

    conn = ['<asset-clip ref="%s" lane="1" offset="%s" start="0s" duration="%s" name=%s/>'
            % (asset(p), ft(a), ft(n), quoteattr(os.path.basename(p))) for p, a, n in tits]
    conn.append('<asset-clip ref="%s" lane="-1" offset="0s" start="0s" duration="%s" name="song">'
                '<adjust-volume><param name="amount"><keyframeAnimation><keyframe time="%s" value="0dB"/>'
                '<keyframe time="%s" value="-96dB"/></keyframeAnimation></param></adjust-volume></asset-clip>'
                % (asset(song, audio=True), ft(total), ft(total - fr(MUSIC_FADE)), ft(total)))
    conn += ['<marker start="%s" duration="1/%ds" value=%s/>' % (ft(fr(t)), FPS, quoteattr(v)) for t, v in MARKERS]
    clips, off = [], 0
    for k, (p, n) in enumerate(shots):
        clips.append('<asset-clip ref="%s" offset="%s" start="0s" duration="%s" name=%s>%s</asset-clip>'
                     % (asset(p), ft(off), ft(n), quoteattr(os.path.basename(p)), ''.join(conn) if k == 0 else ''))
        off += n
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<!DOCTYPE fcpxml>\n<fcpxml version="1.9">\n<resources>\n'
            '<format id="r1" name="FFVideoFormat1080p60" frameDuration="1/%ds" width="%d" height="%d"/>\n%s\n</resources>\n'
            '<library><event name="Ascension trailer"><project name="Ascension trailer, cut 2">'
            '<sequence format="r1" duration="%s" tcStart="0s" tcFormat="NDF" audioLayout="stereo" audioRate="48k">'
            '<spine>\n%s\n</spine></sequence></project></event></library>\n</fcpxml>\n'
            % (FPS, W, H, '\n'.join(assets), ft(total), '\n'.join(clips)))


def preview(shots, tits, song, total, out):
    args = [tool('ffmpeg'), '-v', 'error', '-y']
    for p, _ in shots:
        args += ['-i', p]
    # square pixels on every shot first: a scaled push-in can leave a sample aspect of 20384:20385, which concat refuses
    g = ['[%d:v]setsar=1[q%d]' % (k, k) for k in range(len(shots))]
    g.append('%sconcat=n=%d:v=1:a=0[c]' % (''.join('[q%d]' % k for k in range(len(shots))), len(shots)))
    label, k = '[c]', len(shots)
    for j, (p, a, n) in enumerate(tits):
        args += ['-itsoffset', '%.4f' % (a / FPS), '-i', p]
        g.append("%s[%d:v]overlay=eof_action=pass:format=auto[t%d]" % (label, k, j))
        label, k = '[t%d]' % j, k + 1
    args += ['-i', song]
    g.append('[%d:a]atrim=0:%.4f,asetpts=PTS-STARTPTS,afade=t=out:st=%.4f:d=%s,'
             'loudnorm=I=-15.6:TP=-1.5:LRA=11,aresample=48000[a]'
             % (k, total / FPS, total / FPS - MUSIC_FADE, MUSIC_FADE))
    args += ['-filter_complex', ';'.join(g), '-map', label, '-map', '[a]', '-c:v', 'libx264', '-preset', 'slow',
             '-crf', '16', '-profile:v', 'high', '-pix_fmt', 'yuv420p', '-r', str(FPS), '-g', '30', '-c:a', 'aac',
             '-b:a', '320k', '-movflags', '+faststart', '-t', '%.4f' % (total / FPS), out]
    run(args)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--no-preview', action='store_true')
    a = ap.parse_args()
    for d in ('shots', 'titles', 'media'):
        os.makedirs(os.path.join(RES, d), exist_ok=True)
    song = os.path.join(RES, 'media', 'ascension-trailer.wav')
    if not os.path.exists(song):
        run([tool('ffmpeg'), '-v', 'error', '-y', '-i', SONG_SRC, '-ar', '48000', '-c:a', 'pcm_s24le', song])

    shots, prev = [], 0
    for i, shot in enumerate(SHOTS):
        p, n = segment(i, prev, shot)
        print('shot %2d  %-24s %5.2f s' % (i + 1, shot[1], n / FPS))
        shots.append((p, n))
        prev += n
    tits = titles()
    with open(os.path.join(RES, 'trailer.fcpxml'), 'w', encoding='utf-8') as f:
        f.write(fcpxml(shots, tits, song, prev))
    print('wrote %s: %d shots, %d titles, %.2f s' % (os.path.join(RES, 'trailer.fcpxml'), len(shots), len(tits), prev / FPS))
    if not a.no_preview:
        out = os.path.join(OUT, 'trailer-cut2.mp4')
        preview(shots, tits, song, prev, out)
        print('wrote', out)


if __name__ == '__main__':
    main()
