package com.cublink.dompetku.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.style.TextAlign
import com.cublink.dompetku.ui.components.ScreenTitle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.util.BudgetData
import com.cublink.dompetku.util.BudgetPlan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BudgetScreen(
    monthlyBudget: Long,
    plan: BudgetPlan,
    assets: List<AssetEntity>,
    categories: List<CategoryEntity>,
    transactions: List<TransactionWithDetails>,
    onSaveBudget: (Long) -> Unit,
    onSavePlan: (BudgetPlan) -> Unit,
    onSaveCategoryBudget: (Long, Long) -> Unit
) {
    val status = BudgetData.status(plan, monthlyBudget, assets, transactions)
    val period = status.period
    val monthExpenses = transactions.filter {
        it.transaction.timestamp in period && it.transaction.type == TransactionType.EXPENSE
    }
    var editingPlan by remember { mutableStateOf(false) }

    val expenseCategories = remember(categories) {
        categories.filter { it.type == TransactionType.EXPENSE }
    }

    val isOver = status.budget > 0L && status.spent > status.budget
    val targetRatio =
        if (status.budget > 0L) (status.spent.toFloat() / status.budget.toFloat()).coerceIn(0f, 1f) else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "budgetProgress"
    )

    var inputBudget by remember(monthlyBudget) {
        mutableStateOf(if (monthlyBudget > 0L) monthlyBudget.toString() else "")
    }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitle("Anggaran")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Periode gaji ${shortDate(period.start)} – ${shortDate(period.end - 1)} · " +
                    "hari ke-${period.dayNumber} dari ${period.totalDays}",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            PlanCard("HARI INI MASIH BOLEH") {
                if (status.budget <= 0L && !status.hasPlan) {
                    Text("Buat rencana dulu supaya jatah harianmu bisa dihitung.", color = PureWhite)
                } else {
                    Text(
                        rupiah(status.todayLeft),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (status.todayLeft < 0L) Warning else PureWhite
                    )
                    val (message, color) = when {
                        isOver -> "Jatah periode ini sudah habis" to Warning
                        status.tooFast -> "Terlalu cepat, rem dulu belanjanya" to Caution
                        else -> "Aman, sesuai laju" to Safe
                    }
                    Text(message, color = color, fontWeight = FontWeight.SemiBold)
                    Bar(animatedProgress, if (isOver) Warning else PureWhite)
                    AmountRow("Terpakai", rupiah(status.spent))
                    AmountRow("Sisa jatah", rupiah(status.remaining))
                    AmountRow("Jatah periode ini", rupiah(status.budget))
                }
            }
        }

        item {
            PlanCard("RENCANA BULANAN") {
                if (status.hasPlan) {
                    AmountRow("Pendapatan tetap", rupiah(plan.fixedIncome))
                    AmountRow("Cicilan hutang", rupiah(-status.installment))
                    AmountRow("Target tabungan (${plan.savingsPercent}%)", rupiah(-status.savingsTarget))
                    if (status.freeShare > 0L) {
                        AmountRow("Bagian bebas pendapatan tidak tetap", rupiah(status.freeShare))
                    }
                    AmountRow("Jatah belanja", rupiah(status.budget), bold = true)
                    if (status.shortfall > 0L) {
                        Text(
                            "Pendapatan tetap kurang ${rupiah(status.shortfall)} untuk cicilan dan " +
                                "tabungan. Turunkan target tabungan atau sertakan pendapatan lain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Warning
                        )
                    }
                } else {
                    Text(
                        "Isi pendapatan tetap. Cicilan dan target tabungan disisihkan dulu, " +
                            "sisanya jadi jatah belanja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
                Button(
                    onClick = { editingPlan = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (status.hasPlan) "Ubah Rencana" else "Buat Rencana", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (status.hasPlan) {
            item {
                PlanCard("TARGET TABUNGAN") {
                    AmountRow("Masih aman", "${rupiah(status.savingsSafe)} dari ${rupiah(status.savingsTarget)}", bold = true)
                    Bar(
                        if (status.savingsTarget > 0L) status.savingsSafe.toFloat() / status.savingsTarget else 0f,
                        Safe
                    )
                    Text(
                        "Target berkurang kalau belanja melewati jatah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    if (status.salaryRecorded) {
                        AmountRow("Sisa uang tercatat periode ini", rupiah(status.cashLeft))
                    } else {
                        Text(
                            "Gaji periode ini belum dicatat (kategori Gaji).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Caution
                        )
                    }
                }
            }

            item {
                PlanCard("PENDAPATAN TIDAK TETAP") {
                    AmountRow("Bersih periode ini", rupiah(status.irregular), bold = true)
                    AmountRow("Dana darurat (${plan.emergencyPercent}%)", rupiah(status.emergencyShare))
                    AmountRow("Tambahan bayar hutang (${plan.debtPercent}%)", rupiah(status.debtShare))
                    AmountRow(
                        "Bebas dipakai (${100 - plan.emergencyPercent - plan.debtPercent}%)",
                        rupiah(status.freeShare)
                    )
                    Text(
                        "Semua pemasukan selain kategori Gaji, dikurangi pengeluaran kategori " +
                            "Operasional Gojek (kalau kamu buat). " +
                            "Ini saran pembagian; uangnya tetap kamu pindahkan sendiri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
            }
        } else {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ATUR ANGGARAN TOTAL",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.sp,
                            color = MutedText
                        )
                    )

                    OutlinedTextField(
                        value = inputBudget,
                        onValueChange = { inputBudget = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Batas Anggaran Bulanan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3_000_000L to "3 Jt", 5_000_000L to "5 Jt", 8_000_000L to "8 Jt", 10_000_000L to "10 Jt").forEach { (valAmt, lbl) ->
                            OutlinedButton(
                                onClick = { inputBudget = valAmt.toString() },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CardBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(lbl, color = PureWhite, fontSize = 12.sp)
                            }
                        }
                    }

                    Button(
                        onClick = { onSaveBudget(inputBudget.toLongOrNull() ?: 0L) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Simpan Anggaran Total", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        }

        item {
            Text(
                text = "ANGGARAN PER KATEGORI",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.4.sp,
                    color = MutedText
                )
            )
        }

        items(expenseCategories, key = { it.id }) { cat ->
            val spentCat = monthExpenses.filter { it.transaction.categoryId == cat.id }.sumOf { it.transaction.amount }
            val limitCat = cat.monthlyBudget
            val ratioCat = if (limitCat > 0L) (spentCat.toFloat() / limitCat.toFloat()).coerceIn(0f, 1f) else 0f
            val overCat = limitCat > 0L && spentCat > limitCat
            val animCat by animateFloatAsState(
                targetValue = ratioCat,
                animationSpec = tween(700, easing = FastOutSlowInEasing),
                label = "catBudget_${cat.id}"
            )

            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingCategory = cat }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cat.name, fontWeight = FontWeight.SemiBold, color = PureWhite)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (limitCat > 0L) CurrencyFormatter.formatRupiah(limitCat) else "Atur Batas",
                                fontSize = 12.sp,
                                color = if (limitCat > 0L) PureWhite else MutedText
                            )
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Edit Anggaran Kategori",
                                tint = MutedText,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(CardBorder)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animCat)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (overCat) Color(0xFFEF4444) else PureWhite)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Terpakai: ${CurrencyFormatter.formatRupiah(spentCat)}",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                        if (limitCat > 0L) {
                            val sisaCat = (limitCat - spentCat).coerceAtLeast(0L)
                            Text(
                                text = if (overCat) "Over ${CurrencyFormatter.formatRupiah(spentCat - limitCat)}" else "Sisa ${CurrencyFormatter.formatRupiah(sisaCat)}",
                                fontSize = 11.sp,
                                color = if (overCat) Color(0xFFEF4444) else PureWhite
                            )
                        }
                    }
                }
            }
        }
    }

    if (editingPlan) {
        PlanDialog(
            plan = plan,
            autoInstallment = BudgetData.autoInstallment(assets, transactions),
            onDismiss = { editingPlan = false },
            onSave = {
                onSavePlan(it)
                editingPlan = false
            }
        )
    }

    editingCategory?.let { cat ->
        var catBudgetStr by remember(cat.id) {
            mutableStateOf(if (cat.monthlyBudget > 0L) cat.monthlyBudget.toString() else "")
        }
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text("Anggaran: ${cat.name}") },
            text = {
                OutlinedTextField(
                    value = catBudgetStr,
                    onValueChange = { catBudgetStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Batas Bulanan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCategoryBudget(cat.id, catBudgetStr.toLongOrNull() ?: 0L)
                    editingCategory = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

private val Warning = Color(0xFFEF4444)
private val Caution = Color(0xFFF59E0B)
private val Safe = Color(0xFF10B981)

private fun rupiah(value: Long) = CurrencyFormatter.formatRupiah(value)

private fun shortDate(time: Long) = SimpleDateFormat("d MMM", Locale("id", "ID")).format(Date(time))

@Composable
private fun PlanCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp, color = MutedText)
            )
            content()
        }
    }
}

@Composable
private fun AmountRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (bold) PureWhite else MutedText
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = PureWhite
        )
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(CardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color)
        )
    }
}

@Composable
private fun PlanDialog(
    plan: BudgetPlan,
    autoInstallment: Long,
    onDismiss: () -> Unit,
    onSave: (BudgetPlan) -> Unit
) {
    fun initial(value: Long) = if (value > 0L) value.toString() else ""
    var income by remember { mutableStateOf(initial(plan.fixedIncome)) }
    var savings by remember { mutableStateOf(plan.savingsPercent.toString()) }
    var installment by remember { mutableStateOf(initial(plan.installment)) }
    var emergency by remember { mutableStateOf(plan.emergencyPercent.toString()) }
    var debt by remember { mutableStateOf(plan.debtPercent.toString()) }

    val savingsValue = savings.toIntOrNull() ?: 0
    val emergencyValue = emergency.toIntOrNull() ?: 0
    val debtValue = debt.toIntOrNull() ?: 0
    val valid = savingsValue <= 100 && emergencyValue + debtValue <= 100

    @Composable
    fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.filter { ch -> ch.isDigit() }.take(12)) },
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rencana Bulanan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NumberField(income, "Pendapatan tetap per bulan (Rp)") { income = it }
                NumberField(savings, "Target tabungan (%)") { savings = it }
                NumberField(installment, "Cicilan per bulan (Rp)") { installment = it }
                Text(
                    "Kosongkan cicilan untuk otomatis: ${rupiah(autoInstallment)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Pembagian pendapatan tidak tetap", fontWeight = FontWeight.SemiBold)
                NumberField(emergency, "Dana darurat (%)") { emergency = it }
                NumberField(debt, "Tambahan bayar hutang (%)") { debt = it }
                Text(
                    if (valid) "Sisanya bebas dipakai: ${100 - emergencyValue - debtValue}%"
                    else "Persentase melebihi 100%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (valid) Color.Unspecified else Warning
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = {
                    onSave(
                        BudgetPlan(
                            fixedIncome = income.toLongOrNull() ?: 0L,
                            savingsPercent = savingsValue,
                            installment = installment.toLongOrNull() ?: 0L,
                            emergencyPercent = emergencyValue,
                            debtPercent = debtValue
                        )
                    )
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
