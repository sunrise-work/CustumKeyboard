package com.privatekeyboard.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatekeyboard.suggest.SnippetsStore
import com.privatekeyboard.suggest.UserDictionary
import com.privatekeyboard.suggest.generatePassword

/** Раздел «Быстрые шаблоны»: добавление, просмотр и удаление шаблонов. */
@Composable
fun SnippetsSection() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val store = remember { SnippetsStore.get(context) }

    var trigger by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    SettingsCard("Быстрые шаблоны (почты, пароли, фразы)") {
        Text(
            text = "Введите короткий код, например @@ или pass1, и текст для вставки. " +
                "Шаблон появится в подсказках, когда вы наберёте код.",
            fontSize = 12.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )

        OutlinedTextField(
            value = trigger,
            onValueChange = { trigger = it },
            label = { Text("Короткий код / триггер") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("Текст для вставки") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = {
                value = generatePassword()
                secret = true
            }) {
                Text("Пароль")
            }
        }

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Подпись в подсказке (необязательно)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Маскировать значение (пароль)",
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = colors.onSurface
            )
            Switch(checked = secret, onCheckedChange = { secret = it })
        }

        errorText?.let {
            Text(text = it, fontSize = 12.sp, color = colors.error)
        }

        Button(
            onClick = {
                val ok = store.add(trigger, value, label, secret)
                if (ok) {
                    trigger = ""
                    value = ""
                    label = ""
                    secret = false
                    errorText = null
                } else {
                    errorText = "Заполните код и текст. Код не должен содержать пробелов."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить шаблон")
        }

        if (store.items.isEmpty()) {
            Text(
                text = "Шаблонов пока нет",
                fontSize = 12.sp,
                color = colors.onSurface.copy(alpha = 0.6f)
            )
        }

        store.items.forEach { snippet ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snippet.trigger,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = if (snippet.secret) "••••••" else snippet.value,
                        fontSize = 12.sp,
                        color = colors.onSurface.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
                TextButton(onClick = { store.remove(snippet.trigger) }) {
                    Text("Удалить")
                }
            }
        }
    }
}

/** Очистка выученных слов и чёрного списка подсказок. */
@Composable
fun LearnedWordsSection() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dictionary = remember { UserDictionary.get(context) }

    SettingsCard("Изученные слова") {
        Text(
            text = "Слова, которые клавиатура запомнила, и слова, удалённые из подсказок. " +
                "После очистки они снова могут появиться.",
            fontSize = 12.sp,
            color = colors.onSurface.copy(alpha = 0.6f)
        )
        OutlinedButton(onClick = { dictionary.clearLearned() }) {
            Text("Очистить изученные слова")
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        content()
    }
}
