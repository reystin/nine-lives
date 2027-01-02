#!/usr/bin/env python3
"""Invariant tests for Nine Lives 3D badge procedural textures."""
from __future__ import annotations

import sys
import unittest
from pathlib import Path

import numpy as np

TOOLS_DIR = Path(__file__).resolve().parent
if str(TOOLS_DIR) not in sys.path:
    sys.path.insert(0, str(TOOLS_DIR))

import gen_textures  # noqa: E402


def _tile(img, col: int, row: int) -> np.ndarray:
    arr = np.array(img.convert("RGBA"), dtype=np.float32)
    return arr[row * 32 : (row + 1) * 32, col * 32 : (col + 1) * 32]


def _luma(rgba: np.ndarray) -> np.ndarray:
    return 0.299 * rgba[..., 0] + 0.587 * rgba[..., 1] + 0.114 * rgba[..., 2]


class Badge3DTexturesTest(unittest.TestCase):
    def test_badge_glow_radial_alpha(self) -> None:
        self.assertTrue(hasattr(gen_textures, "badge_glow"), "gen_textures.badge_glow() must exist")
        img = gen_textures.badge_glow()
        self.assertEqual(img.size, (32, 32))
        self.assertEqual(img.mode, "RGBA")

        arr = np.array(img, dtype=np.uint8)
        alpha = arr[:, :, 3]
        visible = alpha > 0
        self.assertTrue(np.any(visible), "glow sprite must have visible pixels")
        # Under MC 26.3 RenderTypes.eyes (TRANSLUCENT), RGB must be pure white so no dark ring appears.
        self.assertTrue(np.all(arr[visible, :3] == 255), "all visible glow pixels must have white RGB")

        # Center bright, entire 1px outer border fully transparent (no hard square edges).
        self.assertGreaterEqual(float(alpha[15:17, 15:17].mean()), 240.0)
        self.assertEqual(int(alpha[0, :].max()), 0)
        self.assertEqual(int(alpha[-1, :].max()), 0)
        self.assertEqual(int(alpha[:, 0].max()), 0)
        self.assertEqual(int(alpha[:, -1].max()), 0)

        # Monotonically falling radial alpha profile.
        yy, xx = np.mgrid[0:32, 0:32].astype(np.float32)
        c = 15.5
        r = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / 15.0
        ring_means = [
            float(alpha[(r >= lo) & (r < hi)].mean())
            for lo, hi in ((0.0, 0.25), (0.25, 0.50), (0.50, 0.75), (0.75, 1.0))
        ]
        for a, b in zip(ring_means, ring_means[1:]):
            self.assertGreater(a, b, f"expected strictly decreasing radial alpha rings, got {ring_means}")

    def test_emissive_alpha_grading_and_transparent_unused(self) -> None:
        diffuse, emissive = gen_textures.badges_3d_atlases()
        self.assertEqual(diffuse.size, (128, 128))
        self.assertEqual(emissive.size, (128, 128))

        unused = [(0, 0), (2, 0), (0, 1), (0, 2), (0, 3), (1, 3)]
        primary = [(1, 0), (3, 0), (1, 1), (3, 1), (2, 2), (2, 3)]
        secondary = [(2, 1), (1, 2), (3, 2)]

        for col, row in unused:
            tile = _tile(emissive, col, row)
            self.assertEqual(
                float(tile[:, :, 3].max()),
                0.0,
                f"unused emissive tile ({col},{row}) must be fully transparent",
            )

        for col, row in primary:
            mean_a = float(_tile(emissive, col, row)[:, :, 3].mean())
            self.assertGreaterEqual(mean_a, 215.0, f"primary emissive ({col},{row}) alpha too low: {mean_a}")
            self.assertLessEqual(mean_a, 255.0)

        for col, row in secondary:
            mean_a = float(_tile(emissive, col, row)[:, :, 3].mean())
            self.assertGreaterEqual(mean_a, 100.0, f"secondary emissive ({col},{row}) alpha too low: {mean_a}")
            self.assertLessEqual(mean_a, 148.0, f"secondary emissive ({col},{row}) alpha too high: {mean_a}")

        fx_mean_a = float(_tile(emissive, 3, 3)[:, :, 3].mean())
        self.assertGreaterEqual(fx_mean_a, 220.0, f"effect white tile alpha too low: {fx_mean_a}")
        self.assertLessEqual(fx_mean_a, 248.0, f"effect white tile alpha too high: {fx_mean_a}")

    def test_diffuse_hue_shifting_bevel_and_clean_clusters(self) -> None:
        diffuse, _ = gen_textures.badges_3d_atlases()
        diff_arr = np.array(diffuse.convert("RGBA"))
        self.assertEqual(int(diff_arr[:, :, 3].min()), 255, "diffuse atlas must be fully opaque")

        # 1. Hue shifting (non-linear channel ratios between shadows and highlights/midtones)
        gold = _tile(diffuse, 0, 2)
        g_lum = _luma(gold)
        g_dark = gold[g_lum <= np.percentile(g_lum, 18)]
        g_bright = gold[g_lum >= np.percentile(g_lum, 82)]
        # Gold shadows shift warm orange-ochre (higher R/G than pale-yellow highlights)
        self.assertGreater(
            float((g_dark[:, 0] / np.maximum(g_dark[:, 1], 1.0)).mean()),
            float((g_bright[:, 0] / np.maximum(g_bright[:, 1], 1.0)).mean()) + 0.15,
            "gold shadows must hue-shift warm ochre relative to pale-yellow highlights",
        )

        emerald = _tile(diffuse, 2, 0)
        e_lum = _luma(emerald)
        e_dark = emerald[e_lum <= np.percentile(e_lum, 18)]
        e_mid = emerald[(e_lum >= np.percentile(e_lum, 40)) & (e_lum <= np.percentile(e_lum, 65))]
        # Emerald shadows shift cooler blue-green teal (higher B/G than midtones)
        self.assertGreater(
            float((e_dark[:, 2] / np.maximum(e_dark[:, 1], 1.0)).mean()),
            float((e_mid[:, 2] / np.maximum(e_mid[:, 1], 1.0)).mean()) + 0.05,
            "emerald shadows must hue-shift toward cool blue-green teal",
        )

        amethyst = _tile(diffuse, 0, 1)
        a_lum = _luma(amethyst)
        a_dark = amethyst[a_lum <= np.percentile(a_lum, 18)]
        a_bright = amethyst[a_lum >= np.percentile(a_lum, 82)]
        # Amethyst shadows shift deep indigo (higher B/R than lavender highlights)
        self.assertGreater(
            float((a_dark[:, 2] / np.maximum(a_dark[:, 0], 1.0)).mean()),
            float((a_bright[:, 2] / np.maximum(a_bright[:, 0], 1.0)).mean()) + 0.18,
            "amethyst shadows must hue-shift toward deep indigo",
        )

        # 2. Clean Minecraft-style bevel shading inside the active UV region (0..24 x 0..16)
        for name, (col, row) in (
            ("bronze", (0, 0)),
            ("emerald", (2, 0)),
            ("amethyst", (0, 1)),
            ("gold", (0, 2)),
            ("heart", (3, 2)),
        ):
            lum = _luma(_tile(diffuse, col, row))[:16, :24]
            yy, xx = np.mgrid[0:16, 0:24]
            lx, ly = xx % 8, yy % 8
            top_left = ((lx == 0) | (ly == 0)) & ~((lx == 7) | (ly == 7))
            bot_right = ((lx == 7) | (ly == 7)) & ~((lx == 0) | (ly == 0))
            tl_mean = float(lum[top_left].mean())
            br_mean = float(lum[bot_right].mean())
            self.assertGreater(
                tl_mean,
                br_mean * 1.15,
                f"{name} 8x8 bevel top-left ({tl_mean:.1f}) must be >=15% brighter than bottom-right ({br_mean:.1f})",
            )
            # Top UV band (y 0..3) brighter than lower active UV band (y 10..15)
            self.assertGreater(
                float(lum[0:4, :].mean()),
                float(lum[10:16, :].mean()),
                f"{name} active UV top strip must be brighter than lower strip",
            )


if __name__ == "__main__":
    unittest.main()
