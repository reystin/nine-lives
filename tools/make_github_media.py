"""Compile GitHub-ready animated GIFs and refreshed showcase PNGs from Prism vulkan captures."""
from __future__ import annotations

import shutil
import subprocess
import sys
from pathlib import Path
from PIL import Image


def find_ffmpeg() -> str:
    exe = shutil.which("ffmpeg")
    if exe:
        return exe
    fallback = Path(
        r"C:\Users\reystin\AppData\Local\Microsoft\WinGet\Packages"
        r"\yt-dlp.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe"
        r"\ffmpeg-N-125875-g5d4d3bdc61-win64-gpl\bin\ffmpeg.exe"
    )
    if fallback.exists():
        return str(fallback)
    raise RuntimeError("ffmpeg not found on PATH or WinGet package directory")


def build_gif(
    ffmpeg: str,
    shots_dir: Path,
    prefix: str,
    out_gif: Path,
    fps: int,
    crop_filter: str,
    scale_width: int,
) -> None:
    pattern = str(shots_dir / f"{prefix}_%03d.png")
    out_gif.parent.mkdir(parents=True, exist_ok=True)
    # Two-pass palettegen/paletteuse with stats_mode=diff for sharp pixel-art edges and small GitHub file sizes.
    vf = (
        f"{crop_filter},"
        f"scale={scale_width}:-1:flags=lanczos,"
        f"split[s0][s1];"
        f"[s0]palettegen=max_colors=160:stats_mode=diff[p];"
        f"[s1][p]paletteuse=dither=bayer:bayer_scale=3:diff_mode=rectangle"
    )
    cmd = [
        ffmpeg,
        "-y",
        "-framerate",
        str(fps),
        "-i",
        pattern,
        "-vf",
        vf,
        "-loop",
        "0",
        str(out_gif),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"ffmpeg failed for {prefix}: {res.stderr[-800:]}")
    size_kb = out_gif.stat().st_size / 1024.0
    print(f"wrote {out_gif.name}: {size_kb:.1f} KB")


def save_optimized_png(src: Path, dst: Path, max_width: int = 1280) -> None:
    im = Image.open(src).convert("RGB")
    if im.width > max_width:
        h = int(round(im.height * (max_width / im.width)))
        im = im.resize((max_width, h), Image.Resampling.LANCZOS)
    dst.parent.mkdir(parents=True, exist_ok=True)
    im.save(dst, optimize=True)
    print(f"wrote {dst.relative_to(dst.parents[2])}: {dst.stat().st_size / 1024.0:.1f} KB")


def main() -> None:
    if len(sys.argv) < 3:
        raise SystemExit("Usage: make_github_media.py <shots_dir> <docs_images_dir>")
    shots_dir = Path(sys.argv[1])
    docs_images = Path(sys.argv[2])
    ffmpeg = find_ffmpeg()

    gif_dir = docs_images / "gif"
    gif_dir.mkdir(parents=True, exist_ok=True)

    # 1. Movement demo (3rd person back sprinting & jumping down lantern road, full framing w/ HUD)
    build_gif(
        ffmpeg,
        shots_dir,
        "nl_gif_move",
        gif_dir / "badge3d_movement.gif",
        fps=14,
        crop_filter="crop=iw:ih:0:0",
        scale_width=640,
    )

    # 2. Twilight walk toward camera + Heartkeeper orbiting head + orbiting runes
    build_gif(
        ffmpeg,
        shots_dir,
        "nl_gif_orbit",
        gif_dir / "badge3d_orbit_walk.gif",
        fps=14,
        crop_filter="crop=iw*0.72:ih*0.72:iw*0.14:ih*0.16",
        scale_width=600,
    )

    # 3. Night living 3D animated flame close-up (cropped nicely around head + dancing flame + embers)
    build_gif(
        ffmpeg,
        shots_dir,
        "nl_gif_flame",
        gif_dir / "badge3d_flame_night.gif",
        fps=15,
        crop_filter="crop=iw*0.56:ih*0.56:iw*0.22:ih*0.20",
        scale_width=560,
    )

    # Refresh static in-game 3D badge shots in docs/images/en/ (used by both README.md & README.ru.md)
    en_dir = docs_images / "en"
    save_optimized_png(shots_dir / "nl_media_crown_halo.png", en_dir / "ninelives_badge3d_crown_halo.png")
    save_optimized_png(shots_dir / "nl_media_dragon_shoulder.png", en_dir / "ninelives_badge3d_dragon_shoulder.png")
    save_optimized_png(shots_dir / "nl_media_heart_runes.png", en_dir / "ninelives_badge3d_heart_runes.png")
    save_optimized_png(shots_dir / "nl_media_inventory.png", en_dir / "ninelives_inventory_button.png")

    # Copy the crisp Day/Night all-8-badges studio sheet from build/ into docs/images/ if present.
    repo_root = docs_images.parents[1]
    sheet_src = repo_root / "build" / "photozone_day_night_sheet.png"
    if sheet_src.exists():
        save_optimized_png(sheet_src, docs_images / "badge3d_day_night_showcase.png", max_width=1440)


if __name__ == "__main__":
    main()
