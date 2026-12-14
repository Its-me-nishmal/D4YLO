package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ThemeMode

@Immutable
data class D4yloExtendedColors(
    val glassBorder: Color,
    val elevatedCard: Color,
    val mutedText: Color,
    val capsuleSurface: Color,
    val capsuleBorder: Color,
    val capsuleTextPrimary: Color,
    val capsuleTextSecondary: Color,
    val successAccent: Color,
    val warningAccent: Color,
    val isDark: Boolean
)

val LocalD4yloColors = staticCompositionLocalOf {
    D4yloExtendedColors(
        glassBorder = ObsidianBorder,
        elevatedCard = ObsidianSurfaceHigh,
        mutedText = ObsidianTextMuted,
        capsuleSurface = CapsuleSurface,
        capsuleBorder = CapsuleBorder,
        capsuleTextPrimary = CapsuleTextPrimary,
        capsuleTextSecondary = CapsuleTextSecondary,
        successAccent = AuroraMint,
        warningAccent = SolarAmber,
        isDark = true
    )
}

private val D4yloDarkColorScheme = darkColorScheme(
    primary = AuroraMint,
    onPrimary = OnAuroraMint,
    primaryContainer = AuroraMintContainer,
    onPrimaryContainer = AuroraMint,
    secondary = OrbitalViolet,
    onSecondary = OnOrbitalViolet,
    secondaryContainer = OrbitalVioletContainer,
    onSecondaryContainer = Color(0xFFDCD6FF),
    tertiary = SolarAmber,
    onTertiary = OnSolarAmber,
    tertiaryContainer = SolarAmberContainer,
    onTertiaryContainer = SolarAmber,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    surfaceContainerHighest = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1D283E),
    error = CoralError,
    onError = Color(0xFF28060C),
    errorContainer = CoralErrorContainer,
    onErrorContainer = CoralError
)

private val D4yloLightColorScheme = lightColorScheme(
    primary = DeepMint,
    onPrimary = OnDeepMint,
    primaryContainer = DeepMintContainer,
    onPrimaryContainer = Color(0xFF003B2F),
    secondary = DeepViolet,
    onSecondary = Color.White,
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = Color(0xFF24177A),
    tertiary = DeepAmber,
    onTertiary = Color.White,
    tertiaryContainer = DeepAmberContainer,
    onTertiaryContainer = Color(0xFF472800),
    background = FrostBackground,
    onBackground = FrostTextPrimary,
    surface = FrostSurface,
    onSurface = FrostTextPrimary,
    surfaceVariant = FrostSurfaceVariant,
    onSurfaceVariant = FrostTextSecondary,
    surfaceContainer = FrostSurface,
    surfaceContainerHigh = FrostSurfaceVariant,
    surfaceContainerHighest = FrostSurfaceHigh,
    outline = FrostBorder,
    outlineVariant = Color(0xFFDCE3F0),
    error = Color(0xFFD63B4D),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E5),
    onErrorContainer = Color(0xFF690E1B)
)

val D4yloShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun D4yloTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) D4yloDarkColorScheme else D4yloLightColorScheme
    val extendedColors = if (useDark) {
        D4yloExtendedColors(
            glassBorder = ObsidianBorder,
            elevatedCard = ObsidianSurfaceHigh,
            mutedText = ObsidianTextMuted,
            capsuleSurface = CapsuleSurface,
            capsuleBorder = CapsuleBorder,
            capsuleTextPrimary = CapsuleTextPrimary,
            capsuleTextSecondary = CapsuleTextSecondary,
            successAccent = AuroraMint,
            warningAccent = SolarAmber,
            isDark = true
        )
    } else {
        D4yloExtendedColors(
            glassBorder = FrostBorder,
            elevatedCard = FrostSurfaceVariant,
            mutedText = FrostTextMuted,
            capsuleSurface = CapsuleSurface,
            capsuleBorder = CapsuleBorder,
            capsuleTextPrimary = CapsuleTextPrimary,
            capsuleTextSecondary = CapsuleTextSecondary,
            successAccent = DeepMint,
            warningAccent = DeepAmber,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalD4yloColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = D4yloTypography,
            shapes = D4yloShapes,
            content = content
        )
    }
}
