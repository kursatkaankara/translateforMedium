package com.kursatkaankara.turkceoku.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderTheme(val label: String) { SYSTEM("Sistem"), LIGHT("Açık"), SEPIA("Sepya"), DARK("Koyu") }

/** İki dilli okumada Türkçe cümlelerin rengi; koyu temada aynı rengin açık tonu kullanılır. */
enum class TranslationColor(val label: String, val onLight: Long, val onDark: Long) {
    TURQUOISE("Turkuaz", 0xFF0B6E78, 0xFF6CC9D3),
    BLUE("Mavi", 0xFF1D5FBF, 0xFF8AB8FF),
    PURPLE("Mor", 0xFF7440B8, 0xFFC5A3FF),
    PINK("Pembe", 0xFFB02A6B, 0xFFFF9CC5),
    RED("Kırmızı", 0xFFB3261E, 0xFFFFA299),
    ORANGE("Turuncu", 0xFF9A4B00, 0xFFFFB875),
    GREEN("Yeşil", 0xFF2B6E31, 0xFF8FD694),
    GRAY("Gri", 0xFF5C6163, 0xFFB4BCBF),
}

data class Settings(
    val theme: ReaderTheme = ReaderTheme.SYSTEM,
    val textScale: Float = 1f,
    val serif: Boolean = true,
    /** Açıkken metin telefondan hiç çıkmaz; yalnızca cihazdaki model kullanılır. */
    val offlineOnly: Boolean = false,
    /** Her İngilizce cümlenin altında Türkçesini göster. */
    val bilingual: Boolean = false,
    val translationColor: TranslationColor = TranslationColor.TURQUOISE,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        Settings(
            theme = ReaderTheme.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ReaderTheme.SYSTEM,
            textScale = prefs.getFloat("textScale", 1f),
            serif = prefs.getBoolean("serif", true),
            offlineOnly = prefs.getBoolean("offlineOnly", false),
            bilingual = prefs.getBoolean("bilingual", false),
            translationColor = TranslationColor.entries
                .firstOrNull { it.name == prefs.getString("translationColor", null) } ?: TranslationColor.TURQUOISE,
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
            putBoolean("bilingual", new.bilingual)
            putString("translationColor", new.translationColor.name)
        }
    }
}
