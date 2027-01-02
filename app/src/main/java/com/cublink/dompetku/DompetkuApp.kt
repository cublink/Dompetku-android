package com.cublink.dompetku

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import com.cublink.dompetku.data.local.DompetkuDatabase
import com.cublink.dompetku.data.local.SettingsDataStore
import com.cublink.dompetku.data.repository.DompetkuRepository
import com.cublink.dompetku.service.AiParserService
import com.cublink.dompetku.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.cublink.dompetku.widget.DailyBudgetWidget
import com.cublink.dompetku.widget.QuickInputWidget
import com.cublink.dompetku.widget.TransactionListWidget
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DompetkuApp : Application() {
    val database: DompetkuDatabase by lazy { DompetkuDatabase.getInstance(this) }
    val repository: DompetkuRepository by lazy { DompetkuRepository(database) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val aiParserService: AiParserService by lazy { AiParserService(this) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createNotificationChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            repository.ensureSeeded()
        }
        // Widget ikut diperbarui setiap data berubah
        CoroutineScope(Dispatchers.IO).launch {
            combine(
                repository.observeAssets(),
                repository.observeCategories(),
                repository.observeTransactions(),
                settingsDataStore.settingsFlow
            ) { _, _, _, _ -> }.collect {
                QuickInputWidget.refresh(this@DompetkuApp)
                TransactionListWidget.refresh(this@DompetkuApp)
                DailyBudgetWidget.refresh(this@DompetkuApp)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // Saat aplikasi masuk background, lepaskan cache gambar UI agar penggunaan RAM minimal
            try {
                Coil.imageLoader(this).memoryCache?.clear()
            } catch (_: Exception) {
            }
        }
    }
}
