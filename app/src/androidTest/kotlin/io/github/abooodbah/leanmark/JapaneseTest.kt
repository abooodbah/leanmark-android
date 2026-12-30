package io.github.abooodbah.leanmark

import android.annotation.TargetApi
import android.app.LocaleManager
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.LocaleList
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Japanese interface from desktop LeanMark 0.9.0, beside the Chinese
 * one. The reader page uses the desktop's ja tables; the app's own messages
 * come from values-ja. The Language choice is System, English, 简体中文 and
 * 日本語, saved as "ja". Files open through ACTION_VIEW with a content:// URI.
 * The emulators run in English (en-US).
 */
@RunWith(AndroidJUnit4::class)
class JapaneseTest {
    private val prefs get() = Reader.context.getSharedPreferences("reader", 0)

    @Before
    @After
    fun startFromDefaults() {
        prefs.edit().clear().commit()
        if (Build.VERSION.SDK_INT >= 33) setAppLanguage(LocaleList.getEmptyLocaleList())
    }

    @Test
    fun theSheetOffersTheLanguagesInTheDesktopsOrder() = Reader.open("simple.md").use { scenario ->
        Reader.waitForDocument(scenario)
        openSheet(scenario)
        assertEquals(
            "system:System|en:English|zh-CN:简体中文|ja:日本語|ru:Русский",
            Reader.js(
                scenario,
                "Array.prototype.map.call(document.querySelectorAll('input[name=settings-language]'), function (input) {" +
                    " return input.value + ':' + input.parentNode.textContent.trim(); }).join('|')",
            ),
        )
    }

    @Test
    fun choosingJapaneseTranslatesThePageAndIsSaved() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        openSheet(scenario)
        Reader.js(scenario, "document.querySelector('input[name=settings-language][value=ja]').click()")
        Reader.waitFor(scenario, "document.documentElement.lang === 'ja'")
        waitForSaved("language", "ja")
        Reader.waitFor(scenario, "document.getElementById('settingsButton').getAttribute('aria-label') === '設定'")
        assertEquals(JAPANESE, Reader.js(scenario, LABELS))
        assertEquals("言語", Reader.text(scenario, "#languageGroup legend"))
        assertEquals("システム", Reader.text(scenario, "#languageGroup [data-i18n='language.system']"))
        assertEquals("ja", Reader.js(scenario, CHECKED_LANGUAGE))
        // The app's own strings follow at once.
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (appString(scenario, R.string.open_before_copying) != OPEN_FIRST && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(50)
        }
        assertEquals(OPEN_FIRST, appString(scenario, R.string.open_before_copying))
        assertEquals("no desktop translation", "This device has no file picker.", appString(scenario, R.string.no_file_picker))
    }

    @Test
    fun aSavedJapaneseIsUsedFromTheFirstPaintAndKeptThroughScrollAndRotation() {
        prefs.edit().putString("language", "ja").commit()
        Reader.open("showcase.md").use { scenario ->
            Reader.waitForDocument(scenario)
            assertTrue(pageUrl(scenario), pageUrl(scenario).endsWith("/reader.html?lang=ja"))
            assertEquals("ja", Reader.js(scenario, "document.documentElement.lang"))
            assertEquals(JAPANESE, Reader.js(scenario, LABELS))
            assertEquals(OPEN_FIRST, appString(scenario, R.string.open_before_copying))
            Reader.scrollDownByTouch(scenario)
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
            assertEquals(JAPANESE, Reader.js(scenario, LABELS))
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            Reader.waitFor(scenario, "window.innerWidth < window.innerHeight")
            assertEquals(JAPANESE, Reader.js(scenario, LABELS))
            openSheet(scenario)
            assertEquals("ja", Reader.js(scenario, CHECKED_LANGUAGE))
        }
    }

    @Test
    fun aFileOverTheLimitIsRefusedInJapanese() {
        prefs.edit().putString("language", "ja").commit()
        Reader.open("huge.md").use { scenario ->
            Reader.waitForError(scenario)
            assertEquals("このドキュメントを開けませんでした。", Reader.text(scenario, "#stateTitle"))
            assertEquals(
                "このファイルは LeanMark の安全上限 32 MB を超えています。元のテキストを確認するには、エディターで開いてください。",
                Reader.text(scenario, "#stateMessage"),
            )
        }
    }

    @Test
    fun aCorruptFileGetsTheCoresMessageInJapanese() {
        prefs.edit().putString("language", "ja").commit()
        Reader.open("legacy-encoding.md").use { scenario ->
            Reader.waitForError(scenario)
            assertEquals(
                "このファイルは有効な UTF-8 ではありません。UTF-8 に変換してから、もう一度開いてください。",
                Reader.text(scenario, "#stateMessage"),
            )
            assertEquals("legacy-encoding.md", Reader.text(scenario, "#fileName"))
        }
    }

    @Test
    fun theSystemSettingFollowsAJapaneseAppLanguage() {
        assumeTrue("per-app languages need Android 13", Build.VERSION.SDK_INT >= 33)
        setAppLanguage(LocaleList.forLanguageTags("ja-JP"))
        Reader.open("simple.md").use { scenario ->
            Reader.waitForDocument(scenario)
            assertEquals("ja", Reader.js(scenario, "document.documentElement.lang"))
            assertTrue(pageUrl(scenario), pageUrl(scenario).endsWith("?lang=ja"))
            assertEquals(OPEN_FIRST, appString(scenario, R.string.open_before_copying))
            openSheet(scenario)
            assertEquals("system", Reader.js(scenario, CHECKED_LANGUAGE))
        }
        assertNull(prefs.getString("language", null))
    }

    private fun appString(scenario: ActivityScenario<MainActivity>, id: Int): String {
        var text = ""
        scenario.onActivity { text = it.stringsForTest.getString(id) }
        return text
    }

    @TargetApi(33)
    private fun setAppLanguage(locales: LocaleList) {
        val manager = Reader.context.getSystemService(LocaleManager::class.java)
        manager.applicationLocales = locales
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (manager.applicationLocales != locales && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        Reader.instrumentation.waitForIdleSync()
    }

    private fun pageUrl(scenario: ActivityScenario<MainActivity>): String {
        var url: String? = null
        scenario.onActivity { url = it.webViewForTest?.url }
        return url.orEmpty()
    }

    private fun openSheet(scenario: ActivityScenario<MainActivity>) {
        Reader.js(scenario, "document.getElementById('settingsButton').click()")
        Reader.waitFor(scenario, "!document.getElementById('settingsPanel').hidden")
    }

    private fun waitForSaved(key: String, value: String) {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (prefs.getString(key, null) != value && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        assertEquals(value, prefs.getString(key, null))
    }

    private companion object {
        /** As in LanguageTest: the toolbar's and the outline button's labels. */
        const val LABELS = """[
            document.getElementById('findInput').placeholder,
            document.getElementById('copyButton').textContent.trim(),
            document.getElementById('openButton').textContent.trim(),
            document.getElementById('settingsButton').getAttribute('aria-label'),
            document.getElementById('settingsButton').title,
            document.getElementById('settingsTitle').textContent,
            document.getElementById('outlineButton').getAttribute('aria-label')
          ].join('|')"""

        // From the desktop's ja table in reader.js.
        const val JAPANESE = "検索|コピー|開く|設定|設定|設定|このページの内容"

        const val CHECKED_LANGUAGE =
            "(document.querySelector('input[name=settings-language]:checked') || {}).value || ''"

        const val OPEN_FIRST = "コピーする前にドキュメントを開いてください。"
    }
}
