package com.cublink.dompetku.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SmokingRooms
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.components.categoryIconFor
import com.cublink.dompetku.ui.components.isEmoji
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Detail satu aset dalam layar penuh: ringkasan, target tabungan, dan riwayat. */
@Composable
internal fun AssetDetailDialog(
    asset: AssetEntity,
    transactions: List<TransactionWithDetails>,
    hidden: Boolean,
    target: Long,
    onTarget: (Long) -> Unit,
    onTransfer: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    fun money(v: Long) = if (hidden) "Rp ••••" else CurrencyFormatter.formatRupiah(v)
    var targetText by remember { mutableStateOf(if (target > 0L) target.toString() else "") }
    val history = transactions.filter {
        it.transaction.assetId == asset.id || it.transaction.toAssetId == asset.id
    }
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val nextMonth = Calendar.getInstance().apply {
        timeInMillis = monthStart
        add(Calendar.MONTH, 1)
    }.timeInMillis

    // Selisih saldo yang disebabkan satu transaksi pada aset ini
    fun effect(item: TransactionWithDetails): Long {
        val tx = item.transaction
        return when {
            tx.type == TransactionType.TRANSFER && tx.toAssetId == asset.id -> tx.amount
            tx.type == TransactionType.INCOME || tx.type == TransactionType.ADJUSTMENT -> tx.amount
            else -> -tx.amount
        }
    }

    val monthly = history
        .filter { it.transaction.timestamp >= monthStart && it.transaction.timestamp < nextMonth }
        .filter { it.transaction.type != TransactionType.ADJUSTMENT }
        .map { effect(it) }
    val incoming = monthly.filter { it > 0 }.sum()
    val outgoing = -monthly.filter { it < 0 }.sum()
    val dateFormat = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))
    val cardShape = RoundedCornerShape(24.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = ObsidianBg, contentColor = PureWhite, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.imePadding()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!asset.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = asset.photoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Icon(assetIcon(asset.type), contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        asset.name,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Sumber Aset",
                        fontSize = 12.sp,
                        color = MutedText,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CharcoalSurface)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .border(1.dp, CardBorder, cardShape)
                        .clip(cardShape)
                ) {
                    item {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column {
                                Text("Saldo", fontSize = 13.sp, color = MutedText)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(money(asset.balance), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        Modifier.clip(CircleShape).background(CharcoalSurface).padding(6.dp)
                                    ) {
                                        Icon(
                                            if (incoming >= outgoing) Icons.Outlined.TrendingUp
                                            else Icons.Outlined.TrendingDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FlowBox("Masuk bulan ini:", money(incoming), Icons.Outlined.NorthEast, Modifier.weight(1f))
                                FlowBox("Keluar bulan ini:", money(outgoing), Icons.Outlined.SouthEast, Modifier.weight(1f))
                            }
                            BasicTextField(
                                value = targetText,
                                onValueChange = {
                                    targetText = it.filter { c -> c.isDigit() }.take(15)
                                    onTarget(targetText.toLongOrNull() ?: 0L)
                                },
                                textStyle = TextStyle(color = PureWhite, fontSize = 15.sp),
                                cursorBrush = SolidColor(PureWhite),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                decorationBox = { field ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CharcoalSurface)
                                            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.TrackChanges, contentDescription = null, tint = MutedText)
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("Target tabungan", fontSize = 12.sp, color = MutedText)
                                            Box {
                                                if (targetText.isEmpty()) {
                                                    Text("kosong = tanpa", fontSize = 15.sp, color = MutedText)
                                                }
                                                field()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                        HorizontalDivider(color = CardBorder)
                        Spacer(Modifier.height(6.dp))
                        if (history.isEmpty()) {
                            Text("Belum ada transaksi.", color = MutedText, modifier = Modifier.padding(14.dp))
                        }
                    }
                    items(history, key = { it.transaction.id }) { item ->
                        val tx = item.transaction
                        val value = effect(item)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val emoji = item.category?.iconName?.takeIf { isEmoji(it) }
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(CharcoalSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (emoji != null) {
                                    Text(emoji, fontSize = 18.sp)
                                } else {
                                    Icon(
                                        historyIcon(item, value),
                                        contentDescription = null,
                                        tint = MutedText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tx.note.ifBlank { item.category?.name ?: tx.type.label },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(dateFormat.format(Date(tx.timestamp)), fontSize = 12.sp, color = MutedText)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                (if (value > 0 && !hidden) "+" else "") + money(value),
                                fontSize = 14.sp,
                                color = MutedText
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onTransfer != null) {
                        BottomButton("Transfer", Icons.Outlined.SwapHoriz, true, onTransfer, Modifier.weight(1f))
                    }
                    BottomButton("Tutup", Icons.Outlined.Close, false, onDismiss, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FlowBox(label: String, value: String, icon: ImageVector, modifier: Modifier) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(CharcoalSurface).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.clip(RoundedCornerShape(10.dp)).background(CardBorder).padding(7.dp)) {
            Icon(icon, contentDescription = null, tint = MutedText, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, fontSize = 11.sp, color = MutedText, maxLines = 1)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BottomButton(
    label: String,
    icon: ImageVector,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CardBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (filled) CharcoalSurface else ObsidianBg,
            contentColor = PureWhite
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

/** Ikon riwayat: tebak dari catatan dulu, kalau tidak cocok pakai ikon kategori. */
private fun historyIcon(item: TransactionWithDetails, value: Long): ImageVector {
    val tx = item.transaction
    if (tx.type == TransactionType.TRANSFER) return Icons.Outlined.SwapHoriz
    if (tx.type == TransactionType.ADJUSTMENT) {
        return if (value >= 0) Icons.Outlined.NorthEast else Icons.Outlined.SouthEast
    }
    val words = tx.note.lowercase().split(Regex("[^a-z]+"))
    fun has(vararg keys: String) = keys.any { it in words }
    return when {
        has("minum", "kopi", "teh") -> Icons.Outlined.LocalDrink
        has("makan") -> Icons.Outlined.Restaurant
        has("kuota", "pulsa", "internet", "wifi") -> Icons.Outlined.Wifi
        has("bensin", "pertalite", "pertamax", "solar") -> Icons.Outlined.LocalGasStation
        has("rokok") -> Icons.Outlined.SmokingRooms
        tx.type == TransactionType.INCOME -> Icons.Outlined.Payments
        else -> categoryIconFor(item.category?.name.orEmpty())
    }
}
