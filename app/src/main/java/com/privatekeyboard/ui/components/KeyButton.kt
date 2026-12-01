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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

private class CoordsHolder {
    var value: LayoutCoordinates? = null
}

/**
 * Клавиша. Тап и долгое нажатие обрабатываются одним detectTapGestures,
 * горизонтальный drag (пробел, Backspace) — отдельным pointerInput.
 * Лямбды читаются через rememberUpdatedState, поэтому pointerInput
 * не держит устаревшие замыкания.
 */
@Composable
fun RowScope.KeyButton(
    model: KeyModel,
    isActive: Boolean = false,
    onTap: () -> Unit,
    onLongPress: ((KeyModel, LayoutCoordinates) -> Unit)? = null,
    onDragStart: ((Float) -> Unit)? = null,
    onDrag: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null
) {
    val currentTap by rememberUpdatedState(onTap)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val coords = remember { CoordsHolder() }

    val isSwipeKey = onDragStart != null
    val colors = MaterialTheme.colorScheme
    val background = when {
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
            .background(background)
            .onGloballyPositioned { coords.value = it }
            .pointerInput(model.label) {
                detectTapGestures(
                    onTap = { currentTap() },
                    onLongPress = {
                        val c = coords.value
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
                            onDragStart = { offset -> currentDragStart?.invoke(offset.x) },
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