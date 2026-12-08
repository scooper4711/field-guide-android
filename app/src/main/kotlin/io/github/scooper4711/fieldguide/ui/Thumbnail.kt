package io.github.scooper4711.fieldguide.ui

import android.content.res.AssetManager
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.browser.Initials
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.PageResource
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An entry's stored icon in a list, or its initials when it has none (a creature's art comes from the user's PDFs). */
@Composable
fun Thumbnail(entry: EntrySummary, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val side = with(LocalDensity.current) { SIDE.roundToPx() }
    val picture by produceState(initialValue = Thumbnails.remembered(entry.image, side), entry.image, side) {
        if (value == null) value = withContext(Dispatchers.IO) { Thumbnails.picture(assets, entry.image, side) }
    }
    val shown = picture
    if (shown != null) {
        Image(shown, contentDescription = null, modifier = modifier.size(SIDE))
    } else {
        InitialsDisc(entry.name, modifier.size(SIDE))
    }
}

@Composable
private fun InitialsDisc(name: String, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center) {
        // Sized with the disc, not the reader's font size, so two wide letters stay inside it; and silent, since
        // the row reads the whole name.
        Text(Initials.of(name), Modifier.clearAndSetSemantics {},
             color = MaterialTheme.colorScheme.onSecondaryContainer,
             fontSize = with(LocalDensity.current) { LETTERS.toSp() },
             style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** How large a list shows a picture. */
private val SIDE = 40.dp

/** How tall the initials are in a disc of that size. */
private val LETTERS = 14.dp

/**
 * The lists' pictures, decoded at about the size they are shown and kept while they fit in an eighth of the app's
 * memory. The stored icons are 256 pixels a side: at full size a few hundred of them would take a hundred megabytes.
 */
private object Thumbnails {
    private val pictures = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.asAndroidBitmap().byteCount
    }

    fun remembered(image: String, side: Int): ImageBitmap? =
        PageResource.image(image)?.let { pictures.get(key(it, side)) }

    /** The stored picture `image` names, `side` pixels or a little more; null when there is none to read. */
    fun picture(assets: AssetManager, image: String, side: Int): ImageBitmap? {
        val file = PageResource.image(image) ?: return null
        pictures.get(key(file, side))?.let { return it }
        return try {
            val source = ImageDecoder.createSource(assets, "images/$file")
            val picture = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // A whole-number reduction that leaves at least `side` pixels: nothing is ever scaled up.
                decoder.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / max(1, side)))
            }.asImageBitmap()
            picture.also { pictures.put(key(file, side), it) }
        } catch (_: IOException) {
            null
        }
    }

    private fun key(file: String, side: Int) = "$side:$file"
}
