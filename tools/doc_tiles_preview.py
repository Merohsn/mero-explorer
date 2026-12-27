"""A stand-in for DocIcon.compose, drawn with the same measurements, so the tiles can be looked at
before the APK is built. Not a device screenshot: the same geometry, drawn with PIL."""
from PIL import Image, ImageDraw, ImageFont
import subprocess, sys

CARD = (0xEF, 0xF1, 0xF5)
EDGE = (0xD9, 0xDD, 0xE5)
SHEET = (0xFF, 0xFF, 0xFF)
LINE = (0xD3, 0xD9, 0xE3)
FOLD = (0xE8, 0xEB, 0xF1)
PAGE_EDGE = (0xC7, 0xCD, 0xD8)

COLOURS = {
    "PDF": (0xD8, 0x34, 0x2A),
    "DOC": (0x2B, 0x57, 0x9A),
    "DOCX": (0x2B, 0x57, 0x9A),
    "XLSX": (0x1E, 0x72, 0x45),
    "PPTX": (0xC4, 0x41, 0x1C),
    "TXT": (0x5B, 0x62, 0x70),
    "JSON": (0x9A, 0x6A, 0x00),
}

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def font(size):
    try:
        return ImageFont.truetype(FONT_BOLD, size)
    except Exception:
        return ImageFont.load_default()


def compose(label, page, size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    s = float(size)

    d.rounded_rectangle([0, 0, s - 1, s - 1], radius=s * 0.16, fill=CARD,
                        outline=EDGE, width=max(1, int(round(s * 0.014))))

    left, top, right, bottom = s * 0.15, s * 0.08, s * 0.85, s * 0.62

    if page is not None:
        scale = (right - left) / page.width
        w, h = right - left, page.height * scale
        shot = page.resize((max(1, int(round(w))), max(1, int(round(h)))), Image.LANCZOS)
        box = (int(round(left)), int(round(top)), int(round(right)), int(round(bottom)))
        img.paste(shot.crop((0, 0, shot.width, min(shot.height, box[3] - box[1]))),
                  (box[0], box[1]))
        d.rectangle([left, top, right, bottom], outline=PAGE_EDGE, width=max(1, int(round(s * 0.014))))
    else:
        fold = (right - left) * 0.24
        d.polygon([(left, top), (right - fold, top), (right, top + fold),
                   (right, bottom), (left, bottom)], fill=SHEET, outline=PAGE_EDGE)
        d.polygon([(right - fold, top), (right - fold, top + fold), (right, top + fold)], fill=FOLD)
        height = max(1.5, (bottom - top) * 0.05)
        gap = (bottom - top) * 0.12
        startx, endx = left + (right - left) * 0.17, right - (right - left) * 0.17
        yy = top + gap * 1.6
        for i in range(4):
            line_end = startx + (endx - startx) * 0.55 if i == 3 else endx
            d.rounded_rectangle([startx, yy, line_end, yy + height], radius=height / 2, fill=LINE)
            yy += height + gap

    text = font(int(round(s * 0.20)))
    padh = s * 0.08
    tw = d.textlength(label, font=text)
    width = min(s * 0.88, tw + padh * 2)
    height = s * 0.26
    bl = (s - width) / 2
    bt = s * 0.66
    d.rounded_rectangle([bl, bt, bl + width, bt + height], radius=height * 0.3,
                        fill=COLOURS.get(label, (0x5B, 0x62, 0x70)))
    if tw > width - padh * 1.1:
        text = font(int(round(s * 0.20 * (width - padh * 1.1) / tw)))
        tw = d.textlength(label, font=text)
    d.text(((s - tw) / 2, bt + height / 2), label, font=text, fill=(255, 255, 255), anchor="lm")
    return img


def page_image(path, size):
    subprocess.run(["pdftoppm", "-f", "1", "-l", "1", "-r", "60", "-png", "-singlefile",
                    path, "/tmp/page1"], check=True)
    p = Image.open("/tmp/page1.png").convert("RGBA")
    longest = max(p.size)
    scale = size / longest
    return p.resize((max(1, int(p.width * scale)), max(1, int(p.height * scale))), Image.LANCZOS)


def main():
    pdf = page_image("/opt/noVNC/docs/rfbproto-3.8.pdf", 132)
    small = 132          # 44dp at 3x, the list row
    large = 450          # 150dp at 3x, the grid tile

    sheet = Image.new("RGBA", (1180, 760), (250, 250, 251, 255))
    d = ImageDraw.Draw(sheet)
    label_font = font(20)

    d.text((24, 18), "list row, 44dp (3x)", font=label_font, fill=(40, 40, 48))
    x = 24
    for lbl, pg in [("PDF", pdf), ("DOCX", None), ("XLSX", None), ("PPTX", None),
                    ("TXT", None), ("JSON", None)]:
        sheet.paste(compose(lbl, pg, small), (x, 48), compose(lbl, pg, small))
        x += small + 18

    d.text((24, 210), "grid tile, 150dp (3x)", font=label_font, fill=(40, 40, 48))
    x = 24
    for lbl, pg in [("PDF", pdf), ("DOCX", None), ("XLSX", None)]:
        tile = compose(lbl, pg, large)
        sheet.paste(tile, (x, 240), tile)
        x += large + 20

    d.text((24, 730), "same drawing code, same measurements; PIL stand-in for the app's Canvas",
           font=font(15), fill=(120, 120, 130))

    sheet.convert("RGB").save("/tmp/doctiles.png")
    print("wrote /tmp/doctiles.png")


main()
