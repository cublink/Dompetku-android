package com.cublink.dompetku.ui.screens

import com.cublink.dompetku.service.PdfExtras
import com.cublink.dompetku.service.PdfTrend
import com.cublink.dompetku.ui.theme.ChartExpense
import com.cublink.dompetku.ui.theme.ChartIncome
import com.cublink.dompetku.ui.theme.chartColor
import com.cublink.dompetku.util.wholePercents
import com.cublink.dompetku.util.BudgetPlan
import com.cublink.dompetku.util.BudgetMath
import com.cublink.dompetku.data.local.entity.TransactionEntity
import androidx.compose.foundation.lazy.LazyListScope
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
    SALARY("Periode Gaji"),
    CALENDAR("Bulan Kalender"),
    ALL("Semua")
}

@Composable
fun ReportsScreen(
    transactions: List<TransactionWithDetails>,
    assets: List<AssetEntity>,
    plan: BudgetPlan,
    onEditTransaction: (TransactionEntity) -> Unit,
    onExportPdf: (String, List<TransactionWithDetails>, PdfExtras) -> Unit,
    onExportCsv: (String, List<TransactionWithDetails>) -> Unit
) {
    var period by remember { mutableStateOf(ReportPeriod.SALARY) }
    var offset by remember { mutableIntStateOf(0) }
    var openCategory by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { BalancePrivacy.load(context) }

    val now = System.currentTimeMillis()
    val salaryTimes = transactions.filter {
        it.transaction.type == TransactionType.INCOME &&
            it.category?.name?.trim().equals(BudgetMath.SALARY_CATEGORY, ignoreCase = true)
    }.map { it.transaction.timestamp }

    fun rangeAt(index: Int): LongRange = if (period == ReportPeriod.SALARY) {
        val p = BudgetMath.period(now, salaryTimes, plan.payday, plan.corrections, index)
        p.start until p.end
    } else ReportMath.monthRange(index, now)

    fun labelOf(range: LongRange): String = if (period == ReportPeriod.SALARY) {
        "${shortDay(range.first)} – ${fullDay(range.last)}"
    } else monthFormat().format(Date(range.first))

    val range: LongRange = if (period == ReportPeriod.ALL) 0L..Long.MAX_VALUE else rangeAt(offset)
    val periodLabel = if (period == ReportPeriod.ALL) period.label else labelOf(range)
    val ongoing = period != ReportPeriod.ALL && offset == 0

    val filtered = remember(transactions, range.first, range.last) {
        transactions.filter { it.transaction.timestamp in range }
    }

    val debtIds = Debt.ids(assets)
    val debtPaid = filtered.filter { Debt.isPayment(it.transaction, debtIds) }.sumOf { it.transaction.amount }
    val disbursed = filtered
        .filter { Debt.label(it.transaction, debtIds) == Debt.DISBURSEMENT }
        .sumOf { it.transaction.amount }

    val totalIncome = filtered.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    val totalExpense = filtered.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }

    val expenseByCategory = remember(filtered) { byCategory(filtered, TransactionType.EXPENSE) }
    val incomeByCategory = remember(filtered) { byCategory(filtered, TransactionType.INCOME) }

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
                        onClick = {
                            period = p
                            offset = 0
                            openCategory = null
                        },
                        label = { Text(p.label) }
                    )
                }
            }
            if (period != ReportPeriod.ALL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { offset-- }) { Text("‹", style = MaterialTheme.typography.titleLarge) }
                    Text(periodLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    TextButton(onClick = { offset++ }, enabled = offset < 0) {
                        Text("›", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = { BalancePrivacy.toggle(context) }) {
                    Text(if (BalancePrivacy.hidden) "Tampilkan angka" else "Sembunyikan angka")
                }
            }
        }

        item {
            ReportCard("Ringkasan") {
                val left = totalIncome - totalExpense - debtPaid + disbursed
                MoneyRow("Pemasukan", money(totalIncome), IncomeGreen)
                MoneyRow("Pengeluaran", money(totalExpense), ExpenseRed)
                if (debtIds.isNotEmpty()) MoneyRow("Bayar hutang", money(debtPaid))
                if (disbursed > 0L) MoneyRow("Pencairan pinjaman", money(disbursed))
                HorizontalDivider()
                MoneyRow("Sisa uang", money(left), if (left >= 0) IncomeGreen else ExpenseRed, bold = true)
                if (period == ReportPeriod.SALARY && totalIncome == 0L) {
                    Text(
                        "Belum ada pemasukan di periode ini. Catat gaji dengan kategori Gaji.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        if (period != ReportPeriod.ALL) {
            item {
                ReportCard("Dibanding periode lalu") {
                    val (current, previous) = ReportMath.compareRanges(range, rangeAt(offset - 1), ongoing, now)
                    PeriodComparison(
                        transactions, current, previous,
                        labelOf(rangeAt(offset - 1)),
                        if (ongoing) ReportMath.elapsedDays(range.first, now) else null
                    )
                }
            }
        }

        item {
            val selected = if (period == ReportPeriod.ALL) 0 else offset
            ReportCard(if (period == ReportPeriod.SALARY) "Grafik 6 Periode" else "Grafik 6 Bulan") {
                SixPeriodChart(
                    transactions = transactions,
                    selected = selected,
                    rangeAt = { rangeAt(it) },
                    // Periode gaji dinamai menurut bulan tempat ia berakhir
                    nameOf = {
                        SimpleDateFormat("MMM", Locale("id", "ID"))
                            .format(Date(if (period == ReportPeriod.SALARY) it.last else it.first))
                    }
                ) { index ->
                    if (period == ReportPeriod.ALL) period = ReportPeriod.CALENDAR
                    offset = index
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
                                    val sweep = (entry.second.toFloat() / totalExpense.toFloat()) * 360f * animProgress
                                    drawArc(
                                        color = chartColor(idx),
                                        startAngle = startAngle,
                                        // Celah tipis antar potongan supaya batasnya jelas
                                        sweepAngle = if (expenseByCategory.size > 1) maxOf(0.5f, sweep - 2f) else sweep,
                                        useCenter = false,
                                        style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Keluar", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    money(totalExpense),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            categoryItems("out", expenseByCategory, filtered, TransactionType.EXPENSE,
                animProgress, openCategory, { openCategory = it }, onEditTransaction)
        }

        if (incomeByCategory.isNotEmpty() && totalIncome > 0L) {
            item {
                Text("Pemasukan per Kategori", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            categoryItems("in", incomeByCategory, filtered, TransactionType.INCOME,
                1f, openCategory, { openCategory = it }, onEditTransaction)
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

        item {
            val active = assets.filterNot { it.archived }
            val owned = active.filter { it.type != AssetType.DEBT }.sumOf { it.balance }
            val owed = -active.filter { it.type == AssetType.DEBT }.sumOf { it.balance }
            ReportCard("Posisi Kekayaan · saat ini") {
                MoneyRow("Aset", money(owned), IncomeGreen)
                MoneyRow("Hutang", money(owed), ExpenseRed)
                HorizontalDivider()
                MoneyRow(
                    "Kekayaan bersih",
                    money(owned - owed),
                    if (owned - owed >= 0) IncomeGreen else ExpenseRed,
                    bold = true
                )
            }
        }

        item {
            HealthScoreCard(filtered, debtIds, periodLabel, ongoing)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val end = if (period == ReportPeriod.ALL) 0 else offset
                        // "Semua" tetap menampilkan tren 6 bulan kalender terakhir
                        val trend = (end - 5..end).map { index ->
                            val r = if (period == ReportPeriod.ALL) ReportMath.monthRange(index, now) else rangeAt(index)
                            fun sum(type: TransactionType) = transactions.filter {
                                it.transaction.type == type && it.transaction.timestamp in r
                            }.sumOf { it.transaction.amount }
                            PdfTrend(
                                SimpleDateFormat("MMM", Locale("id", "ID"))
                                    .format(Date(if (period == ReportPeriod.SALARY) r.last else r.first)),
                                sum(TransactionType.INCOME),
                                sum(TransactionType.EXPENSE)
                            )
                        }
                        val comparison = if (period == ReportPeriod.ALL) null else {
                            val (current, previous) =
                                ReportMath.compareRanges(range, rangeAt(offset - 1), ongoing, now)
                            fun spent(r: LongRange) = transactions.filter {
                                it.transaction.type == TransactionType.EXPENSE && it.transaction.timestamp in r
                            }.sumOf { it.transaction.amount }
                            val before = spent(previous)
                            val diff = spent(current) - before
                            val same = if (ongoing) " (sama-sama ${ReportMath.elapsedDays(range.first, now)} hari pertama)" else ""
                            if (before == 0L) null else
                                "Pengeluaran ${if (diff > 0) "naik" else "turun"} " +
                                    "${Math.round(kotlin.math.abs(diff) * 100.0 / before)}% " +
                                    "(${CurrencyFormatter.formatRupiah(kotlin.math.abs(diff))}) dibanding " +
                                    "${labelOf(rangeAt(offset - 1))}$same."
                        }
                        val first = filtered.minOfOrNull { it.transaction.timestamp } ?: now
                        val days = when {
                            period == ReportPeriod.ALL -> ReportMath.elapsedDays(first, now)
                            ongoing -> ReportMath.elapsedDays(range.first, now)
                            else -> Math.round((range.last + 1 - range.first) / 86_400_000.0).toInt()
                        }
                        onExportPdf(periodLabel, filtered, PdfExtras(trend, comparison, days))
                    },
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
private fun PeriodComparison(
    transactions: List<TransactionWithDetails>,
    currentRange: LongRange,
    previousRange: LongRange,
    previousLabel: String,
    days: Int?
) {
    fun expensesIn(range: LongRange) = transactions.filter {
        it.transaction.type == TransactionType.EXPENSE && it.transaction.timestamp in range
    }
    val current = expensesIn(currentRange)
    val previous = expensesIn(previousRange)
    val currentTotal = current.sumOf { it.transaction.amount }
    val previousTotal = previous.sumOf { it.transaction.amount }

    Text(
        previousLabel + if (days != null) " · sama-sama $days hari pertama" else "",
        style = MaterialTheme.typography.labelMedium
    )
    if (previousTotal == 0L) {
        Text("Belum ada pengeluaran di periode pembanding.", style = MaterialTheme.typography.bodySmall)
        return
    }

    val diff = currentTotal - previousTotal
    val percent = Math.round(kotlin.math.abs(diff) * 100.0 / previousTotal)
    Text(
        when {
            diff > 0 -> "Pengeluaran naik $percent% (+${money(diff)})"
            diff < 0 -> "Pengeluaran turun $percent% (${money(diff)})"
            else -> "Pengeluaran sama persis"
        },
        color = if (diff > 0) ExpenseRed else IncomeGreen,
        fontWeight = FontWeight.Bold
    )

    val before = byCategory(previous, TransactionType.EXPENSE).toMap()
    val rise = byCategory(current, TransactionType.EXPENSE)
        .map { (name, amount) -> name to amount - (before[name] ?: 0L) }
        .maxByOrNull { it.second }
    if (rise != null && rise.second > 0L) {
        Text(
            "Kenaikan terbesar: ${rise.first} (+${money(rise.second)})",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private fun byCategory(list: List<TransactionWithDetails>, type: TransactionType): List<Pair<String, Long>> =
    list.filter { it.transaction.type == type }
        .groupBy { it.category?.name ?: "Lainnya" }
        .map { (name, items) -> name to items.sumOf { it.transaction.amount } }
        .sortedByDescending { it.second }

/** Semua nominal di Laporan lewat sini supaya bisa disembunyikan sekaligus. */
private fun money(value: Long): String =
    if (BalancePrivacy.hidden) "Rp ••••••" else CurrencyFormatter.formatRupiah(value)

private fun shortDay(time: Long) = SimpleDateFormat("d MMM", Locale("id", "ID")).format(Date(time))

private fun fullDay(time: Long) = SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(Date(time))

/** Satu kartu per kategori; ketuk untuk membuka transaksinya, ketuk transaksi untuk mengedit. */
private fun LazyListScope.categoryItems(
    keyPrefix: String,
    categories: List<Pair<String, Long>>,
    transactions: List<TransactionWithDetails>,
    type: TransactionType,
    progress: Float,
    openCategory: String?,
    onToggle: (String?) -> Unit,
    onEdit: (TransactionEntity) -> Unit
) {
    val total = categories.sumOf { it.second }
    val percents = wholePercents(categories.map { it.second })
    items(categories.withIndex().toList(), key = { "$keyPrefix:${it.value.first}" }) { indexed ->
        val (name, amount) = indexed.value
        val color = chartColor(indexed.index)
        val key = "$keyPrefix:$name"
        val open = openCategory == key

        Card(
            onClick = { onToggle(if (open) null else key) },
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
                        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(8.dp))
                        Text(name, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${money(amount)} (${percents[indexed.index]}%)", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (total > 0L) amount.toFloat() / total * progress else 0f },
                    color = color,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(6.dp))
                val items = transactions.filter {
                    it.transaction.type == type && (it.category?.name ?: "Lainnya") == name
                }.sortedByDescending { it.transaction.timestamp }
                Text(
                    if (open) "Tutup ▴" else "${items.size} transaksi ▾",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (open) {
                    items.forEach { item -> CategoryTransactionRow(item) { onEdit(item.transaction) } }
                }
            }
        }
    }
}

@Composable
private fun CategoryTransactionRow(item: TransactionWithDetails, onClick: () -> Unit) {
    val tx = item.transaction
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Spacer(Modifier.height(2.dp))
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    tx.note.ifBlank { item.category?.name ?: "Lainnya" },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${CurrencyFormatter.formatDateTime(tx.timestamp)} · ${if (tx.type == TransactionType.INCOME) "Ke" else "Dari"}: ${item.asset?.name ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(money(tx.amount), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SixPeriodChart(
    transactions: List<TransactionWithDetails>,
    selected: Int,
    rangeAt: (Int) -> LongRange,
    nameOf: (LongRange) -> String,
    onSelect: (Int) -> Unit
) {
    // Jendela diam di 6 periode terakhir; baru bergeser kalau yang dipilih lebih lama dari itu
    val last = if (selected >= -5) 0 else selected
    val months = (last - 5..last).map { offset ->
        val range = rangeAt(offset)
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
        LegendItem("Pemasukan", ChartIncome)
        LegendItem("Pengeluaran", ChartExpense)
    }
    Text(
        "Tertinggi ${money(if (highest == 1L) 0L else highest)}",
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
                    ChartBar(income.toFloat() / highest, ChartIncome)
                    ChartBar(expense.toFloat() / highest, ChartExpense)
                }
                Text(
                    nameOf(rangeAt(offset)),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else null
                )
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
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
            "Terbayar ${money(progress.paid)} · " +
                "sisa ${money(progress.remaining)}",
            style = MaterialTheme.typography.bodySmall
        )
        if (progress.remaining > 0L) {
            val estimate = when {
                progress.paid == 0L -> "Belum ada pembayaran, perkiraan lunas belum bisa dihitung."
                progress.payoffAt == null -> "Dengan laju sekarang, lunasnya masih lebih dari 50 tahun."
                else -> "Rata-rata ${money(progress.averagePerMonth)}/bulan · " +
                    "perkiraan lunas ${monthFormat().format(Date(progress.payoffAt))}"
            }
            Text(estimate, style = MaterialTheme.typography.bodySmall)
        }
    }
}
