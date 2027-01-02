package com.cublink.dompetku.ui.viewmodel

import com.cublink.dompetku.util.BudgetPlan
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.local.UserSettings
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionDraft
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.data.model.transferUserNote
import com.cublink.dompetku.service.AiMemory
import com.cublink.dompetku.service.ParsedTransactionResult
import com.cublink.dompetku.service.PastEntry
import com.cublink.dompetku.service.PdfExtras
import com.cublink.dompetku.service.ReportExporter
import com.cublink.dompetku.worker.ReminderScheduler
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.first
import com.cublink.dompetku.data.backup.BackupCodec
import java.util.Calendar

class DompetkuViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DompetkuApp
    private val repo = app.repository
    private val settingsStore = app.settingsDataStore
    private val aiService = app.aiParserService

    val assets: StateFlow<List<AssetEntity>> = repo.observeAssets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repo.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionWithDetails>> = repo.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    fun emitMessage(msg: String) {
        viewModelScope.launch { _toastMessage.emit(msg) }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val current = settingsStore.settingsFlow.first()
                    val data = repo.snapshot(current.monthlyBudget).copy(plan = current.budgetPlan)
                    val out = app.contentResolver.openOutputStream(uri, "wt") ?: error("File tidak bisa ditulis")
                    out.bufferedWriter().use { it.write(BackupCodec.encode(data)) }
                    data.transactions.size
                }
            }.onSuccess { emitMessage("Cadangan tersimpan ($it transaksi)") }
                .onFailure { emitMessage("Gagal mencadangkan: ${it.message}") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val input = app.contentResolver.openInputStream(uri) ?: error("File tidak bisa dibuka")
                    val data = BackupCodec.decode(input.bufferedReader().use { it.readText() })
                    repo.restore(data)
                    settingsStore.saveMonthlyBudget(data.monthlyBudget)
                    data.plan?.let { settingsStore.saveBudgetPlan(it) }
                    data.transactions.size
                }
            }.onSuccess { emitMessage("Data dipulihkan ($it transaksi)") }
                .onFailure { emitMessage("Gagal impor, data lama tidak diubah: ${it.message}") }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            val savedId = settings.value.googleWebClientId.trim()
            val resId = app.getString(R.string.google_web_client_id)
            val webClientId = if (savedId.isNotBlank()) savedId else resId
            if (webClientId.startsWith("YOUR_GOOGLE_WEB_CLIENT_ID") || webClientId.isBlank()) {
                emitMessage("Web Client ID Google belum diisi. Isi di Pengaturan (atau Mode Lokal dahulu).")
                return@launch
            }
            _isBusy.value = true
            try {
                val cm = CredentialManager.create(activityContext)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = cm.getCredential(activityContext, request)
                val cred = GoogleIdTokenCredential.createFrom(result.credential.data)
                settingsStore.saveGoogleUser(
                    name = cred.displayName ?: cred.id,
                    email = cred.id,
                    photoUrl = cred.profilePictureUri?.toString() ?: ""
                )
                emitMessage("Selamat datang, ${cred.displayName ?: cred.id}!")
            } catch (e: Exception) {
                emitMessage("Login Google dibatalkan / gagal: ${e.localizedMessage}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun enterGuestMode() {
        viewModelScope.launch {
            settingsStore.enterGuestMode()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            settingsStore.signOut()
        }
    }

    fun saveAsset(
        existing: AssetEntity?,
        name: String,
        type: AssetType,
        balance: Long,
        pickedPhotoUri: Uri?,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val storedPhoto = if (pickedPhotoUri == Uri.EMPTY) {
                null
            } else if (pickedPhotoUri != null) {
                copyUriToInternalAssetPhoto(pickedPhotoUri)
            } else {
                existing?.photoUri
            }
            val entity = existing?.copy(
                name = name.trim(),
                type = type,
                balance = balance,
                photoUri = storedPhoto,
                colorHex = colorHex
            ) ?: AssetEntity(
                name = name.trim(),
                type = type,
                balance = balance,
                photoUri = storedPhoto,
                colorHex = colorHex
            )
            repo.saveAsset(entity)
            emitMessage("Aset \"${entity.name}\" disimpan")
        }
    }

    fun deleteAsset(asset: AssetEntity) {
        viewModelScope.launch {
            val hasHistory = transactions.value.any {
                it.transaction.assetId == asset.id || it.transaction.toAssetId == asset.id
            }
            repo.deleteAsset(asset)
            emitMessage("Aset \"${asset.name}\" ${if (hasHistory) "diarsipkan" else "dihapus"}")
        }
    }

    fun restoreAsset(asset: AssetEntity) {
        viewModelScope.launch {
            repo.setAssetArchived(asset.id, false)
            emitMessage("Aset \"${asset.name}\" dipulihkan")
        }
    }

    fun addCategory(name: String, type: TransactionType, colorHex: Long) {
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            repo.addCategory(
                CategoryEntity(
                    name = name.trim(),
                    type = type,
                    colorHex = colorHex,
                    isDefault = false
                )
            )
            emitMessage("Kategori \"$name\" ditambahkan")
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repo.deleteCategory(category)
        }
    }

    private fun transferNote(fromId: Long, toId: Long, userNote: String): String {
        val name = { id: Long -> assets.value.firstOrNull { it.id == id }?.name ?: "?" }
        val route = "${name(fromId)} → ${name(toId)}"
        return if (userNote.isBlank()) route else "$route · $userNote"
    }

    private fun withRoute(d: TransactionDraft): TransactionDraft =
        if (d.type == TransactionType.TRANSFER && d.toAssetId != null) {
            d.copy(note = transferNote(d.assetId, d.toAssetId, d.note))
        } else d

    fun recordTransactions(drafts: List<TransactionDraft>) {
        viewModelScope.launch {
            repo.recordAll(drafts.map { withRoute(it) })
            emitMessage(
                if (drafts.size == 1) "${drafts[0].type.label} berhasil dicatat!"
                else "${drafts.size} transaksi berhasil dicatat!"
            )
        }
    }

    /** Versi yang ditunggu sampai selesai, supaya pop up widget baru ditutup setelah data tersimpan. */
    suspend fun saveTransactionsNow(drafts: List<TransactionDraft>) {
        repo.recordAll(drafts.map { withRoute(it) })
    }

    fun updateTransaction(old: TransactionEntity, draft: TransactionDraft) {
        viewModelScope.launch {
            val d = withRoute(draft)
            repo.updateTransactions(
                listOf(
                    old.copy(
                        type = d.type,
                        amount = d.amount,
                        assetId = d.assetId,
                        categoryId = if (d.type == TransactionType.TRANSFER) null else d.categoryId,
                        note = d.note,
                        timestamp = d.timestamp,
                        receiptPhotoUri = d.receiptUri,
                        toAssetId = if (d.type == TransactionType.TRANSFER) d.toAssetId else null
                    )
                )
            )
            emitMessage("Transaksi diperbarui")
        }
    }

    /** Nilai null berarti tidak diubah. dateMs hanya mengganti tanggal, jam tetap. */
    fun bulkEdit(ids: Set<Long>, categoryId: Long?, assetId: Long?, dateMs: Long?) {
        viewModelScope.launch {
            var skipped = 0
            val updated = transactions.value.map { it.transaction }
                // Penyesuaian saldo tidak ikut diedit massal
                .filter { it.id in ids && it.type != TransactionType.ADJUSTMENT }.mapNotNull { tx ->
                val newAsset = assetId ?: tx.assetId
                if (tx.type == TransactionType.TRANSFER && newAsset == tx.toAssetId) {
                    skipped++
                    return@mapNotNull null
                }
                val note = if (tx.type == TransactionType.TRANSFER && assetId != null && tx.toAssetId != null) {
                    transferNote(newAsset, tx.toAssetId, transferUserNote(tx.note))
                } else tx.note
                tx.copy(
                    categoryId = categoryId ?: tx.categoryId,
                    assetId = newAsset,
                    note = note,
                    timestamp = dateMs?.let { withDate(tx.timestamp, it) } ?: tx.timestamp
                )
            }
            repo.updateTransactions(updated)
            emitMessage(
                "${updated.size} transaksi diperbarui" +
                    if (skipped > 0) ", $skipped transfer dilewati (aset asal = tujuan)" else ""
            )
        }
    }

    private fun withDate(timeMs: Long, dateMs: Long): Long {
        val date = Calendar.getInstance().apply { timeInMillis = dateMs }
        return Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    fun deleteTransactions(ids: Set<Long>) {
        viewModelScope.launch {
            val list = transactions.value.map { it.transaction }.filter { it.id in ids }
            repo.deleteTransactions(list)
            emitMessage("${list.size} transaksi dihapus & saldo aset disesuaikan")
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.deleteTransaction(tx)
            emitMessage("Transaksi dihapus & saldo aset disesuaikan")
        }
    }

    /** Kategori & aset mengikuti catatan serupa yang pernah disimpan (termasuk hasil koreksimu). */
    private fun applyMemory(results: List<ParsedTransactionResult>): List<ParsedTransactionResult> {
        val history = transactions.value
            .filterNot {
                it.transaction.type == TransactionType.ADJUSTMENT || it.transaction.note.startsWith("Biaya admin")
            }
            .map {
                PastEntry(it.transaction.note, it.transaction.type, it.category?.name ?: "", it.asset?.name ?: "")
            }
        return results.map { res ->
            val past = AiMemory.recall(res.note, res.type, history) ?: return@map res
            res.copy(
                categoryHint = past.category.ifBlank { res.categoryHint },
                assetHint = res.assetHint.ifBlank { past.asset },
                remembered = true
            )
        }
    }

    /** Kategori milik jenis lain (mis. nama kategori pemasukan dipakai untuk pengeluaran) ditebak ulang. */
    private fun fixCategoryType(res: ParsedTransactionResult): ParsedTransactionResult {
        if (res.type == TransactionType.TRANSFER) return res
        val valid = categories.value.any { it.type == res.type && it.name.equals(res.categoryHint, ignoreCase = true) }
        if (valid) return res
        val guess = aiService.guessCategoryByKeyword(res.note.lowercase(), res.type == TransactionType.INCOME)
        return res.copy(categoryHint = guess)
    }

    /** "Bayar hutang KUR" = transfer ke aset Hutang, bukan pengeluaran. Pencairan pinjaman kebalikannya. */
    private fun applyDebt(input: String, results: List<ParsedTransactionResult>): List<ParsedTransactionResult> {
        val active = assets.value.filterNot { it.archived }
        val (debts, others) = active.partition { it.type == AssetType.DEBT }
        val names = active.associate { it.id to it.name }
        val history = transactions.value.map { it.transaction }
            .filter { it.type == TransactionType.TRANSFER }
            .sortedByDescending { it.timestamp }
        fun debtId(name: String) = debts.firstOrNull { it.name == name }?.id

        return results.map { res ->
            val intent = AiMemory.detectDebt(
                input = if (results.size == 1) input else res.note,
                assets = others.map { it.name },
                debts = debts.map { it.name },
                lastPaidFrom = { debt -> names[history.firstOrNull { it.toAssetId == debtId(debt) }?.assetId] },
                lastPaidTo = { debt -> names[history.firstOrNull { it.assetId == debtId(debt) }?.toAssetId] }
            ) ?: return@map res
            if (debts.isEmpty()) {
                return@map res.copy(warning = "Belum ada aset Hutang. Tambahkan dulu di menu Aset.")
            }
            val debt = intent.debt.orEmpty()
            val other = intent.other.orEmpty()
            res.copy(
                type = TransactionType.TRANSFER,
                categoryHint = "",
                assetHint = if (intent.payment) other else debt,
                toAssetHint = if (intent.payment) debt else other,
                pickDebt = intent.debt == null
            )
        }
    }

    suspend fun parseTextOrVoice(input: String, typeHint: TransactionType): List<ParsedTransactionResult> {
        _isBusy.value = true
        return try {
            val s = settings.value
            val catNames = categories.value.map { it.name }.distinct()
            val assetNames = assets.value.filterNot { it.archived }.map { it.name }
            val results = aiService.parseTextOrVoice(
                input = input,
                apiKey = s.geminiApiKey,
                model = s.selectedAiModel,
                availableCategories = catNames,
                availableAssets = assetNames,
                onTransferTab = typeHint == TransactionType.TRANSFER
            ).getOrThrow()
            // Ucapan cuma nominal: tetap di tab yang sedang dibuka
            val typed = if (AiMemory.isBareAmount(input)) {
                results.map { it.copy(type = typeHint, note = "") }
            } else results
            applyMemory(applyDebt(input, typed.map { fixCategoryType(it) }))
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun parseReceiptImage(uri: Uri): Result<List<ParsedTransactionResult>> {
        _isBusy.value = true
        return try {
            val s = settings.value
            val catNames = categories.value.filter { it.type == TransactionType.EXPENSE }.map { it.name }
            val assetNames = assets.value.filterNot { it.archived }.map { it.name }
            aiService.parseReceiptImage(
                imageUri = uri,
                apiKey = s.geminiApiKey,
                model = s.selectedAiModel,
                availableCategories = catNames,
                availableAssets = assetNames
            ).map { applyMemory(it) }
        } finally {
            _isBusy.value = false
        }
    }

    fun saveAiConfig(apiKey: String, model: String) {
        viewModelScope.launch {
            settingsStore.saveAiConfig(apiKey, model)
            emitMessage("Konfigurasi AI (${model.ifBlank { "gemini-2.5-flash" }}) disimpan")
        }
    }

    fun setLightTheme(light: Boolean) {
        viewModelScope.launch { settingsStore.saveLightTheme(light) }
    }

    fun saveLogo(emoji: String, color: Long) {
        viewModelScope.launch { settingsStore.saveLogo(emoji, color, "") }
    }

    fun saveLogoPhoto(uri: Uri) {
        viewModelScope.launch {
            val path = copyUriToInternalAssetPhoto(uri)
            if (path != null) settingsStore.saveLogo("", 0L, path)
            else emitMessage("Gagal membaca foto")
        }
    }

    fun saveCategoryIcon(category: CategoryEntity, emoji: String, color: Long) {
        viewModelScope.launch {
            repo.updateCategoryIcon(category.id, emoji.ifBlank { "Category" }, color)
        }
    }

    fun saveAlarmConfig(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.saveAlarmConfig(enabled, hour, minute)
            ReminderScheduler.scheduleDaily(app, enabled, hour, minute)
            emitMessage(
                if (enabled) String.format("Alarm pengingat aktif jam %02d:%02d", hour, minute)
                else "Alarm pengingat dimatikan"
            )
        }
    }

    fun saveMonthlyBudget(amount: Long) {
        viewModelScope.launch {
            settingsStore.saveMonthlyBudget(amount)
            emitMessage("Anggaran bulanan diperbarui")
        }
    }

    fun saveBudgetPlan(plan: BudgetPlan) {
        viewModelScope.launch {
            settingsStore.saveBudgetPlan(plan)
            emitMessage("Rencana bulanan disimpan")
        }
    }

    fun updateCategoryBudget(categoryId: Long, budget: Long) {
        viewModelScope.launch {
            repo.updateCategoryBudget(categoryId, budget)
            emitMessage("Anggaran kategori disimpan")
        }
    }

    fun saveGoogleWebClientId(clientId: String) {
        viewModelScope.launch {
            settingsStore.saveGoogleWebClientId(clientId)
            emitMessage("Google Web Client ID disimpan")
        }
    }

    fun testAiConnection(apiKey: String, model: String) {
        viewModelScope.launch {
            _isBusy.value = true
            aiService.testConnection(apiKey, model).fold(
                onSuccess = { emitMessage(it) },
                onFailure = { emitMessage("AI Gagal: ${it.localizedMessage}") }
            )
            _isBusy.value = false
        }
    }

    fun exportReportCsv(context: Context, periodLabel: String, list: List<TransactionWithDetails>) {
        val intent = ReportExporter.exportCsv(context, periodLabel, list)
        context.startActivity(intent)
    }

    fun exportReportPdf(
        context: Context,
        periodLabel: String,
        list: List<TransactionWithDetails>,
        extras: PdfExtras
    ) {
        val intent = ReportExporter.exportPdf(
            context, periodLabel, assets.value.filterNot { it.archived }, list, transactions.value, extras
        )
        context.startActivity(intent)
    }

    private suspend fun copyUriToInternalAssetPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(app.filesDir, "asset_photos").apply { mkdirs() }
            val dest = File(dir, "asset_${System.currentTimeMillis()}.jpg")
            app.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(dest).toString()
        } catch (_: Exception) {
            uri.toString()
        }
    }
}
