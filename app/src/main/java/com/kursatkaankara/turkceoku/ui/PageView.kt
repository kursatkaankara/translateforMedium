package com.kursatkaankara.turkceoku.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.view.ViewGroup.LayoutParams
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

private val PAGE_ERRORS = setOf(404, 410, 500, 502, 504)

/** [PageView]'deki sayfaya dışarıdan seslenmek için. */
class PageController {
    internal var webView: WebView? = null

    fun open(url: String) = webView?.loadUrl(url)

    fun back(): Boolean = webView?.takeIf { it.canGoBack() }?.goBack() != null

    fun extract(script: String, onResult: (String?) -> Unit) {
        webView?.evaluateJavascript(script, onResult)
    }
}

@Composable
fun rememberExtractorScript(): String {
    val assets = LocalContext.current.assets
    return remember { assets.open("extractor.js").bufferedReader().use { it.readText() } }
}

/**
 * Medium'u gerçek bir tarayıcı gibi açar; oturum çerezleri uygulamaya özel kalır.
 * [onExtraction] verilirse sayfa düzenli aralıklarla okunur.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PageView(
    url: String,
    modifier: Modifier = Modifier,
    controller: PageController = remember { PageController() },
    loadImages: Boolean = true,
    onError: () -> Unit = {},
    onExtraction: ((String?) -> Unit)? = null,
) {
    val currentOnError by rememberUpdatedState(onError)
    val currentOnExtraction by rememberUpdatedState(onExtraction)
    var started by remember { mutableStateOf(false) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val target = request.url
                        if (target.scheme == "https" || target.scheme == "http") return false
                        // Kısa bağlantılar Medium uygulamasını açmaya çalışır; onun yerine web adresine gidilir.
                        if (target.scheme == "intent") {
                            runCatching { Intent.parseUri(target.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull()
                                ?.getStringExtra("browser_fallback_url")
                                ?.takeIf { it.startsWith("https://") }
                                ?.let(view::loadUrl)
                        }
                        return true
                    }

                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        started = true
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        CookieManager.getInstance().flush()
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) currentOnError()
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse,
                    ) {
                        // 403 ve 503 listede yok: insan doğrulaması ekranları bu kodlarla gelir.
                        if (request.isForMainFrame && errorResponse.statusCode in PAGE_ERRORS) currentOnError()
                    }
                }
                controller.webView = this
            }
        },
        update = { it.settings.blockNetworkImage = !loadImages },
        onRelease = {
            controller.webView = null
            it.destroy()
        },
    )

    LaunchedEffect(url) { controller.open(url) }

    if (onExtraction != null) {
        val script = rememberExtractorScript()
        LaunchedEffect(url) {
            while (true) {
                delay(ReaderViewModel.POLL_INTERVAL_MS)
                if (started) controller.extract(script) { currentOnExtraction?.invoke(it) }
            }
        }
    }
}
