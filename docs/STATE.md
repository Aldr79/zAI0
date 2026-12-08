# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `refactor/tictactoe` (от `main` @ `d8d8479`; PR #1 и #3 влиты)
- **Текущая фича:** `FEAT-03` — инструментирование, продуктовая аналитика
- **Спецификация:** `docs/ANALYTICS.md`
- **Протокол QA:** будет создан на этапе QA (`docs/qa/PROTOCOL_analytics.md`)
- **Текущий статус:** `READY_FOR_DEV`
- **Следующий агент:** `Петька` (android-dev) — реализация контракта `GameAnalytics` / `AnalyticsEvent` и инъекции в `TicTacToeViewModel`
- **Счетчик попыток QA (`QA_ATTEMPT`):** `0 / 3`
- **Проверяемый коммит:** `d8d8479` (база ветки) + коммит доков аналитики (см. `git log -1 -- docs/ANALYTICS.md`)
- **Границы этапа реализации:** меняются `app/src/main/java/com/example/game/analytics/**` и `app/src/main/java/com/example/game/presentation/TicTacToeViewModel.kt` + новые тесты. `domain/**`, `ui/**`, `docs/SPEC_core_gameplay.md`, `docs/SPEC_bot_ai.md` не меняются: поведение игры прежнее, это рефакторинг
- **Регрессия:** 98 текущих unit-тестов обязаны остаться зелёными (аналитика по умолчанию — no-op, новые параметры конструктора с дефолтами, последние в списке)
- **Известное ограничение окружения:** кириллица в пути рабочей папки валит Gradle test worker (`ClassNotFoundException`); прогон выполнять из ASCII-копии дерева (`C:\qa-r4`, `C:\zai0-asc`) с `GRADLE_USER_HOME=C:\gradle-home`
- **Открытые не-блокеры (наследие FEAT-02):** B-10 (сид генерируется лениво при первом ходе бота), B-11 (CI не проверяет `feat/*`)
- **Общая ветка конвейера:** `refactor/tictactoe` — все три этапа (аналитика → разработка → QA) идут в один PR, PR собирает TL после QA
- **Обновлено:** 2026-12-08, Федька (game-analyst), этап 1 рефакторинга `FEAT-03`
