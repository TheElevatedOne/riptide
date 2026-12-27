#!/usr/bin/env python3
"""Checks a screenshot of a held swipe: the shape has to hang on the edge it was pulled out of.

Usage: shape-check.py FILE left|right|top|bottom X Y [DENSITY]

FILE is a raw screenshot (adb exec-out screencap), X and Y are where the finger came down. The screen under test is
the debug build's ImmersiveActivity, which has no black on it, and the shape is in the default colour, black.
Prints what is wrong and returns 1, or returns 0.
"""
import struct
import sys

from PIL import Image, ImageChops


def black(path):
    data = open(path, 'rb').read()
    w, h = struct.unpack('<II', data[:8])
    head = len(data) - w * h * 4  # 12 bytes up to Android 9, 16 after it
    image = Image.frombytes('RGBA', (w, h), data[head:])
    r, g, b, _ = [band.point(lambda v: 255 if v <= 2 else 0) for band in image.split()]
    return ImageChops.multiply(ImageChops.multiply(r, g), b)


def main():
    path, edge, x, y = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
    density = float(sys.argv[5]) if len(sys.argv) > 5 else 2.625
    mask = black(path)
    w, h = mask.size
    box = mask.getbbox()
    if box is None:
        return f'no shape on the {w}x{h} picture'
    left, top, right, bottom = box
    gap = {'left': left, 'top': top, 'right': w - right, 'bottom': h - bottom}[edge]
    if gap > 2:
        return f'the shape at {box} is {gap} px away from the {edge} edge of the {w}x{h} picture'
    depth = right - left if edge in ('left', 'right') else bottom - top
    if not 15 * density <= depth <= 150 * density:
        return f'the shape at {box} is {depth} px deep'
    lo, hi, finger = (top, bottom, y) if edge in ('left', 'right') else (left, right, x)
    if not lo < finger < hi:
        return f'the shape at {box} is not where the finger came down ({finger})'
    return None


if __name__ == '__main__':
    wrong = main()
    if wrong:
        print(wrong)
        sys.exit(1)
