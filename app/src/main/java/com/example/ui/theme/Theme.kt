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

private val LightColorScheme = lightColorScheme(
    primary = ElectricCobalt,
    onPrimary = CobaltOnPrimary,
    primaryContainer = SoftSkyContainer,
    onPrimaryContainer = DeepCobaltInk,
    secondary = CoralSpark,
    onSecondary = CoralOnSecondary,
    secondaryContainer = CoralWashContainer,
    onSecondaryContainer = DeepCoralInk,
    tertiary = EmeraldMint,
    onTertiary = CobaltOnPrimary,
    tertiaryContainer = MintWashContainer,
    onTertiaryContainer = DeepMintInk,
    background = StudioBackground,
    onBackground = StudioInk,
    surface = StudioSurface,
    onSurface = StudioInk,
    surfaceVariant = StudioContainer,
    onSurfaceVariant = StudioMuted,
    surfaceContainerLowest = Color(0x73FFFFFF),
    surfaceContainerLow = Color(0x88FFFFFF),
    surfaceContainer = StudioContainer,
    surfaceContainerHigh = StudioContainerHigh,
    surfaceContainerHighest = Color(0xD6FFFFFF),
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = StudioError,
    onError = CobaltOnPrimary,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioErrorInk,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkCobalt,
    onPrimary = DarkCobaltOn,
    primaryContainer = DarkCobaltContainer,
    onPrimaryContainer = DarkCobaltOnContainer,
    secondary = DarkCoral,
    onSecondary = DarkCoralOn,
    secondaryContainer = DarkCoralContainer,
    onSecondaryContainer = DarkCoralOnContainer,
    tertiary = DarkMint,
    onTertiary = DeepMintInk,
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = DarkMintOnContainer,
    background = MidnightBg,
    onBackground = MidnightInk,
    surface = MidnightSurface,
    onSurface = MidnightInk,
    surfaceVariant = MidnightContainer,
    onSurfaceVariant = MidnightMuted,
    surfaceContainerLowest = Color(0x14FFFFFF),
    surfaceContainerLow = Color(0x1CFFFFFF),
    surfaceContainer = MidnightContainer,
    surfaceContainerHigh = MidnightContainerHigh,
    surfaceContainerHighest = Color(0x52FFFFFF),
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = ColorTokens.DarkError,
    onError = ColorTokens.DarkOnError,
    errorContainer = Color(0x4DDC2626),
    onErrorContainer = Color(0xFFFEE2E2),
)

private object ColorTokens {
    val DarkError = Color(0xFFFCA5A5)
    val DarkOnError = Color(0xFF450A0A)
}

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val cardTopTint: Color,
    val cardBottomTint: Color,
    val elevatedBarTint: Color,
    val elevatedBarBottomTint: Color,
    val pillTint: Color,
    val modalTint: Color,
    val specularBorderTop: Color,
    val specularBorderMid: Color,
    val specularBorderBottom: Color,
    val innerGlowTop: Color,
    val subtleDivider: Color,
    val activeNavPill: Color,
    val activeNavBorder: Color,
    val chipUnselectedTint: Color,
    val chipBorder: Color,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbAccent: Color,
    val orbHighlight: Color,
    val orbAlpha: Float,
    val scrimTint: Color,
)

private val LightGlassTokens = GlassTokens(
    isDark = false,
    cardTopTint = Color(0x96FFFFFF),
    cardBottomTint = Color(0x57FFFFFF),
    elevatedBarTint = Color(0x88FFFFFF),
    elevatedBarBottomTint = Color(0x5CFFFFFF),
    pillTint = Color(0x7AFFFFFF),
    modalTint = Color(0xDDFFFFFF),
    specularBorderTop = Color(0xE6FFFFFF),
    specularBorderMid = Color(0x66FFFFFF),
    specularBorderBottom = Color(0x38A8C0EE),
    innerGlowTop = Color(0x66FFFFFF),
    subtleDivider = Color(0x330F172A),
    activeNavPill = Color(0x99DDE8FF),
    activeNavBorder = Color(0xB3FFFFFF),
    chipUnselectedTint = Color(0x6EFFFFFF),
    chipBorder = Color(0xA6FFFFFF),
    bgTop = LightBgTop,
    bgMid = LightBgMid,
    bgBottom = LightBgBottom,
    orbPrimary = LightOrbCobalt,
    orbSecondary = LightOrbCyan,
    orbAccent = LightOrbCoral,
    orbHighlight = LightOrbViolet,
    orbAlpha = 0.42f,
    scrimTint = Color(0x660B1221),
)

private val DarkGlassTokens = GlassTokens(
    isDark = true,
    cardTopTint = Color(0x2EFFFFFF),
    cardBottomTint = Color(0x14FFFFFF),
    elevatedBarTint = Color(0x30162038),
    elevatedBarBottomTint = Color(0x1E0B1221),
    pillTint = Color(0x29FFFFFF),
    modalTint = Color(0xDF10182B),
    specularBorderTop = Color(0x78FFFFFF),
    specularBorderMid = Color(0x29FFFFFF),
    specularBorderBottom = Color(0x337FA6FF),
    innerGlowTop = Color(0x26FFFFFF),
    subtleDivider = Color(0x26FFFFFF),
    activeNavPill = Color(0x523B6BF8),
    activeNavBorder = Color(0x66B4CBFF),
    chipUnselectedTint = Color(0x1FFFFFFF),
    chipBorder = Color(0x40FFFFFF),
    bgTop = DarkBgTop,
    bgMid = DarkBgMid,
    bgBottom = DarkBgBottom,
    orbPrimary = DarkOrbCobalt,
    orbSecondary = DarkOrbCyan,
    orbAccent = DarkOrbCoral,
    orbHighlight = DarkOrbViolet,
    orbAlpha = 0.50f,
    scrimTint = Color(0x88000000),
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }

val CapraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun CapraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val glassTokens = if (darkTheme) DarkGlassTokens else LightGlassTokens

    CompositionLocalProvider(LocalGlassTokens provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CapraTypography,
            shapes = CapraShapes,
            content = content,
        )
    }
}
