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

// Only calls into Android, which no test on the JDK can make. What decides anything is in BookSession, ScratchFiles
// and ReaderStart.

/**
 * Reads the user's PDFs, one at a time, each in a new [ReaderService]. A book may take `limitMillis`.
 */
class BookOpener(private val context: Context, private val limitMillis: Long) {
    private val session = BookSession(ScratchFiles(context.cacheDir, DeviceDisk(context)), limitMillis)

    /** Reads the book, on the caller's thread: never the main one. The caller closes `book`. */
    fun read(book: ParcelFileDescriptor, watch: ReadingWatch): Reading =
        session.read(book.statSize, watch) { scratch -> ReaderProcess(context, book, scratch, limitMillis) }
}

private class DeviceDisk(private val context: Context) : ScratchDisk<ParcelFileDescriptor> {
    private val storage = context.getSystemService(StorageManager::class.java)

    override fun freeBytes() = storage.getAllocatableBytes(storage.getUuidForPath(context.cacheDir))

    override fun open(file: File): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE)

    override fun reserve(file: ParcelFileDescriptor, bytes: Long) = storage.allocateBytes(file.fileDescriptor, bytes)
}

private class ReaderProcess(
    private val context: Context, private val book: ParcelFileDescriptor, private val scratch: ParcelFileDescriptor,
    private val limitMillis: Long, pipe: Array<ParcelFileDescriptor> = ParcelFileDescriptor.createPipe(),
) : RemoteReader, ReaderHost, ServiceConnection, BytePipe by DescriptorPipe(pipe[0]) {
    private val pages = pipe[0]
    private val reply = pipe[1]
    private val process = ReaderStart<IBinder>(this)

    override fun start() {
        // The app's own copy of the pipe's end goes at once: only then does a dead reader end the stream.
        reply.use {
            try {
                Messenger(process.await()).send(order())
            } catch (error: RemoteException) {
                throw IOException("asking the reader: it died", error)
            }
        }
    }

    override fun close() = pages.use { process.close() }

    override fun bind(name: String): Boolean {
        val service = Intent(context, ReaderService::class.java)
        return context.bindIsolatedService(service, Context.BIND_AUTO_CREATE, name, Runnable::run, this)
    }

    override fun unbind() = context.unbindService(this)

    override fun onServiceConnected(name: ComponentName, service: IBinder) = process.arrived(service)

    override fun onServiceDisconnected(name: ComponentName) = process.died()

    private fun order() = Message.obtain().apply {
        data = Bundle().apply {
            putParcelable(ReaderService.BOOK, book)
            putParcelable(ReaderService.SCRATCH, scratch)
            putParcelable(ReaderService.PAGES, reply)
            putLong(ReaderService.LIMIT, limitMillis)
        }
    }
}
