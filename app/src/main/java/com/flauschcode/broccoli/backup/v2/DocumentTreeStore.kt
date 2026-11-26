package com.flauschcode.broccoli.backup.v2

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * A folder the user picked with the Storage Access Framework (e.g. Download/Broccoli, synced by Syncthing).
 * Directory listings are cached per run, since every SAF lookup is a provider query. Files are written to a hidden
 * partial file and renamed into place, so a sync tool never picks up half a file.
 */
class DocumentTreeStore(private val context: Context, treeUri: Uri) : BackupStore {

    private val resolver = context.contentResolver
    private val root: DocumentFile = DocumentFile.fromTreeUri(context, treeUri)?.takeIf { it.canWrite() || it.canRead() }
        ?: throw IllegalStateException("The backup folder is not accessible anymore")
    private val dirs = mutableMapOf("" to root)
    private val listings = mutableMapOf<String, MutableMap<String, DocumentFile>>()

    private fun split(path: String) = path.substringBeforeLast('/', "") to path.substringAfterLast('/')

    private fun dir(path: String, create: Boolean): DocumentFile? {
        dirs[path]?.let { return it }
        val (parentPath, name) = split(path)
        val parent = dir(parentPath, create) ?: return null
        val existing = children(parentPath)[name]?.takeIf { it.isDirectory }
        val d = existing ?: if (create) parent.createDirectory(name)?.also { children(parentPath)[name] = it } else null
        return d?.also { dirs[path] = it }
    }

    private fun children(dirPath: String): MutableMap<String, DocumentFile> = listings.getOrPut(dirPath) {
        val d = dirs[dirPath] ?: dir(dirPath, false)
        d?.listFiles()?.filter { it.name != null }?.associateBy { it.name!! }?.toMutableMap() ?: mutableMapOf()
    }

    private fun find(path: String): DocumentFile? {
        val (d, name) = split(path)
        if (dir(d, false) == null) return null
        return children(d)[name]?.takeIf { it.isFile }
    }

    override fun read(path: String): ByteArray? = open(path)?.use { it.readBytes() }

    override fun open(path: String): InputStream? = find(path)?.let { resolver.openInputStream(it.uri) }

    override fun write(path: String, bytes: ByteArray) = put(path) { it.write(bytes) }

    override fun copyIn(path: String, source: File) = put(path) { out -> source.inputStream().use { it.copyTo(out) } }

    private fun put(path: String, body: (OutputStream) -> Unit) {
        val (dirPath, name) = split(path)
        val d = dir(dirPath, true) ?: throw IllegalStateException("Cannot create $dirPath")
        val listing = children(dirPath)
        val existing = listing[name]

        val partialName = ".$name.partial"
        listing[partialName]?.delete()
        val partial = d.createFile("application/octet-stream", partialName)
        if (partial != null) {
            resolver.openOutputStream(partial.uri, "wt")!!.use(body)
            existing?.delete()
            val renamed = try { DocumentsContract.renameDocument(resolver, partial.uri, name) } catch (e: Exception) { null }
            if (renamed != null) {
                listing.remove(partialName)
                listing[name] = DocumentFile.fromSingleUri(context, renamed)!!
                return
            }
            partial.delete()
        }
        // Providers without rename support: write in place.
        val target = listing[name]?.takeIf { it.exists() } ?: d.createFile(mimeOf(name), name) ?: throw IllegalStateException("Cannot create $path")
        resolver.openOutputStream(target.uri, "wt")!!.use(body)
        listing[name] = target
    }

    override fun delete(path: String) {
        val (d, name) = split(path)
        find(path)?.delete()
        listings[d]?.remove(name)
    }

    override fun list(dir: String): List<String> = if (dir(dir, false) == null) emptyList() else children(dir).keys.toList()

    private fun mimeOf(name: String) = when {
        name.endsWith(".json") -> "application/json"
        name.endsWith(".jpg") -> "image/jpeg"
        else -> "application/octet-stream"
    }
}
