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
# ---------------------------------------------------------------------------

def _voxel_tile(
    base: tuple[int, int, int],
    dark: tuple[int, int, int],
    light: tuple[int, int, int],
    highlight: tuple[int, int, int],
    pattern: str = "metal",
    seed: int = 0,
) -> Image.Image:
    """Author a 32x32 Minecraft-style pixel-art material swatch with soft organic grain."""
    size = 32
    arr = np.zeros((size, size, 4), dtype=np.uint8)

    def mix(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
        return (
            int(a[0] + (b[0] - a[0]) * t),
            int(a[1] + (b[1] - a[1]) * t),
            int(a[2] + (b[2] - a[2]) * t),
        )

    mid_dark = mix(base, dark, 0.45)
    mid_light = mix(base, light, 0.45)

    for y in range(size):
        for x in range(size):
            h = ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFF
            h2 = (((x + 7) * 2654435761) ^ ((y + 13) * 2246822519) ^ (seed * 3266489917)) & 0xFF
            if pattern == "crystal":
                # Subtle faceted diamond blocks (no harsh stripes).
                fx, fy = x % 8, y % 8
                if (fx + fy) <= 2 and h > 95:
                    col = highlight if (fx + fy) == 0 else light
                elif (fx + fy) >= 12:
                    col = dark if h < 120 else mid_dark
                elif h > 195:
                    col = mid_light
                elif h < 45:
                    col = mid_dark
                else:
                    col = base
            elif pattern == "fire":
                # Molten vertical embers & warm flickering pixel noise.
                if h > 215 or (h2 > 220 and y % 4 < 2):
                    col = highlight
                elif h > 145:
                    col = light
                elif h < 52:
                    col = dark
                elif h < 105:
                    col = mid_dark
                else:
                    col = base
            elif pattern == "scales":
                # Subtle Ender Dragon obsidian tile scales.
                edge = (x % 4 == 0 and y % 2 == 0) or (y % 4 == 0 and x % 2 == 0)
                if edge:
                    col = mid_dark if h > 90 else dark
                elif h > 225:
                    col = light
                elif h > 180:
                    col = mid_light
                elif h < 38:
                    col = dark
                else:
                    col = base
            elif pattern == "solid_glow":
                # Smooth luminous core with subtle pixel shimmer.
                if h > 222:
                    col = highlight
                elif h > 160:
                    col = light
                elif h < 32:
                    col = mid_dark
                else:
                    col = base
            else:  # metal / glossy velvet
                # Clean Minecraft gold/metal mottled pixel grain.
                if h > 234:
                    col = highlight
                elif h > 175:
                    col = light if h2 > 140 else mid_light
                elif h < 32:
                    col = dark if h2 < 90 else mid_dark
                elif h < 85:
                    col = mid_dark
                else:
                    col = base
            arr[y, x, :3] = col
            arr[y, x, 3] = 255
    return Image.fromarray(arr, "RGBA")


def badges_3d_atlases() -> tuple[Image.Image, Image.Image]:
    """Build aligned 128x128 diffuse & emissive 3D badge atlases (4x4 grid of 32x32 tiles)."""
    diffuse = Image.new("RGBA", (128, 128), (0, 0, 0, 255))
    emissive = Image.new("RGBA", (128, 128), (0, 0, 0, 255))

    # (col, row): (diffuse_tile, emissive_tile_or_None)
    tiles: dict[tuple[int, int], tuple[Image.Image, Image.Image | None]] = {
        # Row 0: Bronze Spark (tier_20) & Emerald Gem (tier_40)
        (0, 0): (
            _voxel_tile((208, 132, 58), (128, 68, 26), (242, 178, 96), (255, 224, 152), "metal", 11),
            None,
        ),
        (1, 0): (
            _voxel_tile((255, 232, 156), (232, 178, 86), (255, 246, 204), (255, 255, 236), "solid_glow", 12),
            _voxel_tile((235, 195, 108), (185, 135, 58), (255, 226, 152), (255, 248, 204), "solid_glow", 12),
        ),
        (2, 0): (
            _voxel_tile((32, 186, 88), (14, 104, 48), (82, 226, 128), (156, 250, 184), "crystal", 21),
            None,
        ),
        (3, 0): (
            _voxel_tile((98, 244, 146), (40, 204, 100), (168, 255, 196), (232, 255, 238), "crystal", 22),
            _voxel_tile((72, 232, 124), (32, 172, 82), (144, 255, 178), (214, 255, 224), "solid_glow", 22),
        ),
        # Row 1: Amethyst Crystal (tier_60) & Blaze Flame (tier_80)
        (0, 1): (
            _voxel_tile((150, 78, 224), (78, 32, 134), (192, 128, 248), (228, 184, 255), "crystal", 31),
            None,
        ),
        (1, 1): (
            _voxel_tile((208, 148, 255), (154, 92, 226), (234, 198, 255), (252, 238, 255), "crystal", 32),
            _voxel_tile((178, 112, 245), (118, 62, 188), (216, 168, 255), (245, 222, 255), "solid_glow", 32),
        ),
        (2, 1): (
            _voxel_tile((238, 106, 24), (176, 40, 14), (255, 166, 44), (255, 218, 86), "fire", 41),
            _voxel_tile((226, 92, 18), (158, 34, 10), (255, 152, 36), (255, 204, 72), "fire", 41),
        ),
        (3, 1): (
            _voxel_tile((255, 206, 68), (228, 144, 30), (255, 238, 132), (255, 252, 208), "fire", 42),
            _voxel_tile((255, 196, 56), (216, 132, 22), (255, 232, 120), (255, 250, 198), "solid_glow", 42),
        ),
        # Row 2: Master Crown (tier_100) & Heartkeeper
        (0, 2): (
            _voxel_tile((226, 174, 58), (148, 104, 28), (252, 214, 104), (255, 242, 172), "metal", 51),
            None,
        ),
        (1, 2): (
            _voxel_tile((255, 222, 114), (206, 152, 48), (255, 242, 174), (255, 252, 220), "solid_glow", 52),
            _voxel_tile((244, 204, 96), (186, 138, 44), (255, 232, 152), (255, 248, 206), "solid_glow", 52),
        ),
        (2, 2): (
            _voxel_tile((168, 26, 48), (92, 14, 28), (224, 52, 76), (255, 124, 142), "crystal", 53),
            _voxel_tile((220, 36, 62), (148, 18, 36), (255, 76, 102), (255, 156, 170), "solid_glow", 53),
        ),
        (3, 2): (
            _voxel_tile((226, 68, 106), (146, 28, 56), (252, 126, 158), (255, 192, 212), "metal", 61),
            _voxel_tile((196, 54, 88), (126, 22, 48), (242, 112, 146), (255, 178, 202), "solid_glow", 61),
        ),
        # Row 3: Dragon Slayer & White Tinted Effect Tile
        (0, 3): (
            _voxel_tile((36, 26, 48), (18, 12, 26), (56, 40, 74), (82, 56, 108), "scales", 71),
            None,
        ),
        (1, 3): (
            _voxel_tile((74, 62, 88), (44, 34, 56), (108, 94, 124), (146, 128, 166), "metal", 72),
            None,
        ),
        (2, 3): (
            _voxel_tile((224, 72, 255), (156, 36, 212), (248, 142, 255), (255, 220, 255), "solid_glow", 73),
            _voxel_tile((232, 78, 255), (172, 42, 226), (252, 154, 255), (255, 232, 255), "solid_glow", 73),
        ),
        (3, 3): (
            _voxel_tile((244, 244, 244), (214, 214, 214), (252, 252, 252), (255, 255, 255), "solid_glow", 81),
            _voxel_tile((244, 244, 244), (214, 214, 214), (252, 252, 252), (255, 255, 255), "solid_glow", 81),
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
    badges_3d.save(ENTITY_OUT / "badges_3d.png")
    badges_3d_emissive.save(ENTITY_OUT / "badges_3d_emissive.png")
    assets["entity/badges_3d.png"] = badges_3d
    assets["entity/badges_3d_emissive.png"] = badges_3d_emissive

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
