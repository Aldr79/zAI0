# Протокол QA — `FEAT-03` Analytics + UI/a11y-рефакторинг

| Параметр | Значение |
| :--- | :--- |
| **Фича** | `FEAT-03` — продуктовая аналитика (`docs/ANALYTICS.md`) + UI/a11y (`docs/ARCHITECTURE.md` §9) |
| **Ветка** | `refactor/tictactoe` |
| **Проверяемый коммит** | `0945c4a` (`37358d2..0945c4a` — этап 3; аналитика этапа 2 — `9a8df90`/`37358d2`) |
| **QA-попытка** | `1 / 3` |
| **Вердикт** | **`READY_FOR_MERGE`** (дефектов продукта не найдено; есть 2 замечания уровня nit/design, см. §6) |
| **Дата** | 2026-12-09 |
| **QA** | Кузька (qa-engineer) |
| **Окружение** | Windows, JDK 17.0.17 (Temurin), Android SDK 34, Gradle 8.9 wrapper, `GRADLE_USER_HOME=C:\gradle-home`, прогон из ASCII-копии `C:\qa-r4` |

---

## 1. Что и как запускалось

Полный прогон на коммите `0945c4a`; production-код и существующие тесты не менялись —
добавлены только новые тест-файлы.

```powershell
$env:GRADLE_USER_HOME = 'C:\gradle-home'
$env:ANDROID_HOME     = 'C:\Android\sdk'
$env:ANDROID_SDK_ROOT = 'C:\Android\sdk'

.\gradlew.bat testDebugUnitTest --console=plain --no-daemon
.\gradlew.bat assembleDebug :app:compileDebugAndroidTestKotlin --console=plain --no-daemon
```

**Результат**

| Проверка | Результат |
| :--- | :--- |
| `:app:testDebugUnitTest` | **BUILD SUCCESSFUL, 128 / 0**, 13 сьютов: 123 прежних без изменений + `ThemeContrastTest` (2) + `AnalyticsEventOrderQaTest` (3) |
| `:app:assembleDebug` | **BUILD SUCCESSFUL** |
| `:app:compileDebugAndroidTestKotlin` | **BUILD SUCCESSFUL** (новые e2e-наборы компилируются) |
| `connectedDebugAndroidTest` | **не запускался**: `adb devices` — пустой список, `system-images`/AVD не установлены |
| Существующие тесты | `app/src/test/**`, `app/src/androidTest/TicTacToeScreenTest.kt` — без правок (`git status` содержит только новые файлы) |

**Окружение (не дефект кода).** В пути чекаута есть кириллица (`C:\Users\Ал\…`), из-за неё
Gradle test worker падает `ClassNotFoundException`. Прогон выполнен из ASCII-копии того же
дерева (`C:\qa-r4`, без `.git`/`app/build`) с тем же `GRADLE_USER_HOME`. Исходники для этого
не менялись.

**Запуск instrumentation (CI / машина с эмулятором)**

```powershell
.\gradlew.bat connectedDebugAndroidTest --console=plain
# или только новые наборы:
.\gradlew.bat connectedDebugAndroidTest `
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.game.PvpGameFlowE2eTest,com.example.game.VsBotGameFlowE2eTest,com.example.game.AccessibilityContractE2eTest
```

---

## 2. Новые тесты

### 2.1. JVM (`app/src/test/**`)

| Файл | Тесты | Что закрывает |
| :--- | :--- | :--- |
| `presentation/AnalyticsEventOrderQaTest.kt` | 3 | `session_started` первым событием; `move_made` **непосредственно перед** `round_finished` для хода человека и для хода бота; `round_finished` — последнее событие раунда |
| `ui/theme/ThemeContrastTest.kt` | 2 | WCAG-контраст `primary`/`tertiary` ≥ 4.5:1 и `outline` ≥ 3:1 на `surface` в светлой и тёмной схемах |

### 2.2. Compose UI / instrumentation (`app/src/androidTest/java/com/example/game/`)

Существующий `TicTacToeScreenTest.kt` не тронут. Новые файлы:

| Файл | Тесты | Сценарии |
| :--- | :--- | :--- |
| `PvpGameFlowE2eTest.kt` | 7 | победа X по горизонтали (счёт, индикатор), победа O, ничья, занятая клетка игнорируется, клики после финала ничего не меняют, «Новая игра» сохраняет счёт и чистит поле, счёт копится между раундами |
| `VsBotGameFlowE2eTest.kt` | 3 | выбор режима открывает сложность/первый ход и `human_symbol_label`, смена сложности и первого хода отражается в `selected`; человек первым → бот отвечает и возвращает управление; бот первым → открывает раунд, ход человека принимается; возврат в PvP скрывает селекторы |
| `AccessibilityContractE2eTest.kt` | 9 | точные `contentDescription` стартового поля, `stateDescription` «свободно»/«занято X»/«занято O», `selected` + «выигрышная клетка» у линии победы, `disabled` вне хода, `liveRegion = Polite` у `turn_indicator`, точные тексты и чтения счёта, `fontScale 2.0` без выхода за экран, цели чипов/клеток ≥ 48 dp, тёмная тема |

Ход бота ждётся условием (`waitUntil`: индикатор хода + число занятых клеток), без
фиксированных `sleep`. Конкретная клетка бота не проверяется — `MEDIUM` валиден, но не
предсказуем по UI-контракту.

---

## 3. Матрица `AC-AL-01…23` → тест

Все 23 AC покрыты unit-тестами; порядок событий дополнительно закрыт новым набором.

| AC | Статус | Тест |
| :--- | :--- | :--- |
| AC-AL-01 | покрыт | `AnalyticsViewModelTest.AC-AL-01 …` + прогон 123 прежних без правок |
| AC-AL-02 | покрыт | `AnalyticsViewModelTest.AC-AL-02 …` |
| AC-AL-03 | покрыт | `AnalyticsViewModelTest.AC-AL-03 …` |
| AC-AL-04 | покрыт | `AnalyticsViewModelTest.AC-AL-04 …` |
| AC-AL-05 | покрыт | `AnalyticsViewModelTest.AC-AL-05 …` + `AnalyticsEventOrderQaTest.session started is the first event …` |
| AC-AL-06 | покрыт | `AnalyticsViewModelTest.AC-AL-06 …` |
| AC-AL-07 | покрыт | `AnalyticsViewModelTest.AC-AL-07 …` |
| AC-AL-08 | покрыт | `AnalyticsViewModelTest.AC-AL-08 …` + `AnalyticsEventOrderQaTest.human winning move …` |
| AC-AL-09 | покрыт | `AnalyticsViewModelTest.AC-AL-09 …` |
| AC-AL-10 | покрыт | `AnalyticsViewModelTest.AC-AL-10 …` |
| AC-AL-11 | покрыт | `AnalyticsViewModelTest.AC-AL-11 …` + order-тест (порядок `move_made → round_finished`) |
| AC-AL-12 | покрыт | `AnalyticsViewModelTest.AC-AL-12 …` |
| AC-AL-13 | покрыт | `AnalyticsViewModelTest.AC-AL-13 …` |
| AC-AL-14 | покрыт | `AnalyticsViewModelTest.AC-AL-14 …` |
| AC-AL-15 | покрыт | `AnalyticsViewModelTest.AC-AL-15 …` (проверен и порядок `abandoned → clicked → started`) |
| AC-AL-16 | покрыт | `AnalyticsViewModelTest.AC-AL-16 …` |
| AC-AL-17 | покрыт | `AnalyticsViewModelTest.AC-AL-17 …` |
| AC-AL-18 | покрыт | `AnalyticsViewModelTest.AC-AL-18 …` |
| AC-AL-19 | покрыт | `AnalyticsViewModelTest.AC-AL-19 …` (2 теста: повтор интента и протухший ход бота) |
| AC-AL-20 | покрыт | `AnalyticsEventContractTest.AC-AL-20 …` (скан `ui/**` и `MainActivity.kt`) |
| AC-AL-21 | покрыт | `AnalyticsEventContractTest.AC-AL-21 …` |
| AC-AL-22 | покрыт | `AnalyticsEventContractTest.AC-AL-22 …` |
| AC-AL-23 | покрыт частично | `AnalyticsViewModelTest.AC-AL-23 …` проверяет паритет `uiState` и число ходов бота; реальные тайминги не измеряются (у no-op нет кода, который мог бы их сдвинуть) |

**Дополнительно проверено (вне списка AC, §6.6 спеки):**
`AnalyticsViewModelTest.VS_BOT human result maps win and loss` — `human_result = WIN/LOSS` в
VS_BOT (в PvP — `NOT_APPLICABLE`, это же проверяет AC-AL-11).

**Отдельные инварианты, запрошенные TL:**

| Инвариант | Где проверен | Результат |
| :--- | :--- | :--- |
| exactly-once `session_started` | AC-AL-02, AC-AL-03, order-тест | 1 событие на ViewModel, интенты не дублируют |
| exactly-once `round_finished` | AC-AL-11, AC-AL-13, AC-AL-19, order-тест | 1 событие на переход `IN_PROGRESS → терминальный` |
| порядок `move_made → round_finished` | `AnalyticsEventOrderQaTest` (человек и бот) | ход строго до финала, между ними других событий нет |
| `durationMs = null` для восстановленного раунда | AC-AL-14 + LOSS-кейс VS_BOT | `null` |
| `human_result` в PvP / VS_BOT | AC-AL-11 / `VS_BOT human result …` | `NOT_APPLICABLE` / `WIN`·`LOSS` |
| нет ссылок на аналитику из `ui/**` и `MainActivity` | AC-AL-20 + `grep` по `app/src/main` | совпадений вне `analytics/**` и `presentation/**` нет |

---

## 4. Проверка поведения (этап 3) в тестах

| Пункт этапа 3 | Как проверено |
| :--- | :--- |
| Клетки `contentDescription` ровно «Клетка {n}, пусто\|X\|O» | `AccessibilityContractE2eTest`, `PvpGameFlowE2eTest` (`onNodeWithContentDescription` точным совпадением) |
| `stateDescription` «свободно»/«занято X»/«занято O», «…, выигрышная клетка» | `AccessibilityContractE2eTest.cellStateDescriptionReflectsOccupancy`, `.winningLineCellsAreSelectedAndAnnounced` |
| `selected` у линии победы | `.winningLineCellsAreSelectedAndAnnounced` (0–2 selected, 3–8 — нет) |
| `liveRegion` у `turn_indicator` | `.turnIndicatorIsPoliteLiveRegion` (`LiveRegionMode.Polite`) |
| Точные тексты и теги счёта | `.scoreTextsAndReadingsAreExact` (+ `PvpGameFlowE2eTest`) |
| Цели ≥ 48 dp | `.interactiveChipsAreAtLeast48DpTall` (все чипы + клетка) |
| `fontScale 2.0` | `.scoreRowSurvivesFontScale2` (тексты не меняются, элементы не выходят за ширину экрана) |
| Тёмная тема | `.darkThemeKeepsContentReadable` + `ThemeContrastTest` |
| Reduced motion | **только код** (`ValueAnimator.areAnimatorsEnabled()` → `snap()`); отключение системных анимаций требует устройства — ручной шаг §5 |
| Поведение игры не изменилось | `PvpGameFlowE2eTest` (поле/счёт/новая игра), `VsBotGameFlowE2eTest` (бот/сложности/первый ход), unit-наборы `StateRestorationQaTest`, `TicTacToeViewModelTest` |

Инструментальное исполнение этих тестов в текущем окружении невозможно: данных тестов
достаточно для автоматической проверки на первом же прогоне CI с эмулятором.

---

## 5. Ручная проверка a11y (устройство/эмулятор)

Порядок: приложение на `0945c4a`, TalkBack включён, «Настройки → Специальные возможности».

1. **TalkBack, пустое поле.** Поставить фокус на клетку 5.
   Ожидается: «Клетка 5, пусто, свободно, кнопка, Поставить X». Свайп по сетке читает все 9 клеток.
2. **TalkBack, после хода.** Сделать ход X в клетку 1 и навести на неё фокус.
   Ожидается: «Клетка 1, X, занято X, недоступно» (клетка не должна предлагать действие).
3. **TalkBack, победа.** Собрать линию X. Фокус на клетке линии.
   Ожидается: «…, занято X, выигрышная клетка, выбрано»; победа понятна без зрения — `selected`
   и текст, не только цвет/линия.
4. **Live-region.** Не уводя фокус с клетки, дождаться смены хода и финала.
   Ожидается: автоматическое объявление «Ход: O», затем «Победил X!» без перевода фокуса.
5. **Счёт.** Фокус на элементах счёта. Ожидается: «Побед X: 1», «Побед O: 0», «Ничьих: 0».
6. **`fontScale 2.0`.** Настройки → Шрифт: максимальный размер. Ожидается: три элемента счёта
   переносятся на вторую строку, текст не обрезан точками; «Новая игра» и чипы не обрезаны.
7. **Тёмная тема.** Системная тёмная тема. Ожидается: оба символа (X/O) и сетка поля читаются,
   сетка не «пропадает»; цвета соответствуют §9 `ARCHITECTURE.md`.
8. **Выключенные анимации.** Настройки разработчика → «Анимация окон/переходов/длительность» = выкл,
   перезапуск активности. Ожидается: символ появляется и линия победы рисуется мгновенно, итоговое
   состояние поля идентично анимационному.
9. **Крупные цели.** Включить «Показывать нажатия»/разметку в настройках разработчика: область
   нажатия чипа ≥ 48×48 dp и совпадает с видимой областью.

---

## 6. Дефекты и замечания

Функциональных дефектов нет. Найдено два замечания, оба не требуют правки production-кода
в этой ветке.

| # | Severity | Где | Ожидаемое / фактическое | Решение |
| :--- | :--- | :--- | :--- | :--- |
| N-1 | nit (docs) | `docs/ARCHITECTURE.md` §9, отчёт этапа 3 | Заявлен контраст `primary` **6.31:1**; пересчёт по WCAG даёт **6.02:1** (tertiary действительно 6.31:1). Порог 4.5:1 выполнен в обоих случаях | Правка текста документа, не кода. В этом рефакторинге не менял, чтобы не трогать чужой отчёт |
| N-2 | design (проверка на устройстве) | `TicTacToeCell` | `contentDescription` («Клетка 1, пусто») и `stateDescription` («свободно») дублируют друг друга в озвучке; требование сохранить точный формат `contentDescription` — причина дубля | Принято TL как предмет проверки на устройстве (§5 п.1–2); при избыточной многословности чистится одной строкой |

**Риски исполнения e2e (не дефекты).** Новые UI-тесты не исполнялись на устройстве: проверена
только компиляция. Первый прогон `connectedDebugAndroidTest` может вскрыть (а) поведение
`performClick` по `disabled`-клетке — в существующем наборе такой клик уже используется, но на
устройстве не подтверждён; (б) в VS_BOT тесты ждут реальные 600 мс задержки бота — таймаут
`waitUntil` 10 с, при экстремальной нагрузке возможен флап. Правки не ослабляют проверок.
