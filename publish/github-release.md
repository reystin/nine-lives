**Everyone starts with half a heart.** Nine Lives is a Fabric mod for Minecraft 26.3
that turns a survival world into a shared hardcore run: max health is locked at 1 HP
(unlocking 1 full heart at 50% of advancements), lives are earned with advancements,
spent on death, and can be given to friends.

## Downloads

| File | Where to install |
|---|---|
| `ninelives-1.2.0+mc26.3.jar` | Server **and every player**, or just `mods/` in singleplayer. Full interface included. |
| `ninelives-server-1.2.0+mc26.3.jar` | **Server only.** Vanilla clients can join: Tab, badge glyphs, 3D particles, chat, action bar and title feedback. |

Requirements: Minecraft **26.3**, Fabric Loader **0.20.1+**, Fabric API, Java **25**.
Mod Menu and Better Advancements are optional.

## Highlights

- 1 HP cap (unlocks 1 full heart at 50%) with working absorption, golden apples and totems.
- 9 starting lives; death spends one; totems save you for free.
- 15-second respawn protection, cancelled by attacking.
- Zero lives → spectator until a life is transferred.
- Native `Nine Lives` advancement tab (20/40/60/80/100% + 3 feats) + Vanilla & Blaze and Caves modes (auto SHA-1 verified BACAP install).
- 8 animated 9×9 pixel Tab badges selectable in `LivesScreen` or `/ninelives badge`.
- Per-player 100% completion choice: **Simple Mode** (mod completely off) or **Master Half-Heart** (`∞` lives, 0.5❤, Master's Aegis, +12% speed & mining, Master Crown).
- Smooth click-to-jump into vanilla **Advancements** or **Better Advancements**, live search bar, compact HUD float animations, and an independent **Color vignette** toggle.

## Changelog

### 1.2.0 — HUD floats, tree integration, milestones, animated badges & 100% mastery

- **Compact HUD animations (toasts removed):** replaced `NineLivesToast` corner popups (and their 2-slot stacking gap) with sleek stacked floating chips right above the HUD lives pill (`+1 ♥`, `−1 ♥`, `← Player +1 ♥`, `50% → 1❤`, `Aegis!`, unlocked badge).
- **Independent Color vignette setting:** added `colorVignette` toggle in `NLClientConfig` and `ConfigScreen`, separate from `particles`.
- **Vanilla & Better Advancements tree integration:** LMB on an advancement in `LivesScreen` smoothly pans the Advancements screen (or **Better Advancements**, zero hard dependency) to that node with a 2.6s pulsing golden highlight ring; RMB opens the detail modal (with a "Show in tree" button). Hard/super-challenge nodes display a gold `♥` badge, and both tree screens include a compact `"Nine Lives"` return pill.
- **50% Milestone & 8 Animated Tab Badges:** reaching 50% of active mode advancements permanently unlocks 1 full heart (`2.0 HP`). Added 8 four-frame animated 9×9 pixel badges (`tier_20`..`tier_100`, `heartkeeper`, `dragon_slayer`, `cheated_death`) rendered animated in Tab and `LivesScreen`, selectable on Overview or via `/ninelives badge <id|none>` (colored Unicode fallback for vanilla clients).
- **Per-player 100% Completion Choice:** reaching 100% opens `CompletionChoiceScreen` (and clickable chat buttons for vanilla clients): choose **Simple Mode** (`OPTED_OUT` — restores 20 HP and disables ALL UI, overlays, rules, particles and bonuses) or **Master Half-Heart** (`MASTER_HALF_HEART` — infinite lives `∞`, pure 1 HP, rechargeable 60s **Master's Aegis** hit shield, `+12%` movement & mining speed, and animated **Master Crown** badge). Switchable anytime via `/ninelives mastery <master|off|active>`.
- **Native Custom Advancements (`ninelives:*`):** added dedicated `"Nine Lives"` advancement tab with 5 progress milestones (20/40/60/80/100%) and 3 feats (`share_heart`, `second_wind`, `cheated_death`), counted toward lives without inflating the active mode's 100% denominator.
- **QoL:** live search bar in `LivesScreen` Advancements tab, overall `%` & remaining count to 1❤ on Overview, preserved tab/scroll/search when returning from `ConfigScreen`, and fixed `fabricModJson` Gradle task caching on version bump.

### 1.1.0 — polish, bugfixes & visual effects

- Fixed `AFTER_RESPAWN` phase ordering, world-time respawn protection, self-damage protection removal, raw mode key in chat, toast timebase, `LivesScreen` scale tooltips, and left-handed HUD overlap.
- Added server-side 3D world particle effects, upgraded GUI textures, styled HUD pill & shield bar, Last Life heartbeat vignette, cinematic spectator intro & banner, docked inventory pill, and burgundy-gold `ConfigScreen`.

### 1.0.0 — first release

- 1 HP cap, 9 starting lives, 15s respawn protection, 0 lives spectator & transfer UI, Vanilla & BACAP modes with SHA-1 verified Modrinth auto-install, server-only build, RU/EN dark glass UI.
