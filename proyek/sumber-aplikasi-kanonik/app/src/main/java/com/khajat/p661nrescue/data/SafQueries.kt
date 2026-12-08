// data/SafQueries.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.List
import com.khajat.p661nrescue.MainActivity
import java.io.File
import java.util.Locale

internal fun queryDisplayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx) ?: "image.img"
        }
    }
    return uri.lastPathSegment ?: "image.img"
}

internal fun querySize(context: Context, uri: Uri): Long {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && !c.isNull(idx)) return c.getLong(idx)
        }
    }
    return context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
}

internal fun formatSize(bytes: Long): String = when {
    bytes < 0 -> "ukuran tidak diketahui"
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1048576.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes byte"
}

// File terakhir dipakai (fitur 24 Nov 2026): URI + nama + ukuran disimpan
// di SharedPreferences, izin baca dipertahankan (takePersistableUriPermission)
// supaya bisa dipakai lagi tanpa memilih ulang di file manager.
internal fun saveRecent(context: Context, key: String, uri: Uri, name: String, size: Long) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: Exception) {
    }
    context.getSharedPreferences("aio_prefs", Context.MODE_PRIVATE).edit()
        .putString("${key}_uri", uri.toString())
        .putString("${key}_name", name)
        .putLong("${key}_size", size)
        .apply()
}

internal fun scanFirmwareFolder(context: Context, treeUri: Uri): Map<String, FirmwareFile> {
    val found = mutableMapOf<String, FirmwareFile>()
    try {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri)
        )
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
            ),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val byName = mutableMapOf<String, Pair<Uri, Long>>()
            while (c.moveToNext()) {
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                byName[name.lowercase(Locale.US)] = docUri to size
            }
            for ((partition, names) in FIRMWARE_FILES) {
                for (n in names) {
                    val hit = byName[n.lowercase(Locale.US)] ?: continue
                    found[partition] = FirmwareFile(partition, n, hit.first, hit.second)
                    break
                }
            }
        }
    } catch (_: Exception) {
    }
    return found
}

internal fun scanFolderEntries(context: Context, treeUri: Uri): List<FolderEntryWithUri> {
    val out = mutableListOf<FolderEntryWithUri>()
    val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    for (child in listChildDocs(context, treeUri, rootId)) {
        if (child.isDir) {
            // Hanya subfolder Global yang dibaca isinya (super kedua).
            if (child.name.equals("global", ignoreCase = true)) {
                for (sub in listChildDocs(context, treeUri, child.docId)) {
                    if (sub.isDir) continue
                    out.add(
                        FolderEntryWithUri(
                            "Global/${sub.name}", sub.name,
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, sub.docId),
                            sub.size,
                        )
                    )
                }
            }
        } else {
            out.add(
                FolderEntryWithUri(
                    child.name, child.name,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId),
                    child.size,
                )
            )
        }
    }
    return out
}

