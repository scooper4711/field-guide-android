package io.github.scooper4711.fieldguide.pdf

import java.io.Closeable
import java.io.File
import java.io.IOException

/** A disk that gives out no real files, and remembers what it was asked. */
internal class MemoryDisk : ScratchDisk<MemoryDisk.Opened> {
    class Opened(val file: File) : Closeable {
        var closings = 0
        override fun close() {
            closings++
        }
    }

    var free = Long.MAX_VALUE
    var refusal: IOException? = null
    var reserved = 0L
    val opened = mutableListOf<Opened>()

    override fun freeBytes() = free
    override fun open(file: File) = Opened(file).also { opened += it }

    /** Refuses a file without its name, as Android does. */
    override fun reserve(file: Opened, bytes: Long) {
        refusal?.let { throw it }
        if (!file.file.exists()) throw IOException("no such file")
        reserved = bytes
    }
}
