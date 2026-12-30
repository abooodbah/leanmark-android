package io.github.abooodbah.leanmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderCommandTest {
    @Test
    fun plainCommands() {
        assertEquals(ReaderCommand.Ready, ReaderCommand.parse("ready"))
        assertEquals(ReaderCommand.OpenFile, ReaderCommand.parse("open-file"))
        assertEquals(ReaderCommand.Reload, ReaderCommand.parse("reload"))
        assertEquals(ReaderCommand.Viewer(true), ReaderCommand.parse("viewer|open"))
        assertEquals(ReaderCommand.Viewer(false), ReaderCommand.parse("viewer|closed"))
        assertEquals(ReaderCommand.Rendered("ready"), ReaderCommand.parse("render|ready"))
        assertEquals(ReaderCommand.Rendered("diagrams"), ReaderCommand.parse("render|diagrams"))
        assertNull(ReaderCommand.parse("render|done"))
    }

    @Test
    fun themeFallsBackToSystem() {
        assertEquals(ReaderCommand.Theme("dark"), ReaderCommand.parse("theme|dark"))
        assertEquals(ReaderCommand.Theme("light"), ReaderCommand.parse("THEME|Light"))
        assertEquals(ReaderCommand.Theme("system"), ReaderCommand.parse("theme|sepia"))
    }

    @Test
    fun theSofterDarkThemesAreKept() {
        // Desktop 0.5.0 added Dim and Dusk; names are matched ignoring ASCII case.
        assertEquals(ReaderCommand.Theme("dim"), ReaderCommand.parse("theme|dim"))
        assertEquals(ReaderCommand.Theme("dusk"), ReaderCommand.parse("theme|DUSK"))
        assertEquals(ReaderCommand.Theme("system"), ReaderCommand.parse("theme|neon"))
    }

    @Test
    fun textWidthsFromDesktop060() {
        // Narrow, Wide and Full; names are matched ignoring ASCII case, and
        // anything else, such as a name from a later version, gives Narrow.
        assertEquals(ReaderCommand.Width("narrow"), ReaderCommand.parse("width|narrow"))
        assertEquals(ReaderCommand.Width("wide"), ReaderCommand.parse("width|Wide"))
        assertEquals(ReaderCommand.Width("full"), ReaderCommand.parse("WIDTH|FULL"))
        assertEquals(ReaderCommand.Width("narrow"), ReaderCommand.parse("width|huge"))
        assertEquals(ReaderCommand.Width("narrow"), ReaderCommand.parse("width|"))
        assertEquals(listOf("narrow", "wide", "full"), ReaderCommand.WIDTHS)
        assertEquals("narrow", ReaderCommand.widthName(null))
        assertEquals("wide", ReaderCommand.widthName("wide"))
        assertEquals("narrow", ReaderCommand.widthName("wide "))
    }

    @Test
    fun thePageReportsReadingPositions() {
        val key = "0123456789abcdef"
        assertNotNull(ReaderCommand.parse("place|$key|v1;89abcdef;0;3;0;250;01234567;12"))
        // Empty at the top of the document, which forgets it.
        assertNotNull(ReaderCommand.parse("place|$key|"))
        assertNotNull(ReaderCommand.parse("places-clear"))
        assertNull(ReaderCommand.parse("place|"))
        assertNull(ReaderCommand.parse("place|" + "x".repeat(400)))
    }

    @Test
    fun theSettingsSheetReportsWhetherItIsOpen() {
        assertEquals(ReaderCommand.Settings(true), ReaderCommand.parse("settings|open"))
        assertEquals(ReaderCommand.Settings(false), ReaderCommand.parse("settings|closed"))
        assertNull(ReaderCommand.parse("settings|maybe"))
    }

    @Test
    fun theOutlineSheetReportsWhetherItIsOpen() {
        assertEquals(ReaderCommand.Outline(true), ReaderCommand.parse("outline|open"))
        assertEquals(ReaderCommand.Outline(false), ReaderCommand.parse("outline|closed"))
        assertNull(ReaderCommand.parse("outline|maybe"))
    }

    @Test
    fun zoom() {
        assertEquals(ReaderCommand.Zoom(1), ReaderCommand.parse("zoom|in"))
        assertEquals(ReaderCommand.Zoom(-1), ReaderCommand.parse("zoom|out"))
        assertEquals(ReaderCommand.Zoom(0), ReaderCommand.parse("zoom|reset"))
        assertNull(ReaderCommand.parse("zoom|sideways"))
    }

    @Test
    fun links() {
        assertEquals(ReaderCommand.OpenLink("https://a.example/x|y"), ReaderCommand.parse("open-link|https://a.example/x|y"))
        assertEquals(ReaderCommand.OpenLink("other.md"), ReaderCommand.parse("open-link-tab|other.md"))
        assertNull(ReaderCommand.parse("open-link|"))
        assertNull(ReaderCommand.parse("open-link|" + "a".repeat(8193)))
    }

    @Test
    fun copySourceNeedsFourValidFields() {
        assertEquals(ReaderCommand.CopySource(7, 2, 5), ReaderCommand.parse("copy-source|7|0|2|5"))
        assertEquals(ReaderCommand.CopySource(1, -1, 0), ReaderCommand.parse("copy-source|1|0|-1|0"))
        assertNull(ReaderCommand.parse("copy-source|7|0|2"))
        assertNull(ReaderCommand.parse("copy-source|7|0|2|5|9"))
        assertNull(ReaderCommand.parse("copy-source|x|0|2|5"))
        assertNull(ReaderCommand.parse("copy-source|-1|0|2|5"))
        assertNull(ReaderCommand.parse("copy-source|1|0|-2|5"))
        assertNull(ReaderCommand.parse("copy-source|4294967296|0|2|5"))
    }

    @Test
    fun timingsFromThePageAreShortNamesAndWholeMilliseconds() {
        // android-host.js reports how long its own work took, for scripts/measure.sh.
        assertEquals(ReaderCommand.Timing("theme", 125), ReaderCommand.parse("timing|theme|125"))
        assertEquals(ReaderCommand.Timing("page-load", 0), ReaderCommand.parse("timing|page-load|0"))
        assertEquals(ReaderCommand.Timing("render", 600_000), ReaderCommand.parse("timing|render|600000"))
        assertNull(ReaderCommand.parse("timing|theme|-1"))
        assertNull(ReaderCommand.parse("timing|theme|600001"))
        assertNull(ReaderCommand.parse("timing|theme|1.5"))
        assertNull(ReaderCommand.parse("timing|theme|"))
        assertNull(ReaderCommand.parse("timing||5"))
        assertNull(ReaderCommand.parse("timing|Theme switch|5"))
        assertNull(ReaderCommand.parse("timing|" + "a".repeat(25) + "|5"))
        assertNull(ReaderCommand.parse("timing|theme|5|6"))
    }

    @Test
    fun codeCopiesKeepTheirTextExactly() {
        // requestId|text from a code block's button (desktop 0.12.0). The
        // text is the rest of the message, bars and line breaks included.
        assertEquals(ReaderCommand.CopyText(7, "a | b\n\tc|"), ReaderCommand.parse("copy-text|7|a | b\n\tc|"))
        assertEquals(ReaderCommand.CopyText(0, ""), ReaderCommand.parse("copy-text|0|"))
        assertEquals(ReaderCommand.CopyText(4294967295L, "x"), ReaderCommand.parse("copy-text|4294967295|x"))
        assertNull(ReaderCommand.parse("copy-text|7"))
        assertNull(ReaderCommand.parse("copy-text||x"))
        assertNull(ReaderCommand.parse("copy-text|x|y"))
        assertNull(ReaderCommand.parse("copy-text|-1|x"))
        assertNull(ReaderCommand.parse("copy-text|4294967296|x"))
    }

    @Test
    fun unknownMessagesAreIgnored() {
        assertNull(ReaderCommand.parse(""))
        assertNull(ReaderCommand.parse("smoke-ok"))
        assertNull(ReaderCommand.parse("tab-close|3"))
    }
}
