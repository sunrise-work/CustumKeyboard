package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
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

/** Порог в dp, после которого касание считается горизонтальным свайпом (пробел, Backspace). */
private const val SWIPE_SLOP_DP = 12

/** Порог в dp для смахивания вверх по клавише с дополнительным символом. */
private const val FLICK_THRESHOLD_DP = 24

/** Порог в dp, после которого горизонтальное движение по букве становится свайп-вводом слова. */
private const val SWIPE_TYPING_SLOP_DP = 28

private class CoordsHolder {
    var value: LayoutCoordinates? = null
}

/** Обработчики одной клавиши. Читаются через rememberUpdatedState, поэтому всегда свежие. */
private class KeyCallbacks(
    val onTap: () -> Unit,
    val onLongPress: (() -> Unit)?,
    val onHoldStart: ((Float) -> Unit)?,
    val onHoldMove: ((Float) -> Unit)?,
    val onHoldRelease: (() -> Unit)?,
    val onPressStart: (() -> Unit)?,
    val onPressEnd: (() -> Unit)?,
    val onDragStart: ((Float) -> Unit)?,
    val onDrag: ((Float) -> Unit)?,
    val onDragEnd: (() -> Unit)?,
    val flickValue: String?,
    val onFlickChange: ((Boolean) -> Unit)?,
    val onFlickCommit: ((String) -> Unit)?,
    val onSwipeStart: ((Offset) -> Unit)?,
    val onSwipeMove: ((Offset) -> Unit)?,
    val onSwipeEnd: (() -> Unit)?
)

/**
 * Клавиша клавиатуры.
 *
 * - Текстовые клавиши: бабл при касании, тап вводит символ.
 * - Долгое нажатие открывает меню доп. символов. Палец можно не отпускать:
 *   сдвиг по горизонтали выбирает вариант, отпускание вставляет его.
 * - Смахивание вверх: бабл с первым доп. символом, при отпускании он вводится.
 * - Горизонтальный сдвиг по букве (если включён свайп-ввод): жест передаётся
 *   в onSwipe*, сетка рисует шлейф и подбирает слово.
 * - Backspace: тап удаляет символ, удержание повторяет удаление, свайп удаляет слова.
 * - Пробел: тап вставляет пробел, свайп двигает курсор.
 *
 * Координаты жестов для onSwipe* — экранные.
 */
@Composable
fun RowScope.KeyButton(
    model: KeyModel,
    caption: String = model.label,
    isActive: Boolean = false,
    onTap: () -> Unit,
    onLongPress: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewStart: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewEnd: (() -> Unit)? = null,
    onFlickChange: ((KeyModel, LayoutCoordinates, Boolean) -> Unit)? = null,
    onFlickCommit: ((String) -> Unit)? = null,
    holdSlide: HoldSlideSession? = null,
    onHoldRelease: (() -> Unit)? = null,
    onPositioned: ((LayoutCoordinates) -> Unit)? = null,
    onSwipeStart: ((Offset) -> Unit)? = null,
    onSwipeMove: ((Offset) -> Unit)? = null,
    onSwipeEnd: (() -> Unit)? = null,
    onDragStart: ((Float) -> Unit)? = null,
    onDrag: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null
) {
    val coords = remember { CoordsHolder() }
    val isRepeatKey = model.action == KeyAction.Backspace
    val isTextKey = model.action is KeyAction.Text
    val session = holdSlide
    val holdEnabled = session != null && isTextKey && model.popups.isNotEmpty()
    val flickValue = if (isTextKey && onFlickCommit != null) model.popups.firstOrNull() else null

    val toScreen: (Offset) -> Offset = { local ->
        coords.value?.positionOnScreen()?.plus(local) ?: local
    }

    val holdStartLocal: (Float) -> Unit = { localX ->
        val c = coords.value
        if (c != null && session != null) session.start(c.positionOnScreen().x + localX)
    }
    val holdMoveLocal: (Float) -> Unit = { localX ->
        val c = coords.value
        if (c != null && session != null) session.moveTo(c.positionOnScreen().x + localX)
    }
    val longPressLocal: () -> Unit = {
        val c = coords.value
        if (c != null && onLongPress != null) onLongPress(model, c)
    }
    val previewLocal: () -> Unit = {
        val c = coords.value
        if (c != null && onPreviewStart != null) onPreviewStart(model, c)
    }
    val flickChangeLocal: (Boolean) -> Unit = { active ->
        val c = coords.value
        if (c != null && onFlickChange != null) onFlickChange(model, c, active)
    }
    val swipeStartLocal: (Offset) -> Unit = { local ->
        onSwipeStart?.invoke(toScreen(local))
    }
    val swipeMoveLocal: (Offset) -> Unit = { local ->
        onSwipeMove?.invoke(toScreen(local))
    }

    val callbacks = KeyCallbacks(
        onTap = onTap,
        onLongPress = if (onLongPress != null && model.popups.isNotEmpty()) longPressLocal else null,
        onHoldStart = if (holdEnabled) holdStartLocal else null,
        onHoldMove = if (holdEnabled) holdMoveLocal else null,
        onHoldRelease = if (holdEnabled) onHoldRelease else null,
        onPressStart = if (onPreviewStart != null && isTextKey && KeyboardSettings.previewEnabled) {
            previewLocal
        } else {
            null
        },
        onPressEnd = if (isTextKey) onPreviewEnd else null,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        flickValue = flickValue,
        onFlickChange = if (onFlickChange != null && flickValue != null) flickChangeLocal else null,
        onFlickCommit = onFlickCommit,
        onSwipeStart = if (onSwipeStart != null && isTextKey) swipeStartLocal else null,
        onSwipeMove = if (onSwipeMove != null && isTextKey) swipeMoveLocal else null,
        onSwipeEnd = if (onSwipeEnd != null && isTextKey) onSwipeEnd else null
    )
    val callbacksState = rememberUpdatedState(callbacks)

    val colors = MaterialTheme.colorScheme
    val background = when {
        isActive -> colors.primary
        isTextKey -> colors.surface
        else -> colors.surfaceVariant
    }
    val textColor = if (isActive) colors.onPrimary else colors.onSurface
    val hint = if (KeyboardSettings.showKeyHints) model.popups.firstOrNull() else null

    Box(
        modifier = Modifier
            .weight(model.weight)
            .fillMaxHeight()
            .padding(
                horizontal = KeyboardSettings.keyGapH.dp,
                vertical = KeyboardSettings.keyGapV.dp
            )
            .onGloballyPositioned { c ->
                coords.value = c
                onPositioned?.invoke(c)
            }
            .pointerInput(model.label) {
                handleKeyGestures(
                    callbacks = callbacksState,
                    repeats = isRepeatKey,
                    longPressMs = { KeyboardSettings.longPressMs.toLong() }
                )
            }
    ) {
        @Composable
KeyFace(
        label = caption,
        hint = hint,
        background = background,
        textColor = textColor,
        style = KeyboardSettings.keyStyle,
        radiusDp = KeyboardSettings.cornerRadiusDp,
        fontSp = KeyboardSettings.fontSizeSp,
        modifier = Modifier.fillMaxSize(),
        icon = if (model.action == KeyAction.Emoji) Icons.Outlined.EmojiEmotions else null
) {
    val shape = RoundedCornerShape(radiusDp.dp)
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val opacity = KeyboardSettings.keyOpacityPct / 100f
    Box(
        modifier = modifier
            .then(if (style == KeyStyle.CARD) Modifier.shadow(3.dp, shape) else Modifier)
            .clip(shape)
            .background(background.copy(alpha = opacity))
            .then(if (style == KeyStyle.FLAT) Modifier.border(1.dp, outline, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            // Векторная иконка монохромная и окрашивается цветом темы.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = label,
                color = textColor,
                fontSize = fontSp.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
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
        )


@Composable
fun KeyFace(
    label: String,
    hint: String?,
    background: Color,
    textColor: Color,
    style: KeyStyle,
    radiusDp: Int,
    fontSp: Int,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(radiusDp.dp)
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val opacity = KeyboardSettings.keyOpacityPct / 100f
    Box(
        modifier = modifier
            .then(if (style == KeyStyle.CARD) Modifier.shadow(3.dp, shape) else Modifier)
            .clip(shape)
            .background(background.copy(alpha = opacity))
            .then(if (style == KeyStyle.FLAT) Modifier.border(1.dp, outline, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            // Векторная иконка монохромная и окрашивается цветом темы.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = label,
                color = textColor,
                fontSize = fontSp.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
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
 * Один жест на клавишу. Порядок решений:
 * 1) после долгого нажатия палец управляет выбором в меню (onHoldMove / onHoldRelease);
 * 2) после смахивания вверх палец ничего не меняет;
 * 3) горизонтальный сдвиг по букве запускает свайп-ввод (onSwipe*);
 * 4) горизонтальный сдвиг по пробелу или Backspace двигает курсор или удаляет слово.
 */
private suspend fun PointerInputScope.handleKeyGestures(
    callbacks: State<KeyCallbacks>,
    repeats: Boolean,
    longPressMs: () -> Long
) {
    val slop = SWIPE_SLOP_DP.dp.toPx()
    val flickSlop = FLICK_THRESHOLD_DP.dp.toPx()
    val typingSlop = SWIPE_TYPING_SLOP_DP.dp.toPx()

    coroutineScope {
        val scope = this
        awaitEachGesture {
            val down = awaitFirstDown()
            val cb = callbacks.value
            val onDragStart = cb.onDragStart
            val onDrag = cb.onDrag
            val onDragEnd = cb.onDragEnd
            val flickValue = cb.flickValue
            val onSwipeStart = cb.onSwipeStart
            val onSwipeMove = cb.onSwipeMove

            cb.onPressStart?.invoke()

            var dragging = false
            var flicking = false
            var swiping = false
            var longFired = false
            var repeated = false

            val longJob: Job? = cb.onLongPress?.let { action ->
                scope.launch {
                    delay(longPressMs())
                    longFired = true
                    cb.onHoldStart?.invoke(down.position.x)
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

                if (longFired) {
                    cb.onHoldMove?.invoke(change.position.x)
                    change.consume()
                    continue
                }

                if (swiping) {
                    onSwipeMove?.invoke(change.position)
                    change.consume()
                    continue
                }

                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y

                if (!dragging && flickValue != null) {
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

                if (!dragging && onSwipeStart != null && abs(dx) > typingSlop && abs(dx) > abs(dy)) {
                    swiping = true
                    longJob?.cancel()
                    repeatJob?.cancel()
                    cb.onPressEnd?.invoke()
                    onSwipeStart(down.position)
                    onSwipeMove?.invoke(change.position)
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
                swiping -> cb.onSwipeEnd?.invoke()
                flicking -> {
                    cb.onFlickChange?.invoke(false)
                    flickValue?.let { cb.onFlickCommit?.invoke(it) }
                }
                longFired -> cb.onHoldRelease?.invoke()
                dragging -> onDragEnd?.invoke()
                !repeated -> cb.onTap()
            }
        }
    }
}
