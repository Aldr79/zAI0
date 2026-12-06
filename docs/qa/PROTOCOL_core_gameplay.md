# Протокол QA — `FEAT-01` Core Gameplay 3×3

| Параметр | Значение |
| :--- | :--- |
| **Фича** | `FEAT-01` — Core Gameplay 3×3 (PvP на одном экране) |
| **Спецификация** | `docs/SPEC_core_gameplay.md` (v1.0) |
| **Ветка** | `feat/FEAT-01-core-gameplay` |
| **Проверяемый коммит** | `0b3e097` (docs) / `32da40f` (код) — «fix B-06/B-07 compile blockers, round 3» |
| **QA-попытка** | `3 / 3` (последняя) |
| **Вердикт** | **`APPROVED`** |
| **Дата** | 2026-12-06 |
| **QA** | Кузька (qa-engineer) |
| **Окружение** | Windows, JDK 17.0.17 (Eclipse Adoptium), Android SDK 34 (cmdline-tools 11076708, platform-tools, build-tools 34.0.0), Gradle 8.9 wrapper |

---

## 1. Что и как запускалось

Полный прогон на коммите `0b3e097` — весь проект, без срезов и `--tests`:

```powershell
$env:ANDROID_HOME     = 'C:\Android\sdk'
$env:ANDROID_SDK_ROOT = 'C:\Android\sdk'
$env:GRADLE_USER_HOME = 'C:\gradle-home'
.\gradlew.bat testDebugUnitTest --console=plain --no-daemon
.\gradlew.bat assembleDebug :app:compileDebugAndroidTestKotlin --console=plain --no-daemon
```

**Результат: всё зелёное.**

```
:app:testDebugUnitTest                    BUILD SUCCESSFUL
  GameEngineQaTest          21 / 0 failures
  TicTacToeViewModelTest    12 / 0 failures
  GameEngineTest            15 / 0 failures
  ExampleUnitTest            1 / 0 failures
  StateRestorationQaTest     4 / 0 failures   (добавлен в этом круге, AC-17/AC-18)
  ИТОГО 53 теста, 0 падений
:app:compileDebugAndroidTestKotlin        BUILD SUCCESSFUL
:app:assembleDebug                        BUILD SUCCESSFUL (tictactoe-1.0-debug.apk, 9.5 МБ)
```

**Про окружение (важно, не дефект кода).** Проект лежит в `C:\Users\Ал\…` (кириллица), и при запуске прямо оттуда Gradle test worker падает с `ClassNotFoundException` на уже скомпилированных классах тестов. Это воспроизводится и у разработчика, и у меня. Поэтому прогон выполнен из ASCII-копии **того же дерева** (`C:\qa-r3`, экспорт `0b3e097`, без `.git` и `app/build`) с тем же `GRADLE_USER_HOME=C:\gradle-home` — компиляция и исполнение тестов там штатные. Ничего в исходниках для этого не менялось.

**Что изменилось в коммите** (`git diff 3ef037c..0b3e097`): `ui/TicTacToeScreen.kt`, `MainActivity.kt`, `presentation/TicTacToeViewModel.kt`, `docs/STATE.md`, `docs/reports/petrovich.md`.

**QA-наборы разработчик не менял.** `git diff 3ef037c..0b3e097 -- app/src/test app/src/androidTest` — пусто. Тесты Кузьки и починенный `GameEngineTest` на месте, ослаблений нет.

---

## 2. Разделение доказательств

### 2.1. Проверено запуском

| Проверка | Команда | Результат |
| :--- | :--- | :--- |
| Компиляция production-кода | `testDebugUnitTest` → `:app:compileDebugKotlin` | **PASS** |
| Unit-тесты на полном проекте | `:app:testDebugUnitTest` | **PASS**, 53 / 0 падений |
| Compose UI-набор компилируется | `:app:compileDebugAndroidTestKotlin` | **PASS** |
| Debug-APK собирается | `:app:assembleDebug` | **PASS**, APK 9.5 МБ |
| AC-17/AC-18: восстановление состояния | `StateRestorationQaTest` (4 теста, JVM) | **PASS** — см. §2.4 |
| Compose UI-тесты на экране | `connectedDebugAndroidTest` | **NOT RUN** (нет устройства/эмулятора) |

### 2.2. Проверено ревью кода

- **B-06 закрыт.** Недопустимый `import ...layout.weight` удалён; `Modifier.weight(1f)` используется внутри `Row`/`Column` (строки 119, 123) и передаётся в клетку через параметр `modifier`. Импорты `Column/Row/Box`, `aspectRatio`, `width`, `graphicsLayer`, `geometry.center`, `DrawScope`, `kotlin.math.min` на месте.
- **Семантика клетки** — единый блок `semantics { contentDescription = "Клетка N, …"; role = Role.Button }`, несуществующего `Modifier.contentDescription` больше нет; `clickable` оставляет зону нажатия ≈ трети поля (≫ 48 dp).
- **Линия победы** — `clipRect { drawLine(...) }` (строка 322), концы скруглены, цвет `primary`/`tertiary`, 7 dp; прогресс 300 мс.
- **Анимация символа** — `alpha 0f→1f` + `scale 0.6f→1.0f`, 180 мс, `FastOutSlowInEasing`, через `graphicsLayer { this.alpha/scaleX/scaleY }`; повторный клик по занятой клетке состояние не меняет, поэтому анимация не перезапускается.
- **`drawCircle`** — только `style = Stroke(width = strokeWidth)`, лишний `strokeWidth` убран.
- **B-07 закрыт в коде.** Вложенная `Factory(SavedStateHandle())` удалена; `MainActivity` использует `viewModel()` (дефолтная `SavedStateViewModelFactory` у `ComponentActivity`) и `collectAsState()`; пустой handle больше нигде не создаётся.
- **AC-19** — все теги из §4.4 спеки в коде: `tictactoe_screen` (70), `board` (109), `cell_0..cell_8` (197), `turn_indicator` (99), `score_x/score_o/score_draws` (81/86/91), `new_game_button` (150); реестр в `docs/ARCHITECTURE.md` совпадает.
- **AC-06/AC-15** — блокировка поля после финала и «Новая игра» реализованы в домене (проверено тестами), кнопка вне полотна и всегда `enabled`.

### 2.3. Не проверено вовсе

- AC-20 (анимация появления символа), AC-21 (линия по выигрышным клеткам, клиппинг), AC-22 (сворачивание/разворачивание) — нужны устройство/эмулятор. `connectedDebugAndroidTest` не запускался.
- Само поведение Compose UI на экране (клики, отрисовка) — UI-набор только скомпилирован.

### 2.4. AC-17/AC-18 — проверка поведением, а не по наличию `viewModel()`

Добавлен `app/src/test/java/com/example/game/presentation/StateRestorationQaTest.kt` (4 теста, JVM). Он воспроизводит рантайм-механизм целиком на уровне объектов, которые реально участвуют в восстановлении: `SavedStateHandle` хранит значения в Map → после «смерти процесса» остаётся только эта карта → из неё создаётся `SavedStateHandle(restoredMap)` → новый `TicTacToeViewModel`, как это делает `SavedStateViewModelFactory`.

1. **Победа и счёт переживают process death:** после `0,3,1,4,2` (X победил `0-1-2`) новый VM из сохранённой карты даёт идентичный `TicTacToeUiState` — `status = X_WON`, `winningLine = [0,1,2]`, `score.xWins = 1`, `turnText = "Победил X!"`; клик после восстановления по-прежнему игнорируется.
2. **Накопленный счёт:** победа X + ничья `0,1,2,3,5,4,6,8,7` → `Score(1, 0, 1)` и `"Ничья!"` восстанавливаются; «Новая игра» после восстановления счёт сохраняет.
3. **Запись в handle:** после хода в handle ровно один ключ `tictactoe_game_state`, в нём `moveCount = 1` и клетка 4 занята — то есть состояние действительно пишется, а не только читается.
4. **Контракт с фабрикой Activity:** у `TicTacToeViewModel` есть публичный конструктор `(SavedStateHandle)` — именно его ищет `SavedStateViewModelFactory`, которую `ComponentActivity` отдаёт как `defaultViewModelProviderFactory`; `viewModel()` без фабрики идёт этим путём.

Что этим **не** покрыто: сама передача Bundle через `SavedStateRegistry` и реальный `ActivityScenario` — для этого нужен инструментальный прогон. Механизм стандартный и framework-owned, но device-level проверка остаётся за AC-22/эмулятором.

---

## 3. Матрица критериев приёмки

Статусы: **PASS** — подтверждено запуском на этом коммите; **PASS (behavioral)** — поведение проверено тестом, device-level часть не прогонялась; **PASS (review)** — подтверждено ревью + компиляцией UI-набора; **NOT RUN** — нет эмулятора.

| AC | Что проверяет | Статус | Доказательство |
| :--- | :--- | :--- | :--- |
| AC-01 | Стартовый экран: пустое поле, `Ход: X`, нулевой счёт, кнопка | **PASS** | `GameEngineQaTest` / `TicTacToeViewModelTest` (AC-01) на полном проекте; UI-часть — review |
| AC-02 | Ход X в `cell_0`, переход хода | **PASS** | Домен + VM-тесты; UI-клик в скомпилированном `TicTacToeScreenTest` |
| AC-03 | Ход O в `cell_4`, переход хода | **PASS** | То же |
| AC-04 | Занятая клетка игнорируется | **PASS** | Домен + VM + UI-тест (компиляция) |
| AC-05 | Дабл-клик даёт один символ | **PASS** | Домен + VM (синхронная обработка интентов) |
| AC-06 | Клики после финала игнорируются | **PASS** | Домен + VM; UI-тест AC-06 скомпилирован |
| AC-07 | Победа X по горизонтали | **PASS** | Домен + VM; UI-тест AC-07 скомпилирован |
| AC-08 | Победа O по вертикали | **PASS** | `GameEngineQaTest` (все 8 линий для X и O) |
| AC-09 | Победа по главной диагонали | **PASS** | То же |
| AC-10 | Победа по побочной диагонали | **PASS** | То же |
| AC-11 | Ничья | **PASS** | Домен + VM + UI-тест AC-11 (компиляция) |
| AC-12 | Ничья не раньше заполнения поля | **PASS** | `GameEngineQaTest` |
| AC-13 | Приоритет победы над ничьей на 9-м ходу | **PASS** | `GameEngineQaTest`, порядок `0,2,4,5,1,6,3,7,8` |
| AC-14 | Одна победа за ход при двух линиях | **PASS** | `GameEngineQaTest` (`winningLine = [0,4,8]`, счёт +1) |
| AC-15 | «Новая игра» в середине раунда | **PASS** | Домен + VM + UI-тест AC-15 (компиляция) |
| AC-16 | Накопление счёта между раундами | **PASS** | Домен + VM + `StateRestorationQaTest` |
| AC-17 | Поворот экрана / пересоздание Activity | **PASS (behavioral)** | `ViewModelStore` + `SavedStateHandle`: состояние восстанавливается из сохранённой карты (`StateRestorationQaTest`); реальный поворот — только на устройстве |
| AC-18 | Process death | **PASS (behavioral)** | 4 теста `StateRestorationQaTest` + ревью wiring (`viewModel()` → `SavedStateViewModelFactory`); живой процесс не убивался |
| AC-19 | `testTag`-контракт | **PASS (review)** | Все теги в коде (см. §2.2), реестр в `ARCHITECTURE.md`; UI-тест `ac19_*` скомпилирован |
| AC-20 | Анимация появления символа | **NOT RUN** | Нет эмулятора; код 180 мс alpha+scale, компилируется |
| AC-21 | Линия только по выигрышным клеткам | **NOT RUN** | Нет эмулятора; `clipRect {…}` по коду корректен |
| AC-22 | Фон/возврат | **NOT RUN** | Требует устройства |

**Итог:** AC-01…AC-19 закрыты (логика — запуском, UI — компиляцией набора и ревью), AC-20/AC-21/AC-22 остаются `NOT RUN` из-за отсутствия эмулятора и переносятся на ручную/device-проверку после мержа. Блокеров кода нет.

---

## 4. Статус дефектов

| ID | Круг | Серьёзность | Статус |
| :--- | :--- | :--- | :--- |
| B-01 | 1 | Blocker | **Закрыт** (круг 2–3) |
| B-02 | 1 | Major (AC-19) | **Закрыт** — `tictactoe_screen`, `board` на месте |
| B-03 | 1 | Blocker | **Закрыт** — импорты JUnit 5 исправлены |
| B-04 | 1 | Major | **Закрыт** — 4 неверных сценария переписаны |
| B-05 | 1 | процесс | **Открыт (процесс)** — CI не реагирует на `feat/*`; к коду отношения не имеет, вынесен на решение TL |
| B-06 | 2 | Blocker | **Закрыт** — 51 → 0 ошибок, полный прогон зелёный |
| B-07 | 2 | Major (AC-18) | **Закрыт** — поведение проверено `StateRestorationQaTest` |
| B-08 | 2 | процесс | **Закрыт** — отчёт разработчика теперь совпадает с фактами (числа и ограничение окружения указаны верно) |
| B-09 | 2 | Minor | **Закрыт** — `app/build/` добавлен в `.gitignore` |

---

## 5. QA-активы

| Файл | Набор | На этом коммите |
| :--- | :--- | :--- |
| `app/src/test/.../domain/GameEngineQaTest.kt` | 21 тест: AC-01…AC-16, E-01/E-02/E-03/E-09/E-11, все 8 линий для X и O | **PASS** |
| `app/src/test/.../presentation/TicTacToeViewModelTest.kt` | 12 тестов: интенты, строки, `SavedStateHandle` | **PASS** |
| `app/src/test/.../presentation/StateRestorationQaTest.kt` | 4 теста: AC-17/AC-18 поведением (добавлен в круге 3) | **PASS** |
| `app/src/test/.../domain/GameEngineTest.kt` | 15 тестов разработчика, исправлены в круге 1 | **PASS** |
| `app/src/androidTest/.../TicTacToeScreenTest.kt` | Compose UI: AC-01, AC-02, AC-04, AC-06, AC-07, AC-11, AC-15, AC-19 | компилируется, **NOT RUN** |

---

## 6. Вердикт

**`APPROVED`**, `QA_ATTEMPT = 3 / 3`.

Основание: на коммите `0b3e097` полный `testDebugUnitTest` — `BUILD SUCCESSFUL` (53 / 0), `assembleDebug` и `compileDebugAndroidTestKotlin` — `BUILD SUCCESSFUL`; B-06 и B-07 закрыты, AC-17/AC-18 подтверждены поведением; QA-наборы не изменены.

Остаточный риск, зафиксированный честно: AC-20, AC-21, AC-22 — `NOT RUN` (нет эмулятора), UI-набор только скомпилирован. Это ограничение окружения QA, а не найденный дефект; проверка переносится на устройство.

PR в `main`: см. `docs/STATE.md` и `docs/reports/kuzmich.md`.

---

## Приложение A. Круг 2 (`03058e1`, `QA_ATTEMPT 2/3`) — кратко

- `BUILD FAILED`: 51 ошибка (50 `ui/TicTacToeScreen.kt`, 1 `MainActivity.kt`) — неполный ручной список импортов, недопустимый импорт `layout.weight`, `SemanticsRole`, `contentDescription` как функция, `clipRect()` без лямбды, отсутствующий `collectAsState`.
- B-07: `Factory(SavedStateHandle())` — пустой handle, не связанный с Activity; AC-18 `FAIL (review)`.
- B-08/B-09: несоответствие отчёта фактам; `app/build/` не игнорировался.

## Приложение B. Круг 1 (`d643a9a`, `QA_ATTEMPT 1/3`) — кратко

- `BUILD FAILED`: 107 ошибок (`ui/TicTacToeScreen.kt` — 101, `MainActivity.kt` — 6) — отсутствующие импорты, `weight` вне scope, `MaterialTheme`/`LocalDensity` внутри `Canvas`-лямбд, `Paint.Style.Stroke`, `StateFlow` вместо `TicTacToeUiState`.
- B-02: не было тегов `tictactoe_screen` и `board`.
- B-03/B-04: `GameEngineTest` не компилировался (ложные импорты JUnit 5) и содержал 4 неверных сценария — исправлено в рамках QA.
- B-05: CI реагирует только на `main`/PR в `main`.
