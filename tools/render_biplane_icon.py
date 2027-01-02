#!/usr/bin/env python3
"""Render our own 1.12.2 biplane icon from the shipped BBModel + texture.

Software-painted (numpy + PIL) 3/4 view of the actual 1.12.2 biplane model
(assets/immersive_aircraft/objects/biplane.bbmodel + textures/entity/biplane.png)
over a procedural sky. No external 3D tools required.

Usage: python3 tools/render_biplane_icon.py [--out PATH] [--preview PATH]
"""
import argparse
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = os.path.join(ROOT, "src/main/resources/assets/immersive_aircraft/objects/biplane.bbmodel")
TEXTURE = os.path.join(ROOT, "src/main/resources/assets/immersive_aircraft/textures/entity/biplane.png")

SIZE = 512
SS = 2  # supersample factor
W = SIZE * SS

# Camera: 3/4 front-right view, gentle elevation (keeps fuselage, propeller and both wings readable). Model +z is nose, +y is up, +x is right wing.
CAM_DIR = np.array([0.68, 0.22, 0.95], dtype=np.float64)
CAM_DIR /= np.linalg.norm(CAM_DIR)
LOOK_AT = np.array([0.0, 2.0, -6.0], dtype=np.float64)
CAM_DIST = 235.0
FOV_DEG = 30.0
LIGHT_DIR = np.array([-0.35, 0.78, 0.52], dtype=np.float64)
LIGHT_DIR /= np.linalg.norm(LIGHT_DIR)


def rot_matrix_xyz(rot_deg, origin):
    """Blockbench Euler rotation (Z*Y*X order as in Blockbench) about origin; identity here for this model."""
    rx, ry, rz = [math.radians(float(a)) for a in rot_deg]
    if abs(rx) + abs(ry) + abs(rz) < 1e-9:
        return np.eye(3)
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def load_geometry():
    data = json.load(open(MODEL, "r", encoding="utf-8"))
    tex = Image.open(TEXTURE).convert("RGBA")
    tex_arr = np.asarray(tex, dtype=np.float32) / 255.0
    res_w = float(data["resolution"]["width"])
    res_h = float(data["resolution"]["height"])
    tex_w, tex_h = tex.size
    u_scale = tex_w / res_w
    v_scale = tex_h / res_h

    tris = []
    for elem in data["elements"]:
        if elem.get("name") == "banner_0":
            continue  # banners are player-supplied/transparent; keep unseen
        origin = np.array(elem.get("origin", [0, 0, 0]), dtype=np.float64)
        rot = elem.get("rotation", [0, 0, 0])
        R = rot_matrix_xyz(rot, origin)
        verts = {k: (R @ (np.array(v, dtype=np.float64) - origin)) + origin
                 for k, v in elem.get("vertices", {}).items()}
        for face in elem.get("faces", {}).values():
            names = face.get("vertices", [])
            if len(names) < 3:
                continue
            if face.get("texture") is None:
                continue
            uvs = face.get("uv", {})
            pts = [verts[n] for n in names]
            uv_px = [np.array([uvs[n][0] * u_scale, uvs[n][1] * v_scale], dtype=np.float64) for n in names]
            # triangulate fan (all faces are quads in this model)
            for i in range(1, len(pts) - 1):
                tri_pts = np.array([pts[0], pts[i], pts[i + 1]])
                tri_uv = np.array([uv_px[0], uv_px[i], uv_px[i + 1]])
                tris.append((tri_pts, tri_uv))
    return tris, tex_arr


def make_camera():
    cam = LOOK_AT + CAM_DIR * CAM_DIST
    f = LOOK_AT - cam
    f /= np.linalg.norm(f)
    up = np.array([0.0, 1.0, 0.0])
    s = np.cross(f, up)
    s /= np.linalg.norm(s)
    u = np.cross(s, f)
    return cam, s, u, f


def project_points(points, cam, s, u, f, focal, cx, cy):
    rel = points - cam
    xc = rel @ s
    yc = rel @ u
    zc = rel @ f
    px = cx + focal * xc / zc
    py = cy - focal * yc / zc
    return np.stack([px, py], axis=-1), zc


def render_plane(tris, tex_arr):
    cam, s, u, f = make_camera()
    focal = (W * 0.5) / math.tan(math.radians(FOV_DEG) * 0.5)
    # First project all points to fit nicely in the frame
    all_pts = np.concatenate([t[0] for t in tris], axis=0)
    proj, _ = project_points(all_pts, cam, s, u, f, focal, 0.0, 0.0)
    min_xy = proj.min(axis=0)
    max_xy = proj.max(axis=0)
    span = max_xy - min_xy
    margin = W * 0.115
    scale = min((W - 2 * margin) / span[0], (W - 2 * margin) / span[1])
    center = (min_xy + max_xy) * 0.5
    cx = W * 0.5 - center[0] * scale
    cy = W * 0.5 - center[1] * scale

    color = np.zeros((W, W, 3), dtype=np.float32)
    alpha = np.zeros((W, W), dtype=np.float32)
    zbuf = np.full((W, W), 1e30, dtype=np.float64)
    th, tw = tex_arr.shape[:2]

    for pts, uv in tris:
        proj, z = project_points(pts, cam, s, u, f, focal, 0.0, 0.0)
        proj = proj * scale + np.array([cx, cy])
        if np.any(z <= 0.5):
            continue
        # Face normal (world), oriented toward the camera for lighting
        n = np.cross(pts[1] - pts[0], pts[2] - pts[0])
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            continue
        n /= ln
        centroid = pts.mean(axis=0)
        if np.dot(n, cam - centroid) < 0:
            n = -n
        ndotl = max(0.0, float(np.dot(n, LIGHT_DIR)))
        shade = 0.76 + 0.32 * ndotl

        x0, y0 = proj[0]
        x1, y1 = proj[1]
        x2, y2 = proj[2]
        area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if abs(area) < 1e-9:
            continue
        minx = max(0, int(math.floor(min(x0, x1, x2))))
        maxx = min(W - 1, int(math.ceil(max(x0, x1, x2))))
        miny = max(0, int(math.floor(min(y0, y1, y2))))
        maxy = min(W - 1, int(math.ceil(max(y0, y1, y2))))
        if minx > maxx or miny > maxy:
            continue
        xs = np.arange(minx, maxx + 1, dtype=np.float64) + 0.5
        ys = np.arange(miny, maxy + 1, dtype=np.float64) + 0.5
        gx, gy = np.meshgrid(xs, ys)
        w0 = ((x1 - x0) * (gy - y0) - (gx - x0) * (y1 - y0)) / area
        # use proper edge functions: barycentric for vertex0, vertex1, vertex2
        # Solve p = a*v0 + b*v1 + c*v2, a+b+c=1
        denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(denom) < 1e-9:
            continue
        a = ((y1 - y2) * (gx - x2) + (x2 - x1) * (gy - y2)) / denom
        b = ((y2 - y0) * (gx - x2) + (x0 - x2) * (gy - y2)) / denom
        c = 1.0 - a - b
        eps = 1e-7
        inside = (a >= -eps) & (b >= -eps) & (c >= -eps)
        if not np.any(inside):
            continue
        # perspective-correct depth + UV
        z0, z1, z2 = z
        invz = a / z0 + b / z1 + c / z2
        depth = 1.0 / invz
        uu = (a * uv[0][0] / z0 + b * uv[1][0] / z1 + c * uv[2][0] / z2) / invz
        vv = (a * uv[0][1] / z0 + b * uv[1][1] / z1 + c * uv[2][1] / z2) / invz
        ut = np.clip(np.floor(uu).astype(np.int32), 0, tw - 1)
        vt = np.clip(np.floor(vv).astype(np.int32), 0, th - 1)
        texel = tex_arr[vt, ut]
        ta = texel[..., 3]
        mask = inside & (ta >= 0.5)
        sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
        closer = mask & (depth < sub_z)
        if not np.any(closer):
            continue
        sub_z[closer] = depth[closer]
        rgb = texel[..., :3] * shade
        sub_c = color[miny:maxy + 1, minx:maxx + 1]
        sub_c[closer] = rgb[closer]
        alpha[miny:maxy + 1, minx:maxx + 1][closer] = ta[closer]

    return color, alpha


def make_sky():
    """Procedural sky with soft clouds; own artwork, no upstream icon pixels used."""
    hh = W
    yy = np.linspace(0.0, 1.0, hh, dtype=np.float32)[:, None]
    xx = np.linspace(0.0, 1.0, W, dtype=np.float32)[None, :]
    top = np.array([0.23, 0.46, 0.82], dtype=np.float32)
    mid = np.array([0.46, 0.68, 0.93], dtype=np.float32)
    bot = np.array([0.81, 0.90, 0.98], dtype=np.float32)
    t = np.clip(yy, 0, 1)
    sky = np.where(t[..., None] < 0.58,
                   top + (mid - top) * (t[..., None] / 0.58),
                   mid + (bot - mid) * ((t[..., None] - 0.58) / 0.42))
    # subtle sun glow in upper-left
    glow = np.exp(-(((xx - 0.18) ** 2 + (yy - 0.16) ** 2) / 0.09))
    sky = sky + glow[..., None] * np.array([0.10, 0.09, 0.06], dtype=np.float32)
    sky = np.clip(sky, 0, 1)

    rng = np.random.default_rng(1202)
    cloud = Image.new("L", (W, W), 0)
    draw = ImageDraw.Draw(cloud)
    # soft cumulus banks placed mostly around the edges/behind the aircraft
    banks = [
        # cx, cy, width, height, puffs
        (0.13, 0.24, 0.30, 0.14), (0.86, 0.20, 0.34, 0.15), (0.72, 0.78, 0.42, 0.18),
        (0.20, 0.76, 0.38, 0.16), (0.42, 0.12, 0.26, 0.12), (0.95, 0.58, 0.28, 0.15),
        (0.03, 0.55, 0.24, 0.13), (0.52, 0.90, 0.34, 0.14),
    ]
    for (cx_f, cy_f, wf, hf) in banks:
        cx, cy = cx_f * W, cy_f * W
        bw, bh = wf * W, hf * W
        for _ in range(18):
            px = cx + rng.normal(0, bw * 0.27)
            py = cy + rng.normal(0, bh * 0.22)
            rx = bw * rng.uniform(0.10, 0.24)
            ry = bh * rng.uniform(0.16, 0.34)
            draw.ellipse([px - rx, py - ry, px + rx, py + ry], fill=int(rng.uniform(110, 190)))
    cloud = cloud.filter(ImageFilter.GaussianBlur(W * 0.018))
    cloud_small = Image.new("L", (W, W), 0)
    d2 = ImageDraw.Draw(cloud_small)
    for _ in range(260):
        px = rng.uniform(0, W)
        py = rng.uniform(0.08 * W, 0.95 * W)
        rx = rng.uniform(0.012, 0.06) * W
        ry = rng.uniform(0.008, 0.028) * W
        d2.ellipse([px - rx, py - ry, px + rx, py + ry], fill=int(rng.uniform(40, 100)))
    cloud_small = cloud_small.filter(ImageFilter.GaussianBlur(W * 0.008))
    cm = np.asarray(cloud, dtype=np.float32) / 255.0
    cm2 = np.asarray(cloud_small, dtype=np.float32) / 255.0
    # denser centre, soft edges
    density = np.clip(cm * 1.35 + cm2 * 0.55, 0, 1)
    density = density * density * (3 - 2 * density)
    # cloud colour: bright top, cool blue-grey underside from vertical gradient of mask
    blur_more = np.asarray(cloud.filter(ImageFilter.GaussianBlur(W * 0.03)), dtype=np.float32) / 255.0
    under = np.clip((blur_more - cm) * 3.0, 0, 1)
    cloud_col = np.ones((W, W, 3), dtype=np.float32) * np.array([1.0, 1.0, 1.0], dtype=np.float32)
    cloud_col = cloud_col - under[..., None] * np.array([0.05, 0.015, 0.09], dtype=np.float32)
    cloud_a = np.clip(density * 0.86, 0, 1)[..., None]
    out = sky * (1 - cloud_a) + cloud_col * cloud_a
    return np.clip(out, 0, 1)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(ROOT, "src/main/resources/icon.png"))
    ap.add_argument("--preview", default=None, help="also write an unquantized preview here")
    args = ap.parse_args()

    tris, tex_arr = load_geometry()
    color, alpha = render_plane(tris, tex_arr)
    print(f"triangles rendered: {len(tris)}")
    sky = make_sky()
    a = alpha[..., None]
    comp = sky * (1 - a) + color * a
    img = Image.fromarray((np.clip(comp, 0, 1) * 255.0 + 0.5).astype(np.uint8), "RGB")
    img = img.resize((SIZE, SIZE), Image.LANCZOS)
    if args.preview:
        img.save(args.preview, optimize=True)
        print("preview", args.preview, os.path.getsize(args.preview), "bytes")
    # 256-colour palette keeps the 512x512 PNG comfortably below the 100 KB avatar upload cap.
    quant = img.quantize(colors=256, method=Image.MEDIANCUT, dither=Image.FLOYDSTEINBERG)
    quant.save(args.out, optimize=True)
    print("saved", args.out, os.path.getsize(args.out), "bytes", img.size)


if __name__ == "__main__":
    main()
