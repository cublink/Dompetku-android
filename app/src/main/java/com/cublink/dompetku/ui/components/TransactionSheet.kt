package com.cublink.dompetku.ui.components

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.service.ParsedTransactionResult
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class InputModeTab(val label: String) {
    MANUAL("Manual"),
    AI_TEXT_VOICE("Teks / Suara"),
    AI_RECEIPT("Scan Struk AI")
}

private fun categoryIconFor(name: String): ImageVector {
    val n = name.lowercase()
    return when {
        n.contains("belanja") -> Icons.Outlined.ShoppingBag
        n.contains("hiburan") -> Icons.Outlined.ConfirmationNumber
        n.contains("kesehatan") -> Icons.Outlined.FavoriteBorder
        n.contains("makan") -> Icons.Outlined.Restaurant
        n.contains("tagihan") || n.contains("pulsa") -> Icons.Outlined.Bolt
        n.contains("transport") -> Icons.Outlined.DirectionsBus
        n.contains("bonus") -> Icons.Outlined.CardGiftcard
        n.contains("gaji") -> Icons.Outlined.WorkOutline
        n.contains("invest") -> Icons.Outlined.TrendingUp
        n.contains("lainnya") -> Icons.Outlined.GridView
        else -> Icons.Outlined.Category
    }
}

private fun assetIconFor(type: AssetType): ImageVector = when (type) {
    AssetType.CASH -> Icons.Outlined.AccountBalanceWallet
    AssetType.SAVINGS -> Icons.Outlined.AccountBalance
    AssetType.INVESTMENT -> Icons.Outlined.TrendingUp
    AssetType.OTHER -> Icons.Outlined.GridView
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionSheet(
    initialType: TransactionType,
    initialMode: InputModeTab,
    assets: List<AssetEntity>,
    categories: List<CategoryEntity>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onParseTextOrVoice: suspend (String, TransactionType) -> ParsedTransactionResult,
    onParseReceipt: suspend (Uri) -> Result<ParsedTransactionResult>,
    onSave: (
        type: TransactionType,
        amount: Long,
        assetId: Long,
        categoryId: Long?,
        note: String,
        timestamp: Long,
        receiptUri: String?,
        source: TransactionSource
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var txType by remember { mutableStateOf(initialType) }
    var activeTool by remember { mutableStateOf(initialMode) }
    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var aiPromptText by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var source by remember { mutableStateOf(TransactionSource.MANUAL) }

    var timestampMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType }.distinctBy { it.name.lowercase() }
    }
    val uniqueAssets = remember(assets) {
        assets.distinctBy { it.id }
    }

    var selectedAssetId by remember(uniqueAssets) { mutableLongStateOf(uniqueAssets.firstOrNull()?.id ?: 0L) }
    var selectedCategoryId by remember(filteredCategories) {
        mutableLongStateOf(filteredCategories.firstOrNull()?.id ?: 0L)
    }

    fun applyParsedResult(res: ParsedTransactionResult, txSource: TransactionSource) {
        txType = res.type
        if (res.amount > 0L) amountStr = res.amount.toString()
        if (res.note.isNotBlank()) note = res.note
        source = txSource

        val matchedCat = categories
            .filter { it.type == res.type }
            .firstOrNull { it.name.equals(res.categoryHint, ignoreCase = true) }
        if (matchedCat != null) selectedCategoryId = matchedCat.id

        val matchedAsset = uniqueAssets.firstOrNull { it.name.equals(res.assetHint, ignoreCase = true) }
        if (matchedAsset != null) selectedAssetId = matchedAsset.id

        onMessage(if (res.usedAi) "Berhasil diekstrak dengan AI!" else "Berhasil diekstrak (Mode Lokal)")
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                aiPromptText = spoken
                scope.launch {
                    val res = onParseTextOrVoice(spoken, txType)
                    applyParsedResult(res, TransactionSource.AI_VOICE)
                }
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            receiptUri = uri
            scope.launch {
                onParseReceipt(uri).fold(
                    onSuccess = { applyParsedResult(it, TransactionSource.AI_RECEIPT) },
                    onFailure = { onMessage(it.localizedMessage ?: "Gagal scan struk") }
                )
            }
        }
    }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            receiptUri = uri
            scope.launch {
                onParseReceipt(uri).fold(
                    onSuccess = { applyParsedResult(it, TransactionSource.AI_RECEIPT) },
                    onFailure = { onMessage(it.localizedMessage ?: "Gagal scan struk") }
                )
            }
        }
    }

    fun launchCameraSafely() {
        try {
            val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val file = File(dir, "struk_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            onMessage("Gagal membuka kamera: ${e.localizedMessage}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraSafely() else onMessage("Izin kamera diperlukan untuk scan struk")
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = CharcoalSurface,
        labelColor = PureWhite,
        iconColor = PureWhite,
        selectedContainerColor = PureWhite,
        selectedLabelColor = ObsidianBg,
        selectedLeadingIconColor = ObsidianBg
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Catat Transaksi",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PureWhite)
            )

            // Toggle Pemasukan / Pengeluaran
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = txType == t,
                        onClick = {
                            txType = t
                            val firstCat = categories.firstOrNull { it.type == t }
                            if (firstCat != null) selectedCategoryId = firstCat.id
                        },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = txType == t,
                            borderColor = CardBorder,
                            selectedBorderColor = PureWhite
                        ),
                        label = { Text(t.label, fontWeight = FontWeight.Medium) }
                    )
                }
            }

            // Nominal
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                label = { Text("Nominal (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Kategori / Sumber Pemasukan dengan ikon
            Text(
                text = if (txType == TransactionType.INCOME) "Sumber Pemasukan" else "Kategori Pengeluaran",
                style = MaterialTheme.typography.labelMedium,
                color = MutedText
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filteredCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCategoryId == cat.id,
                            borderColor = CardBorder,
                            selectedBorderColor = PureWhite
                        ),
                        leadingIcon = {
                            if (isEmoji(cat.iconName)) {
                                Text(cat.iconName)
                            } else {
                                Icon(
                                    imageVector = categoryIconFor(cat.name),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        label = { Text(cat.name, fontSize = 12.sp) }
                    )
                }
            }

            // Sumber Aset dengan ikon
            Text(
                text = if (txType == TransactionType.INCOME) "Masuk ke Aset" else "Sumber Aset Digunakan",
                style = MaterialTheme.typography.labelMedium,
                color = MutedText
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                uniqueAssets.forEach { asset ->
                    FilterChip(
                        selected = selectedAssetId == asset.id,
                        onClick = { selectedAssetId = asset.id },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedAssetId == asset.id,
                            borderColor = CardBorder,
                            selectedBorderColor = PureWhite
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = assetIconFor(asset.type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("${asset.name} (${CurrencyFormatter.formatRupiah(asset.balance)})", fontSize = 12.sp) }
                    )
                }
            }

            // Tanggal & Jam
            Text("Tanggal & Jam (otomatis saat ini, ketuk untuk ubah)", style = MaterialTheme.typography.labelMedium, color = MutedText)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(Calendar.YEAR, y)
                                cal.set(Calendar.MONTH, m)
                                cal.set(Calendar.DAY_OF_MONTH, d)
                                timestampMs = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatDateOnly(timestampMs), color = PureWhite, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
                        TimePickerDialog(
                            context,
                            { _, h, min ->
                                cal.set(Calendar.HOUR_OF_DAY, h)
                                cal.set(Calendar.MINUTE, min)
                                timestampMs = cal.timeInMillis
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatTimeOnly(timestampMs), color = PureWhite, fontSize = 12.sp)
                }
            }

            // Catatan
            Text("Catatan", style = MaterialTheme.typography.labelMedium, color = MutedText)
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Catatan (opsional)") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Expandable AI Panel (Teks / Suara atau Scan Struk AI)
            AnimatedVisibility(
                visible = activeTool == InputModeTab.AI_TEXT_VOICE,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = aiPromptText,
                        onValueChange = { aiPromptText = it },
                        label = { Text("Ketik atau ucapkan (mis. beli kopi 25rb cash)") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Sebutkan transaksi (mis. makan siang 30 ribu cash)")
                                }
                                try {
                                    voiceLauncher.launch(intent)
                                } catch (_: Exception) {
                                    onMessage("Fitur Speech-to-Text tidak tersedia di perangkat ini.")
                                }
                            },
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rekam Suara", color = PureWhite)
                        }
                        Button(
                            enabled = aiPromptText.isNotBlank() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                            onClick = {
                                scope.launch {
                                    val res = onParseTextOrVoice(aiPromptText, txType)
                                    applyParsedResult(res, TransactionSource.AI_TEXT)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Proses AI")
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = activeTool == InputModeTab.AI_RECEIPT,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, CardBorder),
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) launchCameraSafely() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kamera Struk", color = PureWhite)
                    }
                    Button(
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                        onClick = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Galeri")
                        }
                    }
                }
            }

            // Bottom Dock Pill sesuai gambar 3 & 4
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                activeTool = if (activeTool == InputModeTab.AI_TEXT_VOICE) InputModeTab.MANUAL else InputModeTab.AI_TEXT_VOICE
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Teks / Suara", color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(CardBorder)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                activeTool = if (activeTool == InputModeTab.AI_RECEIPT) InputModeTab.MANUAL else InputModeTab.AI_RECEIPT
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Struk AI", color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Button(
                onClick = {
                    val amount = amountStr.toLongOrNull() ?: 0L
                    if (amount <= 0L) {
                        onMessage("Masukkan nominal Rupiah yang valid")
                        return@Button
                    }
                    if (selectedAssetId == 0L) {
                        onMessage("Pilih sumber aset terlebih dahulu")
                        return@Button
                    }
                    onSave(
                        txType,
                        amount,
                        selectedAssetId,
                        selectedCategoryId.takeIf { it != 0L },
                        note.trim(),
                        timestampMs,
                        receiptUri?.toString(),
                        source
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Simpan ${txType.label}", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
