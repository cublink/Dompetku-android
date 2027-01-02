package com.cublink.dompetku.service

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.transferUserNote
import com.cublink.dompetku.util.CashFlow
import com.cublink.dompetku.util.Debt
import com.cublink.dompetku.util.FinancialHealth
import com.cublink.dompetku.util.ReportMath
import com.cublink.dompetku.util.wholePercents
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Bagian laporan PDF yang hitungannya mengikuti periode di menu Laporan. */
data class PdfExtras(val trend: List<PdfTrend>, val comparison: String?, val elapsedDays: Int)

object ReportExporter {

    fun exportCsv(
        context: Context,
        periodLabel: String,
        transactions: List<TransactionWithDetails>
    ): Intent {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "Laporan_Dompetku_${System.currentTimeMillis()}.csv")

        file.outputStream().use { out ->
            // UTF-8 BOM agar Excel membaca karakter dengan rapi
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            val sb = StringBuilder()
            sb.appendLine("Periode,$periodLabel")
            sb.appendLine("Tanggal & Jam,Tipe,Kategori,Sumber Aset,Nominal (IDR),Sumber Input,Catatan")
            transactions.forEach { item ->
                val tx = item.transaction
                val dt = CurrencyFormatter.formatDateTime(tx.timestamp).replace(",", "")
                val cat = (item.category?.name ?: if (tx.type == TransactionType.TRANSFER) "Transfer" else "Lainnya").replace(",", " ")
                val asset = (item.asset?.name ?: "-").replace(",", " ")
                val note = tx.note.replace(",", " ").replace("\n", " ")
                sb.appendLine("$dt,${tx.type.label},$cat,$asset,${tx.amount},${tx.source.label},$note")
            }
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        }

        return createShareIntent(context, file, "text/csv", "Export CSV Laporan Dompetku")
    }

    fun exportPdf(
        context: Context,
        periodLabel: String,
        assets: List<AssetEntity>,
        transactions: List<TransactionWithDetails>,
        allTransactions: List<TransactionWithDetails>,
        extras: PdfExtras
    ): Intent {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "Laporan_Dompetku_${System.currentTimeMillis()}.pdf")

        val pdf = PdfDocument()
        var page: PdfDocument.Page? = null
        ReportPdf(
            report = buildReport(periodLabel, assets, transactions, allTransactions, extras),
            money = CurrencyFormatter::formatRupiah,
            newPage = { number ->
                pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create()).also { page = it }.canvas
            },
            finishPage = { pdf.finishPage(page) }
        ).draw()
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        return createShareIntent(context, file, "application/pdf", "Export PDF Laporan Dompetku")
    }

    private fun buildReport(
        periodLabel: String,
        assets: List<AssetEntity>,
        transactions: List<TransactionWithDetails>,
        allTransactions: List<TransactionWithDetails>,
        extras: PdfExtras
    ): PdfReport {
        val debtIds = Debt.ids(assets)
        val names = assets.associate { it.id to it.name }
        val locale = Locale("id", "ID")
        val dayFormat = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
        val shortDay = SimpleDateFormat("d MMM", locale)
        val timeFormat = SimpleDateFormat("HH:mm", locale)

        fun total(type: TransactionType) =
            transactions.filter { it.transaction.type == type }.sumOf { it.transaction.amount }
        val expense = total(TransactionType.EXPENSE)

        fun categories(type: TransactionType): List<PdfCategory> {
            val groups = transactions.filter { it.transaction.type == type }
                .groupBy { it.category?.name ?: "Lainnya" }
                .map { (name, items) -> Triple(name, items.sumOf { it.transaction.amount }, items.size) }
                .sortedByDescending { it.second }
            val percents = wholePercents(groups.map { it.second })
            return groups.mapIndexed { i, it -> PdfCategory(it.first, it.second, it.third, percents[i]) }
        }

        fun row(item: TransactionWithDetails): PdfRow {
            val tx = item.transaction
            val asset = item.asset?.name ?: "-"
            val moving = tx.type == TransactionType.TRANSFER
            val kind = Debt.label(tx, debtIds) ?: if (moving) "Transfer" else tx.type.label
            val category = item.category?.name ?: if (moving) kind else "Lainnya"
            val route = "$asset → ${names[tx.toAssetId] ?: "-"}"
            return PdfRow(
                time = timeFormat.format(Date(tx.timestamp)),
                title = if (moving) transferUserNote(tx.note).ifBlank { kind } else tx.note.ifBlank { category },
                detail = if (moving) "$kind · $route" else "$category · $asset",
                amount = if (tx.type == TransactionType.ADJUSTMENT) kotlin.math.abs(tx.amount) else tx.amount,
                sign = when (tx.type) {
                    TransactionType.INCOME -> 1
                    TransactionType.EXPENSE -> -1
                    TransactionType.TRANSFER -> 0
                    TransactionType.ADJUSTMENT -> if (tx.amount >= 0) 1 else -1
                }
            )
        }

        val days = transactions.sortedByDescending { it.transaction.timestamp }
            .groupBy { dayFormat.format(Date(it.transaction.timestamp)) }
            .map { (title, items) ->
                PdfDay(
                    title,
                    items.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount },
                    items.map(::row)
                )
            }

        val biggest = transactions.filter { it.transaction.type == TransactionType.EXPENSE }
            .sortedByDescending { it.transaction.amount }
            .take(5)
            .map {
                val r = row(it)
                r.copy(detail = "${shortDay.format(Date(it.transaction.timestamp))} · ${r.detail}")
            }

        val health = FinancialHealth.evaluate(transactions.map {
            if (Debt.isPayment(it.transaction, debtIds)) {
                CashFlow(TransactionType.EXPENSE, it.transaction.amount, "Cicilan", it.transaction.note)
            } else {
                CashFlow(it.transaction.type, it.transaction.amount, it.category?.name ?: "Lainnya", it.transaction.note)
            }
        })

        val now = System.currentTimeMillis()
        val debts = assets.filter { it.type == AssetType.DEBT }.mapNotNull { asset ->
            val payments = allTransactions
                .filter { Debt.isPayment(it.transaction, debtIds) && it.transaction.toAssetId == asset.id }
                .map { it.transaction.timestamp to it.transaction.amount }
            val progress = ReportMath.debtProgress(asset.balance, payments, now)
            if (progress.remaining == 0L && progress.paid == 0L) null
            else PdfDebt(asset.name, progress.paid, progress.remaining, if (progress.remaining == 0L) 100 else progress.percent)
        }

        return PdfReport(
            period = periodLabel,
            printedAt = CurrencyFormatter.formatDateTime(now),
            income = total(TransactionType.INCOME),
            expense = expense,
            debtPaid = transactions.filter { Debt.isPayment(it.transaction, debtIds) }.sumOf { it.transaction.amount },
            disbursed = transactions.filter { Debt.label(it.transaction, debtIds) == Debt.DISBURSEMENT }
                .sumOf { it.transaction.amount },
            transactionCount = transactions.size,
            averageExpensePerDay = expense / extras.elapsedDays.coerceAtLeast(1),
            comparison = extras.comparison,
            healthScore = health?.score,
            healthLabel = health?.label.orEmpty(),
            advice = health?.advice.orEmpty(),
            trend = extras.trend,
            expenseCategories = categories(TransactionType.EXPENSE),
            incomeCategories = categories(TransactionType.INCOME),
            biggest = biggest,
            assets = assets.map { PdfAsset(it.name, it.type.label, it.balance) },
            debts = debts,
            days = days
        )
    }

    private fun createShareIntent(context: Context, file: File, mimeType: String, title: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(share, title)
    }
}
