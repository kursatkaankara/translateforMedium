package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.TranslationColor
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationColorTest {
    private fun luminance(argb: Long): Double {
        fun channel(shift: Int) = ((argb shr shift and 0xFF) / 255.0)
            .let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    /** WCAG AA: gövde metni için en az 4,5. */
    @Test
    fun `butun renkler her temada okunur`() {
        for (color in TranslationColor.entries) {
            assertTrue("${color.label} açık", contrast(color.onLight, 0xFFFFFFFF) >= 4.5)
            assertTrue("${color.label} sepya", contrast(color.onLight, 0xFFF7EFDF) >= 4.5)
            assertTrue("${color.label} koyu", contrast(color.onDark, 0xFF14181A) >= 4.5)
        }
    }
}
