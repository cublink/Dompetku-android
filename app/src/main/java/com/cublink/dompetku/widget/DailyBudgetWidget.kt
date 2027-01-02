package com.cublink.dompetku.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.R
import com.cublink.dompetku.util.BudgetData
import com.cublink.dompetku.util.CurrencyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Widget jatah belanja harian, angkanya sama dengan kartu di menu Anggaran. */
class DailyBudgetWidget : AppWidgetProvider() {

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
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyBudgetWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        private suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as DompetkuApp
            val settings = app.settingsDataStore.settingsFlow.first()
            val status = BudgetData.status(
                settings.budgetPlan,
                settings.monthlyBudget,
                app.repository.getAssetsOnce(),
                app.repository.observeTransactions().first(),
                categories = app.repository.observeCategories().first()
            )
            val ready = status.budget > 0L || status.hasPlan
            val rupiah = { value: Long -> CurrencyFormatter.formatRupiah(value) }
            val left = status.todayLeft
            val views = RemoteViews(context.packageName, R.layout.widget_budget).apply {
                setTextViewText(
                    R.id.widget_budget_left,
                    when {
                        !ready -> "Atur anggaran"
                        left < 0L -> "Lewat ${rupiah(-left)}"
                        else -> "Sisa ${rupiah(left)}"
                    }
                )
                setViewVisibility(R.id.widget_budget_rows, if (ready) View.VISIBLE else View.GONE)
                setViewVisibility(
                    R.id.widget_budget_tomorrow_row,
                    if (status.period.daysLeft > 1) View.VISIBLE else View.GONE
                )
                setTextViewText(R.id.widget_budget_share, rupiah(status.todayShare))
                setTextViewText(R.id.widget_budget_spent, rupiah(status.todaySpent))
                setTextViewText(R.id.widget_budget_tomorrow, rupiah(status.tomorrowShare))
                setOnClickPendingIntent(R.id.widget_budget_root, WidgetActions.pending(context, WidgetActions.OPEN))
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
