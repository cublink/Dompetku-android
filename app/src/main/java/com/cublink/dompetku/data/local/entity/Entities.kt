package com.cublink.dompetku.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: AssetType,
    val balance: Long,
    val photoUri: String? = null,
    val iconName: String = "Wallet",
    val colorHex: Long = 0xFF10B981,
    val createdAt: Long = System.currentTimeMillis(),
    /** Diarsipkan: disembunyikan dari pilihan & total, riwayatnya tetap ada. */
    val archived: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: TransactionType,
    val iconName: String = "Category",
    val colorHex: Long = 0xFF3B82F6,
    val isDefault: Boolean = false,
    val monthlyBudget: Long = 0L
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("assetId"),
        Index("categoryId"),
        Index("timestamp")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val amount: Long,
    val assetId: Long,
    val categoryId: Long?,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val receiptPhotoUri: String? = null,
    val source: TransactionSource = TransactionSource.MANUAL,
    val toAssetId: Long? = null
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "assetId",
        entityColumn = "id"
    )
    val asset: AssetEntity?,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?
)
