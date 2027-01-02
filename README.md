<div align="center">

<img src="docs/images/ui/hero_banner.png" alt="Nine Lives — Half a Heart. Nine Lives. Fabric 26.3" width="100%">

<br>

<a href="https://modrinth.com/mod/ninelives"><img src="docs/images/ui/btn_modrinth.png" alt="Modrinth" height="34"></a>&nbsp;
<a href="https://github.com/reystin/nine-lives/releases/latest"><img src="docs/images/ui/btn_releases.png" alt="Releases" height="34"></a>&nbsp;
<a href="publish/modrinth/changelog.md"><img src="docs/images/ui/btn_changelog.png" alt="Changelog" height="34"></a>&nbsp;
<a href="#3d-overhead-badges"><img src="docs/images/ui/btn_badges.png" alt="3D Badges" height="34"></a>&nbsp;
<a href="https://github.com/reystin/nine-lives/issues"><img src="docs/images/ui/btn_issues.png" alt="Issues" height="34"></a>

<br>

**English** &nbsp;·&nbsp; [Русский](README.ru.md)

<br>

[![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-5A1E2C?style=flat-square&labelColor=170E13)](https://www.minecraft.net)
[![Fabric](https://img.shields.io/badge/Fabric-0.20.1%2B-B8863B?style=flat-square&labelColor=170E13)](https://fabricmc.net)
[![Java 25](https://img.shields.io/badge/Java-25-8C3246?style=flat-square&labelColor=170E13)](https://adoptium.net)
[![GitHub Release](https://img.shields.io/github/v/release/reystin/nine-lives?style=flat-square&color=D49A42&label=release&labelColor=170E13)](https://github.com/reystin/nine-lives/releases/latest)
[![GameTests](https://img.shields.io/badge/GameTests-66%20passing-3E7B4F?style=flat-square&labelColor=170E13)](#building-from-source)
[![License MIT](https://img.shields.io/badge/license-MIT-6E4B59?style=flat-square&labelColor=170E13)](LICENSE)

<br>

<img src="docs/images/ui/divider.png" alt="" width="680">

</div>

<a id="about"></a>
<img src="docs/images/ui/hdr_about.png" alt="About" height="32">

**Everyone starts with half a heart (`1 HP`).** Nine Lives turns a survival world into a shared hardcore adventure: earn extra lives through advancements, permanently unlock **1 full heart** at 50%, revive fallen friends from Spectator mode, conquer 100% mastery, and show off customizable **3D voxel overhead badges** in multiplayer.

| Rule | Behavior |
|---|---|
| **0.5❤ Cap → 1❤ at 50%** | Max health is locked at **0.5❤ (`1 HP`)** — food, enchants, effects, attribute modifiers, and commands cannot raise it, while absorption, golden apples, and totems work like vanilla. Reaching **50%** of active mode advancements permanently unlocks **1 full heart (`2 HP`)**. |
| **9 Starting Lives** | Every player starts with **9 lives** and no upper cap. Death spends 1 life (totem save is free) and grants **15s respawn protection** (cancelled early if you attack). |
| **0 Lives → Spectator & Revive** | At 0 lives you enter Spectator mode until a friend shares a life via `/ninelives give` or the **Players** tab UI. The giver always keeps at least 1 life. |
| **100% Completion Choice** | At **100%** each player chooses: **Simple Mode** (mod turns completely off — full 20 HP, no HUD or rules) or **Master Half-Heart** (`∞` lives, pure 0.5❤, **Master's Aegis** 60s shield, `+12%` movement & mining speed, and the **Master Crown**). Switchable anytime via `/ninelives mastery`. |

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="features"></a>
<img src="docs/images/ui/hdr_features.png" alt="Features" height="32">

<div align="center">
  <img src="docs/images/ui/features_en.png" alt="Nine Lives Features Overview" width="100%">
</div>

<br>

- **Vanilla & Blaze and Caves (BACAP) + Native `Nine Lives` Tab:** `+1` life per 10 Vanilla advancements (+13 curated hard goals), or `+1` per 50 BACAP advancements (+every super challenge) with an explicit consent prompt before any SHA-1 verified Modrinth datapack download. Native `ninelives:*` milestones (20/40/60/80/100% + 3 feats) award lives without inflating the active mode's 100% total.
- **Advancements Tree & Better Advancements Integration:** LMB on any goal in `LivesScreen` smoothly pans to that node in vanilla **Advancements** or **Better Advancements** (zero hard dependency) with a 2.6s pulsing golden ring; RMB opens details, hard nodes carry gold `♥` markers, and both tree screens include a `"Nine Lives"` return pill.
- **Dark Glass UI & Compact HUD:** Sleek stacked floating chips above the HUD lives pill (`+1 ♥`, `−1 ♥`, `50% → 1❤`, `Aegis!`), full **EN / RU** localization, live search bar, independent **Color vignette** toggle, 3D world particles, and custom sounds.
- **Seamless Vanilla Client Compatibility:** Every custom packet sits behind a join handshake — vanilla clients connect to a server-only jar with zero kicks and still see Tab life counters (`♥12 · ★45 Name`), colored badge glyphs, 3D world particles, chat, action bar, and titles.

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="3d-overhead-badges"></a>
<img src="docs/images/ui/hdr_badges.png" alt="3D Badges" height="32">

Unlock **8 custom badges** as you progress. Each badge renders both as a **4-frame animated 9×9 pixel sprite** in Tab / `LivesScreen` and as a **rotating 3D voxel model** with Complementary-style shading, soft radial bloom, and full-bright night emissive glow — visible in third-person, inside your inventory preview, and to all modded players on multiplayer servers.

<div align="center">
  <img src="docs/images/github-badges-showcase.jpg" alt="All 8 3D Voxel Overhead Badges in Nine Lives" width="100%">
  <br>
  <sub>Top row: <strong>Bronze Spark · Emerald Gem · Amethyst Crystal · Blaze Flame</strong> &nbsp;·&nbsp; Bottom row: <strong>Master Crown · Heartkeeper · Dragon Slayer · Cheated Death</strong></sub>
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
  <sub>Unedited Minecraft 26.3 studio comparison of all 8 models in <strong>Daylight (6000)</strong> and <strong>Midnight (18000)</strong>.</sub>
</div>

<br>

### Synced Customization & Unlock Table

Open settings via `⚙`, the quick **`3D`** button on `LivesScreen`, or **Mod Menu** — personal styles are saved in `PlayerData` and synced live to every player on the server:
- **Positions:** `Above head` · `Orbit head` · `Shoulder` · `Behind back` (auto-lifts nametags so badges never clip names)
- **Ambient Effects:** `Sparkles` · `Halo + sparkles` · `Orbiting crystals` · `None`
- **Fine Tuning:** Height (`-0.30`..`+0.60`), Size (`0.60×`..`1.50×`), Spin (`0.00×`..`2.50×`, `0.00×` freezes cleanly), and **Glow in the dark** (`ON` / `OFF`)

| # | Badge | ID | Tab | 3D Voxel Model | How to Unlock |
|:-:|:---|:---|:---:|:---|:---|
| 1 | **Bronze Spark** | `tier_20` | `✦` | 4-pointed bronze compass star with glowing core | Complete 20% of mode advancements |
| 2 | **Emerald Gem** | `tier_40` | `◆` | Tilted faceted emerald crystal with bright gleam | Complete 40% of mode advancements |
| 3 | **Amethyst Crystal** | `tier_60` | `❖` | 5-shard purple amethyst geode cluster | Complete 60% of mode advancements |
| 4 | **Blaze Flame** | `tier_80` | `✹` | Living animated 3D voxel flame with dancing tongues & rising embers | Complete 80% of mode advancements |
| 5 | **Master Crown** | `tier_100` | `♛` | Gem-set golden crown with floating halo ring | Complete 100% of mode advancements |
| 6 | **Heartkeeper** | `heartkeeper` | `♥` | Sculpted 3D heart with flapping golden wings | Revive a spectator or give 5 lives total |
| 7 | **Dragon Slayer** | `dragon_slayer` | `☠` | Ender Dragon head with breathing jaw & neon eyes | Defeat the Ender Dragon |
| 8 | **Cheated Death** | `cheated_death` | `⚡` | Golden Totem of Undying with emerald eyes | Survive with a Totem or earn a life on your last life |

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="screenshots"></a>
<img src="docs/images/ui/hdr_gallery.png" alt="Gallery" height="32">

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_crown_halo.png" alt="Master Crown 3D badge with Halo ring"><br>
      <sub><strong>Master Crown</strong> — Halo ring</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_dragon_shoulder.png" alt="Dragon Slayer 3D badge on right shoulder"><br>
      <sub><strong>Dragon Slayer</strong> — Right shoulder</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_heart_runes.png" alt="Heartkeeper 3D badge with orbiting crystals"><br>
      <sub><strong>Heartkeeper</strong> — Orbiting crystals</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_screen_overview.png" alt="Nine Lives Overview screen"><br>
      <sub><strong>Overview</strong> — Lives, progress to 1❤, and Tab &amp; 3D Badge picker</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_screen_advancements.png" alt="Nine Lives Advancements tab"><br>
      <sub><strong>Advancements</strong> — Hard list, closest goals, and live search</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_tree_jump.png" alt="Smooth jump to Advancements tree"><br>
      <sub><strong>Tree Jump</strong> — Smooth camera pan &amp; golden highlight ring</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_inventory_button.png" alt="Inventory pill and live 3D badge preview"><br>
      <sub><strong>Inventory</strong> — Docked lives pill &amp; live 3D badge preview</sub>
    </td>
  </tr>
</table>

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="installation"></a>
<img src="docs/images/ui/hdr_download.png" alt="Install & Commands" height="32">

**Requirements:** Minecraft **26.3** · Fabric Loader **0.20.1+** · **Fabric API** · Java **25**  
**Optional:** [Mod Menu](https://modrinth.com/mod/modmenu) · [Better Advancements](https://modrinth.com/mod/better-advancements)  
**Download:** [GitHub Releases](https://github.com/reystin/nine-lives/releases/latest) &nbsp;·&nbsp; [Modrinth](https://modrinth.com/mod/ninelives)

| Build | JAR File | Where to Install |
|---|---|---|
| **Full** *(client + server)* | `ninelives-1.2.2+mc26.3.jar` | Server **and every player**, or `mods/` in singleplayer. Includes full UI, HUD, tree integration, and 3D overhead badges. |
| **Server-only** | `ninelives-server-1.2.2+mc26.3.jar` | **Server only.** Physically excludes all client classes, mixins, and textures. Vanilla clients join seamlessly. |

<a id="commands"></a>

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
| `/ninelives datapack status\|install` | OP | Check or install the BACAP datapack from Modrinth (explicit user action) |
| `/ninelives config reload` | OP | Reload `config/ninelives.json` without restarting |

<a id="building-from-source"></a>

<details>
<summary><strong>Configuration, building from source &amp; test tools</strong></summary>

<br>

- **Server (`config/ninelives.json`):** advancements per life, hard list, super challenges, BACAP tab root, respawn protection duration, default mode, server language (`en`/`ru`), Modrinth allow-list, vanilla fallback.
- **Client (`config/ninelives-client.json`):** HUD indicator, animations, particles, independent **color vignette**, sounds, UI scale, and `overheadBadges` toggle.

```bash
# Release jars
./gradlew build -Pvariant=full      # build/libs/ninelives-1.2.2+mc26.3.jar
./gradlew build -Pvariant=server    # build/libs/ninelives-server-1.2.2+mc26.3.jar

# Verification
./gradlew runGametestServer         # Run all 66 Fabric GameTests (run/gametest-report.xml)
python -B -m unittest discover -s tools -p "test_*.py" -v
```

</details>

---

[MIT](LICENSE) © 2026 reystin.  
<sub>Note: AI tools were used to assist during development and promotional illustration creation; all code and tests are reviewed and verified in-game.</sub>
