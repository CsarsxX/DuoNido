package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralContainer,
    onPrimaryContainer = OnCoralContainer,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline
)

private val DarkColors = darkColorScheme(
    primary = CoralDark,
    onPrimary = Color(0xFF3E0011),
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = OnCoralContainerDark,
    secondary = MintDark,
    onSecondary = Color(0xFF003731),
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = OnMintContainerDark,
    tertiary = AmberDark,
    onTertiary = Color(0xFF3A2800),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline
)

@Immutable
data class DuoExtendedColors(
    val lavender: Color,
    val facetTintA: Color,
    val facetTintB: Color,
    val facetTintC: Color,
    val pixelBorder: Color,
    val isDark: Boolean
)

val LocalDuoColors = staticCompositionLocalOf {
    DuoExtendedColors(
        lavender = LavenderAccent,
        facetTintA = Color(0x22FF5D73),
        facetTintB = Color(0x222EC4B6),
        facetTintC = Color(0x22FFB703),
        pixelBorder = LightOutline,
        isDark = false
    )
}

val DuoShapes = Shapes(
    small = CutCornerShape(8.dp),
    medium = RoundedCornerShape(18.dp),
    large = CutCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun DuoNidoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColors else LightColors
    val extendedColors = if (isDark) {
        DuoExtendedColors(
            lavender = LavenderDark,
            facetTintA = Color(0x28FF7A8D),
            facetTintB = Color(0x2448E5D4),
            facetTintC = Color(0x24FFD166),
            pixelBorder = DarkOutline,
            isDark = true
        )
    } else {
        DuoExtendedColors(
            lavender = LavenderAccent,
            facetTintA = Color(0x20FF5D73),
            facetTintB = Color(0x201CB5A8),
            facetTintC = Color(0x22F59E0B),
            pixelBorder = LightOutline,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalDuoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DuoNidoTypography,
            shapes = DuoShapes,
            content = content
        )
    }
}
