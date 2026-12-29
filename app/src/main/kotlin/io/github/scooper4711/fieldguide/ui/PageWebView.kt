package io.github.scooper4711.fieldguide.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
 * What a page's view shows: the page's HTML, and where it opens: at the heading `anchor` names, if any, or `scroll`
 * pixels down, where its reader was. A painted face gives its `style` (`PageColors`) and whether it `isDark`; null
 * follows the device.
 */
data class PageContent(
    val html: String,
    val anchor: String = "",
    val scroll: Int = 0,
    val style: String = "",
    val isDark: Boolean? = null,
)

/**
 * Shows an entry page's HTML with the app's stylesheet. Images, fonts and the stylesheet come from the app's
 * assets; every link the user taps is handed to `onLink` instead of loading, except a link to a heading on the
 * page, which scrolls to it. `onScroll` hears how far down the page is, in pixels, whenever that changes.
 */
@Composable
fun PageWebView(
    content: PageContent,
    onLink: (PageLink) -> Unit,
    modifier: Modifier = Modifier,
    onScroll: (Int) -> Unit = {},
) {
    val document = remember(content.html, content.anchor, content.style) {
        PageTemplate.document(content.html, content.anchor, content.style)
    }
    val followLink by rememberUpdatedState(onLink)
    val hearScroll by rememberUpdatedState(onScroll)
    // A web view takes light or dark from its context's theme. A sheet's or a dialog's own context is dark whatever
    // the device says, so the page there would be light text on a light sheet: the activity's follows the device.
    // A painted face says which it needs, whatever the device's: Parchment's paper is light in dark mode too. The
    // view reads it once, so another face makes another view.
    val activity = LocalActivity.current
    key(content.isDark) {
        AndroidView(
            modifier = modifier,
            // Through the updated states, so the view always calls the screen's latest handlers.
            factory = { context ->
                pageView(themed(activity ?: context, content.isDark), { followLink(it) }, { hearScroll(it) })
            },
            update = { view -> show(view, document, content.scroll) },
            // A web view holds native memory that the garbage collector doesn't see: give it back when it goes.
            onRelease = WebView::destroy,
        )
    }
}

/** [context] in a light or a dark theme, or as it is for null. */
private fun themed(context: Context, isDark: Boolean?): Context = when (isDark) {
    null -> context
    true -> ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_NoActionBar)
    false -> ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Light_NoActionBar)
}

private fun pageView(context: Context, onLink: (PageLink) -> Unit, onScroll: (Int) -> Unit): WebView =
    pageView(context) { onLink(it) }.apply {
        setOnScrollChangeListener { _, _, down, _, _ -> onScroll(down) }
    }

/** Loads [document], opening [scroll] pixels down, unless the view shows it already. */
private fun show(view: WebView, document: String, scroll: Int) {
    // The tag remembers what the view shows, so drawing the screen again doesn't load the page again.
    if (view.tag == document) return
    view.tag = document
    (view.webViewClient as? PageClient)?.opensAt = scroll
    view.loadDataWithBaseURL(PageTemplate.ORIGIN, document, "text/html", "utf-8", null)
}

// JavaScript runs the pages' own two scripts: scrolling to a heading, and removing a picture the app lacks. The
// pages are built from the app's own catalog and from the words of the user's books. Those words are a stranger's:
// the `lore` module escapes every one, so none of them can be a script. The view loads nothing else.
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
    /** How far down the page being loaded opens, in pixels: where its reader was when they left it. */
    var opensAt = 0

    override fun onPageFinished(view: WebView, url: String?) {
        val place = opensAt.takeIf { it > 0 } ?: return
        // The page has no height to scroll through until it is laid out and ready to draw.
        view.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) = view.scrollTo(0, place)
        })
    }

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
