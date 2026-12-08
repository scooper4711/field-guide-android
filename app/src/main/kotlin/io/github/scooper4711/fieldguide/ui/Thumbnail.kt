package io.github.scooper4711.fieldguide.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.PageResource
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An entry's stored icon in a list, or its initial when it has none (a creature's art comes from the user's PDFs). */
@Composable
fun Thumbnail(entry: EntrySummary, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val picture by produceState(initialValue = Thumbnails.remembered(entry.image), entry.image) {
        if (value == null) value = withContext(Dispatchers.IO) { Thumbnails.picture(assets, entry.image) }
    }
    val shown = picture
    if (shown != null) {
        Image(shown, contentDescription = null, modifier = modifier.size(40.dp))
    } else {
        Initial(entry.name, modifier.size(40.dp))
    }
}

@Composable
private fun Initial(name: String, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/** The lists' pictures, decoded once and kept while there is room. */
private object Thumbnails {
    private val pictures = LruCache<String, ImageBitmap>(400)

    fun remembered(image: String): ImageBitmap? = PageResource.image(image)?.let(pictures::get)

    /** The stored picture `image` names, or null when it names none or the file can't be read. */
    fun picture(assets: AssetManager, image: String): ImageBitmap? {
        val file = PageResource.image(image) ?: return null
        pictures.get(file)?.let { return it }
        return try {
            val picture = assets.open("images/$file").use(BitmapFactory::decodeStream)?.asImageBitmap()
            picture?.also { pictures.put(file, it) }
        } catch (_: IOException) {
            null
        }
    }
}
