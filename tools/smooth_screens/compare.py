"""Old beside new, on one sheet that fits a phone: design/smooth-screens/old-and-new.png, and the new pages alone beside it.

    python tools/smooth_screens/compare.py

Reads the pictures that check.py left in run/client/screenshots.
"""
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SHOTS = os.path.join(ROOT, 'run', 'client', 'screenshots')
OUT = os.path.join(ROOT, 'design', 'smooth-screens')
FONTS = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources', 'assets', 'ascension_combat', 'font', 'smooth')
# title, old, new, the part of a 1920 x 1080 picture to show
ROWS = [('Rune page', 'runes-old', 'portrait-runes', (152, 84, 1768, 992)), ('Skill page', 'skills-old', 'portrait-skills', (152, 84, 1768, 992)),
        ('Enchantment Library, its page', 'library-old-picked', 'library-new-picked', (330, 72, 1590, 1012)),
        ('Enchantment Library, its block', 'block-old-near', 'block-new-near', (152, 84, 1768, 992)),
        ('Stats', 'sheet-old', 'portrait-sheet', (152, 110, 1768, 1060))]
ALONE = ['portrait-runes', 'runes-card', 'runes-changed', 'portrait-skills', 'skills-card', 'library-new-picked', 'block-new-near', 'block-new-row', 'block-new-above',
         'block-new-night', 'portrait-sheet']


def shot(name):
    return Image.open(os.path.join(SHOTS, 'page-%s.png' % name)).convert('RGB')


def main():
    os.makedirs(os.path.join(OUT, 'in-game'), exist_ok=True)
    big = ImageFont.truetype(os.path.join(FONTS, 'barlow_semibold.ttf'), 40)
    small = ImageFont.truetype(os.path.join(FONTS, 'barlow_regular.ttf'), 26)
    wide, gap = 530, 10
    heights = [round(wide * (b[3] - b[1]) / (b[2] - b[0])) for *_, b in ROWS]
    sheet = Image.new('RGB', (1080, 60 + sum(h + 74 for h in heights)), (9, 13, 24))
    draw = ImageDraw.Draw(sheet)
    draw.text((gap + wide / 2, 34), 'Before', (170, 180, 198), small, 'mm')
    draw.text((1080 - gap - wide / 2, 34), 'Now', (255, 190, 112), small, 'mm')
    y = 56
    for (title, old, new, box), high in zip(ROWS, heights):
        draw.text((gap, y + 32), title, (246, 244, 238), big, 'lm')
        for name, x in ((old, gap), (new, 1080 - gap - wide)):
            sheet.paste(shot(name).crop(box).resize((wide, high), Image.LANCZOS), (x, y + 62))
        y += high + 74
    sheet.save(os.path.join(OUT, 'old-and-new.png'), optimize=True)
    for name in ALONE:
        shot(name).save(os.path.join(OUT, 'in-game', name.replace('-new', '').replace('portrait-', '') + '.jpg'), quality=90)


if __name__ == '__main__':
    main()
