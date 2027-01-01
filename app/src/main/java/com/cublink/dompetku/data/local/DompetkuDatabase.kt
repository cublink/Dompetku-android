package com.cublink.dompetku.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cublink.dompetku.data.local.dao.AssetDao
import com.cublink.dompetku.data.local.dao.CategoryDao
import com.cublink.dompetku.data.local.dao.TransactionDao
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DompetkuConverters {
    @TypeConverter fun fromAssetType(v: AssetType): String = v.name
    @TypeConverter fun toAssetType(v: String): AssetType = AssetType.valueOf(v)

    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromTransactionSource(v: TransactionSource): String = v.name
    @TypeConverter fun toTransactionSource(v: String): TransactionSource = TransactionSource.valueOf(v)
}

@Database(
    entities = [AssetEntity::class, CategoryEntity::class, TransactionEntity::class],
    version = 4,
    exportSchema = false
)
@TypeConverters(DompetkuConverters::class)
abstract class DompetkuDatabase : RoomDatabase() {
    abstract fun assetDao(): AssetDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: DompetkuDatabase? = null
        private val seedMutex = kotlinx.coroutines.sync.Mutex()

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN monthlyBudget INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN toAssetId INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assets ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): DompetkuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DompetkuDatabase::class.java,
                    "dompetku.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }

    suspend fun seedDefaults() {
        seedMutex.lock()
        try {
            // Bersihkan duplikat jika pernah terjadi dari versi sebelumnya
            openHelper.writableDatabase.execSQL(
                "DELETE FROM categories WHERE id NOT IN (SELECT MIN(id) FROM categories GROUP BY name, type)"
            )

            // Kategori hutang diganti aset tipe Hutang; transaksi lamanya pindah ke "Lainnya"
            val oldDebt = "SELECT id FROM categories WHERE name = 'Cicilan & Utang' AND type = 'EXPENSE'"
            openHelper.writableDatabase.execSQL(
                "UPDATE transactions SET categoryId = (SELECT id FROM categories " +
                    "WHERE name = 'Lainnya' AND type = 'EXPENSE' LIMIT 1) WHERE categoryId IN ($oldDebt)"
            )
            openHelper.writableDatabase.execSQL("DELETE FROM categories WHERE id IN ($oldDebt)")

            val assetDao = assetDao()
            if (assetDao.getAllOnce().isEmpty()) {
            assetDao.insertAll(
                listOf(
                    AssetEntity(
                        name = "Cash / Dompet",
                        type = AssetType.CASH,
                        balance = 0L,
                        iconName = "Payments",
                        colorHex = 0xFF10B981
                    ),
                    AssetEntity(
                        name = "Tabungan Bank",
                        type = AssetType.SAVINGS,
                        balance = 0L,
                        iconName = "AccountBalance",
                        colorHex = 0xFF3B82F6
                    ),
                    AssetEntity(
                        name = "Investasi",
                        type = AssetType.INVESTMENT,
                        balance = 0L,
                        iconName = "TrendingUp",
                        colorHex = 0xFF8B5CF6
                    )
                )
            )
        }

        val categoryDao = categoryDao()
        if (categoryDao.getByTypeOnce(TransactionType.INCOME).isEmpty()) {
            categoryDao.insertAll(
                listOf(
                    CategoryEntity(name = "Gaji", type = TransactionType.INCOME, iconName = "Work", colorHex = 0xFF10B981, isDefault = true),
                    CategoryEntity(name = "Bonus", type = TransactionType.INCOME, iconName = "CardGiftcard", colorHex = 0xFF059669, isDefault = true),
                    CategoryEntity(name = "Hasil Investasi", type = TransactionType.INCOME, iconName = "TrendingUp", colorHex = 0xFF8B5CF6, isDefault = true),
                    CategoryEntity(name = "Lainnya", type = TransactionType.INCOME, iconName = "AddCircle", colorHex = 0xFF64748B, isDefault = true)
                )
            )
        }

        if (categoryDao.getByTypeOnce(TransactionType.EXPENSE).isEmpty()) {
            categoryDao.insertAll(
                listOf(
                    CategoryEntity(name = "Makan & Minum", type = TransactionType.EXPENSE, iconName = "Restaurant", colorHex = 0xFFF59E0B, isDefault = true),
                    CategoryEntity(name = "Transportasi", type = TransactionType.EXPENSE, iconName = "DirectionsCar", colorHex = 0xFF3B82F6, isDefault = true),
                    CategoryEntity(name = "Belanja", type = TransactionType.EXPENSE, iconName = "ShoppingBag", colorHex = 0xFFEC4899, isDefault = true),
                    CategoryEntity(name = "Tagihan & Pulsa", type = TransactionType.EXPENSE, iconName = "ReceiptLong", colorHex = 0xFFEF4444, isDefault = true),
                    CategoryEntity(name = "Hiburan", type = TransactionType.EXPENSE, iconName = "Movie", colorHex = 0xFF8B5CF6, isDefault = true),
                    CategoryEntity(name = "Kesehatan", type = TransactionType.EXPENSE, iconName = "MedicalServices", colorHex = 0xFF14B8A6, isDefault = true),
                    CategoryEntity(name = "Lainnya", type = TransactionType.EXPENSE, iconName = "Category", colorHex = 0xFF64748B, isDefault = true)
                )
            )
        }
            // Kategori untuk pendapatan tidak tetap; ditambahkan juga pada data lama
            val extras = listOf(
                CategoryEntity(name = "Fee", type = TransactionType.INCOME, iconName = "Work", colorHex = 0xFF0EA5E9, isDefault = true),
                CategoryEntity(name = "Gojek", type = TransactionType.INCOME, iconName = "DirectionsCar", colorHex = 0xFF16A34A, isDefault = true),
                CategoryEntity(name = "Operasional Gojek", type = TransactionType.EXPENSE, iconName = "DirectionsCar", colorHex = 0xFF15803D, isDefault = true)
            )
            val missing = extras.filter { extra ->
                categoryDao.getByTypeOnce(extra.type).none { it.name.equals(extra.name, ignoreCase = true) }
            }
            if (missing.isNotEmpty()) categoryDao.insertAll(missing)
        } finally {
            seedMutex.unlock()
        }
    }
}
