**Everyone has exactly one heart.** Nine Lives is a Fabric mod for Minecraft 26.3 that
turns a survival world into a shared hardcore run: max health is locked at 1 HP, lives
are earned with advancements, spent on death, and can be given to friends.

## Downloads

| File | Where to install |
|---|---|
| `ninelives-1.1.0+mc26.3.jar` | Server **and every player**, or just `mods/` in singleplayer. Full interface included. |
| `ninelives-server-1.1.0+mc26.3.jar` | **Server only.** Vanilla clients can join: Tab, 3D particles, chat, action bar and title feedback. |

Requirements: Minecraft **26.3**, Fabric Loader **0.20.1+**, Fabric API, Java **25**.
Mod Menu is optional for the client settings screen.

## Highlights

- 1 HP cap with working absorption, golden apples and totems.
- 9 starting lives; death spends one; totems save you for free.
- 15-second respawn protection, cancelled by attacking.
- Zero lives → spectator until a life is transferred.
- Vanilla mode: +1 life per 10 advancements and per curated hard achievement.
- Blaze and Caves mode: +1 per 50 BACAP advancements and per super challenge, with
  automatic datapack installation from Modrinth (SHA-1 verified, no bundled datapack).
- RU/EN dark glass interface, HUD, toasts, particles and sounds.

## AI disclosure

This project is developed with AI assistance (Qoder). The author defines the design,
reviews every change, runs the game tests and verifies in-game behavior. See the
README for details.

## Changelog

### 1.1.0 — polish, bugfixes & visual effects

- **Critical fixes:** deterministic `AFTER_RESPAWN` phase ordering after Fabric data attachment copy; world-time (`LevelData#getGameTime()`) respawn protection with overflow clamp on join; fixed `NineLivesToast` vanishing immediately; fixed raw mode key in chat and pre-handshake prompt duplication; fixed self-damage stripping protection, BACAP super-challenge progress `%`, config sanitization, and left-handed HUD overlap.
- **3D world effects:** server-side particle effects (visible to modded and vanilla clients) for life gain, life loss, elimination, revival helix, 3D parabolic life-transfer arc, and respawn protection aura.
- **Visual overhaul:** upgraded textures (rounded progress fill with shimmer, radial vignette & halo, 4-corner panel filigree, HUD pill, gear/shield icons); styled HUD pill & shield bar; Last Life heartbeat vignette; 3s cinematic spectator intro collapsing to a sleek top banner; docked inventory pill tracking the recipe book; `LivesScreen` embers, counters, scroll fades, inline progress bars & Revive highlight; burgundy-gold `ConfigScreen` accessible via `⚙` in `LivesScreen` even without Mod Menu.

### 1.0.0 — first release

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
