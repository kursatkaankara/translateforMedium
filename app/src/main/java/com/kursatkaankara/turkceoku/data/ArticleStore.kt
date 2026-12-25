package com.kursatkaankara.turkceoku.data

import com.kursatkaankara.turkceoku.extract.ArticleUrl
import com.kursatkaankara.turkceoku.text.InlineMarkup
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Çevrilen makaleleri dosya olarak saklar: liste için tek bir dizin dosyası, her makale için ayrı bir dosya. */
class ArticleStore(
    private val dir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val index = File(dir, "index.json")
    private val _articles = MutableStateFlow<List<ArticleSummary>?>(null)

    /** En son açılan en üstte. Dizin henüz okunmadıysa null. */
    val articles: StateFlow<List<ArticleSummary>?> = _articles.asStateFlow()

    suspend fun load() = withContext(io) { lock.withLock { summaries() } }

    suspend fun find(url: String): Pair<Article, ArticleSummary>? = withContext(io) {
        lock.withLock {
            val key = ArticleUrl.key(url)
            val summary = summaries().firstOrNull { it.key == key || url in it.aliases } ?: return@withLock null
            val article = runCatching { json.decodeFromString<Article>(file(summary.key).readText()) }.getOrNull()
                ?: return@withLock null
            article to summary
        }
    }

    /** Makaleyi yazar ve listenin başına taşır; varsa okuma konumunu korur. */
    suspend fun save(article: Article, alias: String? = null) = withContext(io) {
        lock.withLock {
            write(file(article.key), json.encodeToString(article))
            val old = summaries().firstOrNull { it.key == article.key }
            val title = article.blocks.indexOfFirst { it.type == BlockType.TITLE }
            val summary = ArticleSummary(
                key = article.key,
                url = article.url,
                aliases = (old?.aliases.orEmpty() + listOfNotNull(alias)).distinct(),
                title = if (title < 0) article.url
                else InlineMarkup.parse(article.translations[title] ?: article.blocks[title].html).text,
                author = article.author,
                minutes = article.minutes,
                image = article.blocks.firstOrNull { it.type == BlockType.IMAGE }?.src,
                openedAt = now(),
                scrollIndex = old?.scrollIndex ?: 0,
                scrollOffset = old?.scrollOffset ?: 0,
                progress = old?.progress ?: 0f,
            )
            update(listOf(summary) + summaries().filter { it.key != article.key })
        }
    }

    suspend fun saveProgress(key: String, scrollIndex: Int, scrollOffset: Int, progress: Float) = withContext(io) {
        lock.withLock {
            update(
                summaries().map {
                    if (it.key != key) it
                    else it.copy(scrollIndex = scrollIndex, scrollOffset = scrollOffset, progress = progress)
                },
            )
        }
    }

    suspend fun delete(key: String) = withContext(io) {
        lock.withLock {
            update(summaries().filter { it.key != key })
            file(key).delete()
        }
    }

    private fun file(key: String) = File(dir, "$key.json")

    private fun summaries(): List<ArticleSummary> = _articles.value
        ?: runCatching { json.decodeFromString<List<ArticleSummary>>(index.readText()) }.getOrDefault(emptyList())
            .also { _articles.value = it }

    private fun update(list: List<ArticleSummary>) {
        val sorted = list.sortedByDescending { it.openedAt }
        write(index, json.encodeToString(sorted))
        _articles.value = sorted
    }

    /** Yarıda kesilen bir yazma eski dosyayı bozmasın diye önce geçici dosyaya yazar. */
    private fun write(target: File, content: String) {
        dir.mkdirs()
        val temp = File(dir, "${target.name}.tmp")
        temp.writeText(content)
        check(temp.renameTo(target)) { "${target.name} yazılamadı" }
    }
}
