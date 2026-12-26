package com.recallingmemories.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 纸墨手账设计语言：
 * 每套主题由「一组纸面中性色阶（背景 → 纸面 → 抬升面，三级墨色文字）+ 一个可读性达标的强调色」构成。
 * 强调色只用于主操作、选中态和关键数字；界面不再使用彩色光斑、渐变、高饱和 pastel 与彩虹色。
 */
data class RecappPalette(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val raised: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
)

/** 小清新 → 纸墨：暖纸色底、墨色文字、琥珀金强调（取自「忆」字图标）。 */
val PaperInkPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF6F3EC),
    surface = Color(0xFFFFFDF8),
    raised = Color(0xFFEDE8DD),
    ink = Color(0xFF1F1C18),
    inkSecondary = Color(0xFF574F44),
    inkMuted = Color(0xFF756C60),
    accent = Color(0xFF9C5F14),
    onAccent = Color(0xFFFFF9F1),
    accentContainer = Color(0xFFF1E4CF),
    onAccentContainer = Color(0xFF7A4A10),
    secondary = Color(0xFF6F6250),
    onSecondary = Color(0xFFFFF9F1),
    secondaryContainer = Color(0xFFEAE3D6),
    onSecondaryContainer = Color(0xFF4B4134),
    tertiary = Color(0xFF3F6B5C),
    onTertiary = Color(0xFFFFF9F1),
    tertiaryContainer = Color(0xFFDDE9E3),
    onTertiaryContainer = Color(0xFF2B4C41),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFFFF9F1),
    errorContainer = Color(0xFFF5DED9),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFC9C1B2),
    outlineVariant = Color(0xFFDDD6C9),
)

/** 暖阳：陶土暖橙。 */
val WarmPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF8F2EA),
    surface = Color(0xFFFFFBF5),
    raised = Color(0xFFEFE6DA),
    ink = Color(0xFF241C14),
    inkSecondary = Color(0xFF5E4F41),
    inkMuted = Color(0xFF7C6B5B),
    accent = Color(0xFFA84E22),
    onAccent = Color(0xFFFFF9F3),
    accentContainer = Color(0xFFF6E1D2),
    onAccentContainer = Color(0xFF7C3513),
    secondary = Color(0xFF8A6A3F),
    onSecondary = Color(0xFFFFF9F3),
    secondaryContainer = Color(0xFFEFE2CE),
    onSecondaryContainer = Color(0xFF553D1D),
    tertiary = Color(0xFF56734F),
    onTertiary = Color(0xFFFFF9F3),
    tertiaryContainer = Color(0xFFDEE8D8),
    onTertiaryContainer = Color(0xFF355031),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFFFF9F3),
    errorContainer = Color(0xFFF3DBD5),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFD2C5B5),
    outlineVariant = Color(0xFFE3D9CC),
)

/** 樱花粉：梅子玫瑰。 */
val SakuraPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF8F1F2),
    surface = Color(0xFFFFFBFB),
    raised = Color(0xFFEFE2E4),
    ink = Color(0xFF2A1C20),
    inkSecondary = Color(0xFF63505A),
    inkMuted = Color(0xFF806C76),
    accent = Color(0xFF9E3F5F),
    onAccent = Color(0xFFFFF8F9),
    accentContainer = Color(0xFFF5DEE4),
    onAccentContainer = Color(0xFF752A44),
    secondary = Color(0xFF8B6A78),
    onSecondary = Color(0xFFFFF8F9),
    secondaryContainer = Color(0xFFF0E0E5),
    onSecondaryContainer = Color(0xFF5B3F4B),
    tertiary = Color(0xFF8A6F9E),
    onTertiary = Color(0xFFFFF8F9),
    tertiaryContainer = Color(0xFFECE2F1),
    onTertiaryContainer = Color(0xFF57406A),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFFFF8F9),
    errorContainer = Color(0xFFF5DED9),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFD8C8CC),
    outlineVariant = Color(0xFFE7DADD),
)

/** 薄荷绿：松烟墨绿。 */
val MintPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF1F5F1),
    surface = Color(0xFFFBFDFB),
    raised = Color(0xFFE3EBE4),
    ink = Color(0xFF1B2620),
    inkSecondary = Color(0xFF4C5B52),
    inkMuted = Color(0xFF6C7B71),
    accent = Color(0xFF2E6B57),
    onAccent = Color(0xFFF7FBF8),
    accentContainer = Color(0xFFD9E8E0),
    onAccentContainer = Color(0xFF1F4C3D),
    secondary = Color(0xFF5E7466),
    onSecondary = Color(0xFFF7FBF8),
    secondaryContainer = Color(0xFFE0EAE2),
    onSecondaryContainer = Color(0xFF3E5145),
    tertiary = Color(0xFF48708C),
    onTertiary = Color(0xFFF7FBF8),
    tertiaryContainer = Color(0xFFDDE9F1),
    onTertiaryContainer = Color(0xFF2E5068),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFF7FBF8),
    errorContainer = Color(0xFFF3DBD5),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFC3D0C6),
    outlineVariant = Color(0xFFD8E2DA),
)

/** 深邃夜：墨蓝夜色。 */
val NightPalette = RecappPalette(
    dark = true,
    background = Color(0xFF121318),
    surface = Color(0xFF1A1C23),
    raised = Color(0xFF242730),
    ink = Color(0xFFECEBF0),
    inkSecondary = Color(0xFFABA9B6),
    inkMuted = Color(0xFF84828F),
    accent = Color(0xFF9DB2FF),
    onAccent = Color(0xFF10141F),
    accentContainer = Color(0xFF252C45),
    onAccentContainer = Color(0xFFC5D2FF),
    secondary = Color(0xFFC7A97F),
    onSecondary = Color(0xFF1C150B),
    secondaryContainer = Color(0xFF322B20),
    onSecondaryContainer = Color(0xFFE9D3B4),
    tertiary = Color(0xFF7FB8A8),
    onTertiary = Color(0xFF0D1F1B),
    tertiaryContainer = Color(0xFF1E332E),
    onTertiaryContainer = Color(0xFFB4DDD0),
    error = Color(0xFFE06C5C),
    onError = Color(0xFF240B07),
    errorContainer = Color(0xFF3D201B),
    onErrorContainer = Color(0xFFF3C0B7),
    outline = Color(0xFF343845),
    outlineVariant = Color(0xFF2A2D38),
)

/** 冰川蓝：钢蓝。 */
val GlacierPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF1F4F7),
    surface = Color(0xFFFAFCFD),
    raised = Color(0xFFE4EAEF),
    ink = Color(0xFF18222B),
    inkSecondary = Color(0xFF4A5A67),
    inkMuted = Color(0xFF6B7B89),
    accent = Color(0xFF2F6485),
    onAccent = Color(0xFFF7FBFD),
    accentContainer = Color(0xFFDAE7F0),
    onAccentContainer = Color(0xFF1F4560),
    secondary = Color(0xFF5C7385),
    onSecondary = Color(0xFFF7FBFD),
    secondaryContainer = Color(0xFFDFE8EE),
    onSecondaryContainer = Color(0xFF3D5160),
    tertiary = Color(0xFF5A6E9C),
    onTertiary = Color(0xFFF7FBFD),
    tertiaryContainer = Color(0xFFE0E5F1),
    onTertiaryContainer = Color(0xFF3B4B70),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFF7FBFD),
    errorContainer = Color(0xFFF3DBD5),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFC5D0DA),
    outlineVariant = Color(0xFFD8E1E9),
)

/** 巧克力：可可棕。 */
val ChocoPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF5EFE8),
    surface = Color(0xFFFDFAF5),
    raised = Color(0xFFE9DFD3),
    ink = Color(0xFF241A12),
    inkSecondary = Color(0xFF574534),
    inkMuted = Color(0xFF75634F),
    accent = Color(0xFF7A4A24),
    onAccent = Color(0xFFFDF8F2),
    accentContainer = Color(0xFFEFDFCF),
    onAccentContainer = Color(0xFF5C3618),
    secondary = Color(0xFF8A6A4A),
    onSecondary = Color(0xFFFDF8F2),
    secondaryContainer = Color(0xFFEDE1D3),
    onSecondaryContainer = Color(0xFF563D25),
    tertiary = Color(0xFF5E7048),
    onTertiary = Color(0xFFFDF8F2),
    tertiaryContainer = Color(0xFFE1E8D7),
    onTertiaryContainer = Color(0xFF3C4C2C),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFFDF8F2),
    errorContainer = Color(0xFFF3DBD5),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFD2C2B0),
    outlineVariant = Color(0xFFE2D5C6),
)

/** 日落橙：余烬暖橙。 */
val SunsetPalette = RecappPalette(
    dark = false,
    background = Color(0xFFF8F1EC),
    surface = Color(0xFFFFFBF7),
    raised = Color(0xFFEFE2D8),
    ink = Color(0xFF2A1B12),
    inkSecondary = Color(0xFF62493A),
    inkMuted = Color(0xFF7E6655),
    accent = Color(0xFFA94A1D),
    onAccent = Color(0xFFFFF9F5),
    accentContainer = Color(0xFFF4DFD1),
    onAccentContainer = Color(0xFF7C3413),
    secondary = Color(0xFF8A6A45),
    onSecondary = Color(0xFFFFF9F5),
    secondaryContainer = Color(0xFFEFE3D3),
    onSecondaryContainer = Color(0xFF563E23),
    tertiary = Color(0xFF5E7A52),
    onTertiary = Color(0xFFFFF9F5),
    tertiaryContainer = Color(0xFFE0E9DA),
    onTertiaryContainer = Color(0xFF3B5032),
    error = Color(0xFFA63A2E),
    onError = Color(0xFFFFF9F5),
    errorContainer = Color(0xFFF3DBD5),
    onErrorContainer = Color(0xFF6E2018),
    outline = Color(0xFFD5C4B6),
    outlineVariant = Color(0xFFE5D8CC),
)

/** 暗夜金：暖黑纸面 + 金色点睛。 */
val NightGoldPalette = RecappPalette(
    dark = true,
    background = Color(0xFF12110F),
    surface = Color(0xFF1B1A17),
    raised = Color(0xFF24221E),
    ink = Color(0xFFEFE9DE),
    inkSecondary = Color(0xFFADA598),
    inkMuted = Color(0xFF8A8277),
    accent = Color(0xFFD4A053),
    onAccent = Color(0xFF1A130A),
    accentContainer = Color(0xFF2E2619),
    onAccentContainer = Color(0xFFE8C07E),
    secondary = Color(0xFFA98B6A),
    onSecondary = Color(0xFF1B150C),
    secondaryContainer = Color(0xFF2C251C),
    onSecondaryContainer = Color(0xFFD9C2A4),
    tertiary = Color(0xFF7B9B73),
    onTertiary = Color(0xFF0F1A0D),
    tertiaryContainer = Color(0xFF1F2C1C),
    onTertiaryContainer = Color(0xFFB8D2AF),
    error = Color(0xFFD0705A),
    onError = Color(0xFF240E08),
    errorContainer = Color(0xFF3A211A),
    onErrorContainer = Color(0xFFF2C3B8),
    outline = Color(0xFF3A362F),
    outlineVariant = Color(0xFF2A2722),
)

// 兼容旧引用：部分组件直接引用了该颜色常量。
val NightGoldPrimary = NightGoldPalette.accent
val NightGoldInfo = Color(0xFF7E9CC4)

// 共用情绪颜色（报告、分享卡片等场景使用）
val MoodInsight = Color(0xFFD9A441)
val MoodExcited = Color(0xFFC4634B)
val MoodCalm = Color(0xFF5E9C8A)
val MoodMelancholy = Color(0xFF6E82B8)
val MoodTender = Color(0xFFC98A9A)

// 分享卡片颜色
val MapPinOrange = Color(0xFFD97B29)
val MapPinSelected = Color(0xFFA94A1D)
val MinimalGradientStart = Color(0xFFF7F4EE)
val MinimalGradientEnd = Color(0xFFE9E4DA)
val KraftBackground = Color(0xFFF1E9DC)
val KraftText = Color(0xFF4A3826)
val PolaroidBackground = Color(0xFFFCF8F1)