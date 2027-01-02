package com.cublink.dompetku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/** Widget daftar transaksi hari ini. */
class TransactionListWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                update(context.applicationContext, manager, ids)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TransactionListWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        @Suppress("DEPRECATION")
        private suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            // Template klik baris harus mutable supaya sistem bisa melengkapinya
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val rowTemplate = PendingIntent.getActivity(
                context,
                1,
                WidgetActions.intent(context, WidgetActions.OPEN),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable
            )
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
            val today = (context.applicationContext as DompetkuApp).repository
                .getTransactionsBetweenOnce(start.timeInMillis, end.timeInMillis - 1)
                .map { it.transaction }
            val income = today.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val expense = today.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            ids.forEach { id ->
                val service = Intent(context, TransactionListService::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                service.data = Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))
                val views = RemoteViews(context.packageName, R.layout.widget_list).apply {
                    setTextViewText(R.id.widget_income, "+${CurrencyFormatter.formatRupiah(income)}")
                    setTextViewText(R.id.widget_expense, "-${CurrencyFormatter.formatRupiah(expense)}")
                    setRemoteAdapter(R.id.widget_list, service)
                    setEmptyView(R.id.widget_list, R.id.widget_empty)
                    setPendingIntentTemplate(R.id.widget_list, rowTemplate)
                    setOnClickPendingIntent(R.id.widget_header, WidgetActions.pending(context, WidgetActions.OPEN))
                }
                manager.updateAppWidget(id, views)
            }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }
    }
}
