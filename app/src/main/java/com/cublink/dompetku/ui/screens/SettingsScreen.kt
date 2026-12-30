package com.cublink.dompetku.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cublink.dompetku.data.local.AvailableAiModels
import com.cublink.dompetku.data.local.UserSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onSaveAiConfig: (String, String) -> Unit,
    onTestAi: (String, String) -> Unit,
    onSaveGoogleClientId: (String) -> Unit,
    onSaveTelegramConfig: (String, String, Boolean, Boolean) -> Unit,
    onSyncTelegramNow: () -> Unit,
    onTestTelegram: () -> Unit,
    onSaveAlarmConfig: (Boolean, Int, Int) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    var geminiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var selectedModel by remember(settings.selectedAiModel) { mutableStateOf(settings.selectedAiModel) }
    var googleClientId by remember(settings.googleWebClientId) { mutableStateOf(settings.googleWebClientId) }

    var botToken by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var chatId by remember(settings.telegramChatId) { mutableStateOf(settings.telegramChatId) }
    var autoSync by remember(settings.telegramAutoSyncEnabled) { mutableStateOf(settings.telegramAutoSyncEnabled) }
    var notifyOnTx by remember(settings.telegramNotifyOnTx) { mutableStateOf(settings.telegramNotifyOnTx) }

    var alarmEnabled by remember(settings.alarmEnabled) { mutableStateOf(settings.alarmEnabled) }
    var alarmHour by remember(settings.alarmHour) { mutableIntStateOf(settings.alarmHour) }
    var alarmMinute by remember(settings.alarmMinute) { mutableIntStateOf(settings.alarmMinute) }

    LaunchedEffect(settings) {
        geminiKey = settings.geminiApiKey
        selectedModel = settings.selectedAiModel
        botToken = settings.telegramBotToken
        chatId = settings.telegramChatId
        autoSync = settings.telegramAutoSyncEnabled
        notifyOnTx = settings.telegramNotifyOnTx
        alarmEnabled = settings.alarmEnabled
        alarmHour = settings.alarmHour
        alarmMinute = settings.alarmMinute
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "Pengaturan",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Akun Google / Profil
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.userPhotoUrl.isNotBlank()) {
                        AsyncImage(
                            model = settings.userPhotoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(settings.userName.ifBlank { "Pengguna" }, fontWeight = FontWeight.Bold)
                        Text(
                            settings.userEmail.ifBlank { "Mode Lokal" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onSignOut) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Keluar")
                    }
                }
            }
        }

        // Konfigurasi AI + Ganti Model
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("AI Scan Struk & Suara (Gratis)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Masukkan Gemini API Key gratis dari Google AI Studio. Jika kosong, input teks & suara tetap berjalan memakai parser lokal offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Pilih Model AI (bisa diganti kapan saja):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvailableAiModels.presets.forEach { (id, _) ->
                            FilterChip(
                                selected = selectedModel == id,
                                onClick = { selectedModel = id },
                                label = { Text(id) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = selectedModel,
                        onValueChange = { selectedModel = it },
                        label = { Text("Atau ketik nama model kustom") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveAiConfig(geminiKey, selectedModel) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Simpan AI")
                        }
                        OutlinedButton(
                            onClick = { onTestAi(geminiKey, selectedModel) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Koneksi AI")
                        }
                    }
                }
            }
        }

        // Google Web Client ID (Opsional untuk Login Google)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Login Google (Web Client ID)", fontWeight = FontWeight.Bold)
                    Text(
                        "Isi Web Client ID dari Google Cloud Console (OAuth 2.0) jika ingin mengaktifkan Sign-In akun Google penuh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = googleClientId,
                        onValueChange = { googleClientId = it },
                        label = { Text("xxxx.apps.googleusercontent.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveGoogleClientId(googleClientId) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simpan Web Client ID")
                    }
                }
            }
        }

        // Bot Telegram Dua Arah
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Send, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Bot Telegram (Dua Arah)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Buat bot di @BotFather, masukkan Token & Chat ID kamu. Kirim pesan seperti \"kopi 25rb cash\" atau \"/saldo\" di Telegram.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = botToken,
                        onValueChange = { botToken = it },
                        label = { Text("Telegram Bot Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Telegram Chat ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notif otomatis saat catat transaksi", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = notifyOnTx, onCheckedChange = { notifyOnTx = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bot aktif real-time (masuk langsung)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoSync, onCheckedChange = { autoSync = it })
                    }
                    Button(
                        onClick = { onSaveTelegramConfig(botToken, chatId, autoSync, notifyOnTx) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simpan Pengaturan Telegram")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onTestTelegram, modifier = Modifier.weight(1f)) {
                            Text("Test Kirim")
                        }
                        OutlinedButton(onClick = onSyncTelegramNow, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync Sekarang")
                        }
                    }
                }
            }
        }

        // Alarm Pengingat Harian
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Alarm Pengingat Harian", fontWeight = FontWeight.Bold)
                                Text(
                                    String.format("Jam %02d:%02d setiap hari", alarmHour, alarmMinute),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = alarmEnabled,
                            onCheckedChange = {
                                alarmEnabled = it
                                onSaveAlarmConfig(it, alarmHour, alarmMinute)
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    alarmHour = h
                                    alarmMinute = m
                                    onSaveAlarmConfig(alarmEnabled, h, m)
                                },
                                alarmHour,
                                alarmMinute,
                                true
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ubah Jam Pengingat")
                    }
                }
            }
        }
    }
}
