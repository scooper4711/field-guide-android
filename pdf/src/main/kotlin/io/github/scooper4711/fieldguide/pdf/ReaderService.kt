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
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.IOException

// Only calls into Android, which no test on the JDK can make. What a reader does is in BookTask.

/**
 * Reads one book in a process of its own that has no permissions, no network and none of the app's files: a PDF from
 * anywhere is read by a big library, and whatever goes wrong in there stays in there. All it gets are three open
 * files: the book, a scratch file, and the pipe its pages go into. [BookOpener] is the other side.
 */
internal class ReaderService : Service() {
    override fun onCreate() = PDFBoxResourceLoader.init(this)

    override fun onBind(intent: Intent): IBinder =
        Messenger(Handler(Looper.getMainLooper()) { message ->
            BookTask(SentOrder(message.data), ::die).start()
            true
        }).binder

    /** One process a book: what one book did to the library's insides never meets the next. */
    override fun onDestroy() = die()

    private fun die() = Process.killProcess(Process.myPid())

    companion object {
        const val BOOK = "book"
        const val SCRATCH = "scratch"
        const val PAGES = "pages"
        const val LIMIT = "limit"
    }
}

private class SentOrder(private val sent: Bundle) : ReaderOrder {
    init {
        sent.classLoader = ParcelFileDescriptor::class.java.classLoader
    }

    override val limitMillis = sent.getLong(ReaderService.LIMIT)
    override fun openPages() = ParcelFileDescriptor.AutoCloseOutputStream(file(ReaderService.PAGES))
    override fun openBook() = DescriptorFile(file(ReaderService.BOOK))
    override fun openScratch() = DescriptorFile(file(ReaderService.SCRATCH))

    private fun file(name: String): ParcelFileDescriptor {
        // The typed getter is newer than Android 10.
        @Suppress("DEPRECATION")
        return sent.getParcelable(name) ?: throw IOException("no file for $name")
    }
}
