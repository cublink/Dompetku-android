package com.cublink.dompetku.ui.screens

import androidx.compose.material.icons.outlined.CreditCard
import com.cublink.dompetku.util.BalancePrivacy
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.local.UserSettings
import com.cublink.dompetku.ui.theme.AppPalette
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.MutedText
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.rounded.TrendingUp
import com.cublink.dompetku.data.model.TransactionType
import java.util.Calendar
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
    settings: UserSettings,
    onDetailOpen: (Boolean) -> Unit
) {
    // Pengaturan tampilan disimpan di HP ini saja
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("asset_view", Context.MODE_PRIVATE) }
    remember { BalancePrivacy.load(context) }
    val hidden = BalancePrivacy.hidden
    var order by remember { mutableStateOf(prefs.getString("order", "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }) }
    var targetVersion by remember { mutableStateOf(0) }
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

    // Detail aset menggantikan isi halaman
    val opened = detailAsset?.let { d -> assets.firstOrNull { it.id == d.id } }
    if (opened != null) {
        DisposableEffect(Unit) {
            onDetailOpen(true)
            onDispose { onDetailOpen(false) }
        }
        AssetDetailDialog(
            opened, transactions, hidden, target(opened.id),
            onTarget = {
                prefs.edit().putLong("target_${opened.id}", it).apply()
                targetVersion++
            }
        ) { detailAsset = null }
    } else Column(modifier = Modifier.fillMaxSize()) {
    AssetsHeader(settings) {
        editingAsset = null
        showAssetDialog = true
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TotalCard(activeAssets, transactions, hidden, settings) { BalancePrivacy.toggle(context) }
            Spacer(Modifier.height(12.dp))
        }

        items(activeAssets, key = { it.id }) { asset ->
            Card(
                shape = RoundedCornerShape(14.dp),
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!asset.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = asset.photoUri,
                            contentDescription = asset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg)
                                .border(1.dp, CardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            WolfMark(Modifier.size(46.dp), 0.22f)
                            Icon(
                                assetIcon(asset.type),
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = asset.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                        Text(
                            text = money(asset.balance),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        val goal = if (asset.type == AssetType.DEBT) 0L else target(asset.id)
                        if (goal > 0L) {
                            val done = (asset.balance.toFloat() / goal).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = { done }, modifier = Modifier.fillMaxWidth())
                            Text(
                                "${(done * 100).toInt()}% dari target ${money(goal)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (asset.balance < 0L && asset.type != AssetType.DEBT) {
                            Text(
                                "△ Saldo minus",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedText
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    SquareIconButton(Icons.Outlined.Edit, "Edit Aset") {
                        editingAsset = asset
                        showAssetDialog = true
                    }
                    if (activeAssets.size > 1) {
                        Spacer(Modifier.width(8.dp))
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
                            onClick = {
                                selectedType = t
                                if (t == AssetType.DEBT) negative = true
                            },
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

internal fun assetIcon(type: AssetType) = when (type) {
    AssetType.CASH -> Icons.Outlined.Payments
    AssetType.SAVINGS -> SafeIcon
    AssetType.INVESTMENT -> Icons.Rounded.TrendingUp
    AssetType.OTHER -> Icons.Rounded.AccountBalanceWallet
    AssetType.DEBT -> Icons.Outlined.CreditCard
}

@Composable
private fun SquareIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = MutedText, modifier = Modifier.size(18.dp))
    }
}

/** Perubahan total aset (Rupiah) sejak awal hari ini. */
private fun todayChange(assets: List<AssetEntity>, transactions: List<TransactionWithDetails>): Long {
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
    return change
}

/** Ikon brankas untuk aset tabungan. */
private val SafeIcon: ImageVector by lazy {
    ImageVector.Builder("Safe", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(
            "M4,4h16v14H4z M7,18v2 M17,18v2 M7,8v6 M14,8a3,3 0,1 0,0.01 0z M14,10.5v1"
        ),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ).build()
}

/** Logo serigala; dibalik warnanya di tema terang. */
@Composable
private fun WolfMark(modifier: Modifier, alpha: Float) {
    val invert = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    Image(
        painter = painterResource(R.drawable.ic_dompetku_logo),
        contentDescription = null,
        colorFilter = if (AppPalette.light) invert else null,
        modifier = modifier.alpha(alpha)
    )
}

/** Logo pilihan pengguna (foto/emoji); bawaan: serigala. */
@Composable
private fun UserLogo(settings: UserSettings, modifier: Modifier, alpha: Float) {
    Box(modifier.clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        when {
            settings.logoPhoto.isNotBlank() -> AsyncImage(
                model = settings.logoPhoto,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            settings.logoEmoji.isNotBlank() -> Text(settings.logoEmoji, fontSize = 24.sp)
            else -> WolfMark(Modifier.fillMaxSize(), alpha)
        }
    }
}

@Composable
private fun AssetsHeader(settings: UserSettings, onAdd: () -> Unit) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                UserLogo(settings, Modifier.size(34.dp).background(CharcoalSurface), 0.6f)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Halo,", fontSize = 11.sp, color = MutedText, lineHeight = 12.sp)
                    Text(
                        settings.userName.ifBlank { "Pengguna" }.substringBefore(" "),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 64.dp)
                    )
                }
            }
            Text(
                "SUMBER ASET",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center)
            )
            OutlinedButton(
                onClick = onAdd,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CardBorder),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.align(Alignment.CenterEnd).height(36.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Aset", fontSize = 13.sp)
            }
        }
        HorizontalDivider(color = CardBorder)
    }
}

@Composable
private fun TotalCard(
    assets: List<AssetEntity>,
    transactions: List<TransactionWithDetails>,
    hidden: Boolean,
    settings: UserSettings,
    onToggle: () -> Unit
) {
    fun money(v: Long) = if (hidden) "Rp ••••" else CurrencyFormatter.formatRupiah(v)
    // Porsi dihitung dari saldo positif saja
    val positive = assets.sumOf { it.balance.coerceAtLeast(0L) }
    var expanded by remember { mutableStateOf(false) }
    val total = assets.sumOf { it.balance }
    val change = todayChange(assets, transactions)
    val before = total - change
    val percent = when {
        change == 0L -> "0%"
        before == 0L -> "Baru"
        else -> (if (change > 0) "+" else "") + percentText(change * 100.0 / kotlin.math.abs(before)) + "%"
    }
    val status = if (change > 0L) "Naik" else if (change < 0L) "Turun" else "Stabil"
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
    ) {
        Box(Modifier.fillMaxWidth()) {
            UserLogo(
                settings,
                Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 20.dp).size(92.dp),
                0.24f
            )
            Column(Modifier.padding(20.dp)) {
                Text("TOTAL ASET", fontSize = 12.sp, letterSpacing = 1.4.sp, color = MutedText)
                Spacer(Modifier.height(8.dp))
                // Ketuk nominal untuk sembunyikan/tampilkan saldo
                Text(
                    money(total),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onToggle)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "$percent hari ini · ${if (change >= 0L && !hidden) "+" else ""}${money(change)} ($status)",
                    fontSize = 12.sp,
                    color = MutedText
                )
                // Ketuk kartu untuk melihat porsi per tipe aset
                if (expanded) {
                    Column(
                        Modifier.padding(top = 12.dp),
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
}

private fun percentText(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
    else rounded.toString().replace('.', ',')
}
