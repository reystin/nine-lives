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
