#!/usr/bin/env python3
"""Generate the Nine Lives GUI texture set as RGBA pixel art.

ImageGen was unavailable (HTTP 403) in this environment, so the assets are
authored here with Pillow/numpy: hand-built 9x9 heart sprites, vector-derived
32x32 hearts, and native-resolution 9-slice panels/buttons/tabs.
Run: python3 tools/gen_textures.py
"""
from __future__ import annotations

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/client/resources/assets/ninelives/textures/gui"
ENTITY_OUT = ROOT / "src/client/resources/assets/ninelives/textures/entity"
PREVIEW = ROOT / "build/texture_preview.png"
OUT.mkdir(parents=True, exist_ok=True)
ENTITY_OUT.mkdir(parents=True, exist_ok=True)

DARK = (37, 7, 13, 255)
DARK2 = (26, 5, 9, 255)
GOLD = (217, 164, 65, 255)
GOLD_DARK = (138, 101, 36, 255)
GOLD_BRIGHT = (255, 217, 128, 255)
GOLD_PALE = (255, 240, 188, 255)
BURGUNDY = (122, 22, 38, 255)
BURGUNDY_LIGHT = (147, 32, 47, 255)
BURGUNDY_DARK = (74, 13, 24, 255)
BURGUNDY_DEEP = (58, 10, 19, 255)
CRIMSON = (178, 53, 69, 255)
HIGHLIGHT = (208, 106, 112, 255)
GLASS_TOP = (30, 20, 26, 240)
GLASS_BOTTOM = (14, 9, 13, 240)


# ---------------------------------------------------------------------------
# small 9x9 hearts (hand-authored mask, palette rings)
# ---------------------------------------------------------------------------

MASK = [
    "..##.##..",
    ".#######.",
    "#########",
    "#########",
    "#########",
    ".#######.",
    "..#####..",
    "...###...",
    "....#....",
]


def mask_at(x: int, y: int) -> bool:
    if x < 0 or y < 0 or x >= 9 or y >= 9:
        return False
    return MASK[y][x] == "#"


def is_boundary(x: int, y: int) -> bool:
    if not mask_at(x, y):
        return False
    return not all(mask_at(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def is_inner_ring(x: int, y: int) -> bool:
    if not mask_at(x, y) or is_boundary(x, y):
        return False
    return any(
        not mask_at(x + dx, y + dy)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1))
    )


def small_heart(kind: str) -> Image.Image:
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    px = img.load()
    crack = {(4, 1), (3, 2), (4, 3), (3, 4), (4, 5), (3, 6), (4, 7)}
    for y in range(9):
        for x in range(9):
            if not mask_at(x, y):
                continue
            if kind == "gold":
                boundary, ring_top, ring_bottom = (42, 26, 6, 255), GOLD_PALE, GOLD_DARK
                base, shade, light = (217, 164, 65, 255), (176, 126, 40, 255), (255, 217, 128, 255)
            elif kind == "cracked":
                boundary, ring_top, ring_bottom = (36, 8, 14, 255), (160, 120, 52, 255), (61, 28, 30, 255)
                base, shade, light = (110, 38, 48, 255), (78, 24, 32, 255), (138, 52, 60, 255)
            else:
                boundary, ring_top, ring_bottom = DARK, (201, 155, 63, 255), BURGUNDY_DARK
                base, shade, light = BURGUNDY, BURGUNDY_DARK, BURGUNDY_LIGHT

            color = base
            if is_boundary(x, y):
                color = boundary
            elif is_inner_ring(x, y):
                color = ring_top if (x + y <= 7) else ring_bottom
            else:
                if x + y >= 11:
                    color = shade
                elif x + y <= 5:
                    color = light

            if kind == "half" and x >= 5 and not is_boundary(x, y):
                color = (27, 6, 10, 255) if not is_inner_ring(x, y) else (42, 10, 18, 255)

            if kind == "full" or kind == "half":
                if (x, y) in ((2, 2), (2, 3)):
                    color = HIGHLIGHT
                elif (x, y) == (3, 2):
                    color = CRIMSON
            elif kind == "gold":
                if (x, y) in ((2, 2), (3, 2), (2, 3)):
                    color = GOLD_PALE
            elif kind == "cracked":
                if (x, y) == (2, 2):
                    color = (140, 70, 78, 255)

            if kind == "cracked" and (x, y) in crack:
                color = (20, 5, 8, 255)

            px[x, y] = color
    return img


# ---------------------------------------------------------------------------
# big 32x32 hearts: vector silhouette, rings, shading, then palette quantised
# ---------------------------------------------------------------------------

FULL_PALETTE = [DARK, GOLD, BURGUNDY, BURGUNDY_LIGHT, BURGUNDY_DARK, CRIMSON, HIGHLIGHT, (240, 160, 166, 255)]
GOLD_PALETTE = [(42, 26, 6, 255), GOLD_BRIGHT, GOLD, (176, 126, 40, 255), GOLD_PALE, (107, 74, 22, 255)]
CRACK_PALETTE = [(36, 8, 14, 255), (169, 130, 58, 255), (90, 32, 41, 255), (58, 18, 24, 255),
                 (116, 48, 58, 255), (20, 5, 8, 255), (140, 70, 78, 255)]


def heart_mask(size: int = 512) -> Image.Image:
    img = Image.new("L", (size, size), 0)
    pts = []
    for i in range(720):
        t = 2 * math.pi * i / 720
        x = 16 * math.sin(t) ** 3
        y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
        pts.append((x, -y))
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    minx, maxx = min(xs), max(xs)
    miny, maxy = min(ys), max(ys)
    margin = size * 0.06
    scale = (size - margin * 2) / max(maxx - minx, maxy - miny)
    mapped = [((x - (minx + maxx) / 2) * scale + size / 2,
               (y - (miny + maxy) / 2) * scale + size / 2) for x, y in pts]
    ImageDraw.Draw(img).polygon(mapped, fill=255)
    return img


def quantize(img: Image.Image, palette: list[tuple[int, int, int, int]]) -> Image.Image:
    arr = np.array(img.convert("RGBA")).astype(np.int16)
    alpha = arr[:, :, 3]
    rgb = arr[:, :, :3].astype(np.int16)
    pal = np.array([[c[0], c[1], c[2]] for c in palette], dtype=np.int16)
    dist = ((rgb[:, :, None, :] - pal[None, None, :, :]) ** 2).sum(axis=3)
    idx = dist.argmin(axis=2)
    out = np.zeros_like(arr)
    for i, c in enumerate(palette):
        sel = idx == i
        out[sel] = c
    out[:, :, 3] = np.where(alpha >= 110, 255, 0)
    out[out[:, :, 3] == 0] = 0
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def big_heart(kind: str) -> Image.Image:
    # Silhouette at 32px, derived from the vector heart then thresholded so the
    # outline and shading bands stay clean pixel art (no blended-ring noise).
    hi = heart_mask(512)
    mask_img = hi.resize((32, 32), Image.LANCZOS).point(lambda p: 255 if p >= 110 else 0)
    mask_img = mask_img.filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.MinFilter(3))
    m = np.array(mask_img) > 128
    erode1 = np.array(mask_img.filter(ImageFilter.MinFilter(3))) > 128
    erode2 = np.array(mask_img.filter(ImageFilter.MinFilter(5))) > 128
    boundary = m & ~erode1
    ring = erode1 & ~erode2
    interior = erode2

    h, w = m.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)

    if kind == "gold":
        boundary_color = (42, 26, 6)
        ring_color = (255, 240, 188)
        bands = [(0.0, (255, 217, 128)), (0.45, (217, 164, 65)), (1.0, (176, 126, 40))]
        highlight = (255, 240, 188)
        shadow = (138, 101, 36)
    elif kind == "cracked":
        boundary_color = (36, 8, 14)
        ring_color = (160, 120, 52)
        bands = [(0.0, (138, 52, 60)), (0.5, (110, 38, 48)), (1.0, (78, 24, 32))]
        highlight = (150, 62, 70)
        shadow = (58, 18, 24)
    else:
        boundary_color = (37, 7, 13)
        ring_color = (201, 155, 63)
        bands = [(0.0, (147, 32, 47)), (0.5, (122, 22, 38)), (1.0, (74, 13, 24))]
        highlight = (208, 106, 112)
        shadow = (74, 13, 24)

    arr = np.zeros((h, w, 4), dtype=np.uint8)
    for y in range(h):
        t = y / (h - 1)
        for i in range(len(bands) - 1):
            p0, c0 = bands[i]
            p1, c1 = bands[i + 1]
            if p0 <= t <= p1:
                k = (t - p0) / max(1e-6, p1 - p0)
                arr[y, :, :3] = [int(c0[j] + (c1[j] - c0[j]) * k) for j in range(3)]
                break
    arr[:, :, 3] = 255
    arr[~interior] = 0
    arr[ring, :3] = ring_color
    arr[ring, 3] = 255
    arr[boundary, :3] = boundary_color
    arr[boundary, 3] = 255

    # Gloss in the upper-left lobe + warm bottom-right inner shadow for all three heart variants.
    cx, cy, rx, ry = w * 0.33, h * 0.30, w * 0.15, h * 0.12
    gloss = interior & (((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2 <= 1)
    arr[gloss, :3] = highlight
    cx, cy = w * 0.30, h * 0.26
    gloss2 = interior & (((xx - cx) / (w * 0.06)) ** 2 + ((yy - cy) / (h * 0.05)) ** 2 <= 1)
    if kind == "full":
        arr[gloss2, :3] = (240, 160, 166)
    elif kind == "gold":
        arr[gloss2, :3] = (255, 250, 224)
    arr[interior & ((xx / w + yy / h) > 1.42), :3] = shadow

    if kind == "cracked":
        img = Image.fromarray(arr, "RGBA")
        d = ImageDraw.Draw(img)
        pts = [(16, 3), (13, 9), (17, 14), (13, 19), (17, 24), (14, 27)]
        d.line(pts, fill=(20, 5, 8, 255), width=1)
        d.line([(p[0] + 1, p[1]) for p in pts], fill=(150, 62, 70, 255), width=1)
        arr = np.array(img)

    return Image.fromarray(arr, "RGBA")


# ---------------------------------------------------------------------------
# UI panels, buttons, tabs, progress
# ---------------------------------------------------------------------------

def vertical_gradient(w: int, h: int, stops: list[tuple[float, tuple[int, int, int]]]) -> Image.Image:
    arr = np.zeros((h, w, 3), dtype=np.uint8)
    for y in range(h):
        t = y / max(1, h - 1)
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= t <= p1:
                k = (t - p0) / max(1e-6, p1 - p0)
                arr[y, :, :] = [int(c0[j] + (c1[j] - c0[j]) * k) for j in range(3)]
                break
    img = Image.fromarray(arr, "RGB").convert("RGBA")
    return img


def paste_rounded(img: Image.Image, box, radius: int, fill_img: Image.Image) -> None:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(box, radius=radius, fill=255)
    img.paste(fill_img, (0, 0), mask)


def panel(highlight: bool) -> Image.Image:
    w = h = 24
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    glass = vertical_gradient(w, h, [(0.0, (56, 36, 45) if highlight else (44, 28, 35)),
                                     (1.0, (26, 16, 21) if highlight else (20, 12, 16))])
    paste_rounded(img, [2, 2, 21, 21], 5, glass)
    d = ImageDraw.Draw(img)
    outer = (26, 6, 10, 255) if not highlight else (40, 12, 18, 255)
    mid = (138, 101, 36, 255) if not highlight else (201, 155, 63, 255)
    bright = (201, 155, 63, 255) if not highlight else (255, 217, 128, 255)
    frame = (74, 13, 24, 255) if not highlight else (122, 22, 38, 255)
    d.rounded_rectangle([0, 0, 23, 23], radius=6, outline=outer, width=1)
    d.rounded_rectangle([1, 1, 22, 22], radius=5, outline=mid, width=1)
    d.rounded_rectangle([2, 2, 21, 21], radius=5, outline=bright, width=1)
    d.rounded_rectangle([3, 3, 20, 20], radius=4, outline=frame, width=1)
    d.line([(6, 3), (17, 3)], fill=(147, 32, 47, 255) if not highlight else (178, 53, 69, 255))
    d.line([(3, 6), (3, 17)], fill=(107, 74, 22, 255))
    d.line([(20, 6), (20, 17)], fill=(74, 48, 16, 255))
    d.line([(6, 20), (17, 20)], fill=(58, 10, 19, 255))
    # Symmetrical corner filigree jewels on all 4 corners.
    for x, y, dx, dy in ((4, 4, 1, 1), (19, 4, -1, 1), (4, 19, 1, -1), (19, 19, -1, -1)):
        d.point((x, y), fill=(255, 240, 188, 255))
        d.point((x + dx, y), fill=(160, 118, 44, 255))
        d.point((x, y + dy), fill=(160, 118, 44, 255))
    return img


def button(hover: bool, w: int = 96, h: int = 20, tab: bool = False, active: bool = False) -> Image.Image:
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    if tab:
        stops = ([(0.0, (122, 22, 38)), (1.0, (58, 10, 19))] if active
                 else [(0.0, (34, 16, 21)), (1.0, (20, 9, 13))])
        outer = (26, 6, 10, 255)
        edge = (201, 155, 63, 255) if active else (107, 74, 22, 255)
        top = (255, 217, 128, 255) if active else (58, 30, 22, 255)
        bottom = (42, 10, 18, 255)
    else:
        stops = ([(0.0, (147, 32, 47)), (0.55, (92, 16, 28)), (1.0, (58, 10, 19))] if hover
                 else [(0.0, (122, 22, 38)), (0.55, (74, 13, 24)), (1.0, (46, 8, 15))])
        outer = (26, 6, 10, 255)
        edge = (255, 217, 128, 255) if hover else (201, 155, 63, 255)
        top = (224, 106, 118, 255) if hover else (156, 40, 54, 255)
        bottom = (26, 6, 10, 255)

    body = vertical_gradient(w, h, stops)
    paste_rounded(img, [2, 2, w - 3, h - 3], 4 if tab else 5, body)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=6 if not tab else 5, outline=outer, width=1)
    d.rounded_rectangle([1, 1, w - 2, h - 2], radius=5 if not tab else 4, outline=edge, width=1)
    d.line([(4, 3), (w - 5, 3)], fill=top)
    d.line([(4, h - 4), (w - 5, h - 4)], fill=bottom)
    if tab and active:
        d.line([(5, 2), (w - 6, 2)], fill=(255, 240, 188, 255))
    return img


def progress_frame() -> Image.Image:
    w, h = 120, 10
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=5, outline=(26, 6, 10, 255), width=1)
    d.rounded_rectangle([1, 1, w - 2, h - 2], radius=4, outline=GOLD, width=1)
    d.line([(5, h - 2), (w - 6, h - 2)], fill=(107, 74, 22, 255))
    d.line([(5, 1), (w - 6, 1)], fill=(255, 217, 128, 255))
    return img


def progress_fill() -> Image.Image:
    w, h = 118, 8
    arr = np.zeros((h, w, 4), dtype=np.uint8)
    for x in range(w):
        t = x / max(1, w - 1)
        r = int(214 + 41 * t)
        g = int(158 + 59 * t)
        b = int(58 + 70 * t)
        arr[:, x, :3] = (r, g, b)
        arr[:, x, 3] = 255
    img = Image.fromarray(arr, "RGBA")
    d = ImageDraw.Draw(img)
    d.line([(2, 0), (w - 3, 0)], fill=(255, 244, 200, 255))
    d.line([(1, 1), (w - 2, 1)], fill=(255, 228, 148, 255))
    d.line([(2, h - 1), (w - 3, h - 1)], fill=(162, 114, 34, 255))
    # Rounded pill mask matching progress_frame inner void (radius 3).
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=3, fill=255)
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def hud_pill(hover: bool) -> Image.Image:
    w, h = 48, 18
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    stops = ([(0.0, (78, 22, 34)), (1.0, (34, 11, 18))] if hover
             else [(0.0, (38, 18, 25)), (1.0, (18, 9, 13))])
    body = vertical_gradient(w, h, stops)
    arr = np.array(body)
    arr[:, :, 3] = 232 if hover else 218
    body = Image.fromarray(arr, "RGBA")
    paste_rounded(img, [2, 2, w - 3, h - 3], 4, body)
    d = ImageDraw.Draw(img)
    outer = (24, 5, 9, 245)
    edge = (255, 217, 128, 255) if hover else (196, 148, 58, 245)
    top_sheen = (196, 66, 82, 220) if hover else (128, 34, 48, 200)
    bottom_edge = (54, 14, 22, 230)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=5, outline=outer, width=1)
    d.rounded_rectangle([1, 1, w - 2, h - 2], radius=4, outline=edge, width=1)
    d.line([(4, 2), (w - 5, 2)], fill=top_sheen)
    d.line([(4, h - 3), (w - 5, h - 3)], fill=bottom_edge)
    for x, y in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
        d.point((x, y), fill=(255, 238, 180, 220) if hover else (180, 135, 52, 180))
    return img


def vignette() -> Image.Image:
    size = 256
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    nx = (xx / (size - 1)) * 2.0 - 1.0
    ny = (yy / (size - 1)) * 2.0 - 1.0
    # Elliptical distance: 0 at center, 1 at edges, ~1.41 at corners.
    r = np.sqrt(nx * nx * 0.92 + ny * ny * 0.92)
    t = np.clip((r - 0.42) / 0.92, 0.0, 1.0)
    smooth = t * t * (3.0 - 2.0 * t)
    alpha = np.clip(smooth ** 1.35 * 255.0, 0, 255).astype(np.uint8)
    arr = np.zeros((size, size, 4), dtype=np.uint8)
    arr[:, :, 0] = 255
    arr[:, :, 1] = 255
    arr[:, :, 2] = 255
    arr[:, :, 3] = alpha
    return Image.fromarray(arr, "RGBA")


def halo() -> Image.Image:
    size = 64
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    c = (size - 1) / 2.0
    dist = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / c
    t = np.clip(1.0 - dist, 0.0, 1.0)
    alpha = np.clip((t ** 2.2) * 255.0, 0, 255).astype(np.uint8)
    arr = np.zeros((size, size, 4), dtype=np.uint8)
    arr[:, :, 0] = 255
    arr[:, :, 1] = 255
    arr[:, :, 2] = 255
    arr[:, :, 3] = alpha
    return Image.fromarray(arr, "RGBA")


def icon_gear() -> Image.Image:
    pattern = [
        "...####...",
        ".#.#..#.#.",
        ".########.",
        "###....###",
        "##..##..##",
        "##..##..##",
        "###....###",
        ".########.",
        ".#.#..#.#.",
        "...####...",
    ]
    img = Image.new("RGBA", (10, 10), (0, 0, 0, 0))
    px = img.load()
    for y in range(10):
        for x in range(10):
            if pattern[y][x] != "#":
                continue
            if (x, y) in ((4, 4), (5, 4), (4, 5), (5, 5)):
                px[x, y] = (74, 13, 24, 255)
            elif y <= 3:
                px[x, y] = GOLD_BRIGHT
            elif y <= 6:
                px[x, y] = GOLD
            else:
                px[x, y] = GOLD_DARK
    return img


def icon_shield() -> Image.Image:
    pattern = [
        ".#######.",
        "#########",
        "#########",
        "#########",
        ".#######.",
        ".#######.",
        "..#####..",
        "...###...",
        "....#....",
    ]
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    px = img.load()
    for y in range(9):
        for x in range(9):
            if pattern[y][x] != "#":
                continue
            edge = (
                x == 0 or x == 8 or y == 0 or y == 8
                or pattern[y - 1][x] != "#"
                or pattern[y + 1][x] != "#"
                or pattern[y][x - 1] != "#"
                or pattern[y][x + 1] != "#"
            )
            if edge:
                px[x, y] = (205, 168, 72, 255) if y <= 4 else (142, 108, 42, 255)
            elif x <= 3 and y <= 4:
                px[x, y] = (178, 244, 255, 255)
            elif y <= 4:
                px[x, y] = (116, 220, 248, 255)
            else:
                px[x, y] = (74, 174, 214, 255)
    return img


def icon_check() -> Image.Image:
    """Chunky 9x9 Minecraft-style pixel checkmark with crisp dark pixel outline."""
    body = [
        ".........",
        ".........",
        ".......W.",
        "......WL.",
        ".W...WL..",
        ".LW.WL...",
        "..LWL....",
        "...L.....",
        ".........",
    ]
    pal = {
        "W": (255, 255, 255, 255),
        "L": (222, 218, 224, 255),
        "o": (26, 5, 9, 255),
    }
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    px = img.load()
    for y in range(9):
        for x in range(9):
            ch = body[y][x]
            if ch != ".":
                px[x, y] = pal[ch]
                continue
            if any(
                0 <= x + dx < 9 and 0 <= y + dy < 9 and body[y + dy][x + dx] != "."
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
            ):
                px[x, y] = pal["o"]
    return img


def badge() -> Image.Image:
    w = h = 16
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    body = vertical_gradient(w, h, [(0.0, (92, 16, 28)), (1.0, (42, 10, 18))])
    paste_rounded(img, [2, 2, 13, 13], 3, body)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, 15, 15], radius=4, outline=(26, 6, 10, 255), width=1)
    d.rounded_rectangle([1, 1, 14, 14], radius=3, outline=(217, 164, 65, 255), width=1)
    d.line([(4, 2), (11, 2)], fill=(178, 53, 69, 255))
    d.point((3, 3), fill=(255, 240, 188, 255))
    return img


# ---------------------------------------------------------------------------
# 8 animated 9x9 pixel badges (4 frames stacked vertically -> 9x36)
# ---------------------------------------------------------------------------

def render_frames(frames: list[list[str]], palette: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    sheet = Image.new("RGBA", (9, 9 * len(frames)), (0, 0, 0, 0))
    px = sheet.load()
    for fi, rows in enumerate(frames):
        y0 = fi * 9
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in palette:
                    px[x, y0 + y] = palette[ch]
    return sheet


def badge_tier_20() -> Image.Image:
    pal = {
        "o": (46, 22, 10, 255),
        "d": (144, 78, 34, 255),
        "b": (214, 132, 64, 255),
        "l": (248, 186, 114, 255),
        "w": (255, 242, 206, 255),
        "s": (255, 214, 138, 200),
    }
    frames = [
        [
            "...o.....",
            "..olo....",
            ".olwlo.s.",
            "olwwblo..",
            "olwbbdo..",
            ".olbdo...",
            ".s.odo...",
            "....o....",
            ".........",
        ],
        [
            "....o....",
            "...olo...",
            "..olwlo..",
            ".olwwblo.",
            "olwwbbdo.",
            ".olbbdo..",
            "..obdo...",
            "...oo..s.",
            ".........",
        ],
        [
            "....o..s.",
            "...owo...",
            "..olwlo..",
            ".owwwblo.",
            ".olwbbdo.",
            "..obddo..",
            ".s.odo...",
            "....o....",
            ".........",
        ],
        [
            ".s..o....",
            "...olo...",
            "..olblo..",
            ".olwwblo.",
            "olwbbddo.",
            ".olbbdo..",
            "..obdo.s.",
            "...oo....",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_tier_40() -> Image.Image:
    pal = {
        "o": (10, 44, 22, 255),
        "d": (18, 116, 56, 255),
        "g": (38, 196, 98, 255),
        "l": (118, 246, 154, 255),
        "w": (222, 255, 232, 255),
    }
    frames = [
        [
            "...ooo...",
            "..olwlo..",
            ".olwgggo.",
            ".olgggdo.",
            ".ogggddo.",
            ".oggdddo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            "...ooo...",
            "..ollgo..",
            ".olwgggo.",
            ".oglwgdo.",
            ".oggwddo.",
            ".oggdddo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            "...ooo...",
            "..olggo..",
            ".olggggo.",
            ".ogglgdo.",
            ".ogglwdo.",
            ".oggdwdo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            "...ooo...",
            "..ollgo..",
            ".ollgggo.",
            ".oggggdo.",
            ".ogggddo.",
            ".oggdddo.",
            "..odldo..",
            "...ooo...",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_tier_60() -> Image.Image:
    pal = {
        "o": (38, 14, 62, 255),
        "d": (106, 46, 168, 255),
        "m": (168, 92, 242, 255),
        "l": (218, 162, 255, 255),
        "w": (250, 236, 255, 255),
        "s": (235, 198, 255, 210),
    }
    frames = [
        [
            "....o..s.",
            "...olo...",
            ".o.owmo..",
            "oloommdo.",
            "olmmmdo..",
            ".ommmddo.",
            ".odmdddo.",
            "..ooooo..",
            ".........",
        ],
        [
            "....o....",
            "...owo...",
            ".o.olmo..",
            "owoommdo.",
            "olmmmdo.s",
            ".ommmddo.",
            ".odmdddo.",
            "..ooooo..",
            ".........",
        ],
        [
            ".s..o....",
            "...olo...",
            ".o.olmo..",
            "oloomwdo.",
            "olmmmdo..",
            ".ommlddo.",
            ".odmdddo.",
            "..ooooo..",
            ".........",
        ],
        [
            "....o....",
            "...olo.s.",
            ".o.owmo..",
            "oloommdo.",
            "olwmmdo..",
            ".ommmddo.",
            "s.dmdddo.",
            "..ooooo..",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_tier_80() -> Image.Image:
    pal = {
        "o": (62, 14, 8, 255),
        "r": (196, 48, 18, 255),
        "f": (246, 122, 28, 255),
        "y": (255, 206, 64, 255),
        "w": (255, 246, 186, 255),
        "s": (255, 186, 64, 215),
    }
    frames = [
        [
            "....o....",
            "...ofo.s.",
            "..ofyo...",
            ".orfyfo..",
            ".ofwyfo..",
            ".ofwyfro.",
            "..rfyro..",
            "...ooo...",
            ".........",
        ],
        [
            "...o..s..",
            "...ofo...",
            "..oryfo..",
            ".ofwyfo..",
            ".ofywyfo.",
            ".orfyfro.",
            "..rfyro..",
            "...ooo...",
            ".........",
        ],
        [
            ".....o...",
            ".s..ofo..",
            "..ofyfo..",
            ".orfwyfo.",
            ".ofwyfro.",
            ".orfyfo..",
            "..rfyro..",
            "...ooo...",
            ".........",
        ],
        [
            "....o....",
            "...oyo...",
            "..ofyro..",
            ".ofwyfo.s",
            ".ofwyfro.",
            ".orfyro..",
            "..rffro..",
            "...ooo...",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_tier_100() -> Image.Image:
    pal = {
        "o": (44, 22, 8, 255),
        "d": (152, 108, 32, 255),
        "g": (224, 170, 62, 255),
        "l": (255, 222, 126, 255),
        "w": (255, 248, 214, 255),
        "r": (224, 48, 72, 255),
        "e": (58, 224, 134, 255),
        "v": (108, 20, 38, 255),
        "s": (255, 244, 196, 220),
    }
    frames = [
        [
            "....s....",
            "o...o...o",
            "ow.olo.go",
            "olgwlggdo",
            "olgrggedo",
            "ogvvrvgdo",
            ".odddddo.",
            "..ooooo..",
            ".........",
        ],
        [
            ".........",
            "o...o...o",
            "ol.owo.go",
            "olggwggdo",
            "oggreggdo",
            "ogvvrvgdo",
            ".odddddo.",
            "..ooooo..",
            ".........",
        ],
        [
            ".......s.",
            "o...o...o",
            "og.olo.wo",
            "oggglggwo",
            "oggrggedo",
            "ogvvrvgdo",
            ".odddddo.",
            "..ooooo..",
            ".........",
        ],
        [
            ".s.......",
            "o...o...o",
            "ol.olo.lo",
            "olgggggdo",
            "oggrggedo",
            "ogvvrvgdo",
            ".odddddo.",
            "..ooooo..",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_heartkeeper() -> Image.Image:
    pal = {
        "o": (56, 12, 24, 255),
        "d": (146, 28, 56, 255),
        "h": (228, 66, 108, 255),
        "p": (255, 166, 196, 255),
        "w": (255, 242, 208, 255),
        "g": (236, 192, 98, 255),
    }
    frames = [
        [
            "w.......w",
            "wg.o.o.gw",
            ".gohohog.",
            "..ophho..",
            "..ohddo..",
            "...odo...",
            "....o....",
            ".........",
            ".........",
        ],
        [
            ".........",
            "wg.o.o.gw",
            "wgohohogw",
            ".gophhog.",
            "..ohddo..",
            "...odo...",
            "....o....",
            ".........",
            ".........",
        ],
        [
            ".........",
            "...o.o...",
            "wg.hoh.gw",
            "wgophhogw",
            ".gohddog.",
            "...odo...",
            "....o....",
            ".........",
            ".........",
        ],
        [
            ".........",
            "wg.o.o.gw",
            "wgohohogw",
            ".gophhog.",
            "..ohddo..",
            "...odo...",
            "....o....",
            ".........",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_dragon_slayer() -> Image.Image:
    pal = {
        "o": (16, 10, 22, 255),
        "d": (38, 24, 52, 255),
        "m": (72, 42, 98, 255),
        "p": (182, 56, 226, 255),
        "e": (244, 118, 255, 255),
        "w": (255, 214, 255, 255),
    }
    frames = [
        [
            ".o.....o.",
            ".mo...om.",
            ".odooood.",
            "odmdddmdo",
            "odpdddpdo",
            ".oddddmo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            ".o.....o.",
            ".mo...om.",
            ".odooood.",
            "odmdddmdo",
            "odedddedo",
            ".oddddmo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            ".o.....o.",
            ".mo...om.",
            ".odooood.",
            "odmdddmdo",
            "odwedewdo",
            ".oddddmo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            ".o.....o.",
            ".mo...om.",
            ".odooood.",
            "odmdddmdo",
            "odedddedo",
            ".oddddmo.",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


def badge_cheated_death() -> Image.Image:
    pal = {
        "o": (48, 32, 8, 255),
        "d": (146, 106, 28, 255),
        "g": (228, 178, 64, 255),
        "l": (255, 232, 134, 255),
        "e": (54, 236, 116, 255),
        "w": (200, 255, 216, 255),
        "s": (255, 234, 128, 215),
    }
    frames = [
        [
            "..ooooo.s",
            ".olggldo.",
            "oogeggeoo",
            "olggggldo",
            ".oogggoo.",
            "..ogddo..",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
        [
            "..ooooo..",
            ".olggldo.",
            "oogwggeoo",
            "olggggldo",
            ".oogggoos",
            "..ogddo..",
            ".s.dddo..",
            "...ooo...",
            ".........",
        ],
        [
            "s.ooooo..",
            ".olggldo.",
            "oogeggwoo",
            "olggggldo",
            ".oogggoo.",
            "..ogddo..",
            "..odddo.s",
            "...ooo...",
            ".........",
        ],
        [
            "..ooooo..",
            ".olggldos",
            "oogwgwwoo",
            "olggggldo",
            "s.ogggoo.",
            "..ogddo..",
            "..odddo..",
            "...ooo...",
            ".........",
        ],
    ]
    return render_frames(frames, pal)


# ---------------------------------------------------------------------------
# 3D overhead badge 128x128 entity diffuse & emissive atlases (4x4 grid of 32x32 tiles)
# + 32x32 radial billboard bloom sprite (badge_glow.png)
# Palettes extracted from Complementary Shaders - Reimagined Nano Banana reference.
# ---------------------------------------------------------------------------

ColorRamp = tuple[
    tuple[int, int, int],
    tuple[int, int, int],
    tuple[int, int, int],
    tuple[int, int, int],
    tuple[int, int, int],
]


def _sample_ramp(ramp: ColorRamp, t: float, steps: int = 8) -> tuple[int, int, int]:
    """Sample a 5-stop hue-shifted palette with crisp pixel-art quantization."""
    clamped = max(0.0, min(1.0, t))
    if steps > 1:
        clamped = round(clamped * (steps - 1)) / (steps - 1)
    pos = clamped * (len(ramp) - 1)
    idx = min(len(ramp) - 2, int(pos))
    frac = pos - idx
    c0, c1 = ramp[idx], ramp[idx + 1]
    return (
        int(round(c0[0] + (c1[0] - c0[0]) * frac)),
        int(round(c0[1] + (c1[1] - c0[1]) * frac)),
        int(round(c0[2] + (c1[2] - c0[2]) * frac)),
    )


def _voxel_tile(
    ramp: ColorRamp,
    pattern: str = "metal",
    seed: int = 0,
    alpha_range: tuple[int, int] = (255, 255),
) -> Image.Image:
    """Author a 32x32 hue-shifted Minecraft-style beveled material swatch.

    Uses crisp 8x8 repeating pixel-art motifs plus a gentle vertical light gradient
    across the active ModelPart UV footprint (y=0..15) so every cube face catches
    warm top-left bevel highlights and rich hue-shifted bottom-right shadows.
    """
    size = 32
    arr = np.zeros((size, size, 4), dtype=np.uint8)
    a_lo, a_hi = alpha_range

    for y in range(size):
        # Active UV strip bias: upper faces/edges (y=0..3) brighter, lower sides (y=10..15) deeper.
        uy = y % 16
        uv_bias = 0.11 - 0.18 * (uy / 15.0)
        for x in range(size):
            lx, ly = x % 8, y % 8
            cell_x, cell_y = x // 8, y // 8
            # Subtle deterministic per-8x8 cell variation (zero diagonal XOR striping).
            cell_shift = (((cell_x * 3 + cell_y * 5 + seed) % 3) - 1) * 0.03

            top_left = (lx == 0 or ly == 0) and not (lx == 7 or ly == 7)
            bot_right = (lx == 7 or ly == 7) and not (lx == 0 or ly == 0)
            tl_corner = (lx == 0 and ly == 0)
            br_corner = (lx == 7 and ly == 7)

            if pattern == "crystal":
                # Faceted gem cut: bright top-left planes, crisp specular, deep hue-shifted lower facets.
                diag = (lx + ly) / 14.0  # 0 at top-left, 1 at bottom-right
                center_d = (abs(lx - 3.0) + abs(ly - 3.0)) / 7.0
                v = 0.68 - 0.42 * diag + (0.14 if center_d < 0.30 else 0.0)
                if (lx, ly) in ((1, 1), (2, 1), (1, 2)):
                    v = 0.96
                elif top_left:
                    v = max(v, 0.84)
                elif bot_right:
                    v = min(v, 0.20)
                if br_corner:
                    v = 0.04
            elif pattern == "velvet_gem":
                # Sculpted crimson ruby / rose heart cushion bevel with rich deep shadow edge.
                dx = (lx - 3.2) / 3.8
                dy = (ly - 3.2) / 3.8
                dist = math.sqrt(dx * dx + dy * dy)
                v = 0.68 - 0.26 * dist - 0.16 * ((lx + ly) / 14.0)
                if (lx, ly) in ((1, 1), (2, 1), (1, 2)):
                    v = 0.98
                elif top_left:
                    v = max(v, 0.78)
                elif bot_right:
                    v = min(v, 0.16)
                if br_corner:
                    v = 0.02
            elif pattern == "fire":
                # Layered molten flame clusters rising cleanly toward upper edges.
                tongue = math.sin((x + seed * 1.7) * 0.75) * 0.12 + math.cos((y - seed) * 0.65) * 0.08
                v = 0.66 - 0.34 * (ly / 7.0) + tongue
                if top_left:
                    v += 0.18
                elif bot_right:
                    v -= 0.22
                if (lx in (2, 3, 4) and ly in (1, 2, 3)) or tl_corner:
                    v += 0.18
            elif pattern == "scales":
                # Fine 4x4 staggered End-dragon obsidian scales (avoids harsh cross-lines on small skull faces).
                sx, sy = x % 4, y % 4
                row_grp = y // 4
                seam_x = 3 if (row_grp % 2 == 0) else 1
                is_seam = (sy == 3) or (sx == seam_x)
                is_rim = (sy == 0) or (sx == (seam_x + 1) % 4)
                if is_seam:
                    v = 0.16
                elif is_rim:
                    v = 0.72 if sy == 0 else 0.56
                else:
                    v = 0.38 + 0.14 * (1.0 - (sx + sy) / 6.0)
            elif pattern == "solid_glow":
                # Radiant centered energy core with smooth pixel-art rings and gentle bevel.
                dist = math.sqrt(((lx - 3.5) / 3.8) ** 2 + ((ly - 3.5) / 3.8) ** 2)
                v = 0.96 - 0.68 * min(1.0, dist)
                if top_left:
                    v += 0.14
                elif bot_right:
                    v -= 0.14
            elif pattern == "white_accent":
                # Crisp white-ice beveled plate for tinted halo/sparkles/runes.
                sheen = 0.14 if (lx + ly) in (3, 4, 5) else 0.0
                v = 0.64 - 0.22 * ((lx + ly) / 14.0) + sheen
                if tl_corner or (lx, ly) in ((1, 0), (0, 1), (1, 1)):
                    v = 1.0
                elif top_left:
                    v = 0.92
                elif bot_right:
                    v = 0.16
                if br_corner:
                    v = 0.04
            else:  # "metal" (bronze, royal gold, bright gold, dragon slate)
                # Brushed Minecraft metallic bevel with warm diagonal luster and clean soft bottom bevel.
                sheen = 0.16 if (lx + ly) in (4, 5) else (0.08 if (lx + ly) in (3, 6) else 0.0)
                v = 0.58 - 0.16 * ((lx + ly) / 14.0) + sheen
                if tl_corner or (lx, ly) in ((1, 0), (0, 1), (1, 1)):
                    v = 0.96
                elif top_left:
                    v = max(v, 0.84)
                elif bot_right:
                    v = min(v, 0.26)
                if br_corner:
                    v = 0.12

            v_final = max(0.0, min(1.0, v + uv_bias + cell_shift))
            arr[y, x, :3] = _sample_ramp(ramp, v_final, steps=8)
            arr[y, x, 3] = int(round(a_lo + (a_hi - a_lo) * v_final))
    return Image.fromarray(arr, "RGBA")


def badge_glow() -> Image.Image:
    """32x32 soft radial billboard bloom sprite for MC 26.3 RenderTypes.eyes (TRANSLUCENT).

    Pure white RGB with smooth radial alpha falloff (255 at center -> 0 at border)
    so tinting with Palette.primaryArgb creates a clean Complementary-style aura
    with zero black square edges and zero bright-sky blowout.
    """
    size = 32
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    c = (size - 1) / 2.0
    # Radius 14.5 ensures the entire 1px outer border (dist >= 15.5) is exact alpha 0.
    # Smooth quadratic dome (1 - r^2)^2.4 avoids a sharp central pinch and gives silky bloom.
    dist = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / 14.5
    t = np.clip(1.0 - dist * dist, 0.0, 1.0)
    alpha = np.clip(np.round((t ** 2.4) * 255.0), 0, 255).astype(np.uint8)
    arr = np.zeros((size, size, 4), dtype=np.uint8)
    visible = alpha > 0
    arr[visible, 0] = 255
    arr[visible, 1] = 255
    arr[visible, 2] = 255
    arr[:, :, 3] = alpha
    return Image.fromarray(arr, "RGBA")


def badges_3d_atlases() -> tuple[Image.Image, Image.Image]:
    """Build aligned 128x128 diffuse & emissive 3D badge atlases (4x4 grid of 32x32 tiles)."""
    diffuse = Image.new("RGBA", (128, 128), (0, 0, 0, 255))
    # Unused emissive tiles stay fully transparent (MC 26.3 RenderTypes.eyes uses alpha blend).
    emissive = Image.new("RGBA", (128, 128), (0, 0, 0, 0))

    # 5-stop hue-shifted palettes extracted from Complementary Shaders - Reimagined reference:
    # (deep_shadow, shadow, base, light, highlight)
    R_BRONZE: ColorRamp = ((126, 58, 34), (168, 86, 54), (206, 118, 76), (232, 152, 104), (250, 198, 150))
    R_STAR_CORE: ColorRamp = ((212, 147, 62), (233, 174, 90), (250, 225, 156), (252, 238, 184), (255, 250, 224))
    R_EMERALD: ColorRamp = ((12, 102, 88), (24, 152, 112), (48, 212, 116), (110, 238, 150), (194, 254, 210))
    R_EMERALD_GLEAM: ColorRamp = ((18, 148, 92), (34, 206, 118), (64, 238, 144), (124, 250, 182), (204, 255, 224))

    R_AMETHYST: ColorRamp = ((66, 38, 124), (96, 64, 154), (134, 93, 192), (180, 128, 224), (232, 196, 255))
    R_AMETHYST_TIP: ColorRamp = ((102, 52, 188), (164, 86, 238), (220, 130, 252), (250, 176, 254), (255, 230, 255))
    R_BLAZE_FIRE: ColorRamp = ((138, 14, 18), (178, 34, 22), (222, 84, 20), (246, 146, 32), (255, 214, 86))
    R_BLAZE_CORE: ColorRamp = ((226, 134, 34), (248, 186, 66), (254, 236, 132), (254, 248, 178), (255, 253, 228))

    R_GOLD: ColorRamp = ((156, 82, 16), (208, 128, 24), (234, 174, 46), (248, 214, 96), (255, 244, 186))
    R_GOLD_BRIGHT: ColorRamp = ((212, 138, 26), (246, 188, 52), (253, 220, 88), (254, 240, 152), (255, 252, 222))
    R_RUBY: ColorRamp = ((92, 6, 44), (144, 10, 48), (184, 20, 54), (226, 46, 68), (252, 118, 126))
    R_HEART: ColorRamp = ((136, 22, 68), (184, 36, 76), (218, 58, 86), (240, 92, 112), (255, 164, 172))

    R_DRAGON_DARK: ColorRamp = ((22, 16, 28), (36, 28, 46), (52, 46, 72), (74, 66, 100), (102, 92, 134))
    R_DRAGON_SLATE: ColorRamp = ((66, 48, 80), (92, 72, 106), (112, 92, 128), (138, 118, 154), (170, 152, 186))
    R_DRAGON_EYE: ColorRamp = ((94, 12, 138), (156, 20, 204), (216, 38, 242), (246, 108, 255), (255, 204, 255))
    R_WHITE: ColorRamp = ((200, 228, 232), (220, 240, 242), (236, 248, 248), (248, 253, 253), (255, 255, 255))

    # Emissive alpha tiers for MC 26.3 RenderTypes.eyes (TRANSLUCENT):
    # - Primary cores/gems/eyes: 85-100% alpha (218..255)
    # - Secondary accents/trim: 40-55% alpha (102..146) so sunlit shading stays intact
    # - Single-pass white effect tile (3,3): ~92% alpha (224..246) for sky readability
    EM_PRIMARY = (218, 255)
    EM_SECONDARY = (102, 146)
    EM_FX = (224, 246)

    # (col, row): (diffuse_tile, emissive_tile_or_None)
    tiles: dict[tuple[int, int], tuple[Image.Image, Image.Image | None]] = {
        # Row 0: Bronze Spark (tier_20) & Emerald Gem (tier_40)
        (0, 0): (_voxel_tile(R_BRONZE, "metal", 11), None),
        (1, 0): (
            _voxel_tile(R_STAR_CORE, "solid_glow", 12),
            _voxel_tile(R_STAR_CORE, "solid_glow", 12, EM_PRIMARY),
        ),
        (2, 0): (_voxel_tile(R_EMERALD, "crystal", 21), None),
        (3, 0): (
            _voxel_tile(R_EMERALD_GLEAM, "crystal", 22),
            _voxel_tile(R_EMERALD_GLEAM, "solid_glow", 22, EM_PRIMARY),
        ),
        # Row 1: Amethyst Crystal (tier_60) & Blaze Flame (tier_80)
        (0, 1): (_voxel_tile(R_AMETHYST, "crystal", 31), None),
        (1, 1): (
            _voxel_tile(R_AMETHYST_TIP, "crystal", 32),
            _voxel_tile(R_AMETHYST_TIP, "solid_glow", 32, EM_PRIMARY),
        ),
        (2, 1): (
            _voxel_tile(R_BLAZE_FIRE, "fire", 41),
            _voxel_tile(R_BLAZE_FIRE, "fire", 41, EM_SECONDARY),
        ),
        (3, 1): (
            _voxel_tile(R_BLAZE_CORE, "fire", 42),
            _voxel_tile(R_BLAZE_CORE, "solid_glow", 42, EM_PRIMARY),
        ),
        # Row 2: Master Crown (tier_100) & Heartkeeper
        (0, 2): (_voxel_tile(R_GOLD, "metal", 51), None),
        (1, 2): (
            _voxel_tile(R_GOLD_BRIGHT, "metal", 52),
            _voxel_tile(R_GOLD_BRIGHT, "solid_glow", 52, EM_SECONDARY),
        ),
        (2, 2): (
            _voxel_tile(R_RUBY, "velvet_gem", 53),
            _voxel_tile(R_RUBY, "solid_glow", 53, EM_PRIMARY),
        ),
        (3, 2): (
            _voxel_tile(R_HEART, "velvet_gem", 61),
            _voxel_tile(R_HEART, "solid_glow", 61, EM_SECONDARY),
        ),
        # Row 3: Dragon Slayer & White Tinted Effect Tile
        (0, 3): (_voxel_tile(R_DRAGON_DARK, "scales", 71), None),
        (1, 3): (_voxel_tile(R_DRAGON_SLATE, "metal", 72), None),
        (2, 3): (
            _voxel_tile(R_DRAGON_EYE, "solid_glow", 73),
            _voxel_tile(R_DRAGON_EYE, "solid_glow", 73, EM_PRIMARY),
        ),
        (3, 3): (
            _voxel_tile(R_WHITE, "white_accent", 81),
            _voxel_tile(R_WHITE, "white_accent", 81, EM_FX),
        ),
    }

    for (col, row), (d_tile, e_tile) in tiles.items():
        diffuse.paste(d_tile, (col * 32, row * 32))
        if e_tile is not None:
            emissive.paste(e_tile, (col * 32, row * 32))

    return diffuse, emissive


# ---------------------------------------------------------------------------

def main() -> None:
    assets: dict[str, Image.Image] = {}
    for kind, name in (("full", "heart_full"), ("half", "heart_half"),
                       ("cracked", "heart_cracked"), ("gold", "heart_full_gold")):
        assets[f"{name}.png"] = small_heart(kind)
    for kind, name in (("full", "heart_big_full"), ("cracked", "heart_big_cracked"),
                       ("gold", "heart_big_gold")):
        assets[f"{name}.png"] = big_heart(kind)
    assets["panel.png"] = panel(False)
    assets["panel_highlight.png"] = panel(True)
    assets["button.png"] = button(False)
    assets["button_hover.png"] = button(True)
    assets["tab.png"] = button(False, 88, 20, tab=True, active=False)
    assets["tab_active.png"] = button(False, 88, 20, tab=True, active=True)
    assets["progress_frame.png"] = progress_frame()
    assets["progress_fill.png"] = progress_fill()
    assets["badge.png"] = badge()
    assets["hud_pill.png"] = hud_pill(False)
    assets["hud_pill_hover.png"] = hud_pill(True)
    assets["vignette.png"] = vignette()
    assets["halo.png"] = halo()
    assets["icon_gear.png"] = icon_gear()
    assets["icon_shield.png"] = icon_shield()
    assets["icon_check.png"] = icon_check()
    assets["badge_tier_20.png"] = badge_tier_20()
    assets["badge_tier_40.png"] = badge_tier_40()
    assets["badge_tier_60.png"] = badge_tier_60()
    assets["badge_tier_80.png"] = badge_tier_80()
    assets["badge_tier_100.png"] = badge_tier_100()
    assets["badge_heartkeeper.png"] = badge_heartkeeper()
    assets["badge_dragon_slayer.png"] = badge_dragon_slayer()
    assets["badge_cheated_death.png"] = badge_cheated_death()

    for name, image in assets.items():
        image.save(OUT / name)

    badges_3d, badges_3d_emissive = badges_3d_atlases()
    glow_sprite = badge_glow()
    badges_3d.save(ENTITY_OUT / "badges_3d.png")
    badges_3d_emissive.save(ENTITY_OUT / "badges_3d_emissive.png")
    glow_sprite.save(ENTITY_OUT / "badge_glow.png")
    assets["entity/badges_3d.png"] = badges_3d
    assets["entity/badges_3d_emissive.png"] = badges_3d_emissive
    assets["entity/badge_glow.png"] = glow_sprite

    names = list(assets)
    cols = 4
    rows = (len(names) + cols - 1) // cols
    cell_w, cell_h = 220, 120
    sheet = Image.new("RGBA", (cell_w * cols, cell_h * rows), (18, 12, 16, 255))
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        col, row = i % cols, i // cols
        image = assets[name]
        if image.width > cell_w - 16 or image.height > cell_h - 26:
            fit = min((cell_w - 16) / image.width, (cell_h - 26) / image.height)
            big = image.resize((max(1, int(image.width * fit)), max(1, int(image.height * fit))), Image.BILINEAR)
        else:
            scale = max(1, min(8, (cell_w - 16) // max(1, image.width),
                               (cell_h - 26) // max(1, image.height)))
            big = image.resize((image.width * scale, image.height * scale), Image.NEAREST)
        x = col * cell_w + (cell_w - big.width) // 2
        y = row * cell_h + 16 + (cell_h - 16 - big.height) // 2
        sheet.alpha_composite(big, (x, y))
        draw.text((col * cell_w + 4, row * cell_h + 3), name, fill=(220, 210, 214, 255))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    print(f"wrote {len(assets)} textures to {OUT}")
    print(f"preview: {PREVIEW}")


if __name__ == "__main__":
    main()
