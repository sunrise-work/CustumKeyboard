package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Фиксированная высота полосы подсказок. */
val SUGGESTION_BAR_HEIGHT = 36.dp

/**
 * Полоса подсказок фиксированной высоты.
 *
 * punctuation = false: до трёх слов, primaryIndex выделяется как основной вариант.
 * punctuation = true: знаки препинания, по одному на кнопку.
 * emojiIndex: слот с эмодзи (крупнее, не удаляется долгим нажатием).
 * onLongPress: долгое нажатие на слово. Вызывается с индексом слота и сопровождается вибрацией.
 */
@Composable
fun SuggestionBar(
    items: List<String>,
    primaryIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    punctuation: Boolean = false,
    emojiIndex: Int = -1,
    onLongPress: ((Int) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val slots = if (punctuation) items.size else 3

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SUGGESTION_BAR_HEIGHT)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until slots) {
            val text = items.getOrNull(index)
            val isPrimary = !punctuation && index == primaryIndex && text != null
            val isEmoji = !punctuation && index == emojiIndex && text != null
            val background = when {
                isPrimary -> colors.primary
                text != null -> colors.surface
                else -> colors.background
            }
            val textColor = if (isPrimary) colors.onPrimary else colors.onSurface

            val pick = onPick
            val longPress = onLongPress
            val longAllowed = !punctuation && !isEmoji && text != null && longPress != null

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(background)
                    .pointerInput(index, text, longAllowed) {
                        detectTapGestures(
                            onTap = {
                                if (text != null) pick(index)
                            },
                            onLongPress = {
                                if (longAllowed && longPress != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    longPress(index)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (text != null) {
                    Text(
                        text = text,
                        fontSize = when {
                            isEmoji -> 18.sp
                            punctuation -> 17.sp
                            else -> 15.sp
                        },
                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
