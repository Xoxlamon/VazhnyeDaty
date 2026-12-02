# -*- coding: utf-8 -*-
"""Рендер вариантов иконки «Важные даты» в PNG (для выбора и для ресурсов)."""
import math
import os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(OUT), "out", "icons")
os.makedirs(OUT, exist_ok=True)

SAGE = (95, 116, 109)
SAGE_DEEP = (70, 88, 82)
CARD = (251, 250, 246)
MUTED = (219, 214, 202)
MUTED2 = (233, 229, 220)
ACCENT = (198, 219, 210)

SS = 4  # суперсэмплинг


def rounded(draw, box, r, fill):
    draw.rounded_rectangle(box, radius=r, fill=fill)


def dot(draw, cx, cy, r, fill):
    draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=fill)


def thick_arc(draw, cx, cy, r, start, end, w, fill):
    """Дуга постоянной толщины с круглыми торцами: сектор-кольцо + круги на концах."""
    half = w / 2.0
    steps = max(8, int(abs(end - start)))
    outer, inner = [], []
    for i in range(steps + 1):
        a = math.radians(start + (end - start) * i / steps)
        outer.append((cx + (r + half) * math.cos(a), cy + (r + half) * math.sin(a)))
        inner.append((cx + (r - half) * math.cos(a), cy + (r - half) * math.sin(a)))
    draw.polygon(outer + inner[::-1], fill=fill)
    for ang in (start, end):
        a = math.radians(ang)
        dot(draw, cx + r * math.cos(a), cy + r * math.sin(a), half, fill)


def grad_background(size):
    """Мягкий диагональный градиент от светлого sage к глубокому."""
    img = Image.new("RGB", (size, size))
    px = img.load()
    top, bot = (116, 134, 127), (62, 79, 73)
    for y in range(size):
        for x in range(size):
            t = (x / size * 0.35 + y / size * 0.65)
            px[x, y] = tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3))
    return img


def canvas(size):
    img = grad_background(size)
    return img, ImageDraw.Draw(img)


# ---------- варианты ----------

def concept_calendar(size):
    """Календарь с крупной точкой-«важной датой»."""
    img, d = canvas(size)
    s = size / 108.0
    # ушки
    rounded(d, (32 * s, 19 * s, 46 * s, 34 * s), 7 * s, CARD)
    rounded(d, (62 * s, 19 * s, 76 * s, 34 * s), 7 * s, CARD)
    # корпус
    rounded(d, (22 * s, 26 * s, 86 * s, 85 * s), 10 * s, CARD)
    # шапка-акцент
    rounded(d, (30 * s, 35 * s, 78 * s, 42 * s), 3.5 * s, MUTED)
    # сетка дней
    for row in range(2):
        for col in range(3):
            dot(d, (37 + col * 17) * s, (54 + row * 11) * s, 3.6 * s, MUTED)
    # важная дата
    dot(d, 54 * s, 73 * s, 9.5 * s, SAGE_DEEP)
    return img


def concept_arc(size):
    """Дуга времени с точкой на конце."""
    img, d = canvas(size)
    s = size / 108.0
    # 290° дуги, прорезь справа сверху
    thick_arc(d, 54 * s, 54 * s, 25 * s, -35, 255, 10 * s, CARD)
    # точка-«сейчас» на конце дуги
    a = math.radians(-35)
    dot(d, 54 * s + 25 * s * math.cos(a), 54 * s + 25 * s * math.sin(a), 11 * s, ACCENT)
    return img


def concept_card(size):
    """Карточка записи с точкой и полосами счёта."""
    img, d = canvas(size)
    s = size / 108.0
    rounded(d, (18 * s, 23 * s, 90 * s, 85 * s), 11 * s, CARD)
    dot(d, 32 * s, 39 * s, 4.5 * s, SAGE_DEEP)
    rounded(d, (40 * s, 35 * s, 78 * s, 43 * s), 4 * s, MUTED)
    rounded(d, (27 * s, 52 * s, 51 * s, 60 * s), 4 * s, MUTED2)
    rounded(d, (56 * s, 52 * s, 70 * s, 60 * s), 4 * s, MUTED2)
    rounded(d, (27 * s, 68 * s, 74 * s, 77 * s), 4.5 * s, SAGE_DEEP)
    return img


def concept_hourglass(size):
    """Песочница — время идёт."""
    img, d = canvas(size)
    s = size / 108.0
    d.polygon([(30 * s, 24 * s), (78 * s, 24 * s), (54 * s, 54 * s)], fill=CARD)
    d.polygon([(30 * s, 84 * s), (78 * s, 84 * s), (54 * s, 54 * s)], fill=CARD)
    dot(d, 54 * s, 69 * s, 7.5 * s, ACCENT)
    return img


CONCEPTS = [
    ("1. Календарь", concept_calendar),
    ("2. Дуга времени", concept_arc),
    ("3. Карточка", concept_card),
    ("4. Песочница", concept_hourglass),
]


def squircle_mask(size, radius_ratio=0.235):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size - 1, size - 1), radius=size * radius_ratio, fill=255
    )
    return mask


def render(fn, size):
    img = fn(size * SS).resize((size, size), Image.LANCZOS)
    img.putalpha(squircle_mask(size))
    return img


def main():
    big = 512
    for name, fn in CONCEPTS:
        img = render(fn, big)
        path = os.path.join(OUT, "preview-" + name.split(".")[0] + ".png")
        img.save(path)
        print("saved", path)

    # контактный лист
    cell, pad, label_h, small = 300, 28, 64, 64
    w = len(CONCEPTS) * (cell + pad) + pad
    h = pad + cell + label_h + small + pad + 16
    sheet = Image.new("RGB", (w, h), (246, 245, 242))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("C:/Windows/Fonts/seguisb.ttf", 26)
        font_small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 18)
    except OSError:
        font = font_small = ImageFont.load_default()

    for i, (name, fn) in enumerate(CONCEPTS):
        x = pad + i * (cell + pad)
        sheet.paste(render(fn, cell), (x, pad), render(fn, cell))
        d.text((x + cell / 2, pad + cell + 14), name, font=font, fill=(40, 44, 48), anchor="ma")
        # мелкие размеры для проверки читаемости
        sx = x
        for size in (small, 48):
            paste = render(fn, size)
            sheet.paste(paste, (sx, pad + cell + label_h), paste)
            sx += size + 14
        d.text((x, pad + cell + label_h + small + 6), "64 и 48 dp", font=font_small, fill=(120, 124, 128))

    out = os.path.join(OUT, "preview-sheet.png")
    sheet.save(out)
    print("saved", out)


if __name__ == "__main__":
    main()
