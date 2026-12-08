package io.github.scooper4711.fieldguide.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import io.github.scooper4711.fieldguide.CatalogViewModel

/** What a tapped link does: the catalog's links open in the app, a web link in the browser. */
@Composable
fun linkFollower(model: CatalogViewModel): (String) -> Unit {
    val context = LocalContext.current
    return { link -> if (!model.follow(link)) openOutside(context, link) }
}

/** Opens a web link from a page in the browser; a link nothing on the device can open is left alone. */
fun openOutside(context: Context, link: String) {
    if (!link.startsWith("https://") && !link.startsWith("http://")) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser: the link stays a link.
    }
}
