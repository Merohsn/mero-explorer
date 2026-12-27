"""Mero Explorer launcher icon from his finished artwork.

The whole picture survives: it is placed in the adaptive foreground, scaled so the artwork
(its rounded card) sits inside the 66dp safe zone, on a background sampled from the artwork's
own white so the two meet invisibly. Nothing is cropped, redrawn or recoloured.
"""
from PIL import Image, ImageDraw

SRC = "/downloads/92078-2fc4c2d1-cbd77302.jpg"
RES = "/workspace/mero-explorer/app/src/main/res"
CARD = (288, 312, 1769, 1808)     # the artwork's card, measured on the file
PAD = 24                          # a ring of its own white so the edge meets the background
SAFE = 0.611                      # the 66dp safe circle as a fraction of the 108dp canvas

im = Image.open(SRC).convert("RGB")
background = im.getpixel((2, 2))
crop = (max(0, CARD[0] - PAD), max(0, CARD[1] - PAD),
        min(im.width, CARD[2] + PAD), min(im.height, CARD[3] + PAD))
pic = im.crop(crop)
card = max(CARD[2] - CARD[0], CARD[3] - CARD[1])

def adaptive(canvas):
    scale = (SAFE * canvas) / card
    w, h = max(1, round(pic.width * scale)), max(1, round(pic.height * scale))
    scaled = pic.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.paste(scaled, (round(canvas / 2 - w / 2), round(canvas / 2 - h / 2)))
    return out

def legacy(canvas, round_mask=False):
    scale = canvas / pic.width
    w, h = canvas, max(1, round(pic.height * scale))
    scaled = pic.resize((w, h), Image.LANCZOS)
    out = Image.new("RGB", (canvas, canvas), background)
    out.paste(scaled, (0, round(canvas / 2 - h / 2)))
    out = out.convert("RGBA")
    if round_mask:
        mask = Image.new("L", (canvas * 4, canvas * 4), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, canvas * 4 - 1, canvas * 4 - 1), fill=255)
        out.putalpha(mask.resize((canvas, canvas), Image.LANCZOS))
    return out

adaptive_sizes = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
legacy_sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

for d, c in adaptive_sizes.items():
    adaptive(c).save(f"{RES}/mipmap-{d}/ic_launcher_foreground.png")
for d, c in legacy_sizes.items():
    legacy(c).save(f"{RES}/mipmap-{d}/ic_launcher.png")
    legacy(c, True).save(f"{RES}/mipmap-{d}/ic_launcher_round.png")

print("background", background)
print("card", card, "crop", crop)
