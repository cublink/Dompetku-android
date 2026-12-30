package com.cublink.dompetku.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.cublink.dompetku.data.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class ParsedTransactionResult(
    val type: TransactionType,
    val amount: Long,
    val categoryHint: String,
    val assetHint: String,
    val note: String,
    val usedAi: Boolean
)

class AiParserService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API Key masih kosong."))
        }
        try {
            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", "Jawab singkat: OK") })
                        })
                    })
                })
            }
            val reply = callGemini(apiKey.trim(), model, bodyJson)
            Result.success("AI aktif ($model): ${reply.trim().take(40)}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun parseTextOrVoice(
        input: String,
        apiKey: String,
        model: String,
        availableCategories: List<String>,
        availableAssets: List<String>
    ): Result<ParsedTransactionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.success(parseOffline(input, availableCategories, availableAssets))
        }

        try {
            val prompt = buildString {
                appendLine("Ekstrak data transaksi keuangan Rupiah dari kalimat berikut:")
                appendLine("\"$input\"")
                appendLine()
                appendLine("Daftar kategori yang tersedia: ${availableCategories.joinToString(", ")}")
                appendLine("Daftar aset yang tersedia: ${availableAssets.joinToString(", ")}")
                appendLine()
                appendLine("Balas HANYA dengan JSON valid tanpa markdown fence:")
                appendLine("""{"type":"EXPENSE atau INCOME","amount":angka_integer_rupiah,"category":"nama_kategori_terdekat","asset":"nama_aset_terdekat_atau_kosong","note":"catatan_singkat"}""")
            }

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val responseText = callGemini(apiKey, model, bodyJson)
            Result.success(parseAiJson(responseText, input, usedAi = true))
        } catch (e: Exception) {
            // Fallback ke parser lokal jika API gagal / kuota habis
            Result.success(parseOffline(input, availableCategories, availableAssets))
        }
    }

    suspend fun parseReceiptImage(
        imageUri: Uri,
        apiKey: String,
        model: String,
        availableCategories: List<String>,
        availableAssets: List<String>
    ): Result<ParsedTransactionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("API Key Gemini belum diisi di Pengaturan. Masukkan API Key gratis dari Google AI Studio untuk scan struk.")
            )
        }

        try {
            val base64Image = encodeImageToBase64(imageUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Gagal membaca file gambar struk."))

            val prompt = buildString {
                appendLine("Baca struk belanja Indonesia ini dan ekstrak total pengeluaran dalam Rupiah.")
                appendLine("Kategori tersedia: ${availableCategories.joinToString(", ")}")
                appendLine("Aset tersedia: ${availableAssets.joinToString(", ")}")
                appendLine("Balas HANYA dengan JSON valid:")
                appendLine("""{"type":"EXPENSE","amount":total_bayar_integer_rupiah,"category":"kategori_terdekat","asset":"","note":"nama_toko_dan_ringkasan_barang"}""")
            }

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                            put(JSONObject().apply {
                                put("inline_data", JSONObject().apply {
                                    put("mime_type", "image/jpeg")
                                    put("data", base64Image)
                                })
                            })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val responseText = callGemini(apiKey, model, bodyJson)
            Result.success(parseAiJson(responseText, "Scan Struk Belanja", usedAi = true))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callGemini(apiKey: String, model: String, bodyJson: JSONObject): String {
        val cleanModel = model.trim().ifEmpty { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini API Error (${resp.code}): $raw")
            }
            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates") ?: throw IllegalStateException("Respon AI kosong")
            val first = candidates.getJSONObject(0)
            val parts = first.getJSONObject("content").getJSONArray("parts")
            return parts.getJSONObject(0).getString("text")
        }
    }

    private fun parseAiJson(rawText: String, fallbackNote: String, usedAi: Boolean): ParsedTransactionResult {
        val cleaned = rawText
            .replace("```json", "")
            .replace("```", "")
            .trim()
        val json = JSONObject(cleaned)
        val typeStr = json.optString("type", "EXPENSE").uppercase()
        val type = if (typeStr == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE
        val amount = json.optLong("amount", 0L).coerceAtLeast(0L)
        val category = json.optString("category", "")
        val asset = json.optString("asset", "")
        val note = json.optString("note", fallbackNote).ifBlank { fallbackNote }
        return ParsedTransactionResult(
            type = type,
            amount = amount,
            categoryHint = category,
            assetHint = asset,
            note = note,
            usedAi = usedAi
        )
    }

    fun parseOffline(
        input: String,
        availableCategories: List<String>,
        availableAssets: List<String>
    ): ParsedTransactionResult {
        val lower = input.lowercase()
        val isIncome = listOf("gaji", "bonus", "masuk", "pemasukan", "terima", "dapat", "thr", "dividen")
            .any { lower.contains(it) }
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

        val amount = extractRupiahAmount(lower)

        val matchedAsset = availableAssets.firstOrNull { asset ->
            lower.contains(asset.lowercase()) ||
                (asset.contains("cash", true) && (lower.contains("tunai") || lower.contains("dompet"))) ||
                (asset.contains("tabungan", true) && (lower.contains("bank") || lower.contains("bca") || lower.contains("bri") || lower.contains("mandiri") || lower.contains("transfer")))
        } ?: ""

        val matchedCategory = availableCategories.firstOrNull { cat ->
            lower.contains(cat.lowercase())
        } ?: guessCategoryByKeyword(lower, isIncome)

        return ParsedTransactionResult(
            type = type,
            amount = amount,
            categoryHint = matchedCategory,
            assetHint = matchedAsset,
            note = input.trim(),
            usedAi = false
        )
    }

    private fun extractRupiahAmount(lower: String): Long {
        val jutaRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:jt|juta)""")
        jutaRegex.find(lower)?.let {
            val num = it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
            return (num * 1_000_000).toLong()
        }

        val ribuRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:rb|ribu|k)\b""")
        ribuRegex.find(lower)?.let {
            val num = it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
            return (num * 1_000).toLong()
        }

        val plainRegex = Regex("""(?:rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,})""")
        plainRegex.find(lower)?.let {
            val digits = it.groupValues[1].replace(".", "").replace(",", "")
            return digits.toLongOrNull() ?: 0L
        }
        return 0L
    }

    private fun guessCategoryByKeyword(lower: String, isIncome: Boolean): String {
        if (isIncome) {
            return when {
                lower.contains("gaji") -> "Gaji"
                lower.contains("bonus") || lower.contains("thr") -> "Bonus"
                lower.contains("invest") || lower.contains("saham") || lower.contains("dividen") -> "Hasil Investasi"
                else -> "Lainnya"
            }
        }
        return when {
            listOf("makan", "minum", "kopi", "nasi", "bakso", "mie", "cafe", "resto", "sarapan", "siang", "malam").any { lower.contains(it) } -> "Makan & Minum"
            listOf("bensin", "gojek", "grab", "ojek", "parkir", "tol", "kereta", "bus", "transport").any { lower.contains(it) } -> "Transportasi"
            listOf("belanja", "indomaret", "alfamart", "shopee", "tokopedia", "baju", "sepatu").any { lower.contains(it) } -> "Belanja"
            listOf("listrik", "air", "pdam", "pulsa", "kuota", "internet", "wifi", "tagihan").any { lower.contains(it) } -> "Tagihan & Pulsa"
            listOf("nonton", "bioskop", "game", "netflix", "spotify", "hiburan").any { lower.contains(it) } -> "Hiburan"
            listOf("obat", "dokter", "klinik", "rumah sakit", "apotek", "vitamin").any { lower.contains(it) } -> "Kesehatan"
            else -> "Lainnya"
        }
    }

    private fun encodeImageToBase64(uri: Uri): String? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
        val maxDim = 1024
        val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt(),
                (original.height * scale).toInt(),
                true
            )
        } else original

        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
