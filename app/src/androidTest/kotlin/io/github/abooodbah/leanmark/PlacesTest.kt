package io.github.abooodbah.leanmark

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A file opens where the reader stopped (docs/reading-positions.md). The
 * rules for finding a place in an edited file are the desktop's and are
 * checked there in a browser; these tests cover what the app adds: the key,
 * the store, saving when the app is left, and the button in the sheet.
 */
@RunWith(AndroidJUnit4::class)
class PlacesTest {
    private val store get() = Reader.places

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
        store.deleteRecursively()
    }

    @Test
    fun aFileOpensWhereItWasLeft() {
        val left = readOn()
        open(NAME).use { scenario ->
            waitForPage(scenario)
            waitForText(scenario, left)
        }
    }

    @Test
    fun theStoreHoldsHashesAndNumbersOnly() {
        readOn()
        val lines = store.readText().trimEnd('\n').split('\n')
        assertEquals(1, lines.size)
        assertTrue(
            lines[0],
            Regex("[0-9a-f]{16}\tv1;(0|[0-9a-f]{8});\\d+;\\d+;\\d+;\\d+;(0|[0-9a-f]{8});\\d+\t\\d+").matches(lines[0]),
        )
    }

    @Test
    fun leavingTheAppSavesAtOnce() {
        open(NAME).use { scenario ->
            waitForPage(scenario)
            // The page saves a moment after scrolling stops. Without its
            // timers, only leaving the app is left to do it.
            Reader.js(scenario, "window.setTimeout = function () { return 0; }; window.scrollTo(0, 4000)")
            Reader.waitFor(scenario, "window.scrollY > 3000")
            SystemClock.sleep(1_000)
            assertFalse("nothing saved while reading", store.exists())
            scenario.moveToState(Lifecycle.State.STARTED) // onPause, no more
            waitForStore { it.isNotEmpty() }
        }
    }

    @Test
    fun theFileIsRecognisedThroughAnotherUri() {
        val left = readOn()
        open("shared/by/another/app/$NAME").use { scenario ->
            waitForPage(scenario)
            waitForText(scenario, left)
        }
    }

    @Test
    fun anEditedFileOpensAtTheSameText() {
        val left = readOn()
        open("long-outline-edited.md").use { scenario ->
            waitForPage(scenario)
            assertTrue(Reader.text(scenario, "#article").orEmpty().contains("Added at the top"))
            waitForText(scenario, left)
        }
    }

    @Test
    fun anotherFileWithTheSameNameOpensAtItsTop() {
        readOn()
        open("long-outline-other.md").use { scenario ->
            waitForPage(scenario)
            SystemClock.sleep(1_000)
            assertEquals("0", scrollY(scenario))
        }
    }

    @Test
    fun thePlaceHoldsAtAnotherTextSize() {
        val left = readOn()
        Reader.context.getSharedPreferences("reader", 0).edit().putFloat("zoom", 1.5f).commit()
        open(NAME).use { scenario ->
            waitForPage(scenario)
            waitForText(scenario, left)
        }
    }

    @Test
    fun goingBackToTheTopForgetsThePlace() {
        readOn()
        open(NAME).use { scenario ->
            waitForPage(scenario)
            Reader.waitFor(scenario, "window.scrollY > 1000")
            Reader.js(scenario, "window.scrollTo(0, 0)")
            waitForStore { it.isEmpty() }
        }
    }

    @Test
    fun theSheetForgetsAllPositions() {
        readOn()
        open(NAME).use { scenario ->
            waitForPage(scenario)
            Reader.waitFor(scenario, "window.scrollY > 1000")
            Reader.js(scenario, "document.getElementById('settingsButton').click()")
            Reader.waitFor(scenario, "!document.getElementById('settingsPanel').hidden")
            Reader.waitFor(
                scenario,
                "document.getElementById('clearPlaces') && document.getElementById('clearPlaces').offsetHeight >= 44",
                timeoutMs = 5_000,
            )
            Reader.js(scenario, "document.getElementById('clearPlaces').click()")
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (store.exists() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
            assertFalse("the store is gone", store.exists())
            Reader.waitFor(
                scenario,
                "document.getElementById('statusToast').textContent === 'LeanMark forgot all reading positions.'",
            )
        }
        assertFalse("closing the file saves nothing again", store.exists())
        open(NAME).use { scenario ->
            waitForPage(scenario)
            SystemClock.sleep(1_000)
            assertEquals("0", scrollY(scenario))
        }
    }

    @Test
    fun aDamagedStoreIsAnEmptyOne() {
        store.writeBytes(ByteArray(4_096) { (it * 37).toByte() })
        open(NAME).use { scenario ->
            waitForPage(scenario)
            assertEquals("0", scrollY(scenario))
        }
        val left = readOn()
        open(NAME).use { scenario ->
            waitForPage(scenario)
            waitForText(scenario, left)
        }
    }

    @Test
    fun aStoreThatCannotBeWrittenDoesNotStopReading() {
        assertTrue(store.mkdirs() && java.io.File(store, "in-the-way").createNewFile())
        open(NAME).use { scenario ->
            waitForPage(scenario)
            Reader.js(scenario, "window.scrollTo(0, 4000)")
            SystemClock.sleep(1_000)
            assertTrue(Reader.js(scenario, "window.scrollY > 3000") as Boolean)
        }
    }

    /**
     * The document, and two frames after it. The page scrolls to its first
     * position in the frame after it says it is ready, so a scroll before
     * that would be undone.
     */
    private fun waitForPage(scenario: ActivityScenario<MainActivity>) {
        Reader.waitForDocument(scenario)
        Reader.js(
            scenario,
            "window.settled = false; requestAnimationFrame(function () {" +
                " requestAnimationFrame(function () { window.settled = true; }); })",
        )
        Reader.waitFor(scenario, "window.settled")
    }

    private fun open(name: String): ActivityScenario<MainActivity> =
        ActivityScenario.launch(Reader.viewIntent(Uri.parse("content://${FixtureProvider.AUTHORITY}/$name"), keepPlaces = true))

    /** Reads on in the file, leaves it, and returns the text at the top of the screen. */
    private fun readOn(): String = open(NAME).use { scenario ->
        waitForPage(scenario)
        Reader.js(scenario, "window.scrollTo(0, 4000)")
        Reader.waitFor(scenario, "window.scrollY > 3000")
        waitForStore { Regex("[0-9a-f]{16}\tv1;").containsMatchIn(it) }
        Reader.js(scenario, TOP_TEXT) as String
    }

    private fun waitForText(scenario: ActivityScenario<MainActivity>, text: String) {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (Reader.js(scenario, TOP_TEXT) != text && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        assertEquals(text, Reader.js(scenario, TOP_TEXT))
        assertTrue("not at the top", Reader.js(scenario, "window.scrollY > 1000") as Boolean)
    }

    private fun waitForStore(done: (String) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5_000
        fun text() = if (store.isFile) store.readText(Charsets.ISO_8859_1) else ""
        while (!(store.isFile && done(text())) && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        assertTrue("the place is on disk; the store holds \"${text()}\"", store.isFile && done(text()))
    }

    private fun scrollY(scenario: ActivityScenario<MainActivity>): String =
        Reader.js(scenario, "String(Math.round(window.scrollY))") as String

    private companion object {
        const val NAME = "long-outline.md"

        /**
         * The first block below the toolbar, with the text its file has.
         * It is found by what is on screen: a WebView before version 128
         * gives the boxes of zoomed elements in unzoomed pixels.
         */
        const val TOP_TEXT = """(function () {
            var line = document.querySelector('.chrome').getBoundingClientRect().bottom;
            var article = document.getElementById('article');
            for (var y = line + 2; y < window.innerHeight; y += 2) {
              var node = document.elementFromPoint(window.innerWidth / 2, y);
              while (node && node.parentNode !== article) node = node.parentNode;
              if (node) return node.textContent.slice(0, 80);
            }
            return '';
          })()"""
    }
}
