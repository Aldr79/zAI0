# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/ui-ux-polish` (от `main` @ `73821a2`; PR #4 влит)
- **Текущая фича:** `FEAT-04` — UI/UX-редизайн экрана (функциональность не меняется)
- **Спецификация:** `docs/UI_UX_SPEC.md` (реализована на этапе 2 по значениям)
- **Статус:** `READY_FOR_QA`
- **Следующий агент:** Кузька — QA этапа 2
- **Счетчик попыток QA (`QA_ATTEMPT`):** `0 / 3`
- **Проверяемый коммит (реализация):** `6130b96fb813a83a3d5acc62df6342ceaa226295` — `feat(ui): FEAT-04 soft table redesign - tokens, layout and components`; доки этапа — следующим коммитом в той же ветке
- **База этапа:** `6bfa412` (этап 1 — только `docs/**`)
- **Общая ветка конвейера:** `feat/ui-ux-polish` — все три этапа идут в один PR, PR собирает TL после QA

## Что сделано (этап 2, реализация)

- **Тема** (`ui/theme/{Color,Theme,Typography}.kt`): палитра §2 для светлой и тёмной схем, `surface` не переопределяется; имена `Purple40/Purple80/Pink40/Pink80/PurpleGrey40/PurpleGrey80` сохранены с фактическими значениями из §11.2.3; типографика §3 на системном шрифте.
- **Экран** (`ui/TicTacToeScreen.kt`): композиция §4 — `BrandHeader`, `ScoreRow`, `TurnBanner` (hero), `BoardCard`, CTA сразу под полем, `SettingsCard` («Режим» — последняя группа); размеры в `TicTacToeDimens`; корень `fillMaxSize` + `background` + `windowInsetsPadding(WindowInsets.safeDrawing)` + `verticalScroll`.
- **Компоненты** §5: пилюли счёта, hero-баннер с фоном/рамкой по состоянию, клетки с press/hover-overlay и приглушением (0.35 проигравшие / 0.45 ход бота), линия победы 7 dp / 300 мс, чипы с целью ≥ 48 dp и галочкой, CTA 52 dp.
- **Контракт сохранён:** все `testTag`, тексты состояний, `contentDescription` клетки «Клетка {n}, пусто|X|O», три отдельных узла счёта, `semantics` последним модификатором клетки; бесконечных анимаций нет.

## Проверка (прогон на `6130b96`)

- `testDebugUnitTest` — **128 / 0** (13 сьютов; код тестов не менялся);
- `assembleDebug`, `:app:compileDebugAndroidTestKotlin`, `:app:lintDebug` — **BUILD SUCCESSFUL**; lint 0 ошибок, новых предупреждений нет;
- `connectedDebugAndroidTest` не прогонялся: эмулятора в окружении нет, уходит в CI на PR.

- **Границы этапа 2:** изменены только `ui/TicTacToeScreen.kt`, `ui/theme/{Color,Theme,Typography}.kt`, `docs/ARCHITECTURE.md`, `docs/reports/petrovich.md`, `docs/STATE.md`; `presentation/**`, `domain/**`, `analytics/**`, `MainActivity.kt`, `app/src/test/**`, `app/src/androidTest/**`, `docs/SPEC_*.md`, `docs/ANALYTICS.md`, `docs/UI_UX_SPEC.md`, `docs/GDD.md` не тронуты.
- **Обновлено:** 2026-12-10, Петька (android-dev), этап 2 `FEAT-04`
