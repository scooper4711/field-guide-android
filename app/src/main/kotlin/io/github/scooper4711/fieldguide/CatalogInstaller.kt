package io.github.scooper4711.fieldguide

import android.content.Context
import java.io.File
import java.io.IOException

/** Puts the catalog the app was built with where SQLite can open it: in a file, which an asset is not. */
class CatalogInstaller(private val context: Context) {
    /** The installed catalog's path. This build's catalog is copied out of the assets first when it isn't there. */
    fun install(): String = synchronized(LOCK) {
        val version = context.assets.open(VERSION_ASSET).bufferedReader().use { it.readText().trim() }
        val folder = File(context.noBackupFilesDir, "catalog").apply { mkdirs() }
        val installed = File(folder, "catalog-$version.sqlite")
        if (!installed.isFile) {
            folder.listFiles().orEmpty().forEach(File::delete)
            copyCatalog(to = installed)
        }
        installed.path
    }

    /** Copied under another name first, so a copy cut short is never taken for the catalog. */
    private fun copyCatalog(to: File) {
        val partial = File(to.parentFile, "${to.name}.partial")
        context.assets.open(CATALOG_ASSET).use { source ->
            partial.outputStream().use { source.copyTo(it, bufferSize = 1 shl 20) }
        }
        if (!partial.renameTo(to)) throw IOException("Installing the catalog failed: couldn't rename $partial")
    }

    private companion object {
        /** The browser and the user's books both ask for it, each on a thread of its own. */
        val LOCK = Any()
        const val CATALOG_ASSET = "catalog.sqlite"
        const val VERSION_ASSET = "catalog.version"
    }
}
