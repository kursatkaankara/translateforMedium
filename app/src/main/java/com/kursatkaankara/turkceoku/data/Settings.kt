package com.kursatkaankara.turkceoku.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderTheme(val label: String) { SYSTEM("Sistem"), LIGHT("Açık"), SEPIA("Sepya"), DARK("Koyu") }

data class Settings(
    val theme: ReaderTheme = ReaderTheme.SYSTEM,
    val textScale: Float = 1f,
    val serif: Boolean = true,
    /** Açıkken metin telefondan hiç çıkmaz; yalnızca cihazdaki model kullanılır. */
    val offlineOnly: Boolean = false,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        Settings(
            theme = ReaderTheme.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ReaderTheme.SYSTEM,
            textScale = prefs.getFloat("textScale", 1f),
            serif = prefs.getBoolean("serif", true),
            offlineOnly = prefs.getBoolean("offlineOnly", false),
        ),
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(_settings.value)
        _settings.value = new
        prefs.edit {
            putString("theme", new.theme.name)
            putFloat("textScale", new.textScale)
            putBoolean("serif", new.serif)
            putBoolean("offlineOnly", new.offlineOnly)
        }
    }
}
