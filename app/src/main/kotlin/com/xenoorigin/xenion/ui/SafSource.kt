package com.xenoorigin.xenion.ui

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream

/** A folder the player picked with the system folder picker, read through the document provider. */
class SafSource(
    private val cr: ContentResolver, private val tree: Uri, private val docId: String,
    override val name: String, override val isDir: Boolean,
) : ImportSource {
    private val kids by lazy {
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId), cols, null, null, null)?.use { c ->
            buildList { while (c.moveToNext()) add(SafSource(cr, tree, c.getString(0), c.getString(1) ?: "", c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR)) }
        }.orEmpty()
    }

    override fun children(): List<ImportSource> = if (isDir) kids else emptyList()
    override fun open(): InputStream = cr.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, docId)) ?: throw GameImport.ImportError("Couldn't read $name")

    companion object {
        fun root(cr: ContentResolver, tree: Uri): SafSource {
            val id = DocumentsContract.getTreeDocumentId(tree)
            val name = cr.query(DocumentsContract.buildDocumentUriUsingTree(tree, id), arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: id.substringAfterLast(':').substringAfterLast('/')
            return SafSource(cr, tree, id, name, true)
        }
    }
}
