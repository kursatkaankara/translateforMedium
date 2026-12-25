package com.kursatkaankara.turkceoku.extract

import java.net.URI
import java.security.MessageDigest

object ArticleUrl {
    private val URL = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val BARE = Regex("""(?<![\w@.])(?:[\w-]+\.)*medium\.com/[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /** Medium yazı kimliği adresin sonundaki onaltılık sayıdır: `/baslik-1a2b3c4d5e6f` ya da `/p/1a2b3c4d5e6f`. */
    private val POST_ID = Regex("""(?:-|/p/|^/)([0-9a-f]{10,12})/?$""")

    /** Paylaşılan metindeki ("Başlık — Yazar https://…") ilk adresi bulur. */
    fun find(text: String): String? {
        val match = URL.find(text)?.value ?: BARE.find(text)?.value?.let { "https://$it" } ?: return null
        return match.trimEnd('.', ',', ')', ']', ';', '!', '?', '…').takeIf { host(it) != null }
    }

    fun postId(url: String): String? = parse(url)?.path?.let { POST_ID.find(it)?.groupValues?.get(1) }

    /** Aynı makaleyi takip parametrelerinden bağımsız olarak tanıyan, dosya adı olabilecek anahtar. */
    fun key(url: String): String = postId(url) ?: run {
        val uri = parse(url)
        val query = uri?.rawQuery.orEmpty().split('&')
            .filter { it.isNotEmpty() && !it.startsWith("utm_") && !it.startsWith("source=") }
            .joinToString("&")
        val canonical = if (uri == null) url else "${uri.host}${uri.rawPath.orEmpty().trimEnd('/')}?$query"
        MessageDigest.getInstance("SHA-256").digest(canonical.lowercase().toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
    }

    fun host(url: String): String? = parse(url)?.host?.removePrefix("www.")

    /** Okuyucudaki bir bağlantı başka bir Medium yazısına mı gidiyor? */
    fun isMediumArticle(url: String): Boolean {
        val host = host(url)?.lowercase() ?: return false
        return host == "link.medium.com" || postId(url) != null && (host == "medium.com" || host.endsWith(".medium.com"))
    }

    private fun parse(url: String): URI? = runCatching { URI(url) }.getOrNull()
}
