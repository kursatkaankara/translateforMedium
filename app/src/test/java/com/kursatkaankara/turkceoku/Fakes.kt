package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.Article
import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import com.kursatkaankara.turkceoku.translate.OfflineTranslator
import com.kursatkaankara.turkceoku.translate.Translator

class FakeTranslator(private val prefix: String = "TR:", var error: Exception? = null) : Translator {
    val calls = mutableListOf<List<String>>()
    override suspend fun translate(texts: List<String>, from: String): List<String> {
        calls += texts
        error?.let { throw it }
        return texts.map { prefix + it }
    }
}

class FakeOffline(var ready: Boolean = false) : OfflineTranslator {
    override suspend fun isReady(from: String) = ready
    override suspend fun download(from: String) { ready = true }
    override suspend fun delete() { ready = false }
    override suspend fun translate(texts: List<String>, from: String) = texts.map { "CİHAZ:$it" }
}

fun paragraph(html: String) = Block(BlockType.PARAGRAPH, html)

fun article(vararg blocks: Block, key: String = "1a2b3c4d5e6f", locked: Boolean = false) = Article(
    key = key,
    url = "https://medium.com/p/$key",
    author = "Ada",
    locked = locked,
    blocks = blocks.toList(),
    translations = blocks.map { null },
)
