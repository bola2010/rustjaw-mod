"""Item icons (remote, spawn egg), HUD vignette and the mod icon - all original."""
import os, sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from render_preview import render

A = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rustjaw")
os.makedirs(A + "/textures/item", exist_ok=True)
os.makedirs(A + "/textures/gui", exist_ok=True)

def img(rows, pal):
    h, w = len(rows), len(rows[0])
    a = np.zeros((h, w, 4), np.uint8)
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != ".":
                a[y, x] = pal[ch]
    return Image.fromarray(a, "RGBA")

# Showtime Remote: chunky beige/rust handset, red button, bent antenna, cracked screen
remote = [
    "...........k....",
    "..........k.....",
    ".........k......",
    "........k.......",
    ".......kk.......",
    "......mmmm......",
    ".....mbbbbm.....",
    ".....mgggsm.....",
    ".....mgsggm.....",
    ".....mbbbbm.....",
    ".....mbrrbm.....",
    ".....mbrrbm.....",
    ".....mbwbwm.....",
    ".....mbbbbm.....",
    "......mmmm......",
    "................",
]
pal = {"k": (70, 70, 74, 255), "m": (40, 30, 22, 255), "b": (164, 138, 96, 255), "g": (40, 70, 52, 255),
       "s": (150, 220, 170, 255), "r": (190, 30, 24, 255), "w": (120, 100, 70, 255)}
img(remote, pal).save(A + "/textures/item/showtime_remote.png")

egg = [
    "................",
    "......dddd......",
    ".....dbbbbd.....",
    "....dbbwbbbd....",
    "....dbwwbbbd....",
    "...dbbbbbbrbd...",
    "...dbbbwwbbbd...",
    "...dbrbwwbbbd...",
    "...dbbbbbbwbd...",
    "...dbbbbbbbbd...",
    "...dbwbbrbbbd...",
    "....dbbbbbbd....",
    "....dbbbwbbd....",
    ".....dbbbbd.....",
    "......dddd......",
    "................",
]
pal2 = {"d": (30, 22, 14, 255), "b": (92, 70, 49, 255), "w": (217, 209, 188, 255), "r": (170, 30, 22, 255)}
img(egg, pal2).save(A + "/textures/item/rustjaw_spawn_egg.png")

# HUD vignette: transparent centre, near-black blood-red edges
n = 256
yy, xx = np.mgrid[0:n, 0:n]
d = np.sqrt(((xx - n / 2) / (n / 2)) ** 2 + ((yy - n / 2) / (n / 2)) ** 2)
alpha = np.clip((d - 0.45) / 0.75, 0, 1) ** 1.6
v = np.zeros((n, n, 4), np.uint8)
v[..., 0] = 40; v[..., 1] = 2; v[..., 2] = 2
v[..., 3] = (alpha * 245).astype(np.uint8)
Image.fromarray(v, "RGBA").save(A + "/textures/gui/vignette.png")

# mod icon from a head render
p = os.path.join(os.path.dirname(__file__), "out", "_icon.png")
render(p, yaw=-24, pitch=4, jaw=0.5, size=256, head_only=True, bg=(16, 10, 9), overrides={"head": (0, 0, 0.15)})
Image.open(p).resize((128, 128), Image.LANCZOS).save(A + "/icon.png")
print("ok")
