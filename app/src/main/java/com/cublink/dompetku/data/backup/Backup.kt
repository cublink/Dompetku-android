package com.cublink.dompetku.data.backup

import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.data.model.TransactionSource
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.BudgetPlan
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val assets: List<AssetEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val monthlyBudget: Long,
    /** null pada cadangan lama, supaya rencana yang ada tidak tertimpa. */
    val plan: BudgetPlan? = null
)

/** Format file cadangan (JSON). Foto struk dan API key sengaja tidak ikut. */
object BackupCodec {
    private const val APP = "dompetku"
    private const val VERSION = 2

    fun encode(data: BackupData): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("monthlyBudget", data.monthlyBudget)
        .apply {
            data.plan?.let {
                put(
                    "plan",
                    JSONObject()
                        .put("fixedIncome", it.fixedIncome).put("savingsPercent", it.savingsPercent)
                        .put("installment", it.installment).put("emergencyPercent", it.emergencyPercent)
                        .put("debtPercent", it.debtPercent)
                        .put("requiredCategories", JSONArray(it.requiredCategories.toList()))
                        .put("businessCategories", JSONArray(it.businessCategories.toList()))
                        .put("payday", it.payday)
                        .put(
                            "corrections",
                            JSONArray(it.corrections.map { span -> JSONArray(listOf(span.first, span.second)) })
                        )
                )
            }
        }
        .put("assets", JSONArray(data.assets.map {
            JSONObject()
                .put("id", it.id).put("name", it.name).put("type", it.type.name)
                .put("balance", it.balance).put("iconName", it.iconName)
                .put("colorHex", it.colorHex).put("createdAt", it.createdAt)
                .put("archived", it.archived)
        }))
        .put("categories", JSONArray(data.categories.map {
            JSONObject()
                .put("id", it.id).put("name", it.name).put("type", it.type.name)
                .put("iconName", it.iconName).put("colorHex", it.colorHex)
                .put("isDefault", it.isDefault).put("monthlyBudget", it.monthlyBudget)
        }))
        .put("transactions", JSONArray(data.transactions.map {
            JSONObject()
                .put("id", it.id).put("type", it.type.name).put("amount", it.amount)
                .put("assetId", it.assetId).put("categoryId", it.categoryId ?: JSONObject.NULL)
                .put("note", it.note).put("timestamp", it.timestamp).put("source", it.source.name)
                .put("toAssetId", it.toAssetId ?: JSONObject.NULL)
        }))
        .toString()

    private fun JSONObject.spans(): List<Pair<Long, Long>> {
        val array = optJSONArray("corrections")
        if (array != null) {
            return (0 until array.length()).map {
                val span = array.getJSONArray(it)
                span.getLong(0) to span.getLong(1)
            }
        }
        val start = optLong("periodStart")
        val end = optLong("periodEnd")
        return if (start > 0L && end > start) listOf(start to end) else emptyList()
    }

    private fun JSONObject.idSet(key: String): Set<Long> {
        val array = optJSONArray(key) ?: return emptySet()
        return (0 until array.length()).map { array.getLong(it) }.toSet()
    }

    /** Melempar exception jika file bukan cadangan Dompetku yang utuh. */
    fun decode(text: String): BackupData {
        val root = JSONObject(text)
        require(root.getString("app") == APP) { "Bukan file cadangan Dompetku" }
        require(root.getInt("version") <= VERSION) { "Cadangan dibuat oleh versi aplikasi yang lebih baru" }

        fun <T> list(key: String, map: (JSONObject) -> T): List<T> {
            val array = root.getJSONArray(key)
            return (0 until array.length()).map { map(array.getJSONObject(it)) }
        }
        fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)

        val assets = list("assets") {
            AssetEntity(
                id = it.getLong("id"),
                name = it.getString("name"),
                type = AssetType.valueOf(it.getString("type")),
                balance = it.getLong("balance"),
                iconName = it.getString("iconName"),
                colorHex = it.getLong("colorHex"),
                createdAt = it.getLong("createdAt"),
                archived = it.optBoolean("archived", false)
            )
        }
        val categories = list("categories") {
            CategoryEntity(
                id = it.getLong("id"),
                name = it.getString("name"),
                type = TransactionType.valueOf(it.getString("type")),
                iconName = it.getString("iconName"),
                colorHex = it.getLong("colorHex"),
                isDefault = it.getBoolean("isDefault"),
                monthlyBudget = it.getLong("monthlyBudget")
            )
        }
        val categoryIds = categories.map { it.id }.toSet()
        val transactions = list("transactions") {
            TransactionEntity(
                id = it.getLong("id"),
                type = TransactionType.valueOf(it.getString("type")),
                amount = it.getLong("amount"),
                assetId = it.getLong("assetId"),
                categoryId = it.longOrNull("categoryId")?.takeIf { id -> id in categoryIds },
                note = it.getString("note"),
                timestamp = it.getLong("timestamp"),
                source = TransactionSource.valueOf(it.getString("source")),
                toAssetId = it.longOrNull("toAssetId")
            )
        }
        val assetIds = assets.map { it.id }.toSet()
        require(assets.isNotEmpty() && transactions.all { it.assetId in assetIds }) { "File cadangan tidak lengkap" }

        val plan = root.optJSONObject("plan")?.let {
            BudgetPlan(
                fixedIncome = it.getLong("fixedIncome"),
                savingsPercent = it.getInt("savingsPercent"),
                installment = it.getLong("installment"),
                emergencyPercent = it.getInt("emergencyPercent"),
                debtPercent = it.getInt("debtPercent"),
                requiredCategories = it.idSet("requiredCategories"),
                businessCategories = it.idSet("businessCategories"),
                payday = it.optInt("payday", 25),
                corrections = it.spans()
            )
        }

        return BackupData(assets, categories, transactions, root.getLong("monthlyBudget"), plan)
    }
}
