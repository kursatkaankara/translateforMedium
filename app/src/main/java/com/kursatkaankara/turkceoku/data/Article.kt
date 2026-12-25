package com.kursatkaankara.turkceoku.data

import com.kursatkaankara.turkceoku.text.Sentences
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

    /** Tek seferde çevrilen parçalar: normalde bloğun tamamı, iki dilli okumada cümleleri. */
    fun units(bilingual: Boolean): List<String> =
        if (bilingual && type in SPLIT_TYPES) Sentences.split(html) else listOf(html)

    private companion object {
        val TAG = Regex("<[^>]+>|&\\w+;")
        val SPLIT_TYPES = setOf(BlockType.PARAGRAPH, BlockType.QUOTE, BlockType.BULLET, BlockType.NUMBERED)
    }
}

/** Bir metin ve hemen altında gösterilecek çevirisi; henüz çevrilmediyse [target] null'dır. */
@Serializable
data class TextPair(val source: String, val target: String? = null)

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
    /** İki dilli okumada birden çok cümlesi olan bloklar; tek cümlelikler [translations]'ı kullanır. */
    val sentences: Map<Int, List<TextPair>> = emptyMap(),
) {
    /** Seçili okuma biçimi için henüz çevrilmemiş bloklar. */
    fun pending(bilingual: Boolean): List<Int> = blocks.indices.filter { index ->
        blocks[index].needsTranslation && when {
            !bilingual -> translations[index] == null
            index in sentences -> false
            else -> translations[index] == null || blocks[index].units(true).size > 1
        }
    }

    /** İki dilli okumada bloğun cümleleri, çevrilmiş olanlar çevirileriyle birlikte. */
    fun pairs(index: Int): List<TextPair> = sentences[index]
        ?: blocks[index].units(true).let { units ->
            if (units.size == 1) listOf(TextPair(units[0], translations[index])) else units.map { TextPair(it) }
        }

    /** [results]: blok sırası → [Block.units] ile aynı sıradaki çeviriler. */
    fun with(results: Map<Int, List<String>>, bilingual: Boolean): Article {
        val (whole, split) = results.entries.partition { it.value.size == 1 }
        val texts = whole.associate { it.key to it.value[0] }
        return copy(
            translations = translations.mapIndexed { index, old -> texts[index] ?: old },
            sentences = sentences + split.associate { (index, targets) ->
                index to blocks[index].units(bilingual).zip(targets, ::TextPair)
            },
        )
    }

    fun withoutTranslations() = copy(translations = List(blocks.size) { null }, sentences = emptyMap())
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
