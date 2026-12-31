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
import com.cublink.dompetku.R

/** Widget daftar transaksi hari ini. */
class TransactionListWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TransactionListWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        @Suppress("DEPRECATION")
        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            // Template klik baris harus mutable supaya sistem bisa melengkapinya
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val rowTemplate = PendingIntent.getActivity(
                context,
                1,
                WidgetActions.intent(context, WidgetActions.OPEN),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable
            )
            ids.forEach { id ->
                val service = Intent(context, TransactionListService::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                service.data = Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))
                val views = RemoteViews(context.packageName, R.layout.widget_list).apply {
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
