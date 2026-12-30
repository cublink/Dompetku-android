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
import java.util.Calendar

@Composable
fun BudgetScreen(
    monthlyBudget: Long,
    categories: List<CategoryEntity>,
    transactions: List<TransactionWithDetails>,
    onSaveBudget: (Long) -> Unit,
    onSaveCategoryBudget: (Long, Long) -> Unit
) {
    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }

    val monthExpenses = remember(transactions, monthStart) {
        transactions.filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.EXPENSE }
    }
    val spentThisMonth = monthExpenses.sumOf { it.transaction.amount }

    val expenseCategories = remember(categories) {
        categories.filter { it.type == TransactionType.EXPENSE }
    }

    val remaining = (monthlyBudget - spentThisMonth).coerceAtLeast(0L)
    val isOver = monthlyBudget > 0L && spentThisMonth > monthlyBudget
    val targetRatio = if (monthlyBudget > 0L) (spentThisMonth.toFloat() / monthlyBudget.toFloat()).coerceIn(0f, 1f) else 0f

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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "ANGGARAN",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = PureWhite
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Atur batas pengeluaran bulanan total maupun per kategori.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ANGGARAN BULANAN TOTAL",
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 1.sp,
                                color = MutedText
                            )
                        )
                        Text(
                            text = if (isOver) "Melebihi Batas" else "Sisa: ${CurrencyFormatter.formatRupiah(remaining)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOver) Color(0xFFEF4444) else PureWhite
                            )
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF2A2A2A))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isOver) Color(0xFFEF4444) else PureWhite)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Terpakai: ${CurrencyFormatter.formatRupiah(spentThisMonth)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                        Text(
                            text = "dari ${CurrencyFormatter.formatRupiah(monthlyBudget)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )
                    }
                }
            }
        }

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
                            .background(Color(0xFF262626))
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
