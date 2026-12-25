package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.text.InlineMarkup
import com.kursatkaankara.turkceoku.text.InlineSpan
import com.kursatkaankara.turkceoku.text.SpanKind
import org.junit.Assert.assertEquals
import org.junit.Test

class InlineMarkupTest {
    @Test
    fun `ic ice etiketleri ve varliklari okur`() {
        val parsed = InlineMarkup.parse("""<a id="1">Bu <b>kılavuz</b></a> &amp; <code translate="no">a &lt; b</code><br>&#39;son&#x27;""")
        assertEquals("Bu kılavuz & a < b\n'son'", parsed.text)
        assertEquals(
            listOf(
                InlineSpan(SpanKind.LINK, 0, 10, link = 1),
                InlineSpan(SpanKind.BOLD, 3, 10),
                InlineSpan(SpanKind.CODE, 13, 18),
            ),
            parsed.spans,
        )
    }

    @Test
    fun `bozuk etiketlerde metin kaybolmaz`() {
        assertEquals("a < b ve c", InlineMarkup.parse("a < b <span>ve</span> </i>c").text)
        val open = InlineMarkup.parse("x <b>açık kaldı")
        assertEquals("x açık kaldı", open.text)
        assertEquals(listOf(InlineSpan(SpanKind.BOLD, 2, 12)), open.spans)
        assertEquals("&yok; &#99999999;", InlineMarkup.parse("&yok; &#99999999;").text)
    }

    @Test
    fun `duz ceviriye bicimi geri uygular`() {
        val source = InlineMarkup.parse("""Use <code>LazyColumn</code> from <a id="0">Jetpack Compose</a> <i>today</i>""")
        assertEquals(
            """Bugün <a id="0">Jetpack Compose</a> içindeki <code>LazyColumn</code> &amp; öğesini kullanın""",
            InlineMarkup.reapply(source, "Bugün Jetpack Compose içindeki LazyColumn & öğesini kullanın"),
        )
        assertEquals("<b>Merhaba dünya</b>", InlineMarkup.reapply(InlineMarkup.parse("<b>Hello world</b>"), "Merhaba dünya"))
    }
}
