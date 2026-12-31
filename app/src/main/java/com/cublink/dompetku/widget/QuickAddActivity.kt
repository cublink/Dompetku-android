package com.cublink.dompetku.widget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cublink.dompetku.DompetkuApp
import com.cublink.dompetku.MainActivity
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.components.InputModeTab
import com.cublink.dompetku.ui.components.TransactionSheet
import com.cublink.dompetku.ui.theme.AppPalette
import com.cublink.dompetku.ui.theme.DompetkuTheme
import com.cublink.dompetku.ui.viewmodel.DompetkuViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pop up catat transaksi di atas layar utama, tanpa membuka aplikasi. */
class QuickAddActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val mode = when (intent.action) {
            WidgetActions.VOICE -> InputModeTab.AI_TEXT_VOICE
            WidgetActions.PHOTO -> InputModeTab.AI_RECEIPT
            else -> InputModeTab.MANUAL
        }
        val app = application as DompetkuApp

        // Belum masuk / belum pilih Mode Lokal: arahkan ke aplikasi dulu
        lifecycleScope.launch {
            if (!app.settingsDataStore.settingsFlow.first().isSignedIn) {
                startActivity(Intent(this@QuickAddActivity, MainActivity::class.java))
                finish()
            }
        }

        // Mikrofon / kamera hanya dinyalakan otomatis sekali
        val firstLaunch = savedInstanceState == null

        setContent {
            val vm: DompetkuViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val assets by vm.assets.collectAsStateWithLifecycle()
            val categories by vm.categories.collectAsStateWithLifecycle()
            // Riwayat dipakai AI untuk menebak kategori & aset
            val transactions by vm.transactions.collectAsStateWithLifecycle()
            val isBusy by vm.isBusy.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            var autoStart by remember { mutableStateOf(firstLaunch && mode != InputModeTab.MANUAL) }
            var saving by remember { mutableStateOf(false) }

            LaunchedEffect(settings.lightTheme) { AppPalette.light = settings.lightTheme }
            LaunchedEffect(Unit) { vm.toastMessage.collect { toast(it) } }

            DompetkuTheme {
                // Tunggu data termuat supaya pilihan aset & kategori sudah benar
                if (settings.isSignedIn && assets.isNotEmpty() && categories.isNotEmpty()) {
                    TransactionSheet(
                        initialType = TransactionType.EXPENSE,
                        initialMode = mode,
                        assets = assets,
                        categories = categories,
                        isBusy = isBusy,
                        autoStart = autoStart,
                        onAutoStarted = { autoStart = false },
                        onDismiss = { finish() },
                        onParseTextOrVoice = { input, type -> vm.parseTextOrVoice(input, type) },
                        onParseReceipt = { uri -> vm.parseReceiptImage(uri) },
                        onSave = { drafts ->
                            if (!saving) {
                                saving = true
                                scope.launch {
                                    withContext(NonCancellable) {
                                        vm.saveTransactionsNow(drafts)
                                        QuickInputWidget.refresh(applicationContext)
                                        TransactionListWidget.refresh(applicationContext)
                                        toast(
                                            if (drafts.size == 1) "${drafts[0].type.label} berhasil dicatat!"
                                            else "${drafts.size} transaksi berhasil dicatat!"
                                        )
                                        finish()
                                    }
                                }
                            }
                        },
                        onMessage = { toast(it) }
                    )
                }
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}
