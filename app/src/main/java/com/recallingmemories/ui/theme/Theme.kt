package com.recallingmemories.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

private fun getThemeScheme(theme: AppTheme) = when (theme) {
    AppTheme.FRESH -> lightColorScheme(
        primary = FreshPrimary,
        onPrimary = FreshOnPrimary,
        primaryContainer = FreshPrimaryContainer,
        onPrimaryContainer = FreshPrimary,
        secondary = FreshSecondary,
        onSecondary = FreshOnPrimary,
        secondaryContainer = FreshSurfaceVariant,
        onSecondaryContainer = FreshOnSurface,
        tertiary = FreshTertiary,
        onTertiary = FreshOnPrimary,
        background = FreshBackground,
        onBackground = FreshOnBackground,
        surface = FreshSurface,
        onSurface = FreshOnSurface,
        surfaceVariant = FreshSurfaceVariant,
        onSurfaceVariant = FreshOnSurfaceVariant,
        outline = FreshOutline,
        error = FreshError,
        onError = FreshOnPrimary
    )
    AppTheme.WARM -> lightColorScheme(
        primary = WarmPrimary,
        onPrimary = WarmOnPrimary,
        primaryContainer = WarmPrimaryContainer,
        onPrimaryContainer = WarmPrimary,
        secondary = WarmSecondary,
        onSecondary = WarmOnPrimary,
        secondaryContainer = WarmSurfaceVariant,
        onSecondaryContainer = WarmOnSurface,
        tertiary = WarmTertiary,
        onTertiary = WarmOnPrimary,
        background = WarmBackground,
        onBackground = WarmOnBackground,
        surface = WarmSurface,
        onSurface = WarmOnSurface,
        surfaceVariant = WarmSurfaceVariant,
        onSurfaceVariant = WarmOnSurfaceVariant,
        outline = WarmOutline,
        error = WarmError,
        onError = WarmOnPrimary
    )
    AppTheme.SAKURA -> lightColorScheme(
        primary = SakuraPrimary,
        onPrimary = SakuraOnPrimary,
        primaryContainer = SakuraPrimaryContainer,
        onPrimaryContainer = SakuraPrimary,
        secondary = SakuraSecondary,
        onSecondary = SakuraOnPrimary,
        secondaryContainer = SakuraSurfaceVariant,
        onSecondaryContainer = SakuraOnSurface,
        tertiary = SakuraTertiary,
        onTertiary = SakuraOnPrimary,
        background = SakuraBackground,
        onBackground = SakuraOnBackground,
        surface = SakuraSurface,
        onSurface = SakuraOnSurface,
        surfaceVariant = SakuraSurfaceVariant,
        onSurfaceVariant = SakuraOnSurfaceVariant,
        outline = SakuraOutline,
        error = SakuraError,
        onError = SakuraOnPrimary
    )
    AppTheme.MINT -> lightColorScheme(
        primary = MintPrimary,
        onPrimary = MintOnPrimary,
        primaryContainer = MintPrimaryContainer,
        onPrimaryContainer = MintPrimary,
        secondary = MintSecondary,
        onSecondary = MintOnPrimary,
        secondaryContainer = MintSurfaceVariant,
        onSecondaryContainer = MintOnSurface,
        tertiary = MintTertiary,
        onTertiary = MintOnPrimary,
        background = MintBackground,
        onBackground = MintOnBackground,
        surface = MintSurface,
        onSurface = MintOnSurface,
        surfaceVariant = MintSurfaceVariant,
        onSurfaceVariant = MintOnSurfaceVariant,
        outline = MintOutline,
        error = MintError,
        onError = MintOnPrimary
    )
    AppTheme.NIGHT -> darkColorScheme(
        primary = NightPrimary,
        onPrimary = NightOnPrimary,
        primaryContainer = NightPrimaryContainer,
        onPrimaryContainer = NightPrimary,
        secondary = NightSecondary,
        onSecondary = NightOnPrimary,
        secondaryContainer = NightSurfaceVariant,
        onSecondaryContainer = NightOnSurface,
        tertiary = NightTertiary,
        onTertiary = NightOnPrimary,
        background = NightBackground,
        onBackground = NightOnBackground,
        surface = NightSurface,
        onSurface = NightOnSurface,
        surfaceVariant = NightSurfaceVariant,
        onSurfaceVariant = NightOnSurfaceVariant,
        outline = NightOutline,
        error = NightError,
        onError = NightOnPrimary
    )
    AppTheme.GLACIER -> lightColorScheme(
        primary = GlacierPrimary,
        onPrimary = GlacierOnPrimary,
        primaryContainer = GlacierPrimaryContainer,
        onPrimaryContainer = GlacierPrimary,
        secondary = GlacierSecondary,
        onSecondary = GlacierOnPrimary,
        secondaryContainer = GlacierSurfaceVariant,
        onSecondaryContainer = GlacierOnSurface,
        tertiary = GlacierTertiary,
        onTertiary = GlacierOnPrimary,
        background = GlacierBackground,
        onBackground = GlacierOnBackground,
        surface = GlacierSurface,
        onSurface = GlacierOnSurface,
        surfaceVariant = GlacierSurfaceVariant,
        onSurfaceVariant = GlacierOnSurfaceVariant,
        outline = GlacierOutline,
        error = GlacierError,
        onError = GlacierOnPrimary
    )
    AppTheme.CHOCO -> lightColorScheme(
        primary = ChocoPrimary,
        onPrimary = ChocoOnPrimary,
        primaryContainer = ChocoPrimaryContainer,
        onPrimaryContainer = ChocoPrimary,
        secondary = ChocoSecondary,
        onSecondary = ChocoOnPrimary,
        secondaryContainer = ChocoSurfaceVariant,
        onSecondaryContainer = ChocoOnSurface,
        tertiary = ChocoTertiary,
        onTertiary = ChocoOnPrimary,
        background = ChocoBackground,
        onBackground = ChocoOnBackground,
        surface = ChocoSurface,
        onSurface = ChocoOnSurface,
        surfaceVariant = ChocoSurfaceVariant,
        onSurfaceVariant = ChocoOnSurfaceVariant,
        outline = ChocoOutline,
        error = ChocoError,
        onError = ChocoOnPrimary
    )
    AppTheme.NIGHT_GOLD -> darkColorScheme(
        primary = NightGoldPrimary,
        onPrimary = NightGoldOnPrimary,
        primaryContainer = NightGoldPrimaryContainer,
        onPrimaryContainer = NightGoldPrimary,
        secondary = NightGoldSecondary,
        onSecondary = NightGoldOnPrimary,
        secondaryContainer = NightGoldSurfaceVariant,
        onSecondaryContainer = NightGoldOnSurface,
        tertiary = NightGoldTertiary,
        onTertiary = NightGoldOnPrimary,
        background = NightGoldBackground,
        onBackground = NightGoldOnBackground,
        surface = NightGoldSurface,
        onSurface = NightGoldOnSurface,
        surfaceVariant = NightGoldSurfaceVariant,
        onSurfaceVariant = NightGoldOnSurfaceVariant,
        outline = NightGoldOutline,
        error = NightGoldError,
        onError = NightGoldOnPrimary
    )
    AppTheme.SUNSET -> lightColorScheme(
        primary = SunsetPrimary,
        onPrimary = SunsetOnPrimary,
        primaryContainer = SunsetPrimaryContainer,
        onPrimaryContainer = SunsetPrimary,
        secondary = SunsetSecondary,
        onSecondary = SunsetOnPrimary,
        secondaryContainer = SunsetSurfaceVariant,
        onSecondaryContainer = SunsetOnSurface,
        tertiary = SunsetTertiary,
        onTertiary = SunsetOnPrimary,
        background = SunsetBackground,
        onBackground = SunsetOnBackground,
        surface = SunsetSurface,
        onSurface = SunsetOnSurface,
        surfaceVariant = SunsetSurfaceVariant,
        onSurfaceVariant = SunsetOnSurfaceVariant,
        outline = SunsetOutline,
        error = SunsetError,
        onError = SunsetOnPrimary
    )
}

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