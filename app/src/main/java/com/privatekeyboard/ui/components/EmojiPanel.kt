package com.privatekeyboard.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.emoji.EmojiData
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Недавние эмодзи. Хранятся локально в SharedPreferences, максимум 30 записей.
 */
class EmojiRecents private constructor(context: Context) {

    companion object {
        private const val PREFS = "emoji_prefs"
        private const val KEY = "recent"
        const val MAX = 30

        @Volatile
        private var instance: EmojiRecents? = null

        fun get(context: Context): EmojiRecents {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: EmojiRecents(context.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Список для Compose: изменения перерисовывают вкладку «Недавние». */
    val items = mutableStateListOf<String>()

    init {
        prefs.getString(KEY, null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?.take(MAX)
            ?.let { items.addAll(it) }
    }

    /** Отмечает эмодзи как недавно использованный. */
    fun use(emoji: String) {
        items.remove(emoji)
        items.add(0, emoji)
        while (items.size > MAX) items.removeAt(items.lastIndex)
        prefs.edit().putString(KEY, items.joinToString("\n")).apply()
    }
}

/**
 * Панель эмодзи. Занимает место сетки букв.
 * Вкладки: «Недавние» и категории. Внизу кнопка ABC (к буквам) и Backspace.
 */
@Composable
fun EmojiPanel(
    onInsert: (String) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val recents = remember { EmojiRecents.get(context) }
    val categories = EmojiData.categories
    val colors = MaterialTheme.colorScheme

    // 0 — «Недавние», дальше категории со сдвигом на 1.
    var selected by remember { mutableIntStateOf(if (recents.items.isEmpty()) 1 else 0) }
    val list: List<String> = if (selected == 0) {
        recents.items.toList()
    } else {
        categories[selected - 1].emojis
    }

    Column(modifier = modifier.fillMaxSize().background(colors.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmojiTab(label = "🕘", active = selected == 0) { selected = 0 }
            categories.forEachIndexed { index, category ->
                EmojiTab(label = category.icon, active = selected == index + 1) {
                    selected = index + 1
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (list.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Здесь будут недавние эмодзи",
                        fontSize = 13.sp,
                        color = colors.onSurface.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    items(list) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    recents.use(emoji)
                                    onInsert(emoji)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 26.sp)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomKey(label = "ABC", width = 64.dp) { onClose() }
            Spacer(Modifier.weight(1f))
            BackspaceKey { onBackspace() }
        }
    }
}

@Composable
private fun EmojiTab(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(44.dp, 36.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) colors.primary else colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, fontSize = 18.sp)
    }
}

@Composable
private fun BottomKey(label: String, width: Dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
    }
}

/** Backspace: тап удаляет символ, удержание повторяет удаление. */
@Composable
private fun BackspaceKey(onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(onDelete)
    Box(
        modifier = Modifier
            .width(64.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        current()
                        val job = scope.launch {
                            delay(350L)
                            while (isActive) {
                                current()
                                delay(60L)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Backspace,
            contentDescription = "Удалить",
            tint = colors.onSurface,
            modifier = Modifier.size(22.dp)
        )
    }
}
