package com.cublink.dompetku.ui.components

import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.Debt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.ui.theme.ExpenseRed
import com.cublink.dompetku.ui.theme.IncomeGreen
import com.cublink.dompetku.util.BalancePrivacy
import com.cublink.dompetku.util.CashFlow
import com.cublink.dompetku.util.FinancialHealth

private val Amber = Color(0xFFF59E0B)
private val amountPattern = Regex("Rp[\\s\\u00A0]*\\d[\\d.]*\\d|Rp[\\s\\u00A0]*\\d")

@Composable
fun HealthScoreCard(
    transactions: List<TransactionWithDetails>,
    debtIds: Set<Long>,
    periodLabel: String,
    provisional: Boolean
) {
    val report = remember(transactions, debtIds) {
        val flows = transactions.map {
            // Bayar hutang bukan pengeluaran di laporan, tapi tetap dihitung sebagai cicilan di skor
            if (Debt.isPayment(it.transaction, debtIds)) {
                CashFlow(TransactionType.EXPENSE, it.transaction.amount, "Cicilan", it.transaction.note)
            } else {
                CashFlow(it.transaction.type, it.transaction.amount, it.category?.name ?: "Lainnya", it.transaction.note)
            }
        }
        FinancialHealth.evaluate(flows)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Skor Kesehatan Keuangan",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(periodLabel, style = MaterialTheme.typography.labelMedium)
            if (provisional && report != null) {
                Text(
                    "Skor sementara: periodenya belum selesai, angkanya masih akan berubah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber
                )
            }

            if (report == null) {
                Text(
                    "Belum ada pemasukan di periode ini, jadi skor belum bisa dihitung. " +
                        "Catat pemasukan atau pilih periode sebelumnya di atas.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                val color = when {
                    report.score >= 80 -> IncomeGreen
                    report.score >= 40 -> Amber
                    else -> ExpenseRed
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${report.score}",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = color
                    )
                    Text("/ 100 · ${report.label}", color = color, modifier = Modifier.padding(bottom = 8.dp))
                }
                RatioRow("Pengeluaran (tanpa cicilan)", report.expenseRatio, "ideal ≤ 70%", report.expenseRatio <= 0.7)
                RatioRow("Tabungan (sisa uang)", report.savingRatio, "ideal ≥ 20%", report.savingRatio >= 0.2)
                RatioRow("Cicilan utang", report.debtRatio, "ideal ≤ 30%", report.debtRatio <= 0.3)

                Text("Rekomendasi", fontWeight = FontWeight.SemiBold)
                report.advice.forEach {
                    val text = if (BalancePrivacy.hidden) it.replace(amountPattern, "Rp ••••••") else it
                    Text("• $text", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun RatioRow(title: String, ratio: Double, target: String, good: Boolean) {
    val color = if (good) IncomeGreen else ExpenseRed
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text("${Math.round(ratio * 100)}%", fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { ratio.toFloat().coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth().height(5.dp)
        )
        Text(target, style = MaterialTheme.typography.labelSmall)
    }
}
