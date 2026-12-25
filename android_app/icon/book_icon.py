#!/usr/bin/env python3
"""The app's launcher icon: a blocky closed Bible in a filled circle, rendered by the owner's
Visual_Project engine (Flexy Scribble), in the style of the owner's Deck Stream icon
(Kindle_Project/Tablet Steam App/appimage/tools/giraffe-icon.py): same disc, same rim, same
box-and-face shading, with a book in place of the giraffe's head.

One 1080p frame -> centre square -> circle mask (transparent outside) -> <out.png> at --size.
Run with the Visual_Project venv:
  ~/Documents/GitHub/Visual_Project/.venv/bin/python book_icon.py <out.png> [--size 1024]
android_app/icon/make_mipmaps.sh turns the 1024 px picture into the app's mipmap PNGs."""
import argparse, importlib.util, math, os, subprocess, sys

VP = os.path.expanduser(os.environ.get("VISUAL_PROJECT", "~/Documents/GitHub/Visual_Project"))
spec = importlib.util.spec_from_file_location("giraffe_trampoline", os.path.join(VP, "YTShorts", "giraffe_trampoline.py"))
gt = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gt)
from flexy_scribble import api  # noqa: E402
from flexy_scribble.api import Add, Circle, Coord, Pan, Rotate, Zoom  # noqa: E402

BG = "#000000"          # outside the circle, masked away
DISC = "#1B2838"        # the Deck Stream icon's disc
RIM = "#66C0F4"         # and its rim
RIM_W = 0.19            # rim width, world units (about the Deck Stream icon's share of the radius)
LEATHER = "#6B3A22"     # brown calf leather
BAND = "#5A2F1B"        # raised bands on the spine, a shade darker
PAGES = "#F1E6C8"       # cream page block
GILT = "#E2B447"        # gold tooling: the cover frame, the cross, the spine rules


def build_book(dz=0.0):
    """A closed leather-bound book standing upright, cover facing +z, spine on the left (-x), in the
    classic hand-bound manner: boards that overhang the pages, a spine thicker than the boards with
    raised bands across it and a gilt frame and cross on the front
    (a red ribbon marker was tried and left out, owner 2026-12-25). dz moves the whole book toward the camera."""
    w, h, t = 1.4, 1.85, 0.56       # board width, height, book thickness
    c = 0.07                        # board thickness
    o = 0.06                        # how far the boards overhang the pages
    y0 = 0.0                        # book centre height
    fz = t / 2 + dz                 # front face of the front board
    gold = dict(outline=GILT, stroke=0.5)

    def box(center, size, color, **kw):
        return gt.box((center[0], center[1], center[2] + dz), size, color, **kw)

    def beam(a, b, thick, color, **kw):
        return gt.beam((a[0], a[1], a[2] + dz), (b[0], b[1], b[2] + dz), thick, color, **kw)

    sx = -w / 2 - 0.03              # spine centre: a rounded spine stands proud of the boards
    parts = [
        box((0.0, y0, t / 2 - c / 2), (w, h, c), LEATHER),                       # front board
        box((0.0, y0, -t / 2 + c / 2), (w, h, c), LEATHER),                      # back board
        box((sx, y0, 0.0), (0.1, h, t + 0.03), LEATHER),                         # spine
        box((0.0, y0, 0.0), (w - o, h - 2 * o, t - 2 * c), PAGES),               # page block
    ]
    # four raised bands across the spine, with a gilt rule above and below each
    for i in range(4):
        by = y0 - h / 2 + h * (i + 1) / 5
        parts.append(box((sx - 0.02, by, 0.0), (0.12, 0.07, t + 0.06), BAND))
        for dy in (-0.075, 0.075):
            parts.append(box((sx - 0.052, by + dy, 0.0), (0.02, 0.018, t), GILT, **gold))
    # gilt frame on the front board
    m, g, fl = 0.1, 0.03, 0.012     # margin, rule width, rule thickness
    fw, fh = w - 2 * m, h - 2 * m
    for (cx, cy, sw, sh) in [(0.0, y0 + fh / 2, fw, g), (0.0, y0 - fh / 2, fw, g),
                             (-fw / 2, y0, g, fh), (fw / 2, y0, g, fh)]:
        parts.append(box((cx, cy, t / 2 + fl / 2), (sw, sh, fl), GILT, **gold))
    # gilt cross
    parts.append(box((0.0, y0 + 0.05, t / 2 + 0.013), (0.15, 0.95, 0.026), GILT, **gold))
    parts.append(box((0.0, y0 + 0.27, t / 2 + 0.015), (0.58, 0.15, 0.026), GILT, **gold))
    return parts


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("--size", type=int, default=1024)
    ap.add_argument("--radius", type=float, default=1.55, help="disc radius, world units")
    ap.add_argument("--dz", type=float, default=2.0,
                    help="move the book toward the camera: the disc is drawn at z = 0 (Circle takes no z), and a yawed book behind that plane is hidden")
    ap.add_argument("--center", default="-0.08,0.0", help="disc centre (and camera) in view units")
    ap.add_argument("--yaw", type=float, default=0.5)
    ap.add_argument("--pitch", type=float, default=0.18)
    ap.add_argument("--zoom", type=float, default=2.0)
    ap.add_argument("--debug", default="", help="also write the full frame here")
    a = ap.parse_args()

    scene = api.open(fps=30, background=BG, seed=1, resolution="1080p")
    parts = build_book(a.dz)
    for p in parts:
        p.declare(scene)
    book = scene.group(*[p.ref for p in parts])
    cx, cy = map(float, a.center.split(","))
    # the rim is a larger filled circle behind the disc: a stroked circle left a dark seam at 3 o'clock
    rim = scene.declare(Circle(radius=a.radius + RIM_W, center=Coord(cx, cy), color=RIM, stroke_width=1.0,
                               fill_color=RIM, fill_opacity=1.0, z_index=-11))
    disc = scene.declare(Circle(radius=a.radius, center=Coord(cx, cy), color=DISC, stroke_width=1.0,
                                fill_color=DISC, fill_opacity=1.0, z_index=-10))
    shading = [v for p in parts for v in p.shading()]
    scene.play(Add(target=rim, run_time=gt.STEP), Add(target=disc, run_time=gt.STEP), *[Add(target=p.ref, run_time=gt.STEP) for p in parts],
               Rotate(target=book, yaw=a.yaw, run_time=gt.STEP, rate_func="constant"),
               Pan(to=Coord(cx, cy), run_time=gt.STEP, rate_func="constant"),
               Zoom(magnification=a.zoom, run_time=gt.STEP, rate_func="constant"), duration=gt.STEP)
    scene.play(Rotate(target=book, pitch=a.pitch, run_time=gt.STEP, rate_func="constant"), duration=gt.STEP)
    scene.play(*shading, duration=gt.STEP)
    scene.play(duration=gt.STEP)
    scene.freeze()
    with scene.pictures() as reel:
        pic = reel.at(reel.frame_count / reel.fps - 1e-3)
        w, h, px = pic.width, pic.height, bytearray(pic.rgba())
    if a.debug:
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", "%dx%d" % (w, h),
                        "-i", "-", "-vf", "scale=960:-2", "-frames:v", "1", a.debug], input=bytes(px))

    # circle edge on the centre row: first pixel from the left that is not background
    row = h // 2
    left = next(x for x in range(w) if max(px[(row * w + x) * 4:(row * w + x) * 4 + 3]) > 24)
    rad = w / 2 - left - 2   # inside the anti-aliased edge (no dark hairline from the background)
    side = int(math.ceil(2 * rad)) + 4
    x0, y0 = (w - side) // 2, (h - side) // 2
    out = bytearray(side * side * 4)
    c = side / 2
    for y in range(side):
        for x in range(side):
            i = ((y0 + y) * w + x0 + x) * 4
            o = (y * side + x) * 4
            d = math.hypot(x + 0.5 - c, y + 0.5 - c)
            alpha = max(0.0, min(1.0, rad + 0.5 - d))   # 1 px anti-aliased edge
            out[o:o + 3] = px[i:i + 3]
            out[o + 3] = int(round(alpha * px[i + 3]))
    r = subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", "%dx%d" % (side, side),
                        "-i", "-", "-vf", "scale=%d:%d:flags=lanczos" % (a.size, a.size), "-frames:v", "1",
                        "-pix_fmt", "rgba", a.out], input=bytes(out))
    if r.returncode:
        sys.exit("ffmpeg failed")
    print("%s: %dx%d from a %d px circle" % (a.out, a.size, a.size, side))


if __name__ == "__main__":
    main()
