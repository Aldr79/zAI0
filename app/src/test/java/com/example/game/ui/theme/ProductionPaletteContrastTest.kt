package com.example.game.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

/**
 * Контракт production-палитры `FEAT-04` (`docs/UI_UX_SPEC.md` §2, §2.3).
 *
 * В отличие от [ThemeContrastTest] (он собирает схему из трёх констант и меряет
 * дефолтный `surface`), этот тест берёт **фактические схемы приложения** из
 * `Theme.kt` со всеми ролями и проверяет пары, которые видит игрок:
 * `outline` на `background`, `onSurfaceVariant` на `surfaceVariant`, контейнеры
 * баннеров победы и золотой чип, а не только X/O на `surface`.
 *
 * `Theme.kt` держит схемы `private`, поэтому они читаются рефлексией по именам
 * `LightColorScheme` / `DarkColorScheme` — это единственный способ проверить реальный
 * маппинг ролей, не расширяя production API. Переименование поля уронит тест на
 * инициализации: это сигнал обновить тест, а не повод менять тему.
 */
class ProductionPaletteContrastTest {

    private val light: ColorScheme = productionScheme("LightColorScheme")
    private val dark: ColorScheme = productionScheme("DarkColorScheme")

    @Test
    fun `surface is not overridden in either scheme`() {
        // Ключевой инвариант §11.2.3: `surface` остаётся дефолтом Material 3, иначе
        // вся таблица контраста меряет не тот фон. Фактические значения — #FEF7FF
        // (светлая, M3 1.3.0) и #1C1B1F (тёмная); спека называет светлую #FFFBFE,
        // расхождение зафиксировано в `docs/qa/PROTOCOL_ui_ux.md`.
        assertEquals(
            lightColorScheme().surface,
            light.surface,
            "светлая схема переопределяет surface — контраст §2.3 считается на другом фоне"
        )
        assertEquals(
            darkColorScheme().surface,
            dark.surface,
            "тёмная схема переопределяет surface — контраст §2.3 считается на другом фоне"
        )
    }

    @Test
    fun `light scheme matches spec tokens`() = assertTokens(light, "светлая", LIGHT_TOKENS)

    @Test
    fun `dark scheme matches spec tokens`() = assertTokens(dark, "тёмная", DARK_TOKENS)

    @Test
    fun `light scheme meets contrast thresholds from spec`() = assertContrast(light, "светлая")

    @Test
    fun `dark scheme meets contrast thresholds from spec`() = assertContrast(dark, "тёмная")

    // --- Роли палитры (§2.1 / §2.2) -----------------------------------------

    private data class Token(val role: String, val expected: Color)

    private fun assertTokens(scheme: ColorScheme, theme: String, tokens: List<Token>) {
        val drifted = tokens.mapNotNull { token ->
            val actual = roleValue(scheme, token.role)
            if (actual == token.expected) null
            else "$theme.$token.role = $actual, спека §2 ждёт ${token.expected}"
        }
        assertTrue(drifted.isEmpty(), "палитра разошлась со спекой:\n" + drifted.joinToString("\n"))
    }

    /** Роль схемы по имени из §2 — одна точка на строку таблицы спеки. */
    private fun roleValue(scheme: ColorScheme, role: String): Color = when (role) {
        "background" -> scheme.background
        "onBackground" -> scheme.onBackground
        "onSurface" -> scheme.onSurface
        "surfaceVariant" -> scheme.surfaceVariant
        "onSurfaceVariant" -> scheme.onSurfaceVariant
        "outline" -> scheme.outline
        "outlineVariant" -> scheme.outlineVariant
        "primary" -> scheme.primary
        "onPrimary" -> scheme.onPrimary
        "primaryContainer" -> scheme.primaryContainer
        "onPrimaryContainer" -> scheme.onPrimaryContainer
        "secondary" -> scheme.secondary
        "onSecondary" -> scheme.onSecondary
        "secondaryContainer" -> scheme.secondaryContainer
        "onSecondaryContainer" -> scheme.onSecondaryContainer
        "tertiary" -> scheme.tertiary
        "onTertiary" -> scheme.onTertiary
        "tertiaryContainer" -> scheme.tertiaryContainer
        "onTertiaryContainer" -> scheme.onTertiaryContainer
        "error" -> scheme.error
        "errorContainer" -> scheme.errorContainer
        "onErrorContainer" -> scheme.onErrorContainer
        else -> error("роль $role не описана в тесте")
    }

    // --- Контраст (§2.3) -----------------------------------------------------

    private data class ContrastCheck(
        val label: String,
        val foreground: Color,
        val background: Color,
        val min: Double
    )

    private fun assertContrast(scheme: ColorScheme, theme: String) {
        val checks = listOf(
            // Текст и графика на карточках/экране.
            ContrastCheck("primary (X) на surface", scheme.primary, scheme.surface, 4.5),
            ContrastCheck("tertiary (O) на surface", scheme.tertiary, scheme.surface, 4.5),
            ContrastCheck("secondary (золото) на surface", scheme.secondary, scheme.surface, 4.5),
            ContrastCheck("outline (сетка) на surface", scheme.outline, scheme.surface, 3.0),
            ContrastCheck("outline на background (обводка карточки)", scheme.outline, scheme.background, 3.0),
            ContrastCheck("onSurface на surface", scheme.onSurface, scheme.surface, 4.5),
            ContrastCheck("onSurfaceVariant на surface", scheme.onSurfaceVariant, scheme.surface, 4.5),
            ContrastCheck(
                "onSurfaceVariant на surfaceVariant (баннер «Ничья!»)",
                scheme.onSurfaceVariant,
                scheme.surfaceVariant,
                4.5
            ),
            ContrastCheck("onSurface на background", scheme.onSurface, scheme.background, 4.5),
            // CTA и его подпись.
            ContrastCheck("onPrimary на primary (CTA)", scheme.onPrimary, scheme.primary, 4.5),
            // Баннер «Победил X!» и выбранный чип-победитель.
            ContrastCheck("onPrimaryContainer на primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5),
            // Баннер «Победил O!».
            ContrastCheck("onTertiaryContainer на tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, 4.5),
            // Золотой чип настройки: заливка + текст и сама рамка.
            ContrastCheck("onSecondary на secondary (рамка чипа)", scheme.onSecondary, scheme.secondary, 4.5),
            ContrastCheck(
                "onSecondaryContainer на secondaryContainer (чип)",
                scheme.onSecondaryContainer,
                scheme.secondaryContainer,
                4.5
            ),
            ContrastCheck("onTertiary на tertiary", scheme.onTertiary, scheme.tertiary, 4.5),
            // Резерв (в игре ошибочных состояний нет, значения из §2).
            ContrastCheck("error на surface", scheme.error, scheme.surface, 4.5),
            ContrastCheck("onErrorContainer на errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
        )

        val failures = checks.mapNotNull { check ->
            val ratio = contrastRatio(check.foreground, check.background)
            if (ratio >= check.min) null
            else "$theme: ${check.label} = ${"%.2f".format(ratio)}:1 < ${check.min}:1"
        }
        assertTrue(failures.isEmpty(), "пороги WCAG §2.3 нарушены:\n" + failures.joinToString("\n"))
    }

    // --- Утилиты -------------------------------------------------------------

    private fun productionScheme(fieldName: String): ColorScheme {
        val field = Class.forName("com.example.game.ui.theme.ThemeKt").getDeclaredField(fieldName)
        field.isAccessible = true
        return field.get(null) as ColorScheme
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private companion object {
        val LIGHT_TOKENS = listOf(
            Token("background", Color(0xFFF4EEE6)),
            Token("onBackground", Color(0xFF1C1917)),
            Token("onSurface", Color(0xFF1C1917)),
            Token("surfaceVariant", Color(0xFFF0E9E0)),
            Token("onSurfaceVariant", Color(0xFF5A544D)),
            Token("outline", Color(0xFF7A736B)),
            Token("outlineVariant", Color(0xFFD8D0C6)),
            Token("primary", Color(0xFF6D28D9)),
            Token("onPrimary", Color(0xFFFFFFFF)),
            Token("primaryContainer", Color(0xFFEDE9FE)),
            Token("onPrimaryContainer", Color(0xFF4C1D95)),
            Token("secondary", Color(0xFFA16207)),
            Token("onSecondary", Color(0xFFFFFFFF)),
            Token("secondaryContainer", Color(0xFFFEF3C7)),
            Token("onSecondaryContainer", Color(0xFF78350F)),
            Token("tertiary", Color(0xFFBE123C)),
            Token("onTertiary", Color(0xFFFFFFFF)),
            Token("tertiaryContainer", Color(0xFFFFE4E6)),
            Token("onTertiaryContainer", Color(0xFF881337)),
            Token("error", Color(0xFFB3261E)),
            Token("errorContainer", Color(0xFFF9DEDC)),
            Token("onErrorContainer", Color(0xFF410E0B))
        )

        val DARK_TOKENS = listOf(
            Token("background", Color(0xFF121110)),
            Token("onBackground", Color(0xFFF5F2EE)),
            // Спека §2.2 называет #F1EDE9, production-схема использует тот же #F5F2EE,
            // что и `onBackground` (контраст на `surface` 14.94:1). Расхождение — Minor,
            // зафиксировано в `docs/qa/PROTOCOL_ui_ux.md`; тест привязан к факту, чтобы
            // палитра не менялась молча.
            Token("onSurface", Color(0xFFF5F2EE)),
            Token("surfaceVariant", Color(0xFF2B2724)),
            Token("onSurfaceVariant", Color(0xFFCBC5BD)),
            Token("outline", Color(0xFF918A82)),
            Token("outlineVariant", Color(0xFF494440)),
            Token("primary", Color(0xFFC4B5FD)),
            Token("onPrimary", Color(0xFF2E1065)),
            Token("primaryContainer", Color(0xFF4C1D95)),
            Token("onPrimaryContainer", Color(0xFFEDE9FE)),
            Token("secondary", Color(0xFFFCD34D)),
            Token("onSecondary", Color(0xFF422006)),
            Token("secondaryContainer", Color(0xFF78350F)),
            Token("onSecondaryContainer", Color(0xFFFEF3C7)),
            Token("tertiary", Color(0xFFFDA4AF)),
            Token("onTertiary", Color(0xFF4C0519)),
            Token("tertiaryContainer", Color(0xFF881337)),
            Token("onTertiaryContainer", Color(0xFFFFE4E6)),
            Token("error", Color(0xFFF2B8B5)),
            Token("errorContainer", Color(0xFF8C1D18)),
            Token("onErrorContainer", Color(0xFFF9DEDC))
        )
    }
}
