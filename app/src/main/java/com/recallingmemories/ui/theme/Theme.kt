package com.recallingmemories.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color

fun paletteFor(theme: AppTheme): RecappPalette = when (theme) {
    AppTheme.FRESH -> PaperInkPalette
    AppTheme.WARM -> WarmPalette
    AppTheme.SAKURA -> SakuraPalette
    AppTheme.MINT -> MintPalette
    AppTheme.NIGHT -> NightPalette
    AppTheme.GLACIER -> GlacierPalette
    AppTheme.CHOCO -> ChocoPalette
    AppTheme.SUNSET -> SunsetPalette
    AppTheme.NIGHT_GOLD -> NightGoldPalette
}

private fun RecappPalette.toColorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = raised,
        onSurfaceVariant = inkMuted,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        // 关掉 M3 默认的 surfaceTint 着色，避免卡片/底栏被染成主题色。
        surfaceTint = surface,
        inverseSurface = ink,
        inverseOnSurface = background,
        inversePrimary = accent,
        surfaceDim = background,
        surfaceBright = surface,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        scrim = Color(0xFF000000)
    )
}

private fun getThemeScheme(theme: AppTheme) = paletteFor(theme).toColorScheme()

@Composable
fun RecappTheme(
    content: @Composable () -> Unit
) {
    // ThemeManager 已在 App.onCreate 初始化，这里只读取当前主题；不要在组合体里重复
    // init，否则每次重组都重读 prefs 并覆盖 StateFlow。
    val currentTheme by ThemeManager.currentTheme.collectAsState()
    val colorScheme = getThemeScheme(currentTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RecappShapes,
        content = content
    )
}