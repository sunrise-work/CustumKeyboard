package com.privatekeyboard.ui.components

import android.view.inputmethod.InputConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.translator.TranslationDirection
import com.privatekeyboard.translator.TranslatorController
import kotlinx.coroutines.launch

private const val MAX_SOURCE_CHARS = 1500

/**
 * Панель перевода. Исходный текст берётся из активного поля:
 * выделение, а если его нет — текст до курсора.
 */
@Composable
fun TranslatorPanel(
    controller: TranslatorController,
    connectionProvider: () -> InputConnection?,
    onInsert: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var direction by remember { mutableStateOf(TranslationDirection.RU_TO_EN) }
    var source by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var ready by remember { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun readSource() {
        source = readSourceText(connectionProvider())
        result = ""
        status = if (source.isBlank()) "Выделите текст или поставьте курсор после текста" else ""
    }

    LaunchedEffect(Unit) { readSource() }

    LaunchedEffect(direction) {
        ready = null
        ready = runCatching { controller.isReady(direction) }.getOrDefault(false)
    }

    fun translate() {
        if (busy || source.isBlank()) return
        busy = true
        status = "Перевожу…"
        scope.launch {
            try {
                if (ready != true) {
                    status = "Загружаю модели (нужен интернет один раз)…"
                    controller.prepare(direction)
                    ready = true
                }
                result = controller.translate(direction, source)
                status = ""
            } catch (e: Exception) {
                status = "Не удалось перевести. Проверьте интернет для загрузки моделей."
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PanelButton(direction.label) {
                direction = direction.flipped()
                result = ""
                status = ""
            }
            Spacer(Modifier.width(6.dp))
            PanelButton("Из поля") { readSource() }
            Spacer(Modifier.weight(1f))
            PanelButton(if (busy) "…" else "Перевести", enabled = !busy) { translate() }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Исходный текст",
            fontSize = 11.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface)
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = source.ifEmpty { "Текст не найден" },
                fontSize = 14.sp,
                color = colors.onSurface
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Перевод",
            fontSize = 11.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant)
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = result.ifEmpty { "Перевод появится здесь" },
                fontSize = 14.sp,
                color = if (result.isEmpty()) colors.onSurface.copy(alpha = 0.5f) else colors.onSurface
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            PanelButton("Вставить перевод", enabled = result.isNotEmpty()) {
                onInsert(result)
            }
            Spacer(Modifier.width(8.dp))
            if (status.isNotEmpty()) {
                Text(
                    text = status,
                    fontSize = 12.sp,
                    color = colors.onSurface.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun PanelButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.4f)
        )
    }
}

private fun readSourceText(ic: InputConnection?): String {
    ic ?: return ""
    val selected = ic.getSelectedText(0)?.toString()
    if (!selected.isNullOrEmpty()) return selected
    return ic.getTextBeforeCursor(MAX_SOURCE_CHARS, 0)?.toString().orEmpty().trim()
}