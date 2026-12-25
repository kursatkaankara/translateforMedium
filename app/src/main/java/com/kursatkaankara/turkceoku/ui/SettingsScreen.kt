package com.kursatkaankara.turkceoku.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kursatkaankara.turkceoku.R
import com.kursatkaankara.turkceoku.data.Settings

enum class ModelState { UNKNOWN, MISSING, DOWNLOADING, READY, FAILED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    model: ModelState,
    version: String,
    updateStatus: String?,
    onSettings: ((Settings) -> Settings) -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onCheckUpdate: () -> Unit,
    onSource: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                navigationIcon = {
                    IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), "Geri") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Section("Çeviri")
            Choice(
                "Google Çeviri",
                "En iyi sonuç. Makale metni Google'a gönderilir. İnternet yoksa indirilmiş model kullanılır.",
                selected = !settings.offlineOnly,
            ) { onSettings { it.copy(offlineOnly = false) } }
            Choice(
                "Yalnızca telefonda",
                "Metin telefondan çıkmaz ve internet gerekmez. Çeviri kalitesi daha düşüktür.",
                selected = settings.offlineOnly,
            ) { onSettings { it.copy(offlineOnly = true) } }
            Item(
                "Çevrimdışı dil modeli",
                when (model) {
                    ModelState.UNKNOWN -> "Denetleniyor…"
                    ModelState.MISSING -> "İndirilmedi (yaklaşık 30 MB)"
                    ModelState.DOWNLOADING -> "İndiriliyor…"
                    ModelState.READY -> "Hazır"
                    ModelState.FAILED -> "İndirilemedi. İnternet bağlantını denetle."
                },
            ) {
                when (model) {
                    ModelState.DOWNLOADING -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    ModelState.MISSING, ModelState.FAILED -> TextButton(onDownloadModel) { Text("İndir") }
                    ModelState.READY -> TextButton(onDeleteModel) { Text("Sil") }
                    ModelState.UNKNOWN -> {}
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Section("Okuma biçimi")
            BilingualSettings(settings, onSettings, horizontalPadding = 20.dp)

            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Section("Medium hesabı")
            Item(
                "Giriş yap",
                "Üyelere özel makalelerin tamamını çevirmek için. Oturum yalnızca bu telefonda saklanır.",
                onClick = onLogin,
            )
            Item("Oturumu kapat", "Bu uygulamadaki Medium oturumunu siler.", onClick = onLogout)

            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Section("Uygulama")
            Item("Güncellemeleri denetle", updateStatus ?: "Kurulu sürüm: $version", onClick = onCheckUpdate)
            Item("Kaynak kodu", "GitHub'da aç", onClick = onSource)
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun Choice(title: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        RadioButton(selected, null, Modifier.padding(end = 16.dp, top = 2.dp))
        Labels(title, detail)
    }
}

@Composable
private fun Item(
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Labels(title, detail, Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun Labels(title: String, detail: String, modifier: Modifier = Modifier) = Column(modifier) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
