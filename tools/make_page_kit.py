#!/usr/bin/env python3
"""Generate Nine Lives' Yami x Xp Orb Trails pixel-art page design kit for Modrinth & GitHub.

Whole-pixel aesthetic: dark obsidian-graphite surfaces with micro dot-matrix,
Yami stepped notched corners, Bayer 4x4 dither bars, chunky beveled pixel headings
with real Nine Lives sprites, clickable pixel nav buttons, dividers, and a 2x4
Yami-style feature grid card (EN + RU) in Nine Lives' burgundy-crimson + warm gold palette.
"""
from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
GUI_DIR = ROOT / "src" / "client" / "resources" / "assets" / "ninelives" / "textures" / "gui"
OUT_DIR = ROOT / "docs" / "images" / "ui"

# Nine Lives x Yami Burgundy-Gold Whole-Pixel Palette
C_BG_DEEP = (15, 10, 13, 255)        # deep obsidian-plum canvas
C_BG_DOT = (25, 16, 21, 255)         # subtle Yami dot-matrix pixel
C_CHROME = (23, 14, 19, 255)         # Yami titlebar fill
C_CARD = (20, 13, 17, 255)           # card interior
C_CARD_HI = (30, 18, 24, 255)        # button / card highlight fill
C_BORDER_OUT = (86, 48, 63, 255)     # muted burgundy-slate border
C_BORDER_DIM = (54, 31, 41, 255)     # subtle divider/inner border
C_BORDER_GOLD = (168, 122, 56, 255)  # antique gold trim
C_CRIMSON = (208, 56, 82, 255)       # Nine Lives heart crimson
C_CRIMSON_DARK = (106, 24, 42, 255)  # deep crimson drop shadow
C_CRIMSON_GLOW = (236, 92, 114, 255) # bright ruby highlight
C_GOLD_BRIGHT = (255, 240, 190, 255) # warm ivory-gold top bevel
C_GOLD = (240, 192, 96, 255)         # Nine Lives signature gold
C_GOLD_DEEP = (182, 118, 40, 255)    # lower warm amber
C_GOLD_SHADOW = (88, 34, 26, 255)    # warm burgundy-brown shadow
C_TEXT_HI = (244, 234, 238, 255)     # crisp cream white
C_TEXT_BODY = (188, 170, 178, 255)   # readable silver-rose
C_TEXT_MUTED = (132, 112, 122, 255)  # muted metadata text

BAYER4 = (
    (0, 8, 2, 10),
    (12, 4, 14, 6),
    (3, 11, 1, 9),
    (15, 7, 13, 5),
)

# Clean 5x7 uppercase Latin + Cyrillic + digits + punctuation pixel bitmap font
FONT_5X7: dict[str, list[str]] = {
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "D": ["11110", "10001", "10001", "10001", "10001", "10001", "11110"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "F": ["11111", "10000", "10000", "11110", "10000", "10000", "10000"],
    "G": ["01110", "10001", "10000", "10111", "10001", "10001", "01110"],
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "I": ["11111", "00100", "00100", "00100", "00100", "00100", "11111"],
    "J": ["00111", "00010", "00010", "00010", "00010", "10010", "01100"],
    "K": ["10001", "10010", "10100", "11000", "10100", "10010", "10001"],
    "L": ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    "M": ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    "N": ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "P": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "Q": ["01110", "10001", "10001", "10001", "10101", "10010", "01101"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "U": ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    "V": ["10001", "10001", "10001", "10001", "10001", "01010", "00100"],
    "W": ["10001", "10001", "10001", "10101", "10101", "10101", "01010"],
    "X": ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    "Y": ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
    "Z": ["11111", "00001", "00010", "00100", "01000", "10000", "11111"],
    # Cyrillic uppercase
    "А": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "Б": ["11111", "10000", "10000", "11110", "10001", "10001", "11110"],
    "В": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "Г": ["11111", "10000", "10000", "10000", "10000", "10000", "10000"],
    "Д": ["00110", "01010", "01010", "01010", "01010", "11111", "10001"],
    "Е": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "Ё": ["01010", "11111", "10000", "11110", "10000", "10000", "11111"],
    "Ж": ["10101", "10101", "01110", "00100", "01110", "10101", "10101"],
    "З": ["01110", "10001", "00001", "00110", "00001", "10001", "01110"],
    "И": ["10001", "10001", "10011", "10101", "11001", "10001", "10001"],
    "Й": ["01010", "10001", "10011", "10101", "11001", "10001", "10001"],
    "К": ["10001", "10010", "10100", "11000", "10100", "10010", "10001"],
    "Л": ["00111", "01001", "01001", "01001", "01001", "10001", "10001"],
    "М": ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    "Н": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "О": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "П": ["11111", "10001", "10001", "10001", "10001", "10001", "10001"],
    "Р": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "С": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "Т": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "У": ["10001", "10001", "10001", "01111", "00001", "10001", "01110"],
    "Ф": ["00100", "01110", "10101", "10101", "01110", "00100", "00100"],
    "Х": ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    "Ц": ["10010", "10010", "10010", "10010", "10010", "11111", "00001"],
    "Ч": ["10001", "10001", "10001", "01111", "00001", "00001", "00001"],
    "Ш": ["10101", "10101", "10101", "10101", "10101", "10101", "11111"],
    "Щ": ["10101", "10101", "10101", "10101", "10101", "11111", "00001"],
    "Ъ": ["11000", "01000", "01000", "01110", "01001", "01001", "01110"],
    "Ы": ["10001", "10001", "10001", "11101", "10101", "10101", "11101"],
    "Ь": ["10000", "10000", "10000", "11110", "10001", "10001", "11110"],
    "Э": ["01110", "10001", "00001", "00111", "00001", "10001", "01110"],
    "Ю": ["10010", "10101", "10101", "11101", "10101", "10101", "10010"],
    "Я": ["01111", "10001", "10001", "01111", "00101", "01001", "10001"],
    # Digits & punctuation
    "0": ["01110", "10011", "10101", "10101", "10101", "11001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["01110", "10000", "10000", "11110", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00010", "01100"],
    ".": ["00000", "00000", "00000", "00000", "00000", "00100", "00100"],
    ",": ["00000", "00000", "00000", "00000", "00100", "00100", "01000"],
    ":": ["00000", "00100", "00100", "00000", "00100", "00100", "00000"],
    ";": ["00000", "00100", "00100", "00000", "00100", "00100", "01000"],
    "-": ["00000", "00000", "00000", "11111", "00000", "00000", "00000"],
    "+": ["00000", "00100", "00100", "11111", "00100", "00100", "00000"],
    "%": ["11001", "11010", "00010", "00100", "01000", "01011", "10011"],
    "&": ["01100", "10010", "10100", "01000", "10101", "10010", "01101"],
    "/": ["00001", "00010", "00010", "00100", "01000", "01000", "10000"],
    "!": ["00100", "00100", "00100", "00100", "00100", "00000", "00100"],
    "(": ["00010", "00100", "01000", "01000", "01000", "00100", "00010"],
    ")": ["01000", "00100", "00010", "00010", "00010", "00100", "01000"],
    "·": ["00000", "00000", "00000", "00100", "00000", "00000", "00000"],
    ">": ["01000", "00100", "00010", "00001", "00010", "00100", "01000"],
    " ": ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
}

# Compact 4x5 pixel font for clean Yami-style card body lines (supports Latin & Cyrillic!)
FONT_BODY_WIDTH = 5  # Uses FONT_5X7 at scale=1 for razor-sharp readability at 2x upscale!


def measure_text(text: str, scale: int = 1, gap: int = 1) -> int:
    if not text:
        return 0
    w = 0
    for i, ch in enumerate(text.upper()):
        cw = 3 if ch in (" ", ".", ",", ":", ";", "!", "·") else 5
        w += cw * scale
        if i + 1 < len(text):
            w += gap * scale
    return w


def draw_pixel_text(
    img: Image.Image,
    text: str,
    x: int,
    y: int,
    color: tuple[int, int, int, int],
    scale: int = 1,
    gap: int = 1,
    shadow: tuple[int, int, int, int] | None = None,
) -> int:
    px = img.load()
    w, h = img.size
    if shadow is not None:
        draw_pixel_text(img, text, x + scale, y + scale, shadow, scale=scale, gap=gap, shadow=None)
    cx = x
    for ch in text.upper():
        narrow = ch in (" ", ".", ",", ":", ";", "!", "·")
        glyph = FONT_5X7.get(ch, FONT_5X7[" "])
        col_range = range(1, 4) if narrow else range(5)
        for r, row_bits in enumerate(glyph):
            for c_idx, c in enumerate(col_range):
                if row_bits[c] == "1":
                    for dy in range(scale):
                        for dx in range(scale):
                            tx, ty = cx + c_idx * scale + dx, y + r * scale + dy
                            if 0 <= tx < w and 0 <= ty < h:
                                px[tx, ty] = color
        cx += (3 if narrow else 5) * scale + gap * scale
    return cx


def draw_beveled_title(
    img: Image.Image,
    text: str,
    x: int,
    y: int,
    scale: int = 2,
    gap: int = 1,
) -> int:
    """Chunky Xp-Orb-Trails style pixel typography in Nine Lives ivory->gold->amber->crimson shadow."""
    px = img.load()
    w, h = img.size
    row_colors = [
        C_GOLD_BRIGHT,
        C_GOLD_BRIGHT,
        C_GOLD,
        C_GOLD,
        (224, 158, 66, 255),
        C_GOLD_DEEP,
        (158, 86, 38, 255),
    ]
    # Crisp 1-step dark outline/drop shadow
    draw_pixel_text(img, text, x + scale, y + scale, C_CRIMSON_DARK, scale=scale, gap=gap)
    draw_pixel_text(img, text, x, y + scale, (62, 18, 30, 255), scale=scale, gap=gap)
    cx = x
    for ch in text.upper():
        narrow = ch in (" ", ".", ",", ":", ";", "!", "·")
        glyph = FONT_5X7.get(ch, FONT_5X7[" "])
        col_range = range(1, 4) if narrow else range(5)
        for r, row_bits in enumerate(glyph):
            col = row_colors[min(r, len(row_colors) - 1)]
            for c_idx, c in enumerate(col_range):
                if row_bits[c] == "1":
                    for dy in range(scale):
                        for dx in range(scale):
                            tx, ty = cx + c_idx * scale + dx, y + r * scale + dy
                            if 0 <= tx < w and 0 <= ty < h:
                                px[tx, ty] = col
        cx += (3 if narrow else 5) * scale + gap * scale
    return cx


def draw_notched_box(
    img: Image.Image,
    x: int,
    y: int,
    bw: int,
    bh: int,
    fill: tuple[int, int, int, int],
    border: tuple[int, int, int, int],
    notch: int = 2,
    top_accent: tuple[int, int, int, int] | None = None,
) -> None:
    """Draw a Yami-style whole-pixel notched-corner rectangle."""
    px = img.load()
    W, H = img.size
    for iy in range(bh):
        for ix in range(bw):
            # Distance from nearest corner (Manhattan)
            dx = min(ix, bw - 1 - ix)
            dy = min(iy, bh - 1 - iy)
            if dx + dy < notch:
                continue
            tx, ty = x + ix, y + iy
            if not (0 <= tx < W and 0 <= ty < H):
                continue
            is_edge = (ix == 0 or ix == bw - 1 or iy == 0 or iy == bh - 1 or dx + dy == notch)
            if is_edge:
                if top_accent is not None and iy == 0 and notch <= ix < bw - notch:
                    px[tx, ty] = top_accent
                else:
                    px[tx, ty] = border
            else:
                px[tx, ty] = fill


def fill_dot_matrix(img: Image.Image, x: int, y: int, bw: int, bh: int, step: int = 4) -> None:
    px = img.load()
    W, H = img.size
    for iy in range(y, min(H, y + bh)):
        for ix in range(x, min(W, x + bw)):
            if ix % step == 0 and iy % step == 0:
                if px[ix, iy] == C_BG_DEEP:
                    px[ix, iy] = C_BG_DOT


def draw_bayer_gradient_bar(
    img: Image.Image,
    x: int,
    y: int,
    bw: int,
    bh: int,
    col_a: tuple[int, int, int, int],
    col_b: tuple[int, int, int, int],
) -> None:
    """Signature Yami Bayer 4x4 dithered fade bar."""
    px = img.load()
    W, H = img.size
    for iy in range(bh):
        for ix in range(bw):
            t = ix / max(1, bw - 1)
            thresh = (BAYER4[iy & 3][ix & 3] + 0.5) / 16.0
            tx, ty = x + ix, y + iy
            if 0 <= tx < W and 0 <= ty < H:
                px[tx, ty] = col_b if t > thresh else col_a


def load_sprite(name: str, frame: int = 0) -> Image.Image:
    im = Image.open(GUI_DIR / name).convert("RGBA")
    # Badge spritesheets are 9x36 (4 vertical 9x9 frames)
    if im.width == 9 and im.height == 36:
        im = im.crop((0, frame * 9, 9, (frame + 1) * 9))
    return im


def paste_sprite(dst: Image.Image, sprite: Image.Image, x: int, y: int, scale: int = 1) -> None:
    s = sprite if scale == 1 else sprite.resize((sprite.width * scale, sprite.height * scale), Image.Resampling.NEAREST)
    dst.alpha_composite(s, (x, y))


def draw_mini_icon(img: Image.Image, kind: str, x: int, y: int, color: tuple[int, int, int, int]) -> None:
    """Crisp 9x9 pixel icons for nav buttons and Yami feature icon tiles."""
    icons: dict[str, list[str]] = {
        "github": [
            "001111100",
            "011111110",
            "110111011",
            "111111111",
            "111111111",
            "011111110",
            "001101100",
            "011000110",
            "001000100",
        ],
        "modrinth": [
            "001111100",
            "011000110",
            "110011011",
            "100110001",
            "101100101",
            "101001101",
            "110011011",
            "011000110",
            "001111100",
        ],
        "release": [
            "000111000",
            "001111100",
            "011010110",
            "111111111",
            "100010001",
            "100010001",
            "100010001",
            "111111111",
            "000000000",
        ],
        "changelog": [
            "011111100",
            "010000110",
            "010111010",
            "010000010",
            "010111010",
            "010000010",
            "010110010",
            "011111110",
            "000000000",
        ],
        "issues": [
            "001111100",
            "010000010",
            "100010001",
            "100010001",
            "100010001",
            "100000001",
            "100010001",
            "010000010",
            "001111100",
        ],
        "crown": [
            "000000000",
            "100010001",
            "110111011",
            "111111111",
            "110111011",
            "111111111",
            "011111110",
            "011111110",
            "000000000",
        ],
        "heart_half": [
            "011000110",
            "111101001",
            "111110001",
            "111110001",
            "011110010",
            "001110100",
            "000111000",
            "000010000",
            "000000000",
        ],
        "lives9": [
            "011111110",
            "100000001",
            "101111101",
            "101000101",
            "101111101",
            "100000101",
            "101111101",
            "100000001",
            "011111110",
        ],
        "flame": [
            "000010000",
            "000110000",
            "001111000",
            "011101100",
            "011001100",
            "111001110",
            "111111110",
            "011111100",
            "001111000",
        ],
        "shield": [
            "011111110",
            "111111111",
            "110010011",
            "110010011",
            "110111011",
            "011010110",
            "001111100",
            "000111000",
            "000010000",
        ],
        "tree": [
            "000111000",
            "000101000",
            "000111000",
            "000010000",
            "011111110",
            "010010010",
            "111000111",
            "101000101",
            "111000111",
        ],
        "hud": [
            "000000000",
            "111111111",
            "100000001",
            "101101101",
            "100000001",
            "111111111",
            "001111100",
            "011111110",
            "000000000",
        ],
        "server": [
            "111111111",
            "101000001",
            "111111111",
            "000000000",
            "111111111",
            "101000001",
            "111111111",
            "000111000",
            "011111110",
        ],
        "globe": [
            "001111100",
            "010010010",
            "100111001",
            "111111111",
            "100111001",
            "100111001",
            "010010010",
            "001111100",
            "000000000",
        ],
        "download": [
            "000111000",
            "000111000",
            "000111000",
            "011111110",
            "001111100",
            "000111000",
            "100010001",
            "111111111",
            "000000000",
        ],
        "gallery": [
            "111111111",
            "100000001",
            "101100001",
            "101100101",
            "100001111",
            "100111111",
            "101111111",
            "111111111",
            "000000000",
        ],
    }
    grid = icons.get(kind, icons["crown"])
    px = img.load()
    W, H = img.size
    for r, row in enumerate(grid):
        for c, bit in enumerate(row):
            if bit == "1":
                tx, ty = x + c, y + r
                if 0 <= tx < W and 0 <= ty < H:
                    px[tx, ty] = color


def build_hero_banner() -> None:
    """960x260 (2x of 480x130) Yami-chrome + Xp-Orb-Trails burgundy-gold hero banner."""
    W, H = 480, 130
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_notched_box(img, 0, 0, W, H, C_BG_DEEP, C_BORDER_OUT, notch=3, top_accent=C_BORDER_GOLD)

    # Top Yami window chrome bar (16px tall)
    px = img.load()
    for y in range(1, 16):
        for x in range(1, W - 1):
            if (x < 3 and y < 3 and x + y < 3) or (x >= W - 3 and y < 3 and (W - 1 - x) + y < 3):
                continue
            px[x, y] = C_CHROME
    for x in range(1, W - 1):
        px[x, 16] = C_BORDER_DIM

    # Window title + Bayer dither accent strip
    draw_notched_box(img, 7, 5, 7, 7, C_CRIMSON, C_GOLD, notch=1)
    draw_pixel_text(img, "NINELIVES", 19, 5, C_GOLD_BRIGHT, scale=1, gap=1)
    draw_pixel_text(img, "FABRIC 26.3  ·  HALF A HEART · NINE LIVES", 84, 5, C_TEXT_MUTED, scale=1, gap=1)
    draw_bayer_gradient_bar(img, W - 108, 4, 98, 9, C_CHROME, C_CRIMSON_DARK)
    draw_bayer_gradient_bar(img, W - 64, 4, 54, 9, C_CRIMSON_DARK, C_GOLD_DEEP)

    # Interior subtle dot matrix + bottom burgundy Bayer dither horizon
    fill_dot_matrix(img, 2, 18, W - 4, H - 20, step=4)
    for y in range(H - 26, H - 2):
        t = (y - (H - 26)) / 24.0
        for x in range(2, W - 2):
            if x + (H - 1 - y) < 3 or (W - 1 - x) + (H - 1 - y) < 3:
                continue
            thresh = (BAYER4[y & 3][x & 3] + 0.5) / 16.0
            if t * 0.85 > thresh:
                px[x, y] = (36, 12, 22, 255)

    # Right-side sweeping crimson-to-gold pixel energy trail (inspired by Xp Orb Trails!)
    for step in range(210):
        u = step / 209.0
        tx = int(218 + u * 204)
        ty = int(88 - math.sin(u * math.pi * 1.12) * 36 - u * 10)
        thickness = 1 + int(u * 3.2)
        for dy in range(-thickness - 2, thickness + 3):
            for dx in range(-1, 2):
                xx, yy = tx + dx, ty + dy
                if not (2 <= xx < W - 2 and 18 <= yy < H - 3):
                    continue
                dist = abs(dy)
                if dist <= thickness * 0.45:
                    col = C_GOLD_BRIGHT if u > 0.72 else (C_GOLD if u > 0.35 else C_CRIMSON_GLOW)
                    px[xx, yy] = col
                elif dist <= thickness:
                    col = C_GOLD_DEEP if u > 0.45 else C_CRIMSON
                    px[xx, yy] = col
                elif dist <= thickness + 2:
                    if ((xx + yy) & 1) == 0 and u > 0.15:
                        px[xx, yy] = C_CRIMSON_DARK

    # Pixel star sparkles along the trail
    for sx, sy, col in [
        (248, 82, C_CRIMSON_GLOW),
        (282, 60, C_GOLD),
        (322, 46, C_GOLD_BRIGHT),
        (366, 36, C_GOLD),
        (404, 96, C_CRIMSON_GLOW),
        (456, 36, C_GOLD_BRIGHT),
        (230, 38, C_GOLD_DEEP),
    ]:
        for dx, dy in [(0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)]:
            if 2 <= sx + dx < W - 2 and 18 <= sy + dy < H - 2:
                px[sx + dx, sy + dy] = col if (dx == 0 and dy == 0) else C_GOLD_DEEP

    # Composite real Nine Lives pixel sprites along the focal arc (comfortably inside frame)!
    paste_sprite(img, load_sprite("badge_dragon_slayer.png", 0), 266, 72, scale=2)
    paste_sprite(img, load_sprite("badge_heartkeeper.png", 0), 308, 58, scale=2)
    paste_sprite(img, load_sprite("badge_tier_80.png", 0), 348, 54, scale=2)
    paste_sprite(img, load_sprite("badge_tier_100.png", 0), 376, 24, scale=3)
    paste_sprite(img, load_sprite("heart_big_gold.png"), 398, 50, scale=2)
    paste_sprite(img, load_sprite("heart_half.png"), 20, 33, scale=2)

    # Chunky 3D-beveled pixel title NINE LIVES
    draw_beveled_title(img, "NINE", 44, 30, scale=3, gap=1)
    draw_beveled_title(img, "LIVES", 44, 58, scale=3, gap=1)

    # Crisp ruby-gold accent bar + tagline
    for x in range(20, 212):
        px[x, 89] = C_GOLD if x < 120 else C_CRIMSON
        px[x, 90] = C_CRIMSON_DARK
    draw_pixel_text(img, "HALF A HEART. NINE LIVES.", 20, 97, C_TEXT_HI, scale=1, gap=1)
    draw_pixel_text(img, "3D VOXEL BADGES · VANILLA & BACAP", 20, 109, C_TEXT_BODY, scale=1, gap=1)

    out = img.resize((W * 2, H * 2), Image.Resampling.NEAREST)
    out.save(OUT_DIR / "hero_banner.png", optimize=True)


def build_nav_buttons() -> None:
    """Clickable Yami-notched pixel nav buttons (2x crisp)."""
    specs = [
        ("btn_github.png", "github", "GITHUB", C_GOLD),
        ("btn_modrinth.png", "modrinth", "MODRINTH", C_GOLD),
        ("btn_releases.png", "release", "RELEASES", C_GOLD_BRIGHT),
        ("btn_changelog.png", "changelog", "CHANGELOG", C_GOLD),
        ("btn_issues.png", "issues", "ISSUES", C_CRIMSON_GLOW),
        ("btn_badges.png", "crown", "3D BADGES", C_GOLD_BRIGHT),
    ]
    for fname, icon_kind, label, accent in specs:
        tw = measure_text(label, scale=1, gap=1)
        bw = 8 + 9 + 6 + tw + 8
        bh = 19
        img = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
        draw_notched_box(img, 0, 0, bw, bh, C_CARD_HI, C_BORDER_OUT, notch=2, top_accent=C_BORDER_GOLD)
        # Tiny vertical separator after icon
        px = img.load()
        for y in range(4, bh - 4):
            px[19, y] = C_BORDER_DIM
        draw_mini_icon(img, icon_kind, 6, 5, accent)
        draw_pixel_text(img, label, 23, 6, C_TEXT_HI, scale=1, gap=1, shadow=(10, 6, 8, 255))
        out = img.resize((bw * 2, bh * 2), Image.Resampling.NEAREST)
        out.save(OUT_DIR / fname, optimize=True)


def build_divider() -> None:
    """720x18 (2x of 360x9) transparent pixel divider in burgundy->crimson->gold with center diamond."""
    W, H = 360, 9
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    mid = W // 2
    cy = H // 2
    for dx in range(8, 152):
        # Outer dotted fade (124..152)
        if dx >= 124 and (dx % 3 != 0):
            continue
        t = 1.0 - (dx - 8) / 144.0
        if t > 0.72:
            col = C_GOLD
        elif t > 0.40:
            col = C_CRIMSON
        else:
            col = C_BORDER_OUT
        px[mid - dx, cy] = col
        px[mid + dx, cy] = col
    # Center glowing diamond star + flanking dots
    for ox in (-12, 12):
        px[mid + ox, cy] = C_GOLD_BRIGHT
    for r in range(-3, 4):
        px[mid, cy + r] = C_GOLD_BRIGHT if abs(r) <= 1 else C_GOLD
        px[mid + r, cy] = C_GOLD_BRIGHT if abs(r) <= 1 else C_GOLD
    for dx, dy in [(-1, -1), (1, -1), (-1, 1), (1, 1)]:
        px[mid + dx, cy + dy] = C_CRIMSON_GLOW
    out = img.resize((W * 2, H * 2), Image.Resampling.NEAREST)
    out.save(OUT_DIR / "divider.png", optimize=True)


def build_section_headers() -> None:
    """Transparent pixel section headers with real Nine Lives sprites + chunky beveled typography."""
    headers = [
        ("hdr_about.png", "heart_full.png", "ABOUT"),
        ("hdr_badges.png", "badge_tier_100.png", "3D BADGES"),
        ("hdr_features.png", "badge_tier_80.png", "FEATURES"),
        ("hdr_gallery.png", "badge_tier_40.png", "GALLERY"),
        ("hdr_download.png", "icon_gear.png", "INSTALL & COMMANDS"),
        ("hdr_about_ru.png", "heart_full.png", "О МОДЕ"),
        ("hdr_badges_ru.png", "badge_tier_100.png", "3D-БЕЙДЖИ"),
        ("hdr_features_ru.png", "badge_tier_80.png", "ВОЗМОЖНОСТИ"),
        ("hdr_gallery_ru.png", "badge_tier_40.png", "ГАЛЕРЕЯ"),
        ("hdr_download_ru.png", "icon_gear.png", "УСТАНОВКА И КОМАНДЫ"),
        ("hdr_ru_short.png", "heart_full_gold.png", "ПО-РУССКИ"),
    ]
    for fname, sprite_name, title in headers:
        sp = load_sprite(sprite_name, 0)
        scale = 2
        icon_size = 18
        tw = measure_text(title, scale=scale, gap=1)
        bw = icon_size + 8 + tw + 6
        bh = 20
        img = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
        sp_scaled = sp.resize((icon_size, icon_size), Image.Resampling.NEAREST)
        img.alpha_composite(sp_scaled, (0, (bh - icon_size) // 2))
        draw_beveled_title(img, title, icon_size + 8, 3, scale=scale, gap=1)
        out = img.resize((bw * 2, bh * 2), Image.Resampling.NEAREST)
        out.save(OUT_DIR / fname, optimize=True)


def build_yami_features_card(
    fname: str,
    window_sub: str,
    cards: list[tuple[str, str, str, str, bool]],
) -> None:
    """Yami-inspired whole-pixel 2x4 feature card sheet (2x crisp upscale)."""
    cols = 2
    rows = 4
    card_w = 224
    card_h = 56
    pad_x = 12
    pad_y = 10
    gap_x = 10
    gap_y = 8
    top_bar_h = 18
    W = pad_x * 2 + cols * card_w + (cols - 1) * gap_x
    H = top_bar_h + pad_y * 2 + rows * card_h + (rows - 1) * gap_y

    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_notched_box(img, 0, 0, W, H, C_BG_DEEP, C_BORDER_OUT, notch=3, top_accent=C_BORDER_GOLD)

    px = img.load()
    # Yami window titlebar
    for y in range(1, top_bar_h):
        for x in range(1, W - 1):
            if (x < 3 and y < 3 and x + y < 3) or (x >= W - 3 and y < 3 and (W - 1 - x) + y < 3):
                continue
            px[x, y] = C_CHROME
    for x in range(1, W - 1):
        px[x, top_bar_h] = C_BORDER_DIM

    draw_notched_box(img, 8, 6, 7, 7, C_CRIMSON, C_GOLD, notch=1)
    draw_pixel_text(img, "NINELIVES", 20, 6, C_GOLD_BRIGHT, scale=1, gap=1)
    draw_pixel_text(img, window_sub, 84, 6, C_TEXT_MUTED, scale=1, gap=1)
    draw_bayer_gradient_bar(img, W - 92, 5, 82, 9, C_CHROME, C_CRIMSON_DARK)
    draw_bayer_gradient_bar(img, W - 50, 5, 40, 9, C_CRIMSON_DARK, C_GOLD_DEEP)

    fill_dot_matrix(img, 2, top_bar_h + 2, W - 4, H - top_bar_h - 4, step=4)

    for idx, (icon_kind, title, line1, line2, is_gold) in enumerate(cards):
        col_i = idx % cols
        row_i = idx // cols
        cx = pad_x + col_i * (card_w + gap_x)
        cy = top_bar_h + pad_y + row_i * (card_h + gap_y)

        draw_notched_box(
            img,
            cx,
            cy,
            card_w,
            card_h,
            C_CARD,
            C_BORDER_OUT,
            notch=2,
            top_accent=C_BORDER_GOLD if is_gold else C_CRIMSON_DARK,
        )

        # Yami-style notched icon badge tile on the left (21x21)
        tile_fill = C_GOLD if is_gold else C_CRIMSON
        tile_edge = C_GOLD_BRIGHT if is_gold else C_CRIMSON_GLOW
        draw_notched_box(img, cx + 9, cy + 10, 21, 21, tile_fill, tile_edge, notch=2)
        draw_mini_icon(img, icon_kind, cx + 15, cy + 16, C_BG_DEEP)

        # Bold title + tiny Yami accent dash + 2 crisp lines
        tx = cx + 38
        draw_pixel_text(img, title, tx, cy + 9, C_TEXT_HI, scale=1, gap=1)
        accent_col = C_GOLD if is_gold else C_CRIMSON_GLOW
        for dx in range(18):
            px[tx + dx, cy + 20] = accent_col
            px[tx + dx, cy + 21] = C_CRIMSON_DARK
        draw_pixel_text(img, line1, tx, cy + 27, C_TEXT_BODY, scale=1, gap=1)
        draw_pixel_text(img, line2, tx, cy + 38, C_TEXT_MUTED, scale=1, gap=1)

    out = img.resize((W * 2, H * 2), Image.Resampling.NEAREST)
    out.save(OUT_DIR / fname, optimize=True)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    build_hero_banner()
    build_nav_buttons()
    build_divider()
    build_section_headers()

    en_cards = [
        ("heart_half", "0.5 HEART CAP", "LOCKED TO 1 HP; 50% -> 1 HEART", "ABSORPTION & TOTEMS WORK", False),
        ("lives9", "9 STARTING LIVES", "EARN LIVES BY ADVANCEMENTS", "0 LIVES -> REVIVE BY FRIENDS", True),
        ("crown", "3D VOXEL BADGES", "8 MODELS + ANIMATED 80% FLAME", "4 POSITIONS, BLOOM & NIGHT GLOW", True),
        ("shield", "100% MASTERY", "SIMPLE MODE OR MASTER HALF-HP", "AEGIS SHIELD + 12% SPEED", False),
        ("flame", "VANILLA + BACAP", "VANILLA OR BLAZE AND CAVES", "MODRINTH INSTALL WITH CONSENT", False),
        ("tree", "TREE JUMP UI", "CLICK GOAL TO PAN TREE VIEW", "BETTER ADVANCEMENTS + SEARCH", True),
        ("hud", "COMPACT HUD", "FLOATING CHIPS ABOVE PILL", "SOUNDS, PARTICLES & VIGNETTE", True),
        ("server", "SERVER-ONLY JAR", "VANILLA CLIENTS JOIN FREELY", "TAB LIVES, GLYPHS, EN & RU", False),
    ]
    build_yami_features_card("features_en.png", "WHAT IS INSIDE · FABRIC 26.3", en_cards)

    ru_cards = [
        ("heart_half", "ПОЛ-СЕРДЦА HP", "1 HP ДО 50%, ДАЛЬШЕ 1 СЕРДЦЕ", "ЯБЛОКИ И ТОТЕМЫ РАБОТАЮТ", False),
        ("lives9", "9 ЖИЗНЕЙ СТАРТ", "ЖИЗНИ ЗА ДОСТИЖЕНИЯ РЕЖИМА", "0 -> НАБЛЮДАТЕЛЬ И ОЖИВЛЕНИЕ", True),
        ("crown", "3D-БЕЙДЖИ", "8 МОДЕЛЕЙ И ЖИВОЙ ОГОНЁК 80%", "4 ПОЗИЦИИ, BLOOM И НОЧЬ", True),
        ("shield", "ВЫБОР НА 100%", "ПРОСТОЙ РЕЖИМ ИЛИ МАСТЕР", "ЭГИДА 60С И +12% СКОРОСТИ", False),
        ("flame", "ВАНИЛЬ + BACAP", "ДВА РЕЖИМА + ВКЛАДКА МОДА", "ЗАГРУЗКА BACAP С СОГЛАСИЕМ", False),
        ("tree", "ПРЫЖОК В ДРЕВО", "КЛИК ПЛАВНО ВЕДЁТ К ЦЕЛИ", "BETTER ADVANCEMENTS + ПОИСК", True),
        ("hud", "КОМПАКТНЫЙ HUD", "ЧИПЫ НАД СЧЁТЧИКОМ ЖИЗНЕЙ", "ЗВУКИ, ЧАСТИЦЫ И ВИНЬЕТКА", True),
        ("server", "СЕРВЕРНЫЙ JAR", "ВАНИЛЬНЫЕ КЛИЕНТЫ БЕЗ МОДА", "TAB, ГЛИФЫ, ЧАСТИЦЫ, RU/EN", False),
    ]
    build_yami_features_card("features_ru.png", "ЧТО ВНУТРИ · FABRIC 26.3", ru_cards)

    generated = sorted(p.name for p in OUT_DIR.glob("*.png"))
    print(f"Generated {len(generated)} UI page kit assets in {OUT_DIR}:")
    for name in generated:
        kb = (OUT_DIR / name).stat().st_size / 1024.0
        print(f"  {name}: {kb:.1f} KB")


if __name__ == "__main__":
    main()
