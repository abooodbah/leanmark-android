package io.github.abooodbah.leanmark

import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The settings sheet names the running version, "LeanMark X.Y.Z", as desktop
 * LeanMark 0.10.0 does, in every language. The desktop's optional update
 * check is not offered: the app has no network permission and Google Play
 * updates it, so the Updates group and the update line stay hidden.
 */
@RunWith(AndroidJUnit4::class)
class VersionTest {

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
    }

    @Test
    fun theSheetNamesTheVersionAndOffersNoUpdateCheck() = Reader.open("simple.md").use { scenario ->
        Reader.waitForDocument(scenario)
        openSheet(scenario)
        assertEquals("LeanMark ${versionName()}", shownVersion(scenario))
        assertEquals(true, Reader.js(scenario, "document.getElementById('settingsUpdates').hidden"))
        assertEquals(true, Reader.js(scenario, "document.getElementById('updateBar').hidden"))
    }

    @Test
    fun theVersionStaysThroughRotationAndOnTheStartPage() {
        Reader.open("simple.md").use { scenario ->
            Reader.waitForDocument(scenario)
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
            openSheet(scenario)
            assertEquals("LeanMark ${versionName()}", shownVersion(scenario))
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Reader.waitFor(scenario, "!document.getElementById('statePane').hidden")
            openSheet(scenario)
            assertEquals("LeanMark ${versionName()}", shownVersion(scenario))
        }
    }

    @Test
    fun theVersionIsNamedTheSameInChineseAndJapanese() {
        for (language in listOf("zh-CN", "ja")) {
            Reader.context.getSharedPreferences("reader", 0).edit().putString("language", language).commit()
            Reader.open("simple.md").use { scenario ->
                Reader.waitForDocument(scenario)
                Reader.waitFor(scenario, "document.documentElement.lang === '$language'")
                openSheet(scenario)
                assertEquals(language, "LeanMark ${versionName()}", shownVersion(scenario))
            }
        }
    }

    @Test
    fun theVersionIsShownAfterALargeFileAndOnErrors() {
        Reader.open("large.md").use { scenario ->
            Reader.waitForDocument(scenario, timeoutMs = 90_000)
            Reader.scrollDownByTouch(scenario)
            openSheet(scenario)
            assertEquals("LeanMark ${versionName()}", shownVersion(scenario))
        }
        // A file over the size limit and a file that is not UTF-8 show an
        // error page; the sheet still names the version there.
        for (name in listOf("huge.md", "legacy-encoding.md")) {
            Reader.open(name).use { scenario ->
                Reader.waitForError(scenario)
                openSheet(scenario)
                assertEquals(name, "LeanMark ${versionName()}", shownVersion(scenario))
            }
        }
    }

    private fun versionName(): String =
        @Suppress("DEPRECATION")
        Reader.context.packageManager.getPackageInfo(Reader.context.packageName, 0).versionName!!

    /** The version line's text, once it is shown. */
    private fun shownVersion(scenario: ActivityScenario<MainActivity>): String? {
        Reader.waitFor(scenario, "!document.getElementById('settingsVersion').hidden", timeoutMs = 5_000)
        return Reader.text(scenario, "#settingsVersion")
    }

    private fun openSheet(scenario: ActivityScenario<MainActivity>) {
        Reader.js(scenario, "document.getElementById('settingsButton').click()")
        Reader.waitFor(scenario, "!document.getElementById('settingsPanel').hidden")
    }
}
