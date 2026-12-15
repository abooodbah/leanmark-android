package io.github.abooodbah.leanmark

import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Math from desktop LeanMark 0.9.0: TeX between $...$ and $$...$$ is typeset
 * with the KaTeX files that ship in the app. The page loads KaTeX only for a
 * document with math, and every file comes from the app: a request for
 * anything else would be refused and recorded. math.md is the desktop's own
 * fixture.
 */
@RunWith(AndroidJUnit4::class)
class MathTest {

    @Test
    fun formulasAreTypesetWithTheFilesInTheApp() = Reader.open("math.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Reader.waitFor(scenario, MATH_READY)
        assertEquals(3L, count(scenario, "#article .katex"))
        assertEquals(1L, count(scenario, "#article .katex-display"))
        assertEquals(0L, count(scenario, "#article .katex-error"))
        // A price and code keep their dollar signs, as on GitHub.
        val text = Reader.text(scenario, "#article").orEmpty()
        assertTrue(text, text.contains("A price such as \$5 to \$10 stays text"))
        assertEquals("\$HOME", Reader.text(scenario, "#article code"))
        // KaTeX draws with its own fonts, which come from the app too.
        Reader.waitFor(scenario, KATEX_FONT_LOADED)
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
        assertEquals("", Reader.js(scenario, Offline.OTHER_ORIGINS))
    }

    @Test
    fun formulasStayTypesetThroughScrollingAndRotation() = Reader.open("math-long.md").use { scenario ->
        Reader.waitForDocument(scenario, timeoutMs = 60_000)
        Reader.waitFor(scenario, MATH_READY, timeoutMs = 60_000)
        val formulas = count(scenario, "#article .katex")
        assertTrue("$formulas formulas", formulas >= 300)
        Reader.scrollDownByTouch(scenario)
        assertEquals("a typeset formula is on screen after scrolling", true, Reader.js(scenario, FORMULA_ON_SCREEN))
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
        Reader.waitFor(scenario, FORMULA_ON_SCREEN)
        assertEquals(formulas, count(scenario, "#article .katex"))
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        Reader.waitFor(scenario, "window.innerWidth < window.innerHeight")
        Reader.waitFor(scenario, FORMULA_ON_SCREEN)
        assertEquals(0L, count(scenario, "#article .katex-error"))
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
    }

    @Test
    fun aDocumentWithoutMathDoesNotLoadKatex() = Reader.open("code.md").use { scenario ->
        // code.md has "$HOME" in a code block and code in colour, but no math.
        Reader.waitForDocument(scenario)
        assertEquals(false, Reader.js(scenario, KATEX_LOADED))
        // The page asks for nothing the app does not serve.
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
        assertEquals("", Reader.js(scenario, Offline.OTHER_ORIGINS))
    }

    @Test
    fun theShowcaseFormulaIsDrawnAndOnlyItsLocalPictureIsRefused() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Reader.waitFor(scenario, MATH_READY)
        assertEquals(1L, count(scenario, "#article .katex"))
        assertEquals(1L, count(scenario, "#article .katex-display"))
        assertEquals(0L, count(scenario, "#article .katex-error"))
        Reader.waitFor(scenario, KATEX_FONT_LOADED)
        // The page asks for nothing the app does not serve. The showcase's
        // picture of a file next to it is refused, as every local image is.
        assertEquals(listOf(ReaderAssets.ORIGIN + "/assets/local-architecture.svg"), Offline.blocked(scenario))
        assertEquals("", Reader.js(scenario, Offline.OTHER_ORIGINS))
    }

    @Test
    fun aFileThatIsNotUtf8GetsTheCoresMessage() = Reader.open("math-utf16.md").use { scenario ->
        Reader.waitForError(scenario)
        assertTrue(Reader.text(scenario, "#stateMessage").orEmpty().contains("not valid UTF-8"))
        assertEquals("math-utf16.md", Reader.text(scenario, "#fileName"))
        assertEquals(false, Reader.js(scenario, KATEX_LOADED))
    }

    @Test
    fun aFileOverTheLimitIsRefused() = Reader.open("math-huge.md").use { scenario ->
        Reader.waitForError(scenario)
        assertTrue(Reader.text(scenario, "#stateMessage").orEmpty().contains("32 MB safety limit"))
        assertEquals(false, Reader.js(scenario, KATEX_LOADED))
    }

    private fun count(scenario: ActivityScenario<MainActivity>, selector: String): Long =
        (Reader.js(scenario, "document.querySelectorAll(${Json.quote(selector)}).length") as Number).toLong()

    private companion object {
        const val MATH_READY = "document.documentElement.dataset.mathState === 'ready'"

        const val KATEX_LOADED = "!!window.katex || !!document.querySelector('script[src*=katex]')"

        const val KATEX_FONT_LOADED = """(function () {
            var loaded = false;
            document.fonts.forEach(function (face) {
              if (/KaTeX_Main/.test(face.family) && face.status === 'loaded') loaded = true;
            });
            return loaded;
          })()"""

        const val FORMULA_ON_SCREEN = """Array.prototype.some.call(
            document.querySelectorAll('#article .katex'),
            function (formula) {
              var box = formula.getBoundingClientRect();
              return box.width > 0 && box.top >= 0 && box.bottom <= window.innerHeight;
            })"""
    }
}

/** Checks that a page used only the app's own files. */
object Offline {
    /**
     * Every request the app refused, in order, apart from /favicon.ico: the
     * WebView asks for that on every page by itself, and it is refused too.
     */
    fun blocked(scenario: ActivityScenario<MainActivity>): List<String> {
        var list = emptyList<String>()
        scenario.onActivity { list = it.blockedRequests.toList() }
        return list.filter { it != ReaderAssets.ORIGIN + "/favicon.ico" }
    }

    /**
     * The refused requests for the page's own kind of files: scripts,
     * stylesheets and fonts. A document's local pictures are refused by
     * design and are not counted.
     */
    fun blockedPageFiles(scenario: ActivityScenario<MainActivity>): List<String> =
        blocked(scenario).filter { url ->
            val path = url.substringBefore('?')
            path.endsWith(".js") || path.endsWith(".css") || path.endsWith(".woff2") || "/vendor/" in path || "/fonts/" in path
        }

    /** Resources the page loaded from anywhere but the reader origin, joined by spaces. */
    const val OTHER_ORIGINS = """performance.getEntriesByType('resource')
        .map(function (entry) { return entry.name; })
        .filter(function (name) { return name.indexOf('https://reader.leanmark.invalid/') !== 0; })
        .join(' ')"""
}
