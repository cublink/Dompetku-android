package com.cublink.dompetku

import android.Manifest
import android.os.Build
import android.os.Bundle
import com.cublink.dompetku.widget.WidgetActions
import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.rememberCoroutineScope
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.ui.components.BulkEditDialog
import com.cublink.dompetku.ui.components.ConfirmDeleteDialog
import com.cublink.dompetku.ui.components.SelectionBar
import com.cublink.dompetku.util.FinancialHealth
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.components.InputModeTab
import com.cublink.dompetku.ui.components.TransactionSheet
import com.cublink.dompetku.ui.screens.AssetsScreen
import com.cublink.dompetku.ui.screens.BudgetScreen
import com.cublink.dompetku.ui.screens.HomeScreen
import com.cublink.dompetku.ui.screens.LoginScreen
import com.cublink.dompetku.ui.screens.ReportsScreen
import com.cublink.dompetku.ui.screens.SettingsScreen
import com.cublink.dompetku.ui.theme.AppPalette
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.DompetkuTheme
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.ui.viewmodel.DompetkuViewModel

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    /** Aksi dari widget yang belum dijalankan. */
    private var widgetAction by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        widgetAction = intent.action
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Jangan ulangi aksi widget saat layar dibuat ulang atau dibuka dari daftar aplikasi terakhir
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) widgetAction = intent.action
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            // Terapkan tema tersimpan + warna ikon status bar
            val vm: DompetkuViewModel = viewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            LaunchedEffect(s.lightTheme) {
                AppPalette.light = s.lightTheme
                val bars = if (s.lightTheme) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            DompetkuTheme {
                DompetkuRoot(vm, widgetAction) { widgetAction = null }
            }
        }
    }
}

@Composable
fun DompetkuRoot(
    vm: DompetkuViewModel = viewModel(),
    widgetAction: String? = null,
    onWidgetActionHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val assets by vm.assets.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!settings.isSignedIn) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { inner ->
            Box(modifier = Modifier.padding(inner)) {
                LoginScreen(
                    isBusy = isBusy,
                    onGoogleSignIn = { vm.signInWithGoogle(context) },
                    onGuestMode = { vm.enterGuestMode() }
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState { 5 }
    val scope = rememberCoroutineScope()
    val selectedTab = pagerState.targetPage
    val goToTab: (Int) -> Unit = { scope.launch { pagerState.animateScrollToPage(it) } }
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    var visibleIds by remember { mutableStateOf(emptySet<Long>()) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showBulkEdit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Buang pilihan yang transaksinya sudah tidak ada
    val selectedItems = transactions.filter { it.transaction.id in selection }
    val selectedIds = selectedItems.map { it.transaction.id }.toSet()
    val selecting = selectedIds.isNotEmpty()
    BackHandler(enabled = selecting) { selection = emptySet() }
    var fabExpanded by remember { mutableStateOf(false) }
    var showTxSheet by remember { mutableStateOf(false) }
    var sheetType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetMode by remember { mutableStateOf(InputModeTab.MANUAL) }
    var sheetAutoStart by remember { mutableStateOf(false) }

    // Tombol widget: buka formulir sesuai pilihan. Formulir yang sedang diisi tidak ditimpa.
    LaunchedEffect(widgetAction) {
        val mode = when (widgetAction) {
            WidgetActions.VOICE -> InputModeTab.AI_TEXT_VOICE
            WidgetActions.PHOTO -> InputModeTab.AI_RECEIPT
            WidgetActions.MANUAL -> InputModeTab.MANUAL
            else -> null
        }
        if (mode != null && !showTxSheet && editingTx == null) {
            sheetType = TransactionType.EXPENSE
            sheetMode = mode
            sheetAutoStart = mode != InputModeTab.MANUAL
            showTxSheet = true
        }
        if (widgetAction != null) onWidgetActionHandled()
    }

    val fabRotation by animateFloatAsState(
        targetValue = if (fabExpanded) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "fabRotate"
    )

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = CharcoalSurface,
                tonalElevation = 0.dp
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = PureWhite,
                    selectedTextColor = PureWhite,
                    unselectedIconColor = MutedText,
                    unselectedTextColor = MutedText,
                    indicatorColor = ObsidianBg
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selection = emptySet(); goToTab(0) },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                    label = { Text("Ringkasan", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selection = emptySet(); goToTab(1) },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                    label = { Text("Aset", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selection = emptySet(); goToTab(2) },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.PieChartOutline, contentDescription = null) },
                    label = { Text("Anggaran", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selection = emptySet(); goToTab(3) },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Assessment, contentDescription = null) },
                    label = { Text("Laporan", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selection = emptySet(); goToTab(4) },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("Pengaturan", maxLines = 1) }
                )
            }
        },
        floatingActionButton = {
            if (!selecting) Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn(tween(220)) + slideInVertically(
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
                    ) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 }
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SpeedDialRow(
                            label = "Transfer",
                            icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.TRANSFER
                                sheetMode = InputModeTab.MANUAL
                                showTxSheet = true
                            }
                        )
                        SpeedDialRow(
                            label = "Catat Pemasukan",
                            icon = { Icon(Icons.Rounded.AddCard, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.INCOME
                                sheetMode = InputModeTab.MANUAL
                                showTxSheet = true
                            }
                        )
                        SpeedDialRow(
                            label = "Catat Pengeluaran",
                            icon = { Icon(Icons.Rounded.ShoppingBag, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.EXPENSE
                                sheetMode = InputModeTab.MANUAL
                                showTxSheet = true
                            }
                        )
                    }
                }

                FloatingActionButton(
                    onClick = { fabExpanded = !fabExpanded },
                    shape = CircleShape,
                    containerColor = PureWhite,
                    contentColor = ObsidianBg
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Catat Transaksi",
                        modifier = Modifier.rotate(fabRotation)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !selecting,
                modifier = Modifier.fillMaxSize()
            ) { tab ->
                when (tab) {
                    0 -> HomeScreen(
                        settings = settings,
                        assets = assets,
                        transactions = transactions,
                        onToggleTheme = { vm.setLightTheme(!settings.lightTheme) },
                        categories = categories,
                        onSaveLogo = { emoji, color -> vm.saveLogo(emoji, color) },
                        onPickLogoPhoto = { vm.saveLogoPhoto(it) },
                        onSaveCategoryIcon = { c, emoji, color -> vm.saveCategoryIcon(c, emoji, color) },
                        onDeleteTransaction = { vm.deleteTransaction(it) },
                        onEditTransaction = { editingTx = it },
                        selectedIds = selectedIds,
                        onToggleSelect = { id ->
                            fabExpanded = false
                            selection = if (id in selectedIds) selectedIds - id else selectedIds + id
                        },
                        onVisibleChanged = { ids ->
                            visibleIds = ids
                            selection = selection intersect ids
                        },
                        onNavigateAssets = { goToTab(1) },
                        onNavigateBudget = { goToTab(2) },
                        onQuickAddIncome = {
                            sheetType = TransactionType.INCOME
                            sheetMode = InputModeTab.MANUAL
                            showTxSheet = true
                        },
                        onQuickAddExpense = {
                            sheetType = TransactionType.EXPENSE
                            sheetMode = InputModeTab.MANUAL
                            showTxSheet = true
                        },
                        onQuickExportCsv = {
                            vm.exportReportCsv(context, "Semua Transaksi", transactions)
                        }
                    )
                    1 -> AssetsScreen(
                        assets = assets,
                        onSaveAsset = { existing, name, type, balance, photoUri, colorHex ->
                            vm.saveAsset(existing, name, type, balance, photoUri, colorHex)
                        },
                        onDeleteAsset = { vm.deleteAsset(it) }
                    )
                    2 -> BudgetScreen(
                        monthlyBudget = settings.monthlyBudget,
                        categories = categories,
                        transactions = transactions,
                        onSaveBudget = { vm.saveMonthlyBudget(it) },
                        onSaveCategoryBudget = { catId, amt -> vm.updateCategoryBudget(catId, amt) }
                    )
                    3 -> ReportsScreen(
                        transactions = transactions,
                        hasDebtCategory = categories.any {
                            it.type == TransactionType.EXPENSE && FinancialHealth.isDebtPayment(it.name, "")
                        },
                        onAddDebtCategory = {
                            vm.addCategory(FinancialHealth.DEBT_CATEGORY, TransactionType.EXPENSE, 0xFFEF4444)
                        },
                        onExportPdf = { label, list -> vm.exportReportPdf(context, label, list) },
                        onExportCsv = { label, list -> vm.exportReportCsv(context, label, list) }
                    )
                    4 -> SettingsScreen(
                        settings = settings,
                        onExportBackup = { vm.exportBackup(it) },
                        onImportBackup = { vm.importBackup(it) },
                        onSaveAiConfig = { k, m -> vm.saveAiConfig(k, m) },
                        onTestAi = { k, m -> vm.testAiConnection(k, m) },
                        onSaveGoogleClientId = { vm.saveGoogleWebClientId(it) },
                        onSignInGoogle = { vm.signInWithGoogle(context) },
                        onSaveAlarmConfig = { en, h, min -> vm.saveAlarmConfig(en, h, min) },
                        onSignOut = { vm.signOut() },
                        onToggleTheme = { vm.setLightTheme(it) },
                        categories = categories,
                        onAddCategory = { name, type, color -> vm.addCategory(name, type, color) },
                        onDeleteCategory = { vm.deleteCategory(it) },
                        onSaveCategoryIcon = { c, emoji, color -> vm.saveCategoryIcon(c, emoji, color) }
                    )
                }
            }
            if (selecting) {
                SelectionBar(
                    count = selectedIds.size,
                    onClose = { selection = emptySet() },
                    onSelectAll = { selection = visibleIds },
                    onEdit = { showBulkEdit = true },
                    onDelete = { confirmDelete = true }
                )
            }
        }
    }

    if (showBulkEdit && selecting) {
        BulkEditDialog(
            selected = selectedItems.map { it.transaction },
            assets = assets,
            categories = categories,
            onDismiss = { showBulkEdit = false },
            onSave = { categoryId, assetId, dateMs ->
                vm.bulkEdit(selectedIds, categoryId, assetId, dateMs)
                showBulkEdit = false
                selection = emptySet()
            }
        )
    }

    if (confirmDelete && selecting) {
        ConfirmDeleteDialog(
            count = selectedIds.size,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                vm.deleteTransactions(selectedIds)
                confirmDelete = false
                selection = emptySet()
            }
        )
    }

    editingTx?.let { tx ->
        TransactionSheet(
            initialType = tx.type,
            initialMode = InputModeTab.MANUAL,
            assets = assets,
            categories = categories,
            isBusy = isBusy,
            onDismiss = { editingTx = null },
            onParseTextOrVoice = { input, type -> vm.parseTextOrVoice(input, type) },
            onParseReceipt = { uri -> vm.parseReceiptImage(uri) },
            onSave = { drafts ->
                vm.updateTransaction(tx, drafts.first())
                editingTx = null
            },
            onMessage = { vm.emitMessage(it) },
            editing = tx
        )
    }

    if (showTxSheet) {
        TransactionSheet(
            initialType = sheetType,
            initialMode = sheetMode,
            assets = assets,
            categories = categories,
            isBusy = isBusy,
            autoStart = sheetAutoStart,
            onAutoStarted = { sheetAutoStart = false },
            onDismiss = { showTxSheet = false; sheetAutoStart = false },
            onParseTextOrVoice = { input, type -> vm.parseTextOrVoice(input, type) },
            onParseReceipt = { uri -> vm.parseReceiptImage(uri) },
            onSave = { drafts ->
                vm.recordTransactions(drafts)
                showTxSheet = false
            },
            onMessage = { vm.emitMessage(it) }
        )
    }
}

@Composable
private fun SpeedDialRow(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = PureWhite,
            tonalElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianBg
                ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        SmallFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = PureWhite,
            contentColor = ObsidianBg
        ) {
            icon()
        }
    }
}
