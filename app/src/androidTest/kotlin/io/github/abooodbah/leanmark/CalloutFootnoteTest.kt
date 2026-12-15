package io.github.abooodbah.leanmark

import android.content.pm.ActivityInfo
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GitHub callouts and footnotes from desktop LeanMark 0.12.0, with the
 * desktop's own fixtures and the expectations of its browser test
 * (tests/Invoke-ReaderBrowserSmoke.mjs), here with the core and the page as
 * they run on the phone.
 */
@RunWith(AndroidJUnit4::class)
class CalloutFootnoteTest {

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
    }

    @Test
    fun calloutsShowWithATitleAndAnIconAndOtherQuotesStayQuotes() = Reader.open("callouts.md").use { scenario ->
        Reader.waitForDocument(scenario)
        val callouts = JSONArray(Reader.js(scenario, CALLOUTS) as String)
        val expected = listOf(
            listOf("markdown-alert markdown-alert-note", "Note", "P:Useful information."),
            listOf("markdown-alert markdown-alert-tip", "Tip", "P:Lower case, trailing spaces."),
            listOf("markdown-alert markdown-alert-important", "Important", "P:Second paragraph."),
            listOf("markdown-alert markdown-alert-warning", "Warning", "UL:a list"),
            listOf("markdown-alert markdown-alert-caution", "Caution", "P:Mixed case."),
            listOf("markdown-alert markdown-alert-note", "Note", "P:escaped"),
        )
        assertEquals(callouts.toString(), expected.size, callouts.length())
        for ((index, want) in expected.withIndex()) {
            val got = callouts.getJSONObject(index)
            assertEquals(got.toString(), want, listOf(got.getString("kind"), got.getString("title"), got.getString("body")))
            assertTrue("a top-level quote: $got", got.getBoolean("topLevel"))
            assertTrue("an icon hidden from screen readers: $got", got.getBoolean("icon"))
        }
        assertEquals(
            listOf(
                "[!NOTE] same line", "[!NOTE]", "[!INFO] unknown", "[!TIP] in a list",
                "[!TIP] nested", "[!TIP] nested", "Plain [!NOTE]", "[!NOTE]bold on the marker line",
            ).toString(),
            Reader.js(scenario, QUOTES),
        )
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
    }

    @Test
    fun eachCalloutKindHasItsOwnColourInEveryTheme() = Reader.open("callouts.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Themes.each(scenario) { theme ->
            val boxes = JSONArray(Reader.js(scenario, CALLOUT_COLOURS) as String)
            val rules = (0 until 5).map { boxes.getJSONObject(it) }
            assertEquals("$theme: $boxes", 5, rules.map { it.getString("rule") }.toSet().size)
            for (box in rules) {
                assertEquals("$theme: the title takes the rule's colour: $box", box.getString("rule"), box.getString("title"))
                assertTrue("$theme: a visible rule: $box", box.getDouble("width") >= 3)
            }
        }
    }

    @Test
    fun calloutsStayThroughRotation() = Reader.open("callouts.md").use { scenario ->
        Reader.waitForDocument(scenario)
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
        assertEquals(6L, (Reader.js(scenario, "document.querySelectorAll('#article .markdown-alert').length") as Number).toLong())
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        Reader.waitFor(scenario, "window.innerWidth < window.innerHeight")
        assertEquals(6L, (Reader.js(scenario, "document.querySelectorAll('#article .markdown-alert').length") as Number).toLong())
    }

    @Test
    fun footnotesAreNumberedAndListedAtTheEnd() = Reader.open("footnotes.md").use { scenario ->
        Reader.waitForDocument(scenario)
        val notes = JSONObject(Reader.js(scenario, FOOTNOTES) as String)
        assertEquals(
            """[["1","#fn:1","fnref:1"],["2","#fn:2","fnref:2"],["1","#fn:1","fnref:1:2"],["3","#fn:3","fnref:3"]]""",
            notes.getJSONArray("references").toString(),
        )
        assertTrue(notes.toString(), notes.getString("paragraph").contains("A missing one[^zz] stays text"))
        assertEquals("[^1]", notes.getString("code"))
        assertTrue("the notes come last", notes.getBoolean("last"))
        assertEquals(
            """[["fn:1","First note with bold. ↩ ↩2"],["fn:2","https:\/\/example.com ↩"],["fn:3","Source x[^y]: not a definition ↩"]]""",
            notes.getJSONArray("notes").toString(),
        )
        assertEquals("an unused note is left out", false, notes.getBoolean("unused"))
        assertEquals("the notes add no heading, so section copy keeps its count", 1, notes.getInt("headings"))
    }

    @Test
    fun aReferenceScrollsToItsNoteAndTheBackLinkReturns() = Reader.open("footnotes.md").use { scenario ->
        Reader.waitForDocument(scenario)
        // Room above, between and below, so both ends can scroll under the toolbar.
        Reader.js(scenario, SPACERS)
        // The tap comes two frames later, as a reader's would. Clicked at once,
        // WebView 69 could place the note by the layout before the spacers,
        // where the page was too short to scroll.
        Reader.js(
            scenario,
            "requestAnimationFrame(function () { requestAnimationFrame(function () { " +
                "document.getElementById('fnref:3').click(); }); }); true",
        )
        waitUntilPlaced(scenario, "fn:3")
        Reader.js(scenario, "document.getElementById('fn:3').querySelector('a.footnote-backref').click()")
        waitUntilPlaced(scenario, "fnref:3")
        // The links stay in the page: nothing is refused and no other app is asked.
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
        assertEquals("", Reader.text(scenario, "#statusToast").orEmpty())
    }

    /** Waits until element [id] has stopped below the toolbar and in view; a failure says where it is. */
    private fun waitUntilPlaced(scenario: ActivityScenario<MainActivity>, id: String) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        var look = JSONObject()
        while (SystemClock.uptimeMillis() < deadline) {
            look = JSONObject(Reader.js(scenario, where(id)) as String)
            if (look.getBoolean("placed")) return
            SystemClock.sleep(100)
        }
        fail("$id is not in view below the toolbar: $look")
    }

    private fun where(id: String) = """(function () {
        var box = document.getElementById('$id').getBoundingClientRect();
        var toolbar = document.querySelector('.chrome').getBoundingClientRect().bottom;
        var still = window.__lastY === window.scrollY;
        window.__lastY = window.scrollY;
        return JSON.stringify({
          placed: still && box.top >= toolbar - 1 && box.bottom <= window.innerHeight + 1,
          top: box.top, bottom: box.bottom, toolbar: toolbar, scrollY: window.scrollY,
          height: window.innerHeight, hash: location.hash
        });
      })()"""

    private companion object {
        const val CALLOUTS = """JSON.stringify(Array.prototype.map.call(
            document.querySelectorAll('#article .markdown-alert'),
            function (box) {
              var title = box.querySelector(':scope > .markdown-alert-title');
              var icon = title && title.querySelector('svg');
              return {
                kind: box.className,
                topLevel: box.parentElement === document.getElementById('article'),
                title: title ? title.textContent : '',
                icon: !!icon && icon.getAttribute('aria-hidden') === 'true' && !!icon.querySelector('path'),
                body: Array.prototype.slice.call(box.children, 1).map(function (child) {
                  return child.tagName + ':' + child.textContent.trim();
                }).join('|')
              };
            }))"""

        const val QUOTES = """'[' + Array.prototype.map.call(
            document.querySelectorAll('#article blockquote'),
            function (quote) { return quote.textContent.replace(/\s+/g, ' ').trim(); }).join(', ') + ']'"""

        const val CALLOUT_COLOURS = """JSON.stringify(Array.prototype.slice.call(
            document.querySelectorAll('#article .markdown-alert'), 0, 5).map(function (box) {
              var style = getComputedStyle(box);
              return {
                rule: style.borderLeftColor,
                width: parseFloat(style.borderLeftWidth),
                title: getComputedStyle(box.querySelector('.markdown-alert-title')).color
              };
            }))"""

        const val FOOTNOTES = """(function () {
            var article = document.getElementById('article');
            var section = article.querySelector('section.footnotes');
            return JSON.stringify({
              references: Array.prototype.map.call(article.querySelectorAll('sup > a.footnote-ref'), function (a) {
                return [a.textContent, a.getAttribute('href'), a.id];
              }),
              paragraph: article.querySelector('p').textContent,
              code: article.querySelector('p code').textContent,
              last: !!section && article.lastElementChild === section,
              notes: section ? Array.prototype.map.call(section.querySelectorAll('ol > li'), function (li) {
                return [li.id, li.textContent];
              }) : [],
              unused: article.textContent.indexOf('Never referenced') >= 0,
              headings: article.querySelectorAll('h1, h2, h3, h4, h5, h6').length
            });
          })()"""

        const val SPACERS = """(function () {
            var article = document.getElementById('article');
            function spacer() {
              var block = document.createElement('div');
              block.style.height = '3000px';
              return block;
            }
            article.insertBefore(spacer(), article.firstChild);
            article.insertBefore(spacer(), article.querySelector('section.footnotes'));
            article.appendChild(spacer());
            // Reading the height lays the page out now, with the spacers.
            return article.offsetHeight > 0;
          })()"""
    }
}
