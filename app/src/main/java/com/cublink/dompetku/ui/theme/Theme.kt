package com.cublink.dompetku.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0A0A0A)
val CharcoalSurface = Color(0xFF141414)
val CardBorder = Color(0xFF262626)
val MutedText = Color(0xFF8E8E93)
val PureWhite = Color(0xFFFFFFFF)
val SoftWhite = Color(0xFFE5E5EA)

// Aksen fungsional (tetap selaras dengan dark monochrome)
val IncomeGreen = Color(0xFFFFFFFF)
val ExpenseRed = Color(0xFFD1D5DB)
val EmeraldPrimary = PureWhite
val EmeraldLight = SoftWhite
val EmeraldDark = ObsidianBg
val GoldAccent = Color(0xFFA1A1AA)

private val MonochromeDarkColors = darkColorScheme(
    primary = PureWhite,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF222222),
    onPrimaryContainer = PureWhite,
    secondary = Color(0xFFD4D4D8),
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF1E1E1E),
    onSecondaryContainer = SoftWhite,
    tertiary = Color(0xFFA1A1AA),
    background = ObsidianBg,
    onBackground = PureWhite,
    surface = CharcoalSurface,
    onSurface = PureWhite,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = MutedText,
    outline = CardBorder,
    error = Color(0xFFEF4444)
)

@Composable
fun DompetkuTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MonochromeDarkColors,
        content = content
    )
}
