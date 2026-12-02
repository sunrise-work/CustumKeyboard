package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.max

/**
 * Бабл-предпросмотр нажатой клавиши. Показывается над клавишей в момент касания,
 * не перехватывает касания (focusable = false) и не обрезается границами окна.
 */
@Composable
fun KeyPreviewBubble(
    text: String,
    anchor: LayoutCoordinates
) {
    val rect: Rect = anchor.boundsInWindow()
    val gapPx = with(LocalDensity.current) { 6.dp.roundToPx() }

    val provider = remember(rect, gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val x = rect.center.x.toInt() - popupContentSize.width / 2
                val y = rect.top.toInt() - popupContentSize.height - gapPx
                return IntOffset(
                    x.coerceIn(0, max(0, windowSize.width - popupContentSize.width)),
                    max(0, y)
                )
            }
        }
    }

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .shadow(8.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Меню доп. символов при долгом нажатии. Выбор — тапом по варианту
 * после отпускания пальца.
 */
@Composable
fun KeyPopup(
    options: List<String>,
    anchor: LayoutCoordinates,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val rect: Rect = anchor.boundsInWindow()
    val gapPx = with(LocalDensity.current) { 8.dp.roundToPx() }

    val provider = remember(rect, gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val x = rect.center.x.toInt() - popupContentSize.width / 2
                val y = rect.top.toInt() - popupContentSize.height - gapPx
                return IntOffset(
                    x.coerceIn(0, max(0, windowSize.width - popupContentSize.width)),
                    max(0, y)
                )
            }
        }
    }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp)
        ) {
            options.forEach { option ->
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
