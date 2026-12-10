# UI/UX-спецификация TicTacToe (FEAT-04)

Спека готова к механической реализации: всё, что видно на экране, задано значениями.
Функциональность, тексты состояний и `testTag` — контракт, он не меняется (раздел 11).

- **Ветка:** `feat/ui-ux-polish` (база `73821a2`, `main`).
- **Рамки:** Compose BOM `2024.09.03`, Material 3, `minSdk 26`; только
  `androidx.compose.material3`, `androidx.compose.foundation`, иконки — из
  транзитивного `material-icons-core`. Новых зависимостей нет.
- **Зона изменений:** `ui/TicTacToeScreen.kt`, `ui/theme/{Color,Theme,Typography}.kt`.

---

## 1. Направление и характер

### 1.1 Три направления (по одной строке)

1. **«Мягкий стол» (выбрано):** тёплая бумажная подложка, почти белая карточка поля с
   тонкой обводкой, индиговый X и розовый O, крупные скругления, один золотой акцент —
   спокойная настольная игра, к которой приятно прикасаться.
2. **«Неоновая аркада»:** тёмный фон, светящиеся X/O и сканлайны — эффектно на скриншоте,
   но противоречит сессии 1–3 минуты, убивает контраст мелкого текста и требует blur/glow.
3. **«Игрушечный пластилин»:** пастель, толстые 3–4 dp рамки, двойные тени — тепло и
   играбельно, но в тёмной теме нестабильно и на `fontScale 2.0` «толстые» контейнеры
   съедают поле.

### 1.2 Выбор

**Вариант 1 «Мягкий стол».** Ощущение одной фразой: **«спокойная бумажная настольная
партия, в которой всё на своих местах»**.

Почему он, а не 2 и 3:

- игра идёт 1–3 минуты и одним пальцем: нужен тихий фон и один главный акцент, а не
  соревнование с интерфейсом;
- в игре уже есть своя идентичность — `X`/`O` и линия победы. Оформление их **не
  перерисовывает**: X остаётся двумя штрихами, O — кольцом, линия победы — толстой
  линией цвета победителя; меняются только токены цвета, поверхности и ритм;
- вариант 3 взят не целиком, а как «мягкость»: радиусы 12–20 dp, мягкое нажатие,
  отсутствие резких теней. Толстые рамки и двойные тени отброшены.

### 1.3 Что взято из навыка `ui-ux-pro-max` и почему

| Источник в навыке | Что взято | Почему подходит игре 3×3 на одном экране |
| :--- | :--- | :--- |
| `products.csv` #120 **Casual Puzzle Game** | связка стилей **Claymorphism + Vibrant & Block-based**, вторичные Micro-interactions; акцент на «satisfying animations» | короткая казуальная сессия: важны тактильность нажатия и один короткий «вознаграждающий» момент (символ + линия победы), а не сложная навигация |
| `styles.csv` #9 **Claymorphism** | радиусы 16–24 → **12–20 dp**, «soft press 200 ms», мягкие поверхности | один палец, крупные цели; но толстые 3–4 dp рамки и double shadows **не берём**: они съедают поле и хуже держат тёмную тему |
| `styles.csv` #6 **Vibrant & Block-based** | крупная типографика hero, тайминги 200–300 мс | главный элемент экрана — индикатор хода; крупный заголовок читается с расстояния вытянутой руки |
| `colors.csv` #120 **Casual Puzzle Game** (pink `#EC4899`, violet `#8B5CF6`, reward gold `#F59E0B`, bg `#FDF2F8`, fg `#0F172A`) | идея «фиолетовый + розовый + золотое вознаграждение» | X/O уже различаются цветом; золото даёт третий, «наградной» акцент (выбранный чип) и не конкурирует с X/O. Значения **затемнены** до порога 4.5:1 (раздел 2) |
| `typography.csv` #71 **Claymorphism Mobile (Nunito + DM Sans)** и #6 **Playful Creative** | шкала 22/28 для чисел, 16/24 для body, крупный вес (700–800) для заголовков | шрифты только системные → `FontFamily.SansSerif` (Roboto); из пары берём **ритм и вес**, а не гарнитуру |
| `ux-guidelines.csv` #37 **Color Only**, #22 **Touch Target Size** (Android 48 dp), #23 **Touch Spacing** (8 dp), #9 **Reduced Motion**; `app-interface.csv` #28 **Safe Area Insets**, #29 **Light/Dark Contrast** | инвариант «не только цветом», 48 dp, зазоры 8 dp, reduced motion, edge-to-edge | казуальная игра для любого возраста, один палец, крупный системный шрифт, обе темы |

Отступления от навыка (осознанные): берём системные шрифты вместо Google Fonts (нельзя
добавлять зависимости), не берём неон/градиенты/glow (контраст и стоимость), не берём
бесконечные shimmer-анимации (ломают `waitForIdle` в Compose-тестах, раздел 7).

---

## 2. Дизайн-токены

Источник значений — `ui/theme/Color.kt`. Все роли переопределяются в
`lightColorScheme(...)`/`darkColorScheme(...)` в `Theme.kt`.

### 2.1 Светлая схема

| Роль M3 | Hex | Где используется |
| :--- | :--- | :--- |
| `background` | `#F4EEE6` | фон экрана (тёплая бумага) |
| `onBackground` | `#1C1917` | текст на фоне |
| `surface` | `#FEF7FF` | карточка поля, пилюли счёта, карточка настроек, hero-баннер (дефолт M3 1.3.0; схема его не переопределяет) |
| `onSurface` | `#1C1917` | основной текст, счёт, «Ход: X» |
| `surfaceVariant` | `#F0E9E0` | нейтральный контейнер: «Бот думает…», «Ничья!» |
| `onSurfaceVariant` | `#5A544D` | подписи групп, «Ничьи: n», второстепенный текст |
| `outline` | `#7A736B` | сетка поля, обводка карточки поля, границы невыбранных чипов |
| `outlineVariant` | `#D8D0C6` | декоративные разделители/рамки карточек (не несёт информации) |
| `primary` (X) | `#6D28D9` | символ X, линия победы X, обводка hero в ход X, CTA |
| `onPrimary` | `#FFFFFF` | текст CTA |
| `primaryContainer` | `#EDE9FE` | фон баннера «Победил X!» |
| `onPrimaryContainer` | `#4C1D95` | текст баннера «Победил X!» |
| `secondary` | `#A16207` | усиление выбранного чипа (граница) |
| `onSecondary` | `#FFFFFF` | текст на `secondary` |
| `secondaryContainer` | `#FEF3C7` | фон выбранного чипа (золотой «наградной») |
| `onSecondaryContainer` | `#78350F` | текст/иконка выбранного чипа |
| `tertiary` (O) | `#BE123C` | символ O, линия победы O, обводка hero в ход O |
| `onTertiary` | `#FFFFFF` | текст на `tertiary` |
| `tertiaryContainer` | `#FFE4E6` | фон баннера «Победил O!» |
| `onTertiaryContainer` | `#881337` | текст баннера «Победил O!» |
| `error` | `#B3261E` | резерв (в игре нет ошибочных состояний) |
| `errorContainer` | `#F9DEDC` | резерв |
| `onErrorContainer` | `#410E0B` | резерв |

### 2.2 Тёмная схема

| Роль M3 | Hex | Где используется |
| :--- | :--- | :--- |
| `background` | `#121110` | фон экрана |
| `onBackground` | `#F5F2EE` | текст на фоне |
| `surface` | `#1C1B1F` | карточки, пилюли, hero-баннер |
| `onSurface` | `#F5F2EE` | основной текст |
| `surfaceVariant` | `#2B2724` | нейтральный контейнер |
| `onSurfaceVariant` | `#CBC5BD` | подписи, «Ничьи: n» |
| `outline` | `#918A82` | сетка, обводки |
| `outlineVariant` | `#494440` | декоративные рамки |
| `primary` (X) | `#C4B5FD` | символ X, линия победы X, обводка hero |
| `onPrimary` | `#2E1065` | текст CTA |
| `primaryContainer` | `#4C1D95` | фон баннера X |
| `onPrimaryContainer` | `#EDE9FE` | текст баннера X |
| `secondary` | `#FCD34D` | усиление выбранного чипа |
| `onSecondary` | `#422006` | текст на `secondary` |
| `secondaryContainer` | `#78350F` | фон выбранного чипа |
| `onSecondaryContainer` | `#FEF3C7` | текст/иконка выбранного чипа |
| `tertiary` (O) | `#FDA4AF` | символ O, линия победы O |
| `onTertiary` | `#4C0519` | текст на `tertiary` |
| `tertiaryContainer` | `#881337` | фон баннера O |
| `onTertiaryContainer` | `#FFE4E6` | текст баннера O |
| `error` | `#F2B8B5` | резерв |
| `errorContainer` | `#8C1D18` | резерв |
| `onErrorContainer` | `#F9DEDC` | резерв |

### 2.3 Контраст (WCAG 2.1, расчёт по относительной яркости)

Символы рисуются **на `surface`** (фон карточки поля), поэтому порог для X/O и сетки
считается к `surface`. Пары посчитаны по **фактическим** значениям схем: светлый
`surface` — `#FEF7FF` (дефолт Material 3 1.3.0), тёмный — `#1C1B1F`; `surface` в
`Theme.kt` не переопределяется. Числа проверяет `ProductionPaletteContrastTest`.

| Пара | Светлая | Тёмная | Порог |
| :--- | ---: | ---: | :--- |
| `primary` (X) на `surface` | **6.75:1** | **9.28:1** | ≥ 4.5 |
| `tertiary` (O) на `surface` | **5.97:1** | **9.06:1** | ≥ 4.5 |
| `secondary` на `surface` | **4.68:1** | **11.88:1** | ≥ 4.5 |
| `outline` (сетка) на `surface` | **4.44:1** | **5.03:1** | ≥ 3.0 |
| `outline` на `background` | **4.06:1** | **5.53:1** | ≥ 3.0 |
| `onSurface` на `surface` | **16.62:1** | **15.35:1** | ≥ 4.5 |
| `onSurfaceVariant` на `surface` | **7.10:1** | **10.00:1** | ≥ 4.5 |
| `onSurfaceVariant` на `surfaceVariant` | **6.21:1** | **8.64:1** | ≥ 4.5 |
| `onSurface` на `background` | **15.17:1** | **16.90:1** | ≥ 4.5 |
| `onPrimary` / `primary` | **7.10:1** | **8.25:1** | ≥ 4.5 |
| `onPrimaryContainer` / `primaryContainer` | **9.23:1** | **9.23:1** | ≥ 4.5 |
| `onTertiary` / `tertiary` | **6.29:1** | **8.27:1** | ≥ 4.5 |
| `onTertiaryContainer` / `tertiaryContainer` | **7.97:1** | **7.97:1** | ≥ 4.5 |
| `onSecondary` / `secondary` | **4.92:1** | **10.11:1** | ≥ 4.5 |
| `onSecondaryContainer` / `secondaryContainer` | **8.15:1** | **8.15:1** | ≥ 4.5 |
| `error` на `surface` | **6.21:1** | **10.03:1** | ≥ 4.5 |
| `onErrorContainer` / `errorContainer` | **12.77:1** | **7.17:1** | ≥ 4.5 |
| `outlineVariant` на `surface` (декор) | 1.45:1 | 1.78:1 | не нормируется |

`outlineVariant` используется **только** как декоративная рамка карточки/разделитель:
никакая информация им не кодируется, поэтому порог 3:1 к нему не применяется.

### 2.4 Инвариант «X и O — не только цвет»

- Форма: X — два пересекающихся штриха, O — кольцо. Это первичный признак, он не зависит
  от темы и цветового зрения.
- Контраст яркости X и O между собой почти отсутствует (светлая 1.13:1, тёмная 1.02:1),
  поэтому **цвет X/O никогда не единственный носитель смысла**.
- Ход: в hero-баннере одновременно символ текущего игрока (X/O) и текст `Ход: X`/`Ход: O`.
- Победа: символ победителя в баннере + текст `Победил X!`/`Победил O!` + линия цвета
  победителя + `selected = true` у выигрышных клеток + приглушение остальных.
- Ничья: текст `Ничья!` + нейтральный контейнер + глиф «=».
- Выбранный чип: заливка + рамка + галочка + вес шрифта (четыре признака, не один цвет).

---

## 3. Типографика

Только системные шрифты: `FontFamily.SansSerif` (Roboto). Новых шрифтовых файлов и
зависимостей нет. Значения — `ui/theme/Typography.kt`.

### 3.1 Шкала

| Стиль | Размер / интерлиньяж | Вес | Трекинг | Где |
| :--- | :--- | :--- | :--- | :--- |
| `displaySmall` | 36 / 44 sp | 900 (Black) | −0.5 sp | резерв (в экране не используется) |
| `headlineSmall` | 24 / 32 sp | 600 (SemiBold) | 0 sp | **hero**: `Ход: X`, `Победил X!`, `Бот думает…` |
| `titleLarge` | 22 / 28 sp | 700 (Bold) | 0 sp | числа счёта `X: n`, `O: n`, `Ничьи: n` |
| `titleMedium` | 18 / 24 sp | 600 (SemiBold) | 0.4 sp | wordmark «Крестики-нолики»; текст CTA |
| `bodyLarge` | 16 / 24 sp | 400 | 0 sp | резерв/длинные подписи |
| `bodyMedium` | 14 / 20 sp | 400 | 0 sp | `Вы — X` / `Вы — O` |
| `labelLarge` | 14 / 20 sp | 500 (Medium) | 0.1 sp | подписи чипов |
| `labelMedium` | 12 / 16 sp | 500 | 0.6 sp | подписи групп `Режим`, `Сложность`, `Первый ход` |
| `labelSmall` | 11 / 16 sp | 500 | 0.5 sp | резерв |

Правила:

- ни один текст состояния не имеет `maxLines`, `softWrap = false` и фиксированной высоты —
  только `defaultMinSize` у контейнеров;
- число счёта и hero — **не** уменьшать под ширину: перенос/рост контейнера, не обрезка;
- `includeFontPadding` не трогать.

### 3.2 Поведение при `fontScale 2.0`

- **Счёт:** пилюли в `FlowRow` (8 dp между). При 2.0 «X: n» и «O: n» остаются в одной
  строке (≈146 dp каждая), «Ничьи: n» переносится на вторую строку (≈216 dp) — обе строки
  внутри ширины 360 dp. Текст в пилюле не переносится, растёт только пилюля.
- **Hero:** `headlineSmall` 24 sp → 48 sp; баннер растёт по высоте, текст переносится на
  2 строки, иконка-глиф остаётся 20 dp (не масштабируется шрифтом).
- **Wordmark:** `titleMedium` 18 → 36 sp; при нехватке ширины переносится на 2 строки,
  марка X/O (28 dp) остаётся фиксированной.
- **Чипы:** `FlowRow`, поэтому «Лёгкий/Средний/Сложный» на 2.0 переносятся на 2 строки,
  а не обрезаются и не получают горизонтальный скролл.
- **CTA:** высота `heightIn(min = 52.dp)`, растёт с текстом.
- При 2.0 экран скроллится; это допустимо, ничего не обрезается и не наезжает.

---

## 4. Композиция экрана

### 4.1 Порядок сверху вниз

1. **BrandHeader** — марка X/O + wordmark «Крестики-нолики».
2. **ScoreRow** — три пилюли: X, O, Ничьи.
3. **TurnBanner (hero)** — индикатор хода/статуса; главный элемент экрана.
4. **BoardCard** — квадратное поле 3×3 в карточке.
5. **CTA «Новая игра»** — на всю ширину, сразу под полем.
6. **SettingsCard** — режим, сложность, первый ход.
7. Нижний отступ 8 dp.

Один `Column` с `verticalScroll`; всё содержимое — в нём (включая CTA и настройки).

**Два осознанных отклонения от буквального списка, оба продиктованы контрактом
тестов (раздел 11):**

- **CTA стоит до панели настроек**, а не после. `TicTacToeScreenTest.ac01` требует
  `new_game_button.assertIsDisplayed()` на стартовом экране при `fontScale 1.0`, а
  `PvpGameFlowE2eTest` кликает по нему через `performScrollTo()`. Кнопка, стоящая после
  трёх групп настроек, на 360×640 dp уезжает за экран; кроме того, `performScrollTo`
  требует наличия скроллируемого предка, поэтому выносить CTA в фиксированный `bottomBar`
  нельзя. Бюджет высоты при этом сходится: 12 + 40 + 8 + 44 + 8 + 56 + 12 + 328 +
  12 + 52 = 572 dp < 640 dp (экран 360 dp по ширине; с инсетами 620 dp).
- **Внутри SettingsCard группа «Режим» — последняя**, а «Сложность» и «Первый ход»
  раскрываются **над** ней. `VsBotGameFlowE2eTest` кликает `mode_vs_bot` через
  `performScrollTo()` и сразу проверяет `difficulty_selector.assertIsDisplayed()`;
  `performScrollTo` подтягивает нажатый чип к нижней кромке вьюпорта, поэтому зависимые
  строки обязаны оказаться **выше** него. Побочный плюс: панель «раскрывается вверх»,
  не сдвигая уже прочитанное вниз.

### 4.2 Отступы (шкала 4/8/12/16/24)

| Участок | Отступ |
| :--- | :--- |
| Горизонтальные поля экрана | **16 dp** |
| Верх экрана до BrandHeader | **12 dp** |
| BrandHeader → ScoreRow | **8 dp** |
| ScoreRow → TurnBanner | **8 dp** |
| TurnBanner → BoardCard | **12 dp** |
| BoardCard → CTA | **12 dp** |
| CTA → SettingsCard | **12 dp** |
| Низ контента | **8 dp** |
| Внутри BoardCard (padding) | **12 dp** |
| Внутри SettingsCard (padding) | **12 dp** |
| Внутри пилюли счёта | 12 dp по горизонтали, 8 dp по вертикали |
| Chips между собой | **8 dp** |
| Caption → ряд чипов | **4 dp** |
| Группа → группа в настройках | **12 dp** |

### 4.3 Edge-to-edge и одна рука

- `MainActivity` уже вызывает `enableEdgeToEdge()`; корень экрана обязан
  применить `Modifier.windowInsetsPadding(WindowInsets.safeDrawing)` — контент не
  заезжает под статус-бар и навигационную полосу, ничего не кликается под системными
  барами.
- Корень: `fillMaxSize()` + `background(MaterialTheme.colorScheme.background)`.
- Поле — квадрат по ширине: `fillMaxWidth().aspectRatio(1f)` внутри карточки
  (фактическая сторона = ширина экрана − 2×16 − 2×12; на 360 dp это 304 dp, клетка
  ≈101 dp ≫ 48 dp).
- Одна рука: главное действие (CTA) — на всю ширину сразу под полем, в зоне большого
  пальца; настройки — ниже, они меняются редко.
- Ландшафт/большой экран: поле ограничено шириной, контент центрирован по горизонтали
  (тот же `Column`, `Alignment.CenterHorizontally`).

---

## 5. Компоненты

Все размеры — dp, если не указано иное. Новые приватные композаблы — в
`TicTacToeScreen.kt`; размерные константы — приватный `object TicTacToeDimens` в конце
файла (или константы рядом с композаблом; файл `app/src/**` — зона Петьки).

### 5.1 BrandHeader

- `Row`, `heightIn(min = 40.dp)`, `verticalAlignment = CenterVertically`, `spacedBy(8.dp)`.
- Марка: `Canvas` 28×28 dp, **декоративная**, `contentDescription` отсутствует,
  `Modifier.clearAndSetSemantics {}`. Рисуется: X — две линии толщиной 2.5 dp,
  `StrokeCap.Round`, цвет `primary`, в левой половине; O — кольцо, `Stroke(2.5.dp)`,
  цвет `tertiary`, в правой половине; небольшой наклон X не нужен.
- Геометрия глифов выводится из бокса, а не задаётся фиксированным радиусом:
  `arm = halfWidth / 2 − inset` при `inset = 1.5 dp` → размах X ≈ 11 dp по диагонали
  (`±5.5 dp` от центра половины), радиус осевой линии кольца O —
  `halfWidth / 2 − inset − stroke / 2 = 4.25 dp`, то есть внешний диаметр тоже `11 dp`.
  Глифы равны по площади и симметричны в своих половинах; буквальный «радиус 7 dp»
  не используется — с ним O выходит примерно на 50 % крупнее X и упирается в границу
  бокса.
- Wordmark: `Text("Крестики-нолики")`, `titleMedium`, `onSurface`, без `maxLines`.

### 5.2 ScoreRow

- `FlowRow(fillMaxWidth, horizontalArrangement = spacedBy(8.dp), verticalArrangement = spacedBy(8.dp))`.
- Три пилюли `ScorePill`: `defaultMinSize(minHeight = 44.dp)`, `padding(h = 12.dp, v = 8.dp)`,
  `shape = RoundedCornerShape(14.dp)`, `color = surface`, `shadowElevation = 1.dp`,
  **без clickable и без mergeDescendants** (иначе `score_x` пропадёт из merged-дерева).
- Внутри пилюли: глиф 18 dp + `Text`.
  - X: глиф X (`primary`, 2 dp штрих) + `Text("X: n")` — `testTag("score_x")`,
    `contentDescription = "Побед X: n"`, `titleLarge`, `onSurface`.
  - O: глиф O (`tertiary`, 2 dp) + `Text("O: n")` — `testTag("score_o")`,
    `contentDescription = "Побед O: n"`, `titleLarge`, `onSurface`.
  - Ничьи: без глифа, `Text("Ничьи: n")` — `testTag("score_draws")`,
    `contentDescription = "Ничьих: n"`, `titleLarge`, `onSurfaceVariant`.
- Текст и `contentDescription` формируются в UI из `score`, ровно как сейчас; это три
  **отдельных** текстовых узла.

### 5.3 TurnBanner (hero)

Контейнер статуса — главный элемент. Текст внутри остаётся тем же узлом с тегом
`turn_indicator` **или** `bot_thinking_indicator` и `liveRegion = Polite`.

- `fillMaxWidth()`, `defaultMinSize(minHeight = 56.dp)`, `padding(h = 16.dp, v = 12.dp)`,
  `shape = RoundedCornerShape(16.dp)`, `border = 1.5.dp`, `shadowElevation = 0.dp`.
- `Row`, `verticalAlignment = CenterVertically`, `spacedBy(12.dp)`.
- Глиф 20 dp (X/O/«три точки»/«=») + `Text(uiState.turnText, style = headlineSmall)`.
  Текст — `Modifier.weight(1f)` (чтобы переносился), `liveRegion = Polite`, `testTag` как
  сейчас.
- Состояния контейнера (цвета — из раздела 2):

| Состояние | Фон | Рамка 1.5 dp | Глиф 20 dp | Цвет текста |
| :--- | :--- | :--- | :--- | :--- |
| Ход X | `surface` | `primary` | X, `primary` | `onSurface` |
| Ход O | `surface` | `tertiary` | O, `tertiary` | `onSurface` |
| Бот думает | `surfaceVariant` | `outline` | три точки, `onSurfaceVariant` | `onSurfaceVariant` |
| Победил X | `primaryContainer` | `primary` | X, `primary` | `onPrimaryContainer` |
| Победил O | `tertiaryContainer` | `tertiary` | O, `tertiary` | `onTertiaryContainer` |
| Ничья | `surfaceVariant` | `outline` | «=» (две линии 2 dp), `onSurfaceVariant` | `onSurfaceVariant` |

- «Три точки» — **статичный** `Canvas`: три круга d = 4 dp, зазор 4 dp, альфа 0.45 / 0.7 /
  1.0. **Никакого** `CircularProgressIndicator`/`LinearProgressIndicator`: бесконечная
  анимация не даёт Compose-тестам дойти до idle (`waitForIdle`/`waitUntil`) и противоречит
  reduced motion. Статичный глиф + текст + приглушённое поле — достаточный индикатор.
- Смена фона/рамки — `animateColorAsState` 200 мс (см. раздел 7); текст не кроссфейдится,
  чтобы не появлялось двух узлов с одним тегом.

### 5.4 BoardCard и сетка

- Карточка: `fillMaxWidth()`, `shape = RoundedCornerShape(20.dp)`, `color = surface`,
  `border = 1.dp outline`, `shadowElevation = 2.dp`, `padding(12.dp)`.
- Внутри — прежний `Box`: `fillMaxWidth().aspectRatio(1f).testTag("board")`; внутри слои:
  1) `Canvas` сетки, 2) `Column` клеток, 3) `WinLine`.
- Сетка: 4 линии, толщина **2 dp**, `StrokeCap.Round`, цвет `outline`, по 1/3 и 2/3
  стороны; внешней рамки у сетки нет (её роль играет обводка карточки). Линии не
  анимируются и не приглушаются.
- Карточка отличима от фона обводкой (4.06:1 к фону) и тенью 2 dp; заливка `surface`
  почти совпадает с `background` по яркости — это осознанно, «бумага на столе».

### 5.5 Клетка

- Клетка — `Modifier.aspectRatio(1f)` + `testTag("cell_$n")` (порядок модификаторов см.
  в 5.9). Внутри — `Box` с клипом `RoundedCornerShape(12.dp)`.
- Символ — `Canvas(fillMaxSize())`:
  - X: две линии, `strokeWidth = 6.dp`, `StrokeCap.Round`, от центра, экстент
    `radius = 0.34 × min(w, h)` по обеим диагоналям, цвет `primary`;
  - O: `drawCircle(style = Stroke(6.dp))`, радиус `0.34 × min(w, h)`, цвет `tertiary`;
  - появление: `alpha 0→1`, `scale 0.6→1`, **180 мс**, `FastOutSlowInEasing`.
- Нажатие:
  - press-overlay: фон `onSurface.copy(alpha = 0.06f)` с радиусом 12 dp, появляется
    мгновенно (0 мс), снимается мгновенно;
  - ripple: `indication` из `clickable` (M3 ripple), ограничен клипом 12 dp; цвет
    `onSurface`;
  - hover (мышь/стилус): overlay `onSurface.copy(alpha = 0.04f)`;
  - кликабельна только свободная клетка в идущем раунде (как сейчас): у занятой и у
    завершённого раунда `enabled = false` и `disabled()`; press-overlay не показывается.
- Победа:
  - выигрышные клетки: фон `primary/tertiary.copy(alpha = 0.08f)` (по победителю),
    радиус 12 dp, символ альфа 1.0, `selected = true` (контракт);
  - проигравшие клетки: только символы приглушаются до **alpha 0.35** (200 мс); сетка,
    фон и семантика не меняются;
  - ничья: все символы альфа 1.0, подсветки нет.
- Семантика клетки — без изменений (см. раздел 8).

### 5.6 Линия победы

- `Canvas` поверх клеток, клип по прямоугольнику поля.
- Толщина **7 dp**, `StrokeCap.Round`, цвет `primary` для X / `tertiary` для O.
- От центра первой клетки линии к центру третьей; прогресс 0→1 за **300 мс**,
  `FastOutSlowInEasing`; после завершения остаётся на экране до нового раунда.
- Под линией ничего не рисуется (никакого halo): символы того же цвета и так читаются,
  а «свечение» ухудшает контраст на светлой теме.

### 5.7 SettingsCard и чипы

- Карточка: `fillMaxWidth()`, `shape = RoundedCornerShape(16.dp)`, `color = surface`,
  `border = 1.dp outlineVariant`, `padding(12.dp)`, `testTag("settings_panel")`.
- Порядок групп сверху вниз:
  1. (только `VS_BOT`) caption «Сложность» → `FlowRow` чипов с `testTag("difficulty_selector")`;
  2. (только `VS_BOT`) caption «Первый ход» → `FlowRow` с `testTag("first_move_selector")`,
     ниже `Text(humanSymbolLabel)` — `bodyMedium`, `onSurfaceVariant`,
     `testTag("human_symbol_label")`;
  3. caption «Режим» → `FlowRow` из двух чипов (`mode_pvp`, `mode_vs_bot`).
- `selectableGroup()` — на каждом `FlowRow`; горизонтального скролла нет, при нехватке
  ширины чипы переносятся.
- Caption: `labelMedium`, `onSurfaceVariant`, `Modifier.padding(start = 4.dp)`.
- Чип: `FilterChip` (сохраняет `selected`-семантику и ripple) + обязательно
  `Modifier.minimumInteractiveComponentSize().testTag(...)` — видимая высота **48 dp**,
  фактическая цель ≥ 48 dp.
  - форма `RoundedCornerShape(12.dp)`;
  - `label` — `Text(label, style = labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)`;
  - **невыбранный**: контейнер `Color.Transparent`, рамка 1 dp `outline`,
    текст `onSurfaceVariant`, вес 500;
  - **выбранный**: контейнер `secondaryContainer`, рамка 1 dp `secondary`,
    текст `onSecondaryContainer`, вес 600, `leadingIcon` — `Icons.Filled.Check`
    16 dp, `onSecondaryContainer`, `contentDescription = null` (декоративная);
  - зазоры: 8 dp между чипами, 6 dp между галочкой и текстом;
  - рамка задаётся `border = BorderStroke(1.dp, if (selected) secondary else outline)`
    (это версия-безопаснее, чем перегруженный `filterChipBorder`); внутренние отступы
    чипа — стандартные M3 (`ChipDefaults`), не переопределяются.
- Цвета задаются явно:
  `FilterChipDefaults.filterChipColors(containerColor = Color.Transparent,
  labelColor = colorScheme.onSurfaceVariant, selectedContainerColor = colorScheme.secondaryContainer,
  selectedLabelColor = colorScheme.onSecondaryContainer)`.
  Если API `FilterChipDefaults` в BOM `2024.09.03` не даёт нужной пары аргументов,
  допустим эквивалент: `Surface` с `Modifier.selectable(selected, role = Role.RadioButton)`
  и теми же визуальными параметрами — но `selected`-семантика и 48 dp сохраняются.
- Выбор читается без цвета: заливка + рамка + галочка + вес шрифта.

### 5.8 CTA «Новая игра»

- `Button`, `fillMaxWidth()`, `heightIn(min = 52.dp)`, `shape = RoundedCornerShape(16.dp)`,
  `colors = ButtonDefaults.buttonColors(containerColor = primary,
  contentColor = onPrimary)`, `testTag("new_game_button")`.
- Текст: `Text("Новая игра")`, `titleMedium`; отступы кнопки по горизонтали 16 dp.
- Кнопка всегда активна (в том числе во время анимации победы) — как сейчас.

### 5.9 Порядок модификаторов клетки (важно для тестов)

```
Modifier
    .aspectRatio(1f)
    .testTag("cell_$index")
    .graphicsLayer { alpha = dimAlpha }          // приглушение проигравших/бота
    .clip(RoundedCornerShape(12.dp))
    .clickable(enabled, onClickLabel, role = Role.Button, onClick)
    .semantics { contentDescription = "Клетка ${index + 1}, ..."; ... }
```

`semantics` — последним, чтобы `contentDescription`/`stateDescription`/`selected`/
`disabled` остались на том же узле, что и `testTag` (иначе падает `AccessibilityContractE2eTest`).

---

## 6. Матрица состояний

Столбцы: **Hero** (баннер), **Поле**, **Счёт**, **Настройки**, **CTA**.

| Состояние | Hero | Поле | Счёт | Настройки | CTA |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Старт раунда PvP | `surface` + рамка `primary`, глиф X, `Ход: X` | пустое, сетка `outline`, все клетки активны | `X: 0 / O: 0 / Ничьи: 0` | «Режим»: PvP выбран (золото + галочка) | «Новая игра» |
| Середина раунда PvP | рамка и глиф текущего игрока, `Ход: X`/`Ход: O` | заполнено частично, занятые клетки `disabled` | без изменений | как в старте | «Новая игра» |
| Победа X | `primaryContainer` + рамка `primary`, глиф X, `Победил X!` | линия 7 dp по трём клеткам, выигрышные подсвечены, остальные alpha 0.35 | `X: n+1` | без изменений | «Новая игра» |
| Победа O | `tertiaryContainer` + рамка `tertiary`, глиф O, `Победил O!` | то же цветом O | `O: n+1` | без изменений | «Новая игра» |
| Ничья | `surfaceVariant` + `outline`, глиф «=», `Ничья!` | все 9 заняты, без подсветки, клетки `disabled` | `Ничьи: n+1` | без изменений | «Новая игра» |
| VS_BOT, ход человека | рамка/глиф по символу человека, `Ход: X`/`Ход: O` | активны свободные клетки | как есть | «Сложность» + «Первый ход» + `Вы — X/O` + «Режим» | «Новая игра» |
| VS_BOT, бот думает | `surfaceVariant` + `outline`, три точки, `Бот думает…`, `liveRegion` | все клетки alpha 0.45 и `disabled`; символы не двигаются | без изменений | доступны (кроме повторного клика по активному) | «Новая игра», активна |
| Раунд завершён (любой) | баннер победителя/ничьей | линия победы (если есть) + приглушение проигравших | итог зафиксирован | без изменений | «Новая игра» |
| Крупный шрифт 2.0 | баннер выше, текст в 2 строки | поле прежнего размера, клетки ≥ 48 dp | две строки пилюль | чипы в 2 ряда | на всю ширину, растёт по высоте |

---

## 7. Движение

| Что | Параметры | Reduced motion |
| :--- | :--- | :--- |
| Появление символа | `alpha 0→1`, `scale 0.6→1`, **180 мс**, `FastOutSlowIn`, `animateFloatAsState` | `snap()` |
| Линия победы | прогресс 0→1, **300 мс**, `FastOutSlowIn` | `snap()` |
| Приглушение проигравших клеток | `alpha 1→0.35`, **200 мс**, `FastOutSlowIn` | `snap()` |
| Фон/рамка hero-баннера | `animateColorAsState`, **200 мс**, `FastOutSlowIn` | `snap()` |
| Нажатие клетки | overlay 6 % появляется мгновенно (0 мс), ripple — стандартный M3 | ripple выключается системой |
| Нажатие чипа/CTA | стандартный M3 ripple; цвет чипа анимируется Material | системой |

Правила:

- все длительности ≤ 300 мс; бесконечных анимаций нет;
- флаг `ValueAnimator.areAnimatorsEnabled()` читается один раз в `TicTacToeScreen`
  и передаётся вниз как `motionEnabled` — как сейчас; при выключенных системных
  анимациях всё сводится к `snap()`, итоговое состояние экрана идентично;
- никаких `animateContentSize`/layout-анимаций: они двигают поле под пальцем.

---

## 8. Доступность

### 8.1 Что остаётся контрактом (не менять)

- `contentDescription` клетки — ровно `Клетка {n}, пусто|X|O`.
- `stateDescription` — `свободно` / `занято X` / `занято O` (+ `, выигрышная клетка`).
- `onClickLabel` — `Поставить X`/`Поставить O` только у играбельной клетки.
- `selected = true` у клеток выигрышной линии (победа не только цветом и линией).
- `disabled()` там, где действия нет (ход бота, занятая клетка, завершённый раунд).
- `role = Role.Button` у клеток; `selectableGroup()` + `selected` у чипов.
- `liveRegion = LiveRegionMode.Polite` на узле индикатора (`turn_indicator` /
  `bot_thinking_indicator`) — без перевода фокуса.
- Три отдельных узла счёта с чтением `Побед X: n`, `Побед O: n`, `Ничьих: n`.
- Цели ≥ 48 dp: клетки (≈101 dp), чипы (`minimumInteractiveComponentSize`), CTA
  (`heightIn(min = 52.dp)`), зазор между целями ≥ 8 dp.
- Информация не передаётся только цветом (раздел 2.4).
- Reduced motion через `ValueAnimator.areAnimatorsEnabled()`.
- X/O, сетка и линия победы — `Canvas`.

### 8.2 Что меняется визуально

- у клеток появляются press/hover-overlay и ripple, у выигрышных — фон 8 % и
  `selected`, у проигравших — приглушение символов до 0.35;
- hero-баннер получает фон/рамку и 20 dp глиф; «Бот думает…» — статичные три точки
  вместо простого приглушения поля (поле при этом тоже остаётся приглушённым);
- счёт — пилюли с глифами и крупными числами; настройки — карточка с подписями групп
  и чипами с галочкой; CTA — на всю ширину; у поля появилась карточка-контейнер;
- появляется wordmark и подписи групп (статические строки, не состояния).

---

## 9. Чек-лист реализации

| Элемент | Файл / композабл | Точные значения |
| :--- | :--- | :--- |
| Палитра, обе схемы | `ui/theme/Color.kt`, `Theme.kt` | раздел 2; `surface` оставить дефолтным M3 1.3.0 — `#FEF7FF` / `#1C1B1F` (см. 11.3) |
| Шкала шрифтов | `ui/theme/Typography.kt` | раздел 3.1, `FontFamily.SansSerif` |
| Корень + insets + скролл | `TicTacToeScreen` | `fillMaxSize`, `background(background)`, `windowInsetsPadding(safeDrawing)`, `verticalScroll`, `padding(h = 16.dp)`, `padding(top = 12.dp, bottom = 8.dp)` |
| BrandHeader (новый private composable) | `TicTacToeScreen.kt` | 5.1 |
| ScorePill (новый private composable) ×3 | `TicTacToeScreen.kt` | 5.2, `FlowRow` |
| TurnBanner (новый private composable) | `TicTacToeScreen.kt` | 5.3 + таблица состояний |
| BoardCard (новый private composable или `Surface` вокруг поля) | `TicTacToeScreen.kt` | 5.4 |
| Сетка | `drawGrid` | 5.4: 2 dp, `outline`, round caps |
| Клетка | `TicTacToeCell` | 5.5 + 5.9: клип 12, press 6 %, символ 0.34/6 dp, 180 мс |
| Линия победы | `WinLine` | 5.6: 7 dp, 300 мс |
| SettingsCard + группы (новые private composables) | `TicTacToeScreen.kt` | 5.7, порядок групп «Сложность → Первый ход → Режим» |
| Чипы | `DifficultyChip`/`SettingsChip` | 5.7: 48 dp, 12 dp, цвета/галочка |
| CTA | `Button` в `TicTacToeScreen` | 5.8: full width, 52 dp, 16 dp |
| Три точки «бот думает» | `Canvas` в `TurnBanner` | 4 dp, зазор 4 dp, альфы 0.45/0.7/1.0, **без анимации** |
| Размерные константы | `TicTacToeDimens` (private object) | все значения из разделов 4–5 |

Меняется только тема: цвета и типографика (`Color.kt`, `Theme.kt`, `Typography.kt`).
Новые приватные композаблы нужны для: BrandHeader, ScorePill, TurnBanner, BoardCard,
SettingsCard/SettingsGroup, SettingsChip, глифов X/O/точек/«=» в `Canvas`.

Технические оговорки компиляции: `FlowRow` — `@OptIn(ExperimentalLayoutApi::class)` на
каждом композабле, где он используется (сейчас opt-in стоит только на `TicTacToeScreen`);
`WindowInsets.safeDrawing`/`windowInsetsPadding` — из `foundation.layout`; `Icons.Filled.Check` —
из `material-icons-core` (не из `-extended`).

---

## 10. Не-цели

- Никаких новых экранов, диалогов, настроек, звука, вибрации, статистики, тем-переключателей.
- Никаких новых runtime-зависимостей; шрифты только системные; иконки только
  `material-icons-core` (`material-icons-extended` не добавлять).
- Функциональность не меняется: правила, бот, `SavedStateHandle`, порядок интентов.
- Тексты состояний и `testTag` не меняются; счёт остаётся тремя отдельными узлами.
- Не добавляются новые состояния ViewModel и новые поля `TicTacToeUiState`.
- Не меняются `docs/ARCHITECTURE.md`, `docs/SPEC_*.md`, `docs/ANALYTICS.md`.

---

## 11. Контракт тестов и как он соблюдается

### 11.1 Жёсткий список

`testTag`: `tictactoe_screen`, `board`, `cell_0…cell_8`, `turn_indicator`,
`bot_thinking_indicator`, `score_x`, `score_o`, `score_draws`, `new_game_button`,
`settings_panel`, `mode_pvp`, `mode_vs_bot`, `difficulty_selector`, `difficulty_easy`,
`difficulty_medium`, `difficulty_hard`, `first_move_selector`, `first_human`, `first_bot`,
`human_symbol_label`.

Тексты: `Ход: X`, `Ход: O`, `Победил X!`, `Победил O!`, `Ничья!`, `Бот думает…`,
`X: n`, `O: n`, `Ничьи: n`, `Новая игра`, `PvP`, `Против бота`, `Лёгкий`, `Средний`,
`Сложный`, `Вы`, `Бот`, `Вы — X`, `Вы — O`, `Клетка {n}, пусто|X|O`.

Новые статические строки (единственные): `Крестики-нолики`, `Режим`, `Сложность`,
`Первый ход`.

### 11.2 Риски и обходы

1. **`new_game_button` должен быть виден на старте** (`TicTacToeScreenTest.ac01`) и
   кликабелен через `performScrollTo` (`PvpGameFlowE2eTest`) → CTA остаётся **внутри**
   скроллируемого `Column` и стоит сразу после поля (раздел 4.1). Бюджет высоты
   на 360×640 dp: 572 dp < 640 dp (620 dp с системными инсетами).
2. **`difficulty_selector`/`first_move_selector` видны сразу после клика по
   `mode_vs_bot`** (`VsBotGameFlowE2eTest`) → группа «Режим» — последняя в
   `SettingsCard`, зависимые строки раскрываются над ней (раздел 4.1).
3. **`ThemeContrastTest`** собирает схему из констант `Purple40`, `Purple80`, `Pink40`,
   `Pink80` и дефолтных `surface`/`outline` Material 3. Поэтому:
   - сохранить имена констант и присвоить им **фактические** значения:
     `Purple40 = #6D28D9`, `Purple80 = #C4B5FD`, `Pink40 = #BE123C`, `Pink80 = #FDA4AF`,
     `PurpleGrey40 = #A16207`, `PurpleGrey80 = #FCD34D`;
   - **не переопределять `surface`** в схемах (фактические дефолты M3 1.3.0 —
     `#FEF7FF` / `#1C1B1F`) — тест меряет символы именно на нём;
   - `outline` тест не видит (берёт дефолт), поэтому его production-значения
     `#7A736B` / `#918A82` проверены вручную: 4.44:1 и 5.03:1 (раздел 2.3).
4. **Счёт** — три отдельных `Text` без merged-родителя; пилюля не clickable и не
   `mergeDescendants`; `FlowRow` сохраняет перенос на `fontScale 2.0`.
5. **Бесконечные анимации запрещены** (спиннеры) — иначе `waitForIdle` в
   `TicTacToeScreenTest`/`VsBotGameFlowE2eTest` не завершится.
6. **Семантика клетки** должна остаться на узле с `testTag` (порядок модификаторов 5.9);
   `graphicsLayer` для приглушения не должен создавать новый семантический узел.
7. **Поле должно быть видно и кликабельно без скролла** при `fontScale 1.0` на
   360 dp: клетка ≈ 101 dp, поле целиком в первом экране (раздел 4.1).
8. При крупном шрифте допускается вертикальный скролл: тесты проверяют
   `turn_indicator.assertIsDisplayed()`, границы счёта и `new_game_button.assertExists()` —
   все три условия выполняются (раздел 3.2).

### 11.3 Что остаётся на усмотрение реализации (не дизайн-решения)

- `FilterChip` или эквивалентный `Surface` + `selectable` — при совпадении визуала,
  `selected`-семантики и 48 dp (раздел 5.7).
- Способ отрисовки press/hover-overlay (`background` vs `drawBehind`) — при
  совпадении цвета/альфы/радиуса.
- `shadowElevation` vs `tonalElevation` для карточек — при совпадении «мягкой» тени
  1–2 dp и отсутствии жёстких границ.
- Точная реализация глифов (X/O/точки/«=») внутри `Canvas` — при совпадении размеров,
  толщин и цветов из разделов 5.1–5.3.
