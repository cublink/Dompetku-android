package com.cublink.dompetku.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.runBlocking
import java.util.Calendar

class TransactionListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Row(val id: Long, val title: String, val subtitle: String, val amount: String, val color: Int)

    private class Factory(private val context: Context) : RemoteViewsFactory {
        private var rows: List<Row> = emptyList()

        override fun onCreate() {}

        // Dipanggil di thread latar oleh sistem, aman untuk membaca database
        override fun onDataSetChanged() {
            val repository = (context as DompetkuApp).repository
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
            rows = runBlocking {
                val assetNames = repository.getAssetsOnce().associate { it.id to it.name }
                repository.getTransactionsBetweenOnce(start.timeInMillis, end.timeInMillis - 1).map { item ->
                    val tx = item.transaction
                    val asset = item.asset?.name ?: "-"
                    val money = CurrencyFormatter.formatRupiah(tx.amount)
                    when (tx.type) {
                        TransactionType.INCOME ->
                            Row(tx.id, item.category?.name ?: "Lainnya", "Ke: $asset", "+$money", 0xFF86EFAC.toInt())
                        TransactionType.EXPENSE ->
                            Row(tx.id, item.category?.name ?: "Lainnya", "Dari: $asset", "-$money", 0xFFFCA5A5.toInt())
                        TransactionType.TRANSFER ->
                            Row(tx.id, "Transfer", "$asset → ${assetNames[tx.toAssetId] ?: "-"}", money, 0xFFFFFFFF.toInt())
                        TransactionType.ADJUSTMENT ->
                            Row(tx.id, "Penyesuaian", asset, if (tx.amount > 0L) "+$money" else money, 0xFFFFFFFF.toInt())
                    }
                }
            }
        }

        override fun onDestroy() {}

        override fun getCount() = rows.size

        override fun getViewAt(position: Int): RemoteViews? {
            val row = rows.getOrNull(position) ?: return null
            return RemoteViews(context.packageName, R.layout.widget_list_row).apply {
                setTextViewText(R.id.widget_row_title, row.title)
                setTextViewText(R.id.widget_row_subtitle, row.subtitle)
                setTextViewText(R.id.widget_row_amount, row.amount)
                setTextColor(R.id.widget_row_amount, row.color)
                setOnClickFillInIntent(R.id.widget_row, Intent())
            }
        }

        override fun getLoadingView(): RemoteViews? = null

        override fun getViewTypeCount() = 1

        override fun getItemId(position: Int) = rows.getOrNull(position)?.id ?: position.toLong()

        override fun hasStableIds() = true
    }
}
