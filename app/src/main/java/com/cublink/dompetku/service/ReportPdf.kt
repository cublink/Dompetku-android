package com.cublink.dompetku.service

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/* Penggambar laporan PDF. Hanya menerima data siap pakai, tanpa akses ke database. */

data class PdfCategory(val name: String, val amount: Long, val count: Int, val percent: Int)
data class PdfTrend(val label: String, val income: Long, val expense: Long)
data class PdfAsset(val name: String, val type: String, val balance: Long)
data class PdfDebt(val name: String, val paid: Long, val remaining: Long, val percent: Int)

/** [sign]: 1 uang masuk, -1 uang keluar, 0 pindah/penyesuaian. */
data class PdfRow(val time: String, val title: String, val detail: String, val amount: Long, val sign: Int)
data class PdfDay(val title: String, val expense: Long, val rows: List<PdfRow>)

data class PdfReport(
    val period: String,
    val printedAt: String,
    val income: Long,
    val expense: Long,
    val debtPaid: Long,
    val disbursed: Long,
    val transactionCount: Int,
    val averageExpensePerDay: Long,
    /** Perbandingan pengeluaran dengan periode lalu; null kalau tidak ada pembandingnya. */
    val comparison: String?,
    val healthScore: Int?,
    val healthLabel: String,
    val advice: List<String>,
    val trend: List<PdfTrend>,
    val expenseCategories: List<PdfCategory>,
    val incomeCategories: List<PdfCategory>,
    val biggest: List<PdfRow>,
    val assets: List<PdfAsset>,
    val debts: List<PdfDebt>,
    val days: List<PdfDay>
)

class ReportPdf(
    private val report: PdfReport,
    private val money: (Long) -> String,
    private val newPage: (Int) -> Canvas,
    private val finishPage: () -> Unit
) {
    private val width = 595f
    private val height = 842f
    private val left = 36f
    private val right = width - 36f
    private val bottom = height - 48f

    private val ink = 0xFF191919.toInt()
    private val muted = 0xFF6B6B70.toInt()
    private val line = 0xFFE4E4E7.toInt()
    private val soft = 0xFFF5F5F7.toInt()
    private val dark = 0xFF141414.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val blue = 0xFF257DE0.toInt()
    private val orange = 0xFFF47230.toInt()
    private val green = 0xFF008A17.toInt()
    private val red = 0xFFD63031.toInt()
    private val palette = intArrayOf(
        blue, orange, 0xFF00B894.toInt(), 0xFFF2A600.toInt(),
        0xFFEE7FAC.toInt(), green, 0xFF6A4CE2.toInt(), 0xFFEC4647.toInt()
    )

    private fun colorAt(index: Int) = if (index < palette.size) palette[index] else 0xFF9C9CA3.toInt()

    private val paint = Paint().apply { isAntiAlias = true }
    private lateinit var canvas: Canvas
    private var page = 0
    private var y = 0f

    fun draw() {
        startPage()
        header()
        summary()
        health()
        trend()
        expenseByCategory()
        incomeByCategory()
        biggest()
        wealth()
        transactions()
        endPage()
    }

    // ---- halaman ----

    private fun startPage() {
        page++
        canvas = newPage(page)
        y = 40f
    }

    private fun endPage() {
        rule(bottom + 10f)
        text("Dompetku · Laporan ${report.period}", left, bottom + 26f, 8f, muted)
        text("Halaman $page", right, bottom + 26f, 8f, muted, alignRight = true)
        finishPage()
    }

    /** Pindah halaman kalau sisa ruang kurang dari [needed]; true kalau pindah. */
    private fun ensure(needed: Float): Boolean {
        if (y + needed <= bottom) return false
        endPage()
        startPage()
        return true
    }

    // ---- alat gambar ----

    private fun text(
        value: String,
        x: Float,
        baseline: Float,
        size: Float,
        color: Int = ink,
        bold: Boolean = false,
        alignRight: Boolean = false,
        maxWidth: Float = 0f
    ) {
        paint.style = Paint.Style.FILL
        paint.textSize = size
        paint.color = color
        paint.isFakeBoldText = bold
        var shown = value.replace('\n', ' ')
        if (maxWidth > 0f && paint.measureText(shown) > maxWidth) {
            while (shown.isNotEmpty() && paint.measureText("$shown…") > maxWidth) shown = shown.dropLast(1)
            shown = "$shown…"
        }
        canvas.drawText(shown, if (alignRight) x - paint.measureText(shown) else x, baseline, paint)
    }

    private fun box(l: Float, t: Float, r: Float, b: Float, color: Int, radius: Float = 0f) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRoundRect(RectF(l, t, r, b), radius, radius, paint)
    }

    private fun rule(at: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        paint.color = line
        canvas.drawLine(left, at, right, at, paint)
    }

    private fun section(title: String, needed: Float) {
        ensure(needed + 34f)
        y += 14f
        box(left, y - 9f, left + 3f, y + 3f, dark)
        text(title, left + 10f, y + 1f, 12f, bold = true)
        y += 16f
    }

    private fun wrap(value: String, size: Float, maxWidth: Float): List<String> {
        paint.textSize = size
        paint.isFakeBoldText = false
        val lines = mutableListOf<String>()
        var current = ""
        value.split(' ').forEach { word ->
            val next = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(next) <= maxWidth || current.isEmpty()) current = next
            else {
                lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    // ---- bagian laporan ----

    private fun header() {
        box(left, y, right, y + 74f, dark, 10f)
        text("DOMPETKU", left + 18f, y + 24f, 9f, 0xFFBDBDC2.toInt(), bold = true)
        text("Laporan Keuangan", left + 18f, y + 46f, 20f, white, bold = true)
        text("Periode ${report.period}", left + 18f, y + 63f, 10f, 0xFFD4D4D8.toInt())
        text("Dicetak ${report.printedAt}", right - 18f, y + 63f, 8f, 0xFFBDBDC2.toInt(), alignRight = true)
        y += 88f
    }

    private fun summary() {
        val remaining = report.income - report.expense - report.debtPaid + report.disbursed
        val cards = listOf(
            Triple("PEMASUKAN", money(report.income), blue),
            Triple("PENGELUARAN", money(report.expense), orange),
            Triple("SISA UANG", money(remaining), if (remaining >= 0) green else red)
        )
        val gap = 8f
        val w = (right - left - gap * 2) / 3
        cards.forEachIndexed { i, (label, value, color) ->
            val x = left + i * (w + gap)
            box(x, y, x + w, y + 54f, soft, 8f)
            box(x, y + 10f, x + 3f, y + 44f, color)
            text(label, x + 12f, y + 21f, 8f, muted, bold = true)
            text(value, x + 12f, y + 40f, 13f, bold = true, maxWidth = w - 18f)
        }
        y += 70f

        val facts = mutableListOf(
            "Jumlah transaksi" to report.transactionCount.toString(),
            "Rata-rata pengeluaran per hari" to money(report.averageExpensePerDay)
        )
        if (report.debtPaid > 0L) facts += "Bayar hutang" to money(report.debtPaid)
        if (report.disbursed > 0L) facts += "Pencairan pinjaman" to money(report.disbursed)
        if (report.income > 0L) {
            facts += "Pengeluaran dibanding pemasukan" to "${report.expense * 100 / report.income}%"
        }
        facts.forEach { (label, value) ->
            text(label, left, y, 9.5f, muted)
            text(value, right, y, 9.5f, bold = true, alignRight = true)
            rule(y + 6f)
            y += 18f
        }
        report.comparison?.let {
            wrap(it, 9.5f, right - left).forEach { row ->
                text(row, left, y + 2f, 9.5f)
                y += 14f
            }
        }
    }

    private fun health() {
        val score = report.healthScore ?: return
        val lines = report.advice.flatMap { advice ->
            wrap(advice, 9f, right - left - 128f).mapIndexed { i, row -> (if (i == 0) "• " else "   ") + row }
        }
        val h = maxOf(66f, 22f + lines.size * 13f)
        section("Kesehatan Keuangan", h)
        val color = if (score >= 80) green else if (score >= 60) blue else if (score >= 40) orange else red
        box(left, y, right, y + h, soft, 8f)
        text(score.toString(), left + 18f, y + 36f, 28f, color, bold = true)
        text(report.healthLabel, left + 18f, y + 52f, 9f, bold = true, maxWidth = 88f)
        lines.forEachIndexed { i, row -> text(row, left + 112f, y + 19f + i * 13f, 9f) }
        y += h + 6f
    }

    private fun trend() {
        if (report.trend.all { it.income == 0L && it.expense == 0L }) return
        section("Tren Pemasukan & Pengeluaran", 190f)
        box(left, y - 6f, left + 8f, y + 2f, blue, 2f)
        text("Pemasukan", left + 13f, y + 1f, 8.5f, muted)
        box(left + 76f, y - 6f, left + 84f, y + 2f, orange, 2f)
        text("Pengeluaran", left + 89f, y + 1f, 8.5f, muted)
        y += 12f

        val chart = 112f
        val base = y + chart + 12f
        val highest = report.trend.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1L)
        val slot = (right - left) / report.trend.size
        report.trend.forEachIndexed { i, item ->
            val center = left + slot * i + slot / 2
            listOf(item.income to blue, item.expense to orange).forEachIndexed { j, (value, color) ->
                if (value > 0L) {
                    val h = maxOf(2f, chart * value / highest)
                    val x = center - 19f + j * 20f
                    box(x, base - h, x + 18f, base, color, 3f)
                    val label = short(value)
                    paint.textSize = 7f
                    paint.isFakeBoldText = false
                    text(label, x + 9f - paint.measureText(label) / 2, base - h - 3f, 7f, muted)
                }
            }
            paint.textSize = 9f
            text(item.label, center - paint.measureText(item.label) / 2, base + 14f, 9f)
        }
        rule(base)
        y = base + 26f
    }

    /** Angka ringkas untuk label batang: 1,5jt / 250rb. */
    private fun short(value: Long): String {
        if (money(value).contains('•')) return ""
        fun one(v: Double) = (Math.round(v * 10) / 10.0).toString().removeSuffix(".0").replace('.', ',')
        return when {
            value >= 1_000_000L -> one(value / 1_000_000.0) + "jt"
            value >= 1_000L -> one(value / 1_000.0) + "rb"
            else -> value.toString()
        }
    }

    private fun expenseByCategory() {
        val list = report.expenseCategories
        if (list.isEmpty()) return
        section("Pengeluaran per Kategori", 140f)
        val top = y
        val startPage = page
        val cx = left + 62f
        val cy = top + 62f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 22f
        val total = list.sumOf { it.amount }.coerceAtLeast(1L)
        var angle = -90f
        list.forEachIndexed { i, cat ->
            val sweep = 360f * cat.amount / total
            paint.color = colorAt(i)
            val gap = if (list.size > 1) 1.5f else 0f
            canvas.drawArc(RectF(cx - 48f, cy - 48f, cx + 48f, cy + 48f), angle, maxOf(0.5f, sweep - gap), false, paint)
            angle += sweep
        }
        val x = left + 142f
        list.forEachIndexed { i, cat ->
            ensure(18f)
            box(x, y + 2f, x + 9f, y + 11f, colorAt(i), 2f)
            text(cat.name, x + 15f, y + 10f, 9.5f, maxWidth = 150f)
            text("${cat.count}x", x + 196f, y + 10f, 9f, muted, alignRight = true)
            text(money(cat.amount), right - 40f, y + 10f, 9.5f, bold = true, alignRight = true)
            text("${cat.percent}%", right, y + 10f, 9.5f, muted, alignRight = true)
            y += 18f
        }
        if (page == startPage) y = maxOf(y, top + 128f)
    }

    private fun incomeByCategory() {
        val list = report.incomeCategories
        if (list.isEmpty()) return
        section("Pemasukan per Kategori", 28f)
        val highest = list.maxOf { it.amount }.coerceAtLeast(1L)
        list.forEach { cat ->
            ensure(28f)
            text(cat.name, left, y + 8f, 9.5f, maxWidth = 260f)
            text("${money(cat.amount)}  ·  ${cat.percent}%", right, y + 8f, 9.5f, bold = true, alignRight = true)
            box(left, y + 14f, right, y + 19f, soft, 2.5f)
            box(left, y + 14f, left + (right - left) * cat.amount / highest, y + 19f, blue, 2.5f)
            y += 28f
        }
    }

    private fun biggest() {
        if (report.biggest.isEmpty()) return
        section("Pengeluaran Terbesar", 20f)
        report.biggest.forEachIndexed { i, row ->
            ensure(20f)
            text("${i + 1}.", left, y + 10f, 9.5f, muted)
            text(row.title, left + 16f, y + 10f, 9.5f, maxWidth = 250f)
            text(row.detail, left + 280f, y + 10f, 8.5f, muted, maxWidth = 140f)
            text(money(row.amount), right, y + 10f, 9.5f, bold = true, alignRight = true)
            rule(y + 16f)
            y += 20f
        }
    }

    private fun wealth() {
        if (report.assets.isEmpty()) return
        section("Posisi Aset & Hutang (saat dicetak)", 40f)
        report.assets.forEach { asset ->
            ensure(18f)
            text(asset.name, left, y + 9f, 9.5f, maxWidth = 250f)
            text(asset.type, left + 280f, y + 9f, 8.5f, muted)
            text(money(asset.balance), right, y + 9f, 9.5f, if (asset.balance < 0) red else ink, true, true)
            rule(y + 14f)
            y += 18f
        }
        ensure(22f)
        box(left, y, right, y + 20f, soft, 4f)
        text("Kekayaan bersih", left + 8f, y + 14f, 10f, bold = true)
        text(money(report.assets.sumOf { it.balance }), right - 8f, y + 14f, 10f, bold = true, alignRight = true)
        y += 26f

        report.debts.forEach { debt ->
            ensure(34f)
            text("Pelunasan ${debt.name}", left, y + 9f, 9.5f, bold = true, maxWidth = 260f)
            text(
                "${debt.percent}% · terbayar ${money(debt.paid)} · sisa ${money(debt.remaining)}",
                right, y + 9f, 8.5f, muted, alignRight = true
            )
            box(left, y + 15f, right, y + 21f, soft, 3f)
            if (debt.percent > 0) box(left, y + 15f, left + (right - left) * debt.percent / 100f, y + 21f, green, 3f)
            y += 32f
        }
    }

    private fun tableHead() {
        box(left, y, right, y + 18f, dark, 4f)
        text("JAM", left + 8f, y + 12f, 8f, white, bold = true)
        text("KETERANGAN", left + 50f, y + 12f, 8f, white, bold = true)
        text("NOMINAL", right - 8f, y + 12f, 8f, white, bold = true, alignRight = true)
        y += 22f
    }

    private fun transactions() {
        section("Rincian Transaksi", 100f)
        if (report.days.isEmpty()) {
            text("Tidak ada transaksi di periode ini.", left, y + 8f, 9.5f, muted)
            return
        }
        tableHead()
        report.days.forEach { day ->
            // Judul hari tidak boleh tertinggal sendirian di bawah halaman
            if (ensure(48f)) tableHead()
            text(day.title, left + 8f, y + 11f, 9f, bold = true)
            if (day.expense > 0L) {
                text("Keluar ${money(day.expense)}", right - 8f, y + 11f, 8.5f, muted, alignRight = true)
            }
            rule(y + 16f)
            y += 20f
            day.rows.forEachIndexed { i, row ->
                if (ensure(28f)) tableHead()
                if (i % 2 == 1) box(left, y, right, y + 27f, soft, 4f)
                text(row.time, left + 8f, y + 12f, 8.5f, muted)
                text(row.title, left + 50f, y + 12f, 9.5f, maxWidth = 330f)
                text(row.detail, left + 50f, y + 23f, 8f, muted, maxWidth = 330f)
                val sign = if (row.sign > 0) "+" else if (row.sign < 0) "-" else ""
                val color = if (row.sign > 0) green else if (row.sign < 0) ink else muted
                text(sign + money(row.amount), right - 8f, y + 12f, 9.5f, color, true, true)
                y += 28f
            }
            y += 4f
        }
    }
}
