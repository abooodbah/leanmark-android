package io.github.abooodbah.leanmark

import android.annotation.TargetApi
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shows one Markdown document in the desktop reader page. Files arrive through
 * VIEW and SEND intents or the page's Open button; the app reads them with the
 * grant that came with the intent and never writes to them.
 */
class MainActivity : Activity() {
    // Milliseconds from creation to each step of the first document, for
    // scripts/measure.sh. Each step is logged once per activity. The worker
    // thread logs the steps of reading and rendering the file.
    private val createdAt = SystemClock.uptimeMillis()
    private val phases = HashSet<String>()

    private fun phase(name: String) {
        val first = synchronized(phases) { phases.add(name) }
        if (first) Log.i(TIMING, "phase $name ${SystemClock.uptimeMillis() - createdAt} ms")
    }

    private sealed interface Source {
        data class FromUri(val uri: Uri) : Source
        class FromText(val bytes: ByteArray, val name: String) : Source
    }

    private sealed interface Shown {
        data object Empty : Shown

        /**
         * [fields] is the rendered document as UTF-8, dropped once the page has
         * it; the page keeps the document.
         */
        class Document(
            val name: String,
            val path: String,
            val bytes: Long,
            val remembered: ReadingPlaces.Remembered,
            var fields: ByteArray?,
        ) : Shown

        /**
         * [messageId] is the app's own message, written in the interface
         * language each time it is sent; [coreMessage] is the core's, which
         * is the desktop's English and is translated by the page.
         */
        class Failed(val name: String, val messageId: Int, val coreMessage: String? = null) : Shown {
            fun message(strings: Resources): String = coreMessage ?: strings.getString(messageId)
        }
    }

    /** What a document looked like when it was opened, to notice changes on return. */
    private data class Stamp(val size: Long?, val modified: Long?)

    private class Details(val name: String?, val size: Long?, val modified: Long?)

    private lateinit var root: ReaderFrame
    private lateinit var prefs: SharedPreferences
    private val main = Handler(Looper.getMainLooper())
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()

    // First used on the worker: finding the folder touches the disk. Nothing
    // here is backed up, so the positions stay on this device.
    private val places by lazy { ReadingPlaces(File(noBackupFilesDir, PLACES)) }

    private var webView: WebView? = null
    private var port: WebMessagePort? = null
    private var portPosted = false
    private var readerReady = false
    private var source: Source? = null
    private var shown: Shown = Shown.Empty
    private var loads = 0
    private var loading = false
    private var stamp: Stamp? = null
    private var viewerOpen = false
    private var settingsOpen = false
    private var outlineOpen = false
    private var backCallback: Any? = null
    private var awaitingFirstRender = true
    private var resumedOnce = false
    private var theme = "system"
    private var zoom = 1.0
    private var width = "narrow"
    private var language = "system"

    /** The app's own strings in the interface language. Read on the worker too. */
    @Volatile private lateinit var strings: Resources

    /** The page as loaded, with its language; in-page #anchors stay on it. */
    private var pageUrl = ReaderAssets.PAGE_URL
    private var night = false
    private var nightChangedAt = 0L

    /** Every request the WebView made that was refused. Read by the instrumented tests. */
    internal val blockedRequests = CopyOnWriteArrayList<String>()

    internal val webViewForTest: WebView? get() = webView
    internal val viewerOpenForTest: Boolean get() = viewerOpen
    internal val settingsOpenForTest: Boolean get() = settingsOpen
    internal val outlineOpenForTest: Boolean get() = outlineOpen
    internal val stringsForTest: Resources get() = strings

    /** Back closes the figure viewer or an open sheet before it leaves the app. */
    private val overlayOpen: Boolean get() = viewerOpen || settingsOpen || outlineOpen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        theme = ReaderCommand.themeName(prefs.getString(KEY_THEME, null))
        // A level saved by 0.1.x loads as it is; one outside the shared
        // levels gives 100%. A missing width (0.1.x) gives Narrow.
        zoom = MarkdownCore.normalizeZoom(prefs.getFloat(KEY_ZOOM, 1f).toDouble())
        width = ReaderCommand.widthName(prefs.getString(KEY_WIDTH, null))
        // Settings from 0.2.0 have no language: the app follows the phone.
        language = InterfaceLanguage.settingName(prefs.getString(KEY_LANGUAGE, null))
        strings = localized()
        night = isNight()

        root = ReaderFrame(this, ScaleGestureDetector(this, Pinch()).apply { isQuickScaleEnabled = false })
        setContentView(root)
        layOutEdgeToEdge()
        applyBarColors()

        // Read and parse the file while the WebView starts; creating the
        // WebView is the slowest part of a cold start.
        val restored = savedInstanceState?.getString(STATE_URI)?.let(Uri::parse)
        if (restored != null) open(Source.FromUri(restored)) else openFrom(intent)

        val provider = WebView.getCurrentWebViewPackage()?.versionName
        if (!WebViewSupport.isSupported(provider)) {
            showUnsupported(webViewNeeded(provider))
            return
        }
        try {
            createWebView()
            phase("webview created")
        } catch (error: RuntimeException) {
            // Thrown when the WebView provider is missing or being updated.
            showUnsupported(webViewNeeded(null))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFrom(intent)
    }

    override fun onResume() {
        super.onResume()
        if (resumedOnce) reloadIfChanged()
        resumedOnce = true
    }

    // The page saves a moment after scrolling stops. Android may end a paused
    // app without another word, so it is asked to save now.
    override fun onPause() {
        send(HostMessages.SAVE_PLACE)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        (source as? Source.FromUri)?.let { outState.putString(STATE_URI, it.uri.toString()) }
    }

    // Rotation and a light or dark switch keep this activity, its WebView and
    // the reading position. The page follows the system colour scheme itself
    // when the theme is System; the bars and the window are recoloured here.
    override fun onConfigurationChanged(newConfig: Configuration) {
        val wasNight = night
        super.onConfigurationChanged(newConfig)
        night = isNight()
        if (night != wasNight) nightChangedAt = SystemClock.uptimeMillis()
        applyBarColors()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        // Messages the page sent just before this can still be queued on the
        // main thread. Dropping the port first makes them no-ops instead of
        // answers on a closed port, which throws.
        readerReady = false
        port?.close()
        port = null
        webView?.destroy()
        super.onDestroy()
    }

    // Below Android 13 back arrives as a key. Android 13 and later use
    // backCallback, registered only while the figure viewer or the settings
    // sheet is open.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (Build.VERSION.SDK_INT < 33 && overlayOpen && event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) send(HostMessages.BACK)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Activity result API from the platform; AndroidX is not used.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQUEST_OPEN && resultCode == RESULT_OK && uri != null) {
            open(Source.FromUri(uri))
        }
    }

    // Opening documents

    private fun openFrom(intent: Intent?) {
        val next = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let { Source.FromUri(it) }
            Intent.ACTION_SEND -> sharedStream(intent)?.let { Source.FromUri(it) }
                ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { text ->
                    val name = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                        ?.takeIf { it.isNotBlank() } ?: strings.getString(R.string.shared_text)
                    Source.FromText(text.toString().toByteArray(Charsets.UTF_8), name)
                }
            else -> null
        }
        if (next != null) {
            open(next)
        } else {
            source = null
            shown = Shown.Empty
            if (readerReady) sendCurrentView()
        }
    }

    private fun sharedStream(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    private fun open(next: Source) {
        source = next
        val generation = ++loads
        loading = true
        worker.execute {
            // Asked before the file is read, so a change during the read is
            // noticed on return.
            val details = details(next)
            val result = load(next, details)
            val nextStamp = stampOf(next, details)
            main.post {
                if (generation != loads || isDestroyed) return@post
                loading = false
                shown = result
                stamp = nextStamp
                if (readerReady) sendCurrentView()
            }
        }
    }

    private fun load(next: Source, details: Details): Shown {
        val name = displayName(next, details)
        return try {
            val bytes = readBytes(next, details)
            phase("file read")
            val fields = MarkdownCore.renderFields(bytes)
            phase("rendered")
            val path = when (next) {
                is Source.FromUri -> next.uri.toString()
                is Source.FromText -> name
            }
            Shown.Document(name, path, bytes.size.toLong(), places.find(name, bytes), fields)
        } catch (error: DocumentReader.TooLargeException) {
            Shown.Failed(name, R.string.too_large)
        } catch (error: MarkdownException) {
            Shown.Failed(name, R.string.cannot_parse, error.message)
        } catch (error: OutOfMemoryError) {
            Shown.Failed(name, R.string.too_large_for_device)
        } catch (error: Exception) {
            // FileNotFoundException, SecurityException and other provider failures.
            Shown.Failed(name, R.string.cannot_read)
        }
    }

    private fun readBytes(from: Source, details: Details): ByteArray = when (from) {
        is Source.FromText -> from.bytes
        is Source.FromUri -> {
            // Only content URIs carry a grant from the sending app. Paths and
            // other schemes would read with this app's own access instead.
            if (from.uri.scheme != "content") throw SecurityException("not a content URI")
            val size = details.size ?: -1
            val input = contentResolver.openInputStream(from.uri) ?: throw IOException("no stream")
            input.use { DocumentReader.readLimited(it, DocumentReader.MAX_BYTES, size) }
        }
    }

    /**
     * What the file's provider says about it, all in one query: each query is
     * a call to another app, and a cloud provider may ask its server. A
     * provider that refuses a column it does not know is asked for each.
     */
    private fun details(from: Source): Details {
        val uri = (from as? Source.FromUri)?.uri ?: return Details(null, null, null)
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED)
        return try {
            query(uri, columns)
        } catch (error: Exception) {
            val each = columns.map { column ->
                try {
                    query(uri, arrayOf(column))
                } catch (error: Exception) {
                    Details(null, null, null)
                }
            }
            Details(each[0].name, each[1].size, each[2].modified)
        }
    }

    private fun query(uri: Uri, columns: Array<String>): Details =
        contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun index(column: String) = cursor.getColumnIndex(column).takeIf { it >= 0 && !cursor.isNull(it) }
            Details(
                index(OpenableColumns.DISPLAY_NAME)?.let(cursor::getString)?.takeIf { it.isNotBlank() },
                index(OpenableColumns.SIZE)?.let(cursor::getLong),
                index(DocumentsContract.Document.COLUMN_LAST_MODIFIED)?.let(cursor::getLong),
            )
        } ?: Details(null, null, null)

    private fun displayName(from: Source, details: Details): String = when (from) {
        is Source.FromText -> from.name
        is Source.FromUri -> details.name
            ?: from.uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: strings.getString(R.string.untitled)
    }

    private fun stampOf(from: Source, details: Details): Stamp? =
        (from as? Source.FromUri)?.let { Stamp(details.size, details.modified) }

    /** Reloads when the file's provider reports a new size or time since it was opened. */
    private fun reloadIfChanged() {
        val current = source as? Source.FromUri ?: return
        val before = stamp ?: return
        if (loading || shown !is Shown.Document) return
        worker.execute {
            val now = stampOf(current, details(current))
            main.post {
                if (source == current && now != null && now != before &&
                    (now.size != null || now.modified != null)
                ) {
                    open(current)
                }
            }
        }
    }

    // The reader page

    private fun createWebView() {
        if (isDebuggable()) WebView.setWebContentsDebuggingEnabled(true)
        val view = WebView(this)
        view.setBackgroundColor(MarkdownCore.themeCanvas(theme, isNight()))
        with(view.settings) {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            domStorageEnabled = false
            setGeolocationEnabled(false)
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = false
            mediaPlaybackRequiresUserGesture = true
            // The reader zooms the document itself (desktop 0.6.0), and a
            // pinch steps through its levels, so the toolbar keeps its size.
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = textZoomPercent()
        }
        view.webViewClient = ReaderClient()
        if (isDebuggable()) view.webChromeClient = ConsoleLog
        root.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        // Key presses go to the focused view. With focus here, a hardware
        // keyboard's shortcuts reach the page without a tap first.
        view.requestFocus()
        webView = view
        portPosted = false
        readerReady = false
        pageUrl = ReaderAssets.pageUrl(interfaceLanguage())
        view.loadUrl(pageUrl)
    }

    private inner class ReaderClient : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val url = request.url.toString()
            val asset = if (request.method == "GET") ReaderAssets.route(url) else null
            if (asset == null) {
                blockedRequests += url
                return blocked()
            }
            return try {
                val encoding = if (asset.mimeType.startsWith("text/")) "utf-8" else null
                WebResourceResponse(asset.mimeType, encoding, assets.open(asset.assetPath))
            } catch (error: IOException) {
                blockedRequests += url
                blocked()
            }
        }

        // Links are handled by the page, which posts open-link. Anything that
        // still tries to navigate is refused, except moving to an #anchor.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            return !(url.substringBefore('#') == pageUrl && url.contains('#'))
        }

        override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
            portPosted = false
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (view === webView && !portPosted && url.startsWith(ReaderAssets.PAGE_URL)) {
                portPosted = true
                phase("page loaded")
                connect(view)
            }
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // Without this the whole app would close. Start a new page and show
            // the document again, read fresh from its source.
            if (view === webView) {
                root.removeView(view)
                webView = null
                port = null
                readerReady = false
                settingsOpen = false
                outlineOpen = false
                setViewerOpen(false)
                view.destroy()
                createWebView()
            }
            return true
        }
    }

    private fun blocked() =
        WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    private fun connect(view: WebView) {
        val (mine, theirs) = view.createWebMessageChannel()
        mine.setWebMessageCallback(
            object : WebMessagePort.WebMessageCallback() {
                override fun onMessage(from: WebMessagePort, message: WebMessage) {
                    if (from === port) message.data?.let(::handleReaderMessage)
                }
            },
            main,
        )
        port = mine
        view.postWebMessage(WebMessage("leanmark-port", arrayOf(theirs)), Uri.parse(ReaderAssets.ORIGIN))
    }

    private fun send(message: String) {
        if (!readerReady) return
        try {
            port?.postMessage(WebMessage(message))
        } catch (closed: IllegalStateException) {
            // The page went away (renderer gone or activity closing); the
            // replacement page asks for everything again when it is ready.
            readerReady = false
        }
    }

    private fun handleReaderMessage(message: String) {
        when (val command = ReaderCommand.parse(message) ?: return) {
            ReaderCommand.Ready -> {
                readerReady = true
                phase("reader ready")
                send(HostMessages.host((zoom * 100).roundToInt(), width, language, systemLanguage(), BuildConfig.VERSION_NAME))
                sendCurrentView()
            }
            ReaderCommand.OpenFile -> pickDocument()
            ReaderCommand.Reload -> source?.let(::open)
            is ReaderCommand.Theme -> {
                // The page already shows the theme it chose. Sending it back
                // only made the page apply it again (desktop 0.7.0, Linux).
                theme = command.value
                prefs.edit().putString(KEY_THEME, theme).apply()
                applyBarColors()
            }
            is ReaderCommand.Zoom -> applyZoom(MarkdownCore.stepZoom(zoom, command.direction))
            is ReaderCommand.Width -> {
                width = command.value
                prefs.edit().putString(KEY_WIDTH, width).apply()
            }
            is ReaderCommand.Language -> {
                // The page has already switched; the app's own strings follow
                // from the next message, and an error on screen is sent again.
                language = command.value
                prefs.edit().putString(KEY_LANGUAGE, language).apply()
                strings = localized()
                if (shown is Shown.Failed) sendCurrentView()
            }
            is ReaderCommand.Settings -> {
                settingsOpen = command.open
                if (Build.VERSION.SDK_INT >= 33) updateBackCallback()
            }
            is ReaderCommand.Outline -> {
                outlineOpen = command.open
                if (Build.VERSION.SDK_INT >= 33) updateBackCallback()
            }
            is ReaderCommand.OpenLink -> followLink(command.href)
            is ReaderCommand.CopySource -> copySource(command)
            is ReaderCommand.CopyText -> copyText(command)
            is ReaderCommand.Place -> places.save(command.message)
            ReaderCommand.ClearPlaces -> places.forget { gone -> main.post { showPlacesForgotten(gone) } }
            is ReaderCommand.Viewer -> setViewerOpen(command.open)
            is ReaderCommand.Rendered -> if (awaitingFirstRender && !loading) reportDrawn()
            is ReaderCommand.Timing -> {
                Log.i(TIMING, "page ${command.name} ${command.milliseconds} ms")
                // From the switch reaching the app to the new colours on screen.
                if (command.name == "scheme" && nightChangedAt > 0) {
                    Log.i(TIMING, "page night ${SystemClock.uptimeMillis() - nightChangedAt} ms")
                    nightChangedAt = 0
                }
            }
        }
    }

    private fun sendCurrentView() {
        when (val current = shown) {
            Shown.Empty -> if (!loading) send(HostMessages.empty(theme))
            is Shown.Document -> {
                val fields = current.fields
                if (fields == null) {
                    // The page was replaced after it had the document.
                    source?.let(::open)
                } else {
                    phase("document sent")
                    send(HostMessages.document(theme, current.name, current.path, current.bytes, fields, current.remembered))
                    current.fields = null
                }
            }
            is Shown.Failed -> send(HostMessages.error(theme, current.name, current.message(strings)))
        }
    }

    private fun reportDrawn() {
        val view = webView ?: return
        awaitingFirstRender = false
        // Fires once the page's new content is ready to be drawn on screen.
        view.postVisualStateCallback(
            0,
            object : WebView.VisualStateCallback() {
                override fun onComplete(requestId: Long) {
                    phase("drawn")
                    // Everything the app's Java side allocated since the process
                    // started, garbage included: what opening the file cost.
                    Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull()?.let {
                        Log.i(TIMING, "allocated ${it / 1024} KB by drawn")
                    }
                    try {
                        reportFullyDrawn()
                    } catch (error: SecurityException) {
                        // Some older builds required a permission for this call.
                    }
                }
            },
        )
    }

    private fun showUnsupported(message: String) {
        root.removeAllViews()
        val padding = (24 * resources.displayMetrics.density).roundToInt()
        root.addView(
            TextView(this).apply {
                text = message
                gravity = Gravity.CENTER
                textSize = 18f
                setTextColor(getColor(R.color.ink))
                setPadding(padding, padding, padding, padding)
            },
            FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT),
        )
        awaitingFirstRender = false
        root.post {
            try {
                reportFullyDrawn()
            } catch (error: SecurityException) {
                // As above.
            }
        }
    }

    // Commands from the page

    private fun pickDocument() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, PICKER_TYPES)
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(pick, REQUEST_OPEN)
        } catch (error: ActivityNotFoundException) {
            send(HostMessages.status(strings.getString(R.string.no_file_picker), "error"))
        }
    }

    private fun followLink(href: String) {
        when (val action = LinkAction.forHref(href)) {
            is LinkAction.External -> try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(action.uri)).addCategory(Intent.CATEGORY_BROWSABLE),
                )
            } catch (error: ActivityNotFoundException) {
                send(HostMessages.status(strings.getString(R.string.no_app_for_link), "warning"))
            }
            is LinkAction.Refuse -> send(HostMessages.status(strings.getString(action.message), "warning"))
            LinkAction.Ignore -> Unit
        }
    }

    private fun copySource(command: ReaderCommand.CopySource) {
        val from = source
        if (from == null || shown !is Shown.Document) {
            send(HostMessages.copied(command.requestId, false))
            send(HostMessages.status(strings.getString(R.string.open_before_copying), "warning"))
            return
        }
        worker.execute {
            // The copy comes from the file, so it is the exact Markdown.
            var text: String? = null
            var problem: String? = null
            var stale = false
            try {
                val bytes = readBytes(from, details(from))
                text = String(
                    MarkdownCore.extractSection(bytes, command.headingIndex, command.headingCount),
                    Charsets.UTF_8,
                )
            } catch (error: MarkdownException) {
                stale = error.stale
                problem = error.message
            } catch (error: DocumentReader.TooLargeException) {
                problem = strings.getString(R.string.too_large)
            } catch (error: Exception) {
                problem = strings.getString(R.string.cannot_read)
            } catch (error: OutOfMemoryError) {
                problem = strings.getString(R.string.too_large_for_device)
            }
            main.post {
                if (isDestroyed) return@post
                val copied = text?.let { putOnClipboard("Markdown", it) } ?: false
                send(HostMessages.copied(command.requestId, copied))
                when {
                    stale -> {
                        open(from)
                        send(HostMessages.status(strings.getString(R.string.changed_copy_again), "warning"))
                    }
                    problem != null -> send(HostMessages.status(problem!!, "warning"))
                    !copied -> send(HostMessages.status(strings.getString(R.string.section_too_large), "warning"))
                }
            }
        }
    }

    // A code block's own text, from the page. A copy the clipboard refuses
    // says so with the desktop's words for copy.failed; the button then does
    // not say "Copied".
    private fun copyText(command: ReaderCommand.CopyText) {
        val copied = putOnClipboard("Code", command.text)
        send(HostMessages.copied(command.requestId, copied))
        if (!copied) send(HostMessages.status(strings.getString(R.string.copy_failed), "error"))
    }

    private fun showPlacesForgotten(gone: Boolean) = send(
        if (gone) {
            HostMessages.PLACES_CLEARED
        } else {
            HostMessages.status(strings.getString(R.string.places_not_cleared), "error")
        },
    )

    private fun putOnClipboard(label: String, text: String): Boolean = try {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    } catch (error: RuntimeException) {
        // A clip larger than the binder limit is refused with an exception.
        false
    }

    private fun applyZoom(value: Double) {
        zoom = value
        prefs.edit().putFloat(KEY_ZOOM, value.toFloat()).apply()
        send(HostMessages.zoom((zoom * 100).roundToInt()))
    }

    // The WebView's text zoom follows only the system font size, for the
    // whole page. The reader's own zoom is applied by the page to the
    // document alone.
    private fun textZoomPercent(): Int = (resources.configuration.fontScale * 100).roundToInt()

    /**
     * A two-finger pinch steps the document zoom through the shared levels,
     * from the level it started at, as the fingers spread or close. With a
     * figure expanded it zooms the figure instead, one step per quarter.
     */
    private inner class Pinch : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        private var startZoom = 1.0
        private var scale = 1.0

        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            startZoom = zoom
            scale = 1.0
            return readerReady
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            scale *= detector.scaleFactor
            if (viewerOpen) {
                if (scale >= 1.25 || scale <= 0.8) {
                    send(HostMessages.viewerZoom(if (scale > 1) 1 else -1))
                    scale = 1.0
                }
                return true
            }
            val level = MarkdownCore.normalizeZoom((startZoom * scale).coerceIn(MIN_ZOOM, MAX_ZOOM))
            if (abs(level - zoom) > 0.001) applyZoom(level)
            return true
        }
    }

    private fun setViewerOpen(open: Boolean) {
        viewerOpen = open
        if (Build.VERSION.SDK_INT >= 33) updateBackCallback()
    }

    @TargetApi(33)
    private fun updateBackCallback() {
        val existing = backCallback as OnBackInvokedCallback?
        if (overlayOpen && existing == null) {
            val callback = OnBackInvokedCallback { send(HostMessages.BACK) }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
            backCallback = callback
        } else if (!overlayOpen && existing != null) {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(existing)
            backCallback = null
        }
    }

    // Window

    @Suppress("DEPRECATION")
    private fun layOutEdgeToEdge() {
        if (Build.VERSION.SDK_INT < 30) return
        // Android 15 and later always draw behind the bars; doing the same from
        // Android 11 keeps one code path for insets and the keyboard.
        window.setDecorFitsSystemWindows(false)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
    }

    // Language

    /**
     * The language Android picks for the app from the phone's languages, as
     * the page names it: "zh-CN" when values-zh-rCN applies (zh-CN, zh-SG,
     * zh-Hans, zh), "ja" when values-ja does, "ru" when values-ru
     * does, otherwise "en". The
     * activity's own resources are never given the chosen language, so they
     * keep following the phone.
     */
    private fun systemLanguage(): String = resources.getString(R.string.interface_language)

    private fun interfaceLanguage(): String = InterfaceLanguage.resolve(language, systemLanguage())

    /** Resources for the app's own strings in the chosen language, or the phone's. */
    private fun localized(): Resources {
        if (language == "system") return resources
        val config = Configuration(resources.configuration)
        config.setLocale(Locale.forLanguageTag(language))
        return createConfigurationContext(config).resources
    }

    private fun webViewNeeded(provider: String?): String =
        strings.getString(
            R.string.webview_needed,
            WebViewSupport.MINIMUM_MAJOR,
            WebViewSupport.found(provider) ?: strings.getString(R.string.webview_none),
        )

    private fun isNight(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    @Suppress("DEPRECATION")
    private fun applyBarColors() {
        val night = isNight()
        val dark = MarkdownCore.isDarkTheme(theme, night)
        val effective = if (theme == "system") (if (night) "dark" else "light") else theme
        val surface = SURFACES[effective] ?: SURFACES.getValue("light")
        val canvas = MarkdownCore.themeCanvas(theme, night)
        // The bars sit next to the page's top bar, which is --surface. The
        // window and the WebView take --canvas, so nothing flashes a different
        // colour before the page draws.
        root.setBackgroundColor(surface)
        window.setBackgroundDrawable(ColorDrawable(canvas))
        webView?.setBackgroundColor(canvas)
        window.statusBarColor = surface
        window.navigationBarColor = surface
        if (Build.VERSION.SDK_INT >= 30) {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        } else {
            val light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val flags = window.decorView.systemUiVisibility
            window.decorView.systemUiVisibility = if (dark) flags and light.inv() else flags or light
        }
    }

    private fun isDebuggable() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private object ConsoleLog : WebChromeClient() {
        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
            Log.d("LeanMarkPage", "${message.messageLevel()} ${message.message()} (${message.lineNumber()})")
            return true
        }
    }

    private companion object {
        const val TIMING = "LeanMarkTiming"
        const val PREFERENCES = "reader"
        const val PLACES = "places.txt"
        const val KEY_THEME = "theme"
        const val KEY_ZOOM = "zoom"
        const val KEY_WIDTH = "width"
        const val KEY_LANGUAGE = "language"

        // The ends of the core's zoom levels (kZoomLevels).
        const val MIN_ZOOM = 0.5
        const val MAX_ZOOM = 3.0
        const val STATE_URI = "document"
        const val REQUEST_OPEN = 1

        // reader.css --surface for each theme. ThemeTest compares these with
        // the page, so they cannot drift from the desktop's colours.
        val SURFACES = mapOf(
            "light" to 0xFFFFFFFF.toInt(),
            "dark" to 0xFF1A1917.toInt(),
            "dim" to 0xFF25282C.toInt(),
            "dusk" to 0xFF29241E.toInt(),
        )

        val PICKER_TYPES = arrayOf("text/markdown", "text/x-markdown", "text/plain", "application/octet-stream")
    }
}
