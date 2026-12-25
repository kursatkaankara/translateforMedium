package com.kursatkaankara.turkceoku.translate

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.kursatkaankara.turkceoku.text.InlineMarkup
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Bir kez indirilen dil modeliyle internetsiz çeviri (ML Kit). */
interface OfflineTranslator : Translator {
    suspend fun isReady(from: String = "en"): Boolean
    suspend fun download(from: String = "en")
    suspend fun delete()
}

class DeviceTranslator : OfflineTranslator {
    private val models get() = RemoteModelManager.getInstance()

    override suspend fun isReady(from: String): Boolean = runCatching {
        // İngilizce ML Kit'in içinde gelir; ayrıca indirilen modeller arasında görünmez.
        val downloaded = models.getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }
        listOf(language(from), TARGET_LANGUAGE).all { it == TranslateLanguage.ENGLISH || it in downloaded }
    }.getOrDefault(false)

    override suspend fun download(from: String) {
        client(from).use { it.downloadModelIfNeeded(DownloadConditions.Builder().build()).await() }
    }

    override suspend fun delete() {
        models.getDownloadedModels(TranslateRemoteModel::class.java).await()
            .filter { it.language != TranslateLanguage.ENGLISH }
            .forEach { models.deleteDownloadedModel(it).await() }
    }

    override suspend fun translate(texts: List<String>, from: String): List<String> = client(from).use { client ->
        texts.map { html ->
            val source = InlineMarkup.parse(html)
            val lines = source.text.split('\n').map { if (it.isBlank()) it else client.translate(it).await() }
            InlineMarkup.reapply(source, lines.joinToString("\n"))
        }
    }

    private fun client(from: String) = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(language(from))
            .setTargetLanguage(TranslateLanguage.TURKISH)
            .build(),
    )

    private fun language(code: String) = TranslateLanguage.fromLanguageTag(code) ?: TranslateLanguage.ENGLISH
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            task.isCanceled -> continuation.cancel()
            error != null -> continuation.resumeWithException(error)
            else -> continuation.resume(task.result)
        }
    }
}
