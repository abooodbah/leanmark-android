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
 * The Russian interface from desktop LeanMark 0.13.0. The reader page uses
 * the desktop's ru tables; the app's own messages come from values-ru. The
 * choice is saved as "ru". Files open through ACTION_VIEW with a content:// URI.
 * The emulators run in English (en-US).
 */
@RunWith(AndroidJUnit4::class)
class RussianTest {
    private val prefs get() = Reader.context.getSharedPreferences("reader", 0)

    @Before
    @After
    fun startFromDefaults() {
        prefs.edit().clear().commit()
        if (Build.VERSION.SDK_INT >= 33) setAppLanguage(LocaleList.getEmptyLocaleList())
    }

    @Test
    fun choosingRussianTranslatesThePageAndIsSaved() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        openSheet(scenario)
        Reader.js(scenario, "document.querySelector('input[name=settings-language][value=ru]').click()")
        Reader.waitFor(scenario, "document.documentElement.lang === 'ru'")
        waitForSaved("language", "ru")
        Reader.waitFor(scenario, "document.getElementById('settingsButton').getAttribute('aria-label') === 'Настройки'")
        assertEquals(RUSSIAN, Reader.js(scenario, LABELS))
        assertEquals("Язык", Reader.text(scenario, "#languageGroup legend"))
        assertEquals("Как в системе", Reader.text(scenario, "#languageGroup [data-i18n='language.system']"))
        assertEquals("ru", Reader.js(scenario, CHECKED_LANGUAGE))
        // The app's own strings follow at once.
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (appString(scenario, R.string.open_before_copying) != OPEN_FIRST && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(50)
        }
        assertEquals(OPEN_FIRST, appString(scenario, R.string.open_before_copying))
        assertEquals("no desktop translation", "This device has no file picker.", appString(scenario, R.string.no_file_picker))
    }

    @Test
    fun aSavedRussianIsUsedFromTheFirstPaintAndKeptThroughScrollAndRotation() {
        prefs.edit().putString("language", "ru").commit()
        Reader.open("showcase.md").use { scenario ->
            Reader.waitForDocument(scenario)
            assertTrue(pageUrl(scenario), pageUrl(scenario).endsWith("/reader.html?lang=ru"))
            assertEquals("ru", Reader.js(scenario, "document.documentElement.lang"))
            assertEquals(RUSSIAN, Reader.js(scenario, LABELS))
            assertEquals(OPEN_FIRST, appString(scenario, R.string.open_before_copying))
            Reader.scrollDownByTouch(scenario)
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
            assertEquals(RUSSIAN, Reader.js(scenario, LABELS))
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            Reader.waitFor(scenario, "window.innerWidth < window.innerHeight")
            assertEquals(RUSSIAN, Reader.js(scenario, LABELS))
            openSheet(scenario)
            assertEquals("ru", Reader.js(scenario, CHECKED_LANGUAGE))
        }
    }

    @Test
    fun aFileOverTheLimitIsRefusedInRussian() {
        prefs.edit().putString("language", "ru").commit()
        Reader.open("huge.md").use { scenario ->
            Reader.waitForError(scenario)
            assertEquals("Не удалось открыть этот документ.", Reader.text(scenario, "#stateTitle"))
            assertEquals(
                "Этот файл больше предела безопасности LeanMark в 32 MB. Чтобы посмотреть исходный текст, откройте его в редакторе.",
                Reader.text(scenario, "#stateMessage"),
            )
        }
    }

    @Test
    fun aCorruptFileGetsTheCoresMessageInRussian() {
        prefs.edit().putString("language", "ru").commit()
        Reader.open("legacy-encoding.md").use { scenario ->
            Reader.waitForError(scenario)
            assertEquals(
                "Этот файл не в кодировке UTF-8. Преобразуйте его в UTF-8 и откройте снова.",
                Reader.text(scenario, "#stateMessage"),
            )
            assertEquals("legacy-encoding.md", Reader.text(scenario, "#fileName"))
        }
    }

    @Test
    fun theSystemSettingFollowsARussianAppLanguage() {
        assumeTrue("per-app languages need Android 13", Build.VERSION.SDK_INT >= 33)
        setAppLanguage(LocaleList.forLanguageTags("ru-RU"))
        Reader.open("simple.md").use { scenario ->
            Reader.waitForDocument(scenario)
            assertEquals("ru", Reader.js(scenario, "document.documentElement.lang"))
            assertTrue(pageUrl(scenario), pageUrl(scenario).endsWith("?lang=ru"))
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

        // From the desktop's ru table in reader.js.
        const val RUSSIAN = "Найти|Копировать|Открыть|Настройки|Настройки|Настройки|На этой странице"

        const val CHECKED_LANGUAGE =
            "(document.querySelector('input[name=settings-language]:checked') || {}).value || ''"

        const val OPEN_FIRST = "Откройте документ, прежде чем копировать."
    }
}
