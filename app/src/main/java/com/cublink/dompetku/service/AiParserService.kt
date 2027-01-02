package com.cublink.dompetku.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.DateHint
import com.cublink.dompetku.util.ReceiptMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ParsedTransactionResult(
    val type: TransactionType,
    val amount: Long,
    val categoryHint: String,
    val assetHint: String,
    val note: String,
    val usedAi: Boolean,
    val estimated: Boolean = false,
    val toAssetHint: String = "",
    val remembered: Boolean = false,
    /** Bayar hutang / pencairan yang hutangnya belum jelas: pengguna harus memilih. */
    val pickDebt: Boolean = false,
    /** Keterangan tambahan untuk pengguna, mis. belum ada aset Hutang. */
    val warning: String = "",
    /** Tanggal transaksi kalau disebut; null = pakai tanggal di formulir. */
    val dateMs: Long? = null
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
        availableAssets: List<String>,
        onTransferTab: Boolean = false
    ): Result<List<ParsedTransactionResult>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.success(
                parseOfflineList(input, availableCategories, availableAssets, onTransferTab)
            )
        }

        try {
            val prompt = buildString {
                appendLine("Ekstrak SEMUA transaksi keuangan Rupiah dari teks berikut (bisa lebih dari satu):")
                appendLine("\"$input\"")
                appendLine(itemRules(availableCategories, availableAssets))
                appendLine("Jenis ditentukan dari isi kalimat: beli/bayar/jajan = EXPENSE, gaji/terima = INCOME.")
                if (onTransferTab) {
                    appendLine("Pengguna sedang di menu Transfer: pakai TRANSFER kalau kalimatnya tidak menyebut belanja atau pemasukan.")
                }
                val today = LocalDate.now()
                appendLine("Hari ini ${today} (${today.dayOfWeek}).")
                appendLine(
                    "Tambahkan field \"date\":\"YYYY-MM-DD\" pada tiap item: tanggal kejadiannya kalau disebut " +
                        "(kemarin, 3 hari lalu, hari Senin, tanggal 25), atau string kosong kalau tidak disebut."
                )
            }
            val items = askForItems(apiKey, model, prompt, null, input)
            // Untuk satu transaksi, pembacaan lokal lebih pasti daripada hitungan AI
            val dated = items.singleOrNull()?.let { only ->
                DateHint.detect(input)?.let { listOf(only.copy(dateMs = DateHint.toMillis(it))) }
            } ?: items
            Result.success(refinePrices(apiKey, model, dated))
        } catch (e: Exception) {
            // Fallback ke parser lokal jika API gagal / kuota habis
            Result.success(parseOfflineList(input, availableCategories, availableAssets, onTransferTab))
        }
    }

    /** Membaca foto struk ATAU foto produk. */
    suspend fun parseReceiptImage(
        imageUri: Uri,
        apiKey: String,
        model: String,
        availableCategories: List<String>,
        availableAssets: List<String>
    ): Result<List<ParsedTransactionResult>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("API Key Gemini belum diisi di Pengaturan. Masukkan API Key gratis dari Google AI Studio untuk membaca foto.")
            )
        }

        try {
            val base64Image = encodeImageToBase64(imageUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Gagal membaca file gambar."))

            val prompt = buildString {
                appendLine("Foto ini berisi struk/nota belanja Indonesia ATAU produk yang dibeli.")
                appendLine("- Jika struk: SATU item untuk SETIAP baris barang (jangan digabung), type=EXPENSE, estimated=false.")
                appendLine("  note = nama barang, dirapikan dari singkatan, tambah \"x2\" dst kalau jumlahnya lebih dari 1.")
                appendLine("  amount = harga total baris itu (jumlah x harga satuan) SEBELUM diskon.")
                appendLine("  Tambahkan \"discount\" di item = potongan khusus barang itu (angka positif, 0 kalau tidak ada).")
                appendLine("  Tambahkan \"total\" di level atas JSON = TOTAL AKHIR yang dibayar setelah semua diskon dan pajak,")
                appendLine("  0 kalau tidak terbaca. JANGAN pakai uang tunai yang diserahkan, kembalian, DPP, atau poin.")
                appendLine("  Baris diskon, subtotal, pajak, total, tunai, dan kembalian BUKAN barang.")
                appendLine("  Nama toko, PT/CV penerbit, bank, alamat, telepon, NPWP, kasir, dan iklan juga BUKAN barang.")
                appendLine("  Hanya jika tidak ada baris barang (mis. slip EDC): satu item senilai total, note = nama toko singkat.")
                appendLine("  asset = aset tunai kalau dibayar TUNAI, selain itu kosong.")
                appendLine("  date = tanggal transaksi di struk (format Indonesia: hari.bulan.tahun) sebagai \"YYYY-MM-DD\",")
                appendLine("  atau kosong kalau tidak jelas.")
                appendLine("- Jika produk (bukan struk): total=0, satu item per jenis produk, note = merek, nama, ukuran dan jumlahnya,")
                appendLine("  amount = perkiraan harga eceran di Indonesia dikali jumlah, estimated=true.")
                appendLine("  Jika label harga terlihat di foto, pakai harga itu dan estimated=false.")
                appendLine(itemRules(availableCategories, availableAssets))
            }
            // Tanggal struk yang tidak masuk akal (salah baca) diabaikan
            val now = System.currentTimeMillis()
            val sane = (now - TimeUnit.DAYS.toMillis(366))..(now + TimeUnit.DAYS.toMillis(1))
            val root = askForJson(apiKey, model, prompt, base64Image)
            val items = applyReceiptTotal(root, itemsFrom(root, "Foto belanja"))
                .map { item -> item.copy(dateMs = item.dateMs?.takeIf { it in sane }) }
            Result.success(refinePrices(apiKey, model, items))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun itemRules(categories: List<String>, assets: List<String>): String =
        "Kategori tersedia: ${categories.joinToString(", ")}\n" +
            "Aset tersedia: ${assets.joinToString(", ")}\n" +
            "Jika harga tidak disebut, isi amount dengan perkiraan harga pasaran di Indonesia dan estimated=true.\n" +
            "TRANSFER hanya untuk pindah uang antar aset milik sendiri (tarik tunai, setor, pindah ke investasi): " +
            "asset = aset asal, toAsset = aset tujuan. Kirim uang ke orang lain tetap EXPENSE.\n" +
            "Balas HANYA dengan JSON valid: " +
            """{"items":[{"type":"EXPENSE, INCOME, atau TRANSFER","amount":integer_rupiah,"category":"kategori_terdekat","asset":"nama_aset_atau_kosong","toAsset":"aset_tujuan_transfer_atau_kosong","note":"catatan_singkat","estimated":false}]}"""

    private fun textPart(text: String) = JSONObject().put("text", text)

    private fun askForItems(
        apiKey: String,
        model: String,
        prompt: String,
        base64Image: String?,
        fallbackNote: String
    ): List<ParsedTransactionResult> = itemsFrom(askForJson(apiKey, model, prompt, base64Image), fallbackNote)

    private fun itemsFrom(root: JSONObject, fallbackNote: String): List<ParsedTransactionResult> {
        val array = root.getJSONArray("items")
        val items = (0 until array.length()).map { parseAiItem(array.getJSONObject(it), fallbackNote) }
        check(items.isNotEmpty()) { "Tidak ada barang/transaksi yang terbaca" }
        return items
    }

    /** Untuk struk: harga tiap barang dikurangi diskon dan disamakan dengan total yang dibayar. */
    private fun applyReceiptTotal(root: JSONObject, items: List<ParsedTransactionResult>): List<ParsedTransactionResult> {
        if (items.any { it.estimated }) return items
        val array = root.getJSONArray("items")
        val discounts = items.indices.map { abs(array.getJSONObject(it).optLong("discount", 0L)) }
        val split = ReceiptMath.split(items.map { it.amount }, discounts, root.optLong("total", 0L))
        val result = items.mapIndexed { i, item -> item.copy(amount = split.amounts[i]) }
        if (split.leftover <= 0L) return result
        return result + result.last().copy(
            amount = split.leftover,
            categoryHint = "Lainnya",
            note = "Selisih struk (cek barang yang terlewat)"
        )
    }

    private fun askForJson(apiKey: String, model: String, prompt: String, base64Image: String?): JSONObject {
        val parts = JSONArray().put(textPart(prompt))
        if (base64Image != null) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", base64Image)
                )
            )
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put(
                "generationConfig",
                JSONObject().put("temperature", 0.1).put("responseMimeType", "application/json")
            )
        return JSONObject(jsonOnly(callGemini(apiKey, model, body)))
    }

    /** Cek ulang harga perkiraan lewat Google Search. Kalau gagal, perkiraan awal dipakai. */
    private fun refinePrices(
        apiKey: String,
        model: String,
        items: List<ParsedTransactionResult>
    ): List<ParsedTransactionResult> {
        val targets = items.filter { it.estimated }
        if (targets.isEmpty()) return items
        return try {
            val list = targets.mapIndexed { i, it -> "$i. ${it.note}" }.joinToString("\n")
            val prompt = "Cari harga eceran terkini di Indonesia untuk daftar ini:\n$list\n" +
                """Balas HANYA JSON: {"prices":[integer_rupiah_sesuai_urutan]}"""
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(textPart(prompt)))))
                .put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            val prices = JSONObject(jsonOnly(callGemini(apiKey, model, body))).getJSONArray("prices")
            var next = 0
            items.map { item ->
                if (!item.estimated) item else {
                    val price = prices.optLong(next++, 0L)
                    if (price > 0L) item.copy(amount = price) else item
                }
            }
        } catch (_: Exception) {
            items
        }
    }

    private fun jsonOnly(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "Respon AI bukan JSON" }
        return raw.substring(start, end + 1)
    }

    private fun callGemini(apiKey: String, model: String, bodyJson: JSONObject): String {
        val cleanModel = model.trim().ifEmpty { "gemini-3.5-flash-lite" }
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
            return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
        }
    }

    private fun parseAiItem(json: JSONObject, fallbackNote: String): ParsedTransactionResult {
        val type = when (json.optString("type").uppercase()) {
            "INCOME" -> TransactionType.INCOME
            "TRANSFER" -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }
        return ParsedTransactionResult(
            type = type,
            amount = json.optLong("amount", 0L).coerceAtLeast(0L),
            categoryHint = json.optString("category", ""),
            assetHint = json.optString("asset", ""),
            note = json.optString("note", fallbackNote).ifBlank { fallbackNote },
            usedAi = true,
            estimated = json.optBoolean("estimated", false),
            toAssetHint = json.optString("toAsset", ""),
            dateMs = runCatching { DateHint.toMillis(LocalDate.parse(json.optString("date"))) }.getOrNull()
        )
    }

    /** Satu transaksi per baris, per titik koma, atau per koma-spasi ("1,5jt" tetap utuh). */
    private fun parseOfflineList(
        input: String,
        availableCategories: List<String>,
        availableAssets: List<String>,
        onTransferTab: Boolean
    ): List<ParsedTransactionResult> {
        val pieces = input.split(Regex("""\n|;|,\s+""")).map { it.trim() }.filter { it.isNotEmpty() }
        // Tanggal yang disebut berlaku juga untuk potongan berikutnya sampai ada tanggal lain
        var lastDate: Long? = null
        val items = pieces.map { piece ->
            val item = parseOffline(piece, availableCategories, availableAssets, onTransferTab)
            lastDate = item.dateMs ?: lastDate
            item.copy(dateMs = lastDate)
        }
        // Kalau ada potongan tanpa nominal, anggap seluruh teks satu transaksi
        return if (items.size > 1 && items.all { it.amount > 0L }) items
        else listOf(parseOffline(input, availableCategories, availableAssets, onTransferTab))
    }

    fun parseOffline(
        input: String,
        availableCategories: List<String>,
        availableAssets: List<String>,
        onTransferTab: Boolean = false
    ): ParsedTransactionResult {
        val lower = input.lowercase()
        val isIncome = listOf("gaji", "bonus", "masuk", "pemasukan", "terima", "dapat", "thr", "dividen")
            .any { lower.contains(it) }
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

        val amount = extractRupiahAmount(lower)
        val dateMs = DateHint.detect(input)?.let { DateHint.toMillis(it) }

        AiMemory.detectTransfer(input, availableAssets, onTransferTab)?.let { (from, to) ->
            return ParsedTransactionResult(
                type = TransactionType.TRANSFER,
                amount = amount,
                categoryHint = "",
                assetHint = from,
                note = input.trim(),
                usedAi = false,
                toAssetHint = to,
                dateMs = dateMs
            )
        }

        val matchedAsset = availableAssets.firstOrNull { asset ->
            lower.contains(asset.lowercase()) ||
                (asset.contains("cash", true) && (lower.contains("tunai") || lower.contains("dompet"))) ||
                (asset.contains("tabungan", true) && (lower.contains("bank") || lower.contains("bca") || lower.contains("bri") || lower.contains("mandiri") || lower.contains("transfer")))
        } ?: ""

        // Nama terpanjang menang, supaya nama kategori yang lebih lengkap tidak kalah
        val matchedCategory = availableCategories
            .filter { lower.contains(it.lowercase()) }
            .maxByOrNull { it.length } ?: guessCategoryByKeyword(lower, isIncome)

        return ParsedTransactionResult(
            type = type,
            amount = amount,
            categoryHint = matchedCategory,
            assetHint = matchedAsset,
            note = input.trim(),
            usedAi = false,
            dateMs = dateMs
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

    fun guessCategoryByKeyword(lower: String, isIncome: Boolean): String {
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
        // Struk itu panjang: sisi terpanjang dibuat besar supaya tulisan kecil tetap terbaca
        val maxDim = 2048
        fun open() = context.contentResolver.openInputStream(uri)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Mode bounds selalu mengembalikan null, jadi yang dicek hanya ukurannya
        val boundsStream = open() ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val original = open()?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null

        // Foto kamera sering tersimpan miring; putar sesuai info EXIF
        val degrees = runCatching {
            open()?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrNull() ?: 0f

        val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(degrees)
        }
        val result = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)

        val out = ByteArrayOutputStream()
        result.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
