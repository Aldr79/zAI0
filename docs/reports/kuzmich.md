# Отчёт QA — `FEAT-01` Core Gameplay 3×3

**Кузька (qa-engineer)** · 2026-12-06 · ветка `feat/FEAT-01-core-gameplay` (коммит `0b3e097`, код `32da40f`) · попытка `3 / 3`

## Вердикт: `APPROVED`

Полный прогон на коммите зелёный, B-06 и B-07 закрыты, QA-наборы не изменены. AC-20/AC-21/AC-22 без эмулятора остаются `NOT RUN` — это ограничение окружения, а не найденный дефект.

## Что проверено запуском

```
.\gradlew.bat testDebugUnitTest        → BUILD SUCCESSFUL, 53 теста / 0 падений
   GameEngineQaTest         21 / 0
   TicTacToeViewModelTest   12 / 0
   GameEngineTest           15 / 0
   ExampleUnitTest           1 / 0
   StateRestorationQaTest    4 / 0   (новый, AC-17/AC-18)
.\gradlew.bat :app:compileDebugAndroidTestKotlin → BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug                → BUILD SUCCESSFUL, APK 9.5 МБ
```

Проект лежит в пути с кириллицей (`C:\Users\Ал\…`), где Gradle test worker не находит уже скомпилированные классы тестов (`ClassNotFoundException`). Это воспроизводится и у разработчика; прогон сделан из ASCII-копии того же дерева (`C:\qa-r3`, экспорт `0b3e097`) с тем же `GRADLE_USER_HOME` — исходники не менялись.

## B-06 и B-07

- **B-06 (сборка).** 51 ошибка → 0. Убран недопустимый импорт `layout.weight` (member-extension, внутри `Row`/`Column` виден без импорта), возвращены `Column/Row/Box`, `aspectRatio`, `width`, `graphicsLayer`, `geometry.center`, `DrawScope`, `kotlin.math.min`; `Role` вместо `SemanticsRole`; семантика клетки — единый `semantics { contentDescription = …; role = Role.Button }`; `clipRect { … }` с лямбдой.
- **B-07 (AC-18).** `Factory(SavedStateHandle())` удалён, `MainActivity` использует `viewModel()` из дефолтной фабрики `ComponentActivity` и `collectAsState()`.

## AC-18 — проверено поведением

Добавил `StateRestorationQaTest` (4 теста, JVM), который воспроизводит реальный механизм: значения `SavedStateHandle` → карта → новый handle → новый `TicTacToeViewModel`, как это делает `SavedStateViewModelFactory`.

1. Победа (`0,3,1,4,2`) переживает process death: `X_WON`, `winningLine = [0,1,2]`, `score.xWins = 1`, клики после восстановления игнорируются.
2. Победа + ничья: `Score(1, 0, 1)` и `"Ничья!"` восстанавливаются, «Новая игра» счёт сохраняет.
3. Состояние реально пишется в handle (ключ `tictactoe_game_state`, `moveCount`, занятая клетка).
4. У VM есть публичный конструктор `(SavedStateHandle)` — контракт с фабрикой Activity.

Не покрыто: передача Bundle через `SavedStateRegistry` и живой `ActivityScenario` — это device-level, вместе с AC-22.

## Что осталось непроверенным

- **AC-20** (анимация символа 180 мс), **AC-21** (линия победы и клиппинг), **AC-22** (сворачивание/разворачивание) — `NOT RUN`, эмулятора нет.
- Compose UI-набор (`TicTacToeScreenTest`, 8 тестов) только скомпилирован; прогон — на устройстве.

Остальные AC-01…AC-19 закрыты: логика — запуском, UI — компиляцией набора и ревью (реестр `testTag` сверен с `ARCHITECTURE.md`).

## Дальше

Фича принята, PR в `main` открыт: https://github.com/Aldr79/zAI0/pull/1. Остаточная device-проверка AC-20/21/22 — после мержа на реальном устройстве.

Полный разбор, матрица AC и статусы дефектов — `docs/qa/PROTOCOL_core_gameplay.md`, состояние — `docs/STATE.md` (`APPROVED`, `QA_ATTEMPT 3/3`).
