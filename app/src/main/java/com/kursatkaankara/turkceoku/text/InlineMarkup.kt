package com.kursatkaankara.turkceoku.text

enum class SpanKind(val tag: String) { BOLD("b"), ITALIC("i"), CODE("code"), LINK("a") }

data class InlineSpan(val kind: SpanKind, val start: Int, val end: Int, val link: Int = -1)

data class InlineText(val text: String, val spans: List<InlineSpan>)

/** `extractor.js`'in ürettiği (ve çeviri servisinin geri verdiği) küçük HTML alt kümesini okur ve yazar. */
object InlineMarkup {
    private val TAG = Regex("""<\s*(/?)\s*([a-zA-Z][a-zA-Z0-9]*)([^<>]*)>""")
    private val ID = Regex("""\bid\s*=\s*["']?\s*(\d+)""")
    private val ENTITY = Regex("""&(#\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});""")
    private val NAMED = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to "\u00A0")

    /** Çeviriden bozuk ya da yarım etiket gelse bile metni kaybetmez. */
    fun parse(html: String): InlineText {
        val out = StringBuilder()
        val spans = mutableListOf<InlineSpan>()
        val open = mutableListOf<InlineSpan>()

        fun close(at: Int) {
            val span = open.removeAt(at)
            if (out.length > span.start) spans += span.copy(end = out.length)
        }

        var position = 0
        for (match in TAG.findAll(html)) {
            out.append(decode(html.substring(position, match.range.first)))
            position = match.range.last + 1
            val (slash, name, attributes) = match.destructured
            if (name.equals("br", ignoreCase = true)) {
                out.append('\n')
                continue
            }
            val kind = SpanKind.entries.firstOrNull { it.tag.equals(name, ignoreCase = true) } ?: continue
            if (slash.isEmpty()) {
                val link = if (kind == SpanKind.LINK) ID.find(attributes)?.groupValues?.get(1)?.toIntOrNull() ?: -1 else -1
                open += InlineSpan(kind, out.length, out.length, link)
            } else {
                open.indexOfLast { it.kind == kind }.takeIf { it >= 0 }?.let(::close)
            }
        }
        out.append(decode(html.substring(position)))
        while (open.isNotEmpty()) close(open.lastIndex)
        return InlineText(out.toString(), spans.sortedWith(compareBy({ it.start }, { -it.end })))
    }

    fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>")

    /**
     * Yalnızca düz metin çevirebilen motorlar için: kaynaktaki biçimi, çeviride aynen geçen parçalara
     * (kod adları, özel adlar) ve paragrafın tamamını kaplayan biçimlere geri uygular.
     */
    fun reapply(source: InlineText, translated: String): String {
        val whole = source.spans.filter { it.start == 0 && it.end == source.text.length }
        val found = mutableListOf<InlineSpan>()
        for (span in source.spans - whole.toSet()) {
            val needle = source.text.substring(span.start, span.end)
            if (needle.length < 2) continue
            val at = translated.indexOf(needle)
            if (at < 0 || found.any { at < it.end && it.start < at + needle.length }) continue
            found += span.copy(start = at, end = at + needle.length)
        }
        return render(InlineText(translated, whole.map { it.copy(end = translated.length) } + found))
    }

    /** [parse]'ın tersi. Kesişen biçimlerde de iç içeliği bozulmamış etiketler üretir. */
    fun render(source: InlineText): String {
        val out = StringBuilder()
        val stack = mutableListOf<InlineSpan>()
        val spans = source.spans.filter { it.start < it.end }.sortedWith(compareBy({ it.start }, { -it.end }))
        val cuts = (spans.flatMap { listOf(it.start, it.end) } + 0 + source.text.length).distinct().sorted()
        cuts.forEachIndexed { index, at ->
            // Biten etiketi kapatmak için üstündekiler de kapanıp yeniden açılır.
            val first = stack.indexOfFirst { it.end == at }
            if (first >= 0) {
                val popped = stack.drop(first)
                popped.asReversed().forEach { out.append("</${it.kind.tag}>") }
                stack.subList(first, stack.size).clear()
                popped.filter { it.end > at }.forEach { stack += it; out.append(it.openTag()) }
            }
            spans.filter { it.start == at }.forEach { stack += it; out.append(it.openTag()) }
            cuts.getOrNull(index + 1)?.let { out.append(escape(source.text.substring(at, it))) }
        }
        return out.toString()
    }

    private fun InlineSpan.openTag() = if (kind == SpanKind.LINK) "<a id=\"$link\">" else "<${kind.tag}>"

    private fun decode(text: String): String = ENTITY.replace(text) { match ->
        val body = match.groupValues[1]
        val code = when {
            body.startsWith("#x", ignoreCase = true) -> body.drop(2).toIntOrNull(16)
            body.startsWith("#") -> body.drop(1).toIntOrNull()
            else -> return@replace NAMED[body.lowercase()] ?: match.value
        }
        if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else match.value
    }
}
