package com.cublink.dompetku.data.model

/** Transaksi yang belum disimpan (dipakai untuk input banyak sekaligus). */
data class TransactionDraft(
    val type: TransactionType,
    val amount: Long,
    val assetId: Long,
    val categoryId: Long?,
    val note: String,
    val timestamp: Long,
    val receiptUri: String?,
    val source: TransactionSource,
    val estimated: Boolean = false,
    val toAssetId: Long? = null,
    val adminFee: Long = 0L
)

private val transferRoute = Regex("^.+? → .+?( · |$)")

/** Catatan transfer disimpan sebagai "Asal → Tujuan · catatan"; ambil catatannya saja. */
fun transferUserNote(note: String): String = note.replaceFirst(transferRoute, "")
