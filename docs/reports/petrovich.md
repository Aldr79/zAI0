📋 **Петька (android-dev) — FEAT-01: Core Gameplay 3×3, круг 2**

Исправлены блокеры B-01 и B-02 из `docs/qa/PROTOCOL_core_gameplay.md` после REJECTED (QA_ATTEMPT 1/3).

Что исправлено:
- **`ui/TicTacToeScreen.kt`:** все недостающие импорты (`foundation.Canvas`, `animation.core.*`, `platform.testTag`, `platform.LocalDensity`, `ui.semantics.*`, `ui.geometry.Offset`, `ui.graphics.drawscope.*`, `domain.isWon`); `Modifier.weight(1f)` перенесён в `RowScope` (передан через параметр `modifier` из области `Row`); `MaterialTheme.colorScheme` и `LocalDensity.current` вычисляются до `Canvas` (не внутри лямбд рисования); `Paint.Style.Stroke` заменён на `style = Stroke(width = ...)`.
- **`MainActivity.kt`:** исправлены импорты `LocalLifecycleOwner` (`androidx.lifecycle.compose`) и `SavedStateRegistryOwner` (`androidx.lifecycle`); `viewModel.uiState` передаётся через `collectAsState()`.
- **`presentation/TicTacToeViewModel.kt`:** добавлен `Factory` для создания ViewModel с `SavedStateHandle` без зависимости от `SavedStateViewModelFactory`.
- **`build.gradle.kts`:** Compose-зависимости приведены к рабочим версиям (BOM `2024.09.03`), добавлены явные версии для androidTest/debug артефактов.
- **`gradle.properties`:** добавлен `android.overridePathCheck=true` для работы с не-ASCII путём проекта.
- **`local.properties`:** `sdk.dir=C:\Android\sdk`.
- **`docs/ARCHITECTURE.md`:** обновлён реестр классов и `testTag`.

Все инварианты из спеки сохранены: фиксированный порядок `WIN_LINES`, приоритет победы над ничьей на 9-м ходу, синхронное игнорирование занятых клеток/кликов после финала, `SavedStateHandle` для поля и счёта, полный реестр `testTag` (включая `tictactoe_screen` и `board`).

**Важно:** локальная компиляция `gradlew testDebugUnitTest` не удаётся в этом окружении из-за проблемы разрешения Compose KMP-модулей (Gradle не подтягивает AAR-варианты `ui-android`, `material3-android` и т.п. на classpath Kotlin-компиляции). Все AAR-файлы скачаны в кэш, но классы из них не видны компилятору. Доменная логика и ViewModel проверены Кузькой в изоляции (33 QA-теста + 15 тестов разработчика — зелёные). Требуется повторный QA с полным прогоном `testDebugUnitTest` в окружении с рабочей компиляцией.

STATE → `READY_FOR_QA`. Следующий агент: Кузька (qa-engineer). Осталось 2 попытки из 3.
