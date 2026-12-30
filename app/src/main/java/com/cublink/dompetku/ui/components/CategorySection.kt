package com.cublink.dompetku.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.data.local.entity.CategoryEntity
import com.cublink.dompetku.data.model.TransactionType
import com.cublink.dompetku.ui.theme.MutedText

private val newColors = listOf(0xFF10B981L, 0xFF3B82F6L, 0xFF8B5CF6L, 0xFFF59E0BL, 0xFFEC4899L, 0xFF14B8A6L)
private val categoryTypes = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySection(
    categories: List<CategoryEntity>,
    onAdd: (String, TransactionType, Long) -> Unit,
    onDelete: (CategoryEntity) -> Unit,
    onSaveIcon: (CategoryEntity, String, Long) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Ketuk kategori untuk ganti emoji.", fontSize = 12.sp, color = MutedText)
        categoryTypes.forEach { type ->
            Text(type.label, fontSize = 12.sp, color = MutedText, modifier = Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.filter { it.type == type }.forEach { cat ->
                    InputChip(
                        selected = false,
                        onClick = { editing = cat },
                        label = { Text(if (isEmoji(cat.iconName)) "${cat.iconName} ${cat.name}" else cat.name) },
                        trailingIcon = if (!cat.isDefault) {
                            {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Hapus",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDelete(cat) }
                                )
                            }
                        } else null
                    )
                }
            }
        }
        TextButton(onClick = { adding = true }) { Text("+ Tambah Kategori") }
    }

    editing?.let { cat ->
        IconPickerDialog(
            title = "Ikon ${cat.name}",
            initialEmoji = if (isEmoji(cat.iconName)) cat.iconName else "",
            initialColor = cat.colorHex,
            onDismiss = { editing = null },
            onSave = { emoji, color ->
                onSaveIcon(cat, emoji, if (color == 0L) 0xFF64748B else color)
                editing = null
            }
        )
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(TransactionType.EXPENSE) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Tambah Kategori Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categoryTypes.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Kategori") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAdd(name, type, newColors.random())
                        adding = false
                    }
                }) { Text("Tambah") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Batal") } }
        )
    }
}
