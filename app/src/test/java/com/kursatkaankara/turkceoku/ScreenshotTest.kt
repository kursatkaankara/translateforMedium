package com.kursatkaankara.turkceoku

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.kursatkaankara.turkceoku.data.ArticleSummary
import com.kursatkaankara.turkceoku.data.Block
import com.kursatkaankara.turkceoku.data.BlockType
import com.kursatkaankara.turkceoku.data.ReaderTheme
import com.kursatkaankara.turkceoku.data.Settings
import com.kursatkaankara.turkceoku.data.TranslationColor
import com.kursatkaankara.turkceoku.data.Update
import com.kursatkaankara.turkceoku.ui.AppTheme
import com.kursatkaankara.turkceoku.ui.HomeScreen
import com.kursatkaankara.turkceoku.ui.ModelState
import com.kursatkaankara.turkceoku.ui.ReaderActions
import com.kursatkaankara.turkceoku.ui.ReaderContent
import com.kursatkaankara.turkceoku.ui.ReaderError
import com.kursatkaankara.turkceoku.ui.ReaderPhase
import com.kursatkaankara.turkceoku.ui.ReaderState
import com.kursatkaankara.turkceoku.ui.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Ekranların çizilebildiğini denetler; `./gradlew recordRoborazziDebug` görüntüleri build/outputs/roborazzi'ye yazar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi", application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(theme: ReaderTheme, content: @Composable () -> Unit) =
        rule.setContent { AppTheme(theme, content) }

    private fun shoot(name: String) = rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    private val sample = article(
        Block(BlockType.TITLE, "Why Most Developers Fail at System Design"),
        Block(BlockType.SUBHEADING, "And how a simple habit fixes it"),
        paragraph("I <b>really</b> love <a id=\"0\">the Kotlin docs</a>, and <code>LazyColumn</code> isn't <i>that</i> hard.")
            .copy(links = listOf("https://kotlinlang.org")),
        Block(BlockType.HEADING, "Start small"),
        Block(BlockType.NUMBERED, "Write down the requirements", ordinal = 1),
        Block(BlockType.NUMBERED, "Draw the data flow", ordinal = 2),
        Block(BlockType.CODE, "fun main() {\n    println(\"a &lt; b\")\n}"),
        Block(BlockType.QUOTE, "Simplicity is prerequisite for reliability."),
        Block(BlockType.EMBED, "Another story", src = "https://medium.com/p/ffffffffffff"),
        paragraph("The last paragraph has not been translated yet."),
    ).copy(
        minutes = 6,
        translations = listOf(
            "Çoğu Geliştirici Neden Sistem Tasarımında Başarısız Oluyor?",
            "Ve basit bir alışkanlık bunu nasıl düzeltir",
            "<a id=\"0\">Kotlin belgelerini</a> <b>gerçekten</b> çok seviyorum ve <code>LazyColumn</code> <i>o kadar da</i> zor değil.",
            "Küçük başlayın", "Gereksinimleri yazın", "Veri akışını çizin", null,
            "Sadelik, güvenilirliğin ön koşuludur.", "Başka bir hikâye", null,
        ),
    )

    @Test
    fun okuyucu() {
        show(ReaderTheme.LIGHT) {
            ReaderContent(ReaderState(ReaderPhase.Reading, sample, translating = true), Settings(), ReaderActions())
        }
        rule.onNodeWithText("Küçük başlayın").performClick()
        rule.onNodeWithText("Start small").assertExists()
        shoot("okuyucu")
    }

    private val bilingual = sample.copy(
        blocks = sample.blocks.toMutableList().also {
            it[2] = paragraph(
                "Every team had the same problem. Nobody could explain <a id=\"0\">the design</a>. I wrote it down with <code>git</code>, and <b>everything changed</b>.",
            ).copy(links = listOf("https://kotlinlang.org"))
        },
    ).with(
        mapOf(
            2 to listOf(
                "Her takım aynı sorunu yaşıyordu.", "Kimse <a id=\"0\">tasarımı</a> açıklayamıyordu.",
                "<code>git</code> ile yazıya döktüm ve <b>her şey değişti</b>.",
            ),
        ),
        bilingual = true,
    )

    @Test
    fun ikiDilli() {
        show(ReaderTheme.LIGHT) {
            ReaderContent(ReaderState(ReaderPhase.Reading, bilingual), Settings(bilingual = true), ReaderActions())
        }
        rule.onNodeWithText("Nobody could explain the design.").assertExists()
        rule.onNodeWithText("Kimse tasarımı açıklayamıyordu.").assertExists()
        rule.onNodeWithText("Orijinal").assertDoesNotExist()
        shoot("iki-dilli")
    }

    @Test
    fun ikiDilliKoyu() {
        val settings = Settings(theme = ReaderTheme.DARK, bilingual = true, translationColor = TranslationColor.ORANGE)
        show(ReaderTheme.DARK) { ReaderContent(ReaderState(ReaderPhase.Reading, bilingual), settings, ReaderActions()) }
        shoot("iki-dilli-koyu")
    }

    @Test
    fun ikiDilliAyarlari() {
        var settings by mutableStateOf(Settings())
        show(ReaderTheme.LIGHT) {
            SettingsScreen(settings, ModelState.MISSING, "1.0.1", null, { settings = it(settings) }, {}, {}, {}, {}, {}, {}, {})
        }
        rule.onNodeWithText("Küçük alışkanlıklar her şeyi değiştirir.").assertDoesNotExist()
        rule.onNodeWithText("Cümle cümle iki dilli").performClick()
        rule.onNodeWithContentDescription("Mor").performScrollTo().performClick()
        assertEquals(Settings(bilingual = true, translationColor = TranslationColor.PURPLE), settings)
        rule.onNodeWithText("Küçük alışkanlıklar her şeyi değiştirir.").assertExists()
        shoot("iki-dilli-ayarlar")
    }

    @Test
    fun okuyucuKoyuVeHata() {
        show(ReaderTheme.DARK) {
            ReaderContent(
                ReaderState(ReaderPhase.Reading, sample, error = ReaderError.TRANSLATION),
                Settings(serif = false, textScale = 1.2f), ReaderActions(),
            )
        }
        shoot("okuyucu-koyu")
    }

    @Test
    fun okuyucuSepyaKilitli() {
        val short = sample.copy(blocks = sample.blocks.take(4), translations = sample.translations.take(4), locked = true)
        show(ReaderTheme.SEPIA) { ReaderContent(ReaderState(ReaderPhase.Reading, short), Settings(), ReaderActions()) }
        shoot("okuyucu-sepya")
    }

    @Test
    fun liste() {
        val items = listOf(
            ArticleSummary("a", "https://a", title = "Çoğu Geliştirici Neden Sistem Tasarımında Başarısız Oluyor?", author = "Ada Lovelace", minutes = 6, image = "https://x/y.png", progress = 0.44f),
            ArticleSummary("b", "https://b", title = "Kotlin eşyordamlarına yeni bir bakış", author = "Grace Hopper", minutes = 11),
        )
        show(ReaderTheme.LIGHT) { HomeScreen(items, Update("1.0.12", "https://x"), {}, {}, {}, {}) }
        shoot("liste")
    }

    @Test
    fun ilkAcilis() {
        show(ReaderTheme.LIGHT) { HomeScreen(emptyList(), null, {}, {}, {}, {}) }
        shoot("ilk-acilis")
    }

    @Test
    fun ayarlar() {
        show(ReaderTheme.LIGHT) {
            SettingsScreen(Settings(), ModelState.MISSING, "1.0.1", null, {}, {}, {}, {}, {}, {}, {}, {})
        }
        shoot("ayarlar")
    }
}
