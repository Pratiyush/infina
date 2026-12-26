#!/usr/bin/env python3
"""Turn rendered poses into one sprite sheet with real pixels: poses matched in size and position by the
eye, one palette, transparent background. Prints the measurements Parrot.kt needs.
Usage: sprites.py FOLDER OUT.png  (needs Pillow and numpy)"""
import sys
from collections import deque
import numpy as np
from PIL import Image
# pose: (eye x, eye y, scale), measured on the 768 pixel renders. The flying bird was drawn smaller.
POSES = {"stand": (451, 150, 1), "blink": (451, 150, 1), "talk": (451, 150, 1), "fly": (520, 288, 1.33), "glide": (451, 150, 1)}
PIXEL = 7.0        # render pixels per sprite pixel
FEET_Y = 548       # where the feet touch, in the standing render
CENTRE_X = 390     # middle of the standing bird, so it does not jump when it turns round
folder, out = sys.argv[1:3]
W = 1600; OX, OY = W // 2 - CENTRE_X, 400
layers = {}
for p, (ex, ey, k) in POSES.items():
    im = Image.open(f"{folder}/n_{p}.png").convert("RGB")
    a = np.asarray(im).astype(int); light = a.min(axis=2) > 225; h, w = light.shape
    # Background is only the white reachable from the edge, so the white of the eye stays.
    bg = np.zeros_like(light); q = deque([(y, x) for y in range(h) for x in (0, w - 1)] + [(y, x) for x in range(w) for y in (0, h - 1)])
    while q:
        y, x = q.popleft()
        if 0 <= y < h and 0 <= x < w and light[y, x] and not bg[y, x]:
            bg[y, x] = True; q.extend(((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)))
    rgba = im.convert("RGBA"); rgba.putalpha(Image.fromarray((~bg * 255).astype(np.uint8)))
    rgba = rgba.resize((round(w * k), round(h * k)), Image.Resampling.NEAREST)
    canvas = Image.new("RGBA", (W, W)); canvas.paste(rgba, (OX + 451 - round(ex * k), OY + 150 - round(ey * k))); layers[p] = canvas
boxes = [l.getchannel("A").getbbox() for l in layers.values()]
top, bottom = min(b[1] for b in boxes) - 4, max(b[3] for b in boxes) + 4
half = max(max(W // 2 - b[0], b[2] - W // 2) for b in boxes) + 4
side = max(bottom - top, 2 * half); cell = round(side / PIXEL)
sheet = Image.new("RGBA", (cell * len(POSES), cell))
for i, l in enumerate(layers.values()):
    a = np.asarray(l); small = np.zeros((cell, cell, 4), np.uint8)
    for r in range(cell):
        for c in range(cell):
            y, x = int(top + r * PIXEL), int(W // 2 - side / 2 + c * PIXEL); b = a[max(y, 0):y + 7, max(x, 0):x + 7].reshape(-1, 4); m = b[:, 3] > 0
            if len(b) and m.mean() > 0.5: small[r, c] = [*np.median(b[m][:, :3], axis=0), 255]
    sheet.paste(Image.fromarray(small), (i * cell, 0))
rgb = sheet.convert("RGB").quantize(64, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert("RGB")
rgb.putalpha(sheet.getchannel("A")); rgb.save(out, optimize=True)
s = boxes[0]
print(f"{out} cell={cell} HEAD={(s[1] - top) / side:.3f} FEET={(OY + FEET_Y - top) / side:.3f} SIDE={(s[0] - (W / 2 - side / 2)) / side:.3f}")
