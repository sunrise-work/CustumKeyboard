package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.editor.EditorMove
import com.privatekeyboard.editor.TextEditorController
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Высота компактной полосы редактора над сеткой клавиш. */
val EDITOR_STRIP_HEIGHT: Dp = 48.dp

/** Задержка перед повтором стрелки при удержании. */
private const val REPEAT_DELAY_MS = 350L

/** Интервал повтора стрелки при удержании. */
private const val REPEAT_INTERVAL_MS = 60L

/** Ширина одной кнопки полосы. */
private val KEY_WIDTH: Dp = 44.dp

/**
 * Компактная полоса редактора текста. Открывается над сеткой букв,
 * сетка остаётся рабочей: можно двигать курсор и сразу печатать.
 *
 * Стрелки повторяются при удержании. «Выделить» включает режим выделения
 * стрелками и подсвечивается акцентом, пока режим активен.
 */
@Composable
fun EditorPanel(
    editor: TextEditorController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EDITOR_STRIP_HEIGHT)
            .background(colors.background)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StripKey(
                icon = Icons.Rounded.KeyboardArrowLeft,
                description = "Курсор влево",
                repeatable = true
            ) { editor.move(EditorMove.LEFT) }
            StripKey(
                icon = Icons.Rounded.KeyboardArrowUp,
                description = "Курсор вверх",
                repeatable = true
            ) { editor.move(EditorMove.UP) }
            StripKey(
                icon = Icons.Rounded.KeyboardArrowDown,
                description = "Курсор вниз",
                repeatable = true
            ) { editor.move(EditorMove.DOWN) }
            StripKey(
                icon = Icons.Rounded.KeyboardArrowRight,
                description = "Курсор вправо",
                repeatable = true
            ) { editor.move(EditorMove.RIGHT) }

            Spacer(Modifier.width(4.dp))

            StripKey(label = "Начало", description = "В начало строки") {
                editor.move(EditorMove.LINE_START)
            }
            StripKey(label = "Конец", description = "В конец строки") {
                editor.move(EditorMove.LINE_END)
            }

            Spacer(Modifier.width(4.dp))

            StripKey(
                icon = Icons.Rounded.Highlight,
                description = "Выделение стрелками",
                active = editor.selecting
            ) { editor.toggleSelecting() }
            StripKey(
                icon = Icons.Rounded.SelectAll,
                description = "Выделить всё"
            ) { editor.selectAll() }
            StripKey(
                icon = Icons.Rounded.ContentCopy,
                description = "Копировать"
            ) { editor.copy() }
            StripKey(
                icon = Icons.Rounded.ContentCut,
                description = "Вырезать"
            ) { editor.cut() }
            StripKey(
                icon = Icons.Rounded.ContentPaste,
                description = "Вставить"
            ) { editor.paste() }
        }

        Spacer(Modifier.width(4.dp))

        StripKey(
            icon = Icons.Rounded.Close,
            description = "Закрыть редактор",
            onClick = onClose
        )
    }
}

/**
 * Одна кнопка полосы: иконка или короткая подпись. При repeatable = true
 * действие повторяется, пока палец на кнопке.
 */
@Composable
private fun StripKey(
    description: String,
    icon: ImageVector? = null,
    label: String? = null,
    active: Boolean = false,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val currentClick by rememberUpdatedState(onClick)

    val background = if (active) colors.primary else colors.surfaceVariant
    val content = if (active) colors.onPrimary else colors.onSurface

    Box(
        modifier = Modifier
            .width(KEY_WIDTH)
            .fillMaxHeight()
            .padding(3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .pointerInput(repeatable) {
                detectTapGestures(
                    onPress = {
                        currentClick()
                        if (repeatable) {
                            val job = scope.launch {
                                delay(REPEAT_DELAY_MS)
                                while (isActive) {
                                    currentClick()
                                    delay(REPEAT_INTERVAL_MS)
                                }
                            }
                            tryAwaitRelease()
                            job.cancel()
                        } else {
                            tryAwaitRelease()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = content,
                modifier = Modifier.height(22.dp)
            )
        } else if (label != null) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = content,
                maxLines = 1
            )
        }
    }
}
