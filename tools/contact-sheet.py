#!/usr/bin/env python3
"""Assemble des captures côte à côte. Usage : contact-sheet.py sortie.png capture1 [capture2 …] (noms dans docs/captures, sans .png). Demande Pillow."""
import pathlib, sys
from PIL import Image, ImageDraw

D = pathlib.Path(__file__).resolve().parent.parent / "docs/captures"
imgs = [Image.open(D / f"{n}.png").convert("RGB") for n in sys.argv[2:]]
G, R = 40, 44
sheet = Image.new("RGB", (sum(i.width for i in imgs) + G * (len(imgs) + 1), max(i.height for i in imgs) + 2 * G), "#C9C9C6")
x = G
for i in imgs:
    mask = Image.new("L", i.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, i.width - 1, i.height - 1), R, fill=255)
    sheet.paste(i, (x, G), mask)
    x += i.width + G
sheet.save(sys.argv[1], optimize=True)
