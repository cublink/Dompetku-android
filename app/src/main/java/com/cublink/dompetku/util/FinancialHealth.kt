package com.cublink.dompetku.util

import com.cublink.dompetku.data.model.TransactionType
import kotlin.math.roundToInt

/** Satu transaksi yang sudah disederhanakan untuk perhitungan. */
data class CashFlow(val type: TransactionType, val amount: Long, val category: String, val note: String)

data class HealthReport(
    val income: Long,
    val living: Long,
    val debt: Long,
    val score: Int,
    val label: String,
    val expenseRatio: Double,
    val savingRatio: Double,
    val debtRatio: Double,
    val advice: List<String>
)

/**
 * Skor 0–100: tabungan 40%, pengeluaran 30%, utang 30%.
 * Batasnya patokan umum perencanaan keuangan pribadi, bukan standar resmi.
 */
object FinancialHealth {
    const val DEBT_CATEGORY = "Cicilan & Utang"

    private val debtWords = Regex(
        "\\b(cicilan|cicil|angsuran|utang|hutang|pinjaman|pinjol|paylater|kpr|kartu kredit|kredit (motor|mobil|rumah))\\b"
    )
    private val borrowedWords = Regex("\\b(pinjaman|pinjam|pinjol|utang|hutang|pencairan kredit)\\b")

    fun isDebtPayment(category: String, note: String): Boolean =
        debtWords.containsMatchIn("${category.lowercase()} | ${note.lowercase()}")

    /** Null jika belum ada pemasukan, karena semua rasio dibagi pemasukan. */
    fun evaluate(flows: List<CashFlow>): HealthReport? {
        // Uang pinjaman bukan penghasilan
        val income = flows.filter {
            it.type == TransactionType.INCOME &&
                !borrowedWords.containsMatchIn("${it.category.lowercase()} | ${it.note.lowercase()}")
        }.sumOf { it.amount }
        if (income <= 0L) return null

        val expenses = flows.filter { it.type == TransactionType.EXPENSE }
        val (debtList, livingList) = expenses.partition { isDebtPayment(it.category, it.note) }
        val debt = debtList.sumOf { it.amount }
        val living = livingList.sumOf { it.amount }

        val expenseRatio = living.toDouble() / income
        val debtRatio = debt.toDouble() / income
        val savingRatio = (income - living - debt).toDouble() / income

        val savingScore = curve(savingRatio, -0.2 to 0.0, 0.0 to 30.0, 0.1 to 70.0, 0.2 to 100.0)
        val expenseScore = curve(expenseRatio, 0.5 to 100.0, 0.7 to 75.0, 0.9 to 40.0, 1.1 to 0.0)
        val debtScore = curve(debtRatio, 0.0 to 100.0, 0.3 to 75.0, 0.4 to 40.0, 0.6 to 0.0)
        val weighted = (savingScore * 0.4 + expenseScore * 0.3 + debtScore * 0.3).roundToInt()
        // Cicilan di atas 40% tidak boleh terbilang sehat walau rasio lain bagus
        val score = if (debtRatio > 0.4) minOf(weighted, 59) else weighted

        val label = when {
            score >= 80 -> "Sehat"
            score >= 60 -> "Cukup Sehat"
            score >= 40 -> "Perlu Perhatian"
            else -> "Tidak Sehat"
        }

        val advice = mutableListOf<String>()
        val rupiah = { value: Double -> CurrencyFormatter.formatRupiah(value.toLong()) }
        if (savingRatio < 0) {
            advice += "Pengeluaran melebihi pemasukan ${rupiah((living + debt - income).toDouble())}. " +
                "Tunda belanja yang tidak mendesak dan hindari menambah utang."
        } else if (savingRatio < 0.2) {
            advice += "Sisakan ${rupiah(income * (0.2 - savingRatio))} lagi agar tabungan mencapai 20%. " +
                "Pindahkan ke tabungan begitu gaji masuk."
        }
        if (debtRatio > 0.3) {
            advice += "Cicilan di atas 30% pemasukan. Jangan ambil pinjaman baru, " +
                "dan lunasi yang bunganya paling tinggi lebih dulu."
        }
        if (expenseRatio > 0.7 || savingRatio < 0.2) {
            livingList.groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
                .maxByOrNull { it.value }
                ?.let {
                    advice += "Pos terbesar: ${it.key} (${rupiah(it.value.toDouble())}). " +
                        "Memangkas 10% menghemat ${rupiah(it.value * 0.1)}."
                }
        }
        if (advice.isEmpty()) {
            advice += "Rasio sudah baik. Siapkan dana darurat 3–6 kali pengeluaran bulanan, baru tambah investasi."
        }

        return HealthReport(income, living, debt, score, label, expenseRatio, savingRatio, debtRatio, advice)
    }

    /** Interpolasi lurus antar titik (rasio, nilai); di luar rentang memakai nilai ujung. */
    private fun curve(x: Double, vararg points: Pair<Double, Double>): Double {
        if (x <= points.first().first) return points.first().second
        for (i in 1 until points.size) {
            val (x1, y1) = points[i - 1]
            val (x2, y2) = points[i]
            if (x <= x2) return y1 + (y2 - y1) * (x - x1) / (x2 - x1)
        }
        return points.last().second
    }
}
