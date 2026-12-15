package io.github.abooodbah.leanmark

import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The copy button on code blocks from desktop LeanMark 0.12.0. The app
 * writes the clipboard, as for sections and as the desktop hosts do, so a
 * copy the clipboard refuses says so instead of "Copied". A finger tap on a
 * block shows its button, and a tap on the button copies the block's own
 * text, without the newline md4c ends it with. code.md is the desktop's
 * fixture; code-long-block.md is its first block again and again.
 */
@RunWith(AndroidJUnit4::class)
class CodeCopyTest {

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
    }

    @Test
    fun tappingABlockAndItsButtonPutsTheCodeOnTheClipboard() = Reader.open("code.md").use { scenario ->
        Reader.waitForDocument(scenario)
        Reader.waitFor(scenario, CODE_READY)
        emptyClipboard(scenario)
        val expected = firstBlockOfCodeMd()
        copyBlock(scenario, 0)
        assertEquals(expected, waitForClip(scenario, expected))
        assertEquals("the app wrote the clip", "Code", clipLabel(scenario))
        Reader.waitFor(scenario, "document.querySelector('#codeCopy .copy-code').dataset.copied === 'true'")
        assertEquals(emptyList<String>(), Offline.blocked(scenario))
    }

    @Test
    fun theButtonCopiesAfterScrollingAndRotating() = Reader.open("large.md").use { scenario ->
        Reader.waitForDocument(scenario, timeoutMs = 90_000)
        Reader.waitFor(scenario, CODE_READY, timeoutMs = 90_000)
        Reader.scrollDownByTouch(scenario)
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        Reader.waitFor(scenario, "window.innerWidth > window.innerHeight")
        try {
            emptyClipboard(scenario)
            waitUntilStill(scenario)
            val index = (Reader.js(scenario, BLOCK_IN_VIEW) as Number).toInt()
            waitUntilStill(scenario)
            val expected = Reader.js(
                scenario,
                "document.querySelectorAll('#article pre')[$index].querySelector('code').textContent.replace(/\\n$/, '')",
            ) as String
            copyBlock(scenario, index)
            assertEquals(expected, waitForClip(scenario, expected))
            assertEquals("Code", clipLabel(scenario))
        } finally {
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        }
    }

    @Test
    fun aBlockTooLargeForTheClipboardSaysItWasNotCopied() = Reader.open("code-long-block.md").use { scenario ->
        Reader.waitForDocument(scenario, timeoutMs = 90_000)
        expectRefusedCopy(scenario, "LeanMark could not copy to the clipboard.")
    }

    @Test
    fun theRefusalIsInTheChosenLanguage() {
        Reader.context.getSharedPreferences("reader", 0).edit().putString("language", "zh-CN").commit()
        Reader.open("code-long-block.md").use { scenario ->
            Reader.waitForDocument(scenario, timeoutMs = 90_000)
            expectRefusedCopy(scenario, "LeanMark 无法复制到剪贴板。")
        }
    }

    @Test
    fun theRefusalIsInJapaneseToo() {
        Reader.context.getSharedPreferences("reader", 0).edit().putString("language", "ja").commit()
        Reader.open("code-long-block.md").use { scenario ->
            Reader.waitForDocument(scenario, timeoutMs = 90_000)
            expectRefusedCopy(scenario, "LeanMark はクリップボードにコピーできませんでした。")
        }
    }

    /** The desktop's words for copy.failed, shown as the status; the button never says "Copied". */
    private fun expectRefusedCopy(scenario: ActivityScenario<MainActivity>, message: String) {
        emptyClipboard(scenario)
        copyBlock(scenario, 0)
        Reader.waitFor(scenario, "document.getElementById('statusToast').textContent === ${Json.quote(message)}")
        assertEquals(false, Reader.js(scenario, "'copied' in document.querySelector('#codeCopy .copy-code').dataset"))
        assertEquals("the clipboard keeps what it had", "", clip(scenario))
    }

    private fun firstBlockOfCodeMd(): String {
        val text = Reader.instrumentation.context.assets.open("fixtures/code.md").use { String(it.readBytes(), Charsets.UTF_8) }
        val start = text.indexOf("```js\n") + "```js\n".length
        return text.substring(start, text.indexOf("\n```", start))
    }

    /**
     * A tap near the top left of block [index], then a tap on the button it
     * shows. On the CI emulators the WebView now and then drops a tap, as it
     * drops a swipe (see Reader.scrollDownByTouch), so the block is tapped
     * up to three times, until its button shows.
     */
    private fun copyBlock(scenario: ActivityScenario<MainActivity>, index: Int) {
        for (attempt in 1..3) {
            tap(scenario, "document.querySelectorAll('#article pre')[$index]", dx = 24.0, dy = 24.0)
            if (becomes(scenario, BUTTON_SHOWN, timeoutMs = 5_000)) break
        }
        Reader.waitFor(scenario, BUTTON_SHOWN)
        tap(scenario, "document.querySelector('#codeCopy .copy-code')")
    }

    /** True once [condition] holds in the page, false if it does not within [timeoutMs]. */
    private fun becomes(scenario: ActivityScenario<MainActivity>, condition: String, timeoutMs: Long): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (Reader.js(scenario, "Boolean($condition)") == true) return true
            SystemClock.sleep(100)
        }
        return false
    }

    /**
     * A finger tap on [element], [dx] and [dy] CSS pixels into it, or on its
     * middle. The WebView turns it into the mouse events a page sees from a
     * tap, so the page shows the button as it would for a reader's finger.
     */
    private fun tap(scenario: ActivityScenario<MainActivity>, element: String, dx: Double? = null, dy: Double? = null) {
        val box = JSONObject(
            Reader.js(
                scenario,
                "(function () { var r = ($element).getBoundingClientRect(); return JSON.stringify(" +
                    "{left: r.left, top: r.top, width: r.width, height: r.height, ratio: window.devicePixelRatio}); })()",
            ) as String,
        )
        val view = Reader.webView(scenario)
        val location = IntArray(2)
        Reader.instrumentation.runOnMainSync { view.getLocationOnScreen(location) }
        val ratio = box.getDouble("ratio")
        val x = (location[0] + (box.getDouble("left") + (dx ?: (box.getDouble("width") / 2))) * ratio).toFloat()
        val y = (location[1] + (box.getDouble("top") + (dy ?: (box.getDouble("height") / 2))) * ratio).toFloat()
        var activity: MainActivity? = null
        scenario.onActivity { activity = it }
        val down = SystemClock.uptimeMillis()
        Focus.touch(activity!!, MotionEvent.ACTION_DOWN, down, down, x, y)
        Focus.touch(activity!!, MotionEvent.ACTION_UP, down, down + 60, x, y)
    }

    /**
     * Waits until the page has stopped moving: the same scroll position and
     * height for half a second. A swipe's fling and the new layout after a
     * rotation can still move the blocks, and a tap aimed at a moving block
     * lands on another one.
     */
    private fun waitUntilStill(scenario: ActivityScenario<MainActivity>) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        var last: Any? = null
        var same = 0
        while (SystemClock.uptimeMillis() < deadline) {
            val now = Reader.js(scenario, "window.scrollY + ',' + document.documentElement.scrollHeight + ',' + window.innerWidth")
            same = if (now == last) same + 1 else 0
            if (same >= 5) return
            last = now
            SystemClock.sleep(100)
        }
        fail("the page kept moving: $last")
    }

    private fun emptyClipboard(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity {
            it.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("test", ""))
        }
    }

    private fun clip(scenario: ActivityScenario<MainActivity>): String? {
        Focus.ensure()
        var text: String? = null
        scenario.onActivity {
            text = it.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()
        }
        return text
    }

    private fun clipLabel(scenario: ActivityScenario<MainActivity>): String? {
        Focus.ensure()
        var label: String? = null
        scenario.onActivity {
            label = it.getSystemService(ClipboardManager::class.java).primaryClipDescription?.label?.toString()
        }
        return label
    }

    private fun waitForClip(scenario: ActivityScenario<MainActivity>, expected: String): String? {
        var text: String? = null
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            text = clip(scenario)
            if (text == expected) break
            SystemClock.sleep(100)
        }
        return text
    }

    private companion object {
        const val CODE_READY = "document.documentElement.dataset.codeState === 'ready'"
        const val BUTTON_SHOWN = "document.getElementById('codeCopy').hasAttribute('data-shown')"

        /**
         * The first code block whose top is in the lower part of the view,
         * below the toolbar, with room for a tap; if none is, the next block
         * below is scrolled there.
         */
        const val BLOCK_IN_VIEW = """(function () {
            var blocks = Array.prototype.slice.call(document.querySelectorAll('#article pre'));
            var top = document.querySelector('.chrome').getBoundingClientRect().bottom + 16;
            var index = blocks.findIndex(function (pre) {
              var r = pre.getBoundingClientRect();
              return r.top >= top && r.top + 48 <= window.innerHeight;
            });
            if (index < 0) {
              index = blocks.findIndex(function (pre) { return pre.getBoundingClientRect().top >= top; });
              window.scrollBy(0, blocks[index].getBoundingClientRect().top - top);
            }
            return index;
          })()"""
    }
}
