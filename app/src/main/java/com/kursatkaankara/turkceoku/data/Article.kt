package com.kursatkaankara.turkceoku.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class BlockType {
    @SerialName("title") TITLE,
    @SerialName("h2") HEADING,
    @SerialName("h3") SUBHEADING,
    @SerialName("p") PARAGRAPH,
    @SerialName("quote") QUOTE,
    @SerialName("ul") BULLET,
    @SerialName("ol") NUMBERED,
    @SerialName("code") CODE,
    @SerialName("image") IMAGE,
    @SerialName("embed") EMBED,
}

/** Makalenin tek bir parçası. [html] yalnızca `extractor.js` içinde tanımlı satır içi etiketleri taşır. */
@Serializable
data class Block(
    val type: BlockType,
    val html: String = "",
    val links: List<String> = emptyList(),
    val src: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val ordinal: Int = 0,
) {
    val needsTranslation: Boolean
        get() = type != BlockType.CODE && html.replace(TAG, "").any(Char::isLetter)

    private companion object {
        val TAG = Regex("<[^>]+>|&\\w+;")
    }
}

/** `extractor.js` çıktısı. */
@Serializable
data class Extraction(
    val status: String,
    val source: String = "",
    val id: String? = null,
    val url: String = "",
    val author: String? = null,
    val lang: String? = null,
    val minutes: Int = 0,
    val locked: Boolean = false,
    val blocks: List<Block> = emptyList(),
) {
    val isOk get() = status == "ok" && blocks.isNotEmpty()
    val isChallenge get() = status == "challenge"
}

/** Diskte saklanan makale; [translations] bloklarla aynı sıradadır, henüz çevrilmeyenler null'dır. */
@Serializable
data class Article(
    val key: String,
    val url: String,
    val author: String? = null,
    val lang: String = "en",
    val minutes: Int = 0,
    val locked: Boolean = false,
    val blocks: List<Block>,
    val translations: List<String?>,
) {
    val pending: List<Int>
        get() = blocks.indices.filter { translations[it] == null && blocks[it].needsTranslation }
}

/** Ana ekrandaki liste için makalenin özeti. */
@Serializable
data class ArticleSummary(
    val key: String,
    val url: String,
    /** Aynı makaleye götüren diğer adresler (ör. link.medium.com kısa bağlantıları). */
    val aliases: List<String> = emptyList(),
    val title: String,
    val author: String? = null,
    val minutes: Int = 0,
    val image: String? = null,
    val openedAt: Long = 0,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    /** Okunan bölüm, 0 ile 1 arasında. */
    val progress: Float = 0f,
)
