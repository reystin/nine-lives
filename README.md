<div align="center">

<img src="docs/images/github-banner.jpg" alt="Nine Lives — Half a Heart. Nine Lives. Fabric Mod for Minecraft 26.3" width="100%">

<br>

**English** &nbsp;·&nbsp; [Русский](README.ru.md)

<br>

[![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-3C8527?style=flat-square)](https://www.minecraft.net)
[![Fabric](https://img.shields.io/badge/Fabric-0.20.1%2B-DBD0B4?style=flat-square)](https://fabricmc.net)
[![Java 25](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square)](https://adoptium.net)
[![Modrinth](https://img.shields.io/badge/Modrinth-ninelives-00AF5C?style=flat-square&logo=modrinth&logoColor=white)](https://modrinth.com/mod/ninelives)
[![GitHub Release](https://img.shields.io/github/v/release/reystin/nine-lives?style=flat-square&color=D4A017&label=release)](https://github.com/reystin/nine-lives/releases/latest)
[![GameTests](https://img.shields.io/badge/GameTests-65%20passing-2EA043?style=flat-square)](#building-from-source)
[![License MIT](https://img.shields.io/badge/license-MIT-2F80ED?style=flat-square)](LICENSE)
[![AI-assisted](https://img.shields.io/badge/AI--assisted-transparent-8A2BE2?style=flat-square)](#ai-disclosure)

<p>
  <strong>Everyone starts with half a heart.</strong><br>
  Earn lives through advancements, revive fallen friends, conquer 100% mastery,<br>
  and show off customizable <strong>3D voxel overhead badges</strong> in multiplayer.
</p>

<p>
  <a href="#how-it-works">How It Works</a> &nbsp;·&nbsp;
  <a href="#3d-overhead-badges">3D Badges</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#screenshots">Screenshots</a> &nbsp;·&nbsp;
  <a href="#installation">Installation</a> &nbsp;·&nbsp;
  <a href="#commands">Commands</a> &nbsp;·&nbsp;
  <a href="#building-from-source">Build</a>
</p>

</div>

---

## How It Works

| Rule | Behavior |
|---|---|
| **Half-Heart Cap → 1❤ at 50%** | Max health is locked at **0.5❤ (`1 HP`)** — food, enchants, effects, attribute modifiers, and commands cannot raise it, while absorption, golden apples, and totems work like vanilla. Completing **50%** of active mode advancements permanently unlocks **1 full heart (`2 HP`)**. |
| **9 Starting Lives** | Every player begins with **9 lives** and no upper cap. Death spends 1 life (a totem save is free) and grants **15s respawn protection** (cancelled early if you attack). |
| **0 Lives → Spectator & Revive** | At 0 lives you enter Spectator mode until another player transfers a life via `/ninelives give` or the **Players** tab UI. The giver always keeps at least 1 life. |
| **100% Completion Choice** | Reaching **100%** opens a per-player choice: **Simple Mode** (mod turns completely off — full 20 HP, no UI or rules) or **Master Half-Heart** (`∞` lives, pure 0.5❤, **Master's Aegis** hit shield every 60s, `+12%` movement & mining speed, and the **Master Crown**). Switchable anytime with `/ninelives mastery`. |

---

## 3D Overhead Badges

Unlock **8 custom badges** as you progress. Each badge renders both as a **4-frame animated 9×9 pixel sprite** in Tab / `LivesScreen` and as a **rotating 3D voxel model** with emissive glow floating above or around your skin — visible in third-person, inside your inventory preview, and to all modded players on multiplayer servers. Vanilla clients see clean colored Unicode glyphs in Tab.

<div align="center">
  <img src="docs/images/github-badges-showcase.jpg" alt="All 8 3D Voxel Overhead Badges in Nine Lives" width="100%">
  <br>
  <sub>All 8 unlockable 3D voxel models — top row: <strong>Bronze Spark · Emerald Gem · Amethyst Crystal · Blaze Flame</strong>; bottom row: <strong>Master Crown · Heartkeeper · Dragon Slayer · Cheated Death</strong>.</sub>
</div>

<br>

### Live Motion & Night Glow

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_movement.gif" alt="Live sprint and jump movement demo with Master Crown 3D badge"><br>
      <sub><strong>Live Movement &amp; Jump</strong> — Master Crown (100%) + Halo ring tracking sprints &amp; jumps</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_orbit_walk.gif" alt="Twilight walk demo with Heartkeeper orbiting player head"><br>
      <sub><strong>Twilight Walk &amp; 3D Orbit</strong> — Heartkeeper orbiting head + orbiting crystals</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_flame_night.gif" alt="Animated living 3D flame badge glowing at night"><br>
      <sub><strong>Blaze Flame (80%) at Night</strong> — Living animated 3D tongues, rising embers &amp; bloom</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_config_3d.png" alt="3D Badge customization tab in Nine Lives settings"><br>
      <sub><strong>3D Badge Settings</strong> — Server-synced style visible to everyone</sub>
    </td>
  </tr>
</table>

### All 8 Badges — Day &amp; Night In-Game

<div align="center">
  <img src="docs/images/badge3d_day_night_showcase.png" alt="All 8 3D overhead badges compared in Minecraft daylight and night" width="100%">
  <br>
  <sub>Unedited Minecraft 26.3 studio comparison of all 8 models in <strong>Daylight (6000)</strong> and <strong>Midnight (18000)</strong> — soft Complementary-style bloom and emissive glow stay crisp in both bright sky and pitch dark.</sub>
</div>

<br>

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_crown_halo.png" alt="Master Crown 3D badge with Halo ring above head"><br>
      <sub><strong>Master Crown (100%)</strong> — Above head + Halo ring</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_dragon_shoulder.png" alt="Dragon Slayer 3D badge perched on right shoulder"><br>
      <sub><strong>Dragon Slayer</strong> — Right shoulder + Sparkles</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_heart_runes.png" alt="Heartkeeper 3D badge with orbiting crystals"><br>
      <sub><strong>Heartkeeper</strong> — Above head + Orbiting crystals</sub>
    </td>
  </tr>
</table>

### Customization Options

Open settings via the `⚙` icon, the quick **`3D`** button on `LivesScreen`, or **Mod Menu**. Your personal style is saved in `PlayerData` and synced live to every player on the server:

| Setting | Options | Notes |
|---|---|---|
| **Position** | `Above head` · `Orbit head` · `Shoulder` · `Behind back` | Automatically lifts player nametags when needed so badges never overlap names |
| **Ambient Effect** | `Sparkles` · `Halo + sparkles` · `Orbiting crystals` · `None` | Tinted dynamically to match each badge's palette |
| **Fine Tuning** | Height (`-0.30`..`+0.60`) · Size (`0.60×`..`1.50×`) · Spin (`0.00×`..`2.50×`) | Setting spin to `0.00×` freezes rotation cleanly |
| **Glow in the dark** | `ON` / `OFF` | Full-bright emissive pass for crystal cores, gems, and eyes |
| **Show 3D badges** | Client-side `ON` / `OFF` | Master visibility toggle in `config/ninelives-client.json` (`overheadBadges`) |

### All 8 Unlockable Badges

| # | Badge | ID | Tab Glyph | 3D Voxel Model | How to Unlock |
|:-:|:---|:---|:---:|:---|:---|
| 1 | **Bronze Spark** | `tier_20` | `✦` | 4-pointed bronze compass star with glowing core | Complete 20% of mode advancements |
| 2 | **Emerald Gem** | `tier_40` | `◆` | Tilted faceted emerald crystal with bright gleam | Complete 40% of mode advancements |
| 3 | **Amethyst Crystal** | `tier_60` | `❖` | 5-shard purple amethyst geode cluster | Complete 60% of mode advancements |
| 4 | **Blaze Flame** | `tier_80` | `✹` | Living animated 3D voxel flame with dancing tongues & rising embers | Complete 80% of mode advancements |
| 5 | **Master Crown** | `tier_100` | `♛` | Gem-set golden crown with floating halo ring | Complete 100% of mode advancements |
| 6 | **Heartkeeper** | `heartkeeper` | `♥` | Crimson 3D heart with flapping golden wings | Revive a spectator or give 5 lives total |
| 7 | **Dragon Slayer** | `dragon_slayer` | `☠` | Ender Dragon head with breathing jaw & neon eyes | Defeat the Ender Dragon |
| 8 | **Cheated Death** | `cheated_death` | `⚡` | Golden Totem of Undying with emerald eyes | Survive with a Totem or earn a life on your last life |

---

## Features

- **Two Advancement Modes + Native `Nine Lives` Tab**
  - **Vanilla:** `+1` life per 10 advancements plus `+1` for each of 13 curated hard advancements.
  - **Blaze and Caves (BACAP):** `+1` per 50 BACAP advancements plus `+1` for every super challenge, with automatic SHA-1 verified download and installation from Modrinth.
  - **Native `ninelives:*` Advancements:** 5 progress milestones (20/40/60/80/100%) and 3 thematic feats (*Share the Warmth*, *Second Wind*, *Cheated Death*) that award lives without inflating the active mode's 100% denominator.
- **Advancements Tree & Better Advancements Integration**
  - **Left-click** any advancement in `LivesScreen` to smoothly pan to that node in vanilla **Advancements** or **Better Advancements** (zero hard dependency) with a 2.6s pulsing golden highlight ring.
  - **Right-click** opens the detail card; hard/super-challenge nodes display gold `♥` markers, and both tree screens include a compact `"Nine Lives"` return pill.
- **Dark Glass UI & Compact HUD**
  - Sleek stacked floating chips right above the HUD lives pill (`+1 ♥`, `−1 ♥`, `← Player +1 ♥`, `50% → 1❤`, `Aegis!`) instead of bulky corner toasts.
  - Dark burgundy-and-gold UI with full **EN / RU** localization, live advancement search bar, persistent tab/scroll state, independent **Color vignette** toggle, 3D world particles, and custom audio cues.
- **Seamless Vanilla Client Compatibility**
  - Every custom packet sits behind a join handshake — vanilla clients connect to any Nine Lives server with zero kicks and still receive Tab life counters (`♥12 · ★45 Name`), colored badge glyphs, 3D world particles, chat, action bar, and title prompts.

---

## Screenshots

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_screen_overview.png" alt="Nine Lives Overview screen"><br>
      <sub><strong>Overview</strong> — Lives, progress to 1❤, and Tab & 3D Badge picker</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_screen_advancements.png" alt="Nine Lives Advancements tab"><br>
      <sub><strong>Advancements</strong> — Hard list, closest goals, and live search</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_tree_jump.png" alt="Smooth jump to Advancements tree"><br>
      <sub><strong>Tree Jump</strong> — Smooth camera pan & golden highlight ring</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_inventory_button.png" alt="Inventory pill and 3D badge preview"><br>
      <sub><strong>Inventory</strong> — Docked lives pill & live 3D badge preview</sub>
    </td>
  </tr>
</table>

---

## Installation

**Requirements:** Minecraft **26.3** · Fabric Loader **0.20.1+** · **Fabric API** · Java **25**  
**Optional:** [Mod Menu](https://modrinth.com/mod/modmenu) · [Better Advancements](https://modrinth.com/mod/better-advancements)

**Download:** [GitHub Releases](https://github.com/reystin/nine-lives/releases/latest) &nbsp;·&nbsp; [Modrinth](https://modrinth.com/mod/ninelives)

| Build | JAR File | Where to Install |
|---|---|---|
| **Full** *(client + server)* | `ninelives-1.2.0+mc26.3.jar` | Server **and every player**, or `mods/` in singleplayer. Includes full UI, HUD, tree integration, and 3D overhead badges. |
| **Server-only** | `ninelives-server-1.2.0+mc26.3.jar` | **Server only.** Physically excludes all client classes, mixins, and textures. Vanilla clients join seamlessly with Tab, glyphs, particles, chat, action bar, and titles. |

---

## Commands

| Command | Access | Description |
|---|:---:|---|
| `/ninelives get\|info [player]` | All | Show lives, health tier, and active mode progress |
| `/ninelives give <player> [amount]` | All | Transfer lives to another player or revive a spectator (keeps ≥ 1) |
| `/ninelives badge <id\|none>` | All | Equip or hide an unlocked Tab & 3D badge |
| `/ninelives badge give [player] <id\|all>` | OP | Unlock a specific badge or all 8 badges for a player |
| `/ninelives mastery [menu\|master\|off\|active]` | All / OP | Open the 100% choice screen or switch mode (OP can pass `[player]`) |
| `/ninelives progress [player] <0..100>` | OP | Grant or revoke mode advancements to a target percentage |
| `/ninelives set\|add\|reset <player> [n]` | OP | Directly modify a player's life count |
| `/ninelives mode <vanilla\|bc\|clear>` | OP | Switch advancement mode (`clear` re-opens mode selection) |
| `/ninelives datapack status\|install` | OP | Check or auto-install the BACAP datapack from Modrinth |
| `/ninelives config reload` | OP | Reload `config/ninelives.json` without restarting |

---

## Configuration

<details>
<summary><strong>Server & Client config files</strong></summary>

<br>

- **Server (`config/ninelives.json`):** advancements per life for Vanilla and BACAP, hard advancement list, super challenges, BACAP tab root, respawn protection duration, default mode, server message language (`en` / `ru`), Modrinth download allow-list, and vanilla fallback on install failure.
- **Client (`config/ninelives-client.json`, full jar):** HUD indicator, floating animations, particles, independent **color vignette**, sounds, interface scale, and `overheadBadges` (master 3D badge toggle). All client options and synced 3D badge styles are editable in-game via `⚙` or Mod Menu.

</details>

---

## Building from Source

<details>
<summary><strong>Gradle builds, GameTests & asset tools</strong></summary>

<br>

```bash
# Release jars
./gradlew build -Pvariant=full      # build/libs/ninelives-1.2.0+mc26.3.jar
./gradlew build -Pvariant=server    # build/libs/ninelives-server-1.2.0+mc26.3.jar

# Development & verification
./gradlew runClient                 # Launch Minecraft client with Nine Lives
./gradlew runServer                 # Launch dedicated server
./gradlew runGametestServer         # Run all 65 Fabric GameTests (run/gametest-report.xml)
./gradlew runShowcaseClient         # Capture fresh UI & 3D badge screenshots (run/screenshots)
```

Asset generators (not packaged into the JARs):
- `tools/gen_textures.py` — procedurally generates the in-game pixel-art GUI textures, animated badge spritesheets, and 128×128 diffuse/emissive 3D badge atlases.
- `tools/make_branding.py` — generates the Modrinth icon and procedural banner.

</details>

---

## AI Disclosure

This project is developed **with AI assistance**. The author directs the design, reviews every change, runs the full Fabric GameTest suite, and verifies in-game behavior. AI-assisted tooling is disclosed here, in the repository topics, and on Modrinth.

- **In-game textures & 3D badge atlases** are generated procedurally by `tools/gen_textures.py` (no image model).
- **GitHub README showcase graphics** (`docs/images/github-banner.jpg` and `docs/images/github-badges-showcase.jpg`) are AI-generated promotional illustrations, presented alongside unedited in-game screenshots captured directly from Minecraft 26.3.

## License

[MIT](LICENSE) © 2026 reystin.
