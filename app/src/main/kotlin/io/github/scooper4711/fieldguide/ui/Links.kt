package io.github.scooper4711.fieldguide.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import io.github.scooper4711.fieldguide.browser.LinkDestination
import io.github.scooper4711.fieldguide.browser.PeekPlacement

/**
 * What a link tapped on the open page does: the catalog's links show their page over it, beside the place tapped
 * (`PeekHost`); a web or mail link opens in the app for it.
 */
@Composable
fun pageLinkFollower(model: ScreenModel): (PageLink) -> Unit {
    val context = LocalContext.current
    return { link ->
        val destination = model.browser.peek(link.address, PeekPlacement.Point(link.place.x, link.place.y))
        if (destination is LinkDestination.Outside) openOutside(context, destination.address)
    }
}

/** What a link tapped on a page that shows over the open one does: an entry opens in full, a trait takes its place. */
@Composable
fun peekLinkFollower(model: ScreenModel): (PageLink) -> Unit {
    val context = LocalContext.current
    return { link ->
        val destination = model.browser.follow(link.address)
        if (destination is LinkDestination.Outside) openOutside(context, destination.address)
    }
}

/** Opens a web page or a mail address in the app for it; a link nothing on the device can open is left alone. */
fun openOutside(context: Context, link: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No app for it: the link stays a link.
    }
}
