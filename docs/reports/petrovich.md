📋 **Петька (android-dev) — FEAT-03: UI/a11y, круг 1**

Этап 3 по навыку `web-design-guidelines`, правила переложены на Compose. Поведение игры и аналитика (no-op) не менялись.

## Что сделано

- **Клетки.** `contentDescription` оставлен символ в символ («Клетка {n}, пусто|X|O»); добавлены `stateDescription` («свободно» / «занято X» / «занято O», у линии победы + «выигрышная клетка»), `selected` для выигрышных клеток, `onClickLabel` («Поставить X»), `disabled()` при ходе бота, на занятой клетке и после финала.
- **Live-region.** Индикатор хода — `liveRegion = Polite`: смена хода и финал объявляются без перевода фокуса; тексты и теги прежние.
- **Счёт.** Три отдельных `Text` с прежними `testTag` и текстом, осмысленное чтение («Побед X: 0»); `FlowRow` переносит элементы при `fontScale 2.0`.
- **Цели.** Чипы в `minimumInteractiveComponentSize()` (32 dp визуально, ≥ 48 dp цель); «Новая игра» — `heightIn(48.dp)`, `widthIn(min = 200.dp)`.
- **Тема.** `darkTheme = isSystemInDarkTheme()`, `MainActivity` не тронут. На `surface`: `primary`/`tertiary` 6.31:1, сетка на `outline` 4.44:1 вместо `outlineVariant` (1.66:1); в тёмной 10.05 / 10.08 / 5.41.
- **Reduced motion.** `ValueAnimator.areAnimatorsEnabled()`: анимации на `snap()`, итоговое поле то же.

## Проверка

123 / 0 unit-тестов, `assembleDebug` и `compileDebugAndroidTestKotlin` — успешно, `lintDebug` — успешно, a11y-предупреждений нет. Эмулятора нет, `connectedDebugAndroidTest` не прогонялся — за Кузькой.
