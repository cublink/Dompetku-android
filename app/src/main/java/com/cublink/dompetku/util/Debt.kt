package com.cublink.dompetku.util

import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionType

/** Aturan hutang: hanya transfer antara aset biasa dan aset Hutang. */
object Debt {
    const val PAYMENT = "Bayar Hutang"
    const val DISBURSEMENT = "Pencairan Pinjaman"

    fun ids(assets: List<AssetEntity>): Set<Long> =
        assets.filter { it.type == AssetType.DEBT }.map { it.id }.toSet()

    fun isPayment(tx: TransactionEntity, debtIds: Set<Long>): Boolean =
        tx.type == TransactionType.TRANSFER && tx.toAssetId in debtIds && tx.assetId !in debtIds

    /** Nama khusus untuk transfer yang menyangkut hutang; null untuk transaksi lain. */
    fun label(tx: TransactionEntity, debtIds: Set<Long>): String? = when {
        isPayment(tx, debtIds) -> PAYMENT
        tx.type == TransactionType.TRANSFER && tx.assetId in debtIds && tx.toAssetId !in debtIds -> DISBURSEMENT
        else -> null
    }
}
