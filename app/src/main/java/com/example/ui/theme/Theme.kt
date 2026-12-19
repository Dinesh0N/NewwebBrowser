package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AccentTheme

private val OxideM3LightScheme = lightColorScheme(
    primary = M3PrimaryLight,
    onPrimary = M3OnPrimaryLight,
    primaryContainer = M3PrimaryContainerLight,
    onPrimaryContainer = M3OnPrimaryContainerLight,
    secondary = M3SecondaryLight,
    onSecondary = M3OnSecondaryLight,
    secondaryContainer = M3SecondaryContainerLight,
    onSecondaryContainer = M3OnSecondaryContainerLight,
    tertiary = M3TertiaryLight,
    onTertiary = M3OnTertiaryLight,
    tertiaryContainer = M3TertiaryContainerLight,
    onTertiaryContainer = M3OnTertiaryContainerLight,
    background = M3BackgroundLight,
    onBackground = M3OnBackgroundLight,
    surface = M3SurfaceLight,
    onSurface = M3OnSurfaceLight,
    surfaceVariant = M3SurfaceVariantLight,
    onSurfaceVariant = M3OnSurfaceVariantLight,
    surfaceContainerLowest = M3SurfaceContainerLowestLight,
    surfaceContainerLow = M3SurfaceContainerLowLight,
    surfaceContainer = M3SurfaceContainerLight,
    surfaceContainerHigh = M3SurfaceContainerHighLight,
    surfaceContainerHighest = M3SurfaceContainerHighestLight,
    outline = M3OutlineLight,
    outlineVariant = M3OutlineVariantLight,
    error = M3ErrorLight,
    onError = M3OnErrorLight,
    errorContainer = M3ErrorContainerLight,
    onErrorContainer = M3OnErrorContainerLight,
)

private val OxideM3DarkScheme = darkColorScheme(
    primary = M3PrimaryDark,
    onPrimary = M3OnPrimaryDark,
    primaryContainer = M3PrimaryContainerDark,
    onPrimaryContainer = M3OnPrimaryContainerDark,
    secondary = M3SecondaryDark,
    onSecondary = M3OnSecondaryDark,
    secondaryContainer = M3SecondaryContainerDark,
    onSecondaryContainer = M3OnSecondaryContainerDark,
    tertiary = M3TertiaryDark,
    onTertiary = M3OnTertiaryDark,
    tertiaryContainer = M3TertiaryContainerDark,
    onTertiaryContainer = M3OnTertiaryContainerDark,
    background = M3BackgroundDark,
    onBackground = M3OnBackgroundDark,
    surface = M3SurfaceDark,
    onSurface = M3OnSurfaceDark,
    surfaceVariant = M3SurfaceVariantDark,
    onSurfaceVariant = M3OnSurfaceVariantDark,
    surfaceContainerLowest = M3SurfaceContainerLowestDark,
    surfaceContainerLow = M3SurfaceContainerLowDark,
    surfaceContainer = M3SurfaceContainerDark,
    surfaceContainerHigh = M3SurfaceContainerHighDark,
    surfaceContainerHighest = M3SurfaceContainerHighestDark,
    outline = M3OutlineDark,
    outlineVariant = M3OutlineVariantDark,
    error = M3ErrorDark,
    onError = M3OnErrorDark,
    errorContainer = M3ErrorContainerDark,
    onErrorContainer = M3OnErrorContainerDark,
)

private val OxideM3PrivateScheme = darkColorScheme(
    primary = M3PrivatePrimary,
    onPrimary = M3OnPrivatePrimary,
    primaryContainer = M3PrivatePrimaryContainer,
    onPrimaryContainer = M3OnPrivatePrimaryContainer,
    secondary = M3PrivateSecondary,
    onSecondary = M3OnPrivateSecondary,
    secondaryContainer = M3PrivateSecondaryContainer,
    onSecondaryContainer = M3OnPrivateSecondaryContainer,
    tertiary = M3TertiaryDark,
    onTertiary = M3OnTertiaryDark,
    tertiaryContainer = M3TertiaryContainerDark,
    onTertiaryContainer = M3OnTertiaryContainerDark,
    background = M3PrivateBackground,
    onBackground = M3PrivateOnSurface,
    surface = M3PrivateSurface,
    onSurface = M3PrivateOnSurface,
    surfaceVariant = M3PrivateSurfaceHigh,
    onSurfaceVariant = M3PrivateOnSurfaceVariant,
    surfaceContainerLowest = M3PrivateSurfaceLowest,
    surfaceContainerLow = M3PrivateSurfaceLow,
    surfaceContainer = M3PrivateSurfaceContainer,
    surfaceContainerHigh = M3PrivateSurfaceHigh,
    surfaceContainerHighest = M3PrivateSurfaceHighest,
    outline = M3PrivateOutline,
    outlineVariant = M3PrivateOutlineVariant,
    error = M3ErrorDark,
    onError = M3OnErrorDark,
    errorContainer = M3ErrorContainerDark,
    onErrorContainer = M3OnErrorContainerDark,
)

val OxideShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun applyAccentLight(base: ColorScheme, accent: AccentTheme): ColorScheme = when (accent) {
    AccentTheme.DYNAMIC, AccentTheme.OCEAN -> base
    AccentTheme.COPPER -> base.copy(
        primary = Color(0xFF9C411C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBCE),
        onPrimaryContainer = Color(0xFF370E00),
        secondary = Color(0xFF77574B),
        secondaryContainer = Color(0xFFFFDBCE),
        onSecondaryContainer = Color(0xFF2C160C),
    )
    AccentTheme.EMERALD -> base.copy(
        primary = Color(0xFF0E6E46),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFA2F4C4),
        onPrimaryContainer = Color(0xFF002112),
        secondary = Color(0xFF4E6356),
        secondaryContainer = Color(0xFFD0E8D7),
        onSecondaryContainer = Color(0xFF0B1F15),
    )
    AccentTheme.AMETHYST -> base.copy(
        primary = Color(0xFF6750A4),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEADDFF),
        onPrimaryContainer = Color(0xFF21005D),
        secondary = Color(0xFF625B71),
        secondaryContainer = Color(0xFFE8DEF8),
        onSecondaryContainer = Color(0xFF1D192B),
    )
    AccentTheme.CRIMSON -> base.copy(
        primary = Color(0xFFBA1A3A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9DD),
        onPrimaryContainer = Color(0xFF40000F),
        secondary = Color(0xFF76565A),
        secondaryContainer = Color(0xFFFFD9DD),
        onSecondaryContainer = Color(0xFF2C1518),
    )
}

private fun applyAccentDark(base: ColorScheme, accent: AccentTheme): ColorScheme = when (accent) {
    AccentTheme.DYNAMIC, AccentTheme.OCEAN -> base
    AccentTheme.COPPER -> base.copy(
        primary = Color(0xFFFFB599),
        onPrimary = Color(0xFF5B1B00),
        primaryContainer = Color(0xFF7D2D0A),
        onPrimaryContainer = Color(0xFFFFDBCE),
        secondary = Color(0xFFE7BDB0),
        secondaryContainer = Color(0xFF5D4035),
        onSecondaryContainer = Color(0xFFFFDBCE),
    )
    AccentTheme.EMERALD -> base.copy(
        primary = Color(0xFF86D8A9),
        onPrimary = Color(0xFF003921),
        primaryContainer = Color(0xFF005232),
        onPrimaryContainer = Color(0xFFA2F4C4),
        secondary = Color(0xFFB5CCBC),
        secondaryContainer = Color(0xFF374B3F),
        onSecondaryContainer = Color(0xFFD0E8D7),
    )
    AccentTheme.AMETHYST -> base.copy(
        primary = Color(0xFFD0BCFF),
        onPrimary = Color(0xFF381E72),
        primaryContainer = Color(0xFF4F378B),
        onPrimaryContainer = Color(0xFFEADDFF),
        secondary = Color(0xFFCCC2DC),
        secondaryContainer = Color(0xFF4A4458),
        onSecondaryContainer = Color(0xFFE8DEF8),
    )
    AccentTheme.CRIMSON -> base.copy(
        primary = Color(0xFFFFB2BB),
        onPrimary = Color(0xFF67001D),
        primaryContainer = Color(0xFF92002C),
        onPrimaryContainer = Color(0xFFFFD9DD),
        secondary = Color(0xFFE5BDC1),
        secondaryContainer = Color(0xFF5C3F43),
        onSecondaryContainer = Color(0xFFFFD9DD),
    )
}

fun accentPreviewColor(accent: AccentTheme): Color = when (accent) {
    AccentTheme.DYNAMIC -> Color(0xFF0B57D0)
    AccentTheme.COPPER -> Color(0xFF9C411C)
    AccentTheme.OCEAN -> Color(0xFF00639B)
    AccentTheme.EMERALD -> Color(0xFF0E6E46)
    AccentTheme.AMETHYST -> Color(0xFF6750A4)
    AccentTheme.CRIMSON -> Color(0xFFBA1A3A)
}

@Composable
fun OxideTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: AccentTheme = AccentTheme.DYNAMIC,
    isPrivate: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        isPrivate -> OxideM3PrivateScheme
        accentTheme == AccentTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> applyAccentDark(OxideM3DarkScheme, accentTheme)
        else -> applyAccentLight(OxideM3LightScheme, accentTheme)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = OxideShapes,
        content = content,
    )
}
