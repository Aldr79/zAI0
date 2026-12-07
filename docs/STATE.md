# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/FEAT-02-bot-ai` (от `8134786`; FEAT-01 влит в `main` как `d594ca9`)
- **Текущая фича:** `FEAT-02` — ИИ-соперник (3 уровня сложности)
- **Спецификация:** `docs/SPEC_bot_ai.md`
- **Протокол QA:** `docs/qa/PROTOCOL_bot_ai.md`
- **Текущий статус:** `APPROVED`
- **Следующий агент:** `TL` — мерж PR `FEAT-02` и итоговая сводка планёрки
- **Счетчик попыток QA (`QA_ATTEMPT`):** `1 / 3`
- **Проверяемый коммит:** `a8e05a6` (доки) / `f58e703` (реализация) поверх `770983d`; QA-наборы добавлены поверх
- **QA-прогон 2026-12-07:** полный `testDebugUnitTest` — **98 тестов / 0 падений** (`BotEngineQaDeepTest` 11, `BotEngineTest` 12, `GameEngineQaTest` 21, `GameEngineTest` 15, `ExampleUnitTest` 1, `BotViewModelQaRaceTest` 7, `StateRestorationQaTest` 4, `TicTacToeBotViewModelTest` 15, `TicTacToeViewModelTest` 12); `assembleDebug` и `:app:compileDebugAndroidTestKotlin` — `BUILD SUCCESSFUL`, в том числе принудительно (`--rerun-tasks`), APK 9.5 МБ
- **Вердикт QA:** `HARD` непобедим при полном переборе (569 + 73 партии, 0 поражений); 25%-я ошибка только у `MEDIUM`; `EASY` равномерен; детерминизм `seed × 31 + moveCount` и восстановление после process death подтверждены; протухший ход отменяется при «Новой игре»/смене настроек; регрессий `FEAT-01` нет
- **Известное ограничение окружения:** кириллица в пути рабочей папки валит Gradle test worker (`ClassNotFoundException`); прогон выполнен из ASCII-копии того же дерева (`C:\qa-r4`) с `GRADLE_USER_HOME=C:\gradle-home`
- **Открытые не-блокеры:** B-10 (minor — сид генерируется лениво при первом ходе бота, а не в `init`), B-11 (CI не проверяет `feat/*`, наследие B-05)
- **Не проверено (нет эмулятора):** AC-B22 (индикатор и задержка на экране), визуальная часть AC-B23, живой поворот/process death
- **PR FEAT-02:** https://github.com/Aldr79/zAI0/pull/3
- **Базовая фича:** `FEAT-01` — `APPROVED`, PR #1 влит в `main` (`d594ca9`), код `0b3e097`; не переписывать
- **Обновлено:** 2026-12-07, Кузька (qa-engineer), QA-круг 1 FEAT-02
