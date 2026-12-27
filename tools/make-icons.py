#!/usr/bin/env python3
"""Draws Riptide's three launcher icons from one description and writes every file made from them.

  default  light background, teal waves, white Home                     (ic_launcher, "Light")
  alt      teal background, white waves, teal Home                      (ic_launcher_alt, "Dark")
  beach    sand, a Home carved into it, and a blue wave lying over it    (ic_launcher_beach, "Beach")

Written: the adaptive icon layers as vector drawables, the PNG icons for everything that cannot show an adaptive
icon, the quick settings tile, and the pictures in docs/. There is no themed (one-colour) layer on purpose: the
icon is meant to look like one of these three.
Needs Python with Pillow and rsvg-convert. Usage: tools/make-icons.py
"""
import re
import subprocess
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'app/src/main/res'

# All in the 108 x 108 space of an adaptive icon; what is always seen is the circle of radius 33 around 54, 54.
# The bottom edge rising in one broad wave whose middle is the middle of the icon.
WAVE = 'M0,108 L0,78 C8,78 13,77 18,73 C32,62 36,36 54,36 C72,36 76,62 90,73 C95,77 100,78 108,78 L108,108 Z'
# A second, lower wave behind it, leaning to the right.
BACK = 'M0,108 L0,70 C14,70 22,66 32,58 C42,50 52,44 64,44 C80,44 88,60 108,62 L108,108 Z'
# Material Icons Rounded "home" (Apache-2.0), 24 x 24, its picture centred on 12, 11.7.
HOME_24 = ('M10 19v-5h4v5c0 .55.45 1 1 1h3c.55 0 1-.45 1-1v-7h1.7c.46 0 .68-.57.33-.87L12.67 3.6c-.38-.34-.96-.34-1.34 0'
           'l-8.36 7.53c-.34.3-.13.87.33.87H5v7c0 .55.45 1 1 1h3c.55 0 1-.45 1-1z')

TEAL_LIGHT, TEAL, TEAL_DARK, MINT, WHITE = '#26A69A', '#00796B', '#00695C', '#E0F2F1', '#FFFFFF'
BACK_ALPHA = 0.32
# The beach: dry sand, the darker sand of what is carved into it, and the sea, which lets the carving show through.
SAND_LIGHT, SAND, CARVED = '#F8E7B9', '#EBCB86', '#8A5A14'
SEA_LIGHT, SEA_DARK = '#4FC3F7', '#0277BD'
# Shallow and clear at the crest, deep further down. The carving is drawn under the water and once more, faintly,
# over it, so that it stays the darker sand it is and is still seen to lie under the wave.
SEA_TOP_ALPHA, SEA_DEEP_ALPHA, SEA_BACK_ALPHA, CARVED_OVER_ALPHA = 0.4, 0.9, 0.28, 0.5


def place(path, scale, cx, cy, ox=12.0, oy=11.7):
    """The path scaled and moved so that its point ox, oy lands on cx, cy, with no transform left to apply."""
    out = []
    for cmd, args in re.findall(r'([MmLlHhVvCcZz])([^MmLlHhVvCcZz]*)', path):
        n = [float(v) for v in re.findall(r'-?(?:\d+\.?\d*|\.\d+)', args)]
        if cmd in 'Zz':
            out.append('Z')
        elif cmd == 'H':
            out.append('H' + ' '.join(f'{(v - ox) * scale + cx:.2f}' for v in n))
        elif cmd == 'V':
            out.append('V' + ' '.join(f'{(v - oy) * scale + cy:.2f}' for v in n))
        elif cmd.isupper():
            out.append(cmd + ' '.join(f'{(v - (ox, oy)[i % 2]) * scale + (cx, cy)[i % 2]:.2f}' for i, v in enumerate(n)))
        else:
            out.append(cmd + ' '.join(f'{v * scale:.2f}' for v in n))
    return ''.join(out)


HOME = place(HOME_24, 1.2, 54, 54)


HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/make-icons.py. Change it there. -->\n'
VECTOR = ('<vector xmlns:android="http://schemas.android.com/apk/res/android"{aapt}\n'
          '    android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{view}" android:viewportHeight="{view}">\n'
          '{body}</vector>\n')
AAPT = '\n    xmlns:aapt="http://schemas.android.com/aapt"'


def vector(body, size=108, view=108, aapt=False):
    return HEAD + VECTOR.format(aapt=AAPT if aapt else '', size=size, view=view, body=body)


def flat(color, d, alpha=None, even_odd=False):
    a = f' android:fillAlpha="{alpha}"' if alpha is not None else ''
    e = ' android:fillType="evenOdd"' if even_odd else ''
    return f'    <path android:fillColor="{color}"{a}{e} android:pathData="{d}" />\n'


def argb(color, alpha):
    """#RRGGBB and an opacity as Android's #AARRGGBB."""
    return f'#{round(alpha * 255):02X}{color[1:]}'


def shaded(d, a, b, x0, y0, x1, y1, alpha=None):
    f_alpha = f' android:fillAlpha="{alpha}"' if alpha is not None else ''
    return (f'    <path{f_alpha} android:pathData="{d}">\n        <aapt:attr name="android:fillColor">\n'
            f'            <gradient android:type="linear" android:startX="{x0}" android:startY="{y0}" android:endX="{x1}" '
            f'android:endY="{y1}" android:startColor="{a}" android:endColor="{b}" />\n        </aapt:attr>\n    </path>\n')


FULL = 'M0,0h108v108h-108z'

DRAWABLES = {
    'ic_launcher_background': vector(flat(MINT, FULL)),
    'ic_launcher_foreground': vector(
        flat(TEAL, BACK, BACK_ALPHA) + shaded(WAVE, TEAL_LIGHT, TEAL_DARK, 18, 36, 90, 90) + flat(WHITE, HOME), aapt=True),
    'ic_launcher_alt_background': vector(shaded(FULL, TEAL_LIGHT, TEAL_DARK, 18, 18, 90, 90), aapt=True),
    'ic_launcher_alt_foreground': vector(flat(WHITE, BACK, BACK_ALPHA) + flat(WHITE, WAVE) + flat(TEAL, HOME)),
    'ic_launcher_beach_background': vector(shaded(FULL, SAND_LIGHT, SAND, 18, 18, 90, 90), aapt=True),
    'ic_launcher_beach_foreground': vector(
        flat(CARVED, HOME) + flat(SEA_LIGHT, BACK, SEA_BACK_ALPHA)
        + shaded(WAVE, argb(SEA_LIGHT, SEA_TOP_ALPHA), argb(SEA_DARK, SEA_DEEP_ALPHA), 54, 36, 54, 92)
        + flat(CARVED, HOME, CARVED_OVER_ALPHA), aapt=True),
    # One colour, for the quick settings tile and the notification: the wave with Home left open, the middle 72 of the 108.
    'ic_tile': vector(
        '    <group android:translateX="-18" android:translateY="-18">\n    '
        + flat(WHITE, WAVE + ' ' + HOME, even_odd=True) + '    </group>\n', size=24, view=72),
}

ADAPTIVE = (HEAD + '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <background android:drawable="@drawable/{n}_background" />\n'
            '    <foreground android:drawable="@drawable/{n}_foreground" />\n</adaptive-icon>\n')

SVG = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72"><defs>'
       '<linearGradient id="w" gradientUnits="userSpaceOnUse" x1="18" y1="36" x2="90" y2="90">'
       f'<stop offset="0" stop-color="{TEAL_LIGHT}"/><stop offset="1" stop-color="{TEAL_DARK}"/></linearGradient>'
       '<linearGradient id="b" gradientUnits="userSpaceOnUse" x1="18" y1="18" x2="90" y2="90">'
       f'<stop offset="0" stop-color="{TEAL_LIGHT}"/><stop offset="1" stop-color="{TEAL_DARK}"/></linearGradient>'
       '<linearGradient id="s" gradientUnits="userSpaceOnUse" x1="18" y1="18" x2="90" y2="90">'
       f'<stop offset="0" stop-color="{SAND_LIGHT}"/><stop offset="1" stop-color="{SAND}"/></linearGradient>'
       '<linearGradient id="o" gradientUnits="userSpaceOnUse" x1="54" y1="36" x2="54" y2="92">'
       f'<stop offset="0" stop-color="{SEA_LIGHT}" stop-opacity="{SEA_TOP_ALPHA}"/>'
       f'<stop offset="1" stop-color="{SEA_DARK}" stop-opacity="{SEA_DEEP_ALPHA}"/></linearGradient>'
       '<clipPath id="c"><circle cx="54" cy="54" r="36"/></clipPath></defs><g clip-path="url(#c)">{body}</g></svg>')

PICTURES = {
    'ic_launcher': SVG.replace('{body}', (
        f'<rect width="108" height="108" fill="{MINT}"/><path fill="{TEAL}" fill-opacity="{BACK_ALPHA}" d="{BACK}"/>'
        f'<path fill="url(#w)" d="{WAVE}"/><path fill="{WHITE}" d="{HOME}"/>')),
    'ic_launcher_alt': SVG.replace('{body}', (
        f'<rect width="108" height="108" fill="url(#b)"/><path fill="{WHITE}" fill-opacity="{BACK_ALPHA}" d="{BACK}"/>'
        f'<path fill="{WHITE}" d="{WAVE}"/><path fill="{TEAL}" d="{HOME}"/>')),
    'ic_launcher_beach': SVG.replace('{body}', (
        f'<rect width="108" height="108" fill="url(#s)"/><path fill="{CARVED}" d="{HOME}"/>'
        f'<path fill="{SEA_LIGHT}" fill-opacity="{SEA_BACK_ALPHA}" d="{BACK}"/>'
        f'<path fill="url(#o)" d="{WAVE}"/>'
        f'<path fill="{CARVED}" fill-opacity="{CARVED_OVER_ALPHA}" d="{HOME}"/>')),
}

DENSITIES = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}


def render(svg, size, target):
    with tempfile.NamedTemporaryFile('w', suffix='.svg') as f:
        f.write(svg)
        f.flush()
        # Four times the size and then down, for clean edges at 48 pixels.
        big = target.with_suffix('.big.png')
        subprocess.run(['rsvg-convert', '-w', str(size * 4), '-h', str(size * 4), f.name, '-o', str(big)], check=True)
    Image.open(big).resize((size, size), Image.LANCZOS).save(target, optimize=True)
    big.unlink()


def main():
    for name, xml in DRAWABLES.items():
        (RES / 'drawable' / f'{name}.xml').write_text(xml)
    for name in PICTURES:
        for suffix in ('', '_round'):
            (RES / 'mipmap-anydpi-v26' / f'{name}{suffix}.xml').write_text(ADAPTIVE.format(n=name))
            for density, size in DENSITIES.items():
                folder = RES / f'mipmap-{density}'
                folder.mkdir(exist_ok=True)
                render(PICTURES[name], size, folder / f'{name}{suffix}.png')
    (ROOT / 'docs').mkdir(exist_ok=True)
    render(PICTURES['ic_launcher'], 512, ROOT / 'docs/icon.png')
    render(PICTURES['ic_launcher_alt'], 512, ROOT / 'docs/icon-alt.png')
    render(PICTURES['ic_launcher_beach'], 512, ROOT / 'docs/icon-beach.png')


if __name__ == '__main__':
    main()
