"""Paints the Rustjaw entity texture (128x128) and its emissive eye layer.

Everything is procedurally generated so the design is fully original:
rotted moss-brown felt, a cracked bone-white faceplate with oily tear streaks,
rusted iron antlers, steel teeth and an exposed endoskeleton under the tears.
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from geometry import TEX_W, TEX_H, iter_cubes, face_rects  # noqa: E402

rng = np.random.default_rng(1987)
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rustjaw", "textures", "entity")

tex = np.zeros((TEX_H, TEX_W, 4), dtype=np.float32)
eyes = np.zeros((TEX_H, TEX_W, 4), dtype=np.float32)


def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


FELT = [hexc("5c4631"), hexc("4e3b28"), hexc("66503a"), hexc("44331f")]
FELT_LIGHT = [hexc("9a8664"), hexc("8a7757"), hexc("a69270")]
BONE = [hexc("d9d1bc"), hexc("cfc6ae"), hexc("e3dccb"), hexc("c4b99d")]
METAL = [hexc("5b5f63"), hexc("4a4e52"), hexc("6d7175"), hexc("3d4044")]
RUST = [hexc("7a3f1d"), hexc("8e4a21"), hexc("5e2f17"), hexc("a3592a")]
BLACK = hexc("0b0a09")
STAIN = hexc("3b2a17")
OIL = hexc("1c1410")


def fill_noise(x, y, w, h, palette, grain=0.12):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            base = palette[rng.integers(len(palette))]
            jitter = 1.0 + rng.normal(0, grain)
            tex[yy, xx, :3] = np.clip(base * jitter, 0, 255)
            tex[yy, xx, 3] = 255


def px(x, y, color, alpha=1.0):
    if 0 <= x < TEX_W and 0 <= y < TEX_H:
        tex[y, x, :3] = tex[y, x, :3] * (1 - alpha) + color * alpha
        tex[y, x, 3] = 255


def darken(x, y, w, h, amount):
    tex[y:y + h, x:x + w, :3] *= (1 - amount)


def stains(x, y, w, h, count, color=STAIN, strength=0.55):
    for _ in range(count):
        sx, sy = x + rng.integers(w), y + rng.integers(h)
        r = rng.integers(1, 3)
        for yy in range(sy - r, sy + r + 1):
            for xx in range(sx - r, sx + r + 1):
                if x <= xx < x + w and y <= yy < y + h and rng.random() < 0.7:
                    px(xx, yy, color, strength * rng.uniform(0.5, 1.0))


def moth_holes(x, y, w, h, count):
    for _ in range(count):
        px(x + rng.integers(w), y + rng.integers(h), BLACK, 0.9)


def tear(x, y, w, h, cx, cy, rw, rh):
    """A ragged tear in the felt that exposes rusted endoskeleton + wires."""
    for yy in range(cy - rh, cy + rh + 1):
        for xx in range(cx - rw, cx + rw + 1):
            if not (x <= xx < x + w and y <= yy < y + h):
                continue
            d = ((xx - cx) / max(rw, 0.5)) ** 2 + ((yy - cy) / max(rh, 0.5)) ** 2
            if d < 1.0 + rng.uniform(-0.35, 0.2):
                c = METAL[rng.integers(len(METAL))] if rng.random() < 0.75 else RUST[rng.integers(len(RUST))]
                px(xx, yy, c * 0.8)
            elif d < 1.6 and rng.random() < 0.5:
                px(xx, yy, FELT_LIGHT[0] * 0.7)  # frayed edge
    # a wire
    if rw >= 1 and rh >= 2:
        wire = hexc("8a1c14") if rng.random() < 0.5 else hexc("a88a1c")
        for yy in range(cy - rh + 1, cy + rh):
            px(cx + (1 if yy % 3 == 0 else 0), yy, wire)


def rust_metal(x, y, w, h, rust_amount=0.45):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            c = RUST[rng.integers(len(RUST))] if rng.random() < rust_amount else METAL[rng.integers(len(METAL))]
            tex[yy, xx, :3] = c * (1 + rng.normal(0, 0.1))
            tex[yy, xx, 3] = 255


def bone(x, y, w, h):
    fill_noise(x, y, w, h, BONE, 0.06)
    # grime gradient towards the bottom
    for yy in range(y, y + h):
        t = (yy - y) / max(h - 1, 1)
        tex[yy, x:x + w, :3] *= (1 - 0.25 * t)
    stains(x, y, w, h, max(1, w * h // 14), STAIN, 0.35)


def crack(x0, y0, length, bounds, color=OIL):
    bx, by, bw, bh = bounds
    xx, yy = x0, y0
    for _ in range(length):
        if bx <= xx < bx + bw and by <= yy < by + bh:
            px(xx, yy, color, 0.85)
        xx += rng.choice([-1, 0, 1])
        yy += rng.choice([0, 1, 1])


def streak(x0, y0, length, bounds, color=OIL, alpha=0.6):
    bx, by, bw, bh = bounds
    for i in range(length):
        yy = y0 + i
        if bx <= x0 < bx + bw and by <= yy < by + bh:
            px(x0, yy, color, alpha * (1 - i / (length + 1)))


def felt(x, y, w, h, light=False):
    fill_noise(x, y, w, h, FELT_LIGHT if light else FELT, 0.12)
    stains(x, y, w, h, max(1, w * h // 18))
    moth_holes(x, y, w, h, max(0, w * h // 40))


# --------------------------------------------------------------- base pass
MATERIAL = {
    "skull": "felt", "neck": "metal", "snout": "bone", "upper_teeth": "teeth",
    "jaw": "bone", "lower_teeth": "teeth", "ear": "felt", "beam": "rust",
    "tine_a": "rust", "tine_b": "rust", "tine_c": "rust", "chest": "felt",
    "pelvis": "felt", "arm": "felt", "hand": "felt", "finger1": "metal",
    "finger2": "metal", "finger3": "metal", "finger4": "metal", "leg": "felt",
    "foot": "felt",
}

painted = set()
for chain, c in iter_cubes():
    key = (c["uv"], tuple(c["size"]))
    if key in painted:
        continue
    painted.add(key)
    mat = MATERIAL[c["name"]]
    for face, (x, y, w, h) in face_rects(c).items():
        if w <= 0 or h <= 0:
            continue
        if mat == "felt":
            felt(x, y, w, h)
        elif mat == "bone":
            bone(x, y, w, h)
        elif mat == "metal":
            rust_metal(x, y, w, h, 0.3)
        elif mat == "rust":
            rust_metal(x, y, w, h, 0.8)
        elif mat == "teeth":
            for xx in range(x, x + w):
                for yy in range(y, y + h):
                    c2 = METAL[2] * 1.25 if (xx - x) % 2 == 0 else METAL[3] * 0.7
                    if rng.random() < 0.25:
                        c2 = RUST[0]
                    tex[yy, xx, :3] = np.clip(c2, 0, 255)
                    tex[yy, xx, 3] = 255

# --------------------------------------------------------------- the face
skull = next(c for _, c in iter_cubes() if c["name"] == "skull")
fr = face_rects(skull)
fx, fy, fw, fh = fr["north"]  # 9 x 8 front of the head
bone(fx, fy, fw, fh)
# brow ridge shadow
darken(fx, fy, fw, 1, 0.35)
# hollow eye sockets (2x2, deep black) with a faint grimy rim
for ex in (fx + 1, fx + fw - 3):
    ey = fy + 2
    for (rx, ry) in ((ex - 1, ey), (ex + 2, ey), (ex, ey - 1), (ex + 1, ey - 1), (ex - 1, ey + 1), (ex + 2, ey + 1)):
        px(rx, ry, STAIN * 0.7, 0.35)
    for yy in range(ey, ey + 2):
        for xx in range(ex, ex + 2):
            px(xx, yy, BLACK)
    # oily tear streaks running down from the sockets
    streak(ex, ey + 2, 4, (fx, fy, fw, fh), OIL, 0.7)
    streak(ex + 1, ey + 2, 2, (fx, fy, fw, fh), OIL, 0.45)
    # pinprick pupils (inner lower corner) -> emissive layer
    pupil_x = ex + (1 if ex < fx + fw // 2 else 0)
    eyes[ey + 1, pupil_x] = (255, 246, 236, 255)
    tex[ey + 1, pupil_x, :3] = (235, 225, 210)
# cracks across the faceplate
crack(fx + 4, fy, 4, (fx, fy, fw, fh))
crack(fx + 7, fy + 4, 3, (fx, fy, fw, fh))
# chipped corner exposing metal
px(fx + fw - 1, fy, METAL[1]); px(fx + fw - 1, fy + 1, METAL[0]); px(fx + fw - 2, fy, RUST[2])

# sides/back of head are felt with a seam; top gets bald, worn patches
for face in ("west", "east", "south", "top"):
    x, y, w, h = fr[face]
    stains(x, y, w, h, 3, OIL, 0.4)
x, y, w, h = fr["top"]
tear(x, y, w, h, x + w // 2, y + h // 2, 2, 1)

# snout: bone with nostril holes and a dark muzzle line
snout = next(c for _, c in iter_cubes() if c["name"] == "snout")
sr = face_rects(snout)
x, y, w, h = sr["north"]
px(x + 2, y + 1, OIL, 0.8); px(x + 3, y + 1, OIL, 0.8)  # nostrils
crack(x + 3, y, 3, (x, y, w, h))
x, y, w, h = sr["top"]
crack(x + 2, y, 4, (x, y, w, h))
# underside of snout (visible when the jaw opens): dark, wet mouth
x, y, w, h = sr["bottom"]
fill_noise(x, y, w, h, [hexc("2a0d0a"), hexc("3b120d"), hexc("1d0806")], 0.15)

# jaw: top surface is the inside of the mouth
jaw = next(c for _, c in iter_cubes() if c["name"] == "jaw")
jr = face_rects(jaw)
x, y, w, h = jr["top"]
fill_noise(x, y, w, h, [hexc("2a0d0a"), hexc("3b120d"), hexc("1d0806")], 0.15)
x, y, w, h = jr["north"]
streak(x + 2, y, 2, (x, y, w, h), OIL, 0.6)

# --------------------------------------------------------------- body detail
chest = next(c for _, c in iter_cubes() if c["name"] == "chest")
cr = face_rects(chest)
x, y, w, h = cr["north"]
# lighter belly bib (mascot belly patch), stained
for yy in range(y + 3, y + h):
    for xx in range(x + 3, x + w - 3):
        tex[yy, xx, :3] = FELT_LIGHT[rng.integers(3)] * (1 + rng.normal(0, 0.1))
stains(x + 3, y + 3, w - 6, h - 3, 6, STAIN, 0.6)
# big ragged tear over the "heart" exposing endoskeleton
tear(x, y, w, h, x + 4, y + 4, 2, 2)
# tarnished brass name plate
for xx in range(x + 7, x + 10):
    px(xx, y + 2, hexc("7d6a2c"))
px(x + 8, y + 2, hexc("a38b3e"))
# rust drips from the collar
for i in range(4):
    streak(x + 2 + i * 3, y, rng.integers(2, 5), (x, y, w, h), RUST[0], 0.5)
x, y, w, h = cr["south"]
tear(x, y, w, h, x + w // 2, y + 5, 1, 3)  # back hatch torn open
for yy in range(y + 1, y + h - 1):
    px(x + w // 2, yy, METAL[2], 0.8)  # spine rod
x, y, w, h = cr["top"]
rust_metal(x + w // 2 - 1, y + 2, 2, 3, 0.4)  # neck socket

pelvis = next(c for _, c in iter_cubes() if c["name"] == "pelvis")
pr = face_rects(pelvis)
x, y, w, h = pr["north"]
tear(x, y, w, h, x + w - 3, y + 2, 1, 1)

for chain, c in iter_cubes():
    if c["name"] == "arm":
        ar = face_rects(c)
        x, y, w, h = ar["north"]
        tear(x, y, w, h, x + 1, y + 8, 1, 2)  # elbow
        x, y, w, h = ar["east"] if chain[-1]["name"].startswith("left") else ar["west"]
        tear(x, y, w, h, x + 2, y + 13, 1, 2)
    if c["name"] == "hand":
        hr = face_rects(c)
        x, y, w, h = hr["bottom"]
        rust_metal(x, y, w, h, 0.5)  # palm is bare metal
    if c["name"] == "leg":
        lr = face_rects(c)
        x, y, w, h = lr["north"]
        tear(x, y, w, h, x + 2, y + 7, 1, 2)  # knee piston
        # grime rising from the ground
        for yy in range(y + h - 5, y + h):
            darken(x, yy, w, 1, 0.08 * (yy - (y + h - 5)))
    if c["name"] == "foot":
        fr2 = face_rects(c)
        x, y, w, h = fr2["north"]
        for i in range(3):  # metal toe claws poking out
            px(x + 1 + i * 2 - (1 if w == 5 and i == 2 else 0), y + h - 1, METAL[2])

Image.fromarray(np.clip(tex, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, "rustjaw.png"))
Image.fromarray(np.clip(eyes, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, "rustjaw_eyes.png"))
print("textures written to", os.path.abspath(OUT))
