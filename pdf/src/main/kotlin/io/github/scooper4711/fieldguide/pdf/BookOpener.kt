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
import java.nio.file.Files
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
    private val storage = context.getSystemService(StorageManager::class.java)

    /** Reads the book, on the caller's thread: never the main one. The caller closes `book`. */
    fun read(book: ParcelFileDescriptor, watch: ReadingWatch): Reading {
        return try {
            if (!hasRoom(book.statSize)) return Reading(Verdict.NO_ROOM)
            scratch(book.statSize).use { scratch -> read(book, scratch, watch) }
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

    /** The scratch file grows about as big as the book. */
    private fun hasRoom(bytes: Long): Boolean {
        if (bytes < 0) throw IOException("the book is no file with a size")
        return storage.getAllocatableBytes(storage.getUuidForPath(context.cacheDir)) >= bytes
    }

    /**
     * A scratch file in the app's own cache, with `bytes` reserved so the disk isn't full halfway. Android needs its
     * name for that. Then the name goes, so the file is gone when the last one closes it, however that happens.
     */
    private fun scratch(bytes: Long): ParcelFileDescriptor {
        sweep()
        val file = File.createTempFile(SCRATCH, null, context.cacheDir)
        try {
            val scratch = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE)
            try {
                storage.allocateBytes(scratch.fileDescriptor, bytes)
            } catch (error: IOException) {
                scratch.close()
                throw error
            }
            return scratch
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }

    /** Removes what an app killed between making a scratch file and taking its name away has left. */
    private fun sweep() {
        context.cacheDir.listFiles { file -> file.name.startsWith(SCRATCH) }?.forEach { it.delete() }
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
        const val SCRATCH = "pdf-scratch"

        /** How much longer the app waits than the reader may take. */
        const val GRACE_MILLIS = 5_000L
    }
}

/** The way to a new reader in a process of its own, which ends when this is closed. */
private class ReaderConnection(private val context: Context) : ServiceConnection {
    private val binder = CompletableFuture<IBinder>()
    private var isBound = false

    /** Starts the reader, waits for it and gives it its order. */
    fun send(order: Message) {
        try {
            bind()
            Messenger(binder.get(START_SECONDS, TimeUnit.SECONDS)).send(order)
        } catch (error: TimeoutException) {
            throw IOException("starting the reader: too slow", error)
        } catch (error: ExecutionException) {
            throw IOException("starting the reader: it died", error)
        } catch (error: RemoteException) {
            throw IOException("asking the reader: it died", error)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("starting the reader: interrupted", error)
        }
    }

    /** Asks for a process of its own by a name nobody had before: letters and digits are all Android takes in it. */
    private fun bind() {
        val service = Intent(context, ReaderService::class.java)
        val name = UUID.randomUUID().toString().replace("-", "")
        val isStarting = context.bindIsolatedService(service, Context.BIND_AUTO_CREATE, name, Runnable::run, this)
        // Android wants the binding undone also when it says no.
        isBound = true
        if (!isStarting) throw IOException("starting the reader: refused")
    }

    fun close() {
        if (isBound) context.unbindService(this)
        isBound = false
    }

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
