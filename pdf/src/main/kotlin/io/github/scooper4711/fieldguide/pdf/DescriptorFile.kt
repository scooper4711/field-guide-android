package io.github.scooper4711.fieldguide.pdf

import android.system.ErrnoException
import android.system.Os
import java.io.FileDescriptor
import java.io.IOException

/** An open file, which must be one with places in it: a pipe has none. */
internal class DescriptorFile(private val descriptor: FileDescriptor) : PlacedFile() {
    val length: Long = calling { Os.fstat(descriptor).st_size }

    override fun readSome(position: Long, bytes: ByteArray, from: Int): Int =
        calling { Os.pread(descriptor, bytes, from, bytes.size - from, position) }

    override fun writeSome(position: Long, bytes: ByteArray, from: Int): Int =
        calling { Os.pwrite(descriptor, bytes, from, bytes.size - from, position) }

    private fun <T> calling(system: () -> T): T =
        try {
            system()
        } catch (error: ErrnoException) {
            throw IOException(error.message, error)
        }
}
