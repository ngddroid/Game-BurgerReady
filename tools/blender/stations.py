"""
Stations & furniture (ASSET_CONTRACT §5): models/<name>.bvm
One part `root` (st_shake adds a `spinner` child), pivot at the floor centre,
front = Blender -Y. Anchors exactly as named in the contract.

    Blender -b --factory-startup --python tools/blender/stations.py [-- counter st_grill ...]
"""
import os
import sys
import math

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit  # noqa: E402
from kit import M, T, E, B, lathe, prism, tube, rbox, rcyl, ball, join, move  # noqa: E402
from mathutils import Vector  # noqa: E402

TAU = 2 * math.pi


# ---------------------------------------------------------------------------
# Shared station bits
# ---------------------------------------------------------------------------
def feet(w, d, h=0.07, r=0.04, col="darkgray"):
    out = []
    for sx in (-1, 1):
        for sy in (-1, 1):
            out.append(rcyl(r, h, loc=(sx * w / 2, sy * d / 2, 0), z0=0.0, m=M(col), verts=8,
                            bevel=0.01, r2=r * 0.8))
    return out


def cabinet(w, d, h, col, z0=0.07, x=0.0, y=0.0, r=0.045):
    """Rounded appliance body standing on a recessed dark plinth."""
    return [rbox((w - 0.06, d - 0.06, z0 + 0.04), loc=(x, y, 0), z0=0.0, m=M("cocoa"), r=0.015, segs=1),
            rbox((w, d, h), loc=(x, y, 0), z0=z0, m=M(col), r=r, segs=2)]


def knob(x, y, z, r=0.032, col="cocoa", tip="mustard"):
    k = rcyl(r, 0.035, loc=(x, y - 0.0175, z), m=M(col), verts=10, bevel=0.008, rot=(90, 0, 0))
    p = rbox((0.008, 0.012, r * 0.9), loc=(x, y - 0.037, z + r * 0.35), m=M(tip), r=0.003, segs=1)
    return [k, p]


def handle_bar(x, y, z, length, col="steel_dark", vertical=False, out_=0.04):
    """Bar handle on standoffs, sticking out toward -Y from a face at y."""
    out = []
    if vertical:
        out.append(rcyl(0.014, length, loc=(x, y - out_, z), m=M(col), verts=8, bevel=0.005))
        for s in (-1, 1):
            out.append(rcyl(0.009, out_, loc=(x, y - out_ / 2, z + s * (length / 2 - 0.02)), m=M(col),
                            verts=6, bevel=0, rot=(90, 0, 0)))
    else:
        out.append(rcyl(0.014, length, loc=(x, y - out_, z), m=M(col), verts=8, bevel=0.005, rot=(0, 90, 0)))
        for s in (-1, 1):
            out.append(rcyl(0.009, out_, loc=(x + s * (length / 2 - 0.02), y - out_ / 2, z), m=M(col),
                            verts=6, bevel=0, rot=(90, 0, 0)))
    return out


def shallow_tray(w, d, x, y, z, col="steel", inner="offwhite", h=0.03, r=0.04):
    def sec(ww, dd, zz):
        return [(px + x, py + y, zz) for px, py in kit.rrect_pts(ww, dd, r, 2)]
    t = kit.loft([sec(w - 0.01, d - 0.01, z), sec(w, d, z + h * 0.8), sec(w - 0.012, d - 0.012, z + h),
                  sec(w - 0.03, d - 0.03, z + 0.008)], [M(col), M(inner)], band_mat=[0, 0, 0],
                 cap_bot=True, cap_top=True, name="tray", wn=False)
    t.data.polygons[-1].material_index = 1
    return t


def plate(x, y, z, r=0.16, col="white", rim="offwhite"):
    prof = [(r * 0.75, z), (r, z + 0.012), (r * 0.97, z + 0.024), (r * 0.88, z + 0.02), (r * 0.80, z + 0.012)]
    return lathe(prof, 18, [M(col), M(rim)], band_mat=[0, 0, 0, 0], cap_bot=True, cap_top=True, name="plate",
                 loc=(x, y, 0))


def squeeze_bottle(x, y, z, col):
    body = lathe([(0.03, z), (0.036, z + 0.01), (0.036, z + 0.13), (0.026, z + 0.15)], 10, [M(col)],
                 cap_bot=True, name="bottle")
    cap = lathe([(0.016, z + 0.148), (0.012, z + 0.17), (0.003, z + 0.205), (0.0, z + 0.206)], 8,
                [M("white")], name="nozzle")
    for o in (body, cap):
        move([o], (x, y, 0))
    return [body, cap]


def root(objs):
    return [join(objs, "root", (0, 0, 0))]


# ---------------------------------------------------------------------------
# st_grill 1.4 x 1.0
# ---------------------------------------------------------------------------
def build_st_grill():
    o = []
    o += cabinet(1.36, 0.84, 0.66, "steel", z0=0.07)
    # red trim belt + worktop
    o.append(rbox((1.38, 0.86, 0.11), z0=0.68, m=M("tomato"), r=0.04, segs=2))
    o.append(rbox((1.40, 0.90, 0.05), z0=0.79, m=M("steel"), r=0.022, segs=2))
    # doors + handles (main unit), drawer on the side unit
    for x in (-0.43, -0.03):
        o.append(rbox((0.36, 0.03, 0.44), loc=(x, -0.425, 0.41), m=M("offwhite"), r=0.02, segs=2))
        o += handle_bar(x, -0.44, 0.585, 0.20)
    o.append(rbox((0.32, 0.03, 0.44), loc=(0.48, -0.425, 0.41), m=M("tomato"), r=0.02, segs=2))
    o += handle_bar(0.48, -0.44, 0.585, 0.18)
    # knobs on the red belt
    for i, x in enumerate((-0.58, -0.40, -0.22, -0.04, 0.14)):
        o += knob(x, -0.43, 0.735, tip=("mustard" if i % 2 == 0 else "mint"))
    # griddle plate (dark) with a steel lip and splash guards
    o.append(rbox((0.92, 0.64, 0.035), loc=(-0.19, -0.04, 0), z0=0.84, m=M("#45434D"), r=0.012, segs=1))
    o.append(rbox((0.94, 0.05, 0.05), loc=(-0.19, -0.37, 0), z0=0.83, m=M("steel_dark"), r=0.015, segs=1))
    o.append(rbox((0.98, 0.05, 0.17), loc=(-0.19, 0.31, 0), z0=0.84, m=M("steel"), r=0.02, segs=2))
    o.append(rbox((0.05, 0.70, 0.12), loc=(-0.675, -0.03, 0), z0=0.84, m=M("steel"), r=0.02, segs=2))
    o.append(rbox((0.04, 0.70, 0.07), loc=(0.29, -0.03, 0), z0=0.84, m=M("steel"), r=0.015, segs=2))
    # hood on a back panel + chimney
    o.append(rbox((1.00, 0.08, 0.62), loc=(-0.19, 0.39, 0), z0=0.84, m=M("steel"), r=0.03, segs=2))
    o.append(rbox((1.02, 0.44, 0.22), loc=(-0.17, 0.22, 0), z0=1.40, m=M("tomato"), r=0.07, segs=3))
    o.append(rbox((0.98, 0.40, 0.04), loc=(-0.17, 0.22, 0), z0=1.38, m=M("steel_dark"), r=0.015, segs=1))
    o.append(rbox((1.04, 0.06, 0.05), loc=(-0.17, 0.0, 0), z0=1.50, m=M("mustard"), r=0.02, segs=2))
    cx, cy = 0.06, 0.26
    o.append(rcyl(0.10, 0.42, loc=(cx, cy, 0), z0=1.58, m=M("steel"), verts=14, bevel=0.012))
    o.append(rcyl(0.115, 0.05, loc=(cx, cy, 0), z0=1.70, m=M("steel_dark"), verts=14, bevel=0.012))
    o.append(rcyl(0.16, 0.06, loc=(cx, cy, 0), z0=2.06, m=M("tomato"), verts=14, bevel=0.02, r2=0.07))
    for s in (-1, 1):
        o.append(rcyl(0.012, 0.08, loc=(cx + s * 0.09, cy, 0), z0=2.0, m=M("steel_dark"), verts=6, bevel=0))
    # side table: output tray, bottles, spatula
    o.append(shallow_tray(0.34, 0.40, 0.50, -0.12, 0.84))
    o += squeeze_bottle(0.42, 0.28, 0.84, "tomato")
    o += squeeze_bottle(0.56, 0.28, 0.84, "mustard")
    o.append(rbox((0.13, 0.10, 0.008), loc=(-0.47, -0.20, 0.885), m=M("steel"), r=0.004, segs=1, rot=(0, 0, 20)))
    o.append(rbox((0.035, 0.16, 0.024), loc=(-0.535, -0.33, 0.89), m=M("tomato"), r=0.01, segs=1, rot=(0, 0, 20)))
    o += feet(1.2, 0.7, h=0.075)
    B.anchor("out", (0.50, -0.12, 0.85))
    B.anchor("cook", (-0.19, -0.04, 0.875))
    B.anchor("smoke", (cx, cy, 2.12))
    return root(o)


# ---------------------------------------------------------------------------
# st_fryer 1.0 x 1.0
# ---------------------------------------------------------------------------
def frame_ring(w, d, x, y, z0, z1, wall=0.05, r=0.05, col="steel"):
    def sec(ww, dd, zz):
        return [(px + x, py + y, zz) for px, py in kit.rrect_pts(ww, dd, r, 2)]
    return kit.loft([sec(w, d, z0), sec(w, d, z1 - 0.01), sec(w - 0.015, d - 0.015, z1),
                     sec(w - 2 * wall + 0.015, d - 2 * wall + 0.015, z1),
                     sec(w - 2 * wall, d - 2 * wall, z1 - 0.01), sec(w - 2 * wall, d - 2 * wall, z0)],
                    [M(col)], name="frame", wn=False)


def basket(x, y, z, w=0.25, d=0.30):
    """Fry basket sitting in the oil, full of fries, handle toward the front."""
    o = [frame_ring(w, d, x, y, z, z + 0.075, wall=0.022, r=0.03, col="steel_dark")]
    # fries heap inside
    o.append(rbox((w - 0.05, d - 0.05, 0.05), loc=(x, y, 0), z0=z + 0.03, m=M("fries"), r=0.02, segs=1))
    for i, (dx, dy, a) in enumerate([(-0.05, -0.06, 20), (0.04, 0.02, -35), (-0.02, 0.08, 60), (0.06, -0.08, 5)]):
        o.append(rbox((0.13, 0.025, 0.025), loc=(x + dx, y + dy, z + 0.085), m=M("#FFD866"), r=0.008,
                      segs=1, rot=(0, 8 * (1 if i % 2 else -1), a)))
    # wire handle + red grip
    o.append(tube([(x - 0.04, y - d / 2, z + 0.07), (x - 0.04, y - d / 2 - 0.12, z + 0.13)], 0.009,
                  M("steel_dark"), seg=6))
    o.append(tube([(x + 0.04, y - d / 2, z + 0.07), (x + 0.04, y - d / 2 - 0.12, z + 0.13)], 0.009,
                  M("steel_dark"), seg=6))
    o.append(rbox((0.13, 0.13, 0.045), loc=(x, y - d / 2 - 0.175, z + 0.155), m=M("tomato"), r=0.02, segs=2,
                  rot=(-26, 0, 0)))
    return o


def build_st_fryer():
    o = []
    o += cabinet(0.94, 0.86, 0.70, "mustard", z0=0.07)
    o.append(rbox((0.98, 0.90, 0.05), z0=0.79, m=M("steel"), r=0.022, segs=2))
    # front door + vents
    o.append(rbox((0.56, 0.03, 0.48), loc=(-0.12, -0.435, 0.42), m=M("cream"), r=0.025, segs=2))
    o += handle_bar(-0.12, -0.45, 0.61, 0.26)
    for i in range(3):
        o.append(rbox((0.20, 0.02, 0.025), loc=(0.30, -0.44, 0.30 + i * 0.07), m=M("gold_dark"), r=0.008, segs=1))
    # oil well with twin baskets (left/back), holding tray on the front-right
    o.append(frame_ring(0.66, 0.52, -0.13, 0.02, 0.83, 0.92, wall=0.05))
    o.append(rbox((0.58, 0.44, 0.03), loc=(-0.13, 0.02, 0), z0=0.84, m=M("#F2A93B"), r=0.01, segs=1))
    o += basket(-0.27, 0.06, 0.835)
    o += basket(0.01, 0.06, 0.835)
    o.append(shallow_tray(0.24, 0.36, 0.34, -0.20, 0.84, col="steel", inner="offwhite"))
    # back control panel with a display, knobs and a status light
    o.append(rbox((0.96, 0.12, 0.34), loc=(0, 0.39, 0), z0=0.84, m=M("mustard"), r=0.04, segs=2))
    o.append(rbox((0.24, 0.02, 0.10), loc=(-0.22, 0.325, 1.06), m=E("mint", 1.5), r=0.012, segs=1))
    o.append(rbox((0.28, 0.02, 0.14), loc=(-0.22, 0.333, 1.06), m=M("cocoa"), r=0.02, segs=1))
    o += knob(0.10, 0.33, 1.06, r=0.035)
    o += knob(0.24, 0.33, 1.06, r=0.035, tip="mint")
    o.append(ball(0.025, loc=(0.37, 0.325, 1.08), m=E("tomato", 2.0), seg=8, rings=5))
    o += feet(0.8, 0.72, h=0.075)
    B.anchor("out", (0.34, -0.20, 0.85))
    B.anchor("smoke", (-0.13, 0.04, 1.08))
    return root(o)


# ---------------------------------------------------------------------------
# st_soda 1.0 x 0.8
# ---------------------------------------------------------------------------
def cup_stack(x, y, z, n=5):
    prof = []
    h = 0.055
    for i in range(n):
        zz = z + i * h
        prof += [(0.044, zz), (0.052, zz + h - 0.012), (0.056, zz + h - 0.006)]
    prof += [(0.04, z + n * h), (0.0, z + n * h + 0.004)]
    return lathe(prof, 12, [M("white")], cap_bot=True, name="cups",
                 band_mat=None, face_mat=lambda i, j: None, loc=(x, y, 0))


def build_st_soda():
    o = []
    o += cabinet(0.96, 0.70, 0.70, "teal", z0=0.07)
    o.append(rbox((1.0, 0.78, 0.05), z0=0.79, m=M("steel"), r=0.022, segs=2))
    for x in (-0.23, 0.23):
        o.append(rbox((0.40, 0.03, 0.48), loc=(x, -0.355, 0.42), m=M("#3BC2D2"), r=0.025, segs=2))
        o += handle_bar(x + (0.13 if x < 0 else -0.13), -0.37, 0.42, 0.22, vertical=True, out_=0.02)
    # dispenser tower
    tx, ty = -0.02, 0.17
    o.append(rbox((0.56, 0.36, 0.66), loc=(tx, ty, 0), z0=0.84, m=M("teal"), r=0.08, segs=3))
    o.append(rbox((0.60, 0.40, 0.06), loc=(tx, ty, 0), z0=1.47, m=M("mint"), r=0.03, segs=2))
    # translucent-looking panel: glass with three syrup windows and a shine strip
    o.append(rbox((0.48, 0.03, 0.28), loc=(tx, ty - 0.18, 1.27), m=M("glass"), r=0.03, segs=2))
    for i, c in enumerate(("#7A3B22", "orange", "lettuce")):
        o.append(rbox((0.11, 0.02, 0.16), loc=(tx - 0.14 + i * 0.14, ty - 0.195, 1.245), m=M(c), r=0.03, segs=2))
    o.append(rbox((0.035, 0.015, 0.22), loc=(tx + 0.20, ty - 0.198, 1.28), m=M("white"), r=0.007, segs=1,
                  rot=(0, 12, 0)))
    # nozzle block, 3 nozzles + coloured levers
    o.append(rbox((0.50, 0.14, 0.08), loc=(tx, ty - 0.22, 1.08), m=M("steel"), r=0.03, segs=2))
    for i, c in enumerate(("tomato", "mustard", "mint")):
        nx = tx - 0.15 + i * 0.15
        o.append(rcyl(0.022, 0.05, loc=(nx, ty - 0.24, 1.02), m=M("steel_dark"), verts=8, bevel=0.005,
                      r2=0.015))
        o.append(rbox((0.06, 0.025, 0.12), loc=(nx, ty - 0.30, 1.02), m=M(c), r=0.012, segs=2, rot=(12, 0, 0)))
    # drip tray with grate
    o.append(rbox((0.50, 0.22, 0.04), loc=(tx, -0.17, 0), z0=0.84, m=M("steel_dark"), r=0.015, segs=1))
    for i in range(4):
        o.append(rbox((0.46, 0.012, 0.012), loc=(tx, -0.24 + i * 0.045, 0.882), m=M("steel"), r=0, segs=1))
    # cup rack on the left
    o.append(rbox((0.16, 0.30, 0.03), loc=(-0.40, 0.05, 0), z0=0.84, m=M("steel_dark"), r=0.01, segs=1))
    o.append(cup_stack(-0.40, 0.12, 0.87, 5))
    o.append(cup_stack(-0.40, -0.04, 0.87, 4))
    o.append(rbox((0.16, 0.02, 0.36), loc=(-0.40, 0.21, 0), z0=0.84, m=M("steel"), r=0.01, segs=1))
    o += feet(0.82, 0.6, h=0.075)
    B.anchor("out", (0.38, -0.20, 0.85))
    return root(o)


# ---------------------------------------------------------------------------
# st_shake 1.0 x 0.8 (root + spinner)
# ---------------------------------------------------------------------------
def build_st_shake():
    o = []
    o += cabinet(0.96, 0.72, 0.70, "cream", z0=0.07)
    o.append(rbox((0.98, 0.76, 0.10), z0=0.66, m=M("pink"), r=0.04, segs=2))
    o.append(rbox((1.0, 0.78, 0.05), z0=0.79, m=M("steel"), r=0.022, segs=2))
    for x in (-0.23, 0.23):
        o.append(rbox((0.40, 0.03, 0.40), loc=(x, -0.365, 0.38), m=M("offwhite"), r=0.025, segs=2))
        o.append(prism(kit.star_pts(5, 0.05, 0.022), 0.012, M("pink"), loc=(x, -0.378, 0.40), rot=(90, 0, 0),
                       bevel=0.003))
    # mixer machine: base, column, head (pink accent)
    mx, my = -0.18, 0.02
    o.append(rbox((0.34, 0.30, 0.08), loc=(mx, 0.12, 0), z0=0.84, m=M("pink"), r=0.035, segs=2))
    o.append(rcyl(0.10, 0.02, loc=(mx, my - 0.06, 0), z0=0.92, m=M("steel_dark"), verts=14, bevel=0.006))
    o.append(rbox((0.16, 0.14, 0.62), loc=(mx, 0.20, 0), z0=0.90, m=M("pink"), r=0.06, segs=3))
    o.append(rbox((0.24, 0.40, 0.20), loc=(mx, 0.05, 0), z0=1.46, m=M("pink"), r=0.08, segs=3))
    o.append(rbox((0.26, 0.05, 0.06), loc=(mx, 0.05, 0), z0=1.50, m=M("white"), r=0.02, segs=2))
    o.append(ball(0.03, loc=(mx, -0.15, 1.60), m=E("mint", 1.8), seg=8, rings=5))
    o += knob(mx + 0.1, -0.13, 1.53, r=0.025, col="white", tip="pink")
    # shake glasses + whipped cream on the right side
    for (gx, gy) in ((0.27, 0.18), (0.40, 0.10)):
        o.append(lathe([(0.04, 0.84), (0.045, 0.85), (0.055, 1.0), (0.058, 1.03)], 12,
                       [M("glass")], cap_bot=True, cap_top=True, loc=(gx, gy, 0), name="glass"))
        o[-1].data.polygons[-1].material_index = 0
        o.append(lathe([(0.052, 0.98), (0.058, 1.035), (0.035, 1.07), (0.0, 1.085)], 12,
                       [M("pink")], loc=(gx, gy, 0), name="shake"))
    o += feet(0.82, 0.6, h=0.075)
    rootp = root(o)[0]
    # spinner: spindle + tall steel cup, pivot on the spindle where it leaves the head
    sx, sy, sz = mx, my - 0.06, 1.46
    shaft = rcyl(0.012, 0.30, loc=(sx, sy, 0), z0=1.16, m=M("steel_dark"), verts=8, bevel=0)
    cup = lathe([(0.055, 0.94), (0.062, 0.95), (0.075, 1.18), (0.079, 1.195), (0.073, 1.20), (0.066, 1.17)],
                14, [M("steel"), M("steel_dark")], band_mat=[0, 0, 0, 0, 1], cap_bot=True, loc=(sx, sy, 0),
                name="cup", wn=False)
    band = lathe([(0.066, 1.02), (0.068, 1.06)], 14, [M("pink")], loc=(sx, sy, 0), name="band")
    foam = lathe([(0.066, 1.165), (0.04, 1.185), (0.0, 1.19)], 14, [M("pink")], loc=(sx, sy, 0), name="foam")
    spin = join([shaft, cup, band, foam], "spinner", (sx, sy, sz))
    B.parent_to(spin, rootp)
    B.anchor("out", (0.36, -0.20, 0.85))
    B.anchor("spin", (sx, sy, 1.07))
    return [rootp, spin]


# ---------------------------------------------------------------------------
# counter 2.4 x 0.9, h 0.95
# ---------------------------------------------------------------------------
def build_counter():
    o = []
    o.append(rbox((2.28, 0.74, 0.10), z0=0.0, m=M("cocoa"), r=0.02, segs=1))
    o.append(rbox((2.34, 0.80, 0.80), z0=0.06, m=M("cream"), r=0.05, segs=2))
    # tint trim band (wraps the front and sides) + a fixed kick band
    o.append(rbox((2.37, 0.83, 0.10), z0=0.66, m=T(), r=0.035, segs=2))
    o.append(rbox((2.36, 0.82, 0.05), z0=0.10, m=M("wood_dark"), r=0.02, segs=1))
    # raised front panels
    for i in range(6):
        x = -0.975 + i * 0.39
        o.append(rbox((0.32, 0.03, 0.42), loc=(x, -0.405, 0.405), m=M("offwhite"), r=0.03, segs=2))
    # wood top
    o.append(rbox((2.40, 0.90, 0.08), z0=0.87, m=M("wood"), r=0.03, segs=2))
    # display rack: low steel rail + 4 plates (left -> right)
    rx = [-0.98, -0.62, -0.26, 0.10]
    for x in rx:
        o.append(plate(x, -0.06, 0.95))
    o.append(rbox((1.50, 0.035, 0.035), loc=(-0.44, 0.17, 1.06), m=M("steel"), r=0.012, segs=1))
    for x in (-1.16, -0.80, -0.44, -0.08, 0.28):
        o.append(rcyl(0.014, 0.11, loc=(x, 0.17, 0), z0=0.95, m=M("steel_dark"), verts=6, bevel=0))
    # cash register at the +X end
    gx = 0.88
    o.append(rbox((0.38, 0.32, 0.12), loc=(gx, 0.08, 0), z0=0.95, m=M("tomato"), r=0.04, segs=2))
    o.append(rbox((0.34, 0.16, 0.06), loc=(gx, 0.16, 0), z0=1.05, m=M("cream"), r=0.025, segs=2, rot=(-14, 0, 0)))
    for i in range(3):
        for j in range(2):
            o.append(rbox((0.06, 0.045, 0.025), loc=(gx - 0.09 + i * 0.09, 0.13 + j * 0.06, 1.10 + j * 0.014),
                          m=M(("mustard", "mint", "pink")[i]), r=0.01, segs=1, rot=(-14, 0, 0)))
    o.append(rbox((0.30, 0.04, 0.06), loc=(gx, 0.255, 0.985), m=M("cream"), r=0.015, segs=1))
    o.append(rcyl(0.02, 0.16, loc=(gx, 0.0, 0), z0=1.05, m=M("steel_dark"), verts=8, bevel=0))
    o.append(rbox((0.32, 0.10, 0.20), loc=(gx, -0.01, 1.30), m=M("cocoa"), r=0.04, segs=2, rot=(-12, 0, 0)))
    o.append(rbox((0.26, 0.02, 0.145), loc=(gx, -0.062, 1.30), m=E("#7FF0E0", 1.4), r=0.02, segs=2,
                  rot=(-12, 0, 0)))
    B.anchor("register", (gx, -0.07, 1.30))
    B.anchor("cashier", (gx, 0.85, 0.0))
    B.anchor("queue", (gx, -0.90, 0.0))
    for i, x in enumerate(rx):
        B.anchor("rack%d" % i, (x, -0.06, 0.97))
    return root(o)


# ---------------------------------------------------------------------------
# drive_window 1.6 x 1.2
# ---------------------------------------------------------------------------
def striped_awning(x0, x1, stripes, y0, y1, z0, z1, thick=0.035, drop=0.10, name="awning"):
    """Curved awning sheet along X with alternating tint/white stripes and a
    scalloped valance. Back edge at (y0, z0), front edge at (y1, z1)."""
    prof = []
    n = 5
    for k in range(n + 1):
        t = k / n
        y = y0 + (y1 - y0) * t
        z = z0 + (z1 - z0) * t + 0.06 * math.sin(math.pi * t)
        prof.append((y, z))
    top = prof + [(y1, z1 - drop)]
    bot = [(y1 - thick, z1 - drop)] + [(y - 0.0, z - thick) for y, z in reversed(prof)]
    ring2d = top + bot
    rings = []
    xs = [x0 + (x1 - x0) * i / stripes for i in range(stripes + 1)]
    for x in xs:
        rings.append([(x, y, z) for y, z in ring2d])
    aw = kit.loft(rings, [T(), M("white")], closed=True, cap_bot=True, cap_top=True, name=name,
                  face_mat=lambda i, j: i % 2, recalc=True, angle=40)
    out = [aw]
    w = (x1 - x0) / stripes
    for i in range(stripes):
        cx = x0 + w * (i + 0.5)
        tab = prism(kit.arc_pts(0, 0, w / 2, w * 0.45, 180, 360, 6), thick, (T() if i % 2 == 0 else M("white")),
                    loc=(cx, y1 + 0.0, z1 - drop + 0.001), rot=(90, 0, 0), wn=False)
        out.append(tab)
    return out


def burger_badge(x, y, z, r=0.20, ring="mustard", face="cream"):
    """Round sign with an abstract burger silhouette, facing -Y."""
    o = [rcyl(r, 0.05, loc=(x, y, z), m=M(ring), verts=20, bevel=0.015, rot=(90, 0, 0)),
         rcyl(r * 0.82, 0.02, loc=(x, y - 0.03, z), m=M(face), verts=20, bevel=0.006, rot=(90, 0, 0))]
    s = r / 0.2
    o.append(prism(kit.arc_pts(0, 0, 0.11 * s, 0.075 * s, 0, 180, 8), 0.02, M("bun_top"),
                   loc=(x, y - 0.04, z + 0.005 * s), rot=(90, 0, 0), bevel=0.005))
    o.append(prism(kit.rrect_pts(0.24 * s, 0.035 * s, 0.017 * s, 2), 0.02, M("patty"),
                   loc=(x, y - 0.04, z - 0.03 * s), rot=(90, 0, 0), bevel=0.005))
    o.append(prism(kit.rrect_pts(0.24 * s, 0.022 * s, 0.011 * s, 2), 0.02, M("lettuce"),
                   loc=(x, y - 0.045, z - 0.003 * s), rot=(90, 0, 0), bevel=0.004))
    o.append(prism(kit.rrect_pts(0.21 * s, 0.04 * s, 0.02 * s, 2), 0.02, M("bun"),
                   loc=(x, y - 0.04, z - 0.075 * s), rot=(90, 0, 0), bevel=0.005))
    return o


def build_drive_window():
    o = []
    # counter behind the window
    o.append(rbox((1.50, 0.56, 0.10), loc=(0, 0.24, 0), z0=0.0, m=M("cocoa"), r=0.02, segs=1))
    o.append(rbox((1.56, 0.62, 0.80), loc=(0, 0.24, 0), z0=0.06, m=M("cream"), r=0.05, segs=2))
    o.append(rbox((1.58, 0.64, 0.08), loc=(0, 0.24, 0), z0=0.87, m=M("wood"), r=0.03, segs=2))
    # front wall: lower wall, two posts, header, tint base band
    wy = -0.15
    o.append(rbox((1.12, 0.16, 1.0), loc=(0, wy, 0), z0=0.0, m=M("cream"), r=0.03, segs=2))
    for s in (-1, 1):
        o.append(rbox((0.24, 0.18, 2.10), loc=(s * 0.68, wy, 0), z0=0.0, m=M("cream"), r=0.05, segs=2))
    o.append(rbox((1.60, 0.20, 0.30), loc=(0, wy, 0), z0=1.80, m=M("cream"), r=0.06, segs=2))
    o.append(rbox((1.60, 0.22, 0.16), loc=(0, wy, 0), z0=0.0, m=T(), r=0.03, segs=2))
    # window frame + sill shelf
    o.append(rbox((1.16, 0.30, 0.06), loc=(0, wy - 0.06, 0), z0=0.98, m=M("white"), r=0.025, segs=2))
    for s in (-1, 1):
        o.append(rbox((0.05, 0.20, 0.78), loc=(s * 0.56, wy, 0), z0=1.02, m=M("white"), r=0.015, segs=1))
    o.append(rbox((1.16, 0.20, 0.05), loc=(0, wy, 0), z0=1.77, m=M("white"), r=0.015, segs=1))
    # sliding pane (half open) with a shine strip
    o.append(rbox((0.56, 0.05, 0.74), loc=(-0.26, wy - 0.02, 1.41), m=M("offwhite"), r=0.02, segs=1))
    o.append(rbox((0.48, 0.055, 0.66), loc=(-0.26, wy - 0.02, 1.41), m=M("glass"), r=0.015, segs=1))
    o.append(rbox((0.05, 0.06, 0.40), loc=(-0.34, wy - 0.02, 1.45), m=M("white"), r=0.01, segs=1, rot=(0, 25, 0)))
    o.append(rbox((0.03, 0.06, 0.25), loc=(-0.24, wy - 0.02, 1.40), m=M("white"), r=0.01, segs=1, rot=(0, 25, 0)))
    o.append(rbox((1.10, 0.03, 0.02), loc=(0, wy - 0.06, 1.035), m=M("steel_dark"), r=0, segs=1))
    # awning with tint stripes
    o += striped_awning(-0.80, 0.80, 8, wy - 0.06, -0.56, 2.10, 1.88)
    # roof badge
    o.append(rbox((0.10, 0.06, 0.20), loc=(0, wy, 0), z0=2.05, m=M("cocoa"), r=0.02, segs=1))
    o += burger_badge(0, wy - 0.02, 2.42, r=0.24)
    # racks on the inner counter
    for i, x in enumerate((-0.34, 0.20)):
        o.append(plate(x, 0.24, 0.95))
        B.anchor("rack%d" % i, (x, 0.24, 0.97))
    B.anchor("cashier", (0.0, 0.95, 0.0))
    B.anchor("car", (0.0, -1.80, 0.0))
    return root(o)


# ---------------------------------------------------------------------------
# Tables & chair
# ---------------------------------------------------------------------------
def build_table2():
    o = []
    o.append(lathe([(0.25, 0.0), (0.26, 0.012), (0.24, 0.035), (0.10, 0.06), (0.05, 0.075), (0.0, 0.078)], 20,
                   [M("cocoa")], cap_bot=True, name="base"))
    o.append(rcyl(0.04, 0.52, loc=(0, 0, 0), z0=0.06, m=M("steel_dark"), verts=10, bevel=0))
    o.append(rcyl(0.10, 0.04, loc=(0, 0, 0), z0=0.535, m=M("cocoa"), verts=12, bevel=0.012, r2=0.07))
    o.append(lathe([(0.355, 0.570), (0.380, 0.585), (0.380, 0.607), (0.368, 0.620), (0.0, 0.620)], 24,
                   [M("wood_dark"), M("wood")], band_mat=[0, 0, 0, 1], cap_bot=True, name="top", wn=True))
    for i, s in enumerate((-1, 1)):
        B.anchor("seat%d" % i, (s * 0.62, 0.0, 0.0))
        B.anchor("tray%d" % i, (s * 0.19, 0.0, 0.62))
    return root(o)


def build_table4():
    o = []
    # cross base + pedestal
    for a in (45, 135):
        o.append(rbox((0.78, 0.09, 0.05), z0=0.0, m=M("cocoa"), r=0.022, segs=2, rot=(0, 0, a)))
    o.append(rcyl(0.065, 0.50, loc=(0, 0, 0), z0=0.04, m=M("steel"), verts=12, bevel=0))
    o.append(rcyl(0.12, 0.05, loc=(0, 0, 0), z0=0.52, m=M("cocoa"), verts=14, bevel=0.012, r2=0.08))
    # laminate top with a chrome edge band
    pts = kit.rrect_pts(1.0, 1.0, 0.14, 3)
    o.append(prism(pts, 0.05, M("steel"), z0=0.555, bevel=0.015, segs=2))
    o.append(prism(kit.rrect_pts(0.94, 0.94, 0.11, 3), 0.012, M("tomato"), z0=0.608, bevel=0.004, segs=1))
    seats = [(0.0, -0.75), (0.75, 0.0), (0.0, 0.75), (-0.75, 0.0)]
    for i, (x, y) in enumerate(seats):
        B.anchor("seat%d" % i, (x, y, 0.0))
        B.anchor("tray%d" % i, (x * 0.35, y * 0.35, 0.62))
    return root(o)


def build_chair():
    o = []
    for sx in (-1, 1):
        for sy in (-1, 1):
            o.append(rcyl(0.024, 0.34, loc=(sx * 0.16, sy * 0.15, 0), z0=0.0, m=M("wood_dark"), verts=8, bevel=0,
                          r2=0.018))
    o.append(rbox((0.42, 0.40, 0.05), loc=(0, 0, 0), z0=0.31, m=M("wood"), r=0.02, segs=2))
    o.append(rbox((0.40, 0.38, 0.06), loc=(0, -0.005, 0), z0=0.34, m=T(), r=0.03, segs=2))
    for sx in (-1, 1):
        o.append(rcyl(0.022, 0.46, loc=(sx * 0.16, 0.17, 0), z0=0.34, m=M("wood_dark"), verts=8, bevel=0))
    o.append(rbox((0.42, 0.06, 0.24), loc=(0, 0.175, 0), z0=0.56, m=T(), r=0.03, segs=2))
    return root(o)


# ---------------------------------------------------------------------------
# trash bin, pads, register stand
# ---------------------------------------------------------------------------
def build_trash_bin():
    o = []
    o.append(lathe([(0.20, 0.0), (0.225, 0.015), (0.245, 0.62), (0.25, 0.64)], 16, [M("mint")],
                   cap_bot=True, name="body"))
    o.append(lathe([(0.226, 0.06), (0.234, 0.07), (0.234, 0.11), (0.226, 0.12)], 16, [M("teal")], name="band"))
    o.append(lathe([(0.25, 0.62), (0.268, 0.63), (0.268, 0.68), (0.25, 0.69)], 16, [M("teal")], name="rim"))
    # dome lid with a front flap
    o.append(lathe([(0.255, 0.68), (0.25, 0.74), (0.21, 0.82), (0.12, 0.88), (0.0, 0.90)], 16,
                   [M("offwhite")], name="lid"))
    o.append(rbox((0.22, 0.05, 0.13), loc=(0, -0.205, 0.775), m=M("cocoa"), r=0.03, segs=2, rot=(-38, 0, 0)))
    o.append(rbox((0.20, 0.04, 0.115), loc=(0, -0.225, 0.785), m=M("teal"), r=0.03, segs=2, rot=(-38, 0, 0)))
    o.append(rcyl(0.035, 0.03, loc=(0, 0, 0), z0=0.895, m=M("teal"), verts=10, bevel=0.01))
    # burger icon on the front
    s = 0.8
    y = -0.246
    o.append(prism(kit.arc_pts(0, 0, 0.11 * s, 0.075 * s, 0, 180, 8), 0.02, M("bun_top"),
                   loc=(0, y, 0.40), rot=(90, 0, 0), bevel=0.005, bottom=False))
    o.append(prism(kit.rrect_pts(0.24 * s, 0.035 * s, 0.014, 2), 0.02, M("patty"), loc=(0, y, 0.375),
                   rot=(90, 0, 0), bevel=0.005))
    o.append(prism(kit.rrect_pts(0.21 * s, 0.04 * s, 0.016, 2), 0.02, M("bun"), loc=(0, y + 0.002, 0.338),
                   rot=(90, 0, 0), bevel=0.005))
    B.anchor("in", (0, -0.16, 0.92))
    return root(o)


def pad_base(R, seg=28):
    k = R / 0.65
    prof = [(0.60 * k, 0.0), (0.65 * k, 0.012), (0.65 * k, 0.030), (0.632 * k, 0.050), (0.596 * k, 0.054),
            (0.565 * k, 0.040), (0.545 * k, 0.026), (0.44 * k, 0.026), (0.425 * k, 0.031), (0.41 * k, 0.038),
            (0.39 * k, 0.040)]
    p = lathe(prof, seg, [M("white"), M("offwhite"), T()], band_mat=[1, 0, 0, 0, 0, 0, 1, 1, 2, 2],
              cap_top=True, name="pad")
    return p


def build_pad():
    return root([pad_base(0.65, 30)])


def build_upgrade_pad():
    o = [pad_base(0.55, 24)]
    arrow = kit.ccw([(0, 0.21), (0.17, 0.03), (0.065, 0.03), (0.065, -0.18), (-0.065, -0.18), (-0.065, 0.03),
                     (-0.17, 0.03)])
    o.append(prism(arrow, 0.022, M("white"), z0=0.03, bevel=0.008, segs=2, loc=(0, -0.01, 0)))
    return root(o)


def build_staff_pad():
    o = [pad_base(0.55, 24)]
    o.append(prism(kit.rrect_pts(0.40, 0.27, 0.05, 2), 0.018, M("white"), z0=0.03, bevel=0.006, segs=1,
                   loc=(0, -0.02, 0), bottom=False))
    o.append(prism(kit.rrect_pts(0.10, 0.05, 0.02, 2), 0.03, M("steel_dark"), z0=0.03, bottom=False,
                   loc=(0, 0.125, 0)))
    o.append(rcyl(0.055, 0.012, loc=(-0.10, -0.02, 0), z0=0.046, m=M("mustard"), verts=12, bevel=0))
    o.append(prism(kit.rrect_pts(0.16, 0.035, 0.017, 2), 0.01, M("cocoa"), z0=0.046, loc=(0.06, 0.0, 0), bottom=False))
    o.append(prism(kit.rrect_pts(0.11, 0.03, 0.015, 2), 0.01, M("gray"), z0=0.046, loc=(0.035, -0.06, 0), bottom=False))
    return root(o)


def paw(x, y, z, s, col):
    o = [prism(kit.circle_pts(0.055 * s, 10, 1.15, 0.9), 0.008, M(col), z0=z, loc=(x, y - 0.01 * s, 0),
               bottom=False)]
    for ang, dist in ((-50, 0.085), (-17, 0.10), (17, 0.10), (50, 0.085)):
        a = math.radians(90 + ang) + math.pi
        tx = x + math.cos(a) * dist * s * 0.95
        ty = y - 0.01 * s + math.sin(a) * dist * s
        o.append(prism(kit.circle_pts(0.024 * s, 7, 0.85, 1.1), 0.008, M(col), z0=z, loc=(tx, ty, 0),
                       bottom=False))
    return o


def build_register_stand():
    o = [prism(kit.rrect_pts(0.58, 0.58, 0.12, 3), 0.018, M("mustard"), z0=0.0, bevel=0.007, segs=2,
               bottom=False)]
    o.append(prism(kit.rrect_pts(0.48, 0.48, 0.08, 2), 0.004, M("cream"), z0=0.016, bottom=False))
    o.append(prism(kit.rrect_pts(0.44, 0.44, 0.065, 2), 0.004, M("mustard"), z0=0.018, bottom=False))
    o += paw(-0.095, 0.0, 0.022, 1.0, "cocoa")
    o += paw(0.095, 0.03, 0.022, 1.0, "cocoa")
    return root(o)


# ---------------------------------------------------------------------------
# World Tour machines: one per new menu item (food.py). Same base as st_fryer /
# st_soda (plinth, cabinet, steel worktop at z = 0.84), plus a tint-masked trim
# belt under the worktop that takes the restaurant's trim colour in game.
# Each has its own body colour and top silhouette; @out sits on a tray on the
# front-right of the worktop, @smoke where steam rises.
# ---------------------------------------------------------------------------
import random  # noqa: E402


def machine_base(w, d, body, top="steel"):
    """Cabinet + tint trim belt + worktop + feet. Returns (objs, front_y of the cabinet)."""
    bw, bd = w - 0.06, d - 0.10
    o = cabinet(bw, bd, 0.70, body, z0=0.07)
    o.append(rbox((bw + 0.02, bd + 0.02, 0.09), z0=0.69, m=T(), r=0.035, segs=2))
    o.append(rbox((w - 0.02, d - 0.04, 0.05), z0=0.79, m=M(top), r=0.022, segs=2))
    o += light_feet(bw - 0.14, bd - 0.14)
    return o, -bd / 2


def light_feet(w, d, h=0.075, r=0.04):
    """Same nubs as feet(), without the (invisible) bevel: 28 tris each."""
    return [rcyl(r, h, loc=(sx * w / 2, sy * d / 2, 0), z0=0.0, m=M("darkgray"), verts=8, bevel=0, r2=r * 0.8)
            for sx in (-1, 1) for sy in (-1, 1)]


def door(x, fy, w, h, zc, col, handle="top", hcol="steel_dark"):
    o = [rbox((w, 0.03, h), loc=(x, fy - 0.005, zc), m=M(col), r=0.025, segs=2)]
    if handle == "top":
        o += handle_bar(x, fy - 0.02, zc + h / 2 - 0.07, min(0.26, w * 0.5), col=hcol)
    elif handle in ("left", "right"):
        hx = x - w / 2 + 0.07 if handle == "left" else x + w / 2 - 0.07
        o += handle_bar(hx, fy - 0.02, zc, min(0.22, h * 0.5), col=hcol, vertical=True, out_=0.02)
    return o


def emblem(pts, x, fy, z, m, h=0.012, tilt=0.0, bevel=0.003):
    """Flat shape standing on a front face (drawing XY -> world XZ), extruded toward -Y."""
    return prism(kit.ccw(pts), h, m, loc=(x, fy - 0.018, z), rot=(90, tilt, 0), bevel=bevel, wn=False)


def ring_torus(R, r, loc, m, rot=None, maj=12, minr=6, sz=1.0, jitter=0.0, seed=1):
    o = B.torus(R, r, m=m, maj=maj, minr=minr, name="ring")
    rnd = random.Random(seed)
    for v in o.data.vertices:
        if jitter > 0:
            v.co *= 1.0 + rnd.uniform(-jitter, jitter)
        v.co.z *= sz
    o = kit.finish(o, angle=70)
    move([o], loc, rot=rot) if rot else move([o], loc)
    return o


def leaf_pts(L=0.12, W=0.035, n=6):
    right = [(W * math.sin(math.pi * k / n), -L / 2 + L * k / n) for k in range(n + 1)]
    left = [(-W * math.sin(math.pi * k / n), -L / 2 + L * k / n) for k in range(n - 1, 0, -1)]
    return right + left


def fish_pts(s=1.0):
    pts = [(s * 0.10 * math.cos(math.radians(a)), s * 0.055 * math.sin(math.radians(a))) for a in range(-150, 151, 30)]
    return pts + [(-s * 0.165, s * 0.060), (-s * 0.135, 0.0), (-s * 0.165, -s * 0.060)]


def flame_pts(s=1.0):
    return [(s * x, s * y) for x, y in ((0.0, 0.11), (0.05, 0.03), (0.06, -0.03), (0.03, -0.07), (-0.03, -0.07),
                                       (-0.06, -0.03), (-0.05, 0.03), (-0.02, 0.0), (-0.01, 0.06))]


def lumpy(amount=0.08, dz=0.006, seed=1, skip=(0,)):
    rnd = random.Random(seed)

    def fn(i, t, p):
        if i in skip:
            return p
        k = 1 + rnd.uniform(-amount * 0.6, amount)
        return (p[0] * k, p[1] * k, p[2] + rnd.uniform(-dz * 0.6, dz))
    return fn


# ---------------------------------------------------------------------------
# st_teabar 1.0 x 0.8: three tea urns on a back shelf + a pot of tapioca pearls
# ---------------------------------------------------------------------------
def build_st_teabar():
    body = "#A68CF2"
    o, fy = machine_base(1.0, 0.8, body)
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, "#F1EBFF", handle="right" if s < 0 else "left")
        o.append(emblem(leaf_pts(0.13, 0.04), x - s * 0.03, fy, 0.43, M("green"), tilt=-25 * s))
    # back shelf + three urns (caramel, matcha, rose) with taps and glass shine
    o.append(rbox((0.96, 0.20, 0.08), loc=(0, 0.25, 0), z0=0.84, m=M(body), r=0.03, segs=2))
    for x, tea in ((-0.34, "#D9A46A"), (-0.10, "#9CCB5A"), (0.14, "#F2A0B5")):
        y = 0.25
        o.append(lathe([(0.080, 0.92), (0.090, 0.93), (0.090, 0.96), (0.086, 0.97), (0.086, 1.26), (0.090, 1.27),
                        (0.090, 1.30), (0.078, 1.31), (0.050, 1.35), (0.0, 1.36)], 14,
                       [M("steel"), M(tea), M(body)], band_mat=[0, 0, 0, 1, 0, 0, 0, 2, 2], loc=(x, y, 0),
                       name="urn"))
        o.append(ball(0.022, loc=(x, y, 1.375), m=M("#F1EBFF"), seg=6, rings=4))
        o.append(rbox((0.014, 0.006, 0.20), loc=(x - 0.040, y - 0.078, 1.12), m=M("white"), r=0.003, segs=1,
                      rot=(0, 0, -28)))
        o.append(rcyl(0.013, 0.05, loc=(x, y - 0.105, 1.00), m=M("steel_dark"), verts=8, bevel=0, rot=(90, 0, 0)))
        o.append(rcyl(0.011, 0.035, loc=(x, y - 0.125, 0.975), m=M("steel_dark"), verts=8, bevel=0))
        o.append(rbox((0.024, 0.02, 0.07), loc=(x, y - 0.115, 1.045), m=M("cocoa"), r=0.008, segs=1, rot=(15, 0, 0)))
    # pot of tapioca pearls with a ladle
    px, py = -0.30, -0.13
    o.append(lathe([(0.10, 0.84), (0.115, 0.85), (0.125, 1.00), (0.134, 1.01), (0.128, 1.022), (0.118, 1.01),
                    (0.112, 0.97)], 16, [M("steel")], cap_top=True, loc=(px, py, 0), name="pot"))
    pearl = M("#3A2430")
    o.append(lathe([(0.113, 0.96), (0.110, 0.995), (0.080, 1.02), (0.040, 1.034), (0.0, 1.038)], 16, [pearl],
                   deform=lumpy(0.06, 0.006, 4), loc=(px, py, 0), name="pearls"))
    for k in range(5):
        a = TAU * k / 5
        rr = 0.07 if k % 2 else 0.035
        o.append(ball(0.021, loc=(px + rr * math.cos(a), py + rr * math.sin(a), 1.03 - rr * 0.15), m=pearl, seg=6,
                      rings=4))
    for s in (-1, 1):
        o.append(rbox((0.05, 0.03, 0.022), loc=(px + s * 0.145, py, 0.99), m=M("cocoa"), r=0.008, segs=1))
    o.append(tube([(px + 0.02, py + 0.01, 1.00), (px + 0.07, py + 0.06, 1.10), (px + 0.11, py + 0.10, 1.17)], 0.008,
                  M("steel_dark"), seg=6))
    # cup stack on the shelf, output tray front-right
    o.append(cup_stack(0.40, 0.25, 0.92, 3))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (px, py, 1.06))
    return root(o)


# ---------------------------------------------------------------------------
# st_juicer 1.0 x 0.8: glass hopper full of oranges on a press housing, lever, jug
# ---------------------------------------------------------------------------
def build_st_juicer():
    body, dark = "#8CCB3C", "#79B832"
    o, fy = machine_base(1.0, 0.8, body)
    o += door(-0.17, fy, 0.50, 0.46, 0.41, "#F2FAE6")
    o.append(rcyl(0.075, 0.02, loc=(-0.17, fy - 0.025, 0.38), m=M("#FF9A1E"), verts=18, bevel=0.006, rot=(90, 0, 0)))
    o.append(rcyl(0.060, 0.02, loc=(-0.17, fy - 0.031, 0.38), m=M("#FFD27A"), verts=18, bevel=0.004, rot=(90, 0, 0)))
    for a in (0, 60, 120):
        o.append(rbox((0.006, 0.012, 0.11), loc=(-0.17, fy - 0.040, 0.38), m=M("#FFB648"), r=0, rot=(0, a, 0)))
    for i in range(4):
        o.append(rbox((0.22, 0.02, 0.025), loc=(0.27, fy - 0.01, 0.26 + i * 0.07), m=M("#5E9A22"), r=0.008, segs=1))
    # press housing with a juice window, spout and jug
    hx, hy = -0.16, 0.12
    o.append(rbox((0.46, 0.38, 0.40), loc=(hx, hy, 0), z0=0.84, m=M(dark), r=0.06, segs=3))
    o.append(rbox((0.32, 0.02, 0.17), loc=(hx, hy - 0.19, 1.115), m=M("glass"), r=0.03, segs=2))
    o.append(rbox((0.28, 0.022, 0.08), loc=(hx, hy - 0.193, 1.07), m=M("#FFA53A"), r=0.02, segs=2))
    o.append(rcyl(0.024, 0.08, loc=(hx, hy - 0.22, 0.99), m=M("steel"), verts=10, bevel=0.006, rot=(90, 0, 0)))
    o.append(rcyl(0.020, 0.04, loc=(hx, hy - 0.25, 0.965), m=M("steel_dark"), verts=10, bevel=0.005, r2=0.014))
    jy = -0.16
    jug = lathe([(0.050, 0.84), (0.056, 0.85), (0.060, 0.905), (0.064, 0.94), (0.060, 0.945), (0.058, 0.905)], 14,
                [M("#FFA53A"), M("glass")], band_mat=[0, 0, 1, 1, 1], cap_bot=True, cap_top=True, loc=(hx, jy, 0),
                name="jug")
    jug.data.polygons[-1].material_index = 0
    o.append(jug)
    o.append(tube([(hx + 0.058, jy, 0.93), (hx + 0.092, jy, 0.925), (hx + 0.096, jy, 0.885), (hx + 0.056, jy, 0.865)],
                  0.010, M("glass"), seg=6))
    # glass hopper heaped with oranges
    o.append(lathe([(0.10, 1.22), (0.13, 1.25), (0.20, 1.34), (0.215, 1.40), (0.205, 1.415), (0.19, 1.40),
                    (0.17, 1.33)], 18, [M("glass"), M(dark)], band_mat=[0, 0, 0, 1, 1, 0], cap_top=True,
                   loc=(hx, hy, 0), name="hopper"))
    orange = M("#FF9A1E")
    for k, a in enumerate((20, 92, 164, 236, 308)):
        ar = math.radians(a)
        o.append(ball(0.062, loc=(hx + 0.10 * math.cos(ar), hy + 0.10 * math.sin(ar), 1.38), m=orange, seg=8,
                      rings=6, jitter=0.03, seed=k))
    o.append(ball(0.064, loc=(hx + 0.01, hy - 0.01, 1.45), m=orange, seg=10, rings=7, jitter=0.03, seed=9))
    o.append(prism(kit.ccw(leaf_pts(0.07, 0.02)), 0.006, M("green"), loc=(hx + 0.02, hy - 0.02, 1.51),
                   rot=(0, 0, 35), wn=False))
    # press lever on the right side
    o.append(rcyl(0.045, 0.04, loc=(hx + 0.25, hy, 1.10), m=M("steel_dark"), verts=12, bevel=0.008, rot=(0, 90, 0)))
    o.append(tube([(hx + 0.26, hy, 1.10), (hx + 0.30, hy - 0.04, 1.24), (hx + 0.32, hy - 0.07, 1.38)], 0.014,
                  M("steel"), seg=8))
    o.append(ball(0.036, loc=(hx + 0.322, hy - 0.072, 1.40), m=M("tomato"), seg=10, rings=6))
    # crate of oranges (back right) + output tray
    o.append(rbox((0.24, 0.20, 0.10), loc=(0.33, 0.22, 0), z0=0.84, m=M("wood"), r=0.015, segs=1))
    o.append(rbox((0.25, 0.21, 0.025), loc=(0.33, 0.22, 0), z0=0.90, m=M("wood_dark"), r=0.01, segs=1))
    for k, (dx, dy) in enumerate(((-0.06, -0.03), (0.05, -0.04), (0.0, 0.05))):
        o.append(ball(0.050, loc=(0.33 + dx, 0.22 + dy, 0.97), m=orange, seg=8, rings=6, jitter=0.03, seed=20 + k))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (hx, hy, 1.52))
    return root(o)


# ---------------------------------------------------------------------------
# st_nuggets 1.0 x 1.0: round pressure fryer with a lock wheel, glowing lava trims
# ---------------------------------------------------------------------------
def build_st_nuggets():
    body = "#4A3A55"
    lava = E("#FF6A1A", 1.6)
    o, fy = machine_base(1.0, 1.0, body)
    o += door(-0.14, fy, 0.54, 0.48, 0.41, "#615173", hcol="steel")
    o.append(emblem(flame_pts(0.9), -0.14, fy, 0.37, lava))
    for i in range(3):
        o.append(rbox((0.20, 0.02, 0.022), loc=(0.29, fy - 0.01, 0.30 + i * 0.07), m=lava, r=0.008, segs=1))
    # pressure pot: steel body, lava band, domed lid, clamps, lock wheel, valve
    px, py = -0.12, 0.08
    o.append(lathe([(0.24, 0.84), (0.27, 0.86), (0.28, 0.90), (0.28, 1.10), (0.29, 1.12), (0.29, 1.155)], 20,
                   [M("steel")], loc=(px, py, 0), name="pot"))
    o.append(lathe([(0.2815, 0.925), (0.2865, 0.93), (0.2865, 0.97), (0.2815, 0.975)], 20, [lava], loc=(px, py, 0),
                   name="lavaband"))
    o.append(lathe([(0.292, 1.15), (0.285, 1.19), (0.24, 1.25), (0.14, 1.30), (0.0, 1.315)], 20,
                   [M("steel_dark")], loc=(px, py, 0), name="lid"))
    for a in (45, 135, 225, 315):
        ar = math.radians(a)
        o.append(rbox((0.06, 0.045, 0.07), loc=(px + 0.29 * math.cos(ar), py + 0.29 * math.sin(ar), 1.15),
                      m=M(body), r=0.012, segs=1, rot=(0, 0, a)))
    for s in (-1, 1):
        o.append(rbox((0.07, 0.11, 0.04), loc=(px + s * 0.31, py, 1.04), m=M("cocoa"), r=0.015, segs=1))
    o.append(rcyl(0.022, 0.12, loc=(px, py, 0), z0=1.30, m=M("steel_dark"), verts=8, bevel=0))
    o.append(ring_torus(0.11, 0.017, (px, py, 1.42), M("tomato"), maj=18, minr=6))
    o.append(rcyl(0.035, 0.04, loc=(px, py, 1.42), m=M("tomato"), verts=10, bevel=0.008))
    for a in (0, 60, 120):
        o.append(rbox((0.22, 0.018, 0.018), loc=(px, py, 1.42), m=M("steel_dark"), r=0.006, segs=1, rot=(0, 0, a)))
    vx, vy = px + 0.07, py - 0.13
    o.append(rcyl(0.022, 0.06, loc=(vx, vy, 0), z0=1.27, m=M("steel"), verts=8, bevel=0.006))
    o.append(ball(0.022, loc=(vx, vy, 1.34), m=lava, seg=8, rings=5))
    # control panel with a gauge (back right)
    o.append(rbox((0.30, 0.12, 0.34), loc=(0.30, 0.40, 0), z0=0.84, m=M(body), r=0.04, segs=2))
    o.append(rcyl(0.080, 0.02, loc=(0.30, 0.335, 1.06), m=M("steel_dark"), verts=18, bevel=0.006, rot=(90, 0, 0)))
    o.append(rcyl(0.066, 0.02, loc=(0.30, 0.325, 1.06), m=M("cream"), verts=18, bevel=0.004, rot=(90, 0, 0)))
    o.append(rbox((0.008, 0.01, 0.055), loc=(0.315, 0.312, 1.075), m=M("tomato"), r=0, rot=(0, 35, 0)))
    o.append(ball(0.022, loc=(0.40, 0.335, 0.94), m=lava, seg=8, rings=5))
    o.append(shallow_tray(0.24, 0.32, 0.34, -0.24, 0.84))
    B.anchor("out", (0.34, -0.24, 0.85))
    B.anchor("smoke", (vx, vy, 1.37))
    return root(o)


# ---------------------------------------------------------------------------
# st_softserve 1.0 x 0.8: tall sky tower with a rounded top, twin swirl heads, swirl sign
# ---------------------------------------------------------------------------
def swirl_lathe(x, y, z, r, h, seg=14, cols=("#C9B4FF", "#9FDCFF")):
    prof = [(r * 0.95, 0.0), (r * 1.15, 0.13), (r * 1.08, 0.27), (r * 0.92, 0.40), (r * 0.94, 0.50), (r * 0.76, 0.62),
            (r * 0.62, 0.74), (r * 0.40, 0.86), (r * 0.18, 0.95), (0.0, 1.0)]
    prof = [(rr, z + h * zz) for rr, zz in prof]
    pitch = h * 0.36

    def ph(t, zz):
        return t - (zz - z) * TAU / pitch

    def twist(i, t, p):
        k = 1 + 0.09 * math.cos(ph(t, p[2]))
        return (p[0] * k, p[1] * k, p[2])

    def stripe(i, j):
        zz = (prof[i][1] + prof[i + 1][1]) / 2
        return 0 if math.cos(ph((j + 0.5) * TAU / seg, zz) + 0.9) > -0.1 else 1
    return lathe(prof, seg, [M(cols[0]), M(cols[1])], deform=twist, face_mat=stripe, loc=(x, y, 0), name="swirl")


def build_st_softserve():
    o, fy = machine_base(1.0, 0.8, "offwhite")
    sky, navy = "#8FD8FF", "navy"
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, navy, handle="right" if s < 0 else "left", hcol="steel")
        o.append(emblem(kit.star_pts(5, 0.055, 0.024), x + s * 0.03, fy, 0.46, M("mustard")))
        o.append(emblem(kit.star_pts(5, 0.026, 0.011), x + s * 0.10, fy, 0.30, M("#FFF1A8")))
    # tower with a barrel top and a navy band
    tx, ty = -0.10, 0.14
    o.append(rbox((0.60, 0.40, 0.62), loc=(tx, ty, 0), z0=0.84, m=M(sky), r=0.07, segs=3))
    o.append(rbox((0.62, 0.42, 0.04), loc=(tx, ty, 0), z0=1.44, m=M(navy), r=0.018, segs=1))
    o.append(rcyl(0.20, 0.60, loc=(tx, ty, 1.47), m=M("white"), verts=20, bevel=0.03, rot=(0, 90, 0)))
    o.append(rbox((0.44, 0.02, 0.15), loc=(tx, ty - 0.205, 1.33), m=M(navy), r=0.03, segs=2))
    for k, (dx, dz, sz) in enumerate(((-0.13, 0.02, 0.030), (0.0, -0.03, 0.020), (0.13, 0.025, 0.026))):
        o.append(prism(kit.star_pts(5, sz, sz * 0.45), 0.008, M("mustard"), loc=(tx + dx, ty - 0.215, 1.33 + dz),
                       rot=(90, 0, 0), wn=False))
    # dispensing head, nozzles, pull handles, drip tray with a cone being filled
    o.append(rbox((0.50, 0.12, 0.11), loc=(tx, ty - 0.24, 1.16), m=M("white"), r=0.04, segs=2))
    for nx in (tx - 0.13, tx + 0.13):
        o.append(rcyl(0.032, 0.05, loc=(nx, ty - 0.26, 1.085), m=M("steel"), verts=8, bevel=0.006, r2=0.02))
        o.append(rbox((0.035, 0.03, 0.15), loc=(nx, ty - 0.31, 1.23), m=M("steel_dark"), r=0.012, segs=1,
                      rot=(25, 0, 0)))
        o.append(ball(0.03, loc=(nx, ty - 0.342, 1.30), m=M("pink"), seg=6, rings=4))
    o.append(rbox((0.52, 0.18, 0.03), loc=(tx, -0.15, 0), z0=0.84, m=M("steel_dark"), r=0.012, segs=1))
    for i in range(4):
        o.append(rbox((0.48, 0.012, 0.012), loc=(tx, -0.215 + i * 0.044, 0.876), m=M("steel"), r=0, segs=1))
    cx, cy = tx - 0.13, -0.12
    o.append(lathe([(0.008, 0.882), (0.022, 0.92), (0.034, 0.955), (0.037, 0.962)], 10, [M("#E3A85C"), M("#C98A44")],
                   cap_bot=True, face_mat=lambda i, j: (i + j) % 2, loc=(cx, cy, 0), name="cone"))
    o.append(swirl_lathe(cx, cy, 0.955, 0.034, 0.075, seg=10))
    # cone tower (back right)
    prof = [(0.018, 0.84)]
    for i in range(4):
        zz = 0.84 + i * 0.03
        prof += [(0.044, zz + 0.075), (0.047, zz + 0.08)]
        if i < 3:
            prof.append((0.0355, zz + 0.08))
    prof += [(0.040, 0.84 + 3 * 0.03 + 0.082), (0.0, 0.84 + 3 * 0.03 + 0.03)]
    o.append(lathe(prof, 12, [M("#E3A85C"), M("#C98A44")], face_mat=lambda i, j: (i + j) % 2, loc=(0.38, 0.24, 0),
                   name="cones"))
    # swirl sign on the barrel top
    o.append(swirl_lathe(tx, ty, 1.64, 0.10, 0.19, seg=14))
    o.append(shallow_tray(0.24, 0.30, 0.36, -0.17, 0.84))
    B.anchor("out", (0.36, -0.17, 0.85))
    B.anchor("smoke", (tx + 0.20, ty, 1.68))
    return root(o)


# ---------------------------------------------------------------------------
# st_fishfryer 1.0 x 1.0: navy fryer with a porthole, waves, an open lid with a fish
# ---------------------------------------------------------------------------
def build_st_fishfryer():
    body = "#2E4E8C"
    aqua = M("#3FC6D6")
    o, fy = machine_base(1.0, 1.0, body)
    # porthole (brass ring, glass, shine, rivets) + door + wave band
    hx, hz = -0.20, 0.44
    o.append(rcyl(0.15, 0.04, loc=(hx, fy - 0.01, hz), m=M("gold_dark"), verts=20, bevel=0.012, rot=(90, 0, 0)))
    o.append(rcyl(0.115, 0.04, loc=(hx, fy - 0.02, hz), m=M("glass"), verts=20, bevel=0.01, rot=(90, 0, 0)))
    o.append(rbox((0.022, 0.01, 0.12), loc=(hx - 0.04, fy - 0.042, hz + 0.01), m=M("white"), r=0.005, segs=1,
                  rot=(0, 30, 0)))
    for k in range(6):
        a = TAU * k / 6 + 0.5
        o.append(ball(0.011, loc=(hx + 0.133 * math.cos(a), fy - 0.032, hz + 0.133 * math.sin(a)), m=M("gold"),
                      seg=6, rings=4))
    o += door(0.25, fy, 0.32, 0.46, 0.41, "#3D63A8", handle="left", hcol="gold_dark")
    wave = [(-0.45, 0.0), (0.45, 0.0)]
    wave += [(x / 100.0, 0.055 + 0.02 * math.sin(x / 100.0 * TAU / 0.18)) for x in range(45, -46, -5)]
    o.append(prism(wave, 0.012, aqua, loc=(0, fy, 0.10), rot=(90, 0, 0), wn=False))
    # fry vat with a long basket of fish fillets
    vx, vy = -0.12, 0.0
    o.append(frame_ring(0.64, 0.56, vx, vy, 0.83, 0.93, wall=0.05))
    o.append(rbox((0.56, 0.48, 0.03), loc=(vx, vy, 0), z0=0.84, m=M("#F2A93B"), r=0.01, segs=1))
    o.append(frame_ring(0.44, 0.30, vx, vy - 0.02, 0.865, 0.935, wall=0.022, r=0.03, col="steel_dark"))
    for s in (-1, 1):
        o.append(prism(kit.ccw(fish_pts(0.85)), 0.024, M("#F7C85E"), z0=0.876, bevel=0.007, segs=1,
                       loc=(vx + s * 0.10, vy - 0.02 + s * 0.02, 0), rot=(0, 0, 180 if s > 0 else 0)))
    for s in (-1, 1):
        o.append(tube([(vx + s * 0.03, vy - 0.17, 0.92), (vx + s * 0.03, vy - 0.30, 0.99)], 0.009, M("steel_dark"),
                      seg=6))
    o.append(rbox((0.13, 0.11, 0.045), loc=(vx, vy - 0.35, 1.01), m=aqua, r=0.02, segs=2, rot=(-26, 0, 0)))
    # lid hinged open at the back, fish emblem facing front
    tilt = 10
    th = math.radians(tilt)
    up = Vector((0, math.sin(th), math.cos(th)))
    nf = Vector((0, -math.cos(th), math.sin(th)))
    c = Vector((vx, 0.29, 0.93)) + up * 0.28
    o.append(rbox((0.66, 0.035, 0.56), loc=tuple(c), m=M(body), r=0.02, segs=2, rot=(-tilt, 0, 0)))
    o.append(rbox((0.60, 0.012, 0.50), loc=tuple(c + nf * 0.018), m=M("steel"), r=0.012, segs=1, rot=(-tilt, 0, 0)))
    o.append(prism(kit.ccw(fish_pts(1.25)), 0.012, aqua, loc=tuple(c + nf * 0.023 + up * 0.04),
                   rot=(90 - tilt, 0, 0), bevel=0.004, wn=False))
    o.append(ball(0.014, loc=tuple(c + nf * 0.036 + up * 0.06 + Vector((0.07, 0, 0))), m=M("navy"), seg=6, rings=4))
    for k in range(3):
        o.append(rbox((0.30 - k * 0.07, 0.008, 0.012), loc=tuple(c + nf * 0.026 - up * (0.12 + k * 0.035)),
                      m=M("white"), r=0, rot=(-tilt, 0, 0)))
    o.append(rbox((0.22, 0.05, 0.03), loc=tuple(Vector((vx, 0.29, 0.93)) + up * 0.565 + nf * 0.02), m=M("gold_dark"),
                  r=0.012, segs=1, rot=(-tilt, 0, 0)))
    # bowl of breadcrumbs (back right) + output tray
    o.append(lathe([(0.06, 0.84), (0.10, 0.87), (0.11, 0.92), (0.105, 0.926), (0.095, 0.905)], 14, [M("white")],
                   cap_bot=True, cap_top=True, loc=(0.33, 0.30, 0), name="bowl"))
    o.append(lathe([(0.098, 0.904), (0.07, 0.93), (0.0, 0.942)], 14, [M("#E9B062")], deform=lumpy(0.08, 0.004, 7),
                   loc=(0.33, 0.30, 0), name="crumbs"))
    o.append(shallow_tray(0.24, 0.32, 0.34, -0.24, 0.84))
    B.anchor("out", (0.34, -0.24, 0.85))
    B.anchor("smoke", (vx, vy, 1.00))
    return root(o)


# ---------------------------------------------------------------------------
# st_spinner 1.0 x 0.8: candy-striped cabinet, wide spinning bowl with a fluff cloud
# ---------------------------------------------------------------------------
def build_st_spinner():
    body = "#FF6FA8"
    o, fy = machine_base(1.0, 0.8, body)
    for i in range(5):
        o.append(rbox((0.075, 0.02, 0.56), loc=(-0.36 + i * 0.18, fy - 0.004, 0.42), m=M("white"), r=0.02, segs=2))
    o.append(rcyl(0.09, 0.03, loc=(0.0, fy - 0.03, 0.44), m=M("white"), verts=18, bevel=0.008, rot=(90, 0, 0)))
    o.append(ring_torus(0.055, 0.014, (0.0, fy - 0.045, 0.44), M(body), rot=(90, 0, 0), maj=14, minr=5))
    o.append(ball(0.022, loc=(0.0, fy - 0.045, 0.44), m=M("#A9DDFF"), seg=8, rings=5))
    # pedestal, bowl, spinner head, candy cloud
    bx, by = -0.12, 0.04
    o.append(rcyl(0.14, 0.16, loc=(bx, by, 0), z0=0.84, m=M(body), verts=18, bevel=0.02))
    o.append(lathe([(0.13, 0.99), (0.22, 1.02), (0.31, 1.09), (0.345, 1.18), (0.35, 1.20), (0.335, 1.21),
                    (0.32, 1.19), (0.29, 1.12), (0.20, 1.06)], 24, [M("steel"), M("white")],
                   band_mat=[0, 0, 0, 1, 1, 1, 0, 0], cap_top=True, loc=(bx, by, 0), name="bowl"))
    o.append(rcyl(0.06, 0.07, loc=(bx, by, 0), z0=1.06, m=M("steel_dark"), verts=12, bevel=0.01))
    o.append(rcyl(0.07, 0.025, loc=(bx, by, 0), z0=1.125, m=M(body), verts=12, bevel=0.008))
    # floss cloud filling the bowl, two-tone puffs, a paper stick being twirled in it
    o.append(lathe([(0.315, 1.16), (0.30, 1.21), (0.24, 1.26), (0.15, 1.30), (0.07, 1.32), (0.0, 1.325)], 16,
                   [M("#FF9EC8")], deform=lumpy(0.12, 0.02, 41), loc=(bx, by, 0), name="floss"))
    for k, c in enumerate(("#FFC6DF", "#A9DDFF", "#FFC6DF", "#A9DDFF", "#FFC6DF")):
        a = TAU * k / 5 + 0.6
        rr = 0.20 if k < 4 else 0.0
        o.append(ball(0.07, loc=(bx + rr * math.cos(a), by + rr * math.sin(a), 1.25 + (0.07 if k == 4 else 0)),
                      m=M(c), seg=8, rings=6, jitter=0.12, seed=40 + k))
    o.append(rcyl(0.013, 0.30, loc=(bx + 0.10, by + 0.06, 1.37), m=M("white"), verts=8, bevel=0, rot=(-20, 35, 0)))
    # sugar jar with coloured layers (back right) + cup of paper sticks
    jx, jy = 0.38, 0.24
    o.append(lathe([(0.06, 0.84), (0.07, 0.85), (0.07, 0.90), (0.07, 0.95), (0.07, 1.00), (0.07, 1.06),
                    (0.06, 1.08)], 14, [M("#FF8FB1"), M("white"), M("#A9DDFF"), M("#FFE27A"), M("glass")],
                   band_mat=[0, 0, 1, 2, 3, 4], loc=(jx, jy, 0), name="jar"))
    o.append(rcyl(0.066, 0.04, loc=(jx, jy, 0), z0=1.075, m=M(body), verts=14, bevel=0.01))
    o.append(ball(0.022, loc=(jx, jy, 1.13), m=M("white"), seg=8, rings=5))
    sx, sy = 0.20, 0.30
    o.append(lathe([(0.040, 0.84), (0.046, 0.85), (0.050, 0.95), (0.047, 0.955), (0.044, 0.93)], 12, [M("#A9DDFF")],
                   cap_bot=True, cap_top=True, loc=(sx, sy, 0), name="stickcup"))
    for k, (dx, dy, tx, ty) in enumerate(((0.0, 0.0, 0, 0), (0.018, 0.01, 8, -6), (-0.016, 0.012, -9, -4),
                                          (0.006, -0.018, 4, 9), (-0.01, -0.012, -5, 7))):
        o.append(rcyl(0.0075, 0.24, loc=(sx + dx, sy + dy, 1.02), m=M("white"), verts=6, bevel=0, rot=(ty, tx, 0)))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (bx, by, 1.28))
    return root(o)


# ---------------------------------------------------------------------------
# st_roller 1.0 x 0.8: hot-dog roller grill under a striped (tint) canopy, bun warmer
# ---------------------------------------------------------------------------
def build_st_roller():
    body = "#FF8A2E"
    o, fy = machine_base(1.0, 0.8, body)
    # bun warmer window with buns, drawer, side door
    o.append(rbox((0.56, 0.03, 0.28), loc=(-0.15, fy - 0.005, 0.50), m=M("steel"), r=0.025, segs=2))
    o.append(rbox((0.48, 0.035, 0.20), loc=(-0.15, fy - 0.008, 0.50), m=M("glass"), r=0.02, segs=2))
    for i in range(3):
        o.append(rbox((0.12, 0.03, 0.065), loc=(-0.30 + i * 0.15, fy - 0.012, 0.47), m=M("bun"), r=0.028, segs=2))
    o += handle_bar(-0.15, fy - 0.02, 0.675, 0.24)
    o += door(-0.15, fy, 0.56, 0.16, 0.22, "#FFC08A", handle=None)
    o.append(rbox((0.12, 0.03, 0.03), loc=(-0.15, fy - 0.03, 0.25), m=M("steel_dark"), r=0.01, segs=1))
    o += door(0.27, fy, 0.30, 0.46, 0.41, "#FFC08A", handle="left")
    # roller bed: rails, steel rollers, sausages in the grooves
    rx, ry = -0.14, 0.0
    o.append(rbox((0.68, 0.50, 0.06), loc=(rx, ry, 0), z0=0.84, m=M("steel_dark"), r=0.02, segs=1))
    for s in (-1, 1):
        o.append(rbox((0.70, 0.04, 0.05), loc=(rx, ry + s * 0.25, 0), z0=0.88, m=M("steel"), r=0.015, segs=1))
    for i in range(7):
        o.append(rcyl(0.022, 0.44, loc=(rx - 0.27 + i * 0.09, ry, 0.925), m=M("steel"), verts=10, bevel=0,
                      rot=(90, 0, 0)))
    ys = [-0.175, -0.168, -0.15, -0.08, 0.0, 0.08, 0.15, 0.168, 0.175]
    radii = [0.006, 0.017, 0.022, 0.023, 0.023, 0.023, 0.022, 0.017, 0.006]
    for k in range(6):
        if k == 4:
            continue
        x = rx - 0.225 + k * 0.09
        o.append(tube([(x, y, 0.945) for y in ys], 0.023, M("#C4513A"), seg=8, radii=radii, name="sausage"))
    # canopy on two back poles (tint-masked stripes)
    for s in (-1, 1):
        o.append(rcyl(0.018, 0.92, loc=(s * 0.45, 0.33, 0), z0=0.84, m=M("steel"), verts=8, bevel=0))
        o.append(ball(0.028, loc=(s * 0.45, 0.33, 1.79), m=M("mustard"), seg=8, rings=5))
    o += striped_awning(-0.50, 0.50, 6, 0.38, -0.12, 1.76, 1.58, thick=0.035, drop=0.08, name="canopy")
    # condiments (back right) + output tray
    o += squeeze_bottle(0.30, 0.25, 0.84, "tomato")
    o += squeeze_bottle(0.42, 0.25, 0.84, "mustard")
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (rx, ry, 1.02))
    return root(o)


# ---------------------------------------------------------------------------
# st_coffee 1.0 x 0.8: cream espresso machine with a copper dome, twin heads, grinder
# ---------------------------------------------------------------------------
def build_st_coffee():
    body = "#7A4B33"
    copper = M("#D9824B", metal=0.3, rough=0.35)
    o, fy = machine_base(1.0, 0.8, body)
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, "cream", handle="right" if s < 0 else "left", hcol="#B8653A")
        o.append(prism(kit.circle_pts(0.05, 12, 0.72, 1.0), 0.012, M("#5A3426"), loc=(x - s * 0.03, fy - 0.018, 0.43),
                       rot=(90, 25 * s, 0), bevel=0.004, wn=False))
        o.append(rbox((0.009, 0.012, 0.075), loc=(x - s * 0.03, fy - 0.032, 0.43), m=M("cream"), r=0, rot=(0, 25 * s, 0)))
    # espresso machine body
    ex, ey = -0.10, 0.14
    o.append(rbox((0.64, 0.40, 0.36), loc=(ex, ey, 0), z0=0.84, m=M("cream"), r=0.05, segs=2))
    o.append(rbox((0.66, 0.42, 0.05), loc=(ex, ey, 0), z0=1.18, m=M(body), r=0.025, segs=2))
    o.append(rbox((0.56, 0.08, 0.06), loc=(ex, ey - 0.23, 1.03), m=M("steel"), r=0.02, segs=1))
    o.append(rbox((0.52, 0.18, 0.03), loc=(ex, -0.13, 0), z0=0.84, m=M("steel_dark"), r=0.012, segs=1))
    for i in range(3):
        o.append(rbox((0.48, 0.012, 0.012), loc=(ex, -0.19 + i * 0.05, 0.876), m=M("steel"), r=0, segs=1))
    for gx in (ex - 0.14, ex + 0.14):
        o.append(rcyl(0.045, 0.04, loc=(gx, ey - 0.25, 0), z0=0.96, m=M("steel_dark"), verts=12, bevel=0.008))
        o.append(rbox((0.035, 0.13, 0.03), loc=(gx, ey - 0.33, 0.975), m=M("cocoa"), r=0.012, segs=1, rot=(-8, 0, 0)))
        cup = lathe([(0.025, 0.876), (0.030, 0.881), (0.034, 0.93), (0.032, 0.935), (0.029, 0.92)], 10,
                    [M("white"), M("#6B3A26")], band_mat=[0, 0, 0, 0], cap_bot=True, cap_top=True,
                    loc=(gx, ey - 0.25, 0), name="cup")
        cup.data.polygons[-1].material_index = 1
        o.append(cup)
    # pressure gauge, steam wand
    o.append(rcyl(0.058, 0.018, loc=(ex, ey - 0.203, 1.12), m=copper, verts=16, bevel=0.005, rot=(90, 0, 0)))
    o.append(rcyl(0.047, 0.018, loc=(ex, ey - 0.21, 1.12), m=M("white"), verts=16, bevel=0.004, rot=(90, 0, 0)))
    o.append(rbox((0.006, 0.01, 0.04), loc=(ex + 0.01, ey - 0.222, 1.13), m=M("tomato"), r=0, rot=(0, 35, 0)))
    o.append(tube([(ex + 0.28, ey - 0.18, 1.12), (ex + 0.30, ey - 0.24, 1.06), (ex + 0.31, ey - 0.26, 0.95)], 0.009,
                  M("steel_dark"), seg=6))
    o.append(ball(0.024, loc=(ex + 0.28, ey - 0.18, 1.12), m=copper, seg=8, rings=5))
    # copper dome + finial, cups warming on top
    o.append(lathe([(0.15, 1.225), (0.145, 1.28), (0.11, 1.33), (0.05, 1.36), (0.0, 1.365)], 18, [copper],
                   loc=(ex, ey, 0), name="dome"))
    o.append(ball(0.028, loc=(ex, ey, 1.385), m=copper, seg=10, rings=6))
    for cx in (ex - 0.25, ex + 0.25):
        o.append(lathe([(0.030, 1.23), (0.034, 1.232), (0.030, 1.275), (0.024, 1.28), (0.0, 1.281)], 10,
                       [M("white")], loc=(cx, ey + 0.08, 0), name="topcup"))
    # bean grinder (back right): dark bean-filled hopper with a glass top band
    gx, gy = 0.34, 0.24
    o.append(rbox((0.18, 0.18, 0.20), loc=(gx, gy, 0), z0=0.84, m=M(body), r=0.03, segs=2))
    o.append(rbox((0.05, 0.05, 0.05), loc=(gx, gy - 0.10, 0.97), m=M("steel_dark"), r=0.01, segs=1))
    o.append(lathe([(0.035, 1.04), (0.05, 1.06), (0.085, 1.20), (0.09, 1.25), (0.088, 1.27)], 14,
                   [M("#4A2A1E"), M("glass")], band_mat=[0, 0, 1, 1], loc=(gx, gy, 0), name="hopper"))
    o.append(lathe([(0.091, 1.265), (0.092, 1.285), (0.06, 1.305), (0.0, 1.31)], 14, [M("cocoa")], loc=(gx, gy, 0),
                   name="hlid"))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (ex, ey, 1.42))
    return root(o)


# ---------------------------------------------------------------------------
# st_donut 1.0 x 1.0: oil trough with floating donuts, batter funnel on a gantry, cooling rack
# ---------------------------------------------------------------------------
def frosted_donut(x, y, z, frost, R=0.055, r=0.024, seg=12):
    dough = ring_torus(R, r, (x, y, z + r * 0.8), M("#E3A05A"), maj=seg, minr=6, sz=0.8)
    prof = []
    for phi in (-15, 40, 90, 140, 195):
        p = math.radians(phi)
        prof.append((R + (r + 0.003) * math.cos(p), z + r * 0.8 + (r * 0.8 + 0.003) * math.sin(p)))
    icing = lathe(prof, seg, [M(frost)], loc=(x, y, 0), name="icing")
    return [dough, icing]


def build_st_donut():
    body = "#3DDC97"
    o, fy = machine_base(1.0, 1.0, body)
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, "offwhite", handle="right" if s < 0 else "left")
    o.append(ring_torus(0.07, 0.03, (-0.26, fy - 0.03, 0.44), M("#FF8FB1"), rot=(90, 0, 0), maj=14, minr=5))
    o.append(ring_torus(0.07, 0.03, (0.26, fy - 0.03, 0.44), M("#6B3A26"), rot=(90, 0, 0), maj=14, minr=5))
    # oil trough with four floating donuts
    tx, ty = 0.0, 0.22
    o.append(frame_ring(0.92, 0.36, tx, ty, 0.83, 0.95, wall=0.05))
    o.append(rbox((0.84, 0.28, 0.03), loc=(tx, ty, 0), z0=0.86, m=M("#F2A93B"), r=0.01, segs=1))
    for i, x in enumerate((-0.30, -0.10, 0.10, 0.30)):
        o.append(ring_torus(0.055, 0.024, (x, ty, 0.905), M("#E3A05A" if i % 2 else "#D08A45"), maj=12, minr=5,
                            sz=0.8))
    # batter funnel on a back post + arm, crank, drip
    hx, hy = -0.30, ty
    o.append(rbox((0.07, 0.07, 0.66), loc=(hx, 0.44, 0), z0=0.84, m=M(body), r=0.02, segs=2))
    o.append(rbox((0.07, 0.30, 0.06), loc=(hx, 0.32, 0), z0=1.44, m=M(body), r=0.02, segs=2))
    funnel = lathe([(0.022, 1.10), (0.035, 1.14), (0.16, 1.36), (0.175, 1.44), (0.17, 1.45), (0.155, 1.44)], 16,
                   [M("steel"), M("#FFE7B0")], band_mat=[0, 0, 0, 0, 0], cap_top=True, loc=(hx, hy, 0), name="funnel")
    funnel.data.polygons[-1].material_index = 1
    o.append(funnel)
    o.append(ring_torus(0.168, 0.016, (hx, hy, 1.40), M(body), maj=18, minr=5))
    o.append(rcyl(0.018, 0.05, loc=(hx, hy, 0), z0=1.06, m=M("steel_dark"), verts=8, bevel=0.004))
    o.append(ball(0.016, loc=(hx, hy, 1.035), m=M("#FFE7B0"), seg=8, rings=5, scale=(1, 1, 1.4)))
    o.append(tube([(hx + 0.165, hy, 1.33), (hx + 0.23, hy, 1.33), (hx + 0.23, hy - 0.07, 1.33)], 0.010,
                  M("steel_dark"), seg=6))
    o.append(ball(0.028, loc=(hx + 0.23, hy - 0.075, 1.33), m=M("#FF8FB1"), seg=8, rings=5))
    # cooling rack with two frosted donuts (front left)
    rkx, rky = -0.20, -0.22
    o.append(rbox((0.40, 0.24, 0.015), loc=(rkx, rky, 0), z0=0.88, m=M("steel"), r=0.006, segs=1))
    for s in (-1, 1):
        o.append(rbox((0.015, 0.24, 0.04), loc=(rkx + s * 0.19, rky, 0), z0=0.84, m=M("steel_dark"), r=0.005,
                      segs=1))
    for i in range(4):
        o.append(rbox((0.012, 0.22, 0.008), loc=(rkx - 0.12 + i * 0.08, rky, 0.897), m=M("steel_dark"), r=0, segs=1))
    o += frosted_donut(rkx - 0.095, rky, 0.895, "#FF8FB1")
    o += frosted_donut(rkx + 0.095, rky, 0.895, "#6B3A26")
    o.append(shallow_tray(0.24, 0.32, 0.34, -0.24, 0.84))
    B.anchor("out", (0.34, -0.24, 0.85))
    B.anchor("smoke", (0.08, ty, 1.00))
    return root(o)


# ---------------------------------------------------------------------------
# st_popcorn 1.0 x 0.8: red cart on wagon wheels with a glass kettle box and a roof
# ---------------------------------------------------------------------------
def wagon_wheel(x, y, z, R=0.27, side=1):
    o = [rcyl(R, 0.05, loc=(x, y, z), m=M("cocoa"), verts=20, bevel=0.015, rot=(0, 90, 0)),
         rcyl(R - 0.05, 0.056, loc=(x, y, z), m=M("#E23B3B"), verts=20, bevel=0, rot=(0, 90, 0)),
         rcyl(0.05, 0.08, loc=(x + side * 0.008, y, z), m=M("gold"), verts=12, bevel=0.012, rot=(0, 90, 0))]
    for a in (0, 45, 90, 135):
        o.append(rbox((0.06, 0.028, 2 * R - 0.08), loc=(x, y, z), m=M("gold"), r=0.008, segs=1, rot=(a, 0, 0)))
    return o


def build_st_popcorn():
    body = "#E23B3B"
    o = []
    bw, bd = 0.84, 0.66
    fy = -bd / 2
    o += cabinet(bw, bd, 0.70, body, z0=0.07)
    o.append(rbox((bw + 0.02, bd + 0.02, 0.09), z0=0.69, m=T(), r=0.035, segs=2))
    o.append(rbox((0.92, 0.74, 0.05), z0=0.79, m=M("steel"), r=0.022, segs=2))
    for sx in (-1, 1):
        o.append(rcyl(0.04, 0.075, loc=(sx * 0.30, -0.22, 0), z0=0.0, m=M("darkgray"), verts=8, bevel=0, r2=0.032))
        o += wagon_wheel(sx * 0.45, 0.08, 0.27, side=sx)
    # cream door with a gold star, gold knob, two white stripes
    o += door(-0.10, fy, 0.48, 0.44, 0.42, "cream", handle=None)
    o.append(emblem(kit.star_pts(5, 0.10, 0.044), -0.10, fy, 0.43, M("gold"), bevel=0.004))
    o.append(ball(0.022, loc=(0.09, fy - 0.035, 0.42), m=M("gold_dark"), seg=8, rings=5))
    for x in (0.25, 0.35):
        o.append(rbox((0.05, 0.02, 0.50), loc=(x, fy - 0.004, 0.41), m=M("white"), r=0.018, segs=2))
    # glass kettle box: base, posts, glass back + left side, roof with a peak and a star
    cx, cy = -0.17, 0.14
    o.append(rbox((0.56, 0.42, 0.06), loc=(cx, cy, 0), z0=0.84, m=M(body), r=0.02, segs=1))
    for px in (cx - 0.26, cx + 0.26):
        for py in (cy - 0.19, cy + 0.19):
            o.append(rbox((0.04, 0.04, 0.54), loc=(px, py, 0), z0=0.88, m=M(body), r=0.012, segs=1))
    o.append(rbox((0.50, 0.012, 0.50), loc=(cx, cy + 0.19, 1.15), m=M("glass"), r=0.004, segs=1))
    o.append(rbox((0.012, 0.36, 0.50), loc=(cx - 0.26, cy, 1.15), m=M("glass"), r=0.004, segs=1))
    o.append(rbox((0.012, 0.03, 0.40), loc=(cx - 0.267, cy - 0.06, 1.17), m=M("white"), r=0, rot=(28, 0, 0)))
    o.append(rbox((0.64, 0.50, 0.06), loc=(cx, cy, 0), z0=1.42, m=M(body), r=0.025, segs=2))
    o.append(rbox((0.66, 0.52, 0.03), loc=(cx, cy, 0), z0=1.405, m=M("white"), r=0.012, segs=1))
    o.append(prism([(-0.25, 0.0), (0.25, 0.0), (0.0, 0.13)], 0.62, M(body), loc=(cx - 0.31, cy, 1.475),
                   rot=(90, 0, 90), bevel=0.02, segs=2))
    o.append(rcyl(0.012, 0.06, loc=(cx, cy, 0), z0=1.59, m=M("gold_dark"), verts=6, bevel=0))
    o.append(prism(kit.star_pts(5, 0.075, 0.033), 0.02, M("gold"), loc=(cx, cy + 0.01, 1.715), rot=(90, 0, 0),
                   bevel=0.005, segs=1))
    o.append(rcyl(0.035, 0.09, loc=(cx + 0.18, cy, 0), z0=1.50, m=M("white"), verts=10, bevel=0.008))
    o.append(rcyl(0.045, 0.02, loc=(cx + 0.18, cy, 0), z0=1.585, m=M(body), verts=10, bevel=0.006))
    # popcorn heap + tilted gold kettle hanging from the roof
    corn, butter = M("#FFF3D6"), M("#FFE08A")
    dprof = [(0.20, 0.90), (0.19, 0.95), (0.15, 1.00), (0.08, 1.03), (0.0, 1.04)]
    o.append(lathe(dprof, 14, [corn, butter], sx=1.2, sy=0.85, deform=lumpy(0.10, 0.012, 11),
                   face_mat=lambda i, j: 1 if (i * 5 + j * 3) % 4 == 0 else 0, loc=(cx, cy, 0), name="heap"))
    rnd = random.Random(5)
    for k in range(9):
        a = TAU * k / 9 + rnd.uniform(-0.2, 0.2)
        rr = rnd.uniform(0.04, 0.17)
        z = 0.90 + 0.14 * (1 - (rr / 0.2) ** 2)
        o.append(ball(0.026, loc=(cx + rr * 1.2 * math.cos(a), cy + rr * 0.85 * math.sin(a), z),
                      m=(butter if k % 3 == 0 else corn), seg=6, rings=4, jitter=0.25, seed=60 + k))
    o.append(rcyl(0.012, 0.16, loc=(cx, cy, 0), z0=1.26, m=M("steel_dark"), verts=6, bevel=0))
    kettle = lathe([(0.0, -0.07), (0.08, -0.065), (0.11, -0.03), (0.115, 0.05), (0.122, 0.06), (0.112, 0.062),
                    (0.105, 0.05)], 14, [M("gold", metal=0.3, rough=0.35), corn], band_mat=[0, 0, 0, 0, 0, 0],
                   cap_top=True, name="kettle")
    kettle.data.polygons[-1].material_index = 1
    move([kettle], (cx, cy, 1.20), rot=(22, 0, 0))
    o.append(kettle)
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (cx + 0.18, cy, 1.62))
    return root(o)


# ---------------------------------------------------------------------------
# st_griddle 1.0 x 0.8: sky cabinet, big round griddle with pancakes, hanging batter tank
# ---------------------------------------------------------------------------
def build_st_griddle():
    body = "#8FD8FF"
    maple = M("#A0521C")
    o, fy = machine_base(1.0, 0.8, body)
    drop = [(0.0, 0.065)] + [(0.042 * math.cos(math.radians(a)), -0.01 + 0.042 * math.sin(math.radians(a)))
                             for a in range(150, 391, 30)]
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, "white", handle="right" if s < 0 else "left")
        o.append(emblem(drop, x - s * 0.03, fy, 0.42, maple, bevel=0.004))
    # big round griddle with three pancakes
    gx, gy = -0.16, 0.04
    o.append(rcyl(0.28, 0.08, loc=(gx, gy, 0), z0=0.84, m=M("steel"), verts=24, bevel=0.02))
    o.append(rcyl(0.25, 0.02, loc=(gx, gy, 0), z0=0.915, m=M("#45434D"), verts=24, bevel=0.006))
    for k, a in enumerate((90, 210, 330)):
        ar = math.radians(a)
        o.append(rcyl(0.075, 0.014, loc=(gx + 0.13 * math.cos(ar), gy + 0.13 * math.sin(ar), 0), z0=0.93,
                      m=M("#E9B062"), verts=14, bevel=0.006))
        o.append(rcyl(0.04, 0.003, loc=(gx + 0.13 * math.cos(ar) + 0.01, gy + 0.13 * math.sin(ar), 0), z0=0.943,
                      m=M("#F6CF8A"), verts=10, bevel=0))
    # batter tank hanging from an arm on a back post
    px, py = -0.44, 0.32
    o.append(rcyl(0.025, 0.62, loc=(px, py, 0), z0=0.84, m=M("steel"), verts=10, bevel=0.006))
    o.append(tube([(px, py, 1.44), (gx, gy, 1.44)], 0.018, M("steel"), seg=8))
    o.append(ball(0.03, loc=(px, py, 1.46), m=M(body), seg=8, rings=5))
    o.append(lathe([(0.0, 1.14), (0.03, 1.15), (0.08, 1.20), (0.09, 1.26), (0.09, 1.36), (0.08, 1.39), (0.03, 1.42),
                    (0.0, 1.425)], 16, [M("#FFE7B0"), M(body)], band_mat=[0, 0, 0, 1, 0, 0, 0], loc=(gx, gy, 0),
                   name="tank"))
    o.append(rcyl(0.014, 0.05, loc=(gx, gy, 0), z0=1.10, m=M("steel_dark"), verts=8, bevel=0.004))
    # syrup bottles (back right) + output tray
    for bx, by in ((0.26, 0.27), (0.40, 0.24)):
        o.append(lathe([(0.045, 0.84), (0.05, 0.85), (0.05, 0.93), (0.05, 0.99), (0.05, 1.02), (0.03, 1.07),
                        (0.018, 1.10), (0.018, 1.13), (0.0, 1.135)], 12, [maple, M("cream"), M("tomato")],
                       band_mat=[0, 0, 1, 0, 0, 0, 0, 2], cap_bot=True, loc=(bx, by, 0), name="syrup"))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.17, 0.84))
    B.anchor("out", (0.34, -0.17, 0.85))
    B.anchor("smoke", (gx - 0.13, gy - 0.10, 1.00))
    return root(o)


# ---------------------------------------------------------------------------
# st_ringfryer 1.0 x 0.9: plum fryer, round oil kettle, ring stacker hanging above it
# ---------------------------------------------------------------------------
def build_st_ringfryer():
    body = "#8E3B8C"
    gold = M("gold")
    o, fy = machine_base(1.0, 0.9, body)
    for x, s in ((-0.23, -1), (0.23, 1)):
        o += door(x, fy, 0.40, 0.46, 0.41, "#F6E6F6", handle="right" if s < 0 else "left", hcol="gold_dark")
        o.append(ring_torus(0.06, 0.022, (x - s * 0.03, fy - 0.03, 0.43), gold, rot=(90, 0, 0), maj=14, minr=6))
    # round oil kettle with rings frying
    kx, ky = -0.12, 0.02
    kettle = lathe([(0.22, 0.84), (0.25, 0.86), (0.26, 1.02), (0.272, 1.035), (0.266, 1.05), (0.245, 1.04),
                    (0.24, 1.00)], 22, [M("steel"), M("#F2A93B")], band_mat=[0, 0, 0, 0, 0, 0], cap_top=True,
                   loc=(kx, ky, 0), name="kettle")
    kettle.data.polygons[-1].material_index = 1
    o.append(kettle)
    for s in (-1, 1):
        o.append(rbox((0.06, 0.10, 0.04), loc=(kx + s * 0.29, ky, 0.98), m=M(body), r=0.015, segs=1))
    for k, (dx, dy) in enumerate(((-0.11, -0.08), (0.09, -0.10), (0.11, 0.09))):
        o.append(ring_torus(0.05, 0.017, (kx + dx, ky + dy, 1.008), M("#E8A548" if k % 2 == 0 else "#D38A36"),
                            maj=12, minr=5, jitter=0.05, seed=70 + k))
    # ring stacker: back post, arm, rod with raw onion rings, gold stopper
    o.append(rbox((0.07, 0.07, 0.82), loc=(kx, 0.36, 0), z0=0.84, m=M(body), r=0.02, segs=2))
    o.append(rbox((0.07, 0.40, 0.06), loc=(kx, 0.19, 0), z0=1.60, m=M(body), r=0.02, segs=2))
    o.append(rcyl(0.012, 0.42, loc=(kx, ky, 0), z0=1.18, m=M("steel"), verts=8, bevel=0))
    o.append(ball(0.026, loc=(kx, ky, 1.18), m=gold, seg=8, rings=6))
    for i in range(5):
        o.append(ring_torus(0.070 - i * 0.005, 0.018, (kx, ky, 1.225 + i * 0.038),
                            M("#F6EFD8" if i % 2 == 0 else "#EBD3EE"), maj=14, minr=5))
    o.append(rcyl(0.03, 0.03, loc=(kx, 0.0 + ky, 0), z0=1.585, m=gold, verts=10, bevel=0.008))
    # control box with a gold dial (back right) + output tray
    o.append(rbox((0.24, 0.14, 0.22), loc=(0.33, 0.30, 0), z0=0.84, m=M(body), r=0.035, segs=2))
    o.append(rcyl(0.055, 0.02, loc=(0.33, 0.225, 0.95), m=gold, verts=14, bevel=0.006, rot=(90, 0, 0)))
    o.append(rbox((0.012, 0.012, 0.045), loc=(0.33, 0.212, 0.965), m=M("cocoa"), r=0, rot=(0, -30, 0)))
    o.append(shallow_tray(0.24, 0.30, 0.34, -0.20, 0.84))
    B.anchor("out", (0.34, -0.20, 0.85))
    B.anchor("smoke", (kx, ky - 0.12, 1.06))
    return root(o)


ST = {"ao": 0.35, "ao_strength": 0.8}
MODELS = {
    "st_grill": (build_st_grill, 4000, ST),
    "st_fryer": (build_st_fryer, 3500, ST),
    "st_soda": (build_st_soda, 3500, ST),
    "st_shake": (build_st_shake, 3500, ST),
    "counter": (build_counter, 4000, ST),
    "drive_window": (build_drive_window, 3000, ST),
    "table2": (build_table2, 1200, ST),
    "table4": (build_table4, 1500, ST),
    "chair": (build_chair, 600, ST),
    "trash_bin": (build_trash_bin, 1000, ST),
    "pad": (build_pad, 800, {"ao": 0.15, "ao_strength": 0.6}),
    "upgrade_pad": (build_upgrade_pad, 800, {"ao": 0.15, "ao_strength": 0.6}),
    "staff_pad": (build_staff_pad, 800, {"ao": 0.15, "ao_strength": 0.6}),
    "register_stand": (build_register_stand, 800, {"ao": 0.15, "ao_strength": 0.6}),
    # World Tour machines (one per new menu item in food.py)
    "st_teabar": (build_st_teabar, 3500, ST),
    "st_juicer": (build_st_juicer, 3500, ST),
    "st_nuggets": (build_st_nuggets, 3500, ST),
    "st_softserve": (build_st_softserve, 3500, ST),
    "st_fishfryer": (build_st_fishfryer, 3500, ST),
    "st_spinner": (build_st_spinner, 3500, ST),
    "st_roller": (build_st_roller, 3500, ST),
    "st_coffee": (build_st_coffee, 3500, ST),
    "st_donut": (build_st_donut, 3500, ST),
    "st_popcorn": (build_st_popcorn, 3500, ST),
    "st_griddle": (build_st_griddle, 3500, ST),
    "st_ringfryer": (build_st_ringfryer, 3500, ST),
}
NEW_MACHINES = ["st_teabar", "st_juicer", "st_nuggets", "st_softserve", "st_fishfryer", "st_spinner", "st_roller",
                "st_coffee", "st_donut", "st_popcorn", "st_griddle", "st_ringfryer"]

if __name__ == "__main__":
    kit.run(MODELS)
