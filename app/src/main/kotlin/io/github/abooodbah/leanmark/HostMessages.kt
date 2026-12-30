package io.github.abooodbah.leanmark

/**
 * Messages from the app to the desktop reader page, in the shape reader.js
 * handles in handleNativeMessage. They match what the Linux host sends.
 */
object HostMessages {
    // This host reads the file again for Copy, so copies are exact Markdown,
    // and writes the clipboard for a code block's button (desktop 0.12.0). It
    // shows one document per window, so there are no tabs. The saved zoom and
    // text width come with it, before the first document, as on the desktop.
    // The language setting and the phone's language show the Language group
    // in the settings sheet, as the Windows host does (desktop 0.8.0). The
    // version is shown at the end of the sheet (desktop 0.10.0); there is no
    // updateCheck, since the app has no network access and Google Play
    // updates it, so the page keeps its Updates group hidden. The app keeps
    // the reading positions, so the sheet has the button that forgets them.
    fun host(zoomPercent: Int, width: String, language: String, systemLanguage: String, version: String) =
        """{"type":"host","copySource":true,"copyText":true,"places":true,"tabs":false,"zoom":$zoomPercent,"width":${Json.quote(width)},""" +
            """"language":${Json.quote(language)},"systemLanguage":${Json.quote(systemLanguage)},""" +
            """"version":${Json.quote(version)}}"""

    fun empty(theme: String) = """{"type":"empty","theme":${Json.quote(theme)}}"""

    fun error(theme: String, fileName: String, message: String) =
        """{"type":"error","theme":${Json.quote(theme)},"fileName":${Json.quote(fileName)},""" +
            """"path":${Json.quote(fileName)},"message":${Json.quote(message)}}"""

    /**
     * [renderedFields] is the output of [MarkdownCore.renderFields], UTF-8. The
     * message is put together as bytes and decoded once, so the document is
     * not held as text twice.
     */
    fun document(
        theme: String,
        fileName: String,
        path: String,
        sourceBytes: Long,
        renderedFields: ByteArray,
        remembered: ReadingPlaces.Remembered = ReadingPlaces.Remembered("", ""),
    ): String {
        val head = (
            """{"type":"document","theme":${Json.quote(theme)},"tabId":0,""" +
                """"fileName":${Json.quote(fileName)},"path":${Json.quote(path)},"sourceBytes":$sourceBytes,""" +
                """"placeKey":${Json.quote(remembered.key)},"place":${Json.quote(remembered.place)},"""
            ).toByteArray(Charsets.UTF_8)
        val message = ByteArray(head.size + renderedFields.size + 1)
        System.arraycopy(head, 0, message, 0, head.size)
        System.arraycopy(renderedFields, 0, message, head.size, renderedFields.size)
        message[message.size - 1] = '}'.code.toByte()
        return String(message, Charsets.UTF_8)
    }

    fun status(message: String, tone: String = "info") =
        """{"type":"status","tone":${Json.quote(tone)},"message":${Json.quote(message)}}"""

    fun zoom(percent: Int) = """{"type":"zoom","percent":$percent}"""

    fun copied(requestId: Long, ok: Boolean) = """{"type":"copied","requestId":$requestId,"ok":$ok}"""

    /** The answer to [ReaderCommand.ClearPlaces]. */
    const val PLACES_CLEARED = """{"type":"placesCleared"}"""

    /** Handled by android-host.js: the app is left, so the page saves its place now. */
    const val SAVE_PLACE = """{"type":"android-save-place"}"""

    /** Handled by android-host.js, not reader.js: closes the figure viewer or the settings sheet. */
    const val BACK = """{"type":"android-back"}"""

    /** Handled by android-host.js: a pinch on an expanded figure, one zoom step in or out. */
    fun viewerZoom(direction: Int) = """{"type":"android-viewer-zoom","direction":${if (direction > 0) 1 else -1}}"""
}
