package com.kursatkaankara.turkceoku.translate

import java.io.IOException

interface Translator {
    /** Satır içi HTML parçalarını Türkçeye çevirir; sonuç girdiyle aynı sırada ve uzunluktadır. */
    suspend fun translate(texts: List<String>, from: String): List<String>
}

/** Çeviri servisine ulaşılamadı ya da servis beklenmeyen bir yanıt verdi. */
class TranslationException(message: String, val retryable: Boolean, cause: Throwable? = null) :
    IOException(message, cause)

const val TARGET_LANGUAGE = "tr"
