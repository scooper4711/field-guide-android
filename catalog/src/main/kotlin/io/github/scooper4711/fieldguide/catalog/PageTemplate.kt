package io.github.scooper4711.fieldguide.catalog

/**
 * Wraps a page body in a document that loads the app's stylesheet.
 *
 * The catalog's pages name their images, fonts and stylesheet `fieldguide:///…`, the scheme the Apple apps serve.
 * Android's web view serves an app's own files under an https origin instead, so `hosted` rewrites them.
 */
object PageTemplate {
    /** The origin pages load from: the one androidx.webkit reserves for an app's own files. It is never fetched. */
    const val ORIGIN = "https://appassets.androidplatform.net/"
    private const val SCHEME = "fieldguide:///"

    /**
     * `body` as a page, which scrolls to the element with the id `anchor` once loaded; "" stays at the top. `style`
     * is a stylesheet laid over the app's, such as a painted panel's colors; "" adds none.
     */
    fun document(body: String, anchor: String = "", style: String = ""): String = hosted(
        """
        <!doctype html><html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <link rel="stylesheet" href="${SCHEME}style/entry.css">${styled(style)}${scrolling(to = anchor)}</head>
        <body>$body</body></html>
        """.trimIndent(),
    )

    /** `text`, a page or the stylesheet, with its `fieldguide:///` addresses under `ORIGIN`. */
    fun hosted(text: String): String = text.replace(SCHEME, ORIGIN)

    /** Whether a link goes to a heading of the page itself (`#id`), which the web view scrolls to. */
    fun isAnchor(url: String): Boolean = url.startsWith("$ORIGIN#")

    /** The stylesheet in a style element; the app writes it, so it holds no `</style>` to break out with. */
    private fun styled(style: String): String =
        if (style.isEmpty()) "" else "<style>${style.replace("</", "<\\/")}</style>"

    /**
     * A script that scrolls to `anchor` once the page and its images are laid out. The id goes in percent-encoded,
     * so no id can break out of the script's string.
     */
    private fun scrolling(to: String): String {
        if (to.isEmpty()) return ""
        return "<script>addEventListener(\"load\", () => document.getElementById(decodeURIComponent(" +
            "\"${percentEncoded(to)}\"))?.scrollIntoView())</script>"
    }

    /** `text` with everything but ASCII letters and digits percent-encoded. */
    private fun percentEncoded(text: String): String = text.toByteArray().joinToString("") { byte ->
        val character = byte.toInt().toChar()
        if (character in 'a'..'z' || character in 'A'..'Z' || character in '0'..'9') character.toString()
        else "%%%02X".format(byte.toInt() and 0xFF)
    }
}

/** Which of the app's bundled files a page's request, or a list's picture, asks for. */
object PageResource {
    private const val STYLESHEET = "style/entry.css"
    private const val IMAGES = "images/"
    private const val FONTS = "fonts/"

    private val mimeTypes = mapOf(
        "css" to "text/css", "webp" to "image/webp", "png" to "image/png", "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg", "svg" to "image/svg+xml", "woff2" to "font/woff2", "ttf" to "font/ttf",
    )

    /** Whether `file` is the stylesheet, whose addresses need `PageTemplate.hosted`. */
    fun isStylesheet(file: String): Boolean = file == STYLESHEET

    /**
     * The bundled file a request's path (percent-decoded, such as `/images/rexard/a.webp`) asks for, or null when
     * the app has none: a creature's art and an item's deck art come from the user's PDFs in the Apple apps, so a
     * creature has no picture here and an item shows its stored icon.
     */
    fun file(path: String): String? {
        val relative = path.removePrefix("/")
        return when {
            ".." in relative -> null
            relative == STYLESHEET -> STYLESHEET
            relative.startsWith(FONTS) -> relative
            relative.startsWith(IMAGES) -> image(relative.removePrefix(IMAGES))?.let { IMAGES + it }
            else -> null
        }
    }

    /** The stored picture an entry's `image` names, a path inside the images folder, or null when it has none. */
    fun image(image: String): String? {
        val item = ItemArtPath.of(image)
        return when {
            ".." in image -> null
            item != null -> item.fallback.ifEmpty { null }
            image.isEmpty() || image.startsWith(CREATURE) -> null
            else -> image
        }
    }

    fun mimeType(file: String): String =
        mimeTypes[file.substringAfterLast('.', "").lowercase()] ?: "application/octet-stream"

    private const val CREATURE = "creature/"
}
