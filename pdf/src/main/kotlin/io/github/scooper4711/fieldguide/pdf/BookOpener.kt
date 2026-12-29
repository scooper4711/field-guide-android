package io.github.scooper4711.fieldguide.pdf

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.storage.StorageManager
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** What the app wants to know and decide while a book is being read. */
interface ReadingWatch {
    /** Page `number` of `count` has been read. */
    fun onPage(number: Int, count: Int)

    /** Asked a few times a second: true stops the reading. */
    val isCanceled: Boolean
}

/**
 * Reads the user's PDFs, one at a time, each in a new [ReaderService]. A book may take `limitMillis`; then the reader
 * stops itself, and the app stops waiting for it shortly after.
 */
class BookOpener(private val context: Context, private val limitMillis: Long) {
    /** Reads the book, on the caller's thread: never the main one. The caller closes `book`. */
    fun read(book: ParcelFileDescriptor, watch: ReadingWatch): Reading {
        return try {
            scratch().use { scratch ->
                if (hasRoom(scratch, book.statSize)) read(book, scratch, watch) else Reading(Verdict.NO_ROOM)
            }
        } catch (_: IOException) {
            Reading(Verdict.NOT_THIS_TIME)
        }
    }

    private fun read(book: ParcelFileDescriptor, scratch: ParcelFileDescriptor, watch: ReadingWatch): Reading {
        val (pages, reply) = ParcelFileDescriptor.createPipe()
        val reader = ReaderConnection(context)
        return pages.use {
            try {
                // The app's own copy of the pipe's end goes at once: only then does a dead reader end the stream.
                reply.use { reader.send(order(book, scratch, reply)) }
                val patience = Patience(limitMillis + GRACE_MILLIS) { watch.isCanceled }
                PageReader(PatientStream(pages.fileDescriptor, patience)).reading(watch::onPage)
            } finally {
                reader.close()
            }
        }
    }

    /** Reserves the book's size for the scratch file, which grows about as big, so the disk isn't full halfway. */
    private fun hasRoom(scratch: ParcelFileDescriptor, bytes: Long): Boolean {
        if (bytes < 0) throw IOException("the book is no file with a size")
        return try {
            context.getSystemService(StorageManager::class.java).allocateBytes(scratch.fileDescriptor, bytes)
            true
        } catch (_: IOException) {
            false
        }
    }

    /** A scratch file in the app's own cache without a name: it is gone when the last one closes it, however. */
    private fun scratch(): ParcelFileDescriptor {
        val file = File.createTempFile("book", null, context.cacheDir)
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE)
        } finally {
            file.delete()
        }
    }

    private fun order(book: ParcelFileDescriptor, scratch: ParcelFileDescriptor, pages: ParcelFileDescriptor) =
        Message.obtain().apply {
            data = Bundle().apply {
                putParcelable(ReaderService.BOOK, book)
                putParcelable(ReaderService.SCRATCH, scratch)
                putParcelable(ReaderService.PAGES, pages)
                putLong(ReaderService.LIMIT, limitMillis)
            }
        }

    private companion object {
        /** How much longer the app waits than the reader may take. */
        const val GRACE_MILLIS = 5_000L
    }
}

/** The way to a new reader in a process of its own, which ends when this is closed. */
private class ReaderConnection(private val context: Context) : ServiceConnection {
    private val binder = CompletableFuture<IBinder>()

    /** Starts the reader, waits for it and gives it its order. */
    fun send(order: Message) {
        val service = Intent(context, ReaderService::class.java)
        val name = UUID.randomUUID().toString()
        if (!context.bindIsolatedService(service, Context.BIND_AUTO_CREATE, name, Runnable::run, this)) {
            throw IOException("starting the reader: refused")
        }
        try {
            Messenger(binder.get(START_SECONDS, TimeUnit.SECONDS)).send(order)
        } catch (error: TimeoutException) {
            throw IOException("starting the reader: too slow", error)
        } catch (error: ExecutionException) {
            throw IOException("starting the reader: it died", error)
        } catch (error: RemoteException) {
            throw IOException("asking the reader: it died", error)
        }
    }

    /** Android wants this also after it refused to bind, but not when it was never asked, which can't happen here. */
    fun close() = context.unbindService(this)

    override fun onServiceConnected(name: ComponentName, service: IBinder) {
        binder.complete(service)
    }

    override fun onServiceDisconnected(name: ComponentName) {
        binder.completeExceptionally(IOException("the reader died"))
    }

    private companion object {
        const val START_SECONDS = 20L
    }
}
