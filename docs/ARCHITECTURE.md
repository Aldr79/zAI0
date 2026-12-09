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
- `ui/TicTacToeScreen.kt` — `TicTacToeScreen`: панель режима/сложности/первого хода, счёт, статус, Canvas-поле 3×3, кнопка «Новая игра», анимации, `testTag`, доступность.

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

Доступность и оформление описаны в §9.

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

**Цели нажатия.** Чипы режима/сложности/первого хода обёрнуты в `minimumInteractiveComponentSize()` (визуально 32 dp, фактическая цель ≥ 48 dp). «Новая игра» — `heightIn(min = 48.dp)` и `widthIn(min = 200.dp)` вместо жёсткой ширины, чтобы кнопка росла с текстом. Клетки — треть ширины поля, всегда ≥ 48 dp; кликабельная область совпадает с видимой.

**Тема и контраст.** `TicTacToeTheme(darkTheme = isSystemInDarkTheme())` — тёмная тема следует системе без правок `MainActivity`. Контраст на `surface` (`#FFFBFE` / `#1C1B1F`): `primary` 6.31:1 / 10.05:1, `tertiary` 6.31:1 / 10.08:1 (порог 4.5:1), сетка поля переведена с `outlineVariant` (1.66:1 / 1.83:1) на `outline` — 4.44:1 / 5.41:1.

**Reduced motion.** `ValueAnimator.areAnimatorsEnabled()` (API 26+, `minSdk 26`): при выключенных системных анимациях линия победы (300 мс) и появление символа (180 мс) используют `snap()`, итоговое состояние поля не меняется.

**Строковые ресурсы.** Литералы оставлены в коде: вынос в `strings.xml` не даёт выгоды на текущем объёме, а расхождение хотя бы в одном символе («Клетка %1$d, %2$s») ломает androidTest.
