package com.privatekeyboard.translator

import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class TranslationDirection(val source: String, val target: String, val label: String) {
    RU_TO_EN(TranslateLanguage.RUSSIAN, TranslateLanguage.ENGLISH, "RU → EN"),
    EN_TO_RU(TranslateLanguage.ENGLISH, TranslateLanguage.RUSSIAN, "EN → RU");

    fun flipped(): TranslationDirection = if (this == RU_TO_EN) EN_TO_RU else RU_TO_EN
}

/** Состояние офлайн-словаря для текущего направления. */
enum class TranslatorStatus { CHECKING, NOT_READY, DOWNLOADING, READY, ERROR }

/**
 * Живой перевод прямо в поле приложения.
 *
 * Клавиши переводчика печатают в активное поле через InputConnection. Текст, набранный
 * с момента последней фиксации, хранится в segment, и поле всегда заканчивается им.
 * Перевод запускается:
 * - сразу после точки, восклицательного или вопросительного знака;
 * - через PAUSE_MS после пробела, если пользователь не продолжил печатать;
 * - при Enter и при закрытии панели.
 * Перед заменой проверяется, что текст перед курсором всё ещё совпадает с фразой.
 * Если пользователь сдвинул курсор или ввёл текст во время перевода, замена пропускается.
 *
 * Сеть не используется: перевод выполняется ML Kit на устройстве.
 */
class TranslatorController(private val connection: () -> InputConnection?) {

    companion object {
        /** Пауза после пробела, после которой фраза переводится. */
        private const val PAUSE_MS = 400L

        /** Знаки конца предложения: перевод запускается сразу. */
        private const val SENTENCE_END = ".!?…"

        /** Предел длины фразы. Более длинный текст не переводится, чтобы не копить ожидание. */
        private const val MAX_SEGMENT = 200
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val translators = HashMap<TranslationDirection, Translator>()
    private val modelManager = RemoteModelManager.getInstance()
    private val conditions = DownloadConditions.Builder().build()

    /** Набранный, но ещё не переведённый текст. Поле заканчивается им. */
    private val segment = StringBuilder()

    /** Отложенный перевод. Отменяется при каждом новом символе. */
    private var debounceJob: Job? = null

    var direction by mutableStateOf(TranslationDirection.RU_TO_EN)
        private set

    var status by mutableStateOf(TranslatorStatus.CHECKING)
        private set

    init {
        refreshStatus()
    }

    fun toggleDirection() {
        direction = direction.flipped()
        refreshStatus()
    }

    /** Проверяет, скачан ли словарь для текущего направления. */
    fun refreshStatus() {
        status = TranslatorStatus.CHECKING
        val target = direction
        scope.launch {
            val ready = runCatching { isReady(target) }.getOrDefault(false)
            if (target == direction) {
                status = if (ready) TranslatorStatus.READY else TranslatorStatus.NOT_READY
            }
        }
    }

    /** Скачивает словарь для текущего направления. Нужна сеть один раз. */
    fun download() {
        if (status == TranslatorStatus.DOWNLOADING || status == TranslatorStatus.READY) return
        val target = direction
        status = TranslatorStatus.DOWNLOADING
        scope.launch {
            val ok = try {
                prepare(target)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (target == direction) {
                status = if (ok) TranslatorStatus.READY else TranslatorStatus.ERROR
            } else {
                refreshStatus()
            }
        }
    }

    /** Обычный символ или пробел. Печатается в поле и добавляется к фразе. */
    fun typed(text: String) {
        connection()?.commitText(text, 1)
        segment.append(text)
        if (segment.length > MAX_SEGMENT) segment.setLength(0)

        debounceJob?.cancel()
        debounceJob = null
        when {
            text.any { it in SENTENCE_END } -> {
                debounceJob = scope.launch { translateSegment() }
            }
            text.isNotEmpty() && text.last().isWhitespace() -> {
                debounceJob = scope.launch {
                    delay(PAUSE_MS)
                    translateSegment()
                }
            }
        }
    }

    /** Backspace: удаляет символ из поля и из фразы. */
    fun backspace() {
        debounceJob?.cancel()
        debounceJob = null
        if (segment.isNotEmpty()) segment.setLength(segment.length - 1)
        connection()?.deleteSurroundingText(1, 0)
    }

    /** Enter: фиксирует фразу с переводом и переводит строку. */
    fun newLine() {
        debounceJob?.cancel()
        debounceJob = null
        scope.launch {
            translateSegment()
            segment.setLength(0)
            connection()?.commitText("\n", 1)
        }
    }

    /** Закрытие панели: переводит и фиксирует незавершённую фразу. */
    fun endPhrase() {
        debounceJob?.cancel()
        debounceJob = null
        if (segment.isEmpty()) return
        scope.launch {
            translateSegment()
            segment.setLength(0)
        }
    }

    fun close() {
        scope.cancel()
        translators.values.forEach { it.close() }
        translators.clear()
    }

    private suspend fun translateSegment() {
        val snapshot = segment.toString()
        if (snapshot.isBlank() || status != TranslatorStatus.READY) return

        val core = snapshot.trimEnd()
        val tail = snapshot.substring(core.length)
        val dir = direction

        val translated = try {
            translate(dir, core)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }

        val ic = connection() ?: return
        if (segment.toString() != snapshot) return
        val before = ic.getTextBeforeCursor(snapshot.length, 0)?.toString()
        if (before != snapshot) return

        ic.deleteSurroundingText(snapshot.length, 0)
        ic.commitText(translated + tail, 1)
        segment.setLength(0)
    }

    private fun translatorFor(dir: TranslationDirection): Translator =
        translators.getOrPut(dir) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(dir.source)
                    .setTargetLanguage(dir.target)
                    .build()
            )
        }

    private suspend fun isReady(dir: TranslationDirection): Boolean {
        val sourceOk = modelManager
            .isModelDownloaded(TranslateRemoteModel.Builder(dir.source).build())
            .awaitResult()
        val targetOk = modelManager
            .isModelDownloaded(TranslateRemoteModel.Builder(dir.target).build())
            .awaitResult()
        return sourceOk && targetOk
    }

    private suspend fun prepare(dir: TranslationDirection) {
        translatorFor(dir).downloadModelIfNeeded(conditions).awaitResult()
    }

    private suspend fun translate(dir: TranslationDirection, text: String): String =
        translatorFor(dir).translate(text).awaitResult()
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
