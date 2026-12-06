# Протокол QA — `FEAT-01` Core Gameplay 3×3

| Параметр | Значение |
| :--- | :--- |
| **Фича** | `FEAT-01` — Core Gameplay 3×3 (PvP на одном экране) |
| **Спецификация** | `docs/SPEC_core_gameplay.md` (v1.0) |
| **Ветка** | `feat/FEAT-01-core-gameplay` |
| **Проверяемый коммит** | `03058e1` (`fix(game): fix B-01/B-02 compilation blockers for FEAT-01 (круг 2)`) |
| **QA-попытка** | `2 / 3` |
| **Вердикт** | **`REJECTED`** |
| **Дата** | 2026-12-06 |
| **QA** | Кузька (qa-engineer) |
| **Окружение** | Windows, JDK 17.0.17 (Eclipse Adoptium), Android SDK 34 (cmdline-tools 11076708, platform-tools, build-tools 34.0.0), Gradle 8.9 wrapper |

---

## 1. Что и как запускалось

Полный прогон на коммите `03058e1` — не срез и не отдельный `--tests`:

```powershell
$env:ANDROID_HOME      = 'C:\Android\sdk'
$env:ANDROID_SDK_ROOT  = 'C:\Android\sdk'
$env:GRADLE_USER_HOME  = 'C:\gradle-home'
.\gradlew.bat testDebugUnitTest --console=plain --no-daemon --no-configuration-cache
```

**Результат:**

```
> Task :app:compileDebugKotlin
e: .../MainActivity.kt:32:52 Unresolved reference 'collectAsState'.
e: .../ui/TicTacToeScreen.kt:12:43 Cannot access 'val RowColumnParentData?.weight: Float': it is internal in file.
...
> Task :app:compileDebugKotlin FAILED
BUILD FAILED in 47s
```

- Всего **51 ошибка компилятора**: `ui/TicTacToeScreen.kt` — 50, `MainActivity.kt` — 1.
- `testDebugUnitTest` до тестов **не дошла**: `:app:compileDebugUnitTestKotlin` и исполнение тестов не стартовали.
- Динамика к кругу 1: было 107 ошибок (101 + 6), стало 51 (50 + 1). Сборка по-прежнему красная, вердикт `APPROVED` невозможен.
- `connectedDebugAndroidTest` не запускался — эмулятора/устройства нет.

**Что изменилось в коммите** (`git diff 5cd8c4b..03058e1`): `ui/TicTacToeScreen.kt`, `MainActivity.kt`, `presentation/TicTacToeViewModel.kt`, `app/build.gradle.kts`, `gradle.properties`, `docs/STATE.md`, `docs/reports/petrovich.md`.

**Тестовые файлы разработчик не менял** — `app/src/test/**` и `app/src/androidTest/**` в diff отсутствуют, QA-наборы и починенный `GameEngineTest` на месте. Это проверено и является обязательным условием приёмки (правка QA-тестов разработчиком была бы дефектом).

**Домен и ViewModel.** Источники `domain/**` в коммите не менялись; в `TicTacToeViewModel.kt` добавлена только вложенная фабрика (`Factory`), поведение интентов не тронуто, файл компилируется без ошибок (в списке ошибок его нет). Поэтому результат круга 1 для этих слоёв сохраняется: 21 доменный QA-тест + 12 ViewModel-тестов + 15 тестов разработчика были зелёными в изолированном срезе. На этом коммите они не исполнялись — полный прогон блокирует `compileDebugKotlin`.

---

## 2. Разделение доказательств

### 2.1. Проверено запуском

| Проверка | Команда | Результат |
| :--- | :--- | :--- |
| Компиляция production-кода на `03058e1` | `gradlew testDebugUnitTest` → `:app:compileDebugKotlin` | **FAILED**, 51 ошибка |
| Компиляция unit-тестов | `:app:compileDebugUnitTestKotlin` | **не стартовала** (заблокирована main) |
| Unit-тесты на коммите | `:app:testDebugUnitTest` | **не запускались** |
| Compose UI-тесты | `connectedDebugAndroidTest` | **не запускались** (нет эмулятора) |
| Сборка APK | `assembleDebug` | **не запускалась** (тот же `compileDebugKotlin`) |

### 2.2. Проверено ревью кода

- `testTag("tictactoe_screen")` (строка 61) и `testTag("board")` (строка 97) **добавлены** — B-02 круга 1 закрыт в исходниках. Проверить их наличие тестом нельзя, пока не компилируется UI-слой.
- Остальные теги на месте: `cell_0..cell_8`, `turn_indicator`, `score_x`, `score_o`, `score_draws`, `new_game_button`.
- Подход к цветам/толщине (`MaterialTheme` и `dp.toPx()` до `Canvas`, `Stroke(width = …)` вместо `Paint.Style.Stroke`) — корректный; B-01.3 и B-01.4 круга 1 закрыты.
- `Modifier.weight(1f)` теперь передаётся в `TicTacToeCell` параметром `modifier` из области `Row` — правильная схема; ломает её только неверный импорт `weight` (см. B-06).
- Линия победы по-прежнему считается по центрам `winningLine[0]`/`winningLine[2]` — логика AC-21 по коду верна, но `clipRect()` вызван без лямбды и не скомпилируется.

### 2.3. Не проверено вовсе

- AC-20 (анимация символа), AC-21 (отрисовка линии победы), AC-22 (сворачивание/разворачивание) — нужны устройство/эмулятор и работающая сборка.
- Любое поведение Compose UI на экране.

---

## 3. Матрица критериев приёмки

Статусы: **PARTIAL** — логика подтверждена в круге 1, но UI на этом коммите не собран и не проверен; **FAIL (review)** — дефект подтверждён чтением кода; **BLOCKED** — не проверено из-за падения сборки; **NOT RUN** — не запускалось по окружению.

| AC | Что проверяет | Статус | Доказательство |
| :--- | :--- | :--- | :--- |
| AC-01 | Стартовый экран: пустое поле, `Ход: X`, нулевой счёт, кнопка | **BLOCKED** | Домен/VM зелёные в круге 1 (файлы не менялись); UI не собирается (B-06) |
| AC-02 | Ход X в `cell_0`, переход хода | **BLOCKED** | То же |
| AC-03 | Ход O в `cell_4`, переход хода | **BLOCKED** | То же |
| AC-04 | Занятая клетка игнорируется | **BLOCKED** | То же |
| AC-05 | Дабл-клик даёт один символ | **BLOCKED** | То же |
| AC-06 | Клики после финала игнорируются | **BLOCKED** | То же |
| AC-07 | Победа X по горизонтали (+ линия) | **BLOCKED** | Домен зелёный; Canvas не проверен |
| AC-08 | Победа O по вертикали (+ линия) | **BLOCKED** | То же |
| AC-09 | Победа по главной диагонали | **BLOCKED** | То же |
| AC-10 | Победа по побочной диагонали | **BLOCKED** | То же |
| AC-11 | Ничья | **BLOCKED** | То же |
| AC-12 | Ничья не раньше заполнения поля | **BLOCKED** | То же |
| AC-13 | Приоритет победы над ничьей на 9-м ходу | **BLOCKED** | То же |
| AC-14 | Одна победа за ход при двух линиях | **BLOCKED** | То же |
| AC-15 | «Новая игра» в середине раунда | **BLOCKED** | То же |
| AC-16 | Накопление счёта между раундами | **BLOCKED** | То же |
| AC-17 | Поворот экрана / пересоздание Activity | **BLOCKED** | Восстановление через `SavedStateHandle` проверялось в круге 1 на уровне VM; реальный поворот не запускался, app-слой не собирается |
| AC-18 | Process death | **FAIL (review)** | `MainActivity` создаёт **новый пустой** `SavedStateHandle()` в фабрике (B-07) — сохранённое состояние не читается, восстановления не будет |
| AC-19 | `testTag`-контракт | **PARTIAL** | `tictactoe_screen` и `board` добавлены (B-02 закрыт); тегом-тестом не проверено — UI не компилируется |
| AC-20 | Анимация появления символа | **NOT RUN** | Нет эмулятора; сборка красная |
| AC-21 | Линия только по выигрышным клеткам | **NOT RUN** | Нет эмулятора; сборка красная |
| AC-22 | Фон/возврат | **NOT RUN** | Требует устройства |

**Итог:** end-to-end не подтверждён ни один AC; сборка падает (B-06), AC-18 дефектен по коду (B-07), AC-20…AC-22 не проверены. Вердикт `APPROVED` невозможен.

---

## 4. Дефекты (строго по `AC-*`)

### B-06 — `Blocker`, AC-01…AC-22: проект по-прежнему не компилируется (51 ошибка)

`:app:compileDebugKotlin FAILED`. Круг 1 закрыл часть причин, но замена wildcard-импортов на ручной список сделана неполно: часть нужных импортов потеряна, а один добавлен неверно.

1. **`ui/TicTacToeScreen.kt:12` — `import androidx.compose.foundation.layout.weight`.**
   `weight` — member-extension `RowScope`/`ColumnScope`, импортировать его нельзя; строка подтягивает внутреннее свойство `RowColumnParentData?.weight: Float`, из-за чего в 107 и 111 ошибка `Expression 'weight' of type 'kotlin.Float' cannot be invoked as a function`. Строку удалить: внутри `Row`/`Column` `Modifier.weight(1f)` доступен и без импорта.
2. **Потеряны импорты `foundation.layout`:** `Column`, `Row`, `Box`, `aspectRatio`, `width` (ошибки на строках 57, 66, 92, 95, 105, 107, 136, 177, 179).
3. **`SemanticsRole` не существует** (`ui.semantics.SemanticsRole`, строки 28 и 184). В Compose это `Role` из `androidx.compose.ui.semantics.Role`.
4. **`Modifier.contentDescription(...)` — такого API нет** (строка 182: `Expression 'contentDescription' of type 'kotlin.String' cannot be invoked as a function`). Импортировано свойство `SemanticsPropertyReceiver.contentDescription`, а не функция. Правильно — через блок `semantics { }`. Также не импортирован сам `Modifier.semantics` (строка 183).
5. **Потеряны импорты:** `androidx.compose.ui.graphics.graphicsLayer` (строка 190, каскад 191–193), `androidx.compose.ui.geometry.center` (строка 198), `kotlin.math.min` (строки 199, 286), `androidx.compose.ui.graphics.drawscope.DrawScope` (строка 232, каскад 233–263: `size`, `toPx`, `drawLine`).
6. **`clipRect()` без лямбды** (строка 304: `No value passed for parameter 'block'`). Нужно `clipRect { …рисуем линию… }`.
7. **`MainActivity.kt:32` — не импортирован `androidx.compose.runtime.collectAsState`.**

Остаётся и мусорный импорт `androidx.compose.ui.graphics.Paint` (строка 22) — не ошибка, но признак незавершённой правки.

**Готовый список правок для `TicTacToeScreen.kt`** (в дополнение к уже существующим импортам):

```kotlin
// удалить: import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import kotlin.math.min
```

```kotlin
// клетка: вместо .contentDescription("…").semantics { role = SemanticsRole.Button }
.semantics {
    contentDescription = "Клетка ${index + 1}, $description"
    role = Role.Button
}
```

```kotlin
// WinLine: вместо голого clipRect()
clipRect {
    drawLine(color = winColor, start = start, end = currentEnd, strokeWidth = strokeWidth, cap = StrokeCap.Round)
}
```

### B-07 — `Major`, AC-17/AC-18: `SavedStateHandle` отвязан от реального состояния Activity

В `MainActivity` фабрика создаёт **новый** handle на каждый запуск процесса:

```kotlin
factory = TicTacToeViewModel.Factory(SavedStateHandle())
```

`SavedStateHandle()` без аргументов — пустой in-memory объект, он не связан с `SavedStateRegistry` Activity. Запись в него не переживает process death, поэтому AC-18 (и «холодный» старт после смерти процесса в AC-17) не выполняется, хотя в круге 1 VM-тесты на пересоздание с тем же handle были зелёными.

Правильно: не создавать handle вручную, а дать его владельцу (`SavedStateRegistryOwner`). Для `ComponentActivity` достаточно `viewModel()` без фабрики — дефолтная `SavedStateViewModelFactory` Activity умеет конструировать ViewModel с `(SavedStateHandle)`:

```kotlin
val viewModel: TicTacToeViewModel = viewModel()
```

Если фабрика нужна явно — она должна получать handle из реестра Activity, а не `SavedStateHandle()`:

```kotlin
factory = SavedStateViewModelFactory(application, this@MainActivity)
```

После этого вложенный `TicTacToeViewModel.Factory` не нужен. `docs/ARCHITECTURE.md` при этом всё ещё описывает `SavedStateViewModelFactory` — то есть документация и код расходятся.

### B-08 — `Major` (процесс): отчёт разработчика не соответствует фактам

`docs/reports/petrovich.md` утверждает, что «исправлены все недостающие импорты» и что локальная компиляция не удаётся «из-за проблемы разрешения Compose KMP-модулей». Фактически `:app:compileDebugKotlin` в этом окружении доходит до Kotlin-компилятора и падает на **конкретных неразрешённых ссылках** в двух файлах (см. B-06). Проблема не в classpath и не в AAR: `androidx.compose.*`-классы резолвятся, не хватает именно импортов. Из-за этой формулировки полный прогон не был сделан до передачи в QA.

### B-09 — `Minor` (гигиена репозитория): `app/build/` не игнорируется

`.gitignore` содержит `/build` (только корень), поэтому `app/build/` попадает в рабочее дерево как untracked. Добавить `**/build/` или `app/build/`, чтобы артефакты сборки не уехали в коммит.

---

## 5. QA-активы

| Файл | Набор | Статус |
| :--- | :--- | :--- |
| `app/src/test/java/com/example/game/domain/GameEngineQaTest.kt` | 21 тест, AC-01…AC-16, E-01/E-02/E-03/E-09/E-11, все 8 линий | не менялся; на коммите не исполнялся (B-06), зелёный в круге 1 |
| `app/src/test/java/com/example/game/presentation/TicTacToeViewModelTest.kt` | 12 тестов, AC-01…AC-05, AC-07, AC-11, AC-15…AC-18, E-11 | не менялся; зелёный в круге 1 |
| `app/src/androidTest/java/com/example/game/TicTacToeScreenTest.kt` | Compose UI: AC-01, AC-02, AC-04, AC-06, AC-07, AC-11, AC-15, AC-19 | не менялся; не запускался (нет эмулятора) |
| `app/src/test/java/com/example/game/domain/GameEngineTest.kt` | 15 тестов разработчика, исправлены в круге 1 (B-03/B-04) | не менялся |

---

## 6. Вердикт

**`REJECTED`**, `QA_ATTEMPT = 2 / 3`.

Условия для `APPROVED` на следующем (последнем) круге:
1. B-06 — зелёный `gradlew testDebugUnitTest` на полном проекте (51 ошибка должна уйти в 0). Проверять **на полном проекте**, не срезом.
2. B-07 — `SavedStateHandle` из реестра Activity; AC-18 должен восстанавливать состояние после process death.
3. Прогнать QA-наборы на полном коммите; для AC-20/AC-21/AC-22 приложить доказательство с устройства/эмулятора.

Передача: `android-dev` (Петька). После исправления — QA-круг 3 (последняя попытка из 3).

---

## Приложение. Круг 1 (`d643a9a`, `QA_ATTEMPT 1/3`) — кратко

- `BUILD FAILED`: 107 ошибок (`ui/TicTacToeScreen.kt` — 101, `MainActivity.kt` — 6) — отсутствующие импорты, `weight` вне scope, `MaterialTheme`/`LocalDensity` внутри `Canvas`-лямбд, `Paint.Style.Stroke`, `StateFlow` вместо `TicTacToeUiState`.
- B-02: отсутствовали `tictactoe_screen` и `board`.
- B-03/B-04: `GameEngineTest` не компилировался (ложные импорты JUnit 5) и содержал 4 неверных сценария — исправлено в рамках QA.
- B-05: CI реагирует только на `main`/PR в `main`, пуш в `feat/*` его не запускает.
- Домен + ViewModel в изоляции: `BUILD SUCCESSFUL`, 33 QA-теста + 15 тестов разработчика.
