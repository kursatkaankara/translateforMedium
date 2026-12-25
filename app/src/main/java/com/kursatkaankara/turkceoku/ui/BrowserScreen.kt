package com.kursatkaankara.turkceoku.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kursatkaankara.turkceoku.R
import com.kursatkaankara.turkceoku.extract.ArticleUrl

const val SIGN_IN_URL = "https://medium.com/m/signin"

/** Sayfanın görünür olduğu durumlar: Medium girişi, insan doğrulaması ya da otomatik tanınamayan sayfa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    title: String,
    url: String,
    hint: String,
    action: String,
    onAction: (PageController) -> Unit,
    onClose: () -> Unit,
    onExtraction: ((String?) -> Unit)? = null,
) {
    val controller = remember { PageController() }
    val context = LocalContext.current
    BackHandler { if (!controller.back()) onClose() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClose) { Icon(painterResource(R.drawable.ic_close), "Kapat") }
                },
                actions = {
                    // Medium, e-postayla girişte bir bağlantı gönderir; oturumun burada açılması için burada açılmalı.
                    IconButton({ context.clipboardText()?.let(ArticleUrl::find)?.let(controller::open) }) {
                        Icon(painterResource(R.drawable.ic_paste), "Kopyalanan bağlantıyı aç")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(hint, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodySmall)
                    Button({ onAction(controller) }) { Text(action) }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PageView(url, Modifier.fillMaxSize(), controller, onExtraction = onExtraction)
        }
    }
}
