package com.cublink.dompetku.ui.screens

import com.cublink.dompetku.util.Debt
import com.cublink.dompetku.data.local.entity.AssetEntity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.components.HealthScoreCard
import com.cublink.dompetku.ui.theme.ExpenseRed
import com.cublink.dompetku.ui.theme.IncomeGreen
import com.cublink.dompetku.util.CurrencyFormatter
import java.util.Calendar

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulan Ini"),
    ALL("Semua")
}

private val chartPalette = listOf(
    Color(0xFF10B981),
    Color(0xFF3B82F6),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFFEF4444),
    Color(0xFF14B8A6)
)

@Composable
fun ReportsScreen(
    transactions: List<TransactionWithDetails>,
    assets: List<AssetEntity>,
    onExportPdf: (String, List<TransactionWithDetails>) -> Unit,
    onExportCsv: (String, List<TransactionWithDetails>) -> Unit
) {
    var period by remember { mutableStateOf(ReportPeriod.MONTH) }

    val startMs = remember(period) {
        val cal = Calendar.getInstance()
        when (period) {
            ReportPeriod.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.timeInMillis
            }
            ReportPeriod.WEEK -> System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            ReportPeriod.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.timeInMillis
            }
            ReportPeriod.ALL -> 0L
        }
    }

    val filtered = remember(transactions, startMs) {
        transactions.filter { it.transaction.timestamp >= startMs }
    }

    val debtIds = Debt.ids(assets)
    val debtPaid = filtered.filter { Debt.isPayment(it.transaction, debtIds) }.sumOf { it.transaction.amount }

    val totalIncome = filtered.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    val totalExpense = filtered.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }

    val expenseByCategory = remember(filtered) {
        filtered.filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.category?.name ?: "Lainnya" }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amount } }
            .entries
            .sortedByDescending { it.value }
    }

    val animProgress by animateFloatAsState(
        targetValue = if (expenseByCategory.isNotEmpty()) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "donutAnim"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                "Laporan Keuangan",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        item {
            HealthScoreCard(transactions, debtIds)
        }

        if (debtIds.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Bayar hutang · ${period.label}", style = MaterialTheme.typography.labelMedium)
                        Text(
                            CurrencyFormatter.formatRupiah(debtPaid),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text("Tidak termasuk angka pengeluaran.", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onExportPdf(period.label, filtered) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
                OutlinedButton(
                    onClick = { onExportCsv(period.label, filtered) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Pemasukan", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyFormatter.formatRupiah(totalIncome),
                            fontWeight = FontWeight.Bold,
                            color = IncomeGreen
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Pengeluaran", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyFormatter.formatRupiah(totalExpense),
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Selisih Bersih", fontWeight = FontWeight.SemiBold)
                        val net = totalIncome - totalExpense
                        Text(
                            CurrencyFormatter.formatRupiah(net),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (net >= 0) IncomeGreen else ExpenseRed
                        )
                    }
                }
            }
        }

        if (expenseByCategory.isNotEmpty() && totalExpense > 0L) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Distribusi Pengeluaran",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier.size(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                var startAngle = -90f
                                expenseByCategory.forEachIndexed { idx, entry ->
                                    val sweep = (entry.value.toFloat() / totalExpense.toFloat()) * 360f * animProgress
                                    drawArc(
                                        color = chartPalette[idx % chartPalette.size],
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = 36f, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Keluar", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    CurrencyFormatter.formatRupiah(totalExpense),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            items(expenseByCategory.withIndex().toList(), key = { it.value.key }) { indexed ->
                val idx = indexed.index
                val (catName, amount) = indexed.value
                val pct = if (totalExpense > 0) amount.toFloat() / totalExpense.toFloat() else 0f
                val color = chartPalette[idx % chartPalette.size]

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(catName, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "${CurrencyFormatter.formatRupiah(amount)} (${(pct * 100).toInt()}%)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { pct * animProgress },
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}
