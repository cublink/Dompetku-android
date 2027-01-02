package com.cublink.dompetku.util

import java.util.Calendar

/** Hitungan murni untuk menu Laporan. */
object ReportMath {

    /** Rentang bulan [awal, awal bulan berikutnya); offset 0 = bulan ini, -1 = bulan lalu. */
    fun monthRange(offset: Int, now: Long): LongRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, offset)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return start until cal.timeInMillis
    }

    /**
     * Dua rentang yang adil untuk dibandingkan. Periode berjalan dibandingkan dengan periode lalu
     * hanya sebanyak hari yang sudah lewat; periode yang sudah selesai dibandingkan penuh.
     */
    fun compareRanges(current: LongRange, previous: LongRange, ongoing: Boolean, now: Long): Pair<LongRange, LongRange> {
        if (!ongoing) return current to previous
        val days = elapsedDays(current.first, now)
        fun cut(range: LongRange): LongRange {
            val end = Calendar.getInstance().apply {
                timeInMillis = range.first
                add(Calendar.DAY_OF_MONTH, days)
            }.timeInMillis
            return range.first..minOf(end - 1, range.last)
        }
        return cut(current) to cut(previous)
    }

    fun elapsedDays(start: Long, now: Long): Int {
        val today = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.round((today - start).toDouble() / (24L * 60 * 60 * 1000)).toInt() + 1
    }

    data class DebtProgress(
        val remaining: Long,
        val paid: Long,
        val percent: Int,
        val averagePerMonth: Long,
        /** Perkiraan waktu lunas; null kalau sudah lunas, belum pernah bayar, atau terlalu lama. */
        val payoffAt: Long?
    )

    /** [balance] saldo aset hutang (minus = masih berhutang); [payments] = (waktu, nominal). */
    fun debtProgress(balance: Long, payments: List<Pair<Long, Long>>, now: Long): DebtProgress {
        val remaining = maxOf(0L, -balance)
        val paid = payments.sumOf { it.second }
        val total = paid + remaining
        // Dibulatkan ke bawah supaya tidak tertulis 100% sebelum benar-benar lunas
        val percent = if (total > 0L) (paid * 100 / total).toInt() else 0

        fun monthKey(time: Long) = Calendar.getInstance().apply { timeInMillis = time }
            .let { it.get(Calendar.YEAR) * 12 + it.get(Calendar.MONTH) }

        val months = payments.map { monthKey(it.first) }.toSet()
        val average = if (months.isEmpty()) 0L else paid / months.size

        var payoffAt: Long? = null
        if (remaining > 0L && average > 0L) {
            val left = (remaining + average - 1) / average
            if (left <= 600) {
                // Kalau bulan ini belum bayar, cicilan pertama dianggap masih jatuh di bulan ini
                val ahead = if (monthKey(now) in months) left else left - 1
                payoffAt = monthRange(ahead.toInt(), now).first
            }
        }
        return DebtProgress(remaining, paid, percent, average, payoffAt)
    }
}
