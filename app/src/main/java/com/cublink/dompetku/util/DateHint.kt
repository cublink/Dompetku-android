package com.cublink.dompetku.util

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Membaca keterangan waktu dari ucapan/teks, mis. "kemarin", "3 hari lalu", "tanggal 25". */
object DateHint {
    private val numbers = mapOf(
        "satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4, "lima" to 5,
        "enam" to 6, "tujuh" to 7, "delapan" to 8, "sembilan" to 9, "sepuluh" to 10
    )
    private val months = listOf(
        "januari", "februari", "maret", "april", "mei", "juni",
        "juli", "agustus", "september", "oktober", "november", "desember"
    )
    private val weekdays = mapOf(
        "senin" to DayOfWeek.MONDAY, "selasa" to DayOfWeek.TUESDAY, "rabu" to DayOfWeek.WEDNESDAY,
        "kamis" to DayOfWeek.THURSDAY, "jumat" to DayOfWeek.FRIDAY, "jum'at" to DayOfWeek.FRIDAY,
        "sabtu" to DayOfWeek.SATURDAY, "minggu" to DayOfWeek.SUNDAY, "ahad" to DayOfWeek.SUNDAY
    )
    private val count = "(\\d{1,3}|${numbers.keys.joinToString("|")})"
    private fun number(text: String): Long = (text.toIntOrNull() ?: numbers[text] ?: 0).toLong()

    /** null berarti teks tidak menyebut waktu lampau. */
    fun detect(text: String, today: LocalDate = LocalDate.now()): LocalDate? {
        val t = text.lowercase()
        fun find(pattern: String) = Regex("\\b(?:$pattern)\\b").find(t)

        // Tanggal dengan nama bulan: "25 desember", "tanggal 3 januari 2026"
        find("(\\d{1,2})\\s+(${months.joinToString("|")})(?:\\s+(\\d{4}))?")?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = months.indexOf(m.groupValues[2]) + 1
            val year = m.groupValues[3].toIntOrNull()
            val date = dateOrNull(year ?: today.year, month, day) ?: return null
            return if (year == null && date.isAfter(today)) date.minusYears(1) else date
        }
        // "tanggal 25": bulan ini, atau bulan lalu kalau belum lewat
        find("(?:tanggal|tgl\\.?)\\s*(\\d{1,2})")?.let { m ->
            val day = m.groupValues[1].toInt()
            var month = today.withDayOfMonth(1)
            repeat(3) {
                val date = dateOrNull(month.year, month.monthValue, day)
                if (date != null && !date.isAfter(today)) return date
                month = month.minusMonths(1)
            }
            return null
        }
        find("$count\\s*hari\\s+(?:yang\\s+|yg\\s+)?(?:lalu|kemarin)")?.let { return today.minusDays(number(it.groupValues[1])) }
        find("$count\\s*minggu\\s+(?:yang\\s+|yg\\s+)?(?:lalu|kemarin)")?.let { return today.minusWeeks(number(it.groupValues[1])) }
        if (find("minggu\\s+(?:lalu|kemarin|kemaren)|seminggu\\s+(?:yang\\s+|yg\\s+)?lalu") != null &&
            find("hari\\s+minggu\\s+(?:lalu|kemarin|kemaren)") == null
        ) return today.minusWeeks(1)
        if (find("bulan\\s+(?:lalu|kemarin|kemaren)") != null) return today.minusMonths(1)
        // "hari senin", "jumat kemarin": hari tersebut yang paling dekat ke belakang
        val names = weekdays.keys.joinToString("|")
        (find("hari\\s+($names)") ?: find("($names)\\s+(?:lalu|kemarin|kemaren)"))?.let {
            return today.with(TemporalAdjusters.previous(weekdays.getValue(it.groupValues[1])))
        }
        if (find("(?:kemarin|kemaren)\\s+lusa|lusa\\s+(?:kemarin|kemaren)") != null) return today.minusDays(2)
        if (find("kemarin|kemaren|kmrn|kmarin|semalam|tadi\\s+malam\\s+kemarin") != null) return today.minusDays(1)
        if (find("hari\\s+ini") != null) return today
        return null
    }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }

    fun toMillis(date: LocalDate): Long =
        date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Ganti tanggalnya saja, jam tetap. */
    fun withDate(timeMs: Long, dateMs: Long): Long {
        val zone = ZoneId.systemDefault()
        val time = java.time.Instant.ofEpochMilli(timeMs).atZone(zone).toLocalTime()
        val date = java.time.Instant.ofEpochMilli(dateMs).atZone(zone).toLocalDate()
        return LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
    }
}
