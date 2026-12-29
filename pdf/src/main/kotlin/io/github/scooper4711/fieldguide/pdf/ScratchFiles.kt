package io.github.scooper4711.fieldguide.pdf

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** What a scratch file needs from the device. */
internal interface ScratchDisk<F : Closeable> {
    /** How many bytes the app could reserve now. */
    fun freeBytes(): Long

    /** Opens a file to read and write. */
    fun open(file: File): F

    /** Reserves `bytes` for an open file that still has its name. */
    fun reserve(file: F, bytes: Long)
}

/** The scratch files of the app's own cache, `folder`: one at a time. */
internal class ScratchFiles<F : Closeable>(private val folder: File, private val disk: ScratchDisk<F>) {
    fun hasRoom(bytes: Long): Boolean = disk.freeBytes() >= bytes

    /**
     * A scratch file with `bytes` reserved, so the disk isn't full halfway. Android needs its name for that. Then the
     * name goes, so the file is gone when the last one closes it, however that happens.
     */
    fun make(bytes: Long): F {
        sweep()
        val file = File.createTempFile(PREFIX, null, folder)
        try {
            return reserved(disk.open(file), bytes)
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }

    private fun reserved(scratch: F, bytes: Long): F {
        try {
            disk.reserve(scratch, bytes)
        } catch (error: IOException) {
            scratch.close()
            throw error
        }
        return scratch
    }

    /** Removes what an app killed between making a scratch file and taking its name away has left. */
    private fun sweep() {
        folder.listFiles { file -> file.name.startsWith(PREFIX) }?.forEach { it.delete() }
    }

    private companion object {
        const val PREFIX = "pdf-scratch"
    }
}
