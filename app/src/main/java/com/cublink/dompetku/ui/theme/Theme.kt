package com.cublink.dompetku.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Status tema aktif. Warna di bawah otomatis mengikuti nilai ini. */
object AppPalette {
    var light by mutableStateOf(false)
}

internal fun pick(dark: Long, light: Long) = Color(if (AppPalette.light) light else dark)

val ObsidianBg: Color get() = pick(0xFF0A0A0A, 0xFFF4F4F5)
val CharcoalSurface: Color get() = pick(0xFF141414, 0xFFFFFFFF)
val CardBorder: Color get() = pick(0xFF262626, 0xFFE4E4E7)
val MutedText: Color get() = pick(0xFF8E8E93, 0xFF63636B)
/** Warna teks/ikon utama: putih di tema gelap, hitam di tema terang. */
val PureWhite: Color get() = pick(0xFFFFFFFF, 0xFF111113)
val SoftWhite: Color get() = pick(0xFFE5E5EA, 0xFF27272A)

val IncomeGreen: Color get() = PureWhite
val ExpenseRed: Color get() = pick(0xFFD1D5DB, 0xFF3F3F46)
val EmeraldPrimary: Color get() = PureWhite
val EmeraldLight: Color get() = SoftWhite
val EmeraldDark: Color get() = ObsidianBg
val GoldAccent: Color get() = pick(0xFFA1A1AA, 0xFF52525B)

@Composable
fun DompetkuTheme(content: @Composable () -> Unit) {
    val scheme = if (AppPalette.light) lightColorScheme() else darkColorScheme()
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = PureWhite,
            onPrimary = ObsidianBg,
            primaryContainer = pick(0xFF222222, 0xFFE4E4E7),
            onPrimaryContainer = PureWhite,
            secondary = pick(0xFFD4D4D8, 0xFF3F3F46),
            onSecondary = ObsidianBg,
            secondaryContainer = pick(0xFF1E1E1E, 0xFFEDEDEF),
            onSecondaryContainer = SoftWhite,
            tertiary = GoldAccent,
            background = ObsidianBg,
            onBackground = PureWhite,
            surface = CharcoalSurface,
            onSurface = PureWhite,
            surfaceVariant = pick(0xFF1C1C1E, 0xFFEDEDEF),
            onSurfaceVariant = MutedText,
            surfaceContainerLowest = CharcoalSurface,
            surfaceContainerLow = CharcoalSurface,
            surfaceContainer = CharcoalSurface,
            surfaceContainerHigh = CharcoalSurface,
            surfaceContainerHighest = pick(0xFF1C1C1E, 0xFFEDEDEF),
            outline = CardBorder,
            error = Color(0xFFEF4444)
        ),
        content = content
    )
}
