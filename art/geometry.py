"""Single source of truth for the Rustjaw entity model.

Units are Minecraft model pixels (1/16 block), model space is y-down with the
ground at y=24 (same convention as vanilla humanoid models).  Each part has a
pivot, rotation (radians, applied Z*Y*X like ModelPart) and box-UV cubes.

The same data is used by:
  * paint_textures.py  -> entity texture / emissive eye texture
  * render_preview.py  -> concept / reference renders
  * gen_java_model.py  -> RustjawModel#createBodyLayer()
"""

TEX_W, TEX_H = 128, 128


def cube(name, origin, size, uv, mirror=False):
    return {"name": name, "origin": origin, "size": size, "uv": uv, "mirror": mirror}


def part(name, pivot, rot=(0.0, 0.0, 0.0), cubes=(), children=()):
    return {"name": name, "pivot": pivot, "rot": rot, "cubes": list(cubes), "children": list(children)}


def antler(side):
    s = 1 if side == "left" else -1
    return part(
        f"{side}_antler", (3 * s, -12, -1), (-0.15, 0.0, 0.45 * s),
        cubes=[cube("beam", (-0.5, -8, -0.5), (1, 8, 1), (84, 0))],
        children=[
            part(f"{side}_tine_a", (0, -4, 0), (-0.35, 0.0, -0.9 * s),
                 cubes=[cube("tine_a", (-0.5, -4, -0.5), (1, 4, 1), (88, 0))]),
            part(f"{side}_tine_b", (0, -7, 0), (-0.6, 0.0, -0.55 * s),
                 cubes=[cube("tine_b", (-0.5, -3, -0.5), (1, 3, 1), (92, 0))]),
            part(f"{side}_tine_c", (0, -8, 0), (0.0, 0.0, 0.5 * s),
                 cubes=[cube("tine_c", (-0.5, -3, -0.5), (1, 3, 1), (96, 0))]),
        ],
    )


def arm(side):
    s = 1 if side == "left" else -1
    uv_arm = (16, 34) if side == "left" else (0, 34)
    uv_hand = (32, 41) if side == "left" else (32, 34)
    return part(
        f"{side}_arm", (8 * s, -14, 0), (0.0, 0.0, 0.08 * s),
        cubes=[
            cube("arm", (-2, -2, -2), (4, 18, 4), uv_arm),
            cube("hand", (-2.5, 16, -2.5), (5, 3, 5), uv_hand),
            cube("finger1", (-2, 19, -2.5), (1, 5, 1), (52, 34)),
            cube("finger2", (-0.5, 19, -2.5), (1, 5, 1), (52, 34)),
            cube("finger3", (1, 19, -2.5), (1, 5, 1), (52, 34)),
            cube("finger4", (-2, 19, 1.5), (1, 4, 1), (52, 34)),
        ],
    )


def leg(side):
    s = 1 if side == "left" else -1
    uv_leg = (16, 56) if side == "left" else (0, 56)
    uv_foot = (32, 64) if side == "left" else (32, 56)
    return part(
        f"{side}_leg", (3 * s, 6, 0),
        cubes=[
            cube("leg", (-2, 0, -2), (4, 16, 4), uv_leg),
            cube("foot", (-2.5, 16, -4), (5, 2, 6), uv_foot),
        ],
    )


HEAD = part(
    "head", (0, -16, -1),
    cubes=[
        cube("neck", (-1, -4, -1), (2, 4, 2), (60, 4)),
        cube("skull", (-4.5, -12, -5), (9, 8, 8), (0, 0)),
        cube("snout", (-3, -7, -10), (6, 3, 5), (36, 0)),
        cube("upper_teeth", (-2.5, -4, -10), (5, 1, 1), (60, 0)),
    ],
    children=[
        part("jaw", (0, -4, -4), cubes=[
            cube("jaw", (-3, 0, -6), (6, 2, 6), (36, 8)),
            cube("lower_teeth", (-2.5, -1, -6), (5, 1, 1), (60, 2)),
        ]),
        part("right_ear", (-4.5, -10, 0), (0.0, 0.0, -0.5),
             cubes=[cube("ear", (-3, -1, -1), (3, 2, 1), (72, 0))]),
        part("left_ear", (4.5, -10, 0), (0.0, 0.0, 0.5),
             cubes=[cube("ear", (0, -1, -1), (3, 2, 1), (72, 0), mirror=True)]),
        antler("right"),
        antler("left"),
    ],
)

BODY = part(
    "body", (0, 6, 0), (0.18, 0.0, 0.0),
    cubes=[
        cube("chest", (-6, -16, -3.5), (12, 11, 7), (0, 16)),
        cube("pelvis", (-5, -5, -3), (10, 5, 6), (40, 16)),
    ],
    children=[HEAD, arm("right"), arm("left")],
)

ROOT = part("root", (0, 0, 0), children=[BODY, leg("right"), leg("left")])

# Final render scale applied by the renderer (model is drawn larger than a
# vanilla humanoid; hitbox stays 0.85 x 1.95 so it can follow through doors).
RENDER_SCALE = 0.86


def iter_cubes(p=ROOT, parents=()):
    chain = parents + (p,)
    for c in p["cubes"]:
        yield chain, c
    for ch in p["children"]:
        yield from iter_cubes(ch, chain)


def face_rects(c):
    """Box-UV rectangles (x, y, w, h) on the texture for each face of a cube."""
    u, v = c["uv"]
    w, h, d = (int(round(s)) for s in c["size"])
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "west": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "east": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
    }
