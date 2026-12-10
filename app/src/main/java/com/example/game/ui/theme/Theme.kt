package com.example.game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Схема FEAT-04 «Мягкий стол» (`docs/UI_UX_SPEC.md` §2.1).
 *
 * `surface` намеренно **не** переопределяется: его дефолты в Material 3 1.3.0
 * (`#FEF7FF` / `#1C1B1F`) и есть фон, на котором меряются символы, а `ThemeContrastTest`
 * собирает схему только из `primary`/`secondary`/`tertiary` и берёт поверхность по умолчанию.
 */
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    onPrimary = XOnPrimary,
    primaryContainer = XContainer,
    onPrimaryContainer = XOnContainer,
    secondary = PurpleGrey40,
    onSecondary = GoldOnSecondary,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldOnContainer,
    tertiary = Pink40,
    onTertiary = OOnPrimary,
    tertiaryContainer = OContainer,
    onTertiaryContainer = OOnContainer,
    background = TablePaper,
    onBackground = TableInk,
    onSurface = TableInk,
    surfaceVariant = TableSurfaceVariant,
    onSurfaceVariant = TableOnSurfaceVariant,
    outline = TableOutline,
    outlineVariant = TableOutlineVariant,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

/** Схема FEAT-04 «Мягкий стол» (`docs/UI_UX_SPEC.md` §2.2). */
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    onPrimary = XOnPrimaryDark,
    primaryContainer = XContainerDark,
    onPrimaryContainer = XOnContainerDark,
    secondary = PurpleGrey80,
    onSecondary = GoldOnSecondaryDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldOnContainerDark,
    tertiary = Pink80,
    onTertiary = OOnPrimaryDark,
    tertiaryContainer = OContainerDark,
    onTertiaryContainer = OOnContainerDark,
    background = TablePaperDark,
    onBackground = TableInkDark,
    onSurface = TableInkDark,
    surfaceVariant = TableSurfaceVariantDark,
    onSurfaceVariant = TableOnSurfaceVariantDark,
    outline = TableOutlineDark,
    outlineVariant = TableOutlineVariantDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

/**
 * Тема приложения.
 *
 * `darkTheme` по умолчанию следует системной настройке (`isSystemInDarkTheme()`),
 * поэтому `MainActivity` не нужно менять — оформление подстраивается под ОС.
 * Контраст проверен для обеих схем (`docs/UI_UX_SPEC.md` §2.3): `primary`/`tertiary`
 * на `surface` ≥ 4.5:1, `outline` для сетки поля ≥ 3:1.
 */
@Composable
fun TicTacToeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
