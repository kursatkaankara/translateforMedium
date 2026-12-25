package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import com.kursatkaankara.turkceoku.data.TextPair
import com.kursatkaankara.turkceoku.translate.ArticleTranslator
import com.kursatkaankara.turkceoku.translate.GoogleTranslator
import com.kursatkaankara.turkceoku.translate.TranslationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TranslationTest {
    private val server = MockWebServer()

    @Before fun start() = server.start()
    @After fun stop() = server.close()

    private fun google() = GoogleTranslator(OkHttpClient(), server.url("/translate_a/t"))

    @Test
    fun `istek html olarak gider ve yanit sirasiyla okunur`() = runTest {
        server.enqueue(MockResponse(body = """["<b>Bir</b>","İki \u0026amp; üç"]"""))
        assertEquals(listOf("<b>Bir</b>", "İki &amp; üç"), google().translate(listOf("<b>One</b>", "Use <code>x</code>"), "en"))

        val request = server.takeRequest()
        assertEquals("en", request.url.queryParameter("sl"))
        assertEquals("tr", request.url.queryParameter("tl"))
        assertEquals("html", request.url.queryParameter("format"))
        assertTrue(request.body!!.utf8().contains("translate%3D%22no%22"))
    }

    @Test
    fun `dil algilamali yanit da okunur`() = runTest {
        server.enqueue(MockResponse(body = """[["Selam","en"],["Günaydın","de"]]"""))
        assertEquals(listOf("Selam", "Günaydın"), google().translate(listOf("Hi", "Guten Morgen"), "auto"))
    }

    @Test
    fun `etiketten sonra noktalamadan onceki bosluk silinir`() = runTest {
        server.enqueue(MockResponse(body = """["<b>yaşadı</b> : kimse <i>bilmiyor</i> (<code>x</code> ) ve <a id=\"0\">o</a> da"]"""))
        assertEquals(
            listOf("<b>yaşadı</b>: kimse <i>bilmiyor</i> (<code>x</code>) ve <a id=\"0\">o</a> da"),
            google().translate(listOf("x"), "en"),
        )
    }

    @Test
    fun `eksik ya da bozuk yanit hata verir`() = runTest {
        for (body in listOf("""["tek"]""", "<html>", "{}")) {
            server.enqueue(MockResponse(body = body))
            val error = runCatching { google().translate(listOf("a", "b"), "en") }.exceptionOrNull()
            assertFalse(body, (error as TranslationException).retryable)
        }
    }

    @Test
    fun `yogunluk hatasinda yeniden dener`() = runTest {
        server.enqueue(MockResponse(code = 429))
        server.enqueue(MockResponse(code = 503))
        server.enqueue(MockResponse(body = """["tamam"]"""))
        assertEquals(listOf("tamam"), ArticleTranslator(google(), FakeOffline()).translate(listOf("ok"), "en", false))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `servis calismazsa indirilmis modele gecer`() = runTest {
        val online = FakeTranslator(error = TranslationException("yok", retryable = true))
        assertEquals(listOf("CİHAZ:a"), ArticleTranslator(online, FakeOffline(ready = true)).translate(listOf("a"), "en", false))
        assertEquals(3, online.calls.size)

        val failure = runCatching { ArticleTranslator(online, FakeOffline()).translate(listOf("a"), "en", false) }
        assertTrue(failure.exceptionOrNull() is TranslationException)
    }

    @Test
    fun `yalnizca telefonda secenegi aga hic cikmaz`() = runTest {
        val online = FakeTranslator()
        ArticleTranslator(online, FakeOffline(ready = true)).translate(listOf("a"), "en", offlineOnly = true)
        assertTrue(online.calls.isEmpty())
    }

    @Test
    fun `kod ve bos bloklar cevrilmez, partiler butun bloklari kapsar`() = runTest {
        val blocks = List(40) { paragraph("Sentence $it. ".repeat(30)) } +
            Block(BlockType.CODE, "val x = 1") + Block(BlockType.IMAGE, src = "https://x/y.png") + paragraph("***")
        val article = article(*blocks.toTypedArray())
        val translator = ArticleTranslator(FakeTranslator(), FakeOffline())

        val batches = translator.batches(article)
        assertEquals((0 until 40).toList(), batches.flatten())
        assertTrue(batches.first().size < batches[1].size)

        val merged = translator.translate(article, offlineOnly = false).toList().fold(emptyMap<Int, List<String>>()) { a, b -> a + b }
        assertEquals((0 until 40).toSet(), merged.keys)
        assertTrue(merged.all { (index, text) -> text == listOf("TR:" + blocks[index].html) })
    }

    @Test
    fun `iki dilli ceviride her cumle kendi cevirisiyle eslesir`() = runTest {
        val article = article(
            Block(BlockType.TITLE, "Stop. Think."),
            paragraph("One. <b>Two</b> is here. Three."),
            Block(BlockType.CODE, "a. B"),
            Block(BlockType.BULLET, "Single"),
        )
        assertEquals(listOf(0, 1, 3), article.pending(bilingual = true))

        val done = ArticleTranslator(FakeTranslator(), FakeOffline()).translate(article, offlineOnly = false, bilingual = true)
            .toList().fold(article) { current, batch -> current.with(batch, bilingual = true) }
        assertEquals(emptyList<Int>(), done.pending(bilingual = true))
        assertEquals(
            listOf(TextPair("One.", "TR:One."), TextPair("<b>Two</b> is here.", "TR:<b>Two</b> is here."), TextPair("Three.", "TR:Three.")),
            done.pairs(1),
        )
        // Başlık bölünmez; tek parçalık bloklar iki okuma biçiminde de aynı çeviriyi kullanır.
        assertEquals(listOf(TextPair("Stop. Think.", "TR:Stop. Think.")), done.pairs(0))
        assertEquals(listOf(TextPair("a. B")), done.pairs(2))
        assertEquals(listOf(1), done.pending(bilingual = false))
        assertEquals("TR:Single", done.translations[3])
    }
}
