package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.keyboard.KeyAction
import com.privatekeyboard.keyboard.KeyModel
import com.privatekeyboard.settings.KeyboardSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Задержка перед началом непрерывного удаления при удержании Backspace. */
private const val HOLD_DELAY_MS = 350L

/** Интервал между символами при непрерывном удалении. */
private const val REPEAT_INTERVAL_MS = 50L

/** Состояние одной клавиши: координаты, задача повтора и флаг, что повтор уже сработал. */
private class KeyHoldState {
    var coords: LayoutCoordinates? = null
    var repeatJob: Job? = null
    var repeated = false

    fun cancelRepeat() {
        repeatJob?.cancel()
        repeatJob = null
    }
}

/**
 * Клавиша клавиатуры.
 *
 * - Backspace: один символ на тап; при удержании дольше HOLD_DELAY_MS
 *   удаление повторяется каждые REPEAT_INTERVAL_MS, пока палец на клавише.
 *   Горизонтальный свайп отменяет повтор и переходит к удалению слов.
 * - Текстовые клавиши: при нажатии показывается бабл-предпросмотр над клавишей,
 *   при отпускании он исчезает. Долгое нажатие заменяет бабл меню доп. символов.
 * - Пробел: свайп двигает курсор через onDrag*.
 *
 * Лямбды читаются через rememberUpdatedState, поэтому pointerInput
 * не держит устаревшие замыкания.
 */
@Composable
fun RowScope.KeyButton(
    model: KeyModel,
    isActive: Boolean = false,
    onTap: () -> Unit,
    onLongPress: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewStart: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onPreviewEnd: (() -> Unit)? = null,
    onDragStart: ((Float) -> Unit)? = null,
    onDrag: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null
) {
    val currentTap by rememberUpdatedState(onTap)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentPreviewStart by rememberUpdatedState(onPreviewStart)
    val currentPreviewEnd by rememberUpdatedState(onPreviewEnd)
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)

    val scope = rememberCoroutineScope()
    val hold = remember { KeyHoldState() }
    DisposableEffect(Unit) {
        onDispose { hold.cancelRepeat() }
    }

    val isRepeatKey = model.action == KeyAction.Backspace
    val isPreviewKey = model.action is KeyAction.Text
    val isSwipeKey = onDragStart != null

    val colors = MaterialTheme.colorScheme
    val bgColor = when {
        isActive -> colors.primary
        model.action is KeyAction.Text -> colors.surface
        else -> colors.surfaceVariant
    }
    val textColor = if (isActive) Color.White else colors.onSurface
    val radius = KeyboardSettings.cornerRadiusDp.dp

    Box(
        modifier = Modifier
            .weight(model.weight)
            .fillMaxHeight()
            .padding(3.dp)
            .clip(RoundedCornerShape(radius))
            .background(bgColor)
            .onGloballyPositioned { hold.coords = it }
            .pointerInput(model.label) {
                detectTapGestures(
                    onPress = { _ ->
                        hold.repeated = false
                        if (isRepeatKey) {
                            hold.cancelRepeat()
                            hold.repeatJob = scope.launch {
                                delay(HOLD_DELAY_MS)
                                while (isActive) {
                                    hold.repeated = true
                                    currentTap()
                                    delay(REPEAT_INTERVAL_MS)
                                }
                            }
                        } else if (isPreviewKey) {
                            hold.coords?.let { currentPreviewStart?.invoke(model, it) }
                        }

                        tryAwaitRelease()

                        if (isRepeatKey) hold.cancelRepeat()
                        if (isPreviewKey) currentPreviewEnd?.invoke()
                    },
                    onTap = { _ ->
                        // Если непрерывное удаление уже сработало, одиночный символ не добавляем.
                        if (!isRepeatKey || !hold.repeated) currentTap()
                    },
                    onLongPress = { _ ->
                        val c = hold.coords
                        if (c != null && model.popups.isNotEmpty()) {
                            currentLongPress?.invoke(model, c)
                        }
                    }
                )
            }
            .then(
                if (isSwipeKey) {
                    Modifier.pointerInput(model.label) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                // Свайп важнее повтора: удаление слов начинается, повтор останавливается.
                                hold.cancelRepeat()
                                currentDragStart?.invoke(offset.x)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentDrag?.invoke(change.position.x)
                            },
                            onDragEnd = { currentDragEnd?.invoke() },
                            onDragCancel = { currentDragEnd?.invoke() }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = model.label,
            color = textColor,
            fontSize = KeyboardSettings.fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}
