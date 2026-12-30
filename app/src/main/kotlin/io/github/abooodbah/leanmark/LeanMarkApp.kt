package io.github.abooodbah.leanmark

import android.app.Application
import android.webkit.WebSettings
import kotlin.concurrent.thread

/**
 * Loads the WebView's code on a thread of its own as soon as the process
 * starts. It is the slowest part of a cold start, and the activity needs it
 * only once its window is set up.
 */
class LeanMarkApp : Application() {
    override fun onCreate() {
        super.onCreate()
        thread(name = "webview-load") {
            try {
                WebSettings.getDefaultUserAgent(this)
            } catch (error: Throwable) {
                // No usable WebView. The activity finds that out and says so.
            }
        }
    }
}
