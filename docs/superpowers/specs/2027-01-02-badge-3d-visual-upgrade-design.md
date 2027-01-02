# Overhead 3D Badges — Visual & VFX Upgrade (Complementary Shaders — Reimagined)

Date: 2027-01-02
Branch: `3d-model-test`
Mod: Nine Lives (Fabric, Minecraft 26.3, Java 25)
Status: Approved

---

## 1. Intent & Why

The initial 3D overhead badges render cleanly but look slightly flat, boxy, and visually noisy in daylight:
- `_voxel_tile` in `tools/gen_textures.py` uses an XOR hash that creates diagonal striped noise across materials.
- Linear RGB darkening produces muddy shadows instead of rich Minecraft-native hue-shifted tones.
- Several models (`TIER_100` Crown, `HEARTKEEPER`, `CHEATED_DEATH`) have minimal surface extrusion, and `haloRing` segments are thin enough to wash out against bright daytime clouds.
- Static vertical Y-only spinning and flat orbiting sparkles miss the crisp sunlit depth and atmospheric luminosity of **Complementary Shaders — Reimagined**.

Goal: upgrade textures, geometry relief, and VFX in-place within the existing zero-dependency Minecraft 26.3 architecture (`tools/gen_textures.py`, `Badge3DModels.java`, `OverheadBadgeRenderLayer.java`).

---

## 2. Approaches Considered

1. **Option A — Pure procedural palettes directly in `gen_textures.py`:** fast and reproducible, but without a fresh visual style anchor for Complementary Shaders — Reimagined.
2. **Option B — Nano Banana visual/palette reference + procedural generation (Chosen):** generate a 4×4 orthographic pixel-art material atlas (`assets/badge-3d-complementary-atlas.jpg`) and daytime sky VFX lighting concept (`assets/badge-3d-complementary-vfx.jpg`) styled after Complementary Shaders — Reimagined, extract clean 5-tone hue-shifted ramps, and bake them into deterministic `tools/gen_textures.py` with zero external runtime or JPEG build dependencies.

---

## 3. Approved Design & Minecraft 26.3 Technical Calls

### 3.1 Textures (`tools/gen_textures.py`)
Outputs:
- `src/client/resources/assets/ninelives/textures/entity/badges_3d.png` (128×128, 4×4 tiles of 32×32)
- `src/client/resources/assets/ninelives/textures/entity/badges_3d_emissive.png` (128×128, aligned 4×4 tiles)
- `src/client/resources/assets/ninelives/textures/entity/badge_glow.png` (32×32 standalone radial bloom sprite — chosen because all 16 tiles in the 4×4 atlas are already occupied)

Key rules:
- **Hue-shifted 5-tone ramps** (from `badge-3d-complementary-atlas.jpg`):
  - Bronze `(0,0)`: `#8C4529` → `#AD5C3D` → `#CF764F` → `#E58D62` → `#F4B88E`
  - Star Core `(1,0)`: `#D4933E` → `#E9AE5A` → `#FAE19C` → `#FCEBB0` → `#FFF9DC`
  - Emerald `(2,0)`: `#147D54` → `#29B465` → `#31D173` → `#63E69E` → `#B4FCD4`
  - Emerald Gleam `(3,0)`: `#24B878` → `#47ED9B` → `#68FBB9` → `#94FCCB` → `#DCFFEE`
  - Amethyst `(0,1)`: `#4B2C82` → `#604094` → `#865DBD` → `#B07CDB` → `#E4BEFF`
  - Amethyst Tip `(1,1)`: `#6B38C1` → `#A757EF` → `#DE81FB` → `#FCAAFD` → `#FFE6FE`
  - Blaze Fire `(2,1)`: `#8A0D10` → `#B12015` → `#D94B18` → `#F28816` → `#FFD452`
  - Blaze Core `(3,1)`: `#E58824` → `#F5B73B` → `#FEEF8B` → `#FEF8B4` → `#FFFDE2`
  - Royal Gold `(0,2)`: `#AD6214` → `#DB8915` → `#E8AD2E` → `#F4D462` → `#FFF4B8`
  - Bright Gold `(1,2)`: `#D98F1E` → `#F7BD36` → `#FDDC57` → `#FEF29C` → `#FFFCE0`
  - Ruby / Velvet `(2,2)`: `#630130` → `#940630` → `#B30E33` → `#D9233D` → `#FA616C`
  - Heart Crystal `(3,2)`: `#931A48` → `#BE254D` → `#D63753` → `#E54B61` → `#FCA2A6`
  - Dragon Obsidian `(0,3)`: `#16101C` → `#241C2E` → `#352E49` → `#4B4364` → `#675E85`
  - Dragon Slate `(1,3)`: `#443252` → `#5D486A` → `#6E5A7D` → `#887499` → `#A895B8`
  - Dragon Eye `(2,3)`: `#5E0B88` → `#9E13CC` → `#D825F2` → `#F56BFF` → `#FFCAFF`
  - Crisp White Accent `(3,3)`: `#CBE4E6` → `#DEF1F2` → `#EDF8F8` → `#F7FDFD` → `#FFFFFF`
- **Clean Minecraft-style bevel shading (no XOR diagonal stripes):**
  - Repeating 8×8 pixel-art micro-tiles with crisp top/left bevel highlight (+15–20% toward lightest ramp stop) and bottom/right hue-shifted shadow (-20% toward deepest ramp stop), plus subtle top-to-bottom light gradient across the active UV footprint (`y = 0..14`) so every cube face in `Badge3DModels` receives authentic directional bevel depth.
- **MC 26.3 `RenderTypes.eyes` calibration (`BlendFunction.TRANSLUCENT`, `depthWrite = false`):**
  - Unused tiles in `badges_3d_emissive.png` are transparent `(0, 0, 0, 0)`.
  - Primary emissive overlay tiles (cores, gems, dragon eye: `(1,0)`, `(3,0)`, `(1,1)`, `(3,1)`, `(2,2)`, `(2,3)`) use saturated luminous colors with **85–100% alpha (220–255)**.
  - Secondary emissive overlay tiles (crown bright gold `(1,2)`, blaze outer fire `(2,1)`, heart highlight `(3,2)`) use rich colors with **40–55% alpha (105–140)** so sunlit base shading remains crisp with no white blowout.
  - Single-pass effect tile `(3,3)` (`U_WHITE`) keeps high alpha **~92% (235)** with subtle bevel contrast so `haloRing`, `orbitRune`, and `sparkles` remain crisp over daytime clouds.
- **`badge_glow.png` (32×32):**
  - Pure white `(255, 255, 255)` with smooth radial alpha falloff `255 → 0` (`t^2.2`, zero at radius ≥ 1.0) so `RenderTypes.eyes` (`TRANSLUCENT`) produces a clean, soft tinted halo with zero black box artifact and zero white blowout on bright skies.

### 3.2 Geometry (`Badge3DModels.java`)
- Add `public static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath(NineLives.MOD_ID, "textures/entity/badge_glow.png");`.
- **`TIER_100` (Master Crown):**
  - Slightly recess the burgundy velvet dome (`-2.85..+2.85`, top lowered from `-0.2` to `+0.15`).
  - Extrude front/back rubies and side emeralds `0.55–0.75px` proud of the crown walls and frame each gem with a raised gold bezel (`0.35–0.45px` proud).
  - Step and sharpen corner & central spires (`+0.4–0.5px` extra finial relief) while keeping overall height inside existing `nametagLift()` clearance.
- **`HEARTKEEPER`:**
  - Deepen front/back sculpted bevel planes (`+0.6px` faceted center + recessed shadow core) and separate golden wings into distinctly Z-layered overlapping primary/secondary/covert feather boxes (wingspan still within `±5.8px` so `haloRing` at radius `7.6px` never clips).
- **`CHEATED_DEATH` (Totem of Undying):**
  - Add multi-layer sculptural relief: proud brow ridge (`+0.5px`), deeper sculpted nose & cheek planes, gold bezel framing recessed/extruded glowing emerald eyes, proud embossed crossed arms (`+0.6px`), Z-stepped multi-feather wings with emerald inlay pixels, and a stepped lower base.
- **`haloRing`:**
  - Increase segment cross-section from `0.9 × 0.8` to `1.45 × 1.35` px (length `5.2px`, radius `7.6px`) for clear silhouette readability against bright sky/clouds.

### 3.3 Render & VFX (`OverheadBadgeRenderLayer.java`)
- **Dynamic X/Z tilt:** apply `xRot = Mth.sin(t * 0.07f) * 5.5f` and `zRot = Mth.cos(t * 0.055f) * 4.5f` degrees to the model pose when `anim && effectiveSpin > 0f`; freeze at a subtle static 3/4 tilt (`4.0°` X, `-3.0°` Z) when static (`!anim || effectiveSpin == 0f`).
- **Billboard bloom halo (`glow == true`):**
  - Submitted **before** the 3D badge model (`collector.order(0)`, while `emissiveRoot` uses `collector.order(1)`), centered on the badge and offset slightly behind along the view axis (`-0.18f * worldScale`) so depth-testing against the opaque model naturally masks the glow behind the badge silhouette.
  - Faces the camera in world rendering using `Minecraft.getInstance().gameRenderer.getMainCamera().rotation()` after stripping the entity model rotation; faces the orthographic GUI camera cleanly in `InventoryScreen` portrait (`cur.m11() >= 0f`).
  - Rendered via `RenderTypes.eyes(Badge3DModels.GLOW_TEXTURE)` tinted in `rig.palette().primaryArgb()` with alpha `0x5C` (`92 / 255`).
- **Rising `SPARKLES`:**
  - 5 diamond-tilted sparkle cubes driven by cyclic lifecycle phase `life = ((t * 0.035f + i * 0.2f) % 1.0f + 1.0f) % 1.0f` when `spin`, or fixed staggered phases `(i * 0.2f + 0.35f) % 1.0f` when frozen (`!anim || effectiveSpin == 0f`).
  - Y offset rises smoothly from bottom (`+0.26f`) to top (`-0.30f`, since `-Y` is up in model space); scale smoothly follows `sin(life * PI)` envelope (`0 → max → 0`), and sparkles drift gently in orbit.

---

## 4. Constraints & Verification

- Zero new Java/mod dependencies (`build.gradle` untouched; Python tooling uses existing Pillow/numpy).
- Do not break `BadgeStyle`, `nametagLift()`, `ClientState`, `Showcase`, `NineLivesGameTests`, or `-Pvariant=server`.
- Verification gates:
  1. Python texture invariant tests (`tools/test_gen_textures.py`) pass.
  2. `./gradlew build` and `./gradlew build -Pvariant=server` exit 0.
  3. `./gradlew runGametestServer` passes all tests (including new VFX/model-helper tests).
  4. `./gradlew runShowcaseClient` runs cleanly and visual inspection of all generated screenshots confirms crisp bevels, rich extrusion, readable halo/bloom on bright daylight sky, and zero z-fighting or overexposure.
