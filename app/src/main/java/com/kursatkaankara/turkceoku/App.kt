package com.kursatkaankara.turkceoku

import android.app.Application
import android.content.Context
import com.kursatkaankara.turkceoku.data.ArticleStore
import com.kursatkaankara.turkceoku.data.SettingsStore
import com.kursatkaankara.turkceoku.data.UpdateChecker
import com.kursatkaankara.turkceoku.translate.ArticleTranslator
import com.kursatkaankara.turkceoku.translate.DeviceTranslator
import com.kursatkaankara.turkceoku.translate.GoogleTranslator
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/** Uygulama boyunca tek kopyası yaşayan nesneler. */
class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }
    val settings by lazy { SettingsStore(this) }
    val store by lazy { ArticleStore(File(filesDir, "articles")) }
    val offline by lazy { DeviceTranslator() }
    val translator by lazy { ArticleTranslator(GoogleTranslator(http), offline) }
    val updates by lazy { UpdateChecker(http, BuildConfig.GITHUB_REPO, BuildConfig.VERSION_CODE) }
}

val Context.app: App get() = applicationContext as App
