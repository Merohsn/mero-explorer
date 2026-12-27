"""Mero Explorer launcher icon: his artwork whole on a white plate.

Same treatment as his MeroPDF icon: a white plate edge to edge, his artwork cut out of its own
card, centred, at 80% of the plate, corners rounded at 19% of its side, with a soft shadow under
it. Nothing is cropped, redrawn or recoloured.
"""
from PIL import Image, ImageDraw, ImageFilter

SRC = "/downloads/92078-2fc4c2d1-cbd77302.jpg"
RES = "/workspace/mero-explorer/app/src/main/res"
CARD = (288, 312, 1769, 1808)      # the artwork's own card, measured on the file
PLATE = (255, 255, 255)            # the white plate he asked for
SAFE = 0.611                       # the 66dp safe circle as a fraction of the 108dp canvas
CARD_SHARE = 0.80                  # the card's share of the plate, as in his MeroPDF icon
CORNER = 0.19                      # the card's corner radius as a share of its side

im = Image.open(SRC).convert("RGB")
pic = im.crop(CARD)
side = max(pic.width, pic.height)


def card(canvas_side, share):
    """His artwork as a rounded card with a soft shadow, on a transparent square."""
    size = max(1, round(canvas_side * share))
    art = pic.resize((size, size), Image.LANCZOS)
    radius = round(size * CORNER)

    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size * 4 - 1, size * 4 - 1), radius=radius * 4, fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)

    shadow = Image.new("RGBA", (canvas_side, canvas_side), (0, 0, 0, 0))
    shadow_mask = Image.new("L", (canvas_side, canvas_side), 0)
    offset = round(canvas_side * 0.02)
    ImageDraw.Draw(shadow_mask).rounded_rectangle(
        ((canvas_side - size) // 2, (canvas_side - size) // 2 + offset,
         (canvas_side + size) // 2, (canvas_side + size) // 2 + offset),
        radius=radius, fill=110)
    shadow_mask = shadow_mask.filter(ImageFilter.GaussianBlur(canvas_side * 0.02))
    shadow.putalpha(shadow_mask)

    out = Image.new("RGBA", (canvas_side, canvas_side), (0, 0, 0, 0))
    out.alpha_composite(shadow)
    art_rgba = art.convert("RGBA")
    art_rgba.putalpha(mask)
    out.alpha_composite(art_rgba, ((canvas_side - size) // 2, (canvas_side - size) // 2))
    return out


def adaptive(canvas):
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.alpha_composite(card(canvas, SAFE * CARD_SHARE))
    return out


def legacy(canvas, round_mask=False):
    out = Image.new("RGBA", (canvas, canvas), PLATE + (255,))
    out.alpha_composite(card(canvas, CARD_SHARE))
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

print("plate", PLATE, "card share", CARD_SHARE, "corner", CORNER)
