# Архитектура проекта (Single Source of Truth)

## 1. Стек
- Kotlin 2.0.21, Jetpack Compose (Material 3), Clean Architecture + MVI (`StateFlow` + `Channel`).
- Тесты: JUnit 5, MockK, Turbine, `StandardTestDispatcher`, Compose UI Test.

## 2. Структура пакетов (`com.example.game`)
- `domain/` — чистая игровая логика и State Machine (без Android/Compose-зависимостей)
- `presentation/` — ViewModel, UiState, UiIntent
- `ui/` — Compose-экраны и компоненты

## 3. Реестр ключевых классов
- `MainActivity.kt` — точка входа, подключает `TicTacToeViewModel` через `SavedStateViewModelFactory` и экран `TicTacToeScreen`.
- `domain/GameState.kt` — `Player`, `Cell`, `RoundStatus`, `Score`, `GameState` (все `Serializable` для `SavedStateHandle`).
- `domain/GameEngine.kt` — `GameEngine` с чистыми функциями `makeMove` / `newRound` и фиксированным реестром `WIN_LINES`.
- `presentation/TicTacToeViewModel.kt` — `TicTacToeViewModel` (интенты → `GameEngine` → `StateFlow<UiState>`, сохранение в `SavedStateHandle`), `TicTacToeUiState`, `TicTacToeIntent`.
- `ui/TicTacToeScreen.kt` — `TicTacToeScreen`: счёт, статус, Canvas-поле 3×3, кнопка «Новая игра», анимации, `testTag`, доступность.

## 4. Инварианты домена (соблюдаются при реализации)
- Поле всегда ровно 9 клеток, индексация `0..8` построчно.
- Первыми ходят X; после хода активный игрок меняется.
- Занятая клетка и клик после финала игнорируются синхронно в редьюсере `makeMove`.
- Победа имеет приоритет над ничьей на 9-м ходу.
- Фиксированный порядок `WIN_LINES`: двойная линия на одном ходу = одна победа, счёт +1.
- Все переходы — чистые функции; состояние не мутируется.

## 5. Реестр семантических тегов (`Modifier.testTag`)

| `testTag` | Элемент | Примечание |
| :--- | :--- | :--- |
| `tictactoe_screen` | корневой контейнер экрана | для smoke-проверок |
| `board` | контейнер/Canvas поля | |
| `cell_0` … `cell_8` | интерактивные клетки | индекс = позиция 0..8; `clickable`/`semantics` на каждой клетке |
| `turn_indicator` | текст статуса (`Ход: X` и т.п.) | |
| `score_x` | текст счёта X | текст вида `X: 1` |
| `score_o` | текст счёта O | |
| `score_draws` | текст ничьих | `Ничьи: 1` |
| `new_game_button` | кнопка «Новая игра» | |

Доступность: `contentDescription` клетки — `Клетка <n>, пусто` / `Клетка <n>, X` / `Клетка <n>, O` (n = 1..9), роль `Button` у клетки, минимальная зона нажатия ≥ 48 dp.

## 6. Сохранение состояния
Поле, текущий ход, статус, линия победы и счёт переживают поворот экрана и process death через `SavedStateHandle` (ключ `tictactoe_game_state` в `TicTacToeViewModel`).
