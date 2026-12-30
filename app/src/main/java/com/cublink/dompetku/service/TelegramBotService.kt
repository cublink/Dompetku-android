package com.cublink.dompetku.service

import com.cublink.dompetku.data.local.SettingsDataStore
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.data.repository.DompetkuRepository
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TelegramBotService(
    private val repository: DompetkuRepository,
    private val settingsDataStore: SettingsDataStore,
    private val aiParserService: AiParserService
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun sendMessage(botToken: String, chatId: String, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (botToken.isBlank() || chatId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Bot Token atau Chat ID Telegram belum diisi."))
        }
        try {
            val payload = JSONObject().apply {
                put("chat_id", chatId.trim())
                put("text", text)
                put("parse_mode", "HTML")
            }
            val request = Request.Builder()
                .url("https://api.telegram.org/bot${botToken.trim()}/sendMessage")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    return@withContext Result.failure(IllegalStateException("Telegram Error ${resp.code}: $err"))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun notifyTransactionIfEnabled(
        type: TransactionType,
        amount: Long,
        categoryName: String,
        assetName: String,
        note: String
    ) {
        val settings = settingsDataStore.settingsFlow.first()
        if (!settings.telegramNotifyOnTx || settings.telegramBotToken.isBlank() || settings.telegramChatId.isBlank()) {
            return
        }
        val icon = if (type == TransactionType.INCOME) "💰" else "💸"
        val msg = buildString {
            appendLine("$icon <b>${type.label} Tercatat</b>")
            appendLine("Nominal: <b>${CurrencyFormatter.formatRupiah(amount)}</b>")
            appendLine("Kategori: $categoryName")
            appendLine("Aset: $assetName")
            if (note.isNotBlank()) appendLine("Catatan: $note")
        }
        sendMessage(settings.telegramBotToken, settings.telegramChatId, msg)
    }

    suspend fun syncIncomingMessages(timeoutSec: Int = 0): Result<Int> = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.settingsFlow.first()
        val token = settings.telegramBotToken.trim()
        val targetChatId = settings.telegramChatId.trim()
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Bot Token Telegram belum diisi."))
        }

        try {
            val offset = if (settings.lastTelegramUpdateId > 0L) settings.lastTelegramUpdateId + 1 else 0L
            val url = "https://api.telegram.org/bot$token/getUpdates?offset=$offset&limit=25&timeout=$timeoutSec"
            val request = Request.Builder().url(url).get().build()

            val bodyStr = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Telegram getUpdates gagal (${resp.code})")
                }
                resp.body?.string().orEmpty()
            }

            val root = JSONObject(bodyStr)
            val updates = root.optJSONArray("result") ?: return@withContext Result.success(0)
            var maxUpdateId = settings.lastTelegramUpdateId
            var recordedCount = 0

            val assets = repository.getAssetsOnce()
            if (assets.isEmpty()) return@withContext Result.success(0)

            val incomeCats = repository.getCategoriesByTypeOnce(TransactionType.INCOME)
            val expenseCats = repository.getCategoriesByTypeOnce(TransactionType.EXPENSE)

            for (i in 0 until updates.length()) {
                val item = updates.getJSONObject(i)
                val updateId = item.optLong("update_id", 0L)
                if (updateId > maxUpdateId) maxUpdateId = updateId

                val message = item.optJSONObject("message") ?: continue
                val chat = message.optJSONObject("chat") ?: continue
                val chatIdStr = chat.optLong("id", 0L).toString()
                if (targetChatId.isNotBlank() && chatIdStr != targetChatId) continue

                val text = message.optString("text", "").trim()
                if (text.isBlank()) continue

                if (text.equals("/saldo", ignoreCase = true)) {
                    val total = assets.sumOf { it.balance }
                    val reply = buildString {
                        appendLine("📊 <b>Saldo Dompetku</b>")
                        assets.forEach { appendLine("• ${it.name}: <b>${CurrencyFormatter.formatRupiah(it.balance)}</b>") }
                        appendLine("\nTotal Kekayaan: <b>${CurrencyFormatter.formatRupiah(total)}</b>")
                    }
                    sendMessage(token, chatIdStr, reply)
                    continue
                }

                if (text.equals("/start", ignoreCase = true) || text.equals("/help", ignoreCase = true)) {
                    val help = """
                        👋 <b>Bot Dompetku Siap!</b>
                        Kirim pesan untuk mencatat otomatis:
                        • <code>beli kopi 25rb cash</code>
                        • <code>/keluar 50000 makan tabungan</code>
                        • <code>/masuk 5000000 gaji tabungan</code>
                        • <code>/saldo</code> untuk cek saldo aset
                    """.trimIndent()
                    sendMessage(token, chatIdStr, help)
                    continue
                }

                val cleanText = text
                    .removePrefix("/keluar")
                    .removePrefix("/masuk")
                    .trim()

                val allCatNames = (expenseCats + incomeCats).map { it.name }.distinct()
                val parsed = aiParserService.parseTextOrVoice(
                    input = if (text.startsWith("/masuk", true)) "pemasukan $cleanText" else cleanText,
                    apiKey = settings.geminiApiKey,
                    model = settings.selectedAiModel,
                    availableCategories = allCatNames,
                    availableAssets = assets.map { it.name }
                ).getOrNull() ?: continue

                if (parsed.amount <= 0L) {
                    sendMessage(token, chatIdStr, "⚠️ Nominal tidak terbaca dari pesan: \"$text\". Contoh: <code>makan siang 25rb cash</code>")
                    continue
                }

                val targetCats = if (parsed.type == TransactionType.INCOME) incomeCats else expenseCats
                val matchedCat = targetCats.firstOrNull { it.name.equals(parsed.categoryHint, true) }
                    ?: targetCats.lastOrNull()
                val matchedAsset = assets.firstOrNull { it.name.equals(parsed.assetHint, true) }
                    ?: assets.first()

                repository.recordTransaction(
                    type = parsed.type,
                    amount = parsed.amount,
                    assetId = matchedAsset.id,
                    categoryId = matchedCat?.id,
                    note = parsed.note,
                    timestamp = System.currentTimeMillis(),
                    source = TransactionSource.TELEGRAM
                )
                recordedCount++

                sendMessage(
                    token,
                    chatIdStr,
                    "✅ Tercatat: <b>${parsed.type.label} ${CurrencyFormatter.formatRupiah(parsed.amount)}</b>\nAset: ${matchedAsset.name}\nKategori: ${matchedCat?.name ?: "-"}"
                )
            }

            if (maxUpdateId > settings.lastTelegramUpdateId) {
                settingsDataStore.updateLastTelegramUpdateId(maxUpdateId)
            }

            Result.success(recordedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
