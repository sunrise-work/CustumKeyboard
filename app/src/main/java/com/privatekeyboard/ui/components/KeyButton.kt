package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.keyboard.KeyAction
import com.privatekeyboard.keyboard.KeyModel
import com.privatekeyboard.settings.KeyStyle
import com.privatekeyboard.settings.KeyboardSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Задержка перед началом непрерывного удаления. */
private const val HOLD_DELAY_MS = 350L

/** Интервал между символами при непрерывном удалении. */
private const val REPEAT_INTERVAL_MS = 50L

/** Порог в dp, после которого касание считается горизонтальным свайпом. */
private const val SWIPE_SLOP_DP = 12

/** Порог в dp для смахивания вверх по клавише с дополнительным символом. */
private const val FLICK_THRESHOLD_DP = 24

private class CoordsHolder {
    var value: LayoutCoordinates? = null
}

/** Обработчики одной клавиши. Читаются через rememberUpdatedState, поэтому всегда свежие. */
private class KeyCallbacks(
    val onTap: () -> Unit,
    val onLongPress: (() -> Unit)?,
    val onPressStart: (() -> Unit)?,
    val onPressEnd: (() -> Unit)?,
    val onDragStart: ((Float) -> Unit)?,
    val onDrag: ((Float) -> Unit)?,
    val onDragEnd: (() -> Unit)?,
    val flickValue: String?,
    val onFlickChange: ((Boolean) -> Unit)?,
    val onFlickCommit: ((String) -> Unit)?
)

/**
 * Клавиша клавиатуры.
 *
 * - Текстовые клавиши: бабл при касании, тап вводит символ, долгое нажатие
 *   открывает меню доп. символов.
 * - Смахивание вверх (только для клавиш с доп. символом): бабл показывает
 *   первый доп. символ, при отпускании он вводится вместо буквы.
 * - Backspace: тап удаляет символ, удержание повторяет удаление, горизонтальный
 *   свайп удаляет слова.
 * - Пробел: тап вставляет пробел, горизонтальный свайп двигает курсор.
 */
@Composable
fun RowScope.KeyButton(
    model: KeyModel,
    isActive: Boolean = false,
    onTap: () -> Unit,
    onLongPress: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewStart: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewEnd: (() -> Unit)? = null,
    onFlickChange: ((KeyModel, LayoutCoordinates, Boolean) -> Unit)? = null,
    onFlickCommit: ((String) -> Unit)? = null,
    onDragStart: ((Float) -> Unit)? = null,
    onDrag: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null
) {
    val coords = remember { CoordsHolder() }
    val isRepeatKey = model.action == KeyAction.Backspace
    val isTextKey = model.action is KeyAction.Text

    val longPress = onLongPress
    val previewStart = onPreviewStart
    val flickChange = onFlickChange
    val flickValue = if (isTextKey && onFlickCommit != null) model.popups.firstOrNull() else null

    val callbacks = KeyCallbacks(
        onTap = onTap,
        onLongPress = if (longPress != null && model.popups.isNotEmpty()) {
            { coords.value?.let { longPress(model, it) }; Unit }
        } else {
            null
        },
        onPressStart = if (previewStart != null && isTextKey && KeyboardSettings.previewEnabled) {
            { coords.value?.let { previewStart(model, it) }; Unit }
        } else {
            null
        },
        onPressEnd = if (isTextKey) onPreviewEnd else null,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        flickValue = flickValue,
        onFlickChange = if (flickChange != null && flickValue != null) {
            { active: Boolean -> coords.value?.let { flickChange(model, it, active) }; Unit }
        } else {
            null
        },
        onFlickCommit = onFlickCommit
    )
    val callbacksState = rememberUpdatedState(callbacks)

    val colors = MaterialTheme.colorScheme
    val background = when {
        isActive -> colors.primary
        isTextKey -> colors.surface
        else -> colors.surfaceVariant
    }
    val textColor = if (isActive) Color.White else colors.onSurface
    val hint = if (KeyboardSettings.showKeyHints) model.popups.firstOrNull() else null

    Box(
        modifier = Modifier
            .weight(model.weight)
            .fillMaxHeight()
            .padding(
                horizontal = KeyboardSettings.keyGapH.dp,
                vertical = KeyboardSettings.keyGapV.dp
            )
            .onGloballyPositioned { coords.value = it }
            .pointerInput(model.label) {
                handleKeyGestures(
                    callbacks = callbacksState,
                    repeats = isRepeatKey,
                    longPressMs = { KeyboardSettings.longPressMs.toLong() }
                )
            }
    ) {
        KeyFace(
            label = model.label,
            hint = hint,
            background = background,
            textColor = textColor,
            style = KeyboardSettings.keyStyle,
            radiusDp = KeyboardSettings.cornerRadiusDp,
            fontSp = KeyboardSettings.fontSizeSp,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Визуал клавиши без жестов. Используется в клавиатуре и в превью настроек.
 * Подсказка доп. символа выводится мелко в правом верхнем углу.
 */
@Composable
fun KeyFace(
    label: String,
    hint: String?,
    background: Color,
    textColor: Color,
    style: KeyStyle,
    radiusDp: Int,
    fontSp: Int,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(radiusDp.dp)
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Box(
        modifier = modifier
            .then(if (style == KeyStyle.CARD) Modifier.shadow(3.dp, shape) else Modifier)
            .clip(shape)
            .background(background)
            .then(if (style == KeyStyle.FLAT) Modifier.border(1.dp, outline, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = fontSp.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        if (hint != null) {
            Text(
                text = hint,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 5.dp),
                color = textColor.copy(alpha = 0.5f),
                fontSize = (fontSp * 0.6f).sp
            )
        }
    }
}

/**
 * Один жест на клавишу: тап, долгое нажатие, повтор Backspace, горизонтальный
 * свайп и смахивание вверх для доп. символа. Все решения принимаются здесь.
 */
private suspend fun PointerInputScope.handleKeyGestures(
    callbacks: State<KeyCallbacks>,
    repeats: Boolean,
    longPressMs: () -> Long
) {
    val slop = SWIPE_SLOP_DP.dp.toPx()
    val flickSlop = FLICK_THRESHOLD_DP.dp.toPx()

    coroutineScope {
        val scope = this
        awaitEachGesture {
            val down = awaitFirstDown()
            val cb = callbacks.value
            val onDragStart = cb.onDragStart
            val onDrag = cb.onDrag
            val onDragEnd = cb.onDragEnd
            val flickValue = cb.flickValue

            cb.onPressStart?.invoke()

            var dragging = false
            var flicking = false
            var longFired = false
            var repeated = false

            val longJob: Job? = cb.onLongPress?.let { action ->
                scope.launch {
                    delay(longPressMs())
                    longFired = true
                    action()
                }
            }

            val repeatJob: Job? = if (repeats) {
                scope.launch {
                    delay(HOLD_DELAY_MS)
                    while (isActive) {
                        repeated = true
                        cb.onTap()
                        delay(REPEAT_INTERVAL_MS)
                    }
                }
            } else {
                null
            }

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break

                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y

                // Смахивание вверх: только до долгого нажатия и только если движение вертикальное.
                if (!dragging && !longFired && flickValue != null) {
                    val nowFlicking = dy < -flickSlop && abs(dy) > abs(dx)
                    if (nowFlicking != flicking) {
                        flicking = nowFlicking
                        if (flicking) {
                            longJob?.cancel()
                            repeatJob?.cancel()
                        }
                        cb.onFlickChange?.invoke(flicking)
                    }
                }

                if (flicking) {
                    change.consume()
                    continue
                }

                if (!dragging && onDragStart != null && abs(dx) > slop) {
                    dragging = true
                    longJob?.cancel()
                    repeatJob?.cancel()
                    onDragStart(down.position.x)
                }
                if (dragging) {
                    change.consume()
                    onDrag?.invoke(change.position.x)
                }
            }

            longJob?.cancel()
            repeatJob?.cancel()
            cb.onPressEnd?.invoke()

            when {
                flicking -> {
                    cb.onFlickChange?.invoke(false)
                    flickValue?.let { cb.onFlickCommit?.invoke(it) }
                }
                dragging -> onDragEnd?.invoke()
                !longFired && !repeated -> cb.onTap()
            }
        }
    }
}
