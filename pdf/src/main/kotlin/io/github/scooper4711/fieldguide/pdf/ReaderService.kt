package io.github.scooper4711.fieldguide.pdf

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.IOException
import kotlin.concurrent.thread

/**
 * Reads one book in a process of its own that has no permissions, no network and none of the app's files: a PDF from
 * anywhere is read by a big library, and whatever goes wrong in there stays in there. All it gets are three open
 * files: the book, a scratch file, and the pipe its pages go into. [BookOpener] is the other side.
 */
internal class ReaderService : Service() {
    override fun onBind(intent: Intent): IBinder =
        Messenger(Handler(Looper.getMainLooper()) { message ->
            val order = message.data
            thread(name = "book") { read(order) }
            true
        }).binder

    /** One process a book: what one book did to the library's insides never meets the next. */
    override fun onDestroy() = Process.killProcess(Process.myPid())

    private fun read(order: Bundle) {
        thread(name = "limit", isDaemon = true) {
            SystemClock.sleep(order.getLong(LIMIT))
            Process.killProcess(Process.myPid())
        }
        PDFBoxResourceLoader.init(this)
        try {
            file(order, BOOK).use { book ->
                file(order, SCRATCH).use { scratch ->
                    ParcelFileDescriptor.AutoCloseOutputStream(file(order, PAGES)).use { pipe ->
                        val pages = PageWriter(pipe)
                        val source = DescriptorFile(book.fileDescriptor)
                        val reader = BookReader(source, source.length, DescriptorFile(scratch.fileDescriptor))
                        pages.end(reader.read(pages))
                    }
                }
            }
        } catch (_: IOException) {
            // The app doesn't listen anymore, or gave a file that is none: a stream without a verdict says so.
        }
    }

    private fun file(order: Bundle, name: String): ParcelFileDescriptor {
        order.classLoader = ParcelFileDescriptor::class.java.classLoader
        // The typed getter is newer than Android 10.
        @Suppress("DEPRECATION")
        return order.getParcelable(name) ?: throw IOException("no file for $name")
    }

    companion object {
        const val BOOK = "book"
        const val SCRATCH = "scratch"
        const val PAGES = "pages"
        const val LIMIT = "limit"
    }
}
