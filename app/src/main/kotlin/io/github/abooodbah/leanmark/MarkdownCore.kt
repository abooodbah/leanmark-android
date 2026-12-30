package io.github.abooodbah.leanmark

/** The desktop app's C++ core (md4c with GitHub flavour, raw HTML off). */
object MarkdownCore {
    init {
        System.loadLibrary("leanmark")
    }

    /**
     * Renders UTF-8 Markdown and returns the document fields of a host message
     * as UTF-8: `"hasMermaid":true,"html":"..."`, already JSON-escaped.
     */
    @JvmStatic
    external fun renderFields(markdown: ByteArray): ByteArray

    /** The Markdown source of heading [headingIndex]'s section, or all of it when negative. */
    @JvmStatic
    external fun extractSection(markdown: ByteArray, headingIndex: Long, headingCount: Long): ByteArray

    /** The key of a document in the reading positions store: a hash of [identity]. */
    @JvmStatic
    external fun placeKey(identity: ByteArray): String

    /** The place saved under [key] in the store's text, or an empty string. */
    @JvmStatic
    external fun placeIn(store: ByteArray, key: String): String

    /**
     * The store's text with the page's "key|place" saved at [seconds], or null
     * when the message does not follow the rules. Lines that do not follow
     * them, and the oldest ones past the limit, are left out.
     */
    @JvmStatic
    external fun placesWith(store: ByteArray, message: ByteArray, seconds: Long): ByteArray?

    @JvmStatic
    external fun stepZoom(current: Double, direction: Int): Double

    @JvmStatic
    external fun normalizeZoom(value: Double): Double

    /** The core's name for a saved or page-requested theme; unknown names give "system". */
    @JvmStatic
    external fun themeName(name: String): String

    /** Whether the bars around the page are dark; [systemDark] matters only for "system". */
    @JvmStatic
    external fun isDarkTheme(name: String, systemDark: Boolean): Boolean

    /** The page background (--canvas) as an opaque ARGB colour, painted before the page draws. */
    @JvmStatic
    external fun themeCanvas(name: String, systemDark: Boolean): Int
}

/** Thrown by the native core. [stale] means the file no longer matches the page. */
class MarkdownException(message: String, val stale: Boolean) : Exception(message)
