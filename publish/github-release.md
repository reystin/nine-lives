**Everyone starts with half a heart.** Nine Lives is a Fabric mod for Minecraft 26.3
that turns a survival world into a shared hardcore run: max health is locked at 1 HP
(unlocking 1 full heart at 50% of advancements), lives are earned with advancements,
spent on death, and can be given to friends — plus unlockable **3D voxel overhead
badges** you can customize and show off to everyone on the server.

## Downloads

| Build | File | Where to install |
|---|---|---|
| **Full** (client + server) | `ninelives-1.2.2+mc26.3.jar` | Server **and every player**, or `mods/` in singleplayer. Includes full UI, HUD, and 3D overhead badges. |
| **Server-only** | `ninelives-server-1.2.2+mc26.3.jar` | **Server only.** Vanilla clients join seamlessly with Tab lives, badge glyphs, 3D particles, chat, action bar, and titles. |

Requirements: Minecraft **26.3**, Fabric Loader **0.20.1+**, Fabric API, Java **25**.
Mod Menu and Better Advancements are optional.

## Highlights

- **Half-heart cap → 1 full heart at 50%** with working absorption, golden apples, and totems.
- **9 starting lives**; death spends one; totems save you for free; 15s respawn protection (cancelled on attack).
- **Zero lives → spectator** until a friend transfers a life.
- **Customizable 3D overhead badges:** all 8 unlockable badges render as custom rotating voxel 3D models with emissive glow, 4 placement modes (`Above head`, `Orbit head`, `Shoulder`, `Behind back`), 4 ambient effects (`Sparkles`, `Halo + sparkles`, `Orbiting crystals`, `None`), and live height/size/spin sliders synced across all players.
- **Native `Nine Lives` advancement tab** (20/40/60/80/100% + 3 feats) + **Vanilla** and **Blaze and Caves (BACAP)** modes (auto SHA-1 verified Modrinth install).
- **Per-player 100% completion choice:** **Simple Mode** (mod completely off) or **Master Half-Heart** (`∞` lives, 0.5❤, Master's Aegis, +12% speed & mining, Master Crown).
- **Smooth click-to-jump** into vanilla **Advancements** or **Better Advancements**, live search bar, compact HUD float animations, and an independent **Color vignette** toggle.

## Changelog

### 1.2.2 — Explicit BACAP download consent & Yami pixel-art page kit

- **Explicit Informed Consent for BACAP Downloads (Modrinth Safety Compliance):**
  - Removed automatic background BACAP downloading when selecting Blaze and Caves mode or joining a world with a missing datapack (`BacapInstaller.onModeActivated`, `BacapInstaller.ensureInstalled`).
  - Added an explicit consent confirmation screen (`DatapackDialogScreen.confirmScreen`, `DownloadProgressPayload.STAGE_PROMPT`, `DatapackInstallPayload`) displaying the download source (`modrinth.com`), SHA-1 hash verification, destination (`world/datapacks/`), a clickable Modrinth page link, and explicit **Download** / **Cancel** buttons (with clickable chat prompt for vanilla clients). No network download initiates until the user explicitly confirms or runs `/ninelives datapack install`.
  - Expanded Fabric GameTest suite to **66 passing tests** with `bacapModeActivationDoesNotAutoDownloadWithoutConsent`.

### 1.2.1 — 3D badge visual & VFX overhaul, animated 80% flame, night emissive fix & OP badge command

- **Complementary-Style 3D Badge Textures & Bloom (`tools/gen_textures.py`):**
  - Replaced linear shading with 5-tone hue-shifted palettes and crisp Minecraft-style bevels (`badges_3d.png`), alpha-graded emissive tiers (`badges_3d_emissive.png`), and a soft radial billboard glow halo (`badge_glow.png`) rendered behind glowing badges without blowing out over bright sky or clouds.
- **Deeper Multi-Layer 3D Models & Animated 80% Flame (`Badge3DModels`):**
  - Redesigned **Blaze Flame (`tier_80`)** into a living animated 3D teardrop flame (`selfLit = true`) with a breathing base, pulsing white-gold heart, swaying 3-step spire, 4 independent licking tongues, and 3 rising spiraling voxel embers.
  - Added multi-layer extrusions on **Master Crown** (protruding rubies/emeralds in raised gold bezels, recessed burgundy dome, stepped finials), **Heartkeeper** (sculpted facets & Z-stepped wings), and **Cheated Death** (framed emerald eyes, sculpted brow/wings), plus thicker, z-fighting-free halo ring segments.
- **Dynamic Motion, Rising Sparkles & Night Emissive Fix (`OverheadBadgeRenderLayer`):**
  - Fixed `ModelPart.isEmpty()` skipping child emissive cubes in Minecraft 26.3, restoring vivid full-bright night glow across all 8 badges (plus symmetrical night glow on both upper lobes of **Heartkeeper**).
  - Added gentle dynamic X/Z tilt, upward-drifting fading `SPARKLES` diamonds, clean freeze when `spinSpeed == 0`, and proper world-vs-GUI billboard orientation (including upside-down `Dinnerbone`/`Grumm` players).
- **New OP Command:** added `/ninelives badge give [player] <id|all>` (with RU/EN translations) to unlock any specific badge or all 8 badges for testing or server rewards.
- **Verification:** expanded Fabric GameTest suite to **65 passing tests** (`runGametestServer`) plus automated Python texture unit tests.

### 1.2.0 — 3D overhead badges, HUD floats, tree integration, milestones & 100% mastery

- **3D Overhead Badges & Synced Customization:**
  - Every unlocked badge now renders as a custom animated 3D voxel model (`Badge3DModels`) above or around the player's skin (visible in third-person, inventory preview, and to all modded players on multiplayer servers), complete with an emissive full-bright glow pass.
  - Added per-player `BadgeStyle` synced via server packets and persisted in `PlayerData`: **4 positions** (`Above head`, `Orbit head`, `Shoulder`, `Behind back`), **4 effects** (`Sparkles`, `Halo + sparkles`, `Orbiting crystals`, `None`), **Height** (`-0.30`..`+0.60`), **Size** (`0.60×`..`1.50×`), **Spin speed** (`0.00×`..`2.50×`), and **Glow in the dark** toggle.
  - Automatically lifts player nametags when needed so 3D badges never overlap names.
  - Upgraded `ConfigScreen` to a 2-tab layout (`General` / `3D Badge`) with a client-side `Show 3D badges` master switch (`overheadBadges` in `ninelives-client.json`) and a quick `3D` shortcut button on `LivesScreen`.
  - Expanded Fabric GameTest coverage to **61 passing tests** (`runGametestServer`).
- **Compact HUD animations (toasts removed):** replaced `NineLivesToast` corner popups with sleek stacked floating chips right above the HUD lives pill (`+1 ♥`, `−1 ♥`, `← Player +1 ♥`, `50% → 1❤`, `Aegis!`, unlocked badge).
- **Independent Color vignette setting:** added `colorVignette` toggle in `NLClientConfig` and `ConfigScreen`, separate from `particles`.
- **Vanilla & Better Advancements tree integration:** LMB on an advancement in `LivesScreen` smoothly pans the Advancements screen (or **Better Advancements**, zero hard dependency) to that node with a 2.6s pulsing golden highlight ring; RMB opens the detail modal (with a "Show in tree" button). Hard/super-challenge nodes display a gold `♥` badge, and both tree screens include a compact `"Nine Lives"` return pill.
- **50% Milestone & 8 Animated Tab Badges:** reaching 50% of active mode advancements permanently unlocks 1 full heart (`2.0 HP`). Added 8 four-frame animated 9×9 pixel badges (`tier_20`..`tier_100`, `heartkeeper`, `dragon_slayer`, `cheated_death`) rendered animated in Tab and `LivesScreen`, selectable on Overview or via `/ninelives badge <id|none>` (colored Unicode fallback for vanilla clients).
- **Per-player 100% Completion Choice:** reaching 100% opens `CompletionChoiceScreen` (and clickable chat buttons for vanilla clients): choose **Simple Mode** (`OPTED_OUT` — restores 20 HP and disables all UI, overlays, rules, particles, and bonuses) or **Master Half-Heart** (`MASTER_HALF_HEART` — infinite lives `∞`, pure 1 HP, rechargeable 60s **Master's Aegis** hit shield, `+12%` movement & mining speed, and animated **Master Crown** badge). Switchable anytime via `/ninelives mastery <master|off|active>`.
- **Native Custom Advancements (`ninelives:*`):** added dedicated `"Nine Lives"` advancement tab with 5 progress milestones (20/40/60/80/100%) and 3 feats (`share_heart`, `second_wind`, `cheated_death`), counted toward lives without inflating the active mode's 100% denominator.
- **QoL:** live search bar in `LivesScreen` Advancements tab, overall `%` & remaining count to 1❤ on Overview, preserved tab/scroll/search when returning from `ConfigScreen`, and fixed `fabricModJson` Gradle task caching on version bump.

### 1.1.0 — polish, bugfixes & visual effects

- Fixed `AFTER_RESPAWN` phase ordering, world-time respawn protection, self-damage protection removal, raw mode key in chat, toast timebase, `LivesScreen` scale tooltips, and left-handed HUD overlap.
- Added server-side 3D world particle effects, upgraded GUI textures, styled HUD pill & shield bar, Last Life heartbeat vignette, cinematic spectator intro & banner, docked inventory pill, and burgundy-gold `ConfigScreen`.

### 1.0.0 — first release

- 1 HP cap, 9 starting lives, 15s respawn protection, 0 lives spectator & transfer UI, Vanilla & BACAP modes with SHA-1 verified Modrinth auto-install, server-only build, RU/EN dark glass UI.
