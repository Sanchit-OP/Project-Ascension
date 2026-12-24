"""One picture with the three looks side by side, for a phone held sideways: big pictures, few words."""
import os

from PIL import Image

import kit as k

LOOKS = (('gate', '1', 'The Gate'), ('light', '2', 'First Light'), ('chart', '3', 'The Chart'))
ROWS = (('loading', 'Loading'), ('title', 'Title'), ('worlds', 'Worlds'), ('pause', 'Paused'))


def main():
    cw, ch, gap, head, tag = 800, 450, 18, 150, 58
    size = (cw * 3 + gap * 4, head + (ch + tag) * 4 + gap)
    ui = k.Ui(size)
    for c, (look, num, label) in enumerate(LOOKS):
        x = gap + c * (cw + gap)
        ui.disc(x + 52, head / 2 + 4, 44, (255, 255, 255))
        ui.text(x + 52, head / 2 + 4, num, 66, (14, 16, 22), bold=True, anchor='m')
        ui.text(x + 118, head / 2 + 4, label, 78, (255, 255, 255), bold=True)
    for r, (screen, label) in enumerate(ROWS):
        y = head + r * (ch + tag)
        ui.text(gap + 4, y + tag / 2 - 4, label, 38, (176, 184, 200))
    out = ui.over(Image.new('RGB', size, (14, 16, 22)))
    for c, (look, _, _) in enumerate(LOOKS):
        for r, (screen, _) in enumerate(ROWS):
            im = Image.open(os.path.join(k.OUT, look, screen + '.png')).convert('RGB').resize((cw, ch), Image.LANCZOS)
            out.paste(im, (gap + c * (cw + gap), head + r * (ch + tag) + tag - 6))
    path = os.path.join(k.OUT, 'three-looks.png')
    out.save(path, optimize=True)
    return os.path.relpath(path, k.ROOT)
