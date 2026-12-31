package com.cublink.dompetku.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.MutedText
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.cublink.dompetku.data.model.TransactionDraft
import com.cublink.dompetku.data.model.TransactionSource
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import com.cublink.dompetku.data.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.util.CurrencyFormatter

private val assetColors = listOf(0xFF10B981L, 0xFF3B82F6L, 0xFF8B5CF6L, 0xFFF59E0BL, 0xFFEC4899L, 0xFF14B8A6L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetsScreen(
    assets: List<AssetEntity>,
    onSaveAsset: (AssetEntity?, String, AssetType, Long, Uri?, Long) -> Unit,
    transactions: List<TransactionWithDetails>,
    onDeleteAsset: (AssetEntity) -> Unit,
    onRestoreAsset: (AssetEntity) -> Unit,
    onTransfer: (TransactionDraft) -> Unit
) {
    // Pengaturan tampilan disimpan di HP ini saja
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("asset_view", Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hidden", false)) }
    var order by remember { mutableStateOf(prefs.getString("order", "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }) }
    var targetVersion by remember { mutableStateOf(0) }
    var transferFrom by remember { mutableStateOf<AssetEntity?>(null) }
    val (archivedAssets, unsorted) = assets.partition { it.archived }
    val activeAssets = unsorted.sortedBy { order.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    fun money(v: Long) = if (hidden) "Rp ••••" else CurrencyFormatter.formatRupiah(v)
    fun target(id: Long): Long = targetVersion.let { prefs.getLong("target_$id", 0L) }
    var detailAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var removingAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var editingAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var showAssetDialog by remember { mutableStateOf(false) }

    // Tekan lama lalu geser untuk mengurutkan
    val listState = rememberLazyListState()
    val currentIds by rememberUpdatedState(activeAssets.map { it.id })
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragY by remember { mutableStateOf(0f) }
    fun drag(id: Long, delta: Float) {
        dragY += delta
        val visible = listState.layoutInfo.visibleItemsInfo
        val me = visible.firstOrNull { it.key == id } ?: return
        val center = (me.offset + me.size / 2 + dragY).toInt()
        val other = visible.firstOrNull {
            it.key != id && it.key is Long && center in it.offset..(it.offset + it.size)
        } ?: return
        val ids = currentIds.toMutableList()
        val from = ids.indexOf(id)
        val to = ids.indexOf(other.key as Long)
        if (from < 0 || to < 0) return
        ids.add(to, ids.removeAt(from))
        order = ids
        val newOffset = if (to > from) other.offset + other.size - me.size else other.offset
        dragY -= (newOffset - me.offset)
    }
    fun drop() {
        dragId = null
        dragY = 0f
        prefs.edit().putString("order", order.joinToString(",")).apply()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        "Sumber Aset",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Tambahkan foto & saldo awal tiap asetmu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingAsset = null
                        showAssetDialog = true
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Aset")
                }
            }
        }

        item {
            TotalCard(activeAssets, transactions, hidden) {
                hidden = !hidden
                prefs.edit().putBoolean("hidden", hidden).apply()
            }
        }

        items(activeAssets, key = { it.id }) { asset ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (dragId == asset.id) 1f else 0f)
                    .graphicsLayer { translationY = if (dragId == asset.id) dragY else 0f }
                    .pointerInput(asset.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = asset.id; dragY = 0f },
                            onDragEnd = { drop() },
                            onDragCancel = { drop() },
                            onDrag = { change, amount -> change.consume(); drag(asset.id, amount.y) }
                        )
                    }
                    .clickable { detailAsset = asset }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!asset.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = asset.photoUri,
                            contentDescription = asset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(asset.colorHex).copy(alpha = 0.24f))
                                .border(1.dp, Color(asset.colorHex).copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                assetIcon(asset.type),
                                contentDescription = null,
                                tint = Color(asset.colorHex),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = asset.type.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = money(asset.balance),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        val goal = target(asset.id)
                        if (goal > 0L) {
                            val done = (asset.balance.toFloat() / goal).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = { done }, modifier = Modifier.fillMaxWidth())
                            Text(
                                "${(done * 100).toInt()}% dari target ${money(goal)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (asset.balance < 0L) {
                            Text(
                                "⚠ Saldo minus",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    SquareIconButton(Icons.Outlined.Edit, "Edit Aset") {
                        editingAsset = asset
                        showAssetDialog = true
                    }
                    if (activeAssets.size > 1) {
                        Spacer(Modifier.width(10.dp))
                        SquareIconButton(Icons.Outlined.DeleteOutline, "Hapus Aset") { removingAsset = asset }
                    }
                }
            }
        }

        if (archivedAssets.isNotEmpty()) {
            item {
                Text(
                    "Diarsipkan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(archivedAssets, key = { it.id }) { asset ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(asset.name)
                        Text(
                            CurrencyFormatter.formatRupiah(asset.balance),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onRestoreAsset(asset) }) { Text("Pulihkan") }
                }
            }
        }
    }

    detailAsset?.let { asset ->
        AssetDetailDialog(
            asset, transactions, hidden, target(asset.id),
            onTarget = {
                prefs.edit().putLong("target_${asset.id}", it).apply()
                targetVersion++
            },
            onTransfer = if (activeAssets.size > 1 && !asset.archived) {
                { transferFrom = asset; detailAsset = null }
            } else null
        ) { detailAsset = null }
    }

    transferFrom?.let { from ->
        QuickTransferDialog(from, activeAssets.filter { it.id != from.id }, { transferFrom = null }) {
            onTransfer(it)
            transferFrom = null
        }
    }

    removingAsset?.let { asset ->
        val count = transactions.count {
            it.transaction.assetId == asset.id || it.transaction.toAssetId == asset.id
        }
        AlertDialog(
            onDismissRequest = { removingAsset = null },
            title = { Text(if (count > 0) "Arsipkan ${asset.name}?" else "Hapus ${asset.name}?") },
            text = {
                Text(
                    if (count > 0) {
                        "Aset ini punya $count transaksi. Riwayatnya tetap disimpan, asetnya disembunyikan " +
                            "dan saldo ${CurrencyFormatter.formatRupiah(asset.balance)} tidak dihitung di total. " +
                            "Bisa dipulihkan kapan saja."
                    } else {
                        "Aset ini belum punya transaksi dan akan dihapus permanen. " +
                            "Saldo ${CurrencyFormatter.formatRupiah(asset.balance)} ikut hilang."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAsset(asset)
                    removingAsset = null
                }) { Text(if (count > 0) "Arsipkan" else "Hapus") }
            },
            dismissButton = { TextButton(onClick = { removingAsset = null }) { Text("Batal") } }
        )
    }

    if (showAssetDialog) {
        AssetEditDialog(
            existing = editingAsset,
            onDismiss = { showAssetDialog = false },
            onSave = { name, type, balance, photoUri, colorHex ->
                onSaveAsset(editingAsset, name, type, balance, photoUri, colorHex)
                showAssetDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetEditDialog(
    existing: AssetEntity?,
    onDismiss: () -> Unit,
    onSave: (String, AssetType, Long, Uri?, Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var balanceStr by remember { mutableStateOf(kotlin.math.abs(existing?.balance ?: 0L).toString()) }
    var negative by remember { mutableStateOf((existing?.balance ?: 0L) < 0L) }
    val newBalance = (balanceStr.toLongOrNull() ?: 0L) * if (negative) -1 else 1
    var selectedType by remember { mutableStateOf(existing?.type ?: AssetType.CASH) }
    var selectedColor by remember { mutableLongStateOf(existing?.colorHex ?: assetColors.first()) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Aset Baru" else "Edit Aset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(84.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(selectedColor).copy(alpha = 0.16f))
                        .border(1.dp, Color(selectedColor), RoundedCornerShape(20.dp))
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val previewModel = pickedPhotoUri ?: existing?.photoUri
                    if (previewModel != null && previewModel.toString().isNotBlank()) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Foto Aset",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = Color(selectedColor))
                            Text("Foto Aset", style = MaterialTheme.typography.labelSmall, color = Color(selectedColor))
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Aset (mis. BCA, Dompet, Bibit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = balanceStr,
                    onValueChange = { balanceStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Saldo Saat Ini (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FilterChip(
                    selected = negative,
                    onClick = { negative = !negative },
                    label = { Text("Saldo minus") }
                )
                if (existing != null && newBalance != existing.balance) {
                    val difference = newBalance - existing.balance
                    Text(
                        "Selisih ${if (difference > 0) "+" else ""}${CurrencyFormatter.formatRupiah(difference)} " +
                            "akan dicatat sebagai Penyesuaian.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text("Tipe Aset", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssetType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    assetColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (selectedColor == c) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(name, selectedType, newBalance, pickedPhotoUri, selectedColor)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private fun assetIcon(type: AssetType) = when (type) {
    AssetType.CASH -> Icons.Rounded.Payments
    AssetType.SAVINGS -> Icons.Rounded.Savings
    AssetType.INVESTMENT -> Icons.Rounded.TrendingUp
    AssetType.OTHER -> Icons.Rounded.AccountBalanceWallet
}

@Composable
private fun SquareIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = MutedText, modifier = Modifier.size(22.dp))
    }
}

/** Persentase perubahan total aset sejak awal hari ini; null kalau awalnya nol tapi sekarang berubah. */
private fun todayChange(assets: List<AssetEntity>, transactions: List<TransactionWithDetails>): Double? {
    val dayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dayEnd = Calendar.getInstance().apply {
        timeInMillis = dayStart
        add(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
    val ids = assets.map { it.id }.toSet()
    var change = 0L
    transactions.map { it.transaction }
        .filter { it.timestamp >= dayStart && it.timestamp < dayEnd }
        .forEach { tx ->
            when (tx.type) {
                TransactionType.INCOME, TransactionType.ADJUSTMENT -> if (tx.assetId in ids) change += tx.amount
                TransactionType.EXPENSE -> if (tx.assetId in ids) change -= tx.amount
                TransactionType.TRANSFER -> {
                    if (tx.assetId in ids) change -= tx.amount
                    if (tx.toAssetId in ids) change += tx.amount
                }
            }
        }
    if (change == 0L) return 0.0
    val before = assets.sumOf { it.balance } - change
    return if (before == 0L) null else change * 100.0 / kotlin.math.abs(before)
}

@Composable
private fun TotalCard(
    assets: List<AssetEntity>,
    transactions: List<TransactionWithDetails>,
    hidden: Boolean,
    onToggle: () -> Unit
) {
    fun money(v: Long) = if (hidden) "Rp ••••" else CurrencyFormatter.formatRupiah(v)
    // Porsi dihitung dari saldo positif saja
    val positive = assets.sumOf { it.balance.coerceAtLeast(0L) }
    var expanded by remember { mutableStateOf(false) }
    val change = todayChange(assets, transactions)
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total Aset", style = MaterialTheme.typography.bodyMedium, color = MutedText, modifier = Modifier.weight(1f))
                IconButton(onClick = onToggle) {
                    Icon(
                        if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (hidden) "Tampilkan saldo" else "Sembunyikan saldo",
                        tint = MutedText,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                money(assets.sumOf { it.balance }),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if ((change ?: 0.0) < 0.0) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    change?.let { (if (it >= 0) "+" else "") + percentText(it) + "%" } ?: "Baru",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(" hari ini", style = MaterialTheme.typography.bodyMedium, color = MutedText)
            }
            // Ketuk kartu untuk melihat porsi per tipe aset
            if (expanded) {
                Column(
                    Modifier.padding(top = 12.dp, end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssetType.entries.forEach { type ->
                        val sum = assets.filter { it.type == type }.sumOf { it.balance.coerceAtLeast(0L) }
                        if (sum > 0L) {
                            val share = sum.toFloat() / positive
                            Text(
                                "${type.label} ${Math.round(share * 100)}% · ${money(sum)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

private fun percentText(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
    else rounded.toString().replace('.', ',')
}

@Composable
private fun AssetDetailDialog(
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
    val dateFormat = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(asset.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Saldo ${money(asset.balance)}", fontWeight = FontWeight.Bold)
                Text("Masuk bulan ini: ${money(monthly.filter { it > 0 }.sum())}")
                Text("Keluar bulan ini: ${money(-monthly.filter { it < 0 }.sum())}")
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        targetText = it.filter { c -> c.isDigit() }.take(15)
                        onTarget(targetText.toLongOrNull() ?: 0L)
                    },
                    label = { Text("Target tabungan (kosong = tanpa)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (history.isEmpty()) Text("Belum ada transaksi.")
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(history, key = { it.transaction.id }) { item ->
                        val tx = item.transaction
                        val value = effect(item)
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(tx.note.ifBlank { item.category?.name ?: tx.type.label })
                                Text(dateFormat.format(Date(tx.timestamp)), style = MaterialTheme.typography.labelSmall)
                            }
                            Text((if (value > 0 && !hidden) "+" else "") + money(value))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        dismissButton = { if (onTransfer != null) TextButton(onClick = onTransfer) { Text("⇄ Transfer") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTransferDialog(
    from: AssetEntity,
    others: List<AssetEntity>,
    onDismiss: () -> Unit,
    onSend: (TransactionDraft) -> Unit
) {
    var toId by remember { mutableLongStateOf(others.first().id) }
    var amountText by remember { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfer dari ${from.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { a ->
                        FilterChip(selected = toId == a.id, onClick = { toId = a.id }, label = { Text(a.name) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(15) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount > 0L,
                onClick = {
                    onSend(
                        TransactionDraft(
                            type = TransactionType.TRANSFER,
                            amount = amount,
                            assetId = from.id,
                            categoryId = null,
                            note = "",
                            timestamp = System.currentTimeMillis(),
                            receiptUri = null,
                            source = TransactionSource.MANUAL,
                            toAssetId = toId
                        )
                    )
                }
            ) { Text("Transfer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
