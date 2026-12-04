package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.privatekeyboard.keyboard.KeyboardPanel
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig

/** Иконка для каждой кнопки верхней панели. */
private fun ToolbarButton.icon(): ImageVector = when (this) {
    ToolbarButton.CLIPBOARD -> Icons.Rounded.ContentPaste
    ToolbarButton.EDITOR -> Icons.Rounded.Edit
    ToolbarButton.TRANSLATOR -> Icons.Rounded.Translate
    ToolbarButton.EMOJI -> Icons.Outlined.EmojiEmotions
    ToolbarButton.SETTINGS -> Icons.Rounded.Settings
}

/**
 * Верхняя панель. Показывает только видимые кнопки в сохранённом порядке.
 *
 * Кнопка редактора подсвечивается, пока полоса редактора открыта (editorBarVisible).
 * Остальные кнопки подсвечиваются, когда их панель активна (activePanel).
 */
@Composable
fun KeyboardToolbar(
    config: ToolbarConfig,
    activePanel: KeyboardPanel,
    editorBarVisible: Boolean,
    onButton: (ToolbarButton) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        config.visibleButtons().forEach { button ->
            val active = if (button == ToolbarButton.EDITOR) {
                editorBarVisible
            } else {
                activePanel == button.panel
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) colors.primary else colors.surfaceVariant)
                    .clickable { onButton(button) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = button.icon(),
                    contentDescription = button.title,
                    tint = if (active) colors.onPrimary else colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
