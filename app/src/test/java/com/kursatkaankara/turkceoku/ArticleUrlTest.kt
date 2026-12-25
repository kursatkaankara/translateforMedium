package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.extract.ArticleUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleUrlTest {
    @Test
    fun `paylasilan metindeki adresi bulur`() {
        assertEquals(
            "https://medium.com/p/1a2b3c4d5e6f",
            ArticleUrl.find("Great story by Ada (https://medium.com/p/1a2b3c4d5e6f)."),
        )
        assertEquals("https://link.medium.com/AbCdEf", ArticleUrl.find("Başlık\n\nhttps://link.medium.com/AbCdEf"))
        assertEquals("https://medium.com/@ada/x-1a2b3c4d5e6f", ArticleUrl.find("medium.com/@ada/x-1a2b3c4d5e6f"))
        assertNull(ArticleUrl.find("Yalnızca bir cümle. Adres yok."))
        assertNull(ArticleUrl.find("ada@medium.com"))
    }

    @Test
    fun `ayni yazinin farkli adresleri ayni anahtari verir`() {
        val key = "1a2b3c4d5e6f"
        listOf(
            "https://medium.com/@ada/some-title-1a2b3c4d5e6f?source=share&sk=abc",
            "https://medium.com/p/1a2b3c4d5e6f",
            "https://ada.medium.com/some-title-1a2b3c4d5e6f#section",
            "https://levelup.gitconnected.com/some-title-1a2b3c4d5e6f/",
        ).forEach { assertEquals(it, key, ArticleUrl.key(it)) }
    }

    @Test
    fun `medium disindaki adreslerde takip parametreleri onemsizdir`() {
        val plain = ArticleUrl.key("https://blog.example.com/post?id=4")
        assertEquals(plain, ArticleUrl.key("https://blog.example.com/post/?utm_source=x&id=4"))
        assertNotEquals(plain, ArticleUrl.key("https://blog.example.com/post?id=5"))
    }

    @Test
    fun `makale baglantisini digerlerinden ayirir`() {
        assertTrue(ArticleUrl.isMediumArticle("https://medium.com/@ada/x-1a2b3c4d5e6f"))
        assertTrue(ArticleUrl.isMediumArticle("https://link.medium.com/AbCdEf"))
        assertFalse(ArticleUrl.isMediumArticle("https://medium.com/@ada"))
        assertFalse(ArticleUrl.isMediumArticle("https://notmedium.com/x-1a2b3c4d5e6f"))
    }
}
