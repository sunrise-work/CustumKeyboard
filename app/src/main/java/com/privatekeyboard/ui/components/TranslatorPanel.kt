package com.privatekeyboard.ui.components

import android.view.inputmethod.InputConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.translator.TranslationDirection
import com.privatekeyboard.translator.TranslatorController
import com.privatekeyboard.translator.TranslatorInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ModelStatus { CHECKING, NOT_READY, DOWNLOADING, READY, ERROR }

/**
 * Панель переводчика.
 *
 * Сверху вниз: направление и статус словаря, поле ввода (буфер, который
 * заполняют клавиши), результат перевода в реальном времени, кнопка
 * «Вставить в чат». Перевод запускается автоматически после паузы в вводе,
 * но только когда словарь скачан: скачивание не начинается без нажатия кнопки.
 */
@Composable
fun TranslatorPanel(
    controller: TranslatorController,
    input: TranslatorInput,
    connectionProvider: () -> InputConnection?,
    onInsertToChat: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val inputScroll = rememberScrollState()
    val resultScroll = rememberScrollState()

    var direction by remember { mutableStateOf(TranslationDirection.RU_TO_EN) }
    var status by remember { mutableStateOf(ModelStatus.CHECKING) }
    var result by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val source = input.text

    // Проверка словаря при смене направления.
    LaunchedEffect(direction) {
        status = ModelStatus.CHECKING
        val ready = runCatching { controller.isReady(direction) }.getOrDefault(false)
        status = if (ready) ModelStatus.READY else ModelStatus.NOT_READY
    }

    // Перевод в реальном времени: пауза 350 мс после последнего символа.
    LaunchedEffect(source, direction, status) {
        if (status == ModelStatus.READY && source.isNotBlank()) {
            delay(350)
            translating = true
            try {
                result = controller.translate(direction, source)
                failed = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                translating = false
            }
        } else {
            result = ""
            failed = false
        }
    }

    // Новый текст прокручивает поле ввода к концу, чтобы был виден курсор.
    LaunchedEffect(source) {
        inputScroll.scrollTo(inputScroll.maxValue)
    }

    fun download() {
        if (status == ModelStatus.DOWNLOADING || status == ModelStatus.READY) return
        status = ModelStatus.DOWNLOADING
        scope.launch {
            status = try {
                controller.prepare(direction)
                ModelStatus.READY
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ModelStatus.ERROR
            }
        }
    }

    fun insert() {
        if (result.isNotBlank() && !translating) onInsertToChat(result)
    }

    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Верхняя строка: направление, статус словаря, закрытие.
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DirectionChip(label = direction.label) {
                direction = direction.flipped()
            }
            Spacer(Modifier.width(8.dp))
            StatusSlot(
                status = status,
                onDownload = { download() },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconChip(icon = Icons.Rounded.Close, description = "Закрыть") { onClose() }
        }

        Spacer(Modifier.height(6.dp))

        // Поле ввода. Клавиши пишут сюда, пока панель открыта.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(inputScroll)
            ) {
                if (source.isEmpty()) {
                    Text(
                        text = "Введите текст для перевода...",
                        fontSize = 15.sp,
                        color = colors.onSurface.copy(alpha = 0.45f)
                    )
                } else {
                    Text(
                        text = source,
                        fontSize = 15.sp,
                        color = colors.onSurface
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Pill(label = "Из поля", filled = false) {
                input.replaceAll(readSourceText(connectionProvider()))
            }
            if (source.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                IconChip(icon = Icons.Rounded.Clear, description = "Очистить") {
                    input.clear()
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Результат перевода.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant)
                .padding(10.dp)
                .verticalScroll(resultScroll)
        ) {
            val hint: String? = when {
                source.isBlank() -> "Перевод появится здесь"
                status != ModelStatus.READY -> "Скачайте офлайн-словарь, чтобы переводить"
                failed -> "Не удалось перевести. Попробуйте ещё раз"
                result.isEmpty() -> "Перевожу…"
                else -> null
            }
            if (hint != null) {
                Text(
                    text = hint,
                    fontSize = 14.sp,
                    color = colors.onSurface.copy(alpha = 0.55f)
                )
            } else {
                Text(
                    text = result,
                    fontSize = 16.sp,
                    color = colors.onSurface
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Крупная основная кнопка.
        Button(
            onClick = { insert() },
            enabled = result.isNotBlank() && !translating,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Вставить в чат",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DirectionChip(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = "Поменять направление",
            tint = colors.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StatusSlot(
    status: ModelStatus,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        when (status) {
            ModelStatus.CHECKING -> StatusText("Проверяю словарь…")
            ModelStatus.READY -> StatusText("Офлайн-словарь готов")
            ModelStatus.DOWNLOADING -> StatusText("Загружаю словарь…")
            ModelStatus.NOT_READY -> Pill(
                label = "Скачать офлайн-словарь ~30 МБ",
                filled = true,
                onClick = onDownload
            )
            ModelStatus.ERROR -> Pill(
                label = "Ошибка сети. Повторить",
                filled = true,
                onClick = onDownload
            )
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        maxLines = 1
    )
}

@Composable
private fun Pill(
    label: String,
    filled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container = if (filled) colors.primary else colors.surfaceVariant
    val content = if (filled) colors.onPrimary else colors.onSurface
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1
        )
    }
}

@Composable
private fun IconChip(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Берёт исходный текст из поля приложения: выделение или текст до курсора. */
private fun readSourceText(ic: InputConnection?): String {
    ic ?: return ""
    val selected = ic.getSelectedText(0)?.toString()
    if (!selected.isNullOrEmpty()) return selected
    return ic.getTextBeforeCursor(TranslatorInput.MAX_CHARS, 0)?.toString().orEmpty().trim()
}
