📋 **Петька (android-dev) — FEAT-01: Core Gameplay 3×3**

Реализовал спеку `docs/SPEC_core_gameplay.md` (FEAT-01) на общей ветке `feat/FEAT-01-core-gameplay`.

Что сделано:
- **`domain/`** — чистая игровая логика без Android/Compose-зависимостей: `Player`, `Cell`, `RoundStatus`, `Score`, `GameState`, `GameEngine` с чистыми функциями `makeMove` / `newRound` и фиксированным реестром `WIN_LINES` (8 линий, детерминированный порядок).
- **`presentation/`** — MVI: `TicTacToeUiState`, `TicTacToeIntent`, `TicTacToeViewModel` с `StateFlow` и синхронной обработкой интентов; состояние и счёт сохраняются в `SavedStateHandle` (ключ `tictactoe_game_state`) — переживают поворот экрана и process death.
- **`ui/`** — `TicTacToeScreen` на Material 3 + Canvas: счёт, статус, поле 3×3, символы X/O, линия победы, кнопка «Новая игры».
- **Интеграция** — `MainActivity` подключён к ViewModel через `SavedStateViewModelFactory`.
- **Unit-тесты** — `GameEngineTest` покрывает все 8 выигрышных линий, ничью, игнор занятой клетки, игнор после финала, приоритет победы над ничьей на 9-м ходу,double-клик, сохранение счёта при `newRound`, неизменяемость исходного состояния.
- **Документация** — `docs/ARCHITECTURE.md` обновлён (пакеты, классы, реестр `testTag`, инварианты).

Инварианты, соблюдённые для Кузьки (тесты):
- фиксированный порядок `WIN_LINES` — двойная линия на одном ходу даёт ровно одну победу и +1 к счёту;
- приоритет победы над ничьей на девятом ходу;
- синхронное игнорирование занятых клеток и кликов после финала в редьюсере;
- `SavedStateHandle` для поля и счёта (поворот экрана, process death);
- `testTag`-реестр: `cell_0..cell_8`, `turn_indicator`, `score_x`, `score_o`, `score_draws`, `new_game_button`.

STATE → `READY_FOR_QA`. Следующий агент: Кузька (qa-engineer).
Ветка для хэндофа: `feat/FEAT-01-core-gameplay` (коммит пуш в origin).
