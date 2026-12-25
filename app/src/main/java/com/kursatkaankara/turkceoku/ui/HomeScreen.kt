package com.kursatkaankara.turkceoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kursatkaankara.turkceoku.R
import com.kursatkaankara.turkceoku.data.ArticleSummary
import com.kursatkaankara.turkceoku.data.Update
import com.kursatkaankara.turkceoku.extract.ArticleUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    /** Liste henüz okunmadıysa null. */
    articles: List<ArticleSummary>?,
    update: Update?,
    onOpen: (String) -> Unit,
    onDelete: (ArticleSummary) -> Unit,
    onUpdate: (Update) -> Unit,
    onSettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Türkçe Oku", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onSettings) { Icon(painterResource(R.drawable.ic_tune), "Ayarlar") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            if (update != null) item { UpdateCard(update, onUpdate) }
            item { LinkField(onOpen) }
            when {
                articles == null -> {}
                articles.isEmpty() -> item { HowTo() }
                else -> {
                    item {
                        Text(
                            "Çevirdiklerin",
                            Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(articles, key = { it.key }) { ArticleRow(it, onOpen, onDelete, Modifier.animateItem()) }
                }
            }
        }
    }
}

@Composable
private fun LinkField(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }

    fun submit(value: String) {
        val url = ArticleUrl.find(value)
        invalid = url == null
        if (url != null) {
            text = ""
            onOpen(url)
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it; invalid = false },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        placeholder = { Text("Makale bağlantısı") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        isError = invalid,
        supportingText = if (invalid) {
            { Text("Burada bir makale bağlantısı yok. https:// ile başlayan adresi kopyala.") }
        } else {
            null
        },
        trailingIcon = {
            if (text.isEmpty()) {
                IconButton({ submit(context.clipboardText().orEmpty()) }) {
                    Icon(painterResource(R.drawable.ic_paste), "Kopyalanan bağlantıyı çevir")
                }
            } else {
                IconButton({ submit(text) }) { Icon(painterResource(R.drawable.ic_forward), "Çevir") }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { submit(text) }),
    )
}

@Composable
private fun HowTo() {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text("Medium'dan tek dokunuşla", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.padding(top = 8.dp))
        listOf(
            "Medium uygulamasında makaleyi aç ve Paylaş simgesine dokun.",
            "Listeden Türkçe Oku'yu seç.",
            "Makale Türkçe açılır. Bir paragrafın aslını görmek için üstüne dokun.",
        ).forEachIndexed { index, step ->
            Row(Modifier.padding(vertical = 8.dp)) {
                Text(
                    "${index + 1}.",
                    Modifier.width(28.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(step, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text(
            "Çevirdiğin makaleler burada durur ve internetsiz de açılır.",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdateCard(update: Update, onUpdate: (Update) -> Unit) {
    Surface(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Yeni sürüm var: ${update.version}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Button({ onUpdate(update) }) { Text("İndir") }
        }
    }
}

@Composable
private fun ArticleRow(
    article: ArticleSummary,
    onOpen: (String) -> Unit,
    onDelete: (ArticleSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().clickable { onOpen(article.url) }.padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                article.title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                lineHeight = 23.sp,
                letterSpacing = 0.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    article.author,
                    article.minutes.takeIf { it > 0 }?.let { "$it dk" },
                    when (val percent = (article.progress * 100).toInt()) {
                        0 -> null
                        100 -> "okundu"
                        else -> "%$percent okundu"
                    },
                ).joinToString(" · "),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (article.image != null) {
            AsyncImage(
                model = article.image,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 14.dp)
                    .size(76.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
        }
        Box {
            IconButton({ menu = true }) {
                Icon(painterResource(R.drawable.ic_more), "Diğer", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Sil") }, { menu = false; onDelete(article) })
            }
        }
    }
}
