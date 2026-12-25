package com.kursatkaankara.turkceoku.text

/** Bir paragrafı, satır içi biçimini koruyarak cümlelerine ayırır. */
object Sentences {
    private val END = Regex("""[.!?…]+["'”’»)\]]*(?=[\s\u00A0])|\n""")
    private val WORD_BEFORE = Regex("""[\p{L}\p{N}.]+$""")

    /** Ardından gelen noktanın cümle bitirmediği kısaltmalar. */
    private val ABBREVIATIONS = setOf(
        "mr", "mrs", "ms", "dr", "prof", "st", "gen", "sen", "rep", "gov", "capt", "lt", "col", "sgt", "rev", "hon",
        "vs", "e.g", "i.e", "eg", "ie", "cf", "viz", "al", "approx",
    )

    /** Yalnızca ardından sayı gelirse kısaltmadır: "Fig. 3", ama "Should you? No. Never." */
    private val BEFORE_NUMBER = setOf("no", "nos", "fig", "figs", "eq", "sec", "ch", "vol", "p", "pp")

    /** "J. K. Rowling", "U.S. Army" */
    private val INITIALS = Regex("""(?:\p{Lu}\.)*\p{Lu}""")

    /** Tek cümlelik metin olduğu gibi döner; sonuç hiçbir zaman boş değildir. */
    fun split(html: String): List<String> {
        val source = InlineMarkup.parse(html)
        val ranges = ranges(source)
        return if (ranges.size <= 1) listOf(html) else ranges.map { InlineMarkup.render(source.slice(it)) }
    }

    private fun ranges(source: InlineText): List<IntRange> {
        val text = source.text
        val code = source.spans.filter { it.kind == SpanKind.CODE }
        val result = mutableListOf<IntRange>()
        var start = 0

        fun close(end: Int) {
            val from = (start until end).firstOrNull { !text[it].isWhitespace() } ?: return
            val to = (end - 1 downTo from).first { !text[it].isWhitespace() }
            result += from..to
            start = end
        }

        for (match in END.findAll(text)) {
            val end = match.range.last + 1
            if (code.any { match.range.first >= it.start && end < it.end }) continue
            if (match.value == "\n" || endsSentence(text, start, match)) close(end)
        }
        close(text.length)
        return result
    }

    private fun endsSentence(text: String, start: Int, match: MatchResult): Boolean {
        val next = text.substring(match.range.last + 1).trimStart()
        if (next.isEmpty()) return false
        // "Yahoo! is" bitmez; "iPhone" gibi küçük harfle başlayan adlar yeni cümle sayılır.
        if (next[0].isLowerCase() && next.getOrNull(1)?.isUpperCase() != true) return false
        if (match.value != ".") return true

        val before = text.substring(start, match.range.first)
        val word = WORD_BEFORE.find(before)?.value?.trim('.') ?: return true
        return when {
            word.lowercase() in ABBREVIATIONS -> false
            word.lowercase() in BEFORE_NUMBER -> !next[0].isDigit()
            word != "I" && INITIALS.matches(word) -> false
            // Satır başındaki "1." bir sıra numarasıdır.
            word.all(Char::isDigit) -> before.trim() != word
            else -> true
        }
    }

    private fun InlineText.slice(range: IntRange) = InlineText(
        text.substring(range),
        spans.mapNotNull { span ->
            val from = maxOf(span.start, range.first)
            val to = minOf(span.end, range.last + 1)
            if (from >= to) null else span.copy(start = from - range.first, end = to - range.first)
        },
    )
}
