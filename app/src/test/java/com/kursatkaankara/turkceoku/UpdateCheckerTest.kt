package com.kursatkaankara.turkceoku

import com.kursatkaankara.turkceoku.data.Update
import com.kursatkaankara.turkceoku.data.UpdateChecker
import java.io.IOException
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    private val release = """{"tag_name":"v1.0.12","name":"x","assets":[
        {"name":"notlar.txt","browser_download_url":"https://e/n"},
        {"name":"TurkceOku.apk","browser_download_url":"https://e/a.apk"}]}"""

    @Test
    fun `yalnizca daha yeni surumu bildirir`() = runTest {
        MockWebServer().use { server ->
            server.start()
            fun checker(installed: Int) =
                UpdateChecker(OkHttpClient(), "ada/repo", installed, server.url("/").toString().trimEnd('/'))

            server.enqueue(MockResponse(body = release))
            assertEquals(Update("1.0.12", "https://e/a.apk"), checker(9).check())
            assertEquals("/repos/ada/repo/releases/latest", server.takeRequest().url.encodedPath)

            server.enqueue(MockResponse(body = release))
            assertNull(checker(12).check())

            server.enqueue(MockResponse(code = 404))
            assertNull(checker(1).check())

            server.enqueue(MockResponse(code = 403))
            assertTrue(runCatching { checker(1).check() }.exceptionOrNull() is IOException)
        }
    }
}
