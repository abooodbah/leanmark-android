package io.github.abooodbah.leanmark

import android.content.pm.ActivityInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Code colours from desktop LeanMark 0.12.0: fenced code that names a
 * language is coloured with the highlight.js that ships in the app, in all
 * five themes, and the page loads it only for a document with such a block.
 * code.md is the desktop's own fixture.
 */
@RunWith(AndroidJUnit4::class)
class CodeColourTest {

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
    }

    @Test
    fun taggedCodeIsColouredAndEverythingElseStaysPlain() = Reader.open("code.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Reader.waitFor(scenario, CODE_READY)
        val blocks = JSONArray(Reader.js(scenario, BLOCKS) as String)
        val byLanguage = (0 until blocks.length()).map { blocks.getJSONObject(it) }.associateBy { it.getString("language") }
        assertEquals(6, blocks.length())
        val js = byLanguage.getValue("js")
        for (kind in listOf("hljs-keyword", "hljs-string", "hljs-comment")) {
            assertTrue("js has $kind: $js", kind in kinds(js))
        }
        assertTrue("python has keywords", "hljs-keyword" in kinds(byLanguage.getValue("python")))
        assertTrue("sh is coloured", kinds(byLanguage.getValue("sh")).isNotEmpty())
        assertEquals("an unknown language stays plain", emptyList<String>(), kinds(byLanguage.getValue("nosuchlanguage")))
        assertEquals("an untagged block stays plain", emptyList<String>(), kinds(byLanguage.getValue("")))
        // Colours change nothing in the text, and code that looks like HTML stays text.
        assertEquals("function greet(name) {\n  // Say hello.\n  return \"Hello, \" + name + 42;\n}\n", js.getString("text"))
        assertEquals(
            "<script>alert(\"x\")</script>\n<img src=x onerror=alert(1)>\n",
            byLanguage.getValue("html").getString("text"),
        )
        assertEquals(0L, (Reader.js(scenario, "document.querySelectorAll('#article script, #article img, #article pre code *:not(span)').length") as Number).toLong())
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
        assertEquals("", Reader.js(scenario, Offline.OTHER_ORIGINS))
    }

    @Test
    fun eachThemeGivesKeywordsStringsAndCommentsTheirOwnColours() = Reader.open("code.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Reader.waitFor(scenario, CODE_READY)
        val seen = mutableListOf<String>()
        Themes.each(scenario) { theme ->
            seen += theme
            val look = JSONObject(Reader.js(scenario, TOKEN_COLOURS) as String)
            val text = look.getString("text")
            val colours = listOf("keyword", "string", "comment", "number").map { look.getString(it) }
            assertEquals("$theme: $look", colours.size, colours.toSet().size)
            for (colour in colours) assertNotEquals("$theme: $look", text, colour)
        }
        assertEquals(Themes.ORDER, seen)
    }

    @Test
    fun aLargeDocumentIsColouredAndKeepsScrollingAndRotating() = Reader.open("large.md").use { scenario ->
        Reader.waitForDocument(scenario, timeoutMs = 90_000)
        Reader.waitFor(scenario, CODE_READY, timeoutMs = 90_000)
        val coloured = (Reader.js(scenario, "document.querySelectorAll('#article pre code.hljs').length") as Number).toLong()
        assertEquals("every sh and bash block of the repeated files", taggedShellBlocksInLargeMd(), coloured)
        Reader.scrollDownByTouch(scenario)
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
        assertEquals(coloured, (Reader.js(scenario, "document.querySelectorAll('#article pre code.hljs').length") as Number).toLong())
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        Reader.waitFor(scenario, "window.innerWidth < window.innerHeight")
        // The repeated files' own pictures are refused, as every local image is.
        assertEquals(emptyList<String>(), Offline.blockedPageFiles(scenario))
    }

    @Test
    fun aDocumentWithoutTaggedCodeDoesNotLoadHighlightJs() = Reader.open("simple.md").use { scenario ->
        Reader.waitForDocument(scenario)
        assertEquals(false, Reader.js(scenario, "!!window.hljs || !!document.querySelector('script[src*=highlight]')"))
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
        assertEquals("", Reader.js(scenario, Offline.OTHER_ORIGINS))
    }

    /**
     * large.md repeats the files in assets/real until it reaches
     * FixtureProvider.LARGE_BYTES. Their sh and bash blocks are coloured;
     * their powershell blocks stay plain, since highlight.js's common build
     * has no PowerShell (a known gap on the desktop too).
     */
    private fun taggedShellBlocksInLargeMd(): Long {
        val assets = Reader.instrumentation.context.assets
        val texts = assets.list("real")!!.map { name -> assets.open("real/$name").use { it.readBytes() } }
        val cycle = texts.sumOf { it.size + 2L }
        val cycles = (FixtureProvider.LARGE_BYTES + cycle - 1) / cycle
        // Backtick and tilde fences, some indented in lists.
        val fence = Regex("(?m)^[ \\t]*(```|~~~)(sh|bash)[ \\t]*$")
        return cycles * texts.sumOf { fence.findAll(String(it, Charsets.UTF_8)).count() }
    }

    private fun kinds(block: JSONObject): List<String> {
        val array = block.getJSONArray("kinds")
        return (0 until array.length()).map { array.getString(it) }
    }

    private companion object {
        const val CODE_READY = "document.documentElement.dataset.codeState === 'ready'"

        const val BLOCKS = """JSON.stringify(Array.prototype.map.call(
            document.querySelectorAll('#article pre > code'),
            function (code) {
              var kinds = {};
              Array.prototype.forEach.call(code.querySelectorAll('span'), function (span) {
                kinds[span.className] = true;
              });
              return {
                language: (/language-(\S+)/.exec(code.className) || [])[1] || '',
                text: code.textContent,
                kinds: Object.keys(kinds).sort()
              };
            }))"""

        /** The colour of each kind of token in the first block, and of plain code. */
        const val TOKEN_COLOURS = """(function () {
            var code = document.querySelector('#article pre > code');
            var look = { text: getComputedStyle(code).color };
            [['keyword', 'hljs-keyword'], ['string', 'hljs-string'],
             ['comment', 'hljs-comment'], ['number', 'hljs-number']].forEach(function (pair) {
              var probe = document.createElement('span');
              probe.className = pair[1];
              probe.textContent = 'x';
              code.appendChild(probe);
              look[pair[0]] = getComputedStyle(probe).color;
              code.removeChild(probe);
            });
            return JSON.stringify(look);
          })()"""
    }
}

/** Steps through the five themes with the theme button, as a reader does. */
object Themes {
    val ORDER = listOf("system", "light", "dark", "dim", "dusk")

    private const val CURRENT = "document.documentElement.dataset.theme || 'system'"

    fun each(scenario: ActivityScenario<MainActivity>, check: (String) -> Unit) {
        assertEquals("the page starts in System", "system", Reader.js(scenario, CURRENT))
        for ((index, theme) in ORDER.withIndex()) {
            Reader.waitFor(scenario, "($CURRENT) === '$theme'")
            check(theme)
            if (index < ORDER.lastIndex) Reader.js(scenario, "document.getElementById('themeButton').click()")
        }
    }
}
