package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.editor.EditorMove
import com.privatekeyboard.editor.TextEditorController

/**
 * Панель редактора вместо сетки клавиш: курсор, выделение, буфер.
 */
@Composable
fun EditorPanel(
    editor: TextEditorController,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            EditorKey("←") { editor.move(EditorMove.LEFT) }
            EditorKey("↑") { editor.move(EditorMove.UP) }
            EditorKey("↓") { editor.move(EditorMove.DOWN) }
            EditorKey("→") { editor.move(EditorMove.RIGHT) }
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            EditorKey("В начало строки") { editor.move(EditorMove.LINE_START) }
            EditorKey("В конец строки") { editor.move(EditorMove.LINE_END) }
            EditorKey("Выделить", active = editor.selecting) { editor.toggleSelecting() }
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            EditorKey("Вырезать") { editor.cut() }
            EditorKey("Копировать") { editor.copy() }
            EditorKey("Вставить") { editor.paste() }
            EditorKey("Выделить всё") { editor.selectAll() }
            EditorKey("⌨") { onExit() }
        }
    }
}

@Composable
private fun RowScope.EditorKey(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) colors.primary else colors.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = if (active) Color.White else colors.onSurface
        )
    }
}