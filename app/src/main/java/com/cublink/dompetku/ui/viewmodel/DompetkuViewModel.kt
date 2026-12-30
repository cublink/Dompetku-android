package com.cublink.dompetku.ui.viewmodel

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
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.service.ParsedTransactionResult
import com.cublink.dompetku.service.ReportExporter
import com.cublink.dompetku.worker.ReminderScheduler
import com.cublink.dompetku.worker.TelegramPollingService
import com.cublink.dompetku.worker.TelegramSyncWorker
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

class DompetkuViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DompetkuApp
    private val repo = app.repository
    private val settingsStore = app.settingsDataStore
    private val aiService = app.aiParserService
    private val telegramService = app.telegramBotService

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
            val storedPhoto = if (pickedPhotoUri != null) {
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
            repo.deleteAsset(asset)
            emitMessage("Aset \"${asset.name}\" dihapus")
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

    fun recordTransaction(
        type: TransactionType,
        amount: Long,
        assetId: Long,
        categoryId: Long?,
        note: String,
        timestamp: Long,
        receiptPhotoUri: String? = null,
        source: TransactionSource = TransactionSource.MANUAL
    ) {
        viewModelScope.launch {
            repo.recordTransaction(
                type = type,
                amount = amount,
                assetId = assetId,
                categoryId = categoryId,
                note = note,
                timestamp = timestamp,
                receiptPhotoUri = receiptPhotoUri,
                source = source
            )
            val assetName = assets.value.firstOrNull { it.id == assetId }?.name ?: "-"
            val catName = categories.value.firstOrNull { it.id == categoryId }?.name ?: "Lainnya"
            emitMessage("${type.label} berhasil dicatat!")
            telegramService.notifyTransactionIfEnabled(type, amount, catName, assetName, note)
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.deleteTransaction(tx)
            emitMessage("Transaksi dihapus & saldo aset disesuaikan")
        }
    }

    suspend fun parseTextOrVoice(input: String, typeHint: TransactionType): ParsedTransactionResult {
        _isBusy.value = true
        return try {
            val s = settings.value
            val catNames = categories.value.filter { it.type == typeHint }.map { it.name }
            val assetNames = assets.value.map { it.name }
            aiService.parseTextOrVoice(
                input = input,
                apiKey = s.geminiApiKey,
                model = s.selectedAiModel,
                availableCategories = catNames,
                availableAssets = assetNames
            ).getOrThrow()
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun parseReceiptImage(uri: Uri): Result<ParsedTransactionResult> {
        _isBusy.value = true
        return try {
            val s = settings.value
            val catNames = categories.value.filter { it.type == TransactionType.EXPENSE }.map { it.name }
            val assetNames = assets.value.map { it.name }
            aiService.parseReceiptImage(
                imageUri = uri,
                apiKey = s.geminiApiKey,
                model = s.selectedAiModel,
                availableCategories = catNames,
                availableAssets = assetNames
            )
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

    fun saveTelegramConfig(botToken: String, chatId: String, autoSync: Boolean, notifyOnTx: Boolean) {
        viewModelScope.launch {
            settingsStore.saveTelegramConfig(botToken, chatId, autoSync, notifyOnTx)
            TelegramSyncWorker.schedule(app, autoSync)
            TelegramPollingService.syncState(app, autoSync && botToken.isNotBlank())
            emitMessage("Pengaturan Bot Telegram disimpan")
        }
    }

    fun syncTelegramNow() {
        viewModelScope.launch {
            _isBusy.value = true
            telegramService.syncIncomingMessages().fold(
                onSuccess = { count ->
                    emitMessage(if (count > 0) "Sinkronisasi selesai: $count transaksi baru dari Telegram" else "Sinkronisasi selesai: belum ada pesan transaksi baru")
                },
                onFailure = { e ->
                    emitMessage("Gagal sync Telegram: ${e.localizedMessage}")
                }
            )
            _isBusy.value = false
        }
    }

    fun testTelegramMessage() {
        viewModelScope.launch {
            val s = settings.value
            telegramService.sendMessage(
                s.telegramBotToken,
                s.telegramChatId,
                "✅ <b>Dompetku terhubung!</b>\nNotifikasi & pencatatan via Telegram siap digunakan."
            ).fold(
                onSuccess = { emitMessage("Pesan tes berhasil dikirim ke Telegram!") },
                onFailure = { emitMessage("Gagal kirim ke Telegram: ${it.localizedMessage}") }
            )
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

    fun exportReportPdf(context: Context, periodLabel: String, list: List<TransactionWithDetails>) {
        val intent = ReportExporter.exportPdf(context, periodLabel, assets.value, list)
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
