import numpy as np
from PIL import Image, ImageDraw, ImageFont
FONT = "/home/claude/hoisly/infooo-main/app/src/main/res/font/hoisly_lock_clock.otf"
def glyph_mask(text, box, W, H, weight=0.0, ss=2):
    """Same idea as clockOutline + stretch: font digits (textSize 1000, optional stroke weight) fitted to box=(l,t,r,b)."""
    ft = ImageFont.truetype(FONT, 1000)
    big = Image.new("L", (3200, 1400), 0)
    d = ImageDraw.Draw(big)
    half = int(round(weight * 13)) if weight > 0 else 0
    d.text((100, 100), text, font=ft, fill=255, stroke_width=half)
    a = np.asarray(big)
    ys, xs = np.where(a > 127)
    ink = big.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    l, t, r, b = box
    ink = ink.resize(((r - l) * ss, (b - t) * ss), Image.LANCZOS)
    full = Image.new("L", (W * ss, H * ss), 0)
    full.paste(ink, (l * ss, t * ss))
    return np.asarray(full.resize((W, H), Image.LANCZOS)).astype(np.float32) / 255.0

def colon_dots(W, H, centers=((559,554),(559,974)), rx=33.0, ry=38.5, ss=2):
    """own oval colon dots (the reference dots are ovals, closer together than the font's colon)"""
    img = Image.new("L", (W*ss, H*ss), 0); d = ImageDraw.Draw(img)
    for cx, cy in centers:
        d.ellipse(((cx-rx)*ss,(cy-ry)*ss,(cx+rx)*ss,(cy+ry)*ss), fill=255)
    return np.asarray(img.resize((W,H), Image.LANCZOS)).astype(np.float32)/255.0

def clock_mask(box, W, H, weight=0.0):
    """digits from the font + oval colon dots (font colon removed between the 3 and the first 0)"""
    m = glyph_mask("23:00", box, W, H, weight)
    m[:, 497:625] = 0
    return np.maximum(m, colon_dots(W, H))
