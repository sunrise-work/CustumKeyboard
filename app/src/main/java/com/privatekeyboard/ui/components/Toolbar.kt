package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.fфpackage com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.keyboard.KeyboardPanel
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig

/** Иконка для каждой кнопки верхней панели. */
private fun ToolbarButton.icon(): ImageVector = when (this) {
    ToolbarButton.CLIPBOARD -> Icons.Rounded.ContentPaste
    ToolbarButton.EDITOR -> Icons.Rounded.Edit
    ToolbarButton.TRANSLATOR -> Icons.Rounded.Translate
    ToolbarButton.SETTINGS -> Icons.Rounded.Settings
}

/** Верхняя панель. Показывает только видимые кнопки в сохранённом порядке. */
@Composable
fun KeyboardToolbar(
    config: ToolbarConfig,
    activePanel: KeyboardPanel,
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
            val active = activePanel == button.panel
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

/** Панель настройки порядка и видимости кнопок Toolbar. */
@Composable
fun ToolbarConfigPanel(config: ToolbarConfig) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Порядок и видимость кнопок",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        config.order.forEachIndexed { index, button ->
            val visible = button !in config.hidden
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = button.icon(),
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = button.title,
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    color = colors.onSurface
                )
                TextButton(
                    onClick = { config.moveUp(button) },
                    enabled = index > 0
                ) { Text("▲") }
                TextButton(
                    onClick = { config.moveDown(button) },
                    enabled = index < config.order.lastIndex
                ) { Text("▼") }
                Switch(
                    checked = visible,
                    enabled = button != ToolbarButton.SETTINGS,
                    onCheckedChange = { config.toggleVisible(button) }
                )
            }
        }
    }
}oundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.keyboard.KeyboardPanel
import com.privatekeyboard.toolbar.ToolbarButton
import com.privatekeyboard.toolbar.ToolbarConfig
