# -*- coding: utf-8 -*-
"""Сборка иконки «Важные даты» (вариант «Карточка») в ресурсы Android.

Пишет:
  res/drawable/ic_launcher_background.xml   — градиентный фон (108x108)
  res/drawable/ic_launcher_foreground.xml   — карточка записи (108x108)
  res/drawable/ic_launcher_monochrome.xml   — версия для тематических иконок
  res/mipmap-*/ic_launcher.webp             — обычная иконка (squircle)
  res/mipmap-*/ic_launcher_round.webp       — круглая иконка
  app/src/main/ic_launcher-playstore.png    — 512x512 для магазина
  out/icons/final-icon.png                  — превью результата
"""
import os
import shutil
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
MAIN = os.path.join(ROOT, "app", "src", "main")
HERE = os.path.join(ROOT, "out", "icons")
os.makedirs(HERE, exist_ok=True)

SS = 4

# --- палитра ---
BG_TOP = (116, 134, 127)     # #74867F
BG_BOT = (62, 79, 73)        # #3E4F49
CARD = (251, 250, 246)       # #FBFAF6
INK = (70, 88, 82)           # #465852  точка и полоса счёта
TITLE = (219, 214, 202)      # #DBD6CA
BAR = (233, 229, 220)        # #E9E5DC

# --- геометрия в единицах адаптивной иконки (viewport 108x108) ---
# Контент держим в безопасной зоне: видимая область 72x72, маска-круг радиус 36.
CARD_BOX = (28.0, 31.0, 80.0, 77.0)
CARD_R = 7.5
DOT = (36.5, 40.5, 3.4)
TITLE_BAR = (42.0, 37.5, 72.0, 43.5, 3.0)
BAR_A = (33.5, 50.0, 51.0, 56.0, 3.0)
BAR_B = (55.0, 50.0, 65.5, 56.0, 3.0)
PILL = (33.5, 63.0, 67.5, 70.5, 3.75)

# Множитель: адаптивная иконка показывает центральные 72 из 108,
# поэтому для обычных PNG рисунок увеличиваем в 108/72 = 1.5 раза.
LEGACY_ZOOM = 108.0 / 72.0

# Запас от края маски (круглая маска на телефоне не должна резать углы карточки).
FG_SCALE = 0.93


def T(v):
    return 54.0 + (v - 54.0) * FG_SCALE


def TB(box):
    return (T(box[0]), T(box[1]), T(box[2]), T(box[3])) + tuple(box[4:])


def TR(r):
    return r * FG_SCALE


def geom():
    """Та же геометрия, но сжатая к центру — одна на XML и на PNG."""
    return dict(
        card=TB(CARD_BOX),
        card_r=TR(CARD_R),
        dot=(T(DOT[0]), T(DOT[1]), TR(DOT[2])),
        title=TB(TITLE_BAR),
        bar_a=TB(BAR_A),
        bar_b=TB(BAR_B),
        pill=TB(PILL),
    )


def rr_path(x0, y0, x1, y1, r):
    # радиус не может быть больше половины меньшей стороны, иначе дуги
    # разворачиваются и контур самопересекается
    r = min(r, (x1 - x0) / 2.0, (y1 - y0) / 2.0)
    return (
        "M%.2f,%.2f H%.2f A%.2f,%.2f 0 0 1 %.2f,%.2f "
        "V%.2f A%.2f,%.2f 0 0 1 %.2f,%.2f H%.2f "
        "A%.2f,%.2f 0 0 1 %.2f,%.2f V%.2f "
        "A%.2f,%.2f 0 0 1 %.2f,%.2f Z"
        % (
            x0 + r, y0, x1 - r, r, r, x1, y0 + r,
            y1 - r, r, r, x1 - r, y1, x0 + r,
            r, r, x0, y1 - r, y0 + r,
            r, r, x0 + r, y0,
        )
    )


def circle_path(cx, cy, r):
    return (
        "M%.2f,%.2f A%.2f,%.2f 0 1 1 %.2f,%.2f A%.2f,%.2f 0 1 1 %.2f,%.2f Z"
        % (cx - r, cy, r, r, cx + r, cy, r, r, cx - r, cy)
    )


def hexc(rgb):
    return "#FF%02X%02X%02X" % rgb


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("xml ", os.path.relpath(path, ROOT))


VECTOR_HEAD = """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
"""


def build_xml():
    # фон: диагональный градиент
    bg = VECTOR_HEAD + """    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0" android:startY="0"
                android:endX="108" android:endY="108"
                android:startColor="%s"
                android:endColor="%s" />
        </aapt:attr>
    </path>
</vector>
""" % (hexc(BG_TOP), hexc(BG_BOT))

    g = geom()
    parts = [
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (rr_path(*g["card"], g["card_r"]), hexc(CARD)),
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (circle_path(*g["dot"]), hexc(INK)),
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (rr_path(*g["title"]), hexc(TITLE)),
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (rr_path(*g["bar_a"]), hexc(BAR)),
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (rr_path(*g["bar_b"]), hexc(BAR)),
        "    <path android:pathData=\"%s\" android:fillColor=\"%s\" />"
        % (rr_path(*g["pill"]), hexc(INK)),
    ]
    fg = VECTOR_HEAD + "\n".join(parts) + "\n</vector>\n"

    # монохром: контур карточки + точка + полоса
    mono_parts = [
        "    <path android:pathData=\"%s\" android:fillColor=\"#00000000\" "
        "android:strokeColor=\"#FFFFFFFF\" android:strokeWidth=\"3.6\" />"
        % rr_path(*g["card"], g["card_r"]),
        "    <path android:pathData=\"%s\" android:fillColor=\"#FFFFFFFF\" />"
        % circle_path(g["dot"][0], g["dot"][1], g["dot"][2] + 0.8),
        "    <path android:pathData=\"%s\" android:fillColor=\"#FFFFFFFF\" />"
        % rr_path(*g["pill"]),
    ]
    mono = VECTOR_HEAD + "\n".join(mono_parts) + "\n</vector>\n"

    write(os.path.join(RES, "drawable", "ic_launcher_background.xml"), bg)
    write(os.path.join(RES, "drawable", "ic_launcher_foreground.xml"), fg)
    write(os.path.join(RES, "drawable", "ic_launcher_monochrome.xml"), mono)


def adaptive_xml():
    return """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>
</adaptive-icon>
"""


# ---------- рендер ----------

def gradient(size):
    img = Image.new("RGB", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x / size * 0.5 + y / size * 0.5)
            px[x, y] = tuple(int(BG_TOP[i] + (BG_BOT[i] - BG_TOP[i]) * t) for i in range(3))
    return img


def rr(d, box, r, fill):
    d.rounded_rectangle([v * SS for v in box], radius=r * SS, fill=fill)


def compose(size):
    """Фон + карточка в том виде, как их увидит пользователь."""
    s = size * SS
    img = gradient(s)
    d = ImageDraw.Draw(img)
    g = geom()
    z = s * LEGACY_ZOOM / 108.0

    def m(v):          # координата в системе 108 → пиксели с масштабом 1.5
        return (v - 54.0) * (s * LEGACY_ZOOM) / 108.0 + s / 2.0

    def box(b):
        return (m(b[0]), m(b[1]), m(b[2]), m(b[3]))

    d.rounded_rectangle(box(g["card"]), radius=g["card_r"] * z, fill=CARD)
    d.ellipse(
        (m(g["dot"][0]) - g["dot"][2] * z, m(g["dot"][1]) - g["dot"][2] * z,
         m(g["dot"][0]) + g["dot"][2] * z, m(g["dot"][1]) + g["dot"][2] * z),
        fill=INK,
    )
    for key, color in (("title", TITLE), ("bar_a", BAR), ("bar_b", BAR), ("pill", INK)):
        b = g[key]
        d.rounded_rectangle(box(b), radius=b[4] * z, fill=color)
    return img.resize((size, size), Image.LANCZOS)


def mask(img, kind):
    n = img.size[0]
    m = Image.new("L", (n, n), 0)
    md = ImageDraw.Draw(m)
    if kind == "circle":
        md.ellipse((0, 0, n - 1, n - 1), fill=255)
    else:
        md.rounded_rectangle((0, 0, n - 1, n - 1), radius=n * 0.235, fill=255)
    out = img.convert("RGBA")
    out.putalpha(m)
    return out


DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def build_raster():
    for dpi, size in DENSITIES.items():
        folder = os.path.join(RES, "mipmap-" + dpi)
        os.makedirs(folder, exist_ok=True)
        base = compose(size)
        for name, kind in (("ic_launcher.webp", "squircle"), ("ic_launcher_round.webp", "circle")):
            path = os.path.join(folder, name)
            mask(base, kind).save(path, "WEBP", lossless=True, quality=100, method=6)
        print("img ", os.path.relpath(os.path.join(folder, "ic_launcher.webp"), ROOT))

    play = compose(512)
    play.save(os.path.join(MAIN, "ic_launcher-playstore.png"), "PNG")
    print("img ", os.path.join("app", "src", "main", "ic_launcher-playstore.png"))

    preview = mask(compose(512), "squircle")
    preview.save(os.path.join(HERE, "final-icon.png"), "PNG")
    print("img ", "out/icons/final-icon.png")


def build_adaptive_xml():
    text = adaptive_xml()
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        write(os.path.join(RES, "mipmap-anydpi-v26", name), text)


def cleanup():
    """Старые растровые слои foreground больше не нужны."""
    for dpi in DENSITIES:
        p = os.path.join(RES, "mipmap-" + dpi, "ic_launcher_foreground.webp")
        if os.path.exists(p):
            os.remove(p)
            print("del ", os.path.relpath(p, ROOT))


if __name__ == "__main__":
    build_xml()
    build_adaptive_xml()
    build_raster()
    cleanup()
    print("готово")
