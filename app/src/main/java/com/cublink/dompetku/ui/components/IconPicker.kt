package com.cublink.dompetku.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cublink.dompetku.ui.theme.MutedText
import com.cublink.dompetku.ui.theme.PureWhite
import java.text.BreakIterator

private val presetEmojis = listOf(
    "💰", "💸", "💳", "🏦", "👛", "📄", "🍔", "☕",
    "🛒", "🚗", "⛽", "🏠", "💡", "📱", "🎮", "🎬",
    "💊", "🎁", "💼", "📈", "✈️", "📚", "🐶", "❤️"
)

private val presetColors = listOf(
    0xFF10B981, 0xFF3B82F6, 0xFFF59E0B, 0xFFEF4444,
    0xFFEC4899, 0xFF8B5CF6, 0xFF14B8A6, 0xFF64748B
)

/** Emoji tersimpan selalu non-ASCII; nama ikon bawaan (mis. "Work") berupa huruf biasa. */
fun isEmoji(value: String): Boolean = value.isNotEmpty() && value[0].code > 127

/** Ambil satu karakter tampak pertama (emoji gabungan tetap utuh). */
private fun firstGlyph(text: String): String {
    val t = text.trim()
    if (t.isEmpty()) return ""
    val it = BreakIterator.getCharacterInstance()
    it.setText(t)
    return t.substring(0, it.next())
}

@Composable
fun IconPickerDialog(
    title: String,
    initialEmoji: String,
    initialColor: Long,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onPickPhoto: (() -> Unit)? = null
) {
    var emoji by remember { mutableStateOf(initialEmoji) }
    var color by remember { mutableLongStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = PureWhite) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (onPickPhoto != null) {
                    TextButton(onClick = onPickPhoto) { Text("📷  Pilih foto dari galeri") }
                }
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { typed ->
                        // Ganti dengan emoji yang baru diketik
                        val added = if (typed.startsWith(emoji)) typed.removePrefix(emoji) else typed
                        val next = firstGlyph(added.ifEmpty { typed })
                        emoji = if (isEmoji(next)) next else ""
                    },
                    label = { Text("Ketik emoji dari keyboard HP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                presetEmojis.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { e ->
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable { emoji = e },
                                contentAlignment = Alignment.Center
                            ) { Text(e, fontSize = 22.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Warna", fontSize = 12.sp, color = MutedText)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    presetColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .then(
                                    if (color == c) Modifier.border(BorderStroke(3.dp, PureWhite), CircleShape)
                                    else Modifier
                                )
                                .clickable { color = c }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(emoji, color) }) { Text("Simpan") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave("", 0L) }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}
