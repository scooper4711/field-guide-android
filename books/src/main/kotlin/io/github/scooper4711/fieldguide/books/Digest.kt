package io.github.scooper4711.fieldguide.books

import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** SHA-256, in hexadecimal. */
object Digest {
    private const val PIECE = 1 shl 16

    fun of(text: String): String = hexadecimal(sha256().digest(text.toByteArray()))

    /** The digest of all `stream` gives, read a piece at a time, since a book can be larger than the app's memory. */
    @Throws(IOException::class)
    fun of(stream: InputStream): String {
        val digest = sha256()
        val piece = ByteArray(PIECE)
        while (true) {
            val count = stream.read(piece)
            if (count < 0) return hexadecimal(digest.digest())
            digest.update(piece, 0, count)
        }
    }

    private fun sha256(): MessageDigest = MessageDigest.getInstance("SHA-256")

    private fun hexadecimal(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
