"""Turns the Suno exports into the game's music (ADR-0034, docs/assets/music-plan.md section 6).

Reads tools/music-tracks.json. For each track whose source is in design/music (MP3 or WAV, named by the
track's id, e.g. design/music/boss.warden.mp3) it cuts, fades and sets the loudness, then writes OGG
Vorbis into the soundtrack module, where sounds.json points at it:

    trim -> fade in -> fade out -> loudness (two passes of ffmpeg's loudnorm, linear, so the music
    is turned up or down as a whole and never squashed) -> OGG Vorbis

The loudness targets come from measuring vanilla 1.21's own music (music-plan.md section 6): ambient
-18 LUFS, menu and bosses -16, true peak at or under -1.5 dBTP, so nothing clips after encoding.

    python tools/build-music.py              every track with a source
    python tools/build-music.py boss.warden  one track
    python tools/build-music.py --check      no ffmpeg: sounds.json, the OGGs and this list agree

The sources are gitignored and only Sanchit has them; the OGGs are committed. So --check, which the
soundtrack module's build runs, never needs a source: it checks that every file sounds.json names
exists, every OGG is named by sounds.json and listed here, and every music entry streams.

Needs ffmpeg on PATH for a build (not for --check). Standard library only.
"""

import json
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONFIG = os.path.join(ROOT, 'tools', 'music-tracks.json')
NAMESPACE = 'ascension_soundtrack'


def load_config():
    with open(CONFIG, encoding='utf-8') as f:
        return json.load(f)


def source_for(config, track):
    for ext in ('.wav', '.flac', '.mp3'):
        path = os.path.join(ROOT, config['source_dir'], track['id'] + ext)
        if os.path.exists(path):
            return path
    return None


def duration(path):
    out = subprocess.run(
        ['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', path],
        capture_output=True, text=True, check=True).stdout.strip()
    return float(out)


def shaping_filters(track, length):
    """Trim and fades, as an ffmpeg filter chain. length is the source's duration in seconds."""
    start = float(track.get('trim_start') or 0)
    end = track.get('trim_end')
    end = length if end is None else min(float(end), length)
    kept = end - start
    filters = ['atrim=start=%.3f:end=%.3f' % (start, end), 'asetpts=PTS-STARTPTS']
    fade_in = float(track.get('fade_in') or 0)
    fade_out = float(track.get('fade_out') or 0)
    if fade_in > 0:
        filters.append('afade=t=in:st=0:d=%.3f' % fade_in)
    if fade_out > 0:
        filters.append('afade=t=out:st=%.3f:d=%.3f' % (kept - fade_out, fade_out))
    return filters, kept


def measure(source, filters, target, true_peak):
    """First loudnorm pass: what the shaped audio measures."""
    chain = ','.join(filters + ['loudnorm=I=%s:TP=%s:LRA=20:print_format=json' % (target, true_peak)])
    err = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', source, '-af', chain, '-f', 'null', '-'],
                         capture_output=True, text=True).stderr
    match = re.search(r'\{[^{}]*"input_i"[^{}]*\}', err, re.S)
    if not match:
        raise RuntimeError('loudnorm printed no measurement for ' + source + '\n' + err[-2000:])
    return json.loads(match.group(0))


def loudness_of(path):
    err = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', path, '-af', 'loudnorm=print_format=json',
                          '-f', 'null', '-'], capture_output=True, text=True).stderr
    m = json.loads(re.search(r'\{[^{}]*"input_i"[^{}]*\}', err, re.S).group(0))
    return float(m['input_i']), float(m['input_tp'])


def build(config, track):
    source = source_for(config, track)
    if source is None:
        print('  %-22s no source in %s, skipped' % (track['id'], config['source_dir']))
        return
    out_dir = os.path.join(ROOT, config['output_dir'])
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, track['file'] + '.ogg')

    filters, kept = shaping_filters(track, duration(source))
    target = track['lufs']
    true_peak = config['true_peak']
    m = measure(source, filters, target, true_peak)
    second = ('loudnorm=I=%s:TP=%s:LRA=20:measured_I=%s:measured_TP=%s:measured_LRA=%s:'
              'measured_thresh=%s:offset=%s:linear=true:print_format=summary') % (
        target, true_peak, m['input_i'], m['input_tp'], m['input_lra'], m['input_thresh'], m['target_offset'])
    chain = ','.join(filters + [second, 'aresample=48000'])
    command = ['ffmpeg', '-hide_banner', '-nostats', '-loglevel', 'error', '-y', '-i', source, '-af', chain,
               '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', str(config['vorbis_quality'])]
    if track.get('mono'):
        command += ['-ac', '1']
    command += ['-metadata', 'title=' + track['title'], out]
    subprocess.run(command, check=True)

    lufs, peak = loudness_of(out)
    size = os.path.getsize(out) / 1e6
    print('  %-22s %-24s %5.1fs  %6.1f LUFS (target %d)  peak %5.1f dBTP  %4.1f MB' % (
        track['id'], os.path.basename(out), kept, lufs, target, peak, size))
    if lufs > target + 1.5 or lufs < target - 1.5:
        # linear loudnorm cannot raise a quiet track past its own peak ceiling; say so rather than hide it.
        print('    note: %.1f LUFS off target; the true-peak ceiling limited the gain' % (lufs - target))


def check(config):
    """sounds.json, the OGGs on disk and the track list agree. Returns the number of problems."""
    problems = []
    out_dir = os.path.join(ROOT, config['output_dir'])
    on_disk = {f[:-4] for f in os.listdir(out_dir) if f.endswith('.ogg')} if os.path.isdir(out_dir) else set()
    listed = {t['file'] for t in config['tracks']}
    with open(os.path.join(ROOT, config['sounds_json']), encoding='utf-8') as f:
        sounds = json.load(f)

    named = set()
    for event, entry in sounds.items():
        for sound in entry.get('sounds', []):
            if isinstance(sound, str):
                sound = {'name': sound}
            if sound.get('type') == 'event':
                continue  # a vanilla (or other) event mixed into a pool; not ours to check
            name = sound['name']
            ns, _, path = name.partition(':')
            if ns != NAMESPACE or not path.startswith('music/'):
                problems.append('%s names %s, outside %s:music/' % (event, name, NAMESPACE))
                continue
            file = path[len('music/'):]
            named.add(file)
            if file not in on_disk:
                problems.append('%s names %s, but there is no %s.ogg' % (event, name, file))
            if event.startswith('music.') and not sound.get('stream'):
                problems.append('%s plays %s without "stream": true (ADR-0034: music streams)' % (event, name))
    for file in sorted(on_disk - named):
        problems.append('%s.ogg is not used by sounds.json' % file)
    for file in sorted(on_disk - listed):
        problems.append('%s.ogg is not in tools/music-tracks.json, so nothing can rebuild it' % file)
    for p in problems:
        print('  ' + p)
    return len(problems)


def main(args):
    config = load_config()
    if '--check' in args:
        count = check(config)
        print('music check: %d problem(s)' % count)
        return 1 if count else 0
    wanted = [a for a in args if not a.startswith('-')]
    unknown = [w for w in wanted if w not in {t['id'] for t in config['tracks']}]
    if unknown:
        print('not in tools/music-tracks.json: ' + ', '.join(unknown))
        return 1
    for track in config['tracks']:
        if not wanted or track['id'] in wanted:
            build(config, track)
    return 1 if check(config) else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
