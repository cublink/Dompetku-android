package com.cublink.dompetku

import android.app.Application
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

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createNotificationChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            repository.ensureSeeded()
            val s = settingsDataStore.settingsFlow.first()
            if (s.telegramAutoSyncEnabled && s.telegramBotToken.isNotBlank()) {
                TelegramPollingService.syncState(this@DompetkuApp, true)
            }
        }
    }
}
