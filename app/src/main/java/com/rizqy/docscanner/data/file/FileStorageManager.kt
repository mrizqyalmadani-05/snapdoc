package com.rizqy.docscanner.data.file

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.rizqy.docscanner.domain.util.SignaturePlacement
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns every file the app writes. Documents live in the private app storage only,
 * so no storage permission is required on any supported Android version.
 *
 * filesDir/documents/{documentId}/
 *   original/  page_*.jpg   untouched camera output, used to re-render pages
 *   processed/ page_*.jpg   the rendered result shown to the user
 *   export.pdf
 *   thumb.jpg
 */
@Singleton
class FileStorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val counter = AtomicLong(0L)

    val documentsRoot: File
        get() = File(context.filesDir, "documents").apply { mkdirs() }

    fun documentDir(documentId: Long): File =
        File(documentsRoot, documentId.toString()).apply { mkdirs() }

    fun originalsDir(documentId: Long): File =
        File(documentDir(documentId), "original").apply { mkdirs() }

    fun processedDir(documentId: Long): File =
        File(documentDir(documentId), "processed").apply { mkdirs() }

    fun newOriginalFile(documentId: Long): File =
        File(originalsDir(documentId), "page_${uniqueName()}.jpg")

    fun newProcessedFile(documentId: Long): File =
        File(processedDir(documentId), "page_${uniqueName()}.jpg")

    fun exportPdfFile(documentId: Long): File =
        File(documentDir(documentId), "export.pdf")

    fun exportJpgFile(documentId: Long, index: Int): File =
        File(documentDir(documentId), "export_${index + 1}.jpg")

    fun thumbnailFile(documentId: Long): File =
        File(documentDir(documentId), "thumb.jpg")

    fun signaturesDir(documentId: Long): File =
        File(documentDir(documentId), "signatures").apply { mkdirs() }

    fun signatureFile(documentId: Long, pageId: Long): File =
        File(signaturesDir(documentId), "signature_$pageId.png")

    fun signaturePlacementFile(documentId: Long, pageId: Long): File =
        File(signaturesDir(documentId), "placement_$pageId.txt")

    fun signatureExists(documentId: Long, pageId: Long): Boolean =
        signatureFile(documentId, pageId).exists()

    /** Reads the stored position, or null when the page uses the default corner. */
    fun readSignaturePlacement(documentId: Long, pageId: Long): SignaturePlacement? {
        val file = signaturePlacementFile(documentId, pageId)
        if (!file.exists()) return null
        return SignaturePlacement.fromStorage(runCatching { file.readText() }.getOrNull())
    }

    fun writeSignaturePlacement(documentId: Long, pageId: Long, placement: SignaturePlacement) {
        val file = signaturePlacementFile(documentId, pageId)
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(placement.toStorage())
        if (file.exists()) file.delete()
        temp.renameTo(file)
    }

    /** Removes the drawing and its stored position together. */
    fun deleteSignatureFiles(documentId: Long, pageId: Long) {
        signatureFile(documentId, pageId).delete()
        signaturePlacementFile(documentId, pageId).delete()
    }

    fun cameraTempFile(): File {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(dir, "capture_${uniqueName()}.jpg")
    }

    fun deleteDocumentFolder(documentId: Long) {
        runCatching { File(documentsRoot, documentId.toString()).deleteRecursively() }
    }

    /** Deletes folders whose database row no longer exists (e.g. after a crash). */
    fun sweepOrphanFolders(validDocumentIds: Set<Long>): Int {
        var removed = 0
        documentsRoot.listFiles()?.forEach { folder ->
            val id = folder.name.toLongOrNull()
            if (id == null || id !in validDocumentIds) {
                if (folder.deleteRecursively()) removed++
            }
        }
        return removed
    }

    fun contentUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Copies a scanner/activity result URI (or a plain file URI) into app storage. */
    fun copyInto(source: Uri, destination: File) {
        destination.parentFile?.mkdirs()
        val input = if (source.scheme == ContentResolver.SCHEME_FILE) {
            val path = source.path ?: throw IOException("Invalid file uri")
            File(path).inputStream()
        } else {
            context.contentResolver.openInputStream(source)
                ?: throw IOException("Could not open $source")
        }
        input.use { stream ->
            destination.outputStream().use { output -> stream.copyTo(output) }
        }
    }

    private fun uniqueName(): String =
        "${System.currentTimeMillis()}_${counter.incrementAndGet()}"
}
