# Спецификация продуктовой аналитики — `FEAT-03`

Статус: `READY_FOR_DEV` · Этап: 1 (аналитика) · Реализация: этап 2 (`android-dev`) · Проверка: этап 3 (`qa-engineer`)

Документ описывает **измерительную модель продукта**, а не установку SDK. Источник событий — существующий `TicTacToeViewModel`; поведение игры (`FEAT-01`, `FEAT-02`) не меняется, меняется только то, что мы наблюдаем.

Изменяемые файлы этапа реализации: `app/src/main/java/com/example/game/analytics/*`, `app/src/main/java/com/example/game/presentation/TicTacToeViewModel.kt`, новые unit-тесты. `domain/**` и `ui/**` не меняются.

---

## 1. Назначение и границы

**Что решаем.** Игра работает, но мы не знаем:

- доходит ли новый игрок до первого хода и за сколько секунд;
- сколько раундов длится сессия и на каком раунде её бросают;
- что выбирают: PvP или бота, какую сложность;
- насколько бот «честный» на каждом уровне;
- возвращается ли игрок после поражения.

**Что НЕ решаем на этом этапе.** Привлечение (ASA/Ads), монетизация, retention-когорты — для них нужен провайдер и стабильный идентификатор. Мы проектируем KPI и события так, чтобы они считались позже, но **не включаем сеть, SDK и идентификаторы**.

**Принцип.** Событие — это факт, произошедший в игре, а не факт нажатия на кнопку. Нажатие, которое ничего не изменило (занятая клетка, повторный выбор активной настройки), событием не является.

---

## 2. Продуктовые вопросы

| # | Вопрос | На него отвечает |
| :--- | :--- | :--- |
| Q1 | Новый игрок доходит до первого хода? | воронка `session_started → move_made`, `time_to_first_move_ms` |
| Q2 | Как долго длится сессия в раундах? | `rounds_per_session`, `round_finished + round_abandoned` |
| Q3 | Почему раунды не доигрывают? | `round_abandoned.reason`, доля abandonment |
| Q4 | PvP или бот — что выбирают? | `round_started.mode`, `mode_selected` |
| Q5 | Насколько бот побеждает на каждом уровне? | `round_finished.human_result` по `difficulty` |
| Q6 | Возвращается ли игрок после поражения? | `round_finished(LOSS) → следующий round_started` |
| Q7 | Понятны ли настройки? | `mode_selected` / `difficulty_selected` / `new_game_clicked` на сессию |
| Q8 | Удержание D1/D7 (позже) | `session_started` по дням — **требует провайдера** |

Q1–Q7 полностью считаются из локального лога событий одной сессии. Q8 — целевая метрика, но вне границ этапа (см. §9).

---

## 3. KPI

Все метрики считаются по событиям §5; `session` = один экземпляр `TicTacToeViewModel` (поворот экрана сессию не создаёт, process death — создаёт).

| ID | KPI | Формула | Цель / ориентир | Трактовка |
| :--- | :--- | :--- | :--- | :--- |
| **KPI-01** | Активация | сессии с `move_made(actor=HUMAN, moveNumber=1)` ÷ `session_started` | ≥ 80 % | < 60 % → проблема первого экрана/онбординга |
| **KPI-02** | Время до первого хода | медиана `ts(move_made₁) − ts(session_started)` | ≤ 10 с | рост → непонятен интерфейс |
| **KPI-03** | Глубина сессии | `(round_finished + round_abandoned)` ÷ `session_started` | ≥ 2.5 раунда | < 1.5 → раунд не вовлекает |
| **KPI-04** | Завершаемость раунда | `round_finished` ÷ (`round_finished + round_abandoned`) | ≥ 85 % | падение → раунд слишком долгий/скучный |
| **KPI-05** | Abandonment | `round_abandoned` ÷ (`round_finished + round_abandoned`) | ≤ 15 % | разбивка по `reason` показывает, что именно прерывает |
| **KPI-06** | Доля VS_BOT | `round_started(mode=VS_BOT)` ÷ все `round_started` | информационный | < 20 % → режим не находят |
| **KPI-07** | Микс сложностей | доля `EASY/MEDIUM/HARD` среди `round_started(mode=VS_BOT)` | `EASY+MEDIUM` ≥ 70 % | много `HARD` при высоком проигрыше → фрустрация |
| **KPI-08** | Win rate против бота | `human_result=WIN` ÷ (`WIN+LOSS+DRAW`) по `difficulty` | `EASY` 55–70 %, `MEDIUM` 30–50 % | см. §3.1 |
| **KPI-09** | Реванш после поражения | `round_started` в той же сессии сразу после `round_finished(LOSS)` ÷ `round_finished(LOSS)` | ≥ 50 % | < 30 % → поражения отталкивают |
| **KPI-10** | Длина раунда | среднее `round_finished.moves` и `durationMs` | 6–9 ходов, 15–60 с | 9 ходов + 90 с → затянуто |
| **KPI-11** | Churn настроек | `(mode_selected + difficulty_selected + first_mover_selected)` ÷ `session_started` | ≤ 2 | много переключений → настройки неочевидны |
| **KPI-12** | D1 / D7 | активные на день N ÷ когорта дня 0 | D1 25–40 %, D7 10–20 % | **не считается локально**, блокировано провайдером |

### 3.1. Win rate как контроль качества бота

`HARD` — полный минимакс, человек не может выиграть (`AC-B` в `docs/SPEC_bot_ai.md`). Поэтому:

- `win_rate(HARD)` **обязан быть 0**; любое значение > 0 — сигнал регрессии `BotEngine`, а не «интересный игровой баланс»;
- `win_rate(EASY)` должен быть заметно выше 50 % (случайный бот);
- `win_rate(MEDIUM)` — целевая зона 30–50 % из-за 25 %-й ошибки; ниже 20 % → `MEDIUM` неотличим от `HARD`;
- при подключённой аналитике эти три числа читаются как автоматический алерт качества ИИ, без прогонов QA.

Пороговые значения — стартовые, пересматриваются после первых 2 недель реальных данных.

### 3.2. Дополнительные производные метрики (без новых событий)

- `rounds_to_first_abandon` — номер раунда, на котором сессия закончилась незавершённым раундом;
- **`activation_by_mode`** — `KPI-01` отдельно для `PVP` и `VS_BOT`;
- `settings_before_first_move` — сколько выборов настроек сделано до первого `move_made` (прокси «сложно начать»);
- `draw_share` — доля `round_finished(outcome=DRAW)`; на `HARD` высокий `draw_share` — признак опытных игроков.

---

## 4. Воронка

```
session_started
      │  KPI-01 / KPI-02
      ▼
round_started ──► первый move_made(actor=HUMAN, moveNumber=1)
      │                                   │
      │ KPI-05                            │
      ▼                                   ▼
round_abandoned                     round_finished
                                          │
                                          │ KPI-09
                                          ▼
                                    следующий round_started
```

| Шаг | Условие шага | Что ломается, если шаг не пройден |
| :--- | :--- | :--- |
| 1. Запуск | `session_started` | — (знаменатель) |
| 2. Старт раунда | `round_started.trigger = INITIAL` | раунд не создан — грубая ошибка |
| 3. Первый ход | `move_made(actor=HUMAN, moveNumber=1)` | не понял, куда нажимать |
| 4. Завершение | `round_finished` | бросил раунд (`round_abandoned.reason`) |
| 5. Следующий раунд | `round_started.trigger = NEW_GAME` после `round_finished` | доиграл, но не вернулся |

Конверсия шага = число сессий, дошедших до шага, ÷ число сессий на предыдущем шаге. Шаги 1–3 — по сессиям, шаги 4–5 — по раундам (в отчёте указываются оба среза).

---

## 5. Таксономия событий

### 5.1. Общие правила

1. **Имена** — `snake_case`, `[object]_[action]`, стабильны навсегда: переименование = новая версия схемы, а не правка строки.
2. **Значения полей** — только enum, `Int`, `Long`, `Boolean` и `null`. Никакого свободного текста, имён, e-mail, содержимого поля (кроме индекса клетки), никаких строк, введённых пользователем (их в игре и нет).
3. **Exactly-once**: событие эмитится в `ViewModel` ровно в точке, где состояние реально изменилось. Рекомпозиция Compose событий не порождает — UI не вызывает `track` вообще (§7.6).
4. **Повтор интента без изменения состояния** (занятая клетка, клик после финала, клик в ход бота, повторный выбор активной настройки) — **события нет**.
5. **Порядок** внутри одного интента фиксирован (§6) и проверяется тестом.
6. **Envelope** (`schema_version`, `session_id`, `event_seq`, `ts_ms`) в классы событий **не входит**: его добавляет декоратор на границе провайдера (§7.4). Домен остаётся чистым, без UUID и часов.
7. **Длительности** не выдумываются: если раунд был восстановлен после process death и начало не наблюдалось — `durationMs = null`.

### 5.2. Перечень событий

| # | Событие | Когда срабатывает | Payload |
| :--- | :--- | :--- | :--- |
| E1 | `session_started` | один раз в `init` `TicTacToeViewModel` (новая сессия) | `mode`, `difficulty`, `first_mover`, `is_restored`, `resumed_moves` |
| E2 | `mode_selected` | `ModeSelected`, только если режим реально изменился (после гейта EB-08) | `mode`, `previous_mode` |
| E3 | `difficulty_selected` | `DifficultySelected`, только при реальном изменении | `difficulty`, `previous_difficulty` |
| E4 | `first_mover_selected` | `FirstMoverSelected`, только при реальном изменении | `first_mover`, `previous_first_mover` |
| E5 | `round_started` | раунд становится доступен для хода | `round_index`, `mode`, `difficulty`, `first_mover`, `trigger` |
| E6 | `move_made` | принятый ход (состояние изменилось) | `actor`, `symbol`, `cell_index`, `move_number`, `mode`, `difficulty` |
| E7 | `round_finished` | переход `IN_PROGRESS → X_WON/O_WON/DRAW` | `round_index`, `outcome`, `winner`, `human_result`, `moves`, `duration_ms`, `mode`, `difficulty`, `first_mover` |
| E8 | `round_abandoned` | незавершённый раунд с ≥ 1 ходом выброшен действием игрока | `round_index`, `reason`, `moves`, `duration_ms`, `mode`, `difficulty` |
| E9 | `new_game_clicked` | каждый принятый `NewGameClicked` | `round_index`, `round_phase`, `moves` |

### 5.3. Поля: типы и допустимые значения

| Поле | Тип | Значения / смысл |
| :--- | :--- | :--- |
| `mode` | `GameMode` | `PVP`, `VS_BOT` (доменный enum, wire: `pvp`, `vs_bot`) |
| `previous_mode` | `GameMode` | предыдущее значение конфигурации |
| `difficulty` | `BotDifficulty` | `EASY`, `MEDIUM`, `HARD` (wire: `easy`, `medium`, `hard`); в `PVP` значение берётся из `BotConfig` и **не используется в отчётах** без фильтра `mode=VS_BOT` |
| `first_mover` | `FirstMover` | `HUMAN`, `BOT` (wire: `human`, `bot`) |
| `is_restored` | `Boolean` | `true`, если `SavedStateHandle` уже содержал сохранённое состояние на момент `init` |
| `resumed_moves` | `Int` | `moveCount` восстановленного раунда, `0` для холодного старта |
| `round_index` | `Int` | номер раунда в сессии, с `1`; растёт на каждом `round_started` |
| `trigger` | `RoundStartTrigger` | `INITIAL`, `NEW_GAME`, `DIFFICULTY_CHANGED`, `FIRST_MOVER_CHANGED`, `MODE_CHANGED` |
| `actor` | `MoveActor` | `HUMAN`, `BOT` |
| `symbol` | `Player` | `X`, `O` (wire: `x`, `o`) — чей это ход |
| `cell_index` | `Int` | `0..8`, построчно |
| `move_number` | `Int` | `1..9`, равно `moveCount` **после** хода |
| `outcome` | `RoundStatus` | только `X_WON`, `O_WON`, `DRAW`; `IN_PROGRESS` запрещён |
| `winner` | `Player?` | `X`/`O` при победе, `null` при ничьей |
| `human_result` | `HumanResult` | `WIN`, `LOSS`, `DRAW`, `NOT_APPLICABLE` (в `PVP`) |
| `moves` | `Int` | `moveCount` завершённого/брошенного раунда |
| `duration_ms` | `Long?` | от `round_started` до события; `null`, если раунд восстановлен из `SavedStateHandle` |
| `reason` | `AbandonReason` | `NEW_GAME`, `DIFFICULTY_CHANGED`, `FIRST_MOVER_CHANGED`, `MODE_CHANGED` |
| `round_phase` | `RoundPhase` | `IN_PROGRESS`, `FINISHED` — статус раунда **до** сброса |

### 5.4. Правила дедупликации и порядка

**Порядок внутри одного действия (проверяется AC-AL-15/16/18):**

| Действие | Канонический порядок |
| :--- | :--- |
| холодный старт | `session_started` → `round_started(INITIAL)` |
| `CellClicked` (ход) | `move_made` → [`round_finished`] |
| `NewGameClicked` | [`round_abandoned(NEW_GAME)`] → `new_game_clicked` → `round_started(NEW_GAME)` |
| `DifficultySelected` (изменение) | `difficulty_selected` → [`round_abandoned(DIFFICULTY_CHANGED)`] → `round_started(DIFFICULTY_CHANGED)` |
| `FirstMoverSelected` (изменение) | `first_mover_selected` → [`round_abandoned(FIRST_MOVER_CHANGED)`] → `round_started(FIRST_MOVER_CHANGED)` |
| `ModeSelected` (изменение) | `mode_selected` → [`round_abandoned(MODE_CHANGED)`] → `round_started(MODE_CHANGED)` |

Квадратные скобки — событие опционально.

**Дедупликация:**

- `session_started` — **один на экземпляр** `ViewModel`. Поворот экрана ViewModel не пересоздаёт → дубля нет. Process death пересоздаёт → это новая сессия, дублем не считается.
- `round_finished` — только на переходе `IN_PROGRESS → терминальный статус`, ровно один раз на раунд (см. §7.5, единая точка детекции). Клики после финала не порождают ни `move_made`, ни повторный `round_finished`.
- `round_abandoned` — только если предыдущий раунд был `IN_PROGRESS` **и** `moves ≥ 1`. Бросок пустого раунда (0 ходов) не считается прерванным — ничего не начиналось.
- Настройки — только реальные переходы значения (гейты `EB-08` уже есть в коде и остаются единственным источником истины).
- «Новая игра» после завершённого раунда — **не** abandonment: `round_abandoned` не эмитится, `new_game_clicked(round_phase=FINISHED)` эмитится.
- Повторный `CellClicked` по уже занятой клетке: `GameEngine.makeMove` вернёт тот же объект, `after == before` → выхода из функции до эмиссии нет события.
- При восстановлении сессии с незавершённым раундом `round_started` **не** эмитится повторно (раунд начался до process death): единственное событие — `session_started(is_restored=true, resumed_moves=N)`.
- Ключ сквозной дедупликации на стороне провайдера (если понадобится): `session_id + event_seq`.

---

## 6. Контракт для разработки

### 6.1. Файлы

```
app/src/main/java/com/example/game/analytics/GameAnalytics.kt   // интерфейс + no-op
app/src/main/java/com/example/game/analytics/AnalyticsEvent.kt  // enums + sealed interface
app/src/test/java/com/example/game/presentation/AnalyticsViewModelTest.kt
app/src/test/java/com/example/game/analytics/AnalyticsEventContractTest.kt
```

Пакет `com.example.game.analytics`. Запрещено: `android.*`, `androidx.*`, `Context`, `Log`, сеть, корутины, `System.currentTimeMillis()` внутри событий. Разрешена зависимость только от `com.example.game.domain.*`.

### 6.2. `GameAnalytics.kt`

```kotlin
package com.example.game.analytics

/**
 * Единственная точка отправки аналитики.
 * Инварианты: реализация НЕ бросает исключений, НЕ блокирует вызывающий поток,
 * не содержит сети и не знает про Android. По умолчанию — no-op.
 */
fun interface GameAnalytics {
    fun track(event: AnalyticsEvent)
}

object NoOpGameAnalytics : GameAnalytics {
    override fun track(event: AnalyticsEvent) = Unit
}
```

`fun interface` (SAM) эквивалентен `interface` из постановки и позволяет в тестах писать `GameAnalytics { events += it }`.

### 6.3. `AnalyticsEvent.kt`

```kotlin
package com.example.game.analytics

import com.example.game.domain.BotDifficulty
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus

enum class MoveActor { HUMAN, BOT }
enum class RoundStartTrigger { INITIAL, NEW_GAME, DIFFICULTY_CHANGED, FIRST_MOVER_CHANGED, MODE_CHANGED }
enum class AbandonReason { NEW_GAME, DIFFICULTY_CHANGED, FIRST_MOVER_CHANGED, MODE_CHANGED }
enum class HumanResult { WIN, LOSS, DRAW, NOT_APPLICABLE }
enum class RoundPhase { IN_PROGRESS, FINISHED }

sealed interface AnalyticsEvent {
    /** Стабильное wire-имя; меняется только вместе с версией схемы. */
    val name: String

    data class SessionStarted(
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover,
        val isRestored: Boolean,
        val resumedMoves: Int
    ) : AnalyticsEvent { override val name: String get() = "session_started" }

    data class ModeSelected(
        val mode: GameMode,
        val previousMode: GameMode
    ) : AnalyticsEvent { override val name: String get() = "mode_selected" }

    data class DifficultySelected(
        val difficulty: BotDifficulty,
        val previousDifficulty: BotDifficulty
    ) : AnalyticsEvent { override val name: String get() = "difficulty_selected" }

    data class FirstMoverSelected(
        val firstMover: FirstMover,
        val previousFirstMover: FirstMover
    ) : AnalyticsEvent { override val name: String get() = "first_mover_selected" }

    data class RoundStarted(
        val roundIndex: Int,
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover,
        val trigger: RoundStartTrigger
    ) : AnalyticsEvent { override val name: String get() = "round_started" }

    data class MoveMade(
        val actor: MoveActor,
        val symbol: Player,
        val cellIndex: Int,
        val moveNumber: Int,
        val mode: GameMode,
        val difficulty: BotDifficulty
    ) : AnalyticsEvent { override val name: String get() = "move_made" }

    data class RoundFinished(
        val roundIndex: Int,
        val outcome: RoundStatus,
        val winner: Player?,
        val humanResult: HumanResult,
        val moves: Int,
        val durationMs: Long?,
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover
    ) : AnalyticsEvent { override val name: String get() = "round_finished" }

    data class RoundAbandoned(
        val roundIndex: Int,
        val reason: AbandonReason,
        val moves: Int,
        val durationMs: Long?,
        val mode: GameMode,
        val difficulty: BotDifficulty
    ) : AnalyticsEvent { override val name: String get() = "round_abandoned" }

    data class NewGameClicked(
        val roundIndex: Int,
        val roundPhase: RoundPhase,
        val moves: Int
    ) : AnalyticsEvent { override val name: String get() = "new_game_clicked" }
}
```

Wire-имена полей (snake_case) фиксированы в §5.3; маппинг Kotlin → wire делает адаптер провайдера, не события.

### 6.4. Точка инъекции

```kotlin
class TicTacToeViewModel @JvmOverloads constructor(
    private val savedStateHandle: SavedStateHandle,
    private val botDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val analytics: GameAnalytics = NoOpGameAnalytics,
    private val analyticsClock: () -> Long = System::currentTimeMillis
) : ViewModel()
```

- Оба новых параметра — **последние, с дефолтами**: все текущие вызовы `TicTacToeViewModel(handle)` и `TicTacToeViewModel(handle, dispatcher)` в 98 тестах и в `MainActivity` компилируются без изменений; поведение без аналитики идентично текущему (no-op).
- `analyticsClock` — только для `durationMs` и `roundStartedAtMs`; в тестах подменяется лямбдой с ручным временем.
- Состояние аналитики в `SavedStateHandle` **не** пишется.

### 6.5. Карта эмиссии (реализация — механическая)

| Место в `TicTacToeViewModel` | Действие |
| :--- | :--- |
| `init`, сразу после восстановления `config` и `GameState` | `analytics.track(SessionStarted(...))`; `analyticsClock()` → `roundStartedAtMs`, `roundRestored = hadState`; затем `roundIndex = 1`; если `!hadState` → `track(RoundStarted(1, …, INITIAL))` |
| `onCellClicked`, **перед** `applyState(after, config)` | `track(MoveMade(HUMAN, symbol = before.currentPlayer, cellIndex = index, moveNumber = after.moveCount, …))`; в `VS_BOT` `before.currentPlayer` всегда равен `config.humanSymbol` (гейт выше). Порядок `move_made → round_finished` обеспечивается тем, что финал эмитит `applyState` |
| ход бота (`scheduleBotMoveIfNeeded`, **перед** применением `next`) | `track(MoveMade(BOT, config.botSymbol, cellIndex = move, moveNumber = next.moveCount, …))`, затем `applyState(next, config)`; путь бота **обязан** проходить через ту же функцию завершения раунда (§6.6) |
| `onNewGameClicked` | `abandonIfNeeded(NEW_GAME)` → `track(NewGameClicked(roundIndex, phase, moves))` → `track(RoundStarted(++roundIndex, …, NEW_GAME))`; `roundStartedAtMs = now`, `roundRestored = false` |
| `onDifficultySelected` (после гейта) | `track(DifficultySelected(...))` → `abandonIfNeeded(DIFFICULTY_CHANGED)` → `track(RoundStarted(...))` |
| `onFirstMoverSelected` (после гейта) | `track(FirstMoverSelected(...))` → `abandonIfNeeded(FIRST_MOVER_CHANGED)` → `track(RoundStarted(...))` |
| `onModeSelected` (после гейта) | `track(ModeSelected(...))` → `abandonIfNeeded(MODE_CHANGED)` → `track(RoundStarted(...))` |

`abandonIfNeeded(reason)` — приватный хелпер: `if (status == IN_PROGRESS && moveCount > 0) track(RoundAbandoned(...))`, `durationMs` = `null`, если `roundRestored`, иначе `now - roundStartedAtMs`.

### 6.6. Единая точка завершения раунда (гарантия exactly-once)

Все изменения состояния проходят через `applyState`/точку записи `_uiState`. Рекомендуемая реализация:

```kotlin
private fun applyState(gameState: GameState, config: BotConfig) {
    val previous = _uiState.value
    savedStateHandle[STATE_KEY] = gameState
    writeConfig(config)
    _uiState.value = TicTacToeUiState.fromGameState(gameState).withConfig(config)
    emitRoundFinishedIfNeeded(gameState, config, previous)
    scheduleBotMoveIfNeeded()
}

private fun emitRoundFinishedIfNeeded(next: GameState, config: BotConfig, previous: TicTacToeUiState) {
    if (previous.status != RoundStatus.IN_PROGRESS) return
    if (next.status == RoundStatus.IN_PROGRESS) return
    analytics.track(
        AnalyticsEvent.RoundFinished(
            roundIndex = roundIndex,
            outcome = next.status,
            winner = when (next.status) {
                RoundStatus.X_WON -> Player.X
                RoundStatus.O_WON -> Player.O
                else -> null
            },
            humanResult = humanResult(next, config),
            moves = next.moveCount,
            durationMs = if (roundRestored) null else analyticsClock() - roundStartedAtMs,
            mode = config.mode,
            difficulty = config.difficulty,
            firstMover = config.firstMover
        )
    )
}
```

Условие «предыдущий `IN_PROGRESS`, новый терминальный» делает дубль невозможным структурно, без флагов «уже отправлено». Ветку хода бота в `scheduleBotMoveIfNeeded` нужно перевести на тот же `applyState` (сейчас она пишет `_uiState` напрямую) — иначе появится второй, расходящийся путь эмиссии.

`humanResult`: `PVP → NOT_APPLICABLE`; `VS_BOT` → `X_WON`/`O_WON` сравниваются с `config.humanSymbol` → `WIN`/`LOSS`; `DRAW → DRAW`.

### 6.7. Краевые случаи для реализации

| Кейс | Ожидание |
| :--- | :--- |
| Клик по занятой клетке | событий нет |
| Клик после финала раунда | событий нет |
| Клик человека в ход бота / пока `isBotThinking` | событий нет |
| `ModeSelected` с тем же режимом | событий нет |
| `DifficultySelected`/`FirstMoverSelected` с тем же значением | событий нет |
| `NewGameClicked` на пустом раунде (0 ходов) | `new_game_clicked` + `round_started`, без `round_abandoned` |
| `NewGameClicked` после финала | `new_game_clicked(FINISHED)` + `round_started`, без `round_abandoned` |
| Смена настроек на пустом раунде | `*_selected` + `round_started`, без `round_abandoned` |
| Восстановленный незавершённый раунд, потом финал | `duration_ms = null` |
| Протухший ход бота после «Новой игры» | `move_made` не эмитится (ход не применён) |
| Аналитика не передана | no-op, ни одного исключения, поведение идентично текущему |

---

## 7. Приёмочные критерии (`AC-AL`)

Формат Given/When/Then, проверяются unit-тестами (`AnalyticsViewModelTest`, `AnalyticsEventContractTest`). `RecordingAnalytics` — `GameAnalytics` с `MutableList<AnalyticsEvent>` и счётчиком вызовов.

**AC-AL-01 — обратная совместимость.** Given `TicTacToeViewModel(handle)` без аналитики, When выполнена любая последовательность интентов, Then исключений нет и поведение `uiState` идентично текущему; все существующие 98 тестов зелёные без правок.

**AC-AL-02 — сессия ровно один раз.** Given `RecordingAnalytics`, When создан холодный ViewModel, Then в логе ровно один `SessionStarted(mode=PVP, difficulty=MEDIUM, firstMover=HUMAN, isRestored=false, resumedMoves=0)`.

**AC-AL-03 — сессия не дублируется интентами.** Given созданный ViewModel, When выполнены ход, «Новая игра», смена режима и сложности, Then `SessionStarted` в логе по-прежнему один.

**AC-AL-04 — восстановление сессии.** Given `SavedStateHandle` с `STATE_KEY` (поле с X в клетке 4, `moveCount=1`, `IN_PROGRESS`), When создан ViewModel с `RecordingAnalytics`, Then один `SessionStarted(isRestored=true, resumedMoves=1)` и **нет** `RoundStarted`.

**AC-AL-05 — старт раунда на холодном старте.** Given холодный ViewModel, When создан, Then последнее событие — `RoundStarted(roundIndex=1, trigger=INITIAL)`.

**AC-AL-06 — режим только при изменении.** Given `PVP`, When `ModeSelected(PVP)`, Then `ModeSelected` в логе нет; When `ModeSelected(VS_BOT)`, Then ровно один `ModeSelected(mode=VS_BOT, previousMode=PVP)`.

**AC-AL-07 — сложность и первый ход только при изменении.** Given `VS_BOT, difficulty=MEDIUM, firstMover=HUMAN`, When `DifficultySelected(MEDIUM)` и `FirstMoverSelected(HUMAN)`, Then этих событий нет; When `DifficultySelected(HARD)` и `FirstMoverSelected(BOT)`, Then по одному `DifficultySelected(HARD, MEDIUM)` и `FirstMoverSelected(BOT, HUMAN)` с `previous*` заполненными.

**AC-AL-08 — ход человека.** Given холодный `PVP`, When `CellClicked(0)`, Then ровно один `MoveMade(actor=HUMAN, symbol=X, cellIndex=0, moveNumber=1, mode=PVP)` и нет `RoundFinished`.

**AC-AL-09 — отброшенные клики не трекаются.** Given `PVP` с ходом в клетку 0, When `CellClicked(0)` ещё раз, Then новых `MoveMade` нет. Given `VS_BOT` с `firstMover=BOT` (ход бота), When человек жмёт клетку до хода бота, Then `MoveMade(actor=HUMAN)` нет.

**AC-AL-10 — ход бота отдельно.** Given `VS_BOT, firstMover=BOT`, When продвинут `StandardTestDispatcher` и бот сходил, Then ровно один `MoveMade(actor=BOT, symbol=X, moveNumber=1)`; следующий ход человека — `MoveMade(actor=HUMAN, symbol=O)`.

**AC-AL-11 — победа с длительностью.** Given `PVP`, часы-лямбда `now` отдаёт 1000 на старте раунда и 4000 на последнем ходе, When X выигрывает на 5-м ходу, Then ровно один `RoundFinished(outcome=X_WON, winner=X, humanResult=NOT_APPLICABLE, moves=5, durationMs=3000)`.

**AC-AL-12 — ничья.** Given сценарий на 9 ходов без линии, When применён 9-й ход, Then `RoundFinished(outcome=DRAW, winner=null, moves=9)`.

**AC-AL-13 — финал не дублируется.** Given завершённый раунд, When сделано ещё 3 клика по полю, Then `RoundFinished` ровно один, `MoveMade` не добавились.

**AC-AL-14 — длительность не выдумывается.** Given восстановленный из `SavedStateHandle` незавершённый раунд, When он завершён, Then `RoundFinished.durationMs == null`.

**AC-AL-15 — «Новая игра» посреди раунда.** Given раунд с 3 ходами, When `NewGameClicked`, Then подряд: `RoundAbandoned(reason=NEW_GAME, moves=3, roundIndex=1)`, `NewGameClicked(roundPhase=IN_PROGRESS, moves=3, roundIndex=1)`, `RoundStarted(roundIndex=2, trigger=NEW_GAME)`; `RoundFinished` нет.

**AC-AL-16 — «Новая игра» после финала.** Given завершённый раунд, When `NewGameClicked`, Then `RoundAbandoned` нет; есть `NewGameClicked(roundPhase=FINISHED)` и `RoundStarted(trigger=NEW_GAME)`.

**AC-AL-17 — пустой раунд не прерывается.** Given холодный старт без ходов, When `NewGameClicked`, Then `RoundAbandoned` нет; есть `NewGameClicked(roundPhase=IN_PROGRESS, moves=0)` и `RoundStarted`.

**AC-AL-18 — смена режима прерывает раунд.** Given `PVP` с 2 ходами, When `ModeSelected(VS_BOT)`, Then порядок: `ModeSelected`, `RoundAbandoned(reason=MODE_CHANGED, moves=2)`, `RoundStarted(trigger=MODE_CHANGED, mode=VS_BOT)`.

**AC-AL-19 — exactly-once при повторе интента.** Given `PVP`, When `CellClicked(3)` дважды подряд, Then `MoveMade` ровно один, а `analytics.track` вызван ровно столько раз, сколько событий в логе (нет «скрытых» дублей).

**AC-AL-20 — нет трекинга в UI.** When выполнен поиск `GameAnalytics`/`AnalyticsEvent` в `app/src/main/java/com/example/game/ui/` и `MainActivity.kt`, Then совпадений нет (события рождаются только в `presentation` и `analytics`).

**AC-AL-21 — нет свободного текста и PII.** When рефлексией обойдены все `data class`-наследники `AnalyticsEvent`, Then ни одно свойство не имеет типа `String`; типы — только enum, `Int`, `Long`, `Boolean` и nullable-версии enum.

**AC-AL-22 — стабильные имена.** When для каждого события прочитано `name`, Then значения равны строкам §5.2 (`session_started` … `new_game_clicked`); ведущее `name`-поле присутствует у каждого наследника.

**AC-AL-23 — no-op не ломает тесты.** When `GameAnalytics` не передан (все текущие тесты), Then `NoOpGameAnalytics` не аллоцирует состояние и не влияет на `uiState` и тайминги бота.

---

## 8. Приватность и границы

- **Локальность.** До подключения провайдера события не покидают устройство: дефолт — `NoOpGameAnalytics`, сетевого кода нет, разрешений нет. Провайдер — отдельная задача (`FEAT-04`, вне этапа).
- **Никаких идентификаторов.** Нет Advertising ID, Android ID, IMEI, `Settings.Secure.ANDROID_ID`, install referrer, IP/гео, e-mail, имени профиля. `session_id` из envelope — случайный UUID v4, живёт только в памяти одной сессии, ни с чем не связывается и не переживает process death; это не идентификатор устройства или человека.
- **Никаких строк от пользователя.** В игре нет ввода текста; в payload нет `String` полей вообще (AC-AL-21).
- **Минимум данных.** Содержимое поля не передаётся: только `cell_index` конкретного хода — этого достаточно для KPI и недостаточно для восстановления личности.
- **Контроль.** При появлении провайдера: явный consent-экран, opt-out в настройках, отсутствие событий до согласия, документированный список полей и срок хранения, удаление по запросу. До этого — ни одного сетевого вызова.

### 8.1. Осознанно НЕ трекаем

| Что | Почему |
| :--- | :--- |
| Персональные данные, аккаунт, e-mail, телефон | нет аккаунтов; не нужны для продукта |
| Advertising ID / GAID / Android ID / IMEI | рекламы нет; идентификатор не нужен для продуктовых вопросов |
| Геолокация, IP, язык системы | не отвечает ни на один вопрос §2 |
| Устройство, модель, версия ОС | полезно, но требует `Context`; появится в envelope провайдера, не в домене |
| Полное состояние поля, история партии | избыточно и позволяет восстанавливать стиль игры; для KPI хватает агрегатов |
| Нажатия, не изменившие состояние (занятая клетка, повторный выбор настройки) | шум, завышает вовлечённость |
| Время «Бот думает…» | техническая константа 600 мс, продуктового смысла нет |
| Момент выхода/сворачивания приложения | ненадёжно на Android; abandonment считается по следующим действиям |
| Текст ошибок, стектрейсы | это Crashlytics/логи, другая подсистема |

### 8.2. Известные ограничения измерения

1. **Abandonment после process death** не наблюдается: если процесс убит посреди раунда, `round_abandoned` не будет — некому отправить событие. Недосчёт, приемлемый для KPI-05 (смещение в сторону завышения завершаемости).
2. **Незавершённая последняя сессия** (игрок закрыл приложение) не даёт `round_abandoned` по той же причине; это осознанно, а не баг.
3. **`round_index` восстановленной сессии** начинается с 1 для восстановленного раунда, у которого `round_started` не эмитился; абсолютная нумерация между сессиями не сквозная.
4. **D1/D7** не считаются до появления провайдера и стабильного (не персонального) ключа сессий.
5. **`difficulty` в `PVP`** присутствует в payload, но информативно только под фильтром `mode=VS_BOT`.

---

## 9. Следующие шаги (вне этапа)

- `FEAT-04` — адаптер провайдера + envelope-декоратор (`schema_version=1`, `session_id`, `event_seq`, `ts_ms`), consent-гейт, локальный буфер и ретраи. Контракт §6 от этого не меняется.
- Дашборды: воронка активации (KPI-01/02), глубина и abandonment по `reason` (KPI-03/04/05), win rate по сложности (KPI-08) как алерт качества бота.
- После 2 недель данных — калибровка порогов §3 и решение о включении D1/D7 в релизные цели.
