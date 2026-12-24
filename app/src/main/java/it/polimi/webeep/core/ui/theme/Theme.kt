package it.polimi.webeep.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.rememberHighContrast
import it.polimi.webeep.core.ui.util.rememberReduceMotion

internal val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
    surfaceTint = PrimaryLight,
    surfaceBright = SurfaceBrightLight,
    surfaceDim = SurfaceDimLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    scrim = ScrimLight
)

internal val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = PrimaryLight,
    surfaceTint = PrimaryDark,
    surfaceBright = SurfaceBrightDark,
    surfaceDim = SurfaceDimDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    scrim = ScrimDark
)

internal val LightHighContrastColorScheme = LightColorScheme.copy(
    primary = PrimaryLightHighContrast,
    secondary = SecondaryLightHighContrast,
    tertiary = TertiaryLightHighContrast,
    error = ErrorLightHighContrast,
    onSurfaceVariant = OnSurfaceVariantLightHighContrast,
    outline = OutlineLightHighContrast,
    outlineVariant = OutlineVariantLightHighContrast,
    surfaceTint = PrimaryLightHighContrast
)

internal val DarkHighContrastColorScheme = DarkColorScheme.copy(
    primary = PrimaryDarkHighContrast,
    secondary = SecondaryDarkHighContrast,
    tertiary = TertiaryDarkHighContrast,
    error = ErrorDarkHighContrast,
    onSurfaceVariant = OnSurfaceVariantDarkHighContrast,
    outline = OutlineDarkHighContrast,
    outlineVariant = OutlineVariantDarkHighContrast,
    surfaceTint = PrimaryDarkHighContrast,
    inversePrimary = PrimaryLightHighContrast
)

/** The brand scheme used when dynamic color is off or unavailable. */
internal fun brandColorScheme(darkTheme: Boolean, highContrast: Boolean): ColorScheme = when {
    darkTheme -> if (highContrast) DarkHighContrastColorScheme else DarkColorScheme
    highContrast -> LightHighContrastColorScheme
    else -> LightColorScheme
}

// Single corner scale; screens use MaterialTheme.shapes.* instead of ad-hoc radii.
private val WeBeepShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Dynamic color applies on Android 12+ only; older versions use the brand palette.
 * [WeBeepColors] follow light/dark and contrast regardless of dynamic color, while a dynamic
 * scheme is left alone: the system already adapts it to the contrast setting.
 */
@Composable
fun WeBeepTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    highContrast: Boolean = rememberHighContrast(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        brandColorScheme(darkTheme, highContrast)
    }

    val colors = weBeepColors(darkTheme, highContrast)

    val reduceMotion = rememberReduceMotion()
    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalWeBeepColors provides colors
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            // The expressive scheme overshoots; the app moves without bounces, like WeBeepMotion.
            motionScheme = MotionScheme.standard(),
            typography = WeBeepTypography,
            shapes = WeBeepShapes,
            content = content
        )
    }
}

/** Accessors for theme values outside [MaterialTheme], e.g. `WeBeepTheme.colors.success`. */
object WeBeepTheme {
    val colors: WeBeepColors
        @Composable
        @ReadOnlyComposable
        get() = LocalWeBeepColors.current
}
