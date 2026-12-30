package io.github.abooodbah.leanmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** What the app recognises a document by. The store and the key's hash are the core's and need a device. */
class ReadingPlacesTest {
    private fun identity(name: String, text: String) =
        String(ReadingPlaces.identity(name, text.toByteArray(Charsets.UTF_8)), Charsets.UTF_8)

    @Test
    fun aDocumentIsItsNameAndItsFirstLineOfText() {
        assertEquals("README.md\n# LeanMark", identity("README.md", "# LeanMark\n\nText.\n"))
        assertEquals("the end of the file may change", identity("a.md", "# A\n\nOne.\n"), identity("a.md", "# A\n\nTwo.\n\nMore.\n"))
        assertNotEquals("each README.md is its own", identity("README.md", "# One\n"), identity("README.md", "# Two\n"))
        assertNotEquals(identity("one.md", "# A\n"), identity("two.md", "# A\n"))
    }

    @Test
    fun linesWithoutWordsAreSkipped() {
        // Front matter starts with a line of dashes in every file.
        assertEquals("a.md\ntitle: Notes", identity("a.md", "---\r\ntitle: Notes\r\n---\r\n"))
        assertEquals("a.md\n# 目次", identity("a.md", "\n\n***\n# 目次\n"))
        assertEquals("a.md\n", identity("a.md", ""))
        assertEquals("a.md\n", identity("a.md", "---\n\n"))
    }

    @Test
    fun aByteOrderMarkAndSpacesAreNotPartOfIt() {
        assertEquals("a.md\n# A", identity("a.md", "\uFEFF  # A \t\r\n"))
    }

    @Test
    fun onlyTheStartOfALongLineCounts() {
        val line = "x".repeat(1_000_000)
        assertEquals("a.md\n" + "x".repeat(200), identity("a.md", line))
        assertEquals("nothing past the first 4 KiB is read", "a.md\n", identity("a.md", "\n".repeat(5_000) + "# A"))
    }
}
