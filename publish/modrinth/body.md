![Nine Lives](https://raw.githubusercontent.com/reystin/nine-lives/main/docs/images/banner-ninelives.png)

# Nine Lives

**Everyone starts with half a heart. Lives are earned with advancements, spent on death, and can be given to friends.**

Nine Lives is a Fabric mod for **Minecraft 26.3** that turns survival into a shared
hardcore run. Max health is locked at 1 HP (unlocking 1 full heart at 50% of
advancements), while absorption, golden apples and totems still work like vanilla.
Advancing earns extra lives; dying spends one; at zero lives you become a spectator
until someone transfers a life to you.

## Features

- **1 HP cap → 1 full heart at 50%** — food, enchants, effects (including Health
  Boost), attribute modifiers and commands cannot raise max health. Absorption, golden
  apples and totems work like vanilla; hitting 50% of active mode advancements unlocks
  1 full heart (`2.0 HP`).
- **9 starting lives**, no upper limit. A death spends one life; a totem save does not.
- **15 seconds of respawn protection**, cancelled early if you attack.
- **0 lives → spectator**, revived only by a life transfer from another player.
- **Life transfer** with a card UI. The giver always keeps at least one life.
- **Two advancement modes + native Nine Lives tab:**
  - **Vanilla:** +1 life per 10 advancements and +1 for each of 13 curated hard
    advancements.
  - **Blaze and Caves:** +1 life per 50 BACAP advancements and +1 per super challenge
    with automatic SHA-1 verified download from Modrinth.
  - **Nine Lives (`ninelives:*`):** 5 progress milestones (20/40/60/80/100%) + 3 feats
    (*Share the Warmth*, *Second Wind*, *Cheated Death*), counted toward lives without
    inflating the mode's 100% denominator.
- **8 animated 9×9 pixel Tab badges** — unlock and equip animated badges in Tab and
  the Players list via `LivesScreen` or `/ninelives badge`.
- **100% Completion Choice (per-player):** choose **Simple Mode** (mod turns off
  completely: 20 HP, zero UI/overlays/rules/bonuses) or **Master Half-Heart** (`∞`
  lives, pure 1 HP, **Master's Aegis** 60s shield, `+12%` movement & mining speed, and
  the animated **Master Crown** badge). Switch anytime with `/ninelives mastery`.
- **Advancements tree & Better Advancements integration:** LMB smoothly pans to any
  advancement node with a golden highlight ring, gold `♥` markers on hard/super
  challenges, and a `"Nine Lives"` return button; RMB opens details.
- **Clean dark-glass RU/EN UI** — compact floating HUD animations above the lives pill,
  independent **Color vignette** toggle, live advancement search bar, 3D world
  particles and sounds.
- **Vanilla clients can join** with the server-only jar: Tab lives & badge glyph, 3D
  particles, chat, action bar and titles.

## Which file to download?

| Build | File | Where to install |
|---|---|---|
| Full (client + server) | `ninelives-1.2.0+mc26.3.jar` | Server **and every player**, or just `mods/` in singleplayer. Includes the full interface. |
| Server-only | `ninelives-server-1.2.0+mc26.3.jar` | **Server only.** Players can use vanilla clients. |

Requirements: Minecraft **26.3**, Fabric Loader **0.20.1+**, Fabric API, Java **25**.
Mod Menu and Better Advancements are optional.

## Commands

```
/ninelives get|info [player]              status & mode progress
/ninelives give <player> [amount]         transfer lives (giver keeps at least 1)
/ninelives badge <id|none>                equip or hide an unlocked Tab badge
/ninelives mastery <master|off|active>    switch post-100% mode (OP can pass [player])
/ninelives set|add|reset <player> [n]     operator
/ninelives mode <vanilla|bc|clear>        operator
/ninelives datapack status|install        operator
/ninelives config reload                  operator
```

## Configuration

Server: `config/ninelives.json` — advancements per life, hard list, super challenges,
BACAP tab root, respawn protection, default mode, server messages language (en/ru),
download allow-list, vanilla fallback on install failure.

Client (full build): `config/ninelives-client.json` — HUD, animations, particles,
color vignette, sounds, UI scale.

## Links

- Source code and issues: {{GITHUB}}
- License: MIT

---

## По-русски

**Все игроки начинают с пол-сердца здоровья (на 50% достижений открывается целое
сердце). Жизни зарабатываются достижениями, тратятся на смерть и передаются друзьям.**

Fabric-мод для **Minecraft 26.3** с поддержкой ванильных достижений, **Blaze and Caves**
(автоустановка с Modrinth по SHA-1), **Better Advancements**, собственной вкладкой
достижений `Nine Lives` (20–100% + 3 особых испытания), 8 анимированными пиксельными
бейджами в Tab, плавным прыжком к узлу в древе достижений, компактными HUD-анимациями
вместо угловых тостов, отдельной настройкой цветной виньетки и выбором режима на 100%
(**Простой режим** — полное отключение мода — или **Мастер пол-сердца** с `∞` жизней,
Эгидой Мастера и `+12%` скорости и копания).

Серверная сборка (`ninelives-server`) позволяет играть с ванильным клиентом без
установки мода игроками. Лицензия MIT.
