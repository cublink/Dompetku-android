package com.cublink.dompetku.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream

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
        transactions: List<TransactionWithDetails>
    ): Intent {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "Laporan_Dompetku_${System.currentTimeMillis()}.pdf")

        val totalIncome = transactions.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
        val totalExpense = transactions.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
        val totalBalance = assets.sumOf { it.balance }

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#065F46")
            textSize = 20f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = 48f
        canvas.drawText("LAPORAN KEUANGAN DOMPETKU", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("Periode: $periodLabel  |  Dicetak: ${CurrencyFormatter.formatDateTime(System.currentTimeMillis())}", 40f, y, subtitlePaint)
        y += 16f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 22f

        canvas.drawText("Ringkasan", 40f, y, headerPaint)
        y += 18f
        canvas.drawText("Total Pemasukan : ${CurrencyFormatter.formatRupiah(totalIncome)}", 40f, y, bodyPaint)
        y += 15f
        canvas.drawText("Total Pengeluaran : ${CurrencyFormatter.formatRupiah(totalExpense)}", 40f, y, bodyPaint)
        y += 15f
        canvas.drawText("Selisih Bersih : ${CurrencyFormatter.formatRupiah(totalIncome - totalExpense)}", 40f, y, bodyPaint)
        y += 15f
        canvas.drawText("Total Saldo Aset Saat Ini : ${CurrencyFormatter.formatRupiah(totalBalance)}", 40f, y, headerPaint)
        y += 24f

        canvas.drawText("Daftar Transaksi", 40f, y, headerPaint)
        y += 14f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 16f

        transactions.forEach { item ->
            if (y > pageHeight - 50) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val tx = item.transaction
            val sign = when (tx.type) {
                TransactionType.INCOME -> "+"
                TransactionType.EXPENSE -> "-"
                TransactionType.TRANSFER -> "Transfer "
                TransactionType.ADJUSTMENT -> "Penyesuaian "
            }
            val dt = CurrencyFormatter.formatDateTime(tx.timestamp)
            val cat = item.category?.name ?: if (tx.type == TransactionType.TRANSFER) tx.note else "Lainnya"
            val asset = item.asset?.name ?: "-"
            val line1 = "$dt  |  $cat ($asset)  |  $sign${CurrencyFormatter.formatRupiah(tx.amount)}"
            canvas.drawText(line1.take(88), 40f, y, bodyPaint)
            y += 13f
            if (tx.note.isNotBlank()) {
                canvas.drawText("   Catatan: ${tx.note}".take(88), 40f, y, subtitlePaint)
                y += 13f
            }
            y += 4f
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        return createShareIntent(context, file, "application/pdf", "Export PDF Laporan Dompetku")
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
