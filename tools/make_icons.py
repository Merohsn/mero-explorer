from PIL import Image
import os, sys

CUT = "/downloads/mero-explorer-folder-cutout-cf1ef1e3.png"
BG = (241, 244, 248, 255)
RADIUS_PX = 688.0          # farthest opaque pixel from the cutout centre
RES = "/workspace/mero-explorer/app/src/main/res"

cut = Image.open(CUT).convert("RGBA")
bbox = cut.split()[3].getbbox()           # opaque bounds
content = cut.crop(bbox)
cw, ch = content.size

def compose_adaptive(canvas):
    scale = (0.30 * canvas) / RADIUS_PX
    w, h = max(1, round(cw * scale)), max(1, round(ch * scale))
    fg = content.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.paste(fg, (round(canvas / 2 - w / 2), round(canvas / 2 - h / 2)), fg)
    return out

def compose_legacy(canvas, round_mask=False):
    scale = (0.86 * 0.9 * canvas) / max(cw, ch)
    w, h = max(1, round(cw * scale)), max(1, round(ch * scale))
    fg = content.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), BG)
    out.paste(fg, (round(canvas / 2 - w / 2), round(canvas / 2 - h / 2)), fg)
    if round_mask:
        mask = Image.new("L", (canvas * 4, canvas * 4), 0)
        from PIL import ImageDraw
        ImageDraw.Draw(mask).ellipse((0, 0, canvas * 4 - 1, canvas * 4 - 1), fill=255)
        mask = mask.resize((canvas, canvas), Image.LANCZOS)
        out.putalpha(mask)
    return out

adaptive = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

for d, c in adaptive.items():
    p = f"{RES}/mipmap-{d}"
    os.makedirs(p, exist_ok=True)
    compose_adaptive(c).save(f"{p}/ic_launcher_foreground.png")
for d, c in legacy.items():
    p = f"{RES}/mipmap-{d}"
    compose_legacy(c).save(f"{p}/ic_launcher.png")
    compose_legacy(c, True).save(f"{p}/ic_launcher_round.png")

# a large preview on the light background for the About screen
compose_legacy(512).save("/workspace/mero-explorer/tools/preview-legacy-512.png")
compose_adaptive(432).save("/workspace/mero-explorer/tools/preview-adaptive-432.png")
print("done", cw, ch)
