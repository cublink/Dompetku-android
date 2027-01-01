package com.cublink.dompetku.ui.components

import com.cublink.dompetku.data.model.AssetType
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.local.entity.TransactionEntity
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.theme.CharcoalSurface
import com.cublink.dompetku.ui.theme.PureWhite
import com.cublink.dompetku.util.CurrencyFormatter
import java.util.Calendar

@Composable
fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(color = CharcoalSurface, contentColor = PureWhite, shadowElevation = 6.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Batal pilih") }
            Text("$count dipilih", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onSelectAll) { Text("Semua", color = PureWhite) }
            IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit terpilih") }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus terpilih") }
        }
    }
}

/** Hanya bagian yang dipilih yang diubah. Kategori muncul jika semua pilihan setipe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkEditDialog(
    selected: List<TransactionEntity>,
    assets: List<AssetEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long?, assetId: Long?, dateMs: Long?) -> Unit
) {
    val context = LocalContext.current
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var assetId by remember { mutableStateOf<Long?>(null) }
    var dateMs by remember { mutableStateOf<Long?>(null) }
    val type = selected.map { it.type }.distinct().singleOrNull()
    val choices = if (type == null || type == TransactionType.TRANSFER) emptyList()
    else categories.filter { it.type == type }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${selected.size} transaksi") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Yang tidak dipilih tetap seperti semula.", style = MaterialTheme.typography.bodySmall)
                if (choices.isNotEmpty()) {
                    Text("Kategori", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.forEach { c ->
                            FilterChip(
                                selected = categoryId == c.id,
                                onClick = { categoryId = if (categoryId == c.id) null else c.id },
                                label = { Text(c.name) }
                            )
                        }
                    }
                }
                Text("Aset (untuk transfer: aset asal)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    assets.filter { type == TransactionType.TRANSFER || it.type != AssetType.DEBT }.forEach { a ->
                        FilterChip(
                            selected = assetId == a.id,
                            onClick = { assetId = if (assetId == a.id) null else a.id },
                            label = { Text(a.name) }
                        )
                    }
                }
                Text("Tanggal (jam tetap)", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { dateMs?.let { timeInMillis = it } }
                    DatePickerDialog(
                        context,
                        { _, y, m, d ->
                            dateMs = Calendar.getInstance().apply { set(y, m, d) }.timeInMillis
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }) {
                    Text(dateMs?.let { CurrencyFormatter.formatDateOnly(it) } ?: "Pilih tanggal")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = categoryId != null || assetId != null || dateMs != null,
                onClick = { onSave(categoryId, assetId, dateMs) }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun ConfirmDeleteDialog(count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus $count transaksi?") },
        text = { Text("Saldo aset akan disesuaikan. Tidak bisa dibatalkan.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Hapus") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
