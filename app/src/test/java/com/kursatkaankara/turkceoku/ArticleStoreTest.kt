package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.ArticleStore
import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ArticleStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private var time = 0L
    private fun store() = ArticleStore(folder.root, now = { ++time })

    @Test
    fun `kaydedilen makale yeniden acilista bulunur`() = runTest {
        val article = article(Block(BlockType.TITLE, "Hi <b>all</b>"), paragraph("x"))
            .copy(translations = listOf("Herkese <b>merhaba</b>", null))
        store().save(article, alias = "https://link.medium.com/abc")

        val reopened = store()
        assertEquals(article, reopened.find(article.url)?.first)
        assertEquals(article, reopened.find("https://medium.com/@ada/hi-all-1a2b3c4d5e6f?source=x")?.first)
        assertEquals(article, reopened.find("https://link.medium.com/abc")?.first)
        assertNull(reopened.find("https://medium.com/p/ffffffffffff"))
        assertEquals("Herkese merhaba", reopened.articles.value!!.single().title)
    }

    @Test
    fun `iki dilli cumleler saklanir ve eski surumun kayitlari acilir`() = runTest {
        val article = article(paragraph("One. Two.")).with(mapOf(0 to listOf("Bir.", "İki.")), bilingual = true)
        store().save(article)
        assertEquals(article, store().find(article.url)?.first)

        // 1.0.3'ün yazdığı biçim: "sentences" alanı yok.
        folder.root.resolve("1a2b3c4d5e6f.json").writeText(
            """{"key":"1a2b3c4d5e6f","url":"https://medium.com/p/1a2b3c4d5e6f","blocks":[{"type":"p","html":"One. Two."}],"translations":["Bir. İki."]}""",
        )
        val old = store().find(article.url)!!.first
        assertEquals("Bir. İki.", old.translations[0])
        assertEquals(listOf(0), old.pending(bilingual = true))
        assertEquals(emptyList<Int>(), old.pending(bilingual = false))
    }

    @Test
    fun `son acilan uste gelir ve okuma konumu korunur`() = runTest {
        val store = store()
        val first = article(paragraph("a"), paragraph("b"), paragraph("c"), key = "aaaaaaaaaaaa")
        store.save(first)
        store.save(article(paragraph("d"), key = "bbbbbbbbbbbb"))
        store.saveProgress(first.key, 1, 40, 0.5f)
        assertEquals(listOf("bbbbbbbbbbbb", "aaaaaaaaaaaa"), store.articles.value!!.map { it.key })

        store.save(first)
        val top = store.articles.value!!.first()
        assertEquals("aaaaaaaaaaaa", top.key)
        assertEquals(1 to 40, top.scrollIndex to top.scrollOffset)
        assertEquals(0.5f, top.progress)
    }

    @Test
    fun `silinen makale geri gelmez ve bozuk dizin uygulamayi durdurmaz`() = runTest {
        val store = store()
        val article = article(paragraph("a"))
        store.save(article)
        store.delete(article.key)
        assertNull(store().find(article.url))

        folder.root.resolve("index.json").writeText("{bozuk")
        val recovered = store()
        recovered.load()
        assertEquals(0, recovered.articles.value!!.size)
        recovered.save(article)
        assertNotNull(store().find(article.url))
    }
}
