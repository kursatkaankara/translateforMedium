package com.kursatkaankara.turkceoku

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kursatkaankara.turkceoku.text.InlineMarkup
import com.kursatkaankara.turkceoku.ui.AppTheme
import com.kursatkaankara.turkceoku.ui.copyToClipboard

/** Seçilen ya da paylaşılan kısa bir metni, açık uygulamadan çıkmadan alttan açılan panelde çevirir. */
class QuickTranslateActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
        if (text.isNullOrEmpty()) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            AppTheme(app.settings.settings.value.theme) { Sheet(text) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Sheet(text: String) {
        var attempt by remember { mutableIntStateOf(0) }
        var result by remember { mutableStateOf<Result<String>?>(null) }
        var needsModel by remember { mutableStateOf(false) }
        LaunchedEffect(attempt) {
            result = null
            val offlineOnly = app.settings.settings.value.offlineOnly
            needsModel = offlineOnly && !app.offline.isReady()
            result = runCatching {
                app.translator.translate(
                    listOf(InlineMarkup.escape(text)), "auto", offlineOnly,
                ).single().let { InlineMarkup.parse(it).text }
            }
        }
        ModalBottomSheet(onDismissRequest = ::finish) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
                val current = result
                when {
                    current == null -> CircularProgressIndicator(Modifier.padding(vertical = 24.dp))
                    current.isFailure -> {
                        Text(
                            if (needsModel) "Çevrimdışı çeviri için önce Türkçe Oku ayarlarından dil modelini indir."
                            else "Çevrilemedi. İnternet bağlantını denetle.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        TextButton({ attempt++ }) { Text("Yeniden dene") }
                    }
                    else -> {
                        SelectionContainer(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            Text(
                                current.getOrThrow(),
                                fontFamily = FontFamily.Serif, fontSize = 18.sp, lineHeight = 28.sp, letterSpacing = 0.sp,
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.End) {
                            TextButton({ copyToClipboard(current.getOrThrow()); finish() }) { Text("Kopyala") }
                        }
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context, text: String): Intent =
            Intent(context, QuickTranslateActivity::class.java).putExtra(Intent.EXTRA_PROCESS_TEXT, text)
    }
}
