package com.cublink.dompetku.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.IndeterminateCheckBox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.local.UserSettings
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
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
fun HomeScreen(
    settings: UserSettings,
    assets: List<AssetEntity>,
    transactions: List<TransactionWithDetails>,
    onSyncTelegram: () -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onNavigateAssets: () -> Unit,
    onNavigateBudget: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickExportCsv: () -> Unit
) {
    val totalWealth = assets.sumOf { it.balance }
    val animatedTotal by animateIntAsState(
        targetValue = totalWealth.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "totalWealth"
    )

    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }

    val monthIncome = transactions
        .filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.INCOME }
        .sumOf { it.transaction.amount }
    val monthExpense = transactions
        .filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.EXPENSE }
        .sumOf { it.transaction.amount }
    val netMonth = monthIncome - monthExpense

    val monthlyBudget = settings.monthlyBudget
    val budgetRemaining = (monthlyBudget - monthExpense).coerceAtLeast(0L)
    val budgetProgressTarget = if (monthlyBudget > 0L) {
        (monthExpense.toFloat() / monthlyBudget.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val budgetProgress by animateFloatAsState(
        targetValue = budgetProgressTarget,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "homeBudgetProgress"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Top App Header sesuai referensi
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Halo,", fontSize = 11.sp, color = MutedText, lineHeight = 12.sp)
                        Text(
                            text = settings.userName.ifBlank { "Sobat" }.substringBefore(" "),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PureWhite,
                            lineHeight = 15.sp
                        )
                    }
                }

                Text(
                    text = "DOMPETKU",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.5.sp,
                    color = PureWhite
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onSyncTelegram, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Outlined.Sync,
                            contentDescription = "Sync Telegram",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(onClick = onNavigateBudget, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = "Anggaran",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Hero Saldo Card + 4 Quick Action Buttons
        item {
            Spacer(Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(4.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_dompetku_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(96.dp)
                                .align(Alignment.CenterEnd)
                                .alpha(0.14f)
                        )

                        Column {
                            Text(
                                text = "TOTAL SALDO KAS",
                                fontSize = 12.sp,
                                letterSpacing = 1.4.sp,
                                color = MutedText
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = CurrencyFormatter.formatRupiah(animatedTotal.toLong()),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Spacer(Modifier.height(6.dp))
                            AnimatedContent(
                                targetState = netMonth,
                                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                                label = "netMonthAnim"
                            ) { net ->
                                val status = if (net >= 0L) "Surplus" else "Defisit"
                                val sign = if (net >= 0L) "+" else ""
                                Text(
                                    text = "Bulan ini · $sign${CurrencyFormatter.formatRupiah(net)} ($status)",
                                    fontSize = 12.sp,
                                    color = MutedText
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CardBorder, thickness = 1.dp)

                    Row(modifier = Modifier.fillMaxWidth()) {
                        QuickActionCell(
                            icon = Icons.Outlined.AddBox,
                            label = "CATAT MASUK",
                            onClick = onQuickAddIncome,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.IndeterminateCheckBox,
                            label = "CATAT KELUAR",
                            onClick = onQuickAddExpense,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.GridView,
                            label = "ASET",
                            onClick = onNavigateAssets,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.Description,
                            label = "EKSPOR CSV",
                            onClick = onQuickExportCsv,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Anggaran Bulanan Bar
        item {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateBudget() }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANGGARAN BULANAN",
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = MutedText
                    )
                    Text(
                        text = if (monthlyBudget > 0L) "Sisa: ${CurrencyFormatter.formatRupiah(budgetRemaining)}" else "Atur Anggaran >",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PureWhite
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF262626))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(budgetProgress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (monthlyBudget > 0L && monthExpense > monthlyBudget) Color(0xFFEF4444) else PureWhite)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (monthlyBudget > 0L) {
                        "Terpakai: ${CurrencyFormatter.formatRupiah(monthExpense)} dari ${CurrencyFormatter.formatRupiah(monthlyBudget)}"
                    } else {
                        "Ketuk untuk mengatur batas anggaran bulananmu"
                    },
                    fontSize = 11.sp,
                    color = MutedText
                )
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Pemasukan & Pengeluaran + Mini Sparkline
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("PEMASUKAN", fontSize = 11.sp, letterSpacing = 1.sp, color = MutedText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "+${CurrencyFormatter.formatRupiah(monthIncome)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                    MiniSparkline(upward = true)
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .width(1.dp)
                        .height(36.dp)
                        .background(CardBorder)
                )

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("PENGELUARAN", fontSize = 11.sp, letterSpacing = 1.sp, color = MutedText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "-${CurrencyFormatter.formatRupiah(monthExpense)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                    MiniSparkline(upward = false)
                }
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Header Transaksi
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CATATAN TRANSAKSI",
                    fontSize = 12.sp,
                    letterSpacing = 1.4.sp,
                    color = MutedText
                )
                Text(
                    text = "Total ${transactions.size}",
                    fontSize = 12.sp,
                    color = MutedText
                )
            }
        }

        if (transactions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Belum ada transaksi", color = PureWhite, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tekan tombol + di kanan bawah atau tombol cepat di atas untuk mulai mencatat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
            }
        } else {
            items(transactions.take(30), key = { it.transaction.id }) { item ->
                TransactionRowCard(
                    item = item,
                    onDelete = { onDeleteTransaction(item.transaction) }
                )
                HorizontalDivider(
                    color = CardBorder,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionCell(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = PureWhite, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            letterSpacing = 0.4.sp,
            color = MutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VerticalBorder() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(62.dp)
            .background(CardBorder)
    )
}

@Composable
private fun MiniSparkline(upward: Boolean) {
    Canvas(modifier = Modifier.size(width = 42.dp, height = 22.dp)) {
        val w = size.width
        val h = size.height
        val points = if (upward) {
            listOf(Offset(0f, h * 0.85f), Offset(w * 0.3f, h * 0.6f), Offset(w * 0.55f, h * 0.72f), Offset(w, h * 0.2f))
        } else {
            listOf(Offset(0f, h * 0.35f), Offset(w * 0.3f, h * 0.65f), Offset(w * 0.6f, h * 0.48f), Offset(w, h * 0.8f))
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            path = path,
            color = Color(0xFF9CA3AF),
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun TransactionRowCard(
    item: TransactionWithDetails,
    onDelete: () -> Unit
) {
    val tx = item.transaction
    val isIncome = tx.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.ReceiptLong,
            contentDescription = null,
            tint = PureWhite,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.category?.name ?: tx.type.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tx.note.ifBlank { item.asset?.name ?: "-" }} · ${CurrencyFormatter.formatDateTime(tx.timestamp)}",
                fontSize = 11.sp,
                color = MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${if (isIncome) "+" else "-"}${CurrencyFormatter.formatRupiah(tx.amount)}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PureWhite
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Hapus",
                tint = MutedText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
