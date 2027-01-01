package com.cublink.dompetku.data.repository

import androidx.room.withTransaction
import com.cublink.dompetku.data.backup.BackupData
import com.cublink.dompetku.data.local.DompetkuDatabase
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionDraft
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

class DompetkuRepository(private val db: DompetkuDatabase) {
    private val assetDao = db.assetDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()

    fun observeAssets(): Flow<List<AssetEntity>> = assetDao.observeAll()
    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()
    fun observeTransactions(): Flow<List<TransactionWithDetails>> = transactionDao.observeAllWithDetails()

    suspend fun ensureSeeded() {
        db.seedDefaults()
    }

    suspend fun getAssetsOnce(): List<AssetEntity> = assetDao.getAllOnce()
    suspend fun getCategoriesByTypeOnce(type: TransactionType): List<CategoryEntity> = categoryDao.getByTypeOnce(type)
    suspend fun getTransactionsBetweenOnce(startMs: Long, endMs: Long): List<TransactionWithDetails> =
        transactionDao.getBetweenOnce(startMs, endMs)

    suspend fun saveAsset(asset: AssetEntity): Long {
        if (asset.id == 0L) return assetDao.insert(asset)
        // Perubahan saldo tidak ditimpa diam-diam, tapi dicatat sebagai Penyesuaian
        db.withTransaction {
            val current = assetDao.getById(asset.id) ?: return@withTransaction
            assetDao.update(asset.copy(balance = current.balance))
            val difference = asset.balance - current.balance
            if (difference != 0L) {
                val tx = TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = difference,
                    assetId = asset.id,
                    categoryId = null,
                    note = "Sesuaikan saldo"
                )
                transactionDao.insert(tx)
                applyBalance(tx, 1)
            }
        }
        return asset.id
    }

    /** Aset yang sudah punya riwayat tidak pernah dihapus, hanya diarsipkan. */
    suspend fun deleteAsset(asset: AssetEntity) {
        db.withTransaction {
            if (assetDao.countTransactions(asset.id) > 0) assetDao.setArchived(asset.id, true)
            else assetDao.delete(asset)
        }
    }

    suspend fun setAssetArchived(assetId: Long, archived: Boolean) = assetDao.setArchived(assetId, archived)

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insert(category)

    suspend fun deleteCategory(category: CategoryEntity) {
        if (!category.isDefault) categoryDao.delete(category)
    }

    suspend fun updateCategoryIcon(categoryId: Long, icon: String, color: Long) =
        categoryDao.updateIcon(categoryId, icon, color)

    suspend fun updateCategoryBudget(categoryId: Long, budget: Long) {
        categoryDao.updateBudget(categoryId, budget.coerceAtLeast(0L))
    }

    suspend fun recordTransaction(
        type: TransactionType,
        amount: Long,
        assetId: Long,
        categoryId: Long?,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        receiptPhotoUri: String? = null,
        source: TransactionSource = TransactionSource.MANUAL
    ): Long {
        val delta = if (type == TransactionType.INCOME) amount else -amount
        return db.withTransaction {
            val id = transactionDao.insert(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    assetId = assetId,
                    categoryId = categoryId,
                    note = note,
                    timestamp = timestamp,
                    receiptPhotoUri = receiptPhotoUri,
                    source = source
                )
            )
            assetDao.adjustBalance(assetId, delta)
            id
        }
    }

    suspend fun snapshot(monthlyBudget: Long): BackupData = db.withTransaction {
        BackupData(assetDao.getAllOnce(), categoryDao.getAllOnce(), transactionDao.getAllOnce(), monthlyBudget)
    }

    /** Mengganti seluruh data. Jika ada yang gagal, data lama tetap utuh. */
    suspend fun restore(data: BackupData) {
        db.withTransaction {
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            assetDao.deleteAll()
            assetDao.insertAll(data.assets)
            categoryDao.insertAll(data.categories)
            data.transactions.forEach { transactionDao.insert(it) }
        }
        // Cadangan lama masih bisa berisi kategori hutang
        db.seedDefaults()
    }

    suspend fun recordAll(drafts: List<TransactionDraft>) {
        db.withTransaction {
            drafts.forEach {
                if (it.type == TransactionType.TRANSFER) {
                    transfer(it)
                } else {
                    recordTransaction(
                        it.type, it.amount, it.assetId, it.categoryId, it.note,
                        it.timestamp, it.receiptUri, it.source
                    )
                }
            }
        }
    }

    /** Pindah saldo antar aset; biaya admin dicatat terpisah sebagai pengeluaran. */
    private suspend fun transfer(d: TransactionDraft) {
        val toId = d.toAssetId ?: return
        val tx = TransactionEntity(
            type = TransactionType.TRANSFER,
            amount = d.amount,
            assetId = d.assetId,
            categoryId = null,
            note = d.note,
            timestamp = d.timestamp,
            receiptPhotoUri = d.receiptUri,
            source = d.source,
            toAssetId = toId
        )
        transactionDao.insert(tx)
        applyBalance(tx, 1)
        if (d.adminFee > 0L) {
            val expense = categoryDao.getByTypeOnce(TransactionType.EXPENSE)
            val category = expense.firstOrNull { it.name.equals("Lainnya", ignoreCase = true) } ?: expense.firstOrNull()
            recordTransaction(
                TransactionType.EXPENSE, d.adminFee, d.assetId, category?.id,
                "Biaya admin ${d.note}", d.timestamp
            )
        }
    }

    /** direction 1 = terapkan ke saldo, -1 = batalkan. */
    private suspend fun applyBalance(tx: TransactionEntity, direction: Int) {
        val delta = when (tx.type) {
            TransactionType.INCOME, TransactionType.ADJUSTMENT -> tx.amount
            TransactionType.EXPENSE, TransactionType.TRANSFER -> -tx.amount
        }
        assetDao.adjustBalance(tx.assetId, delta * direction)
        if (tx.type == TransactionType.TRANSFER) {
            tx.toAssetId?.let { assetDao.adjustBalance(it, tx.amount * direction) }
        }
    }

    suspend fun updateTransactions(updated: List<TransactionEntity>) {
        db.withTransaction {
            updated.forEach { new ->
                val old = transactionDao.getById(new.id) ?: return@forEach
                applyBalance(old, -1)
                transactionDao.update(new)
                applyBalance(new, 1)
            }
        }
    }

    suspend fun deleteTransaction(tx: TransactionEntity) {
        db.withTransaction {
            transactionDao.delete(tx)
            applyBalance(tx, -1)
        }
    }

    suspend fun deleteTransactions(list: List<TransactionEntity>) {
        db.withTransaction { list.forEach { deleteTransaction(it) } }
    }
}
