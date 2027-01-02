#!/usr/bin/env python3
"""Assemble zoomed Day vs Night contact sheets from Photo Zone screenshots."""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw


def crop_badge(path: Path) -> Image.Image:
    img = Image.open(path).convert("RGBA")
    w, h = img.size
    cx, cy = w // 2, int(h * 0.43)
    rx, ry_top, ry_bot = int(w * 0.105), int(h * 0.165), int(h * 0.125)
    box = (max(0, cx - rx), max(0, cy - ry_top), min(w, cx + rx), min(h, cy + ry_bot))
    return img.crop(box).resize((260, 220), Image.NEAREST)


def build_sheets(shots_dir: Path, out_dir: Path) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)
    badges = [
        ("tier_20", "20% Spark"),
        ("tier_40", "40% Emerald"),
        ("tier_60", "60% Amethyst"),
        ("tier_80_f1", "80% Flame"),
        ("tier_100", "100% Crown"),
        ("heartkeeper", "Heartkeeper"),
        ("dragon_slayer", "Dragon"),
        ("cheated_death", "Totem"),
    ]

    cell_w, cell_h, label_h = 264, 244, 22
    sheet = Image.new("RGBA", (cell_w * 4, cell_h * 4), (16, 16, 22, 255))
    draw = ImageDraw.Draw(sheet)
    for idx, (bid, label) in enumerate(badges):
        col = idx % 4
        group_row = (idx // 4) * 2
        for mode, r_off, tag, color in (
            ("day", 0, "DAY", (245, 232, 180, 255)),
            ("night", 1, "NIGHT", (165, 205, 255, 255)),
        ):
            p = shots_dir / f"nl_photo_{mode}_{bid}.png"
            if p.exists():
                tile = crop_badge(p)
                x0 = col * cell_w + 2
                y0 = (group_row + r_off) * cell_h + label_h
                sheet.paste(tile, (x0, y0))
                draw.text((x0 + 4, y0 - 18), f"{label} ({tag})", fill=color)
    sheet.save(out_dir / "photozone_day_night_sheet.png")

    anim_sheet = Image.new("RGBA", (cell_w * 3, cell_h * 2), (16, 16, 22, 255))
    adraw = ImageDraw.Draw(anim_sheet)
    for fi, ftag in enumerate(("tier_80_f1", "tier_80_f2", "tier_80_f3")):
        for row, (mode, tag) in enumerate((("day", "DAY"), ("night", "NIGHT"))):
            p = shots_dir / f"nl_photo_{mode}_{ftag}.png"
            if p.exists():
                tile = crop_badge(p)
                x0 = fi * cell_w + 2
                y0 = row * cell_h + label_h
                anim_sheet.paste(tile, (x0, y0))
                adraw.text((x0 + 4, y0 - 18), f"80% Flame Frame {fi + 1} ({tag})", fill=(255, 196, 110, 255))
    anim_sheet.save(out_dir / "photozone_flame_anim_sheet.png")
    print(f"wrote contact sheets to {out_dir}")


if __name__ == "__main__":
    shots = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(r"E:\Game\prism\instances\Vulkan Optimization\minecraft\screenshots")
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parent.parent / "build"
    build_sheets(shots, out)
