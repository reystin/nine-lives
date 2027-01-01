# Overhead 3D Badges — Design Specification

Date: 2027-01-02
Mod: Nine Lives (Fabric, Minecraft 26.3, Java 25)
Status: Ready for approval

---

## 1. Intent & Why

Nine Lives already has 8 unlockable achievement badges (`Badge`: 5 progression tiers 20%–100% plus 3 special milestones: Heartkeeper, Dragon Slayer, Cheated Death). Today those badges only appear as 9×9 2D icons in the Tab list, the Players tab of `LivesScreen`, and brief unlock HUD floats.

Players want their equipped badge to be visibly celebrated directly in the 3D world as a **spinning 3D visual effect around/above the player's skin** — AND want to **customize its position and visual effects** (e.g., hovering above the head, orbiting around the head, floating above the right shoulder, or behind the back; choosing sparkles, halo ring, orbiting crystals, or clean model; tuning height, size, spin speed, and glow) so that **every friend on the server sees each player's badge styled the way its owner configured it**.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
- Render a distinct, authentic Minecraft-voxel 3D model for every one of the 8 badges in `Badge.java`, matching the approved visual style.
- Support **per-player synced 3D badge customization** (`BadgeStyle`) persisted in `PlayerData` and broadcast via `BadgesSyncPayload`, so other modded players on a multiplayer server see each player's chosen position, effect style, height offset, scale, spin speed, and glow.
- Support 4 position modes (`ABOVE_HEAD`, `ORBIT_HEAD`, `SHOULDER_RIGHT`, `BACK_HALO`), 4 effect styles (`SPARKLES`, `HALO_RING`, `ORBIT_RUNES`, `NONE`), plus continuous sliders for height offset, scale, spin speed, and an emissive glow toggle.
- Provide a clean 2-tab `ConfigScreen` (**Общие** / **3D-бейдж**) plus a quick **`3D`** button next to the badge picker in `LivesScreen` that jumps straight to the **3D-бейдж** tab.
- Keep global viewer controls in `NLClientConfig` (`overheadBadges` master switch, plus existing `animations` and `particles` toggles) so any player can reduce or turn off 3D badges on their own screen.
- Avoid overlapping multiplayer nametags by dynamically lifting the nametag whenever a player's badge sits above the head.
- Preserve strict separation between the `full` and `server`-only build variants (`-Pvariant=server`) and full backward compatibility with existing 1.2.0 worlds and configs.

### Non-Goals
- Server-side vanilla-visible fake entities (Display Entities / Armor Stands) for unmodded clients — the 3D rendering is purely client-side on modded clients (while the server persists and syncs `BadgeStyle` data cleanly for modded clients).
- Changing how badges are unlocked or switching active badges via `/ninelives badge`.
- Introducing external 3D model loader dependencies (GeckoLib, Blockbench runtime, etc.) — everything uses native Minecraft 26.3 `ModelPart` geometry and `SubmitNodeCollector`.

### Anti-Goals (what would make this a failure even if it compiles)
- **Nametag collision:** badge intersecting or covering the player's nametag in multiplayer, even when scaled up (`1.50×`) or shifted upward (`+0.60` blocks).
- **First-person obstruction:** badge parts, rings, or sparkles intruding into the player's first-person view.
- **Head-pitch or pose clipping:** badge swinging into the player's face when looking straight down, protruding forward out of the skull while swimming/elytra-flying, or clipping into 1-block crawl ceilings.
- **Stealth / privacy leak:** badge remaining visible on invisible players, spectators, or `OPTED_OUT` players, or rendering through walls (depth test must always stay enabled).
- **Untrusted packet values:** server accepting NaN/infinite/extreme scale or height values from malicious `SetBadgeStylePayload` packets.
- **Server-build breakage:** any client-only class or texture referenced from `src/main` causing `-Pvariant=server` to fail.
- **World migration breakage:** existing 1.2.0 `PlayerData` or `ninelives-client.json` failing to load cleanly.

---

## 3. Approaches Considered

### 3.1 Visual Style Approaches
Three visual directions were mocked up and compared side-by-side (`docs/superpowers/specs/assets/badge-3d-styles.jpg`):

1. **Option A — 8 Unique 3D Voxel Models + Orbiting Pixel Sparkles (Chosen as default):**
   - *Look:* Each badge is a custom multi-box Minecraft voxel 3D model with emissive accents and themed orbiting 3D pixel sparkles.
   - *Trade-offs:* More upfront modeling work (8 custom `ModelPart` hierarchies + atlas texture), but maximally iconic and native to Minecraft's voxel style.
2. **Option B — 3D Orbital Halo Ring + Mini Center Emblem (Incorporated as optional `HALO_RING` effect setting):**
   - *Look:* Segmented glowing 3D voxel halo ring rotating around the badge model.
3. **Option C — Extruded 3D Pixel Medallion in Gyroscopic Rings (Not chosen):**
   - *Look:* 9×9 Tab sprites extruded into a slab inside counter-rotating rings.

**User decision:** Approved **Option A** (8 unique 3D voxel models), with customizable effects (making `HALO_RING` and `ORBIT_RUNES` selectable alongside `SPARKLES` and `NONE`) and customizable position/scale/height/spin/glow.

Visual references stored alongside this spec:
- Style comparison (Option A selected; Option B's halo ring inspires `HALO_RING` effect): `docs/superpowers/specs/assets/badge-3d-styles.jpg`
- All 8 Nine Lives 3D badge models: `docs/superpowers/specs/assets/badge-3d-lineup.jpg`

### 3.2 Settings Scope Approaches
1. **Local-only client settings:** zero server changes, every viewer overrides how all players' badges look on their own screen.
2. **Server-synced per-player cosmetic style + local viewer master toggles (Chosen):** position, effect style, height offset, scale, spin speed, and glow are saved per player in `PlayerData` and synced to all modded clients, so friends see each player's personalized style, while each viewer keeps a local `overheadBadges` master switch (plus existing `animations` and `particles` overrides).

**User decision:** Chose **Server-synced per-player cosmetic style**.

---

## 4. Visual & Functional Specification

### 4.1 The 8 Unique 3D Voxel Badge Models
All 8 models are built as native Minecraft `ModelPart` hierarchies using `CubeListBuilder` and textured from a dedicated generated atlas (`src/client/resources/assets/ninelives/textures/entity/badges_3d.png`, plus a companion emissive texture `badges_3d_emissive.png` generated reproducibly by `tools/gen_textures.py`).

At `scale = 1.00×`, each model fits inside roughly a `0.42–0.50` block bounding width/height in world space, balanced cleanly against the 0.5-block-wide Minecraft player head:

1. **`tier_20` — Бронзовая искра (Bronze Spark):**
   - 3D 4-pointed compass-star voxel spark (tall vertical tapered spike + wide horizontal tapered arms + stepped diamond center, with beveled front/back Z-depth) in warm bronze/gold + bright emissive pale-gold central core.
   - Accent palette: warm bronze & pale gold (`0xFFE6A3`, `0xE89B4C`).
2. **`tier_40` — Изумрудный камень (Emerald Gem):**
   - 3D multi-stepped faceted octahedral emerald crystal (tapered upper/lower tiers and beveled center) with crisp dark-green edges and bright emissive emerald specular facet highlights.
   - Accent palette: vibrant emerald & mint (`0x50F290`, `0xB8FFD0`).
3. **`tier_60` — Аметистовый кристалл (Amethyst Crystal):**
   - 3D cluster of 4 angled amethyst shards rising from a dark crystal base (one tall central spire + 3 tilted flanking crystals at distinct yaw/pitch angles) with emissive lilac tips.
   - Accent palette: amethyst purple & bright lavender (`0xC98BFF`, `0xF0D4FF`).
4. **`tier_80` — Пламя ифрита (Blaze Flame):**
   - 3D layered voxel flame core (outer crimson-orange tongue cubes, mid amber-gold body, bright emissive cream-white inner core) + **3 miniature tilted golden blaze rods** orbiting around the flame core as animated child `ModelPart`s.
   - Accent palette: fiery orange & molten gold (`0xFF8C2A`, `0xFFE066`).
5. **`tier_100` — Корона Мастера (Master Crown):**
   - 3D hollow 4-sided golden royal crown: deep crimson-burgundy velvet inner dome, gold lower rim, crenelated 3-point-per-side royal spires, raised emissive ruby (front/back) and emerald (sides) voxel jewels, plus a thin floating emissive golden pixel halo ring hovering just above the spires.
   - Accent palette: bright royal gold & pale champagne (`0xFFD980`, `0xFFF4C8`).
6. **`heartkeeper` — Хранитель сердец (Heartkeeper):**
   - 3D chunky layered crimson-pink voxel heart (stepped pixel silhouette with beveled front/back depth and glossy pink highlight) + **2 spread golden voxel wings** hinged on left/right sides with a gentle smooth wing-flap animation when animations are enabled.
   - Accent palette: rose pink & warm gold (`0xFF7CA8`, `0xFFE09A`).
7. **`dragon_slayer` — Победитель Энда (Dragon Slayer):**
   - 3D miniature blocky Ender Dragon head: dark obsidian-charcoal cranium, stepped snout, hinged lower jaw (subtle slow breathing motion when animations are enabled), twin small purple-tipped horns/ears, and bright emissive neon magenta-purple eyes.
   - Accent palette: End magenta & deep violet (`0xE864FF`, `0x9B3CE8`).
8. **`cheated_death` — Обманувший смерть (Cheated Death):**
   - 3D miniature golden Totem of Undying: sculpted blocky head, brow, torso, lower body, outstretched stepped wings/arms, embossed gold shading, and bright emissive emerald-green eyes.
   - Accent palette: totem gold & resurrection emerald (`0xFFE27A`, `0x4DF08C`).

### 4.2 Synced Per-Player Customization (`BadgeStyle`)
Each player owns an immutable `BadgeStyle` stored in `PlayerData` (all values sanitized on read and on server receipt):

| Field | Type | Range / Values | Default | Description |
|---|---|---|---|---|
| `position` | `BadgeStyle.Position` | `ABOVE_HEAD`, `ORBIT_HEAD`, `SHOULDER_RIGHT`, `BACK_HALO` | `ABOVE_HEAD` | Where the 3D badge floats relative to the player |
| `effect` | `BadgeStyle.Effect` | `SPARKLES`, `HALO_RING`, `ORBIT_RUNES`, `NONE` | `SPARKLES` | Surrounding 3D visual effect |
| `heightOffset` | `float` | `[-0.30, +0.60]` (step `0.05` in UI) | `0.00` | Vertical offset in blocks |
| `scale` | `float` | `[0.60, 1.50]` (step `0.05` in UI) | `1.00` | Uniform 3D model + effect scale multiplier |
| `spinSpeed` | `float` | `[0.00, 2.50]` (step `0.25` in UI) | `1.00` | Rotation/orbit speed multiplier (`0.00` = static 3/4 angle) |
| `glow` | `boolean` | `true` / `false` | `true` | Full-bright emissive pass for eyes, gems, flame, halo, sparkles |

### 4.3 Position Modes, Motion & Nametag Clearance
All positions anchor to `PlayerModel.head`'s translation `(head.x / 16f, head.y / 16f, head.z / 16f)` inside `OverheadBadgeRenderLayer` **without** applying `head.xRot` / `head.zRot` pitch/roll tilt (so looking straight down/up never swings the badge into the face, while standing, walking, riding mounts/boats, and crouching carry it cleanly).

- **`ABOVE_HEAD` (Над головой):**
  - Center hovers at `y = -(0.50f + 0.30f + heightOffset)` blocks above the neck pivot (`-Y` is up in model space) with gentle sine bob (`±0.035` blocks).
  - Nametag lift: `AvatarRendererMixin` raises `state.nameTagAttachment` by `+Math.max(0.28, 0.52 * scale + Math.max(0.0, heightOffset))` blocks so the nametag always clears the badge cleanly regardless of `scale` or `heightOffset`.
- **`ORBIT_HEAD` (Орбита вокруг головы):**
  - Orbits around the head horizontally at radius `0.56` blocks (scaled slightly with `scale`), gentle `12°` orbital tilt, base height `y = -(0.30f + heightOffset)`. Orbit angular speed uses `spinSpeed` (when `spinSpeed == 0` or `animations == false`, parks neatly at the right-front 3/4 angle).
  - Nametag lift: `0` when `heightOffset <= 0.15`, otherwise `+(heightOffset - 0.15)` so a raised orbit still avoids overlapping the nametag.
- **`SHOULDER_RIGHT` (Над правым плечом):**
  - Hovers like a floating familiar just above and slightly behind the player's right shoulder (`±X` right-side offset ~`0.46` blocks, `y = -(0.14f + heightOffset)`, slightly back `z = +0.06` blocks) with gentle bob & Y-spin.
  - Nametag lift: `0` (clear of head/nametag).
- **`BACK_HALO` (За спиной):**
  - Hovers behind the upper back/head (`z = +0.46` blocks behind torso, `y = -(0.20f + heightOffset)`) with gentle bob & Y-spin — ideal for third-person (F5) visibility.
  - Nametag lift: `0` (clear of head/nametag).

**Horizontal / spin poses hidden (our call):**
In Minecraft 26.3, `AvatarRenderer.setupRotations` rotates the entire entity `PoseStack` by `-90°` (or `-90° - xRot`) during swimming, crawling, elytra flight, and riptide spin attacks. Therefore the badge renders **only in upright poses** (`Pose.STANDING` and `Pose.CROUCHING`, including riding boats/mounts) and is hidden — along with skipping any nametag lift — during `SLEEPING`, `SWIMMING`, `FALL_FLYING`, `SPIN_ATTACK`, `DYING`, or when `isVisuallySwimming()` / `isAutoSpinAttack()` / `isFallFlying()` is true.

### 4.4 Surrounding Effects & Emissive Rendering
Surrounding effects respect the viewer's `NLClientConfig.particles` toggle (when `particles == false`, surrounding effects are skipped and only the core 3D voxel model renders). Motion respects the viewer's `NLClientConfig.animations` toggle (when `animations == false`, rotation/orbit/bobbing/secondary animations freeze cleanly at an iconic 3/4 pose).

- **`SPARKLES` (Искры — default):** 4–5 small glowing 3D pixel cubes orbiting at staggered radii (`0.26–0.36` blocks scaled), heights (`±0.14` blocks), and phase speeds, gently pulsing in size, tinted in the badge's signature 2-color palette.
- **`HALO_RING` (Нимб + искры):** A segmented 3D voxel ring (8 beveled arc segments forming a crisp octagonal/circular halo tilted at `14°` and counter-rotating around the badge model in the badge's primary accent color) combined with subtle orbiting sparkles.
- **`ORBIT_RUNES` (Орбитальные кристаллы):** 3 miniature 3D faceted diamond-crystal voxel nodes orbiting on an inclined ring around the badge model, each spinning on its own axis in the badge's palette colors.
- **`NONE` (Без эффектов):** Clean 3D voxel badge model alone.
- **Emissive glow (`style.glow()`):**
  - Solid voxel body always renders with `RenderTypes.entityCutout(BADGES_3D_TEX)` and the entity's world `packedLight`.
  - When `style.glow() == true`, glowing details (eyes, gems, flame core, crown halo, star core) render a second pass with `RenderTypes.eyes(BADGES_3D_EMISSIVE_TEX)` at `LightTexture.FULL_BRIGHT` (and surrounding sparkles/halo/runes render full-bright emissive). When `style.glow() == false`, the emissive overlay pass is omitted and surrounding effects use normal world `packedLight`. Depth testing is always enabled (never visible through walls).

### 4.5 Visibility Rules & Edge Cases
A 3D badge renders on a target `Avatar` if and only if ALL of the following hold:
1. Local viewer is NOT in `OPTED_OUT` (`!ClientState.isModDisabled()`).
2. Local viewer's `NLClientConfig.get().overheadBadges` is `true`.
3. Target is NOT a spectator (`!avatar.isSpectator()`) and NOT invisible to the viewer (`!state.isInvisible && !state.isInvisibleToPlayer`).
4. Target is in an upright pose: `(avatar.getPose() == Pose.STANDING || avatar.getPose() == Pose.CROUCHING) && !avatar.isSleeping() && !avatar.isVisuallySwimming() && !avatar.isFallFlying() && !avatar.isAutoSpinAttack()`.
5. Target's synced completion state (`ClientState.tabStates.get(uuid)`) is NOT `OPTED_OUT`.
6. Target has a valid equipped `Badge` ID in `ClientState.tabBadges.get(uuid)` (with fallback to `ClientState.sync.activeBadge()` only for the local player when `tabBadges` has not yet populated).
7. First-person view: `AvatarRenderer` does not render the local player's body in 1st-person mode, so it is naturally invisible in 1st-person and visible in 3rd-person (F5) and to all other modded players.
8. **Distance culling (our call):** Skip rendering when `state.distanceToCameraSq > 48.0 * 48.0` (48 blocks).
9. **State hygiene:** Always write `state.setData(ACTIVE_BADGE, ...)` and `state.setData(BADGE_STYLE, ...)` (or `null`) on every `extractRenderState` call so reused `AvatarRenderState` instances never leak state between players.
10. **Inventory portrait (`InventoryScreen`) (our call):** Renders naturally in `InventoryScreen`; during `Showcase` visual verification, if default `ABOVE_HEAD` or user-customized offsets clip awkwardly against the small portrait frame, we clamp/suppress in GUI portrait cleanly.

### 4.6 UI & Settings Layout (`ConfigScreen` + `LivesScreen`)
- **`ConfigScreen` upgraded to 2 tabs** (`PANEL_W = 284`, `PANEL_H = 256`, fits comfortably even at 1080p GUI Scale 4 = 270px):
  - **Tab 1 — «Общие» (`General`):** Existing 5 toggles (`Индикатор на HUD`, `Анимации`, `Частицы`, `Цветная виньетка`, `Звуки`) + `Масштаб интерфейса` slider.
  - **Tab 2 — «3D-бейдж» (`3D Badge`):**
    - Row 1 (local viewer setting): **Показывать 3D-бейджи** `[ВКЛ / ВЫКЛ]` (`NLClientConfig.overheadBadges`).
    - Thin gold divider + label **«Свой стиль (видят все игроки)»** / **«Your style (visible to everyone)»** (interactive when in a world with Nine Lives synced and not `OPTED_OUT`; shows a muted note when opened from the title screen via Mod Menu):
      - Row 2 (cycle pill): **Положение** (`Над головой` / `Орбита` / `Плечо` / `За спиной`)
      - Row 3 (cycle pill): **Эффект** (`Искры` / `Нимб + искры` / `Кристаллы` / `Нет`)
      - Row 4 (toggle pill): **Свечение в темноте** (`ВКЛ` / `ВЫКЛ`)
      - Slider 1: **Высота** (`−0.30` .. `+0.60`, default `0.00`)
      - Slider 2: **Размер** (`0.60×` .. `1.50×`, default `1.00×`)
      - Slider 3: **Скорость вращения** (`0.00×` .. `2.50×`, default `1.00×`)
    - Footer buttons on Tab 2: **«Сбросить»** (resets synced `BadgeStyle` to `BadgeStyle.DEFAULT`) + **«Готово»**.
  - Live sync: clicking a cycle/toggle button, clicking Reset, or releasing/scrolling a slider sends `SetBadgeStylePayload` (C2S) immediately and updates local `ClientState` optimistically so the change is felt right away without waiting to close the screen.
- **`LivesScreen` quick entry & wording:**
  - Rename `ninelives.screen.badge_section` from `"Бейдж в Tab"` / `"Tab badge"` to `"Бейдж (Tab и 3D)"` / `"Badge (Tab & 3D)"` (and unlock message `"ninelives.msg.badge_unlocked"` to `"Открыт новый бейдж: %s"` / `"New badge unlocked: %s"`).
  - Add a compact **`3D`** customize button on the badge tray header in `LivesScreen` that opens `new ConfigScreen(this, ConfigScreen.Tab.BADGE_3D)` directly on the «3D-бейдж» tab and returns to `LivesScreen` on close.

---

## 5. Architecture & File Layout

### Shared / Server (`src/main/`, included in both `full` and `server` variants — zero client imports)
- `src/main/java/com/reystin/ninelives/core/BadgeStyle.java` — immutable record + `Position` & `Effect` enums + `DEFAULT`, `sanitized()`, `Codec<BadgeStyle>`, `StreamCodec<RegistryFriendlyByteBuf, BadgeStyle>`.
- `src/main/java/com/reystin/ninelives/core/PlayerData.java` — add `BadgeStyle badgeStyle` field (default `BadgeStyle.DEFAULT`, `optionalFieldOf("badge_style", BadgeStyle.DEFAULT)` in `CODEC`, `withBadgeStyle(...)`, backward-compatible constructors).
- `src/main/java/com/reystin/ninelives/core/LivesManager.java` — add `setBadgeStyle(ServerPlayer, BadgeStyle)` (rejects `OPTED_OUT`, sanitizes, persists attachment, calls `Net.syncTo` + `Net.broadcastBadges`).
- `src/main/java/com/reystin/ninelives/net/PayloadTypes.java` — add C2S `SetBadgeStylePayload(BadgeStyle style)`, add `BadgeStyle badgeStyle` to `SyncPayload`, add `Map<UUID, BadgeStyle> playerBadgeStyles` to `BadgesSyncPayload`.
- `src/main/java/com/reystin/ninelives/core/Net.java` & `ServerMessages.java` & `NineLives.java` — register `SetBadgeStylePayload`, handle C2S receiver on server, include `badgeStyle` in `buildSync` and `playerBadgeStyles` in `buildBadgesSync`.
- `src/main/java/com/reystin/ninelives/config/NLClientConfig.java` — add `public boolean overheadBadges = true;`.
- `src/main/resources/assets/ninelives/lang/ru_ru.json` & `en_us.json` — add keys for tabs, position/effect enum labels, sliders, glow toggle, reset button, offline hint, and updated badge section label.

### Client-Only (`src/client/`, automatically excluded from `-Pvariant=server`)
- `src/client/java/com/reystin/ninelives/client/ClientState.java` — add `tabBadgeStyles` map (`UUID -> BadgeStyle`), update `onBadgesSync` and `reset`, add helper `ownBadgeStyle()` (reading `sync.badgeStyle()` with fallback to `BadgeStyle.DEFAULT`).
- `src/client/java/com/reystin/ninelives/client/ClientNet.java` — add helper `sendBadgeStyle(BadgeStyle)` that sends `SetBadgeStylePayload` if connected and updates optimistic local state.
- `src/client/java/com/reystin/ninelives/client/render/`:
  - `BadgeRenderData.java` — `RenderStateDataKey<String> ACTIVE_BADGE` and `RenderStateDataKey<BadgeStyle> BADGE_STYLE`, plus visibility/pose resolution and nametag-lift calculator.
  - `Badge3DModels.java` — builds and caches all 8 baked `ModelPart` voxel models (solid + emissive + animated child parts) plus shared sparkle cube, segmented halo ring, and orbiting diamond rune `ModelPart`s and per-badge accent palettes.
  - `OverheadBadgeRenderLayer.java` — `RenderLayer<AvatarRenderState, PlayerModel>` registered via `LivingEntityRenderLayerRegistrationCallback.EVENT` in `NineLivesClient.onInitializeClient()`; handles all 4 position modes, all 4 effect styles, `scale`/`heightOffset`/`spinSpeed`/`glow`, and viewer `animations`/`particles` overrides.
- `src/client/java/com/reystin/ninelives/client/mixin/AvatarRendererMixin.java` (registered in `ninelives.client.mixins.json`) — hooks `AvatarRenderer.extractRenderState` to attach `ACTIVE_BADGE` + `BADGE_STYLE` and apply conditional `nameTagAttachment` lift.
- `src/client/java/com/reystin/ninelives/client/ui/ConfigScreen.java` — 2-tab layout (`Общие` / `3D-бейдж`), accepts optional initial tab, wires all local + synced 3D controls.
- `src/client/java/com/reystin/ninelives/client/ui/LivesScreen.java` — add compact `3D` button on badge tray header opening `ConfigScreen(this, Tab.BADGE_3D)`.
- `tools/gen_textures.py` → generates `src/client/resources/assets/ninelives/textures/entity/badges_3d.png` and `badges_3d_emissive.png`.

### Verification
- `NineLivesGameTests.java`:
  - `BadgeStyle` clamping/sanitization (NaN, Inf, out-of-range floats, unknown enum IDs).
  - `PlayerData.CODEC` backward-compatibility test (legacy JSON without `badge_style` loads `BadgeStyle.DEFAULT`).
  - `LivesManager.setBadgeStyle` persists sanitized style, blocks `OPTED_OUT`, and propagates into `Net.buildBadgesSync` & `ServerMessages.buildSync`.
  - `NLClientConfig` backward-compatibility test (old JSON without `overheadBadges` defaults to `true`).
- Both build variants verified: `./gradlew build` (`full`) AND `./gradlew build -Pvariant=server` (`server`).
- `Showcase.java` live visual verification: capture 3rd-person F5 screenshots showing 3D badges (different badges + position/effect combos) AND the new `ConfigScreen` «3D-бейдж» tab, then inspect every screenshot visually.

---

## 6. What Is Left to the Builder

- Exact UV coordinates, atlas resolution (`128×128` vs `64×64`), and individual box dimensions/offsets for the 8 voxel models (matching the silhouettes and palettes in `docs/superpowers/specs/assets/badge-3d-lineup.jpg`).
- Exact angular velocities, bobbing phase constants, wing-flap amplitude, halo tilt angle, and sparkle/rune orbital paths.
- Whether `InventoryScreen` portrait renders the badge cleanly or clamps/suppresses it if user-customized offsets clip against the portrait frame (decided during `Showcase` visual verification).
- Exact horizontal spacing of the `3D` button in `LivesScreen`'s badge tray header so long Russian/English badge names never collide with the button.
