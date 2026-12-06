# Отчёт QA — `FEAT-01` Core Gameplay 3×3

**Кузька (qa-engineer)** · 2026-12-06 · ветка `feat/FEAT-01-core-gameplay` (коммит `03058e1`) · попытка `2 / 3`

## Вердикт: `REJECTED`

Проект **всё ещё не компилируется**, поэтому ни один AC не подтверждён end-to-end. `APPROVED` без зелёной сборки не ставится.

## Что проверено запуском

Полный прогон на коммите `03058e1` (не срез, без `--tests`), с установленным Android SDK 34:

```
.\gradlew.bat testDebugUnitTest --console=plain --no-daemon --no-configuration-cache
→ :app:compileDebugKotlin FAILED — 51 ошибка
→ BUILD FAILED in 47s
```

- `ui/TicTacToeScreen.kt` — 50 ошибок, `MainActivity.kt` — 1.
- До тестов дело не дошло: `:app:compileDebugUnitTestKotlin` не стартовала.
- Динамика: круг 1 — 107 ошибок, круг 2 — 51. Шаг вперёд есть, приёмки нет.
- Эмулятора нет: `connectedDebugAndroidTest` не запускался, AC-20/21/22 остаются непроверенными.

QA-тесты разработчик **не менял** (`app/src/test/**`, `app/src/androidTest/**` отсутствуют в diff) — это проверено, нарушения нет. Домен в коммите не тронут, в `TicTacToeViewModel` добавлена только вложенная фабрика и файл компилируется чисто, поэтому зелёный результат круга 1 для домена и VM (33 QA-теста + 15 тестов разработчика) сохраняет силу, но на этом коммите не исполнялся.

## Блокеры

1. **B-06 — сборка (AC-01…AC-22).** Wildcard-импорты заменили ручным списком, и он неполный:
   - `import androidx.compose.foundation.layout.weight` — member-extension импортировать нельзя, строка подтягивает внутреннее свойство; `Modifier.weight(1f)` внутри `Row`/`Column` работает и без импорта;
   - потеряны `Column`, `Row`, `Box`, `aspectRatio`, `width`, `graphicsLayer`, `geometry.center`, `kotlin.math.min`, `drawscope.DrawScope`;
   - `SemanticsRole` не существует — нужен `Role`; `Modifier.contentDescription(...)` как функции нет — только `semantics { contentDescription = …; role = Role.Button }`;
   - `clipRect()` вызван без лямбды;
   - в `MainActivity` не импортирован `collectAsState`.
2. **B-07 — AC-18.** `TicTacToeViewModel.Factory(SavedStateHandle())` создаёт пустой handle, не связанный с реестром Activity: process death не восстановится. Нужен `viewModel()` без фабрики (дефолтная фабрика Activity умеет `(SavedStateHandle)`) либо фабрика от `SavedStateRegistryOwner`.
3. **B-08 — процесс.** Отчёт разработчика говорит «все импорты исправлены» и ссылается на «проблему Compose KMP» в окружении; фактически компилятор падает на конкретных неразрешённых ссылках в двух файлах. Из-за этого полный прогон не сделали до передачи в QA.
4. **B-09 — гигиена.** `.gitignore` закрывает только `/build`; `app/build/` остаётся untracked — добавить `**/build/`.

Что реально закрыто с круга 1: добавлены `testTag("tictactoe_screen")` и `testTag("board")` (B-02), цвета и толщина вынесены из `Canvas`-лямбд, `Paint.Style.Stroke` заменён на `Stroke(width = …)`, `weight` передаётся через `modifier` из `Row` — схема верная, ломает её только лишний импорт.

## Дальше

Передаю `android-dev` (Петька). Осталась **одна** попытка. Минимум для `APPROVED`: зелёный `gradlew testDebugUnitTest` на полном проекте, корректный `SavedStateHandle` (AC-18), прогон QA-наборов; для AC-20/AC-21/AC-22 — отчёт с эмулятора. Готовый список правок — в `docs/qa/PROTOCOL_core_gameplay.md` §4 (B-06), состояние — `docs/STATE.md` (`REJECTED`, `QA_ATTEMPT 2/3`).

*Windows-заметка: при `GRADLE_USER_HOME` в пути с кириллицей тестовые воркеры падают с `ClassNotFoundException: GradleWorkerMain`; запускайте с ASCII-путём, например `GRADLE_USER_HOME=C:\gradle-home`.*
