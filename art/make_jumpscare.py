"""Builds the jumpscare overlay textures + the reference/concept sheet.

* jumpscare_face.png   - Rustjaw lunging at the camera, jaw wide, lit from below
* jumpscare_glitch.png - red, channel-split, scan-sliced variant of the face
* static.png           - tileable TV static used by the STATIC style
* reference_sheet.png  - original concept/reference sheet (front, side, back, face)
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(__file__))
from render_preview import render  # noqa: E402

HERE = os.path.dirname(__file__)
OUT = os.path.join(HERE, "out")
GUI = os.path.join(HERE, "..", "src", "main", "resources", "assets", "rustjaw", "textures", "gui")
os.makedirs(OUT, exist_ok=True)
os.makedirs(GUI, exist_ok=True)
rng = np.random.default_rng(66)

LUNGE_POSE = {"head": (-0.42, 0.1, 0.2), "body": (0.35, 0, 0), "right_ear": (0, 0, -0.4), "left_ear": (0, 0, 0.3)}


def post_process(path, red=0.0, aberration=6, grain=0.10, vignette=0.85, bloom=True):
    im = Image.open(path).convert("RGB")
    a = np.asarray(im).astype(np.float32) / 255.0
    h, w, _ = a.shape
    if bloom:
        bright = np.clip((a.min(axis=2, keepdims=True) - 0.86) * 8, 0, 1) * np.ones(3)
        glow = np.asarray(Image.fromarray((bright * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(w / 60))).astype(np.float32) / 255
        glow2 = np.asarray(Image.fromarray((bright * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(w / 18))).astype(np.float32) / 255
        a = a + glow * 1.8 + glow2 * np.array([1.8, 0.2, 0.12]) * 1.6
    if red:
        lum = a.mean(axis=2, keepdims=True)
        a = a * (1 - red) + lum * np.array([1.5, 0.25, 0.2]) * red
    # chromatic aberration
    if aberration:
        r = np.roll(a[..., 0], aberration, axis=1)
        b = np.roll(a[..., 2], -aberration, axis=1)
        a = np.stack([r, a[..., 1], b], axis=2)
    # vignette
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.sqrt(((xx - w / 2) / (w / 2)) ** 2 + ((yy - h / 2) / (h / 2)) ** 2)
    a *= np.clip(1 - vignette * np.clip(d - 0.35, 0, None) ** 1.4, 0, 1)[..., None]
    # film grain
    a += rng.normal(0, grain, (h, w, 1))
    return np.clip(a, 0, 1)


# --- jumpscare face ---------------------------------------------------------
raw = os.path.join(OUT, "_lunge_raw.png")
render(raw, yaw=-14, pitch=2, jaw=1.1, size=1024, head_only=True,
       overrides=LUNGE_POSE, bg=(3, 1, 1), fov=58, light_dir=(0.15, -0.7, 0.7),
       dist_scale=0.6, ambient=0.1, center_offset=(0.0, 1.5, 0.0), rim=((-0.9, 0.1, 0.3), (0.8, 0.08, 0.04)))
face = post_process(raw, red=0.10, aberration=5, vignette=0.7)
face_img = Image.fromarray((face * 255).astype(np.uint8))
# slight motion blur toward the viewer (zoom blur) for the "lunge" feel
zoom = face_img
for s in (1.02, 1.04):
    big = face_img.resize((int(1024 * s), int(1024 * s)), Image.BILINEAR)
    off = (big.width - 1024) // 2
    zoom = Image.blend(zoom, big.crop((off, off, off + 1024, off + 1024)), 0.18)
zoom.save(os.path.join(GUI, "jumpscare_face.png"))

# --- glitch variant -----------------------------------------------------------
g = post_process(raw, red=0.75, aberration=22, grain=0.18, vignette=0.6)
gl = (g * 255).astype(np.uint8)
for _ in range(26):  # horizontal slice displacement
    y0 = rng.integers(0, 1000)
    hgt = rng.integers(4, 40)
    gl[y0:y0 + hgt] = np.roll(gl[y0:y0 + hgt], rng.integers(-90, 90), axis=1)
for _ in range(8):  # dead scanline bands
    y0 = rng.integers(0, 1010)
    gl[y0:y0 + rng.integers(2, 6)] = (gl[y0:y0 + 6].mean() * 0.2)
Image.fromarray(gl).save(os.path.join(GUI, "jumpscare_glitch.png"))

# --- TV static ----------------------------------------------------------------
st = rng.integers(0, 256, (512, 512)).astype(np.float32)
st = st * (0.75 + 0.25 * np.sin(np.arange(512) / 1.3)[:, None])  # faint scan lines
st_img = Image.fromarray(np.clip(st, 0, 255).astype(np.uint8)).convert("RGB")
st_img.save(os.path.join(GUI, "static.png"))

# --- reference sheet ------------------------------------------------------------
views = [("FRONT", -0.1, 4), ("3/4", -35, 6), ("SIDE", -90, 4), ("BACK", 180, 6)]
tiles = []
for label, yaw, pitch in views:
    p = os.path.join(OUT, f"_ref_{label.replace('/', '')}.png")
    render(p, yaw=yaw, pitch=pitch, jaw=0.0, size=420, bg=(22, 18, 16))
    tiles.append((label, Image.open(p)))
hp = os.path.join(OUT, "_ref_head.png")
render(hp, yaw=-22, pitch=2, jaw=0.7, size=420, head_only=True, bg=(22, 18, 16), overrides={"head": (0, 0, 0.18)})
tiles.append(("JAW / FACEPLATE", Image.open(hp)))
dp = os.path.join(OUT, "_ref_dark.png")
render(dp, yaw=-28, pitch=6, jaw=0.25, size=420, dark=True, bg=(3, 3, 4), light_dir=(0.1, -0.2, 0.9))
tiles.append(("IN THE DARK", Image.open(dp)))

sheet = Image.new("RGB", (3 * 440 + 20, 2 * 470 + 120), (12, 10, 9))
dr = ImageDraw.Draw(sheet)
try:
    font_big = ImageFont.truetype("consolab.ttf", 40)
    font = ImageFont.truetype("consola.ttf", 20)
except OSError:
    font_big = font = ImageFont.load_default()
dr.text((20, 18), "RUSTJAW - original animatronic concept / reference", fill=(222, 210, 190), font=font_big)
dr.text((20, 68), "Decayed stag-mascot animatronic: rotted felt, cracked bone faceplate, rusted iron antlers, "
                  "steel teeth, pinprick eyes", fill=(150, 140, 125), font=font)
for i, (label, img) in enumerate(tiles):
    x = 20 + (i % 3) * 440
    y = 110 + (i // 3) * 470
    sheet.paste(img, (x, y))
    dr.text((x + 8, y + 425), label, fill=(200, 60, 45), font=font)
sheet.save(os.path.join(OUT, "reference_sheet.png"))
print("done")
