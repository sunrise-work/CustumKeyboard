package com.privatekeyboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
 * punctuation = true: знаки препинания, по одному на кнопку, без выделения.
 */
@Composable
fun SuggestionBar(
    items: List<String>,
    primaryIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    punctuation: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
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
            val background = when {
                isPrimary -> colors.primary
                text != null -> colors.surface
                else -> colors.background
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(background)
                    .then(if (text != null) Modifier.clickable { onPick(index) } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                if (text != null) {
                    Text(
                        text = text,
                        fontSize = if (punctuation) 17.sp else 15.sp,
                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isPrimary) colors.onPrimary else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
