# Overhead 3D Badges Visual Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade NineLives 3D overhead badge textures, voxel geometry relief, and rendering VFX in the Complementary Shaders — Reimagined aesthetic without breaking existing APIs, server builds, or automated tests.

**Architecture:** Rework procedural 4×4 atlas generation and add a 32×32 alpha-falloff radial glow sprite in `tools/gen_textures.py`, add extruded multi-layer boxes and a thicker `haloRing` in `Badge3DModels.java`, and add testable VFX helpers (dynamic tilt, rising sparkles, billboard bloom tint/orientation) in `OverheadBadgeRenderLayer.java`.

**Architecture Diagram:**

```mermaid
graph TD
    A["tools/gen_textures.py"] --> B["badges_3d.png (128x128 hue-shifted bevel)"]
    A --> C["badges_3d_emissive.png (128x128 alpha-graded)"]
    A --> D["badge_glow.png (32x32 radial alpha)"]
    B --> E["Badge3DModels.java (extruded Crown/Heart/Totem + thick haloRing)"]
    C --> E
    D --> F["OverheadBadgeRenderLayer.java"]
    E --> F
    F --> G["Billboard Bloom (order 0, RenderTypes.eyes)"]
    F --> H["Tilted Solid + Emissive Rig (cutout + eyes order 1)"]
    F --> I["Rising Sparkles / Thick Halo / Runes"]
```

**Tech Stack:** Java 25, Fabric 26.3 (`ModelPart`, `SubmitNodeCollector`, `RenderTypes`), Python 3 (`Pillow`, `numpy`), Fabric GameTest + Showcase visual verification.

**Spec:** [2027-01-02-badge-3d-visual-upgrade-design.md](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/2027-01-02-badge-3d-visual-upgrade-design.md)

## Global Constraints

- Zero new runtime or mod dependencies in `build.gradle`.
- Preserve `BadgeStyle`, `nametagLift()`, `ClientState`, `Showcase`, `NineLivesGameTests`, and `-Pvariant=server` server-only build cleanliness (zero client imports in `src/main`).
- All 3D textures must remain 128×128 (4×4 tiles of 32×32) for `badges_3d.png` and `badges_3d_emissive.png`, plus 32×32 for `badge_glow.png`.
- Emissive & bloom textures must be calibrated for Minecraft 26.3 `RenderTypes.eyes` (`BlendFunction.TRANSLUCENT`, `depthWrite = false`): transparent unused tiles, alpha-graded overlays, radial alpha falloff on `badge_glow.png`.
- All animations must freeze cleanly when `config.animations == false` or `style.spinSpeed() == 0f`.

## Review Focus

- **Bright sky & white clouds visibility:** `haloRing` and `badge_glow.png` bloom must remain readable without blowing out to solid white or creating dark square fringes against bright sky/clouds (`RenderTypes.eyes` translucent alpha calibration).
- **GUI portrait rendering (`InventoryScreen`):** billboard glow quad must not rotate sideways or occlude the player portrait when rendered via `GuiEntityRenderer` (`cur.m11() >= 0`).
- **Frozen / zero-spin state (`spinSpeed == 0` or `animations == false`):** dynamic tilt, rising sparkles, and wing/halo animations must freeze cleanly at readable non-zero scales/phases (never invisible `scale == 0`).
- **Box UV footprint & extrusion z-fighting:** extruded gems, bezels, feathers, and emissive `GLOW_PUSH` overlays must not overlap coplanar faces or exceed `±5.8px` horizontal clearance inside `haloRing` (`r = 7.6px`) or vertical `nametagLift()` clearance.
- **Server-only variant (`-Pvariant=server`):** any shared test helpers placed in `src/main` must have zero client imports, and client-only tests/assets must remain cleanly excluded from the server jar.

---

### Task 1: Hue-Shifted Bevel Textures, Alpha-Graded Emissive Atlas & Radial Bloom Sprite

**Files:**
- Create: `tools/test_gen_textures.py`
- Modify: `tools/gen_textures.py`
- Generate: `src/client/resources/assets/ninelives/textures/entity/badges_3d.png`, `src/client/resources/assets/ninelives/textures/entity/badges_3d_emissive.png`, `src/client/resources/assets/ninelives/textures/entity/badge_glow.png`

**Interfaces:**
- Produces:
  - `badges_3d.png` (128×128 RGBA, 4×4 grid of 32×32 tiles, opaque, hue-shifted bevelled pixel art, zero XOR diagonal striping)
  - `badges_3d_emissive.png` (128×128 RGBA, transparent `(0,0,0,0)` on non-emissive tiles, primary gems/cores alpha 220–255, secondary accents alpha 105–145, effect tile `(3,3)` alpha 225–245)
  - `badge_glow.png` (32×32 RGBA, white RGB `(255,255,255)`, center alpha ≥ 240, corners/edges alpha == 0, radially monotonic falloff)

- [ ] **Step 1: Write failing texture invariant tests in `tools/test_gen_textures.py`**

Create `tools/test_gen_textures.py` testing:
1. `test_badge_glow_radial_alpha`: `gen_textures.badge_glow()` exists, returns 32×32 RGBA, RGB is pure white `(255, 255, 255)` on all non-transparent pixels, center `(15,15)/(16,16)` alpha ≥ 240, all 4 corners and outer border `x in {0,31}` or `y in {0,31}` have alpha == 0, and mean alpha decreases monotonically with radius.
2. `test_emissive_alpha_grading_and_transparent_unused`: `badges_3d_atlases()` returns `(128,128)` RGBA pair where unused tiles `{(0,0),(2,0),(0,1),(0,2),(0,3),(1,3)}` have max alpha == 0 in emissive; primary emissive tiles `{(1,0),(3,0),(1,1),(3,1),(2,2),(2,3)}` have mean alpha in `[215, 255]`; secondary accent tiles `{(2,1),(1,2),(3,2)}` have mean alpha in `[100, 148]`; effect tile `(3,3)` has mean alpha in `[220, 248]`.
3. `test_diffuse_hue_shifting_and_bevel_direction`: on gold `(0,2)`, emerald `(2,0)`, and amethyst `(0,1)`:
   - shadows are genuinely hue-shifted (gold dark pixels have higher `R/G` warm ochre ratio than highlights; emerald dark pixels shift bluer `B/G` than midtones; amethyst dark pixels shift deeper indigo `B/R`);
   - active UV bevel direction: upper-left pixels of each 8×8 micro-tile (`lx==0 or ly==0`) are measurably brighter than lower-right pixels (`lx==7 or ly==7`) by ≥ 15%, AND top band (`y < 4`) is brighter than lower active band (`y in 8..13`);
   - no diagonal XOR stripe periodicity across every 2px diagonal (`abs(diagonal_autocorr) < 0.75`).

- [ ] **Step 2: Run test to verify it fails**

Run: `python -m unittest discover -s tools -p "test_*.py" -v`
Expected: FAIL (`AttributeError: module 'gen_textures' has no attribute 'badge_glow'`, unused emissive tiles have alpha 255, secondary emissives have alpha 255, bevel & hue-shift assertions fail).

- [ ] **Step 3: Implement hue-shifted beveled `_voxel_tile`, alpha-graded `badges_3d_atlases()`, and `badge_glow()` in `tools/gen_textures.py`**

Implement in `tools/gen_textures.py`:
- Clean 5-tone hue-shifted palettes `(deep, shadow, base, light, highlight)` for all 16 tiles matching the approved Nano Banana Complementary-Reimagined atlas.
- `_voxel_tile(ramp, pattern, seed, alpha_range=(255, 255))` generating crisp 8×8 Minecraft pixel-art material motifs (`metal`, `crystal`, `fire`, `scales`, `solid_glow`, `velvet_gem`, `white_accent`) with clean top-left bevel highlights (+15–20%), bottom-right hue-shifted shadows (-20%), and subtle top-to-bottom light gradient across the active cube UV zone (`y = 0..15`), completely replacing the XOR hash.
- `badges_3d_atlases()` producing transparent `(0,0,0,0)` base for `badges_3d_emissive.png` and alpha-graded emissive tiles matching Section 3.1 of the spec.
- `badge_glow()` producing a 32×32 pure-white radial alpha-falloff sprite (`t = clamp(1 - r, 0, 1)`, `alpha = round(t**2.2 * 255)`, exact 0 at border `r >= 1.0`).
- Save `badge_glow.png` to `ENTITY_OUT / "badge_glow.png"` and add it to the preview sheet in `main()`.

- [ ] **Step 4: Regenerate textures and run texture tests**

Run: `python tools/gen_textures.py; python -m unittest discover -s tools -p "test_*.py" -v`
Expected: `wrote ... textures` and ALL tests in `test_gen_textures.py` PASS. Visually inspect `badges_3d.png`, `badges_3d_emissive.png`, and `badge_glow.png`.

- [ ] **Step 5: Commit Task 1**

```bash
git add tools/gen_textures.py tools/test_gen_textures.py src/client/resources/assets/ninelives/textures/entity/badges_3d.png src/client/resources/assets/ninelives/textures/entity/badges_3d_emissive.png src/client/resources/assets/ninelives/textures/entity/badge_glow.png
git commit -m "art(client): upgrade 3D badge textures with Complementary hue-shifted bevels and radial bloom"
```

---

### Task 2: Extruded Multi-Layer 3D Geometry & Thicker Halo Ring (`Badge3DModels.java`)

**Files:**
- Modify: `src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java`
- Modify: `src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java` (if any shared invariants) — note: `Badge3DModels` is client-only (`src/client`), so verify structural geometry invariants (part bounds, wingspan clearance `< 6.0px`, `haloRing` thickness, `GLOW_TEXTURE` identifier) via compile + runtime check in `Showcase` / unit helper test! Wait: let's add a lightweight Java test verification or verify cleanly during `Showcase` and `build` + `build -Pvariant=server`.

**Interfaces:**
- Consumes: `badges_3d.png`, `badges_3d_emissive.png`, `badge_glow.png` from Task 1.
- Produces:
  - `Badge3DModels.GLOW_TEXTURE` (`Identifier`: `ninelives:textures/entity/badge_glow.png`)
  - Updated `buildTier100()`, `buildHeartkeeper()`, `buildCheatedDeath()`, and `buildHaloRing()` keeping all existing child part names (`crown`, `crown_halo`, `heart`, `left_wing`, `right_wing`, `left_wing_tip`, `right_wing_tip`, `totem`, `eyes`, `seg_0..7`) and animation contracts intact.

- [ ] **Step 1: Add geometry constants and compile-verified bounds/dimensions in `Badge3DModels.java`**

Wait — for TDD on client geometry constants (pure Java math constants that have zero MC runtime dependency or tested directly):
Add package-accessible constants `HALO_SEG_THICKNESS = 1.45f`, `HALO_SEG_HEIGHT = 1.35f`, `GLOW_TEXTURE` and write a small JUnit/Gradle or Python/Java verification check — or better, check if `test` sourceSet exists in `build.gradle`! (No `src/test` exists; all tests live in `NineLivesGameTests` which runs on the server.)
Let's keep all shared math/constants cleanly verifiable, and verify `Badge3DModels` with:
- Exact extruded dimensions per spec:
  - `TIER_100`: recessed dome `(-2.85, 0.15, -2.85, 5.7, 2.05, 5.7)`, raised gold bezels around all 4 gems (`±4.05` front/back & sides, `0.35–0.45px` proud), rubies extruded to `±4.40` (`0.60px` proud of wall), emeralds extruded to `±4.35` (`0.55px` proud of wall), taller stepped corner & central spires (`-2.7` corners, `-3.3` central finials, `crown_halo` at `-5.0f` — still comfortably inside `nametagLift()`!).
  - `HEARTKEEPER`: deeper sculpted front/back heart layers (outer silhouette Z `±1.2..1.4`, sculpted bevel plate `±1.85`, raised central facet `±2.15`, upper-left specular jewel highlight `±2.05`), plus multi-layer Z-stepped golden wings (base covert feather layer at `z=±0.55`, primary mid feathers at `z=±0.35`, outer bright tips at `z=±0.25`, lower secondary feathers offset slightly back `z=+0.15`, max outer reach `±5.8px` < `haloRing` inner radius `6.87px`).
  - `CHEATED_DEATH`: proud forehead brow ridge (`z=-1.95..+1.95`), sculpted cheek/face relief, deep extruded nose (`z=-2.25`), raised gold eye-frames flanking extruded glowing emerald eyes (`z=-2.05`), proud embossed crossed arms (`z=-2.10`), multi-layer Z-stepped wings (primary golden layer + offset rear feathers + subtle emerald accent inlays), and stepped flared pedestal base.
  - `haloRing`: 8 segments at `r = 7.6f` with cross-section `1.45f × 1.35f × 5.2f` (`addBox(-0.725f, -0.675f, -2.6f, 1.45f, 1.35f, 5.2f)`).
- Ensure zero coplanar overlap with `emissiveRoot` (`GLOW_PUSH = 0.03f` expands every emissive box cleanly outside its matching solid box, matching exact updated gem/eye coordinates!).

- [ ] **Step 2: Build both `full` and `server` variants to verify compilation**

Run: `./gradlew.bat compileJava compileClientJava; ./gradlew.bat build -Pvariant=server`
Expected: `BUILD SUCCESSFUL` for both.

- [ ] **Step 3: Commit Task 2**

```bash
git add src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java
git commit -m "feat(client): add multi-layer 3D badge extrusions and thicker halo ring"
```

---

### Task 3: Dynamic Tilt, Billboard Bloom & Rising Sparkles (`OverheadBadgeRenderLayer.java`)

**Files:**
- Create: `src/main/java/com/reystin/ninelives/core/BadgeVfxMath.java` (pure zero-client-dependency math helpers for dynamic tilt angles, rising sparkle phase/Y/scale, and glow ARGB tinting — testable directly in `NineLivesGameTests` AND cleanly usable by `OverheadBadgeRenderLayer` without leaking client classes into `-Pvariant=server`!)
- Modify: `src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java`
- Modify: `src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java`

**Interfaces:**
- Consumes: `Badge3DModels.GLOW_TEXTURE` from Task 2, `Badge3DModels.Palette`, `BadgeStyle`.
- Produces:
  - `BadgeVfxMath.tiltXDeg(float t, boolean animateTilt)` -> `float` (`sin(t * 0.07f) * 5.5f` when animated, `4.0f` when static)
  - `BadgeVfxMath.tiltZDeg(float t, boolean animateTilt)` -> `float` (`cos(t * 0.055f) * 4.5f` when animated, `-3.0f` when static)
  - `BadgeVfxMath.sparklePhase(float t, int index, int count, boolean animate, float spinSpeed)` -> `float` in `[0, 1)` (`(t * 0.035f + index * (1f / count)) % 1f` wrapped positive when `animate && spinSpeed > 0`, fixed staggered phase `(index * (1f / count) + 0.35f) % 1f` when frozen)
  - `BadgeVfxMath.sparkleYOffset(float phase)` -> `float` (`lerp(phase, +0.26f, -0.30f)`, rising bottom-to-top in `-Y = up` model space)
  - `BadgeVfxMath.sparkleScale(float phase)` -> `float` (`sin(phase * PI)` envelope in `[0, 1]`, smoothly appearing and disappearing)
  - `BadgeVfxMath.glowTintArgb(int primaryArgb, int alpha)` -> `int` (replaces alpha byte with clamped `alpha` while preserving RGB)

- [ ] **Step 1: Write failing GameTests for `BadgeVfxMath` in `NineLivesGameTests.java`**

Add `@GameTest public void badgeVfxMathTiltSparklesAndGlowTint(GameTestHelper helper)` verifying:
- `tiltXDeg` and `tiltZDeg` stay within `[-6.0f, 6.0f]` across ticks, vary over time when animated, and return constant subtle 3/4 tilt when frozen (`animateTilt == false`).
- `sparklePhase` stays strictly in `[0f, 1f)` even for negative or large `t`, advances monotonically with `t` when `animate && spinSpeed > 0`, and stays strictly frozen at staggered non-edge phases (so `sparkleScale > 0.25f` for frozen sparkles — never invisible!) when `spinSpeed == 0` or `!animate`.
- `sparkleYOffset` moves upward (`y(0.8) < y(0.2)` in `-Y = up` model space), and `sparkleScale` is `0` at phase `0.0` & `1.0` and peaks at `1.0` at phase `0.5`.
- `glowTintArgb(0xFFFFD980, 0x5C)` returns `0x5CFFD980` and clamps alpha to `[0, 255]`.

- [ ] **Step 2: Run compile / gametest to verify RED failure**

Run: `./gradlew.bat compileJava`
Expected: FAIL (`cannot find symbol: class BadgeVfxMath`).

- [ ] **Step 3: Implement `BadgeVfxMath.java` and wire `OverheadBadgeRenderLayer.java`**

1. Create `src/main/java/com/reystin/ninelives/core/BadgeVfxMath.java` implementing the exact signatures above (pure Java / `Math`, zero client imports).
2. Update `OverheadBadgeRenderLayer.java`:
   - Before rendering the 3D model, when `style.glow()` is `true`, call `submitBillboardGlow(poseStack, collector, rig.palette().primaryArgb(), scale)` at `collector.order(0)`:
     - Extract badge center `(cur.m30(), cur.m31(), cur.m32())` and world scale `Math.sqrt(cur.m00()^2 + cur.m01()^2 + cur.m02()^2)` from `poseStack.last().pose()`.
     - Build a clean billboard `PoseStack` at `(cx, cy, cz)`: if `cur.m11() < 0f` (3D world space), apply `Minecraft.getInstance().gameRenderer.getMainCamera().rotation()` and push `-0.22f * worldScale` along `-Z` (behind the model from camera); if `cur.m11() >= 0f` (GUI portrait in `InventoryScreen`), keep screen-facing orientation and push `-0.22f * worldScale` along `-Z`.
     - Submit a single CCW quad (`±0.58f * worldScale`) via `collector.order(0).submitCustomGeometry(billboard, RenderTypes.eyes(Badge3DModels.GLOW_TEXTURE), ...)` with RGB from `BadgeVfxMath.glowTintArgb(primaryArgb, GLOW_ALPHA)` (`GLOW_ALPHA = 0x5C`), `OverlayTexture.NO_OVERLAY`, `LightCoordsUtil.FULL_BRIGHT`, normal `(0, 0, 1)`.
   - Inside the model `pushPose()` (after `rotateDegrees(Axis.YP, modelYawDeg)`):
     - Apply dynamic tilt `boolean animateTilt = anim && effectiveSpin > 0f;`:
       `poseStack.rotateDegrees(Axis.XP, BadgeVfxMath.tiltXDeg(t, animateTilt));`
       `poseStack.rotateDegrees(Axis.ZP, BadgeVfxMath.tiltZDeg(t, animateTilt));`
   - In `submitSparkles(...)`:
     - Use `BadgeVfxMath.sparklePhase(t, i, count, anim, rate)`, `BadgeVfxMath.sparkleYOffset(life)`, and `BadgeVfxMath.sparkleScale(life)` (skip draw only if `scale < 0.02f`), keeping diamond tilt (`Axis.XP, 45f` and `Axis.ZP, 45f`) and gentle orbital drift.

- [ ] **Step 4: Run full build, server build, and GameTests**

Run: `./gradlew.bat build; ./gradlew.bat build -Pvariant=server; ./gradlew.bat runGametestServer`
Expected: All builds exit 0; all GameTests PASS (including `badgeVfxMathTiltSparklesAndGlowTint`).

- [ ] **Step 5: Commit Task 3**

```bash
git add src/main/java/com/reystin/ninelives/core/BadgeVfxMath.java src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java
git commit -m "feat(client): add dynamic tilt, billboard bloom halo, and rising sparkles VFX"
```

---

### Task 4: Showcase Visual Verification & Tuning

**Files:**
- Inspect generated screenshots in `run/` from `./gradlew.bat runShowcaseClient` (and verify no z-fighting, crisp bevels, readable `haloRing` and soft bloom against bright daylight sky/clouds, clean `InventoryScreen` portrait).

- [ ] **Step 1: Run Showcase Client**

Run: `./gradlew.bat runShowcaseClient`
Expected: Exits cleanly (code 0) and writes `ninelives_badge3d_crown_halo.png`, `ninelives_badge3d_dragon_shoulder.png`, `ninelives_badge3d_heart_runes.png`, `ninelives_inventory_button.png`, etc. in `run/screenshots/` (or `run/`).

- [ ] **Step 2: Visually inspect every 3D badge & inventory screenshot with `read_file`**

Check specifically:
- `TIER_100` Crown + `HALO_RING`: extruded rubies/emeralds & gold bezels, recessed dome, thick halo readable against clouds, soft warm gold bloom without white blowout, zero z-fighting.
- `DRAGON_SLAYER` + `SHOULDER_RIGHT` + `SPARKLES`: clean obsidian scales, neon magenta eyes, rising sparkles at varied heights/scales, soft violet bloom.
- `HEARTKEEPER` + `ORBIT_RUNES`: sculpted beveled rose heart, multi-layer gold wings, soft rose bloom, zero clipping.
- `InventoryScreen` portrait (`ninelives_inventory_button.png`): no sideways/clipped bloom quad artifact.
- If any visual defect appears (e.g., inverted quad culling, bloom too faint/strong, GUI billboard flipped), fix cleanly via TDD and re-run Showcase until spotless!
