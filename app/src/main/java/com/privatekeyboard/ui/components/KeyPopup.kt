package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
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
import kotlin.math.abs
import kotlin.math.max

/** Порог в пикселях, после которого палец считается сдвинутым (отделяет дрожь от выбора). */
private const val MOVE_SLOP_PX = 12f

/**
 * Состояние выбора символа «удержать и провести». Один экземпляр на сетку.
 *
 * Координаты пальца и вариантов берутся в экранной системе (positionOnScreen),
 * потому что меню находится в отдельном окне.
 */
class HoldSlideSession {

    var isOpen by mutableStateOf(false)
        private set

    var options by mutableStateOf<List<String>>(emptyList())
        private set

    /** true, если палец уже сдвинулся от места нажатия. Без движения символ не вставляется. */
    var moved by mutableStateOf(false)
        private set

    private var fingerX by mutableFloatStateOf(0f)
    private var startX = 0f
    private val optionRects = HashMap<Int, Rect>()

    /** Палец опустили на клавишу. x — экранная координата. */
    fun start(x: Float) {
        startX = x
        fingerX = x
        moved = false
    }

    fun open(choices: List<String>) {
        options = choices
        optionRects.clear()
        isOpen = true
    }

    /** Палец двигается. x — экранная координата. */
    fun moveTo(x: Float) {
        fingerX = x
        if (!moved && abs(x - startX) > MOVE_SLOP_PX) moved = true
    }

    fun setOptionRect(index: Int, rect: Rect) {
        optionRects[index] = rect
    }

    /** Индекс подсвеченного варианта. До движения подсвечен первый. */
    fun highlightIndex(): Int = if (moved) indexAt(fingerX).coerceAtLeast(0) else 0

    /** Символ для вставки при отпускании. Null, если палец не двигали или увели за пределы меню. */
    fun selectedOnRelease(): String? {
        if (!isOpen || !moved || !isInsideOptions(fingerX)) return null
        return options.getOrNull(indexAt(fingerX))
    }

    fun close() {
        isOpen = false
        options = emptyList()
        optionRects.clear()
        moved = false
    }

    /** Ближайший по центру вариант. -1, если позиции ещё не известны. */
    private fun indexAt(x: Float): Int {
        if (optionRects.isEmpty()) return -1
        return optionRects.minByOrNull { abs(it.value.center.x - x) }?.key ?: -1
    }

    private fun isInsideOptions(x: Float): Boolean {
        if (optionRects.isEmpty()) return false
        val left = optionRects.values.minOf { it.left }
        val right = optionRects.values.maxOf { it.right }
        return x in left..right
    }
}

/** Бабл-предпросмотр нажатой клавиши или смахивания. Не перехватывает касания. */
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
 * Меню доп. символов при долгом нажатии. Подсвеченный вариант следует за пальцем.
 * Тап по варианту тоже выбирает его (совместимость).
 */
@Composable
fun KeyPopup(
    options: List<String>,
    anchor: LayoutCoordinates,
    session: HoldSlideSession,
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

    val colors = MaterialTheme.colorScheme
    val highlight = session.highlightIndex()

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .padding(4.dp)
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == highlight
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.primary else colors.surfaceVariant)
                        .onGloballyPositioned { session.setOptionRect(index, it.toScreenRect()) }
                        .clickable { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) colors.onPrimary else colors.onSurface
                    )
                }
            }
        }
    }
}

private fun LayoutCoordinates.toScreenRect(): Rect {
    val p = positionOnScreen()
    return Rect(p.x, p.y, p.x + size.width, p.y + size.height)
}
