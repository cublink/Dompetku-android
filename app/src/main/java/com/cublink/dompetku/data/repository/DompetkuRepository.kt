package com.cublink.dompetku.data.repository

import androidx.room.withTransaction
import com.cublink.dompetku.data.local.DompetkuDatabase
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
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
        return if (asset.id == 0L) assetDao.insert(asset) else {
            assetDao.update(asset)
            asset.id
        }
    }

    suspend fun deleteAsset(asset: AssetEntity) {
        assetDao.delete(asset)
    }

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

    suspend fun deleteTransaction(tx: TransactionEntity) {
        val reverseDelta = if (tx.type == TransactionType.INCOME) -tx.amount else tx.amount
        db.withTransaction {
            transactionDao.delete(tx)
            assetDao.adjustBalance(tx.assetId, reverseDelta)
        }
    }
}
