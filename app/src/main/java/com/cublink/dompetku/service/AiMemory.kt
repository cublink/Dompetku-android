package com.cublink.dompetku.service

import com.cublink.dompetku.data.model.TransactionType

/** Satu catatan lama yang dipakai AI sebagai "ingatan". Semua tetap di HP. */
data class PastEntry(
    val note: String,
    val type: TransactionType,
    val category: String,
    val asset: String
)

object AiMemory {
    private val ignored = setOf(
        "beli", "bayar", "untuk", "di", "ke", "dari", "pakai", "pake", "dengan", "dan", "yang",
        "hari", "ini", "tadi", "kemarin", "rp", "rb", "ribu", "jt", "juta",
        "cash", "tunai", "dompet", "tabungan", "bank"
    )

    private fun words(text: String): Set<String> =
        text.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length > 1 && it !in ignored }.toSet()

    /** Catatan lama paling mirip (minimal separuh katanya sama). history urut dari yang terbaru. */
    fun recall(note: String, type: TransactionType, history: List<PastEntry>): PastEntry? {
        val target = words(note)
        if (target.isEmpty() || type == TransactionType.TRANSFER) return null
        var best: PastEntry? = null
        var bestScore = 0.0
        history.filter { it.type == type }.forEach { past ->
            val other = words(past.note)
            val score = target.intersect(other).size.toDouble() / target.union(other).size
            if (score >= 0.5 && score > bestScore) {
                best = past
                bestScore = score
            }
        }
        return best
    }

    private fun aliases(asset: String): List<String> {
        val name = asset.lowercase()
        val own = listOf(name) + name.split("/").map { it.trim() }
        return own + when {
            "cash" in name || "dompet" in name -> listOf("cash", "tunai", "dompet")
            "tabungan" in name || "bank" in name -> listOf("tabungan", "bank", "rekening", "bca", "bri", "bni", "mandiri", "bpd")
            else -> emptyList()
        }
    }

    private fun assetIn(text: String, assets: List<String>): String? =
        assets.firstOrNull { asset -> aliases(asset).any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(text) } }

    private val spending = Regex("\\b(beli|bayar|jajan|belanja|makan|minum|gaji|bonus|terima|dapat)\\b")
    private val bareAmountWords = Regex("\\b(rp|rb|ribu|jt|juta|ratus|k|sebesar|sejumlah)\\b")

    /** Ucapan yang isinya cuma nominal, mis. "50 ribu": jenis transaksinya tidak bisa ditebak. */
    fun isBareAmount(input: String): Boolean =
        input.lowercase().replace(bareAmountWords, " ").none { it.isLetter() }

    /**
     * Mengenali pindah uang antar aset sendiri. Hasil: (asal atau "", tujuan).
     * [onTransferTab] = pengguna sedang di tab Transfer, jadi "50rb ke cash" sudah cukup.
     */
    fun detectTransfer(input: String, assets: List<String>, onTransferTab: Boolean = false): Pair<String, String>? {
        val lower = input.lowercase().trim()
        val cash = assetIn("cash", assets)
        val bank = assetIn("tabungan", assets)
        if (cash != null && bank != null) {
            if (Regex("\\btarik (tunai|uang)\\b").containsMatchIn(lower)) return bank to cash
            if (Regex("\\bsetor tunai\\b").containsMatchIn(lower)) return cash to bank
        }
        if (" ke " !in lower) return null
        val to = assetIn(lower.substringAfter(" ke "), assets) ?: return null
        val from = assetIn(lower.substringBefore(" ke "), assets)
        val verb = Regex("\\b(pindah|pindahkan|pindahin|transfer|tf|kirim)\\b").find(lower)?.value
        return when {
            // "bayar ... pakai cash ke warung" adalah belanja, bukan pindah uang
            spending.containsMatchIn(lower) -> null
            // Dua aset sendiri disebut: pasti pindah uang
            from != null && from != to -> from to to
            // "transfer ke bank ..." tanpa asal bisa berarti kirim ke orang lain
            onTransferTab || verb?.startsWith("pindah") == true -> "" to to
            else -> null
        }
    }
}
