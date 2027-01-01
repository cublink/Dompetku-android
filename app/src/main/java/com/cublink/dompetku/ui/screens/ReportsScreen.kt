package com.cublink.dompetku.ui.screens

import com.cublink.dompetku.ui.components.ScreenTitle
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
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.util.BalancePrivacy
import com.cublink.dompetku.util.ReportMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulanan"),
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
    var monthOffset by remember { mutableIntStateOf(0) }
    var openCategory by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { BalancePrivacy.load(context) }

    val now = System.currentTimeMillis()
    val monthRange = ReportMath.monthRange(monthOffset, now)
    val monthName = monthFormat().format(Date(monthRange.first))
    val range: LongRange = when (period) {
        ReportPeriod.TODAY -> Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis..Long.MAX_VALUE
        ReportPeriod.WEEK -> (now - 7L * 24 * 60 * 60 * 1000)..Long.MAX_VALUE
        ReportPeriod.MONTH -> monthRange
        ReportPeriod.ALL -> 0L..Long.MAX_VALUE
    }
    val periodLabel = if (period == ReportPeriod.MONTH) monthName else period.label

    // Rentang WEEK bergeser tiap milidetik, jadi kuncinya periode dan bulan, bukan rentangnya
    val filtered = remember(transactions, period, monthRange.first) {
        transactions.filter { it.transaction.timestamp in range }
    }

    val debtIds = Debt.ids(assets)
    val debtPaid = filtered.filter { Debt.isPayment(it.transaction, debtIds) }.sumOf { it.transaction.amount }
    val disbursed = filtered
        .filter { Debt.label(it.transaction, debtIds) == Debt.DISBURSEMENT }
        .sumOf { it.transaction.amount }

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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitle("Laporan Keuangan")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        if (period == ReportPeriod.MONTH) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { monthOffset-- }) { Text("‹", style = MaterialTheme.typography.titleLarge) }
                    Text(monthName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    TextButton(onClick = { monthOffset++ }, enabled = monthOffset < 0) {
                        Text("›", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        item {
            ReportCard("Arus Uang · $periodLabel") {
                val surplus = totalIncome - totalExpense
                MoneyRow("Pemasukan", CurrencyFormatter.formatRupiah(totalIncome), IncomeGreen)
                MoneyRow("Pengeluaran", CurrencyFormatter.formatRupiah(totalExpense), ExpenseRed)
                MoneyRow(
                    if (surplus >= 0) "Surplus" else "Defisit",
                    CurrencyFormatter.formatRupiah(surplus),
                    if (surplus >= 0) IncomeGreen else ExpenseRed,
                    bold = true
                )
                if (debtIds.isNotEmpty()) {
                    val net = surplus - debtPaid + disbursed
                    HorizontalDivider()
                    MoneyRow("Bayar pokok hutang", CurrencyFormatter.formatRupiah(-debtPaid))
                    MoneyRow("Pencairan pinjaman", CurrencyFormatter.formatRupiah(disbursed))
                    MoneyRow(
                        "Sisa uang bersih",
                        CurrencyFormatter.formatRupiah(net),
                        if (net >= 0) IncomeGreen else ExpenseRed,
                        bold = true
                    )
                }
                if (period == ReportPeriod.MONTH) {
                    HorizontalDivider()
                    MonthComparison(transactions, monthOffset, now)
                }
            }
        }

        item {
            val selected = if (period == ReportPeriod.MONTH) monthOffset else 0
            ReportCard("Grafik 6 Bulan") {
                SixMonthChart(transactions, selected, now) { offset ->
                    period = ReportPeriod.MONTH
                    monthOffset = offset
                }
            }
        }

        item {
            val active = assets.filterNot { it.archived }
            val owned = active.filter { it.type != AssetType.DEBT }.sumOf { it.balance }
            val owed = -active.filter { it.type == AssetType.DEBT }.sumOf { it.balance }
            fun money(value: Long) =
                if (BalancePrivacy.hidden) "Rp ••••••" else CurrencyFormatter.formatRupiah(value)

            ReportCard("Posisi Kekayaan · saat ini", onClick = { BalancePrivacy.toggle(context) }) {
                MoneyRow("Aset", money(owned), IncomeGreen)
                MoneyRow("Hutang", money(owed), ExpenseRed)
                HorizontalDivider()
                MoneyRow(
                    "Kekayaan bersih",
                    money(owned - owed),
                    if (owned - owed >= 0) IncomeGreen else ExpenseRed,
                    bold = true
                )
                Text(
                    if (BalancePrivacy.hidden) "Ketuk untuk menampilkan" else "Ketuk untuk menyembunyikan",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        val debts = assets.filter { it.type == AssetType.DEBT && !it.archived }.mapNotNull { asset ->
            val payments = transactions
                .filter { Debt.isPayment(it.transaction, debtIds) && it.transaction.toAssetId == asset.id }
                .map { it.transaction.timestamp to it.transaction.amount }
            val progress = ReportMath.debtProgress(asset.balance, payments, now)
            if (progress.remaining == 0L && progress.paid == 0L) null else asset to progress
        }
        if (debts.isNotEmpty()) {
            item {
                ReportCard("Progres Lunas Hutang") {
                    debts.forEach { (asset, progress) ->
                        DebtProgressRow(asset.name, progress)
                    }
                    Text(
                        "Dihitung dari pembayaran yang tercatat di aplikasi.",
                        style = MaterialTheme.typography.labelSmall
                    )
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

            val percents = wholePercents(expenseByCategory.map { it.value })
            items(expenseByCategory.withIndex().toList(), key = { it.value.key }) { indexed ->
                val idx = indexed.index
                val (catName, amount) = indexed.value
                val pct = if (totalExpense > 0) amount.toFloat() / totalExpense.toFloat() else 0f
                val color = chartPalette[idx % chartPalette.size]

                val open = openCategory == catName

                Card(
                    onClick = { openCategory = if (open) null else catName },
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
                                "${CurrencyFormatter.formatRupiah(amount)} (${percents[idx]}%)",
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
                        Spacer(Modifier.height(6.dp))
                        val items = filtered.filter {
                            it.transaction.type == TransactionType.EXPENSE &&
                                (it.category?.name ?: "Lainnya") == catName
                        }.sortedByDescending { it.transaction.timestamp }
                        Text(
                            if (open) "Tutup ▴" else "${items.size} transaksi ▾",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (open) {
                            items.forEach { CategoryTransactionRow(it) }
                        }
                    }
                }
            }
        }

        item {
            HealthScoreCard(transactions, debtIds, if (period == ReportPeriod.MONTH) monthOffset else 0)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onExportPdf(periodLabel, filtered) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
                OutlinedButton(
                    onClick = { onExportCsv(periodLabel, filtered) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
        }
    }
}

private fun monthFormat() = SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))

@Composable
private fun ReportCard(title: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            content()
        }
    }
}

@Composable
private fun MoneyRow(label: String, value: String, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            color = if (bold) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bold) FontWeight.SemiBold else null
        )
        Text(value, color = color, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold)
    }
}

@Composable
private fun MonthComparison(transactions: List<TransactionWithDetails>, monthOffset: Int, now: Long) {
    val (currentRange, previousRange) = ReportMath.compareRanges(monthOffset, now)
    fun expensesIn(range: LongRange) = transactions.filter {
        it.transaction.type == TransactionType.EXPENSE && it.transaction.timestamp in range
    }
    val current = expensesIn(currentRange)
    val previous = expensesIn(previousRange)
    val currentTotal = current.sumOf { it.transaction.amount }
    val previousTotal = previous.sumOf { it.transaction.amount }
    val until = if (monthOffset == 0) {
        " (s.d. tanggal ${Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_MONTH)})"
    } else ""

    Text(
        "Dibanding ${monthFormat().format(Date(previousRange.first))}$until",
        style = MaterialTheme.typography.labelMedium
    )
    if (previousTotal == 0L) {
        Text(
            "Belum ada pengeluaran di periode pembanding.",
            style = MaterialTheme.typography.bodySmall
        )
        return
    }

    val diff = currentTotal - previousTotal
    val percent = Math.round(kotlin.math.abs(diff) * 100.0 / previousTotal)
    Text(
        when {
            diff > 0 -> "Pengeluaran naik $percent% (+${CurrencyFormatter.formatRupiah(diff)})"
            diff < 0 -> "Pengeluaran turun $percent% (${CurrencyFormatter.formatRupiah(diff)})"
            else -> "Pengeluaran sama persis"
        },
        color = if (diff > 0) ExpenseRed else IncomeGreen,
        fontWeight = FontWeight.Bold
    )

    fun byCategory(list: List<TransactionWithDetails>) = list
        .groupBy { it.category?.name ?: "Lainnya" }
        .mapValues { (_, items) -> items.sumOf { it.transaction.amount } }
    val before = byCategory(previous)
    val rise = byCategory(current)
        .mapValues { (name, amount) -> amount - (before[name] ?: 0L) }
        .maxByOrNull { it.value }
    if (rise != null && rise.value > 0L) {
        Text(
            "Kenaikan terbesar: ${rise.key} (+${CurrencyFormatter.formatRupiah(rise.value)})",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun CategoryTransactionRow(item: TransactionWithDetails) {
    val tx = item.transaction
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.height(2.dp))
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    tx.note.ifBlank { item.category?.name ?: "Lainnya" },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${CurrencyFormatter.formatDateTime(tx.timestamp)} · Dari: ${item.asset?.name ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(CurrencyFormatter.formatRupiah(tx.amount), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SixMonthChart(
    transactions: List<TransactionWithDetails>,
    selected: Int,
    now: Long,
    onSelect: (Int) -> Unit
) {
    // Jendela diam di 6 bulan terakhir; baru bergeser kalau bulan yang dipilih lebih lama dari itu
    val last = if (selected >= -5) 0 else selected
    val months = (last - 5..last).map { offset ->
        val range = ReportMath.monthRange(offset, now)
        var income = 0L
        var expense = 0L
        transactions.forEach {
            val tx = it.transaction
            if (tx.timestamp in range) {
                if (tx.type == TransactionType.INCOME) income += tx.amount
                if (tx.type == TransactionType.EXPENSE) expense += tx.amount
            }
        }
        Triple(offset, income, expense)
    }
    val highest = maxOf(1L, months.maxOf { maxOf(it.second, it.third) })

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("■ Pemasukan", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
        Text("■ Pengeluaran", style = MaterialTheme.typography.labelSmall, color = ExpenseRed)
    }
    Text(
        "Tertinggi ${CurrencyFormatter.formatRupiah(if (highest == 1L) 0L else highest)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        months.forEach { (offset, income, expense) ->
            val isSelected = offset == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    )
                    .clickable { onSelect(offset) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.height(110.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    ChartBar(income.toFloat() / highest, IncomeGreen)
                    ChartBar(expense.toFloat() / highest, ExpenseRed)
                }
                Text(
                    SimpleDateFormat("MMM", Locale("id", "ID"))
                        .format(Date(ReportMath.monthRange(offset, now).first)),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else null
                )
            }
        }
    }
}

@Composable
private fun ChartBar(fraction: Float, color: Color) {
    // Nilai kecil tetap diberi tinggi minimal supaya kelihatan ada transaksinya
    val height = if (fraction <= 0f) 0.dp else maxOf(3.dp, 110.dp * fraction)
    Box(
        Modifier
            .width(10.dp)
            .height(height)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .background(color)
    )
}

@Composable
private fun DebtProgressRow(name: String, progress: ReportMath.DebtProgress) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, fontWeight = FontWeight.SemiBold)
            Text(
                if (progress.remaining == 0L) "Lunas" else "${progress.percent}%",
                fontWeight = FontWeight.Bold,
                color = IncomeGreen
            )
        }
        LinearProgressIndicator(
            progress = { if (progress.remaining == 0L) 1f else progress.percent / 100f },
            color = IncomeGreen,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
        )
        Text(
            "Terbayar ${CurrencyFormatter.formatRupiah(progress.paid)} · " +
                "sisa ${CurrencyFormatter.formatRupiah(progress.remaining)}",
            style = MaterialTheme.typography.bodySmall
        )
        if (progress.remaining > 0L) {
            val estimate = when {
                progress.paid == 0L -> "Belum ada pembayaran, perkiraan lunas belum bisa dihitung."
                progress.payoffAt == null -> "Dengan laju sekarang, lunasnya masih lebih dari 50 tahun."
                else -> "Rata-rata ${CurrencyFormatter.formatRupiah(progress.averagePerMonth)}/bulan · " +
                    "perkiraan lunas ${monthFormat().format(Date(progress.payoffAt))}"
            }
            Text(estimate, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Persen bulat yang jumlahnya selalu 100: sisa pembagian diberikan ke pecahan terbesar. */
private fun wholePercents(amounts: List<Long>): List<Int> {
    val total = amounts.sum()
    if (total <= 0L) return List(amounts.size) { 0 }
    val percents = amounts.map { (it * 100 / total).toInt() }.toMutableList()
    amounts.indices
        .sortedByDescending { amounts[it] * 100 % total }
        .take(100 - percents.sum())
        .forEach { percents[it]++ }
    return percents
}
