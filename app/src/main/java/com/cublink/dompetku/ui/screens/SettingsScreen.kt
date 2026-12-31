package com.cublink.dompetku.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FileDownload
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import coil.compose.AsyncImage
import com.cublink.dompetku.BuildConfig
import com.cublink.dompetku.data.local.AvailableAiModels
import com.cublink.dompetku.data.local.UserSettings
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.components.CategorySection
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite

private enum class ActiveSettingsDialog {
    NONE, AI, GOOGLE, ALARM, HELP
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onSaveAiConfig: (String, String) -> Unit,
    onTestAi: (String, String) -> Unit,
    onSaveGoogleClientId: (String) -> Unit,
    onSignInGoogle: () -> Unit,
    onSaveAlarmConfig: (Boolean, Int, Int) -> Unit,
    onSignOut: () -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    categories: List<CategoryEntity>,
    onAddCategory: (String, TransactionType, Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSaveCategoryIcon: (CategoryEntity, String, Long) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit
) {
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf(ActiveSettingsDialog.NONE) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportBackup) }
    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingImport = uri }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Ganti semua data?") },
            text = { Text("Semua aset, kategori, dan transaksi saat ini akan diganti dengan isi file cadangan.") },
            confirmButton = {
                TextButton(onClick = {
                    onImportBackup(uri)
                    pendingImport = null
                }) { Text("Impor") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Batal") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                ),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Kartu Profil
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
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
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CardBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.userName.ifBlank { "Pengguna Dompetku" },
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = settings.userEmail.ifBlank { "Mode Lokal (Offline)" },
                            fontSize = 12.sp,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFF4B2222)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Logout,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Keluar", color = Color(0xFFEF4444), fontSize = 12.sp)
                    }
                }
            }
        }

        // Grup AI & Fitur
        item {
            SettingsGroupCard(title = "AI & Integrasi") {
                SettingsRowItem(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "AI Scan Struk & Suara",
                    subtitle = if (settings.geminiApiKey.isNotBlank()) "Aktif · ${settings.selectedAiModel}" else "Gemini API Key · ${settings.selectedAiModel}",
                    onClick = { activeDialog = ActiveSettingsDialog.AI }
                )
            }
        }

        // Grup Akun & Sinkronisasi
        item {
            SettingsGroupCard(title = "Akun & Sinkronisasi") {
                SettingsRowItem(
                    icon = Icons.Outlined.Key,
                    title = "Login Google",
                    subtitle = when {
                        !settings.isGuestMode && settings.userEmail.contains("@") -> "Terhubung: ${settings.userEmail}"
                        settings.googleWebClientId.isNotBlank() -> "Web Client ID siap · Ketuk untuk Login"
                        else -> "Web Client ID belum diatur"
                    },
                    onClick = { activeDialog = ActiveSettingsDialog.GOOGLE }
                )
            }
        }

        item {
            SettingsGroupCard(title = "Kategori Transaksi") {
                CategorySection(categories, onAddCategory, onDeleteCategory, onSaveCategoryIcon)
            }
        }

        // Grup Preferensi Aplikasi
        item {
            SettingsGroupCard(title = "Preferensi Aplikasi") {
                SettingsRowItem(
                    icon = Icons.Outlined.Palette,
                    title = "Tema",
                    trailingValue = if (settings.lightTheme) "Terang" else "Gelap",
                    onClick = { onToggleTheme(!settings.lightTheme) }
                )
                HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
                SettingsRowItem(
                    icon = Icons.Outlined.Payments,
                    title = "Mata Uang",
                    trailingValue = "IDR (Rp)",
                    onClick = {}
                )
                HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
                SettingsRowItem(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifikasi & Pengingat",
                    subtitle = if (settings.alarmEnabled) {
                        String.format("Aktif setiap jam %02d:%02d", settings.alarmHour, settings.alarmMinute)
                    } else "Nonaktif",
                    onClick = { activeDialog = ActiveSettingsDialog.ALARM }
                )
            }
        }

        item {
            SettingsGroupCard(title = "Data & Cadangan") {
                SettingsRowItem(
                    icon = Icons.Outlined.FileUpload,
                    title = "Cadangkan Data",
                    subtitle = "Simpan ke file (HP atau Google Drive)",
                    onClick = {
                        val date = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
                        createBackup.launch("dompetku-$date.json")
                    }
                )
                HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
                SettingsRowItem(
                    icon = Icons.Outlined.FileDownload,
                    title = "Impor Data",
                    subtitle = "Pulihkan dari file cadangan",
                    onClick = { openBackup.launch(arrayOf("*/*")) }
                )
            }
        }

        // Grup Tentang
        item {
            SettingsGroupCard(title = "Tentang") {
                SettingsRowItem(
                    icon = Icons.Outlined.HelpOutline,
                    title = "Bantuan & Panduan",
                    onClick = { activeDialog = ActiveSettingsDialog.HELP }
                )
                HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
                SettingsRowItem(
                    icon = Icons.Outlined.Info,
                    title = "Versi Aplikasi",
                    trailingValue = BuildConfig.VERSION_NAME,
                    showChevron = false,
                    onClick = {}
                )
            }
        }
    }

    // Dialog AI
    if (activeDialog == ActiveSettingsDialog.AI) {
        var geminiKey by remember { mutableStateOf(settings.geminiApiKey) }
        var selectedModel by remember { mutableStateOf(settings.selectedAiModel) }
        var customModel by remember {
            mutableStateOf(AvailableAiModels.presets.none { it.first == settings.selectedAiModel })
        }
        var modelMenuOpen by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            containerColor = CharcoalSurface,
            title = { Text("AI Scan Struk & Suara", color = PureWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Masukkan Gemini API Key gratis dari Google AI Studio. Jika kosong, input teks & suara tetap berjalan memakai parser lokal offline.",
                        fontSize = 12.sp,
                        color = MutedText
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = modelMenuOpen,
                        onExpandedChange = { modelMenuOpen = it }
                    ) {
                        OutlinedTextField(
                            value = if (customModel) "Model lain"
                            else AvailableAiModels.presets.first { it.first == selectedModel }.second,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Model AI") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuOpen) },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                            AvailableAiModels.presets.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, fontSize = 13.sp) },
                                    onClick = {
                                        selectedModel = id
                                        customModel = false
                                        modelMenuOpen = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Model lain (ketik sendiri)", fontSize = 13.sp) },
                                onClick = {
                                    customModel = true
                                    modelMenuOpen = false
                                }
                            )
                        }
                    }
                    if (customModel) {
                        OutlinedTextField(
                            value = selectedModel,
                            onValueChange = { selectedModel = it },
                            label = { Text("Nama model") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedButton(
                        onClick = { onTestAi(geminiKey, selectedModel) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Koneksi AI")
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                    onClick = {
                        onSaveAiConfig(geminiKey, selectedModel)
                        activeDialog = ActiveSettingsDialog.NONE
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Tutup") }
            }
        )
    }

    // Dialog Login Google langsung di Pengaturan
    if (activeDialog == ActiveSettingsDialog.GOOGLE) {
        var googleClientId by remember { mutableStateOf(settings.googleWebClientId) }

        AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            containerColor = CharcoalSurface,
            title = { Text("Login Akun Google", color = PureWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Masukkan Web Client ID OAuth 2.0 dari Google Cloud Console, lalu tekan Hubungkan Akun Google di bawah.",
                        fontSize = 12.sp,
                        color = MutedText
                    )
                    OutlinedTextField(
                        value = googleClientId,
                        onValueChange = { googleClientId = it },
                        label = { Text("xxxx.apps.googleusercontent.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                        onClick = {
                            onSaveGoogleClientId(googleClientId)
                            onSignInGoogle()
                            activeDialog = ActiveSettingsDialog.NONE
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simpan & Login Google Sekarang", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveGoogleClientId(googleClientId)
                    activeDialog = ActiveSettingsDialog.NONE
                }) {
                    Text("Simpan Saja")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Batal") }
            }
        )
    }

    // Dialog Alarm Pengingat
    if (activeDialog == ActiveSettingsDialog.ALARM) {
        var alarmEnabled by remember { mutableStateOf(settings.alarmEnabled) }
        var alarmHour by remember { mutableIntStateOf(settings.alarmHour) }
        var alarmMinute by remember { mutableIntStateOf(settings.alarmMinute) }

        AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            containerColor = CharcoalSurface,
            title = { Text("Notifikasi & Pengingat", color = PureWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Alarm Harian", fontWeight = FontWeight.SemiBold, color = PureWhite)
                            Text(
                                String.format("Jam %02d:%02d", alarmHour, alarmMinute),
                                fontSize = 12.sp,
                                color = MutedText
                            )
                        }
                        Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it })
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    alarmHour = h
                                    alarmMinute = m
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
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBg),
                    onClick = {
                        onSaveAlarmConfig(alarmEnabled, alarmHour, alarmMinute)
                        activeDialog = ActiveSettingsDialog.NONE
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Batal") }
            }
        )
    }

    // Dialog Bantuan
    if (activeDialog == ActiveSettingsDialog.HELP) {
        AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            containerColor = CharcoalSurface,
            title = { Text("Bantuan & Panduan", color = PureWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• AI Scanner: Isi Gemini API Key gratis dari Google AI Studio lalu klik Test Koneksi AI.", fontSize = 12.sp, color = PureWhite)
                    Text("• Anggaran: Buka tab Anggaran untuk mengatur batas total & per kategori pengeluaran.", fontSize = 12.sp, color = PureWhite)
                    Text("• Kalender: Ketuk ikon kalender di pojok kanan atas Beranda untuk filter tanggal tertentu.", fontSize = 12.sp, color = PureWhite)
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MutedText,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            )
            content()
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingValue: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PureWhite,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = PureWhite
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                fontSize = 13.sp,
                color = MutedText
            )
            if (showChevron) Spacer(Modifier.width(4.dp))
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
