package com.kursatkaankara.turkceoku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kursatkaankara.turkceoku.data.Update
import com.kursatkaankara.turkceoku.extract.ArticleUrl
import com.kursatkaankara.turkceoku.ui.AppTheme
import com.kursatkaankara.turkceoku.ui.BrowserScreen
import com.kursatkaankara.turkceoku.ui.HomeScreen
import com.kursatkaankara.turkceoku.ui.ModelState
import com.kursatkaankara.turkceoku.ui.ReaderScreen
import com.kursatkaankara.turkceoku.ui.ReaderViewModel
import com.kursatkaankara.turkceoku.ui.SIGN_IN_URL
import com.kursatkaankara.turkceoku.ui.SettingsScreen
import com.kursatkaankara.turkceoku.ui.isDark
import com.kursatkaankara.turkceoku.ui.openInBrowser
import kotlinx.coroutines.launch

private const val HOME = "home"
private const val SETTINGS = "settings"
private const val ACCOUNT = "account"

/**
 * Simgeden açıldığında listeyle, Medium'dan paylaşıldığında doğrudan makaleyle başlar.
 * Paylaşımda Medium'un üstünde açılır; geri tuşu okuyucuyu kaldığı yere döndürür.
 */
class MainActivity : ComponentActivity() {
    /** Uygulama açıkken gelen istek: yeni paylaşılan makale ya da simgeye dokunulduğunda liste. */
    private var requested by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val start = screenFor(intent) ?: return finish()
        enableEdgeToEdge()
        setContent { Root(start, requested, onRequestHandled = { requested = null }, onExit = ::finish) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        screenFor(intent)?.let { requested = it }
    }

    /** Paylaşılan metinde bağlantı yoksa metnin kendisi hızlı çeviri panelinde açılır ve null döner. */
    private fun screenFor(intent: Intent): String? {
        val shared = intent.takeIf { it.action == Intent.ACTION_SEND }?.getStringExtra(Intent.EXTRA_TEXT)
        if (shared.isNullOrBlank()) return HOME
        return ArticleUrl.find(shared) ?: run {
            startActivity(QuickTranslateActivity.intent(this, shared))
            null
        }
    }
}

/** Ekran yığını: sabit ekran adları ya da makale adresi. */
@Composable
private fun ComponentActivity.Root(
    start: String,
    requested: String?,
    onRequestHandled: () -> Unit,
    onExit: () -> Unit,
) {
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val dark = isDark(settings.theme)
    LaunchedEffect(dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(style, style)
    }

    var stack by rememberSaveable { mutableStateOf(listOf(start)) }
    val push = { screen: String -> stack = stack + screen }
    val pop = { if (stack.size > 1) stack = stack.dropLast(1) else onExit() }
    BackHandler(stack.size > 1) { pop() }
    LaunchedEffect(requested) {
        when {
            requested == null -> return@LaunchedEffect
            requested != HOME -> stack = stack - requested + requested
            HOME !in stack -> stack = listOf(HOME) + stack
        }
        onRequestHandled()
    }

    val screens = rememberSaveableStateHolder()
    AppTheme(settings.theme) {
        val screen = stack.last()
        screens.SaveableStateProvider(screen) {
            when (screen) {
                HOME -> Home(push)
                SETTINGS -> Preferences(push, pop)
                ACCOUNT -> BrowserScreen(
                    title = "Medium'a giriş",
                    url = SIGN_IN_URL,
                    hint = "E-postayla giriş yap. Bağlantı gelirse kopyalayıp yukarıdaki simgeyle aç.",
                    action = "Bitti",
                    onAction = { pop() },
                    onClose = { pop() },
                )
                else -> {
                    val app = app
                    val reader = viewModel(key = screen) {
                        ReaderViewModel(
                            url = screen,
                            store = app.store,
                            translator = app.translator,
                            offline = app.offline,
                            offlineOnly = { app.settings.settings.value.offlineOnly },
                            appScope = app.scope,
                        )
                    }
                    ReaderScreen(reader, settings, app.settings::update, onOpenArticle = push, onBack = { pop() })
                }
            }
        }
    }
}

@Composable
private fun ComponentActivity.Home(push: (String) -> Unit) {
    val articles by app.store.articles.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<Update?>(null) }
    LaunchedEffect(Unit) { app.store.load() }
    LaunchedEffect(Unit) {
        if (!BuildConfig.DEBUG) update = runCatching { app.updates.check() }.getOrNull()
    }
    HomeScreen(
        articles = articles,
        update = update,
        onOpen = push,
        onDelete = { scope.launch { app.store.delete(it.key) } },
        onUpdate = { openInBrowser(it.url) },
        onSettings = { push(SETTINGS) },
    )
}

@Composable
private fun ComponentActivity.Preferences(push: (String) -> Unit, pop: () -> Unit) {
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var model by remember { mutableStateOf(ModelState.UNKNOWN) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { model = if (app.offline.isReady()) ModelState.READY else ModelState.MISSING }

    SettingsScreen(
        settings = settings,
        model = model,
        version = BuildConfig.VERSION_NAME,
        updateStatus = updateStatus,
        onSettings = app.settings::update,
        onDownloadModel = {
            scope.launch {
                model = ModelState.DOWNLOADING
                model = if (runCatching { app.offline.download() }.isSuccess) ModelState.READY else ModelState.FAILED
            }
        },
        onDeleteModel = {
            scope.launch {
                runCatching { app.offline.delete() }
                model = if (app.offline.isReady()) ModelState.READY else ModelState.MISSING
            }
        },
        onLogin = { push(ACCOUNT) },
        onLogout = {
            CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
            WebStorage.getInstance().deleteAllData()
            Toast.makeText(this, "Medium oturumu kapatıldı", Toast.LENGTH_SHORT).show()
        },
        onCheckUpdate = {
            scope.launch {
                updateStatus = "Denetleniyor…"
                runCatching { app.updates.check() }
                    .onSuccess { found ->
                        updateStatus = if (found == null) "En güncel sürüm kurulu: ${BuildConfig.VERSION_NAME}"
                        else "Yeni sürüm indiriliyor: ${found.version}"
                        found?.let { openInBrowser(it.url) }
                    }
                    .onFailure { updateStatus = "Denetlenemedi. İnternet bağlantını kontrol et." }
            }
        },
        onSource = { openInBrowser("https://github.com/${BuildConfig.GITHUB_REPO}") },
        onBack = pop,
    )
}
