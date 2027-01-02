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

    private val debtGeneric = setOf("hutang", "utang", "pinjaman", "cicilan", "angsuran", "kredit", "aset", "bank")
    private val debtNoun = "(hutang|utang|cicilan|angsuran|pinjaman|kredit|paylater|kur|kpr)"

    /** Kata pembeda nama aset hutang, mis. "Hutang KUR BRI" -> kur, bri. */
    private fun debtKeys(name: String): List<String> =
        name.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 1 && it !in debtGeneric }

    private fun hasWord(text: String, word: String) = Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text)

    /** Hasil pengenalan kalimat hutang. [debt] null = belum jelas hutang yang mana. */
    data class DebtIntent(val payment: Boolean, val debt: String?, val other: String?)

    /**
     * Mengenali bayar hutang dan pencairan pinjaman.
     * [assets] aset biasa, [debts] aset Hutang. [lastPaidFrom] / [lastPaidTo] = aset pasangan transaksi
     * terakhir hutang itu, dipakai kalau kalimatnya tidak menyebut asetnya.
     */
    fun detectDebt(
        input: String,
        assets: List<String>,
        debts: List<String>,
        lastPaidFrom: (String) -> String? = { null },
        lastPaidTo: (String) -> String? = { null }
    ): DebtIntent? {
        val text = input.lowercase()
        // Orang lain yang membayar ke pengguna bukan pembayaran hutang pengguna
        if (Regex("\\b(dibayar|terima pembayaran|ke saya|ke aku|bayar saya|bayar aku)\\b").containsMatchIn(text)) return null
        val named = debts.filter { debt -> debtKeys(debt).any { hasWord(text, it) } }
        val talksDebt = named.isNotEmpty() || Regex("\\b$debtNoun\\b").containsMatchIn(text)

        val payment = Regex("\\b(cicilan|angsuran|nyicil)\\b").containsMatchIn(text) ||
            (talksDebt && Regex("\\b(bayar|bayarin|membayar|lunasi|melunasi|pelunasan|cicil|setor)\\b").containsMatchIn(text))
        val disbursement = !payment && (
            (talksDebt && Regex("\\b(cair|pencairan|mencairkan)\\b").containsMatchIn(text)) ||
                Regex("\\b(dapat|terima|ambil) pinjaman\\b").containsMatchIn(text)
            )
        if (!payment && !disbursement) return null

        // Nama yang paling banyak cocok menang; kalau seri, belum jelas
        val best = named.groupBy { debt -> debtKeys(debt).count { hasWord(text, it) } }.maxByOrNull { it.key }?.value
        val debt = best?.singleOrNull() ?: debts.singleOrNull()

        // "pakai/dari/ke <aset>" lebih pasti; selain itu cari di kalimat tanpa nama hutangnya
        val marker = if (payment) "pakai|pake|dari|dengan|lewat|via" else "ke|masuk"
        val afterMarker = Regex("\\b($marker)\\b(.*)").find(text)?.groupValues?.get(2)
        val stripped = debts.flatMap(::debtKeys).fold(text) { acc, key -> acc.replace(Regex("\\b${Regex.escape(key)}\\b"), " ") }
        val spoken = afterMarker?.let { assetIn(it, assets) } ?: assetIn(stripped, assets)
        val remembered = debt?.let { if (payment) lastPaidFrom(it) else lastPaidTo(it) }?.takeIf { it in assets }
        val other = spoken ?: remembered ?: assetIn("cash", assets) ?: assets.firstOrNull()
        return DebtIntent(payment, debt, other)
    }
}
