package com.kursatkaankara.turkceoku.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.kursatkaankara.turkceoku.text.InlineMarkup
import com.kursatkaankara.turkceoku.text.SpanKind

/** Satır içi HTML'yi tıklanabilir bağlantıları olan Compose metnine çevirir. */
fun richText(
    html: String,
    links: List<String>,
    linkColor: Color,
    codeBackground: Color,
    onLink: (String) -> Unit,
): AnnotatedString {
    val parsed = InlineMarkup.parse(html)
    return buildAnnotatedString {
        append(parsed.text)
        for (span in parsed.spans) {
            when (span.kind) {
                SpanKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), span.start, span.end)
                SpanKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), span.start, span.end)
                SpanKind.CODE -> addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.88.em, background = codeBackground),
                    span.start, span.end,
                )
                SpanKind.LINK -> links.getOrNull(span.link)?.let { url ->
                    val style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                    addLink(LinkAnnotation.Clickable(url, TextLinkStyles(style)) { onLink(url) }, span.start, span.end)
                }
            }
        }
    }
}
