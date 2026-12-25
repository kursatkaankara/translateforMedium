package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.Article
import com.kursatkaankara.turkceoku.data.ArticleStore
import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import com.kursatkaankara.turkceoku.data.Extraction
import com.kursatkaankara.turkceoku.data.Settings
import com.kursatkaankara.turkceoku.data.TextPair
import com.kursatkaankara.turkceoku.translate.ArticleTranslator
import com.kursatkaankara.turkceoku.translate.TranslationException
import com.kursatkaankara.turkceoku.ui.BrowserReason
import com.kursatkaankara.turkceoku.ui.ReaderError
import com.kursatkaankara.turkceoku.ui.ReaderPhase
import com.kursatkaankara.turkceoku.ui.ReaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
    @get:Rule val folder = TemporaryFolder()
    private val dispatcher = UnconfinedTestDispatcher()
    private val online = FakeTranslator()
    private val offline = FakeOffline()
    private val settings = MutableStateFlow(Settings())
    private val store by lazy { ArticleStore(folder.root, dispatcher) }
    private val url = "https://medium.com/@ada/hello-1a2b3c4d5e6f"

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun model() = ReaderViewModel(
        url, store, ArticleTranslator(online, offline), offline, settings, TestScope(dispatcher),
    )

    private fun page(
        locked: Boolean = false,
        source: String = "apollo",
        id: String? = "1a2b3c4d5e6f",
        text: String = "Body",
        lang: String? = "en",
    ) = raw(
        Extraction(
            "ok", source, id, url, "Ada", lang, 3, locked,
            listOf(Block(BlockType.TITLE, "Hello"), paragraph(text), Block(BlockType.CODE, "x")),
        ),
    )

    /** WebView, JavaScript'in döndürdüğü metni bir kez daha JSON'a çevirerek verir. */
    private fun raw(extraction: Extraction) = Json.encodeToString(Json.encodeToString(extraction))

    private val article: ReaderViewModel.() -> Article get() = { state.value.article!! }

    @Test
    fun `makale okununca cevrilir ve kaydedilir`() = runTest(dispatcher) {
        val model = model()
        assertEquals(ReaderPhase.Loading, model.state.value.phase)
        model.onExtraction("null")
        model.onExtraction(page())
        assertEquals(ReaderPhase.Reading, model.state.value.phase)
        assertEquals(listOf("TR:Hello", "TR:Body", null), model.article().translations)
        assertFalse(model.state.value.translating)
        assertEquals("TR:Hello", store.articles.value!!.single().title)

        // İkinci açılış ne sayfayı ne de çeviri servisini kullanır.
        val calls = online.calls.size
        assertEquals(ReaderPhase.Reading, model().state.value.phase)
        assertEquals(calls, online.calls.size)
    }

    @Test
    fun `dom kaynagi ancak metin duraldiginda kabul edilir`() = runTest(dispatcher) {
        val model = model()
        model.onExtraction(page(source = "dom", text = "Bo"))
        model.onExtraction(page(source = "dom", text = "Body"))
        assertEquals(ReaderPhase.Loading, model.state.value.phase)
        model.onExtraction(page(source = "dom", text = "Body"))
        assertEquals("Body", model.article().blocks[1].html)
    }

    @Test
    fun `onizleme bir sure bekledikten sonra kabul edilir`() = runTest(dispatcher) {
        val model = model()
        repeat(ReaderViewModel.LOCKED_POLLS - 1) { model.onExtraction(page(locked = true)) }
        assertEquals(ReaderPhase.Loading, model.state.value.phase)
        model.onExtraction(page(locked = true))
        assertTrue(model.article().locked)

        // Yeniden açılınca tamamı aranır; internet yoksa kayıtlı önizleme gösterilir.
        val again = model()
        assertEquals(ReaderPhase.Loading, again.state.value.phase)
        again.onPageError()
        assertEquals(ReaderPhase.Reading, again.state.value.phase)

        val full = model()
        full.onExtraction(page(text = "Full body"))
        assertFalse(full.article().locked)
        assertEquals("TR:Full body", full.article().translations[1])
    }

    @Test
    fun `dogrulama ekrani ve taninmayan sayfa kullaniciya gosterilir`() = runTest(dispatcher) {
        val challenge = model()
        repeat(ReaderViewModel.CHALLENGE_POLLS) { challenge.onExtraction(raw(Extraction("challenge"))) }
        assertEquals(ReaderPhase.Browser(BrowserReason.CHALLENGE), challenge.state.value.phase)
        // Başka bir sayfa kendiliğinden açılmaz, istenen makale açılır.
        challenge.onExtraction(page(source = "dom", id = null))
        assertTrue(challenge.state.value.phase is ReaderPhase.Browser)
        challenge.onExtraction(page())
        assertEquals(ReaderPhase.Reading, challenge.state.value.phase)

        store.delete("1a2b3c4d5e6f")
        val empty = model()
        repeat(ReaderViewModel.MAX_POLLS) { empty.onExtraction(raw(Extraction("empty"))) }
        assertEquals(ReaderPhase.Browser(BrowserReason.NOT_FOUND), empty.state.value.phase)
        empty.onExtraction(page(source = "dom", id = null), forced = true)
        assertEquals(ReaderPhase.Reading, empty.state.value.phase)
    }

    @Test
    fun `ceviri hatasi sonrasi kaldigi yerden devam eder`() = runTest(dispatcher) {
        online.error = TranslationException("yok", retryable = false)
        val model = model()
        model.onExtraction(page())
        assertEquals(ReaderError.TRANSLATION, model.state.value.error)
        assertEquals("Hello", store.articles.value!!.single().title)

        online.error = null
        model.translate()
        assertEquals(null, model.state.value.error)
        assertEquals("TR:Body", model.article().translations[1])
    }

    @Test
    fun `cevrimdisi secenek once modeli ister`() = runTest(dispatcher) {
        settings.value = Settings(offlineOnly = true)
        val model = model()
        model.onExtraction(page())
        assertEquals(ReaderError.NEEDS_MODEL, model.state.value.error)
        model.downloadModel()
        assertEquals("CİHAZ:Body", model.article().translations[1])
        assertTrue(online.calls.isEmpty())
    }

    @Test
    fun `okuma bicimi makale acikken degisince eksikler cevrilir`() = runTest(dispatcher) {
        val model = model()
        model.onExtraction(page(text = "One. Two."))
        assertEquals("TR:One. Two.", model.article().translations[1])

        settings.value = Settings(bilingual = true)
        assertEquals(listOf(TextPair("One.", "TR:One."), TextPair("Two.", "TR:Two.")), model.article().pairs(1))
        assertEquals("TR:One. Two.", model.article().translations[1])

        // Kapatıp açmak ya da rengi değiştirmek yeniden çeviri başlatmaz.
        val calls = online.calls.size
        settings.value = Settings(bilingual = false)
        settings.value = Settings(bilingual = true, textScale = 1.2f)
        assertEquals(calls, online.calls.size)

        model.retranslate()
        assertEquals(calls + 1, online.calls.size)
        assertEquals("TR:Two.", model.article().pairs(1)[1].target)
    }

    @Test
    fun `turkce makale cevrilmez ve guvensiz adresler atilir`() = runTest(dispatcher) {
        val model = model()
        model.onExtraction(
            raw(
                Extraction(
                    "ok", "apollo", "../../etc", url, lang = "tr",
                    blocks = listOf(paragraph("Merhaba"), Block(BlockType.IMAGE, src = "file:///data/x")),
                ),
            ),
        )
        assertTrue(model.state.value.alreadyTurkish)
        assertTrue(online.calls.isEmpty())
        assertEquals("1a2b3c4d5e6f", model.article().key)
        assertEquals(1, model.article().blocks.size)
    }
}
