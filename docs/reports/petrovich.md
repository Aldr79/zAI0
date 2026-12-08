📋 **Петька (android-dev) — FEAT-03: аналитика, круг 1**

Реализовал измерения по `docs/ANALYTICS.md` §5–§7 (этап 2). Поведение игры не менялось: по умолчанию `NoOpGameAnalytics`.

## Что сделано

- **`analytics/GameAnalytics.kt`** — `fun interface GameAnalytics` + `object NoOpGameAnalytics`.
- **`analytics/AnalyticsEvent.kt`** — `sealed interface` с 9 событиями и стабильным `name`; payload только enum/`Int`/`Long`/`Boolean`, ни одного `String`-поля.
- **`TicTacToeViewModel`** — два последних параметра с дефолтами (`analytics`, `analyticsClock`); `session_started` в `init`, `round_started(trigger)`, `move_made` до `applyState`, `round_finished` только на переходе `IN_PROGRESS → терминальный` в `applyState`, `round_abandoned` при `IN_PROGRESS && moveCount > 0`, настройки — только при реальном изменении.
- **Риск №1 закрыт:** ход бота уведён из `scheduleBotMoveIfNeeded` в тот же `applyState` — второго пути эмиссии нет.
- **Восстановленный раунд** не получает повторный `round_started`, `duration_ms = null`; `human_result` в PvP — `NOT_APPLICABLE`.

## Тесты

`testDebugUnitTest` — 122 / 0: 98 прежних без правок, `AnalyticsViewModelTest` 22, `AnalyticsEventContractTest` 3. `assembleDebug` и `:app:compileDebugAndroidTestKotlin` — успешно.

## Документы

`ARCHITECTURE.md` — пакет, классы, инъекция, карта эмиссии; `STATE.md` → `READY_FOR_QA`.

Кириллица в пути валит test worker — прогон из `C:\zai0-petka`. Этап 3 (UI/a11y) не начат: `ui/**` намеренно не тронут.
