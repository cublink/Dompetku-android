package com.cublink.dompetku.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Warna khusus grafik (tampilan lain tetap monokrom). Urutannya sudah dicek supaya warna yang
 * bersebelahan tetap bisa dibedakan, termasuk oleh mata buta warna.
 */
val ChartIncome: Color get() = pick(0xFF338CED, 0xFF257DE0)
val ChartExpense: Color get() = pick(0xFFE76624, 0xFFF47230)

val ChartPalette: List<Color>
    get() = listOf(
        pick(0xFF338CED, 0xFF257DE0), // biru
        pick(0xFFE76624, 0xFFF47230), // oranye
        pick(0xFF00A888, 0xFF00B894), // toska
        pick(0xFFD28E05, 0xFFF2A600), // kuning
        pick(0xFFE24D8B, 0xFFEE7FAC), // merah muda
        pick(0xFF0AAC23, 0xFF008A17), // hijau
        pick(0xFF9887EF, 0xFF6A4CE2), // ungu
        pick(0xFFEB6263, 0xFFEC4647)  // merah
    )

/** Warna kategori ke-[index]; lewat delapan dipakai abu-abu, bukan warna yang berulang. */
fun chartColor(index: Int): Color = ChartPalette.getOrElse(index) { Color(0xFF8E8E93) }
