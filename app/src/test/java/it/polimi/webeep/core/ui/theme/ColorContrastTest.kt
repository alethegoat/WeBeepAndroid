package it.polimi.webeep.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import it.polimi.webeep.feature.dashboard.presentation.components.FAVOURITE_SCRIM_ALPHA
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps a colour that cannot be read out of the brand themes (WCAG 2.1 contrast ratios). */
class ColorContrastTest {

    @Test
    fun `the contrast function matches known pairs`() {
        assertEquals(21.0, contrast(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrast(Color.White, Color.White), 0.01)
        assertEquals(4.54, contrast(Color(0xFF767676), Color.White), 0.01)
    }

    @Test
    fun `the light theme is readable`() = assertReadable(standardPairs(LightColorScheme, LightWeBeepColors))

    @Test
    fun `the dark theme is readable`() = assertReadable(standardPairs(DarkColorScheme, DarkWeBeepColors))

    @Test
    fun `the light high contrast theme is readable`() = assertReadable(
        standardPairs(LightHighContrastColorScheme, LightHighContrastWeBeepColors) + highContrastPairs(LightHighContrastColorScheme)
    )

    @Test
    fun `the dark high contrast theme is readable`() = assertReadable(
        standardPairs(DarkHighContrastColorScheme, weBeepColors(darkTheme = true, highContrast = true)) +
            highContrastPairs(DarkHighContrastColorScheme)
    )

    private class Pairing(val name: String, val foreground: Color, val background: Color, val minimum: Double)

    private fun assertReadable(pairs: List<Pairing>) {
        val failures = pairs.mapNotNull { pair ->
            val ratio = contrast(pair.foreground, pair.background)
            if (ratio >= pair.minimum) null else "${pair.name}: %.2f, needs %.1f".format(ratio, pair.minimum)
        }
        assertTrue(failures.joinToString(separator = "\n", prefix = "Unreadable colours:\n"), failures.isEmpty())
    }

    private fun surfaces(scheme: ColorScheme) = listOf(
        "background" to scheme.background,
        "surface" to scheme.surface,
        "surfaceContainerLowest" to scheme.surfaceContainerLowest,
        "surfaceContainerLow" to scheme.surfaceContainerLow,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh,
        "surfaceContainerHighest" to scheme.surfaceContainerHighest
    )

    private fun on(surfaces: List<Pair<String, Color>>, foregrounds: List<Pair<String, Color>>, minimum: Double): List<Pairing> =
        foregrounds.flatMap { (name, color) ->
            surfaces.map { (surfaceName, surface) -> Pairing("$name on $surfaceName", color, surface, minimum) }
        }

    private fun textColors(scheme: ColorScheme) = listOf(
        "onSurface" to scheme.onSurface,
        "onSurfaceVariant" to scheme.onSurfaceVariant,
        "primary" to scheme.primary,
        "secondary" to scheme.secondary,
        "tertiary" to scheme.tertiary,
        "error" to scheme.error
    )

    private fun standardPairs(scheme: ColorScheme, colors: WeBeepColors): List<Pairing> {
        val status = listOf("success" to colors.success, "warning" to colors.warning)
        return containerPairs(scheme, colors) +
            on(surfaces(scheme), textColors(scheme) + status, TEXT) +
            on(surfaces(scheme), listOf("outline" to scheme.outline), GRAPHICS) +
            Pairing("secondary on its progress track", scheme.secondary, scheme.surfaceContainerHighest, GRAPHICS) +
            iconPairs(scheme, colors) +
            gradientPairs(scheme) +
            coverPairs(colors) +
            Pairing("favouriteOnMedia on the worst photo", colors.favouriteOnMedia, worstPhoto, GRAPHICS) +
            Pairing("onMedia star outline on the worst photo", colors.onMedia, worstPhoto, GRAPHICS)
    }

    private fun containerPairs(scheme: ColorScheme, colors: WeBeepColors) = listOf(
        Triple("onPrimary", scheme.onPrimary, scheme.primary),
        Triple("onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
        Triple("onSecondary", scheme.onSecondary, scheme.secondary),
        Triple("onSecondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer),
        Triple("onTertiary", scheme.onTertiary, scheme.tertiary),
        Triple("onTertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer),
        Triple("onError", scheme.onError, scheme.error),
        Triple("onErrorContainer", scheme.onErrorContainer, scheme.errorContainer),
        Triple("onBackground", scheme.onBackground, scheme.background),
        Triple("onSurface", scheme.onSurface, scheme.surface),
        Triple("onSurfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant),
        Triple("onSuccess", colors.onSuccess, colors.success),
        Triple("onSuccessContainer", colors.onSuccessContainer, colors.successContainer),
        Triple("onWarning", colors.onWarning, colors.warning),
        Triple("inverseOnSurface", scheme.inverseOnSurface, scheme.inverseSurface),
        Triple("inversePrimary on inverseSurface", scheme.inversePrimary, scheme.inverseSurface),
        Triple("error on errorContainer", scheme.error, scheme.errorContainer)
    ).map { (name, foreground, background) -> Pairing(name, foreground, background, TEXT) }

    /** File icons sit on rows and cards, also inside a tile tinted with their own colour (FileTypeIcon). */
    private fun iconPairs(scheme: ColorScheme, colors: WeBeepColors): List<Pairing> {
        val rowSurfaces = surfaces(scheme).take(ROW_SURFACES)
        val files = listOf(
            "filePdf" to colors.filePdf,
            "fileWord" to colors.fileWord,
            "fileExcel" to colors.fileExcel,
            "filePowerPoint" to colors.filePowerPoint,
            "fileZip" to colors.fileZip,
            "fileFolder" to colors.fileFolder,
            "fileLink" to colors.fileLink,
            "fileMedia" to colors.fileMedia,
            "fileCode" to colors.fileCode,
            "fileGeneric" to colors.fileGeneric
        )
        val tiles = files.flatMap { (name, color) ->
            rowSurfaces.map { (surfaceName, surface) ->
                Pairing("$name on its tile over $surfaceName", color, color.copy(alpha = 0.14f).compositeOver(surface), GRAPHICS)
            }
        }
        return on(rowSurfaces, files + ("favourite" to colors.favourite), GRAPHICS) + tiles
    }

    /** Initials on a course cover: over the gradient and over its pattern, at the strongest the cover draws it. */
    private fun coverPairs(colors: WeBeepColors): List<Pairing> {
        assertEquals(CourseArtFamily.entries.size, colors.courseCovers.size)
        return colors.courseCovers.zip(CourseArtFamily.entries).flatMap { (cover, family) ->
            val gradient = listOf("start" to cover.start, "middle" to lerpSrgb(cover.start, cover.end, 0.5f), "end" to cover.end)
            val patterned = gradient.map { (name, color) ->
                "pattern over $name" to cover.pattern.copy(alpha = COURSE_PATTERN_MAX_ALPHA).compositeOver(color)
            }
            (gradient + patterned).map { (name, color) -> Pairing("$family cover text on $name", cover.content, color, TEXT) }
        }
    }

    /** The login button paints its label over a gradient, interpolated in sRGB. */
    private fun gradientPairs(scheme: ColorScheme) = (0..GRADIENT_STEPS).map { step ->
        val fraction = step / GRADIENT_STEPS.toFloat()
        val color = lerpSrgb(scheme.primary, scheme.secondary, fraction)
        Pairing("onPrimary on the gradient at $step/$GRADIENT_STEPS", scheme.onPrimary, color, TEXT)
    }

    /** Gradients are interpolated in sRGB, unlike Compose's `lerp`. */
    private fun lerpSrgb(from: Color, to: Color, fraction: Float) = Color(
        red = from.red + (to.red - from.red) * fraction,
        green = from.green + (to.green - from.green) * fraction,
        blue = from.blue + (to.blue - from.blue) * fraction
    )

    private fun highContrastPairs(scheme: ColorScheme) = on(surfaces(scheme), textColors(scheme), HIGH_CONTRAST_TEXT) +
        on(surfaces(scheme), listOf("outline" to scheme.outline), TEXT)

    private fun contrast(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double = if (channel <= 0.04045f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    private companion object {
        const val TEXT = 4.5
        const val GRAPHICS = 3.0
        const val HIGH_CONTRAST_TEXT = 7.0

        /** background, surface and the three lowest containers. */
        const val ROW_SURFACES = 5
        const val GRADIENT_STEPS = 10

        /** The scrim behind the star over a fully white cover. */
        val worstPhoto = Color.Black.copy(alpha = FAVOURITE_SCRIM_ALPHA).compositeOver(Color.White)
    }
}
