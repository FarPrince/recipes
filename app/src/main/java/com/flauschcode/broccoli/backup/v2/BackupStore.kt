package com.flauschcode.broccoli.backup.v2

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Where a backup lives. Paths use "/" and are relative to the backup root, e.g. "recipes/soup-1a2b3c4d.json". */
interface BackupStore {
    fun read(path: String): ByteArray?
    fun open(path: String): InputStream?
    fun write(path: String, bytes: ByteArray)
    fun copyIn(path: String, source: File)
    fun delete(path: String)
    /** File names (not paths) directly inside [dir]. */
    fun list(dir: String): List<String>
}

/** A plain directory. Used for tests and for extracted zips. */
class FileStore(private val root: File) : BackupStore {
    private fun f(path: String) = File(root, path)
    override fun read(path: String) = f(path).takeIf { it.isFile }?.readBytes()
    override fun open(path: String): InputStream? = f(path).takeIf { it.isFile }?.inputStream()
    override fun write(path: String, bytes: ByteArray) {
        val target = f(path)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }
    override fun copyIn(path: String, source: File) {
        f(path).parentFile?.mkdirs()
        source.copyTo(f(path), overwrite = true)
    }
    override fun delete(path: String) { f(path).delete() }
    override fun list(dir: String): List<String> = f(dir).list()?.toList() ?: emptyList()
}

/** Write only: streams everything into one zip. */
class ZipWriteStore(out: OutputStream) : BackupStore, AutoCloseable {
    private val zip = ZipOutputStream(out.buffered())
    private val written = mutableSetOf<String>()
    override fun read(path: String): ByteArray? = null
    override fun open(path: String): InputStream? = null
    override fun write(path: String, bytes: ByteArray) {
        if (!written.add(path)) return
        zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry()
    }
    override fun copyIn(path: String, source: File) {
        if (!written.add(path)) return
        zip.putNextEntry(ZipEntry(path)); source.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
    }
    override fun delete(path: String) {}
    override fun list(dir: String): List<String> = emptyList()
    override fun close() { zip.close() }
}

object Zips {
    /**
     * Extracts [input] into [dir], refusing entries that would escape it. Returns false when the stream is not a zip.
     * A zip that wraps everything in one top level folder (as when someone zips the backup folder) is unwrapped.
     */
    fun extract(input: InputStream, dir: File): Boolean {
        dir.mkdirs()
        val root = dir.canonicalFile
        var any = false
        ZipInputStream(input.buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                any = true
                val target = File(dir, entry.name).canonicalFile
                if (!target.path.startsWith(root.path + File.separator)) continue
                if (entry.isDirectory) { target.mkdirs(); continue }
                target.parentFile?.mkdirs()
                target.outputStream().use { zis.copyTo(it) }
            }
        }
        return any
    }

    /** The folder inside [dir] that holds manifest.json, if any (the root or a single wrapping folder). */
    fun backupRoot(dir: File): File? {
        if (File(dir, BackupFormat.MANIFEST).isFile) return dir
        val children = dir.listFiles()?.filter { it.isDirectory } ?: return null
        return children.firstOrNull { File(it, BackupFormat.MANIFEST).isFile }
    }
}
