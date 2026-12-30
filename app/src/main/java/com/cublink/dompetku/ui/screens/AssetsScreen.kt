package com.cublink.dompetku.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cublink.dompetku.data.local.entity.AssetEntity
import com.cublink.dompetku.data.model.AssetType
import com.cublink.dompetku.util.CurrencyFormatter

private val assetColors = listOf(0xFF10B981L, 0xFF3B82F6L, 0xFF8B5CF6L, 0xFFF59E0BL, 0xFFEC4899L, 0xFF14B8A6L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetsScreen(
    assets: List<AssetEntity>,
    onSaveAsset: (AssetEntity?, String, AssetType, Long, Uri?, Long) -> Unit,
    onDeleteAsset: (AssetEntity) -> Unit,
    onTransfer: (Long, Long, Long, String) -> Unit
) {
    var editingAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var showAssetDialog by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Sumber Aset",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Tambahkan foto & saldo awal tiap asetmu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingAsset = null
                        showAssetDialog = true
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Aset")
                }
            }
        }

        if (assets.size > 1) {
            item {
                OutlinedButton(onClick = { showTransfer = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("⇄  Transfer Antar Aset")
                }
            }
        }

        items(assets, key = { it.id }) { asset ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!asset.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = asset.photoUri,
                            contentDescription = asset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(asset.colorHex).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color(asset.colorHex),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = asset.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = CurrencyFormatter.formatRupiah(asset.balance),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }

                    IconButton(onClick = {
                        editingAsset = asset
                        showAssetDialog = true
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Aset")
                    }
                    if (assets.size > 1) {
                        IconButton(onClick = { onDeleteAsset(asset) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus Aset")
                        }
                    }
                }
            }
        }

    }

    if (showAssetDialog) {
        AssetEditDialog(
            existing = editingAsset,
            onDismiss = { showAssetDialog = false },
            onSave = { name, type, balance, photoUri, colorHex ->
                onSaveAsset(editingAsset, name, type, balance, photoUri, colorHex)
                showAssetDialog = false
            }
        )
    }

    if (showTransfer) {
        TransferDialog(
            assets = assets,
            onDismiss = { showTransfer = false },
            onTransfer = { from, to, amount, note ->
                onTransfer(from, to, amount, note)
                showTransfer = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetEditDialog(
    existing: AssetEntity?,
    onDismiss: () -> Unit,
    onSave: (String, AssetType, Long, Uri?, Long) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var balanceStr by remember { mutableStateOf(existing?.balance?.toString() ?: "0") }
    var selectedType by remember { mutableStateOf(existing?.type ?: AssetType.CASH) }
    var selectedColor by remember { mutableLongStateOf(existing?.colorHex ?: assetColors.first()) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Aset Baru" else "Edit Aset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(84.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(selectedColor).copy(alpha = 0.16f))
                        .border(1.dp, Color(selectedColor), RoundedCornerShape(20.dp))
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val previewModel = pickedPhotoUri ?: existing?.photoUri
                    if (previewModel != null && previewModel.toString().isNotBlank()) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Foto Aset",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = Color(selectedColor))
                            Text("Foto Aset", style = MaterialTheme.typography.labelSmall, color = Color(selectedColor))
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Aset (mis. BCA, Dompet, Bibit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = balanceStr,
                    onValueChange = { balanceStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Saldo Saat Ini (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tipe Aset", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssetType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    assetColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (selectedColor == c) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceStr.toLongOrNull() ?: 0L
                    if (name.isNotBlank()) onSave(name, selectedType, bal, pickedPhotoUri, selectedColor)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferDialog(
    assets: List<AssetEntity>,
    onDismiss: () -> Unit,
    onTransfer: (Long, Long, Long, String) -> Unit
) {
    var fromId by remember { mutableLongStateOf(assets[0].id) }
    var toId by remember { mutableLongStateOf(assets[1].id) }
    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountStr.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfer Antar Aset") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Dari" to fromId, "Ke" to toId).forEach { (label, selected) ->
                    Text(label, style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        assets.forEach { a ->
                            FilterChip(
                                selected = selected == a.id,
                                onClick = { if (label == "Dari") fromId = a.id else toId = a.id },
                                label = { Text(a.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (fromId == toId) Text("Aset asal dan tujuan harus berbeda.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = fromId != toId && amount > 0L,
                onClick = { onTransfer(fromId, toId, amount, note.trim()) }
            ) { Text("Transfer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
