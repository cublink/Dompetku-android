package com.cublink.dompetku

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import com.cublink.dompetku.data.local.DompetkuDatabase
import com.cublink.dompetku.data.local.SettingsDataStore
import com.cublink.dompetku.data.repository.DompetkuRepository
import com.cublink.dompetku.service.AiParserService
import com.cublink.dompetku.service.TelegramBotService
import com.cublink.dompetku.worker.ReminderScheduler
import com.cublink.dompetku.worker.TelegramPollingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DompetkuApp : Application() {
    val database: DompetkuDatabase by lazy { DompetkuDatabase.getInstance(this) }
    val repository: DompetkuRepository by lazy { DompetkuRepository(database) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val aiParserService: AiParserService by lazy { AiParserService(this) }
    val telegramBotService: TelegramBotService by lazy {
        TelegramBotService(repository, settingsDataStore, aiParserService)
    }

    private fun isTelegramProcess(): Boolean {
        return getProcessName().endsWith(":telebot")
    }

    override fun onCreate() {
        super.onCreate()
        if (isTelegramProcess()) {
            // Proses :telebot hanya memuat komponen minimal untuk terima & balas Telegram (hemat memori)
            return
        }
        ReminderScheduler.createNotificationChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            repository.ensureSeeded()
            val s = settingsDataStore.settingsFlow.first()
            if (s.telegramAutoSyncEnabled && s.telegramBotToken.isNotBlank()) {
                TelegramPollingService.syncState(this@DompetkuApp, true)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!isTelegramProcess() && level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // Saat aplikasi masuk background, lepaskan cache gambar UI agar penggunaan RAM minimal
            try {
                Coil.imageLoader(this).memoryCache?.clear()
            } catch (_: Exception) {
            }
        }
    }
}
