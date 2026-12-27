"""Mero Explorer launcher icon: his artwork straight on white.

No plate, no card, no shadow: the folder art itself, whole, on the artwork's own white, sized to
sit inside the adaptive safe zone so no launcher shape cuts it. Nothing cropped, redrawn or
recoloured.
"""
from PIL import Image, ImageChops, ImageDraw

SRC = "/downloads/92078-2fc4c2d1-cbd77302.jpg"
RES = "/workspace/mero-explorer/app/src/main/res"
SAFE = 0.611                       # the 66dp safe circle as a fraction of the 108dp canvas
ART_SHARE = 0.92                   # the art's share of the safe zone
PLATE = (255, 255, 255)

im = Image.open(SRC).convert("RGB")

# The art only: the coloured folder, not its card, its frame or its shadow.
white = ImageChops.difference(im, Image.new("RGB", im.size, PLATE)).convert("L")
box = white.point(lambda v: 255 if v > 60 else 0).getbbox()
if box is None:
    box = (0, 0, im.width, im.height)
pad = round(max(box[2] - box[0], box[3] - box[1]) * 0.02)
art = im.crop((max(0, box[0] - pad), max(0, box[1] - pad),
               min(im.width, box[2] + pad), min(im.height, box[3] + pad)))
# Square it on white by padding, never by cropping: the art must stay whole.
side = max(art.width, art.height)
square = Image.new("RGB", (side, side), PLATE)
square.paste(art, ((side - art.width) // 2, (side - art.height) // 2))
art = square


def adaptive(canvas):
    size = max(1, round(canvas * SAFE * ART_SHARE))
    scaled = art.resize((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.paste(scaled, ((canvas - size) // 2, (canvas - size) // 2))
    return out


def legacy(canvas, round_mask=False):
    size = max(1, round(canvas * 0.86))
    scaled = art.resize((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), PLATE + (255,))
    out.paste(scaled, ((canvas - size) // 2, (canvas - size) // 2))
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

print("art box", box, "art side", side, "safe", SAFE, "share", ART_SHARE)
