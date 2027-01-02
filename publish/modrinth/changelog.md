## 1.2.2 — Explicit BACAP download consent, 3D badge overhaul & animated 80% flame

- **Explicit Informed Consent for BACAP Downloads:** Selecting Blaze and Caves mode or joining a world without the datapack no longer starts any automatic download. Modded hosts/operators see a dedicated confirmation dialog naming the Modrinth source, SHA-1 verification, and `world/datapacks/` destination with explicit **Download** and **Cancel** buttons (vanilla clients get a clickable chat confirmation prompt).
- **3D Badge Visual & Lighting Upgrade:** Upgraded `badges_3d.png` with 5-tone hue-shifted palettes and crisp Minecraft bevels, alpha-graded `badges_3d_emissive.png`, soft radial billboard glow halo (`badge_glow.png`), dynamic X/Z tilt, rising fading `SPARKLES` diamonds, thicker z-fighting-free halo rings, and deeper multi-layer extrusions on **Master Crown**, **Heartkeeper**, and **Cheated Death**.
- **Redesigned 80% Badge (`tier_80`):** Replaced the static lantern/rods with a living animated 3D teardrop flame with swaying tongues, pulsing golden-white core, and rising spiraling embers.
- **Night Emissive Fix:** Fixed `ModelPart.isEmpty()` ignoring child parts in Minecraft 26.3 so emissive glow renders properly at night across all 8 badges.
- **New OP Command:** Added `/ninelives badge give [player] <id|all>` to unlock one or all 8 badges.
- **Verification:** Expanded Fabric GameTest suite to **66 passing tests**.

## 1.2.1 — 3D badge visual & VFX overhaul, animated 80% flame & OP badge command

- **3D Badge Visual & Lighting Upgrade:** upgraded `badges_3d.png` with 5-tone hue-shifted palettes and crisp Minecraft bevels, alpha-graded `badges_3d_emissive.png`, soft radial billboard glow halo (`badge_glow.png`), dynamic X/Z tilt, rising fading `SPARKLES` diamonds, thicker z-fighting-free halo rings, and deeper multi-layer extrusions on **Master Crown**, **Heartkeeper**, and **Cheated Death**.
- **Redesigned 80% Badge (`tier_80`):** replaced the static lantern/rods with a living animated 3D teardrop flame with swaying tongues, pulsing golden-white core, and rising spiraling embers.
- **Night Emissive Fix:** fixed `ModelPart.isEmpty()` ignoring child parts in Minecraft 26.3 so emissive glow renders properly at night across all 8 badges.
- **New OP Command:** added `/ninelives badge give [player] <id|all>` to unlock one or all 8 badges.
- **Tests:** expanded Fabric GameTests to **65 passing tests**.

## 1.2.0 — HUD floats, tree integration, milestones, animated badges & 100% mastery

### UI & UX
- **Replaced corner toasts with compact HUD animations:** removed `NineLivesToast` (fixing the 2-slot stacking gap) and added sleek stacked floating chips right above the HUD lives pill (`+1 ♥`, `−1 ♥`, `← Player +1 ♥`, `50% → 1❤`, `Aegis!`, unlocked badge).
- **Independent Color vignette toggle:** added `colorVignette` in `NLClientConfig` and `ConfigScreen`, allowing players to disable colored screen-edge vignettes independently from particles.
- **Advancements tree jump & Better Advancements compat:** left-clicking an advancement in `LivesScreen` smoothly pans the Advancements screen (vanilla or **Better Advancements**, zero compile dependency) to that node with a 2.6s golden pulsing highlight ring; right-clicking opens the detail card (with a "Show in tree" button). Hard/super-challenge nodes display a gold `♥` corner badge, and both screens get a compact `"Nine Lives"` return pill.
- **LivesScreen polish:** added live search bar in the Advancements tab, overall `%` progress + remaining advancements to 1❤ on Overview, interactive animated Tab badge picker on Overview, animated badges & Master/Off statuses in the Players tab, and preserved tab/scroll/search state when returning from `ConfigScreen`.

### Gameplay & Progression
- **50% Milestone → 1 Full Heart:** completing 50% of active mode advancements permanently raises max health from `1.0 HP` (0.5❤) to `2.0 HP` (1 full heart).
- **8 Animated 9×9 Pixel Badges in Tab:** unlock and equip 4-frame animated badges (`tier_20`, `tier_40`, `tier_60`, `tier_80`, `tier_100`, `heartkeeper`, `dragon_slayer`, `cheated_death`) via `LivesScreen` or `/ninelives badge <id|none>` (colored Unicode glyphs for vanilla clients).
- **Per-player 100% Completion Choice:** reaching 100% presents a choice between **Simple Mode** (`OPTED_OUT`: restores 20 HP and turns OFF all Nine Lives UI, rules, overlays, particles and bonuses) and **Master Half-Heart** (`MASTER_HALF_HEART`: removes lives limit `∞`, returns to pure `1.0 HP`, grants rechargeable 60s **Master's Aegis** 1-hit shield, `+12%` movement & mining speed, and animated **Master Crown** badge). Switchable anytime via `/ninelives mastery <master|off|active>`.
- **Native Custom Advancements (`ninelives:*`):** added `"Nine Lives"` advancement tab with 5 progress milestones (20/40/60/80/100%) and 3 feats (`share_heart`, `second_wind`, `cheated_death`), counted toward lives without inflating the active mode's 100% denominator.

## 1.1.0 — polish, bugfixes & visual effects

### Bug fixes
- Fixed a Fabric API `AFTER_RESPAWN` event-phase ordering race where `PLAYER_DATA` had not finished copying on respawn (which could skip spectator elimination and respawn protection depending on mod load order), and ensured End return portals (`alive=true`) do not grant death protection.
- Fixed respawn protection persisting server-session `getTickCount()` instead of world `LevelData#getGameTime()`, preventing multi-hour invulnerability after a world restart; added overflow clamping on join and stopped granting protection when respawning at 0 lives.
- Fixed self-damage cancelling respawn protection.
- Fixed mode selection from the GUI broadcasting the raw translation key (`ninelives.mode.*`) and eliminated duplicate vanilla chat prompts sent to modded clients before handshake.
- Fixed `NineLivesToast` timebase mismatch (`System.currentTimeMillis()` vs `ToastManager` elapsed visibility ms) that caused toasts to vanish immediately, and hooked up life-transfer toasts.
- Fixed `LivesScreen` tooltip offset when `uiScale != 1`, out-of-viewport scroll clicks, empty-section scroll height, `Escape`/`O` key handling on modals, disabled state of the `−` button at `amount = 1`, and `ConfigScreen` scale slider initial label.
- Fixed HUD lives indicator colliding with the offhand slot for left-handed players, respected client config toggles across all animations/sounds, hardened `NLConfig` sanitization (preventing `/ by zero` in `/ninelives info` and crashes on invalid hard advancement IDs), and fixed BACAP super challenges showing `0%` until completion.
- Removed hardcoded macOS `org.gradle.java.home` from `gradle.properties`.

### Visuals & effects
- Added server-side 3D world particle effects visible to both modded and vanilla clients: golden ring & sparks on life gain, crimson/soul burst on life loss & elimination, golden revival helix, 3D parabolic golden particle arc on nearby life transfers, and a subtle orbiting shield aura during respawn protection.
- Upgraded GUI textures (`tools/gen_textures.py`): symmetrical 4-corner filigree panels, rounded progress bar fill with gold shimmer, smooth radial `vignette.png` & `halo.png`, burgundy-gold `hud_pill.png`, and pixel-art gear/shield icons.
- Reworked HUD into a burgundy-gold pill with micro-progress bar and shield countdown bar, smooth GPU-tinted radial vignettes (crimson loss, gold gain/revive, icy protection, subtle Last Life heartbeat at 1 life), Bezier flying transfer hearts with spark trail, and a 3-second cinematic spectator intro collapsing into a non-intrusive top spectator banner.
- Reworked inventory button into a compact docked pill anchored to the inventory window (tracks the recipe book dynamically, heart and count no longer overlap).
- Polished `LivesScreen` (ambient embers, adaptive heart halo, section completion counters, scroll fades, inline progress bars, pixel hearts & gold Revive button for eliminated players) and restyled `ConfigScreen` in the burgundy-gold theme with a `⚙` button directly in the `LivesScreen` header.

## 1.0.0 — first release

- 1 HP max-health cap with vanilla absorption, golden apples and totems.
- 9 starting lives; death spends one, totem saves do not.
- 15-second respawn protection, cancelled by attacking.
- Zero lives puts the player in spectator mode until a life is transferred.
- Life transfer UI; the giver always keeps at least one life.
- Vanilla advancement mode: +1 life per 10 advancements and per curated hard achievement.
- Blaze and Caves mode: +1 per 50 BACAP advancements and per super challenge.
- Automatic BACAP installation from Modrinth with SHA-1 verification, allow-listed
  domains, server-side download and no bundled datapack.
- Server-only build for vanilla clients (Tab, chat, action bar, title).
- RU/EN dark glass interface, HUD, toasts, particles and sounds.
