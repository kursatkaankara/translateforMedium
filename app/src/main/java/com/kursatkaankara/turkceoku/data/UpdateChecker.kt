package com.kursatkaankara.turkceoku.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class Update(val version: String, val url: String)

/** GitHub Releases'taki son sürümü kurulu olanla karşılaştırır. */
class UpdateChecker(
    private val client: OkHttpClient,
    private val repo: String,
    private val installedBuild: Int,
    private val baseUrl: String = "https://api.github.com",
) {
    @Serializable
    private data class Release(@SerialName("tag_name") val tag: String, val assets: List<Asset> = emptyList())

    @Serializable
    private data class Asset(val name: String, @SerialName("browser_download_url") val url: String)

    /** Yeni sürüm yoksa null. Ağ hatasında [IOException] fırlatır. */
    suspend fun check(): Update? = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder().url("$baseUrl/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json").build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (!response.isSuccessful) throw IOException("GitHub ${response.code} döndürdü")
            val release = json.decodeFromString<Release>(response.body.string())
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk") }
            if (apk == null || buildOf(release.tag) <= installedBuild) null
            else Update(release.tag.removePrefix("v"), apk.url)
        }
    }

    /** Sürümler `v1.0.<derleme no>` biçimindedir. */
    private fun buildOf(tag: String): Int = tag.substringAfterLast('.').toIntOrNull() ?: 0

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
