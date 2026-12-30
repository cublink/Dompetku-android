package com.cublink.dompetku.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.MainActivity
import com.cublink.dompetku.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TelegramPollingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        if (pollingJob?.isActive != true) {
            pollingJob = scope.launch {
                val app = applicationContext as? DompetkuApp ?: return@launch
                while (isActive) {
                    val s = app.settingsDataStore.settingsFlow.first()
                    if (!s.telegramAutoSyncEnabled || s.telegramBotToken.isBlank()) {
                        stopSelf()
                        break
                    }
                    try {
                        app.telegramBotService.syncIncomingMessages(timeoutSec = 25)
                    } catch (_: Exception) {
                        delay(3000)
                    }
                    delay(500)
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bot Telegram Real-time",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Mendengarkan pesan bot Telegram secara langsung"
        }
        nm.createNotificationChannel(channel)

        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dompetku_logo)
            .setContentTitle("Dompetku Bot · Hemat Memori")
            .setContentText("Aktif di background untuk terima & balas pesan Telegram")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "dompetku_telegram_live"
        private const val NOTIF_ID = 2002

        fun syncState(context: Context, enabled: Boolean) {
            val intent = Intent(context, TelegramPollingService::class.java)
            try {
                if (enabled) {
                    context.startForegroundService(intent)
                } else {
                    context.stopService(intent)
                }
            } catch (_: Exception) {
                // Fallback ke WorkManager jika OS membatasi startForegroundService dari background
            }
        }
    }
}
