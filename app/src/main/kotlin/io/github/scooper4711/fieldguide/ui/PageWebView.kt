package io.github.scooper4711.fieldguide.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Color
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import io.github.scooper4711.fieldguide.catalog.PageResource
import io.github.scooper4711.fieldguide.catalog.PageTemplate
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.roundToInt

/** A link tapped on a page, and where the reader touched it: in the window, in pixels. */
data class PageLink(val address: String, val place: IntOffset)

/**
 * Shows an entry page's HTML with the app's stylesheet. Images, fonts and the stylesheet come from the app's
 * assets; every link the user taps is handed to `onLink` instead of loading, except a link to a heading on the
 * page, which scrolls to it. The page opens scrolled to the heading `anchor` names, if any.
 */
@Composable
fun PageWebView(html: String, anchor: String, onLink: (PageLink) -> Unit, modifier: Modifier = Modifier) {
    val document = remember(html, anchor) { PageTemplate.document(html, anchor) }
    val followLink by rememberUpdatedState(onLink)
    // A web view takes light or dark from its context's theme. A sheet's or a dialog's own context is dark whatever
    // the device says, so the page there would be light text on a light sheet: the activity's follows the device.
    val activity = LocalActivity.current
    AndroidView(
        modifier = modifier,
        factory = { context -> pageView(activity ?: context) { followLink(it) } },
        update = { view ->
            // The tag remembers what the view shows, so drawing the screen again doesn't load the page again.
            if (view.tag != document) {
                view.tag = document
                view.loadDataWithBaseURL(PageTemplate.ORIGIN, document, "text/html", "utf-8", null)
            }
        },
        // A web view holds native memory that the garbage collector doesn't see: give it back when the page goes.
        onRelease = WebView::destroy,
    )
}

// JavaScript runs the pages' own two scripts: scrolling to a heading, and removing a picture the app lacks. The
// pages are the app's own, built from its catalog, and the view loads nothing else.
@SuppressLint("SetJavaScriptEnabled")
private fun pageView(context: Context, onLink: (PageLink) -> Unit): WebView = TouchedWebView(context).apply {
    setBackgroundColor(Color.TRANSPARENT)
    settings.javaScriptEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    webViewClient = PageClient(context.assets, onLink)
}

/** A web view that knows where it was touched last, which is where a link was when it was tapped. */
private class TouchedWebView(context: Context) : WebView(context) {
    /** In the window, in pixels; the window's corner before any touch, as for a link a screen reader follows. */
    var touched = IntOffset.Zero
        private set

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val corner = IntArray(2).also(::getLocationInWindow)
        touched = IntOffset(corner[0] + event.x.roundToInt(), corner[1] + event.y.roundToInt())
        return super.dispatchTouchEvent(event)
    }
}

/** Answers a page's requests from the app's assets and hands its links to the app. */
private class PageClient(private val assets: AssetManager, private val onLink: (PageLink) -> Unit) : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        // The page itself is the text the view was given: only what it refers to is answered here.
        if (request.isForMainFrame) return null
        val isOwn = request.url.toString().startsWith(PageTemplate.ORIGIN)
        val file = if (isOwn) PageResource.file(request.url.path.orEmpty()) else null
        return file?.let(::response) ?: missing()
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (PageTemplate.isAnchor(url)) return false
        onLink(PageLink(url, (view as? TouchedWebView)?.touched ?: IntOffset.Zero))
        return true
    }

    /** The file's contents, or null when the assets have no such file. */
    private fun response(file: String): WebResourceResponse? = try {
        WebResourceResponse(PageResource.mimeType(file), null, contents(file))
    } catch (_: IOException) {
        null
    }

    private fun contents(file: String): InputStream {
        if (!PageResource.isStylesheet(file)) return assets.open(file)
        val stylesheet = assets.open(file).bufferedReader().use { it.readText() }
        return ByteArrayInputStream(PageTemplate.hosted(stylesheet).toByteArray())
    }

    /** "Not found", which makes a page drop the picture it asked for; also the answer to anything not the app's. */
    private fun missing() = WebResourceResponse(
        "text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)),
    )
}
