![Nine Lives](docs/images/banner-ninelives.png)

# Nine Lives

[![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-3C8527?style=flat-square)](https://www.minecraft.net)
[![Fabric](https://img.shields.io/badge/loader-Fabric-DBD0B4?style=flat-square)](https://fabricmc.net)
[![Modrinth](https://img.shields.io/badge/Modrinth-ninelives-00AF5C?style=flat-square&logo=modrinth&logoColor=white)](https://modrinth.com/mod/ninelives)
[![License MIT](https://img.shields.io/badge/license-MIT-2F80ED?style=flat-square)](LICENSE)
[![AI-assisted](https://img.shields.io/badge/AI-assisted-8A2BE2?style=flat-square)](#ai-disclosure)

**Everyone starts with half a heart.** Max health is locked at 1 HP (unlocking 1 full
heart at 50% of advancements) — food, enchants, effects, attribute modifiers and
commands cannot raise it, while absorption, golden apples and totems work like vanilla.
Lives are earned with advancements, spent on death, and can be given to friends. At
zero lives you become a spectator until someone transfers a life to you.

A Fabric mod for **Minecraft 26.3** (Java 25, Fabric Loader 0.20.1+, Fabric API).

[Русская версия](#русская-версия)

## Screenshots

<table>
<tr>
<td width="50%"><img src="docs/images/en/ninelives_screen_overview.png" alt="Overview"></td>
<td width="50%"><img src="docs/images/en/ninelives_screen_advancements.png" alt="Advancements"></td>
</tr>
<tr>
<td><img src="docs/images/en/ninelives_completion_choice.png" alt="100% completion choice"></td>
<td><img src="docs/images/en/ninelives_tree_jump.png" alt="Smooth jump to Advancements tree"></td>
</tr>
</table>

## Features

- **Half-heart cap → 1 full heart at 50%.** Absorption hearts, golden apples and totems
  keep working like vanilla; Health Boost and all other `MAX_HEALTH` modifiers are
  stripped. Reaching **50% of active mode advancements** permanently unlocks 1 full
  heart (`2.0 HP`).
- **9 starting lives.** Death spends one life (a totem save does not). Lives never
  have an upper bound.
- **15 seconds of respawn protection**, cancelled early if you attack.
- **0 lives → spectator.** The only way back is a life transfer from another player.
- **Life transfer.** `/ninelives give` or the Players tab card UI; the giver always
  keeps at least one life, spectators can be revived.
- **Two advancement modes + native Nine Lives tab.**
  - **Vanilla:** +1 life per 10 advancements plus +1 for each of 13 curated hard
    advancements.
  - **Blaze and Caves (BACAP):** +1 per 50 BACAP advancements plus +1 for every super
    challenge, with automatic SHA-1 verified installation from Modrinth.
  - **Native `Nine Lives` advancements (`ninelives:*`):** 5 progress milestones
    (20/40/60/80/100%) + 3 thematic feats (*Share the Warmth*, *Second Wind*, *Cheated
    Death*) — counted toward your lives without inflating the mode's 100% denominator.
- **8 animated pixel Tab badges.** Unlock and equip 4-frame animated 9×9 badges in Tab
  and the Players list (20/40/60/80/100% tiers, *Heartkeeper*, *Dragon Slayer*,
  *Cheated Death*) via `LivesScreen` or `/ninelives badge <id|none>`. Vanilla clients
  see clean colored Unicode glyphs.
- **100% Completion Choice (per-player).** Completing 100% of active mode advancements
  opens a choice screen:
  - **Simple Mode (`off`):** Nine Lives turns OFF completely for you — full 20 HP, no
    HUD, overlays, keybinds, life rules, or bonuses.
  - **Master Half-Heart (`master`):** removes the lives limit (`∞`), returns to pure
    half-heart (`1.0 HP`), grants **Master's Aegis** (blocks 1 hit every 60s), **+12%
    movement & mining speed**, and the animated **Master Crown** badge.
  - Switchable anytime afterwards with `/ninelives mastery <master|off|active>`.
- **Smooth Advancements tree jump & Better Advancements integration.** Left-click any
  advancement in `LivesScreen` to smoothly pan to that node in the Advancements tree
  (vanilla or **Better Advancements**) with a 2.6s golden highlight ring, gold `♥`
  badges on hard/super-challenge nodes, and a quick `"Nine Lives"` return pill.
  Right-click opens the detail card.
- **Clean HUD & independent vignette toggle.** Compact stacked floating animations
  right above the HUD lives pill (replacing bulky corner toasts), dark glass
  burgundy-and-gold UI with RU/EN localization, live advancement search bar, in-game
  settings (`⚙` button or Mod Menu) with an independent **Color vignette** toggle,
  3D world particles and sounds.
- **Vanilla clients can join.** The server-only jar keeps every custom packet behind
  a handshake; players without the mod get Tab/chat/action bar feedback and 3D particles.

## Installation

Requirements: Minecraft **26.3**, Fabric Loader **0.20.1+**, Fabric API, Java **25**.
Mod Menu and Better Advancements are optional.

**Download:** [GitHub Releases](https://github.com/reystin/nine-lives/releases/latest) or [Modrinth](https://modrinth.com/mod/ninelives).

| Build | File | Where to install |
|---|---|---|
| Full (client + server) | `ninelives-1.2.0+mc26.3.jar` | Server **and every player**, or just `mods/` in singleplayer. Includes the whole interface. |
| Server-only | `ninelives-server-1.2.0+mc26.3.jar` | **Server only.** Vanilla clients join: Tab shows `♥12 · ★45 Name`, badge glyph, 3D world particles, chat, action bar and titles. |

Both builds come from the same source. The server jar physically excludes client
classes, client textures and the client mixin config.

## Commands

```
/ninelives get|info [player]              status & mode progress
/ninelives give <player> [amount]         transfer lives (giver keeps at least 1)
/ninelives badge <id|none>                equip or hide an unlocked Tab badge
/ninelives mastery [menu|master|off|active]  open 100% choice or switch mode (OP: + [player])
/ninelives progress [player] <0..100>        operator (grant/revoke mode advancements to %)
/ninelives set|add|reset <player> [n]     operator
/ninelives mode <vanilla|bc|clear>        operator (clear selects again)
/ninelives datapack status|install        operator
/ninelives config reload                  operator
```

## Configuration

Server: `config/ninelives.json` — advancements per life for both modes, hard list,
super challenges, BACAP tab root, respawn protection duration, default mode, server
message language (en/ru), download allow-list, vanilla fallback on install failure.

Client (full jar): `config/ninelives-client.json` — HUD, animations, particles,
**color vignette**, sounds, UI scale. Accessible via the `⚙` button or Mod Menu.

## Building

```bash
./gradlew build -Pvariant=full    # build/libs/ninelives-1.2.0+mc26.3.jar
./gradlew build -Pvariant=server  # build/libs/ninelives-server-1.2.0+mc26.3.jar
```

Development runs:

```bash
./gradlew runClient           # client with the mod
./gradlew runServer           # dedicated server
./gradlew runGametestServer   # 54 Fabric game tests (report: run/gametest-report.xml)
./gradlew runShowcaseClient   # auto screenshots of the UI (run/screenshots)
```

`tools/gen_textures.py` regenerates the in-game pixel-art textures and animated badge
spritesheets, and `tools/make_branding.py` renders the icon and banner. Neither is
packaged into the jar.

## AI disclosure

This project is developed **with AI assistance**. The author defines the design,
reviews every change, runs the game tests and verifies the in-game behavior.
AI-assisted tooling is disclosed here, in the repository topics and in the Modrinth
listing. Branding and textures are generated procedurally by the scripts above, not
by an image model.

## License

[MIT](LICENSE) © 2026 reystin.

---

## Русская версия

**Все игроки начинают с пол-сердца здоровья.** Максимум здоровья зафиксирован на 1 HP
(на 50% достижений открывается 1 целое сердце — 2 HP): еда, зачарования, эффекты,
модификаторы атрибутов и команды не могут его поднять, а поглощение, золотые яблоки и
тотемы работают как в ванили. Жизни зарабатываются достижениями, тратятся на смерть и
передаются другим игрокам. При нуле жизней игрок становится наблюдателем, пока ему не
передадут жизнь.

Fabric-мод для **Minecraft 26.3** (Java 25, Fabric Loader 0.20.1+, Fabric API).

### Установка

| Сборка | Файл | Куда ставить |
|---|---|---|
| Полная (клиент + сервер) | `ninelives-1.2.0+mc26.3.jar` | На сервер **и каждому игроку**. Включает весь интерфейс: экран жизней, HUD-плашку с компактными всплывающими анимациями, анимированные бейджи в Tab, прыжок в древо достижений (ванильное и Better Advancements), радиальные виньетки, 3D-частицы и настройки. В одиночной игре — просто в `mods` |
| Серверная | `ninelives-server-1.2.0+mc26.3.jar` | **Только на сервер.** У игроков ванильный клиент: Tab с жизнями и глифом бейджа, 3D-частицы в мире, чат, action bar, title |

Клиент без мода подключается к серверу с любой сборкой без ошибок и кика: все
кастомные пакеты шлются только клиентам с модом (handshake при входе).

### Новое в 1.2.0

- **Компактные HUD-анимации вместо угловых тостов:** аккуратные стекирующиеся чипы
  прямо над счётчиком жизней (`+1 ♥`, `−1 ♥`, `← Ник +1 ♥`, `50% → 1❤`, `Эгида!`) без
  разрывов и перекрытий.
- **Отдельная настройка «Цветная виньетка»** в настройках клиента (`⚙` / Mod Menu).
- **Интеграция с древом достижений и Better Advancements:** ЛКМ по достижению в
  `LivesScreen` плавно переносит камеру к узлу в ванильном древе или **Better
  Advancements** с золотой подсветкой (2.6 с); ПКМ открывает подробную карточку.
  Хардовые/супер-челленджи отмечены золотым `♥`, а в углу древа есть кнопка возврата
  «Nine Lives».
- **Веха 50% → 1 целое сердце (2 HP)** и **8 анимированных пиксельных бейджей в Tab**
  (20/40/60/80/100%, Хранитель сердец, Победитель Энда, Обманувший смерть) с выбором
  прямо на вкладке «Обзор» или через `/ninelives badge`.
- **Выбор на 100% достижений:** **Простой режим** (мод полностью отключается для
  игрока: 20 HP, без HUD, рамок, кнопок и бонусов) или **Мастер пол-сердца** (жизни
  `∞`, чистые 0.5❤, **Эгида Мастера** раз в 60 с, **+12% скорости бега и копания** и
  анимированная **Корона Мастера**). Переключается в любой момент командой
  `/ninelives mastery <master|off|active>`.
- **Собственная вкладка достижений `Nine Lives` (`ninelives:*`):** 5 вех (20–100%) и
  3 тематических достижения (*Поделиться теплом*, *Второе дыхание*, *Обмануть смерть*).
- **Поиск по достижениям** и сохранение вкладки/скролла при выходе из настроек.

### Команды

```
/ninelives get|info [игрок]                — статус и прогресс режима
/ninelives give <игрок> [кол-во]           — передать жизни (у отдающего остаётся ≥1)
/ninelives badge <id|none>                 — выбрать или скрыть бейдж в Tab
/ninelives mastery [menu|master|off|active] — открыть выбор 100% или сменить режим (OP: + [игрок])
/ninelives progress [игрок] <0..100>        — оператор (выдать/отозвать достижения режима до %)
/ninelives set|add|reset <игрок> [n]       — оператор
/ninelives mode <vanilla|bc|clear>         — оператор (clear — выбор заново)
/ninelives datapack status|install         — оператор
/ninelives config reload                   — оператор
```

### Конфиг

`config/ninelives.json` (сервер): число достижений на жизнь, хард-список,
супер-челленджи, корень вкладки BACAP, длительность защиты, режим по умолчанию, язык
серверных сообщений, разрешённые домены загрузки.

`config/ninelives-client.json` (клиент полной сборки): HUD, анимации, частицы,
цветная виньетка, звуки, масштаб интерфейса.

### Сборка и тесты

```bash
./gradlew build -Pvariant=full      # build/libs/ninelives-1.2.0+mc26.3.jar
./gradlew build -Pvariant=server    # build/libs/ninelives-server-1.2.0+mc26.3.jar
./gradlew runGametestServer         # 54 геймтестов Fabric
./gradlew runShowcaseClient         # автоскриншоты интерфейса
```

### Лицензия

[MIT](LICENSE) © 2026 reystin.
