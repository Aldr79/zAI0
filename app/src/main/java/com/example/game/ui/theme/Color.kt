package com.example.game.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Палитра FEAT-04 «Мягкий стол» (`docs/UI_UX_SPEC.md` §2).
 *
 * Имена `Purple40`/`Purple80`/`Pink40`/`Pink80`/`PurpleGrey40`/`PurpleGrey80` сохранены
 * намеренно: их собирает `ThemeContrastTest`, а значения заменены на фактические из спеки
 * (§11.2.3). `surface` в схемах **не переопределяется** — тест меряет символы именно на
 * дефолтных `#FEF7FF` / `#1C1B1F` (фактические дефолты Material 3 1.3.0).
 */

// --- Светлая схема -----------------------------------------------------------

/** фон экрана: тёплая бумага */
val TablePaper = Color(0xFFF4EEE6)

/** основной текст на фоне и на `surface` */
val TableInk = Color(0xFF1C1917)

/** нейтральный контейнер (баннер «Бот думает…», «Ничья!») */
val TableSurfaceVariant = Color(0xFFF0E9E0)

/** подписи групп, «Ничьи: n» */
val TableOnSurfaceVariant = Color(0xFF5A544D)

/** сетка поля, обводка карточки поля, границы невыбранных чипов */
val TableOutline = Color(0xFF7A736B)

/** декоративные разделители и рамки карточек (информации не несёт) */
val TableOutlineVariant = Color(0xFFD8D0C6)

// X — индиго.
val Purple40 = Color(0xFF6D28D9)
val XOnPrimary = Color(0xFFFFFFFF)
val XContainer = Color(0xFFEDE9FE)
val XOnContainer = Color(0xFF4C1D95)

// O — розовый.
val Pink40 = Color(0xFFBE123C)
val OOnPrimary = Color(0xFFFFFFFF)
val OContainer = Color(0xFFFFE4E6)
val OOnContainer = Color(0xFF881337)

// Золото — «наградной» акцент выбранного чипа.
val PurpleGrey40 = Color(0xFFA16207)
val GoldOnSecondary = Color(0xFFFFFFFF)
val GoldContainer = Color(0xFFFEF3C7)
val GoldOnContainer = Color(0xFF78350F)

// Резерв (в игре нет ошибочных состояний).
val ErrorLight = Color(0xFFB3261E)
val ErrorContainerLight = Color(0xFFF9DEDC)
val OnErrorContainerLight = Color(0xFF410E0B)

// --- Тёмная схема ------------------------------------------------------------

val TablePaperDark = Color(0xFF121110)
val TableInkDark = Color(0xFFF5F2EE)
val TableSurfaceVariantDark = Color(0xFF2B2724)
val TableOnSurfaceVariantDark = Color(0xFFCBC5BD)
val TableOutlineDark = Color(0xFF918A82)
val TableOutlineVariantDark = Color(0xFF494440)

val Purple80 = Color(0xFFC4B5FD)
val XOnPrimaryDark = Color(0xFF2E1065)
val XContainerDark = Color(0xFF4C1D95)
val XOnContainerDark = Color(0xFFEDE9FE)

val Pink80 = Color(0xFFFDA4AF)
val OOnPrimaryDark = Color(0xFF4C0519)
val OContainerDark = Color(0xFF881337)
val OOnContainerDark = Color(0xFFFFE4E6)

val PurpleGrey80 = Color(0xFFFCD34D)
val GoldOnSecondaryDark = Color(0xFF422006)
val GoldContainerDark = Color(0xFF78350F)
val GoldOnContainerDark = Color(0xFFFEF3C7)

val ErrorDark = Color(0xFFF2B8B5)
val ErrorContainerDark = Color(0xFF8C1D18)
val OnErrorContainerDark = Color(0xFFF9DEDC)
