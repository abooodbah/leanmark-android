package io.github.abooodbah.leanmark

/**
 * The reader page is served from the app's assets under an https origin that
 * cannot exist (.invalid is reserved), so its absolute paths such as
 * /reader.css work as on the desktop. Only the listed files are served. Every
 * other request, local or remote, gets no answer.
 */
object ReaderAssets {
    const val ORIGIN = "https://reader.leanmark.invalid"
    const val PAGE_URL = "$ORIGIN/reader.html"
    const val ASSET_ROOT = "reader"

    // KaTeX's fonts (desktop 0.9.0), woff2 only, as its stylesheet names them.
    private val katexFonts = listOf(
        "AMS-Regular", "Caligraphic-Bold", "Caligraphic-Regular", "Fraktur-Bold",
        "Fraktur-Regular", "Main-Bold", "Main-BoldItalic", "Main-Italic", "Main-Regular",
        "Math-BoldItalic", "Math-Italic", "SansSerif-Bold", "SansSerif-Italic",
        "SansSerif-Regular", "Script-Regular", "Size1-Regular", "Size2-Regular",
        "Size3-Regular", "Size4-Regular", "Typewriter-Regular",
    )

    private val files = mapOf(
        "/reader.html" to "text/html",
        "/reader.css" to "text/css",
        "/reader.js" to "text/javascript",
        "/android-host.js" to "text/javascript",
        "/vendor/mermaid.min.js" to "text/javascript",
        // Loaded by the page only for a document with math, or with fenced
        // code that names a language (the core's LazyAssetPaths).
        "/vendor/katex/katex.min.js" to "text/javascript",
        "/vendor/katex/katex.min.css" to "text/css",
        "/vendor/highlight/highlight.min.js" to "text/javascript",
        "/fonts/ibm-plex-sans-latin-400-normal.woff2" to "font/woff2",
        "/fonts/ibm-plex-sans-latin-500-normal.woff2" to "font/woff2",
        "/fonts/ibm-plex-sans-latin-600-normal.woff2" to "font/woff2",
        "/fonts/ibm-plex-serif-latin-600-normal.woff2" to "font/woff2",
        "/fonts/ibm-plex-mono-latin-400-normal.woff2" to "font/woff2",
    ) + katexFonts.associate { "/vendor/katex/fonts/KaTeX_$it.woff2" to "font/woff2" }

    val paths: Set<String> get() = files.keys

    /**
     * The page in [language], so its first paint is already in it (desktop
     * 0.8.0's Windows host does the same). reader.js accepts only the
     * languages it has tables for.
     */
    fun pageUrl(language: String): String =
        PAGE_URL + "?lang=" + (if (language in InterfaceLanguage.LANGUAGES) language else "en")

    data class Asset(val assetPath: String, val mimeType: String)

    /** The packaged file for [url], or null when the request must be blocked. */
    fun route(url: String): Asset? {
        if (!url.startsWith("$ORIGIN/")) return null
        // Queries and fragments never select a different file.
        val path = url.substring(ORIGIN.length).substringBefore('#').substringBefore('?')
        val mimeType = files[path] ?: return null
        return Asset(ASSET_ROOT + path, mimeType)
    }
}
