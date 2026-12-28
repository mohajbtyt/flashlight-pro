#!/usr/bin/env python3
"""Generates the launcher icon (adaptive vector layers and pre-Android-8 PNGs)."""
import pathlib

from PIL import Image, ImageDraw, ImageFilter

RES = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res"

BG_TOP, BG_BOTTOM = (22, 46, 98), (4, 8, 20)
BEAM = (34, 211, 238)
# Shapes on the 108x108 adaptive-icon grid, kept inside the central safe zone.
BEAM_POLY = [(45, 46), (35, 27), (42, 23), (54, 21), (66, 23), (73, 27), (63, 46)]
HEAD_POLY = [(40, 49), (68, 49), (68, 54), (62, 62), (46, 62), (40, 54)]
LENS_POLY = [(42, 45), (66, 45), (68, 49), (40, 49)]
BODY_POLY = [(46, 62), (62, 62), (62, 80), (59, 83), (49, 83), (46, 80)]
BUTTON_POLY = [(52, 66), (56, 66), (56, 74), (52, 74)]
SOLIDS = [(HEAD_POLY, "#E9F6FF"), (LENS_POLY, "#22D3EE"), (BODY_POLY, "#C3D6F2"), (BUTTON_POLY, "#2563EB")]


def path(points):
    return "M" + " L".join(f"{x},{y}" for x, y in points) + " Z"


def write_vectors():
    head = ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    xmlns:aapt="http://schemas.android.com/aapt"\n'
            '    android:width="108dp" android:height="108dp"\n'
            '    android:viewportWidth="108" android:viewportHeight="108">\n')

    def gradient(data, start, end, y1, y2):
        return (f'    <path android:pathData="{data}">\n'
                '        <aapt:attr name="android:fillColor">\n'
                '            <gradient android:type="linear" android:startX="54" android:endX="54"\n'
                f'                android:startY="{y1}" android:endY="{y2}"\n'
                f'                android:startColor="{start}" android:endColor="{end}" />\n'
                '        </aapt:attr>\n'
                '    </path>\n')

    background = head + gradient("M0,0h108v108h-108z", "#162E62", "#040814", 0, 108) + "</vector>\n"
    foreground = head + gradient(path(BEAM_POLY), "#0022D3EE", "#FF22D3EE", 20, 46)
    for points, color in SOLIDS:
        foreground += f'    <path android:pathData="{path(points)}" android:fillColor="{color}" />\n'
    foreground += "</vector>\n"
    mono = head + f'    <path android:pathData="{path(BEAM_POLY)}" android:fillColor="#80FFFFFF" />\n'
    for points in (HEAD_POLY, LENS_POLY, BODY_POLY):
        mono += f'    <path android:pathData="{path(points)}" android:fillColor="#FFFFFFFF" />\n'
    mono += "</vector>\n"
    for name, xml in (("ic_launcher_background", background), ("ic_launcher_foreground", foreground),
                      ("ic_launcher_monochrome", mono)):
        (RES / "drawable" / f"{name}.xml").write_text('<?xml version="1.0" encoding="utf-8"?>\n' + xml)
    (RES / "mipmap-anydpi-v26/ic_launcher.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
        '</adaptive-icon>\n')


def render(scale=12):
    size = 108 * scale
    image = Image.new("RGBA", (size, size))
    draw = ImageDraw.Draw(image)
    for y in range(size):
        t = y / (size - 1)
        draw.line([(0, y), (size, y)],
                  fill=tuple(round(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOTTOM)) + (255,))
    scaled = lambda pts: [(x * scale, y * scale) for x, y in pts]
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).polygon(scaled(BEAM_POLY), fill=255)
    fade = Image.new("L", (size, size), 0)
    fade_draw = ImageDraw.Draw(fade)
    for y in range(size):
        alpha = max(0.0, min(1.0, (y / scale - 20) / 26))
        fade_draw.line([(0, y), (size, y)], fill=round(255 * alpha))
    alpha = Image.composite(fade, Image.new("L", (size, size), 0), mask)
    beam = Image.new("RGBA", (size, size), BEAM + (0,))
    beam.putalpha(alpha)
    image.alpha_composite(beam.filter(ImageFilter.GaussianBlur(scale * 0.4)))
    draw = ImageDraw.Draw(image)
    for points, color in SOLIDS:
        draw.polygon(scaled(points), fill=color)
    return image


def write_pngs():
    # Legacy launchers show the icon as is, so crop to the visible 72dp and round it.
    full = render()
    icon = full.crop((18 * 12, 18 * 12, 90 * 12, 90 * 12))
    mask = Image.new("L", icon.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, icon.width - 1, icon.height - 1], radius=icon.width // 5, fill=255)
    icon.putalpha(mask)
    for density, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(exist_ok=True)
        icon.resize((px, px), Image.LANCZOS).save(folder / "ic_launcher.png", optimize=True)
    preview = RES.parents[3] / "docs/icon.png"
    preview.parent.mkdir(exist_ok=True)
    icon.resize((384, 384), Image.LANCZOS).save(preview, optimize=True)


if __name__ == "__main__":
    write_vectors()
    write_pngs()
