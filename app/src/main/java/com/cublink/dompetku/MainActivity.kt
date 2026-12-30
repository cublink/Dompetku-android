package com.cublink.dompetku

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.runtime.mutableIntStateOf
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                DompetkuRoot(vm)
            }
        }
    }
}

@Composable
fun DompetkuRoot(vm: DompetkuViewModel = viewModel()) {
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

    var selectedTab by remember { mutableIntStateOf(0) }
    var fabExpanded by remember { mutableStateOf(false) }
    var showTxSheet by remember { mutableStateOf(false) }
    var sheetType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetMode by remember { mutableStateOf(InputModeTab.MANUAL) }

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
                    onClick = { selectedTab = 0 },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                    label = { Text("Ringkasan", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                    label = { Text("Aset", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.PieChartOutline, contentDescription = null) },
                    label = { Text("Anggaran", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Assessment, contentDescription = null) },
                    label = { Text("Laporan", maxLines = 1) }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    colors = navColors,
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("Pengaturan", maxLines = 1) }
                )
            }
        },
        floatingActionButton = {
            Column(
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
                            label = "Scan Struk AI",
                            icon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.EXPENSE
                                sheetMode = InputModeTab.AI_RECEIPT
                                showTxSheet = true
                            }
                        )
                        SpeedDialRow(
                            label = "Suara / Teks AI",
                            icon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.EXPENSE
                                sheetMode = InputModeTab.AI_TEXT_VOICE
                                showTxSheet = true
                            }
                        )
                        SpeedDialRow(
                            label = "Catat Pemasukan",
                            icon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                            onClick = {
                                fabExpanded = false
                                sheetType = TransactionType.INCOME
                                sheetMode = InputModeTab.MANUAL
                                showTxSheet = true
                            }
                        )
                        SpeedDialRow(
                            label = "Catat Pengeluaran",
                            icon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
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
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) it / 12 else -it / 12 }) togetherWith
                        (fadeOut(tween(180)) +
                            slideOutHorizontally(tween(180)) { if (forward) -it / 12 else it / 12 })
                },
                label = "smoothTabTransition"
            ) { tab ->
                when (tab) {
                    0 -> HomeScreen(
                        settings = settings,
                        assets = assets,
                        transactions = transactions,
                        onToggleTheme = { vm.setLightTheme(!settings.lightTheme) },
                        categories = categories,
                        onSaveQuickIcon = { i, emoji, color -> vm.saveQuickIcon(i, emoji, color) },
                        onSaveCategoryIcon = { c, emoji, color -> vm.saveCategoryIcon(c, emoji, color) },
                        onDeleteTransaction = { vm.deleteTransaction(it) },
                        onNavigateAssets = { selectedTab = 1 },
                        onNavigateBudget = { selectedTab = 2 },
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
                        categories = categories,
                        onSaveAsset = { existing, name, type, balance, photoUri, colorHex ->
                            vm.saveAsset(existing, name, type, balance, photoUri, colorHex)
                        },
                        onDeleteAsset = { vm.deleteAsset(it) },
                        onAddCategory = { name, type, colorHex -> vm.addCategory(name, type, colorHex) },
                        onDeleteCategory = { vm.deleteCategory(it) }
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
                        onExportPdf = { label, list -> vm.exportReportPdf(context, label, list) },
                        onExportCsv = { label, list -> vm.exportReportCsv(context, label, list) }
                    )
                    4 -> SettingsScreen(
                        settings = settings,
                        onSaveAiConfig = { k, m -> vm.saveAiConfig(k, m) },
                        onTestAi = { k, m -> vm.testAiConnection(k, m) },
                        onSaveGoogleClientId = { vm.saveGoogleWebClientId(it) },
                        onSignInGoogle = { vm.signInWithGoogle(context) },
                        onSaveAlarmConfig = { en, h, min -> vm.saveAlarmConfig(en, h, min) },
                        onSignOut = { vm.signOut() },
                        onToggleTheme = { vm.setLightTheme(it) }
                    )
                }
            }
        }
    }

    if (showTxSheet) {
        TransactionSheet(
            initialType = sheetType,
            initialMode = sheetMode,
            assets = assets,
            categories = categories,
            isBusy = isBusy,
            onDismiss = { showTxSheet = false },
            onParseTextOrVoice = { input, type -> vm.parseTextOrVoice(input, type) },
            onParseReceipt = { uri -> vm.parseReceiptImage(uri) },
            onSave = { type, amount, assetId, categoryId, note, ts, receiptUri, source ->
                vm.recordTransaction(type, amount, assetId, categoryId, note, ts, receiptUri, source)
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
            shape = RoundedCornerShape(8.dp),
            color = CharcoalSurface,
            tonalElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = PureWhite
                ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = CharcoalSurface,
            contentColor = PureWhite
        ) {
            icon()
        }
    }
}
