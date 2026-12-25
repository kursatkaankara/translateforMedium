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
    /** Her eleman, tamamlanan bir partidir; [Article.with] ile makaleye işlenir. */
    fun translate(
        article: Article,
        offlineOnly: Boolean,
        bilingual: Boolean = false,
    ): Flow<Map<Int, List<String>>> = channelFlow {
        val permits = Semaphore(if (offlineOnly) 1 else PARALLEL_REQUESTS)
        batches(article, bilingual).forEach { batch ->
            launch {
                permits.withPermit {
                    val units = batch.map { article.blocks[it].units(bilingual) }
                    val texts = translate(units.flatten(), article.lang, offlineOnly).iterator()
                    send(batch.zip(units.map { unit -> unit.map { texts.next() } }).toMap())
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

    internal fun batches(article: Article, bilingual: Boolean = false): List<List<Int>> {
        val batches = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()
        var size = 0
        for (index in article.pending(bilingual)) {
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
