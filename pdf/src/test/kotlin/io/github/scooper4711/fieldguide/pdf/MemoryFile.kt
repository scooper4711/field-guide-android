package io.github.scooper4711.fieldguide.pdf

import java.io.IOException

/** A file in memory that moves a few bytes at a time, as a real one may, and fails when told to. */
internal class MemoryFile(var bytes: ByteArray = ByteArray(0), private val atOnce: Int = 1000) : PlacedFile() {
    override val length = bytes.size.toLong()
    var isBroken = false
    var isFull = false

    /** Fails once, when a read reaches this place, and works again after it. */
    var failsOnceAt = -1L

    override fun readSome(position: Long, bytes: ByteArray, from: Int): Int {
        if (isBroken) throw IOException("the disk is gone")
        if (failsOnceAt in position..<position + bytes.size - from) {
            failsOnceAt = -1
            throw IOException("the disk was away for a moment")
        }
        val count = minOf(atOnce, bytes.size - from, (this.bytes.size - position).toInt()).coerceAtLeast(0)
        this.bytes.copyInto(bytes, from, position.toInt(), position.toInt() + count)
        return count
    }

    override fun writeSome(position: Long, bytes: ByteArray, from: Int): Int {
        if (isFull) return 0
        if (isBroken) throw IOException("the disk is gone")
        val count = minOf(atOnce, bytes.size - from)
        if (position + count > this.bytes.size) this.bytes = this.bytes.copyOf((position + count).toInt())
        bytes.copyInto(this.bytes, position.toInt(), from, from + count)
        return count
    }
}
