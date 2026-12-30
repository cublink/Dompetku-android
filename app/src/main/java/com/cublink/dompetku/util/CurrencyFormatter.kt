package com.cublink.dompetku.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormatter {
    private val idLocale = Locale("id", "ID")
    private val rpFormat = NumberFormat.getNumberInstance(idLocale)

    fun formatRupiah(amount: Long, withPrefix: Boolean = true): String {
        val absStr = rpFormat.format(kotlin.math.abs(amount))
        val sign = if (amount < 0) "-" else ""
        return if (withPrefix) "${sign}Rp $absStr" else "$sign$absStr"
    }

    fun formatDateTime(timestampMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)
        return sdf.format(Date(timestampMs))
    }

    fun formatDateOnly(timestampMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", idLocale)
        return sdf.format(Date(timestampMs))
    }

    fun formatTimeOnly(timestampMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", idLocale)
        return sdf.format(Date(timestampMs))
    }
}
