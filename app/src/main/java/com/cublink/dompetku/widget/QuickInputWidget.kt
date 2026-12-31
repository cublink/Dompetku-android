package com.cublink.dompetku.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.R
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Widget saldo + tombol Suara, Foto, Manual. */
class QuickInputWidget : AppWidgetProvider() {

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
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickInputWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        private suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val total = (context.applicationContext as DompetkuApp).repository.getAssetsOnce()
                .filterNot { it.archived }.sumOf { it.balance }
            val views = RemoteViews(context.packageName, R.layout.widget_quick).apply {
                setTextViewText(R.id.widget_balance, "Saldo: ${CurrencyFormatter.formatRupiah(total)}")
                setOnClickPendingIntent(R.id.widget_root, WidgetActions.pending(context, WidgetActions.OPEN))
                setOnClickPendingIntent(R.id.widget_btn_voice, WidgetActions.pending(context, WidgetActions.VOICE))
                setOnClickPendingIntent(R.id.widget_btn_photo, WidgetActions.pending(context, WidgetActions.PHOTO))
                setOnClickPendingIntent(R.id.widget_btn_manual, WidgetActions.pending(context, WidgetActions.MANUAL))
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
