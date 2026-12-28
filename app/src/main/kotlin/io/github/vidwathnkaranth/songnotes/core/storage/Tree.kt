package io.github.vidwathnkaranth.songnotes.core.storage

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class Entry(val name: String, val isFolder: Boolean)

/**
 * The library folder, addressed by paths such as `Songs/Vatapi/song.json`.
 * [SafTree] is the real one. [FileTree] is an ordinary folder, used by the recovery tests.
 */
interface Tree {
    /** Null when the folder does not exist. */
    fun list(path: String): List<Entry>?

    /** Throws [FileNotFoundException] when missing, another [IOException] when unreadable. */
    fun open(path: String): InputStream

    /** Creates or replaces a file. The parent folder must exist. */
    fun write(path: String, block: (OutputStream) -> Unit)
    fun makeFolder(path: String)

    /** Moves a file or folder. [to] must not exist yet. */
    fun move(from: String, to: String)
    fun delete(path: String)

    fun readText(path: String): String = open(path).use { it.readBytes().decodeToString() }
    fun writeText(path: String, text: String) = write(path) { it.write(text.encodeToByteArray()) }
}

fun String.parent() = substringBeforeLast('/', "")
fun String.leaf() = substringAfterLast('/')

class FileTree(private val root: File) : Tree {
    override fun list(path: String) =
        File(root, path).listFiles()?.map { Entry(it.name, it.isDirectory) }

    override fun open(path: String): InputStream = File(root, path).inputStream()

    override fun write(path: String, block: (OutputStream) -> Unit) =
        File(root, path).outputStream().use(block)

    override fun makeFolder(path: String) {
        File(root, path).mkdirs()
    }

    override fun move(from: String, to: String) {
        if (!File(root, from).renameTo(File(root, to))) throw IOException("Could not move $from")
    }

    override fun delete(path: String) {
        File(root, path).deleteRecursively()
    }
}

/**
 * A folder the user picked with Android's folder picker.
 *
 * On the phone's own storage and on SD cards a document id is simply `volume:path`, so any file
 * can be addressed directly. That avoids the slow lookup of every name on the way down, and is why
 * [accepts] turns away folders from cloud apps, whose ids mean something else.
 */
class SafTree(context: Context, private val treeUri: Uri, private val rootId: String) : Tree {
    private val resolver = context.contentResolver

    fun uri(path: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id(path))

    private fun id(path: String) = when {
        path.isEmpty() -> rootId
        rootId.endsWith(":") -> rootId + path
        else -> "$rootId/$path"
    }

    override fun list(path: String): List<Entry>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, id(path))
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        return try {
            resolver.query(children, columns, null, null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) add(Entry(c.getString(0), c.getString(1) == Document.MIME_TYPE_DIR))
                }
            }
        } catch (_: FileNotFoundException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    override fun open(path: String): InputStream =
        ParcelFileDescriptor.AutoCloseInputStream(descriptor(path, "r"))

    private fun descriptor(path: String, mode: String): ParcelFileDescriptor = try {
        resolver.openFileDescriptor(uri(path), mode) ?: throw FileNotFoundException(path)
    } catch (e: IllegalArgumentException) {
        throw FileNotFoundException(path).apply { initCause(e) }
    } catch (e: SecurityException) {
        throw FileNotFoundException(path).apply { initCause(e) }
    }

    override fun write(path: String, block: (OutputStream) -> Unit) {
        val fd = try {
            descriptor(path, "wt")
        } catch (_: FileNotFoundException) {
            create(path, "application/octet-stream")
            descriptor(path, "wt")
        }
        fd.use {
            FileOutputStream(it.fileDescriptor).run {
                block(this)
                flush()
                this.fd.sync()
            }
        }
    }

    override fun makeFolder(path: String) {
        if (path.isEmpty() || list(path) != null) return
        makeFolder(path.parent())
        create(path, Document.MIME_TYPE_DIR)
    }

    private fun create(path: String, mime: String) {
        val made = saf { DocumentsContract.createDocument(resolver, uri(path.parent()), mime, path.leaf()) }
            ?: throw IOException("Could not create $path")
        // Android adds " (1)" when the name is taken, which would leave a file nobody looks for.
        if (!isNamed(DocumentsContract.getDocumentId(made), path)) {
            DocumentsContract.deleteDocument(resolver, made)
            throw IOException("Could not create $path")
        }
    }

    override fun move(from: String, to: String) {
        var current = from
        if (from.leaf() != to.leaf()) {
            current = (from.parent() + "/" + to.leaf()).trimStart('/')
            saf { DocumentsContract.renameDocument(resolver, uri(from), to.leaf()) }
        }
        if (current.parent() != to.parent()) {
            saf { DocumentsContract.moveDocument(resolver, uri(current), uri(current.parent()), uri(to.parent())) }
                ?: throw IOException("Could not move $from")
        }
    }

    override fun delete(path: String) {
        try {
            DocumentsContract.deleteDocument(resolver, uri(path))
        } catch (_: FileNotFoundException) {
        } catch (_: IllegalArgumentException) {
        } catch (_: SecurityException) {
        }
    }

    /** Folder providers report trouble with many exception types; the app only wants one. */
    private inline fun <T> saf(block: () -> T): T = try {
        block()
    } catch (e: RuntimeException) {
        throw IOException(e.message, e)
    }

    companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"
        fun accepts(uri: Uri) = uri.authority == AUTHORITY

        /**
         * True when the document [id] has the name [path] asks for. Only the name counts, because Android 10 answers
         * `home:Notes` for what was asked for as `primary:Documents/Notes`. Both ids open the same file.
         */
        fun isNamed(id: String, path: String) = id.substringAfter(':').leaf() == path.leaf()
    }
}
