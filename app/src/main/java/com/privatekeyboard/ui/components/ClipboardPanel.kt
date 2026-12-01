package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.clipboard.ClipItem
import com.privatekeyboard.clipboard.ClipboardHistory

/** Список истории буфера. Тап по элементу вставляет его в поле. */
@Composable
fun ClipboardPanel(
    history: ClipboardHistory,
    onInsert: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Буфер обмена",
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            TextButton(onClick = { history.clearUnpinned() }) { Text("Очистить") }
        }

        if (history.items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "История пуста",
                    fontSize = 14.sp,
                    color = colors.onSurface.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(items = history.items, key = { it.id }) { item ->
                    ClipRow(
                        item = item,
                        onInsert = onInsert,
                        onTogglePin = { history.togglePin(item.id) },
                        onRemove = { history.remove(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipRow(
    item: ClipItem,
    onInsert: (String) -> Unit,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .clickable { onInsert(item.text) }
            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.text,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = colors.onSurface
        )
        TextButton(onClick = onTogglePin) {
            Text(text = if (item.pinned) "★" else "☆", fontSize = 16.sp)
        }
        TextButton(onClick = onRemove) {
            Text(text = "✕", fontSize = 16.sp)
        }
    }
}