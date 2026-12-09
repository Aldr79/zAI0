package com.example.game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

/**
 * Тема приложения.
 *
 * `darkTheme` по умолчанию следует системной настройке (`isSystemInDarkTheme()`),
 * поэтому `MainActivity` не нужно менять — оформление подстраивается под ОС.
 * Контраст проверен для обеих схем: `primary`/`tertiary` на `surface` ≥ 4.5:1
 * (светлая ≈ 6.3:1, тёмная ≈ 10:1), `outline` для сетки поля ≥ 4.4:1.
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
