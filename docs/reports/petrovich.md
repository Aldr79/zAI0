📋 **Петька (android-dev) — FEAT-02: ИИ-соперник, круг 1**

Реализована фича по `docs/SPEC_bot_ai.md` на ветке `feat/FEAT-02-bot-ai` (коммит `f58e703` поверх аналитического `770983d`). Домен и UI `FEAT-01` не переписаны: бот ходит тем же `GameEngine.makeMove`, победы/ничьи/линия/счёт считаются идентично PvP.

## Что сделано

- **`domain/BotConfig.kt`** — `GameMode` (`PVP`/`VS_BOT`), `BotDifficulty` (`EASY`/`MEDIUM`/`HARD`), `FirstMover` (`HUMAN`/`BOT`), `BotConfig` с вычисляемыми `humanSymbol`/`botSymbol`. В доменный `GameState` не добавлено — контракт `FEAT-01` не менялся.
- **`domain/BotEngine.kt`** — `chooseMove(state, difficulty, random)`:
  - `EASY` — равномерный случайный ход в пустую клетку;
  - `MEDIUM` — с вероятностью `0.25` случайный ход, иначе оптимальный (ошибка только на MEDIUM);
  - `HARD` — полный alpha-beta минимакс, никогда не проигрывает, tie-break по наименьшему индексу (перебор `0..8`, строгое `>`);
  - `mixSeed(seed, moveCount) = seed * 31 + moveCount`, `BOT_THINK_DELAY_MS = 600`.
- **`presentation/TicTacToeViewModel.kt`**
  - новые интенты `ModeSelected` / `DifficultySelected` / `FirstMoverSelected`; состояние расширено `config`, `isBotThinking`, `humanSymbol`, `botSymbol`;
  - задержка хода 600 мс через `viewModelScope` + генерационный токен: «Новая игра» и смена настроек инвалидируют протухший ход;
  - клики человека в `VS_BOT` игнорируются, пока `isBotThinking` или ход не его;
  - смена режима сбрасывает поле и счёт; смена сложности/первого хода — новый раунд с сохранением счёта; повторный выбор — no-op;
  - `SavedStateHandle`: `game_mode`, `bot_difficulty`, `first_mover` пишутся только при отличии от дефолта, `bot_random_seed` — лениво, при первом ходе бота. В PvP handle содержит только `tictactoe_game_state`, как в `FEAT-01` (это проверил QA-тест `StateRestorationQaTest`, сначала падал и был исправлен).
- **`ui/TicTacToeScreen.kt`** — панель `settings_panel` с чипами режима, сложности и первого хода (только в `VS_BOT`), `human_symbol_label`, `bot_thinking_indicator`, приглушение и блокировка клеток во время раздумий. Все теги и инварианты `FEAT-01` сохранены.
- **Тесты разработчика:** `BotEngineTest` (12) и `TicTacToeBotViewModelTest` (15) покрывают AC-B01…AC-B25 по слоям. QA-наборы (`GameEngineQaTest`, `TicTacToeViewModelTest`, `TicTacToeScreenTest`, `StateRestorationQaTest`) не изменялись.

## Локальная проверка

```
gradlew testDebugUnitTest  -> BUILD SUCCESSFUL, 80 tests / 0 failures
  BotEngineTest                 12 / 0
  TicTacToeBotViewModelTest     15 / 0
  GameEngineQaTest              21 / 0
  TicTacToeViewModelTest        12 / 0
  StateRestorationQaTest         4 / 0
  GameEngineTest                15 / 0
  ExampleUnitTest                1 / 0
gradlew :app:compileDebugAndroidTestKotlin -> BUILD SUCCESSFUL
gradlew :app:assembleDebug                 -> BUILD SUCCESSFUL
```

Окружение: Windows, JDK 17.0.17 (Temurin), Android SDK 34 (`C:\Android\sdk`), Gradle 8.9, `GRADLE_USER_HOME=C:\gradle-home-fresh`.

**Ограничение окружения:** кириллица в пути рабочей папки валит Gradle test worker (`ClassNotFoundException`), поэтому прогон выполнен из ASCII-копии того же дерева (`C:\zai0-asc2`) с теми же исходниками. UI-набор `connectedDebugAndroidTest` без эмулятора не запускается — проверена только компиляция; AC-B22 по визуальной задержке индикатора остаётся за QA с эмулятором.

STATE → `READY_FOR_QA`, QA_ATTEMPT `0/3`. Следующий агент: Кузька (qa-engineer).
