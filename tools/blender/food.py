"""
Food & items (ASSET_CONTRACT §4): models/food_<name>.bvm
One part `item`, pivot at the bottom centre, anchor `@top` where the next
stacked item sits. Budget <= 700 tris each (they are stacked up to 30 high).

    Blender -b --factory-startup --python tools/blender/food.py [-- food_burger ...]
"""
import os
import sys
import math
import random

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit  # noqa: E402
from kit import M, T, E, B, lathe, section_loft, prism, tube, rbox, rcyl, ball, seed_shape, join, move  # noqa: E402

SEG = 16
TAU = 2 * math.pi

# ---------------------------------------------------------------------------
# Burger components (all take a base height z and return (objs, new_z))
# ---------------------------------------------------------------------------
def bun_bottom(z=0.0, col="bun", cut="bun_light"):
    prof = [(0.120, z), (0.142, z + 0.014), (0.146, z + 0.040), (0.131, z + 0.056)]
    o = lathe(prof, SEG, [M(col), M(cut)], band_mat=[0, 0, 0], cap_bot=True, cap_top=True,
              name="bunb")
    # top cap gets the lighter "cut" colour
    o.data.polygons[-1].material_index = 1
    return [o], z + 0.052


def patty(z, col="patty", r=0.153, h=0.044, phase=0.0):
    prof = [(r - 0.011, z), (r, z + 0.010), (r + 0.001, z + h - 0.010), (r - 0.010, z + h)]

    def lump(i, t, p):
        k = 1 + 0.022 * math.sin(5 * t + phase) + 0.012 * math.sin(9 * t + 1.3 + phase)
        return (p[0] * k, p[1] * k, p[2] + (0.002 * math.sin(7 * t + phase) if i in (1, 2) else 0))
    o = lathe(prof, SEG, [M(col)], deform=lump, name="patty")
    return [o], z + h


def lettuce(z, col="lettuce"):
    prof = [(0.128, z - 0.001), (0.162, z + 0.000), (0.160, z + 0.011), (0.128, z + 0.015)]

    def ruffle(i, t, p):
        if i in (1, 2):
            w = math.sin(7 * t)
            k = 1 + 0.035 * math.sin(7 * t + 0.6)
            return (p[0] * k, p[1] * k, p[2] + 0.009 * w)
        return p
    o = lathe(prof, SEG, [M(col)], deform=ruffle, name="lettuce")
    return [o], z + 0.010


def tomato_slice(z):
    prof = [(0.150, z), (0.161, z + 0.006), (0.157, z + 0.016)]
    o = lathe(prof, SEG, [M("tomato_slice"), M("#F47A5A")], band_mat=[0, 0], cap_top=True,
              name="tomato")
    o.data.polygons[-1].material_index = 1
    return [o], z + 0.014


def cheese_slice(z, rotz=18.0, drips=2, size=0.29):
    """Thin square slice whose corners melt down over the patty."""
    import bmesh
    bm = bmesh.new()
    n = 3
    h = 0.008
    half = size / 2
    grid = []
    for iy in range(n + 1):
        row = []
        for ix in range(n + 1):
            x = -half + size * ix / n
            y = -half + size * iy / n
            d = math.hypot(x, y)
            droop = min(0.046, 1.3 * max(0.0, d - 0.142))
            if ix in (0, n) and iy in (0, n):  # soften the pointy corners
                x, y = x * 0.92, y * 0.92
                d = math.hypot(x, y)
                droop = min(0.046, 1.3 * max(0.0, d - 0.142))
            row.append((x, y, z + h - droop))
        grid.append(row)
    top = [[bm.verts.new(p) for p in row] for row in grid]
    for iy in range(n):
        for ix in range(n):
            bm.faces.new((top[iy][ix], top[iy][ix + 1], top[iy + 1][ix + 1], top[iy + 1][ix]))
    # side skirt around the border
    border = [top[0][i] for i in range(n + 1)] + [top[i][n] for i in range(1, n + 1)] + \
             [top[n][i] for i in range(n - 1, -1, -1)] + [top[i][0] for i in range(n - 1, 0, -1)]
    low = [bm.verts.new((v.co.x, v.co.y, v.co.z - h)) for v in border]
    m = len(border)
    for i in range(m):
        j = (i + 1) % m
        bm.faces.new((low[i], low[j], border[j], border[i]))
    o = kit._mk(bm, "cheese", [M("cheese")])
    kit.finish(o, angle=60, rot=(0, 0, rotz))
    objs = [o]
    # drips hanging from two front corners
    corners = [(half, -half), (-half, -half), (half, half)][:drips]
    for cx, cy in corners:
        a = math.radians(rotz)
        x = cx * math.cos(a) - cy * math.sin(a)
        y = cx * math.sin(a) + cy * math.cos(a)
        d = math.hypot(x, y)
        x, y = x * 0.92 * 0.965, y * 0.92 * 0.965
        d = math.hypot(x, y) / 0.965
        droop = min(0.046, 1.3 * max(0.0, d - 0.142))
        objs.append(ball(0.0105, loc=(x, y, z + h - droop - 0.014), m=M("cheese"), seg=6, rings=4,
                         scale=(1, 1, 1.9), name="drip"))
    return objs, z + h


BUN_TOP = [(0.147, 0.000), (0.153, 0.018), (0.140, 0.050), (0.108, 0.081), (0.058, 0.099), (0.0, 0.105)]


def bun_top(z, col="bun_top", rim="bun_light", seeds=7, seed_cols=("sesame",), rnd_seed=4):
    prof = [(r, z + dz) for r, dz in BUN_TOP]
    o = lathe(prof, SEG, [M(rim), M(col)], band_mat=[0, 1, 1, 1, 1], name="buntop")
    objs = [o]
    rnd = random.Random(rnd_seed)
    # seeds sit on face centres (never over a dome vertex -> no AO blotches)
    spots = [(0.083, 1), (0.124, 3), (0.083, 6), (0.124, 8), (0.083, 11), (0.124, 13), (0.036, 4),
             (0.036, 12)][:seeds]
    for k, (r, j) in enumerate(spots):
        t = (j + 0.5) * TAU / SEG
        zz, nrm = dome_at(prof, r)
        x, y = r * math.cos(t), r * math.sin(t)
        nrm = (nrm[0] * math.cos(t), nrm[0] * math.sin(t), nrm[1])
        objs.append(seed_shape((x, y, zz + 0.0015), nrm, 0.0135, M(seed_cols[k % len(seed_cols)]),
                               spin=rnd.uniform(0, math.pi), name="seed"))
    return objs, z + BUN_TOP[-1][1]


def dome_at(prof, r):
    """Height and (radial, z) normal of a lathe profile at radius r (dome part)."""
    pts = sorted(prof, key=lambda p: p[0])
    for (r0, z0), (r1, z1) in zip(pts, pts[1:]):
        if r0 <= r <= r1:
            t = (r - r0) / (r1 - r0) if r1 > r0 else 0
            z = z0 + (z1 - z0) * t
            slope = (z1 - z0) / (r1 - r0) if r1 > r0 else 0
            n = (-slope, 1.0)
            ln = math.hypot(*n)
            return z, (n[0] / ln, n[1] / ln)
    return pts[-1][1], (0.0, 1.0)


def item(objs, top):
    o = join(objs, "item", (0, 0, 0))
    B.anchor("top", (0, 0, top))
    return [o]


# ---------------------------------------------------------------------------
# Builders
# ---------------------------------------------------------------------------
def build_burger():
    objs, z = bun_bottom()
    o, z = patty(z - 0.002)
    objs += o
    o, z = lettuce(z)
    objs += o
    o, z = bun_top(z - 0.004)
    objs += o
    return item(objs, z - 0.006)


def build_cheese():
    objs, z = bun_bottom()
    o, z = lettuce(z - 0.004)
    objs += o
    o, z = patty(z - 0.002)
    objs += o
    o, z = cheese_slice(z - 0.002)
    objs += o
    o, z = bun_top(z - 0.004, rnd_seed=7)
    objs += o
    return item(objs, z - 0.006)


def build_double():
    objs, z = bun_bottom()
    o, z = patty(z - 0.002)
    objs += o
    o, z = cheese_slice(z - 0.002, rotz=12, drips=2)
    objs += o
    o, z = patty(z - 0.002, phase=1.7)
    objs += o
    o, z = cheese_slice(z - 0.002, rotz=-22, drips=0)
    objs += o
    o, z = bun_top(z - 0.002, seeds=6, rnd_seed=9)
    objs += o
    return item(objs, z - 0.006)


def build_veggie():
    objs, z = bun_bottom(col="#C97C3E", cut="#E3A868")
    o, z = patty(z - 0.002, col="#6A8A2C", h=0.040, phase=0.8)
    objs += o
    o, z = lettuce(z)
    objs += o
    o, z = tomato_slice(z - 0.004)
    objs += o
    o, z = bun_top(z - 0.004, col="#B9672C", rim="#D99552", seeds=8,
                   seed_cols=("sesame", "wood_dark", "bun_light", "patty_dark"), rnd_seed=2)
    objs += o
    return item(objs, z - 0.006)


def build_fries():
    # Tapered paper carton with a curved "smile" top edge and a mustard band.
    def sec(w, d, z, curve=0.0, n=3):
        pts = kit.rrect_pts(w, d, 0.03, n)
        return [(x, y, z + curve * (x / (w / 2)) ** 2) for x, y in pts]
    rings = [sec(0.150, 0.100, 0.0), sec(0.166, 0.112, 0.070), sec(0.170, 0.115, 0.086),
             sec(0.200, 0.136, 0.140, 0.030), sec(0.190, 0.126, 0.143, 0.030),
             sec(0.182, 0.118, 0.105, 0.015)]
    box = kit.loft(rings, [M("fries_box"), M("mustard"), M("#C23222"), M("fries")],
                   band_mat=[0, 1, 0, 0, 2], cap_bot=True, cap_top=True, name="carton", angle=50)
    box.data.polygons[-1].material_index = 3
    objs = [box]
    # Fry sticks fanned out of the carton
    fry_pts = kit.rrect_pts(0.028, 0.028, 0.008, 1)
    small = [(x * 0.62, y * 0.62) for x, y in fry_pts]
    layout = [(-0.062, 0.026, 0.232, -15, 7), (-0.032, -0.030, 0.214, -7, -10), (0.000, 0.032, 0.250, 2, 9),
              (0.034, -0.026, 0.226, 8, -8), (0.064, 0.024, 0.224, 16, 6), (-0.012, -0.004, 0.244, -3, -2),
              (0.040, 0.030, 0.240, 9, 11), (-0.050, -0.006, 0.222, -12, -3), (0.020, 0.004, 0.236, 4, 1),
              (0.068, -0.026, 0.208, 17, -9), (-0.068, -0.034, 0.202, -17, -11)]
    cols = ["fries", "fries", "#FFD866"]
    for k, (x, y, top, ty, tx) in enumerate(layout):
        L = top - 0.075
        rings = [[(px, py, 0.0) for px, py in fry_pts], [(px, py, L - 0.007) for px, py in fry_pts],
                 [(px, py, L) for px, py in small]]
        f = kit.loft(rings, [M(cols[k % 3])], cap_top=True, name="fry", angle=50)
        move([f], (x, y, 0.075), rot=(tx, ty, k * 17))
        objs.append(f)
    return item(objs, 0.20)


def build_soda():
    prof = [(0.050, 0.000), (0.055, 0.006), (0.066, 0.170), (0.071, 0.173), (0.073, 0.186),
            (0.066, 0.192), (0.040, 0.199), (0.0, 0.201)]
    cup = lathe(prof, SEG, [T(), M("white")], band_mat=[0, 0, 1, 1, 1, 1, 1], cap_bot=True, name="cup")
    # straw: candy striped, bent toward the viewer's right
    pts = [(0.012, 0.010, 0.170), (0.014, 0.010, 0.215), (0.016, 0.010, 0.238), (0.026, 0.010, 0.255),
           (0.042, 0.010, 0.262)]
    straw = tube(pts, 0.009, M("red"), seg=6, mats=[M("red"), M("white")],
                 seg_mat=lambda i, j: i % 2, name="straw")
    return item([cup, straw], 0.200)


def build_shake():
    glass = [(0.046, 0.000), (0.048, 0.007), (0.036, 0.014), (0.014, 0.024), (0.012, 0.048),
             (0.028, 0.062), (0.052, 0.088), (0.064, 0.130), (0.068, 0.166), (0.070, 0.186)]
    # band 7 (top of bowl) is the empty glass above the shake; streak column for a glassy shine
    cup = lathe(glass, SEG, [M("glass"), M("#FF9FBF"), M("#FFC6D8"), M("#E4F7FF")],
                band_mat=[0, 0, 0, 0, 1, 1, 1, 1, 0], cap_bot=True, name="glass",
                face_mat=lambda i, j: ((2 if i < 8 else 3) if (j == 13 and i in (5, 6, 7, 8)) else None))
    cream_prof = [(0.067, 0.183), (0.072, 0.201), (0.059, 0.216), (0.058, 0.229), (0.040, 0.246),
                  (0.020, 0.261), (0.0, 0.265)]

    def swirl(i, t, p):
        k = 1 + 0.06 * math.sin(3 * t + i * 1.4)
        return (p[0] * k, p[1] * k, p[2])
    cream = lathe(cream_prof, SEG, [M("cream")], deform=swirl, name="cream")
    cherry = ball(0.021, loc=(0.004, -0.004, 0.282), m=M("red"), seg=8, rings=6, name="cherry")
    stem = tube([(0.004, -0.004, 0.296), (0.008, -0.002, 0.312), (0.018, 0.004, 0.322)], 0.0025,
                M("lettuce_dark"), seg=4, name="stem")
    straw = tube([(-0.020, 0.018, 0.230), (-0.030, 0.026, 0.285), (-0.038, 0.032, 0.312)], 0.008,
                 M("pink"), seg=6, mats=[M("pink"), M("white")], seg_mat=lambda i, j: i % 2, name="straw")
    return item([cup, cream, cherry, stem, straw], 0.265)


def build_tray():
    def sec(w, d, z):
        return [(x, y, z) for x, y in kit.rrect_pts(w, d, 0.045, 3)]
    tr = kit.loft([sec(0.33, 0.23, 0.0), sec(0.36, 0.26, 0.018), sec(0.348, 0.248, 0.025),
                   sec(0.328, 0.228, 0.012)], [M("teal"), M("#2BB7C8")], band_mat=[0, 0, 0],
                  cap_bot=True, cap_top=True, name="tray", wn=False)
    tr.data.polygons[-1].material_index = 1
    objs = [tr]
    # paper liner
    liner = rbox((0.20, 0.15, 0.003), loc=(-0.035, 0.005, 0.0135), m=M("cream"), r=0, rot=(0, 0, 8))
    objs.append(liner)
    # ketchup smear
    objs.append(rcyl(0.022, 0.003, loc=(-0.07, -0.035, 0.0155), m=M("tomato"), verts=8, bevel=0,
                     rot=None))
    # crumpled wrapper balls
    objs.append(ball(0.03, loc=(-0.09, 0.045, 0.040), m=M("offwhite"), seg=6, rings=4, jitter=0.18,
                     seed=3, name="wrap"))
    objs.append(ball(0.024, loc=(0.0, -0.06, 0.034), m=M("mustard"), seg=6, rings=4, jitter=0.2,
                     seed=8, name="wrap2"))
    # empty cup lying on its side
    cup = lathe([(0.026, 0.0), (0.030, 0.004), (0.034, 0.090), (0.031, 0.091), (0.029, 0.082)], 10,
                [M("tomato"), M("white"), M("#8E2A1C")], band_mat=[0, 0, 1, 2], cap_bot=True,
                name="cup")
    move([cup], (0.03, 0.05, 0.047), rot=(0, 90, 0))
    move([cup], (0, 0, 0), rotz=-24)
    objs.append(cup)
    # stray fries + crumbs
    fry = rbox((0.10, 0.018, 0.018), loc=(-0.02, -0.025, 0.024), m=M("fries"), r=0.006, segs=1,
               rot=(0, 0, 32))
    objs.append(fry)
    rnd = random.Random(5)
    for k in range(5):
        objs.append(seed_shape((rnd.uniform(-0.13, 0.12), rnd.uniform(-0.09, 0.09), 0.0155),
                               (0, 0, 1), 0.011, M("bun"), spin=rnd.uniform(0, 3), name="crumb"))
    return item(objs, 0.075)


def build_bag():
    def sec(w, d, z, n=2):
        return [(x, y, z) for x, y in kit.rrect_pts(w, d, 0.02, n)]
    kraft = M("#D6A061")
    dark = M("wood")
    body = kit.loft([sec(0.215, 0.135, 0.0), sec(0.228, 0.148, 0.014), sec(0.236, 0.156, 0.180),
                     sec(0.236, 0.070, 0.214), sec(0.236, 0.028, 0.226)],
                    [kraft], cap_bot=True, cap_top=True, name="bag", angle=40)
    # top folded over once toward the front: crease roll + flap lying on the pinch slope
    from mathutils import Vector
    roll = rcyl(0.013, 0.238, loc=(0, -0.006, 0.226), m=kraft, verts=10, bevel=0.004, rot=(0, 90, 0))
    th = math.radians(-54)
    nrm = Vector((0, -math.cos(th), -math.sin(th)))
    c = Vector((0, -0.0455, 0.2045)) + nrm * 0.007
    flap = rbox((0.238, 0.012, 0.074), loc=tuple(c), m=dark, r=0.005, segs=2, rot=(-54, 0, 0))
    sc = c + nrm * 0.008
    seal = rcyl(0.024, 0.006, loc=tuple(sc), m=M("tomato"), verts=12, bevel=0.002, rot=(36, 0, 0))
    star = prism(kit.star_pts(5, 0.0135, 0.006), 0.003, M("mustard"), z0=0.0,
                 loc=tuple(sc + nrm * 0.0025), rot=(36, 0, 0), wn=False)
    return item([body, roll, flap, seal, star], 0.25)


def build_coin():
    prof = [(0.072, 0.000), (0.079, 0.006), (0.080, 0.028), (0.074, 0.035), (0.066, 0.0355),
            (0.060, 0.029), (0.057, 0.026)]
    gold = M("gold", metal=0.35, rough=0.32)
    dark = M("gold_dark", metal=0.35, rough=0.4)
    coin = lathe(prof, 20, [gold, dark], band_mat=[0, 0, 0, 0, 0, 1], cap_bot=True, cap_top=True,
                 name="coin", wn=False)
    coin.data.polygons[-1].material_index = 1
    # embossed bun shape: dome + patty bar + bottom bun (raised, bright gold)
    z0 = 0.0255
    dome = kit.arc_pts(0, 0.004, 0.041, 0.030, 0, 180, 8)
    parts = [coin,
             prism(dome, 0.0075, gold, z0=z0, bevel=0.002, segs=1, name="emb1"),
             prism(kit.rrect_pts(0.088, 0.014, 0.007, 1), 0.0075, gold, z0=z0, bevel=0.002,
                   loc=(0, -0.0095, 0), name="emb2"),
             prism(kit.rrect_pts(0.076, 0.016, 0.008, 1), 0.0075, gold, z0=z0, bevel=0.002,
                   loc=(0, -0.0305, 0), name="emb3")]
    return item(parts, 0.035)


def build_cash():
    """A banded brick of green bills: what guests leave at the register (stacked by WorldView)."""
    bill = M("#4CB86A")
    face = M("#8EDB9C")
    deep = M("#2F8A4E")
    band = M("mustard")
    objs = [rbox((0.220, 0.110, 0.040), m=bill, r=0.006, segs=1, z0=0.0, name="stack"),
            rbox((0.206, 0.098, 0.004), m=face, r=0.002, segs=1, z0=0.0395, name="top_bill")]
    # printed ovals on the top bill, either side of the band
    for x in (-0.068, 0.068):
        objs.append(rcyl(0.021, 0.003, loc=(x, 0.0, 0.0), m=deep, verts=12, bevel=0.0, z0=0.043, name="oval"))
    # paper band around the middle, with a little bun stamp
    objs.append(rbox((0.046, 0.114, 0.046), m=band, r=0.004, segs=1, z0=-0.002, name="band"))
    objs.append(rcyl(0.012, 0.003, loc=(0.0, 0.0, 0.0), m=M("tomato"), verts=10, bevel=0.0, z0=0.044, name="stamp"))
    return item(objs, 0.047)


def build_gem():
    n = 8
    girdle_lo = [(0.070 * math.cos(TAU * j / n), 0.070 * math.sin(TAU * j / n), 0.072) for j in range(n)]
    girdle_hi = [(0.070 * math.cos(TAU * j / n), 0.070 * math.sin(TAU * j / n), 0.082) for j in range(n)]
    crown = [(0.060 * math.cos(TAU * (j + 0.5) / n), 0.060 * math.sin(TAU * (j + 0.5) / n), 0.102)
             for j in range(n)]
    table = [(0.040 * math.cos(TAU * j / n), 0.042 * math.sin(TAU * j / n), 0.118) for j in range(n)]
    rings = [[(0, 0, 0.0)], girdle_lo, girdle_hi, crown, table]
    g = kit.loft(rings, [M("teal"), M("#4FD6E0"), M("#B8F4FA")], cap_top=True, name="gem", angle=None,
                 face_mat=lambda i, j: (1 if (i + j) % 2 else 0) if i != 3 else (2 if j % 4 == 0 else 1))
    g.data.polygons[-1].material_index = 2
    return item([g], 0.118)


def build_patty_raw():
    prof = [(0.104, 0.000), (0.117, 0.010), (0.121, 0.031), (0.111, 0.046), (0.072, 0.051), (0.032, 0.053),
            (0.0, 0.053)]

    def lump(i, t, p):
        k = 1 + 0.03 * math.sin(5 * t + 0.4) + 0.015 * math.sin(11 * t)
        dz = 0.003 * math.sin(6 * t + i) if i >= 3 else 0.0
        return (p[0] * k, p[1] * k, p[2] + dz)
    pt = lathe(prof, 18, [M("#EF7C8A")], deform=lump, cap_bot=True, name="raw")
    objs = [pt]
    rnd = random.Random(11)
    for k, (r, j) in enumerate([(0.092, 1), (0.092, 5), (0.092, 9), (0.092, 14), (0.052, 3), (0.052, 8),
                                (0.052, 12), (0.052, 16)]):
        a = (j + 0.5) * TAU / 18
        objs.append(seed_shape((r * math.cos(a), r * math.sin(a), 0.0515), (0, 0, 1),
                               rnd.uniform(0.010, 0.016), M("#FFD2DA"), spin=rnd.uniform(0, 3),
                               name="fat"))
    return item(objs, 0.050)


# ---------------------------------------------------------------------------
# World Tour menu items: one new item per new machine (see stations.py)
# ---------------------------------------------------------------------------
from mathutils import Vector, Matrix  # noqa: E402


def squircle(w, d, n=16, p=4.0):
    """Rounded-rectangle-ish superellipse, CCW, points spread evenly (good for stripes)."""
    pts = []
    for k in range(n):
        t = TAU * (k + 0.5) / n
        c, s = math.cos(t), math.sin(t)
        pts.append((w / 2 * math.copysign(abs(c) ** (2 / p), c), d / 2 * math.copysign(abs(s) ** (2 / p), s)))
    return pts


def sprinkle(loc, normal, length, m, spin=0.0):
    """Tiny rod (12 tris) lying on a surface with the given normal."""
    o = rbox((length, length * 0.34, length * 0.34), m=m, r=0, name="sprinkle")
    q = Vector(normal).normalized().to_track_quat('Z', 'Y')
    o.data.transform(Matrix.Translation(Vector(loc)) @ q.to_matrix().to_4x4() @ Matrix.Rotation(spin, 4, 'Z'))
    o.data.update()
    return o


def lumpy_torus(R, r, loc, m, rot=None, maj=12, minr=6, jitter=0.0, seed=1, sz=1.0):
    o = B.torus(R, r, m=m, maj=maj, minr=minr, name="torus")
    if jitter > 0:
        rnd = random.Random(seed)
        for v in o.data.vertices:
            v.co *= 1.0 + rnd.uniform(-jitter, jitter)
    for v in o.data.vertices:
        v.co.z *= sz
    o = kit.finish(o, angle=70)
    move([o], loc, rot=rot) if rot else move([o], loc)
    return o


def build_boba():
    """Bubble tea: tall tumbler, dark pearls at the bottom, milk tea, clear dome lid, wide straw."""
    pearl, tea, glass = M("#3A2430"), M("#D9A46A"), M("glass")
    prof = [(0.049, 0.000), (0.053, 0.006), (0.055, 0.050), (0.063, 0.150), (0.066, 0.174), (0.070, 0.178),
            (0.070, 0.186)]
    cup = lathe(prof, SEG, [pearl, tea, glass, M("white")], band_mat=[0, 0, 1, 2, 3, 3], cap_bot=True, name="cup")
    # dome lid (clear) with a white rim ring
    lid = lathe([(0.069, 0.184), (0.068, 0.196), (0.060, 0.214), (0.044, 0.228), (0.022, 0.236), (0.0, 0.238)],
                SEG, [glass], name="lid")
    objs = [cup, lid]
    # tapioca pearls pressing against the cup wall (two staggered rows)
    for k in range(8):
        a = TAU * k / 8 + (0.4 if k % 2 else 0.0)
        z = 0.018 if k % 2 == 0 else 0.040
        objs.append(ball(0.0145, loc=(0.0485 * math.cos(a), 0.0485 * math.sin(a), z), m=pearl, seg=6, rings=4,
                         name="pearl"))
    # wide straw through the dome
    objs.append(tube([(0.010, 0.006, 0.110), (0.013, 0.008, 0.236), (0.018, 0.011, 0.288), (0.020, 0.012, 0.302)],
                     0.0115, M("#8A6CE0"), seg=8, name="straw"))
    return item(objs, 0.236)


def build_smoothie():
    """Fruit smoothie: mango tumbler with a thick swirled top, kiwi wheel on the rim, striped straw."""
    glass, juice, foam = M("glass"), M("#FFA53A"), M("#FFC468")
    prof = [(0.046, 0.000), (0.050, 0.006), (0.051, 0.016), (0.061, 0.138), (0.064, 0.160), (0.068, 0.166),
            (0.066, 0.172)]
    cup = lathe(prof, SEG, [glass, juice, foam], band_mat=[0, 0, 1, 2, 0, 0], cap_bot=True, name="cup")

    def swirl(i, t, p):
        k = 1 + 0.07 * math.sin(3 * t + i * 1.6) if i > 0 else 1.0
        return (p[0] * k, p[1] * k, p[2])
    top = lathe([(0.063, 0.158), (0.066, 0.172), (0.056, 0.184), (0.034, 0.194), (0.0, 0.198)], SEG,
                [M("#FFB44A")], deform=swirl, name="mound")
    objs = [cup, top]
    # kiwi wheel slotted onto the rim (built flat around Z, then stood up tangent to the rim)
    h = 0.012
    kiwi = lathe([(0.0, -h / 2), (0.011, -h / 2), (0.031, -h / 2), (0.036, -h / 2 + 0.003), (0.036, h / 2 - 0.003),
                  (0.031, h / 2), (0.011, h / 2), (0.0, h / 2)], 14,
                 [M("#F1F7D2"), M("#7CC242"), M("#8B6B3A")], band_mat=[0, 1, 2, 2, 2, 1, 0], name="kiwi")
    parts = [kiwi]
    for side in (-1, 1):
        for k in range(6):
            a = TAU * k / 6 + 0.3
            parts.append(seed_shape((0.020 * math.cos(a), 0.020 * math.sin(a), side * (h / 2 + 0.0005)),
                                    (0, 0, side), 0.0055, M("#2A1E22"), spin=a, name="kseed"))
    ang = 50.0
    a = math.radians(ang)
    move(parts, (0.058 * math.cos(a), 0.058 * math.sin(a), 0.188), rot=(90, 0, ang))
    objs += parts
    objs.append(tube([(-0.016, 0.012, 0.150), (-0.020, 0.014, 0.236), (-0.024, 0.016, 0.262),
                      (-0.038, 0.018, 0.276)], 0.0085, M("sky"), seg=6, mats=[M("sky"), M("white")],
                     seg_mat=lambda i, j: i % 2, name="straw"))
    return item(objs, 0.196)


def build_nuggets():
    """Lava nuggets: open charcoal paper box with a lava stripe and flame, golden/spicy nuggets, lid up."""
    box_m, band_m, inner_m = M("#3E3346"), M("#FF6A2A"), M("#F4E2CF")

    def sec(w, d, z):
        return [(x, y, z) for x, y in kit.rrect_pts(w, d, 0.026, 2)]
    rings = [sec(0.168, 0.112, 0.0), sec(0.176, 0.118, 0.010), sec(0.190, 0.128, 0.058), sec(0.194, 0.131, 0.072),
             sec(0.198, 0.134, 0.088), sec(0.186, 0.122, 0.088), sec(0.170, 0.108, 0.030)]
    box = kit.loft(rings, [box_m, band_m, inner_m], band_mat=[0, 0, 1, 0, 0, 2], cap_bot=True, cap_top=True,
                   name="box", angle=50)
    box.data.polygons[-1].material_index = 2
    objs = [box]
    # lid flipped open at the back (charcoal outside, cream inside facing the viewer)
    tilt = -18
    th = math.radians(tilt)
    d_up = Vector((0, -math.sin(th), math.cos(th)))
    n_in = Vector((0, -math.cos(th), -math.sin(th)))
    c = Vector((0, 0.064, 0.088)) + d_up * 0.066
    objs.append(rbox((0.194, 0.008, 0.132), loc=tuple(c), m=box_m, r=0.003, segs=1, rot=(tilt, 0, 0), name="lid"))
    objs.append(rbox((0.176, 0.004, 0.112), loc=tuple(c + n_in * 0.005), m=inner_m, r=0.0015, segs=1,
                     rot=(tilt, 0, 0), name="lidin"))
    # flame emblem on the front wall
    flame = kit.ccw([(0.0, 0.022), (0.010, 0.006), (0.012, -0.006), (0.006, -0.014), (-0.006, -0.014),
                     (-0.012, -0.006), (-0.010, 0.006), (-0.004, 0.0), (-0.002, 0.012)])
    objs.append(prism(flame, 0.003, M("#FF9A3C"), loc=(0, -0.0625, 0.034), rot=(96, 0, 0), wn=False, name="flame"))
    # nugget heap
    spots = [(-0.048, -0.022, 0.055, 10), (0.040, -0.026, 0.055, 70), (-0.040, 0.026, 0.056, 130),
             (0.046, 0.024, 0.056, 40), (-0.006, -0.008, 0.088, 160), (0.030, 0.010, 0.094, 95),
             (-0.034, 0.012, 0.092, 20)]
    cols = ["#EE9A3A", "#E2702C", "#EE9A3A", "#E8A443", "#E2702C", "#EE9A3A", "#E8A443"]
    for k, (x, y, z, rz) in enumerate(spots):
        objs.append(ball(0.034, loc=(x, y, z), m=M(cols[k]), seg=6, rings=4, jitter=0.12, seed=k + 3,
                         scale=(1.2, 0.95, 0.72), rot=(0, 0, rz), name="nug"))
    return item(objs, 0.118)


def build_cone():
    """Astro cone: checkered waffle cone, lilac/sky galaxy swirl with a curl tip and sprinkles."""
    waf, waf2 = M("#E3A85C"), M("#C98A44")
    prof = [(0.010, 0.000), (0.018, 0.020), (0.028, 0.048), (0.038, 0.076), (0.047, 0.104), (0.054, 0.126),
            (0.058, 0.132), (0.055, 0.140)]
    cone = lathe(prof, 12, [waf, waf2], cap_bot=True, face_mat=lambda i, j: (i + j) % 2 if i < 5 else 0, name="cone")
    sw = [(0.052, 0.128), (0.063, 0.146), (0.060, 0.166), (0.052, 0.182), (0.053, 0.194), (0.044, 0.210),
          (0.038, 0.222), (0.034, 0.232), (0.023, 0.247), (0.011, 0.259), (0.0, 0.265)]
    pitch = 0.048

    def ph(t, z):
        return t - (z - 0.128) * TAU / pitch

    def twist(i, t, p):
        if i == 0:
            return p
        k = 1 + 0.09 * math.cos(ph(t, p[2]))
        return (p[0] * k, p[1] * k, p[2])

    def stripe(i, j):
        z = (sw[i][1] + sw[i + 1][1]) / 2
        return 0 if math.cos(ph((j + 0.5) * TAU / SEG, z) + 0.9) > -0.1 else 1
    swirl = lathe(sw, SEG, [M("#C9B4FF"), M("#9FDCFF")], deform=twist, face_mat=stripe, name="swirl")
    curl = tube([(0.0, 0.0, 0.256), (0.004, 0.0, 0.270), (0.014, 0.0, 0.277), (0.022, 0.0, 0.273)], 0.009,
                M("#C9B4FF"), seg=6, radii=[0.010, 0.008, 0.005, 0.002], name="curl")
    objs = [cone, swirl, curl]
    rnd = random.Random(6)
    cols = ["mustard", "white", "pink", "mint", "mustard", "white"]
    for k in range(6):
        t = TAU * k / 6 + 0.35
        i = 2 + (k % 3) * 2
        r, z = sw[i]
        r = r * (1 + 0.09 * math.cos(ph(t, z))) + 0.002
        objs.append(sprinkle((r * math.cos(t), r * math.sin(t), z), (math.cos(t), math.sin(t), 0.8),
                             0.013, M(cols[k]), spin=rnd.uniform(0, 3)))
    return item(objs, 0.256)


def build_fish():
    """Reef fish burger: sesame bun, lettuce, a golden fish-shaped fillet (round head out one side, tail fin
    out the other), white tartar ruffle."""
    objs, z = bun_bottom()
    o, z = lettuce(z - 0.004)
    objs += o
    fz = z - 0.002
    # fillet outline (top view, CCW): rounded head at -X, body, waist and a notched tail fin at +X
    fillet = [(0.118, 0.066), (0.0, 0.070)]
    fillet += [(-0.098 + 0.068 * math.cos(math.radians(a)), 0.068 * math.sin(math.radians(a)))
               for a in range(90, 271, 30)]
    fillet += [(0.0, -0.070), (0.118, -0.066), (0.150, -0.034), (0.196, -0.066), (0.180, 0.0), (0.196, 0.066),
               (0.150, 0.034)]
    objs.append(prism(fillet, 0.044, M("#F7C85E"), z0=fz, bevel=0.011, segs=1, rot=(0, 0, -28), name="fillet"))
    z = fz + 0.044

    def ruffle(i, t, p):
        if i in (1, 2):
            k = 1 + 0.05 * math.sin(6 * t + 0.4)
            return (p[0] * k, p[1] * k, p[2] + 0.004 * math.sin(6 * t))
        return p
    objs.append(lathe([(0.120, z - 0.004), (0.146, z - 0.003), (0.144, z + 0.004), (0.120, z + 0.006)], 12,
                      [M("#FFF6DC")], deform=ruffle, name="tartar"))
    o, z = bun_top(z - 0.002, seeds=3, rnd_seed=5)
    objs += o
    return item(objs, z - 0.006)


def build_cotton():
    """Cotton candy: pink/pale/sky fluff cloud on a rolled paper stick."""
    stick = lathe([(0.0135, 0.000), (0.014, 0.004), (0.010, 0.120), (0.009, 0.160), (0.0, 0.162)], 8,
                  [M("white"), M("#FF8FB1")], band_mat=[0, 1, 0, 0], cap_bot=True, name="stick")
    pink, pale, blue = M("#FF9EC8"), M("#FFC6DF"), M("#A9DDFF")
    objs = [stick, ball(0.086, loc=(0, 0, 0.226), m=pink, seg=10, rings=7, jitter=0.07, seed=3, scale=(1, 1, 0.92),
                        name="core")]
    puffs = [(0.0, 0.052, 0.200, pale), (60, 0.048, 0.240, blue), (120, 0.052, 0.202, pink),
             (180, 0.050, 0.242, pale), (240, 0.052, 0.204, blue), (300, 0.048, 0.236, pink),
             (30, 0.046, 0.276, pale)]
    for k, (a, r, z, m) in enumerate(puffs):
        ar = math.radians(a)
        rr = 0.052 if k < 6 else 0.018
        objs.append(ball(r, loc=(rr * math.cos(ar), rr * math.sin(ar), z), m=m, seg=7, rings=5, jitter=0.08,
                         seed=10 + k, name="puff"))
    return item(objs, 0.290)


def build_hotdog():
    """Hot dog: split bun, sausage poking out both ends, mustard zigzag."""
    bunm = M("bun")
    objs = [ball(1.0, loc=(0, s * 0.030, 0.044), m=bunm, seg=12, rings=7, scale=(0.124, 0.036, 0.044),
                 name="bun") for s in (-1, 1)]
    xs = [-0.141, -0.135, -0.120, -0.060, 0.0, 0.060, 0.120, 0.135, 0.141]
    radii = [0.006, 0.017, 0.023, 0.024, 0.024, 0.024, 0.023, 0.017, 0.006]
    objs.append(tube([(x, 0.0, 0.072 + 0.010 * (x / 0.14) ** 2) for x in xs], 0.024, M("#C4513A"), seg=8,
                     radii=radii, name="sausage"))
    zig = [(-0.104 + 0.026 * k, (0.015 if k % 2 else -0.015), 0.0) for k in range(9)]
    zig = [(x, y, 0.072 + 0.010 * (x / 0.14) ** 2 + math.sqrt(0.024 ** 2 - y * y) + 0.002) for x, y, _ in zig]
    objs.append(tube(zig, 0.0055, M("mustard"), seg=5, radii=[0.003] + [0.0055] * 7 + [0.003], name="mustard"))
    return item(objs, 0.092)


def build_coffee():
    """Takeaway coffee: white cup, kraft sleeve with a bean stamp, dark lid with a sip spout."""
    cup = lathe([(0.042, 0.000), (0.046, 0.006), (0.059, 0.160), (0.062, 0.166)], SEG, [M("white")], cap_bot=True,
                name="cup")
    sleeve = lathe([(0.0505, 0.050), (0.0530, 0.054), (0.0578, 0.120), (0.0560, 0.124)], SEG, [M("#C98A55")],
                   name="sleeve")
    lid = lathe([(0.0605, 0.160), (0.066, 0.165), (0.067, 0.176), (0.062, 0.181), (0.056, 0.184), (0.050, 0.191),
                 (0.0, 0.193)], SEG, [M("cocoa"), M("#55424F")], band_mat=[0, 0, 0, 0, 1, 1], name="lid")
    objs = [cup, sleeve, lid,
            rbox((0.024, 0.012, 0.008), loc=(0, -0.040, 0.193), m=M("cocoa"), r=0.004, segs=1, name="spout")]
    for a in (-90, 90):
        ar = math.radians(a)
        bx, by = 0.0585 * math.cos(ar), 0.0585 * math.sin(ar)
        objs.append(ball(1.0, loc=(bx, by, 0.087), m=M("#5A3426"), seg=8, rings=5, scale=(0.011, 0.006, 0.016),
                         rot=(0, 0, a + 90), name="bean"))
        objs.append(rbox((0.0025, 0.004, 0.022), loc=(bx * 1.08, by * 1.08, 0.087), m=M("#C98A55"), r=0,
                         rot=(0, 18, a + 90), name="crease"))
    return item(objs, 0.192)


def build_donut():
    """Donut: golden ring, pink frosting with drippy edges and coloured sprinkles."""
    R, rr, rz = 0.062, 0.034, 0.029
    dough = lumpy_torus(R, rr, (0, 0, rz), M("#E3A05A"), maj=SEG, minr=7, sz=rz / rr)
    off = 0.0035
    prof = []
    for phi in (-18, 18, 55, 90, 125, 160, 196):
        p = math.radians(phi)
        prof.append((R + (rr + off) * math.cos(p), rz + (rz + off) * math.sin(p)))

    def drip(i, t, p):
        if i == 0:
            d = 0.010 * max(0.0, math.sin(5 * t + 0.4)) ** 2 + 0.004 * max(0.0, math.sin(9 * t))
            return (p[0], p[1], p[2] - d)
        if i == len(prof) - 1:
            return (p[0], p[1], p[2] - 0.004 * max(0.0, math.sin(4 * t + 1.0)))
        return p
    icing = lathe(prof, SEG, [M("#FF8FB1")], deform=drip, name="icing")
    objs = [dough, icing]
    rnd = random.Random(8)
    cols = ["mustard", "white", "sky", "mint", "tomato", "lilac"]
    for k in range(14):
        t = TAU * (k + rnd.uniform(-0.3, 0.3)) / 14
        phi = math.radians(rnd.uniform(35, 145))
        nr, nz = math.cos(phi), math.sin(phi) * (rz / rr)
        r = R + (rr + off + 0.001) * math.cos(phi)
        z = rz + (rz + off + 0.001) * math.sin(phi)
        objs.append(sprinkle((r * math.cos(t), r * math.sin(t), z), (nr * math.cos(t), nr * math.sin(t), nz), 0.014,
                             M(cols[k % len(cols)]), spin=rnd.uniform(0, math.pi)))
    return item(objs, 0.060)


def build_popcorn():
    """Popcorn: red/white striped bucket overflowing with lumpy buttery popcorn."""
    red, white = M("#E23B3B"), M("white")
    prof = [(0.050, 0.000), (0.054, 0.006), (0.073, 0.150), (0.078, 0.155), (0.078, 0.165), (0.073, 0.168)]
    bucket = lathe(prof, 12, [red, white], cap_bot=True, face_mat=lambda i, j: (j % 2) if i <= 1 else 0,
                   name="bucket")
    dprof = [(0.071, 0.160), (0.078, 0.180), (0.069, 0.203), (0.048, 0.220), (0.022, 0.231), (0.0, 0.234)]
    rnd = random.Random(12)

    def lumps(i, t, p):
        if i == 0:
            return p
        k = 1 + rnd.uniform(-0.07, 0.10)
        return (p[0] * k, p[1] * k, p[2] + rnd.uniform(-0.005, 0.008))
    corn, butter = M("#FFF3D6"), M("#FFE08A")
    dome = lathe(dprof, 12, [corn, butter], deform=lumps, face_mat=lambda i, j: 1 if (i * 5 + j * 3) % 4 == 0 else 0,
                 name="corn")
    objs = [bucket, dome]
    spots = [(0.000, 0, 0.012), (0.034, 20, 0.008), (0.034, 140, 0.008), (0.034, 260, 0.008), (0.060, 80, 0.006),
             (0.060, 200, 0.006), (0.060, 320, 0.006), (0.066, 20, 0.004), (0.066, 140, 0.002)]
    for k, (r, a, dz) in enumerate(spots):
        zz, _ = dome_at(dprof, r)
        ar = math.radians(a)
        objs.append(ball(0.023, loc=(r * math.cos(ar), r * math.sin(ar), zz + dz), m=(butter if k % 3 == 1 else corn),
                         seg=6, rings=4, jitter=0.25, seed=20 + k, name="kernel"))
    return item(objs, 0.226)


def build_pancakes():
    """Pancake stack: three pancakes on a small plate, butter pat, amber syrup with drips."""
    objs = [lathe([(0.090, 0.000), (0.125, 0.010), (0.123, 0.018), (0.112, 0.016), (0.096, 0.008)], 14,
                  [M("white"), M("offwhite")], band_mat=[0, 0, 1, 1], cap_bot=True, cap_top=True, name="plate")]
    edge, side = M("#C97A32"), M("#F2CA82")
    z = 0.008
    for k, (dx, dy, ph) in enumerate([(0.003, -0.002, 0.0), (-0.004, 0.003, 1.9), (0.002, 0.004, 3.7)]):
        r, h = 0.098 - k * 0.002, 0.025

        def lump(i, t, p, ph=ph):
            kk = 1 + 0.02 * math.sin(4 * t + ph) + 0.012 * math.sin(7 * t + 2 * ph)
            return (p[0] * kk, p[1] * kk, p[2])
        prof = [(r - 0.008, z), (r, z + 0.007), (r + 0.002, z + 0.017), (r - 0.006, z + h)]
        o = lathe(prof, SEG, [edge, side], band_mat=[0, 1, 0], cap_bot=(k == 0), cap_top=(k == 2), deform=lump,
                  loc=(dx, dy, 0), name="cake")
        objs.append(o)
        z += h - 0.002
    zt = z + 0.002

    def drip(i, t, p):
        if i == 0:
            k = 1 + 0.15 * max(0.0, math.sin(5 * t + 0.6)) ** 2
            return (p[0] * k, p[1] * k, p[2] - 0.003 * max(0.0, math.sin(5 * t + 0.6)))
        return p
    objs.append(lathe([(0.084, zt - 0.001), (0.078, zt + 0.004), (0.050, zt + 0.007), (0.0, zt + 0.008)], SEG,
                      [M("#A8521E")], deform=drip, name="syrup"))
    # drips run down the side under three of the syrup's lobes (front-facing ones first)
    for a in (227.1, 299.1, 83.1):
        ar = math.radians(a)
        objs.append(ball(1.0, loc=(0.096 * math.cos(ar), 0.096 * math.sin(ar), zt - 0.012), m=M("#A8521E"), seg=6,
                         rings=4, scale=(0.007, 0.012, 0.020), rot=(0, 0, a), name="drip"))
    objs.append(rbox((0.042, 0.042, 0.018), loc=(-0.006, 0.0, 0), z0=zt + 0.004, m=M("#FFE27A"), r=0.007, segs=1,
                     rot=(0, 0, 22), name="butter"))
    return item(objs, zt + 0.006)


def build_rings():
    """Onion rings: red/white checked paper boat holding four golden breaded rings."""
    red, white, inner = M("tomato"), M("white"), M("#FFF3DC")

    def sec(w, d, z):
        return [(x, y, z) for x, y in squircle(w, d, 16)]
    boat = kit.loft([sec(0.168, 0.098, 0.0), sec(0.214, 0.134, 0.050), sec(0.220, 0.140, 0.056),
                     sec(0.206, 0.126, 0.054), sec(0.164, 0.090, 0.012)], [red, white, inner],
                    band_mat=[0, 1, 2, 2], cap_bot=True, cap_top=True, name="boat",
                    face_mat=lambda i, j: (j % 2) if i == 0 else None, angle=50)
    boat.data.polygons[-1].material_index = 2
    objs = [boat]
    gold, dark = M("#E8A548"), M("#D38A36")
    for k, (loc, rot) in enumerate([((-0.046, 0.004, 0.030), (4, -6, 0)), ((0.048, -0.004, 0.032), (-6, 8, 0)),
                                    ((-0.012, 0.022, 0.070), (62, 0, 12)), ((0.034, -0.016, 0.072), (-58, 14, -24))]):
        objs.append(lumpy_torus(0.040, 0.0165, loc, gold if k % 2 == 0 else dark, rot=rot, maj=12, minr=5,
                                jitter=0.06, seed=31 + k))
    return item(objs, 0.100)


FOOD_AO = {"ao": 0.08, "ao_strength": 0.6}
MODELS = {
    "food_burger": (build_burger, 700, FOOD_AO),
    "food_cheese": (build_cheese, 700, FOOD_AO),
    "food_double": (build_double, 700, FOOD_AO),
    "food_veggie": (build_veggie, 700, FOOD_AO),
    "food_fries": (build_fries, 700, FOOD_AO),
    "food_soda": (build_soda, 700, FOOD_AO),
    "food_shake": (build_shake, 700, FOOD_AO),
    "food_tray": (build_tray, 700, FOOD_AO),
    "food_bag": (build_bag, 700, FOOD_AO),
    "food_coin": (build_coin, 700, {"ao": 0.05}),
    "food_gem": (build_gem, 700, {"ao": 0.05}),
    "food_cash": (build_cash, 400, {"ao": 0.05}),
    "food_patty_raw": (build_patty_raw, 700, FOOD_AO),
    # World Tour menu items (one per new machine in stations.py)
    "food_boba": (build_boba, 700, FOOD_AO),
    "food_smoothie": (build_smoothie, 700, FOOD_AO),
    "food_nuggets": (build_nuggets, 700, FOOD_AO),
    "food_cone": (build_cone, 700, FOOD_AO),
    "food_fish": (build_fish, 700, FOOD_AO),
    "food_cotton": (build_cotton, 700, FOOD_AO),
    "food_hotdog": (build_hotdog, 700, FOOD_AO),
    "food_coffee": (build_coffee, 700, FOOD_AO),
    "food_donut": (build_donut, 700, FOOD_AO),
    "food_popcorn": (build_popcorn, 700, FOOD_AO),
    "food_pancakes": (build_pancakes, 700, FOOD_AO),
    "food_rings": (build_rings, 700, FOOD_AO),
}
NEW_FOODS = ["boba", "smoothie", "nuggets", "cone", "fish", "cotton", "hotdog", "coffee", "donut", "popcorn",
             "pancakes", "rings"]

if __name__ == "__main__":
    kit.run(MODELS)
