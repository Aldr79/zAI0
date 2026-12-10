📋 **Петька (android-dev) — FEAT-04 «Мягкий стол» (этап 2)**

Спека `docs/UI_UX_SPEC.md` реализована по значениям; функциональность, тексты и `testTag` не менялись.

- **Тема.** Палитра §2 в `Color.kt`/`Theme.kt` для обеих схем; имена `Purple*/Pink*/PurpleGrey*` сохранены, `surface` не переопределяется (`ThemeContrastTest`). Шкала §3 — `Typography.kt`, системный шрифт.
- **Экран.** `TicTacToeScreen.kt` по §4: `BrandHeader`, `ScoreRow`, `TurnBanner` (hero-баннер), `BoardCard`, CTA сразу под полем, `SettingsCard` с «Режимом» последней группой; размеры — `TicTacToeDimens`, корень на `safeDrawing`.
- **Клетки.** Появление 180 мс, press 6 % / hover 4 %, выигрышные 8 % + `selected`, проигравшие 0.35; «бот думает» — 0.45 и статичные три точки (без спиннера).
- **a11y:** семантика клетки, три узла счёта и `liveRegion` сохранены; цели ≥ 48 dp, reduced motion.

**Проверка:** 128 / 0 unit, `assembleDebug`, `compileDebugAndroidTestKotlin`, `lintDebug` — успешно; новых предупреждений нет. Эмулятора нет — `connectedDebugAndroidTest` за Кузькой; риски — §11 спеки.
