# Архитектура проекта (Single Source of Truth)

## 1. Стек
- Kotlin 2.0.21, Jetpack Compose (Material 3), Clean Architecture + MVI (`StateFlow`).
- Тесты: JUnit 5, MockK, Turbine, `StandardTestDispatcher`, Compose UI Test.

## 2. Структура пакетов (`com.example.game`)
- `domain/` — чистая игровая логика и State Machine (без Android/Compose-зависимостей)
- `analytics/` — контракт продуктовой аналитики `FEAT-03`: события и точка отправки (без Android/сети, зависит только от `domain/`)
- `presentation/` — ViewModel, UiState, UiIntent
- `ui/` — Compose-экраны и компоненты

## 3. Реестр ключевых классов
- `MainActivity.kt` — точка входа, подключает `TicTacToeViewModel` через дефолтную фабрику `ComponentActivity` (`viewModel()`, конструктор `(SavedStateHandle)`) и экран `TicTacToeScreen`.
- `domain/GameState.kt` — `Player`, `Cell`, `RoundStatus`, `Score`, `GameState` (все `Serializable` для `SavedStateHandle`).
- `domain/GameEngine.kt` — `GameEngine` с чистыми функциями `makeMove` / `newRound`, фиксированным реестром `WIN_LINES` и публичным `Player.opponent()`.
- `domain/BotConfig.kt` — `GameMode` (`PVP`/`VS_BOT`), `BotDifficulty` (`EASY`/`MEDIUM`/`HARD`), `FirstMover` (`HUMAN`/`BOT`), `BotConfig` (`humanSymbol`/`botSymbol`). В `GameState` не входит.
- `domain/BotEngine.kt` — `BotEngine.chooseMove(state, difficulty, random)`; `EASY` — равномерный случайный ход, `MEDIUM` — 25% случайный / иначе оптимальный, `HARD` — полный alpha-beta минимакс с tie-break по наименьшему индексу; `mixSeed(seed, moveCount) = seed*31 + moveCount`, `BOT_THINK_DELAY_MS = 600`.
- `presentation/TicTacToeViewModel.kt` — `TicTacToeViewModel` (интенты → `GameEngine`/`BotEngine` → `StateFlow<UiState>`, сохранение в `SavedStateHandle`), `TicTacToeUiState`, `TicTacToeIntent`. Конструктор: `(SavedStateHandle, CoroutineDispatcher = Main.immediate, GameAnalytics = NoOpGameAnalytics, () -> Long = System::currentTimeMillis)`.
- `analytics/GameAnalytics.kt` — `fun interface GameAnalytics { fun track(event: AnalyticsEvent) }` и `object NoOpGameAnalytics`; реализация не бросает исключений, не блокирует поток, без Android и сети.
- `analytics/AnalyticsEvent.kt` — `sealed interface AnalyticsEvent` с 9 событиями (`session_started`, `mode_selected`, `difficulty_selected`, `first_mover_selected`, `round_started`, `move_made`, `round_finished`, `round_abandoned`, `new_game_clicked`), стабильное `name` и enums `MoveActor`/`RoundStartTrigger`/`AbandonReason`/`HumanResult`/`RoundPhase`. Payload — только enum/`Int`/`Long`/`Boolean`, ни одного `String`-поля.
- `ui/TicTacToeScreen.kt` — `TicTacToeScreen` и приватные композаблы оформления `FEAT-04`: `BrandHeader`/`BrandMark`, `ScoreRow`/`ScorePill`/`ScoreGlyphMark`, `TurnBanner`/`BannerGlyph`, `BoardCard`, `TicTacToeCell`, `WinLine`, `SettingsCard`/`GroupCaption`/`SettingsChip`, `drawGrid`, размерный объект `TicTacToeDimens`. Функциональность, интенты и `testTag` — из `FEAT-01…FEAT-03`. Карта — §10.
- `ui/theme/Color.kt` / `Theme.kt` / `Typography.kt` — палитра «Мягкий стол» (светлая и тёмная схемы), имена `Purple*`/`Pink*`/`PurpleGrey*` сохранены как контракт `ThemeContrastTest`, `surface` не переопределяется; типографика на `FontFamily.SansSerif`.

## 4. Инварианты домена (соблюдаются при реализации)
- Поле всегда ровно 9 клеток, индексация `0..8` построчно.
- Первыми ходят X; после хода активный игрок меняется.
- Занятая клетка и клик после финала игнорируются синхронно в редьюсере `makeMove`.
- Победа имеет приоритет над ничьей на 9-м ходу.
- Фиксированный порядок `WIN_LINES`: двойная линия на одном ходу = одна победа, счёт +1.
- Все переходы — чистые функции; состояние не мутируется.
- Бот ходит тем же `GameEngine.makeMove`; домен не знает, кто нажал клетку.

## 5. Режимы FEAT-02
- `PVP` — поведение FEAT-01 без изменений, бот не ходит.
- `VS_BOT` — X всегда первый: `FirstMover.HUMAN` → человек X, бот O; `FirstMover.BOT` → бот X, человек O.
- Смена режима сбрасывает поле и счёт; смена сложности/первого хода — новый раунд с сохранением счёта; повторный выбор — no-op.
- Ход бота: `isBotThinking = true` → `delay(600)` → проверка поколения/конфигурации → `BotEngine.chooseMove` → `makeMove`. Токен поколения отменяет протухшие ходы после «Новой игры»/смены настроек.
- Клики человека в `VS_BOT` принимаются только когда `status == IN_PROGRESS`, `!isBotThinking` и `currentPlayer == humanSymbol`.

## 6. Реестр семантических тегов (`Modifier.testTag`)

| `testTag` | Элемент | Примечание |
| :--- | :--- | :--- |
| `tictactoe_screen` | корневой контейнер экрана | для smoke-проверок |
| `settings_panel` | панель выбора режима | FEAT-02 |
| `mode_pvp` / `mode_vs_bot` | выбор режима | `FilterChip`, selected-состояние |
| `difficulty_selector` | контейнер выбора сложности | только `VS_BOT` |
| `difficulty_easy` / `difficulty_medium` / `difficulty_hard` | сложность | только `VS_BOT` |
| `first_move_selector` | контейнер выбора первого хода | только `VS_BOT` |
| `first_human` / `first_bot` | кто ходит первым | только `VS_BOT` |
| `human_symbol_label` | `Вы — X` / `Вы — O` | только `VS_BOT` |
| `bot_thinking_indicator` | индикатор `Бот думает…` | совмещён с `turn_indicator` во время задержки (§5.2 ТЗ) |
| `board` | контейнер/Canvas поля | |
| `cell_0` … `cell_8` | интерактивные клетки | индекс = позиция 0..8; `clickable`/`semantics` на каждой клетке |
| `turn_indicator` | текст статуса (`Ход: X` и т.п.) | |
| `score_x` | текст счёта X | текст вида `X: 1` |
| `score_o` | текст счёта O | |
| `score_draws` | текст ничьих | `Ничьи: 1` |
| `new_game_button` | кнопка «Новая игра» | |

Доступность и оформление описаны в §9 и §10.

**Теги не менялись в `FEAT-04` (этап 2).** Полный список выше актуален без правок: состав, узлы-носители и тексты те же, что в `FEAT-03`. Это подтверждено прогоном `testDebugUnitTest` (128/0) и компиляцией `:app:compileDebugAndroidTestKotlin` на коммите этапа 2; сам контракт зафиксирован в `docs/UI_UX_SPEC.md` §11.1.

## 7. Сохранение состояния
- `tictactoe_game_state` — `GameState` (поле, ход, статус, линия, счёт, `moveCount`), как в FEAT-01.
- `game_mode`, `bot_difficulty`, `first_mover` — строки-enum, пишутся только при отличии от дефолта, поэтому в PvP `SavedStateHandle` содержит только `tictactoe_game_state`.
- `bot_random_seed` — `Long`, создаётся лениво при первом ходе бота в `VS_BOT` и переживает поворот экрана/process death.
- `isBotThinking` не сохраняется: при восстановлении, если сейчас ход бота, он планируется заново.
- Состояние аналитики (`roundIndex`, `roundStartedAtMs`, `roundRestored`) в `SavedStateHandle` **не** пишется: это данные наблюдения, а не состояние игры.

## 8. Аналитика `FEAT-03` (`docs/ANALYTICS.md`)

**Точка инъекции.** Два последних параметра конструктора `TicTacToeViewModel` с дефолтами: `analytics: GameAnalytics = NoOpGameAnalytics` и `analyticsClock: () -> Long = System::currentTimeMillis`. `MainActivity` и все прежние вызовы `(handle)` / `(handle, dispatcher)` не меняются — по умолчанию аналитика no-op, поведение игры идентично `FEAT-02`.

**Карта эмиссии.**

| Место | Событие |
| :--- | :--- |
| `init` | `session_started` (`isRestored` = в handle уже был `STATE_KEY`); `round_started(INITIAL)` только для холодного старта |
| `onCellClicked` перед `applyState` | `move_made(actor=HUMAN)` |
| ход бота перед `applyState` | `move_made(actor=BOT)` — путь бота сведён в тот же `applyState` |
| `applyState` → `emitRoundFinishedIfNeeded` | `round_finished` только на переходе `IN_PROGRESS → терминальный` |
| `onNewGameClicked` | `round_abandoned(NEW_GAME)` (если было ≥ 1 хода) → `new_game_clicked` → `round_started(NEW_GAME)` |
| `onDifficultySelected` / `onFirstMoverSelected` / `onModeSelected` после гейта `EB-08` | `*_selected` → `round_abandoned(reason)` (если было ≥ 1 хода) → `round_started(trigger)` |

**Инварианты.** Exactly-once структурный: `round_finished` не имеет флага «уже отправлено», дубль невозможен по условию перехода. `round_abandoned` — только `IN_PROGRESS && moveCount > 0`. Восстановленный раунд не получает повторный `round_started`, а его `duration_ms = null` (длительность не выдумывается). В `PVP` `human_result = NOT_APPLICABLE`. Рекомпозиция UI событий не порождает: `ui/**` и `MainActivity` не ссылаются на `GameAnalytics`/`AnalyticsEvent` вообще.

## 9. Доступность и тема (`FEAT-03`, этап 3)

**Семантика клеток.** `contentDescription` — ровно «Клетка {n}, пусто|X|O» (формат зафиксирован androidTest). Дополнительно: `stateDescription` («свободно» / «занято X» / «занято O»; у линии победы — «…, выигрышная клетка»), `selected = true` для клеток выигрышной линии (победа не передаётся только цветом и линией), `onClickLabel` («Поставить X») для играбельной клетки и `disabled()` там, где действия нет: ход бота, занятая клетка, завершённый раунд. `role = Role.Button` сохранён.

**Live-region.** Индикатор хода (`turn_indicator` / `bot_thinking_indicator`) помечен `liveRegion = LiveRegionMode.Polite`: смена хода и финал раунда объявляются скринридером без перевода фокуса. Тексты и переключение тегов не изменились.

**Счёт.** Три отдельных `Text` с прежними `testTag` и текстом («X: 0», «O: 0», «Ничьи: 0») — они не сливаются в merged-узел, иначе `score_x` пропадёт из merged-дерева androidTest. У каждого своё чтение («Побед X: 0», «Побед O: 0», «Ничьих: 0»); раскладка — `FlowRow`, поэтому при `fontScale 2.0` элементы переносятся, а не обрезаются.

**Цели нажатия.** Чипы режима/сложности/первого хода обёрнуты в `minimumInteractiveComponentSize()` (визуально 32 dp, фактическая цель ≥ 48 dp). «Новая игра» — `fillMaxWidth()` + `heightIn(min = 52.dp)` (без жёсткой ширины, кнопка растёт с текстом при `fontScale 2.0`). Клетки — треть ширины поля, всегда ≥ 48 dp; кликабельная область совпадает с видимой.

**Тема и контраст.** `TicTacToeTheme(darkTheme = isSystemInDarkTheme())` — тёмная тема следует системе без правок `MainActivity`. Контраст на фактическом `surface` (светлая `#FEF7FF` — дефолт Material 3 1.3.0, тёмная `#1C1B1F`; `surface` не переопределяется): `primary` (X) 6.75:1 / 9.28:1, `tertiary` (O) 5.97:1 / 9.06:1 (порог 4.5:1), сетка — `outline` 4.44:1 / 5.03:1 (порог 3:1), `onSurfaceVariant` на `surfaceVariant` 6.21:1 / 8.64:1. Спека §2.1 называет светлую поверхность `#FFFBFE` (дефолт M3 1.1): фактические значения и пары проверяет `ProductionPaletteContrastTest` (FEAT-04 QA). Полная таблица пар — `docs/UI_UX_SPEC.md` §2.3.

**Reduced motion.** `ValueAnimator.areAnimatorsEnabled()` (API 26+, `minSdk 26`): при выключенных системных анимациях линия победы (300 мс) и появление символа (180 мс) используют `snap()`, итоговое состояние поля не меняется.

**Строковые ресурсы.** Литералы оставлены в коде: вынос в `strings.xml` не даёт выгоды на текущем объёме, а расхождение хотя бы в одном символе («Клетка %1$d, %2$s») ломает androidTest.

## 10. Оформление `FEAT-04` «Мягкий стол» (этап 2, `docs/UI_UX_SPEC.md`)

**Композиция.** Один `Column` с `fillMaxSize` + `background(background)` + `windowInsetsPadding(WindowInsets.safeDrawing)` + `verticalScroll`; горизонтальные поля 16 dp, верх 12 dp, низ 8 dp. Сверху вниз: `BrandHeader` → `ScoreRow` → `TurnBanner` → `BoardCard` → CTA → `SettingsCard`. CTA — сразу под полем и внутри того же скроллируемого `Column`; группа «Режим» в настройках — последняя (контракт `performScrollTo`/`assertIsDisplayed`, §4.1 спеки).

**Приватные композаблы (`ui/TicTacToeScreen.kt`).**

| Композабл | Что рисует | Значения |
| :--- | :--- | :--- |
| `BrandHeader` / `BrandMark` | марка X/O 28×28 dp + wordmark `Крестики-нолики` | марка декоративная, `clearAndSetSemantics`, штрих 2.5 dp |
| `ScoreRow` / `ScorePill` / `ScoreGlyphMark` | три пилюли счёта в `FlowRow` | высота ≥ 44 dp, радиус 14 dp, тень 1 dp, глиф 18 dp; текст — узел с `testTag` и своим чтением |
| `TurnBanner` / `BannerGlyph` | hero-статус: фон/рамка по состоянию, глиф 20 dp | рамка 1.5 dp, min 56 dp, радиус 16 dp; «бот думает» — статичные 3 точки (без спиннера), `animateColorAsState` 200 мс |
| `BoardCard` | карточка поля: `surface`, обводка `outline` 1 dp, тень 2 dp, padding 12 dp | внутри `Box` 1:1 с `testTag("board")` |
| `TicTacToeCell` | клетка + символ `Canvas`, press/hover-overlay, приглушение | кл. 12 dp, символ 0.34/6 dp, появление 180 мс, приглушение 200 мс (бот 0.45 / проигравшая 0.35) |
| `SettingsCard` / `GroupCaption` / `SettingsChip` | карточка настроек и `FilterChip` с галочкой | радиус 16 dp, рамка `outlineVariant`; чип 12 dp, цель ≥ 48 dp, заливка `secondaryContainer` + рамка `secondary` + `Icons.Filled.Check` 16 dp |
| `drawGrid` / `WinLine` | сетка 4 линии 2 dp; линия победы 7 dp | цвет `outline`; линия — цвет победителя, 300 мс, `clipRect` |

**`TicTacToeDimens`** (private object в конце файла) — все размеры §4.2/§5 (отступы экрана и групп, радиусы, тени, толщины, длительности 180/200/300 мс, альфы 0.45/0.35). Новых значений мимо него экран не вводит.

**Токены.** Палитра §2: `background` `#F4EEE6` / `#121110`, `surface` — дефолты M3 (`#FEF7FF` / `#1C1B1F`, не переопределяется), `surfaceVariant` `#F0E9E0` / `#2B2724`, `outline` `#7A736B` / `#918A82`; X — `primary` `#6D28D9` / `#C4B5FD`, O — `tertiary` `#BE123C` / `#FDA4AF`, золото выбора — `secondaryContainer` `#FEF3C7` / `#78350F`. Типографика §3: `headlineSmall` 24/32 SemiBold (hero), `titleLarge` 22/28 Bold (счёт), `titleMedium` 18/24 SemiBold (wordmark, CTA), `labelMedium` 12/16 (подписи групп), `labelLarge` 14/20 (чипы).

**Инвариант «не только цветом».** X и O различаются формой (штрихи/кольцо); ход и победа дублируются текстом состояния, глифом баннера и `selected`; выбранный чип — заливка + рамка + галочка + вес шрифта.

**Движение.** Все длительности ≤ 300 мс, бесконечных анимаций нет; `ValueAnimator.areAnimatorsEnabled()` читается один раз в `TicTacToeScreen` и передаётся вниз как `motionEnabled` — при выключенных системных анимациях всё сводится к `snap()`.
