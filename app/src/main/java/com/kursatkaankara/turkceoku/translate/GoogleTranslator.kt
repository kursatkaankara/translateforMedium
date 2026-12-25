package com.kursatkaankara.turkceoku.translate

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Google Çeviri'nin anahtarsız web uç noktası. HTML biçiminde çalıştığı için kalın yazı, bağlantı ve kod
 * cümle içindeki yeni yerine taşınır. Resmî olarak belgelenmemiştir; bu yüzden yedeği [DeviceTranslator]'dır.
 */
class GoogleTranslator(
    private val client: OkHttpClient,
    private val endpoint: HttpUrl = "https://translate.googleapis.com/translate_a/t".toHttpUrl(),
) : Translator {

    override suspend fun translate(texts: List<String>, from: String): List<String> {
        if (texts.isEmpty()) return emptyList()
        val url = endpoint.newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", from)
            .addQueryParameter("tl", TARGET_LANGUAGE)
            .addQueryParameter("format", "html")
            .build()
        val form = FormBody.Builder().apply {
            texts.forEach { add("q", it.replace("<code>", "<code translate=\"no\">")) }
        }.build()

        val body = runInterruptible(Dispatchers.IO) {
            try {
                client.newCall(Request.Builder().url(url).post(form).build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw TranslationException(
                            "Çeviri servisi ${response.code} döndürdü",
                            retryable = response.code == 429 || response.code >= 500,
                        )
                    }
                    response.body.string()
                }
            } catch (e: TranslationException) {
                throw e
            } catch (e: IOException) {
                throw TranslationException("Çeviri servisine ulaşılamadı", retryable = true, cause = e)
            }
        }
        return parse(body, texts.size)
    }

    /** Yanıt `["metin", …]` ya da dil algılama açıksa `[["metin","en"], …]` biçimindedir. */
    private fun parse(body: String, expected: Int): List<String> {
        val items = runCatching { Json.parseToJsonElement(body) as JsonArray }.getOrNull()
        val texts = items?.mapNotNull { item ->
            ((item as? JsonArray)?.firstOrNull() ?: item).let { it as? JsonPrimitive }?.takeIf { it.isString }?.content
        }
        if (texts == null || texts.size != expected) {
            throw TranslationException("Çeviri servisinin yanıtı anlaşılamadı", retryable = false)
        }
        // Servis, kapanan etiketle noktalama arasına boşluk ekliyor: "<b>yaşadı</b> : kimse".
        return texts.map { it.replace(SPACE_BEFORE_PUNCTUATION, "$1") }
    }

    private companion object {
        val SPACE_BEFORE_PUNCTUATION = Regex("""(?<=</(?:a|b|i|code)>)\s+([,.;:!?)])""")
    }
}
