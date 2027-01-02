<div align="center">

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hero_banner.png" alt="Nine Lives — Half a Heart. Nine Lives. Fabric 26.3" width="100%">

<br>

<a href="{{GITHUB}}"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/btn_github.png" alt="GitHub" height="34"></a>&nbsp;
<a href="{{GITHUB}}/releases/latest"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/btn_releases.png" alt="Releases" height="34"></a>&nbsp;
<a href="{{GITHUB}}/blob/main/publish/modrinth/changelog.md"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/btn_changelog.png" alt="Changelog" height="34"></a>&nbsp;
<a href="{{GITHUB}}/issues"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/btn_issues.png" alt="Issues" height="34"></a>

<br>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/divider.png" alt="" width="680">

</div>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_about.png" alt="About" height="32">

**Everyone starts with half a heart (`1 HP`).** Nine Lives is a Fabric mod for **Minecraft 26.3** that turns survival into a shared hardcore run: earn extra lives through advancements, permanently unlock **1 full heart (`2 HP`)** at 50%, revive fallen friends from Spectator mode, conquer 100% mastery, and show off customizable **3D voxel overhead badges** in multiplayer.

- **0.5❤ Cap → 1❤ at 50%:** Max health stays locked at `1 HP` until 50% of active mode advancements are completed; absorption, golden apples, and totems work like vanilla.
- **9 Starting Lives:** Death spends 1 life (totem save is free) and grants **15s respawn protection** (cancelled if you attack). At 0 lives you enter Spectator mode until a friend shares a life.
- **100% Completion Choice:** Choose **Simple Mode** (mod turns off completely — full 20 HP, zero UI or rules) or **Master Half-Heart** (`∞` lives, pure 0.5❤, rechargeable 60s **Master's Aegis** shield, `+12%` speed & mining, and the **Master Crown**).

<div align="center"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/divider.png" alt="" width="680"></div>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_features.png" alt="Features" height="32">

<div align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/features_en.png" alt="Nine Lives Features" width="100%">
</div>

<br>

- **Vanilla & Blaze and Caves (BACAP) + Native `Nine Lives` Tab:** `+1` life per 10 Vanilla advancements (+13 hard goals) or `+1` per 50 BACAP advancements (+super challenges). Missing BACAP datapacks prompt for explicit user consent before any SHA-1 verified Modrinth download.
- **Advancements Tree & Better Advancements Integration:** LMB on any goal in `LivesScreen` smoothly pans to that node with a pulsing golden ring; hard goals display gold `♥` markers, and both screens include a `"Nine Lives"` return pill.
- **Server-Only Compatibility:** Install `ninelives-server` on a server and vanilla clients connect with zero kicks, seeing Tab life counters, colored badge glyphs, 3D particles, chat, action bar, and titles.

<div align="center"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/divider.png" alt="" width="680"></div>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_badges.png" alt="3D Badges" height="32">

Unlock **8 custom badges** (`Bronze Spark`, `Emerald Gem`, `Amethyst Crystal`, living animated `Blaze Flame`, `Master Crown`, `Heartkeeper`, `Dragon Slayer`, and `Cheated Death`) — rendered as animated 9×9 Tab sprites and rotating 3D voxel models with soft bloom and night glow. Customize **4 positions** (`Above head`, `Orbit head`, `Shoulder`, `Behind back`), **4 effects**, height, scale, spin, and night glow — synced live across multiplayer.

<div align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/github-badges-showcase.jpg" alt="All 8 3D Voxel Badges" width="100%">
</div>

<br>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_gallery.png" alt="Gallery" height="32">

<p align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/gif/badge3d_movement.gif" alt="Sprint and jump movement demo with Master Crown 3D badge" width="49%">&nbsp;
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/gif/badge3d_orbit_walk.gif" alt="Twilight walk demo with Heartkeeper orbiting player head" width="49%">
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/gif/badge3d_flame_night.gif" alt="Animated living 3D Blaze Flame glowing at night" width="49%">&nbsp;
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/en/ninelives_config_3d.png" alt="3D Badge customization settings" width="49%">
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/badge3d_day_night_showcase.png" alt="All 8 3D badges compared in Daylight and Night" width="100%">
  <br>
  <sub>All 8 3D voxel badges in unedited Minecraft 26.3 <strong>Daylight (6000)</strong> and <strong>Midnight (18000)</strong>.</sub>
</p>

<div align="center"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/divider.png" alt="" width="680"></div>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_download.png" alt="Install & Commands" height="32">

| Build | File | Where to install |
|---|---|---|
| **Full** *(client + server)* | `ninelives-1.2.2+mc26.3.jar` | Server **and every player**, or `mods/` in singleplayer. Includes full UI, HUD, tree integration, and 3D badges. |
| **Server-only** | `ninelives-server-1.2.2+mc26.3.jar` | **Server only.** Physically excludes client classes/textures; vanilla clients join seamlessly. |

**Requirements:** Minecraft **26.3** · Fabric Loader **0.20.1+** · **Fabric API** · Java **25** (Optional: Mod Menu, Better Advancements).

```
/ninelives get|info [player]                status & active mode progress
/ninelives give <player> [amount]           transfer lives or revive spectator (keeps >= 1)
/ninelives badge <id|none>                  equip or hide an unlocked Tab & 3D badge
/ninelives badge give [player] <id|all>     operator: unlock one or all 8 badges
/ninelives mastery [menu|master|off|active] switch post-100% mode (OP can pass [player])
/ninelives progress [player] <0..100>       operator: grant/revoke mode advancements to %
/ninelives set|add|reset <player> [n]       operator: modify life count
/ninelives mode <vanilla|bc|clear>          operator: switch advancement mode
/ninelives datapack status|install          operator: check or install BACAP (explicit consent)
/ninelives config reload                    operator: reload config/ninelives.json
```

<div align="center"><img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/divider.png" alt="" width="680"></div>

<img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/hdr_ru_short.png" alt="По-русски" height="32">

<div align="center">
  <img src="https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/ui/features_ru.png" alt="Возможности Nine Lives на русском" width="100%">
</div>

<br>

**Все игроки начинают с пол-сердца здоровья** (на 50% достижений открывается целое сердце). Жизни зарабатываются достижениями в ванильном режиме или с датапаком **Blaze and Caves (BACAP)** (установка с Modrinth только после явного подтверждения), тратятся на смерть и передаются друзьям. В моде 8 настраиваемых **3D-бейджей над скином** с ночным свечением и живым анимированным огоньком 80%, интеграция с **Better Advancements** и серверная сборка (`ninelives-server`) для игры с ванильного клиента.

---

Source & issues: {{GITHUB}} · License: MIT  
<sub>Note: AI tools were used during development and for promotional banners. / Примечание: при разработке и создании части графики использовалась нейросеть.</sub>
