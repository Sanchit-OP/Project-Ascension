"""Shared paths and helpers for the trailer tools (plans/trailer/tooling.md).

Nothing here touches the game, the pack or the mods: the tools read pictures and clips and write into build/trailer/.
"""
import glob
import os
import shutil
import subprocess

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
OUT = os.path.join(ROOT, 'build', 'trailer')
FONT_DIR = os.path.join(ROOT, 'modules', 'hud', 'src', 'main', 'resources', 'assets', 'ascension_hud', 'font')
FONT_SEMIBOLD = os.path.join(FONT_DIR, 'barlow_semibold.ttf')  # SIL Open Font License 1.1, OFL-Barlow.txt beside it
FONT_REGULAR = os.path.join(FONT_DIR, 'barlow_regular.ttf')

W, H, FPS = 1920, 1080, 60

# The palette of the pack's art (the logo scripts and the HUD): deep space, cream text, brass and teal accents.
SPACE_TOP = (4, 6, 18)
SPACE_BOTTOM = (22, 30, 70)
CREAM = (246, 238, 214)
BRASS = (205, 168, 80)
TEAL = (96, 224, 228)


def tool(name):
    """Finds ffmpeg or ffprobe: $FFMPEG_DIR, then PATH, then winget's install folder (Gyan.FFmpeg)."""
    env = os.environ.get('FFMPEG_DIR')
    if env and os.path.exists(os.path.join(env, name + '.exe')):
        return os.path.join(env, name + '.exe')
    found = shutil.which(name)
    if found:
        return found
    pattern = os.path.join(os.environ.get('LOCALAPPDATA', ''), 'Microsoft', 'WinGet', 'Packages', 'Gyan.FFmpeg*', '*', 'bin', name + '.exe')
    hits = sorted(glob.glob(pattern))
    if hits:
        return hits[-1]
    raise SystemExit(name + ' not found: install it (winget install Gyan.FFmpeg) or set FFMPEG_DIR')


def run(args):
    """Runs a command, printing it first; stops the script on failure."""
    print('>', ' '.join('"%s"' % a if ' ' in str(a) else str(a) for a in args))
    subprocess.run([str(a) for a in args], check=True)


def probe_duration(path):
    out = subprocess.run([tool('ffprobe'), '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', path],
                         check=True, capture_output=True, text=True).stdout.strip()
    return float(out)


def ensure_out(*parts):
    path = os.path.join(OUT, *parts)
    os.makedirs(path, exist_ok=True)
    return path
