package com.cublink.dompetku.ui.screens

import com.cublink.dompetku.util.Debt
import com.cublink.dompetku.util.BalancePrivacy
import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.cublink.dompetku.ui.components.SwipeToDelete
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.ui.components.IconPickerDialog
import com.cublink.dompetku.ui.components.isEmoji
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.IndeterminateCheckBox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.R
import com.cublink.dompetku.data.local.UserSettings
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.local.entity.TransactionWithDetails
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.theme.CardBorder
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.ObsidianBg
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val invertFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun HomeScreen(
    settings: UserSettings,
    assets: List<AssetEntity>,
    transactions: List<TransactionWithDetails>,
    onToggleTheme: () -> Unit,
    categories: List<CategoryEntity>,
    onSaveLogo: (String, Long) -> Unit,
    onPickLogoPhoto: (Uri) -> Unit,
    onSaveCategoryIcon: (CategoryEntity, String, Long) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    selectedIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onVisibleChanged: (Set<Long>) -> Unit,
    onNavigateAssets: () -> Unit,
    onNavigateBudget: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickExportCsv: () -> Unit
) {
    val context = LocalContext.current
    remember { BalancePrivacy.load(context) }
    val density = LocalDensity.current.density

    var selectedDateStartMs by remember { mutableStateOf<Long?>(null) }
    var editingLogo by remember { mutableStateOf(false) }
    var editingCategoryId by remember { mutableStateOf<Long?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickLogoPhoto(uri) }

    if (editingLogo) {
        IconPickerDialog(
            title = "Ganti logo",
            initialEmoji = settings.logoEmoji,
            initialColor = settings.logoColor,
            onDismiss = { editingLogo = false },
            onSave = { e, c -> onSaveLogo(e, c); editingLogo = false },
            onPickPhoto = {
                editingLogo = false
                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }
    categories.firstOrNull { it.id == editingCategoryId }?.let { cat ->
        IconPickerDialog(
            title = "Ikon ${cat.name}",
            initialEmoji = if (isEmoji(cat.iconName)) cat.iconName else "",
            initialColor = cat.colorHex,
            onDismiss = { editingCategoryId = null },
            onSave = { e, c ->
                onSaveCategoryIcon(cat, e, if (c == 0L) 0xFF64748B else c)
                editingCategoryId = null
            }
        )
    }

    val totalWealth = assets.filterNot { it.archived }.sumOf { it.balance }
    val animatedTotal by animateIntAsState(
        targetValue = totalWealth.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "totalWealth"
    )

    // Animasi 3D logo serigala
    val infiniteTransition = rememberInfiniteTransition(label = "wolf3d")
    val rotY by infiniteTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wolfRotY"
    )
    val rotX by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wolfRotX"
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wolfFloatY"
    )

    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }

    val filteredTransactions = remember(transactions, selectedDateStartMs) {
        val dayStart = selectedDateStartMs ?: return@remember transactions
        val dayEnd = dayStart + 24L * 60 * 60 * 1000 - 1
        transactions.filter { it.transaction.timestamp in dayStart..dayEnd }
    }

    LaunchedEffect(filteredTransactions) {
        onVisibleChanged(filteredTransactions.map { it.transaction.id }.toSet())
    }

    val displayIncome = if (selectedDateStartMs != null) {
        filteredTransactions.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    } else {
        transactions.filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    }

    val displayExpense = if (selectedDateStartMs != null) {
        filteredTransactions.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
    } else {
        transactions.filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
    }

    val netMonth = displayIncome - displayExpense
    val monthExpenseForBudget = transactions
        .filter { it.transaction.timestamp >= monthStart && it.transaction.type == TransactionType.EXPENSE }
        .sumOf { it.transaction.amount }

    val monthlyBudget = settings.monthlyBudget
    val budgetRemaining = (monthlyBudget - monthExpenseForBudget).coerceAtLeast(0L)
    val budgetProgressTarget = if (monthlyBudget > 0L) {
        (monthExpenseForBudget.toFloat() / monthlyBudget.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val budgetProgress by animateFloatAsState(
        targetValue = budgetProgressTarget,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "homeBudgetProgress"
    )

    fun openCalendarPicker() {
        val cal = Calendar.getInstance().apply {
            selectedDateStartMs?.let { timeInMillis = it }
        }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, d)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                selectedDateStartMs = picked.timeInMillis
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Top App Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Halo,", fontSize = 11.sp, color = MutedText, lineHeight = 12.sp)
                        Text(
                            text = settings.userName.ifBlank { "Sobat" }.substringBefore(" "),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PureWhite,
                            lineHeight = 15.sp
                        )
                    }
                }

                Text(
                    text = "DOMPETKU",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.5.sp,
                    color = PureWhite
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleTheme, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (settings.lightTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = "Ganti tema",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(onClick = { openCalendarPicker() }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Outlined.CalendarMonth,
                            contentDescription = "Filter Kalender",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Hero Saldo Card + Logo Serigala 3D + 4 Quick Action Buttons
        item {
            Spacer(Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(4.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .align(Alignment.CenterEnd)
                                .graphicsLayer {
                                    rotationY = rotY
                                    rotationX = rotX
                                    translationY = floatY
                                    cameraDistance = 12f * density
                                }
                                .clip(CircleShape)
                                .clickable { editingLogo = true },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                settings.logoPhoto.isNotBlank() -> AsyncImage(
                                    model = settings.logoPhoto,
                                    contentDescription = "Ganti logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                settings.logoEmoji.isNotBlank() -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            if (settings.logoColor != 0L) Color(settings.logoColor).copy(alpha = 0.22f)
                                            else Color.Transparent
                                        ),
                                    contentAlignment = Alignment.Center
                                ) { Text(settings.logoEmoji, fontSize = 52.sp) }
                                else -> Image(
                                    painter = painterResource(id = R.drawable.ic_dompetku_logo),
                                    contentDescription = "Ganti logo",
                                    colorFilter = if (settings.lightTheme) invertFilter else null,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(0.24f)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "TOTAL SALDO KAS",
                                fontSize = 12.sp,
                                letterSpacing = 1.4.sp,
                                color = MutedText
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (BalancePrivacy.hidden) "Rp ••••"
                                else CurrencyFormatter.formatRupiah(animatedTotal.toLong()),
                                // Ketuk nominal untuk sembunyikan/tampilkan saldo
                                modifier = Modifier.clickable { BalancePrivacy.toggle(context) },
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Spacer(Modifier.height(6.dp))
                            AnimatedContent(
                                targetState = netMonth,
                                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                                label = "netMonthAnim"
                            ) { net ->
                                val status = if (net >= 0L) "Surplus" else "Defisit"
                                val sign = if (net >= 0L) "+" else ""
                                val periodText = if (selectedDateStartMs != null) CurrencyFormatter.formatDateOnly(selectedDateStartMs!!) else "Bulan ini"
                                Text(
                                    text = if (BalancePrivacy.hidden) "$periodText · Rp •••• ($status)"
                                    else "$periodText · $sign${CurrencyFormatter.formatRupiah(net)} ($status)",
                                    fontSize = 12.sp,
                                    color = MutedText
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CardBorder, thickness = 1.dp)

                    Row(modifier = Modifier.fillMaxWidth()) {
                        QuickActionCell(
                            icon = Icons.Outlined.AddBox,
                            label = "CATAT MASUK",
                            onClick = onQuickAddIncome,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.IndeterminateCheckBox,
                            label = "CATAT KELUAR",
                            onClick = onQuickAddExpense,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.GridView,
                            label = "ASET",
                            onClick = onNavigateAssets,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalBorder()
                        QuickActionCell(
                            icon = Icons.Outlined.Description,
                            label = "EKSPOR CSV",
                            onClick = onQuickExportCsv,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Anggaran Bulanan Bar
        item {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateBudget() }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANGGARAN BULANAN",
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = MutedText
                    )
                    Text(
                        text = if (monthlyBudget > 0L) "Sisa: ${CurrencyFormatter.formatRupiah(budgetRemaining)}" else "Atur Anggaran >",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PureWhite
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(CardBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(budgetProgress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (monthlyBudget > 0L && monthExpenseForBudget > monthlyBudget) Color(0xFFEF4444) else PureWhite)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (monthlyBudget > 0L) {
                        "Terpakai: ${CurrencyFormatter.formatRupiah(monthExpenseForBudget)} dari ${CurrencyFormatter.formatRupiah(monthlyBudget)}"
                    } else {
                        "Ketuk untuk mengatur anggaran total & per kategori"
                    },
                    fontSize = 11.sp,
                    color = MutedText
                )
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Strip Pengeluaran & Pemasukan sesuai gambar terlampir
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniSparkline(upward = true)
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pengeluaran:", fontSize = 12.sp, color = MutedText)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatRupiah(displayExpense),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .width(1.dp)
                        .height(34.dp)
                        .background(CardBorder)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text("Pemasukan:", fontSize = 12.sp, color = MutedText)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatRupiah(displayIncome),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
            }
            HorizontalDivider(color = CardBorder, thickness = 0.75.dp)
        }

        // Header Transaksi + Filter Kalender
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CATATAN TRANSAKSI",
                    fontSize = 12.sp,
                    letterSpacing = 1.4.sp,
                    color = MutedText
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDateStartMs != null) {
                        FilterChip(
                            selected = true,
                            onClick = { selectedDateStartMs = null },
                            label = { Text(CurrencyFormatter.formatDateOnly(selectedDateStartMs!!), fontSize = 11.sp) },
                            trailingIcon = {
                                Icon(Icons.Outlined.Close, contentDescription = "Reset tanggal", modifier = Modifier.size(14.dp))
                            }
                        )
                    } else {
                        Text(
                            text = "Pilih Tanggal",
                            fontSize = 12.sp,
                            color = PureWhite,
                            modifier = Modifier.clickable { openCalendarPicker() }
                        )
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (selectedDateStartMs != null) "Tidak ada transaksi di tanggal ini" else "Belum ada transaksi",
                        color = PureWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tekan tombol + di kanan bawah atau tombol cepat di atas untuk mulai mencatat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
            }
        } else {
            val selecting = selectedIds.isNotEmpty()
            filteredTransactions
                .groupBy { dayLabel(it.transaction.timestamp) }
                .forEach { (day, list) ->
                    item(key = "day-$day") { DayHeader(day) }
                    items(list, key = { it.transaction.id }) { item ->
                        val id = item.transaction.id
                        SwipeToDelete(
                            onDelete = { onDeleteTransaction(item.transaction) },
                            enabled = !selecting
                        ) {
                            TransactionRowCard(
                                item = item,
                                debtIds = Debt.ids(assets),
                                selected = id in selectedIds,
                                onClick = {
                                    if (selecting) onToggleSelect(id) else onEditTransaction(item.transaction)
                                },
                                onLongClick = { onToggleSelect(id) },
                                onEditIcon = {
                                    if (selecting) onToggleSelect(id)
                                    else item.category?.let { editingCategoryId = it.id }
                                }
                            )
                        }
                        HorizontalDivider(
                            color = CardBorder,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
        }
    }
}

private fun dayLabel(timeMs: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = timeMs }
    val ref = Calendar.getInstance()
    fun sameDay() = day.get(Calendar.YEAR) == ref.get(Calendar.YEAR) &&
        day.get(Calendar.DAY_OF_YEAR) == ref.get(Calendar.DAY_OF_YEAR)
    if (sameDay()) return "Hari ini"
    ref.add(Calendar.DAY_OF_YEAR, -1)
    if (sameDay()) return "Kemarin"
    return SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID")).format(Date(timeMs))
}

@Composable
private fun DayHeader(label: String) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = MutedText,
        modifier = Modifier
            .fillMaxWidth()
            .background(CharcoalSurface)
            .padding(horizontal = 20.dp, vertical = 6.dp)
    )
}

@Composable
private fun QuickActionCell(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = PureWhite, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            letterSpacing = 0.4.sp,
            color = MutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CustomIcon(fallback: ImageVector, label: String, emoji: String, colorHex: Long) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (colorHex != 0L) Color(colorHex).copy(alpha = 0.22f) else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        if (isEmoji(emoji)) {
            Text(emoji, fontSize = 17.sp)
        } else {
            Icon(
                fallback,
                contentDescription = label,
                tint = if (colorHex != 0L) Color(colorHex) else PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun VerticalBorder() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(62.dp)
            .background(CardBorder)
    )
}

@Composable
private fun MiniSparkline(upward: Boolean) {
    Canvas(modifier = Modifier.size(width = 44.dp, height = 24.dp)) {
        val w = size.width
        val h = size.height
        val points = if (upward) {
            listOf(Offset(0f, h * 0.85f), Offset(w * 0.3f, h * 0.58f), Offset(w * 0.55f, h * 0.7f), Offset(w, h * 0.18f))
        } else {
            listOf(Offset(0f, h * 0.35f), Offset(w * 0.3f, h * 0.65f), Offset(w * 0.6f, h * 0.48f), Offset(w, h * 0.8f))
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            path = path,
            color = Color(0xFF9CA3AF),
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRowCard(
    item: TransactionWithDetails,
    debtIds: Set<Long> = emptySet(),
    selected: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onEditIcon: () -> Unit = {}
) {
    val tx = item.transaction
    val sign = when (tx.type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> "⇄ "
        TransactionType.ADJUSTMENT -> if (tx.amount > 0L) "+" else ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) CardBorder else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val category = item.category
        val emoji = category?.iconName?.takeIf { isEmoji(it) } ?: ""
        Box(modifier = Modifier.clickable { onEditIcon() }) {
            val icon = when {
                selected -> Icons.Outlined.CheckCircle
                tx.type == TransactionType.TRANSFER -> Icons.Outlined.SwapHoriz
                else -> Icons.Outlined.ReceiptLong
            }
            CustomIcon(icon, "Ubah ikon kategori", if (selected) "" else emoji, category?.colorHex ?: 0L)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = Debt.label(tx, debtIds) ?: item.category?.name ?: tx.type.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Pengeluaran: sumber dana. Pemasukan: aset tujuan. Transfer: rute sudah ada di catatan.
            val assetName = item.asset?.name ?: "-"
            val time = CurrencyFormatter.formatTimeOnly(tx.timestamp)
            val subtitle = when (tx.type) {
                TransactionType.EXPENSE -> listOf(tx.note, time, "Dari: $assetName")
                TransactionType.INCOME -> listOf(tx.note, time, "Ke: $assetName")
                TransactionType.TRANSFER -> listOf(tx.note.ifBlank { assetName }, time)
                TransactionType.ADJUSTMENT -> listOf(time, assetName)
            }.filter { it.isNotBlank() }.joinToString(" · ")
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$sign${CurrencyFormatter.formatRupiah(tx.amount)}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PureWhite
        )
    }
}
