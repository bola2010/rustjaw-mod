"""Tiny software rasterizer that renders the Rustjaw model with its texture.

Used to produce concept/reference sheets and the base frames of the jumpscare
art.  Faces/UVs follow vanilla ModelPart box-UV conventions.

usage: python render_preview.py <out.png> [yaw_deg] [pitch_deg] [jaw_open] [size]
       [--head] [--dark] [--emissive]
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from geometry import ROOT, face_rects  # noqa: E402

TEXDIR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rustjaw", "textures", "entity")


def rot_matrix(rx, ry, rz):
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx  # rotationZYX(z, y, x) as used by ModelPart


def collect_quads(p, M, t, overrides, out, path=()):
    path = path + (p["name"],)
    px, py, pz = p["pivot"]
    rx, ry, rz = p["rot"]
    o = overrides.get(p["name"])
    if o:
        rx, ry, rz = rx + o[0], ry + o[1], rz + o[2]
    t2 = t + M @ np.array([px, py, pz], dtype=float)
    M2 = M @ rot_matrix(rx, ry, rz)
    for c in p["cubes"]:
        x0, y0, z0 = c["origin"]
        w, h, d = c["size"]
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        V = {
            "v1": (x0, y0, z0), "v2": (x1, y0, z0), "v3": (x1, y1, z0), "v4": (x0, y1, z0),
            "v5": (x0, y0, z1), "v6": (x1, y0, z1), "v7": (x1, y1, z1), "v8": (x0, y1, z1),
        }
        rects = face_rects(c)
        # (vertex order, rect, uv corners for those vertices) following ModelPart.Cube
        faces = {
            "top": (["v6", "v5", "v1", "v2"], rects["top"]),
            "bottom": (["v3", "v4", "v8", "v7"], rects["bottom"]),
            "west": (["v1", "v5", "v8", "v4"], rects["west"]),
            "north": (["v2", "v1", "v4", "v3"], rects["north"]),
            "east": (["v6", "v2", "v3", "v7"], rects["east"]),
            "south": (["v5", "v6", "v7", "v8"], rects["south"]),
        }
        for name, (verts, (u, v, rw, rh)) in faces.items():
            if name == "bottom":
                uvs = [(u + rw, v + rh), (u, v + rh), (u, v), (u + rw, v)]
            else:
                uvs = [(u + rw, v), (u, v), (u, v + rh), (u + rw, v + rh)]
            if c.get("mirror"):
                uvs = [(2 * u + rw - a, b) for a, b in uvs]
            pts = [t2 + M2 @ np.array(V[k], dtype=float) for k in verts]
            out.append((pts, uvs, path))
    for ch in p["children"]:
        collect_quads(ch, M2, t2, overrides, out, path)


def render(out_path, yaw=-30.0, pitch=8.0, jaw=0.0, size=768, head_only=False, dark=False,
           emissive=True, overrides=None, bg=(18, 14, 12), fov=35.0, light_dir=(0.35, 0.6, 0.7),
           dist_scale=1.0, ambient=None, center_offset=(0.0, 0.0, 0.0), rim=None):
    tex = np.asarray(Image.open(os.path.join(TEXDIR, "rustjaw.png")).convert("RGBA")).astype(np.float32)
    eyes = np.asarray(Image.open(os.path.join(TEXDIR, "rustjaw_eyes.png")).convert("RGBA")).astype(np.float32)
    ov = {"jaw": (jaw, 0, 0)}
    if overrides:
        ov.update(overrides)
    quads = []
    collect_quads(ROOT, np.eye(3), np.zeros(3), ov, quads)

    pts_all = np.array([p for q in quads for p in q[0]])
    if head_only:
        hp = np.array([p for q in quads if "head" in q[2] and not any("antler" in n or "tine" in n for n in q[2]) for p in q[0]])
        lo, hi = hp.min(0), hp.max(0)
        center = (lo + hi) / 2
        dist = (hi[1] - lo[1]) * 2.2
    else:
        lo, hi = pts_all.min(0), pts_all.max(0)
        center = (lo + hi) / 2
        dist = (hi[1] - lo[1]) * 1.9
    dist *= dist_scale
    center = center + np.array(center_offset)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    # camera looks along +z in view space; world is y-down
    Ryaw = np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])
    Rpitch = np.array([[1, 0, 0], [0, cp, sp], [0, -sp, cp]])
    R = Rpitch @ Ryaw
    f = (size / 2) / math.tan(math.radians(fov) / 2)

    img = np.zeros((size, size, 3), dtype=np.float32)
    img[:] = bg
    zbuf = np.full((size, size), np.inf, dtype=np.float32)
    L = np.array(light_dir, dtype=float)
    L /= np.linalg.norm(L)

    for pts, uvs, fname in quads:
        P = np.array([R @ (p - center) + np.array([0, 0, dist]) for p in pts])
        n = np.cross(P[1] - P[0], P[2] - P[0])
        if np.linalg.norm(n) == 0:
            continue
        n /= np.linalg.norm(n)
        # world-space normal for lighting
        nw = np.cross(pts[1] - pts[0], pts[2] - pts[0])
        nw /= (np.linalg.norm(nw) + 1e-9)
        shade = 0.35 + 0.65 * max(0.0, float(nw @ -L))
        if dark:
            shade = 0.12 + 0.55 * max(0.0, float(nw @ -L))
        if ambient is not None:
            shade = ambient + (1 - ambient) * max(0.0, float(nw @ -L))
        tint = np.ones(3)
        if rim is not None:
            rdir, rcol = np.array(rim[0], dtype=float), np.array(rim[1], dtype=float)
            rdir /= np.linalg.norm(rdir)
            tint = tint + rcol * max(0.0, float(nw @ -rdir))
        scr = np.array([[size / 2 + f * p[0] / p[2], size / 2 + f * p[1] / p[2]] for p in P])
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = (scr[i] for i in tri)
            za, zb, zc = (P[i][2] for i in tri)
            ua, ub, uc = (np.array(uvs[i], dtype=float) for i in tri)
            xmin, xmax = int(max(0, math.floor(min(a[0], b[0], c[0])))), int(min(size - 1, math.ceil(max(a[0], b[0], c[0]))))
            ymin, ymax = int(max(0, math.floor(min(a[1], b[1], c[1])))), int(min(size - 1, math.ceil(max(a[1], b[1], c[1]))))
            if xmin > xmax or ymin > ymax:
                continue
            xs, ys = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
            det = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(det) < 1e-9:
                continue
            w0 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / det
            w1 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / det
            w2 = 1 - w0 - w1
            mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not mask.any():
                continue
            # perspective-correct interpolation
            iz = w0 / za + w1 / zb + w2 / zc
            z = 1 / iz
            u = (w0 * ua[0] / za + w1 * ub[0] / zb + w2 * uc[0] / zc) * z
            v = (w0 * ua[1] / za + w1 * ub[1] / zb + w2 * uc[1] / zc) * z
            ui = np.clip(np.floor(u).astype(int), 0, tex.shape[1] - 1)
            vi = np.clip(np.floor(v).astype(int), 0, tex.shape[0] - 1)
            texel = tex[vi, ui]
            em = eyes[vi, ui]
            mask &= texel[..., 3] > 10
            yy, xx = np.nonzero(mask)
            gy, gx = yy + ymin, xx + xmin
            closer = z[yy, xx] < zbuf[gy, gx]
            gy, gx, yy, xx = gy[closer], gx[closer], yy[closer], xx[closer]
            zbuf[gy, gx] = z[yy, xx]
            col = texel[yy, xx, :3] * shade * tint
            if emissive:
                ea = em[yy, xx, 3:4] / 255.0
                col = col * (1 - ea) + em[yy, xx, :3] * ea
            img[gy, gx] = col

    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(out_path)
    return out_path


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    flags = {a for a in sys.argv[1:] if a.startswith("--")}
    out = args[0]
    yaw = float(args[1]) if len(args) > 1 else -30
    pitch = float(args[2]) if len(args) > 2 else 8
    jaw = float(args[3]) if len(args) > 3 else 0.0
    size = int(args[4]) if len(args) > 4 else 768
    render(out, yaw, pitch, jaw, size, head_only="--head" in flags, dark="--dark" in flags)
    print(out)
