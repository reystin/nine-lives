<div align="center">

<img src="docs/images/ui/hero_banner.png" alt="Nine Lives — Пол-сердца. Девять жизней. Fabric 26.3" width="100%">

<br>

<a href="https://modrinth.com/mod/ninelives"><img src="docs/images/ui/btn_modrinth.png" alt="Modrinth" height="34"></a>&nbsp;
<a href="https://github.com/reystin/nine-lives/releases/latest"><img src="docs/images/ui/btn_releases.png" alt="Релизы" height="34"></a>&nbsp;
<a href="publish/modrinth/changelog.md"><img src="docs/images/ui/btn_changelog.png" alt="Изменения" height="34"></a>&nbsp;
<a href="#3d-бейджи-над-игроком"><img src="docs/images/ui/btn_badges.png" alt="3D-бейджи" height="34"></a>&nbsp;
<a href="https://github.com/reystin/nine-lives/issues"><img src="docs/images/ui/btn_issues.png" alt="Баги и идеи" height="34"></a>

<br>

[English](README.md) &nbsp;·&nbsp; **Русский**

<br>

[![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-5A1E2C?style=flat-square&labelColor=170E13)](https://www.minecraft.net)
[![Fabric](https://img.shields.io/badge/Fabric-0.20.1%2B-B8863B?style=flat-square&labelColor=170E13)](https://fabricmc.net)
[![Java 25](https://img.shields.io/badge/Java-25-8C3246?style=flat-square&labelColor=170E13)](https://adoptium.net)
[![GitHub Release](https://img.shields.io/github/v/release/reystin/nine-lives?style=flat-square&color=D49A42&label=release&labelColor=170E13)](https://github.com/reystin/nine-lives/releases/latest)
[![GameTests](https://img.shields.io/badge/GameTests-66%20passing-3E7B4F?style=flat-square&labelColor=170E13)](#сборка-и-тесты)
[![License MIT](https://img.shields.io/badge/license-MIT-6E4B59?style=flat-square&labelColor=170E13)](LICENSE)

<br>

<img src="docs/images/ui/divider.png" alt="" width="680">

</div>

<a id="как-это-работает"></a>
<img src="docs/images/ui/hdr_about_ru.png" alt="О моде" height="32">

**Все игроки начинают с пол-сердца (`1 HP`).** Nine Lives превращает выживание в общий хардкор: зарабатывайте жизни за достижения, на 50% навсегда открывайте **1 целое сердце**, оживляйте друзей из режима наблюдателя, покоряйте 100% мастерства и носите настраиваемые **воксельные 3D-бейджи** в мультиплеере.

| Правило | Описание |
|---|---|
| **0.5❤ → 1❤ на 50%** | Максимум здоровья зафиксирован на **пол-сердца (`1 HP`)** — еда, чары, эффекты, модификаторы и команды его не поднимают, а поглощение, золотые яблоки и тотемы работают как в ванили. На **50%** достижений активного режима навсегда открывается **1 целое сердце (`2 HP`)**. |
| **9 стартовых жизней** | Каждый начинает с **9 жизнями** без верхнего лимита. Смерть тратит 1 жизнь (спасение тотемом — бесплатно) и даёт **15 секунд защиты после возрождения** (сбрасывается при атаке). |
| **0 жизней → наблюдатель** | При нуле жизней игрок становится наблюдателем, пока друг не передаст жизнь через `/ninelives give` или вкладку **«Игроки»**. У дарящего всегда остаётся минимум 1 жизнь. |
| **Выбор на 100%** | Завершив **100%**, игрок выбирает путь: **Простой режим** (мод полностью отключается — 20 HP, без HUD и правил) или **Мастер пол-сердца** (`∞` жизней, чистые 0.5❤, **Эгида Мастера** раз в 60 с, `+12%` скорости бега и копания, **Корона Мастера**). Переключается через `/ninelives mastery`. |

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="возможности"></a>
<img src="docs/images/ui/hdr_features_ru.png" alt="Возможности" height="32">

<div align="center">
  <img src="docs/images/ui/features_ru.png" alt="Основные возможности Nine Lives" width="100%">
</div>

<br>

- **Ванильный режим, Blaze and Caves (BACAP) и вкладка `Nine Lives`:** `+1` жизнь за каждые 10 ванильных достижений (+13 хардовых) или `+1` за каждые 50 достижений BACAP (+супер-челленджи); перед любой загрузкой датапака с Modrinth мод спрашивает явное согласие и проверяет SHA-1. Достижения `ninelives:*` (20–100% + 3 испытания) дают жизни и не раздувают знаменатель 100%.
- **Прыжок в древо достижений и Better Advancements:** **ЛКМ** по цели в `LivesScreen` плавно переносит камеру в ванильном древе или **Better Advancements** (без жёсткой зависимости) с золотой подсветкой на 2.6 с; **ПКМ** открывает карточку, сложные цели отмечены золотым `♥`, а в древе есть кнопка возврата «Nine Lives».
- **Тёмный стеклянный UI и компактный HUD:** аккуратные всплывающие чипы над счётчиком жизней (`+1 ♥`, `−1 ♥`, `50% → 1❤`, `Эгида!`), локализация **RU / EN**, живой поиск, отдельная настройка **«Цветная виньетка»**, 3D-частицы и звуки.
- **Совместимость с ванильными клиентами:** все пакеты защищены handshake — игроки без мода свободно подключаются к серверной сборке и получают жизни и глиф бейджа в Tab (`♥12 · ★45 Name`), 3D-частицы, чат, action bar и title.

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="3d-бейджи-над-игроком"></a>
<img src="docs/images/ui/hdr_badges_ru.png" alt="3D-бейджи" height="32">

Открывайте **8 уникальных бейджей** по мере прохождения. Каждый бейдж работает и как **4-кадровый анимированный 9×9 спрайт** в Tab / `LivesScreen`, и как **вращающаяся воксельная 3D-модель** с объёмным шейдингом, мягким bloom и ночным emissive-свечением — её видно от третьего лица, в инвентаре и всем игрокам с модом на сервере.

<div align="center">
  <img src="docs/images/github-badges-showcase.jpg" alt="Все 8 воксельных 3D-бейджей Nine Lives" width="100%">
  <br>
  <sub>Верхний ряд: <strong>Бронзовая искра · Изумрудный камень · Аметистовый кристалл · Пламя ифрита</strong> &nbsp;·&nbsp; Нижний ряд: <strong>Корона Мастера · Хранитель сердец · Победитель Энда · Обманувший смерть</strong></sub>
</div>

<br>

### Живые гифки в движении и ночное свечение

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_movement.gif" alt="Демонстрация бега и прыжка с 3D-бейджем Корона Мастера"><br>
      <sub><strong>Движение и прыжки</strong> — Корона Мастера (100%) + Нимб плавно следует за игроком</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_orbit_walk.gif" alt="Закатная прогулка с орбитальным 3D-бейджем Хранитель сердец"><br>
      <sub><strong>Прогулка на закате и 3D-орбита</strong> — Хранитель сердец вращается вокруг головы + руны</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/gif/badge3d_flame_night.gif" alt="Анимированный 3D-огонёк 80% ночью"><br>
      <sub><strong>Пламя ифрита (80%) ночью</strong> — Живой анимированный огонёк, угольки и ночное свечение</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_config_3d.png" alt="Вкладка настройки 3D-бейджа в меню Nine Lives"><br>
      <sub><strong>Вкладка «3D-бейдж»</strong> — Стиль синхронизируется всем игрокам</sub>
    </td>
  </tr>
</table>

### Все 8 бейджей — День и Ночь в игре

<div align="center">
  <img src="docs/images/badge3d_day_night_showcase.png" alt="Сравнение всех 8 3D-бейджей днём и ночью в Minecraft" width="100%">
  <br>
  <sub>Живое сравнение всех 8 моделей в Minecraft 26.3 <strong>днём (6000)</strong> и <strong>ночью (18000)</strong>.</sub>
</div>

<br>

### Настройка стиля и список бейджей

Настройки открываются кнопкой `⚙`, быстрой кнопкой **`3D`** на `LivesScreen` или через **Mod Menu** (стиль сохраняется в `PlayerData` и синхронизируется всем игрокам):
- **Положение:** `Над головой` · `Орбита` · `Плечо` · `За спиной` (автоматически поднимает ник)
- **Эффект окружения:** `Искры` · `Нимб + искры` · `Кристаллы` · `Нет`
- **Тонкая подстройка:** Высота (`-0.30`..`+0.60`), Размер (`0.60×`..`1.50×`), Вращение (`0.00×`..`2.50×`, `0.00×` останавливает анимацию) и **Свечение в темноте** (`ВКЛ` / `ВЫКЛ`)

| # | Бейдж | ID | Tab | 3D-модель | Условие открытия |
|:-:|:---|:---|:---:|:---|:---|
| 1 | **Бронзовая искра** | `tier_20` | `✦` | 4-лучевая бронзовая звезда со светящимся ядром | Выполнить 20% достижений режима |
| 2 | **Изумрудный камень** | `tier_40` | `◆` | Гранёный наклонный кристалл изумруда | Выполнить 40% достижений режима |
| 3 | **Аметистовый кристалл** | `tier_60` | `❖` | Друза из 5 светящихся кристаллов аметиста | Выполнить 60% достижений режима |
| 4 | **Пламя ифрита** | `tier_80` | `✹` | Живой анимированный 3D-огонёк с танцующими языками пламени и угольками | Выполнить 80% достижений режима |
| 5 | **Корона Мастера** | `tier_100` | `♛` | Золотая корона с самоцветами и парящим нимбом | Выполнить 100% достижений режима |
| 6 | **Хранитель сердец** | `heartkeeper` | `♥` | Объёмное сердце с машущими золотыми крыльями | Оживить наблюдателя или передать 5 жизней |
| 7 | **Победитель Энда** | `dragon_slayer` | `☠` | Голова Дракона Края с живой челюстью и неоновыми глазами | Победить Дракона Края |
| 8 | **Обманувший смерть** | `cheated_death` | `⚡` | Золотой тотем бессмертия с изумрудными глазами | Спастись тотемом или заработать жизнь при 1 жизни |

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="скриншоты"></a>
<img src="docs/images/ui/hdr_gallery_ru.png" alt="Галерея" height="32">

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_crown_halo.png" alt="Корона Мастера с нимбом"><br>
      <sub><strong>Корона Мастера</strong> — Нимб</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_dragon_shoulder.png" alt="Победитель Энда на плече"><br>
      <sub><strong>Победитель Энда</strong> — На плече</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/en/ninelives_badge3d_heart_runes.png" alt="Хранитель сердец с рунами"><br>
      <sub><strong>Хранитель сердец</strong> — Кристаллы</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/ru/ninelives_screen_overview.png" alt="Экран Обзор Nine Lives"><br>
      <sub><strong>Обзор</strong> — Жизни, прогресс до 1❤ и выбор бейджа</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/ru/ninelives_screen_advancements.png" alt="Вкладка Достижения"><br>
      <sub><strong>Достижения</strong> — Список сложных целей, ближайшие и живой поиск</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/ru/ninelives_tree_jump.png" alt="Плавный переход в древо достижений"><br>
      <sub><strong>Переход в древо</strong> — Плавная камера и золотая подсветка узла</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/en/ninelives_inventory_button.png" alt="Кнопка жизней и 3D-бейдж в инвентаре"><br>
      <sub><strong>Инвентарь</strong> — Кнопка счётчика жизней и живой 3D-бейдж над скином</sub>
    </td>
  </tr>
</table>

<div align="center"><img src="docs/images/ui/divider.png" alt="" width="680"></div>

<a id="установка"></a>
<img src="docs/images/ui/hdr_download_ru.png" alt="Установка и команды" height="32">

**Требования:** Minecraft **26.3** · Fabric Loader **0.20.1+** · **Fabric API** · Java **25**  
**Опционально:** [Mod Menu](https://modrinth.com/mod/modmenu) · [Better Advancements](https://modrinth.com/mod/better-advancements)  
**Скачать:** [GitHub Releases](https://github.com/reystin/nine-lives/releases/latest) &nbsp;·&nbsp; [Modrinth](https://modrinth.com/mod/ninelives)

| Сборка | Файл JAR | Куда ставить |
|---|---|---|
| **Полная** *(клиент + сервер)* | `ninelives-1.2.2+mc26.3.jar` | На сервер **и каждому игроку**, или в `mods/` для одиночной игры. Включает весь интерфейс, HUD, древо достижений и 3D-бейджи. |
| **Серверная** | `ninelives-server-1.2.2+mc26.3.jar` | **Только на сервер.** Физически не содержит клиентских классов и текстур. Ванильные клиенты подключаются без мода. |

<a id="команды"></a>

| Команда | Права | Назначение |
|---|:---:|---|
| `/ninelives get\|info [игрок]` | Все | Показать жизни, порог здоровья и прогресс режима |
| `/ninelives give <игрок> [кол-во]` | Все | Передать жизни или оживить наблюдателя (остаётся ≥ 1) |
| `/ninelives badge <id\|none>` | Все | Выбрать или скрыть открытый Tab/3D-бейдж |
| `/ninelives badge give [игрок] <id\|all>` | OP | Выдать конкретный бейдж или все 8 бейджей игроку |
| `/ninelives mastery [menu\|master\|off\|active]` | Все / OP | Открыть меню 100% или сменить режим (OP может указать `[игрок]`) |
| `/ninelives progress [игрок] <0..100>` | OP | Выдать или отозвать достижения режима до нужного процента |
| `/ninelives set\|add\|reset <игрок> [n]` | OP | Изменить количество жизней игрока напрямую |
| `/ninelives mode <vanilla\|bc\|clear>` | OP | Сменить режим достижений (`clear` откроет выбор заново) |
| `/ninelives datapack status\|install` | OP | Проверить или установить датапак BACAP с Modrinth (по явному запросу) |
| `/ninelives config reload` | OP | Перезагрузить `config/ninelives.json` без перезапуска |

<a id="сборка-и-тесты"></a>

<details>
<summary><strong>Конфигурация, сборка из исходников и тесты</strong></summary>

<br>

- **Сервер (`config/ninelives.json`):** число достижений на жизнь, хард-список, супер-челленджи, корень вкладки BACAP, длительность защиты, режим по умолчанию, язык (`en`/`ru`), разрешённые домены.
- **Клиент (`config/ninelives-client.json`):** HUD, анимации, частицы, **цветная виньетка**, звуки, масштаб и `overheadBadges`.

```bash
# Релизные сборки
./gradlew build -Pvariant=full      # build/libs/ninelives-1.2.2+mc26.3.jar
./gradlew build -Pvariant=server    # build/libs/ninelives-server-1.2.2+mc26.3.jar

# Проверка
./gradlew runGametestServer         # 66 геймтестов Fabric (run/gametest-report.xml)
python -B -m unittest discover -s tools -p "test_*.py" -v
```

</details>

---

[MIT](LICENSE) © 2026 reystin.  
<sub>Примечание: при разработке и создании части промо-графики использовалась нейросеть; весь код и игровое поведение проверены автором и автотестами.</sub>
