package io.github.abooodbah.leanmark

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * The reader page's toolbar must fit a phone: every control fully on screen,
 * in one row, with nothing to scroll sideways, and the theme dot shown. The
 * desktop CSS hides some controls below 760 px but still let the row grow
 * past a phone's width, so the Open button was cut at the right edge.
 * In Chinese, Japanese and Russian, at 320 dp, the toolbar, the start page, a
 * document and the settings sheet show all their text, nothing cut off.
 */
@RunWith(AndroidJUnit4::class)
class PhoneLayoutTest {

    @Before
    @After
    fun startFromDefaults() {
        Reader.context.getSharedPreferences("reader", 0).edit().clear().commit()
    }

    @Test
    fun theToolbarFitsThisPhone() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        assertEquals("", Reader.js(scenario, TOOLBAR_PROBLEMS))
    }

    @Test
    fun theToolbarFitsASmallPhone() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        narrow(scenario, 320)
        assertEquals("", Reader.js(scenario, TOOLBAR_PROBLEMS))
    }

    @Test
    fun theToolbarFitsInLandscape() = Reader.open("showcase.md").use { scenario ->
        Reader.waitForDocument(scenario)
        narrow(scenario, 640)
        assertEquals("", Reader.js(scenario, TOOLBAR_PROBLEMS))
    }

    @Test
    fun aDocumentFitsASmallPhoneInChinese() = documentFits("zh-CN")

    @Test
    fun aDocumentFitsASmallPhoneInJapanese() = documentFits("ja")

    @Test
    fun aDocumentFitsASmallPhoneInRussian() = documentFits("ru")

    @Test
    fun theStartPageFitsASmallPhoneInChinese() = startPageFits("zh-CN")

    @Test
    fun theStartPageFitsASmallPhoneInJapanese() = startPageFits("ja")

    @Test
    fun theStartPageFitsASmallPhoneInRussian() = startPageFits("ru")

    @Test
    fun theSettingsSheetFitsASmallPhoneInChinese() = sheetFits("zh-CN")

    @Test
    fun theSettingsSheetFitsASmallPhoneInJapanese() = sheetFits("ja")

    @Test
    fun theSettingsSheetFitsASmallPhoneInRussian() = sheetFits("ru")

    private fun inLanguage(language: String, open: () -> ActivityScenario<MainActivity>, check: (ActivityScenario<MainActivity>) -> Unit) {
        Reader.context.getSharedPreferences("reader", 0).edit().putString("language", language).commit()
        open().use { scenario ->
            Reader.waitFor(scenario, "document.documentElement.dataset.renderState === 'ready' && document.documentElement.lang === '$language'")
            narrow(scenario, 320)
            check(scenario)
        }
    }

    private fun documentFits(language: String) = inLanguage(language, { Reader.open("showcase.md") }) { scenario ->
        Reader.waitForDocument(scenario)
        assertEquals("", Reader.js(scenario, TOOLBAR_PROBLEMS))
        assertEquals("", Reader.js(scenario, textProblems("document.querySelector('.chrome')")))
        assertEquals("", Reader.js(scenario, textProblems("document.getElementById('readerPane')")))
    }

    private fun startPageFits(language: String) =
        inLanguage(language, { ActivityScenario.launch(MainActivity::class.java) }) { scenario ->
            Reader.waitForStartPage(scenario)
            assertEquals("", Reader.js(scenario, textProblems("document.body")))
        }

    private fun sheetFits(language: String) = inLanguage(language, { Reader.open("simple.md") }) { scenario ->
        Reader.waitForDocument(scenario)
        Reader.js(scenario, "document.getElementById('settingsButton').click()")
        Reader.waitFor(scenario, "!document.getElementById('settingsPanel').hidden")
        // The version line is part of the sheet (desktop 0.10.0).
        Reader.waitFor(scenario, "!document.getElementById('settingsVersion').hidden", timeoutMs = 5_000)
        assertEquals("", Reader.js(scenario, textProblems("document.getElementById('settingsPanel')")))
    }

    /** Makes the WebView [dp] wide, as on a smaller screen, and waits for the page to follow. */
    private fun narrow(scenario: ActivityScenario<MainActivity>, dp: Int) {
        scenario.onActivity { activity ->
            val view = activity.webViewForTest!!
            view.layoutParams = view.layoutParams.apply {
                width = (dp * activity.resources.displayMetrics.density).roundToInt()
            }
        }
        Reader.waitFor(scenario, "document.documentElement.clientWidth <= $dp")
    }

    /**
     * An empty string when every element with text under [root] is shown
     * whole: inside the page's width, not wider than its own box, and not
     * clipped sideways by a box around it; otherwise what is cut. Code and
     * tables that scroll sideways are not cut: the reader can scroll them.
     * Text that only screen readers get, in a 1 px box, is not shown.
     */
    private fun textProblems(root: String) = """(function (root) {
        var width = document.documentElement.clientWidth;
        var problems = [];
        function name(element) {
          return element.tagName.toLowerCase() + (element.id ? '#' + element.id : '') +
            ' "' + (element.textContent || element.placeholder || '').trim().slice(0, 24) + '"';
        }
        function scrolls(element) {
          for (var node = element.parentElement; node && node !== document.documentElement; node = node.parentElement) {
            if (/auto|scroll/.test(getComputedStyle(node).overflowX)) return true;
          }
          return false;
        }
        function shown(element) {
          for (var node = element; node && node.nodeType === 1; node = node.parentNode) {
            var style = getComputedStyle(node);
            if (style.display === 'none' || style.visibility === 'hidden') return false;
            // A 1 px box that hides what overflows it holds text for screen
            // readers only, such as the MathML that KaTeX puts next to a
            // formula; the formula on screen is checked on its own.
            var area = node.getBoundingClientRect();
            if (area.width <= 1 && area.height <= 1 && /hidden|clip/.test(style.overflowX)) return false;
          }
          return true;
        }
        Array.prototype.forEach.call(root.querySelectorAll('*'), function (element) {
          var ownText = Array.prototype.some.call(element.childNodes, function (node) {
            return node.nodeType === 3 && node.textContent.trim();
          }) || (element.tagName === 'INPUT' && element.placeholder);
          if (!ownText || !shown(element)) return;
          var box = element.getBoundingClientRect();
          // A 1 px box with its text clipped is the reader's text for screen
          // readers only, such as the find field's label.
          if (box.width < 1 || (box.width <= 1 && box.height <= 1)) return;
          if ((box.left < -0.5 || box.right > width + 0.5) && !scrolls(element)) {
            problems.push(name(element) + ' spans ' + Math.round(box.left) + ' to ' + Math.round(box.right) + ' of ' + width);
          }
          if (element.tagName !== 'INPUT' && element.scrollWidth > element.clientWidth + 1 &&
              /hidden|clip/.test(getComputedStyle(element).overflowX)) {
            problems.push(name(element) + ' cuts its text: ' + element.scrollWidth + ' > ' + element.clientWidth);
          }
          for (var outer = element.parentElement; outer && outer !== document.documentElement; outer = outer.parentElement) {
            var clip = getComputedStyle(outer).overflowX;
            if (clip === 'visible') continue;
            if (!/hidden|clip/.test(clip)) break;
            var bounds = outer.getBoundingClientRect();
            if (box.left < bounds.left - 0.5 || box.right > bounds.right + 0.5) {
              problems.push(name(element) + ' is clipped by ' + name(outer));
            }
            break;
          }
        });
        if (document.documentElement.scrollWidth > width + 0.5) problems.push('the page scrolls sideways');
        return problems.join('; ');
      })($root)"""

    private companion object {
        /** An empty string when the toolbar fits, otherwise what is wrong. */
        const val TOOLBAR_PROBLEMS = """(function () {
            var width = document.documentElement.clientWidth;
            var problems = [];
            var tops = [];
            ['findInput', 'copyButton', 'themeButton', 'settingsButton', 'openButton'].forEach(function (id) {
              var element = document.getElementById(id);
              var box = element.getBoundingClientRect();
              if (getComputedStyle(element).display === 'none' || box.width < 1) {
                problems.push(id + ' is hidden');
                return;
              }
              if (box.left < -0.5 || box.right > width + 0.5) {
                problems.push(id + ' spans ' + Math.round(box.left) + ' to ' + Math.round(box.right) + ' of ' + width);
              }
              tops.push(box.top);
            });
            var dot = document.getElementById('themeSwatch').getBoundingClientRect();
            if (dot.width < 8) problems.push('the theme dot is not shown');
            var find = document.getElementById('findInput').getBoundingClientRect();
            if (find.width < 96) problems.push('the find field is only ' + Math.round(find.width) + ' px wide');
            if (tops.length && Math.max.apply(null, tops) - Math.min.apply(null, tops) > 4) {
              problems.push('the controls wrap to more than one row');
            }
            var bar = document.querySelector('.topbar');
            if (bar.scrollWidth > bar.clientWidth + 0.5) problems.push('the top bar scrolls sideways');
            if (document.documentElement.scrollWidth > width + 0.5) problems.push('the page scrolls sideways');
            return problems.join('; ');
          })()"""
    }
}
