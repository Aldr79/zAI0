📋 **Петька (android-dev) — FEAT-01: Core Gameplay 3×3, круг 3**

Исправлены блокеры B-06 и B-07 из `docs/qa/PROTOCOL_core_gameplay.md` §4 после REJECTED (QA_ATTEMPT 2/3). Отчёт круга 2, упавшего на квоте провайдера, заменён этим.

## Что исправлено

- **B-06, `ui/TicTacToeScreen.kt`**
  - удалён недопустимый `import androidx.compose.foundation.layout.weight` (member-extension, внутри `Row`/`Column` виден без импорта);
  - восстановлены явные импорты `Column`, `Row`, `Box`, `aspectRatio`, `width`, `graphicsLayer`, `geometry.center`, `drawscope.DrawScope`, `kotlin.math.min`;
  - `SemanticsRole` → `Role`: `semantics { contentDescription = "Клетка N, X|O|пусто"; role = Role.Button }`, несуществующий `Modifier.contentDescription(...)` убран;
  - `clipRect()` теперь вызывается с лямбдой и реально клиппит линию победы;
  - `drawCircle` получает только `style = Stroke(width = …)` (лишний `strokeWidth` убран);
  - в `graphicsLayer` — `this.alpha/scaleX/scaleY`, чтобы не присваивать внешние `val`.
- **B-07 (AC-18), `MainActivity.kt` / `presentation/TicTacToeViewModel.kt`**
  - удалён вложенный `Factory(SavedStateHandle())`, не связанный с реестром Activity;
  - `viewModel()` берётся из дефолтной фабрики `ComponentActivity`, которая конструирует VM с `(SavedStateHandle)` из `SavedStateRegistry` — поле и счёт переживают process death;
  - `uiState` собирается через `collectAsState()`.

Инварианты спеки не тронуты: фиксированный порядок `WIN_LINES`, приоритет победы над ничьей на 9-м ходу, синхронный игнор занятых клеток и кликов после финала, `SavedStateHandle` для поля и счёта. QA-тесты (`GameEngineQaTest`, `TicTacToeViewModelTest`, `TicTacToeScreenTest`) не изменялись.

## Локальная проверка

```
gradlew testDebugUnitTest        -> BUILD SUCCESSFUL
  GameEngineQaTest          21 / 0 failures
  TicTacToeViewModelTest    12 / 0 failures
  GameEngineTest            15 / 0 failures
  ExampleUnitTest            1 / 0 failures
gradlew :app:compileDebugAndroidTestKotlin  -> BUILD SUCCESSFUL
gradlew :app:assembleDebug                  -> BUILD SUCCESSFUL
```

Окружение: Windows, JDK 17.0.17 (Temurin), Android SDK 34 (`C:\Android\sdk`), Gradle 8.9, `GRADLE_USER_HOME=C:\gradle-home-fresh`.

**Ограничение окружения:** рабочая папка агента — `C:\Users\Ал\…` (кириллица). При прогоне прямо из неё Gradle test worker падает с `ClassNotFoundException` на классах тестов (класс-файлы при этом собраны), то есть это дефект пути, а не кода. Поэтому прогон выполнен из ASCII-копии того же дерева (`C:\zai0-asc`) с теми же исходниками и тем же `GRADLE_USER_HOME` — там всё зелёное. Кузьке: если её окружение использует ASCII-путь, прогон должен пройти штатно.

UI-набор Кузьки (`connectedDebugAndroidTest`) без эмулятора не запускается — проверена только компиляция (`compileDebugAndroidTestKotlin`). AC-20/21/22 остаются `NOT RUN` по эмулятору.

STATE → `READY_FOR_QA`. Следующий агент: Кузька (qa-engineer). Это третья и последняя попытка.
