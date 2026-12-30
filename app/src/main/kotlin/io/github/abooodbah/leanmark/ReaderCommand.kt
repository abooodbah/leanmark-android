package io.github.abooodbah.leanmark

/** A message the reader page posts to the app. Unknown messages are ignored. */
sealed interface ReaderCommand {
    data object Ready : ReaderCommand
    data object OpenFile : ReaderCommand
    data object Reload : ReaderCommand
    data class Theme(val value: String) : ReaderCommand
    data class Zoom(val direction: Int) : ReaderCommand
    data class OpenLink(val href: String) : ReaderCommand
    data class CopySource(val requestId: Long, val headingIndex: Long, val headingCount: Long) : ReaderCommand

    /** A code block's text from its copy button, from desktop 0.12.0. */
    data class CopyText(val requestId: Long, val text: String) : ReaderCommand
    data class Viewer(val open: Boolean) : ReaderCommand

    /** Text width from desktop 0.6.0: "narrow", "wide" or "full". */
    data class Width(val value: String) : ReaderCommand

    /** The settings sheet was opened or closed (android-host.js). */
    data class Settings(val open: Boolean) : ReaderCommand

    /** The language chosen in the settings sheet, from desktop 0.8.0 and later: "system", "en", "zh-CN", "ja" or "ru". */
    data class Language(val value: String) : ReaderCommand

    /** The "On this page" sheet was opened or closed (android-host.js). */
    data class Outline(val open: Boolean) : ReaderCommand

    /** The page reached a render state: "ready", or "diagrams" while Mermaid runs. */
    data class Rendered(val state: String) : ReaderCommand

    /** How long a piece of page work took, from android-host.js, for scripts/measure.sh. */
    data class Timing(val name: String, val milliseconds: Long) : ReaderCommand

    /**
     * The reading position of the document on screen, "key|place", with no
     * place at the top. The core checks both.
     */
    data class Place(val message: String) : ReaderCommand

    /** "Forget all reading positions" in the settings sheet. */
    data object ClearPlaces : ReaderCommand

    companion object {
        private const val PLACE_KEY_LENGTH = 16
        private const val MAX_PLACE = 220
        private const val MAX_LINK = 8192
        private const val MAX_TIMING_MS = 600_000L
        private val timingName = Regex("[a-z][a-z-]{0,23}")

        fun parse(message: String): ReaderCommand? {
            when (message) {
                "ready" -> return Ready
                "open-file" -> return OpenFile
                "reload" -> return Reload
                "places-clear" -> return ClearPlaces
                "viewer|open" -> return Viewer(true)
                "viewer|closed" -> return Viewer(false)
                "settings|open" -> return Settings(true)
                "settings|closed" -> return Settings(false)
                "outline|open" -> return Outline(true)
                "outline|closed" -> return Outline(false)
            }
            val bar = message.indexOf('|')
            if (bar < 0) return null
            val name = message.substring(0, bar).lowercase()
            val rest = message.substring(bar + 1)
            return when (name) {
                "theme" -> Theme(themeName(rest))
                "width" -> Width(widthName(rest))
                "language" -> Language(InterfaceLanguage.settingName(rest))
                "zoom" -> when (rest.lowercase()) {
                    "in" -> Zoom(1)
                    "out" -> Zoom(-1)
                    "reset" -> Zoom(0)
                    else -> null
                }
                // Ctrl-click asks for a new tab; this host has none, so it is a plain open.
                "open-link", "open-link-tab" ->
                    if (rest.isEmpty() || rest.length > MAX_LINK) null else OpenLink(rest)
                "copy-source" -> parseCopy(rest)
                "copy-text" -> parseCopyText(rest)
                "place" -> if (rest.length <= MAX_PLACE && rest.indexOf('|') == PLACE_KEY_LENGTH) Place(rest) else null
                "render" -> if (rest == "ready" || rest == "diagrams") Rendered(rest) else null
                "timing" -> parseTiming(rest)
                else -> null
            }
        }

        // requestId|tabId|headingIndex|headingCount, as reader.js sends it.
        /**
         * The theme button's order in desktop LeanMark 0.5.0. Names are
         * matched ignoring ASCII case, as the core's ParseTheme does; anything
         * else, such as a name from a later version, gives "system". This is
         * plain Kotlin so the JVM tests can check it; ThemeTest checks that it
         * agrees with the core on the device.
         */
        val THEMES = listOf("system", "light", "dark", "dim", "dusk")

        fun themeName(name: String?): String {
            val lower = name.orEmpty().lowercase(java.util.Locale.ROOT)
            return if (lower in THEMES) lower else "system"
        }

        /**
         * The text widths in desktop LeanMark 0.6.0's order. As in the core's
         * ParseTextWidth, names are matched ignoring ASCII case, and anything
         * else, including no saved width (0.1.x), gives "narrow".
         */
        val WIDTHS = listOf("narrow", "wide", "full")

        fun widthName(name: String?): String {
            val lower = name.orEmpty().lowercase(java.util.Locale.ROOT)
            return if (lower in WIDTHS) lower else "narrow"
        }

        // name|milliseconds, where the name is a short lowercase word.
        private fun parseTiming(arguments: String): ReaderCommand? {
            val name = arguments.substringBefore('|')
            val value = arguments.substringAfter('|', "")
            if (!timingName.matches(name) || value.isEmpty() || !value.all { it in '0'..'9' }) return null
            val milliseconds = value.takeIf { it.length <= 7 }?.toLong()?.takeIf { it <= MAX_TIMING_MS } ?: return null
            return Timing(name, milliseconds)
        }

        // requestId|text. The text is the rest of the message, bars included.
        // The page sends at most 2,000,000 characters; a clip Android's
        // clipboard refuses is reported by the copy, not here.
        private fun parseCopyText(arguments: String): ReaderCommand? {
            val bar = arguments.indexOf('|')
            if (bar < 0) return null
            val requestId = requestId(arguments.substring(0, bar)) ?: return null
            return CopyText(requestId, arguments.substring(bar + 1))
        }

        private fun requestId(text: String): Long? = text.toLongOrNull()?.takeIf { it in 0..4_294_967_295L }

        private fun parseCopy(arguments: String): ReaderCommand? {
            val fields = arguments.split('|')
            if (fields.size != 4) return null
            val requestId = requestId(fields[0]) ?: return null
            val headingIndex = fields[2].toLongOrNull()?.takeIf { it in -1..Int.MAX_VALUE.toLong() } ?: return null
            val headingCount = fields[3].toLongOrNull()?.takeIf { it in 0..Int.MAX_VALUE.toLong() } ?: return null
            return CopySource(requestId, headingIndex, headingCount)
        }
    }
}
