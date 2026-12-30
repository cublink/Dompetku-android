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
    val estimated: Boolean = false
)
