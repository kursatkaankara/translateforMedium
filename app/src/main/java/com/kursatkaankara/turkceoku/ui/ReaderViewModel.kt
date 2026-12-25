package com.kursatkaankara.turkceoku.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kursatkaankara.turkceoku.data.Article
import com.kursatkaankara.turkceoku.data.ArticleStore
import com.kursatkaankara.turkceoku.data.Extraction
import com.kursatkaankara.turkceoku.data.Settings
import com.kursatkaankara.turkceoku.extract.ArticleUrl
import com.kursatkaankara.turkceoku.translate.ArticleTranslator
import com.kursatkaankara.turkceoku.translate.OfflineTranslator
import com.kursatkaankara.turkceoku.translate.TARGET_LANGUAGE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

enum class BrowserReason { CHALLENGE, NOT_FOUND, LOGIN }

enum class ReaderError { NO_PAGE, TRANSLATION, NEEDS_MODEL, MODEL_DOWNLOAD }

sealed interface ReaderPhase {
    /** Sayfa arkada yükleniyor, üstünde bekleme ekranı var. */
    data object Loading : ReaderPhase

    /** Sayfa kullanıcıya gösteriliyor: giriş, insan doğrulaması ya da tanınmayan sayfa. */
    data class Browser(val reason: BrowserReason) : ReaderPhase
    data object Reading : ReaderPhase
    data object Failed : ReaderPhase
}

data class ReaderState(
    /** Kayıtlı makaleye bakılırken null. */
    val phase: ReaderPhase? = null,
    val article: Article? = null,
    val showOriginal: Boolean = false,
    val translating: Boolean = false,
    val downloadingModel: Boolean = false,
    val error: ReaderError? = null,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
) {
    val alreadyTurkish get() = article?.lang == TARGET_LANGUAGE
}

class ReaderViewModel(
    val url: String,
    private val store: ArticleStore,
    private val translator: ArticleTranslator,
    private val offline: OfflineTranslator,
    private val settings: StateFlow<Settings>,
    /** Ekran kapandıktan sonra da bitmesi gereken yazmalar için. */
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val _state = MutableStateFlow(ReaderState())
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private var translation: Job? = null
    private var polls = 0
    private var challengePolls = 0
    private var lockedPolls = 0
    private var lastSize = -1

    init {
        viewModelScope.launch {
            val cached = store.find(url)
            if (cached == null) {
                load()
            } else {
                val (article, summary) = cached
                _state.update {
                    it.copy(article = article, scrollIndex = summary.scrollIndex, scrollOffset = summary.scrollOffset)
                }
                // Önizleme olarak kaydedilmiş makalenin tamamı, giriş yapıldıysa artık gelebilir.
                if (article.locked) load() else read(article)
            }
        }
        viewModelScope.launch {
            // Okuma biçimi makale açıkken değişirse eksik kalan çeviriler hemen tamamlanır.
            settings.map { it.bilingual }.distinctUntilChanged().drop(1).collect {
                if (_state.value.phase == ReaderPhase.Reading) translate()
            }
        }
    }

    fun load() {
        translation?.cancel()
        polls = 0
        challengePolls = 0
        lockedPolls = 0
        lastSize = -1
        _state.update { it.copy(phase = ReaderPhase.Loading, error = null) }
    }

    fun login() = _state.update { it.copy(phase = ReaderPhase.Browser(BrowserReason.LOGIN)) }

    /** Tarayıcı kapatıldı; ekranda kalan makaleye dönülür. */
    fun onBrowserClosed() {
        if (_state.value.article != null) _state.update { it.copy(phase = ReaderPhase.Reading) }
    }

    /** Sayfa açılamadı; elde kayıtlı bir önizleme varsa onu göster. */
    fun onPageError() {
        if (_state.value.phase != ReaderPhase.Loading) return
        val saved = _state.value.article
        if (saved != null) read(saved)
        else _state.update { it.copy(phase = ReaderPhase.Failed, error = ReaderError.NO_PAGE) }
    }

    /**
     * `extractor.js`'in sonucu; sayfa açık olduğu sürece düzenli aralıklarla gelir.
     * [raw], WebView'in verdiği biçimdedir: içinde JSON olan bir JSON metni.
     */
    fun onExtraction(raw: String?, forced: Boolean = false) {
        val phase = _state.value.phase
        if (phase != ReaderPhase.Loading && phase !is ReaderPhase.Browser) return
        val page = runCatching {
            json.decodeFromString<Extraction>(json.decodeFromString<String>(raw.orEmpty()))
        }.getOrNull()

        if (phase is ReaderPhase.Browser) {
            // Kullanıcı gezinirken yalnızca kesin olarak istenen makale kendiliğinden açılır.
            val isTarget = page != null && page.isOk && !page.locked && page.source == "apollo" &&
                page.id != null && page.url.contains(page.id)
            if (page != null && page.isOk && (forced || isTarget)) accept(page)
            return
        }

        polls++
        if (page != null && page.isOk) {
            val size = page.blocks.sumOf { it.html.length }
            val stable = size == lastSize
            lastSize = size
            when {
                page.locked -> if (++lockedPolls >= LOCKED_POLLS) accept(page)
                page.source == "apollo" || stable -> accept(page)
            }
            return
        }
        if (page?.isChallenge == true && ++challengePolls >= CHALLENGE_POLLS) {
            _state.update { it.copy(phase = ReaderPhase.Browser(BrowserReason.CHALLENGE)) }
        } else if (polls >= MAX_POLLS) {
            _state.update { it.copy(phase = ReaderPhase.Browser(BrowserReason.NOT_FOUND)) }
        }
    }

    private fun accept(page: Extraction) {
        // Sayfa içeriği güvenilmez; yalnızca web adresleri kabul edilir.
        val blocks = page.blocks.filter { it.src == null || it.src.isWebUrl() }
        val article = Article(
            key = page.id?.takeIf { it.matches(SAFE_ID) } ?: ArticleUrl.key(page.url),
            url = page.url.takeIf { it.isWebUrl() } ?: url,
            author = page.author,
            lang = page.lang?.takeIf { it.matches(LANGUAGE) && it != "un" } ?: "auto",
            minutes = page.minutes,
            locked = page.locked,
            blocks = blocks,
            translations = List(blocks.size) { null },
        )
        _state.update { it.copy(phase = ReaderPhase.Reading, article = article, error = null) }
        viewModelScope.launch {
            // Aynı makale başka bir bağlantıyla daha önce çevrildiyse çevirisi yeniden kullanılır.
            val saved = store.find(article.url)?.first?.takeIf { it.blocks == article.blocks }
            val merged = if (saved == null) article
            else article.copy(translations = saved.translations, sentences = saved.sentences)
            store.save(merged, alias = url)
            read(merged)
        }
    }

    private fun read(article: Article) {
        _state.update { it.copy(phase = ReaderPhase.Reading, article = article, error = null) }
        translate()
    }

    fun translate() {
        val article = _state.value.article ?: return
        translation?.cancel()
        val (bilingual, offlineOnly) = settings.value.let { it.bilingual to it.offlineOnly }
        translation = viewModelScope.launch {
            store.save(article)
            if (article.lang == TARGET_LANGUAGE || article.pending(bilingual).isEmpty()) {
                _state.update { it.copy(error = null) }
                return@launch
            }
            if (offlineOnly && !offline.isReady(article.lang)) {
                _state.update { it.copy(error = ReaderError.NEEDS_MODEL) }
                return@launch
            }
            _state.update { it.copy(translating = true, error = null) }
            try {
                translator.translate(article, offlineOnly, bilingual).collect { batch ->
                    val current = _state.value.article ?: return@collect
                    val updated = current.with(batch, bilingual)
                    _state.update { it.copy(article = updated) }
                    store.save(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(error = ReaderError.TRANSLATION) }
            } finally {
                _state.update { it.copy(translating = false) }
            }
        }
    }

    fun retranslate() {
        _state.update { it.copy(article = it.article?.withoutTranslations()) }
        translate()
    }

    fun downloadModel() {
        val lang = _state.value.article?.lang ?: return
        if (_state.value.downloadingModel) return
        viewModelScope.launch {
            _state.update { it.copy(downloadingModel = true, error = null) }
            val done = runCatching { offline.download(lang) }
            _state.update { it.copy(downloadingModel = false) }
            if (done.isSuccess) translate() else _state.update { it.copy(error = ReaderError.MODEL_DOWNLOAD) }
        }
    }

    fun toggleOriginal(show: Boolean) = _state.update { it.copy(showOriginal = show) }

    fun saveScroll(index: Int, offset: Int, atEnd: Boolean) {
        val article = _state.value.article ?: return
        val progress = if (atEnd) 1f else index.toFloat() / article.blocks.size
        _state.update { it.copy(scrollIndex = index, scrollOffset = offset) }
        appScope.launch { store.saveProgress(article.key, index, offset, progress) }
    }

    companion object {
        /** WebView'deki sayfaya iki bakış arasındaki süre. */
        const val POLL_INTERVAL_MS = 600L
        internal const val LOCKED_POLLS = 8
        internal const val CHALLENGE_POLLS = 6
        internal const val MAX_POLLS = 45
        private val SAFE_ID = Regex("[0-9a-f]{8,16}")
        private val LANGUAGE = Regex("[a-z]{2,3}")

        private fun String.isWebUrl() = startsWith("https://") || startsWith("http://")
    }
}
