package com.privatekeyboard.translator

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class TranslationDirection(val source: String, val target: String, val label: String) {
    RU_TO_EN(TranslateLanguage.RUSSIAN, TranslateLanguage.ENGLISH, "RU → EN"),
    EN_TO_RU(TranslateLanguage.ENGLISH, TranslateLanguage.RUSSIAN, "EN → RU");

    fun flipped(): TranslationDirection = if (this == RU_TO_EN) EN_TO_RU else RU_TO_EN
}

/**
 * Офлайн-перевод на ML Kit. Модели скачиваются один раз через Google Play Services,
 * а сам перевод выполняется на устройстве. Текст не передаётся на внешние серверы.
 */
class TranslatorController {

    private val translators = HashMap<TranslationDirection, Translator>()
    private val modelManager = RemoteModelManager.getInstance()
    private val conditions = DownloadConditions.Builder().build()

    private fun translatorFor(direction: TranslationDirection): Translator =
        translators.getOrPut(direction) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(direction.source)
                    .setTargetLanguage(direction.target)
                    .build()
            )
        }

    /** true, если обе языковые модели уже скачаны. */
    suspend fun isReady(direction: TranslationDirection): Boolean {
        val sourceModel = TranslateRemoteModel.Builder(direction.source).build()
        val targetModel = TranslateRemoteModel.Builder(direction.target).build()
        val sourceOk = modelManager.isModelDownloaded(sourceModel).awaitResult()
        val targetOk = modelManager.isModelDownloaded(targetModel).awaitResult()
        return sourceOk && targetOk
    }

    /** Скачивает модели для направления, если их ещё нет. Требует сети один раз. */
    suspend fun prepare(direction: TranslationDirection) {
        translatorFor(direction).downloadModelIfNeeded(conditions).awaitResult()
    }

    suspend fun translate(direction: TranslationDirection, text: String): String =
        translatorFor(direction).translate(text).awaitResult()

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}