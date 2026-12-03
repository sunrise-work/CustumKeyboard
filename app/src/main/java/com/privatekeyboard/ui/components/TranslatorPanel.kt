package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.translator.TranslatorStatus

/** Высота компактной полосы переводчика над сеткой. */
val TRANSLATOR_STRIP_HEIGHT: Dp = 48.dp

/**
 * Полоса переводчика: направление, статус словаря и закрытие.
 * Сам перевод происходит в поле приложения, поэтому здесь нет поля ввода.
 */
@Composable
fun TranslatorPanel(
    controller: TranslatorController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(TRANSLATOR_STRIP_HEIGHT)
            .background(colors.background)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DirectionChip(label = controller.direction.label) { controller.toggleDirection() }
        Spacer(Modifier.width(8.dp))
        StatusSlot(
            status = controller.status,
            onDownload = { controller.download() },
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        IconChip(icon = Icons.Rounded.Close, description = "Закрыть переводчик") { onClose() }
    }
}

@Composable
private fun DirectionChip(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = "Поменять направление",
            tint = colors.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StatusSlot(
    status: TranslatorStatus,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        when (status) {
            TranslatorStatus.CHECKING -> StatusText("Проверяю словарь…")
            TranslatorStatus.READY -> StatusText("Перевод включён")
            TranslatorStatus.DOWNLOADING -> StatusText("Загружаю словарь…")
            TranslatorStatus.NOT_READY -> Pill(
                label = "Скачать словарь ~30 МБ",
                filled = true,
                onClick = onDownload
            )
            TranslatorStatus.ERROR -> Pill(
                label = "Ошибка сети. Повторить",
                filled = true,
                onClick = onDownload
            )
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        maxLines = 1
    )
}

@Composable
private fun Pill(
    label: String,
    filled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container = if (filled) colors.primary else colors.surfaceVariant
    val content = if (filled) colors.onPrimary else colors.onSurface
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1
        )
    }
}

@Composable
private fun IconChip(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
    }
}
