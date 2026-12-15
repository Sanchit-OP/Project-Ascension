#!/usr/bin/env python3
"""Cuts a trailer from an edit list: stills, title cards and recorded clips become one 1080p60 mp4 with captions,
cross-fades and a mixed soundtrack, plus a 1280 x 720 thumbnail.

  python tools/trailer/assemble.py tools/trailer/proof.json            # x264, the quality to upload
  python tools/trailer/assemble.py tools/trailer/proof.json --nvenc    # the RTX card's encoder, for quick drafts

The edit list (JSON; paths are relative to the repository root unless absolute):

  {
    "output": "proof.mp4",                      # written into build/trailer/
    "music": "build/trailer/audio/drone.wav",   # optional; trimmed to the cut, faded in and out
    "music_db": 0,                              # optional gain on the music
    "voice": "build/trailer/audio/vo.wav",      # optional; laid at "voice_start" seconds, ducks the music under it
    "voice_start": 2.0,
    "loudness": -14,                            # integrated LUFS of the final mix (YouTube plays at about -14)
    "letterbox": true,                          # optional 2.39:1 black bars
    "bpm": 112,                                 # optional; then a shot may say "beats": 4 instead of "seconds"
    "thumbnail": {"frame": "build/gallery/02-earth-from-orbit.jpg"}   # or {"at": 7.5}: a frame of the finished cut
    "shots": [
      {"card": "title", "seconds": 4, "zoom": 0.04, "fade_in": 1.0},
      {"card": "line", "text": "The doors are dead.", "seconds": 2.5},
      {"still": "build/gallery/02-earth-from-orbit.jpg", "seconds": 3.5, "zoom": 0.06, "pan": [0.02, 0],
       "caption": {"text": "Earth from orbit", "sub": "..."}, "transition": "fade", "fade": 0.6},
      {"clip": "build/trailer/footage/moon.mkv", "start": 12.0, "seconds": 4, "speed": 1.0}
    ]
  }

"transition" is how a shot joins the one before it: "cut", or any ffmpeg xfade name ("fade", "fadeblack", "dissolve",
"smoothleft"...). The default is "fade" with "fade" seconds 0.6. "fade_in" / "fade_out" fade a shot from or to black.
Segments are cached in build/trailer/segments/ by content, so changing one shot re-renders only that shot.
"""
import argparse
import hashlib
import json
import os
import subprocess
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import title_card  # noqa: E402
from common import FPS, H, OUT, ROOT, W, ensure_out, run, tool  # noqa: E402


# Colour grades, one per kind of shot: Minecraft without shaders is flat, so each shot gets contrast, a colour cast and a
# vignette. "grade": "<name>" on a shot; "grade_all" in the edit list sets the default.
GRADES = {
    'none': '',
    'ui': 'eq=contrast=1.05:saturation=1.1',
    'dawn': 'eq=contrast=1.12:saturation=1.18:gamma=1.08,colorbalance=bs=0.06:bm=0.03:rh=0.05:gh=0.02',
    'day': 'eq=contrast=1.10:saturation=1.25:gamma=0.98,colorbalance=rh=0.04:gh=0.015:bs=0.03',
    'cave': 'eq=contrast=1.20:saturation=1.15:gamma=1.45:brightness=0.02,colorbalance=bs=0.09:gs=0.04:rh=0.03',
    'moon': 'eq=contrast=1.12:saturation=0.95:gamma=1.65:brightness=0.03,colorbalance=bs=0.07:bm=0.02:rh=0.03',
    'space': 'eq=contrast=1.18:saturation=1.25:gamma=1.05',
    'fire': 'eq=contrast=1.16:saturation=1.35:gamma=1.02,colorbalance=rs=0.05:rm=0.05:bh=-0.04',
    'end': 'eq=contrast=1.22:saturation=1.15:gamma=1.40,colorbalance=bs=0.08:rs=0.03:rh=0.03',
    'archive': 'eq=contrast=1.15:saturation=1.20:gamma=1.15,colorbalance=bs=0.05:gs=0.03',
}
VIGNETTE = 'vignette=angle=PI/5'


def grade_filter(shot, edit):
    name = shot.get('grade', edit.get('grade_all', 'none'))
    parts = [GRADES[name]] if GRADES[name] else []
    if name not in ('none', 'ui') and shot.get('vignette', True):
        parts.append(VIGNETTE)
    return ','.join(parts)


def path(p):
    return p if os.path.isabs(p) else os.path.join(ROOT, p)


def frames(seconds):
    return max(1, round(seconds * FPS))


def cover(src, dst, w, h):
    """Scales and centre-crops a picture to exactly w x h (so the zoom never shows an edge)."""
    img = Image.open(src).convert('RGB')
    s = max(w / img.width, h / img.height)
    img = img.resize((round(img.width * s), round(img.height * s)), Image.LANCZOS)
    x, y = (img.width - w) // 2, (img.height - h) // 2
    img.crop((x, y, x + w, y + h)).save(dst)


def card_image(shot, dst):
    kind = shot['card']
    if kind == 'title':
        title_card.title_card(dst, **({'sub': shot['sub']} if 'sub' in shot else {}))
    elif kind == 'line':
        title_card.line_card(dst, shot['text'], shot.get('sub'))
    elif kind == 'end':
        title_card.end_card(dst, **({'version': shot['version']} if 'version' in shot else {}))
    else:
        raise SystemExit('unknown card: ' + kind)


_NVENC_OK = None


def nvenc_works():
    """ffmpeg 9.1's NVENC refused to open on this laptop (2026-12-13, driver 32.0.15.9166); test once, then fall back."""
    global _NVENC_OK
    if _NVENC_OK is None:
        r = subprocess.run([tool('ffmpeg'), '-hide_banner', '-loglevel', 'error', '-f', 'lavfi', '-i',
                            'color=c=black:s=256x144:r=60', '-frames:v', '2', '-c:v', 'h264_nvenc', '-f', 'null', '-'],
                           capture_output=True)
        _NVENC_OK = r.returncode == 0
        if not _NVENC_OK:
            print('NVENC is not available to ffmpeg here; using libx264 (fast) instead')
    return _NVENC_OK


def encoder_args(nvenc, final):
    if nvenc and not nvenc_works():
        return ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '18' if final else '14', '-profile:v', 'high',
                '-pix_fmt', 'yuv420p']
    if nvenc:
        return ['-c:v', 'h264_nvenc', '-preset', 'p7', '-tune', 'hq', '-rc', 'vbr', '-cq', '17' if final else '14',
                '-b:v', '0', '-profile:v', 'high', '-pix_fmt', 'yuv420p']
    return ['-c:v', 'libx264', '-preset', 'slow' if final else 'fast', '-crf', '16' if final else '12',
            '-profile:v', 'high', '-pix_fmt', 'yuv420p']


def render_segment(i, shot, seg_dir, nvenc, edit):
    seconds = float(shot['seconds'])
    n = frames(seconds)
    key = hashlib.sha1(json.dumps([shot, nvenc, W, H, FPS, grade_filter(shot, edit)], sort_keys=True).encode()).hexdigest()[:12]
    out = os.path.join(seg_dir, '%02d-%s.mp4' % (i, key))
    if os.path.exists(out):
        print('segment %d cached' % i)
        return out, n / FPS

    inputs, chain = [], []
    if 'clip' in shot:
        speed = float(shot.get('speed', 1.0))
        inputs += ['-ss', str(shot.get('start', 0)), '-t', str(seconds * speed + 1), '-i', path(shot['clip'])]
        chain.append('[0:v]setpts=PTS/%s,fps=%d,scale=%d:%d:force_original_aspect_ratio=increase,crop=%d:%d,setsar=1'
                     % (speed, FPS, W, H, W, H))
        if shot.get('zoom') or shot.get('base_zoom'):
            # A slow push on top of the camera's own move (zoom), from a fixed crop-in (base_zoom, e.g. 0.12 to lose an
            # info panel at the frame's edge): scale up over the shot, keep the centre.
            zf, z0 = float(shot.get('zoom', 0)), float(shot.get('base_zoom', 0))
            chain.append("scale=w='iw*(1+%f+%f*t/%f)':h='ih*(1+%f+%f*t/%f)':eval=frame,crop=%d:%d"
                         % (z0, zf, seconds, z0, zf, seconds, W, H))
    else:
        src = os.path.join(seg_dir, '%02d-%s-src.png' % (i, key))
        if 'card' in shot:
            card_image(shot, src)
            cover(src, src, W * 2, H * 2)
        else:
            cover(path(shot['still']), src, W * 2, H * 2)
        zoom = float(shot.get('zoom', 0.05))
        px, py = shot.get('pan', [0, 0])
        inputs += ['-loop', '1', '-framerate', str(FPS), '-t', '%.4f' % (n / FPS + 0.5), '-i', src]
        # zoompan rounds x and y to whole input pixels; the 2x source halves that step on screen.
        z = "1+%f*on/%d" % (zoom, n)
        x = "(iw-iw/zoom)/2+%f*iw*on/%d" % (px, n)
        y = "(ih-ih/zoom)/2+%f*ih*on/%d" % (py, n)
        chain.append("[0:v]zoompan=z='%s':x='%s':y='%s':d=1:s=%dx%d:fps=%d,setsar=1" % (z, x, y, W, H, FPS))

    g = grade_filter(shot, edit)
    if g:
        chain.append(g)
    fi, fo = float(shot.get('fade_in', 0)), float(shot.get('fade_out', 0))
    if fi:
        chain.append('fade=t=in:st=0:d=%s' % fi)
    if fo:
        chain.append('fade=t=out:st=%.4f:d=%s' % (n / FPS - fo, fo))
    graph = ','.join(chain) + '[v]'

    if 'caption' in shot:
        cap = os.path.join(seg_dir, '%02d-%s-cap.png' % (i, key))
        title_card.caption(cap, shot['caption']['text'], shot['caption'].get('sub'))
        inputs += ['-loop', '1', '-framerate', str(FPS), '-i', cap]
        cin, cout = float(shot['caption'].get('in', 0.5)), float(shot['caption'].get('out', seconds - 0.9))
        graph += (';[1:v]format=rgba,fade=t=in:st=%s:d=0.45:alpha=1,fade=t=out:st=%s:d=0.45:alpha=1[c];'
                  '[v][c]overlay=format=auto:shortest=1[v2]' % (cin, cout))
        last = '[v2]'
    else:
        last = '[v]'

    part = out[:-4] + '.part.mp4'  # renamed only on success, so a failed encode is never taken for a cached one
    run([tool('ffmpeg'), '-y', '-hide_banner', '-loglevel', 'error', *inputs, '-filter_complex', graph, '-map', last,
         '-frames:v', str(n), '-r', str(FPS), *encoder_args(nvenc, False), '-an', part])
    os.replace(part, out)
    return out, n / FPS


def assemble(edit_path, nvenc):
    with open(edit_path, encoding='utf-8') as f:
        edit = json.load(f)
    # Cut to the song: with "bpm" set, a shot may give its length in "beats" instead of "seconds". A "cut" lands exactly
    # on the beat; a cross-fade of d seconds overlaps the shots, so its shot should be d seconds longer.
    for shot in edit['shots']:
        if 'beats' in shot:
            shot['seconds'] = float(shot['beats']) * 60.0 / float(edit['bpm']) + float(shot.get('extra', 0))
    seg_dir = ensure_out('segments')
    segs = [render_segment(i, s, seg_dir, nvenc, edit) for i, s in enumerate(edit['shots'])]

    # Join: an xfade (or a cut) per boundary; L is the running length of the joined stream.
    args = [tool('ffmpeg'), '-y', '-hide_banner', '-loglevel', 'error']
    for p, _ in segs:
        args += ['-i', p]
    # Square pixels on every segment first: a scaled push-in can leave a sample aspect of 20384:20385, which concat refuses.
    parts = ['[%d:v]setsar=1[s%d]' % (k, k) for k in range(len(segs))]
    label, L = '[s0]', segs[0][1]
    if len(segs) > 1 and all(sh.get('transition', 'fade') == 'cut' for sh in edit['shots'][1:]):
        parts.append('%sconcat=n=%d:v=1:a=0[jall]' % (''.join('[s%d]' % k for k in range(len(segs))), len(segs)))
        label, L = '[jall]', sum(d for _, d in segs)
    for i in range(1, len(segs)) if label == '[s0]' else []:
        shot = edit['shots'][i]
        kind = shot.get('transition', 'fade')
        nxt = '[s%d]' % i
        out = '[j%d]' % i
        if kind == 'cut':
            parts.append('%s%sconcat=n=2:v=1:a=0%s' % (label, nxt, out))
            L += segs[i][1]
        else:
            d = float(shot.get('fade', 0.6))
            parts.append('%s%sxfade=transition=%s:duration=%s:offset=%.4f%s' % (label, nxt, kind, d, L - d, out))
            L += segs[i][1] - d
        label = out
    extra = len(segs)  # inputs after the segments: title overlays, then audio
    for k, t in enumerate(edit.get('titles', [])):
        png = os.path.join(seg_dir, 'title-%02d.png' % k)
        title_card.center_text(png, t['text'], int(t.get('size', 64)))
        a, b = float(t['from']), float(t['to'])
        args += ['-loop', '1', '-framerate', str(FPS), '-t', '%.4f' % (b + 0.1), '-i', png]
        parts.append('[%d:v]format=rgba,fade=t=in:st=%.4f:d=0.35:alpha=1,fade=t=out:st=%.4f:d=0.35:alpha=1[t%d]'
                     % (extra, a, b - 0.35, k))
        parts.append("%s[t%d]overlay=format=auto:enable='between(t,%.4f,%.4f)'[tv%d]" % (label, k, a, b, k))
        label = '[tv%d]' % k
        extra += 1
    if edit.get('letterbox'):
        bar = round((H - W / 2.39) / 2)  # 2.39:1 picture inside the 16:9 frame
        parts.append('%sdrawbox=x=0:y=0:w=iw:h=%d:color=black:t=fill,drawbox=x=0:y=ih-%d:w=iw:h=%d:color=black:t=fill[lb]'
                     % (label, bar, bar, bar))
        label = '[lb]'
    graph = ';'.join(parts)
    vlabel = label

    audio_inputs = extra
    amap = None
    if edit.get('music'):
        # "music" is a file, or a list of parts of one {"file", "from", "to"} joined with a short cross-fade (a song
        # edited to the cut: its opening, then a jump to its ending).
        mparts = edit['music'] if isinstance(edit['music'], list) else [{'file': edit['music']}]
        labels = []
        for k, mp in enumerate(mparts):
            args += ['-i', path(mp['file'])]
            trim = 'atrim=%s:%s,' % (mp.get('from', 0), mp['to']) if 'to' in mp else 'atrim=%s,' % mp.get('from', 0)
            graph += ';[%d:a]%sasetpts=PTS-STARTPTS[mp%d]' % (audio_inputs, trim, k)
            labels.append('[mp%d]' % k)
            audio_inputs += 1
        m = labels[0]
        xf = float(edit.get('music_xfade', 0.04))
        for k in range(1, len(labels)):
            graph += ';%s%sacrossfade=d=%s:c1=tri:c2=tri[mj%d]' % (m, labels[k], xf, k)
            m = '[mj%d]' % k
        fade_out = float(edit.get('music_fade_out', min(2.0, L / 4)))
        music = ('%satrim=0:%.4f,asetpts=PTS-STARTPTS,volume=%sdB,afade=t=in:st=0:d=%s,afade=t=out:st=%.4f:d=%.4f'
                 % (m, L, edit.get('music_db', 0), edit.get('music_fade_in', 0.8), L - fade_out, fade_out))
        if edit.get('voice'):
            args += ['-i', path(edit['voice'])]
            v = '[%d:a]' % audio_inputs
            delay = int(float(edit.get('voice_start', 0)) * 1000)
            graph += (';%s[mus];%sadelay=%d|%d,apad,atrim=0:%.4f,asplit=2[vo][key];'
                      '[mus][key]sidechaincompress=threshold=0.03:ratio=6:attack=40:release=500[duck];'
                      '[duck][vo]amix=inputs=2:normalize=0[mix]' % (music, v, delay, delay, L))
        else:
            graph += ';%s[mix]' % music
        graph += ';[mix]loudnorm=I=%s:TP=-1.5:LRA=11,aresample=48000[a]' % edit.get('loudness', -14)
        amap = '[a]'

    output = os.path.join(OUT, edit.get('output', 'trailer.mp4'))
    if graph:
        args += ['-filter_complex', graph.lstrip(';')]
    args += ['-map', vlabel]
    if amap:
        args += ['-map', amap, '-c:a', 'aac', '-b:a', '320k', '-ar', '48000']
    args += ['-r', str(FPS), *encoder_args(nvenc, True), '-g', str(FPS // 2), '-bf', '2', '-movflags', '+faststart',
             '-t', '%.4f' % L, output]
    run(args)
    print('wrote %s (%.2f s)' % (output, L))

    thumb = edit.get('thumbnail')
    if thumb:
        frame = thumb.get('frame')
        if 'at' in thumb:
            frame = os.path.join(OUT, 'thumb-frame.png')
            run([tool('ffmpeg'), '-y', '-hide_banner', '-loglevel', 'error', '-ss', str(thumb['at']), '-i', output,
                 '-frames:v', '1', frame])
        dst = os.path.join(OUT, os.path.splitext(edit.get('output', 'trailer.mp4'))[0] + '-thumbnail.jpg')
        title_card.thumbnail(dst, path(frame), **({'sub': thumb['sub']} if 'sub' in thumb else {}))
        print('wrote', dst)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('edit')
    p.add_argument('--nvenc', action='store_true', help='encode with the NVIDIA card (fast drafts)')
    a = p.parse_args()
    assemble(a.edit, a.nvenc)


if __name__ == '__main__':
    main()
