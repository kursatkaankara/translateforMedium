package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.text.InlineMarkup
import com.kursatkaankara.turkceoku.text.Sentences
import org.junit.Assert.assertEquals
import org.junit.Test

class SentencesTest {
    private fun check(html: String, vararg expected: String) = assertEquals(expected.toList(), Sentences.split(html))

    @Test
    fun `cumleleri noktalamaya gore ayirir`() {
        check(
            "First one. Is this second? Yes! And… Then it ends",
            "First one.", "Is this second?", "Yes!", "And…", "Then it ends",
        )
        check("He said “stop.” Nobody did. (Really.) 2024 was hard.", "He said “stop.”", "Nobody did.", "(Really.)", "2024 was hard.")
        check("It grew by 3.5 percent in 2024. The rest stayed.", "It grew by 3.5 percent in 2024.", "The rest stayed.")
        check("I use Node.js. iPhone users don't.", "I use Node.js.", "iPhone users don't.")
        check("Line one<br>line two", "Line one", "line two")
    }

    @Test
    fun `kisaltmalarda ve adlarda bolmez`() {
        listOf(
            "Dr. Smith met J. K. Rowling in the U.S. Army base.",
            "Use a tool, e.g. Docker or i.e. Podman vs. Kubernetes.",
            "See Fig. 3 and No. 7 for details.",
            "Yahoo! was big, wait... what happened?",
            "1. Write it down",
        ).forEach { check(it, it) }
        check("Should you? No. Never. So do I. But why?", "Should you?", "No.", "Never.", "So do I.", "But why?")
    }

    @Test
    fun `bicim cumlelere paylastirilir`() {
        check(
            """<b>Bold one. Bold <a id="0">two. Link</a> tail.</b> Run <code>a. B</code> now &amp; go.""",
            "<b>Bold one.</b>",
            """<b>Bold <a id="0">two.</a></b>""",
            """<b><a id="0">Link</a> tail.</b>""",
            "Run <code>a. B</code> now &amp; go.",
        )
    }

    @Test
    fun `tek cumle ve bos metin oldugu gibi kalir`() {
        listOf("", "   ", "<i>No end</i>", "One &lt;tag&gt;.").forEach { check(it, it) }
    }

    @Test
    fun `yazilan bicim yeniden ayni okunur`() {
        listOf(
            """<a id="1">Bu <b>kılavuz</b></a> &amp; <code>a &lt; b</code><br>son""",
            "<b><i>iç</i> içe</b> düz",
        ).forEach { assertEquals(InlineMarkup.parse(it), InlineMarkup.parse(InlineMarkup.render(InlineMarkup.parse(it)))) }
    }
}
