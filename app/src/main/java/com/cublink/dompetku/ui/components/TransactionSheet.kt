package com.cublink.dompetku.ui.components

import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import android.Manifest
import androidx.compose.material.icons.outlined.Add
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionDraft
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.data.model.transferUserNote
import com.cublink.dompetku.service.ParsedTransactionResult
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import com.cublink.dompetku.util.DateHint
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class InputModeTab(val label: String) {
    MANUAL("Manual"),
    AI_TEXT_VOICE("Teks / Suara"),
    AI_RECEIPT("Scan Struk / Produk")
}

internal fun categoryIconFor(name: String): ImageVector {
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
    AssetType.DEBT -> Icons.Outlined.CreditCard
}

/** Urutan tab, sekaligus urutan geser. */
private val typeTabs = listOf(TransactionType.INCOME, TransactionType.TRANSFER, TransactionType.EXPENSE)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionSheet(
    initialType: TransactionType,
    initialMode: InputModeTab,
    assets: List<AssetEntity>,
    categories: List<CategoryEntity>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onParseTextOrVoice: suspend (String, TransactionType) -> List<ParsedTransactionResult>,
    onParseReceipt: suspend (Uri) -> Result<List<ParsedTransactionResult>>,
    onSave: (List<TransactionDraft>) -> Unit,
    onMessage: (String) -> Unit,
    editing: TransactionEntity? = null,
    autoStart: Boolean = false,
    onAutoStarted: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var txType by remember { mutableStateOf(initialType) }
    var activeTool by remember { mutableStateOf(initialMode) }
    var amountStr by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var note by remember {
        mutableStateOf(
            if (editing?.type == TransactionType.TRANSFER) transferUserNote(editing.note) else editing?.note ?: ""
        )
    }
    var feeStr by remember { mutableStateOf("") }
    var aiPromptText by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf(editing?.receiptPhotoUri?.let { Uri.parse(it) }) }
    var source by remember { mutableStateOf(editing?.source ?: TransactionSource.MANUAL) }

    var timestampMs by remember { mutableLongStateOf(editing?.timestamp ?: System.currentTimeMillis()) }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType }.distinctBy { it.name.lowercase() }
    }
    // Aset arsip hanya muncul kalau transaksi yang diedit memakainya
    val uniqueAssets = remember(assets) {
        assets.filter { !it.archived || it.id == editing?.assetId || it.id == editing?.toAssetId }
            .distinctBy { it.id }
    }

    // Pengeluaran/pemasukan tidak boleh memakai aset Hutang (kecuali sedang mengedit transaksi lamanya)
    val spendAssets = uniqueAssets.filter { it.type != AssetType.DEBT || it.id == editing?.assetId }

    var selectedAssetId by remember(uniqueAssets) {
        mutableLongStateOf(editing?.assetId ?: uniqueAssets.firstOrNull()?.id ?: 0L)
    }
    var pickedToId by remember { mutableLongStateOf(editing?.toAssetId ?: 0L) }
    // Tujuan default: aset pertama selain asal
    val toAssetId = if (pickedToId == -1L) 0L else uniqueAssets.firstOrNull { it.id == pickedToId }?.id
        ?: uniqueAssets.firstOrNull { it.id != selectedAssetId }?.id ?: 0L
    var pickedCategoryId by remember { mutableLongStateOf(editing?.categoryId ?: 0L) }
    val selectedCategoryId = filteredCategories.firstOrNull { it.id == pickedCategoryId }?.id
        ?: filteredCategories.firstOrNull()?.id ?: 0L

    val drafts = remember { mutableStateListOf<TransactionDraft>() }
    var estimated by remember { mutableStateOf(false) }
    // Teks kemajuan saat AI membaca foto; null = tidak sedang membaca
    var reading by remember { mutableStateOf<String?>(null) }

    fun categoryIdFor(type: TransactionType, hint: String): Long? {
        val sameType = categories.filter { it.type == type }
        return (sameType.firstOrNull { it.name.equals(hint, ignoreCase = true) } ?: sameType.firstOrNull())?.id
    }

    fun assetIdFor(name: String): Long? = uniqueAssets.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
    fun spendIdFor(name: String): Long? = spendAssets.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id

    LaunchedEffect(txType, selectedAssetId, spendAssets) {
        if (txType != TransactionType.TRANSFER && spendAssets.none { it.id == selectedAssetId }) {
            selectedAssetId = spendAssets.firstOrNull()?.id ?: 0L
        }
    }

    /** (asal, tujuan) untuk hasil transfer; selalu dua aset berbeda kalau asetnya ada dua. */
    fun transferRouteFor(res: ParsedTransactionResult): Pair<Long, Long> {
        val hintedTo = assetIdFor(res.toAssetHint)
        var from = assetIdFor(res.assetHint) ?: selectedAssetId
        if (from == hintedTo) from = uniqueAssets.firstOrNull { it.id != hintedTo }?.id ?: from
        val to = hintedTo ?: uniqueAssets.firstOrNull { it.id != from }?.id ?: 0L
        return from to to
    }

    fun applyParsedResults(
        list: List<ParsedTransactionResult>,
        txSource: TransactionSource,
        photo: String?,
        asList: Boolean = false
    ) {
        fun timeFor(res: ParsedTransactionResult) =
            res.dateMs?.let { DateHint.withDate(timestampMs, it) } ?: timestampMs
        val single = list.singleOrNull()
        if (single != null && drafts.isEmpty() && !asList) {
            // Tab mengikuti isi ucapan/foto, apa pun tab yang sedang terbuka
            txType = single.type
            if (single.amount > 0L) amountStr = single.amount.toString()
            if (single.note.isNotBlank()) note = single.note
            timestampMs = timeFor(single)
            source = txSource
            estimated = single.estimated
            categoryIdFor(single.type, single.categoryHint)?.let { pickedCategoryId = it }
            if (single.type == TransactionType.TRANSFER) {
                val (from, to) = transferRouteFor(single)
                // Hutang belum jelas: sisi hutangnya dikosongkan supaya dipilih sendiri
                val debtIsSource = single.pickDebt && single.assetHint.isBlank()
                selectedAssetId = if (debtIsSource) 0L else from
                pickedToId = if (single.pickDebt && !debtIsSource) -1L else to
            } else {
                spendIdFor(single.assetHint)?.let { selectedAssetId = it }
            }
        } else {
            list.filter { it.amount > 0L }.forEach { res ->
                var route = if (res.type == TransactionType.TRANSFER) transferRouteFor(res) else null
                val firstDebt = uniqueAssets.firstOrNull { it.type == AssetType.DEBT }?.id
                if (res.pickDebt && route != null && firstDebt != null) {
                    route = if (res.assetHint.isBlank()) firstDebt to route.second else route.first to firstDebt
                }
                drafts.add(
                    TransactionDraft(
                        type = res.type,
                        amount = res.amount,
                        assetId = route?.first ?: spendIdFor(res.assetHint)
                            ?: spendAssets.firstOrNull { it.id == selectedAssetId }?.id
                            ?: spendAssets.firstOrNull()?.id ?: 0L,
                        categoryId = categoryIdFor(res.type, res.categoryHint),
                        toAssetId = route?.second,
                        note = res.note,
                        timestamp = timeFor(res),
                        receiptUri = photo,
                        source = txSource,
                        estimated = res.estimated
                    )
                )
            }
        }
        val warning = list.firstOrNull { it.warning.isNotBlank() }?.warning
        onMessage(
            if (warning != null) warning
            else if (list.any { it.pickDebt }) "Pilih dulu hutang yang mana"
            else if (list.any { it.estimated }) "Harga masih perkiraan, cek dulu sebelum simpan"
            else if (list.any { it.remembered }) "Disesuaikan dengan kebiasaanmu, cek dulu"
            else if (list.first().usedAi) "Berhasil diekstrak dengan AI!"
            else "Berhasil diekstrak (Mode Lokal)"
        )
    }

    fun currentDraft(): TransactionDraft? {
        val amount = amountStr.toLongOrNull() ?: 0L
        if (amount <= 0L || selectedAssetId == 0L) return null
        val isTransfer = txType == TransactionType.TRANSFER
        if (isTransfer && (toAssetId == 0L || toAssetId == selectedAssetId)) return null
        return TransactionDraft(
            type = txType,
            amount = amount,
            assetId = selectedAssetId,
            categoryId = selectedCategoryId.takeIf { !isTransfer && it != 0L },
            note = note.trim(),
            timestamp = timestampMs,
            receiptUri = receiptUri?.toString(),
            source = source,
            estimated = estimated,
            toAssetId = toAssetId.takeIf { isTransfer },
            adminFee = if (isTransfer) feeStr.toLongOrNull() ?: 0L else 0L
        )
    }

    fun clearForm() {
        amountStr = ""
        note = ""
        feeStr = ""
        receiptUri = null
        source = TransactionSource.MANUAL
        estimated = false
    }

    fun readPhotos(uris: List<Uri>) {
        scope.launch {
            try {
                uris.forEachIndexed { index, uri ->
                    reading = if (uris.size == 1) "AI membaca…" else "Membaca ${index + 1}/${uris.size}…"
                    if (uris.size == 1) receiptUri = uri
                    onParseReceipt(uri).fold(
                        // Banyak foto: semua masuk daftar supaya tidak saling menimpa di formulir
                        onSuccess = {
                            applyParsedResults(it, TransactionSource.AI_RECEIPT, uri.toString(), asList = uris.size > 1)
                        },
                        onFailure = { onMessage(it.localizedMessage ?: "Gagal membaca foto") }
                    )
                }
            } finally {
                reading = null
            }
        }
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
                    applyParsedResults(onParseTextOrVoice(spoken, txType), TransactionSource.AI_VOICE, null)
                }
            }
        }
    }

    fun launchVoice() {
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
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) readPhotos(uris)
    }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) readPhotos(listOf(uri))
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

    // Dibuka dari widget: langsung nyalakan mikrofon atau kamera
    LaunchedEffect(autoStart) {
        if (!autoStart) return@LaunchedEffect
        onAutoStarted()
        when (initialMode) {
            InputModeTab.AI_TEXT_VOICE -> launchVoice()
            InputModeTab.AI_RECEIPT -> {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) launchCameraSafely() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
            InputModeTab.MANUAL -> {}
        }
    }

    // Sisa geseran ke bawah ditahan di sini supaya pop up tidak tertutup karena swipe
    val blockSwipeDismiss = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, available.y.coerceAtLeast(0f))

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(0f, available.y.coerceAtLeast(0f))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = PureWhite,
        dragHandle = null,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockSwipeDismiss)
                // Geser kiri/kanan untuk ganti jenis transaksi
                .pointerInput(Unit) {
                    val threshold = 60.dp.toPx()
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = {
                            val step = when {
                                dragged <= -threshold -> 1
                                dragged >= threshold -> -1
                                else -> 0
                            }
                            txType = typeTabs.getOrElse(typeTabs.indexOf(txType) + step) { txType }
                        }
                    ) { _, amount -> dragged += amount }
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editing == null) "Catat Transaksi" else "Edit Transaksi",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PureWhite),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = PureWhite)
                }
            }

            TypeSelector(selected = txType, onSelect = { txType = it })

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

            if (estimated) {
                Text("Harga perkiraan pasaran, sesuaikan dengan yang kamu bayar.", color = MutedText, fontSize = 12.sp)
            }

            AnimatedContent(
                targetState = txType,
                transitionSpec = {
                    val dir = if (typeTabs.indexOf(targetState) > typeTabs.indexOf(initialState)) 1 else -1
                    (slideInHorizontally { dir * it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -dir * it / 3 } + fadeOut())
                },
                label = "txTypeContent"
            ) { type ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (type != TransactionType.TRANSFER) {
                        // Kategori / Sumber Pemasukan dengan ikon
                        val shown = categories.filter { it.type == type }.distinctBy { it.name.lowercase() }
                        val activeId = shown.firstOrNull { it.id == pickedCategoryId }?.id ?: shown.firstOrNull()?.id
                        SectionLabel(if (type == TransactionType.INCOME) "Sumber Pemasukan" else "Kategori Pengeluaran")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            shown.forEach { cat ->
                                val selected = activeId == cat.id
                                ChoiceCard(
                                    selected = selected,
                                    onClick = { pickedCategoryId = cat.id },
                                    title = cat.name,
                                    icon = {
                                        if (isEmoji(cat.iconName)) {
                                            Text(cat.iconName)
                                        } else {
                                            Icon(categoryIconFor(cat.name), contentDescription = null, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                )
                            }
                        }

                        SectionLabel(if (type == TransactionType.INCOME) "Masuk ke Aset" else "Sumber Aset Digunakan")
                        AssetGrid(spendAssets, selectedAssetId) { selectedAssetId = it }
                    } else {
                        SectionLabel("Dari Aset / Dompet")
                        AssetGrid(uniqueAssets, selectedAssetId) { selectedAssetId = it }
                        SectionLabel("Ke Aset / Dompet")
                        AssetGrid(uniqueAssets, toAssetId) { pickedToId = it }
                        if (selectedAssetId == toAssetId) {
                            Text("Aset asal dan tujuan harus berbeda.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                        if (editing == null) {
                            SectionLabel("Biaya Admin (opsional)")
                            OutlinedTextField(
                                value = feeStr,
                                onValueChange = { feeStr = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("Biaya Admin (opsional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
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

            if (editing == null) {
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
                            label = { Text("Boleh banyak, pisahkan per baris: kopi 25rb") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { launchVoice() },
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
                                        applyParsedResults(onParseTextOrVoice(aiPromptText, txType), TransactionSource.AI_TEXT, null)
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
                            Text("Foto", color = PureWhite)
                        }
                        Button(
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                            onClick = {
                                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Galeri")
                        }
                    }
                }

                // Bottom Dock Pill sesuai gambar 3 & 4
                // Saat membaca foto, gulung ke sini supaya animasinya kelihatan
                val dockView = remember { BringIntoViewRequester() }
                LaunchedEffect(reading != null) {
                    if (reading != null) dockView.bringIntoView()
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth().bringIntoViewRequester(dockView)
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
                                .padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Memproses teks/suara (bukan foto)
                            val thinking = isBusy && reading == null
                            DockIcon(Icons.Outlined.Mic, thinking)
                            Spacer(Modifier.width(6.dp))
                            Text(if (thinking) "AI memproses…" else "Teks / Suara", color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                                .padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DockIcon(Icons.Outlined.ReceiptLong, reading != null)
                            Spacer(Modifier.width(6.dp))
                            Text(reading ?: "Foto Struk/Produk", color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val draft = currentDraft()
                        if (draft == null) {
                            onMessage("Isi nominal & aset dulu")
                        } else {
                            drafts.add(draft)
                            clearForm()
                        }
                    },
                    border = BorderStroke(1.dp, CardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah ke daftar (input banyak)", color = PureWhite)
                }
            }

            if (drafts.size > 1) {
                Text(
                    "${drafts.size} transaksi · Total ${CurrencyFormatter.formatRupiah(drafts.sumOf { it.amount })}",
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            drafts.forEachIndexed { index, draft ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                // Ketuk untuk edit: kembalikan ke formulir
                                currentDraft()?.let { drafts.add(it) }
                                pickedToId = draft.toAssetId ?: 0L
                                feeStr = draft.adminFee.takeIf { it > 0L }?.toString() ?: ""
                                drafts.removeAt(index)
                                txType = draft.type
                                amountStr = draft.amount.toString()
                                note = draft.note
                                selectedAssetId = draft.assetId
                                pickedCategoryId = draft.categoryId ?: 0L
                                timestampMs = draft.timestamp
                                receiptUri = draft.receiptUri?.let { Uri.parse(it) }
                                source = draft.source
                                estimated = draft.estimated
                            }
                    ) {
                        val assetName = { id: Long? -> uniqueAssets.firstOrNull { it.id == id }?.name ?: "?" }
                        val title = if (draft.type == TransactionType.TRANSFER) {
                            "${assetName(draft.assetId)} → ${assetName(draft.toAssetId)}" +
                                if (draft.note.isBlank()) "" else " · ${draft.note}"
                        } else {
                            draft.note.ifBlank { categories.firstOrNull { it.id == draft.categoryId }?.name ?: draft.type.label }
                        }
                        Text(
                            title,
                            fontSize = 13.sp,
                            color = PureWhite
                        )
                        Text(
                            "${draft.type.label} · " +
                                (when (draft.type) {
                                    TransactionType.EXPENSE -> "Dari: ${assetName(draft.assetId)} · "
                                    TransactionType.INCOME -> "Ke: ${assetName(draft.assetId)} · "
                                    TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> ""
                                }) +
                                CurrencyFormatter.formatRupiah(draft.amount) +
                                (if (draft.estimated) " (perkiraan)" else "") +
                                (if (draft.adminFee > 0L) " · admin ${CurrencyFormatter.formatRupiah(draft.adminFee)}" else ""),
                            fontSize = 12.sp,
                            color = MutedText
                        )
                    }
                    TextButton(onClick = { drafts.removeAt(index) }) { Text("Hapus") }
                }
            }

            Button(
                enabled = !isBusy,
                onClick = {
                    val all = drafts.toList() + listOfNotNull(currentDraft())
                    val invalidCurrent = (amountStr.toLongOrNull() ?: 0L) > 0L && currentDraft() == null
                    if (all.isEmpty() || invalidCurrent) {
                        onMessage(
                            if (invalidCurrent) "Cek aset asal dan tujuan"
                            else "Masukkan nominal Rupiah yang valid"
                        )
                    } else {
                        onSave(all)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                val total = drafts.size + if (currentDraft() != null) 1 else 0
                Text(
                    when {
                        editing != null -> "Simpan Perubahan"
                        drafts.isEmpty() -> "Simpan"
                        else -> "Simpan $total transaksi"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(16.dp))
        }

    }
}

/** Cincin komet: busur berputar dengan ekor memudar dan kepala terang, mengelilingi ikon. */
@Composable
private fun CometRing(modifier: Modifier = Modifier) {
    val angle by rememberInfiniteTransition(label = "comet").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "cometAngle"
    )
    val color = PureWhite
    Canvas(modifier) {
        val stroke = 2.5.dp.toPx()
        val radius = (size.minDimension - stroke) / 2f
        val sweep = 300f
        rotate(angle) {
            drawArc(
                brush = Brush.sweepGradient(0f to color.copy(alpha = 0f), sweep / 360f to color),
                startAngle = 0f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = stroke)
            )
            val head = Math.toRadians(sweep.toDouble())
            drawCircle(
                color = color,
                radius = stroke * 0.9f,
                center = Offset(center.x + radius * cos(head).toFloat(), center.y + radius * sin(head).toFloat())
            )
        }
    }
}

/** Ikon tombol dock; saat sibuk dikelilingi cincin komet. */
@Composable
private fun DockIcon(icon: ImageVector, busy: Boolean) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
        if (busy) CometRing(Modifier.fillMaxSize())
        Icon(icon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(if (busy) 15.dp else 18.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MutedText)
}

@Composable
private fun TypeSelector(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBorder.copy(alpha = 0.7f))
            .padding(4.dp)
    ) {
        typeTabs.forEach { type ->
            val active = type == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) PureWhite else Color.Transparent)
                    .clickable { onSelect(type) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    type.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (active) ObsidianBg else PureWhite,
                    maxLines = 1
                )
            }
        }
    }
}

/** Kartu pilihan untuk kategori (satu baris) dan aset (dengan saldo di baris kedua). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceCard(
    selected: Boolean,
    onClick: () -> Unit,
    title: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val content = if (selected) ObsidianBg else PureWhite
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PureWhite else CharcoalSurface,
        contentColor = content,
        border = BorderStroke(1.dp, if (selected) PureWhite else CardBorder),
        modifier = modifier.height(if (subtitle == null) 44.dp else 56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (subtitle == null) 14.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, fontSize = 11.sp, color = content.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Aset disusun tiga kolom sama lebar. */
@Composable
private fun AssetGrid(assets: List<AssetEntity>, selectedId: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        assets.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { asset ->
                    ChoiceCard(
                        selected = selectedId == asset.id,
                        onClick = { onSelect(asset.id) },
                        title = asset.name,
                        subtitle = "(${CurrencyFormatter.formatRupiah(asset.balance)})",
                        icon = { Icon(assetIconFor(asset.type), contentDescription = null, modifier = Modifier.size(20.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
