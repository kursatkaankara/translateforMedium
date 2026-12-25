package com.kursatkaankara.turkceoku.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kursatkaankara.turkceoku.data.Settings
import com.kursatkaankara.turkceoku.data.TranslationColor

@Composable
fun translationColor(settings: Settings): Color = settings.translationColor.on(isDark(settings.theme))

private fun TranslationColor.on(dark: Boolean) = Color(if (dark) onDark else onLight)

/** İki dilli okumanın anahtarı ve açıkken Türkçe metnin rengi. Ayarlarda ve okuyucunun görünüm panelinde kullanılır. */
@Composable
fun BilingualSettings(settings: Settings, onSettings: ((Settings) -> Settings) -> Unit, horizontalPadding: Dp) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(settings.bilingual, role = Role.Switch) { on -> onSettings { it.copy(bilingual = on) } }
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text("Cümle cümle iki dilli", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Her İngilizce cümlenin hemen altında Türkçesi görünür.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(settings.bilingual, null)
    }
    AnimatedVisibility(settings.bilingual) {
        Column(Modifier.padding(horizontal = horizontalPadding).padding(bottom = 12.dp)) {
            Text(
                "Türkçe metnin rengi: ${settings.translationColor.label}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(Modifier.widthIn(max = 420.dp).padding(vertical = 4.dp)) {
                TranslationColor.entries.forEach { color ->
                    Swatch(color, isDark(settings.theme), settings.translationColor == color, Modifier.weight(1f)) {
                        onSettings { it.copy(translationColor = color) }
                    }
                }
            }
            Preview(settings)
        }
    }
}

@Composable
private fun Swatch(
    color: TranslationColor,
    dark: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .semantics { contentDescription = color.label },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(38.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape))
        Box(Modifier.size(28.dp).background(color.on(dark), CircleShape))
    }
}

@Composable
private fun Preview(settings: Settings) {
    val family = if (settings.serif) FontFamily.Serif else FontFamily.SansSerif
    Surface(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Small habits change everything.", fontFamily = family, fontSize = 17.sp, letterSpacing = 0.sp)
            Text(
                "Küçük alışkanlıklar her şeyi değiştirir.",
                Modifier.padding(top = 2.dp),
                color = translationColor(settings),
                fontFamily = family, fontSize = 17.sp, letterSpacing = 0.sp,
            )
        }
    }
}
