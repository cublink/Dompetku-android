package com.cublink.dompetku.ui.components

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.service.ParsedTransactionResult
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class InputModeTab(val label: String) {
    MANUAL("Manual"),
    AI_TEXT_VOICE("Teks / Suara AI"),
    AI_RECEIPT("Scan Struk AI")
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
    var activeTab by remember { mutableIntStateOf(initialMode.ordinal) }
    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var aiPromptText by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var source by remember { mutableStateOf(TransactionSource.MANUAL) }

    // Default otomatis tanggal & jam saat ini, namun tetap bisa diubah manual
    var timestampMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType }
    }
    var selectedAssetId by remember(assets) { mutableLongStateOf(assets.firstOrNull()?.id ?: 0L) }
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

        val matchedAsset = assets.firstOrNull { it.name.equals(res.assetHint, ignoreCase = true) }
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
        if (granted) {
            launchCameraSafely()
        } else {
            onMessage("Izin kamera diperlukan untuk scan struk")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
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
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = txType == t,
                        onClick = {
                            txType = t
                            val firstCat = categories.firstOrNull { it.type == t }
                            if (firstCat != null) selectedCategoryId = firstCat.id
                        },
                        label = { Text(t.label) }
                    )
                }
            }

            TabRow(selectedTabIndex = activeTab) {
                InputModeTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(tab.label, maxLines = 1) }
                    )
                }
            }

            AnimatedVisibility(visible = activeTab == InputModeTab.AI_TEXT_VOICE.ordinal) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = aiPromptText,
                        onValueChange = { aiPromptText = it },
                        label = { Text("Ketik atau ucapkan (mis. beli kopi 25rb cash)") },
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
                                    onMessage("Fitur Google Speech-to-Text tidak tersedia di perangkat ini.")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pakai Suara")
                        }
                        Button(
                            enabled = aiPromptText.isNotBlank() && !isBusy,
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
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Proses AI")
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = activeTab == InputModeTab.AI_RECEIPT.ordinal) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                launchCameraSafely()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Kamera Struk")
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Foto Struk")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                label = { Text("Nominal (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = if (txType == TransactionType.INCOME) "Sumber Pemasukan" else "Kategori Pengeluaran",
                style = MaterialTheme.typography.labelMedium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            Text(
                text = if (txType == TransactionType.INCOME) "Masuk ke Aset" else "Sumber Aset Digunakan",
                style = MaterialTheme.typography.labelMedium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                assets.forEach { asset ->
                    FilterChip(
                        selected = selectedAssetId == asset.id,
                        onClick = { selectedAssetId = asset.id },
                        label = { Text("${asset.name} (${CurrencyFormatter.formatRupiah(asset.balance)})") }
                    )
                }
            }

            // Tanggal & Jam (otomatis terisi saat ini, bisa diubah manual)
            Text("Tanggal & Jam (otomatis saat ini, ketuk untuk ubah)", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatDateOnly(timestampMs))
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatTimeOnly(timestampMs))
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan (opsional)") },
                modifier = Modifier.fillMaxWidth()
            )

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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Simpan ${txType.label}", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
