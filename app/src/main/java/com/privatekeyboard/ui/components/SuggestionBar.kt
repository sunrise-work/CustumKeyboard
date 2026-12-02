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

val SUGGESTION_BAR_HEIGHT = 40.dp

/**
 * Полоса из трёх подсказок. Средняя (primaryIndex) выделена как основной вариант,
 * именно он применяется при автозамене по пробелу.
 */
@Composable
fun SuggestionBar(
    items: List<String>,
    primaryIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SUGGESTION_BAR_HEIGHT)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until 3) {
            val text = items.getOrNull(index)
            val isPrimary = index == primaryIndex && text != null
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            isPrimary -> colors.primary
                            text != null -> colors.surface
                            else -> colors.background
                        }
                    )
                    .then(if (text != null) Modifier.clickable { onPick(index) } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                if (text != null) {
                    Text(
                        text = text,
                        fontSize = 15.sp,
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
