"""Builds the Play Store feature graphic (1024 x 500), in the look of the phone shots
(tools/store_shots.py; user, 2026-12-10: plain and type-led like the big ride and delivery apps'
store pages, not a centred tile): the logo's green as the page; on the left the mark and the name
small, then the line large, left-aligned; on the right the Today screen rising from the bottom edge
with round top corners. No frame, shadow or tilt.

usage: python3 tools/feature_graphic.py <folder with the raw shots> [out file]
Takes today.png from the raw shots (`python3 tools/verify/capture_docs.py store <folder>`).
Writes release/feature-graphic-1024x500.png and the fastlane copy. Needs Pillow; the mark is taken
from release/icon-512.png (tools/asusual_mark.py), so it is the store icon's drawing."""
import os
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = sys.argv[1]
OUTS = [sys.argv[2]] if len(sys.argv) > 2 else [
    os.path.join(ROOT, "release", "feature-graphic-1024x500.png"),
    os.path.join(ROOT, "fastlane", "metadata", "android", "en-US", "images", "featureGraphic.png"),
]
FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "lexend.ttf")
W, H = 1024, 500
SS = 2                                  # drawn at twice the size, then scaled down

GREEN = (0x2B, 0x6F, 0x52)              # the logo's tile (asusual-logo.zip)
WHITE = (0xFF, 0xFF, 0xFF)
PALE = (0xCF, 0xE8, 0xDB)

SIDE = 72                               # text inset
MARK_W = 40                             # the wave beside the name
HEAD = ["Track habits.", "Write notes."]
HEAD_SIZE, HEAD_LINE = 58, 68
SUB = "Alarms, widgets, insights. No ads, no account."
SCREEN_X, SCREEN_TOP, SCREEN_W, SCREEN_R = 618, 64, 330, 26
RAW_W, RAW_H, RAW_BAR = 1080, 2400, 110


def font(size, weight):
    f = ImageFont.truetype(FONT, size * SS)
    f.set_variation_by_axes([weight])
    return f


def mark(px, color):
    """The wave from release/icon-512.png, `px` wide, in [color], cropped to its own box."""
    icon = Image.open(os.path.join(ROOT, "release", "icon-512.png")).convert("L")
    lo, hi = icon.getpixel((4, 4)), icon.getextrema()[1]
    m = icon.point(lambda v: max(0, min(255, round((v - lo) * 255 / (hi - lo)))))
    m = m.crop(m.getbbox())
    m = m.resize((px, round(px * m.height / m.width)), Image.LANCZOS)
    out = Image.new("RGBA", m.size, color + (0,))
    out.putalpha(m)
    return out


img = Image.new("RGBA", (W * SS, H * SS), GREEN + (255,))
d = ImageDraw.Draw(img)

# The mark and the name, small, on one line.
name_f = font(30, 600)
wave = mark(MARK_W * SS, WHITE)
name_y = 92
img.alpha_composite(wave, (SIDE * SS, name_y * SS - wave.height // 2))
d.text(((SIDE + MARK_W + 14) * SS, name_y * SS), "Asusual", font=name_f, fill=WHITE, anchor="lm")

# The line, large.
y = 166
for line in HEAD:
    d.text((SIDE * SS, y * SS), line, font=font(HEAD_SIZE, 600), fill=WHITE, anchor="lt")
    y += HEAD_LINE
d.text((SIDE * SS, (y + 22) * SS), SUB, font=font(24, 400), fill=PALE, anchor="lt")

# The Today screen, without its status bar, running off the bottom edge.
raw = Image.open(os.path.join(RAW, "today.png")).convert("RGB").crop((0, RAW_BAR, RAW_W, RAW_H))
sw = SCREEN_W * SS
sh = round(sw * raw.height / raw.width)
visible = (H - SCREEN_TOP) * SS
scr = raw.resize((sw, sh), Image.LANCZOS).crop((0, 0, sw, visible))
r = SCREEN_R * SS
m = Image.new("L", (sw, visible + r), 0)
ImageDraw.Draw(m).rounded_rectangle((0, 0, sw - 1, visible + r - 1), r, fill=255)
img.paste(scr, (SCREEN_X * SS, SCREEN_TOP * SS), m.crop((0, 0, sw, visible)))

final = img.convert("RGB").resize((W, H), Image.LANCZOS)
for out in OUTS:
    final.save(out, optimize=True)
    print(out)
