package com.cublink.dompetku.util

import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionType

/** Mengubah data aplikasi menjadi masukan [BudgetMath]; dipakai Beranda dan menu Anggaran. */
object BudgetData {

    fun autoInstallment(assets: List<AssetEntity>, transactions: List<TransactionWithDetails>): Long {
        val debtIds = Debt.ids(assets)
        return BudgetMath.autoInstallment(
            assets.filter { it.type == AssetType.DEBT && !it.archived }.map { asset ->
                -asset.balance to transactions
                    .filter { Debt.isPayment(it.transaction, debtIds) && it.transaction.toAssetId == asset.id }
                    .map { it.transaction.amount }
            }
        )
    }

    fun status(
        plan: BudgetPlan,
        manualBudget: Long,
        assets: List<AssetEntity>,
        transactions: List<TransactionWithDetails>,
        now: Long = System.currentTimeMillis(),
        categories: List<CategoryEntity> = emptyList()
    ): BudgetMath.Status {
        val debtIds = Debt.ids(assets)
        val records = transactions.mapNotNull {
            val tx = it.transaction
            val kind = when {
                Debt.isPayment(tx, debtIds) -> BudgetMath.Kind.DEBT_PAYMENT
                tx.type == TransactionType.INCOME -> BudgetMath.Kind.INCOME
                tx.type == TransactionType.EXPENSE -> BudgetMath.Kind.EXPENSE
                else -> return@mapNotNull null
            }
            BudgetMath.Record(tx.timestamp, kind, tx.amount, it.category?.name ?: "Lainnya", tx.categoryId)
        }
        return BudgetMath.status(plan, manualBudget, records, autoInstallment(assets, transactions), now,
            // Batas kategori ikut menempel di transaksi; daftar kategori melengkapi yang belum ada transaksinya
            (transactions.mapNotNull { it.category } + categories).associate { it.id to it.monthlyBudget })
    }
}
