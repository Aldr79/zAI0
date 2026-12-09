package com.example.game.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

/**
 * JVM-проверка контраста палитры `FEAT-03` этапа 3 (`docs/ARCHITECTURE.md` §9).
 *
 * Цветовые константы берутся из production-палитры (`Color.kt`), поверхность и
 * сетка — из дефолтов Material3, потому что `Theme.kt` их не переопределяет. Схемы
 * собираются теми же тремя аргументами, что и в `Theme.kt`: это единственное
 * место, где правка темы может рассинхронизироваться, поэтому дублирование
 * здесь осознанное и зафиксировано в протоколе QA.
 *
 * Порог WCAG AA: текст и графика — ≥ 4.5:1, декоративные линии/сетка — ≥ 3:1.
 */
class ThemeContrastTest {

    private val lightScheme = lightColorScheme(
        primary = Purple40,
        secondary = PurpleGrey40,
        tertiary = Pink40
    )

    private val darkScheme = darkColorScheme(
        primary = Purple80,
        secondary = PurpleGrey80,
        tertiary = Pink80
    )

    @Test
    fun `light scheme keeps symbols and grid readable on surface`() {
        assertContrast("primary (X) на surface", lightScheme.primary, lightScheme.surface, 4.5)
        assertContrast("tertiary (O) на surface", lightScheme.tertiary, lightScheme.surface, 4.5)
        assertContrast("outline (сетка) на surface", lightScheme.outline, lightScheme.surface, 3.0)
    }

    @Test
    fun `dark scheme keeps symbols and grid readable on surface`() {
        assertContrast("primary (X) на surface", darkScheme.primary, darkScheme.surface, 4.5)
        assertContrast("tertiary (O) на surface", darkScheme.tertiary, darkScheme.surface, 4.5)
        assertContrast("outline (сетка) на surface", darkScheme.outline, darkScheme.surface, 3.0)
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, min: Double) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            ratio >= min,
            "$label: контраст ${"%.2f".format(ratio)}:1 ниже порога $min:1"
        )
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
