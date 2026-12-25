package com.kursatkaankara.turkceoku.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kursatkaankara.turkceoku.R
import com.kursatkaankara.turkceoku.data.Article
import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import com.kursatkaankara.turkceoku.data.ReaderTheme
import com.kursatkaankara.turkceoku.data.Settings
import com.kursatkaankara.turkceoku.data.TextPair
import com.kursatkaankara.turkceoku.extract.ArticleUrl
import com.kursatkaankara.turkceoku.text.InlineMarkup

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    settings: Settings,
    onSettings: ((Settings) -> Settings) -> Unit,
    onOpenArticle: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val url = state.article?.url ?: viewModel.url

    when (val phase = state.phase) {
        null -> Surface(Modifier.fillMaxSize()) {}

        ReaderPhase.Loading -> Box(Modifier.fillMaxSize()) {
            // Sayfa, bekleme ekranının altında gerçek boyutunda açılır; resimleri okuyucu kendisi yükler.
            PageView(
                url = viewModel.url,
                modifier = Modifier.fillMaxSize(),
                loadImages = false,
                onError = viewModel::onPageError,
                onExtraction = viewModel::onExtraction,
            )
            LoadingContent(onBack)
        }

        is ReaderPhase.Browser -> {
            val login = phase.reason == BrowserReason.LOGIN
            val script = rememberExtractorScript()
            BrowserScreen(
                title = if (login) "Medium'a giriş" else ArticleUrl.host(url).orEmpty(),
                url = if (login) SIGN_IN_URL else viewModel.url,
                hint = when (phase.reason) {
                    BrowserReason.LOGIN -> "E-postayla giriş yap. Bağlantı gelirse kopyalayıp yukarıdaki simgeyle aç."
                    BrowserReason.CHALLENGE -> "Site makale yerine doğrulama sayfası gösteriyor. Makale görününce çeviri başlar."
                    BrowserReason.NOT_FOUND -> "Makale metni bulunamadı. Doğru sayfayı açıp yeniden dene."
                },
                action = if (login) "Giriş yaptım" else "Çevir",
                onAction = { controller ->
                    if (login) viewModel.load()
                    else controller.extract(script) { viewModel.onExtraction(it, forced = true) }
                },
                onClose = { if (state.article != null) viewModel.onBrowserClosed() else onBack() },
                onExtraction = if (login) null else { raw -> viewModel.onExtraction(raw) },
            )
        }

        ReaderPhase.Failed -> FailedContent(
            onRetry = viewModel::load,
            onBrowser = { context.openInBrowser(viewModel.url) },
            onBack = onBack,
        )

        ReaderPhase.Reading -> {
            val list = rememberLazyListState(state.scrollIndex, state.scrollOffset)
            LifecycleStartEffect(list) {
                onStopOrDispose {
                    viewModel.saveScroll(
                        list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, atEnd = !list.canScrollForward,
                    )
                }
            }
            ReaderContent(
                state = state,
                settings = settings,
                list = list,
                actions = ReaderActions(
                    onBack = onBack,
                    onToggleOriginal = viewModel::toggleOriginal,
                    onSettings = onSettings,
                    onLink = { if (ArticleUrl.isMediumArticle(it)) onOpenArticle(it) else context.openInBrowser(it) },
                    onOpenInBrowser = { context.openInBrowser(url) },
                    onShare = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    onRetranslate = viewModel::retranslate,
                    onReload = viewModel::load,
                    onRetry = viewModel::translate,
                    onDownloadModel = viewModel::downloadModel,
                    onLogin = viewModel::login,
                ),
            )
        }
    }
}

data class ReaderActions(
    val onBack: () -> Unit = {},
    val onToggleOriginal: (Boolean) -> Unit = {},
    val onSettings: ((Settings) -> Settings) -> Unit = {},
    val onLink: (String) -> Unit = {},
    val onOpenInBrowser: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onRetranslate: () -> Unit = {},
    val onReload: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDownloadModel: () -> Unit = {},
    val onLogin: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderContent(
    state: ReaderState,
    settings: Settings,
    actions: ReaderActions,
    list: LazyListState = rememberLazyListState(),
) {
    val article = state.article ?: return
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var appearance by remember { mutableStateOf(false) }
    val revealed = remember(article.key) { mutableStateMapOf<Int, Boolean>() }
    // İki dilli okumada iki metin de zaten görünür; dil düğmesine ve dokunarak çevirmeye gerek kalmaz.
    val bilingual = settings.bilingual && !state.alreadyTurkish

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            Column {
                TopAppBar(
                    title = { if (!state.alreadyTurkish && !bilingual) LanguageToggle(state.showOriginal, actions.onToggleOriginal) },
                    navigationIcon = {
                        IconButton(actions.onBack) { Icon(painterResource(R.drawable.ic_back), "Geri") }
                    },
                    actions = {
                        IconButton({ appearance = true }) { Icon(painterResource(R.drawable.ic_tune), "Görünüm") }
                        ReaderMenu(actions)
                    },
                    scrollBehavior = scroll,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                AnimatedVisibility(state.translating) {
                    val total = article.blocks.count { it.needsTranslation }.coerceAtLeast(1)
                    val pending = remember(article, bilingual) { article.pending(bilingual).size }
                    LinearProgressIndicator(
                        progress = { 1f - pending.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                    )
                }
            }
        },
        bottomBar = { if (state.error != null || state.downloadingModel) ErrorBar(state, actions) },
    ) { padding ->
        SelectionContainer {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(
                    start = padding.calculateStartPadding(LocalLayoutDirection.current),
                    end = padding.calculateEndPadding(LocalLayoutDirection.current),
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 48.dp,
                ),
            ) {
                itemsIndexed(article.blocks) { index, block ->
                    val translated = article.translations[index]
                    val flipped = !bilingual && revealed[index] == true
                    val lines = remember(block, translated, article.sentences[index], bilingual, flipped, state.showOriginal) {
                        when {
                            bilingual -> article.pairs(index)
                            state.showOriginal != flipped -> listOf(TextPair(block.html))
                            else -> listOf(TextPair(translated ?: block.html))
                        }
                    }
                    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        BlockView(
                            block = block,
                            lines = lines,
                            waiting = !bilingual && translated == null && block.needsTranslation && state.translating,
                            settings = settings,
                            flipped = flipped,
                            onLink = actions.onLink,
                            onTap = if (bilingual || translated == null) null else ({ revealed[index] = !flipped }),
                        )
                        if (block.type == BlockType.TITLE) Byline(article, state.alreadyTurkish)
                    }
                }
                if (article.locked) item { LockedCard(actions) }
            }
        }
    }

    if (appearance) {
        ModalBottomSheet({ appearance = false }) { AppearanceSheet(settings, actions.onSettings) }
    }
}

@Composable
private fun LanguageToggle(original: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(3.dp)) {
        listOf(false to "Türkçe", true to "Orijinal").forEach { (value, label) ->
            val selected = original == value
            Text(
                label,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .selectable(selected, role = Role.Tab) { onChange(value) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReaderMenu(actions: ReaderActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more), "Diğer") }
        DropdownMenu(open, { open = false }) {
            listOf(
                "Tarayıcıda aç" to actions.onOpenInBrowser,
                "Bağlantıyı paylaş" to actions.onShare,
                "Yeniden çevir" to actions.onRetranslate,
                "Makaleyi yeniden yükle" to actions.onReload,
            ).forEach { (label, action) ->
                DropdownMenuItem({ Text(label) }, { open = false; action() })
            }
        }
    }
}

@Composable
private fun Byline(article: Article, alreadyTurkish: Boolean) {
    val parts = listOfNotNull(
        article.author,
        article.minutes.takeIf { it > 0 }?.let { "$it dk" },
        ArticleUrl.host(article.url),
    )
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        Text(
            parts.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (alreadyTurkish) {
            Text(
                "Bu makale zaten Türkçe.",
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun BlockView(
    block: Block,
    /** Alt alta gösterilecek metinler; [TextPair.target] varsa kaynağının hemen altına, seçilen renkte yazılır. */
    lines: List<TextPair>,
    waiting: Boolean,
    settings: Settings,
    flipped: Boolean,
    onLink: (String) -> Unit,
    onTap: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val targetColor = translationColor(settings)
    val family = if (settings.serif) FontFamily.Serif else FontFamily.SansSerif
    val scale = settings.textScale
    val body = TextStyle(
        fontFamily = family, fontSize = (18 * scale).sp, lineHeight = (29 * scale).sp, color = colors.onBackground,
    )
    val heading = body.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold)

    @Composable
    fun line(html: String, style: TextStyle, linkColor: Color) {
        val currentOnLink by rememberUpdatedState(onLink)
        // Metin değiştiğinde yumuşak geçiş, çeviri gelirken sayfanın zıplıyormuş gibi görünmesini önler.
        Crossfade(html, label = "çeviri") { value ->
            val content = remember(value, block.links, colors, linkColor) {
                richText(value, block.links, linkColor, colors.surfaceContainerHigh) { currentOnLink(it) }
            }
            Text(
                content,
                Modifier
                    .fillMaxWidth()
                    .alpha(if (waiting) 0.45f else 1f)
                    .clickable(
                        enabled = onTap != null, interactionSource = null, indication = null,
                        onClickLabel = "Orijinali göster", onClick = { onTap?.invoke() },
                    ),
                style = style,
            )
        }
    }

    @Composable
    fun text(style: TextStyle, modifier: Modifier = Modifier) {
        Column(modifier, Arrangement.spacedBy(14.dp)) {
            lines.forEach { pair ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    line(pair.source, style, colors.primary)
                    pair.visibleTarget()?.let { line(it, style.copy(color = targetColor), targetColor) }
                }
            }
        }
    }

    // Dokunularak dili değiştirilen paragraf, kenarındaki çizgiyle belli olur.
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = block.type.verticalPadding())) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(if (flipped) colors.primary else colors.background))
        Box(Modifier.weight(1f).padding(start = 17.dp, end = 20.dp)) {
            when (block.type) {
                BlockType.TITLE -> text(heading.copy(fontSize = (28 * scale).sp, lineHeight = (35 * scale).sp))
                BlockType.HEADING -> text(heading.copy(fontSize = (22 * scale).sp, lineHeight = (29 * scale).sp))
                BlockType.SUBHEADING -> text(
                    heading.copy(
                        fontSize = (18 * scale).sp, lineHeight = (26 * scale).sp, fontWeight = FontWeight.SemiBold,
                    ),
                )
                BlockType.PARAGRAPH -> text(body)
                BlockType.QUOTE -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(colors.outline))
                    text(body.copy(fontStyle = FontStyle.Italic), Modifier.padding(start = 16.dp))
                }
                BlockType.BULLET, BlockType.NUMBERED -> Row {
                    Text(
                        if (block.type == BlockType.BULLET) "•" else "${block.ordinal}.",
                        Modifier.width((28 * scale).dp),
                        style = body,
                    )
                    text(body)
                }
                BlockType.CODE -> Text(
                    remember(block.html) { InlineMarkup.parse(block.html).text },
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainer)
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace, fontSize = (13.5f * scale).sp, lineHeight = (20 * scale).sp,
                        color = colors.onBackground,
                    ),
                    softWrap = false,
                )
                BlockType.IMAGE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val ratio = if (block.width > 0 && block.height > 0) block.width.toFloat() / block.height else null
                    AsyncImage(
                        model = block.src,
                        contentDescription = InlineMarkup.parse(lines.last().run { target ?: source }).text.ifEmpty { null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (ratio != null) Modifier.aspectRatio(ratio) else Modifier)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerLow),
                        contentScale = ContentScale.FillWidth,
                    )
                    if (block.html.isNotEmpty()) {
                        text(
                            TextStyle(
                                fontSize = (13.5f * scale).sp, lineHeight = (19 * scale).sp,
                                color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
                            ),
                            Modifier.padding(top = 8.dp),
                        )
                    }
                }
                BlockType.EMBED -> EmbedCard(block, lines.first(), targetColor, onLink)
            }
        }
    }
}

/** Ad ya da sayı gibi çeviride değişmeyen parçalar iki kez yazılmaz. */
private fun TextPair.visibleTarget(): String? =
    target?.takeIf { InlineMarkup.parse(it).text.trim() != InlineMarkup.parse(source).text.trim() }

private fun BlockType.verticalPadding() = when (this) {
    BlockType.TITLE -> 10.dp
    BlockType.HEADING -> 16.dp
    BlockType.SUBHEADING, BlockType.IMAGE, BlockType.CODE, BlockType.QUOTE, BlockType.EMBED -> 14.dp
    BlockType.PARAGRAPH -> 10.dp
    BlockType.BULLET, BlockType.NUMBERED -> 5.dp
}

@Composable
private fun EmbedCard(block: Block, title: TextPair, targetColor: Color, onLink: (String) -> Unit) {
    val target = block.src ?: return
    Surface(
        onClick = { onLink(target) },
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    InlineMarkup.parse(title.source).text.ifBlank { "Gömülü içerik" },
                    style = MaterialTheme.typography.titleSmall,
                )
                title.visibleTarget()?.let {
                    Text(InlineMarkup.parse(it).text, style = MaterialTheme.typography.titleSmall, color = targetColor)
                }
                Text(
                    ArticleUrl.host(target).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(painterResource(R.drawable.ic_open), "Aç", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LockedCard(actions: ReaderActions) {
    Surface(
        Modifier.widthIn(max = 680.dp).padding(20.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("Makalenin devamı üyelere özel", style = MaterialTheme.typography.titleMedium)
            Text(
                "Medium üyeliğin varsa bir kez giriş yap; bundan sonra üyelere özel makaleler de tam çevrilir.",
                Modifier.padding(top = 6.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(actions.onLogin) { Text("Giriş yap") }
                TextButton(actions.onReload) { Text("Yeniden yükle") }
            }
        }
    }
}

@Composable
private fun ErrorBar(state: ReaderState, actions: ReaderActions) {
    val (message, label, action) = when (state.error) {
        ReaderError.NEEDS_MODEL -> Triple(
            "Çevrimdışı çeviri için dil modeli gerekiyor (yaklaşık 30 MB).", "İndir", actions.onDownloadModel,
        )
        ReaderError.MODEL_DOWNLOAD -> Triple(
            "Dil modeli indirilemedi. İnternet bağlantını denetle.", "Yeniden dene", actions.onDownloadModel,
        )
        else -> Triple("Çeviri yarıda kaldı. İnternet bağlantını denetle.", "Yeniden dene", actions.onRetry)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.downloadingModel) {
                CircularProgressIndicator(Modifier.padding(end = 14.dp).height(20.dp).width(20.dp), strokeWidth = 2.dp)
                Text("Dil modeli indiriliyor…", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(action) { Text(label) }
            }
        }
    }
}

@Composable
private fun AppearanceSheet(settings: Settings, onSettings: ((Settings) -> Settings) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text("Tema", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            ReaderTheme.entries.forEach { theme ->
                FilterChip(settings.theme == theme, { onSettings { it.copy(theme = theme) } }, { Text(theme.label) })
            }
        }
        Text("Yazı tipi", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(settings.serif, { onSettings { it.copy(serif = true) } }, {
                Text("Tırnaklı", fontFamily = FontFamily.Serif)
            })
            FilterChip(!settings.serif, { onSettings { it.copy(serif = false) } }, { Text("Tırnaksız") })
        }
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Yazı boyutu", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("%${(settings.textScale * 100).toInt()}", style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = settings.textScale,
            onValueChange = { value -> onSettings { it.copy(textScale = Math.round(value * 20) / 20f) } },
            valueRange = 0.8f..1.6f,
            steps = 15,
        )
        BilingualSettings(settings, onSettings, horizontalPadding = 0.dp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoadingContent(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar({}, navigationIcon = {
                IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), "Geri") }
            })
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Text(
                "Makale açılıyor…",
                Modifier.padding(top = 20.dp, bottom = 96.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun FailedContent(onRetry: () -> Unit, onBrowser: () -> Unit, onBack: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Makale açılamadı", style = MaterialTheme.typography.titleLarge)
            Text(
                "Sayfaya ulaşılamadı. Bağlantı yanlış olabilir ya da internetin kesilmiştir.",
                Modifier.padding(top = 8.dp, bottom = 20.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onRetry) { Text("Yeniden dene") }
            TextButton(onBrowser) { Text("Tarayıcıda aç") }
            Spacer(Modifier.height(8.dp))
            TextButton(onBack) { Text("Geri dön") }
        }
    }
}
