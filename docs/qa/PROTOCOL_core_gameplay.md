# Протокол QA — `FEAT-01` Core Gameplay 3×3

| Параметр | Значение |
| :--- | :--- |
| **Фича** | `FEAT-01` — Core Gameplay 3×3 (PvP на одном экране) |
| **Спецификация** | `docs/SPEC_core_gameplay.md` (v1.0) |
| **Ветка** | `feat/FEAT-01-core-gameplay` |
| **Проверяемый коммит** | `d643a9a` (`feat(game): implement FEAT-01 core gameplay 3x3`) |
| **QA-попытка** | `1 / 3` |
| **Вердикт** | **`REJECTED`** |
| **Дата** | 2026-12-05 |
| **QA** | Кузька (qa-engineer) |
| **Окружение** | Windows, JDK 17.0.17 (Eclipse Adoptium), Android SDK 34 (cmdline-tools 11076708, platform-tools, build-tools 34.0.0), Gradle 8.9 wrapper |

---

## 1. Что и как запускалось

В отличие от разработчика, в этом окружении Android SDK удалось установить, поэтому проверка выполнялась **реальным запуском Gradle**, а не только ревью.

```powershell
$env:ANDROID_HOME = 'C:\Android\sdk'
.\gradlew.bat testDebugUnitTest --console=plain --no-daemon
```

**Результат:**

```
> Task :app:compileDebugKotlin FAILED
e: .../MainActivity.kt:36:35 Argument type mismatch: actual type is
   'kotlinx.coroutines.flow.StateFlow<TicTacToeUiState>', but 'TicTacToeUiState' was expected
...
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.
> Compilation error. See log for more details
BUILD FAILED
```

- Всего **107 строк ошибок компилятора**: `MainActivity.kt` — 6, `ui/TicTacToeScreen.kt` — 101.
- Задача `testDebugUnitTest` **не дошла до тестов**: сначала падает `:app:compileDebugKotlin`, поэтому `:app:compileDebugUnitTestKotlin` и само исполнение тестов даже не стартовали.
- `connectedDebugAndroidTest` (Compose UI-тесты) **не запускался**: в окружении нет устройства/эмулятора. Это отдельно отмечено ниже.

**Дополнительно проверено запуском:** домен и ViewModel не зависят от UI, поэтому QA-наборы были прогнаны в изолированном срезе (копия репозитория, из main-исходников удалены только `ui/TicTacToeScreen.kt` и `MainActivity.kt`, androidTest исключён). Там `gradlew testDebugUnitTest` завершился **`BUILD SUCCESSFUL`**: 33 QA-теста (21 доменный + 12 ViewModel) и 15 тестов разработчика зелёные. Это доказывает, что исправленные QA-тесты валидны и доменная логика соответствует спеке, но **не заменяет** проверку UI на коммите.

> Замечание по окружению (Windows): при `GRADLE_USER_HOME` в пути с кириллицей тестовые воркеры падают с `ClassNotFoundException: GradleWorkerMain`. Для прогонов нужен ASCII-путь, например `GRADLE_USER_HOME=C:\gradle-home`. На продукт не влияет, но разработчику пригодится.

---

## 2. Разделение доказательств

Чтобы отчёт не выдавал желаемое за проверенное, результаты разделены на три категории.

### 2.1. Проверено запуском (фактические команды и результаты)

| Проверка | Команда | Результат |
| :--- | :--- | :--- |
| Компиляция production-кода | `gradlew testDebugUnitTest` → `:app:compileDebugKotlin` | **FAILED**, 107 ошибок |
| Компиляция unit-тестов на коммите | `:app:compileDebugUnitTestKotlin` | **не запускалась** (заблокирована падением main) |
| Домен + ViewModel в изоляции | `gradlew testDebugUnitTest` в срезе без `ui/` и `MainActivity` | **BUILD SUCCESSFUL**: 21 доменный QA-тест + 12 ViewModel QA-тестов + 15 тестов разработчика, 0 падений |
| Unit-тесты на коммите целиком | `:app:testDebugUnitTest` | **не запускались** (см. B-01) |
| Compose UI-тесты | `connectedDebugAndroidTest` | **не запускались** (нет эмулятора) |
| Сборка APK | `assembleDebug` | **не запускалась** (тот же `compileDebugKotlin` заведомо падает) |

**Вывод:** на коммите не собирается даже debug-вариант, поэтому AC с UI-составляющей не подтверждены. Доменная и ViewModel-логика при этом проверены запуском в изолированном срезе и соответствует спеке.

### 2.2. Проверено ревью кода (без исполнения)

Ревью применялось только к UI-слою — домен и ViewModel проверены запуском (см. §2.1).

- `TicTacToeScreen`: счёт/статус/кнопка используют нужные `testTag`, но корень экрана и контейнер поля — нет (см. дефект B-02).
- `TicTacToeScreen`: линия победы считается по центрам клеток `winningLine[0]` и `winningLine[2]` и клиппируется по полю — логика AC-21 по коду верна, но не компилируется (B-01).
- Строки статуса берутся из `TicTacToeUiState.turnText` и совпадают с §4.2 спеки; сами тексты проверены запуском в VM-тестах, их отрисовка — нет.

### 2.3. Не проверено вовсе

- AC-20 (анимация символа) и AC-21 (линия победы) — визуальные/анимационные критерии; требуют запуска на устройстве или эмуляторе. Код присутствует, но не компилируется.
- AC-22 (сворачивание/разворачивание) — требует жизненного цикла на устройстве.
- Поведение Compose UI-тестов на реальном экране.

---

## 3. Матрица критериев приёмки

Статусы: **FAIL** — подтверждено запуском; **FAIL (review)** — подтверждено ревью кода; **BLOCKED** — не проверено из-за падения сборки; **NOT RUN** — не запускалось по окружению.

| AC | Что проверяет | Статус | Доказательство |
| :--- | :--- | :--- | :--- |
| AC-01 | Стартовый экран: пустое поле, `Ход: X`, нулевой счёт, кнопка | **PARTIAL** | Домен/VM — PASS в изоляции (`GameEngineQaTest`, `TicTacToeViewModelTest` AC-01); UI не собирается (B-01) |
| AC-02 | Ход X в `cell_0`, переход хода | **PARTIAL** | PASS в изоляции (домен + `turnText`); UI-клик не проверен |
| AC-03 | Ход O в `cell_4`, переход хода | **PARTIAL** | PASS в изоляции |
| AC-04 | Занятая клетка игнорируется | **PARTIAL** | PASS в изоляции (домен + VM) |
| AC-05 | Дабл-клик даёт один символ | **PARTIAL** | PASS в изоляции (домен + VM) |
| AC-06 | Клики после финала игнорируются | **PARTIAL** | PASS в изоляции (домен); UI-клик не проверен |
| AC-07 | Победа X по горизонтали | **PARTIAL** | PASS в изоляции; линия на Canvas не проверена |
| AC-08 | Победа O по вертикали | **PARTIAL** | PASS в изоляции |
| AC-09 | Победа по главной диагонали | **PARTIAL** | PASS в изоляции |
| AC-10 | Победа по побочной диагонали | **PARTIAL** | PASS в изоляции |
| AC-11 | Ничья | **PARTIAL** | PASS в изоляции (домен + VM) |
| AC-12 | Ничья не раньше заполнения поля | **PARTIAL** | PASS в изоляции |
| AC-13 | Приоритет победы над ничьей на 9-м ходу | **PARTIAL** | PASS в изоляции |
| AC-14 | Одна победа за ход при двух линиях | **PARTIAL** | PASS в изоляции (`winningLine = [0,4,8]`, +1) |
| AC-15 | «Новая игра» в середине раунда | **PARTIAL** | PASS в изоляции (домен + VM) |
| AC-16 | Накопление счёта между раундами | **PARTIAL** | PASS в изоляции |
| AC-17 | Поворот экрана / пересоздание Activity | **PARTIAL** | Восстановление через `SavedStateHandle` PASS в изоляции; реальный поворот не запускался |
| AC-18 | Process death | **PARTIAL** | Пересоздание VM на том же `SavedStateHandle` PASS; процесс не убивался |
| AC-19 | `testTag`-контракт | **FAIL (review)** | Отсутствуют `tictactoe_screen` и `board` (B-02) |
| AC-20 | Анимация появления символа | **NOT RUN** | Нет эмулятора; код не компилируется (B-01) |
| AC-21 | Линия только по выигрышным клеткам | **NOT RUN** | Нет эмулятора; код не компилируется (B-01) |
| AC-22 | Фон/возврат | **NOT RUN** | Требует устройства |

**Итог:** end-to-end не подтверждён ни один AC; 16 AC подтверждены на уровне домена/ViewModel запуском в изоляции; AC-19 падает по ревью; AC-20…AC-22 не проверены. Вердикт не может быть `APPROVED`.

---

## 4. Дефекты (строго по `AC-*`)

### B-01 — `Blocker`, AC-01…AC-22: проект не компилируется

`:app:compileDebugKotlin` падает, 107 ошибок. Причины:

1. **`ui/TicTacToeScreen.kt` — отсутствующие импорты.** Компилятор не видит:
   - `androidx.compose.foundation.Canvas` → `Canvas` резолвится в `ui.graphics.Canvas`, из-за чего каскадом падают `drawLine`, `drawCircle`, `Offset`, `DrawScope`, `clipRect`, `size`, `center`;
   - `androidx.compose.animation.core.*` → `animateFloatAsState`, `tween`, `FastOutSlowInEasing`;
   - `androidx.compose.ui.platform.testTag` → все `testTag`;
   - `androidx.compose.ui.platform.LocalDensity`;
   - `androidx.compose.ui.semantics.{contentDescription, role, SemanticsRole}`;
   - `androidx.compose.ui.geometry.Offset`;
   - `androidx.compose.ui.graphics.drawscope.{DrawScope, Stroke, clipRect}`;
   - `com.example.game.domain.isWon` (расширение `RoundStatus.isWon` из `GameState.kt`).
2. **`ui/TicTacToeScreen.kt:144` — `Modifier.weight(1f)` внутри `TicTacToeCell`.** Функция не находится в `RowScope`/`ColumnScope`, `weight` не резолвится; даже после импортов такая укладка клеток некорректна.
3. **`ui/TicTacToeScreen.kt:168–169, 208, 253–256` — `MaterialTheme.colorScheme` и `LocalDensity.current` внутри `Canvas`/`DrawScope`-лямбд.** Это `@Composable`-вызовы в некомпозитном контексте. Цвета нужно вычислять до `Canvas` (или через `LocalContentColor`/параметры), толщину — через `6.dp.toPx()` (DrawScope сам является `Density`).
4. **`ui/TicTacToeScreen.kt:194` — `Paint.Style.Stroke`.** В Compose такого API нет; нужно `style = Stroke(width = strokeWidth)` из `androidx.compose.ui.graphics.drawscope`.
5. **`MainActivity.kt:11,13,32` — `LocalLifecycleOwner`, `SavedStateRegistryOwner`.** Неверный пакет/импорт; нужны `androidx.lifecycle.compose.LocalLifecycleOwner` и `androidx.lifecycle.SavedStateRegistryOwner`.
6. **`MainActivity.kt:36` — `viewModel.uiState` (`StateFlow<TicTacToeUiState>`) передаётся в параметр `TicTacToeUiState`.** Нужен `collectAsState()`/`collectAsStateWithLifecycle()`; сейчас экран не мог бы ни собраться, ни обновляться после ходов.

### B-02 — `Major`, AC-19: нет обязательных `testTag`

В `TicTacToeScreen` отсутствуют:
- `Modifier.testTag("tictactoe_screen")` на корневом контейнере;
- `Modifier.testTag("board")` на контейнере/Canvas поля.

Остальные теги (`cell_0..cell_8`, `turn_indicator`, `score_x`, `score_o`, `score_draws`, `new_game_button`) присутствуют. `docs/ARCHITECTURE.md` при этом декларирует полный реестр — раcхождение кода и документации.

### B-03 — `Blocker`, AC-01…AC-22: unit-тесты разработчика не компилируются

`app/src/test/.../domain/GameEngineTest.kt` импортировал `org.junit.jupiter.api.assertEquals`, `assertFalse`, `assertNotNull`, `assertNull`, `assertTrue` — таких функций в JUnit 5 нет (они в `org.junit.jupiter.api.Assertions`). Даже после починки main-кода `testDebugUnitTest` упал бы на компиляции тестов.

**Исправлено в рамках QA** (тестовый код — зона QA): импорты заменены на `org.junit.jupiter.api.Assertions.*`.

### B-04 — `Major`, AC-07…AC-13: четыре теста разработчика проверяли неверные сценарии

Найдено запуском изолированного среза (движок при этом вёл себя корректно — ошибки были в тестах):

1. `draw when board is full with no winner` — порядок `0..8` даёт X клетки `0,2,4,6,8`; линия `2-4-6` замыкается уже на 7-м ходу, тест падал с `X_WON`.
2. `o wins vertical line 1-4-7` — порядок `0,1,3,4,6,7`; X успевал собрать вертикаль `0-3-6` раньше O.
3. `win takes priority over draw on 9th move` — порядок `0..8`; X выигрывает `2-4-6` на **7-м** ходу, а не на 9-м, поэтому ожидаемая `winningLine = [0,4,8]` недостижима.
4. `all eight win lines are detected` — вспомогательный метод ставил клетки «линии O» ходом X, поэтому O не мог победить; тест падал на `Win [0,1,2] should be won by O`.

**Исправлено в рамках QA:** сценарии переписаны (ничья `0,1,2,3,5,4,6,8,7`; победа O `0,1,2,4,3,7`; победа на 9-м ходу `0,2,4,5,1,6,3,7,8`; хелпер ставит клетки с учётом очерёдности). После правок в изолированном срезе все 15 тестов разработчика зелёные.

### B-05 — процессный риск (не AC): CI не проверяет ветку фичи

`.github/workflows/android-ci.yml` срабатывает только на `push` в `main` и на `pull_request` в `main`. Пуш в `feat/FEAT-01-core-gameplay` **не запускает CI**, поэтому утверждение из отчёта разработчика «проверка пройдёт через CI при пуше» неверно — и именно поэтому компиляционная ошибка дошла до QA.

---

## 5. QA-активы, добавленные в этой попытке

| Файл | Набор | Покрытие |
| :--- | :--- | :--- |
| `app/src/test/java/com/example/game/domain/GameEngineQaTest.kt` | JUnit 5, чистый JVM | AC-01…AC-14, AC-15, AC-16, E-01, E-02, E-03, E-09, E-11; все 8 линий для X и O |
| `app/src/test/java/com/example/game/presentation/TicTacToeViewModelTest.kt` | JUnit 5, `SavedStateHandle` | AC-01…AC-05, AC-07, AC-11, AC-15…AC-18, E-11 |
| `app/src/androidTest/java/com/example/game/TicTacToeScreenTest.kt` | Compose UI Test | AC-01, AC-02, AC-04, AC-06, AC-07, AC-11, AC-15, AC-19 |
| `app/src/test/java/com/example/game/domain/GameEngineTest.kt` | исправлен (B-03, B-04) | — |

Статус этих наборов: **написаны и исполнены в изолированном срезе** (без `ui/` и `MainActivity`) — `BUILD SUCCESSFUL`; на полном коммите исполнение блокировано B-01. После исправления B-01/B-02 их нужно прогнать на полном проекте: `gradlew testDebugUnitTest`, затем `connectedDebugAndroidTest` на эмуляторе.

Проверка сценариев выполнена независимой симуляцией правил: последовательности ходов для AC-11/AC-13/AC-14 и все 16 комбинаций «линия × победитель» дают ожидаемые статусы и `winningLine`.

---

## 6. Вердикт

**`REJECTED`**, `QA_ATTEMPT = 1 / 3`.

Блокеры для `APPROVED`:
1. B-01 — починить компиляцию `ui/TicTacToeScreen.kt` и `MainActivity.kt`; `gradlew testDebugUnitTest` должен завершиться успешно.
2. B-02 — добавить `testTag("tictactoe_screen")` и `testTag("board")` (AC-19).
3. Прогнать QA-наборы; для AC-20/AC-21/AC-22 приложить доказательство с устройства/эмулятора (скриншот или отчёт `connectedDebugAndroidTest`).

Передача: `android-dev` (Петька). После исправления — повторный QA (осталось 2 попытки из 3).
