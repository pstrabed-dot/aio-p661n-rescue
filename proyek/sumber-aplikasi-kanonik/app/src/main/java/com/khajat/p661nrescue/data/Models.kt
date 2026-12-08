// data/Models.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.List
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.ui.screens.FlasherScreen

internal enum class SessionState { IDLE, LISTENING, BURSTING, WAITING_FASTBOOT, SUCCESS, FAILED }

internal data class RecentFile(val uri: Uri, val name: String, val size: Long)

internal fun loadRecent(context: Context, key: String): RecentFile? {
    val prefs = context.getSharedPreferences("aio_prefs", Context.MODE_PRIVATE)
    val uriStr = prefs.getString("${key}_uri", null) ?: return null
    val name = prefs.getString("${key}_name", null) ?: return null
    val size = prefs.getLong("${key}_size", -1L)
    if (size < 0) return null
    val uri = Uri.parse(uriStr)
    return try {
        context.contentResolver.openInputStream(uri)?.close()
        RecentFile(uri, name, size)
    } catch (_: Exception) {
        null
    }
}

// Pemetaan file firmware (fitur 24 Nov 2026): memetakan file .img di
// satu folder firmware stok ke 10 partisi fisik P661N. Awalnya ini
// mesin jalur "Flash Full Firmware" (v0.19); jalur itu DIPENSIUNKAN
// di v1.0 (lihat catatan di FlasherScreen), tetapi pemetaan + hasil
// scan foldernya tetap dipakai wizard Upgrade Firmware. JUJUR
// BATASNYA: preloader TIDAK masuk daftar — bootloader fastboot
// tidak bisa menimpa preloader (itu wilayah BROM+DA).
internal data class FirmwareFile(val partition: String, val name: String, val uri: Uri, val size: Long)

internal val FIRMWARE_FILES: List<Pair<String, List<String>>> = listOf(
    "lk" to listOf("lk.img", "lk.bin"),
    "logo" to listOf("logo.img", "logo.bin"),
    "dtbo" to listOf("dtbo.img"),
    "boot" to listOf("boot.img"),
    "vendor_boot" to listOf("vendor_boot.img"),
    "vendor" to listOf("vendor.img"),
    "super" to listOf("super.img"),
    "vbmeta" to listOf("vbmeta.img"),
    "vbmeta_system" to listOf("vbmeta_system.img"),
    "vbmeta_vendor" to listOf("vbmeta_vendor.img"),
)

internal data class FolderEntryWithUri(val relPath: String, val name: String, val uri: Uri, val size: Long)

internal data class ChildDoc(val docId: String, val name: String, val size: Long, val isDir: Boolean)

internal fun listChildDocs(context: Context, treeUri: Uri, parentDocId: String): List<ChildDoc> {
    val out = mutableListOf<ChildDoc>()
    try {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
                val mime = if (mimeIdx >= 0 && !c.isNull(mimeIdx)) c.getString(mimeIdx) else null
                out.add(ChildDoc(docId, name, size, mime == DocumentsContract.Document.MIME_TYPE_DIR))
            }
        }
    } catch (_: Exception) {
    }
    return out
}

