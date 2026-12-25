package com.kursatkaankara.turkceoku.translate

import com.kursatkaankara.turkceoku.data.Article
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Makalenin eksik bloklarını yukarıdan aşağıya, partiler hâlinde çevirir. */
class ArticleTranslator(
    private val online: Translator,
    private val offline: OfflineTranslator,
) {
    /** Her eleman, tamamlanan bir partinin blok sırası → çeviri eşlemesidir. */
    fun translate(article: Article, offlineOnly: Boolean): Flow<Map<Int, String>> = channelFlow {
        val permits = Semaphore(if (offlineOnly) 1 else PARALLEL_REQUESTS)
        batches(article).forEach { batch ->
            launch {
                permits.withPermit {
                    val result = translate(batch.map { article.blocks[it].html }, article.lang, offlineOnly)
                    send(batch.zip(result).toMap())
                }
            }
        }
    }

    suspend fun translate(texts: List<String>, from: String, offlineOnly: Boolean): List<String> {
        if (offlineOnly) return offline.translate(texts, from)
        var attempt = 0
        while (true) {
            try {
                return online.translate(texts, from)
            } catch (e: TranslationException) {
                if (e.retryable && attempt < RETRY_DELAYS.size) {
                    delay(RETRY_DELAYS[attempt++])
                } else {
                    if (offline.isReady(from)) return offline.translate(texts, from)
                    throw e
                }
            }
        }
    }

    internal fun batches(article: Article): List<List<Int>> {
        val batches = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()
        var size = 0
        for (index in article.pending) {
            val length = article.blocks[index].html.length
            // İlk parti küçük tutulur ki okuyucu ekranın üstünü hemen Türkçe görsün.
            val limit = if (batches.isEmpty()) FIRST_BATCH_CHARS else BATCH_CHARS
            if (current.isNotEmpty() && size + length > limit) {
                batches += current
                current = mutableListOf()
                size = 0
            }
            current += index
            size += length
        }
        if (current.isNotEmpty()) batches += current
        return batches
    }

    private companion object {
        const val PARALLEL_REQUESTS = 3
        const val FIRST_BATCH_CHARS = 1_500
        const val BATCH_CHARS = 6_000
        val RETRY_DELAYS = longArrayOf(500, 2_000)
    }
}
