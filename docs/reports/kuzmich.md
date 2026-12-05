# Отчёт QA — `FEAT-01` Core Gameplay 3×3

**Кузька (qa-engineer)** · 2026-12-05 · ветка `feat/FEAT-01-core-gameplay` (коммит `d643a9a`) · попытка `1 / 3`

## Вердикт: `REJECTED`

Проект **не компилируется**, поэтому ни один AC не подтверждён end-to-end. Вердикт `APPROVED` без зелёной сборки не ставится.

## Что проверено запуском

В этом окружении я поставил Android SDK 34 (cmdline-tools + platform-tools + build-tools 34.0.0) и прогнал настоящий Gradle.

1. **Полный проект:**
   ```
   .\gradlew.bat testDebugUnitTest
   → :app:compileDebugKotlin FAILED — 107 ошибок
   → BUILD FAILED
   ```
   Тесты не стартуют, APK не собирается. Эмулятора нет, `connectedDebugAndroidTest` не запускался.

2. **Домен и ViewModel в изоляции** (копия репозитория без `ui/TicTacToeScreen.kt` и `MainActivity.kt`, androidTest исключён):
   ```
   BUILD SUCCESSFUL — 33 QA-теста (21 домен + 12 ViewModel) + 15 тестов разработчика, 0 падений
   ```
   Это подтверждает: игровая логика и `SavedStateHandle`-контракт спеке соответствуют, а QA-тесты валидны. Но UI-слой этим не проверен.

## Блокеры

1. **B-01 — сборка (AC-01…AC-22).** `ui/TicTacToeScreen.kt` (101 ошибка) и `MainActivity.kt` (6):
   - нет импортов `foundation.Canvas`, `animation.core.*`, `testTag`, `LocalDensity`, `semantics.*`, `geometry.Offset`, `graphics.drawscope.*`, `RoundStatus.isWon` — из-за этого `Canvas` резолвится в graphics-класс и каскадом падают `drawLine/Offset/size`;
   - `Modifier.weight(1f)` внутри `TicTacToeCell` (нет `RowScope`/`ColumnScope`);
   - `MaterialTheme.colorScheme` и `LocalDensity.current` внутри `Canvas`-лямбд (не композитный контекст);
   - `Paint.Style.Stroke` вместо `drawscope.Stroke()`;
   - `MainActivity` неверно импортирует `LocalLifecycleOwner`/`SavedStateRegistryOwner` и передаёт `StateFlow` вместо `TicTacToeUiState` без `collectAsState()`.
2. **B-02 — AC-19.** Нет `testTag("tictactoe_screen")` и `testTag("board")`.
3. **B-03 — тестовая инфраструктура.** `GameEngineTest` не компилировался: `org.junit.jupiter.api.assertEquals` и др. не существуют (они в `Assertions`).
4. **B-04 — неверные сценарии в тестах разработчика.** Запуск вскрыл 4 теста, которые падали бы на корректном движке: «ничья» с порядком `0..8` (X выигрывает `2-4-6` на 7-м ходу), победа O `1-4-7` (X раньше собирал `0-3-6`), «приоритет победы на 9-м ходу» (на деле победа на 7-м), хелпер всех 8 линий ставил клетки O ходом X. Движок во всех случаях был прав — ошибки были в тестах.
5. **B-05 — процесс.** CI настроен на `main`/PR в `main`, пуш в `feat/*` его не запускает — поэтому компиляционная ошибка не была поймана «через CI при пуше».

## Что добавлено / исправлено

- `app/src/test/.../domain/GameEngineQaTest.kt` — 21 тест: AC-01…AC-16, E-01/E-02/E-03/E-09/E-11, все 8 линий для X и O.
- `app/src/test/.../presentation/TicTacToeViewModelTest.kt` — 12 тестов: интенты, строки статуса, `SavedStateHandle` (AC-17/AC-18).
- `app/src/androidTest/.../TicTacToeScreenTest.kt` — Compose UI: AC-01, AC-02, AC-04, AC-06, AC-07, AC-11, AC-15, AC-19.
- `GameEngineTest.kt` — исправлены импорты и 4 неверных сценария (B-03/B-04), после чего он зелёный.

## Дальше

Передаю `android-dev` (Петька). Минимум для следующего захода: зелёный `gradlew testDebugUnitTest` на полном проекте, добавленные `testTag`, прогон QA-наборов; для AC-20/AC-21/AC-22 — скриншот/отчёт с эмулятора. Полный разбор — `docs/qa/PROTOCOL_core_gameplay.md`, состояние — `docs/STATE.md` (`REJECTED`, `QA_ATTEMPT 1/3`).

*Практическая заметка для Windows: при `GRADLE_USER_HOME` в пути с кириллицей тестовые воркеры падают с `ClassNotFoundException: GradleWorkerMain`; запускайте с ASCII-путём, например `GRADLE_USER_HOME=C:\gradle-home`.*
